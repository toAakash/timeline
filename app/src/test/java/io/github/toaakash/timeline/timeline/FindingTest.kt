package io.github.toaakash.timeline.timeline

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Filters, search, links and people (F75, F86, F90, F91, F101–F103). */
class FindingTest {
    private val asha = Person("asha", "Asha")
    private fun card(id: Long, title: String, year: Int = 2020) =
        Card(id, "t", title, DatePoint(LocalDate.of(year, 6, 1), DatePrecision.Day), uid = "c$id")

    private val birthday = card(1, "Turning five", 2019).copy(type = CardType.Birthday, people = listOf("asha"), repeatsYearly = true)
    private val trip = card(2, "Café in Goa", 2021).copy(tags = listOf("Travel", "food"), images = listOf("a.jpg"), importance = 1)
    private val job = card(3, "New job", 2022).copy(notes = "Told Asha over coffee", tags = listOf("work"), voiceNotes = listOf("v.m4a"))
    private val all = listOf(birthday, trip, job)
    private val entries = listOf(JournalEntry(1, "e1", LocalDate.of(2021, 6, 2), "Coffee by the sea"))

    private fun found(filter: CardFilter) = all.filter(filter::matches).map { it.id }
    private fun hits(query: String, filter: CardFilter = CardFilter()) =
        search(query, filter, all, entries, listOf(asha)).cards.map { it.id }

    @Test
    fun `an empty filter lets everything through`() {
        assertTrue(CardFilter().isEmpty)
        assertEquals(listOf(1L, 2L, 3L), found(CardFilter()))
    }

    @Test
    fun `choices of one kind widen and different kinds narrow`() {
        assertEquals(listOf(2L, 3L), found(CardFilter(tags = setOf("travel", "WORK"))))
        assertEquals(listOf(1L), found(CardFilter(types = setOf(CardType.Birthday), people = setOf("asha"))))
        assertTrue(found(CardFilter(types = setOf(CardType.Birthday), tags = setOf("travel"))).isEmpty())
        assertEquals(listOf(2L), found(CardFilter(withPhotos = true)))
        assertEquals(listOf(3L), found(CardFilter(withVoice = true)))
        assertEquals(listOf(1L), found(CardFilter(repeating = true)))
    }

    @Test
    fun `tags are listed by use whatever their case`() {
        assertEquals(listOf("Travel", "food", "work"), tagsOf(all + card(4, "x").copy(tags = listOf("travel"))))
    }

    @Test
    fun `a filtered timeline hides nothing because of importance`() {
        ZoomView.entries.forEach { view ->
            val layout = buildAxisLayout(listOf(trip, job), view, showAll = true)
            assertEquals(2, layout.sideCards.size)
            assertTrue(layout.dots.isEmpty() && layout.counts.isEmpty())
        }
        assertTrue(buildAxisLayout(listOf(trip, job), ZoomView.MultiYear).sideCards.isEmpty())
    }

    @Test
    fun `search looks at titles, notes, tags and people, titles first`() {
        assertEquals(listOf(2L), hits("cafe"))
        assertEquals(listOf(3L, 1L), hits("ASHA"))
        assertEquals(listOf(3L), hits("job coffee"))
        assertEquals(listOf(2L), hits("#trav"))
        assertTrue(hits("#cafe").isEmpty())
        assertEquals(listOf(3L, 2L), hits("o").filter { it != 1L })
    }

    @Test
    fun `search covers the journal unless a filter is on`() {
        assertEquals(1, search("coffee", CardFilter(), all, entries, emptyList()).entries.size)
        assertTrue(search("coffee", CardFilter(withVoice = true), all, entries, emptyList()).entries.isEmpty())
        assertTrue(search("  ", CardFilter(), all, entries, emptyList()).isEmpty)
        assertEquals(listOf(2L), hits("", CardFilter(withPhotos = true)))
    }

    @Test
    fun `links work both ways and can be cut from either side`() {
        val linked = listOf(birthday.copy(links = listOf("c2")), trip, job)
        assertEquals(listOf(2L), linkedCards(linked[0], linked).map { it.id })
        assertEquals(listOf(1L), linkedCards(linked[1], linked).map { it.id })
        assertTrue(linkedCards(job, linked).isEmpty())
        assertEquals(listOf(emptyList<String>()), cardsToUnlink(trip, linked).map { it.links })
        assertTrue(cardsToUnlink(trip.copy(links = listOf("c1")), linked).isEmpty())
    }

    @Test
    fun `a story with someone runs from the oldest card`() {
        val both = listOf(job.copy(people = listOf("asha")), birthday, trip)
        assertEquals(listOf(1L, 3L), storyWith(asha, both).map { it.id })
    }

    @Test
    fun `comparing keeps each timeline on its own side`() {
        val cards = (1L..6L).map { card(it, "c$it", 2000 + it.toInt()) }
        val placed = placeCards(
            cards = cards,
            yOf = { (it.year - 2000) * 100f },
            viewportHeight = 800f,
            cardHeight = 50f,
            gap = 8f,
            sideOf = { it.id > 3 },
        )
        assertEquals(6, placed.size)
        assertEquals(1, placed.filter { it.card.id > 3 }.map { it.onRight }.distinct().size)
        assertTrue(placed.filter { it.card.id > 3 }.all { it.onRight })
        assertFalse(placed.filter { it.card.id <= 3 }.any { it.onRight })
    }
}
