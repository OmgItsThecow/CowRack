package com.cowrack.dsp

import com.cowrack.model.ModuleType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

class FxBitDsp(instanceId: String) : DspModule(instanceId, ModuleType.FX_BIT) {
    private var holdCounter = 0
    private var heldL = 0f
    private var heldR = 0f
    private val scratchL = FloatArray(DspMath.BLOCK_SIZE)
    private val scratchR = FloatArray(DspMath.BLOCK_SIZE)

    override fun process(ctx: DspContext) {
        val baseBits = p(0)
        val baseDecim = p(1)
        val mix = p(2)
        val inL = if (inputPolyChannels[0] > 1) { foldPolyToMonoInto(0, scratchL); scratchL } else inBuf(0)
        val inR = when {
            !inputConnected[1] -> inL
            inputPolyChannels[1] > 1 -> { foldPolyToMonoInto(1, scratchR); scratchR }
            else -> inBuf(1)
        }
        val bitCv = inBuf(2); val rateCv = inBuf(3)
        val outL = outBuf(0); val outR = outBuf(1)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            val l = DspMath.sanitize(inL[i])
            val r = DspMath.sanitize(inR[i])
            val bits = (baseBits + if (inputConnected[2]) bitCv[i] * 2f else 0f).coerceIn(1f, 16f)
            val decim = (baseDecim + if (inputConnected[3]) rateCv[i] * 6f else 0f).roundToInt().coerceIn(1, 64)

            if (holdCounter <= 0) {
                val levels = 2f.pow(bits)
                heldL = round((l / 5f) * levels) / levels * 5f
                heldR = round((r / 5f) * levels) / levels * 5f
                holdCounter = decim
            }
            holdCounter--
            outL[i] = DspMath.lerp(l, heldL, mix)
            outR[i] = DspMath.lerp(r, heldR, mix)
        }
    }
}

class FxDistDsp(instanceId: String) : DspModule(instanceId, ModuleType.FX_DIST) {
    private val svfL = ZdfSvf()
    private val svfR = ZdfSvf()
    private val scratchL = FloatArray(DspMath.BLOCK_SIZE)
    private val scratchR = FloatArray(DspMath.BLOCK_SIZE)

    override fun process(ctx: DspContext) {
        val mode = p(0).roundToInt().coerceIn(0, 3)
        val baseDrive = p(1)
        val tone = p(2)
        val mix = p(3)
        val inL = if (inputPolyChannels[0] > 1) { foldPolyToMonoInto(0, scratchL); scratchL } else inBuf(0)
        val inR = when {
            !inputConnected[1] -> inL
            inputPolyChannels[1] > 1 -> { foldPolyToMonoInto(1, scratchR); scratchR }
            else -> inBuf(1)
        }
        val drvCv = inBuf(2)
        val outL = outBuf(0); val outR = outBuf(1)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            val l = DspMath.sanitize(inL[i])
            val r = DspMath.sanitize(inR[i])
            val drv = (baseDrive + if (inputConnected[2]) drvCv[i] * 2f else 0f).coerceIn(1f, 20f)
            val wetL = shape(l / 5f * drv, mode) * 5f
            val wetR = shape(r / 5f * drv, mode) * 5f
            svfL.process(wetL, tone, 0.1f)
            svfR.process(wetR, tone, 0.1f)
            outL[i] = DspMath.lerp(l, svfL.lp, mix)
            outR[i] = DspMath.lerp(r, svfR.lp, mix)
        }
    }

    private fun shape(x: Float, mode: Int): Float = when (mode) {
        0 -> tanh(x)
        1 -> x.coerceIn(-0.85f, 0.85f)
        2 -> sin(x * 1.6f)
        else -> abs(tanh(x)) * 1.4f - 0.5f
    }
}

class FxDly1Dsp(instanceId: String) : DspModule(instanceId, ModuleType.FX_DLY1) {
    private val maxSamples = 96_000 // 2 seconds stereo
    private val bufL = FloatArray(maxSamples)
    private val bufR = FloatArray(maxSamples)
    private var writePos = 0
    private val dampL = ZdfSvf()
    private val dampR = ZdfSvf()
    private var prevClk = false
    private var samplesSinceClk = 24000f
    private var syncedMs = -1f
    private val scratchL = FloatArray(DspMath.BLOCK_SIZE)
    private val scratchR = FloatArray(DspMath.BLOCK_SIZE)
    private val nativeState5 = FloatArray(5)

