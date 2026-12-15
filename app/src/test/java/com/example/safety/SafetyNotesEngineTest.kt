package com.example.safety

import com.example.diary.data.MealType
import com.example.safety.domain.SafetyAdviceCode
import com.example.safety.domain.SafetyCatalogMapping
import com.example.safety.domain.SafetyEvidence
import com.example.safety.domain.SafetyIngredientEntry
import com.example.safety.domain.SafetyNotesDocument
import com.example.safety.domain.SafetyNotesEngine
import com.example.safety.domain.SafetyNotesEngine.SafetyFoodInput
import com.example.safety.domain.SafetyNotesEngine.SafetyTriggerScope
import com.example.safety.domain.SafetyNutrientEntry
import com.example.safety.domain.SafetyOrgan
import com.example.safety.domain.SafetySource
import com.example.safety.domain.SafetyTier
import com.example.safety.domain.SafetyUlMetadata
import com.example.settings.domain.Sex
import com.example.targets.domain.MacroReference
import com.example.targets.domain.ReferenceNutrient
import com.example.targets.domain.ReferenceValuesData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for [SafetyCatalogMapping] and [SafetyNotesEngine]:
 * - Official DRI limit resolution & adult fallback when profile is unset (Condition C1)
 * - Optional catalogKey precedence & unknown INFO evidence (Condition C2)
 * - Pure Diary chip rule & condition-mode gating (Condition C3)
 * - Tier math boundaries, food-only vs supplement_only isolation, retinol vs RAE, null handling,
 *   day-total aggregation, and liver watchSigns gating (Condition C4)
 */
class SafetyNotesEngineTest {

    private fun testReferenceData(): ReferenceValuesData {
        val nutrients = linkedMapOf(
            "retinol_ug" to refNutrient("retinol_ug", 2800.0, 3000.0, ulScope = "preformed_vitamin_A"),
            "vitamin_a_ug" to refNutrient("vitamin_a_ug", null, null),
            "vitamin_b3_mg" to refNutrient("vitamin_b3_mg", 30.0, 35.0, ulScope = "supplement_only"),
            "vitamin_b6_mg" to refNutrient("vitamin_b6_mg", 80.0, 100.0),
            "iron_mg" to refNutrient("iron_mg", 45.0, 45.0),
            "zinc_mg" to refNutrient("zinc_mg", 34.0, 40.0),
            "magnesium_mg" to refNutrient("magnesium_mg", 350.0, 350.0, ulScope = "supplement_only"),
            "calcium_mg" to ReferenceNutrient(
                key = "calcium_mg",
                type = "RDA",
                maleValues = mapOf("14-18" to 1300.0, "19-30" to 1000.0, "31-50" to 1000.0, "51-70" to 1000.0, "70+" to 1200.0),
                femaleValues = mapOf("14-18" to 1300.0, "19-30" to 1000.0, "31-50" to 1000.0, "51-70" to 1200.0, "70+" to 1200.0),
                maleUl = mapOf("14-18" to 3000.0, "19-30" to 2500.0, "31-50" to 2500.0, "51-70" to 2000.0, "70+" to 2000.0),
                femaleUl = mapOf("14-18" to 3000.0, "19-30" to 2500.0, "31-50" to 2500.0, "51-70" to 2000.0, "70+" to 2000.0),
                ulName = "UL",
                ulScope = null,
                note = ""
            ),
            "vitamin_d_ug" to refNutrient("vitamin_d_ug", 100.0, 100.0),
            "vitamin_c_mg" to refNutrient("vitamin_c_mg", 1800.0, 2000.0),
            "selenium_ug" to refNutrient("selenium_ug", 400.0, 400.0),
            "potassium_mg" to refNutrient("potassium_mg", null, null),
            "vitamin_e_mg" to refNutrient("vitamin_e_mg", 800.0, 1000.0, ulScope = "supplement_only")
        )
        return ReferenceValuesData(
            version = 1,
            source = "test",
            bands = listOf("14-18", "19-30", "31-50", "51-70", "70+"),
            nutrients = nutrients,
            macro = MacroReference(emptyMap(), emptyMap(), emptyMap(), ""),
            aminoAcidRdaMgPerKg = emptyMap(),
            aminoAcidPairsMgPerKg = emptyMap(),
            noReferenceValue = emptySet()
        )
    }

