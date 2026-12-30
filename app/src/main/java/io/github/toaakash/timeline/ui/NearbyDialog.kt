package io.github.toaakash.timeline.ui

import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.data.PreparedShare
import io.github.toaakash.timeline.data.ShareOpenResult
import io.github.toaakash.timeline.share.NearbyShare
import io.github.toaakash.timeline.share.NearbyState
import io.github.toaakash.timeline.timeline.Timeline

/** Sends [share] to a phone nearby, or waits for one when it is null (F146). Closing it ends the connection. */
@Composable
internal fun NearbyDialog(
    nearby: NearbyShare,
    me: Timeline,
    share: PreparedShare?,
    onReceived: (ShareOpenResult) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val view = LocalView.current
    val state by nearby.state.collectAsStateWithLifecycle()
    var allowed by remember { mutableStateOf(NearbyShare.isAllowed(context)) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        allowed = NearbyShare.isAllowed(context)
    }

    fun begin() = if (share == null) nearby.receive(me) else nearby.send(me, share)
    LaunchedEffect(allowed) {
        if (!allowed) ask.launch(NearbyShare.permissions.toTypedArray())
        // Turning the phone comes back here while something is going on.
        else if (nearby.state.value == NearbyState.Idle) begin()
    }
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
            if (activity?.isChangingConfigurations != true) nearby.stop()
        }
    }
    LaunchedEffect(state) { (state as? NearbyState.Received)?.let { onReceived(it.result) } }

    val now = state
    AlertDialog(
        onDismissRequest = {}, // A stray tap must not break a transfer.
        title = { Text(stringResource(if (share == null) R.string.receive_nearby else R.string.send_nearby)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!allowed) {
                    Text(stringResource(R.string.nearby_permission))
                    return@Column
                }
                when (now) {
                    NearbyState.Idle, is NearbyState.Received -> LinearProgressIndicator()
                    is NearbyState.Searching -> {
                        Text(stringResource(R.string.nearby_searching))
                        LinearProgressIndicator()
                        now.phones.forEach { phone ->
                            val expected = share?.recipients?.any { it.profileId == phone.profileId } == true
                            ListCard(onClick = { nearby.connect(phone) }, title = phone.name) {
                                if (!expected) DetailText(stringResource(R.string.nearby_not_chosen))
                            }
                        }
                    }
                    NearbyState.Visible -> {
                        Text(stringResource(R.string.nearby_visible, me.name))
                        LinearProgressIndicator()
                    }
                    is NearbyState.Connecting -> {
                        Text(stringResource(R.string.nearby_connecting, now.name))
                        LinearProgressIndicator()
                    }
                    is NearbyState.Confirm -> {
                        Text(now.name, style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.nearby_compare, now.digits))
                    }
                    NearbyState.WaitingForOther -> {
                        Text(stringResource(R.string.nearby_wait_other))
                        LinearProgressIndicator()
                    }
                    is NearbyState.Sending -> {
                        Text(stringResource(R.string.nearby_transfer, now.percent))
                        LinearProgressIndicator(progress = { now.percent / 100f }, modifier = Modifier.fillMaxWidth())
                    }
                    NearbyState.Receiving -> {
                        Text(stringResource(R.string.nearby_receiving))
                        LinearProgressIndicator()
                    }
                    is NearbyState.Sent -> Text(
                        now.to?.let { stringResource(R.string.nearby_sent, it.name) } ?: stringResource(R.string.nearby_sent_locked),
                    )
                    NearbyState.Failed -> Text(stringResource(R.string.nearby_failed))
                    NearbyState.Unavailable -> Text(stringResource(R.string.nearby_unavailable))
                }
            }
        },
        confirmButton = {
            when {
                !allowed -> TextButton(onClick = { ask.launch(NearbyShare.permissions.toTypedArray()) }) { Text(stringResource(R.string.nearby_allow)) }
                now is NearbyState.Confirm -> TextButton(onClick = { nearby.confirm(true) }) { Text(stringResource(R.string.nearby_same)) }
                now == NearbyState.Failed -> TextButton(onClick = { begin() }) { Text(stringResource(R.string.try_again)) }
                now is NearbyState.Sent && (share?.recipients?.size ?: 0) > 1 ->
                    TextButton(onClick = { begin() }) { Text(stringResource(R.string.nearby_another)) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(if (now is NearbyState.Sent) R.string.done else R.string.cancel)) }
        },
    )
}
