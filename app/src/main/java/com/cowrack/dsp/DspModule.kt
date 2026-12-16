package com.cowrack.dsp

import com.cowrack.model.ModuleType
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.sqrt

data class AquariumFishVisual(
    val x: Float,
    val y: Float,
    val hueIndex: Int,
    val flashing: Boolean
)

data class LottoBallVisual(
    val x: Float,
    val y: Float,
    val number: Int,
    val active: Boolean
)

data class ModuleTelemetry(
    val activeStep: Int = -1,
    val ledLevel: Float = 0f,
    val statusText: String = "",
    val scopeCh1: FloatArray? = null,
    val scopeCh2: FloatArray? = null,
    val spectrumBars: FloatArray? = null,
    val waterfallRows: List<FloatArray>? = null,
    val fishList: List<AquariumFishVisual>? = null,
    val lottoBalls: List<LottoBallVisual>? = null,
    val waveformPreview: FloatArray? = null,
    val wavetablePreview: FloatArray? = null,
    val playhead01: Float = 0f,
    val recording: Boolean = false,
    val playing: Boolean = false,
    val tapeSeconds: Float = 0f,
    val radioTrackInfo: String = "",
    val radioBufferFill: Float = 0.5f,
    val customGridBits: Long = 0L,
    val gainReductionDb: Float = 0f
)

data class EngineTelemetry(
    val vuLeft: Float = 0f,
    val vuRight: Float = 0f,
    val dspCpuLoad: Float = 0f,
    val cableRms: Map<String, Float> = emptyMap(),
    val cableChannels: Map<String, Int> = emptyMap(),
    val moduleTelemetry: Map<String, ModuleTelemetry> = emptyMap(),
    val audioBackendInfo: String = "AudioTrack 48kHz",
    val audioLatencyMs: Float = 10.7f,
    val xRunCount: Int = 0
)

interface MidiOutSink {
    fun sendNoteOn(channel: Int, note: Int, velocity: Int)
    fun sendNoteOff(channel: Int, note: Int)
    fun sendControlChange(channel: Int, cc: Int, value: Int)
    fun sendClockPulse()
}

interface RadioAudioSource {
    fun selectStation(stationIndex: Int, play: Boolean)
    fun readStereoFrame(outLR: FloatArray): Boolean
    fun trackInfo(): String
    fun bufferLevel(): Float
}

/**
 * Shared real-time MIDI & keyboard performance state consumed lock-free by IO DSP modules.
 */
class MidiRealtimeState {
    val activeNotes = BooleanArray(128)
    val noteChannel = IntArray(128)
    val noteVelocities = FloatArray(128)
    @Volatile var lastNote = 60
    @Volatile var lastVelocity = 0.85f
    @Volatile var gateHigh = false
    @Volatile var lastChannel = 0
    @Volatile var pitchBend = 0f // -1..+1
    @Volatile var modWheel = 0f // 0..1
    @Volatile var aftertouch = 0f // 0..1
    @Volatile var externalRun = true
    val ccValues = FloatArray(128)
    val mappedCcSlot = IntArray(16) { it + 1 } // default CC 1..16
    val learnedMidiChannel = AtomicInteger(-1)
    val pendingLearnSlot = AtomicInteger(-1)
    val externalClockPulses = AtomicInteger(0)

    // Physical QWERTY state
    val qwertyLowerKeys = BooleanArray(16)
    val qwertyUpperKeys = BooleanArray(16)
    val inkeysState = BooleanArray(8)
    @Volatile var lastLowerIndex = -1
    @Volatile var lastUpperIndex = -1

    @Synchronized
    fun noteOn(channel: Int, note: Int, velocity: Float) {
        val n = note.coerceIn(0, 127)
        activeNotes[n] = true
        noteChannel[n] = channel.coerceIn(0, 15)
        noteVelocities[n] = velocity.coerceIn(0.01f, 1f)
        lastNote = n
        lastVelocity = velocity.coerceIn(0.01f, 1f)
        lastChannel = channel.coerceIn(0, 15)
        gateHigh = true
    }

