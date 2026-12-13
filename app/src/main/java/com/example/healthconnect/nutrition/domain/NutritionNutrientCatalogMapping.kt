package com.example.healthconnect.nutrition.domain

enum class HcNutrientUnit {
    KILOCALORIES,
    GRAMS,
    MILLIGRAMS,
    MICROGRAMS
}

enum class HcNutritionField(
    val hcFieldName: String,
    val unit: HcNutrientUnit,
    val maxInUnit: Double
) {
    ENERGY("energy", HcNutrientUnit.KILOCALORIES, 100_000.0),
    BIOTIN("biotin", HcNutrientUnit.MICROGRAMS, 100_000_000.0),
    CAFFEINE("caffeine", HcNutrientUnit.MILLIGRAMS, 100_000.0),
    CALCIUM("calcium", HcNutrientUnit.MILLIGRAMS, 100_000.0),
    CHOLESTEROL("cholesterol", HcNutrientUnit.MILLIGRAMS, 100_000.0),
    CHROMIUM("chromium", HcNutrientUnit.MICROGRAMS, 100_000_000.0),
    COPPER("copper", HcNutrientUnit.MILLIGRAMS, 100_000.0),
    DIETARY_FIBER("dietaryFiber", HcNutrientUnit.GRAMS, 100_000.0),
    FOLATE("folate", HcNutrientUnit.MICROGRAMS, 100_000_000.0),
    IODINE("iodine", HcNutrientUnit.MICROGRAMS, 100_000_000.0),
    IRON("iron", HcNutrientUnit.MILLIGRAMS, 100_000.0),
    MAGNESIUM("magnesium", HcNutrientUnit.MILLIGRAMS, 100_000.0),
    MANGANESE("manganese", HcNutrientUnit.MILLIGRAMS, 100_000.0),
    MOLYBDENUM("molybdenum", HcNutrientUnit.MICROGRAMS, 100_000_000.0),
    MONOUNSATURATED_FAT("monounsaturatedFat", HcNutrientUnit.GRAMS, 100_000.0),
    NIACIN("niacin", HcNutrientUnit.MILLIGRAMS, 100_000.0),
    PANTOTHENIC_ACID("pantothenicAcid", HcNutrientUnit.MILLIGRAMS, 100_000.0),
    PHOSPHORUS("phosphorus", HcNutrientUnit.MILLIGRAMS, 100_000.0),
    POLYUNSATURATED_FAT("polyunsaturatedFat", HcNutrientUnit.GRAMS, 100_000.0),
    POTASSIUM("potassium", HcNutrientUnit.MILLIGRAMS, 100_000.0),
    PROTEIN("protein", HcNutrientUnit.GRAMS, 100_000.0),
    RIBOFLAVIN("riboflavin", HcNutrientUnit.MILLIGRAMS, 100_000.0),
    SATURATED_FAT("saturatedFat", HcNutrientUnit.GRAMS, 100_000.0),
    SELENIUM("selenium", HcNutrientUnit.MICROGRAMS, 100_000_000.0),
    SODIUM("sodium", HcNutrientUnit.MILLIGRAMS, 100_000.0),
    SUGAR("sugar", HcNutrientUnit.GRAMS, 100_000.0),
    THIAMIN("thiamin", HcNutrientUnit.MILLIGRAMS, 100_000.0),
    TOTAL_CARBOHYDRATE("totalCarbohydrate", HcNutrientUnit.GRAMS, 100_000.0),
    TOTAL_FAT("totalFat", HcNutrientUnit.GRAMS, 100_000.0),
    TRANS_FAT("transFat", HcNutrientUnit.GRAMS, 100_000.0),
    VITAMIN_A("vitaminA", HcNutrientUnit.MICROGRAMS, 100_000_000.0),
    VITAMIN_B12("vitaminB12", HcNutrientUnit.MICROGRAMS, 100_000_000.0),
    VITAMIN_B6("vitaminB6", HcNutrientUnit.MILLIGRAMS, 100_000.0),
    VITAMIN_C("vitaminC", HcNutrientUnit.MILLIGRAMS, 100_000.0),
    VITAMIN_D("vitaminD", HcNutrientUnit.MICROGRAMS, 100_000_000.0),
    VITAMIN_E("vitaminE", HcNutrientUnit.MILLIGRAMS, 100_000.0),
    VITAMIN_K("vitaminK", HcNutrientUnit.MICROGRAMS, 100_000_000.0),
    ZINC("zinc", HcNutrientUnit.MILLIGRAMS, 100_000.0)
}

/**
 * Complete, exact partition of all 98 catalog nutrient keys between mapped Health Connect
 * `NutritionRecord` fields (38 keys) and unmapped catalog nutrients (60 keys).
 *
 * Derived Health Connect fields (`energyFromFat`, `unsaturatedFat`) and uncatalogued
 * Health Connect fields (`chloride`, `folicAcid`) are intentionally never populated.
 */
object NutritionNutrientCatalogMapping {

