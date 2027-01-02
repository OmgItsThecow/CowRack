#include "cowrack/DspKernels.h"
#include "cowrack/DspModule.h"

#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>

namespace cowrack {
namespace {

// Fast deterministic LCG noise helper for real-time audio thread (zero locks/allocs).
inline float nextNoise(uint32_t& seed) {
    seed = seed * 1664525u + 1013904223u;
    return (static_cast<float>(seed >> 8) / 8388608.0f) - 1.0f;
}

// ============================================================================
// I/O Modules (MIDI, KEYBD_1, KEYBD_2, TOUCH, BTNS, KNOBS, NOTES, INKEYS)
// ============================================================================

class MidiMonoModule final : public DspModule {
public:
    MidiMonoModule() : DspModule(ModuleType::MIDI, 0, 3) {}
    void noteOn(int midiNote, float velocity) override {
        note_ = std::clamp(midiNote, 0, 127);
        vel_ = std::clamp(velocity, 0.0f, 1.0f);
        gate_ = true;
    }
    void noteOff(int midiNote) override {
        if (midiNote == note_) gate_ = false;
    }
    void reset() override { gate_ = false; vel_ = 0.0f; }
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.size() < 3) return;
        const float cv = (static_cast<float>(note_) - 60.0f) / 12.0f;
        const float g = gate_ ? 5.0f : 0.0f;
        const float v = vel_ * 5.0f;
        for (int o = 0; o < 3; ++o) {
            if (io.outputs[o]) io.outputs[o]->activeVoices = 1;
        }
        for (int i = 0; i < ctx.frames; ++i) {
            if (io.outputs[0]) io.outputs[0]->voices[0][i] = cv;
            if (io.outputs[1]) io.outputs[1]->voices[0][i] = g;
            if (io.outputs[2]) io.outputs[2]->voices[0][i] = v;
        }
    }
private:
    int note_ = 60;
    float vel_ = 0.8f;
    bool gate_ = false;
};

class ConstControlModule final : public DspModule {
public:
    explicit ConstControlModule(ModuleType type) : DspModule(type, 0, 4) {}
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        for (size_t o = 0; o < io.outputs.size(); ++o) {
            if (!io.outputs[o]) continue;
            io.outputs[o]->activeVoices = 1;
            const float val = getParam(static_cast<int>(o), 0.0f);
            for (int i = 0; i < ctx.frames; ++i) {
                io.outputs[o]->voices[0][i] = val;
            }
        }
    }
};

// ============================================================================
// Signal Sources (PAD, DTMF, MIC, SAMPLER, SPEECH, TAPE, RADIO, DRUM_VOICE)
// ============================================================================

class PadSynthModule final : public DspModule {
public:
    PadSynthModule() : DspModule(ModuleType::PAD, 1, 2) {}
    void reset() override { phases_.fill(0.0f); }
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.size() < 2 || !io.outputs[0] || !io.outputs[1]) return;
        const PolySignal* pitchIn = !io.inputs.empty() ? io.inputs[0] : nullptr;
        io.outputs[0]->activeVoices = 1;
        io.outputs[1]->activeVoices = 1;
        static constexpr std::array<float, 4> kIntervals = {0.0f, 0.25f, 0.583f, 1.0f};
        const float invSr = 1.0f / std::max(ctx.sampleRate, 8000.0f);
        for (int i = 0; i < ctx.frames; ++i) {
            const float baseCv = pitchIn ? pitchIn->voices[0][i] : -1.0f;
            float l = 0.0f, r = 0.0f;
            for (int v = 0; v < 4; ++v) {
                const float f = std::clamp(kC4Freq * std::exp2(baseCv + kIntervals[v]), 20.0f, 12000.0f);
                phases_[v] += f * invSr;
                if (phases_[v] >= 1.0f) phases_[v] -= 1.0f;
                const float s = std::sin(phases_[v] * kTwoPi);
                l += s * (v % 2 == 0 ? 1.1f : 0.6f);
                r += s * (v % 2 == 1 ? 1.1f : 0.6f);
            }
            io.outputs[0]->voices[0][i] = kernels::sanitizef(l * 1.1f);
            io.outputs[1]->voices[0][i] = kernels::sanitizef(r * 1.1f);
        }
    }
private:
    std::array<float, 4> phases_{};
};

class DtmfModule final : public DspModule {
public:
    DtmfModule() : DspModule(ModuleType::DTMF, 0, 1) {}
    void reset() override { phA_ = 0.0f; phB_ = 0.0f; }
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.empty() || !io.outputs[0]) return;
        io.outputs[0]->activeVoices = 1;
        static constexpr float kRows[4] = {697.0f, 770.0f, 852.0f, 941.0f};
        static constexpr float kCols[4] = {1209.0f, 1336.0f, 1477.0f, 1633.0f};
        const int key = std::clamp(static_cast<int>(getParam(0, 0.0f)), 0, 15);
        const float invSr = 1.0f / std::max(ctx.sampleRate, 8000.0f);
        const float fA = kRows[key / 4];
        const float fB = kCols[key % 4];
        for (int i = 0; i < ctx.frames; ++i) {
            phA_ += fA * invSr; if (phA_ >= 1.0f) phA_ -= 1.0f;
            phB_ += fB * invSr; if (phB_ >= 1.0f) phB_ -= 1.0f;
            io.outputs[0]->voices[0][i] = (std::sin(phA_ * kTwoPi) + std::sin(phB_ * kTwoPi)) * 2.2f;
        }
    }
private:
    float phA_ = 0.0f;
    float phB_ = 0.0f;
};

class DrumVoiceModule final : public DspModule {
public:
    DrumVoiceModule() : DspModule(ModuleType::DRUM_VOICE, 2, 1) {}
    void reset() override { phase_ = 0.0f; env_ = 0.0f; prevTrig_ = false; }
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.empty() || !io.outputs[0]) return;
        io.outputs[0]->activeVoices = 1;
        const PolySignal* trigIn = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const float baseHz = std::clamp(getParam(0, 58.0f), 28.0f, 600.0f);
        const float decay = std::clamp(getParam(1, 0.996f), 0.9f, 0.9998f);
        const float invSr = 1.0f / std::max(ctx.sampleRate, 8000.0f);
        for (int i = 0; i < ctx.frames; ++i) {
            const bool trig = trigIn && (trigIn->voices[0][i] > 1.5f);
            if (trig && !prevTrig_) { env_ = 1.0f; phase_ = 0.0f; }
            prevTrig_ = trig;
            const float f = baseHz + env_ * env_ * 220.0f;
            phase_ += f * invSr;
            if (phase_ >= 1.0f) phase_ -= 1.0f;
            io.outputs[0]->voices[0][i] = kernels::sanitizef(std::sin(phase_ * kTwoPi) * env_ * 4.8f);
            env_ *= decay;
        }
    }
private:
    float phase_ = 0.0f;
    float env_ = 0.0f;
    bool prevTrig_ = false;
};

class MicModule final : public DspModule {
public:
    MicModule() : DspModule(ModuleType::MIC, 0, 2) {}
    void reset() override { env_ = 0.0f; }
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.size() < 2 || !io.outputs[0] || !io.outputs[1]) return;
        io.outputs[0]->activeVoices = 1;
        io.outputs[1]->activeVoices = 1;
        const float gain = std::clamp(getParam(0, 1.0f), 0.0f, 8.0f) * 5.0f;
        for (int i = 0; i < ctx.frames; ++i) {
            const float l = ctx.micInL ? kernels::sanitizef(ctx.micInL[i] * gain) : 0.0f;
            const float r = ctx.micInR ? kernels::sanitizef(ctx.micInR[i] * gain) : l;
            io.outputs[0]->voices[0][i] = l;
            io.outputs[1]->voices[0][i] = r;
        }
    }
private:
    float env_ = 0.0f;
};

