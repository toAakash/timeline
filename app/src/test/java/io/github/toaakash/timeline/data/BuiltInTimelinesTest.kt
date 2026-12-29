package io.github.toaakash.timeline.data

import io.github.toaakash.timeline.timeline.BuiltInTimeline
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardType
import io.github.toaakash.timeline.timeline.CricketTimelines
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.firstDay
import io.github.toaakash.timeline.timeline.lastDay
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The cricketers' timelines and how they reach new and existing phones (F125). */
class BuiltInTimelinesTest {
    private val dao = FakeTimelineDao()
    private val repository = TimelineRepository(dao, { LegacyPrefs.Snapshot(emptyList(), emptyMap(), null) }, { 1L })
    private val ids = setOf(CricketTimelines.KOHLI, CricketTimelines.DHONI)

    private suspend fun names() = repository.timelines.first().map { it.name }

    @Test
    fun `every card is complete and valid`() {
        CricketTimelines.all().forEach { (timeline, main, later) ->
            val cards = main + later
            assertTrue(main.size > 25)
            assertTrue(cards.all { it.timelineId == timeline.id && it.notes != null && it.title.isNotBlank() })
            assertTrue(cards.all { it.importance in Card.MIN_IMPORTANCE..Card.MAX_IMPORTANCE })
            assertTrue(cards.all { it.firstDay <= it.lastDay && it.firstDay >= timeline.start })
            assertTrue(cards.all { it == it.withValidFields() })
            val birth = cards.single { it.type == CardType.Birthday }
            assertEquals(timeline.start, birth.start.date)
            assertTrue(birth.repeatsYearly)
            assertEquals(main.size, main.map { it.title }.distinct().size)
            assertEquals(later.size, later.map { it.uid }.distinct().size)
        }
    }

    /** How many cards have both the tag for the score and the one for the format. */
    private fun BuiltInTimeline.count(score: String, format: String) =
        (cards + laterCards).count { score in it.tags && format in it.tags }

    @Test
    fun `the innings add up to the career totals`() {
        val (kohli, dhoni) = CricketTimelines.all()
        val formats = listOf("Test", "ODI", "T20I", "IPL")
        assertEquals(listOf(30, 57, 1, 9), formats.map { kohli.count("Hundred", it) })
        assertEquals(listOf(6, 10, 0, 0), formats.map { dhoni.count("Hundred", it) })
        assertEquals(listOf(38, 68), listOf("T20I", "IPL").map { kohli.count("Fifty", it) })
        assertEquals(listOf(2, 24), listOf("T20I", "IPL").map { dhoni.count("Fifty", it) })
    }

    /** The timelines as the first build had them. */
    private val firstBuild = CricketTimelines.all().map { it.copy(laterCards = emptyList()) }

    @Test
    fun `a phone that has the timelines gets only the new cards, once`() = runBlocking {
        val added = repository.addBuiltIns(emptySet(), firstBuild)
        val before = repository.allCards.first()
        repository.deleteCard(before.first().id)
        val now = repository.addBuiltIns(added)
        val after = repository.allCards.first()
        assertEquals(before.size - 1 + CricketTimelines.all().sumOf { it.laterCards.size }, after.size)
        repository.deleteCard(after.last().id)
        repository.addBuiltIns(now)
        assertEquals(after.size - 1, repository.allCards.first().size)
    }

    @Test
    fun `a deleted timeline gets no new cards`() = runBlocking {
        val added = repository.addBuiltIns(emptySet(), firstBuild)
        repository.deleteTimeline(CricketTimelines.KOHLI)
        repository.addBuiltIns(added)
        assertTrue(repository.allCards.first().all { it.timelineId == CricketTimelines.DHONI })
    }

    @Test
    fun `both won the 2011 World Cup on the same day`() {
        val days = CricketTimelines.all().map { all -> all.cards.single { it.title == "Wins the World Cup" }.start.date }
        assertEquals(List(2) { LocalDate.of(2011, 4, 2) }, days)
    }

    @Test
    fun `a new phone gets them after India`() = runBlocking {
        repository.seedIfEmpty()
        assertTrue(repository.addBuiltIns(emptySet()).containsAll(ids))
        assertEquals(listOf("India", "Virat Kohli", "MS Dhoni"), names())
        assertTrue(repository.allCards.first().all { it.uid.isNotEmpty() })
    }

    @Test
    fun `an existing phone gets them once, after the user's own`() = runBlocking {
        dao.upsertTimeline(Timeline("mine", "My life", LocalDate.of(1990, 1, 1), position = 4).toEntity())
        val added = repository.addBuiltIns(emptySet())
        val cards = repository.allCards.first().size
        // Once with the note lost, as if the app was closed in between.
        repository.addBuiltIns(emptySet())
        repository.addBuiltIns(added)
        assertEquals(listOf("My life", "Virat Kohli", "MS Dhoni"), names())
        assertEquals(cards, repository.allCards.first().size)
    }

    @Test
    fun `one that was deleted stays away`() = runBlocking {
        val added = repository.addBuiltIns(emptySet())
        repository.deleteTimeline(CricketTimelines.KOHLI)
        assertEquals(added, repository.addBuiltIns(added))
        assertEquals(listOf("MS Dhoni"), names())
    }
}
