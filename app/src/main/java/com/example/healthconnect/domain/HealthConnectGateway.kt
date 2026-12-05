package com.example.healthconnect.domain

import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import com.example.activityextras.domain.ActivityExtraMetric
import com.example.activityextras.domain.RawActivityExtrasSnapshot
import com.example.vitals.domain.RawVitalsSnapshot
import com.example.vitals.domain.VitalsMetricType
import java.time.Instant

interface HealthConnectGateway {
    fun stepsPermission(): String
    fun activeCaloriesPermission(): String
    fun distancePermission(): String = DEFAULT_ACTIVITY_EXTRAS_PERMISSIONS.getValue(ActivityExtraMetric.DISTANCE)
    fun exercisePermission(): String = DEFAULT_ACTIVITY_EXTRAS_PERMISSIONS.getValue(ActivityExtraMetric.EXERCISE)
    fun totalCaloriesPermission(): String =
        DEFAULT_ACTIVITY_EXTRAS_PERMISSIONS.getValue(ActivityExtraMetric.TOTAL_CALORIES)
    fun requiredPermissions(): Set<String> = setOf(stepsPermission(), activeCaloriesPermission())
    fun vitalsPermissionsMap(): Map<VitalsMetricType, String> = DEFAULT_VITALS_PERMISSIONS
    fun vitalsPermissions(): Set<String> = vitalsPermissionsMap().values.toSet()
    fun activityExtrasPermissionsMap(): Map<ActivityExtraMetric, String> = DEFAULT_ACTIVITY_EXTRAS_PERMISSIONS
    fun activityExtrasPermissions(): Set<String> = activityExtrasPermissionsMap().values.toSet()
    fun createPermissionRequestContract(): ActivityResultContract<Set<String>, Set<String>>
    fun createHealthConnectSettingsIntent(): Intent
    suspend fun getAvailability(): HealthConnectAvailability
    suspend fun getGrantedPermissions(): Set<String>
    suspend fun readTodayTotals(startTime: Instant, endTime: Instant): HealthConnectTodayTotals
    suspend fun readActiveCaloriesKcal(startTime: Instant, endTime: Instant): Double? = null
    suspend fun readSleepAndVitals(
        dayStart: Instant,
        windowEnd: Instant,
        sleepSearchStart: Instant,
        grantedPermissions: Set<String>
    ): RawVitalsSnapshot? = null
    suspend fun readActivityExtras(
        dayStart: Instant,
        windowEnd: Instant,
        grantedPermissions: Set<String>
    ): RawActivityExtrasSnapshot? = null

    companion object {
        val DEFAULT_VITALS_PERMISSIONS: Map<VitalsMetricType, String> = mapOf(
            VitalsMetricType.SLEEP to "android.permission.health.READ_SLEEP",
            VitalsMetricType.HEART_RATE to "android.permission.health.READ_HEART_RATE",
            VitalsMetricType.RESTING_HEART_RATE to "android.permission.health.READ_RESTING_HEART_RATE",
            VitalsMetricType.HRV to "android.permission.health.READ_HEART_RATE_VARIABILITY",
            VitalsMetricType.OXYGEN_SATURATION to "android.permission.health.READ_OXYGEN_SATURATION",
            VitalsMetricType.RESPIRATORY_RATE to "android.permission.health.READ_RESPIRATORY_RATE",
            VitalsMetricType.BODY_TEMPERATURE to "android.permission.health.READ_BODY_TEMPERATURE",
            VitalsMetricType.BLOOD_PRESSURE to "android.permission.health.READ_BLOOD_PRESSURE",
            VitalsMetricType.BLOOD_GLUCOSE to "android.permission.health.READ_BLOOD_GLUCOSE"
        )

        val DEFAULT_ACTIVITY_EXTRAS_PERMISSIONS: Map<ActivityExtraMetric, String> = mapOf(
            ActivityExtraMetric.DISTANCE to "android.permission.health.READ_DISTANCE",
            ActivityExtraMetric.EXERCISE to "android.permission.health.READ_EXERCISE",
            ActivityExtraMetric.TOTAL_CALORIES to "android.permission.health.READ_TOTAL_CALORIES_BURNED"
        )
    }
}
