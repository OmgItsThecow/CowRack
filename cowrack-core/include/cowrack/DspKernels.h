#pragma once

#include <cstdint>

namespace cowrack::kernels {

float sanitizef(float v);
float sanitizeParam(float v, float minV, float maxV, float fallback);
float polyBlep(float t, float dt);
float fastTanh(float x);
float fastSin01(float phase01);
float fastExp2(float x);

void mixAddBlock(float* dst, const float* src, float gain, int count);
void softClip5VBlock(float* buf, int count);

struct ZdfSvfState {
    float ic1eq = 0.0f;
    float ic2eq = 0.0f;
};

void zdfSvfBlock(
    const float* in,
    const float* cutCv,
    const float* resCv,
    float* lpOut,
    float* bpOut,
    float* hpOut,
    float* notchOut,
    ZdfSvfState& state,
    float cutoff,
    float res,
    float cvAmt,
    float drive,
    float sampleRate,
    int count
);

struct VcoState {
    float phase = 0.0f;
    float driftPhase = 0.0f;
    bool prevSyncHigh = false;
};

void vcoVoiceBlock(
    const float* pitchCv,
    const float* fmCv,
    const float* pwmCv,
    const float* syncIn,
    float* outSin,
    float* outTri,
    float* outSaw,
    float* outPls,
    VcoState& state,
    float baseSemiOffset,
    float fmAmt,
    float basePw,
    float pwmAmt,
    float driftAmt,
    float sampleRate,
    int count
);

void supersawBlock(
    float* outL,
    float* outR,
    const float* pitchCv,
    const float* envBuf,
    float* phases,
    const float* detuneTable,
    int waves,
    float detune,
    float gain,
    float sampleRate,
    int count
);

struct FreeverbState {
    static constexpr int kTotalComb = 9369 + 1511;
    static constexpr int kTotalAp = 1478 + 264;
    float combBuf[kTotalComb]{};
    int combPos[8]{};
    float combFilt[8]{};
    float apBuf[kTotalAp]{};
    int apPos[4]{};
};

void freeverbBlock(
    const float* inL,
    const float* inR,
    const float* sizeCv,
    float* outL,
    float* outR,
    FreeverbState& state,
    float baseSize,
    float damp,
    float width,
    float mix,
    int count
);

struct ShimmerFdnState {
    static constexpr int kTotalLines = 7245 + 3917;
    static constexpr int kShimmerSize = 4096;
    float lineBuf[kTotalLines]{};
    int writeIdx[4]{};
    float svfSt[8]{};
    float shimBuf[kShimmerSize]{};
    int shimWrite = 0;
    float shimReadA = 0.0f;
    float modPhase = 0.0f;
};

void shimmerFdnBlock(
    const float* inL,
    const float* inR,
    const float* shimCv,
    float* outL,
    float* outR,
    ShimmerFdnState& state,
    float decay,
    float baseShim,
    float modAmt,
    float dampHz,
    float mix,
    float sampleRate,
    int count
);

struct StereoDelayState {
    static constexpr int kMaxDelaySamples = 96000;
    float bufL[kMaxDelaySamples]{};
    float bufR[kMaxDelaySamples]{};
    int writePos = 0;
    float ic1L = 0.0f;
    float ic2L = 0.0f;
    float ic1R = 0.0f;
    float ic2R = 0.0f;
};

void stereoDelayBlock(
    const float* inL,
    const float* inR,
    const float* timeCv,
    const float* fbCv,
    float* outL,
    float* outR,
    StereoDelayState& state,
    float baseTimeL,
    float baseTimeR,
    float baseFb,
    float pingPong,
    float dampHz,
    float mix,
    float syncedMs,
    float sampleRate,
    int count
);

} // namespace cowrack::kernels
