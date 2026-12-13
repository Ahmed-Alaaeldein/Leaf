package com.example.healthconnect.nutrition.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Device-local Room database tracking Health Connect NutritionRecord sync state.
 *
 * Intentionally separate from [com.example.diary.data.UserDatabase] and excluded from
 * `.fitbak` backups so a restored device reconciles cleanly against its own local Health Connect store.
 */
@Database(
    entities = [NutritionSyncEntity::class],
    version = 1,
    exportSchema = true
)
abstract class HealthConnectSyncDatabase : RoomDatabase() {

    abstract fun nutritionSyncDao(): NutritionSyncDao

    companion object {
        const val DATABASE_NAME = "health_connect_sync.db"

        @Volatile
        private var INSTANCE: HealthConnectSyncDatabase? = null

        fun getDatabase(context: Context): HealthConnectSyncDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    HealthConnectSyncDatabase::class.java,
                    DATABASE_NAME
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
