package io.github.toaakash.timeline.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.BackgroundMode
import io.github.toaakash.timeline.timeline.BackgroundPhoto
import io.github.toaakash.timeline.timeline.BackgroundPlan
import io.github.toaakash.timeline.timeline.BackgroundRange
import io.github.toaakash.timeline.timeline.PresetBackground
import io.github.toaakash.timeline.timeline.TimelineBackground
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private const val MAX_CROP_ZOOM = 6f

/** What the background sheet can do. */
class BackgroundActions(
    val onMode: (BackgroundMode) -> Unit = {},
    val onMain: (TimelineBackground) -> Unit = {},
    val onSaveRange: (BackgroundRange) -> Unit = {},
    val onDeleteRange: (Long) -> Unit = {},
    val onPhotoAdded: (String) -> Unit = {},
    val onPhotoRemoved: (String) -> Unit = {},
)

/** What the sheet is changing, apart from the main list. */
private sealed interface Editing {
    data object OtherDates : Editing
    data class Range(val draft: BackgroundRange) : Editing
}

/**
 * Chooses the photo behind a timeline: one for all of it, or one for each range of dates plus one
 * for all other dates (F44–F52). [date] is the date on screen, which a new range starts from.
 */
@Composable
fun BackgroundSheet(
    timelineId: String,
    plan: BackgroundPlan,
    photos: List<BackgroundPhoto>,
    date: LocalDate,
    actions: BackgroundActions,
    onDismiss: () -> Unit,
) {
    var editing by remember { mutableStateOf<Editing?>(null) }
    GlassSheet(onDismiss) {
        when (val now = editing) {
            null -> {
                SheetHeader(stringResource(R.string.background), onClose = onDismiss)
                ModeSwitch(plan.mode, actions.onMode)
                when (plan.mode) {
                    BackgroundMode.OnePhoto -> OnePhoto(plan.main, photos, actions)
                    BackgroundMode.ByDates -> DateList(
                        plan = plan,
                        photos = photos,
                        onEdit = { editing = Editing.Range(it) },
                        onOtherDates = { editing = Editing.OtherDates },
                        onAdd = {
                            editing = Editing.Range(
                                BackgroundRange(
                                    timelineId = timelineId,
                                    start = date,
                                    end = date.plusMonths(3),
                                    background = plan.main,
                                ),
                            )
                        },
                    )
                }
            }
            Editing.OtherDates -> {
                SheetHeader(stringResource(R.string.bg_other_dates), onBack = { editing = null })
                Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
                    FieldLabel(stringResource(R.string.bg_for_other_dates))
                    PhotoGrid(plan.main, photos, actions, onSelect = actions.onMain)
                }
            }
            is Editing.Range -> RangeEditor(
                draft = now.draft,
                plan = plan,
                photos = photos,
                actions = actions,
                onChange = { editing = Editing.Range(it) },
                onDone = { editing = null },
            )
        }
    }
}

@Composable
private fun ModeSwitch(mode: BackgroundMode, onMode: (BackgroundMode) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp)) {
        BackgroundMode.entries.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == mode,
                onClick = { onMode(option) },
                shape = SegmentedButtonDefaults.itemShape(index, BackgroundMode.entries.size),
            ) {
                Text(
                    stringResource(
                        when (option) {
                            BackgroundMode.OnePhoto -> R.string.bg_one_photo
                            BackgroundMode.ByDates -> R.string.bg_by_dates
                        },
                    ),
                )
            }
        }
    }
}

