package io.github.toaakash.timeline.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeTabTest {
    @Test
    fun `app opens on Zoomable Timeline, followed by Memories`() {
        assertEquals(listOf(HomeTab.ZoomableTimeline, HomeTab.Memories), HomeTab.entries)
        assertEquals(HomeTab.ZoomableTimeline, HomeTab.Start)
    }
}
