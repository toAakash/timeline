package io.github.toaakash.timeline.data

import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardColor
import io.github.toaakash.timeline.timeline.CardType
import io.github.toaakash.timeline.timeline.DatePoint
import io.github.toaakash.timeline.timeline.DatePrecision
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MappersTest {

    @Test
    fun `a full range card survives the trip through the entity`() {
        val card = Card(
            id = 5L,
            timelineId = "t",
            title = "Trip to Goa",
            start = DatePoint(LocalDate.of(2021, 3, 15), DatePrecision.Week),
            end = DatePoint(LocalDate.of(2022, 1, 1), DatePrecision.Year),
            type = CardType.Phase,
            importance = 4,
            notes = "a long weekend",
            color = CardColor.Teal,
            tags = listOf("holiday", "beach"),
            emoji = "\uD83C\uDFD6\uFE0F",
            time = LocalTime.of(9, 30),
            createdAt = 1_700_000_000_000L,
        )

        assertEquals(card, card.toEntity().toDomain())
    }

    @Test
    fun `a bare point card round-trips with null fields intact`() {
        val card = Card(
            id = 1L,
            timelineId = "t",
            title = "A thought",
            start = DatePoint(LocalDate.of(2020, 6, 1), DatePrecision.Day),
        )

        val restored = card.toEntity().toDomain()

        assertEquals(card, restored)
        assertNull(restored.end)
        assertNull(restored.notes)
        assertNull(restored.emoji)
        assertNull(restored.time)
        assertEquals(emptyList<String>(), restored.tags)
    }
}
