package io.github.toaakash.timeline.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.BackdropTone
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.clearAlpha
import java.time.LocalDate
import kotlin.math.roundToInt

private const val THUMB_EDGE_PX = 256
private const val PHOTO_EDGE_PX = 480

// How far across a small card its picture is whole, half faded, and gone. The text starts just before it is
// gone, so that the glass alone decides how well the text reads (N20).
private const val FADE_START = 0.22f
private const val FADE_HALF = 0.32f
private const val FADE_END = 0.40f
private const val TEXT_START = 0.38f

private val BigShape = RoundedCornerShape(20.dp)
private val SmallShape = RoundedCornerShape(17.dp)
private val StarColor = Color(0xFFFFD98A)
private val StarColorOnLight = Color(0xFF8A5A00)

/** What a small card takes on the axis: two lines of title and its date, at the user's text size. */
internal fun Density.smallCardHeight(): Dp = 46.sp.toDp() + 10.dp

/** What a big card takes. Without a picture or notes to fill it, only its text. */
internal fun Density.bigCardHeight(card: Card): Dp {
    val text = 56.sp.toDp() + 20.dp
    return if (card.previewImage != null || card.emoji != null || card.notes != null) text + 48.dp else text
}

/**
 * A card on the timeline, in clear glass (F132, F134). An important card or a favourite is [big] and shows
 * its photo. The rest are small, with only the title when [compact].
 */
@Composable
fun CardView(
    card: Card,
    big: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    showWeather: Boolean = false,
    // The visible card, which is smaller than its touch area when only the title shows.
    onBodyPlaced: (LayoutCoordinates) -> Unit = {},
) {
    val light = !isDarkSurface
    val importance = stringResource(R.string.importance_level, card.importance, Card.MAX_IMPORTANCE)
    Surface(
        onClick = onClick,
        shape = if (big) BigShape else SmallShape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, remember(light) { glassRim(light) }),
        modifier = modifier.semantics { stateDescription = importance },
    ) {
        Box(Modifier.onPlaced(onBodyPlaced), propagateMinConstraints = true) {
            val photo = card.previewImage
            when {
                !big -> SmallCard(card, compact, showWeather)
                photo != null -> PhotoCard(card, photo, showWeather)
                else -> PlainBigCard(card, showWeather)
            }
        }
    }
}

/** The glass of a card, which takes on some of the card's own colour. */
@Composable
private fun Modifier.cardGlass(accent: Color): Modifier {
    val colors = MaterialTheme.colorScheme
    val panel = LocalGlass.current.panel.copy(alpha = 1f)
    return clearGlass(
        panel = remember(panel, accent) { lerp(panel, accent, 0.18f) },
        texts = listOf(colors.onSurfaceVariant),
    )
}

/**
 * A small card. Its photo fills the left and fades into the glass, with the title and date beside it. An
 * emoji sits on the card's colour with the same fade, and a card with neither is only text.
 */
@Composable
private fun SmallCard(card: Card, compact: Boolean, showWeather: Boolean) {
    val accent = card.color.accent()
    val hasPicture = card.previewImage != null || card.emoji != null
    Box(Modifier.then(if (hasPicture) Modifier.fillMaxWidth() else Modifier).cardGlass(accent)) {
        FadingPicture(card.previewImage, card.emoji, accent, THUMB_EDGE_PX, emojiSize = 22)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.align(Alignment.CenterStart).pictureGap(hasPicture)
                .padding(start = if (hasPicture) 2.dp else 12.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
        ) {
            Column(Modifier.weight(1f, fill = false)) {
                Text(
                    text = card.title,
                    fontSize = 13.sp,
                    lineHeight = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(shadow = glassTextShadow()),
                )
                if (!compact) DateLine(card, accent.asGlassText(), size = 11.5f, maxLines = 1)
            }
            CardBadges(card, showWeather) { icon, label, tint ->
                Icon(icon, label, tint = tint, modifier = Modifier.size(14.dp))
            }
        }
    }
}

