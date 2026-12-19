package com.example.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Pure JVM parity test verifying `app/src/main/res/values-ar/strings.xml`
 * against `app/src/main/res/values/strings.xml`.
 */
class ArabicStringsParityTest {

    private data class StringEntry(
        val name: String,
        val value: String,
        val translatable: Boolean,
        val formatted: String,
        val rawInnerXml: String
    )

    private data class PluralEntry(
        val name: String,
        val items: Map<String, String>
    )

    private val placeholderRegex = Regex("""%(?:\d+\$)?[-#+0,]*\d*(?:\.\d+)?[a-zA-Z%]""")
    private val nonPositionalRegex = Regex("""%(?!\d+\$)[-#+0,]*\d*(?:\.\d+)?[a-zA-Z]""")
    private val arabicDigitsRegex = Regex("""[\u0660-\u0669\u06F0-\u06F9]""")

    private val skippedExactKeys = setOf(
        "app_name",
        "license_ofl_1_1"
    )

    private val skippedPrefixes = listOf(
        "nutrient_name_",
        "category_",
        "muscle_region_",
        "diagnostics_",
        "export_pdf_obs_"
    )

    private val directionalSymbolKeys = setOf(
        "foods_my_foods_arrow"
    )

    private val requiredArabicPluralQuantities = setOf(
        "one",
        "two",
        "few",
        "many",
        "other"
    )

    @Test
    fun arabicXmlWellFormedAndEscapingValid() {
        val paths = listOf(
            "values-ar/strings.xml",
            "values-ar/nutrient_names.xml",
            "values-ar/pdf_observations.xml",
            "values-ar/pdf_report_strings.xml",
            "values-ar/body_measurements_strings.xml",
            "values-ar/hc_nutrition_strings.xml",
            "values-ar/safety_strings.xml",
            "values-ar/hydration_strings.xml",
            "values-ar/export_csv_strings.xml",
            "values-ar/hc_hydration_strings.xml",
            "values-ar/liquid_glass_strings.xml",
            "values-ar/favorites_strings.xml"
        )
        for (relPath in paths) {
            val file = resolveResFile(relPath)
            assertTrue("Missing ${file.path}", file.isFile)
            assertXmlAndEscapingValid(file.readText(Charsets.UTF_8), relPath)
        }
    }

