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

    fun days(): Map<LocalDate, Duration> =
        prefs.all.entries.associate { (day, seconds) ->
            LocalDate.parse(day) to Duration.ofSeconds(seconds as Long)
        }

    fun save(days: Map<LocalDate, Duration>) = prefs.edit {
        days.forEach { (day, asleep) -> putLong(day.toString(), asleep.seconds) }
    }

    fun stats(): SleepStats = calculateStats(days(), LocalDate.now())
}
