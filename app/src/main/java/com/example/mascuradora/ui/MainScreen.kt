package com.example.mascuradora.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.mascuradora.domain.CalculatedDrink
import com.example.mascuradora.domain.DrinkEntry
import com.example.mascuradora.domain.FavoriteDrink
import com.example.mascuradora.domain.PriceMode
import com.example.mascuradora.domain.SavedComparison
import com.example.mascuradora.domain.calculate
import com.example.mascuradora.domain.formatClp
import com.example.mascuradora.domain.formatClpPerMl
import com.example.mascuradora.domain.percentMoreExpensive
import com.example.mascuradora.domain.toDecimalOrNull
import com.example.mascuradora.viewmodel.ComparisonViewModel
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: ComparisonViewModel, context: Context) {
    val state by viewModel.uiState.collectAsState()
    var selectedTab by remember { mutableStateOf(0) }
    var favoriteTarget by remember { mutableStateOf<Long?>(null) }
    var saveDialog by remember { mutableStateOf(false) }
    var saveTitle by remember { mutableStateOf("") }
    var editingFavorite by remember { mutableStateOf<FavoriteDrink?>(null) }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(title = {
                    Column {
                        Text("MásCuradora", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Compara el alcohol más conveniente", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                })
                TabRow(selectedTabIndex = selectedTab) {
                    listOf("Comparador", "Historial").forEachIndexed { index, title ->
                        Tab(selected = selectedTab == index, onClick = { selectedTab = index }, text = { Text(title) })
                    }
                }
            }
        }
    ) { padding ->
        if (selectedTab == 0) {
            ComparisonScreen(
                entries = state.entries,
                viewModel = viewModel,
                modifier = Modifier.padding(padding),
                onChooseFavorite = { favoriteTarget = it },
                onShare = { shareText(context, viewModel.shareText()) },
                onSave = { saveDialog = true }
            )
        } else {
            HistoryScreen(
                comparisons = state.history,
                viewModel = viewModel,
                modifier = Modifier.padding(padding),
                onShare = { shareText(context, viewModel.shareText(it)) },
                onLoad = { viewModel.loadComparison(it); selectedTab = 0 }
            )
        }
    }

    favoriteTarget?.let { targetId ->
        ModalBottomSheet(onDismissRequest = { favoriteTarget = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            FavoritesSheet(
                favorites = state.favorites,
                onLoad = { favorite -> viewModel.loadFavorite(favorite, targetId); favoriteTarget = null },
                onEdit = { editingFavorite = it },
                onDelete = viewModel::deleteFavorite
            )
        }
    }
    editingFavorite?.let { favorite ->
        FavoriteEditorDialog(
            favorite = favorite,
            onDismiss = { editingFavorite = null },
            onSave = { updated -> viewModel.updateFavorite(updated); editingFavorite = null }
        )
    }
    if (saveDialog) {
        AlertDialog(
            onDismissRequest = { saveDialog = false },
            title = { Text("Guardar comparación") },
            text = {
                OutlinedTextField(value = saveTitle, onValueChange = { saveTitle = it }, label = { Text("Título (opcional)") }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = { viewModel.saveComparison(saveTitle); saveTitle = ""; saveDialog = false }) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { saveDialog = false }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun ComparisonScreen(
    entries: List<DrinkEntry>,
    viewModel: ComparisonViewModel,
    modifier: Modifier = Modifier,
    onChooseFavorite: (Long) -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit
) {
    val results = entries.mapNotNull(DrinkEntry::calculate)
    val winner = results.minByOrNull { it.clpPerMlAlcohol }
    val winnerIds = results.filter { it.clpPerMlAlcohol == winner?.clpPerMlAlcohol }.map { it.entry.id }.toSet()
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Agrega bebidas para saber cuál rinde más. Los cálculos se actualizan al instante.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        entries.forEachIndexed { index, entry ->
            DrinkCard(
                entry = entry,
                index = index,
                canRemove = entries.size > 1,
                isWinner = entry.id in winnerIds && results.size > 1,
                onUpdate = { transform -> viewModel.updateEntry(entry.id, transform) },
                onRemove = { viewModel.removeDrink(entry.id) },
                onChooseFavorite = { onChooseFavorite(entry.id) },
                onSaveFavorite = { viewModel.saveAsFavorite(entry) }
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = viewModel::addDrink, enabled = entries.size < 6, modifier = Modifier.weight(1f)) {
                Text(if (entries.size == 6) "Máximo 6 bebidas" else "+ Agregar bebida")
            }
            TextButton(onClick = viewModel::clear) { Text("Limpiar") }
        }
        winner?.let { result ->
            WinnerCard(
                winner = result,
                results = results,
                onShare = onShare,
                onSave = onSave
            )
        } ?: Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Text("Completa volumen, graduación y precio para comparar.", modifier = Modifier.padding(18.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun DrinkCard(
    entry: DrinkEntry,
    index: Int,
    canRemove: Boolean,
    isWinner: Boolean,
    onUpdate: ((DrinkEntry) -> DrinkEntry) -> Unit,
    onRemove: () -> Unit,
    onChooseFavorite: () -> Unit,
    onSaveFavorite: () -> Unit
) {
    val result = entry.calculate()
    val borderColor = if (isWinner) Color(0xFF218838) else MaterialTheme.colorScheme.outlineVariant
    Card(
        modifier = Modifier.fillMaxWidth().border(BorderStroke(if (isWinner) 2.dp else 1.dp, borderColor), RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Bebida ${index + 1}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (isWinner) Surface(color = Color(0xFFE0F2E5), shape = CircleShape) {
                    Text("Más conveniente", color = Color(0xFF176B31), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                }
                if (canRemove) IconButton(onClick = onRemove, modifier = Modifier.size(40.dp)) { Text("×", style = MaterialTheme.typography.titleLarge) }
            }

            OutlinedTextField(
                value = entry.name,
                onValueChange = { value -> onUpdate { it.copy(name = value) } },
                label = { Text("Etiqueta / Nombre (opcional)") },
                placeholder = { Text("Ej. Pisco 35°") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences, // o KeyboardCapitalization.Words
                    imeAction = ImeAction.Next
                )
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onChooseFavorite, modifier = Modifier.weight(1f)) { Text("☆ Frecuentes", maxLines = 1) }
                OutlinedButton(onClick = onSaveFavorite, modifier = Modifier.weight(1f), enabled = entry.name.isNotBlank() || entry.volumeMl.isNotBlank()) { Text("Guardar frecuente", maxLines = 1) }
            }

            NumberField(
                value = entry.volumeMl,
                label = "Volumen unitario (ml)",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.fillMaxWidth(),
                onValueChange = { value -> onUpdate { it.copy(volumeMl = value) } }
            )
            NumberField(
                value = entry.alcoholPercent,
                label = "Graduación alcohólica (%) o (°)",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.fillMaxWidth(),
                onValueChange = { value -> onUpdate { it.copy(alcoholPercent = value) } }
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                NumberField(
                    value = entry.quantity,
                    label = "Cantidad / Pack",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.fillMaxWidth(),
                    onValueChange = { value -> onUpdate { it.copy(quantity = value.filter(Char::isDigit)) } }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 6, 12).forEach { amount ->
                        FilterChip(
                            selected = entry.quantity == amount.toString(),
                            onClick = { onUpdate { it.copy(quantity = amount.toString()) } },
                            label = { Text("x$amount") }
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Modo de precio", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf(PriceMode.TOTAL, PriceMode.UNIT).forEachIndexed { modeIndex, mode ->
                        SegmentedButton(
                            selected = entry.priceMode == mode,
                            onClick = { onUpdate { it.copy(priceMode = mode) } },
                            shape = SegmentedButtonDefaults.itemShape(index = modeIndex, count = 2),
                            label = { Text(if (mode == PriceMode.TOTAL) "Precio total" else "Precio unitario") }
                        )
                    }
                }
                NumberField(
                    value = entry.priceClp,
                    label = if (entry.priceMode == PriceMode.TOTAL) "Precio total (CLP)" else "Precio unitario (CLP)",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.fillMaxWidth(),
                    visualTransformation = ClpVisualTransformation,
                    onValueChange = { value -> onUpdate { it.copy(priceClp = value.filter(Char::isDigit)) } }
                )
            }
            HorizontalDivider()
            Text("Resumen", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (result == null) {
                Text("Ingresa valores mayores que cero para ver el resultado.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                val totalVol = result.totalVolumeMl
                val alcohol = result.pureAlcoholMl
                val quantity = entry.quantity.toIntOrNull()?.coerceAtLeast(1) ?: 1
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Total compra: ${formatClp(result.totalPriceClp)}")
                    Text("Volumen total: ${formatNumber(totalVol)} ml ($quantity unidad${if (quantity == 1) "" else "es"})")
                    Text("Alcohol puro: ${formatNumber(alcohol)} ml (${entry.alcoholPercent}%)")
                    Text(formatClpPerMl(result.clpPerMlAlcohol), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun WinnerCard(winner: CalculatedDrink, results: List<CalculatedDrink>, onShare: () -> Unit, onSave: () -> Unit) {
    val equalWinners = results.filter { it.clpPerMlAlcohol == winner.clpPerMlAlcohol }
    val runnerUp = results.filter { it.clpPerMlAlcohol > winner.clpPerMlAlcohol }.minByOrNull { it.clpPerMlAlcohol }
    val savings = runnerUp?.let { percentMoreExpensive(winner.clpPerMlAlcohol, it.clpPerMlAlcohol) }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (equalWinners.size > 1) "Empate: más conveniente" else "🏆 Más conveniente", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(winner.displayName + if ((winner.entry.quantity.toIntOrNull() ?: 1) > 1) " (${winner.entry.quantity} unidades)" else "")
            Text(formatClpPerMl(winner.clpPerMlAlcohol), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Total: ${formatClp(winner.totalPriceClp)} · ${winner.entry.alcoholPercent}% · ${formatNumber(winner.totalVolumeMl)} ml en total")
            when {
                equalWinners.size > 1 -> Text("Hay ${equalWinners.size} opciones empatadas en el primer lugar.")
                savings != null -> Text("Ahorro frente a la segunda opción: ${formatNumber(savings)}%")
                results.size == 1 -> Text("Agrega otra bebida válida para comparar el ahorro.")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onSave, modifier = Modifier.weight(1f)) { Text("Guardar comparación") }
                OutlinedButton(onClick = onShare, modifier = Modifier.weight(1f)) { Text("Compartir") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FavoritesSheet(
    favorites: List<FavoriteDrink>,
    onLoad: (FavoriteDrink) -> Unit,
    onEdit: (FavoriteDrink) -> Unit,
    onDelete: (Long) -> Unit
) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Bebidas frecuentes", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (favorites.isEmpty()) Text("Guarda una bebida desde una tarjeta para tenerla a mano.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        favorites.forEach { favorite ->
            Card {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(favorite.name, fontWeight = FontWeight.SemiBold)
                    Text("${formatNumber(favorite.volumeMl)} ml · ${formatNumber(favorite.alcoholPercent)}% · x${favorite.quantity}", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onLoad(favorite) }, modifier = Modifier.weight(1f)) { Text("Cargar") }
                        TextButton(onClick = { onEdit(favorite) }) { Text("Editar") }
                        TextButton(onClick = { onDelete(favorite.id) }) { Text("Eliminar") }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun FavoriteEditorDialog(favorite: FavoriteDrink, onDismiss: () -> Unit, onSave: (FavoriteDrink) -> Unit) {
    var name by remember(favorite.id) { mutableStateOf(favorite.name) }
    var volume by remember(favorite.id) { mutableStateOf(favorite.volumeMl.toString().removeSuffix(".0")) }
    var alcohol by remember(favorite.id) { mutableStateOf(favorite.alcoholPercent.toString().removeSuffix(".0")) }
    var quantity by remember(favorite.id) { mutableStateOf(favorite.quantity.toString()) }
    var price by remember(favorite.id) { mutableStateOf(favorite.lastPriceClp?.toString().orEmpty()) }
    var mode by remember(favorite.id) { mutableStateOf(favorite.priceMode) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar frecuente") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Nombre") }, singleLine = true)
                OutlinedTextField(volume, { volume = it }, label = { Text("Volumen (ml)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(alcohol, { alcohol = it }, label = { Text("Graduación (%)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(quantity, { quantity = it.filter(Char::isDigit) }, label = { Text("Cantidad") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(PriceMode.TOTAL, PriceMode.UNIT).forEachIndexed { index, choice ->
                        SegmentedButton(mode == choice, { mode = choice }, SegmentedButtonDefaults.itemShape(index, 2), label = { Text(if (choice == PriceMode.TOTAL) "Total" else "Unitario") })
                    }
                }
                OutlinedTextField(price, { price = it.filter(Char::isDigit) }, label = { Text("Último precio (CLP)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val updated = favorite.copy(
                    name = name.trim().ifEmpty { favorite.name },
                    volumeMl = volume.toDecimalOrNull() ?: favorite.volumeMl,
                    alcoholPercent = alcohol.toDecimalOrNull() ?: favorite.alcoholPercent,
                    quantity = quantity.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                    lastPriceClp = price.toLongOrNull(),
                    priceMode = mode
                )
                onSave(updated)
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun HistoryScreen(
    comparisons: List<SavedComparison>,
    viewModel: ComparisonViewModel,
    modifier: Modifier = Modifier,
    onShare: (SavedComparison) -> Unit,
    onLoad: (SavedComparison) -> Unit
) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Comparaciones guardadas", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (comparisons.isEmpty()) Text("Todavía no hay historial. Guarda una comparación para verla aquí.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        comparisons.forEach { comparison ->
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(comparison.title.ifBlank { "Comparación" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(comparison.timestamp)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("🏆 ${comparison.winnerName} · ${formatClpPerMl(comparison.winnerClpPerMl)}")
                    comparison.items.forEachIndexed { index, item ->
                        Text("${index + 1}. ${item.name} — ${formatClpPerMl(item.clpPerMlAlcohol)} · ${formatClp(item.totalPriceClp)}", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { onLoad(comparison) }) { Text("Cargar en comparador") }
                        TextButton(onClick = { onShare(comparison) }) { Text("Compartir") }
                        TextButton(onClick = { viewModel.deleteComparison(comparison.id) }) { Text("Eliminar") }
                    }
                }
            }
        }
    }
}

@Composable
private fun NumberField(
    value: String,
    label: String,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
        singleLine = true,
        visualTransformation = visualTransformation
    )
}

private object ClpVisualTransformation : VisualTransformation {
    override fun filter(text: androidx.compose.ui.text.AnnotatedString): TransformedText {
        val raw = text.text
        val formatted = raw.reversed().chunked(3).joinToString(".").reversed()
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val safeOffset = offset.coerceIn(0, raw.length)
                if (safeOffset == raw.length) return formatted.length
                val firstGroupLength = if (raw.length % 3 == 0) 3 else raw.length % 3
                val separatorsBefore = if (safeOffset <= firstGroupLength) 0 else {
                    (safeOffset - firstGroupLength + 2) / 3
                }
                return safeOffset + separatorsBefore
            }

            override fun transformedToOriginal(offset: Int): Int =
                formatted.take(offset.coerceIn(0, formatted.length)).count(Char::isDigit)
        }
        return TransformedText(androidx.compose.ui.text.AnnotatedString(formatted), mapping)
    }
}

private fun shareText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Compartir comparación"))
}

private fun formatNumber(value: Double): String =
    java.text.NumberFormat.getNumberInstance(java.util.Locale("es", "CL")).apply {
        maximumFractionDigits = 2
        minimumFractionDigits = 0
    }.format(value)