    override fun process(ctx: DspContext) {
        val baseTimeL = p(0)
        val baseTimeR = p(1)
        val baseFb = p(2)
        val pingPong = p(3)
        val dampHz = p(4)
        val mix = p(5)

        val inL = if (inputPolyChannels[0] > 1) { foldPolyToMonoInto(0, scratchL); scratchL } else inBuf(0)
        val inR = when {
            !inputConnected[1] -> inL
            inputPolyChannels[1] > 1 -> { foldPolyToMonoInto(1, scratchR); scratchR }
            else -> inBuf(1)
        }
        val timeCv = inBuf(2); val fbCv = inBuf(3); val clkIn = inBuf(4)
        val outL = outBuf(0); val outR = outBuf(1)

        if (!inputConnected[4]) {
            syncedMs = -1f
        } else {
            for (i in 0 until DspMath.BLOCK_SIZE) {
                samplesSinceClk += 1f
                val c = clkIn[i] > 1.5f
                if (c && !prevClk && samplesSinceClk in 600f..90_000f) {
                    syncedMs = (samplesSinceClk / DspMath.SAMPLE_RATE) * 1000f
                    samplesSinceClk = 0f
                }
                prevClk = c
            }
        }

        if (NativeAudioBridge.stereoDelayBlock(
                inL, inR, timeCv, inputConnected[2], fbCv, inputConnected[3],
                outL, outR, bufL, bufR, nativeState5,
                baseTimeL, baseTimeR, baseFb, pingPong, dampHz, mix, syncedMs,
                DspMath.SAMPLE_RATE, DspMath.BLOCK_SIZE
            )
        ) {
            writePos = nativeState5[0].toInt()
            return
        }

        for (i in 0 until DspMath.BLOCK_SIZE) {

            val cvMs = if (inputConnected[2]) timeCv[i] * 60f else 0f
            val tL = ((if (syncedMs > 0f) syncedMs else baseTimeL) + cvMs).coerceIn(5f, 1950f)
            val tR = ((if (syncedMs > 0f) syncedMs * 0.75f else baseTimeR) + cvMs).coerceIn(5f, 1950f)
            val fb = (baseFb + if (inputConnected[3]) fbCv[i] * 0.1f else 0f).coerceIn(0f, 0.95f)

            val dSamplesL = (tL * 48f).coerceIn(1f, (maxSamples - 2).toFloat())
            val dSamplesR = (tR * 48f).coerceIn(1f, (maxSamples - 2).toFloat())

            val tapL = readFrac(bufL, writePos - dSamplesL)
            val tapR = readFrac(bufR, writePos - dSamplesR)

            dampL.process(tapL, dampHz, 0.1f)
            dampR.process(tapR, dampHz, 0.1f)
            val fL = dampL.lp
            val fR = dampR.lp

            val iL = DspMath.sanitize(inL[i])
            val iR = DspMath.sanitize(inR[i])
            val fbL = DspMath.lerp(fL, fR, pingPong) * fb
            val fbR = DspMath.lerp(fR, fL, pingPong) * fb

            bufL[writePos] = DspMath.softClip5V(iL + fbL)
            bufR[writePos] = DspMath.softClip5V(iR + fbR)
            writePos = (writePos + 1) % maxSamples

            outL[i] = DspMath.lerp(iL, fL, mix)
            outR[i] = DspMath.lerp(iR, fR, mix)
        }
    }

    private fun readFrac(buf: FloatArray, pos: Float): Float {
        var p = pos
        while (p < 0f) p += maxSamples
        val idx0 = p.toInt() % maxSamples
        val idx1 = (idx0 + 1) % maxSamples
        val frac = p - idx0
        return DspMath.lerp(buf[idx0], buf[idx1], frac)
    }
}

class FxGrainDsp(instanceId: String) : DspModule(instanceId, ModuleType.FX_GRAIN) {
    private val bufSize = 48_000 * 2
    private val ringL = FloatArray(bufSize)
    private val ringR = FloatArray(bufSize)
    private var writePos = 0
    private val rng = XorShift32(0x68A19)

    private val numGrains = 6
    private val gActive = BooleanArray(numGrains)
    private val gPos = FloatArray(numGrains)
    private val gAge = FloatArray(numGrains)
    private val gDur = FloatArray(numGrains) { 4800f }
    private val gRate = FloatArray(numGrains) { 1f }
    private val gPan = FloatArray(numGrains) { 0.5f }
    private var spawnCounter = 0
    private val scratchL = FloatArray(DspMath.BLOCK_SIZE)
    private val scratchR = FloatArray(DspMath.BLOCK_SIZE)

    override fun process(ctx: DspContext) {
        val sizeSec = p(0).coerceIn(0.015f, 0.5f)
        val density = p(1).coerceIn(0.05f, 1f)
        val pitchSemi = p(2)
        val scatter = p(3)
        val frozen = p(4) >= 0.5f || (inputConnected[4] && inBuf(4)[0] > 1.5f)
        val mix = p(5)

        val inL = if (inputPolyChannels[0] > 1) { foldPolyToMonoInto(0, scratchL); scratchL } else inBuf(0)
        val inR = when {
            !inputConnected[1] -> inL
            inputPolyChannels[1] > 1 -> { foldPolyToMonoInto(1, scratchR); scratchR }
            else -> inBuf(1)
        }
        val pitchCv = inBuf(2); val posCv = inBuf(3)
        val outL = outBuf(0); val outR = outBuf(1)

        val grainSamples = (sizeSec * DspMath.SAMPLE_RATE).coerceIn(512f, 24_000f)
        val spawnInterval = (grainSamples / (1f + density * 4.5f)).toInt().coerceAtLeast(180)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            val iL = DspMath.sanitize(inL[i])
            val iR = DspMath.sanitize(inR[i])
            if (!frozen) {
                ringL[writePos] = iL
                ringR[writePos] = iR
                writePos = (writePos + 1) % bufSize
            }

            if (--spawnCounter <= 0) {
                spawnCounter = spawnInterval
                for (g in 0 until numGrains) {
                    if (!gActive[g]) {
                        gActive[g] = true
                        gAge[g] = 0f
                        gDur[g] = grainSamples
                        val cvOff = if (inputConnected[3]) abs(posCv[i]) * 8000f else 0f
                        val jitter = rng.nextFloat01() * scatter * 22_000f + cvOff
                        gPos[g] = (writePos - jitter - grainSamples + bufSize * 2) % bufSize
                        val pSemi = pitchSemi + if (inputConnected[2]) pitchCv[i] * 12f else 0f
                        gRate[g] = 2f.pow(pSemi / 12f).coerceIn(0.25f, 4f)
                        gPan[g] = (0.5f + rng.nextBipolar() * 0.45f * scatter).coerceIn(0.05f, 0.95f)
                        break
                    }
                }
            }

            var wetL = 0f
            var wetR = 0f
            for (g in 0 until numGrains) {
                if (!gActive[g]) continue
                val t = gAge[g] / gDur[g]
                if (t >= 1f) {
                    gActive[g] = false
                    continue
                }
                val env = 0.5f * (1f - cos(DspMath.TWO_PI * t))
                val idx0 = (gPos[g].toInt() % bufSize + bufSize) % bufSize
                val idx1 = (idx0 + 1) % bufSize
                val frac = gPos[g] - gPos[g].toInt()
                val sL = DspMath.lerp(ringL[idx0], ringL[idx1], frac) * env
                val sR = DspMath.lerp(ringR[idx0], ringR[idx1], frac) * env
                wetL += sL * (1f - gPan[g]) * 1.3f
                wetR += sR * gPan[g] * 1.3f
                gPos[g] = (gPos[g] + gRate[g]) % bufSize
                gAge[g] += 1f
            }

            outL[i] = DspMath.lerp(iL, DspMath.softClip5V(wetL), mix)
            outR[i] = DspMath.lerp(iR, DspMath.softClip5V(wetR), mix)
        }
    }
}