class RadioModule final : public DspModule {
public:
    RadioModule() : DspModule(ModuleType::RADIO, 1, 2) {}
    void reset() override { lpL_ = 0.0f; lpR_ = 0.0f; seed_ = 0x52414431u; }
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.size() < 2 || !io.outputs[0] || !io.outputs[1]) return;
        io.outputs[0]->activeVoices = 1;
        io.outputs[1]->activeVoices = 1;
        const float gain = std::clamp(getParam(0, 0.8f), 0.0f, 4.0f);
        const float staticAmt = std::clamp(getParam(1, 0.15f), 0.0f, 1.0f);
        for (int i = 0; i < ctx.frames; ++i) {
            if (ctx.radioInL && ctx.radioInR) {
                const float n = nextNoise(seed_) * staticAmt * 0.4f;
                io.outputs[0]->voices[0][i] = kernels::sanitizef(ctx.radioInL[i] * gain * 5.0f + n);
                io.outputs[1]->voices[0][i] = kernels::sanitizef(ctx.radioInR[i] * gain * 5.0f + n);
            } else {
                // Offline HF radio static texture fallback
                const float nL = nextNoise(seed_);
                const float nR = nextNoise(seed_);
                lpL_ = lpL_ * 0.86f + nL * 0.14f;
                lpR_ = lpR_ * 0.86f + nR * 0.14f;
                io.outputs[0]->voices[0][i] = kernels::sanitizef(lpL_ * gain * 2.2f);
                io.outputs[1]->voices[0][i] = kernels::sanitizef(lpR_ * gain * 2.2f);
            }
        }
    }
private:
    float lpL_ = 0.0f;
    float lpR_ = 0.0f;
    uint32_t seed_ = 0x52414431u;
};

class SamplerTapeModule final : public DspModule {
public:
    explicit SamplerTapeModule(ModuleType type) : DspModule(type, 3, 2) {
        // Pre-populate a short 0.5s synthesized chime/percussion loop so it plays even without WAV import.
        constexpr int kDefaultLen = 24000;
        buf_.resize(kDefaultLen, 0.0f);
        for (int i = 0; i < kDefaultLen; ++i) {
            const float t = static_cast<float>(i) / 48000.0f;
            const float env = std::exp(-t * 7.0f);
            buf_[static_cast<size_t>(i)] = (std::sin(kTwoPi * 220.0f * t) + 0.5f * std::sin(kTwoPi * 330.0f * t)) * env * 0.5f;
        }
        bufSampleRate_ = 48000.0f;
    }

    void loadAudioBuffer(const float* samples, int numFrames, float sampleRate) override {
        if (!samples || numFrames <= 0) return;
        const int capped = std::min(numFrames, 48000 * 30); // up to 30s mono PCM
        buf_.assign(samples, samples + capped);
        bufSampleRate_ = std::max(sampleRate, 8000.0f);
        playPos_ = 0.0f;
        playing_ = true;
    }

    void reset() override {
        playPos_ = 0.0f;
        prevTrig_ = false;
        playing_ = (type_ == ModuleType::TAPE);
    }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.size() < 2 || !io.outputs[0] || !io.outputs[1]) return;
        io.outputs[0]->activeVoices = 1;
        io.outputs[1]->activeVoices = 1;
        if (buf_.empty()) {
            io.outputs[0]->clear(ctx.frames);
            io.outputs[1]->clear(ctx.frames);
            return;
        }

        const PolySignal* trigIn = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* pitchIn = io.inputs.size() > 1 ? io.inputs[1] : nullptr;
        const float baseSpeed = std::clamp(getParam(0, 1.0f), -4.0f, 4.0f);
        const float startFrac = std::clamp(getParam(1, 0.0f), 0.0f, 0.95f);
        const bool loop = (type_ == ModuleType::TAPE) || (getParam(2, 1.0f) >= 0.5f);
        const float gain = std::clamp(getParam(3, 1.0f), 0.0f, 4.0f) * 5.0f;
        const float srRatio = bufSampleRate_ / std::max(ctx.sampleRate, 8000.0f);
        const float fLen = static_cast<float>(buf_.size());

        for (int i = 0; i < ctx.frames; ++i) {
            const bool trig = trigIn && (trigIn->voices[0][i] > 1.5f);
            if (trig && !prevTrig_) {
                playPos_ = startFrac * fLen;
                playing_ = true;
            }
            prevTrig_ = trig;

            float sample = 0.0f;
            if (playing_) {
                const float pitchMul = pitchIn ? kernels::fastExp2(std::clamp(pitchIn->voices[0][i], -3.0f, 3.0f)) : 1.0f;
                const float step = baseSpeed * pitchMul * srRatio;
                const int i0 = std::clamp(static_cast<int>(playPos_), 0, static_cast<int>(buf_.size()) - 1);
                const int i1 = (i0 + 1 < static_cast<int>(buf_.size())) ? (i0 + 1) : (loop ? 0 : i0);
                const float frac = playPos_ - static_cast<float>(i0);
                sample = buf_[static_cast<size_t>(i0)] + (buf_[static_cast<size_t>(i1)] - buf_[static_cast<size_t>(i0)]) * frac;

                playPos_ += step;
                if (playPos_ >= fLen) {
                    if (loop) playPos_ -= fLen;
                    else { playPos_ = fLen - 1.0f; playing_ = false; }
                } else if (playPos_ < 0.0f) {
                    if (loop) playPos_ += fLen;
                    else { playPos_ = 0.0f; playing_ = false; }
                }
            }
            const float outV = kernels::sanitizef(sample * gain);
            io.outputs[0]->voices[0][i] = outV;
            io.outputs[1]->voices[0][i] = outV;
        }
    }

private:
    std::vector<float> buf_;
    float bufSampleRate_ = 48000.0f;
    float playPos_ = 0.0f;
    bool prevTrig_ = false;
    bool playing_ = true;
};

class SpeechModule final : public DspModule {
public:
    SpeechModule() : DspModule(ModuleType::SPEECH, 2, 1) {}
    void reset() override {
        phase_ = 0.0f;
        for (auto& s : formants_) s = {};
    }
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.empty() || !io.outputs[0]) return;
        io.outputs[0]->activeVoices = 1;
        const PolySignal* pitchIn = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* vowelCv = io.inputs.size() > 1 ? io.inputs[1] : nullptr;

        // 5 vowel formant tables (A, E, I, O, U) -> [F1, F2, F3] Hz
        static constexpr float kF1[5] = {730.0f, 530.0f, 270.0f, 570.0f, 300.0f};
        static constexpr float kF2[5] = {1090.0f, 1840.0f, 2290.0f, 840.0f, 870.0f};
        static constexpr float kF3[5] = {2440.0f, 2480.0f, 3010.0f, 2410.0f, 2240.0f};

        const float baseSemi = getParam(0, -1.0f);
        const float vowelParam = std::clamp(getParam(1, 0.0f), 0.0f, 4.0f);
        const float sr = std::max(ctx.sampleRate, 8000.0f);
        const float invSr = 1.0f / sr;

        for (int i = 0; i < ctx.frames; ++i) {
            const float cv = (pitchIn ? pitchIn->voices[0][i] : 0.0f) + baseSemi;
            const float f0 = std::clamp(kC4Freq * 0.5f * kernels::fastExp2(std::clamp(cv, -4.0f, 4.0f)), 40.0f, 1200.0f);
            phase_ += f0 * invSr;
            if (phase_ >= 1.0f) phase_ -= 1.0f;
            // Glottal sawtooth excitation
            const float exc = (1.0f - 2.0f * phase_) + kernels::polyBlep(phase_, f0 * invSr);

            const float vPos = std::clamp(vowelParam + (vowelCv ? vowelCv->voices[0][i] * 0.5f : 0.0f), 0.0f, 4.0f);
            const int v0 = std::min(static_cast<int>(vPos), 3);
            const float vf = vPos - static_cast<float>(v0);
            const float freqs[3] = {
                kF1[v0] + (kF1[v0 + 1] - kF1[v0]) * vf,
                kF2[v0] + (kF2[v0 + 1] - kF2[v0]) * vf,
                kF3[v0] + (kF3[v0 + 1] - kF3[v0]) * vf
            };
            const float gains[3] = {0.65f, 0.45f, 0.25f};
            float sum = 0.0f;
            for (int f = 0; f < 3; ++f) {
                const float g = std::tan(kPi * std::min(freqs[f], sr * 0.42f) * invSr);
                const float k = 0.18f;
                const float a1 = 1.0f / (1.0f + g * (g + k));
                const float a2 = g * a1;
                const float a3 = g * a2;
                const float v3 = exc - formants_[f].ic2eq;
                const float v1 = a1 * formants_[f].ic1eq + a2 * v3;
                const float v2 = formants_[f].ic2eq + a2 * formants_[f].ic1eq + a3 * v3;
                formants_[f].ic1eq = kernels::sanitizef(2.0f * v1 - formants_[f].ic1eq);
                formants_[f].ic2eq = kernels::sanitizef(2.0f * v2 - formants_[f].ic2eq);
                sum += v1 * gains[f];
            }
            io.outputs[0]->voices[0][i] = kernels::sanitizef(5.0f * kernels::fastTanh(sum * 0.6f));
        }
    }
