package io.github.toaakash.timeline.timeline

import java.time.LocalDate

/** The year in one page (F118). */
data class YearReview(
    val year: Int,
    val top: List<Card>,
    val photos: List<String>,
    val cardCount: Int,
    val photoCount: Int,
    val journalDays: Int,
    val moods: Map<Mood, Int>,
    // People on the most cards, with how many.
    val people: List<Pair<Person, Int>>,
) {
    val isEmpty: Boolean get() = cardCount == 0 && journalDays == 0
}

/** Whether any day this card covers is in [year]. */
fun Card.touches(year: Int): Boolean = firstDay.year <= year && lastDay.year >= year

/** The years that have something to look back on, newest first. */
fun yearsWithContent(cards: List<Card>, entries: List<JournalEntry>, today: LocalDate): List<Int> =
    (cards.map { it.firstDay.year } + entries.map { it.date.year }).filter { it <= today.year }
        .toSortedSet().toList().asReversed()

/**
 * Sums up [year]: the [topCount] most important cards in the order they happened, and up to [photoCount]
 * photos, one from each card before a second from any, most important cards first.
 */
fun buildYearReview(
    year: Int,
    cards: List<Card>,
    entries: List<JournalEntry>,
    people: List<Person>,
    topCount: Int = 8,
    photoCount: Int = 12,
): YearReview {
    val inYear = cards.filter { it.occurrence == 0 && it.touches(year) }
        .sortedWith(compareByDescending<Card> { it.importance }.thenBy { it.firstDay })
    val own = entries.filter { it.date.year == year }
    val sources = inYear.map { it.images } + own.sortedBy { it.date }.map { it.images }
    val rounds = sources.maxOfOrNull { it.size } ?: 0
    val photos = (0 until rounds).asSequence().flatMap { round -> sources.mapNotNull { it.getOrNull(round) } }
    val byPerson = inYear.flatMap { it.people }.groupingBy { it }.eachCount()
    return YearReview(
        year = year,
        top = inYear.take(topCount).sortedBy { it.firstDay },
        photos = photos.take(photoCount).toList(),
        cardCount = inYear.size,
        photoCount = sources.sumOf { it.size },
        journalDays = own.map { it.date }.distinct().size,
        moods = moodsIn(year, entries).values.groupingBy { it }.eachCount(),
        people = people.mapNotNull { person -> byPerson[person.uid]?.let { person to it } }
            .sortedByDescending { it.second }.take(5),
    )
}

/** Splits blocks with these [heights] over pages of [pageHeight]. A block too tall for any page gets its own. */
fun pageBreaks(heights: List<Int>, pageHeight: Int): List<IntRange> {
    val pages = ArrayList<IntRange>()
    var first = 0
    var used = 0
    heights.forEachIndexed { index, height ->
        if (index > first && used + height > pageHeight) {
            pages.add(first until index)
            first = index
            used = 0
        }
        used += height
    }
    if (heights.isNotEmpty()) pages.add(first..heights.lastIndex)
    return pages
}
