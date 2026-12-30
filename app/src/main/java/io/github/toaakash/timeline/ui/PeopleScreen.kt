package io.github.toaakash.timeline.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.ProfileKind
import io.github.toaakash.timeline.timeline.Timeline

/** Everyone the user has added, with how many cards they share (F101). */
@Composable
internal fun PeopleScreen(
    people: List<Person>,
    cards: List<Card>,
    me: Timeline,
    timelines: List<Timeline>,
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
                        lead = { PersonAvatar(person) },
                    ) {
                        DetailText(
                            listOfNotNull(
                                stringResource(person.kind.label).takeIf { person.kind != ProfileKind.Person },
                                pluralText(R.plurals.card_count, counts[person.uid] ?: 0),
                                stringResource(R.string.id_connected).takeIf { person.profileId != null },
                            ).joinToString(" · "),
                        )
                    }
                }
            }
        }
    }
    if (adding) {
        PersonDialog(
            existing = null,
            onDismiss = { adding = false },
            onSave = {
                onSave(it)
                adding = false
            },
            me = me,
            people = people,
            timelines = timelines,
        )
    }
}
