package io.github.toaakash.timeline.timeline

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.pow
import kotlin.random.Random

/** The first day a card covers: its start period begins here. */
val Card.firstDay: LocalDate get() = start.spanStart

/** The last day a card covers: the end of its range, or of its own period if it is a single point. */
val Card.lastDay: LocalDate get() = end?.takeIf { isRange }?.spanEnd ?: start.spanEnd

/** What the Memories tab shows for one day: what is under way, what is next and last, and a few picks from the past. */
data class Memories(
    val happeningNow: List<Card>,
    val upcoming: List<Card>,
    val recent: List<Card>,
    val random: List<Card>,
)

/**
 * Sorts [cards] around [today]. A card is "now" if [today] falls inside the days it covers, "upcoming"
 * if it starts later, and past if it has ended. [upcoming] and [recent] list the [nearCount] cards
 * closest to today; [random] is [randomCount] other past cards drawn with [random], where more
 * important cards are more likely to be picked.
 */
fun buildMemories(
    cards: List<Card>,
    today: LocalDate,
    random: Random,
    nearCount: Int = 5,
    randomCount: Int = 3,
): Memories {
    val now = cards.filter { it.firstDay <= today && today <= it.lastDay }
    val future = cards.filter { it.firstDay > today }
    val past = cards.filter { it.lastDay < today }

    val happeningNow = now.sortedWith(compareByDescending<Card> { it.importance }.thenBy { it.firstDay }).take(nearCount)
    val upcoming = future.sortedWith(compareBy<Card> { it.firstDay }.thenByDescending { it.importance }).take(nearCount)
    val recent = past.sortedWith(compareByDescending<Card> { it.lastDay }.thenByDescending { it.importance }).take(nearCount)

    val recentIds = recent.map { it.id }.toSet()
    val picks = past
        .filter { it.id !in recentIds }
        // Weighted draw without replacement: each card gets random^(1/importance), and the highest scores win.
        .sortedByDescending { random.nextDouble().pow(1.0 / it.importance) }
        .take(randomCount)

    return Memories(happeningNow, upcoming, recent, picks)
}

enum class RelativeUnit { Days, Weeks, Months, Years }

/** How far a date is from today, in the coarsest unit that still reads naturally ("3 days", "5 weeks", "2 years"). */
data class RelativeTime(val amount: Int, val unit: RelativeUnit, val future: Boolean)

/** The distance from [today] to [date], or null if they are the same day. */
fun relativeTime(today: LocalDate, date: LocalDate): RelativeTime? {
    if (date == today) return null
    val future = date.isAfter(today)
    val earlier = if (future) today else date
    val later = if (future) date else today
    val days = ChronoUnit.DAYS.between(earlier, later)
    val months = ChronoUnit.MONTHS.between(earlier, later)
    return when {
        days < 14 -> RelativeTime(days.toInt(), RelativeUnit.Days, future)
        days < 60 -> RelativeTime((days / 7).toInt(), RelativeUnit.Weeks, future)
        months < 24 -> RelativeTime(months.toInt(), RelativeUnit.Months, future)
        else -> RelativeTime(ChronoUnit.YEARS.between(earlier, later).toInt(), RelativeUnit.Years, future)
    }
}
