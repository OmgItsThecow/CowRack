package com.cowrack.dsp

import com.cowrack.model.ModuleType
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

class VcfDsp(instanceId: String) : DspModule(instanceId, ModuleType.VCF) {
    private val svf = ZdfSvf()

    override fun process(ctx: DspContext) {
        val cutoff = p(0)
        val res = p(1)
        val cvAmt = p(2)
        val drive = p(3)

        val audioIn = inBuf(0)
        val cutCv = inBuf(1)
        val resCv = inBuf(2)
        val hasCut = inputConnected[1]
        val hasRes = inputConnected[2]

        val oLp = outBuf(0); val oBp = outBuf(1); val oHp = outBuf(2); val oNotch = outBuf(3)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            val fc = (cutoff * 2f.pow((if (hasCut) cutCv[i] * cvAmt else 0f).coerceIn(-5f, 5f))).coerceIn(20f, 19_000f)
            val rq = (res + if (hasRes) resCv[i] / 6f else 0f).coerceIn(0f, 0.975f)
            val driven = tanh((DspMath.sanitize(audioIn[i]) / 5f) * drive) * 5f
            svf.process(driven, fc, rq)
            oLp[i] = svf.lp
            oBp[i] = svf.bp
            oHp[i] = svf.hp
            oNotch[i] = svf.notch
        }
    }
}

class VcaDsp(instanceId: String) : DspModule(instanceId, ModuleType.VCA) {
    override fun process(ctx: DspContext) {
        val l1 = p(0); val b1 = p(1)
        val l2 = p(2); val b2 = p(3)
        val curve = p(4)

        val in1 = inBuf(0); val cv1 = inBuf(1)
        val in2 = inBuf(2); val cv2 = inBuf(3)
        val out1 = outBuf(0); val out2 = outBuf(1); val mix = outBuf(2)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            val g1Lin = (b1 + if (inputConnected[1]) (cv1[i] / 5f).coerceIn(0f, 1.5f) else 1f).coerceIn(0f, 1.5f)
            val g1Exp = g1Lin * g1Lin
            val g1 = DspMath.lerp(g1Lin, g1Exp, curve) * l1

            val g2Lin = (b2 + if (inputConnected[3]) (cv2[i] / 5f).coerceIn(0f, 1.5f) else 1f).coerceIn(0f, 1.5f)
            val g2Exp = g2Lin * g2Lin
            val g2 = DspMath.lerp(g2Lin, g2Exp, curve) * l2

            val o1 = DspMath.sanitize(in1[i]) * g1
            val o2 = DspMath.sanitize(in2[i]) * g2
            out1[i] = o1
            out2[i] = o2
            mix[i] = o1 + o2
        }
    }
}

class EnvDsp(instanceId: String) : DspModule(instanceId, ModuleType.ENV) {
    private var env = 0f
    private var stage = 0 // 0=idle, 1=att, 2=dec, 3=sus, 4=rel
    private var prevGate = false
    private var prevTrig = false
    private var eocFrames = 0

    override fun process(ctx: DspContext) {
        val att = p(0).coerceAtLeast(0.001f)
        val dec = p(1).coerceAtLeast(0.005f)
        val sus = p(2).coerceIn(0f, 1f)
        val rel = p(3).coerceAtLeast(0.005f)
        val expDecay = p(4) >= 0.5f
        val cycle = p(5) >= 0.5f

        val gateIn = inBuf(0); val trigIn = inBuf(1)
        val hasGate = inputConnected[0]; val hasTrig = inputConnected[1]
        val oEnv = outBuf(0); val oInv = outBuf(1); val oEoc = outBuf(2)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            val gHigh = hasGate && gateIn[i] > 1.5f
            if (hasGate) {
                if (gHigh && !prevGate) stage = 1
                else if (!gHigh && prevGate && stage != 0 && !cycle) stage = 4
                prevGate = gHigh
            }
            if (hasTrig) {
                val tHigh = trigIn[i] > 1.5f
                if (tHigh && !prevTrig) stage = 1
                prevTrig = tHigh
            }
            if (cycle && stage == 0) stage = 1

            when (stage) {
                1 -> {
                    env += 1f / (att * DspMath.SAMPLE_RATE)
                    if (env >= 1f) { env = 1f; stage = 2 }
                }
                2 -> {
                    if (expDecay) {
                        val coef = kotlin.math.exp(-4.6 / (dec * DspMath.SAMPLE_RATE)).toFloat()
                        env = sus + (env - sus) * coef
                        if (abs(env - sus) < 0.002f) {
                            env = sus
                            stage = if (cycle || !gHigh) 4 else 3
                        }
                    } else {
                        env -= (1f - sus) / (dec * DspMath.SAMPLE_RATE)
                        if (env <= sus) {
                            env = sus
                            stage = if (cycle || !gHigh) 4 else 3
                        }
                    }
                }
                3 -> {
                    env = sus
                    if (!gHigh) stage = 4
                }
                4 -> {
                    if (expDecay) {
                        val coef = kotlin.math.exp(-4.6 / (rel * DspMath.SAMPLE_RATE)).toFloat()
                        env *= coef
                    } else {
                        env -= 1f / (rel * DspMath.SAMPLE_RATE)
                    }
                    if (env <= 0.001f) {
                        env = 0f
                        stage = if (cycle) 1 else 0
                        eocFrames = 240
                    }
                }
            }

            val v = env * 5f
            oEnv[i] = v
            oInv[i] = 5f - v
            oEoc[i] = if (eocFrames > 0) { eocFrames--; 5f } else 0f
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(ledLevel = env)
}

class LfoDsp(instanceId: String) : DspModule(instanceId, ModuleType.LFO) {
    private var phase = 0f
    private var prevSync = false
    private var shSample = 0f
    private val rng = XorShift32(0x1F0 xor instanceId.hashCode())

