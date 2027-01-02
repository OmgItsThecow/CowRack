#include "cowrack/DspKernels.h"
#include "cowrack/DspModule.h"

#include <algorithm>
#include <array>
#include <cmath>
#include <string_view>

namespace cowrack {

namespace {

constexpr std::array<std::string_view, kModuleTypeCount> kModuleNames = {
    "OUT", "MIDI", "MIDI_POLY", "KEYBD_1", "KEYBD_2", "TOUCH", "BTNS", "KNOBS", "NOTES", "INKEYS",
    "VCO", "SIN", "NOISE", "PAD", "DTMF", "MIC", "SAMPLER", "SPEECH", "TAPE", "RADIO",
    "DRUM_VOICE", "PLUCK", "WT_VCO",
    "SUPERSAW", "UNISON", "FM_OP",
    "CLOCK", "BINARY", "CHANCE", "LOGIC", "EUCLID",
    "SEQ_STEP", "SEQ_DRUM", "SEQ_CHORD", "SEQ_GRID", "SEQ_ROLL",
    "SEQ_RAND", "SEQ_FISH", "SEQ_LOTTO", "SEQ_TECH", "SEQ_TWEAK",
    "VCF", "VCA", "ENV", "LFO", "ATT", "FLW", "HOLD", "MUX", "LIM",
    "QUANT", "SOL", "SLW", "SPL", "TRANS", "MATHS",
    "FX_BIT", "FX_DIST", "FX_DLY1", "FX_GRAIN", "FX_PHASE", "FX_RVB1", "FX_RVB2", "FX_VINYL", "EQ_COMP",
    "ADD", "FADE", "LABEL", "MIX_4", "MIX_HEX",
    "SCOPE", "SPECTRUM"
};

/**
 * Polyphonic VCO module (outputs: 0=SIN, 1=TRI, 2=SAW, 3=PLS; inputs: 0=PITCH, 1=FM, 2=PWM, 3=SYNC).
 */
class VcoModule final : public DspModule {
public:
    VcoModule() : DspModule(ModuleType::VCO, 4, 4) {}

    void reset() override {
        for (auto& st : voiceStates_) st = {};
    }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        const PolySignal* pitchIn = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* fmIn = io.inputs.size() > 1 ? io.inputs[1] : nullptr;
        const PolySignal* pwmIn = io.inputs.size() > 2 ? io.inputs[2] : nullptr;
        const PolySignal* syncIn = io.inputs.size() > 3 ? io.inputs[3] : nullptr;

        int voices = pitchIn ? pitchIn->activeVoices : 1;
        voices = (voices < 1) ? 1 : (voices > kMaxVoices ? kMaxVoices : voices);

        if (io.outputs.size() < 4) return;
        for (int o = 0; o < 4; ++o) {
            if (io.outputs[o]) io.outputs[o]->activeVoices = voices;
        }

        const float semi = getParam(0, 0.0f);
        const float fmAmt = getParam(1, 0.0f);
        const float pw = getParam(2, 0.5f);
        const float pwmAmt = getParam(3, 0.0f);
        const float drift = getParam(4, 0.0f);

        for (int v = 0; v < voices; ++v) {
            const float* p = (pitchIn && v < pitchIn->activeVoices) ? pitchIn->voices[v].data() : nullptr;
            const float* f = (fmIn && v < fmIn->activeVoices) ? fmIn->voices[v].data() : nullptr;
            const float* w = (pwmIn && v < pwmIn->activeVoices) ? pwmIn->voices[v].data() : nullptr;
            const float* s = (syncIn && v < syncIn->activeVoices) ? syncIn->voices[v].data() : nullptr;

            kernels::vcoVoiceBlock(
                p, f, w, s,
                io.outputs[0]->voices[v].data(),
                io.outputs[1]->voices[v].data(),
                io.outputs[2]->voices[v].data(),
                io.outputs[3]->voices[v].data(),
                voiceStates_[v],
                semi, fmAmt, pw, pwmAmt, drift,
                ctx.sampleRate, ctx.frames
            );
        }
    }

private:
    std::array<kernels::VcoState, kMaxVoices> voiceStates_{};
};

/**
 * Polyphonic ZDF State-Variable Filter (inputs: 0=IN, 1=CUT_CV, 2=RES_CV; outputs: 0=LP, 1=BP, 2=HP, 3=NOTCH).
 */
class VcfModule final : public DspModule {
public:
    VcfModule() : DspModule(ModuleType::VCF, 3, 4) {}

    void reset() override {
        for (auto& st : voiceStates_) st = {};
    }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        const PolySignal* audioIn = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* cutIn = io.inputs.size() > 1 ? io.inputs[1] : nullptr;
        const PolySignal* resIn = io.inputs.size() > 2 ? io.inputs[2] : nullptr;
        if (!audioIn || io.outputs.size() < 4) return;

        const int voices = (audioIn->activeVoices < 1) ? 1
            : (audioIn->activeVoices > kMaxVoices ? kMaxVoices : audioIn->activeVoices);

        for (int o = 0; o < 4; ++o) {
            if (io.outputs[o]) io.outputs[o]->activeVoices = voices;
        }

        const float cutoff = getParam(0, 1200.0f);
        const float res = getParam(1, 0.2f);
        const float cvAmt = getParam(2, 1.0f);
        const float drive = getParam(3, 1.0f);

        for (int v = 0; v < voices; ++v) {
            const float* c = (cutIn && v < cutIn->activeVoices) ? cutIn->voices[v].data() : nullptr;
            const float* r = (resIn && v < resIn->activeVoices) ? resIn->voices[v].data() : nullptr;
            kernels::zdfSvfBlock(
                audioIn->voices[v].data(), c, r,
                io.outputs[0]->voices[v].data(),
                io.outputs[1]->voices[v].data(),
                io.outputs[2]->voices[v].data(),
                io.outputs[3]->voices[v].data(),
                voiceStates_[v],
                cutoff, res, cvAmt, drive,
                ctx.sampleRate, ctx.frames
            );
        }
    }

private:
    std::array<kernels::ZdfSvfState, kMaxVoices> voiceStates_{};
};

/**
 * Polyphonic VCA (inputs: 0=IN, 1=CV; outputs: 0=OUT).
 */
class VcaModule final : public DspModule {
public:
    VcaModule() : DspModule(ModuleType::VCA, 2, 1) {}

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        const PolySignal* in = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* cv = io.inputs.size() > 1 ? io.inputs[1] : nullptr;
        if (!in || io.outputs.empty() || !io.outputs[0]) return;

        const int voices = (in->activeVoices < 1) ? 1
            : (in->activeVoices > kMaxVoices ? kMaxVoices : in->activeVoices);
        io.outputs[0]->activeVoices = voices;