    private fun refNutrient(
        key: String,
        ulTeen: Double?,
        ulAdult: Double?,
        ulScope: String? = null
    ): ReferenceNutrient {
        val ulMap = if (ulTeen == null && ulAdult == null) {
            null
        } else {
            mapOf("14-18" to ulTeen, "19-30" to ulAdult, "31-50" to ulAdult, "51-70" to ulAdult, "70+" to ulAdult)
        }
        return ReferenceNutrient(
            key = key,
            type = "RDA",
            maleValues = emptyMap(),
            femaleValues = emptyMap(),
            maleUl = ulMap,
            femaleUl = ulMap,
            ulName = if (ulMap != null) "UL" else null,
            ulScope = ulScope,
            note = ""
        )
    }

    private fun sampleDocument(
        extraNutrients: List<SafetyNutrientEntry> = emptyList(),
        extraIngredients: List<SafetyIngredientEntry> = emptyList()
    ): SafetyNotesDocument {
        val src = listOf(SafetySource("NIH ODS", "https://ods.od.nih.gov/"))
        val nutrients = listOf(
            nutrientEntry("vitamin_a_retinol", "Vitamin A (preformed retinol)", listOf(SafetyOrgan.LIVER), conditionNote = "Liver disease note"),
            nutrientEntry("niacin_supplemental", "Niacin (supplements)", listOf(SafetyOrgan.LIVER), conditionNote = "Liver disease note"),
            nutrientEntry("vitamin_b6", "Vitamin B6", listOf(SafetyOrgan.NERVES), conditionNote = null),
            nutrientEntry("iron", "Iron", listOf(SafetyOrgan.LIVER, SafetyOrgan.DIGESTIVE), conditionNote = "Liver overload note"),
            nutrientEntry("zinc", "Zinc", listOf(SafetyOrgan.OTHER), conditionNote = null),
            nutrientEntry("magnesium_supplemental", "Magnesium (supplements)", listOf(SafetyOrgan.KIDNEY), conditionNote = "Kidney note"),
            nutrientEntry("calcium", "Calcium", listOf(SafetyOrgan.KIDNEY, SafetyOrgan.DIGESTIVE), conditionNote = "Kidney stone note"),
            nutrientEntry("vitamin_d", "Vitamin D", listOf(SafetyOrgan.KIDNEY), conditionNote = "Kidney note"),
            nutrientEntry("vitamin_c", "Vitamin C", listOf(SafetyOrgan.KIDNEY, SafetyOrgan.DIGESTIVE), conditionNote = "Kidney disorders note"),
            nutrientEntry("selenium", "Selenium", listOf(SafetyOrgan.OTHER, SafetyOrgan.KIDNEY), conditionNote = null),
            nutrientEntry("potassium", "Potassium", listOf(SafetyOrgan.KIDNEY, SafetyOrgan.HEART), evidence = SafetyEvidence.ODS_STATEMENT, conditionNote = "Kidney potassium note"),
            nutrientEntry("protein", "Protein", listOf(SafetyOrgan.KIDNEY), evidence = SafetyEvidence.ODS_STATEMENT, conditionNote = "Kidney protein note")
        ) + extraNutrients

        val ingredients = listOf(
            ingredientEntry("creatine", "Creatine", listOf(SafetyOrgan.KIDNEY, SafetyOrgan.LIVER), SafetyEvidence.REASSURANCE, "Kidney creatine note"),
            ingredientEntry("caffeine", "Caffeine", listOf(SafetyOrgan.HEART), SafetyEvidence.ODS_STATEMENT, null),
            ingredientEntry("bcaa", "BCAAs / leucine", listOf(SafetyOrgan.KIDNEY, SafetyOrgan.LIVER), SafetyEvidence.REASSURANCE, null),
            ingredientEntry("green_tea_extract", "Green tea extract", listOf(SafetyOrgan.LIVER), SafetyEvidence.LIVERTOX_A, "Avoid with liver disease"),
            ingredientEntry("ashwagandha", "Ashwagandha", listOf(SafetyOrgan.LIVER), SafetyEvidence.LIVERTOX_B, "Avoid with liver disease"),
            ingredientEntry("anabolic_steroids", "Anabolic steroids", listOf(SafetyOrgan.LIVER), SafetyEvidence.CASE_REPORTS_LISTING, "Avoid")
        ) + extraIngredients

        return SafetyNotesDocument(
            schemaVersion = 1,
            status = "TEST",
            disclaimer = "General information, not medical advice.",
            watchSigns = "Yellowing of skin or eyes watch signs.",
            watchSignsSources = src,
            adviceCodes = mapOf(SafetyAdviceCode.LOWER_DOSE to "Reduce the amount"),
            nutrients = nutrients,
            ingredients = ingredients
        )
    }