class FxPhaseDsp(instanceId: String) : DspModule(instanceId, ModuleType.FX_PHASE) {
    private val zL = FloatArray(6)
    private val zR = FloatArray(6)
    private var fbL = 0f
    private var fbR = 0f
    private var lfoPhase = 0f
    private val scratchL = FloatArray(DspMath.BLOCK_SIZE)
    private val scratchR = FloatArray(DspMath.BLOCK_SIZE)

    override fun process(ctx: DspContext) {
        val rate = p(0)
        val depth = p(1)
        val center = p(2)
        val fb = p(3).coerceIn(-0.88f, 0.88f)
        val mix = p(4)

        val inL = if (inputPolyChannels[0] > 1) { foldPolyToMonoInto(0, scratchL); scratchL } else inBuf(0)
        val inR = when {
            !inputConnected[1] -> inL
            inputPolyChannels[1] > 1 -> { foldPolyToMonoInto(1, scratchR); scratchR }
            else -> inBuf(1)
        }
        val freqCv = inBuf(2)
        val outL = outBuf(0); val outR = outBuf(1)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            lfoPhase += rate / DspMath.SAMPLE_RATE
            if (lfoPhase >= 1f) lfoPhase -= 1f
            val cvMod = if (inputConnected[2]) freqCv[i] * 400f else 0f
            val fL = (center * (1f + depth * 0.8f * sin(lfoPhase * DspMath.TWO_PI)) + cvMod).coerceIn(60f, 8000f)
            val fR = (center * (1f + depth * 0.8f * sin((lfoPhase + 0.25f) * DspMath.TWO_PI)) + cvMod).coerceIn(60f, 8000f)

            val wL = (DspMath.PI_F * fL / DspMath.SAMPLE_RATE).coerceIn(0.005f, 0.9f)
            val aL = (1f - wL) / (1f + wL)
            val wR = (DspMath.PI_F * fR / DspMath.SAMPLE_RATE).coerceIn(0.005f, 0.9f)
            val aR = (1f - wR) / (1f + wR)

            val iL = DspMath.sanitize(inL[i])
            val iR = DspMath.sanitize(inR[i])
            var xL = DspMath.softClip5V(iL + fbL * fb)
            var xR = DspMath.softClip5V(iR + fbR * fb)

            for (s in 0..5) {
                val yL = -aL * xL + zL[s]
                zL[s] = xL + aL * yL
                xL = yL

                val yR = -aR * xR + zR[s]
                zR[s] = xR + aR * yR
                xR = yR
            }
            fbL = xL; fbR = xR
            outL[i] = DspMath.lerp(iL, (iL + xL) * 0.65f, mix)
            outR[i] = DspMath.lerp(iR, (iR + xR) * 0.65f, mix)
        }
    }
}

class FxRvb1Dsp(instanceId: String) : DspModule(instanceId, ModuleType.FX_RVB1) {
    // Freeverb-inspired 4 stereo parallel combs + 2 series all-passes scaled to 48 kHz
    // Flat contiguous buffers allow zero-copy native C++ processing via NativeAudioBridge.freeverbBlock.
    private val combLensL = intArrayOf(1213, 1291, 1399, 1487)
    private val combLensR = intArrayOf(1237, 1319, 1423, 1511)
    private val combOffL = intArrayOf(0, 1213, 2504, 3903)
    private val combOffR = intArrayOf(5390, 6627, 7946, 9369)
    private val combBuf = FloatArray(9369 + 1511)
    private val combPos = IntArray(8)
    private val combFilt = FloatArray(8)

    private val apLensL = intArrayOf(607, 241)
    private val apLensR = intArrayOf(630, 264)
    private val apOffL = intArrayOf(0, 607)
    private val apOffR = intArrayOf(848, 1478)
    private val apBuf = FloatArray(1478 + 264)
    private val apPos = IntArray(4)

