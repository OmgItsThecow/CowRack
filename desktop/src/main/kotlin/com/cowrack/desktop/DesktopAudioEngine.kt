package com.cowrack.desktop

import com.cowrack.dsp.CompiledRackGraph
import com.cowrack.dsp.DspContext
import com.cowrack.dsp.DspMath
import com.cowrack.dsp.DspModule
import com.cowrack.dsp.EngineTelemetry
import com.cowrack.dsp.ModuleTelemetry
import com.cowrack.model.ModuleType
import com.cowrack.model.RackPatch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.SourceDataLine

/** Desktop audio engine: renders the shared DSP graph into a javax.sound SourceDataLine (48 kHz, 16-bit stereo). */
class DesktopAudioEngine(private val onTelemetry: (EngineTelemetry) -> Unit) {
    val context = DspContext()
    val modulePool = ConcurrentHashMap<String, DspModule>()
    private val compiledGraph = AtomicReference<CompiledRackGraph?>(null)
    private val running = AtomicBoolean(false)
    private val micEnabled = AtomicBoolean(false)
    private var audioThread: Thread? = null
    private var micThread: Thread? = null

    fun updatePatch(patch: RackPatch) {
        compiledGraph.set(CompiledRackGraph.compile(patch, modulePool))
    }

    fun updateModuleParam(moduleId: String, paramId: String, value: Float) {
        modulePool[moduleId]?.setParam(paramId, value)
    }

    fun updateModuleCustomData(moduleId: String, data: Map<String, String>) {
        modulePool[moduleId]?.syncCustomData(data)
    }

    fun sendModuleCommand(moduleId: String, command: String, arg: String = "") {
        modulePool[moduleId]?.onUiCommand(command, arg)
    }

    fun setGlobalPlay(play: Boolean) { context.globalPlay = play }
    fun setMuted(muted: Boolean) { context.muted = muted }

    fun noteOn(channel: Int, note: Int, velocity: Float) {
        context.midiState.noteOn(channel, note, velocity)
    }

    fun noteOff(channel: Int, note: Int) {
        context.midiState.noteOff(channel, note)
    }

    fun controlChange(channel: Int, cc: Int, value: Float) {
        context.midiState.onCc(channel, cc, value)
    }

    fun pitchBend(bend: Float) {
        context.midiState.pitchBend = bend.coerceIn(-1f, 1f)
    }

    fun setMicEnabled(enabled: Boolean) {
        if (micEnabled.getAndSet(enabled) == enabled) return
        if (enabled && running.get()) {
            startMicThread()
        } else {
            micThread = null
        }
    }

    fun start() {
        if (running.getAndSet(true)) return
        audioThread = Thread(::loop, "CowRack-Audio-Desktop").apply {
            isDaemon = true
            priority = Thread.MAX_PRIORITY
            start()
        }
        if (micEnabled.get()) startMicThread()
    }

    fun stop() {
        running.set(false)
        micEnabled.set(false)
        audioThread?.join(500)
        micThread?.join(300)
        audioThread = null
        micThread = null
    }

    private fun startMicThread() {
        micThread = Thread({
            val fmt = AudioFormat(DspMath.SAMPLE_RATE, 16, 2, true, false)
            val line = runCatching {
                AudioSystem.getTargetDataLine(fmt).apply {
                    open(fmt, DspMath.BLOCK_SIZE * 4 * 4)
                    start()
                }
            }.getOrNull() ?: return@Thread
            val raw = ByteArray(DspMath.BLOCK_SIZE * 4)
            try {
                while (running.get() && micEnabled.get()) {
                    val read = line.read(raw, 0, raw.size)
                    val frames = read / 4
                    for (i in 0 until frames) {
                        val sL = ((raw[i * 4 + 1].toInt() shl 8) or (raw[i * 4].toInt() and 0xFF)).toShort()
                        val sR = ((raw[i * 4 + 3].toInt() shl 8) or (raw[i * 4 + 2].toInt() and 0xFF)).toShort()
                        context.pushMicStereo(sL / 32768f * 5f, sR / 32768f * 5f)
                    }
                }
            } finally {
                runCatching { line.stop(); line.close() }
            }
        }, "CowRack-Mic-Desktop").apply {
            isDaemon = true
            start()
        }
    }