    private fun nutrientEntry(
        id: String,
        name: String,
        organs: List<SafetyOrgan>,
        catalogKey: String? = null,
        evidence: SafetyEvidence = SafetyEvidence.ESTABLISHED_LIMIT,
        ulValue: Double? = null,
        conditionNote: String? = null
    ) = SafetyNutrientEntry(
        id = id,
        catalogKey = catalogKey,
        name = name,
        organs = organs,
        evidence = evidence,
        ul = ulValue?.let { SafetyUlMetadata(it, "mg/day", "19+", "total", null) },
        summary = "$name summary",
        advice = emptyList(),
        conditionNote = conditionNote,
        sources = listOf(SafetySource("ODS", "https://ods.od.nih.gov/")),
        note = null
    )

    private fun ingredientEntry(
        id: String,
        name: String,
        organs: List<SafetyOrgan>,
        evidence: SafetyEvidence,
        conditionNote: String? = null
    ) = SafetyIngredientEntry(
        id = id,
        name = name,
        aliases = emptyList(),
        organs = organs,
        evidence = evidence,
        ul = null,
        summary = "$name summary",
        advice = emptyList(),
        conditionNote = conditionNote,
        sources = listOf(SafetySource("Source", "https://ncbi.nlm.nih.gov/")),
        note = null
    )

    @Test
    fun `tier math exact boundaries 49_9 none 50 caution 99_9 caution 100 high and null or zero ignored`() {
        assertEquals(SafetyTier.NONE, SafetyNotesEngine.computeRawNutrientTier(null, 100.0))
        assertEquals(SafetyTier.NONE, SafetyNotesEngine.computeRawNutrientTier(0.0, 100.0))
        assertEquals(SafetyTier.NONE, SafetyNotesEngine.computeRawNutrientTier(49.99, 100.0))
        assertEquals(SafetyTier.CAUTION, SafetyNotesEngine.computeRawNutrientTier(50.0, 100.0))
        assertEquals(SafetyTier.CAUTION, SafetyNotesEngine.computeRawNutrientTier(99.99, 100.0))
        assertEquals(SafetyTier.HIGH, SafetyNotesEngine.computeRawNutrientTier(100.0, 100.0))
        assertEquals(SafetyTier.HIGH, SafetyNotesEngine.computeRawNutrientTier(250.0, 100.0))
        assertEquals(SafetyTier.NONE, SafetyNotesEngine.computeRawNutrientTier(50.0, null))
    }

