package com.example.mascuradora.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface DrinkDao {
    @Query("SELECT * FROM favorite_drinks ORDER BY name COLLATE NOCASE")
    fun observeFavorites(): Flow<List<FavoriteDrinkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveFavorite(favorite: FavoriteDrinkEntity): Long

    @Query("DELETE FROM favorite_drinks WHERE id = :id")
    suspend fun deleteFavorite(id: Long)

    @Transaction
    @Query("SELECT * FROM saved_comparisons ORDER BY timestamp DESC")
    fun observeComparisons(): Flow<List<SavedComparisonWithItems>>

    @Insert
    suspend fun insertComparison(comparison: SavedComparisonEntity): Long

    @Insert
    suspend fun insertItems(items: List<SavedComparisonItemEntity>)

    @Query("DELETE FROM saved_comparisons WHERE id = :id")
    suspend fun deleteComparison(id: Long)
}
