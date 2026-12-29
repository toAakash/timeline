package io.github.toaakash.timeline.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.JournalEntry
import io.github.toaakash.timeline.timeline.Mood
import io.github.toaakash.timeline.timeline.promptIndex
import java.time.LocalDate
import java.time.YearMonth

/** The Journal tab: today's question on top, then every entry by month, newest first (F94, F95). */
@Composable
internal fun JournalScreen(
    entries: List<JournalEntry>,
    today: LocalDate,
    onOpen: (JournalEntry) -> Unit,
    onWrite: (prompt: String?) -> Unit,
    onOpenMoods: () -> Unit,
) {
    val prompts = stringArrayResource(R.array.journal_prompts)
    var skip by rememberSaveable { mutableIntStateOf(0) }
    val prompt = prompts[promptIndex(today, prompts.size, skip)]
    val months = remember(entries) { entries.groupBy { YearMonth.from(it.date) } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "prompt") {
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(stringResource(R.string.journal_today))
                    Text(prompt, style = MaterialTheme.typography.titleLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onWrite(prompt) }) { Text(stringResource(R.string.journal_write)) }
                        TextButton(onClick = { skip++ }) { Text(stringResource(R.string.journal_another)) }
                    }
                }
            }
        }
        item(key = "moods") {
            OutlinedButton(onClick = onOpenMoods) { Text(stringResource(R.string.mood_year)) }
        }
        if (entries.isEmpty()) {
            item(key = "empty") { Text(stringResource(R.string.journal_empty), Modifier.padding(vertical = 16.dp)) }
        }
        months.forEach { (month, inMonth) ->
            item(key = "month-$month") { ListHeading(month.atDay(1).formatted("MMMMyyyy")) }
            items(inMonth, key = { "entry-${it.id}" }) { EntryRow(it, onClick = { onOpen(it) }) }
        }
    }
}

/** A journal entry in a list. */
@Composable
internal fun EntryRow(entry: JournalEntry, onClick: () -> Unit) {
    ListCard(
        onClick = onClick,
        title = entry.date.formatted("EEEdMMMyyyy"),
        lead = {
            LeadPicture(entry.images.firstOrNull(), entry.mood?.emoji ?: entry.date.dayOfMonth.toString(), MaterialTheme.colorScheme.primary)
        },
    ) {
        if (entry.text.isNotBlank()) {
            Text(entry.text, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        val extras = listOfNotNull(
            entry.mood?.let { stringResource(it.label) },
            entry.images.size.takeIf { it > 0 }?.let { stringResource(R.string.photos) + ": $it" },
            entry.voiceNotes.size.takeIf { it > 0 }?.let { stringResource(R.string.voice_notes) + ": $it" },
        )
        if (extras.isNotEmpty()) DetailText(extras.joinToString(" · "))
    }
}

/**
 * Writes or changes a journal entry. Going back saves, so nothing written is ever lost by leaving; an
 * entry with nothing in it is not kept. [onToCard] is offered once there is something to make a card of.
 */
@Composable
internal fun JournalEditor(
    initial: JournalEntry,
    onSave: (JournalEntry) -> Unit,
    onDelete: () -> Unit,
    onToCard: (JournalEntry) -> Unit,
    onClose: () -> Unit,
) {
    val isNew = initial.id == 0L
    var epochDay by rememberSaveable { mutableLongStateOf(initial.date.toEpochDay()) }
    var text by rememberSaveable { mutableStateOf(initial.text) }
    var mood by rememberSaveable { mutableStateOf(initial.mood) }
    var prompt by rememberSaveable { mutableStateOf(initial.prompt) }
    var images by rememberSaveable { mutableStateOf(ArrayList(initial.images)) }
    var voice by rememberSaveable { mutableStateOf(ArrayList(initial.voiceNotes)) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var photosBusy by remember { mutableStateOf(false) }
    var voiceBusy by remember { mutableStateOf(false) }
    val busy = photosBusy || voiceBusy
    val store = rememberImageStore()
    val audio = rememberAudioStore()

    val current = initial.copy(
        date = LocalDate.ofEpochDay(epochDay),
        text = text.trim(),
        mood = mood,
        prompt = prompt,
        images = images.toList(),
        voiceNotes = voice.toList(),
    )

    fun saveIfChanged() {
        when {
            // Emptied out on purpose: that is what the trash is for.
            current.isBlank && !isNew -> onDelete()
            current.isBlank || current == initial -> Unit
            else -> {
                initial.images.filterNot { it in images }.forEach(store::delete)
                initial.voiceNotes.filterNot { it in voice }.forEach(audio::delete)
                onSave(current)
            }
        }
    }

    val finish = {
        if (!busy) {
            saveIfChanged()
            onClose()
        }
    }
    SubScreen(
        title = stringResource(if (isNew) R.string.journal_new else R.string.journal_edit),
        onBack = finish,
        actions = {
            if (!isNew) {
                IconButton(onClick = {
                    onDelete()
                    onClose()
                }, enabled = !busy) { Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete)) }
            }
            TextButton(onClick = finish, enabled = !busy) { Text(stringResource(R.string.save)) }
        },
    ) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().padding(padding).imePadding()
                .verticalScroll(rememberScrollState()).padding(16.dp),
        ) {
            OutlinedButton(onClick = { picking = true }) { Text(LocalDate.ofEpochDay(epochDay).formatted("EEEEdMMMMyyyy")) }

            SectionLabel(stringResource(R.string.journal_mood))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Mood.entries.forEach { option ->
                    FilterChip(
                        selected = mood == option,
                        onClick = { mood = if (mood == option) null else option },
                        label = { Text("${option.emoji} ${stringResource(option.label)}") },
                    )
                }
            }

            prompt?.let {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(it, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { prompt = null }) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.remove))
                    }
                }
            }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(stringResource(R.string.journal_text)) },
                minLines = 8,
                modifier = Modifier.fillMaxWidth(),
            )

            SectionLabel(stringResource(R.string.photos))
            PhotosEditor(
                images = images,
                onAdd = { images = ArrayList(images + it) },
                onRemove = { name ->
                    images = ArrayList(images.filter { it != name })
                    // One added just now is in no saved entry, so nothing else can need it.
                    if (name !in initial.images) store.delete(name)
                },
                onBusy = { photosBusy = it },
            )

            SectionLabel(stringResource(R.string.voice_notes))
            VoiceNotesEditor(
                names = voice,
                onAdd = { voice = ArrayList(voice + it) },
                onRemove = { name ->
                    voice = ArrayList(voice.filter { it != name })
                    if (name !in initial.voiceNotes) audio.delete(name)
                },
                onBusy = { voiceBusy = it },
            )

            if (!current.isBlank) {
                OutlinedButton(
                    enabled = !busy,
                    onClick = {
                        saveIfChanged()
                        onToCard(current)
                        onClose()
                    },
                ) {
                    Icon(painterResource(R.drawable.ic_timeline), null, Modifier.padding(end = 8.dp))
                    Text(stringResource(R.string.journal_to_card))
                }
            }
        }
    }
    if (picking) {
        CardDatePicker(
            initialEpochDay = epochDay,
            onDismiss = { picking = false },
            onPicked = {
                epochDay = it
                picking = false
            },
        )
    }
}
