package com.example.favorites.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteFoodDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: FavoriteFoodEntity)

    @Query("DELETE FROM favorite_foods WHERE food_id = :foodId")
    suspend fun deleteById(foodId: String): Int

    @Query("SELECT food_id FROM favorite_foods ORDER BY created_at DESC, food_id ASC")
    fun observeFavoriteIds(): Flow<List<String>>

    @Query("SELECT * FROM favorite_foods ORDER BY created_at DESC, food_id ASC")
    fun observeFavoritesOrdered(): Flow<List<FavoriteFoodEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_foods WHERE food_id = :foodId)")
    fun isFavorite(foodId: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_foods WHERE food_id = :foodId)")
    suspend fun existsSync(foodId: String): Boolean

    @Query("SELECT * FROM favorite_foods ORDER BY created_at DESC, food_id ASC")
    suspend fun getAllOrderedSync(): List<FavoriteFoodEntity>
}