private:
    float phase_ = 0.0f;
    std::array<kernels::ZdfSvfState, 3> formants_{};
};

// ============================================================================
// Synths (UNISON)
// ============================================================================

class UnisonModule final : public DspModule {
public:
    UnisonModule() : DspModule(ModuleType::UNISON, 1, 2) {}
    void reset() override { phases_.fill(0.0f); }
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.size() < 2 || !io.outputs[0] || !io.outputs[1]) return;
        const PolySignal* pitchIn = !io.inputs.empty() ? io.inputs[0] : nullptr;
        io.outputs[0]->activeVoices = 1;
        io.outputs[1]->activeVoices = 1;
        const float detune = std::clamp(getParam(0, 0.03f), 0.0f, 0.25f);
        const float invSr = 1.0f / std::max(ctx.sampleRate, 8000.0f);
        for (int i = 0; i < ctx.frames; ++i) {
            const float baseFreq = std::clamp(kC4Freq * std::exp2(pitchIn ? pitchIn->voices[0][i] : -1.0f), 15.0f, 14000.0f);
            float l = 0.0f, r = 0.0f;
            for (int w = 0; w < 8; ++w) {
                const float spread = (static_cast<float>(w) - 3.5f) / 3.5f;
                const float f = baseFreq * (1.0f + spread * detune);
                phases_[w] += f * invSr;
                if (phases_[w] >= 1.0f) phases_[w] -= 1.0f;
                const float saw = 1.0f - 2.0f * phases_[w];
                l += saw * (0.5f - spread * 0.35f);
                r += saw * (0.5f + spread * 0.35f);
            }
            io.outputs[0]->voices[0][i] = kernels::sanitizef(l * 0.9f);
            io.outputs[1]->voices[0][i] = kernels::sanitizef(r * 0.9f);
        }
    }
private:
    std::array<float, 8> phases_{};
};

// ============================================================================
// Clocks & Logic (BINARY, CHANCE, LOGIC)
// ============================================================================

class BinaryClockModule final : public DspModule {
public:
    BinaryClockModule() : DspModule(ModuleType::BINARY, 1, 4) {}
    void reset() override { count_ = 0; prevClk_ = false; }
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        const PolySignal* clkIn = !io.inputs.empty() ? io.inputs[0] : nullptr;
        for (size_t o = 0; o < io.outputs.size(); ++o) {
            if (io.outputs[o]) io.outputs[o]->activeVoices = 1;
        }
        for (int i = 0; i < ctx.frames; ++i) {
            const bool clk = clkIn && (clkIn->voices[0][i] > 1.5f);
            if (clk && !prevClk_) count_ = (count_ + 1) & 0x0F;
            prevClk_ = clk;
            for (int b = 0; b < 4 && static_cast<size_t>(b) < io.outputs.size(); ++b) {
                if (io.outputs[b]) io.outputs[b]->voices[0][i] = ((count_ >> b) & 1) ? 5.0f : 0.0f;
            }
        }
    }
private:
    int count_ = 0;
    bool prevClk_ = false;
};

class ChanceModule final : public DspModule {
public:
    ChanceModule() : DspModule(ModuleType::CHANCE, 1, 2) {}
    void reset() override { prevTrig_ = false; pass_ = true; seed_ = 0x9E3779B9u; }
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        const PolySignal* in = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const float prob = std::clamp(getParam(0, 0.5f), 0.0f, 1.0f);
        for (size_t o = 0; o < io.outputs.size(); ++o) {
            if (io.outputs[o]) io.outputs[o]->activeVoices = 1;
        }
        for (int i = 0; i < ctx.frames; ++i) {
            const bool t = in && (in->voices[0][i] > 1.5f);
            if (t && !prevTrig_) {
                const float r = (nextNoise(seed_) + 1.0f) * 0.5f;
                pass_ = r < prob;
            }
            prevTrig_ = t;
            if (!io.outputs.empty() && io.outputs[0]) io.outputs[0]->voices[0][i] = (t && pass_) ? 5.0f : 0.0f;
            if (io.outputs.size() > 1 && io.outputs[1]) io.outputs[1]->voices[0][i] = (t && !pass_) ? 5.0f : 0.0f;
        }
    }
private:
    bool prevTrig_ = false;
    bool pass_ = true;
    uint32_t seed_ = 0x9E3779B9u;
};

class LogicModule final : public DspModule {
public:
    LogicModule() : DspModule(ModuleType::LOGIC, 2, 4) {}
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        const PolySignal* aIn = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* bIn = io.inputs.size() > 1 ? io.inputs[1] : nullptr;
        for (size_t o = 0; o < io.outputs.size(); ++o) {
            if (io.outputs[o]) io.outputs[o]->activeVoices = 1;
        }
        for (int i = 0; i < ctx.frames; ++i) {
            const bool a = aIn && (aIn->voices[0][i] > 1.5f);
            const bool b = bIn && (bIn->voices[0][i] > 1.5f);
            if (io.outputs.size() > 0 && io.outputs[0]) io.outputs[0]->voices[0][i] = (a && b) ? 5.0f : 0.0f;
            if (io.outputs.size() > 1 && io.outputs[1]) io.outputs[1]->voices[0][i] = (a || b) ? 5.0f : 0.0f;
            if (io.outputs.size() > 2 && io.outputs[2]) io.outputs[2]->voices[0][i] = (a ^ b) ? 5.0f : 0.0f;
            if (io.outputs.size() > 3 && io.outputs[3]) io.outputs[3]->voices[0][i] = (!a) ? 5.0f : 0.0f;
        }
    }
};

// ============================================================================
// Sequencers (SEQ_DRUM, SEQ_CHORD, SEQ_GRID, SEQ_ROLL, SEQ_RAND,
//             SEQ_FISH, SEQ_LOTTO, SEQ_TECH, SEQ_TWEAK)
// ============================================================================

class SeqDrumModule final : public DspModule {
public:
    SeqDrumModule() : DspModule(ModuleType::SEQ_DRUM, 2, 4) {}
    void reset() override { step_ = 0; prevClk_ = false; prevRst_ = false; }
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        const PolySignal* clkIn = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* rstIn = io.inputs.size() > 1 ? io.inputs[1] : nullptr;
        // 4-channel 16-step bitmasks (default: kick 4-on-floor, snare 4&12, offbeat hat, perc)
        const uint16_t masks[4] = {
            static_cast<uint16_t>(getParam(0, 0x1111)),
            static_cast<uint16_t>(getParam(1, 0x1010)),
            static_cast<uint16_t>(getParam(2, 0x4444)),
            static_cast<uint16_t>(getParam(3, 0x0802))
        };
        for (size_t o = 0; o < io.outputs.size(); ++o) {
            if (io.outputs[o]) io.outputs[o]->activeVoices = 1;
        }
        for (int i = 0; i < ctx.frames; ++i) {
            const bool rst = rstIn && (rstIn->voices[0][i] > 1.5f);
            if (rst && !prevRst_) step_ = 0;
            prevRst_ = rst;
            const bool clk = clkIn && (clkIn->voices[0][i] > 1.5f);
            if (clk && !prevClk_) step_ = (step_ + 1) & 15;
            prevClk_ = clk;
            for (int ch = 0; ch < 4 && static_cast<size_t>(ch) < io.outputs.size(); ++ch) {
                if (io.outputs[ch]) {
                    const bool hit = ((masks[ch] >> step_) & 1) != 0;
                    io.outputs[ch]->voices[0][i] = (clk && hit) ? 5.0f : 0.0f;
                }
            }
        }
    }
private:
    int step_ = 0;
    bool prevClk_ = false;
    bool prevRst_ = false;
};

