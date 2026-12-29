package io.github.toaakash.timeline.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.toaakash.timeline.timeline.WeatherLevels
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Weather moving over the photo and behind the cards (F63, F64). It adds no scenery and has no
 * meaning for a screen reader, so it carries no semantics (N22).
 */
@Composable
fun WeatherLayer(motion: WeatherMotion, light: Boolean, modifier: Modifier = Modifier) {
    val painter = remember { WeatherPainter() }
    Canvas(modifier.clipToBounds()) {
        if (motion.running) with(painter) { paint(motion.seconds, motion.levels, light) }
    }
}

/** Seconds between lightning flashes at full strength, so there is never more than one a second (N21). */
internal const val LIGHTNING_PERIOD = 6f
private const val FLASH_SECONDS = 0.55f

/** How bright the flash is at [seconds]: it starts bright and fades once, without flickering. */
internal fun flashAt(seconds: Float): Float {
    val since = seconds.mod(LIGHTNING_PERIOD)
    // The first flash comes after a pause, not the moment that a storm starts.
    val into = since - LIGHTNING_PERIOD / 2
    return if (into in 0f..FLASH_SECONDS) 1f - into / FLASH_SECONDS else 0f
}

private class Particle(val a: Float, val b: Float, val c: Float, val d: Float)

private val particles: List<Particle> = Random(7).let { random ->
    List(130) { Particle(random.nextFloat(), random.nextFloat(), random.nextFloat(), random.nextFloat()) }
}

private val petalColors = listOf(Color(0xFFF58FB8), Color(0xFFFFC4DA), Color(0xFFFF9FC4))
private val leafColors = listOf(Color(0xFFFFB347), Color(0xFFE8642C), Color(0xFFC93F1F), Color(0xFFF6D25C))
private val sunColor = Color(0xFFFFECB0)

private class WeatherPainter {
    private val path = Path()
    private val cloud: ImageBitmap by lazy(::softCloud)
    private var sunBrush: Brush? = null
    private var sunBrushSize = Size.Zero

    fun DrawScope.paint(t: Float, levels: WeatherLevels, light: Boolean) {
        val u = density
        if (levels.sun > 0.02f) sun(t, levels.sun, light, u)
        if (levels.clouds > 0.02f) clouds(t, levels, u)
        if (levels.fog > 0.02f) fog(t, levels, light, u)
        if (levels.dust > 0.02f) dust(t, levels, light, u)
        if (levels.rain > 0.02f) rain(t, levels, light, u)
        if (levels.snow > 0.02f) snow(t, levels, light, u)
        if (levels.petals > 0.02f) flakes(t, levels.petals, levels.wind, 60, 0, petalColors, 7f * u, 6.5f * u, 1f, u)
        if (levels.leaves > 0.02f) flakes(t, levels.leaves, levels.wind, 46, 50, leafColors, 8.5f * u, 9f * u, 1.35f, u)
        if (levels.wind > 0.1f) wind(t, levels.wind, light, u)
        if (levels.lightning > 0.1f) lightning(t, levels.lightning, u)
    }

