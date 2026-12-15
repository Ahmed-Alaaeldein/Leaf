package com.example.safety.domain

/**
 * Authoritative fallback mapping from Phase 49A `safety_notes.json` `nutrients[].id` values
 * to the app's nutrition catalog keys (`assets/foodsdata/nutrients.json`).
 *
 * Notice:
 * - `vitamin_a_retinol` maps strictly to `retinol_ug` (preformed retinol) and NEVER to `vitamin_a_ug` (RAE total),
 *   because beta-carotene in RAE has no upper limit.
 * - Optional `catalogKey` on a parsed [SafetyNutrientEntry] takes precedence over this fallback map so future
 *   content updates can add nutrients without code changes.
 */
object SafetyCatalogMapping {

    val CATALOG_KEY_BY_ID: Map<String, String> = linkedMapOf(
        "vitamin_a_retinol" to "retinol_ug",
        "niacin_supplemental" to "vitamin_b3_mg",
        "vitamin_b6" to "vitamin_b6_mg",
        "iron" to "iron_mg",
        "zinc" to "zinc_mg",
        "magnesium_supplemental" to "magnesium_mg",
        "calcium" to "calcium_mg",
        "vitamin_d" to "vitamin_d_ug",
        "vitamin_c" to "vitamin_c_mg",
        "selenium" to "selenium_ug",
        "potassium" to "potassium_mg",
        "protein" to "protein_g"
    )

    val SUPPLEMENT_ONLY_ENTRY_IDS: Set<String> = setOf(
        "niacin_supplemental",
        "magnesium_supplemental"
    )

    val DEFAULT_SAFETY_CATALOG_KEYS: Set<String> = CATALOG_KEY_BY_ID.values.toSet()

    fun resolveCatalogKey(entry: SafetyNutrientEntry): String? {
        val explicit = entry.catalogKey?.trim()?.takeIf { it.isNotEmpty() }
        return explicit ?: CATALOG_KEY_BY_ID[entry.id]
    }

    fun resolveAllCatalogKeys(document: SafetyNotesDocument): Set<String> {
        val resolved = linkedSetOf<String>()
        for (entry in document.nutrients) {
            resolveCatalogKey(entry)?.let { resolved.add(it) }
        }
        resolved.addAll(DEFAULT_SAFETY_CATALOG_KEYS)
        return resolved
    }
}
