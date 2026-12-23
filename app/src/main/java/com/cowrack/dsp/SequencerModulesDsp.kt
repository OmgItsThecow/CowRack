package com.cowrack.dsp

import com.cowrack.model.ModuleType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

class SeqStepDsp(instanceId: String) : DspModule(instanceId, ModuleType.SEQ_STEP) {
    val notes = IntArray(8) { intArrayOf(48, 55, 51, 58, 60, 55, 53, 50)[it] }
    val gates = BooleanArray(8) { it != 5 }
    private var step = -1
    private var pendDir = 1
    private var prevClk = false
    private var prevRst = false
    private var samplesSinceClk = 12000f
    private var stepPeriod = 12000f
    private var gateElapsed = 0f
    private val rng = XorShift32(instanceId.hashCode())

    override fun syncCustomData(data: Map<String, String>) {
        super.syncCustomData(data)
        data["notes"]?.split(",")?.forEachIndexed { idx, s ->
            if (idx in 0..7) s.toIntOrNull()?.let { notes[idx] = it.coerceIn(24, 96) }
        }
        data["gates"]?.split(",")?.forEachIndexed { idx, s ->
            if (idx in 0..7) gates[idx] = s == "1"
        }
    }

    override fun process(ctx: DspContext) {
        val len = p(0).roundToInt().coerceIn(1, 8)
        val dir = p(1).roundToInt().coerceIn(0, 3)
        val gateRatio = p(2).coerceIn(0.05f, 0.98f)
        val clkIn = inBuf(0)
        val rstIn = inBuf(1)
        val cvOut = outBuf(0)
        val gateOut = outBuf(1)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            samplesSinceClk += 1f
            gateElapsed += 1f
            if (inputConnected[1]) {
                val r = rstIn[i] > 1.5f
                if (r && !prevRst) step = -1
                prevRst = r
            }
            if (inputConnected[0]) {
                val c = clkIn[i] > 1.5f
                if (c && !prevClk) {
                    if (samplesSinceClk in 400f..144_000f) stepPeriod = samplesSinceClk
                    samplesSinceClk = 0f
                    gateElapsed = 0f
                    step = if (step < 0) 0 else when (dir) {
                        0 -> (step + 1) % len
                        1 -> (step - 1 + len) % len
                        2 -> {
                            val next = step + pendDir
                            if (next >= len - 1) { pendDir = -1; (len - 1).coerceAtLeast(0) }
                            else if (next <= 0) { pendDir = 1; 0 }
                            else next
                        }
                        else -> (rng.nextFloat01() * len).toInt().coerceIn(0, len - 1)
                    }
                }
                prevClk = c
            }

            val s = step.coerceIn(0, len - 1)
            cvOut[i] = DspMath.midiToCv(notes[s])
            val gateDur = stepPeriod * gateRatio
            gateOut[i] = if (gates[s] && gateElapsed < gateDur && ctx.globalPlay) 5f else 0f
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(activeStep = step.coerceAtLeast(0))
}

class SeqDrumDsp(instanceId: String) : DspModule(instanceId, ModuleType.SEQ_DRUM) {
    val grid = Array(8) { BooleanArray(16) }
    private var step = -1
    private var prevClk = false
    private var prevRst = false
    private var trigFramesLeft = 0

    init {
        // Default musical 16-step beat pattern
        for (s in 0 until 16) {
            grid[0][s] = (s % 4 == 0)
            grid[1][s] = (s == 4 || s == 12)
            grid[2][s] = (s % 2 == 0)
            grid[3][s] = (s == 14 || s == 15)
            grid[4][s] = (s == 3 || s == 11)
        }
    }

    override fun syncCustomData(data: Map<String, String>) {
        super.syncCustomData(data)
        for (r in 0..7) {
            data["r$r"]?.let { rowStr ->
                for (c in 0 until minOf(16, rowStr.length)) {
                    grid[r][c] = rowStr[c] == '1'
                }
            }
        }
    }