    override fun process(ctx: DspContext) {
        val baseRate = p(0)
        val depth = p(1)
        val bipolar = p(2) >= 0.5f

        val rateCv = inBuf(0); val syncIn = inBuf(1)
        val oSin = outBuf(0); val oTri = outBuf(1); val oSaw = outBuf(2); val oSqr = outBuf(3); val oSh = outBuf(4)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            if (inputConnected[1]) {
                val s = syncIn[i] > 1.5f
                if (s && !prevSync) phase = 0f
                prevSync = s
            }
            val freq = (baseRate * if (inputConnected[0]) 2f.pow(rateCv[i].coerceIn(-3f, 4f)) else 1f).coerceIn(0.01f, 80f)
            val prevP = phase
            phase += freq / DspMath.SAMPLE_RATE
            if (phase >= 1f) {
                phase -= 1f
                shSample = rng.nextBipolar()
            } else if (prevP < 0.5f && phase >= 0.5f) {
                shSample = rng.nextBipolar()
            }

            val sinB = sin(phase * DspMath.TWO_PI)
            val triB = 1f - 4f * abs(phase - 0.5f)
            val sawB = 2f * phase - 1f
            val sqrB = if (phase < 0.5f) 1f else -1f

            if (bipolar) {
                oSin[i] = sinB * depth
                oTri[i] = triB * depth
                oSaw[i] = sawB * depth
                oSqr[i] = sqrB * depth
                oSh[i] = shSample * depth
            } else {
                oSin[i] = (sinB * 0.5f + 0.5f) * depth
                oTri[i] = (triB * 0.5f + 0.5f) * depth
                oSaw[i] = (sawB * 0.5f + 0.5f) * depth
                oSqr[i] = (sqrB * 0.5f + 0.5f) * depth
                oSh[i] = (shSample * 0.5f + 0.5f) * depth
            }
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(ledLevel = (sin(phase * DspMath.TWO_PI) * 0.5f + 0.5f))
}

class AttDsp(instanceId: String) : DspModule(instanceId, ModuleType.ATT) {
    override fun process(ctx: DspContext) {
        for (ch in 0..3) {
            val g = p(ch * 2)
            val off = p(ch * 2 + 1)
            val inp = inBuf(ch)
            val out = outBuf(ch)
            val conn = inputConnected[ch]
            for (i in 0 until DspMath.BLOCK_SIZE) {
                out[i] = ((if (conn) inp[i] else 0f) * g + off).coerceIn(-10f, 10f)
            }
        }
    }
}

class FlwDsp(instanceId: String) : DspModule(instanceId, ModuleType.FLW) {
    private var env = 0f

