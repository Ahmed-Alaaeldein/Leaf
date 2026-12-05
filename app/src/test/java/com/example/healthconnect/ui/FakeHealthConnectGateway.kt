package com.example.healthconnect.ui

import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import com.example.activityextras.domain.RawActivityExtrasSnapshot
import com.example.healthconnect.domain.HealthConnectAvailability
import com.example.healthconnect.domain.HealthConnectGateway
import com.example.healthconnect.domain.HealthConnectTodayTotals
import java.time.Instant

class FakeHealthConnectGateway(
    var availability: HealthConnectAvailability = HealthConnectAvailability.AVAILABLE,
    var grantedPermissions: Set<String> = emptySet(),
    var nextTotals: HealthConnectTodayTotals = HealthConnectTodayTotals(
        steps = 6420L,
        activeCaloriesKcal = 312.4,
        dataOrigins = listOf("com.tracker.one"),
        readTimestamp = Instant.parse("2026-03-08T17:15:00Z")
    ),
    var availabilityError: Throwable? = null,
    var grantedPermissionsError: Throwable? = null,
    var readError: Throwable? = null,
    var nextActivitySnapshot: RawActivityExtrasSnapshot? = null,
    var activityReadError: Throwable? = null
) : HealthConnectGateway {

    val recordedWindows = mutableListOf<Pair<Instant, Instant>>()
    var availabilityCalls = 0
        private set
    var grantedPermissionCalls = 0
        private set
    var readCalls = 0
        private set
    var activityReadCalls = 0
        private set

    var customReadHandler: (suspend (Instant, Instant) -> HealthConnectTodayTotals)? = null
    var customActivityReadHandler: (suspend (Instant, Instant, Set<String>) -> RawActivityExtrasSnapshot?)? = null

    override fun stepsPermission(): String = PERMISSION_READ_STEPS

    override fun activeCaloriesPermission(): String = PERMISSION_READ_ACTIVE_CALORIES_BURNED

    override fun distancePermission(): String = PERMISSION_READ_DISTANCE

    override fun exercisePermission(): String = PERMISSION_READ_EXERCISE

    override fun totalCaloriesPermission(): String = PERMISSION_READ_TOTAL_CALORIES_BURNED

    override fun createPermissionRequestContract(): ActivityResultContract<Set<String>, Set<String>> =
        object : ActivityResultContract<Set<String>, Set<String>>() {
            override fun createIntent(context: Context, input: Set<String>): Intent =
                Intent(ACTION_FAKE_PERMISSION_REQUEST).putStringArrayListExtra(
                    EXTRA_PERMISSIONS,
                    ArrayList(input)
                )

            override fun parseResult(resultCode: Int, intent: Intent?): Set<String> =
                intent?.getStringArrayListExtra(EXTRA_PERMISSIONS)?.toSet() ?: emptySet()
        }

    override fun createHealthConnectSettingsIntent(): Intent =
        Intent(ACTION_FAKE_HC_SETTINGS)

    override suspend fun getAvailability(): HealthConnectAvailability {
        availabilityCalls += 1
        availabilityError?.let { throw it }
        return availability
    }

    override suspend fun getGrantedPermissions(): Set<String> {
        grantedPermissionCalls += 1
        grantedPermissionsError?.let { throw it }
        return grantedPermissions
    }

    override suspend fun readTodayTotals(
        startTime: Instant,
        endTime: Instant
    ): HealthConnectTodayTotals {
        readCalls += 1
        recordedWindows.add(startTime to endTime)
        customReadHandler?.let { handler ->
            return handler(startTime, endTime)
        }
        readError?.let { throw it }
        return nextTotals
    }

    override suspend fun readActivityExtras(
        dayStart: Instant,
        windowEnd: Instant,
        grantedPermissions: Set<String>
    ): RawActivityExtrasSnapshot? {
        activityReadCalls += 1
        customActivityReadHandler?.let { handler ->
            return handler(dayStart, windowEnd, grantedPermissions)
        }
        activityReadError?.let { throw it }
        nextActivitySnapshot?.let { return it }
        val map = activityExtrasPermissionsMap()
        val granted = map.filterValues { it in grantedPermissions }.keys
        return RawActivityExtrasSnapshot(grantedMetrics = granted)
    }

    companion object {
        const val PERMISSION_READ_STEPS = "android.permission.health.READ_STEPS"
        const val PERMISSION_READ_ACTIVE_CALORIES_BURNED =
            "android.permission.health.READ_ACTIVE_CALORIES_BURNED"
        const val PERMISSION_READ_DISTANCE = "android.permission.health.READ_DISTANCE"
        const val PERMISSION_READ_EXERCISE = "android.permission.health.READ_EXERCISE"
        const val PERMISSION_READ_TOTAL_CALORIES_BURNED =
            "android.permission.health.READ_TOTAL_CALORIES_BURNED"
        const val ACTION_FAKE_PERMISSION_REQUEST = "com.example.healthconnect.FAKE_PERMISSION_REQUEST"
        const val ACTION_FAKE_HC_SETTINGS = "com.example.healthconnect.FAKE_HC_SETTINGS"
        const val EXTRA_PERMISSIONS = "permissions"
    }
}
