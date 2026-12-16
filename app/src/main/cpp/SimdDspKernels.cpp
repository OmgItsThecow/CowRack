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

} // extern "C"
