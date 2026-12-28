package io.github.toaakash.timeline.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.toaakash.timeline.R
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private const val MAX_CROP_ZOOM = 6f

/**
 * Chooses what is drawn behind the timeline: the built-in sky and ground, one of the pictures that
 * ship with the app, or the user's own photo. Uploading a photo first opens the cropper, so only
 * the framed part is kept.
 */
@Composable
fun BackgroundDialog(
    settings: BackgroundSettings,
    onSelect: (TimelineBackground) -> Unit,
    onUploaded: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val store = rememberImageStore()
    val scope = rememberCoroutineScope()
    var cropSource by remember { mutableStateOf<Bitmap?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val bitmap = store.decodeForCrop(uri)
                if (bitmap == null) {
                    Toast.makeText(context, R.string.bg_failed, Toast.LENGTH_SHORT).show()
                } else {
                    cropSource = bitmap
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.timeline_background)) },
        text = {
            FlowRow(
                modifier = Modifier.verticalScroll(rememberScrollState()).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BackgroundTile(
                    label = stringResource(R.string.bg_default),
                    selected = settings.active == TimelineBackground.Default,
                    onClick = { onSelect(TimelineBackground.Default) },
                ) {
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF87CEEB), Color(0xFFB4D7E8), Color(0xFFE8D5B5),
                                    Color(0xFFC5D6A0), Color(0xFF6B8E5A),
                                ),
                            ),
                        ),
                    )
                }
                PresetBackground.entries.forEach { preset ->
                    BackgroundTile(
                        label = stringResource(preset.label),
                        selected = settings.active == TimelineBackground.Preset(preset),
                        onClick = { onSelect(TimelineBackground.Preset(preset)) },
                    ) {
                        Image(
                            painter = painterResource(preset.thumb),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                settings.customFile?.let { file ->
                    BackgroundTile(
                        label = stringResource(R.string.bg_custom),
                        selected = settings.active == TimelineBackground.Custom(file),
                        onClick = { onSelect(TimelineBackground.Custom(file)) },
                    ) {
                        CardImage(name = file, maxEdgePx = 256, modifier = Modifier.fillMaxSize())
                    }
                }
                BackgroundTile(
                    label = stringResource(R.string.bg_upload),
                    selected = false,
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                ) {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(painter = painterResource(R.drawable.ic_add), contentDescription = null)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) }
        },
    )

    cropSource?.let { bitmap ->
        BackgroundCropDialog(
            bitmap = bitmap,
            onCancel = { cropSource = null },
            onConfirm = { left, top, width, height ->
                scope.launch {
                    val name = store.saveBackground(bitmap, left, top, width, height)
                    cropSource = null
                    if (name == null) {
                        Toast.makeText(context, R.string.bg_failed, Toast.LENGTH_SHORT).show()
                    } else {
                        onUploaded(name)
                    }
                }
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
    val shape = RoundedCornerShape(12.dp)
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier = Modifier
            .width(80.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(width = 80.dp, height = 112.dp)
                .clip(shape)
                .border(if (selected) 3.dp else 1.dp, borderColor, shape),
            content = preview,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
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
