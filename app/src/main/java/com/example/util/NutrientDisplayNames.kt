package com.example.util

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.example.R
import java.util.Locale

/**
 * UI-layer display name resolver for the 98 catalog nutrients and 6 nutrient groups.
 * Storage, database rows, CSV/domain models, and sorting keys remain canonical English.
 */
object NutrientDisplayNames {

    val nutrientStringResByKey: Map<String, Int> = mapOf(
        "energy_kcal" to R.string.nutrient_name_energy_kcal,
        "alcohol_g" to R.string.nutrient_name_alcohol_g,
        "ash_g" to R.string.nutrient_name_ash_g,
        "caffeine_mg" to R.string.nutrient_name_caffeine_mg,
        "water_g" to R.string.nutrient_name_water_g,
        "vitamin_b1_mg" to R.string.nutrient_name_vitamin_b1_mg,
        "vitamin_b2_mg" to R.string.nutrient_name_vitamin_b2_mg,
        "vitamin_b3_mg" to R.string.nutrient_name_vitamin_b3_mg,
        "vitamin_b5_mg" to R.string.nutrient_name_vitamin_b5_mg,
        "vitamin_b6_mg" to R.string.nutrient_name_vitamin_b6_mg,
        "vitamin_b12_ug" to R.string.nutrient_name_vitamin_b12_ug,
        "biotin_ug" to R.string.nutrient_name_biotin_ug,
        "choline_mg" to R.string.nutrient_name_choline_mg,
        "folate_ug" to R.string.nutrient_name_folate_ug,
        "vitamin_a_ug" to R.string.nutrient_name_vitamin_a_ug,
        "alpha_carotene_ug" to R.string.nutrient_name_alpha_carotene_ug,
        "beta_carotene_ug" to R.string.nutrient_name_beta_carotene_ug,
        "beta_cryptoxanthin_ug" to R.string.nutrient_name_beta_cryptoxanthin_ug,
        "lutein_zeaxanthin_ug" to R.string.nutrient_name_lutein_zeaxanthin_ug,
        "lycopene_ug" to R.string.nutrient_name_lycopene_ug,
        "retinol_ug" to R.string.nutrient_name_retinol_ug,
        "vitamin_c_mg" to R.string.nutrient_name_vitamin_c_mg,
        "vitamin_d_ug" to R.string.nutrient_name_vitamin_d_ug,
        "vitamin_e_mg" to R.string.nutrient_name_vitamin_e_mg,
        "beta_tocopherol_mg" to R.string.nutrient_name_beta_tocopherol_mg,
        "delta_tocopherol_mg" to R.string.nutrient_name_delta_tocopherol_mg,
        "gamma_tocopherol_mg" to R.string.nutrient_name_gamma_tocopherol_mg,
        "vitamin_k_ug" to R.string.nutrient_name_vitamin_k_ug,
        "calcium_mg" to R.string.nutrient_name_calcium_mg,
        "copper_mg" to R.string.nutrient_name_copper_mg,
        "iron_mg" to R.string.nutrient_name_iron_mg,
        "magnesium_mg" to R.string.nutrient_name_magnesium_mg,
        "manganese_mg" to R.string.nutrient_name_manganese_mg,
        "phosphorus_mg" to R.string.nutrient_name_phosphorus_mg,
        "potassium_mg" to R.string.nutrient_name_potassium_mg,
        "selenium_ug" to R.string.nutrient_name_selenium_ug,
        "sodium_mg" to R.string.nutrient_name_sodium_mg,
        "zinc_mg" to R.string.nutrient_name_zinc_mg,
        "carbs_g" to R.string.nutrient_name_carbs_g,
        "fiber_g" to R.string.nutrient_name_fiber_g,
        "net_carbs_g" to R.string.nutrient_name_net_carbs_g,
        "starch_g" to R.string.nutrient_name_starch_g,
        "sugars_g" to R.string.nutrient_name_sugars_g,
        "fructose_g" to R.string.nutrient_name_fructose_g,
        "galactose_g" to R.string.nutrient_name_galactose_g,
        "glucose_g" to R.string.nutrient_name_glucose_g,
        "lactose_g" to R.string.nutrient_name_lactose_g,
        "maltose_g" to R.string.nutrient_name_maltose_g,
        "sucrose_g" to R.string.nutrient_name_sucrose_g,
        "fat_g" to R.string.nutrient_name_fat_g,
        "monounsaturated_fat_g" to R.string.nutrient_name_monounsaturated_fat_g,
        "polyunsaturated_fat_g" to R.string.nutrient_name_polyunsaturated_fat_g,
        "omega3_g" to R.string.nutrient_name_omega3_g,
        "ala_g" to R.string.nutrient_name_ala_g,
        "dha_g" to R.string.nutrient_name_dha_g,
        "epa_g" to R.string.nutrient_name_epa_g,
        "omega6_g" to R.string.nutrient_name_omega6_g,
        "aa_g" to R.string.nutrient_name_aa_g,
        "la_g" to R.string.nutrient_name_la_g,
        "saturated_fat_g" to R.string.nutrient_name_saturated_fat_g,
        "trans_fat_g" to R.string.nutrient_name_trans_fat_g,
        "cholesterol_mg" to R.string.nutrient_name_cholesterol_mg,
        "protein_g" to R.string.nutrient_name_protein_g,
        "alanine_g" to R.string.nutrient_name_alanine_g,
        "arginine_g" to R.string.nutrient_name_arginine_g,
        "aspartic_acid_g" to R.string.nutrient_name_aspartic_acid_g,
        "cystine_g" to R.string.nutrient_name_cystine_g,
        "glutamic_acid_g" to R.string.nutrient_name_glutamic_acid_g,
        "glycine_g" to R.string.nutrient_name_glycine_g,
        "histidine_g" to R.string.nutrient_name_histidine_g,
        "hydroxyproline_g" to R.string.nutrient_name_hydroxyproline_g,
        "isoleucine_g" to R.string.nutrient_name_isoleucine_g,
        "leucine_g" to R.string.nutrient_name_leucine_g,
        "lysine_g" to R.string.nutrient_name_lysine_g,
        "methionine_g" to R.string.nutrient_name_methionine_g,
        "phenylalanine_g" to R.string.nutrient_name_phenylalanine_g,
        "proline_g" to R.string.nutrient_name_proline_g,
        "serine_g" to R.string.nutrient_name_serine_g,
        "threonine_g" to R.string.nutrient_name_threonine_g,
        "tryptophan_g" to R.string.nutrient_name_tryptophan_g,
        "tyrosine_g" to R.string.nutrient_name_tyrosine_g,
        "valine_g" to R.string.nutrient_name_valine_g,
        "bhb_g" to R.string.nutrient_name_bhb_g,
        "oxalate_mg" to R.string.nutrient_name_oxalate_mg,
        "phytate_mg" to R.string.nutrient_name_phytate_mg,
        "chromium_ug" to R.string.nutrient_name_chromium_ug,
        "fluoride_ug" to R.string.nutrient_name_fluoride_ug,
        "iodine_ug" to R.string.nutrient_name_iodine_ug,
        "molybdenum_ug" to R.string.nutrient_name_molybdenum_ug,
        "insoluble_fiber_g" to R.string.nutrient_name_insoluble_fiber_g,
        "soluble_fiber_g" to R.string.nutrient_name_soluble_fiber_g,
        "allulose_g" to R.string.nutrient_name_allulose_g,
        "added_sugars_g" to R.string.nutrient_name_added_sugars_g,
        "sugar_alcohol_g" to R.string.nutrient_name_sugar_alcohol_g,
        "phytosterol_mg" to R.string.nutrient_name_phytosterol_mg,
        "taurine_g" to R.string.nutrient_name_taurine_g,
        "inositol_mg" to R.string.nutrient_name_inositol_mg,
        "paba_mg" to R.string.nutrient_name_paba_mg
    )