        const float level = getParam(0, 1.0f);
        for (int v = 0; v < voices; ++v) {
            const float* cvPtr = (cv && v < cv->activeVoices) ? cv->voices[v].data() : nullptr;
            for (int i = 0; i < ctx.frames; ++i) {
                const float g = cvPtr ? (cvPtr[i] * 0.2f) * level : level;
                io.outputs[0]->voices[v][i] = kernels::sanitizef(in->voices[v][i] * g);
            }
        }
    }
};

/**
 * Master stereo OUT module (inputs: 0=L, 1=R; outputs: 0=L, 1=R after 5V soft clip).
 * Automatically folds polyphonic inputs down to stereo.
 */
class OutModule final : public DspModule {
public:
    OutModule() : DspModule(ModuleType::OUT, 2, 2) {}

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.size() < 2 || !io.outputs[0] || !io.outputs[1]) return;
        io.outputs[0]->activeVoices = 1;
        io.outputs[1]->activeVoices = 1;

        const PolySignal* inL = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* inR = io.inputs.size() > 1 ? io.inputs[1] : inL;

        const float masterGain = getParam(0, 0.8f);
        if (inL) {
            inL->foldToMono(io.outputs[0]->voices[0].data(), ctx.frames);
            for (int i = 0; i < ctx.frames; ++i) {
                io.outputs[0]->voices[0][i] *= masterGain;
            }
            kernels::softClip5VBlock(io.outputs[0]->voices[0].data(), ctx.frames);
        } else {
            io.outputs[0]->clear(ctx.frames);
        }

        if (inR) {
            inR->foldToMono(io.outputs[1]->voices[0].data(), ctx.frames);
            for (int i = 0; i < ctx.frames; ++i) {
                io.outputs[1]->voices[0][i] *= masterGain;
            }
            kernels::softClip5VBlock(io.outputs[1]->voices[0].data(), ctx.frames);
        } else {
            io.outputs[1]->clear(ctx.frames);
        }
    }
};

/**
 * Polyphonic SUPERSAW (inputs: 0=PITCH, 1=ENV; outputs: 0=L, 1=R).
 */
class SupersawModule final : public DspModule {
public:
    SupersawModule() : DspModule(ModuleType::SUPERSAW, 2, 2) {}

    void reset() override {
        for (auto& vp : phases_) vp.fill(0.0f);
    }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.size() < 2 || !io.outputs[0] || !io.outputs[1]) return;
        const PolySignal* pitchIn = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* envIn = io.inputs.size() > 1 ? io.inputs[1] : nullptr;
        const int voices = pitchIn ? std::clamp(pitchIn->activeVoices, 1, kMaxVoices) : 1;
        io.outputs[0]->activeVoices = voices;
        io.outputs[1]->activeVoices = voices;

        static constexpr float kDetuneTable[9] = {
            0.0f, -0.0195f, 0.0195f, -0.0628f, 0.0628f, -0.11f, 0.11f, -0.17f, 0.17f
        };
        const int waves = static_cast<int>(getParam(0, 7.0f));
        const float detune = getParam(1, 0.55f);
        const float gain = getParam(2, 0.8f);

        for (int v = 0; v < voices; ++v) {
            const float* p = (pitchIn && v < pitchIn->activeVoices) ? pitchIn->voices[v].data() : nullptr;
            const float* e = (envIn && v < envIn->activeVoices) ? envIn->voices[v].data() : nullptr;
            kernels::supersawBlock(
                io.outputs[0]->voices[v].data(),
                io.outputs[1]->voices[v].data(),
                p, e, phases_[v].data(), kDetuneTable,
                waves, detune, gain, ctx.sampleRate, ctx.frames
            );
        }
    }

private:
    std::array<std::array<float, 9>, kMaxVoices> phases_{};
};

/**
 * Simple stereo ping-pong delay (FX:DLY1) (inputs: 0=L, 1=R, 2=TIME_CV, 3=FB_CV; outputs: 0=L, 1=R).
 */
class DelayModule final : public DspModule {
public:
    DelayModule() : DspModule(ModuleType::FX_DLY1, 4, 2) {}

    void reset() override {
        state_ = {};
    }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.size() < 2 || !io.outputs[0] || !io.outputs[1]) return;
        const PolySignal* inL = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* inR = (io.inputs.size() > 1 && io.inputs[1]) ? io.inputs[1] : inL;
        const PolySignal* tCv = io.inputs.size() > 2 ? io.inputs[2] : nullptr;
        const PolySignal* fCv = io.inputs.size() > 3 ? io.inputs[3] : nullptr;
        io.outputs[0]->activeVoices = 1;
        io.outputs[1]->activeVoices = 1;

        std::array<float, kMaxBlockSize> monoL{};
        std::array<float, kMaxBlockSize> monoR{};
        if (inL) inL->foldToMono(monoL.data(), ctx.frames);
        if (inR) inR->foldToMono(monoR.data(), ctx.frames);

        kernels::stereoDelayBlock(
            monoL.data(), monoR.data(),
            tCv ? tCv->voices[0].data() : nullptr,
            fCv ? fCv->voices[0].data() : nullptr,
            io.outputs[0]->voices[0].data(),
            io.outputs[1]->voices[0].data(),
            state_,
            getParam(0, 250.0f), getParam(1, 375.0f), getParam(2, 0.42f),
            getParam(3, 0.5f), getParam(4, 4500.0f), getParam(5, 0.35f),
            0.0f, ctx.sampleRate, ctx.frames
        );
    }

private:
    kernels::StereoDelayState state_{};
};

/**
 * Stereo Freeverb (FX:RVB1) (inputs: 0=L, 1=R, 2=SIZE_CV; outputs: 0=L, 1=R).
 */
class FreeverbModule final : public DspModule {
public:
    FreeverbModule() : DspModule(ModuleType::FX_RVB1, 3, 2) {}

    void reset() override {
        state_ = {};
    }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.size() < 2 || !io.outputs[0] || !io.outputs[1]) return;
        const PolySignal* inL = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* inR = (io.inputs.size() > 1 && io.inputs[1]) ? io.inputs[1] : inL;
        const PolySignal* sizeCv = io.inputs.size() > 2 ? io.inputs[2] : nullptr;
        io.outputs[0]->activeVoices = 1;
        io.outputs[1]->activeVoices = 1;

        std::array<float, kMaxBlockSize> monoL{};
        std::array<float, kMaxBlockSize> monoR{};
        if (inL) inL->foldToMono(monoL.data(), ctx.frames);
        if (inR) inR->foldToMono(monoR.data(), ctx.frames);

        kernels::freeverbBlock(
            monoL.data(), monoR.data(),
            sizeCv ? sizeCv->voices[0].data() : nullptr,
            io.outputs[0]->voices[0].data(),
            io.outputs[1]->voices[0].data(),
            state_,
            getParam(0, 0.72f), getParam(1, 0.35f), getParam(2, 1.0f), getParam(3, 0.3f),
            ctx.frames
        );
    }

private:
    kernels::FreeverbState state_{};
};

/**
 * Polyphonic ADSR Envelope (inputs: 0=GATE; outputs: 0=ENV).
 */
