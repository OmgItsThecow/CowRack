package com.cowrack.dsp

import com.cowrack.model.ModuleType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

class VcoDsp(instanceId: String) : DspModule(instanceId, ModuleType.VCO) {
    private val phases = FloatArray(MAX_POLY_CHANNELS)
    private val prevSync = BooleanArray(MAX_POLY_CHANNELS)
    private val rng = XorShift32(instanceId.hashCode())
    private val driftPhases = FloatArray(MAX_POLY_CHANNELS) { rng.nextFloat01() }

    override fun process(ctx: DspContext) {
        val chCount = maxInputPolyChannels(0, 1, 2, 3)
        for (o in 0..3) outputPolyChannels[o] = chCount

        val hasPitch = inputConnected[0]
        val hasFm = inputConnected[1]
        val hasPw = inputConnected[2]
        val hasSync = inputConnected[3]

        val coarseSemi = p(0)
        val fineCents = p(1)
        val fmAmt = p(2)
        val basePw = p(3)
        val pwmAmt = p(4)
        val driftAmt = p(5)
        val baseSemiOffset = coarseSemi / 12f + fineCents / 1200f

        for (v in 0 until chCount) {
            val pitchIn = if (v < inputPolyChannels[0]) inputPolyBuffers[0][v] else inputPolyBuffers[0][0]
            val fmIn = if (v < inputPolyChannels[1]) inputPolyBuffers[1][v] else inputPolyBuffers[1][0]
            val pwmIn = if (v < inputPolyChannels[2]) inputPolyBuffers[2][v] else inputPolyBuffers[2][0]
            val syncIn = if (v < inputPolyChannels[3]) inputPolyBuffers[3][v] else inputPolyBuffers[3][0]

            val outSin = outputPolyBuffers[0][v]
            val outTri = outputPolyBuffers[1][v]
            val outSaw = outputPolyBuffers[2][v]
            val outPls = outputPolyBuffers[3][v]

            val st = nativeState3
            st[0] = phases[v]
            st[1] = driftPhases[v]
            st[2] = if (prevSync[v]) 1f else 0f
            if (NativeAudioBridge.vcoVoiceBlock(
                    pitchIn, hasPitch, fmIn, hasFm, pwmIn, hasPw, syncIn, hasSync,
                    outSin, outTri, outSaw, outPls, st,
                    baseSemiOffset, fmAmt, basePw, pwmAmt, driftAmt,
                    DspMath.SAMPLE_RATE, DspMath.BLOCK_SIZE
                )
            ) {
                phases[v] = st[0]
                driftPhases[v] = st[1]
                prevSync[v] = st[2] > 0.5f
                continue
            }

            var ph = phases[v]
            var dPh = driftPhases[v]
            var pSync = prevSync[v]
            var lastCv = Float.NaN
            var cachedFreq = DspMath.C4_FREQ
            val hasDrift = driftAmt > 0.001f

            for (i in 0 until DspMath.BLOCK_SIZE) {
                if (hasSync) {
                    val sHigh = syncIn[i] > 1.5f
                    if (sHigh && !pSync) ph = 0f
                    pSync = sHigh
                }

                val analogDrift = if (hasDrift) {
                    dPh += 0.37f / DspMath.SAMPLE_RATE
                    if (dPh >= 1f) dPh -= 1f
                    DspMath.fastSin01(dPh) * 0.008f * driftAmt
                } else 0f

                val pitchCv = (if (hasPitch) pitchIn[i] else 0f) + baseSemiOffset + analogDrift +
                    (if (hasFm) fmIn[i] * fmAmt else 0f)
                if (pitchCv != lastCv) {
                    lastCv = pitchCv
                    cachedFreq = DspMath.cvToFreq(pitchCv).coerceIn(4f, 19_500f)
                }
                val freq = cachedFreq
                val dt = freq / DspMath.SAMPLE_RATE

                ph += dt
                if (ph >= 1f) ph -= 1f

                val pw = (basePw + (if (hasPw) (pwmIn[i] / 5f) * pwmAmt else 0f)).coerceIn(0.05f, 0.95f)
                outSin[i] = DspMath.fastSin01(ph) * 5f
                outTri[i] = (1f - 4f * abs(ph - 0.5f)) * 5f
                outSaw[i] = PolyBlep.saw(ph, dt) * 5f
                outPls[i] = PolyBlep.pulse(ph, pw, dt) * 5f
            }

            phases[v] = ph
            driftPhases[v] = dPh
            prevSync[v] = pSync
        }
    }

    private val nativeState3 = FloatArray(3)
}

class SinDsp(instanceId: String) : DspModule(instanceId, ModuleType.SIN) {
    private var phase = 0.0

