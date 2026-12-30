package io.github.toaakash.timeline.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.data.encode
import io.github.toaakash.timeline.data.parseFilter
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardFilter
import io.github.toaakash.timeline.timeline.CardType
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.SavedFilter
import io.github.toaakash.timeline.timeline.tagsOf

/** Keeps a filter through a rotation. */
internal val FilterSaver = Saver<CardFilter, String>(save = { it.encode() }, restore = { parseFilter(it) })

private fun <T> Set<T>.toggled(item: T): Set<T> = if (item in this) this - item else this + item

/** What the filter shows, such as "Birthday, Asha". */
@Composable
internal fun CardFilter.summary(people: List<Person>): String {
    val names = people.filter { it.uid in this.people }.map { it.name }
    return buildList {
        if (favourites) add(stringResource(R.string.filter_favourites))
        CardType.entries.filter { it in types }.forEach { add(stringResource(it.label)) }
        addAll(tags.map { "#$it" })
        addAll(names)
        if (repeating) add(stringResource(R.string.filter_repeating))
        if (withPhotos) add(stringResource(R.string.filter_photos))
        if (withVoice) add(stringResource(R.string.filter_voice))
    }.joinToString(", ")
}

/** The choices of a filter as chips. Search uses the same ones. */
@Composable
internal fun FilterChoices(filter: CardFilter, onChange: (CardFilter) -> Unit, cards: List<Card>, people: List<Person>) {
    // Keep a chosen tag in view even when no card has it any more.
    val tags = remember(cards, filter.tags) {
        val inUse = tagsOf(cards)
        inUse + filter.tags.filter { tag -> inUse.none { it.equals(tag, ignoreCase = true) } }
    }

    @Composable
    fun chip(on: Boolean, label: String, next: CardFilter) =
        FilterChip(selected = on, onClick = { onChange(next) }, label = { Text(label) })

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = filter.favourites,
            onClick = { onChange(filter.copy(favourites = !filter.favourites)) },
            label = { Text(stringResource(R.string.filter_favourites)) },
            leadingIcon = {
                Icon(
                    painter = painterResource(if (filter.favourites) R.drawable.ic_star else R.drawable.ic_star_outline),
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                )
            },
        )
        SectionLabel(stringResource(R.string.card_type))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CardType.entries.forEach {
                chip(it in filter.types, stringResource(it.label), filter.copy(types = filter.types.toggled(it)))
            }
        }
        if (tags.isNotEmpty()) {
            SectionLabel(stringResource(R.string.filter_tags))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tags.forEach { tag ->
                    val chosen = filter.tags.firstOrNull { it.equals(tag, ignoreCase = true) }
                    chip(chosen != null, "#$tag", filter.copy(tags = filter.tags.toggled(chosen ?: tag)))
                }
            }
        }
        if (people.isNotEmpty()) {
            SectionLabel(stringResource(R.string.people))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                people.forEach {
                    chip(it.uid in filter.people, it.label(), filter.copy(people = filter.people.toggled(it.uid)))
                }
            }
        }
        SectionLabel(stringResource(R.string.filter_more))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            chip(filter.repeating, stringResource(R.string.filter_repeating), filter.copy(repeating = !filter.repeating))
            chip(filter.withPhotos, stringResource(R.string.filter_photos), filter.copy(withPhotos = !filter.withPhotos))
            chip(filter.withVoice, stringResource(R.string.filter_voice), filter.copy(withVoice = !filter.withVoice))
        }
    }
}

/** Chooses what the timeline shows, and keeps filters under a name (F90, F93). Changes apply at once. */
@Composable
internal fun FilterSheet(
    filter: CardFilter,
    onChange: (CardFilter) -> Unit,
    cards: List<Card>,
    people: List<Person>,
    saved: List<SavedFilter>,
    onSave: (SavedFilter) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var naming by rememberSaveable { mutableStateOf(false) }
    GlassSheet(onDismiss) {
        SheetHeader(stringResource(R.string.filter_title), onClose = onDismiss)
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        ) {
            Text(stringResource(R.string.filter_hint), style = MaterialTheme.typography.bodySmall)
            if (saved.isNotEmpty()) {
                SectionLabel(stringResource(R.string.filter_saved))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    saved.forEach { item ->
                        InputChip(
                            selected = item.filter == filter,
                            onClick = { onChange(item.filter) },
                            label = { Text(item.name) },
                            trailingIcon = {
                                IconButton(onClick = { onDelete(item.id) }) {
                                    Icon(
                                        painterResource(R.drawable.ic_close),
                                        stringResource(R.string.filter_delete, item.name),
                                    )
                                }
                            },
                        )
                    }
                }
            }
            FilterChoices(filter, onChange, cards, people)
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp, androidx.compose.ui.Alignment.End),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            TextButton(onClick = { onChange(CardFilter()) }, enabled = !filter.isEmpty) { Text(stringResource(R.string.clear)) }
            TextButton(onClick = { naming = true }, enabled = !filter.isEmpty) { Text(stringResource(R.string.filter_save)) }
            Button(onClick = onDismiss) { Text(stringResource(R.string.done)) }
        }
    }
    if (naming) {
        val suggestion = filter.summary(people)
        var name by rememberSaveable { mutableStateOf(suggestion) }
        AlertDialog(
            onDismissRequest = { naming = false },
            title = { Text(stringResource(R.string.filter_save)) },
            text = {
                OutlinedTextField(name, { name = it }, singleLine = true, label = { Text(stringResource(R.string.filter_name)) })
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        // Saving under a name that is taken replaces that filter.
                        val same = saved.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
                        onSave(SavedFilter(same?.id ?: 0L, name.trim(), filter))
                        naming = false
                    },
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { naming = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