@Composable
private fun OnePhoto(main: TimelineBackground, photos: List<BackgroundPhoto>, actions: BackgroundActions) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp)) {
        Text(
            text = stringResource(R.string.bg_one_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        PhotoGrid(main, photos, actions, onSelect = actions.onMain)
    }
}

@Composable
private fun ColumnScope.DateList(
    plan: BackgroundPlan,
    photos: List<BackgroundPhoto>,
    onEdit: (BackgroundRange) -> Unit,
    onOtherDates: () -> Unit,
    onAdd: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        if (plan.ranges.isEmpty()) {
            Text(stringResource(R.string.bg_dates_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // Newest at the top, the same way up as the timeline.
        plan.ranges.sortedByDescending { it.start }.forEach { range ->
            PhotoRow(range.background, photos, range.span(), onClick = { onEdit(range) })
        }
        HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
        PhotoRow(plan.main, photos, stringResource(R.string.bg_other_dates), onClick = onOtherDates)
    }
    Button(
        onClick = onAdd,
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 16.dp).heightIn(min = 52.dp),
    ) {
        Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.padding(end = 8.dp))
        Text(stringResource(R.string.bg_add_dates))
    }
}

@Composable
private fun BackgroundRange.span(): String =
    stringResource(R.string.bg_dates_span, start.formatted("dMMMyyyy"), end.formatted("dMMMyyyy"))

/** A wide strip of the photo with its name and dates. The text sits on a panel, so any photo works (N20). */
@Composable
private fun PhotoRow(background: TimelineBackground, photos: List<BackgroundPhoto>, dates: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val glass = LocalGlass.current
    Box(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(shape).border(1.dp, glass.edge, shape)
            .clickable(onClickLabel = stringResource(R.string.change), onClick = onClick),
    ) {
        BackgroundPicture(background, isDarkSurface, Modifier.matchParentSize(), thumbnail = true)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(8.dp),
        ) {
            Surface(color = glass.panel, shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(background.name(photos), style = MaterialTheme.typography.titleSmall)
                    Text(dates, style = MaterialTheme.typography.bodySmall)
                    if (isMissing(background)) {
                        Text(stringResource(R.string.bg_missing), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Surface(color = glass.panel, shape = CircleShape) {
                Icon(painterResource(R.drawable.ic_edit), contentDescription = null, modifier = Modifier.padding(10.dp))
            }
        }
    }
}

@Composable
private fun ColumnScope.RangeEditor(
    draft: BackgroundRange,
    plan: BackgroundPlan,
    photos: List<BackgroundPhoto>,
    actions: BackgroundActions,
    onChange: (BackgroundRange) -> Unit,
    onDone: () -> Unit,
) {
    val isNew = draft.id == 0L
    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }

    SheetHeader(stringResource(if (isNew) R.string.bg_add_dates else R.string.bg_edit_dates), onBack = onDone) {
        if (!isNew) {
            TextButton(onClick = {
                actions.onDeleteRange(draft.id)
                onDone()
            }) { Text(stringResource(R.string.remove)) }
        }
    }
    Column(
        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column {
                FieldLabel(stringResource(R.string.bg_from))
                DateButton(draft.start, onClick = { pickingStart = true })
            }
            Column {
                FieldLabel(stringResource(R.string.bg_to))
                DateButton(draft.end, onClick = { pickingEnd = true })
            }
        }
        val overlap = if (draft.isValid) plan.overlapping(draft) else null
        val message = when {
            !draft.isValid -> stringResource(R.string.bg_end_before_start)
            overlap != null -> stringResource(R.string.bg_overlap, overlap.background.name(photos), overlap.span())
            else -> null
        }
        message?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        FieldLabel(stringResource(R.string.bg_for_dates), Modifier.padding(top = 20.dp))
        PhotoGrid(draft.background, photos, actions, onSelect = { onChange(draft.copy(background = it)) })
    }
    Button(
        onClick = {
            actions.onSaveRange(draft)
            onDone()
        },
        enabled = draft.isValid,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp).heightIn(min = 52.dp),
    ) { Text(stringResource(R.string.save)) }

    if (pickingStart) {
        CardDatePicker(
            initialEpochDay = draft.start.toEpochDay(),
            onDismiss = { pickingStart = false },
            onPicked = {
                onChange(draft.copy(start = LocalDate.ofEpochDay(it)))
                pickingStart = false
            },
        )
    }
    if (pickingEnd) {
        CardDatePicker(
            initialEpochDay = draft.end.toEpochDay(),
            onDismiss = { pickingEnd = false },
            onPicked = {
                onChange(draft.copy(end = LocalDate.ofEpochDay(it)))
                pickingEnd = false
            },
        )
    }
}

/**
 * Every background to choose from: the default sky, the bundled pictures, the user's own photos and
 * a tile that adds another (F51). A new photo goes through the cropper first, so only the framed
 * part is kept.
 */