    private fun DrawScope.sun(t: Float, level: Float, light: Boolean, u: Float) {
        val origin = Offset(size.width + 30 * u, -30 * u)
        val reach = size.height * 0.95f
        if (sunBrush == null || sunBrushSize != size) {
            sunBrush = Brush.radialGradient(listOf(sunColor, sunColor.copy(alpha = 0f)), origin, reach)
            sunBrushSize = size
        }
        val brush = sunBrush ?: return
        val strength = min(1.2f, level) * (if (light) 1f else 0.62f)
        for (i in 0 until 9) {
            val angle = 1.75f + i * 0.17f + sin(t * 0.18f + i * 1.9f) * 0.06f
            val breath = 0.75f + 0.25f * sin(t * 0.4f + i * 2.1f)
            // Layered wedges, from narrow to wide, give each ray a soft edge.
            for (j in 0 until 4) {
                val spread = (0.014f + j * 0.018f) * breath
                path.rewind()
                path.moveTo(origin.x, origin.y)
                path.lineTo(origin.x + cos(angle - spread) * reach, origin.y + sin(angle - spread) * reach)
                path.lineTo(origin.x + cos(angle + spread) * reach, origin.y + sin(angle + spread) * reach)
                path.close()
                drawPath(path, brush, alpha = ((if (light) 0.17f else 0.13f) * strength).coerceIn(0f, 1f))
            }
        }
        for (i in 0 until 34) {
            val p = particles[i + 60]
            val x = p.a * size.width + sin(t * 0.4f + i) * 22 * u
            val y = (p.b * size.height - t * (7 + p.c * 9) * u).mod(size.height)
            val glint = sin(t * (0.8f + p.d) + i)
            drawCircle(
                sunColor,
                radius = (1.2f + p.d * 2.2f) * u,
                center = Offset(x, y),
                alpha = min(1f, level) * (0.25f + 0.6f * glint * glint),
            )
        }
    }

    private fun DrawScope.clouds(t: Float, levels: WeatherLevels, u: Float) {
        val lap = size.width * 2
        for (i in 0 until 6) {
            val p = particles[i + 20]
            val scale = 0.8f + p.a * 0.7f
            val x = (p.b * lap + t * (9 + p.c * 12) * (1 + levels.wind * 3) * u).mod(lap) - 340 * u
            puff(x, size.height * (0.06f + i * 0.075f), 260 * scale * u, 140 * scale * u, min(1f, levels.clouds) * 0.4f)
        }
    }

    private fun DrawScope.fog(t: Float, levels: WeatherLevels, light: Boolean, u: Float) {
        val lap = size.width + 460 * u
        val strength = min(1f, levels.fog) * if (light) 0.62f else 0.4f
        for (i in 0 until FOG_BANKS) {
            val p = particles[i + 60]
            // Spread evenly along the way, so that some fog is always in view.
            val x = ((i * 0.38f + p.a * 0.2f) * lap + t * (14 + p.b * 16) * (1 + levels.wind) * u).mod(lap) - 450 * u
            puff(x, size.height * (0.12f + i * 0.08f), 460 * u, 190 * u, strength)
        }
    }

    private fun DrawScope.puff(x: Float, y: Float, width: Float, height: Float, alpha: Float) = drawImage(
        image = cloud,
        dstOffset = IntOffset(x.roundToInt(), y.roundToInt()),
        dstSize = IntSize(width.roundToInt(), height.roundToInt()),
        alpha = alpha,
    )

    private fun DrawScope.dust(t: Float, levels: WeatherLevels, light: Boolean, u: Float) {
        val color = if (light) Color(0xFF8A4F18) else Color(0xFFECC892)
        val lap = size.width + 60 * u
        for (i in 0 until (60 * min(1f, levels.dust + 0.3f)).toInt()) {
            val p = particles[i]
            val x = (p.a * lap + t * (18 + p.c * 40) * (1 + levels.wind * 5) * u).mod(lap) - 30 * u
            val y = p.b * size.height + sin(t * 0.9f + i) * 14 * u
            drawCircle(color, (1.2f + p.d * 2f) * u, Offset(x, y), alpha = (0.4f + p.d * 0.4f) * min(1f, levels.dust))
        }
    }

    private fun DrawScope.rain(t: Float, levels: WeatherLevels, light: Boolean, u: Float) {
        val color = if (light) Color(0xFF2E547C) else Color(0xFFD6ECF4)
        val slant = 0.1f + levels.wind * 0.28f
        val lap = size.height + 80 * u
        for (i in 0 until min(130, (95 * levels.rain).toInt())) {
            val p = particles[i]
            val y = (p.b * lap + t * (640 + p.c * 460) * u).mod(lap) - 40 * u
            val x = p.a * (size.width + lap * slant) - y * slant
            val length = (14 + p.d * 16) * u
            drawLine(
                color,
                Offset(x, y),
                Offset(x - length * slant, y + length),
                strokeWidth = (1.3f + p.c * 1.1f) * u,
                alpha = (0.38f + p.d * 0.42f) * min(1f, levels.rain + 0.2f),
            )
        }
    }

