package com.example.widget.domain

import android.content.Context
import android.content.SharedPreferences

/**
 * Small, non-backup store holding the last known active calories read by Diary in the foreground
 * alongside its local epochDay. Never stored in Room or BackupPreferenceRegistry.
 */
interface LastKnownTrackerEnergyStore {
    fun save(epochDay: Long, activeKcal: Double)
    fun readForDay(epochDay: Long): Double?
    fun readSnapshot(): StoredTrackerEnergy?
    fun clear()
}

data class StoredTrackerEnergy(
    val epochDay: Long,
    val activeKcal: Double
)

object NoOpLastKnownTrackerEnergyStore : LastKnownTrackerEnergyStore {
    override fun save(epochDay: Long, activeKcal: Double) {}
    override fun readForDay(epochDay: Long): Double? = null
    override fun readSnapshot(): StoredTrackerEnergy? = null
    override fun clear() {}
}

class InMemoryLastKnownTrackerEnergyStore(
    initial: StoredTrackerEnergy? = null
) : LastKnownTrackerEnergyStore {
    private var stored: StoredTrackerEnergy? = initial

    override fun save(epochDay: Long, activeKcal: Double) {
        if (!activeKcal.isFinite() || activeKcal < 0.0) return
        stored = StoredTrackerEnergy(epochDay = epochDay, activeKcal = activeKcal)
    }

    override fun readForDay(epochDay: Long): Double? {
        val current = stored ?: return null
        return if (current.epochDay == epochDay && current.activeKcal.isFinite() && current.activeKcal >= 0.0) {
            current.activeKcal
        } else {
            null
        }
    }

    override fun readSnapshot(): StoredTrackerEnergy? = stored

    override fun clear() {
        stored = null
    }
}

class SharedPrefsLastKnownTrackerEnergyStore(
    context: Context
) : LastKnownTrackerEnergyStore {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun save(epochDay: Long, activeKcal: Double) {
        if (!activeKcal.isFinite() || activeKcal < 0.0) return
        prefs.edit()
            .putBoolean(KEY_HAS_VALUE, true)
            .putLong(KEY_EPOCH_DAY, epochDay)
            .putLong(KEY_ACTIVE_KCAL_BITS, java.lang.Double.doubleToRawLongBits(activeKcal))
            .apply()
    }

    override fun readForDay(epochDay: Long): Double? {
        val snapshot = readSnapshot() ?: return null
        return if (snapshot.epochDay == epochDay) snapshot.activeKcal else null
    }

    override fun readSnapshot(): StoredTrackerEnergy? {
        if (!prefs.getBoolean(KEY_HAS_VALUE, false)) return null
        val epochDay = prefs.getLong(KEY_EPOCH_DAY, Long.MIN_VALUE)
        if (epochDay == Long.MIN_VALUE) return null
        val activeKcal = java.lang.Double.longBitsToDouble(prefs.getLong(KEY_ACTIVE_KCAL_BITS, 0L))
        if (!activeKcal.isFinite() || activeKcal < 0.0) return null
        return StoredTrackerEnergy(epochDay = epochDay, activeKcal = activeKcal)
    }

    override fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        const val PREFS_NAME = "widget_tracker_energy_cache"
        private const val KEY_HAS_VALUE = "has_value"
        private const val KEY_EPOCH_DAY = "epoch_day"
        private const val KEY_ACTIVE_KCAL_BITS = "active_kcal_bits"
    }
}
