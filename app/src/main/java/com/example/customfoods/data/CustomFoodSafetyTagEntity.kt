package com.example.customfoods.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "custom_food_safety_tags",
    primaryKeys = ["food_id", "tag_id"],
    foreignKeys = [
        ForeignKey(
            entity = CustomFoodEntity::class,
            parentColumns = ["id"],
            childColumns = ["food_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("food_id")]
)
data class CustomFoodSafetyTagEntity(
    @ColumnInfo(name = "food_id")
    val foodId: String,

    @ColumnInfo(name = "tag_id")
    val tagId: String
)
