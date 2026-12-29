package io.github.toaakash.timeline.timeline

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The journal, On this day, the widget's memory, the year in review and the trash (F82, F94–F100, F118, F121). */
class JournalAndReviewTest {
    private fun day(text: String) = LocalDate.parse(text)
    private fun entry(id: Long, date: String, mood: Mood? = null, text: String = "x", createdAt: Long = id) =
        JournalEntry(id, "e$id", day(date), text, mood, createdAt = createdAt)
    private fun card(id: Long, date: String, importance: Int = 2, precision: DatePrecision = DatePrecision.Day) =
        Card(id, "t", "c$id", DatePoint(day(date), precision), importance = importance, uid = "c$id")

    @Test
    fun `the question changes every day and on request`() {
        val today = day("2026-12-29")
        assertEquals((promptIndex(today, 30) + 1) % 30, promptIndex(today.plusDays(1), 30))
        assertEquals((promptIndex(today, 30) + 1) % 30, promptIndex(today, 30, skip = 1))
        assertTrue(promptIndex(day("1950-01-01"), 30) in 0 until 30)
    }

    @Test
    fun `the latest mood of a day counts`() {
        val entries = listOf(
            entry(2, "2026-01-05", Mood.Great),
            entry(1, "2026-01-05", Mood.Low),
            entry(3, "2026-01-05"),
            entry(4, "2026-02-01", Mood.Okay),
            entry(5, "2025-01-05", Mood.Awful),
        )
        val moods = moodsIn(2026, entries)
        assertEquals(mapOf(day("2026-01-05") to Mood.Great, day("2026-02-01") to Mood.Okay), moods)
        assertEquals(mapOf(Mood.Great to 1), moodCounts(moods, YearMonth.of(2026, 1)))
    }

    @Test
    fun `an entry is blank only with nothing in it`() {
        assertTrue(entry(1, "2026-01-01", text = "  ").isBlank)
        assertFalse(entry(1, "2026-01-01", Mood.Good, text = "").isBlank)
        assertFalse(entry(1, "2026-01-01", text = "").copy(voiceNotes = listOf("v")).isBlank)
    }

    @Test
    fun `a card from an entry takes its first line as the title`() {
        val short = cardFrom(entry(1, "2026-01-05", Mood.Good, "Moved house"), "t")
        assertEquals("Moved house", short.title)
        assertNull(short.notes)
        assertEquals(Mood.Good.emoji, short.emoji)
        assertEquals(day("2026-01-05"), short.start.date)
        val long = cardFrom(entry(1, "2026-01-05", text = "word ".repeat(40)), "t")
        assertTrue(long.title.length <= 61 && long.title.endsWith("word…"))
        assertEquals("word ".repeat(40).trim(), long.notes)
        assertEquals("", cardFrom(entry(1, "2026-01-05", Mood.Good, ""), "t").title)
    }

    @Test
    fun `on this day finds the date in earlier years only`() {
        val cards = listOf(
            card(1, "2020-06-10"), card(2, "2024-06-10"), card(3, "2026-06-10"), card(4, "2020-06-11"),
            card(5, "2020-06-10", precision = DatePrecision.Month),
        )
        val found = onThisDay(cards, listOf(entry(1, "2025-06-10"), entry(2, "2026-06-10")), day("2026-06-10"))
        assertEquals(listOf(2L, 1L), found.cards.map { it.id })
        assertEquals(listOf(1L), found.entries.map { it.id })
        assertEquals(1, onThisDay(listOf(card(1, "2024-02-29")), emptyList(), day("2025-02-28")).cards.size)
        assertTrue(onThisDay(listOf(card(1, "2024-02-29")), emptyList(), day("2028-02-28")).isEmpty)
    }

    @Test
    fun `the widget prefers today, then this date, then the coming week, then the past`() {
        val today = day("2026-06-10")
        val past = card(1, "2010-01-01")
        val soon = card(2, "2026-06-15")
        val thisDate = card(3, "2020-06-10")
        val now = card(4, "2026-06-10")
        assertEquals(4L, memoryOfTheDay(listOf(past, soon, thisDate, now), today)?.id)
        assertEquals(3L, memoryOfTheDay(listOf(past, soon, thisDate), today)?.id)
        assertEquals(2L, memoryOfTheDay(listOf(past, soon), today)?.id)
        assertEquals(1L, memoryOfTheDay(listOf(past, card(5, "2027-06-10")), today)?.id)
        assertNull(memoryOfTheDay(emptyList(), today))
        val birthday = card(6, "1990-06-10").copy(repeatsYearly = true)
        assertEquals(36, memoryOfTheDay(listOf(past, birthday), today)?.occurrence)
    }

    @Test
    fun `the year in review picks the biggest cards and shares out the photos`() {
        val cards = (1L..10L).map { card(it, "2026-01-0${it.coerceAtMost(9)}", importance = if (it > 5) 4 else 1) } +
            card(11, "2025-05-05", importance = 5) +
            card(12, "2026-07-01", importance = 5).copy(images = (1..20).map { "big$it" }, people = listOf("asha")) +
            card(13, "2026-08-01", importance = 3).copy(images = listOf("small"), people = listOf("asha", "ben"))
        val people = listOf(Person("ben", "Ben"), Person("asha", "Asha"), Person("zoe", "Zoe"))
        val entries = listOf(entry(1, "2026-03-01", Mood.Good), entry(2, "2026-03-01"), entry(3, "2025-03-01", Mood.Low))
        val review = buildYearReview(2026, cards, entries, people)
        assertEquals(12, review.cardCount)
        assertEquals(8, review.top.size)
        assertEquals(review.top.sortedBy { it.firstDay }, review.top)
        assertTrue(review.top.any { it.id == 12L } && review.top.none { it.id == 11L })
        assertEquals(listOf("big1", "small", "big2"), review.photos.take(3))
        assertEquals(12, review.photos.size)
        assertEquals(21, review.photoCount)
        assertEquals(1, review.journalDays)
        assertEquals(mapOf(Mood.Good to 1), review.moods)
        assertEquals(listOf("Asha" to 2, "Ben" to 1), review.people.map { it.first.name to it.second })
        assertTrue(buildYearReview(1999, cards, entries, people).isEmpty)
        assertEquals(listOf(2026, 2025), yearsWithContent(cards + card(20, "2030-01-01"), entries, day("2026-12-29")))
    }

    @Test
    fun `blocks move to a new page when they no longer fit`() {
        assertEquals(listOf(0..1, 2..2, 3..4), pageBreaks(listOf(50, 50, 200, 40, 60), 100))
        assertTrue(pageBreaks(emptyList(), 100).isEmpty())
    }

    @Test
    fun `the trash counts down 30 days`() {
        val dayMillis = 86_400_000L
        val now = 100 * dayMillis
        assertEquals(30, daysLeft(now, now))
        assertEquals(1, daysLeft(now - 29 * dayMillis, now))
        assertEquals(0, daysLeft(now - 30 * dayMillis, now))
        assertEquals(70 * dayMillis, trashCutoff(now))
    }
}
