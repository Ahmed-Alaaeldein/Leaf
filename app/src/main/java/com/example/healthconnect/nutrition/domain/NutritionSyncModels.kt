package com.example.healthconnect.nutrition.domain

const val NUTRITION_WRITE_BATCH_SIZE = 100

data class NutritionBatchOutcome<T>(
    val items: List<T>,
    val error: Throwable? = null
) {
    val isSuccess: Boolean get() = error == null
}

sealed interface NutritionWriteResult {
    data class Completed(
        val batches: List<NutritionBatchOutcome<MappedNutritionRecord>>
    ) : NutritionWriteResult

    data object Unavailable : NutritionWriteResult

    data class PermissionRevoked(
        val completedBatches: List<NutritionBatchOutcome<MappedNutritionRecord>> = emptyList()
    ) : NutritionWriteResult
}

sealed interface NutritionDeleteResult {
    data class Completed(
        val batches: List<NutritionBatchOutcome<String>>
    ) : NutritionDeleteResult

    data object Unavailable : NutritionDeleteResult

    data class PermissionRevoked(
        val completedBatches: List<NutritionBatchOutcome<String>> = emptyList()
    ) : NutritionDeleteResult
}

enum class NutritionSyncStateStatus {
    DISABLED,
    NO_PERMISSION,
    UNAVAILABLE,
    IDLE,
    SYNCING,
    ERROR
}

enum class NutritionSyncTrigger {
    APP_START,
    APP_RESUME,
    DIARY_CHANGE,
    SETTING_ENABLED,
    MANUAL
}

data class NutritionSyncStatus(
    val state: NutritionSyncStateStatus = NutritionSyncStateStatus.DISABLED,
    val lastWriteTimeMs: Long? = null,
    val upsertedCount: Int = 0,
    val deletedCount: Int = 0,
    val pendingCount: Int = 0
)