    override fun process(ctx: DspContext) {
        val freq = (p(0) + p(1)).coerceIn(10f, 20_000f).toDouble()
        val level = p(2) * 5f
        val inc = freq / DspMath.SAMPLE_RATE
        val out = outBuf(0)
        for (i in 0 until DspMath.BLOCK_SIZE) {
            out[i] = (sin(phase * 2.0 * Math.PI) * level).toFloat()
            phase += inc
            if (phase >= 1.0) phase -= 1.0
        }
    }
}

class NoiseDsp(instanceId: String) : DspModule(instanceId, ModuleType.NOISE) {
    private val rng = XorShift32(0x1234ABCD xor instanceId.hashCode())
    private var b0 = 0f; private var b1 = 0f; private var b2 = 0f
    private var b3 = 0f; private var b4 = 0f; private var b5 = 0f; private var b6 = 0f
    private var brown = 0f
    private val waterSvf1 = ZdfSvf()
    private val waterSvf2 = ZdfSvf()
    private var waterModPhase = 0f
    private var dropletEnv = 0f
    private var dropletPhase = 0f
    private var dropletFreq = 900f

    override fun process(ctx: DspContext) {
        val wLvl = p(0) * 5f
        val pLvl = p(1) * 5f
        val brLvl = p(2) * 5f
        val wtLvl = p(3) * 5f

        val outW = outBuf(0)
        val outP = outBuf(1)
        val outB = outBuf(2)
        val outWt = outBuf(3)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            val white = rng.nextBipolar()
            outW[i] = white * wLvl

            // Paul Kellet Pink Noise approximation
            b0 = 0.99886f * b0 + white * 0.0555179f
            b1 = 0.99332f * b1 + white * 0.0750759f
            b2 = 0.96900f * b2 + white * 0.1538520f
            b3 = 0.86650f * b3 + white * 0.3104856f
            b4 = 0.55000f * b4 + white * 0.5329522f
            b5 = -0.7616f * b5 - white * 0.0168980f
            val pink = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362f) * 0.14f
            b6 = white * 0.115926f
            outP[i] = pink * pLvl

            brown = (brown + white * 0.025f) * 0.992f
            outB[i] = (brown * 3.2f).coerceIn(-1f, 1f) * brLvl

            // Flowing stream over rocks: modulated bandpass noise + subtle resonant bubble droplets
            waterModPhase += 0.22f / DspMath.SAMPLE_RATE
            if (waterModPhase >= 1f) waterModPhase -= 1f
            val flowMod = 650f + 420f * sin(waterModPhase * DspMath.TWO_PI) + 280f * pink
            waterSvf1.process(pink, flowMod.coerceIn(220f, 3200f), 0.55f)
            waterSvf2.process(white, (flowMod * 2.2f).coerceIn(500f, 6500f), 0.72f)
            if (rng.nextFloat01() < 0.00028f) {
                dropletEnv = 0.5f + rng.nextFloat01() * 0.5f
                dropletFreq = 550f + rng.nextFloat01() * 1400f
            }
            dropletPhase += dropletFreq / DspMath.SAMPLE_RATE
            if (dropletPhase >= 1f) dropletPhase -= 1f
            dropletFreq *= 1.00018f
            val droplet = sin(dropletPhase * DspMath.TWO_PI) * dropletEnv * 0.35f
            dropletEnv *= 0.9985f

            val water = (waterSvf1.bp * 0.9f + waterSvf2.bp * 0.55f + droplet).coerceIn(-1f, 1f)
            outWt[i] = water * wtLvl
        }
    }
}

class PadDsp(instanceId: String) : DspModule(instanceId, ModuleType.PAD) {
    private val phases = FloatArray(6)
    private var lfoPhase = 0f
    private val svfL = ZdfSvf()
    private val svfR = ZdfSvf()