    private val scratchL = FloatArray(DspMath.BLOCK_SIZE)
    private val scratchR = FloatArray(DspMath.BLOCK_SIZE)

    override fun process(ctx: DspContext) {
        val baseSize = p(0)
        val damp = p(1)
        val width = p(2)
        val mix = p(3)

        val inL = if (inputPolyChannels[0] > 1) { foldPolyToMonoInto(0, scratchL); scratchL } else inBuf(0)
        val inR = when {
            !inputConnected[1] -> inL
            inputPolyChannels[1] > 1 -> { foldPolyToMonoInto(1, scratchR); scratchR }
            else -> inBuf(1)
        }
        val sizeCv = inBuf(2)
        val outL = outBuf(0); val outR = outBuf(1)

        if (NativeAudioBridge.freeverbBlock(
                inL, inR, sizeCv, inputConnected[2], outL, outR,
                combBuf, combPos, combFilt, apBuf, apPos,
                baseSize, damp, width, mix, DspMath.BLOCK_SIZE
            )
        ) {
            return
        }

        val oneMinusDamp = 1f - damp
        val wet1 = width * 0.5f + 0.5f
        val wet2 = (1f - width) * 0.5f
        for (i in 0 until DspMath.BLOCK_SIZE) {
            val fb = (baseSize + if (inputConnected[2]) sizeCv[i] * 0.08f else 0f).coerceIn(0.1f, 0.96f)
            val iL = DspMath.sanitize(inL[i])
            val iR = DspMath.sanitize(inR[i])
            val monoIn = (iL + iR) * 0.35f

            var sumL = 0f; var sumR = 0f
            for (c in 0..3) {
                var pL = combPos[c]
                val oL = combOffL[c]
                val outCL = combBuf[oL + pL]
                val fL = outCL * oneMinusDamp + combFilt[c] * damp
                combFilt[c] = fL
                combBuf[oL + pL] = DspMath.sanitize(monoIn + fL * fb)
                if (++pL >= combLensL[c]) pL = 0
                combPos[c] = pL
                sumL += outCL

                var pR = combPos[c + 4]
                val oR = combOffR[c]
                val outCR = combBuf[oR + pR]
                val fR = outCR * oneMinusDamp + combFilt[c + 4] * damp
                combFilt[c + 4] = fR
                combBuf[oR + pR] = DspMath.sanitize(monoIn + fR * fb)
                if (++pR >= combLensR[c]) pR = 0
                combPos[c + 4] = pR
                sumR += outCR
            }

            var yL = sumL; var yR = sumR
            for (a in 0..1) {
                var pL = apPos[a]
                val oL = apOffL[a]
                val bL = apBuf[oL + pL]
                val outApL = -yL + bL
                apBuf[oL + pL] = yL + bL * 0.5f
                if (++pL >= apLensL[a]) pL = 0
                apPos[a] = pL
                yL = outApL

                var pR = apPos[a + 2]
                val oR = apOffR[a]
                val bR = apBuf[oR + pR]
                val outApR = -yR + bR
                apBuf[oR + pR] = yR + bR * 0.5f
                if (++pR >= apLensR[a]) pR = 0
                apPos[a + 2] = pR
                yR = outApR
            }

            val stL = yL * wet1 + yR * wet2
            val stR = yR * wet1 + yL * wet2
            outL[i] = DspMath.lerp(iL, DspMath.softClip5V(stL), mix)
            outR[i] = DspMath.lerp(iR, DspMath.softClip5V(stR), mix)
        }
    }
}

class FxRvb2Dsp(instanceId: String) : DspModule(instanceId, ModuleType.FX_RVB2) {
    // Modulated 4-line Hadamard FDN + octave shimmer pitch-doubler
    // Flat contiguous buffers allow zero-copy native C++ processing via NativeAudioBridge.shimmerFdnBlock.
    private val lineLens = intArrayOf(1789, 2347, 3109, 3917)
    private val lineOffs = intArrayOf(0, 1789, 4136, 7245)
    private val lineBuf = FloatArray(7245 + 3917)
    private val writeIdx = IntArray(4)
    private val svfs = Array(4) { ZdfSvf() }
    private val svfState = FloatArray(8)
    private val shimmerBuf = FloatArray(4096)
    private val scalarState = FloatArray(3)
    private var shimWrite = 0
    private var shimReadA = 0f
    private var modPhase = 0f
    private val scratchL = FloatArray(DspMath.BLOCK_SIZE)
    private val scratchR = FloatArray(DspMath.BLOCK_SIZE)
    private val t = FloatArray(4)

