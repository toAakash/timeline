package io.github.toaakash.timeline.timeline

/** How long a deleted card or journal entry can be restored (F100). */
const val TRASH_DAYS = 30

private const val DAY_MILLIS = 24 * 60 * 60 * 1000L

/** Anything deleted before this is removed for good. */
fun trashCutoff(now: Long): Long = now - TRASH_DAYS * DAY_MILLIS

/** Whole days left to restore something deleted at [deletedAt], counting a started day. */
fun daysLeft(deletedAt: Long, now: Long): Int {
    val left = deletedAt + TRASH_DAYS * DAY_MILLIS - now
    return ((left + DAY_MILLIS - 1) / DAY_MILLIS).toInt().coerceIn(0, TRASH_DAYS)
}
