package com.dokandar.core.domain.format

import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime

/**
 * "When" for list rows: এখন, ৫ মিনিট আগে, ২ ঘণ্টা আগে, গতকাল, ৩ দিন আগে, then the date.
 * The domain picks the case; the UI turns it into Bangla or English text from string resources.
 */
sealed interface RelativeTime {
    data object JustNow : RelativeTime

    data class MinutesAgo(val minutes: Long) : RelativeTime

    data class HoursAgo(val hours: Long) : RelativeTime

    data object Yesterday : RelativeTime

    data class DaysAgo(val days: Int) : RelativeTime

    data class On(val date: LocalDate) : RelativeTime
}

/**
 * Under a minute → JustNow; under an hour → minutes; same calendar day → hours;
 * the day before → Yesterday; up to 7 days → days; older → the date.
 * Times in the future (a phone clock moved back) read as JustNow.
 */
fun relativeTime(thenMillis: Long, nowMillis: Long, zone: TimeZone): RelativeTime {
    val diff = nowMillis - thenMillis
    if (diff < 60_000) return RelativeTime.JustNow
    if (diff < 3_600_000) return RelativeTime.MinutesAgo(diff / 60_000)
    val thenDate = Instant.fromEpochMilliseconds(thenMillis).toLocalDateTime(zone).date
    val nowDate = Instant.fromEpochMilliseconds(nowMillis).toLocalDateTime(zone).date
    val days = thenDate.daysUntil(nowDate)
    return when {
        days <= 0 -> RelativeTime.HoursAgo(diff / 3_600_000)
        days == 1 -> RelativeTime.Yesterday
        days <= 7 -> RelativeTime.DaysAgo(days)
        else -> RelativeTime.On(thenDate)
    }
}
