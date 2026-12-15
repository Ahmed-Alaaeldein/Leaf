package com.example.safety.domain

import org.json.JSONArray
import org.json.JSONObject

/**
 * Tolerant parser for `safety_notes.json` (and its localized companion `safety_notes_ar.json`).
 *
 * - Ignores unknown top-level and nested fields.
 * - Ignores `pendingEntries` completely.
 * - Reads optional `catalogKey` on nutrient entries.
 * - Maps unknown `organs` values to [SafetyOrgan.OTHER].
 * - Maps unknown `evidence` values to [SafetyEvidence.INFO].
 * - Ignores unknown `advice` codes and blank advice entries.
 * - Returns null on invalid or structurally unusable JSON so callers can fall back cleanly.
 */
object SafetyNotesParser {

    fun parse(jsonString: String?): SafetyNotesDocument? {
        if (jsonString.isNullOrBlank()) return null
        return try {
            val root = JSONObject(jsonString)
            val schemaVersion = root.optInt("schemaVersion", 0)
            if (schemaVersion <= 0) return null

            val status = optNullableString(root, "status").orEmpty()
            val disclaimer = optNullableString(root, "disclaimer").orEmpty()
            val watchSigns = optNullableString(root, "watchSigns").orEmpty()
            val watchSignsSources = parseSources(root.optJSONArray("watchSignsSources"))
            val adviceCodes = parseAdviceCodesMap(root.optJSONObject("adviceCodes"))
            val nutrients = parseNutrients(root.optJSONArray("nutrients"))
            val ingredients = parseIngredients(root.optJSONArray("ingredients"))

            if (nutrients.isEmpty() && ingredients.isEmpty()) {
                return null
            }

            SafetyNotesDocument(
                schemaVersion = schemaVersion,
                status = status,
                disclaimer = disclaimer,
                watchSigns = watchSigns,
                watchSignsSources = watchSignsSources,
                adviceCodes = adviceCodes,
                nutrients = nutrients,
                ingredients = ingredients
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseAdviceCodesMap(obj: JSONObject?): Map<SafetyAdviceCode, String> {
        if (obj == null) return emptyMap()
        val result = linkedMapOf<SafetyAdviceCode, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val rawKey = keys.next()
            val code = SafetyAdviceCode.fromRaw(rawKey) ?: continue
            val label = optNullableString(obj, rawKey) ?: continue
            result[code] = label
        }
        return result
    }

    private fun parseNutrients(array: JSONArray?): List<SafetyNutrientEntry> {
        if (array == null) return emptyList()
        val result = ArrayList<SafetyNutrientEntry>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = optNullableString(obj, "id") ?: continue
            val name = optNullableString(obj, "name") ?: continue
            val catalogKey = optNullableString(obj, "catalogKey")
            val organs = parseOrgans(obj.optJSONArray("organs"))
            val evidence = SafetyEvidence.fromRaw(optNullableString(obj, "evidence"))
            val ul = parseUl(obj.optJSONObject("ul"))
            val summary = optNullableString(obj, "summary").orEmpty()
            val advice = parseAdviceList(obj.optJSONArray("advice"))
            val conditionNote = optNullableString(obj, "conditionNote")
            val sources = parseSources(obj.optJSONArray("sources"))
            val note = optNullableString(obj, "note")

            result.add(
                SafetyNutrientEntry(
                    id = id,
                    catalogKey = catalogKey,
                    name = name,
                    organs = organs,
                    evidence = evidence,
                    ul = ul,
                    summary = summary,
                    advice = advice,
                    conditionNote = conditionNote,
                    sources = sources,
                    note = note
                )
            )
        }
        return result
    }

    private fun parseIngredients(array: JSONArray?): List<SafetyIngredientEntry> {
        if (array == null) return emptyList()
        val result = ArrayList<SafetyIngredientEntry>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = optNullableString(obj, "id") ?: continue
            val name = optNullableString(obj, "name") ?: continue
            val aliases = parseStringList(obj.optJSONArray("aliases"))
            val organs = parseOrgans(obj.optJSONArray("organs"))
            val evidence = SafetyEvidence.fromRaw(optNullableString(obj, "evidence"))
            val ul = parseUl(obj.optJSONObject("ul"))
            val summary = optNullableString(obj, "summary").orEmpty()
            val advice = parseAdviceList(obj.optJSONArray("advice"))
            val conditionNote = optNullableString(obj, "conditionNote")
            val sources = parseSources(obj.optJSONArray("sources"))
            val note = optNullableString(obj, "note")

            result.add(
                SafetyIngredientEntry(
                    id = id,
                    name = name,
                    aliases = aliases,
                    organs = organs,
                    evidence = evidence,
                    ul = ul,
                    summary = summary,
                    advice = advice,
                    conditionNote = conditionNote,
                    sources = sources,
                    note = note
                )
            )
        }
        return result
    }

    private fun parseOrgans(array: JSONArray?): List<SafetyOrgan> {
        if (array == null || array.length() == 0) return listOf(SafetyOrgan.OTHER)
        val result = ArrayList<SafetyOrgan>(array.length())
        for (i in 0 until array.length()) {
            val raw = array.opt(i) as? String
            val organ = SafetyOrgan.fromRaw(raw)
            if (organ !in result) {
                result.add(organ)
            }
        }
        return if (result.isEmpty()) listOf(SafetyOrgan.OTHER) else result
    }

    private fun parseUl(obj: JSONObject?): SafetyUlMetadata? {
        if (obj == null) return null
        val value = if (obj.has("value") && !obj.isNull("value")) {
            val parsed = obj.optDouble("value", Double.NaN)
            if (parsed.isFinite()) parsed else null
        } else {
            null
        }
        val unit = optNullableString(obj, "unit").orEmpty()
        val adults = optNullableString(obj, "adults")
        val appliesTo = optNullableString(obj, "appliesTo")
        val otherAuthority = optNullableString(obj, "otherAuthority")
        return SafetyUlMetadata(
            value = value,
            unit = unit,
            adults = adults,
            appliesTo = appliesTo,
            otherAuthority = otherAuthority
        )
    }

    private fun parseAdviceList(array: JSONArray?): List<SafetyAdviceItem> {
        if (array == null) return emptyList()
        val result = ArrayList<SafetyAdviceItem>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val code = SafetyAdviceCode.fromRaw(optNullableString(obj, "code")) ?: continue
            val text = optNullableString(obj, "text") ?: continue
            result.add(SafetyAdviceItem(code = code, text = text))
        }
        return result
    }

    private fun parseSources(array: JSONArray?): List<SafetySource> {
        if (array == null) return emptyList()
        val result = ArrayList<SafetySource>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val title = optNullableString(obj, "title") ?: continue
            val url = optNullableString(obj, "url") ?: continue
            result.add(SafetySource(title = title, url = url))
        }
        return result
    }

    private fun parseStringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val result = ArrayList<String>(array.length())
        for (i in 0 until array.length()) {
            val value = (array.opt(i) as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: continue
            result.add(value)
        }
        return result
    }

    private fun optNullableString(obj: JSONObject, key: String): String? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val raw = obj.opt(key) as? String ?: return null
        return raw.trim().takeIf { it.isNotEmpty() }
    }
}
