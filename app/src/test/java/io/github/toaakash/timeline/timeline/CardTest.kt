package io.github.toaakash.timeline.timeline

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardTest {

    private fun day(y: Int, m: Int, d: Int) = DatePoint.of(LocalDate.of(y, m, d), DatePrecision.Day)

    @Test
    fun `a card with no end is a point`() {
        val card = Card(timelineId = "t", title = "A thought", start = day(2020, 1, 1))
        assertFalse(card.isRange)
        assertEquals(LocalDate.of(2020, 1, 1), card.anchorDate)
    }

    @Test
    fun `a card whose end is after its start is a range`() {
        val card = Card(
            timelineId = "t",
            title = "A phase",
            start = day(2020, 1, 1),
            end = day(2021, 1, 1),
        )
        assertTrue(card.isRange)
    }

    @Test
    fun `an end on the same day is not a range`() {
        val card = Card(timelineId = "t", title = "x", start = day(2020, 1, 1), end = day(2020, 1, 1))
        assertFalse(card.isRange)
    }

    @Test
    fun `importance is clamped to one through five`() {
        assertEquals(1, clampImportance(0))
        assertEquals(1, clampImportance(-4))
        assertEquals(5, clampImportance(9))
        assertEquals(3, clampImportance(3))
    }

    @Test
    fun `new cards default to importance two`() {
        assertEquals(2, Card(timelineId = "t", title = "x", start = day(2020, 1, 1)).importance)
    }
}
