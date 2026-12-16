package com.cowrack.model

import androidx.compose.ui.graphics.Color

enum class ModuleCategory(
    val displayName: String,
    val accentColor: Color
) {
    IO("Input / Output", Color(0xFF4FD1C5)),
    SOURCES("Signal Sources", Color(0xFFF2A63B)),
    SYNTHS("Synthesizers", Color(0xFFFB7185)),
    CLOCKS("Clocks & Logic", Color(0xFF38BDF8)),
    SEQUENCERS("Sequencers", Color(0xFFA78BFA)),
    UTILITIES("Utilities", Color(0xFF34D399)),
    EFFECTS("Effects", Color(0xFFF472B6)),
    MIXERS("Mixers & Notes", Color(0xFFFBBF24)),
    METERS("Meters", Color(0xFF60A5FA))
}

enum class PortDirection { INPUT, OUTPUT }

enum class SignalKind(val color: Color, val shortTag: String) {
    AUDIO(Color(0xFF4FD1C5), "AUD"),
    CV_PITCH(Color(0xFFF2A63B), "1V/O"),
    CV_MOD(Color(0xFFA78BFA), "CV"),
    GATE_TRIG(Color(0xFFFB7185), "GATE")
}

data class PortSpec(
    val id: String,
    val label: String,
    val direction: PortDirection,
    val kind: SignalKind
)

data class ParamSpec(
    val id: String,
    val label: String,
    val min: Float,
    val max: Float,
    val defaultValue: Float,
    val unit: String = "",
    val logarithmic: Boolean = false,
    val steppedLabels: List<String> = emptyList()
)

private fun inPort(id: String, label: String, kind: SignalKind = SignalKind.CV_MOD) =
    PortSpec(id, label, PortDirection.INPUT, kind)

private fun outPort(id: String, label: String, kind: SignalKind = SignalKind.CV_MOD) =
    PortSpec(id, label, PortDirection.OUTPUT, kind)

private fun knob(
    id: String,
    label: String,
    min: Float = 0f,
    max: Float = 1f,
    defaultValue: Float = 0.5f,
    unit: String = "",
    logarithmic: Boolean = false,
    steppedLabels: List<String> = emptyList()
) = ParamSpec(id, label, min, max, defaultValue, unit, logarithmic, steppedLabels)

