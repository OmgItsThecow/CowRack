package com.cowrack.dsp

import com.cowrack.model.ModuleType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * 4 New CowRack-Exclusive Hardware-Inspired DSP Modules:
 * 1. PLUCK   — 8-voice polyphonic Karplus-Strong string + 4-band Modal Resonator
 * 2. WT:VCO  — 8-voice polyphonic morphing 16-frame wavetable oscillator + custom WAV import
 * 3. MATHS   — Dual Rise/Fall function generator + attenuverters + analog computer
 * 4. EQ:COMP — Stereo 4-band parametric EQ + sidechain VCA bus compressor
 */

class PluckDsp(instanceId: String) : DspModule(instanceId, ModuleType.PLUCK) {
    private val maxDelay = 2048
    private val delayLines = Array(MAX_POLY_CHANNELS) { FloatArray(maxDelay) }
    private val writePos = IntArray(MAX_POLY_CHANNELS)
    private val lpState = FloatArray(MAX_POLY_CHANNELS)
    private val prevStrum = BooleanArray(MAX_POLY_CHANNELS)
    private val burstRemaining = IntArray(MAX_POLY_CHANNELS)
    private val modalBank = Array(MAX_POLY_CHANNELS) { Array(4) { ZdfSvf() } }
    private val voiceActiveFrames = IntArray(MAX_POLY_CHANNELS)
    private val rng = XorShift32(0x710C4 xor instanceId.hashCode())
    @Volatile private var lastLed = 0f

    override fun onUiCommand(command: String, arg: String) {
        if (command == "strum") {
            burstRemaining[0] = 64
            voiceActiveFrames[0] = 48_000 * 4
        }
    }

