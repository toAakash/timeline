package io.github.toaakash.timeline.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import io.github.toaakash.timeline.timeline.DARK_PANEL_ALPHA
import io.github.toaakash.timeline.timeline.LIGHT_PANEL_ALPHA
import io.github.toaakash.timeline.timeline.PhotoTint
import io.github.toaakash.timeline.timeline.PresetBackground
import io.github.toaakash.timeline.timeline.inkFor
import io.github.toaakash.timeline.timeline.readableOn

private val LightColors = lightColorScheme(
    primary = Color(0xFF1B6478),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB8EAFB),
    onPrimaryContainer = Color(0xFF001F28),
    background = Color(0xFFF6FAFC),
    onBackground = Color(0xFF171C1F),
    surface = Color(0xFFF6FAFC),
    onSurface = Color(0xFF171C1F),
    surfaceVariant = Color(0xFFDBE4E8),
    onSurfaceVariant = Color(0xFF40484C),
    surfaceContainerLow = Color(0xFFF0F4F7),
    surfaceContainer = Color(0xFFEAEFF1),
    outline = Color(0xFF70787C),
    outlineVariant = Color(0xFFBFC8CC),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8AD0E8),
    onPrimary = Color(0xFF003544),
    primaryContainer = Color(0xFF004D61),
    onPrimaryContainer = Color(0xFFB8EAFB),
    background = Color(0xFF0F1416),
    onBackground = Color(0xFFDEE3E6),
    surface = Color(0xFF0F1416),
    onSurface = Color(0xFFDEE3E6),
    surfaceVariant = Color(0xFF40484C),
    onSurfaceVariant = Color(0xFFBFC8CC),
    surfaceContainerLow = Color(0xFF171C1F),
    surfaceContainer = Color(0xFF1B2023),
    outline = Color(0xFF8A9296),
    outlineVariant = Color(0xFF40484C),
)

/** The app's colours. Changing [dark] fades from one set to the other. */
@Composable
fun TimelineTheme(dark: Boolean, content: @Composable () -> Unit) {
    val darkness by animateFloatAsState(
        targetValue = if (dark) 1f else 0f,
        animationSpec = tween(durationMillis = 450),
        label = "darkness",
    )
    val colors = when (darkness) {
        0f -> LightColors
        1f -> DarkColors
        else -> blend(LightColors, DarkColors, darkness)
    }
    MaterialTheme(colorScheme = colors, content = content)
}

/** Blends the colours that the app defines. The rest come from [to] straight away. */
private fun blend(from: ColorScheme, to: ColorScheme, amount: Float): ColorScheme {
    fun mix(color: ColorScheme.() -> Color) = lerp(from.color(), to.color(), amount)
    return to.copy(
        primary = mix { primary },
        onPrimary = mix { onPrimary },
        primaryContainer = mix { primaryContainer },
        onPrimaryContainer = mix { onPrimaryContainer },
        background = mix { background },
        onBackground = mix { onBackground },
        surface = mix { surface },
        onSurface = mix { onSurface },
        surfaceVariant = mix { surfaceVariant },
        onSurfaceVariant = mix { onSurfaceVariant },
        surfaceContainerLow = mix { surfaceContainerLow },
        surfaceContainer = mix { surfaceContainer },
        outline = mix { outline },
        outlineVariant = mix { outlineVariant },
    )
}

/** The Deep glass panels (F54): [panel] is see-through, [sheet] nearly solid, and [edge] the thin light border. */
@Immutable
data class Glass(val panel: Color, val sheet: Color, val edge: Color)

val LocalGlass = compositionLocalOf { glassFor(DefaultDarkTint) }

/** Whether the colours in use are dark, which on the timeline depends on the photo and not on the mode. */
val isDarkSurface: Boolean
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** Hand-picked colours for the pictures that ship with the app (F56). */
internal val PresetBackground.tint: PhotoTint
    get() = when (this) {
        PresetBackground.Photo1 -> darkTint(0xFF2E165C, 0xFFFF9DB5)
        PresetBackground.Photo2 -> PhotoTint(light = true, panel = 0xFFFAFDFF.toInt(), accent = 0xFFB3260F.toInt())
        PresetBackground.Photo3 -> darkTint(0xFF062646, 0xFFFFE04D)
        PresetBackground.Photo4 -> darkTint(0xFF08282A, 0xFF8EE5D0)
        PresetBackground.Photo5 -> darkTint(0xFF18203A, 0xFFFF9D52)
        PresetBackground.Sunset -> darkTint(0xFF3A1A2E, 0xFFFFB27A)
        PresetBackground.Night -> darkTint(0xFF141B3A, 0xFFA9C1FF)
        PresetBackground.Forest -> darkTint(0xFF10281C, 0xFFA8E08A)
        PresetBackground.Ocean -> darkTint(0xFF06283D, 0xFF7FD8F0)
    }

