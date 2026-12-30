package io.github.toaakash.timeline.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.data.minuteOfDay
import io.github.toaakash.timeline.data.reminderOf
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardColor
import io.github.toaakash.timeline.timeline.CardType
import io.github.toaakash.timeline.timeline.DatePoint
import io.github.toaakash.timeline.timeline.DatePrecision
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.Reminder
import io.github.toaakash.timeline.timeline.linkedCards
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Collects a card for the timeline: its title, type, importance, colour, tags, photos and the day
 * (or span of days) it sits on, each end at its own precision (F1–F3, F5–F7, F11, F41).
 * With [existing] set it edits that card instead of creating one. [initialDate] seeds the start
 * date of a new card — the day the user tapped on the axis — and the finished [Card] is reported
 * through [onConfirm].
 *
 * The first photo is the card's preview. Photos added here are copied into the image store at
 * once, so cancelling removes the ones added in this session, and saving removes the ones the
 * user took off the card. Voice notes work the same way.
 *
 * [draft] fills in a new card, such as one made from a journal entry. Its files belong to it alone.
 * [allCards] and [people] are what the card can be linked to.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddCardDialog(
    timelineId: String,
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (Card) -> Unit,
    existing: Card? = null,
    draft: Card? = null,
    allCards: List<Card> = emptyList(),
    people: List<Person> = emptyList(),
    onAddPerson: (Person) -> Unit = {},
) {
    // What the fields start from: the card being edited, or the filled-in new one.
    val source = existing ?: draft
    var title by rememberSaveable { mutableStateOf(source?.title ?: "") }
    var notes by rememberSaveable { mutableStateOf(source?.notes ?: "") }
    var tagsText by rememberSaveable { mutableStateOf(source?.tags?.joinToString(", ") ?: "") }
    var emoji by rememberSaveable { mutableStateOf(source?.emoji ?: "") }
    var type by rememberSaveable { mutableStateOf(source?.type ?: CardType.Event) }
    var color by rememberSaveable { mutableStateOf(source?.color ?: CardColor.Default) }
    var importance by rememberSaveable { mutableIntStateOf(source?.importance ?: Card.DEFAULT_IMPORTANCE) }
    var favourite by rememberSaveable { mutableStateOf(source?.favourite ?: false) }
    var isPrivate by rememberSaveable { mutableStateOf(source?.isPrivate ?: false) }
    var startEpochDay by rememberSaveable {
        mutableLongStateOf((source?.start?.date ?: initialDate).toEpochDay())
    }
    var startPrecision by rememberSaveable { mutableStateOf(source?.start?.precision ?: DatePrecision.Day) }
    var isRange by rememberSaveable { mutableStateOf(source?.isRange ?: false) }
    var endEpochDay by rememberSaveable {
        mutableLongStateOf((source?.end?.date ?: initialDate.plusYears(1)).toEpochDay())
    }
    var endPrecision by rememberSaveable { mutableStateOf(source?.end?.precision ?: DatePrecision.Day) }
    var picking by rememberSaveable { mutableStateOf(DatePickerTarget.None) }
    val originalImages = existing?.images.orEmpty()
    var images by rememberSaveable { mutableStateOf(ArrayList(source?.images.orEmpty())) }

    val originalVoice = existing?.voiceNotes.orEmpty()
    var voice by rememberSaveable { mutableStateOf(ArrayList(source?.voiceNotes.orEmpty())) }
    var repeats by rememberSaveable { mutableStateOf(source?.repeatsYearly ?: false) }
    var reminderDays by rememberSaveable { mutableStateOf(source?.reminder?.daysBefore) }
    var reminderMinute by rememberSaveable {
        mutableIntStateOf((source?.reminder?.time ?: source?.time ?: Reminder().time).minuteOfDay)
    }
    var links by rememberSaveable {
        mutableStateOf(ArrayList(source?.let { linkedCards(it, allCards) }.orEmpty().map { it.uid }))
    }
    var withPeople by rememberSaveable { mutableStateOf(ArrayList(source?.people.orEmpty())) }
    var pickingLinks by rememberSaveable { mutableStateOf(false) }
    // Photos still being copied, or a recording under way: saving now would lose them.
    var photosBusy by remember { mutableStateOf(false) }
    var voiceBusy by remember { mutableStateOf(false) }

    val start = LocalDate.ofEpochDay(startEpochDay)
    val end = LocalDate.ofEpochDay(endEpochDay)

    val isSingleDay = startPrecision == DatePrecision.Day && !isRange

    val store = rememberImageStore()
    val audio = rememberAudioStore()
    val dismiss = {
        images.filterNot { it in originalImages }.forEach(store::delete)
        voice.filterNot { it in originalVoice }.forEach(audio::delete)
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = dismiss,
        title = {
            Text(stringResource(if (existing == null) R.string.add_card_title else R.string.edit_card_title))
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.card_title)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(12.dp))
                SectionLabel(stringResource(R.string.card_type))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CardType.entries.forEach { option ->
                        FilterChip(
                            selected = type == option,
                            onClick = {
                                // Birthdays and anniversaries start out repeating. The switch below still decides.
                                if (option.usuallyRepeats != type.usuallyRepeats) repeats = option.usuallyRepeats
                                type = option
                            },
                            label = { Text(stringResource(option.label)) },
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                SectionLabel(
                    stringResource(R.string.card_importance) + " · " + stringResource(importanceLabel(importance)),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (level in Card.MIN_IMPORTANCE..Card.MAX_IMPORTANCE) {
                        FilterChip(
                            selected = importance == level,
                            onClick = { importance = level },
                            label = { Text(level.toString()) },
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = favourite, onCheckedChange = { favourite = it })
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(stringResource(R.string.favourite))
                        Text(
                            text = stringResource(R.string.favourite_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = isPrivate, onCheckedChange = { isPrivate = it })
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(stringResource(R.string.private_card))
                        Text(
                            text = stringResource(R.string.private_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                SectionLabel(stringResource(R.string.card_color))
                ColorRow(selected = color, onSelect = { color = it })

                Spacer(Modifier.height(12.dp))
                SectionLabel(stringResource(R.string.card_date))
                PrecisionRow(selected = startPrecision, onSelect = { startPrecision = it })
                Spacer(Modifier.height(4.dp))
                OutlinedButton(onClick = { picking = DatePickerTarget.Start }) {
                    DateIcon()
                    Text(start.formatted("dMMMMyyyy"))
                }

                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = isRange, onCheckedChange = { isRange = it })
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.card_spans_range))
                }
                if (isRange) {
                    SectionLabel(stringResource(R.string.card_end_date))
                    PrecisionRow(selected = endPrecision, onSelect = { endPrecision = it })
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(onClick = { picking = DatePickerTarget.End }) {
                        DateIcon()
                        Text(end.formatted("dMMMMyyyy"))
                    }
                }

                if (isSingleDay) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = repeats, onCheckedChange = { repeats = it })
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.repeats_yearly))
                    }
                    Spacer(Modifier.height(12.dp))
                    SectionLabel(stringResource(R.string.reminder))
                    ReminderFields(
                        daysBefore = reminderDays,
                        minuteOfDay = reminderMinute,
                        onDaysBefore = { reminderDays = it },
                        onMinuteOfDay = { reminderMinute = it },
                    )
                }

                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = emoji,
                    onValueChange = { emoji = it.take(4) },
                    singleLine = true,
                    label = { Text(stringResource(R.string.card_emoji)) },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = tagsText,
                    onValueChange = { tagsText = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.card_tags)) },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.card_notes)) },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(12.dp))
                SectionLabel(stringResource(R.string.card_photos, images.size, Card.MAX_IMAGES))
                Text(
                    text = stringResource(R.string.card_photos_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                PhotosEditor(
                    images = images,
                    onAdd = { images = ArrayList(images + it) },
                    onRemove = { name -> images = ArrayList(images.filter { it != name }) },
                    onPreview = { name -> images = ArrayList(listOf(name) + images.filter { it != name }) },
                    onBusy = { photosBusy = it },
                )

                Spacer(Modifier.height(12.dp))
                SectionLabel(stringResource(R.string.voice_notes))
                VoiceNotesEditor(
                    names = voice,
                    onAdd = { voice = ArrayList(voice + it) },
                    onRemove = { name -> voice = ArrayList(voice.filter { it != name }) },
                    onBusy = { voiceBusy = it },
                )

                Spacer(Modifier.height(12.dp))
                SectionLabel(stringResource(R.string.people))
                PeopleChips(
                    people = people,
                    selected = withPeople.toSet(),
                    onToggle = { uid ->
                        withPeople = ArrayList(if (uid in withPeople) withPeople.filter { it != uid } else withPeople + uid)
                    },
                    onAdd = { person ->
                        onAddPerson(person)
                        withPeople = ArrayList(withPeople + person.uid)
                    },
                )

                Spacer(Modifier.height(12.dp))
                SectionLabel(stringResource(R.string.linked_cards))
                LinkChips(
                    cards = allCards.filter { it.uid in links },
                    onRemove = { card -> links = ArrayList(links.filter { it != card.uid }) },
                    onAdd = { pickingLinks = true },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val startPoint = DatePoint.of(start, startPrecision)
                    val endPoint = if (isRange) DatePoint.of(end, endPrecision) else null
                    originalImages.filterNot { it in images }.forEach(store::delete)
                    originalVoice.filterNot { it in voice }.forEach(audio::delete)
                    onConfirm(
                        (source ?: Card(timelineId = timelineId, title = "", start = startPoint)).copy(
                            title = title.trim(),
                            start = startPoint,
                            end = if (endPoint != null && endPoint.spanEnd.isAfter(startPoint.spanStart)) endPoint else null,
                            type = type,
                            importance = importance,
                            notes = notes.trim().ifBlank { null },
                            color = color,
                            tags = tagsText.split(',').map { it.trim() }.filter { it.isNotEmpty() },
                            emoji = emoji.trim().ifBlank { null },
                            images = images.toList(),
                            voiceNotes = voice.toList(),
                            repeatsYearly = repeats,
                            reminder = reminderOf(reminderDays, reminderMinute),
                            links = links.toList(),
                            people = withPeople.toList(),
                            favourite = favourite,
                            isPrivate = isPrivate,
                        ),
                    )
                },
                enabled = title.isNotBlank() && !photosBusy && !voiceBusy,
            ) {
                Text(stringResource(if (existing == null) R.string.add else R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = dismiss) { Text(stringResource(R.string.cancel)) }
        },
    )

    if (pickingLinks) {
        CardPickerDialog(
            cards = allCards.filter { it.id != existing?.id },
            selected = links.toSet(),
            onToggle = { uid -> links = ArrayList(if (uid in links) links.filter { it != uid } else links + uid) },
            onDismiss = { pickingLinks = false },
        )
    }

    when (picking) {
        DatePickerTarget.None -> Unit
        DatePickerTarget.Start -> CardDatePicker(
            initialEpochDay = startEpochDay,
            onDismiss = { picking = DatePickerTarget.None },
            onPicked = { startEpochDay = it; picking = DatePickerTarget.None },
        )
        DatePickerTarget.End -> CardDatePicker(
            initialEpochDay = endEpochDay,
            onDismiss = { picking = DatePickerTarget.None },
            onPicked = { endEpochDay = it; picking = DatePickerTarget.None },
        )
    }
}

