package com.cowrack

import com.cowrack.midi.BleMidiCodec
import com.cowrack.midi.MidiInputListener
import com.cowrack.model.MidiTransportAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BleMidiCodecTest {

    private class RecordingListener : MidiInputListener {
        val notesOn = mutableListOf<Triple<Int, Int, Float>>()
        val notesOff = mutableListOf<Pair<Int, Int>>()
        val ccs = mutableListOf<Triple<Int, Int, Float>>()
        val bends = mutableListOf<Pair<Int, Float>>()
        var clocks = 0
        val transports = mutableListOf<MidiTransportAction>()

        override fun onNoteOn(channel: Int, note: Int, velocity: Float) { notesOn.add(Triple(channel, note, velocity)) }
        override fun onNoteOff(channel: Int, note: Int) { notesOff.add(channel to note) }
        override fun onControlChange(channel: Int, cc: Int, value: Float) { ccs.add(Triple(channel, cc, value)) }
        override fun onPitchBend(channel: Int, normalizedBipolar: Float) { bends.add(channel to normalizedBipolar) }
        override fun onAftertouch(channel: Int, normalized: Float) {}
        override fun onClockTick() { clocks++ }
        override fun onTransport(action: MidiTransportAction) { transports.add(action) }
        override fun onRawHex(hex: String, summary: String) {}
    }

    @Test
    fun roundTripBleNoteOnAndOffAndCc() {
        val rec = RecordingListener()
        val codec = BleMidiCodec(rec)

        val pktOn = BleMidiCodec.encodeBleNoteOn(channel = 2, note = 60, velocity = 100, timestampMs = 1234L)
        codec.parseBlePacket(pktOn)
        assertEquals(1, rec.notesOn.size)
        assertEquals(2, rec.notesOn[0].first)
        assertEquals(60, rec.notesOn[0].second)
        assertEquals(100f / 127f, rec.notesOn[0].third, 0.02f)

        val pktOff = BleMidiCodec.encodeBleNoteOff(channel = 2, note = 60, timestampMs = 1250L)
        codec.parseBlePacket(pktOff)
        assertEquals(1, rec.notesOff.size)
        assertEquals(2 to 60, rec.notesOff[0])

        val pktCc = BleMidiCodec.encodeBleControlChange(channel = 0, cc = 30, value = 64, timestampMs = 1300L)
        codec.parseBlePacket(pktCc)
        assertEquals(1, rec.ccs.size)
        assertEquals(30, rec.ccs[0].second)
        assertEquals(64f / 127f, rec.ccs[0].third, 0.02f)
    }

    @Test
    fun parsesRunningStatusPitchBendClockAndTransport() {
        val rec = RecordingListener()
        val codec = BleMidiCodec(rec)

        // Multi-message BLE packet with running status Note On + Note Off (vel 0) + Clock 0xF8 + Start 0xFA
        val packet = byteArrayOf(
            0x80.toByte(), // BLE header
            0x81.toByte(), 0x90.toByte(), 60, 127,
            0x82.toByte(), 64, 0,          // Running status Note On vel 0 -> Note Off!
            0x83.toByte(), 0xF8.toByte(),  // Clock
            0x84.toByte(), 0xFA.toByte(),  // Start
            0x85.toByte(), 0xE0.toByte(), 0x7F, 0x7F // Max Pitch Bend (+1.0)
        )
        codec.parseBlePacket(packet)

        assertEquals(1, rec.notesOn.size)
        assertEquals(1, rec.notesOff.size)
        assertEquals(64, rec.notesOff[0].second)
        assertEquals(1, rec.clocks)
        assertTrue(rec.transports.contains(MidiTransportAction.START))
        assertEquals(1, rec.bends.size)
        assertEquals(1.0f, rec.bends[0].second, 0.01f)
    }
}
