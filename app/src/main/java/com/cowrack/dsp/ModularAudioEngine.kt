package com.cowrack.dsp

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaRecorder
import android.os.Process
import com.cowrack.model.ModuleInstance
import com.cowrack.model.ModuleType
import com.cowrack.model.PatchCable
import com.cowrack.model.RackPatch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.LockSupport
import kotlin.math.roundToInt

/**
 * Compiled topological DSP graph that supports:
 * - Arbitrary 1-to-many stacked outputs
 * - Automatic summing on many-to-1 stacked inputs
 * - 1..8-voice polyphonic patch cables with automatic mono->poly broadcasting
 * - Feedback cycles resolved deterministically with 1-block (2.67 ms) delay memory
 * - Pure JVM execution for deterministic unit tests as well as Oboe / AudioTrack rendering
 */
class CompiledRackGraph(
    val orderedModules: List<DspModule>,
    val outModules: List<OutDsp>,
    val incomingByModule: Map<String, List<CompiledEdge>>,
    val cables: List<PatchCable>
) {
    data class CompiledEdge(
        val cableId: String,
        val fromModule: DspModule,
        val fromPortIdx: Int,
        val fromPortId: String,
        val toPortIdx: Int
    )

    companion object {
        fun compile(
            patch: RackPatch,
            existingPool: MutableMap<String, DspModule>
        ): CompiledRackGraph {
            val moduleMap = LinkedHashMap<String, DspModule>()
            val activeIds = HashSet<String>()
            for (inst in patch.modules) {
                activeIds.add(inst.id)
                val existing = existingPool[inst.id]
                val dsp = if (existing != null && existing.type == inst.type) {
                    existing
                } else {
                    DspModuleFactory.create(inst.id, inst.type).also { existingPool[inst.id] = it }
                }
                dsp.syncParams(inst.params)
                dsp.syncCustomData(inst.customData)
                moduleMap[inst.id] = dsp
            }
            existingPool.keys.retainAll(activeIds)

            // Build adjacency and in-degrees for topological sort
            val inDegree = HashMap<String, Int>()
            val outgoing = HashMap<String, MutableList<String>>()
            val incoming = HashMap<String, MutableList<CompiledEdge>>()
            for (id in moduleMap.keys) {
                inDegree[id] = 0
                outgoing[id] = ArrayList()
                incoming[id] = ArrayList()
            }

            for (cable in patch.cables) {
                val fromDsp = moduleMap[cable.fromModuleId] ?: continue
                val toDsp = moduleMap[cable.toModuleId] ?: continue
                val fIdx = fromDsp.outputIndex(cable.fromPortId)
                val tIdx = toDsp.inputIndex(cable.toPortId)
                if (fIdx < 0 || tIdx < 0) continue

                incoming[toDsp.instanceId]?.add(
                    CompiledEdge(
                        cableId = cable.id,
                        fromModule = fromDsp,
                        fromPortIdx = fIdx,
                        fromPortId = cable.fromPortId,
                        toPortIdx = tIdx
                    )
                )
                if (cable.fromModuleId != cable.toModuleId) {
                    outgoing[cable.fromModuleId]?.add(cable.toModuleId)
                    inDegree[cable.toModuleId] = (inDegree[cable.toModuleId] ?: 0) + 1
                }
            }

            val queue = ArrayDeque<String>()
            for ((id, deg) in inDegree) {
                if (deg == 0) queue.addLast(id)
            }

            val ordered = ArrayList<DspModule>(moduleMap.size)
            val visited = HashSet<String>()
            while (queue.isNotEmpty()) {
                val id = queue.removeFirst()
                if (!visited.add(id)) continue
                moduleMap[id]?.let { ordered.add(it) }
                for (next in outgoing[id].orEmpty()) {
                    val rem = (inDegree[next] ?: 1) - 1
                    inDegree[next] = rem
                    if (rem <= 0 && next !in visited) queue.addLast(next)
                }
            }

            // Append any nodes inside feedback loops deterministically (excluding OUT last)
            val remaining = moduleMap.values.filter { it.instanceId !in visited }
            ordered.addAll(remaining.filter { it.type != ModuleType.OUT })
            ordered.addAll(remaining.filter { it.type == ModuleType.OUT })

            // Ensure OUT modules evaluate at the very end if not already last
            val nonOut = ordered.filter { it.type != ModuleType.OUT }
            val outs = ordered.filterIsInstance<OutDsp>()

            return CompiledRackGraph(
                orderedModules = nonOut + outs,
                outModules = outs,
                incomingByModule = incoming,
                cables = patch.cables
            )
        }
    }

    fun renderBlock(ctx: DspContext, outInterleavedPcm: ShortArray? = null, outLeftFloat: FloatArray? = null, outRightFloat: FloatArray? = null) {
        for (m in orderedModules) {
            m.clearInputs()
            val edges = incomingByModule[m.instanceId].orEmpty()
            for (e in edges) {
                val srcCh = e.fromModule.outputPolyChannels[e.fromPortIdx].coerceIn(1, DspModule.MAX_POLY_CHANNELS)
                val prevCh = if (m.inputConnected[e.toPortIdx]) m.inputPolyChannels[e.toPortIdx] else 1
                val dstCh = maxOf(prevCh, srcCh)
                if (m.inputConnected[e.toPortIdx] && prevCh == 1 && dstCh > 1) {
                    val ch0 = m.inputPolyBuffers[e.toPortIdx][0]
                    for (c in 1 until dstCh) {
                        System.arraycopy(ch0, 0, m.inputPolyBuffers[e.toPortIdx][c], 0, DspMath.BLOCK_SIZE)
                    }
                }
                m.inputPolyChannels[e.toPortIdx] = dstCh
                m.inputConnected[e.toPortIdx] = true

                val srcPoly = e.fromModule.outputPolyBuffers[e.fromPortIdx]
                val dstPoly = m.inputPolyBuffers[e.toPortIdx]
                for (c in 0 until dstCh) {
                    val srcBuf = srcPoly[if (srcCh == 1) 0 else c]
                    val dstBuf = dstPoly[c]
                    for (i in 0 until DspMath.BLOCK_SIZE) {
                        dstBuf[i] += srcBuf[i]
                    }
                }
            }
            try {
                m.process(ctx)
            } catch (_: Throwable) {
                for (pIdx in m.outputPolyBuffers.indices) {
                    for (c in m.outputPolyBuffers[pIdx].indices) {
                        m.outputPolyBuffers[pIdx][c].fill(0f)
                    }
                }
            }
        }
        ctx.globalSyncPulse = false

        val sumL = outLeftFloat ?: FloatArray(DspMath.BLOCK_SIZE)
        val sumR = outRightFloat ?: FloatArray(DspMath.BLOCK_SIZE)
        sumL.fill(0f)
        sumR.fill(0f)
        for (outMod in outModules) {
            for (i in 0 until DspMath.BLOCK_SIZE) {
                sumL[i] += outMod.masterL[i]
                sumR[i] += outMod.masterR[i]
            }
        }
        for (i in 0 until DspMath.BLOCK_SIZE) {
            sumL[i] = DspMath.safeClamp(sumL[i], -1f, 1f)
            sumR[i] = DspMath.safeClamp(sumR[i], -1f, 1f)
        }
        if (outInterleavedPcm != null) {
            for (i in 0 until DspMath.BLOCK_SIZE) {
                outInterleavedPcm[i * 2] = DspMath.safeRoundToInt(sumL[i] * 32767f).coerceIn(-32768, 32767).toShort()
                outInterleavedPcm[i * 2 + 1] = DspMath.safeRoundToInt(sumR[i] * 32767f).coerceIn(-32768, 32767).toShort()
            }
        }
    }
}