class EnvModule final : public DspModule {
public:
    EnvModule() : DspModule(ModuleType::ENV, 1, 1) {}

    void reset() override {
        levels_.fill(0.0f);
        stages_.fill(0);
    }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.empty() || !io.outputs[0]) return;
        const PolySignal* gateIn = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const int voices = gateIn ? std::clamp(gateIn->activeVoices, 1, kMaxVoices) : 1;
        io.outputs[0]->activeVoices = voices;

        const float atk = std::max(0.001f, getParam(0, 0.01f));
        const float dec = std::max(0.001f, getParam(1, 0.2f));
        const float sus = std::clamp(getParam(2, 0.7f), 0.0f, 1.0f);
        const float rel = std::max(0.001f, getParam(3, 0.3f));

        const float atkRate = 1.0f / (atk * ctx.sampleRate);
        const float decRate = 1.0f / (dec * ctx.sampleRate);
        const float relRate = 1.0f / (rel * ctx.sampleRate);

        for (int v = 0; v < voices; ++v) {
            float lvl = levels_[v];
            int stg = stages_[v]; // 0=idle, 1=atk, 2=dec, 3=sus, 4=rel
            for (int i = 0; i < ctx.frames; ++i) {
                const bool gate = gateIn && (gateIn->voices[v][i] > 1.5f);
                if (gate) {
                    if (stg == 0 || stg == 4) stg = 1;
                } else {
                    if (stg != 0) stg = 4;
                }

                if (stg == 1) {
                    lvl += atkRate;
                    if (lvl >= 1.0f) { lvl = 1.0f; stg = 2; }
                } else if (stg == 2) {
                    lvl -= decRate * (1.0f - sus);
                    if (lvl <= sus) { lvl = sus; stg = 3; }
                } else if (stg == 3) {
                    lvl = sus;
                } else if (stg == 4) {
                    lvl -= relRate * std::max(lvl, 0.05f);
                    if (lvl <= 0.0f) { lvl = 0.0f; stg = 0; }
                }
                io.outputs[0]->voices[v][i] = lvl * 5.0f;
            }
            levels_[v] = lvl;
            stages_[v] = stg;
        }
    }

private:
    std::array<float, kMaxVoices> levels_{};
    std::array<int, kMaxVoices> stages_{};
};

/**
 * Basic LFO (outputs: 0=SIN, 1=TRI, 2=SQR).
 */
class LfoModule final : public DspModule {
public:
    LfoModule() : DspModule(ModuleType::LFO, 1, 3) {}

    void reset() override { phase_ = 0.0f; }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.size() < 3) return;
        for (int o = 0; o < 3; ++o) {
            if (io.outputs[o]) io.outputs[o]->activeVoices = 1;
        }
        const float rateHz = std::clamp(getParam(0, 2.0f), 0.02f, 40.0f);
        const float dt = rateHz / ctx.sampleRate;
        for (int i = 0; i < ctx.frames; ++i) {
            phase_ += dt;
            if (phase_ >= 1.0f) phase_ -= 1.0f;
            if (io.outputs[0]) io.outputs[0]->voices[0][i] = std::sin(phase_ * kTwoPi) * 5.0f;
            if (io.outputs[1]) io.outputs[1]->voices[0][i] = (1.0f - 4.0f * std::fabs(phase_ - 0.5f)) * 5.0f;
            if (io.outputs[2]) io.outputs[2]->voices[0][i] = (phase_ < 0.5f ? 5.0f : -5.0f);
        }
    }

private:
    float phase_ = 0.0f;
};

/**
 * Polyphonic MIDI:POLY source (outputs: 0=POLY_CV, 1=POLY_GATE, 2=POLY_VEL).
 * Supports direct noteOn/noteOff for lock-free host injection (VST3 / iOS / Android).
 */
class MidiPolyModule final : public DspModule {
public:
    MidiPolyModule() : DspModule(ModuleType::MIDI_POLY, 0, 3) {
        notes_.fill(60);
        vels_.fill(0.0f);
        gates_.fill(false);
    }

    void noteOn(int midiNote, float velocity) override {
        for (int v = 0; v < kMaxVoices; ++v) {
            if (!gates_[v]) {
                notes_[v] = std::clamp(midiNote, 0, 127);
                vels_[v] = std::clamp(velocity, 0.0f, 1.0f);
                gates_[v] = true;
                return;
            }
        }
        // Simple voice steal on voice 0 if all 8 voices are held.
        notes_[0] = std::clamp(midiNote, 0, 127);
        vels_[0] = std::clamp(velocity, 0.0f, 1.0f);
        gates_[0] = true;
    }

    void noteOff(int midiNote) override {
        for (int v = 0; v < kMaxVoices; ++v) {
            if (gates_[v] && notes_[v] == midiNote) {
                gates_[v] = false;
            }
        }
    }

    void reset() override {
        gates_.fill(false);
        vels_.fill(0.0f);
    }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.size() < 3) return;
        for (int o = 0; o < 3; ++o) {
            if (io.outputs[o]) io.outputs[o]->activeVoices = kMaxVoices;
        }
        for (int v = 0; v < kMaxVoices; ++v) {
            const float cv = (static_cast<float>(notes_[v]) - 60.0f) / 12.0f;
            const float gate = gates_[v] ? 5.0f : 0.0f;
            const float vel = vels_[v] * 5.0f;
            for (int i = 0; i < ctx.frames; ++i) {
                if (io.outputs[0]) io.outputs[0]->voices[v][i] = cv;
                if (io.outputs[1]) io.outputs[1]->voices[v][i] = gate;
                if (io.outputs[2]) io.outputs[2]->voices[v][i] = vel;
            }
        }
    }

private:
    std::array<int, kMaxVoices> notes_{};
    std::array<float, kMaxVoices> vels_{};
    std::array<bool, kMaxVoices> gates_{};
};

/**
 * Polyphonic 2-Operator PM/FM synth (inputs: 0=PITCH, 1=MOD_INDEX_CV; outputs: 0=OUT).
 */
class FmOpModule final : public DspModule {
public:
    FmOpModule() : DspModule(ModuleType::FM_OP, 2, 1) {}

