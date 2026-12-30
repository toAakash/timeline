package io.github.toaakash.timeline.ui

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.BackdropTone
import io.github.toaakash.timeline.timeline.CardColor
import io.github.toaakash.timeline.timeline.CardWeather
import io.github.toaakash.timeline.timeline.Moment
import io.github.toaakash.timeline.timeline.Recap
import io.github.toaakash.timeline.timeline.Story
import io.github.toaakash.timeline.timeline.StoryKind
import java.time.LocalDate

/** Stories are dark in both modes, so that photos stand out and white text reads on all of them. */
private val Night = Color(0xFF10172B)

/** What a story looks like without photos: the colours and emojis of what it tells. */
internal data class StoryLook(val colors: List<CardColor>, val emojis: List<String>)

internal fun Story.look(): StoryLook = lookOf(moments)

internal fun Moment.look(): StoryLook = lookOf(listOf(this))

private fun lookOf(moments: List<Moment>): StoryLook {
    // The big ones first, because the first emoji is drawn largest.
    val cards = moments.mapNotNull { (it as? Moment.OfCard)?.card }.sortedByDescending { it.layoutImportance }
    val moods = moments.mapNotNull { (it as? Moment.OfEntry)?.entry?.mood?.emoji }
    return StoryLook(
        colors = cards.map { it.color }.distinct().take(2),
        emojis = (cards.mapNotNull { it.emoji } + moods).distinct().take(MAX_EMOJIS),
    )
}

