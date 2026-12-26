package com.example.mascuradora.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Embedded
import androidx.room.Relation

@Entity(tableName = "favorite_drinks")
data class FavoriteDrinkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val volumeMl: Double,
    val alcoholPercent: Double,
    val quantity: Int,
    val lastPriceClp: Long?,
    val priceMode: String
)

@Entity(tableName = "saved_comparisons")
data class SavedComparisonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val title: String,
    val winnerName: String,
    val winnerClpPerMl: Double
)

@Entity(
    tableName = "saved_comparison_items",
    foreignKeys = [
        ForeignKey(
            entity = SavedComparisonEntity::class,
            parentColumns = ["id"],
            childColumns = ["comparisonId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("comparisonId")]
)
data class SavedComparisonItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val comparisonId: Long,
    val position: Int,
    val drinkName: String,
    val volumeMl: Double,
    val alcoholPercent: Double,
    val quantity: Int,
    val priceMode: String,
    val enteredPriceClp: Long,
    val totalPriceClp: Long,
    val totalVolumeMl: Double,
    val clpPerMlAlcohol: Double
)

data class SavedComparisonWithItems(
    @Embedded val comparison: SavedComparisonEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "comparisonId"
    )
    val items: List<SavedComparisonItemEntity>
)
