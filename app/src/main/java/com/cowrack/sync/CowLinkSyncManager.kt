package com.cowrack.sync

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WifiManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

data class CowSyncPacket(
    val peerId: String,
    val appName: String,
    val bpm: Float,
    val beatPhase: Float,
    val quantum: Int,
    val isPlaying: Boolean,
    val rootNote: Int, // -1 if unset
    val scaleIndex: Int, // -1 if unset
    val timestampMs: Long
) {
    fun encode(): String =
        "COWSYNC1|$peerId|$appName|${String.format(java.util.Locale.US, "%.2f", bpm)}|" +
            "${String.format(java.util.Locale.US, "%.4f", beatPhase)}|$quantum|${if (isPlaying) 1 else 0}|$rootNote|$scaleIndex|$timestampMs"

    companion object {
        fun decode(raw: String): CowSyncPacket? {
            val parts = raw.trim().split("|")
            if (parts.size < 10 || parts[0] != "COWSYNC1") return null
            return CowSyncPacket(
                peerId = parts[1],
                appName = parts[2],
                bpm = parts[3].toFloatOrNull()?.coerceIn(30f, 260f) ?: return null,
                beatPhase = parts[4].toFloatOrNull()?.coerceIn(0f, 1f) ?: 0f,
                quantum = parts[5].toIntOrNull()?.coerceIn(1, 16) ?: 4,
                isPlaying = parts[6] == "1",
                rootNote = parts[7].toIntOrNull() ?: -1,
                scaleIndex = parts[8].toIntOrNull() ?: -1,
                timestampMs = parts[9].toLongOrNull() ?: 0L
            )
        }
    }
}

data class LinkPeerInfo(
    val peerId: String,
    val appName: String,
    val bpm: Float,
    val lastSeenMs: Long
)

data class LinkSyncState(
    val enabled: Boolean = false,
    val scaleSyncEnabled: Boolean = true,
    val sessionBpm: Float = 124f,
    val beatPhase: Float = 0f,
    val quantum: Int = 4,
    val peers: List<LinkPeerInfo> = emptyList(),
    val syncedKeyLabel: String = "Off"
)

/**
 * Ableton Link-inspired LAN UDP multicast + Android CowSuite Inter-App Sync manager.
 * Bridges tempo, beat phase, transport, and key/scale between CowRack, CowDrums, and Spellchord.
 */
