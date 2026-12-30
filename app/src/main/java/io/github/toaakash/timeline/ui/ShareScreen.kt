package io.github.toaakash.timeline.ui

import android.content.Intent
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import io.github.toaakash.timeline.Library
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.data.PreparedShare
import io.github.toaakash.timeline.data.ShareService
import io.github.toaakash.timeline.share.NearbyShare
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.ShareOptions
import io.github.toaakash.timeline.timeline.ShareRange
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.cardsFor
import io.github.toaakash.timeline.timeline.inRange
import io.github.toaakash.timeline.timeline.lastShared
import io.github.toaakash.timeline.timeline.taggedOn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.launch

private enum class RangeChoice { SinceLast, All, Dates }

/**
 * Picks what goes to [person], or to everyone tagged when it is null (F146-F149, F155): the range, single cards and what
 * to leave out. The cards then go straight to a nearby phone or into a locked file.
 */
@Composable
internal fun ShareScreen(
    person: Person?,
    open: Timeline,
    timelines: List<Timeline>,
    library: Library,
    today: LocalDate,
    shares: ShareService,
    nearby: NearbyShare?,
    locked: Boolean,
    onSavePerson: (Person) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun candidates(timeline: Timeline): List<Card> =
        if (person != null) cardsFor(person, timeline.id, library.cards)
        else library.cards.filter { it.timelineId == timeline.id && it.people.isNotEmpty() && !it.isPrivate }

    // A person can be on the cards of several timelines, but a share comes from one of them.
    val possible = remember(library.cards, person?.uid, timelines) { timelines.filter { candidates(it).isNotEmpty() } }
    var fromId by rememberSaveable { mutableStateOf(open.id) }
    val from = possible.firstOrNull { it.id == fromId } ?: possible.firstOrNull() ?: open

    val last = remember(library.shareHistory, person?.uid) { person?.let { lastShared(it.uid, library.shareHistory) } }
    val lastDay = last?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }
    var choice by rememberSaveable { mutableStateOf(if (last != null) RangeChoice.SinceLast else RangeChoice.All) }
    var fromDay by rememberSaveable { mutableLongStateOf((lastDay ?: today.minusMonths(1)).toEpochDay()) }
    var toDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var pickingStart by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var tag by rememberSaveable { mutableStateOf<String?>(null) }
    // Unticked ones are kept, not ticked ones, so that another range starts with everything on.
    var unticked by rememberSaveable { mutableStateOf(ArrayList<String>()) }
    var photos by rememberSaveable { mutableStateOf(true) }
    var voice by rememberSaveable { mutableStateOf(true) }
    var notes by rememberSaveable { mutableStateOf(true) }
    var places by rememberSaveable { mutableStateOf(false) }
    var notTo by rememberSaveable { mutableStateOf(ArrayList<String>()) }
    var preparing by remember { mutableStateOf(false) }
    var sendingNearby by remember { mutableStateOf<PreparedShare?>(null) }
    var asking by remember { mutableStateOf<PreparedShare?>(null) }

    val range = when (choice) {
        RangeChoice.SinceLast -> ShareRange.SinceLast
        RangeChoice.All -> ShareRange.Everything
        RangeChoice.Dates -> ShareRange.Dates(LocalDate.ofEpochDay(minOf(fromDay, toDay)), LocalDate.ofEpochDay(maxOf(fromDay, toDay)))
    }
    val inRange = remember(library.cards, library.shared, from.id, range, person?.uid) {
        inRange(range, person?.uid, candidates(from), library.shared).sortedByDescending { it.start.date }
    }
    val tags = remember(inRange) { inRange.flatMap { it.tags }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }.take(MAX_TAGS) }
    val shown = if (tag in tags) inRange.filter { tag in it.tags } else inRange
    val chosen = shown.filter { it.uid !in unticked }
    val tagged = if (person != null) listOf(person) else taggedOn(chosen, library.people).filter { it.profileId != from.profileId }
    val able = tagged.filter { it.canReceive }
    val recipients = able.filter { it.uid !in notTo }

    fun prepare(then: (PreparedShare) -> Unit) = scope.launch {
        preparing = true
        val share = try {
            shares.prepare(from, recipients, chosen, ShareOptions(photos, voice, notes, places))
        } catch (_: java.io.IOException) {
            null
        } finally {
            preparing = false
        }
        if (share == null) Toast.makeText(context, R.string.share_failed, Toast.LENGTH_LONG).show() else then(share)
    }

    // The share sheet can't tell whether anything was sent, so the user does.
    var sent by remember { mutableStateOf<PreparedShare?>(null) }
    val sheet = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        asking = sent
        sent = null
    }

    SubScreen(
        title = person?.let { stringResource(R.string.share_with, it.name) } ?: stringResource(R.string.share_group),
        onBack = onBack,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                if (person != null && !person.canReceive) {
                    item(key = "connect") { ScanFirst(person, onSavePerson) }
                }
                item(key = "from") {
                    if (possible.size < 2) {
                        Text(stringResource(R.string.share_from, from.name))
                    } else {
                        SectionLabel(stringResource(R.string.share_from_which))
                        Chips(possible, { it.name }, { it.id == from.id }) { fromId = it.id }
                    }
                }
                item(key = "range") {
                    SectionLabel(stringResource(R.string.share_which))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (lastDay != null) {
                            FilterChip(choice == RangeChoice.SinceLast, { choice = RangeChoice.SinceLast }, {
                                Text(stringResource(R.string.range_since, lastDay.formatted("dMMMyyyy")))
                            })
                        }
                        FilterChip(choice == RangeChoice.All, { choice = RangeChoice.All }, { Text(stringResource(R.string.range_all)) })
                        FilterChip(choice == RangeChoice.Dates, { choice = RangeChoice.Dates }, { Text(stringResource(R.string.range_dates)) })
                    }
                    when (choice) {
                        RangeChoice.SinceLast -> DetailText(stringResource(R.string.range_since_hint))
                        RangeChoice.All -> Unit
                        RangeChoice.Dates -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { pickingStart = true }) {
                                Text(stringResource(R.string.range_from, LocalDate.ofEpochDay(fromDay).formatted("dMMMyyyy")))
                            }
                            OutlinedButton(onClick = { pickingStart = false }) {
                                Text(stringResource(R.string.range_to, LocalDate.ofEpochDay(toDay).formatted("dMMMyyyy")))
                            }
                        }
                    }
                }
                if (tags.isNotEmpty()) {
                    item(key = "tags") {
                        SectionLabel(stringResource(R.string.with_tag))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(tag !in tags, { tag = null }, { Text(stringResource(R.string.any_tag)) })
                            tags.forEach { name -> FilterChip(tag == name, { tag = name }, { Text("#$name") }) }
                        }
                    }
                }
                item(key = "include") {
                    SectionLabel(stringResource(R.string.share_include))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(photos, { photos = !photos }, { Text(stringResource(R.string.include_photos)) })
                        FilterChip(voice, { voice = !voice }, { Text(stringResource(R.string.include_voice)) })
                        FilterChip(notes, { notes = !notes }, { Text(stringResource(R.string.include_notes)) })
                        FilterChip(places, { places = !places }, { Text(stringResource(R.string.include_places)) })
                    }
                }
                if (person == null && tagged.isNotEmpty()) {
                    item(key = "to") {
                        SectionLabel(stringResource(R.string.share_to))
                        Chips(able, { it.label() }, { it.uid !in notTo }) { one ->
                            notTo = ArrayList(if (one.uid in notTo) notTo - one.uid else notTo + one.uid)
                        }
                        if (able.isNotEmpty()) DetailText(stringResource(R.string.share_group_all))
                        val unable = tagged - able.toSet()
                        if (unable.isNotEmpty()) {
                            Text(
                                stringResource(R.string.not_connected_yet, unable.joinToString { it.name }),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                item(key = "count") {
                    Row {
                        ListHeading(pluralText(R.plurals.card_count, chosen.size), Modifier.weight(1f))
                        val all = chosen.size == shown.size
                        if (shown.isNotEmpty()) {
                            TextButton(onClick = {
                                val uids = shown.map { it.uid }.toSet()
                                unticked = ArrayList(if (all) unticked + uids else unticked.filter { it !in uids })
                            }) { Text(stringResource(if (all) R.string.select_none else R.string.select_all)) }
                        }
                    }
                }
                if (shown.isEmpty()) {
                    item(key = "empty") {
                        Text(stringResource(if (possible.isEmpty()) R.string.share_nothing else R.string.share_nothing_range))
                    }
                }
                items(shown, key = { it.id }) { card ->
                    val on = card.uid !in unticked
                    CardRow(
                        card = card,
                        onClick = { unticked = ArrayList(if (on) unticked + card.uid else unticked - card.uid) },
                        trail = { Checkbox(checked = on, onCheckedChange = null) },
                    )
                }
            }
            HorizontalDivider()
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                DetailText(stringResource(R.string.share_locked_note))
                val ready = recipients.isNotEmpty() && chosen.isNotEmpty() && !preparing
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (nearby != null) {
                        Button(enabled = ready, onClick = { prepare { sendingNearby = it } }, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.send_nearby))
                        }
                    }
                    OutlinedButton(
                        enabled = ready,
                        onClick = {
                            prepare { share ->
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.share", share.file)
                                val send = Intent(Intent.ACTION_SEND).setType("application/octet-stream")
                                    .putExtra(Intent.EXTRA_STREAM, uri)
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                send.clipData = android.content.ClipData.newRawUri(null, uri)
                                sent = share
                                sheet.launch(Intent.createChooser(send, null))
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.send_file)) }
                }
            }
        }
    }

    pickingStart?.let { start ->
        CardDatePicker(
            initialEpochDay = if (start) fromDay else toDay,
            onDismiss = { pickingStart = null },
            onPicked = {
                if (start) fromDay = it else toDay = it
                pickingStart = null
            },
        )
    }
    if (preparing && !locked) WorkingDialog()
    if (nearby != null) sendingNearby?.let { NearbyDialog(nearby, from, it, onReceived = {}, onDismiss = { sendingNearby = null }) }
    // Coming back from another app can lock this one, and nothing may open over the lock.
    asking?.takeIf { !locked }?.let { share ->
        AlertDialog(
            onDismissRequest = { asking = null },
            title = { Text(stringResource(R.string.sent_question)) },
            text = { Text(stringResource(R.string.sent_question_text)) },
            confirmButton = {
                TextButton(onClick = {
                    asking = null
                    scope.launch {
                        shares.markSent(share)
                        onBack()
                    }
                }) { Text(stringResource(R.string.sent_yes)) }
            },
            dismissButton = { TextButton(onClick = { asking = null }) { Text(stringResource(R.string.sent_no)) } },
        )
    }
}

private const val MAX_TAGS = 12

@Composable
private fun ScanFirst(person: Person, onSavePerson: (Person) -> Unit) {
    val context = LocalContext.current
    val scan = rememberCodeScanner { text ->
        val link = Link.parse(text, scanned = true, emptyList()) as? Link.Code
        when {
            link == null -> Toast.makeText(context, R.string.code_bad, Toast.LENGTH_LONG).show()
            // Someone who has an ID already must not turn into somebody else by accident.
            person.profileId != null && person.profileId != link.code.id -> Toast.makeText(context, R.string.code_other, Toast.LENGTH_LONG).show()
            else -> onSavePerson(link.applyTo(person))
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.share_scan_first, person.name))
        IconTextButton(R.drawable.ic_qr, stringResource(R.string.scan_code), scan)
    }
}

@Composable
private fun <T> Chips(options: List<T>, name: (T) -> String, selected: (T) -> Boolean, onClick: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option -> FilterChip(selected(option), { onClick(option) }, { Text(name(option)) }) }
    }
}