/**
 * Background HTTP Radio stream decoder (SomaFM / Shoutcast) using Android MediaExtractor + MediaCodec,
 * writing 48 kHz normalized float frames into a ring buffer consumed by RadioDsp.
 */
class RadioStreamManager : RadioAudioSource {
    companion object {
        val STATION_URLS = listOf(
            "https://ice2.somafm.com/groovesalad-128-mp3",
            "https://ice2.somafm.com/dronezone-128-mp3",
            "https://ice2.somafm.com/deepspaceone-128-mp3",
            "https://ice2.somafm.com/spacestation-128-mp3",
            "https://ice2.somafm.com/defcon-128-mp3"
        )
        val STATION_NAMES = listOf(
            "SomaFM Groove Salad", "SomaFM Drone Zone", "SomaFM Deep Space",
            "SomaFM Space Station", "SomaFM DEF CON",
            "SW Numbers Station", "SW Morse Beacon", "Solar Static HF"
        )
    }

    private val ringSize = 48_000 * 4
    private val ringL = FloatArray(ringSize)
    private val ringR = FloatArray(ringSize)
    @Volatile private var writePos = 0
    @Volatile private var readPos = 0
    @Volatile private var currentStation = 0
    @Volatile private var wantsPlay = false
    @Volatile private var currentInfo = "Ready"
    private var workerThread: Thread? = null

