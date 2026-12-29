package io.github.toaakash.timeline.timeline

import io.github.toaakash.timeline.ui.INK_STRENGTH
import io.github.toaakash.timeline.ui.MUTED_STRENGTH
import io.github.toaakash.timeline.ui.tint
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoTintTest {
    private fun argb(hex: Int) = 0xFF000000.toInt() or hex

    /** Every colour that carries text must read on the panel, whatever is behind the glass (N20). */
    private fun assertReadable(name: String, tint: PhotoTint) {
        val texts = mapOf(
            "text" to inkFor(tint.panel, tint.light, INK_STRENGTH),
            "details" to inkFor(tint.panel, tint.light, MUTED_STRENGTH),
            "accent" to tint.accent,
        )
        texts.forEach { (role, color) ->
            val found = worstContrast(color, tint.panel, tint.light)
            assertTrue("$name $role is $found", found >= MIN_TEXT_CONTRAST)
        }
        val onAccent = contrast(readableOn(tint.accent), tint.accent)
        assertTrue("$name button text is $onAccent", onAccent >= MIN_TEXT_CONTRAST)
    }

    @Test
    fun `contrast matches the published extremes`() {
        assertEquals(21.0, contrast(argb(0xFFFFFF), argb(0x000000)), 0.01)
        assertEquals(1.0, contrast(argb(0x336699), argb(0x336699)), 0.0001)
        assertEquals(4.54, contrast(argb(0x767676), argb(0xFFFFFF)), 0.01)
    }

    @Test
    fun `text is readable on every bundled picture`() {
        PresetBackground.entries.forEach { assertReadable(it.name, it.tint) }
    }

    @Test
    fun `text is readable on photos of any single colour`() {
        for (r in 0..255 step 51) for (g in 0..255 step 51) for (b in 0..255 step 51) {
            val color = argb((r shl 16) or (g shl 8) or b)
            assertReadable("%06X".format(color and 0xFFFFFF), tintOf(IntArray(64) { color }))
        }
    }

    @Test
    fun `text is readable on mixed photos`() {
        val random = Random(1)
        repeat(300) { n ->
            val palette = IntArray(1 + random.nextInt(5)) { argb(random.nextInt(0x1000000)) }
            assertReadable("mix $n", tintOf(IntArray(200) { palette[random.nextInt(palette.size)] }))
        }
    }

    @Test
    fun `a dark photo gets dark panels and a bright one gets light panels`() {
        assertFalse(tintOf(IntArray(50) { argb(0x0A1A3A) }).light)
        assertTrue(tintOf(IntArray(50) { argb(0xCFE8FF) }).light)
    }

    @Test
    fun `the panel follows the photo's main colour`() {
        val sea = tintOf(IntArray(100) { if (it < 90) argb(0x063A78) else argb(0xF2C230) }).panel
        assertTrue((sea and 0xFF) > (sea shr 16 and 0xFF))
        val forest = tintOf(IntArray(100) { argb(0x1D5A24) }).panel
        assertTrue((forest shr 8 and 0xFF) > (forest and 0xFF))
    }

    @Test
    fun `an empty photo still has usable colours`() = assertReadable("empty", tintOf(IntArray(0)))
}