    @Synchronized
    fun noteOff(channel: Int, note: Int) {
        val n = note.coerceIn(0, 127)
        activeNotes[n] = false
        var any = false
        for (i in 127 downTo 0) {
            if (activeNotes[i]) {
                lastNote = i
                lastVelocity = noteVelocities[i]
                any = true
                break
            }
        }
        gateHigh = any
    }

    @Synchronized
    fun panic() {
        activeNotes.fill(false)
        gateHigh = false
    }

    fun onCc(channel: Int, cc: Int, value: Float) {
        val c = cc.coerceIn(0, 127)
        ccValues[c] = value.coerceIn(0f, 1f)
        if (c == 1) modWheel = value.coerceIn(0f, 1f)
        val learnSlot = pendingLearnSlot.getAndSet(-1)
        if (learnSlot in 0..15) {
            mappedCcSlot[learnSlot] = c
            learnedMidiChannel.set(channel)
        }
    }

    fun onClockTick() {
        externalClockPulses.incrementAndGet()
    }

    fun snapshotActiveNotes(outNotes: IntArray, outVels: FloatArray): Int {
        var count = 0
        for (i in 0..127) {
            if (activeNotes[i] && count < outNotes.size) {
                outNotes[count] = i
                outVels[count] = noteVelocities[i]
                count++
            }
        }
        return count
    }
}

class DspContext(
    val sampleRate: Float = DspMath.SAMPLE_RATE,
    val blockSize: Int = DspMath.BLOCK_SIZE,
    val midiState: MidiRealtimeState = MidiRealtimeState(),
    var midiOutSink: MidiOutSink? = null,
    var radioSource: RadioAudioSource? = null
) {
    @Volatile var globalPlay: Boolean = true
    @Volatile var globalSyncPulse: Boolean = false
    @Volatile var muted: Boolean = false

    private val micRingSize = 8192
    private val micRingL = FloatArray(micRingSize)
    private val micRingR = FloatArray(micRingSize)
    private val micWritePos = AtomicInteger(0)
    private var micReadPos = 0

    fun pushMicStereo(l: Float, r: Float) {
        val wp = micWritePos.getAndIncrement() % micRingSize
        micRingL[wp] = l
        micRingR[wp] = r
    }

    fun popMicFrame(outLR: FloatArray): Boolean {
        val wp = micWritePos.get()
        val avail = wp - micReadPos
        if (avail <= 0) {
            outLR[0] = 0f
            outLR[1] = 0f
            return false
        }
        if (avail > micRingSize - 128) {
            micReadPos = wp - 256
        }
        val idx = ((micReadPos % micRingSize) + micRingSize) % micRingSize
        micReadPos++
        outLR[0] = micRingL[idx]
        outLR[1] = micRingR[idx]
        return true
    }
}

