#include "cowrack/DspKernels.h"
#include "cowrack/DspTypes.h"

#include <algorithm>
#include <cmath>
#include <cstring>

#if defined(__ARM_NEON) || defined(__ARM_NEON__)
#include <arm_neon.h>
#elif defined(__AVX2__) || defined(__SSE2__) || defined(_M_X64) || defined(_M_AMD64)
#include <immintrin.h>
#endif

namespace cowrack {

void PolySignal::foldToMono(float* out, int frames) const {
    const int n = std::min(frames, kMaxBlockSize);
    if (n <= 0 || !out) return;

    const int vCount = std::clamp(activeVoices, 1, kMaxVoices);
    if (vCount == 1) {
        std::memcpy(out, voices[0].data(), static_cast<size_t>(n) * sizeof(float));
        return;
    }

    const float invNorm = 1.0f / std::sqrt(static_cast<float>(vCount));
    std::memset(out, 0, static_cast<size_t>(n) * sizeof(float));
    for (int v = 0; v < vCount; ++v) {
        kernels::mixAddBlock(out, voices[v].data(), invNorm, n);
    }
}

namespace kernels {

float sanitizef(float v) {
    if (!std::isfinite(v) || std::fabs(v) < 1e-18f) return 0.0f;
    return std::clamp(v, -24.0f, 24.0f);
}

float sanitizeParam(float v, float minV, float maxV, float fallback) {
    if (!std::isfinite(v)) return fallback;
    return std::clamp(v, minV, maxV);
}

float fastTanh(float x) {
    if (!std::isfinite(x)) return 0.0f;
    if (x < -4.0f) return -1.0f;
    if (x > 4.0f) return 1.0f;
    const float x2 = x * x;
    return x * (27.0f + x2) / (27.0f + 9.0f * x2);
}

float fastSin01(float phase01) {
    float p = phase01 - std::floor(phase01);
    // Shift to [-0.5, 0.5] and evaluate accurate cubic-weighted parabolic sine.
    float x = p * 2.0f - 1.0f;
    float y = 4.0f * x * (1.0f - std::fabs(x));
    return -(y * (0.775f + 0.225f * std::fabs(y)));
}

float fastExp2(float x) {
    if (!std::isfinite(x)) return 1.0f;
    const float clamped = std::clamp(x, -20.0f, 20.0f);
    const int xi = static_cast<int>(std::floor(clamped));
    const float xf = clamped - static_cast<float>(xi);
    // Minimax cubic approximation for 2^xf on [0, 1)
    const float frac = 1.0f + xf * (0.69314718f + xf * (0.24022651f + xf * (0.05550411f + xf * 0.00961813f)));
    const uint32_t expBits = static_cast<uint32_t>(xi + 127) << 23;
    float pow2Int = 1.0f;
    std::memcpy(&pow2Int, &expBits, sizeof(float));
    return pow2Int * frac;
}

float polyBlep(float t, float dt) {
    if (!std::isfinite(t) || !std::isfinite(dt) || dt <= 0.0f) return 0.0f;
    if (t < dt) {
        const float x = t / dt;
        return x + x - x * x - 1.0f;
    }
    if (t > 1.0f - dt) {
        const float x = (t - 1.0f) / dt;
        return x * x + x + x + 1.0f;
    }
    return 0.0f;
}

void mixAddBlock(float* dst, const float* src, float gain, int count) {
    if (!dst || !src || count <= 0) return;
    const float safeGain = std::isfinite(gain) ? gain : 0.0f;

    int i = 0;
#if defined(__ARM_NEON) || defined(__ARM_NEON__)
    const float32x4_t vGain = vdupq_n_f32(safeGain);
    for (; i + 4 <= count; i += 4) {
        float32x4_t vd = vld1q_f32(dst + i);
        const float32x4_t vs = vld1q_f32(src + i);
        vd = vmlaq_f32(vd, vs, vGain);
        vst1q_f32(dst + i, vd);
    }
#elif defined(__AVX2__)
    const __m256 vGain = _mm256_set1_ps(safeGain);
    for (; i + 8 <= count; i += 8) {
        __m256 vd = _mm256_loadu_ps(dst + i);
        const __m256 vs = _mm256_loadu_ps(src + i);
        vd = _mm256_fmadd_ps(vs, vGain, vd);
        _mm256_storeu_ps(dst + i, vd);
    }
#elif defined(__SSE2__) || defined(_M_X64) || defined(_M_AMD64)
    const __m128 vGain = _mm_set1_ps(safeGain);
    for (; i + 4 <= count; i += 4) {
        __m128 vd = _mm_loadu_ps(dst + i);
        const __m128 vs = _mm_loadu_ps(src + i);
        vd = _mm_add_ps(vd, _mm_mul_ps(vs, vGain));
        _mm_storeu_ps(dst + i, vd);
    }
#endif
    for (; i < count; ++i) {
        dst[i] += src[i] * safeGain;
    }
}

void softClip5VBlock(float* buf, int count) {
    if (!buf || count <= 0) return;
    int i = 0;
#if defined(__ARM_NEON) || defined(__ARM_NEON__)
    const float32x4_t vScale = vdupq_n_f32(0.2f);
    const float32x4_t vFive = vdupq_n_f32(5.0f);
    const float32x4_t vLo = vdupq_n_f32(-4.0f);
    const float32x4_t vHi = vdupq_n_f32(4.0f);
    const float32x4_t v27 = vdupq_n_f32(27.0f);
    const float32x4_t v9 = vdupq_n_f32(9.0f);
    for (; i + 4 <= count; i += 4) {
        float32x4_t x = vmulq_f32(vld1q_f32(buf + i), vScale);
        x = vmaxq_f32(vLo, vminq_f32(vHi, x));
        const float32x4_t x2 = vmulq_f32(x, x);
        const float32x4_t num = vmulq_f32(x, vaddq_f32(v27, x2));
        const float32x4_t den = vmlaq_f32(v27, v9, x2);
        const float32x4_t invDen = vrecpeq_f32(den);
        const float32x4_t invDenRef = vmulq_f32(invDen, vrecpsq_f32(den, invDen));
        vst1q_f32(buf + i, vmulq_f32(vFive, vmulq_f32(num, invDenRef)));
    }
#elif defined(__SSE2__) || defined(_M_X64) || defined(_M_AMD64)
    const __m128 vScale = _mm_set1_ps(0.2f);
    const __m128 vFive = _mm_set1_ps(5.0f);
    const __m128 vLo = _mm_set1_ps(-4.0f);
    const __m128 vHi = _mm_set1_ps(4.0f);
    const __m128 v27 = _mm_set1_ps(27.0f);
    const __m128 v9 = _mm_set1_ps(9.0f);
    for (; i + 4 <= count; i += 4) {
        __m128 x = _mm_mul_ps(_mm_loadu_ps(buf + i), vScale);
        x = _mm_max_ps(vLo, _mm_min_ps(vHi, x));
        const __m128 x2 = _mm_mul_ps(x, x);
        const __m128 num = _mm_mul_ps(x, _mm_add_ps(v27, x2));
        const __m128 den = _mm_add_ps(v27, _mm_mul_ps(v9, x2));
        _mm_storeu_ps(buf + i, _mm_mul_ps(vFive, _mm_div_ps(num, den)));
    }
#endif
    for (; i < count; ++i) {
        buf[i] = 5.0f * fastTanh(sanitizef(buf[i]) * 0.2f);
    }
}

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
) {
    if (!in || !lpOut || !bpOut || !hpOut || !notchOut || count <= 0) return;

    const float sr = (std::isfinite(sampleRate) && sampleRate >= 8000.0f) ? sampleRate : kDefaultSampleRate;
    const float invSr = 1.0f / sr;
    const float safeCutoff = sanitizeParam(cutoff, 20.0f, sr * 0.44f, 1000.0f);
    const float safeRes = sanitizeParam(res, 0.0f, 0.975f, 0.1f);
    const float safeCvAmt = sanitizeParam(cvAmt, -10.0f, 10.0f, 0.0f);
    const float safeDrive = sanitizeParam(drive, 0.1f, 20.0f, 1.0f);
    const float maxFc = sr * 0.44f;

    float ic1eq = sanitizef(state.ic1eq);
    float ic2eq = sanitizef(state.ic2eq);

    // Cache SVF coefficients when cutoff/res CV are static.
    float lastFc = -1.0f;
    float lastRq = -1.0f;
    float g = 0.0f, k = 2.0f, a1 = 0.0f, a2 = 0.0f, a3 = 0.0f;

    for (int i = 0; i < count; ++i) {
        const float cutSample = (cutCv && std::isfinite(cutCv[i])) ? cutCv[i] : 0.0f;
        const float resSample = (resCv && std::isfinite(resCv[i])) ? resCv[i] : 0.0f;
        const float cvMod = cutCv ? std::clamp(cutSample * safeCvAmt, -5.0f, 5.0f) : 0.0f;
        const float fc = std::clamp(safeCutoff * fastExp2(cvMod), 20.0f, maxFc);
        const float rq = std::clamp(safeRes + (resCv ? resSample * 0.08f : 0.0f), 0.0f, 0.975f);

        if (fc != lastFc || rq != lastRq) {
            lastFc = fc;
            lastRq = rq;
            g = std::tan(kPi * fc * invSr);
            k = 2.0f - 2.0f * rq;
            a1 = 1.0f / (1.0f + g * (g + k));
            a2 = g * a1;
            a3 = g * a2;
        }

        const float v0 = fastTanh((sanitizef(in[i]) * 0.2f) * safeDrive) * 5.0f;
        const float v3 = v0 - ic2eq;
        const float v1 = a1 * ic1eq + a2 * v3;
        const float v2 = ic2eq + a2 * ic1eq + a3 * v3;

        ic1eq = sanitizef(2.0f * v1 - ic1eq);
        ic2eq = sanitizef(2.0f * v2 - ic2eq);

        lpOut[i] = sanitizef(v2);
        bpOut[i] = sanitizef(v1);
        hpOut[i] = sanitizef(v0 - k * v1 - v2);
        notchOut[i] = sanitizef(v0 - k * v1);
    }

    state.ic1eq = ic1eq;
    state.ic2eq = ic2eq;
}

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
) {
    if (!outSin || !outTri || !outSaw || !outPls || count <= 0) return;

    const float sr = sanitizeParam(sampleRate, 8000.0f, 192000.0f, kDefaultSampleRate);
    const float invSr = 1.0f / sr;
    const float sBaseSemi = sanitizeParam(baseSemiOffset, -10.0f, 10.0f, 0.0f);
    const float sFmAmt = sanitizeParam(fmAmt, -8.0f, 8.0f, 0.0f);
    const float sBasePw = sanitizeParam(basePw, 0.05f, 0.95f, 0.5f);
    const float sPwmAmt = sanitizeParam(pwmAmt, -1.0f, 1.0f, 0.0f);
    const float sDriftAmt = sanitizeParam(driftAmt, 0.0f, 2.0f, 0.0f);
    const bool hasDrift = sDriftAmt > 0.001f;

    float ph = state.phase;
    if (!std::isfinite(ph) || ph < 0.0f || ph >= 1.0f) ph = 0.0f;
    float dPh = state.driftPhase;
    if (!std::isfinite(dPh) || dPh < 0.0f || dPh >= 1.0f) dPh = 0.0f;
    bool prevSyncHigh = state.prevSyncHigh;

    float lastCv = NAN;
    float cachedFreq = kC4Freq;

    for (int i = 0; i < count; ++i) {
        if (syncIn) {
            const bool sHigh = syncIn[i] > 1.5f;
            if (sHigh && !prevSyncHigh) ph = 0.0f;
            prevSyncHigh = sHigh;
        }

        float analogDrift = 0.0f;
        if (hasDrift) {
            dPh += 0.37f * invSr;
            if (dPh >= 1.0f) dPh -= 1.0f;
            analogDrift = fastSin01(dPh) * 0.008f * sDriftAmt;
        }

        const float pitchSample = (pitchCv ? pitchCv[i] : 0.0f) + sBaseSemi + analogDrift +
            (fmCv ? fmCv[i] * sFmAmt : 0.0f);
        if (pitchSample != lastCv) {
            lastCv = pitchSample;
            const float safeCv = std::isfinite(pitchSample) ? std::clamp(pitchSample, -6.0f, 8.0f) : 0.0f;
            cachedFreq = std::clamp(kC4Freq * fastExp2(safeCv), 4.0f, 19500.0f);
        }
        const float dt = cachedFreq * invSr;
        ph += dt;
        if (ph >= 1.0f) ph -= 1.0f;

        const float pw = std::clamp(
            sBasePw + (pwmCv ? (pwmCv[i] * 0.2f) * sPwmAmt : 0.0f),
            0.05f, 0.95f
        );

        const float sinVal = fastSin01(ph);
        const float triVal = 1.0f - 4.0f * std::fabs(ph - 0.5f);
        const float sawVal = (1.0f - 2.0f * ph) + polyBlep(ph, dt);
        float p2 = ph + (1.0f - pw);
        if (p2 >= 1.0f) p2 -= 1.0f;
        const float sqRaw = (ph < pw ? 1.0f : -1.0f);
        const float plsVal = sqRaw + polyBlep(ph, dt) - polyBlep(p2, dt);

        outSin[i] = sinVal * 5.0f;
        outTri[i] = triVal * 5.0f;
        outSaw[i] = sawVal * 5.0f;
        outPls[i] = plsVal * 5.0f;
    }

    state.phase = ph;
    state.driftPhase = dPh;
    state.prevSyncHigh = prevSyncHigh;
}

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
) {
    if (!outL || !outR || !phases || !detuneTable || count <= 0) return;

    const int wCount = std::clamp(waves, 1, 9);
    const float sr = (std::isfinite(sampleRate) && sampleRate >= 8000.0f) ? sampleRate : kDefaultSampleRate;
    const float invSr = 1.0f / sr;
    const float safeDetune = sanitizeParam(detune, 0.0f, 2.0f, 0.5f);
    const float safeGain = sanitizeParam(gain, 0.0f, 4.0f, 1.0f);
    const float norm = 1.0f / std::sqrt(static_cast<float>(wCount));

    float lastCv = NAN;
    float baseFreq = kC4Freq * 0.5f;

    for (int i = 0; i < count; ++i) {
        const float envVal = (envBuf && std::isfinite(envBuf[i])) ? std::clamp(envBuf[i], 0.0f, 2.0f) : 1.0f;
        if (envVal <= 1e-4f) {
            outL[i] = 0.0f;
            outR[i] = 0.0f;
            continue;
        }
        const float pitchSample = (pitchCv && std::isfinite(pitchCv[i])) ? pitchCv[i] : -1.0f;
        const float cv = pitchCv ? std::clamp(pitchSample, -6.0f, 6.0f) : -1.0f;
        if (cv != lastCv) {
            lastCv = cv;
            baseFreq = std::clamp(kC4Freq * fastExp2(cv), 15.0f, 16000.0f);
        }

        float sumL = 0.0f;
        float sumR = 0.0f;
        for (int w = 0; w < wCount; ++w) {
            const float dtVal = std::isfinite(detuneTable[w]) ? detuneTable[w] : 0.0f;
            const float f = std::clamp(baseFreq * (1.0f + dtVal * safeDetune * 0.65f), 12.0f, 19000.0f);
            const float dt = f * invSr;
            float ph = std::isfinite(phases[w]) ? (phases[w] + dt) : 0.0f;
            if (ph >= 1.0f || ph < 0.0f) ph -= std::floor(ph);
            phases[w] = ph;

            const float saw = (1.0f - 2.0f * ph) + polyBlep(ph, dt);
            const float pan = (w == 0) ? 0.5f : ((w % 2 == 1) ? 0.22f : 0.78f);
            sumL += saw * (1.0f - pan) * 1.4f;
            sumR += saw * pan * 1.4f;
        }
        const float scale = norm * envVal * safeGain * 3.8f;
        outL[i] = sanitizef(5.0f * fastTanh((sumL * scale) * 0.2f));
        outR[i] = sanitizef(5.0f * fastTanh((sumR * scale) * 0.2f));
    }
}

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
) {
    if (!inL || !inR || !outL || !outR || count <= 0) return;

    static constexpr int kCombLensL[4] = {1213, 1291, 1399, 1487};
    static constexpr int kCombLensR[4] = {1237, 1319, 1423, 1511};
    static constexpr int kCombOffL[4]  = {0, 1213, 2504, 3903};
    static constexpr int kCombOffR[4]  = {5390, 6627, 7946, 9369};
    static constexpr int kApLensL[2]   = {607, 241};
    static constexpr int kApLensR[2]   = {630, 264};
    static constexpr int kApOffL[2]    = {0, 607};
    static constexpr int kApOffR[2]    = {848, 1478};

    const float sBaseSize = sanitizeParam(baseSize, 0.1f, 0.96f, 0.7f);
    const float sDamp = sanitizeParam(damp, 0.0f, 0.99f, 0.3f);
    const float oneMinusDamp = 1.0f - sDamp;
    const float sWidth = sanitizeParam(width, 0.0f, 1.0f, 1.0f);
    const float sMix = sanitizeParam(mix, 0.0f, 1.0f, 0.25f);
    const float wet1 = sWidth * 0.5f + 0.5f;
    const float wet2 = (1.0f - sWidth) * 0.5f;

    for (int i = 0; i < count; ++i) {
        const float fb = std::clamp(sBaseSize + (sizeCv ? sizeCv[i] * 0.08f : 0.0f), 0.1f, 0.96f);
        const float iL = sanitizef(inL[i]);
        const float iR = sanitizef(inR[i]);
        const float monoIn = (iL + iR) * 0.35f;

        float sumL = 0.0f;
        float sumR = 0.0f;
        for (int c = 0; c < 4; ++c) {
            int pL = state.combPos[c];
            float* cL = state.combBuf + kCombOffL[c];
            const float outCL = cL[pL];
            const float fL = outCL * oneMinusDamp + state.combFilt[c] * sDamp;
            state.combFilt[c] = fL;
            cL[pL] = sanitizef(monoIn + fL * fb);
            if (++pL >= kCombLensL[c]) pL = 0;
            state.combPos[c] = pL;
            sumL += outCL;

            int pR = state.combPos[c + 4];
            float* cR = state.combBuf + kCombOffR[c];
            const float outCR = cR[pR];
            const float fR = outCR * oneMinusDamp + state.combFilt[c + 4] * sDamp;
            state.combFilt[c + 4] = fR;
            cR[pR] = sanitizef(monoIn + fR * fb);
            if (++pR >= kCombLensR[c]) pR = 0;
            state.combPos[c + 4] = pR;
            sumR += outCR;
        }

        float yL = sumL;
        float yR = sumR;
        for (int a = 0; a < 2; ++a) {
            int pL = state.apPos[a];
            float* bL = state.apBuf + kApOffL[a];
            const float bufL = bL[pL];
            const float oL = -yL + bufL;
            bL[pL] = yL + bufL * 0.5f;
            if (++pL >= kApLensL[a]) pL = 0;
            state.apPos[a] = pL;
            yL = oL;

            int pR = state.apPos[a + 2];
            float* bR = state.apBuf + kApOffR[a];
            const float bufR = bR[pR];
            const float oR = -yR + bufR;
            bR[pR] = yR + bufR * 0.5f;
            if (++pR >= kApLensR[a]) pR = 0;
            state.apPos[a + 2] = pR;
            yR = oR;
        }

        const float stL = 5.0f * fastTanh(sanitizef(yL * wet1 + yR * wet2) * 0.2f);
        const float stR = 5.0f * fastTanh(sanitizef(yR * wet1 + yL * wet2) * 0.2f);
        outL[i] = iL + (stL - iL) * sMix;
        outR[i] = iR + (stR - iR) * sMix;
    }
}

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
) {
    if (!inL || !inR || !outL || !outR || count <= 0) return;

    static constexpr int kLineLens[4] = {1789, 2347, 3109, 3917};
    static constexpr int kLineOffs[4] = {0, 1789, 4136, 7245};
    constexpr int shimSize = ShimmerFdnState::kShimmerSize;

    const float sr = sanitizeParam(sampleRate, 8000.0f, 192000.0f, kDefaultSampleRate);
    const float sDecay = sanitizeParam(decay, 0.15f, 0.985f, 0.85f);
    const float sBaseShim = sanitizeParam(baseShim, 0.0f, 0.85f, 0.3f);
    const float sModAmt = sanitizeParam(modAmt, 0.0f, 2.0f, 0.5f);
    const float sDampHz = sanitizeParam(dampHz, 80.0f, sr * 0.44f, 4500.0f);
    const float sMix = sanitizeParam(mix, 0.0f, 1.0f, 0.35f);

    const float g = std::tan(kPi * sDampHz / sr);
    const float k = 2.0f - 1.92f * 0.1f;
    const float a1 = 1.0f / (1.0f + g * (g + k));
    const float a2 = g * a1;
    const float a3 = g * a2;

    int shimWrite = state.shimWrite;
    if (shimWrite < 0 || shimWrite >= shimSize) shimWrite = 0;
    float shimReadA = state.shimReadA;
    if (!std::isfinite(shimReadA) || shimReadA < 0.0f || shimReadA >= static_cast<float>(shimSize)) shimReadA = 0.0f;
    float modPhase = state.modPhase;
    if (!std::isfinite(modPhase) || modPhase < 0.0f || modPhase >= 1.0f) modPhase = 0.0f;

    const float modInc = 0.65f / sr;
    const float fShimSize = static_cast<float>(shimSize);
    const float halfShimSize = fShimSize * 0.5f;
    const float invShimSize = 1.0f / fShimSize;

    for (int i = 0; i < count; ++i) {
        modPhase += modInc;
        if (modPhase >= 1.0f) modPhase -= 1.0f;
        const float lfo = fastSin01(modPhase) * 18.0f * sModAmt;

        const float iL = sanitizef(inL[i]);
        const float iR = sanitizef(inR[i]);

        float t[4];
        for (int idx = 0; idx < 4; ++idx) {
            const int len = kLineLens[idx];
            const float fLen = static_cast<float>(len);
            float* line = state.lineBuf + kLineOffs[idx];
            const float sign = (idx % 2 == 0) ? 1.0f : -1.0f;
            float readPos = static_cast<float>(state.writeIdx[idx]) + 24.0f + lfo * sign;
            while (readPos < 0.0f) readPos += fLen;
            while (readPos >= fLen) readPos -= fLen;
            const int i0 = static_cast<int>(readPos);
            const int i1 = (i0 + 1 >= len) ? 0 : (i0 + 1);
            const float raw = line[i0] + (line[i1] - line[i0]) * (readPos - static_cast<float>(i0));

            const float ic1 = state.svfSt[idx * 2];
            const float ic2 = state.svfSt[idx * 2 + 1];
            const float v3 = sanitizef(raw) - ic2;
            const float v1 = a1 * ic1 + a2 * v3;
            const float v2 = ic2 + a2 * ic1 + a3 * v3;
            state.svfSt[idx * 2] = sanitizef(2.0f * v1 - ic1);
            state.svfSt[idx * 2 + 1] = sanitizef(2.0f * v2 - ic2);
            t[idx] = v2;
        }

        const float tankMix = (t[0] + t[1] + t[2] + t[3]) * 0.25f;
        state.shimBuf[shimWrite] = tankMix;
        if (++shimWrite >= shimSize) shimWrite = 0;
        shimReadA += 2.0f;
        if (shimReadA >= fShimSize) shimReadA -= fShimSize;
        float shimReadB = shimReadA + halfShimSize;
        if (shimReadB >= fShimSize) shimReadB -= fShimSize;
        const float phase01 = shimReadA * invShimSize;
        const float wA = 0.5f * (1.0f - fastSin01(phase01 + 0.25f));
        const float shimSample = state.shimBuf[static_cast<int>(shimReadA)] * wA +
                                 state.shimBuf[static_cast<int>(shimReadB)] * (1.0f - wA);
        const float effShim = std::clamp(sBaseShim + (shimCv ? shimCv[i] * 0.15f : 0.0f), 0.0f, 0.85f);

        const float fb0 = (t[0] + t[1] + t[2] + t[3]) * 0.5f * sDecay;
        const float fb1 = (t[0] - t[1] + t[2] - t[3]) * 0.5f * sDecay;
        const float fb2 = (t[0] + t[1] - t[2] - t[3]) * 0.5f * sDecay;
        const float fb3 = (t[0] - t[1] - t[2] + t[3]) * 0.5f * sDecay;

        const float shimInj = shimSample * effShim * 0.45f;
        state.lineBuf[kLineOffs[0] + state.writeIdx[0]] = 5.0f * fastTanh(sanitizef(iL * 0.4f + fb0 + shimInj) * 0.2f);
        state.lineBuf[kLineOffs[1] + state.writeIdx[1]] = 5.0f * fastTanh(sanitizef(iR * 0.4f + fb1 + shimInj) * 0.2f);
        state.lineBuf[kLineOffs[2] + state.writeIdx[2]] = 5.0f * fastTanh(sanitizef(iL * 0.4f + fb2 - shimInj) * 0.2f);
        state.lineBuf[kLineOffs[3] + state.writeIdx[3]] = 5.0f * fastTanh(sanitizef(iR * 0.4f + fb3 - shimInj) * 0.2f);
        for (int idx = 0; idx < 4; ++idx) {
            if (++state.writeIdx[idx] >= kLineLens[idx]) state.writeIdx[idx] = 0;
        }

        const float wetL = 5.0f * fastTanh(sanitizef((t[0] + t[2]) * 0.7f) * 0.2f);
        const float wetR = 5.0f * fastTanh(sanitizef((t[1] + t[3]) * 0.7f) * 0.2f);
        outL[i] = iL + (wetL - iL) * sMix;
        outR[i] = iR + (wetR - iR) * sMix;
    }

    state.shimWrite = shimWrite;
    state.shimReadA = shimReadA;
    state.modPhase = modPhase;
}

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
) {
    if (!inL || !inR || !outL || !outR || count <= 0) return;

    constexpr int maxSamples = StereoDelayState::kMaxDelaySamples;
    const float sr = sanitizeParam(sampleRate, 8000.0f, 192000.0f, kDefaultSampleRate);
    const float msToSamples = sr * 0.001f;
    const float maxDelay = static_cast<float>(maxSamples - 2);
    const float sBaseTimeL = (syncedMs > 0.0f) ? syncedMs : sanitizeParam(baseTimeL, 5.0f, 1950.0f, 250.0f);
    const float sBaseTimeR = (syncedMs > 0.0f) ? syncedMs * 0.75f : sanitizeParam(baseTimeR, 5.0f, 1950.0f, 375.0f);
    const float sBaseFb = sanitizeParam(baseFb, 0.0f, 0.95f, 0.4f);
    const float sPing = sanitizeParam(pingPong, 0.0f, 1.0f, 0.5f);
    const float sMix = sanitizeParam(mix, 0.0f, 1.0f, 0.3f);
    const float sDampHz = sanitizeParam(dampHz, 80.0f, sr * 0.44f, 4500.0f);

    const float g = std::tan(kPi * sDampHz / sr);
    const float k = 2.0f - 1.92f * 0.1f;
    const float a1 = 1.0f / (1.0f + g * (g + k));
    const float a2 = g * a1;
    const float a3 = g * a2;

    int wp = state.writePos;
    if (wp < 0 || wp >= maxSamples) wp = 0;
    float ic1L = sanitizef(state.ic1L);
    float ic2L = sanitizef(state.ic2L);
    float ic1R = sanitizef(state.ic1R);
    float ic2R = sanitizef(state.ic2R);

    for (int i = 0; i < count; ++i) {
        const float cvMs = timeCv ? timeCv[i] * 60.0f : 0.0f;
        const float tL = std::clamp(sBaseTimeL + cvMs, 5.0f, 1950.0f);
        const float tR = std::clamp(sBaseTimeR + cvMs, 5.0f, 1950.0f);
        const float fb = std::clamp(sBaseFb + (fbCv ? fbCv[i] * 0.1f : 0.0f), 0.0f, 0.95f);

        const float dL = std::clamp(tL * msToSamples, 1.0f, maxDelay);
        const float dR = std::clamp(tR * msToSamples, 1.0f, maxDelay);

        float pL = static_cast<float>(wp) - dL;
        if (pL < 0.0f) pL += static_cast<float>(maxSamples);
        const int i0L = static_cast<int>(pL);
        const int i1L = (i0L + 1 >= maxSamples) ? 0 : (i0L + 1);
        const float tapL = state.bufL[i0L] + (state.bufL[i1L] - state.bufL[i0L]) * (pL - static_cast<float>(i0L));

        float pR = static_cast<float>(wp) - dR;
        if (pR < 0.0f) pR += static_cast<float>(maxSamples);
        const int i0R = static_cast<int>(pR);
        const int i1R = (i0R + 1 >= maxSamples) ? 0 : (i0R + 1);
        const float tapR = state.bufR[i0R] + (state.bufR[i1R] - state.bufR[i0R]) * (pR - static_cast<float>(i0R));

        const float v3L = sanitizef(tapL) - ic2L;
        const float v1L = a1 * ic1L + a2 * v3L;
        const float v2L = ic2L + a2 * ic1L + a3 * v3L;
        ic1L = sanitizef(2.0f * v1L - ic1L);
        ic2L = sanitizef(2.0f * v2L - ic2L);
        const float fL = v2L;

        const float v3R = sanitizef(tapR) - ic2R;
        const float v1R = a1 * ic1R + a2 * v3R;
        const float v2R = ic2R + a2 * ic1R + a3 * v3R;
        ic1R = sanitizef(2.0f * v1R - ic1R);
        ic2R = sanitizef(2.0f * v2R - ic2R);
        const float fR = v2R;

        const float iL = sanitizef(inL[i]);
        const float iR = sanitizef(inR[i]);
        const float fbL = (fL + (fR - fL) * sPing) * fb;
        const float fbR = (fR + (fL - fR) * sPing) * fb;

        state.bufL[wp] = 5.0f * fastTanh(sanitizef(iL + fbL) * 0.2f);
        state.bufR[wp] = 5.0f * fastTanh(sanitizef(iR + fbR) * 0.2f);
        if (++wp >= maxSamples) wp = 0;

        outL[i] = iL + (fL - iL) * sMix;
        outR[i] = iR + (fR - iR) * sMix;
    }

    state.writePos = wp;
    state.ic1L = ic1L;
    state.ic2L = ic2L;
    state.ic1R = ic1R;
    state.ic2R = ic2R;
}

} // namespace kernels
} // namespace cowrack