class CowLinkSyncManager(
    private val context: Context,
    private val onRemoteBpmChanged: (Float) -> Unit,
    private val onRemotePlayChanged: (Boolean) -> Unit,
    private val onRemoteScaleChanged: (rootNote: Int, scaleIdx: Int) -> Unit
) {
    companion object {
        const val MULTICAST_GROUP = "224.76.78.75"
        const val SYNC_PORT = 20808
        const val ACTION_COWSUITE_SYNC = "com.cowsuite.action.CLOCK_SYNC"
        private val NOTE_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    }

    val selfPeerId: String = "cr_${UUID.randomUUID().toString().take(8)}"
    private val _state = MutableStateFlow(LinkSyncState())
    val state: StateFlow<LinkSyncState> = _state.asStateFlow()

    private val running = AtomicBoolean(false)
    private val activePeers = ConcurrentHashMap<String, LinkPeerInfo>()
    private var multicastLock: WifiManager.MulticastLock? = null
    private var txThread: Thread? = null
    private var rxThread: Thread? = null
    private var receiverRegistered = false

    @Volatile var localBpm: Float = 124f
    @Volatile var localPlaying: Boolean = true
    @Volatile var localRootNote: Int = 0
    @Volatile var localScaleIndex: Int = 2
    private var phaseStartNs: Long = System.nanoTime()

    private val cowSuiteReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action != ACTION_COWSUITE_SYNC || !_state.value.enabled) return
            val payload = intent.getStringExtra("packet")
            if (payload != null) {
                CowSyncPacket.decode(payload)?.let { handleIncomingPacket(it) }
                return
            }
            val sender = intent.getStringExtra("app") ?: "CowSuite"
            val peerId = intent.getStringExtra("peerId") ?: sender
            if (peerId == selfPeerId) return
            val bpm = intent.getFloatExtra("bpm", localBpm)
            val playing = intent.getBooleanExtra("playing", localPlaying)
            val root = intent.getIntExtra("rootNote", -1)
            val scale = intent.getIntExtra("scaleIndex", -1)
            handleIncomingPacket(
                CowSyncPacket(peerId, sender, bpm, 0f, _state.value.quantum, playing, root, scale, System.currentTimeMillis())
            )
        }
    }

    fun setEnabled(enabled: Boolean) {
        if (enabled == _state.value.enabled) return
        _state.update { it.copy(enabled = enabled) }
        if (enabled) start() else stop()
    }

    fun setScaleSyncEnabled(enabled: Boolean) {
        _state.update { it.copy(scaleSyncEnabled = enabled) }
    }

    fun setQuantum(q: Int) {
        _state.update { it.copy(quantum = q.coerceIn(1, 16)) }
    }

    fun updateLocalState(bpm: Float, playing: Boolean) {
        localBpm = bpm.coerceIn(30f, 260f)
        localPlaying = playing
        _state.update { it.copy(sessionBpm = localBpm) }
    }

    fun updateLocalScale(root: Int, scaleIdx: Int) {
        localRootNote = root.coerceIn(0, 11)
        localScaleIndex = scaleIdx.coerceIn(0, 9)
    }

    private fun currentBeatPhase(): Float {
        val elapsedSec = (System.nanoTime() - phaseStartNs) / 1_000_000_000.0
        val beatsPerSec = localBpm / 60.0
        val q = _state.value.quantum.coerceAtLeast(1)
        return ((elapsedSec * beatsPerSec) % q / q).toFloat().coerceIn(0f, 1f)
    }

    private fun start() {
        if (running.getAndSet(true)) return
        phaseStartNs = System.nanoTime()
        runCatching {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            multicastLock = wm?.createMulticastLock("CowRackLink")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }
        registerCowSuiteReceiver()
        startNetworkThreads()
    }

    fun stop() {
        running.set(false)
        txThread?.interrupt()
        rxThread?.interrupt()
        txThread = null
        rxThread = null
        unregisterCowSuiteReceiver()
        runCatching { multicastLock?.let { if (it.isHeld) it.release() } }
        multicastLock = null
        activePeers.clear()
        _state.update { it.copy(peers = emptyList()) }
    }

    private fun registerCowSuiteReceiver() {
        if (receiverRegistered) return
        runCatching {
            val filter = IntentFilter(ACTION_COWSUITE_SYNC)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(cowSuiteReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                context.registerReceiver(cowSuiteReceiver, filter)
            }
            receiverRegistered = true
        }
    }

    private fun unregisterCowSuiteReceiver() {
        if (!receiverRegistered) return
        runCatching { context.unregisterReceiver(cowSuiteReceiver) }
        receiverRegistered = false
    }

    private fun startNetworkThreads() {
        txThread = Thread({
            var socket: MulticastSocket? = null
            try {
                socket = MulticastSocket()
                val group = InetAddress.getByName(MULTICAST_GROUP)
                while (running.get() && !Thread.currentThread().isInterrupted) {
                    val phase = currentBeatPhase()
                    val pkt = CowSyncPacket(
                        peerId = selfPeerId,
                        appName = "CowRack Modular Synth",
                        bpm = localBpm,
                        beatPhase = phase,
                        quantum = _state.value.quantum,
                        isPlaying = localPlaying,
                        rootNote = localRootNote,
                        scaleIndex = localScaleIndex,
                        timestampMs = System.currentTimeMillis()
                    )
                    val encoded = pkt.encode()
                    val bytes = encoded.toByteArray(Charsets.UTF_8)
                    runCatching {
                        socket.send(DatagramPacket(bytes, bytes.size, group, SYNC_PORT))
                    }
                    // Also broadcast local inter-app CowSuite intent for CowDrums / Spellchord on same device
                    runCatching {
                        val intent = Intent(ACTION_COWSUITE_SYNC).apply {
                            putExtra("packet", encoded)
                            putExtra("app", "CowRack Modular Synth")
                            putExtra("peerId", selfPeerId)
                            putExtra("bpm", localBpm)
                            putExtra("playing", localPlaying)
                            putExtra("rootNote", localRootNote)
                            putExtra("scaleIndex", localScaleIndex)
                        }
                        context.sendBroadcast(intent)
                    }

                    // Prune stale peers (> 4 seconds silent)
                    val now = System.currentTimeMillis()
                    activePeers.entries.removeIf { now - it.value.lastSeenMs > 4000L }
                    _state.update {
                        it.copy(
                            beatPhase = phase,
                            peers = activePeers.values.sortedBy { p -> p.appName }
                        )
                    }
                    Thread.sleep(250)
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { socket?.close() }
            }
        }, "CowLink-TX").apply { isDaemon = true; start() }

        rxThread = Thread({
            var socket: MulticastSocket? = null
            try {
                val group = InetAddress.getByName(MULTICAST_GROUP)
                socket = MulticastSocket(SYNC_PORT).apply {
                    reuseAddress = true
                    soTimeout = 1000
                }
                runCatching {
                    val nif = NetworkInterface.getNetworkInterfaces()?.toList()
                        ?.firstOrNull { it.isUp && !it.isLoopback && it.supportsMulticast() }
                    if (nif != null) {
                        socket.joinGroup(java.net.InetSocketAddress(group, SYNC_PORT), nif)
                    } else {
                        @Suppress("DEPRECATION")
                        socket.joinGroup(group)
                    }
                }
                val buf = ByteArray(512)
                while (running.get() && !Thread.currentThread().isInterrupted) {
                    val dp = DatagramPacket(buf, buf.size)
                    val got = runCatching { socket.receive(dp); true }.getOrDefault(false)
                    if (!got) continue
                    val raw = String(dp.data, 0, dp.length, Charsets.UTF_8)
                    CowSyncPacket.decode(raw)?.let { handleIncomingPacket(it) }
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { socket?.close() }
            }
        }, "CowLink-RX").apply { isDaemon = true; start() }
    }

    fun handleIncomingPacket(pkt: CowSyncPacket) {
        if (pkt.peerId == selfPeerId) return
        activePeers[pkt.peerId] = LinkPeerInfo(
            peerId = pkt.peerId,
            appName = pkt.appName,
            bpm = pkt.bpm,
            lastSeenMs = System.currentTimeMillis()
        )
        if (abs(pkt.bpm - localBpm) > 0.25f) {
            localBpm = pkt.bpm
            onRemoteBpmChanged(pkt.bpm)
        }
        if (pkt.isPlaying != localPlaying) {
            localPlaying = pkt.isPlaying
            onRemotePlayChanged(pkt.isPlaying)
        }
        if (_state.value.scaleSyncEnabled && pkt.rootNote in 0..11 && pkt.scaleIndex in 0..9) {
            localRootNote = pkt.rootNote
            localScaleIndex = pkt.scaleIndex
            onRemoteScaleChanged(pkt.rootNote, pkt.scaleIndex)
            _state.update {
                it.copy(syncedKeyLabel = "${NOTE_NAMES[pkt.rootNote]} (Scale #${pkt.scaleIndex})")
            }
        }
    }
}
