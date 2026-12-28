package io.github.toaakash.timeline.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.Card

/**
 * A card for one entry, sitting to one side of the axis. Point cards get a tag shape with a
 * sharp corner toward the axis; range cards get a rounded card with a coloured bar down the axis
 * side (F7). The colour theme (F41) and the type and importance (never by colour alone, F42/N14)
 * all show here. Tapping expands it to reveal notes, tags and a button to add a card alongside.
 */
@Composable
fun CardView(
    card: Card,
    onRight: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onAddHere: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    // When zoomed out to a title-only size, show just the title until the card is tapped open.
    val detailed = !compact || expanded
    val accent = card.color.accent()
    Surface(
        onClick = onToggle,
        shape = cardShape(card.isRange, onRight),
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = if (expanded) 3.dp else 1.dp,
        modifier = modifier,
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            if (card.isRange && !onRight) RangeBar(accent)
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (detailed) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = card.dateText(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TypeChip(stringResource(card.type.label), accent)
                    }
                    Spacer(Modifier.height(4.dp))
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    card.emoji?.let { Text(text = it, style = MaterialTheme.typography.titleMedium) }
                    Text(
                        text = card.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (detailed) {
                    Spacer(Modifier.height(4.dp))
                    ImportanceDots(card.importance, accent)
                }
                AnimatedVisibility(visible = expanded) {
                    Column {
                        card.notes?.let { notes ->
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (card.tags.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = card.tags.joinToString("  ") { "#$it" },
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                            )
                        }
                        TextButton(onClick = onAddHere, contentPadding = PaddingValues(horizontal = 8.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_add),
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                            )
                            Text(stringResource(R.string.add_here))
                        }
                    }
                }
            }
            if (card.isRange && onRight) RangeBar(accent)
        }
    }
}

@Composable
private fun RangeBar(accent: Color) {
    Box(
        Modifier
            .width(5.dp)
            .fillMaxHeight()
            .background(accent),
    )
}

@Composable
private fun TypeChip(label: String, accent: Color) {
    Surface(
        color = accent.copy(alpha = 0.14f),
        contentColor = accent,
        shape = RoundedCornerShape(50),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

/** Importance as filled/empty dots, so it never relies on colour alone (N14). */
@Composable
private fun ImportanceDots(importance: Int, accent: Color) {
    val description = stringResource(R.string.importance_level, importance, Card.MAX_IMPORTANCE)
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clearAndSetSemantics { contentDescription = description },
    ) {
        for (level in Card.MIN_IMPORTANCE..Card.MAX_IMPORTANCE) {
            val filled = level <= importance
            Box(
                Modifier
                    .size(if (filled) 7.dp else 5.dp)
                    .background(
                        color = if (filled) accent else accent.copy(alpha = 0.25f),
                        shape = CircleShape,
                    ),
            )
        }
    }
}

private fun cardShape(isRange: Boolean, onRight: Boolean) = when {
    isRange -> RoundedCornerShape(12.dp)
    onRight -> RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 4.dp)
    else -> RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomEnd = 4.dp, bottomStart = 16.dp)
}
