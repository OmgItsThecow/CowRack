package com.cowrack.dsp

import com.cowrack.model.ModuleType
import kotlin.math.roundToInt

class ClockDsp(instanceId: String) : DspModule(instanceId, ModuleType.CLOCK) {
    companion object {
        private val MULT_FACTORS = floatArrayOf(0.125f, 0.25f, 0.5f, 1f, 2f, 3f, 4f, 6f, 8f)
    }

    private val phases = FloatArray(6)
    private var prevRunIn = false
    private var prevSynchIn = false
    private var prevExtClk = false
    private var extSamplesSince = 12000f
    private var extBpm = 120f
    private var rstPulseFrames = 0
    @Volatile var localPulseLed = 0f

    override fun onUiCommand(command: String, arg: String) {
        when (command) {
            "synch" -> syncAll()
            "toggle_run" -> setParam("run", if (p(1) >= 0.5f) 0f else 1f)
        }
    }

    private fun syncAll() {
        phases.fill(0f)
        rstPulseFrames = 240
    }

    override fun process(ctx: DspContext) {
        val bpmKnob = p(0)
        var running = p(1) >= 0.5f && ctx.globalPlay
        val swing = p(2).coerceIn(0f, 0.7f)

        val extClkBuf = inBuf(0)
        val synchBuf = inBuf(1)
        val runBuf = inBuf(2)
        val hasExt = inputConnected[0]
        val hasSynch = inputConnected[1]
        val hasRun = inputConnected[2]

        val outClks = Array(6) { outBuf(it) }
        val outRst = outBuf(6)

        if (ctx.globalSyncPulse) syncAll()

        var led = 0f
        for (i in 0 until DspMath.BLOCK_SIZE) {
            if (hasRun) {
                val r = runBuf[i] > 1.5f
                if (r && !prevRunIn) setParam("run", if (p(1) >= 0.5f) 0f else 1f)
                prevRunIn = r
                running = p(1) >= 0.5f && ctx.globalPlay
            }
            if (hasSynch) {
                val s = synchBuf[i] > 1.5f
                if (s && !prevSynchIn) syncAll()
                prevSynchIn = s
            }
            if (hasExt) {
                extSamplesSince += 1f
                val e = extClkBuf[i] > 1.5f
                if (e && !prevExtClk) {
                    if (extSamplesSince > 1500f && extSamplesSince < 120_000f) {
                        extBpm = (60f * DspMath.SAMPLE_RATE / extSamplesSince).coerceIn(30f, 300f)
                    }
                    extSamplesSince = 0f
                }
                prevExtClk = e
            }

            outRst[i] = if (rstPulseFrames > 0) { rstPulseFrames--; 5f } else 0f

            if (!running) {
                for (c in 0..5) outClks[c][i] = 0f
                continue
            }

            val effBpm = if (hasExt) extBpm else bpmKnob
            val beatsPerSec = effBpm / 60f

            for (c in 0..5) {
                val multIdx = p(3 + c).roundToInt().coerceIn(0, MULT_FACTORS.lastIndex)
                val mult = MULT_FACTORS[multIdx]
                val freq = beatsPerSec * mult
                val prevP = phases[c]
                phases[c] += freq / DspMath.SAMPLE_RATE
                if (phases[c] >= 1f) {
                    phases[c] -= 1f
                    if (c == 0) ctx.midiOutSink?.sendClockPulse()
                }
                val duty = 0.25f + swing * 0.25f * if (((phases[c] * 2f).toInt()) % 2 == 1) 1f else 0f
                val high = phases[c] < duty
                outClks[c][i] = if (high) 5f else 0f
                if (c == 0 && high) led = 1f
            }
        }
        localPulseLed = localPulseLed * 0.7f + led * 0.3f
    }

    override fun buildTelemetry() = ModuleTelemetry(ledLevel = localPulseLed)
}

class BinaryDsp(instanceId: String) : DspModule(instanceId, ModuleType.BINARY) {
    private var counter = 0
    private var prevClk = false
    private var prevRst = false
    private val trigFrames = IntArray(6)

    override fun process(ctx: DspContext) {
        val clkIn = inBuf(0)
        val rstIn = inBuf(1)
        val hasClk = inputConnected[0]
        val hasRst = inputConnected[1]
        val gateMode = p(0) >= 0.5f

        for (i in 0 until DspMath.BLOCK_SIZE) {
            if (hasRst) {
                val r = rstIn[i] > 1.5f
                if (r && !prevRst) counter = 0
                prevRst = r
            }
            if (hasClk) {
                val c = clkIn[i] > 1.5f
                if (c && !prevClk) {
                    val old = counter
                    counter = (counter + 1) and 0x3F
                    for (b in 0..5) {
                        val mask = 1 shl b
                        if ((counter and mask) != 0 && (old and mask) == 0) {
                            trigFrames[b] = 240
                        }
                    }
                }
                prevClk = c
            }
            for (b in 0..5) {
                val high = if (gateMode) {
                    (counter and (1 shl b)) != 0
                } else {
                    if (trigFrames[b] > 0) { trigFrames[b]--; true } else false
                }
                outBuf(b)[i] = if (high) 5f else 0f
            }
        }
    }
}