    override fun process(ctx: DspContext) {
        val preset = p(0).roundToInt().coerceIn(0, 31)
        val tuneSemi = p(1)
        val morphBase = p(2)
        val spread = p(3)
        val gain = p(4)

        val cvIn = inBuf(0)
        val morphIn = inBuf(1)
        val hasCv = inputConnected[0]
        val hasMorph = inputConnected[1]

        val outL = outBuf(0)
        val outR = outBuf(1)
        val outMono = outBuf(2)

        // Derive lush harmonic / detune character from preset index (32 distinct vintage voicings)
        val harmonicProfile = preset % 4
        val brightScale = 0.5f + (preset / 31f) * 1.4f
        val detuneSpread = 0.0025f + ((preset * 7) % 11) * 0.0008f
        val fifthWeight = if (preset % 3 == 0) 0.42f else if (preset % 3 == 1) 0.25f else 0.12f
        val ratios = when (harmonicProfile) {
            0 -> floatArrayOf(0.5f, 1f, 1.004f, 1.498f, 2f, 3.01f)   // Crystal / Bell
            1 -> floatArrayOf(1f, 1.003f, 0.997f, 2f, 2.006f, 4f)     // Universe Warm Pad
            2 -> floatArrayOf(0.5f, 1f, 1.5f, 2f, 2.5f, 3f)           // Choir / Formant
            else -> floatArrayOf(1f, 1.005f, 0.995f, 1.011f, 0.989f, 2f) // Analog Ensemble
        }

        for (i in 0 until DspMath.BLOCK_SIZE) {
            val pitchCv = (if (hasCv) cvIn[i] else -0.5f) + tuneSemi / 12f
            val baseFreq = DspMath.cvToFreq(pitchCv).coerceIn(20f, 8000f)
            val morph = (morphBase + if (hasMorph) morphIn[i] / 5f else 0f).coerceIn(0f, 1f)

            lfoPhase += (0.18f + morph * 0.4f) / DspMath.SAMPLE_RATE
            if (lfoPhase >= 1f) lfoPhase -= 1f
            val lfo = sin(lfoPhase * DspMath.TWO_PI)

            var sumL = 0f
            var sumR = 0f
            for (v in 0..5) {
                val f = baseFreq * ratios[v] * (1f + (v - 2.5f) * detuneSpread)
                phases[v] += f / DspMath.SAMPLE_RATE
                if (phases[v] >= 1f) phases[v] -= 1f
                val s = sin(phases[v] * DspMath.TWO_PI + lfo * 0.4f * morph)
                val sawHint = (2f * phases[v] - 1f) * 0.3f * morph
                val voice = (s * 0.8f + sawHint) * if (v == 3) fifthWeight else 0.35f
                val pan = 0.5f + ((if (v % 2 == 0) -1f else 1f) * 0.48f * spread)
                sumL += voice * (1f - pan) * 1.5f
                sumR += voice * pan * 1.5f
            }

            val cutoff = (380f + morph * 4600f * brightScale + lfo * 350f).coerceIn(140f, 14_000f)
            svfL.process(sumL, cutoff, 0.18f)
            svfR.process(sumR, cutoff, 0.18f)

            val l = DspMath.softClip5V(svfL.lp * gain * 3.4f)
            val r = DspMath.softClip5V(svfR.lp * gain * 3.4f)
            outL[i] = l
            outR[i] = r
            outMono[i] = (l + r) * 0.5f
        }
    }
}

class DtmfDsp(instanceId: String) : DspModule(instanceId, ModuleType.DTMF) {
    companion object {
        val ROW_FREQS = floatArrayOf(697f, 770f, 852f, 941f)
        val COL_FREQS = floatArrayOf(1209f, 1336f, 1477f, 1633f)
        val LABELS = listOf("1", "2", "3", "A", "4", "5", "6", "B", "7", "8", "9", "C", "*", "0", "#", "D")
    }

    @Volatile private var activeKey = -1
    @Volatile private var latchedKey = 0
    private var phRow = 0f
    private var phCol = 0f

    override fun onUiCommand(command: String, arg: String) {
        when (command) {
            "key_down" -> {
                val k = arg.toIntOrNull()?.coerceIn(0, 15) ?: return
                activeKey = k
                latchedKey = k
            }
            "key_up" -> activeKey = -1
        }
    }

    override fun process(ctx: DspContext) {
        val level = p(0) * 3.2f
        val hold = p(1) >= 0.5f
        val cvIn = inBuf(0)
        val gateIn = inBuf(1)
        val hasCv = inputConnected[0]
        val hasGate = inputConnected[1]
        val out = outBuf(0)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            val gateTriggered = hasGate && gateIn[i] > 1.5f
            val key = when {
                activeKey >= 0 -> activeKey
                gateTriggered && hasCv -> (((cvIn[i] + 5f) / 10f) * 15f).roundToInt().coerceIn(0, 15)
                gateTriggered || hold -> latchedKey
                else -> -1
            }
            if (key < 0) {
                out[i] = 0f
                continue
            }
            val row = key / 4
            val col = key % 4
            phRow += ROW_FREQS[row] / DspMath.SAMPLE_RATE
            phCol += COL_FREQS[col] / DspMath.SAMPLE_RATE
            if (phRow >= 1f) phRow -= 1f
            if (phCol >= 1f) phCol -= 1f
            out[i] = (sin(phRow * DspMath.TWO_PI) + sin(phCol * DspMath.TWO_PI)) * 0.5f * level
        }
    }
}

class MicDsp(instanceId: String) : DspModule(instanceId, ModuleType.MIC) {
    private val frameScratch = FloatArray(2)
    @Volatile private var vu = 0f

    override fun process(ctx: DspContext) {
        val live = p(0) >= 0.5f
        val gL = p(1)
        val gR = p(2)
        val outL = outBuf(0)
        val outR = outBuf(1)
        if (!live) {
            outL.fill(0f)
            outR.fill(0f)
            vu = 0f
            return
        }
        var peak = 0f
        for (i in 0 until DspMath.BLOCK_SIZE) {
            ctx.popMicFrame(frameScratch)
            val l = DspMath.softClip5V(frameScratch[0] * 5f * gL)
            val r = DspMath.softClip5V(frameScratch[1] * 5f * gR)
            outL[i] = l
            outR[i] = r
            val a = abs(l) / 5f
            if (a > peak) peak = a
        }
        vu = vu * 0.7f + peak * 0.3f
    }