    void reset() override {
        carrierPhase_.fill(0.0f);
        modPhase_.fill(0.0f);
    }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.empty() || !io.outputs[0]) return;
        const PolySignal* pitchIn = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* idxCv = io.inputs.size() > 1 ? io.inputs[1] : nullptr;
        const int voices = pitchIn ? std::clamp(pitchIn->activeVoices, 1, kMaxVoices) : 1;
        io.outputs[0]->activeVoices = voices;

        const float ratio = std::clamp(getParam(0, 2.0f), 0.25f, 16.0f);
        const float baseIdx = std::clamp(getParam(1, 2.5f), 0.0f, 12.0f);
        const float gain = std::clamp(getParam(2, 0.85f), 0.0f, 2.0f);
        const float invSr = 1.0f / std::max(ctx.sampleRate, 8000.0f);

        for (int v = 0; v < voices; ++v) {
            float cPh = carrierPhase_[v];
            float mPh = modPhase_[v];
            const float* pPtr = (pitchIn && v < pitchIn->activeVoices) ? pitchIn->voices[v].data() : nullptr;
            const float* iPtr = (idxCv && v < idxCv->activeVoices) ? idxCv->voices[v].data() : nullptr;
            for (int i = 0; i < ctx.frames; ++i) {
                const float cv = pPtr ? std::clamp(pPtr[i], -6.0f, 6.0f) : -1.0f;
                const float f = std::clamp(kC4Freq * std::exp2(cv), 15.0f, 16000.0f);
                const float idx = std::max(0.0f, baseIdx + (iPtr ? iPtr[i] * 0.5f : 0.0f));
                mPh += (f * ratio) * invSr;
                if (mPh >= 1.0f) mPh -= std::floor(mPh);
                cPh += f * invSr;
                if (cPh >= 1.0f) cPh -= std::floor(cPh);
                const float mod = std::sin(mPh * kTwoPi) * idx;
                io.outputs[0]->voices[v][i] = kernels::sanitizef(std::sin(cPh * kTwoPi + mod) * 5.0f * gain);
            }
            carrierPhase_[v] = cPh;
            modPhase_[v] = mPh;
        }
    }

private:
    std::array<float, kMaxVoices> carrierPhase_{};
    std::array<float, kMaxVoices> modPhase_{};
};

/**
 * Polyphonic Karplus-Strong plucked string (inputs: 0=PITCH, 1=TRIG; outputs: 0=OUT).
 */
class PluckModule final : public DspModule {
public:
    static constexpr int kMaxDelay = 2048;

    PluckModule() : DspModule(ModuleType::PLUCK, 2, 1) {}

    void reset() override {
        for (auto& buf : delayBufs_) buf.fill(0.0f);
        writePos_.fill(0);
        prevGate_.fill(false);
        lpState_.fill(0.0f);
        seed_ = 0x12345678u;
    }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.empty() || !io.outputs[0]) return;
        const PolySignal* pitchIn = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* trigIn = io.inputs.size() > 1 ? io.inputs[1] : nullptr;
        const int voices = pitchIn ? std::clamp(pitchIn->activeVoices, 1, kMaxVoices) : 1;
        io.outputs[0]->activeVoices = voices;

        const float decay = std::clamp(getParam(0, 0.992f), 0.7f, 0.999f);
        const float damp = std::clamp(getParam(1, 0.45f), 0.05f, 0.95f);
        const float sr = std::max(ctx.sampleRate, 8000.0f);

        for (int v = 0; v < voices; ++v) {
            auto& buf = delayBufs_[v];
            int wp = writePos_[v];
            bool pGate = prevGate_[v];
            float lp = lpState_[v];
            const float* pPtr = (pitchIn && v < pitchIn->activeVoices) ? pitchIn->voices[v].data() : nullptr;
            const float* tPtr = (trigIn && v < trigIn->activeVoices) ? trigIn->voices[v].data() : nullptr;

            for (int i = 0; i < ctx.frames; ++i) {
                const float cv = pPtr ? std::clamp(pPtr[i], -4.0f, 5.0f) : 0.0f;
                const float f = std::clamp(kC4Freq * std::exp2(cv), 40.0f, 4000.0f);
                const int dLen = std::clamp(static_cast<int>(sr / f), 8, kMaxDelay - 2);

                const bool gate = tPtr && (tPtr[i] > 1.5f);
                if (gate && !pGate) {
                    for (int k = 0; k < dLen; ++k) {
                        seed_ = seed_ * 1664525u + 1013904223u;
                        const float n = (static_cast<float>(seed_ >> 8) / 8388608.0f) - 1.0f;
                        int idx = wp - k;
                        if (idx < 0) idx += kMaxDelay;
                        buf[idx] = n * 4.5f;
                    }
                }
                pGate = gate;

                int rp = wp - dLen;
                if (rp < 0) rp += kMaxDelay;
                const float sample = buf[rp];
                lp = lp + (sample - lp) * (1.0f - damp);
                buf[wp] = kernels::sanitizef(lp * decay);
                if (++wp >= kMaxDelay) wp = 0;
                io.outputs[0]->voices[v][i] = kernels::sanitizef(sample);
            }
            writePos_[v] = wp;
            prevGate_[v] = pGate;
            lpState_[v] = lp;
        }
    }

private:
    std::array<std::array<float, kMaxDelay>, kMaxVoices> delayBufs_{};
    std::array<int, kMaxVoices> writePos_{};
    std::array<bool, kMaxVoices> prevGate_{};
    std::array<float, kMaxVoices> lpState_{};
    uint32_t seed_ = 0x12345678u;
};

/**
 * 4-Channel Mixer (inputs: 0..3; outputs: 0=MIX).
 */
class Mix4Module final : public DspModule {
public:
    Mix4Module() : DspModule(ModuleType::MIX_4, 4, 1) {}

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.empty() || !io.outputs[0]) return;
        io.outputs[0]->activeVoices = 1;
        io.outputs[0]->clear(ctx.frames);
        float* dst = io.outputs[0]->voices[0].data();
        std::array<float, kMaxBlockSize> tmp{};

        for (size_t ch = 0; ch < 4 && ch < io.inputs.size(); ++ch) {
            if (!io.inputs[ch]) continue;
            const float gain = getParam(static_cast<int>(ch), 0.7f);
            io.inputs[ch]->foldToMono(tmp.data(), ctx.frames);
            kernels::mixAddBlock(dst, tmp.data(), gain, ctx.frames);
        }
    }
};

/**
 * Soft/hard overdrive distortion (FX:DIST) (inputs: 0=IN; outputs: 0=OUT).
 */
class DistModule final : public DspModule {
public:
    DistModule() : DspModule(ModuleType::FX_DIST, 1, 1) {}

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        const PolySignal* in = !io.inputs.empty() ? io.inputs[0] : nullptr;
        if (!in || io.outputs.empty() || !io.outputs[0]) return;
        const int voices = std::clamp(in->activeVoices, 1, kMaxVoices);
        io.outputs[0]->activeVoices = voices;

        const float drive = std::clamp(getParam(0, 2.5f), 0.5f, 20.0f);
        const float mix = std::clamp(getParam(1, 0.7f), 0.0f, 1.0f);

        for (int v = 0; v < voices; ++v) {
            for (int i = 0; i < ctx.frames; ++i) {
                const float dry = in->voices[v][i];
                const float wet = 5.0f * std::tanh(kernels::sanitizef(dry * 0.2f * drive));
                io.outputs[0]->voices[v][i] = dry + (wet - dry) * mix;
            }
        }
    }
};

/**
 * Master BPM-synced CLOCK (outputs: 0=CLK, 1=DIV2, 2=DIV4, 3=RESET).
 */
class ClockModule final : public DspModule {
public:
    ClockModule() : DspModule(ModuleType::CLOCK, 0, 4) {}

