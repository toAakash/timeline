package io.github.toaakash.timeline.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.Library
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.ProfileKind
import io.github.toaakash.timeline.timeline.Relation
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.familyTree
import java.time.LocalDate

/** People and pets are born. Everything else starts. */
internal val ProfileKind.hasBirthday: Boolean get() = this == ProfileKind.Person || this == ProfileKind.Pet

/** Picture, name, kind and dates at the top of a profile page (F144). */
@Composable
internal fun ProfileHeader(kind: ProfileKind, name: String, start: LocalDate?, about: String?, avatar: @Composable () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
            .background(kind.color.accent().copy(alpha = 0.10f), RoundedCornerShape(24.dp))
            .padding(20.dp),
    ) {
        avatar()
        Text(name, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        val since = start?.let {
            stringResource(if (kind.hasBirthday) R.string.born_on else R.string.since_date, it.formatted("dMMMMyyyy"))
        }
        Text(
            listOfNotNull(stringResource(kind.label), since).joinToString(" · "),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        about?.let { Text(it, textAlign = TextAlign.Center) }
    }
}

/** The page of the open timeline: who or what it is about, its ID and code, and everyone in it (F140, F144, F145). */
@Composable
internal fun ProfileScreen(
    timeline: Timeline,
    library: Library,
    actions: LibraryActions,
    onOpenPerson: (Person) -> Unit,
    onOpenTree: () -> Unit,
    onBack: () -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var showCode by rememberSaveable { mutableStateOf(false) }
    val counts = remember(library.cards, timeline.id) {
        library.cards.filter { it.timelineId == timeline.id }.flatMap { it.people }.groupingBy { it }.eachCount()
    }
    val relations = remember(library.relations, timeline.id) {
        library.relations.filter { it.timelineId == timeline.id }.associate { it.personUid to it.relation }
    }
    val people = remember(library.people, counts, relations) {
        library.people.filter { it.uid in counts || it.uid in relations }
            .sortedWith(compareBy({ relations[it.uid]?.ordinal ?: Int.MAX_VALUE }, { -(counts[it.uid] ?: 0) }))
    }
    SubScreen(
        title = stringResource(R.string.profile),
        onBack = onBack,
        actions = {
            IconButton(onClick = { editing = true }) {
                Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.edit_profile))
            }
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            item(key = "header") {
                ProfileHeader(timeline.kind, timeline.name, timeline.start, timeline.about) { TimelineAvatar(timeline, 96.dp) }
            }
            item(key = "id") { IdRow(timeline.profileId) }
            item(key = "actions") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (actions.shares != null) IconTextButton(R.drawable.ic_qr, stringResource(R.string.my_code)) { showCode = true }
                    if (timeline.kind.hasBirthday || timeline.kind == ProfileKind.Family) {
                        IconTextButton(R.drawable.ic_tree, stringResource(R.string.family_tree), onOpenTree)
                    }
                }
            }
            item(key = "people") { ListHeading(stringResource(R.string.people_here)) }
            if (people.isEmpty()) item(key = "nobody") { Text(stringResource(R.string.no_people_here)) }
            items(people, key = { it.uid }) { person ->
                ListCard(onClick = { onOpenPerson(person) }, title = person.name, lead = { PersonAvatar(person) }) {
                    DetailText(
                        listOfNotNull(
                            relations[person.uid]?.let { stringResource(it.label) },
                            pluralText(R.plurals.card_count, counts[person.uid] ?: 0),
                        ).joinToString(" · "),
                    )
                }
            }
        }
    }
    if (editing) {
        ProfileDialog(timeline, onDismiss = { editing = false }, onSave = {
            actions.onSaveProfile(it)
            editing = false
        })
    }
    if (showCode) actions.shares?.let { MyCodeDialog(timeline, it, onDismiss = { showCode = false }) }
}

@Composable
internal fun IconTextButton(icon: Int, text: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick) {
        Icon(painterResource(icon), null, Modifier.padding(end = 8.dp))
        Text(text)
    }
}

@Composable
private fun ProfileDialog(timeline: Timeline, onDismiss: () -> Unit, onSave: (Timeline) -> Unit) {
    var name by rememberSaveable { mutableStateOf(timeline.name) }
    var kind by rememberSaveable { mutableStateOf(timeline.kind) }
    var about by rememberSaveable { mutableStateOf(timeline.about.orEmpty()) }
    var photo by rememberSaveable { mutableStateOf(timeline.photo) }
    var startDay by rememberSaveable { mutableLongStateOf(timeline.start.toEpochDay()) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val edited = timeline.copy(
        name = name.trim(),
        kind = kind,
        about = about.trim().ifBlank { null },
        photo = photo,
        start = LocalDate.ofEpochDay(startDay),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_profile)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PhotoField(photo, onChange = { photo = it }) { TimelineAvatar(edited) }
                OutlinedTextField(name, { name = it }, singleLine = true, label = { Text(stringResource(R.string.timeline_name)) }, modifier = Modifier.fillMaxWidth())
                SectionLabel(stringResource(R.string.kind))
                KindChips(kind) { kind = it }
                SectionLabel(stringResource(if (kind.hasBirthday) R.string.birthday else R.string.started_on))
                OutlinedButton(onClick = { picking = true }) { Text(edited.start.formatted("dMMMMyyyy")) }
                OutlinedTextField(about, { about = it }, label = { Text(stringResource(R.string.about)) }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(edited) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
    if (picking) {
        CardDatePicker(startDay, onDismiss = { picking = false }, onPicked = {
            startDay = it
            picking = false
        })
    }
}

/** The owner of the timeline with their family above, beside and below them, one row for each generation (F145). */
@Composable
internal fun FamilyTreeScreen(timeline: Timeline, library: Library, onOpenPerson: (Person) -> Unit, onBack: () -> Unit) {
    val rows = remember(library.people, library.relations, timeline.id) {
        familyTree(library.people, library.relations.filter { it.timelineId == timeline.id })
    }
    val generations = remember(rows) { (rows.keys + 0).sorted() }
    SubScreen(stringResource(R.string.family_tree), onBack) { padding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
        ) {
            generations.forEachIndexed { index, generation ->
                if (index > 0) Box(Modifier.width(2.dp).height(28.dp).background(MaterialTheme.colorScheme.outline))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(20.dp)).padding(12.dp),
                ) {
                    if (generation == 0) TreeFace(timeline.name, R.string.timeline_owner, null) { TimelineAvatar(timeline, 64.dp) }
                    rows[generation].orEmpty().forEach { (person, relation) ->
                        TreeFace(person.name, relation.label, { onOpenPerson(person) }) { PersonAvatar(person, 64.dp) }
                    }
                }
            }
            if (rows.isEmpty()) {
                Text(
                    stringResource(R.string.family_tree_empty, timeline.name),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp),
                )
            }
        }
    }
}

@Composable
private fun TreeFace(name: String, label: Int, onClick: (() -> Unit)?, avatar: @Composable () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(96.dp).clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(4.dp),
    ) {
        avatar()
        Text(name, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        Text(
            stringResource(label),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