class ChanceDsp(instanceId: String) : DspModule(instanceId, ModuleType.CHANCE) {
    private val rng = XorShift32(0xC4A1CE xor instanceId.hashCode())
    private val prevIn = BooleanArray(4)
    private val chosenA = BooleanArray(4) { true }

    override fun process(ctx: DspContext) {
        for (ch in 0..3) {
            val inIdx = ch * 2
            val cvIdx = ch * 2 + 1
            val outAIdx = ch * 2
            val outBIdx = ch * 2 + 1
            val sigIn = inBuf(inIdx)
            val cvIn = inBuf(cvIdx)
            val outA = outBuf(outAIdx)
            val outB = outBuf(outBIdx)
            val baseProb = p(ch)

            for (i in 0 until DspMath.BLOCK_SIZE) {
                val high = sigIn[i] > 1.5f
                if (high && !prevIn[ch]) {
                    val pB = (baseProb + if (inputConnected[cvIdx]) cvIn[i] / 10f else 0f).coerceIn(0f, 1f)
                    chosenA[ch] = rng.nextFloat01() >= pB
                }
                prevIn[ch] = high
                outA[i] = if (high && chosenA[ch]) 5f else 0f
                outB[i] = if (high && !chosenA[ch]) 5f else 0f
            }
        }
    }
}

class LogicDsp(instanceId: String) : DspModule(instanceId, ModuleType.LOGIC) {
    override fun process(ctx: DspContext) {
        // Bank A: inputs 0,1,2 -> outputs 0(AND),1(OR),2(XOR)
        // Bank B: inputs 3,4,5 -> outputs 3(AND),4(OR),5(XOR)
        // NOT1: input 6 -> output 6; NOT2: input 7 -> output 7
        for (bank in 0..1) {
            val base = bank * 3
            val anyConn = inputConnected[base] || inputConnected[base + 1] || inputConnected[base + 2]
            val in0 = inBuf(base); val in1 = inBuf(base + 1); val in2 = inBuf(base + 2)
            val oAnd = outBuf(base); val oOr = outBuf(base + 1); val oXor = outBuf(base + 2)
            for (i in 0 until DspMath.BLOCK_SIZE) {
                if (!anyConn) {
                    oAnd[i] = 0f; oOr[i] = 0f; oXor[i] = 0f
                    continue
                }
                var allHigh = true
                var highCount = 0
                for (k in 0..2) {
                    if (inputConnected[base + k]) {
                        val h = (if (k == 0) in0[i] else if (k == 1) in1[i] else in2[i]) > 1.5f
                        if (h) highCount++ else allHigh = false
                    }
                }
                oAnd[i] = if (allHigh) 5f else 0f
                oOr[i] = if (highCount > 0) 5f else 0f
                oXor[i] = if (highCount == 1) 5f else 0f
            }
        }

        for (n in 0..1) {
            val inp = inBuf(6 + n)
            val outp = outBuf(6 + n)
            val conn = inputConnected[6 + n]
            for (i in 0 until DspMath.BLOCK_SIZE) {
                outp[i] = if (conn && inp[i] <= 1.5f) 5f else 0f
            }
        }
    }
}

class EuclidDsp(instanceId: String) : DspModule(instanceId, ModuleType.EUCLID) {
    private val stepsPos = IntArray(4)
    private var prevClk = false
    private var prevRst = false

    companion object {
        fun isHit(step: Int, steps: Int, hits: Int, rotation: Int): Boolean {
            val len = steps.coerceIn(1, 16)
            val k = hits.coerceIn(0, len)
            if (k == 0) return false
            val rot = ((rotation % len) + len) % len
            val pos = ((step - rot) % len + len) % len
            return ((pos * k) % len) < k
        }

        fun computePattern(steps: Int, hits: Int, rotation: Int): BooleanArray {
            val len = steps.coerceIn(1, 16)
            return BooleanArray(len) { step -> isHit(step, len, hits, rotation) }
        }
    }

    override fun process(ctx: DspContext) {
        val clkIn = inBuf(0)
        val rstIn = inBuf(1)
        val hasClk = inputConnected[0]
        val hasRst = inputConnected[1]

        val out0 = outBuf(0); val out1 = outBuf(1); val out2 = outBuf(2); val out3 = outBuf(3)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            if (hasRst) {
                val r = rstIn[i] > 1.5f
                if (r && !prevRst) stepsPos.fill(0)
                prevRst = r
            }
            val clkHigh = hasClk && clkIn[i] > 1.5f
            if (clkHigh && !prevClk) {
                for (ch in 0..3) {
                    val len = p(ch * 3).roundToInt().coerceIn(1, 16)
                    stepsPos[ch] = (stepsPos[ch] + 1) % len
                }
            }
            prevClk = clkHigh

            for (ch in 0..3) {
                val len = p(ch * 3).roundToInt().coerceIn(1, 16)
                val hits = p(ch * 3 + 1).roundToInt().coerceIn(0, len)
                val rot = p(ch * 3 + 2).roundToInt().coerceIn(0, 15)
                val active = clkHigh && isHit(stepsPos[ch], len, hits, rot)
                val dest = when (ch) { 0 -> out0; 1 -> out1; 2 -> out2; else -> out3 }
                dest[i] = if (active) 5f else 0f
            }
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(activeStep = stepsPos[0])
}