    override fun buildTelemetry() = ModuleTelemetry(ledLevel = vu)
}

class SamplerDsp(instanceId: String) : DspModule(instanceId, ModuleType.SAMPLER) {
    companion object {
        const val MAX_FRAMES = 48_000 * 30 // 30 seconds stereo
    }

    val bufferL = FloatArray(MAX_FRAMES)
    val bufferR = FloatArray(MAX_FRAMES)
    @Volatile var recordedFrames = 48_000 * 2 // pre-seeded 2-sec demo synth perc sample!
    private val sliceStarts = FloatArray(12) { it / 12f }
    private val sliceEnds = FloatArray(12) { (it + 1) / 12f }

    @Volatile private var isRecording = false
    private var recCursor = 0
    private var playCursor = 0.0
    private var playing = false
    private var activeSlice = 0
    private var gatePrev = false
    private var envLevel = 0f
    private var envState = 0 // 0=idle, 1=att, 2=sus, 3=rel
    private var pingForward = true
    private val previewWave = FloatArray(48)

    init {
        // Seed crisp playable synth/percussion transients across slices so Sampler sounds great immediately
        for (i in 0 until recordedFrames) {
            val t = i.toFloat() / 48_000f
            val localT = (i % 8000) / 48_000f
            val slice = (i / 8000) % 12
            val freq = 85f * 2f.pow(slice / 4f)
            val decay = kotlin.math.exp(-localT * 18f)
            val sample = sin(DspMath.TWO_PI * freq * localT) * decay * 3.5f
            bufferL[i] = sample
            bufferR[i] = sample
        }
        rebuildPreview()
    }

    fun loadWave(wave: WavCodec.StereoWave) {
        val count = wave.left.size.coerceAtMost(MAX_FRAMES)
        System.arraycopy(wave.left, 0, bufferL, 0, count)
        System.arraycopy(wave.right, 0, bufferR, 0, count)
        recordedFrames = count.coerceAtLeast(1024)
        rebuildPreview()
    }

    private fun rebuildPreview() {
        val len = recordedFrames.coerceAtLeast(1)
        for (b in previewWave.indices) {
            val start = (b * len) / previewWave.size
            val end = ((b + 1) * len) / previewWave.size
            var pk = 0f
            var s = start
            while (s < end) {
                val a = abs(bufferL[s]) / 5f
                if (a > pk) pk = a
                s += maxOf(1, (end - start) / 16)
            }
            previewWave[b] = pk.coerceIn(0f, 1f)
        }
    }

    override fun onUiCommand(command: String, arg: String) {
        when (command) {
            "toggle_rec" -> {
                isRecording = !isRecording
                if (isRecording) recCursor = 0 else rebuildPreview()
            }
            "auto_chop" -> {
                for (i in 0..11) {
                    sliceStarts[i] = i / 12f
                    sliceEnds[i] = (i + 1) / 12f
                }
            }
            "zero_snap" -> {
                val s = activeSlice.coerceIn(0, 11)
                val len = recordedFrames.coerceAtLeast(1)
                var idx = (sliceStarts[s] * len).toInt().coerceIn(1, len - 2)
                for (d in 0..512) {
                    if (idx + d + 1 < len && bufferL[idx + d] <= 0f && bufferL[idx + d + 1] >= 0f) {
                        idx += d; break
                    }
                }
                sliceStarts[s] = idx.toFloat() / len
            }
            "pad_down" -> {
                val pad = arg.toIntOrNull()?.coerceIn(0, 11) ?: 0
                activeSlice = pad
                setParam("subSam", pad.toFloat())
                triggerSlice(pad)
            }
            "pad_up" -> {
                if (envState != 0) envState = 3
            }
        }
    }

    private fun triggerSlice(slice: Int) {
        activeSlice = slice.coerceIn(0, 11)
        val len = recordedFrames.coerceAtLeast(1)
        playCursor = (sliceStarts[activeSlice] * len).toDouble()
        pingForward = true
        playing = true
        envState = 1
    }