private fun darkTint(panel: Long, accent: Long) =
    PhotoTint(light = false, panel = panel.toInt(), accent = accent.toInt())

private val DefaultDarkTint = darkTint(0xFF1A2538, 0xFF8AD0E8)
private val DefaultLightTint = PhotoTint(light = true, panel = 0xFFFFFFFF.toInt(), accent = 0xFF1B6478.toInt())

private fun glassFor(tint: PhotoTint): Glass {
    val panel = Color(tint.panel)
    return Glass(
        panel = panel.copy(alpha = if (tint.light) LIGHT_PANEL_ALPHA else DARK_PANEL_ALPHA),
        sheet = panel.copy(alpha = 0.97f),
        edge = if (tint.light) Color.Black.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.24f),
    )
}

/** How strongly text stands out from its panel: full strength, and quieter for details. */
internal const val INK_STRENGTH = 0.97f
internal const val MUTED_STRENGTH = 0.80f

private fun photoColors(tint: PhotoTint): ColorScheme {
    val panel = Color(tint.panel)
    val ink = Color(inkFor(tint.panel, tint.light, INK_STRENGTH))
    val muted = Color(inkFor(tint.panel, tint.light, MUTED_STRENGTH))
    val accent = Color(tint.accent)
    val onAccent = Color(readableOn(tint.accent))
    fun raised(amount: Float) = Color(inkFor(tint.panel, tint.light, amount))
    return (if (tint.light) LightColors else DarkColors).copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accent,
        onPrimaryContainer = onAccent,
        secondary = accent,
        onSecondary = onAccent,
        secondaryContainer = accent,
        onSecondaryContainer = onAccent,
        background = panel,
        onBackground = ink,
        surface = panel,
        onSurface = ink,
        surfaceVariant = raised(0.12f),
        onSurfaceVariant = muted,
        surfaceContainerLow = raised(0.03f),
        surfaceContainer = raised(0.05f),
        surfaceContainerHigh = raised(0.08f),
        surfaceContainerHighest = raised(0.12f),
        outline = raised(0.55f),
        outlineVariant = raised(0.24f),
    )
}

/**
 * Colours for everything drawn over the photo (F55). [tint] is the photo's colours, or null to follow
 * the app's light or dark mode. Changing it fades every colour, in step with the photo.
 */
@Composable
fun PhotoTheme(tint: PhotoTint?, dark: Boolean, content: @Composable () -> Unit) {
    val scheme = remember(tint, dark) { tint?.let(::photoColors) ?: if (dark) DarkColors else LightColors }
    val glass = remember(tint, dark) { glassFor(tint ?: if (dark) DefaultDarkTint else DefaultLightTint) }

    @Composable
    fun fade(target: Color): Color =
        animateColorAsState(target, tween(PHOTO_FADE_MILLIS), label = "photo colour").value

    val accent = fade(scheme.primary)
    val onAccent = fade(scheme.onPrimary)
    val panel = fade(scheme.surface)
    val ink = fade(scheme.onSurface)
    val muted = fade(scheme.onSurfaceVariant)
    val shown = scheme.copy(
        primary = accent,
        onPrimary = onAccent,
        background = panel,
        onBackground = ink,
        surface = panel,
        onSurface = ink,
        onSurfaceVariant = muted,
    )
    val shownGlass = Glass(panel = fade(glass.panel), sheet = fade(glass.sheet), edge = fade(glass.edge))
    MaterialTheme(colorScheme = shown) {
        CompositionLocalProvider(
            LocalGlass provides shownGlass,
            LocalContentColor provides ink,
            content = content,
        )
    }
}

/** How long the photo and its colours take to change. */
internal const val PHOTO_FADE_MILLIS = 650
