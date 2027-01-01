package com.pidg3.sleeptracker

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepMathTest {
    private val jan1 = LocalDate.of(2027, 1, 1)
    private fun hours(h: Double) = Duration.ofMinutes((h * 60).toLong())
    private fun at(text: String): Instant = LocalDateTime.parse(text).toInstant(ZoneOffset.UTC)
    private fun period(vararg spans: Pair<String, String>, offset: ZoneOffset = ZoneOffset.UTC) =
        spans.map { Span(at(it.first), at(it.second)) }.let { SleepPeriod(it.last().end, offset, it) }

    @Test fun `new year's eve night counts as 1 January`() {
        val days = sleepPerDay(listOf(period("2026-12-31T23:00" to "2027-01-01T07:00")))
        assertEquals(mapOf(jan1 to hours(8.0)), days)
    }

    @Test fun `time awake in the night is left out and naps are added`() {
        val days = sleepPerDay(
            listOf(
                period("2026-12-31T23:00" to "2027-01-01T03:00", "2027-01-01T04:00" to "2027-01-01T07:00"),
                period("2027-01-01T14:00" to "2027-01-01T14:30"),
            ),
        )
        assertEquals(hours(7.5), days[jan1])
    }

    @Test fun `a nap ending after 6pm counts towards the next day`() {
        val days = sleepPerDay(listOf(period("2027-01-01T17:45" to "2027-01-01T18:15")))
        assertEquals(setOf(jan1.plusDays(1)), days.keys)
    }

    @Test fun `the day is taken from the local time where you woke up`() {
        val days = sleepPerDay(
            listOf(period("2027-01-01T14:00" to "2027-01-01T22:00", offset = ZoneOffset.ofHours(9))),
        )
        assertEquals(setOf(jan1.plusDays(1)), days.keys)
    }

    @Test fun `overlapping records are counted once`() {
        val days = sleepPerDay(
            listOf(
                period("2026-12-31T23:00" to "2027-01-01T07:00"),
                period("2027-01-01T00:00" to "2027-01-01T05:00"),
                period("2027-01-01T06:00" to "2027-01-01T08:00"),
            ),
        )
        assertEquals(hours(9.0), days[jan1])
    }

    @Test fun `year average ignores December but the 7 day average doesn't`() {
        val stats = calculateStats(
            mapOf(jan1.minusDays(1) to hours(6.0), jan1 to hours(8.0)),
            today = jan1,
        )
        assertEquals(hours(8.0), stats.yearAverage)
        assertEquals(hours(7.0), stats.weekAverage)
        assertEquals(1, stats.yearNights)
    }

    @Test fun `seven day window drops older nights`() {
        val days = (0L..9L).associate { jan1.plusDays(it) to hours(if (it < 3) 2.0 else 8.0) }
        assertEquals(hours(8.0), calculateStats(days, jan1.plusDays(9)).weekAverage)
    }

    @Test fun `today isn't counted until last night has synced`() {
        val days = mapOf(jan1 to hours(8.0), jan1.plusDays(1) to hours(0.5))
        val stats = calculateStats(days, jan1.plusDays(1))
        assertTrue(stats.lastNightMissing)
        assertEquals(hours(8.0), stats.yearAverage)
        assertEquals(0, stats.yearMissing)
        assertEquals(jan1, stats.week.first().day)
        assertFalse(calculateStats(days, jan1).lastNightMissing)
    }

    @Test fun `unrecorded nights are reported but not averaged`() {
        val stats = calculateStats(
            mapOf(jan1 to hours(7.0), jan1.plusDays(2) to hours(8.0)),
            jan1.plusDays(2),
        )
        assertEquals(hours(7.5), stats.yearAverage)
        assertEquals(1, stats.yearMissing)
    }

    @Test fun `a shortfall is spread over the rest of the year`() {
        val stats = calculateStats(mapOf(jan1 to Duration.ofMinutes(480 - 364)), jan1.plusDays(1))
        assertEquals(Duration.ofMinutes(-364), stats.balance)
        assertEquals(Duration.ofMinutes(481), stats.neededAverage)
    }

    @Test fun `no data gives no averages`() {
        val stats = calculateStats(emptyMap(), jan1)
        assertNull(stats.yearAverage)
        assertNull(stats.weekAverage)
        assertEquals(0, stats.yearMissing)
    }

    @Test fun `result is frozen once the year ends`() {
        val dec31 = LocalDate.of(2027, 12, 31)
        val stats = calculateStats(mapOf(dec31 to hours(8.0), dec31.plusDays(1) to hours(4.0)), dec31.plusDays(1))
        assertEquals(hours(8.0), stats.yearAverage)
        assertNull(stats.neededAverage)
    }

    @Test fun `only the first sync reads everything`() {
        val july = LocalDate.of(2027, 7, 1)
        val start = LocalDate.of(2025, 12, 30)
        assertEquals(start, firstDayToRead(july, lastSync = null, hasHistory = true))
        assertEquals(july.minusDays(14), firstDayToRead(july, lastSync = july, hasHistory = true))
        assertEquals(start, firstDayToRead(LocalDate.of(2026, 1, 5), lastSync = LocalDate.of(2026, 1, 5), hasHistory = true))
        // After a long gap, go back to where the last sync left off.
        assertEquals(july.minusDays(54), firstDayToRead(july, july.minusDays(40), hasHistory = true))
        assertEquals(july.minusDays(29), firstDayToRead(july, july.minusDays(40), hasHistory = false))
    }

    @Test fun `previous year has its own average`() {
        val stats = calculateStats(
            mapOf(
                LocalDate.of(2025, 12, 31) to hours(2.0),
                LocalDate.of(2026, 1, 1) to hours(6.0),
                LocalDate.of(2026, 12, 31) to hours(7.0),
                jan1 to hours(8.0),
            ),
            jan1,
        )
        assertEquals(hours(6.5), stats.previousYearAverage)
        assertEquals(2, stats.previousYearNights)
        assertEquals(hours(8.0), stats.yearAverage)
    }

    @Test fun `averages round down`() {
        assertEquals("7h 59m", Duration.ofSeconds(8 * 3600 - 1).pretty())
        assertEquals("8h 00m", GOAL.pretty())
    }
}