    override fun process(ctx: DspContext) {
        val mode = p(0).roundToInt() // 0=RECO, 1=EDIT, 2=PLAY
        val manualSlice = p(1).roundToInt().coerceIn(0, 11)
        val tuneSemi = p(2)
        val loopMode = p(3).roundToInt()
        val attSec = p(4).coerceAtLeast(0.001f)
        val relSec = p(5).coerceAtLeast(0.005f)
        val gain = p(6)
        val gateOverride = p(7) >= 0.5f

        val inL = inBuf(0)
        val inR = if (inputConnected[1]) inBuf(1) else inBuf(0)
        val gateIn = inBuf(2)
        val cvIn = inBuf(3)
        val subSamIn = inBuf(4)

        val outL = outBuf(0)
        val outR = outBuf(1)
        val mono = outBuf(2)

        if (mode == 0) { // RECO
            for (i in 0 until DspMath.BLOCK_SIZE) {
                val l = DspMath.sanitize(inL[i])
                val r = DspMath.sanitize(inR[i])
                if (isRecording) {
                    bufferL[recCursor] = l
                    bufferR[recCursor] = r
                    recCursor = (recCursor + 1) % MAX_FRAMES
                    recordedFrames = maxOf(recordedFrames, recCursor).coerceAtMost(MAX_FRAMES)
                }
                outL[i] = l * gain
                outR[i] = r * gain
                mono[i] = (outL[i] + outR[i]) * 0.5f
            }
            return
        }

        val len = recordedFrames.coerceAtLeast(1)
        for (i in 0 until DspMath.BLOCK_SIZE) {
            val gHigh = (inputConnected[2] && gateIn[i] > 1.5f) || (mode == 1 && gateOverride)
            if (gHigh && !gatePrev) {
                val chosen = if (inputConnected[4]) {
                    (((subSamIn[i] + 5f) / 10f) * 11f).roundToInt().coerceIn(0, 11)
                } else manualSlice
                triggerSlice(chosen)
            } else if (!gHigh && gatePrev && envState != 0) {
                envState = 3
            }
            gatePrev = gHigh

            if (!playing || envState == 0) {
                outL[i] = 0f; outR[i] = 0f; mono[i] = 0f
                continue
            }

            when (envState) {
                1 -> {
                    envLevel += 1f / (attSec * DspMath.SAMPLE_RATE)
                    if (envLevel >= 1f) { envLevel = 1f; envState = 2 }
                }
                3 -> {
                    envLevel -= 1f / (relSec * DspMath.SAMPLE_RATE)
                    if (envLevel <= 0f) { envLevel = 0f; envState = 0; playing = false }
                }
            }

            val pitchCv = (if (inputConnected[3]) cvIn[i] else 0f) + tuneSemi / 12f
            val rate = 2.0.pow(pitchCv.toDouble()).coerceIn(0.125, 8.0)

            val startFrame = (sliceStarts[activeSlice] * len).toInt().coerceIn(0, len - 1)
            val endFrame = (sliceEnds[activeSlice] * len).toInt().coerceIn(startFrame + 1, len)
            val idx0 = playCursor.toInt().coerceIn(startFrame, endFrame - 1)
            val idx1 = (idx0 + 1).coerceAtMost(endFrame - 1)
            val frac = (playCursor - idx0).toFloat().coerceIn(0f, 1f)

            val sL = DspMath.lerp(bufferL[idx0], bufferL[idx1], frac) * envLevel * gain
            val sR = DspMath.lerp(bufferR[idx0], bufferR[idx1], frac) * envLevel * gain
            outL[i] = sL
            outR[i] = sR
            mono[i] = (sL + sR) * 0.5f

            playCursor += if (pingForward) rate else -rate
            if (playCursor >= endFrame) {
                when (loopMode) {
                    1 -> playCursor = startFrame.toDouble()
                    2 -> { playCursor = (endFrame - 1).toDouble(); pingForward = false }
                    else -> { playing = false; envState = 0 }
                }
            } else if (playCursor < startFrame) {
                if (loopMode == 2) {
                    playCursor = startFrame.toDouble(); pingForward = true
                } else {
                    playing = false; envState = 0
                }
            }
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(
        activeStep = activeSlice,
        waveformPreview = previewWave,
        playhead01 = (playCursor.toFloat() / recordedFrames.coerceAtLeast(1)).coerceIn(0f, 1f),
        recording = isRecording,
        playing = playing
    )
}

class SpeechDsp(instanceId: String) : DspModule(instanceId, ModuleType.SPEECH) {
    private val synth = FormantSpeechSynth()
    private val rng = XorShift32(0x7A1C)
    private var prevTrig = false
    private var seqIndex = 0
    @Volatile var words: MutableList<String> = FormantSpeechSynth.DEFAULT_WORDS.toMutableList()

    override fun syncCustomData(data: Map<String, String>) {
        super.syncCustomData(data)
        data["words"]?.let { raw ->
            val list = raw.split("|").map { it.trim() }.filter { it.isNotEmpty() }
            if (list.isNotEmpty()) words = list.toMutableList()
        }
    }

    override fun onUiCommand(command: String, arg: String) {
        when (command) {
            "trig" -> speakNow(0f)
            "add_word" -> if (arg.isNotBlank()) words.add(arg.uppercase())
            "del_word" -> {
                val idx = arg.toIntOrNull() ?: p(1).roundToInt()
                if (words.size > 1 && idx in words.indices) words.removeAt(idx)
            }
        }
    }

    private fun speakNow(wordCv: Float) {
        val mode = p(0).roundToInt()
        val list = words.ifEmpty { FormantSpeechSynth.DEFAULT_WORDS }
        when (mode) {
            0 -> { // ONE WORD
                val idx = if (inputConnected[1]) {
                    (((wordCv + 5f) / 10f) * (list.size - 1)).roundToInt().coerceIn(0, list.lastIndex)
                } else {
                    p(1).roundToInt().coerceIn(0, list.lastIndex)
                }
                synth.triggerWord(list[idx])
            }
            1 -> { // SEQ WORD
                val idx = seqIndex % list.size
                seqIndex++
                setParam("wordIdx", idx.toFloat())
                synth.triggerWord(list[idx])
            }
            2 -> { // RND WORD
                val idx = (rng.nextFloat01() * list.size).toInt().coerceIn(0, list.lastIndex)
                setParam("wordIdx", idx.toFloat())
                synth.triggerWord(list[idx])
            }
            else -> synth.triggerRandomAllophone()
        }
    }

    override fun process(ctx: DspContext) {
        val trigIn = inBuf(0)
        val wordCvIn = inBuf(1)
        val frqCvIn = inBuf(2)
        val hasTrig = inputConnected[0]
        val hasFrqCv = inputConnected[2]
        val basePitch = p(2)
        val speed = p(3)
        val formant = p(4)
        val out = outBuf(0)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            if (hasTrig) {
                val high = trigIn[i] > 1.5f
                if (high && !prevTrig) speakNow(wordCvIn[i])
                prevTrig = high
            }
            val pitchMul = basePitch * (if (hasFrqCv) 2f.pow(frqCvIn[i].coerceIn(-2f, 2f)) else 1f)
            out[i] = synth.processSample(pitchMul, speed, formant)
        }
    }
}

class TapeDsp(instanceId: String) : DspModule(instanceId, ModuleType.TAPE) {
    companion object {
        const val MAX_FRAMES = 48_000 * 60 // 60 seconds stereo cassette buffer
    }

