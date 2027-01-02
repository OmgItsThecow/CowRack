#pragma once

#include "DspTypes.h"

#include <memory>
#include <string>
#include <string_view>
#include <unordered_map>
#include <vector>

namespace cowrack {

struct ProcessContext {
    float sampleRate = kDefaultSampleRate;
    int frames = 128;
    float masterBpm = 120.0f;
    bool playing = true;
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
        if (index >= 0) {
            if (static_cast<size_t>(index) >= params_.size()) {
                params_.resize(static_cast<size_t>(index) + 1, 0.0f);
            }
            params_[static_cast<size_t>(index)] = value;
        }
    }

    virtual float getParam(int index, float fallback = 0.0f) const {
        if (index >= 0 && static_cast<size_t>(index) < params_.size()) {
            return params_[static_cast<size_t>(index)];
        }
        return fallback;
    }

    virtual void reset() {}
    virtual void noteOn(int /*midiNote*/, float /*velocity*/) {}
    virtual void noteOff(int /*midiNote*/) {}
    virtual void process(const ProcessContext& ctx, ModuleIO& io) = 0;

protected:
    ModuleType type_;
    int numInputs_;
    int numOutputs_;
    std::vector<float> params_;
};

std::unique_ptr<DspModule> createModule(ModuleType type);

} // namespace cowrack
