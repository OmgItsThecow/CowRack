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
            forestTwilightGlitch(),
            fullOnMelodicAcid(),
            progressivePsy(),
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
            darkAmbientDrone(),
            trapPhonk(),
            vaporwave(),
            ebmDarkwave(),
            dubReggae(),
            hardstyle(),
            ukGarage(),
            generativeKrell(),
            musiqueConcrete(),
            afrobeatTribal(),
            goaTrance(),
            ukDrill(),
            frenchHouse()
        ).map { it.copy(performanceMapping = FactoryPerformanceMappings.forPatch(it) ?: PerformanceMappings.auto(it)) }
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
            mod("dly1", ModuleType.FX_DLY1, 2, 2, mapOf("timeL" to 163f, "timeR" to 326f, "feedback" to 0.34f, "mix" to 0.14f)),
            mod("euc1", ModuleType.EUCLID, 2, 3, mapOf("s1" to 16f, "f1" to 5f, "r1" to 2f)),
            mod("pluck1", ModuleType.PLUCK, 2, 4, mapOf("engine" to 1f, "structure" to 0.42f, "brightness" to 0.72f)),
            mod("ch1", ModuleType.CHANCE, 2, 5, mapOf("p1" to 0.32f)),
            mod("fm1", ModuleType.FM_OP, 2, 6, mapOf("ratio" to 2.0f, "index" to 1.4f, "feedback" to 0.12f, "decay" to 0.09f)),
            mod("out1", ModuleType.OUT, 2, 7, mapOf("gainDb" to -1.0f))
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
            cab("p18", "seq1", "accent", "vcf1", "resCv", 6),
            cab("p28", "clk1", "clk1", "euc1", "clk", 4),
            cab("p29", "euc1", "out1", "pluck1", "strum", 4),
            cab("p30", "pluck1", "outL", "dmix1", "in4", 1),
            cab("p31", "clk1", "clk2", "ch1", "in1", 4),
            cab("p32", "ch1", "a1", "fm1", "gate", 2),
            cab("p33", "fm1", "out", "dly1", "inR", 3)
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

    // 2. Dark Psy FM (145 BPM) — Punchy kick + tight FM squelch lead
    private fun darkPsyFm() = RackPatch(
        id = "factory_dark_psy_fm",
        name = "Dark Psy FM (145 BPM)",
        description = "145 BPM dark/forest psytrance with punchy kick, crisp off-beat hats, controlled FM squelch lead, smooth resonant lowpass sweep & tight ping-pong delay.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 145f, "div1" to 6f, "div2" to 3f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.2f),
                customData = mapOf(
                    "r0" to "1000100010001000",
                    "r1" to "0010001000100010"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -2f, "decay" to 0.21f, "tone" to 0.45f, "snap" to 0.72f, "level" to 1.02f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 3f, "tune" to 1f, "decay" to 0.055f, "tone" to 0.68f, "snap" to 0.78f, "level" to 0.42f)),
            mod("rand1", ModuleType.SEQ_RAND, 1, 0, mapOf("lock" to 0.78f, "range" to 1.5f, "density" to 0.68f)),
            mod("quant1", ModuleType.QUANT, 1, 1, mapOf("scale" to 8f, "octave" to 0f)),
            mod("fm1", ModuleType.FM_OP, 1, 2, mapOf("ratio" to 2.0f, "index" to 1.6f, "feedback" to 0.12f, "decay" to 0.11f)),
            mod("lfo1", ModuleType.LFO, 1, 3, mapOf("rate" to 0.85f, "depth" to 0.9f)),
            mod("vcf1", ModuleType.VCF, 1, 4, mapOf("cutoff" to 680f, "res" to 0.42f, "cvAmt" to 0.55f, "drive" to 1.45f)),
            mod("mix1", ModuleType.MIX_4, 2, 0, mapOf("l1" to 0.78f, "p1" to -1f, "l2" to 0.78f, "p2" to 1f, "l3" to 0.98f, "l4" to 0.68f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 1, mapOf("timeL" to 155f, "timeR" to 310f, "feedback" to 0.36f, "mix" to 0.24f)),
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
            cab("d8", "vcf1", "lp", "dly1", "inL", 0),
            cab("d9", "vcf1", "lp", "dly1", "inR", 5),
            cab("d10", "dly1", "outL", "mix1", "in1", 0),
            cab("d11", "dly1", "outR", "mix1", "in2", 5),
            cab("d12", "kick1", "out", "mix1", "in3", 6),
            cab("d13", "mix1", "outL", "out1", "inL", 0),
            cab("d14", "mix1", "outR", "out1", "inR", 5)
        )
    )

    // 2b. Forest / Twilight Glitch (148 BPM) — Fast dark groove + CHANCE/SEQ_RAND FM & Pluck textures
    private fun forestTwilightGlitch() = RackPatch(
        id = "factory_forest_twilight_glitch",
        name = "Forest / Twilight Glitch (148 BPM)",
        description = "148 BPM forest psytrance with tight kick, Turing-random quantized FM squelches, Euclidean modal percussion & probabilistic delay throws.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 148f, "div1" to 6f, "div2" to 3f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.18f),
                customData = mapOf(
                    "r0" to "1000100010001000",
                    "r1" to "0010001000100010"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -3f, "decay" to 0.20f, "snap" to 0.76f, "level" to 1.02f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 3f, "tune" to 1f, "decay" to 0.05f, "tone" to 0.70f, "snap" to 0.80f, "level" to 0.40f)),
            mod("euc1", ModuleType.EUCLID, 0, 4, mapOf("s1" to 16f, "f1" to 7f, "r1" to 1f)),
            mod("pluck1", ModuleType.PLUCK, 0, 5, mapOf("engine" to 1f, "structure" to 0.48f, "brightness" to 0.65f)),
            mod("rand1", ModuleType.SEQ_RAND, 1, 0, mapOf("lock" to 0.74f, "range" to 1.6f, "density" to 0.72f)),
            mod("quant1", ModuleType.QUANT, 1, 1, mapOf("scale" to 8f, "octave" to 0f)),
            mod("ch1", ModuleType.CHANCE, 1, 2, mapOf("p1" to 0.55f)),
            mod("fm1", ModuleType.FM_OP, 1, 3, mapOf("ratio" to 2.5f, "index" to 1.7f, "feedback" to 0.14f, "decay" to 0.10f)),
            mod("lfo1", ModuleType.LFO, 1, 4, mapOf("rate" to 0.95f, "depth" to 0.95f)),
            mod("vcf1", ModuleType.VCF, 1, 5, mapOf("cutoff" to 720f, "res" to 0.42f, "cvAmt" to 0.55f, "drive" to 1.5f)),
            mod("mix1", ModuleType.MIX_4, 2, 0, mapOf("l1" to 0.78f, "p1" to -1f, "l2" to 0.78f, "p2" to 1f, "l3" to 0.98f, "l4" to 0.68f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 1, mapOf("timeL" to 152f, "timeR" to 304f, "feedback" to 0.38f, "mix" to 0.26f)),
            mod("out1", ModuleType.OUT, 2, 2, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("fg1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("fg2", "clk1", "clk1", "rand1", "clk", 4),
            cab("fg3", "clk1", "clk1", "euc1", "clk", 4),
            cab("fg4", "dseq1", "t1", "kick1", "trig", 2),
            cab("fg5", "dseq1", "t2", "hat1", "trig", 4),
            cab("fg6", "euc1", "out1", "pluck1", "strum", 4),
            cab("fg7", "rand1", "cv", "quant1", "in1", 1),
            cab("fg8", "quant1", "out1", "fm1", "pitch", 1),
            cab("fg9", "rand1", "gate", "ch1", "in1", 2),
            cab("fg10", "ch1", "a1", "fm1", "gate", 2),
            cab("fg11", "fm1", "out", "vcf1", "in", 0),
            cab("fg12", "lfo1", "sin", "vcf1", "cutCv", 3),
            cab("fg13", "vcf1", "lp", "dly1", "inL", 0),
            cab("fg14", "pluck1", "outL", "dly1", "inR", 5),
            cab("fg15", "dly1", "outL", "mix1", "in1", 0),
            cab("fg16", "dly1", "outR", "mix1", "in2", 5),
            cab("fg17", "kick1", "out", "mix1", "in3", 6),
            cab("fg18", "hat1", "out", "mix1", "in4", 2),
            cab("fg19", "mix1", "outL", "out1", "inL", 0),
            cab("fg20", "mix1", "outR", "out1", "inR", 5)
        )
    )

    // 2c. Full-On Melodic Acid (140 BPM) — Driving psytrance bass + Supersaw melodic arpeggio
    private fun fullOnMelodicAcid() = RackPatch(
        id = "factory_fullon_melodic_acid",
        name = "Full-On Melodic Acid (140 BPM)",
        description = "140 BPM full-on psytrance combining a tight K-B-B-B rolling bassline with a detuned Supersaw melodic step-arp & resonant filter sweep.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 140f, "div1" to 6f, "div2" to 3f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.2f),
                customData = mapOf(
                    "r0" to "1000100010001000",
                    "r1" to "0010001000100010",
                    "r2" to "0000100000001000"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -2f, "decay" to 0.21f, "snap" to 0.78f, "level" to 1.02f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "tune" to 0f, "decay" to 0.15f, "snap" to 0.90f, "level" to 0.75f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to 2f, "decay" to 0.06f, "tone" to 0.74f, "level" to 0.42f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 1, 0,
                mapOf("octave" to 2f, "slideTime" to 0.045f, "gateLen" to 0.72f),
                customData = mapOf(
                    "notes" to "0,0,0,0,0,0,0,0,0,0,0,0,3,3,2,0",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0",
                    "gates" to "0111011101110111",
                    "accents" to "0011001100110011",
                    "slides" to "0000000000000011",
                    "vel" to "0,0.40,0.92,1.0,0,0.40,0.92,1.0,0,0.40,0.92,1.0,0,0.40,0.95,0.82"
                )
            ),
            mod("vco1", ModuleType.VCO, 1, 1, mapOf("coarse" to -5f, "fmAmt" to 0.0f)),
            mod("env1", ModuleType.ENV, 1, 2, mapOf("att" to 0.004f, "dec" to 0.095f, "sus" to 0.08f, "rel" to 0.045f)),
            mod("vcf1", ModuleType.VCF, 1, 3, mapOf("cutoff" to 260f, "res" to 0.24f, "cvAmt" to 0.76f, "drive" to 1.4f)),
            mod("arp1", ModuleType.SEQ_STEP, 1, 4, mapOf("length" to 8f, "dir" to 2f, "gateLen" to 0.45f)),
            mod("lead1", ModuleType.SUPERSAW, 1, 5, mapOf("waves" to 7f, "detune" to 0.48f)),
            mod("mix1", ModuleType.MIX_4, 2, 0, mapOf("l1" to 0.82f, "p1" to -1f, "l2" to 0.82f, "p2" to 1f, "l3" to 0.96f, "l4" to 0.85f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 1, mapOf("timeL" to 161f, "timeR" to 321f, "feedback" to 0.46f, "mix" to 0.34f)),
            mod("out1", ModuleType.OUT, 2, 2, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("fo1", "clk1", "clk1", "seq1", "clk", 4),
            cab("fo2", "clk1", "clk1", "dseq1", "clk", 4),
            cab("fo3", "clk1", "clk2", "arp1", "clk", 4),
            cab("fo4", "dseq1", "t1", "kick1", "trig", 2),
            cab("fo5", "dseq1", "t2", "hat1", "trig", 4),
            cab("fo6", "dseq1", "t3", "snare1", "trig", 5),
            cab("fo7", "seq1", "cv", "vco1", "pitch", 1),
            cab("fo8", "seq1", "gate", "env1", "gate", 2),
            cab("fo9", "vco1", "saw", "vcf1", "in", 0),
            cab("fo10", "env1", "env", "vcf1", "cutCv", 3),
            cab("fo11", "arp1", "cv", "lead1", "cv", 1),
            cab("fo12", "arp1", "gate", "lead1", "gate", 2),
            cab("fo13", "vcf1", "lp", "mix1", "in4", 0),
            cab("fo14", "lead1", "outL", "dly1", "inL", 0),
            cab("fo15", "lead1", "outR", "dly1", "inR", 5),
            cab("fo16", "dly1", "outL", "mix1", "in1", 0),
            cab("fo17", "dly1", "outR", "mix1", "in2", 5),
            cab("fo18", "kick1", "out", "mix1", "in3", 6),
            cab("fo19", "mix1", "outL", "out1", "inL", 0),
            cab("fo20", "mix1", "outR", "out1", "inR", 5)
        )
    )

    // 2d. Progressive Psy (132 BPM) — Sparser K-B-_-B groove + lush evolving vintage PAD
    private fun progressivePsy() = RackPatch(
        id = "factory_progressive_psy",
        name = "Progressive Psy (132 BPM)",
        description = "132 BPM deep progressive psytrance with sparser off-beat groove, warm evolving vintage pad bed, gentle LFO filter movement & wide stereo delay.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 132f, "div1" to 6f, "div2" to 3f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.22f),
                customData = mapOf(
                    "r0" to "1000100010001000",
                    "r1" to "0010001000100010"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -1f, "decay" to 0.26f, "snap" to 0.65f, "level" to 1.0f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 3f, "tune" to 1f, "decay" to 0.08f, "tone" to 0.68f, "level" to 0.40f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 1, 0,
                mapOf("octave" to 2f, "slideTime" to 0.055f, "gateLen" to 0.78f),
                customData = mapOf(
                    "notes" to "0,0,0,0,0,0,0,0,0,0,0,0,3,0,2,0",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0",
                    "gates" to "0101010101010101",
                    "accents" to "0001000100010001",
                    "slides" to "0000000000000100",
                    "vel" to "0,0.75,0,0.95,0,0.75,0,0.95,0,0.75,0,0.95,0,0.78,0,0.92"
                )
            ),
            mod("vco1", ModuleType.VCO, 1, 1, mapOf("coarse" to -5f, "fmAmt" to 0.0f)),
            mod("env1", ModuleType.ENV, 1, 2, mapOf("att" to 0.008f, "dec" to 0.14f, "sus" to 0.12f, "rel" to 0.08f)),
            mod("vcf1", ModuleType.VCF, 1, 3, mapOf("cutoff" to 220f, "res" to 0.18f, "cvAmt" to 0.68f, "drive" to 1.15f)),
            mod("pad1", ModuleType.PAD, 1, 4, mapOf("preset" to 2f)),
            mod("lfo1", ModuleType.LFO, 1, 5, mapOf("rate" to 0.28f, "depth" to 1.4f)),
            mod("mix1", ModuleType.MIX_4, 2, 0, mapOf("l1" to 0.85f, "p1" to -1f, "l2" to 0.85f, "p2" to 1f, "l3" to 0.96f, "l4" to 0.88f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 1, mapOf("timeL" to 227f, "timeR" to 341f, "feedback" to 0.48f, "mix" to 0.36f)),
            mod("out1", ModuleType.OUT, 2, 2, mapOf("gainDb" to -1.0f))
        ),
        cables = listOf(
            cab("pp1", "clk1", "clk1", "seq1", "clk", 4),
            cab("pp2", "clk1", "clk1", "dseq1", "clk", 4),
            cab("pp3", "dseq1", "t1", "kick1", "trig", 2),
            cab("pp4", "dseq1", "t2", "hat1", "trig", 4),
            cab("pp5", "seq1", "cv", "vco1", "pitch", 1),
            cab("pp6", "seq1", "gate", "env1", "gate", 2),
            cab("pp7", "vco1", "saw", "vcf1", "in", 0),
            cab("pp8", "env1", "env", "vcf1", "cutCv", 3),
            cab("pp9", "lfo1", "sin", "pad1", "morph", 3),
            cab("pp10", "pad1", "outL", "dly1", "inL", 0),
            cab("pp11", "pad1", "outR", "dly1", "inR", 5),
            cab("pp12", "dly1", "outL", "mix1", "in1", 0),
            cab("pp13", "dly1", "outR", "mix1", "in2", 5),
            cab("pp14", "kick1", "out", "mix1", "in3", 6),
            cab("pp15", "vcf1", "lp", "mix1", "in4", 0),
            cab("pp16", "mix1", "outL", "out1", "inL", 0),
            cab("pp17", "mix1", "outR", "out1", "inR", 5)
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
            mod("dist1", ModuleType.FX_DIST, 2, 2, mapOf("drive" to 1.6f, "tone" to 0.62f, "mix" to 0.30f)),
            mod("lim1", ModuleType.LIM, 2, 3, mapOf("thresh" to 0.82f, "makeup" to 0.0f)),
            mod("out1", ModuleType.OUT, 2, 4, mapOf("gainDb" to -1.5f))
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
            cab("i13", "rvb1", "outL", "dist1", "inL", 0),
            cab("i14", "rvb1", "outR", "dist1", "inR", 5),
            cab("i22", "dist1", "outL", "lim1", "inL", 0),
            cab("i23", "dist1", "outR", "lim1", "inR", 5),
            cab("i24", "lim1", "outL", "out1", "inL", 0),
            cab("i25", "lim1", "outR", "out1", "inR", 5),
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
            mod("phs1", ModuleType.FX_PHASE, 2, 1, mapOf("rate" to 0.14f, "depth" to 0.48f, "center" to 640f, "feedback" to 0.32f, "mix" to 0.36f)),
            mod("rvb1", ModuleType.FX_RVB1, 2, 2, mapOf("size" to 0.78f, "mix" to 0.24f)),
            mod("out1", ModuleType.OUT, 2, 3, mapOf("gainDb" to -1.5f))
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
            cab("m8", "dly1", "outL", "phs1", "inL", 0),
            cab("m9", "dly1", "outR", "phs1", "inR", 5),
            cab("m19", "phs1", "outL", "rvb1", "inL", 0),
            cab("m20", "phs1", "outR", "rvb1", "inR", 5),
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
            mod("grn1", ModuleType.FX_GRAIN, 1, 1, mapOf("size" to 0.55f, "density" to 0.65f, "pitch" to 12f, "spread" to 0.85f, "mix" to 0.28f)),
            mod("rvb2", ModuleType.FX_RVB2, 1, 2, mapOf("decay" to 0.94f, "shimmer" to 0.65f, "mix" to 0.62f)),
            mod("out1", ModuleType.OUT, 1, 3, mapOf("gainDb" to -2.0f))
        ),
        cables = listOf(
            cab("s1", "clk1", "clk1", "chd1", "clk", 4),
            cab("s2", "chd1", "cv1", "saw1", "cv", 1),
            cab("s3", "chd1", "gate", "saw1", "gate", 2),
            cab("s4", "saw1", "outL", "dly1", "inL", 0),
            cab("s5", "saw1", "outR", "dly1", "inR", 5),
            cab("s6", "dly1", "outL", "grn1", "inL", 0),
            cab("s7", "dly1", "outR", "grn1", "inR", 5),
            cab("s10", "grn1", "outL", "rvb2", "inL", 0),
            cab("s11", "grn1", "outR", "rvb2", "inR", 5),
            cab("s8", "rvb2", "outL", "out1", "inL", 0),
            cab("s9", "rvb2", "outR", "out1", "inR", 5)
        )
    )

    // 9. Berlin School (108 BPM) — Hypnotic analog sequencer arp + warm drone pad & dotted delay
    private fun berlinSchool() = RackPatch(
        id = "factory_berlin_school",
        name = "Berlin School (108 BPM)",
        description = "108 BPM hypnotic analog 16th-note sequence with slow LFO filter sweeps, warm evolving cosmic pad, ping-pong delay & shimmer reverb.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 108f, "div1" to 6f, "div2" to 0f)),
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
            mod("vco1", ModuleType.VCO, 0, 2, mapOf("coarse" to 0f, "fmAmt" to 0.0f, "drift" to 0.18f)),
            mod("lfo1", ModuleType.LFO, 0, 3, mapOf("rate" to 0.09f, "depth" to 1.8f)),
            mod("pad1", ModuleType.PAD, 0, 4, mapOf("preset" to 11f, "tune" to -12f, "morph" to 0.42f, "spread" to 0.85f, "level" to 0.68f)),
            mod("env1", ModuleType.ENV, 1, 0, mapOf("att" to 0.008f, "dec" to 0.24f, "sus" to 0.18f, "rel" to 0.22f)),
            mod("vcf1", ModuleType.VCF, 1, 1, mapOf("cutoff" to 420f, "res" to 0.34f, "cvAmt" to 0.68f, "drive" to 1.2f)),
            mod("vca1", ModuleType.VCA, 1, 2, mapOf("lvl1" to 0.98f, "curve" to 0.25f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 3, mapOf("timeL" to 278f, "timeR" to 417f, "feedback" to 0.56f, "pingPong" to 0.85f, "mix" to 0.44f)),
            mod("rvb2", ModuleType.FX_RVB2, 1, 4, mapOf("decay" to 0.88f, "shimmer" to 0.28f, "mix" to 0.36f)),
            mod("mix1", ModuleType.MIX_4, 2, 0, mapOf("l1" to 1.05f, "p1" to -1f, "l2" to 1.05f, "p2" to 1f, "l3" to 0.68f, "p3" to -0.85f, "l4" to 0.68f, "p4" to 0.85f, "master" to 1.15f)),
            mod("out1", ModuleType.OUT, 2, 1, mapOf("gainDb" to 1.5f))
        ),
        cables = listOf(
            cab("bs1", "clk1", "clk1", "seq1", "clk", 4),
            cab("bs2", "seq1", "cv", "vco1", "pitch", 1),
            cab("bs3", "seq1", "gate", "env1", "gate", 2),
            cab("bs4", "vco1", "saw", "vcf1", "in", 0),
            cab("bs5", "env1", "env", "vcf1", "cutCv", 3),
            cab("bs6", "lfo1", "sin", "vcf1", "cutCv", 6),
            cab("bs7", "lfo1", "tri", "pad1", "morph", 6),
            cab("bs8", "vcf1", "lp", "vca1", "in1", 0),
            cab("bs9", "env1", "env", "vca1", "cv1", 3),
            cab("bs10", "vca1", "out1", "dly1", "inL", 0),
            cab("bs11", "vca1", "out1", "dly1", "inR", 5),
            cab("bs12", "dly1", "outL", "rvb2", "inL", 0),
            cab("bs13", "dly1", "outR", "rvb2", "inR", 5),
            cab("bs14", "rvb2", "outL", "mix1", "in1", 0),
            cab("bs15", "rvb2", "outR", "mix1", "in2", 5),
            cab("bs16", "pad1", "outL", "mix1", "in3", 1),
            cab("bs17", "pad1", "outR", "mix1", "in4", 7),
            cab("bs18", "mix1", "outL", "out1", "inL", 0),
            cab("bs19", "mix1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Hypnotic Pulse",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 420f, "res" to 0.34f),
                    "dly1" to mapOf("feedback" to 0.56f, "mix" to 0.44f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Cosmic Drift",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 1350f, "res" to 0.55f),
                    "dly1" to mapOf("feedback" to 0.72f, "mix" to 0.58f),
                    "rvb2" to mapOf("shimmer" to 0.52f, "mix" to 0.52f)
                )
            )
        )
    )

    // 10. Synthwave (112 BPM) — Retro 80s pulsing saw bass + punchy drums + lush poly chords
    private fun synthwave() = RackPatch(
        id = "factory_synthwave",
        name = "Synthwave (112 BPM)",
        description = "112 BPM retro 80s pulsing 8th-note saw bass, punchy dry kick, lush reverb snare & wide Supersaw + Pad minor chords.",
        rowCount = 4,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 112f, "div1" to 6f, "div2" to 1f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.24f),
                customData = mapOf(
                    "r0" to "1000100010001000",
                    "r1" to "0000100000001000",
                    "r2" to "1010101010101010"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -1f, "decay" to 0.28f, "tone" to 0.52f, "snap" to 0.68f, "level" to 1.0f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "tune" to -1f, "decay" to 0.24f, "tone" to 0.62f, "snap" to 0.88f, "level" to 0.84f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to 1f, "decay" to 0.065f, "tone" to 0.72f, "snap" to 0.7f, "level" to 0.36f)),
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
            mod("vco1", ModuleType.VCO, 1, 1, mapOf("coarse" to 0f, "fmAmt" to 0.0f, "drift" to 0.12f)),
            mod("env1", ModuleType.ENV, 1, 2, mapOf("att" to 0.004f, "dec" to 0.14f, "sus" to 0.22f, "rel" to 0.08f)),
            mod("vcf1", ModuleType.VCF, 1, 3, mapOf("cutoff" to 360f, "res" to 0.24f, "cvAmt" to 0.68f, "drive" to 1.3f)),
            mod("vca1", ModuleType.VCA, 1, 4, mapOf("lvl1" to 0.76f, "curve" to 0.25f)),
            mod("chd1", ModuleType.SEQ_CHORD, 2, 0, mapOf("length" to 4f, "octave" to 3f, "gateLen" to 0.92f), customData = mapOf("roots" to "0,8,5,7", "types" to "1,0,1,0")),
            mod("saw1", ModuleType.SUPERSAW, 2, 1, mapOf("waves" to 7f, "detune" to 0.44f, "att" to 0.14f, "dec" to 0.8f, "sus" to 0.68f, "rel" to 1.0f, "gain" to 0.44f)),
            mod("pad1", ModuleType.PAD, 2, 2, mapOf("preset" to 7f, "tune" to 0f, "morph" to 0.48f, "spread" to 0.82f, "level" to 0.38f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 3, mapOf("timeL" to 268f, "timeR" to 402f, "feedback" to 0.42f, "pingPong" to 0.8f, "mix" to 0.28f)),
            mod("rvb2", ModuleType.FX_RVB2, 2, 4, mapOf("decay" to 0.84f, "shimmer" to 0.20f, "mix" to 0.42f)),
            mod("mix1", ModuleType.MIX_HEX, 3, 0, mapOf("l1" to 0.96f, "l2" to 0.82f, "l3" to 0.42f, "l4" to 0.84f, "l5" to 0.76f, "p5" to -1f, "l6" to 0.76f, "p6" to 1f)),
            mod("out1", ModuleType.OUT, 3, 1, mapOf("gainDb" to -1.5f))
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
            cab("sw15", "chd1", "cv2", "pad1", "cv", 1),
            cab("sw16", "saw1", "outL", "dly1", "inL", 0),
            cab("sw17", "saw1", "outR", "dly1", "inR", 5),
            cab("sw18", "pad1", "outL", "dly1", "inL", 0),
            cab("sw19", "pad1", "outR", "dly1", "inR", 5),
            cab("sw20", "snare1", "out", "rvb2", "inL", 5),
            cab("sw21", "dly1", "outL", "rvb2", "inL", 0),
            cab("sw22", "dly1", "outR", "rvb2", "inR", 5),
            cab("sw23", "kick1", "out", "mix1", "in1", 6),
            cab("sw24", "snare1", "out", "mix1", "in2", 5),
            cab("sw25", "hat1", "out", "mix1", "in3", 2),
            cab("sw26", "vca1", "out1", "mix1", "in4", 0),
            cab("sw27", "rvb2", "outL", "mix1", "in5", 0),
            cab("sw28", "rvb2", "outR", "mix1", "in6", 5),
            cab("sw29", "mix1", "outL", "out1", "inL", 0),
            cab("sw30", "mix1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Outrun Night",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 360f, "res" to 0.24f),
                    "rvb2" to mapOf("mix" to 0.42f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Neon Chorus",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 920f, "res" to 0.42f),
                    "saw1" to mapOf("detune" to 0.65f),
                    "rvb2" to mapOf("shimmer" to 0.45f, "mix" to 0.56f)
                )
            )
        )
    )

    // 11. Psychedelic Rock & Jam Electronics (116 BPM) — Phased plucked jam lead + warm bass + groove
    private fun psychedelicRock() = RackPatch(
        id = "factory_psychedelic_rock",
        name = "Psychedelic Rock & Jam",
        description = "116 BPM swirling stereo phased plucked jam guitar, warm grooving analog bassline, dotted tape echoes & loose jam-band drum groove.",
        rowCount = 4,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 116f, "swing" to 0.18f, "div1" to 6f)),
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
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "tune" to 1f, "decay" to 0.20f, "tone" to 0.65f, "snap" to 0.72f, "level" to 0.76f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to 0f, "decay" to 0.075f, "tone" to 0.68f, "snap" to 0.6f, "level" to 0.4f)),
            mod("roll1", ModuleType.SEQ_ROLL, 1, 0, mapOf("octave" to 4f, "gateLen" to 0.68f), customData = mapOf("steps" to "0,-1,3,5,7,-1,10,7,5,3,0,-1,7,10,12,10")),
            mod("plk1", ModuleType.PLUCK, 1, 1, mapOf("engine" to 0f, "structure" to 0.48f, "brightness" to 0.76f, "damping" to 0.72f, "gain" to 1.0f)),
            mod("phs1", ModuleType.FX_PHASE, 1, 2, mapOf("rate" to 0.36f, "depth" to 0.84f, "center" to 680f, "feedback" to 0.58f, "mix" to 0.68f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 3, mapOf("timeL" to 258f, "timeR" to 388f, "feedback" to 0.42f, "pingPong" to 0.78f, "mix" to 0.34f)),
            mod("rvb2", ModuleType.FX_RVB2, 1, 4, mapOf("decay" to 0.78f, "shimmer" to 0.14f, "mix" to 0.24f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 2, 0,
                mapOf("octave" to 2f, "slideTime" to 0.04f, "gateLen" to 0.74f),
                customData = mapOf(
                    "notes" to "0,0,3,5,7,7,5,3,0,0,7,5,3,5,7,10",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0",
                    "gates" to "1010101010101010",
                    "accents" to "1000100010001010",
                    "slides" to "0001000000010000"
                )
            ),
            mod("vco1", ModuleType.VCO, 2, 1, mapOf("coarse" to 0f, "fmAmt" to 0.0f)),
            mod("env1", ModuleType.ENV, 2, 2, mapOf("att" to 0.008f, "dec" to 0.22f, "sus" to 0.38f, "rel" to 0.12f)),
            mod("vcf1", ModuleType.VCF, 2, 3, mapOf("cutoff" to 320f, "res" to 0.18f, "cvAmt" to 0.45f, "drive" to 1.35f)),
            mod("vca1", ModuleType.VCA, 2, 4, mapOf("lvl1" to 0.96f, "curve" to 0.22f)),
            mod("mix1", ModuleType.MIX_HEX, 3, 0, mapOf("l1" to 0.98f, "l2" to 0.82f, "l3" to 0.46f, "l4" to 0.98f, "l5" to 0.76f, "p5" to -1f, "l6" to 0.76f, "p6" to 1f)),
            mod("out1", ModuleType.OUT, 3, 1, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("pr1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("pr2", "clk1", "clk1", "roll1", "clk", 4),
            cab("pr3", "clk1", "clk1", "seq1", "clk", 4),
            cab("pr4", "dseq1", "t1", "kick1", "trig", 2),
            cab("pr5", "dseq1", "t2", "snare1", "trig", 5),
            cab("pr6", "dseq1", "t3", "hat1", "trig", 4),
            cab("pr7", "roll1", "cv", "plk1", "pitch", 1),
            cab("pr8", "roll1", "gate", "plk1", "strum", 2),
            cab("pr9", "plk1", "outL", "phs1", "inL", 0),
            cab("pr10", "plk1", "outR", "phs1", "inR", 5),
            cab("pr11", "phs1", "outL", "dly1", "inL", 0),
            cab("pr12", "phs1", "outR", "dly1", "inR", 5),
            cab("pr13", "dly1", "outL", "rvb2", "inL", 0),
            cab("pr14", "dly1", "outR", "rvb2", "inR", 5),
            cab("pr15", "seq1", "cv", "vco1", "pitch", 1),
            cab("pr16", "seq1", "gate", "env1", "gate", 2),
            cab("pr17", "vco1", "tri", "vcf1", "in", 0),
            cab("pr18", "env1", "env", "vcf1", "cutCv", 3),
            cab("pr19", "vcf1", "lp", "vca1", "in1", 0),
            cab("pr20", "env1", "env", "vca1", "cv1", 3),
            cab("pr21", "kick1", "out", "mix1", "in1", 6),
            cab("pr22", "snare1", "out", "mix1", "in2", 5),
            cab("pr23", "hat1", "out", "mix1", "in3", 2),
            cab("pr24", "vca1", "out1", "mix1", "in4", 1),
            cab("pr25", "rvb2", "outL", "mix1", "in5", 0),
            cab("pr26", "rvb2", "outR", "mix1", "in6", 5),
            cab("pr27", "mix1", "outL", "out1", "inL", 0),
            cab("pr28", "mix1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Acid Jam Groove",
                moduleParams = mapOf(
                    "phs1" to mapOf("rate" to 0.36f, "feedback" to 0.58f),
                    "dly1" to mapOf("feedback" to 0.52f, "mix" to 0.38f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Space Odyssey",
                moduleParams = mapOf(
                    "phs1" to mapOf("rate" to 0.95f, "feedback" to 0.78f),
                    "dly1" to mapOf("feedback" to 0.72f, "mix" to 0.54f),
                    "rvb2" to mapOf("shimmer" to 0.42f, "mix" to 0.48f)
                )
            )
        )
    )

    // 12. IDM & Glitch (132 BPM) — Euclidean poly-percussion + quantized Turing FM + bitcrush & stereo granular cloud
    private fun idmGlitch() = RackPatch(
        id = "factory_idm_glitch",
        name = "IDM & Glitch (132 BPM)",
        description = "132 BPM Euclidean micro-percussion, quantized Turing random FM blips, bitcrushing & wide stereo granular stutter clouds.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 132f, "div1" to 6f)),
            mod("euc1", ModuleType.EUCLID, 0, 1, mapOf("s1" to 16f, "f1" to 5f, "r1" to 0f, "s2" to 12f, "f2" to 7f, "r2" to 2f, "s3" to 15f, "f3" to 6f, "r3" to 1f, "s4" to 11f, "f4" to 3f, "r4" to 0f)),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -1f, "decay" to 0.14f, "tone" to 0.5f, "snap" to 0.88f, "level" to 0.92f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 3f, "tune" to 3f, "decay" to 0.045f, "tone" to 0.85f, "snap" to 0.9f, "level" to 0.46f)),
            mod("perc1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 6f, "tune" to 4f, "decay" to 0.08f, "tone" to 0.75f, "snap" to 0.85f, "level" to 0.52f)),
            mod("rnd1", ModuleType.SEQ_RAND, 1, 0, mapOf("lock" to 0.62f, "length" to 8f, "range" to 1.75f, "density" to 0.76f)),
            mod("quant1", ModuleType.QUANT, 1, 1, mapOf("scale" to 8f, "root" to 0f, "octave" to 0f)),
            mod("fm1", ModuleType.FM_OP, 1, 2, mapOf("ratio" to 3.5f, "index" to 3.2f, "feedback" to 0.35f, "decay" to 0.16f, "modEnv" to 0.80f)),
            mod("bit1", ModuleType.FX_BIT, 1, 3, mapOf("bits" to 6f, "downsample" to 5f, "mix" to 0.46f)),
            mod("grn1", ModuleType.FX_GRAIN, 1, 4, mapOf("size" to 0.075f, "density" to 0.78f, "pitch" to 12f, "spread" to 0.88f, "mix" to 0.52f)),
            mod("mix1", ModuleType.MIX_HEX, 2, 0, mapOf("l1" to 0.92f, "l2" to 0.52f, "l3" to 0.56f, "l4" to 0.62f, "l5" to 0.76f, "p5" to -1f, "l6" to 0.76f, "p6" to 1f)),
            mod("out1", ModuleType.OUT, 2, 1, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("id1", "clk1", "clk1", "euc1", "clk", 4),
            cab("id2", "clk1", "clk1", "rnd1", "clk", 4),
            cab("id3", "euc1", "out1", "kick1", "trig", 2),
            cab("id4", "euc1", "out2", "hat1", "trig", 4),
            cab("id5", "euc1", "out4", "perc1", "trig", 5),
            cab("id6", "rnd1", "cv", "quant1", "in1", 1),
            cab("id7", "quant1", "out1", "fm1", "pitch", 1),
            cab("id8", "euc1", "out3", "fm1", "gate", 2),
            cab("id9", "fm1", "out", "bit1", "inL", 0),
            cab("id10", "fm1", "out", "bit1", "inR", 5),
            cab("id11", "bit1", "outL", "grn1", "inL", 0),
            cab("id12", "bit1", "outR", "grn1", "inR", 5),
            cab("id13", "kick1", "out", "mix1", "in1", 6),
            cab("id14", "hat1", "out", "mix1", "in2", 2),
            cab("id15", "perc1", "out", "mix1", "in3", 5),
            cab("id16", "bit1", "outL", "mix1", "in4", 0),
            cab("id17", "grn1", "outL", "mix1", "in5", 0),
            cab("id18", "grn1", "outR", "mix1", "in6", 5),
            cab("id19", "mix1", "outL", "out1", "inL", 0),
            cab("id20", "mix1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Micro Glitch",
                moduleParams = mapOf(
                    "bit1" to mapOf("bits" to 6f, "downsample" to 5f, "mix" to 0.46f),
                    "grn1" to mapOf("size" to 0.075f, "pitch" to 12f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Bit Shatter",
                moduleParams = mapOf(
                    "bit1" to mapOf("bits" to 3f, "downsample" to 14f, "mix" to 0.72f),
                    "grn1" to mapOf("size" to 0.035f, "pitch" to -12f)
                )
            )
        )
    )

    // 13. Progressive Trance (128 BPM) — Driving 4/4 kick, rolling bass & wide stereo supersaw + pad chords
    private fun progressiveTrance() = RackPatch(
        id = "factory_progressive_trance",
        name = "Progressive Trance (128 BPM)",
        description = "128 BPM driving 4/4 kick, crisp offbeat hats & snare, rolling bassline & wide stereo Supersaw + Pad chords in shimmer delay.",
        rowCount = 4,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 128f, "div1" to 6f, "div2" to 1f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.2f),
                customData = mapOf(
                    "r0" to "1000100010001000",
                    "r1" to "0010001000100010",
                    "r2" to "0000100000001000"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -2f, "decay" to 0.24f, "tone" to 0.46f, "snap" to 0.74f, "level" to 1.0f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 4f, "tune" to 2f, "decay" to 0.11f, "tone" to 0.75f, "snap" to 0.8f, "level" to 0.36f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 2f, "tune" to 0f, "decay" to 0.16f, "tone" to 0.65f, "snap" to 0.85f, "level" to 0.64f)),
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
            mod("vco1", ModuleType.VCO, 1, 1, mapOf("coarse" to 0f, "fmAmt" to 0.0f)),
            mod("env1", ModuleType.ENV, 1, 2, mapOf("att" to 0.004f, "dec" to 0.11f, "sus" to 0.1f, "rel" to 0.06f)),
            mod("vcf1", ModuleType.VCF, 1, 3, mapOf("cutoff" to 280f, "res" to 0.22f, "cvAmt" to 0.68f, "drive" to 1.25f)),
            mod("vca1", ModuleType.VCA, 1, 4, mapOf("lvl1" to 0.74f, "curve" to 0.25f)),
            mod("chd1", ModuleType.SEQ_CHORD, 2, 0, mapOf("length" to 4f, "octave" to 3f, "gateLen" to 0.9f), customData = mapOf("roots" to "0,3,5,7", "types" to "1,0,1,1")),
            mod("saw1", ModuleType.SUPERSAW, 2, 1, mapOf("waves" to 7f, "detune" to 0.48f, "att" to 0.28f, "dec" to 1.0f, "sus" to 0.72f, "rel" to 1.4f, "gain" to 0.46f)),
            mod("pad1", ModuleType.PAD, 2, 2, mapOf("preset" to 1f, "tune" to 0f, "morph" to 0.52f, "spread" to 0.85f, "level" to 0.36f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 3, mapOf("timeL" to 234f, "timeR" to 352f, "feedback" to 0.48f, "pingPong" to 0.85f, "mix" to 0.36f)),
            mod("rvb2", ModuleType.FX_RVB2, 2, 4, mapOf("decay" to 0.90f, "shimmer" to 0.42f, "mix" to 0.44f)),
            mod("dmix1", ModuleType.MIX_4, 3, 0, mapOf("l1" to 0.98f, "l2" to 0.62f, "l3" to 0.72f)),
            mod("mix1", ModuleType.MIX_HEX, 3, 1, mapOf("l1" to 0.94f, "p1" to -1f, "l2" to 0.94f, "p2" to 1f, "l3" to 0.84f, "l5" to 0.76f, "p5" to -1f, "l6" to 0.76f, "p6" to 1f)),
            mod("out1", ModuleType.OUT, 3, 2, mapOf("gainDb" to -1.5f))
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
            cab("pt15", "chd1", "cv2", "pad1", "cv", 1),
            cab("pt16", "saw1", "outL", "dly1", "inL", 0),
            cab("pt17", "saw1", "outR", "dly1", "inR", 5),
            cab("pt18", "pad1", "outL", "dly1", "inL", 0),
            cab("pt19", "pad1", "outR", "dly1", "inR", 5),
            cab("pt20", "dly1", "outL", "rvb2", "inL", 0),
            cab("pt21", "dly1", "outR", "rvb2", "inR", 5),
            cab("pt22", "kick1", "out", "dmix1", "in1", 6),
            cab("pt23", "hat1", "out", "dmix1", "in2", 2),
            cab("pt24", "snare1", "out", "dmix1", "in3", 5),
            cab("pt25", "dmix1", "outL", "mix1", "in1", 6),
            cab("pt26", "dmix1", "outR", "mix1", "in2", 2),
            cab("pt27", "vca1", "out1", "mix1", "in3", 0),
            cab("pt28", "rvb2", "outL", "mix1", "in5", 0),
            cab("pt29", "rvb2", "outR", "mix1", "in6", 5),
            cab("pt30", "mix1", "outL", "out1", "inL", 0),
            cab("pt31", "mix1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Driving Prog",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 280f, "res" to 0.22f),
                    "rvb2" to mapOf("shimmer" to 0.42f, "mix" to 0.44f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Euphoric Lift",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 780f, "res" to 0.38f),
                    "rvb2" to mapOf("shimmer" to 0.68f, "mix" to 0.62f)
                )
            )
        )
    )

    // 14. Lo-Fi Hip-Hop / Boom Bap (86 BPM) — Swung dusty drums, warm jazzy chords & vinyl turntable
    private fun lofiHipHop() = RackPatch(
        id = "factory_lofi_hiphop",
        name = "Lo-Fi Hip-Hop (86 BPM)",
        description = "86 BPM swung dusty boom-bap drums, warm jazzy Maj7/Min7 chord voicings, gentle bitcrush & crackly vinyl turntable saturation.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 86f, "swing" to 0.38f, "div1" to 6f, "div2" to 1f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.28f),
                customData = mapOf(
                    "r0" to "1000000100100000",
                    "r1" to "0000100000001000",
                    "r2" to "1010101010111010"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -1f, "decay" to 0.28f, "tone" to 0.36f, "snap" to 0.55f, "level" to 0.96f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "tune" to -2f, "decay" to 0.22f, "tone" to 0.45f, "snap" to 0.65f, "level" to 0.78f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to -1f, "decay" to 0.055f, "tone" to 0.50f, "snap" to 0.5f, "level" to 0.34f)),
            mod("chd1", ModuleType.SEQ_CHORD, 1, 0, mapOf("length" to 4f, "octave" to 3f, "gateLen" to 0.92f), customData = mapOf("roots" to "2,7,0,9", "types" to "3,4,2,3")),
            mod("saw1", ModuleType.SUPERSAW, 1, 1, mapOf("waves" to 5f, "detune" to 0.32f, "att" to 0.06f, "dec" to 0.85f, "sus" to 0.60f, "rel" to 1.2f, "gain" to 0.42f)),
            mod("pad1", ModuleType.PAD, 1, 2, mapOf("preset" to 2f, "tune" to 0f, "morph" to 0.34f, "spread" to 0.78f, "level" to 0.44f)),
            mod("vcf1", ModuleType.VCF, 1, 3, mapOf("cutoff" to 860f, "res" to 0.14f, "drive" to 1.25f)),
            mod("mix1", ModuleType.MIX_HEX, 2, 0, mapOf("l1" to 0.92f, "l2" to 0.74f, "l3" to 0.38f, "l4" to 0.76f, "l5" to 0.64f, "p5" to -0.8f, "l6" to 0.64f, "p6" to 0.8f)),
            mod("bit1", ModuleType.FX_BIT, 2, 1, mapOf("bits" to 10f, "downsample" to 2f, "mix" to 0.24f)),
            mod("vin1", ModuleType.FX_VINYL, 2, 2, mapOf("crackle" to 0.42f, "hiss" to 0.20f, "wow" to 0.34f, "wear" to 0.46f)),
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
            cab("lf8", "chd1", "cv2", "pad1", "cv", 1),
            cab("lf9", "saw1", "outL", "vcf1", "in", 0),
            cab("lf10", "kick1", "out", "mix1", "in1", 6),
            cab("lf11", "snare1", "out", "mix1", "in2", 5),
            cab("lf12", "hat1", "out", "mix1", "in3", 2),
            cab("lf13", "vcf1", "lp", "mix1", "in4", 0),
            cab("lf14", "pad1", "outL", "mix1", "in5", 1),
            cab("lf15", "pad1", "outR", "mix1", "in6", 7),
            cab("lf16", "mix1", "outL", "bit1", "inL", 0),
            cab("lf17", "mix1", "outR", "bit1", "inR", 5),
            cab("lf18", "bit1", "outL", "vin1", "inL", 0),
            cab("lf19", "bit1", "outR", "vin1", "inR", 5),
            cab("lf20", "vin1", "outL", "out1", "inL", 0),
            cab("lf21", "vin1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Rainy Study",
                moduleParams = mapOf(
                    "vin1" to mapOf("crackle" to 0.42f, "wow" to 0.34f, "wear" to 0.46f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Worn Cassette",
                moduleParams = mapOf(
                    "vin1" to mapOf("crackle" to 0.65f, "wow" to 0.68f, "wear" to 0.72f),
                    "bit1" to mapOf("bits" to 8f, "downsample" to 4f, "mix" to 0.42f)
                )
            )
        )
    )

    // 15. Drum & Bass / Jungle (174 BPM) — Fast break groove + gritty modulated FM Reese bass
    private fun drumAndBass() = RackPatch(
        id = "factory_dnb_jungle",
        name = "Drum & Bass (174 BPM)",
        description = "174 BPM fast two-step breakbeat with snappy kick/snare, crisp rolling hats & LFO-filtered distorted FM Reese bass.",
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
                mapOf("octave" to 2f, "slideTime" to 0.06f, "gateLen" to 0.88f),
                customData = mapOf(
                    "notes" to "0,0,0,0,0,0,3,3,5,5,5,5,2,2,0,0",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0",
                    "gates" to "1110111011101110",
                    "accents" to "1000100010001000",
                    "slides" to "0000001100000011",
                    "vel" to "1.0,0.6,0.5,0.5,0.9,0.6,0.8,0.5,1.0,0.6,0.5,0.5,0.9,0.6,0.8,0.5"
                )
            ),
            mod("fm1", ModuleType.FM_OP, 1, 1, mapOf("ratio" to 2.0f, "index" to 2.6f, "feedback" to 0.35f, "decay" to 0.52f, "modEnv" to 0.65f, "level" to 1.0f)),
            mod("lfo1", ModuleType.LFO, 1, 2, mapOf("rate" to 1.45f, "depth" to 1.8f)),
            mod("vcf1", ModuleType.VCF, 1, 3, mapOf("cutoff" to 420f, "res" to 0.36f, "cvAmt" to 0.62f, "drive" to 1.6f)),
            mod("dst1", ModuleType.FX_DIST, 1, 4, mapOf("mode" to 1f, "drive" to 3.6f, "tone" to 3200f, "mix" to 0.52f)),
            mod("mix1", ModuleType.MIX_HEX, 2, 0, mapOf("l1" to 0.92f, "l2" to 0.84f, "l3" to 0.46f, "l4" to 0.76f, "l5" to 0.42f, "p5" to -0.8f, "l6" to 0.42f, "p6" to 0.8f)),
            mod("lim1", ModuleType.LIM, 2, 1, mapOf("thresh" to 0.82f, "makeup" to 0.0f)),
            mod("out1", ModuleType.OUT, 2, 2, mapOf("gainDb" to -2.5f))
        ),
        cables = listOf(
            cab("db1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("db2", "clk1", "clk1", "seq1", "clk", 4),
            cab("db3", "dseq1", "t1", "kick1", "trig", 2),
            cab("db4", "dseq1", "t2", "snare1", "trig", 5),
            cab("db5", "dseq1", "t3", "hat1", "trig", 4),
            cab("db6", "seq1", "cv", "fm1", "pitch", 1),
            cab("db7", "seq1", "gate", "fm1", "gate", 2),
            cab("db8", "fm1", "out", "vcf1", "in", 0),
            cab("db9", "lfo1", "sin", "vcf1", "cutCv", 3),
            cab("db10", "vcf1", "lp", "dst1", "inL", 0),
            cab("db11", "vcf1", "bp", "dst1", "inR", 5),
            cab("db12", "kick1", "out", "mix1", "in1", 6),
            cab("db13", "snare1", "out", "mix1", "in2", 5),
            cab("db14", "hat1", "out", "mix1", "in3", 2),
            cab("db15", "dst1", "outL", "mix1", "in4", 0),
            cab("db16", "dst1", "outL", "mix1", "in5", 0),
            cab("db17", "dst1", "outR", "mix1", "in6", 5),
            cab("db18", "mix1", "outL", "lim1", "inL", 0),
            cab("db19", "mix1", "outR", "lim1", "inR", 5),
            cab("db20", "lim1", "outL", "out1", "inL", 0),
            cab("db21", "lim1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Neuro Roller",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 420f, "res" to 0.36f),
                    "dst1" to mapOf("drive" to 3.6f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Filth Reese",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 950f, "res" to 0.58f),
                    "dst1" to mapOf("drive" to 7.2f, "mix" to 0.75f)
                )
            )
        )
    )

    // 16. Dubstep / Bass Music (140 BPM) — Half-time drums + sequenced dynamic-rate LFO wobble bass
    private fun dubstep() = RackPatch(
        id = "factory_dubstep",
        name = "Dubstep (140 BPM)",
        description = "140 BPM heavy half-time drums with sequenced wavetable-fold wobble bass whose LFO rate shifts rhythmically via SEQ:TWEAK.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 140f, "div1" to 6f, "div2" to 3f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.25f),
                customData = mapOf(
                    "r0" to "1000000000100000",
                    "r1" to "0000000010000000",
                    "r2" to "1000100010001010"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -2f, "decay" to 0.34f, "tone" to 0.42f, "snap" to 0.82f, "level" to 1.05f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "tune" to 0f, "decay" to 0.28f, "tone" to 0.65f, "snap" to 0.95f, "level" to 0.92f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to 1f, "decay" to 0.06f, "tone" to 0.72f, "snap" to 0.7f, "level" to 0.38f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 1, 0,
                mapOf("octave" to 2f, "slideTime" to 0.05f, "gateLen" to 0.88f),
                customData = mapOf(
                    "notes" to "0,0,0,0,3,3,0,0,5,5,5,5,6,5,3,0",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0",
                    "gates" to "1110110011101110",
                    "accents" to "1000100010001000",
                    "slides" to "0000000000001000"
                )
            ),
            mod("wt1", ModuleType.WT_VCO, 1, 1, mapOf("bank" to 5f, "pos" to 0.48f, "coarse" to 0f, "fold" to 0.35f, "subLvl" to 0.65f)),
            mod(
                "twk1", ModuleType.SEQ_TWEAK, 1, 2,
                mapOf("length" to 8f, "smooth" to 0.02f),
                customData = mapOf("l0" to "0.2,0.2,0.5,0.5,0.2,0.65,0.85,0.4")
            ),
            mod("lfo1", ModuleType.LFO, 1, 3, mapOf("rate" to 2.33f, "depth" to 3.4f)),
            mod("vcf1", ModuleType.VCF, 1, 4, mapOf("cutoff" to 280f, "res" to 0.54f, "cvAmt" to 0.82f, "drive" to 1.8f)),
            mod("env1", ModuleType.ENV, 2, 0, mapOf("att" to 0.005f, "dec" to 0.25f, "sus" to 0.85f, "rel" to 0.10f)),
            mod("vca1", ModuleType.VCA, 2, 1, mapOf("lvl1" to 0.85f, "curve" to 0.2f)),
            mod("dst1", ModuleType.FX_DIST, 2, 2, mapOf("mode" to 2f, "drive" to 4.2f, "tone" to 3400f, "mix" to 0.58f)),
            mod("phs1", ModuleType.FX_PHASE, 2, 3, mapOf("rate" to 0.65f, "depth" to 0.62f, "center" to 920f, "feedback" to 0.42f, "mix" to 0.44f)),
            mod("mix1", ModuleType.MIX_HEX, 2, 4, mapOf("l1" to 0.96f, "l2" to 0.88f, "l3" to 0.40f, "l5" to 0.82f, "p5" to -0.85f, "l6" to 0.82f, "p6" to 0.85f)),
            mod("lim1", ModuleType.LIM, 2, 5, mapOf("thresh" to 0.82f, "makeup" to 0.0f)),
            mod("out1", ModuleType.OUT, 2, 6, mapOf("gainDb" to -2.0f))
        ),
        cables = listOf(
            cab("ds1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("ds2", "clk1", "clk1", "seq1", "clk", 4),
            cab("ds3", "clk1", "clk2", "twk1", "clk", 4),
            cab("ds4", "dseq1", "t1", "kick1", "trig", 2),
            cab("ds5", "dseq1", "t2", "snare1", "trig", 5),
            cab("ds6", "dseq1", "t3", "hat1", "trig", 4),
            cab("ds7", "seq1", "cv", "wt1", "pitch", 1),
            cab("ds8", "seq1", "gate", "env1", "gate", 2),
            cab("ds9", "twk1", "cv1", "lfo1", "rateCv", 6),
            cab("ds10", "lfo1", "sin", "vcf1", "cutCv", 3),
            cab("ds11", "lfo1", "tri", "wt1", "posCv", 6),
            cab("ds12", "wt1", "out", "vcf1", "in", 0),
            cab("ds13", "vcf1", "lp", "vca1", "in1", 0),
            cab("ds14", "env1", "env", "vca1", "cv1", 3),
            cab("ds15", "vca1", "out1", "dst1", "inL", 0),
            cab("ds16", "vca1", "out1", "dst1", "inR", 5),
            cab("ds17", "dst1", "outL", "phs1", "inL", 0),
            cab("ds18", "dst1", "outR", "phs1", "inR", 5),
            cab("ds19", "kick1", "out", "mix1", "in1", 6),
            cab("ds20", "snare1", "out", "mix1", "in2", 5),
            cab("ds21", "hat1", "out", "mix1", "in3", 2),
            cab("ds22", "phs1", "outL", "mix1", "in5", 0),
            cab("ds23", "phs1", "outR", "mix1", "in6", 5),
            cab("ds24", "mix1", "outL", "lim1", "inL", 0),
            cab("ds25", "mix1", "outR", "lim1", "inR", 5),
            cab("ds26", "lim1", "outL", "out1", "inL", 0),
            cab("ds27", "lim1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Classic Wobble",
                moduleParams = mapOf(
                    "wt1" to mapOf("bank" to 5f, "fold" to 0.35f),
                    "dst1" to mapOf("drive" to 4.2f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Formant Growl",
                moduleParams = mapOf(
                    "wt1" to mapOf("bank" to 1f, "fold" to 0.62f),
                    "vcf1" to mapOf("cutoff" to 480f, "res" to 0.68f),
                    "dst1" to mapOf("drive" to 7.8f)
                )
            )
        )
    )

    // 17. Deep House (122 BPM) — Four-on-the-floor groove + warm rounded sub bass & Min7 chord stabs
    private fun deepHouse() = RackPatch(
        id = "factory_deep_house",
        name = "Deep House (122 BPM)",
        description = "122 BPM four-on-the-floor kick, offbeat hats, warm rounded sub-bass & stereo filtered Min7 chord stabs in dubby delay and hall.",
        rowCount = 4,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 122f, "swing" to 0.16f, "div1" to 6f, "div2" to 2f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.22f),
                customData = mapOf(
                    "r0" to "1000100010001000",
                    "r1" to "0010001000100010",
                    "r2" to "0000100000001000"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -2f, "decay" to 0.28f, "tone" to 0.38f, "snap" to 0.58f, "level" to 0.98f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 4f, "tune" to 1f, "decay" to 0.11f, "tone" to 0.68f, "snap" to 0.72f, "level" to 0.34f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 2f, "tune" to -1f, "decay" to 0.16f, "tone" to 0.52f, "snap" to 0.7f, "level" to 0.60f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 1, 0,
                mapOf("octave" to 2f, "slideTime" to 0.04f, "gateLen" to 0.68f),
                customData = mapOf(
                    "notes" to "0,0,0,3,0,0,5,3,0,0,7,5,3,0,5,7",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0",
                    "gates" to "1001001001001010",
                    "accents" to "1000001000001000",
                    "slides" to "0000000000000000"
                )
            ),
            mod("vco1", ModuleType.VCO, 1, 1, mapOf("coarse" to 0f, "fmAmt" to 0.0f)),
            mod("env1", ModuleType.ENV, 1, 2, mapOf("att" to 0.006f, "dec" to 0.20f, "sus" to 0.35f, "rel" to 0.12f)),
            mod("vcf1", ModuleType.VCF, 1, 3, mapOf("cutoff" to 240f, "res" to 0.16f, "cvAmt" to 0.42f, "drive" to 1.2f)),
            mod("vca1", ModuleType.VCA, 1, 4, mapOf("lvl1" to 0.80f, "curve" to 0.25f)),
            mod("chd1", ModuleType.SEQ_CHORD, 2, 0, mapOf("length" to 4f, "octave" to 3f, "gateLen" to 0.48f), customData = mapOf("roots" to "0,5,7,3", "types" to "3,3,3,2")),
            mod("saw1", ModuleType.SUPERSAW, 2, 1, mapOf("waves" to 7f, "detune" to 0.44f, "att" to 0.015f, "dec" to 0.42f, "sus" to 0.22f, "rel" to 0.55f, "gain" to 0.52f)),
            mod("pad1", ModuleType.PAD, 2, 2, mapOf("preset" to 2f, "tune" to 0f, "morph" to 0.38f, "spread" to 0.80f, "level" to 0.38f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 3, mapOf("timeL" to 246f, "timeR" to 369f, "feedback" to 0.46f, "pingPong" to 0.8f, "mix" to 0.34f)),
            mod("rvb2", ModuleType.FX_RVB2, 2, 4, mapOf("decay" to 0.82f, "shimmer" to 0.16f, "mix" to 0.32f)),
            mod("dmix1", ModuleType.MIX_4, 3, 0, mapOf("l1" to 0.96f, "l2" to 0.54f, "l3" to 0.66f)),
            mod("mix1", ModuleType.MIX_HEX, 3, 1, mapOf("l1" to 0.94f, "p1" to -1f, "l2" to 0.94f, "p2" to 1f, "l3" to 0.82f, "l5" to 0.72f, "p5" to -1f, "l6" to 0.72f, "p6" to 1f)),
            mod("out1", ModuleType.OUT, 3, 2, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("dh1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("dh2", "clk1", "clk1", "seq1", "clk", 4),
            cab("dh3", "clk1", "clk2", "chd1", "clk", 4),
            cab("dh4", "dseq1", "t1", "kick1", "trig", 2),
            cab("dh5", "dseq1", "t2", "hat1", "trig", 4),
            cab("dh6", "dseq1", "t3", "snare1", "trig", 5),
            cab("dh7", "seq1", "cv", "vco1", "pitch", 1),
            cab("dh8", "seq1", "gate", "env1", "gate", 2),
            cab("dh9", "vco1", "tri", "vcf1", "in", 0),
            cab("dh10", "env1", "env", "vcf1", "cutCv", 3),
            cab("dh11", "vcf1", "lp", "vca1", "in1", 0),
            cab("dh12", "env1", "env", "vca1", "cv1", 3),
            cab("dh13", "chd1", "cv1", "saw1", "cv", 1),
            cab("dh14", "chd1", "gate", "saw1", "gate", 2),
            cab("dh15", "chd1", "cv2", "pad1", "cv", 1),
            cab("dh16", "saw1", "outL", "dly1", "inL", 0),
            cab("dh17", "saw1", "outR", "dly1", "inR", 5),
            cab("dh18", "pad1", "outL", "dly1", "inL", 0),
            cab("dh19", "pad1", "outR", "dly1", "inR", 5),
            cab("dh20", "dly1", "outL", "rvb2", "inL", 0),
            cab("dh21", "dly1", "outR", "rvb2", "inR", 5),
            cab("dh22", "kick1", "out", "dmix1", "in1", 6),
            cab("dh23", "hat1", "out", "dmix1", "in2", 2),
            cab("dh24", "snare1", "out", "dmix1", "in3", 5),
            cab("dh25", "dmix1", "outL", "mix1", "in1", 6),
            cab("dh26", "dmix1", "outR", "mix1", "in2", 2),
            cab("dh27", "vca1", "out1", "mix1", "in3", 0),
            cab("dh28", "rvb2", "outL", "mix1", "in5", 0),
            cab("dh29", "rvb2", "outR", "mix1", "in6", 5),
            cab("dh30", "mix1", "outL", "out1", "inL", 0),
            cab("dh31", "mix1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Sunset Deep",
                moduleParams = mapOf(
                    "dly1" to mapOf("feedback" to 0.46f, "mix" to 0.34f),
                    "rvb2" to mapOf("mix" to 0.32f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Afterhours Dub",
                moduleParams = mapOf(
                    "dly1" to mapOf("feedback" to 0.68f, "mix" to 0.52f),
                    "rvb2" to mapOf("mix" to 0.48f)
                )
            )
        )
    )

    // 18. Breakbeat / Electro (128 BPM) — Syncopated 808 electro beat + wide stereo phased FM stabs
    private fun breakbeatElectro() = RackPatch(
        id = "factory_breakbeat_electro",
        name = "Breakbeat / Electro (128 BPM)",
        description = "128 BPM syncopated Detroit electro drum pattern with punchy 808 kick/snare & wide stereo phased FM bass stabs.",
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
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -1f, "decay" to 0.30f, "tone" to 0.52f, "snap" to 0.82f, "level" to 1.0f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "tune" to 1f, "decay" to 0.18f, "tone" to 0.72f, "snap" to 0.92f, "level" to 0.84f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to 2f, "decay" to 0.055f, "tone" to 0.78f, "snap" to 0.82f, "level" to 0.42f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 1, 0,
                mapOf("octave" to 2f, "slideTime" to 0.02f, "gateLen" to 0.48f),
                customData = mapOf(
                    "notes" to "0,0,7,0,3,0,10,7,0,0,5,3,0,0,7,5",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0",
                    "gates" to "1010010110100101",
                    "accents" to "1010000110100001",
                    "slides" to "0000000000000000",
                    "vel" to "0.95,0.6,0.85,0.6,0.7,0.8,0.6,0.9,0.95,0.6,0.85,0.6,0.7,0.8,0.6,0.9"
                )
            ),
            mod("fm1", ModuleType.FM_OP, 1, 1, mapOf("ratio" to 2.5f, "index" to 2.6f, "feedback" to 0.25f, "decay" to 0.22f, "modEnv" to 0.82f)),
            mod("phs1", ModuleType.FX_PHASE, 1, 2, mapOf("rate" to 0.72f, "depth" to 0.68f, "center" to 920f, "feedback" to 0.50f, "mix" to 0.54f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 3, mapOf("timeL" to 117f, "timeR" to 234f, "feedback" to 0.34f, "pingPong" to 0.85f, "mix" to 0.22f)),
            mod("mix1", ModuleType.MIX_HEX, 2, 0, mapOf("l1" to 0.94f, "l2" to 0.82f, "l3" to 0.45f, "l5" to 0.78f, "p5" to -1f, "l6" to 0.78f, "p6" to 1f)),
            mod("eqc1", ModuleType.EQ_COMP, 2, 1, mapOf("lowDb" to 1.5f, "highDb" to 1.0f, "threshDb" to -14f, "ratio" to 3.5f, "attack" to 0.012f, "release" to 0.14f, "makeupDb" to 1.5f)),
            mod("out1", ModuleType.OUT, 2, 2, mapOf("gainDb" to -1.5f))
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
            cab("be10", "phs1", "outL", "dly1", "inL", 0),
            cab("be11", "phs1", "outR", "dly1", "inR", 5),
            cab("be12", "kick1", "out", "mix1", "in1", 6),
            cab("be13", "snare1", "out", "mix1", "in2", 5),
            cab("be14", "hat1", "out", "mix1", "in3", 2),
            cab("be15", "dly1", "outL", "mix1", "in5", 0),
            cab("be16", "dly1", "outR", "mix1", "in6", 5),
            cab("be17", "mix1", "outL", "eqc1", "inL", 0),
            cab("be18", "mix1", "outR", "eqc1", "inR", 5),
            cab("be19", "eqc1", "outL", "out1", "inL", 0),
            cab("be20", "eqc1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Detroit Electro",
                moduleParams = mapOf(
                    "fm1" to mapOf("index" to 2.6f, "decay" to 0.22f),
                    "phs1" to mapOf("rate" to 0.72f, "mix" to 0.54f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Laser Funk",
                moduleParams = mapOf(
                    "fm1" to mapOf("index" to 4.8f, "decay" to 0.34f),
                    "phs1" to mapOf("rate" to 1.8f, "feedback" to 0.72f, "mix" to 0.74f)
                )
            )
        )
    )

    // 19. Downtempo / Trip-Hop (88 BPM) — Heavy slow swung drums + plucked echoes & moody warm pad
    private fun downtempoTripHop() = RackPatch(
        id = "factory_downtempo_triphop",
        name = "Downtempo / Trip-Hop (88 BPM)",
        description = "88 BPM swung moody Bristol trip-hop beat, sparse plucked echoes & warm dark analog pad in cavernous stereo delay and reverb.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 88f, "swing" to 0.28f, "div1" to 6f)),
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
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "tune" to -2f, "decay" to 0.28f, "tone" to 0.48f, "snap" to 0.72f, "level" to 0.80f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to -1f, "decay" to 0.075f, "tone" to 0.56f, "snap" to 0.55f, "level" to 0.34f)),
            mod("roll1", ModuleType.SEQ_ROLL, 1, 0, mapOf("octave" to 3f, "gateLen" to 0.72f), customData = mapOf("steps" to "0,-1,-1,3,-1,7,-1,-1,5,-1,-1,3,-1,0,-1,-1")),
            mod("plk1", ModuleType.PLUCK, 1, 1, mapOf("engine" to 0f, "structure" to 0.38f, "brightness" to 0.56f, "damping" to 0.70f, "gain" to 0.95f)),
            mod("pad1", ModuleType.PAD, 1, 2, mapOf("preset" to 2f, "tune" to -12f, "morph" to 0.24f, "spread" to 0.86f, "level" to 0.36f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 3, mapOf("timeL" to 341f, "timeR" to 511f, "feedback" to 0.58f, "pingPong" to 0.8f, "mix" to 0.44f)),
            mod("rvb2", ModuleType.FX_RVB2, 1, 4, mapOf("decay" to 0.92f, "shimmer" to 0.22f, "mix" to 0.44f)),
            mod("mix1", ModuleType.MIX_HEX, 2, 0, mapOf("l1" to 0.92f, "l2" to 0.76f, "l3" to 0.36f, "l5" to 0.86f, "p5" to -1f, "l6" to 0.86f, "p6" to 1f)),
            mod("vnl1", ModuleType.FX_VINYL, 2, 1, mapOf("crackle" to 0.22f, "hiss" to 0.14f, "wow" to 0.18f, "wear" to 0.28f)),
            mod("out1", ModuleType.OUT, 2, 2, mapOf("gainDb" to -1.5f))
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
            cab("dt10", "pad1", "outL", "rvb2", "inL", 1),
            cab("dt11", "pad1", "outR", "rvb2", "inR", 7),
            cab("dt12", "dly1", "outL", "rvb2", "inL", 0),
            cab("dt13", "dly1", "outR", "rvb2", "inR", 5),
            cab("dt14", "kick1", "out", "mix1", "in1", 6),
            cab("dt15", "snare1", "out", "mix1", "in2", 5),
            cab("dt16", "hat1", "out", "mix1", "in3", 2),
            cab("dt17", "rvb2", "outL", "mix1", "in5", 0),
            cab("dt18", "rvb2", "outR", "mix1", "in6", 5),
            cab("dt19", "mix1", "outL", "vnl1", "inL", 0),
            cab("dt20", "mix1", "outR", "vnl1", "inR", 5),
            cab("dt21", "vnl1", "outL", "out1", "inL", 0),
            cab("dt22", "vnl1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Bristol Haze",
                moduleParams = mapOf(
                    "dly1" to mapOf("feedback" to 0.58f, "mix" to 0.44f),
                    "rvb2" to mapOf("mix" to 0.44f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Midnight Smoke",
                moduleParams = mapOf(
                    "pad1" to mapOf("morph" to 0.48f, "level" to 0.52f),
                    "rvb2" to mapOf("shimmer" to 0.42f, "mix" to 0.58f)
                )
            )
        )
    )

    // 20. Chiptune / 8-Bit (142 BPM) — Fast 25% pulse arpeggio + 8-bit drums + bitcrushing
    private fun chiptune() = RackPatch(
        id = "factory_chiptune",
        name = "Chiptune / 8-Bit (142 BPM)",
        description = "142 BPM retro NES/GameBoy 25%-duty pulse arpeggio with crunchy 8-bit drums & heavy bitcrusher decimation.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 142f, "div1" to 6f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.18f),
                customData = mapOf(
                    "r0" to "1000101010001000",
                    "r1" to "0010101000101011"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to 2f, "decay" to 0.12f, "tone" to 0.62f, "snap" to 0.9f, "level" to 0.85f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 3f, "tune" to 4f, "decay" to 0.05f, "tone" to 0.85f, "snap" to 0.88f, "level" to 0.42f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 1, 0,
                mapOf("octave" to 4f, "slideTime" to 0.01f, "gateLen" to 0.55f),
                customData = mapOf(
                    "notes" to "0,4,7,12,7,4,0,4,5,9,12,5,12,9,5,9",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,1,0,0,0,0",
                    "gates" to "1111111111111111",
                    "accents" to "1000100010001000",
                    "slides" to "0000000000000000",
                    "vel" to "0.9,0.75,0.8,0.95,0.8,0.75,0.85,0.75,0.9,0.75,0.8,0.95,0.8,0.75,0.85,0.75"
                )
            ),
            mod("vco1", ModuleType.VCO, 1, 1, mapOf("coarse" to 0f, "pw" to 0.25f, "fmAmt" to 0.0f)),
            mod("env1", ModuleType.ENV, 1, 2, mapOf("att" to 0.002f, "dec" to 0.11f, "sus" to 0.28f, "rel" to 0.04f)),
            mod("vca1", ModuleType.VCA, 1, 3, mapOf("lvl1" to 0.72f, "curve" to 0.1f)),
            mod("bit1", ModuleType.FX_BIT, 1, 4, mapOf("bits" to 4f, "downsample" to 7f, "mix" to 0.74f)),
            mod("vcf1", ModuleType.VCF, 2, 0, mapOf("cutoff" to 45f, "res" to 0.0f, "drive" to 1.0f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 1, mapOf("timeL" to 105f, "timeR" to 211f, "feedback" to 0.28f, "pingPong" to 0.85f, "mix" to 0.24f)),
            mod("mix1", ModuleType.MIX_4, 2, 2, mapOf("l1" to 0.78f, "p1" to -1f, "l2" to 0.78f, "p2" to 1f, "l3" to 0.88f, "l4" to 0.56f)),
            mod("out1", ModuleType.OUT, 2, 3, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("ct1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("ct2", "clk1", "clk1", "seq1", "clk", 4),
            cab("ct3", "dseq1", "t1", "kick1", "trig", 2),
            cab("ct4", "dseq1", "t2", "hat1", "trig", 4),
            cab("ct5", "seq1", "cv", "vco1", "pitch", 1),
            cab("ct6", "seq1", "gate", "env1", "gate", 2),
            cab("ct7", "vco1", "pls", "vcf1", "in", 0),
            cab("ct7b", "vcf1", "hp", "vca1", "in1", 0),
            cab("ct8", "env1", "env", "vca1", "cv1", 3),
            cab("ct9", "vca1", "out1", "bit1", "inL", 0),
            cab("ct10", "vca1", "out1", "bit1", "inR", 5),
            cab("ct11", "bit1", "outL", "dly1", "inL", 0),
            cab("ct12", "bit1", "outR", "dly1", "inR", 5),
            cab("ct13", "dly1", "outL", "mix1", "in1", 0),
            cab("ct14", "dly1", "outR", "mix1", "in2", 5),
            cab("ct15", "kick1", "out", "mix1", "in3", 6),
            cab("ct16", "hat1", "out", "mix1", "in4", 2),
            cab("ct17", "mix1", "outL", "out1", "inL", 0),
            cab("ct18", "mix1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "8-Bit Hero",
                moduleParams = mapOf(
                    "vco1" to mapOf("pw" to 0.25f),
                    "bit1" to mapOf("bits" to 4f, "downsample" to 7f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Boss Battle",
                moduleParams = mapOf(
                    "vco1" to mapOf("pw" to 0.12f),
                    "bit1" to mapOf("bits" to 3f, "downsample" to 12f, "mix" to 0.88f)
                )
            )
        )
    )

    // 21. Drone / Dark Ambient (64 BPM) — Slow evolving sub drone + generative harmonic drift & granular abyss
    private fun darkAmbientDrone() = RackPatch(
        id = "factory_dark_ambient_drone",
        name = "Dark Ambient Drone (64 BPM)",
        description = "64 BPM deep breathing sub drone & drifting dark pad washed through stereo phasing, sub-octave granular clouds & vast reverb.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 64f, "div1" to 0f)),
            mod("lfo1", ModuleType.LFO, 0, 1, mapOf("rate" to 0.05f, "depth" to 0.14f)),
            mod("vco1", ModuleType.VCO, 0, 2, mapOf("coarse" to -18f, "fmAmt" to 0.08f, "drift" to 0.35f)),
            mod("rnd1", ModuleType.SEQ_RAND, 0, 3, mapOf("lock" to 0.45f, "length" to 6f, "range" to 0.75f, "density" to 0.65f)),
            mod("pad1", ModuleType.PAD, 0, 4, mapOf("preset" to 13f, "tune" to -12f, "morph" to 0.28f, "spread" to 0.92f, "level" to 0.50f)),
            mod("phs1", ModuleType.FX_PHASE, 1, 0, mapOf("rate" to 0.07f, "depth" to 0.86f, "center" to 360f, "feedback" to 0.64f, "mix" to 0.68f)),
            mod("grn1", ModuleType.FX_GRAIN, 1, 1, mapOf("size" to 0.34f, "density" to 0.82f, "pitch" to -12f, "spread" to 0.85f, "mix" to 0.58f)),
            mod("rvb2", ModuleType.FX_RVB2, 1, 2, mapOf("decay" to 0.96f, "shimmer" to 0.30f, "damp" to 3200f, "mix" to 0.74f)),
            mod("mix1", ModuleType.MIX_4, 2, 0, mapOf("l1" to 0.68f, "p1" to -0.6f, "l2" to 0.68f, "p2" to 0.6f, "l3" to 0.76f, "p3" to -1f, "l4" to 0.76f, "p4" to 1f)),
            mod("out1", ModuleType.OUT, 2, 1, mapOf("gainDb" to -1.0f))
        ),
        cables = listOf(
            cab("da1", "clk1", "clk1", "rnd1", "clk", 4),
            cab("da2", "lfo1", "sin", "vco1", "pitch", 3),
            cab("da3", "rnd1", "cv", "pad1", "morph", 6),
            cab("da4", "rnd1", "cv", "grn1", "posCv", 6),
            cab("da5", "vco1", "saw", "mix1", "in1", 0),
            cab("da6", "vco1", "sin", "mix1", "in2", 1),
            cab("da7", "pad1", "outL", "mix1", "in3", 5),
            cab("da8", "pad1", "outR", "mix1", "in4", 7),
            cab("da9", "mix1", "outL", "phs1", "inL", 0),
            cab("da10", "mix1", "outR", "phs1", "inR", 5),
            cab("da11", "phs1", "outL", "grn1", "inL", 0),
            cab("da12", "phs1", "outR", "grn1", "inR", 5),
            cab("da13", "grn1", "outL", "rvb2", "inL", 0),
            cab("da14", "grn1", "outR", "rvb2", "inR", 5),
            cab("da15", "rvb2", "outL", "out1", "inL", 0),
            cab("da16", "rvb2", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Abyssal Void",
                moduleParams = mapOf(
                    "grn1" to mapOf("pitch" to -12f, "mix" to 0.58f),
                    "rvb2" to mapOf("decay" to 0.96f, "shimmer" to 0.30f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Frozen Cathedral",
                moduleParams = mapOf(
                    "grn1" to mapOf("pitch" to 7f, "freeze" to 1f, "mix" to 0.78f),
                    "rvb2" to mapOf("decay" to 0.98f, "shimmer" to 0.55f)
                )
            )
        )
    )

    // 22. Trap / Phonk (144 BPM) — Half-time drums, rolling 32nd hi-hats, pitched booming 808 & dark Phonk FM cowbell
    private fun trapPhonk() = RackPatch(
        id = "factory_trap_phonk",
        name = "Trap / Phonk (144 BPM)",
        description = "144 BPM half-time trap drums with CHANCE 32nd hi-hat ratchets, pitched sliding 808 kick, gritty Memphis Phonk FM cowbell & bus EQ:COMP punch.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 144f, "div1" to 6f, "div2" to 8f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.22f),
                customData = mapOf(
                    "r0" to "1000001000100000",
                    "r1" to "0000000010000000",
                    "r2" to "1010101010101010"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to 0f, "decay" to 0.38f, "tone" to 0.48f, "snap" to 0.74f, "level" to 1.0f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 2f, "tune" to 1f, "decay" to 0.18f, "tone" to 0.74f, "snap" to 0.92f, "level" to 0.88f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to 3f, "decay" to 0.045f, "tone" to 0.84f, "snap" to 0.88f, "level" to 0.44f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 1, 0,
                mapOf("octave" to 4f, "slideTime" to 0.06f, "gateLen" to 0.85f),
                customData = mapOf(
                    "notes" to "0,0,0,0,0,0,3,3,0,0,5,5,3,3,0,0",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0",
                    "gates" to "1000001000100000",
                    "accents" to "1000001000100000",
                    "slides" to "0000001000101000"
                )
            ),
            mod("roll1", ModuleType.SEQ_ROLL, 1, 1, mapOf("octave" to 4f, "gateLen" to 0.55f), customData = mapOf("steps" to "0,-1,3,0,7,-1,6,3,0,-1,3,7,6,-1,3,0")),
            mod("fm1", ModuleType.FM_OP, 1, 2, mapOf("ratio" to 1.48f, "index" to 2.5f, "feedback" to 0.46f, "decay" to 0.16f, "modEnv" to 0.78f, "level" to 0.88f)),
            mod("chc1", ModuleType.CHANCE, 1, 3, mapOf("p1" to 0.32f)),
            mod("dst1", ModuleType.FX_DIST, 1, 4, mapOf("mode" to 0f, "drive" to 3.4f, "tone" to 4600f, "mix" to 0.54f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 0, mapOf("timeL" to 156f, "timeR" to 312f, "feedback" to 0.42f, "pingPong" to 0.92f, "mix" to 0.38f)),
            mod("mix1", ModuleType.MIX_HEX, 2, 1, mapOf("l1" to 0.94f, "l2" to 0.88f, "l3" to 0.48f, "l5" to 0.98f, "p5" to -1f, "l6" to 0.98f, "p6" to 1f)),
            mod("eqc1", ModuleType.EQ_COMP, 2, 2, mapOf("lowDb" to 2.5f, "lMidDb" to -1.0f, "hMidDb" to 2.0f, "highDb" to 2.5f, "threshDb" to -10f, "ratio" to 2.4f, "attack" to 0.014f, "release" to 0.10f, "makeupDb" to 1.5f)),
            mod("out1", ModuleType.OUT, 2, 3, mapOf("gainDb" to -2.0f))
        ),
        cables = listOf(
            cab("tp1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("tp2", "clk1", "clk1", "seq1", "clk", 4),
            cab("tp3", "clk1", "clk1", "roll1", "clk", 4),
            cab("tp4", "clk1", "clk2", "chc1", "in1", 4),
            cab("tp5", "dseq1", "t1", "kick1", "trig", 2),
            cab("tp6", "seq1", "cv", "kick1", "pitchCv", 1),
            cab("tp7", "dseq1", "t2", "snare1", "trig", 5),
            cab("tp8", "dseq1", "t3", "hat1", "trig", 4),
            cab("tp9", "chc1", "b1", "hat1", "trig", 7),
            cab("tp10", "roll1", "cv", "fm1", "pitch", 1),
            cab("tp11", "roll1", "gate", "fm1", "gate", 2),
            cab("tp12", "fm1", "out", "dst1", "inL", 0),
            cab("tp13", "fm1", "out", "dst1", "inR", 5),
            cab("tp14", "dst1", "outL", "dly1", "inL", 0),
            cab("tp15", "dst1", "outR", "dly1", "inR", 5),
            cab("tp16", "kick1", "out", "mix1", "in1", 6),
            cab("tp17", "snare1", "out", "mix1", "in2", 5),
            cab("tp18", "hat1", "out", "mix1", "in3", 2),
            cab("tp19", "dly1", "outL", "mix1", "in5", 0),
            cab("tp20", "dly1", "outR", "mix1", "in6", 5),
            cab("tp21", "mix1", "outL", "eqc1", "inL", 0),
            cab("tp22", "mix1", "outR", "eqc1", "inR", 5),
            cab("tp23", "eqc1", "outL", "out1", "inL", 0),
            cab("tp24", "eqc1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Memphis Bounce",
                moduleParams = mapOf(
                    "kick1" to mapOf("decay" to 0.38f, "tone" to 0.48f),
                    "dst1" to mapOf("drive" to 3.4f, "mix" to 0.54f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Drift Phonk",
                moduleParams = mapOf(
                    "kick1" to mapOf("decay" to 0.85f, "tone" to 0.78f),
                    "dst1" to mapOf("drive" to 7.5f, "mix" to 0.78f),
                    "chc1" to mapOf("p1" to 0.55f)
                )
            )
        )
    )

    // 23. Vaporwave / Hauntology (76 BPM) — Slowed-down 80s Maj7/Min7 city-pop pads, chorus unison, TAPE & vinyl wow
    private fun vaporwave() = RackPatch(
        id = "factory_vaporwave",
        name = "Vaporwave (76 BPM)",
        description = "76 BPM nostalgic slowed-down Maj7/Min7 city-pop harmony with vintage PAD, detuned UNISON, warm bass, stereo phaser, shimmer reverb, TAPE deck & heavy vinyl wow.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 76f, "swing" to 0.14f, "div1" to 6f, "div2" to 1f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.28f),
                customData = mapOf(
                    "r0" to "1000001000100000",
                    "r1" to "0000100000001000",
                    "r2" to "1010101010101010"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -3f, "decay" to 0.34f, "tone" to 0.34f, "snap" to 0.48f, "level" to 0.86f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "tune" to -3f, "decay" to 0.32f, "tone" to 0.52f, "snap" to 0.65f, "level" to 0.74f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to -2f, "decay" to 0.06f, "tone" to 0.48f, "snap" to 0.45f, "level" to 0.28f)),
            mod("chd1", ModuleType.SEQ_CHORD, 1, 0, mapOf("length" to 4f, "octave" to 3f, "gateLen" to 0.94f), customData = mapOf("roots" to "5,4,2,0", "types" to "2,3,3,2")),
            mod("pad1", ModuleType.PAD, 1, 1, mapOf("preset" to 1f, "tune" to 0f, "morph" to 0.46f, "spread" to 0.88f, "level" to 0.56f)),
            mod("uni1", ModuleType.UNISON, 1, 2, mapOf("voices" to 6f, "detune" to 0.54f, "spread" to 0.86f, "wave" to 1f, "cutoff" to 1800f, "res" to 0.22f, "att" to 0.20f, "rel" to 1.3f, "gain" to 0.48f)),
            mod("vco1", ModuleType.VCO, 1, 3, mapOf("coarse" to -12f, "fmAmt" to 0.0f, "drift" to 0.24f)),
            mod("phs1", ModuleType.FX_PHASE, 1, 4, mapOf("rate" to 0.22f, "depth" to 0.68f, "center" to 620f, "feedback" to 0.42f, "mix" to 0.48f)),
            mod("mix1", ModuleType.MIX_HEX, 2, 0, mapOf("l1" to 0.86f, "l2" to 0.74f, "l3" to 0.34f, "l4" to 0.46f, "l5" to 0.82f, "p5" to -1f, "l6" to 0.82f, "p6" to 1f)),
            mod("rvb2", ModuleType.FX_RVB2, 2, 1, mapOf("decay" to 0.90f, "shimmer" to 0.26f, "damp" to 4200f, "mix" to 0.46f)),
            mod("tape1", ModuleType.TAPE, 2, 2, mapOf("speed" to 0.85f, "dub" to 1f, "loop" to 1f, "gain" to 1.0f)),
            mod("vin1", ModuleType.FX_VINYL, 2, 3, mapOf("crackle" to 0.28f, "hiss" to 0.22f, "wow" to 0.56f, "wear" to 0.58f)),
            mod("out1", ModuleType.OUT, 2, 4, mapOf("gainDb" to 0.5f))
        ),
        cables = listOf(
            cab("vw1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("vw2", "clk1", "clk2", "chd1", "clk", 4),
            cab("vw3", "dseq1", "t1", "kick1", "trig", 2),
            cab("vw4", "dseq1", "t2", "snare1", "trig", 5),
            cab("vw5", "dseq1", "t3", "hat1", "trig", 4),
            cab("vw6", "chd1", "cv1", "pad1", "cv", 1),
            cab("vw7", "chd1", "cv3", "uni1", "pitch", 1),
            cab("vw8", "chd1", "gate", "uni1", "gate", 2),
            cab("vw9", "chd1", "cv1", "vco1", "pitch", 1),
            cab("vw10", "pad1", "outL", "phs1", "inL", 0),
            cab("vw11", "pad1", "outR", "phs1", "inR", 5),
            cab("vw12", "uni1", "outL", "phs1", "inL", 0),
            cab("vw13", "uni1", "outR", "phs1", "inR", 5),
            cab("vw14", "kick1", "out", "mix1", "in1", 6),
            cab("vw15", "snare1", "out", "mix1", "in2", 5),
            cab("vw16", "hat1", "out", "mix1", "in3", 2),
            cab("vw17", "vco1", "sin", "mix1", "in4", 1),
            cab("vw18", "phs1", "outL", "mix1", "in5", 0),
            cab("vw19", "phs1", "outR", "mix1", "in6", 5),
            cab("vw20", "mix1", "outL", "rvb2", "inL", 0),
            cab("vw21", "mix1", "outR", "rvb2", "inR", 5),
            cab("vw22", "rvb2", "outL", "tape1", "inL", 0),
            cab("vw23", "rvb2", "outR", "tape1", "inR", 5),
            cab("vw24", "tape1", "outL", "vin1", "inL", 0),
            cab("vw25", "tape1", "outR", "vin1", "inR", 5),
            cab("vw26", "vin1", "outL", "out1", "inL", 0),
            cab("vw27", "vin1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Mallsoft 1987",
                moduleParams = mapOf(
                    "vin1" to mapOf("wow" to 0.56f, "wear" to 0.58f),
                    "rvb2" to mapOf("mix" to 0.46f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Deep Hauntology",
                moduleParams = mapOf(
                    "uni1" to mapOf("cutoff" to 820f, "detune" to 0.80f),
                    "vin1" to mapOf("crackle" to 0.55f, "wow" to 0.82f, "wear" to 0.80f),
                    "rvb2" to mapOf("decay" to 0.95f, "mix" to 0.65f)
                )
            )
        )
    )

    // 24. EBM / Darkwave (118 BPM) — Driving octave-leaping saw bass, cold phased UNISON lead & mechanical drums
    private fun ebmDarkwave() = RackPatch(
        id = "factory_ebm_darkwave",
        name = "EBM / Darkwave (118 BPM)",
        description = "118 BPM cold mechanical four-on-the-floor kick & snare, driving octave-jumping distorted saw bass & icy phased UNISON darkwave lead.",
        rowCount = 4,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 118f, "div1" to 6f, "div2" to 4f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.22f),
                customData = mapOf(
                    "r0" to "1000100010001000",
                    "r1" to "0000100000001000",
                    "r2" to "1010101010101010"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -1f, "decay" to 0.28f, "tone" to 0.62f, "snap" to 0.88f, "level" to 1.0f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "tune" to 0f, "decay" to 0.24f, "tone" to 0.70f, "snap" to 0.94f, "level" to 0.86f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to 2f, "decay" to 0.055f, "tone" to 0.82f, "snap" to 0.82f, "level" to 0.38f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 1, 0,
                mapOf("octave" to 2f, "slideTime" to 0.02f, "gateLen" to 0.60f),
                customData = mapOf(
                    "notes" to "0,0,0,0,0,0,3,0,0,0,0,0,7,5,3,0",
                    "oct" to "0,1,0,0,0,1,0,1,0,1,0,0,0,0,0,1",
                    "gates" to "1111111111111111",
                    "accents" to "1001100110011010",
                    "slides" to "0000000000000000"
                )
            ),
            mod("vco1", ModuleType.VCO, 1, 1, mapOf("coarse" to -3f, "pw" to 0.35f, "fmAmt" to 0.0f)),
            mod("env1", ModuleType.ENV, 1, 2, mapOf("att" to 0.003f, "dec" to 0.14f, "sus" to 0.16f, "rel" to 0.06f)),
            mod("vcf1", ModuleType.VCF, 1, 3, mapOf("cutoff" to 320f, "res" to 0.36f, "cvAmt" to 0.72f, "drive" to 2.1f)),
            mod("vca1", ModuleType.VCA, 1, 4, mapOf("lvl1" to 0.80f, "curve" to 0.35f)),
            mod("dst1", ModuleType.FX_DIST, 1, 5, mapOf("mode" to 0f, "drive" to 2.4f, "tone" to 4800f, "mix" to 0.42f)),
            mod("roll1", ModuleType.SEQ_ROLL, 2, 0, mapOf("octave" to 4f, "gateLen" to 0.70f), customData = mapOf("steps" to "9,-1,12,9,10,-1,9,7,9,-1,12,14,12,-1,10,9")),
            mod("uni1", ModuleType.UNISON, 2, 1, mapOf("voices" to 6f, "detune" to 0.38f, "spread" to 0.85f, "wave" to 3f, "cutoff" to 2400f, "res" to 0.32f, "att" to 0.012f, "rel" to 0.36f, "gain" to 0.56f)),
            mod("phs1", ModuleType.FX_PHASE, 2, 2, mapOf("rate" to 0.55f, "depth" to 0.68f, "center" to 960f, "feedback" to 0.48f, "mix" to 0.56f)),
            mod("rvb1", ModuleType.FX_RVB1, 3, 0, mapOf("size" to 0.76f, "damp" to 0.35f, "width" to 0.85f, "mix" to 0.36f)),
            mod("mix1", ModuleType.MIX_HEX, 3, 1, mapOf("l1" to 0.96f, "l2" to 0.84f, "l3" to 0.42f, "l4" to 0.82f, "l5" to 0.74f, "p5" to -1f, "l6" to 0.74f, "p6" to 1f)),
            mod("lim1", ModuleType.LIM, 3, 2, mapOf("thresh" to 0.82f, "makeup" to 0.0f)),
            mod("out1", ModuleType.OUT, 3, 3, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("eb1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("eb2", "clk1", "clk1", "seq1", "clk", 4),
            cab("eb3", "clk1", "clk2", "roll1", "clk", 4),
            cab("eb4", "dseq1", "t1", "kick1", "trig", 2),
            cab("eb5", "dseq1", "t2", "snare1", "trig", 5),
            cab("eb6", "dseq1", "t3", "hat1", "trig", 4),
            cab("eb7", "seq1", "cv", "vco1", "pitch", 1),
            cab("eb8", "seq1", "gate", "env1", "gate", 2),
            cab("eb9", "vco1", "saw", "vcf1", "in", 0),
            cab("eb10", "vco1", "pls", "vcf1", "in", 1),
            cab("eb11", "env1", "env", "vcf1", "cutCv", 3),
            cab("eb12", "seq1", "accent", "vcf1", "resCv", 6),
            cab("eb13", "vcf1", "lp", "vca1", "in1", 0),
            cab("eb14", "env1", "env", "vca1", "cv1", 3),
            cab("eb15", "vca1", "out1", "dst1", "inL", 0),
            cab("eb16", "roll1", "cv", "uni1", "pitch", 1),
            cab("eb17", "roll1", "gate", "uni1", "gate", 2),
            cab("eb18", "uni1", "outL", "phs1", "inL", 0),
            cab("eb19", "uni1", "outR", "phs1", "inR", 5),
            cab("eb20", "phs1", "outL", "rvb1", "inL", 0),
            cab("eb21", "phs1", "outR", "rvb1", "inR", 5),
            cab("eb22", "snare1", "out", "rvb1", "inL", 5),
            cab("eb23", "kick1", "out", "mix1", "in1", 6),
            cab("eb24", "snare1", "out", "mix1", "in2", 5),
            cab("eb25", "hat1", "out", "mix1", "in3", 2),
            cab("eb26", "dst1", "outL", "mix1", "in4", 0),
            cab("eb27", "rvb1", "outL", "mix1", "in5", 0),
            cab("eb28", "rvb1", "outR", "mix1", "in6", 5),
            cab("eb29", "mix1", "outL", "lim1", "inL", 0),
            cab("eb30", "mix1", "outR", "lim1", "inR", 5),
            cab("eb31", "lim1", "outL", "out1", "inL", 0),
            cab("eb32", "lim1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Body Music Pulse",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 320f, "res" to 0.36f),
                    "dst1" to mapOf("drive" to 2.4f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Industrial Bite",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 960f, "res" to 0.56f),
                    "dst1" to mapOf("drive" to 6.5f, "mix" to 0.68f),
                    "phs1" to mapOf("feedback" to 0.72f)
                )
            )
        )
    )

    // 25. Dub / Reggae (76 BPM) — One-drop beat, deep sub reggae bass, offbeat chord skank & feedback dub delay
    private fun dubReggae() = RackPatch(
        id = "factory_dub_reggae",
        name = "Dub / Reggae (76 BPM)",
        description = "76 BPM Kingston one-drop beat with heavy round sub bass, offbeat organ+guitar chord skanks & warm damped feedback dub delay + spring hall.",
        rowCount = 4,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 76f, "swing" to 0.32f, "div1" to 6f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.24f),
                customData = mapOf(
                    "r0" to "0000000010000000",
                    "r1" to "0000000010000010",
                    "r2" to "1010101010101010",
                    "r3" to "0010001000100010"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -2f, "decay" to 0.34f, "tone" to 0.32f, "snap" to 0.55f, "level" to 0.98f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "tune" to 3f, "decay" to 0.14f, "tone" to 0.68f, "snap" to 0.88f, "level" to 0.76f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to 1f, "decay" to 0.055f, "tone" to 0.62f, "snap" to 0.6f, "level" to 0.34f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 1, 0,
                mapOf("octave" to 2f, "slideTime" to 0.04f, "gateLen" to 0.78f),
                customData = mapOf(
                    "notes" to "0,0,0,3,5,0,0,0,7,0,5,3,0,0,3,0",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0",
                    "gates" to "1101100010111000",
                    "accents" to "1000100010001000",
                    "slides" to "0000000000000000"
                )
            ),
            mod("vco1", ModuleType.VCO, 1, 1, mapOf("coarse" to -5f, "fmAmt" to 0.0f)),
            mod("env1", ModuleType.ENV, 1, 2, mapOf("att" to 0.010f, "dec" to 0.28f, "sus" to 0.55f, "rel" to 0.14f)),
            mod("vcf1", ModuleType.VCF, 1, 3, mapOf("cutoff" to 220f, "res" to 0.14f, "cvAmt" to 0.28f, "drive" to 1.25f)),
            mod("vca1", ModuleType.VCA, 1, 4, mapOf("lvl1" to 0.92f, "curve" to 0.2f)),
            mod("chd1", ModuleType.SEQ_CHORD, 2, 0, mapOf("length" to 4f, "octave" to 3f, "gateLen" to 0.22f), customData = mapOf("roots" to "7,7,0,2", "types" to "1,1,1,1")),
            mod("saw1", ModuleType.SUPERSAW, 2, 1, mapOf("waves" to 5f, "detune" to 0.18f, "att" to 0.005f, "dec" to 0.10f, "sus" to 0.05f, "rel" to 0.08f, "gain" to 0.56f)),
            mod("plk1", ModuleType.PLUCK, 2, 2, mapOf("engine" to 0f, "structure" to 0.42f, "brightness" to 0.76f, "damping" to 0.46f, "gain" to 0.92f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 3, mapOf("timeL" to 395f, "timeR" to 592f, "feedback" to 0.68f, "pingPong" to 0.85f, "damp" to 2400f, "mix" to 0.54f)),
            mod("rvb1", ModuleType.FX_RVB1, 2, 4, mapOf("size" to 0.80f, "damp" to 0.42f, "width" to 0.88f, "mix" to 0.36f)),
            mod("mix1", ModuleType.MIX_HEX, 3, 0, mapOf("l1" to 0.94f, "l2" to 0.72f, "l3" to 0.36f, "l4" to 0.96f, "l5" to 0.78f, "p5" to -1f, "l6" to 0.78f, "p6" to 1f)),
            mod("out1", ModuleType.OUT, 3, 1, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("dr1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("dr2", "clk1", "clk1", "seq1", "clk", 4),
            cab("dr3", "dseq1", "t4", "chd1", "clk", 4),
            cab("dr4", "dseq1", "t1", "kick1", "trig", 2),
            cab("dr5", "dseq1", "t2", "snare1", "trig", 5),
            cab("dr6", "dseq1", "t3", "hat1", "trig", 4),
            cab("dr7", "seq1", "cv", "vco1", "pitch", 1),
            cab("dr8", "seq1", "gate", "env1", "gate", 2),
            cab("dr9", "vco1", "sin", "vcf1", "in", 0),
            cab("dr10", "vco1", "tri", "vcf1", "in", 1),
            cab("dr11", "env1", "env", "vcf1", "cutCv", 3),
            cab("dr12", "vcf1", "lp", "vca1", "in1", 0),
            cab("dr13", "env1", "env", "vca1", "cv1", 3),
            cab("dr14", "chd1", "cv1", "saw1", "cv", 1),
            cab("dr15", "dseq1", "t4", "saw1", "gate", 2),
            cab("dr16", "chd1", "cv2", "plk1", "pitch", 1),
            cab("dr17", "dseq1", "t4", "plk1", "strum", 2),
            cab("dr18", "saw1", "outL", "dly1", "inL", 0),
            cab("dr19", "saw1", "outR", "dly1", "inR", 5),
            cab("dr20", "plk1", "outL", "dly1", "inL", 0),
            cab("dr21", "plk1", "outR", "dly1", "inR", 5),
            cab("dr22", "snare1", "out", "dly1", "inL", 5),
            cab("dr23", "dly1", "outL", "rvb1", "inL", 0),
            cab("dr24", "dly1", "outR", "rvb1", "inR", 5),
            cab("dr25", "kick1", "out", "mix1", "in1", 6),
            cab("dr26", "snare1", "out", "mix1", "in2", 5),
            cab("dr27", "hat1", "out", "mix1", "in3", 2),
            cab("dr28", "vca1", "out1", "mix1", "in4", 1),
            cab("dr29", "rvb1", "outL", "mix1", "in5", 0),
            cab("dr30", "rvb1", "outR", "mix1", "in6", 5),
            cab("dr31", "mix1", "outL", "out1", "inL", 0),
            cab("dr32", "mix1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Kingston Skank",
                moduleParams = mapOf(
                    "dly1" to mapOf("feedback" to 0.68f, "mix" to 0.54f),
                    "rvb1" to mapOf("mix" to 0.36f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "King Tubby Dub",
                moduleParams = mapOf(
                    "dly1" to mapOf("feedback" to 0.86f, "damp" to 1800f, "mix" to 0.72f),
                    "rvb1" to mapOf("size" to 0.90f, "mix" to 0.56f)
                )
            )
        )
    )

    // 26. Hardstyle / Hardcore (154 BPM) — Distorted pitched hardstyle kick + sidechain-pumped UNISON rave lead
    private fun hardstyle() = RackPatch(
        id = "factory_hardstyle",
        name = "Hardstyle (154 BPM)",
        description = "154 BPM hard-clipped bar-pitched hardstyle kick + sidechain-pumped 12-voice UNISON euphoric rave lead through arena reverb.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 154f, "div1" to 6f, "div2" to 1f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.20f),
                customData = mapOf(
                    "r0" to "1000100010001000",
                    "r1" to "0000100000001000",
                    "r2" to "0010001000100010"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -1f, "decay" to 0.24f, "tone" to 0.72f, "snap" to 0.96f, "level" to 0.95f)),
            mod("clap1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 2f, "tune" to 0f, "decay" to 0.16f, "tone" to 0.76f, "snap" to 0.90f, "level" to 0.70f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 4f, "tune" to 2f, "decay" to 0.11f, "tone" to 0.85f, "snap" to 0.86f, "level" to 0.36f)),
            mod(
                "step1", ModuleType.SEQ_STEP, 1, 0,
                mapOf("length" to 4f, "dir" to 0f, "gateLen" to 0.90f),
                customData = mapOf("notes" to "60,56,58,63,60,56,58,63", "gates" to "1,1,1,1,1,1,1,1")
            ),
            mod("dst1", ModuleType.FX_DIST, 1, 1, mapOf("mode" to 1f, "drive" to 4.4f, "tone" to 4400f, "mix" to 0.64f)),
            mod("roll1", ModuleType.SEQ_ROLL, 1, 2, mapOf("octave" to 4f, "gateLen" to 0.64f), customData = mapOf("steps" to "0,0,7,10,12,10,7,3,5,5,10,12,15,12,10,7")),
            mod("uni1", ModuleType.UNISON, 1, 3, mapOf("voices" to 12f, "detune" to 0.68f, "spread" to 0.92f, "wave" to 2f, "cutoff" to 6400f, "res" to 0.32f, "att" to 0.004f, "rel" to 0.18f, "gain" to 0.74f)),
            mod("rvb2", ModuleType.FX_RVB2, 2, 0, mapOf("decay" to 0.82f, "shimmer" to 0.24f, "mix" to 0.34f)),
            mod("eqc1", ModuleType.EQ_COMP, 2, 1, mapOf("lowDb" to -2.0f, "hMidDb" to 2.5f, "highDb" to 2.5f, "threshDb" to -15f, "ratio" to 5.5f, "attack" to 0.003f, "release" to 0.10f, "makeupDb" to 4.5f)),
            mod("mix1", ModuleType.MIX_HEX, 2, 2, mapOf("l1" to 0.78f, "l2" to 0.68f, "l3" to 0.46f, "l5" to 1.15f, "p5" to -1f, "l6" to 1.15f, "p6" to 1f)),
            mod("lim1", ModuleType.LIM, 2, 3, mapOf("thresh" to 0.82f, "makeup" to 0.0f)),
            mod("out1", ModuleType.OUT, 2, 4, mapOf("gainDb" to -2.0f))
        ),
        cables = listOf(
            cab("hs1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("hs2", "clk1", "clk1", "roll1", "clk", 4),
            cab("hs3", "clk1", "clk2", "step1", "clk", 4),
            cab("hs4", "dseq1", "t1", "kick1", "trig", 2),
            cab("hs5", "step1", "cv", "kick1", "pitchCv", 1),
            cab("hs6", "dseq1", "t2", "clap1", "trig", 5),
            cab("hs7", "dseq1", "t3", "hat1", "trig", 4),
            cab("hs8", "kick1", "out", "dst1", "inL", 6),
            cab("hs9", "roll1", "cv", "uni1", "pitch", 1),
            cab("hs10", "roll1", "gate", "uni1", "gate", 2),
            cab("hs11", "uni1", "outL", "rvb2", "inL", 0),
            cab("hs12", "uni1", "outR", "rvb2", "inR", 5),
            cab("hs13", "rvb2", "outL", "eqc1", "inL", 0),
            cab("hs14", "rvb2", "outR", "eqc1", "inR", 5),
            cab("hs15", "kick1", "out", "eqc1", "scIn", 2),
            cab("hs16", "dst1", "outL", "mix1", "in1", 6),
            cab("hs17", "clap1", "out", "mix1", "in2", 5),
            cab("hs18", "hat1", "out", "mix1", "in3", 2),
            cab("hs19", "eqc1", "outL", "mix1", "in5", 0),
            cab("hs20", "eqc1", "outR", "mix1", "in6", 5),
            cab("hs21", "mix1", "outL", "lim1", "inL", 0),
            cab("hs22", "mix1", "outR", "lim1", "inR", 5),
            cab("hs23", "lim1", "outL", "out1", "inL", 0),
            cab("hs24", "lim1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Euphoric Rave",
                moduleParams = mapOf(
                    "dst1" to mapOf("drive" to 4.4f, "mix" to 0.64f),
                    "uni1" to mapOf("cutoff" to 6400f, "res" to 0.32f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Rawstyle Screamer",
                moduleParams = mapOf(
                    "dst1" to mapOf("drive" to 12.0f, "mix" to 0.90f),
                    "uni1" to mapOf("cutoff" to 3800f, "res" to 0.62f, "detune" to 0.85f)
                )
            )
        )
    )

    // 27. UK Garage / 2-Step (132 BPM) — Swung skippy 2-step drums + WT organ bass + chopped Min7 stabs
    private fun ukGarage() = RackPatch(
        id = "factory_uk_garage",
        name = "UK Garage / 2-Step (132 BPM)",
        description = "132 BPM swung skippy 2-step beat with bouncy WT:VCO organ bassline & syncopated chopped Min7/Maj7 chord stabs in stereo delay.",
        rowCount = 4,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 132f, "swing" to 0.44f, "div1" to 6f, "div2" to 1f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.20f),
                customData = mapOf(
                    "r0" to "1000000000100000",
                    "r1" to "0000100000001000",
                    "r2" to "0010011000100111",
                    "r3" to "1001000000100100"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to 0f, "decay" to 0.22f, "tone" to 0.48f, "snap" to 0.78f, "level" to 0.98f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "tune" to 2f, "decay" to 0.14f, "tone" to 0.74f, "snap" to 0.92f, "level" to 0.82f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to 2f, "decay" to 0.055f, "tone" to 0.80f, "snap" to 0.82f, "level" to 0.42f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 1, 0,
                mapOf("octave" to 2f, "slideTime" to 0.03f, "gateLen" to 0.56f),
                customData = mapOf(
                    "notes" to "0,0,3,0,7,5,3,0,0,0,5,7,10,7,5,3",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0",
                    "gates" to "1001001010010010",
                    "accents" to "1001000010010000",
                    "slides" to "0000000000000000"
                )
            ),
            mod("wt1", ModuleType.WT_VCO, 1, 1, mapOf("bank" to 4f, "pos" to 0.44f, "coarse" to 0f, "fold" to 0.18f, "subLvl" to 0.55f)),
            mod("env1", ModuleType.ENV, 1, 2, mapOf("att" to 0.003f, "dec" to 0.16f, "sus" to 0.18f, "rel" to 0.06f)),
            mod("vcf1", ModuleType.VCF, 1, 3, mapOf("cutoff" to 360f, "res" to 0.24f, "cvAmt" to 0.68f, "drive" to 1.35f)),
            mod("vca1", ModuleType.VCA, 1, 4, mapOf("lvl1" to 0.82f, "curve" to 0.25f)),
            mod("chd1", ModuleType.SEQ_CHORD, 2, 0, mapOf("length" to 4f, "octave" to 3f, "gateLen" to 0.90f), customData = mapOf("roots" to "0,8,5,7", "types" to "3,2,3,3")),
            mod("pad1", ModuleType.PAD, 2, 1, mapOf("preset" to 2f, "tune" to 0f, "morph" to 0.62f, "spread" to 0.90f, "level" to 0.95f)),
            mod("env2", ModuleType.ENV, 2, 2, mapOf("att" to 0.004f, "dec" to 0.24f, "sus" to 0.25f, "rel" to 0.28f)),
            mod("vca2", ModuleType.VCA, 2, 3, mapOf("lvl1" to 1.25f, "lvl2" to 1.25f, "curve" to 0.25f)),
            mod("dly1", ModuleType.FX_DLY1, 2, 4, mapOf("timeL" to 170f, "timeR" to 227f, "feedback" to 0.46f, "pingPong" to 0.92f, "mix" to 0.44f)),
            mod("mix1", ModuleType.MIX_HEX, 3, 0, mapOf("l1" to 0.92f, "l2" to 0.80f, "l3" to 0.46f, "l4" to 0.86f, "l5" to 1.15f, "p5" to -1f, "l6" to 1.15f, "p6" to 1f)),
            mod("out1", ModuleType.OUT, 3, 1, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("uk1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("uk2", "clk1", "clk1", "seq1", "clk", 4),
            cab("uk3", "clk1", "clk2", "chd1", "clk", 4),
            cab("uk4", "dseq1", "t1", "kick1", "trig", 2),
            cab("uk5", "dseq1", "t2", "snare1", "trig", 5),
            cab("uk6", "dseq1", "t3", "hat1", "trig", 4),
            cab("uk7", "seq1", "cv", "wt1", "pitch", 1),
            cab("uk8", "seq1", "gate", "env1", "gate", 2),
            cab("uk9", "wt1", "out", "vcf1", "in", 0),
            cab("uk10", "env1", "env", "vcf1", "cutCv", 3),
            cab("uk11", "vcf1", "lp", "vca1", "in1", 0),
            cab("uk12", "env1", "env", "vca1", "cv1", 3),
            cab("uk13", "chd1", "cv1", "pad1", "cv", 1),
            cab("uk14", "dseq1", "t4", "env2", "gate", 2),
            cab("uk15", "pad1", "outL", "vca2", "in1", 0),
            cab("uk16", "pad1", "outR", "vca2", "in2", 5),
            cab("uk17", "env2", "env", "vca2", "cv1", 3),
            cab("uk18", "env2", "env", "vca2", "cv2", 3),
            cab("uk19", "vca2", "out1", "dly1", "inL", 0),
            cab("uk20", "vca2", "out2", "dly1", "inR", 5),
            cab("uk21", "kick1", "out", "mix1", "in1", 6),
            cab("uk22", "snare1", "out", "mix1", "in2", 5),
            cab("uk23", "hat1", "out", "mix1", "in3", 2),
            cab("uk24", "vca1", "out1", "mix1", "in4", 1),
            cab("uk25", "dly1", "outL", "mix1", "in5", 0),
            cab("uk26", "dly1", "outR", "mix1", "in6", 5),
            cab("uk27", "mix1", "outL", "out1", "inL", 0),
            cab("uk28", "mix1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "2-Step Shuffle",
                moduleParams = mapOf(
                    "clk1" to mapOf("swing" to 0.44f),
                    "wt1" to mapOf("fold" to 0.18f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Dark Bassline",
                moduleParams = mapOf(
                    "clk1" to mapOf("swing" to 0.56f),
                    "wt1" to mapOf("pos" to 0.72f, "fold" to 0.52f),
                    "vcf1" to mapOf("res" to 0.48f)
                )
            )
        )
    )

    // 28. Microsound / Generative Krell — Unclocked self-generating MATHS + CHANCE + S&H + QUANT + PLUCK/FM + GRAIN
    private fun generativeKrell() = RackPatch(
        id = "factory_generative_krell",
        name = "Generative Krell / Microsound",
        description = "Self-generating unclocked West-Coast Krell patch: cycling MATHS triggers CHANCE & Sample-and-Hold into Lydian QUANT, Karplus PLUCK, gated FM bells & microsound granular clouds.",
        rowCount = 3,
        modules = listOf(
            mod("maths1", ModuleType.MATHS, 0, 0, mapOf("rise1" to 0.08f, "fall1" to 0.24f, "curve1" to 0.65f, "cycle1" to 1f, "rise4" to 0.35f, "fall4" to 0.82f, "curve4" to 0.35f, "cycle4" to 1f)),
            mod("chc1", ModuleType.CHANCE, 0, 1, mapOf("p1" to 0.50f)),
            mod("hold1", ModuleType.HOLD, 0, 2, mapOf("slew" to 0.01f)),
            mod("quant1", ModuleType.QUANT, 0, 3, mapOf("scale" to 5f, "root" to 0f, "octave" to 0f)),
            mod("lfo1", ModuleType.LFO, 0, 4, mapOf("rate" to 0.18f, "depth" to 1.6f)),
            mod("env1", ModuleType.ENV, 1, 0, mapOf("att" to 0.002f, "dec" to 0.32f, "sus" to 0.0f, "rel" to 0.22f)),
            mod("plk1", ModuleType.PLUCK, 1, 1, mapOf("engine" to 0f, "structure" to 0.44f, "brightness" to 0.72f, "damping" to 0.62f, "gain" to 0.68f)),
            mod("fm1", ModuleType.FM_OP, 1, 2, mapOf("ratio" to 2.76f, "index" to 2.6f, "feedback" to 0.24f, "decay" to 0.48f, "modEnv" to 0.75f, "level" to 0.88f)),
            mod("mix1", ModuleType.MIX_4, 1, 3, mapOf("l1" to 0.82f, "p1" to -0.75f, "l2" to 0.82f, "p2" to 0.75f, "l3" to 0.84f, "p3" to 0.2f, "master" to 1.0f)),
            mod("grn1", ModuleType.FX_GRAIN, 1, 4, mapOf("size" to 0.075f, "density" to 0.82f, "pitch" to 12f, "spread" to 0.90f, "mix" to 0.44f)),
            mod("rvb2", ModuleType.FX_RVB2, 2, 0, mapOf("decay" to 0.88f, "shimmer" to 0.36f, "mix" to 0.42f)),
            mod("out1", ModuleType.OUT, 2, 1, mapOf("gainDb" to -2.0f))
        ),
        cables = listOf(
            cab("kr1", "maths1", "eoc", "chc1", "in1", 4),
            cab("kr2", "lfo1", "sin", "chc1", "cv1", 6),
            cab("kr3", "chc1", "a1", "hold1", "trig1", 2),
            cab("kr4", "chc1", "a1", "plk1", "strum", 2),
            cab("kr5", "chc1", "b1", "hold1", "trig2", 5),
            cab("kr6", "chc1", "b1", "env1", "retrig", 5),
            cab("kr6b", "env1", "env", "fm1", "gate", 3),
            cab("kr7", "hold1", "out1", "quant1", "in1", 1),
            cab("kr8", "hold1", "out2", "quant1", "in2", 1),
            cab("kr9", "quant1", "out1", "plk1", "pitch", 1),
            cab("kr10", "quant1", "out2", "fm1", "pitch", 1),
            cab("kr11", "maths1", "ch4", "plk1", "brightCv", 3),
            cab("kr12", "maths1", "ch4", "fm1", "idxCv", 3),
            cab("kr13", "maths1", "orMax", "grn1", "posCv", 6),
            cab("kr14", "plk1", "outL", "mix1", "in1", 0),
            cab("kr15", "plk1", "outR", "mix1", "in2", 5),
            cab("kr16", "fm1", "out", "mix1", "in3", 7),
            cab("kr17", "mix1", "outL", "grn1", "inL", 0),
            cab("kr18", "mix1", "outR", "grn1", "inR", 5),
            cab("kr19", "grn1", "outL", "rvb2", "inL", 0),
            cab("kr20", "grn1", "outR", "rvb2", "inR", 5),
            cab("kr21", "rvb2", "outL", "out1", "inL", 0),
            cab("kr22", "rvb2", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Buchla Krell",
                moduleParams = mapOf(
                    "maths1" to mapOf("rise1" to 0.08f, "fall1" to 0.24f),
                    "grn1" to mapOf("size" to 0.075f, "pitch" to 12f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Crystalline Swarm",
                moduleParams = mapOf(
                    "maths1" to mapOf("rise1" to 0.03f, "fall1" to 0.12f),
                    "grn1" to mapOf("size" to 0.035f, "density" to 0.96f, "pitch" to 19f, "mix" to 0.62f),
                    "rvb2" to mapOf("shimmer" to 0.60f, "mix" to 0.58f)
                )
            )
        )
    )

    // 29. Musique Concrète / Industrial Noise — Shortwave RADIO, formant SPEECH, water/brown NOISE, metallic clangs & TAPE/GRAIN
    private fun musiqueConcrete() = RackPatch(
        id = "factory_musique_concrete",
        name = "Musique Concrète / Noise",
        description = "Avant-garde sound-collage combining procedural Shortwave RADIO beacons, formant SPEECH fragments, filtered NOISE, metallic clangs, granular scatter, bitcrush & TAPE.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 94f, "div1" to 4f)),
            mod("euc1", ModuleType.EUCLID, 0, 1, mapOf("s1" to 13f, "f1" to 3f, "r1" to 0f, "s2" to 11f, "f2" to 4f, "r2" to 2f)),
            mod("rad1", ModuleType.RADIO, 0, 2, mapOf("station" to 5f, "play" to 1f, "noise" to 0.22f, "gain" to 0.36f)),
            mod(
                "spch1", ModuleType.SPEECH, 0, 3,
                mapOf("mode" to 2f, "freq" to 0.85f, "speed" to 0.82f, "formant" to 1.12f),
                customData = mapOf("words" to "SIGNAL|STATIC|CONCRETE|MACHINE|ECHO|GHOST|VOLTAGE|NOISE")
            ),
            mod("perc1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 6f, "tune" to -4f, "decay" to 0.42f, "tone" to 0.68f, "snap" to 0.86f, "level" to 0.66f)),
            mod("noi1", ModuleType.NOISE, 1, 0, mapOf("brownLvl" to 0.80f, "waterLvl" to 0.52f)),
            mod("lfo1", ModuleType.LFO, 1, 1, mapOf("rate" to 0.28f, "depth" to 1.8f)),
            mod("vcf1", ModuleType.VCF, 1, 2, mapOf("cutoff" to 260f, "res" to 0.55f, "cvAmt" to 0.72f, "drive" to 2.1f)),
            mod("grn1", ModuleType.FX_GRAIN, 1, 3, mapOf("size" to 0.16f, "density" to 0.74f, "pitch" to -7f, "spread" to 0.88f, "mix" to 0.42f)),
            mod("bit1", ModuleType.FX_BIT, 1, 4, mapOf("bits" to 7f, "downsample" to 3f, "mix" to 0.26f)),
            mod("rvb1", ModuleType.FX_RVB1, 1, 5, mapOf("size" to 0.88f, "damp" to 0.35f, "width" to 0.92f, "mix" to 0.40f)),
            mod("mix1", ModuleType.MIX_HEX, 2, 0, mapOf("l1" to 0.62f, "p1" to -0.8f, "l2" to 0.62f, "p2" to 0.8f, "l3" to 0.88f, "l4" to 0.66f, "l5" to 0.68f, "p5" to 0.35f)),
            mod("tape1", ModuleType.TAPE, 2, 1, mapOf("speed" to 0.75f, "dub" to 1f, "loop" to 1f, "gain" to 1.0f)),
            mod("out1", ModuleType.OUT, 2, 2, mapOf("gainDb" to -2.0f))
        ),
        cables = listOf(
            cab("mc1", "clk1", "clk1", "euc1", "clk", 4),
            cab("mc2", "euc1", "out1", "spch1", "trig", 2),
            cab("mc3", "euc1", "out2", "perc1", "trig", 5),
            cab("mc4", "lfo1", "sh", "spch1", "frqCv", 6),
            cab("mc5", "lfo1", "sin", "rad1", "tuneCv", 3),
            cab("mc6", "noi1", "water", "vcf1", "in", 0),
            cab("mc7", "noi1", "brown", "vcf1", "in", 1),
            cab("mc8", "lfo1", "tri", "vcf1", "cutCv", 3),
            cab("mc9", "rad1", "outL", "mix1", "in1", 0),
            cab("mc10", "rad1", "outR", "mix1", "in2", 5),
            cab("mc11", "spch1", "out", "mix1", "in3", 7),
            cab("mc12", "vcf1", "lp", "mix1", "in4", 1),
            cab("mc13", "perc1", "out", "mix1", "in5", 6),
            cab("mc14", "mix1", "outL", "grn1", "inL", 0),
            cab("mc15", "mix1", "outR", "grn1", "inR", 5),
            cab("mc16", "grn1", "outL", "bit1", "inL", 0),
            cab("mc17", "grn1", "outR", "bit1", "inR", 5),
            cab("mc18", "bit1", "outL", "rvb1", "inL", 0),
            cab("mc19", "bit1", "outR", "rvb1", "inR", 5),
            cab("mc20", "rvb1", "outL", "tape1", "inL", 0),
            cab("mc21", "rvb1", "outR", "tape1", "inR", 5),
            cab("mc22", "tape1", "outL", "out1", "inL", 0),
            cab("mc23", "tape1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Shortwave Concrete",
                moduleParams = mapOf(
                    "bit1" to mapOf("bits" to 7f, "downsample" to 3f, "mix" to 0.26f),
                    "rad1" to mapOf("station" to 5f, "noise" to 0.28f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Broken Machine",
                moduleParams = mapOf(
                    "bit1" to mapOf("bits" to 4f, "downsample" to 12f, "mix" to 0.62f),
                    "rad1" to mapOf("station" to 7f, "noise" to 0.55f),
                    "grn1" to mapOf("pitch" to -14f, "mix" to 0.68f)
                )
            )
        )
    )

    // 30. Afrobeat / Tribal Poly-Rhythm (114 BPM) — 4-ch EUCLID polyrhythms, talking drum & polymetric modal marimba
    private fun afrobeatTribal() = RackPatch(
        id = "factory_afrobeat_tribal",
        name = "Afrobeat / Tribal (114 BPM)",
        description = "114 BPM interlocking 4-channel Euclidean polyrhythms, pitch-modulated talking toms, agogo bells & 12-step polymetric modal kalimba/marimba.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 114f, "swing" to 0.16f, "div1" to 6f)),
            mod("euc1", ModuleType.EUCLID, 0, 1, mapOf("s1" to 16f, "f1" to 5f, "r1" to 0f, "s2" to 12f, "f2" to 5f, "r2" to 1f, "s3" to 16f, "f3" to 9f, "r3" to 0f, "s4" to 16f, "f4" to 7f, "r4" to 2f)),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -1f, "decay" to 0.26f, "tone" to 0.44f, "snap" to 0.68f, "level" to 0.96f)),
            mod("tom1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 5f, "tune" to 2f, "decay" to 0.20f, "tone" to 0.56f, "snap" to 0.72f, "level" to 0.80f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to 2f, "decay" to 0.045f, "tone" to 0.78f, "snap" to 0.80f, "level" to 0.46f)),
            mod("bell1", ModuleType.DRUM_VOICE, 0, 5, mapOf("model" to 6f, "tune" to 7f, "decay" to 0.11f, "tone" to 0.65f, "snap" to 0.62f, "level" to 0.44f)),
            mod("lfo1", ModuleType.LFO, 1, 0, mapOf("rate" to 2.2f, "depth" to 0.26f)),
            mod("roll1", ModuleType.SEQ_ROLL, 1, 1, mapOf("length" to 12f, "octave" to 4f, "gateLen" to 0.52f), customData = mapOf("steps" to "0,2,5,7,10,7,5,2,0,7,5,3,0,2,5,7")),
            mod("plk1", ModuleType.PLUCK, 1, 2, mapOf("engine" to 0f, "structure" to 0.36f, "brightness" to 0.68f, "damping" to 0.44f, "gain" to 0.56f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 3, mapOf("timeL" to 175f, "timeR" to 263f, "feedback" to 0.42f, "pingPong" to 0.85f, "mix" to 0.30f)),
            mod("rvb1", ModuleType.FX_RVB1, 1, 4, mapOf("size" to 0.62f, "damp" to 0.45f, "width" to 0.82f, "mix" to 0.24f)),
            mod("mix1", ModuleType.MIX_HEX, 2, 0, mapOf("l1" to 0.98f, "l2" to 0.84f, "p2" to -0.35f, "l3" to 0.46f, "p3" to 0.4f, "l4" to 0.50f, "p4" to 0.6f, "l5" to 0.54f, "p5" to -1f, "l6" to 0.54f, "p6" to 1f)),
            mod("out1", ModuleType.OUT, 2, 1, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("af1", "clk1", "clk1", "euc1", "clk", 4),
            cab("af2", "clk1", "clk1", "roll1", "clk", 4),
            cab("af3", "euc1", "out1", "kick1", "trig", 2),
            cab("af4", "euc1", "out2", "tom1", "trig", 5),
            cab("af5", "lfo1", "sh", "tom1", "pitchCv", 6),
            cab("af6", "euc1", "out3", "hat1", "trig", 4),
            cab("af7", "euc1", "out4", "bell1", "trig", 7),
            cab("af8", "roll1", "cv", "plk1", "pitch", 1),
            cab("af9", "roll1", "gate", "plk1", "strum", 2),
            cab("af10", "plk1", "outL", "dly1", "inL", 0),
            cab("af11", "plk1", "outR", "dly1", "inR", 5),
            cab("af12", "dly1", "outL", "rvb1", "inL", 0),
            cab("af13", "dly1", "outR", "rvb1", "inR", 5),
            cab("af14", "kick1", "out", "mix1", "in1", 6),
            cab("af15", "tom1", "out", "mix1", "in2", 5),
            cab("af16", "hat1", "out", "mix1", "in3", 2),
            cab("af17", "bell1", "out", "mix1", "in4", 7),
            cab("af18", "rvb1", "outL", "mix1", "in5", 0),
            cab("af19", "rvb1", "outR", "mix1", "in6", 5),
            cab("af20", "mix1", "outL", "out1", "inL", 0),
            cab("af21", "mix1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Lagos Polyrhythm",
                moduleParams = mapOf(
                    "euc1" to mapOf("f2" to 5f, "f4" to 7f),
                    "dly1" to mapOf("feedback" to 0.42f, "mix" to 0.30f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Tribal Hypnosis",
                moduleParams = mapOf(
                    "euc1" to mapOf("f2" to 7f, "f4" to 9f),
                    "lfo1" to mapOf("depth" to 0.55f),
                    "dly1" to mapOf("feedback" to 0.62f, "mix" to 0.48f)
                )
            )
        )
    )

    // 31. Goa Trance / Acid Trance (142 BPM) — Rolling bass + Phrygian quantized ACID WT:VCO screaming lead
    private fun goaTrance() = RackPatch(
        id = "factory_goa_trance",
        name = "Goa Trance (142 BPM)",
        description = "142 BPM classic 90s Goa Trance: tight kick, rolling Phrygian bassline & quantized Phrygian ACID WT:VCO lead sweeping through resonant filter, dotted delay & shimmer.",
        rowCount = 4,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 142f, "div1" to 6f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.18f),
                customData = mapOf(
                    "r0" to "1000100010001000",
                    "r1" to "0010001000100010"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -1f, "decay" to 0.21f, "tone" to 0.48f, "snap" to 0.78f, "level" to 1.0f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 3f, "tune" to 2f, "decay" to 0.055f, "tone" to 0.80f, "snap" to 0.82f, "level" to 0.40f)),
            mod("lfo1", ModuleType.LFO, 0, 4, mapOf("rate" to 0.32f, "depth" to 2.2f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 1, 0,
                mapOf("octave" to 2f, "slideTime" to 0.03f, "gateLen" to 0.68f),
                customData = mapOf(
                    "notes" to "0,0,0,0,0,0,0,0,1,1,1,1,0,0,3,1",
                    "oct" to "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0",
                    "gates" to "0111011101110111",
                    "accents" to "0010001000100010",
                    "slides" to "0000000000000000"
                )
            ),
            mod("vco1", ModuleType.VCO, 1, 1, mapOf("coarse" to 0f, "fmAmt" to 0.0f)),
            mod("env1", ModuleType.ENV, 1, 2, mapOf("att" to 0.003f, "dec" to 0.10f, "sus" to 0.10f, "rel" to 0.05f)),
            mod("vcf1", ModuleType.VCF, 1, 3, mapOf("cutoff" to 250f, "res" to 0.22f, "cvAmt" to 0.70f, "drive" to 1.3f)),
            mod("vca1", ModuleType.VCA, 1, 4, mapOf("lvl1" to 0.74f, "curve" to 0.28f)),
            mod("roll1", ModuleType.SEQ_ROLL, 2, 0, mapOf("octave" to 4f, "gateLen" to 0.62f), customData = mapOf("steps" to "0,1,3,7,8,7,3,1,0,7,8,12,10,8,7,3")),
            mod("quant1", ModuleType.QUANT, 2, 1, mapOf("scale" to 4f, "root" to 0f, "octave" to 0f)),
            mod("wt1", ModuleType.WT_VCO, 2, 2, mapOf("bank" to 2f, "pos" to 0.40f, "coarse" to 0f, "fold" to 0.30f, "subLvl" to 0.15f)),
            mod("env2", ModuleType.ENV, 2, 3, mapOf("att" to 0.003f, "dec" to 0.16f, "sus" to 0.14f, "rel" to 0.08f)),
            mod("vcf2", ModuleType.VCF, 2, 4, mapOf("cutoff" to 760f, "res" to 0.64f, "cvAmt" to 0.78f, "drive" to 2.4f)),
            mod("vca2", ModuleType.VCA, 3, 0, mapOf("lvl1" to 0.78f, "curve" to 0.35f)),
            mod("dly1", ModuleType.FX_DLY1, 3, 1, mapOf("timeL" to 158f, "timeR" to 317f, "feedback" to 0.56f, "pingPong" to 0.90f, "mix" to 0.44f)),
            mod("rvb2", ModuleType.FX_RVB2, 3, 2, mapOf("decay" to 0.84f, "shimmer" to 0.34f, "mix" to 0.30f)),
            mod("mix1", ModuleType.MIX_HEX, 3, 3, mapOf("l1" to 0.96f, "l2" to 0.46f, "l3" to 0.82f, "l5" to 0.78f, "p5" to -1f, "l6" to 0.78f, "p6" to 1f)),
            mod("out1", ModuleType.OUT, 3, 4, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("gt1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("gt2", "clk1", "clk1", "seq1", "clk", 4),
            cab("gt3", "clk1", "clk1", "roll1", "clk", 4),
            cab("gt4", "dseq1", "t1", "kick1", "trig", 2),
            cab("gt5", "dseq1", "t2", "hat1", "trig", 4),
            cab("gt6", "seq1", "cv", "vco1", "pitch", 1),
            cab("gt7", "seq1", "gate", "env1", "gate", 2),
            cab("gt8", "vco1", "saw", "vcf1", "in", 0),
            cab("gt9", "env1", "env", "vcf1", "cutCv", 3),
            cab("gt10", "vcf1", "lp", "vca1", "in1", 0),
            cab("gt11", "env1", "env", "vca1", "cv1", 3),
            cab("gt12", "roll1", "cv", "quant1", "in1", 1),
            cab("gt13", "quant1", "out1", "wt1", "pitch", 1),
            cab("gt14", "roll1", "gate", "env2", "gate", 2),
            cab("gt15", "lfo1", "sin", "wt1", "posCv", 6),
            cab("gt16", "wt1", "out", "vcf2", "in", 0),
            cab("gt17", "env2", "env", "vcf2", "cutCv", 3),
            cab("gt18", "lfo1", "tri", "vcf2", "cutCv", 6),
            cab("gt19", "vcf2", "lp", "vca2", "in1", 0),
            cab("gt20", "env2", "env", "vca2", "cv1", 3),
            cab("gt21", "vca2", "out1", "dly1", "inL", 0),
            cab("gt22", "vca2", "out1", "dly1", "inR", 5),
            cab("gt23", "dly1", "outL", "rvb2", "inL", 0),
            cab("gt24", "dly1", "outR", "rvb2", "inR", 5),
            cab("gt25", "kick1", "out", "mix1", "in1", 6),
            cab("gt26", "hat1", "out", "mix1", "in2", 2),
            cab("gt27", "vca1", "out1", "mix1", "in3", 1),
            cab("gt28", "rvb2", "outL", "mix1", "in5", 0),
            cab("gt29", "rvb2", "outR", "mix1", "in6", 5),
            cab("gt30", "mix1", "outL", "out1", "inL", 0),
            cab("gt31", "mix1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Astral Goa",
                moduleParams = mapOf(
                    "wt1" to mapOf("fold" to 0.30f),
                    "vcf2" to mapOf("cutoff" to 760f, "res" to 0.64f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Squelch Acid Peak",
                moduleParams = mapOf(
                    "wt1" to mapOf("pos" to 0.72f, "fold" to 0.64f),
                    "vcf2" to mapOf("cutoff" to 1950f, "res" to 0.80f, "drive" to 3.4f),
                    "rvb2" to mapOf("shimmer" to 0.56f, "mix" to 0.44f)
                )
            )
        )
    )

    // 32. UK Drill / Grime (142 BPM) — Syncopated drill snare & 3-3-2 hats, sliding octave 808 sub & eerie dark bell
    private fun ukDrill() = RackPatch(
        id = "factory_uk_drill",
        name = "UK Drill / Grime (142 BPM)",
        description = "142 BPM London drill syncopated counter-snares, 3-3-2 stuttering hi-hats, saturated octave-sliding 808 sub bass & eerie cold modal bells.",
        rowCount = 3,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 142f, "div1" to 6f, "div2" to 4f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.20f),
                customData = mapOf(
                    "r0" to "1000000000100000",
                    "r1" to "0000001000000010",
                    "r2" to "1001001010010011"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -1f, "decay" to 0.24f, "tone" to 0.56f, "snap" to 0.88f, "level" to 0.98f)),
            mod("snare1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "tune" to 3f, "decay" to 0.14f, "tone" to 0.76f, "snap" to 0.95f, "level" to 0.86f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "tune" to 3f, "decay" to 0.045f, "tone" to 0.84f, "snap" to 0.86f, "level" to 0.42f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 1, 0,
                mapOf("octave" to 2f, "slideTime" to 0.11f, "gateLen" to 0.88f),
                customData = mapOf(
                    "notes" to "0,0,0,0,0,0,0,12,0,0,0,3,2,0,12,7",
                    "oct" to "0,0,0,0,0,0,0,1,0,0,0,0,0,0,1,0",
                    "gates" to "1110001111011011",
                    "accents" to "1000000110000010",
                    "slides" to "0000000110001011"
                )
            ),
            mod("vco1", ModuleType.VCO, 1, 1, mapOf("coarse" to -5f, "fmAmt" to 0.0f)),
            mod("env1", ModuleType.ENV, 1, 2, mapOf("att" to 0.004f, "dec" to 0.34f, "sus" to 0.72f, "rel" to 0.16f)),
            mod("vca1", ModuleType.VCA, 1, 3, mapOf("lvl1" to 0.86f, "curve" to 0.2f)),
            mod("dst1", ModuleType.FX_DIST, 1, 4, mapOf("mode" to 0f, "drive" to 2.6f, "tone" to 1500f, "mix" to 0.42f)),
            mod("roll1", ModuleType.SEQ_ROLL, 2, 0, mapOf("octave" to 4f, "gateLen" to 0.65f), customData = mapOf("steps" to "0,3,7,6,0,3,7,8,0,3,7,6,3,2,0,-1")),
            mod("plk1", ModuleType.PLUCK, 2, 1, mapOf("engine" to 0f, "structure" to 0.62f, "brightness" to 0.56f, "damping" to 0.60f, "position" to 0.18f, "gain" to 0.48f)),
            mod("rvb2", ModuleType.FX_RVB2, 2, 2, mapOf("decay" to 0.84f, "shimmer" to 0.20f, "damp" to 4200f, "mix" to 0.48f)),
            mod("mix1", ModuleType.MIX_HEX, 2, 3, mapOf("l1" to 0.96f, "l2" to 0.86f, "l3" to 0.46f, "l4" to 0.92f, "l5" to 0.52f, "p5" to -1f, "l6" to 0.52f, "p6" to 1f)),
            mod("out1", ModuleType.OUT, 2, 4, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("ud1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("ud2", "clk1", "clk1", "seq1", "clk", 4),
            cab("ud3", "clk1", "clk2", "roll1", "clk", 4),
            cab("ud4", "dseq1", "t1", "kick1", "trig", 2),
            cab("ud5", "dseq1", "t2", "snare1", "trig", 5),
            cab("ud6", "dseq1", "t3", "hat1", "trig", 4),
            cab("ud7", "seq1", "cv", "vco1", "pitch", 1),
            cab("ud8", "seq1", "gate", "env1", "gate", 2),
            cab("ud9", "vco1", "sin", "vca1", "in1", 0),
            cab("ud10", "vco1", "tri", "vca1", "in1", 1),
            cab("ud11", "env1", "env", "vca1", "cv1", 3),
            cab("ud12", "vca1", "out1", "dst1", "inL", 0),
            cab("ud13", "roll1", "cv", "plk1", "pitch", 1),
            cab("ud14", "roll1", "gate", "plk1", "strum", 2),
            cab("ud15", "plk1", "outL", "rvb2", "inL", 0),
            cab("ud16", "plk1", "outR", "rvb2", "inR", 5),
            cab("ud17", "kick1", "out", "mix1", "in1", 6),
            cab("ud18", "snare1", "out", "mix1", "in2", 5),
            cab("ud19", "hat1", "out", "mix1", "in3", 2),
            cab("ud20", "dst1", "outL", "mix1", "in4", 0),
            cab("ud21", "rvb2", "outL", "mix1", "in5", 0),
            cab("ud22", "rvb2", "outR", "mix1", "in6", 5),
            cab("ud23", "mix1", "outL", "out1", "inL", 0),
            cab("ud24", "mix1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "South London Slide",
                moduleParams = mapOf(
                    "seq1" to mapOf("slideTime" to 0.11f),
                    "dst1" to mapOf("drive" to 2.6f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Grime Aggression",
                moduleParams = mapOf(
                    "seq1" to mapOf("slideTime" to 0.06f),
                    "dst1" to mapOf("drive" to 5.6f, "tone" to 2600f, "mix" to 0.65f),
                    "plk1" to mapOf("brightness" to 0.80f)
                )
            )
        )
    )

    // 33. Disco / Nu-Disco / French House (122 BPM) — Funky octave bass + LFO filter-swept phased & sidechain-pumped chords
    private fun frenchHouse() = RackPatch(
        id = "factory_french_house",
        name = "French House / Nu-Disco (122 BPM)",
        description = "122 BPM groovy four-on-the-floor kick, bright clap & offbeat open hats, funky octave-slap bassline & LFO filter-swept phased chord loop pumped by kick sidechain EQ:COMP.",
        rowCount = 4,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 122f, "swing" to 0.12f, "div1" to 6f, "div2" to 2f)),
            mod(
                "dseq1", ModuleType.SEQ_DRUM, 0, 1,
                mapOf("length" to 16f, "gateLen" to 0.22f),
                customData = mapOf(
                    "r0" to "1000100010001000",
                    "r1" to "0000100000001000",
                    "r2" to "0010001000100010"
                )
            ),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "tune" to -1f, "decay" to 0.26f, "tone" to 0.50f, "snap" to 0.74f, "level" to 1.0f)),
            mod("clap1", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 2f, "tune" to 1f, "decay" to 0.17f, "tone" to 0.72f, "snap" to 0.84f, "level" to 0.74f)),
            mod("hat1", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 4f, "tune" to 1f, "decay" to 0.12f, "tone" to 0.78f, "snap" to 0.78f, "level" to 0.36f)),
            mod(
                "seq1", ModuleType.SEQ_TECH, 1, 0,
                mapOf("octave" to 2f, "slideTime" to 0.03f, "gateLen" to 0.62f),
                customData = mapOf(
                    "notes" to "0,0,0,10,0,0,3,5,0,0,0,10,7,5,3,5",
                    "oct" to "0,0,1,0,0,1,0,0,0,0,1,0,0,0,0,0",
                    "gates" to "1011011010111010",
                    "accents" to "1010010010101000",
                    "slides" to "0000000000000000"
                )
            ),
            mod("vco1", ModuleType.VCO, 1, 1, mapOf("coarse" to 0f, "fmAmt" to 0.0f)),
            mod("env1", ModuleType.ENV, 1, 2, mapOf("att" to 0.003f, "dec" to 0.14f, "sus" to 0.20f, "rel" to 0.06f)),
            mod("vcf1", ModuleType.VCF, 1, 3, mapOf("cutoff" to 340f, "res" to 0.36f, "cvAmt" to 0.72f, "drive" to 1.45f)),
            mod("vca1", ModuleType.VCA, 1, 4, mapOf("lvl1" to 0.80f, "curve" to 0.28f)),
            mod("lfo1", ModuleType.LFO, 1, 5, mapOf("rate" to 0.14f, "depth" to 2.2f)),
            mod("chd1", ModuleType.SEQ_CHORD, 2, 0, mapOf("length" to 4f, "octave" to 3f, "gateLen" to 0.86f), customData = mapOf("roots" to "0,5,7,10", "types" to "3,3,3,0")),
            mod("saw1", ModuleType.SUPERSAW, 2, 1, mapOf("waves" to 7f, "detune" to 0.38f, "att" to 0.01f, "dec" to 0.45f, "sus" to 0.56f, "rel" to 0.35f, "gain" to 0.62f)),
            mod("pad1", ModuleType.PAD, 2, 2, mapOf("preset" to 7f, "tune" to 0f, "morph" to 0.56f, "spread" to 0.80f, "level" to 0.48f)),
            mod("vcf2", ModuleType.VCF, 2, 3, mapOf("cutoff" to 820f, "res" to 0.50f, "cvAmt" to 0.72f, "drive" to 1.55f)),
            mod("phs1", ModuleType.FX_PHASE, 2, 4, mapOf("rate" to 0.48f, "depth" to 0.82f, "center" to 920f, "feedback" to 0.58f, "mix" to 0.74f)),
            mod("eqc1", ModuleType.EQ_COMP, 3, 0, mapOf("lowDb" to -2.5f, "hMidDb" to 2.0f, "highDb" to 2.5f, "threshDb" to -16f, "ratio" to 5.5f, "attack" to 0.003f, "release" to 0.14f, "makeupDb" to 5.5f)),
            mod("mix1", ModuleType.MIX_HEX, 3, 1, mapOf("l1" to 0.88f, "l2" to 0.74f, "l3" to 0.44f, "l4" to 0.74f, "l5" to 1.12f, "p5" to -1f, "l6" to 1.12f, "p6" to 1f)),
            mod("out1", ModuleType.OUT, 3, 2, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("fh1", "clk1", "clk1", "dseq1", "clk", 4),
            cab("fh2", "clk1", "clk1", "seq1", "clk", 4),
            cab("fh3", "clk1", "clk2", "chd1", "clk", 4),
            cab("fh4", "dseq1", "t1", "kick1", "trig", 2),
            cab("fh5", "dseq1", "t2", "clap1", "trig", 5),
            cab("fh6", "dseq1", "t3", "hat1", "trig", 4),
            cab("fh7", "seq1", "cv", "vco1", "pitch", 1),
            cab("fh8", "seq1", "gate", "env1", "gate", 2),
            cab("fh9", "vco1", "saw", "vcf1", "in", 0),
            cab("fh10", "env1", "env", "vcf1", "cutCv", 3),
            cab("fh11", "vcf1", "lp", "vca1", "in1", 0),
            cab("fh12", "env1", "env", "vca1", "cv1", 3),
            cab("fh13", "chd1", "cv1", "saw1", "cv", 1),
            cab("fh14", "chd1", "gate", "saw1", "gate", 2),
            cab("fh15", "chd1", "cv2", "pad1", "cv", 1),
            cab("fh16", "saw1", "outL", "vcf2", "in", 0),
            cab("fh17", "pad1", "out", "vcf2", "in", 1),
            cab("fh18", "lfo1", "sin", "vcf2", "cutCv", 3),
            cab("fh19", "vcf2", "lp", "phs1", "inL", 0),
            cab("fh20", "vcf2", "lp", "phs1", "inR", 5),
            cab("fh21", "phs1", "outL", "eqc1", "inL", 0),
            cab("fh22", "phs1", "outR", "eqc1", "inR", 5),
            cab("fh23", "kick1", "out", "eqc1", "scIn", 2),
            cab("fh24", "kick1", "out", "mix1", "in1", 6),
            cab("fh25", "clap1", "out", "mix1", "in2", 5),
            cab("fh26", "hat1", "out", "mix1", "in3", 2),
            cab("fh27", "vca1", "out1", "mix1", "in4", 1),
            cab("fh28", "eqc1", "outL", "mix1", "in5", 0),
            cab("fh29", "eqc1", "outR", "mix1", "in6", 5),
            cab("fh30", "mix1", "outL", "out1", "inL", 0),
            cab("fh31", "mix1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "French Filter Pump",
                moduleParams = mapOf(
                    "vcf2" to mapOf("cutoff" to 820f, "res" to 0.50f),
                    "phs1" to mapOf("mix" to 0.74f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Filter Breakdown",
                moduleParams = mapOf(
                    "vcf2" to mapOf("cutoff" to 320f, "res" to 0.68f),
                    "phs1" to mapOf("depth" to 0.85f, "mix" to 0.72f)
                )
            )
        )
    )
}
