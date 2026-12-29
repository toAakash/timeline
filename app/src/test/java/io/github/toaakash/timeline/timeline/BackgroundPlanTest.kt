package io.github.toaakash.timeline.timeline

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundPlanTest {
    private val main = TimelineBackground.Preset(PresetBackground.Photo3)
    private val dusk = TimelineBackground.Preset(PresetBackground.Photo1)
    private val own = TimelineBackground.Custom("a.jpg")

    private fun range(id: Long, start: String, end: String, background: TimelineBackground, rank: Long = id) =
        BackgroundRange(id, "t", LocalDate.parse(start), LocalDate.parse(end), background, rank)

    private val plan = BackgroundPlan(
        mode = BackgroundMode.ByDates,
        main = main,
        ranges = listOf(range(1, "2019-10-04", "2023-03-13", dusk), range(2, "2022-01-01", "2022-12-31", own)),
    )

    private fun BackgroundPlan.on(date: String) = at(LocalDate.parse(date))

    @Test
    fun `a range includes both its first and last day`() {
        assertEquals(main, plan.on("2019-10-03"))
        assertEquals(dusk, plan.on("2019-10-04"))
        assertEquals(dusk, plan.on("2023-03-13"))
        assertEquals(main, plan.on("2023-03-14"))
    }

    @Test
    fun `a one day range covers that day only`() {
        val single = plan.copy(ranges = listOf(range(1, "2024-05-01", "2024-05-01", own)))
        assertEquals(main, single.on("2024-04-30"))
        assertEquals(own, single.on("2024-05-01"))
        assertEquals(main, single.on("2024-05-02"))
    }

    @Test
    fun `the range saved last wins on shared dates, whatever order they are listed in`() {
        assertEquals(own, plan.on("2022-06-01"))
        assertEquals(own, plan.copy(ranges = plan.ranges.reversed()).on("2022-06-01"))
        val resaved = plan.copy(ranges = plan.ranges.map { if (it.id == 1L) it.copy(rank = 3) else it })
        assertEquals(dusk, resaved.on("2022-06-01"))
    }

    @Test
    fun `one photo mode ignores the ranges but keeps them`() {
        val one = plan.copy(mode = BackgroundMode.OnePhoto)
        assertEquals(main, one.on("2022-06-01"))
        assertEquals(own, one.copy(mode = BackgroundMode.ByDates).on("2022-06-01"))
    }

    @Test
    fun `a draft reports the range it covers, but never itself`() {
        assertEquals(2L, plan.overlapping(range(0, "2022-12-31", "2023-01-05", main))?.id)
        assertEquals(1L, plan.overlapping(range(2, "2022-01-01", "2022-12-31", own))?.id)
        assertNull(plan.overlapping(range(0, "2023-03-14", "2024-01-01", main)))
    }

    @Test
    fun `an end before the start is not valid`() {
        assertFalse(range(1, "2020-01-02", "2020-01-01", own).isValid)
        assertTrue(range(1, "2020-01-01", "2020-01-01", own).isValid)
    }

    @Test
    fun `an unknown mode falls back to one photo`() {
        assertEquals(BackgroundMode.ByDates, parseBackgroundMode("ByDates"))
        assertEquals(BackgroundMode.OnePhoto, parseBackgroundMode("nonsense"))
        assertEquals(BackgroundMode.OnePhoto, parseBackgroundMode(null))
    }
}