class SeqChordModule final : public DspModule {
public:
    SeqChordModule() : DspModule(ModuleType::SEQ_CHORD, 2, 2) {}
    void reset() override { step_ = 0; prevClk_ = false; prevRst_ = false; }
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        const PolySignal* clkIn = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* rstIn = io.inputs.size() > 1 ? io.inputs[1] : nullptr;
        // 4-step minor/major7 chord progression (4-voice poly CV out on port 0, poly gate on port 1)
        static constexpr float kIntervals[4][4] = {
            {0.0f, 3.0f, 7.0f, 10.0f},   // min7
            {5.0f, 8.0f, 12.0f, 15.0f},  // iv min7
            {7.0f, 10.0f, 14.0f, 17.0f}, // v min7
            {3.0f, 7.0f, 10.0f, 14.0f}   // bIII maj7
        };
        if (!io.outputs.empty() && io.outputs[0]) io.outputs[0]->activeVoices = 4;
        if (io.outputs.size() > 1 && io.outputs[1]) io.outputs[1]->activeVoices = 4;
        const float rootOff = getParam(0, 0.0f);
        for (int i = 0; i < ctx.frames; ++i) {
            const bool rst = rstIn && (rstIn->voices[0][i] > 1.5f);
            if (rst && !prevRst_) step_ = 0;
            prevRst_ = rst;
            const bool clk = clkIn && (clkIn->voices[0][i] > 1.5f);
            if (clk && !prevClk_) step_ = (step_ + 1) & 3;
            prevClk_ = clk;
            for (int v = 0; v < 4; ++v) {
                const float cv = rootOff + kIntervals[step_][v] / 12.0f;
                if (!io.outputs.empty() && io.outputs[0]) io.outputs[0]->voices[v][i] = cv;
                if (io.outputs.size() > 1 && io.outputs[1]) io.outputs[1]->voices[v][i] = clk ? 5.0f : 0.0f;
            }
        }
    }
private:
    int step_ = 0;
    bool prevClk_ = false;
    bool prevRst_ = false;
};

class GenericSequencerModule final : public DspModule {
public:
    explicit GenericSequencerModule(ModuleType type) : DspModule(type, 2, 2) {}
    void reset() override { step_ = 0; prevClk_ = false; prevRst_ = false; seed_ = 0x55AA1234u; }
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        const PolySignal* clkIn = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* rstIn = io.inputs.size() > 1 ? io.inputs[1] : nullptr;
        const int len = std::clamp(static_cast<int>(getParam(8, 8.0f)), 1, 16);
        const float prob = std::clamp(getParam(9, 1.0f), 0.0f, 1.0f);
        for (size_t o = 0; o < io.outputs.size(); ++o) {
            if (io.outputs[o]) io.outputs[o]->activeVoices = 1;
        }
        const bool isRand = (type_ == ModuleType::SEQ_RAND || type_ == ModuleType::SEQ_FISH ||
                             type_ == ModuleType::SEQ_LOTTO);
        for (int i = 0; i < ctx.frames; ++i) {
            const bool rst = rstIn && (rstIn->voices[0][i] > 1.5f);
            if (rst && !prevRst_) step_ = 0;
            prevRst_ = rst;
            const bool clk = clkIn && (clkIn->voices[0][i] > 1.5f);
            if (clk && !prevClk_) {
                step_ = (step_ + 1) % len;
                const float r = (nextNoise(seed_) + 1.0f) * 0.5f;
                gatePass_ = (r <= prob);
                if (isRand) lastCv_ = std::round(nextNoise(seed_) * 12.0f) / 12.0f;
            }
            prevClk_ = clk;
            const float cv = isRand ? lastCv_ : getParam(step_ % 8, 0.0f);
            if (!io.outputs.empty() && io.outputs[0]) io.outputs[0]->voices[0][i] = cv;
            if (io.outputs.size() > 1 && io.outputs[1]) io.outputs[1]->voices[0][i] = (clk && gatePass_) ? 5.0f : 0.0f;
        }
    }
private:
    int step_ = 0;
    bool prevClk_ = false;
    bool prevRst_ = false;
    bool gatePass_ = true;
    float lastCv_ = 0.0f;
    uint32_t seed_ = 0x55AA1234u;
};

// ============================================================================
// Utilities (FLW, HOLD, MUX, QUANT, SOL, SLW, SPL, TRANS)
// ============================================================================

class FollowerModule final : public DspModule {
public:
    FollowerModule() : DspModule(ModuleType::FLW, 1, 1) {}
    void reset() override { env_ = 0.0f; }
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        const PolySignal* in = !io.inputs.empty() ? io.inputs[0] : nullptr;
        if (!io.outputs.empty() && io.outputs[0]) {
            io.outputs[0]->activeVoices = 1;
            for (int i = 0; i < ctx.frames; ++i) {
                const float x = in ? std::fabs(in->voices[0][i]) : 0.0f;
                const float c = (x > env_) ? 0.08f : 0.005f;
                env_ += (x - env_) * c;
                io.outputs[0]->voices[0][i] = kernels::sanitizef(env_);
            }
        }
    }
private:
    float env_ = 0.0f;
};

class SampleHoldModule final : public DspModule {
public:
    SampleHoldModule() : DspModule(ModuleType::HOLD, 2, 1) {}
    void reset() override { held_ = 0.0f; prevTrig_ = false; }
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        const PolySignal* in = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* trigIn = io.inputs.size() > 1 ? io.inputs[1] : nullptr;
        if (io.outputs.empty() || !io.outputs[0]) return;
        io.outputs[0]->activeVoices = 1;
        for (int i = 0; i < ctx.frames; ++i) {
            const bool t = trigIn && (trigIn->voices[0][i] > 1.5f);
            if (t && !prevTrig_ && in) held_ = in->voices[0][i];
            prevTrig_ = t;
            io.outputs[0]->voices[0][i] = held_;
        }
    }
private:
    float held_ = 0.0f;
    bool prevTrig_ = false;
};

class QuantizerModule final : public DspModule {
public:
    QuantizerModule() : DspModule(ModuleType::QUANT, 1, 1) {}
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        const PolySignal* in = !io.inputs.empty() ? io.inputs[0] : nullptr;
        if (!in || io.outputs.empty() || !io.outputs[0]) return;
        const int voices = std::clamp(in->activeVoices, 1, kMaxVoices);
        io.outputs[0]->activeVoices = voices;
        for (int v = 0; v < voices; ++v) {
            for (int i = 0; i < ctx.frames; ++i) {
                const float semis = std::round(in->voices[v][i] * 12.0f);
                io.outputs[0]->voices[v][i] = semis / 12.0f;
            }
        }
    }
};

class SlewModule final : public DspModule {
public:
    SlewModule() : DspModule(ModuleType::SLW, 1, 1) {}
    void reset() override { state_.fill(0.0f); }
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        const PolySignal* in = !io.inputs.empty() ? io.inputs[0] : nullptr;
        if (!in || io.outputs.empty() || !io.outputs[0]) return;
        const int voices = std::clamp(in->activeVoices, 1, kMaxVoices);
        io.outputs[0]->activeVoices = voices;
        const float rate = std::clamp(getParam(0, 0.02f), 0.0005f, 1.0f);
        for (int v = 0; v < voices; ++v) {
            float y = state_[v];
            for (int i = 0; i < ctx.frames; ++i) {
                y += (in->voices[v][i] - y) * rate;
                io.outputs[0]->voices[v][i] = kernels::sanitizef(y);
            }
            state_[v] = y;
        }
    }
private:
    std::array<float, kMaxVoices> state_{};
};

class TransposeModule final : public DspModule {
public:
    TransposeModule() : DspModule(ModuleType::TRANS, 1, 1) {}
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        const PolySignal* in = !io.inputs.empty() ? io.inputs[0] : nullptr;
        if (!in || io.outputs.empty() || !io.outputs[0]) return;
        const int voices = std::clamp(in->activeVoices, 1, kMaxVoices);
        io.outputs[0]->activeVoices = voices;
        const float octShift = getParam(0, 0.0f);
        for (int v = 0; v < voices; ++v) {
            for (int i = 0; i < ctx.frames; ++i) {
                io.outputs[0]->voices[v][i] = in->voices[v][i] + octShift;
            }
        }
    }
};

class MuxModule final : public DspModule {
public:
    MuxModule() : DspModule(ModuleType::MUX, 5, 1) {}
    void reset() override { sel_ = 0; prevClk_ = false; }
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.empty() || !io.outputs[0]) return;
        const PolySignal* selIn = io.inputs.size() > 4 ? io.inputs[4] : nullptr;
        const int baseSel = std::clamp(static_cast<int>(getParam(0, 0.0f)), 0, 3);
        const bool clkMode = getParam(1, 0.0f) >= 0.5f;
        io.outputs[0]->activeVoices = 1;
        for (int i = 0; i < ctx.frames; ++i) {
            int ch = baseSel;
            if (selIn) {
                if (clkMode) {
                    const bool hi = selIn->voices[0][i] > 1.5f;
                    if (hi && !prevClk_) sel_ = (sel_ + 1) & 3;
                    prevClk_ = hi;
                    ch = sel_;
                } else {
                    ch = std::clamp(static_cast<int>(std::floor(selIn->voices[0][i] * 0.8f)), 0, 3);
                }
            }
            const PolySignal* src = (static_cast<size_t>(ch) < io.inputs.size()) ? io.inputs[static_cast<size_t>(ch)] : nullptr;
            io.outputs[0]->voices[0][i] = src ? src->voices[0][i] : 0.0f;
        }
    }
