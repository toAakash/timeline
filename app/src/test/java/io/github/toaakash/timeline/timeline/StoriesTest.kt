package io.github.toaakash.timeline.timeline

import java.time.LocalDate
import java.time.YearMonth
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The stories at the top of the Memories tab (F135, F136). */
class StoriesTest {
    private val june = LocalDate.of(2026, 6, 15)

    private fun card(id: Long, date: LocalDate, precision: DatePrecision = DatePrecision.Day) =
        Card(id, "t", "Card $id", DatePoint.of(date, precision))

    private fun entry(id: Long, date: LocalDate, mood: Mood? = null, text: String = "Hello", images: List<String> = emptyList()) =
        JournalEntry(id, "e$id", date, text, mood, images = images, createdAt = id)

    private fun stories(
        cards: List<Card>,
        entries: List<JournalEntry> = emptyList(),
        people: List<Person> = emptyList(),
        today: LocalDate = june,
        seed: Int = 1,
        count: Int = 50,
    ) = buildStories(cards, entries, people, today, Random(seed), count)

    private fun Story.keys() = moments.map { it.key }

    /** Ten years of cards with people, tags, weather and photos, and none of them on 15 June. */
    private val life = (0L until 200L).map { id ->
        card(id + 1, june.minusDays(7 + id * 18)).copy(
            importance = 1 + (id % 5).toInt(),
            people = listOf("p${id % 3}"),
            tags = listOf("tag${id % 4}"),
            weather = CardWeather.entries[(id % 7).toInt()],
            favourite = id % 9 == 0L,
            images = if (id % 2 == 0L) listOf("$id.jpg") else emptyList(),
        )
    }
    private val people = (0..2).map { Person("p$it", "Person $it") }
    private val diary = (1L..20L).map { entry(it, june.minusDays(it * 5), Mood.entries[(it % 5).toInt()]) }

    @Test
    fun `nothing to tell means no stories`() {
        assertTrue(stories(emptyList()).isEmpty())
        // The future is not a memory, and neither is a yearly return.
        val future = card(1, june.plusDays(3))
        val birthday = card(2, june.plusDays(9)).copy(repeatsYearly = true)
        assertTrue(stories(listOf(future, birthday, birthday.returning(1))).isEmpty())
    }

    @Test
    fun `one old card is enough for a look back`() {
        val only = stories(listOf(card(1, june.minusYears(3).minusDays(40)))).single()
        assertEquals(StoryKind.LookBack, only.kind)
    }

    @Test
    fun `on this day comes first with the latest year first`() {
        val cards = life + card(900, june.minusYears(5)) + card(901, june.minusYears(1))
        repeat(20) { seed ->
            val first = stories(cards, listOf(entry(7, june.minusYears(3))), people, seed = seed, count = 7).first()
            assertEquals(StoryKind.OnThisDay, first.kind)
            assertEquals(listOf("card-901", "entry-7", "card-900"), first.keys())
        }
    }

    @Test
    fun `the year that is ending or just ended is always there around new year`() {
        listOf(LocalDate.of(2025, 12, 5), LocalDate.of(2026, 1, 20)).forEach { today ->
            val told = stories(life, diary, people, today, count = 7).filter { it.kind != StoryKind.OnThisDay }
            assertEquals("year-2025", told.first().id)
        }
        // At any other time this year is not over yet, so it has no recap.
        assertTrue(stories(life, diary, people).none { it.id == "year-2026" })
    }

    @Test
    fun `every kind has its turn before one comes back`() {
        repeat(20) { seed ->
            val kinds = stories(life, diary, people, seed = seed, count = 8).map { it.kind }
            assertEquals(kinds.distinct(), kinds)
        }
        assertEquals(StoryKind.entries.toSet() - StoryKind.OnThisDay, stories(life, diary, people).map { it.kind }.toSet())
    }

    @Test
    fun `stories don't repeat and stay within the count`() {
        val told = stories(life, diary, people, count = 7)
        assertEquals(7, told.size)
        assertEquals(told.size, told.map { it.id }.distinct().size)
        // One person, one tag and one month with the same three cards make one story, next to the look back.
        val same = (1L..3L).map { card(it, june.minusDays(it)).copy(tags = listOf("trip"), people = listOf("p0")) }
        assertEquals(1, stories(same, people = people).size)
    }

    @Test
    fun `a seed always tells the same stories and another seed tells others`() {
        assertEquals(stories(life, diary, people, count = 7), stories(life, diary, people, count = 7))
        assertTrue((2..6).any { stories(life, diary, people, seed = it, count = 7) != stories(life, diary, people, count = 7) })
    }

    @Test
    fun `a story shows a few moments in order and counts them all`() {
        stories(life, diary, people).forEach { story ->
            assertTrue(story.moments.size in 1..8)
            assertTrue(story.total >= story.moments.size)
            assertEquals(story.moments.sortedBy { it.date }, story.moments)
        }
        val tag = stories(life, diary, people).first { it.kind == StoryKind.Tag }
        assertEquals(50, tag.total)
        assertTrue(tag.moments.all { tag.name in (it as Moment.OfCard).card.tags })
    }

    @Test
    fun `a month recap counts everything in the month`() {
        val may = LocalDate.of(2026, 5, 1)
        val cards = listOf(
            card(1, may).copy(images = listOf("a", "b"), people = listOf("p1")),
            card(2, may.plusDays(3)).copy(people = listOf("p0", "p1")),
            card(3, may.plusDays(9), DatePrecision.Week),
            card(4, may.minusDays(1)),
        )
        // The second entry has nothing to show, but its mood and its day count.
        val entries = listOf(
            entry(1, may.plusDays(5), Mood.Good, images = listOf("c")),
            entry(2, may.plusDays(6), Mood.Great, text = ""),
        )
        val story = stories(cards, entries, people).single { it.id == "month-2026-05" }
        assertEquals(YearMonth.of(2026, 5), story.month)
        assertEquals(4, story.moments.size)
        val recap = story.recap!!
        assertEquals(listOf(3, 3, 2), listOf(recap.cards, recap.photos, recap.journalDays))
        assertEquals(listOf("p1", "p0"), recap.people.map { it.uid })
        assertEquals(Mood.Great, recap.topMood)
    }

    @Test
    fun `a card pinned to a year is in the year recap and in no month`() {
        val cards = (1L..5L).map { card(it, LocalDate.of(2020, 3, 1), DatePrecision.Year) }
        val told = stories(cards)
        assertTrue(told.any { it.id == "year-2020" })
        assertFalse(told.any { it.kind == StoryKind.Month })
    }

    @Test
    fun `covers use a photo once while there are others`() {
        val told = stories(life, diary, people, count = 7)
        val covers = told.flatMap { it.cover }
        assertTrue(covers.isNotEmpty())
        assertEquals(covers.distinct(), covers)
        assertTrue(told.all { it.cover.size <= if (it.recap != null) 3 else 1 })
    }

    @Test
    fun `an open story follows edits and deletions`() {
        val cards = (1L..3L).map { card(it, june.minusDays(40 + it)) }
        val story = stories(cards).first()
        val now = story.updated(listOf(cards[0].copy(title = "New"), cards[2]), emptyList())!!
        assertEquals(listOf("Card 3", "New"), now.moments.map { (it as Moment.OfCard).card.title })
        assertNull(story.updated(emptyList(), emptyList()))
    }
}
