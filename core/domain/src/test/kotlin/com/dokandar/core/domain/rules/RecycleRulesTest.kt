package com.dokandar.core.domain.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecycleRulesTest {
    private val hour = 3_600_000L
    private val deleted = 1_765_500_000_000L

    @Test
    fun justDeletedHasThirtyDays() = assertEquals(30, binDaysLeft(deleted, deleted))

    @Test
    fun designExampleThreeDaysLaterShowsTwentySeven() {
        // S20: deleted ১২ ডিসে, seen on ১৫ ডিসে a few hours later in the day → "আর ২৭ দিন".
        assertEquals(27, binDaysLeft(deleted, deleted + 3 * DAY_MILLIS + 6 * hour))
    }

    @Test
    fun exactlyWholeDaysRoundsToThatDay() = assertEquals(23, binDaysLeft(deleted, deleted + 7 * DAY_MILLIS))

    @Test
    fun lastHourStillShowsOneDay() = assertEquals(1, binDaysLeft(deleted, deleted + 30 * DAY_MILLIS - hour))

    @Test
    fun expiredShowsZeroNeverNegative() {
        assertEquals(0, binDaysLeft(deleted, deleted + 30 * DAY_MILLIS))
        assertEquals(0, binDaysLeft(deleted, deleted + 45 * DAY_MILLIS))
    }

    @Test
    fun clockBeforeDeleteStillCapsAtThirty() = assertEquals(30, binDaysLeft(deleted, deleted - 5 * DAY_MILLIS))

    @Test
    fun cutoffIsThirtyDaysBack() {
        val now = deleted + 30 * DAY_MILLIS
        assertEquals(deleted, purgeCutoff(now))
        // An item is purged once it is strictly older than the cutoff, the moment it has 0 days left.
        assertEquals(0, binDaysLeft(purgeCutoff(now), now))
    }

    @Test
    fun soonFromThreeDays() {
        assertTrue(binExpiresSoon(3))
        assertTrue(binExpiresSoon(0))
        assertFalse(binExpiresSoon(4))
    }
}
