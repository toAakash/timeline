package io.github.toaakash.timeline.timeline

import java.time.LocalDateTime
import java.time.LocalTime

/** A notification [daysBefore] the card's day, at [time] (F34). */
data class Reminder(val daysBefore: Int = 0, val time: LocalTime = LocalTime.of(9, 0)) {
    companion object {
        const val MAX_DAYS_BEFORE = 365
    }
}

/** A reminder that is due: [card] is the return it is about, when the card repeats. */
data class DueReminder(val card: Card, val at: LocalDateTime)

/** The reminders of this card that fall after [after] and no later than [upTo], oldest first. */
private fun Card.remindersBetween(after: LocalDateTime, upTo: LocalDateTime): List<DueReminder> {
    val reminder = reminder ?: return emptyList()
    if (!isSingleDay || deletedAt != null) return emptyList()
    val days = reminder.daysBefore.toLong()
    val from = after.toLocalDate().plusDays(days)
    val to = upTo.toLocalDate().plusDays(days)
    val dates = listOf(this).filter { it.start.date in from..to } + returnsBetween(from, to)
    return dates.map { DueReminder(it, it.start.date.minusDays(days).atTime(reminder.time)) }
        .filter { it.at.isAfter(after) && !it.at.isAfter(upTo) }
}

/** Every reminder that came due after [after] and no later than [upTo] (F35). */
fun dueReminders(cards: List<Card>, after: LocalDateTime, upTo: LocalDateTime): List<DueReminder> =
    cards.flatMap { it.remindersBetween(after, upTo) }.sortedBy { it.at }

/** When the next reminder after [now] is due, or null if there is none. */
fun nextReminder(cards: List<Card>, now: LocalDateTime): LocalDateTime? = cards.mapNotNull { card ->
    val reminder = card.reminder ?: return@mapNotNull null
    if (!card.isSingleDay || card.deletedAt != null) return@mapNotNull null
    val single = card.start.date.minusDays(reminder.daysBefore.toLong()).atTime(reminder.time)
    when {
        single.isAfter(now) -> single
        // Far enough to always hold the next return, whatever the days before.
        card.repeatsYearly -> card.remindersBetween(now, now.plusYears(1).plusDays(2)).minOfOrNull { it.at }
        else -> null
    }
}.minOrNull()
