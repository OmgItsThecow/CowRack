#pragma once

#include "DspModule.h"
#include "DspTypes.h"

#include <memory>
#include <string>
#include <vector>

namespace cowrack {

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

/**
 * Self-contained Eurorack patch graph supporting up to 8-voice polyphonic cables
 * and lock-free block rendering to stereo output.
 */
class RackGraph {
public:
    int addModule(std::string id, ModuleType type);
    int findModuleIndex(const std::string& id) const;
    bool connect(int fromModule, int fromPort, int toModule, int toPort,
                 SignalType type = SignalType::AUDIO, std::string cableId = {});
    bool setModuleParam(int moduleIndex, int paramIndex, float value);

    void compile();
    void reset();
    void clear();

    void noteOn(int midiNote, float velocity);
    void noteOff(int midiNote);

    /** Render one block into stereo output buffers (left, right). */
    void renderBlock(float* outL, float* outR, int frames, float sampleRate,
                     float bpm = 120.0f, bool playing = true);

    size_t moduleCount() const { return nodes_.size(); }
    size_t cableCount() const { return cables_.size(); }
    const ModuleNode& moduleAt(size_t idx) const { return nodes_[idx]; }

private:
    std::vector<ModuleNode> nodes_;
    std::vector<Cable> cables_;
    std::vector<int> executionOrder_;
    // Indexed by [moduleIdx][inputPort] -> cable index (or -1)
    std::vector<std::vector<int>> inputWiring_;
    bool dirty_ = true;
};

} // namespace cowrack
