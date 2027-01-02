package com.cowrack.desktop

import java.net.DatagramPacket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.util.concurrent.atomic.AtomicBoolean

/** CowLink LAN UDP multicast sync (224.76.78.75:20808) compatible with Android & iOS CowRack/CowDrums. */
class DesktopCowLinkManager(
    private val onRemoteBpm: (Float) -> Unit
) {
    private val running = AtomicBoolean(false)
    private var socket: MulticastSocket? = null
    private var rxThread: Thread? = null
    private val groupAddr = InetAddress.getByName("224.76.78.75")
    private val port = 20808

    val isEnabled: Boolean get() = running.get()

    fun start(): Boolean {
        if (running.getAndSet(true)) return true
        return runCatching {
            val s = MulticastSocket(port).apply {
                reuseAddress = true
                soTimeout = 500
                runCatching { joinGroup(InetSocketAddress(groupAddr, port), NetworkInterface.getByInetAddress(InetAddress.getLocalHost())) }
                    .onFailure { @Suppress("DEPRECATION") joinGroup(groupAddr) }
            }
            socket = s
            rxThread = Thread(::rxLoop, "CowRack-CowLink-Desktop").apply {
                isDaemon = true
                start()
            }
            true
        }.getOrElse {
            running.set(false)
            false
        }
    }

    fun stop() {
        running.set(false)
        runCatching { socket?.close() }
        socket = null
        rxThread = null
    }

    fun broadcastTempo(bpm: Float, playing: Boolean) {
        val s = socket ?: return
        if (!running.get()) return
        runCatching {
            val payload = "COWLINK|BPM=${"%.2f".format(bpm)}|PLAY=${if (playing) 1 else 0}".toByteArray(Charsets.UTF_8)
            s.send(DatagramPacket(payload, payload.size, groupAddr, port))
        }
    }

    private fun rxLoop() {
        val buf = ByteArray(512)
        val packet = DatagramPacket(buf, buf.size)
        while (running.get()) {
            val s = socket ?: break
            runCatching {
                s.receive(packet)
                val msg = String(packet.data, 0, packet.length, Charsets.UTF_8)
                if (msg.startsWith("COWLINK|")) {
                    for (part in msg.split('|')) {
                        if (part.startsWith("BPM=")) {
                            val bpm = part.removePrefix("BPM=").toFloatOrNull()
                            if (bpm != null && bpm in 40f..240f) onRemoteBpm(bpm)
                        }
                    }
                }
            }
        }
    }
}