private enum class DatePickerTarget { None, Start, End }

private fun importanceLabel(level: Int): Int = when (level) {
    1 -> R.string.importance_1
    2 -> R.string.importance_2
    3 -> R.string.importance_3
    4 -> R.string.importance_4
    else -> R.string.importance_5
}

@Composable
private fun DateIcon() {
    Icon(
        painter = painterResource(R.drawable.ic_event),
        contentDescription = null,
        modifier = Modifier.padding(end = 8.dp),
    )
}

@Composable
private fun PrecisionRow(selected: DatePrecision, onSelect: (DatePrecision) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DatePrecision.entries.forEach { option ->
            FilterChip(
                selected = selected == option,
                onClick = { onSelect(option) },
                label = { Text(stringResource(precisionLabel(option))) },
            )
        }
    }
}

private fun precisionLabel(precision: DatePrecision): Int = when (precision) {
    DatePrecision.Day -> R.string.precision_day
    DatePrecision.Week -> R.string.precision_week
    DatePrecision.Month -> R.string.precision_month
    DatePrecision.Year -> R.string.precision_year
}

@Composable
private fun ColorRow(selected: CardColor, onSelect: (CardColor) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CardColor.entries.forEach { option ->
            val label = stringResource(option.label)
            val swatch = option.accent()
            val ring = if (selected == option) MaterialTheme.colorScheme.onSurface else Color.Transparent
            Box(
                Modifier
                    .size(32.dp)
                    .border(width = 2.dp, color = ring, shape = CircleShape)
                    .padding(4.dp)
                    .background(color = swatch, shape = CircleShape)
                    .clickable { onSelect(option) }
                    .clearAndSetSemantics { contentDescription = label },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CardDatePicker(
    initialEpochDay: Long,
    onDismiss: () -> Unit,
    onPicked: (Long) -> Unit,
) {
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = LocalDate.ofEpochDay(initialEpochDay)
            .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                pickerState.selectedDateMillis?.let { millis ->
                    onPicked(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay())
                } ?: onDismiss()
            }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    ) {
        DatePicker(state = pickerState)
    }
}
