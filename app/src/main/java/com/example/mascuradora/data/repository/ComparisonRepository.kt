package com.example.mascuradora.data.repository

import androidx.room.withTransaction
import com.example.mascuradora.data.local.AppDatabase
import com.example.mascuradora.data.local.FavoriteDrinkEntity
import com.example.mascuradora.data.local.SavedComparisonEntity
import com.example.mascuradora.data.local.SavedComparisonItemEntity
import com.example.mascuradora.domain.CalculatedDrink
import com.example.mascuradora.domain.FavoriteDrink
import com.example.mascuradora.domain.PriceMode
import com.example.mascuradora.domain.SavedComparison
import com.example.mascuradora.domain.SavedComparisonItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ComparisonRepository(private val database: AppDatabase) {
    private val dao = database.drinkDao()

    val favorites: Flow<List<FavoriteDrink>> = dao.observeFavorites().map { list ->
        list.map { it.toDomain() }
    }

    val history: Flow<List<SavedComparison>> = dao.observeComparisons().map { list ->
        list.map { record ->
            SavedComparison(
                id = record.comparison.id,
                timestamp = record.comparison.timestamp,
                title = record.comparison.title,
                winnerName = record.comparison.winnerName,
                winnerClpPerMl = record.comparison.winnerClpPerMl,
                items = record.items.sortedBy { it.position }.map {
                    SavedComparisonItem(
                        name = it.drinkName,
                        volumeMl = it.volumeMl,
                        alcoholPercent = it.alcoholPercent,
                        quantity = it.quantity,
                        priceMode = it.priceMode.toPriceMode(),
                        enteredPriceClp = it.enteredPriceClp,
                        totalPriceClp = it.totalPriceClp,
                        totalVolumeMl = it.totalVolumeMl,
                        clpPerMlAlcohol = it.clpPerMlAlcohol
                    )
                }
            )
        }
    }

    suspend fun saveFavorite(favorite: FavoriteDrink) {
        dao.saveFavorite(
            FavoriteDrinkEntity(
                id = favorite.id,
                name = favorite.name,
                volumeMl = favorite.volumeMl,
                alcoholPercent = favorite.alcoholPercent,
                quantity = favorite.quantity.coerceAtLeast(1),
                lastPriceClp = favorite.lastPriceClp,
                priceMode = favorite.priceMode.name
            )
        )
    }

    suspend fun deleteFavorite(id: Long) = dao.deleteFavorite(id)

    suspend fun saveComparison(title: String, winner: CalculatedDrink, items: List<CalculatedDrink>) {
        database.withTransaction {
            val comparisonId = dao.insertComparison(
                SavedComparisonEntity(
                    timestamp = System.currentTimeMillis(),
                    title = title.trim(),
                    winnerName = winner.displayName,
                    winnerClpPerMl = winner.clpPerMlAlcohol
                )
            )
            dao.insertItems(items.mapIndexed { index, item ->
                SavedComparisonItemEntity(
                    comparisonId = comparisonId,
                    position = index,
                    drinkName = item.displayName,
                    volumeMl = item.entry.volumeMl.toDecimalOrZero(),
                    alcoholPercent = item.entry.alcoholPercent.toDecimalOrZero(),
                    quantity = item.entry.quantity.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                    priceMode = item.entry.priceMode.name,
                    enteredPriceClp = item.entry.priceClp.toLongOrNull() ?: 0L,
                    totalPriceClp = item.totalPriceClp,
                    totalVolumeMl = item.totalVolumeMl,
                    clpPerMlAlcohol = item.clpPerMlAlcohol
                )
            })
        }
    }

    suspend fun deleteComparison(id: Long) = dao.deleteComparison(id)

    private fun FavoriteDrinkEntity.toDomain() = FavoriteDrink(
        id = id,
        name = name,
        volumeMl = volumeMl,
        alcoholPercent = alcoholPercent,
        quantity = quantity,
        lastPriceClp = lastPriceClp,
        priceMode = priceMode.toPriceMode()
    )

    private fun String.toPriceMode() = runCatching { PriceMode.valueOf(this) }.getOrDefault(PriceMode.TOTAL)
    private fun String.toDecimalOrZero() = trim().replace(',', '.').toDoubleOrNull() ?: 0.0
}
