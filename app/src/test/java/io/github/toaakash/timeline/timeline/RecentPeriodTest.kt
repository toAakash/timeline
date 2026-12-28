package io.github.toaakash.timeline.timeline

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class RecentPeriodTest {
    @Test
    fun `runs from three months ago to today`() {
        val period = RecentPeriod(LocalDate.of(2026, 12, 28))

        assertEquals(LocalDate.of(2026, 9, 28), period.start)
        assertEquals(0f, period.position(period.start))
        assertEquals(1f, period.position(period.today))
    }

    @Test
    fun `marks months and Mondays, but not the two ends`() {
        // 28 September and 28 December 2026 are both Mondays.
        val period = RecentPeriod(LocalDate.of(2026, 12, 28))

        assertEquals(
            listOf(10, 11, 12).map { LocalDate.of(2026, it, 1) },
            period.monthStarts,
        )
        assertEquals(LocalDate.of(2026, 10, 5), period.weekStarts.first())
        assertEquals(LocalDate.of(2026, 12, 21), period.weekStarts.last())
        assertEquals(12, period.weekStarts.size)
    }

    @Test
    fun `starts on the last day of a shorter month, across a new year`() {
        assertEquals(
            LocalDate.of(2027, 2, 28),
            RecentPeriod(LocalDate.of(2027, 5, 31)).start,
        )
        assertEquals(
            listOf(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 1)),
            RecentPeriod(LocalDate.of(2027, 2, 1)).monthStarts,
        )
    }
}
