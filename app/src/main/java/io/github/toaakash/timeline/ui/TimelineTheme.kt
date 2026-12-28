package io.github.toaakash.timeline.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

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
