package io.github.toaakash.timeline.timeline

import java.time.LocalDate
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoriesTest {
    private val today = LocalDate.of(2026, 6, 15)

    private fun card(id: Long, start: LocalDate, end: LocalDate? = null, importance: Int = 2) = Card(
        id = id,
        timelineId = "t",
        title = "Card $id",
        start = DatePoint(start, DatePrecision.Day),
        end = end?.let { DatePoint(it, DatePrecision.Day) },
        importance = importance,
    )

    private fun ids(cards: List<Card>) = cards.map { it.id }

    @Test
    fun `cards are split into now, upcoming and past around today`() {
        val cards = listOf(
            card(1, today.minusDays(40)),
            card(2, today.plusDays(10)),
            card(3, today),
            card(4, today.minusDays(5), today.plusDays(5)),
        )
        val memories = buildMemories(cards, today, Random(1))
        assertEquals(setOf(3L, 4L), ids(memories.happeningNow).toSet())
        assertEquals(listOf(2L), ids(memories.upcoming))
        assertEquals(listOf(1L), ids(memories.recent))
    }

    @Test
    fun `upcoming starts with the soonest and recent with the most recent`() {
        val cards = listOf(
            card(1, today.plusDays(30)),
            card(2, today.plusDays(3)),
            card(3, today.minusDays(100)),
            card(4, today.minusDays(2)),
        )
        val memories = buildMemories(cards, today, Random(1))
        assertEquals(listOf(2L, 1L), ids(memories.upcoming))
        assertEquals(listOf(4L, 3L), ids(memories.recent))
    }

    @Test
    fun `a range counts as past from the day after it ends`() {
        val range = card(1, today.minusDays(10), today.minusDays(1))
        val memories = buildMemories(listOf(range), today, Random(1))
        assertEquals(listOf(1L), ids(memories.recent))
        assertTrue(memories.happeningNow.isEmpty())
    }

    @Test
    fun `near lists are capped`() {
        val cards = (1L..10L).map { card(it, today.plusDays(it)) } + (11L..20L).map { card(it, today.minusDays(it)) }
        val memories = buildMemories(cards, today, Random(1), nearCount = 4)
        assertEquals(4, memories.upcoming.size)
        assertEquals(4, memories.recent.size)
    }

    @Test
    fun `random memories are past cards that are not already listed as recent`() {
        val past = (1L..12L).map { card(it, today.minusDays(it * 30)) }
        val future = card(100, today.plusDays(5))
        val memories = buildMemories(past + future, today, Random(7))
        assertEquals(3, memories.random.size)
        val recentIds = ids(memories.recent).toSet()
        memories.random.forEach {
            assertTrue(it.lastDay < today)
            assertTrue(it.id !in recentIds)
        }
        assertEquals(memories.random.size, ids(memories.random).toSet().size)
    }

    @Test
    fun `the same seed gives the same random memories and another seed can differ`() {
        val past = (1L..30L).map { card(it, today.minusDays(it * 30)) }
        val a = buildMemories(past, today, Random(3)).random
        assertEquals(ids(a), ids(buildMemories(past, today, Random(3)).random))
        val others = (4..40).map { ids(buildMemories(past, today, Random(it)).random) }
        assertTrue(others.any { it != ids(a) })
    }

    @Test
    fun `important cards are picked more often than minor ones`() {
        val minor = (1L..10L).map { card(it, today.minusDays(it * 30), importance = 1) }
        val major = (11L..20L).map { card(it, today.minusDays(it * 30), importance = 5) }
        var majorPicks = 0
        var minorPicks = 0
        repeat(300) { seed ->
            buildMemories(minor + major, today, Random(seed), nearCount = 0, randomCount = 3).random.forEach {
                if (it.importance == 5) majorPicks++ else minorPicks++
            }
        }
        assertTrue("major=$majorPicks minor=$minorPicks", majorPicks > minorPicks * 2)
    }

    @Test
    fun `no cards gives empty memories`() {
        val memories = buildMemories(emptyList(), today, Random(1))
        assertTrue(memories.happeningNow.isEmpty() && memories.upcoming.isEmpty())
        assertTrue(memories.recent.isEmpty() && memories.random.isEmpty())
    }

    @Test
    fun `relative time picks a natural unit`() {
        assertNull(relativeTime(today, today))
        assertEquals(RelativeTime(1, RelativeUnit.Days, false), relativeTime(today, today.minusDays(1)))
        assertEquals(RelativeTime(3, RelativeUnit.Days, true), relativeTime(today, today.plusDays(3)))
        assertEquals(RelativeTime(3, RelativeUnit.Weeks, false), relativeTime(today, today.minusDays(21)))
        assertEquals(RelativeTime(5, RelativeUnit.Months, true), relativeTime(today, today.plusMonths(5)))
        assertEquals(RelativeTime(2, RelativeUnit.Years, false), relativeTime(today, today.minusYears(2)))
    }
}