    @Test
    fun `C1 - official limits fall back to adult 19-30 when sex or age is null and honor age bands when saved`() {
        val doc = sampleDocument()
        val ref = testReferenceData()
        val calciumEntry = doc.nutrients.first { it.id == "calcium" }

        // Unset profile (sex == null && ageYears == null) falls back to adult 19-30 (2500 mg)
        val unsetProfile = SafetyNotesEngine.resolveOfficialDailyLimit("calcium_mg", calciumEntry, ref, null, null)
        assertEquals(2500.0, unsetProfile.limitAmount!!, 0.001)
        assertTrue(unsetProfile.usedFallbackAdultLimit)

        // Partial profile with age 62 still resolves age-band UL (2000 mg) because ULs do not differ by sex
        val missingSex = SafetyNotesEngine.resolveOfficialDailyLimit("calcium_mg", calciumEntry, ref, null, 62)
        assertEquals(2000.0, missingSex.limitAmount!!, 0.001)
        assertTrue(missingSex.usedFallbackAdultLimit)

        val missingAge = SafetyNotesEngine.resolveOfficialDailyLimit("calcium_mg", calciumEntry, ref, Sex.FEMALE, null)
        assertEquals(2500.0, missingAge.limitAmount!!, 0.001)
        assertTrue(missingAge.usedFallbackAdultLimit)

        // Saved profile age 60 uses 51-70 band (2000 mg)
        val senior = SafetyNotesEngine.resolveOfficialDailyLimit("calcium_mg", calciumEntry, ref, Sex.FEMALE, 60)
        assertEquals(2000.0, senior.limitAmount!!, 0.001)
        assertFalse(senior.usedFallbackAdultLimit)

        // Saved teen age 16 uses 14-18 retinol band (2800 ug)
        val retinolEntry = doc.nutrients.first { it.id == "vitamin_a_retinol" }
        val teenRetinol = SafetyNotesEngine.resolveOfficialDailyLimit("retinol_ug", retinolEntry, ref, Sex.MALE, 16)
        assertEquals(2800.0, teenRetinol.limitAmount!!, 0.001)
    }

    @Test
    fun `C2 - optional catalogKey takes precedence over id map and unknown evidence renders as INFO`() {
        val futureNutrient = nutrientEntry(
            id = "future_vit_e_entry",
            name = "Vitamin E (future)",
            organs = listOf(SafetyOrgan.OTHER),
            catalogKey = "vitamin_e_mg",
            evidence = SafetyEvidence.ESTABLISHED_LIMIT,
            conditionNote = null
        )
        val futureUnknownEvidence = nutrientEntry(
            id = "future_unknown",
            name = "Future Boron",
            organs = listOf(SafetyOrgan.OTHER),
            catalogKey = "boron_mg",
            evidence = SafetyEvidence.INFO,
            conditionNote = null
        )
        val doc = sampleDocument(extraNutrients = listOf(futureNutrient, futureUnknownEvidence))
        val ref = testReferenceData()

        assertEquals("vitamin_e_mg", SafetyCatalogMapping.resolveCatalogKey(futureNutrient))

        val eval = SafetyNotesEngine.evaluateSingleFood(
            input = SafetyFoodInput(
                foodId = "custom_1",
                isSupplement = true,
                nutrientAmounts = mapOf("vitamin_e_mg" to 600.0, "boron_mg" to 3.0)
            ),
            conditionModeEnabled = false,
            sex = Sex.MALE,
            ageYears = 30,
            referenceData = ref,
            safetyDocument = doc
        )

        val vitE = eval.triggeredNutrients.firstOrNull { it.entry.id == "future_vit_e_entry" }
        assertNotNull(vitE)
        assertEquals(SafetyTier.CAUTION, vitE!!.effectiveTier)

        val unknownEv = eval.triggeredNutrients.firstOrNull { it.entry.id == "future_unknown" }
        assertNotNull(unknownEv)
        assertTrue(unknownEv!!.isInfoNote)
        assertEquals(SafetyTier.INFO, unknownEv.effectiveTier)
    }

