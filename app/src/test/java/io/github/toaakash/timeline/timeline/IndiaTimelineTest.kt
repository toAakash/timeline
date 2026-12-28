package io.github.toaakash.timeline.timeline

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IndiaTimelineTest {
    private val india = IndiaTimeline.timeline()
    private val cards = IndiaTimeline.cards()

    @Test
    fun `is the built-in India timeline anchored to Independence Day`() {
        assertEquals(IndiaTimeline.ID, india.id)
        assertEquals("India", india.name)
        assertEquals(LocalDate.of(1947, 8, 15), india.start)
    }

    @Test
    fun `every card belongs to the India timeline`() {
        assertTrue(cards.all { it.timelineId == IndiaTimeline.ID })
    }

    @Test
    fun `the earliest card is the British Raj span`() {
        val earliest = cards.minByOrNull { it.start.spanStart }
        assertEquals("British Raj", earliest?.title)
        assertTrue(earliest?.isRange == true)
    }

    @Test
    fun `includes Independence as a life-event milestone`() {
        val independence = cards.single { it.title == "Independence" }
        assertEquals(CardType.Milestone, independence.type)
        assertEquals(5, independence.importance)
    }

    @Test
    fun `all importances are within the supported range`() {
        assertTrue(cards.all { it.importance in Card.MIN_IMPORTANCE..Card.MAX_IMPORTANCE })
    }
}
