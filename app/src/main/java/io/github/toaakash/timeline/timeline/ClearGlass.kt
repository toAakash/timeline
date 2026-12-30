package io.github.toaakash.timeline.timeline

import kotlin.math.floor

/** The clearest that a pane of glass gets, for a dark and a light photo (F134). */
const val CLEAR_DARK_ALPHA = 0.17f
const val CLEAR_LIGHT_ALPHA = 0.24f

/** The white that the shine on the glass can add behind text, so that readability allows for it. */
const val GLASS_SHINE = 0.12f

private const val ALPHA_STEP = 0.03f
private const val WHITE = 0xFFFFFFFF.toInt()

/**
 * The colours behind the glass, as a coarse picture of the whole screen with [columns] x [rows] opaque
 * [pixels]. It answers what the brightest or darkest colour behind a card is.
 */
class BackdropTone(private val columns: Int, private val rows: Int, private val pixels: IntArray) {
    init {
        require(columns > 0 && rows > 0 && pixels.size == columns * rows)
    }

    private val brightness = FloatArray(pixels.size) { relativeLuminance(pixels[it]).toFloat() }

    /** The [brightest] or darkest colour in an area, whose edges run from 0 to 1 across the screen. */
    fun extreme(left: Float, top: Float, right: Float, bottom: Float, brightest: Boolean): Int {
        fun cell(at: Float, count: Int) = floor(at * count).toInt().coerceIn(0, count - 1)
        var found = -1
        for (y in cell(top, rows)..cell(bottom, rows)) {
            for (x in cell(left, columns)..cell(right, columns)) {
                val at = y * columns + x
                if (found < 0 || (if (brightest) brightness[at] > brightness[found] else brightness[at] < brightness[found])) {
                    found = at
                }
            }
        }
        return pixels[maxOf(found, 0)]
    }
}

/**
 * How solid a [panel] has to be for all [texts] to read over [behind], from almost clear to solid
 * (N20). [light] says whether the panel is light, with dark text. [haze] is how much white fog or cloud
 * may drift behind it.
 */
fun clearAlpha(panel: Int, light: Boolean, behind: Int, texts: List<Int>, haze: Float = 0f): Float {
    // White can only hurt light text. Under dark text it helps, so it isn't counted on.
    val base = if (light) behind else composite(WHITE, haze, behind)
    val shine = if (light) 0f else GLASS_SHINE
    var alpha = if (light) CLEAR_LIGHT_ALPHA else CLEAR_DARK_ALPHA
    while (alpha < 1f) {
        val seen = composite(WHITE, shine * (1 - alpha), composite(panel, alpha, base))
        if (texts.all { contrast(it, seen) >= MIN_TEXT_CONTRAST }) return alpha
        alpha += ALPHA_STEP
    }
    return 1f
}

/** [accent] moved towards [ink] until it stands out from a panel at least as well as [muted] text does. */
fun accentText(accent: Int, ink: Int, muted: Int, light: Boolean): Int {
    val goal = relativeLuminance(muted)
    var amount = 0f
    while (amount < 1f) {
        val color = composite(ink, amount, accent)
        val found = relativeLuminance(color)
        if (if (light) found <= goal else found >= goal) return color
        amount += 0.05f
    }
    return ink
}
