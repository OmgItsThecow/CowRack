#pragma once

#include "DspModule.h"
#include "DspTypes.h"
#include "SpscRingBuffer.h"

#include <array>
#include <atomic>
#include <memory>
#include <string>
#include <vector>

namespace cowrack {

inline constexpr int kMaxScenes = 8;

struct Cable {
    std::string id;
    int fromModule = -1;
    int fromPort = 0;
    int toModule = -1;
    int toPort = 0;
    SignalType signalType = SignalType::AUDIO;
};

struct ModuleNode {
    std::string id;
    ModuleType type = ModuleType::OUT;
    std::unique_ptr<DspModule> dsp;
    std::vector<PolySignal> outputs;
};

struct SceneParamEntry {
    int moduleIndex = -1;
    int paramIndex = 0;
    float value = 0.0f;
};

struct SceneSnapshot {
    bool populated = false;
    std::string name;
    std::vector<SceneParamEntry> entries;
};

/**
 * Self-contained Eurorack patch graph supporting up to 8-voice polyphonic cables,
 * many-to-one cable summing, scene morphing, and zero-allocation block rendering.
 */
class RackGraph {
public:
    int addModule(std::string id, ModuleType type);
    int findModuleIndex(const std::string& id) const;
    bool connect(int fromModule, int fromPort, int toModule, int toPort,
                 SignalType type = SignalType::AUDIO, std::string cableId = {});
    bool setModuleParam(int moduleIndex, int paramIndex, float value);
    float getModuleParam(int moduleIndex, int paramIndex, float fallback = 0.0f) const;
    bool loadModuleAudio(int moduleIndex, const float* samples, int numFrames, float sampleRate);

    void compile();
    void reset();
    void clear();

    void noteOn(int midiNote, float velocity);
    void noteOff(int midiNote);

    /** Push host microphone or radio audio (lock-free, safe from capture/decoder threads). */
    size_t pushMicStereo(const float* inL, const float* inR, size_t frames);
    size_t pushRadioStereo(const float* inL, const float* inR, size_t frames);

    /** Scene Snapshots & A<->B Morphing (slots 0..7). applySceneMorph is RT-safe (zero-alloc). */
    bool captureScene(int slot, std::string name = {});
    bool hasScene(int slot) const;
    bool applySceneMorph(int slotA, int slotB, float t);
    const SceneSnapshot& sceneAt(int slot) const { return scenes_[static_cast<size_t>(slot)]; }
    void setScene(int slot, SceneSnapshot snapshot);

    /**
     * Render one block into stereo output buffers (left, right).
     * Handles arbitrary frame counts by chunking into kMaxBlockSize sub-blocks.
     * Guaranteed zero heap allocations when compile() has already been called.
     */
    void renderBlock(float* outL, float* outR, int frames, float sampleRate,
                     float bpm = 120.0f, bool playing = true);

    /** Read lock-free telemetry (e.g., SCOPE trace, SPECTRUM bands, EQ:COMP GR). */
    int readModuleTelemetry(int moduleIndex, float* out, int maxFloats) const;
    float lastPeakL() const { return lastPeakL_.load(std::memory_order_relaxed); }
    float lastPeakR() const { return lastPeakR_.load(std::memory_order_relaxed); }

    size_t moduleCount() const { return nodes_.size(); }
    size_t cableCount() const { return cables_.size(); }
    const ModuleNode& moduleAt(size_t idx) const { return nodes_[idx]; }
    const Cable& cableAt(size_t idx) const { return cables_[idx]; }

private:
    struct SumInputOp {
        int inputPort = 0;
        int sumBufferIdx = 0;
        std::vector<int> cableIndices;
    };

    void renderSubBlock(float* outL, float* outR, int blockFrames, float sampleRate,
                        float bpm, bool playing);

    std::vector<ModuleNode> nodes_;
    std::vector<Cable> cables_;
    std::vector<int> executionOrder_;

    // Pre-allocated in compile() so renderBlock() performs zero heap allocations.
    std::vector<ModuleIO> compiledIO_;
    std::vector<PolySignal> sumBuffers_;
    std::vector<std::vector<SumInputOp>> nodeSumOps_;

    // Lock-free host audio input rings & pre-allocated scratch buffers.
    SpscStereoRingBuffer<4096> micRing_;
    SpscStereoRingBuffer<4096> radioRing_;
    std::array<float, kMaxBlockSize * 2> micInterleaved_{};
    std::array<float, kMaxBlockSize> micScratchL_{};
    std::array<float, kMaxBlockSize> micScratchR_{};
    std::array<float, kMaxBlockSize * 2> radioInterleaved_{};
    std::array<float, kMaxBlockSize> radioScratchL_{};
    std::array<float, kMaxBlockSize> radioScratchR_{};

    std::array<SceneSnapshot, kMaxScenes> scenes_{};
    std::atomic<float> lastPeakL_{0.0f};
    std::atomic<float> lastPeakR_{0.0f};
    bool dirty_ = true;
};

} // namespace cowrack