    override fun process(ctx: DspContext) {
        val decay = p(0).coerceIn(0.15f, 0.985f)
        val baseShim = p(1)
        val modAmt = p(2)
        val dampHz = p(3)
        val mix = p(4)

        val inL = if (inputPolyChannels[0] > 1) { foldPolyToMonoInto(0, scratchL); scratchL } else inBuf(0)
        val inR = when {
            !inputConnected[1] -> inL
            inputPolyChannels[1] > 1 -> { foldPolyToMonoInto(1, scratchR); scratchR }
            else -> inBuf(1)
        }
        val shimCv = inBuf(2)
        val outL = outBuf(0); val outR = outBuf(1)

        scalarState[0] = shimWrite.toFloat()
        scalarState[1] = shimReadA
        scalarState[2] = modPhase
        if (NativeAudioBridge.shimmerFdnBlock(
                inL, inR, shimCv, inputConnected[2], outL, outR,
                lineBuf, writeIdx, svfState, shimmerBuf, scalarState,
                decay, baseShim, modAmt, dampHz, mix,
                DspMath.SAMPLE_RATE, DspMath.BLOCK_SIZE
            )
        ) {
            shimWrite = scalarState[0].toInt()
            shimReadA = scalarState[1]
            modPhase = scalarState[2]
            return
        }

        for (i in 0 until DspMath.BLOCK_SIZE) {
            modPhase += 0.65f / DspMath.SAMPLE_RATE
            if (modPhase >= 1f) modPhase -= 1f
            val lfo = DspMath.fastSin01(modPhase) * 18f * modAmt

            val iL = DspMath.sanitize(inL[i])
            val iR = DspMath.sanitize(inR[i])

            for (k in 0..3) {
                val len = lineLens[k]
                val off = lineOffs[k]
                var readPos = writeIdx[k] + 24f + lfo * (if (k % 2 == 0) 1f else -1f)
                while (readPos < 0f) readPos += len
                while (readPos >= len) readPos -= len
                val idx0 = readPos.toInt()
                val idx1 = if (idx0 + 1 >= len) 0 else idx0 + 1
                val raw = DspMath.lerp(lineBuf[off + idx0], lineBuf[off + idx1], readPos - idx0)
                svfs[k].process(raw, dampHz, 0.1f)
                t[k] = svfs[k].lp
            }

            // Shimmer octave-up dual-head crossfade read
            val tankMix = (t[0] + t[1] + t[2] + t[3]) * 0.25f
            shimmerBuf[shimWrite] = tankMix
            if (++shimWrite >= shimmerBuf.size) shimWrite = 0
            shimReadA += 2f
            if (shimReadA >= shimmerBuf.size) shimReadA -= shimmerBuf.size
            var shimReadB = shimReadA + shimmerBuf.size * 0.5f
            if (shimReadB >= shimmerBuf.size) shimReadB -= shimmerBuf.size
            val phase01 = shimReadA / shimmerBuf.size
            val wA = 0.5f * (1f - DspMath.fastSin01(phase01 + 0.25f))
            val shimSample = shimmerBuf[shimReadA.toInt()] * wA + shimmerBuf[shimReadB.toInt()] * (1f - wA)
            val effShim = (baseShim + if (inputConnected[2]) shimCv[i] * 0.15f else 0f).coerceIn(0f, 0.85f)

            // Normalized 4x4 Hadamard matrix feedback
            val fb0 = (t[0] + t[1] + t[2] + t[3]) * 0.5f * decay
            val fb1 = (t[0] - t[1] + t[2] - t[3]) * 0.5f * decay
            val fb2 = (t[0] + t[1] - t[2] - t[3]) * 0.5f * decay
            val fb3 = (t[0] - t[1] - t[2] + t[3]) * 0.5f * decay

            val shimInj = shimSample * effShim * 0.45f
            lineBuf[lineOffs[0] + writeIdx[0]] = DspMath.softClip5V(iL * 0.4f + fb0 + shimInj)
            lineBuf[lineOffs[1] + writeIdx[1]] = DspMath.softClip5V(iR * 0.4f + fb1 + shimInj)
            lineBuf[lineOffs[2] + writeIdx[2]] = DspMath.softClip5V(iL * 0.4f + fb2 - shimInj)
            lineBuf[lineOffs[3] + writeIdx[3]] = DspMath.softClip5V(iR * 0.4f + fb3 - shimInj)
            for (k in 0..3) {
                var w = writeIdx[k] + 1
                if (w >= lineLens[k]) w = 0
                writeIdx[k] = w
            }

            val wetL = (t[0] + t[2]) * 0.7f
            val wetR = (t[1] + t[3]) * 0.7f
            outL[i] = DspMath.lerp(iL, DspMath.softClip5V(wetL), mix)
            outR[i] = DspMath.lerp(iR, DspMath.softClip5V(wetR), mix)
        }
    }
}

class FxVinylDsp(instanceId: String) : DspModule(instanceId, ModuleType.FX_VINYL) {
    private val rng = XorShift32(0x71971)
    private val delaySize = 4096
    private val ringL = FloatArray(delaySize)
    private val ringR = FloatArray(delaySize)
    private var wp = 0
    private var wowPhase = 0f
    private var flutterPhase = 0f
    private var popEnv = 0f
    private val svfL = ZdfSvf()
    private val svfR = ZdfSvf()
    private val scratchL = FloatArray(DspMath.BLOCK_SIZE)
    private val scratchR = FloatArray(DspMath.BLOCK_SIZE)