    override fun process(ctx: DspContext) {
        val model = p(0).roundToInt() // 0=STRING, 1=MODAL
        val baseStruct = p(1)
        val baseBright = p(2)
        val damp = p(3)
        val pickPos = p(4).coerceIn(0.05f, 0.95f)
        val gain = p(5)

        val chCount = maxInputPolyChannels(0, 1)
        outputPolyChannels[0] = 1
        outputPolyChannels[1] = 1

        val outL = outBuf(0)
        val outR = outBuf(1)
        outL.fill(0f)
        outR.fill(0f)

        val norm = 1f / sqrt(chCount.toFloat())
        val hasExcite = inputConnected[2]
        val hasStrCv = inputConnected[3]
        val hasBrtCv = inputConnected[4]
        val hasPitch = inputConnected[0]
        val hasStrum = inputConnected[1]
        val modalRatios = floatArrayOf(1f, 2.0f + baseStruct * 0.78f, 3.0f + baseStruct * 1.9f, 4.1f + baseStruct * 3.4f)

        var maxPeak = 0f
        for (v in 0 until chCount) {
            val pitchArr = if (v < inputPolyChannels[0]) inputPolyBuffers[0][v] else inputPolyBuffers[0][0]
            val strumArr = if (v < inputPolyChannels[1]) inputPolyBuffers[1][v] else inputPolyBuffers[1][0]

            var hasRisingStrum = false
            if (hasStrum) {
                for (i in 0 until DspMath.BLOCK_SIZE) {
                    if (strumArr[i] > 1.5f) {
                        hasRisingStrum = true
                        break
                    }
                }
            }
            if (!hasExcite && !hasRisingStrum && burstRemaining[v] == 0 && voiceActiveFrames[v] <= 0) {
                prevStrum[v] = false
                continue
            }

            val line = delayLines[v]
            val pan = if (chCount == 1) 0.5f else (v.toFloat() / (chCount - 1)) * 0.7f + 0.15f
            val gL = cos(pan * PI.toFloat() * 0.5f) * norm * gain * 3.8f
            val gR = sin(pan * PI.toFloat() * 0.5f) * norm * gain * 3.8f
            var lastCv = Float.NaN
            var cachedFreq = 130.8128f
            var voicePeak = 0f

            for (i in 0 until DspMath.BLOCK_SIZE) {
                if (hasStrum) {
                    val sHigh = strumArr[i] > 1.5f
                    if (sHigh && !prevStrum[v]) {
                        burstRemaining[v] = (48 + (1f - baseBright) * 64).toInt()
                        voiceActiveFrames[v] = 48_000 * 4
                    }
                    prevStrum[v] = sHigh
                }

                var exc = if (hasExcite) inputPolyBuffers[2][0][i] * 0.25f else 0f
                if (burstRemaining[v] > 0) {
                    burstRemaining[v]--
                    exc += rng.nextBipolar() * 1.1f
                }

                val cv = if (hasPitch) pitchArr[i] else -1f
                if (cv != lastCv) {
                    lastCv = cv
                    cachedFreq = DspMath.cvToFreq(cv).coerceIn(28f, 6000f)
                }
                val freq = cachedFreq
                val bright = (baseBright + if (hasBrtCv) inputPolyBuffers[4][0][i] * 0.15f else 0f).coerceIn(0.05f, 0.98f)
                val struct = (baseStruct + if (hasStrCv) inputPolyBuffers[3][0][i] * 0.15f else 0f).coerceIn(0f, 1f)

                val sample: Float = if (model == 0) {
                    // Karplus-Strong Fractional Delay + Pick Comb + Lowpass Damping
                    val delaySamples = (DspMath.SAMPLE_RATE / freq - 0.5f).coerceIn(8f, (maxDelay - 4).toFloat())
                    val rp = (writePos[v] - delaySamples + maxDelay * 2) % maxDelay
                    val idx0 = rp.toInt() % maxDelay
                    val idx1 = (idx0 + 1) % maxDelay
                    val delayed = DspMath.lerp(line[idx0], line[idx1], rp - idx0)

                    // Pick position comb coloration on excitation
                    val pickOff = (delaySamples * pickPos).toInt().coerceIn(2, maxDelay - 2)
                    val pickDelayed = line[(writePos[v] - pickOff + maxDelay) % maxDelay]
                    val combExc = exc - pickDelayed * 0.22f * struct

                    val lpAlpha = 0.15f + bright * 0.72f
                    lpState[v] += (delayed - lpState[v]) * lpAlpha
                    val feedbackGain = (0.945f + damp * 0.052f).coerceIn(0.85f, 0.997f)
                    val nextSample = DspMath.sanitize(combExc + lpState[v] * feedbackGain)
                    line[writePos[v]] = nextSample
                    writePos[v] = (writePos[v] + 1) % maxDelay
                    nextSample
                } else {
                    // 4-Band Modal Resonator Bank
                    val resBase = (0.91f + damp * 0.072f).coerceIn(0.75f, 0.982f)
                    var sum = 0f
                    for (m in 0..3) {
                        val mf = (freq * modalRatios[m] * (1f + m * struct * 0.08f)).coerceIn(30f, 16_000f)
                        modalBank[v][m].process(exc * (1f / (m + 1f)), mf, resBase - m * 0.01f * (1f - bright))
                        sum += modalBank[v][m].bp * (1f - m * 0.15f)
                    }
                    sum * 0.7f
                }

                val oL = sample * gL
                val oR = sample * gR
                outL[i] += oL
                outR[i] += oR
                val a = abs(sample)
                if (a > voicePeak) voicePeak = a
                if (a > maxPeak) maxPeak = a
            }

            if (voicePeak > 1e-4f || hasExcite || burstRemaining[v] > 0) {
                voiceActiveFrames[v] = (voiceActiveFrames[v] - DspMath.BLOCK_SIZE).coerceAtLeast(DspMath.BLOCK_SIZE * 4)
            } else {
                voiceActiveFrames[v] = (voiceActiveFrames[v] - DspMath.BLOCK_SIZE).coerceAtLeast(0)
            }
        }

        for (i in 0 until DspMath.BLOCK_SIZE) {
            outL[i] = DspMath.softClip5V(outL[i])
            outR[i] = DspMath.softClip5V(outR[i])
        }
        lastLed = lastLed * 0.7f + maxPeak.coerceIn(0f, 1f) * 0.3f
    }

    override fun buildTelemetry() = ModuleTelemetry(ledLevel = lastLed)
}

