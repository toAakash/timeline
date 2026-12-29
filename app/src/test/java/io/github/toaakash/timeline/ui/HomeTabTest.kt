package io.github.toaakash.timeline.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeTabTest {
    @Test
    fun `app opens on Zoomable Timeline, and Memories comes last`() {
        assertEquals(listOf(HomeTab.ZoomableTimeline, HomeTab.Journal, HomeTab.Search, HomeTab.Memories), HomeTab.entries)
        assertEquals(HomeTab.ZoomableTimeline, HomeTab.Start)
    }
}
