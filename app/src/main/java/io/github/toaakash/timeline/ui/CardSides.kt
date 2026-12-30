package io.github.toaakash.timeline.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import io.github.toaakash.timeline.timeline.CardSide
import io.github.toaakash.timeline.timeline.Timeline

/** What each person added to a shared card, with a way for the user to add their own words and photos (F156). */
@Composable
internal fun CardSides(sides: List<CardSide>, me: Timeline, onSave: (CardSide) -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    val mine = sides.firstOrNull { it.profileId == me.profileId }
    Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (sides.isNotEmpty()) Text(stringResource(R.string.sides), style = MaterialTheme.typography.labelLarge)
        sides.filterNot { it.isEmpty }.forEach { side ->
            Surface(
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(side.name, style = MaterialTheme.typography.titleSmall)
                    if (side.note.isNotBlank()) Text(side.note, style = MaterialTheme.typography.bodyMedium)
                    if (side.images.isNotEmpty()) PhotoStrip(side.images)
                }
            }
        }
        TextButton(onClick = { editing = true }) {
            Text(stringResource(if (mine == null) R.string.add_side else R.string.edit_side))
        }
    }
    if (editing) {
        SideDialog(mine, onDismiss = { editing = false }, onSave = { note, images ->
            onSave(CardSide(me.profileId, me.name, note, images, System.currentTimeMillis()))
            editing = false
        })
    }
}

@Composable
private fun SideDialog(mine: CardSide?, onDismiss: () -> Unit, onSave: (String, List<String>) -> Unit) {
    var note by rememberSaveable { mutableStateOf(mine?.note.orEmpty()) }
    var images by rememberSaveable { mutableStateOf(ArrayList(mine?.images.orEmpty())) }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (mine == null) R.string.add_side else R.string.edit_side)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(note, { note = it }, label = { Text(stringResource(R.string.side_note)) }, modifier = Modifier.fillMaxWidth())
                PhotosEditor(
                    images = images,
                    onAdd = { images = ArrayList(images + it) },
                    onRemove = { name -> images = ArrayList(images - name) },
                    onBusy = { busy = it },
                )
                DetailText(stringResource(R.string.side_hint))
            }
        },
        confirmButton = { TextButton(enabled = !busy, onClick = { onSave(note.trim(), images.toList()) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
