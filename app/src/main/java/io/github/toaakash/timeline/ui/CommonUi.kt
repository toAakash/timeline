package io.github.toaakash.timeline.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.reminders.returnText
import io.github.toaakash.timeline.timeline.Card
import java.time.LocalDate

/** A screen of its own over the tabs, with a way back. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SubScreen(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                    }
                },
                actions = actions,
            )
        },
        content = content,
    )
}

@Composable
internal fun ConfirmDialog(
    title: String,
    text: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
internal fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 4.dp),
    )
}

@Composable
internal fun EmptyMessage(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A row in a list: something on the left, a title, and details under it. */
@Composable
internal fun ListCard(
    onClick: (() -> Unit)?,
    title: String,
    modifier: Modifier = Modifier,
    lead: (@Composable () -> Unit)? = null,
    trail: (@Composable () -> Unit)? = null,
    details: @Composable ColumnScope.() -> Unit = {},
) {
    val shape = RoundedCornerShape(16.dp)
    val color = MaterialTheme.colorScheme.surfaceContainer
    val body = @Composable {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            lead?.invoke()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                details()
            }
            trail?.invoke()
        }
    }
    if (onClick == null) {
        Surface(shape = shape, color = color, modifier = modifier.fillMaxWidth(), content = body)
    } else {
        Surface(onClick = onClick, shape = shape, color = color, modifier = modifier.fillMaxWidth(), content = body)
    }
}

@Composable
internal fun DetailText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/** A photo, or an emoji or letter in its place, at the start of a row. */
@Composable
internal fun LeadPicture(image: String?, letter: String, color: androidx.compose.ui.graphics.Color) {
    val shape = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp))
    if (image != null) {
        CardImage(name = image, maxEdgePx = 192, modifier = shape)
    } else {
        Box(shape.background(color.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            Text(text = letter, style = MaterialTheme.typography.titleLarge, color = color)
        }
    }
}

/** A card in a list, with its date and, for a yearly return, what it marks. */
@Composable
internal fun CardRow(card: Card, onClick: (() -> Unit)?, timelineName: String? = null, trail: (@Composable () -> Unit)? = null) {
    ListCard(
        onClick = onClick,
        title = card.title,
        lead = { LeadPicture(card.previewImage, card.emoji ?: card.title.take(1).uppercase(), card.color.accent()) },
        trail = trail,
    ) {
        DetailText(listOfNotNull(card.dateText(), timelineName).joinToString(" · "))
        if (card.tags.isNotEmpty()) DetailText(card.tags.joinToString(" ") { "#$it" })
    }
}

/** What a yearly return marks, such as "Turned 30", or null for the card itself. */
@Composable
internal fun Card.returnLabel(today: LocalDate): String? =
    returnText(LocalContext.current, this, past = start.date.isBefore(today))

@Composable
@ReadOnlyComposable
internal fun pluralText(id: Int, count: Int): String = LocalResources.current.getQuantityString(id, count, count)

@Composable
internal fun ListHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = modifier.padding(top = 8.dp).semantics { heading() },
    )
}

@Composable
internal fun SmallIcon(@DrawableRes icon: Int, description: String?) {
    Icon(painterResource(icon), description, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
}
