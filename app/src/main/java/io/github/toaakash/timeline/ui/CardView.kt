package io.github.toaakash.timeline.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardType
import io.github.toaakash.timeline.timeline.clampImportance
import java.time.LocalDate

/** Most important cards are drawn at 60% of the original card size (a 40% reduction). */
private const val MAX_SCALE = 0.60f
private const val MIN_SCALE = 0.46f
private const val THUMB_EDGE_PX = 128

/** How big a card is drawn, from [MIN_SCALE] (importance 1) up to [MAX_SCALE] (importance 5). */
internal fun cardScale(importance: Int): Float {
    val level = clampImportance(importance)
    val fraction = (level - Card.MIN_IMPORTANCE).toFloat() / (Card.MAX_IMPORTANCE - Card.MIN_IMPORTANCE)
    return MIN_SCALE + (MAX_SCALE - MIN_SCALE) * fraction
}

@Composable
fun CardView(
    card: Card,
    onRight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    showWeather: Boolean = false,
    // The visible card, which is smaller than its touch area when only the title shows.
    onBodyPlaced: (LayoutCoordinates) -> Unit = {},
) {
    val glass = LocalGlass.current
    val accent = card.color.accent()
    val scale = cardScale(card.importance)
    val titleSize = 16f * scale
    val detailSize = 12f * scale

    Surface(
        onClick = onClick,
        shape = cardShape(card.type, card.isRange, onRight, scale),
        color = glass.panel,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(0.75.dp, glass.edge),
        modifier = modifier,
    ) {
        Row(Modifier.onPlaced(onBodyPlaced).height(IntrinsicSize.Min)) {
            if (card.isRange && !onRight) RangeBar(accent, scale)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = (16 * scale).dp, vertical = (12 * scale).dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy((8 * scale).dp),
            ) {
                card.previewImage?.let { image ->
                    val thumbSize = (52 * scale).dp
                    CardImage(
                        name = image,
                        maxEdgePx = THUMB_EDGE_PX,
                        modifier = Modifier
                            .size(thumbSize)
                            .clip(RoundedCornerShape((8 * scale).dp)),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy((3 * scale).dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy((6 * scale).dp),
                    ) {
                        card.emoji?.let {
                            Text(text = it, fontSize = titleSize.sp, lineHeight = (titleSize * 1.2f).sp)
                        }
                        Text(
                            text = card.title,
                            fontSize = titleSize.sp,
                            lineHeight = (titleSize * 1.2f).sp,
                            fontWeight = titleWeight(card.importance),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        card.weather?.takeIf { showWeather }?.let { weather ->
                            Icon(
                                painter = painterResource(weather.icon),
                                contentDescription = stringResource(weather.label),
                                tint = accent,
                                modifier = Modifier.size((titleSize * 1.3f).dp),
                            )
                        }
                    }
                    if (!compact) {
                        Text(
                            text = listOfNotNull(card.returnLabel(LocalDate.now()), card.dateText()).joinToString(" · "),
                            fontSize = detailSize.sp,
                            lineHeight = (detailSize * 1.2f).sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        ImportanceDots(card.importance, accent, scale)
                    }
                }
            }
            if (card.isRange && onRight) RangeBar(accent, scale)
        }
    }
}

private fun titleWeight(importance: Int): FontWeight = when (importance) {
    1 -> FontWeight.Normal
    2 -> FontWeight.Medium
    5 -> FontWeight.Bold
    else -> FontWeight.SemiBold
}

@Composable
private fun RangeBar(accent: Color, scale: Float) {
    Box(
        Modifier
            .width((5 * scale).dp)
            .fillMaxHeight()
            .background(accent),
    )
}

/** Importance as filled/empty dots, so it never relies on colour alone (N14). */
@Composable
private fun ImportanceDots(importance: Int, accent: Color, scale: Float) {
    val description = stringResource(R.string.importance_level, importance, Card.MAX_IMPORTANCE)
    Row(
        horizontalArrangement = Arrangement.spacedBy((3 * scale).dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clearAndSetSemantics { contentDescription = description },
    ) {
        for (level in Card.MIN_IMPORTANCE..Card.MAX_IMPORTANCE) {
            val filled = level <= importance
            Box(
                Modifier
                    .size(((if (filled) 7 else 5) * scale).dp)
                    .background(
                        color = if (filled) accent else accent.copy(alpha = 0.25f),
                        shape = CircleShape,
                    ),
            )
        }
    }
}

private fun cardShape(type: CardType, isRange: Boolean, onRight: Boolean, scale: Float): Shape {
    fun r(dp: Int) = (dp * scale).dp
    return when {
        isRange -> RoundedCornerShape(r(16))
        else -> when (type) {
            CardType.Thought, CardType.Birthday, CardType.Anniversary -> RoundedCornerShape(r(22))
            CardType.Event -> if (onRight) {
                RoundedCornerShape(topStart = r(4), topEnd = r(18), bottomEnd = r(18), bottomStart = r(4))
            } else {
                RoundedCornerShape(topStart = r(18), topEnd = r(4), bottomEnd = r(4), bottomStart = r(18))
            }
            CardType.Phase -> RoundedCornerShape(r(8))
            CardType.Milestone -> if (onRight) {
                CutCornerShape(topStart = 0.dp, topEnd = r(14), bottomEnd = 0.dp, bottomStart = r(14))
            } else {
                CutCornerShape(topStart = r(14), topEnd = 0.dp, bottomEnd = r(14), bottomStart = 0.dp)
            }
        }
    }
}
