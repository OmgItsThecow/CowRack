#pragma once

#include <jni.h>
#include <string>
#include <vector>
#include <mutex>

/**
 * Dynamically loads jvm.dll at runtime and forwards audio/MIDI calls to
 * com.cowrack.desktop.VstBridge over JNI.
 */
class JvmBridge {
public:
    JvmBridge() = default;
    ~JvmBridge() = default;

    bool ensureInitialized(const std::string& libDir);
    bool isReady() const { return ready_; }
    std::string statusText() const;

    void prepare(int maxSamples);
    void setPlaying(bool playing);
    void setMuted(bool muted);
    void loadPreset(int index);
    void noteOn(int channel, int note, float velocity);
    void noteOff(int channel, int note);
    void controlChange(int channel, int cc, float value);
    void pitchBend(float value);
    void processBlock(float* outL, float* outR, int numSamples);

    int presetCount() const { return presetCount_; }
    std::vector<std::string> presetNames() const { return presetNames_; }

private:
    JNIEnv* getEnvForCurrentThread();
    bool findAndCreateJvm(const std::string& classpath);
    bool cacheMethods(JNIEnv* env);

    JavaVM* vm_ = nullptr;
    jclass bridgeClass_ = nullptr;
    jmethodID mInit_ = nullptr;
    jmethodID mGetPresetCount_ = nullptr;
    jmethodID mGetPresetName_ = nullptr;
    jmethodID mLoadPreset_ = nullptr;
    jmethodID mSetPlaying_ = nullptr;
    jmethodID mSetMuted_ = nullptr;
    jmethodID mNoteOn_ = nullptr;
    jmethodID mNoteOff_ = nullptr;
    jmethodID mControlChange_ = nullptr;
    jmethodID mPitchBend_ = nullptr;
    jmethodID mProcessBlock_ = nullptr;

    jfloatArray outLArray_ = nullptr;
    jfloatArray outRArray_ = nullptr;
    int maxSamples_ = 0;

    bool ready_ = false;
    std::string status_ = "JVM not initialized";
    mutable std::mutex mutex_;

    int presetCount_ = 0;
    std::vector<std::string> presetNames_;
};
