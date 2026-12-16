package com.cowrack.midi

import com.cowrack.model.MidiTransportAction
import com.cowrack.model.MidiTransportDecoder

/**
 * Bidirectional spec-compliant Apple / MMA Bluetooth Low Energy (BLE) MIDI 1.0 codec.
 *
 * Supports:
 * - Note On (0x9n) & Note Off (0x8n + 0x9n velocity=0)
 * - Control Change (0xBn)
 * - 14-bit Pitch Bend (0xEn)
 * - Channel Aftertouch (0xDn) & Polyphonic Key Pressure (0xAn)
 * - Program Change (0xCn)
 * - System Real-Time Timing Clock (0xF8), Start (0xFA), Continue (0xFB), Stop (0xFC)
 * - SysEx MMC transport commands & Running Status across multi-message BLE packets
 */
interface MidiInputListener {
    fun onNoteOn(channel: Int, note: Int, velocity: Float)
    fun onNoteOff(channel: Int, note: Int)
    fun onControlChange(channel: Int, cc: Int, value: Float)
    fun onPitchBend(channel: Int, normalizedBipolar: Float) // -1.0 .. +1.0
    fun onAftertouch(channel: Int, normalized: Float)
    fun onClockTick()
    fun onTransport(action: MidiTransportAction)
    fun onRawHex(hex: String, summary: String)
}

