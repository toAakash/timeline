package io.github.toaakash.timeline.timeline

import java.text.Normalizer

/** What a search found. */
data class SearchResults(val cards: List<Card>, val entries: List<JournalEntry>) {
    val isEmpty: Boolean get() = cards.isEmpty() && entries.isEmpty()
}

/**
 * Searches titles, notes, tags and people across all timelines, and the journal (F86). Every word must
 * match somewhere, and a word that starts with # only looks at tags. Cards also have to pass [filter];
 * a filter is about cards, so the journal is left out while one is on. Cards with a match in the title
 * come first, then the newest.
 */
fun search(
    query: String,
    filter: CardFilter,
    cards: List<Card>,
    entries: List<JournalEntry>,
    people: List<Person>,
): SearchResults {
    val words = query.trim().split(WHITESPACE).filter { it.isNotEmpty() && it != "#" }.map { it.folded() }
    if (words.isEmpty() && filter.isEmpty) return SearchResults(emptyList(), emptyList())
    val names = people.associate { it.uid to it.name.folded() }

    val foundCards = cards.filter(filter::matches).mapNotNull { card ->
        val title = card.title.folded()
        val tags = card.tags.map { it.folded() }
        val rest = listOfNotNull(card.notes?.folded()) + card.people.mapNotNull { names[it] }
        val matches = words.all { word ->
            if (word.startsWith("#")) {
                tags.any { it.startsWith(word.drop(1)) }
            } else {
                word in title || tags.any { word in it } || rest.any { word in it }
            }
        }
        if (matches) card to words.any { it in title } else null
    }.sortedWith(compareByDescending<Pair<Card, Boolean>> { it.second }.thenByDescending { it.first.start.date })
        .map { it.first }

    val foundEntries = if (!filter.isEmpty) {
        emptyList()
    } else {
        entries.filter { entry ->
            val text = entry.text.folded()
            words.all { it in text }
        }.sortedByDescending { it.date }
    }
    return SearchResults(foundCards, foundEntries)
}

private val WHITESPACE = Regex("\\s+")
private val MARKS = Regex("[\\u0300-\\u036F]")

/** Lower case and without Latin accents, so that "cafe" finds "Café". Other scripts keep their marks. */
private fun String.folded(): String = Normalizer.normalize(this, Normalizer.Form.NFD).replace(MARKS, "").lowercase()
