package com.cowrack.dsp

import com.cowrack.model.ModuleType
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tanh

class OutDsp(instanceId: String) : DspModule(instanceId, ModuleType.OUT) {
    val masterL = FloatArray(DspMath.BLOCK_SIZE)
    val masterR = FloatArray(DspMath.BLOCK_SIZE)
    @Volatile var peakL = 0f
        private set
    @Volatile var peakR = 0f
        private set

    private val foldL = FloatArray(DspMath.BLOCK_SIZE)
    private val foldR = FloatArray(DspMath.BLOCK_SIZE)
    private val lowL = BiquadFilter()
    private val lowR = BiquadFilter()
    private val midL = BiquadFilter()
    private val midR = BiquadFilter()
    private val highL = BiquadFilter()
    private val highR = BiquadFilter()

    private var prevLow = Float.NaN
    private var prevMid = Float.NaN
    private var prevHigh = Float.NaN

    override fun process(ctx: DspContext) {
        foldPolyToMonoInto(0, foldL)
        if (inputConnected[1]) foldPolyToMonoInto(1, foldR) else System.arraycopy(foldL, 0, foldR, 0, DspMath.BLOCK_SIZE)

        val gain = 10f.pow(p(0) / 20f)
        val eqOn = p(1) >= 0.5f
        val lowDb = p(2)
        val midDb = p(3)
        val highDb = p(4)
        val softLim = p(5) >= 0.5f

        if (eqOn && (lowDb != prevLow || midDb != prevMid || highDb != prevHigh)) {
            lowL.setLowShelf(120f, lowDb)
            lowR.setLowShelf(120f, lowDb)
            midL.setPeaking(1000f, 0.85f, midDb)
            midR.setPeaking(1000f, 0.85f, midDb)
            highL.setHighShelf(5500f, highDb)
            highR.setHighShelf(5500f, highDb)
            prevLow = lowDb
            prevMid = midDb
            prevHigh = highDb
        }

        var maxL = 0f
        var maxR = 0f
        for (i in 0 until DspMath.BLOCK_SIZE) {
            var l = DspMath.sanitize(foldL[i])
            var r = DspMath.sanitize(foldR[i])
            if (eqOn) {
                l = highL.process(midL.process(lowL.process(l)))
                r = highR.process(midR.process(lowR.process(r)))
            }
            var nL = (l / 5f) * gain
            var nR = (r / 5f) * gain
            if (softLim) {
                nL = tanh(nL * 0.9f) / 0.9f
                nR = tanh(nR * 0.9f) / 0.9f
            } else {
                nL = nL.coerceIn(-1f, 1f)
                nR = nR.coerceIn(-1f, 1f)
            }
            if (ctx.muted) {
                nL = 0f; nR = 0f
            }
            masterL[i] = nL
            masterR[i] = nR
            val al = abs(nL)
            val ar = abs(nR)
            if (al > maxL) maxL = al
            if (ar > maxR) maxR = ar
        }
        peakL = peakL * 0.65f + maxL * 0.35f
        peakR = peakR * 0.65f + maxR * 0.35f
    }

    override fun buildTelemetry() = ModuleTelemetry(
        ledLevel = maxOf(peakL, peakR)
    )
}

class MidiDsp(instanceId: String) : DspModule(instanceId, ModuleType.MIDI) {
    private var lastOutGateHigh = false
    private var activeOutMidiNote = -1
    private var prevExtClocks = 0
    private var clockPulseFrames = 0

