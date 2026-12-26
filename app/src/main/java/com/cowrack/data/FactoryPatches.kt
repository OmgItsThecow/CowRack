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
            psytranceOffbeat(),
            psytranceAcidSlide(),
            psytranceBassOnly(),
            darkPsyFm(),
            acidTechno303(),
            industrialTechno(),
            dubMinimalTechno(),
            melodicTechnoTrance(),
            westCoastIdm(),
            ambientShimmer(),
            berlinSchool(),
            synthwave(),
            psychedelicRock(),
            idmGlitch(),
            progressiveTrance(),
            lofiHipHop(),
            drumAndBass(),
            dubstep(),
            deepHouse(),
            breakbeatElectro(),
            downtempoTripHop(),
            chiptune(),
            darkAmbientDrone()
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

    // 1. Psytrance (138 BPM) — Classic K-B-B-B rolling bassline + tight psy kick + hats
    private fun psytrance() = RackPatch(
        id = "factory_psytrance",
        name = "Psytrance (138 BPM)",
        description = "138 BPM tight G-minor psy kick + in-tune K-B-B-B rolling 16th saw bassline with snappy filter envelope, crisp 8th hats & stereo delay.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 138f, "div1" to 6f, "div2" to 3f, "div3" to 4f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.2f),
                customData = mapOf(
                    "r0" to "1000100010001000",
                    "r1" to "0010001000100010",
                    "r2" to "0000100000001000"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -2f, "decay" to 0.22f, "tone" to 0.45f, "snap" to 0.72f, "level" to 1.05f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "tune" to 0f, "decay" to 0.16f, "tone" to 0.58f, "snap" to 0.90f, "level" to 0.78f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to 2f, "decay" to 0.06f, "tone" to 0.72f, "snap" to 0.8f, "level" to 0.42f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 1, 0,
                mapOf("octave" to 2f, "slideTime" to 0.045f, "gateLen" to 0.72f),
                customData = mapOf(
                    "notes" to "0,0,0,0,0,0,0,0,0,0,0,0,3,3,2,0",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0",
                    "gates" to "0111011101110111",
                    "accents" to "0011001100110011",
                    "slides" to "0000000000000011",
                    "vel" to "0,0.42,0.92,1.0,0,0.42,0.92,1.0,0,0.42,0.92,1.0,0,0.42,0.95,0.82"
                )
            ),
            mod("vco1", ModuleType.VCO, 1, 1, mapOf("coarse" to -5f, "fmAmt" to 0.0f)),
            mod("env1", ModuleType.ENV, 1, 2, mapOf("att" to 0.004f, "dec" to 0.095f, "sus" to 0.08f, "rel" to 0.045f)),
            mod("env2", ModuleType.ENV, 1, 3, mapOf("att" to 0.005f, "dec" to 0.13f, "sus" to 0.35f, "rel" to 0.055f)),
            mod("vcf1", ModuleType.VCF, 1, 4, mapOf("cutoff" to 240f, "res" to 0.18f, "cvAmt" to 0.72f, "drive" to 1.25f)),
            mod("vca1", ModuleType.VCA, 1, 5, mapOf("lvl1" to 0.58f, "lvl2" to 0.40f, "curve" to 0.25f)),
            mod("dmix1", ModuleType.MIX_4, 2, 0, mapOf("l1" to 1.0f, "l2" to 0.72f, "l3" to 0.85f)),
            mod("mix1", ModuleType.MIX_4, 2, 1, mapOf("l1" to 0.88f, "p1" to -1f, "l2" to 0.88f, "p2" to 1f, "l3" to 0.95f, "l4" to 0.95f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 2, mapOf("timeL" to 163f, "timeR" to 326f, "feedback" to 0.34f, "mix" to 0.0f)),
            mod("out1", ModuleType.OUT, 2, 3, mapOf("gainDb" to -1.0f))
        ),
        cables = listOf(
            cab("p1", "clk1", "clk1", "seq1", "clk", 4),
            cab("p2", "clk1", "clk1", "dseq1", "clk", 4),
            cab("p19", "dseq1", "t1", "kick1", "trig", 2),
            cab("p20", "dseq1", "t3", "snare1", "trig", 5),
            cab("p3", "seq1", "cv", "vco1", "pitch", 1),
            cab("p4", "seq1", "gate", "env1", "gate", 2),
            cab("p21", "seq1", "gate", "env2", "gate", 3),
            cab("p5", "vco1", "saw", "vcf1", "in", 0),
            cab("p26", "vco1", "sin", "vca1", "in2", 1),
            cab("p6", "env1", "env", "vcf1", "cutCv", 3),
            cab("p7", "vcf1", "lp", "vca1", "in1", 0),
            cab("p8", "env2", "env", "vca1", "cv1", 3),
            cab("p27", "env2", "env", "vca1", "cv2", 3),
            cab("p9", "vca1", "mix", "dly1", "inL", 0),
            cab("p10", "vca1", "mix", "dly1", "inR", 5),
            cab("p11", "dly1", "outL", "mix1", "in1", 0),
            cab("p12", "dly1", "outR", "mix1", "in2", 5),
            cab("p13", "kick1", "out", "dmix1", "in1", 6),
            cab("p14", "mix1", "outL", "out1", "inL", 0),
            cab("p15", "mix1", "outR", "out1", "inR", 5),
            cab("p16", "dseq1", "t2", "hat1", "trig", 4),
            cab("p17", "hat1", "out", "dmix1", "in2", 2),
            cab("p22", "snare1", "out", "dmix1", "in3", 5),
            cab("p23", "dmix1", "outL", "mix1", "in3", 6),
            cab("p24", "dmix1", "outR", "mix1", "in4", 2),
            cab("p18", "seq1", "accent", "vcf1", "resCv", 6)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Tight Gallop",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 240f, "res" to 0.18f, "drive" to 1.25f),
                    "env1" to mapOf("dec" to 0.095f, "sus" to 0.08f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Filter Open",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 1600f, "res" to 0.50f, "drive" to 2.6f),
                    "env1" to mapOf("dec" to 0.16f, "sus" to 0.12f)
                )
            ),
            RackSnapshot(
                slotIndex = 2,
                name = "Slide Acid",
                moduleParams = mapOf(
                    "seq1" to mapOf("slideTime" to 0.085f, "gateLen" to 0.72f),
                    "vcf1" to mapOf("cutoff" to 950f, "res" to 0.48f, "drive" to 2.2f),
                    "env1" to mapOf("dec" to 0.14f, "sus" to 0.08f)
                )
            )
        )
    )

    // 1b. Psytrance Off-Beat (138 BPM) — Double off-beat bassline (K-_-B-B) + open hats
    private fun psytranceOffbeat() = RackPatch(
        id = "factory_psytrance_offbeat",
        name = "Psytrance Off-Beat (138 BPM)",
        description = "138 BPM double off-beat (K-_-B-B) psytrance bassline with full low-end body, smooth click-free envelopes, velocity groove & off-beat open hi-hat.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 138f, "div1" to 6f, "div2" to 3f, "div3" to 4f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.2f),
                customData = mapOf(
                    "r0" to "1000100010001000",
                    "r1" to "0010001000100010",
                    "r2" to "0000100000001000"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -2f, "decay" to 0.22f, "tone" to 0.45f, "snap" to 0.72f, "level" to 1.05f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "tune" to 0f, "decay" to 0.16f, "tone" to 0.58f, "snap" to 0.90f, "level" to 0.78f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to 2f, "decay" to 0.08f, "tone" to 0.72f, "snap" to 0.8f, "level" to 0.44f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 1, 0,
                mapOf("octave" to 2f, "slideTime" to 0.035f, "gateLen" to 0.78f),
                customData = mapOf(
                    "notes" to "0,0,0,0,0,0,0,0,0,0,0,0,3,3,2,0",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0",
                    "gates" to "0011001100110011",
                    "accents" to "0001000100010011",
                    "slides" to "0000000000000000",
                    "vel" to "0,0,0.68,1.0,0,0,0.68,1.0,0,0,0.68,1.0,0,0,0.92,0.80"
                )
            ),
            mod("vco1", ModuleType.VCO, 1, 1, mapOf("coarse" to -5f, "fmAmt" to 0.0f)),
            mod("env1", ModuleType.ENV, 1, 2, mapOf("att" to 0.005f, "dec" to 0.12f, "sus" to 0.12f, "rel" to 0.055f)),
            mod("env2", ModuleType.ENV, 1, 3, mapOf("att" to 0.005f, "dec" to 0.15f, "sus" to 0.40f, "rel" to 0.06f)),
            mod("vcf1", ModuleType.VCF, 1, 4, mapOf("cutoff" to 260f, "res" to 0.16f, "cvAmt" to 0.70f, "drive" to 1.25f)),
            mod("vca1", ModuleType.VCA, 1, 5, mapOf("lvl1" to 0.56f, "lvl2" to 0.42f, "curve" to 0.25f)),
            mod("dmix1", ModuleType.MIX_4, 2, 0, mapOf("l1" to 1.0f, "l2" to 0.72f, "l3" to 0.85f)),
            mod("mix1", ModuleType.MIX_4, 2, 1, mapOf("l1" to 0.88f, "p1" to -1f, "l2" to 0.88f, "p2" to 1f, "l3" to 0.95f, "l4" to 0.95f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 2, mapOf("timeL" to 163f, "timeR" to 326f, "feedback" to 0.34f, "mix" to 0.0f)),
            mod("out1", ModuleType.OUT, 2, 3, mapOf("gainDb" to -1.0f))
        ),
        cables = listOf(
            cab("p1", "clk1", "clk1", "seq1", "clk", 4),
            cab("p2", "clk1", "clk1", "dseq1", "clk", 4),
            cab("p19", "dseq1", "t1", "kick1", "trig", 2),
            cab("p20", "dseq1", "t3", "snare1", "trig", 5),
            cab("p3", "seq1", "cv", "vco1", "pitch", 1),
            cab("p4", "seq1", "gate", "env1", "gate", 2),
            cab("p21", "seq1", "gate", "env2", "gate", 3),
            cab("p5", "vco1", "saw", "vcf1", "in", 0),
            cab("p26", "vco1", "sin", "vca1", "in2", 1),
            cab("p6", "env1", "env", "vcf1", "cutCv", 3),
            cab("p7", "vcf1", "lp", "vca1", "in1", 0),
            cab("p8", "env2", "env", "vca1", "cv1", 3),
            cab("p27", "env2", "env", "vca1", "cv2", 3),
            cab("p9", "vca1", "mix", "dly1", "inL", 0),
            cab("p10", "vca1", "mix", "dly1", "inR", 5),
            cab("p11", "dly1", "outL", "mix1", "in1", 0),
            cab("p12", "dly1", "outR", "mix1", "in2", 5),
            cab("p13", "kick1", "out", "dmix1", "in1", 6),
            cab("p14", "mix1", "outL", "out1", "inL", 0),
            cab("p15", "mix1", "outR", "out1", "inR", 5),
            cab("p16", "dseq1", "t2", "hat1", "trig", 4),
            cab("p17", "hat1", "out", "dmix1", "in2", 2),
            cab("p22", "snare1", "out", "dmix1", "in3", 5),
            cab("p23", "dmix1", "outL", "mix1", "in3", 6),
            cab("p24", "dmix1", "outR", "mix1", "in4", 2),
            cab("p18", "seq1", "accent", "vcf1", "resCv", 6)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Double Off-Beat",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 260f, "res" to 0.16f, "drive" to 1.25f),
                    "env1" to mapOf("dec" to 0.12f, "sus" to 0.12f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Open Sub",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 620f, "res" to 0.24f, "drive" to 1.45f),
                    "env1" to mapOf("dec" to 0.16f, "sus" to 0.20f)
                )
            )
        )
    )

    // 1c. Psytrance Velocity & Slide (140 BPM) — Velocity-sequenced rolling bassline with portamento slides
    private fun psytranceAcidSlide() = RackPatch(
        id = "factory_psytrance_slide",
        name = "Psytrance Slide (140 BPM)",
        description = "140 BPM rolling psytrance bassline with rhythmic velocity sequencing, monophonic portamento slides, warm low-end & off-beat open hi-hat.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 140f, "div1" to 6f, "div2" to 3f, "div3" to 4f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.2f),
                customData = mapOf(
                    "r0" to "1000100010001000",
                    "r1" to "0010001000100010",
                    "r2" to "0000100000001000"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -2f, "decay" to 0.21f, "tone" to 0.48f, "snap" to 0.72f, "level" to 1.05f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "tune" to 0f, "decay" to 0.15f, "tone" to 0.58f, "snap" to 0.90f, "level" to 0.76f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to 2f, "decay" to 0.06f, "tone" to 0.74f, "snap" to 0.82f, "level" to 0.42f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 1, 0,
                mapOf("octave" to 2f, "slideTime" to 0.065f, "gateLen" to 0.74f),
                customData = mapOf(
                    "notes" to "0,0,0,12,0,0,0,0,0,0,3,5,3,3,2,0",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0",
                    "gates" to "0111011101110111",
                    "accents" to "0010010100100110",
                    "slides" to "0001000000010011",
                    "vel" to "0,0.40,1.0,0.72,0,0.55,0.65,1.0,0,0.42,0.95,0.88,0,0.52,1.0,0.76"
                )
            ),
            mod("vco1", ModuleType.VCO, 1, 1, mapOf("coarse" to -5f, "fmAmt" to 0.0f)),
            mod("env1", ModuleType.ENV, 1, 2, mapOf("att" to 0.004f, "dec" to 0.10f, "sus" to 0.10f, "rel" to 0.05f)),
            mod("env2", ModuleType.ENV, 1, 3, mapOf("att" to 0.005f, "dec" to 0.135f, "sus" to 0.36f, "rel" to 0.055f)),
            mod("vcf1", ModuleType.VCF, 1, 4, mapOf("cutoff" to 250f, "res" to 0.24f, "cvAmt" to 0.74f, "drive" to 1.30f)),
            mod("vca1", ModuleType.VCA, 1, 5, mapOf("lvl1" to 0.58f, "lvl2" to 0.38f, "curve" to 0.25f)),
            mod("dmix1", ModuleType.MIX_4, 2, 0, mapOf("l1" to 1.0f, "l2" to 0.72f, "l3" to 0.85f)),
            mod("mix1", ModuleType.MIX_4, 2, 1, mapOf("l1" to 0.88f, "p1" to -1f, "l2" to 0.88f, "p2" to 1f, "l3" to 0.95f, "l4" to 0.95f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 2, mapOf("timeL" to 161f, "timeR" to 321f, "feedback" to 0.36f, "mix" to 0.0f)),
            mod("out1", ModuleType.OUT, 2, 3, mapOf("gainDb" to -1.0f))
        ),
        cables = listOf(
            cab("p1", "clk1", "clk1", "seq1", "clk", 4),
            cab("p2", "clk1", "clk1", "dseq1", "clk", 4),
            cab("p19", "dseq1", "t1", "kick1", "trig", 2),
            cab("p20", "dseq1", "t3", "snare1", "trig", 5),
            cab("p3", "seq1", "cv", "vco1", "pitch", 1),
            cab("p4", "seq1", "gate", "env1", "gate", 2),
            cab("p21", "seq1", "gate", "env2", "gate", 3),
            cab("p5", "vco1", "saw", "vcf1", "in", 0),
            cab("p26", "vco1", "sin", "vca1", "in2", 1),
            cab("p6", "env1", "env", "vcf1", "cutCv", 3),
            cab("p7", "vcf1", "lp", "vca1", "in1", 0),
            cab("p8", "env2", "env", "vca1", "cv1", 3),
            cab("p27", "env2", "env", "vca1", "cv2", 3),
            cab("p9", "vca1", "mix", "dly1", "inL", 0),
            cab("p10", "vca1", "mix", "dly1", "inR", 5),
            cab("p11", "dly1", "outL", "mix1", "in1", 0),
            cab("p12", "dly1", "outR", "mix1", "in2", 5),
            cab("p13", "kick1", "out", "dmix1", "in1", 6),
            cab("p14", "mix1", "outL", "out1", "inL", 0),
            cab("p15", "mix1", "outR", "out1", "inR", 5),
            cab("p16", "dseq1", "t2", "hat1", "trig", 4),
            cab("p17", "hat1", "out", "dmix1", "in2", 2),
            cab("p22", "snare1", "out", "dmix1", "in3", 5),
            cab("p23", "dmix1", "outL", "mix1", "in3", 6),
            cab("p24", "dmix1", "outR", "mix1", "in4", 2),
            cab("p18", "seq1", "accent", "vcf1", "resCv", 6)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Velocity Slide",
                moduleParams = mapOf(
                    "seq1" to mapOf("slideTime" to 0.065f),
                    "vcf1" to mapOf("cutoff" to 250f, "res" to 0.24f, "drive" to 1.30f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Long Glide",
                moduleParams = mapOf(
                    "seq1" to mapOf("slideTime" to 0.12f, "gateLen" to 0.82f),
                    "vcf1" to mapOf("cutoff" to 540f, "res" to 0.36f, "drive" to 1.50f)
                )
            )
        )
    )

    // 1d. Psytrance Bass Only (138 BPM) — Pure isolated rolling bassline (no drums)
    private fun psytranceBassOnly() = RackPatch(
        id = "factory_psytrance_bass_only",
        name = "Psytrance Bass Only (138 BPM)",
        description = "138 BPM isolated psytrance rolling bassline (no drums) for auditioning, tweaking filter/envelope/velocity & portamento slides.",
        rowCount = 2,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 138f, "div1" to 6f, "div2" to 3f, "div3" to 4f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 0, 1,
                mapOf("octave" to 2f, "slideTime" to 0.05f, "gateLen" to 0.72f),
                customData = mapOf(
                    "notes" to "0,0,0,0,0,0,0,0,0,0,0,0,3,3,2,0",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0",
                    "gates" to "0111011101110111",
                    "accents" to "0011001100110011",
                    "slides" to "0000000000000011",
                    "vel" to "0,0.42,0.92,1.0,0,0.42,0.92,1.0,0,0.42,0.92,1.0,0,0.42,0.95,0.82"
                )
            ),
            mod("vco1", ModuleType.VCO, 0, 2, mapOf("coarse" to -5f, "fmAmt" to 0.0f)),
            mod("env1", ModuleType.ENV, 1, 0, mapOf("att" to 0.004f, "dec" to 0.095f, "sus" to 0.08f, "rel" to 0.045f)),
            mod("env2", ModuleType.ENV, 1, 1, mapOf("att" to 0.005f, "dec" to 0.13f, "sus" to 0.35f, "rel" to 0.055f)),
            mod("vcf1", ModuleType.VCF, 1, 2, mapOf("cutoff" to 240f, "res" to 0.18f, "cvAmt" to 0.72f, "drive" to 1.25f)),
            mod("vca1", ModuleType.VCA, 1, 3, mapOf("lvl1" to 0.58f, "lvl2" to 0.40f, "curve" to 0.25f)),
            mod("out1", ModuleType.OUT, 1, 4, mapOf("gainDb" to 0.0f))
        ),
        cables = listOf(
            cab("p1", "clk1", "clk1", "seq1", "clk", 4),
            cab("p2", "seq1", "cv", "vco1", "pitch", 1),
            cab("p3", "seq1", "gate", "env1", "gate", 2),
            cab("p4", "seq1", "gate", "env2", "gate", 3),
            cab("p5", "vco1", "saw", "vcf1", "in", 0),
            cab("p6", "vco1", "sin", "vca1", "in2", 1),
            cab("p7", "env1", "env", "vcf1", "cutCv", 3),
            cab("p8", "vcf1", "lp", "vca1", "in1", 0),
            cab("p9", "env2", "env", "vca1", "cv1", 3),
            cab("p10", "env2", "env", "vca1", "cv2", 3),
            cab("p11", "seq1", "accent", "vcf1", "resCv", 6),
            cab("p12", "vca1", "mix", "out1", "inL", 0),
            cab("p13", "vca1", "mix", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Tight Roll",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 240f, "res" to 0.18f, "drive" to 1.25f),
                    "env1" to mapOf("dec" to 0.095f, "sus" to 0.08f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Filter Pluck",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 680f, "res" to 0.28f, "drive" to 1.45f),
                    "env1" to mapOf("dec" to 0.13f, "sus" to 0.14f)
                )
            ),
            RackSnapshot(
                slotIndex = 2,
                name = "Acid Slide",
                moduleParams = mapOf(
                    "seq1" to mapOf("slideTime" to 0.11f, "gateLen" to 0.80f),
                    "vcf1" to mapOf("cutoff" to 520f, "res" to 0.42f, "drive" to 1.55f)
                )
            )
        )
    )

    // 2. Dark Psy FM (145 BPM) — Punchy kick + syncopated FM squelch lead
    private fun darkPsyFm() = RackPatch(
        id = "factory_dark_psy_fm",
        name = "Dark Psy FM (145 BPM)",
        description = "145 BPM dark/forest psytrance with punchy kick, quantized FM squelch lead, resonant bandpass sweep & psychedelic ping-pong delay.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 145f, "div1" to 6f, "div2" to 3f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.2f),
                customData = mapOf(
                    "r0" to "1000100010001000",
                    "r1" to "1010101010101010"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -2f, "decay" to 0.20f, "snap" to 0.75f, "level" to 1.05f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 3f, "tune" to 1f, "decay" to 0.055f, "tone" to 0.76f, "snap" to 0.85f, "level" to 0.40f)),
            mod("rand1", ModuleType.SEQ_RAND, 1, 0, mapOf("lock" to 0.72f, "range" to 2.4f, "density" to 0.78f)),
            mod("quant1", ModuleType.QUANT, 1, 1, mapOf("scale" to 8f, "octave" to 1f)),
            mod("fm1", ModuleType.FM_OP, 1, 2, mapOf("ratio" to 3.0f, "index" to 2.9f, "decay" to 0.16f)),
            mod("lfo1", ModuleType.LFO, 1, 3, mapOf("rate" to 2.6f, "depth" to 1.8f)),
            mod("vcf1", ModuleType.VCF, 1, 4, mapOf("cutoff" to 1250f, "res" to 0.72f, "cvAmt" to 0.85f, "drive" to 3.1f)),
            mod("mix1", ModuleType.MIX_4, 2, 0, mapOf("l1" to 0.84f, "p1" to -1f, "l2" to 0.84f, "p2" to 1f, "l3" to 0.98f, "l4" to 0.72f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 1, mapOf("timeL" to 155f, "timeR" to 310f, "feedback" to 0.56f, "mix" to 0.42f)),
            mod("out1", ModuleType.OUT, 2, 2, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("d1", "clk1", "clk1", "rand1", "clk", 4),
            cab("d2", "clk1", "clk1", "dseq1", "clk", 4),
            cab("d15", "dseq1", "t1", "kick1", "trig", 2),
            cab("d16", "dseq1", "t2", "hat1", "trig", 4),
            cab("d17", "hat1", "out", "mix1", "in4", 2),
            cab("d3", "rand1", "cv", "quant1", "in1", 1),
            cab("d4", "quant1", "out1", "fm1", "pitch", 1),
            cab("d5", "rand1", "gate", "fm1", "gate", 2),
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
        description = "132 BPM punchy analog kick + classic accented & slided 303 acid line into screaming overdriven ZDF filter & stereo delay.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 132f, "div1" to 6f, "div2" to 3f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.2f),
                customData = mapOf(
                    "r0" to "1000100010001000",
                    "r1" to "0010001000100010"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "decay" to 0.34f, "snap" to 0.88f, "level" to 1.0f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 3f, "tune" to 0f, "decay" to 0.06f, "tone" to 0.78f, "snap" to 0.82f, "level" to 0.44f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 1, 0,
                mapOf("octave" to 2f, "slideTime" to 0.065f),
                customData = mapOf(
                    "notes" to "0,0,12,0,3,0,7,10,0,12,0,7,5,3,0,10",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,-1,0",
                    "gates" to "1110111110111101",
                    "accents" to "1000011000100010",
                    "slides" to "0010000100100000"
                )
            ),
            mod("vco1", ModuleType.VCO, 1, 1, mapOf("coarse" to 0f, "fmAmt" to 0.0f)),
            mod("env1", ModuleType.ENV, 1, 2, mapOf("att" to 0.003f, "dec" to 0.22f, "sus" to 0.08f, "rel" to 0.10f)),
            mod("env2", ModuleType.ENV, 1, 3, mapOf("att" to 0.002f, "dec" to 0.18f, "sus" to 0.12f, "rel" to 0.08f)),
            mod("vcf1", ModuleType.VCF, 1, 4, mapOf("cutoff" to 260f, "res" to 0.36f, "cvAmt" to 0.72f, "drive" to 1.8f)),
            mod("vca1", ModuleType.VCA, 1, 5, mapOf("lvl1" to 0.78f, "curve" to 0.45f)),
            mod("mix1", ModuleType.MIX_4, 2, 0, mapOf("l1" to 0.86f, "p1" to -1f, "l2" to 0.86f, "p2" to 1f, "l3" to 0.96f, "l4" to 0.72f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 1, mapOf("timeL" to 227f, "timeR" to 341f, "feedback" to 0.40f, "mix" to 0.26f)),
            mod("out1", ModuleType.OUT, 2, 2, mapOf("gainDb" to -1.0f))
        ),
        cables = listOf(
            cab("a1", "clk1", "clk1", "seq1", "clk", 4),
            cab("a2", "clk1", "clk1", "dseq1", "clk", 4),
            cab("a17", "dseq1", "t1", "kick1", "trig", 2),
            cab("a18", "dseq1", "t2", "hat1", "trig", 4),
            cab("a19", "hat1", "out", "mix1", "in4", 2),
            cab("a3", "seq1", "cv", "vco1", "pitch", 1),
            cab("a4", "seq1", "gate", "env1", "gate", 2),
            cab("a20", "seq1", "gate", "env2", "gate", 3),
            cab("a5", "vco1", "saw", "vcf1", "in", 0),
            cab("a6", "env1", "env", "vcf1", "cutCv", 3),
            cab("a7", "seq1", "accent", "vcf1", "resCv", 6),
            cab("a8", "vcf1", "lp", "vca1", "in1", 0),
            cab("a9", "env2", "env", "vca1", "cv1", 3),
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
                    "vcf1" to mapOf("cutoff" to 260f, "res" to 0.36f, "drive" to 1.8f),
                    "env1" to mapOf("dec" to 0.22f, "sus" to 0.08f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Scream 303",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 1900f, "res" to 0.68f, "drive" to 3.9f),
                    "env1" to mapOf("dec" to 0.44f, "sus" to 0.30f)
                )
            )
        )
    )

    // 4. Industrial Techno (140 BPM) — Heavy distorted kick + warehouse rumble + hats
    private fun industrialTechno() = RackPatch(
        id = "factory_industrial_techno",
        name = "Industrial Techno (140 BPM)",
        description = "140 BPM pounding kick + clap + overdriven off-beat saw rumble + metallic hats through shared warehouse reverb.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 140f, "div1" to 6f, "div2" to 3f, "div3" to 4f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.2f),
                customData = mapOf(
                    "r0" to "1000100010001000",
                    "r1" to "1010101010101010",
                    "r2" to "0000100000001000"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -3f, "decay" to 0.42f, "tone" to 0.72f, "snap" to 0.98f, "level" to 1.1f)),
            mod("clap1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 2f, "tune" to -1f, "decay" to 0.20f, "tone" to 0.68f, "snap" to 0.9f, "level" to 0.72f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to -2f, "decay" to 0.08f, "tone" to 0.85f, "snap" to 0.9f, "level" to 0.45f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 1, 0,
                mapOf("octave" to 2f, "slideTime" to 0.04f),
                customData = mapOf(
                    "notes" to "0,0,0,7,0,0,3,0,0,0,0,7,0,5,3,0",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0",
                    "gates" to "0110011001100110",
                    "accents" to "0100010001000100",
                    "slides" to "0000000000000000"
                )
            ),
            mod("vco1", ModuleType.VCO, 1, 1, mapOf("coarse" to -8f, "fmAmt" to 0.0f)),
            mod("env1", ModuleType.ENV, 1, 2, mapOf("att" to 0.004f, "dec" to 0.22f, "sus" to 0.10f, "rel" to 0.12f)),
            mod("env2", ModuleType.ENV, 1, 3, mapOf("att" to 0.003f, "dec" to 0.20f, "sus" to 0.18f, "rel" to 0.10f)),
            mod("vcf1", ModuleType.VCF, 1, 4, mapOf("cutoff" to 210f, "res" to 0.24f, "cvAmt" to 0.65f, "drive" to 1.9f)),
            mod("vca1", ModuleType.VCA, 1, 5, mapOf("lvl1" to 0.82f, "curve" to 0.42f)),
            mod("mix1", ModuleType.MIX_4, 2, 0, mapOf("l1" to 0.88f, "l2" to 1.0f, "l3" to 0.75f, "l4" to 0.85f)),
            mod("rvb1", ModuleType.FX_RVB1, 2, 1, mapOf("size" to 0.88f, "mix" to 0.24f)),
            mod("out1", ModuleType.OUT, 2, 2, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("i1", "clk1", "clk1", "seq1", "clk", 4),
            cab("i2", "clk1", "clk1", "dseq1", "clk", 4),
            cab("i18", "dseq1", "t1", "kick1", "trig", 2),
            cab("i19", "dseq1", "t3", "clap1", "trig", 5),
            cab("i20", "clap1", "out", "mix1", "in4", 5),
            cab("i3", "seq1", "cv", "vco1", "pitch", 1),
            cab("i4", "seq1", "gate", "env1", "gate", 2),
            cab("i21", "seq1", "gate", "env2", "gate", 3),
            cab("i5", "vco1", "saw", "vcf1", "in", 0),
            cab("i6", "env1", "env", "vcf1", "cutCv", 3),
            cab("i7", "vcf1", "lp", "vca1", "in1", 0),
            cab("i8", "env2", "env", "vca1", "cv1", 3),
            cab("i9", "vca1", "out1", "mix1", "in1", 0),
            cab("i10", "kick1", "out", "mix1", "in2", 6),
            cab("i11", "mix1", "outL", "rvb1", "inL", 0),
            cab("i12", "mix1", "outR", "rvb1", "inR", 5),
            cab("i13", "rvb1", "outL", "out1", "inL", 0),
            cab("i14", "rvb1", "outR", "out1", "inR", 5),
            cab("i15", "dseq1", "t2", "hat1", "trig", 4),
            cab("i16", "hat1", "out", "mix1", "in3", 2),
            cab("i17", "seq1", "accent", "vcf1", "resCv", 6)
        )
    )

    // 5. Dub / Minimal Techno (124 BPM) — Deep kick + Supersaw chord stabs + feedback delay
    private fun dubMinimalTechno() = RackPatch(
        id = "factory_dub_minimal",
        name = "Dub / Minimal Techno (124 BPM)",
        description = "124 BPM hypnotic minimal kick + filtered Supersaw dub stabs through feedback ping-pong delay & warm hall reverb.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 124f, "div1" to 2f, "div2" to 3f, "div3" to 6f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.2f),
                customData = mapOf(
                    "r0" to "1000100010001000",
                    "r1" to "0010001000100010"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -1f, "decay" to 0.30f, "snap" to 0.78f, "level" to 0.98f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 3f, "tune" to 1f, "decay" to 0.05f, "tone" to 0.74f, "snap" to 0.8f, "level" to 0.38f)),
            mod("chd1", ModuleType.SEQ_CHORD, 1, 0, mapOf("length" to 8f, "octave" to 3f, "gateLen" to 0.25f), customData = mapOf("roots" to "0,0,5,5,7,7,3,3", "types" to "1,1,1,1,1,1,1,1")),
            mod("saw1", ModuleType.SUPERSAW, 1, 1, mapOf("waves" to 5f, "detune" to 0.36f, "att" to 0.008f, "dec" to 0.16f, "sus" to 0.06f, "rel" to 0.20f, "gain" to 0.68f)),
            mod("lfo1", ModuleType.LFO, 1, 2, mapOf("rate" to 0.18f, "depth" to 1.4f)),
            mod("vcf1", ModuleType.VCF, 1, 3, mapOf("cutoff" to 880f, "res" to 0.44f, "cvAmt" to 0.65f, "drive" to 1.5f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 4, mapOf("timeL" to 363f, "timeR" to 484f, "feedback" to 0.64f, "mix" to 0.50f)),
            mod("mix1", ModuleType.MIX_4, 2, 0, mapOf("l1" to 0.84f, "p1" to -1f, "l2" to 0.84f, "p2" to 1f, "l3" to 0.98f, "l4" to 0.70f)),
            mod("rvb1", ModuleType.FX_RVB1, 2, 1, mapOf("size" to 0.78f, "mix" to 0.24f)),
            mod("out1", ModuleType.OUT, 2, 2, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("m1", "clk1", "clk1", "chd1", "clk", 4),
            cab("m2", "clk1", "clk3", "dseq1", "clk", 4),
            cab("m15", "dseq1", "t1", "kick1", "trig", 2),
            cab("m16", "dseq1", "t2", "hat1", "trig", 4),
            cab("m17", "hat1", "out", "mix1", "in4", 2),
            cab("m18", "lfo1", "sin", "vcf1", "cutCv", 3),
            cab("m3", "chd1", "cv1", "saw1", "cv", 1),
            cab("m4", "chd1", "gate", "saw1", "gate", 2),
            cab("m5", "saw1", "outL", "vcf1", "in", 0),
            cab("m6", "vcf1", "lp", "dly1", "inL", 0),
            cab("m7", "vcf1", "lp", "dly1", "inR", 5),
            cab("m8", "dly1", "outL", "rvb1", "inL", 0),
            cab("m9", "dly1", "outR", "rvb1", "inR", 5),
            cab("m10", "rvb1", "outL", "mix1", "in1", 0),
            cab("m11", "rvb1", "outR", "mix1", "in2", 5),
            cab("m12", "kick1", "out", "mix1", "in3", 6),
            cab("m13", "mix1", "outL", "out1", "inL", 0),
            cab("m14", "mix1", "outR", "out1", "inR", 5)
        )
    )

    // 6. Melodic Techno / Trance (130 BPM) — Supersaw arp + Shimmer reverb + dry punchy kick
    private fun melodicTechnoTrance() = RackPatch(
        id = "factory_melodic_trance",
        name = "Melodic Techno / Trance (130 BPM)",
        description = "130 BPM punchy big-room kick + Supersaw melodic arpeggio through stereo ping-pong delay & shimmer reverb.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 130f, "div1" to 6f, "div2" to 3f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.2f),
                customData = mapOf(
                    "r0" to "1000100010001000",
                    "r1" to "0010001000100010"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "decay" to 0.30f, "snap" to 0.88f, "level" to 0.98f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 4f, "tune" to 0f, "decay" to 0.14f, "tone" to 0.82f, "snap" to 0.78f, "level" to 0.34f)),
            mod("roll1", ModuleType.SEQ_ROLL, 1, 0, customData = mapOf("steps" to "0,7,12,7,3,7,10,7,5,10,12,10,3,7,10,12")),
            mod("saw1", ModuleType.SUPERSAW, 1, 1, mapOf("waves" to 7f, "detune" to 0.46f, "att" to 0.008f, "dec" to 0.24f, "sus" to 0.16f, "rel" to 0.28f, "gain" to 0.62f)),
            mod("mix1", ModuleType.MIX_4, 2, 0, mapOf("l1" to 0.80f, "p1" to -1f, "l2" to 0.80f, "p2" to 1f, "l3" to 0.98f, "l4" to 0.68f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 1, mapOf("timeL" to 231f, "timeR" to 346f, "feedback" to 0.48f, "mix" to 0.36f)),
            mod("rvb2", ModuleType.FX_RVB2, 2, 2, mapOf("decay" to 0.82f, "shimmer" to 0.34f, "mix" to 0.36f)),
            mod("out1", ModuleType.OUT, 2, 3, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("t1", "clk1", "clk1", "roll1", "clk", 4),
            cab("t2", "clk1", "clk1", "dseq1", "clk", 4),
            cab("t14", "dseq1", "t1", "kick1", "trig", 2),
            cab("t15", "dseq1", "t2", "hat1", "trig", 4),
            cab("t16", "hat1", "out", "mix1", "in4", 2),
            cab("t3", "roll1", "cv", "saw1", "cv", 1),
            cab("t4", "roll1", "gate", "saw1", "gate", 2),
            cab("t5", "saw1", "outL", "dly1", "inL", 0),
            cab("t6", "saw1", "outR", "dly1", "inR", 5),
            cab("t7", "dly1", "outL", "rvb2", "inL", 0),
            cab("t8", "dly1", "outR", "rvb2", "inR", 5),
            cab("t9", "rvb2", "outL", "mix1", "in1", 0),
            cab("t10", "rvb2", "outR", "mix1", "in2", 5),
            cab("t11", "kick1", "out", "mix1", "in3", 6),
            cab("t12", "mix1", "outL", "out1", "inL", 0),
            cab("t13", "mix1", "outR", "out1", "inR", 5)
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
            mod("lfo1", ModuleType.LFO, 0, 2, mapOf("rate" to 0.22f, "depth" to 2.2f)),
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

    // 8. Ambient Drone & Shimmer (90 BPM) — Evolving chord pad machine
    private fun ambientShimmer() = RackPatch(
        id = "factory_ambient_shimmer",
        name = "Ambient Drone & Shimmer",
        description = "Lush evolving stereo Supersaw pad progressing slowly through lush chords bathed in ping-pong delay & shimmer reverb.",
        rowCount = 2,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 90f, "div1" to 0f)),
            mod("chd1", ModuleType.SEQ_CHORD, 0, 1, mapOf("length" to 4f, "octave" to 2f, "gateLen" to 0.85f), customData = mapOf("roots" to "0,5,7,3", "types" to "2,2,3,2")),
            mod("saw1", ModuleType.SUPERSAW, 0, 2, mapOf("waves" to 7f, "detune" to 0.55f, "att" to 0.9f, "dec" to 1.5f, "sus" to 0.78f, "rel" to 3.2f, "gain" to 0.55f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 0, mapOf("timeL" to 440f, "timeR" to 660f, "feedback" to 0.62f, "mix" to 0.44f)),
            mod("rvb2", ModuleType.FX_RVB2, 1, 1, mapOf("decay" to 0.94f, "shimmer" to 0.65f, "mix" to 0.62f)),
            mod("out1", ModuleType.OUT, 1, 2, mapOf("gainDb" to -2.0f))
        ),
        cables = listOf(
            cab("s1", "clk1", "clk1", "chd1", "clk", 4),
            cab("s2", "chd1", "cv1", "saw1", "cv", 1),
            cab("s3", "chd1", "gate", "saw1", "gate", 2),
            cab("s4", "saw1", "outL", "dly1", "inL", 0),
            cab("s5", "saw1", "outR", "dly1", "inR", 5),
            cab("s6", "dly1", "outL", "rvb2", "inL", 0),
            cab("s7", "dly1", "outR", "rvb2", "inR", 5),
            cab("s8", "rvb2", "outL", "out1", "inL", 0),
            cab("s9", "rvb2", "outR", "out1", "inR", 5)
        )
    )

    // 9. Berlin School (108 BPM) — Hypnotic analog sequencer arp + sweeping filter & dotted delay
    private fun berlinSchool() = RackPatch(
        id = "factory_berlin_school",
        name = "Berlin School (108 BPM)",
        description = "108 BPM hypnotic analog 16th-note sequence with slow LFO filter sweeps, ping-pong delay & spacious shimmer reverb.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 108f, "div1" to 6f, "div2" to 2f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 0, 1,
                mapOf("octave" to 3f, "slideTime" to 0.03f, "gateLen" to 0.62f),
                customData = mapOf(
                    "notes" to "0,3,7,10,12,10,7,3,0,5,7,12,10,7,5,3",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0",
                    "gates" to "1111111111111111",
                    "accents" to "1000100010001010",
                    "slides" to "0000000000000000",
                    "vel" to "0.95,0.6,0.75,0.55,0.92,0.65,0.78,0.6,0.95,0.62,0.8,0.58,0.9,0.65,0.75,0.6"
                )
            ),
            mod("vco1", ModuleType.VCO, 0, 2, mapOf("coarse" to 0f, "fmAmt" to 0.0f)),
            mod("lfo1", ModuleType.LFO, 0, 3, mapOf("rate" to 0.11f, "depth" to 1.8f)),
            mod("env1", ModuleType.ENV, 1, 0, mapOf("att" to 0.008f, "dec" to 0.24f, "sus" to 0.18f, "rel" to 0.22f)),
            mod("vcf1", ModuleType.VCF, 1, 1, mapOf("cutoff" to 420f, "res" to 0.34f, "cvAmt" to 0.68f, "drive" to 1.15f)),
            mod("vca1", ModuleType.VCA, 1, 2, mapOf("lvl1" to 0.72f, "curve" to 0.3f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 0, mapOf("timeL" to 278f, "timeR" to 417f, "feedback" to 0.54f, "mix" to 0.42f)),
            mod("rvb2", ModuleType.FX_RVB2, 2, 1, mapOf("decay" to 0.88f, "shimmer" to 0.28f, "mix" to 0.36f)),
            mod("out1", ModuleType.OUT, 2, 2, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("bs1", "clk1", "clk1", "seq1", "clk", 4),
            cab("bs2", "seq1", "cv", "vco1", "pitch", 1),
            cab("bs3", "seq1", "gate", "env1", "gate", 2),
            cab("bs4", "vco1", "saw", "vcf1", "in", 0),
            cab("bs5", "env1", "env", "vcf1", "cutCv", 3),
            cab("bs6", "lfo1", "sin", "vcf1", "cutCv", 6),
            cab("bs7", "vcf1", "lp", "vca1", "in1", 0),
            cab("bs8", "env1", "env", "vca1", "cv1", 3),
            cab("bs9", "vca1", "mix", "dly1", "inL", 0),
            cab("bs10", "vca1", "mix", "dly1", "inR", 5),
            cab("bs11", "dly1", "outL", "rvb2", "inL", 0),
            cab("bs12", "dly1", "outR", "rvb2", "inR", 5),
            cab("bs13", "rvb2", "outL", "out1", "inL", 0),
            cab("bs14", "rvb2", "outR", "out1", "inR", 5)
        )
    )

    // 10. Synthwave (112 BPM) — Retro 80s pulsing saw bass + punchy drums + lush supersaw pad
    private fun synthwave() = RackPatch(
        id = "factory_synthwave",
        name = "Synthwave (112 BPM)",
        description = "112 BPM retro 80s pulsing saw bass, punchy kick & snare, and warm wide Supersaw chords in stereo delay and reverb.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 112f, "div1" to 6f, "div2" to 0f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.25f),
                customData = mapOf(
                    "r0" to "1000100010001000",
                    "r1" to "0000100000001000",
                    "r2" to "1010101010101010"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -1f, "decay" to 0.28f, "tone" to 0.52f, "snap" to 0.65f, "level" to 1.0f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "tune" to -1f, "decay" to 0.24f, "tone" to 0.62f, "snap" to 0.88f, "level" to 0.82f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to 1f, "decay" to 0.07f, "tone" to 0.72f, "snap" to 0.7f, "level" to 0.36f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 1, 0,
                mapOf("octave" to 2f, "slideTime" to 0.02f, "gateLen" to 0.65f),
                customData = mapOf(
                    "notes" to "0,0,0,0,0,0,0,0,5,5,5,5,7,7,3,3",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0",
                    "gates" to "1010101010101010",
                    "accents" to "1010101010101010",
                    "slides" to "0000000000000000",
                    "vel" to "0.95,0.6,0.9,0.6,0.95,0.6,0.9,0.6,0.95,0.6,0.9,0.6,0.95,0.6,0.9,0.6"
                )
            ),
            mod("vco1", ModuleType.VCO, 1, 1, mapOf("coarse" to -12f, "fmAmt" to 0.0f)),
            mod("env1", ModuleType.ENV, 1, 2, mapOf("att" to 0.005f, "dec" to 0.14f, "sus" to 0.22f, "rel" to 0.09f)),
            mod("vcf1", ModuleType.VCF, 1, 3, mapOf("cutoff" to 380f, "res" to 0.24f, "cvAmt" to 0.65f, "drive" to 1.2f)),
            mod("vca1", ModuleType.VCA, 1, 4, mapOf("lvl1" to 0.7f, "curve" to 0.25f)),
            mod("chd1", ModuleType.SEQ_CHORD, 2, 0, mapOf("length" to 4f, "octave" to 3f, "gateLen" to 0.9f), customData = mapOf("roots" to "0,8,5,7", "types" to "2,0,2,0")),
            mod("saw1", ModuleType.SUPERSAW, 2, 1, mapOf("waves" to 7f, "detune" to 0.42f, "att" to 0.18f, "dec" to 0.8f, "sus" to 0.72f, "rel" to 1.2f, "gain" to 0.42f)),
            mod("mix1", ModuleType.MIX_4, 2, 2, mapOf("l1" to 0.9f, "l2" to 0.78f, "l3" to 0.45f, "l4" to 0.82f)),
            mod("rvb2", ModuleType.FX_RVB2, 2, 3, mapOf("decay" to 0.82f, "shimmer" to 0.22f, "mix" to 0.32f)),
            mod("out1", ModuleType.OUT, 2, 4, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("sw1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("sw2", "clk1", "clk1", "seq1", "clk", 4),
            cab("sw3", "clk1", "clk2", "chd1", "clk", 4),
            cab("sw4", "dseq1", "t1", "kick1", "trig", 2),
            cab("sw5", "dseq1", "t2", "snare1", "trig", 5),
            cab("sw6", "dseq1", "t3", "hat1", "trig", 4),
            cab("sw7", "seq1", "cv", "vco1", "pitch", 1),
            cab("sw8", "seq1", "gate", "env1", "gate", 2),
            cab("sw9", "vco1", "saw", "vcf1", "in", 0),
            cab("sw10", "env1", "env", "vcf1", "cutCv", 3),
            cab("sw11", "vcf1", "lp", "vca1", "in1", 0),
            cab("sw12", "env1", "env", "vca1", "cv1", 3),
            cab("sw13", "chd1", "cv1", "saw1", "cv", 1),
            cab("sw14", "chd1", "gate", "saw1", "gate", 2),
            cab("sw15", "kick1", "out", "mix1", "in1", 6),
            cab("sw16", "snare1", "out", "mix1", "in2", 5),
            cab("sw17", "hat1", "out", "mix1", "in3", 2),
            cab("sw18", "vca1", "mix", "mix1", "in4", 0),
            cab("sw19", "saw1", "outL", "rvb2", "inL", 0),
            cab("sw20", "saw1", "outR", "rvb2", "inR", 5),
            cab("sw21", "mix1", "outL", "rvb2", "inL", 0),
            cab("sw22", "mix1", "outR", "rvb2", "inR", 5),
            cab("sw23", "rvb2", "outL", "out1", "inL", 0),
            cab("sw24", "rvb2", "outR", "out1", "inR", 5)
        )
    )

    // 11. Psychedelic Rock & Jam Electronics (116 BPM) — Phased plucked jam lead + groove
    private fun psychedelicRock() = RackPatch(
        id = "factory_psychedelic_rock",
        name = "Psychedelic Rock & Jam",
        description = "116 BPM swirling phased plucked lead with resonant delay echoes over a loose jam-band drum groove.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 116f, "div1" to 6f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.25f),
                customData = mapOf(
                    "r0" to "1000010010100000",
                    "r1" to "0000100000001001",
                    "r2" to "1010101010101110"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to 0f, "decay" to 0.26f, "tone" to 0.48f, "snap" to 0.55f, "level" to 0.92f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "tune" to 1f, "decay" to 0.2f, "tone" to 0.65f, "snap" to 0.72f, "level" to 0.74f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to 0f, "decay" to 0.08f, "tone" to 0.68f, "snap" to 0.6f, "level" to 0.4f)),
            mod("roll1", ModuleType.SEQ_ROLL, 1, 0, customData = mapOf("steps" to "0,-1,3,5,7,-1,10,7,5,3,0,-1,7,10,12,10")),
            mod("plk1", ModuleType.PLUCK, 1, 1, mapOf("engine" to 0f, "structure" to 0.48f, "brightness" to 0.76f, "damping" to 0.72f, "gain" to 1.0f)),
            mod("phs1", ModuleType.FX_PHASE, 1, 2, mapOf("rate" to 0.38f, "depth" to 0.82f, "center" to 650f, "feedback" to 0.55f, "mix" to 0.68f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 0, mapOf("timeL" to 258f, "timeR" to 388f, "feedback" to 0.52f, "mix" to 0.38f)),
            mod("rvb2", ModuleType.FX_RVB2, 2, 1, mapOf("decay" to 0.84f, "shimmer" to 0.2f, "mix" to 0.32f)),
            mod("mix1", ModuleType.MIX_4, 2, 2, mapOf("l1" to 0.9f, "l2" to 0.72f, "l3" to 0.42f, "l4" to 0.92f)),
            mod("out1", ModuleType.OUT, 2, 3, mapOf("gainDb" to -1.0f))
        ),
        cables = listOf(
            cab("pr1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("pr2", "clk1", "clk1", "roll1", "clk", 4),
            cab("pr3", "dseq1", "t1", "kick1", "trig", 2),
            cab("pr4", "dseq1", "t2", "snare1", "trig", 5),
            cab("pr5", "dseq1", "t3", "hat1", "trig", 4),
            cab("pr6", "roll1", "cv", "plk1", "pitch", 1),
            cab("pr7", "roll1", "gate", "plk1", "strum", 2),
            cab("pr8", "plk1", "outL", "phs1", "inL", 0),
            cab("pr9", "plk1", "outR", "phs1", "inR", 5),
            cab("pr10", "phs1", "outL", "dly1", "inL", 0),
            cab("pr11", "phs1", "outR", "dly1", "inR", 5),
            cab("pr12", "dly1", "outL", "rvb2", "inL", 0),
            cab("pr13", "dly1", "outR", "rvb2", "inR", 5),
            cab("pr14", "kick1", "out", "mix1", "in1", 6),
            cab("pr15", "snare1", "out", "mix1", "in2", 5),
            cab("pr16", "hat1", "out", "mix1", "in3", 2),
            cab("pr17", "rvb2", "outL", "mix1", "in4", 0),
            cab("pr18", "mix1", "outL", "out1", "inL", 0),
            cab("pr19", "mix1", "outR", "out1", "inR", 5)
        )
    )

    // 12. IDM & Glitch (132 BPM) — Euclidean rhythms + Turing random FM + bitcrush & granular cloud
    private fun idmGlitch() = RackPatch(
        id = "factory_idm_glitch",
        name = "IDM & Glitch (132 BPM)",
        description = "132 BPM Euclidean micro-percussion, Turing random FM blips, bitcrushing & granular stutter textures.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 132f, "div1" to 6f)),
            mod("euc1", ModuleType.EUCLID, 0, 1, mapOf("s1" to 16f, "f1" to 5f, "r1" to 0f, "s2" to 12f, "f2" to 7f, "r2" to 2f, "s3" to 15f, "f3" to 4f, "r3" to 1f)),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -1f, "decay" to 0.14f, "tone" to 0.5f, "snap" to 0.85f, "level" to 0.92f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 3f, "tune" to 3f, "decay" to 0.045f, "tone" to 0.85f, "snap" to 0.9f, "level" to 0.48f)),
            mod("rnd1", ModuleType.SEQ_RAND, 1, 0, mapOf("lock" to 0.55f, "length" to 8f, "range" to 1.75f, "density" to 0.72f)),
            mod("fm1", ModuleType.FM_OP, 1, 1, mapOf("ratio" to 3.5f, "index" to 3.2f, "feedback" to 0.35f, "decay" to 0.18f, "modEnv" to 0.78f)),
            mod("bit1", ModuleType.FX_BIT, 1, 2, mapOf("bits" to 6f, "downsample" to 5f, "mix" to 0.48f)),
            mod("grn1", ModuleType.FX_GRAIN, 2, 0, mapOf("size" to 0.08f, "density" to 0.78f, "pitch" to 12f)),
            mod("mix1", ModuleType.MIX_4, 2, 1, mapOf("l1" to 0.92f, "l2" to 0.58f, "l3" to 0.75f, "l4" to 0.65f)),
            mod("out1", ModuleType.OUT, 2, 2, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("id1", "clk1", "clk1", "euc1", "clk", 4),
            cab("id2", "clk1", "clk1", "rnd1", "clk", 4),
            cab("id3", "euc1", "out1", "kick1", "trig", 2),
            cab("id4", "euc1", "out2", "hat1", "trig", 4),
            cab("id5", "rnd1", "cv", "fm1", "pitch", 1),
            cab("id6", "euc1", "out3", "fm1", "gate", 2),
            cab("id7", "fm1", "out", "bit1", "inL", 0),
            cab("id8", "fm1", "out", "bit1", "inR", 5),
            cab("id9", "bit1", "outL", "grn1", "inL", 0),
            cab("id10", "bit1", "outR", "grn1", "inR", 5),
            cab("id11", "kick1", "out", "mix1", "in1", 6),
            cab("id12", "hat1", "out", "mix1", "in2", 2),
            cab("id13", "bit1", "outL", "mix1", "in3", 0),
            cab("id14", "grn1", "outL", "mix1", "in4", 5),
            cab("id15", "mix1", "outL", "out1", "inL", 0),
            cab("id16", "mix1", "outR", "out1", "inR", 5)
        )
    )

    // 13. Progressive Trance (128 BPM) — Driving 4/4 kick, rolling bass & wide supersaw chords
    private fun progressiveTrance() = RackPatch(
        id = "factory_progressive_trance",
        name = "Progressive Trance (128 BPM)",
        description = "128 BPM driving 4/4 kick, offbeat hats, rolling muted bassline & wide evolving Supersaw chords bathed in delay and shimmer.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 128f, "div1" to 6f, "div2" to 0f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.2f),
                customData = mapOf(
                    "r0" to "1000100010001000",
                    "r1" to "0010001000100010",
                    "r2" to "0000100000001000"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -2f, "decay" to 0.24f, "tone" to 0.46f, "snap" to 0.72f, "level" to 1.0f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 3f, "tune" to 2f, "decay" to 0.085f, "tone" to 0.75f, "snap" to 0.8f, "level" to 0.44f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 1f, "tune" to 0f, "decay" to 0.16f, "tone" to 0.6f, "snap" to 0.85f, "level" to 0.68f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 1, 0,
                mapOf("octave" to 2f, "slideTime" to 0.03f, "gateLen" to 0.62f),
                customData = mapOf(
                    "notes" to "0,0,0,0,0,0,0,0,3,3,3,3,5,5,7,5",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0",
                    "gates" to "0111011101110111",
                    "accents" to "0010001000100010",
                    "slides" to "0000000000000000",
                    "vel" to "0,0.6,0.92,0.82,0,0.6,0.92,0.82,0,0.6,0.92,0.82,0,0.6,0.92,0.82"
                )
            ),
            mod("vco1", ModuleType.VCO, 1, 1, mapOf("coarse" to -12f, "fmAmt" to 0.0f)),
            mod("env1", ModuleType.ENV, 1, 2, mapOf("att" to 0.004f, "dec" to 0.11f, "sus" to 0.1f, "rel" to 0.06f)),
            mod("vcf1", ModuleType.VCF, 1, 3, mapOf("cutoff" to 260f, "res" to 0.22f, "cvAmt" to 0.68f, "drive" to 1.2f)),
            mod("vca1", ModuleType.VCA, 1, 4, mapOf("lvl1" to 0.66f, "curve" to 0.25f)),
            mod("chd1", ModuleType.SEQ_CHORD, 2, 0, mapOf("length" to 4f, "octave" to 3f, "gateLen" to 0.88f), customData = mapOf("roots" to "0,3,5,7", "types" to "2,0,2,2")),
            mod("saw1", ModuleType.SUPERSAW, 2, 1, mapOf("waves" to 7f, "detune" to 0.48f, "att" to 0.45f, "dec" to 1.1f, "sus" to 0.74f, "rel" to 1.8f, "gain" to 0.44f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 2, mapOf("timeL" to 234f, "timeR" to 352f, "feedback" to 0.48f, "mix" to 0.34f)),
            mod("rvb2", ModuleType.FX_RVB2, 2, 3, mapOf("decay" to 0.9f, "shimmer" to 0.45f, "mix" to 0.42f)),
            mod("mix1", ModuleType.MIX_4, 2, 4, mapOf("l1" to 0.92f, "l2" to 0.55f, "l3" to 0.82f, "l4" to 0.86f)),
            mod("out1", ModuleType.OUT, 2, 5, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("pt1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("pt2", "clk1", "clk1", "seq1", "clk", 4),
            cab("pt3", "clk1", "clk2", "chd1", "clk", 4),
            cab("pt4", "dseq1", "t1", "kick1", "trig", 2),
            cab("pt5", "dseq1", "t2", "hat1", "trig", 4),
            cab("pt6", "dseq1", "t3", "snare1", "trig", 5),
            cab("pt7", "seq1", "cv", "vco1", "pitch", 1),
            cab("pt8", "seq1", "gate", "env1", "gate", 2),
            cab("pt9", "vco1", "saw", "vcf1", "in", 0),
            cab("pt10", "env1", "env", "vcf1", "cutCv", 3),
            cab("pt11", "vcf1", "lp", "vca1", "in1", 0),
            cab("pt12", "env1", "env", "vca1", "cv1", 3),
            cab("pt13", "chd1", "cv1", "saw1", "cv", 1),
            cab("pt14", "chd1", "gate", "saw1", "gate", 2),
            cab("pt15", "saw1", "outL", "dly1", "inL", 0),
            cab("pt16", "saw1", "outR", "dly1", "inR", 5),
            cab("pt17", "dly1", "outL", "rvb2", "inL", 0),
            cab("pt18", "dly1", "outR", "rvb2", "inR", 5),
            cab("pt19", "kick1", "out", "mix1", "in1", 6),
            cab("pt20", "hat1", "out", "mix1", "in2", 2),
            cab("pt21", "vca1", "mix", "mix1", "in3", 0),
            cab("pt22", "rvb2", "outL", "mix1", "in4", 5),
            cab("pt23", "mix1", "outL", "out1", "inL", 0),
            cab("pt24", "mix1", "outR", "out1", "inR", 5)
        )
    )

    // 14. Lo-Fi Hip-Hop / Boom Bap (86 BPM) — Dusty drums, warm chords & vinyl turntable
    private fun lofiHipHop() = RackPatch(
        id = "factory_lofi_hiphop",
        name = "Lo-Fi Hip-Hop (86 BPM)",
        description = "86 BPM dusty boom-bap drums, warm detuned chord stabs & crackly vinyl turntable saturation.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 86f, "div1" to 6f, "div2" to 0f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.28f),
                customData = mapOf(
                    "r0" to "1000000100100000",
                    "r1" to "0000100000001000",
                    "r2" to "1010101010111010"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -1f, "decay" to 0.28f, "tone" to 0.38f, "snap" to 0.55f, "level" to 0.95f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "tune" to -2f, "decay" to 0.22f, "tone" to 0.45f, "snap" to 0.65f, "level" to 0.78f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to -1f, "decay" to 0.06f, "tone" to 0.52f, "snap" to 0.5f, "level" to 0.35f)),
            mod("chd1", ModuleType.SEQ_CHORD, 1, 0, mapOf("length" to 4f, "octave" to 3f, "gateLen" to 0.9f), customData = mapOf("roots" to "2,7,0,5", "types" to "2,2,2,0")),
            mod("saw1", ModuleType.SUPERSAW, 1, 1, mapOf("waves" to 5f, "detune" to 0.35f, "att" to 0.08f, "dec" to 0.9f, "sus" to 0.65f, "rel" to 1.4f, "gain" to 0.42f)),
            mod("vcf1", ModuleType.VCF, 1, 2, mapOf("cutoff" to 920f, "res" to 0.14f, "drive" to 1.25f)),
            mod("bit1", ModuleType.FX_BIT, 2, 0, mapOf("bits" to 10f, "downsample" to 2f, "mix" to 0.28f)),
            mod("vin1", ModuleType.FX_VINYL, 2, 1, mapOf("crackle" to 0.42f, "hiss" to 0.22f, "wow" to 0.32f, "wear" to 0.45f)),
            mod("mix1", ModuleType.MIX_4, 2, 2, mapOf("l1" to 0.9f, "l2" to 0.74f, "l3" to 0.4f, "l4" to 0.85f)),
            mod("out1", ModuleType.OUT, 2, 3, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("lf1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("lf2", "clk1", "clk2", "chd1", "clk", 4),
            cab("lf3", "dseq1", "t1", "kick1", "trig", 2),
            cab("lf4", "dseq1", "t2", "snare1", "trig", 5),
            cab("lf5", "dseq1", "t3", "hat1", "trig", 4),
            cab("lf6", "chd1", "cv1", "saw1", "cv", 1),
            cab("lf7", "chd1", "gate", "saw1", "gate", 2),
            cab("lf8", "saw1", "outL", "vcf1", "in", 0),
            cab("lf9", "kick1", "out", "mix1", "in1", 6),
            cab("lf10", "snare1", "out", "mix1", "in2", 5),
            cab("lf11", "hat1", "out", "mix1", "in3", 2),
            cab("lf12", "vcf1", "lp", "mix1", "in4", 0),
            cab("lf13", "mix1", "outL", "bit1", "inL", 0),
            cab("lf14", "mix1", "outR", "bit1", "inR", 5),
            cab("lf15", "bit1", "outL", "vin1", "inL", 0),
            cab("lf16", "bit1", "outR", "vin1", "inR", 5),
            cab("lf17", "vin1", "outL", "out1", "inL", 0),
            cab("lf18", "vin1", "outR", "out1", "inR", 5)
        )
    )

    // 15. Drum & Bass / Jungle (174 BPM) — Fast break groove + gritty FM bass
    private fun drumAndBass() = RackPatch(
        id = "factory_dnb_jungle",
        name = "Drum & Bass (174 BPM)",
        description = "174 BPM fast two-step breakbeat with snappy kick/snare, crisp hats & distorted FM bassline.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 174f, "div1" to 6f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.18f),
                customData = mapOf(
                    "r0" to "1000000000100000",
                    "r1" to "0000100000001000",
                    "r2" to "1010101010101010"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to 1f, "decay" to 0.16f, "tone" to 0.58f, "snap" to 0.9f, "level" to 1.0f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "tune" to 2f, "decay" to 0.14f, "tone" to 0.72f, "snap" to 0.95f, "level" to 0.88f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to 3f, "decay" to 0.045f, "tone" to 0.82f, "snap" to 0.85f, "level" to 0.42f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 1, 0,
                mapOf("octave" to 1f, "slideTime" to 0.05f, "gateLen" to 0.85f),
                customData = mapOf(
                    "notes" to "0,0,0,0,0,0,3,3,5,5,5,5,2,2,0,0",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0",
                    "gates" to "1000100010001000",
                    "accents" to "1000100010001000",
                    "slides" to "0000001100000011",
                    "vel" to "1.0,0.5,0.5,0.5,0.9,0.5,0.8,0.5,1.0,0.5,0.5,0.5,0.9,0.5,0.8,0.5"
                )
            ),
            mod("fm1", ModuleType.FM_OP, 1, 1, mapOf("ratio" to 2.0f, "index" to 2.8f, "feedback" to 0.3f, "decay" to 0.48f, "modEnv" to 0.72f)),
            mod("dst1", ModuleType.FX_DIST, 1, 2, mapOf("mode" to 1f, "drive" to 3.8f, "tone" to 2800f, "mix" to 0.55f)),
            mod("mix1", ModuleType.MIX_4, 2, 0, mapOf("l1" to 0.95f, "l2" to 0.85f, "l3" to 0.48f, "l4" to 0.78f)),
            mod("out1", ModuleType.OUT, 2, 1, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("db1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("db2", "clk1", "clk1", "seq1", "clk", 4),
            cab("db3", "dseq1", "t1", "kick1", "trig", 2),
            cab("db4", "dseq1", "t2", "snare1", "trig", 5),
            cab("db5", "dseq1", "t3", "hat1", "trig", 4),
            cab("db6", "seq1", "cv", "fm1", "pitch", 1),
            cab("db7", "seq1", "gate", "fm1", "gate", 2),
            cab("db8", "fm1", "out", "dst1", "inL", 0),
            cab("db9", "fm1", "out", "dst1", "inR", 5),
            cab("db10", "kick1", "out", "mix1", "in1", 6),
            cab("db11", "snare1", "out", "mix1", "in2", 5),
            cab("db12", "hat1", "out", "mix1", "in3", 2),
            cab("db13", "dst1", "outL", "mix1", "in4", 0),
            cab("db14", "mix1", "outL", "out1", "inL", 0),
            cab("db15", "mix1", "outR", "out1", "inR", 5)
        )
    )

    // 16. Dubstep / Bass Music (140 BPM) — Half-time drums + LFO wobble bass
    private fun dubstep() = RackPatch(
        id = "factory_dubstep",
        name = "Dubstep (140 BPM)",
        description = "140 BPM heavy half-time drums with LFO-modulated resonant wobble bass & tube/fold distortion.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 140f, "div1" to 6f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.25f),
                customData = mapOf(
                    "r0" to "1000000000100000",
                    "r1" to "0000000010000000",
                    "r2" to "1000100010001010"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -2f, "decay" to 0.34f, "tone" to 0.42f, "snap" to 0.8f, "level" to 1.05f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "tune" to 0f, "decay" to 0.28f, "tone" to 0.65f, "snap" to 0.95f, "level" to 0.92f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to 1f, "decay" to 0.06f, "tone" to 0.72f, "snap" to 0.7f, "level" to 0.38f)),
            mod("vco1", ModuleType.VCO, 1, 0, mapOf("coarse" to -24f, "fmAmt" to 0.0f)),
            mod("lfo1", ModuleType.LFO, 1, 1, mapOf("rate" to 4.6f, "depth" to 3.8f)),
            mod("vcf1", ModuleType.VCF, 1, 2, mapOf("cutoff" to 320f, "res" to 0.58f, "cvAmt" to 0.85f, "drive" to 1.8f)),
            mod("dst1", ModuleType.FX_DIST, 1, 3, mapOf("mode" to 2f, "drive" to 4.5f, "tone" to 3200f, "mix" to 0.62f)),
            mod("mix1", ModuleType.MIX_4, 2, 0, mapOf("l1" to 0.95f, "l2" to 0.88f, "l3" to 0.38f, "l4" to 0.72f)),
            mod("out1", ModuleType.OUT, 2, 1, mapOf("gainDb" to -2.0f))
        ),
        cables = listOf(
            cab("ds1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("ds2", "dseq1", "t1", "kick1", "trig", 2),
            cab("ds3", "dseq1", "t2", "snare1", "trig", 5),
            cab("ds4", "dseq1", "t3", "hat1", "trig", 4),
            cab("ds5", "vco1", "saw", "vcf1", "in", 0),
            cab("ds6", "lfo1", "sin", "vcf1", "cutCv", 3),
            cab("ds7", "vcf1", "lp", "dst1", "inL", 0),
            cab("ds8", "vcf1", "lp", "dst1", "inR", 5),
            cab("ds9", "kick1", "out", "mix1", "in1", 6),
            cab("ds10", "snare1", "out", "mix1", "in2", 5),
            cab("ds11", "hat1", "out", "mix1", "in3", 2),
            cab("ds12", "dst1", "outL", "mix1", "in4", 0),
            cab("ds13", "mix1", "outL", "out1", "inL", 0),
            cab("ds14", "mix1", "outR", "out1", "inR", 5)
        )
    )

    // 17. Deep House (122 BPM) — Four-on-the-floor groove + warm filtered chord stabs
    private fun deepHouse() = RackPatch(
        id = "factory_deep_house",
        name = "Deep House (122 BPM)",
        description = "122 BPM four-on-the-floor kick, offbeat hats & lush filtered Supersaw chords in stereo delay and reverb.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 122f, "div1" to 6f, "div2" to 2f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.22f),
                customData = mapOf(
                    "r0" to "1000100010001000",
                    "r1" to "0010001000100010",
                    "r2" to "0000100000001000"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -2f, "decay" to 0.28f, "tone" to 0.4f, "snap" to 0.58f, "level" to 0.98f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 3f, "tune" to 1f, "decay" to 0.08f, "tone" to 0.68f, "snap" to 0.72f, "level" to 0.44f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 1f, "tune" to -1f, "decay" to 0.16f, "tone" to 0.52f, "snap" to 0.7f, "level" to 0.62f)),
            mod("chd1", ModuleType.SEQ_CHORD, 1, 0, mapOf("length" to 4f, "octave" to 3f, "gateLen" to 0.55f), customData = mapOf("roots" to "0,5,7,3", "types" to "2,2,3,2")),
            mod("saw1", ModuleType.SUPERSAW, 1, 1, mapOf("waves" to 7f, "detune" to 0.44f, "att" to 0.02f, "dec" to 0.48f, "sus" to 0.28f, "rel" to 0.65f, "gain" to 0.52f)),
            mod("vcf1", ModuleType.VCF, 1, 2, mapOf("cutoff" to 620f, "res" to 0.22f, "drive" to 1.15f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 0, mapOf("timeL" to 246f, "timeR" to 369f, "feedback" to 0.45f, "mix" to 0.32f)),
            mod("rvb2", ModuleType.FX_RVB2, 2, 1, mapOf("decay" to 0.82f, "shimmer" to 0.18f, "mix" to 0.28f)),
            mod("mix1", ModuleType.MIX_4, 2, 2, mapOf("l1" to 0.94f, "l2" to 0.52f, "l3" to 0.66f, "l4" to 0.84f)),
            mod("out1", ModuleType.OUT, 2, 3, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("dh1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("dh2", "clk1", "clk2", "chd1", "clk", 4),
            cab("dh3", "dseq1", "t1", "kick1", "trig", 2),
            cab("dh4", "dseq1", "t2", "hat1", "trig", 4),
            cab("dh5", "dseq1", "t3", "snare1", "trig", 5),
            cab("dh6", "chd1", "cv1", "saw1", "cv", 1),
            cab("dh7", "chd1", "gate", "saw1", "gate", 2),
            cab("dh8", "saw1", "outL", "vcf1", "in", 0),
            cab("dh9", "vcf1", "lp", "dly1", "inL", 0),
            cab("dh10", "vcf1", "lp", "dly1", "inR", 5),
            cab("dh11", "dly1", "outL", "rvb2", "inL", 0),
            cab("dh12", "dly1", "outR", "rvb2", "inR", 5),
            cab("dh13", "kick1", "out", "mix1", "in1", 6),
            cab("dh14", "hat1", "out", "mix1", "in2", 2),
            cab("dh15", "snare1", "out", "mix1", "in3", 5),
            cab("dh16", "rvb2", "outL", "mix1", "in4", 0),
            cab("dh17", "mix1", "outL", "out1", "inL", 0),
            cab("dh18", "mix1", "outR", "out1", "inR", 5)
        )
    )

    // 18. Breakbeat / Electro (128 BPM) — Syncopated electro beat + phased FM stabs
    private fun breakbeatElectro() = RackPatch(
        id = "factory_breakbeat_electro",
        name = "Breakbeat / Electro (128 BPM)",
        description = "128 BPM syncopated electro drum pattern with dry phased FM synth stabs.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 128f, "div1" to 6f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.2f),
                customData = mapOf(
                    "r0" to "1001001000100000",
                    "r1" to "0000100000001000",
                    "r2" to "1010101010111010"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -1f, "decay" to 0.3f, "tone" to 0.52f, "snap" to 0.8f, "level" to 1.0f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "tune" to 1f, "decay" to 0.18f, "tone" to 0.7f, "snap" to 0.92f, "level" to 0.84f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to 2f, "decay" to 0.055f, "tone" to 0.78f, "snap" to 0.82f, "level" to 0.42f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 1, 0,
                mapOf("octave" to 2f, "slideTime" to 0.02f, "gateLen" to 0.45f),
                customData = mapOf(
                    "notes" to "0,0,7,0,3,0,10,7,0,0,5,3,0,0,7,5",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0",
                    "gates" to "1010010110100101",
                    "accents" to "1010000110100001",
                    "slides" to "0000000000000000",
                    "vel" to "0.95,0.6,0.85,0.6,0.7,0.8,0.6,0.9,0.95,0.6,0.85,0.6,0.7,0.8,0.6,0.9"
                )
            ),
            mod("fm1", ModuleType.FM_OP, 1, 1, mapOf("ratio" to 2.5f, "index" to 2.6f, "feedback" to 0.25f, "decay" to 0.22f, "modEnv" to 0.8f)),
            mod("phs1", ModuleType.FX_PHASE, 1, 2, mapOf("rate" to 0.72f, "depth" to 0.65f, "center" to 900f, "feedback" to 0.48f, "mix" to 0.5f)),
            mod("mix1", ModuleType.MIX_4, 2, 0, mapOf("l1" to 0.94f, "l2" to 0.82f, "l3" to 0.45f, "l4" to 0.78f)),
            mod("out1", ModuleType.OUT, 2, 1, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("be1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("be2", "clk1", "clk1", "seq1", "clk", 4),
            cab("be3", "dseq1", "t1", "kick1", "trig", 2),
            cab("be4", "dseq1", "t2", "snare1", "trig", 5),
            cab("be5", "dseq1", "t3", "hat1", "trig", 4),
            cab("be6", "seq1", "cv", "fm1", "pitch", 1),
            cab("be7", "seq1", "gate", "fm1", "gate", 2),
            cab("be8", "fm1", "out", "phs1", "inL", 0),
            cab("be9", "fm1", "out", "phs1", "inR", 5),
            cab("be10", "kick1", "out", "mix1", "in1", 6),
            cab("be11", "snare1", "out", "mix1", "in2", 5),
            cab("be12", "hat1", "out", "mix1", "in3", 2),
            cab("be13", "phs1", "outL", "mix1", "in4", 0),
            cab("be14", "mix1", "outL", "out1", "inL", 0),
            cab("be15", "mix1", "outR", "out1", "inR", 5)
        )
    )

    // 19. Downtempo / Trip-Hop (88 BPM) — Heavy slow drums + moody filtered bass & delay
    private fun downtempoTripHop() = RackPatch(
        id = "factory_downtempo_triphop",
        name = "Downtempo / Trip-Hop (88 BPM)",
        description = "88 BPM moody trip-hop beat, deep plucked echoes & warm filtered pad in cavernous delay and reverb.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 88f, "div1" to 6f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.3f),
                customData = mapOf(
                    "r0" to "1000000000100000",
                    "r1" to "0000100000001000",
                    "r2" to "1010100010101000"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -3f, "decay" to 0.36f, "tone" to 0.35f, "snap" to 0.6f, "level" to 1.0f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "tune" to -2f, "decay" to 0.28f, "tone" to 0.48f, "snap" to 0.72f, "level" to 0.8f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to -1f, "decay" to 0.08f, "tone" to 0.56f, "snap" to 0.55f, "level" to 0.34f)),
            mod("roll1", ModuleType.SEQ_ROLL, 1, 0, customData = mapOf("steps" to "0,-1,-1,3,-1,7,-1,-1,5,-1,-1,3,-1,0,-1,-1")),
            mod("plk1", ModuleType.PLUCK, 1, 1, mapOf("engine" to 0f, "structure" to 0.38f, "brightness" to 0.58f, "damping" to 0.68f, "gain" to 0.95f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 0, mapOf("timeL" to 341f, "timeR" to 511f, "feedback" to 0.58f, "mix" to 0.44f)),
            mod("rvb2", ModuleType.FX_RVB2, 2, 1, mapOf("decay" to 0.92f, "shimmer" to 0.25f, "mix" to 0.42f)),
            mod("mix1", ModuleType.MIX_4, 2, 2, mapOf("l1" to 0.92f, "l2" to 0.76f, "l3" to 0.38f, "l4" to 0.86f)),
            mod("out1", ModuleType.OUT, 2, 3, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("dt1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("dt2", "clk1", "clk1", "roll1", "clk", 4),
            cab("dt3", "dseq1", "t1", "kick1", "trig", 2),
            cab("dt4", "dseq1", "t2", "snare1", "trig", 5),
            cab("dt5", "dseq1", "t3", "hat1", "trig", 4),
            cab("dt6", "roll1", "cv", "plk1", "pitch", 1),
            cab("dt7", "roll1", "gate", "plk1", "strum", 2),
            cab("dt8", "plk1", "outL", "dly1", "inL", 0),
            cab("dt9", "plk1", "outR", "dly1", "inR", 5),
            cab("dt10", "dly1", "outL", "rvb2", "inL", 0),
            cab("dt11", "dly1", "outR", "rvb2", "inR", 5),
            cab("dt12", "kick1", "out", "mix1", "in1", 6),
            cab("dt13", "snare1", "out", "mix1", "in2", 5),
            cab("dt14", "hat1", "out", "mix1", "in3", 2),
            cab("dt15", "rvb2", "outL", "mix1", "in4", 0),
            cab("dt16", "mix1", "outL", "out1", "inL", 0),
            cab("dt17", "mix1", "outR", "out1", "inR", 5)
        )
    )

    // 20. Chiptune / 8-Bit (142 BPM) — Fast arpeggios + bitcrushed square/pulse tone
    private fun chiptune() = RackPatch(
        id = "factory_chiptune",
        name = "Chiptune / 8-Bit (142 BPM)",
        description = "142 BPM fast retro arcade arpeggio run through heavy bitcrushing & sample-rate decimation.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 142f, "div1" to 6f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 0, 1,
                mapOf("octave" to 4f, "slideTime" to 0.0f, "gateLen" to 0.55f),
                customData = mapOf(
                    "notes" to "0,4,7,12,7,4,0,4,5,9,12,17,12,9,5,9",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0",
                    "gates" to "1111111111111111",
                    "accents" to "1000100010001000",
                    "slides" to "0000000000000000",
                    "vel" to "0.9,0.75,0.8,0.95,0.8,0.75,0.85,0.75,0.9,0.75,0.8,0.95,0.8,0.75,0.85,0.75"
                )
            ),
            mod("vco1", ModuleType.VCO, 0, 2, mapOf("coarse" to 0f, "fmAmt" to 0.0f)),
            mod("env1", ModuleType.ENV, 1, 0, mapOf("att" to 0.002f, "dec" to 0.12f, "sus" to 0.25f, "rel" to 0.04f)),
            mod("vca1", ModuleType.VCA, 1, 1, mapOf("lvl1" to 0.72f, "curve" to 0.1f)),
            mod("bit1", ModuleType.FX_BIT, 1, 2, mapOf("bits" to 4f, "downsample" to 8f, "mix" to 0.72f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 0, mapOf("timeL" to 105f, "timeR" to 211f, "feedback" to 0.28f, "mix" to 0.22f)),
            mod("out1", ModuleType.OUT, 2, 1, mapOf("gainDb" to -2.0f))
        ),
        cables = listOf(
            cab("ct1", "clk1", "clk1", "seq1", "clk", 4),
            cab("ct2", "seq1", "cv", "vco1", "pitch", 1),
            cab("ct3", "seq1", "gate", "env1", "gate", 2),
            cab("ct4", "vco1", "pls", "vca1", "in1", 0),
            cab("ct5", "env1", "env", "vca1", "cv1", 3),
            cab("ct6", "vca1", "mix", "bit1", "inL", 0),
            cab("ct7", "vca1", "mix", "bit1", "inR", 5),
            cab("ct8", "bit1", "outL", "dly1", "inL", 0),
            cab("ct9", "bit1", "outR", "dly1", "inR", 5),
            cab("ct10", "dly1", "outL", "out1", "inL", 0),
            cab("ct11", "dly1", "outR", "out1", "inR", 5)
        )
    )

    // 21. Drone / Dark Ambient (64 BPM) — Slow evolving FM texture + granular cloud & vast reverb
    private fun darkAmbientDrone() = RackPatch(
        id = "factory_dark_ambient_drone",
        name = "Dark Ambient Drone (64 BPM)",
        description = "64 BPM deep evolving FM drone washed through stereo phasing, granular clouds & massive shimmer reverb.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 64f, "div1" to 0f)),
            mod("lfo1", ModuleType.LFO, 0, 1, mapOf("rate" to 0.06f, "depth" to 0.18f)),
            mod("vco1", ModuleType.VCO, 0, 2, mapOf("coarse" to -24f, "fmAmt" to 0.12f)),
            mod("phs1", ModuleType.FX_PHASE, 1, 0, mapOf("rate" to 0.08f, "depth" to 0.85f, "center" to 380f, "feedback" to 0.62f, "mix" to 0.68f)),
            mod("grn1", ModuleType.FX_GRAIN, 1, 1, mapOf("size" to 0.34f, "density" to 0.82f, "pitch" to -12f)),
            mod("rvb2", ModuleType.FX_RVB2, 2, 0, mapOf("decay" to 0.96f, "shimmer" to 0.35f, "mix" to 0.72f)),
            mod("out1", ModuleType.OUT, 2, 1, mapOf("gainDb" to -2.5f))
        ),
        cables = listOf(
            cab("da1", "lfo1", "sin", "vco1", "pitch", 3),
            cab("da2", "vco1", "saw", "phs1", "inL", 0),
            cab("da3", "vco1", "sin", "phs1", "inR", 5),
            cab("da4", "phs1", "outL", "grn1", "inL", 0),
            cab("da5", "phs1", "outR", "grn1", "inR", 5),
            cab("da6", "grn1", "outL", "rvb2", "inL", 0),
            cab("da7", "grn1", "outR", "rvb2", "inR", 5),
            cab("da8", "rvb2", "outL", "out1", "inL", 0),
            cab("da9", "rvb2", "outR", "out1", "inR", 5)
        )
    )
}
