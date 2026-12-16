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

inline float polyBlep(float t, float dt) {
    if (dt <= 0.0f) return 0.0f;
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
    jfloat* dst = env->GetFloatArrayElements(dstArr, nullptr);
    jfloat* src = env->GetFloatArrayElements(srcArr, nullptr);

    int i = 0;
#if defined(__ARM_NEON) || defined(__ARM_NEON__)
    float32x4_t vGain = vdupq_n_f32(gain);
    for (; i + 4 <= count; i += 4) {
        float32x4_t vd = vld1q_f32(dst + i);
        float32x4_t vs = vld1q_f32(src + i);
        vd = vmlaq_f32(vd, vs, vGain);
        vst1q_f32(dst + i, vd);
    }
#endif
    for (; i < count; ++i) {
        dst[i] += src[i] * gain;
    }

    env->ReleaseFloatArrayElements(srcArr, src, JNI_ABORT);
    env->ReleaseFloatArrayElements(dstArr, dst, 0);
}

JNIEXPORT void JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeSoftClip5VBlock(
    JNIEnv* env, jobject /*thiz*/, jfloatArray bufArr, jint count
) {
    jfloat* buf = env->GetFloatArrayElements(bufArr, nullptr);
    for (int i = 0; i < count; ++i) {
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
    jfloat* in = env->GetFloatArrayElements(inArr, nullptr);
    jfloat* cut = hasCut ? env->GetFloatArrayElements(cutArr, nullptr) : nullptr;
    jfloat* resCv = hasRes ? env->GetFloatArrayElements(resArr, nullptr) : nullptr;
    jfloat* lpOut = env->GetFloatArrayElements(lpOutArr, nullptr);
    jfloat* bpOut = env->GetFloatArrayElements(bpOutArr, nullptr);
    jfloat* hpOut = env->GetFloatArrayElements(hpOutArr, nullptr);
    jfloat* notchOut = env->GetFloatArrayElements(notchOutArr, nullptr);
    jfloat* state = env->GetFloatArrayElements(stateArr, nullptr);

    float ic1eq = state[0];
    float ic2eq = state[1];
    constexpr float kPi = 3.14159265358979f;
    const float maxFc = sampleRate * 0.44f;

    for (int i = 0; i < count; ++i) {
        const float cvMod = hasCut ? std::clamp(cut[i] * cvAmt, -5.0f, 5.0f) : 0.0f;
        const float fc = std::clamp(cutoff * std::exp2(cvMod), 20.0f, maxFc);
        const float rq = std::clamp(res + (hasRes ? resCv[i] * 0.1667f : 0.0f), 0.0f, 0.975f);

        const float g = std::tan(kPi * fc / sampleRate);
        const float k = 2.0f - 2.0f * rq;
        const float a1 = 1.0f / (1.0f + g * (g + k));
        const float a2 = g * a1;
        const float a3 = g * a2;

        const float v0 = std::tanh((sanitizef(in[i]) * 0.2f) * drive) * 5.0f;
        const float v3 = v0 - ic2eq;
        const float v1 = a1 * ic1eq + a2 * v3;
        const float v2 = ic2eq + a2 * ic1eq + a3 * v3;

        ic1eq = sanitizef(2.0f * v1 - ic1eq);
        ic2eq = sanitizef(2.0f * v2 - ic2eq);

        lpOut[i] = v2;
        bpOut[i] = v1;
        hpOut[i] = v0 - k * v1 - v2;
        notchOut[i] = v0 - k * v1;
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
    jfloat* outL = env->GetFloatArrayElements(outLArr, nullptr);
    jfloat* outR = env->GetFloatArrayElements(outRArr, nullptr);
    jfloat* pitch = hasPitch ? env->GetFloatArrayElements(pitchArr, nullptr) : nullptr;
    jfloat* envBuf = envArr ? env->GetFloatArrayElements(envArr, nullptr) : nullptr;
    jfloat* phases = env->GetFloatArrayElements(phasesArr, nullptr);
    jfloat* detuneTable = env->GetFloatArrayElements(detuneArr, nullptr);

    const int wCount = std::clamp(waves, 1, 9);
    const float norm = 1.0f / std::sqrt(static_cast<float>(wCount));

    for (int i = 0; i < count; ++i) {
        const float envVal = envBuf ? envBuf[i] : 1.0f;
        if (envVal <= 1e-4f) {
            outL[i] = 0.0f;
            outR[i] = 0.0f;
            continue;
        }
        const float cv = hasPitch ? std::clamp(pitch[i], -6.0f, 6.0f) : -1.0f;
        const float baseFreq = std::clamp(261.62558f * std::exp2(cv), 15.0f, 16000.0f);

        float sumL = 0.0f;
        float sumR = 0.0f;
        for (int w = 0; w < wCount; ++w) {
            const float f = std::clamp(baseFreq * (1.0f + detuneTable[w] * detune * 0.65f), 12.0f, 19000.0f);
            const float dt = f / sampleRate;
            float ph = phases[w] + dt;
            if (ph >= 1.0f) ph -= 1.0f;
            phases[w] = ph;

            const float saw = (2.0f * ph - 1.0f) - polyBlep(ph, dt);
            const float pan = (w == 0) ? 0.5f : ((w % 2 == 1) ? 0.22f : 0.78f);
            sumL += saw * (1.0f - pan) * 1.4f;
            sumR += saw * pan * 1.4f;
        }
        const float scale = norm * envVal * gain * 3.8f;
        outL[i] = 5.0f * std::tanh((sumL * scale) * 0.2f);
        outR[i] = 5.0f * std::tanh((sumR * scale) * 0.2f);
    }

    env->ReleaseFloatArrayElements(outLArr, outL, 0);
    env->ReleaseFloatArrayElements(outRArr, outR, 0);
    if (pitch) env->ReleaseFloatArrayElements(pitchArr, pitch, JNI_ABORT);
    if (envBuf) env->ReleaseFloatArrayElements(envArr, envBuf, JNI_ABORT);
    env->ReleaseFloatArrayElements(phasesArr, phases, 0);
    env->ReleaseFloatArrayElements(detuneArr, detuneTable, JNI_ABORT);
}

} // extern "C"
