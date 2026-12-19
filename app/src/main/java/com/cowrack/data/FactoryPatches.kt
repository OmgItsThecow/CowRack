package com.cowrack.data

import com.cowrack.model.ModuleInstance
import com.cowrack.model.ModuleType
import com.cowrack.model.PatchCable
import com.cowrack.model.RackPatch
import com.cowrack.model.RackSnapshot

/**
 * Factory racks, redesigned around a few hard rules:
 *
 * - CLOCK div1 = 6 (x4, 16ths for sequencers), div2 = 3 (x1, quarter-note
 *   kick). div2 = 4 would be x2 and put the kick on every 8th note.
 * - The kick runs dry straight to OUT and keys the EQ:COMP sidechain; only
 *   the music bus (MIX:HEX -> EQ:COMP) ducks under it.
 * - Delay/reverb are MIX:HEX aux sends with wet-only returns, never serial
 *   inserts on the whole mix, so kick/bass transients stay intact and the
 *   stereo image survives.
 * - Bass roots sit at real fundamentals (roughly 39-55 Hz) with the kick
 *   tuned to the same root; VCF cvAmt is scaled for a 0-5 V envelope
 *   (fc = cutoff * 2^(cv * cvAmt)), so 0.2-0.4 is plenty.
 * - Every pattern is written for its genre via sequencer customData
 *   instead of relying on module defaults.
 */
object FactoryPatches {

    val ALL: List<RackPatch> by lazy {
        listOf(
            warehouseAcidKick(),
            psytranceRollingBass(),
            darkPsyFmLead(),
            industrialWarehouseTechno(),
            hypnoticMinimalTechno(),
            melodicPeakTimeTechno(),
            berlinSchoolHypnosis(),
            dubTechnoChordStabs(),
            euclideanTechnoKit(),
            westCoastBuchlaPlucks(),
            floatingAmbientShimmer(),
            polyMidiSynth(),
            cleanStudioSkiff()
        )
    }

    fun defaultPatch(): RackPatch = ALL.first()

    private fun mod(
        id: String,
        type: ModuleType,
        row: Int,
        slot: Int,
        overrides: Map<String, Float> = emptyMap(),
        customData: Map<String, String> = emptyMap()
    ): ModuleInstance = ModuleInstance(
        id = id,
        type = type,
        row = row,
        slotIndex = slot,
        params = type.defaultParams() + overrides,
        customData = customData
    )

    private fun cab(id: String, fromM: String, fromP: String, toM: String, toP: String, color: Int): PatchCable =
        PatchCable(id, fromM, fromP, toM, toP, color)

