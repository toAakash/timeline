package io.github.toaakash.timeline.ui

import android.Manifest
import android.os.Build
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Row
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.data.newUid
import io.github.toaakash.timeline.data.toTime
import io.github.toaakash.timeline.reminders.Reminders
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardFilter
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.Reminder
import io.github.toaakash.timeline.timeline.search
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** A clock time the way the phone shows it, with 12 or 24 hours. */
@Composable
internal fun LocalTime.label(): String {
    val context = LocalContext.current
    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
    return format(DateTimeFormatter.ofPattern(pattern, LocalConfiguration.current.locales[0]))
}

@Composable
internal fun Reminder.label(): String {
    val day = when (daysBefore) {
        0 -> stringResource(R.string.reminder_same_day)
        1 -> stringResource(R.string.reminder_day_before)
        7 -> stringResource(R.string.reminder_week_before)
        else -> stringResource(R.string.reminder_days_before) + ": $daysBefore"
    }
    return "$day · ${time.label()}"
}

/** When to remind: never, on the day, a day or a week before, or any number of days (F34). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReminderFields(
    daysBefore: Int?,
    minuteOfDay: Int,
    onDaysBefore: (Int?) -> Unit,
    onMinuteOfDay: (Int) -> Unit,
) {
    val context = LocalContext.current
    var custom by rememberSaveable { mutableStateOf(daysBefore != null && daysBefore !in PRESET_DAYS) }
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (!allowed) Toast.makeText(context, R.string.reminder_blocked, Toast.LENGTH_LONG).show()
    }

    fun choose(days: Int?, isCustom: Boolean = false) {
        custom = isCustom
        onDaysBefore(days)
        val mustAsk = days != null && !Reminders.canNotify(context)
        if (mustAsk && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Column {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val options = listOf(
                null to R.string.reminder_none,
                0 to R.string.reminder_same_day,
                1 to R.string.reminder_day_before,
                7 to R.string.reminder_week_before,
            )
            options.forEach { (days, label) ->
                FilterChip(
                    selected = !custom && daysBefore == days,
                    onClick = { choose(days) },
                    label = { Text(stringResource(label)) },
                )
            }
            FilterChip(
                selected = custom,
                onClick = { choose(daysBefore ?: 3, isCustom = true) },
                label = { Text(stringResource(R.string.reminder_custom)) },
            )
        }
        if (custom) {
            OutlinedTextField(
                value = daysBefore?.toString().orEmpty(),
                onValueChange = { text ->
                    // An empty field means the day itself until a number is typed.
                    onDaysBefore((text.filter(Char::isDigit).take(3).toIntOrNull() ?: 0).coerceAtMost(Reminder.MAX_DAYS_BEFORE))
                },
                singleLine = true,
                label = { Text(stringResource(R.string.reminder_days_before)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (daysBefore != null) {
            OutlinedButton(onClick = { pickingTime = true }) {
                Text(stringResource(R.string.reminder_time, minuteOfDay.toTime().label()))
            }
        }
    }

    if (pickingTime) {
        val state = rememberTimePickerState(
            initialHour = minuteOfDay / 60,
            initialMinute = minuteOfDay % 60,
            is24Hour = DateFormat.is24HourFormat(context),
        )
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            text = { TimePicker(state) },
            confirmButton = {
                TextButton(onClick = {
                    onMinuteOfDay(state.hour * 60 + state.minute)
                    pickingTime = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { pickingTime = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

private val PRESET_DAYS = setOf(0, 1, 7)

/** A person's name with their emoji. */
internal fun Person.label(): String = listOfNotNull(emoji, name).joinToString(" ")

/** Everyone as chips to switch on and off, with a way to add someone new on the spot (F102). */
@Composable
internal fun PeopleChips(people: List<Person>, selected: Set<String>, onToggle: (String) -> Unit, onAdd: (Person) -> Unit) {
    var adding by rememberSaveable { mutableStateOf(false) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        people.forEach { person ->
            FilterChip(
                selected = person.uid in selected,
                onClick = { onToggle(person.uid) },
                label = { Text(person.label()) },
            )
        }
        AssistChip(
            onClick = { adding = true },
            label = { Text(stringResource(R.string.add_person)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_add), null) },
        )
    }
    if (adding) {
        PersonDialog(
            existing = null,
            onDismiss = { adding = false },
            onSave = {
                onAdd(it)
                adding = false
            },
        )
    }
}

@Composable
internal fun PersonDialog(existing: Person?, onDismiss: () -> Unit, onSave: (Person) -> Unit) {
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var emoji by rememberSaveable { mutableStateOf(existing?.emoji.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(existing?.note.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (existing == null) R.string.add_person else R.string.edit_person)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, singleLine = true, label = { Text(stringResource(R.string.person_name)) })
                OutlinedTextField(emoji, { emoji = it.take(8) }, singleLine = true, label = { Text(stringResource(R.string.card_emoji)) })
                OutlinedTextField(note, { note = it }, label = { Text(stringResource(R.string.person_note)) })
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        Person(
                            uid = existing?.uid ?: newUid(),
                            name = name.trim(),
                            emoji = emoji.trim().ifBlank { null },
                            note = note.trim().ifBlank { null },
                        ),
                    )
                },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** The cards that a card is linked to, each with a way to take the link off (F75). */
@Composable
internal fun LinkChips(cards: List<Card>, onRemove: (Card) -> Unit, onAdd: () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        cards.forEach { card ->
            InputChip(
                selected = true,
                onClick = { onRemove(card) },
                label = { Text(card.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                trailingIcon = {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.unlink, card.title))
                },
            )
        }
        AssistChip(
            onClick = onAdd,
            label = { Text(stringResource(R.string.link_cards)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_link), null) },
        )
    }
}

/** Finds cards in any timeline to link to. The newest show until something is typed. */
@Composable
internal fun CardPickerDialog(cards: List<Card>, selected: Set<String>, onToggle: (String) -> Unit, onDismiss: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val found = remember(cards, query) {
        if (query.isBlank()) {
            cards.sortedByDescending { it.start.date }
        } else {
            search(query, CardFilter(), cards, emptyList(), emptyList()).cards
        }.take(MAX_CHOICES)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.link_cards)) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.find_card)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(found, key = { it.id }) { card ->
                        val on = card.uid in selected
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                .toggleable(value = on, role = Role.Checkbox, onValueChange = { onToggle(card.uid) }),
                        ) {
                            Checkbox(checked = on, onCheckedChange = null)
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(listOfNotNull(card.emoji, card.title).joinToString(" "), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                DetailText(card.dateText())
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) } },
    )
}

private const val MAX_CHOICES = 100