    override fun selectStation(stationIndex: Int, play: Boolean) {
        val changed = stationIndex != currentStation || play != wantsPlay
        currentStation = stationIndex.coerceIn(0, STATION_NAMES.lastIndex)
        wantsPlay = play
        if (!changed) return

        stopWorker()
        if (play && currentStation < STATION_URLS.size) {
            currentInfo = "Connecting ${STATION_NAMES[currentStation]}..."
            startWorker(STATION_URLS[currentStation], STATION_NAMES[currentStation])
        } else if (play) {
            currentInfo = STATION_NAMES[currentStation]
        } else {
            currentInfo = "Stopped"
        }
    }

    override fun readStereoFrame(outLR: FloatArray): Boolean {
        val avail = writePos - readPos
        if (avail <= 0) return false
        if (avail > ringSize - 256) readPos = writePos - 4096
        val idx = ((readPos % ringSize) + ringSize) % ringSize
        readPos++
        outLR[0] = ringL[idx]
        outLR[1] = ringR[idx]
        return true
    }

    override fun trackInfo(): String = currentInfo

    override fun bufferLevel(): Float = ((writePos - readPos).toFloat() / ringSize).coerceIn(0f, 1f)

    fun stop() {
        wantsPlay = false
        stopWorker()
    }

    private fun stopWorker() {
        workerThread?.interrupt()
        workerThread = null
    }

    private fun startWorker(url: String, label: String) {
        workerThread = Thread({
            var extractor: MediaExtractor? = null
            var codec: MediaCodec? = null
            try {
                extractor = MediaExtractor().apply { setDataSource(url) }
                var audioTrack = -1
                var format: MediaFormat? = null
                for (t in 0 until extractor.trackCount) {
                    val f = extractor.getTrackFormat(t)
                    val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
                    if (mime.startsWith("audio/")) {
                        audioTrack = t; format = f; break
                    }
                }
                if (audioTrack < 0 || format == null) return@Thread
                extractor.selectTrack(audioTrack)
                val mime = format.getString(MediaFormat.KEY_MIME)!!
                val sr = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100
                val ch = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2

                codec = MediaCodec.createDecoderByType(mime)
                codec.configure(format, null, null, 0)
                codec.start()
                currentInfo = "$label · ${sr / 1000}kHz"

                val info = MediaCodec.BufferInfo()
                while (wantsPlay && !Thread.currentThread().isInterrupted) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx)!!
                        val sz = extractor.readSampleData(buf, 0)
                        if (sz < 0) break
                        codec.queueInputBuffer(inIdx, 0, sz, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                    val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                    if (outIdx >= 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val sb = outBuf.order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val frames = sb.remaining() / ch.coerceAtLeast(1)
                            val step = sr.toFloat() / 48_000f
                            var fCursor = 0f
                            while (fCursor < frames && wantsPlay) {
                                val fIdx = fCursor.toInt().coerceIn(0, frames - 1)
                                val l = sb.get(fIdx * ch) / 32768f
                                val r = if (ch >= 2) sb.get(fIdx * ch + 1) / 32768f else l
                                val wp = ((writePos % ringSize) + ringSize) % ringSize
                                ringL[wp] = l
                                ringR[wp] = r
                                writePos++
                                fCursor += step
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                    }
                }
            } catch (_: Throwable) {
                currentInfo = "$label (Offline HF Backup)"
            } finally {
                runCatching { codec?.stop(); codec?.release() }
                runCatching { extractor?.release() }
            }
        }, "CowRack-Radio").apply {
            isDaemon = true
            start()
        }
    }
}