    @Test
    fun arabicKeysExistInEnglishAndRespectSkipList() {
        val enDoc = parseDocument(resolveResFile("values/strings.xml"))
        val arStringsFile = resolveResFile("values-ar/strings.xml")
        val nutrientNamesFile = resolveResFile("values-ar/nutrient_names.xml")
        val pdfObsFile = resolveResFile("values-ar/pdf_observations.xml")
        val pdfReportFile = resolveResFile("values-ar/pdf_report_strings.xml")
        val bodyMeasFile = resolveResFile("values-ar/body_measurements_strings.xml")
        val hcNutritionFile = resolveResFile("values-ar/hc_nutrition_strings.xml")
        val safetyStringsFile = resolveResFile("values-ar/safety_strings.xml")
        val hydrationStringsFile = resolveResFile("values-ar/hydration_strings.xml")
        val exportCsvStringsFile = resolveResFile("values-ar/export_csv_strings.xml")
        val hcHydrationFile = resolveResFile("values-ar/hc_hydration_strings.xml")
        val liquidGlassFile = resolveResFile("values-ar/liquid_glass_strings.xml")
        val favoritesStringsFile = resolveResFile("values-ar/favorites_strings.xml")
        assertTrue("Missing ${nutrientNamesFile.path}", nutrientNamesFile.isFile)
        assertTrue("Missing ${pdfObsFile.path}", pdfObsFile.isFile)
        assertTrue("Missing ${pdfReportFile.path}", pdfReportFile.isFile)
        assertTrue("Missing ${bodyMeasFile.path}", bodyMeasFile.isFile)
        assertTrue("Missing ${hcNutritionFile.path}", hcNutritionFile.isFile)
        assertTrue("Missing ${safetyStringsFile.path}", safetyStringsFile.isFile)
        assertTrue("Missing ${hydrationStringsFile.path}", hydrationStringsFile.isFile)
        assertTrue("Missing ${exportCsvStringsFile.path}", exportCsvStringsFile.isFile)
        assertTrue("Missing ${hcHydrationFile.path}", hcHydrationFile.isFile)
        assertTrue("Missing ${liquidGlassFile.path}", liquidGlassFile.isFile)
        assertTrue("Missing ${favoritesStringsFile.path}", favoritesStringsFile.isFile)

        val enStrings = extractStringsWithDuplicateCheck(enDoc, "values/strings.xml").associateBy { it.name }
        val arList = extractStringsWithDuplicateCheck(parseDocument(arStringsFile), "values-ar/strings.xml")
        val nutrientList = extractStringsWithDuplicateCheck(parseDocument(nutrientNamesFile), "values-ar/nutrient_names.xml")
        val pdfObsList = extractStringsWithDuplicateCheck(parseDocument(pdfObsFile), "values-ar/pdf_observations.xml")
        val pdfReportList = extractStringsWithDuplicateCheck(parseDocument(pdfReportFile), "values-ar/pdf_report_strings.xml")
        val bodyMeasList = extractStringsWithDuplicateCheck(parseDocument(bodyMeasFile), "values-ar/body_measurements_strings.xml")
        val hcNutritionList = extractStringsWithDuplicateCheck(parseDocument(hcNutritionFile), "values-ar/hc_nutrition_strings.xml")
        val safetyStringsList = extractStringsWithDuplicateCheck(parseDocument(safetyStringsFile), "values-ar/safety_strings.xml")
        val hydrationStringsList = extractStringsWithDuplicateCheck(parseDocument(hydrationStringsFile), "values-ar/hydration_strings.xml")
        val exportCsvStringsList = extractStringsWithDuplicateCheck(parseDocument(exportCsvStringsFile), "values-ar/export_csv_strings.xml")
        val hcHydrationList = extractStringsWithDuplicateCheck(parseDocument(hcHydrationFile), "values-ar/hc_hydration_strings.xml")
        val liquidGlassList = extractStringsWithDuplicateCheck(parseDocument(liquidGlassFile), "values-ar/liquid_glass_strings.xml")
        val favoritesStringsList = extractStringsWithDuplicateCheck(parseDocument(favoritesStringsFile), "values-ar/favorites_strings.xml")

        assertTrue("Expected at least 1361 Arabic strings in strings.xml, found ${arList.size}", arList.size >= 1361)
        assertEquals("←", arList.firstOrNull { it.name == "foods_my_foods_arrow" }?.value)
        assertEquals("الملاحظات", arList.firstOrNull { it.name == "export_pdf_section_observations" }?.value)
        assertEquals("Create PDF in English", enStrings["export_action_create_pdf_en"]?.value)
        assertEquals("Create PDF in Arabic", enStrings["export_action_create_pdf_ar"]?.value)
        assertEquals("إنشاء PDF بالإنجليزية", arList.firstOrNull { it.name == "export_action_create_pdf_en" }?.value)
        assertEquals("إنشاء PDF بالعربية", arList.firstOrNull { it.name == "export_action_create_pdf_ar" }?.value)

        assertEquals(98, nutrientList.count { it.name.startsWith("nutrient_name_") })
        assertEquals(6, nutrientList.count { it.name.startsWith("category_") })
        assertEquals(104, nutrientList.size)
        assertEquals(24, pdfObsList.size)
        assertEquals(49, pdfReportList.size)
        assertEquals(122, bodyMeasList.size)
        assertEquals(26, hcNutritionList.size)
        assertEquals(38, safetyStringsList.size)
        assertEquals(31, hydrationStringsList.size)
        assertEquals(10, exportCsvStringsList.size)
        assertEquals(27, hcHydrationList.size)
        assertEquals(4, liquidGlassList.size)
        assertEquals(5, favoritesStringsList.size)

        val violations = mutableListOf<String>()

        for (ar in arList) {
            val en = enStrings[ar.name]
            if (en == null) {
                violations.add("[strings.xml] Key '${ar.name}' does not exist in values/strings.xml")
                continue
            }
            val skipReason = skipReasonFor(en)
            if (skipReason != null) {
                violations.add("[strings.xml] Key '${ar.name}' must be skipped ($skipReason) and absent from values-ar/strings.xml")
            }
        }

        for (entry in nutrientList) {
            if (entry.name !in enStrings) {
                violations.add("[nutrient_names.xml] Key '${entry.name}' does not exist in values/strings.xml")
            }
            if (!entry.name.startsWith("nutrient_name_") && !entry.name.startsWith("category_")) {
                violations.add("[nutrient_names.xml] Only nutrient_name_* and category_* are allowed here: '${entry.name}'")
            }
        }

        for (entry in pdfObsList) {
            if (entry.name !in enStrings) {
                violations.add("[pdf_observations.xml] Key '${entry.name}' does not exist in values/strings.xml")
            }
            if (!entry.name.startsWith("export_pdf_obs_")) {
                violations.add("[pdf_observations.xml] Only export_pdf_obs_* keys are allowed here: '${entry.name}'")
            }
        }

        for (entry in pdfReportList) {
            val en = enStrings[entry.name]
            if (en == null) {
                violations.add("[pdf_report_strings.xml] Key '${entry.name}' does not exist in values/strings.xml")
                continue
            }
            if (!entry.name.startsWith("export_pdf_") || entry.name.startsWith("export_pdf_obs_")) {
                violations.add("[pdf_report_strings.xml] Only non-obs export_pdf_* keys are allowed here: '${entry.name}'")
            }
            val skipReason = skipReasonFor(en)
            if (skipReason != null) {
                violations.add("[pdf_report_strings.xml] Key '${entry.name}' must be skipped ($skipReason)")
            }
        }

        for (entry in bodyMeasList) {
            val en = enStrings[entry.name]
            if (en == null) {
                violations.add("[body_measurements_strings.xml] Key '${entry.name}' does not exist in values/strings.xml")
                continue
            }
            if (!entry.name.startsWith("body_meas_") && entry.name != "health_connect_rationale_body_measurements_note") {
                violations.add("[body_measurements_strings.xml] Only Phase 25 body measurement keys are allowed here: '${entry.name}'")
            }
            val skipReason = skipReasonFor(en)
            if (skipReason != null) {
                violations.add("[body_measurements_strings.xml] Key '${entry.name}' must be skipped ($skipReason)")
            }
        }

        for (entry in hcNutritionList) {
            val en = enStrings[entry.name]
            if (en == null) {
                violations.add("[hc_nutrition_strings.xml] Key '${entry.name}' does not exist in values/strings.xml")
                continue
            }
            if (!entry.name.startsWith("hc_nutrition_")) {
                violations.add("[hc_nutrition_strings.xml] Only Phase 26 hc_nutrition_* keys are allowed here: '${entry.name}'")
            }
            val skipReason = skipReasonFor(en)
            if (skipReason != null) {
                violations.add("[hc_nutrition_strings.xml] Key '${entry.name}' must be skipped ($skipReason)")
            }
        }

        for (entry in safetyStringsList) {
            val en = enStrings[entry.name]
            if (en == null) {
                violations.add("[safety_strings.xml] Key '${entry.name}' does not exist in values/strings.xml")
                continue
            }
            if (!entry.name.startsWith("safety_")) {
                violations.add("[safety_strings.xml] Only Phase 49A safety_* keys are allowed here: '${entry.name}'")
            }
            val skipReason = skipReasonFor(en)
            if (skipReason != null) {
                violations.add("[safety_strings.xml] Key '${entry.name}' must be skipped ($skipReason)")
            }
        }

        for (entry in hydrationStringsList) {
            val en = enStrings[entry.name]
            if (en == null) {
                violations.add("[hydration_strings.xml] Key '${entry.name}' does not exist in values/strings.xml")
                continue
            }
            if (!entry.name.startsWith("hydration_")) {
                violations.add("[hydration_strings.xml] Only Phase 48A hydration_* keys are allowed here: '${entry.name}'")
            }
            val skipReason = skipReasonFor(en)
            if (skipReason != null) {
                violations.add("[hydration_strings.xml] Key '${entry.name}' must be skipped ($skipReason)")
            }
        }

        for (entry in exportCsvStringsList) {
            val en = enStrings[entry.name]
            if (en == null) {
                violations.add("[export_csv_strings.xml] Key '${entry.name}' does not exist in values/strings.xml")
                continue
            }
            if (!entry.name.startsWith("export_csv_")) {
                violations.add("[export_csv_strings.xml] Only Phase 47A/47B export_csv_* keys are allowed here: '${entry.name}'")
            }
            val skipReason = skipReasonFor(en)
            if (skipReason != null) {
                violations.add("[export_csv_strings.xml] Key '${entry.name}' must be skipped ($skipReason)")
            }
        }

        for (entry in hcHydrationList) {
            val en = enStrings[entry.name]
            if (en == null) {
                violations.add("[hc_hydration_strings.xml] Key '${entry.name}' does not exist in values/strings.xml")
                continue
            }
            if (!entry.name.startsWith("hc_hydration_") && entry.name != "health_connect_rationale_write_note") {
                violations.add("[hc_hydration_strings.xml] Only Phase 48B hc_hydration_* and health_connect_rationale_write_note keys are allowed here: '${entry.name}'")
            }
            val skipReason = skipReasonFor(en)
            if (skipReason != null) {
                violations.add("[hc_hydration_strings.xml] Key '${entry.name}' must be skipped ($skipReason)")
            }
        }

        val allowedLiquidGlassKeys = setOf(
            "liquid_glass_bar_title",
            "liquid_glass_bar_help",
            "liquid_glass_reduce_power_save_title",
            "liquid_glass_reduce_power_save_help"
        )
        for (entry in liquidGlassList) {
            val en = enStrings[entry.name]
            if (en == null) {
                violations.add("[liquid_glass_strings.xml] Key '${entry.name}' does not exist in values/strings.xml")
                continue
            }
            if (entry.name !in allowedLiquidGlassKeys) {
                violations.add("[liquid_glass_strings.xml] Only Phase 50A liquid_glass_* keys are allowed here: '${entry.name}'")
            }
            val skipReason = skipReasonFor(en)
            if (skipReason != null) {
                violations.add("[liquid_glass_strings.xml] Key '${entry.name}' must be skipped ($skipReason)")
            }
        }

        val allowedFavoritesKeys = setOf(
            "foods_favorites_filter_chip",
            "foods_favorites_empty_title",
            "foods_favorites_empty_subtitle",
            "action_add_favorite",
            "action_remove_favorite"
        )
        for (entry in favoritesStringsList) {
            val en = enStrings[entry.name]
            if (en == null) {
                violations.add("[favorites_strings.xml] Key '${entry.name}' does not exist in values/strings.xml")
                continue
            }
            if (entry.name !in allowedFavoritesKeys) {
                violations.add("[favorites_strings.xml] Only Phase 52B favorites keys are allowed here: '${entry.name}'")
            }
            val skipReason = skipReasonFor(en)
            if (skipReason != null) {
                violations.add("[favorites_strings.xml] Key '${entry.name}' must be skipped ($skipReason)")
            }
        }

        val allSeen = HashMap<String, String>()
        for ((fileLabel, list) in listOf(
            "values-ar/strings.xml" to arList,
            "values-ar/nutrient_names.xml" to nutrientList,
            "values-ar/pdf_observations.xml" to pdfObsList,
            "values-ar/pdf_report_strings.xml" to pdfReportList,
            "values-ar/body_measurements_strings.xml" to bodyMeasList,
            "values-ar/hc_nutrition_strings.xml" to hcNutritionList,
            "values-ar/safety_strings.xml" to safetyStringsList,
            "values-ar/hydration_strings.xml" to hydrationStringsList,
            "values-ar/export_csv_strings.xml" to exportCsvStringsList,
            "values-ar/hc_hydration_strings.xml" to hcHydrationList,
            "values-ar/liquid_glass_strings.xml" to liquidGlassList,
            "values-ar/favorites_strings.xml" to favoritesStringsList
        )) {
            for (item in list) {
                val prev = allSeen.put(item.name, fileLabel)
                if (prev != null) {
                    violations.add("Duplicate key '${item.name}' defined in both $prev and $fileLabel")
                }
            }
        }

        for ((key, enEntry) in enStrings) {
            if (skipReasonFor(enEntry) != null) continue
            if (key !in allSeen) {
                if (key.startsWith("body_meas_")) {
                    violations.add("Translatable body_meas_* key '$key' is missing from values-ar/")
                } else {
                    violations.add("Translatable key '$key' is missing from values-ar/")
                }
            }
        }

        if (violations.isNotEmpty()) {
            fail(violations.joinToString("\n"))
        }
    }