    override fun process(ctx: DspContext) {
        val len = p(0).roundToInt().coerceIn(1, 16)
        val pulseFrames = (p(1) * 0.04f * DspMath.SAMPLE_RATE).roundToInt().coerceIn(64, 3000)
        val clkIn = inBuf(0)
        val rstIn = inBuf(1)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            if (inputConnected[1]) {
                val r = rstIn[i] > 1.5f
                if (r && !prevRst) step = -1
                prevRst = r
            }
            if (inputConnected[0]) {
                val c = clkIn[i] > 1.5f
                if (c && !prevClk) {
                    step = if (step < 0) 0 else (step + 1) % len
                    trigFramesLeft = pulseFrames
                }
                prevClk = c
            }
            val high = trigFramesLeft > 0
            if (trigFramesLeft > 0) trigFramesLeft--
            val s = step.coerceIn(0, len - 1)
            for (t in 0..7) {
                outBuf(t)[i] = if (high && grid[t][s]) 5f else 0f
            }
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(activeStep = step.coerceAtLeast(0))
}

class SeqChordDsp(instanceId: String) : DspModule(instanceId, ModuleType.SEQ_CHORD) {
    companion object {
        val CHORD_TYPES = listOf("MAJ", "MIN", "MAJ7", "MIN7", "DOM7", "SUS4", "DIM", "AUG")
        private val INTERVALS = arrayOf(
            intArrayOf(0, 4, 7, 12),  // MAJ
            intArrayOf(0, 3, 7, 12),  // MIN
            intArrayOf(0, 4, 7, 11),  // MAJ7
            intArrayOf(0, 3, 7, 10),  // MIN7
            intArrayOf(0, 4, 7, 10),  // DOM7
            intArrayOf(0, 5, 7, 12),  // SUS4
            intArrayOf(0, 3, 6, 9),   // DIM
            intArrayOf(0, 4, 8, 12)   // AUG
        )
    }

    val roots = intArrayOf(0, 9, 5, 7, 0, 4, 5, 7) // C, Am, F, G...
    val types = intArrayOf(0, 1, 2, 4, 3, 1, 2, 4)
    private var step = -1
    private var prevClk = false
    private var prevRst = false
    private var gateElapsed = 0f
    private var stepPeriod = 24000f
    private var sinceClk = 24000f

    override fun syncCustomData(data: Map<String, String>) {
        super.syncCustomData(data)
        data["roots"]?.split(",")?.forEachIndexed { idx, s -> if (idx in 0..7) s.toIntOrNull()?.let { roots[idx] = it.coerceIn(0, 11) } }
        data["types"]?.split(",")?.forEachIndexed { idx, s -> if (idx in 0..7) s.toIntOrNull()?.let { types[idx] = it.coerceIn(0, 7) } }
    }

    override fun process(ctx: DspContext) {
        val len = p(0).roundToInt().coerceIn(1, 8)
        val oct = p(1).roundToInt().coerceIn(1, 6)
        val gateRatio = p(2).coerceIn(0.05f, 0.99f)
        val clkIn = inBuf(0); val rstIn = inBuf(1)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            sinceClk += 1f; gateElapsed += 1f
            if (inputConnected[1]) {
                val r = rstIn[i] > 1.5f
                if (r && !prevRst) step = -1
                prevRst = r
            }
            if (inputConnected[0]) {
                val c = clkIn[i] > 1.5f
                if (c && !prevClk) {
                    if (sinceClk in 400f..192_000f) stepPeriod = sinceClk
                    sinceClk = 0f; gateElapsed = 0f
                    step = if (step < 0) 0 else (step + 1) % len
                }
                prevClk = c
            }

            val s = step.coerceIn(0, len - 1)
            val baseMidi = (oct + 1) * 12 + roots[s]
            val iv = INTERVALS[types[s].coerceIn(0, 7)]
            for (v in 0..3) {
                outBuf(v)[i] = DspMath.midiToCv(baseMidi + iv[v])
            }
            outBuf(4)[i] = if (gateElapsed < stepPeriod * gateRatio && ctx.globalPlay) 5f else 0f
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(activeStep = step.coerceAtLeast(0))
}

class SeqGridDsp(instanceId: String) : DspModule(instanceId, ModuleType.SEQ_GRID) {
    // 8x8 boolean matrix stored as 64-bit Long bitmask
    @Volatile var gridBits: Long = 0x8142241818244281uL.toLong() // X pattern default
    private var cursorX = 0
    private var cursorY = 0
    private var dirX = 1
    private var dirY = 1
    private var prevClk = false
    private var prevRst = false
    private var gateFrames = 0
    private val rng = XorShift32(0x681D)

    override fun syncCustomData(data: Map<String, String>) {
        super.syncCustomData(data)
        data["bits"]?.toLongOrNull()?.let { gridBits = it }
    }

