package io.github.toaakash.timeline.timeline

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * How precisely a card is pinned in time (F6). The app keeps the precision the user chose, so a
 * card pinned to a year never silently becomes 1 January of that year.
 */
enum class DatePrecision {
    Day,
    Week,
    Month,
    Year,
}

/**
 * A point in time at a chosen [precision] (F6, F10). [date] is the anchor — the first day of the
 * period — so a Week anchors to its Monday, a Month to its 1st and a Year to 1 January. These are
 * plain calendar dates and do not shift with the phone's time zone.
 */
data class DatePoint(val date: LocalDate, val precision: DatePrecision) {

    /** The first day of the period this point covers (the same as [date]). */
    val spanStart: LocalDate get() = date

    /** The last day of the period this point covers: itself for a day, the Sunday for a week, etc. */
    val spanEnd: LocalDate
        get() = when (precision) {
            DatePrecision.Day -> date
            DatePrecision.Week -> date.plusDays(6)
            DatePrecision.Month -> date.plusMonths(1).minusDays(1)
            DatePrecision.Year -> date.plusYears(1).minusDays(1)
        }

    companion object {
        /** Builds a point, snapping [date] to the start of its period for the given [precision]. */
        fun of(date: LocalDate, precision: DatePrecision): DatePoint =
            DatePoint(anchor(date, precision), precision)

        private fun anchor(date: LocalDate, precision: DatePrecision): LocalDate = when (precision) {
            DatePrecision.Day -> date
            // Weeks start on Monday for now (F9); a configurable start comes with settings.
            DatePrecision.Week -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            DatePrecision.Month -> date.withDayOfMonth(1)
            DatePrecision.Year -> date.withDayOfYear(1)
        }
    }
}