class BleMidiCodec(
    private val listener: MidiInputListener? = null
) {
    private var runningStatus = 0
    private var inSysEx = false
    private val sysExBuffer = ArrayList<Int>(16)

    fun reset() {
        runningStatus = 0
        inSysEx = false
        sysExBuffer.clear()
    }

    /**
     * Parses a BLE-MIDI GATT notification packet (Byte 0 = BLE header, Byte 1+ = timestamp/MIDI stream).
     */
    fun parseBlePacket(packet: ByteArray) {
        if (packet.size < 2) return
        val header = packet[0].toInt() and 0xFF
        if ((header and 0x80) == 0) return

        var i = 1
        val n = packet.size
        while (i < n) {
            val b = packet[i].toInt() and 0xFF

            if (inSysEx) {
                if (b == 0xF7) {
                    inSysEx = false
                    MidiTransportDecoder.decodeMmcSysEx(sysExBuffer)?.let { listener?.onTransport(it) }
                    sysExBuffer.clear()
                } else if ((b and 0x80) == 0 && sysExBuffer.size < 32) {
                    sysExBuffer.add(b)
                }
                i++
                continue
            }

            if ((b and 0x80) != 0) {
                // Consume BLE-MIDI timestamp byte
                i++
                if (i >= n) break
                val next = packet[i].toInt() and 0xFF
                if ((next and 0x80) != 0) {
                    val status = next
                    i++
                    if (status >= 0xF8) {
                        handleRealtime(status)
                        continue
                    }
                    if (status == 0xF0) {
                        inSysEx = true
                        sysExBuffer.clear()
                        sysExBuffer.add(0xF0)
                        runningStatus = 0
                        continue
                    }
                    if (status == 0xF7) {
                        inSysEx = false
                        MidiTransportDecoder.decodeMmcSysEx(sysExBuffer)?.let { listener?.onTransport(it) }
                        sysExBuffer.clear()
                        continue
                    }
                    if (status in 0xF1..0xF6) {
                        runningStatus = 0
                        when (status) {
                            0xF1, 0xF3 -> i += 1
                            0xF2 -> i += 2
                        }
                        continue
                    }
                    runningStatus = status
                }
            }

            val statusType = runningStatus and 0xF0
            val channel = runningStatus and 0x0F
            when (statusType) {
                0x90 -> {
                    if (i + 1 >= n) break
                    val note = packet[i].toInt() and 0x7F
                    val vel = packet[i + 1].toInt() and 0x7F
                    i += 2
                    if (vel > 0) {
                        val vNorm = (vel / 127f).coerceIn(0.01f, 1f)
                        listener?.onNoteOn(channel, note, vNorm)
                        emitHex(runningStatus, note, vel, "CH${channel + 1} NOTE ON #$note v=$vel")
                    } else {
                        listener?.onNoteOff(channel, note)
                        emitHex(runningStatus, note, 0, "CH${channel + 1} NOTE OFF #$note")
                    }
                }
                0x80 -> {
                    if (i + 1 >= n) break
                    val note = packet[i].toInt() and 0x7F
                    val vel = packet[i + 1].toInt() and 0x7F
                    i += 2
                    listener?.onNoteOff(channel, note)
                    emitHex(runningStatus, note, vel, "CH${channel + 1} NOTE OFF #$note")
                }
                0xB0 -> {
                    if (i + 1 >= n) break
                    val cc = packet[i].toInt() and 0x7F
                    val value = packet[i + 1].toInt() and 0x7F
                    i += 2
                    listener?.onControlChange(channel, cc, (value / 127f).coerceIn(0f, 1f))
                    emitHex(runningStatus, cc, value, "CH${channel + 1} CC$cc=$value")
                }
                0xE0 -> {
                    if (i + 1 >= n) break
                    val lsb = packet[i].toInt() and 0x7F
                    val msb = packet[i + 1].toInt() and 0x7F
                    i += 2
                    val bend14 = (msb shl 7) or lsb
                    val bipolar = ((bend14 - 8192) / 8192f).coerceIn(-1f, 1f)
                    listener?.onPitchBend(channel, bipolar)
                    emitHex(runningStatus, lsb, msb, "CH${channel + 1} BEND=${String.format("%.2f", bipolar)}")
                }
                0xD0 -> {
                    if (i >= n) break
                    val pressure = packet[i].toInt() and 0x7F
                    i += 1
                    listener?.onAftertouch(channel, (pressure / 127f).coerceIn(0f, 1f))
                    emitHex2(runningStatus, pressure, "CH${channel + 1} AT=$pressure")
                }
                0xA0 -> {
                    if (i + 1 >= n) break
                    val note = packet[i].toInt() and 0x7F
                    val pressure = packet[i + 1].toInt() and 0x7F
                    i += 2
                    listener?.onAftertouch(channel, (pressure / 127f).coerceIn(0f, 1f))
                    emitHex(runningStatus, note, pressure, "CH${channel + 1} POLY AT=$pressure")
                }
                0xC0 -> {
                    if (i >= n) break
                    val prog = packet[i].toInt() and 0x7F
                    i += 1
                    emitHex2(runningStatus, prog, "CH${channel + 1} PROG=$prog")
                }
                else -> i++
            }
        }
    }

    /**
     * Parses raw standard USB/UART MIDI byte stream (no BLE header/timestamps).
     */
    fun parseRawMidiBytes(msg: ByteArray, offset: Int, count: Int) {
        var i = offset
        val end = (offset + count).coerceAtMost(msg.size)
        while (i < end) {
            val b = msg[i].toInt() and 0xFF
            if (b >= 0xF8) {
                handleRealtime(b)
                i++
                continue
            }
            if (b >= 0x80) {
                runningStatus = b
                i++
                if (b == 0xF0) {
                    val sysEx = ArrayList<Int>(12)
                    sysEx.add(0xF0)
                    while (i < end && (msg[i].toInt() and 0xFF) != 0xF7) {
                        if (sysEx.size < 32) sysEx.add(msg[i].toInt() and 0xFF)
                        i++
                    }
                    if (i < end) i++
                    MidiTransportDecoder.decodeMmcSysEx(sysEx)?.let { listener?.onTransport(it) }
                    runningStatus = 0
                    continue
                } else if (b == 0xF1 || b == 0xF3) {
                    i++
                    continue
                } else if (b == 0xF2) {
                    i += 2
                    continue
                } else if (b >= 0xF4) {
                    continue
                }
            }

            val statusType = runningStatus and 0xF0
            val channel = runningStatus and 0x0F
            when (statusType) {
                0x90 -> {
                    if (i + 1 >= end) break
                    val note = msg[i].toInt() and 0x7F
                    val vel = msg[i + 1].toInt() and 0x7F
                    i += 2
                    if (vel > 0) {
                        listener?.onNoteOn(channel, note, (vel / 127f).coerceIn(0.01f, 1f))
                        emitHex(runningStatus, note, vel, "CH${channel + 1} NOTE ON #$note v=$vel")
                    } else {
                        listener?.onNoteOff(channel, note)
                        emitHex(runningStatus, note, 0, "CH${channel + 1} NOTE OFF #$note")
                    }
                }
                0x80 -> {
                    if (i + 1 >= end) break
                    val note = msg[i].toInt() and 0x7F
                    val vel = msg[i + 1].toInt() and 0x7F
                    i += 2
                    listener?.onNoteOff(channel, note)
                    emitHex(runningStatus, note, vel, "CH${channel + 1} NOTE OFF #$note")
                }
                0xB0 -> {
                    if (i + 1 >= end) break
                    val cc = msg[i].toInt() and 0x7F
                    val value = msg[i + 1].toInt() and 0x7F
                    i += 2
                    listener?.onControlChange(channel, cc, (value / 127f).coerceIn(0f, 1f))
                    emitHex(runningStatus, cc, value, "CH${channel + 1} CC$cc=$value")
                }
                0xE0 -> {
                    if (i + 1 >= end) break
                    val lsb = msg[i].toInt() and 0x7F
                    val msb = msg[i + 1].toInt() and 0x7F
                    i += 2
                    val bend14 = (msb shl 7) or lsb
                    val bipolar = ((bend14 - 8192) / 8192f).coerceIn(-1f, 1f)
                    listener?.onPitchBend(channel, bipolar)
                    emitHex(runningStatus, lsb, msb, "CH${channel + 1} BEND=${String.format("%.2f", bipolar)}")
                }
                0xD0 -> {
                    if (i >= end) break
                    val pressure = msg[i].toInt() and 0x7F
                    i += 1
                    listener?.onAftertouch(channel, (pressure / 127f).coerceIn(0f, 1f))
                }
                0xA0 -> i += 2
                0xC0 -> i += 1
                else -> i++
            }
        }
    }

    private fun handleRealtime(status: Int) {
        if (status == 0xF8) {
            listener?.onClockTick()
        } else {
            MidiTransportDecoder.decodeRealtime(status)?.let { action ->
                listener?.onTransport(action)
                listener?.onRawHex("%02X".format(status), action.name)
            }
        }
    }

    private fun emitHex(status: Int, d1: Int, d2: Int, summary: String) {
        listener?.onRawHex("%02X %02X %02X".format(status, d1, d2), summary)
    }

    private fun emitHex2(status: Int, d1: Int, summary: String) {
        listener?.onRawHex("%02X %02X".format(status, d1), summary)
    }

    companion object {
        fun encodeBleNoteOn(channel: Int, note: Int, velocity: Int, timestampMs: Long = System.currentTimeMillis()): ByteArray {
            val ch = channel.coerceIn(0, 15)
            return encodeBle3Bytes(0x90 or ch, note and 0x7F, velocity.coerceIn(1, 127), timestampMs)
        }

        fun encodeBleNoteOff(channel: Int, note: Int, timestampMs: Long = System.currentTimeMillis()): ByteArray {
            val ch = channel.coerceIn(0, 15)
            return encodeBle3Bytes(0x80 or ch, note and 0x7F, 0, timestampMs)
        }

        fun encodeBleControlChange(channel: Int, cc: Int, value: Int, timestampMs: Long = System.currentTimeMillis()): ByteArray {
            val ch = channel.coerceIn(0, 15)
            return encodeBle3Bytes(0xB0 or ch, cc and 0x7F, value.coerceIn(0, 127), timestampMs)
        }

        fun encodeBleRealtime(statusByte: Int, timestampMs: Long = System.currentTimeMillis()): ByteArray {
            val ts13 = (timestampMs and 0x1FFFL).toInt()
            val header = 0x80 or ((ts13 shr 7) and 0x3F)
            val tsLow = 0x80 or (ts13 and 0x7F)
            return byteArrayOf(header.toByte(), tsLow.toByte(), (statusByte and 0xFF).toByte())
        }

        fun encodeBle3Bytes(status: Int, d1: Int, d2: Int, timestampMs: Long = System.currentTimeMillis()): ByteArray {
            val ts13 = (timestampMs and 0x1FFFL).toInt()
            val header = 0x80 or ((ts13 shr 7) and 0x3F)
            val tsLow = 0x80 or (ts13 and 0x7F)
            return byteArrayOf(
                header.toByte(),
                tsLow.toByte(),
                (status and 0xFF).toByte(),
                (d1 and 0x7F).toByte(),
                (d2 and 0x7F).toByte()
            )
        }
    }
}
