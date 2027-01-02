#include <jni.h>
#include <oboe/Oboe.h>
#include <android/log.h>
#include <algorithm>
#include <atomic>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <memory>
#include <mutex>
#include <string>
#include <vector>
#include "cowrack/SpscRingBuffer.h"
#include "cowrack/PatchJson.h"
#include "cowrack/RackGraph.h"

#define LOG_TAG "CowRackOboe"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

inline float clampSample(float v) {
    if (!std::isfinite(v)) return 0.0f;
    return std::clamp(v, -1.0f, 1.0f);
}

class CowRackOboeEngine : public oboe::AudioStreamDataCallback, public oboe::AudioStreamErrorCallback {
public:
    bool start(int32_t sampleRate) {
        std::lock_guard<std::mutex> lock(mutex_);
        active_.store(false, std::memory_order_release);
        stopLocked();
        sampleRate_ = std::clamp(sampleRate, 8000, 192000);
        ring_.reset();
        callbackCount_.store(0, std::memory_order_relaxed);
        const bool started = openAndStartStreamLocked();
        if (started) {
            active_.store(true, std::memory_order_release);
        }
        return started;
    }

    void stop() {
        active_.store(false, std::memory_order_release);
        std::lock_guard<std::mutex> lock(mutex_);
        stopLocked();
    }

    int32_t writeStereoBlock(const float* left, const float* right, int32_t frames) {
        if (!left || !right || frames <= 0) return 0;
        return static_cast<int32_t>(ring_.pushStereo(left, right, static_cast<size_t>(frames)));
    }

    int32_t availableWriteFrames() const {
        return static_cast<int32_t>(ring_.availableWrite());
    }

    uint64_t callbackCount() const {
        return callbackCount_.load(std::memory_order_relaxed);
    }

    std::string backendInfo() const {
        std::lock_guard<std::mutex> lock(mutex_);
        return cachedBackendInfo_;
    }

    float latencyMs() const {
        return latencyMs_.load(std::memory_order_relaxed);
    }

    int32_t xRunCount() const {
        std::lock_guard<std::mutex> lock(mutex_);
        if (!stream_) return 0;
        auto res = stream_->getXRunCount();
        return res ? res.value() : 0;
    }

    int32_t framesPerBurst() const {
        std::lock_guard<std::mutex> lock(mutex_);
        if (!stream_) return 0;
        return stream_->getFramesPerBurst();
    }

    int32_t underrunCount() const {
        const uint64_t n = ring_.underrunEvents();
        return n > 0x7fffffffULL ? 0x7fffffff : static_cast<int32_t>(n);
    }