    private fun openLine(): Pair<SourceDataLine?, Int> {
        val fmt = AudioFormat(DspMath.SAMPLE_RATE, 16, 2, true, false)
        // Prefer low-latency 4-block buffer (~10.7 ms), fall back to 8 blocks (~21.3 ms) if rejected.
        for (blocks in intArrayOf(4, 8)) {
            val line = runCatching {
                AudioSystem.getSourceDataLine(fmt).apply {
                    open(fmt, DspMath.BLOCK_SIZE * blocks * 4)
                    start()
                }
            }.getOrNull()
            if (line != null) return line to blocks
        }
        return null to 4
    }

    private fun loop() {
        val (line, bufferBlocks) = openLine()
        val pcm = ShortArray(DspMath.BLOCK_SIZE * 2)
        val bytes = ByteArray(DspMath.BLOCK_SIZE * 4)
        val sumL = FloatArray(DspMath.BLOCK_SIZE)
        val sumR = FloatArray(DspMath.BLOCK_SIZE)
        val budgetNs = DspMath.BLOCK_SIZE.toDouble() / DspMath.SAMPLE_RATE.toDouble() * 1e9
        var cpuEma = 0f
        var tick = 0
        val latency = DspMath.BLOCK_SIZE * bufferBlocks.toFloat() / DspMath.SAMPLE_RATE * 1000f
        val backend = if (line != null) "Low-Latency Java Sound ${DspMath.SAMPLE_RATE.toInt() / 1000}kHz (${"%.1f".format(latency)}ms)" else "No audio device"
        try {
            while (running.get()) {
                val t0 = System.nanoTime()
                val graph = compiledGraph.get()
                if (graph != null) graph.renderBlock(context, pcm, sumL, sumR) else pcm.fill(0)
                val load = DspMath.safeClamp(((System.nanoTime() - t0) / budgetNs).toFloat(), 0f, 1.5f)
                cpuEma = DspMath.safeClamp(cpuEma * 0.9f + load * 0.1f, 0f, 1.5f)
                if (line != null) {
                    for (i in pcm.indices) {
                        bytes[i * 2] = (pcm[i].toInt() and 0xFF).toByte()
                        bytes[i * 2 + 1] = (pcm[i].toInt() shr 8).toByte()
                    }
                    line.write(bytes, 0, bytes.size)
                } else {
                    Thread.sleep(2)
                }
                if (++tick >= 40 && graph != null) {
                    tick = 0
                    runCatching { publish(graph, cpuEma, backend, latency) }
                }
            }
        } finally {
            runCatching { line?.drain(); line?.stop(); line?.close() }
        }
    }

    private fun needsLive(type: ModuleType): Boolean = when (type) {
        ModuleType.OUT, ModuleType.SCOPE, ModuleType.SPECTRUM, ModuleType.EQ_COMP,
        ModuleType.SEQ_FISH, ModuleType.SEQ_LOTTO, ModuleType.SEQ_TECH, ModuleType.SEQ_RAND, ModuleType.SEQ_CHORD,
        ModuleType.EUCLID, ModuleType.CLOCK, ModuleType.BINARY, ModuleType.PLUCK, ModuleType.WT_VCO,
        ModuleType.SAMPLER, ModuleType.TAPE, ModuleType.PAD, ModuleType.DTMF, ModuleType.MIDI, ModuleType.MIDI_POLY -> true
        else -> false
    }

    private fun publish(graph: CompiledRackGraph, cpu: Float, backend: String, latency: Float) {
        var vuL = 0f
        var vuR = 0f
        for (o in graph.outModules) {
            vuL = maxOf(vuL, DspMath.safeClamp(o.peakL, 0f, 1f))
            vuR = maxOf(vuR, DspMath.safeClamp(o.peakR, 0f, 1f))
        }
        val mt = HashMap<String, ModuleTelemetry>()
        for (m in graph.orderedModules) if (needsLive(m.type)) {
            mt[m.instanceId] = runCatching { m.buildTelemetry() }.getOrDefault(ModuleTelemetry())
        }
        val levels = HashMap<String, Float>()
        val chans = HashMap<String, Int>()
        for (edges in graph.incomingByModule.values) for (e in edges) {
            levels[e.cableId] = DspMath.safeClamp(e.fromModule.blockRmsOutput(e.fromPortId) / 5f, 0f, 1f)
            chans[e.cableId] = e.fromModule.outputPolyChannels[e.fromPortIdx].coerceIn(1, DspModule.MAX_POLY_CHANNELS)
        }
        onTelemetry(
            EngineTelemetry(
                vuLeft = vuL, vuRight = vuR, dspCpuLoad = cpu,
                cableRms = levels, cableChannels = chans, moduleTelemetry = mt,
                audioBackendInfo = backend, audioLatencyMs = latency
            )
        )
    }
}
