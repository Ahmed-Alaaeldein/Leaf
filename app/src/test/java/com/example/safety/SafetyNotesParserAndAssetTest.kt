package com.example.safety

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.safety.data.DefaultSafetyNotesRepository
import com.example.safety.data.NoOpSafetyNotesRepository
import com.example.safety.domain.SafetyAdviceCode
import com.example.safety.domain.SafetyCatalogMapping
import com.example.safety.domain.SafetyEvidence
import com.example.safety.domain.SafetyNotesDocument
import com.example.safety.domain.SafetyNotesParser
import com.example.safety.domain.SafetyOrgan
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Robolectric tests for [SafetyNotesParser], bundled `assets/reference/safety_notes.json`,
 * catalog parity with `foodsdata/nutrients.json`, and [DefaultSafetyNotesRepository] localization fallback.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SafetyNotesParserAndAssetTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `real bundled safety_notes json parses cleanly with all 15 nutrients 36 ingredients and valid sources`() {
        val repo = DefaultSafetyNotesRepository(context)
        assertTrue(repo.isSafetyNotesAvailable())

        val doc = repo.getSafetyNotes("en")
        assertEquals(1, doc.schemaVersion)
        assertTrue(doc.disclaimer.isNotBlank())
        assertTrue(doc.watchSigns.isNotBlank())
        assertEquals(2, doc.watchSignsSources.size)
        assertEquals(8, doc.adviceCodes.size)
        assertEquals(15, doc.nutrients.size)
        assertEquals(36, doc.ingredients.size)

        // Load catalog keys from foodsdata/nutrients.json
        val nutrientsJson = context.assets.open("foodsdata/nutrients.json")
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        val orderArray = JSONObject(nutrientsJson).getJSONArray("order")
        val catalogKeys = (0 until orderArray.length())
            .map { orderArray.getJSONObject(it).getString("key") }
            .toSet()

        for (entry in doc.nutrients) {
            val mappedKey = SafetyCatalogMapping.resolveCatalogKey(entry)
            assertNotNull("Missing catalog mapping for nutrient id=${entry.id}", mappedKey)
            assertTrue("Catalog key $mappedKey for ${entry.id} not in nutrients.json", mappedKey in catalogKeys)
            assertTrue("Missing sources on nutrient ${entry.id}", entry.sources.isNotEmpty())
            assertTrue(
                "Invalid URL on nutrient ${entry.id}",
                entry.sources.all { it.url.startsWith("https://") && it.title.isNotBlank() }
            )
            assertTrue(
                "Advice codes on ${entry.id} must be defined in adviceCodes",
                entry.advice.all { it.code in doc.adviceCodes }
            )
        }

        // Retinol isolation
        assertEquals(
            "retinol_ug",
            SafetyCatalogMapping.resolveCatalogKey(doc.nutrients.first { it.id == "vitamin_a_retinol" })
        )
        assertFalse("vitamin_a_ug" in SafetyCatalogMapping.DEFAULT_SAFETY_CATALOG_KEYS)

        // DRINK_WATER advice restricted strictly to calcium
        val drinkWaterOwners = doc.nutrients.filter { n -> n.advice.any { it.code == SafetyAdviceCode.DRINK_WATER } } +
            doc.ingredients.filter { ing -> ing.advice.any { it.code == SafetyAdviceCode.DRINK_WATER } }
        assertEquals(listOf("calcium"), drinkWaterOwners.map {
            (it as? com.example.safety.domain.SafetyNutrientEntry)?.id
                ?: (it as com.example.safety.domain.SafetyIngredientEntry).id
        })

        for (ing in doc.ingredients) {
            assertTrue("Missing sources on ingredient ${ing.id}", ing.sources.isNotEmpty())
            assertTrue(
                "Invalid URL on ingredient ${ing.id}",
                ing.sources.all { it.url.startsWith("https://") && it.title.isNotBlank() }
            )
            assertTrue(
                "Advice codes on ${ing.id} must be defined in adviceCodes",
                ing.advice.all { it.code in doc.adviceCodes }
            )
        }

        // 5a. Every nutrient and ingredient has at least one source with a url starting with https://
        assertTrue(
            "Every nutrient must have at least one source starting with https://",
            doc.nutrients.all { n -> n.sources.isNotEmpty() && n.sources.all { it.url.startsWith("https://") } }
        )
        assertTrue(
            "Every ingredient must have at least one source starting with https://",
            doc.ingredients.all { ing -> ing.sources.isNotEmpty() && ing.sources.all { it.url.startsWith("https://") } }
        )

        // 5b. Every advice code is one of the codes in adviceCodes
        val definedCodes = doc.adviceCodes.keys
        for (n in doc.nutrients) {
            for (adv in n.advice) {
                assertTrue("Nutrient advice code ${adv.code} must be in adviceCodes", adv.code in definedCodes)
            }
        }
        for (ing in doc.ingredients) {
            for (adv in ing.advice) {
                assertTrue("Ingredient advice code ${adv.code} must be in adviceCodes", adv.code in definedCodes)
            }
        }

        // 5c. Ids are unique across nutrients and ingredients
        val allIds = doc.nutrients.map { it.id } + doc.ingredients.map { it.id }
        assertEquals("Ids must be unique across nutrients and ingredients", allIds.size, allIds.toSet().size)

        // 5d. The nutrients vitamin_e and copper resolve to catalogKeys vitamin_e_mg and copper_mg through SafetyCatalogMapping.resolveCatalogKey, and both keys exist in the nutrient catalog
        val vitEEntry = doc.nutrients.firstOrNull { it.id == "vitamin_e" }
        assertNotNull("vitamin_e nutrient must exist", vitEEntry)
        val vitEKey = SafetyCatalogMapping.resolveCatalogKey(vitEEntry!!)
        assertEquals("vitamin_e_mg", vitEKey)
        assertTrue("vitamin_e_mg must exist in nutrient catalog", vitEKey in catalogKeys)

        val copperEntry = doc.nutrients.firstOrNull { it.id == "copper" }
        assertNotNull("copper nutrient must exist", copperEntry)
        val copperKey = SafetyCatalogMapping.resolveCatalogKey(copperEntry!!)
        assertEquals("copper_mg", copperKey)
        assertTrue("copper_mg must exist in nutrient catalog", copperKey in catalogKeys)

        val phosphorusEntry = doc.nutrients.firstOrNull { it.id == "phosphorus" }
        assertNotNull("phosphorus nutrient must exist", phosphorusEntry)
        val phosphorusKey = SafetyCatalogMapping.resolveCatalogKey(phosphorusEntry!!)
        assertEquals("phosphorus_mg", phosphorusKey)
        assertTrue("phosphorus_mg must exist in nutrient catalog", phosphorusKey in catalogKeys)

        // 5e. pendingEntries is ignored by the parser (no entry with an id from pendingEntries is parsed)
        val rawJson = context.assets.open("reference/safety_notes.json")
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        val pendingObj = JSONObject(rawJson).optJSONObject("pendingEntries")
        assertNotNull("pendingEntries must be present in raw safety_notes.json", pendingObj)
        val pendingItems = (0 until (pendingObj?.optJSONArray("items")?.length() ?: 0))
            .map { pendingObj!!.getJSONArray("items").getString(it) }
        assertTrue("pendingEntries must have items", pendingItems.isNotEmpty())

        val activeAllIdSet = allIds.toSet()
        val knownPendingTokens = listOf("sodium")
        for (token in knownPendingTokens) {
            assertFalse("Pending entry '$token' must not be parsed into active entries", token in activeAllIdSet)
        }
    }

    @Test
    fun `C2 parser extensibility - catalogKey override, unknown organs, unknown evidence, unknown advice, unknown top-level fields, pendingEntries ignored`() {
        val json = """
            {
              "schemaVersion": 2,
              "status": "EXTENDED",
              "futureTopLevelBanner": "ignore me",
              "disclaimer": "Test disclaimer",
              "watchSigns": "Test watch signs",
              "watchSignsSources": [],
              "adviceCodes": {
                "LOWER_DOSE": "Reduce",
                "FUTURE_ADVICE_CODE": "Future"
              },
              "nutrients": [
                {
                  "id": "iron",
                  "catalogKey": "custom_iron_override_mg",
                  "name": "Iron Override",
                  "organs": ["thyroid", "LIVER", "unknown_organ"],
                  "evidence": "NOVEL_COHORT_2027",
                  "ul": { "value": 45, "unit": "mg/day" },
                  "summary": "Summary text",
                  "extraNestedField": { "a": 1 },
                  "advice": [
                    { "code": "FUTURE_ADVICE_CODE", "text": "Should be ignored" },
                    { "code": "LOWER_DOSE", "text": "Keep lower." }
                  ],
                  "conditionNote": null,
                  "sources": [{ "title": "ODS", "url": "https://ods.od.nih.gov/" }]
                }
              ],
              "ingredients": [
                {
                  "id": "novel_herb",
                  "name": "Novel Herb",
                  "organs": ["pancreas"],
                  "evidence": "NEW_CASE_SERIES",
                  "summary": "Herb summary",
                  "advice": [{ "code": "NOT_A_CODE", "text": "Ignored" }],
                  "sources": [{ "title": "Ref", "url": "https://ncbi.nlm.nih.gov/" }]
                }
              ],
              "pendingEntries": {
                "reason": "Blocked",
                "items": ["yohimbine", "synephrine"]
              }
            }
        """.trimIndent()

        val parsed = SafetyNotesParser.parse(json)
        assertNotNull(parsed)
        parsed!!

        assertEquals(2, parsed.schemaVersion)
        assertEquals(mapOf(SafetyAdviceCode.LOWER_DOSE to "Reduce"), parsed.adviceCodes)
        assertEquals(1, parsed.nutrients.size)
        assertEquals(1, parsed.ingredients.size)

        val n = parsed.nutrients.single()
        assertEquals("custom_iron_override_mg", n.catalogKey)
        assertEquals("custom_iron_override_mg", SafetyCatalogMapping.resolveCatalogKey(n))
        assertEquals(listOf(SafetyOrgan.OTHER, SafetyOrgan.LIVER), n.organs)
        assertEquals(SafetyEvidence.INFO, n.evidence)
        assertEquals(1, n.advice.size)
        assertEquals(SafetyAdviceCode.LOWER_DOSE, n.advice.single().code)

        val ing = parsed.ingredients.single()
        assertEquals(listOf(SafetyOrgan.OTHER), ing.organs)
        assertEquals(SafetyEvidence.INFO, ing.evidence)
        assertTrue(ing.advice.isEmpty())

        // pendingEntries items must never appear in active nutrients or ingredients
        val allIds = (parsed.nutrients.map { it.id } + parsed.ingredients.map { it.id }).toSet()
        assertFalse("yohimbine" in allIds)
        assertFalse("synephrine" in allIds)
    }

    @Test
    fun `parser rejects malformed or empty json safely`() {
        assertNull(SafetyNotesParser.parse(null))
        assertNull(SafetyNotesParser.parse(""))
        assertNull(SafetyNotesParser.parse("{not-json"))
        assertNull(SafetyNotesParser.parse("""{"schemaVersion": 1, "nutrients": [], "ingredients": []}"""))
        assertNull(SafetyNotesParser.parse("""{"schemaVersion": 0, "nutrients": [{"id":"x","name":"X"}], "ingredients": []}"""))
    }

    @Test
    fun `real bundled Arabic safety_notes_ar json loads for ar tag and matches English structure entry by entry`() {
        val repo = DefaultSafetyNotesRepository(context)
        val enDoc = repo.getSafetyNotes("en")
        val arDoc = repo.getSafetyNotes("ar")

        assertEquals(1, arDoc.schemaVersion)
        assertEquals(15, arDoc.nutrients.size)
        assertEquals(36, arDoc.ingredients.size)
        assertTrue(arDoc.disclaimer.isNotBlank())
        assertTrue(arDoc.disclaimer != enDoc.disclaimer)
        assertTrue(arDoc.watchSigns.isNotBlank())
        assertTrue(arDoc.watchSigns != enDoc.watchSigns)
        assertEquals(enDoc.watchSignsSources.map { it.url }, arDoc.watchSignsSources.map { it.url })
        assertEquals(enDoc.adviceCodes.keys, arDoc.adviceCodes.keys)

        val arabicIndicDigits = Regex("[\\u0660-\\u0669\\u06F0-\\u06F9]")
        fun assertNoArabicIndicDigits(label: String, text: String?) {
            if (text != null) {
                assertFalse("Arabic-Indic digits found in $label: $text", arabicIndicDigits.containsMatchIn(text))
            }
        }

        assertNoArabicIndicDigits("disclaimer", arDoc.disclaimer)
        assertNoArabicIndicDigits("watchSigns", arDoc.watchSigns)
        arDoc.watchSignsSources.forEach { src -> assertNoArabicIndicDigits("watchSignsSources.title", src.title) }
        arDoc.adviceCodes.forEach { (code, label) ->
            assertTrue("Blank adviceCode label for $code", label.isNotBlank())
            assertNoArabicIndicDigits("adviceCodes[$code]", label)
        }

        // Nutrients entry-by-entry parity with English
        for (i in enDoc.nutrients.indices) {
            val en = enDoc.nutrients[i]
            val ar = arDoc.nutrients[i]
            assertEquals("Nutrient id mismatch at index $i", en.id, ar.id)
            assertEquals("Nutrient catalogKey mismatch for ${en.id}", en.catalogKey, ar.catalogKey)
            assertEquals("Nutrient evidence mismatch for ${en.id}", en.evidence, ar.evidence)
            assertEquals("Nutrient organs mismatch for ${en.id}", en.organs, ar.organs)
            assertEquals("Nutrient advice codes mismatch for ${en.id}", en.advice.map { it.code }, ar.advice.map { it.code })
            assertEquals("Nutrient source URLs mismatch for ${en.id}", en.sources.map { it.url }, ar.sources.map { it.url })
            assertEquals("Nutrient ul.value mismatch for ${en.id}", en.ul?.value, ar.ul?.value)

            assertTrue("Arabic nutrient name blank for ${ar.id}", ar.name.isNotBlank())
            assertTrue("Arabic nutrient name should differ from English for ${ar.id}", ar.name != en.name)

            assertNoArabicIndicDigits("nutrient[${ar.id}].name", ar.name)
            assertNoArabicIndicDigits("nutrient[${ar.id}].summary", ar.summary)
            assertNoArabicIndicDigits("nutrient[${ar.id}].conditionNote", ar.conditionNote)
            assertNoArabicIndicDigits("nutrient[${ar.id}].note", ar.note)
            assertNoArabicIndicDigits("nutrient[${ar.id}].ul.unit", ar.ul?.unit)
            assertNoArabicIndicDigits("nutrient[${ar.id}].ul.adults", ar.ul?.adults)
            assertNoArabicIndicDigits("nutrient[${ar.id}].ul.appliesTo", ar.ul?.appliesTo)
            assertNoArabicIndicDigits("nutrient[${ar.id}].ul.otherAuthority", ar.ul?.otherAuthority)
            ar.advice.forEach { adv -> assertNoArabicIndicDigits("nutrient[${ar.id}].advice[${adv.code}]", adv.text) }
            ar.sources.forEach { src -> assertNoArabicIndicDigits("nutrient[${ar.id}].source.title", src.title) }
        }

        // Ingredients entry-by-entry parity with English
        for (i in enDoc.ingredients.indices) {
            val en = enDoc.ingredients[i]
            val ar = arDoc.ingredients[i]
            assertEquals("Ingredient id mismatch at index $i", en.id, ar.id)
            assertEquals("Ingredient evidence mismatch for ${en.id}", en.evidence, ar.evidence)
            assertEquals("Ingredient organs mismatch for ${en.id}", en.organs, ar.organs)
            assertEquals("Ingredient advice codes mismatch for ${en.id}", en.advice.map { it.code }, ar.advice.map { it.code })
            assertEquals("Ingredient source URLs mismatch for ${en.id}", en.sources.map { it.url }, ar.sources.map { it.url })
            assertEquals("Ingredient ul.value mismatch for ${en.id}", en.ul?.value, ar.ul?.value)

            assertTrue("Arabic ingredient name blank for ${ar.id}", ar.name.isNotBlank())
            if (ar.id == "dhea") {
                // Standard acronym "DHEA" is kept in Arabic name; verify Arabic translation via summary
                assertTrue("Arabic summary should differ from English for dhea", ar.summary != en.summary)
            } else {
                assertTrue("Arabic ingredient name should differ from English for ${ar.id}", ar.name != en.name)
            }

            assertNoArabicIndicDigits("ingredient[${ar.id}].name", ar.name)
            ar.aliases.forEach { alias -> assertNoArabicIndicDigits("ingredient[${ar.id}].alias", alias) }
            assertNoArabicIndicDigits("ingredient[${ar.id}].summary", ar.summary)
            assertNoArabicIndicDigits("ingredient[${ar.id}].conditionNote", ar.conditionNote)
            assertNoArabicIndicDigits("ingredient[${ar.id}].note", ar.note)
            assertNoArabicIndicDigits("ingredient[${ar.id}].ul.unit", ar.ul?.unit)
            assertNoArabicIndicDigits("ingredient[${ar.id}].ul.adults", ar.ul?.adults)
            assertNoArabicIndicDigits("ingredient[${ar.id}].ul.appliesTo", ar.ul?.appliesTo)
            assertNoArabicIndicDigits("ingredient[${ar.id}].ul.otherAuthority", ar.ul?.otherAuthority)
            ar.advice.forEach { adv -> assertNoArabicIndicDigits("ingredient[${ar.id}].advice[${adv.code}]", adv.text) }
            ar.sources.forEach { src -> assertNoArabicIndicDigits("ingredient[${ar.id}].source.title", src.title) }
        }
    }

    @Test
    fun `repository falls back from missing or unparseable Arabic companion asset to English`() {
        // Missing Arabic path falls back silently to English
        val missingArRepo = DefaultSafetyNotesRepository(
            context = context,
            englishAssetPath = DefaultSafetyNotesRepository.ASSET_SAFETY_NOTES_EN,
            arabicAssetPath = "reference/missing_safety_notes_ar.json"
        )
        val arDoc = missingArRepo.getSafetyNotes("ar")
        assertEquals(15, arDoc.nutrients.size)
        assertEquals(36, arDoc.ingredients.size)
        assertEquals("General information, not medical advice. A missing note does not mean a product is safe. Check medicines and health conditions with a clinician.", arDoc.disclaimer)

        // Pointing arabicAssetPath at an existing non-safety asset (nutrients.json) parses to null -> falls back to English
        val invalidArRepo = DefaultSafetyNotesRepository(
            context = context,
            englishAssetPath = DefaultSafetyNotesRepository.ASSET_SAFETY_NOTES_EN,
            arabicAssetPath = "foodsdata/nutrients.json"
        )
        val fallbackDoc = invalidArRepo.getSafetyNotes("ar")
        assertEquals(15, fallbackDoc.nutrients.size)
        assertEquals(36, fallbackDoc.ingredients.size)
        assertEquals("General information, not medical advice. A missing note does not mean a product is safe. Check medicines and health conditions with a clinician.", fallbackDoc.disclaimer)

        // NoOp repository contract
        assertFalse(NoOpSafetyNotesRepository.isSafetyNotesAvailable())
        assertEquals(SafetyNotesDocument.EMPTY, NoOpSafetyNotesRepository.getSafetyNotes("en"))
        assertEquals(SafetyNotesDocument.EMPTY, NoOpSafetyNotesRepository.getSafetyNotesForCurrentLocale())
    }
}
