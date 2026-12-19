package com.example.favorites.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorite_foods")
data class FavoriteFoodEntity(
    @PrimaryKey
    @ColumnInfo(name = "food_id")
    val foodId: String,

    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
