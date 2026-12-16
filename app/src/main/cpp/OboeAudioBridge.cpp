#include <jni.h>
#include <oboe/Oboe.h>
#include <android/log.h>
#include <atomic>
#include <memory>
#include <mutex>
#include <string>
#include <vector>
#include "SpscRingBuffer.h"

#define LOG_TAG "CowRackOboe"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

class CowRackOboeEngine : public oboe::AudioStreamDataCallback, public oboe::AudioStreamErrorCallback {
public:
    bool start(int32_t sampleRate) {
        std::lock_guard<std::mutex> lock(mutex_);
        stopLocked();
        sampleRate_ = sampleRate;
        ring_.reset();
        return openAndStartStreamLocked();
    }

    void stop() {
        std::lock_guard<std::mutex> lock(mutex_);
        stopLocked();
    }

    int32_t writeStereoBlock(const float* left, const float* right, int32_t frames) {
        return static_cast<int32_t>(ring_.pushStereo(left, right, static_cast<size_t>(frames)));
    }

    int32_t availableWriteFrames() const {
        return static_cast<int32_t>(ring_.availableWrite());
    }

    std::string backendInfo() const {
        std::lock_guard<std::mutex> lock(mutex_);
        if (!stream_) return "AudioTrack 48kHz";
        const char* api = (stream_->getAudioApi() == oboe::AudioApi::AAudio) ? "AAudio" : "OpenSL";
        const char* excl = (stream_->getSharingMode() == oboe::SharingMode::Exclusive) ? " Excl" : "";
        char buf[64];
        snprintf(buf, sizeof(buf), "%s%s · %.1fms", api, excl, latencyMs_.load(std::memory_order_relaxed));
        return std::string(buf);
    }

    float latencyMs() const {
        return latencyMs_.load(std::memory_order_relaxed);
    }

    int32_t xRunCount() const {
        if (!stream_) return 0;
        auto res = stream_->getXRunCount();
        return res ? res.value() : 0;
    }

    oboe::DataCallbackResult onAudioReady(
        oboe::AudioStream* /*audioStream*/,
        void* audioData,
        int32_t numFrames
    ) override {
        auto* out = static_cast<float*>(audioData);
        ring_.popInterleaved(out, static_cast<size_t>(numFrames));
        return oboe::DataCallbackResult::Continue;
    }

    void onErrorAfterClose(oboe::AudioStream* /*audioStream*/, oboe::Result error) override {
        LOGE("Oboe stream error %s, attempting restart...", oboe::convertToText(error));
        if (error == oboe::Result::ErrorDisconnected) {
            std::lock_guard<std::mutex> lock(mutex_);
            openAndStartStreamLocked();
        }
    }

private:
    bool openAndStartStreamLocked() {
        oboe::AudioStreamBuilder builder;
        builder.setDirection(oboe::Direction::Output)
            ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
            ->setSharingMode(oboe::SharingMode::Exclusive)
            ->setFormat(oboe::AudioFormat::Float)
            ->setChannelCount(oboe::ChannelCount::Stereo)
            ->setSampleRate(sampleRate_)
            ->setUsage(oboe::Usage::Media)
            ->setContentType(oboe::ContentType::Music)
            ->setDataCallback(this)
            ->setErrorCallback(this);

        oboe::Result result = builder.openStream(stream_);
        if (result != oboe::Result::OK || !stream_) {
            LOGE("Failed to open Oboe stream: %s", oboe::convertToText(result));
            stream_.reset();
            return false;
        }

        const int32_t burst = stream_->getFramesPerBurst();
        if (burst > 0) {
            stream_->setBufferSizeInFrames(burst * 2);
        }

        double latMs = 0.0;
        auto latRes = stream_->calculateLatencyMillis();
        if (latRes) {
            latMs = latRes.value();
        } else if (burst > 0 && sampleRate_ > 0) {
            latMs = (static_cast<double>(burst * 2) * 1000.0) / sampleRate_;
        }
        latencyMs_.store(static_cast<float>(latMs), std::memory_order_relaxed);

        result = stream_->requestStart();
        if (result != oboe::Result::OK) {
            LOGE("Failed to start Oboe stream: %s", oboe::convertToText(result));
            stream_->close();
            stream_.reset();
            return false;
        }

        LOGI("Started Oboe stream: api=%d sharing=%d burst=%d latency=%.2fms",
             static_cast<int>(stream_->getAudioApi()),
             static_cast<int>(stream_->getSharingMode()),
             burst,
             latMs);
        return true;
    }

    void stopLocked() {
        if (stream_) {
            stream_->requestStop();
            stream_->close();
            stream_.reset();
        }
    }

    mutable std::mutex mutex_;
    std::shared_ptr<oboe::AudioStream> stream_;
    cowrack::SpscStereoRingBuffer<16384> ring_;
    int32_t sampleRate_ = 48000;
    std::atomic<float> latencyMs_{8.0f};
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
    if (frames <= 0) return 0;
    jfloat* left = env->GetFloatArrayElements(leftArr, nullptr);
    jfloat* right = env->GetFloatArrayElements(rightArr, nullptr);
    int32_t written = gEngine.writeStereoBlock(left, right, frames);
    env->ReleaseFloatArrayElements(leftArr, left, JNI_ABORT);
    env->ReleaseFloatArrayElements(rightArr, right, JNI_ABORT);
    return written;
}

JNIEXPORT jint JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeAvailableWriteFrames(JNIEnv* /*env*/, jobject /*thiz*/) {
    return gEngine.availableWriteFrames();
}

JNIEXPORT jstring JNICALL
Java_com_cowrack_dsp_NativeAudioBridge_nativeGetBackendInfo(JNIEnv* env, jobject /*thiz*/) {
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

} // extern "C"
