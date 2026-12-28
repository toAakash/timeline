package io.github.toaakash.timeline.data

import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardColor
import io.github.toaakash.timeline.timeline.CardType
import io.github.toaakash.timeline.timeline.DatePoint
import io.github.toaakash.timeline.timeline.DatePrecision
import io.github.toaakash.timeline.timeline.Timeline
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TimelineBundleTest {

    private val timeline = Timeline("t1", "My life", LocalDate.of(1990, 5, 20), position = 2)

    private val point = Card(
        id = 7,
        timelineId = "t1",
        title = "A thought",
        start = DatePoint(LocalDate.of(2020, 6, 1), DatePrecision.Day),
        type = CardType.Thought,
        importance = 1,
        notes = "note",
        color = CardColor.Pink,
        tags = listOf("x", "y"),
        emoji = "\uD83D\uDCA1",
        time = LocalTime.of(8, 15),
        createdAt = 1_700_000_000_000L,
    )

    private val range = Card(
        id = 8,
        timelineId = "t1",
        title = "A phase",
        start = DatePoint(LocalDate.of(2010, 1, 1), DatePrecision.Year),
        end = DatePoint(LocalDate.of(2015, 6, 1), DatePrecision.Month),
        type = CardType.Phase,
        importance = 4,
        color = CardColor.Teal,
    )

    @Test
    fun `a bundle round-trips losslessly`() {
        val json = TimelineBundle.encode(listOf(timeline), mapOf("t1" to listOf(point, range)), exportedAt = 123L)

        val file = TimelineBundle.decode(json)

        assertEquals(TimelineBundle.FORMAT, file.format)
        assertEquals(TimelineBundle.VERSION, file.version)
        assertEquals(123L, file.exportedAt)
        assertEquals(1, file.timelines.size)
        val bundleTimeline = file.timelines.single()
        assertEquals("t1", bundleTimeline.id)
        assertEquals("My life", bundleTimeline.name)
        assertEquals(LocalDate.of(1990, 5, 20).toEpochDay(), bundleTimeline.startEpochDay)
        assertEquals(2, bundleTimeline.position)
        // Card ids are not part of the format, but every other field is preserved.
        assertEquals(listOf(point.toBundle(), range.toBundle()), bundleTimeline.cards)
        assertEquals(point.copy(id = 0), bundleTimeline.cards[0].toCard("t1"))
        assertEquals(range.copy(id = 0), bundleTimeline.cards[1].toCard("t1"))
    }

    @Test
    fun `preview summarises names, count and date range`() {
        val json = TimelineBundle.encode(listOf(timeline), mapOf("t1" to listOf(point, range)), exportedAt = 0L)

        val preview = TimelineBundle.preview(TimelineBundle.decode(json))

        assertEquals(listOf("My life"), preview.timelineNames)
        assertEquals(2, preview.cardCount)
        assertEquals(LocalDate.of(2010, 1, 1), preview.earliest)
        assertEquals(LocalDate.of(2020, 6, 1), preview.latest)
    }

    @Test
    fun `malformed json is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { TimelineBundle.decode("not json at all") }
    }

    @Test
    fun `json that is not a timeline bundle is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            TimelineBundle.decode("""{"format":"something-else","version":1,"timelines":[]}""")
        }
    }

    @Test
    fun `a bundle from a newer version is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            TimelineBundle.decode("""{"format":"timeline-bundle","version":999,"timelines":[]}""")
        }
    }
}
