package io.github.toaakash.timeline.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.github.toaakash.timeline.data.ImageStore
import io.github.toaakash.timeline.timeline.BackdropTone
import io.github.toaakash.timeline.timeline.TimelineBackground
import io.github.toaakash.timeline.timeline.WeatherLevels
import io.github.toaakash.timeline.timeline.accentText
import io.github.toaakash.timeline.timeline.clearAlpha
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * What is behind the clear glass on the timeline: the photo with the weather, as drawn, and a coarse
 * picture of the photo's colours to keep text readable by (F134, N20).
 */
@Stable
class Backdrop internal constructor(internal val layer: GraphicsLayer) {
    internal var place: LayoutCoordinates? = null
    internal var size by mutableStateOf(IntSize.Zero)
    internal var tone by mutableStateOf<BackdropTone?>(null)
    internal var haze by mutableFloatStateOf(0f)

    internal fun areaOf(glass: LayoutCoordinates): Rect {
        val mine = place?.takeIf { it.isAttached && glass.isAttached } ?: return Rect.Zero
        return mine.localBoundingBoxOf(glass, clipBounds = false)
    }

    /** How solid glass at [area] has to be, or null while the photo's colours aren't known yet. */
    internal fun alphaAt(area: Rect, panel: Int, light: Boolean, texts: List<Int>): Float? {
        val tone = tone ?: return null
        if (area.isEmpty || size.width == 0 || size.height == 0) return null
        val behind = tone.extreme(
            left = area.left / size.width,
            top = area.top / size.height,
            right = area.right / size.width,
            bottom = area.bottom / size.height,
            brightest = !light,
        )
        return clearAlpha(panel, light, behind, texts, haze)
    }
}

/** Set while the timeline shows its photo. Without it, glass falls back to the tinted panel (F54). */
val LocalBackdrop = compositionLocalOf<Backdrop?> { null }

/** The backdrop for [background]. [weather] is what moves over it, because fog and clouds brighten it. */
@Composable
internal fun rememberBackdrop(background: TimelineBackground, dark: Boolean, weather: WeatherLevels): Backdrop {
    val layer = rememberGraphicsLayer()
    val backdrop = remember(layer) { Backdrop(layer) }
    val context = LocalContext.current
    val store = rememberImageStore()
    val veil = if (background == TimelineBackground.Default) null else backdropVeil()
    SideEffect {
        // In steps, so that the glass doesn't follow every small change.
        backdrop.haze = (max(weather.fog, weather.clouds).coerceIn(0f, 1f) * 4).roundToInt() / 4f * HAZE_ALPHA
    }
    val size = backdrop.size
    LaunchedEffect(background, dark, size, veil) {
        if (size == IntSize.Zero) return@LaunchedEffect
        // The colours fade to a new photo in many small steps. Only the last one counts.
        if (backdrop.tone != null) delay(SETTLE_MILLIS)
        val picture = backdropPicture(background, context.applicationContext, store)
        backdrop.tone = withContext(Dispatchers.Default) { toneOf(picture, dark, veil, size) }
    }
    return backdrop
}

/** Draws the photo and weather, and keeps them for the glass in front to show. */
internal fun Modifier.backdropSource(backdrop: Backdrop): Modifier = this
    .onGloballyPositioned {
        backdrop.place = it
        backdrop.size = it.size
    }
    .drawWithContent {
        if (BLURS_BACKDROP) {
            // Kept as one picture, so that each pane of glass doesn't draw all the weather again.
            backdrop.layer.compositingStrategy = CompositingStrategy.Offscreen
            backdrop.layer.record { this@drawWithContent.drawContent() }
            drawLayer(backdrop.layer)
        } else {
            drawContent()
        }
    }

/**
 * Fills a pane of clear glass (F134): what is behind it, a little blurred, under a light tint of [panel]
 * and a shine. The tint is only as strong as [texts] need to be readable there (N20). [solid] glass has
 * something other than the photo behind it, so where the phone can't blur it stays a tinted panel.
 */
@Composable
internal fun Modifier.clearGlass(
    panel: Color,
    texts: List<Color>,
    solid: Boolean = false,
): Modifier {
    val classic = LocalGlass.current.panel
    val backdrop = LocalBackdrop.current
    if (backdrop == null || (solid && !BLURS_BACKDROP)) return background(classic)

    val light = !isDarkSurface
    val opaque = panel.copy(alpha = 1f)
    var area by remember { mutableStateOf(Rect.Zero) }
    val needed by remember(backdrop, opaque, texts, light) {
        val tint = opaque.toArgb()
        val inks = texts.map { it.toArgb() }
        derivedStateOf { backdrop.alphaAt(area, tint, light, inks) ?: classic.alpha }
    }
    val alpha by animateFloatAsState(needed, tween(TINT_MILLIS), label = "glass")
    val shine = remember(light) { glassShine(light) }
    val placed = onGloballyPositioned { area = backdrop.areaOf(it) }
    if (!BLURS_BACKDROP) {
        return placed.drawBehind {
            drawRect(opaque, alpha = alpha)
            drawRect(shine, alpha = 1 - alpha)
        }
    }
    val pane = rememberGraphicsLayer()
    val radius = with(LocalDensity.current) { GLASS_BLUR.toPx() }
    val blur = remember(radius) { BlurEffect(radius, radius, TileMode.Clamp) }
    return placed.drawBehind {
        val origin = area.topLeft
        pane.renderEffect = blur
        pane.record { translate(-origin.x, -origin.y) { drawLayer(backdrop.layer) } }
        drawLayer(pane)
        drawRect(opaque, alpha = alpha)
        drawRect(shine, alpha = 1 - alpha)
    }
}

