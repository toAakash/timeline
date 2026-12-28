package io.github.toaakash.timeline.timeline

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class DatePointTest {

    @Test
    fun `a day point keeps its exact date and spans one day`() {
        val point = DatePoint.of(LocalDate.of(2021, 3, 17), DatePrecision.Day)
        assertEquals(LocalDate.of(2021, 3, 17), point.date)
        assertEquals(LocalDate.of(2021, 3, 17), point.spanEnd)
    }

    @Test
    fun `a week point snaps back to its Monday and ends on the Sunday`() {
        // 17 March 2021 was a Wednesday.
        val point = DatePoint.of(LocalDate.of(2021, 3, 17), DatePrecision.Week)
        assertEquals(LocalDate.of(2021, 3, 15), point.date)
        assertEquals(LocalDate.of(2021, 3, 21), point.spanEnd)
    }

    @Test
    fun `a month point snaps to the first and ends on the last day`() {
        val point = DatePoint.of(LocalDate.of(2021, 2, 17), DatePrecision.Month)
        assertEquals(LocalDate.of(2021, 2, 1), point.date)
        assertEquals(LocalDate.of(2021, 2, 28), point.spanEnd)
    }

    @Test
    fun `a year point snaps to 1 January and ends on 31 December`() {
        val point = DatePoint.of(LocalDate.of(2021, 6, 30), DatePrecision.Year)
        assertEquals(LocalDate.of(2021, 1, 1), point.date)
        assertEquals(LocalDate.of(2021, 12, 31), point.spanEnd)
    }
}
