package io.github.toaakash.timeline.data

import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.DatePoint
import io.github.toaakash.timeline.timeline.DatePrecision
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardImagesTest {
    private fun card(images: List<String>) = Card(
        timelineId = "t",
        title = "Trip",
        start = DatePoint(LocalDate.of(2024, 5, 1), DatePrecision.Day),
        images = images,
    )

    @Test
    fun `images keep their order through the database mapping`() {
        val original = card(listOf("b.jpg", "a.jpg", "c.jpg"))
        assertEquals(original.images, original.toEntity().toDomain().images)
    }

    @Test
    fun `a card without images maps to an empty list`() {
        assertEquals(emptyList<String>(), card(emptyList()).toEntity().toDomain().images)
    }

    @Test
    fun `the first image is the preview`() {
        assertEquals("b.jpg", card(listOf("b.jpg", "a.jpg")).previewImage)
        assertNull(card(emptyList()).previewImage)
    }

    @Test
    fun `sample size keeps the decoded image at least as big as the target`() {
        assertEquals(1, sampleSizeFor(longestEdge = 1000, targetEdge = 1600))
        assertEquals(2, sampleSizeFor(longestEdge = 4000, targetEdge = 1600))
        assertEquals(4, sampleSizeFor(longestEdge = 6400, targetEdge = 1600))
    }
}