    override fun process(ctx: DspContext) {
        val crackle = p(0)
        val hiss = p(1)
        val wow = p(2)
        val wear = p(3)

        val inL = if (inputPolyChannels[0] > 1) { foldPolyToMonoInto(0, scratchL); scratchL } else inBuf(0)
        val inR = when {
            !inputConnected[1] -> inL
            inputPolyChannels[1] > 1 -> { foldPolyToMonoInto(1, scratchR); scratchR }
            else -> inBuf(1)
        }
        val outL = outBuf(0); val outR = outBuf(1)

        val wearCutoff = DspMath.lerp(16_000f, 1800f, wear)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            ringL[wp] = DspMath.sanitize(inL[i])
            ringR[wp] = DspMath.sanitize(inR[i])

            wowPhase += 0.55f / DspMath.SAMPLE_RATE
            flutterPhase += 6.2f / DspMath.SAMPLE_RATE
            if (wowPhase >= 1f) wowPhase -= 1f
            if (flutterPhase >= 1f) flutterPhase -= 1f

            val delaySamples = 64f + wow * (45f * sin(wowPhase * DspMath.TWO_PI) + 12f * sin(flutterPhase * DspMath.TWO_PI))
            val rp = (wp - delaySamples + delaySize * 2) % delaySize
            val idx0 = rp.toInt() % delaySize
            val idx1 = (idx0 + 1) % delaySize
            val frac = rp - idx0
            val dL = DspMath.lerp(ringL[idx0], ringL[idx1], frac)
            val dR = DspMath.lerp(ringR[idx0], ringR[idx1], frac)
            wp = (wp + 1) % delaySize

            if (rng.nextFloat01() < crackle * 0.0014f) {
                popEnv = (0.3f + rng.nextFloat01() * 0.7f) * if (rng.nextFloat01() > 0.5f) 1f else -1f
            }
            val crk = popEnv * 1.4f
            popEnv *= 0.88f
            val h = rng.nextBipolar() * hiss * 0.35f

            svfL.process(dL + crk + h, wearCutoff, 0.15f)
            svfR.process(dR + crk * 0.7f - h, wearCutoff, 0.15f)

            outL[i] = DspMath.softClip5V(svfL.lp)
            outR[i] = DspMath.softClip5V(svfR.lp)
        }
    }
}

class AddDsp(instanceId: String) : DspModule(instanceId, ModuleType.ADD) {
    override fun process(ctx: DspContext) {
        val g = p(0)
        val chCount = maxInputPolyChannels(0, 1, 2, 3)
        outputPolyChannels[0] = chCount
        outputPolyChannels[1] = chCount
        val ch0 = inputPolyChannels[0]; val ch1 = inputPolyChannels[1]
        val ch2 = inputPolyChannels[2]; val ch3 = inputPolyChannels[3]
        for (ch in 0 until chCount) {
            val i0 = inputPolyBuffers[0][if (ch < ch0) ch else 0]
            val i1 = inputPolyBuffers[1][if (ch < ch1) ch else 0]
            val i2 = inputPolyBuffers[2][if (ch < ch2) ch else 0]
            val i3 = inputPolyBuffers[3][if (ch < ch3) ch else 0]
            val out = outputPolyBuffers[0][ch]
            val inv = outputPolyBuffers[1][ch]
            for (i in 0 until DspMath.BLOCK_SIZE) {
                val s = (i0[i] + i1[i] + i2[i] + i3[i]) * g
                out[i] = s
                inv[i] = -s
            }
        }
    }
}

class FadeDsp(instanceId: String) : DspModule(instanceId, ModuleType.FADE) {
    private val sAL = FloatArray(DspMath.BLOCK_SIZE)
    private val sAR = FloatArray(DspMath.BLOCK_SIZE)
    private val sBL = FloatArray(DspMath.BLOCK_SIZE)
    private val sBR = FloatArray(DspMath.BLOCK_SIZE)

    override fun process(ctx: DspContext) {
        val baseFade = p(0)
        val eqPow = p(1) >= 0.5f
        val aL = if (inputPolyChannels[0] > 1) { foldPolyToMonoInto(0, sAL); sAL } else inBuf(0)
        val aR = when {
            !inputConnected[1] -> aL
            inputPolyChannels[1] > 1 -> { foldPolyToMonoInto(1, sAR); sAR }
            else -> inBuf(1)
        }
        val bL = if (inputPolyChannels[2] > 1) { foldPolyToMonoInto(2, sBL); sBL } else inBuf(2)
        val bR = when {
            !inputConnected[3] -> bL
            inputPolyChannels[3] > 1 -> { foldPolyToMonoInto(3, sBR); sBR }
            else -> inBuf(3)
        }
        val cv = inBuf(4)
        val oL = outBuf(0); val oR = outBuf(1)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            val t = (baseFade + if (inputConnected[4]) cv[i] / 10f else 0f).coerceIn(0f, 1f)
            val gA: Float
            val gB: Float
            if (eqPow) {
                gA = kotlin.math.cos(t * (PI.toFloat() * 0.5f))
                gB = kotlin.math.sin(t * (PI.toFloat() * 0.5f))
            } else {
                gA = 1f - t
                gB = t
            }
            oL[i] = aL[i] * gA + bL[i] * gB
            oR[i] = aR[i] * gA + bR[i] * gB
        }
    }
}

class LabelDsp(instanceId: String) : DspModule(instanceId, ModuleType.LABEL) {
    override fun process(ctx: DspContext) {
        System.arraycopy(inBuf(0), 0, outBuf(0), 0, DspMath.BLOCK_SIZE)
    }
}

class Mix4Dsp(instanceId: String) : DspModule(instanceId, ModuleType.MIX_4) {
    val muted = BooleanArray(4)
    private val scratch = FloatArray(DspMath.BLOCK_SIZE)

    override fun onUiCommand(command: String, arg: String) {
        if (command == "toggle_mute") {
            arg.toIntOrNull()?.takeIf { it in 0..3 }?.let { muted[it] = !muted[it] }
        }
    }

