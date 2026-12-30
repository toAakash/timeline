package io.github.toaakash.timeline.share

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailabilityLight
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import io.github.toaakash.timeline.data.PreparedShare
import io.github.toaakash.timeline.data.ShareOpenResult
import io.github.toaakash.timeline.data.ShareService
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.ProfileId
import io.github.toaakash.timeline.timeline.Timeline
import java.io.DataInputStream
import java.io.FileInputStream
import java.io.SequenceInputStream
import java.nio.ByteBuffer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A phone nearby that is ready to receive, and the ID of the timeline that is open on it. */
data class NearbyPhone(val endpoint: String, val name: String, val profileId: String?)

sealed interface NearbyState {
    data object Idle : NearbyState
    data class Searching(val phones: List<NearbyPhone> = emptyList()) : NearbyState
    data object Visible : NearbyState
    data class Connecting(val name: String) : NearbyState

    /** Both phones show [digits], which only match if nobody sits in between. */
    data class Confirm(val name: String, val digits: String) : NearbyState
    data object WaitingForOther : NearbyState
    data class Sending(val percent: Int) : NearbyState
    data object Receiving : NearbyState

    /** The other phone has all of it, and [to] is who opened it there. Null if it is locked for someone else. */
    data class Sent(val to: Person?) : NearbyState
    data class Received(val result: ShareOpenResult) : NearbyState
    data object Failed : NearbyState

    /** The phone has no Google Play services. */
    data object Unavailable : NearbyState
}

/**
 * Sends a share file to a phone nearby, or receives one (F146). Google's Nearby Connections finds the phone and picks
 * the way: the same Wi-Fi, a direct Wi-Fi link or Bluetooth. None of them needs the internet or its permission. The
 * file is locked for its recipient anyway (F150), so the way it takes doesn't have to be trusted.
 */
class NearbyShare(context: Context, private val shares: ShareService, private val scope: CoroutineScope) {
    private val appContext = context.applicationContext
    private val client by lazy { Nearby.getConnectionsClient(appContext) }
    private val _state = MutableStateFlow<NearbyState>(NearbyState.Idle)
    val state: StateFlow<NearbyState> = _state.asStateFlow()

    private var sending: PreparedShare? = null
    private var peer: String? = null
    private lateinit var myInfo: ByteArray

    /** Looks for phones that wait to receive [share]. */
    fun send(me: Timeline, share: PreparedShare) = start(me) {
        sending = share
        _state.value = NearbyState.Searching()
        client.startDiscovery(SERVICE, discovery, DiscoveryOptions.Builder().setStrategy(STRATEGY).build())
            .addOnFailureListener { fail() }
    }

    /** Makes this phone visible to phones that want to send. */
    fun receive(me: Timeline) = start(me) {
        _state.value = NearbyState.Visible
        client.startAdvertising(infoOf(me), SERVICE, connection, AdvertisingOptions.Builder().setStrategy(STRATEGY).build())
            .addOnFailureListener { fail() }
    }

    private fun start(me: Timeline, begin: () -> Unit) {
        stop()
        myInfo = infoOf(me)
        if (GoogleApiAvailabilityLight.getInstance().isGooglePlayServicesAvailable(appContext) != ConnectionResult.SUCCESS) {
            _state.value = NearbyState.Unavailable
        } else {
            begin()
        }
    }

    fun connect(phone: NearbyPhone) {
        if (_state.value !is NearbyState.Searching) return
        _state.value = NearbyState.Connecting(phone.name)
        client.requestConnection(myInfo, phone.endpoint, connection).addOnFailureListener { fail() }
    }

    /** Answers whether the digits on both phones are the same. */
    fun confirm(same: Boolean) {
        val endpoint = peer ?: return
        if (same) {
            _state.value = NearbyState.WaitingForOther
            client.acceptConnection(endpoint, payloads).addOnFailureListener { fail() }
        } else {
            client.rejectConnection(endpoint)
            stop()
        }
    }

    /** Ends whatever is going on. */
    fun stop() {
        if (_state.value != NearbyState.Idle && _state.value != NearbyState.Unavailable) endAll()
        sending = null
        peer = null
        _state.value = NearbyState.Idle
    }

    private fun endAll() {
        client.stopDiscovery()
        client.stopAdvertising()
        client.stopAllEndpoints()
    }

    private fun fail() {
        if (_state.value.isOver) return
        endAll()
        _state.value = NearbyState.Failed
    }

    private val NearbyState.isOver
        get() = this is NearbyState.Received || this is NearbyState.Sent || this == NearbyState.Idle || this == NearbyState.Failed