    override fun process(ctx: DspContext) {
        val state = ctx.midiState
        val inChanFilter = p(0).roundToInt() // 0 = OMNI, 1..16
        val outChan = (p(1).roundToInt() - 1).coerceIn(0, 15)
        val bendEnabled = p(2) >= 0.5f
        val bendRangeSemi = p(3)

        val channelMatches = inChanFilter == 0 || (state.lastChannel + 1) == inChanFilter
        val baseCv = DspMath.midiToCv(state.lastNote)
        val bendVolts = state.pitchBend * 5f
        val effectiveCv = if (bendEnabled) baseCv + (state.pitchBend * bendRangeSemi / 12f) else baseCv
        val gateVolts = if (channelMatches && state.gateHigh) 5f else 0f
        val velVolts = state.lastVelocity * 5f
        val modVolts = state.modWheel * 5f
        val atVolts = state.aftertouch * 5f
        val runVolts = if (state.externalRun) 5f else 0f

        val extClocks = state.externalClockPulses.get()
        if (extClocks != prevExtClocks) {
            prevExtClocks = extClocks
            clockPulseFrames = 192
        }

        val bCv = outBuf(0)
        val bGate = outBuf(1)
        val bVel = outBuf(2)
        val bBend = outBuf(3)
        val bMod = outBuf(4)
        val bAt = outBuf(5)
        val bClk = outBuf(6)
        val bRun = outBuf(7)

        for (i in 0 until DspMath.BLOCK_SIZE) {
            bCv[i] = effectiveCv
            bGate[i] = gateVolts
            bVel[i] = velVolts
            bBend[i] = bendVolts
            bMod[i] = modVolts
            bAt[i] = atVolts
            bClk[i] = if (clockPulseFrames > 0) {
                clockPulseFrames--
                5f
            } else 0f
            bRun[i] = runVolts
        }

        for (slot in 0..15) {
            val ccNum = state.mappedCcSlot[slot].coerceIn(0, 127)
            val v = state.ccValues[ccNum] * 5f
            outBuf(8 + slot).fill(v)
        }

        if (inputConnected[1]) {
            val outCvBuf = inBuf(0)
            val outGateBuf = inBuf(1)
            val outVelBuf = inBuf(2)
            for (i in 0 until DspMath.BLOCK_SIZE) {
                val gHigh = outGateBuf[i] > 1.5f
                if (gHigh && !lastOutGateHigh) {
                    val note = DspMath.cvToMidi(outCvBuf[i])
                    val vel = if (inputConnected[2]) (outVelBuf[i] / 5f * 127f).roundToInt().coerceIn(1, 127) else 100
                    activeOutMidiNote = note
                    ctx.midiOutSink?.sendNoteOn(outChan, note, vel)
                } else if (!gHigh && lastOutGateHigh && activeOutMidiNote >= 0) {
                    ctx.midiOutSink?.sendNoteOff(outChan, activeOutMidiNote)
                    activeOutMidiNote = -1
                }
                lastOutGateHigh = gHigh
            }
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(
        ledLevel = if (lastOutGateHigh) 1f else 0f
    )
}

class MidiPolyDsp(instanceId: String) : DspModule(instanceId, ModuleType.MIDI_POLY) {
    private val voiceNotes = IntArray(MAX_POLY_CHANNELS) { -1 }
    private val voiceAges = LongArray(MAX_POLY_CHANNELS)
    private val voiceVels = FloatArray(MAX_POLY_CHANNELS) { 0.8f }
    private var ageCounter = 0L
    private var rrCursor = 0
    private val activeNotesScratch = IntArray(32)
    private val activeVelsScratch = FloatArray(32)

    override fun process(ctx: DspContext) {
        val state = ctx.midiState
        val allocMode = p(1).roundToInt() // 0=ROTATE, 1=RESET, 2=LOW, 3=HIGH, 4=UNISON
        val uniDetune = p(2) / 12f
        val voiceCount = p(3).roundToInt().coerceIn(1, MAX_POLY_CHANNELS)

        // Poly cable outputs: 0=polyCv, 1=polyGate, 2=polyVel
        outputPolyChannels[0] = voiceCount
        outputPolyChannels[1] = voiceCount
        outputPolyChannels[2] = voiceCount

        val count = state.snapshotActiveNotes(activeNotesScratch, activeVelsScratch)

        if (allocMode == 4) { // UNISON
            val note = state.lastNote
            val baseCv = DspMath.midiToCv(note)
            val gate = if (state.gateHigh) 5f else 0f
            val vel = state.lastVelocity * 5f
            for (v in 0 until voiceCount) {
                val offset = (v - (voiceCount - 1) * 0.5f) * uniDetune
                val vCv = baseCv + offset
                outputPolyBuffers[0][v].fill(vCv)
                outputPolyBuffers[1][v].fill(gate)
                outputPolyBuffers[2][v].fill(vel)
                if (v < 4) {
                    outBuf(3 + v * 3).fill(vCv)
                    outBuf(3 + v * 3 + 1).fill(gate)
                    outBuf(3 + v * 3 + 2).fill(vel)
                }
            }
            return
        }

        for (v in 0 until voiceCount) {
            val vn = voiceNotes[v]
            if (vn >= 0 && !state.activeNotes[vn]) {
                voiceNotes[v] = -1
            }
        }
        for (v in voiceCount until MAX_POLY_CHANNELS) voiceNotes[v] = -1

        if (allocMode == 2 || allocMode == 3) {
            for (v in 0 until voiceCount) {
                val idx = if (allocMode == 2) v else (count - 1 - v)
                if (idx in 0 until count) {
                    voiceNotes[v] = activeNotesScratch[idx]
                    voiceVels[v] = activeVelsScratch[idx]
                } else {
                    voiceNotes[v] = -1
                }
            }
        } else {
            for (i in 0 until count) {
                val n = activeNotesScratch[i]
                var found = false
                for (v in 0 until voiceCount) {
                    if (voiceNotes[v] == n) {
                        voiceVels[v] = activeVelsScratch[i]
                        found = true
                        break
                    }
                }
                if (!found) {
                    var target = -1
                    for (step in 0 until voiceCount) {
                        val cand = if (allocMode == 0) (rrCursor + step) % voiceCount else step
                        if (voiceNotes[cand] < 0) {
                            target = cand
                            break
                        }
                    }
                    if (target < 0) {
                        var oldest = 0
                        for (v in 1 until voiceCount) if (voiceAges[v] < voiceAges[oldest]) oldest = v
                        target = oldest
                    }
                    voiceNotes[target] = n
                    voiceVels[target] = activeVelsScratch[i]
                    voiceAges[target] = ++ageCounter
                    rrCursor = (target + 1) % voiceCount
                }
            }
        }

        for (v in 0 until voiceCount) {
            val vn = voiceNotes[v]
            val cv = if (vn >= 0) DspMath.midiToCv(vn) else DspMath.midiToCv(state.lastNote)
            val gate = if (vn >= 0) 5f else 0f
            val vel = voiceVels[v] * 5f
            outputPolyBuffers[0][v].fill(cv)
            outputPolyBuffers[1][v].fill(gate)
            outputPolyBuffers[2][v].fill(vel)
            if (v < 4) {
                outBuf(3 + v * 3).fill(cv)
                outBuf(3 + v * 3 + 1).fill(gate)
                outBuf(3 + v * 3 + 2).fill(vel)
            }
        }
        for (v in voiceCount until 4) {
            outBuf(3 + v * 3).fill(DspMath.midiToCv(state.lastNote))
            outBuf(3 + v * 3 + 1).fill(0f)
            outBuf(3 + v * 3 + 2).fill(0f)
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(
        ledLevel = if (voiceNotes.any { it >= 0 }) 1f else 0f
    )
}

class KeybdDsp(instanceId: String, type: ModuleType) : DspModule(instanceId, type) {
    @Volatile private var heldSemi = 0
    @Volatile private var gateDown = false
    @Volatile private var heldVel = 0.9f
    private var smoothedCv = 0f

    override fun onUiCommand(command: String, arg: String) {
        when (command) {
            "note_down" -> {
                heldSemi = arg.toIntOrNull() ?: 0
                gateDown = true
            }
            "note_up" -> {
                if ((arg.toIntOrNull() ?: heldSemi) == heldSemi || arg.isEmpty()) {
                    gateDown = false
                }
            }
        }
    }

    override fun process(ctx: DspContext) {
        val baseOct = p(0).roundToInt()
        val qwertyMode = p(1) >= 0.5f
        val glideSec = p(2)

        var activeSemi = heldSemi
        var activeGate = gateDown
        if (qwertyMode) {
            val state = ctx.midiState
            if (type == ModuleType.KEYBD_1 && state.lastLowerIndex >= 0 && state.qwertyLowerKeys[state.lastLowerIndex]) {
                activeSemi = state.lastLowerIndex
                activeGate = true
            } else if (type == ModuleType.KEYBD_2 && state.lastUpperIndex >= 0 && state.qwertyUpperKeys[state.lastUpperIndex]) {
                activeSemi = state.lastUpperIndex
                activeGate = true
            }
        }

        val midi = (baseOct + 1) * 12 + activeSemi
        val targetCv = DspMath.midiToCv(midi)
        val alpha = if (glideSec <= 0.002f) 1f else 1f / (glideSec * DspMath.SAMPLE_RATE)

        val cvBuf = outBuf(0)
        val gateBuf = outBuf(1)
        val velBuf = outBuf(2)
        val gVolts = if (activeGate) 5f else 0f
        val vVolts = heldVel * 5f
        for (i in 0 until DspMath.BLOCK_SIZE) {
            smoothedCv += (targetCv - smoothedCv) * alpha
            cvBuf[i] = smoothedCv
            gateBuf[i] = gVolts
            velBuf[i] = vVolts
        }
    }

    override fun buildTelemetry() = ModuleTelemetry(
        activeStep = heldSemi,
        ledLevel = if (gateDown) 1f else 0f
    )
}

class TouchDsp(instanceId: String) : DspModule(instanceId, ModuleType.TOUCH) {
    @Volatile private var x01 = 0.5f
    @Volatile private var y01 = 0.5f
    @Volatile private var touching = false

    override fun onUiCommand(command: String, arg: String) {
        when (command) {
            "touch" -> {
                val parts = arg.split(",")
                if (parts.size >= 2) {
                    x01 = (parts[0].toFloatOrNull() ?: 0.5f).coerceIn(0f, 1f)
                    y01 = (parts[1].toFloatOrNull() ?: 0.5f).coerceIn(0f, 1f)
                    touching = true
                }
            }
            "release" -> touching = false
        }
    }

    override fun process(ctx: DspContext) {
        val xAmp = p(0)
        val xBias = p(1)
        val yAmp = p(2)
        val yBias = p(3)
        val latch = p(4) >= 0.5f

        val gate = if (touching || latch) 5f else 0f
        val xV = ((x01 * 2f - 1f) * 2.5f * xAmp + xBias).coerceIn(-5f, 5f)
        val yV = ((y01 * 2f - 1f) * 2.5f * yAmp + yBias).coerceIn(-5f, 5f)

        outBuf(0).fill(gate)
        outBuf(1).fill(xV)
        outBuf(2).fill(yV)
    }

    override fun buildTelemetry() = ModuleTelemetry(ledLevel = if (touching) 1f else 0f)
}

class BtnsDsp(instanceId: String) : DspModule(instanceId, ModuleType.BTNS) {
    private val pressed = BooleanArray(6)

    override fun onUiCommand(command: String, arg: String) {
        val idx = arg.toIntOrNull() ?: return
        if (idx !in 0..5) return
        when (command) {
            "down" -> pressed[idx] = true
            "up" -> pressed[idx] = false
        }
    }

    override fun process(ctx: DspContext) {
        val mode = p(0).roundToInt() // 0=POS, 1=DUAL, 2=NEG
        for (i in 0..5) {
            val on = pressed[i]
            val v = when (mode) {
                0 -> if (on) 5f else 0f
                1 -> if (on) 5f else -5f
                else -> if (on) -5f else 0f
            }
            outBuf(i).fill(v)
        }
    }
}

class KnobsDsp(instanceId: String) : DspModule(instanceId, ModuleType.KNOBS) {
    override fun process(ctx: DspContext) {
        for (i in 0..3) outBuf(i).fill(p(i))
    }
}

class NotesDsp(instanceId: String) : DspModule(instanceId, ModuleType.NOTES) {
    override fun process(ctx: DspContext) {
        for (i in 0..3) {
            val midi = p(i).roundToInt().coerceIn(0, 127)
            outBuf(i).fill(DspMath.midiToCv(midi))
        }
    }
}

class InkeysDsp(instanceId: String) : DspModule(instanceId, ModuleType.INKEYS) {
    private val toggled = BooleanArray(8)
    private val prevRaw = BooleanArray(8)

    override fun onUiCommand(command: String, arg: String) {
        val idx = arg.toIntOrNull() ?: return
        if (idx !in 0..7) return
        if (command == "toggle") toggled[idx] = !toggled[idx]
    }

    override fun process(ctx: DspContext) {
        val toggleMode = p(0) >= 0.5f
        val raw = ctx.midiState.inkeysState
        for (i in 0..7) {
            val r = raw[i]
            if (r && !prevRaw[i]) toggled[i] = !toggled[i]
            prevRaw[i] = r
            val high = if (toggleMode) toggled[i] else (r || toggled[i])
            outBuf(i).fill(if (high) 5f else 0f)
        }
    }
}
