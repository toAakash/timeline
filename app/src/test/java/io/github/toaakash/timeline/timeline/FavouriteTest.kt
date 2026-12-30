package io.github.toaakash.timeline.timeline

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Favourites and the two card sizes (F131 to F133). */
class FavouriteTest {
    private fun card(id: Long, importance: Int, favourite: Boolean = false, day: Long = id) = Card(
        id, "t", "c$id", DatePoint(LocalDate.of(2026, 1, 1).plusDays(day), DatePrecision.Day),
        importance = importance, favourite = favourite,
    )

    private fun place(cards: List<Card>, height: Float = 800f, perDay: Float = 100f) = placeCards(
        cards = cards,
        yOf = { (it.toEpochDay() - LocalDate.of(2026, 1, 1).toEpochDay()) * perDay },
        viewportHeight = height,
        cardHeight = 50f,
        gap = 8f,
        bigHeight = { if (it.isFeatured) 120f else null },
    )

    @Test
    fun `important cards and favourites are featured`() {
        assertEquals(listOf(false, false, false, true, true), (1..5).map { card(1, it).isFeatured })
        assertTrue(card(1, 1, favourite = true).isFeatured)
    }

    @Test
    fun `a favourite shows in full at every zoom`() {
        val cards = listOf(card(1, 1), card(2, 1, favourite = true), card(3, 5))
        ZoomView.entries.forEach { view ->
            val shown = buildAxisLayout(cards, view).sideCards.single { it.card.id == 2L }
            assertFalse("$view", shown.compact)
        }
    }

    @Test
    fun `the yearly returns of a favourite are not featured`() {
        val birthday = card(1, 5, favourite = true).copy(repeatsYearly = true)
        assertTrue(birthday.isFeatured)
        assertFalse(birthday.returning(1).isFeatured)
    }

    @Test
    fun `the filter can show only favourites`() {
        val cards = listOf(card(1, 5), card(2, 1, favourite = true), card(3, 2))
        val filter = CardFilter(favourites = true)
        assertFalse(filter.isEmpty)
        assertEquals(listOf(2L), cards.filter(filter::matches).map { it.id })
    }

    @Test
    fun `only featured cards are placed big`() {
        val placed = place(listOf(card(1, 2), card(3, 5), card(5, 1, favourite = true)))
        assertEquals(setOf(3L, 5L), placed.filter { it.big }.map { it.card.id }.toSet())
        assertTrue(placed.all { it.height == if (it.big) 120f else 50f })
    }

    @Test
    fun `cards of both sizes never overlap, and a featured one without room is small`() {
        val placed = place((1L..30L).map { card(it, importance = 1 + (it % 5).toInt(), day = it / 5) })
        listOf(true, false).forEach { side ->
            val column = placed.filter { it.onRight == side }.sortedBy { it.cardCenterY }
            column.zipWithNext().forEach { (a, b) ->
                assertTrue("${a.card.id} and ${b.card.id}", a.cardCenterY + a.height / 2 <= b.cardCenterY - b.height / 2)
            }
        }
        assertTrue(placed.any { it.card.isFeatured && !it.big })
        assertTrue(placed.any { it.big })
    }

    @Test
    fun `a big card leaves the screen with its date`() {
        val placed = place(listOf(card(1, 5, day = 0))).single()
        assertTrue(placed.big)
        assertEquals(0f, placed.cardCenterY, 0.001f)
        assertNull(placed.rangeTopY)
    }
}