/**
 * The picture on the left of a card, fading into it: the photo called [image], or else [emoji] on the
 * card's own colour. Text beside it starts after [pictureGap].
 */
@Composable
internal fun BoxScope.FadingPicture(image: String?, emoji: String?, accent: Color, edgePx: Int, emojiSize: Int) {
    if (image != null) {
        CardImage(image, edgePx, Modifier.matchParentSize().pictureOnLeft())
    } else if (emoji != null) {
        val wash = lerp(LocalGlass.current.panel.copy(alpha = 1f), accent, 0.45f)
        Box(
            Modifier.matchParentSize().background(
                Brush.horizontalGradient(0f to wash.copy(alpha = 0.9f), FADE_START to wash.copy(alpha = 0.75f), FADE_END to wash.copy(alpha = 0f)),
            ),
        )
        Box(Modifier.matchParentSize()) {
            Text(
                text = emoji,
                fontSize = emojiSize.sp,
                lineHeight = (emojiSize + 6).sp,
                maxLines = 1,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.CenterStart).fillMaxWidth(TEXT_START),
            )
        }
    }
}

/** Keeps the left of a card free for its picture. */
internal fun Modifier.pictureGap(on: Boolean = true): Modifier = if (!on) this else layout { measurable, constraints ->
    val gap = (constraints.maxWidth * TEXT_START).roundToInt()
    val text = measurable.measure(constraints.offset(horizontal = -gap))
    layout(text.width + gap, text.height) { text.placeRelative(gap, 0) }
}

/** Draws a picture over the left of the card only, fading out before the middle. */
private fun Modifier.pictureOnLeft(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            Brush.horizontalGradient(FADE_START to Color.Black, FADE_HALF to Color.Black.copy(alpha = 0.5f), FADE_END to Color.Transparent),
            blendMode = BlendMode.DstIn,
        )
    }
    .layout { measurable, constraints ->
        // Cropped to the part that shows, so that the middle of the photo is what is seen.
        val width = (constraints.maxWidth * FADE_END).roundToInt()
        val picture = measurable.measure(Constraints.fixed(width, constraints.maxHeight))
        layout(constraints.maxWidth, constraints.maxHeight) { picture.place(0, 0) }
    }

/** A big card without a photo: its emoji, or else the start of its notes, over the title and date. */
@Composable
private fun PlainBigCard(card: Card, showWeather: Boolean) {
    val accent = card.color.accent()
    Box(Modifier.fillMaxSize().cardGlass(accent)) {
        val emoji = card.emoji
        val notes = card.notes
        if (emoji != null) {
            Text(emoji, fontSize = 30.sp, lineHeight = 36.sp, modifier = Modifier.padding(start = 12.dp, top = 8.dp))
        } else if (notes != null) {
            Text(
                text = notes,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(shadow = glassTextShadow()),
                modifier = Modifier.padding(start = 12.dp, end = if (card.hasBadges(showWeather)) 44.dp else 12.dp, top = 10.dp),
            )
        }
        Caption(card, accent.asGlassText(), Modifier.align(Alignment.BottomStart).padding(horizontal = 12.dp, vertical = 9.dp))
        BadgeRow(card, showWeather, Modifier.align(Alignment.TopEnd))
    }
}