private:
    int sel_ = 0;
    bool prevClk_ = false;
};

class SolModule final : public DspModule {
public:
    SolModule() : DspModule(ModuleType::SOL, 1, 1) {}
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.empty() || !io.outputs[0]) return;
        // 9 Solfeggio frequencies converted to 1V/Oct relative to C4 (261.625565 Hz)
        static constexpr float kSolfeggioCv[9] = {
            -0.5884f, 0.1235f, 0.5980f, 0.6725f, 1.0130f, 1.2883f, 1.5020f, 1.7034f, 1.8801f
        };
        const PolySignal* in = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const int voices = in ? std::clamp(in->activeVoices, 1, kMaxVoices) : 1;
        io.outputs[0]->activeVoices = voices;
        const float octShift = std::round(getParam(0, 0.0f));
        for (int v = 0; v < voices; ++v) {
            const float* src = (in && v < in->activeVoices) ? in->voices[v].data() : nullptr;
            for (int i = 0; i < ctx.frames; ++i) {
                const float x = src ? src[i] : 0.0f;
                float best = kSolfeggioCv[0];
                float bestDist = std::fabs(x - best);
                for (int k = 1; k < 9; ++k) {
                    const float d = std::fabs(x - kSolfeggioCv[k]);
                    if (d < bestDist) {
                        bestDist = d;
                        best = kSolfeggioCv[k];
                    }
                }
                io.outputs[0]->voices[v][i] = best + octShift;
            }
        }
    }
};

class SplModule final : public DspModule {
public:
    SplModule() : DspModule(ModuleType::SPL, 1, 4) {}
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        const PolySignal* src = !io.inputs.empty() ? io.inputs[0] : nullptr;
        for (size_t o = 0; o < io.outputs.size(); ++o) {
            if (!io.outputs[o]) continue;
            if (src) {
                const int voices = std::clamp(src->activeVoices, 1, kMaxVoices);
                io.outputs[o]->activeVoices = voices;
                for (int v = 0; v < voices; ++v) {
                    for (int i = 0; i < ctx.frames; ++i) {
                        io.outputs[o]->voices[v][i] = src->voices[v][i];
                    }
                }
            } else {
                io.outputs[o]->activeVoices = 1;
                io.outputs[o]->clear(ctx.frames);
            }
        }
    }
};

// ============================================================================
// Effects (FX_BIT, FX_GRAIN, FX_PHASE, FX_VINYL)
// ============================================================================

class BitcrushModule final : public DspModule {
public:
    BitcrushModule() : DspModule(ModuleType::FX_BIT, 1, 1) {}
    void reset() override { held_ = 0.0f; counter_ = 0; }
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        const PolySignal* in = !io.inputs.empty() ? io.inputs[0] : nullptr;
        if (!in || io.outputs.empty() || !io.outputs[0]) return;
        io.outputs[0]->activeVoices = 1;
        const float levels = std::pow(2.0f, std::clamp(getParam(0, 6.0f), 2.0f, 16.0f));
        const int ds = std::clamp(static_cast<int>(getParam(1, 2.0f)), 1, 32);
        for (int i = 0; i < ctx.frames; ++i) {
            if (++counter_ >= ds) {
                counter_ = 0;
                held_ = std::round((in->voices[0][i] * 0.2f) * levels) / levels * 5.0f;
            }
            io.outputs[0]->voices[0][i] = kernels::sanitizef(held_);
        }
    }
private:
    float held_ = 0.0f;
    int counter_ = 0;
};

class PhaseModule final : public DspModule {
public:
    PhaseModule() : DspModule(ModuleType::FX_PHASE, 3, 2) {}

    void reset() override {
        zL_.fill(0.0f);
        zR_.fill(0.0f);
        fbL_ = 0.0f;
        fbR_ = 0.0f;
        lfoPhase_ = 0.0f;
    }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.size() < 2 || !io.outputs[0] || !io.outputs[1]) return;
        io.outputs[0]->activeVoices = 1;
        io.outputs[1]->activeVoices = 1;

        const float rate = std::clamp(getParam(0, 0.45f), 0.02f, 12.0f);
        const float depth = std::clamp(getParam(1, 0.7f), 0.0f, 1.0f);
        const float center = std::clamp(getParam(2, 900.0f), 80.0f, 6000.0f);
        const float fb = std::clamp(getParam(3, 0.55f), -0.88f, 0.88f);
        const float mix = std::clamp(getParam(4, 0.5f), 0.0f, 1.0f);
        const float sr = std::max(ctx.sampleRate, 8000.0f);

        const PolySignal* inL = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* inR = (io.inputs.size() > 1 && io.inputs[1]) ? io.inputs[1] : inL;
        const PolySignal* freqCv = io.inputs.size() > 2 ? io.inputs[2] : nullptr;

        std::array<float, kMaxBlockSize> monoL{};
        std::array<float, kMaxBlockSize> monoR{};
        if (inL) inL->foldToMono(monoL.data(), ctx.frames);
        if (inR) inR->foldToMono(monoR.data(), ctx.frames);

        for (int i = 0; i < ctx.frames; ++i) {
            lfoPhase_ += rate / sr;
            if (lfoPhase_ >= 1.0f) lfoPhase_ -= 1.0f;
            const float cvMod = freqCv ? freqCv->voices[0][i] * 400.0f : 0.0f;
            const float fL = std::clamp(center * (1.0f + depth * 0.8f * std::sin(lfoPhase_ * kTwoPi)) + cvMod, 60.0f, 8000.0f);
            const float fR = std::clamp(center * (1.0f + depth * 0.8f * std::sin((lfoPhase_ + 0.25f) * kTwoPi)) + cvMod, 60.0f, 8000.0f);

            const float wL = std::clamp(kPi * fL / sr, 0.005f, 0.9f);
            const float aL = (1.0f - wL) / (1.0f + wL);
            const float wR = std::clamp(kPi * fR / sr, 0.005f, 0.9f);
            const float aR = (1.0f - wR) / (1.0f + wR);

            const float iL = kernels::sanitizef(monoL[i]);
            const float iR = kernels::sanitizef(monoR[i]);
            float xL = 5.0f * std::tanh(kernels::sanitizef(iL + fbL_ * fb) * 0.2f);
            float xR = 5.0f * std::tanh(kernels::sanitizef(iR + fbR_ * fb) * 0.2f);

            for (int s = 0; s < 6; ++s) {
                const float yL = -aL * xL + zL_[s];
                zL_[s] = xL + aL * yL;
                xL = yL;

                const float yR = -aR * xR + zR_[s];
                zR_[s] = xR + aR * yR;
                xR = yR;
            }
            fbL_ = xL;
            fbR_ = xR;
            io.outputs[0]->voices[0][i] = iL + ((iL + xL) * 0.65f - iL) * mix;
            io.outputs[1]->voices[0][i] = iR + ((iR + xR) * 0.65f - iR) * mix;
        }
    }

private:
    std::array<float, 6> zL_{};
    std::array<float, 6> zR_{};
    float fbL_ = 0.0f;
    float fbR_ = 0.0f;
    float lfoPhase_ = 0.0f;
};

class GrainModule final : public DspModule {
public:
    static constexpr int kBufSize = 48000 * 2;
    static constexpr int kNumGrains = 6;

    GrainModule() : DspModule(ModuleType::FX_GRAIN, 5, 2) {
        gDur_.fill(4800.0f);
        gRate_.fill(1.0f);
        gPan_.fill(0.5f);
    }