    override fun process(ctx: DspContext) {
        val sens = p(0)
        val att = p(1).coerceAtLeast(0.001f)
        val rel = p(2).coerceAtLeast(0.005f)
        val thr = p(3)

        val aCoef = kotlin.math.exp(-1.0 / (att * DspMath.SAMPLE_RATE)).toFloat()
        val rCoef = kotlin.math.exp(-1.0 / (rel * DspMath.SAMPLE_RATE)).toFloat()

        val inp = inBuf(0); val oEnv = outBuf(0); val oGate = outBuf(1)
        for (i in 0 until DspMath.BLOCK_SIZE) {
            val rect = (abs(DspMath.sanitize(inp[i])) * sens).coerceIn(0f, 5f)
            val coef = if (rect > env) aCoef else rCoef
            env = rect + (env - rect) * coef
            oEnv[i] = env
            oGate[i] = if (env >= thr) 5f else 0f
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(ledLevel = (env / 5f).coerceIn(0f, 1f))
}

class HoldDsp(instanceId: String) : DspModule(instanceId, ModuleType.HOLD) {
    private val rng = XorShift32(0x5A4D1E)
    private var held1 = 0f; private var smooth1 = 0f; private var prevT1 = false
    private var held2 = 0f; private var smooth2 = 0f; private var prevT2 = false

    override fun process(ctx: DspContext) {
        val slew = p(0).coerceAtLeast(0.0005f)
        val alpha = (1f / (slew * DspMath.SAMPLE_RATE)).coerceIn(0.001f, 1f)
        val in1 = inBuf(0); val tr1 = inBuf(1); val out1 = outBuf(0)
        val in2 = inBuf(2); val tr2 = inBuf(3); val out2 = outBuf(1)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            val t1 = inputConnected[1] && tr1[i] > 1.5f
            if (t1 && !prevT1) {
                held1 = if (inputConnected[0]) in1[i] else rng.nextBipolar() * 5f
            }
            prevT1 = t1

            val t2 = inputConnected[3] && tr2[i] > 1.5f
            if (t2 && !prevT2) {
                held2 = if (inputConnected[2]) in2[i] else rng.nextBipolar() * 5f
            }
            prevT2 = t2

            smooth1 += (held1 - smooth1) * alpha
            smooth2 += (held2 - smooth2) * alpha
            out1[i] = smooth1
            out2[i] = smooth2
        }
    }
}

class MuxDsp(instanceId: String) : DspModule(instanceId, ModuleType.MUX) {
    private var step = 0
    private var prevClk = false
    private var prevRst = false

    override fun process(ctx: DspContext) {
        val chans = p(0).roundToInt().coerceIn(2, 4)
        val manualSel = (p(1).roundToInt() - 1).coerceIn(0, chans - 1)
        val clkIn = inBuf(4); val selCv = inBuf(5); val rstIn = inBuf(6)
        val out = outBuf(0)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            if (inputConnected[6]) {
                val r = rstIn[i] > 1.5f
                if (r && !prevRst) step = 0
                prevRst = r
            }
            if (inputConnected[4]) {
                val c = clkIn[i] > 1.5f
                if (c && !prevClk) step = (step + 1) % chans
                prevClk = c
            }
            val active = when {
                inputConnected[5] -> (((selCv[i].coerceIn(0f, 5f)) / 5f) * (chans - 1)).roundToInt().coerceIn(0, chans - 1)
                inputConnected[4] -> step % chans
                else -> manualSel
            }
            out[i] = inBuf(active)[i]
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(activeStep = step)
}

class LimDsp(instanceId: String) : DspModule(instanceId, ModuleType.LIM) {
    override fun process(ctx: DspContext) {
        val ceil = p(0).coerceIn(0.4f, 5f)
        val drive = p(1)
        val hard = p(2) >= 0.5f
        val inL = inBuf(0); val inR = if (inputConnected[1]) inBuf(1) else inBuf(0)
        val oL = outBuf(0); val oR = outBuf(1)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            val l = DspMath.sanitize(inL[i]) * drive
            val r = DspMath.sanitize(inR[i]) * drive
            if (hard) {
                oL[i] = l.coerceIn(-ceil, ceil)
                oR[i] = r.coerceIn(-ceil, ceil)
            } else {
                oL[i] = ceil * tanh(l / ceil)
                oR[i] = ceil * tanh(r / ceil)
            }
        }
    }
}

class QuantDsp(instanceId: String) : DspModule(instanceId, ModuleType.QUANT) {
    @Volatile var customMask: Int = ScaleQuantizer.maskForScale(2)
    private var prevScale = -1
    private var lastOut1 = Float.NaN
    private var trigFrames = 0

    override fun syncCustomData(data: Map<String, String>) {
        super.syncCustomData(data)
        data["mask"]?.toIntOrNull()?.let { customMask = it and 0xFFF }
    }