    @Test
    fun arabicStringPlaceholdersAndFormattingMatch() {
        val enDoc = parseDocument(resolveResFile("values/strings.xml"))
        val arDocs = listOf(
            parseDocument(resolveResFile("values-ar/strings.xml")),
            parseDocument(resolveResFile("values-ar/nutrient_names.xml")),
            parseDocument(resolveResFile("values-ar/pdf_observations.xml")),
            parseDocument(resolveResFile("values-ar/pdf_report_strings.xml")),
            parseDocument(resolveResFile("values-ar/body_measurements_strings.xml")),
            parseDocument(resolveResFile("values-ar/hc_nutrition_strings.xml")),
            parseDocument(resolveResFile("values-ar/safety_strings.xml")),
            parseDocument(resolveResFile("values-ar/hydration_strings.xml")),
            parseDocument(resolveResFile("values-ar/export_csv_strings.xml")),
            parseDocument(resolveResFile("values-ar/hc_hydration_strings.xml")),
            parseDocument(resolveResFile("values-ar/liquid_glass_strings.xml")),
            parseDocument(resolveResFile("values-ar/favorites_strings.xml"))
        )
        for (arDoc in arDocs) {
            assertStringPlaceholdersAndFormattingMatch(enDoc, arDoc)
        }
    }

