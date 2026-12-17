package com.example.healthconnect.hydration.domain

const val HYDRATION_WRITE_BATCH_SIZE = 100

data class HydrationBatchOutcome<T>(
    val items: List<T>,
    val error: Throwable? = null
) {
    val isSuccess: Boolean get() = error == null
}

sealed interface HydrationWriteResult {
    data class Completed(
        val batches: List<HydrationBatchOutcome<MappedHydrationRecord>>
    ) : HydrationWriteResult

    data object Unavailable : HydrationWriteResult

    data class PermissionRevoked(
        val completedBatches: List<HydrationBatchOutcome<MappedHydrationRecord>> = emptyList()
    ) : HydrationWriteResult
}

sealed interface HydrationDeleteResult {
    data class Completed(
        val batches: List<HydrationBatchOutcome<String>>
    ) : HydrationDeleteResult

    data object Unavailable : HydrationDeleteResult

    data class PermissionRevoked(
        val completedBatches: List<HydrationBatchOutcome<String>> = emptyList()
    ) : HydrationDeleteResult
}

enum class HydrationSyncStateStatus {
    DISABLED,
    NO_PERMISSION,
    UNAVAILABLE,
    IDLE,
    SYNCING,
    ERROR
}

enum class HydrationSyncTrigger {
    APP_START,
    APP_RESUME,
    WATER_LOG_CHANGE,
    SETTING_ENABLED,
    MANUAL
}

data class HydrationSyncStatus(
    val state: HydrationSyncStateStatus = HydrationSyncStateStatus.DISABLED,
    val lastWriteTimeMs: Long? = null,
    val upsertedCount: Int = 0,
    val deletedCount: Int = 0,
    val pendingCount: Int = 0
)
