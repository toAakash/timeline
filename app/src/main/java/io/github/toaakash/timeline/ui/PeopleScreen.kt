package io.github.toaakash.timeline.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.storyWith

/** Everyone the user has added, with how many cards they share (F101). */
@Composable
internal fun PeopleScreen(
    people: List<Person>,
    cards: List<Card>,
    onOpen: (Person) -> Unit,
    onSave: (Person) -> Unit,
    onBack: () -> Unit,
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    val counts = remember(cards) { cards.flatMap { it.people }.groupingBy { it }.eachCount() }
    SubScreen(
        title = stringResource(R.string.people),
        onBack = onBack,
        actions = {
            IconButton(onClick = { adding = true }) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add_person))
            }
        },
    ) { padding ->
        if (people.isEmpty()) {
            EmptyMessage(stringResource(R.string.people_empty), Modifier.padding(padding))
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize().padding(padding),
            ) {
                items(people, key = { it.uid }) { person ->
                    ListCard(
                        onClick = { onOpen(person) },
                        title = person.name,
                        lead = {
                            LeadPicture(null, person.emoji ?: person.name.take(1).uppercase(), MaterialTheme.colorScheme.primary)
                        },
                    ) { DetailText(pluralText(R.plurals.card_count, counts[person.uid] ?: 0)) }
                }
            }
        }
    }
    if (adding) {
        PersonDialog(null, onDismiss = { adding = false }, onSave = {
            onSave(it)
            adding = false
        })
    }
}

/** The user's story with one person: every card they are on, oldest first (F103). */
@Composable
internal fun PersonScreen(
    person: Person,
    cards: List<Card>,
    timelines: List<Timeline>,
    onOpenCard: (Card) -> Unit,
    onShowOnTimeline: () -> Unit,
    onSave: (Person) -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val story = remember(person, cards) { storyWith(person, cards) }
    val names = remember(timelines) { timelines.associate { it.id to it.name } }
    SubScreen(
        title = person.label(),
        onBack = onBack,
        actions = {
            IconButton(onClick = { editing = true }) { Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.edit)) }
            IconButton(onClick = { deleting = true }) { Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete)) }
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            person.note?.let { item(key = "note") { Text(it) } }
            if (story.isEmpty()) {
                item(key = "empty") { Text(stringResource(R.string.person_no_cards, person.name)) }
            } else {
                item(key = "show") {
                    TextButton(onClick = onShowOnTimeline) { Text(stringResource(R.string.show_on_timeline)) }
                }
            }
            items(story, key = { it.id }) { card ->
                CardRow(card, onClick = { onOpenCard(card) }, timelineName = names[card.timelineId])
            }
        }
    }
    if (editing) {
        PersonDialog(person, onDismiss = { editing = false }, onSave = {
            onSave(it)
            editing = false
        })
    }
    if (deleting) {
        ConfirmDialog(
            title = stringResource(R.string.delete_person, person.name),
            text = stringResource(R.string.delete_person_text),
            confirm = stringResource(R.string.remove),
            onConfirm = {
                deleting = false
                onDelete()
            },
            onDismiss = { deleting = false },
        )
    }
}
