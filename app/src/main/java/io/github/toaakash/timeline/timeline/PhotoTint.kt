package io.github.toaakash.timeline.timeline

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * The two colours that the timeline takes from a photo (F55), as opaque ARGB: [panel] behind text
 * and [accent] for buttons. [light] says whether the panel is light, with dark text on it.
 */
data class PhotoTint(val light: Boolean, val panel: Int, val accent: Int)

/** An uploaded background photo with its colours (F51, F56). */
data class BackgroundPhoto(val file: String, val addedAt: Long, val tint: PhotoTint)

/** The least contrast between text and its panel (N20). */
const val MIN_TEXT_CONTRAST = 4.5

/** How solid a panel is over the photo. The rest of the photo shows through. */
const val DARK_PANEL_ALPHA = 0.86f
const val LIGHT_PANEL_ALPHA = 0.91f

private const val WHITE = 0xFFFFFFFF.toInt()
private const val BLACK = 0xFF000000.toInt()

private fun red(c: Int) = c shr 16 and 0xFF
private fun green(c: Int) = c shr 8 and 0xFF
private fun blue(c: Int) = c and 0xFF
private fun rgb(r: Int, g: Int, b: Int) = BLACK or (r shl 16) or (g shl 8) or b

/** WCAG relative luminance of an opaque colour. */
fun relativeLuminance(color: Int): Double {
    fun channel(v: Int): Double {
        val s = v / 255.0
        return if (s <= 0.04045) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel(red(color)) + 0.7152 * channel(green(color)) + 0.0722 * channel(blue(color))
}

/** WCAG contrast between two opaque colours, from 1 to 21. */
fun contrast(a: Int, b: Int): Double {
    val la = relativeLuminance(a)
    val lb = relativeLuminance(b)
    return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
}

/** [top] drawn at [alpha] over an opaque [bottom]. */
fun composite(top: Int, alpha: Float, bottom: Int): Int {
    fun mix(t: Int, b: Int) = (t * alpha + b * (1 - alpha)).roundToInt()
    return rgb(mix(red(top), red(bottom)), mix(green(top), green(bottom)), mix(blue(top), blue(bottom)))
}

/**
 * The lowest contrast [text] can have on this see-through panel, whatever photo or effect is behind
 * it. Pure white and pure black are the two extremes that can show through.
 */
fun worstContrast(text: Int, panel: Int, light: Boolean): Double {
    val alpha = if (light) LIGHT_PANEL_ALPHA else DARK_PANEL_ALPHA
    return min(contrast(text, composite(panel, alpha, WHITE)), contrast(text, composite(panel, alpha, BLACK)))
}

/** Black or white, whichever reads better on [color]. */
fun readableOn(color: Int): Int = if (contrast(WHITE, color) >= contrast(BLACK, color)) WHITE else BLACK

/** Text in the tone of a panel: nearly white on a dark panel and nearly black on a light one. */
fun inkFor(panel: Int, light: Boolean, strength: Float): Int =
    composite(if (light) BLACK else WHITE, strength, panel)

/**
 * Works out a photo's colours from its [pixels] on the phone (F56). The panel takes the photo's most
 * common hue, and the accent its most vivid other hue. Both are then moved lighter or darker until
 * text meets [MIN_TEXT_CONTRAST] over any part of the photo (N20).
 */
fun tintOf(pixels: IntArray): PhotoTint {
    if (pixels.isEmpty()) return PhotoTint(light = false, panel = 0xFF1A2538.toInt(), accent = 0xFF8AD0E8.toInt())
    val light = pixels.sumOf { relativeLuminance(it) } / pixels.size > LIGHT_PHOTO_LUMINANCE

    val area = DoubleArray(HUE_BINS)
    val vivid = DoubleArray(HUE_BINS)
    val hsl = FloatArray(3)
    for (pixel in pixels) {
        toHsl(pixel, hsl)
        val bin = (hsl[0] / 360f * HUE_BINS).toInt().coerceIn(0, HUE_BINS - 1)
        // Near-black, near-white and grey pixels have no hue worth taking.
        val chroma = hsl[1] * (1 - abs(2 * hsl[2] - 1))
        area[bin] += chroma.toDouble()
        vivid[bin] += chroma.toDouble().pow(3)
    }
    val colourful = area.sum() / pixels.size > GREY_PHOTO_CHROMA
    val panelBin = area.indices.maxBy { area[it] }
    val panelHue = (panelBin + 0.5f) * 360f / HUE_BINS
    val accentBin = vivid.indices
        .filter { min(abs(it - panelBin), HUE_BINS - abs(it - panelBin)) >= HUE_BINS / 8 }
        .maxBy { vivid[it] }
    // A photo with only one hue gets a warm accent that stands apart from it.
    val accentHue = if (vivid[accentBin] > vivid[panelBin] * 0.02) (accentBin + 0.5f) * 360f / HUE_BINS else 42f

    val panel = when {
        light -> toRgb(panelHue, if (colourful) 0.55f else 0f, 0.97f)
        else -> toRgb(panelHue, if (colourful) 0.55f else 0.05f, 0.17f)
    }
    return PhotoTint(light, panel, readableAccent(accentHue, if (colourful) 0.9f else 0.6f, panel, light))
}

private fun readableAccent(hue: Float, saturation: Float, panel: Int, light: Boolean): Int {
    var lightness = if (light) 0.45f else 0.68f
    val step = if (light) -0.02f else 0.02f
    var accent = toRgb(hue, saturation, lightness)
    while (worstContrast(accent, panel, light) < MIN_TEXT_CONTRAST && lightness in 0.04f..0.96f) {
        lightness += step
        accent = toRgb(hue, saturation, lightness)
    }
    return accent
}

private const val HUE_BINS = 24
private const val LIGHT_PHOTO_LUMINANCE = 0.32
private const val GREY_PHOTO_CHROMA = 0.04

private fun toHsl(color: Int, out: FloatArray) {
    val r = red(color) / 255f
    val g = green(color) / 255f
    val b = blue(color) / 255f
    val hi = max(r, max(g, b))
    val lo = min(r, min(g, b))
    val d = hi - lo
    val l = (hi + lo) / 2
    out[0] = when {
        d == 0f -> 0f
        hi == r -> 60 * (((g - b) / d + 6) % 6)
        hi == g -> 60 * ((b - r) / d + 2)
        else -> 60 * ((r - g) / d + 4)
    }
    out[1] = if (d == 0f) 0f else d / (1 - abs(2 * l - 1))
    out[2] = l
}

private fun toRgb(hue: Float, saturation: Float, lightness: Float): Int {
    val c = (1 - abs(2 * lightness - 1)) * saturation
    val x = c * (1 - abs(hue / 60 % 2 - 1))
    val m = lightness - c / 2
    val (r, g, b) = when ((hue / 60).toInt() % 6) {
        0 -> Triple(c, x, 0f)
        1 -> Triple(x, c, 0f)
        2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c)
        4 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    fun channel(v: Float) = ((v + m) * 255).roundToInt().coerceIn(0, 255)
    return rgb(channel(r), channel(g), channel(b))
}
