package io.github.toaakash.timeline.ui

import android.Manifest
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.Library
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.data.ShareService
import io.github.toaakash.timeline.reminders.Reminders
import io.github.toaakash.timeline.reminders.ShareReminders
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.lastShared
import io.github.toaakash.timeline.timeline.newSince
import java.io.File
import kotlinx.coroutines.launch

/** Everything about sharing in one place: connect, receive, send, and what went back and forth (F142-F155). */
@Composable
internal fun SharingScreen(
    timeline: Timeline,
    library: Library,
    shares: ShareService,
    waiting: List<File>,
    onSavePerson: (Person) -> Unit,
    onShareWith: (Person) -> Unit,
    onShareGroup: () -> Unit,
    onReceiveNearby: (() -> Unit)?,
    onOpenUri: (Uri) -> Unit,
    onOpenWaiting: (File) -> Unit,
    onOpenPerson: (Person) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showCode by rememberSaveable { mutableStateOf(false) }
    // A code that was scanned and still needs a name or a match.
    var connecting by rememberSaveable { mutableStateOf(false) }
    var reminding by remember { mutableStateOf(ShareReminders.isOn(context)) }
    val connected = remember(library.people) { library.people.filter { it.profileId != null } }
    val names = remember(library.people) { library.people.associateBy { it.uid } }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) onOpenUri(uri) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (!allowed) Toast.makeText(context, R.string.reminder_blocked, Toast.LENGTH_LONG).show()
    }

    SubScreen(stringResource(R.string.sharing), onBack) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            item(key = "actions") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconTextButton(R.drawable.ic_qr, stringResource(R.string.my_code)) { showCode = true }
                    IconTextButton(R.drawable.ic_person, stringResource(R.string.connect_someone)) { connecting = true }
                    if (onReceiveNearby != null) IconTextButton(R.drawable.ic_nearby, stringResource(R.string.receive_nearby), onReceiveNearby)
                    IconTextButton(R.drawable.ic_import, stringResource(R.string.open_share_file)) { picker.launch(arrayOf("*/*")) }
                }
            }
            if (waiting.isNotEmpty()) {
                item(key = "waiting") { ListHeading(stringResource(R.string.waiting_for_you)) }
                items(waiting, key = { it.name }) { file ->
                    ListCard(onClick = { onOpenWaiting(file) }, title = stringResource(R.string.waiting_file)) {
                        DetailText(file.lastModified().dayText())
                    }
                }
            }
            item(key = "group") {
                ListCard(onClick = onShareGroup, title = stringResource(R.string.share_group)) {
                    DetailText(stringResource(R.string.share_group_hint))
                }
            }
            item(key = "connected") { ListHeading(stringResource(R.string.connected_people)) }
            if (connected.isEmpty()) item(key = "nobody") { Text(stringResource(R.string.connected_people_empty)) }
            items(connected, key = { "person-${it.uid}" }) { person ->
                val last = lastShared(person.uid, library.shareHistory)
                val fresh = remember(library.cards, library.shared, person.uid) {
                    newSince(person.uid, library.cards.filter { person.uid in it.people && !it.isPrivate }, library.shared).size
                }
                ListCard(
                    onClick = { if (person.canReceive) onShareWith(person) else onOpenPerson(person) },
                    title = person.name,
                    lead = { PersonAvatar(person) },
                ) {
                    DetailText(last?.let { stringResource(R.string.last_shared, it.dayText()) } ?: stringResource(R.string.never_shared))
                    if (fresh > 0) DetailText(pluralText(R.plurals.new_cards, fresh))
                }
            }
            item(key = "reminder") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(value = reminding, role = Role.Switch) { on ->
                        reminding = on
                        ShareReminders.setOn(context, on)
                        if (on && !Reminders.canNotify(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        scope.launch { Reminders.sync(context.applicationContext) }
                    },
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.sync_reminder))
                        DetailText(stringResource(R.string.sync_reminder_hint))
                    }
                    Switch(checked = reminding, onCheckedChange = null, modifier = Modifier.padding(start = 16.dp))
                }
            }
            item(key = "history") { ListHeading(stringResource(R.string.history)) }
            if (library.shareHistory.isEmpty()) item(key = "no-history") { Text(stringResource(R.string.history_empty)) }
            items(library.shareHistory.take(MAX_HISTORY)) { event ->
                val name = names[event.personUid]?.name ?: return@items
                ListCard(
                    onClick = null,
                    title = stringResource(if (event.sent) R.string.history_sent else R.string.history_received, name),
                ) { DetailText("${event.at.dayText()} · ${pluralText(R.plurals.card_count, event.cards)}") }
            }
        }
    }
    if (showCode) MyCodeDialog(timeline, shares, onDismiss = { showCode = false })
    if (connecting) ConnectSomeoneDialog(timeline, library.people, onSavePerson, onDismiss = { connecting = false })
}

private const val MAX_HISTORY = 100
