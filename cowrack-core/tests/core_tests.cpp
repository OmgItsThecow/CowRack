#include "cowrack/DspKernels.h"
#include "cowrack/DspModule.h"
#include "cowrack/PatchJson.h"
#include "cowrack/RackGraph.h"
#include "cowrack/SpscRingBuffer.h"

#include <cassert>
#include <cmath>
#include <filesystem>
#include <fstream>
#include <iostream>
#include <sstream>
#include <vector>

using namespace cowrack;

int main() {
    // 1. Verify all 72 module types have valid names and instantiate cleanly.
    for (size_t i = 0; i < kModuleTypeCount; ++i) {
        const auto type = static_cast<ModuleType>(i);
        const auto name = moduleTypeName(type);
        assert(!name.empty() && name != "UNKNOWN");

        ModuleType parsed = ModuleType::OUT;
        assert(parseModuleType(name, parsed));
        assert(parsed == type);

        auto mod = createModule(type);
        assert(mod != nullptr);
    }
    std::cout << "[PASS] All " << kModuleTypeCount << " modules registered & instantiable\n";

    // 2. Verify JSON patch loading and real-time stereo audio rendering (VCO -> VCF -> OUT).
    const char* patchJson = R"JSON({
        "name": "Acid Test Patch",
        "bpm": 128.0,
        "modules": [
            { "id": "vco1", "type": "VCO", "params": { "0": 0.0, "2": 0.5 } },
            { "id": "vcf1", "type": "VCF", "params": { "0": 900.0, "1": 0.45, "3": 1.2 } },
            { "id": "out1", "type": "OUT", "params": { "0": 0.8 } }
        ],
        "cables": [
            { "from": "vco1", "fromPort": 2, "to": "vcf1", "toPort": 0 },
            { "from": "vcf1", "fromPort": 0, "to": "out1", "toPort": 0 }
        ]
    })JSON";

    RackGraph graph;
    const auto loadRes = loadPatchFromJson(patchJson, graph);
    assert(loadRes.ok);
    assert(loadRes.patchName == "Acid Test Patch");
    assert(std::fabs(loadRes.bpm - 128.0f) < 1e-4f);
    assert(graph.moduleCount() == 3);
    assert(graph.cableCount() == 2);

    constexpr int kFrames = 256;
    std::vector<float> outL(kFrames, 0.0f);
    std::vector<float> outR(kFrames, 0.0f);
    graph.renderBlock(outL.data(), outR.data(), kFrames, 48000.0f, loadRes.bpm, true);

    float peak = 0.0f;
    for (int i = 0; i < kFrames; ++i) {
        assert(std::isfinite(outL[i]) && std::isfinite(outR[i]));
        peak = std::max(peak, std::max(std::fabs(outL[i]), std::fabs(outR[i])));
    }
    assert(peak > 0.01f);
    assert(peak <= 5.001f);
    std::cout << "[PASS] JSON patch rendered non-silent finite audio (peak=" << peak << "V)\n";

    // 3. Verify SPSC ring buffer push/pop.
    SpscStereoRingBuffer<1024> ring;
    assert(ring.pushStereo(outL.data(), outR.data(), kFrames) == kFrames);
    std::vector<float> interleaved(kFrames * 2, 0.0f);
    assert(ring.popInterleaved(interleaved.data(), kFrames) == kFrames);
    assert(std::fabs(interleaved[0] - outL[0]) < 1e-6f);
    assert(ring.underrunEvents() == 0);
    std::cout << "[PASS] SPSC stereo ring buffer verified\n";

    // 4. Verify SUPERSAW -> VCF -> FX_DLY1 -> FX_RVB1 -> OUT stereo chain.
    const char* fxPatchJson = R"JSON({
        "name": "Berlin Supersaw FX",
        "bpm": 132.0,
        "modules": [
            { "id": "saw1", "type": "SUPERSAW", "params": { "0": 7.0, "1": 0.6, "2": 0.85 } },
            { "id": "vcf1", "type": "VCF", "params": { "0": 1800.0, "1": 0.35 } },
            { "id": "dly1", "type": "FX_DLY1", "params": { "0": 220.0, "1": 330.0, "2": 0.45, "5": 0.35 } },
            { "id": "rvb1", "type": "FX_RVB1", "params": { "0": 0.78, "1": 0.3, "3": 0.32 } },
            { "id": "out1", "type": "OUT", "params": { "0": 0.75 } }
        ],
        "cables": [
            { "from": "saw1", "fromPort": 0, "to": "vcf1", "toPort": 0 },
            { "from": "vcf1", "fromPort": 0, "to": "dly1", "toPort": 0 },
            { "from": "dly1", "fromPort": 0, "to": "rvb1", "toPort": 0 },
            { "from": "dly1", "fromPort": 1, "to": "rvb1", "toPort": 1 },
            { "from": "rvb1", "fromPort": 0, "to": "out1", "toPort": 0 },
            { "from": "rvb1", "fromPort": 1, "to": "out1", "toPort": 1 }
        ]
    })JSON";

    RackGraph fxGraph;
    const auto fxRes = loadPatchFromJson(fxPatchJson, fxGraph);
    assert(fxRes.ok);
    fxGraph.renderBlock(outL.data(), outR.data(), kFrames, 48000.0f, fxRes.bpm, true);
    float fxPeak = 0.0f;
    for (int i = 0; i < kFrames; ++i) {
        assert(std::isfinite(outL[i]) && std::isfinite(outR[i]));
        fxPeak = std::max(fxPeak, std::max(std::fabs(outL[i]), std::fabs(outR[i])));
    }
    assert(fxPeak > 0.01f && fxPeak <= 5.001f);
    std::cout << "[PASS] SUPERSAW->VCF->FX_DLY1->FX_RVB1->OUT rendered (peak=" << fxPeak << "V)\n";

    // 5. Verify MIDI_POLY -> FM_OP -> FX_DIST -> MIX_4 -> OUT.
    const char* fmPatchJson = R"JSON({
        "name": "FM Poly Electro",
        "bpm": 120.0,
        "modules": [
            { "id": "midi1", "type": "MIDI_POLY" },
            { "id": "fm1", "type": "FM_OP", "params": { "0": 2.0, "1": 3.0, "2": 0.85 } },
            { "id": "dist1", "type": "FX_DIST", "params": { "0": 2.2, "1": 0.65 } },
            { "id": "mix1", "type": "MIX_4", "params": { "0": 0.9 } },
            { "id": "out1", "type": "OUT", "params": { "0": 0.8 } }
        ],
        "cables": [
            { "from": "midi1", "fromPort": 0, "to": "fm1", "toPort": 0 },
            { "from": "fm1", "fromPort": 0, "to": "dist1", "toPort": 0 },
            { "from": "dist1", "fromPort": 0, "to": "mix1", "toPort": 0 },
            { "from": "mix1", "fromPort": 0, "to": "out1", "toPort": 0 }
        ]
    })JSON";

    RackGraph fmGraph;
    const auto fmRes = loadPatchFromJson(fmPatchJson, fmGraph);
    assert(fmRes.ok);
    fmGraph.renderBlock(outL.data(), outR.data(), kFrames, 48000.0f, fmRes.bpm, true);
    float fmPeak = 0.0f;
    for (int i = 0; i < kFrames; ++i) {
        assert(std::isfinite(outL[i]) && std::isfinite(outR[i]));
        fmPeak = std::max(fmPeak, std::max(std::fabs(outL[i]), std::fabs(outR[i])));
    }
    assert(fmPeak > 0.01f && fmPeak <= 5.001f);
    std::cout << "[PASS] MIDI_POLY->FM_OP->FX_DIST->MIX_4->OUT rendered (peak=" << fmPeak << "V)\n";

    // 6. Verify CLOCK -> SEQ_STEP -> WT_VCO -> EQ_COMP -> FX_RVB2 -> OUT.
    const char* wtPatchJson = R"JSON({
        "name": "Wavetable Shimmer Bus",
        "bpm": 124.0,
        "modules": [
            { "id": "clk1", "type": "CLOCK", "params": { "0": 124.0, "1": 4.0 } },
            { "id": "seq1", "type": "SEQ_STEP", "params": { "0": 0.0, "1": 0.25, "2": 0.5, "8": 8.0 } },
            { "id": "wt1", "type": "WT_VCO", "params": { "0": 0.4, "1": 0.35 } },
            { "id": "eq1", "type": "EQ_COMP", "params": { "0": 2.0, "1": 4.0, "2": 1.1 } },
            { "id": "rvb2", "type": "FX_RVB2", "params": { "0": 0.85, "1": 0.25, "2": 0.4 } },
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
    })JSON";

    RackGraph wtGraph;
    const auto wtRes = loadPatchFromJson(wtPatchJson, wtGraph);
    assert(wtRes.ok);
    wtGraph.renderBlock(outL.data(), outR.data(), kFrames, 48000.0f, wtRes.bpm, true);
    float wtPeak = 0.0f;
    for (int i = 0; i < kFrames; ++i) {
        assert(std::isfinite(outL[i]) && std::isfinite(outR[i]));
        wtPeak = std::max(wtPeak, std::max(std::fabs(outL[i]), std::fabs(outR[i])));
    }
    assert(wtPeak > 0.01f && wtPeak <= 5.001f);
    std::cout << "[PASS] CLOCK->SEQ_STEP->WT_VCO->EQ_COMP->FX_RVB2->OUT rendered (peak=" << wtPeak << "V)\n";

    // 7. Verify host MIDI noteOn/noteOff forwarding on RackGraph.
    fmGraph.noteOn(60, 0.9f);
    fmGraph.noteOn(64, 0.85f);
    fmGraph.noteOn(67, 0.8f);
    fmGraph.renderBlock(outL.data(), outR.data(), kFrames, 48000.0f, 120.0f, true);
    float chordPeak = 0.0f;
    for (int i = 0; i < kFrames; ++i) {
        assert(std::isfinite(outL[i]) && std::isfinite(outR[i]));
        chordPeak = std::max(chordPeak, std::max(std::fabs(outL[i]), std::fabs(outR[i])));
    }
    fmGraph.noteOff(60);
    fmGraph.noteOff(64);
    fmGraph.noteOff(67);
    assert(chordPeak > 0.01f && chordPeak <= 5.001f);
    std::cout << "[PASS] Host MIDI noteOn/noteOff poly chord rendered (peak=" << chordPeak << "V)\n";

    // 8. Validate all shared factory patches in assets/patches/*.json if present.
    const std::filesystem::path patchDir = std::filesystem::path("..") / ".." / "assets" / "patches";
    if (std::filesystem::is_directory(patchDir)) {
        int loaded = 0;
        for (const auto& entry : std::filesystem::directory_iterator(patchDir)) {
            if (entry.path().extension() != ".json") continue;
            std::ifstream ifs(entry.path());
            std::stringstream ss;
            ss << ifs.rdbuf();
            RackGraph g;
            const auto res = loadPatchFromJson(ss.str(), g);
            assert(res.ok);
            g.noteOn(60, 0.85f);
            g.renderBlock(outL.data(), outR.data(), kFrames, 48000.0f, res.bpm, true);
            float p = 0.0f;
            for (int i = 0; i < kFrames; ++i) {
                assert(std::isfinite(outL[i]) && std::isfinite(outR[i]));
                p = std::max(p, std::max(std::fabs(outL[i]), std::fabs(outR[i])));
            }
            assert(p > 0.01f && p <= 5.001f);
            ++loaded;
        }
        assert(loaded >= 4);
        std::cout << "[PASS] Loaded & rendered " << loaded << " shared assets/patches/*.json files\n";
    }

    return 0;
}
