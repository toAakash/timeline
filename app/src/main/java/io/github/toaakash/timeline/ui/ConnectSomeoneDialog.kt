package io.github.toaakash.timeline.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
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
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.connectedTo

/**
 * Connects whoever a scanned or pasted code belongs to: someone who is known already and has a new key, a dummy that
 * keeps its cards (F143), or someone new.
 */
@Composable
internal fun ConnectSomeoneDialog(me: Timeline, people: List<Person>, onSave: (Person) -> Unit, onDismiss: () -> Unit) {
    var link by remember { mutableStateOf<Link.Code?>(null) }
    var asUid by rememberSaveable { mutableStateOf<String?>(null) }
    val known = people.firstOrNull { it.profileId == link?.code?.id && link != null }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.connect_someone)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Without the known people, so that a new key for one of them is welcome.
                ConnectFields(me, null, emptyList(), emptyList(), onLink = { link = it as? Link.Code }, onValid = {})
                if (link != null && known == null) {
                    WhoIsThis(people.filter { it.profileId == null }, asUid, onSelect = { asUid = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = link != null,
                onClick = {
                    link?.let { (code, scanned) ->
                        val person = known ?: people.firstOrNull { it.uid == asUid } ?: Person(newUid(), code.name)
                        onSave(person.connectedTo(code, scanned))
                    }
                    onDismiss()
                },
            ) { Text(stringResource(R.string.connect)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Asks whether a newly connected person is one of the [dummies] on this phone. */
@Composable
internal fun WhoIsThis(dummies: List<Person>, selected: String?, onSelect: (String?) -> Unit) {
    if (dummies.isEmpty()) return
    SectionLabel(stringResource(R.string.review_who))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected == null, onClick = { onSelect(null) }, label = { Text(stringResource(R.string.review_someone_new)) })
        dummies.forEach { person ->
            FilterChip(selected == person.uid, onClick = { onSelect(person.uid) }, label = { Text(person.label()) })
        }
    }
}
