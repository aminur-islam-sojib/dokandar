package com.dokandar.core.domain.rules

/** R-D2: how long a deleted item stays in the recycle bin. */
const val BIN_DAYS = 30

/** A day in millis. The bin counts whole 24-hour days from the moment of the delete. */
const val DAY_MILLIS = 86_400_000L

/** From this many days left, S20 shows the days-left chip in gold. */
const val BIN_SOON_DAYS = 3

/** Items deleted before this moment are removed for good by the purge worker (R-D2). */
fun purgeCutoff(now: Long): Long = now - BIN_DAYS * DAY_MILLIS

/**
 * Whole days until [deletedAt] is purged, rounded up, so an item deleted just now has 30 and one
 * deleted 3 days and an hour ago has 27 ("আর ২৭ দিন"). Never below 0 or above 30.
 */
fun binDaysLeft(deletedAt: Long, now: Long): Int {
    val left = deletedAt + BIN_DAYS * DAY_MILLIS - now
    if (left <= 0) return 0
    return ((left + DAY_MILLIS - 1) / DAY_MILLIS).toInt().coerceAtMost(BIN_DAYS)
}

fun binExpiresSoon(daysLeft: Int): Boolean = daysLeft <= BIN_SOON_DAYS
