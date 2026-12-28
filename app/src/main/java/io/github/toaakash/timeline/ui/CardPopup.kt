package io.github.toaakash.timeline.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.Card

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardPopup(
    card: Card,
    onDismiss: () -> Unit,
    onAddHere: () -> Unit,
    onEdit: () -> Unit,
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val accent = card.color.accent()
    val glassColor =
        if (dark) Color(0xFF1A2538).copy(alpha = 0.93f)
        else Color.White.copy(alpha = 0.90f)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = glassColor,
            border = BorderStroke(1.5.dp, accent.copy(alpha = 0.35f)),
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .fillMaxHeight(0.7f),
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (card.images.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(card.images, key = { _, name -> name }) { index, name ->
                            CardImage(
                                name = name,
                                maxEdgePx = GALLERY_EDGE_PX,
                                contentDescription = stringResource(R.string.card_photo, index + 1, card.images.size),
                                modifier = Modifier
                                    .width(if (card.images.size == 1) 280.dp else 230.dp)
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(16.dp)),
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }

                card.emoji?.let { emoji ->
                    Text(
                        text = emoji,
                        fontSize = 48.sp,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                    Spacer(Modifier.height(16.dp))
                }

                Text(
                    text = card.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = card.dateText(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(Modifier.height(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Surface(
                        color = accent.copy(alpha = 0.14f),
                        contentColor = accent,
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = stringResource(card.type.label),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        )
                    }
                    PopupImportanceDots(card.importance, accent)
                }

                card.notes?.let { notes ->
                    Spacer(Modifier.height(20.dp))
                    Surface(
                        color = if (dark) Color.White.copy(alpha = 0.06f)
                        else Color.Black.copy(alpha = 0.04f),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(
                            text = notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                            modifier = Modifier
                                .padding(16.dp)
                                .fillMaxWidth(),
                        )
                    }
                }

                if (card.tags.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        card.tags.forEach { tag ->
                            Surface(
                                color = accent.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = onEdit,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_edit),
                            contentDescription = null,
                            modifier = Modifier.padding(end = 6.dp),
                        )
                        Text(stringResource(R.string.edit))
                    }
                    TextButton(
                        onClick = { onAddHere(); onDismiss() },
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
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
    }
}

private const val GALLERY_EDGE_PX = 768

@Composable
private fun PopupImportanceDots(importance: Int, accent: Color) {
    val description = stringResource(R.string.importance_level, importance, Card.MAX_IMPORTANCE)
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clearAndSetSemantics { contentDescription = description },
    ) {
        for (level in Card.MIN_IMPORTANCE..Card.MAX_IMPORTANCE) {
            val filled = level <= importance
            Box(
                Modifier
                    .size(if (filled) 10.dp else 7.dp)
                    .background(
                        color = if (filled) accent else accent.copy(alpha = 0.25f),
                        shape = CircleShape,
                    ),
            )
        }
    }
}
