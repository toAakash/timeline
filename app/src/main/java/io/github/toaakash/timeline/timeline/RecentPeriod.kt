package io.github.toaakash.timeline.timeline

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** The three months up to and including [today], which the timeline shows by default. */
data class RecentPeriod(val today: LocalDate) {
    val start: LocalDate = today.minusMonths(3)

    /** The number of days from [start] to [today]. */
    val days: Int = ChronoUnit.DAYS.between(start, today).toInt()

    /** The first day of each month, without [start] and [today]. */
    val monthStarts: List<LocalDate> =
        generateSequence(start.withDayOfMonth(1).plusMonths(1)) { it.plusMonths(1) }
            .takeWhile { it < today }
            .toList()

    /** The first day of each week, without [start] and [today]. Weeks start on Monday (F9). */
    val weekStarts: List<LocalDate> =
        generateSequence(start.with(TemporalAdjusters.next(DayOfWeek.MONDAY))) { it.plusWeeks(1) }
            .takeWhile { it < today }
            .toList()

    /** Where [date] falls in the period, from 0 at [start] to 1 at [today]. */
    fun position(date: LocalDate): Float =
        ChronoUnit.DAYS.between(start, date).toFloat() / days
}
