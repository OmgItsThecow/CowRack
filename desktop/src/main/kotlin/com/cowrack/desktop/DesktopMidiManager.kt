package com.cowrack.desktop

import java.util.concurrent.CopyOnWriteArrayList
import javax.sound.midi.MidiDevice
import javax.sound.midi.MidiMessage
import javax.sound.midi.MidiSystem
import javax.sound.midi.Receiver
import javax.sound.midi.ShortMessage

/** Native JVM USB / virtual MIDI input manager using javax.sound.midi. */
class DesktopMidiManager(
    private val onNoteOn: (channel: Int, note: Int, velocity: Float) -> Unit,
    private val onNoteOff: (channel: Int, note: Int) -> Unit,
    private val onControlChange: (channel: Int, cc: Int, value: Float) -> Unit,
    private val onPitchBend: (bend: Float) -> Unit,
    private val onLog: (String) -> Unit = {}
) {
    private val openDevices = CopyOnWriteArrayList<MidiDevice>()
    @Volatile var connectedNames: List<String> = emptyList()
        private set

    fun refreshDevices(): List<String> {
        closeAll()
        val names = mutableListOf<String>()
        val infos = runCatching { MidiSystem.getMidiDeviceInfo() }.getOrDefault(emptyArray())
        for (info in infos) {
            runCatching {
                val dev = MidiSystem.getMidiDevice(info)
                if (dev.maxTransmitters != 0) {
                    dev.open()
                    dev.transmitter.receiver = object : Receiver {
                        override fun send(message: MidiMessage, timeStamp: Long) {
                            handleMessage(message)
                        }
                        override fun close() {}
                    }
                    openDevices.add(dev)
                    names.add(info.name)
                }
            }
        }
        connectedNames = names
        return names
    }

    private fun handleMessage(message: MidiMessage) {
        val sm = message as? ShortMessage ?: return
        val ch = sm.channel.coerceIn(0, 15)
        when (sm.command) {
            ShortMessage.NOTE_ON -> {
                if (sm.data2 > 0) {
                    val vel = sm.data2 / 127f
                    onNoteOn(ch, sm.data1, vel)
                    onLog("CH${ch + 1} NoteOn ${sm.data1} vel=${sm.data2}")
                } else {
                    onNoteOff(ch, sm.data1)
                }
            }
            ShortMessage.NOTE_OFF -> onNoteOff(ch, sm.data1)
            ShortMessage.CONTROL_CHANGE -> {
                val norm = sm.data2 / 127f
                onControlChange(ch, sm.data1, norm)
                onLog("CH${ch + 1} CC${sm.data1}=${sm.data2}")
            }
            ShortMessage.PITCH_BEND -> {
                val raw = ((sm.data2 and 0x7F) shl 7) or (sm.data1 and 0x7F)
                onPitchBend(((raw - 8192) / 8192f).coerceIn(-1f, 1f))
            }
        }
    }

    fun closeAll() {
        for (d in openDevices) {
            runCatching { d.close() }
        }
        openDevices.clear()
        connectedNames = emptyList()
    }
}