    void reset() override {
        ringL_.fill(0.0f);
        ringR_.fill(0.0f);
        writePos_ = 0;
        spawnCounter_ = 0;
        gActive_.fill(false);
        gPos_.fill(0.0f);
        gAge_.fill(0.0f);
        gDur_.fill(4800.0f);
        gRate_.fill(1.0f);
        gPan_.fill(0.5f);
        seed_ = 0x68A19u;
    }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.size() < 2 || !io.outputs[0] || !io.outputs[1]) return;
        io.outputs[0]->activeVoices = 1;
        io.outputs[1]->activeVoices = 1;

        const float sizeSec = std::clamp(getParam(0, 0.12f), 0.015f, 0.5f);
        const float density = std::clamp(getParam(1, 0.6f), 0.05f, 1.0f);
        const float pitchSemi = getParam(2, 0.0f);
        const float scatter = std::clamp(getParam(3, 0.35f), 0.0f, 1.0f);
        const PolySignal* freezeIn = io.inputs.size() > 4 ? io.inputs[4] : nullptr;
        const bool frozen = (getParam(4, 0.0f) >= 0.5f) || (freezeIn && freezeIn->voices[0][0] > 1.5f);
        const float mix = std::clamp(getParam(5, 0.45f), 0.0f, 1.0f);
        const float sr = std::max(ctx.sampleRate, 8000.0f);

        const PolySignal* inL = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* inR = (io.inputs.size() > 1 && io.inputs[1]) ? io.inputs[1] : inL;
        const PolySignal* pitchCv = io.inputs.size() > 2 ? io.inputs[2] : nullptr;
        const PolySignal* posCv = io.inputs.size() > 3 ? io.inputs[3] : nullptr;

        std::array<float, kMaxBlockSize> monoL{};
        std::array<float, kMaxBlockSize> monoR{};
        if (inL) inL->foldToMono(monoL.data(), ctx.frames);
        if (inR) inR->foldToMono(monoR.data(), ctx.frames);

        const float grainSamples = std::clamp(sizeSec * sr, 512.0f, 24000.0f);
        const int spawnInterval = std::max(180, static_cast<int>(grainSamples / (1.0f + density * 4.5f)));

        for (int i = 0; i < ctx.frames; ++i) {
            const float iL = kernels::sanitizef(monoL[i]);
            const float iR = kernels::sanitizef(monoR[i]);
            if (!frozen) {
                ringL_[writePos_] = iL;
                ringR_[writePos_] = iR;
                if (++writePos_ >= kBufSize) writePos_ = 0;
            }

            if (--spawnCounter_ <= 0) {
                spawnCounter_ = spawnInterval;
                for (int g = 0; g < kNumGrains; ++g) {
                    if (!gActive_[g]) {
                        gActive_[g] = true;
                        gAge_[g] = 0.0f;
                        gDur_[g] = grainSamples;
                        const float cvOff = posCv ? std::fabs(posCv->voices[0][i]) * 8000.0f : 0.0f;
                        const float r01 = (nextNoise(seed_) + 1.0f) * 0.5f;
                        const float jitter = r01 * scatter * 22000.0f + cvOff;
                        float p = static_cast<float>(writePos_) - jitter - grainSamples + static_cast<float>(kBufSize * 2);
                        while (p >= static_cast<float>(kBufSize)) p -= static_cast<float>(kBufSize);
                        while (p < 0.0f) p += static_cast<float>(kBufSize);
                        gPos_[g] = p;
                        const float pSemi = pitchSemi + (pitchCv ? pitchCv->voices[0][i] * 12.0f : 0.0f);
                        gRate_[g] = std::clamp(std::exp2(pSemi / 12.0f), 0.25f, 4.0f);
                        gPan_[g] = std::clamp(0.5f + nextNoise(seed_) * 0.45f * scatter, 0.05f, 0.95f);
                        break;
                    }
                }
            }

            float wetL = 0.0f;
            float wetR = 0.0f;
            for (int g = 0; g < kNumGrains; ++g) {
                if (!gActive_[g]) continue;
                const float t = gAge_[g] / gDur_[g];
                if (t >= 1.0f) {
                    gActive_[g] = false;
                    continue;
                }
                const float env = 0.5f * (1.0f - std::cos(kTwoPi * t));
                const int idx0 = ((static_cast<int>(gPos_[g]) % kBufSize) + kBufSize) % kBufSize;
                const int idx1 = (idx0 + 1) % kBufSize;
                const float frac = gPos_[g] - static_cast<float>(static_cast<int>(gPos_[g]));
                const float sL = (ringL_[idx0] + (ringL_[idx1] - ringL_[idx0]) * frac) * env;
                const float sR = (ringR_[idx0] + (ringR_[idx1] - ringR_[idx0]) * frac) * env;
                wetL += sL * (1.0f - gPan_[g]) * 1.3f;
                wetR += sR * gPan_[g] * 1.3f;
                gPos_[g] += gRate_[g];
                if (gPos_[g] >= static_cast<float>(kBufSize)) gPos_[g] -= static_cast<float>(kBufSize);
                gAge_[g] += 1.0f;
            }

            const float wL = 5.0f * std::tanh(kernels::sanitizef(wetL) * 0.2f);
            const float wR = 5.0f * std::tanh(kernels::sanitizef(wetR) * 0.2f);
            io.outputs[0]->voices[0][i] = iL + (wL - iL) * mix;
            io.outputs[1]->voices[0][i] = iR + (wR - iR) * mix;
        }
    }

private:
    std::array<float, kBufSize> ringL_{};
    std::array<float, kBufSize> ringR_{};
    int writePos_ = 0;
    int spawnCounter_ = 0;
    uint32_t seed_ = 0x68A19u;
    std::array<bool, kNumGrains> gActive_{};
    std::array<float, kNumGrains> gPos_{};
    std::array<float, kNumGrains> gAge_{};
    std::array<float, kNumGrains> gDur_{};
    std::array<float, kNumGrains> gRate_{};
    std::array<float, kNumGrains> gPan_{};
};

class VinylModule final : public DspModule {
public:
    static constexpr int kDelaySize = 4096;

    VinylModule() : DspModule(ModuleType::FX_VINYL, 2, 2) {}

    void reset() override {
        ringL_.fill(0.0f);
        ringR_.fill(0.0f);
        wp_ = 0;
        wowPhase_ = 0.0f;
        flutterPhase_ = 0.0f;
        popEnv_ = 0.0f;
        svfL_ = {};
        svfR_ = {};
        seed_ = 0x71971u;
    }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.size() < 2 || !io.outputs[0] || !io.outputs[1]) return;
        io.outputs[0]->activeVoices = 1;
        io.outputs[1]->activeVoices = 1;

        const float crackle = std::clamp(getParam(0, 0.35f), 0.0f, 1.0f);
        const float hiss = std::clamp(getParam(1, 0.15f), 0.0f, 1.0f);
        const float wow = std::clamp(getParam(2, 0.25f), 0.0f, 1.0f);
        const float wear = std::clamp(getParam(3, 0.3f), 0.0f, 1.0f);
        const float sr = std::max(ctx.sampleRate, 8000.0f);

        const float wearCutoff = 16000.0f + (1800.0f - 16000.0f) * wear;
        const float g = std::tan(kPi * std::clamp(wearCutoff, 20.0f, sr * 0.44f) / sr);
        const float k = 2.0f - 2.0f * 0.15f;
        const float a1 = 1.0f / (1.0f + g * (g + k));
        const float a2 = g * a1;
        const float a3 = g * a2;

        const PolySignal* inL = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* inR = (io.inputs.size() > 1 && io.inputs[1]) ? io.inputs[1] : inL;

        std::array<float, kMaxBlockSize> monoL{};
        std::array<float, kMaxBlockSize> monoR{};
        if (inL) inL->foldToMono(monoL.data(), ctx.frames);
        if (inR) inR->foldToMono(monoR.data(), ctx.frames);

        for (int i = 0; i < ctx.frames; ++i) {
            ringL_[wp_] = kernels::sanitizef(monoL[i]);
            ringR_[wp_] = kernels::sanitizef(monoR[i]);

            wowPhase_ += 0.55f / sr;
            flutterPhase_ += 6.2f / sr;
            if (wowPhase_ >= 1.0f) wowPhase_ -= 1.0f;
            if (flutterPhase_ >= 1.0f) flutterPhase_ -= 1.0f;

            const float delaySamples = 64.0f + wow * (45.0f * std::sin(wowPhase_ * kTwoPi) + 12.0f * std::sin(flutterPhase_ * kTwoPi));
            float rp = static_cast<float>(wp_) - delaySamples + static_cast<float>(kDelaySize * 2);
            while (rp >= static_cast<float>(kDelaySize)) rp -= static_cast<float>(kDelaySize);
            while (rp < 0.0f) rp += static_cast<float>(kDelaySize);
            const int idx0 = static_cast<int>(rp) % kDelaySize;
            const int idx1 = (idx0 + 1) % kDelaySize;
            const float frac = rp - static_cast<float>(static_cast<int>(rp));
            const float dL = ringL_[idx0] + (ringL_[idx1] - ringL_[idx0]) * frac;
            const float dR = ringR_[idx0] + (ringR_[idx1] - ringR_[idx0]) * frac;
            if (++wp_ >= kDelaySize) wp_ = 0;

            const float r01 = (nextNoise(seed_) + 1.0f) * 0.5f;
            if (r01 < crackle * 0.0014f) {
                const float mag = 0.3f + ((nextNoise(seed_) + 1.0f) * 0.5f) * 0.7f;
                popEnv_ = mag * (nextNoise(seed_) > 0.0f ? 1.0f : -1.0f);
            }
            const float crk = popEnv_ * 1.4f;
            popEnv_ *= 0.88f;
            const float h = nextNoise(seed_) * hiss * 0.35f;

            const float v0L = kernels::sanitizef(dL + crk + h);
            const float v3L = v0L - svfL_.ic2eq;
            const float v1L = a1 * svfL_.ic1eq + a2 * v3L;
            const float v2L = svfL_.ic2eq + a2 * svfL_.ic1eq + a3 * v3L;
            svfL_.ic1eq = kernels::sanitizef(2.0f * v1L - svfL_.ic1eq);
            svfL_.ic2eq = kernels::sanitizef(2.0f * v2L - svfL_.ic2eq);

            const float v0R = kernels::sanitizef(dR + crk * 0.7f - h);
            const float v3R = v0R - svfR_.ic2eq;
            const float v1R = a1 * svfR_.ic1eq + a2 * v3R;
            const float v2R = svfR_.ic2eq + a2 * svfR_.ic1eq + a3 * v3R;
            svfR_.ic1eq = kernels::sanitizef(2.0f * v1R - svfR_.ic1eq);
            svfR_.ic2eq = kernels::sanitizef(2.0f * v2R - svfR_.ic2eq);

            io.outputs[0]->voices[0][i] = 5.0f * std::tanh(kernels::sanitizef(v2L) * 0.2f);
            io.outputs[1]->voices[0][i] = 5.0f * std::tanh(kernels::sanitizef(v2R) * 0.2f);
        }
    }

