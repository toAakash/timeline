package io.github.toaakash.timeline.timeline

import java.time.LocalDate

/** Whether one photo sits behind the whole timeline, or photos change with the date (F44). */
enum class BackgroundMode {
    OnePhoto,
    ByDates,
}

/**
 * A photo for the days from [start] to [end], both included (F46). [rank] grows with every save,
 * so where ranges overlap the one saved last can win (F49).
 */
data class BackgroundRange(
    val id: Long = 0L,
    val timelineId: String,
    val start: LocalDate,
    val end: LocalDate,
    val background: TimelineBackground,
    val rank: Long = 0L,
) {
    /** False while the end is before the start, which blocks saving (F48). */
    val isValid: Boolean get() = !end.isBefore(start)

    operator fun contains(date: LocalDate): Boolean = !date.isBefore(start) && !date.isAfter(end)

    fun overlaps(other: BackgroundRange): Boolean = !start.isAfter(other.end) && !end.isBefore(other.start)
}

/**
 * Everything that decides the photo behind one timeline. [main] is the photo for the whole timeline
 * in One photo mode, and for all other dates in By dates mode (F45, F47). The ranges are kept in
 * both modes, so trying One photo loses nothing (F52).
 */
data class BackgroundPlan(
    val mode: BackgroundMode = BackgroundMode.OnePhoto,
    val main: TimelineBackground = TimelineBackground.Default,
    val ranges: List<BackgroundRange> = emptyList(),
) {
    /** The background for [date] (F50). */
    fun at(date: LocalDate): TimelineBackground = when (mode) {
        BackgroundMode.OnePhoto -> main
        BackgroundMode.ByDates -> ranges.filter { date in it }.maxByOrNull { it.rank }?.background ?: main
    }

    /** The other saved range that [draft] would cover, if any; the latest saved one if several (F49). */
    fun overlapping(draft: BackgroundRange): BackgroundRange? =
        ranges.filter { it.id != draft.id && it.overlaps(draft) }.maxByOrNull { it.rank }
}

internal fun parseBackgroundMode(name: String?): BackgroundMode =
    BackgroundMode.entries.firstOrNull { it.name == name } ?: BackgroundMode.OnePhoto
