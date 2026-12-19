package com.example.foods.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FoodsFtsPluralSearchDatabaseTest {

    private lateinit var database: FoodDatabase
    private lateinit var dao: FoodDao
    private lateinit var repository: DefaultFoodsRepository

    private val srLegacyCookedId = "USDA_SR_LEGACY:168483"
    private val foundationRawId = "USDA_FOUNDATION:2346404"

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, FoodDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.foodDao()
        repository = DefaultFoodsRepository(context, database)

        val cookedDesc = "Sweet potato, cooked, baked in skin, flesh, without salt"
        val rawDesc = "Sweet potatoes, orange flesh, without skin, raw"

        dao.insertFoods(
            listOf(
                FoodEntity(
                    id = srLegacyCookedId,
                    description = cookedDesc,
                    category = "Vegetables and Vegetable Products",
                    source = "USDA_SR_LEGACY"
                ),
                FoodEntity(
                    id = foundationRawId,
                    description = rawDesc,
                    category = "Vegetables and Vegetable Products",
                    source = "USDA_FOUNDATION"
                )
            )
        )
        dao.insertFoodsFts(
            listOf(
                FoodFtsEntity(foodId = srLegacyCookedId, description = cookedDesc),
                FoodFtsEntity(foodId = foundationRawId, description = rawDesc)
            )
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun pluralAndReorderedSweetPotatoQueriesReturnSrLegacy168483() = runBlocking {
        val queries = listOf(
            "sweet potatoes cooked",
            "sweet potato cooked",
            "cooked sweet potatoes",
            "sweet potatoes"
        )
        for (query in queries) {
            val ids = repository.searchFoods(query).first().map { it.id }
            assertTrue("Expected $srLegacyCookedId for '$query', got $ids", srLegacyCookedId in ids)
        }
    }

    @Test
    fun sweetPotatoReturnsBothSrLegacyAndFoundation() = runBlocking {
        val ids = repository.searchFoods("sweet potato").first().map { it.id }.toSet()
        assertEquals(setOf(srLegacyCookedId, foundationRawId), ids)
    }
}