    oboe::DataCallbackResult onAudioReady(
        oboe::AudioStream* audioStream,
        void* audioData,
        int32_t numFrames
    ) override {
        if (!audioStream || !audioData || numFrames <= 0) {
            return oboe::DataCallbackResult::Continue;
        }
        callbackCount_.fetch_add(1, std::memory_order_relaxed);

        const auto fmt = audioStream->getFormat();
        const int32_t ch = audioStream->getChannelCount();
        constexpr int32_t kChunk = 256;

        if (fmt == oboe::AudioFormat::Float && ch == 2) {
            auto* out = static_cast<float*>(audioData);
            if (directCoreMode_.load(std::memory_order_acquire)) {
                renderDirectInterleaved(out, numFrames);
            } else {
                ring_.popInterleaved(out, static_cast<size_t>(numFrames));
            }
            const int32_t total = numFrames * 2;
            for (int32_t i = 0; i < total; ++i) {
                out[i] = clampSample(out[i]);
            }
            return oboe::DataCallbackResult::Continue;
        }

        if (fmt == oboe::AudioFormat::I16 && ch == 2) {
            auto* out = static_cast<int16_t*>(audioData);
            float tmp[kChunk * 2];
            int32_t offset = 0;
            while (offset < numFrames) {
                const int32_t n = std::min(kChunk, numFrames - offset);
                if (directCoreMode_.load(std::memory_order_acquire)) {
                    renderDirectInterleaved(tmp, n);
                } else {
                    ring_.popInterleaved(tmp, static_cast<size_t>(n));
                }
                int16_t* dst = out + offset * 2;
                const int32_t samples = n * 2;
                for (int32_t i = 0; i < samples; ++i) {
                    dst[i] = static_cast<int16_t>(std::lrintf(clampSample(tmp[i]) * 32767.0f));
                }
                offset += n;
            }
            return oboe::DataCallbackResult::Continue;
        }

        if (fmt == oboe::AudioFormat::Float && ch >= 1) {
            auto* out = static_cast<float*>(audioData);
            float tmp[kChunk * 2];
            int32_t offset = 0;
            while (offset < numFrames) {
                const int32_t n = std::min(kChunk, numFrames - offset);
                ring_.popInterleaved(tmp, static_cast<size_t>(n));
                for (int32_t f = 0; f < n; ++f) {
                    const float l = clampSample(tmp[f * 2]);
                    const float r = clampSample(tmp[f * 2 + 1]);
                    float* dst = out + (offset + f) * ch;
                    if (ch == 1) {
                        dst[0] = 0.5f * (l + r);
                    } else {
                        dst[0] = l;
                        dst[1] = r;
                        for (int32_t c = 2; c < ch; ++c) dst[c] = 0.0f;
                    }
                }
                offset += n;
            }
            return oboe::DataCallbackResult::Continue;
        }

        if (fmt == oboe::AudioFormat::I16 && ch >= 1) {
            auto* out = static_cast<int16_t*>(audioData);
            float tmp[kChunk * 2];
            int32_t offset = 0;
            while (offset < numFrames) {
                const int32_t n = std::min(kChunk, numFrames - offset);
                ring_.popInterleaved(tmp, static_cast<size_t>(n));
                for (int32_t f = 0; f < n; ++f) {
                    const float l = clampSample(tmp[f * 2]);
                    const float r = clampSample(tmp[f * 2 + 1]);
                    int16_t* dst = out + (offset + f) * ch;
                    if (ch == 1) {
                        dst[0] = static_cast<int16_t>(std::lrintf(0.5f * (l + r) * 32767.0f));
                    } else {
                        dst[0] = static_cast<int16_t>(std::lrintf(l * 32767.0f));
                        dst[1] = static_cast<int16_t>(std::lrintf(r * 32767.0f));
                        for (int32_t c = 2; c < ch; ++c) dst[c] = 0;
                    }
                }
                offset += n;
            }
            return oboe::DataCallbackResult::Continue;
        }

        const int32_t safeCh = std::max(ch, 1);
        const int32_t bps = std::max(audioStream->getBytesPerSample(), 2);
        std::memset(audioData, 0, static_cast<size_t>(numFrames) * static_cast<size_t>(safeCh) * static_cast<size_t>(bps));
        return oboe::DataCallbackResult::Stop;
    }

