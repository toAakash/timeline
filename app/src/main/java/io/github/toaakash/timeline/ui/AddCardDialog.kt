package io.github.toaakash.timeline.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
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
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardColor
import io.github.toaakash.timeline.timeline.CardType
import io.github.toaakash.timeline.timeline.DatePoint
import io.github.toaakash.timeline.timeline.DatePrecision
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
 * user took off the card.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddCardDialog(
    timelineId: String,
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (Card) -> Unit,
    existing: Card? = null,
) {
    var title by rememberSaveable { mutableStateOf(existing?.title ?: "") }
    var notes by rememberSaveable { mutableStateOf(existing?.notes ?: "") }
    var tagsText by rememberSaveable { mutableStateOf(existing?.tags?.joinToString(", ") ?: "") }
    var emoji by rememberSaveable { mutableStateOf(existing?.emoji ?: "") }
    var type by rememberSaveable { mutableStateOf(existing?.type ?: CardType.Event) }
    var color by rememberSaveable { mutableStateOf(existing?.color ?: CardColor.Default) }
    var importance by rememberSaveable { mutableIntStateOf(existing?.importance ?: Card.DEFAULT_IMPORTANCE) }
    var startEpochDay by rememberSaveable {
        mutableLongStateOf((existing?.start?.date ?: initialDate).toEpochDay())
    }
    var startPrecision by rememberSaveable { mutableStateOf(existing?.start?.precision ?: DatePrecision.Day) }
    var isRange by rememberSaveable { mutableStateOf(existing?.isRange ?: false) }
    var endEpochDay by rememberSaveable {
        mutableLongStateOf((existing?.end?.date ?: initialDate.plusYears(1)).toEpochDay())
    }
    var endPrecision by rememberSaveable { mutableStateOf(existing?.end?.precision ?: DatePrecision.Day) }
    var picking by rememberSaveable { mutableStateOf(DatePickerTarget.None) }
    val originalImages = existing?.images.orEmpty()
    var images by rememberSaveable { mutableStateOf(ArrayList(originalImages)) }

    val start = LocalDate.ofEpochDay(startEpochDay)
    val end = LocalDate.ofEpochDay(endEpochDay)

    val context = LocalContext.current
    val store = rememberImageStore()
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(Card.MAX_IMAGES),
    ) { uris ->
        val room = Card.MAX_IMAGES - images.size
        scope.launch {
            var failed = false
            uris.take(room).forEach { uri ->
                val name = store.import(uri)
                if (name != null) images = ArrayList(images + name) else failed = true
            }
            if (failed) Toast.makeText(context, R.string.photo_failed, Toast.LENGTH_SHORT).show()
        }
    }
    val dismiss = {
        images.filterNot { it in originalImages }.forEach(store::delete)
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
                            onClick = { type = option },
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
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(images, key = { _, name -> name }) { index, name ->
                        PhotoTile(
                            name = name,
                            isPreview = index == 0,
                            onSetPreview = { images = ArrayList(listOf(name) + images.filter { it != name }) },
                            onRemove = { images = ArrayList(images - name) },
                        )
                    }
                    if (images.size < Card.MAX_IMAGES) {
                        item(key = "add") {
                            AddPhotoTile(
                                onClick = {
                                    picker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val startPoint = DatePoint.of(start, startPrecision)
                    val endPoint = if (isRange) DatePoint.of(end, endPrecision) else null
                    originalImages.filterNot { it in images }.forEach(store::delete)
                    onConfirm(
                        (existing ?: Card(timelineId = timelineId, title = "", start = startPoint)).copy(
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
                        ),
                    )
                },
                enabled = title.isNotBlank(),
            ) {
                Text(stringResource(if (existing == null) R.string.add else R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = dismiss) { Text(stringResource(R.string.cancel)) }
        },
    )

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

private val PhotoTileSize = 96.dp

@Composable
private fun PhotoTile(
    name: String,
    isPreview: Boolean,
    onSetPreview: () -> Unit,
    onRemove: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .size(PhotoTileSize)
            .clip(shape)
            .then(if (isPreview) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier),
    ) {
        CardImage(name = name, maxEdgePx = 256, modifier = Modifier.matchParentSize())
        PhotoButton(
            icon = if (isPreview) R.drawable.ic_star else R.drawable.ic_star_outline,
            description = stringResource(if (isPreview) R.string.preview_photo else R.string.set_preview),
            onClick = onSetPreview,
            modifier = Modifier.align(Alignment.TopStart),
        )
        PhotoButton(
            icon = R.drawable.ic_close,
            description = stringResource(R.string.remove_photo),
            onClick = onRemove,
            modifier = Modifier.align(Alignment.TopEnd),
        )
    }
}

/** A small icon button on top of a photo: a dark disc keeps it visible on any picture. */
@Composable
private fun PhotoButton(
    @androidx.annotation.DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(24.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = description,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun AddPhotoTile(onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .size(PhotoTileSize)
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(painter = painterResource(R.drawable.ic_add), contentDescription = null)
        Text(
            text = stringResource(R.string.add_photos),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

private fun importanceLabel(level: Int): Int = when (level) {
    1 -> R.string.importance_1
    2 -> R.string.importance_2
    3 -> R.string.importance_3
    4 -> R.string.importance_4
    else -> R.string.importance_5
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 4.dp),
    )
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