    @Test
    fun negativeFixturesFailValidation() {
        val removedPlaceholder = expectAssertionFailure {
            assertStringPlaceholdersAndFormattingMatch(
                parseDocumentFromXml("<resources><string name=\"k\">Added %1\$s to %2\$s</string></resources>"),
                parseDocumentFromXml("<resources><string name=\"k\">تمت الإضافة إلى %2\$s</string></resources>")
            )
        }
        assertTrue(removedPlaceholder.contains("placeholder multiset mismatch"))

        val addedPlaceholder = expectAssertionFailure {
            assertStringPlaceholdersAndFormattingMatch(
                parseDocumentFromXml("<resources><string name=\"k\">Save</string></resources>"),
                parseDocumentFromXml("<resources><string name=\"k\">حفظ %d</string></resources>")
            )
        }
        assertTrue(addedPlaceholder.contains("placeholder"))

        val newlineMismatch = expectAssertionFailure {
            assertStringPlaceholdersAndFormattingMatch(
                parseDocumentFromXml("<resources><string name=\"k\">Line 1\\nLine 2</string></resources>"),
                parseDocumentFromXml("<resources><string name=\"k\">السطر 1 السطر 2</string></resources>")
            )
        }
        assertTrue(newlineMismatch.contains("literal \\n count mismatch"))

        val unescapedApostrophe = expectAssertionFailure {
            assertXmlAndEscapingValid(
                "<resources><string name=\"k\">It's broken</string></resources>"
            )
        }
        assertTrue(unescapedApostrophe.contains("unescaped apostrophe"))
    }

