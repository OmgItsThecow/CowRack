#include "cowrack/DspKernels.h"
#include "cowrack/DspTypes.h"

#include <algorithm>
#include <cmath>

#if defined(__ARM_NEON) || defined(__ARM_NEON__)
#include <arm_neon.h>
#endif

namespace cowrack {

void PolySignal::foldToMono(float* out, int frames) const {
    const int n = std::min(frames, kMaxBlockSize);
    if (n <= 0 || !out) return;

    const int vCount = std::clamp(activeVoices, 1, kMaxVoices);
    const float invNorm = 1.0f / std::sqrt(static_cast<float>(vCount));

    for (int i = 0; i < n; ++i) {
        float sum = 0.0f;
        for (int v = 0; v < vCount; ++v) {
            sum += voices[v][i];
        }
        out[i] = sum * invNorm;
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
#endif
    for (; i < count; ++i) {
        dst[i] += src[i] * safeGain;
    }
}

void softClip5VBlock(float* buf, int count) {
    if (!buf || count <= 0) return;
    for (int i = 0; i < count; ++i) {
        buf[i] = 5.0f * std::tanh(sanitizef(buf[i]) * 0.2f);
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
    const float safeCutoff = sanitizeParam(cutoff, 20.0f, sr * 0.44f, 1000.0f);
    const float safeRes = sanitizeParam(res, 0.0f, 0.975f, 0.1f);
    const float safeCvAmt = sanitizeParam(cvAmt, -10.0f, 10.0f, 0.0f);
    const float safeDrive = sanitizeParam(drive, 0.1f, 20.0f, 1.0f);
    const float maxFc = sr * 0.44f;

    float ic1eq = sanitizef(state.ic1eq);
    float ic2eq = sanitizef(state.ic2eq);

    for (int i = 0; i < count; ++i) {
        const float cutSample = (cutCv && std::isfinite(cutCv[i])) ? cutCv[i] : 0.0f;
        const float resSample = (resCv && std::isfinite(resCv[i])) ? resCv[i] : 0.0f;
        const float cvMod = cutCv ? std::clamp(cutSample * safeCvAmt, -5.0f, 5.0f) : 0.0f;
        const float fc = std::clamp(safeCutoff * std::exp2(cvMod), 20.0f, maxFc);
        const float rq = std::clamp(safeRes + (resCv ? resSample * 0.08f : 0.0f), 0.0f, 0.975f);

        const float g = std::tan(kPi * fc / sr);
        const float k = 2.0f - 2.0f * rq;
        const float a1 = 1.0f / (1.0f + g * (g + k));
        const float a2 = g * a1;
        const float a3 = g * a2;

        const float v0 = std::tanh((sanitizef(in[i]) * 0.2f) * safeDrive) * 5.0f;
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
            analogDrift = std::sin(dPh * kTwoPi) * 0.008f * sDriftAmt;
        }

        const float pitchSample = (pitchCv ? pitchCv[i] : 0.0f) + sBaseSemi + analogDrift +
            (fmCv ? fmCv[i] * sFmAmt : 0.0f);
        if (pitchSample != lastCv) {
            lastCv = pitchSample;
            const float safeCv = std::isfinite(pitchSample) ? std::clamp(pitchSample, -6.0f, 8.0f) : 0.0f;
            cachedFreq = std::clamp(kC4Freq * std::exp2(safeCv), 4.0f, 19500.0f);
        }
        const float dt = cachedFreq * invSr;
        ph += dt;
        if (ph >= 1.0f) ph -= 1.0f;

        const float pw = std::clamp(
            sBasePw + (pwmCv ? (pwmCv[i] * 0.2f) * sPwmAmt : 0.0f),
            0.05f, 0.95f
        );

        const float sinVal = std::sin(ph * kTwoPi);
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
    const float safeDetune = sanitizeParam(detune, 0.0f, 2.0f, 0.5f);
    const float safeGain = sanitizeParam(gain, 0.0f, 4.0f, 1.0f);
    const float norm = 1.0f / std::sqrt(static_cast<float>(wCount));

    for (int i = 0; i < count; ++i) {
        const float envVal = (envBuf && std::isfinite(envBuf[i])) ? std::clamp(envBuf[i], 0.0f, 2.0f) : 1.0f;
        if (envVal <= 1e-4f) {
            outL[i] = 0.0f;
            outR[i] = 0.0f;
            continue;
        }
        const float pitchSample = (pitchCv && std::isfinite(pitchCv[i])) ? pitchCv[i] : -1.0f;
        const float cv = pitchCv ? std::clamp(pitchSample, -6.0f, 6.0f) : -1.0f;
        const float baseFreq = std::clamp(kC4Freq * std::exp2(cv), 15.0f, 16000.0f);

        float sumL = 0.0f;
        float sumR = 0.0f;
        for (int w = 0; w < wCount; ++w) {
            const float dtVal = std::isfinite(detuneTable[w]) ? detuneTable[w] : 0.0f;
            const float f = std::clamp(baseFreq * (1.0f + dtVal * safeDetune * 0.65f), 12.0f, 19000.0f);
            const float dt = f / sr;
            float ph = std::isfinite(phases[w]) ? (phases[w] + dt) : 0.0f;
            if (ph >= 1.0f || ph < 0.0f) ph -= std::floor(ph);
            phases[w] = ph;

            const float saw = (1.0f - 2.0f * ph) + polyBlep(ph, dt);
            const float pan = (w == 0) ? 0.5f : ((w % 2 == 1) ? 0.22f : 0.78f);
            sumL += saw * (1.0f - pan) * 1.4f;
            sumR += saw * pan * 1.4f;
        }
        const float scale = norm * envVal * safeGain * 3.8f;
        outL[i] = sanitizef(5.0f * std::tanh((sumL * scale) * 0.2f));
        outR[i] = sanitizef(5.0f * std::tanh((sumR * scale) * 0.2f));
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

        const float stL = 5.0f * std::tanh(sanitizef(yL * wet1 + yR * wet2) * 0.2f);
        const float stR = 5.0f * std::tanh(sanitizef(yR * wet1 + yL * wet2) * 0.2f);
        outL[i] = iL + (stL - iL) * sMix;
        outR[i] = iR + (stR - iR) * sMix;
    }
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

        state.bufL[wp] = 5.0f * std::tanh(sanitizef(iL + fbL) * 0.2f);
        state.bufR[wp] = 5.0f * std::tanh(sanitizef(iR + fbR) * 0.2f);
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
