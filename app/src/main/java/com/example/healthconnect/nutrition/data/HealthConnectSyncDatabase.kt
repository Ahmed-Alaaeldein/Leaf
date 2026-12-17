package com.example.healthconnect.nutrition.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.healthconnect.hydration.data.HydrationSyncDao
import com.example.healthconnect.hydration.data.HydrationSyncEntity

/**
 * Device-local Room database tracking Health Connect NutritionRecord and HydrationRecord sync state.
 *
 * Intentionally separate from [com.example.diary.data.UserDatabase] and excluded from
 * `.fitbak` backups so a restored device reconciles cleanly against its own local Health Connect store.
 */
@Database(
    entities = [
        NutritionSyncEntity::class,
        HydrationSyncEntity::class
    ],
    version = 2,
    autoMigrations = [
        AutoMigration(from = 1, to = 2)
    ],
    exportSchema = true
)
abstract class HealthConnectSyncDatabase : RoomDatabase() {

    abstract fun nutritionSyncDao(): NutritionSyncDao
    abstract fun hydrationSyncDao(): HydrationSyncDao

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
