package io.github.toaakash.timeline.timeline

/** Someone in the user's life, whom cards can be linked to (F101). Shared by all timelines. */
data class Person(val uid: String, val name: String, val emoji: String? = null, val note: String? = null)

/** The cards with [person], oldest first: the user's story with them (F103). */
fun storyWith(person: Person, cards: List<Card>): List<Card> =
    cards.filter { person.uid in it.people }.sortedBy { it.start.date }
