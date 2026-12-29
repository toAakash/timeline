package io.github.toaakash.timeline.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.Library
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardFilter
import io.github.toaakash.timeline.timeline.JournalEntry
import io.github.toaakash.timeline.timeline.SavedFilter
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.search

/** The Search tab: cards from every timeline and journal entries, by words, tags, people and type (F86). */
@Composable
internal fun SearchScreen(
    library: Library,
    timelines: List<Timeline>,
    onOpenCard: (Card) -> Unit,
    onOpenEntry: (JournalEntry) -> Unit,
    onSaveFilter: (SavedFilter) -> Unit,
    onDeleteFilter: (Long) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable(stateSaver = FilterSaver) { mutableStateOf(CardFilter()) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val results = remember(query, filter, library) {
        search(query, filter, library.cards, library.journal, library.people)
    }
    val names = remember(timelines) { timelines.associate { it.id to it.name } }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
            trailingIcon = {
                Row {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear))
                        }
                    }
                    IconButton(onClick = { choosing = true }) {
                        BadgedBox(badge = { if (!filter.isEmpty) Badge() }) {
                            Icon(painterResource(R.drawable.ic_filter), stringResource(R.string.filter))
                        }
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        if (!filter.isEmpty) {
            ActiveFilterBar(
                filter = filter,
                people = library.people,
                count = results.cards.size,
                onEdit = { choosing = true },
                onClear = { filter = CardFilter() },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        when {
            query.isBlank() && filter.isEmpty -> EmptyMessage(stringResource(R.string.search_start))
            results.isEmpty -> EmptyMessage(stringResource(R.string.search_nothing))
            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(results.cards, key = { "card-${it.id}" }) { card ->
                    CardRow(card, onClick = { onOpenCard(card) }, timelineName = names[card.timelineId])
                }
                if (results.entries.isNotEmpty()) {
                    item(key = "journal") { ListHeading(stringResource(R.string.tab_journal)) }
                }
                items(results.entries, key = { "entry-${it.id}" }) { entry ->
                    EntryRow(entry, onClick = { onOpenEntry(entry) })
                }
            }
        }
    }

    if (choosing) {
        FilterSheet(
            filter = filter,
            onChange = { filter = it },
            cards = library.cards,
            people = library.people,
            saved = library.savedFilters,
            onSave = onSaveFilter,
            onDelete = onDeleteFilter,
            onDismiss = { choosing = false },
        )
    }
}
