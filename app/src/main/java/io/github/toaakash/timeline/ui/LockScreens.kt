package io.github.toaakash.timeline.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.lock.AppLockStore
import io.github.toaakash.timeline.lock.Biometrics
import io.github.toaakash.timeline.lock.MAX_PIN
import io.github.toaakash.timeline.lock.MIN_PIN
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Covers the app until the PIN, a fingerprint or a face opens it (F108). */
@Composable
internal fun LockScreen(store: AppLockStore, onUnlock: () -> Unit) {
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var waitLeft by remember { mutableLongStateOf(store.waitUntil - System.currentTimeMillis()) }
    val biometrics = activity != null && store.useBiometrics && Biometrics.available(activity)

    BackHandler { activity?.moveTaskToBack(true) }
    LaunchedEffect(Unit) { if (biometrics) Biometrics.ask(activity, onUnlock) }
    LaunchedEffect(waitLeft > 0) {
        while (waitLeft > 0) {
            delay(500)
            waitLeft = store.waitUntil - System.currentTimeMillis()
        }
    }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            modifier = Modifier.safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(32.dp),
        ) {
            Icon(painterResource(R.drawable.ic_lock), contentDescription = null, modifier = Modifier.size(40.dp))
            Text(stringResource(R.string.unlock_title), style = MaterialTheme.typography.headlineSmall)
            PasswordField(
                value = pin,
                onChange = {
                    pin = it.digits()
                    wrong = false
                },
                label = stringResource(R.string.pin),
                isNumber = true,
                isError = wrong,
            )
            when {
                waitLeft > 0 -> Text(stringResource(R.string.pin_wait, clockText(waitLeft + 999)))
                wrong -> Text(stringResource(R.string.pin_wrong), color = MaterialTheme.colorScheme.error)
            }
            Button(
                enabled = pin.length >= MIN_PIN && waitLeft <= 0 && !checking,
                onClick = {
                    checking = true
                    scope.launch {
                        val right = withContext(Dispatchers.Default) { store.check(pin) }
                        checking = false
                        pin = ""
                        wrong = !right
                        waitLeft = store.waitUntil - System.currentTimeMillis()
                        if (right) onUnlock()
                    }
                },
            ) { Text(stringResource(R.string.unlock)) }
            if (biometrics) {
                TextButton(onClick = { Biometrics.ask(activity, onUnlock) }) {
                    Text(stringResource(R.string.app_lock_biometric))
                }
            }
        }
    }
}

private fun String.digits(): String = filter { it in '0'..'9' }.take(MAX_PIN)

/** Turns the lock on and off (F108). [onChange] runs after either, so the widget can hide or show its card. */
@Composable
internal fun AppLockSettings(store: AppLockStore, onChange: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    var on by remember { mutableStateOf(store.isOn) }
    var useBiometrics by remember { mutableStateOf(store.useBiometrics) }
    var choosingPin by remember { mutableStateOf(false) }

    SubScreen(stringResource(R.string.app_lock), onBack) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
        ) {
            Text(stringResource(R.string.app_lock_hint))
            Text(stringResource(R.string.app_lock_forgot))
            Text(stringResource(R.string.app_lock_hidden))
            if (!on) {
                Button(onClick = { choosingPin = true }) { Text(stringResource(R.string.app_lock_set)) }
            } else {
                if (Biometrics.available(context)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().toggleable(value = useBiometrics, role = Role.Switch) {
                            useBiometrics = it
                            store.useBiometrics = it
                        }.padding(vertical = 8.dp),
                    ) {
                        Text(stringResource(R.string.app_lock_biometric), Modifier.weight(1f))
                        Switch(checked = useBiometrics, onCheckedChange = null)
                    }
                }
                OutlinedButton(onClick = { choosingPin = true }) { Text(stringResource(R.string.app_lock_change)) }
                OutlinedButton(onClick = {
                    store.turnOff()
                    on = false
                    onChange()
                }) { Text(stringResource(R.string.app_lock_off)) }
            }
        }
    }

    if (choosingPin) {
        PinDialog(
            onDismiss = { choosingPin = false },
            onPin = { pin ->
                withContext(Dispatchers.Default) { store.setPin(pin) }
                on = true
                choosingPin = false
                onChange()
            },
        )
    }
}

@Composable
private fun PinDialog(onDismiss: () -> Unit, onPin: suspend (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    val differs = second.isNotEmpty() && first != second
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.app_lock)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PasswordField(first, { first = it.digits() }, stringResource(R.string.pin_new, MIN_PIN, MAX_PIN), isNumber = true)
                PasswordField(second, { second = it.digits() }, stringResource(R.string.pin_repeat), isNumber = true, isError = differs)
                if (differs) Text(stringResource(R.string.pin_differs), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(
                enabled = first.length >= MIN_PIN && first == second && !saving,
                onClick = {
                    saving = true
                    scope.launch { onPin(first) }
                },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