    void onErrorAfterClose(oboe::AudioStream* /*audioStream*/, oboe::Result error) override {
        LOGE("Oboe stream error %s", oboe::convertToText(error));
        if (error == oboe::Result::ErrorDisconnected && active_.load(std::memory_order_acquire)) {
            std::lock_guard<std::mutex> lock(mutex_);
            if (!active_.load(std::memory_order_acquire)) {
                return;
            }
            stream_.reset();
            if (!openAndStartStreamLocked()) {
                active_.store(false, std::memory_order_release);
            }
        }
    }

private:
    bool tryOpenAndStartTier(oboe::PerformanceMode perf, oboe::SharingMode sharing) {
        oboe::AudioStreamBuilder builder;
        builder.setDirection(oboe::Direction::Output)
            ->setPerformanceMode(perf)
            ->setSharingMode(sharing)
            ->setFormat(oboe::AudioFormat::Float)
            ->setFormatConversionAllowed(true)
            ->setChannelCount(oboe::ChannelCount::Stereo)
            ->setChannelConversionAllowed(true)
            ->setSampleRate(sampleRate_)
            ->setSampleRateConversionQuality(oboe::SampleRateConversionQuality::Medium)
            ->setUsage(oboe::Usage::Media)
            ->setContentType(oboe::ContentType::Music)
            ->setDataCallback(this)
            ->setErrorCallback(this);

        oboe::Result result = builder.openStream(stream_);
        if (result != oboe::Result::OK || !stream_) {
            LOGE("Failed to open Oboe stream (perf=%d sharing=%d): %s",
                 static_cast<int>(perf), static_cast<int>(sharing), oboe::convertToText(result));
            stream_.reset();
            return false;
        }

        const auto fmt = stream_->getFormat();
        const int32_t ch = stream_->getChannelCount();
        if ((fmt != oboe::AudioFormat::Float && fmt != oboe::AudioFormat::I16) || ch <= 0) {
            LOGE("Unsupported Oboe stream config: fmt=%d ch=%d", static_cast<int>(fmt), ch);
            stream_->close();
            stream_.reset();
            return false;
        }

        const int32_t burst = stream_->getFramesPerBurst();
        if (burst > 0) {
            // Shared paths (Bluetooth A2DP, speaker mixer) have large bursts
            // and jittery scheduling; give them a deeper stream buffer.
            // Exclusive low-latency paths keep the tight 2-burst buffer.
            const bool shared = stream_->getSharingMode() == oboe::SharingMode::Shared;
            const int32_t multiplier = (shared || burst >= 512) ? 4 : 2;
            int32_t targetBuf = burst * multiplier;
            const int32_t cap = stream_->getBufferCapacityInFrames();
            if (cap > 0) {
                targetBuf = std::min(targetBuf, cap);
            }
            stream_->setBufferSizeInFrames(targetBuf);
        }

        result = stream_->requestStart();
        if (result != oboe::Result::OK) {
            LOGE("Failed to start Oboe stream: %s", oboe::convertToText(result));
            stream_->close();
            stream_.reset();
            return false;
        }

        double latMs = 0.0;
        auto latRes = stream_->calculateLatencyMillis();
        if (latRes) {
            latMs = latRes.value();
        } else if (burst > 0 && sampleRate_ > 0) {
            latMs = (static_cast<double>(burst * 2) * 1000.0) / sampleRate_;
        } else {
            latMs = 8.0;
        }
        const float safeLat = std::isfinite(latMs) ? std::clamp(static_cast<float>(latMs), 1.0f, 200.0f) : 8.0f;
        latencyMs_.store(safeLat, std::memory_order_relaxed);

        const char* api = (stream_->getAudioApi() == oboe::AudioApi::AAudio) ? "AAudio" : "OpenSL";
        const char* excl = (stream_->getSharingMode() == oboe::SharingMode::Exclusive) ? " Excl" : "";
        char buf[64];
        std::snprintf(buf, sizeof(buf), "%s%s %.1fms", api, excl, safeLat);
        cachedBackendInfo_ = std::string(buf);

        LOGI("Started Oboe stream: api=%d sharing=%d fmt=%d ch=%d burst=%d buf=%d latency=%.2fms",
             static_cast<int>(stream_->getAudioApi()),
             static_cast<int>(stream_->getSharingMode()),
             static_cast<int>(fmt),
             ch,
             burst,
             stream_->getBufferSizeInFrames(),
             safeLat);
        return true;
    }

    bool openAndStartStreamLocked() {
        if (tryOpenAndStartTier(oboe::PerformanceMode::LowLatency, oboe::SharingMode::Exclusive)) {
            return true;
        }
        if (tryOpenAndStartTier(oboe::PerformanceMode::LowLatency, oboe::SharingMode::Shared)) {
            return true;
        }
        if (tryOpenAndStartTier(oboe::PerformanceMode::None, oboe::SharingMode::Shared)) {
            return true;
        }
        cachedBackendInfo_ = "AudioTrack 48kHz";
        return false;
    }

    void stopLocked() {
        if (stream_) {
            stream_->requestStop();
            stream_->close();
            stream_.reset();
        }
        cachedBackendInfo_ = "AudioTrack 48kHz";
    }

public:
    void setDirectCoreMode(bool enabled) {
        directCoreMode_.store(enabled, std::memory_order_release);
    }

    bool loadDirectPatchJson(const char* jsonUtf8) {
        if (!jsonUtf8) return false;
        while (directSpin_.test_and_set(std::memory_order_acquire)) {}
        const auto res = cowrack::loadPatchFromJson(jsonUtf8, directGraph_);
        if (res.ok) {
            directBpm_.store(res.bpm, std::memory_order_relaxed);
        }
        directSpin_.clear(std::memory_order_release);
        return res.ok;
    }

