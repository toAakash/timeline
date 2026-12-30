package io.github.toaakash.timeline.timeline

import kotlinx.serialization.Serializable

/**
 * Which cards the user wants to see (F90). Choices of one kind widen the result, such as Family or
 * Travel, and different kinds narrow it, such as Birthday with Asha. [people] holds uids.
 */
@Serializable
data class CardFilter(
    val types: Set<CardType> = emptySet(),
    val tags: Set<String> = emptySet(),
    val people: Set<String> = emptySet(),
    val repeating: Boolean = false,
    val withPhotos: Boolean = false,
    val withVoice: Boolean = false,
    val favourites: Boolean = false,
) {
    val isEmpty: Boolean get() = this == CardFilter()

    fun matches(card: Card): Boolean =
        (types.isEmpty() || card.type in types) &&
            (tags.isEmpty() || card.tags.any { tag -> tags.any { it.equals(tag, ignoreCase = true) } }) &&
            (people.isEmpty() || card.people.any { it in people }) &&
            (!repeating || card.repeatsYearly) &&
            (!withPhotos || card.images.isNotEmpty()) &&
            (!withVoice || card.voiceNotes.isNotEmpty()) &&
            (!favourites || card.favourite)
}

/** A filter kept under a name for one tap (F93). */
data class SavedFilter(val id: Long = 0L, val name: String, val filter: CardFilter)

/** Every tag in use, most used first. Tags that differ only in case count as one. */
fun tagsOf(cards: List<Card>): List<String> =
    cards.flatMap { it.tags }.groupBy { it.lowercase() }.values
        .sortedWith(compareByDescending<List<String>> { it.size }.thenBy { it.first().lowercase() })
        .map { it.first() }