    @Test
    fun `C3 - pure resolveDiaryEntryChip follows CAUTION HIGH LiverTox vs ODS REASSURANCE potassium protein rules`() {
        val doc = sampleDocument()
        val byId = doc.ingredients.associateBy { it.id }

        // Empty -> null
        assertNull(SafetyNotesEngine.resolveDiaryEntryChip(emptyList(), emptyList(), conditionModeEnabled = false))

        // CAUTION nutrient -> chip OFF & HIGH chip ON
        val cautionOff = SafetyNotesEngine.resolveDiaryEntryChip(listOf(SafetyTier.CAUTION), emptyList(), false)
        assertEquals(SafetyTier.CAUTION, cautionOff?.tier)
        val cautionOn = SafetyNotesEngine.resolveDiaryEntryChip(listOf(SafetyTier.CAUTION), emptyList(), true)
        assertEquals(SafetyTier.HIGH, cautionOn?.tier)

        // Risk ingredients always produce chip
        for (riskId in listOf("green_tea_extract", "ashwagandha", "anabolic_steroids")) {
            val chipOff = SafetyNotesEngine.resolveDiaryEntryChip(emptyList(), listOf(byId.getValue(riskId)), false)
            assertNotNull("Expected chip for $riskId when condition mode OFF", chipOff)
            assertTrue(chipOff!!.hasRiskIngredient)
            assertEquals(SafetyTier.CAUTION, chipOff.tier)

            val chipOn = SafetyNotesEngine.resolveDiaryEntryChip(emptyList(), listOf(byId.getValue(riskId)), true)
            assertEquals(SafetyTier.HIGH, chipOn?.tier)
        }

        // ODS_STATEMENT (caffeine) & REASSURANCE (creatine, bcaa) & potassium/protein NEVER chip when OFF
        for (nonRiskId in listOf("caffeine", "creatine", "bcaa")) {
            assertNull(
                "No chip expected for $nonRiskId when condition mode OFF",
                SafetyNotesEngine.resolveDiaryEntryChip(emptyList(), listOf(byId.getValue(nonRiskId)), false)
            )
            val chipOn = SafetyNotesEngine.resolveDiaryEntryChip(emptyList(), listOf(byId.getValue(nonRiskId)), true)
            assertEquals(SafetyTier.INFO, chipOn?.tier)
            assertFalse(chipOn!!.hasRiskIngredient)
        }

        // Potassium / protein alone
        assertNull(SafetyNotesEngine.resolveDiaryEntryChip(emptyList(), emptyList(), conditionModeEnabled = false, hasConditionSensitiveNutrient = true))
        assertEquals(
            SafetyTier.INFO,
            SafetyNotesEngine.resolveDiaryEntryChip(emptyList(), emptyList(), conditionModeEnabled = true, hasConditionSensitiveNutrient = true)?.tier
        )
    }

    @Test
    fun `C4 - food-only meals trigger nutrients whose limit includes food while supplement_only ignores food`() {
        val doc = sampleDocument()
        val ref = testReferenceData()

        val foodOnlyMealCases = listOf(
            "iron" to ("iron_mg" to 25.0),           // 25 / 45 = 55.6%
            "zinc" to ("zinc_mg" to 22.0),           // 22 / 40 = 55%
            "calcium" to ("calcium_mg" to 1300.0),   // 1300 / 2500 = 52%
            "vitamin_c" to ("vitamin_c_mg" to 1100.0), // 1100 / 2000 = 55%
            "vitamin_b6" to ("vitamin_b6_mg" to 55.0), // 55 / 100 = 55%
            "vitamin_d" to ("vitamin_d_ug" to 55.0), // 55 / 100 = 55%
            "selenium" to ("selenium_ug" to 210.0),  // 210 / 400 = 52.5%
            "vitamin_a_retinol" to ("retinol_ug" to 1600.0) // 1600 / 3000 = 53.3%
        )

        for ((expectedId, nutrientPair) in foodOnlyMealCases) {
            val (key, amount) = nutrientPair
            val eval = SafetyNotesEngine.evaluateDay(
                entries = listOf(
                    SafetyFoodInput(
                        entryId = 1L,
                        foodId = "usda_food_1",
                        mealType = MealType.DINNER,
                        isSupplement = false,
                        nutrientAmounts = mapOf(key to amount)
                    )
                ),
                conditionModeEnabled = false,
                sex = Sex.MALE,
                ageYears = 30,
                referenceData = ref,
                safetyDocument = doc
            )
            val note = eval.triggeredNutrients.firstOrNull { it.entry.id == expectedId }
            assertNotNull("Expected food-only meal trigger for $expectedId ($key=$amount)", note)
            assertEquals(SafetyTier.CAUTION, note!!.effectiveTier)
            assertNotNull("Expected diary chip for entry 1 on $expectedId", eval.entryChipsByEntryId[1L])
        }

        // supplement_only nutrients MUST ignore non-supplement food even at 200% of UL
        val foodNiacinMgEval = SafetyNotesEngine.evaluateDay(
            entries = listOf(
                SafetyFoodInput(
                    entryId = 2L,
                    foodId = "usda_tuna_spinach",
                    mealType = MealType.LUNCH,
                    isSupplement = false,
                    nutrientAmounts = mapOf("vitamin_b3_mg" to 80.0, "magnesium_mg" to 700.0)
                )
            ),
            conditionModeEnabled = false,
            sex = Sex.MALE,
            ageYears = 30,
            referenceData = ref,
            safetyDocument = doc
        )
        assertTrue(foodNiacinMgEval.triggeredNutrients.isEmpty())
        assertTrue(foodNiacinMgEval.entryChipsByEntryId.isEmpty())

        // Supplement entries trigger niacin_supplemental & magnesium_supplemental
        val suppEval = SafetyNotesEngine.evaluateDay(
            entries = listOf(
                SafetyFoodInput(
                    entryId = 3L,
                    foodId = "custom_supp_1",
                    mealType = MealType.BREAKFAST,
                    isSupplement = true,
                    nutrientAmounts = mapOf("vitamin_b3_mg" to 35.0, "magnesium_mg" to 200.0)
                )
            ),
            conditionModeEnabled = false,
            sex = Sex.MALE,
            ageYears = 30,
            referenceData = ref,
            safetyDocument = doc
        )
        assertEquals(
            SafetyTier.HIGH,
            suppEval.triggeredNutrients.first { it.entry.id == "niacin_supplemental" }.effectiveTier
        )
        assertEquals(
            SafetyTier.CAUTION,
            suppEval.triggeredNutrients.first { it.entry.id == "magnesium_supplemental" }.effectiveTier
        )
    }