    void setDirectParam(int32_t modIdx, int32_t paramIdx, float val) {
        while (directSpin_.test_and_set(std::memory_order_acquire)) {}
        directGraph_.setModuleParam(modIdx, paramIdx, val);
        directSpin_.clear(std::memory_order_release);
    }

    void directNoteOn(int32_t note, float vel) {
        while (directSpin_.test_and_set(std::memory_order_acquire)) {}
        directGraph_.noteOn(note, vel);
        directSpin_.clear(std::memory_order_release);
    }

    void directNoteOff(int32_t note) {
        while (directSpin_.test_and_set(std::memory_order_acquire)) {}
        directGraph_.noteOff(note);
        directSpin_.clear(std::memory_order_release);
    }

    void setDirectTransport(float bpm, bool playing) {
        directBpm_.store(bpm, std::memory_order_relaxed);
        directPlaying_.store(playing, std::memory_order_relaxed);
    }

    void captureDirectScene(int32_t slot) {
        while (directSpin_.test_and_set(std::memory_order_acquire)) {}
        directGraph_.captureScene(slot);
        directSpin_.clear(std::memory_order_release);
    }

    void applyDirectSceneMorph(int32_t slotA, int32_t slotB, float t) {
        while (directSpin_.test_and_set(std::memory_order_acquire)) {}
        directGraph_.applySceneMorph(slotA, slotB, t);
        directSpin_.clear(std::memory_order_release);
    }

private:
    void renderDirectInterleaved(float* outInterleaved, int32_t numFrames) {
        if (!outInterleaved || numFrames <= 0) return;
        // Non-blocking try-lock: never stall Oboe RT audio callback during patch loads.
        if (directSpin_.test_and_set(std::memory_order_acquire)) {
            std::memset(outInterleaved, 0, static_cast<size_t>(numFrames) * 2 * sizeof(float));
            return;
        }
        const float sr = static_cast<float>(sampleRate_);
        const float bpm = directBpm_.load(std::memory_order_relaxed);
        const bool playing = directPlaying_.load(std::memory_order_relaxed);
        int32_t offset = 0;
        while (offset < numFrames) {
            const int32_t chunk = std::min<int32_t>(numFrames - offset, cowrack::kMaxBlockSize);
            directGraph_.renderBlock(directScratchL_.data(), directScratchR_.data(), chunk, sr, bpm, playing);
            for (int32_t i = 0; i < chunk; ++i) {
                outInterleaved[(offset + i) * 2] = directScratchL_[static_cast<size_t>(i)] * 0.2f;
                outInterleaved[(offset + i) * 2 + 1] = directScratchR_[static_cast<size_t>(i)] * 0.2f;
            }
            offset += chunk;
        }
        directSpin_.clear(std::memory_order_release);
    }

    mutable std::mutex mutex_;
    std::shared_ptr<oboe::AudioStream> stream_;
    cowrack::SpscStereoRingBuffer<16384> ring_;
    int32_t sampleRate_ = 48000;
    std::atomic<bool> active_{false};
    std::atomic<uint64_t> callbackCount_{0};
    std::atomic<float> latencyMs_{8.0f};
    std::string cachedBackendInfo_{"AudioTrack 48kHz"};

    // Direct C++20 cowrack-core rendering state (zero Kotlin/ART GC on Oboe RT thread).
    std::atomic<bool> directCoreMode_{false};
    std::atomic<bool> directPlaying_{true};
    std::atomic<float> directBpm_{120.0f};
    std::atomic_flag directSpin_ = ATOMIC_FLAG_INIT;
    cowrack::RackGraph directGraph_;
    std::array<float, cowrack::kMaxBlockSize> directScratchL_{};
    std::array<float, cowrack::kMaxBlockSize> directScratchR_{};
};

CowRackOboeEngine gEngine;

} // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeStartOboe(JNIEnv* /*env*/, jobject /*thiz*/, jint sampleRate) {
    return gEngine.start(sampleRate) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeStopOboe(JNIEnv* /*env*/, jobject /*thiz*/) {
    gEngine.stop();
}

