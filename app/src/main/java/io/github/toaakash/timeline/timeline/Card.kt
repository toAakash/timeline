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
 * [images] are file names in the app's private image store, in display order: the first one is
 * the card's preview (F5). Reminders (F34) are not modelled yet.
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
    val images: List<String> = emptyList(),
    val createdAt: Long = 0L,
    // Weather on the day itself (F68). Only a card pinned to a single day can have it (F69).
    val weather: CardWeather? = null,
) {
    /** The image shown on the card itself, or null if the card has none. */
    val previewImage: String? get() = images.firstOrNull()

    /** Whether this card spans a range of dates rather than sitting on a single period. */
    val isRange: Boolean get() = end != null && end.spanEnd.isAfter(start.spanStart)

    /** Whether this card is pinned to a single day, and so can record that day's weather (F69). */
    val canHaveWeather: Boolean get() = !isRange && start.precision == DatePrecision.Day

    /** This card without weather that it can't have, such as after its date became a whole month. */
    fun withValidWeather(): Card = if (weather == null || canHaveWeather) this else copy(weather = null)

    /** The day the card is drawn against on the axis: the first day of its (start) period. */
    val anchorDate: LocalDate get() = start.spanStart

    companion object {
        const val MIN_IMPORTANCE = 1
        const val MAX_IMPORTANCE = 5
        const val DEFAULT_IMPORTANCE = 2
        const val MAX_IMAGES = 10
    }
}

/** Clamps any integer into the supported 1..5 importance range. */
fun clampImportance(level: Int): Int = level.coerceIn(Card.MIN_IMPORTANCE, Card.MAX_IMPORTANCE)