    @Test
    fun arabicPluralsParityWhenPresent() {
        val enDoc = parseDocument(resolveResFile("values/strings.xml"))
        val arStringsPlurals = extractPlurals(parseDocument(resolveResFile("values-ar/strings.xml")))
        val pdfObsPlurals = extractPlurals(parseDocument(resolveResFile("values-ar/pdf_observations.xml")))
        val bodyMeasPlurals = extractPlurals(parseDocument(resolveResFile("values-ar/body_measurements_strings.xml")))

        val enPlurals = extractPlurals(enDoc).associateBy { it.name }
        val violations = mutableListOf<String>()

        for (arPlural in arStringsPlurals) {
            if (arPlural.name.startsWith("export_pdf_obs_")) {
                violations.add("Plurals '${arPlural.name}' is only allowed in values-ar/pdf_observations.xml")
            }
        }
        assertEquals(4, pdfObsPlurals.size)
        for (pdfPlural in pdfObsPlurals) {
            if (!pdfPlural.name.startsWith("export_pdf_obs_")) {
                violations.add("[pdf_observations.xml] Only export_pdf_obs_* plurals are allowed here: '${pdfPlural.name}'")
            }
        }
        assertEquals(1, bodyMeasPlurals.size)
        for (bodyMeasPlural in bodyMeasPlurals) {
            if (!bodyMeasPlural.name.startsWith("body_meas_")) {
                violations.add("[body_measurements_strings.xml] Only body_meas_* plurals are allowed here: '${bodyMeasPlural.name}'")
            }
        }

        val allArPlurals = arStringsPlurals + pdfObsPlurals + bodyMeasPlurals
        val seenPluralNames = HashSet<String>()
        for (p in allArPlurals) {
            if (!seenPluralNames.add(p.name)) {
                violations.add("Duplicate plural '${p.name}' across values-ar resource files")
            }
        }

        val missingPlurals = enPlurals.keys - seenPluralNames
        if (missingPlurals.isNotEmpty()) {
            violations.add("Missing plurals across values-ar/: $missingPlurals")
        }

        for (arPlural in allArPlurals) {
            val enPlural = enPlurals[arPlural.name]
            if (enPlural == null) {
                violations.add("Plurals '${arPlural.name}' does not exist in values/strings.xml")
                continue
            }
            if ("zero" in arPlural.items.keys) {
                violations.add("Plurals '${arPlural.name}' must not contain quantity='zero'")
            }
            val missing = requiredArabicPluralQuantities - arPlural.items.keys
            if (missing.isNotEmpty()) {
                violations.add("Plurals '${arPlural.name}' missing quantities: $missing")
            }
            val expectedPlaceholders = extractPlaceholders(enPlural.items["other"] ?: "").sorted()
            for ((qty, text) in arPlural.items) {
                if (text.isBlank()) {
                    violations.add("Plurals '${arPlural.name}[$qty]' is blank")
                }
                if (arabicDigitsRegex.containsMatchIn(text)) {
                    violations.add("Plurals '${arPlural.name}[$qty]' has Arabic-Indic digits")
                }
                if (extractPlaceholders(text).sorted() != expectedPlaceholders) {
                    violations.add("Plurals '${arPlural.name}[$qty]' placeholder mismatch")
                }
            }
        }

        if (violations.isNotEmpty()) {
            fail(violations.joinToString("\n"))
        }
        assertEquals(0, violations.size)
    }