abstract class DspModule(
    val instanceId: String,
    val type: ModuleType
) {
    companion object {
        const val MAX_POLY_CHANNELS = 8
    }

    val inputPorts: List<String> = type.ports.filter { it.direction == com.cowrack.model.PortDirection.INPUT }.map { it.id }
    val outputPorts: List<String> = type.ports.filter { it.direction == com.cowrack.model.PortDirection.OUTPUT }.map { it.id }

    // Preallocated 8-channel polyphonic port matrices; channel 0 aliases inputBuffers / outputBuffers!
    val inputPolyBuffers: Array<Array<FloatArray>> = Array(inputPorts.size) {
        Array(MAX_POLY_CHANNELS) { FloatArray(DspMath.BLOCK_SIZE) }
    }
    val outputPolyBuffers: Array<Array<FloatArray>> = Array(outputPorts.size) {
        Array(MAX_POLY_CHANNELS) { FloatArray(DspMath.BLOCK_SIZE) }
    }
    val inputBuffers: Array<FloatArray> = Array(inputPorts.size) { p -> inputPolyBuffers[p][0] }
    val outputBuffers: Array<FloatArray> = Array(outputPorts.size) { p -> outputPolyBuffers[p][0] }

    val inputPolyChannels: IntArray = IntArray(inputPorts.size) { 1 }
    val outputPolyChannels: IntArray = IntArray(outputPorts.size) { 1 }
    val inputConnected: BooleanArray = BooleanArray(inputPorts.size)

    private val inputIndexMap: Map<String, Int> = inputPorts.withIndex().associate { (i, id) -> id to i }
    private val outputIndexMap: Map<String, Int> = outputPorts.withIndex().associate { (i, id) -> id to i }
    private val paramIndexMap: Map<String, Int> = type.params.withIndex().associate { (i, p) -> p.id to i }

    val paramValues: FloatArray = FloatArray(type.params.size) { i -> type.params[i].defaultValue }
    protected val customDataMap = ConcurrentHashMap<String, String>()

    fun inputIndex(portId: String): Int = inputIndexMap[portId] ?: -1
    fun outputIndex(portId: String): Int = outputIndexMap[portId] ?: -1

    fun clearInputs() {
        for (p in inputPolyBuffers.indices) {
            val chCount = inputPolyChannels[p].coerceIn(1, MAX_POLY_CHANNELS)
            for (c in 0 until chCount) inputPolyBuffers[p][c].fill(0f)
            inputPolyChannels[p] = 1
        }
        inputConnected.fill(false)
    }

    protected fun maxInputPolyChannels(vararg portIndices: Int): Int {
        var maxCh = 1
        for (idx in portIndices) {
            if (idx in inputConnected.indices && inputConnected[idx]) {
                val c = inputPolyChannels[idx].coerceIn(1, MAX_POLY_CHANNELS)
                if (c > maxCh) maxCh = c
            }
        }
        return maxCh
    }

    protected fun foldPolyToMonoInto(portIdx: Int, outMono: FloatArray) {
        val ch = inputPolyChannels[portIdx].coerceIn(1, MAX_POLY_CHANNELS)
        if (ch == 1) {
            System.arraycopy(inputPolyBuffers[portIdx][0], 0, outMono, 0, DspMath.BLOCK_SIZE)
            return
        }
        val norm = 1f / sqrt(ch.toFloat())
        outMono.fill(0f)
        for (c in 0 until ch) {
            val src = inputPolyBuffers[portIdx][c]
            for (i in 0 until DspMath.BLOCK_SIZE) {
                outMono[i] += src[i]
            }
        }
        for (i in 0 until DspMath.BLOCK_SIZE) {
            outMono[i] *= norm
        }
    }

    fun setParam(paramId: String, value: Float) {
        val idx = paramIndexMap[paramId] ?: return
        val spec = type.params[idx]
        paramValues[idx] = value.coerceIn(spec.min, spec.max)
    }

    fun syncParams(params: Map<String, Float>) {
        for ((k, v) in params) {
            setParam(k, v)
        }
    }

    open fun syncCustomData(data: Map<String, String>) {
        customDataMap.clear()
        customDataMap.putAll(data)
    }

    open fun onUiCommand(command: String, arg: String = "") {}

    protected inline fun p(idx: Int): Float = if (idx < paramValues.size) paramValues[idx] else 0f

    protected inline fun inBuf(idx: Int): FloatArray = inputBuffers[idx]
    protected inline fun outBuf(idx: Int): FloatArray = outputBuffers[idx]

    fun blockRmsOutput(portId: String): Float {
        val idx = outputIndex(portId)
        if (idx < 0) return 0f
        val chCount = outputPolyChannels[idx].coerceIn(1, MAX_POLY_CHANNELS)
        var sumSq = 0f
        val poly = outputPolyBuffers[idx]
        for (c in 0 until chCount) {
            val buf = poly[c]
            for (i in buf.indices) {
                val s = buf[i]
                sumSq += s * s
            }
        }
        return sqrt(sumSq / (DspMath.BLOCK_SIZE * chCount))
    }

    abstract fun process(ctx: DspContext)

    open fun buildTelemetry(): ModuleTelemetry = ModuleTelemetry()
}
