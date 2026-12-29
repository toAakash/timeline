package io.github.toaakash.timeline.timeline

import org.junit.Assert.assertEquals
import org.junit.Test

class TimelineBackgroundTest {
    @Test
    fun `every background survives being saved and loaded`() {
        val all = listOf(TimelineBackground.Default, TimelineBackground.Custom("bg-1.jpg")) +
            PresetBackground.entries.map { TimelineBackground.Preset(it) }
        all.forEach { assertEquals(it, parseBackground(it.encode())) }
    }

    @Test
    fun `unknown or missing values fall back to the default background`() {
        assertEquals(TimelineBackground.Default, parseBackground(null))
        assertEquals(TimelineBackground.Default, parseBackground("preset:gone"))
        assertEquals(TimelineBackground.Default, parseBackground("custom:"))
        assertEquals(TimelineBackground.Default, parseBackground("nonsense"))
    }

    @Test
    fun `preset ids are unique`() {
        assertEquals(PresetBackground.entries.size, PresetBackground.entries.map { it.id }.toSet().size)
    }
}
