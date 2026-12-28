package io.github.toaakash.timeline.timeline

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineMathTest {

    private fun day(y: Int, m: Int, d: Int) = DatePoint.of(LocalDate.of(y, m, d), DatePrecision.Day)

    private fun card(y: Int, title: String, importance: Int = Card.DEFAULT_IMPORTANCE, end: DatePoint? = null) =
        Card(timelineId = "t", title = title, start = day(y, 1, 1), end = end, importance = importance)

    @Test
    fun `chooseTickUnit picks finer units as the view zooms in`() {
        val minSpacing = 60f
        assertEquals(TickUnit.Day, chooseTickUnit(pixelsPerDay = 100f, minSpacingPx = minSpacing))
        assertEquals(TickUnit.Year, chooseTickUnit(pixelsPerDay = 0.5f, minSpacingPx = minSpacing))
        assertEquals(TickUnit.Century, chooseTickUnit(pixelsPerDay = 0.0001f, minSpacingPx = minSpacing))
    }

    @Test
    fun `tickDates lands on real year boundaries`() {
        val ticks = tickDates(TickUnit.Year, LocalDate.of(2018, 6, 1), LocalDate.of(2021, 3, 1))
        assertEquals(
            listOf(LocalDate.of(2019, 1, 1), LocalDate.of(2020, 1, 1), LocalDate.of(2021, 1, 1)),
            ticks,
        )
    }

    @Test
    fun `tickDates aligns decades to multiples of ten`() {
        val ticks = tickDates(TickUnit.Decade, LocalDate.of(1995, 1, 1), LocalDate.of(2025, 1, 1))
        assertEquals(
            listOf(LocalDate.of(2000, 1, 1), LocalDate.of(2010, 1, 1), LocalDate.of(2020, 1, 1)),
            ticks,
        )
    }

    @Test
    fun `tickDates lands on the first of each month`() {
        val ticks = tickDates(TickUnit.Month, LocalDate.of(2020, 1, 15), LocalDate.of(2020, 4, 10))
        assertEquals(
            listOf(LocalDate.of(2020, 2, 1), LocalDate.of(2020, 3, 1), LocalDate.of(2020, 4, 1)),
            ticks,
        )
    }

    @Test
    fun `tickDates is empty when the range is inverted`() {
        assertTrue(tickDates(TickUnit.Year, LocalDate.of(2021, 1, 1), LocalDate.of(2019, 1, 1)).isEmpty())
    }

    @Test
    fun `placeCards keeps the important cards when slots run out`() {
        // A viewport only tall enough for one card per side, so of three cards stacked on the same
        // spot the two most important win the space and the least important drops away.
        val cards = listOf(
            card(2000, "low", importance = 1),
            card(2001, "high", importance = 5),
            card(2002, "normal", importance = 3),
        )

        val placed = placeCards(
            cards = cards,
            yOf = { 50f },
            viewportHeight = 100f,
            cardHeight = 80f,
            gap = 10f,
        )

        assertEquals(2, placed.size)
        assertEquals(setOf("high", "normal"), placed.map { it.card.title }.toSet())
        assertEquals(setOf(true, false), placed.map { it.onRight }.toSet())
    }

    @Test
    fun `placeCards drops cards outside the viewport`() {
        val cards = listOf(card(2000, "offscreen"), card(2001, "visible"))

        val placed = placeCards(
            cards = cards,
            yOf = { if (it.year == 2000) -10_000f else 300f },
            viewportHeight = 600f,
            cardHeight = 80f,
            gap = 10f,
        )

        assertEquals(listOf("visible"), placed.map { it.card.title })
    }

    @Test
    fun `placeCards reports a range's bar span`() {
        val ranged = card(2000, "span", end = day(2010, 1, 1))

        val placed = placeCards(
            cards = listOf(ranged),
            yOf = { if (it.year == 2000) 100f else 300f },
            viewportHeight = 600f,
            cardHeight = 80f,
            gap = 10f,
        ).single()

        assertEquals(100f, placed.rangeTopY)
        assertEquals(300f, placed.rangeBottomY)
    }
}