    private fun expectAssertionFailure(block: () -> Unit): String {
        try {
            block()
        } catch (err: AssertionError) {
            return err.message ?: ""
        }
        fail("Expected AssertionError to be thrown for negative fixture")
        return ""
    }

    private fun assertXmlAndEscapingValid(rawText: String, fileLabel: String = "xml") {
        parseDocumentFromXml(rawText)
        val rawEntries = extractRawStringBodies(rawText)
        assertTrue("Expected at least one <string> element in $fileLabel", rawEntries.isNotEmpty())

        val escapeViolations = mutableListOf<String>()
        for ((key, rawBody) in rawEntries) {
            val isQuoted = rawBody.length >= 2 && rawBody.startsWith("\"") && rawBody.endsWith("\"")
            val bodyToCheck = if (isQuoted) rawBody.substring(1, rawBody.length - 1) else rawBody
            if (hasUnescapedQuote(bodyToCheck, '\'')) {
                escapeViolations.add("[$fileLabel] Key '$key' contains unescaped apostrophe (must use \\'): $rawBody")
            }
            if (!isQuoted && hasUnescapedQuote(bodyToCheck, '"')) {
                escapeViolations.add("[$fileLabel] Key '$key' contains unescaped double quote (must use \\\"): $rawBody")
            }
            if (bodyToCheck.startsWith("?") || bodyToCheck.startsWith("@")) {
                escapeViolations.add("[$fileLabel] Key '$key' starts with unescaped '${bodyToCheck.first()}': $rawBody")
            }
        }
        if (escapeViolations.isNotEmpty()) {
            fail(escapeViolations.joinToString("\n"))
        }
    }