enum class ModuleType(
    val code: String,
    val displayName: String,
    val category: ModuleCategory,
    val hpWidth: Int,
    val description: String,
    val ports: List<PortSpec>,
    val params: List<ParamSpec>,
    val searchTags: List<String> = emptyList(),
    val isCowRackExclusive: Boolean = false
) {
    // ==================== INPUT / OUTPUT (10) ====================
    OUT(
        code = "OUT",
        displayName = "Master Out",
        category = ModuleCategory.IO,
        hpWidth = 14,
        description = "Master stereo audio bus with ±10 dB gain, 3-band EQ, dual VU meters, soft limiter, and DSP load monitor.",
        ports = listOf(
            inPort("inL", "IN L", SignalKind.AUDIO),
            inPort("inR", "IN R", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("gainDb", "GAIN", -24f, 12f, 0f, "dB"),
            knob("eqOn", "EQ", 0f, 1f, 0f, steppedLabels = listOf("OFF", "ON")),
            knob("lowDb", "LOW", -12f, 12f, 0f, "dB"),
            knob("midDb", "MID", -12f, 12f, 0f, "dB"),
            knob("highDb", "HIGH", -12f, 12f, 0f, "dB"),
            knob("limiter", "LIM", 0f, 1f, 1f, steppedLabels = listOf("OFF", "SOFT"))
        ),
        searchTags = listOf("master", "output", "speakers", "eq", "vu")
    ),
    MIDI(
        code = "MIDI",
        displayName = "MIDI I/O (BLE & USB)",
        category = ModuleCategory.IO,
        hpWidth = 24,
        description = "Bidirectional Bluetooth LE & USB MIDI interface with 1V/oct CV, Gate, Velocity, Pitch Bend, Mod, Clock, 16 CC Learn outputs, and external MIDI Out.",
        ports = listOf(
            outPort("cv", "CV", SignalKind.CV_PITCH),
            outPort("gate", "GATE", SignalKind.GATE_TRIG),
            outPort("vel", "VEL", SignalKind.CV_MOD),
            outPort("bend", "PITCH", SignalKind.CV_MOD),
            outPort("mod", "MOD", SignalKind.CV_MOD),
            outPort("at", "AT", SignalKind.CV_MOD),
            outPort("clk", "CLK", SignalKind.GATE_TRIG),
            outPort("run", "RUN", SignalKind.GATE_TRIG),
            outPort("cc0", "CC1", SignalKind.CV_MOD),
            outPort("cc1", "CC2", SignalKind.CV_MOD),
            outPort("cc2", "CC3", SignalKind.CV_MOD),
            outPort("cc3", "CC4", SignalKind.CV_MOD),
            outPort("cc4", "CC5", SignalKind.CV_MOD),
            outPort("cc5", "CC6", SignalKind.CV_MOD),
            outPort("cc6", "CC7", SignalKind.CV_MOD),
            outPort("cc7", "CC8", SignalKind.CV_MOD),
            outPort("cc8", "CC9", SignalKind.CV_MOD),
            outPort("cc9", "CC10", SignalKind.CV_MOD),
            outPort("cc10", "CC11", SignalKind.CV_MOD),
            outPort("cc11", "CC12", SignalKind.CV_MOD),
            outPort("cc12", "CC13", SignalKind.CV_MOD),
            outPort("cc13", "CC14", SignalKind.CV_MOD),
            outPort("cc14", "CC15", SignalKind.CV_MOD),
            outPort("cc15", "CC16", SignalKind.CV_MOD),
            inPort("outCv", "OUT CV", SignalKind.CV_PITCH),
            inPort("outGate", "OUT GT", SignalKind.GATE_TRIG),
            inPort("outVel", "OUT VL", SignalKind.CV_MOD)
        ),
        params = listOf(
            knob("inChannel", "IN CH", 0f, 16f, 0f, steppedLabels = listOf("OMNI") + (1..16).map { "$it" }),
            knob("outChannel", "OUT CH", 1f, 16f, 1f, steppedLabels = (1..16).map { "$it" }),
            knob("bendEnable", "BEND", 0f, 1f, 1f, steppedLabels = listOf("OFF", "ON")),
            knob("bendRange", "RANGE", 1f, 12f, 2f, "st")
        ),
        searchTags = listOf("bluetooth", "ble", "usb", "controller", "mvave", "smc")
    ),
    MIDI_POLY(
        code = "MIDI:POLY",
        displayName = "8-Voice Polyphonic MIDI",
        category = ModuleCategory.IO,
        hpWidth = 22,
        description = "CowRack exclusive up to 8-voice polyphonic BLE/USB MIDI allocator with 8-ch Poly Cables (P-CV/P-GT/P-VL) plus 4 discrete voice jacks.",
        ports = listOf(
            outPort("polyCv", "P-CV", SignalKind.CV_PITCH),
            outPort("polyGate", "P-GT", SignalKind.GATE_TRIG),
            outPort("polyVel", "P-VL", SignalKind.CV_MOD),
            outPort("cv1", "CV 1", SignalKind.CV_PITCH),
            outPort("gate1", "GT 1", SignalKind.GATE_TRIG),
            outPort("vel1", "VL 1", SignalKind.CV_MOD),
            outPort("cv2", "CV 2", SignalKind.CV_PITCH),
            outPort("gate2", "GT 2", SignalKind.GATE_TRIG),
            outPort("vel2", "VL 2", SignalKind.CV_MOD),
            outPort("cv3", "CV 3", SignalKind.CV_PITCH),
            outPort("gate3", "GT 3", SignalKind.GATE_TRIG),
            outPort("vel3", "VL 3", SignalKind.CV_MOD),
            outPort("cv4", "CV 4", SignalKind.CV_PITCH),
            outPort("gate4", "GT 4", SignalKind.GATE_TRIG),
            outPort("vel4", "VL 4", SignalKind.CV_MOD)
        ),
        params = listOf(
            knob("channel", "CH", 0f, 16f, 0f, steppedLabels = listOf("OMNI") + (1..16).map { "$it" }),
            knob("mode", "ALLOC", 0f, 4f, 0f, steppedLabels = listOf("ROTATE", "RESET", "LOW", "HIGH", "UNISON")),
            knob("detune", "UNI DET", 0f, 0.5f, 0.08f, "st"),
            knob("voices", "VOICES", 1f, 8f, 4f, steppedLabels = (1..8).map { "${it}V" })
        ),
        searchTags = listOf("polyphony", "poly cable", "chords", "bluetooth", "ble", "midi"),
        isCowRackExclusive = true
    ),
    KEYBD_1(
        code = "KEYBD:1",
        displayName = "Keyboard (1 Octave)",
        category = ModuleCategory.IO,
        hpWidth = 22,
        description = "Playable single-octave capacitive & QWERTY keyboard with latched 1V/oct CV, Gate, and Velocity outputs.",
        ports = listOf(
            outPort("cv", "CV", SignalKind.CV_PITCH),
            outPort("gate", "GATE", SignalKind.GATE_TRIG),
            outPort("vel", "VEL", SignalKind.CV_MOD)
        ),
        params = listOf(
            knob("octave", "OCTAVE", 1f, 7f, 4f, steppedLabels = (1..7).map { "C$it" }),
            knob("focus", "QWERTY", 0f, 1f, 1f, steppedLabels = listOf("OFF", "LOWER")),
            knob("glide", "GLIDE", 0f, 0.5f, 0f, "s")
        ),
        searchTags = listOf("piano", "keys", "keyboard")
    ),
    KEYBD_2(
        code = "KEYBD:2",
        displayName = "Keyboard (4 Octaves)",
        category = ModuleCategory.IO,
        hpWidth = 30,
        description = "Four-octave compact touch & QWERTY synthesizer keyboard with latched 1V/oct CV and Gate.",
        ports = listOf(
            outPort("cv", "CV", SignalKind.CV_PITCH),
            outPort("gate", "GATE", SignalKind.GATE_TRIG),
            outPort("vel", "VEL", SignalKind.CV_MOD)
        ),
        params = listOf(
            knob("octave", "BASE OCT", 1f, 5f, 2f, steppedLabels = (1..5).map { "C$it" }),
            knob("focus", "QWERTY", 0f, 1f, 1f, steppedLabels = listOf("OFF", "UPPER")),
            knob("glide", "GLIDE", 0f, 0.5f, 0f, "s")
        ),
        searchTags = listOf("piano", "keys", "4 octave")
    ),
    TOUCH(
        code = "TOUCH",
        displayName = "XY Touchpad",
        category = ModuleCategory.IO,
        hpWidth = 18,
        description = "Expressive multitouch XY control surface outputting X CV, Y CV, and Gate with per-axis gain & bias.",
        ports = listOf(
            outPort("gate", "GATE", SignalKind.GATE_TRIG),
            outPort("x", "X", SignalKind.CV_MOD),
            outPort("y", "Y", SignalKind.CV_MOD)
        ),
        params = listOf(
            knob("xAmp", "X AMP", 0f, 2f, 1f, "x"),
            knob("xBias", "X BIAS", -5f, 5f, 0f, "V"),
            knob("yAmp", "Y AMP", 0f, 2f, 1f, "x"),
            knob("yBias", "Y BIAS", -5f, 5f, 0f, "V"),
            knob("latch", "LATCH", 0f, 1f, 0f, steppedLabels = listOf("MOMENT", "HOLD"))
        ),
        searchTags = listOf("kaoss", "xy", "pad", "expression")
    ),
    BTNS(
        code = "BTNS",
        displayName = "6x Trigger Buttons",
        category = ModuleCategory.IO,
        hpWidth = 14,
        description = "Six momentary tactile buttons generating Gate/CV pulses in Positive, Bipolar Dual, or Negative modes.",
        ports = listOf(
            outPort("b1", "B1", SignalKind.GATE_TRIG),
            outPort("b2", "B2", SignalKind.GATE_TRIG),
            outPort("b3", "B3", SignalKind.GATE_TRIG),
            outPort("b4", "B4", SignalKind.GATE_TRIG),
            outPort("b5", "B5", SignalKind.GATE_TRIG),
            outPort("b6", "B6", SignalKind.GATE_TRIG)
        ),
        params = listOf(
            knob("mode", "MODE", 0f, 2f, 0f, steppedLabels = listOf("POS", "DUAL", "NEG"))
        ),
        searchTags = listOf("buttons", "manual", "trigger", "gate")
    ),
    KNOBS(
        code = "KNOBS",
        displayName = "Quad CV Knobs",
        category = ModuleCategory.IO,
        hpWidth = 14,
        description = "Four manual precision macro CV knobs ranging from -5V to +5V with double-tap zero center.",
        ports = listOf(
            outPort("k1", "CV 1", SignalKind.CV_MOD),
            outPort("k2", "CV 2", SignalKind.CV_MOD),
            outPort("k3", "CV 3", SignalKind.CV_MOD),
            outPort("k4", "CV 4", SignalKind.CV_MOD)
        ),
        params = listOf(
            knob("k1", "CH 1", -5f, 5f, 0f, "V"),
            knob("k2", "CH 2", -5f, 5f, 0f, "V"),
            knob("k3", "CH 3", -5f, 5f, 0f, "V"),
            knob("k4", "CH 4", -5f, 5f, 0f, "V")
        ),
        searchTags = listOf("macro", "cv", "attenuverter")
    ),
    NOTES(
        code = "NOTES",
        displayName = "4-Note Drone Matrix",
        category = ModuleCategory.IO,
        hpWidth = 16,
        description = "Four constant tuned musical note 1V/oct CV outputs for building drone harmonies and chord banks.",
        ports = listOf(
            outPort("n1", "N 1", SignalKind.CV_PITCH),
            outPort("n2", "N 2", SignalKind.CV_PITCH),
            outPort("n3", "N 3", SignalKind.CV_PITCH),
            outPort("n4", "N 4", SignalKind.CV_PITCH)
        ),
        params = listOf(
            knob("n1", "NOTE 1", 24f, 96f, 48f, "midi"),
            knob("n2", "NOTE 2", 24f, 96f, 55f, "midi"),
            knob("n3", "NOTE 3", 24f, 96f, 60f, "midi"),
            knob("n4", "NOTE 4", 24f, 96f, 64f, "midi")
        ),
        searchTags = listOf("chord", "drone", "pitch", "tuning")
    ),
    INKEYS(
        code = "INKEYS",
        displayName = "Hardware Key Mapper",
        category = ModuleCategory.IO,
        hpWidth = 16,
        description = "Maps external USB/Bluetooth QWERTY typing keys to 8 gate CV channels.",
        ports = listOf(
            outPort("k1", "KEY 1", SignalKind.GATE_TRIG),
            outPort("k2", "KEY 2", SignalKind.GATE_TRIG),
            outPort("k3", "KEY 3", SignalKind.GATE_TRIG),
            outPort("k4", "KEY 4", SignalKind.GATE_TRIG),
            outPort("k5", "KEY 5", SignalKind.GATE_TRIG),
            outPort("k6", "KEY 6", SignalKind.GATE_TRIG),
            outPort("k7", "KEY 7", SignalKind.GATE_TRIG),
            outPort("k8", "KEY 8", SignalKind.GATE_TRIG)
        ),
        params = listOf(
            knob("latch", "MODE", 0f, 1f, 0f, steppedLabels = listOf("GATE", "TOGGLE"))
        ),
        searchTags = listOf("qwerty", "typing", "hardware keyboard")
    ),

    // ==================== SIGNAL SOURCES (11) ====================
    VCO(
        code = "VCO",
        displayName = "Analog PolyBLEP VCO",
        category = ModuleCategory.SOURCES,
        hpWidth = 16,
        description = "Anti-aliased PolyBLEP analog oscillator with simultaneous Sine, Triangle, Saw, and Variable-Width Pulse outputs, linear/exp FM, and Hard Sync.",
        ports = listOf(
            inPort("pitch", "1V/O", SignalKind.CV_PITCH),
            inPort("fm", "FM", SignalKind.CV_MOD),
            inPort("pw", "PWM", SignalKind.CV_MOD),
            inPort("sync", "SYNC", SignalKind.GATE_TRIG),
            outPort("sin", "SIN", SignalKind.AUDIO),
            outPort("tri", "TRI", SignalKind.AUDIO),
            outPort("saw", "SAW", SignalKind.AUDIO),
            outPort("pls", "PLS", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("coarse", "FREQ", -36f, 36f, 0f, "st"),
            knob("fine", "FINE", -100f, 100f, 0f, "ct"),
            knob("fmAmt", "FM", -1f, 1f, 0.15f),
            knob("pw", "WIDTH", 0.05f, 0.95f, 0.5f),
            knob("pwmAmt", "PWM", -0.5f, 0.5f, 0.2f),
            knob("drift", "DRIFT", 0f, 1f, 0.08f)
        ),
        searchTags = listOf("oscillator", "utilities", "polyblep", "saw", "pulse", "sine", "triangle")
    ),
    SIN(
        code = "SIN",
        displayName = "Lab Sine Generator",
        category = ModuleCategory.SOURCES,
        hpWidth = 12,
        description = "Pure precision laboratory sine wave oscillator (20 Hz to 16 kHz) with zero harmonic distortion.",
        ports = listOf(
            outPort("out", "OUT", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("freq", "FREQ", 20f, 16000f, 440f, "Hz", logarithmic = true),
            knob("fine", "FINE", -25f, 25f, 0f, "Hz"),
            knob("level", "LVL", 0f, 1f, 0.8f)
        ),
        searchTags = listOf("sine", "test tone", "sub", "oscillator")
    ),
    NOISE(
        code = "NOISE",
        displayName = "Noise & Flowing Water",
        category = ModuleCategory.SOURCES,
        hpWidth = 14,
        description = "Quad noise generator producing White, Pink, Brown noise plus a seamless procedural river water texture.",
        ports = listOf(
            outPort("white", "WHITE", SignalKind.AUDIO),
            outPort("pink", "PINK", SignalKind.AUDIO),
            outPort("brown", "BROWN", SignalKind.AUDIO),
            outPort("water", "WATER", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("whiteLvl", "WHITE", 0f, 1f, 0.8f),
            knob("pinkLvl", "PINK", 0f, 1f, 0.8f),
            knob("brownLvl", "BROWN", 0f, 1f, 0.8f),
            knob("waterLvl", "WATER", 0f, 1f, 0.8f)
        ),
        searchTags = listOf("white", "pink", "brown", "ambient", "brook", "random")
    ),
    PAD(
        code = "PAD",
        displayName = "Vintage Synth Pad Bank",
        category = ModuleCategory.SOURCES,
        hpWidth = 18,
        description = "32 seamless vintage hardware-inspired evolving pad textures (DX7, M1, JV2080, SY22, FS1R, JD990, Kawai K5000, ESQ1) with 1V/oct tracking.",
        ports = listOf(
            inPort("cv", "1V/O", SignalKind.CV_PITCH),
            inPort("morph", "MORPH", SignalKind.CV_MOD),
            outPort("outL", "OUT L", SignalKind.AUDIO),
            outPort("outR", "OUT R", SignalKind.AUDIO),
            outPort("out", "MONO", SignalKind.AUDIO)
        ),
        params = listOf(
            knob(
                "preset", "BANK", 0f, 31f, 0f,
                steppedLabels = listOf(
                    "DX7 Crystal", "M1 Universe", "JV2080 Warm", "SY22 Vector",
                    "FS1R Formant", "JD990 Glass", "K5000 Choir", "ESQ1 Brass",
                    "Proteus Strings", "MS2000 Sweep", "TG77 Bells", "SQ80 Analog",
                    "K1R Dream", "K3 Ice Pad", "01W AirVox", "M3R Halo",
                    "SC88 Atmosphere", "Venom Dark", "AN1X Nebula", "TG500 Lush",
                    "TX81Z Hollow", "SD1Shimmer", "K11 Velvet", "NS5R Ethereal",
                    "TR-Rack Orbit", "MU90R Space", "TG100 Drone", "DX7 E-Organ",
                    "FS1R Borealis", "JV2080 Deep", "K5000 Mist", "Solar Choir"
                )
            ),
            knob("tune", "TUNE", -24f, 24f, 0f, "st"),
            knob("morph", "COLOR", 0f, 1f, 0.45f),
            knob("spread", "WIDTH", 0f, 1f, 0.7f),
            knob("level", "GAIN", 0f, 1f, 0.85f)
        ),
        searchTags = listOf("pad", "ambient", "texture", "dx7", "m1", "drone")
    ),
    DTMF(
        code = "DTMF",
        displayName = "DTMF Tone Matrix",
        category = ModuleCategory.SOURCES,
        hpWidth = 16,
        description = "Dual-tone multi-frequency telephone keypad synthesizer playable via touch buttons or CV + Gate.",
        ports = listOf(
            inPort("cv", "CV", SignalKind.CV_MOD),
            inPort("gate", "GATE", SignalKind.GATE_TRIG),
            outPort("out", "OUT", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("level", "GAIN", 0f, 1f, 0.75f),
            knob("latch", "HOLD", 0f, 1f, 0f, steppedLabels = listOf("GATE", "HOLD"))
        ),
        searchTags = listOf("phone", "dial", "tones", "keypad")
    ),
    MIC(
        code = "MIC",
        displayName = "Stereo Microphone Input",
        category = ModuleCategory.SOURCES,
        hpWidth = 14,
        description = "Routes real-world Android microphone audio into your modular patch with live gain control and VU metering.",
        ports = listOf(
            outPort("outL", "OUT L", SignalKind.AUDIO),
            outPort("outR", "OUT R", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("run", "LIVE", 0f, 1f, 0f, steppedLabels = listOf("MUTE", "LIVE")),
            knob("gainL", "GAIN L", 0f, 3f, 1f, "x"),
            knob("gainR", "GAIN R", 0f, 3f, 1f, "x")
        ),
        searchTags = listOf("microphone", "live", "input", "voice")
    ),
    SAMPLER(
        code = "SAMPLER",
        displayName = "12-Slice Stereo Sampler",
        category = ModuleCategory.SOURCES,
        hpWidth = 26,
        description = "30-second stereo sampler with RECO/EDIT/PLAY modes, 12 chromatic/pad slices, zero-crossing snap, AUTO chop, pitch CV, and WAV import/export.",
        ports = listOf(
            inPort("inL", "IN L", SignalKind.AUDIO),
            inPort("inR", "IN R", SignalKind.AUDIO),
            inPort("gate", "GATE", SignalKind.GATE_TRIG),
            inPort("cv", "1V/O", SignalKind.CV_PITCH),
            inPort("subSam", "SLICE CV", SignalKind.CV_MOD),
            outPort("outL", "OUT L", SignalKind.AUDIO),
            outPort("outR", "OUT R", SignalKind.AUDIO),
            outPort("mono", "MONO", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("mode", "MODE", 0f, 2f, 2f, steppedLabels = listOf("RECO", "EDIT", "PLAY")),
            knob("subSam", "SLICE", 0f, 11f, 0f, steppedLabels = (1..12).map { "S$it" }),
            knob("tune", "TUNE", -24f, 24f, 0f, "st"),
            knob("loopMode", "LOOP", 0f, 2f, 0f, steppedLabels = listOf("1-SHOT", "FWD", "PING")),
            knob("attack", "ATT", 0.001f, 1f, 0.005f, "s"),
            knob("release", "REL", 0.01f, 2f, 0.15f, "s"),
            knob("gain", "GAIN", 0f, 1.5f, 0.9f),
            knob("audition", "GATE OVR", 0f, 1f, 0f, steppedLabels = listOf("OFF", "ON"))
        ),
        searchTags = listOf("wav", "chop", "drum pads", "record", "slice")
    ),
    SPEECH(
        code = "SPEECH",
        displayName = "SP0256 Formant Speech",
        category = ModuleCategory.SOURCES,
        hpWidth = 20,
        description = "Classic 1980s SP0256-inspired formant vocal tract synthesizer speaking typed words, sentences, or random allophones.",
        ports = listOf(
            inPort("trig", "TRIG", SignalKind.GATE_TRIG),
            inPort("wordCv", "WORD CV", SignalKind.CV_MOD),
            inPort("frqCv", "PITCH CV", SignalKind.CV_PITCH),
            outPort("out", "OUT", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("mode", "MODE", 0f, 3f, 1f, steppedLabels = listOf("ONE", "SEQ", "RND WRD", "RND PHON")),
            knob("wordIdx", "WORD", 0f, 15f, 0f),
            knob("freq", "PITCH", 0.5f, 2.5f, 1f, "x"),
            knob("speed", "SPEED", 0.5f, 2f, 1f, "x"),
            knob("formant", "TIMBRE", 0.6f, 1.6f, 1f, "x")
        ),
        searchTags = listOf("vocal", "voice", "robot", "sp0256", "talk", "allophone")
    ),
    TAPE(
        code = "TAPE",
        displayName = "Stereo Cassette Recorder",
        category = ModuleCategory.SOURCES,
        hpWidth = 22,
        description = "Vintage stereo tape loop & master recorder with 50%–200% variable speed, overdub DUB mode, ARM+TRIG beat sync, and 16-bit WAV export/import.",
        ports = listOf(
            inPort("inL", "IN L", SignalKind.AUDIO),
            inPort("inR", "IN R", SignalKind.AUDIO),
            inPort("trig", "TRIG", SignalKind.GATE_TRIG),
            outPort("outL", "OUT L", SignalKind.AUDIO),
            outPort("outR", "OUT R", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("speed", "SPEED", 0.5f, 2f, 1f, "x"),
            knob("dub", "DUB", 0f, 1f, 1f, steppedLabels = listOf("REPL", "DUB")),
            knob("arm", "ARM", 0f, 1f, 0f, steppedLabels = listOf("OFF", "ARMED")),
            knob("loop", "LOOP", 0f, 1f, 1f, steppedLabels = listOf("ONCE", "LOOP")),
            knob("gain", "GAIN", 0f, 1.5f, 1f)
        ),
        searchTags = listOf("record", "wav", "export", "cassette", "looper")
    ),
    RADIO(
        code = "RADIO",
        displayName = "Online & Shortwave Radio",
        category = ModuleCategory.SOURCES,
        hpWidth = 20,
        description = "Streams live internet radio stations into your Eurorack patch or switches to procedural shortwave/numbers-station signals offline.",
        ports = listOf(
            inPort("tuneCv", "TUNE CV", SignalKind.CV_MOD),
            outPort("outL", "OUT L", SignalKind.AUDIO),
            outPort("outR", "OUT R", SignalKind.AUDIO)
        ),
        params = listOf(
            knob(
                "station", "STATION", 0f, 7f, 0f,
                steppedLabels = listOf(
                    "SomaFM Groove", "SomaFM Drone", "SomaFM Deep", "SomaFM Space",
                    "SomaFM Defcon", "SW Numbers", "SW Morse", "Solar Static"
                )
            ),
            knob("play", "PWR", 0f, 1f, 1f, steppedLabels = listOf("STOP", "PLAY")),
            knob("noise", "STATIC", 0f, 1f, 0.12f),
            knob("gain", "GAIN", 0f, 1.5f, 0.9f)
        ),
        searchTags = listOf("stream", "somafm", "shoutcast", "shortwave")
    ),
    DRUM_VOICE(
        code = "DRUM:VOICE",
        displayName = "Analog Percussion Voice",
        category = ModuleCategory.SOURCES,
        hpWidth = 16,
        description = "CowRack exclusive multi-engine analog drum synth (Kick, Snare, Clap, Closed Hat, Open Hat, FM Tom, Metal Perc) with accent & pitch CV.",
        ports = listOf(
            inPort("trig", "TRIG", SignalKind.GATE_TRIG),
            inPort("acc", "ACC", SignalKind.CV_MOD),
            inPort("pitchCv", "PITCH", SignalKind.CV_PITCH),
            outPort("out", "OUT", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("model", "ENGINE", 0f, 6f, 0f, steppedLabels = listOf("KICK", "SNARE", "CLAP", "CHH", "OHH", "TOM", "METAL")),
            knob("tune", "TUNE", -24f, 24f, 0f, "st"),
            knob("decay", "DECAY", 0.03f, 1.8f, 0.35f, "s", logarithmic = true),
            knob("tone", "TONE", 0f, 1f, 0.55f),
            knob("snap", "PUNCH", 0f, 1f, 0.65f),
            knob("level", "LVL", 0f, 1.5f, 1f)
        ),
        searchTags = listOf("kick", "snare", "hat", "drums", "percussion", "808", "909"),
        isCowRackExclusive = true
    ),
    PLUCK(
        code = "PLUCK",
        displayName = "Physical Pluck & Modal",
        category = ModuleCategory.SOURCES,
        hpWidth = 18,
        description = "CowRack exclusive 8-voice polyphonic Karplus-Strong plucked string & 4-band Modal Resonator for organic strings, bells, and marimbas.",
        ports = listOf(
            inPort("pitch", "1V/O", SignalKind.CV_PITCH),
            inPort("strum", "STRUM", SignalKind.GATE_TRIG),
            inPort("excite", "EXCITE", SignalKind.AUDIO),
            inPort("structCv", "STR CV", SignalKind.CV_MOD),
            inPort("brightCv", "BRT CV", SignalKind.CV_MOD),
            outPort("outL", "OUT L", SignalKind.AUDIO),
            outPort("outR", "OUT R", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("engine", "MODEL", 0f, 1f, 0f, steppedLabels = listOf("STRING", "MODAL")),
            knob("structure", "STRUCT", 0f, 1f, 0.35f),
            knob("brightness", "BRIGHT", 0f, 1f, 0.65f),
            knob("damping", "DAMP", 0.05f, 0.99f, 0.78f),
            knob("position", "PICK", 0.05f, 0.95f, 0.25f),
            knob("gain", "GAIN", 0f, 1.5f, 0.95f)
        ),
        searchTags = listOf("karplus", "rings", "modal", "physical", "guitar", "bell", "poly"),
        isCowRackExclusive = true
    ),
    WT_VCO(
        code = "WT:VCO",
        displayName = "Morphing Wavetable VCO",
        category = ModuleCategory.SOURCES,
        hpWidth = 18,
        description = "CowRack exclusive 8-voice polyphonic wavetable oscillator with 8 morphing 16-frame banks, wavefolder, sub-osc, and custom WAV table import.",
        ports = listOf(
            inPort("pitch", "1V/O", SignalKind.CV_PITCH),
            inPort("posCv", "POS CV", SignalKind.CV_MOD),
            inPort("foldCv", "FOLD CV", SignalKind.CV_MOD),
            inPort("fm", "FM", SignalKind.CV_MOD),
            outPort("out", "OUT", SignalKind.AUDIO),
            outPort("sub", "SUB", SignalKind.AUDIO)
        ),
        params = listOf(
            knob(
                "bank", "BANK", 0f, 8f, 0f,
                steppedLabels = listOf("HARMONIC", "FORMANT", "ACID", "METAL", "ORGAN", "FOLD", "PWM", "CHOIR", "CUSTOM")
            ),
            knob("pos", "MORPH", 0f, 1f, 0.25f),
            knob("coarse", "FREQ", -24f, 24f, 0f, "st"),
            knob("fine", "FINE", -100f, 100f, 0f, "ct"),
            knob("fold", "FOLD", 0f, 1f, 0.15f),
            knob("subLvl", "SUB", 0f, 1f, 0.35f)
        ),
        searchTags = listOf("wavetable", "serum", "morph", "wavefolder", "poly"),
        isCowRackExclusive = true
    ),

    // ==================== SYNTHESIZERS (3) ====================
    SUPERSAW(
        code = "SUPERSAW",
        displayName = "Supersaw Synth",
        category = ModuleCategory.SYNTHS,
        hpWidth = 22,
        description = "Lush multi-oscillator detuned sawtooth synthesizer with per-stage CV-modulatable ADSR envelope and stereo spread.",
        ports = listOf(
            inPort("cv", "1V/O", SignalKind.CV_PITCH),
            inPort("gate", "GATE", SignalKind.GATE_TRIG),
            inPort("attCv", "ATT CV", SignalKind.CV_MOD),
            inPort("decCv", "DEC CV", SignalKind.CV_MOD),
            inPort("susCv", "SUS CV", SignalKind.CV_MOD),
            inPort("relCv", "REL CV", SignalKind.CV_MOD),
            outPort("outL", "OUT L", SignalKind.AUDIO),
            outPort("outR", "OUT R", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("waves", "WAVES", 1f, 9f, 7f, steppedLabels = (1..9).map { "$it" }),
            knob("detune", "DETUNE", 0f, 1f, 0.42f),
            knob("att", "ATT", 0.002f, 3f, 0.02f, "s", logarithmic = true),
            knob("dec", "DEC", 0.01f, 4f, 0.4f, "s", logarithmic = true),
            knob("sus", "SUS", 0f, 1f, 0.7f),
            knob("rel", "REL", 0.01f, 5f, 0.6f, "s", logarithmic = true),
            knob("gain", "GAIN", 0f, 1.5f, 0.85f)
        ),
        searchTags = listOf("trance", "jp8000", "saw", "lead", "pad")
    ),
    UNISON(
        code = "UNISON",
        displayName = "16-Voice Unison Super Synth",
        category = ModuleCategory.SYNTHS,
        hpWidth = 26,
        description = "Massive 16-voice configurable synth with independent voice waveforms, detune, stereo pan, SVF filter, Clone/Solo/Reset, and assignable CTRL modulation.",
        ports = listOf(
            inPort("pitch", "1V/O", SignalKind.CV_PITCH),
            inPort("gate", "GATE", SignalKind.GATE_TRIG),
            inPort("ctrl", "CTRL", SignalKind.CV_MOD),
            outPort("outL", "OUT L", SignalKind.AUDIO),
            outPort("outR", "OUT R", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("voices", "VOICES", 1f, 16f, 8f, steppedLabels = (1..16).map { "$it" }),
            knob("detune", "DETUNE", 0f, 1f, 0.35f),
            knob("spread", "PAN SPD", 0f, 1f, 0.85f),
            knob("wave", "WAVE", 0f, 3f, 2f, steppedLabels = listOf("SIN", "TRI", "SAW", "PLS")),
            knob("cutoff", "CUTOFF", 80f, 16000f, 4200f, "Hz", logarithmic = true),
            knob("res", "RES", 0f, 0.95f, 0.25f),
            knob("att", "ATT", 0.002f, 2f, 0.02f, "s", logarithmic = true),
            knob("rel", "REL", 0.01f, 4f, 0.45f, "s", logarithmic = true),
            knob("ctrlPitch", "M>PTCH", -1f, 1f, 0f),
            knob("ctrlCut", "M>CUT", -1f, 1f, 0.5f),
            knob("gain", "GAIN", 0f, 1.5f, 0.8f)
        ),
        searchTags = listOf("16 voice", "super", "bass", "pad", "unison")
    ),
    FM_OP(
        code = "FM:OP",
        displayName = "2-Op FM/PM Voice",
        category = ModuleCategory.SYNTHS,
        hpWidth = 16,
        description = "CowRack exclusive crisp 2-operator phase-modulation synth with harmonic ratio, index modulation, feedback, and internal percussive decay envelope.",
        ports = listOf(
            inPort("pitch", "1V/O", SignalKind.CV_PITCH),
            inPort("gate", "GATE", SignalKind.GATE_TRIG),
            inPort("idxCv", "IDX CV", SignalKind.CV_MOD),
            inPort("ratioCv", "RAT CV", SignalKind.CV_MOD),
            outPort("out", "OUT", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("ratio", "RATIO", 0.25f, 8f, 2f),
            knob("index", "INDEX", 0f, 8f, 2.2f),
            knob("feedback", "FDBK", 0f, 1.2f, 0.15f),
            knob("decay", "DECAY", 0.02f, 3f, 0.45f, "s", logarithmic = true),
            knob("modEnv", "MOD ENV", 0f, 1f, 0.65f),
            knob("level", "LVL", 0f, 1.2f, 0.85f)
        ),
        searchTags = listOf("fm", "dx", "bell", "clang", "bass", "west coast"),
        isCowRackExclusive = true
    ),

    // ==================== CLOCKS & LOGIC (5) ====================
    CLOCK(
        code = "CLOCK",
        displayName = "6-Ch Master Clock",
        category = ModuleCategory.CLOCKS,
        hpWidth = 20,
        description = "High-precision phase-locked 6-output clock generator with global BPM, Swing, Run/Stop toggle, Synch reset, and external clock follower.",
        ports = listOf(
            inPort("extClk", "EXT CLK", SignalKind.GATE_TRIG),
            inPort("synchIn", "SYNCH", SignalKind.GATE_TRIG),
            inPort("runIn", "RUN CV", SignalKind.GATE_TRIG),
            outPort("clk1", "CLK 1", SignalKind.GATE_TRIG),
            outPort("clk2", "CLK 2", SignalKind.GATE_TRIG),
            outPort("clk3", "CLK 3", SignalKind.GATE_TRIG),
            outPort("clk4", "CLK 4", SignalKind.GATE_TRIG),
            outPort("clk5", "CLK 5", SignalKind.GATE_TRIG),
            outPort("clk6", "CLK 6", SignalKind.GATE_TRIG),
            outPort("resetOut", "RST", SignalKind.GATE_TRIG)
        ),
        params = listOf(
            knob("bpm", "BPM", 30f, 260f, 124f, "bpm"),
            knob("run", "RUN", 0f, 1f, 1f, steppedLabels = listOf("STOP", "RUN")),
            knob("swing", "SWING", 0f, 0.7f, 0f),
            knob("div1", "C1 MULT", 0f, 8f, 4f, steppedLabels = listOf("/8", "/4", "/2", "x1", "x2", "x3", "x4", "x6", "x8")),
            knob("div2", "C2 MULT", 0f, 8f, 3f, steppedLabels = listOf("/8", "/4", "/2", "x1", "x2", "x3", "x4", "x6", "x8")),
            knob("div3", "C3 MULT", 0f, 8f, 2f, steppedLabels = listOf("/8", "/4", "/2", "x1", "x2", "x3", "x4", "x6", "x8")),
            knob("div4", "C4 MULT", 0f, 8f, 5f, steppedLabels = listOf("/8", "/4", "/2", "x1", "x2", "x3", "x4", "x6", "x8")),
            knob("div5", "C5 MULT", 0f, 8f, 6f, steppedLabels = listOf("/8", "/4", "/2", "x1", "x2", "x3", "x4", "x6", "x8")),
            knob("div6", "C6 MULT", 0f, 8f, 1f, steppedLabels = listOf("/8", "/4", "/2", "x1", "x2", "x3", "x4", "x6", "x8"))
        ),
        searchTags = listOf("tempo", "bpm", "sync", "pulse", "transport")
    ),
    BINARY(
        code = "BINARY",
        displayName = "Binary Clock Divider",
        category = ModuleCategory.CLOCKS,
        hpWidth = 12,
        description = "6-bit binary counter dividing the incoming clock by /2, /4, /8, /16, /32, and /64.",
        ports = listOf(
            inPort("clk", "CLOCK", SignalKind.GATE_TRIG),
            inPort("reset", "RST", SignalKind.GATE_TRIG),
            outPort("b1", "BIT /2", SignalKind.GATE_TRIG),
            outPort("b2", "BIT /4", SignalKind.GATE_TRIG),
            outPort("b3", "BIT /8", SignalKind.GATE_TRIG),
            outPort("b4", "BIT /16", SignalKind.GATE_TRIG),
            outPort("b5", "BIT /32", SignalKind.GATE_TRIG),
            outPort("b6", "BIT /64", SignalKind.GATE_TRIG)
        ),
        params = listOf(
            knob("mode", "MODE", 0f, 1f, 0f, steppedLabels = listOf("TRIG", "GATE"))
        ),
        searchTags = listOf("divider", "polyrhythm", "counter")
    ),
    CHANCE(
        code = "CHANCE",
        displayName = "4-Ch Bernoulli Chance",
        category = ModuleCategory.CLOCKS,
        hpWidth = 18,
        description = "Four isolated probabilistic routers tossing incoming clocks between Output A and Output B according to slider + CV probability.",
        ports = listOf(
            inPort("in1", "IN 1", SignalKind.GATE_TRIG), inPort("cv1", "CV 1", SignalKind.CV_MOD),
            outPort("a1", "1A", SignalKind.GATE_TRIG), outPort("b1", "1B", SignalKind.GATE_TRIG),
            inPort("in2", "IN 2", SignalKind.GATE_TRIG), inPort("cv2", "CV 2", SignalKind.CV_MOD),
            outPort("a2", "2A", SignalKind.GATE_TRIG), outPort("b2", "2B", SignalKind.GATE_TRIG),
            inPort("in3", "IN 3", SignalKind.GATE_TRIG), inPort("cv3", "CV 3", SignalKind.CV_MOD),
            outPort("a3", "3A", SignalKind.GATE_TRIG), outPort("b3", "3B", SignalKind.GATE_TRIG),
            inPort("in4", "IN 4", SignalKind.GATE_TRIG), inPort("cv4", "CV 4", SignalKind.CV_MOD),
            outPort("a4", "4A", SignalKind.GATE_TRIG), outPort("b4", "4B", SignalKind.GATE_TRIG)
        ),
        params = listOf(
            knob("p1", "PROB 1", 0f, 1f, 0.5f),
            knob("p2", "PROB 2", 0f, 1f, 0.5f),
            knob("p3", "PROB 3", 0f, 1f, 0.5f),
            knob("p4", "PROB 4", 0f, 1f, 0.5f)
        ),
        searchTags = listOf("probability", "branches", "random", "generative")
    ),
    LOGIC(
        code = "LOGIC",
        displayName = "Boolean Logic Gates",
        category = ModuleCategory.CLOCKS,
        hpWidth = 16,
        description = "Dual NOT inverters plus two 3-input AND/OR/XOR Boolean logic banks (automatically ignores unpatched jacks).",
        ports = listOf(
            inPort("a1", "A1", SignalKind.GATE_TRIG),
            inPort("a2", "A2", SignalKind.GATE_TRIG),
            inPort("a3", "A3", SignalKind.GATE_TRIG),
            outPort("aAnd", "A AND", SignalKind.GATE_TRIG),
            outPort("aOr", "A OR", SignalKind.GATE_TRIG),
            outPort("aXor", "A XOR", SignalKind.GATE_TRIG),
            inPort("b1", "B1", SignalKind.GATE_TRIG),
            inPort("b2", "B2", SignalKind.GATE_TRIG),
            inPort("b3", "B3", SignalKind.GATE_TRIG),
            outPort("bAnd", "B AND", SignalKind.GATE_TRIG),
            outPort("bOr", "B OR", SignalKind.GATE_TRIG),
            outPort("bXor", "B XOR", SignalKind.GATE_TRIG),
            inPort("n1", "NOT 1", SignalKind.GATE_TRIG),
            outPort("n1Out", "!1", SignalKind.GATE_TRIG),
            inPort("n2", "NOT 2", SignalKind.GATE_TRIG),
            outPort("n2Out", "!2", SignalKind.GATE_TRIG)
        ),
        params = emptyList(),
        searchTags = listOf("and", "or", "xor", "not", "boolean")
    ),
    EUCLID(
        code = "EUCLID",
        displayName = "4-Ch Euclidean Rhythm",
        category = ModuleCategory.CLOCKS,
        hpWidth = 20,
        description = "CowRack exclusive 4-channel Bjorklund Euclidean rhythm generator with radial step rings, length, fills, and rotation.",
        ports = listOf(
            inPort("clk", "CLOCK", SignalKind.GATE_TRIG),
            inPort("reset", "RST", SignalKind.GATE_TRIG),
            outPort("out1", "CH 1", SignalKind.GATE_TRIG),
            outPort("out2", "CH 2", SignalKind.GATE_TRIG),
            outPort("out3", "CH 3", SignalKind.GATE_TRIG),
            outPort("out4", "CH 4", SignalKind.GATE_TRIG)
        ),
        params = listOf(
            knob("s1", "LEN 1", 1f, 16f, 16f), knob("f1", "HIT 1", 0f, 16f, 4f), knob("r1", "ROT 1", 0f, 15f, 0f),
            knob("s2", "LEN 2", 1f, 16f, 16f), knob("f2", "HIT 2", 0f, 16f, 5f), knob("r2", "ROT 2", 0f, 15f, 2f),
            knob("s3", "LEN 3", 1f, 16f, 12f), knob("f3", "HIT 3", 0f, 16f, 7f), knob("r3", "ROT 3", 0f, 15f, 0f),
            knob("s4", "LEN 4", 1f, 16f, 8f), knob("f4", "HIT 4", 0f, 16f, 3f), knob("r4", "ROT 4", 0f, 15f, 1f)
        ),
        searchTags = listOf("euclidean", "polyrhythm", "bjorklund", "drums"),
        isCowRackExclusive = true
    ),

    // ==================== SEQUENCERS (10) ====================
    SEQ_STEP(
        code = "SEQ:STEP",
        displayName = "8-Step Melodic Seq",
        category = ModuleCategory.SEQUENCERS,
        hpWidth = 22,
        description = "Classic 8-step melodic CV + Gate sequencer with per-step note knobs, gate toggles, step length, and direction modes.",
        ports = listOf(
            inPort("clk", "CLOCK", SignalKind.GATE_TRIG),
            inPort("reset", "RST", SignalKind.GATE_TRIG),
            outPort("cv", "CV", SignalKind.CV_PITCH),
            outPort("gate", "GATE", SignalKind.GATE_TRIG)
        ),
        params = listOf(
            knob("length", "STEPS", 1f, 8f, 8f),
            knob("dir", "DIR", 0f, 3f, 0f, steppedLabels = listOf("FWD", "REV", "PING", "RND")),
            knob("gateLen", "GATE %", 0.1f, 0.95f, 0.55f)
        ),
        searchTags = listOf("step", "melody", "8 step")
    ),
    SEQ_DRUM(
        code = "SEQ:DRUM",
        displayName = "8x16 Drum Pattern Seq",
        category = ModuleCategory.SEQUENCERS,
        hpWidth = 26,
        description = "8-track by 16-step tactile rhythm sequencer outputting eight independent trigger channels.",
        ports = listOf(
            inPort("clk", "CLOCK", SignalKind.GATE_TRIG),
            inPort("reset", "RST", SignalKind.GATE_TRIG),
            outPort("t1", "TR 1", SignalKind.GATE_TRIG),
            outPort("t2", "TR 2", SignalKind.GATE_TRIG),
            outPort("t3", "TR 3", SignalKind.GATE_TRIG),
            outPort("t4", "TR 4", SignalKind.GATE_TRIG),
            outPort("t5", "TR 5", SignalKind.GATE_TRIG),
            outPort("t6", "TR 6", SignalKind.GATE_TRIG),
            outPort("t7", "TR 7", SignalKind.GATE_TRIG),
            outPort("t8", "TR 8", SignalKind.GATE_TRIG)
        ),
        params = listOf(
            knob("length", "STEPS", 1f, 16f, 16f),
            knob("gateLen", "PULSE", 0.05f, 0.8f, 0.2f)
        ),
        searchTags = listOf("rhythm", "beat", "16 step", "trigger")
    ),
    SEQ_CHORD(
        code = "SEQ:CHORD",
        displayName = "Polyphonic Chord Seq",
        category = ModuleCategory.SEQUENCERS,
        hpWidth = 22,
        description = "8-step polyphonic chord progression sequencer outputting 4 voice 1V/oct CV channels and a master Gate.",
        ports = listOf(
            inPort("clk", "CLOCK", SignalKind.GATE_TRIG),
            inPort("reset", "RST", SignalKind.GATE_TRIG),
            outPort("cv1", "CV 1", SignalKind.CV_PITCH),
            outPort("cv2", "CV 2", SignalKind.CV_PITCH),
            outPort("cv3", "CV 3", SignalKind.CV_PITCH),
            outPort("cv4", "CV 4", SignalKind.CV_PITCH),
            outPort("gate", "GATE", SignalKind.GATE_TRIG)
        ),
        params = listOf(
            knob("length", "STEPS", 1f, 8f, 4f),
            knob("octave", "OCT", 2f, 5f, 3f),
            knob("gateLen", "GATE %", 0.1f, 0.98f, 0.8f)
        ),
        searchTags = listOf("chords", "progression", "polyphonic")
    ),
    SEQ_GRID(
        code = "SEQ:GRID",
        displayName = "8x8 Matrix Walker",
        category = ModuleCategory.SEQUENCERS,
        hpWidth = 22,
        description = "8x8 generative matrix where an active cell walker triggers musical notes and modulation CV on populated pads.",
        ports = listOf(
            inPort("clk", "CLOCK", SignalKind.GATE_TRIG),
            inPort("reset", "RST", SignalKind.GATE_TRIG),
            outPort("cvX", "CV X", SignalKind.CV_PITCH),
            outPort("cvY", "CV Y", SignalKind.CV_MOD),
            outPort("gate", "GATE", SignalKind.GATE_TRIG)
        ),
        params = listOf(
            knob("walkMode", "WALK", 0f, 3f, 0f, steppedLabels = listOf("SCAN", "SNAKE", "BOUNCE", "DRUNK")),
            knob("octave", "OCT", 2f, 6f, 4f)
        ),
        searchTags = listOf("matrix", "grid", "generative")
    ),
    SEQ_ROLL(
        code = "SEQ:ROLL",
        displayName = "Piano Roll Sequencer",
        category = ModuleCategory.SEQUENCERS,
        hpWidth = 26,
        description = "Interactive scrolling piano-roll sequencer with 16 steps across a chromatic octave + velocity gate output.",
        ports = listOf(
            inPort("clk", "CLOCK", SignalKind.GATE_TRIG),
            inPort("reset", "RST", SignalKind.GATE_TRIG),
            outPort("cv", "CV", SignalKind.CV_PITCH),
            outPort("gate", "GATE", SignalKind.GATE_TRIG)
        ),
        params = listOf(
            knob("length", "STEPS", 4f, 16f, 16f),
            knob("octave", "OCT", 1f, 6f, 3f),
            knob("gateLen", "GATE %", 0.1f, 0.98f, 0.6f)
        ),
        searchTags = listOf("piano roll", "daw", "notes")
    ),
    SEQ_RAND(
        code = "SEQ:RAND",
        displayName = "Turing Random Seq",
        category = ModuleCategory.SEQUENCERS,
        hpWidth = 18,
        description = "Lockable shift-register Turing machine creating evolving or locked repeating random melodies and gates.",
        ports = listOf(
            inPort("clk", "CLOCK", SignalKind.GATE_TRIG),
            inPort("lockCv", "LOCK CV", SignalKind.CV_MOD),
            outPort("cv", "CV", SignalKind.CV_PITCH),
            outPort("gate", "GATE", SignalKind.GATE_TRIG)
        ),
        params = listOf(
            knob("lock", "LOCK", 0f, 1f, 0.7f),
            knob("length", "LOOP LEN", 2f, 16f, 8f),
            knob("range", "RANGE", 0.25f, 3f, 1.5f, "oct"),
            knob("density", "DENSITY", 0.1f, 1f, 0.7f)
        ),
        searchTags = listOf("turing machine", "generative", "random")
    ),
    SEQ_FISH(
        code = "SEQ:FISH",
        displayName = "Aquarium Physics Seq",
        category = ModuleCategory.SEQUENCERS,
        hpWidth = 24,
        description = "Iconic Hexen-inspired living aquarium where swimming fish represent musical notes and trigger CV/Gate whenever crossing the beam.",
        ports = listOf(
            inPort("clk", "CLOCK", SignalKind.GATE_TRIG),
            outPort("cv", "CV", SignalKind.CV_PITCH),
            outPort("gate", "GATE", SignalKind.GATE_TRIG),
            outPort("xCv", "SWIM X", SignalKind.CV_MOD)
        ),
        params = listOf(
            knob("fishCount", "FISH", 2f, 10f, 6f),
            knob("speed", "SWIM SPD", 0.2f, 2.5f, 1f, "x"),
            knob("octave", "OCT", 2f, 6f, 4f),
            knob("mode", "TRIG", 0f, 1f, 0f, steppedLabels = listOf("BEAM", "CLOCK"))
        ),
        searchTags = listOf("fish", "aquarium", "ambient", "generative", "organic")
    ),
    SEQ_LOTTO(
        code = "SEQ:LOTTO",
        displayName = "Lotto Drum Physics Seq",
        category = ModuleCategory.SEQUENCERS,
        hpWidth = 22,
        description = "Electro-mechanical lottery tumbler sequencer spinning pitched numbered balls and dropping random notes on clock.",
        ports = listOf(
            inPort("clk", "CLOCK", SignalKind.GATE_TRIG),
            outPort("cv", "CV", SignalKind.CV_PITCH),
            outPort("gate", "GATE", SignalKind.GATE_TRIG),
            outPort("vel", "BOUNCE", SignalKind.CV_MOD)
        ),
        params = listOf(
            knob("spin", "SPIN", 0.2f, 3f, 1.1f, "x"),
            knob("balls", "BALLS", 4f, 16f, 10f),
            knob("octave", "OCT", 2f, 6f, 3f)
        ),
        searchTags = listOf("lotto", "balls", "tumbler", "random")
    ),
    SEQ_TECH(
        code = "SEQ:TECH",
        displayName = "303 Acid Sequencer",
        category = ModuleCategory.SEQUENCERS,
        hpWidth = 26,
        description = "16-step TB-303 style techno sequencer with per-step Note, Octave shift, Accent, Slide/Glide, and Gate.",
        ports = listOf(
            inPort("clk", "CLOCK", SignalKind.GATE_TRIG),
            inPort("reset", "RST", SignalKind.GATE_TRIG),
            outPort("cv", "CV", SignalKind.CV_PITCH),
            outPort("gate", "GATE", SignalKind.GATE_TRIG),
            outPort("accent", "ACCENT", SignalKind.CV_MOD)
        ),
        params = listOf(
            knob("length", "STEPS", 1f, 16f, 16f),
            knob("slideTime", "SLIDE", 0.01f, 0.25f, 0.075f, "s"),
            knob("octave", "BASE OCT", 1f, 5f, 2f),
            knob("gateLen", "GATE %", 0.1f, 0.9f, 0.52f)
        ),
        searchTags = listOf("acid", "303", "bassline", "slide", "accent", "techno")
    ),
    SEQ_TWEAK(
        code = "SEQ:TWEAK",
        displayName = "4-Lane CV Mod Sequencer",
        category = ModuleCategory.SEQUENCERS,
        hpWidth = 22,
        description = "Four independent 16-step modulation CV automation lanes with adjustable smoothing for filter sweeps and FX motion.",
        ports = listOf(
            inPort("clk", "CLOCK", SignalKind.GATE_TRIG),
            inPort("reset", "RST", SignalKind.GATE_TRIG),
            outPort("cv1", "LANE 1", SignalKind.CV_MOD),
            outPort("cv2", "LANE 2", SignalKind.CV_MOD),
            outPort("cv3", "LANE 3", SignalKind.CV_MOD),
            outPort("cv4", "LANE 4", SignalKind.CV_MOD)
        ),
        params = listOf(
            knob("length", "STEPS", 1f, 16f, 16f),
            knob("smooth", "SMOOTH", 0f, 0.3f, 0.04f, "s")
        ),
        searchTags = listOf("automation", "modulation", "lanes", "cv")
    ),

    // ==================== UTILITIES (14) ====================
    VCF(
        code = "VCF",
        displayName = "ZDF Resonant Filter",
        category = ModuleCategory.UTILITIES,
        hpWidth = 16,
        description = "Zero-Delay Feedback State-Variable Filter with warm drive and simultaneous Low-Pass, Band-Pass, High-Pass, and Notch outputs.",
        ports = listOf(
            inPort("in", "IN", SignalKind.AUDIO),
            inPort("cutCv", "CUT CV", SignalKind.CV_MOD),
            inPort("resCv", "RES CV", SignalKind.CV_MOD),
            outPort("lp", "LP", SignalKind.AUDIO),
            outPort("bp", "BP", SignalKind.AUDIO),
            outPort("hp", "HP", SignalKind.AUDIO),
            outPort("notch", "NOTCH", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("cutoff", "CUTOFF", 25f, 18000f, 1400f, "Hz", logarithmic = true),
            knob("res", "RES", 0f, 0.97f, 0.32f),
            knob("cvAmt", "CV AMT", -1f, 1f, 0.65f),
            knob("drive", "DRIVE", 1f, 4f, 1.2f, "x")
        ),
        searchTags = listOf("filter", "lowpass", "highpass", "bandpass", "resonance", "acid")
    ),
    VCA(
        code = "VCA",
        displayName = "Dual Linear/Exp VCA",
        category = ModuleCategory.UTILITIES,
        hpWidth = 14,
        description = "Dual precision voltage-controlled amplifier with Linear-to-Exponential response curve, bias level, and summed mix output.",
        ports = listOf(
            inPort("in1", "IN 1", SignalKind.AUDIO),
            inPort("cv1", "CV 1", SignalKind.CV_MOD),
            outPort("out1", "OUT 1", SignalKind.AUDIO),
            inPort("in2", "IN 2", SignalKind.AUDIO),
            inPort("cv2", "CV 2", SignalKind.CV_MOD),
            outPort("out2", "OUT 2", SignalKind.AUDIO),
            outPort("mix", "MIX", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("lvl1", "LVL 1", 0f, 1.5f, 1f),
            knob("bias1", "BIAS 1", 0f, 1f, 0f),
            knob("lvl2", "LVL 2", 0f, 1.5f, 1f),
            knob("bias2", "BIAS 2", 0f, 1f, 0f),
            knob("curve", "EXP", 0f, 1f, 0.6f)
        ),
        searchTags = listOf("amplifier", "gain", "volume", "amplitude")
    ),
    ENV(
        code = "ENV",
        displayName = "ADSR Envelope Generator",
        category = ModuleCategory.UTILITIES,
        hpWidth = 16,
        description = "Punchy ADSR contour generator with optional exponential decay, cycle loop mode, inverted output, and End-of-Cycle trigger.",
        ports = listOf(
            inPort("gate", "GATE", SignalKind.GATE_TRIG),
            inPort("retrig", "TRIG", SignalKind.GATE_TRIG),
            outPort("env", "ENV", SignalKind.CV_MOD),
            outPort("inv", "INV", SignalKind.CV_MOD),
            outPort("eoc", "EOC", SignalKind.GATE_TRIG)
        ),
        params = listOf(
            knob("att", "ATT", 0.001f, 4f, 0.01f, "s", logarithmic = true),
            knob("dec", "DEC", 0.005f, 6f, 0.35f, "s", logarithmic = true),
            knob("sus", "SUS", 0f, 1f, 0.45f),
            knob("rel", "REL", 0.005f, 6f, 0.4f, "s", logarithmic = true),
            knob("expDecay", "CURVE", 0f, 1f, 1f, steppedLabels = listOf("LIN", "EXP")),
            knob("loop", "LOOP", 0f, 1f, 0f, steppedLabels = listOf("ADSR", "CYCLE"))
        ),
        searchTags = listOf("adsr", "envelope", "contour")
    ),
    LFO(
        code = "LFO",
        displayName = "Quad-Wave LFO",
        category = ModuleCategory.UTILITIES,
        hpWidth = 14,
        description = "Multi-waveform low-frequency oscillator outputting Sine, Triangle, Saw, Square, and Stepped S&H simultaneously.",
        ports = listOf(
            inPort("rateCv", "RATE CV", SignalKind.CV_MOD),
            inPort("reset", "SYNC", SignalKind.GATE_TRIG),
            outPort("sin", "SIN", SignalKind.CV_MOD),
            outPort("tri", "TRI", SignalKind.CV_MOD),
            outPort("saw", "SAW", SignalKind.CV_MOD),
            outPort("sqr", "SQR", SignalKind.CV_MOD),
            outPort("sh", "S&H", SignalKind.CV_MOD)
        ),
        params = listOf(
            knob("rate", "RATE", 0.03f, 35f, 1.4f, "Hz", logarithmic = true),
            knob("depth", "DEPTH", 0f, 5f, 5f, "V"),
            knob("bipolar", "RANGE", 0f, 1f, 1f, steppedLabels = listOf("0..+5V", "±5V"))
        ),
        searchTags = listOf("modulation", "vibrato", "tremolo", "wobble")
    ),
    ATT(
        code = "ATT",
        displayName = "Quad Attenuverter",
        category = ModuleCategory.UTILITIES,
        hpWidth = 14,
        description = "Four bipolar attenuverters with independent gain (-2x to +2x) and DC bias offset (-5V to +5V).",
        ports = listOf(
            inPort("in1", "IN 1", SignalKind.CV_MOD), outPort("out1", "OUT 1", SignalKind.CV_MOD),
            inPort("in2", "IN 2", SignalKind.CV_MOD), outPort("out2", "OUT 2", SignalKind.CV_MOD),
            inPort("in3", "IN 3", SignalKind.CV_MOD), outPort("out3", "OUT 3", SignalKind.CV_MOD),
            inPort("in4", "IN 4", SignalKind.CV_MOD), outPort("out4", "OUT 4", SignalKind.CV_MOD)
        ),
        params = listOf(
            knob("g1", "GAIN 1", -2f, 2f, 1f, "x"), knob("o1", "OFF 1", -5f, 5f, 0f, "V"),
            knob("g2", "GAIN 2", -2f, 2f, 1f, "x"), knob("o2", "OFF 2", -5f, 5f, 0f, "V"),
            knob("g3", "GAIN 3", -2f, 2f, 1f, "x"), knob("o3", "OFF 3", -5f, 5f, 0f, "V"),
            knob("g4", "GAIN 4", -2f, 2f, 1f, "x"), knob("o4", "OFF 4", -5f, 5f, 0f, "V")
        ),
        searchTags = listOf("attenuator", "offset", "invert", "scale")
    ),
    FLW(
        code = "FLW",
        displayName = "Envelope Follower",
        category = ModuleCategory.UTILITIES,
        hpWidth = 12,
        description = "Extracts smooth dynamics CV and threshold gate triggers from any incoming audio signal.",
        ports = listOf(
            inPort("in", "AUDIO", SignalKind.AUDIO),
            outPort("env", "ENV CV", SignalKind.CV_MOD),
            outPort("gate", "TRIG", SignalKind.GATE_TRIG)
        ),
        params = listOf(
            knob("gain", "SENS", 0.2f, 6f, 1.5f, "x"),
            knob("att", "ATT", 0.001f, 0.5f, 0.01f, "s"),
            knob("rel", "REL", 0.01f, 1.5f, 0.12f, "s"),
            knob("thresh", "THR", 0.1f, 4f, 1f, "V")
        ),
        searchTags = listOf("sidechain", "ducking", "dynamics", "follower")
    ),
    HOLD(
        code = "HOLD",
        displayName = "Dual Sample & Hold",
        category = ModuleCategory.UTILITIES,
        hpWidth = 14,
        description = "Dual Sample & Hold circuits (Ch 1 normalled to internal random noise if left unpatched for instant stepped randomness).",
        ports = listOf(
            inPort("in1", "IN 1", SignalKind.CV_MOD),
            inPort("trig1", "CLK 1", SignalKind.GATE_TRIG),
            outPort("out1", "OUT 1", SignalKind.CV_MOD),
            inPort("in2", "IN 2", SignalKind.CV_MOD),
            inPort("trig2", "CLK 2", SignalKind.GATE_TRIG),
            outPort("out2", "OUT 2", SignalKind.CV_MOD)
        ),
        params = listOf(
            knob("slew", "GLIDE", 0f, 0.2f, 0f, "s")
        ),
        searchTags = listOf("sample and hold", "random", "stepped")
    ),
    MUX(
        code = "MUX",
        displayName = "4-Channel Switch / Mux",
        category = ModuleCategory.UTILITIES,
        hpWidth = 14,
        description = "Sequential & CV-addressable 4-to-1 multiplexer switching between four inputs on clock pulses or CV.",
        ports = listOf(
            inPort("in1", "IN 1", SignalKind.CV_MOD),
            inPort("in2", "IN 2", SignalKind.CV_MOD),
            inPort("in3", "IN 3", SignalKind.CV_MOD),
            inPort("in4", "IN 4", SignalKind.CV_MOD),
            inPort("clk", "STEP", SignalKind.GATE_TRIG),
            inPort("selCv", "SEL CV", SignalKind.CV_MOD),
            inPort("reset", "RST", SignalKind.GATE_TRIG),
            outPort("out", "OUT", SignalKind.CV_MOD)
        ),
        params = listOf(
            knob("steps", "CHANS", 2f, 4f, 4f),
            knob("manual", "SELECT", 1f, 4f, 1f)
        ),
        searchTags = listOf("sequential switch", "router", "multiplexer")
    ),
    LIM(
        code = "LIM",
        displayName = "Stereo Brickwall Limiter",
        category = ModuleCategory.UTILITIES,
        hpWidth = 12,
        description = "Smooth stereo signal ceiling limiter & peak guard preventing clipping in wild self-oscillating patches.",
        ports = listOf(
            inPort("inL", "IN L", SignalKind.AUDIO),
            inPort("inR", "IN R", SignalKind.AUDIO),
            outPort("outL", "OUT L", SignalKind.AUDIO),
            outPort("outR", "OUT R", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("thresh", "CEIL", 0.5f, 5f, 4.2f, "V"),
            knob("makeup", "DRIVE", 0.5f, 3f, 1f, "x"),
            knob("mode", "KNEE", 0f, 1f, 0f, steppedLabels = listOf("SOFT", "HARD"))
        ),
        searchTags = listOf("compressor", "clamp", "maximizer")
    ),
    QUANT(
        code = "QUANT",
        displayName = "Dual Scale Quantizer",
        category = ModuleCategory.UTILITIES,
        hpWidth = 18,
        description = "Dual-channel 1V/oct pitch quantizer with 10 musical scales, custom interactive 12-semitone keyboard mask, and change trigger output.",
        ports = listOf(
            inPort("in1", "IN 1", SignalKind.CV_PITCH),
            outPort("out1", "OUT 1", SignalKind.CV_PITCH),
            outPort("trig1", "TRIG 1", SignalKind.GATE_TRIG),
            inPort("in2", "IN 2", SignalKind.CV_PITCH),
            outPort("out2", "OUT 2", SignalKind.CV_PITCH)
        ),
        params = listOf(
            knob(
                "scale", "SCALE", 0f, 9f, 2f,
                steppedLabels = listOf(
                    "CHROM", "MAJOR", "MINOR", "DORIAN", "PHRYG",
                    "LYDIAN", "MIXOL", "MAJ PEN", "MIN PEN", "BLUES"
                )
            ),
            knob("root", "ROOT", 0f, 11f, 0f, steppedLabels = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")),
            knob("octave", "SHIFT", -3f, 3f, 0f, "oct")
        ),
        searchTags = listOf("scale", "pitch", "snap", "tune", "quantize")
    ),
    SOL(
        code = "SOL",
        displayName = "Solfeggio Quantizer",
        category = ModuleCategory.UTILITIES,
        hpWidth = 16,
        description = "Quantizes incoming CV to the nine classic Solfeggio tuning frequencies (174, 285, 396, 417, 528, 639, 741, 852, 963 Hz).",
        ports = listOf(
            inPort("in", "IN", SignalKind.CV_PITCH),
            outPort("out", "OUT", SignalKind.CV_PITCH),
            outPort("trig", "TRIG", SignalKind.GATE_TRIG)
        ),
        params = listOf(
            knob("octave", "OCT", -2f, 2f, 0f, "oct")
        ),
        searchTags = listOf("solfeggio", "528hz", "432", "healing", "meditation")
    ),
    SLW(
        code = "SLW",
        displayName = "Dual Slew / Portamento",
        category = ModuleCategory.UTILITIES,
        hpWidth = 14,
        description = "Dual voltage-controlled slew rate limiter for smooth portamento glides and attack/release CV shaping.",
        ports = listOf(
            inPort("in1", "IN 1", SignalKind.CV_PITCH), outPort("out1", "OUT 1", SignalKind.CV_PITCH),
            inPort("in2", "IN 2", SignalKind.CV_MOD), outPort("out2", "OUT 2", SignalKind.CV_MOD)
        ),
        params = listOf(
            knob("rise1", "RISE 1", 0f, 2f, 0.06f, "s"),
            knob("fall1", "FALL 1", 0f, 2f, 0.06f, "s"),
            knob("rise2", "RISE 2", 0f, 2f, 0.1f, "s"),
            knob("fall2", "FALL 2", 0f, 2f, 0.25f, "s")
        ),
        searchTags = listOf("glide", "portamento", "lag", "smooth")
    ),
    SPL(
        code = "SPL",
        displayName = "Buffered 1-to-4 Splitter",
        category = ModuleCategory.UTILITIES,
        hpWidth = 10,
        description = "Precision buffered 1-to-4 signal splitter (plus bonus 1-to-2 bank) keeping patch routing clean and readable.",
        ports = listOf(
            inPort("in1", "IN A", SignalKind.CV_MOD),
            outPort("o1", "A 1", SignalKind.CV_MOD),
            outPort("o2", "A 2", SignalKind.CV_MOD),
            outPort("o3", "A 3", SignalKind.CV_MOD),
            outPort("o4", "A 4", SignalKind.CV_MOD),
            inPort("in2", "IN B", SignalKind.CV_MOD),
            outPort("b1", "B 1", SignalKind.CV_MOD),
            outPort("b2", "B 2", SignalKind.CV_MOD)
        ),
        params = emptyList(),
        searchTags = listOf("mult", "multiple", "splitter", "copy")
    ),
    TRANS(
        code = "TRANS",
        displayName = "Precision Transpose",
        category = ModuleCategory.UTILITIES,
        hpWidth = 12,
        description = "Shifts 1V/oct pitch CV by exact octaves, semitones, and cents.",
        ports = listOf(
            inPort("in", "1V/O", SignalKind.CV_PITCH),
            inPort("cv", "OFFSET", SignalKind.CV_MOD),
            outPort("out", "OUT", SignalKind.CV_PITCH)
        ),
        params = listOf(
            knob("oct", "OCTAVE", -4f, 4f, 0f, "oct"),
            knob("semi", "SEMI", -12f, 12f, 0f, "st"),
            knob("fine", "FINE", -50f, 50f, 0f, "ct")
        ),
        searchTags = listOf("octave", "pitch shift", "transpose")
    ),
    MATHS(
        code = "MATHS",
        displayName = "Dual Function & Logic",
        category = ModuleCategory.UTILITIES,
        hpWidth = 20,
        description = "CowRack exclusive West-Coast dual Rise/Fall function generator (CH1/CH4), dual attenuverters (CH2/CH3), and analog SUM, INV, OR/MAX, AND/MIN, EOC/EOR logic.",
        ports = listOf(
            inPort("in1", "IN 1", SignalKind.CV_MOD),
            inPort("trig1", "TRG 1", SignalKind.GATE_TRIG),
            inPort("in2", "IN 2", SignalKind.CV_MOD),
            inPort("in3", "IN 3", SignalKind.CV_MOD),
            inPort("in4", "IN 4", SignalKind.CV_MOD),
            inPort("trig4", "TRG 4", SignalKind.GATE_TRIG),
            outPort("ch1", "CH 1", SignalKind.CV_MOD),
            outPort("ch4", "CH 4", SignalKind.CV_MOD),
            outPort("sum", "SUM", SignalKind.CV_MOD),
            outPort("inv", "INV", SignalKind.CV_MOD),
            outPort("orMax", "OR", SignalKind.CV_MOD),
            outPort("andMin", "AND", SignalKind.CV_MOD),
            outPort("eoc", "EOC", SignalKind.GATE_TRIG),
            outPort("eor", "EOR", SignalKind.GATE_TRIG)
        ),
        params = listOf(
            knob("rise1", "RISE 1", 0.001f, 3f, 0.02f, "s", logarithmic = true),
            knob("fall1", "FALL 1", 0.002f, 4f, 0.28f, "s", logarithmic = true),
            knob("curve1", "CRV 1", 0f, 1f, 0.55f),
            knob("cycle1", "CYC 1", 0f, 1f, 0f, steppedLabels = listOf("TRIG", "CYCLE")),
            knob("att2", "CH 2", -2f, 2f, 0.5f, "x"),
            knob("att3", "CH 3", -2f, 2f, -0.5f, "x"),
            knob("rise4", "RISE 4", 0.001f, 3f, 0.05f, "s", logarithmic = true),
            knob("fall4", "FALL 4", 0.002f, 4f, 0.45f, "s", logarithmic = true),
            knob("curve4", "CRV 4", 0f, 1f, 0.55f),
            knob("cycle4", "CYC 4", 0f, 1f, 0f, steppedLabels = listOf("TRIG", "CYCLE"))
        ),
        searchTags = listOf("maths", "make noise", "function", "slew", "envelope", "lfo", "or", "and"),
        isCowRackExclusive = true
    ),

    // ==================== EFFECTS (8) ====================
    FX_BIT(
        code = "FX:BIT",
        displayName = "Stereo Bitcrusher",
        category = ModuleCategory.EFFECTS,
        hpWidth = 14,
        description = "Lo-fi digital bit-depth reduction and sample-rate decimator with CV modulation.",
        ports = listOf(
            inPort("inL", "IN L", SignalKind.AUDIO),
            inPort("inR", "IN R", SignalKind.AUDIO),
            inPort("bitCv", "BIT CV", SignalKind.CV_MOD),
            inPort("rateCv", "RATE CV", SignalKind.CV_MOD),
            outPort("outL", "OUT L", SignalKind.AUDIO),
            outPort("outR", "OUT R", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("bits", "BITS", 1f, 16f, 6f, "bit"),
            knob("downsample", "DECIM", 1f, 48f, 4f, "x"),
            knob("mix", "MIX", 0f, 1f, 0.8f)
        ),
        searchTags = listOf("crush", "chiptune", "lofi", "downsample")
    ),
    FX_DIST(
        code = "FX:DIST",
        displayName = "Multi-Mode Distortion",
        category = ModuleCategory.EFFECTS,
        hpWidth = 14,
        description = "Four analog/West-Coast saturation topologies: Soft Tube, Hard Diode, West-Coast Wavefolder, and Full-Wave Rectifier.",
        ports = listOf(
            inPort("inL", "IN L", SignalKind.AUDIO),
            inPort("inR", "IN R", SignalKind.AUDIO),
            inPort("driveCv", "DRV CV", SignalKind.CV_MOD),
            outPort("outL", "OUT L", SignalKind.AUDIO),
            outPort("outR", "OUT R", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("mode", "TYPE", 0f, 3f, 0f, steppedLabels = listOf("TUBE", "HARD", "FOLD", "RECT")),
            knob("drive", "DRIVE", 1f, 16f, 3.2f, "x"),
            knob("tone", "TONE", 200f, 14000f, 6500f, "Hz", logarithmic = true),
            knob("mix", "MIX", 0f, 1f, 0.85f)
        ),
        searchTags = listOf("overdrive", "fuzz", "wavefolder", "saturation")
    ),
    FX_DLY1(
        code = "FX:DLY1",
        displayName = "Stereo Ping-Pong Delay",
        category = ModuleCategory.EFFECTS,
        hpWidth = 18,
        description = "Tape-voiced stereo ping-pong delay with independent L/R delay times, feedback LP damping, and clock sync.",
        ports = listOf(
            inPort("inL", "IN L", SignalKind.AUDIO),
            inPort("inR", "IN R", SignalKind.AUDIO),
            inPort("timeCv", "TIME CV", SignalKind.CV_MOD),
            inPort("fbCv", "FDBK CV", SignalKind.CV_MOD),
            inPort("clk", "SYNC", SignalKind.GATE_TRIG),
            outPort("outL", "OUT L", SignalKind.AUDIO),
            outPort("outR", "OUT R", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("timeL", "TIME L", 10f, 1500f, 280f, "ms"),
            knob("timeR", "TIME R", 10f, 1500f, 420f, "ms"),
            knob("feedback", "FDBK", 0f, 0.94f, 0.45f),
            knob("pingPong", "PING", 0f, 1f, 0.65f),
            knob("damp", "DAMP", 400f, 16000f, 5200f, "Hz", logarithmic = true),
            knob("mix", "MIX", 0f, 1f, 0.36f)
        ),
        searchTags = listOf("echo", "delay", "tape", "ping pong")
    ),
    FX_GRAIN(
        code = "FX:GRAIN",
        displayName = "Granular Cloud Processor",
        category = ModuleCategory.EFFECTS,
        hpWidth = 20,
        description = "Realtime micro-sound granular cloud texture engine with Pitch Shift, Grain Size, Density, Stereo Scatter, and Freeze buffer.",
        ports = listOf(
            inPort("inL", "IN L", SignalKind.AUDIO),
            inPort("inR", "IN R", SignalKind.AUDIO),
            inPort("pitchCv", "PTCH CV", SignalKind.CV_MOD),
            inPort("posCv", "POS CV", SignalKind.CV_MOD),
            inPort("freezeIn", "FREEZE", SignalKind.GATE_TRIG),
            outPort("outL", "OUT L", SignalKind.AUDIO),
            outPort("outR", "OUT R", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("size", "SIZE", 0.015f, 0.45f, 0.14f, "s"),
            knob("density", "DENSITY", 0.1f, 1f, 0.72f),
            knob("pitch", "PITCH", -24f, 24f, 12f, "st"),
            knob("spread", "SCATTER", 0f, 1f, 0.65f),
            knob("freeze", "FREEZE", 0f, 1f, 0f, steppedLabels = listOf("LIVE", "FROZEN")),
            knob("mix", "MIX", 0f, 1f, 0.52f)
        ),
        searchTags = listOf("clouds", "granular", "ambient", "freeze", "microsound")
    ),
    FX_PHASE(
        code = "FX:PHASE",
        displayName = "6-Stage Stereo Phaser",
        category = ModuleCategory.EFFECTS,
        hpWidth = 14,
        description = "Lush 6-stage analog all-pass phaser with stereo phase offset, resonant feedback, and LFO/CV frequency control.",
        ports = listOf(
            inPort("inL", "IN L", SignalKind.AUDIO),
            inPort("inR", "IN R", SignalKind.AUDIO),
            inPort("freqCv", "FREQ CV", SignalKind.CV_MOD),
            outPort("outL", "OUT L", SignalKind.AUDIO),
            outPort("outR", "OUT R", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("rate", "RATE", 0.05f, 8f, 0.45f, "Hz", logarithmic = true),
            knob("depth", "DEPTH", 0f, 1f, 0.75f),
            knob("center", "CENTER", 120f, 4000f, 700f, "Hz", logarithmic = true),
            knob("feedback", "FDBK", -0.85f, 0.85f, 0.45f),
            knob("mix", "MIX", 0f, 1f, 0.6f)
        ),
        searchTags = listOf("phaser", "sweep", "modulation")
    ),
    FX_RVB1(
        code = "FX:RVB1",
        displayName = "Studio Hall Reverb",
        category = ModuleCategory.EFFECTS,
        hpWidth = 16,
        description = "Smooth stereo acoustic reverb algorithm with Room Size, High-Frequency Damping, Stereo Width, and Mix.",
        ports = listOf(
            inPort("inL", "IN L", SignalKind.AUDIO),
            inPort("inR", "IN R", SignalKind.AUDIO),
            inPort("sizeCv", "SIZE CV", SignalKind.CV_MOD),
            outPort("outL", "OUT L", SignalKind.AUDIO),
            outPort("outR", "OUT R", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("size", "SIZE", 0.1f, 0.97f, 0.72f),
            knob("damp", "DAMP", 0.05f, 0.9f, 0.35f),
            knob("width", "WIDTH", 0f, 1f, 0.85f),
            knob("mix", "MIX", 0f, 1f, 0.34f)
        ),
        searchTags = listOf("reverb", "hall", "space", "room")
    ),
    FX_RVB2(
        code = "FX:RVB2",
        displayName = "Shimmer FDN Reverb",
        category = ModuleCategory.EFFECTS,
        hpWidth = 18,
        description = "Modulated Feedback Delay Network cathedral reverb with celestial +1 octave Shimmer pitch regeneration.",
        ports = listOf(
            inPort("inL", "IN L", SignalKind.AUDIO),
            inPort("inR", "IN R", SignalKind.AUDIO),
            inPort("shimCv", "SHIM CV", SignalKind.CV_MOD),
            outPort("outL", "OUT L", SignalKind.AUDIO),
            outPort("outR", "OUT R", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("decay", "DECAY", 0.2f, 0.985f, 0.86f),
            knob("shimmer", "SHIMMER", 0f, 0.8f, 0.35f),
            knob("mod", "CHORUS", 0f, 1f, 0.45f),
            knob("damp", "DAMP", 800f, 16000f, 6500f, "Hz", logarithmic = true),
            knob("mix", "MIX", 0f, 1f, 0.44f)
        ),
        searchTags = listOf("shimmer", "cathedral", "ambient", "reverb")
    ),
    FX_VINYL(
        code = "FX:VINYL",
        displayName = "Lo-Fi Vinyl Turntable",
        category = ModuleCategory.EFFECTS,
        hpWidth = 16,
        description = "Authentic analog vinyl emulation injecting warm record crackle, surface hiss, mechanical wow & flutter, and tone wear.",
        ports = listOf(
            inPort("inL", "IN L", SignalKind.AUDIO),
            inPort("inR", "IN R", SignalKind.AUDIO),
            outPort("outL", "OUT L", SignalKind.AUDIO),
            outPort("outR", "OUT R", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("crackle", "CRACKLE", 0f, 1f, 0.38f),
            knob("hiss", "HISS", 0f, 1f, 0.18f),
            knob("wow", "WOW/FLT", 0f, 1f, 0.28f),
            knob("wear", "WEAR", 0f, 1f, 0.35f)
        ),
        searchTags = listOf("lofi", "vinyl", "record", "warmth", "dust", "flutter")
    ),
    EQ_COMP(
        code = "EQ:COMP",
        displayName = "4-Band EQ & SC Comp",
        category = ModuleCategory.EFFECTS,
        hpWidth = 20,
        description = "CowRack exclusive stereo 4-band parametric EQ + VCA bus compressor with external sidechain key input (SC IN) for tight pumping mixes.",
        ports = listOf(
            inPort("inL", "IN L", SignalKind.AUDIO),
            inPort("inR", "IN R", SignalKind.AUDIO),
            inPort("scIn", "SC IN", SignalKind.AUDIO),
            outPort("outL", "OUT L", SignalKind.AUDIO),
            outPort("outR", "OUT R", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("lowDb", "LOW", -12f, 12f, 1.5f, "dB"),
            knob("lMidDb", "LO MID", -12f, 12f, 0f, "dB"),
            knob("hMidDb", "HI MID", -12f, 12f, 0.5f, "dB"),
            knob("highDb", "HIGH", -12f, 12f, 1.5f, "dB"),
            knob("threshDb", "THRESH", -36f, 0f, -14f, "dB"),
            knob("ratio", "RATIO", 1f, 16f, 4f),
            knob("attack", "ATT", 0.001f, 0.25f, 0.01f, "s", logarithmic = true),
            knob("release", "REL", 0.02f, 1.2f, 0.16f, "s", logarithmic = true),
            knob("makeupDb", "MAKEUP", 0f, 15f, 2f, "dB")
        ),
        searchTags = listOf("eq", "compressor", "sidechain", "mastering", "ducking"),
        isCowRackExclusive = true
    ),

    // ==================== MIXERS & NOTES (5) ====================
    ADD(
        code = "ADD",
        displayName = "4-Ch Signal Adder",
        category = ModuleCategory.MIXERS,
        hpWidth = 12,
        description = "Precision 4-input CV & audio unity summer with inverted output jack.",
        ports = listOf(
            inPort("in1", "IN 1", SignalKind.CV_MOD),
            inPort("in2", "IN 2", SignalKind.CV_MOD),
            inPort("in3", "IN 3", SignalKind.CV_MOD),
            inPort("in4", "IN 4", SignalKind.CV_MOD),
            outPort("out", "SUM", SignalKind.CV_MOD),
            outPort("invOut", "-SUM", SignalKind.CV_MOD)
        ),
        params = listOf(
            knob("gain", "SCALE", 0.25f, 2f, 1f, "x")
        ),
        searchTags = listOf("summer", "mixer", "cv add")
    ),
    FADE(
        code = "FADE",
        displayName = "Stereo Crossfader",
        category = ModuleCategory.MIXERS,
        hpWidth = 14,
        description = "DJ/Modular stereo crossfader smoothly blending Bus A and Bus B with CV automation and Equal-Power curve.",
        ports = listOf(
            inPort("aL", "A L", SignalKind.AUDIO),
            inPort("aR", "A R", SignalKind.AUDIO),
            inPort("bL", "B L", SignalKind.AUDIO),
            inPort("bR", "B R", SignalKind.AUDIO),
            inPort("cv", "XFADE CV", SignalKind.CV_MOD),
            outPort("outL", "OUT L", SignalKind.AUDIO),
            outPort("outR", "OUT R", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("fade", "A <-> B", 0f, 1f, 0.5f),
            knob("curve", "CURVE", 0f, 1f, 1f, steppedLabels = listOf("LIN", "EQ PWR"))
        ),
        searchTags = listOf("crossfader", "blend", "morph")
    ),
    LABEL(
        code = "LABEL",
        displayName = "Rack Patch Note Card",
        category = ModuleCategory.MIXERS,
        hpWidth = 18,
        description = "Custom editable label & performance notes module to document patches, tunings, or controller mappings right inside your rack.",
        ports = listOf(
            inPort("in", "PASS", SignalKind.CV_MOD),
            outPort("out", "THRU", SignalKind.CV_MOD)
        ),
        params = emptyList(),
        searchTags = listOf("notes", "text", "comment", "label", "documentation")
    ),
    MIX_4(
        code = "MIX:4",
        displayName = "4-Channel Stereo Mixer",
        category = ModuleCategory.MIXERS,
        hpWidth = 18,
        description = "Compact 4-channel Eurorack mixer with per-channel Level, Pan, CV Pan modulation, Mute, and Master Level.",
        ports = listOf(
            inPort("in1", "CH 1", SignalKind.AUDIO), inPort("pan1", "PAN 1", SignalKind.CV_MOD),
            inPort("in2", "CH 2", SignalKind.AUDIO), inPort("pan2", "PAN 2", SignalKind.CV_MOD),
            inPort("in3", "CH 3", SignalKind.AUDIO), inPort("pan3", "PAN 3", SignalKind.CV_MOD),
            inPort("in4", "CH 4", SignalKind.AUDIO), inPort("pan4", "PAN 4", SignalKind.CV_MOD),
            outPort("outL", "OUT L", SignalKind.AUDIO),
            outPort("outR", "OUT R", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("l1", "LVL 1", 0f, 1.5f, 0.85f), knob("p1", "PAN 1", -1f, 1f, 0f),
            knob("l2", "LVL 2", 0f, 1.5f, 0.85f), knob("p2", "PAN 2", -1f, 1f, 0f),
            knob("l3", "LVL 3", 0f, 1.5f, 0.85f), knob("p3", "PAN 3", -1f, 1f, 0f),
            knob("l4", "LVL 4", 0f, 1.5f, 0.85f), knob("p4", "PAN 4", -1f, 1f, 0f),
            knob("master", "MASTER", 0f, 1.5f, 1f)
        ),
        searchTags = listOf("mixer", "stereo", "pan")
    ),
    MIX_HEX(
        code = "MIX:HEX",
        displayName = "6-Ch Performance Mixer",
        category = ModuleCategory.MIXERS,
        hpWidth = 24,
        description = "Six-channel console mixer with per-channel Gain, Pan + Pan CV, Mute/Solo, Stereo Aux Send/Return, and Master output.",
        ports = listOf(
            inPort("in1", "CH 1", SignalKind.AUDIO), inPort("pan1", "PN 1", SignalKind.CV_MOD),
            inPort("in2", "CH 2", SignalKind.AUDIO), inPort("pan2", "PN 2", SignalKind.CV_MOD),
            inPort("in3", "CH 3", SignalKind.AUDIO), inPort("pan3", "PN 3", SignalKind.CV_MOD),
            inPort("in4", "CH 4", SignalKind.AUDIO), inPort("pan4", "PN 4", SignalKind.CV_MOD),
            inPort("in5", "CH 5", SignalKind.AUDIO), inPort("pan5", "PN 5", SignalKind.CV_MOD),
            inPort("in6", "CH 6", SignalKind.AUDIO), inPort("pan6", "PN 6", SignalKind.CV_MOD),
            inPort("auxRetL", "AUX L", SignalKind.AUDIO),
            inPort("auxRetR", "AUX R", SignalKind.AUDIO),
            outPort("auxSendL", "SND L", SignalKind.AUDIO),
            outPort("auxSendR", "SND R", SignalKind.AUDIO),
            outPort("outL", "OUT L", SignalKind.AUDIO),
            outPort("outR", "OUT R", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("l1", "LVL 1", 0f, 1.5f, 0.85f), knob("p1", "PAN 1", -1f, 1f, 0f), knob("s1", "AUX 1", 0f, 1f, 0.25f),
            knob("l2", "LVL 2", 0f, 1.5f, 0.85f), knob("p2", "PAN 2", -1f, 1f, 0f), knob("s2", "AUX 2", 0f, 1f, 0.25f),
            knob("l3", "LVL 3", 0f, 1.5f, 0.85f), knob("p3", "PAN 3", -1f, 1f, 0f), knob("s3", "AUX 3", 0f, 1f, 0.25f),
            knob("l4", "LVL 4", 0f, 1.5f, 0.85f), knob("p4", "PAN 4", -1f, 1f, 0f), knob("s4", "AUX 4", 0f, 1f, 0.25f),
            knob("l5", "LVL 5", 0f, 1.5f, 0.85f), knob("p5", "PAN 5", -1f, 1f, 0f), knob("s5", "AUX 5", 0f, 1f, 0.25f),
            knob("l6", "LVL 6", 0f, 1.5f, 0.85f), knob("p6", "PAN 6", -1f, 1f, 0f), knob("s6", "AUX 6", 0f, 1f, 0.25f),
            knob("master", "MASTER", 0f, 1.5f, 1f)
        ),
        searchTags = listOf("6 channel", "aux send", "console", "mixer")
    ),

    // ==================== METERS (2) ====================
    SCOPE(
        code = "SCOPE",
        displayName = "Dual OLED Oscilloscope",
        category = ModuleCategory.METERS,
        hpWidth = 20,
        description = "High-contrast OLED dual-channel triggered oscilloscope & XY Lissajous vectorscope with pass-through jacks.",
        ports = listOf(
            inPort("ch1", "CH 1", SignalKind.AUDIO),
            inPort("ch2", "CH 2", SignalKind.AUDIO),
            outPort("thru1", "THRU 1", SignalKind.AUDIO),
            outPort("thru2", "THRU 2", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("timebase", "TIME", 1f, 12f, 2f, "x"),
            knob("gain", "SCALE", 0.2f, 4f, 1f, "x"),
            knob("xyMode", "MODE", 0f, 1f, 0f, steppedLabels = listOf("TRACE", "X-Y"))
        ),
        searchTags = listOf("oscilloscope", "waveform", "xy", "lissajous", "meter")
    ),
    SPECTRUM(
        code = "SPECTRUM",
        displayName = "Stereo Spectrum & Waterfall",
        category = ModuleCategory.METERS,
        hpWidth = 22,
        description = "256-point stereo FFT panadapter and scrolling spectrogram waterfall display with Mono/Stereo modes and pass-through.",
        ports = listOf(
            inPort("inL", "IN L", SignalKind.AUDIO),
            inPort("inR", "IN R", SignalKind.AUDIO),
            outPort("outL", "THRU L", SignalKind.AUDIO),
            outPort("outR", "THRU R", SignalKind.AUDIO)
        ),
        params = listOf(
            knob("mode", "VIEW", 0f, 4f, 0f, steppedLabels = listOf("MIX", "MONO L", "MONO R", "ST BAR", "ST WFL")),
            knob("gain", "GAIN", 0.5f, 4f, 1.4f, "x"),
            knob("avg", "SMOOTH", 0f, 0.92f, 0.55f),
            knob("speed", "SPEED", 0f, 2f, 1f, steppedLabels = listOf("SLOW", "NORM", "FAST")),
            knob("palette", "COLOR", 0f, 2f, 0f, steppedLabels = listOf("STUDIO", "AMBER", "THERMAL"))
        ),
        searchTags = listOf("fft", "analyzer", "waterfall", "spectrogram", "frequency")
    );

    fun defaultParams(): Map<String, Float> = params.associate { it.id to it.defaultValue }

    fun portById(id: String): PortSpec? = ports.firstOrNull { it.id == id }
    fun paramById(id: String): ParamSpec? = params.firstOrNull { it.id == id }
}
