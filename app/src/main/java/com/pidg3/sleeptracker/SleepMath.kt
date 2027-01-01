package com.pidg3.sleeptracker

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

const val GOAL_YEAR = 2027
val GOAL: Duration = Duration.ofHours(8)

/** Until today has at least this much sleep, last night probably hasn't synced (it may only hold a nap). */
private val TODAY_MINIMUM: Duration = Duration.ofHours(3)

/** Oura's sleep day changes at 6pm: sleep ending after that counts towards the next day. */
private const val DAY_CHANGE_HOUR = 18L

data class Span(val start: Instant, val end: Instant)

/** One night or nap. [asleep] holds only the parts spent asleep, not the time awake in bed. */
data class SleepPeriod(val end: Instant, val offset: ZoneOffset, val asleep: List<Span>) {
    val day: LocalDate
        get() = end.atOffset(offset).plusHours(24 - DAY_CHANGE_HOUR).toLocalDate()
}

/** Time asleep per day, naps included. Overlapping records are only counted once. */
fun sleepPerDay(periods: List<SleepPeriod>): Map<LocalDate, Duration> =
    periods.groupBy { it.day }
        .mapValues { (_, sameDay) -> totalCovered(sameDay.flatMap { it.asleep }) }
        .filterValues { it > Duration.ZERO }

private fun totalCovered(spans: List<Span>): Duration {
    var total = Duration.ZERO
    var coveredTo = Instant.MIN
    for (span in spans.sortedBy { it.start }) {
        val start = maxOf(span.start, coveredTo)
        if (span.end > start) {
            total += Duration.between(start, span.end)
            coveredTo = span.end
        }
    }
    return total
}

/** Two days before the previous year starts, as the first two days read may be incomplete. */
private val FIRST_READ_DAY: LocalDate = LocalDate.of(GOAL_YEAR - 1, 1, 1).minusDays(2)

/**
 * Where a sync starts reading. The first one reads everything. Later ones go back two weeks
 * before the last sync, to catch nights that arrived late or were edited in Oura; older
 * days are already stored. Without the history permission, Health Connect only shares 30 days.
 */
fun firstDayToRead(today: LocalDate, lastSync: LocalDate?, hasHistory: Boolean): LocalDate {
    val wanted = maxOf(FIRST_READ_DAY, lastSync?.minusDays(14) ?: FIRST_READ_DAY)
    return if (hasHistory) wanted else maxOf(wanted, today.minusDays(29))
}

data class Night(val day: LocalDate, val asleep: Duration?)

data class SleepStats(
    val yearAverage: Duration?,
    val yearNights: Int,
    /** Days of the goal year so far with no sleep recorded. They don't affect the averages. */
    val yearMissing: Int,
    /** Total sleep above (or below, if negative) 8 hours a night this year. */
    val balance: Duration,
    /** What the remaining nights must average to finish the year on 8 hours. Null once it's over. */
    val neededAverage: Duration?,
    /** The year before the goal year, for comparison. */
    val previousYearAverage: Duration?,
    val previousYearNights: Int,
    val weekAverage: Duration?,
    /** The last 7 days, newest first. */
    val week: List<Night>,
    val lastNightMissing: Boolean,
)

fun calculateStats(days: Map<LocalDate, Duration>, today: LocalDate): SleepStats {
    val lastNightMissing = (days[today] ?: Duration.ZERO) < TODAY_MINIMUM
    val lastDay = if (lastNightMissing) today.minusDays(1) else today

    val yearStart = LocalDate.of(GOAL_YEAR, 1, 1)
    val yearEnd = LocalDate.of(GOAL_YEAR, 12, 31)
    val lastYearDay = minOf(lastDay, yearEnd)
    val year = days.filterKeys { it in yearStart..lastYearDay }.values
    val daysSoFar = (ChronoUnit.DAYS.between(yearStart, lastYearDay) + 1).coerceAtLeast(0).toInt()
    val balance = year.sum() - GOAL.multipliedBy(year.size.toLong())
    val remaining = ChronoUnit.DAYS.between(maxOf(lastYearDay, yearStart.minusDays(1)), yearEnd)

    val previousYear = days.filterKeys { it.year == GOAL_YEAR - 1 }.values

    val week = (0L..6L).map { back -> lastDay.minusDays(back).let { Night(it, days[it]) } }

    return SleepStats(
        yearAverage = year.average(),
        yearNights = year.size,
        yearMissing = daysSoFar - year.size,
        balance = balance,
        neededAverage = if (remaining > 0) GOAL - balance.dividedBy(remaining) else null,
        previousYearAverage = previousYear.average(),
        previousYearNights = previousYear.size,
        weekAverage = week.mapNotNull { it.asleep }.average(),
        week = week,
        lastNightMissing = lastNightMissing,
    )
}

private fun Collection<Duration>.sum(): Duration = fold(Duration.ZERO, Duration::plus)

private fun Collection<Duration>.average(): Duration? =
    if (isEmpty()) null else sum().dividedBy(size.toLong())

/** "7h 42m". Rounds down, so 8h is only shown once it's really reached. */
fun Duration.pretty(): String = "${toHours()}h ${(toMinutes() % 60).toString().padStart(2, '0')}m"
