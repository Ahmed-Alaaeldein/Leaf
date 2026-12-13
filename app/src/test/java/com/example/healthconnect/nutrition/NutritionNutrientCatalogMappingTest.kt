package com.example.healthconnect.nutrition

import com.example.healthconnect.nutrition.domain.HcNutrientUnit
import com.example.healthconnect.nutrition.domain.NutritionNutrientCatalogMapping
import com.example.util.NutrientDisplayNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NutritionNutrientCatalogMappingTest {

    @Test
    fun `mapped plus unmapped sets partition all 98 catalog nutrients with no overlap or missing keys`() {
        val catalogNutrients = loadCatalogNutrients()
        val catalogKeys = catalogNutrients.keys

        assertEquals(98, catalogKeys.size)
        assertEquals(catalogKeys, NutrientDisplayNames.nutrientStringResByKey.keys)

        val mapped = NutritionNutrientCatalogMapping.mappedCatalogKeys
        val unmapped = NutritionNutrientCatalogMapping.unmappedCatalogKeys

        assertEquals(38, mapped.size)
        assertEquals(60, unmapped.size)

        val overlap = mapped.intersect(unmapped)
        assertTrue("Overlap between mapped and unmapped sets: $overlap", overlap.isEmpty())

        val union = mapped + unmapped
        val missingFromPartition = catalogKeys - union
        val extraInPartition = union - catalogKeys
        assertTrue("Missing catalog keys: $missingFromPartition", missingFromPartition.isEmpty())
        assertTrue("Unexpected keys outside catalog: $extraInPartition", extraInPartition.isEmpty())
        assertEquals(98, union.size)
    }

    @Test
    fun `mapped Health Connect fields use matching catalog units`() {
        val catalogNutrients = loadCatalogNutrients()
        for ((key, field) in NutritionNutrientCatalogMapping.mappedFieldByCatalogKey) {
            val catalogUnit = catalogNutrients.getValue(key)
            val expectedCatalogUnit = when (field.unit) {
                HcNutrientUnit.KILOCALORIES -> "kcal"
                HcNutrientUnit.GRAMS -> "g"
                HcNutrientUnit.MILLIGRAMS -> "mg"
                HcNutrientUnit.MICROGRAMS -> "µg"
            }
            assertEquals("Unit mismatch for $key -> $field", expectedCatalogUnit, catalogUnit)
        }
        assertEquals(
            NutritionNutrientCatalogMapping.mappedCatalogKeys.size,
            NutritionNutrientCatalogMapping.mappedFieldByCatalogKey.values.toSet().size
        )
    }

    private fun loadCatalogNutrients(): Map<String, String> {
        val root = resolveProjectRoot()
        val jsonFile = File(root, "app/src/main/assets/foodsdata/nutrients.json")
        assertTrue("Missing nutrients.json at ${jsonFile.path}", jsonFile.isFile)
        val text = jsonFile.readText(Charsets.UTF_8)
        val blockRegex = Regex("""\{\s*"key"\s*:\s*"([^"]+)"[^}]*?"unit"\s*:\s*"([^"]+)"[^}]*?\}""")
        val map = LinkedHashMap<String, String>(98)
        for (match in blockRegex.findAll(text)) {
            map[match.groupValues[1]] = match.groupValues[2]
        }
        return map
    }

    private fun resolveProjectRoot(): File {
        var cur: File? = File(System.getProperty("user.dir") ?: ".")
        while (cur != null) {
            if (File(cur, "app/src/main/assets/foodsdata/nutrients.json").isFile) return cur
            cur = cur.parentFile
        }
        return File(System.getProperty("user.dir") ?: ".")
    }
}