    override fun process(ctx: DspContext) {
        val walkMode = p(0).roundToInt().coerceIn(0, 3)
        val oct = p(1).roundToInt().coerceIn(1, 6)
        val clkIn = inBuf(0); val rstIn = inBuf(1)
        val minorScale = intArrayOf(0, 2, 3, 5, 7, 8, 10, 12)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            if (inputConnected[1]) {
                val r = rstIn[i] > 1.5f
                if (r && !prevRst) { cursorX = 0; cursorY = 0 }
                prevRst = r
            }
            if (inputConnected[0]) {
                val c = clkIn[i] > 1.5f
                if (c && !prevClk) {
                    when (walkMode) {
                        0 -> { // SCAN
                            cursorX++
                            if (cursorX >= 8) { cursorX = 0; cursorY = (cursorY + 1) % 8 }
                        }
                        1 -> { // SNAKE
                            cursorX += dirX
                            if (cursorX >= 8) { cursorX = 7; dirX = -1; cursorY = (cursorY + 1) % 8 }
                            else if (cursorX < 0) { cursorX = 0; dirX = 1; cursorY = (cursorY + 1) % 8 }
                        }
                        2 -> { // BOUNCE
                            cursorX += dirX; cursorY += dirY
                            if (cursorX >= 7 || cursorX <= 0) dirX = -dirX
                            if (cursorY >= 7 || cursorY <= 0) dirY = -dirY
                            cursorX = cursorX.coerceIn(0, 7)
                            cursorY = cursorY.coerceIn(0, 7)
                        }
                        else -> { // DRUNK
                            val dx = ((rng.nextFloat01() * 3f).toInt() - 1)
                            val dy = ((rng.nextFloat01() * 3f).toInt() - 1)
                            cursorX = (cursorX + dx + 8) % 8
                            cursorY = (cursorY + dy + 8) % 8
                        }
                    }
                    val bitIdx = cursorY * 8 + cursorX
                    if (((gridBits ushr bitIdx) and 1L) != 0L) gateFrames = 4800
                }
                prevClk = c
            }

            val midi = (oct + 1) * 12 + minorScale[cursorX]
            outBuf(0)[i] = DspMath.midiToCv(midi)
            outBuf(1)[i] = (cursorY / 7f) * 5f
            outBuf(2)[i] = if (gateFrames > 0) { gateFrames--; 5f } else 0f
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(
        activeStep = cursorY * 8 + cursorX,
        customGridBits = gridBits
    )
}

class SeqRollDsp(instanceId: String) : DspModule(instanceId, ModuleType.SEQ_ROLL) {
    // 16 steps: pitch offset 0..11, -1 = rest
    val steps = intArrayOf(0, -1, 7, 10, 12, -1, 7, 3, 5, -1, 7, 10, 12, 10, 7, 3)
    private var step = -1
    private var prevClk = false
    private var prevRst = false
    private var gateElapsed = 0f
    private var sinceClk = 12000f
    private var stepPeriod = 12000f

    override fun syncCustomData(data: Map<String, String>) {
        super.syncCustomData(data)
        data["steps"]?.split(",")?.forEachIndexed { idx, s ->
            if (idx in 0..15) s.toIntOrNull()?.let { steps[idx] = it.coerceIn(-1, 15) }
        }
    }

    override fun process(ctx: DspContext) {
        val len = p(0).roundToInt().coerceIn(4, 16)
        val oct = p(1).roundToInt().coerceIn(1, 6)
        val gateRatio = p(2).coerceIn(0.05f, 0.98f)
        val clkIn = inBuf(0); val rstIn = inBuf(1)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            sinceClk += 1f; gateElapsed += 1f
            if (inputConnected[1]) {
                val r = rstIn[i] > 1.5f
                if (r && !prevRst) step = -1
                prevRst = r
            }
            if (inputConnected[0]) {
                val c = clkIn[i] > 1.5f
                if (c && !prevClk) {
                    if (sinceClk in 400f..144_000f) stepPeriod = sinceClk
                    sinceClk = 0f; gateElapsed = 0f
                    step = if (step < 0) 0 else (step + 1) % len
                }
                prevClk = c
            }

            val st = steps[step.coerceIn(0, len - 1)]
            val pitchSemi = if (st >= 0) st else 0
            val midi = (oct + 1) * 12 + pitchSemi
            outBuf(0)[i] = DspMath.midiToCv(midi)
            outBuf(1)[i] = if (st >= 0 && gateElapsed < stepPeriod * gateRatio) 5f else 0f
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(activeStep = step.coerceAtLeast(0))
}

class SeqRandDsp(instanceId: String) : DspModule(instanceId, ModuleType.SEQ_RAND) {
    private val rng = XorShift32(0x7081A9 xor instanceId.hashCode())
    private val register = FloatArray(16) { rng.nextFloat01() }
    private val gateRegister = BooleanArray(16) { it % 2 == 0 }
    private var cursor = 0
    private var prevClk = false
    private var gateFrames = 0

