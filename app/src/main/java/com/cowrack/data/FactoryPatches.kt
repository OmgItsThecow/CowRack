package com.cowrack.data

import com.cowrack.model.ModuleInstance
import com.cowrack.model.ModuleType
import com.cowrack.model.PatchCable
import com.cowrack.model.RackPatch
import com.cowrack.model.RackSnapshot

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

    // 1. Warehouse 303 Acid + Kick (Default startup rack — punchy, rhythmic & musical!)
    private fun warehouseAcidKick() = RackPatch(
        id = "factory_acid_groove",
        name = "Warehouse 303 Acid + Kick",
        description = "4-on-the-floor analog kick + squelchy 303 SEQ:TECH bassline through ZDF resonant VCF, overdrive, ping-pong delay & hall reverb. Includes A/B Morph!",
        rowCount = 2,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 130f, "div1" to 6f, "div2" to 4f)),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 1, mapOf("model" to 0f, "decay" to 0.34f, "punch" to 0.82f)),
            mod("seq1", ModuleType.SEQ_TECH, 0, 2, mapOf("octave" to 2f, "slideTime" to 0.07f)),
            mod("vco1", ModuleType.VCO, 0, 3, mapOf("coarse" to -12f, "fmAmt" to 0.18f)),
            mod("env1", ModuleType.ENV, 0, 4, mapOf("att" to 0.003f, "dec" to 0.24f, "sus" to 0.12f, "rel" to 0.14f)),
            mod("vcf1", ModuleType.VCF, 1, 0, mapOf("cutoff" to 480f, "res" to 0.68f, "cvAmt" to 0.82f, "drive" to 2.2f)),
            mod("vca1", ModuleType.VCA, 1, 1, mapOf("lvl1" to 0.88f, "curve" to 0.78f)),
            mod("mix1", ModuleType.MIX_4, 1, 2, mapOf("l1" to 0.86f, "l2" to 0.92f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 3, mapOf("timeL" to 231f, "timeR" to 346f, "feedback" to 0.38f, "mix" to 0.28f)),
            mod("rvb1", ModuleType.FX_RVB1, 1, 4, mapOf("size" to 0.62f, "mix" to 0.20f)),
            mod("out1", ModuleType.OUT, 1, 5, mapOf("gainDb" to -1.0f))
        ),
        cables = listOf(
            cab("c1", "clk1", "clk1", "seq1", "clk", 4),
            cab("c2", "clk1", "clk2", "kick1", "trig", 2),
            cab("c3", "seq1", "cv", "vco1", "pitch", 1),
            cab("c4", "seq1", "gate", "env1", "gate", 2),
            cab("c5", "vco1", "saw", "vcf1", "in", 0),
            cab("c6", "env1", "env", "vcf1", "cutCv", 3),
            cab("c7", "seq1", "accent", "vcf1", "resCv", 6),
            cab("c8", "vcf1", "lp", "vca1", "in1", 0),
            cab("c9", "env1", "env", "vca1", "cv1", 3),
            cab("c10", "vca1", "out1", "dly1", "inL", 0),
            cab("c11", "vca1", "out1", "dly1", "inR", 5),
            cab("c12", "dly1", "outL", "mix1", "in1", 0),
            cab("c13", "dly1", "outR", "mix1", "in2", 5),
            cab("c14", "kick1", "out", "mix1", "in3", 6),
            cab("c15", "mix1", "outL", "rvb1", "inL", 0),
            cab("c16", "mix1", "outR", "rvb1", "inR", 5),
            cab("c17", "rvb1", "outL", "out1", "inL", 0),
            cab("c18", "rvb1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Tight Acid",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 460f, "res" to 0.64f, "drive" to 1.8f),
                    "env1" to mapOf("dec" to 0.20f, "sus" to 0.10f),
                    "dly1" to mapOf("feedback" to 0.32f, "mix" to 0.22f),
                    "rvb1" to mapOf("size" to 0.52f, "mix" to 0.16f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Scream + Space",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 2450f, "res" to 0.88f, "drive" to 4.4f),
                    "env1" to mapOf("dec" to 0.54f, "sus" to 0.42f),
                    "dly1" to mapOf("feedback" to 0.68f, "mix" to 0.44f),
                    "rvb1" to mapOf("size" to 0.88f, "mix" to 0.42f)
                )
            )
        )
    )

    // 2. Berlin School Hypnosis
    private fun berlinSchoolHypnosis() = RackPatch(
        id = "factory_berlin_school",
        name = "Berlin School Hypnosis",
        description = "Classic analog 16th-note arpeggio locked to Minor Pentatonic + LFO-swept ZDF ladder filter, stereo ping-pong delay & shimmer space.",
        rowCount = 2,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 116f, "div1" to 6f)),
            mod("rand1", ModuleType.SEQ_RAND, 0, 1, mapOf("lock" to 0.92f, "range" to 1.5f)),
            mod("quant1", ModuleType.QUANT, 0, 2, mapOf("scale" to 8f, "octave" to 0f)),
            mod("lfo1", ModuleType.LFO, 0, 3, mapOf("rate" to 0.18f, "depth" to 1.8f)),
            mod("vco1", ModuleType.VCO, 0, 4, mapOf("coarse" to 0f, "fmAmt" to 0.15f)),
            mod("env1", ModuleType.ENV, 1, 0, mapOf("att" to 0.006f, "dec" to 0.28f, "sus" to 0.18f, "rel" to 0.22f)),
            mod("vcf1", ModuleType.VCF, 1, 1, mapOf("cutoff" to 950f, "res" to 0.46f, "cvAmt" to 0.65f, "drive" to 1.3f)),
            mod("vca1", ModuleType.VCA, 1, 2, mapOf("lvl1" to 0.85f, "curve" to 0.7f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 3, mapOf("timeL" to 258f, "timeR" to 388f, "feedback" to 0.56f, "mix" to 0.42f)),
            mod("rvb2", ModuleType.FX_RVB2, 1, 4, mapOf("decay" to 0.86f, "shimmer" to 0.38f, "mix" to 0.36f)),
            mod("out1", ModuleType.OUT, 1, 5, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("b1", "clk1", "clk1", "rand1", "clk", 4),
            cab("b2", "rand1", "cv", "quant1", "in1", 1),
            cab("b3", "quant1", "out1", "vco1", "pitch", 1),
            cab("b4", "clk1", "clk1", "env1", "gate", 2),
            cab("b5", "vco1", "saw", "vcf1", "in", 0),
            cab("b6", "env1", "env", "vcf1", "cutCv", 3),
            cab("b7", "lfo1", "sin", "vcf1", "cutCv", 4),
            cab("b8", "vcf1", "lp", "vca1", "in1", 0),
            cab("b9", "env1", "env", "vca1", "cv1", 3),
            cab("b10", "vca1", "out1", "dly1", "inL", 0),
            cab("b11", "vca1", "out1", "dly1", "inR", 5),
            cab("b12", "dly1", "outL", "rvb2", "inL", 0),
            cab("b13", "dly1", "outR", "rvb2", "inR", 5),
            cab("b14", "rvb2", "outL", "out1", "inL", 0),
            cab("b15", "rvb2", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Warm Pulse",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 820f, "res" to 0.42f),
                    "dly1" to mapOf("feedback" to 0.48f, "mix" to 0.34f),
                    "rvb2" to mapOf("shimmer" to 0.25f, "mix" to 0.28f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Cosmic Peak",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 3400f, "res" to 0.68f),
                    "dly1" to mapOf("feedback" to 0.72f, "mix" to 0.52f),
                    "rvb2" to mapOf("shimmer" to 0.62f, "mix" to 0.52f)
                )
            )
        )
    )

    // 3. Dub Techno Chord Stabs
    private fun dubTechnoChordStabs() = RackPatch(
        id = "factory_dub_techno",
        name = "Dub Techno Chord Stabs",
        description = "Deep 4-voice SEQ:CHORD stabs through warm ZDF filter, dotted-8th ping-pong echo, vinyl wow/crackle, shimmer reverb & sub kick.",
        rowCount = 2,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 122f, "div1" to 4f, "div2" to 2f)),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 1, mapOf("model" to 0f, "decay" to 0.38f, "punch" to 0.74f)),
            mod("chd1", ModuleType.SEQ_CHORD, 0, 2),
            mod("fm1", ModuleType.FM_OP, 0, 3, mapOf("ratio" to 1f, "index" to 1.2f, "decay" to 0.24f)),
            mod("fm2", ModuleType.FM_OP, 0, 4, mapOf("ratio" to 1f, "index" to 1.2f, "decay" to 0.24f)),
            mod("fm3", ModuleType.FM_OP, 1, 0, mapOf("ratio" to 1f, "index" to 1.2f, "decay" to 0.24f)),
            mod("mix1", ModuleType.MIX_4, 1, 1, mapOf("l1" to 0.55f, "l2" to 0.55f, "l3" to 0.55f, "l4" to 0.92f, "p1" to -0.35f, "p3" to 0.35f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 2, mapOf("timeL" to 369f, "timeR" to 246f, "feedback" to 0.62f, "mix" to 0.46f)),
            mod("rvb2", ModuleType.FX_RVB2, 1, 3, mapOf("decay" to 0.88f, "shimmer" to 0.30f, "mix" to 0.42f)),
            mod("vinyl1", ModuleType.FX_VINYL, 1, 4, mapOf("crackle" to 0.22f, "wow" to 0.18f, "wear" to 0.24f)),
            mod("out1", ModuleType.OUT, 1, 5, mapOf("gainDb" to -1.0f))
        ),
        cables = listOf(
            cab("d1", "clk1", "clk1", "kick1", "trig", 2),
            cab("d2", "clk1", "clk2", "chd1", "clk", 4),
            cab("d3", "chd1", "cv1", "fm1", "pitch", 1),
            cab("d4", "chd1", "gate", "fm1", "gate", 2),
            cab("d5", "chd1", "cv2", "fm2", "pitch", 1),
            cab("d6", "chd1", "gate", "fm2", "gate", 2),
            cab("d7", "chd1", "cv3", "fm3", "pitch", 1),
            cab("d8", "chd1", "gate", "fm3", "gate", 2),
            cab("d9", "fm1", "out", "mix1", "in1", 0),
            cab("d10", "fm2", "out", "mix1", "in2", 0),
            cab("d11", "fm3", "out", "mix1", "in3", 0),
            cab("d12", "mix1", "outL", "dly1", "inL", 0),
            cab("d13", "mix1", "outR", "dly1", "inR", 5),
            cab("d14", "dly1", "outL", "rvb2", "inL", 0),
            cab("d15", "dly1", "outR", "rvb2", "inR", 5),
            cab("d16", "kick1", "out", "vinyl1", "inL", 6),
            cab("d17", "rvb2", "outL", "vinyl1", "inL", 0),
            cab("d18", "rvb2", "outR", "vinyl1", "inR", 5),
            cab("d19", "vinyl1", "outL", "out1", "inL", 0),
            cab("d20", "vinyl1", "outR", "out1", "inR", 5)
        )
    )

    // 4. Polyrhythmic Euclidean Techno
    private fun euclideanTechnoKit() = RackPatch(
        id = "factory_euclid_techno",
        name = "Euclidean Techno Kit",
        description = "CowRack EUCLID 4-ch polyrhythm driving Kick, Snare & Hi-Hat + quantized minor FM bassline sidechained through EQ:COMP.",
        rowCount = 2,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 132f, "div1" to 6f)),
            mod("euc1", ModuleType.EUCLID, 0, 1, mapOf("s1" to 16f, "f1" to 4f, "s2" to 16f, "f2" to 5f, "s3" to 12f, "f3" to 7f, "s4" to 16f, "f4" to 6f)),
            mod("kick", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "decay" to 0.36f, "punch" to 0.84f)),
            mod("snare", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "decay" to 0.20f, "tone" to 0.65f)),
            mod("hat", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "decay" to 0.08f, "tone" to 0.72f)),
            mod("rand1", ModuleType.SEQ_RAND, 1, 0, mapOf("lock" to 0.82f, "range" to 1.2f)),
            mod("quant1", ModuleType.QUANT, 1, 1, mapOf("scale" to 8f, "octave" to -1f)),
            mod("fm1", ModuleType.FM_OP, 1, 2, mapOf("ratio" to 2f, "index" to 2.4f, "decay" to 0.26f)),
            mod("mix1", ModuleType.MIX_HEX, 1, 3, mapOf("l1" to 1.05f, "l2" to 0.68f, "l3" to 0.52f, "l4" to 0.82f, "p3" to -0.35f, "p4" to 0.3f)),
            mod("eq1", ModuleType.EQ_COMP, 1, 4, mapOf("lowDb" to 2.0f, "highDb" to 1.8f, "threshDb" to -14f, "ratio" to 4f)),
            mod("out1", ModuleType.OUT, 1, 5, mapOf("gainDb" to -1.0f))
        ),
        cables = listOf(
            cab("e1", "clk1", "clk1", "euc1", "clk", 4),
            cab("e2", "euc1", "out1", "kick", "trig", 2),
            cab("e3", "euc1", "out2", "snare", "trig", 2),
            cab("e4", "euc1", "out3", "hat", "trig", 2),
            cab("e5", "clk1", "clk1", "rand1", "clk", 4),
            cab("e6", "rand1", "cv", "quant1", "in1", 1),
            cab("e7", "quant1", "out1", "fm1", "pitch", 1),
            cab("e8", "euc1", "out4", "fm1", "gate", 2),
            cab("e9", "kick", "out", "mix1", "in1", 0),
            cab("e10", "snare", "out", "mix1", "in2", 0),
            cab("e11", "hat", "out", "mix1", "in3", 0),
            cab("e12", "fm1", "out", "mix1", "in4", 0),
            cab("e13", "kick", "out", "eq1", "scIn", 6),
            cab("e14", "mix1", "outL", "eq1", "inL", 0),
            cab("e15", "mix1", "outR", "eq1", "inR", 5),
            cab("e16", "eq1", "outL", "out1", "inL", 0),
            cab("e17", "eq1", "outR", "out1", "inR", 5)
        )
    )

    // 5. West-Coast Buchla Plucks
    private fun westCoastBuchlaPlucks() = RackPatch(
        id = "factory_poly_pluck_wt",
        name = "West-Coast Buchla Plucks",
        description = "Self-playing Pentatonic Karplus PLUCK + Morphing WT:VCO wavefolder modulated by MATHS cycling slopes into Granular Cloud & Shimmer.",
        rowCount = 2,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 114f, "div1" to 6f)),
            mod("rand1", ModuleType.SEQ_RAND, 0, 1, mapOf("lock" to 0.78f, "range" to 2.0f)),
            mod("quant1", ModuleType.QUANT, 0, 2, mapOf("scale" to 7f, "octave" to 0f)),
            mod("maths1", ModuleType.MATHS, 0, 3, mapOf("rise1" to 0.22f, "fall1" to 0.55f, "curve1" to 0.5f, "cycle1" to 1f)),
            mod("pluck1", ModuleType.PLUCK, 0, 4, mapOf("engine" to 0f, "structure" to 0.34f, "brightness" to 0.66f, "damping" to 0.50f)),
            mod("wt1", ModuleType.WT_VCO, 1, 0, mapOf("bank" to 2f, "pos" to 0.30f, "fold" to 0.26f, "subLvl" to 0.25f)),
            mod("mix1", ModuleType.MIX_4, 1, 1, mapOf("l1" to 0.85f, "l2" to 0.42f, "p1" to -0.15f, "p2" to 0.15f)),
            mod("grain1", ModuleType.FX_GRAIN, 1, 2, mapOf("size" to 0.16f, "pitch" to 12f, "mix" to 0.36f)),
            mod("rvb2", ModuleType.FX_RVB2, 1, 3, mapOf("decay" to 0.86f, "shimmer" to 0.42f, "mix" to 0.40f)),
            mod("out1", ModuleType.OUT, 1, 4, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("w1", "clk1", "clk1", "rand1", "clk", 4),
            cab("w2", "rand1", "cv", "quant1", "in1", 1),
            cab("w3", "quant1", "out1", "pluck1", "pitch", 1),
            cab("w4", "clk1", "clk1", "pluck1", "strum", 2),
            cab("w5", "quant1", "out1", "wt1", "pitch", 1),
            cab("w6", "maths1", "ch1", "wt1", "posCv", 3),
            cab("w7", "pluck1", "outL", "mix1", "in1", 0),
            cab("w8", "wt1", "out", "mix1", "in2", 5),
            cab("w9", "mix1", "outL", "grain1", "inL", 0),
            cab("w10", "mix1", "outR", "grain1", "inR", 5),
            cab("w11", "grain1", "outL", "rvb2", "inL", 0),
            cab("w12", "grain1", "outR", "rvb2", "inR", 5),
            cab("w13", "rvb2", "outL", "out1", "inL", 0),
            cab("w14", "rvb2", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Woody Pluck",
                moduleParams = mapOf(
                    "pluck1" to mapOf("structure" to 0.28f, "brightness" to 0.54f, "damping" to 0.44f),
                    "wt1" to mapOf("pos" to 0.20f, "fold" to 0.14f),
                    "rvb2" to mapOf("decay" to 0.78f, "shimmer" to 0.22f, "mix" to 0.28f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Crystal Shimmer",
                moduleParams = mapOf(
                    "pluck1" to mapOf("structure" to 0.74f, "brightness" to 0.90f, "damping" to 0.72f),
                    "wt1" to mapOf("pos" to 0.84f, "fold" to 0.65f),
                    "rvb2" to mapOf("decay" to 0.93f, "shimmer" to 0.62f, "mix" to 0.54f)
                )
            )
        )
    )

    // 6. Floating Ambient Shimmer
    private fun floatingAmbientShimmer() = RackPatch(
        id = "factory_aquarium_dream",
        name = "Floating Ambient Shimmer",
        description = "Generative swimming fish in SEQ:FISH quantized to Major Pentatonic into Vintage PAD, Flowing Water Noise, Granular Cloud & Shimmer Cathedral.",
        rowCount = 2,
        modules = listOf(
            mod("fish1", ModuleType.SEQ_FISH, 0, 0, mapOf("fishCount" to 6f, "speed" to 0.72f, "octave" to 4f)),
            mod("quant1", ModuleType.QUANT, 0, 1, mapOf("scale" to 7f)),
            mod("pad1", ModuleType.PAD, 0, 2, mapOf("preset" to 1f, "morph" to 0.52f)),
            mod("noise1", ModuleType.NOISE, 0, 3, mapOf("waterLvl" to 0.25f)),
            mod("grain1", ModuleType.FX_GRAIN, 1, 0, mapOf("size" to 0.22f, "pitch" to 12f, "mix" to 0.48f)),
            mod("rvb2", ModuleType.FX_RVB2, 1, 1, mapOf("decay" to 0.92f, "shimmer" to 0.52f, "mix" to 0.54f)),
            mod("vinyl1", ModuleType.FX_VINYL, 1, 2, mapOf("crackle" to 0.16f, "wow" to 0.20f, "wear" to 0.18f)),
            mod("mix1", ModuleType.MIX_4, 1, 3, mapOf("l1" to 0.82f, "l2" to 0.82f, "l3" to 0.22f)),
            mod("out1", ModuleType.OUT, 1, 4, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("a1", "fish1", "cv", "quant1", "in1", 1),
            cab("a2", "quant1", "out1", "pad1", "cv", 1),
            cab("a3", "fish1", "xCv", "pad1", "morph", 3),
            cab("a4", "pad1", "outL", "grain1", "inL", 0),
            cab("a5", "pad1", "outR", "grain1", "inR", 5),
            cab("a6", "grain1", "outL", "rvb2", "inL", 0),
            cab("a7", "grain1", "outR", "rvb2", "inR", 5),
            cab("a8", "rvb2", "outL", "mix1", "in1", 0),
            cab("a9", "rvb2", "outR", "mix1", "in2", 5),
            cab("a10", "noise1", "water", "mix1", "in3", 4),
            cab("a11", "mix1", "outL", "vinyl1", "inL", 0),
            cab("a12", "mix1", "outR", "vinyl1", "inR", 5),
            cab("a13", "vinyl1", "outL", "out1", "inL", 0),
            cab("a14", "vinyl1", "outR", "out1", "inR", 5)
        )
    )

    // 7. 4-Voice Poly BLE MIDI Studio
    private fun polyMidiSynth() = RackPatch(
        id = "factory_poly_midi",
        name = "4-Voice Poly BLE MIDI Studio",
        description = "Play with BLE/USB MIDI or the on-screen KEYS dock! MIDI:POLY allocates 4 FM voices into Stereo Mixer, Chorus/Delay & Hall Reverb.",
        rowCount = 2,
        modules = listOf(
            mod("poly1", ModuleType.MIDI_POLY, 0, 0, mapOf("mode" to 0f)),
            mod("fm1", ModuleType.FM_OP, 0, 1, mapOf("ratio" to 2f, "index" to 1.6f, "decay" to 0.85f)),
            mod("fm2", ModuleType.FM_OP, 0, 2, mapOf("ratio" to 2f, "index" to 1.6f, "decay" to 0.85f)),
            mod("fm3", ModuleType.FM_OP, 0, 3, mapOf("ratio" to 2f, "index" to 1.6f, "decay" to 0.85f)),
            mod("fm4", ModuleType.FM_OP, 1, 0, mapOf("ratio" to 2f, "index" to 1.6f, "decay" to 0.85f)),
            mod("mix1", ModuleType.MIX_4, 1, 1, mapOf("p1" to -0.45f, "p2" to 0.45f, "p3" to -0.2f, "p4" to 0.2f)),
            mod("rvb1", ModuleType.FX_RVB1, 1, 2, mapOf("size" to 0.78f, "mix" to 0.35f)),
            mod("out1", ModuleType.OUT, 1, 3)
        ),
        cables = listOf(
            cab("p1", "poly1", "cv1", "fm1", "pitch", 1),
            cab("p2", "poly1", "gate1", "fm1", "gate", 2),
            cab("p3", "poly1", "cv2", "fm2", "pitch", 1),
            cab("p4", "poly1", "gate2", "fm2", "gate", 2),
            cab("p5", "poly1", "cv3", "fm3", "pitch", 1),
            cab("p6", "poly1", "gate3", "fm3", "gate", 2),
            cab("p7", "poly1", "cv4", "fm4", "pitch", 1),
            cab("p8", "poly1", "gate4", "fm4", "gate", 2),
            cab("p9", "fm1", "out", "mix1", "in1", 0),
            cab("p10", "fm2", "out", "mix1", "in2", 0),
            cab("p11", "fm3", "out", "mix1", "in3", 0),
            cab("p12", "fm4", "out", "mix1", "in4", 0),
            cab("p13", "mix1", "outL", "rvb1", "inL", 0),
            cab("p14", "mix1", "outR", "rvb1", "inR", 5),
            cab("p15", "rvb1", "outL", "out1", "inL", 0),
            cab("p16", "rvb1", "outR", "out1", "inR", 5)
        )
    )

    // 8. Clean Studio Skiff
    private fun cleanStudioSkiff() = RackPatch(
        id = "factory_clean_skiff",
        name = "Clean Studio Skiff",
        description = "Minimal blank Eurorack case preloaded with MIDI I/O, Master Clock, and Master Out — start patching from scratch.",
        rowCount = 2,
        modules = listOf(
            mod("midi1", ModuleType.MIDI, 0, 0),
            mod("clk1", ModuleType.CLOCK, 0, 1),
            mod("note1", ModuleType.LABEL, 1, 0, customData = mapOf("title" to "BLANK SKIFF", "body" to "Tap + MODULE to add oscillators, sequencers, FX, and meters. Tap any jack to patch.")),
            mod("out1", ModuleType.OUT, 1, 1)
        ),
        cables = emptyList()
    )
    // 9. Psytrance Rolling Bass (138 BPM)
    private fun psytranceRollingBass() = RackPatch(
        id = "factory_psytrance_bass",
        name = "Psytrance Rolling Bass",
        description = "138 BPM tight psy kick + hypnotic rolling 16th-note saw bassline through snappy ZDF resonant VCF, stereo ping-pong delay & crisp room reverb. Includes A/B Morph!",
        rowCount = 2,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 138f, "div1" to 6f, "div2" to 4f)),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 1, mapOf("model" to 0f, "decay" to 0.24f, "punch" to 0.92f)),
            mod("seq1", ModuleType.SEQ_TECH, 0, 2, mapOf("octave" to 1f, "slideTime" to 0.02f)),
            mod("vco1", ModuleType.VCO, 0, 3, mapOf("coarse" to -24f, "fmAmt" to 0.06f)),
            mod("env1", ModuleType.ENV, 0, 4, mapOf("att" to 0.002f, "dec" to 0.14f, "sus" to 0.06f, "rel" to 0.08f)),
            mod("vcf1", ModuleType.VCF, 1, 0, mapOf("cutoff" to 620f, "res" to 0.42f, "cvAmt" to 0.88f, "drive" to 1.8f)),
            mod("vca1", ModuleType.VCA, 1, 1, mapOf("lvl1" to 0.92f, "curve" to 0.85f)),
            mod("mix1", ModuleType.MIX_4, 1, 2, mapOf("l1" to 0.90f, "l2" to 0.94f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 3, mapOf("timeL" to 163f, "timeR" to 326f, "feedback" to 0.36f, "mix" to 0.18f)),
            mod("rvb1", ModuleType.FX_RVB1, 1, 4, mapOf("size" to 0.45f, "mix" to 0.12f)),
            mod("out1", ModuleType.OUT, 1, 5, mapOf("gainDb" to -1.0f))
        ),
        cables = listOf(
            cab("ps1", "clk1", "clk1", "seq1", "clk", 4),
            cab("ps2", "clk1", "clk2", "kick1", "trig", 2),
            cab("ps3", "seq1", "cv", "vco1", "pitch", 1),
            cab("ps4", "seq1", "gate", "env1", "gate", 2),
            cab("ps5", "vco1", "saw", "vcf1", "in", 0),
            cab("ps6", "env1", "env", "vcf1", "cutCv", 3),
            cab("ps7", "vcf1", "lp", "vca1", "in1", 0),
            cab("ps8", "env1", "env", "vca1", "cv1", 3),
            cab("ps9", "vca1", "out1", "dly1", "inL", 0),
            cab("ps10", "vca1", "out1", "dly1", "inR", 5),
            cab("ps11", "dly1", "outL", "mix1", "in1", 0),
            cab("ps12", "dly1", "outR", "mix1", "in2", 5),
            cab("ps13", "kick1", "out", "mix1", "in3", 6),
            cab("ps14", "mix1", "outL", "rvb1", "inL", 0),
            cab("ps15", "mix1", "outR", "rvb1", "inR", 5),
            cab("ps16", "rvb1", "outL", "out1", "inL", 0),
            cab("ps17", "rvb1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Tight Gallop",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 520f, "res" to 0.36f, "drive" to 1.6f),
                    "env1" to mapOf("dec" to 0.13f, "sus" to 0.05f),
                    "dly1" to mapOf("feedback" to 0.30f, "mix" to 0.16f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Filter Open",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 2600f, "res" to 0.72f, "drive" to 3.4f),
                    "env1" to mapOf("dec" to 0.24f, "sus" to 0.20f),
                    "dly1" to mapOf("feedback" to 0.62f, "mix" to 0.36f)
                )
            )
        )
    )

    // 10. Dark Psy FM Lead (145 BPM)
    private fun darkPsyFmLead() = RackPatch(
        id = "factory_dark_psy_fm",
        name = "Dark Psy FM Lead",
        description = "145 BPM forest/dark psytrance with punchy kick, quantized FM squelch lead driven by locked random CV, resonant VCF & wide psychedelic delay.",
        rowCount = 2,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 145f, "div1" to 6f, "div2" to 4f)),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 1, mapOf("model" to 0f, "decay" to 0.20f, "punch" to 0.96f)),
            mod("rand1", ModuleType.SEQ_RAND, 0, 2, mapOf("lock" to 0.78f, "range" to 2.2f)),
            mod("quant1", ModuleType.QUANT, 0, 3, mapOf("scale" to 8f, "octave" to 1f)),
            mod("fm1", ModuleType.FM_OP, 0, 4, mapOf("ratio" to 3.0f, "index" to 2.8f, "decay" to 0.18f)),
            mod("lfo1", ModuleType.LFO, 1, 0, mapOf("rate" to 2.4f, "depth" to 1.6f)),
            mod("vcf1", ModuleType.VCF, 1, 1, mapOf("cutoff" to 1100f, "res" to 0.76f, "cvAmt" to 0.85f, "drive" to 3.0f)),
            mod("mix1", ModuleType.MIX_4, 1, 2, mapOf("l1" to 0.84f, "l2" to 0.92f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 3, mapOf("timeL" to 155f, "timeR" to 233f, "feedback" to 0.58f, "mix" to 0.42f)),
            mod("rvb1", ModuleType.FX_RVB1, 1, 4, mapOf("size" to 0.72f, "mix" to 0.28f)),
            mod("out1", ModuleType.OUT, 1, 5, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("dp1", "clk1", "clk1", "rand1", "clk", 4),
            cab("dp2", "clk1", "clk2", "kick1", "trig", 2),
            cab("dp3", "rand1", "cv", "quant1", "in1", 1),
            cab("dp4", "quant1", "out1", "fm1", "pitch", 1),
            cab("dp5", "clk1", "clk1", "fm1", "gate", 2),
            cab("dp6", "fm1", "out", "vcf1", "in", 0),
            cab("dp7", "lfo1", "sin", "vcf1", "cutCv", 3),
            cab("dp8", "vcf1", "bp", "dly1", "inL", 0),
            cab("dp9", "vcf1", "bp", "dly1", "inR", 5),
            cab("dp10", "dly1", "outL", "mix1", "in1", 0),
            cab("dp11", "dly1", "outR", "mix1", "in2", 5),
            cab("dp12", "kick1", "out", "mix1", "in3", 6),
            cab("dp13", "mix1", "outL", "rvb1", "inL", 0),
            cab("dp14", "mix1", "outR", "rvb1", "inR", 5),
            cab("dp15", "rvb1", "outL", "out1", "inL", 0),
            cab("dp16", "rvb1", "outR", "out1", "inR", 5)
        )
    )

    // 11. Industrial Warehouse Techno (135 BPM)
    private fun industrialWarehouseTechno() = RackPatch(
        id = "factory_industrial_techno",
        name = "Industrial Warehouse Techno",
        description = "135 BPM pounding distorted kick + aggressive acid-rumble saw bassline pushed hard through overdriven VCF, dark delay & cavernous warehouse reverb.",
        rowCount = 2,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 135f, "div1" to 6f, "div2" to 4f)),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 1, mapOf("model" to 0f, "decay" to 0.42f, "punch" to 0.95f)),
            mod("seq1", ModuleType.SEQ_TECH, 0, 2, mapOf("octave" to 1f, "slideTime" to 0.05f)),
            mod("vco1", ModuleType.VCO, 0, 3, mapOf("coarse" to -12f, "fmAmt" to 0.34f)),
            mod("env1", ModuleType.ENV, 0, 4, mapOf("att" to 0.004f, "dec" to 0.28f, "sus" to 0.18f, "rel" to 0.16f)),
            mod("vcf1", ModuleType.VCF, 1, 0, mapOf("cutoff" to 420f, "res" to 0.58f, "cvAmt" to 0.78f, "drive" to 4.2f)),
            mod("vca1", ModuleType.VCA, 1, 1, mapOf("lvl1" to 0.90f, "curve" to 0.70f)),
            mod("mix1", ModuleType.MIX_4, 1, 2, mapOf("l1" to 0.88f, "l2" to 0.95f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 3, mapOf("timeL" to 222f, "timeR" to 333f, "feedback" to 0.52f, "mix" to 0.34f)),
            mod("rvb1", ModuleType.FX_RVB1, 1, 4, mapOf("size" to 0.86f, "mix" to 0.36f)),
            mod("out1", ModuleType.OUT, 1, 5, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("it1", "clk1", "clk1", "seq1", "clk", 4),
            cab("it2", "clk1", "clk2", "kick1", "trig", 2),
            cab("it3", "seq1", "cv", "vco1", "pitch", 1),
            cab("it4", "seq1", "gate", "env1", "gate", 2),
            cab("it5", "vco1", "saw", "vcf1", "in", 0),
            cab("it6", "env1", "env", "vcf1", "cutCv", 3),
            cab("it7", "seq1", "accent", "vcf1", "resCv", 6),
            cab("it8", "vcf1", "lp", "vca1", "in1", 0),
            cab("it9", "env1", "env", "vca1", "cv1", 3),
            cab("it10", "vca1", "out1", "dly1", "inL", 0),
            cab("it11", "vca1", "out1", "dly1", "inR", 5),
            cab("it12", "dly1", "outL", "mix1", "in1", 0),
            cab("it13", "dly1", "outR", "mix1", "in2", 5),
            cab("it14", "kick1", "out", "mix1", "in3", 6),
            cab("it15", "mix1", "outL", "rvb1", "inL", 0),
            cab("it16", "mix1", "outR", "rvb1", "inR", 5),
            cab("it17", "rvb1", "outL", "out1", "inL", 0),
            cab("it18", "rvb1", "outR", "out1", "inR", 5)
        )
    )

    // 12. Hypnotic Minimal Techno (128 BPM)
    private fun hypnoticMinimalTechno() = RackPatch(
        id = "factory_minimal_techno",
        name = "Hypnotic Minimal Techno",
        description = "128 BPM stripped-back deep kick + hypnotic locked Minor Pentatonic FM pluck gently swept by a slow LFO into stereo delay & tight hall reverb.",
        rowCount = 2,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 128f, "div1" to 6f, "div2" to 4f)),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 1, mapOf("model" to 0f, "decay" to 0.30f, "punch" to 0.80f)),
            mod("rand1", ModuleType.SEQ_RAND, 0, 2, mapOf("lock" to 0.94f, "range" to 1.2f)),
            mod("quant1", ModuleType.QUANT, 0, 3, mapOf("scale" to 8f, "octave" to 0f)),
            mod("fm1", ModuleType.FM_OP, 0, 4, mapOf("ratio" to 2.0f, "index" to 1.1f, "decay" to 0.22f)),
            mod("lfo1", ModuleType.LFO, 1, 0, mapOf("rate" to 0.14f, "depth" to 1.4f)),
            mod("vcf1", ModuleType.VCF, 1, 1, mapOf("cutoff" to 680f, "res" to 0.44f, "cvAmt" to 0.65f, "drive" to 1.4f)),
            mod("mix1", ModuleType.MIX_4, 1, 2, mapOf("l1" to 0.82f, "l2" to 0.90f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 3, mapOf("timeL" to 234f, "timeR" to 351f, "feedback" to 0.48f, "mix" to 0.32f)),
            mod("rvb1", ModuleType.FX_RVB1, 1, 4, mapOf("size" to 0.66f, "mix" to 0.24f)),
            mod("out1", ModuleType.OUT, 1, 5, mapOf("gainDb" to -1.0f))
        ),
        cables = listOf(
            cab("mt1", "clk1", "clk1", "rand1", "clk", 4),
            cab("mt2", "clk1", "clk2", "kick1", "trig", 2),
            cab("mt3", "rand1", "cv", "quant1", "in1", 1),
            cab("mt4", "quant1", "out1", "fm1", "pitch", 1),
            cab("mt5", "clk1", "clk1", "fm1", "gate", 2),
            cab("mt6", "fm1", "out", "vcf1", "in", 0),
            cab("mt7", "lfo1", "sin", "vcf1", "cutCv", 3),
            cab("mt8", "vcf1", "lp", "dly1", "inL", 0),
            cab("mt9", "vcf1", "lp", "dly1", "inR", 5),
            cab("mt10", "dly1", "outL", "mix1", "in1", 0),
            cab("mt11", "dly1", "outR", "mix1", "in2", 5),
            cab("mt12", "kick1", "out", "mix1", "in3", 6),
            cab("mt13", "mix1", "outL", "rvb1", "inL", 0),
            cab("mt14", "mix1", "outR", "rvb1", "inR", 5),
            cab("mt15", "rvb1", "outL", "out1", "inL", 0),
            cab("mt16", "rvb1", "outR", "out1", "inR", 5)
        )
    )

    // 13. Melodic Peak-Time Techno (132 BPM)
    private fun melodicPeakTimeTechno() = RackPatch(
        id = "factory_melodic_techno",
        name = "Melodic Peak-Time Techno",
        description = "132 BPM big-room kick + soaring locked arpeggio through warm resonant ZDF filter, wide stereo delay & lush festival reverb.",
        rowCount = 2,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 132f, "div1" to 6f, "div2" to 4f)),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 1, mapOf("model" to 0f, "decay" to 0.32f, "punch" to 0.88f)),
            mod("rand1", ModuleType.SEQ_RAND, 0, 2, mapOf("lock" to 0.90f, "range" to 1.8f)),
            mod("quant1", ModuleType.QUANT, 0, 3, mapOf("scale" to 8f, "octave" to 0f)),
            mod("vco1", ModuleType.VCO, 0, 4, mapOf("coarse" to 0f, "fmAmt" to 0.14f)),
            mod("env1", ModuleType.ENV, 0, 5, mapOf("att" to 0.008f, "dec" to 0.34f, "sus" to 0.24f, "rel" to 0.26f)),
            mod("vcf1", ModuleType.VCF, 1, 0, mapOf("cutoff" to 920f, "res" to 0.48f, "cvAmt" to 0.72f, "drive" to 1.6f)),
            mod("vca1", ModuleType.VCA, 1, 1, mapOf("lvl1" to 0.84f, "curve" to 0.76f)),
            mod("mix1", ModuleType.MIX_4, 1, 2, mapOf("l1" to 0.84f, "l2" to 0.92f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 3, mapOf("timeL" to 227f, "timeR" to 341f, "feedback" to 0.46f, "mix" to 0.36f)),
            mod("rvb1", ModuleType.FX_RVB1, 1, 4, mapOf("size" to 0.82f, "mix" to 0.34f)),
            mod("out1", ModuleType.OUT, 1, 5, mapOf("gainDb" to -1.0f))
        ),
        cables = listOf(
            cab("pt1", "clk1", "clk1", "rand1", "clk", 4),
            cab("pt2", "clk1", "clk2", "kick1", "trig", 2),
            cab("pt3", "rand1", "cv", "quant1", "in1", 1),
            cab("pt4", "quant1", "out1", "vco1", "pitch", 1),
            cab("pt5", "clk1", "clk1", "env1", "gate", 2),
            cab("pt6", "vco1", "saw", "vcf1", "in", 0),
            cab("pt7", "env1", "env", "vcf1", "cutCv", 3),
            cab("pt8", "vcf1", "lp", "vca1", "in1", 0),
            cab("pt9", "env1", "env", "vca1", "cv1", 3),
            cab("pt10", "vca1", "out1", "dly1", "inL", 0),
            cab("pt11", "vca1", "out1", "dly1", "inR", 5),
            cab("pt12", "dly1", "outL", "mix1", "in1", 0),
            cab("pt13", "dly1", "outR", "mix1", "in2", 5),
            cab("pt14", "kick1", "out", "mix1", "in3", 6),
            cab("pt15", "mix1", "outL", "rvb1", "inL", 0),
            cab("pt16", "mix1", "outR", "rvb1", "inR", 5),
            cab("pt17", "rvb1", "outL", "out1", "inL", 0),
            cab("pt18", "rvb1", "outR", "out1", "inR", 5)
        )
    )
}
