#include <jni.h>
#include <algorithm>
#include <cmath>
#include <cstdint>

#if defined(__ARM_NEON) || defined(__ARM_NEON__)
#include <arm_neon.h>
#endif

namespace {

inline float sanitizef(float v) {
    if (!std::isfinite(v) || std::fabs(v) < 1e-18f) return 0.0f;
    return std::clamp(v, -24.0f, 24.0f);
}

inline float sanitizeParam(float v, float minV, float maxV, float fallback) {
    if (!std::isfinite(v)) return fallback;
    return std::clamp(v, minV, maxV);
}

inline float polyBlep(float t, float dt) {
    if (!std::isfinite(t) || !std::isfinite(dt) || dt <= 0.0f) return 0.0f;
    if (t < dt) {
        float x = t / dt;
        return x + x - x * x - 1.0f;
    }
    if (t > 1.0f - dt) {
        float x = (t - 1.0f) / dt;
        return x * x + x + x + 1.0f;
    }
    return 0.0f;
}

} // namespace

extern "C" {

JNIEXPORT void JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeMixAddBlock(
    JNIEnv* env, jobject /*thiz*/, jfloatArray dstArr, jfloatArray srcArr, jfloat gain, jint count
) {
    if (!env || !dstArr || !srcArr || count <= 0) return;
    const jsize dstLen = env->GetArrayLength(dstArr);
    const jsize srcLen = env->GetArrayLength(srcArr);
    const jint safeCount = std::min<jint>(count, std::min(dstLen, srcLen));
    if (safeCount <= 0) return;

    const float safeGain = std::isfinite(gain) ? gain : 0.0f;

    jfloat* dst = env->GetFloatArrayElements(dstArr, nullptr);
    jfloat* src = env->GetFloatArrayElements(srcArr, nullptr);
    if (!dst || !src) {
        if (src) env->ReleaseFloatArrayElements(srcArr, src, JNI_ABORT);
        if (dst) env->ReleaseFloatArrayElements(dstArr, dst, JNI_ABORT);
        return;
    }

    int i = 0;
#if defined(__ARM_NEON) || defined(__ARM_NEON__)
    float32x4_t vGain = vdupq_n_f32(safeGain);
    for (; i + 4 <= safeCount; i += 4) {
        float32x4_t vd = vld1q_f32(dst + i);
        float32x4_t vs = vld1q_f32(src + i);
        vd = vmlaq_f32(vd, vs, vGain);
        vst1q_f32(dst + i, vd);
    }
#endif
    for (; i < safeCount; ++i) {
        dst[i] += src[i] * safeGain;
    }

    env->ReleaseFloatArrayElements(srcArr, src, JNI_ABORT);
    env->ReleaseFloatArrayElements(dstArr, dst, 0);
}

JNIEXPORT void JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeSoftClip5VBlock(
    JNIEnv* env, jobject /*thiz*/, jfloatArray bufArr, jint count
) {
    if (!env || !bufArr || count <= 0) return;
    const jint safeCount = std::min<jint>(count, env->GetArrayLength(bufArr));
    if (safeCount <= 0) return;

    jfloat* buf = env->GetFloatArrayElements(bufArr, nullptr);
    if (!buf) return;

    for (int i = 0; i < safeCount; ++i) {
        buf[i] = 5.0f * std::tanh(sanitizef(buf[i]) * 0.2f);
    }
    env->ReleaseFloatArrayElements(bufArr, buf, 0);
}

JNIEXPORT void JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeZdfSvfBlock(
    JNIEnv* env, jobject /*thiz*/,
    jfloatArray inArr, jfloatArray cutArr, jboolean hasCut,
    jfloatArray resArr, jboolean hasRes,
    jfloatArray lpOutArr, jfloatArray bpOutArr, jfloatArray hpOutArr, jfloatArray notchOutArr,
    jfloatArray stateArr,
    jfloat cutoff, jfloat res, jfloat cvAmt, jfloat drive, jfloat sampleRate, jint count
) {
    if (!env || !inArr || !lpOutArr || !bpOutArr || !hpOutArr || !notchOutArr || !stateArr || count <= 0) {
        return;
    }
    if (env->GetArrayLength(stateArr) < 2) return;

    jint safeCount = std::min<jint>(
        count,
        std::min({
            env->GetArrayLength(inArr),
            env->GetArrayLength(lpOutArr),
            env->GetArrayLength(bpOutArr),
            env->GetArrayLength(hpOutArr),
            env->GetArrayLength(notchOutArr)
        })
    );
    const bool useCut = (hasCut == JNI_TRUE) && (cutArr != nullptr);
    const bool useRes = (hasRes == JNI_TRUE) && (resArr != nullptr);
    if (useCut) safeCount = std::min<jint>(safeCount, env->GetArrayLength(cutArr));
    if (useRes) safeCount = std::min<jint>(safeCount, env->GetArrayLength(resArr));
    if (safeCount <= 0) return;

    jfloat* in = env->GetFloatArrayElements(inArr, nullptr);
    jfloat* cut = useCut ? env->GetFloatArrayElements(cutArr, nullptr) : nullptr;
    jfloat* resCv = useRes ? env->GetFloatArrayElements(resArr, nullptr) : nullptr;
    jfloat* lpOut = env->GetFloatArrayElements(lpOutArr, nullptr);
    jfloat* bpOut = env->GetFloatArrayElements(bpOutArr, nullptr);
    jfloat* hpOut = env->GetFloatArrayElements(hpOutArr, nullptr);
    jfloat* notchOut = env->GetFloatArrayElements(notchOutArr, nullptr);
    jfloat* state = env->GetFloatArrayElements(stateArr, nullptr);

    if (!in || !lpOut || !bpOut || !hpOut || !notchOut || !state || (useCut && !cut) || (useRes && !resCv)) {
        if (in) env->ReleaseFloatArrayElements(inArr, in, JNI_ABORT);
        if (cut) env->ReleaseFloatArrayElements(cutArr, cut, JNI_ABORT);
        if (resCv) env->ReleaseFloatArrayElements(resArr, resCv, JNI_ABORT);
        if (lpOut) env->ReleaseFloatArrayElements(lpOutArr, lpOut, JNI_ABORT);
        if (bpOut) env->ReleaseFloatArrayElements(bpOutArr, bpOut, JNI_ABORT);
        if (hpOut) env->ReleaseFloatArrayElements(hpOutArr, hpOut, JNI_ABORT);
        if (notchOut) env->ReleaseFloatArrayElements(notchOutArr, notchOut, JNI_ABORT);
        if (state) env->ReleaseFloatArrayElements(stateArr, state, JNI_ABORT);
        return;
    }

    const float sr = (std::isfinite(sampleRate) && sampleRate >= 8000.0f) ? sampleRate : 48000.0f;
    const float safeCutoff = sanitizeParam(cutoff, 20.0f, sr * 0.44f, 1000.0f);
    const float safeRes = sanitizeParam(res, 0.0f, 0.975f, 0.1f);
    const float safeCvAmt = sanitizeParam(cvAmt, -10.0f, 10.0f, 0.0f);
    const float safeDrive = sanitizeParam(drive, 0.1f, 20.0f, 1.0f);

    float ic1eq = sanitizef(state[0]);
    float ic2eq = sanitizef(state[1]);
    constexpr float kPi = 3.14159265358979f;
    const float maxFc = sr * 0.44f;

    for (int i = 0; i < safeCount; ++i) {
        const float cutSample = (useCut && std::isfinite(cut[i])) ? cut[i] : 0.0f;
        const float resSample = (useRes && std::isfinite(resCv[i])) ? resCv[i] : 0.0f;
        const float cvMod = useCut ? std::clamp(cutSample * safeCvAmt, -5.0f, 5.0f) : 0.0f;
        const float fc = std::clamp(safeCutoff * std::exp2(cvMod), 20.0f, maxFc);
        const float rq = std::clamp(safeRes + (useRes ? resSample * 0.1667f : 0.0f), 0.0f, 0.975f);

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

    state[0] = ic1eq;
    state[1] = ic2eq;

    env->ReleaseFloatArrayElements(inArr, in, JNI_ABORT);
    if (cut) env->ReleaseFloatArrayElements(cutArr, cut, JNI_ABORT);
    if (resCv) env->ReleaseFloatArrayElements(resArr, resCv, JNI_ABORT);
    env->ReleaseFloatArrayElements(lpOutArr, lpOut, 0);
    env->ReleaseFloatArrayElements(bpOutArr, bpOut, 0);
    env->ReleaseFloatArrayElements(hpOutArr, hpOut, 0);
    env->ReleaseFloatArrayElements(notchOutArr, notchOut, 0);
    env->ReleaseFloatArrayElements(stateArr, state, 0);
}

JNIEXPORT void JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeSupersawBlock(
    JNIEnv* env, jobject /*thiz*/,
    jfloatArray outLArr, jfloatArray outRArr,
    jfloatArray pitchArr, jboolean hasPitch,
    jfloatArray envArr, jfloatArray phasesArr, jfloatArray detuneArr,
    jint waves, jfloat detune, jfloat gain, jfloat sampleRate, jint count
) {
    if (!env || !outLArr || !outRArr || !phasesArr || !detuneArr || count <= 0) return;

    jint safeCount = std::min<jint>(
        count,
        std::min(env->GetArrayLength(outLArr), env->GetArrayLength(outRArr))
    );
    const bool usePitch = (hasPitch == JNI_TRUE) && (pitchArr != nullptr);
    const bool useEnv = (envArr != nullptr);
    if (usePitch) safeCount = std::min<jint>(safeCount, env->GetArrayLength(pitchArr));
    if (useEnv) safeCount = std::min<jint>(safeCount, env->GetArrayLength(envArr));
    if (safeCount <= 0) return;

    const jsize phasesLen = env->GetArrayLength(phasesArr);
    const jsize detuneLen = env->GetArrayLength(detuneArr);
    const int wCount = std::clamp<int>(waves, 1, std::min<int>(9, std::min(phasesLen, detuneLen)));
    if (wCount <= 0) return;

    jfloat* outL = env->GetFloatArrayElements(outLArr, nullptr);
    jfloat* outR = env->GetFloatArrayElements(outRArr, nullptr);
    jfloat* pitch = usePitch ? env->GetFloatArrayElements(pitchArr, nullptr) : nullptr;
    jfloat* envBuf = useEnv ? env->GetFloatArrayElements(envArr, nullptr) : nullptr;
    jfloat* phases = env->GetFloatArrayElements(phasesArr, nullptr);
    jfloat* detuneTable = env->GetFloatArrayElements(detuneArr, nullptr);

    if (!outL || !outR || !phases || !detuneTable || (usePitch && !pitch) || (useEnv && !envBuf)) {
        if (outL) env->ReleaseFloatArrayElements(outLArr, outL, JNI_ABORT);
        if (outR) env->ReleaseFloatArrayElements(outRArr, outR, JNI_ABORT);
        if (pitch) env->ReleaseFloatArrayElements(pitchArr, pitch, JNI_ABORT);
        if (envBuf) env->ReleaseFloatArrayElements(envArr, envBuf, JNI_ABORT);
        if (phases) env->ReleaseFloatArrayElements(phasesArr, phases, JNI_ABORT);
        if (detuneTable) env->ReleaseFloatArrayElements(detuneArr, detuneTable, JNI_ABORT);
        return;
    }

    const float sr = (std::isfinite(sampleRate) && sampleRate >= 8000.0f) ? sampleRate : 48000.0f;
    const float safeDetune = sanitizeParam(detune, 0.0f, 2.0f, 0.5f);
    const float safeGain = sanitizeParam(gain, 0.0f, 4.0f, 1.0f);
    const float norm = 1.0f / std::sqrt(static_cast<float>(wCount));

    for (int i = 0; i < safeCount; ++i) {
        const float envVal = (useEnv && std::isfinite(envBuf[i])) ? std::clamp(envBuf[i], 0.0f, 2.0f) : 1.0f;
        if (envVal <= 1e-4f) {
            outL[i] = 0.0f;
            outR[i] = 0.0f;
            continue;
        }
        const float pitchSample = (usePitch && std::isfinite(pitch[i])) ? pitch[i] : -1.0f;
        const float cv = usePitch ? std::clamp(pitchSample, -6.0f, 6.0f) : -1.0f;
        const float baseFreq = std::clamp(261.62558f * std::exp2(cv), 15.0f, 16000.0f);

        float sumL = 0.0f;
        float sumR = 0.0f;
        for (int w = 0; w < wCount; ++w) {
            const float dtVal = std::isfinite(detuneTable[w]) ? detuneTable[w] : 0.0f;
            const float f = std::clamp(baseFreq * (1.0f + dtVal * safeDetune * 0.65f), 12.0f, 19000.0f);
            const float dt = f / sr;
            float ph = std::isfinite(phases[w]) ? (phases[w] + dt) : 0.0f;
            if (ph >= 1.0f || ph < 0.0f) ph -= std::floor(ph);
            phases[w] = ph;

            const float saw = (2.0f * ph - 1.0f) - polyBlep(ph, dt);
            const float pan = (w == 0) ? 0.5f : ((w % 2 == 1) ? 0.22f : 0.78f);
            sumL += saw * (1.0f - pan) * 1.4f;
            sumR += saw * pan * 1.4f;
        }
        const float scale = norm * envVal * safeGain * 3.8f;
        outL[i] = sanitizef(5.0f * std::tanh((sumL * scale) * 0.2f));
        outR[i] = sanitizef(5.0f * std::tanh((sumR * scale) * 0.2f));
    }

    env->ReleaseFloatArrayElements(outLArr, outL, 0);
    env->ReleaseFloatArrayElements(outRArr, outR, 0);
    if (pitch) env->ReleaseFloatArrayElements(pitchArr, pitch, JNI_ABORT);
    if (envBuf) env->ReleaseFloatArrayElements(envArr, envBuf, JNI_ABORT);
    env->ReleaseFloatArrayElements(phasesArr, phases, 0);
    env->ReleaseFloatArrayElements(detuneArr, detuneTable, JNI_ABORT);
}

JNIEXPORT void JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeFreeverbBlock(
    JNIEnv* env, jobject /*thiz*/,
    jfloatArray inLArr, jfloatArray inRArr, jfloatArray sizeCvArr, jboolean hasSizeCv,
    jfloatArray outLArr, jfloatArray outRArr,
    jfloatArray combBufArr, jintArray combPosArr, jfloatArray combFiltArr,
    jfloatArray apBufArr, jintArray apPosArr,
    jfloat baseSize, jfloat damp, jfloat width, jfloat mix, jint count
) {
    if (!env || !inLArr || !inRArr || !outLArr || !outRArr ||
        !combBufArr || !combPosArr || !combFiltArr || !apBufArr || !apPosArr || count <= 0) {
        return;
    }

    static constexpr int kCombLensL[4] = {1213, 1291, 1399, 1487};
    static constexpr int kCombLensR[4] = {1237, 1319, 1423, 1511};
    static constexpr int kCombOffL[4]  = {0, 1213, 2504, 3903};
    static constexpr int kCombOffR[4]  = {5390, 6627, 7946, 9369};
    static constexpr int kTotalComb    = 9369 + 1511;

    static constexpr int kApLensL[2]   = {607, 241};
    static constexpr int kApLensR[2]   = {630, 264};
    static constexpr int kApOffL[2]    = {0, 607};
    static constexpr int kApOffR[2]    = {848, 1478};
    static constexpr int kTotalAp      = 1478 + 264;

    if (env->GetArrayLength(combBufArr) < kTotalComb ||
        env->GetArrayLength(combPosArr) < 8 ||
        env->GetArrayLength(combFiltArr) < 8 ||
        env->GetArrayLength(apBufArr) < kTotalAp ||
        env->GetArrayLength(apPosArr) < 4) {
        return;
    }

    jint safeCount = std::min<jint>(
        count,
        std::min({
            env->GetArrayLength(inLArr),
            env->GetArrayLength(inRArr),
            env->GetArrayLength(outLArr),
            env->GetArrayLength(outRArr)
        })
    );
    const bool useSizeCv = (hasSizeCv == JNI_TRUE) && (sizeCvArr != nullptr);
    if (useSizeCv) safeCount = std::min<jint>(safeCount, env->GetArrayLength(sizeCvArr));
    if (safeCount <= 0) return;

    jfloat* inL = env->GetFloatArrayElements(inLArr, nullptr);
    jfloat* inR = env->GetFloatArrayElements(inRArr, nullptr);
    jfloat* sizeCv = useSizeCv ? env->GetFloatArrayElements(sizeCvArr, nullptr) : nullptr;
    jfloat* outL = env->GetFloatArrayElements(outLArr, nullptr);
    jfloat* outR = env->GetFloatArrayElements(outRArr, nullptr);
    jfloat* combBuf = env->GetFloatArrayElements(combBufArr, nullptr);
    jint* combPos = env->GetIntArrayElements(combPosArr, nullptr);
    jfloat* combFilt = env->GetFloatArrayElements(combFiltArr, nullptr);
    jfloat* apBuf = env->GetFloatArrayElements(apBufArr, nullptr);
    jint* apPos = env->GetIntArrayElements(apPosArr, nullptr);

    if (!inL || !inR || !outL || !outR || !combBuf || !combPos || !combFilt || !apBuf || !apPos) {
        if (inL) env->ReleaseFloatArrayElements(inLArr, inL, JNI_ABORT);
        if (inR) env->ReleaseFloatArrayElements(inRArr, inR, JNI_ABORT);
        if (sizeCv) env->ReleaseFloatArrayElements(sizeCvArr, sizeCv, JNI_ABORT);
        if (outL) env->ReleaseFloatArrayElements(outLArr, outL, JNI_ABORT);
        if (outR) env->ReleaseFloatArrayElements(outRArr, outR, JNI_ABORT);
        if (combBuf) env->ReleaseFloatArrayElements(combBufArr, combBuf, JNI_ABORT);
        if (combPos) env->ReleaseIntArrayElements(combPosArr, combPos, JNI_ABORT);
        if (combFilt) env->ReleaseFloatArrayElements(combFiltArr, combFilt, JNI_ABORT);
        if (apBuf) env->ReleaseFloatArrayElements(apBufArr, apBuf, JNI_ABORT);
        if (apPos) env->ReleaseIntArrayElements(apPosArr, apPos, JNI_ABORT);
        return;
    }

    const float sBaseSize = sanitizeParam(baseSize, 0.1f, 0.96f, 0.7f);
    const float sDamp = sanitizeParam(damp, 0.0f, 0.99f, 0.3f);
    const float oneMinusDamp = 1.0f - sDamp;
    const float sWidth = sanitizeParam(width, 0.0f, 1.0f, 1.0f);
    const float sMix = sanitizeParam(mix, 0.0f, 1.0f, 0.25f);
    const float wet1 = sWidth * 0.5f + 0.5f;
    const float wet2 = (1.0f - sWidth) * 0.5f;

    for (int i = 0; i < safeCount; ++i) {
        const float fb = std::clamp(
            sBaseSize + (sizeCv ? sizeCv[i] * 0.08f : 0.0f),
            0.1f, 0.96f
        );
        const float iL = sanitizef(inL[i]);
        const float iR = sanitizef(inR[i]);
        const float monoIn = (iL + iR) * 0.35f;

        float sumL = 0.0f;
        float sumR = 0.0f;
        for (int c = 0; c < 4; ++c) {
            int pL = combPos[c];
            float* cL = combBuf + kCombOffL[c];
            const float outCL = cL[pL];
            const float fL = outCL * oneMinusDamp + combFilt[c] * sDamp;
            combFilt[c] = fL;
            cL[pL] = sanitizef(monoIn + fL * fb);
            if (++pL >= kCombLensL[c]) pL = 0;
            combPos[c] = pL;
            sumL += outCL;

            int pR = combPos[c + 4];
            float* cR = combBuf + kCombOffR[c];
            const float outCR = cR[pR];
            const float fR = outCR * oneMinusDamp + combFilt[c + 4] * sDamp;
            combFilt[c + 4] = fR;
            cR[pR] = sanitizef(monoIn + fR * fb);
            if (++pR >= kCombLensR[c]) pR = 0;
            combPos[c + 4] = pR;
            sumR += outCR;
        }

        float yL = sumL;
        float yR = sumR;
        for (int a = 0; a < 2; ++a) {
            int pL = apPos[a];
            float* bL = apBuf + kApOffL[a];
            const float bufL = bL[pL];
            const float oL = -yL + bufL;
            bL[pL] = yL + bufL * 0.5f;
            if (++pL >= kApLensL[a]) pL = 0;
            apPos[a] = pL;
            yL = oL;

            int pR = apPos[a + 2];
            float* bR = apBuf + kApOffR[a];
            const float bufR = bR[pR];
            const float oR = -yR + bufR;
            bR[pR] = yR + bufR * 0.5f;
            if (++pR >= kApLensR[a]) pR = 0;
            apPos[a + 2] = pR;
            yR = oR;
        }

        const float stL = 5.0f * std::tanh(sanitizef(yL * wet1 + yR * wet2) * 0.2f);
        const float stR = 5.0f * std::tanh(sanitizef(yR * wet1 + yL * wet2) * 0.2f);
        outL[i] = iL + (stL - iL) * sMix;
        outR[i] = iR + (stR - iR) * sMix;
    }

    env->ReleaseFloatArrayElements(inLArr, inL, JNI_ABORT);
    env->ReleaseFloatArrayElements(inRArr, inR, JNI_ABORT);
    if (sizeCv) env->ReleaseFloatArrayElements(sizeCvArr, sizeCv, JNI_ABORT);
    env->ReleaseFloatArrayElements(outLArr, outL, 0);
    env->ReleaseFloatArrayElements(outRArr, outR, 0);
    env->ReleaseFloatArrayElements(combBufArr, combBuf, 0);
    env->ReleaseIntArrayElements(combPosArr, combPos, 0);
    env->ReleaseFloatArrayElements(combFiltArr, combFilt, 0);
    env->ReleaseFloatArrayElements(apBufArr, apBuf, 0);
    env->ReleaseIntArrayElements(apPosArr, apPos, 0);
}

JNIEXPORT void JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeVcoVoiceBlock(
    JNIEnv* env, jobject /*thiz*/,
    jfloatArray pitchArr, jboolean hasPitch,
    jfloatArray fmArr, jboolean hasFm,
    jfloatArray pwmArr, jboolean hasPwm,
    jfloatArray syncArr, jboolean hasSync,
    jfloatArray outSinArr, jfloatArray outTriArr, jfloatArray outSawArr, jfloatArray outPlsArr,
    jfloatArray stateArr,
    jfloat baseSemiOffset, jfloat fmAmt, jfloat basePw, jfloat pwmAmt, jfloat driftAmt,
    jfloat sampleRate, jint count
) {
    if (!env || !outSinArr || !outTriArr || !outSawArr || !outPlsArr || !stateArr || count <= 0) return;
    if (env->GetArrayLength(stateArr) < 3) return;

    jint safeCount = std::min<jint>(
        count,
        std::min({
            env->GetArrayLength(outSinArr),
            env->GetArrayLength(outTriArr),
            env->GetArrayLength(outSawArr),
            env->GetArrayLength(outPlsArr)
        })
    );
    const bool usePitch = (hasPitch == JNI_TRUE) && (pitchArr != nullptr);
    const bool useFm = (hasFm == JNI_TRUE) && (fmArr != nullptr);
    const bool usePwm = (hasPwm == JNI_TRUE) && (pwmArr != nullptr);
    const bool useSync = (hasSync == JNI_TRUE) && (syncArr != nullptr);
    if (usePitch) safeCount = std::min<jint>(safeCount, env->GetArrayLength(pitchArr));
    if (useFm) safeCount = std::min<jint>(safeCount, env->GetArrayLength(fmArr));
    if (usePwm) safeCount = std::min<jint>(safeCount, env->GetArrayLength(pwmArr));
    if (useSync) safeCount = std::min<jint>(safeCount, env->GetArrayLength(syncArr));
    if (safeCount <= 0) return;

    jfloat* pitchIn = usePitch ? env->GetFloatArrayElements(pitchArr, nullptr) : nullptr;
    jfloat* fmIn = useFm ? env->GetFloatArrayElements(fmArr, nullptr) : nullptr;
    jfloat* pwmIn = usePwm ? env->GetFloatArrayElements(pwmArr, nullptr) : nullptr;
    jfloat* syncIn = useSync ? env->GetFloatArrayElements(syncArr, nullptr) : nullptr;
    jfloat* outSin = env->GetFloatArrayElements(outSinArr, nullptr);
    jfloat* outTri = env->GetFloatArrayElements(outTriArr, nullptr);
    jfloat* outSaw = env->GetFloatArrayElements(outSawArr, nullptr);
    jfloat* outPls = env->GetFloatArrayElements(outPlsArr, nullptr);
    jfloat* st = env->GetFloatArrayElements(stateArr, nullptr);

    if (!outSin || !outTri || !outSaw || !outPls || !st) {
        if (pitchIn) env->ReleaseFloatArrayElements(pitchArr, pitchIn, JNI_ABORT);
        if (fmIn) env->ReleaseFloatArrayElements(fmArr, fmIn, JNI_ABORT);
        if (pwmIn) env->ReleaseFloatArrayElements(pwmArr, pwmIn, JNI_ABORT);
        if (syncIn) env->ReleaseFloatArrayElements(syncArr, syncIn, JNI_ABORT);
        if (outSin) env->ReleaseFloatArrayElements(outSinArr, outSin, JNI_ABORT);
        if (outTri) env->ReleaseFloatArrayElements(outTriArr, outTri, JNI_ABORT);
        if (outSaw) env->ReleaseFloatArrayElements(outSawArr, outSaw, JNI_ABORT);
        if (outPls) env->ReleaseFloatArrayElements(outPlsArr, outPls, JNI_ABORT);
        if (st) env->ReleaseFloatArrayElements(stateArr, st, JNI_ABORT);
        return;
    }

    static constexpr float kTwoPi = 6.283185307179586f;
    static constexpr float kC4Freq = 261.625565f;
    const float sr = sanitizeParam(sampleRate, 8000.0f, 192000.0f, 48000.0f);
    const float invSr = 1.0f / sr;
    const float sBaseSemi = sanitizeParam(baseSemiOffset, -10.0f, 10.0f, 0.0f);
    const float sFmAmt = sanitizeParam(fmAmt, -8.0f, 8.0f, 0.0f);
    const float sBasePw = sanitizeParam(basePw, 0.05f, 0.95f, 0.5f);
    const float sPwmAmt = sanitizeParam(pwmAmt, -1.0f, 1.0f, 0.0f);
    const float sDriftAmt = sanitizeParam(driftAmt, 0.0f, 2.0f, 0.0f);
    const bool hasDrift = sDriftAmt > 0.001f;

    float ph = st[0];
    if (!std::isfinite(ph) || ph < 0.0f || ph >= 1.0f) ph = 0.0f;
    float dPh = st[1];
    if (!std::isfinite(dPh) || dPh < 0.0f || dPh >= 1.0f) dPh = 0.0f;
    bool prevSyncHigh = st[2] > 0.5f;

    float lastCv = NAN;
    float cachedFreq = kC4Freq;

    for (int i = 0; i < safeCount; ++i) {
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

        const float pitchCv = (pitchIn ? pitchIn[i] : 0.0f) + sBaseSemi + analogDrift +
            (fmIn ? fmIn[i] * sFmAmt : 0.0f);
        if (pitchCv != lastCv) {
            lastCv = pitchCv;
            const float safeCv = std::isfinite(pitchCv) ? std::clamp(pitchCv, -6.0f, 8.0f) : 0.0f;
            cachedFreq = std::clamp(kC4Freq * std::exp2(safeCv), 4.0f, 19500.0f);
        }
        const float dt = cachedFreq * invSr;
        ph += dt;
        if (ph >= 1.0f) ph -= 1.0f;

        const float pw = std::clamp(
            sBasePw + (pwmIn ? (pwmIn[i] * 0.2f) * sPwmAmt : 0.0f),
            0.05f, 0.95f
        );

        const float sinVal = std::sin(ph * kTwoPi);
        const float triVal = 1.0f - 4.0f * std::fabs(ph - 0.5f);
        const float sawVal = (2.0f * ph - 1.0f) - polyBlep(ph, dt);
        float p2 = ph + (1.0f - pw);
        if (p2 >= 1.0f) p2 -= 1.0f;
        const float sqRaw = (ph < pw ? 1.0f : -1.0f);
        const float plsVal = sqRaw + polyBlep(ph, dt) - polyBlep(p2, dt);

        outSin[i] = sinVal * 5.0f;
        outTri[i] = triVal * 5.0f;
        outSaw[i] = sawVal * 5.0f;
        outPls[i] = plsVal * 5.0f;
    }

    st[0] = ph;
    st[1] = dPh;
    st[2] = prevSyncHigh ? 1.0f : 0.0f;

    if (pitchIn) env->ReleaseFloatArrayElements(pitchArr, pitchIn, JNI_ABORT);
    if (fmIn) env->ReleaseFloatArrayElements(fmArr, fmIn, JNI_ABORT);
    if (pwmIn) env->ReleaseFloatArrayElements(pwmArr, pwmIn, JNI_ABORT);
    if (syncIn) env->ReleaseFloatArrayElements(syncArr, syncIn, JNI_ABORT);
    env->ReleaseFloatArrayElements(outSinArr, outSin, 0);
    env->ReleaseFloatArrayElements(outTriArr, outTri, 0);
    env->ReleaseFloatArrayElements(outSawArr, outSaw, 0);
    env->ReleaseFloatArrayElements(outPlsArr, outPls, 0);
    env->ReleaseFloatArrayElements(stateArr, st, 0);
}

JNIEXPORT void JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeStereoDelayBlock(
    JNIEnv* env, jobject /*thiz*/,
    jfloatArray inLArr, jfloatArray inRArr,
    jfloatArray timeCvArr, jboolean hasTimeCv,
    jfloatArray fbCvArr, jboolean hasFbCv,
    jfloatArray outLArr, jfloatArray outRArr,
    jfloatArray bufLArr, jfloatArray bufRArr,
    jfloatArray stateArr,
    jfloat baseTimeL, jfloat baseTimeR, jfloat baseFb, jfloat pingPong,
    jfloat dampHz, jfloat mix, jfloat syncedMs, jfloat sampleRate, jint count
) {
    if (!env || !inLArr || !inRArr || !outLArr || !outRArr ||
        !bufLArr || !bufRArr || !stateArr || count <= 0) return;
    if (env->GetArrayLength(stateArr) < 5) return;
    const int maxSamples = std::min(env->GetArrayLength(bufLArr), env->GetArrayLength(bufRArr));
    if (maxSamples < 16) return;

    jint safeCount = std::min<jint>(
        count,
        std::min({
            env->GetArrayLength(inLArr),
            env->GetArrayLength(inRArr),
            env->GetArrayLength(outLArr),
            env->GetArrayLength(outRArr)
        })
    );
    const bool useTimeCv = (hasTimeCv == JNI_TRUE) && (timeCvArr != nullptr);
    const bool useFbCv = (hasFbCv == JNI_TRUE) && (fbCvArr != nullptr);
    if (useTimeCv) safeCount = std::min<jint>(safeCount, env->GetArrayLength(timeCvArr));
    if (useFbCv) safeCount = std::min<jint>(safeCount, env->GetArrayLength(fbCvArr));
    if (safeCount <= 0) return;

    jfloat* inL = env->GetFloatArrayElements(inLArr, nullptr);
    jfloat* inR = env->GetFloatArrayElements(inRArr, nullptr);
    jfloat* timeCv = useTimeCv ? env->GetFloatArrayElements(timeCvArr, nullptr) : nullptr;
    jfloat* fbCv = useFbCv ? env->GetFloatArrayElements(fbCvArr, nullptr) : nullptr;
    jfloat* outL = env->GetFloatArrayElements(outLArr, nullptr);
    jfloat* outR = env->GetFloatArrayElements(outRArr, nullptr);
    jfloat* bufL = env->GetFloatArrayElements(bufLArr, nullptr);
    jfloat* bufR = env->GetFloatArrayElements(bufRArr, nullptr);
    jfloat* st = env->GetFloatArrayElements(stateArr, nullptr);

    if (!inL || !inR || !outL || !outR || !bufL || !bufR || !st) {
        if (inL) env->ReleaseFloatArrayElements(inLArr, inL, JNI_ABORT);
        if (inR) env->ReleaseFloatArrayElements(inRArr, inR, JNI_ABORT);
        if (timeCv) env->ReleaseFloatArrayElements(timeCvArr, timeCv, JNI_ABORT);
        if (fbCv) env->ReleaseFloatArrayElements(fbCvArr, fbCv, JNI_ABORT);
        if (outL) env->ReleaseFloatArrayElements(outLArr, outL, JNI_ABORT);
        if (outR) env->ReleaseFloatArrayElements(outRArr, outR, JNI_ABORT);
        if (bufL) env->ReleaseFloatArrayElements(bufLArr, bufL, JNI_ABORT);
        if (bufR) env->ReleaseFloatArrayElements(bufRArr, bufR, JNI_ABORT);
        if (st) env->ReleaseFloatArrayElements(stateArr, st, JNI_ABORT);
        return;
    }

    const float sr = sanitizeParam(sampleRate, 8000.0f, 192000.0f, 48000.0f);
    const float msToSamples = sr * 0.001f;
    const float maxDelay = static_cast<float>(maxSamples - 2);
    const float sBaseTimeL = (syncedMs > 0.0f) ? syncedMs : sanitizeParam(baseTimeL, 5.0f, 1950.0f, 250.0f);
    const float sBaseTimeR = (syncedMs > 0.0f) ? syncedMs * 0.75f : sanitizeParam(baseTimeR, 5.0f, 1950.0f, 375.0f);
    const float sBaseFb = sanitizeParam(baseFb, 0.0f, 0.95f, 0.4f);
    const float sPing = sanitizeParam(pingPong, 0.0f, 1.0f, 0.5f);
    const float sMix = sanitizeParam(mix, 0.0f, 1.0f, 0.3f);
    const float sDampHz = sanitizeParam(dampHz, 80.0f, sr * 0.44f, 4500.0f);

    // Precompute ZDF SVF damping coefficients for the block
    const float g = std::tan(3.14159265359f * sDampHz / sr);
    const float k = 2.0f - 1.92f * 0.1f;
    const float a1 = 1.0f / (1.0f + g * (g + k));
    const float a2 = g * a1;
    const float a3 = g * a2;

    int wp = static_cast<int>(st[0]);
    if (wp < 0 || wp >= maxSamples) wp = 0;
    float ic1L = sanitizef(st[1]);
    float ic2L = sanitizef(st[2]);
    float ic1R = sanitizef(st[3]);
    float ic2R = sanitizef(st[4]);

    for (int i = 0; i < safeCount; ++i) {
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
        const float tapL = bufL[i0L] + (bufL[i1L] - bufL[i0L]) * (pL - static_cast<float>(i0L));

        float pR = static_cast<float>(wp) - dR;
        if (pR < 0.0f) pR += static_cast<float>(maxSamples);
        const int i0R = static_cast<int>(pR);
        const int i1R = (i0R + 1 >= maxSamples) ? 0 : (i0R + 1);
        const float tapR = bufR[i0R] + (bufR[i1R] - bufR[i0R]) * (pR - static_cast<float>(i0R));

        // ZDF SVF LPF damping L
        const float v3L = sanitizef(tapL) - ic2L;
        const float v1L = a1 * ic1L + a2 * v3L;
        const float v2L = ic2L + a2 * ic1L + a3 * v3L;
        ic1L = sanitizef(2.0f * v1L - ic1L);
        ic2L = sanitizef(2.0f * v2L - ic2L);
        const float fL = v2L;

        // ZDF SVF LPF damping R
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

        bufL[wp] = 5.0f * std::tanh(sanitizef(iL + fbL) * 0.2f);
        bufR[wp] = 5.0f * std::tanh(sanitizef(iR + fbR) * 0.2f);
        if (++wp >= maxSamples) wp = 0;

        outL[i] = iL + (fL - iL) * sMix;
        outR[i] = iR + (fR - iR) * sMix;
    }

    st[0] = static_cast<float>(wp);
    st[1] = ic1L;
    st[2] = ic2L;
    st[3] = ic1R;
    st[4] = ic2R;

    env->ReleaseFloatArrayElements(inLArr, inL, JNI_ABORT);
    env->ReleaseFloatArrayElements(inRArr, inR, JNI_ABORT);
    if (timeCv) env->ReleaseFloatArrayElements(timeCvArr, timeCv, JNI_ABORT);
    if (fbCv) env->ReleaseFloatArrayElements(fbCvArr, fbCv, JNI_ABORT);
    env->ReleaseFloatArrayElements(outLArr, outL, 0);
    env->ReleaseFloatArrayElements(outRArr, outR, 0);
    env->ReleaseFloatArrayElements(bufLArr, bufL, 0);
    env->ReleaseFloatArrayElements(bufRArr, bufR, 0);
    env->ReleaseFloatArrayElements(stateArr, st, 0);
}

JNIEXPORT void JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeShimmerFdnBlock(
    JNIEnv* env, jobject /*thiz*/,
    jfloatArray inLArr, jfloatArray inRArr,
    jfloatArray shimCvArr, jboolean hasShimCv,
    jfloatArray outLArr, jfloatArray outRArr,
    jfloatArray lineBufArr, jintArray writeIdxArr,
    jfloatArray svfStateArr, jfloatArray shimmerBufArr,
    jfloatArray scalarStateArr,
    jfloat decay, jfloat baseShim, jfloat modAmt, jfloat dampHz, jfloat mix,
    jfloat sampleRate, jint count
) {
    if (!env || !inLArr || !inRArr || !outLArr || !outRArr ||
        !lineBufArr || !writeIdxArr || !svfStateArr || !shimmerBufArr || !scalarStateArr || count <= 0) {
        return;
    }

    static constexpr int kLineLens[4] = {1789, 2347, 3109, 3917};
    static constexpr int kLineOffs[4] = {0, 1789, 4136, 7245};
    static constexpr int kTotalLines  = 7245 + 3917;
    const int shimSize = env->GetArrayLength(shimmerBufArr);

    if (env->GetArrayLength(lineBufArr) < kTotalLines ||
        env->GetArrayLength(writeIdxArr) < 4 ||
        env->GetArrayLength(svfStateArr) < 8 ||
        env->GetArrayLength(scalarStateArr) < 3 ||
        shimSize < 64) {
        return;
    }

    jint safeCount = std::min<jint>(
        count,
        std::min({
            env->GetArrayLength(inLArr),
            env->GetArrayLength(inRArr),
            env->GetArrayLength(outLArr),
            env->GetArrayLength(outRArr)
        })
    );
    const bool useShimCv = (hasShimCv == JNI_TRUE) && (shimCvArr != nullptr);
    if (useShimCv) safeCount = std::min<jint>(safeCount, env->GetArrayLength(shimCvArr));
    if (safeCount <= 0) return;

    jfloat* inL = env->GetFloatArrayElements(inLArr, nullptr);
    jfloat* inR = env->GetFloatArrayElements(inRArr, nullptr);
    jfloat* shimCv = useShimCv ? env->GetFloatArrayElements(shimCvArr, nullptr) : nullptr;
    jfloat* outL = env->GetFloatArrayElements(outLArr, nullptr);
    jfloat* outR = env->GetFloatArrayElements(outRArr, nullptr);
    jfloat* lineBuf = env->GetFloatArrayElements(lineBufArr, nullptr);
    jint* writeIdx = env->GetIntArrayElements(writeIdxArr, nullptr);
    jfloat* svfSt = env->GetFloatArrayElements(svfStateArr, nullptr);
    jfloat* shimBuf = env->GetFloatArrayElements(shimmerBufArr, nullptr);
    jfloat* scalars = env->GetFloatArrayElements(scalarStateArr, nullptr);

    if (!inL || !inR || !outL || !outR || !lineBuf || !writeIdx || !svfSt || !shimBuf || !scalars) {
        if (inL) env->ReleaseFloatArrayElements(inLArr, inL, JNI_ABORT);
        if (inR) env->ReleaseFloatArrayElements(inRArr, inR, JNI_ABORT);
        if (shimCv) env->ReleaseFloatArrayElements(shimCvArr, shimCv, JNI_ABORT);
        if (outL) env->ReleaseFloatArrayElements(outLArr, outL, JNI_ABORT);
        if (outR) env->ReleaseFloatArrayElements(outRArr, outR, JNI_ABORT);
        if (lineBuf) env->ReleaseFloatArrayElements(lineBufArr, lineBuf, JNI_ABORT);
        if (writeIdx) env->ReleaseIntArrayElements(writeIdxArr, writeIdx, JNI_ABORT);
        if (svfSt) env->ReleaseFloatArrayElements(svfStateArr, svfSt, JNI_ABORT);
        if (shimBuf) env->ReleaseFloatArrayElements(shimmerBufArr, shimBuf, JNI_ABORT);
        if (scalars) env->ReleaseFloatArrayElements(scalarStateArr, scalars, JNI_ABORT);
        return;
    }

    static constexpr float kTwoPi = 6.283185307179586f;
    const float sr = sanitizeParam(sampleRate, 8000.0f, 192000.0f, 48000.0f);
    const float sDecay = sanitizeParam(decay, 0.15f, 0.985f, 0.85f);
    const float sBaseShim = sanitizeParam(baseShim, 0.0f, 0.85f, 0.3f);
    const float sModAmt = sanitizeParam(modAmt, 0.0f, 2.0f, 0.5f);
    const float sDampHz = sanitizeParam(dampHz, 80.0f, sr * 0.44f, 4500.0f);
    const float sMix = sanitizeParam(mix, 0.0f, 1.0f, 0.35f);

    const float g = std::tan(3.14159265359f * sDampHz / sr);
    const float k = 2.0f - 1.92f * 0.1f;
    const float a1 = 1.0f / (1.0f + g * (g + k));
    const float a2 = g * a1;
    const float a3 = g * a2;

    int shimWrite = static_cast<int>(scalars[0]);
    if (shimWrite < 0 || shimWrite >= shimSize) shimWrite = 0;
    float shimReadA = scalars[1];
    if (!std::isfinite(shimReadA) || shimReadA < 0.0f || shimReadA >= static_cast<float>(shimSize)) shimReadA = 0.0f;
    float modPhase = scalars[2];
    if (!std::isfinite(modPhase) || modPhase < 0.0f || modPhase >= 1.0f) modPhase = 0.0f;

    const float modInc = 0.65f / sr;
    const float fShimSize = static_cast<float>(shimSize);
    const float halfShimSize = fShimSize * 0.5f;
    const float invShimSize = 1.0f / fShimSize;

    for (int i = 0; i < safeCount; ++i) {
        modPhase += modInc;
        if (modPhase >= 1.0f) modPhase -= 1.0f;
        const float lfo = std::sin(modPhase * kTwoPi) * 18.0f * sModAmt;

        const float iL = sanitizef(inL[i]);
        const float iR = sanitizef(inR[i]);

        float t[4];
        for (int idx = 0; idx < 4; ++idx) {
            const int len = kLineLens[idx];
            const float fLen = static_cast<float>(len);
            float* line = lineBuf + kLineOffs[idx];
            const float sign = (idx % 2 == 0) ? 1.0f : -1.0f;
            float readPos = static_cast<float>(writeIdx[idx]) + 24.0f + lfo * sign;
            while (readPos < 0.0f) readPos += fLen;
            while (readPos >= fLen) readPos -= fLen;
            const int i0 = static_cast<int>(readPos);
            const int i1 = (i0 + 1 >= len) ? 0 : (i0 + 1);
            const float raw = line[i0] + (line[i1] - line[i0]) * (readPos - static_cast<float>(i0));

            const float ic1 = svfSt[idx * 2];
            const float ic2 = svfSt[idx * 2 + 1];
            const float v3 = sanitizef(raw) - ic2;
            const float v1 = a1 * ic1 + a2 * v3;
            const float v2 = ic2 + a2 * ic1 + a3 * v3;
            svfSt[idx * 2] = sanitizef(2.0f * v1 - ic1);
            svfSt[idx * 2 + 1] = sanitizef(2.0f * v2 - ic2);
            t[idx] = v2;
        }

        const float tankMix = (t[0] + t[1] + t[2] + t[3]) * 0.25f;
        shimBuf[shimWrite] = tankMix;
        if (++shimWrite >= shimSize) shimWrite = 0;
        shimReadA += 2.0f;
        if (shimReadA >= fShimSize) shimReadA -= fShimSize;
        float shimReadB = shimReadA + halfShimSize;
        if (shimReadB >= fShimSize) shimReadB -= fShimSize;
        const float phase01 = shimReadA * invShimSize;
        const float wA = 0.5f * (1.0f - std::sin((phase01 + 0.25f) * kTwoPi));
        const float shimSample = shimBuf[static_cast<int>(shimReadA)] * wA + shimBuf[static_cast<int>(shimReadB)] * (1.0f - wA);
        const float effShim = std::clamp(sBaseShim + (shimCv ? shimCv[i] * 0.15f : 0.0f), 0.0f, 0.85f);

        const float fb0 = (t[0] + t[1] + t[2] + t[3]) * 0.5f * sDecay;
        const float fb1 = (t[0] - t[1] + t[2] - t[3]) * 0.5f * sDecay;
        const float fb2 = (t[0] + t[1] - t[2] - t[3]) * 0.5f * sDecay;
        const float fb3 = (t[0] - t[1] - t[2] + t[3]) * 0.5f * sDecay;

        const float shimInj = shimSample * effShim * 0.45f;
        lineBuf[kLineOffs[0] + writeIdx[0]] = 5.0f * std::tanh(sanitizef(iL * 0.4f + fb0 + shimInj) * 0.2f);
        lineBuf[kLineOffs[1] + writeIdx[1]] = 5.0f * std::tanh(sanitizef(iR * 0.4f + fb1 + shimInj) * 0.2f);
        lineBuf[kLineOffs[2] + writeIdx[2]] = 5.0f * std::tanh(sanitizef(iL * 0.4f + fb2 - shimInj) * 0.2f);
        lineBuf[kLineOffs[3] + writeIdx[3]] = 5.0f * std::tanh(sanitizef(iR * 0.4f + fb3 - shimInj) * 0.2f);
        for (int idx = 0; idx < 4; ++idx) {
            if (++writeIdx[idx] >= kLineLens[idx]) writeIdx[idx] = 0;
        }

        const float wetL = 5.0f * std::tanh(sanitizef((t[0] + t[2]) * 0.7f) * 0.2f);
        const float wetR = 5.0f * std::tanh(sanitizef((t[1] + t[3]) * 0.7f) * 0.2f);
        outL[i] = iL + (wetL - iL) * sMix;
        outR[i] = iR + (wetR - iR) * sMix;
    }

    scalars[0] = static_cast<float>(shimWrite);
    scalars[1] = shimReadA;
    scalars[2] = modPhase;

    env->ReleaseFloatArrayElements(inLArr, inL, JNI_ABORT);
    env->ReleaseFloatArrayElements(inRArr, inR, JNI_ABORT);
    if (shimCv) env->ReleaseFloatArrayElements(shimCvArr, shimCv, JNI_ABORT);
    env->ReleaseFloatArrayElements(outLArr, outL, 0);
    env->ReleaseFloatArrayElements(outRArr, outR, 0);
    env->ReleaseFloatArrayElements(lineBufArr, lineBuf, 0);
    env->ReleaseIntArrayElements(writeIdxArr, writeIdx, 0);
    env->ReleaseFloatArrayElements(svfStateArr, svfSt, 0);
    env->ReleaseFloatArrayElements(shimmerBufArr, shimBuf, 0);
    env->ReleaseFloatArrayElements(scalarStateArr, scalars, 0);
}

} // extern "C"