    private fun DrawScope.snow(t: Float, levels: WeatherLevels, light: Boolean, u: Float) {
        val lapX = size.width + 40 * u
        val lapY = size.height + 40 * u
        for (i in 0 until (130 * min(1f, levels.snow)).toInt()) {
            val p = particles[i]
            val y = (p.b * lapY + t * (26 + p.c * 48) * u).mod(lapY) - 20 * u
            val x = (p.a * lapX + (sin(t * (0.5f + p.d) + i) * 22 + t * levels.wind * 60) * u).mod(lapX) - 20 * u
            val radius = (1.4f + p.c * 2.8f) * u
            // White on a bright photo needs a cool rim to be seen.
            if (light) drawCircle(Color(0xFF5E86AD), radius + 0.9f * u, Offset(x, y), alpha = 0.35f)
            drawCircle(Color.White, radius, Offset(x, y), alpha = 0.65f + p.d * 0.35f)
        }
    }

    /** Petals and leaves: small shapes that turn as they fall. */
    private fun DrawScope.flakes(
        t: Float,
        level: Float,
        wind: Float,
        count: Int,
        first: Int,
        colors: List<Color>,
        width: Float,
        height: Float,
        speed: Float,
        u: Float,
    ) {
        val lapX = size.width + 60 * u
        val lapY = size.height + 60 * u
        path.rewind()
        path.moveTo(0f, -height)
        path.quadraticTo(width, -height * 0.2f, 0f, height)
        path.quadraticTo(-width, -height * 0.2f, 0f, -height)
        for (n in 0 until (count * min(1f, level + 0.1f)).toInt()) {
            val i = first + n
            val p = particles[i]
            val y = (p.b * lapY + t * (24 + p.c * 34) * speed * u).mod(lapY) - 30 * u
            val x = (p.a * lapX + (sin(t * (0.6f + p.d) + i) * 34 + t * (10 + wind * 110)) * u).mod(lapX) - 30 * u
            withTransform({
                translate(x, y)
                rotate((t * (0.6f + p.c) + i) * 180f / PI.toFloat(), Offset.Zero)
                scale(1f, 0.35f + 0.65f * abs(sin(t * (1 + p.d) + i)), Offset.Zero)
            }) {
                drawPath(path, colors[i % colors.size], alpha = min(1f, level * 1.4f))
            }
        }
    }

    private fun DrawScope.wind(t: Float, level: Float, light: Boolean, u: Float) {
        val color = if (light) Color(0xFF284668) else Color.White
        val stroke = Stroke(2f * u, cap = StrokeCap.Round)
        val lap = size.width + 410 * u
        for (i in 0 until 12) {
            val p = particles[i + 90]
            val w = (70 + p.a * 120) * u
            val x = (t * (190 + p.b * 200) * u + p.d * lap).mod(lap) - 260 * u
            val y = size.height * (0.12f + p.c * 0.7f)
            path.rewind()
            path.moveTo(x, y)
            path.cubicTo(x + w * 0.4f, y - 9 * u, x + w * 0.7f, y + 9 * u, x + w, y - 2 * u)
            if (i % 3 == 0) {
                val r = 8 * u
                path.arcTo(Rect(x + w - r, y - 2 * u - 2 * r, x + w + r, y - 2 * u), 90f, -220f, false)
            }
            drawPath(path, color, alpha = 0.6f * min(1f, level + 0.2f), style = stroke)
        }
    }

