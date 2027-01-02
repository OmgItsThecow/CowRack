#include "cowrack/RackGraph.h"
#include "cowrack/DspKernels.h"

#include <algorithm>
#include <cmath>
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

float RackGraph::getModuleParam(int moduleIndex, int paramIndex, float fallback) const {
    if (moduleIndex < 0 || static_cast<size_t>(moduleIndex) >= nodes_.size()) return fallback;
    return nodes_[moduleIndex].dsp->getParam(paramIndex, fallback);
}

bool RackGraph::loadModuleAudio(int moduleIndex, const float* samples, int numFrames, float sampleRate) {
    if (moduleIndex < 0 || static_cast<size_t>(moduleIndex) >= nodes_.size()) return false;
    if (!nodes_[moduleIndex].dsp) return false;
    nodes_[moduleIndex].dsp->loadAudioBuffer(samples, numFrames, sampleRate);
    return true;
}

void RackGraph::compile() {
    const size_t n = nodes_.size();

    // Collect all incoming cables per [moduleIdx][inputPort] for many-to-one summing.
    std::vector<std::vector<std::vector<int>>> incoming(n);
    for (size_t i = 0; i < n; ++i) {
        incoming[i].resize(static_cast<size_t>(std::max(0, nodes_[i].dsp->numInputs())));
    }

    std::vector<int> inDegree(n, 0);
    std::vector<std::vector<int>> adj(n);

    for (size_t ci = 0; ci < cables_.size(); ++ci) {
        const Cable& c = cables_[ci];
        if (c.fromModule < 0 || c.toModule < 0) continue;
        if (static_cast<size_t>(c.fromModule) >= n || static_cast<size_t>(c.toModule) >= n) continue;
        if (c.toPort >= 0 && static_cast<size_t>(c.toPort) < incoming[c.toModule].size()) {
            incoming[c.toModule][static_cast<size_t>(c.toPort)].push_back(static_cast<int>(ci));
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

    // Count how many summing buffers are needed (ports with > 1 incoming cable).
    size_t totalSumBuffers = 0;
    for (size_t i = 0; i < n; ++i) {
        for (const auto& portCables : incoming[i]) {
            if (portCables.size() > 1) {
                ++totalSumBuffers;
            }
        }
    }

    sumBuffers_.clear();
    sumBuffers_.resize(totalSumBuffers);
    nodeSumOps_.assign(n, {});
    compiledIO_.assign(n, {});

    size_t nextSumIdx = 0;
    for (size_t i = 0; i < n; ++i) {
        ModuleNode& node = nodes_[i];
        ModuleIO& io = compiledIO_[i];
        const size_t numIn = incoming[i].size();
        io.inputs.assign(numIn, nullptr);

        for (size_t p = 0; p < numIn; ++p) {
            const auto& portCables = incoming[i][p];
            if (portCables.empty()) {
                io.inputs[p] = nullptr;
            } else if (portCables.size() == 1) {
                const Cable& c = cables_[static_cast<size_t>(portCables[0])];
                io.inputs[p] = &nodes_[static_cast<size_t>(c.fromModule)].outputs[static_cast<size_t>(c.fromPort)];
            } else {
                const int sumIdx = static_cast<int>(nextSumIdx++);
                SumInputOp op;
                op.inputPort = static_cast<int>(p);
                op.sumBufferIdx = sumIdx;
                op.cableIndices = portCables;
                nodeSumOps_[i].push_back(std::move(op));
                io.inputs[p] = &sumBuffers_[static_cast<size_t>(sumIdx)];
            }
        }

        io.outputs.resize(node.outputs.size());
        for (size_t o = 0; o < node.outputs.size(); ++o) {
            io.outputs[o] = &node.outputs[o];
        }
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
    micRing_.reset();
    radioRing_.reset();
    lastPeakL_.store(0.0f, std::memory_order_relaxed);
    lastPeakR_.store(0.0f, std::memory_order_relaxed);
}

void RackGraph::clear() {
    nodes_.clear();
    cables_.clear();
    executionOrder_.clear();
    compiledIO_.clear();
    sumBuffers_.clear();
    nodeSumOps_.clear();
    for (auto& s : scenes_) {
        s.populated = false;
        s.name.clear();
        s.entries.clear();
    }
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

size_t RackGraph::pushMicStereo(const float* inL, const float* inR, size_t frames) {
    return micRing_.pushStereo(inL, inR, frames);
}

size_t RackGraph::pushRadioStereo(const float* inL, const float* inR, size_t frames) {
    return radioRing_.pushStereo(inL, inR, frames);
}

bool RackGraph::captureScene(int slot, std::string name) {
    if (slot < 0 || slot >= kMaxScenes) return false;
    SceneSnapshot snap;
    snap.populated = true;
    snap.name = name.empty() ? ("Scene " + std::to_string(slot + 1)) : std::move(name);
    for (size_t i = 0; i < nodes_.size(); ++i) {
        const auto& dsp = nodes_[i].dsp;
        if (!dsp) continue;
        const int pCount = dsp->paramCount();
        for (int p = 0; p < pCount; ++p) {
            if (dsp->hasParam(p)) {
                snap.entries.push_back({static_cast<int>(i), p, dsp->getParam(p, 0.0f)});
            }
        }
    }
    scenes_[static_cast<size_t>(slot)] = std::move(snap);
    return true;
}

bool RackGraph::hasScene(int slot) const {
    return slot >= 0 && slot < kMaxScenes && scenes_[static_cast<size_t>(slot)].populated;
}

void RackGraph::setScene(int slot, SceneSnapshot snapshot) {
    if (slot < 0 || slot >= kMaxScenes) return;
    scenes_[static_cast<size_t>(slot)] = std::move(snapshot);
}

bool RackGraph::applySceneMorph(int slotA, int slotB, float t) {
    if (!hasScene(slotA) && !hasScene(slotB)) return false;
    const float clampedT = std::clamp(std::isfinite(t) ? t : 0.0f, 0.0f, 1.0f);

    if (!hasScene(slotB)) {
        for (const auto& e : scenes_[static_cast<size_t>(slotA)].entries) {
            setModuleParam(e.moduleIndex, e.paramIndex, e.value);
        }
        return true;
    }
    if (!hasScene(slotA)) {
        for (const auto& e : scenes_[static_cast<size_t>(slotB)].entries) {
            setModuleParam(e.moduleIndex, e.paramIndex, e.value);
        }
        return true;
    }

    const auto& scA = scenes_[static_cast<size_t>(slotA)].entries;
    const auto& scB = scenes_[static_cast<size_t>(slotB)].entries;

    // Zero-allocation linear scan merge (entries are ordered by moduleIndex, paramIndex).
    size_t ia = 0;
    size_t ib = 0;
    while (ia < scA.size() && ib < scB.size()) {
        const auto& a = scA[ia];
        const auto& b = scB[ib];
        if (a.moduleIndex == b.moduleIndex && a.paramIndex == b.paramIndex) {
            float val = 0.0f;
            // Log-aware interpolation for positive wide-range params (e.g. cutoff/time > 10.0)
            if (a.value > 10.0f && b.value > 10.0f &&
                (a.value / b.value > 2.0f || b.value / a.value > 2.0f)) {
                val = a.value * std::pow(b.value / a.value, clampedT);
            } else {
                val = a.value + (b.value - a.value) * clampedT;
            }
            setModuleParam(a.moduleIndex, a.paramIndex, val);
            ++ia;
            ++ib;
        } else if (a.moduleIndex < b.moduleIndex ||
                   (a.moduleIndex == b.moduleIndex && a.paramIndex < b.paramIndex)) {
            const float cur = getModuleParam(a.moduleIndex, a.paramIndex, a.value);
            setModuleParam(a.moduleIndex, a.paramIndex, a.value + (cur - a.value) * clampedT);
            ++ia;
        } else {
            const float cur = getModuleParam(b.moduleIndex, b.paramIndex, b.value);
            setModuleParam(b.moduleIndex, b.paramIndex, cur + (b.value - cur) * clampedT);
            ++ib;
        }
    }
    while (ia < scA.size()) {
        const auto& a = scA[ia++];
        const float cur = getModuleParam(a.moduleIndex, a.paramIndex, a.value);
        setModuleParam(a.moduleIndex, a.paramIndex, a.value + (cur - a.value) * clampedT);
    }
    while (ib < scB.size()) {
        const auto& b = scB[ib++];
        const float cur = getModuleParam(b.moduleIndex, b.paramIndex, b.value);
        setModuleParam(b.moduleIndex, b.paramIndex, cur + (b.value - cur) * clampedT);
    }
    return true;
}

int RackGraph::readModuleTelemetry(int moduleIndex, float* out, int maxFloats) const {
    if (moduleIndex < 0 || static_cast<size_t>(moduleIndex) >= nodes_.size()) return 0;
    if (!nodes_[moduleIndex].dsp || !out || maxFloats <= 0) return 0;
    return nodes_[moduleIndex].dsp->readTelemetry(out, maxFloats);
}

void RackGraph::renderBlock(float* outL, float* outR, int frames, float sampleRate,
                            float bpm, bool playing) {
    if (!outL || !outR || frames <= 0) return;

    if (dirty_) {
        compile();
    }

    int offset = 0;
    while (offset < frames) {
        const int chunk = std::min(frames - offset, kMaxBlockSize);
        renderSubBlock(outL + offset, outR + offset, chunk, sampleRate, bpm, playing);
        offset += chunk;
    }
}

void RackGraph::renderSubBlock(float* outL, float* outR, int blockFrames, float sampleRate,
                               float bpm, bool playing) {
    for (int i = 0; i < blockFrames; ++i) {
        outL[i] = 0.0f;
        outR[i] = 0.0f;
    }

    // Pull host MIC and RADIO streams into pre-allocated scratch buffers (zero-alloc).
    const bool hasMic = micRing_.availableRead() > 0;
    if (hasMic) {
        micRing_.popInterleaved(micInterleaved_.data(), static_cast<size_t>(blockFrames));
        for (int i = 0; i < blockFrames; ++i) {
            micScratchL_[static_cast<size_t>(i)] = micInterleaved_[static_cast<size_t>(i) * 2];
            micScratchR_[static_cast<size_t>(i)] = micInterleaved_[static_cast<size_t>(i) * 2 + 1];
        }
    }

    const bool hasRadio = radioRing_.availableRead() > 0;
    if (hasRadio) {
        radioRing_.popInterleaved(radioInterleaved_.data(), static_cast<size_t>(blockFrames));
        for (int i = 0; i < blockFrames; ++i) {
            radioScratchL_[static_cast<size_t>(i)] = radioInterleaved_[static_cast<size_t>(i) * 2];
            radioScratchR_[static_cast<size_t>(i)] = radioInterleaved_[static_cast<size_t>(i) * 2 + 1];
        }
    }

    ProcessContext ctx;
    ctx.sampleRate = sampleRate;
    ctx.frames = blockFrames;
    ctx.masterBpm = bpm;
    ctx.playing = playing;
    ctx.micInL = hasMic ? micScratchL_.data() : nullptr;
    ctx.micInR = hasMic ? micScratchR_.data() : nullptr;
    ctx.radioInL = hasRadio ? radioScratchL_.data() : nullptr;
    ctx.radioInR = hasRadio ? radioScratchR_.data() : nullptr;

    for (int idx : executionOrder_) {
        ModuleNode& node = nodes_[static_cast<size_t>(idx)];

        // Sum any multi-cable inputs into their pre-allocated PolySignal buffers.
        for (const auto& op : nodeSumOps_[static_cast<size_t>(idx)]) {
            PolySignal& dst = sumBuffers_[static_cast<size_t>(op.sumBufferIdx)];
            int maxVoices = 1;
            for (int ci : op.cableIndices) {
                const Cable& c = cables_[static_cast<size_t>(ci)];
                const PolySignal& src = nodes_[static_cast<size_t>(c.fromModule)].outputs[static_cast<size_t>(c.fromPort)];
                if (src.activeVoices > maxVoices) maxVoices = src.activeVoices;
            }
            dst.activeVoices = std::clamp(maxVoices, 1, kMaxVoices);
            dst.clear(blockFrames);
            for (int ci : op.cableIndices) {
                const Cable& c = cables_[static_cast<size_t>(ci)];
                const PolySignal& src = nodes_[static_cast<size_t>(c.fromModule)].outputs[static_cast<size_t>(c.fromPort)];
                const int srcV = std::clamp(src.activeVoices, 1, kMaxVoices);
                for (int v = 0; v < dst.activeVoices; ++v) {
                    const float* sPtr = src.voices[v < srcV ? v : 0].data();
                    kernels::mixAddBlock(dst.voices[v].data(), sPtr, 1.0f, blockFrames);
                }
            }
        }

        node.dsp->process(ctx, compiledIO_[static_cast<size_t>(idx)]);

        if (node.type == ModuleType::OUT && node.outputs.size() >= 2) {
            kernels::mixAddBlock(outL, node.outputs[0].voices[0].data(), 1.0f, blockFrames);
            kernels::mixAddBlock(outR, node.outputs[1].voices[0].data(), 1.0f, blockFrames);
        }
    }

    float peakL = 0.0f;
    float peakR = 0.0f;
    for (int i = 0; i < blockFrames; ++i) {
        const float aL = std::fabs(outL[i]);
        const float aR = std::fabs(outR[i]);
        if (aL > peakL) peakL = aL;
        if (aR > peakR) peakR = aR;
    }
    lastPeakL_.store(peakL, std::memory_order_relaxed);
    lastPeakR_.store(peakR, std::memory_order_relaxed);
}

} // namespace cowrack
