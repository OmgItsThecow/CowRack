#pragma once

#include <array>
#include <string_view>

namespace cowrack_vst3 {

struct FactoryPreset {
    std::string_view name;
    std::string_view json;
};

inline constexpr std::array<FactoryPreset, 8> kFactoryPresets = {{
    {
        "Berlin Supersaw FX",
        R"JSON({
            "name": "Berlin Supersaw FX",
            "bpm": 132.0,
            "modules": [
                { "id": "midi1", "type": "MIDI_POLY" },
                { "id": "saw1", "type": "SUPERSAW", "params": { "0": 7.0, "1": 0.58, "2": 0.85 } },
                { "id": "vcf1", "type": "VCF", "params": { "0": 1800.0, "1": 0.35, "3": 1.15 } },
                { "id": "dly1", "type": "FX_DLY1", "params": { "0": 227.0, "1": 341.0, "2": 0.45, "5": 0.32 } },
                { "id": "rvb1", "type": "FX_RVB1", "params": { "0": 0.80, "1": 0.30, "3": 0.30 } },
                { "id": "out1", "type": "OUT", "params": { "0": 0.78 } }
            ],
            "cables": [
                { "from": "midi1", "fromPort": 0, "to": "saw1", "toPort": 0 },
                { "from": "saw1", "fromPort": 0, "to": "vcf1", "toPort": 0 },
                { "from": "vcf1", "fromPort": 0, "to": "dly1", "toPort": 0 },
                { "from": "dly1", "fromPort": 0, "to": "rvb1", "toPort": 0 },
                { "from": "dly1", "fromPort": 1, "to": "rvb1", "toPort": 1 },
                { "from": "rvb1", "fromPort": 0, "to": "out1", "toPort": 0 },
                { "from": "rvb1", "fromPort": 1, "to": "out1", "toPort": 1 }
            ]
        })JSON"
    },
    {
        "Acid 303 Squelch",
        R"JSON({
            "name": "Acid 303 Squelch",
            "bpm": 136.0,
            "modules": [
                { "id": "clk1", "type": "CLOCK", "params": { "0": 136.0, "1": 4.0 } },
                { "id": "seq1", "type": "SEQ_STEP", "params": { "0": -1.0, "1": -1.0, "2": -0.75, "3": -1.0, "4": -0.4167, "5": -1.0, "6": -0.1667, "7": -0.5833, "8": 8.0 } },
                { "id": "env1", "type": "ENV", "params": { "0": 0.004, "1": 0.16, "2": 0.1, "3": 0.08 } },
                { "id": "vco1", "type": "VCO", "params": { "0": 0.0, "2": 0.45 } },
                { "id": "vcf1", "type": "VCF", "params": { "0": 420.0, "1": 0.78, "2": 1.8, "3": 1.6 } },
                { "id": "dist1", "type": "FX_DIST", "params": { "0": 2.4, "1": 0.5 } },
                { "id": "out1", "type": "OUT", "params": { "0": 0.8 } }
            ],
            "cables": [
                { "from": "clk1", "fromPort": 0, "to": "seq1", "toPort": 0 },
                { "from": "seq1", "fromPort": 0, "to": "vco1", "toPort": 0 },
                { "from": "seq1", "fromPort": 1, "to": "env1", "toPort": 0 },
                { "from": "vco1", "fromPort": 2, "to": "vcf1", "toPort": 0 },
                { "from": "env1", "fromPort": 0, "to": "vcf1", "toPort": 1 },
                { "from": "vcf1", "fromPort": 0, "to": "dist1", "toPort": 0 },
                { "from": "dist1", "fromPort": 0, "to": "out1", "toPort": 0 }
            ]
        })JSON"
    },
    {
        "FM Poly Electro",
        R"JSON({
            "name": "FM Poly Electro",
            "bpm": 120.0,
            "modules": [
                { "id": "midi1", "type": "MIDI_POLY" },
                { "id": "fm1", "type": "FM_OP", "params": { "0": 2.0, "1": 3.0, "2": 0.85 } },
                { "id": "env1", "type": "ENV", "params": { "0": 0.006, "1": 0.25, "2": 0.45, "3": 0.35 } },
                { "id": "vca1", "type": "VCA", "params": { "0": 1.0 } },
                { "id": "dist1", "type": "FX_DIST", "params": { "0": 2.0, "1": 0.45 } },
                { "id": "dly1", "type": "FX_DLY1", "params": { "0": 250.0, "1": 375.0, "2": 0.35, "5": 0.25 } },
                { "id": "out1", "type": "OUT", "params": { "0": 0.82 } }
            ],
            "cables": [
                { "from": "midi1", "fromPort": 0, "to": "fm1", "toPort": 0 },
                { "from": "midi1", "fromPort": 1, "to": "env1", "toPort": 0 },
                { "from": "fm1", "fromPort": 0, "to": "vca1", "toPort": 0 },
                { "from": "env1", "fromPort": 0, "to": "vca1", "toPort": 1 },
                { "from": "vca1", "fromPort": 0, "to": "dist1", "toPort": 0 },
                { "from": "dist1", "fromPort": 0, "to": "dly1", "toPort": 0 },
                { "from": "dly1", "fromPort": 0, "to": "out1", "toPort": 0 },
                { "from": "dly1", "fromPort": 1, "to": "out1", "toPort": 1 }
            ]
        })JSON"
    },
    {
        "Wavetable Shimmer Bus",
        R"JSON({
            "name": "Wavetable Shimmer Bus",
            "bpm": 124.0,
            "modules": [
                { "id": "clk1", "type": "CLOCK", "params": { "0": 124.0, "1": 4.0 } },
                { "id": "seq1", "type": "SEQ_STEP", "params": { "0": 0.0, "1": 0.25, "2": 0.5833, "3": 0.8333, "4": 0.5833, "5": 0.25, "6": 0.0, "7": -0.1667, "8": 8.0 } },
                { "id": "wt1", "type": "WT_VCO", "params": { "0": 0.42, "1": 0.35 } },
                { "id": "eq1", "type": "EQ_COMP", "params": { "0": 2.0, "1": 4.0, "2": 1.15, "3": 2.0, "6": 2.5 } },
                { "id": "rvb2", "type": "FX_RVB2", "params": { "0": 0.88, "1": 0.42, "2": 0.45, "3": 0.55, "4": 5200.0 } },
                { "id": "out1", "type": "OUT", "params": { "0": 0.8 } }
            ],
            "cables": [
                { "from": "clk1", "fromPort": 0, "to": "seq1", "toPort": 0 },
                { "from": "seq1", "fromPort": 0, "to": "wt1", "toPort": 0 },
                { "from": "wt1", "fromPort": 0, "to": "eq1", "toPort": 0 },
                { "from": "eq1", "fromPort": 0, "to": "rvb2", "toPort": 0 },
                { "from": "eq1", "fromPort": 1, "to": "rvb2", "toPort": 1 },
                { "from": "rvb2", "fromPort": 0, "to": "out1", "toPort": 0 },
                { "from": "rvb2", "fromPort": 1, "to": "out1", "toPort": 1 }
            ]
        })JSON"
    },
    {
        "Ambient Pluck Modal",
        R"JSON({
            "name": "Ambient Pluck Modal",
            "bpm": 108.0,
            "modules": [
                { "id": "clk1", "type": "CLOCK", "params": { "0": 108.0, "1": 4.0 } },
                { "id": "euc1", "type": "EUCLID", "params": { "0": 16.0, "1": 7.0, "2": 0.0 } },
                { "id": "seq1", "type": "SEQ_RAND", "params": { "8": 8.0, "9": 0.9 } },
                { "id": "qnt1", "type": "QUANT", "params": { "0": 1.0 } },
                { "id": "plk1", "type": "PLUCK", "params": { "0": 0.985, "1": 0.4 } },
                { "id": "rvb2", "type": "FX_RVB2", "params": { "0": 0.91, "1": 0.48, "2": 0.52 } },
                { "id": "out1", "type": "OUT", "params": { "0": 0.85 } }
            ],
            "cables": [
                { "from": "clk1", "fromPort": 0, "to": "euc1", "toPort": 0 },
                { "from": "euc1", "fromPort": 0, "to": "seq1", "toPort": 0 },
                { "from": "seq1", "fromPort": 0, "to": "qnt1", "toPort": 0 },
                { "from": "qnt1", "fromPort": 0, "to": "plk1", "toPort": 0 },
                { "from": "euc1", "fromPort": 0, "to": "plk1", "toPort": 1 },
                { "from": "plk1", "fromPort": 0, "to": "rvb2", "toPort": 0 },
                { "from": "rvb2", "fromPort": 0, "to": "out1", "toPort": 0 },
                { "from": "rvb2", "fromPort": 1, "to": "out1", "toPort": 1 }
            ]
        })JSON"
    },
    {
        "Poly Chord Shimmer",
        R"JSON({
            "name": "Poly Chord Shimmer",
            "bpm": 116.0,
            "modules": [
                { "id": "clk1", "type": "CLOCK", "params": { "0": 116.0, "1": 1.0 } },
                { "id": "chd1", "type": "SEQ_CHORD", "params": { "0": -0.5 } },
                { "id": "vco1", "type": "VCO", "params": { "0": 0.0, "2": 0.35 } },
                { "id": "vcf1", "type": "VCF", "params": { "0": 1400.0, "1": 0.25 } },
                { "id": "rvb2", "type": "FX_RVB2", "params": { "0": 0.88, "1": 0.38, "2": 0.48 } },
                { "id": "out1", "type": "OUT", "params": { "0": 0.78 } }
            ],
            "cables": [
                { "from": "clk1", "fromPort": 0, "to": "chd1", "toPort": 0 },
                { "from": "chd1", "fromPort": 0, "to": "vco1", "toPort": 0 },
                { "from": "vco1", "fromPort": 2, "to": "vcf1", "toPort": 0 },
                { "from": "vcf1", "fromPort": 0, "to": "rvb2", "toPort": 0 },
                { "from": "rvb2", "fromPort": 0, "to": "out1", "toPort": 0 },
                { "from": "rvb2", "fromPort": 1, "to": "out1", "toPort": 1 }
            ]
        })JSON"
    },
    {
        "Euclidean Techno Drum",
        R"JSON({
            "name": "Euclidean Techno Drum",
            "bpm": 134.0,
            "modules": [
                { "id": "clk1", "type": "CLOCK", "params": { "0": 134.0, "1": 4.0 } },
                { "id": "drmSeq", "type": "SEQ_DRUM" },
                { "id": "kick", "type": "DRUM_VOICE", "params": { "0": 52.0, "1": 0.9965 } },
                { "id": "perc", "type": "DRUM_VOICE", "params": { "0": 185.0, "1": 0.991 } },
                { "id": "mix1", "type": "MIX_4", "params": { "0": 0.95, "1": 0.65 } },
                { "id": "eq1", "type": "EQ_COMP", "params": { "0": 1.8, "1": 5.0, "2": 1.25, "3": 3.5 } },
                { "id": "out1", "type": "OUT", "params": { "0": 0.85 } }
            ],
            "cables": [
                { "from": "clk1", "fromPort": 0, "to": "drmSeq", "toPort": 0 },
                { "from": "drmSeq", "fromPort": 0, "to": "kick", "toPort": 0 },
                { "from": "drmSeq", "fromPort": 1, "to": "perc", "toPort": 0 },
                { "from": "kick", "fromPort": 0, "to": "mix1", "toPort": 0 },
                { "from": "perc", "fromPort": 0, "to": "mix1", "toPort": 1 },
                { "from": "mix1", "fromPort": 0, "to": "eq1", "toPort": 0 },
                { "from": "eq1", "fromPort": 0, "to": "out1", "toPort": 0 },
                { "from": "eq1", "fromPort": 1, "to": "out1", "toPort": 1 }
            ]
        })JSON"
    },
    {
        "Formant Speech Dub",
        R"JSON({
            "name": "Formant Speech Dub",
            "bpm": 118.0,
            "modules": [
                { "id": "midi1", "type": "MIDI" },
                { "id": "lfo1", "type": "LFO", "params": { "0": 0.35, "1": 3.5 } },
                { "id": "spc1", "type": "SPEECH", "params": { "0": -1.0, "1": 1.5 } },
                { "id": "dly1", "type": "FX_DLY1", "params": { "0": 320.0, "1": 480.0, "2": 0.55, "5": 0.4 } },
                { "id": "out1", "type": "OUT", "params": { "0": 0.82 } }
            ],
            "cables": [
                { "from": "midi1", "fromPort": 0, "to": "spc1", "toPort": 0 },
                { "from": "lfo1", "fromPort": 0, "to": "spc1", "toPort": 1 },
                { "from": "spc1", "fromPort": 0, "to": "dly1", "toPort": 0 },
                { "from": "dly1", "fromPort": 0, "to": "out1", "toPort": 0 },
                { "from": "dly1", "fromPort": 1, "to": "out1", "toPort": 1 }
            ]
        })JSON"
    }
}};

} // namespace cowrack_vst3
