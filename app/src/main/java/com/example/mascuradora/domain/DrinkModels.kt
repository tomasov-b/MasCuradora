package com.example.mascuradora.domain

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

enum class PriceMode { TOTAL, UNIT }

data class DrinkEntry(
    val id: Long,
    val name: String = "",
    val volumeMl: String = "",
    val alcoholPercent: String = "",
    val quantity: String = "1",
    val priceMode: PriceMode = PriceMode.TOTAL,
    val priceClp: String = ""
) {
    val displayName: String get() = name.trim().ifEmpty { "Bebida" }
}

data class CalculatedDrink(
    val entry: DrinkEntry,
    val displayName: String,
    val totalPriceClp: Long,
    val totalVolumeMl: Double,
    val pureAlcoholMl: Double,
    val clpPerMlAlcohol: Double
)

data class ComparisonUiState(
    val entries: List<DrinkEntry> = listOf(DrinkEntry(1), DrinkEntry(2)),
    val favorites: List<FavoriteDrink> = emptyList(),
    val history: List<SavedComparison> = emptyList()
)

data class FavoriteDrink(
    val id: Long,
    val name: String,
    val volumeMl: Double,
    val alcoholPercent: Double,
    val quantity: Int,
    val lastPriceClp: Long?,
    val priceMode: PriceMode
)

data class SavedComparison(
    val id: Long,
    val timestamp: Long,
    val title: String,
    val winnerName: String,
    val winnerClpPerMl: Double,
    val items: List<SavedComparisonItem>
)

data class SavedComparisonItem(
    val name: String,
    val volumeMl: Double,
    val alcoholPercent: Double,
    val quantity: Int,
    val priceMode: PriceMode,
    val enteredPriceClp: Long,
    val totalPriceClp: Long,
    val totalVolumeMl: Double,
    val clpPerMlAlcohol: Double
)

fun DrinkEntry.calculate(): CalculatedDrink? {
    val volume = volumeMl.toDecimalOrNull() ?: return null
    val alcohol = alcoholPercent.toDecimalOrNull() ?: return null
    val quantityValue = quantity.toIntOrNull()?.coerceAtLeast(1) ?: 1
    val enteredPrice = priceClp.filter(Char::isDigit).toLongOrNull() ?: return null
    if (volume <= 0.0 || alcohol <= 0.0 || enteredPrice <= 0L) return null

    val totalVolume = volume * quantityValue
    val pureAlcohol = totalVolume * alcohol / 100.0
    if (!totalVolume.isFinite() || !pureAlcohol.isFinite() || pureAlcohol <= 0.0) return null
    val totalPrice = if (priceMode == PriceMode.UNIT) {
        runCatching { Math.multiplyExact(enteredPrice, quantityValue.toLong()) }.getOrNull() ?: return null
    } else enteredPrice

    return CalculatedDrink(
        entry = this,
        displayName = name.trim().ifEmpty { "Bebida $id" },
        totalPriceClp = totalPrice,
        totalVolumeMl = totalVolume,
        pureAlcoholMl = pureAlcohol,
        clpPerMlAlcohol = totalPrice.toDouble() / pureAlcohol
    ).takeIf { it.clpPerMlAlcohol.isFinite() }
}

fun String.toDecimalOrNull(): Double? =
    trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

fun formatClp(value: Long): String = "$${NumberFormat.getIntegerInstance(Locale("es", "CL")).format(value)} CLP"

fun formatClpPerMl(value: Double): String =
    "$${NumberFormat.getNumberInstance(Locale("es", "CL")).apply { minimumFractionDigits = 2; maximumFractionDigits = 2 }.format(value)} / ml alcohol"

fun percentMoreExpensive(winner: Double, other: Double): Double =
    if (other <= winner || other <= 0.0) 0.0 else (other - winner) / other * 100.0
