package io.github.toaakash.timeline.timeline

import androidx.annotation.StringRes
import io.github.toaakash.timeline.R
import java.time.LocalDate
import java.time.LocalTime

/** The kind of thing a card records (F2). */
enum class CardType(@param:StringRes val label: Int) {
    Thought(R.string.type_thought),
    Event(R.string.type_event),
    Phase(R.string.type_phase),
    Milestone(R.string.type_milestone),
}

/**
 * One card on a timeline: a thought, event, phase or milestone (F1–F3). Only [title] and [start]
 * are required. [start] alone is a point pinned at its own precision; adding an [end] makes it a
 * range (F7), where each end can carry its own precision. [importance] runs 1 (small) to 5 (life
 * event), new cards starting at 2 (F11).
 *
 * Gallery images (F5) and reminders (F34) are not modelled yet; they arrive in later phases.
 */
data class Card(
    val id: Long = 0L,
    val timelineId: String,
    val title: String,
    val start: DatePoint,
    val end: DatePoint? = null,
    val type: CardType = CardType.Event,
    val importance: Int = DEFAULT_IMPORTANCE,
    val notes: String? = null,
    val color: CardColor = CardColor.Default,
    val tags: List<String> = emptyList(),
    val emoji: String? = null,
    // Optional clock time for a day-precision card (F8); ignored for coarser precisions.
    val time: LocalTime? = null,
    val createdAt: Long = 0L,
) {
    /** Whether this card spans a range of dates rather than sitting on a single period. */
    val isRange: Boolean get() = end != null && end.spanEnd.isAfter(start.spanStart)

    /** The day the card is drawn against on the axis: the first day of its (start) period. */
    val anchorDate: LocalDate get() = start.spanStart

    companion object {
        const val MIN_IMPORTANCE = 1
        const val MAX_IMPORTANCE = 5
        const val DEFAULT_IMPORTANCE = 2
    }
}

/** Clamps any integer into the supported 1..5 importance range. */
fun clampImportance(level: Int): Int = level.coerceIn(Card.MIN_IMPORTANCE, Card.MAX_IMPORTANCE)