/** A big card that is its photo, with the title on a strip of clear glass along the bottom. */
@Composable
private fun PhotoCard(card: Card, name: String, showWeather: Boolean) {
    val colors = MaterialTheme.colorScheme
    val light = !isDarkSurface
    val panel = LocalGlass.current.panel.copy(alpha = 1f)
    val photo = rememberStoredImage(name, PHOTO_EDGE_PX)
    val strip = remember(photo, panel, colors.onSurface, light) {
        val behind = photo?.let { stripTone(it).extreme(0f, 0f, 1f, 1f, brightest = !light) } ?: panel.toArgb()
        clearAlpha(panel.toArgb(), light, behind, listOf(colors.onSurface.toArgb()))
    }
    var stripTop by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    val shine = remember {
        Brush.linearGradient(0f to Color.White.copy(alpha = 0.26f), 0.36f to Color.White.copy(alpha = 0f))
    }
    Box(Modifier.fillMaxSize().background(colors.surfaceVariant)) {
        photo?.let {
            Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
            // The same photo a little blurred, but only behind the strip. Phones before Android 12 show it sharp.
            Image(
                bitmap = it,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .drawWithContent { clipRect(top = stripTop.coerceAtMost(size.height)) { this@drawWithContent.drawContent() } }
                    .blur(2.5.dp),
            )
        }
        Box(Modifier.matchParentSize().background(shine))
        Caption(
            card = card,
            dateColor = colors.onSurface,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .onPlaced { stripTop = it.positionInParent().y }
                .drawBehind {
                    drawRect(panel, alpha = strip)
                    drawLine(Color.White.copy(alpha = 0.5f), Offset.Zero, Offset(size.width, 0f), 1.dp.toPx())
                }
                .padding(start = 12.dp, end = 10.dp, top = 6.dp, bottom = 9.dp),
        )
        BadgeRow(card, showWeather, Modifier.align(Alignment.TopEnd))
    }
}

/** The title and date of a big card. A short title leaves the date a second line. */
@Composable
private fun Caption(card: Card, dateColor: Color, modifier: Modifier) {
    var titleLines by remember(card.title) { mutableIntStateOf(1) }
    Column(modifier) {
        Text(
            text = card.title,
            fontSize = 16.sp,
            lineHeight = 19.sp,
            fontWeight = if (card.importance == Card.MAX_IMPORTANCE) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(shadow = glassTextShadow()),
            onTextLayout = { titleLines = it.lineCount },
        )
        DateLine(card, dateColor, size = 13f, maxLines = if (titleLines > 1) 1 else 2)
    }
}

@Composable
private fun DateLine(card: Card, color: Color, size: Float, maxLines: Int) {
    Text(
        text = listOfNotNull(card.returnLabel(LocalDate.now()), card.dateText()).joinToString(" · "),
        fontSize = size.sp,
        lineHeight = (size * 1.25f).sp,
        fontWeight = FontWeight.Medium,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(shadow = glassTextShadow()),
    )
}

private fun Card.hasBadges(showWeather: Boolean) = favourite || (showWeather && weather != null)

/** The star of a favourite (F131) and, in Day view, the weather on that day (F68). */
@Composable
private fun CardBadges(card: Card, showWeather: Boolean, badge: @Composable (Painter, String, Color) -> Unit) {
    card.weather?.takeIf { showWeather }?.let {
        badge(painterResource(it.icon), stringResource(it.label), card.color.accent().asGlassText())
    }
    if (card.favourite) {
        val star = if (isDarkSurface) StarColor else StarColorOnLight
        badge(painterResource(R.drawable.ic_star), stringResource(R.string.favourite), star)
    }
}

@Composable
private fun BadgeRow(card: Card, showWeather: Boolean, modifier: Modifier) {
    val glass = LocalGlass.current
    Row(modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        CardBadges(card, showWeather) { icon, label, tint ->
            Box(Modifier.size(26.dp).background(glass.panel.copy(alpha = 0.72f), CircleShape), Alignment.Center) {
                Icon(icon, label, tint = tint, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** The colours in the lower part of [photo], where the strip with the title lies. */
internal fun stripTone(photo: ImageBitmap): BackdropTone {
    val source = photo.asAndroidBitmap()
    val top = source.height / 3
    val lower = android.graphics.Bitmap.createBitmap(source, 0, top, source.width, source.height - top)
    val small = android.graphics.Bitmap.createScaledBitmap(lower, STRIP_COLUMNS, STRIP_ROWS, true)
    val pixels = IntArray(STRIP_COLUMNS * STRIP_ROWS)
    small.getPixels(pixels, 0, STRIP_COLUMNS, 0, 0, STRIP_COLUMNS, STRIP_ROWS)
    return BackdropTone(STRIP_COLUMNS, STRIP_ROWS, pixels)
}

private const val STRIP_COLUMNS = 12
private const val STRIP_ROWS = 8
