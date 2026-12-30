package io.github.toaakash.timeline.ui

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.data.ShareService
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.ProfileCode
import io.github.toaakash.timeline.timeline.ProfileId
import io.github.toaakash.timeline.timeline.ProfileKind
import io.github.toaakash.timeline.timeline.Relation
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.connectedTo
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The picture of a person or an entity (F144). People and pets are round, everything else has corners. */
@Composable
internal fun Avatar(photo: String?, face: String, kind: ProfileKind, size: Dp = 56.dp) {
    val round = kind == ProfileKind.Person || kind == ProfileKind.Pet
    val shape = Modifier.size(size).clip(if (round) CircleShape else RoundedCornerShape(size / 4))
    if (photo != null) {
        CardImage(name = photo, maxEdgePx = 320, modifier = shape)
    } else {
        val color = kind.color.accent()
        Box(shape.background(color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Text(face, fontSize = (size.value * 0.42f).sp, lineHeight = (size.value * 0.5f).sp, color = color)
        }
    }
}

@Composable
internal fun PersonAvatar(person: Person, size: Dp = 56.dp) = Avatar(person.photo, person.face, person.kind, size)

@Composable
internal fun TimelineAvatar(timeline: Timeline, size: Dp = 56.dp) {
    val face = if (timeline.kind == ProfileKind.Person) timeline.name.take(1).uppercase() else timeline.kind.emoji
    Avatar(timeline.photo, face, timeline.kind, size)
}

/** What a timeline or a profile is about (F139). */
@Composable
internal fun KindChips(selected: ProfileKind, onSelect: (ProfileKind) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ProfileKind.entries.forEach { kind ->
            FilterChip(
                selected = kind == selected,
                onClick = { onSelect(kind) },
                label = { Text("${kind.emoji} ${stringResource(kind.label)}") },
            )
        }
    }
}

/** What someone is to the owner of a timeline (F145). */
@Composable
internal fun RelationChips(selected: Relation?, onSelect: (Relation?) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (listOf(null) + Relation.entries).forEach { relation ->
            FilterChip(
                selected = relation == selected,
                onClick = { onSelect(relation) },
                label = { Text(stringResource(relation?.label ?: R.string.relation_none)) },
            )
        }
    }
}

/** A date that can also be left open. */
@Composable
internal fun OptionalDateField(epochDay: Long?, onChange: (Long?) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = { picking = true }) {
            Icon(painterResource(R.drawable.ic_event), null, Modifier.padding(end = 8.dp))
            Text(epochDay?.let { LocalDate.ofEpochDay(it).formatted("dMMMMyyyy") } ?: stringResource(R.string.no_birthday))
        }
        if (epochDay != null) {
            IconButton(onClick = { onChange(null) }) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.remove))
            }
        }
    }
    if (picking) {
        CardDatePicker(
            initialEpochDay = epochDay ?: LocalDate.now().toEpochDay(),
            onDismiss = { picking = false },
            onPicked = {
                onChange(it)
                picking = false
            },
        )
    }
}

/** The profile photo, with buttons to pick another or take it away. A photo that is no longer used is tidied up later. */
@Composable
internal fun PhotoField(photo: String?, onChange: (String?) -> Unit, preview: @Composable () -> Unit) {
    val store = rememberImageStore()
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { store.import(uri)?.let(onChange) }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        preview()
        TextButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
            Text(stringResource(R.string.change_photo))
        }
        if (photo != null) TextButton(onClick = { onChange(null) }) { Text(stringResource(R.string.remove)) }
    }
}

/** A timeline's ID, with a way to copy it (F140). */
@Composable
internal fun IdRow(profileId: String) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val label = stringResource(R.string.timeline_id)
    val text = ProfileId.format(profileId)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text, fontFamily = FontFamily.Monospace)
        }
        TextButton(onClick = { scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, text))) } }) {
            Text(stringResource(R.string.copy))
        }
    }
}

/** The day of a moment in time, as it is shown for shares. */
@Composable
internal fun Long.dayText(): String =
    Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate().formatted("dMMMyyyy")