class ModularAudioEngine(
    private val onTelemetry: (EngineTelemetry) -> Unit
) {
    val context = DspContext()
    val modulePool = ConcurrentHashMap<String, DspModule>()
    private val compiledGraph = AtomicReference<CompiledRackGraph?>(null)
    private val radioManager = RadioStreamManager()

    private val running = AtomicBoolean(false)
    private var audioThread: Thread? = null
    private var micThread: Thread? = null
    private val micWanted = AtomicBoolean(false)

    init {
        context.radioSource = radioManager
    }

    fun setMidiOutSink(sink: MidiOutSink?) {
        context.midiOutSink = sink
    }

    fun updatePatch(patch: RackPatch) {
        val graph = CompiledRackGraph.compile(patch, modulePool)
        compiledGraph.set(graph)
        val wantsMic = graph.orderedModules.any { it.type == ModuleType.MIC && it.paramValues[0] >= 0.5f }
        micWanted.set(wantsMic)
    }

    fun updateModuleParam(moduleId: String, paramId: String, value: Float) {
        val mod = modulePool[moduleId] ?: return
        mod.setParam(paramId, value)
        if (mod.type == ModuleType.MIC && paramId == "run") {
            val anyLive = modulePool.values.any { it.type == ModuleType.MIC && it.paramValues[0] >= 0.5f }
            micWanted.set(anyLive)
        }
    }

    fun updateModuleCustomData(moduleId: String, data: Map<String, String>) {
        modulePool[moduleId]?.syncCustomData(data)
    }

    fun sendModuleCommand(moduleId: String, command: String, arg: String = "") {
        modulePool[moduleId]?.onUiCommand(command, arg)
    }

    fun setGlobalPlay(play: Boolean) {
        context.globalPlay = play
    }

    fun triggerGlobalSync() {
        context.globalSyncPulse = true
    }

    fun setMuted(muted: Boolean) {
        context.muted = muted
    }

    fun startEngine() {
        if (running.getAndSet(true)) return
        audioThread = Thread(::audioLoop, "CowRack-Audio-48k").apply {
            isDaemon = true
            start()
        }
    }

    fun stopEngine() {
        running.set(false)
        micWanted.set(false)
        radioManager.stop()
        audioThread?.join(500)
        micThread?.join(300)
        audioThread = null
        micThread = null
    }

    @SuppressLint("MissingPermission")
    fun ensureMicLoopStarted(hasPermission: Boolean) {
        if (!hasPermission || micThread != null) return
        micThread = Thread({
            var recorder: AudioRecord? = null
            try {
                val minBytes = AudioRecord.getMinBufferSize(
                    48000,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(2048)
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    48000,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBytes
                )
                val buf = ShortArray(256)
                var recordingActive = false
                while (running.get()) {
                    if (micWanted.get()) {
                        if (!recordingActive) {
                            runCatching { recorder.startRecording(); recordingActive = true }
                        }
                        val read = recorder.read(buf, 0, buf.size)
                        if (read > 0) {
                            for (i in 0 until read) {
                                val s = buf[i] / 32768f
                                context.pushMicStereo(s, s)
                            }
                        }
                    } else {
                        if (recordingActive) {
                            runCatching { recorder.stop(); recordingActive = false }
                        }
                        Thread.sleep(60)
                    }
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { recorder?.stop(); recorder?.release() }
            }
        }, "CowRack-Mic").apply {
            isDaemon = true
            start()
        }
    }

    private fun audioLoop() {
        runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO) }
        val oboeStarted = runCatching { NativeAudioBridge.startOboe(DspMath.SAMPLE_RATE.toInt()) }.getOrDefault(false)
        var shouldFallbackToAudioTrack = !oboeStarted
        if (oboeStarted) {
            shouldFallbackToAudioTrack = try {
                runOboeProducerLoop()
            } catch (_: Throwable) {
                true
            } finally {
                runCatching { NativeAudioBridge.stopOboe() }
            }
        }
        if (shouldFallbackToAudioTrack && running.get()) {
            runCatching { runAudioTrackLoop() }
        }
    }

    private fun runOboeProducerLoop(): Boolean {
        val ringCapacity = 16_384
        val targetBufferedFrames = 512
        val sumL = FloatArray(DspMath.BLOCK_SIZE)
        val sumR = FloatArray(DspMath.BLOCK_SIZE)
        val blockBudgetNs = (DspMath.BLOCK_SIZE.toDouble() / 48000.0 * 1_000_000_000.0)
        var telemetryTick = 0
        var backendRefreshTick = 0
        var cachedBackendInfo = NativeAudioBridge.backendInfo()
        var cachedLatencyMs = NativeAudioBridge.latencyMs()
        var cachedXRunCount = NativeAudioBridge.xRunCount()
        var cpuEma = 0f
        var lastCbCount = NativeAudioBridge.callbackCount()
        var lastCbAdvanceNs = System.nanoTime()

        while (running.get()) {
            val cbCount = NativeAudioBridge.callbackCount()
            val nowNs = System.nanoTime()
            if (cbCount != lastCbCount) {
                lastCbCount = cbCount
                lastCbAdvanceNs = nowNs
            } else if (nowNs - lastCbAdvanceNs > 2_500_000_000L) {
                // Oboe callback stalled on device endpoint -> tear down Oboe and fall back cleanly to AudioTrack
                return true
            }

            val availWrite = NativeAudioBridge.availableWriteFrames()
            val buffered = (ringCapacity - availWrite).coerceAtLeast(0)
            if (buffered < targetBufferedFrames && availWrite >= DspMath.BLOCK_SIZE) {
                val t0 = System.nanoTime()
                val graph = compiledGraph.get()
                if (graph != null) {
                    graph.renderBlock(context, null, sumL, sumR)
                } else {
                    sumL.fill(0f)
                    sumR.fill(0f)
                }
                val t1 = System.nanoTime()
                val load = DspMath.safeClamp(((t1 - t0).toDouble() / blockBudgetNs).toFloat(), 0f, 1.5f)
                cpuEma = DspMath.safeClamp(cpuEma * 0.9f + load * 0.1f, 0f, 1.5f)

                NativeAudioBridge.writeStereoBlock(sumL, sumR, DspMath.BLOCK_SIZE)

                telemetryTick++
                if (telemetryTick >= 40 && graph != null) {
                    telemetryTick = 0
                    backendRefreshTick++
                    if (backendRefreshTick >= 15) {
                        backendRefreshTick = 0
                        cachedBackendInfo = NativeAudioBridge.backendInfo()
                        cachedLatencyMs = NativeAudioBridge.latencyMs()
                        cachedXRunCount = NativeAudioBridge.xRunCount()
                    }
                    runCatching {
                        publishTelemetry(
                            graph = graph,
                            cpuLoad = cpuEma,
                            backendInfo = cachedBackendInfo,
                            latencyMs = cachedLatencyMs,
                            xRunCount = cachedXRunCount
                        )
                    }
                }
            } else {
                LockSupport.parkNanos(750_000L)
            }
        }
        return false
    }

    private fun buildAudioTrack(minBytes: Int, lowLatency: Boolean): AudioTrack? = runCatching {
        val bufBytes = if (lowLatency) minBytes else (minBytes * 2)
        val perf = if (lowLatency) AudioTrack.PERFORMANCE_MODE_LOW_LATENCY else AudioTrack.PERFORMANCE_MODE_NONE
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(48000)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setBufferSizeInBytes(bufBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(perf)
            .build()
        if (track.state != AudioTrack.STATE_INITIALIZED) {
            runCatching { track.release() }
            null
        } else {
            track
        }
    }.getOrNull()

    private fun runAudioTrackLoop() {
        val bufferFrames = 512
        val minBytes = AudioTrack.getMinBufferSize(
            48000,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(bufferFrames * 4)

        var track: AudioTrack? = buildAudioTrack(minBytes, lowLatency = true)
        if (track == null || runCatching { track.play() }.isFailure) {
            runCatching { track?.release() }
            track = buildAudioTrack(minBytes, lowLatency = false)
            if (track == null || runCatching { track.play() }.isFailure) {
                runCatching { track?.release() }
                return
            }
        }

        val activeTrack = track
        val pcmOut = ShortArray(DspMath.BLOCK_SIZE * 2)
        val sumL = FloatArray(DspMath.BLOCK_SIZE)
        val sumR = FloatArray(DspMath.BLOCK_SIZE)
        val blockBudgetNs = (DspMath.BLOCK_SIZE.toDouble() / 48000.0 * 1_000_000_000.0)
        var telemetryTick = 0
        var cpuEma = 0f

        try {
            while (running.get()) {
                val t0 = System.nanoTime()
                val graph = compiledGraph.get()
                if (graph != null) {
                    graph.renderBlock(context, pcmOut, sumL, sumR)
                } else {
                    pcmOut.fill(0)
                }
                val t1 = System.nanoTime()
                val load = DspMath.safeClamp(((t1 - t0).toDouble() / blockBudgetNs).toFloat(), 0f, 1.5f)
                cpuEma = DspMath.safeClamp(cpuEma * 0.9f + load * 0.1f, 0f, 1.5f)

                activeTrack.write(pcmOut, 0, pcmOut.size)

                telemetryTick++
                if (telemetryTick >= 40 && graph != null) { // ~9.4 Hz UI telemetry update
                    telemetryTick = 0
                    runCatching {
                        publishTelemetry(
                            graph = graph,
                            cpuLoad = cpuEma,
                            backendInfo = "AudioTrack 48kHz",
                            latencyMs = 10.7f,
                            xRunCount = 0
                        )
                    }
                }
            }
        } catch (_: Throwable) {
        } finally {
            runCatching { activeTrack.stop(); activeTrack.release() }
        }
    }

    private fun needsLiveTelemetry(type: ModuleType): Boolean = when (type) {
        ModuleType.OUT, ModuleType.SCOPE, ModuleType.SPECTRUM, ModuleType.EQ_COMP,
        ModuleType.SEQ_FISH, ModuleType.SEQ_LOTTO, ModuleType.SEQ_TECH, ModuleType.SEQ_RAND, ModuleType.SEQ_CHORD,
        ModuleType.EUCLID, ModuleType.CLOCK, ModuleType.BINARY, ModuleType.PLUCK, ModuleType.WT_VCO,
        ModuleType.SAMPLER, ModuleType.TAPE, ModuleType.RADIO, ModuleType.SPEECH, ModuleType.KEYBD_2,
        ModuleType.PAD, ModuleType.DTMF, ModuleType.MIDI, ModuleType.MIDI_POLY -> true
        else -> false
    }

    private fun publishTelemetry(
        graph: CompiledRackGraph,
        cpuLoad: Float,
        backendInfo: String,
        latencyMs: Float,
        xRunCount: Int
    ) {
        var vuL = 0f
        var vuR = 0f
        for (o in graph.outModules) {
            val pl = DspMath.safeClamp(o.peakL, 0f, 1f)
            val pr = DspMath.safeClamp(o.peakR, 0f, 1f)
            if (pl > vuL) vuL = pl
            if (pr > vuR) vuR = pr
        }
        val modTele = HashMap<String, ModuleTelemetry>(graph.orderedModules.size)
        for (m in graph.orderedModules) {
            if (needsLiveTelemetry(m.type)) {
                modTele[m.instanceId] = runCatching { m.buildTelemetry() }.getOrDefault(ModuleTelemetry())
            }
        }
        val cableLevels = HashMap<String, Float>(graph.cables.size)
        val cableChannels = HashMap<String, Int>(graph.cables.size)
        for (edges in graph.incomingByModule.values) {
            for (e in edges) {
                val rawRms = e.fromModule.blockRmsOutput(e.fromPortId) / 5f
                cableLevels[e.cableId] = DspMath.safeClamp(rawRms, 0f, 1f)
                cableChannels[e.cableId] = e.fromModule.outputPolyChannels[e.fromPortIdx].coerceIn(1, DspModule.MAX_POLY_CHANNELS)
            }
        }
        onTelemetry(
            EngineTelemetry(
                vuLeft = DspMath.safeClamp(vuL, 0f, 1f),
                vuRight = DspMath.safeClamp(vuR, 0f, 1f),
                dspCpuLoad = DspMath.safeClamp(cpuLoad, 0f, 1.5f),
                cableRms = cableLevels,
                cableChannels = cableChannels,
                moduleTelemetry = modTele,
                audioBackendInfo = backendInfo,
                audioLatencyMs = latencyMs,
                xRunCount = xRunCount
            )
        )
    }
}