class WtVcoDsp(instanceId: String) : DspModule(instanceId, ModuleType.WT_VCO) {
    companion object {
        const val NUM_BANKS = 9 // 8 procedural + 1 custom WAV
        const val NUM_FRAMES = 16
        const val TABLE_SIZE = 256

        private val BANKS: Array<Array<FloatArray>> by lazy { buildProceduralBanks() }

        private fun buildProceduralBanks(): Array<Array<FloatArray>> {
            return Array(8) { bank ->
                Array(NUM_FRAMES) { frame ->
                    val morph = frame.toFloat() / (NUM_FRAMES - 1)
                    FloatArray(TABLE_SIZE) { s ->
                        val ph = s.toFloat() / TABLE_SIZE
                        val th = ph * DspMath.TWO_PI
                        val v = when (bank) {
                            0 -> { // HARMONIC additive sweep
                                var sum = 0f
                                val maxH = 1 + (morph * 14f).roundToInt()
                                for (h in 1..maxH) sum += sin(th * h) / h
                                sum * 0.65f
                            }
                            1 -> { // FORMANT vocal sweep
                                val f = 2f + morph * 9f
                                sin(th) * 0.55f + sin(th * f) * 0.45f * (0.5f + 0.5f * cos(th))
                            }
                            2 -> { // ACID saw-to-squelch
                                val saw = 2f * ph - 1f
                                val res = sin(th * (2f + morph * 12f)) * (1f - ph)
                                DspMath.lerp(saw, res, morph * 0.75f)
                            }
                            3 -> { // METAL FM bell
                                sin(th + sin(th * (1.414f + morph * 3.5f)) * (0.5f + morph * 4f))
                            }
                            4 -> { // ORGAN drawbar morph
                                sin(th) * 0.5f + sin(th * 2f) * (0.4f * morph) + sin(th * 3f) * 0.3f + sin(th * 4f) * morph * 0.35f
                            }
                            5 -> { // FOLD wavefolder
                                sin(sin(th) * (1f + morph * 4.5f))
                            }
                            6 -> { // PWM variable duty
                                val pw = 0.08f + morph * 0.84f
                                if (ph < pw) 0.9f else -0.9f
                            }
                            else -> { // CHOIR lush detuned octaves
                                (sin(th) + 0.6f * sin(th * 2f + morph * 2f) + 0.4f * sin(th * 3f - morph * 3f)) * 0.55f
                            }
                        }
                        v.coerceIn(-1f, 1f)
                    }
                }
            }
        }
    }

    private val customBank = Array(NUM_FRAMES) { BANKS[0][it].copyOf() }
    private val phases = FloatArray(MAX_POLY_CHANNELS)
    private val subPhases = FloatArray(MAX_POLY_CHANNELS)
    private val previewFrame = FloatArray(64)

    fun loadCustomWavetable(wave: WavCodec.StereoWave) {
        val total = wave.left.size.coerceAtLeast(TABLE_SIZE)
        for (f in 0 until NUM_FRAMES) {
            val start = (f * (total - TABLE_SIZE).coerceAtLeast(0)) / (NUM_FRAMES - 1).coerceAtLeast(1)
            for (s in 0 until TABLE_SIZE) {
                val idx = (start + s).coerceIn(0, wave.left.lastIndex)
                customBank[f][s] = (wave.left[idx] / 5f).coerceIn(-1f, 1f)
            }
        }
    }