    void reset() override {
        phase_ = 0.0;
        stepCount_ = 0;
    }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.size() < 4) return;
        for (int o = 0; o < 4; ++o) {
            if (io.outputs[o]) io.outputs[o]->activeVoices = 1;
        }
        const float bpm = getParam(0, ctx.masterBpm);
        const float div = std::max(0.25f, getParam(1, 4.0f)); // 4 = 16th notes
        const double pulsesPerSec = (std::clamp(bpm, 20.0f, 300.0f) / 60.0) * div;
        const double inc = pulsesPerSec / std::max(ctx.sampleRate, 8000.0f);

        for (int i = 0; i < ctx.frames; ++i) {
            if (!ctx.playing) {
                for (int o = 0; o < 4; ++o) {
                    if (io.outputs[o]) io.outputs[o]->voices[0][i] = 0.0f;
                }
                continue;
            }
            const bool edge = (phase_ == 0.0) || (phase_ + inc >= 1.0);
            phase_ += inc;
            if (phase_ >= 1.0) {
                phase_ -= 1.0;
                stepCount_++;
            }
            const bool gate = phase_ < 0.25;
            if (io.outputs[0]) io.outputs[0]->voices[0][i] = gate ? 5.0f : 0.0f;
            if (io.outputs[1]) io.outputs[1]->voices[0][i] = (gate && (stepCount_ % 2 == 0)) ? 5.0f : 0.0f;
            if (io.outputs[2]) io.outputs[2]->voices[0][i] = (gate && (stepCount_ % 4 == 0)) ? 5.0f : 0.0f;
            if (io.outputs[3]) io.outputs[3]->voices[0][i] = (edge && (stepCount_ % 16 == 0)) ? 5.0f : 0.0f;
        }
    }

private:
    double phase_ = 0.0;
    int stepCount_ = 0;
};

/**
 * 4-Channel Euclidean Rhythm Generator (inputs: 0=CLK; outputs: 0..3=TRIG_CH0..3).
 */
class EuclidModule final : public DspModule {
public:
    EuclidModule() : DspModule(ModuleType::EUCLID, 1, 4) {}

    void reset() override {
        prevClk_ = false;
        step_ = 0;
    }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.size() < 4) return;
        for (int o = 0; o < 4; ++o) {
            if (io.outputs[o]) io.outputs[o]->activeVoices = 1;
        }
        const PolySignal* clkIn = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const int steps = std::clamp(static_cast<int>(getParam(0, 16.0f)), 1, 32);
        const std::array<int, 4> fills = {
            std::clamp(static_cast<int>(getParam(1, 4.0f)), 0, steps),
            std::clamp(static_cast<int>(getParam(2, 5.0f)), 0, steps),
            std::clamp(static_cast<int>(getParam(3, 7.0f)), 0, steps),
            std::clamp(static_cast<int>(getParam(4, 3.0f)), 0, steps)
        };

        for (int i = 0; i < ctx.frames; ++i) {
            const bool clk = clkIn && (clkIn->voices[0][i] > 1.5f);
            if (clk && !prevClk_) {
                step_ = (step_ + 1) % steps;
            }
            prevClk_ = clk;
            for (int ch = 0; ch < 4; ++ch) {
                if (!io.outputs[ch]) continue;
                const bool hit = (fills[ch] > 0) && (((step_ * fills[ch]) % steps) < fills[ch]);
                io.outputs[ch]->voices[0][i] = (clk && hit) ? 5.0f : 0.0f;
            }
        }
    }

private:
    bool prevClk_ = false;
    int step_ = 0;
};

/**
 * 8-Step Sequencer (inputs: 0=CLK, 1=RESET; outputs: 0=CV, 1=GATE).
 */
class SeqStepModule final : public DspModule {
public:
    SeqStepModule() : DspModule(ModuleType::SEQ_STEP, 2, 2) {}

    void reset() override {
        prevClk_ = false;
        step_ = 0;
    }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.size() < 2) return;
        if (io.outputs[0]) io.outputs[0]->activeVoices = 1;
        if (io.outputs[1]) io.outputs[1]->activeVoices = 1;

        const PolySignal* clkIn = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* rstIn = io.inputs.size() > 1 ? io.inputs[1] : nullptr;
        const int length = std::clamp(static_cast<int>(getParam(8, 8.0f)), 1, 8);

        for (int i = 0; i < ctx.frames; ++i) {
            if (rstIn && rstIn->voices[0][i] > 1.5f) {
                step_ = 0;
            }
            const bool clk = clkIn && (clkIn->voices[0][i] > 1.5f);
            if (clk && !prevClk_) {
                step_ = (step_ + 1) % length;
            }
            prevClk_ = clk;
            const float cv = getParam(step_, (step_ % 3 == 0) ? 0.0f : 0.25f);
            if (io.outputs[0]) io.outputs[0]->voices[0][i] = cv;
            if (io.outputs[1]) io.outputs[1]->voices[0][i] = clk ? 5.0f : 0.0f;
        }
    }

private:
    bool prevClk_ = false;
    int step_ = 0;
};

/**
 * Polyphonic Morphing Wavetable Oscillator (WT:VCO)
 * (inputs: 0=PITCH, 1=MORPH_CV, 2=FOLD_CV; outputs: 0=OUT).
 */
class WtVcoModule final : public DspModule {
public:
    WtVcoModule() : DspModule(ModuleType::WT_VCO, 3, 1) {}

    void reset() override { phases_.fill(0.0f); }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.empty() || !io.outputs[0]) return;
        const PolySignal* pitchIn = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* morphCv = io.inputs.size() > 1 ? io.inputs[1] : nullptr;
        const PolySignal* foldCv = io.inputs.size() > 2 ? io.inputs[2] : nullptr;
        const int voices = pitchIn ? std::clamp(pitchIn->activeVoices, 1, kMaxVoices) : 1;
        io.outputs[0]->activeVoices = voices;

        const float baseMorph = std::clamp(getParam(0, 0.35f), 0.0f, 1.0f);
        const float baseFold = std::clamp(getParam(1, 0.2f), 0.0f, 1.0f);
        const float invSr = 1.0f / std::max(ctx.sampleRate, 8000.0f);

        for (int v = 0; v < voices; ++v) {
            float ph = phases_[v];
            const float* pPtr = (pitchIn && v < pitchIn->activeVoices) ? pitchIn->voices[v].data() : nullptr;
            const float* mPtr = (morphCv && v < morphCv->activeVoices) ? morphCv->voices[v].data() : nullptr;
            const float* fPtr = (foldCv && v < foldCv->activeVoices) ? foldCv->voices[v].data() : nullptr;
            for (int i = 0; i < ctx.frames; ++i) {
                const float cv = pPtr ? std::clamp(pPtr[i], -6.0f, 6.0f) : 0.0f;
                const float freq = std::clamp(kC4Freq * std::exp2(cv), 15.0f, 16000.0f);
                ph += freq * invSr;
                if (ph >= 1.0f) ph -= std::floor(ph);

                const float morph = std::clamp(baseMorph + (mPtr ? mPtr[i] * 0.1f : 0.0f), 0.0f, 1.0f);
                const float fold = std::clamp(baseFold + (fPtr ? fPtr[i] * 0.1f : 0.0f), 0.0f, 1.0f);

                const float s0 = std::sin(ph * kTwoPi);
                const float s1 = 1.0f - 4.0f * std::fabs(ph - 0.5f);
                const float s2 = 1.0f - 2.0f * ph;
                float wave = (morph < 0.5f)
                    ? (s0 + (s1 - s0) * (morph * 2.0f))
                    : (s1 + (s2 - s1) * ((morph - 0.5f) * 2.0f));
                if (fold > 0.01f) {
                    wave = std::sin(wave * (1.0f + fold * 4.5f));
                }
                io.outputs[0]->voices[v][i] = kernels::sanitizef(wave * 5.0f);
            }
            phases_[v] = ph;
        }
    }

