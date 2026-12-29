package io.github.toaakash.timeline.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.data.AudioStore
import java.util.Locale
import kotlinx.coroutines.delay

private const val MAX_RECORDING_MILLIS = 15 * 60 * 1000

@Composable
internal fun rememberAudioStore(): AudioStore {
    val context = LocalContext.current
    return remember(context) { AudioStore(context) }
}

/** Minutes and seconds, such as 2:05. */
internal fun clockText(millis: Long): String {
    val seconds = millis / 1000
    return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
}

/** One recording under way. */
private class Recording(context: Context, private val store: AudioStore, onFull: () -> Unit) {
    val name = store.newName()
    val startedAt = SystemClock.elapsedRealtime()

    @Suppress("DEPRECATION")
    private val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()

    init {
        try {
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioEncodingBitRate(64_000)
            recorder.setAudioSamplingRate(44_100)
            recorder.setMaxDuration(MAX_RECORDING_MILLIS)
            recorder.setOnInfoListener { _, what, _ ->
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) onFull()
            }
            recorder.setOutputFile(store.file(name).path)
            recorder.prepare()
            recorder.start()
        } catch (e: Exception) {
            recorder.release()
            store.delete(name)
            throw e
        }
    }

    /** Ends the recording. Null if there was nothing in it, such as when it was stopped at once. */
    fun finish(): String? {
        val worked = runCatching { recorder.stop() }.isSuccess
        recorder.release()
        if (!worked) store.delete(name)
        return name.takeIf { worked }
    }
}

/**
 * Voice notes with a button to record more (F107). Leaving the app or the editor ends a recording and
 * keeps what was said. [onBusy] is true while recording.
 */
@Composable
internal fun VoiceNotesEditor(
    names: List<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    onBusy: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val store = rememberAudioStore()
    var recording by remember { mutableStateOf<Recording?>(null) }
    var elapsed by remember { mutableLongStateOf(0L) }
    val add by rememberUpdatedState(onAdd)

    fun stop() {
        val current = recording ?: return
        recording = null
        current.finish()?.let { add(it) }
        onBusy(false)
    }

    fun start() {
        runCatching { Recording(context, store, onFull = ::stop) }
            .onSuccess {
                recording = it
                onBusy(true)
            }
            .onFailure { Toast.makeText(context, R.string.voice_failed, Toast.LENGTH_LONG).show() }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) start() else Toast.makeText(context, R.string.voice_blocked, Toast.LENGTH_LONG).show()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { stop() }
    // The editor is closing without saving, so the recording goes too.
    DisposableEffect(Unit) { onDispose { recording?.finish()?.let(store::delete) } }
    LaunchedEffect(recording) {
        while (true) {
            val current = recording ?: break
            elapsed = SystemClock.elapsedRealtime() - current.startedAt
            delay(250)
        }
    }

    Column {
        VoiceNoteList(names, onRemove)
        if (recording == null) {
            OutlinedButton(onClick = {
                val allowed = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                if (allowed == PackageManager.PERMISSION_GRANTED) start() else permission.launch(Manifest.permission.RECORD_AUDIO)
            }) {
                Icon(painterResource(R.drawable.ic_mic), null, Modifier.padding(end = 8.dp))
                Text(stringResource(R.string.voice_record))
            }
        } else {
            OutlinedButton(onClick = ::stop) {
                Icon(painterResource(R.drawable.ic_stop), null, Modifier.padding(end = 8.dp))
                Text(stringResource(R.string.voice_stop, clockText(elapsed)))
            }
        }
    }
}

/** Voice notes that can be played, one at a time. */
@Composable
internal fun VoiceNoteList(names: List<String>, onRemove: ((String) -> Unit)? = null) {
    val store = rememberAudioStore()
    var playing by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var activePlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { playing = null }

    val current = playing
    DisposableEffect(current) {
        progress = 0f
        val player = current?.let { name ->
            runCatching {
                MediaPlayer().apply {
                    setOnCompletionListener { playing = null }
                    setDataSource(store.file(name).path)
                    prepare()
                    start()
                }
            }.getOrNull()
        }
        if (player == null) playing = null
        activePlayer = player
        onDispose {
            activePlayer = null
            player?.release()
        }
    }
    LaunchedEffect(current) {
        while (current != null) {
            activePlayer?.let { player ->
                runCatching { progress = player.currentPosition.toFloat() / player.duration.coerceAtLeast(1) }
            }
            delay(200)
        }
    }

    names.forEach { name ->
        val length by produceState<Long?>(null, name) { value = store.durationMillis(name) }
        val on = name == current
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(onClick = { playing = if (on) null else name }) {
                Icon(
                    painterResource(if (on) R.drawable.ic_stop else R.drawable.ic_play),
                    stringResource(if (on) R.string.voice_stop_playing else R.string.voice_play),
                )
            }
            LinearProgressIndicator(progress = { if (on) progress.coerceIn(0f, 1f) else 0f }, modifier = Modifier.weight(1f))
            Text(length?.let(::clockText) ?: "–", Modifier.padding(horizontal = 8.dp))
            onRemove?.let {
                IconButton(onClick = {
                    if (on) playing = null
                    it(name)
                }) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.voice_remove)) }
            }
        }
    }
}
