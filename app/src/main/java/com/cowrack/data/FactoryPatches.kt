package com.cowrack.data

import com.cowrack.model.ModuleInstance
import com.cowrack.model.ModuleType
import com.cowrack.model.PatchCable
import com.cowrack.model.RackPatch
import com.cowrack.model.RackSnapshot

object FactoryPatches {

    val ALL: List<RackPatch> by lazy {
        listOf(
            acidWestCoastGroove(),
            polyPluckWavetableStudio(),
            supersawShimmerPad(),
            euclideanTechnoKit(),
            aquariumAmbientDream(),
            sp0256CyberVocals(),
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

    // 1. Acid West-Coast Groove (Default startup rack — immediately rhythmic & playable!)
    private fun acidWestCoastGroove() = RackPatch(
        id = "factory_acid_groove",
        name = "Acid West-Coast Groove",
        description = "CLOCK -> 303 SEQ:TECH -> PolyBLEP VCO + ZDF VCF -> ENV/VCA -> Ping-Pong Delay + Hall Reverb + Scope. Includes A/B Morph Scenes!",
        rowCount = 2,
        modules = listOf(
            mod("midi1", ModuleType.MIDI, 0, 0),
            mod("clk1", ModuleType.CLOCK, 0, 1, mapOf("bpm" to 126f, "div1" to 5f, "div2" to 3f)), // x3 / x1
            mod("seq1", ModuleType.SEQ_TECH, 0, 2, mapOf("octave" to 2f, "slideTime" to 0.08f)),
            mod("vco1", ModuleType.VCO, 0, 3, mapOf("coarse" to -12f, "fmAmt" to 0.25f)),
            mod("env1", ModuleType.ENV, 0, 4, mapOf("att" to 0.004f, "dec" to 0.28f, "sus" to 0.2f, "rel" to 0.18f)),
            mod("vcf1", ModuleType.VCF, 1, 0, mapOf("cutoff" to 620f, "res" to 0.62f, "cvAmt" to 0.78f, "drive" to 1.8f)),
            mod("vca1", ModuleType.VCA, 1, 1, mapOf("lvl1" to 0.9f, "curve" to 0.75f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 2, mapOf("timeL" to 238f, "timeR" to 357f, "feedback" to 0.42f, "mix" to 0.32f)),
            mod("rvb1", ModuleType.FX_RVB1, 1, 3, mapOf("size" to 0.68f, "mix" to 0.25f)),
            mod("scope1", ModuleType.SCOPE, 1, 4, mapOf("timebase" to 2f)),
            mod("out1", ModuleType.OUT, 1, 5, mapOf("gainDb" to 0f))
        ),
        cables = listOf(
            cab("c1", "clk1", "clk1", "seq1", "clk", 4),
            cab("c2", "seq1", "cv", "vco1", "pitch", 1),
            cab("c3", "midi1", "cv", "vco1", "pitch", 1),
            cab("c4", "seq1", "gate", "env1", "gate", 2),
            cab("c5", "midi1", "gate", "env1", "gate", 2),
            cab("c6", "vco1", "saw", "vcf1", "in", 0),
            cab("c7", "env1", "env", "vcf1", "cutCv", 3),
            cab("c8", "seq1", "accent", "vcf1", "resCv", 6),
            cab("c9", "vcf1", "lp", "vca1", "in1", 0),
            cab("c10", "env1", "env", "vca1", "cv1", 3),
            cab("c11", "vca1", "out1", "dly1", "inL", 0),
            cab("c12", "vca1", "out1", "dly1", "inR", 5),
            cab("c13", "dly1", "outL", "rvb1", "inL", 0),
            cab("c14", "dly1", "outR", "rvb1", "inR", 5),
            cab("c15", "rvb1", "outL", "scope1", "ch1", 0),
            cab("c16", "env1", "env", "scope1", "ch2", 1),
            cab("c17", "scope1", "thru1", "out1", "inL", 0),
            cab("c18", "rvb1", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Tight Acid",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 520f, "res" to 0.58f, "drive" to 1.6f),
                    "env1" to mapOf("dec" to 0.22f, "sus" to 0.14f),
                    "dly1" to mapOf("feedback" to 0.34f, "mix" to 0.24f),
                    "rvb1" to mapOf("size" to 0.55f, "mix" to 0.18f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Scream + Space",
                moduleParams = mapOf(
                    "vcf1" to mapOf("cutoff" to 2650f, "res" to 0.86f, "drive" to 4.2f),
                    "env1" to mapOf("dec" to 0.58f, "sus" to 0.45f),
                    "dly1" to mapOf("feedback" to 0.72f, "mix" to 0.48f),
                    "rvb1" to mapOf("size" to 0.88f, "mix" to 0.46f)
                )
            )
        )
    )

    // 2. Supersaw Shimmer Pad
    private fun supersawShimmerPad() = RackPatch(
        id = "factory_supersaw_shimmer",
        name = "Supersaw Shimmer Pad",
        description = "4-octave keyboard & BLE MIDI driving 7-wave detuned SUPERSAW through modulated VCF and Shimmer FDN Reverb + FFT Waterfall.",
        rowCount = 2,
        modules = listOf(
            mod("midi1", ModuleType.MIDI, 0, 0),
            mod("kbd1", ModuleType.KEYBD_2, 0, 1, mapOf("octave" to 3f)),
            mod("lfo1", ModuleType.LFO, 0, 2, mapOf("rate" to 0.25f, "depth" to 2.2f)),
            mod("saw1", ModuleType.SUPERSAW, 0, 3, mapOf("waves" to 7f, "detune" to 0.55f, "att" to 0.22f, "rel" to 1.4f)),
            mod("vcf1", ModuleType.VCF, 1, 0, mapOf("cutoff" to 1850f, "res" to 0.28f, "cvAmt" to 0.45f)),
            mod("rvb2", ModuleType.FX_RVB2, 1, 1, mapOf("decay" to 0.89f, "shimmer" to 0.45f, "mix" to 0.48f)),
            mod("spec1", ModuleType.SPECTRUM, 1, 2, mapOf("mode" to 0f, "gain" to 1.6f)),
            mod("out1", ModuleType.OUT, 1, 3)
        ),
        cables = listOf(
            cab("s1", "kbd1", "cv", "saw1", "cv", 1),
            cab("s2", "midi1", "cv", "saw1", "cv", 1),
            cab("s3", "kbd1", "gate", "saw1", "gate", 2),
            cab("s4", "midi1", "gate", "saw1", "gate", 2),
            cab("s5", "saw1", "outL", "vcf1", "in", 0),
            cab("s6", "lfo1", "sin", "vcf1", "cutCv", 3),
            cab("s7", "vcf1", "lp", "rvb2", "inL", 0),
            cab("s8", "saw1", "outR", "rvb2", "inR", 5),
            cab("s9", "rvb2", "outL", "spec1", "inL", 0),
            cab("s10", "rvb2", "outR", "spec1", "inR", 5),
            cab("s11", "spec1", "outL", "out1", "inL", 0),
            cab("s12", "spec1", "outR", "out1", "inR", 5)
        )
    )

    // 3. Euclidean Techno Kit (Showcases CowRack exclusives!)
    private fun euclideanTechnoKit() = RackPatch(
        id = "factory_euclid_techno",
        name = "Euclidean Techno Kit",
        description = "CowRack EUCLID 4-ch polyrhythm driving 3 Analog DRUM:VOICE engines + Turing SEQ:RAND quantized into FM:OP bass.",
        rowCount = 2,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 132f, "div1" to 6f)), // x4 16ths
            mod("euc1", ModuleType.EUCLID, 0, 1, mapOf("s1" to 16f, "f1" to 4f, "s2" to 16f, "f2" to 5f, "s3" to 12f, "f3" to 7f, "s4" to 16f, "f4" to 6f)),
            mod("kick", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "decay" to 0.36f, "punch" to 0.8f)),
            mod("snare", ModuleType.DRUM_VOICE, 0, 3, mapOf("model" to 1f, "decay" to 0.22f, "tone" to 0.65f)),
            mod("hat", ModuleType.DRUM_VOICE, 0, 4, mapOf("model" to 3f, "decay" to 0.08f, "tone" to 0.72f)),
            mod("rand1", ModuleType.SEQ_RAND, 1, 0, mapOf("lock" to 0.78f, "range" to 1.2f)),
            mod("quant1", ModuleType.QUANT, 1, 1, mapOf("scale" to 8f, "octave" to -1f)),
            mod("fm1", ModuleType.FM_OP, 1, 2, mapOf("ratio" to 2f, "index" to 2.6f, "decay" to 0.28f)),
            mod("mix1", ModuleType.MIX_HEX, 1, 3, mapOf("l1" to 1.05f, "l2" to 0.7f, "l3" to 0.55f, "l4" to 0.8f, "p3" to -0.35f, "p4" to 0.3f)),
            mod("dist1", ModuleType.FX_DIST, 1, 4, mapOf("mode" to 0f, "drive" to 2.1f, "mix" to 0.45f)),
            mod("out1", ModuleType.OUT, 1, 5)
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
            cab("e13", "mix1", "outL", "dist1", "inL", 0),
            cab("e14", "mix1", "outR", "dist1", "inR", 5),
            cab("e15", "dist1", "outL", "out1", "inL", 0),
            cab("e16", "dist1", "outR", "out1", "inR", 5)
        )
    )

