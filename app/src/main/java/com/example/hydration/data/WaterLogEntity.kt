package com.example.hydration.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "water_log",
    indices = [
        Index(value = ["date", "logged_at"])
    ]
)
data class WaterLogEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "date")
    val date: Long,

    @ColumnInfo(name = "amount_ml")
    val amountMl: Int,

    @ColumnInfo(name = "logged_at")
    val loggedAt: Long,

    @ColumnInfo(name = "label")
    val label: String? = null
)
