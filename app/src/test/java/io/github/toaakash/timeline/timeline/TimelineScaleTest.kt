package io.github.toaakash.timeline.timeline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineScaleTest {
    private val densities = listOf(1f, 1.5f, 2f, 2.625f, 3f, 4f)

    @Test
    fun `each button on the zoom bar lands in its own view on every screen`() {
        densities.forEach { density ->
            ZoomView.entries.forEach { view ->
                assertEquals("$view at $density", view, TimelineScale.viewAt(TimelineScale.pixelsPerDay(view, density), density))
            }
        }
    }

    @Test
    fun `every view is within the zoom limits, so pinching reaches Day too`() {
        densities.forEach { density ->
            ZoomView.entries.forEach { view ->
                val scale = TimelineScale.pixelsPerDay(view, density)
                assertEquals(scale, TimelineScale.clamp(scale, density), 0f)
            }
            assertTrue(TimelineScale.viewAt(TimelineScale.clamp(1e9f, density), density) == ZoomView.Day)
        }
    }
}