    override fun process(ctx: DspContext) {
        val scaleIdx = p(0).roundToInt().coerceIn(0, 9)
        if (scaleIdx != prevScale && !customDataMap.containsKey("mask")) {
            customMask = ScaleQuantizer.maskForScale(scaleIdx)
            prevScale = scaleIdx
        } else if (scaleIdx != prevScale && prevScale != -1) {
            customMask = ScaleQuantizer.maskForScale(scaleIdx)
            prevScale = scaleIdx
        } else {
            prevScale = scaleIdx
        }

        val root = p(1).roundToInt().coerceIn(0, 11)
        val oct = p(2).roundToInt()

        val in1 = inBuf(0); val in2 = inBuf(1)
        val o1 = outBuf(0); val trig1 = outBuf(1); val o2 = outBuf(2)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            val q1 = ScaleQuantizer.quantizeCv(in1[i], root, customMask, oct)
            if (q1 != lastOut1) {
                lastOut1 = q1
                trigFrames = 192
            }
            o1[i] = q1
            trig1[i] = if (trigFrames > 0) { trigFrames--; 5f } else 0f
            o2[i] = if (inputConnected[1]) ScaleQuantizer.quantizeCv(in2[i], root, customMask, oct) else q1
        }
    }
}

class SolDsp(instanceId: String) : DspModule(instanceId, ModuleType.SOL) {
    @Volatile var solMask: Int = 0b111111111
    private var lastOut = Float.NaN
    private var trigFrames = 0

    override fun syncCustomData(data: Map<String, String>) {
        super.syncCustomData(data)
        data["solMask"]?.toIntOrNull()?.let { solMask = it and 0x1FF }
    }

    override fun process(ctx: DspContext) {
        val oct = p(0).roundToInt()
        val inp = inBuf(0); val out = outBuf(0); val trig = outBuf(1)
        for (i in 0 until DspMath.BLOCK_SIZE) {
            val q = ScaleQuantizer.quantizeSolfeggioCv(inp[i], solMask, oct)
            if (q != lastOut) {
                lastOut = q
                trigFrames = 192
            }
            out[i] = q
            trig[i] = if (trigFrames > 0) { trigFrames--; 5f } else 0f
        }
    }
}

class SlwDsp(instanceId: String) : DspModule(instanceId, ModuleType.SLW) {
    private var y1 = 0f
    private var y2 = 0f

    override fun process(ctx: DspContext) {
        val r1 = (1f / (p(0).coerceAtLeast(0.0005f) * DspMath.SAMPLE_RATE)).coerceIn(0.0001f, 1f)
        val f1 = (1f / (p(1).coerceAtLeast(0.0005f) * DspMath.SAMPLE_RATE)).coerceIn(0.0001f, 1f)
        val r2 = (1f / (p(2).coerceAtLeast(0.0005f) * DspMath.SAMPLE_RATE)).coerceIn(0.0001f, 1f)
        val f2 = (1f / (p(3).coerceAtLeast(0.0005f) * DspMath.SAMPLE_RATE)).coerceIn(0.0001f, 1f)

        val in1 = inBuf(0); val out1 = outBuf(0)
        val in2 = inBuf(1); val out2 = outBuf(1)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            val d1 = in1[i] - y1
            y1 += d1 * if (d1 >= 0f) r1 else f1
            out1[i] = y1

            val d2 = in2[i] - y2
            y2 += d2 * if (d2 >= 0f) r2 else f2
            out2[i] = y2
        }
    }
}

class SplDsp(instanceId: String) : DspModule(instanceId, ModuleType.SPL) {
    override fun process(ctx: DspContext) {
        val in1 = inBuf(0)
        for (o in 0..3) System.arraycopy(in1, 0, outBuf(o), 0, DspMath.BLOCK_SIZE)
        val in2 = if (inputConnected[1]) inBuf(1) else in1
        System.arraycopy(in2, 0, outBuf(4), 0, DspMath.BLOCK_SIZE)
        System.arraycopy(in2, 0, outBuf(5), 0, DspMath.BLOCK_SIZE)
    }
}

class TransDsp(instanceId: String) : DspModule(instanceId, ModuleType.TRANS) {
    override fun process(ctx: DspContext) {
        val offset = p(0) + p(1) / 12f + p(2) / 1200f
        val inp = inBuf(0); val cv = inBuf(1); val out = outBuf(0)
        val hasCv = inputConnected[1]
        for (i in 0 until DspMath.BLOCK_SIZE) {
            out[i] = inp[i] + offset + if (hasCv) cv[i] else 0f
        }
    }
}
