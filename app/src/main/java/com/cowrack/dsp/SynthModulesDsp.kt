package com.cowrack.dsp

import com.cowrack.model.ModuleType
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

class SupersawDsp(instanceId: String) : DspModule(instanceId, ModuleType.SUPERSAW) {
    private val phases = Array(MAX_POLY_CHANNELS) { FloatArray(9) { it * 0.111f } }
    private val detuneTable = floatArrayOf(0f, -0.042f, 0.042f, -0.088f, 0.088f, -0.135f, 0.135f, -0.19f, 0.19f)
    private val envs = FloatArray(MAX_POLY_CHANNELS)
    private val envBufScratch = FloatArray(DspMath.BLOCK_SIZE)
    private val stages = IntArray(MAX_POLY_CHANNELS)
    private val prevGates = BooleanArray(MAX_POLY_CHANNELS)

    override fun process(ctx: DspContext) {
        val waves = p(0).roundToInt().coerceIn(1, 9)
        val detune = p(1)
        val baseAtt = p(2)
        val baseDec = p(3)
        val baseSus = p(4)
        val baseRel = p(5)
        val gain = p(6)

        val chCount = maxInputPolyChannels(0, 1)
        outputPolyChannels[0] = 1
        outputPolyChannels[1] = 1

        val outL = outBuf(0)
        val outR = outBuf(1)
        val hasGate = inputConnected[1]
        val hasPitch = inputConnected[0]

        if (chCount == 1) {
            val gateIn = inBuf(1)
            val attCv = inBuf(2); val decCv = inBuf(3); val susCv = inBuf(4); val relCv = inBuf(5)
            for (i in 0 until DspMath.BLOCK_SIZE) {
                envBufScratch[i] = stepEnv(0, hasGate, gateIn[i], baseAtt, baseDec, baseSus, baseRel, attCv[i], decCv[i], susCv[i], relCv[i])
            }
            if (!NativeAudioBridge.supersawBlock(
                    outL, outR, inBuf(0), hasPitch, envBufScratch,
                    phases[0], detuneTable, waves, detune, gain, DspMath.SAMPLE_RATE, DspMath.BLOCK_SIZE
                )
            ) {
                renderKotlinVoice(0, inBuf(0), hasPitch, envBufScratch, waves, detune, gain, 1f, outL, outR, overwrite = true)
            }
            return
        }

        outL.fill(0f)
        outR.fill(0f)
        val polyNorm = 1f / sqrt(chCount.toFloat())
        val attCv = inBuf(2); val decCv = inBuf(3); val susCv = inBuf(4); val relCv = inBuf(5)
        for (v in 0 until chCount) {
            val pitchArr = if (v < inputPolyChannels[0]) inputPolyBuffers[0][v] else inputPolyBuffers[0][0]
            val gateArr = if (v < inputPolyChannels[1]) inputPolyBuffers[1][v] else inputPolyBuffers[1][0]
            for (i in 0 until DspMath.BLOCK_SIZE) {
                envBufScratch[i] = stepEnv(v, hasGate, gateArr[i], baseAtt, baseDec, baseSus, baseRel, attCv[i], decCv[i], susCv[i], relCv[i])
            }
            renderKotlinVoice(v, pitchArr, hasPitch, envBufScratch, waves, detune, gain, polyNorm, outL, outR, overwrite = false)
        }
        for (i in 0 until DspMath.BLOCK_SIZE) {
            outL[i] = DspMath.softClip5V(outL[i])
            outR[i] = DspMath.softClip5V(outR[i])
        }
    }

    private fun stepEnv(
        v: Int, hasGate: Boolean, gateVal: Float,
        baseAtt: Float, baseDec: Float, baseSus: Float, baseRel: Float,
        attCv: Float, decCv: Float, susCv: Float, relCv: Float
    ): Float {
        if (!hasGate) {
            envs[v] = 1f
            return 1f
        }
        val gHigh = gateVal > 1.5f
        if (gHigh && !prevGates[v]) stages[v] = 1
        else if (!gHigh && prevGates[v] && stages[v] != 0) stages[v] = 4
        prevGates[v] = gHigh

        val att = (baseAtt + if (inputConnected[2]) attCv * 0.3f else 0f).coerceIn(0.002f, 4f)
        val dec = (baseDec + if (inputConnected[3]) decCv * 0.4f else 0f).coerceIn(0.005f, 5f)
        val sus = (baseSus + if (inputConnected[4]) susCv * 0.2f else 0f).coerceIn(0f, 1f)
        val rel = (baseRel + if (inputConnected[5]) relCv * 0.5f else 0f).coerceIn(0.005f, 6f)

        var e = envs[v]
        when (stages[v]) {
            1 -> {
                e += 1f / (att * DspMath.SAMPLE_RATE)
                if (e >= 1f) { e = 1f; stages[v] = 2 }
            }
            2 -> {
                e -= (1f - sus) / (dec * DspMath.SAMPLE_RATE)
                if (e <= sus) { e = sus; stages[v] = 3 }
            }
            3 -> e = sus
            4 -> {
                e -= e.coerceAtLeast(0.02f) / (rel * DspMath.SAMPLE_RATE)
                if (e <= 1e-4f) { e = 0f; stages[v] = 0 }
            }
        }
        envs[v] = e
        return e
    }