    @Test
    fun `vitamin_a_retinol triggers only on retinol_ug and ignores vitamin_a_ug RAE`() {
        val doc = sampleDocument()
        val ref = testReferenceData()

        val betaCaroteneOnly = SafetyNotesEngine.evaluateSingleFood(
            input = SafetyFoodInput(
                foodId = "carrots",
                isSupplement = true,
                nutrientAmounts = mapOf("vitamin_a_ug" to 9000.0)
            ),
            conditionModeEnabled = false,
            sex = null,
            ageYears = null,
            referenceData = ref,
            safetyDocument = doc
        )
        assertTrue(betaCaroteneOnly.triggeredNutrients.isEmpty())
    }

    @Test
    fun `meal summation and day total aggregation trigger across sub-50 meals without counting missing nutrients`() {
        val doc = sampleDocument()
        val ref = testReferenceData()

        // Three meals each below 50% (< 1000 mg calcium) summing to >= 100% (2500 mg) for the day
        val dayEval = SafetyNotesEngine.evaluateDay(
            entries = listOf(
                SafetyFoodInput(10L, "f1", MealType.BREAKFAST, false, mapOf("calcium_mg" to 900.0)),
                SafetyFoodInput(11L, "f2", MealType.LUNCH, false, mapOf("calcium_mg" to 900.0)),
                SafetyFoodInput(12L, "f3", MealType.DINNER, false, mapOf("calcium_mg" to 800.0)),
                SafetyFoodInput(13L, "f4", MealType.SNACKS, false, mapOf("calcium_mg" to null))
            ),
            conditionModeEnabled = false,
            sex = null,
            ageYears = null,
            referenceData = ref,
            safetyDocument = doc
        )

        val calciumNote = dayEval.triggeredNutrients.firstOrNull { it.entry.id == "calcium" }
        assertNotNull(calciumNote)
        assertEquals(SafetyTier.HIGH, calciumNote!!.effectiveTier)
        assertEquals(setOf(SafetyTriggerScope.DAY_TOTAL), calciumNote.scopes)
        assertEquals(2600.0, calciumNote.dayTotalAmount!!, 0.001)
        // Individual meals were <50%, so diary chips on individual entries stay absent
        assertTrue(dayEval.entryChipsByEntryId.isEmpty())

        // Two items in the SAME meal combine to cross 50% (CAUTION)
        val mealSumEval = SafetyNotesEngine.evaluateDay(
            entries = listOf(
                SafetyFoodInput(20L, "f1", MealType.DINNER, false, mapOf("zinc_mg" to 12.0)),
                SafetyFoodInput(21L, "f2", MealType.DINNER, true, mapOf("zinc_mg" to 12.0)) // meal total = 24/40 = 60%
            ),
            conditionModeEnabled = false,
            sex = Sex.MALE,
            ageYears = 30,
            referenceData = ref,
            safetyDocument = doc
        )
        val zincNote = mealSumEval.triggeredNutrients.first { it.entry.id == "zinc" }
        assertEquals(SafetyTier.CAUTION, zincNote.effectiveTier)
        assertTrue(SafetyTriggerScope.MEAL in zincNote.scopes)
        assertEquals(SafetyTier.CAUTION, mealSumEval.entryChipsByEntryId[20L]?.tier)
        assertEquals(SafetyTier.CAUTION, mealSumEval.entryChipsByEntryId[21L]?.tier)
    }

