package com.example.diary.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.bodymeasurements.data.BodyMeasurementDao
import com.example.bodymeasurements.data.BodyMeasurementEntity
import com.example.favorites.data.FavoriteFoodDao
import com.example.favorites.data.FavoriteFoodEntity
import com.example.hydration.data.WaterLogDao
import com.example.hydration.data.WaterLogEntity
import com.example.routines.data.RoutineDao
import com.example.routines.data.RoutineEntity
import com.example.routines.data.RoutineExerciseEntity
import com.example.savedmeals.data.SavedMealDao
import com.example.savedmeals.data.SavedMealEntity
import com.example.savedmeals.data.SavedMealItemEntity
import com.example.weight.data.WeightEntryDao
import com.example.weight.data.WeightEntryEntity
import com.example.workoutlog.data.WorkoutExerciseEntity
import com.example.workoutlog.data.WorkoutLogDao
import com.example.workoutlog.data.WorkoutSessionEntity
import com.example.workoutlog.data.WorkoutSetEntity

@Database(
    entities = [
        DiaryEntryEntity::class,
        WorkoutSessionEntity::class,
        WorkoutExerciseEntity::class,
        WorkoutSetEntity::class,
        RoutineEntity::class,
        RoutineExerciseEntity::class,
        WeightEntryEntity::class,
        SavedMealEntity::class,
        SavedMealItemEntity::class,
        BodyMeasurementEntity::class,
        WaterLogEntity::class,
        FavoriteFoodEntity::class
    ],
    version = 8,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
        AutoMigration(from = 5, to = 6),
        AutoMigration(from = 6, to = 7),
        AutoMigration(from = 7, to = 8)
    ],
    exportSchema = true
)
abstract class UserDatabase : RoomDatabase() {

    abstract fun diaryDao(): DiaryDao
    abstract fun workoutLogDao(): WorkoutLogDao
    abstract fun routineDao(): RoutineDao
    abstract fun weightEntryDao(): WeightEntryDao
    abstract fun savedMealDao(): SavedMealDao
    abstract fun bodyMeasurementDao(): BodyMeasurementDao
    abstract fun waterLogDao(): WaterLogDao
    abstract fun favoriteFoodDao(): FavoriteFoodDao

    companion object {
        @Volatile
        private var INSTANCE: UserDatabase? = null

        val DB_CALLBACK = object : RoomDatabase.Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) {
                super.onOpen(db)
                db.execSQL("PRAGMA foreign_keys = ON")
            }
        }

        fun getDatabase(context: Context): UserDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    UserDatabase::class.java,
                    "user_data.db"
                )
                .addCallback(DB_CALLBACK)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
