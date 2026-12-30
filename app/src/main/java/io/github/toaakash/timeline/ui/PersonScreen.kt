package io.github.toaakash.timeline.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import io.github.toaakash.timeline.Library
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.Relation
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.lastShared
import io.github.toaakash.timeline.timeline.sharedStory

/**
 * The page of a person or an entity (F103, F144): who they are, whether they are connected, what they are to the owner
 * of the open timeline, and every moment together, from both sides where there are two (F154).
 */
@Composable
internal fun PersonScreen(
    person: Person,
    me: Timeline,
    library: Library,
    timelines: List<Timeline>,
    onOpenCard: (Card) -> Unit,
    onShowOnTimeline: () -> Unit,
    onOpenTimeline: (Timeline) -> Unit,
    onShare: (() -> Unit)?,
    onRelation: (Relation?) -> Unit,
    onSave: (Person) -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var connecting by rememberSaveable { mutableStateOf(false) }
    var relating by rememberSaveable { mutableStateOf(false) }
    val story = remember(person, me, library.cards, library.people, timelines) {
        sharedStory(me, person, library.cards, library.people, timelines)
    }
    val names = remember(timelines) { timelines.associate { it.id to it.name } }
    val theirs = timelines.firstOrNull { it.profileId == person.profileId }
    val relation = library.relations.firstOrNull { it.timelineId == me.id && it.personUid == person.uid }?.relation
    val isMe = person.profileId == me.profileId
    SubScreen(
        title = person.name,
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
            item(key = "header") {
                ProfileHeader(person.kind, person.name, person.birthday, person.note) { PersonAvatar(person, 96.dp) }
            }
            item(key = "id") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    person.profileId?.let { IdRow(it) }
                    Text(
                        stringResource(
                            when {
                                theirs != null -> R.string.id_here
                                person.profileId == null -> R.string.id_none
                                person.key == null -> R.string.id_no_key
                                !person.keyVerified -> R.string.id_not_scanned
                                else -> R.string.id_connected
                            },
                        ),
                    )
                    lastShared(person.uid, library.shareHistory)?.let { DetailText(stringResource(R.string.last_shared, it.dayText())) }
                }
            }
            item(key = "actions") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Someone whose timeline is on this phone needs no file, unless they are on another phone too.
                    if (onShare != null && !isMe && (theirs == null || person.canReceive)) IconTextButton(R.drawable.ic_share, stringResource(R.string.share_cards), onShare)
                    if (theirs != null && theirs.id != me.id) {
                        IconTextButton(R.drawable.ic_timeline, stringResource(R.string.open_their_timeline)) { onOpenTimeline(theirs) }
                    }
                    if (!isMe && theirs == null && !(person.canReceive && person.keyVerified)) {
                        IconTextButton(R.drawable.ic_qr, stringResource(R.string.connect)) { connecting = true }
                    }
                    if (!isMe) {
                        IconTextButton(R.drawable.ic_tree, relation?.let { stringResource(it.label) } ?: stringResource(R.string.relation)) { relating = true }
                    }
                    if (person.profileId != null && theirs == null) {
                        TextButton(onClick = { onSave(person.copy(profileId = null, key = null, keyVerified = false)) }) {
                            Text(stringResource(R.string.disconnect))
                        }
                    }
                }
            }
            if (story.isEmpty()) {
                item(key = "empty") { Text(stringResource(R.string.person_no_cards, person.name)) }
            } else {
                item(key = "story") {
                    ListHeading(stringResource(if (person.profileId != null) R.string.shared_story else R.string.your_moments))
                    TextButton(onClick = onShowOnTimeline) { Text(stringResource(R.string.show_on_timeline)) }
                }
            }
            items(story, key = { it.id }) { card ->
                CardRow(
                    card = card,
                    onClick = { onOpenCard(card) },
                    timelineName = if (card.origin != null && card.origin == person.profileId) {
                        stringResource(R.string.from_person, person.name)
                    } else {
                        names[card.timelineId]
                    },
                )
            }
        }
    }
    if (editing) {
        PersonDialog(person, onDismiss = { editing = false }, onSave = {
            onSave(it)
            editing = false
        })
    }
    if (connecting) {
        ConnectDialog(
            person = person,
            me = me,
            people = library.people,
            timelines = timelines,
            onSave = {
                onSave(it)
                connecting = false
            },
            onDismiss = { connecting = false },
        )
    }
    if (relating) {
        AlertDialog(
            onDismissRequest = { relating = false },
            title = { Text(stringResource(R.string.relation_to, me.name)) },
            text = {
                RelationChips(relation) {
                    onRelation(it)
                    relating = false
                }
            },
            confirmButton = { TextButton(onClick = { relating = false }) { Text(stringResource(R.string.done)) } },
        )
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
