package com.pidg3.sleeptracker

import android.content.Context
import androidx.core.content.edit
import java.time.Duration
import java.time.LocalDate

/**
 * Daily totals kept on the phone. The widget draws from these, and they keep the year
 * intact if Health Connect loses or stops sharing older records.
 */
class SleepStore(context: Context) {
    private val prefs = context.getSharedPreferences("sleep_days", Context.MODE_PRIVATE)
    private val syncPrefs = context.getSharedPreferences("sync", Context.MODE_PRIVATE)

    fun days(): Map<LocalDate, Duration> =
        prefs.all.entries.associate { (day, seconds) ->
            LocalDate.parse(day) to Duration.ofSeconds(seconds as Long)
        }

    fun save(days: Map<LocalDate, Duration>) = prefs.edit {
        days.forEach { (day, asleep) -> putLong(day.toString(), asleep.seconds) }
    }

    /** Kept apart by [hasHistory], so gaining the history permission triggers one full read. */
    fun lastSync(hasHistory: Boolean): LocalDate? =
        syncPrefs.getString(syncKey(hasHistory), null)?.let(LocalDate::parse)

    fun setLastSync(hasHistory: Boolean, day: LocalDate) =
        syncPrefs.edit { putString(syncKey(hasHistory), day.toString()) }

    // Renaming these makes every phone do one full read again.
    private fun syncKey(hasHistory: Boolean) =
        if (hasHistory) "with_history_from_2026" else "recent_only"

    fun stats(): SleepStats = calculateStats(days(), LocalDate.now())
}