    // 1. Warehouse 303 Acid + Kick
    private fun warehouseAcidKick() = RackPatch(
        id = "factory_acid_groove",
        name = "Warehouse 303 Acid + Kick",
        description = "130 BPM A-minor acid: four-on-the-floor kick tuned to A, written 303 line with slides/accents, clap + 16th hats, dotted-8th delay/reverb sends and sidechained music bus. Morph Tight -> Scream.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 130f, "run" to 1f, "swing" to 0f, "div1" to 6f, "div2" to 3f, "div3" to 2f, "div4" to 4f, "div5" to 5f, "div6" to 1f)),
            mod("drums1", ModuleType.SEQ_DRUM, 0, 1, mapOf("length" to 16f, "gateLen" to 0.2f), customData = mapOf("r0" to "1000100010001000", "r1" to "0000100000001000", "r2" to "1111111111111111", "r3" to "0000000000000000", "r4" to "0000000000000000", "r5" to "0000000000000000", "r6" to "0000000000000000", "r7" to "0000000000000000")),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to 2.4f, "decay" to 0.34f, "tone" to 0.55f, "snap" to 0.85f, "level" to 0.95f)),
            mod("clap1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 2f, "tune" to 0f, "decay" to 0.22f, "tone" to 0.55f, "snap" to 0.7f, "level" to 0.55f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to 0f, "decay" to 0.05f, "tone" to 0.72f, "snap" to 0.6f, "level" to 0.36f)),
            mod("bassSeq", ModuleType.SEQ_TECH, 1, 0, mapOf("length" to 16f, "slideTime" to 0.06f, "octave" to 2f, "gateLen" to 0.62f), customData = mapOf("notes" to "9,9,0,9,4,9,7,9,9,9,0,11,7,4,2,4", "oct" to "0,0,1,0,0,0,0,0,0,0,1,0,0,0,0,0", "gates" to "1110111011101110", "accents" to "1000100010100000", "slides" to "0010001000100000")),
            mod("bassVco", ModuleType.VCO, 1, 1, mapOf("coarse" to -12f, "fine" to 0f, "fmAmt" to 0f, "pw" to 0.5f, "pwmAmt" to 0f, "drift" to 0.04f)),
            mod("bassEnv", ModuleType.ENV, 1, 2, mapOf("att" to 0.002f, "dec" to 0.22f, "sus" to 0.18f, "rel" to 0.1f, "expDecay" to 1f, "loop" to 0f)),
            mod("bassVcf", ModuleType.VCF, 1, 3, mapOf("cutoff" to 340f, "res" to 0.42f, "cvAmt" to 0.38f, "drive" to 2.0f)),
            mod("bassVca", ModuleType.VCA, 1, 4, mapOf("lvl1" to 0.88f, "bias1" to 0f, "lvl2" to 0f, "bias2" to 0f, "curve" to 0.7f)),
            mod("lfo1", ModuleType.LFO, 1, 5, mapOf("rate" to 0.07f, "depth" to 0.6f, "bipolar" to 1f)),
            mod("mix1", ModuleType.MIX_HEX, 2, 0, mapOf("master" to 0.92f, "l1" to 0.82f, "p1" to 0f, "s1" to 0.08f, "l2" to 0.55f, "p2" to -0.08f, "s2" to 0.38f, "l3" to 0.42f, "p3" to 0.12f, "s3" to 0.1f, "l4" to 0f, "p4" to 0f, "s4" to 0f, "l5" to 0f, "p5" to 0f, "s5" to 0f, "l6" to 0f, "p6" to 0f, "s6" to 0f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 1, mapOf("timeL" to 346f, "timeR" to 346f, "feedback" to 0.42f, "pingPong" to 0.85f, "damp" to 4200f, "mix" to 1f)),
            mod("rvb1", ModuleType.FX_RVB1, 2, 2, mapOf("size" to 0.62f, "damp" to 0.45f, "width" to 0.9f, "mix" to 1f)),
            mod("eq1", ModuleType.EQ_COMP, 2, 3, mapOf("lowDb" to 0f, "lMidDb" to -1f, "hMidDb" to 0f, "highDb" to 1f, "threshDb" to -16f, "ratio" to 4f, "attack" to 0.004f, "release" to 0.16f, "makeupDb" to 0.5f)),
            mod("out1", ModuleType.OUT, 2, 4, mapOf("gainDb" to -2.0f, "eqOn" to 1f, "lowDb" to 1f, "midDb" to 0f, "highDb" to 1f, "limiter" to 1f))
        ),
        cables = listOf(
            cab("c1", "drums1", "t1", "kick1", "trig", 1),
            cab("c2", "drums1", "t2", "clap1", "trig", 2),
            cab("c3", "drums1", "t3", "hat1", "trig", 3),
            cab("c4", "clk1", "clk1", "drums1", "clk", 4),
            cab("c5", "clk1", "clk1", "bassSeq", "clk", 5),
            cab("c6", "bassSeq", "cv", "bassVco", "pitch", 6),
            cab("c7", "bassSeq", "gate", "bassEnv", "gate", 7),
            cab("c8", "bassVco", "saw", "bassVcf", "in", 0),
            cab("c9", "bassVco", "sin", "bassVcf", "in", 1),
            cab("c10", "bassEnv", "env", "bassVcf", "cutCv", 2),
            cab("c11", "bassSeq", "accent", "bassVcf", "resCv", 3),
            cab("c12", "bassVcf", "lp", "bassVca", "in1", 4),
            cab("c13", "bassEnv", "env", "bassVca", "cv1", 5),
            cab("c14", "bassVca", "out1", "mix1", "in1", 6),
            cab("c15", "lfo1", "sin", "bassVcf", "cutCv", 7),
            cab("c16", "mix1", "auxSendL", "dly1", "inL", 0),
            cab("c17", "mix1", "auxSendL", "rvb1", "inL", 1),
            cab("c18", "dly1", "outL", "mix1", "auxRetL", 2),
            cab("c19", "rvb1", "outL", "mix1", "auxRetL", 3),
            cab("c20", "mix1", "outL", "eq1", "inL", 4),
            cab("c21", "eq1", "outL", "out1", "inL", 5),
            cab("c22", "mix1", "auxSendR", "dly1", "inR", 6),
            cab("c23", "mix1", "auxSendR", "rvb1", "inR", 7),
            cab("c24", "dly1", "outR", "mix1", "auxRetR", 0),
            cab("c25", "rvb1", "outR", "mix1", "auxRetR", 1),
            cab("c26", "mix1", "outR", "eq1", "inR", 2),
            cab("c27", "eq1", "outR", "out1", "inR", 3),
            cab("c28", "kick1", "out", "eq1", "scIn", 4),
            cab("c29", "kick1", "out", "out1", "inL", 5),
            cab("c30", "kick1", "out", "out1", "inR", 6),
            cab("c31", "clap1", "out", "mix1", "in2", 7),
            cab("c32", "hat1", "out", "mix1", "in3", 0)
        ),
        snapshots = listOf(
            RackSnapshot(slotIndex = 0, name = "Tight Acid", moduleParams = mapOf("bassVcf" to mapOf("cutoff" to 300f, "res" to 0.38f, "drive" to 1.7f), "bassEnv" to mapOf("dec" to 0.16f, "sus" to 0.12f), "dly1" to mapOf("feedback" to 0.34f), "mix1" to mapOf("s1" to 0.04f))),
            RackSnapshot(slotIndex = 1, name = "Scream + Space", moduleParams = mapOf("bassVcf" to mapOf("cutoff" to 620f, "res" to 0.62f, "drive" to 3.2f), "bassEnv" to mapOf("dec" to 0.34f, "sus" to 0.3f), "dly1" to mapOf("feedback" to 0.58f), "mix1" to mapOf("s1" to 0.22f, "s2" to 0.55f)))
        )
    )

    // 2. Psytrance Rolling Bass
    private fun psytranceRollingBass() = RackPatch(
        id = "factory_psytrance_bass",
        name = "Psytrance Rolling Bass",
        description = "138 BPM F# rolling bass: K-B-B-B gallop on the root (F#1), kick tuned to F#, 16th hats + offbeat open hat, sparse FM squelch on a dotted-8th send, hard sidechain pump.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 138f, "run" to 1f, "swing" to 0f, "div1" to 6f, "div2" to 3f, "div3" to 2f, "div4" to 4f, "div5" to 5f, "div6" to 1f)),
            mod("drums1", ModuleType.SEQ_DRUM, 0, 1, mapOf("length" to 16f, "gateLen" to 0.2f), customData = mapOf("r0" to "1000100010001000", "r1" to "1111111111111111", "r2" to "0010001000100010", "r3" to "0000001000000010", "r4" to "0000000000000000", "r5" to "0000000000000000", "r6" to "0000000000000000", "r7" to "0000000000000000")),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -0.6f, "decay" to 0.27f, "tone" to 0.5f, "snap" to 0.9f, "level" to 0.95f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 3f, "tune" to 0f, "decay" to 0.05f, "tone" to 0.75f, "snap" to 0.6f, "level" to 0.36f)),
            mod("ohat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 4f, "tune" to 0f, "decay" to 0.28f, "tone" to 0.68f, "snap" to 0.6f, "level" to 0.34f)),
            mod("bassSeq", ModuleType.SEQ_TECH, 1, 0, mapOf("length" to 16f, "slideTime" to 0.03f, "octave" to 2f, "gateLen" to 0.58f), customData = mapOf("notes" to "6,6,6,6,6,6,6,6,6,6,6,6,6,6,6,6", "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0", "gates" to "0111011101110111", "accents" to "0000000000000000", "slides" to "0000000000000000")),
            mod("bassVco", ModuleType.VCO, 1, 1, mapOf("coarse" to -12f, "fine" to 0f, "fmAmt" to 0f, "pw" to 0.5f, "pwmAmt" to 0f, "drift" to 0.04f)),
            mod("bassEnv", ModuleType.ENV, 1, 2, mapOf("att" to 0.002f, "dec" to 0.1f, "sus" to 0.05f, "rel" to 0.05f, "expDecay" to 1f, "loop" to 0f)),
            mod("bassVcf", ModuleType.VCF, 1, 3, mapOf("cutoff" to 430f, "res" to 0.3f, "cvAmt" to 0.22f, "drive" to 1.5f)),
            mod("bassVca", ModuleType.VCA, 1, 4, mapOf("lvl1" to 0.92f, "bias1" to 0f, "lvl2" to 0f, "bias2" to 0f, "curve" to 0.8f)),
            mod("fm1", ModuleType.FM_OP, 1, 5, mapOf("ratio" to 3.01f, "index" to 2.6f, "feedback" to 0.25f, "decay" to 0.22f, "modEnv" to 0.7f, "level" to 0.5f)),
            mod("mix1", ModuleType.MIX_HEX, 2, 0, mapOf("master" to 0.92f, "l1" to 0.85f, "p1" to 0f, "s1" to 0f, "l2" to 0.4f, "p2" to -0.1f, "s2" to 0.06f, "l3" to 0.38f, "p3" to 0.14f, "s3" to 0.14f, "l4" to 0.55f, "p4" to 0.05f, "s4" to 0.55f, "l5" to 0f, "p5" to 0f, "s5" to 0f, "l6" to 0f, "p6" to 0f, "s6" to 0f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 1, mapOf("timeL" to 326f, "timeR" to 326f, "feedback" to 0.45f, "pingPong" to 0.85f, "damp" to 5200f, "mix" to 1f)),
            mod("rvb1", ModuleType.FX_RVB1, 2, 2, mapOf("size" to 0.5f, "damp" to 0.4f, "width" to 0.9f, "mix" to 1f)),
            mod("eq1", ModuleType.EQ_COMP, 2, 3, mapOf("lowDb" to 0f, "lMidDb" to -1f, "hMidDb" to 0f, "highDb" to 1f, "threshDb" to -18f, "ratio" to 6f, "attack" to 0.004f, "release" to 0.13f, "makeupDb" to 0.5f)),
            mod("out1", ModuleType.OUT, 2, 4, mapOf("gainDb" to -2.0f, "eqOn" to 1f, "lowDb" to 1f, "midDb" to 0f, "highDb" to 1f, "limiter" to 1f))
        ),
        cables = listOf(
            cab("c1", "drums1", "t1", "kick1", "trig", 1),
            cab("c2", "drums1", "t2", "hat1", "trig", 2),
            cab("c3", "drums1", "t3", "ohat1", "trig", 3),
            cab("c4", "clk1", "clk1", "drums1", "clk", 4),
            cab("c5", "clk1", "clk1", "bassSeq", "clk", 5),
            cab("c6", "bassSeq", "cv", "bassVco", "pitch", 6),
            cab("c7", "bassSeq", "gate", "bassEnv", "gate", 7),
            cab("c8", "bassVco", "saw", "bassVcf", "in", 0),
            cab("c9", "bassVco", "sin", "bassVcf", "in", 1),
            cab("c10", "bassEnv", "env", "bassVcf", "cutCv", 2),
            cab("c11", "bassVcf", "lp", "bassVca", "in1", 3),
            cab("c12", "bassEnv", "env", "bassVca", "cv1", 4),
            cab("c13", "bassVca", "out1", "mix1", "in1", 5),
            cab("c14", "drums1", "t4", "fm1", "gate", 6),
            cab("c15", "mix1", "auxSendL", "dly1", "inL", 7),
            cab("c16", "mix1", "auxSendL", "rvb1", "inL", 0),
            cab("c17", "dly1", "outL", "mix1", "auxRetL", 1),
            cab("c18", "rvb1", "outL", "mix1", "auxRetL", 2),
            cab("c19", "mix1", "outL", "eq1", "inL", 3),
            cab("c20", "eq1", "outL", "out1", "inL", 4),
            cab("c21", "mix1", "auxSendR", "dly1", "inR", 5),
            cab("c22", "mix1", "auxSendR", "rvb1", "inR", 6),
            cab("c23", "dly1", "outR", "mix1", "auxRetR", 7),
            cab("c24", "rvb1", "outR", "mix1", "auxRetR", 0),
            cab("c25", "mix1", "outR", "eq1", "inR", 1),
            cab("c26", "eq1", "outR", "out1", "inR", 2),
            cab("c27", "kick1", "out", "eq1", "scIn", 3),
            cab("c28", "kick1", "out", "out1", "inL", 4),
            cab("c29", "kick1", "out", "out1", "inR", 5),
            cab("c30", "hat1", "out", "mix1", "in2", 6),
            cab("c31", "ohat1", "out", "mix1", "in3", 7),
            cab("c32", "fm1", "out", "mix1", "in4", 0)
        ),
        snapshots = listOf(
            RackSnapshot(slotIndex = 0, name = "Tight Gallop", moduleParams = mapOf("bassVcf" to mapOf("cutoff" to 380f, "res" to 0.26f, "drive" to 1.35f), "dly1" to mapOf("feedback" to 0.36f), "mix1" to mapOf("s4" to 0.4f))),
            RackSnapshot(slotIndex = 1, name = "Filter Open", moduleParams = mapOf("bassVcf" to mapOf("cutoff" to 750f, "res" to 0.45f, "cvAmt" to 0.3f, "drive" to 2.2f), "fm1" to mapOf("index" to 3.4f), "dly1" to mapOf("feedback" to 0.58f), "mix1" to mapOf("s4" to 0.7f)))
        )
    )

    // 3. Dark Psy FM Lead
    private fun darkPsyFmLead() = RackPatch(
        id = "factory_dark_psy_fm",
        name = "Dark Psy FM Lead",
        description = "145 BPM G-phrygian forest psy: rolling G1 bass under a composed, sparse FM squelch lead (band-passed, LFO-swept) on a dotted-8th send. Kick on quarters, tuned to G.",
        rowCount = 4,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 145f, "run" to 1f, "swing" to 0f, "div1" to 6f, "div2" to 3f, "div3" to 2f, "div4" to 4f, "div5" to 5f, "div6" to 1f)),
            mod("drums1", ModuleType.SEQ_DRUM, 0, 1, mapOf("length" to 16f, "gateLen" to 0.2f), customData = mapOf("r0" to "1000100010001000", "r1" to "1111111111111111", "r2" to "0000100000001000", "r3" to "0000000000000000", "r4" to "0000000000000000", "r5" to "0000000000000000", "r6" to "0000000000000000", "r7" to "0000000000000000")),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to 0.4f, "decay" to 0.24f, "tone" to 0.52f, "snap" to 0.92f, "level" to 0.95f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 3f, "tune" to 0f, "decay" to 0.05f, "tone" to 0.74f, "snap" to 0.6f, "level" to 0.36f)),
            mod("clap1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 2f, "tune" to 0f, "decay" to 0.2f, "tone" to 0.5f, "snap" to 0.7f, "level" to 0.42f)),
            mod("bassSeq", ModuleType.SEQ_TECH, 1, 0, mapOf("length" to 16f, "slideTime" to 0.03f, "octave" to 2f, "gateLen" to 0.55f), customData = mapOf("notes" to "7,7,7,7,7,7,7,7,7,7,7,7,7,7,7,7", "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0", "gates" to "0111011101110111", "accents" to "0000000000000000", "slides" to "0000000000000000")),
            mod("bassVco", ModuleType.VCO, 1, 1, mapOf("coarse" to -12f, "fine" to 0f, "fmAmt" to 0f, "pw" to 0.5f, "pwmAmt" to 0f, "drift" to 0.04f)),
            mod("bassEnv", ModuleType.ENV, 1, 2, mapOf("att" to 0.002f, "dec" to 0.09f, "sus" to 0.05f, "rel" to 0.05f, "expDecay" to 1f, "loop" to 0f)),
            mod("bassVcf", ModuleType.VCF, 1, 3, mapOf("cutoff" to 460f, "res" to 0.28f, "cvAmt" to 0.2f, "drive" to 1.6f)),
            mod("bassVca", ModuleType.VCA, 1, 4, mapOf("lvl1" to 0.9f, "bias1" to 0f, "lvl2" to 0f, "bias2" to 0f, "curve" to 0.8f)),
            mod("leadSeq", ModuleType.SEQ_ROLL, 2, 0, mapOf("length" to 16f, "octave" to 3f, "gateLen" to 0.5f), customData = mapOf("steps" to "7,-1,-1,8,-1,-1,10,-1,7,-1,15,-1,12,-1,10,8")),
            mod("fm1", ModuleType.FM_OP, 2, 1, mapOf("ratio" to 2.99f, "index" to 3.0f, "feedback" to 0.35f, "decay" to 0.16f, "modEnv" to 0.8f, "level" to 0.52f)),
            mod("leadVcf", ModuleType.VCF, 2, 2, mapOf("cutoff" to 900f, "res" to 0.55f, "cvAmt" to 0.3f, "drive" to 2.2f)),
            mod("lfo1", ModuleType.LFO, 2, 3, mapOf("rate" to 0.9f, "depth" to 0.7f, "bipolar" to 1f)),
            mod("mix1", ModuleType.MIX_HEX, 3, 0, mapOf("master" to 0.92f, "l1" to 0.84f, "p1" to 0f, "s1" to 0f, "l2" to 0.38f, "p2" to -0.1f, "s2" to 0.05f, "l3" to 0.45f, "p3" to 0.08f, "s3" to 0.3f, "l4" to 0.58f, "p4" to 0f, "s4" to 0.6f, "l5" to 0f, "p5" to 0f, "s5" to 0f, "l6" to 0f, "p6" to 0f, "s6" to 0f)),
            mod("dly1", ModuleType.FX_DLY1, 3, 1, mapOf("timeL" to 310f, "timeR" to 310f, "feedback" to 0.5f, "pingPong" to 0.85f, "damp" to 4600f, "mix" to 1f)),
            mod("rvb1", ModuleType.FX_RVB1, 3, 2, mapOf("size" to 0.58f, "damp" to 0.45f, "width" to 0.9f, "mix" to 1f)),
            mod("eq1", ModuleType.EQ_COMP, 3, 3, mapOf("lowDb" to 0f, "lMidDb" to -1f, "hMidDb" to 0f, "highDb" to 1f, "threshDb" to -18f, "ratio" to 6f, "attack" to 0.004f, "release" to 0.12f, "makeupDb" to 0.5f)),
            mod("out1", ModuleType.OUT, 3, 4, mapOf("gainDb" to -2.0f, "eqOn" to 1f, "lowDb" to 1f, "midDb" to 0f, "highDb" to 1f, "limiter" to 1f))
        ),
        cables = listOf(
            cab("c1", "drums1", "t1", "kick1", "trig", 1),
            cab("c2", "drums1", "t2", "hat1", "trig", 2),
            cab("c3", "drums1", "t3", "clap1", "trig", 3),
            cab("c4", "clk1", "clk1", "drums1", "clk", 4),
            cab("c5", "clk1", "clk1", "bassSeq", "clk", 5),
            cab("c6", "bassSeq", "cv", "bassVco", "pitch", 6),
            cab("c7", "bassSeq", "gate", "bassEnv", "gate", 7),
            cab("c8", "bassVco", "saw", "bassVcf", "in", 0),
            cab("c9", "bassVco", "sin", "bassVcf", "in", 1),
            cab("c10", "bassEnv", "env", "bassVcf", "cutCv", 2),
            cab("c11", "bassVcf", "lp", "bassVca", "in1", 3),
            cab("c12", "bassEnv", "env", "bassVca", "cv1", 4),
            cab("c13", "bassVca", "out1", "mix1", "in1", 5),
            cab("c14", "clk1", "clk1", "leadSeq", "clk", 6),
            cab("c15", "leadSeq", "cv", "fm1", "pitch", 7),
            cab("c16", "leadSeq", "gate", "fm1", "gate", 0),
            cab("c17", "fm1", "out", "leadVcf", "in", 1),
            cab("c18", "lfo1", "sin", "leadVcf", "cutCv", 2),
            cab("c19", "mix1", "auxSendL", "dly1", "inL", 3),
            cab("c20", "mix1", "auxSendL", "rvb1", "inL", 4),
            cab("c21", "dly1", "outL", "mix1", "auxRetL", 5),
            cab("c22", "rvb1", "outL", "mix1", "auxRetL", 6),
            cab("c23", "mix1", "outL", "eq1", "inL", 7),
            cab("c24", "eq1", "outL", "out1", "inL", 0),
            cab("c25", "mix1", "auxSendR", "dly1", "inR", 1),
            cab("c26", "mix1", "auxSendR", "rvb1", "inR", 2),
            cab("c27", "dly1", "outR", "mix1", "auxRetR", 3),
            cab("c28", "rvb1", "outR", "mix1", "auxRetR", 4),
            cab("c29", "mix1", "outR", "eq1", "inR", 5),
            cab("c30", "eq1", "outR", "out1", "inR", 6),
            cab("c31", "kick1", "out", "eq1", "scIn", 7),
            cab("c32", "kick1", "out", "out1", "inL", 0),
            cab("c33", "kick1", "out", "out1", "inR", 1),
            cab("c34", "hat1", "out", "mix1", "in2", 2),
            cab("c35", "clap1", "out", "mix1", "in3", 3),
            cab("c36", "leadVcf", "bp", "mix1", "in4", 4)
        ),
        snapshots = listOf(
            RackSnapshot(slotIndex = 0, name = "Forest Floor", moduleParams = mapOf("leadVcf" to mapOf("cutoff" to 700f, "res" to 0.48f), "fm1" to mapOf("index" to 2.4f), "dly1" to mapOf("feedback" to 0.42f))),
            RackSnapshot(slotIndex = 1, name = "Squelch Peak", moduleParams = mapOf("leadVcf" to mapOf("cutoff" to 1500f, "res" to 0.68f, "drive" to 3.0f), "fm1" to mapOf("index" to 4.2f), "dly1" to mapOf("feedback" to 0.62f), "mix1" to mapOf("s4" to 0.75f)))
        )
    )

    // 4. Industrial Warehouse Techno
    private fun industrialWarehouseTechno() = RackPatch(
        id = "factory_industrial_techno",
        name = "Industrial Warehouse Techno",
        description = "135 BPM F-minor warehouse: dry kick plus a distorted reverb-rumble send sidechained underneath it, driving root bass, 16th hats, clap, and sparse FM stabs.",
        rowCount = 4,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 135f, "run" to 1f, "swing" to 0f, "div1" to 6f, "div2" to 3f, "div3" to 2f, "div4" to 4f, "div5" to 5f, "div6" to 1f)),
            mod("drums1", ModuleType.SEQ_DRUM, 0, 1, mapOf("length" to 16f, "gateLen" to 0.2f), customData = mapOf("r0" to "1000100010001000", "r1" to "1111111111111111", "r2" to "0000100000001000", "r3" to "0000000000000000", "r4" to "0000000000000000", "r5" to "0000000000000000", "r6" to "0000000000000000", "r7" to "0000000000000000")),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -1.6f, "decay" to 0.36f, "tone" to 0.6f, "snap" to 0.88f, "level" to 0.95f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 3f, "tune" to 0f, "decay" to 0.05f, "tone" to 0.7f, "snap" to 0.65f, "level" to 0.38f)),
            mod("clap1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 2f, "tune" to 0f, "decay" to 0.24f, "tone" to 0.48f, "snap" to 0.75f, "level" to 0.52f)),
            mod("bassSeq", ModuleType.SEQ_TECH, 1, 0, mapOf("length" to 16f, "slideTime" to 0.03f, "octave" to 2f, "gateLen" to 0.6f), customData = mapOf("notes" to "5,5,5,8,5,5,5,5,5,5,5,10,5,5,3,5", "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0", "gates" to "0111011101110111", "accents" to "0000000000000000", "slides" to "0000000000000000")),
            mod("bassVco", ModuleType.VCO, 1, 1, mapOf("coarse" to -12f, "fine" to 0f, "fmAmt" to 0f, "pw" to 0.5f, "pwmAmt" to 0f, "drift" to 0.04f)),
            mod("bassEnv", ModuleType.ENV, 1, 2, mapOf("att" to 0.002f, "dec" to 0.16f, "sus" to 0.12f, "rel" to 0.08f, "expDecay" to 1f, "loop" to 0f)),
            mod("bassVcf", ModuleType.VCF, 1, 3, mapOf("cutoff" to 380f, "res" to 0.38f, "cvAmt" to 0.26f, "drive" to 2.6f)),
            mod("bassVca", ModuleType.VCA, 1, 4, mapOf("lvl1" to 0.88f, "bias1" to 0f, "lvl2" to 0f, "bias2" to 0f, "curve" to 0.7f)),
            mod("dist1", ModuleType.FX_DIST, 1, 5, mapOf("mode" to 1f, "drive" to 6f, "tone" to 900f, "mix" to 0.85f)),
            mod("stabSeq", ModuleType.SEQ_ROLL, 2, 0, mapOf("length" to 16f, "octave" to 3f, "gateLen" to 0.5f), customData = mapOf("steps" to "-1,-1,5,-1,-1,-1,8,-1,-1,-1,5,-1,12,-1,10,-1")),
            mod("fm1", ModuleType.FM_OP, 2, 1, mapOf("ratio" to 1.5f, "index" to 2.2f, "feedback" to 0.2f, "decay" to 0.28f, "modEnv" to 0.65f, "level" to 0.5f)),
            mod("stabVcf", ModuleType.VCF, 2, 2, mapOf("cutoff" to 1200f, "res" to 0.4f, "cvAmt" to 0.25f, "drive" to 1.8f)),
            mod("lfo1", ModuleType.LFO, 2, 3, mapOf("rate" to 0.11f, "depth" to 0.8f, "bipolar" to 1f)),
            mod("mix1", ModuleType.MIX_HEX, 3, 0, mapOf("master" to 0.92f, "l1" to 0.82f, "p1" to 0f, "s1" to 0.04f, "l2" to 0.42f, "p2" to -0.12f, "s2" to 0.08f, "l3" to 0.5f, "p3" to 0.08f, "s3" to 0.42f, "l4" to 0.5f, "p4" to 0f, "s4" to 0.65f, "l5" to 0.52f, "p5" to 0.05f, "s5" to 0.5f, "l6" to 0f, "p6" to 0f, "s6" to 0f)),
            mod("dly1", ModuleType.FX_DLY1, 3, 1, mapOf("timeL" to 333f, "timeR" to 333f, "feedback" to 0.44f, "pingPong" to 0.85f, "damp" to 3000f, "mix" to 1f)),
            mod("rvb1", ModuleType.FX_RVB1, 3, 2, mapOf("size" to 0.78f, "damp" to 0.55f, "width" to 0.9f, "mix" to 1f)),
            mod("eq1", ModuleType.EQ_COMP, 3, 3, mapOf("lowDb" to 0f, "lMidDb" to -1f, "hMidDb" to 0f, "highDb" to 1f, "threshDb" to -17f, "ratio" to 5f, "attack" to 0.004f, "release" to 0.15f, "makeupDb" to 1.0f)),
            mod("out1", ModuleType.OUT, 3, 4, mapOf("gainDb" to -2.5f, "eqOn" to 1f, "lowDb" to 1f, "midDb" to 0f, "highDb" to 1f, "limiter" to 1f))
        ),
        cables = listOf(
            cab("c1", "drums1", "t1", "kick1", "trig", 1),
            cab("c2", "drums1", "t2", "hat1", "trig", 2),
            cab("c3", "drums1", "t3", "clap1", "trig", 3),
            cab("c4", "clk1", "clk1", "drums1", "clk", 4),
            cab("c5", "clk1", "clk1", "bassSeq", "clk", 5),
            cab("c6", "bassSeq", "cv", "bassVco", "pitch", 6),
            cab("c7", "bassSeq", "gate", "bassEnv", "gate", 7),
            cab("c8", "bassVco", "saw", "bassVcf", "in", 0),
            cab("c9", "bassVco", "sin", "bassVcf", "in", 1),
            cab("c10", "bassEnv", "env", "bassVcf", "cutCv", 2),
            cab("c11", "bassVcf", "lp", "bassVca", "in1", 3),
            cab("c12", "bassEnv", "env", "bassVca", "cv1", 4),
            cab("c13", "bassVca", "out1", "mix1", "in1", 5),
            cab("c14", "kick1", "out", "dist1", "inL", 6),
            cab("c15", "clk1", "clk1", "stabSeq", "clk", 7),
            cab("c16", "stabSeq", "cv", "fm1", "pitch", 0),
            cab("c17", "stabSeq", "gate", "fm1", "gate", 1),
            cab("c18", "fm1", "out", "stabVcf", "in", 2),
            cab("c19", "lfo1", "sin", "stabVcf", "cutCv", 3),
            cab("c20", "mix1", "auxSendL", "dly1", "inL", 4),
            cab("c21", "mix1", "auxSendL", "rvb1", "inL", 5),
            cab("c22", "dly1", "outL", "mix1", "auxRetL", 6),
            cab("c23", "rvb1", "outL", "mix1", "auxRetL", 7),
            cab("c24", "mix1", "outL", "eq1", "inL", 0),
            cab("c25", "eq1", "outL", "out1", "inL", 1),
            cab("c26", "mix1", "auxSendR", "dly1", "inR", 2),
            cab("c27", "mix1", "auxSendR", "rvb1", "inR", 3),
            cab("c28", "dly1", "outR", "mix1", "auxRetR", 4),
            cab("c29", "rvb1", "outR", "mix1", "auxRetR", 5),
            cab("c30", "mix1", "outR", "eq1", "inR", 6),
            cab("c31", "eq1", "outR", "out1", "inR", 7),
            cab("c32", "kick1", "out", "eq1", "scIn", 0),
            cab("c33", "kick1", "out", "out1", "inL", 1),
            cab("c34", "kick1", "out", "out1", "inR", 2),
            cab("c35", "hat1", "out", "mix1", "in2", 3),
            cab("c36", "clap1", "out", "mix1", "in3", 4),
            cab("c37", "dist1", "outL", "mix1", "in4", 5),
            cab("c38", "stabVcf", "lp", "mix1", "in5", 6)
        ),
        snapshots = listOf(
            RackSnapshot(slotIndex = 0, name = "Dry Warehouse", moduleParams = mapOf("mix1" to mapOf("l4" to 0.32f, "s4" to 0.45f), "bassVcf" to mapOf("cutoff" to 320f, "drive" to 2.0f))),
            RackSnapshot(slotIndex = 1, name = "Full Rumble", moduleParams = mapOf("mix1" to mapOf("l4" to 0.68f, "s4" to 0.8f), "dist1" to mapOf("drive" to 9f), "bassVcf" to mapOf("cutoff" to 520f, "drive" to 3.2f)))
        )
    )

    // 5. Hypnotic Minimal Techno
    private fun hypnoticMinimalTechno() = RackPatch(
        id = "factory_minimal_techno",
        name = "Hypnotic Minimal Techno",
        description = "128 BPM Eb-minor minimal: deep kick, syncopated offbeat sub, low 16th hats, sparse FM stab and a dark pad, all ducking gently under the kick.",
        rowCount = 4,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 128f, "run" to 1f, "swing" to 0f, "div1" to 6f, "div2" to 3f, "div3" to 2f, "div4" to 4f, "div5" to 5f, "div6" to 1f)),
            mod("drums1", ModuleType.SEQ_DRUM, 0, 1, mapOf("length" to 16f, "gateLen" to 0.2f), customData = mapOf("r0" to "1000100010001000", "r1" to "1111111111111111", "r2" to "0010001000100010", "r3" to "0000000000000000", "r4" to "0000000000000000", "r5" to "0000000000000000", "r6" to "0000000000000000", "r7" to "0000000000000000")),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -3.7f, "decay" to 0.36f, "tone" to 0.42f, "snap" to 0.72f, "level" to 0.92f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 3f, "tune" to 0f, "decay" to 0.05f, "tone" to 0.68f, "snap" to 0.55f, "level" to 0.3f)),
            mod("ohat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 4f, "tune" to 0f, "decay" to 0.3f, "tone" to 0.64f, "snap" to 0.55f, "level" to 0.32f)),
            mod("bassSeq", ModuleType.SEQ_TECH, 1, 0, mapOf("length" to 16f, "slideTime" to 0.03f, "octave" to 2f, "gateLen" to 0.8f), customData = mapOf("notes" to "3,3,3,3,3,3,6,3,3,3,3,3,10,3,6,3", "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0", "gates" to "0010100000101000", "accents" to "0000000000000000", "slides" to "0000000000000000")),
            mod("bassVco", ModuleType.VCO, 1, 1, mapOf("coarse" to -12f, "fine" to 0f, "fmAmt" to 0f, "pw" to 0.5f, "pwmAmt" to 0f, "drift" to 0.04f)),
            mod("bassEnv", ModuleType.ENV, 1, 2, mapOf("att" to 0.003f, "dec" to 0.28f, "sus" to 0.25f, "rel" to 0.18f, "expDecay" to 1f, "loop" to 0f)),
            mod("bassVcf", ModuleType.VCF, 1, 3, mapOf("cutoff" to 300f, "res" to 0.22f, "cvAmt" to 0.18f, "drive" to 1.3f)),
            mod("bassVca", ModuleType.VCA, 1, 4, mapOf("lvl1" to 0.85f, "bias1" to 0f, "lvl2" to 0f, "bias2" to 0f, "curve" to 0.65f)),
            mod("lfo1", ModuleType.LFO, 1, 5, mapOf("rate" to 0.05f, "depth" to 0.7f, "bipolar" to 1f)),
            mod("stabSeq", ModuleType.SEQ_STEP, 2, 0, mapOf("length" to 8f, "dir" to 0f, "gateLen" to 0.6f), customData = mapOf("notes" to "63,66,70,63,61,63,66,58", "gates" to "1,0,0,1,0,0,1,0")),
            mod("fm1", ModuleType.FM_OP, 2, 1, mapOf("ratio" to 2.0f, "index" to 1.0f, "feedback" to 0.1f, "decay" to 0.35f, "modEnv" to 0.55f, "level" to 0.45f)),
            mod("stabVcf", ModuleType.VCF, 2, 2, mapOf("cutoff" to 800f, "res" to 0.35f, "cvAmt" to 0.2f, "drive" to 1.3f)),
            mod("pad1", ModuleType.PAD, 2, 3, mapOf("preset" to 17f, "tune" to -3f, "morph" to 0.4f, "spread" to 0.85f, "level" to 0.38f)),
            mod("mix1", ModuleType.MIX_HEX, 3, 0, mapOf("master" to 0.92f, "l1" to 0.8f, "p1" to 0f, "s1" to 0f, "l2" to 0.36f, "p2" to -0.1f, "s2" to 0.08f, "l3" to 0.34f, "p3" to 0.14f, "s3" to 0.16f, "l4" to 0.48f, "p4" to 0.05f, "s4" to 0.55f, "l5" to 0.42f, "p5" to -0.6f, "s5" to 0.35f, "l6" to 0.42f, "p6" to 0.6f, "s6" to 0.35f)),
            mod("dly1", ModuleType.FX_DLY1, 3, 1, mapOf("timeL" to 352f, "timeR" to 352f, "feedback" to 0.48f, "pingPong" to 0.85f, "damp" to 3600f, "mix" to 1f)),
            mod("rvb1", ModuleType.FX_RVB1, 3, 2, mapOf("size" to 0.66f, "damp" to 0.45f, "width" to 0.9f, "mix" to 1f)),
            mod("eq1", ModuleType.EQ_COMP, 3, 3, mapOf("lowDb" to 0f, "lMidDb" to -1f, "hMidDb" to 0f, "highDb" to 1f, "threshDb" to -16f, "ratio" to 4f, "attack" to 0.004f, "release" to 0.2f, "makeupDb" to 0.5f)),
            mod("out1", ModuleType.OUT, 3, 4, mapOf("gainDb" to -2.0f, "eqOn" to 1f, "lowDb" to 1f, "midDb" to 0f, "highDb" to 1f, "limiter" to 1f))
        ),
        cables = listOf(
            cab("c1", "drums1", "t1", "kick1", "trig", 1),
            cab("c2", "drums1", "t2", "hat1", "trig", 2),
            cab("c3", "drums1", "t3", "ohat1", "trig", 3),
            cab("c4", "clk1", "clk1", "drums1", "clk", 4),
            cab("c5", "clk1", "clk1", "bassSeq", "clk", 5),
            cab("c6", "bassSeq", "cv", "bassVco", "pitch", 6),
            cab("c7", "bassSeq", "gate", "bassEnv", "gate", 7),
            cab("c8", "bassVco", "saw", "bassVcf", "in", 0),
            cab("c9", "bassVco", "sin", "bassVcf", "in", 1),
            cab("c10", "bassEnv", "env", "bassVcf", "cutCv", 2),
            cab("c11", "bassVcf", "lp", "bassVca", "in1", 3),
            cab("c12", "bassEnv", "env", "bassVca", "cv1", 4),
            cab("c13", "bassVca", "out1", "mix1", "in1", 5),
            cab("c14", "lfo1", "sin", "bassVcf", "cutCv", 6),
            cab("c15", "clk1", "clk3", "stabSeq", "clk", 7),
            cab("c16", "stabSeq", "cv", "fm1", "pitch", 0),
            cab("c17", "stabSeq", "gate", "fm1", "gate", 1),
            cab("c18", "fm1", "out", "stabVcf", "in", 2),
            cab("c19", "mix1", "auxSendL", "dly1", "inL", 3),
            cab("c20", "mix1", "auxSendL", "rvb1", "inL", 4),
            cab("c21", "dly1", "outL", "mix1", "auxRetL", 5),
            cab("c22", "rvb1", "outL", "mix1", "auxRetL", 6),
            cab("c23", "mix1", "outL", "eq1", "inL", 7),
            cab("c24", "eq1", "outL", "out1", "inL", 0),
            cab("c25", "mix1", "auxSendR", "dly1", "inR", 1),
            cab("c26", "mix1", "auxSendR", "rvb1", "inR", 2),
            cab("c27", "dly1", "outR", "mix1", "auxRetR", 3),
            cab("c28", "rvb1", "outR", "mix1", "auxRetR", 4),
            cab("c29", "mix1", "outR", "eq1", "inR", 5),
            cab("c30", "eq1", "outR", "out1", "inR", 6),
            cab("c31", "kick1", "out", "eq1", "scIn", 7),
            cab("c32", "kick1", "out", "out1", "inL", 0),
            cab("c33", "kick1", "out", "out1", "inR", 1),
            cab("c34", "hat1", "out", "mix1", "in2", 2),
            cab("c35", "ohat1", "out", "mix1", "in3", 3),
            cab("c36", "stabVcf", "lp", "mix1", "in4", 4),
            cab("c37", "pad1", "outL", "mix1", "in5", 5),
            cab("c38", "pad1", "outR", "mix1", "in6", 6)
        ),
        snapshots = listOf(
            RackSnapshot(slotIndex = 0, name = "Stripped", moduleParams = mapOf("pad1" to mapOf("level" to 0.26f, "morph" to 0.28f), "dly1" to mapOf("feedback" to 0.36f), "mix1" to mapOf("s4" to 0.38f))),
            RackSnapshot(slotIndex = 1, name = "Hypnosis", moduleParams = mapOf("pad1" to mapOf("level" to 0.48f, "morph" to 0.58f), "stabVcf" to mapOf("cutoff" to 1300f), "dly1" to mapOf("feedback" to 0.6f), "mix1" to mapOf("s4" to 0.7f)))
        )
    )

    // 6. Melodic Peak-Time Techno
    private fun melodicPeakTimeTechno() = RackPatch(
        id = "factory_melodic_techno",
        name = "Melodic Peak-Time Techno",
        description = "132 BPM A-minor peak time: rolling A1 bass, composed supersaw arp through a slow phaser, warm pad, clap + hats, sidechain pump and dotted-8th sends.",
        rowCount = 4,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 132f, "run" to 1f, "swing" to 0f, "div1" to 6f, "div2" to 3f, "div3" to 2f, "div4" to 4f, "div5" to 5f, "div6" to 1f)),
            mod("drums1", ModuleType.SEQ_DRUM, 0, 1, mapOf("length" to 16f, "gateLen" to 0.2f), customData = mapOf("r0" to "1000100010001000", "r1" to "0000100000001000", "r2" to "1111111111111111", "r3" to "0000000000000000", "r4" to "0000000000000000", "r5" to "0000000000000000", "r6" to "0000000000000000", "r7" to "0000000000000000")),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to 2.4f, "decay" to 0.32f, "tone" to 0.55f, "snap" to 0.86f, "level" to 0.95f)),
            mod("clap1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 2f, "tune" to 0f, "decay" to 0.22f, "tone" to 0.58f, "snap" to 0.72f, "level" to 0.55f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to 0f, "decay" to 0.05f, "tone" to 0.72f, "snap" to 0.6f, "level" to 0.37f)),
            mod("bassSeq", ModuleType.SEQ_TECH, 1, 0, mapOf("length" to 16f, "slideTime" to 0.03f, "octave" to 2f, "gateLen" to 0.58f), customData = mapOf("notes" to "9,9,9,9,9,9,9,9,9,9,9,9,0,9,4,9", "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0", "gates" to "0111011101110111", "accents" to "0000000000000000", "slides" to "0000000000000000")),
            mod("bassVco", ModuleType.VCO, 1, 1, mapOf("coarse" to -12f, "fine" to 0f, "fmAmt" to 0f, "pw" to 0.5f, "pwmAmt" to 0f, "drift" to 0.04f)),
            mod("bassEnv", ModuleType.ENV, 1, 2, mapOf("att" to 0.002f, "dec" to 0.12f, "sus" to 0.07f, "rel" to 0.06f, "expDecay" to 1f, "loop" to 0f)),
            mod("bassVcf", ModuleType.VCF, 1, 3, mapOf("cutoff" to 420f, "res" to 0.3f, "cvAmt" to 0.22f, "drive" to 1.6f)),
            mod("bassVca", ModuleType.VCA, 1, 4, mapOf("lvl1" to 0.9f, "bias1" to 0f, "lvl2" to 0f, "bias2" to 0f, "curve" to 0.75f)),
            mod("leadSeq", ModuleType.SEQ_ROLL, 2, 0, mapOf("length" to 16f, "octave" to 3f, "gateLen" to 0.72f), customData = mapOf("steps" to "9,12,14,12,9,7,9,12,9,12,14,15,14,12,9,7")),
            mod("saw1", ModuleType.SUPERSAW, 2, 1, mapOf("waves" to 7f, "detune" to 0.38f, "att" to 0.01f, "dec" to 0.28f, "sus" to 0.45f, "rel" to 0.35f, "gain" to 0.62f)),
            mod("phase1", ModuleType.FX_PHASE, 2, 2, mapOf("rate" to 0.18f, "depth" to 0.55f, "center" to 900f, "feedback" to 0.35f, "mix" to 0.35f)),
            mod("pad1", ModuleType.PAD, 2, 3, mapOf("preset" to 2f, "tune" to -9f, "morph" to 0.45f, "spread" to 0.85f, "level" to 0.36f)),
            mod("mix1", ModuleType.MIX_HEX, 3, 0, mapOf("master" to 0.92f, "l1" to 0.84f, "p1" to 0f, "s1" to 0f, "l2" to 0.52f, "p2" to -0.08f, "s2" to 0.36f, "l3" to 0.4f, "p3" to 0.12f, "s3" to 0.1f, "l4" to 0.6f, "p4" to -0.55f, "s4" to 0.45f, "l5" to 0.6f, "p5" to 0.55f, "s5" to 0.45f, "l6" to 0.44f, "p6" to 0f, "s6" to 0.3f)),
            mod("dly1", ModuleType.FX_DLY1, 3, 1, mapOf("timeL" to 341f, "timeR" to 341f, "feedback" to 0.46f, "pingPong" to 0.85f, "damp" to 6000f, "mix" to 1f)),
            mod("rvb1", ModuleType.FX_RVB1, 3, 2, mapOf("size" to 0.72f, "damp" to 0.45f, "width" to 0.9f, "mix" to 1f)),
            mod("eq1", ModuleType.EQ_COMP, 3, 3, mapOf("lowDb" to 0f, "lMidDb" to -1f, "hMidDb" to 0f, "highDb" to 1f, "threshDb" to -17f, "ratio" to 5f, "attack" to 0.004f, "release" to 0.17f, "makeupDb" to 0.5f)),
            mod("out1", ModuleType.OUT, 3, 4, mapOf("gainDb" to -2.0f, "eqOn" to 1f, "lowDb" to 1f, "midDb" to 0f, "highDb" to 1f, "limiter" to 1f))
        ),
        cables = listOf(
            cab("c1", "drums1", "t1", "kick1", "trig", 1),
            cab("c2", "drums1", "t2", "clap1", "trig", 2),
            cab("c3", "drums1", "t3", "hat1", "trig", 3),
            cab("c4", "clk1", "clk1", "drums1", "clk", 4),
            cab("c5", "clk1", "clk1", "bassSeq", "clk", 5),
            cab("c6", "bassSeq", "cv", "bassVco", "pitch", 6),
            cab("c7", "bassSeq", "gate", "bassEnv", "gate", 7),
            cab("c8", "bassVco", "saw", "bassVcf", "in", 0),
            cab("c9", "bassVco", "sin", "bassVcf", "in", 1),
            cab("c10", "bassEnv", "env", "bassVcf", "cutCv", 2),
            cab("c11", "bassVcf", "lp", "bassVca", "in1", 3),
            cab("c12", "bassEnv", "env", "bassVca", "cv1", 4),
            cab("c13", "bassVca", "out1", "mix1", "in1", 5),
            cab("c14", "clk1", "clk1", "leadSeq", "clk", 6),
            cab("c15", "leadSeq", "cv", "saw1", "cv", 7),
            cab("c16", "leadSeq", "gate", "saw1", "gate", 0),
            cab("c17", "saw1", "outL", "phase1", "inL", 1),
            cab("c18", "saw1", "outR", "phase1", "inR", 2),
            cab("c19", "mix1", "auxSendL", "dly1", "inL", 3),
            cab("c20", "mix1", "auxSendL", "rvb1", "inL", 4),
            cab("c21", "dly1", "outL", "mix1", "auxRetL", 5),
            cab("c22", "rvb1", "outL", "mix1", "auxRetL", 6),
            cab("c23", "mix1", "outL", "eq1", "inL", 7),
            cab("c24", "eq1", "outL", "out1", "inL", 0),
            cab("c25", "mix1", "auxSendR", "dly1", "inR", 1),
            cab("c26", "mix1", "auxSendR", "rvb1", "inR", 2),
            cab("c27", "dly1", "outR", "mix1", "auxRetR", 3),
            cab("c28", "rvb1", "outR", "mix1", "auxRetR", 4),
            cab("c29", "mix1", "outR", "eq1", "inR", 5),
            cab("c30", "eq1", "outR", "out1", "inR", 6),
            cab("c31", "kick1", "out", "eq1", "scIn", 7),
            cab("c32", "kick1", "out", "out1", "inL", 0),
            cab("c33", "kick1", "out", "out1", "inR", 1),
            cab("c34", "clap1", "out", "mix1", "in2", 2),
            cab("c35", "hat1", "out", "mix1", "in3", 3),
            cab("c36", "phase1", "outL", "mix1", "in4", 4),
            cab("c37", "phase1", "outR", "mix1", "in5", 5),
            cab("c38", "pad1", "out", "mix1", "in6", 6)
        ),
        snapshots = listOf(
            RackSnapshot(slotIndex = 0, name = "Breakdown", moduleParams = mapOf("saw1" to mapOf("gain" to 0.45f, "detune" to 0.3f), "pad1" to mapOf("level" to 0.46f), "bassVcf" to mapOf("cutoff" to 300f), "dly1" to mapOf("feedback" to 0.38f))),
            RackSnapshot(slotIndex = 1, name = "Peak Time", moduleParams = mapOf("saw1" to mapOf("gain" to 0.72f, "detune" to 0.45f), "bassVcf" to mapOf("cutoff" to 560f), "dly1" to mapOf("feedback" to 0.58f), "mix1" to mapOf("s4" to 0.6f, "s5" to 0.6f)))
        )
    )

    // 7. Berlin School Hypnosis
    private fun berlinSchoolHypnosis() = RackPatch(
        id = "factory_berlin_school",
        name = "Berlin School Hypnosis",
        description = "116 BPM D-minor sequencer hypnosis: composed 16-step saw/pulse arp, quarter-note D1 bass pulse and soft kick, dotted-8th delay and shimmer sends, slow filter drift.",
        rowCount = 4,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 116f, "run" to 1f, "swing" to 0f, "div1" to 6f, "div2" to 3f, "div3" to 2f, "div4" to 4f, "div5" to 5f, "div6" to 1f)),
            mod("arpSeq", ModuleType.SEQ_ROLL, 0, 1, mapOf("length" to 16f, "octave" to 3f, "gateLen" to 0.66f), customData = mapOf("steps" to "2,5,9,12,14,12,9,5,2,5,9,12,15,14,12,9")),
            mod("arpVco", ModuleType.VCO, 0, 2, mapOf("coarse" to 0f, "fine" to 0f, "fmAmt" to 0f, "pw" to 0.35f, "pwmAmt" to 0.1f, "drift" to 0.1f)),
            mod("arpEnv", ModuleType.ENV, 2, 0, mapOf("att" to 0.004f, "dec" to 0.24f, "sus" to 0.12f, "rel" to 0.16f, "expDecay" to 1f, "loop" to 0f)),
            mod("arpVcf", ModuleType.VCF, 0, 3, mapOf("cutoff" to 750f, "res" to 0.48f, "cvAmt" to 0.3f, "drive" to 1.4f)),
            mod("arpVca", ModuleType.VCA, 0, 4, mapOf("lvl1" to 0.9f, "bias1" to 0f, "lvl2" to 0f, "bias2" to 0f, "curve" to 0.65f)),
            mod("bassSeq", ModuleType.SEQ_TECH, 1, 0, mapOf("length" to 16f, "slideTime" to 0.03f, "octave" to 2f, "gateLen" to 0.7f), customData = mapOf("notes" to "2,2,2,2,2,2,2,2,2,2,2,2,2,2,2,2", "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0", "gates" to "0100010001000101", "accents" to "0000000000000000", "slides" to "0000000000000000")),
            mod("bassVco", ModuleType.VCO, 1, 1, mapOf("coarse" to -12f, "fine" to 0f, "fmAmt" to 0f, "pw" to 0.5f, "pwmAmt" to 0f, "drift" to 0.04f)),
            mod("bassEnv", ModuleType.ENV, 1, 2, mapOf("att" to 0.003f, "dec" to 0.3f, "sus" to 0.2f, "rel" to 0.18f, "expDecay" to 1f, "loop" to 0f)),
            mod("bassVcf", ModuleType.VCF, 1, 3, mapOf("cutoff" to 320f, "res" to 0.25f, "cvAmt" to 0.18f, "drive" to 1.3f)),
            mod("bassVca", ModuleType.VCA, 1, 4, mapOf("lvl1" to 0.8f, "bias1" to 0f, "lvl2" to 0f, "bias2" to 0f, "curve" to 0.65f)),
            mod("kick1", ModuleType.DRUM_VOICE, 2, 1, mapOf("model" to 0f, "tune" to -5f, "decay" to 0.28f, "tone" to 0.42f, "snap" to 0.65f, "level" to 0.55f)),
            mod("lfo1", ModuleType.LFO, 2, 2, mapOf("rate" to 0.06f, "depth" to 1.0f, "bipolar" to 1f)),
            mod("att1", ModuleType.ATT, 2, 3, mapOf("g1" to 0.35f, "o1" to 0f, "g2" to 0f, "o2" to 0f, "g3" to 0f, "o3" to 0f, "g4" to 0f, "o4" to 0f)),
            mod("mix1", ModuleType.MIX_HEX, 3, 0, mapOf("master" to 0.92f, "l1" to 0.72f, "p1" to 0f, "s1" to 0.55f, "l2" to 0.68f, "p2" to 0f, "s2" to 0.05f, "l3" to 0f, "p3" to 0f, "s3" to 0f, "l4" to 0f, "p4" to 0f, "s4" to 0f, "l5" to 0f, "p5" to 0f, "s5" to 0f, "l6" to 0f, "p6" to 0f, "s6" to 0f)),
            mod("dly1", ModuleType.FX_DLY1, 3, 1, mapOf("timeL" to 388f, "timeR" to 388f, "feedback" to 0.55f, "pingPong" to 0.85f, "damp" to 5200f, "mix" to 1f)),
            mod("rvb1", ModuleType.FX_RVB2, 3, 2, mapOf("decay" to 0.9f, "shimmer" to 0.3f, "mod" to 0.45f, "damp" to 6500f, "mix" to 1f)),
            mod("eq1", ModuleType.EQ_COMP, 3, 3, mapOf("lowDb" to 0f, "lMidDb" to -1f, "hMidDb" to 0f, "highDb" to 1f, "threshDb" to -18f, "ratio" to 3f, "attack" to 0.004f, "release" to 0.25f, "makeupDb" to 0f)),
            mod("out1", ModuleType.OUT, 3, 4, mapOf("gainDb" to -2.0f, "eqOn" to 1f, "lowDb" to 1f, "midDb" to 0f, "highDb" to 1f, "limiter" to 1f))
        ),
        cables = listOf(
            cab("c1", "clk1", "clk1", "arpSeq", "clk", 1),
            cab("c2", "arpSeq", "cv", "arpVco", "pitch", 2),
            cab("c3", "arpSeq", "gate", "arpEnv", "gate", 3),
            cab("c4", "arpVco", "saw", "arpVcf", "in", 4),
            cab("c5", "arpVco", "pls", "arpVcf", "in", 5),
            cab("c6", "arpEnv", "env", "arpVcf", "cutCv", 6),
            cab("c7", "arpVcf", "lp", "arpVca", "in1", 7),
            cab("c8", "arpEnv", "env", "arpVca", "cv1", 0),
            cab("c9", "clk1", "clk1", "bassSeq", "clk", 1),
            cab("c10", "bassSeq", "cv", "bassVco", "pitch", 2),
            cab("c11", "bassSeq", "gate", "bassEnv", "gate", 3),
            cab("c12", "bassVco", "saw", "bassVcf", "in", 4),
            cab("c13", "bassVco", "sin", "bassVcf", "in", 5),
            cab("c14", "bassEnv", "env", "bassVcf", "cutCv", 6),
            cab("c15", "bassVcf", "lp", "bassVca", "in1", 7),
            cab("c16", "bassEnv", "env", "bassVca", "cv1", 0),
            cab("c17", "bassVca", "out1", "mix1", "in2", 1),
            cab("c18", "clk1", "clk2", "kick1", "trig", 2),
            cab("c19", "lfo1", "sin", "att1", "in1", 3),
            cab("c20", "att1", "out1", "arpVcf", "cutCv", 4),
            cab("c21", "mix1", "auxSendL", "dly1", "inL", 5),
            cab("c22", "mix1", "auxSendL", "rvb1", "inL", 6),
            cab("c23", "dly1", "outL", "mix1", "auxRetL", 7),
            cab("c24", "rvb1", "outL", "mix1", "auxRetL", 0),
            cab("c25", "mix1", "outL", "eq1", "inL", 1),
            cab("c26", "eq1", "outL", "out1", "inL", 2),
            cab("c27", "mix1", "auxSendR", "dly1", "inR", 3),
            cab("c28", "mix1", "auxSendR", "rvb1", "inR", 4),
            cab("c29", "dly1", "outR", "mix1", "auxRetR", 5),
            cab("c30", "rvb1", "outR", "mix1", "auxRetR", 6),
            cab("c31", "mix1", "outR", "eq1", "inR", 7),
            cab("c32", "eq1", "outR", "out1", "inR", 0),
            cab("c33", "kick1", "out", "eq1", "scIn", 1),
            cab("c34", "kick1", "out", "out1", "inL", 2),
            cab("c35", "kick1", "out", "out1", "inR", 3),
            cab("c36", "arpVca", "out1", "mix1", "in1", 4)
        ),
        snapshots = listOf(
            RackSnapshot(slotIndex = 0, name = "Warm Pulse", moduleParams = mapOf("arpVcf" to mapOf("cutoff" to 620f, "res" to 0.42f), "dly1" to mapOf("feedback" to 0.46f), "rvb1" to mapOf("shimmer" to 0.2f))),
            RackSnapshot(slotIndex = 1, name = "Cosmic Peak", moduleParams = mapOf("arpVcf" to mapOf("cutoff" to 1500f, "res" to 0.62f), "dly1" to mapOf("feedback" to 0.68f), "rvb1" to mapOf("shimmer" to 0.45f), "mix1" to mapOf("s1" to 0.7f)))
        )
    )

    // 8. Dub Techno Chord Stabs
    private fun dubTechnoChordStabs() = RackPatch(
        id = "factory_dub_techno",
        name = "Dub Techno Chord Stabs",
        description = "122 BPM D-minor dub: minor-7th FM chord stabs through a warm filter and a touch of vinyl, dark dotted-8th echo feedback, sparse sub bass, hats and a dry kick.",
        rowCount = 4,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 122f, "run" to 1f, "swing" to 0f, "div1" to 6f, "div2" to 3f, "div3" to 2f, "div4" to 4f, "div5" to 5f, "div6" to 1f)),
            mod("drums1", ModuleType.SEQ_DRUM, 0, 1, mapOf("length" to 16f, "gateLen" to 0.2f), customData = mapOf("r0" to "1000100010001000", "r1" to "1010101010101010", "r2" to "0010001000100010", "r3" to "0000000000000000", "r4" to "0000000000000000", "r5" to "0000000000000000", "r6" to "0000000000000000", "r7" to "0000000000000000")),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -5f, "decay" to 0.34f, "tone" to 0.45f, "snap" to 0.75f, "level" to 0.92f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 3f, "tune" to 0f, "decay" to 0.05f, "tone" to 0.66f, "snap" to 0.55f, "level" to 0.32f)),
            mod("ohat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 4f, "tune" to 0f, "decay" to 0.34f, "tone" to 0.62f, "snap" to 0.55f, "level" to 0.3f)),
            mod("chd1", ModuleType.SEQ_CHORD, 1, 0, mapOf("length" to 4f, "octave" to 3f, "gateLen" to 0.55f), customData = mapOf("roots" to "2,2,5,0", "types" to "3,3,3,3")),
            mod("fm1", ModuleType.FM_OP, 1, 1, mapOf("ratio" to 1.0f, "index" to 1.6f, "feedback" to 0.2f, "decay" to 0.5f, "modEnv" to 0.55f, "level" to 0.5f)),
            mod("fm2", ModuleType.FM_OP, 1, 2, mapOf("ratio" to 1.0f, "index" to 1.6f, "feedback" to 0.2f, "decay" to 0.5f, "modEnv" to 0.55f, "level" to 0.5f)),
            mod("fm3", ModuleType.FM_OP, 1, 3, mapOf("ratio" to 1.0f, "index" to 1.6f, "feedback" to 0.2f, "decay" to 0.5f, "modEnv" to 0.55f, "level" to 0.5f)),
            mod("chdVcf", ModuleType.VCF, 1, 4, mapOf("cutoff" to 950f, "res" to 0.35f, "cvAmt" to 0.2f, "drive" to 1.5f)),
            mod("lfo1", ModuleType.LFO, 1, 5, mapOf("rate" to 0.08f, "depth" to 0.8f, "bipolar" to 1f)),
            mod("bassSeq", ModuleType.SEQ_TECH, 2, 0, mapOf("length" to 16f, "slideTime" to 0.03f, "octave" to 2f, "gateLen" to 0.85f), customData = mapOf("notes" to "2,2,2,2,2,2,2,2,2,2,2,2,2,2,2,2", "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0", "gates" to "1000001000100000", "accents" to "0000000000000000", "slides" to "0000000000000000")),
            mod("bassVco", ModuleType.VCO, 2, 1, mapOf("coarse" to -12f, "fine" to 0f, "fmAmt" to 0f, "pw" to 0.5f, "pwmAmt" to 0f, "drift" to 0.04f)),
            mod("bassEnv", ModuleType.ENV, 2, 2, mapOf("att" to 0.004f, "dec" to 0.4f, "sus" to 0.3f, "rel" to 0.25f, "expDecay" to 1f, "loop" to 0f)),
            mod("bassVcf", ModuleType.VCF, 2, 3, mapOf("cutoff" to 280f, "res" to 0.2f, "cvAmt" to 0.15f, "drive" to 1.2f)),
            mod("bassVca", ModuleType.VCA, 2, 4, mapOf("lvl1" to 0.82f, "bias1" to 0f, "lvl2" to 0f, "bias2" to 0f, "curve" to 0.6f)),
            mod("vinyl1", ModuleType.FX_VINYL, 2, 5, mapOf("crackle" to 0.12f, "hiss" to 0.08f, "wow" to 0.12f, "wear" to 0.2f)),
            mod("mix1", ModuleType.MIX_HEX, 3, 0, mapOf("master" to 0.92f, "l1" to 0.78f, "p1" to 0f, "s1" to 0f, "l2" to 0.34f, "p2" to -0.1f, "s2" to 0.1f, "l3" to 0.32f, "p3" to 0.14f, "s3" to 0.2f, "l4" to 0.66f, "p4" to 0f, "s4" to 0.7f, "l5" to 0f, "p5" to 0f, "s5" to 0f, "l6" to 0f, "p6" to 0f, "s6" to 0f)),
            mod("dly1", ModuleType.FX_DLY1, 3, 1, mapOf("timeL" to 369f, "timeR" to 369f, "feedback" to 0.62f, "pingPong" to 0.85f, "damp" to 2800f, "mix" to 1f)),
            mod("rvb1", ModuleType.FX_RVB1, 3, 2, mapOf("size" to 0.74f, "damp" to 0.5f, "width" to 0.9f, "mix" to 1f)),
            mod("eq1", ModuleType.EQ_COMP, 3, 3, mapOf("lowDb" to 0f, "lMidDb" to -1f, "hMidDb" to 0f, "highDb" to 1f, "threshDb" to -16f, "ratio" to 4f, "attack" to 0.004f, "release" to 0.2f, "makeupDb" to 0.5f)),
            mod("out1", ModuleType.OUT, 3, 4, mapOf("gainDb" to -2.0f, "eqOn" to 1f, "lowDb" to 1f, "midDb" to 0f, "highDb" to 1f, "limiter" to 1f))
        ),
        cables = listOf(
            cab("c1", "drums1", "t1", "kick1", "trig", 1),
            cab("c2", "drums1", "t2", "hat1", "trig", 2),
            cab("c3", "drums1", "t3", "ohat1", "trig", 3),
            cab("c4", "clk1", "clk1", "drums1", "clk", 4),
            cab("c5", "chd1", "cv1", "fm1", "pitch", 5),
            cab("c6", "chd1", "gate", "fm1", "gate", 6),
            cab("c7", "chd1", "cv2", "fm2", "pitch", 7),
            cab("c8", "chd1", "gate", "fm2", "gate", 0),
            cab("c9", "chd1", "cv3", "fm3", "pitch", 1),
            cab("c10", "chd1", "gate", "fm3", "gate", 2),
            cab("c11", "clk1", "clk3", "chd1", "clk", 3),
            cab("c12", "fm1", "out", "chdVcf", "in", 4),
            cab("c13", "fm2", "out", "chdVcf", "in", 5),
            cab("c14", "fm3", "out", "chdVcf", "in", 6),
            cab("c15", "lfo1", "sin", "chdVcf", "cutCv", 7),
            cab("c16", "clk1", "clk1", "bassSeq", "clk", 0),
            cab("c17", "bassSeq", "cv", "bassVco", "pitch", 1),
            cab("c18", "bassSeq", "gate", "bassEnv", "gate", 2),
            cab("c19", "bassVco", "saw", "bassVcf", "in", 3),
            cab("c20", "bassVco", "sin", "bassVcf", "in", 4),
            cab("c21", "bassEnv", "env", "bassVcf", "cutCv", 5),
            cab("c22", "bassVcf", "lp", "bassVca", "in1", 6),
            cab("c23", "bassEnv", "env", "bassVca", "cv1", 7),
            cab("c24", "bassVca", "out1", "mix1", "in1", 0),
            cab("c25", "chdVcf", "lp", "vinyl1", "inL", 1),
            cab("c26", "mix1", "auxSendL", "dly1", "inL", 2),
            cab("c27", "mix1", "auxSendL", "rvb1", "inL", 3),
            cab("c28", "dly1", "outL", "mix1", "auxRetL", 4),
            cab("c29", "rvb1", "outL", "mix1", "auxRetL", 5),
            cab("c30", "mix1", "outL", "eq1", "inL", 6),
            cab("c31", "eq1", "outL", "out1", "inL", 7),
            cab("c32", "mix1", "auxSendR", "dly1", "inR", 0),
            cab("c33", "mix1", "auxSendR", "rvb1", "inR", 1),
            cab("c34", "dly1", "outR", "mix1", "auxRetR", 2),
            cab("c35", "rvb1", "outR", "mix1", "auxRetR", 3),
            cab("c36", "mix1", "outR", "eq1", "inR", 4),
            cab("c37", "eq1", "outR", "out1", "inR", 5),
            cab("c38", "kick1", "out", "eq1", "scIn", 6),
            cab("c39", "kick1", "out", "out1", "inL", 7),
            cab("c40", "kick1", "out", "out1", "inR", 0),
            cab("c41", "hat1", "out", "mix1", "in2", 1),
            cab("c42", "ohat1", "out", "mix1", "in3", 2),
            cab("c43", "vinyl1", "outL", "mix1", "in4", 3)
        ),
        snapshots = listOf(
            RackSnapshot(slotIndex = 0, name = "Deep Dub", moduleParams = mapOf("chdVcf" to mapOf("cutoff" to 750f), "dly1" to mapOf("feedback" to 0.54f), "mix1" to mapOf("s4" to 0.58f))),
            RackSnapshot(slotIndex = 1, name = "Echo Chamber", moduleParams = mapOf("chdVcf" to mapOf("cutoff" to 1400f), "dly1" to mapOf("feedback" to 0.74f), "mix1" to mapOf("s4" to 0.85f)))
        )
    )

    // 9. Euclidean Techno Kit
    private fun euclideanTechnoKit() = RackPatch(
        id = "factory_euclid_techno",
        name = "Euclidean Techno Kit",
        description = "132 BPM G-minor Euclidean kit with rotations that lock to the kick: quarters, backbeat clap, offbeat hats, 5-in-12 metallic polyrhythm, rolling bass and a sparse FM lead in dotted-8th space.",
        rowCount = 4,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 132f, "run" to 1f, "swing" to 0f, "div1" to 6f, "div2" to 3f, "div3" to 2f, "div4" to 4f, "div5" to 5f, "div6" to 1f)),
            mod("euc1", ModuleType.EUCLID, 0, 1, mapOf("s1" to 16f, "f1" to 4f, "r1" to 0f, "s2" to 16f, "f2" to 2f, "r2" to 4f, "s3" to 16f, "f3" to 8f, "r3" to 1f, "s4" to 12f, "f4" to 5f, "r4" to 0f)),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to 0.4f, "decay" to 0.32f, "tone" to 0.55f, "snap" to 0.86f, "level" to 0.95f)),
            mod("clap1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 2f, "tune" to 0f, "decay" to 0.22f, "tone" to 0.58f, "snap" to 0.72f, "level" to 0.55f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to 0f, "decay" to 0.05f, "tone" to 0.72f, "snap" to 0.6f, "level" to 0.38f)),
            mod("metal1", ModuleType.DRUM_VOICE, 0, 5, mapOf("model" to 6f, "tune" to 12f, "decay" to 0.18f, "tone" to 0.65f, "snap" to 0.6f, "level" to 0.32f)),
            mod("bassSeq", ModuleType.SEQ_TECH, 1, 0, mapOf("length" to 16f, "slideTime" to 0.03f, "octave" to 2f, "gateLen" to 0.58f), customData = mapOf("notes" to "7,7,7,7,7,7,10,7,7,7,7,7,5,7,10,7", "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0", "gates" to "0111011101110111", "accents" to "0000000000000000", "slides" to "0000000000000000")),
            mod("bassVco", ModuleType.VCO, 1, 1, mapOf("coarse" to -12f, "fine" to 0f, "fmAmt" to 0f, "pw" to 0.5f, "pwmAmt" to 0f, "drift" to 0.04f)),
            mod("bassEnv", ModuleType.ENV, 1, 2, mapOf("att" to 0.002f, "dec" to 0.12f, "sus" to 0.07f, "rel" to 0.06f, "expDecay" to 1f, "loop" to 0f)),
            mod("bassVcf", ModuleType.VCF, 1, 3, mapOf("cutoff" to 440f, "res" to 0.32f, "cvAmt" to 0.24f, "drive" to 1.8f)),
            mod("bassVca", ModuleType.VCA, 1, 4, mapOf("lvl1" to 0.9f, "bias1" to 0f, "lvl2" to 0f, "bias2" to 0f, "curve" to 0.75f)),
            mod("leadSeq", ModuleType.SEQ_ROLL, 2, 0, mapOf("length" to 16f, "octave" to 3f, "gateLen" to 0.5f), customData = mapOf("steps" to "-1,-1,7,-1,-1,10,-1,-1,-1,-1,12,-1,10,-1,7,-1")),
            mod("fm1", ModuleType.FM_OP, 2, 1, mapOf("ratio" to 2.0f, "index" to 1.8f, "feedback" to 0.2f, "decay" to 0.24f, "modEnv" to 0.65f, "level" to 0.5f)),
            mod("leadVcf", ModuleType.VCF, 2, 2, mapOf("cutoff" to 1100f, "res" to 0.42f, "cvAmt" to 0.25f, "drive" to 1.6f)),
            mod("lfo1", ModuleType.LFO, 2, 3, mapOf("rate" to 0.13f, "depth" to 0.8f, "bipolar" to 1f)),
            mod("mix1", ModuleType.MIX_HEX, 3, 0, mapOf("master" to 0.92f, "l1" to 0.82f, "p1" to 0f, "s1" to 0f, "l2" to 0.52f, "p2" to -0.08f, "s2" to 0.35f, "l3" to 0.4f, "p3" to 0.12f, "s3" to 0.08f, "l4" to 0.34f, "p4" to 0.2f, "s4" to 0.3f, "l5" to 0.54f, "p5" to 0f, "s5" to 0.55f, "l6" to 0f, "p6" to 0f, "s6" to 0f)),
            mod("dly1", ModuleType.FX_DLY1, 3, 1, mapOf("timeL" to 341f, "timeR" to 341f, "feedback" to 0.42f, "pingPong" to 0.85f, "damp" to 4800f, "mix" to 1f)),
            mod("rvb1", ModuleType.FX_RVB1, 3, 2, mapOf("size" to 0.6f, "damp" to 0.45f, "width" to 0.9f, "mix" to 1f)),
            mod("eq1", ModuleType.EQ_COMP, 3, 3, mapOf("lowDb" to 0f, "lMidDb" to -1f, "hMidDb" to 0f, "highDb" to 1f, "threshDb" to -17f, "ratio" to 5f, "attack" to 0.004f, "release" to 0.16f, "makeupDb" to 0.5f)),
            mod("out1", ModuleType.OUT, 3, 4, mapOf("gainDb" to -2.0f, "eqOn" to 1f, "lowDb" to 1f, "midDb" to 0f, "highDb" to 1f, "limiter" to 1f))
        ),
        cables = listOf(
            cab("c1", "clk1", "clk1", "euc1", "clk", 1),
            cab("c2", "euc1", "out1", "kick1", "trig", 2),
            cab("c3", "euc1", "out2", "clap1", "trig", 3),
            cab("c4", "euc1", "out3", "hat1", "trig", 4),
            cab("c5", "euc1", "out4", "metal1", "trig", 5),
            cab("c6", "clk1", "clk1", "bassSeq", "clk", 6),
            cab("c7", "bassSeq", "cv", "bassVco", "pitch", 7),
            cab("c8", "bassSeq", "gate", "bassEnv", "gate", 0),
            cab("c9", "bassVco", "saw", "bassVcf", "in", 1),
            cab("c10", "bassVco", "sin", "bassVcf", "in", 2),
            cab("c11", "bassEnv", "env", "bassVcf", "cutCv", 3),
            cab("c12", "bassVcf", "lp", "bassVca", "in1", 4),
            cab("c13", "bassEnv", "env", "bassVca", "cv1", 5),
            cab("c14", "bassVca", "out1", "mix1", "in1", 6),
            cab("c15", "clk1", "clk1", "leadSeq", "clk", 7),
            cab("c16", "leadSeq", "cv", "fm1", "pitch", 0),
            cab("c17", "leadSeq", "gate", "fm1", "gate", 1),
            cab("c18", "fm1", "out", "leadVcf", "in", 2),
            cab("c19", "lfo1", "sin", "leadVcf", "cutCv", 3),
            cab("c20", "mix1", "auxSendL", "dly1", "inL", 4),
            cab("c21", "mix1", "auxSendL", "rvb1", "inL", 5),
            cab("c22", "dly1", "outL", "mix1", "auxRetL", 6),
            cab("c23", "rvb1", "outL", "mix1", "auxRetL", 7),
            cab("c24", "mix1", "outL", "eq1", "inL", 0),
            cab("c25", "eq1", "outL", "out1", "inL", 1),
            cab("c26", "mix1", "auxSendR", "dly1", "inR", 2),
            cab("c27", "mix1", "auxSendR", "rvb1", "inR", 3),
            cab("c28", "dly1", "outR", "mix1", "auxRetR", 4),
            cab("c29", "rvb1", "outR", "mix1", "auxRetR", 5),
            cab("c30", "mix1", "outR", "eq1", "inR", 6),
            cab("c31", "eq1", "outR", "out1", "inR", 7),
            cab("c32", "kick1", "out", "eq1", "scIn", 0),
            cab("c33", "kick1", "out", "out1", "inL", 1),
            cab("c34", "kick1", "out", "out1", "inR", 2),
            cab("c35", "clap1", "out", "mix1", "in2", 3),
            cab("c36", "hat1", "out", "mix1", "in3", 4),
            cab("c37", "metal1", "out", "mix1", "in4", 5),
            cab("c38", "leadVcf", "lp", "mix1", "in5", 6)
        ),
        snapshots = listOf(
            RackSnapshot(slotIndex = 0, name = "Locked Groove", moduleParams = mapOf("bassVcf" to mapOf("cutoff" to 380f), "dly1" to mapOf("feedback" to 0.34f))),
            RackSnapshot(slotIndex = 1, name = "Polyrhythm Peak", moduleParams = mapOf("bassVcf" to mapOf("cutoff" to 620f, "res" to 0.45f), "dly1" to mapOf("feedback" to 0.56f), "mix1" to mapOf("l4" to 0.44f, "s5" to 0.7f)))
        )
    )

    // 10. West-Coast Buchla Plucks
    private fun westCoastBuchlaPlucks() = RackPatch(
        id = "factory_poly_pluck_wt",
        name = "West-Coast Buchla Plucks",
        description = "Self-playing D-major-pentatonic Karplus plucks (random gate actually patched) over a wavetable voice an octave below, MATHS function modulation, D2 sine anchor, granular + shimmer sends.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 114f, "run" to 1f, "swing" to 0f, "div1" to 4f, "div2" to 2f, "div3" to 2f, "div4" to 4f, "div5" to 5f, "div6" to 1f)),
            mod("rand1", ModuleType.SEQ_RAND, 0, 1, mapOf("lock" to 0.88f, "length" to 8f, "range" to 1.4f, "density" to 0.55f)),
            mod("quant1", ModuleType.QUANT, 0, 2, mapOf("scale" to 7f, "root" to 2f, "octave" to 0f)),
            mod("pluck1", ModuleType.PLUCK, 0, 3, mapOf("engine" to 0f, "structure" to 0.32f, "brightness" to 0.62f, "damping" to 0.62f, "position" to 0.28f, "gain" to 0.8f)),
            mod("maths1", ModuleType.MATHS, 0, 4, mapOf("rise1" to 0.08f, "fall1" to 0.9f, "curve1" to 0.65f, "cycle1" to 0f, "att2" to 0.4f, "att3" to -0.3f, "rise4" to 0.4f, "fall4" to 1.6f, "curve4" to 0.55f, "cycle4" to 1f)),
            mod("wt1", ModuleType.WT_VCO, 1, 0, mapOf("bank" to 5f, "pos" to 0.18f, "coarse" to -12f, "fine" to 0f, "fold" to 0.22f, "subLvl" to 0.18f)),
            mod("wtEnv", ModuleType.ENV, 1, 1, mapOf("att" to 0.01f, "dec" to 0.5f, "sus" to 0.25f, "rel" to 0.8f, "expDecay" to 1f, "loop" to 0f)),
            mod("wtVca", ModuleType.VCA, 1, 2, mapOf("lvl1" to 0.85f, "bias1" to 0f, "lvl2" to 0f, "bias2" to 0f, "curve" to 0.55f)),
            mod("sin1", ModuleType.SIN, 1, 3, mapOf("freq" to 73.42f, "fine" to 0f, "level" to 0.32f)),
            mod("att1", ModuleType.ATT, 1, 4, mapOf("g1" to 0.18f, "o1" to 0f, "g2" to 0.25f, "o2" to 0f, "g3" to 0f, "o3" to 0f, "g4" to 0f, "o4" to 0f)),
            mod("mix1", ModuleType.MIX_HEX, 2, 0, mapOf("master" to 0.92f, "l1" to 0.68f, "p1" to -0.35f, "s1" to 0.55f, "l2" to 0.68f, "p2" to 0.35f, "s2" to 0.55f, "l3" to 0.5f, "p3" to 0.15f, "s3" to 0.45f, "l4" to 0.5f, "p4" to 0f, "s4" to 0.1f, "l5" to 0f, "p5" to 0f, "s5" to 0f, "l6" to 0f, "p6" to 0f, "s6" to 0f)),
            mod("dly1", ModuleType.FX_GRAIN, 2, 1, mapOf("size" to 0.18f, "density" to 0.65f, "pitch" to 12f, "spread" to 0.7f, "freeze" to 0f, "mix" to 1f)),
            mod("rvb1", ModuleType.FX_RVB2, 2, 2, mapOf("decay" to 0.88f, "shimmer" to 0.3f, "mod" to 0.45f, "damp" to 6500f, "mix" to 1f)),
            mod("eq1", ModuleType.EQ_COMP, 2, 3, mapOf("lowDb" to 0f, "lMidDb" to -1f, "hMidDb" to 0f, "highDb" to 1f, "threshDb" to -20f, "ratio" to 2f, "attack" to 0.004f, "release" to 0.3f, "makeupDb" to 0f)),
            mod("out1", ModuleType.OUT, 2, 4, mapOf("gainDb" to -2.0f, "eqOn" to 1f, "lowDb" to 1f, "midDb" to 0f, "highDb" to 1f, "limiter" to 1f))
        ),
        cables = listOf(
            cab("c1", "clk1", "clk1", "rand1", "clk", 1),
            cab("c2", "clk1", "clk2", "maths1", "trig1", 2),
            cab("c3", "rand1", "cv", "quant1", "in1", 3),
            cab("c4", "quant1", "out1", "pluck1", "pitch", 4),
            cab("c5", "rand1", "gate", "pluck1", "strum", 5),
            cab("c6", "quant1", "out1", "wt1", "pitch", 6),
            cab("c7", "rand1", "gate", "wtEnv", "gate", 7),
            cab("c8", "wt1", "out", "wtVca", "in1", 0),
            cab("c9", "wtEnv", "env", "wtVca", "cv1", 1),
            cab("c10", "maths1", "ch1", "att1", "in1", 2),
            cab("c11", "att1", "out1", "wt1", "posCv", 3),
            cab("c12", "maths1", "ch4", "att1", "in2", 4),
            cab("c13", "att1", "out2", "pluck1", "brightCv", 5),
            cab("c14", "mix1", "auxSendL", "dly1", "inL", 6),
            cab("c15", "mix1", "auxSendL", "rvb1", "inL", 7),
            cab("c16", "dly1", "outL", "mix1", "auxRetL", 0),
            cab("c17", "rvb1", "outL", "mix1", "auxRetL", 1),
            cab("c18", "mix1", "outL", "eq1", "inL", 2),
            cab("c19", "eq1", "outL", "out1", "inL", 3),
            cab("c20", "mix1", "auxSendR", "dly1", "inR", 4),
            cab("c21", "mix1", "auxSendR", "rvb1", "inR", 5),
            cab("c22", "dly1", "outR", "mix1", "auxRetR", 6),
            cab("c23", "rvb1", "outR", "mix1", "auxRetR", 7),
            cab("c24", "mix1", "outR", "eq1", "inR", 0),
            cab("c25", "eq1", "outR", "out1", "inR", 1),
            cab("c26", "pluck1", "outL", "mix1", "in1", 2),
            cab("c27", "pluck1", "outR", "mix1", "in2", 3),
            cab("c28", "wtVca", "out1", "mix1", "in3", 4),
            cab("c29", "sin1", "out", "mix1", "in4", 5)
        ),
        snapshots = listOf(
            RackSnapshot(slotIndex = 0, name = "Woody Pluck", moduleParams = mapOf("pluck1" to mapOf("structure" to 0.24f, "brightness" to 0.52f, "damping" to 0.55f), "wt1" to mapOf("pos" to 0.12f, "fold" to 0.14f), "rvb1" to mapOf("shimmer" to 0.2f))),
            RackSnapshot(slotIndex = 1, name = "Crystal Shimmer", moduleParams = mapOf("pluck1" to mapOf("structure" to 0.6f, "brightness" to 0.82f, "damping" to 0.75f), "wt1" to mapOf("pos" to 0.55f, "fold" to 0.45f), "rvb1" to mapOf("shimmer" to 0.45f), "dly1" to mapOf("size" to 0.26f, "density" to 0.8f)))
        )
    )

    // 11. Floating Ambient Shimmer
    private fun floatingAmbientShimmer() = RackPatch(
        id = "factory_aquarium_dream",
        name = "Floating Ambient Shimmer",
        description = "Generative D-major-pentatonic fish plucks over two tuned pads (D and A), water noise and a D1 sine anchor, through granular and shimmer sends with a whisper of vinyl.",
        rowCount = 3,
        modules = listOf(
            mod("fish1", ModuleType.SEQ_FISH, 0, 0, mapOf("fishCount" to 5f, "speed" to 0.55f, "octave" to 4f, "mode" to 0f)),
            mod("quant1", ModuleType.QUANT, 0, 1, mapOf("scale" to 7f, "root" to 2f, "octave" to 0f)),
            mod("pluck1", ModuleType.PLUCK, 0, 2, mapOf("engine" to 1f, "structure" to 0.4f, "brightness" to 0.7f, "damping" to 0.72f, "position" to 0.3f, "gain" to 0.72f)),
            mod("pad1", ModuleType.PAD, 0, 3, mapOf("preset" to 1f, "tune" to -4f, "morph" to 0.38f, "spread" to 0.85f, "level" to 0.4f)),
            mod("noise1", ModuleType.NOISE, 0, 4, mapOf("whiteLvl" to 0f, "pinkLvl" to 0.18f, "brownLvl" to 0.25f, "waterLvl" to 0.35f)),
            mod("lfo1", ModuleType.LFO, 1, 0, mapOf("rate" to 0.05f, "depth" to 1.2f, "bipolar" to 1f)),
            mod("att1", ModuleType.ATT, 1, 1, mapOf("g1" to 0.3f, "o1" to 0f, "g2" to 0f, "o2" to 0f, "g3" to 0f, "o3" to 0f, "g4" to 0f, "o4" to 0f)),
            mod("sin1", ModuleType.SIN, 1, 2, mapOf("freq" to 36.71f, "fine" to 0f, "level" to 0.28f)),
            mod("pad2", ModuleType.PAD, 1, 3, mapOf("preset" to 29f, "tune" to 0f, "morph" to 0.45f, "spread" to 0.8f, "level" to 0.34f)),
            mod("notes1", ModuleType.NOTES, 1, 4, mapOf("n1" to 57f, "n2" to 62f, "n3" to 66f, "n4" to 69f)),
            mod("vinyl1", ModuleType.FX_VINYL, 1, 5, mapOf("crackle" to 0.07f, "hiss" to 0.05f, "wow" to 0.1f, "wear" to 0.12f)),
            mod("mix1", ModuleType.MIX_HEX, 2, 0, mapOf("master" to 0.92f, "l1" to 0.55f, "p1" to -0.35f, "s1" to 0.6f, "l2" to 0.55f, "p2" to 0.35f, "s2" to 0.6f, "l3" to 0.5f, "p3" to -0.55f, "s3" to 0.4f, "l4" to 0.5f, "p4" to 0.55f, "s4" to 0.4f, "l5" to 0.46f, "p5" to 0f, "s5" to 0.35f, "l6" to 0.5f, "p6" to 0f, "s6" to 0.1f)),
            mod("dly1", ModuleType.FX_GRAIN, 2, 1, mapOf("size" to 0.22f, "density" to 0.65f, "pitch" to 12f, "spread" to 0.7f, "freeze" to 0f, "mix" to 1f)),
            mod("rvb1", ModuleType.FX_RVB2, 2, 2, mapOf("decay" to 0.92f, "shimmer" to 0.3f, "mod" to 0.45f, "damp" to 6500f, "mix" to 1f)),
            mod("eq1", ModuleType.EQ_COMP, 2, 3, mapOf("lowDb" to 0f, "lMidDb" to -1f, "hMidDb" to 0f, "highDb" to 1f, "threshDb" to -20f, "ratio" to 2f, "attack" to 0.004f, "release" to 0.3f, "makeupDb" to 0f)),
            mod("out1", ModuleType.OUT, 2, 4, mapOf("gainDb" to -2.0f, "eqOn" to 1f, "lowDb" to 1f, "midDb" to 0f, "highDb" to 1f, "limiter" to 1f))
        ),
        cables = listOf(
            cab("c1", "fish1", "cv", "quant1", "in1", 1),
            cab("c2", "quant1", "out1", "pluck1", "pitch", 2),
            cab("c3", "fish1", "gate", "pluck1", "strum", 3),
            cab("c4", "fish1", "xCv", "pad1", "morph", 4),
            cab("c5", "notes1", "n1", "pad2", "cv", 5),
            cab("c6", "lfo1", "sin", "att1", "in1", 6),
            cab("c7", "att1", "out1", "pad2", "morph", 7),
            cab("c8", "pad2", "out", "vinyl1", "inL", 0),
            cab("c9", "noise1", "water", "vinyl1", "inL", 1),
            cab("c10", "mix1", "auxSendL", "dly1", "inL", 2),
            cab("c11", "mix1", "auxSendL", "rvb1", "inL", 3),
            cab("c12", "dly1", "outL", "mix1", "auxRetL", 4),
            cab("c13", "rvb1", "outL", "mix1", "auxRetL", 5),
            cab("c14", "mix1", "outL", "eq1", "inL", 6),
            cab("c15", "eq1", "outL", "out1", "inL", 7),
            cab("c16", "mix1", "auxSendR", "dly1", "inR", 0),
            cab("c17", "mix1", "auxSendR", "rvb1", "inR", 1),
            cab("c18", "dly1", "outR", "mix1", "auxRetR", 2),
            cab("c19", "rvb1", "outR", "mix1", "auxRetR", 3),
            cab("c20", "mix1", "outR", "eq1", "inR", 4),
            cab("c21", "eq1", "outR", "out1", "inR", 5),
            cab("c22", "pluck1", "outL", "mix1", "in1", 6),
            cab("c23", "pluck1", "outR", "mix1", "in2", 7),
            cab("c24", "pad1", "outL", "mix1", "in3", 0),
            cab("c25", "pad1", "outR", "mix1", "in4", 1),
            cab("c26", "vinyl1", "outL", "mix1", "in5", 2),
            cab("c27", "sin1", "out", "mix1", "in6", 3)
        ),
        snapshots = listOf(
            RackSnapshot(slotIndex = 0, name = "Still Water", moduleParams = mapOf("pad1" to mapOf("morph" to 0.28f, "level" to 0.34f), "rvb1" to mapOf("shimmer" to 0.22f), "dly1" to mapOf("size" to 0.16f, "density" to 0.5f))),
            RackSnapshot(slotIndex = 1, name = "Shimmer Cathedral", moduleParams = mapOf("pad1" to mapOf("morph" to 0.6f, "level" to 0.46f), "rvb1" to mapOf("shimmer" to 0.5f), "dly1" to mapOf("size" to 0.3f, "density" to 0.85f), "mix1" to mapOf("s1" to 0.75f, "s2" to 0.75f)))
        )
    )

    // 12. 8-Voice Poly MIDI Studio
    private fun polyMidiSynth() = RackPatch(
        id = "factory_poly_midi",
        name = "8-Voice Poly MIDI Studio",
        description = "Play it: MIDI:POLY poly cables drive a wavetable voice (velocity to filter, LFO morph/fold), a supersaw layer and a pluck layer, with delay/reverb sends. Morph between layers.",
        rowCount = 3,
        modules = listOf(
            mod("poly1", ModuleType.MIDI_POLY, 0, 0, mapOf("channel" to 0f, "mode" to 0f, "detune" to 0.08f, "voices" to 8f)),
            mod("wt1", ModuleType.WT_VCO, 0, 1, mapOf("bank" to 0f, "pos" to 0.32f, "coarse" to 0f, "fine" to 0f, "fold" to 0.12f, "subLvl" to 0.28f)),
            mod("wtEnv", ModuleType.ENV, 0, 2, mapOf("att" to 0.008f, "dec" to 0.45f, "sus" to 0.62f, "rel" to 0.7f, "expDecay" to 1f, "loop" to 0f)),
            mod("wtVcf", ModuleType.VCF, 0, 3, mapOf("cutoff" to 1600f, "res" to 0.32f, "cvAmt" to 0.18f, "drive" to 1.4f)),
            mod("wtVca", ModuleType.VCA, 0, 4, mapOf("lvl1" to 0.9f, "bias1" to 0f, "lvl2" to 0f, "bias2" to 0f, "curve" to 0.55f)),
            mod("lfo1", ModuleType.LFO, 0, 5, mapOf("rate" to 0.12f, "depth" to 1.2f, "bipolar" to 1f)),
            mod("saw1", ModuleType.SUPERSAW, 1, 0, mapOf("waves" to 7f, "detune" to 0.36f, "att" to 0.02f, "dec" to 0.5f, "sus" to 0.65f, "rel" to 0.8f, "gain" to 0.5f)),
            mod("pluck1", ModuleType.PLUCK, 1, 1, mapOf("engine" to 0f, "structure" to 0.35f, "brightness" to 0.66f, "damping" to 0.66f, "position" to 0.26f, "gain" to 0.7f)),
            mod("label1", ModuleType.LABEL, 1, 2, customData = mapOf("title" to "PLAY ME", "body" to "BLE/USB MIDI or on-screen KEYS. Morph S1 wavetable -> S2 supersaw + pluck.")),
            mod("mix1", ModuleType.MIX_HEX, 2, 0, mapOf("master" to 0.92f, "l1" to 0.68f, "p1" to 0f, "s1" to 0.35f, "l2" to 0.42f, "p2" to -0.55f, "s2" to 0.45f, "l3" to 0.42f, "p3" to 0.55f, "s3" to 0.45f, "l4" to 0.5f, "p4" to -0.35f, "s4" to 0.5f, "l5" to 0.5f, "p5" to 0.35f, "s5" to 0.5f, "l6" to 0f, "p6" to 0f, "s6" to 0f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 1, mapOf("timeL" to 380f, "timeR" to 380f, "feedback" to 0.38f, "pingPong" to 0.85f, "damp" to 6500f, "mix" to 1f)),
            mod("rvb1", ModuleType.FX_RVB1, 2, 2, mapOf("size" to 0.7f, "damp" to 0.45f, "width" to 0.9f, "mix" to 1f)),
            mod("eq1", ModuleType.EQ_COMP, 2, 3, mapOf("lowDb" to 0f, "lMidDb" to -1f, "hMidDb" to 0f, "highDb" to 1f, "threshDb" to -20f, "ratio" to 2f, "attack" to 0.004f, "release" to 0.3f, "makeupDb" to 0f)),
            mod("out1", ModuleType.OUT, 2, 4, mapOf("gainDb" to -2.0f, "eqOn" to 1f, "lowDb" to 1f, "midDb" to 0f, "highDb" to 1f, "limiter" to 1f))
        ),
        cables = listOf(
            cab("c1", "poly1", "polyCv", "wt1", "pitch", 1),
            cab("c2", "poly1", "polyGate", "wtEnv", "gate", 2),
            cab("c3", "poly1", "polyVel", "wtVcf", "cutCv", 3),
            cab("c4", "wt1", "out", "wtVcf", "in", 4),
            cab("c5", "wtVcf", "lp", "wtVca", "in1", 5),
            cab("c6", "wtEnv", "env", "wtVca", "cv1", 6),
            cab("c7", "lfo1", "sin", "wt1", "posCv", 7),
            cab("c8", "lfo1", "tri", "wt1", "foldCv", 0),
            cab("c9", "poly1", "polyCv", "saw1", "cv", 1),
            cab("c10", "poly1", "polyGate", "saw1", "gate", 2),
            cab("c11", "poly1", "polyCv", "pluck1", "pitch", 3),
            cab("c12", "poly1", "polyGate", "pluck1", "strum", 4),
            cab("c13", "mix1", "auxSendL", "dly1", "inL", 5),
            cab("c14", "mix1", "auxSendL", "rvb1", "inL", 6),
            cab("c15", "dly1", "outL", "mix1", "auxRetL", 7),
            cab("c16", "rvb1", "outL", "mix1", "auxRetL", 0),
            cab("c17", "mix1", "outL", "eq1", "inL", 1),
            cab("c18", "eq1", "outL", "out1", "inL", 2),
            cab("c19", "mix1", "auxSendR", "dly1", "inR", 3),
            cab("c20", "mix1", "auxSendR", "rvb1", "inR", 4),
            cab("c21", "dly1", "outR", "mix1", "auxRetR", 5),
            cab("c22", "rvb1", "outR", "mix1", "auxRetR", 6),
            cab("c23", "mix1", "outR", "eq1", "inR", 7),
            cab("c24", "eq1", "outR", "out1", "inR", 0),
            cab("c25", "wtVca", "out1", "mix1", "in1", 1),
            cab("c26", "saw1", "outL", "mix1", "in2", 2),
            cab("c27", "saw1", "outR", "mix1", "in3", 3),
            cab("c28", "pluck1", "outL", "mix1", "in4", 4),
            cab("c29", "pluck1", "outR", "mix1", "in5", 5)
        ),
        snapshots = listOf(
            RackSnapshot(slotIndex = 0, name = "Wavetable Keys", moduleParams = mapOf("mix1" to mapOf("l1" to 0.78f, "l2" to 0.22f, "l3" to 0.22f, "l4" to 0.3f, "l5" to 0.3f), "wt1" to mapOf("pos" to 0.25f, "fold" to 0.08f))),
            RackSnapshot(slotIndex = 1, name = "Supersaw + Pluck", moduleParams = mapOf("mix1" to mapOf("l1" to 0.4f, "l2" to 0.62f, "l3" to 0.62f, "l4" to 0.62f, "l5" to 0.62f), "wt1" to mapOf("pos" to 0.6f, "fold" to 0.3f), "saw1" to mapOf("detune" to 0.45f)))
        )
    )

    // 13. Clean Studio Skiff
    private fun cleanStudioSkiff() = RackPatch(
        id = "factory_clean_skiff",
        name = "Clean Studio Skiff",
        description = "Minimal blank Eurorack case: MIDI I/O, master clock (16ths / quarters / half notes), macro knobs and master out - start patching from scratch.",
        rowCount = 2,
        modules = listOf(
            mod("midi1", ModuleType.MIDI, 0, 0, mapOf("inChannel" to 0f, "outChannel" to 1f, "bendEnable" to 1f, "bendRange" to 2f)),
            mod("clk1", ModuleType.CLOCK, 0, 1, mapOf("bpm" to 124f, "run" to 1f, "swing" to 0f, "div1" to 6f, "div2" to 3f, "div3" to 2f, "div4" to 4f, "div5" to 5f, "div6" to 1f)),
            mod("knobs1", ModuleType.KNOBS, 0, 2, mapOf("k1" to 0f, "k2" to 0f, "k3" to 0f, "k4" to 0f)),
            mod("label1", ModuleType.LABEL, 1, 0, customData = mapOf("title" to "BLANK SKIFF", "body" to "Tap + MODULE to add oscillators, sequencers, FX and meters. CLK1=16ths, CLK2=quarters, CLK3=half notes. Tap any jack to patch.")),
            mod("out1", ModuleType.OUT, 1, 1, mapOf("gainDb" to 0f, "eqOn" to 0f, "lowDb" to 0f, "midDb" to 0f, "highDb" to 0f, "limiter" to 1f))
        ),
        cables = emptyList()
    )
}
