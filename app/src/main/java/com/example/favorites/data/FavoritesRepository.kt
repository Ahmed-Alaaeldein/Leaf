package com.example.favorites.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.Clock

interface FavoritesRepository {
    fun observeFavoriteIds(): Flow<Set<String>>
    fun observeFavoritesOrdered(): Flow<List<FavoriteFoodEntity>>
    fun isFavorite(foodId: String): Flow<Boolean>
    suspend fun toggleFavorite(foodId: String): Boolean
    suspend fun removeFavorite(foodId: String)
}

class DefaultFavoritesRepository(
    private val dao: FavoriteFoodDao,
    private val clock: Clock = Clock.systemUTC()
) : FavoritesRepository {

    override fun observeFavoriteIds(): Flow<Set<String>> =
        dao.observeFavoriteIds().map { it.toSet() }

    override fun observeFavoritesOrdered(): Flow<List<FavoriteFoodEntity>> =
        dao.observeFavoritesOrdered()

    override fun isFavorite(foodId: String): Flow<Boolean> =
        dao.isFavorite(foodId)

    override suspend fun toggleFavorite(foodId: String): Boolean {
        val normalized = foodId.trim()
        if (normalized.isEmpty()) return false
        return if (dao.existsSync(normalized)) {
            dao.deleteById(normalized)
            false
        } else {
            dao.insert(
                FavoriteFoodEntity(
                    foodId = normalized,
                    createdAt = clock.millis()
                )
            )
            true
        }
    }

    override suspend fun removeFavorite(foodId: String) {
        val normalized = foodId.trim()
        if (normalized.isEmpty()) return
        dao.deleteById(normalized)
    }
}

object NoOpFavoritesRepository : FavoritesRepository {
    override fun observeFavoriteIds(): Flow<Set<String>> = flowOf(emptySet())
    override fun observeFavoritesOrdered(): Flow<List<FavoriteFoodEntity>> = flowOf(emptyList())
    override fun isFavorite(foodId: String): Flow<Boolean> = flowOf(false)
    override suspend fun toggleFavorite(foodId: String): Boolean = false
    override suspend fun removeFavorite(foodId: String) {}
}