private:
    std::array<float, kDelaySize> ringL_{};
    std::array<float, kDelaySize> ringR_{};
    int wp_ = 0;
    float wowPhase_ = 0.0f;
    float flutterPhase_ = 0.0f;
    float popEnv_ = 0.0f;
    kernels::ZdfSvfState svfL_{};
    kernels::ZdfSvfState svfR_{};
    uint32_t seed_ = 0x71971u;
};

// ============================================================================
// Mixers & Meters (FADE, LABEL, MIX_HEX, SCOPE, SPECTRUM)
// ============================================================================

class CrossfadeModule final : public DspModule {
public:
    CrossfadeModule() : DspModule(ModuleType::FADE, 2, 1) {}
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.empty() || !io.outputs[0]) return;
        io.outputs[0]->activeVoices = 1;
        const PolySignal* a = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* b = io.inputs.size() > 1 ? io.inputs[1] : nullptr;
        const float mix = std::clamp(getParam(0, 0.5f), 0.0f, 1.0f);
        for (int i = 0; i < ctx.frames; ++i) {
            const float sa = a ? a->voices[0][i] : 0.0f;
            const float sb = b ? b->voices[0][i] : 0.0f;
            io.outputs[0]->voices[0][i] = sa + (sb - sa) * mix;
        }
    }
};

class MixHexModule final : public DspModule {
public:
    MixHexModule() : DspModule(ModuleType::MIX_HEX, 6, 1) {}
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.empty() || !io.outputs[0]) return;
        io.outputs[0]->activeVoices = 1;
        io.outputs[0]->clear(ctx.frames);
        float* dst = io.outputs[0]->voices[0].data();
        std::array<float, kMaxBlockSize> tmp{};
        for (size_t ch = 0; ch < 6 && ch < io.inputs.size(); ++ch) {
            if (!io.inputs[ch]) continue;
            io.inputs[ch]->foldToMono(tmp.data(), ctx.frames);
            kernels::mixAddBlock(dst, tmp.data(), getParam(static_cast<int>(ch), 0.6f), ctx.frames);
        }
    }
};

class ScopeModule final : public DspModule {
public:
    static constexpr int kTraceLen = 64;
    static constexpr int kRingSize = 512;

    ScopeModule() : DspModule(ModuleType::SCOPE, 2, 2) {}

    void reset() override {
        ring1_.fill(0.0f);
        ring2_.fill(0.0f);
        snap1_.fill(0.0f);
        snap2_.fill(0.0f);
        wp_ = 0;
    }

    const std::array<float, kTraceLen>& snap1() const { return snap1_; }
    const std::array<float, kTraceLen>& snap2() const { return snap2_; }

    int readTelemetry(float* out, int maxFloats) const override {
        if (!out || maxFloats <= 0) return 0;
        int written = 0;
        for (int i = 0; i < kTraceLen && written < maxFloats; ++i) out[written++] = snap1_[static_cast<size_t>(i)];
        for (int i = 0; i < kTraceLen && written < maxFloats; ++i) out[written++] = snap2_[static_cast<size_t>(i)];
        return written;
    }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        for (size_t o = 0; o < io.outputs.size(); ++o) {
            if (!io.outputs[o]) continue;
            if (o < io.inputs.size() && io.inputs[o]) {
                const int voices = std::clamp(io.inputs[o]->activeVoices, 1, kMaxVoices);
                io.outputs[o]->activeVoices = voices;
                for (int v = 0; v < voices; ++v) {
                    for (int i = 0; i < ctx.frames; ++i) {
                        io.outputs[o]->voices[v][i] = io.inputs[o]->voices[v][i];
                    }
                }
            } else {
                io.outputs[o]->activeVoices = 1;
                io.outputs[o]->clear(ctx.frames);
            }
        }

        const int step = std::clamp(static_cast<int>(std::round(getParam(0, 1.0f))), 1, 12);
        const float gain = getParam(1, 1.0f);
        const PolySignal* in1 = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* in2 = io.inputs.size() > 1 ? io.inputs[1] : nullptr;

        std::array<float, kMaxBlockSize> ch1{};
        std::array<float, kMaxBlockSize> ch2{};
        if (in1) in1->foldToMono(ch1.data(), ctx.frames);
        if (in2) in2->foldToMono(ch2.data(), ctx.frames);

        for (int i = 0; i < ctx.frames; ++i) {
            ring1_[wp_] = std::clamp(ch1[i] * 0.2f * gain, -1.0f, 1.0f);
            ring2_[wp_] = std::clamp(ch2[i] * 0.2f * gain, -1.0f, 1.0f);
            if (++wp_ >= kRingSize) wp_ = 0;
        }

        // Rising-edge zero-crossing trigger for steady trace
        int trigStart = (wp_ - kTraceLen * step + kRingSize * 2) % kRingSize;
        for (int search = 0; search < 200; ++search) {
            const int idx = (trigStart - search + kRingSize * 2) % kRingSize;
            const int prev = (idx - 1 + kRingSize) % kRingSize;
            if (ring1_[prev] < 0.0f && ring1_[idx] >= 0.0f) {
                trigStart = idx;
                break;
            }
        }
        for (int k = 0; k < kTraceLen; ++k) {
            const int idx = (trigStart + k * step) % kRingSize;
            snap1_[k] = ring1_[idx];
            snap2_[k] = ring2_[idx];
        }
    }

private:
    std::array<float, kRingSize> ring1_{};
    std::array<float, kRingSize> ring2_{};
    std::array<float, kTraceLen> snap1_{};
    std::array<float, kTraceLen> snap2_{};
    int wp_ = 0;
};

class SpectrumModule final : public DspModule {
public:
    static constexpr int kRingSize = 512;
    static constexpr int kFftSize = 256;
    static constexpr int kNumBands = 32;

    SpectrumModule() : DspModule(ModuleType::SPECTRUM, 2, 2) {}

    void reset() override {
        ringL_.fill(0.0f);
        ringR_.fill(0.0f);
        bands_.fill(0.0f);
        wp_ = 0;
        blockCounter_ = 0;
    }

    const std::array<float, kNumBands>& bands() const { return bands_; }

    int readTelemetry(float* out, int maxFloats) const override {
        if (!out || maxFloats <= 0) return 0;
        const int n = std::min(kNumBands, maxFloats);
        for (int i = 0; i < n; ++i) out[i] = bands_[static_cast<size_t>(i)];
        return n;
    }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        for (size_t o = 0; o < io.outputs.size(); ++o) {
            if (!io.outputs[o]) continue;
            const size_t srcIdx = (o == 1 && io.inputs.size() > 1 && io.inputs[1]) ? 1 : 0;
            if (srcIdx < io.inputs.size() && io.inputs[srcIdx]) {
                const int voices = std::clamp(io.inputs[srcIdx]->activeVoices, 1, kMaxVoices);
                io.outputs[o]->activeVoices = voices;
                for (int v = 0; v < voices; ++v) {
                    for (int i = 0; i < ctx.frames; ++i) {
                        io.outputs[o]->voices[v][i] = io.inputs[srcIdx]->voices[v][i];
                    }
                }
            } else {
                io.outputs[o]->activeVoices = 1;
                io.outputs[o]->clear(ctx.frames);
            }
        }