    val groupStringResByName: Map<String, Int> = mapOf(
        "General" to R.string.category_general,
        "Vitamins" to R.string.category_vitamins,
        "Minerals" to R.string.category_minerals,
        "Carbohydrates" to R.string.category_carbohydrates,
        "Lipids" to R.string.category_lipids,
        "Protein" to R.string.category_protein
    )

    private val groupStringResByLowerName: Map<String, Int> =
        groupStringResByName.entries.associate { (name, resId) -> name.lowercase(Locale.US) to resId }

    @StringRes
    fun nutrientStringResOrNull(key: String): Int? = nutrientStringResByKey[key]

    @StringRes
    fun groupStringResOrNull(group: String): Int? =
        groupStringResByName[group] ?: groupStringResByLowerName[group.lowercase(Locale.US)]

    fun nutrientName(resources: Resources, key: String, fallback: String): String =
        nutrientName(resources::getString, key, fallback)

    fun nutrientName(lookup: (Int) -> String, key: String, fallback: String): String {
        val resId = nutrientStringResByKey[key] ?: return fallback
        return lookup(resId)
    }

    fun groupName(resources: Resources, group: String, fallback: String = group): String =
        groupName(resources::getString, group, fallback)

    fun groupName(lookup: (Int) -> String, group: String, fallback: String = group): String {
        val resId = groupStringResOrNull(group) ?: return fallback
        return lookup(resId)
    }

    fun matchesSearch(
        query: String,
        nutrientKey: String,
        englishName: String,
        englishGroup: String,
        lookup: (Int) -> String
    ): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        val localizedName = nutrientName(lookup, nutrientKey, englishName)
        val localizedGroup = groupName(lookup, englishGroup)
        return englishName.contains(trimmed, ignoreCase = true) ||
            englishGroup.contains(trimmed, ignoreCase = true) ||
            localizedName.contains(trimmed, ignoreCase = true) ||
            localizedGroup.contains(trimmed, ignoreCase = true)
    }

    fun matchesSearch(
        query: String,
        nutrientKey: String,
        englishName: String,
        englishGroup: String,
        resources: Resources
    ): Boolean = matchesSearch(
        query = query,
        nutrientKey = nutrientKey,
        englishName = englishName,
        englishGroup = englishGroup,
        lookup = resources::getString
    )

    @Composable
    fun nutrientName(key: String, fallback: String): String {
        val resources = LocalContext.current.resources
        return nutrientName(resources, key, fallback)
    }

    @Composable
    fun groupName(group: String, fallback: String = group): String {
        val resources = LocalContext.current.resources
        return groupName(resources, group, fallback)
    }
}