    private fun renderKotlinVoice(
        v: Int, pitchArr: FloatArray, hasPitch: Boolean, envArr: FloatArray,
        waves: Int, detune: Float, gain: Float, polyScale: Float,
        outL: FloatArray, outR: FloatArray, overwrite: Boolean
    ) {
        val norm = 1f / sqrt(waves.toFloat())
        val vPhases = phases[v]
        for (i in 0 until DspMath.BLOCK_SIZE) {
            val env = envArr[i]
            if (env <= 1e-4f) {
                if (overwrite) { outL[i] = 0f; outR[i] = 0f }
                continue
            }
            val baseFreq = DspMath.cvToFreq(if (hasPitch) pitchArr[i] else -1f).coerceIn(15f, 16_000f)
            var sumL = 0f; var sumR = 0f
            for (w in 0 until waves) {
                val f = (baseFreq * (1f + detuneTable[w] * detune * 0.65f)).coerceIn(12f, 19_000f)
                val dt = f / DspMath.SAMPLE_RATE
                vPhases[w] += dt
                if (vPhases[w] >= 1f) vPhases[w] -= 1f
                val saw = PolyBlep.saw(vPhases[w], dt)
                val pan = if (w == 0) 0.5f else if (w % 2 == 1) 0.22f else 0.78f
                sumL += saw * (1f - pan) * 1.4f
                sumR += saw * pan * 1.4f
            }
            val l = sumL * norm * env * gain * 3.8f * polyScale
            val r = sumR * norm * env * gain * 3.8f * polyScale
            if (overwrite) {
                outL[i] = DspMath.softClip5V(l)
                outR[i] = DspMath.softClip5V(r)
            } else {
                outL[i] += l
                outR[i] += r
            }
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(ledLevel = envs.maxOrNull() ?: 0f)
}

class UnisonDsp(instanceId: String) : DspModule(instanceId, ModuleType.UNISON) {
    private val phases = FloatArray(16) { it * 0.0625f }
    private val detuneOffsets = FloatArray(16) { ((it - 7.5f) / 7.5f) }
    private val svfL = ZdfSvf()
    private val svfR = ZdfSvf()
    private var env = 0f
    private var stage = 0
    private var prevGate = false

    override fun process(ctx: DspContext) {
        val voiceCount = p(0).roundToInt().coerceIn(1, 16)
        val detune = p(1)
        val panSpread = p(2)
        val wave = p(3).roundToInt().coerceIn(0, 3)
        val cutoffBase = p(4)
        val resBase = p(5)
        val att = p(6).coerceAtLeast(0.002f)
        val rel = p(7).coerceAtLeast(0.005f)
        val ctrlPitch = p(8)
        val ctrlCut = p(9)
        val gain = p(10)

        val pitchIn = inBuf(0)
        val gateIn = inBuf(1)
        val ctrlIn = inBuf(2)
        val hasGate = inputConnected[1]
        val hasCtrl = inputConnected[2]
        val outL = outBuf(0)
        val outR = outBuf(1)

        val norm = 1f / sqrt(voiceCount.toFloat())

        for (i in 0 until DspMath.BLOCK_SIZE) {
            if (hasGate) {
                val g = gateIn[i] > 1.5f
                if (g && !prevGate) stage = 1
                else if (!g && prevGate && stage != 0) stage = 3
                prevGate = g
                when (stage) {
                    1 -> {
                        env += 1f / (att * DspMath.SAMPLE_RATE)
                        if (env >= 1f) { env = 1f; stage = 2 }
                    }
                    3 -> {
                        env -= env.coerceAtLeast(0.02f) / (rel * DspMath.SAMPLE_RATE)
                        if (env <= 1e-4f) { env = 0f; stage = 0 }
                    }
                }
            } else {
                env = 1f
            }

            if (env <= 1e-4f) {
                outL[i] = 0f; outR[i] = 0f
                continue
            }

            val ctrl = if (hasCtrl) ctrlIn[i] / 5f else 0f
            val basePitch = (if (inputConnected[0]) pitchIn[i] else -1f) + ctrl * ctrlPitch
            val baseFreq = DspMath.cvToFreq(basePitch).coerceIn(15f, 14_000f)

            var sumL = 0f
            var sumR = 0f
            for (v in 0 until voiceCount) {
                val f = (baseFreq * (1f + detuneOffsets[v] * detune * 0.045f)).coerceIn(12f, 19_000f)
                val dt = f / DspMath.SAMPLE_RATE
                phases[v] += dt
                if (phases[v] >= 1f) phases[v] -= 1f
                val sample = when (wave) {
                    0 -> sin(phases[v] * DspMath.TWO_PI)
                    1 -> 1f - 4f * abs(phases[v] - 0.5f)
                    2 -> PolyBlep.saw(phases[v], dt)
                    else -> PolyBlep.pulse(phases[v], 0.5f, dt)
                }
                val pan = 0.5f + detuneOffsets[v] * 0.48f * panSpread
                sumL += sample * (1f - pan) * 1.4f
                sumR += sample * pan * 1.4f
            }

            val fc = (cutoffBase * 2f.pow(ctrl * ctrlCut * 3f)).coerceIn(30f, 18_000f)
            svfL.process(sumL * norm, fc, resBase)
            svfR.process(sumR * norm, fc, resBase)

            outL[i] = DspMath.softClip5V(svfL.lp * env * gain * 3.8f)
            outR[i] = DspMath.softClip5V(svfR.lp * env * gain * 3.8f)
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(ledLevel = env)
}

class FmOpDsp(instanceId: String) : DspModule(instanceId, ModuleType.FM_OP) {
    private val carPhases = FloatArray(MAX_POLY_CHANNELS)
    private val modPhases = FloatArray(MAX_POLY_CHANNELS)
    private val prevModOut = FloatArray(MAX_POLY_CHANNELS)
    private val envs = FloatArray(MAX_POLY_CHANNELS)
    private val prevGates = BooleanArray(MAX_POLY_CHANNELS)

    override fun process(ctx: DspContext) {
        val ratio = p(0)
        val baseIndex = p(1)
        val fb = p(2)
        val decay = p(3).coerceIn(0.01f, 4f)
        val modEnvAmt = p(4)
        val level = p(5) * 4.5f

        val chCount = maxInputPolyChannels(0, 1)
        outputPolyChannels[0] = chCount

        val idxCv = inBuf(2)
        val ratioCv = inBuf(3)
        val hasGate = inputConnected[1]
        val hasPitch = inputConnected[0]
        val decayCoef = kotlin.math.exp(-1.0 / (decay * DspMath.SAMPLE_RATE)).toFloat()

        for (v in 0 until chCount) {
            val pitchIn = if (v < inputPolyChannels[0]) inputPolyBuffers[0][v] else inputPolyBuffers[0][0]
            val gateIn = if (v < inputPolyChannels[1]) inputPolyBuffers[1][v] else inputPolyBuffers[1][0]
            val out = outputPolyBuffers[0][v]

            for (i in 0 until DspMath.BLOCK_SIZE) {
                if (hasGate) {
                    val g = gateIn[i] > 1.5f
                    if (g && !prevGates[v]) envs[v] = 1f
                    prevGates[v] = g
                    envs[v] *= if (g) decayCoef else (decayCoef * decayCoef).coerceAtMost(0.999f)
                } else {
                    envs[v] = 1f
                }

                val fc = DspMath.cvToFreq(if (hasPitch) pitchIn[i] else -0.5f).coerceIn(15f, 15_000f)
                val effRatio = (ratio + if (inputConnected[3]) ratioCv[i] * 0.5f else 0f).coerceIn(0.125f, 16f)
                val fm = fc * effRatio

                modPhases[v] += fm / DspMath.SAMPLE_RATE
                if (modPhases[v] >= 1f) modPhases[v] -= 1f
                carPhases[v] += fc / DspMath.SAMPLE_RATE
                if (carPhases[v] >= 1f) carPhases[v] -= 1f

                val modOut = sin(modPhases[v] * DspMath.TWO_PI + prevModOut[v] * fb)
                prevModOut[v] = modOut
                val idx = (baseIndex + if (inputConnected[2]) idxCv[i] * 1.2f else 0f).coerceAtLeast(0f) *
                    (1f - modEnvAmt + modEnvAmt * envs[v])
                val carOut = sin(carPhases[v] * DspMath.TWO_PI + modOut * idx)

                out[i] = DspMath.softClip5V(carOut * envs[v] * level)
            }
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(ledLevel = envs.maxOrNull() ?: 0f)
}
