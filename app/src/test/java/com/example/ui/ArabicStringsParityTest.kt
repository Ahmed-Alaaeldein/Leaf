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

    private val pendingPhase25Keys = setOf(
        "body_meas_screen_title",
        "body_meas_nav_subtitle",
        "body_meas_log_action",
        "body_meas_sync_action",
        "body_meas_syncing",
        "body_meas_metric_weight",
        "body_meas_metric_height",
        "body_meas_metric_body_fat",
        "body_meas_metric_lean_body_mass",
        "body_meas_metric_bone_mass",
        "body_meas_metric_body_water_mass",
        "body_meas_metric_bmr",
        "body_meas_metric_skeletal_muscle_mass",
        "body_meas_metric_visceral_fat_level",
        "body_meas_metric_waist",
        "body_meas_metric_hip",
        "body_meas_metric_neck",
        "body_meas_metric_chest",
        "body_meas_metric_upper_arm",
        "body_meas_metric_thigh",
        "body_meas_metric_waist_to_hip_ratio",
        "body_meas_section_health_connect_metrics",
        "body_meas_section_manual_composition",
        "body_meas_section_circumferences",
        "body_meas_section_pending_imports",
        "body_meas_section_history",
        "body_meas_unit_kg",
        "body_meas_unit_lb",
        "body_meas_unit_cm",
        "body_meas_unit_in",
        "body_meas_unit_ft",
        "body_meas_unit_kcal_day",
        "body_meas_unit_level",
        "body_meas_visceral_fat_helper",
        "body_meas_bmr_note",
        "body_meas_whr_helper",
        "body_meas_circumference_unit_label",
        "body_meas_circumference_unit_cm_option",
        "body_meas_circumference_unit_in_option",
        "body_meas_source_manual",
        "body_meas_source_health_connect",
        "body_meas_source_via_format",
        "body_meas_badge_unusual",
        "body_meas_imported_review_hint",
        "body_meas_import_window_note",
        "body_meas_last_synced_format",
        "body_meas_never_synced",
        "body_meas_action_adopt",
        "body_meas_action_adopt_all",
        "body_meas_action_dismiss",
        "body_meas_action_delete",
        "body_meas_action_save",
        "body_meas_action_save_anyway",
        "body_meas_action_cancel",
        "body_meas_action_edit",
        "body_meas_field_metric",
        "body_meas_field_value",
        "body_meas_field_feet",
        "body_meas_field_inches",
        "body_meas_field_date",
        "body_meas_field_note",
        "body_meas_note_hint",
        "body_meas_weight_conflict_title",
        "body_meas_weight_conflict_body",
        "body_meas_weight_conflict_replace",
        "body_meas_weight_conflict_keep",
        "body_meas_adopt_all_summary",
        "body_meas_delete_confirm_title",
        "body_meas_delete_confirm_body",
        "body_meas_error_empty",
        "body_meas_error_invalid_number",
        "body_meas_error_future_date",
        "body_meas_error_impossible_range",
        "body_meas_warning_unusual_range",
        "body_meas_hint_height_meters_in_cm",
        "body_meas_hint_body_fat_decimal",
        "body_meas_hint_weight_lb_in_kg",
        "body_meas_hint_weight_kg_in_lb",
        "body_meas_hint_circ_in_in_cm",
        "body_meas_hint_circ_cm_in_in",
        "body_meas_hint_bmr_watts",
        "body_meas_empty_history",
        "body_meas_empty_pending",
        "body_meas_hc_toggle_title",
        "body_meas_hc_toggle_desc",
        "body_meas_hc_grant_permissions",
        "body_meas_hc_manage_permissions",
        "body_meas_hc_partial_permissions",
        "body_meas_hc_unavailable",
        "body_meas_hc_update_required",
        "body_meas_sync_result_imported",
        "body_meas_sync_result_up_to_date",
        "health_connect_rationale_body_measurements_note",
        "body_meas_card_content_desc",
        "body_meas_action_open",
        "body_meas_action_add",
        "body_meas_profile_unchanged_note",
        "body_meas_weight_link_subtitle",
        "body_meas_weight_redirect_note",
        "body_meas_action_open_weight_log",
        "body_meas_unusual_adopt_title",
        "body_meas_unusual_adopt_body",
        "body_meas_action_adopt_anyway",
        "body_meas_hc_disabled_note",
        "body_meas_hc_missing_types_format",
        "body_meas_hc_all_granted",
        "body_meas_hc_denied_title",
        "body_meas_hc_denied_body",
        "body_meas_hc_sync_failed",
        "body_meas_hc_sync_partial_failed",
        "body_meas_adopt_all_result",
        "body_meas_history_show_more",
        "body_meas_history_hide",
        "body_meas_circumference_unit_helper",
        "body_meas_warning_unusual_title",
        "body_meas_error_impossible_range_no_unit",
        "body_meas_warning_unusual_range_no_unit",
        "body_meas_field_source",
        "body_meas_source_label_hint",
        "body_meas_source_manual_with_label",
        "body_meas_empty_manual_composition",
        "body_meas_empty_circumferences",
        "body_meas_adopt_metric_content_desc",
        "body_meas_dismiss_metric_content_desc",
        "body_meas_add_metric_content_desc",
        "body_meas_delete_entry_content_desc"
    )

    private val pendingPhase25Plurals = setOf(
        "body_meas_imported_skipped_count"
    )

    @Test
    fun arabicXmlWellFormedAndEscapingValid() {
        val paths = listOf(
            "values-ar/strings.xml",
            "values-ar/nutrient_names.xml",
            "values-ar/pdf_observations.xml",
            "values-ar/pdf_report_strings.xml"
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
        assertTrue("Missing ${nutrientNamesFile.path}", nutrientNamesFile.isFile)
        assertTrue("Missing ${pdfObsFile.path}", pdfObsFile.isFile)
        assertTrue("Missing ${pdfReportFile.path}", pdfReportFile.isFile)

        val enStrings = extractStringsWithDuplicateCheck(enDoc, "values/strings.xml").associateBy { it.name }
        val arList = extractStringsWithDuplicateCheck(parseDocument(arStringsFile), "values-ar/strings.xml")
        val nutrientList = extractStringsWithDuplicateCheck(parseDocument(nutrientNamesFile), "values-ar/nutrient_names.xml")
        val pdfObsList = extractStringsWithDuplicateCheck(parseDocument(pdfObsFile), "values-ar/pdf_observations.xml")
        val pdfReportList = extractStringsWithDuplicateCheck(parseDocument(pdfReportFile), "values-ar/pdf_report_strings.xml")

        assertTrue("Expected at least 1363 Arabic strings in strings.xml, found ${arList.size}", arList.size >= 1363)
        assertEquals("←", arList.firstOrNull { it.name == "foods_my_foods_arrow" }?.value)
        assertEquals("الملاحظات", arList.firstOrNull { it.name == "export_pdf_section_observations" }?.value)
        assertEquals("يُصدَّر ملف PDF باللغة الإنجليزية حالياً.", arList.firstOrNull { it.name == "export_pdf_english_only_note" }?.value)

        assertEquals(98, nutrientList.count { it.name.startsWith("nutrient_name_") })
        assertEquals(6, nutrientList.count { it.name.startsWith("category_") })
        assertEquals(104, nutrientList.size)
        assertEquals(24, pdfObsList.size)
        assertEquals(49, pdfReportList.size)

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

        val allSeen = HashMap<String, String>()
        for ((fileLabel, list) in listOf(
            "values-ar/strings.xml" to arList,
            "values-ar/nutrient_names.xml" to nutrientList,
            "values-ar/pdf_observations.xml" to pdfObsList,
            "values-ar/pdf_report_strings.xml" to pdfReportList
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
            if (key in pendingPhase25Keys) continue
            if (key !in allSeen) {
                violations.add("Translatable key '$key' is missing from values-ar/")
            }
        }
        for (pending in pendingPhase25Keys) {
            val enEntry = enStrings[pending]
            if (enEntry == null) {
                violations.add("Pending Phase 25 key '$pending' does not exist in values/strings.xml")
            } else if (skipReasonFor(enEntry) != null) {
                violations.add("Pending Phase 25 key '$pending' is non-translatable and does not belong in pendingPhase25Keys")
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
            parseDocument(resolveResFile("values-ar/pdf_report_strings.xml"))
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

        val allArPlurals = arStringsPlurals + pdfObsPlurals
        val seenPluralNames = HashSet<String>()
        for (p in allArPlurals) {
            if (!seenPluralNames.add(p.name)) {
                violations.add("Duplicate plural '${p.name}' across values-ar resource files")
            }
        }

        val missingPlurals = enPlurals.keys - seenPluralNames - pendingPhase25Plurals
        if (missingPlurals.isNotEmpty()) {
            violations.add("Missing plurals across values-ar/: $missingPlurals")
        }
        val unknownPendingPlurals = pendingPhase25Plurals - enPlurals.keys
        if (unknownPendingPlurals.isNotEmpty()) {
            violations.add("Pending Phase 25 plurals missing from values/strings.xml: $unknownPendingPlurals")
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
        if (entry.name in directionalSymbolKeys) return null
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