    private fun assertStringPlaceholdersAndFormattingMatch(enDoc: Document, arDoc: Document) {
        val enByKey = extractStrings(enDoc).associateBy { it.name }
        val arEntries = extractStrings(arDoc)
        val violations = mutableListOf<String>()

        for (ar in arEntries) {
            val en = enByKey[ar.name] ?: continue

            if (ar.value.isBlank()) {
                violations.add("Key '${ar.name}' is blank")
            }
            if (arabicDigitsRegex.containsMatchIn(ar.value)) {
                violations.add("Key '${ar.name}' contains Arabic-Indic digits: '${ar.value}'")
            }

            val enPlaceholders = extractPlaceholders(en.value)
            val arPlaceholders = extractPlaceholders(ar.value)
            if (enPlaceholders.sorted() != arPlaceholders.sorted()) {
                violations.add(
                    "Key '${ar.name}' placeholder multiset mismatch: expected=$enPlaceholders actual=$arPlaceholders"
                )
            }

            val enNonPos = extractNonPositionalPlaceholders(en.value)
            val arNonPos = extractNonPositionalPlaceholders(ar.value)
            if (enNonPos != arNonPos) {
                violations.add(
                    "Key '${ar.name}' non-positional placeholder order mismatch: expected=$enNonPos actual=$arNonPos"
                )
            }

            val enNewlines = countOccurrences(en.value, "\\n")
            val arNewlines = countOccurrences(ar.value, "\\n")
            if (enNewlines != arNewlines) {
                violations.add("Key '${ar.name}' literal \\n count mismatch: expected=$enNewlines actual=$arNewlines")
            }

            val enLessThan = countOccurrences(en.value, "<") + countElementTags(enDoc, ar.name)
            val arLessThan = countOccurrences(ar.value, "<") + countElementTags(arDoc, ar.name)
            if (enLessThan != arLessThan) {
                violations.add("Key '${ar.name}' '<' / tag count mismatch: expected=$enLessThan actual=$arLessThan")
            }

            val enLeading = leadingWhitespace(en.value)
            val arLeading = leadingWhitespace(ar.value)
            val enTrailing = trailingWhitespace(en.value)
            val arTrailing = trailingWhitespace(ar.value)
            if (enLeading != arLeading || enTrailing != arTrailing) {
                violations.add(
                    "Key '${ar.name}' leading/trailing whitespace mismatch: " +
                        "en=('$enLeading','$enTrailing') ar=('$arLeading','$arTrailing')"
                )
            }
        }

        if (violations.isNotEmpty()) {
            fail(violations.joinToString("\n"))
        }
    }

    private fun parseDocumentFromXml(xml: String): Document {
        val factory = DocumentBuilderFactory.newInstance()
        return factory.newDocumentBuilder().parse(xml.byteInputStream(Charsets.UTF_8))
    }

    private fun skipReasonFor(entry: StringEntry): String? {
        if (!entry.translatable) return "translatable=false"
        if (entry.name in skippedExactKeys) return "exact skip key"
        if (skippedPrefixes.any { entry.name.startsWith(it) }) return "skipped prefix"
        if (entry.name.startsWith("license_") &&
            (entry.name.endsWith("_text") || entry.name.endsWith("_body"))
        ) {
            return "license body text"
        }
        if (entry.value.isBlank()) return "blank"
        if (entry.name in directionalSymbolKeys || entry.name == "hydration_entry_time_format") return null
        if (!hasTranslatableLetters(entry.value)) return "no translatable letters"
        return null
    }

