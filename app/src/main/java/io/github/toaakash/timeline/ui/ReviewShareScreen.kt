package io.github.toaakash.timeline.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import io.github.toaakash.timeline.data.OpenedShare
import io.github.toaakash.timeline.data.SenderTrust
import io.github.toaakash.timeline.data.ShareChange
import io.github.toaakash.timeline.data.ShareChoice
import io.github.toaakash.timeline.data.ShareItem
import io.github.toaakash.timeline.data.ShareService
import io.github.toaakash.timeline.data.defaultChoice
import io.github.toaakash.timeline.data.toCard
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.ProfileId
import io.github.toaakash.timeline.timeline.parseKind
import kotlinx.coroutines.launch

/** The cards in a share file, before any of them is added (F147, F152). The user takes some, all or none. */
@Composable
internal fun ReviewShareScreen(
    share: OpenedShare,
    shares: ShareService,
    people: List<Person>,
    onSavePerson: (Person) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val from = share.manifest.from
    var choices by remember(share) { mutableStateOf(share.items.associate { it.card.uid to it.defaultChoice() }) }
    var asUid by remember(share) { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    val blocked = share.trust == SenderTrust.KeyChanged
    val groups = remember(share) { share.items.groupBy { it.change }.toSortedMap(compareBy { SHOWN_ORDER.indexOf(it) }) }

    fun choose(item: ShareItem, choice: ShareChoice) {
        choices = choices + (item.card.uid to choice)
    }

    SubScreen(stringResource(R.string.review_title, from.name), onClose) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                item(key = "from") {
                    ListCard(
                        onClick = null,
                        title = from.name,
                        lead = {
                            val kind = parseKind(from.kind)
                            share.sender?.let { PersonAvatar(it) } ?: Avatar(null, from.name.take(1).uppercase(), kind)
                        },
                    ) {
                        DetailText(ProfileId.format(from.id))
                        Text(
                            stringResource(
                                when (share.trust) {
                                    SenderTrust.Verified -> R.string.review_verified
                                    SenderTrust.Known -> R.string.review_known
                                    SenderTrust.New -> R.string.review_new
                                    SenderTrust.KeyChanged -> R.string.review_key_changed
                                },
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (blocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                if (blocked) {
                    item(key = "scan") { ScanAgain(share, onSavePerson, onClose) }
                } else {
                    item(key = "into") { Text(stringResource(R.string.review_into, share.forTimeline.name)) }
                    if (share.sender == null) {
                        item(key = "who") { Column { WhoIsThis(people.filter { it.profileId == null }, asUid) { asUid = it } } }
                    }
                }
                groups.forEach { (change, items) ->
                    item(key = "group-$change") { ListHeading("${stringResource(change.title)} (${items.size})") }
                    items(items, key = { it.card.uid }) { item ->
                        ItemRow(item, choices.getValue(item.card.uid)) { choose(item, it) }
                    }
                }
            }
            HorizontalDivider()
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                OutlinedButton(
                    enabled = !working,
                    onClick = {
                        shares.decline(share)
                        onClose()
                    },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.decline)) }
                Button(
                    enabled = !working && !blocked && choices.values.any { it != ShareChoice.Skip },
                    onClick = {
                        working = true
                        scope.launch {
                            val worked = try {
                                shares.accept(share, choices, people.firstOrNull { it.uid == asUid })
                            } finally {
                                working = false
                            }
                            Toast.makeText(context, if (worked) R.string.share_accepted else R.string.share_accept_failed, Toast.LENGTH_LONG).show()
                            if (worked) onClose()
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.accept)) }
            }
        }
    }
    if (working) WorkingDialog()
}

private val SHOWN_ORDER = listOf(ShareChange.New, ShareChange.Update, ShareChange.Conflict, ShareChange.Deleted, ShareChange.Same)

private val ShareChange.title: Int
    get() = when (this) {
        ShareChange.New -> R.string.review_group_new
        ShareChange.Update -> R.string.review_group_update
        ShareChange.Conflict -> R.string.review_group_conflict
        ShareChange.Same -> R.string.review_group_same
        ShareChange.Deleted -> R.string.review_group_deleted
    }

/** One card of the file, with a tick or, where both sides changed it, the two versions to choose from. */
@Composable
private fun ItemRow(item: ShareItem, choice: ShareChoice, onChoose: (ShareChoice) -> Unit) {
    val card = remember(item) { item.card.toCard("") }
    val on = choice != ShareChoice.Skip
    val off = if (item.change == ShareChange.Update || item.change == ShareChange.Same) ShareChoice.KeepMine else ShareChoice.Skip
    val simple = item.change == ShareChange.New || item.change == ShareChange.Update || item.change == ShareChange.Deleted
    val ticked = choice == ShareChoice.Take
    ListCard(
        onClick = if (simple) ({ onChoose(if (ticked) off else ShareChoice.Take) }) else null,
        title = listOfNotNull(card.emoji, card.title).joinToString(" "),
        trail = if (simple) ({ Checkbox(checked = ticked, onCheckedChange = null) }) else null,
    ) {
        DetailText(card.dateText())
        card.notes?.let { DetailText(it) }
        val extras = listOfNotNull(
            card.images.size.takeIf { it > 0 }?.let { pluralText(R.plurals.photo_count, it) },
            card.voiceNotes.size.takeIf { it > 0 }?.let { pluralText(R.plurals.voice_count, it) },
            card.place?.let { stringResource(R.string.in_place, it) },
        )
        if (extras.isNotEmpty()) DetailText(extras.joinToString(" · "))
        if (item.newSides) DetailText(stringResource(R.string.review_new_side))
        if (item.change == ShareChange.Conflict) {
            item.local?.let { mine ->
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                DetailText(stringResource(R.string.review_mine, listOfNotNull(mine.emoji, mine.title).joinToString(" "), mine.dateText()))
                mine.notes?.let { DetailText(it) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(on && !ticked, { onChoose(ShareChoice.KeepMine) }, { Text(stringResource(R.string.keep_mine)) })
                FilterChip(ticked, { onChoose(ShareChoice.Take) }, { Text(stringResource(R.string.use_theirs)) })
            }
        }
    }
}

/** For a sender with a new key: only a scan from their phone shows that it is still them. */
@Composable
private fun ScanAgain(share: OpenedShare, onSavePerson: (Person) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scan = rememberCodeScanner { text ->
        val link = Link.parse(text, scanned = true, emptyList()) as? Link.Code
        val sender = share.sender
        if (link == null || sender == null || link.code.id != share.manifest.from.id) {
            Toast.makeText(context, if (link == null) R.string.code_bad else R.string.code_other, Toast.LENGTH_LONG).show()
        } else {
            onSavePerson(link.applyTo(sender))
            onBack()
        }
    }
    IconTextButton(R.drawable.ic_qr, stringResource(R.string.scan_code), scan)
}
