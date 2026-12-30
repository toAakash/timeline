package io.github.toaakash.timeline.timeline

import io.github.toaakash.timeline.ui.INK_STRENGTH
import io.github.toaakash.timeline.ui.MUTED_STRENGTH
import io.github.toaakash.timeline.ui.tint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Clear glass stays readable over any photo (F134, N20). */
class ClearGlassTest {
    private fun argb(hex: Int) = 0xFF000000.toInt() or hex

    private fun PhotoTint.texts() = listOf(
        inkFor(panel, light, INK_STRENGTH),
        inkFor(panel, light, MUTED_STRENGTH),
        accent,
    )

    /** What the eye sees behind the text: the photo, the fog on it, the tint, and the shine at its strongest. */
    private fun seen(tint: PhotoTint, alpha: Float, behind: Int, haze: Float): Int {
        val glass = composite(tint.panel, alpha, composite(argb(0xFFFFFF), haze, behind))
        return if (tint.light) glass else composite(argb(0xFFFFFF), GLASS_SHINE * (1 - alpha), glass)
    }

    @Test
    fun `text reads on clear glass over any colour, with and without fog`() {
        PresetBackground.entries.map { it.tint }.forEach { tint ->
            for (r in 0..255 step 51) for (g in 0..255 step 51) for (b in 0..255 step 51) for (haze in listOf(0f, 0.4f)) {
                val behind = argb((r shl 16) or (g shl 8) or b)
                val alpha = clearAlpha(tint.panel, tint.light, behind, tint.texts(), haze)
                tint.texts().forEach { text ->
                    val found = contrast(text, seen(tint, alpha, behind, haze))
                    assertTrue("%08X over %08X is $found at $alpha".format(text, behind), found >= MIN_TEXT_CONTRAST)
                }
            }
        }
    }

    @Test
    fun `glass is clearest where the photo already suits the text`() {
        val night = PresetBackground.Night.tint
        assertEquals(CLEAR_DARK_ALPHA, clearAlpha(night.panel, false, argb(0x05070F), night.texts()), 0.0001f)
        assertTrue(clearAlpha(night.panel, false, argb(0xFFFFFF), night.texts()) > 0.5f)
        val day = PresetBackground.Photo2.tint
        assertEquals(CLEAR_LIGHT_ALPHA, clearAlpha(day.panel, true, argb(0xFFFFFF), day.texts()), 0.0001f)
        assertTrue(clearAlpha(day.panel, true, argb(0x000000), day.texts()) > 0.5f)
    }

    @Test
    fun `the tone finds the brightest and darkest colour behind an area`() {
        val black = argb(0x000000)
        val grey = argb(0x808080)
        val white = argb(0xFFFFFF)
        val tone = BackdropTone(2, 2, intArrayOf(black, grey, grey, white))
        assertEquals(white, tone.extreme(0f, 0f, 1f, 1f, brightest = true))
        assertEquals(black, tone.extreme(0f, 0f, 1f, 1f, brightest = false))
        assertEquals(grey, tone.extreme(0f, 0f, 0.9f, 0.4f, brightest = true))
        // An area that is partly off the screen counts what is on it.
        assertEquals(black, tone.extreme(-1f, -1f, 0.1f, 0.1f, brightest = true))
        assertEquals(white, tone.extreme(0.8f, 0.8f, 3f, 3f, brightest = false))
    }

    @Test
    fun `a card's colour as text stands out as well as other details`() {
        listOf(PresetBackground.Night.tint, PresetBackground.Photo2.tint).forEach { tint ->
            val ink = inkFor(tint.panel, tint.light, INK_STRENGTH)
            val muted = inkFor(tint.panel, tint.light, MUTED_STRENGTH)
            listOf(0xEF9A9A, 0xC62828, 0x90CAF9, 0x1565C0, 0x808080).forEach {
                val found = relativeLuminance(accentText(argb(it), ink, muted, tint.light))
                assertTrue(if (tint.light) found <= relativeLuminance(muted) else found >= relativeLuminance(muted))
            }
        }
    }
}