    val tapeL = FloatArray(MAX_FRAMES)
    val tapeR = FloatArray(MAX_FRAMES)
    @Volatile var validFrames = 0
    @Volatile var cursor = 0.0
    @Volatile var playing = false
    @Volatile var recording = false
    private var prevTrig = false
    private var pendingArmedOp = 0 // 0=none, 1=play, 2=rec

    fun loadWave(wave: WavCodec.StereoWave) {
        val count = wave.left.size.coerceAtMost(MAX_FRAMES)
        System.arraycopy(wave.left, 0, tapeL, 0, count)
        System.arraycopy(wave.right, 0, tapeR, 0, count)
        validFrames = count
        cursor = 0.0
    }

    override fun onUiCommand(command: String, arg: String) {
        val armed = p(2) >= 0.5f
        when (command) {
            "play" -> if (armed && inputConnected[2]) {
                pendingArmedOp = 1
            } else {
                playing = !playing
                if (!playing) recording = false
            }
            "rec" -> if (armed && inputConnected[2]) {
                pendingArmedOp = 2
            } else {
                recording = !recording
                playing = recording
            }
            "stop" -> {
                playing = false; recording = false; pendingArmedOp = 0
            }
            "rewind" -> {
                cursor = 0.0
            }
            "clear" -> {
                tapeL.fill(0f); tapeR.fill(0f); validFrames = 0; cursor = 0.0
                playing = false; recording = false
            }
            "nudge_back" -> {
                cursor = (cursor - 4800.0).coerceAtLeast(0.0)
            }
            "nudge_fwd" -> {
                cursor = (cursor + 4800.0).coerceAtMost((validFrames - 1).coerceAtLeast(0).toDouble())
            }
        }
    }