        const float gain = getParam(1, 1.0f);
        const float avg = std::clamp(getParam(2, 0.7f), 0.0f, 0.94f);
        const int speed = std::clamp(static_cast<int>(std::round(getParam(3, 1.0f))), 0, 2);

        const PolySignal* inL = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* inR = (io.inputs.size() > 1 && io.inputs[1]) ? io.inputs[1] : inL;
        std::array<float, kMaxBlockSize> monoL{};
        std::array<float, kMaxBlockSize> monoR{};
        if (inL) inL->foldToMono(monoL.data(), ctx.frames);
        if (inR) inR->foldToMono(monoR.data(), ctx.frames);

        for (int i = 0; i < ctx.frames; ++i) {
            ringL_[wp_] = (monoL[i] + monoR[i]) * 0.1f;
            ringR_[wp_] = monoR[i] * 0.2f;
            if (++wp_ >= kRingSize) wp_ = 0;
        }

        ++blockCounter_;
        const int divisor = (speed == 0) ? 14 : ((speed == 1) ? 8 : 4);
        if (blockCounter_ % divisor != 0) return;

        // Windowed 256-pt DFT magnitude into 32 linear/log bins
        std::array<float, kFftSize> re{};
        std::array<float, kFftSize> im{};
        const int start = (wp_ - kFftSize + kRingSize) % kRingSize;
        for (int n = 0; n < kFftSize; ++n) {
            const float win = 0.5f * (1.0f - std::cos(kTwoPi * static_cast<float>(n) / static_cast<float>(kFftSize - 1)));
            re[n] = ringL_[(start + n) % kRingSize] * win;
        }

        // Radix-2 bit-reversal + Cooley-Tukey butterflies
        for (int i = 1, j = 0; i < kFftSize; ++i) {
            int bit = kFftSize >> 1;
            for (; j & bit; bit >>= 1) j ^= bit;
            j ^= bit;
            if (i < j) {
                std::swap(re[i], re[j]);
                std::swap(im[i], im[j]);
            }
        }
        for (int len = 2; len <= kFftSize; len <<= 1) {
            const float ang = -kTwoPi / static_cast<float>(len);
            const float wlenR = std::cos(ang);
            const float wlenI = std::sin(ang);
            for (int i = 0; i < kFftSize; i += len) {
                float wR = 1.0f, wI = 0.0f;
                for (int j = 0; j < len / 2; ++j) {
                    const float uR = re[i + j];
                    const float uI = im[i + j];
                    const float vR = re[i + j + len / 2] * wR - im[i + j + len / 2] * wI;
                    const float vI = re[i + j + len / 2] * wI + im[i + j + len / 2] * wR;
                    re[i + j] = uR + vR;
                    im[i + j] = uI + vI;
                    re[i + j + len / 2] = uR - vR;
                    im[i + j + len / 2] = uI - vI;
                    const float nextWR = wR * wlenR - wI * wlenI;
                    wI = wR * wlenI + wI * wlenR;
                    wR = nextWR;
                }
            }
        }

        for (int b = 0; b < kNumBands; ++b) {
            const int bin0 = (b * (kFftSize / 2)) / kNumBands;
            const int bin1 = std::max(bin0 + 1, ((b + 1) * (kFftSize / 2)) / kNumBands);
            float peak = 0.0f;
            for (int k = bin0; k < bin1; ++k) {
                const float mag = std::sqrt(re[k] * re[k] + im[k] * im[k]) / (kFftSize * 0.25f) * gain;
                peak = std::max(peak, mag);
            }
            const float clamped = std::clamp(peak, 0.0f, 1.0f);
            bands_[b] = bands_[b] * avg + clamped * (1.0f - avg);
        }
    }

private:
    std::array<float, kRingSize> ringL_{};
    std::array<float, kRingSize> ringR_{};
    std::array<float, kNumBands> bands_{};
    int wp_ = 0;
    int blockCounter_ = 0;
};

class MeterPassthroughModule final : public DspModule {
public:
    explicit MeterPassthroughModule(ModuleType type) : DspModule(type, 2, 2) {}
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        for (size_t o = 0; o < io.outputs.size(); ++o) {
            if (!io.outputs[o]) continue;
            io.outputs[o]->activeVoices = 1;
            if (o < io.inputs.size() && io.inputs[o]) {
                for (int i = 0; i < ctx.frames; ++i) {
                    io.outputs[o]->voices[0][i] = io.inputs[o]->voices[0][i];
                }
            } else {
                io.outputs[o]->clear(ctx.frames);
            }
        }
    }
};

} // namespace

std::unique_ptr<DspModule> createExtraModule(ModuleType type) {
    switch (type) {
        case ModuleType::MIDI: return std::make_unique<MidiMonoModule>();
        case ModuleType::KEYBD_1:
        case ModuleType::KEYBD_2:
        case ModuleType::TOUCH:
        case ModuleType::BTNS:
        case ModuleType::KNOBS:
        case ModuleType::NOTES:
        case ModuleType::INKEYS:
            return std::make_unique<ConstControlModule>(type);

        case ModuleType::PAD: return std::make_unique<PadSynthModule>();
        case ModuleType::DTMF: return std::make_unique<DtmfModule>();
        case ModuleType::DRUM_VOICE: return std::make_unique<DrumVoiceModule>();
        case ModuleType::MIC: return std::make_unique<MicModule>();
        case ModuleType::SAMPLER: return std::make_unique<SamplerTapeModule>(ModuleType::SAMPLER);
        case ModuleType::SPEECH: return std::make_unique<SpeechModule>();
        case ModuleType::TAPE: return std::make_unique<SamplerTapeModule>(ModuleType::TAPE);
        case ModuleType::RADIO: return std::make_unique<RadioModule>();

        case ModuleType::UNISON: return std::make_unique<UnisonModule>();

        case ModuleType::BINARY: return std::make_unique<BinaryClockModule>();
        case ModuleType::CHANCE: return std::make_unique<ChanceModule>();
        case ModuleType::LOGIC: return std::make_unique<LogicModule>();

        case ModuleType::SEQ_DRUM: return std::make_unique<SeqDrumModule>();
        case ModuleType::SEQ_CHORD: return std::make_unique<SeqChordModule>();
        case ModuleType::SEQ_GRID:
        case ModuleType::SEQ_ROLL:
        case ModuleType::SEQ_RAND:
        case ModuleType::SEQ_FISH:
        case ModuleType::SEQ_LOTTO:
        case ModuleType::SEQ_TECH:
        case ModuleType::SEQ_TWEAK:
            return std::make_unique<GenericSequencerModule>(type);

        case ModuleType::FLW: return std::make_unique<FollowerModule>();
        case ModuleType::HOLD: return std::make_unique<SampleHoldModule>();
        case ModuleType::QUANT: return std::make_unique<QuantizerModule>();
        case ModuleType::SLW: return std::make_unique<SlewModule>();
        case ModuleType::TRANS: return std::make_unique<TransposeModule>();
        case ModuleType::MUX: return std::make_unique<MuxModule>();
        case ModuleType::SOL: return std::make_unique<SolModule>();
        case ModuleType::SPL: return std::make_unique<SplModule>();

        case ModuleType::FX_BIT: return std::make_unique<BitcrushModule>();
        case ModuleType::FX_PHASE: return std::make_unique<PhaseModule>();
        case ModuleType::FX_GRAIN: return std::make_unique<GrainModule>();
        case ModuleType::FX_VINYL: return std::make_unique<VinylModule>();

        case ModuleType::FADE: return std::make_unique<CrossfadeModule>();
        case ModuleType::MIX_HEX: return std::make_unique<MixHexModule>();
        case ModuleType::LABEL:
            return std::make_unique<MeterPassthroughModule>(type);
        case ModuleType::SCOPE:
            return std::make_unique<ScopeModule>();
        case ModuleType::SPECTRUM:
            return std::make_unique<SpectrumModule>();

        default:
            return nullptr;
    }
}

} // namespace cowrack
