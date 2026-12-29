package io.github.toaakash.timeline.ui

import android.content.Intent
import android.provider.DocumentsContract
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.backup.AutoBackupJob
import io.github.toaakash.timeline.backup.AutoBackupStore
import io.github.toaakash.timeline.backup.BackupFrequency
import io.github.toaakash.timeline.backup.runAutoBackup
import kotlinx.coroutines.launch

/** How often, where to and with which password backups are made on their own (F113). */
@Composable
internal fun AutoBackupScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { AutoBackupStore(context) }
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(store.load()) }
    var settingPassword by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }

    fun changed() {
        state = store.load()
        AutoBackupJob.schedule(context)
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val access = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val old = state.folder
        val kept = runCatching { context.contentResolver.takePersistableUriPermission(uri, access) }.isSuccess
        if (!kept) {
            Toast.makeText(context, R.string.auto_backup_failed, Toast.LENGTH_LONG).show()
            return@rememberLauncherForActivityResult
        }
        if (old != null && old != uri) {
            runCatching { context.contentResolver.releasePersistableUriPermission(old, access) }
        }
        store.setFolder(uri)
        changed()
    }

    SubScreen(stringResource(R.string.auto_backup), onBack) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
        ) {
            Text(stringResource(R.string.auto_backup_hint))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BackupFrequency.entries.forEach { option ->
                    FilterChip(
                        selected = state.frequency == option,
                        onClick = {
                            store.setFrequency(option)
                            changed()
                        },
                        label = { Text(stringResource(option.label)) },
                    )
                }
            }

            val folder = state.folder
            Text(
                if (folder == null) {
                    stringResource(R.string.auto_backup_no_folder)
                } else {
                    // The id ends in the path the user knows, such as primary:Documents/Timeline.
                    val name = runCatching { DocumentsContract.getTreeDocumentId(folder).substringAfter(':') }.getOrNull()
                    stringResource(R.string.auto_backup_in, name?.ifBlank { null } ?: folder.toString())
                },
            )
            OutlinedButton(onClick = { folderPicker.launch(folder) }) {
                Text(stringResource(if (folder == null) R.string.auto_backup_folder else R.string.auto_backup_change_folder))
            }

            Text(stringResource(if (state.hasPassword) R.string.auto_backup_protected else R.string.auto_backup_open))
            OutlinedButton(onClick = {
                if (state.hasPassword) {
                    store.setPassword(null)
                    changed()
                } else {
                    settingPassword = true
                }
            }) {
                Text(stringResource(if (state.hasPassword) R.string.auto_backup_remove_password else R.string.auto_backup_set_password))
            }

            Text(
                state.lastAt?.let {
                    stringResource(R.string.auto_backup_last, DateUtils.formatDateTime(context, it, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_YEAR))
                } ?: stringResource(R.string.auto_backup_never),
            )
            if (!state.lastWorked) {
                Text(stringResource(R.string.auto_backup_failed), color = MaterialTheme.colorScheme.error)
            }
            Button(
                enabled = folder != null && !running,
                onClick = {
                    running = true
                    scope.launch {
                        try {
                            runAutoBackup(context.applicationContext)
                        } finally {
                            running = false
                            state = store.load()
                        }
                    }
                },
            ) { Text(stringResource(if (running) R.string.working else R.string.auto_backup_now)) }
        }
    }

    if (settingPassword) {
        var password by remember { mutableStateOf("") }
        var repeated by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { settingPassword = false },
            title = { Text(stringResource(R.string.auto_backup_set_password)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NewPasswordFields(password, repeated, { password = it }, { repeated = it }, stringResource(R.string.password))
                }
            },
            confirmButton = {
                TextButton(
                    enabled = password.isNotEmpty() && password == repeated,
                    onClick = {
                        store.setPassword(password)
                        settingPassword = false
                        changed()
                    },
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { settingPassword = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}
