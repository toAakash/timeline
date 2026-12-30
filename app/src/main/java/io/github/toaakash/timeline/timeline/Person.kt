package io.github.toaakash.timeline.timeline

import java.time.LocalDate

/**
 * Someone or something in the user's life, which cards can be tagged with (F101, F141). Shared by all timelines.
 *
 * [profileId] is the ID of their own timeline. Without one this is a dummy: a profile that nobody is connected to
 * yet, which can get an ID later and keep its cards (F143). [key] is the public key from their code, which
 * share files for them are locked with. [keyVerified] is false when the key came with a file and was never
 * scanned from their phone.
 */
data class Person(
    val uid: String,
    val name: String,
    val emoji: String? = null,
    val note: String? = null,
    val profileId: String? = null,
    val key: String? = null,
    val keyVerified: Boolean = false,
    val kind: ProfileKind = ProfileKind.Person,
    val birthday: LocalDate? = null,
    val photo: String? = null,
) {
    /** Whether cards can be sent to them: a share file needs their key. */
    val canReceive: Boolean get() = profileId != null && key != null

    val face: String get() = emoji ?: if (kind == ProfileKind.Person) name.take(1).uppercase() else kind.emoji
}

/**
 * This person connected to the timeline that [code] belongs to. Only a code [scanned] from their phone proves whose it
 * is: one that came as text could have been swapped on the way.
 */
fun Person.connectedTo(code: ProfileCode, scanned: Boolean): Person = copy(
    profileId = code.id,
    key = code.key,
    keyVerified = scanned || (keyVerified && key == code.key),
    kind = code.kind,
)

/** The cards with [person], oldest first: the user's story with them (F103). */
fun storyWith(person: Person, cards: List<Card>): List<Card> =
    cards.filter { person.uid in it.people }.sortedBy { it.start.date }

/**
 * The moments of [me] and [person] from both sides (F154): cards tagged with them, cards they sent, and, if their
 * timeline is on this phone too, its cards that are tagged with [me].
 */
fun sharedStory(me: Timeline, person: Person, cards: List<Card>, people: List<Person>, timelines: List<Timeline>): List<Card> {
    val id = person.profileId ?: return storyWith(person, cards)
    val mine = people.filter { it.profileId == me.profileId }.map { it.uid }.toSet()
    val theirs = timelines.filter { it.profileId == id }.map { it.id }.toSet()
    return cards.filter { card ->
        person.uid in card.people || card.origin == id || (card.timelineId in theirs && card.people.any { it in mine })
    }.sortedBy { it.start.date }
}