    override fun process(ctx: DspContext) {
        val speed = p(0).toDouble()
        val dub = p(1) >= 0.5f
        val loop = p(3) >= 0.5f
        val gain = p(4)

        val inL = inBuf(0)
        val inR = if (inputConnected[1]) inBuf(1) else inBuf(0)
        val trigIn = inBuf(2)
        val outL = outBuf(0)
        val outR = outBuf(1)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            if (inputConnected[2]) {
                val t = trigIn[i] > 1.5f
                if (t && !prevTrig && pendingArmedOp != 0) {
                    if (pendingArmedOp == 1) playing = true
                    if (pendingArmedOp == 2) { playing = true; recording = true }
                    pendingArmedOp = 0
                }
                prevTrig = t
            }

            val iL = DspMath.sanitize(inL[i])
            val iR = DspMath.sanitize(inR[i])

            if (!playing) {
                // Monitor input through tape head when stopped
                outL[i] = iL * gain
                outR[i] = iR * gain
                continue
            }

            val idx = cursor.toInt().coerceIn(0, MAX_FRAMES - 1)
            val idxNext = (idx + 1).coerceAtMost(MAX_FRAMES - 1)
            val frac = (cursor - idx).toFloat()
            val playL = DspMath.lerp(tapeL[idx], tapeL[idxNext], frac)
            val playR = DspMath.lerp(tapeR[idx], tapeR[idxNext], frac)

            if (recording) {
                if (dub) {
                    tapeL[idx] = (tapeL[idx] + iL).coerceIn(-6f, 6f)
                    tapeR[idx] = (tapeR[idx] + iR).coerceIn(-6f, 6f)
                } else {
                    tapeL[idx] = iL
                    tapeR[idx] = iR
                }
                validFrames = maxOf(validFrames, idx + 1)
            }

            outL[i] = (if (dub || recording) playL + iL * (if (recording) 0.5f else 1f) else playL) * gain
            outR[i] = (if (dub || recording) playR + iR * (if (recording) 0.5f else 1f) else playR) * gain

            cursor += speed
            val maxPlay = if (recording) MAX_FRAMES else validFrames.coerceAtLeast(1)
            if (cursor >= maxPlay) {
                if (loop && !recording) cursor = 0.0
                else { cursor = 0.0; playing = false; recording = false }
            }
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(
        recording = recording,
        playing = playing,
        tapeSeconds = (cursor / 48_000.0).toFloat(),
        playhead01 = if (validFrames > 0) (cursor.toFloat() / validFrames).coerceIn(0f, 1f) else 0f
    )
}

class RadioDsp(instanceId: String) : DspModule(instanceId, ModuleType.RADIO) {
    private val rng = XorShift32(0xFAD10)
    private val frameLR = FloatArray(2)
    private var lastStation = -1
    private var lastPlay = false
    private var carrierPhase = 0f
    private var morsePhase = 0f
    private val svf = ZdfSvf()
    @Volatile private var cachedTrackInfo = "Ready"
    @Volatile private var cachedBuffer = 0.5f

