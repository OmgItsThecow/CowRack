#include "cowrack/RackGraph.h"

#include <algorithm>
#include <queue>

namespace cowrack {

int RackGraph::addModule(std::string id, ModuleType type) {
    ModuleNode node;
    node.id = std::move(id);
    node.type = type;
    node.dsp = createModule(type);
    node.outputs.resize(static_cast<size_t>(std::max(0, node.dsp->numOutputs())));
    nodes_.push_back(std::move(node));
    dirty_ = true;
    return static_cast<int>(nodes_.size()) - 1;
}

int RackGraph::findModuleIndex(const std::string& id) const {
    for (size_t i = 0; i < nodes_.size(); ++i) {
        if (nodes_[i].id == id) return static_cast<int>(i);
    }
    return -1;
}

bool RackGraph::connect(int fromModule, int fromPort, int toModule, int toPort,
                        SignalType type, std::string cableId) {
    if (fromModule < 0 || static_cast<size_t>(fromModule) >= nodes_.size()) return false;
    if (toModule < 0 || static_cast<size_t>(toModule) >= nodes_.size()) return false;
    if (fromPort < 0 || toPort < 0) return false;
    if (fromPort >= nodes_[fromModule].dsp->numOutputs()) return false;
    if (toPort >= nodes_[toModule].dsp->numInputs()) return false;

    Cable c;
    c.id = std::move(cableId);
    c.fromModule = fromModule;
    c.fromPort = fromPort;
    c.toModule = toModule;
    c.toPort = toPort;
    c.signalType = type;
    cables_.push_back(std::move(c));
    dirty_ = true;
    return true;
}

bool RackGraph::setModuleParam(int moduleIndex, int paramIndex, float value) {
    if (moduleIndex < 0 || static_cast<size_t>(moduleIndex) >= nodes_.size()) return false;
    nodes_[moduleIndex].dsp->setParam(paramIndex, value);
    return true;
}

void RackGraph::compile() {
    const size_t n = nodes_.size();
    inputWiring_.assign(n, {});
    for (size_t i = 0; i < n; ++i) {
        inputWiring_[i].assign(static_cast<size_t>(std::max(0, nodes_[i].dsp->numInputs())), -1);
    }

    std::vector<int> inDegree(n, 0);
    std::vector<std::vector<int>> adj(n);

    for (size_t ci = 0; ci < cables_.size(); ++ci) {
        const Cable& c = cables_[ci];
        if (c.fromModule < 0 || c.toModule < 0) continue;
        if (static_cast<size_t>(c.fromModule) >= n || static_cast<size_t>(c.toModule) >= n) continue;
        if (c.toPort < static_cast<int>(inputWiring_[c.toModule].size())) {
            inputWiring_[c.toModule][c.toPort] = static_cast<int>(ci);
        }
        adj[c.fromModule].push_back(c.toModule);
        inDegree[c.toModule]++;
    }

    // Kahn's topological sort; feedback cycles are appended gracefully after acyclic nodes.
    std::queue<int> q;
    for (size_t i = 0; i < n; ++i) {
        if (inDegree[i] == 0) q.push(static_cast<int>(i));
    }

    executionOrder_.clear();
    executionOrder_.reserve(n);
    std::vector<bool> placed(n, false);

    while (!q.empty()) {
        const int u = q.front();
        q.pop();
        executionOrder_.push_back(u);
        placed[u] = true;
        for (int v : adj[u]) {
            if (--inDegree[v] == 0) {
                q.push(v);
            }
        }
    }

    for (size_t i = 0; i < n; ++i) {
        if (!placed[i]) executionOrder_.push_back(static_cast<int>(i));
    }

    dirty_ = false;
}

void RackGraph::reset() {
    for (auto& node : nodes_) {
        if (node.dsp) node.dsp->reset();
        for (auto& out : node.outputs) {
            out.activeVoices = 1;
            out.clear(kMaxBlockSize);
        }
    }
}

void RackGraph::clear() {
    nodes_.clear();
    cables_.clear();
    executionOrder_.clear();
    inputWiring_.clear();
    dirty_ = true;
}

void RackGraph::noteOn(int midiNote, float velocity) {
    for (auto& node : nodes_) {
        if (node.dsp) node.dsp->noteOn(midiNote, velocity);
    }
}

void RackGraph::noteOff(int midiNote) {
    for (auto& node : nodes_) {
        if (node.dsp) node.dsp->noteOff(midiNote);
    }
}

void RackGraph::renderBlock(float* outL, float* outR, int frames, float sampleRate,
                            float bpm, bool playing) {
    if (!outL || !outR || frames <= 0) return;
    const int blockFrames = std::min(frames, kMaxBlockSize);

    if (dirty_) {
        compile();
    }

    for (int i = 0; i < blockFrames; ++i) {
        outL[i] = 0.0f;
        outR[i] = 0.0f;
    }

    ProcessContext ctx;
    ctx.sampleRate = sampleRate;
    ctx.frames = blockFrames;
    ctx.masterBpm = bpm;
    ctx.playing = playing;

    ModuleIO io;
    for (int idx : executionOrder_) {
        ModuleNode& node = nodes_[idx];
        const auto& wiring = inputWiring_[idx];

        io.inputs.resize(wiring.size());
        for (size_t p = 0; p < wiring.size(); ++p) {
            const int ci = wiring[p];
            if (ci >= 0 && static_cast<size_t>(ci) < cables_.size()) {
                const Cable& c = cables_[ci];
                io.inputs[p] = &nodes_[c.fromModule].outputs[c.fromPort];
            } else {
                io.inputs[p] = nullptr;
            }
        }

        io.outputs.resize(node.outputs.size());
        for (size_t o = 0; o < node.outputs.size(); ++o) {
            io.outputs[o] = &node.outputs[o];
        }

        node.dsp->process(ctx, io);

        if (node.type == ModuleType::OUT && node.outputs.size() >= 2) {
            for (int i = 0; i < blockFrames; ++i) {
                outL[i] += node.outputs[0].voices[0][i];
                outR[i] += node.outputs[1].voices[0][i];
            }
        }
    }
}

} // namespace cowrack
