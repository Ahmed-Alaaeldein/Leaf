package com.example.util

import com.example.R
import com.example.customfoods.domain.DEFAULT_CATEGORY_CUSTOM
import com.example.customfoods.domain.DEFAULT_CATEGORY_SUPPLEMENT
import com.example.customfoods.domain.PORTION_LABEL_ONE_SERVING
import com.example.diary.domain.formatBreakdownPortion
import com.example.recipes.domain.RECIPE_CATEGORY
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class FoodLabelDisplayTest {

    private fun resolveResFile(relativePath: String): File {
        val userDir = File(System.getProperty("user.dir") ?: ".")
        val candidates = listOf(
            File(userDir, "app/src/main/res/$relativePath"),
            File(userDir, "src/main/res/$relativePath"),
            File(userDir.parentFile ?: userDir, "app/src/main/res/$relativePath")
        )
        return candidates.firstOrNull { it.isFile }
            ?: File(userDir, "app/src/main/res/$relativePath")
    }

    private fun parseStringsXml(relativePath: String): Map<String, String> {
        val file = resolveResFile(relativePath)
        assertTrue("Missing $relativePath at ${file.absolutePath}", file.isFile)
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val result = LinkedHashMap<String, String>(nodes.length)
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            result[el.getAttribute("name")] = el.textContent ?: ""
        }
        return result
    }

    private fun lookupFromStrings(strings: Map<String, String>): (Int) -> String = { id ->
        when (id) {
            R.string.food_category_custom -> strings.getValue("food_category_custom")
            R.string.food_category_supplement -> strings.getValue("food_category_supplement")
            R.string.food_category_recipe -> strings.getValue("food_category_recipe")
            R.string.food_portion_one_serving -> strings.getValue("food_portion_one_serving")
            else -> error("Unexpected resource id $id")
        }
    }

    @Test
    fun englishStringsMatchPersistedConstantsByteForByte() {
        val enStrings = parseStringsXml("values/strings.xml")
        assertEquals(DEFAULT_CATEGORY_CUSTOM, enStrings["food_category_custom"])
        assertEquals(DEFAULT_CATEGORY_SUPPLEMENT, enStrings["food_category_supplement"])
        assertEquals(RECIPE_CATEGORY, enStrings["food_category_recipe"])
        assertEquals(PORTION_LABEL_ONE_SERVING, enStrings["food_portion_one_serving"])
    }

    @Test
    fun knownConstantsLocalizeInEnglishAndArabic() {
        val enStrings = parseStringsXml("values/strings.xml")
        val arStrings = parseStringsXml("values-ar/strings.xml")
        val enLookup = lookupFromStrings(enStrings)
        val arLookup = lookupFromStrings(arStrings)

        assertEquals(DEFAULT_CATEGORY_CUSTOM, FoodLabelDisplay.category(enLookup, DEFAULT_CATEGORY_CUSTOM))
        assertEquals(DEFAULT_CATEGORY_SUPPLEMENT, FoodLabelDisplay.category(enLookup, DEFAULT_CATEGORY_SUPPLEMENT))
        assertEquals(RECIPE_CATEGORY, FoodLabelDisplay.category(enLookup, RECIPE_CATEGORY))
        assertEquals(PORTION_LABEL_ONE_SERVING, FoodLabelDisplay.portion(enLookup, PORTION_LABEL_ONE_SERVING))
        assertEquals(PORTION_LABEL_ONE_SERVING, FoodLabelDisplay.portion(enLookup, "1 Serving"))

        val arCustom = FoodLabelDisplay.category(arLookup, DEFAULT_CATEGORY_CUSTOM)
        val arSupplement = FoodLabelDisplay.category(arLookup, DEFAULT_CATEGORY_SUPPLEMENT)
        val arRecipe = FoodLabelDisplay.category(arLookup, RECIPE_CATEGORY)
        val arOneServing = FoodLabelDisplay.portion(arLookup, PORTION_LABEL_ONE_SERVING)

        assertTrue(arCustom.isNotBlank())
        assertTrue(arSupplement.isNotBlank())
        assertTrue(arRecipe.isNotBlank())
        assertTrue(arOneServing.isNotBlank())
        assertNotEquals(DEFAULT_CATEGORY_CUSTOM, arCustom)
        assertNotEquals(DEFAULT_CATEGORY_SUPPLEMENT, arSupplement)
        assertNotEquals(RECIPE_CATEGORY, arRecipe)
        assertNotEquals(PORTION_LABEL_ONE_SERVING, arOneServing)
        assertTrue(
            "Localized Arabic '1 serving' must start with Latin digit 1 for multiplier formatting",
            arOneServing.startsWith("1")
        )
        assertEquals(arOneServing, FoodLabelDisplay.portion(arLookup, "1 Serving"))
    }

    @Test
    fun unknownLabelsPassThroughUnchangedInEnglishAndArabic() {
        val enLookup = lookupFromStrings(parseStringsXml("values/strings.xml"))
        val arLookup = lookupFromStrings(parseStringsXml("values-ar/strings.xml"))

        val unknownCategories = listOf(
            "Dairy and Egg Products",
            "Homemade Protein Blend",
            "CUSTOM_USER_TAG",
            ""
        )
        val unknownPortions = listOf(
            "g",
            "oz",
            "1 cup (240 ml)",
            "scoop",
            "2 tablets",
            ""
        )

        for (raw in unknownCategories) {
            assertNull(FoodLabelDisplay.categoryStringResOrNull(raw))
            assertEquals(raw, FoodLabelDisplay.category(enLookup, raw))
            assertEquals(raw, FoodLabelDisplay.category(arLookup, raw))
        }
        for (raw in unknownPortions) {
            assertNull(FoodLabelDisplay.portionStringResOrNull(raw))
            assertEquals(raw, FoodLabelDisplay.portion(enLookup, raw))
            assertEquals(raw, FoodLabelDisplay.portion(arLookup, raw))
        }
    }

    @Test
    fun recipeOneServingFormatsLocalizedMultiplierInBreakdown() {
        val enLookup = lookupFromStrings(parseStringsXml("values/strings.xml"))
        val arStrings = parseStringsXml("values-ar/strings.xml")
        val arLookup = lookupFromStrings(arStrings)

        val enPortion = formatBreakdownPortion(
            quantity = 1.0,
            label = FoodLabelDisplay.portion(enLookup, PORTION_LABEL_ONE_SERVING),
            grams = 250.0,
            multiplierFormat = "%1\$s × %2\$s (%3\$s g)",
            standardFormat = "%1\$s %2\$s (%3\$s g)",
            isSupplement = false
        )
        assertEquals("1 × 1 serving (250 g)", enPortion)

        val arPortion = formatBreakdownPortion(
            quantity = 1.0,
            label = FoodLabelDisplay.portion(arLookup, PORTION_LABEL_ONE_SERVING),
            grams = 250.0,
            multiplierFormat = "%1\$s × %2\$s (%3\$s g)",
            standardFormat = "%1\$s %2\$s (%3\$s g)",
            isSupplement = false
        )
        assertEquals("1 × ${arStrings.getValue("food_portion_one_serving")} (250 g)", arPortion)
    }
}