    private val escapeSequenceRegex = Regex("""\\u[0-9a-fA-F]{4}|\\[ntr'"\\@]""")

    private fun hasTranslatableLetters(value: String): Boolean {
        val stripped = escapeSequenceRegex.replace(placeholderRegex.replace(value, ""), "")
        return stripped.any { Character.isLetter(it) }
    }

    private fun extractPlaceholders(value: String): List<String> =
        placeholderRegex.findAll(value).map { it.value }.toList()

    private fun extractNonPositionalPlaceholders(value: String): List<String> =
        nonPositionalRegex.findAll(value).map { it.value }.toList()

    private fun countOccurrences(haystack: String, needle: String): Int {
        var count = 0
        var idx = haystack.indexOf(needle)
        while (idx >= 0) {
            count++
            idx = haystack.indexOf(needle, idx + needle.length)
        }
        return count
    }

    private fun countElementTags(doc: Document, key: String): Int {
        val nodes = doc.getElementsByTagName("string")
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            if (el.getAttribute("name") == key) {
                return countChildElements(el)
            }
        }
        return 0
    }

    private fun countChildElements(node: Node): Int {
        var count = 0
        val children = node.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i)
            if (child.nodeType == Node.ELEMENT_NODE) {
                count += 1 + countChildElements(child)
            }
        }
        return count
    }

    private fun leadingWhitespace(value: String): String {
        val unwrapped = stripSurroundingQuotes(value)
        return unwrapped.takeWhile { it.isWhitespace() }
    }

    private fun trailingWhitespace(value: String): String {
        val unwrapped = stripSurroundingQuotes(value)
        return unwrapped.takeLastWhile { it.isWhitespace() }
    }

    private fun stripSurroundingQuotes(value: String): String =
        if (value.length >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            value.substring(1, value.length - 1)
        } else {
            value
        }

    private fun hasUnescapedQuote(raw: String, quote: Char): Boolean {
        var escaped = false
        for (ch in raw) {
            if (escaped) {
                escaped = false
                continue
            }
            if (ch == '\\') {
                escaped = true
                continue
            }
            if (ch == quote) return true
        }
        return false
    }

    private fun extractRawStringBodies(xml: String): List<Pair<String, String>> {
        val regex = Regex("""<string\b[^>]*name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
        return regex.findAll(xml).map { match ->
            match.groupValues[1] to match.groupValues[2]
        }.toList()
    }

    private fun extractStringsWithDuplicateCheck(doc: Document, label: String): List<StringEntry> {
        val entries = extractStrings(doc)
        val seen = HashSet<String>()
        val duplicates = entries.map { it.name }.filter { !seen.add(it) }
        if (duplicates.isNotEmpty()) {
            fail("Duplicate keys in $label: $duplicates")
        }
        return entries
    }

    private fun extractStrings(doc: Document): List<StringEntry> {
        val nodes = doc.getElementsByTagName("string")
        val list = ArrayList<StringEntry>(nodes.length)
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            val name = el.getAttribute("name")
            val translatableAttr = el.getAttribute("translatable")
            val translatable = translatableAttr != "false"
            val formatted = el.getAttribute("formatted")
            val value = el.textContent ?: ""
            list.add(StringEntry(name, value, translatable, formatted, value))
        }
        return list
    }

    private fun extractPlurals(doc: Document): List<PluralEntry> {
        val nodes = doc.getElementsByTagName("plurals")
        val list = ArrayList<PluralEntry>(nodes.length)
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            val name = el.getAttribute("name")
            val items = linkedMapOf<String, String>()
            val itemNodes = el.getElementsByTagName("item")
            for (j in 0 until itemNodes.length) {
                val item = itemNodes.item(j) as? Element ?: continue
                items[item.getAttribute("quantity")] = item.textContent ?: ""
            }
            list.add(PluralEntry(name, items))
        }
        return list
    }

    private fun parseDocument(file: File): Document {
        val factory = DocumentBuilderFactory.newInstance()
        return factory.newDocumentBuilder().parse(file)
    }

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
}
