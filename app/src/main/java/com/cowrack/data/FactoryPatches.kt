package com.cowrack.data

import com.cowrack.model.ModuleInstance
import com.cowrack.model.ModuleType
import com.cowrack.model.PatchCable
import com.cowrack.model.RackPatch
import com.cowrack.model.RackSnapshot

object FactoryPatches {

    val ALL: List<RackPatch> by lazy {
        listOf(
            psytrance(),
            darkPsyFm(),
            acidTechno303(),
            industrialTechno(),
            dubMinimalTechno(),
            melodicTechnoTrance(),
            westCoastIdm(),
            ambientShimmer()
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

    // 1. Psytrance (138 BPM) — Classic K-B-B-B rolling bassline + tight psy kick
    private fun psytrance() = RackPatch(
        id = "factory_psytrance",
        name = "Psytrance (138 BPM)",
        description = "Tight psy kick + real K-B-B-B rolling 16th saw bassline with snappy filter envelope & subtle stereo delay. Lean 10-module rack.",
        rowCount = 2,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 138f, "div1" to 6f, "div2" to 4f)),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 1, mapOf("model" to 0f, "tune" to -1f, "decay" to 0.22f, "snap" to 0.95f, "level" to 1.05f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 0, 2,
                mapOf("octave" to 1f, "slideTime" to 0.015f),
                customData = mapOf(
                    "notes" to "0,0,0,0,0,0,0,0,0,0,0,0,3,3,2,0",
                    "gates" to "0111011101110111",
                    "accents" to "0001000100010010",
                    "slides" to "0000000000000000"
                )
            ),
            mod("vco1", ModuleType.VCO, 0, 3, mapOf("coarse" to -24f, "fmAmt" to 0.04f)),
            mod("env1", ModuleType.ENV, 0, 4, mapOf("att" to 0.002f, "dec" to 0.12f, "sus" to 0.04f, "rel" to 0.06f)),
            mod("vcf1", ModuleType.VCF, 1, 0, mapOf("cutoff" to 460f, "res" to 0.38f, "cvAmt" to 0.88f, "drive" to 1.6f)),
            mod("vca1", ModuleType.VCA, 1, 1, mapOf("lvl1" to 0.94f, "curve" to 0.88f)),
            mod("mix1", ModuleType.MIX_4, 1, 2, mapOf("l1" to 0.88f, "l2" to 0.88f, "l3" to 0.96f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 3, mapOf("timeL" to 163f, "timeR" to 326f, "feedback" to 0.34f, "mix" to 0.14f)),
            mod("out1", ModuleType.OUT, 1, 4, mapOf("gainDb" to -1.0f))
        ),
        cables = listOf(
            cab("p1", "clk1", "clk1", "seq1", "clk", 4),
            cab("p2", "clk1", "clk2", "kick1", "trig", 2),
            cab("p3", "seq1", "cv", "vco1", "pitch", 1),
            cab("p4", "seq1", "gate", "env1", "gate", 2),
            cab("p5", "vco1", "saw", "vcf1", "in", 0),
            cab("p6", "env1", "env", "vcf1", "cutCv", 3),
            cab("p7", "vcf1", "lp", "vca1", "in1", 0),
            cab("p8", "env1", "env", "vca1", "cv1", 3),
            cab("p9", "vca1", "out1", "dly1", "inL", 0),
            cab("p10", "vca1", "out1", "dly1", "inR", 5),
            cab("p11", "dly1", "outL", "mix1", "in1", 0),
            cab("p12", "dly1", "outR", "mix1", "in2", 5),
            cab("p13", "kick1", "out", "mix1", "in3", 6),
            cab("p14", "mix1", "outL", "out1", "inL", 0),
            cab("p15", "mix1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Tight Gallop",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 440f, "res" to 0.34f, "drive" to 1.5f),
                    "env1" to mapOf("dec" to 0.11f, "sus" to 0.03f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Filter Open",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 2100f, "res" to 0.68f, "drive" to 2.8f),
                    "env1" to mapOf("dec" to 0.22f, "sus" to 0.16f)
                )
            )
        )
    )

    // 2. Dark Psy FM (145 BPM) — Punchy kick + Euclidean FM squelch lead
    private fun darkPsyFm() = RackPatch(
        id = "factory_dark_psy_fm",
        name = "Dark Psy FM (145 BPM)",
        description = "145 BPM dark/forest psytrance with punchy kick, quantized FM squelch lead, resonant bandpass sweep & psychedelic ping-pong delay.",
        rowCount = 2,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 145f, "div1" to 6f, "div2" to 4f)),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 1, mapOf("model" to 0f, "tune" to -1f, "decay" to 0.20f, "snap" to 0.98f, "level" to 1.05f)),
            mod("rand1", ModuleType.SEQ_RAND, 0, 2, mapOf("lock" to 0.72f, "range" to 2.4f)),
            mod("quant1", ModuleType.QUANT, 0, 3, mapOf("scale" to 8f, "octave" to 1f)),
            mod("fm1", ModuleType.FM_OP, 0, 4, mapOf("ratio" to 3.0f, "index" to 2.9f, "decay" to 0.16f)),
            mod("lfo1", ModuleType.LFO, 1, 0, mapOf("rate" to 2.6f, "depth" to 1.8f)),
            mod("vcf1", ModuleType.VCF, 1, 1, mapOf("cutoff" to 1250f, "res" to 0.78f, "cvAmt" to 0.85f, "drive" to 3.1f)),
            mod("mix1", ModuleType.MIX_4, 1, 2, mapOf("l1" to 0.82f, "l2" to 0.82f, "l3" to 0.98f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 3, mapOf("timeL" to 155f, "timeR" to 233f, "feedback" to 0.56f, "mix" to 0.42f)),
            mod("out1", ModuleType.OUT, 1, 4, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("d1", "clk1", "clk1", "rand1", "clk", 4),
            cab("d2", "clk1", "clk2", "kick1", "trig", 2),
            cab("d3", "rand1", "cv", "quant1", "in1", 1),
            cab("d4", "quant1", "out1", "fm1", "pitch", 1),
            cab("d5", "clk1", "clk1", "fm1", "gate", 2),
            cab("d6", "fm1", "out", "vcf1", "in", 0),
            cab("d7", "lfo1", "sin", "vcf1", "cutCv", 3),
            cab("d8", "vcf1", "bp", "dly1", "inL", 0),
            cab("d9", "vcf1", "bp", "dly1", "inR", 5),
            cab("d10", "dly1", "outL", "mix1", "in1", 0),
            cab("d11", "dly1", "outR", "mix1", "in2", 5),
            cab("d12", "kick1", "out", "mix1", "in3", 6),
            cab("d13", "mix1", "outL", "out1", "inL", 0),
            cab("d14", "mix1", "outR", "out1", "inR", 5)
        )
    )

    // 3. Acid Techno 303 (132 BPM) — Classic squelchy TB-303 line + punchy kick
    private fun acidTechno303() = RackPatch(
        id = "factory_acid_303",
        name = "Acid Techno 303 (132 BPM)",
        description = "132 BPM punchy analog kick + classic accented & slided 303 acid line into screaming overdriven ZDF filter & delay.",
        rowCount = 2,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 132f, "div1" to 6f, "div2" to 4f)),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 1, mapOf("model" to 0f, "decay" to 0.34f, "snap" to 0.88f, "level" to 1.0f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 0, 2,
                mapOf("octave" to 2f, "slideTime" to 0.065f),
                customData = mapOf(
                    "notes" to "0,0,12,0,3,0,7,10,0,12,0,7,5,3,0,10",
                    "gates" to "1110111110111101",
                    "accents" to "1000011000100010",
                    "slides" to "0010000100100000"
                )
            ),
            mod("vco1", ModuleType.VCO, 0, 3, mapOf("coarse" to -12f, "fmAmt" to 0.12f)),
            mod("env1", ModuleType.ENV, 0, 4, mapOf("att" to 0.003f, "dec" to 0.24f, "sus" to 0.10f, "rel" to 0.12f)),
            mod("vcf1", ModuleType.VCF, 1, 0, mapOf("cutoff" to 440f, "res" to 0.72f, "cvAmt" to 0.84f, "drive" to 2.6f)),
            mod("vca1", ModuleType.VCA, 1, 1, mapOf("lvl1" to 0.90f, "curve" to 0.80f)),
            mod("mix1", ModuleType.MIX_4, 1, 2, mapOf("l1" to 0.86f, "l2" to 0.86f, "l3" to 0.94f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 3, mapOf("timeL" to 227f, "timeR" to 341f, "feedback" to 0.40f, "mix" to 0.26f)),
            mod("out1", ModuleType.OUT, 1, 4, mapOf("gainDb" to -1.0f))
        ),
        cables = listOf(
            cab("a1", "clk1", "clk1", "seq1", "clk", 4),
            cab("a2", "clk1", "clk2", "kick1", "trig", 2),
            cab("a3", "seq1", "cv", "vco1", "pitch", 1),
            cab("a4", "seq1", "gate", "env1", "gate", 2),
            cab("a5", "vco1", "saw", "vcf1", "in", 0),
            cab("a6", "env1", "env", "vcf1", "cutCv", 3),
            cab("a7", "seq1", "accent", "vcf1", "resCv", 6),
            cab("a8", "vcf1", "lp", "vca1", "in1", 0),
            cab("a9", "env1", "env", "vca1", "cv1", 3),
            cab("a10", "vca1", "out1", "dly1", "inL", 0),
            cab("a11", "vca1", "out1", "dly1", "inR", 5),
            cab("a12", "dly1", "outL", "mix1", "in1", 0),
            cab("a13", "dly1", "outR", "mix1", "in2", 5),
            cab("a14", "kick1", "out", "mix1", "in3", 6),
            cab("a15", "mix1", "outL", "out1", "inL", 0),
            cab("a16", "mix1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Tight Acid",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 440f, "res" to 0.70f, "drive" to 2.2f),
                    "env1" to mapOf("dec" to 0.20f, "sus" to 0.08f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Scream 303",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 2300f, "res" to 0.88f, "drive" to 3.9f),
                    "env1" to mapOf("dec" to 0.48f, "sus" to 0.36f)
                )
            )
        )
    )

    // 4. Industrial Techno (140 BPM) — Heavy distorted kick + warehouse rumble
    private fun industrialTechno() = RackPatch(
        id = "factory_industrial_techno",
        name = "Industrial Techno (140 BPM)",
        description = "140 BPM pounding kick + overdriven saw rumble + cavernous warehouse reverb. Built lean for low CPU.",
        rowCount = 2,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 140f, "div1" to 6f, "div2" to 4f)),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 1, mapOf("model" to 0f, "tune" to -2f, "decay" to 0.44f, "snap" to 0.98f, "level" to 1.1f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 0, 2,
                mapOf("octave" to 1f, "slideTime" to 0.04f),
                customData = mapOf(
                    "notes" to "0,0,0,7,0,0,3,0,0,0,0,7,0,5,3,0",
                    "gates" to "0110011001100110",
                    "accents" to "0100010001000100",
                    "slides" to "0000000000000000"
                )
            ),
            mod("vco1", ModuleType.VCO, 0, 3, mapOf("coarse" to -24f, "fmAmt" to 0.32f)),
            mod("env1", ModuleType.ENV, 0, 4, mapOf("att" to 0.004f, "dec" to 0.26f, "sus" to 0.16f, "rel" to 0.14f)),
            mod("vcf1", ModuleType.VCF, 1, 0, mapOf("cutoff" to 380f, "res" to 0.56f, "cvAmt" to 0.78f, "drive" to 3.9f)),
            mod("vca1", ModuleType.VCA, 1, 1, mapOf("lvl1" to 0.90f, "curve" to 0.72f)),
            mod("mix1", ModuleType.MIX_4, 1, 2, mapOf("l1" to 0.90f, "l2" to 0.98f)),
            mod("rvb1", ModuleType.FX_RVB1, 1, 3, mapOf("size" to 0.88f, "mix" to 0.38f)),
            mod("out1", ModuleType.OUT, 1, 4, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("i1", "clk1", "clk1", "seq1", "clk", 4),
            cab("i2", "clk1", "clk2", "kick1", "trig", 2),
            cab("i3", "seq1", "cv", "vco1", "pitch", 1),
            cab("i4", "seq1", "gate", "env1", "gate", 2),
            cab("i5", "vco1", "saw", "vcf1", "in", 0),
            cab("i6", "env1", "env", "vcf1", "cutCv", 3),
            cab("i7", "vcf1", "lp", "vca1", "in1", 0),
            cab("i8", "env1", "env", "vca1", "cv1", 3),
            cab("i9", "vca1", "out1", "mix1", "in1", 0),
            cab("i10", "kick1", "out", "mix1", "in2", 6),
            cab("i11", "mix1", "outL", "rvb1", "inL", 0),
            cab("i12", "mix1", "outR", "rvb1", "inR", 5),
            cab("i13", "rvb1", "outL", "out1", "inL", 0),
            cab("i14", "rvb1", "outR", "out1", "inR", 5)
        )
    )

    // 5. Dub / Minimal Techno (124 BPM) — Deep kick + Supersaw chord stabs + feedback delay
    private fun dubMinimalTechno() = RackPatch(
        id = "factory_dub_minimal",
        name = "Dub / Minimal Techno (124 BPM)",
        description = "124 BPM hypnotic minimal kick + filtered Supersaw dub chords through feedback ping-pong delay & warm hall reverb.",
        rowCount = 2,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 124f, "div1" to 4f, "div2" to 4f)),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 1, mapOf("model" to 0f, "tune" to -1f, "decay" to 0.30f, "snap" to 0.78f, "level" to 0.96f)),
            mod("chd1", ModuleType.SEQ_CHORD, 0, 2, customData = mapOf("roots" to "0,0,5,5,7,7,3,3", "types" to "1,1,1,1,1,1,1,1")),
            mod("saw1", ModuleType.SUPERSAW, 0, 3, mapOf("waves" to 5f, "detune" to 0.36f, "att" to 0.01f, "dec" to 0.18f, "sus" to 0.10f, "rel" to 0.22f, "gain" to 0.65f)),
            mod("vcf1", ModuleType.VCF, 1, 0, mapOf("cutoff" to 640f, "res" to 0.38f, "drive" to 1.3f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 1, mapOf("timeL" to 363f, "timeR" to 484f, "feedback" to 0.64f, "mix" to 0.48f)),
            mod("mix1", ModuleType.MIX_4, 1, 2, mapOf("l1" to 0.80f, "l2" to 0.80f, "l3" to 0.96f)),
            mod("rvb1", ModuleType.FX_RVB1, 1, 3, mapOf("size" to 0.78f, "mix" to 0.30f)),
            mod("out1", ModuleType.OUT, 1, 4, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("m1", "clk1", "clk1", "chd1", "clk", 4),
            cab("m2", "clk1", "clk2", "kick1", "trig", 2),
            cab("m3", "chd1", "cv1", "saw1", "cv", 1),
            cab("m4", "chd1", "gate", "saw1", "gate", 2),
            cab("m5", "saw1", "outL", "vcf1", "in", 0),
            cab("m6", "vcf1", "lp", "dly1", "inL", 0),
            cab("m7", "vcf1", "lp", "dly1", "inR", 5),
            cab("m8", "dly1", "outL", "mix1", "in1", 0),
            cab("m9", "dly1", "outR", "mix1", "in2", 5),
            cab("m10", "kick1", "out", "mix1", "in3", 6),
            cab("m11", "mix1", "outL", "rvb1", "inL", 0),
            cab("m12", "mix1", "outR", "rvb1", "inR", 5),
            cab("m13", "rvb1", "outL", "out1", "inL", 0),
            cab("m14", "rvb1", "outR", "out1", "inR", 5)
        )
    )

    // 6. Melodic Techno / Trance (130 BPM) — Supersaw arp + Shimmer reverb (8 modules!)
    private fun melodicTechnoTrance() = RackPatch(
        id = "factory_melodic_trance",
        name = "Melodic Techno / Trance (130 BPM)",
        description = "130 BPM big-room kick + Supersaw melodic arpeggio through stereo delay & shimmer reverb. Only 8 modules.",
        rowCount = 2,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 130f, "div1" to 6f, "div2" to 4f)),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 1, mapOf("model" to 0f, "decay" to 0.30f, "snap" to 0.88f, "level" to 0.96f)),
            mod("roll1", ModuleType.SEQ_ROLL, 0, 2, customData = mapOf("steps" to "0,7,12,7,3,7,10,7,5,10,12,10,3,7,10,12")),
            mod("saw1", ModuleType.SUPERSAW, 0, 3, mapOf("waves" to 7f, "detune" to 0.46f, "att" to 0.008f, "dec" to 0.24f, "sus" to 0.16f, "rel" to 0.28f, "gain" to 0.62f)),
            mod("mix1", ModuleType.MIX_4, 1, 0, mapOf("l1" to 0.78f, "l2" to 0.78f, "l3" to 0.96f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 1, mapOf("timeL" to 231f, "timeR" to 346f, "feedback" to 0.48f, "mix" to 0.36f)),
            mod("rvb2", ModuleType.FX_RVB2, 1, 2, mapOf("decay" to 0.82f, "shimmer" to 0.34f, "mix" to 0.30f)),
            mod("out1", ModuleType.OUT, 1, 3, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("t1", "clk1", "clk1", "roll1", "clk", 4),
            cab("t2", "clk1", "clk2", "kick1", "trig", 2),
            cab("t3", "roll1", "cv", "saw1", "cv", 1),
            cab("t4", "roll1", "gate", "saw1", "gate", 2),
            cab("t5", "saw1", "outL", "dly1", "inL", 0),
            cab("t6", "saw1", "outR", "dly1", "inR", 5),
            cab("t7", "dly1", "outL", "mix1", "in1", 0),
            cab("t8", "dly1", "outR", "mix1", "in2", 5),
            cab("t9", "kick1", "out", "mix1", "in3", 6),
            cab("t10", "mix1", "outL", "rvb2", "inL", 0),
            cab("t11", "mix1", "outR", "rvb2", "inR", 5),
            cab("t12", "rvb2", "outL", "out1", "inL", 0),
            cab("t13", "rvb2", "outR", "out1", "inR", 5)
        )
    )

    // 7. West-Coast / IDM Plucks (118 BPM) — Organic Karplus-Strong / Modal plucks (7 modules!)
    private fun westCoastIdm() = RackPatch(
        id = "factory_west_coast_idm",
        name = "West-Coast / IDM Plucks (118 BPM)",
        description = "118 BPM organic modal/string plucks modulated by slow LFO into shimmer reverb. Featherweight 7-module rack.",
        rowCount = 2,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 118f, "div1" to 6f)),
            mod("roll1", ModuleType.SEQ_ROLL, 0, 1, customData = mapOf("steps" to "0,-1,7,10,12,-1,7,3,5,-1,7,10,12,10,7,3")),
            mod("lfo1", ModuleType.LFO, 0, 2, mapOf("rate" to 0.22f, "depth" to 0.65f)),
            mod("plk1", ModuleType.PLUCK, 0, 3, mapOf("engine" to 1f, "structure" to 0.42f, "brightness" to 0.72f, "damping" to 0.76f, "gain" to 1.0f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 0, mapOf("timeL" to 254f, "timeR" to 381f, "feedback" to 0.52f, "mix" to 0.36f)),
            mod("rvb2", ModuleType.FX_RVB2, 1, 1, mapOf("decay" to 0.86f, "shimmer" to 0.42f, "mix" to 0.38f)),
            mod("out1", ModuleType.OUT, 1, 2, mapOf("gainDb" to -1.0f))
        ),
        cables = listOf(
            cab("w1", "clk1", "clk1", "roll1", "clk", 4),
            cab("w2", "roll1", "cv", "plk1", "pitch", 1),
            cab("w3", "roll1", "gate", "plk1", "strum", 2),
            cab("w4", "lfo1", "sin", "plk1", "structCv", 3),
            cab("w5", "plk1", "outL", "dly1", "inL", 0),
            cab("w6", "plk1", "outR", "dly1", "inR", 5),
            cab("w7", "dly1", "outL", "rvb2", "inL", 0),
            cab("w8", "dly1", "outR", "rvb2", "inR", 5),
            cab("w9", "rvb2", "outL", "out1", "inL", 0),
            cab("w10", "rvb2", "outR", "out1", "inR", 5)
        )
    )

    // 8. Ambient Drone & Shimmer (90 BPM) — Ultra-lean 5-module pad machine
    private fun ambientShimmer() = RackPatch(
        id = "factory_ambient_shimmer",
        name = "Ambient Drone & Shimmer",
        description = "Lush evolving stereo Supersaw pad bathed in ping-pong delay & shimmer reverb. Only 5 modules — zero CPU stress.",
        rowCount = 1,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 90f, "div1" to 1f)),
            mod("saw1", ModuleType.SUPERSAW, 0, 1, mapOf("waves" to 7f, "detune" to 0.55f, "att" to 1.4f, "dec" to 1.8f, "sus" to 0.72f, "rel" to 2.6f, "gain" to 0.55f)),
            mod("dly1", ModuleType.FX_DLY1, 0, 2, mapOf("timeL" to 440f, "timeR" to 660f, "feedback" to 0.62f, "mix" to 0.44f)),
            mod("rvb2", ModuleType.FX_RVB2, 0, 3, mapOf("decay" to 0.94f, "shimmer" to 0.65f, "mix" to 0.62f)),
            mod("out1", ModuleType.OUT, 0, 4, mapOf("gainDb" to -2.0f))
        ),
        cables = listOf(
            cab("s1", "clk1", "clk1", "saw1", "gate", 2),
            cab("s2", "saw1", "outL", "dly1", "inL", 0),
            cab("s3", "saw1", "outR", "dly1", "inR", 5),
            cab("s4", "dly1", "outL", "rvb2", "inL", 0),
            cab("s5", "dly1", "outR", "rvb2", "inR", 5),
            cab("s6", "rvb2", "outL", "out1", "inL", 0),
            cab("s7", "rvb2", "outR", "out1", "inR", 5)
        )
    )
}