    override fun process(ctx: DspContext) {
        val baseLock = p(0)
        val loopLen = p(1).roundToInt().coerceIn(2, 16)
        val rangeOct = p(2)
        val density = p(3)
        val clkIn = inBuf(0); val lockCv = inBuf(1)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            if (inputConnected[0]) {
                val c = clkIn[i] > 1.5f
                if (c && !prevClk) {
                    cursor = (cursor + 1) % loopLen
                    val effLock = (baseLock + if (inputConnected[1]) lockCv[i] / 5f else 0f).coerceIn(0f, 1f)
                    if (rng.nextFloat01() > effLock) {
                        register[cursor] = rng.nextFloat01()
                        gateRegister[cursor] = rng.nextFloat01() < density
                    }
                    if (gateRegister[cursor]) gateFrames = 4000
                }
                prevClk = c
            }
            outBuf(0)[i] = (register[cursor] - 0.5f) * rangeOct
            outBuf(1)[i] = if (gateFrames > 0) { gateFrames--; 5f } else 0f
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(activeStep = cursor)
}

class SeqFishDsp(instanceId: String) : DspModule(instanceId, ModuleType.SEQ_FISH) {
    private val rng = XorShift32(0xF154 xor instanceId.hashCode())
    private val fx = FloatArray(10) { rng.nextFloat01() }
    private val fy = FloatArray(10) { 0.1f + 0.8f * (it / 9f) }
    private val fvx = FloatArray(10) { (0.12f + rng.nextFloat01() * 0.25f) * if (it % 2 == 0) 1f else -1f }
    private val fvy = FloatArray(10) { (rng.nextBipolar()) * 0.08f }
    private val flashTimers = IntArray(10)

    private var currentCv = 0f
    private var currentX = 0.5f
    private var gateFrames = 0
    private var prevClk = false
    private var uiCounter = 0

    override fun process(ctx: DspContext) {
        val count = p(0).roundToInt().coerceIn(2, 10)
        val speed = p(1)
        val oct = p(2).roundToInt().coerceIn(1, 6)
        val clockMode = p(3) >= 0.5f
        val clkIn = inBuf(0)
        val scaleNotes = intArrayOf(0, 2, 4, 7, 9, 12, 14, 16, 19, 21)

        val dt = speed / DspMath.SAMPLE_RATE
        for (i in 0 until DspMath.BLOCK_SIZE) {
            for (f in 0 until count) {
                val oldX = fx[f]
                fx[f] += fvx[f] * dt
                fy[f] += fvy[f] * dt
                if (fx[f] <= 0.05f || fx[f] >= 0.95f) {
                    fvx[f] = -fvx[f]
                    fx[f] = fx[f].coerceIn(0.05f, 0.95f)
                }
                if (fy[f] <= 0.08f || fy[f] >= 0.92f) {
                    fvy[f] = -fvy[f]
                    fy[f] = fy[f].coerceIn(0.08f, 0.92f)
                }
                if (!clockMode && ((oldX < 0.5f && fx[f] >= 0.5f) || (oldX > 0.5f && fx[f] <= 0.5f))) {
                    val midi = (oct + 1) * 12 + scaleNotes[f % scaleNotes.size]
                    currentCv = DspMath.midiToCv(midi)
                    currentX = fx[f] * 5f
                    gateFrames = 5500
                    flashTimers[f] = 12000
                }
                if (flashTimers[f] > 0) flashTimers[f]--
            }

            if (clockMode && inputConnected[0]) {
                val c = clkIn[i] > 1.5f
                if (c && !prevClk) {
                    // Trigger fish closest to center scanner beam x=0.5
                    var best = 0; var bestD = 9f
                    for (f in 0 until count) {
                        val d = abs(fx[f] - 0.5f)
                        if (d < bestD) { bestD = d; best = f }
                    }
                    val midi = (oct + 1) * 12 + scaleNotes[best % scaleNotes.size]
                    currentCv = DspMath.midiToCv(midi)
                    currentX = fx[best] * 5f
                    gateFrames = 5000
                    flashTimers[best] = 12000
                }
                prevClk = c
            }

            outBuf(0)[i] = currentCv
            outBuf(1)[i] = if (gateFrames > 0) { gateFrames--; 5f } else 0f
            outBuf(2)[i] = currentX
        }
        uiCounter++
    }