/** The picture of a story: up to three [photos], or else its [look]. */
@Composable
internal fun StoryPicture(photos: List<ImageBitmap?>, look: StoryLook, modifier: Modifier = Modifier) {
    Box(modifier) {
        when (photos.size) {
            0 -> EmojiPicture(look)
            1 -> Photo(photos[0], Modifier.fillMaxSize())
            2 -> Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                photos.forEach { Photo(it, Modifier.weight(1f).fillMaxWidth()) }
            }
            else -> Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Photo(photos[0], Modifier.weight(1.45f).fillMaxHeight())
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Photo(photos[1], Modifier.weight(1f).fillMaxWidth())
                    Photo(photos[2], Modifier.weight(1f).fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun Photo(photo: ImageBitmap?, modifier: Modifier) {
    if (photo == null) Box(modifier) else Image(photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
}

/** Emojis over a glow of the cards' colours. */
@Composable
private fun EmojiPicture(look: StoryLook) {
    val first = (look.colors.getOrNull(0) ?: CardColor.Default).accent()
    val second = (look.colors.getOrNull(1) ?: CardColor.Purple).accent()
    Box(
        Modifier.fillMaxSize().drawBehind {
            drawRect(Brush.linearGradient(listOf(lerp(Night, first, 0.62f), lerp(Night, second, 0.34f), Night)))
            fun glow(color: Color, x: Float, y: Float, radius: Float, alpha: Float) {
                val center = Offset(size.width * x, size.height * y)
                val reach = size.width * radius
                drawCircle(Brush.radialGradient(listOf(color.copy(alpha = alpha), Color.Transparent), center, reach), reach, center)
            }
            glow(Color.White, 0.22f, 0.12f, 0.62f, 0.26f)
            glow(second, 0.92f, 0.42f, 0.70f, 0.42f)
        },
    ) {
        // Fixed places, so that a picture looks the same each time.
        look.emojis.forEachIndexed { index, emoji ->
            val spot = EmojiSpots[index]
            Text(
                text = emoji,
                fontSize = (if (look.emojis.size == 1) 104 else spot.size).sp,
                lineHeight = (if (look.emojis.size == 1) 120 else spot.size * 6 / 5).sp,
                modifier = Modifier
                    .align(if (look.emojis.size == 1) BiasAlignment(0f, -0.42f) else BiasAlignment(spot.x, spot.y))
                    .rotate(if (look.emojis.size == 1) 0f else spot.turn)
                    .clearAndSetSemantics {},
            )
        }
        if (look.emojis.isEmpty()) {
            Icon(
                painter = painterResource(R.drawable.ic_memories),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.75f),
                modifier = Modifier.align(BiasAlignment(0f, -0.42f)).size(84.dp),
            )
        }
    }
}

private class EmojiSpot(val x: Float, val y: Float, val size: Int, val turn: Float)

private val EmojiSpots = listOf(
    EmojiSpot(-0.18f, -0.34f, 88, -6f),
    EmojiSpot(0.78f, -0.72f, 50, 12f),
    EmojiSpot(0.74f, 0.04f, 58, 8f),
    EmojiSpot(-0.84f, 0.12f, 42, -14f),
)
private val MAX_EMOJIS = EmojiSpots.size

/**
 * Puts clear glass over a story's picture. [picture] is drawn behind, and [content] can use [StoryGlass].
 * The glass reads the lower part of the [photos], where it lies.
 */
@Composable
internal fun OverPicture(
    photos: List<ImageBitmap?>,
    picture: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val layer = rememberGraphicsLayer()
    val backdrop = remember(layer) { Backdrop(layer) }
    val tone = remember(photos) {
        // The picture moves behind the glass, so the brightest part counts wherever it is.
        val brightest = photos.filterNotNull().map { stripTone(it).extreme(0f, 0f, 1f, 1f, brightest = true) }
        val all = BackdropTone(brightest.size.coerceAtLeast(1), 1, brightest.ifEmpty { listOf(EmojiPictureTone) }.toIntArray())
        BackdropTone(1, 1, intArrayOf(all.extreme(0f, 0f, 1f, 1f, brightest = true)))
    }
    SideEffect { backdrop.tone = tone }
    Box(modifier) {
        Box(Modifier.matchParentSize().backdropSource(backdrop)) { picture() }
        CompositionLocalProvider(LocalBackdrop provides backdrop, content = content)
    }
}

/** As bright as the glow behind emojis gets in its lower part. */
private val EmojiPictureTone = Color(0xFF7D8798).toArgb()

/** A pane of clear glass on a story, in some of the story's own [color]. */
@Composable
internal fun StoryGlass(color: Color, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        content = content,
        modifier = modifier
            .clip(shape)
            .clearGlass(panel = remember(color) { lerp(Night, color, 0.10f) }, texts = remember(ink) { listOf(ink) })
            .border(BorderStroke(1.dp, remember { glassRim(light = false) }), shape),
    )
}

/** The small label that says what kind of story it is. */
@Composable
internal fun StoryLabel(story: Story) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(CircleShape)
            .drawBehind { drawRect(Night, alpha = 0.66f) }
            .border(BorderStroke(1.dp, remember { glassRim(light = false) }), CircleShape)
            .padding(start = 9.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
    ) {
        Icon(painterResource(story.weather?.icon ?: story.kind.icon), contentDescription = null, modifier = Modifier.size(16.dp))
        Text(
            text = stringResource(story.kind.label),
            fontSize = 13.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@get:StringRes
private val StoryKind.label: Int
    get() = when (this) {
        StoryKind.OnThisDay -> R.string.on_this_day
        StoryKind.Year -> R.string.story_year
        StoryKind.Month -> R.string.story_month
        StoryKind.Person -> R.string.story_person
        StoryKind.Tag -> R.string.story_tag
        StoryKind.Favourites -> R.string.filter_favourites
        StoryKind.Weather -> R.string.story_weather
        StoryKind.GreatDays -> R.string.tab_journal
        StoryKind.LookBack -> R.string.memories_random
    }

@get:DrawableRes
private val StoryKind.icon: Int
    get() = when (this) {
        StoryKind.OnThisDay -> R.drawable.ic_today
        StoryKind.Year, StoryKind.Month -> R.drawable.ic_review
        StoryKind.Person -> R.drawable.ic_person
        StoryKind.Tag -> R.drawable.ic_tag
        StoryKind.Favourites -> R.drawable.ic_star
        StoryKind.Weather -> R.drawable.ic_weather_rain
        StoryKind.GreatDays -> R.drawable.ic_journal
        StoryKind.LookBack -> R.drawable.ic_memories
    }

@Composable
internal fun Story.title(today: LocalDate): String = when (kind) {
    StoryKind.OnThisDay -> today.formatted("dMMMM")
    StoryKind.Year -> month!!.year.toString()
    StoryKind.Month -> month!!.atDay(1).formatted("MMMMyyyy")
    StoryKind.Person -> stringResource(R.string.story_with, name)
    StoryKind.Tag -> "#$name"
    StoryKind.Favourites -> stringResource(R.string.story_favourites)
    StoryKind.Weather -> stringResource(
        when (weather!!) {
            CardWeather.Sunny -> R.string.story_sunny
            CardWeather.Cloudy -> R.string.story_cloudy
            CardWeather.Rain -> R.string.story_rain
            CardWeather.Storm -> R.string.story_storm
            CardWeather.Snow -> R.string.story_snow
            CardWeather.Fog -> R.string.story_fog
            CardWeather.Windy -> R.string.story_windy
        },
    )
    StoryKind.GreatDays -> stringResource(R.string.story_great_days)
    StoryKind.LookBack -> stringResource(R.string.story_look_back)
}

/** One line under the title: the numbers of a recap, or how much there is and from when. */
@Composable
internal fun Story.summary(): String {
    recap?.let { return it.summary() }
    val count = pluralStringResource(R.plurals.story_moments, total, total)
    val years = moments.map { it.date.year }
    val from = years.min()
    val to = years.max()
    return "$count · " + if (from == to) "$from" else "$from – $to"
}

@Composable
private fun Recap.summary(): String = listOfNotNull(
    cards.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.card_count, it, it) },
    photos.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.story_photos, it, it) },
    journalDays.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.story_journal_days, it, it) },
).joinToString(" · ")

/** Whether stories may move on by themselves: not without animations, and not under a screen reader (N29). */
@Composable
internal fun rememberAutoPlay(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager }
    var exploring by remember { mutableStateOf(manager?.isTouchExplorationEnabled == true) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { exploring = it }
        manager?.addTouchExplorationStateChangeListener(listener)
        onDispose { manager?.removeTouchExplorationStateChangeListener(listener) }
    }
    return !rememberAnimationsOff() && !exploring
}

/** The colour that stands for a story: that of its most important card. */
@Composable
internal fun StoryLook.color(): Color = (colors.firstOrNull() ?: CardColor.Default).accent()