    val mappedFieldByCatalogKey: Map<String, HcNutritionField> = linkedMapOf(
        "energy_kcal" to HcNutritionField.ENERGY,
        "caffeine_mg" to HcNutritionField.CAFFEINE,
        "vitamin_b1_mg" to HcNutritionField.THIAMIN,
        "vitamin_b2_mg" to HcNutritionField.RIBOFLAVIN,
        "vitamin_b3_mg" to HcNutritionField.NIACIN,
        "vitamin_b5_mg" to HcNutritionField.PANTOTHENIC_ACID,
        "vitamin_b6_mg" to HcNutritionField.VITAMIN_B6,
        "vitamin_b12_ug" to HcNutritionField.VITAMIN_B12,
        "biotin_ug" to HcNutritionField.BIOTIN,
        // Note: folate_ug is stored in the catalog as µg DFE (when reported, otherwise total folate),
        // while Health Connect's NutritionRecord.folate field is a plain Mass. No conversion is invented;
        // the catalog µg value is written directly as Mass.micrograms.
        "folate_ug" to HcNutritionField.FOLATE,
        // Note: vitamin_a_ug is stored in the catalog as µg RAE per catalog definition;
        // written directly as Mass.micrograms with no invented conversion.
        "vitamin_a_ug" to HcNutritionField.VITAMIN_A,
        "vitamin_c_mg" to HcNutritionField.VITAMIN_C,
        "vitamin_d_ug" to HcNutritionField.VITAMIN_D,
        // Note: vitamin_e_mg is stored in the catalog as mg alpha-tocopherol per catalog definition;
        // written directly as Mass.milligrams with no invented conversion.
        "vitamin_e_mg" to HcNutritionField.VITAMIN_E,
        "vitamin_k_ug" to HcNutritionField.VITAMIN_K,
        "calcium_mg" to HcNutritionField.CALCIUM,
        "copper_mg" to HcNutritionField.COPPER,
        "iron_mg" to HcNutritionField.IRON,
        "magnesium_mg" to HcNutritionField.MAGNESIUM,
        "manganese_mg" to HcNutritionField.MANGANESE,
        "phosphorus_mg" to HcNutritionField.PHOSPHORUS,
        "potassium_mg" to HcNutritionField.POTASSIUM,
        "selenium_ug" to HcNutritionField.SELENIUM,
        "sodium_mg" to HcNutritionField.SODIUM,
        "zinc_mg" to HcNutritionField.ZINC,
        "chromium_ug" to HcNutritionField.CHROMIUM,
        "iodine_ug" to HcNutritionField.IODINE,
        "molybdenum_ug" to HcNutritionField.MOLYBDENUM,
        "carbs_g" to HcNutritionField.TOTAL_CARBOHYDRATE,
        "fiber_g" to HcNutritionField.DIETARY_FIBER,
        "sugars_g" to HcNutritionField.SUGAR,
        "fat_g" to HcNutritionField.TOTAL_FAT,
        "monounsaturated_fat_g" to HcNutritionField.MONOUNSATURATED_FAT,
        "polyunsaturated_fat_g" to HcNutritionField.POLYUNSATURATED_FAT,
        "saturated_fat_g" to HcNutritionField.SATURATED_FAT,
        "trans_fat_g" to HcNutritionField.TRANS_FAT,
        "cholesterol_mg" to HcNutritionField.CHOLESTEROL,
        "protein_g" to HcNutritionField.PROTEIN
    )

    val mappedCatalogKeys: Set<String> = mappedFieldByCatalogKey.keys

    val unmappedCatalogKeys: Set<String> = linkedSetOf(
        "alcohol_g",
        "ash_g",
        "water_g",
        "choline_mg",
        "alpha_carotene_ug",
        "beta_carotene_ug",
        "beta_cryptoxanthin_ug",
        "lutein_zeaxanthin_ug",
        "lycopene_ug",
        "retinol_ug",
        "beta_tocopherol_mg",
        "delta_tocopherol_mg",
        "gamma_tocopherol_mg",
        "net_carbs_g",
        "starch_g",
        "fructose_g",
        "galactose_g",
        "glucose_g",
        "lactose_g",
        "maltose_g",
        "sucrose_g",
        "omega3_g",
        "ala_g",
        "dha_g",
        "epa_g",
        "omega6_g",
        "aa_g",
        "la_g",
        "alanine_g",
        "arginine_g",
        "aspartic_acid_g",
        "cystine_g",
        "glutamic_acid_g",
        "glycine_g",
        "histidine_g",
        "hydroxyproline_g",
        "isoleucine_g",
        "leucine_g",
        "lysine_g",
        "methionine_g",
        "phenylalanine_g",
        "proline_g",
        "serine_g",
        "threonine_g",
        "tryptophan_g",
        "tyrosine_g",
        "valine_g",
        "bhb_g",
        "oxalate_mg",
        "phytate_mg",
        "fluoride_ug",
        "insoluble_fiber_g",
        "soluble_fiber_g",
        "allulose_g",
        "added_sugars_g",
        "sugar_alcohol_g",
        "phytosterol_mg",
        "taurine_g",
        "inositol_mg",
        "paba_mg"
    )

    fun fieldForCatalogKey(catalogKey: String): HcNutritionField? =
        mappedFieldByCatalogKey[catalogKey]
}
