package io.github.toaakash.timeline.data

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
        CricketTimelines.all().forEach { (timeline, cards) ->
            assertTrue(cards.size > 25)
            assertTrue(cards.all { it.timelineId == timeline.id && it.notes != null && it.title.isNotBlank() })
            assertTrue(cards.all { it.importance in Card.MIN_IMPORTANCE..Card.MAX_IMPORTANCE })
            assertTrue(cards.all { it.firstDay <= it.lastDay && it.firstDay >= timeline.start })
            assertTrue(cards.all { it == it.withValidFields() })
            val birth = cards.single { it.type == CardType.Birthday }
            assertEquals(timeline.start, birth.start.date)
            assertTrue(birth.repeatsYearly)
            assertEquals(cards.size, cards.map { it.title }.distinct().size)
        }
    }

    @Test
    fun `both won the 2011 World Cup on the same day`() {
        val days = CricketTimelines.all().map { all -> all.cards.single { it.title == "Wins the World Cup" }.start.date }
        assertEquals(List(2) { LocalDate.of(2011, 4, 2) }, days)
    }

    @Test
    fun `a new phone gets them after India`() = runBlocking {
        repository.seedIfEmpty()
        assertEquals(ids, repository.addBuiltIns(emptySet()))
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
        assertEquals(ids, repository.addBuiltIns(added))
        assertEquals(listOf("MS Dhoni"), names())
    }
}
