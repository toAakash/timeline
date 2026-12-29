package io.github.toaakash.timeline.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.JournalEntry
import io.github.toaakash.timeline.timeline.daysLeft

/** Deleted cards and journal entries, which can come back for 30 days (F100). */
@Composable
internal fun TrashScreen(
    cards: List<Card>,
    entries: List<JournalEntry>,
    onRestoreCard: (Long) -> Unit,
    onDeleteCard: (Long) -> Unit,
    onRestoreEntry: (Long) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    onEmpty: () -> Unit,
    onBack: () -> Unit,
) {
    var confirm by remember { mutableStateOf<Pair<Int, () -> Unit>?>(null) }
    val now = remember(cards, entries) { System.currentTimeMillis() }
    val isEmpty = cards.isEmpty() && entries.isEmpty()
    SubScreen(
        title = stringResource(R.string.trash),
        onBack = onBack,
        actions = {
            TextButton(onClick = { confirm = R.string.trash_empty_confirm to onEmpty }, enabled = !isEmpty) {
                Text(stringResource(R.string.trash_empty_action))
            }
        },
    ) { padding ->
        if (isEmpty) return@SubScreen EmptyMessage(stringResource(R.string.trash_empty), Modifier.padding(padding))
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            item(key = "hint") { Text(stringResource(R.string.trash_hint), style = MaterialTheme.typography.bodySmall) }
            items(cards, key = { "card-${it.id}" }) { card ->
                TrashRow(
                    title = card.title,
                    detail = card.dateText(),
                    deletedAt = card.deletedAt ?: now,
                    now = now,
                    onRestore = { onRestoreCard(card.id) },
                    onDelete = { confirm = R.string.trash_cannot_undo to { onDeleteCard(card.id) } },
                )
            }
            items(entries, key = { "entry-${it.id}" }) { entry ->
                TrashRow(
                    title = entry.text.ifBlank { stringResource(R.string.journal_no_text) },
                    detail = stringResource(R.string.from_journal) + " · " + entry.date.formatted("dMMMyyyy"),
                    deletedAt = entry.deletedAt ?: now,
                    now = now,
                    onRestore = { onRestoreEntry(entry.id) },
                    onDelete = { confirm = R.string.trash_cannot_undo to { onDeleteEntry(entry.id) } },
                )
            }
        }
    }
    confirm?.let { (text, action) ->
        ConfirmDialog(
            title = stringResource(R.string.trash_forever),
            text = stringResource(text),
            confirm = stringResource(R.string.delete),
            onConfirm = {
                action()
                confirm = null
            },
            onDismiss = { confirm = null },
        )
    }
}

@Composable
private fun TrashRow(title: String, detail: String, deletedAt: Long, now: Long, onRestore: () -> Unit, onDelete: () -> Unit) {
    ListCard(
        onClick = null,
        title = title,
        trail = {
            Row {
                IconButton(onClick = onRestore) { Icon(painterResource(R.drawable.ic_restore), stringResource(R.string.restore)) }
                IconButton(onClick = onDelete) { Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.trash_forever)) }
            }
        },
    ) {
        DetailText(detail)
        DetailText(pluralText(R.plurals.days_left, daysLeft(deletedAt, now)))
    }
}