    override fun buildTelemetry(): ModuleTelemetry {
        val count = p(0).roundToInt().coerceIn(2, 10)
        val list = List(count) { f ->
            AquariumFishVisual(
                x = fx[f],
                y = fy[f],
                hueIndex = f % 6,
                flashing = flashTimers[f] > 0
            )
        }
        return ModuleTelemetry(fishList = list)
    }
}

class SeqLottoDsp(instanceId: String) : DspModule(instanceId, ModuleType.SEQ_LOTTO) {
    private val rng = XorShift32(0x10770 xor instanceId.hashCode())
    private val angles = FloatArray(16) { it * 0.4f }
    private val radii = FloatArray(16) { 0.2f + (it % 4) * 0.16f }
    private var wheelAngle = 0f
    private var prevClk = false
    private var activeBall = 0
    private var currentCv = 0f
    private var bounceCv = 2.5f
    private var gateFrames = 0

    override fun process(ctx: DspContext) {
        val spin = p(0)
        val balls = p(1).roundToInt().coerceIn(4, 16)
        val oct = p(2).roundToInt().coerceIn(1, 6)
        val clkIn = inBuf(0)
        val scale = intArrayOf(0, 2, 3, 5, 7, 10, 12, 14, 15, 17, 19, 22, 24, 26, 27, 29)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            wheelAngle += (spin * 1.4f) / DspMath.SAMPLE_RATE
            for (b in 0 until balls) {
                angles[b] += (spin * (1.2f + (b % 5) * 0.35f)) / DspMath.SAMPLE_RATE
            }
            if (inputConnected[0]) {
                val c = clkIn[i] > 1.5f
                if (c && !prevClk) {
                    activeBall = (rng.nextFloat01() * balls).toInt().coerceIn(0, balls - 1)
                    val midi = (oct + 1) * 12 + scale[activeBall]
                    currentCv = DspMath.midiToCv(midi)
                    bounceCv = radii[activeBall] * 5f
                    gateFrames = 4500
                }
                prevClk = c
            }
            outBuf(0)[i] = currentCv
            outBuf(1)[i] = if (gateFrames > 0) { gateFrames--; 5f } else 0f
            outBuf(2)[i] = bounceCv
        }
    }

    override fun buildTelemetry(): ModuleTelemetry {
        val balls = p(1).roundToInt().coerceIn(4, 16)
        val list = List(balls) { b ->
            val a = angles[b] + wheelAngle
            val r = radii[b]
            LottoBallVisual(
                x = 0.5f + cos(a) * r * 0.78f,
                y = 0.5f + sin(a) * r * 0.78f,
                number = b + 1,
                active = b == activeBall
            )
        }
        return ModuleTelemetry(activeStep = activeBall, lottoBalls = list)
    }
}

class SeqTechDsp(instanceId: String) : DspModule(instanceId, ModuleType.SEQ_TECH) {
    // Classic 16-step TB-303 acid line
    val notes = intArrayOf(0, 0, 12, 0, 3, 0, 7, 10, 0, 0, 12, 7, 5, 3, 0, 10)
    val octaves = intArrayOf(0, 0, 1, 0, 0, -1, 0, 0, 0, 1, 1, 0, 0, 0, -1, 0)
    val gates = BooleanArray(16) { it != 5 && it != 13 }
    val accents = BooleanArray(16) { it == 0 || it == 6 || it == 10 || it == 14 }
    val slides = BooleanArray(16) { it == 2 || it == 7 || it == 11 }
    val velocities = FloatArray(16) { 1f }
    private var hasVelocities = false

    private var step = -1
    private var prevClk = false
    private var prevRst = false
    private var curCv = -1f
    private var gateElapsed = 0f
    private var sinceClk = 12000f
    private var stepPeriod = 12000f

