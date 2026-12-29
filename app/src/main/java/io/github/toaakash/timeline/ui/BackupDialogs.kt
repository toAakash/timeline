package io.github.toaakash.timeline.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.data.BundleFile
import io.github.toaakash.timeline.data.ImportConflict
import io.github.toaakash.timeline.data.TimelineBundle

@Composable
internal fun PasswordField(value: String, onChange: (String) -> Unit, label: String, isNumber: Boolean = false, isError: Boolean = false) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        isError = isError,
        label = { Text(label) },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isNumber) KeyboardType.NumberPassword else KeyboardType.Password,
            autoCorrectEnabled = false,
        ),
    )
}

/** A password typed twice. Passwords are never saved with the screen, so they are gone after a rotation. */
@Composable
internal fun NewPasswordFields(first: String, second: String, onFirst: (String) -> Unit, onSecond: (String) -> Unit, label: String) {
    PasswordField(first, onFirst, label)
    if (first.isNotEmpty()) {
        PasswordField(second, onSecond, stringResource(R.string.password_repeat), isError = second.isNotEmpty() && first != second)
        Text(
            text = stringResource(if (second.isNotEmpty() && first != second) R.string.password_differs else R.string.password_lost),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** What to export, and an optional password for the file (F22, F112). */
@Composable
internal fun ExportDialog(currentName: String, onDismiss: () -> Unit, onExport: (all: Boolean, password: String?) -> Unit) {
    var password by remember { mutableStateOf("") }
    var repeated by remember { mutableStateOf("") }
    val ready = password == repeated
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.export)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                Text(stringResource(R.string.export_warning))
                Text(stringResource(R.string.export_contents_all))
                NewPasswordFields(
                    first = password,
                    second = repeated,
                    onFirst = {
                        password = it
                        if (it.isEmpty()) repeated = ""
                    },
                    onSecond = { repeated = it },
                    label = stringResource(R.string.password_optional),
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onExport(false, password.ifEmpty { null }) }, enabled = ready) {
                    Text(stringResource(R.string.export_this, currentName))
                }
                TextButton(onClick = { onExport(true, password.ifEmpty { null }) }, enabled = ready) {
                    Text(stringResource(R.string.export_all))
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Asks for the password of a protected backup. */
@Composable
internal fun ImportPasswordDialog(wrong: Boolean, onDismiss: () -> Unit, onOpen: (String) -> Unit) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.import_preview_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(if (wrong) R.string.password_wrong else R.string.password_needed))
                PasswordField(password, { password = it }, stringResource(R.string.password), isError = wrong && password.isEmpty())
            }
        },
        confirmButton = {
            TextButton(onClick = { onOpen(password) }, enabled = password.isNotEmpty()) { Text(stringResource(R.string.open)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Shows while a big export or import runs. It can't be closed, because the work goes on anyway. */
@Composable
internal fun WorkingDialog() {
    AlertDialog(
        onDismissRequest = {},
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.working))
                LinearProgressIndicator()
            }
        },
        confirmButton = {},
    )
}

@Composable
internal fun ImportPreviewDialog(
    file: BundleFile,
    hasConflict: Boolean,
    onDismiss: () -> Unit,
    onImport: (ImportConflict) -> Unit,
) {
    val preview = remember(file) { TimelineBundle.preview(file) }
    val small = MaterialTheme.typography.bodySmall
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.import_preview_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(preview.timelineNames.joinToString(", ").ifBlank { "–" })
                Text(stringResource(R.string.import_card_count, preview.cardCount), style = small)
                Text(
                    stringResource(R.string.import_contents, preview.photoCount, preview.voiceCount, preview.journalCount),
                    style = small,
                )
                if (preview.earliest != null && preview.latest != null) {
                    Text("${preview.earliest.formatted("dMMMyyyy")} – ${preview.latest.formatted("dMMMyyyy")}", style = small)
                }
                if (hasConflict) {
                    Text(stringResource(R.string.import_conflict), style = small, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onImport(ImportConflict.KeepBoth) }) {
                    Text(stringResource(if (hasConflict) R.string.import_keep_both else R.string.import_bundle))
                }
                if (hasConflict) {
                    TextButton(onClick = { onImport(ImportConflict.Replace) }) { Text(stringResource(R.string.import_replace)) }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