    private fun DrawScope.lightning(t: Float, level: Float, u: Float) {
        val flash = flashAt(t) * min(1f, level + 0.2f)
        if (flash <= 0f) return
        drawRect(Color(0xFFE1EEFF), alpha = 0.22f * flash)
        val n = floor(t / LIGHTNING_PERIOD).toInt()
        var x = size.width * (0.15f + (n * 0.37f).mod(0.7f))
        var y = size.height * 0.08f
        path.rewind()
        path.moveTo(x, y)
        for (i in 0 until 9) {
            x += (particles[(n * 9 + i).mod(particles.size)].a - 0.5f) * 54 * u
            y += 36 * u
            path.lineTo(x, y)
        }
        drawPath(path, Color.White, alpha = flash, style = Stroke(2.6f * u, join = StrokeJoin.Round))
    }
}

/** One soft white cloud, drawn once and reused at every size. */
private fun softCloud(): ImageBitmap {
    val bitmap = ImageBitmap(CLOUD_WIDTH, CLOUD_HEIGHT)
    val canvas = Canvas(bitmap)
    val paint = Paint()
    val puffs = listOf(
        Triple(45f, 67f, 35f), Triple(80f, 50f, 42f), Triple(120f, 46f, 42f), Triple(155f, 59f, 40f),
        Triple(185f, 72f, 29f), Triple(110f, 68f, 48f), Triple(65f, 77f, 30f),
    )
    puffs.forEach { (x, y, r) ->
        paint.shader = RadialGradientShader(
            center = Offset(x, y),
            radius = r,
            colors = listOf(Color.White.copy(alpha = 0.62f), Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0f)),
            colorStops = listOf(0f, 0.6f, 1f),
        )
        canvas.drawCircle(Offset(x, y), r, paint)
    }
    return bitmap
}

private const val FOG_BANKS = 10
private const val CLOUD_WIDTH = 220
private const val CLOUD_HEIGHT = 120

/** Snow settling on the top edge of a card, and rain splashing on it (F67). [seed] varies the shape by card. */
fun Modifier.weatherOnEdge(motion: WeatherMotion, seed: Int, top: () -> Float): Modifier = drawWithContent {
    drawContent()
    if (!motion.running) return@drawWithContent
    val t = motion.seconds
    val snow = min(1f, motion.levels.snow)
    val rain = min(1f, motion.levels.rain)
    val u = density
    if (snow <= 0.05f && rain <= 0.1f) return@drawWithContent
    val edge = top()
    if (snow > 0.05f) {
        val inset = min(6 * u, size.width / 8)
        val lumps = 5
        val step = (size.width - inset * 2) / lumps
        val cap = Path()
        cap.moveTo(inset, edge + 2.5f * u)
        for (i in 0 until lumps) {
            val rise = (3 + 3 * particles[(i + seed * 3).mod(particles.size)].a) * u * snow
            val x = inset + i * step
            cap.quadraticTo(x + step / 2, edge - rise * 1.6f, x + step, edge + if (i == lumps - 1) 2.5f * u else 0f)
        }
        cap.close()
        drawPath(cap, Color.White, alpha = snow)
    }
    if (rain > 0.1f) {
        for (i in 0 until 5) {
            val p = particles[(i * 3 + seed).mod(particles.size)]
            val beat = t * (1.6f + p.c) + p.d
            val phase = beat.mod(1f)
            val x = (p.a + floor(beat) * 0.37f).mod(1f) * (size.width - 12 * u) + 6 * u
            val alpha = rain * (1 - phase) * 0.9f
            val out = (2 + phase * 5) * u
            val up = edge - (1 + phase * 6) * u
            drawLine(Color(0xFFE1F5FA), Offset(x - out, up), Offset(x - u, edge), 1.2f * u, alpha = alpha)
            drawLine(Color(0xFFE1F5FA), Offset(x + out, up), Offset(x + u, edge), 1.2f * u, alpha = alpha)
        }
    }
}