private:
    std::array<float, kMaxVoices> phases_{};
};

/**
 * Dual Rise/Fall Function Generator (MATHS)
 * (inputs: 0=TRIG_A, 1=TRIG_B; outputs: 0=OUT_A, 1=OUT_B, 2=SUM, 3=EOC_A).
 */
class MathsModule final : public DspModule {
public:
    MathsModule() : DspModule(ModuleType::MATHS, 2, 4) {}

    void reset() override {
        lvl_ = {0.0f, 0.0f};
        rising_ = {false, false};
        prevTrig_ = {false, false};
    }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.size() < 4) return;
        for (int o = 0; o < 4; ++o) {
            if (io.outputs[o]) io.outputs[o]->activeVoices = 1;
        }
        const float sr = std::max(ctx.sampleRate, 8000.0f);
        const std::array<float, 2> riseRate = {
            1.0f / (std::max(0.001f, getParam(0, 0.05f)) * sr),
            1.0f / (std::max(0.001f, getParam(2, 0.1f)) * sr)
        };
        const std::array<float, 2> fallRate = {
            1.0f / (std::max(0.001f, getParam(1, 0.25f)) * sr),
            1.0f / (std::max(0.001f, getParam(3, 0.4f)) * sr)
        };
        const bool cycleA = getParam(4, 1.0f) > 0.5f;

        for (int i = 0; i < ctx.frames; ++i) {
            float eocA = 0.0f;
            for (int ch = 0; ch < 2; ++ch) {
                const bool trig = (static_cast<size_t>(ch) < io.inputs.size() && io.inputs[ch])
                    ? (io.inputs[ch]->voices[0][i] > 1.5f)
                    : false;
                if (trig && !prevTrig_[ch]) rising_[ch] = true;
                prevTrig_[ch] = trig;

                if (rising_[ch]) {
                    lvl_[ch] += riseRate[ch];
                    if (lvl_[ch] >= 1.0f) { lvl_[ch] = 1.0f; rising_[ch] = false; }
                } else {
                    lvl_[ch] -= fallRate[ch];
                    if (lvl_[ch] <= 0.0f) {
                        lvl_[ch] = 0.0f;
                        if (ch == 0) {
                            eocA = 5.0f;
                            if (cycleA) rising_[0] = true;
                        }
                    }
                }
            }
            const float a = lvl_[0] * 5.0f;
            const float b = lvl_[1] * 5.0f;
            if (io.outputs[0]) io.outputs[0]->voices[0][i] = a;
            if (io.outputs[1]) io.outputs[1]->voices[0][i] = b;
            if (io.outputs[2]) io.outputs[2]->voices[0][i] = kernels::sanitizef((a + b) * 0.5f);
            if (io.outputs[3]) io.outputs[3]->voices[0][i] = eocA;
        }
    }

private:
    std::array<float, 2> lvl_{};
    std::array<bool, 2> rising_{};
    std::array<bool, 2> prevTrig_{};
};

/**
 * Stereo 4-Band Parametric EQ + VCA Bus Compressor (EQ:COMP)
 * (inputs: 0=L, 1=R, 2=SC_IN; outputs: 0=L, 1=R).
 * Params: 0=thresh, 1=ratio, 2=makeup, 3=lowDb, 4=lowMidDb, 5=highMidDb, 6=highDb, 7=attackMs, 8=releaseMs
 */
class EqCompModule final : public DspModule {
public:
    EqCompModule() : DspModule(ModuleType::EQ_COMP, 3, 2) {}

    void reset() override {
        env_ = 0.0f;
        lastGrDb_ = 0.0f;
        for (auto& b : biquadState_) b.fill(0.0f);
    }