    @Test
    fun `condition mode elevates CAUTION to HIGH, surfaces conditionNote, enables potassium and protein, and gates liver watchSigns`() {
        val doc = sampleDocument()
        val ref = testReferenceData()

        val entries = listOf(
            SafetyFoodInput(
                entryId = 100L,
                foodId = "salmon",
                mealType = MealType.DINNER,
                isSupplement = false,
                nutrientAmounts = mapOf("vitamin_d_ug" to 60.0, "potassium_mg" to 500.0, "protein_g" to 30.0)
            ),
            SafetyFoodInput(
                entryId = 101L,
                foodId = "b6_supp",
                mealType = MealType.DINNER,
                isSupplement = true,
                nutrientAmounts = mapOf("vitamin_b6_mg" to 60.0)
            )
        )

        // OFF: vitamin_d + vitamin_b6 are CAUTION, no liver watchSigns, no potassium/protein notes, no conditionNote
        val off = SafetyNotesEngine.evaluateDay(entries, false, Sex.MALE, 30, ref, doc)
        assertEquals(2, off.triggeredNutrients.size)
        assertTrue(off.triggeredNutrients.all { it.effectiveTier == SafetyTier.CAUTION && it.activeConditionNote == null })
        assertFalse(off.showWatchSigns)
        assertNull(off.watchSigns)

        // ON: vitamin_d + vitamin_b6 elevated to HIGH; potassium & protein INFO appear with conditionNotes
        val on = SafetyNotesEngine.evaluateDay(entries, true, Sex.MALE, 30, ref, doc)
        val vitD = on.triggeredNutrients.first { it.entry.id == "vitamin_d" }
        val vitB6 = on.triggeredNutrients.first { it.entry.id == "vitamin_b6" }
        val pot = on.triggeredNutrients.firstOrNull { it.entry.id == "potassium" }
        val pro = on.triggeredNutrients.firstOrNull { it.entry.id == "protein" }
        assertEquals(SafetyTier.HIGH, vitD.effectiveTier)
        assertEquals("Kidney note", vitD.activeConditionNote)
        assertEquals(SafetyTier.HIGH, vitB6.effectiveTier)
        assertNull(vitB6.activeConditionNote)
        assertEquals(SafetyTier.INFO, pot?.effectiveTier)
        assertEquals("Kidney potassium note", pot?.activeConditionNote)
        assertEquals(SafetyTier.INFO, pro?.effectiveTier)
        assertEquals("Kidney protein note", pro?.activeConditionNote)
        assertFalse(on.showWatchSigns)

        // Tagged liver ingredient triggers watchSigns
        val withLiverHerb = SafetyNotesEngine.evaluateDay(
            entries = listOf(
                SafetyFoodInput(
                    entryId = 102L,
                    foodId = "custom_herb",
                    mealType = MealType.BREAKFAST,
                    isSupplement = true,
                    nutrientAmounts = emptyMap(),
                    ingredientTagIds = setOf("ashwagandha")
                )
            ),
            conditionModeEnabled = false,
            sex = Sex.MALE,
            ageYears = 30,
            referenceData = ref,
            safetyDocument = doc
        )
        assertTrue(withLiverHerb.showWatchSigns)
        assertNotNull(withLiverHerb.watchSigns)
        assertEquals(1, withLiverHerb.watchSignsSources.size)
        assertEquals(SafetyTier.CAUTION, withLiverHerb.entryChipsByEntryId[102L]?.tier)
    }
}
