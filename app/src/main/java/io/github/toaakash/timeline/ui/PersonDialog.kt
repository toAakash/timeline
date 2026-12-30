package io.github.toaakash.timeline.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.data.newUid
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.ProfileKind
import io.github.toaakash.timeline.timeline.Timeline
import java.time.LocalDate

/**
 * Makes or edits the profile of a person or an entity (F101, F141). A new one can be connected right away with a code
 * or an ID. Without one it is a dummy, which can be connected later from its own screen.
 */
@Composable
internal fun PersonDialog(
    existing: Person?,
    onDismiss: () -> Unit,
    onSave: (Person) -> Unit,
    me: Timeline? = null,
    people: List<Person> = emptyList(),
    timelines: List<Timeline> = emptyList(),
) {
    val uid = rememberSaveable { existing?.uid ?: newUid() }
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var emoji by rememberSaveable { mutableStateOf(existing?.emoji.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(existing?.note.orEmpty()) }
    var kind by rememberSaveable { mutableStateOf(existing?.kind ?: ProfileKind.Person) }
    var birthday by rememberSaveable { mutableStateOf(existing?.birthday?.toEpochDay()) }
    var photo by rememberSaveable { mutableStateOf(existing?.photo) }
    var link by remember { mutableStateOf<Link?>(null) }
    var linkValid by remember { mutableStateOf(true) }

    val edited = (existing ?: Person(uid, "")).copy(
        name = name.trim(),
        emoji = emoji.trim().ifBlank { null },
        note = note.trim().ifBlank { null },
        kind = kind,
        birthday = birthday?.let(LocalDate::ofEpochDay),
        photo = photo,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (existing == null) R.string.add_person else R.string.edit_person)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PhotoField(photo, onChange = { photo = it }) { PersonAvatar(edited) }
                if (existing == null) {
                    ConnectFields(
                        me, null, people, timelines,
                        onLink = { new ->
                            link = new
                            // The code brings the name and what it is, so nothing has to be typed.
                            when (new) {
                                is Link.Code -> {
                                    if (name.isBlank()) name = new.code.name
                                    kind = new.code.kind
                                }
                                is Link.Id -> new.timeline?.let {
                                    if (name.isBlank()) name = it.name
                                    kind = it.kind
                                }
                                null -> Unit
                            }
                        },
                        onValid = { linkValid = it },
                    )
                }
                OutlinedTextField(name, { name = it }, singleLine = true, label = { Text(stringResource(R.string.person_name)) }, modifier = Modifier.fillMaxWidth())
                SectionLabel(stringResource(R.string.kind))
                KindChips(kind) { kind = it }
                SectionLabel(stringResource(if (kind.hasBirthday) R.string.birthday else R.string.started_on))
                OptionalDateField(birthday) { birthday = it }
                OutlinedTextField(emoji, { emoji = it.take(8) }, singleLine = true, label = { Text(stringResource(R.string.card_emoji)) }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(note, { note = it }, label = { Text(stringResource(R.string.about)) }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && linkValid,
                onClick = { onSave((link?.applyTo(edited) ?: edited).copy(kind = kind)) },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
