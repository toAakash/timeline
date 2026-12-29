package io.github.toaakash.timeline.timeline

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** How far past today yearly returns are drawn. */
const val YEARS_AHEAD = 10L

/**
 * This card on its [years]th return. 29 February falls on the 28th in years without one, and goes back
 * to the 29th in the next leap year, because every return is counted from the original date.
 */
fun Card.returning(years: Int): Card =
    copy(start = start.copy(date = start.date.plusYears(years.toLong())), occurrence = years)

/** The yearly returns of this card that fall from [from] to [to], both included, without the card itself. */
fun Card.returnsBetween(from: LocalDate, to: LocalDate): List<Card> {
    if (!repeatsYearly || !isSingleDay) return emptyList()
    val first = (ChronoUnit.YEARS.between(start.date, from) - 1).coerceAtLeast(1)
    val last = ChronoUnit.YEARS.between(start.date, to) + 1
    return (first..last).map { returning(it.toInt()) }.filter { it.start.date in from..to }
}

/** Adds every yearly return up to [until] to these cards (F29). */
fun List<Card>.withReturns(until: LocalDate): List<Card> =
    if (none { it.repeatsYearly }) this else flatMap { listOf(it) + it.returnsBetween(it.start.date, until) }

/** The next time this repeating card comes round, today included, or null if it doesn't repeat. */
fun Card.nextReturn(today: LocalDate): Card? =
    returnsBetween(today, today.plusYears(1)).firstOrNull()