JNIEXPORT jint JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeWriteStereoBlock(
    JNIEnv* env, jobject /*thiz*/, jfloatArray leftArr, jfloatArray rightArr, jint frames
) {
    if (!env || !leftArr || !rightArr || frames <= 0) return 0;
    const jsize lenL = env->GetArrayLength(leftArr);
    const jsize lenR = env->GetArrayLength(rightArr);
    const jint safeFrames = std::min<jint>(frames, std::min(lenL, lenR));
    if (safeFrames <= 0) return 0;

    jfloat* left = env->GetFloatArrayElements(leftArr, nullptr);
    jfloat* right = env->GetFloatArrayElements(rightArr, nullptr);
    int32_t written = 0;
    if (left && right) {
        written = gEngine.writeStereoBlock(left, right, safeFrames);
    }
    if (left) env->ReleaseFloatArrayElements(leftArr, left, JNI_ABORT);
    if (right) env->ReleaseFloatArrayElements(rightArr, right, JNI_ABORT);
    return written;
}

JNIEXPORT jint JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeAvailableWriteFrames(JNIEnv* /*env*/, jobject /*thiz*/) {
    return gEngine.availableWriteFrames();
}

JNIEXPORT jlong JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeGetCallbackCount(JNIEnv* /*env*/, jobject /*thiz*/) {
    return static_cast<jlong>(gEngine.callbackCount());
}

JNIEXPORT jstring JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeGetBackendInfo(JNIEnv* env, jobject /*thiz*/) {
    if (!env) return nullptr;
    std::string info = gEngine.backendInfo();
    return env->NewStringUTF(info.c_str());
}

JNIEXPORT jfloat JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeGetLatencyMs(JNIEnv* /*env*/, jobject /*thiz*/) {
    return gEngine.latencyMs();
}

JNIEXPORT jint JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeGetXRunCount(JNIEnv* /*env*/, jobject /*thiz*/) {
    return gEngine.xRunCount();
}

JNIEXPORT jint JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeGetFramesPerBurst(JNIEnv* /*env*/, jobject /*thiz*/) {
    return gEngine.framesPerBurst();
}

JNIEXPORT jint JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeGetUnderrunCount(JNIEnv* /*env*/, jobject /*thiz*/) {
    return gEngine.underrunCount();
}

JNIEXPORT void JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeCoreSetDirectMode(JNIEnv* /*env*/, jobject /*thiz*/, jboolean enabled) {
    gEngine.setDirectCoreMode(enabled == JNI_TRUE);
}

JNIEXPORT jboolean JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeCoreLoadPatchJson(JNIEnv* env, jobject /*thiz*/, jstring jsonStr) {
    if (!env || !jsonStr) return JNI_FALSE;
    const char* utf = env->GetStringUTFChars(jsonStr, nullptr);
    const bool ok = utf ? gEngine.loadDirectPatchJson(utf) : false;
    if (utf) env->ReleaseStringUTFChars(jsonStr, utf);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeCoreSetParam(
    JNIEnv* /*env*/, jobject /*thiz*/, jint modIdx, jint paramIdx, jfloat val
) {
    gEngine.setDirectParam(modIdx, paramIdx, val);
}

JNIEXPORT void JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeCoreNoteOn(JNIEnv* /*env*/, jobject /*thiz*/, jint note, jfloat vel) {
    gEngine.directNoteOn(note, vel);
}

JNIEXPORT void JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeCoreNoteOff(JNIEnv* /*env*/, jobject /*thiz*/, jint note) {
    gEngine.directNoteOff(note);
}

JNIEXPORT void JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeCoreSetTransport(
    JNIEnv* /*env*/, jobject /*thiz*/, jfloat bpm, jboolean playing
) {
    gEngine.setDirectTransport(bpm, playing == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeCoreCaptureScene(JNIEnv* /*env*/, jobject /*thiz*/, jint slot) {
    gEngine.captureDirectScene(slot);
}

JNIEXPORT void JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeCoreApplySceneMorph(
    JNIEnv* /*env*/, jobject /*thiz*/, jint slotA, jint slotB, jfloat t
) {
    gEngine.applyDirectSceneMorph(slotA, slotB, t);
}

} // extern "C"
