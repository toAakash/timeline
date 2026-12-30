package io.github.toaakash.timeline.timeline

import java.time.LocalDate

/** What goes along with shared cards (F149). */
data class ShareOptions(
    val photos: Boolean = true,
    val voiceNotes: Boolean = true,
    val notes: Boolean = true,
    val places: Boolean = false,
)

/** Which cards to offer for sharing (F147). */
sealed interface ShareRange {
    /** Whatever is new or changed since the last time, whatever its date. */
    data object SinceLast : ShareRange
    data object Everything : ShareRange

    /** Cards that touch these days, both included. */
    data class Dates(val from: LocalDate, val to: LocalDate) : ShareRange
}

/** A card as it was when it last went to or came from a person: [localHash] is its [changeHash] on this phone. */
data class SharedCard(val personUid: String, val cardUid: String, val localHash: String, val wireHash: String, val omitted: Set<String>)

/** One time that cards went to or came from a person (F151). */
data class ShareEvent(val personUid: String, val sent: Boolean, val cards: Int, val at: Long)

/**
 * A hash of what a card says, to tell whether it changed (F152). How it looks on this phone, such as its importance
 * or colour, doesn't count, and neither do its people, links and sides.
 */
fun contentHash(card: Card): String = sha256(
    listOf(
        card.title, card.start.date, card.start.precision, card.end?.date, card.end?.precision, card.type, card.notes,
        card.tags, card.emoji, card.time, card.images, card.voiceNotes, card.weather, card.repeatsYearly,
    ).joinToString("\u001F").toByteArray(),
)

/** [contentHash], then one of what people added. Something added also has to go to the others, but is no conflict. */
fun changeHash(card: Card): String =
    contentHash(card) + ":" + sha256(card.sides.sortedBy { it.profileId }.joinToString("\u001F").toByteArray())

/** The cards that may go to [person] from the timeline with [timelineId]: tagged with them and not private (F148). */
fun cardsFor(person: Person, timelineId: String, cards: List<Card>): List<Card> =
    cards.filter { it.timelineId == timelineId && person.uid in it.people && !it.isPrivate && it.deletedAt == null }

/** Those of [cards] that never went to or came from the person, or changed since then. */
fun newSince(personUid: String, cards: List<Card>, shared: List<SharedCard>): List<Card> {
    val before = shared.filter { it.personUid == personUid }.associate { it.cardUid to it.localHash }
    return cards.filter { before[it.uid] != changeHash(it) }
}

fun inRange(range: ShareRange, personUid: String?, cards: List<Card>, shared: List<SharedCard>): List<Card> = when (range) {
    ShareRange.Everything -> cards
    ShareRange.SinceLast -> if (personUid == null) cards else newSince(personUid, cards, shared)
    is ShareRange.Dates -> cards.filter { it.lastDay >= range.from && it.firstDay <= range.to }
}

fun lastShared(personUid: String, history: List<ShareEvent>): Long? = history.filter { it.personUid == personUid }.maxOfOrNull { it.at }

/** Everyone tagged on [cards], for sending them all at once (F155). */
fun taggedOn(cards: List<Card>, people: List<Person>): List<Person> {
    val uids = cards.flatMap { it.people }.toSet()
    return people.filter { it.uid in uids }
}

/** That it is time to share again: [cards] new ones with [person] since [since] (F153). */
data class SyncReminder(val person: Person, val cards: Int, val since: Long)

/**
 * Whom to remind of: connected people with something new, a week or more after the last share. [reminded] holds when
 * each was last mentioned, and nobody is mentioned twice in a week.
 */
fun syncReminders(
    people: List<Person>,
    cards: List<Card>,
    shared: List<SharedCard>,
    history: List<ShareEvent>,
    reminded: Map<String, Long>,
    now: Long,
): List<SyncReminder> = people.filter { it.canReceive }.mapNotNull { person ->
    val since = lastShared(person.uid, history) ?: return@mapNotNull null
    if (now - maxOf(since, reminded[person.uid] ?: 0L) < SYNC_REMINDER_MILLIS) return@mapNotNull null
    val tagged = cards.filter { person.uid in it.people && !it.isPrivate && it.deletedAt == null }
    val count = newSince(person.uid, tagged, shared).size
    if (count == 0) null else SyncReminder(person, count, since)
}

private const val SYNC_REMINDER_MILLIS = 7 * 24 * 60 * 60 * 1000L