    private val discovery = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpoint: String, info: DiscoveredEndpointInfo) {
            val now = _state.value as? NearbyState.Searching ?: return
            val phone = phoneOf(endpoint, info.endpointInfo)
            _state.value = NearbyState.Searching(now.phones.filter { it.endpoint != endpoint } + phone)
        }

        override fun onEndpointLost(endpoint: String) {
            val now = _state.value as? NearbyState.Searching ?: return
            _state.value = NearbyState.Searching(now.phones.filter { it.endpoint != endpoint })
        }
    }

    private val connection = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpoint: String, info: ConnectionInfo) {
            // One phone at a time. Another that tries in the meantime is turned away.
            if (peer != null || _state.value.isOver) {
                client.rejectConnection(endpoint)
                return
            }
            peer = endpoint
            _state.value = NearbyState.Confirm(phoneOf(endpoint, info.endpointInfo).name, info.authenticationDigits)
        }

        override fun onConnectionResult(endpoint: String, result: ConnectionResolution) {
            if (endpoint != peer) return
            if (!result.status.isSuccess) return fail()
            client.stopDiscovery()
            client.stopAdvertising()
            val file = sending?.file
            if (file == null) {
                _state.value = NearbyState.Receiving
            } else {
                _state.value = NearbyState.Sending(0)
                // The size goes first. The stream also ends when the connection breaks, so only the size tells.
                val size = ByteBuffer.allocate(Long.SIZE_BYTES).putLong(file.length()).array().inputStream()
                client.sendPayload(endpoint, Payload.fromStream(SequenceInputStream(size, FileInputStream(file))))
                    .addOnFailureListener { fail() }
            }
        }

        override fun onDisconnected(endpoint: String) {
            if (endpoint == peer) fail()
        }
    }

    private val payloads = object : PayloadCallback() {
        override fun onPayloadReceived(endpoint: String, payload: Payload) {
            if (endpoint != peer) return
            val share = sending
            when (payload.type) {
                Payload.Type.STREAM -> if (share == null) {
                    val input = payload.asStream()?.asInputStream() ?: return fail()
                    scope.launch { take(endpoint, DataInputStream(input)) }
                }
                Payload.Type.BYTES -> if (share != null) {
                    val answer = payload.asBytes()?.decodeToString().orEmpty().split(':')
                    if (answer.first() != ALL_HERE) return fail()
                    val to = share.recipients.firstOrNull { it.profileId == answer.getOrNull(1) }
                    _state.value = NearbyState.Sent(to)
                    endAll()
                    if (to != null) scope.launch { shares.markSent(share, listOf(to)) }
                }
            }
        }

        override fun onPayloadTransferUpdate(endpoint: String, update: PayloadTransferUpdate) {
            val file = sending?.file
            if (update.status == PayloadTransferUpdate.Status.FAILURE) {
                fail()
            } else if (file != null && _state.value is NearbyState.Sending) {
                val percent = (update.bytesTransferred * 100 / file.length().coerceAtLeast(1)).toInt().coerceIn(0, 100)
                _state.value = NearbyState.Sending(maxOf(percent, (_state.value as NearbyState.Sending).percent))
            }
        }
    }

    /** Saves what comes in from [endpoint], opens it, and says whose it was. */
    private suspend fun take(endpoint: String, input: DataInputStream) {
        val size = withContext(Dispatchers.IO) { runCatching { input.readLong() }.getOrDefault(-1L) }
        val file = shares.receive(input)
        if (peer != endpoint || file == null || file.length() != size) {
            file?.delete()
            // A different peer means that it was stopped in the meantime.
            if (peer == endpoint) fail()
            return
        }
        val result = shares.open(file)
        if (peer != endpoint) return
        _state.value = NearbyState.Received(result)
        val opener = (result as? ShareOpenResult.Ready)?.share?.forTimeline?.profileId.orEmpty()
        client.sendPayload(endpoint, Payload.fromBytes("$ALL_HERE:$opener".toByteArray()))
    }

    companion object {
        private const val SERVICE = "io.github.toaakash.timeline.share"
        private const val ALL_HERE = "ok"
        private const val MAX_INFO_BYTES = 120
        private val STRATEGY = Strategy.P2P_POINT_TO_POINT

        /** What this Android version asks the user for before phones can find each other. */
        val permissions: List<String> = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> listOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.NEARBY_WIFI_DEVICES,
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> listOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION,
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> listOf(
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION,
            )
            else -> listOf(Manifest.permission.ACCESS_COARSE_LOCATION)
        }

        fun isAllowed(context: Context): Boolean =
            permissions.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

        /** The ID, then as much of the name as fits. */
        private fun infoOf(me: Timeline): ByteArray {
            var name = me.name
            while ("${me.profileId}$name".toByteArray().size > MAX_INFO_BYTES) name = name.dropLast(1)
            return "${me.profileId}\n$name".toByteArray()
        }

        private fun phoneOf(endpoint: String, info: ByteArray): NearbyPhone {
            val lines = info.decodeToString().lines()
            val name = lines.getOrNull(1)?.trim().orEmpty()
            return NearbyPhone(endpoint, name.ifEmpty { "?" }, ProfileId.parse(lines.first()))
        }
    }
}
