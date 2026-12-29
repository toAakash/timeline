package io.github.toaakash.timeline.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardScaleTest {
    @Test
    fun `most important card is 40 percent smaller than the original`() {
        assertEquals(0.6f, cardScale(5), 0.0001f)
    }

    @Test
    fun `cards grow with importance`() {
        val scales = (1..5).map { cardScale(it) }
        assertEquals(scales.sorted(), scales)
        assertTrue(scales.distinct().size == 5)
    }

    @Test
    fun `out of range importance is clamped`() {
        assertEquals(cardScale(1), cardScale(-3), 0.0001f)
        assertEquals(cardScale(5), cardScale(9), 0.0001f)
    }
}