    // 4. Aquarium Ambient Dream
    private fun aquariumAmbientDream() = RackPatch(
        id = "factory_aquarium_dream",
        name = "Aquarium Ambient Dream",
        description = "Generative swimming fish in SEQ:FISH quantized through Scale Quantizer into Vintage PAD, Flowing Water Noise, Granular Cloud, Shimmer & Vinyl.",
        rowCount = 2,
        modules = listOf(
            mod("fish1", ModuleType.SEQ_FISH, 0, 0, mapOf("fishCount" to 7f, "speed" to 0.85f, "octave" to 4f)),
            mod("quant1", ModuleType.QUANT, 0, 1, mapOf("scale" to 7f)), // Major Pentatonic
            mod("pad1", ModuleType.PAD, 0, 2, mapOf("preset" to 1f, "morph" to 0.52f)),
            mod("noise1", ModuleType.NOISE, 0, 3, mapOf("waterLvl" to 0.35f)),
            mod("grain1", ModuleType.FX_GRAIN, 1, 0, mapOf("size" to 0.18f, "pitch" to 12f, "mix" to 0.55f)),
            mod("rvb2", ModuleType.FX_RVB2, 1, 1, mapOf("decay" to 0.91f, "shimmer" to 0.48f, "mix" to 0.52f)),
            mod("vinyl1", ModuleType.FX_VINYL, 1, 2, mapOf("crackle" to 0.25f, "wow" to 0.22f, "wear" to 0.2f)),
            mod("mix1", ModuleType.MIX_4, 1, 3, mapOf("l1" to 0.85f, "l2" to 0.85f, "l3" to 0.28f)),
            mod("out1", ModuleType.OUT, 1, 4)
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

    // 5. SP0256 Cyber Vocals
    private fun sp0256CyberVocals() = RackPatch(
        id = "factory_sp0256_cyber",
        name = "SP0256 Cyber Vocals",
        description = "CLOCK + Binary Divider speaking sequential words from SP0256 SPEECH synth through Bitcrusher, 6-Stage Phaser, and Ping-Pong Delay.",
        rowCount = 2,
        modules = listOf(
            mod("clk1", ModuleType.CLOCK, 0, 0, mapOf("bpm" to 112f, "div1" to 4f)),
            mod("bin1", ModuleType.BINARY, 0, 1),
            mod("sp1", ModuleType.SPEECH, 0, 2, mapOf("mode" to 1f, "freq" to 0.92f), customData = mapOf("words" to "COW|RACK|MODULAR|SYNTH|ANDROID|BLE|MIDI")),
            mod("bit1", ModuleType.FX_BIT, 1, 0, mapOf("bits" to 6f, "downsample" to 3f, "mix" to 0.5f)),
            mod("phs1", ModuleType.FX_PHASE, 1, 1, mapOf("rate" to 0.6f, "feedback" to 0.55f, "mix" to 0.6f)),
            mod("dly1", ModuleType.FX_DLY1, 1, 2, mapOf("timeL" to 268f, "timeR" to 402f, "feedback" to 0.45f, "mix" to 0.4f)),
            mod("scope1", ModuleType.SCOPE, 1, 3),
            mod("out1", ModuleType.OUT, 1, 4)
        ),
        cables = listOf(
            cab("v1", "clk1", "clk1", "bin1", "clk", 4),
            cab("v2", "bin1", "b1", "sp1", "trig", 2),
            cab("v3", "sp1", "out", "bit1", "inL", 0),
            cab("v4", "sp1", "out", "bit1", "inR", 5),
            cab("v5", "bit1", "outL", "phs1", "inL", 0),
            cab("v6", "bit1", "outR", "phs1", "inR", 5),
            cab("v7", "phs1", "outL", "dly1", "inL", 0),
            cab("v8", "phs1", "outR", "dly1", "inR", 5),
            cab("v9", "dly1", "outL", "scope1", "ch1", 0),
            cab("v10", "dly1", "outR", "scope1", "ch2", 5),
            cab("v11", "scope1", "thru1", "out1", "inL", 0),
            cab("v12", "scope1", "thru2", "out1", "inR", 5)
        )
    )

    // 6. 4-Voice Poly MIDI Synth
    private fun polyMidiSynth() = RackPatch(
        id = "factory_poly_midi",
        name = "4-Voice Poly BLE MIDI Synth",
        description = "Connect any BLE or USB MIDI keyboard! MIDI:POLY allocates 4 voices across oscillators and chord voices into Stereo Mixer + Hall Reverb.",
        rowCount = 2,
        modules = listOf(
            mod("poly1", ModuleType.MIDI_POLY, 0, 0, mapOf("mode" to 0f)),
            mod("fm1", ModuleType.FM_OP, 0, 1, mapOf("ratio" to 2f, "index" to 1.8f, "decay" to 0.9f)),
            mod("fm2", ModuleType.FM_OP, 0, 2, mapOf("ratio" to 2f, "index" to 1.8f, "decay" to 0.9f)),
            mod("fm3", ModuleType.FM_OP, 0, 3, mapOf("ratio" to 2f, "index" to 1.8f, "decay" to 0.9f)),
            mod("fm4", ModuleType.FM_OP, 1, 0, mapOf("ratio" to 2f, "index" to 1.8f, "decay" to 0.9f)),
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

    // 7. Clean Studio Skiff
    private fun cleanStudioSkiff() = RackPatch(
        id = "factory_clean_skiff",
        name = "Clean Studio Skiff",
        description = "Minimal blank Eurorack case preloaded with MIDI I/O, Master Clock, and Master Out — start patching from scratch.",
        rowCount = 2,
        modules = listOf(
            mod("midi1", ModuleType.MIDI, 0, 0),
            mod("clk1", ModuleType.CLOCK, 0, 1),
            mod("note1", ModuleType.LABEL, 1, 0, customData = mapOf("title" to "BLANK SKIFF", "body" to "Tap + MODULE to add oscillators, sequencers, FX, and meters. Drag from any jack to patch.")),
            mod("out1", ModuleType.OUT, 1, 1)
        ),
        cables = emptyList()
    )

    // 8. 8-Voice Poly Pluck & Wavetable Studio (v2.0 Showcase)
    private fun polyPluckWavetableStudio() = RackPatch(
        id = "factory_poly_pluck_wt",
        name = "8-Voice Poly Pluck & Wavetable Studio",
        description = "8-voice MIDI:POLY cables driving Physical Karplus PLUCK + Morphing WT:VCO + MATHS Slope Modulator -> ZDF VCF -> EQ:COMP sidechained to Kick + Shimmer.",
        rowCount = 2,
        modules = listOf(
            mod("poly1", ModuleType.MIDI_POLY, 0, 0, mapOf("mode" to 0f, "voices" to 8f)),
            mod("clk1", ModuleType.CLOCK, 0, 1, mapOf("bpm" to 118f, "div1" to 4f)),
            mod("kick1", ModuleType.DRUM_VOICE, 0, 2, mapOf("model" to 0f, "decay" to 0.32f, "punch" to 0.78f)),
            mod("maths1", ModuleType.MATHS, 0, 3, mapOf("rise1" to 0.25f, "fall1" to 0.48f, "curve1" to 0.5f, "cycle1" to 1f)),
            mod("pluck1", ModuleType.PLUCK, 0, 4, mapOf("engine" to 0f, "structure" to 0.35f, "brightness" to 0.62f, "damping" to 0.52f)),
            mod("wt1", ModuleType.WT_VCO, 0, 5, mapOf("bank" to 2f, "pos" to 0.32f, "fold" to 0.24f, "subLvl" to 0.3f)),
            mod("env1", ModuleType.ENV, 1, 0, mapOf("att" to 0.01f, "dec" to 0.45f, "sus" to 0.55f, "rel" to 0.75f)),
            mod("vcf1", ModuleType.VCF, 1, 1, mapOf("cutoff" to 1900f, "res" to 0.35f, "cvAmt" to 0.52f)),
            mod("vca1", ModuleType.VCA, 1, 2, mapOf("lvl1" to 0.85f, "curve" to 0.65f)),
            mod("mix1", ModuleType.MIX_4, 1, 3, mapOf("l1" to 0.72f, "l2" to 0.75f, "l3" to 0.88f, "p1" to -0.18f, "p2" to 0.18f)),
            mod("eq1", ModuleType.EQ_COMP, 1, 4, mapOf("lowDb" to 1.8f, "hMidDb" to 1.2f, "highDb" to 2.5f, "threshDb" to -16f, "ratio" to 4f)),
            mod("rvb2", ModuleType.FX_RVB2, 1, 5, mapOf("decay" to 0.84f, "shimmer" to 0.36f, "mix" to 0.34f)),
            mod("out1", ModuleType.OUT, 1, 6, mapOf("gainDb" to -1.5f))
        ),
        cables = listOf(
            cab("pw1", "poly1", "polyCv", "pluck1", "pitch", 1),
            cab("pw2", "poly1", "polyGate", "pluck1", "strum", 2),
            cab("pw3", "poly1", "polyCv", "wt1", "pitch", 1),
            cab("pw4", "poly1", "polyGate", "env1", "gate", 2),
            cab("pw5", "maths1", "ch1", "wt1", "posCv", 3),
            cab("pw6", "wt1", "out", "vcf1", "in", 0),
            cab("pw7", "env1", "env", "vcf1", "cutCv", 3),
            cab("pw8", "vcf1", "lp", "vca1", "in1", 0),
            cab("pw9", "env1", "env", "vca1", "cv1", 3),
            cab("pw10", "clk1", "clk1", "kick1", "trig", 4),
            cab("pw11", "pluck1", "outL", "mix1", "in1", 0),
            cab("pw12", "vca1", "out1", "mix1", "in2", 5),
            cab("pw13", "kick1", "out", "mix1", "in3", 6),
            cab("pw14", "kick1", "out", "eq1", "scIn", 6),
            cab("pw15", "mix1", "outL", "eq1", "inL", 0),
            cab("pw16", "mix1", "outR", "eq1", "inR", 5),
            cab("pw17", "eq1", "outL", "rvb2", "inL", 0),
            cab("pw18", "eq1", "outR", "rvb2", "inR", 5),
            cab("pw19", "rvb2", "outL", "out1", "inL", 0),
            cab("pw20", "rvb2", "outR", "out1", "inR", 5)
        ),
        snapshots = listOf(
            RackSnapshot(
                slotIndex = 0,
                name = "Warm Pluck",
                moduleParams = mapOf(
                    "pluck1" to mapOf("structure" to 0.30f, "brightness" to 0.52f, "damping" to 0.45f),
                    "wt1" to mapOf("pos" to 0.22f, "fold" to 0.15f),
                    "vcf1" to mapOf("cutoff" to 1450f, "res" to 0.32f),
                    "rvb2" to mapOf("decay" to 0.78f, "shimmer" to 0.20f, "mix" to 0.25f)
                )
            ),
            RackSnapshot(
                slotIndex = 1,
                name = "Crystal Shimmer",
                moduleParams = mapOf(
                    "pluck1" to mapOf("structure" to 0.74f, "brightness" to 0.90f, "damping" to 0.72f),
                    "wt1" to mapOf("pos" to 0.84f, "fold" to 0.65f),
                    "vcf1" to mapOf("cutoff" to 6200f, "res" to 0.56f),
                    "rvb2" to mapOf("decay" to 0.93f, "shimmer" to 0.62f, "mix" to 0.54f)
                )
            )
        )
    )
}