@Composable
private fun PhotoGrid(
    selected: TimelineBackground,
    photos: List<BackgroundPhoto>,
    actions: BackgroundActions,
    onSelect: (TimelineBackground) -> Unit,
) {
    val context = LocalContext.current
    val store = rememberImageStore()
    val scope = rememberCoroutineScope()
    val dark = isDarkSurface
    var cropSource by remember { mutableStateOf<Bitmap?>(null) }
    var removing by remember { mutableStateOf<TimelineBackground.Custom?>(null) }
    fun failed() = Toast.makeText(context, R.string.bg_failed, Toast.LENGTH_SHORT).show()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val bitmap = store.decodeForCrop(uri)
                if (bitmap == null) failed() else cropSource = bitmap
            }
        }
    }

    FlowRow(
        modifier = Modifier.selectableGroup().padding(bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val choices = listOf(TimelineBackground.Default) +
            PresetBackground.entries.map { TimelineBackground.Preset(it) } +
            photos.map { TimelineBackground.Custom(it.file) }
        choices.forEach { background ->
            Box {
                BackgroundTile(
                    label = background.name(photos),
                    selected = background == selected,
                    onClick = { onSelect(background) },
                ) {
                    BackgroundPicture(background, dark, Modifier.fillMaxSize(), thumbnail = true)
                }
                if (background is TimelineBackground.Custom) {
                    FilledTonalIconButton(
                        onClick = { removing = background },
                        modifier = Modifier.align(Alignment.TopEnd),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.remove_photo) + ", " + background.name(photos),
                        )
                    }
                }
            }
        }
        BackgroundTile(
            label = stringResource(R.string.bg_upload),
            selected = false,
            onClick = {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = null,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }

    cropSource?.let { bitmap ->
        BackgroundCropDialog(
            bitmap = bitmap,
            onCancel = { cropSource = null },
            onConfirm = { left, top, width, height ->
                scope.launch {
                    val name = store.saveBackground(bitmap, left, top, width, height)
                    cropSource = null
                    if (name == null) {
                        failed()
                    } else {
                        actions.onPhotoAdded(name)
                        onSelect(TimelineBackground.Custom(name))
                    }
                }
            },
        )
    }

    removing?.let { photo ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(stringResource(R.string.bg_remove_photo, photo.name(photos))) },
            text = { Text(stringResource(R.string.bg_remove_photo_text)) },
            confirmButton = {
                TextButton(onClick = {
                    if (photo == selected) onSelect(TimelineBackground.Default)
                    actions.onPhotoRemoved(photo.file)
                    removing = null
                }) { Text(stringResource(R.string.remove)) }
            },
            dismissButton = {
                TextButton(onClick = { removing = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun BackgroundTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    preview: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier = Modifier
            .width(96.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(width = 96.dp, height = 160.dp)
                .clip(shape)
                .border(if (selected) 3.dp else 1.dp, borderColor, shape),
            content = preview,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/**
 * Full-screen cropper. The frame has the same shape as the timeline screen; dragging and pinching
 * moves the photo under it, and [onConfirm] gets the framed region in the photo's own pixels.
 */
@Composable
private fun BackgroundCropDialog(
    bitmap: Bitmap,
    onCancel: () -> Unit,
    onConfirm: (left: Int, top: Int, width: Int, height: Int) -> Unit,
) {
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val imageW = bitmap.width
    val imageH = bitmap.height
    val configuration = LocalConfiguration.current
    val aspect = configuration.screenWidthDp.toFloat() / configuration.screenHeightDp.toFloat()

    var frame by remember(bitmap) { mutableStateOf(Size.Zero) }
    var scale by remember(bitmap) { mutableFloatStateOf(0f) }
    var offset by remember(bitmap) { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = Color.Black) {
            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.crop_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                )
                Text(
                    text = stringResource(R.string.crop_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                )
                BoxWithConstraints(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    val density = LocalDensity.current
                    val availableW = with(density) { maxWidth.toPx() }
                    val availableH = with(density) { maxHeight.toPx() }
                    val frameW = min(availableW, availableH * aspect)
                    val frameH = frameW / aspect

                    LaunchedEffect(bitmap, frameW, frameH) {
                        val fit = max(frameW / imageW, frameH / imageH)
                        frame = Size(frameW, frameH)
                        scale = fit
                        offset = Offset((frameW - imageW * fit) / 2f, (frameH - imageH * fit) / 2f)
                    }

                    if (scale > 0f && frame != Size.Zero) {
                        Canvas(
                            Modifier
                                .size(with(density) { frame.width.toDp() }, with(density) { frame.height.toDp() })
                                .clip(RoundedCornerShape(4.dp))
                                .pointerInput(bitmap, frame) {
                                    detectTransformGestures { centroid, pan, zoom, _ ->
                                        val fit = max(frame.width / imageW, frame.height / imageH)
                                        val newScale = (scale * zoom).coerceIn(fit, fit * MAX_CROP_ZOOM)
                                        val moved = centroid - (centroid - offset) * (newScale / scale) + pan
                                        scale = newScale
                                        offset = Offset(
                                            moved.x.coerceIn(frame.width - imageW * newScale, 0f),
                                            moved.y.coerceIn(frame.height - imageH * newScale, 0f),
                                        )
                                    }
                                },
                        ) {
                            val srcLeft = (-offset.x / scale).roundToInt().coerceIn(0, imageW - 1)
                            val srcTop = (-offset.y / scale).roundToInt().coerceIn(0, imageH - 1)
                            val srcW = (size.width / scale).roundToInt().coerceIn(1, imageW - srcLeft)
                            val srcH = (size.height / scale).roundToInt().coerceIn(1, imageH - srcTop)
                            drawImage(
                                image = image,
                                srcOffset = IntOffset(srcLeft, srcTop),
                                srcSize = IntSize(srcW, srcH),
                                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                            )
                            drawRect(Color.White.copy(alpha = 0.85f), style = Stroke(width = 2.dp.toPx()))
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
                    Button(
                        enabled = scale > 0f,
                        onClick = {
                            onConfirm(
                                (-offset.x / scale).roundToInt(),
                                (-offset.y / scale).roundToInt(),
                                (frame.width / scale).roundToInt(),
                                (frame.height / scale).roundToInt(),
                            )
                        },
                        modifier = Modifier.padding(start = 8.dp),
                    ) {
                        Text(stringResource(R.string.crop_use))
                    }
                }
            }
        }
    }
}
