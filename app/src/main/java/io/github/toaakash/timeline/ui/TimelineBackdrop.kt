package io.github.toaakash.timeline.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.BackgroundPhoto
import io.github.toaakash.timeline.timeline.PhotoTint
import io.github.toaakash.timeline.timeline.TimelineBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val BACKGROUND_EDGE_PX = 2000

/** The picture behind the whole timeline screen, fading from one to the next as the date moves (F50). */
@Composable
fun TimelineBackdrop(background: TimelineBackground, dark: Boolean, modifier: Modifier = Modifier) {
    Box(modifier) {
        Crossfade(background, animationSpec = tween(PHOTO_FADE_MILLIS), label = "background") { shown ->
            BackgroundPicture(shown, dark, Modifier.fillMaxSize())
        }
        if (background != TimelineBackground.Default) {
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(*backdropVeil().toTypedArray())))
        }
    }
}

/** A veil in the photo's own colour, stronger at both ends where the bars are. */
@Composable
internal fun backdropVeil(): List<Pair<Float, Color>> {
    val tone = MaterialTheme.colorScheme.surface
    val low = if (isDarkSurface) lerp(tone, Color.Black, 0.5f) else tone
    return remember(tone, low) {
        listOf(
            0f to tone.copy(alpha = 0.72f),
            0.14f to tone.copy(alpha = 0.45f),
            0.28f to tone.copy(alpha = 0.20f),
            0.70f to tone.copy(alpha = 0.20f),
            1f to low.copy(alpha = 0.56f),
        )
    }
}

/** One background, filling [modifier]. A photo that is not on this phone shows as the default (F72). */
@Composable
fun BackgroundPicture(
    background: TimelineBackground,
    dark: Boolean,
    modifier: Modifier = Modifier,
    thumbnail: Boolean = false,
) {
    when (background) {
        TimelineBackground.Default -> Box(modifier.background(defaultSky(dark)))
        is TimelineBackground.Preset -> Image(
            painter = painterResource(if (thumbnail) background.preset.thumb else background.preset.drawable),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
        is TimelineBackground.Custom ->
            if (isMissing(background)) {
                Box(modifier.background(defaultSky(dark)))
            } else {
                CardImage(background.file, if (thumbnail) 256 else BACKGROUND_EDGE_PX, modifier)
            }
    }
}

@Composable
internal fun isMissing(background: TimelineBackground): Boolean {
    val store = rememberImageStore()
    val file = (background as? TimelineBackground.Custom)?.file
    val missing by produceState(initialValue = false, file) {
        value = file != null && withContext(Dispatchers.IO) { !store.exists(file) }
    }
    return missing
}

/** The photo's colours, or null for the default background, which follows light and dark mode (F55). */
internal fun TimelineBackground.tint(photos: List<BackgroundPhoto>): PhotoTint? = when (this) {
    TimelineBackground.Default -> null
    is TimelineBackground.Preset -> preset.tint
    is TimelineBackground.Custom -> photos.firstOrNull { it.file == file }?.tint
}

/** What the user calls this background: a bundled picture's name, or a number for an uploaded photo. */
@Composable
internal fun TimelineBackground.name(photos: List<BackgroundPhoto>): String = when (this) {
    TimelineBackground.Default -> stringResource(R.string.bg_default)
    is TimelineBackground.Preset -> stringResource(preset.label)
    is TimelineBackground.Custom -> when (val index = photos.indexOfFirst { it.file == file }) {
        -1 -> stringResource(R.string.bg_custom)
        else -> stringResource(R.string.bg_custom_n, index + 1)
    }
}

private val darkSky = listOf(
    0.00f to Color(0xFF0B1929),
    0.30f to Color(0xFF152238),
    0.55f to Color(0xFF1C2D3A),
    0.75f to Color(0xFF1E3326),
    1.00f to Color(0xFF1A2B1A),
)
private val lightSky = listOf(
    0.00f to Color(0xFF87CEEB),
    0.25f to Color(0xFFB4D7E8),
    0.50f to Color(0xFFE8D5B5),
    0.75f to Color(0xFFC5D6A0),
    1.00f to Color(0xFF6B8E5A),
)

internal fun skyStops(dark: Boolean): List<Pair<Float, Color>> = if (dark) darkSky else lightSky

private fun defaultSky(dark: Boolean) = Brush.verticalGradient(*skyStops(dark).toTypedArray())
