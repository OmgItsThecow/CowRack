#pragma once

#include <array>
#include <cstddef>
#include <cstdint>
#include <string_view>

namespace cowrack {

inline constexpr int kMaxVoices = 8;
inline constexpr int kMaxBlockSize = 512;
inline constexpr float kDefaultSampleRate = 48000.0f;
inline constexpr float kTwoPi = 6.28318530717958647692f;
inline constexpr float kPi = 3.14159265358979323846f;
inline constexpr float kC4Freq = 261.625565f;

enum class ModuleCategory : uint8_t {
    IO,
    SOURCES,
    SYNTHS,
    CLOCKS,
    SEQUENCERS,
    UTILITIES,
    EFFECTS,
    MIXERS,
    METERS
};

enum class SignalType : uint8_t {
    AUDIO,
    CV_PITCH,
    CV_MOD,
    GATE_TRIG
};

/**
 * Canonical 72-module catalog matching app/src/main/java/com/cowrack/model/ModuleType.kt.
 */
enum class ModuleType : uint16_t {
    // Input / Output (10)
    OUT = 0,
    MIDI,
    MIDI_POLY,
    KEYBD_1,
    KEYBD_2,
    TOUCH,
    BTNS,
    KNOBS,
    NOTES,
    INKEYS,

    // Signal Sources (13)
    VCO,
    SIN,
    NOISE,
    PAD,
    DTMF,
    MIC,
    SAMPLER,
    SPEECH,
    TAPE,
    RADIO,
    DRUM_VOICE,
    PLUCK,
    WT_VCO,

    // Synthesizers (3)
    SUPERSAW,
    UNISON,
    FM_OP,

    // Clocks & Logic (5)
    CLOCK,
    BINARY,
    CHANCE,
    LOGIC,
    EUCLID,

    // Sequencers (10)
    SEQ_STEP,
    SEQ_DRUM,
    SEQ_CHORD,
    SEQ_GRID,
    SEQ_ROLL,
    SEQ_RAND,
    SEQ_FISH,
    SEQ_LOTTO,
    SEQ_TECH,
    SEQ_TWEAK,

    // Utilities (15)
    VCF,
    VCA,
    ENV,
    LFO,
    ATT,
    FLW,
    HOLD,
    MUX,
    LIM,
    QUANT,
    SOL,
    SLW,
    SPL,
    TRANS,
    MATHS,

    // Effects (9)
    FX_BIT,
    FX_DIST,
    FX_DLY1,
    FX_GRAIN,
    FX_PHASE,
    FX_RVB1,
    FX_RVB2,
    FX_VINYL,
    EQ_COMP,

    // Mixers & Notes (5)
    ADD,
    FADE,
    LABEL,
    MIX_4,
    MIX_HEX,

    // Meters (2)
    SCOPE,
    SPECTRUM,

    COUNT
};

inline constexpr size_t kModuleTypeCount = static_cast<size_t>(ModuleType::COUNT);
static_assert(kModuleTypeCount == 72, "CowRack v2.0 catalog must contain exactly 72 modules");

/**
 * Polyphonic signal buffer carrying up to 8 voices per patch cable.
 * When activeVoices == 1, voice 0 is the mono signal.
 */
struct PolySignal {
    std::array<std::array<float, kMaxBlockSize>, kMaxVoices> voices{};
    int activeVoices = 1;

    void clear(int frames) {
        const int n = frames <= kMaxBlockSize ? frames : kMaxBlockSize;
        for (int v = 0; v < activeVoices; ++v) {
            for (int i = 0; i < n; ++i) {
                voices[v][i] = 0.0f;
            }
        }
    }

    /** Fold all active voices down to a mono buffer (scaled by 1/sqrt(N)). */
    void foldToMono(float* out, int frames) const;
};

std::string_view moduleTypeName(ModuleType type);
bool parseModuleType(std::string_view name, ModuleType& outType);

} // namespace cowrack
