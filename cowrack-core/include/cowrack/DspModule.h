#pragma once

#include "DspTypes.h"

#include <array>
#include <memory>
#include <string>
#include <string_view>
#include <unordered_map>
#include <vector>

namespace cowrack {

inline constexpr int kMaxModuleParams = 64;

struct ProcessContext {
    float sampleRate = kDefaultSampleRate;
    int frames = 128;
    float masterBpm = 120.0f;
    bool playing = true;
    const float* micInL = nullptr;
    const float* micInR = nullptr;
    const float* radioInL = nullptr;
    const float* radioInR = nullptr;
};

struct ModuleIO {
    std::vector<const PolySignal*> inputs;
    std::vector<PolySignal*> outputs;
};

/**
 * Base class for every DSP module inside cowrack-core.
 * Implementations must be real-time safe inside process(): no heap allocation, no locks.
 */
class DspModule {
public:
    explicit DspModule(ModuleType type, int numInputs, int numOutputs)
        : type_(type), numInputs_(numInputs), numOutputs_(numOutputs) {}
    virtual ~DspModule() = default;

    ModuleType type() const { return type_; }
    int numInputs() const { return numInputs_; }
    int numOutputs() const { return numOutputs_; }

    virtual void setParam(int index, float value) {
        if (index >= 0 && index < kMaxModuleParams) {
            params_[static_cast<size_t>(index)] = value;
            paramSet_[static_cast<size_t>(index)] = 1;
            if (index >= paramCount_) {
                paramCount_ = index + 1;
            }
        }
    }

    virtual float getParam(int index, float fallback = 0.0f) const {
        if (index >= 0 && index < kMaxModuleParams && paramSet_[static_cast<size_t>(index)]) {
            return params_[static_cast<size_t>(index)];
        }
        return fallback;
    }

    bool hasParam(int index) const {
        return index >= 0 && index < kMaxModuleParams && paramSet_[static_cast<size_t>(index)] != 0;
    }

    int paramCount() const { return paramCount_; }

    virtual void reset() {}
    virtual void noteOn(int /*midiNote*/, float /*velocity*/) {}
    virtual void noteOff(int /*midiNote*/) {}
    virtual void loadAudioBuffer(const float* /*samples*/, int /*numFrames*/, float /*sampleRate*/) {}
    virtual int readTelemetry(float* /*out*/, int /*maxFloats*/) const { return 0; }
    virtual void process(const ProcessContext& ctx, ModuleIO& io) = 0;

protected:
    ModuleType type_;
    int numInputs_;
    int numOutputs_;
    std::array<float, kMaxModuleParams> params_{};
    std::array<uint8_t, kMaxModuleParams> paramSet_{};
    int paramCount_ = 0;
};

std::unique_ptr<DspModule> createModule(ModuleType type);

} // namespace cowrack
