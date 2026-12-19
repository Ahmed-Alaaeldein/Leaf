package com.example.customfoods.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CustomFoodSearchDatabaseTest {

    private lateinit var database: CustomFoodDatabase
    private lateinit var dao: CustomFoodDao

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, CustomFoodDatabase::class.java)
            .addCallback(CustomFoodDatabase.DB_CALLBACK)
            .allowMainThreadQueries()
            .build()
        dao = database.customFoodDao()

        dao.insertCustomFood(
            CustomFoodEntity(
                id = "cf_1",
                name = "Sweet potato, cooked",
                category = "Vegetables",
                updatedAt = 100L
            )
        )
        dao.insertCustomFood(
            CustomFoodEntity(
                id = "cf_2",
                name = "Greek yogurt, plain",
                category = "Dairy",
                updatedAt = 200L
            )
        )
        dao.insertCustomFood(
            CustomFoodEntity(
                id = "cf_3",
                name = "Fresh strawberries",
                category = "Fruit",
                updatedAt = 300L
            )
        )
        dao.insertCustomFood(
            CustomFoodEntity(
                id = "cf_4",
                name = "100% pure oat_milk",
                category = "Beverages",
                updatedAt = 400L
            )
        )
        dao.insertCustomFood(
            CustomFoodEntity(
                id = "cf_5",
                name = "1000 pure oatXmilk",
                category = "Beverages",
                updatedAt = 500L
            )
        )
        dao.insertCustomFood(
            CustomFoodEntity(
                id = "cf_6",
                name = "Roasted sweet potato wedges",
                category = "Vegetables",
                updatedAt = 600L
            )
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun tokenAndSearchMatchesAnyWordOrderAndPluralStem() = runBlocking {
        assertEquals(listOf("cf_1"), dao.searchCustomFoods("cooked sweet potato").first().map { it.id })
        assertEquals(listOf("cf_1"), dao.searchCustomFoods("cooked sweet potatoes").first().map { it.id })
        assertEquals(listOf("cf_3"), dao.searchCustomFoods("berries fresh").first().map { it.id })
    }

    @Test
    fun tokenAndSearchMatchesAcrossNameAndCategory() = runBlocking {
        assertEquals(listOf("cf_6", "cf_1"), dao.searchCustomFoods("sweet vegetables").first().map { it.id })
        assertEquals(listOf("cf_2"), dao.searchCustomFoods("dairy yogurt").first().map { it.id })
    }

    @Test
    fun searchPreservesUpdatedAtDescOrderingAndEscapesLikeWildcards() = runBlocking {
        // Both cf_6 (updatedAt=600) and cf_1 (updatedAt=100) match; newer comes first
        assertEquals(listOf("cf_6", "cf_1"), dao.searchCustomFoods("sweet potatoes").first().map { it.id })

        // Literal % and _ must not act as SQLite LIKE wildcards
        assertEquals(listOf("cf_4"), dao.searchCustomFoods("100%").first().map { it.id })
        assertEquals(listOf("cf_4"), dao.searchCustomFoods("oat_milk").first().map { it.id })

        // Blank/whitespace returns all ordered by updated_at DESC
        assertEquals(
            listOf("cf_6", "cf_5", "cf_4", "cf_3", "cf_2", "cf_1"),
            dao.searchCustomFoods("   ").first().map { it.id }
        )
    }
}