/** The bright rim of a pane, which catches the light at the top left. */
internal fun glassRim(light: Boolean): Brush = Brush.linearGradient(
    if (light) {
        listOf(Color.White.copy(alpha = 0.95f), Color.Black.copy(alpha = 0.10f), Color.Black.copy(alpha = 0.18f))
    } else {
        listOf(Color.White.copy(alpha = 0.72f), Color.White.copy(alpha = 0.26f), Color.White.copy(alpha = 0.40f))
    },
)

private fun glassShine(light: Boolean): Brush {
    val strength = if (light) 2f else 1f
    return Brush.linearGradient(
        0f to Color.White.copy(alpha = 0.20f * strength),
        0.4f to Color.White.copy(alpha = 0.03f * strength),
        1f to Color.White.copy(alpha = 0.08f * strength),
    )
}

/** A soft shadow that lifts light text off the photo. Dark text needs none. */
@Composable
internal fun glassTextShadow(): Shadow? {
    val offset = with(LocalDensity.current) { 1.dp.toPx() }
    return if (isDarkSurface) Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, offset), offset * 3) else null
}

/** A card's own colour as text that reads on glass as well as other details do (N14, N20). */
@Composable
internal fun Color.asGlassText(): Color {
    val colors = MaterialTheme.colorScheme
    val light = !isDarkSurface
    return remember(this, colors.onSurface, colors.onSurfaceVariant, light) {
        Color(accentText(toArgb(), colors.onSurface.toArgb(), colors.onSurfaceVariant.toArgb(), light))
    }
}

private suspend fun backdropPicture(background: TimelineBackground, context: android.content.Context, store: ImageStore): Any? =
    when (background) {
        TimelineBackground.Default -> null
        is TimelineBackground.Preset -> withContext(Dispatchers.IO) { ContextCompat.getDrawable(context, background.preset.thumb) }
        is TimelineBackground.Custom -> store.load(background.file, TONE_PHOTO_EDGE)
    }

/** A tiny copy of the backdrop, cropped to the screen like the real one. */
private fun toneOf(picture: Any?, dark: Boolean, veil: List<Pair<Float, Color>>?, screen: IntSize): BackdropTone {
    val columns = TONE_COLUMNS
    val rows = (columns.toFloat() * screen.height / screen.width).roundToInt().coerceIn(1, columns * 4)
    val bitmap = Bitmap.createBitmap(columns, rows, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    fun fill(stops: List<Pair<Float, Color>>) = canvas.drawPaint(
        Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, rows.toFloat(),
                stops.map { it.second.toArgb() }.toIntArray(),
                stops.map { it.first }.toFloatArray(),
                Shader.TileMode.CLAMP,
            )
        },
    )
    fun crop(width: Int, height: Int): android.graphics.Rect {
        val scale = max(columns.toFloat() / width, rows.toFloat() / height)
        val w = (width * scale).roundToInt()
        val h = (height * scale).roundToInt()
        val left = (columns - w) / 2
        val top = (rows - h) / 2
        return android.graphics.Rect(left, top, left + w, top + h)
    }
    when (picture) {
        is Bitmap -> canvas.drawBitmap(picture, null, crop(picture.width, picture.height), Paint(Paint.FILTER_BITMAP_FLAG))
        is Drawable -> {
            picture.bounds = crop(max(1, picture.intrinsicWidth), max(1, picture.intrinsicHeight))
            picture.draw(canvas)
        }
        // Also a photo that is not on this phone, which shows as the default (F72).
        else -> fill(skyStops(dark))
    }
    veil?.let(::fill)
    val pixels = IntArray(columns * rows)
    bitmap.getPixels(pixels, 0, columns, 0, 0, columns, rows)
    bitmap.recycle()
    return BackdropTone(columns, rows, pixels)
}

/**
 * Whether glass can show a blurred copy of what is behind it. Blur came with Android 12, but a copy
 * only follows the moving weather by itself from 12L on. Older phones get the same glass without blur.
 */
private val BLURS_BACKDROP = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2

private val GLASS_BLUR = 2.5.dp
private const val HAZE_ALPHA = 0.4f
private const val TINT_MILLIS = 220
private const val SETTLE_MILLIS = 80L
private const val TONE_COLUMNS = 36
private const val TONE_PHOTO_EDGE = 128