    override fun process(ctx: DspContext) {
        val master = p(8)
        val outL = outBuf(0); val outR = outBuf(1)
        outL.fill(0f); outR.fill(0f)

        for (ch in 0..3) {
            if (muted[ch] || !inputConnected[ch * 2]) continue
            val lvl = p(ch * 2)
            val basePan = p(ch * 2 + 1)
            val inp = if (inputPolyChannels[ch * 2] > 1) {
                foldPolyToMonoInto(ch * 2, scratch); scratch
            } else {
                inBuf(ch * 2)
            }
            val panCv = inBuf(ch * 2 + 1)
            val hasPanCv = inputConnected[ch * 2 + 1]
            for (i in 0 until DspMath.BLOCK_SIZE) {
                val pan = (basePan + if (hasPanCv) panCv[i] / 5f else 0f).coerceIn(-1f, 1f)
                val pan01 = (pan + 1f) * 0.5f
                val s = DspMath.sanitize(inp[i]) * lvl
                outL[i] += s * kotlin.math.cos(pan01 * DspMath.PI_F * 0.5f)
                outR[i] += s * kotlin.math.sin(pan01 * DspMath.PI_F * 0.5f)
            }
        }
        for (i in 0 until DspMath.BLOCK_SIZE) {
            outL[i] = DspMath.softClip5V(outL[i] * master)
            outR[i] = DspMath.softClip5V(outR[i] * master)
        }
    }
}

class MixHexDsp(instanceId: String) : DspModule(instanceId, ModuleType.MIX_HEX) {
    val muted = BooleanArray(6)
    val soloed = BooleanArray(6)
    private val scratch = FloatArray(DspMath.BLOCK_SIZE)
    private val scratchAuxL = FloatArray(DspMath.BLOCK_SIZE)
    private val scratchAuxR = FloatArray(DspMath.BLOCK_SIZE)

    override fun onUiCommand(command: String, arg: String) {
        val ch = arg.toIntOrNull()?.takeIf { it in 0..5 } ?: return
        when (command) {
            "toggle_mute" -> muted[ch] = !muted[ch]
            "toggle_solo" -> soloed[ch] = !soloed[ch]
        }
    }

    override fun process(ctx: DspContext) {
        val master = p(18)
        val anySolo = soloed.any { it }

        val auxRetL = if (inputPolyChannels[12] > 1) { foldPolyToMonoInto(12, scratchAuxL); scratchAuxL } else inBuf(12)
        val auxRetR = if (inputPolyChannels[13] > 1) { foldPolyToMonoInto(13, scratchAuxR); scratchAuxR } else inBuf(13)
        val auxSndL = outBuf(0); val auxSndR = outBuf(1)
        val outL = outBuf(2); val outR = outBuf(3)
        auxSndL.fill(0f); auxSndR.fill(0f); outL.fill(0f); outR.fill(0f)

        for (ch in 0..5) {
            if (!inputConnected[ch * 2]) continue
            if (muted[ch] || (anySolo && !soloed[ch])) continue
            val lvl = p(ch * 3)
            val basePan = p(ch * 3 + 1)
            val auxAmt = p(ch * 3 + 2)
            val inp = if (inputPolyChannels[ch * 2] > 1) {
                foldPolyToMonoInto(ch * 2, scratch); scratch
            } else {
                inBuf(ch * 2)
            }
            val panCv = inBuf(ch * 2 + 1)
            val hasPanCv = inputConnected[ch * 2 + 1]

            for (i in 0 until DspMath.BLOCK_SIZE) {
                val pan01 = ((basePan + if (hasPanCv) panCv[i] / 5f else 0f).coerceIn(-1f, 1f) + 1f) * 0.5f
                val s = DspMath.sanitize(inp[i]) * lvl
                val gL = kotlin.math.cos(pan01 * DspMath.PI_F * 0.5f)
                val gR = kotlin.math.sin(pan01 * DspMath.PI_F * 0.5f)
                outL[i] += s * gL
                outR[i] += s * gR
                auxSndL[i] += s * gL * auxAmt
                auxSndR[i] += s * gR * auxAmt
            }
        }

        val hasAuxL = inputConnected[12]
        val hasAuxR = inputConnected[13]
        for (i in 0 until DspMath.BLOCK_SIZE) {
            val rL = if (hasAuxL) DspMath.sanitize(auxRetL[i]) else 0f
            val rR = if (hasAuxR) DspMath.sanitize(auxRetR[i]) else rL
            outL[i] = DspMath.softClip5V((outL[i] + rL) * master)
            outR[i] = DspMath.softClip5V((outR[i] + rR) * master)
        }
    }
}

class ScopeDsp(instanceId: String) : DspModule(instanceId, ModuleType.SCOPE) {
    private val traceLen = 64
    private val ring1 = FloatArray(512)
    private val ring2 = FloatArray(512)
    private var wp = 0
    private val snap1 = FloatArray(traceLen)
    private val snap2 = FloatArray(traceLen)
    private val scratch1 = FloatArray(DspMath.BLOCK_SIZE)
    private val scratch2 = FloatArray(DspMath.BLOCK_SIZE)