    override fun process(ctx: DspContext) {
        val bankIdx = p(0).roundToInt().coerceIn(0, NUM_BANKS - 1)
        val basePos = p(1)
        val coarse = p(2)
        val fine = p(3)
        val baseFold = p(4)
        val subLvl = p(5)

        val chCount = maxInputPolyChannels(0)
        outputPolyChannels[0] = chCount
        outputPolyChannels[1] = chCount

        val bankTables = if (bankIdx < 8) BANKS[bankIdx] else customBank
        val semiOff = coarse / 12f + fine / 1200f
        val hasPitch = inputConnected[0]
        val hasPos = inputConnected[1]
        val hasFold = inputConnected[2]
        val hasFm = inputConnected[3]

        var lastPos01 = basePos
        for (v in 0 until chCount) {
            val pitchArr = if (v < inputPolyChannels[0]) inputPolyBuffers[0][v] else inputPolyBuffers[0][0]
            val outArr = outputPolyBuffers[0][v]
            val subArr = outputPolyBuffers[1][v]
            var lastCv = Float.NaN
            var cachedFreq = 261.62558f

            for (i in 0 until DspMath.BLOCK_SIZE) {
                val fm = if (hasFm) inputPolyBuffers[3][0][i] * 0.25f else 0f
                val cv = (if (hasPitch) pitchArr[i] else 0f) + semiOff + fm
                if (cv != lastCv) {
                    lastCv = cv
                    cachedFreq = DspMath.cvToFreq(cv).coerceIn(8f, 18_000f)
                }
                val freq = cachedFreq

                phases[v] += freq / DspMath.SAMPLE_RATE
                if (phases[v] >= 1f) phases[v] -= 1f
                subPhases[v] += (freq * 0.5f) / DspMath.SAMPLE_RATE
                if (subPhases[v] >= 1f) subPhases[v] -= 1f

                val pos01 = (basePos + if (hasPos) inputPolyBuffers[1][0][i] * 0.2f else 0f).coerceIn(0f, 1f)
                if (v == 0 && i == 0) lastPos01 = pos01

                val fFloat = pos01 * (NUM_FRAMES - 1)
                val f0 = fFloat.toInt().coerceIn(0, NUM_FRAMES - 1)
                val f1 = (f0 + 1).coerceAtMost(NUM_FRAMES - 1)
                val fFrac = fFloat - f0

                val sFloat = phases[v] * TABLE_SIZE
                val s0 = sFloat.toInt() % TABLE_SIZE
                val s1 = (s0 + 1) % TABLE_SIZE
                val sFrac = sFloat - s0

                val a = DspMath.lerp(bankTables[f0][s0], bankTables[f0][s1], sFrac)
                val b = DspMath.lerp(bankTables[f1][s0], bankTables[f1][s1], sFrac)
                var sample = DspMath.lerp(a, b, fFrac)

                val foldAmt = (baseFold + if (hasFold) abs(inputPolyBuffers[2][0][i]) * 0.2f else 0f).coerceIn(0f, 1.5f)
                if (foldAmt > 0.01f) {
                    sample = sin(sample * (1f + foldAmt * 3.8f))
                }

                val subVal = if (subPhases[v] < 0.5f) 1f else -1f
                outArr[i] = (sample + subVal * subLvl * 0.45f) * 4.2f
                subArr[i] = subVal * 5f
            }
        }

        // Update 64-pt OLED wavetable cross-section preview
        val pf = (lastPos01 * (NUM_FRAMES - 1)).roundToInt().coerceIn(0, NUM_FRAMES - 1)
        val table = bankTables[pf]
        for (k in 0..63) {
            previewFrame[k] = table[k * 4]
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(wavetablePreview = previewFrame.copyOf())
}

class MathsDsp(instanceId: String) : DspModule(instanceId, ModuleType.MATHS) {
    private var val1 = 0f
    private var val4 = 0f
    private var rising1 = false
    private var rising4 = false
    private var prevTrig1 = false
    private var prevTrig4 = false
    private var eocPulse = 0
    private var eorPulse = 0

    override fun onUiCommand(command: String, arg: String) {
        when (command) {
            "trig1" -> rising1 = true
            "trig4" -> rising4 = true
        }
    }

    override fun process(ctx: DspContext) {
        val rise1 = p(0).coerceAtLeast(0.001f)
        val fall1 = p(1).coerceAtLeast(0.002f)
        val curve1 = p(2)
        val cycle1 = p(3) >= 0.5f
        val att2 = p(4)
        val att3 = p(5)
        val rise4 = p(6).coerceAtLeast(0.001f)
        val fall4 = p(7).coerceAtLeast(0.002f)
        val curve4 = p(8)
        val cycle4 = p(9) >= 0.5f

        val in1 = inBuf(0); val tr1 = inBuf(1)
        val in2 = inBuf(2); val in3 = inBuf(3)
        val in4 = inBuf(4); val tr4 = inBuf(5)

        val oCh1 = outBuf(0); val oCh4 = outBuf(1)
        val oSum = outBuf(2); val oInv = outBuf(3)
        val oOr = outBuf(4); val oAnd = outBuf(5)
        val oEoc = outBuf(6); val oEor = outBuf(7)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            // Channel 1 Function Generator / Slew
            if (inputConnected[1]) {
                val t = tr1[i] > 1.5f
                if (t && !prevTrig1) rising1 = true
                prevTrig1 = t
            }
            if (cycle1 && !rising1 && val1 <= 0.002f) rising1 = true

            if (inputConnected[0]) {
                val target = (in1[i] / 5f).coerceIn(-1f, 1f)
                val step = if (target > val1) 1f / (rise1 * DspMath.SAMPLE_RATE) else 1f / (fall1 * DspMath.SAMPLE_RATE)
                val1 += (target - val1) * (step * (1f + curve1 * 2f)).coerceIn(0.0001f, 1f)
            } else {
                if (rising1) {
                    val1 += 1f / (rise1 * DspMath.SAMPLE_RATE)
                    if (val1 >= 1f) { val1 = 1f; rising1 = false; eorPulse = 192 }
                } else if (val1 > 0f) {
                    val1 -= 1f / (fall1 * DspMath.SAMPLE_RATE)
                    if (val1 <= 0f) { val1 = 0f; eocPulse = 192 }
                }
            }

            // Channel 4 Function Generator / Slew
            if (inputConnected[5]) {
                val t = tr4[i] > 1.5f
                if (t && !prevTrig4) rising4 = true
                prevTrig4 = t
            }
            if (cycle4 && !rising4 && val4 <= 0.002f) rising4 = true

            if (inputConnected[4]) {
                val target = (in4[i] / 5f).coerceIn(-1f, 1f)
                val step = if (target > val4) 1f / (rise4 * DspMath.SAMPLE_RATE) else 1f / (fall4 * DspMath.SAMPLE_RATE)
                val4 += (target - val4) * (step * (1f + curve4 * 2f)).coerceIn(0.0001f, 1f)
            } else {
                if (rising4) {
                    val4 += 1f / (rise4 * DspMath.SAMPLE_RATE)
                    if (val4 >= 1f) { val4 = 1f; rising4 = false; eocPulse = 192 }
                } else if (val4 > 0f) {
                    val4 -= 1f / (fall4 * DspMath.SAMPLE_RATE)
                    if (val4 <= 0f) { val4 = 0f; eorPulse = 192 }
                }
            }

            val v1 = shapeCurve(val1, curve1) * 5f
            val v4 = shapeCurve(val4, curve4) * 5f
            val v2 = if (inputConnected[2]) in2[i] * att2 else att2 * 5f
            val v3 = if (inputConnected[3]) in3[i] * att3 else att3 * 5f

            val sum = (v1 + v2 + v3 + v4).coerceIn(-10f, 10f)
            oCh1[i] = v1
            oCh4[i] = v4
            oSum[i] = sum
            oInv[i] = -sum
            oOr[i] = max(v1, v4)
            oAnd[i] = min(v1, v4)
            oEoc[i] = if (eocPulse > 0) { eocPulse--; 5f } else 0f
            oEor[i] = if (eorPulse > 0) { eorPulse--; 5f } else 0f
        }
    }

    private fun shapeCurve(v01: Float, curve: Float): Float {
        val x = v01.coerceIn(0f, 1f)
        return when {
            curve > 0.55f -> DspMath.lerp(x, x * x, (curve - 0.5f) * 2f)
            curve < 0.45f -> DspMath.lerp(sqrt(x), x, curve * 2f)
            else -> x
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(ledLevel = max(abs(val1), abs(val4)))
}

class EqCompDsp(instanceId: String) : DspModule(instanceId, ModuleType.EQ_COMP) {
    private val lowL = BiquadFilter(); private val lowR = BiquadFilter()
    private val lMidL = BiquadFilter(); private val lMidR = BiquadFilter()
    private val hMidL = BiquadFilter(); private val hMidR = BiquadFilter()
    private val highL = BiquadFilter(); private val highR = BiquadFilter()

    private var prevLow = Float.NaN; private var prevLM = Float.NaN
    private var prevHM = Float.NaN; private var prevHigh = Float.NaN

    private var env = 0f
    @Volatile private var currentGrDb = 0f
    private val monoL = FloatArray(DspMath.BLOCK_SIZE)
    private val monoR = FloatArray(DspMath.BLOCK_SIZE)
    private val scMono = FloatArray(DspMath.BLOCK_SIZE)

    override fun process(ctx: DspContext) {
        val lowDb = p(0); val lmDb = p(1); val hmDb = p(2); val highDb = p(3)
        val threshDb = p(4)
        val ratio = p(5).coerceAtLeast(1f)
        val attSec = p(6).coerceAtLeast(0.001f)
        val relSec = p(7).coerceAtLeast(0.01f)
        val makeup = 10f.pow(p(8) / 20f)

        if (lowDb != prevLow) { lowL.setLowShelf(90f, lowDb); lowR.setLowShelf(90f, lowDb); prevLow = lowDb }
        if (lmDb != prevLM) { lMidL.setPeaking(360f, 0.8f, lmDb); lMidR.setPeaking(360f, 0.8f, lmDb); prevLM = lmDb }
        if (hmDb != prevHM) { hMidL.setPeaking(2400f, 0.85f, hmDb); hMidR.setPeaking(2400f, 0.85f, hmDb); prevHM = hmDb }
        if (highDb != prevHigh) { highL.setHighShelf(8500f, highDb); highR.setHighShelf(8500f, highDb); prevHigh = highDb }

        foldPolyToMonoInto(0, monoL)
        if (inputConnected[1]) foldPolyToMonoInto(1, monoR) else System.arraycopy(monoL, 0, monoR, 0, DspMath.BLOCK_SIZE)
        val hasSc = inputConnected[2]
        if (hasSc) foldPolyToMonoInto(2, scMono)

        val outL = outBuf(0); val outR = outBuf(1)
        outputPolyChannels[0] = 1; outputPolyChannels[1] = 1

        val attCoef = exp(-1.0 / (attSec * DspMath.SAMPLE_RATE)).toFloat()
        val relCoef = exp(-1.0 / (relSec * DspMath.SAMPLE_RATE)).toFloat()
        val threshLin = 10f.pow(threshDb / 20f)
        val invLn10 = 1f / ln(10f)
        val slope = 1f - 1f / ratio
        var grMax = 0f

        for (i in 0 until DspMath.BLOCK_SIZE) {
            val eqL = highL.process(hMidL.process(lMidL.process(lowL.process(monoL[i]))))
            val eqR = highR.process(hMidR.process(lMidR.process(lowR.process(monoR[i]))))

            val keyNorm = if (hasSc) abs(scMono[i]) * 0.2f else max(abs(eqL), abs(eqR)) * 0.2f
            val coef = if (keyNorm > env) attCoef else relCoef
            env = keyNorm + (env - keyNorm) * coef

            val compGain: Float
            if (env <= threshLin) {
                compGain = makeup
            } else {
                val envDb = 20f * ln(env.coerceAtLeast(1e-5f)) * invLn10
                val grDb = (envDb - threshDb).coerceAtLeast(0f) * slope
                if (grDb > grMax) grMax = grDb
                compGain = 10f.pow(-grDb / 20f) * makeup
            }

            outL[i] = DspMath.softClip5V(eqL * compGain)
            outR[i] = DspMath.softClip5V(eqR * compGain)
        }
        currentGrDb = currentGrDb * 0.65f + grMax * 0.35f
    }

    override fun buildTelemetry() = ModuleTelemetry(
        gainReductionDb = currentGrDb,
        ledLevel = (currentGrDb / 18f).coerceIn(0f, 1f)
    )
}
