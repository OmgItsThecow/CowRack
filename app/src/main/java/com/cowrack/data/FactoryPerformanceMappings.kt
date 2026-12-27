package com.cowrack.data

import com.cowrack.model.PerformanceControl
import com.cowrack.model.RackPatch

/**
 * Hand-curated Performance View macros for every factory preset.
 *
 * Line format: `module.param Label k|s Group lo hi`
 *  - k = knob, s = slider; Group: T=Tone R=Rhythm M=Motion S=Space
 *  - lo/hi = playable "sweet spot" as a fraction (0..1) of the parameter's full range
 *  - `_` in a label becomes a space
 */
object FactoryPerformanceMappings {

    private val GROUPS = mapOf("T" to "Tone", "R" to "Rhythm", "M" to "Motion", "S" to "Space")

    private val DATA: Map<String, String> = mapOf(
        // ---- Psytrance family: filter + rolling bass movement, kick punch, dub delay ----
        "factory_psytrance" to """
            vcf1.cutoff Open k T .08 .95
            vcf1.res Squeal k T 0 .8
            vcf1.drive Grit k T 0 .75
            vcf1.cvAmt Env_Amt k T .2 .95
            fm1.index FM_Bite k T 0 .8
            env1.dec Pluck s R .05 .8
            kick1.decay Punch s R .1 .8
            hat1.decay Sizzle s R .05 .7
            euc1.f1 Euclid_Fill k R 0 1
            ch1.p1 Glitch_Prob s R 0 1
            seq1.slideTime Slide s R 0 .6
            clk1.swing Swing s R 0 .5
            dly1.feedback Echoes k S 0 .8
            dly1.mix Dub s S 0 .6
            dly1.timeL Echo_Time k S .15 .85
        """,
        "factory_psytrance_offbeat" to """
            vcf1.cutoff Open k T .08 .95
            vcf1.res Squeal k T 0 .8
            vcf1.drive Grit k T 0 .75
            vcf1.cvAmt Env_Amt k T .2 .95
            env1.dec Bounce s R .05 .8
            env1.att Click s R 0 .4
            hat1.decay Sizzle s R .05 .7
            snare1.snap Snap k R .1 .9
            clk1.swing Swing s R 0 .5
            dly1.feedback Echoes k S 0 .8
            dly1.mix Dub s S 0 .6
        """,
        "factory_psytrance_slide" to """
            vcf1.cutoff Open k T .08 .95
            vcf1.res Squeal k T 0 .85
            vcf1.drive Grit k T 0 .8
            vcf1.cvAmt Env_Amt k T .2 .95
            seq1.slideTime Slide s R .05 .9
            env1.dec Pluck s R .05 .8
            kick1.decay Punch s R .1 .8
            hat1.decay Sizzle s R .05 .7
            vco1.drift Wander k M 0 .6
            dly1.feedback Echoes k S 0 .8
            dly1.mix Dub s S 0 .6
        """,
        "factory_psytrance_bass_only" to """
            vcf1.cutoff Open k T .08 .95
            vcf1.res Squeal k T 0 .8
            vcf1.drive Grit k T 0 .75
            vcf1.cvAmt Env_Amt k T .2 .95
            env2.dec Amp_Decay s R .05 .85
            env1.dec Pluck s R .05 .8
            env1.att Click s R 0 .4
            seq1.slideTime Slide s R 0 .8
            seq1.gateLen Gate s R .15 .95
            clk1.bpm Tempo k R .3 .7
        """,
        "factory_dark_psy_fm" to """
            fm1.index Bite k T 0 .8
            fm1.feedback Fizz k T 0 .7
            fm1.ratio Ratio k T .1 .9
            vcf1.cutoff Open k T .08 .95
            fm1.decay Ring s R .05 .85
            rand1.density Density k R .1 1
            kick1.decay Punch s R .1 .8
            lfo1.rate Wobble k M 0 .8
            lfo1.depth Depth s M 0 .9
            dly1.feedback Echoes k S 0 .8
            dly1.mix Dub s S 0 .6
        """,
        "factory_forest_twilight_glitch" to """
            fm1.index Bite k T 0 .85
            fm1.feedback Fizz k T 0 .75
            vcf1.cutoff Open k T .08 .95
            vcf1.res Squeal k T 0 .85
            euc1.f1 Euclid_Fill k R 0 1
            ch1.p1 Glitch_Prob s R 0 1
            rand1.density Density k R .1 1
            kick1.decay Punch s R .1 .8
            lfo1.rate Wobble k M 0 .85
            dly1.feedback Echoes k S 0 .85
            dly1.mix Dub s S 0 .65
        """,
        "factory_fullon_melodic_acid" to """
            vcf1.cutoff Open k T .08 .95
            vcf1.res Squeal k T 0 .85
            vcf1.drive Grit k T 0 .8
            lead1.detune Detune k T .1 .85
            env1.dec Pluck s R .05 .8
            kick1.decay Punch s R .1 .8
            hat1.decay Sizzle s R .05 .7
            seq1.slideTime Slide s R 0 .6
            dly1.feedback Echoes k S 0 .8
            dly1.mix Dub s S 0 .65
        """,
        "factory_progressive_psy" to """
            vcf1.cutoff Open k T .08 .95
            vcf1.res Squeal k T 0 .75
            env1.dec Bounce s R .05 .85
            kick1.decay Punch s R .1 .85
            hat1.decay Sizzle s R .05 .75
            lfo1.rate Pad_Rate k M .05 .75
            lfo1.depth Pad_Depth s M 0 .9
            dly1.feedback Echoes k S 0 .85
            dly1.mix Space s S 0 .7
        """,
        // ---- Techno / acid / industrial ----
        "factory_acid_303" to """
            vcf1.cutoff Open k T .05 .95
            vcf1.res Squelch k T .1 .88
            vcf1.drive Grit k T 0 .85
            vcf1.cvAmt Env_Mod k T .15 .95
            env1.dec Accent s R .03 .75
            seq1.slideTime Slide s R 0 .9
            seq1.gateLen Gate s R .15 .95
            kick1.decay Thump s R .1 .8
            clk1.bpm Tempo k R .3 .7
            dly1.feedback Echoes k S 0 .8
            dly1.mix Echo_Mix s S 0 .6
        """,
        "factory_industrial_techno" to """
            vcf1.cutoff Open k T .05 .9
            vcf1.res Scream k T 0 .8
            vcf1.drive Crush k T .1 .9
            vcf1.cvAmt Env_Amt k T .15 .95
            kick1.decay Boom s R .1 .85
            kick1.snap Hit k R 0 1
            clap1.decay Crack s R .05 .8
            hat1.decay Hiss s R .03 .7
            env1.dec Stab s R .03 .8
            rvb1.size Hall s S .1 .9
            rvb1.mix Space s S 0 .7
        """,
        "factory_dub_minimal" to """
            vcf1.cutoff Open k T .05 .95
            vcf1.res Wah k T 0 .75
            saw1.detune Thick s T 0 .7
            saw1.dec Pluck s R .05 .85
            kick1.decay Thump s R .1 .8
            hat1.decay Tick s R .03 .7
            lfo1.rate Sway k M 0 .7
            lfo1.depth Mod_Depth s M 0 .85
            dly1.feedback Dub_Echo k S 0 .88
            dly1.timeL Echo_Time k S .1 .9
            dly1.mix Echo_Mix s S 0 .75
            rvb1.mix Space s S 0 .7
        """,
        // ---- Trance / progressive / goa ----
        "factory_melodic_trance" to """
            saw1.detune Supersaw k T .1 .9
            saw1.att Swell s R 0 .7
            saw1.dec Pluck s R .05 .9
            saw1.rel Tail s R .05 .8
            kick1.decay Punch s R .1 .8
            hat1.decay Sizzle s R .05 .7
            dly1.feedback Echoes k S 0 .8
            dly1.mix Echo_Mix s S 0 .65
            rvb2.shimmer Shimmer k S 0 .9
            rvb2.decay Tail s S .1 .9
            rvb2.mix Wash s S 0 .7
        """,
        "factory_progressive_trance" to """
            vcf1.cutoff Open k T .05 .95
            vcf1.res Squeal k T 0 .75
            saw1.detune Supersaw k T .1 .85
            pad1.morph Morph s T 0 1
            env1.dec Pluck s R .05 .8
            kick1.decay Punch s R .1 .8
            hat1.decay Sizzle s R .05 .7
            dly1.feedback Echoes k S 0 .8
            dly1.mix Echo_Mix s S 0 .6
            rvb2.shimmer Shimmer k S 0 .9
            rvb2.mix Wash s S 0 .7
        """,
        "factory_goa_trance" to """
            vcf1.cutoff Open k T .05 .95
            vcf1.res Squeal k T 0 .85
            vcf2.cutoff Lead_Open k T .05 .95
            wt1.fold Fold k T 0 .8
            env1.dec Pluck s R .05 .8
            roll1.gateLen Gate s R .15 .95
            kick1.decay Punch s R .1 .8
            lfo1.rate Swirl k M 0 .9
            lfo1.depth Mod_Depth s M 0 .9
            dly1.feedback Echoes k S 0 .8
            dly1.mix Echo_Mix s S 0 .6
            rvb2.mix Wash s S 0 .7
        """,
        // ---- House / garage ----
        "factory_deep_house" to """
            vcf1.cutoff Open k T .05 .9
            vcf1.res Warm k T 0 .7
            saw1.detune Thick s T 0 .6
            pad1.morph Morph s T 0 1
            env1.dec Pluck s R .05 .8
            kick1.decay Thump s R .1 .75
            hat1.decay Tick s R .03 .7
            clk1.swing Swing s R 0 .6
            dly1.feedback Echoes k S 0 .75
            dly1.mix Echo_Mix s S 0 .55
            rvb2.mix Space s S 0 .65
        """,
        "factory_french_house" to """
            vcf2.cutoff Filter_Sweep k T .03 .95
            vcf2.res Disco_Wah k T 0 .8
            vcf1.cutoff Bass_Open k T .05 .9
            saw1.detune Thick s T 0 .7
            env1.dec Pump s R .05 .8
            kick1.decay Thump s R .1 .8
            clap1.decay Clap s R .05 .8
            clk1.swing Swing s R 0 .6
            phs1.rate Swirl k M 0 .8
            phs1.depth Swirl_Depth s M 0 .9
            phs1.mix Phase s M 0 .85
            lfo1.rate Wobble k M 0 .7
        """,
        "factory_uk_garage" to """
            vcf1.cutoff Open k T .05 .95
            wt1.pos Morph s T 0 1
            wt1.fold Fold k T 0 .7
            pad1.morph Pad_Morph s T 0 1
            env1.dec Stab s R .05 .8
            env2.dec Pad_Decay s R .05 .9
            kick1.decay Thump s R .1 .75
            snare1.snap Snap k R .1 .9
            clk1.swing Skip s R .1 .75
            dly1.feedback Echoes k S 0 .75
            dly1.mix Echo_Mix s S 0 .55
        """,
        // ---- Breaks / DnB / dubstep / bass ----
        "factory_dnb_jungle" to """
            fm1.index Reese_Bite k T 0 .8
            fm1.ratio Ratio k T .1 .9
            vcf1.cutoff Open k T .05 .95
            vcf1.res Squeal k T 0 .8
            dst1.drive Grit k T .05 .85
            kick1.decay Thump s R .1 .75
            snare1.decay Crack s R .05 .8
            hat1.decay Tick s R .03 .65
            lfo1.rate Wobble k M 0 .9
            lfo1.depth Mod_Depth s M 0 .9
        """,
        "factory_dubstep" to """
            wt1.pos Morph s T 0 1
            wt1.fold Fold k T 0 .85
            vcf1.cutoff Wub_Open k T .03 .95
            vcf1.res Growl k T 0 .8
            dst1.drive Filth k T .05 .85
            lfo1.rate Wub_Rate k M .05 .9
            lfo1.depth Wub_Depth s M 0 .95
            phs1.rate Swirl k M 0 .8
            twk1.smooth Glide s M 0 1
            env1.dec Pluck s R .05 .8
            snare1.decay Crack s R .05 .8
            kick1.decay Sub s R .1 .8
        """,
        "factory_breakbeat_electro" to """
            fm1.index Bite k T 0 .8
            fm1.feedback Fizz k T 0 .7
            fm1.ratio Ratio k T .1 .9
            seq1.gateLen Gate s R .15 .95
            kick1.decay Thump s R .1 .8
            snare1.snap Snap k R .1 .9
            hat1.decay Tick s R .03 .7
            clk1.swing Swing s R 0 .6
            phs1.rate Swirl k M 0 .8
            phs1.mix Phase s M 0 .85
            dly1.feedback Echoes k S 0 .8
            dly1.mix Echo_Mix s S 0 .6
        """,
        // ---- Hip-hop / trap / drill / downtempo ----
        "factory_lofi_hiphop" to """
            vcf1.cutoff Muffle k T .05 .9
            vcf1.res Warm k T 0 .6
            saw1.detune Wobble_Tune s T 0 .5
            bit1.bits Crunch k T .25 1
            bit1.mix Dirt s T 0 .8
            pad1.morph Pad_Morph s T 0 1
            kick1.decay Thud s R .1 .7
            snare1.decay Snap s R .05 .7
            clk1.swing Lazy s R 0 .75
            vin1.crackle Crackle s M 0 .8
            vin1.wow Wobble k M 0 .7
            vin1.hiss Hiss s M 0 .6
        """,
        "factory_downtempo_triphop" to """
            plk1.brightness Bright k T .05 .9
            plk1.damping Sustain s R .05 .95
            pad1.morph Pad_Morph s T 0 1
            pad1.spread Wide s T 0 1
            kick1.decay Thud s R .1 .75
            snare1.decay Crack s R .05 .75
            clk1.swing Lazy s R 0 .7
            dly1.feedback Echoes k S 0 .8
            dly1.mix Echo_Mix s S 0 .65
            rvb2.shimmer Haze k S 0 .8
            rvb2.mix Smoke s S 0 .75
        """,
        "factory_trap_phonk" to """
            fm1.index Cowbell_Bite k T 0 .8
            fm1.ratio Ratio k T .1 .9
            dst1.drive Grit k T .05 .9
            kick1.decay 808_Boom s R .15 .95
            kick1.tune 808_Pitch k T .1 .9
            hat1.decay Hat_Decay s R .03 .6
            chc1.p1 Hat_Chance s R 0 1
            seq1.slideTime Glide s R 0 .8
            eqc1.lowDb Sub_Boost k T .3 .85
            dly1.feedback Echoes k S 0 .7
            dly1.mix Echo_Mix s S 0 .55
        """,
        "factory_uk_drill" to """
            plk1.damping Sustain s R .05 .95
            dst1.drive Grit k T .05 .85
            plk1.brightness Dark_Bright k T .05 .8
            kick1.decay 808_Boom s R .15 .95
            hat1.decay Hat_Decay s R .03 .6
            snare1.snap Snap k R .1 .9
            seq1.slideTime Slide s R 0 .9
            env1.dec Pluck s R .05 .8
            roll1.gateLen Gate s R .15 .95
            rvb2.shimmer Haze k S 0 .8
            rvb2.mix Space s S 0 .65
        """,
        // ---- Ambient / drone / cinematic ----
        "factory_ambient_shimmer" to """
            saw1.detune Spread s T 0 .85
            saw1.att Swell s R 0 .85
            saw1.rel Linger s R .1 .95
            chd1.gateLen Hold s R .2 1
            dly1.feedback Echoes k S 0 .85
            dly1.timeL Echo_Time k S .1 .9
            dly1.mix Echo_Mix s S 0 .7
            rvb2.shimmer Shimmer k S 0 .95
            rvb2.decay Tail s S .2 .95
            rvb2.mix Wash s S 0 .85
        """,
        "factory_dark_ambient_drone" to """
            phs1.depth Swirl_Depth s M 0 .9
            vco1.drift Drift k M 0 .8
            pad1.morph Morph s T 0 1
            pad1.spread Wide s T 0 1
            lfo1.rate Breathe k M 0 .6
            lfo1.depth Mod_Depth s M 0 .9
            phs1.rate Swirl k M 0 .7
            grn1.density Grains k M .05 .9
            grn1.size Grain_Size s S .05 .95
            grn1.mix Cloud s S 0 .85
            rvb2.decay Abyss s S .2 .95
            rvb2.mix Wash s S 0 .85
        """,
        "factory_berlin_school" to """
            vcf1.cutoff Open k T .05 .95
            vcf1.res Resonance k T 0 .8
            vcf1.cvAmt Env_Amt k T .15 .95
            pad1.morph Morph s T 0 1
            env1.dec Pluck s R .05 .85
            seq1.gateLen Gate s R .1 .95
            clk1.bpm Tempo k R .25 .75
            lfo1.rate Sweep k M 0 .7
            lfo1.depth Mod_Depth s M 0 .9
            dly1.feedback Echoes k S 0 .8
            dly1.mix Echo_Mix s S 0 .65
            rvb2.mix Wash s S 0 .75
        """,
        "factory_vaporwave" to """
            uni1.detune Chorus s T 0 .8
            uni1.cutoff Muffle k T .05 .9
            pad1.morph Pad_Morph s T 0 1
            tape1.speed Tape_Warp k M .2 .8
            vin1.wow Wow k M 0 .8
            vin1.crackle Crackle s M 0 .7
            phs1.rate Swirl k M 0 .6
            phs1.mix Phase s M 0 .8
            clk1.bpm Slow_Mo k R .1 .6
            rvb2.shimmer Shimmer k S 0 .9
            rvb2.mix Wash s S 0 .85
        """,
        // ---- Experimental / generative ----
        "factory_west_coast_idm" to """
            plk1.structure Structure k T 0 1
            plk1.brightness Bright k T .05 .95
            plk1.damping Sustain s R .05 .95
            roll1.gateLen Gate s R .1 .95
            lfo1.rate Wander k M 0 .9
            lfo1.depth Mod_Depth s M 0 .9
            dly1.feedback Echoes k S 0 .85
            dly1.timeL Echo_Time k S .05 .9
            dly1.mix Echo_Mix s S 0 .7
            rvb2.shimmer Shimmer k S 0 .9
            rvb2.mix Wash s S 0 .75
        """,
        "factory_idm_glitch" to """
            fm1.index Bite k T 0 .85
            fm1.ratio Ratio k T .05 .95
            bit1.bits Crush k T .15 1
            bit1.downsample Alias k T 0 .8
            euc1.f1 Kick_Hits k R .1 .9
            euc1.f2 Hat_Hits k R .1 .9
            rnd1.density Chaos k R .1 1
            perc1.decay Perc_Decay s R .03 .8
            grn1.density Grains k M .05 .95
            grn1.size Grain_Size s S .05 .95
            grn1.mix Cloud s S 0 .85
        """,
        "factory_generative_krell" to """
            fm1.index Bite k T 0 .8
            plk1.brightness Bright k T .05 .95
            fm1.decay Ring s R .05 .9
            plk1.damping Sustain s R .05 .95
            chc1.p1 Chance_A s R 0 1
            fm1.ratio Ratio k T .1 .9
            maths1.rise1 Rise k M .02 .9
            maths1.fall1 Fall k M .02 .9
            lfo1.rate Drift k M 0 .8
            grn1.density Grains k M .05 .95
            grn1.mix Cloud s S 0 .85
            rvb2.mix Wash s S 0 .8
        """,
        "factory_musique_concrete" to """
            vcf1.cutoff Filter k T .05 .95
            vcf1.res Ring k T 0 .8
            bit1.bits Crush k T .15 1
            spch1.formant Formant k T 0 1
            euc1.f1 Hits k R .1 .9
            perc1.decay Perc_Decay s R .03 .85
            lfo1.rate Wander k M 0 .9
            tape1.speed Tape_Speed k M .15 .85
            grn1.density Grains k M .05 .95
            grn1.size Grain_Size s S .05 .95
            rvb1.size Room s S .1 .95
            rvb1.mix Space s S 0 .8
        """,
        // ---- Other styles ----
        "factory_synthwave" to """
            vcf1.cutoff Open k T .05 .95
            vcf1.res Resonance k T 0 .75
            saw1.detune Chorus s T 0 .75
            pad1.morph Pad_Morph s T 0 1
            env1.dec Pluck s R .05 .8
            kick1.decay Punch s R .1 .75
            snare1.decay Gated_Snare s R .05 .85
            vcf1.cvAmt Env_Amt k T .15 .95
            dly1.feedback Echoes k S 0 .75
            dly1.mix Echo_Mix s S 0 .6
            rvb2.shimmer Shimmer k S 0 .85
            rvb2.mix Wash s S 0 .75
        """,
        "factory_psychedelic_rock" to """
            vcf1.cutoff Wah k T .05 .95
            vcf1.res Quack k T 0 .8
            plk1.brightness Bright k T .05 .95
            phs1.rate Swirl k M 0 .8
            phs1.depth Swirl_Depth s M 0 .95
            phs1.feedback Whoosh k M 0 .8
            plk1.damping Sustain s R .05 .95
            kick1.decay Thump s R .1 .8
            snare1.decay Crack s R .05 .8
            dly1.feedback Echoes k S 0 .85
            dly1.mix Echo_Mix s S 0 .7
            rvb2.mix Wash s S 0 .75
        """,
        "factory_chiptune" to """
            vco1.pw Pulse_Width s T .1 .9
            vcf1.res Resonance k T 0 .8
            bit1.bits Bit_Crush k T .3 1
            bit1.downsample Rate_Crush k T 0 .7
            vcf1.cutoff Open k T .1 1
            env1.dec Blip s R .03 .7
            seq1.gateLen Gate s R .1 .95
            vco1.drift Vibrato k M 0 .5
            clk1.bpm Tempo k R .3 .75
            kick1.decay Thump s R .1 .6
            dly1.feedback Echoes k S 0 .7
            dly1.mix Echo_Mix s S 0 .5
        """,
        "factory_ebm_darkwave" to """
            vcf1.cutoff Open k T .05 .9
            vcf1.res Bite k T 0 .8
            dst1.drive Grit k T .05 .85
            uni1.detune Thick s T 0 .75
            env1.dec Pulse s R .03 .75
            kick1.decay Thump s R .1 .8
            snare1.decay Gated_Snare s R .05 .8
            phs1.rate Swirl k M 0 .7
            phs1.mix Phase s M 0 .8
            rvb1.size Hall s S .1 .9
            rvb1.mix Space s S 0 .7
        """,
        "factory_dub_reggae" to """
            vcf1.cutoff Open k T .05 .9
            vcf1.res Wah k T 0 .7
            saw1.detune Skank_Thick s T 0 .6
            plk1.brightness Bright k T .05 .9
            env1.dec Bubble s R .05 .8
            kick1.decay Thump s R .1 .75
            snare1.decay Rim s R .05 .7
            clk1.swing Lazy s R 0 .6
            dly1.feedback Dub_Echo k S 0 .9
            dly1.timeL Echo_Time k S .1 .9
            dly1.mix Echo_Mix s S 0 .8
            rvb1.mix Spring s S 0 .7
        """,
        "factory_hardstyle" to """
            dst1.drive Kick_Crunch k T .1 .9
            dst1.tone Edge k T .1 .9
            uni1.detune Screech s T 0 .85
            uni1.cutoff Lead_Open k T .05 .95
            kick1.decay Kick_Tail s R .1 .9
            kick1.tune Kick_Pitch k T .1 .9
            clap1.decay Clap s R .05 .8
            hat1.decay Hat s R .03 .6
            step1.gateLen Gate s R .1 .95
            eqc1.lowDb Sub_Boost k T .3 .85
            rvb2.mix Space s S 0 .65
        """,
        "factory_afrobeat_tribal" to """
            plk1.brightness Bright k T .05 .95
            bell1.tone Bell_Tone k T .05 .95
            bell1.decay Bell_Ring s R .05 .9
            tom1.tune Tom_Pitch k T .1 .9
            kick1.decay Thump s R .1 .8
            hat1.decay Shaker s R .03 .7
            euc1.f1 Kick_Hits k R .1 .9
            euc1.f3 Tom_Hits k R .1 .9
            lfo1.rate Sway k M 0 .7
            dly1.feedback Echoes k S 0 .75
            dly1.mix Echo_Mix s S 0 .6
            rvb1.mix Space s S 0 .6
        """
    )

    /** Resolved mapping for [patch], or null if there is no curated entry. */
    fun forPatch(patch: RackPatch): List<PerformanceControl>? {
        val raw = DATA[patch.id] ?: return null
        val out = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }.mapNotNull { line ->
            val t = line.split(" ")
            if (t.size < 7) return@mapNotNull null
            val (modId, paramId) = t[0].split(".").takeIf { it.size == 2 } ?: return@mapNotNull null
            val m = patch.modules.firstOrNull { it.id == modId } ?: return@mapNotNull null
            val spec = m.type.paramById(paramId) ?: return@mapNotNull null
            if (spec.steppedLabels.isNotEmpty()) return@mapNotNull null
            val span = spec.max - spec.min
            PerformanceControl(
                moduleId = modId, paramId = paramId,
                label = t[1].replace('_', ' '),
                controlType = if (t[2] == "s") "slider" else "knob",
                group = GROUPS[t[3]] ?: "Tone",
                min = spec.min + span * t[4].toFloat(),
                max = spec.min + span * t[5].toFloat()
            )
        }
        return out.takeIf { it.isNotEmpty() }
    }
}