    override fun process(ctx: DspContext) {
        val step = p(0).roundToInt().coerceIn(1, 12)
        val gain = p(1)
        val polyCh1 = inputPolyChannels[0].coerceIn(1, MAX_POLY_CHANNELS)
        val polyCh2 = inputPolyChannels[1].coerceIn(1, MAX_POLY_CHANNELS)
        outputPolyChannels[0] = polyCh1
        outputPolyChannels[1] = polyCh2
        for (c in 0 until polyCh1) System.arraycopy(inputPolyBuffers[0][c], 0, outputPolyBuffers[0][c], 0, DspMath.BLOCK_SIZE)
        for (c in 0 until polyCh2) System.arraycopy(inputPolyBuffers[1][c], 0, outputPolyBuffers[1][c], 0, DspMath.BLOCK_SIZE)

        val ch1 = if (polyCh1 > 1) { foldPolyToMonoInto(0, scratch1); scratch1 } else inBuf(0)
        val ch2 = if (polyCh2 > 1) { foldPolyToMonoInto(1, scratch2); scratch2 } else inBuf(1)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            ring1[wp] = (ch1[i] / 5f * gain).coerceIn(-1f, 1f)
            ring2[wp] = (ch2[i] / 5f * gain).coerceIn(-1f, 1f)
            wp = (wp + 1) % ring1.size
        }

        // Find rising-edge zero-crossing trigger in recent ring window for rock-steady scope trace
        var trigStart = (wp - traceLen * step + ring1.size * 2) % ring1.size
        for (search in 0 until 200) {
            val idx = (trigStart - search + ring1.size * 2) % ring1.size
            val prev = (idx - 1 + ring1.size) % ring1.size
            if (ring1[prev] < 0f && ring1[idx] >= 0f) {
                trigStart = idx
                break
            }
        }
        for (k in 0 until traceLen) {
            val idx = (trigStart + k * step) % ring1.size
            snap1[k] = ring1[idx]
            snap2[k] = ring2[idx]
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(
        scopeCh1 = snap1.copyOf(),
        scopeCh2 = snap2.copyOf()
    )
}

class SpectrumDsp(instanceId: String) : DspModule(instanceId, ModuleType.SPECTRUM) {
    private val ringL = FloatArray(512)
    private val ringR = FloatArray(512)
    private var wp = 0
    private val fft = Fft256()
    private val numBands = 32
    private val curBands = FloatArray(numBands)
    private val tempBands = FloatArray(numBands)
    private val tempBandsR = FloatArray(numBands)
    private val waterfall = ArrayDeque<FloatArray>(24)
    private var blockCounter = 0
    private val scratchL = FloatArray(DspMath.BLOCK_SIZE)
    private val scratchR = FloatArray(DspMath.BLOCK_SIZE)

    override fun process(ctx: DspContext) {
        val mode = p(0).roundToInt().coerceIn(0, 4) // 0=MIX, 1=MONO L, 2=MONO R, 3=ST BAR, 4=ST WFL
        val gain = p(1)
        val avg = p(2).coerceIn(0f, 0.94f)
        val speed = p(3).roundToInt().coerceIn(0, 2)

        val polyCh0 = inputPolyChannels[0].coerceIn(1, MAX_POLY_CHANNELS)
        val polyCh1 = if (inputConnected[1]) inputPolyChannels[1].coerceIn(1, MAX_POLY_CHANNELS) else polyCh0
        outputPolyChannels[0] = polyCh0
        outputPolyChannels[1] = polyCh1
        for (c in 0 until polyCh0) System.arraycopy(inputPolyBuffers[0][c], 0, outputPolyBuffers[0][c], 0, DspMath.BLOCK_SIZE)
        val rSrcIdx = if (inputConnected[1]) 1 else 0
        for (c in 0 until polyCh1) System.arraycopy(inputPolyBuffers[rSrcIdx][c], 0, outputPolyBuffers[1][c], 0, DspMath.BLOCK_SIZE)

        val inL = if (polyCh0 > 1) { foldPolyToMonoInto(0, scratchL); scratchL } else inBuf(0)
        val inR = when {
            !inputConnected[1] -> inL
            inputPolyChannels[1] > 1 -> { foldPolyToMonoInto(1, scratchR); scratchR }
            else -> inBuf(1)
        }

        for (i in 0 until DspMath.BLOCK_SIZE) {
            val sL = inL[i] / 5f
            val sR = inR[i] / 5f
            ringL[wp] = if (mode == 2) sR else if (mode == 0) (sL + sR) * 0.5f else sL
            ringR[wp] = sR
            wp = (wp + 1) % ringL.size
        }

        blockCounter++
        val divisor = when (speed) { 0 -> 14; 1 -> 8; else -> 4 }
        if (blockCounter % divisor == 0) {
            fft.computeBands(ringL, wp, gain, tempBands)
            if (mode == 3 || mode == 4) {
                fft.computeBands(ringR, wp, gain, tempBandsR)
                for (b in 0 until numBands) {
                    val combined = if (b < numBands / 2) tempBands[b * 2] else tempBandsR[(b - numBands / 2) * 2]
                    curBands[b] = curBands[b] * avg + combined * (1f - avg)
                }
            } else {
                for (b in 0 until numBands) {
                    curBands[b] = curBands[b] * avg + tempBands[b] * (1f - avg)
                }
            }
            if (waterfall.size >= 18) waterfall.removeLast()
            waterfall.addFirst(curBands.copyOf())
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(
        spectrumBars = curBands.copyOf(),
        waterfallRows = waterfall.toList()
    )
}
