package io.github.toaakash.timeline.timeline

import io.github.toaakash.timeline.timeline.CardStyle.Counted
import io.github.toaakash.timeline.timeline.CardStyle.Dot
import io.github.toaakash.timeline.timeline.CardStyle.Full
import io.github.toaakash.timeline.timeline.CardStyle.TitleOnly
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardLayoutTest {

    private fun card(id: Long, year: Int, importance: Int) = Card(
        id = id,
        timelineId = "t",
        title = "c$id",
        start = DatePoint.of(LocalDate.of(year, 6, 1), DatePrecision.Day),
        importance = importance,
    )

    @Test
    fun `styleFor follows the shrink table`() {
        // Rows are importance 5..1; columns are Day, Week, Month, Year, Multi-year (F13).
        val table = mapOf(
            5 to listOf(Full, Full, Full, Full, Full),
            4 to listOf(Full, Full, Full, Full, TitleOnly),
            3 to listOf(Full, Full, Full, TitleOnly, Dot),
            2 to listOf(Full, Full, TitleOnly, Dot, Counted),
            1 to listOf(Full, TitleOnly, Dot, Counted, Counted),
        )
        table.forEach { (importance, expected) ->
            ZoomView.entries.forEach { view ->
                assertEquals(
                    "importance $importance at $view",
                    expected[view.index],
                    styleFor(importance, view),
                )
            }
        }
    }

    @Test
    fun `zoomViewFor maps tick units to views`() {
        assertEquals(ZoomView.Day, zoomViewFor(TickUnit.Day))
        assertEquals(ZoomView.Week, zoomViewFor(TickUnit.Week))
        assertEquals(ZoomView.Month, zoomViewFor(TickUnit.Month))
        assertEquals(ZoomView.Year, zoomViewFor(TickUnit.Year))
        assertEquals(ZoomView.MultiYear, zoomViewFor(TickUnit.Decade))
        assertEquals(ZoomView.MultiYear, zoomViewFor(TickUnit.Century))
    }

    @Test
    fun `minor cards fold into a count beside a shown card`() {
        val cards = listOf(
            card(1, 2001, importance = 5),
            card(2, 2002, importance = 1),
            card(3, 2003, importance = 1),
            card(4, 2004, importance = 1),
        )

        val layout = buildAxisLayout(cards, ZoomView.MultiYear)

        assertEquals(listOf(5), layout.sideCards.map { it.card.importance })
        assertTrue(layout.dots.isEmpty())
        assertEquals(1, layout.counts.size)
        assertEquals(LocalDate.of(2000, 1, 1), layout.counts.single().anchor)
        assertEquals(3, layout.counts.single().count)
    }

    @Test
    fun `an all-minor period promotes its top card so it is not blank`() {
        val cards = listOf(
            card(1, 2001, importance = 1),
            card(2, 2002, importance = 2),
            card(3, 2003, importance = 1),
        )

        val layout = buildAxisLayout(cards, ZoomView.MultiYear)

        // No card is naturally shown in this decade, so the importance-2 one is promoted to a dot.
        assertEquals(listOf(2), layout.dots.map { it.importance })
        assertEquals(2, layout.counts.single().count)
        assertTrue(layout.sideCards.isEmpty())
    }

    @Test
    fun `birthdays show with up to three months on screen`() {
        assertTrue(showsBirthdays(30f))
        assertTrue(showsBirthdays(92f))
        assertEquals(false, showsBirthdays(120f))
        assertEquals(false, showsBirthdays(3_650f))
    }

    @Test
    fun `the period on screen follows the zoom`() {
        val date = LocalDate.of(2026, 12, 30)
        fun period(view: ZoomView) = "${periodAnchor(date, view)} ${periodEnd(date, view)}"
        assertEquals("2026-12-30 2026-12-30", period(ZoomView.Day))
        assertEquals("2026-12-28 2027-01-03", period(ZoomView.Week))
        assertEquals("2026-12-01 2026-12-31", period(ZoomView.Month))
        assertEquals("2026-01-01 2026-12-31", period(ZoomView.Year))
        assertEquals("2020-01-01 2029-12-31", period(ZoomView.MultiYear))
    }
}