    override fun syncCustomData(data: Map<String, String>) {
        super.syncCustomData(data)
        data["notes"]?.split(",")?.forEachIndexed { i, s -> if (i in 0..15) s.toIntOrNull()?.let { notes[i] = it.coerceIn(0, 12) } }
        data["oct"]?.split(",")?.forEachIndexed { i, s -> if (i in 0..15) s.toIntOrNull()?.let { octaves[i] = it.coerceIn(-1, 1) } }
        data["gates"]?.let { s -> for (i in 0 until minOf(16, s.length)) gates[i] = s[i] == '1' }
        data["accents"]?.let { s -> for (i in 0 until minOf(16, s.length)) accents[i] = s[i] == '1' }
        data["slides"]?.let { s -> for (i in 0 until minOf(16, s.length)) slides[i] = s[i] == '1' }
        val velRaw = data["vel"]
        if (velRaw != null) {
            hasVelocities = true
            velRaw.split(",").forEachIndexed { i, s ->
                if (i in 0..15) s.toFloatOrNull()?.let { velocities[i] = it.coerceIn(0f, 1f) }
            }
        } else {
            hasVelocities = false
            velocities.fill(1f)
        }
    }

    override fun process(ctx: DspContext) {
        val len = p(0).roundToInt().coerceIn(1, 16)
        val slideSec = p(1).coerceIn(0.004f, 0.35f)
        val baseOct = p(2).roundToInt().coerceIn(1, 5)
        val gateRatio = p(3).coerceIn(0.1f, 0.92f)
        val clkIn = inBuf(0); val rstIn = inBuf(1)

        val slideAlpha = 1f / (slideSec * DspMath.SAMPLE_RATE)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            sinceClk += 1f; gateElapsed += 1f
            if (inputConnected[1]) {
                val r = rstIn[i] > 1.5f
                if (r && !prevRst) step = -1
                prevRst = r
            }
            if (inputConnected[0]) {
                val c = clkIn[i] > 1.5f
                if (c && !prevClk) {
                    if (sinceClk in 400f..144_000f) stepPeriod = sinceClk
                    sinceClk = 0f; gateElapsed = 0f
                    step = if (step < 0) 0 else (step + 1) % len
                }
                prevClk = c
            }

            val s = step.coerceIn(0, len - 1)
            val midi = (baseOct + 1 + octaves[s]) * 12 + notes[s]
            val targetCv = DspMath.midiToCv(midi)
            if (slides[s]) {
                curCv += (targetCv - curCv) * slideAlpha
            } else {
                curCv = targetCv
            }

            val gateDur = if (slides[s]) stepPeriod * 1.02f else stepPeriod * gateRatio
            outBuf(0)[i] = curCv
            outBuf(1)[i] = if (gates[s] && gateElapsed < gateDur && ctx.globalPlay) 5f else 0f
            outBuf(2)[i] = if (gates[s]) {
                if (hasVelocities) velocities[s] * 5f
                else if (accents[s]) 5f else 0f
            } else 0f
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(activeStep = step.coerceAtLeast(0))
}

class SeqTweakDsp(instanceId: String) : DspModule(instanceId, ModuleType.SEQ_TWEAK) {
    val lanes = Array(4) { lane ->
        FloatArray(16) { step ->
            0.5f + 0.42f * sin((step + lane * 3) * 0.45f)
        }
    }
    private val smoothed = FloatArray(4)
    private var step = 0
    private var prevClk = false
    private var prevRst = false

    override fun syncCustomData(data: Map<String, String>) {
        super.syncCustomData(data)
        for (l in 0..3) {
            data["l$l"]?.split(",")?.forEachIndexed { idx, s ->
                if (idx in 0..15) s.toFloatOrNull()?.let { lanes[l][idx] = it.coerceIn(0f, 1f) }
            }
        }
    }

    override fun process(ctx: DspContext) {
        val len = p(0).roundToInt().coerceIn(1, 16)
        val smoothSec = p(1).coerceAtLeast(0.001f)
        val alpha = (1f / (smoothSec * DspMath.SAMPLE_RATE)).coerceIn(0.0005f, 1f)
        val clkIn = inBuf(0); val rstIn = inBuf(1)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            if (inputConnected[1]) {
                val r = rstIn[i] > 1.5f
                if (r && !prevRst) step = 0
                prevRst = r
            }
            if (inputConnected[0]) {
                val c = clkIn[i] > 1.5f
                if (c && !prevClk) step = (step + 1) % len
                prevClk = c
            }
            val s = step.coerceIn(0, len - 1)
            for (l in 0..3) {
                val target = lanes[l][s] * 5f
                smoothed[l] += (target - smoothed[l]) * alpha
                outBuf(l)[i] = smoothed[l]
            }
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(activeStep = step)
}
