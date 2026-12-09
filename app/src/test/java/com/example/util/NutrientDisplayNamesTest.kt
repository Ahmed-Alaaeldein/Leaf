package com.example.util

import com.example.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class NutrientDisplayNamesTest {

    private data class CatalogEntry(
        val key: String,
        val name: String,
        val unit: String,
        val group: String
    )

    private fun resolveProjectFile(relativePath: String): File {
        val userDir = File(System.getProperty("user.dir") ?: ".")
        val candidates = listOf(
            File(userDir, relativePath),
            File(userDir.parentFile ?: userDir, relativePath)
        )
        return candidates.firstOrNull { it.isFile } ?: File(userDir, relativePath)
    }

    private fun loadCatalogFromJson(): List<CatalogEntry> {
        val file = resolveProjectFile("app/src/main/assets/foodsdata/nutrients.json")
        assertTrue("Missing nutrients.json at ${file.absolutePath}", file.isFile)
        val text = file.readText(Charsets.UTF_8)
        val itemPattern = Regex("""\{\s*"key":\s*"([^"]+)",\s*"name":\s*"([^"]+)",\s*"unit":\s*"([^"]+)",\s*"group":\s*"([^"]+)"""")
        val matches = itemPattern.findAll(text).toList()
        assertEquals(98, matches.size)
        return matches.map { m ->
            CatalogEntry(
                key = m.groupValues[1],
                name = m.groupValues[2],
                unit = m.groupValues[3],
                group = m.groupValues[4]
            )
        }
    }

    private fun parseStringsXml(): Map<String, Pair<String, String>> {
        val file = resolveProjectFile("app/src/main/res/values/strings.xml")
        assertTrue("Missing strings.xml at ${file.absolutePath}", file.isFile)
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val result = LinkedHashMap<String, Pair<String, String>>(nodes.length)
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            val name = el.getAttribute("name")
            val translatable = el.getAttribute("translatable")
            val text = el.textContent ?: ""
            result[name] = text to translatable
        }
        return result
    }

    @Test
    fun t1_allCatalogKeysExistInXmlAndMatchBytes() {
        val catalog = loadCatalogFromJson()
        val strings = parseStringsXml()

        assertEquals(98, catalog.size)
        for (entry in catalog) {
            val resName = "nutrient_name_${entry.key}"
            assertTrue("Missing map key ${entry.key}", NutrientDisplayNames.nutrientStringResByKey.containsKey(entry.key))
            val pair = strings[resName]
            assertNotNull("Missing <string name=\"$resName\"> in strings.xml", pair)
            val (xmlText, translatable) = pair!!
            assertTrue("Empty string for $resName", xmlText.isNotEmpty())
            assertFalse("$resName must not have translatable=\"false\"", translatable == "false")
            assertEquals("Byte mismatch for $resName", entry.name, xmlText)
        }
    }

    @Test
    fun t2_mapHas98UniqueEntriesAndAllSixGroups() {
        val map = NutrientDisplayNames.nutrientStringResByKey
        assertEquals(98, map.size)
        assertEquals(98, map.values.toSet().size)
        assertTrue(map.values.all { it != 0 })

        val catalogGroups = loadCatalogFromJson().map { it.group }.toSet()
        assertEquals(
            setOf("General", "Vitamins", "Minerals", "Carbohydrates", "Lipids", "Protein"),
            catalogGroups
        )
        assertEquals(6, NutrientDisplayNames.groupStringResByName.size)
        for (group in catalogGroups) {
            assertNotNull("Missing group mapping for $group", NutrientDisplayNames.groupStringResOrNull(group))
        }
    }

    @Test
    fun t3_resolverKnownAndUnknownFallback() {
        val arabicStrings = mapOf(
            R.string.nutrient_name_vitamin_c_mg to "فيتامين سي",
            R.string.category_vitamins to "الفيتامينات"
        )
        val lookup: (Int) -> String = { id -> arabicStrings[id] ?: error("Unexpected id $id") }

        assertEquals("فيتامين سي", NutrientDisplayNames.nutrientName(lookup, "vitamin_c_mg", "Vitamin C"))
        assertEquals("Custom Omega-X", NutrientDisplayNames.nutrientName(lookup, "custom_omega_x", "Custom Omega-X"))
        assertEquals("الفيتامينات", NutrientDisplayNames.groupName(lookup, "Vitamins"))
        assertEquals("الفيتامينات", NutrientDisplayNames.groupName(lookup, "vitamins"))
        assertEquals("Other", NutrientDisplayNames.groupName(lookup, "Other"))
    }

    @Test
    fun t4_searchMatchesEnglishAndArabicInBothLangs() {
        val englishLookup: (Int) -> String = { id ->
            when (id) {
                R.string.nutrient_name_vitamin_c_mg -> "Vitamin C"
                R.string.nutrient_name_iron_mg -> "Iron"
                R.string.category_vitamins -> "Vitamins"
                R.string.category_minerals -> "Minerals"
                else -> ""
            }
        }
        val arabicLookup: (Int) -> String = { id ->
            when (id) {
                R.string.nutrient_name_vitamin_c_mg -> "فيتامين سي"
                R.string.nutrient_name_iron_mg -> "الحديد"
                R.string.category_vitamins -> "الفيتامينات"
                R.string.category_minerals -> "المعادن"
                else -> ""
            }
        }

        // Blank query matches
        assertTrue(NutrientDisplayNames.matchesSearch("   ", "vitamin_c_mg", "Vitamin C", "Vitamins", arabicLookup))

        // English query matches in both English and Arabic locales
        assertTrue(NutrientDisplayNames.matchesSearch("vitamin c", "vitamin_c_mg", "Vitamin C", "Vitamins", englishLookup))
        assertTrue(NutrientDisplayNames.matchesSearch("vitamin c", "vitamin_c_mg", "Vitamin C", "Vitamins", arabicLookup))
        assertTrue(NutrientDisplayNames.matchesSearch("minerals", "iron_mg", "Iron", "Minerals", arabicLookup))

        // Arabic query matches Arabic nutrient name and Arabic group name
        assertTrue(NutrientDisplayNames.matchesSearch("فيتامين", "vitamin_c_mg", "Vitamin C", "Vitamins", arabicLookup))
        assertTrue(NutrientDisplayNames.matchesSearch("الحديد", "iron_mg", "Iron", "Minerals", arabicLookup))
        assertTrue(NutrientDisplayNames.matchesSearch("المعادن", "iron_mg", "Iron", "Minerals", arabicLookup))

        // Non-matching query
        assertFalse(NutrientDisplayNames.matchesSearch("زنك", "iron_mg", "Iron", "Minerals", arabicLookup))
        assertFalse(NutrientDisplayNames.matchesSearch("zinc", "iron_mg", "Iron", "Minerals", englishLookup))
    }

    @Test
    fun t5_englishDisplayByteIdenticalAcrossScreens() {
        val catalog = loadCatalogFromJson().associateBy { it.key }
        val strings = parseStringsXml()
        val idToXmlName = NutrientDisplayNames.nutrientStringResByKey.entries.associate { (k, id) ->
            id to "nutrient_name_$k"
        } + mapOf(
            R.string.category_general to "category_general",
            R.string.category_vitamins to "category_vitamins",
            R.string.category_minerals to "category_minerals",
            R.string.category_carbohydrates to "category_carbohydrates",
            R.string.category_lipids to "category_lipids",
            R.string.category_protein to "category_protein"
        )
        val englishLookup: (Int) -> String = { id ->
            val name = idToXmlName.getValue(id)
            strings.getValue(name).first
        }

        val iron = catalog.getValue("iron_mg")
        val vitC = catalog.getValue("vitamin_c_mg")
        val sodium = catalog.getValue("sodium_mg")
        val fiber = catalog.getValue("fiber_g")
        val zinc = catalog.getValue("zinc_mg")
        val b12 = catalog.getValue("vitamin_b12_ug")

        // DayReportScreen: group header + nutrient row
        assertEquals(iron.group, NutrientDisplayNames.groupName(englishLookup, iron.group))
        assertEquals(iron.name, NutrientDisplayNames.nutrientName(englishLookup, iron.key, iron.name))

        // NutrientRadarChart: canvas axis + list row
        assertEquals(vitC.name, NutrientDisplayNames.nutrientName(englishLookup, vitC.key, vitC.name))

        // TargetsScreen: highlighted chip, category tab, row card, help sheet
        assertEquals(fiber.name, NutrientDisplayNames.nutrientName(englishLookup, fiber.key, fiber.name))
        assertEquals("Vitamins", NutrientDisplayNames.groupName(englishLookup, "Vitamins"))

        // HighlightedNutrientsDialog: item title + group subtitle
        assertEquals(b12.name, NutrientDisplayNames.nutrientName(englishLookup, b12.key, b12.name))
        assertEquals("Vitamins", NutrientDisplayNames.groupName(englishLookup, b12.group))

        // FoodDetailScreen: category header + nutrient row
        assertEquals("Minerals", NutrientDisplayNames.groupName(englishLookup, sodium.group))
        assertEquals(sodium.name, NutrientDisplayNames.nutrientName(englishLookup, sodium.key, sodium.name))

        // CustomFoodScreen: group header + micronutrient label
        assertEquals("Minerals", NutrientDisplayNames.groupName(englishLookup, zinc.group))
        assertEquals("${zinc.name} (${zinc.unit})", "${NutrientDisplayNames.nutrientName(englishLookup, zinc.key, zinc.name)} (${zinc.unit})")

        println(
            "English byte-identical samples: " +
                "DayReport=[${NutrientDisplayNames.groupName(englishLookup, iron.group)} / ${NutrientDisplayNames.nutrientName(englishLookup, iron.key, iron.name)}], " +
                "Radar=[${NutrientDisplayNames.nutrientName(englishLookup, vitC.key, vitC.name)}], " +
                "Targets=[${NutrientDisplayNames.groupName(englishLookup, "Vitamins")} / ${NutrientDisplayNames.nutrientName(englishLookup, fiber.key, fiber.name)}], " +
                "Highlighted=[${NutrientDisplayNames.nutrientName(englishLookup, b12.key, b12.name)}], " +
                "FoodDetail=[${NutrientDisplayNames.groupName(englishLookup, sodium.group)} / ${NutrientDisplayNames.nutrientName(englishLookup, sodium.key, sodium.name)}], " +
                "CustomFood=[${NutrientDisplayNames.groupName(englishLookup, zinc.group)} / ${NutrientDisplayNames.nutrientName(englishLookup, zinc.key, zinc.name)} (${zinc.unit})]"
        )
    }
}