    int readTelemetry(float* out, int maxFloats) const override {
        if (!out || maxFloats < 1) return 0;
        out[0] = lastGrDb_;
        return 1;
    }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.size() < 2 || !io.outputs[0] || !io.outputs[1]) return;
        const PolySignal* inL = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* inR = (io.inputs.size() > 1 && io.inputs[1]) ? io.inputs[1] : inL;
        const PolySignal* sc = io.inputs.size() > 2 ? io.inputs[2] : nullptr;
        io.outputs[0]->activeVoices = 1;
        io.outputs[1]->activeVoices = 1;

        std::array<float, kMaxBlockSize> monoL{};
        std::array<float, kMaxBlockSize> monoR{};
        std::array<float, kMaxBlockSize> scBuf{};
        if (inL) inL->foldToMono(monoL.data(), ctx.frames);
        if (inR) inR->foldToMono(monoR.data(), ctx.frames);
        if (sc) sc->foldToMono(scBuf.data(), ctx.frames);

        const float sr = std::max(ctx.sampleRate, 8000.0f);
        const float thresh = std::clamp(getParam(0, 2.5f), 0.1f, 5.0f);
        const float ratio = std::clamp(getParam(1, 4.0f), 1.0f, 12.0f);
        const float makeup = std::clamp(getParam(2, 1.0f), 0.25f, 3.0f);
        const float bandDb[4] = {
            std::clamp(getParam(3, 0.0f), -12.0f, 12.0f),
            std::clamp(getParam(4, 0.0f), -12.0f, 12.0f),
            std::clamp(getParam(5, 0.0f), -12.0f, 12.0f),
            std::clamp(getParam(6, 0.0f), -12.0f, 12.0f)
        };
        const float atkMs = std::clamp(getParam(7, 8.0f), 0.5f, 100.0f);
        const float relMs = std::clamp(getParam(8, 120.0f), 10.0f, 1000.0f);
        const float atkCoeff = 1.0f - std::exp(-1.0f / (atkMs * 0.001f * sr));
        const float relCoeff = 1.0f - std::exp(-1.0f / (relMs * 0.001f * sr));

        // 4-band peaking/shelving EQ (100Hz, 400Hz, 2400Hz, 8000Hz)
        static constexpr float kBandFreqs[4] = {100.0f, 400.0f, 2400.0f, 8000.0f};
        static constexpr float kBandQ[4] = {0.707f, 1.0f, 1.0f, 0.707f};
        for (int b = 0; b < 4; ++b) {
            if (std::fabs(bandDb[b]) < 0.05f) continue;
            const float A = std::pow(10.0f, bandDb[b] / 40.0f);
            const float w0 = kTwoPi * std::min(kBandFreqs[b], sr * 0.42f) / sr;
            const float cosW = std::cos(w0);
            const float sinW = std::sin(w0);
            const float alpha = sinW / (2.0f * kBandQ[b]);
            const float b0 = 1.0f + alpha * A;
            const float b1 = -2.0f * cosW;
            const float b2 = 1.0f - alpha * A;
            const float a0 = 1.0f + alpha / A;
            const float a1 = -2.0f * cosW;
            const float a2 = 1.0f - alpha / A;
            const float invA0 = 1.0f / a0;
            const float nb0 = b0 * invA0, nb1 = b1 * invA0, nb2 = b2 * invA0;
            const float na1 = a1 * invA0, na2 = a2 * invA0;

            float& z1L = biquadState_[static_cast<size_t>(b)][0];
            float& z2L = biquadState_[static_cast<size_t>(b)][1];
            float& z1R = biquadState_[static_cast<size_t>(b)][2];
            float& z2R = biquadState_[static_cast<size_t>(b)][3];
            for (int i = 0; i < ctx.frames; ++i) {
                const float xL = monoL[i];
                const float yL = nb0 * xL + z1L;
                z1L = nb1 * xL - na1 * yL + z2L;
                z2L = nb2 * xL - na2 * yL;
                monoL[i] = kernels::sanitizef(yL);

                const float xR = monoR[i];
                const float yR = nb0 * xR + z1R;
                z1R = nb1 * xR - na1 * yR + z2R;
                z2R = nb2 * xR - na2 * yR;
                monoR[i] = kernels::sanitizef(yR);
            }
        }

        float minGr = 1.0f;
        for (int i = 0; i < ctx.frames; ++i) {
            const float det = sc ? std::fabs(scBuf[i]) : std::max(std::fabs(monoL[i]), std::fabs(monoR[i]));
            const float coeff = (det > env_) ? atkCoeff : relCoeff;
            env_ += (det - env_) * coeff;
            float gr = 1.0f;
            if (env_ > thresh) {
                const float over = env_ - thresh;
                const float target = thresh + over / ratio;
                gr = target / std::max(env_, 1e-4f);
            }
            if (gr < minGr) minGr = gr;
            const float gain = gr * makeup;
            io.outputs[0]->voices[0][i] = kernels::sanitizef(monoL[i] * gain);
            io.outputs[1]->voices[0][i] = kernels::sanitizef(monoR[i] * gain);
        }
        lastGrDb_ = 20.0f * std::log10(std::max(minGr, 1e-4f));
    }

private:
    float env_ = 0.0f;
    float lastGrDb_ = 0.0f;
    std::array<std::array<float, 4>, 4> biquadState_{};
};

/**
 * Stereo Shimmer FDN Reverb (FX:RVB2) (inputs: 0=L, 1=R, 2=SHIM_CV; outputs: 0=L, 1=R).
 */
class ShimmerModule final : public DspModule {
public:
    ShimmerModule() : DspModule(ModuleType::FX_RVB2, 3, 2) {}

    void reset() override { fdnState_ = {}; }

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.size() < 2 || !io.outputs[0] || !io.outputs[1]) return;
        const PolySignal* inL = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* inR = (io.inputs.size() > 1 && io.inputs[1]) ? io.inputs[1] : inL;
        const PolySignal* shimCv = io.inputs.size() > 2 ? io.inputs[2] : nullptr;
        io.outputs[0]->activeVoices = 1;
        io.outputs[1]->activeVoices = 1;

        std::array<float, kMaxBlockSize> monoL{};
        std::array<float, kMaxBlockSize> monoR{};
        std::array<float, kMaxBlockSize> shimBuf{};
        if (inL) inL->foldToMono(monoL.data(), ctx.frames);
        if (inR) inR->foldToMono(monoR.data(), ctx.frames);
        if (shimCv) shimCv->foldToMono(shimBuf.data(), ctx.frames);

        kernels::shimmerFdnBlock(
            monoL.data(), monoR.data(), shimCv ? shimBuf.data() : nullptr,
            io.outputs[0]->voices[0].data(),
            io.outputs[1]->voices[0].data(),
            fdnState_,
            getParam(0, 0.88f), getParam(1, 0.35f), getParam(3, 0.5f),
            getParam(4, 4500.0f), getParam(2, 0.45f),
            ctx.sampleRate, ctx.frames
        );
    }

private:
    kernels::ShimmerFdnState fdnState_{};
};

/**
 * Pure Sine oscillator (inputs: 0=PITCH; outputs: 0=SIN).
 */
class SinModule final : public DspModule {
public:
    SinModule() : DspModule(ModuleType::SIN, 1, 1) {}
    void reset() override { phases_.fill(0.0f); }
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.empty() || !io.outputs[0]) return;
        const PolySignal* pitchIn = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const int voices = pitchIn ? std::clamp(pitchIn->activeVoices, 1, kMaxVoices) : 1;
        io.outputs[0]->activeVoices = voices;
        const float semi = getParam(0, 0.0f);
        const float invSr = 1.0f / std::max(ctx.sampleRate, 8000.0f);
        for (int v = 0; v < voices; ++v) {
            float ph = phases_[v];
            const float* pPtr = (pitchIn && v < pitchIn->activeVoices) ? pitchIn->voices[v].data() : nullptr;
            for (int i = 0; i < ctx.frames; ++i) {
                const float cv = (pPtr ? pPtr[i] : 0.0f) + semi;
                const float freq = std::clamp(kC4Freq * std::exp2(std::clamp(cv, -6.0f, 8.0f)), 10.0f, 19000.0f);
                ph += freq * invSr;
                if (ph >= 1.0f) ph -= std::floor(ph);
                io.outputs[0]->voices[v][i] = std::sin(ph * kTwoPi) * 5.0f;
            }
            phases_[v] = ph;
        }
    }
private:
    std::array<float, kMaxVoices> phases_{};
};

/**
 * White/Pink-ish Noise generator (outputs: 0=WHITE, 1=PINK).
 */
class NoiseModule final : public DspModule {
public:
    NoiseModule() : DspModule(ModuleType::NOISE, 0, 2) {}
    void reset() override { seed_ = 0xDEADBEEFu; pink_ = 0.0f; }
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.size() < 2) return;
        if (io.outputs[0]) io.outputs[0]->activeVoices = 1;
        if (io.outputs[1]) io.outputs[1]->activeVoices = 1;
        for (int i = 0; i < ctx.frames; ++i) {
            seed_ = seed_ * 1664525u + 1013904223u;
            const float w = ((static_cast<float>(seed_ >> 8) / 8388608.0f) - 1.0f) * 5.0f;
            pink_ = pink_ * 0.92f + w * 0.08f;
            if (io.outputs[0]) io.outputs[0]->voices[0][i] = w;
            if (io.outputs[1]) io.outputs[1]->voices[0][i] = pink_ * 2.5f;
        }
    }
