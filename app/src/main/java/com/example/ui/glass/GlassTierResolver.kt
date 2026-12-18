package com.example.ui.glass

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import java.util.concurrent.atomic.AtomicBoolean

enum class GlassTier {
    OFF,
    STATIC,
    BLUR,
    REFRACT
}

data class GlassEnvironmentState(
    val isPowerSave: Boolean = false,
    val thermalStatus: Int = PowerManager.THERMAL_STATUS_NONE
)

/**
 * Pure tier resolver for the bottom bar liquid glass skin:
 * - Switch OFF always returns [GlassTier.OFF].
 * - Thermal status >= [PowerManager.THERMAL_STATUS_SEVERE] returns [GlassTier.STATIC] whenever
 *   the switch is ON, regardless of [reduceOnPowerSave].
 * - Power save returns [GlassTier.STATIC] only when [reduceOnPowerSave] is true.
 * - Otherwise picks [GlassTier.REFRACT] (API 33+), [GlassTier.BLUR] (API 31..32), or [GlassTier.STATIC] (<= 30).
 */
fun resolveGlassTier(
    switchEnabled: Boolean,
    sdkInt: Int,
    isPowerSave: Boolean,
    thermalStatus: Int,
    reduceOnPowerSave: Boolean
): GlassTier {
    if (!switchEnabled) return GlassTier.OFF
    if (thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE) return GlassTier.STATIC
    if (reduceOnPowerSave && isPowerSave) return GlassTier.STATIC
    return when {
        sdkInt >= Build.VERSION_CODES.TIRAMISU -> GlassTier.REFRACT
        sdkInt >= Build.VERSION_CODES.S -> GlassTier.BLUR
        else -> GlassTier.STATIC
    }
}

enum class GlassForceTier {
    NONE,
    STATIC,
    BLUR,
    REFRACT;

    fun toGlassTierOrNull(): GlassTier? = when (this) {
        NONE -> null
        STATIC -> GlassTier.STATIC
        BLUR -> GlassTier.BLUR
        REFRACT -> GlassTier.REFRACT
    }
}

fun applyForcedTier(
    resolved: GlassTier,
    forced: GlassTier?,
    switchEnabled: Boolean,
    sdkInt: Int,
    thermalSevere: Boolean = false
): GlassTier {
    if (!switchEnabled) return GlassTier.OFF
    if (thermalSevere) return GlassTier.STATIC
    if (forced == null || forced == GlassTier.OFF) return resolved
    val sdkCap = when {
        sdkInt >= Build.VERSION_CODES.TIRAMISU -> GlassTier.REFRACT
        sdkInt >= Build.VERSION_CODES.S -> GlassTier.BLUR
        else -> GlassTier.STATIC
    }
    return if (forced.ordinal <= sdkCap.ordinal) forced else sdkCap
}

fun interface GlassRegistration {
    fun unregister()
}

interface GlassEnvironmentProvider {
    fun currentState(): GlassEnvironmentState
    fun register(onStateChanged: (GlassEnvironmentState) -> Unit): GlassRegistration
}

object NoOpGlassEnvironmentProvider : GlassEnvironmentProvider {
    override fun currentState(): GlassEnvironmentState = GlassEnvironmentState()
    override fun register(onStateChanged: (GlassEnvironmentState) -> Unit): GlassRegistration =
        GlassRegistration {}
}

class AndroidGlassEnvironmentProvider(
    context: Context
) : GlassEnvironmentProvider {
    private val appContext: Context = context.applicationContext ?: context
    private val powerManager: PowerManager? by lazy {
        appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }

    override fun currentState(): GlassEnvironmentState {
        val powerSave = runCatching { powerManager?.isPowerSaveMode == true }.getOrDefault(false)
        val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { powerManager?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE }
                .getOrDefault(PowerManager.THERMAL_STATUS_NONE)
        } else {
            PowerManager.THERMAL_STATUS_NONE
        }
        return GlassEnvironmentState(isPowerSave = powerSave, thermalStatus = thermal)
    }

    override fun register(onStateChanged: (GlassEnvironmentState) -> Unit): GlassRegistration {
        val disposed = AtomicBoolean(false)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (!disposed.get()) {
                    onStateChanged(currentState())
                }
            }
        }
        val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        runCatching {
            ContextCompat.registerReceiver(appContext, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        val thermalListener: PowerManager.OnThermalStatusChangedListener? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val listener = PowerManager.OnThermalStatusChangedListener { status ->
                    if (!disposed.get()) {
                        onStateChanged(currentState().copy(thermalStatus = status))
                    }
                }
                val pm = powerManager
                if (pm != null) {
                    runCatching {
                        pm.addThermalStatusListener(ContextCompat.getMainExecutor(appContext), listener)
                    }
                }
                listener
            } else {
                null
            }

        return GlassRegistration {
            if (disposed.compareAndSet(false, true)) {
                runCatching { appContext.unregisterReceiver(receiver) }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && thermalListener != null) {
                    runCatching { powerManager?.removeThermalStatusListener(thermalListener) }
                }
            }
        }
    }
}