/** The QR code of a timeline for others to scan (F142). */
@Composable
internal fun MyCodeDialog(timeline: Timeline, shares: ShareService, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val text by produceState<String?>(null, timeline) { value = shares.code(timeline).encode() }
    val image by produceState<ImageBitmap?>(null, text) { value = text?.let { withContext(Dispatchers.Default) { qrImage(it) } } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.my_code)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                // Always dark on white, which every camera can read.
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(260.dp).aspectRatio(1f).background(Color.White, RoundedCornerShape(16.dp)),
                ) {
                    image?.let {
                        Image(
                            bitmap = it,
                            contentDescription = stringResource(R.string.code_image, timeline.name),
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.matchParentSize(),
                        )
                    } ?: CircularProgressIndicator()
                }
                Text(timeline.name, style = MaterialTheme.typography.titleMedium)
                Text(ProfileId.format(timeline.profileId), fontFamily = FontFamily.Monospace)
                Text(stringResource(R.string.my_code_hint), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(
                enabled = text != null,
                onClick = {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                    context.startActivity(Intent.createChooser(send, null))
                },
            ) { Text(stringResource(R.string.send_code)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

/** One pixel for each square of the code, with the empty edge that scanners need. */
private fun qrImage(text: String): ImageBitmap {
    val hints = mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 4)
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, hints)
    val pixels = IntArray(matrix.width * matrix.height) { index ->
        if (matrix.get(index % matrix.width, index / matrix.width)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    }
    return Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** Opens the camera to scan a QR code. The scanner asks for the camera itself. */
@Composable
internal fun rememberCodeScanner(onScanned: (String) -> Unit): () -> Unit {
    val prompt = stringResource(R.string.scan_prompt)
    val launcher = rememberLauncherForActivityResult(ScanContract()) { result -> result.contents?.let(onScanned) }
    return {
        launcher.launch(
            ScanOptions()
                .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                .setPrompt(prompt)
                .setBeepEnabled(false)
                .setOrientationLocked(false),
        )
    }
}

/** What was typed or scanned to connect someone: a whole code, or just an ID. */
internal sealed interface Link {
    data class Code(val code: ProfileCode, val scanned: Boolean) : Link
    data class Id(val id: String, val timeline: Timeline?) : Link

    val profileId: String get() = when (this) {
        is Code -> code.id
        is Id -> id
    }

    fun applyTo(person: Person): Person = when (this) {
        is Code -> person.connectedTo(code, scanned)
        is Id -> if (id == person.profileId) person else {
            person.copy(profileId = id, key = null, keyVerified = false, kind = timeline?.kind ?: person.kind)
        }
    }

    companion object {
        fun parse(text: String, scanned: Boolean, timelines: List<Timeline>): Link? =
            ProfileCode.parse(text)?.let { Code(it, scanned) }
                ?: ProfileId.parse(text)?.let { id -> Id(id, timelines.firstOrNull { it.profileId == id }) }
    }
}

/**
 * Where a person's code or ID goes: scanned, pasted, or picked from the timelines on this phone (F141, F143). [onLink]
 * gets null while the field is empty or can't be used, and [onValid] tells the two apart.
 */
@Composable
internal fun ConnectFields(
    me: Timeline?,
    person: Person?,
    people: List<Person>,
    timelines: List<Timeline>,
    onLink: (Link?) -> Unit,
    onValid: (Boolean) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    var scanned by rememberSaveable { mutableStateOf<String?>(null) }
    val link = remember(text, scanned, timelines) { Link.parse(text, scanned = text == scanned, timelines) }
    val taken = people.firstOrNull { it.profileId == link?.profileId && it.uid != person?.uid }.takeIf { link != null }
    val problem = when {
        text.isBlank() -> null
        link == null -> stringResource(R.string.code_bad)
        link.profileId == me?.profileId -> stringResource(R.string.code_own)
        taken != null -> stringResource(R.string.already_connected, taken.name)
        else -> null
    }

    fun change(new: String, fromCamera: Boolean) {
        text = new
        if (fromCamera) scanned = new
        val found = Link.parse(new, fromCamera, timelines)
        val free = found != null && found.profileId != me?.profileId && people.none { it.profileId == found.profileId && it.uid != person?.uid }
        onLink(found.takeIf { free })
        onValid(new.isBlank() || free)
    }
    val scan = rememberCodeScanner { change(it, fromCamera = true) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { change(it, fromCamera = false) },
            label = { Text(stringResource(R.string.code_or_id)) },
            isError = problem != null,
            maxLines = 2,
            supportingText = {
                Text(
                    problem ?: (link as? Link.Code)?.let { stringResource(R.string.connected_to, it.code.name) }
                        ?: (link as? Link.Id)?.timeline?.let { stringResource(R.string.connected_to, it.name) }
                        ?: stringResource(R.string.code_hint),
                )
            },
            trailingIcon = {
                IconButton(onClick = scan) { Icon(painterResource(R.drawable.ic_qr), stringResource(R.string.scan_code)) }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        val taken = people.mapNotNull { it.profileId }.toSet()
        val here = timelines.filter { it.id != me?.id && (it.profileId !in taken || it.profileId == person?.profileId) }
        if (here.isNotEmpty()) {
            SectionLabel(stringResource(R.string.on_this_phone))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                here.forEach { timeline ->
                    val on = link?.profileId == timeline.profileId
                    FilterChip(
                        selected = on,
                        onClick = { change(if (on) "" else ProfileId.format(timeline.profileId), fromCamera = false) },
                        label = { Text(timeline.name) },
                    )
                }
            }
        }
    }
}

/** Connects a person that is there already, such as a dummy whose cards should stay (F143). */
@Composable
internal fun ConnectDialog(person: Person, me: Timeline, people: List<Person>, timelines: List<Timeline>, onSave: (Person) -> Unit, onDismiss: () -> Unit) {
    var link by remember { mutableStateOf<Link?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.connect_person, person.name)) },
        text = { ConnectFields(me, person, people, timelines, onLink = { link = it }, onValid = {}) },
        confirmButton = {
            TextButton(enabled = link != null, onClick = { link?.let { onSave(it.applyTo(person)) } }) {
                Text(stringResource(R.string.connect))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
