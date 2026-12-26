package com.example.mascuradora.viewmodel

import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.mascuradora.data.repository.ComparisonRepository
import com.example.mascuradora.domain.CalculatedDrink
import com.example.mascuradora.domain.ComparisonUiState
import com.example.mascuradora.domain.DrinkEntry
import com.example.mascuradora.domain.FavoriteDrink
import com.example.mascuradora.domain.PriceMode
import com.example.mascuradora.domain.SavedComparison
import com.example.mascuradora.domain.calculate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class ComparisonViewModel(
    private val repository: ComparisonRepository,
    private val preferences: SharedPreferences
) : ViewModel() {
    private val _uiState = MutableStateFlow(ComparisonUiState(entries = restoreDraft()))
    val uiState: StateFlow<ComparisonUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.favorites.collect { favorites ->
                _uiState.update { it.copy(favorites = favorites) }
            }
        }
        viewModelScope.launch {
            repository.history.collect { history ->
                _uiState.update { it.copy(history = history) }
            }
        }
    }

    val calculatedDrinks: List<CalculatedDrink>
        get() = _uiState.value.entries.mapNotNull(DrinkEntry::calculate)

    val winner: CalculatedDrink?
        get() = calculatedDrinks.minByOrNull { it.clpPerMlAlcohol }

    fun updateEntry(id: Long, transform: (DrinkEntry) -> DrinkEntry) {
        _uiState.update { state ->
            state.copy(entries = state.entries.map { if (it.id == id) transform(it) else it })
        }
        persistDraft()
    }

    fun addDrink() {
        _uiState.update { state ->
            if (state.entries.size >= 6) state else {
                val nextId = (state.entries.maxOfOrNull { it.id } ?: 0L) + 1L
                state.copy(entries = state.entries + DrinkEntry(nextId))
            }
        }
        persistDraft()
    }

    fun removeDrink(id: Long) {
        _uiState.update { state ->
            if (state.entries.size <= 1) state else state.copy(entries = state.entries.filterNot { it.id == id })
        }
        persistDraft()
    }

    fun clear() {
        val entries = listOf(DrinkEntry(1), DrinkEntry(2))
        _uiState.update { it.copy(entries = entries) }
        persistDraft()
    }

    fun loadFavorite(favorite: FavoriteDrink, targetId: Long) {
        updateEntry(targetId) { entry ->
            entry.copy(
                name = favorite.name,
                volumeMl = favorite.volumeMl.toInputString(),
                alcoholPercent = favorite.alcoholPercent.toInputString(),
                quantity = favorite.quantity.coerceAtLeast(1).toString(),
                priceMode = favorite.priceMode,
                priceClp = favorite.lastPriceClp?.takeIf { it > 0 }?.toString().orEmpty()
            )
        }
    }

    fun saveAsFavorite(entry: DrinkEntry) {
        val favorite = entry.toFavorite(id = 0)
        viewModelScope.launch { repository.saveFavorite(favorite) }
    }

    fun updateFavorite(favorite: FavoriteDrink) {
        viewModelScope.launch { repository.saveFavorite(favorite) }
    }

    fun deleteFavorite(id: Long) {
        viewModelScope.launch { repository.deleteFavorite(id) }
    }

    fun saveComparison(title: String) {
        val available = calculatedDrinks
        val best = available.minByOrNull { it.clpPerMlAlcohol } ?: return
        viewModelScope.launch { repository.saveComparison(title, best, available.sortedBy { it.clpPerMlAlcohol }) }
    }

    fun deleteComparison(id: Long) {
        viewModelScope.launch { repository.deleteComparison(id) }
    }

    fun loadComparison(comparison: SavedComparison) {
        val entries = comparison.items.take(6).mapIndexed { index, item ->
            DrinkEntry(
                id = index + 1L,
                name = item.name,
                volumeMl = item.volumeMl.toInputString(),
                alcoholPercent = item.alcoholPercent.toInputString(),
                quantity = item.quantity.toString(),
                priceMode = item.priceMode,
                priceClp = item.enteredPriceClp.toString()
            )
        }.ifEmpty { listOf(DrinkEntry(1), DrinkEntry(2)) }
        _uiState.update { it.copy(entries = entries) }
        persistDraft()
    }

    fun shareText(): String = makeShareText(calculatedDrinks)

    fun shareText(comparison: SavedComparison): String = makeShareText(
        comparison.items.mapIndexed { index, item ->
            val entry = DrinkEntry(
                id = index + 1L,
                name = item.name,
                volumeMl = item.volumeMl.toInputString(),
                alcoholPercent = item.alcoholPercent.toInputString(),
                quantity = item.quantity.toString(),
                priceMode = item.priceMode,
                priceClp = item.enteredPriceClp.toString()
            )
            entry.calculate()
        }.filterNotNull()
    )

    private fun makeShareText(items: List<CalculatedDrink>): String {
        if (items.isEmpty()) return "Completa al menos una bebida para comparar."
        val ranked = items.sortedBy { it.clpPerMlAlcohol }
        val best = ranked.first()
        val nameWithPack = "${best.displayName} (${best.entry.volumeMl} ml x${best.entry.quantity.toIntOrNull()?.coerceAtLeast(1) ?: 1})"
        return buildString {
            appendLine("🏆 *Más conveniente:* $nameWithPack")
            appendLine("💰 Total: ${formatClpCompact(best.totalPriceClp)} | *${formatRate(best.clpPerMlAlcohol)} / ml de alcohol*")
            appendLine("Graduación: ${best.entry.alcoholPercent}% | Alcohol puro: ${formatDecimal(best.pureAlcoholMl)} ml")
            appendLine()
            appendLine("*Ranking completo:*")
            ranked.forEachIndexed { index, item ->
                val count = item.entry.quantity.toIntOrNull()?.coerceAtLeast(1) ?: 1
                val pack = if (count > 1) " (${item.entry.volumeMl}ml x$count)" else ""
                val more = if (item.clpPerMlAlcohol > best.clpPerMlAlcohol) {
                    " — ${formatDecimal((item.clpPerMlAlcohol / best.clpPerMlAlcohol - 1.0) * 100.0)}% más caro"
                } else " — empate".takeIf { ranked.count { entry -> entry.clpPerMlAlcohol == best.clpPerMlAlcohol } > 1 }.orEmpty()
                appendLine("${index + 1}. ${item.displayName}$pack — ${formatRate(item.clpPerMlAlcohol)}/ml (${formatClpCompact(item.totalPriceClp)})$more")
            }
        }.trimEnd()
    }

    private fun persistDraft() {
        val array = JSONArray()
        _uiState.value.entries.forEach { entry ->
            array.put(JSONObject().apply {
                put("id", entry.id)
                put("name", entry.name)
                put("volume", entry.volumeMl)
                put("alcohol", entry.alcoholPercent)
                put("quantity", entry.quantity)
                put("mode", entry.priceMode.name)
                put("price", entry.priceClp)
            })
        }
        preferences.edit().putString(DRAFT_KEY, array.toString()).apply()
    }

    private fun restoreDraft(): List<DrinkEntry> {
        val raw = preferences.getString(DRAFT_KEY, null) ?: return listOf(DrinkEntry(1), DrinkEntry(2))
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)
                DrinkEntry(
                    id = item.optLong("id", index + 1L),
                    name = item.optString("name"),
                    volumeMl = item.optString("volume"),
                    alcoholPercent = item.optString("alcohol"),
                    quantity = item.optString("quantity", "1"),
                    priceMode = runCatching { PriceMode.valueOf(item.optString("mode")) }.getOrDefault(PriceMode.TOTAL),
                    priceClp = item.optString("price")
                )
            }.take(6).ifEmpty { listOf(DrinkEntry(1), DrinkEntry(2)) }
        }.getOrDefault(listOf(DrinkEntry(1), DrinkEntry(2)))
    }

    private fun DrinkEntry.toFavorite(id: Long) = FavoriteDrink(
        id = id,
        name = name.trim().ifEmpty { "Bebida frecuente" },
        volumeMl = volumeMl.toDoubleValue(),
        alcoholPercent = alcoholPercent.toDoubleValue(),
        quantity = quantity.toIntOrNull()?.coerceAtLeast(1) ?: 1,
        lastPriceClp = priceClp.toLongOrNull(),
        priceMode = priceMode
    )

    private fun String.toDoubleValue() = trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
    private fun Double.toInputString() = toString().removeSuffix(".0")

    companion object {
        private const val DRAFT_KEY = "comparison_draft"

        fun formatClpCompact(value: Long): String = "$${java.text.NumberFormat.getIntegerInstance(java.util.Locale("es", "CL")).format(value)} CLP"
        fun formatRate(value: Double): String = java.text.NumberFormat.getNumberInstance(java.util.Locale("es", "CL")).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }.format(value)
        fun formatDecimal(value: Double): String = java.text.NumberFormat.getNumberInstance(java.util.Locale("es", "CL")).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = 2
        }.format(value)
    }
}

class ComparisonViewModelFactory(
    private val repository: ComparisonRepository,
    private val preferences: SharedPreferences
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ComparisonViewModel::class.java)) {
            return ComparisonViewModel(repository, preferences) as T
        }
        throw IllegalArgumentException("ViewModel desconocido: ${modelClass.name}")
    }
}
