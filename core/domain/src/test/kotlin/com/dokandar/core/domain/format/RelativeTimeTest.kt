package com.dokandar.core.domain.format

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.junit.Assert.assertEquals
import org.junit.Test

class RelativeTimeTest {
    private val dhaka = TimeZone.of("Asia/Dhaka")

    private fun at(day: Int, hour: Int, minute: Int = 0) =
        LocalDateTime(2026, 12, day, hour, minute).toInstant(dhaka).toEpochMilliseconds()

    private val now = at(15, 18)

    @Test
    fun `under a minute is just now`() {
        assertEquals(RelativeTime.JustNow, relativeTime(now - 30_000, now, dhaka))
        assertEquals(RelativeTime.JustNow, relativeTime(now + 60_000, now, dhaka))
    }

    @Test
    fun `minutes and hours`() {
        assertEquals(RelativeTime.MinutesAgo(5), relativeTime(at(15, 17, 55), now, dhaka))
        assertEquals(RelativeTime.HoursAgo(2), relativeTime(at(15, 16), now, dhaka))
    }

    @Test
    fun `yesterday follows the calendar, not 24 hours`() {
        assertEquals(RelativeTime.Yesterday, relativeTime(at(14, 23), at(15, 1), dhaka))
        assertEquals(RelativeTime.HoursAgo(2), relativeTime(at(15, 0, 30), at(15, 2, 30), dhaka))
    }

    @Test
    fun `days then the date`() {
        assertEquals(RelativeTime.DaysAgo(3), relativeTime(at(12, 10), now, dhaka))
        assertEquals(RelativeTime.DaysAgo(7), relativeTime(at(8, 10), now, dhaka))
        assertEquals(RelativeTime.On(LocalDate(2026, 12, 7)), relativeTime(at(7, 10), now, dhaka))
    }
}
