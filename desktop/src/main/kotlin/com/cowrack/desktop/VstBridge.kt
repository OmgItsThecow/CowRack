package com.cowrack.desktop

import com.cowrack.data.FactoryPatches
import com.cowrack.dsp.CompiledRackGraph
import com.cowrack.dsp.DspContext
import com.cowrack.dsp.DspMath
import com.cowrack.dsp.DspModule
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

/**
 * Entry point called from the JUCE VST3 C++ host over JNI.
 * Manages a self-contained DSP graph and renders stereo audio in fixed 128-sample blocks.
 */
object VstBridge {
    private val context = DspContext()
    private val modulePool = ConcurrentHashMap<String, DspModule>()
    private val compiledGraph = AtomicReference<CompiledRackGraph?>(null)

    private val blockL = FloatArray(DspMath.BLOCK_SIZE)
    private val blockR = FloatArray(DspMath.BLOCK_SIZE)
    private var blockCursor = DspMath.BLOCK_SIZE

    @Volatile
    private var initialized = false

    @JvmStatic
    fun init() {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            context.globalPlay = false
            context.muted = false
            loadFactoryPreset(0)
            initialized = true
        }
    }

    @JvmStatic
    fun getPresetCount(): Int = FactoryPatches.ALL.size

    @JvmStatic
    fun getPresetName(index: Int): String {
        val list = FactoryPatches.ALL
        return list.getOrNull(index)?.name ?: ""
    }

    @JvmStatic
    fun loadFactoryPreset(index: Int) {
        val list = FactoryPatches.ALL
        val patch = list[index.coerceIn(0, list.lastIndex)]
        compiledGraph.set(CompiledRackGraph.compile(patch, modulePool))
        blockCursor = DspMath.BLOCK_SIZE
    }

    @JvmStatic
    fun setPlaying(playing: Boolean) {
        context.globalPlay = playing
    }

    @JvmStatic
    fun setMuted(muted: Boolean) {
        context.muted = muted
    }

    @JvmStatic
    fun noteOn(channel: Int, note: Int, velocity: Float) {
        context.midiState.noteOn(channel.coerceIn(0, 15), note.coerceIn(0, 127), velocity.coerceIn(0f, 1f))
    }

    @JvmStatic
    fun noteOff(channel: Int, note: Int) {
        context.midiState.noteOff(channel.coerceIn(0, 15), note.coerceIn(0, 127))
    }

    @JvmStatic
    fun controlChange(channel: Int, cc: Int, value: Float) {
        context.midiState.onCc(channel.coerceIn(0, 15), cc.coerceIn(0, 127), value.coerceIn(0f, 1f))
    }

    @JvmStatic
    fun pitchBend(value: Float) {
        context.midiState.pitchBend = value.coerceIn(-1f, 1f)
    }

    @JvmStatic
    fun processBlock(outL: FloatArray, outR: FloatArray, numSamples: Int) {
        if (!initialized) init()
        val graph = compiledGraph.get()
        if (graph == null) {
            outL.fill(0f, 0, numSamples)
            outR.fill(0f, 0, numSamples)
            return
        }
        var written = 0
        while (written < numSamples) {
            if (blockCursor >= DspMath.BLOCK_SIZE) {
                graph.renderBlock(context, null, blockL, blockR)
                blockCursor = 0
            }
            val avail = DspMath.BLOCK_SIZE - blockCursor
            val toCopy = minOf(avail, numSamples - written)
            System.arraycopy(blockL, blockCursor, outL, written, toCopy)
            System.arraycopy(blockR, blockCursor, outR, written, toCopy)
            blockCursor += toCopy
            written += toCopy
        }
    }
}
