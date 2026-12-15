package com.example.safety.domain

enum class SafetyOrgan(val rawId: String) {
    LIVER("liver"),
    KIDNEY("kidney"),
    NERVES("nerves"),
    DIGESTIVE("digestive"),
    HEART("heart"),
    OTHER("other");

    companion object {
        fun fromRaw(raw: String?): SafetyOrgan {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.rawId == normalized } ?: OTHER
        }
    }
}

enum class SafetyEvidence(val rawId: String) {
    ESTABLISHED_LIMIT("ESTABLISHED_LIMIT"),
    ODS_STATEMENT("ODS_STATEMENT"),
    REASSURANCE("REASSURANCE"),
    LIVERTOX_A("LIVERTOX_A"),
    LIVERTOX_B("LIVERTOX_B"),
    CASE_REPORTS_LISTING("CASE_REPORTS_LISTING"),
    INFO("INFO");

    val isDiaryRiskWithoutCondition: Boolean
        get() = this == LIVERTOX_A || this == LIVERTOX_B || this == CASE_REPORTS_LISTING

    val isIngredientInfoInConditionMode: Boolean
        get() = this == ODS_STATEMENT || this == REASSURANCE

    companion object {
        fun fromRaw(raw: String?): SafetyEvidence {
            val normalized = raw?.trim()?.uppercase().orEmpty()
            return entries.firstOrNull { it.rawId == normalized } ?: INFO
        }
    }
}

enum class SafetyAdviceCode(val rawCode: String) {
    LOWER_DOSE("LOWER_DOSE"),
    SPLIT_DOSE("SPLIT_DOSE"),
    WITH_FOOD("WITH_FOOD"),
    SEPARATE_FROM("SEPARATE_FROM"),
    DRINK_WATER("DRINK_WATER"),
    ASK_CLINICIAN("ASK_CLINICIAN"),
    STOP_IF_SYMPTOMS("STOP_IF_SYMPTOMS"),
    CHECK_LABEL("CHECK_LABEL");

    companion object {
        fun fromRaw(raw: String?): SafetyAdviceCode? {
            val normalized = raw?.trim()?.uppercase().orEmpty()
            return entries.firstOrNull { it.rawCode == normalized }
        }
    }
}

enum class SafetyTier {
    NONE,
    CAUTION,
    HIGH,
    INFO
}

data class SafetySource(
    val title: String,
    val url: String
)

data class SafetyUlMetadata(
    val value: Double?,
    val unit: String,
    val adults: String?,
    val appliesTo: String?,
    val otherAuthority: String?
)

data class SafetyAdviceItem(
    val code: SafetyAdviceCode,
    val text: String
)

data class SafetyNutrientEntry(
    val id: String,
    val catalogKey: String?,
    val name: String,
    val organs: List<SafetyOrgan>,
    val evidence: SafetyEvidence,
    val ul: SafetyUlMetadata?,
    val summary: String,
    val advice: List<SafetyAdviceItem>,
    val conditionNote: String?,
    val sources: List<SafetySource>,
    val note: String?
)

data class SafetyIngredientEntry(
    val id: String,
    val name: String,
    val aliases: List<String>,
    val organs: List<SafetyOrgan>,
    val evidence: SafetyEvidence,
    val ul: SafetyUlMetadata?,
    val summary: String,
    val advice: List<SafetyAdviceItem>,
    val conditionNote: String?,
    val sources: List<SafetySource>,
    val note: String?
)

data class SafetyNotesDocument(
    val schemaVersion: Int,
    val status: String,
    val disclaimer: String,
    val watchSigns: String,
    val watchSignsSources: List<SafetySource>,
    val adviceCodes: Map<SafetyAdviceCode, String>,
    val nutrients: List<SafetyNutrientEntry>,
    val ingredients: List<SafetyIngredientEntry>
) {
    companion object {
        val EMPTY = SafetyNotesDocument(
            schemaVersion = 0,
            status = "",
            disclaimer = "",
            watchSigns = "",
            watchSignsSources = emptyList(),
            adviceCodes = emptyMap(),
            nutrients = emptyList(),
            ingredients = emptyList()
        )
    }
}
