package io.github.toaakash.timeline.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.github.toaakash.timeline.timeline.CardColor

/**
 * Resolves a card's colour theme (F41) to an accent that reads on both light and dark backgrounds
 * (N14). [CardColor.Default] follows the app's primary colour; the rest are fixed hues, lightened
 * for dark mode and deepened for light mode so the contrast holds either way.
 */
internal fun CardColor.accent(dark: Boolean, primary: Color): Color = when (this) {
    CardColor.Default -> primary
    CardColor.Red -> if (dark) Color(0xFFEF9A9A) else Color(0xFFC62828)
    CardColor.Orange -> if (dark) Color(0xFFFFB74D) else Color(0xFFE65100)
    CardColor.Green -> if (dark) Color(0xFFA5D6A7) else Color(0xFF2E7D32)
    CardColor.Teal -> if (dark) Color(0xFF80CBC4) else Color(0xFF00695C)
    CardColor.Blue -> if (dark) Color(0xFF90CAF9) else Color(0xFF1565C0)
    CardColor.Purple -> if (dark) Color(0xFFCE93D8) else Color(0xFF6A1B9A)
    CardColor.Pink -> if (dark) Color(0xFFF48FB1) else Color(0xFFAD1457)
}

@Composable
internal fun CardColor.accent(): Color =
    accent(dark = MaterialTheme.colorScheme.background.luminance() < 0.5f, primary = MaterialTheme.colorScheme.primary)