    override fun process(ctx: DspContext) {
        val station = p(0).roundToInt().coerceIn(0, 7)
        val play = p(1) >= 0.5f
        val staticAmt = p(2)
        val gain = p(3)

        if (station != lastStation || play != lastPlay) {
            lastStation = station
            lastPlay = play
            ctx.radioSource?.selectStation(station, play)
        }
        ctx.radioSource?.let {
            cachedTrackInfo = it.trackInfo()
            cachedBuffer = it.bufferLevel()
        }

        val tuneCv = inBuf(0)
        val outL = outBuf(0)
        val outR = outBuf(1)

        if (!play) {
            outL.fill(0f); outR.fill(0f)
            return
        }

        val src = ctx.radioSource
        for (i in 0 until DspMath.BLOCK_SIZE) {
            val hasStream = src?.readStereoFrame(frameLR) == true
            var l = frameLR[0] * 4f
            var r = frameLR[1] * 4f

            if (!hasStream || station >= 5) {
                // Procedural Shortwave Numbers / Morse / Space Beacon synthesizer (always works even offline!)
                val cvMod = if (inputConnected[0]) tuneCv[i] * 250f else 0f
                val toneF = when (station) {
                    5 -> 720f + ((morsePhase.toInt() % 5) * 140f) + cvMod
                    6 -> 980f + cvMod
                    else -> 430f + sin(morsePhase * 0.25f) * 190f + cvMod
                }
                carrierPhase += toneF.coerceIn(100f, 4000f) / DspMath.SAMPLE_RATE
                if (carrierPhase >= 1f) carrierPhase -= 1f
                morsePhase += 4.2f / DspMath.SAMPLE_RATE
                val gate = if ((morsePhase * 3.1f).toInt() % 3 != 0) 1f else 0.1f
                val noise = rng.nextBipolar()
                svf.process(noise, (900f + cvMod).coerceIn(200f, 5000f), 0.72f)
                val sig = sin(carrierPhase * DspMath.TWO_PI) * gate * 1.4f + svf.bp * 2.1f
                l = sig
                r = sig * 0.94f + svf.hp * 0.35f
            }

            val crk = rng.nextBipolar() * staticAmt * 1.8f
            outL[i] = DspMath.softClip5V((l + crk) * gain)
            outR[i] = DspMath.softClip5V((r - crk * 0.6f) * gain)
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(
        playing = lastPlay,
        radioTrackInfo = if (lastStation >= 5) "Shortwave Procedural HF Beacon" else cachedTrackInfo,
        radioBufferFill = cachedBuffer
    )
}

class DrumVoiceDsp(instanceId: String) : DspModule(instanceId, ModuleType.DRUM_VOICE) {
    private val rng = XorShift32(0xD808)
    private var prevTrig = false
    private var ampEnv = 0f
    private var pitchEnv = 0f
    private var oscPhase = 0f
    private val metalPhases = FloatArray(6)
    private val svf = ZdfSvf()
    private var accentMul = 1f

    override fun onUiCommand(command: String, arg: String) {
        if (command == "trig") triggerDrum(1f)
    }

    private fun triggerDrum(acc: Float) {
        ampEnv = 1f
        pitchEnv = 1f
        oscPhase = 0f
        accentMul = acc.coerceIn(0.4f, 1.5f)
    }

    override fun process(ctx: DspContext) {
        val model = p(0).roundToInt().coerceIn(0, 6) // 0=KICK, 1=SNARE, 2=CLAP, 3=CHH, 4=OHH, 5=TOM, 6=METAL
        val tuneSemi = p(1)
        val decaySec = p(2).coerceIn(0.02f, 2f)
        val tone = p(3)
        val punch = p(4)
        val level = p(5) * 4.5f

        val trigIn = inBuf(0)
        val accIn = inBuf(1)
        val pitchCv = inBuf(2)
        val out = outBuf(0)

        val decayCoef = kotlin.math.exp(-1.0 / (decaySec * DspMath.SAMPLE_RATE)).toFloat()
        val pDecaySec = if (model == 0) 0.022 else 0.045
        val pDecayCoef = kotlin.math.exp(-1.0 / (pDecaySec * DspMath.SAMPLE_RATE)).toFloat()

        for (i in 0 until DspMath.BLOCK_SIZE) {
            if (inputConnected[0]) {
                val high = trigIn[i] > 1.5f
                if (high && !prevTrig) {
                    val acc = if (inputConnected[1]) (0.65f + (accIn[i] / 5f) * 0.75f) else 1f
                    triggerDrum(acc)
                }
                prevTrig = high
            }
            if (ampEnv < 1e-4f) {
                out[i] = 0f
                continue
            }

            val pitchMul = 2f.pow((tuneSemi + (if (inputConnected[2]) pitchCv[i] * 12f else 0f)) / 12f)
            val sig: Float = when (model) {
                0 -> { // 808/909 Analog Kick
                    val f = (48f * pitchMul + pitchEnv * (140f + punch * 260f)).coerceIn(25f, 1200f)
                    oscPhase += f / DspMath.SAMPLE_RATE
                    if (oscPhase >= 1f) oscPhase -= 1f
                    val body = sin(oscPhase * DspMath.TWO_PI)
                    val sat = kotlin.math.tanh(body * (1f + tone * 2.5f))
                    sat * ampEnv
                }
                1 -> { // Snare
                    val f = (165f * pitchMul + pitchEnv * 110f).coerceIn(60f, 900f)
                    oscPhase += f / DspMath.SAMPLE_RATE
                    if (oscPhase >= 1f) oscPhase -= 1f
                    val shell = sin(oscPhase * DspMath.TWO_PI) * ampEnv * ampEnv
                    svf.process(rng.nextBipolar(), (1600f + tone * 4500f), 0.35f)
                    (shell * (1f - tone * 0.4f) + svf.hp * (0.4f + punch * 0.6f) * ampEnv)
                }
                2 -> { // Analog Clap
                    val burst = if (ampEnv > 0.85f || (ampEnv in 0.65f..0.78f)) (0.85f + punch * 0.55f) else 0.45f
                    svf.process(rng.nextBipolar(), 1150f + tone * 1800f, 0.55f)
                    svf.bp * 1.8f * ampEnv * burst
                }
                3, 4 -> { // Closed / Open Hi-Hat (6-oscillator metallic bank)
                    val ratios = floatArrayOf(205f, 304f, 369f, 522f, 540f, 800f)
                    var sum = 0f
                    for (m in 0..5) {
                        metalPhases[m] += (ratios[m] * pitchMul) / DspMath.SAMPLE_RATE
                        if (metalPhases[m] >= 1f) metalPhases[m] -= 1f
                        sum += if (metalPhases[m] < 0.5f) 0.16f else -0.16f
                    }
                    svf.process(sum + rng.nextBipolar() * (0.15f + punch * 0.35f), 5200f + tone * 6000f, 0.3f)
                    svf.hp * (1.2f + punch * 0.7f) * ampEnv
                }
                5 -> { // Tom
                    val f = (92f * pitchMul + pitchEnv * (80f + punch * 140f)).coerceIn(40f, 800f)
                    oscPhase += f / DspMath.SAMPLE_RATE
                    if (oscPhase >= 1f) oscPhase -= 1f
                    sin(oscPhase * DspMath.TWO_PI) * ampEnv
                }
                else -> { // FM Metallic Perc
                    val mod = sin(oscPhase * DspMath.TWO_PI * (1.414f + tone * 2f)) * (1f + punch * 4f)
                    oscPhase += (220f * pitchMul) / DspMath.SAMPLE_RATE
                    if (oscPhase >= 1f) oscPhase -= 1f
                    sin(oscPhase * DspMath.TWO_PI + mod) * ampEnv
                }
            }

            ampEnv *= if (model == 3) minOf(decayCoef, 0.9965f) else decayCoef
            pitchEnv *= pDecayCoef
            out[i] = DspMath.softClip5V(sig * level * accentMul)
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(ledLevel = ampEnv)
}