private:
    uint32_t seed_ = 0xDEADBEEFu;
    float pink_ = 0.0f;
};

/**
 * Attenuverter (inputs: 0=IN; outputs: 0=OUT).
 */
class AttModule final : public DspModule {
public:
    AttModule() : DspModule(ModuleType::ATT, 1, 1) {}
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        const PolySignal* in = !io.inputs.empty() ? io.inputs[0] : nullptr;
        if (!in || io.outputs.empty() || !io.outputs[0]) return;
        const int voices = std::clamp(in->activeVoices, 1, kMaxVoices);
        io.outputs[0]->activeVoices = voices;
        const float gain = getParam(0, 1.0f);
        for (int v = 0; v < voices; ++v) {
            for (int i = 0; i < ctx.frames; ++i) {
                io.outputs[0]->voices[v][i] = kernels::sanitizef(in->voices[v][i] * gain);
            }
        }
    }
};

/**
 * Signal Adder (inputs: 0=A, 1=B; outputs: 0=SUM).
 */
class AddModule final : public DspModule {
public:
    AddModule() : DspModule(ModuleType::ADD, 2, 1) {}
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        if (io.outputs.empty() || !io.outputs[0]) return;
        const PolySignal* a = !io.inputs.empty() ? io.inputs[0] : nullptr;
        const PolySignal* b = io.inputs.size() > 1 ? io.inputs[1] : nullptr;
        const int voices = std::max(a ? a->activeVoices : 1, b ? b->activeVoices : 1);
        io.outputs[0]->activeVoices = std::clamp(voices, 1, kMaxVoices);
        for (int v = 0; v < io.outputs[0]->activeVoices; ++v) {
            for (int i = 0; i < ctx.frames; ++i) {
                const float sa = (a && v < a->activeVoices) ? a->voices[v][i] : 0.0f;
                const float sb = (b && v < b->activeVoices) ? b->voices[v][i] : 0.0f;
                io.outputs[0]->voices[v][i] = kernels::sanitizef(sa + sb);
            }
        }
    }
};

/**
 * Soft 5V Limiter (inputs: 0=IN; outputs: 0=OUT).
 */
class LimModule final : public DspModule {
public:
    LimModule() : DspModule(ModuleType::LIM, 1, 1) {}
    void process(const ProcessContext& ctx, ModuleIO& io) override {
        const PolySignal* in = !io.inputs.empty() ? io.inputs[0] : nullptr;
        if (!in || io.outputs.empty() || !io.outputs[0]) return;
        const int voices = std::clamp(in->activeVoices, 1, kMaxVoices);
        io.outputs[0]->activeVoices = voices;
        for (int v = 0; v < voices; ++v) {
            for (int i = 0; i < ctx.frames; ++i) {
                io.outputs[0]->voices[v][i] = in->voices[v][i];
            }
            kernels::softClip5VBlock(io.outputs[0]->voices[v].data(), ctx.frames);
        }
    }
};

/**
 * Clean passthrough/placeholder module for catalog entries awaiting full C++ port.
 */
class GenericStubModule final : public DspModule {
public:
    explicit GenericStubModule(ModuleType type) : DspModule(type, 4, 4) {}

    void process(const ProcessContext& ctx, ModuleIO& io) override {
        for (size_t o = 0; o < io.outputs.size(); ++o) {
            if (!io.outputs[o]) continue;
            if (o < io.inputs.size() && io.inputs[o]) {
                const int voices = io.inputs[o]->activeVoices;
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
    }
};

} // namespace

std::string_view moduleTypeName(ModuleType type) {
    const size_t idx = static_cast<size_t>(type);
    if (idx < kModuleTypeCount) {
        return kModuleNames[idx];
    }
    return "UNKNOWN";
}

bool parseModuleType(std::string_view name, ModuleType& outType) {
    for (size_t i = 0; i < kModuleTypeCount; ++i) {
        const std::string_view canon = kModuleNames[i];
        if (canon.size() != name.size()) continue;
        bool match = true;
        for (size_t k = 0; k < canon.size(); ++k) {
            const char a = canon[k];
            const char b = (name[k] == ':') ? '_' : name[k];
            if (a != b) {
                match = false;
                break;
            }
        }
        if (match) {
            outType = static_cast<ModuleType>(i);
            return true;
        }
    }
    return false;
}

std::unique_ptr<DspModule> createModule(ModuleType type) {
    switch (type) {
        case ModuleType::OUT:
            return std::make_unique<OutModule>();
        case ModuleType::MIDI_POLY:
            return std::make_unique<MidiPolyModule>();
        case ModuleType::VCO:
            return std::make_unique<VcoModule>();
        case ModuleType::SIN:
            return std::make_unique<SinModule>();
        case ModuleType::NOISE:
            return std::make_unique<NoiseModule>();
        case ModuleType::PLUCK:
            return std::make_unique<PluckModule>();
        case ModuleType::WT_VCO:
            return std::make_unique<WtVcoModule>();
        case ModuleType::SUPERSAW:
            return std::make_unique<SupersawModule>();
        case ModuleType::FM_OP:
            return std::make_unique<FmOpModule>();
        case ModuleType::CLOCK:
            return std::make_unique<ClockModule>();
        case ModuleType::EUCLID:
            return std::make_unique<EuclidModule>();
        case ModuleType::SEQ_STEP:
            return std::make_unique<SeqStepModule>();
        case ModuleType::VCF:
            return std::make_unique<VcfModule>();
        case ModuleType::VCA:
            return std::make_unique<VcaModule>();
        case ModuleType::ENV:
            return std::make_unique<EnvModule>();
        case ModuleType::LFO:
            return std::make_unique<LfoModule>();
        case ModuleType::ATT:
            return std::make_unique<AttModule>();
        case ModuleType::LIM:
            return std::make_unique<LimModule>();
        case ModuleType::MATHS:
            return std::make_unique<MathsModule>();
        case ModuleType::FX_DIST:
            return std::make_unique<DistModule>();
        case ModuleType::FX_DLY1:
            return std::make_unique<DelayModule>();
        case ModuleType::FX_RVB1:
            return std::make_unique<FreeverbModule>();
        case ModuleType::FX_RVB2:
            return std::make_unique<ShimmerModule>();
        case ModuleType::EQ_COMP:
            return std::make_unique<EqCompModule>();
        case ModuleType::ADD:
            return std::make_unique<AddModule>();
        case ModuleType::MIX_4:
            return std::make_unique<Mix4Module>();
        default: {
            extern std::unique_ptr<DspModule> createExtraModule(ModuleType type);
            if (auto extra = createExtraModule(type)) {
                return extra;
            }
            return std::make_unique<GenericStubModule>(type);
        }
    }
}

} // namespace cowrack
