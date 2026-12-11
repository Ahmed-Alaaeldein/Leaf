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

    // Phase 44A Part 7A: new PDF report keys added to values/strings.xml;
    // Arabic translations will be supplied in Part 7B (values-ar/pdf_report_strings.xml).
    private val pendingArabicTranslationKeys = setOf(
        "export_pdf_report_title",
        "export_pdf_app_name_footer",
        "export_pdf_section_summary",
        "export_pdf_section_nutrition_summary",
        "export_pdf_section_workout_summary",
        "export_pdf_section_nutrient_averages",
        "export_pdf_section_top_exercises",
        "export_pdf_section_muscle_volume",
        "export_pdf_no_data_in_range",
        "export_pdf_no_nutrition_data",
        "export_pdf_no_workout_data",
        "export_pdf_no_reportable_nutrients",
        "export_pdf_no_muscle_sets_window",
        "export_pdf_supplement_note",
        "export_pdf_muscle_heuristic_label",
        "export_pdf_flag_over_max",
        "export_pdf_flag_above_cdrr",
        "export_pdf_header_metric",
        "export_pdf_header_daily_avg",
        "export_pdf_header_target",
        "export_pdf_header_nutrient",
        "export_pdf_header_days_over_max",
        "export_pdf_header_flag",
        "export_pdf_header_exercise",
        "export_pdf_header_sessions",
        "export_pdf_header_sets",
        "export_pdf_header_volume",
        "export_pdf_header_muscle_region",
        "export_pdf_header_weighted_sets",
        "export_pdf_header_band",
        "export_pdf_macro_calories",
        "export_pdf_macro_protein",
        "export_pdf_macro_carbs",
        "export_pdf_macro_fat",
        "export_pdf_nutrient_avg_value",
        "export_pdf_days_over_max_format",
        "export_pdf_date_range_to",
        "export_pdf_summary_range_subtitle",
        "export_pdf_logged_days",
        "export_pdf_orphan_entries_warning",
        "export_pdf_workout_summary_line",
        "export_pdf_nutrient_subtitle",
        "export_pdf_7_day_window",
        "export_pdf_unattributed_sets",
        "export_pdf_date_range_prefix",
        "export_pdf_report_page_number",
        "export_pdf_figure_front",
        "export_pdf_figure_back",
        "export_pdf_sets_per_week"
    )

    @Test
    fun arabicXmlWellFormedAndEscapingValid() {
        val paths = listOf(
            "values-ar/strings.xml",
            "values-ar/nutrient_names.xml",
            "values-ar/pdf_observations.xml"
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
        assertTrue("Missing ${nutrientNamesFile.path}", nutrientNamesFile.isFile)
        assertTrue("Missing ${pdfObsFile.path}", pdfObsFile.isFile)

        val enStrings = extractStringsWithDuplicateCheck(enDoc, "values/strings.xml").associateBy { it.name }
        val arList = extractStringsWithDuplicateCheck(parseDocument(arStringsFile), "values-ar/strings.xml")
        val nutrientList = extractStringsWithDuplicateCheck(parseDocument(nutrientNamesFile), "values-ar/nutrient_names.xml")
        val pdfObsList = extractStringsWithDuplicateCheck(parseDocument(pdfObsFile), "values-ar/pdf_observations.xml")

        assertTrue("Expected at least 1363 Arabic strings in strings.xml, found ${arList.size}", arList.size >= 1363)
        assertEquals("←", arList.firstOrNull { it.name == "foods_my_foods_arrow" }?.value)
        assertEquals("الملاحظات", arList.firstOrNull { it.name == "export_pdf_section_observations" }?.value)
        assertEquals("يُصدَّر ملف PDF باللغة الإنجليزية حالياً.", arList.firstOrNull { it.name == "export_pdf_english_only_note" }?.value)

        assertEquals(98, nutrientList.count { it.name.startsWith("nutrient_name_") })
        assertEquals(6, nutrientList.count { it.name.startsWith("category_") })
        assertEquals(104, nutrientList.size)
        assertEquals(24, pdfObsList.size)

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

        val allSeen = HashMap<String, String>()
        for ((fileLabel, list) in listOf(
            "values-ar/strings.xml" to arList,
            "values-ar/nutrient_names.xml" to nutrientList,
            "values-ar/pdf_observations.xml" to pdfObsList
        )) {
            for (item in list) {
                val prev = allSeen.put(item.name, fileLabel)
                if (prev != null) {
                    violations.add("Duplicate key '${item.name}' defined in both $prev and $fileLabel")
                }
            }
        }

        for (pendingKey in pendingArabicTranslationKeys) {
            if (pendingKey !in enStrings) {
                violations.add("Pending key '$pendingKey' does not exist in values/strings.xml")
            }
            if (pendingKey in allSeen) {
                violations.add("Pending key '$pendingKey' is already translated in ${allSeen[pendingKey]}; remove it from pendingArabicTranslationKeys")
            }
        }

        for ((key, enEntry) in enStrings) {
            if (skipReasonFor(enEntry) != null) continue
            if (key !in allSeen && key !in pendingArabicTranslationKeys) {
                violations.add("Translatable key '$key' is missing from values-ar/ and not in pendingArabicTranslationKeys")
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
            parseDocument(resolveResFile("values-ar/pdf_observations.xml"))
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
