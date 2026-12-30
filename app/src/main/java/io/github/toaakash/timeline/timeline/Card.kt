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
    Birthday(R.string.type_birthday),
    Anniversary(R.string.type_anniversary),
    ;

    /** Whether a new card of this type repeats every year unless the user says otherwise (F79). */
    val usuallyRepeats: Boolean get() = this == Birthday || this == Anniversary
}

/**
 * One card on a timeline: a thought, event, phase or milestone (F1–F3). Only [title] and [start]
 * are required. [start] alone is a point pinned at its own precision; adding an [end] makes it a
 * range (F7), where each end can carry its own precision. [importance] runs 1 (small) to 5 (life
 * event), new cards starting at 2 (F11).
 *
 * [images] are file names in the app's private image store, in display order: the first one is
 * the card's preview (F5). [voiceNotes] are file names in the private audio store. [links] and
 * [people] hold the [uid]s of other cards and of people, which stay the same through an export.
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
    val uid: String = "",
    // Comes back on the same day every year (F28). Only a single-day card can repeat.
    val repeatsYearly: Boolean = false,
    val reminder: Reminder? = null,
    val links: List<String> = emptyList(),
    val people: List<String> = emptyList(),
    val voiceNotes: List<String> = emptyList(),
    // When the card was moved to the trash, or null while it is in use (F100).
    val deletedAt: Long? = null,
    // Marked by the user, which shows the card big on the timeline at every zoom (F131, F133).
    val favourite: Boolean = false,
    // Never shared, whoever is tagged on it (F148).
    val isPrivate: Boolean = false,
    // The ID of whoever sent this card, or null for the user's own.
    val origin: String? = null,
    // The country it happened in, if its sender included that (F149).
    val place: String? = null,
    // What each person added to it (F156).
    val sides: List<CardSide> = emptyList(),
    // Which yearly return this is: 0 for the card itself. Worked out for display and never stored.
    val occurrence: Int = 0,
) {
    /** Tells the yearly returns of one card apart on screen, where they share an [id]. */
    val key: String get() = if (occurrence == 0) "$id" else "$id+$occurrence"

    /**
     * How much room the card gets as the view zooms out. Yearly returns count a little less than the
     * day itself, so a birthday from every year doesn't bury the big things (F80). A favourite counts as
     * a life event (F133), but its returns don't.
     */
    val layoutImportance: Int
        get() = when {
            occurrence != 0 -> (importance - 1).coerceIn(MIN_IMPORTANCE, MAX_RETURN_IMPORTANCE)
            favourite -> MAX_IMPORTANCE
            else -> importance
        }

    /** Whether the card is shown big on the timeline: an important one or a favourite (F132). */
    val isFeatured: Boolean get() = layoutImportance >= FEATURED_IMPORTANCE

    /** The image shown on the card itself, or null if the card has none. */
    val previewImage: String? get() = images.firstOrNull()

    /** Whether this card spans a range of dates rather than sitting on a single period. */
    val isRange: Boolean get() = end != null && end.spanEnd.isAfter(start.spanStart)

    /** Whether this card is pinned to a single day, which weather, repeats and reminders need (F69). */
    val isSingleDay: Boolean get() = !isRange && start.precision == DatePrecision.Day

    val canHaveWeather: Boolean get() = isSingleDay

    /** This card without what it can't have, such as weather after its date became a whole month. */
    fun withValidFields(): Card =
        if (isSingleDay) this else copy(weather = null, repeatsYearly = false, reminder = null)

    /** The day the card is drawn against on the axis: the first day of its (start) period. */
    val anchorDate: LocalDate get() = start.spanStart

    companion object {
        const val MIN_IMPORTANCE = 1
        const val MAX_IMPORTANCE = 5
        const val DEFAULT_IMPORTANCE = 2
        const val MAX_IMAGES = 100
        private const val MAX_RETURN_IMPORTANCE = 3
        private const val FEATURED_IMPORTANCE = 4
    }
}

/** Clamps any integer into the supported 1..5 importance range. */
fun clampImportance(level: Int): Int = level.coerceIn(Card.MIN_IMPORTANCE, Card.MAX_IMPORTANCE)
