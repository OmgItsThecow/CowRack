#include "cowrack/cowrack_c_api.h"
#include "cowrack/DspKernels.h"
#include "cowrack/DspModule.h"
#include "cowrack/PatchJson.h"
#include "cowrack/RackGraph.h"
#include "cowrack/SpscRingBuffer.h"

#include <atomic>
#include <cassert>
#include <chrono>
#include <cmath>
#include <cstdlib>
#include <filesystem>
#include <fstream>
#include <iostream>
#include <new>
#include <sstream>
#include <vector>

// Global allocation counter to prove zero-allocation real-time audio rendering.
static std::atomic<bool> gTrackAllocs{false};
static std::atomic<size_t> gAllocCount{0};

void* operator new(std::size_t sz) {
    if (gTrackAllocs.load(std::memory_order_relaxed)) {
        gAllocCount.fetch_add(1, std::memory_order_relaxed);
    }
    if (void* p = std::malloc(sz == 0 ? 1 : sz)) return p;
    throw std::bad_alloc();
}

void operator delete(void* p) noexcept {
    std::free(p);
}

void operator delete(void* p, std::size_t) noexcept {
    std::free(p);
}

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

    // 6. Verify CLOCK -> SEQ_STEP -> WT_VCO -> EQ_COMP (4-band + GR) -> FX_RVB2 (Shimmer FDN) -> OUT.
    const char* wtPatchJson = R"JSON({
        "name": "Wavetable Shimmer Bus",
        "bpm": 124.0,
        "modules": [
            { "id": "clk1", "type": "CLOCK", "params": { "0": 124.0, "1": 4.0 } },
            { "id": "seq1", "type": "SEQ_STEP", "params": { "0": 0.0, "1": 0.25, "2": 0.5, "8": 8.0 } },
            { "id": "wt1", "type": "WT_VCO", "params": { "0": 0.4, "1": 0.35 } },
            { "id": "eq1", "type": "EQ_COMP", "params": { "0": 1.5, "1": 4.0, "2": 1.1, "3": 3.0, "6": 2.0 } },
            { "id": "rvb2", "type": "FX_RVB2", "params": { "0": 0.85, "1": 0.35, "2": 0.4 } },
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
    float grDb = 0.0f;
    assert(wtGraph.readModuleTelemetry(3, &grDb, 1) == 1);
    assert(std::isfinite(grDb) && grDb <= 0.001f);
    std::cout << "[PASS] CLOCK->SEQ_STEP->WT_VCO->EQ_COMP(4-band)->FX_RVB2(FDN)->OUT rendered (peak="
              << wtPeak << "V, GR=" << grDb << "dB)\n";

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

    // 9. Verify canonical string-keyed .cowrack v2 JSON, many-to-one summing, arbitrary block size (1024),
    //    Scene Snapshots & A<->B Morphing, and save/reload round-trip.
    const char* v2PatchJson = R"JSON({
        "name": "Cross-Platform V2 Patch",
        "bpm": 126.0,
        "modules": [
            { "id": "vcoA", "type": "VCO", "params": { "freq": 0.0, "pw": 0.5 } },
            { "id": "vcoB", "type": "VCO", "params": { "freq": 0.5833, "pw": 0.35 } },
            { "id": "vcf1", "type": "VCF", "params": { "cutoff": 1200.0, "res": 0.4, "drive": 1.2 } },
            { "id": "out1", "type": "OUT", "params": { "volume": 0.7 } }
        ],
        "cables": [
            { "fromModuleId": "vcoA", "fromPortId": "saw", "toModuleId": "vcf1", "toPortId": "in" },
            { "fromModuleId": "vcoB", "fromPortId": "tri", "toModuleId": "vcf1", "toPortId": "in" },
            { "fromModuleId": "vcf1", "fromPortId": "lp", "toModuleId": "out1", "toPortId": "inL" }
        ]
    })JSON";

    RackGraph v2Graph;
    const auto v2Res = loadPatchFromJson(v2PatchJson, v2Graph);
    assert(v2Res.ok);
    assert(v2Graph.moduleCount() == 4);
    assert(v2Graph.cableCount() == 3);

    // Capture Scene 0 (dark) and Scene 1 (bright), then morph.
    assert(v2Graph.captureScene(0, "Dark"));
    v2Graph.setModuleParam(2, 0, 4800.0f);
    assert(v2Graph.captureScene(1, "Bright"));
    assert(v2Graph.applySceneMorph(0, 1, 0.5f));
    const float midCutoff = v2Graph.getModuleParam(2, 0, 0.0f);
    assert(midCutoff > 2000.0f && midCutoff < 2800.0f); // geometric mean ~2400 Hz

    // Test arbitrary block size (1024 > kMaxBlockSize) + STRICT ZERO-ALLOCATION RT GUARANTEE.
    std::vector<float> bigL(1024, 0.0f);
    std::vector<float> bigR(1024, 0.0f);
    gAllocCount.store(0, std::memory_order_relaxed);
    gTrackAllocs.store(true, std::memory_order_relaxed);
    v2Graph.applySceneMorph(0, 1, 0.25f);
    v2Graph.renderBlock(bigL.data(), bigR.data(), 1024, 48000.0f, 126.0f, true);
    gTrackAllocs.store(false, std::memory_order_relaxed);
    const size_t rtAllocs = gAllocCount.load(std::memory_order_relaxed);
    assert(rtAllocs == 0);
    assert(v2Graph.lastPeakL() > 0.01f);
    std::cout << "[PASS] V2 string-keyed JSON, many-to-one summing, Scene Morph, 1024-frame chunking, 0 RT allocs\n";

    // Round-trip savePatchToJson -> loadPatchFromJson
    const std::string saved = savePatchToJson(v2Graph, "RoundTrip", 126.0f);
    RackGraph rtGraph;
    assert(loadPatchFromJson(saved, rtGraph).ok);
    assert(rtGraph.moduleCount() == 4 && rtGraph.cableCount() == 3);
    std::cout << "[PASS] savePatchToJson round-trip verified\n";

    // 10. Verify flat C-ABI (cowrack_c_api.h) + Sub-Rack append + MIC feed.
    CowRackEngine* eng = cowrack_engine_create();
    assert(eng != nullptr);
    char errBuf[256]{};
    assert(cowrack_engine_load_patch_json(eng, v2PatchJson, errBuf, sizeof(errBuf)) == 1);
    assert(cowrack_engine_module_count(eng) == 4);
    const char* subRackJson = R"JSON({
        "name": "Mic SubRack",
        "modules": [
            { "id": "mic", "type": "MIC", "params": { "0": 1.0 } }
        ],
        "cables": []
    })JSON";
    assert(cowrack_engine_append_subrack_json(eng, subRackJson, "s1_", errBuf, sizeof(errBuf)) == 1);
    assert(cowrack_engine_module_count(eng) == 5);
    assert(cowrack_engine_find_module(eng, "s1_mic") == 4);

    // Zero-alloc check through C-ABI
    gAllocCount.store(0, std::memory_order_relaxed);
    gTrackAllocs.store(true, std::memory_order_relaxed);
    cowrack_engine_render_block(eng, outL.data(), outR.data(), kFrames, 44100.0f, 126.0f, 1);
    gTrackAllocs.store(false, std::memory_order_relaxed);
    assert(gAllocCount.load(std::memory_order_relaxed) == 0);
    float pL = 0.0f, pR = 0.0f;
    cowrack_engine_get_peaks(eng, &pL, &pR);
    assert(pL > 0.01f);
    cowrack_engine_destroy(eng);
    std::cout << "[PASS] Flat C-ABI (load/subrack/render/peaks, 0 RT allocs @ 44.1kHz) verified\n";

    // 11. Performance benchmark: 1000 blocks of 128 samples (2.67s of stereo audio) on Berlin Supersaw + FX.
    constexpr int kBenchBlocks = 1000;
    constexpr int kBenchFrames = 128;
    std::vector<float> benchL(kBenchFrames, 0.0f);
    std::vector<float> benchR(kBenchFrames, 0.0f);
    const auto t0 = std::chrono::steady_clock::now();
    for (int b = 0; b < kBenchBlocks; ++b) {
        fxGraph.renderBlock(benchL.data(), benchR.data(), kBenchFrames, 48000.0f, 132.0f, true);
    }
    const auto t1 = std::chrono::steady_clock::now();
    const double totalUs = std::chrono::duration<double, std::micro>(t1 - t0).count();
    const double usPerBlock = totalUs / static_cast<double>(kBenchBlocks);
    const double budgetUs = (static_cast<double>(kBenchFrames) / 48000.0) * 1e6; // 2666.67 us
    const double cpuPct = (usPerBlock / budgetUs) * 100.0;
    std::cout << "[BENCH] Berlin Supersaw+VCF+Delay+Reverb: " << usPerBlock
              << " us / 128-sample block (" << cpuPct << "% of 48kHz RT budget)\n";
    assert(cpuPct < 50.0);

    return 0;
}
