#include "JvmBridge.h"

#include <cstdlib>
#include <filesystem>
#include <sstream>

#ifdef _WIN32
#include <windows.h>
using CreateJvmFn = jint(JNICALL*)(JavaVM**, void**, void*);
using GetCreatedVmsFn = jint(JNICALL*)(JavaVM**, jsize, jsize*);
#endif

namespace fs = std::filesystem;

std::string JvmBridge::statusText() const {
    std::lock_guard<std::mutex> lock(mutex_);
    return status_;
}

static std::string buildClasspath(const std::string& libDir) {
    std::ostringstream cp;
    bool first = true;
    const char sep =
#ifdef _WIN32
        ';';
#else
        ':';
#endif
    if (fs::exists(libDir) && fs::is_directory(libDir)) {
        for (const auto& entry : fs::directory_iterator(libDir)) {
            if (entry.is_regular_file() && entry.path().extension() == ".jar") {
                if (!first) cp << sep;
                cp << entry.path().string();
                first = false;
            }
        }
    }
    return cp.str();
}

bool JvmBridge::findAndCreateJvm(const std::string& classpath) {
#ifdef _WIN32
    HMODULE jvmMod = nullptr;
    if (const char* javaHome = std::getenv("JAVA_HOME")) {
        fs::path candidate = fs::path(javaHome) / "bin" / "server" / "jvm.dll";
        if (fs::exists(candidate)) {
            jvmMod = LoadLibraryA(candidate.string().c_str());
        }
    }
    if (!jvmMod) {
        jvmMod = LoadLibraryA("jvm.dll");
    }
    if (!jvmMod) {
        status_ = "jvm.dll not found (set JAVA_HOME or install Java)";
        return false;
    }

    auto getCreated = reinterpret_cast<GetCreatedVmsFn>(GetProcAddress(jvmMod, "JNI_GetCreatedJavaVMs"));
    if (getCreated) {
        jsize count = 0;
        if (getCreated(&vm_, 1, &count) == JNI_OK && count > 0 && vm_) {
            return true;
        }
    }

    auto createJvm = reinterpret_cast<CreateJvmFn>(GetProcAddress(jvmMod, "JNI_CreateJavaVM"));
    if (!createJvm) {
        status_ = "JNI_CreateJavaVM not found in jvm.dll";
        return false;
    }

    std::string cpOption = "-Djava.class.path=" + classpath;
    JavaVMOption options[2];
    options[0].optionString = const_cast<char*>(cpOption.c_str());
    options[1].optionString = const_cast<char*>("-Djava.awt.headless=true");

    JavaVMInitArgs args;
    args.version = JNI_VERSION_1_8;
    args.nOptions = 2;
    args.options = options;
    args.ignoreUnrecognized = JNI_TRUE;

    JNIEnv* env = nullptr;
    jint res = createJvm(&vm_, reinterpret_cast<void**>(&env), &args);
    if (res != JNI_OK || !vm_) {
        status_ = "JNI_CreateJavaVM failed (" + std::to_string(res) + ")";
        return false;
    }
    return true;
#else
    (void)classpath;
    status_ = "Windows VST3 only (jvm.dll loader)";
    return false;
#endif
}

JNIEnv* JvmBridge::getEnvForCurrentThread() {
    if (!vm_) return nullptr;
    JNIEnv* env = nullptr;
    jint res = vm_->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_8);
    if (res == JNI_EDETACHED) {
        vm_->AttachCurrentThreadAsDaemon(reinterpret_cast<void**>(&env), nullptr);
    }
    return env;
}

bool JvmBridge::cacheMethods(JNIEnv* env) {
    jclass local = env->FindClass("com/cowrack/desktop/VstBridge");
    if (!local) {
        status_ = "Class com.cowrack.desktop.VstBridge not found";
        if (env->ExceptionCheck()) env->ExceptionClear();
        return false;
    }
    bridgeClass_ = static_cast<jclass>(env->NewGlobalRef(local));
    env->DeleteLocalRef(local);

    mInit_ = env->GetStaticMethodID(bridgeClass_, "init", "()V");
    mGetPresetCount_ = env->GetStaticMethodID(bridgeClass_, "getPresetCount", "()I");
    mGetPresetName_ = env->GetStaticMethodID(bridgeClass_, "getPresetName", "(I)Ljava/lang/String;");
    mLoadPreset_ = env->GetStaticMethodID(bridgeClass_, "loadFactoryPreset", "(I)V");
    mSetPlaying_ = env->GetStaticMethodID(bridgeClass_, "setPlaying", "(Z)V");
    mSetMuted_ = env->GetStaticMethodID(bridgeClass_, "setMuted", "(Z)V");
    mNoteOn_ = env->GetStaticMethodID(bridgeClass_, "noteOn", "(IIF)V");
    mNoteOff_ = env->GetStaticMethodID(bridgeClass_, "noteOff", "(II)V");
    mControlChange_ = env->GetStaticMethodID(bridgeClass_, "controlChange", "(IIF)V");
    mPitchBend_ = env->GetStaticMethodID(bridgeClass_, "pitchBend", "(F)V");
    mProcessBlock_ = env->GetStaticMethodID(bridgeClass_, "processBlock", "([F[FI)V");

    if (!mInit_ || !mProcessBlock_ || !mLoadPreset_ || !mSetPlaying_ || !mSetMuted_ ||
        !mNoteOn_ || !mNoteOff_ || !mControlChange_ || !mPitchBend_) {
        status_ = "Missing VstBridge method signatures";
        if (env->ExceptionCheck()) env->ExceptionClear();
        return false;
    }

    env->CallStaticVoidMethod(bridgeClass_, mInit_);
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
        status_ = "VstBridge.init() threw an exception";
        return false;
    }

    presetNames_.clear();
    if (mGetPresetCount_ && mGetPresetName_) {
        presetCount_ = env->CallStaticIntMethod(bridgeClass_, mGetPresetCount_);
        for (int i = 0; i < presetCount_; ++i) {
            auto s = static_cast<jstring>(env->CallStaticObjectMethod(bridgeClass_, mGetPresetName_, i));
            if (s) {
                const char* chars = env->GetStringUTFChars(s, nullptr);
                presetNames_.emplace_back(chars ? chars : "");
                env->ReleaseStringUTFChars(s, chars);
                env->DeleteLocalRef(s);
            }
        }
    }

    return true;
}

bool JvmBridge::ensureInitialized(const std::string& libDir) {
    std::lock_guard<std::mutex> lock(mutex_);
    if (ready_) return true;

    std::string cp = buildClasspath(libDir);
    if (cp.empty()) {
        status_ = "No Java (.jar) files found in " + libDir;
        return false;
    }
    if (!findAndCreateJvm(cp)) return false;

    JNIEnv* env = getEnvForCurrentThread();
    if (!env) {
        status_ = "Could not attach thread to Java Virtual Machine";
        return false;
    }
    if (!cacheMethods(env)) return false;

    ready_ = true;
    status_ = "Audio engine active (" + std::to_string(presetCount_) + " presets)";
    return true;
}

void JvmBridge::prepare(int maxSamples) {
    if (!ready_ || maxSamples <= 0) return;
    JNIEnv* env = getEnvForCurrentThread();
    if (!env) return;
    if (outLArray_) { env->DeleteGlobalRef(outLArray_); outLArray_ = nullptr; }
    if (outRArray_) { env->DeleteGlobalRef(outRArray_); outRArray_ = nullptr; }
    jfloatArray l = env->NewFloatArray(maxSamples);
    jfloatArray r = env->NewFloatArray(maxSamples);
    if (l && r) {
        outLArray_ = static_cast<jfloatArray>(env->NewGlobalRef(l));
        outRArray_ = static_cast<jfloatArray>(env->NewGlobalRef(r));
        maxSamples_ = maxSamples;
    }
    if (l) env->DeleteLocalRef(l);
    if (r) env->DeleteLocalRef(r);
}

void JvmBridge::setPlaying(bool playing) {
    if (!ready_) return;
    if (auto* env = getEnvForCurrentThread())
        env->CallStaticVoidMethod(bridgeClass_, mSetPlaying_, static_cast<jboolean>(playing ? JNI_TRUE : JNI_FALSE));
}

void JvmBridge::setMuted(bool muted) {
    if (!ready_) return;
    if (auto* env = getEnvForCurrentThread())
        env->CallStaticVoidMethod(bridgeClass_, mSetMuted_, static_cast<jboolean>(muted ? JNI_TRUE : JNI_FALSE));
}

void JvmBridge::loadPreset(int index) {
    if (!ready_) return;
    if (auto* env = getEnvForCurrentThread())
        env->CallStaticVoidMethod(bridgeClass_, mLoadPreset_, static_cast<jint>(index));
}

void JvmBridge::noteOn(int channel, int note, float velocity) {
    if (!ready_) return;
    if (auto* env = getEnvForCurrentThread())
        env->CallStaticVoidMethod(bridgeClass_, mNoteOn_, static_cast<jint>(channel), static_cast<jint>(note), static_cast<jfloat>(velocity));
}

void JvmBridge::noteOff(int channel, int note) {
    if (!ready_) return;
    if (auto* env = getEnvForCurrentThread())
        env->CallStaticVoidMethod(bridgeClass_, mNoteOff_, static_cast<jint>(channel), static_cast<jint>(note));
}

void JvmBridge::controlChange(int channel, int cc, float value) {
    if (!ready_) return;
    if (auto* env = getEnvForCurrentThread())
        env->CallStaticVoidMethod(bridgeClass_, mControlChange_, static_cast<jint>(channel), static_cast<jint>(cc), static_cast<jfloat>(value));
}

void JvmBridge::pitchBend(float value) {
    if (!ready_) return;
    if (auto* env = getEnvForCurrentThread())
        env->CallStaticVoidMethod(bridgeClass_, mPitchBend_, static_cast<jfloat>(value));
}

void JvmBridge::processBlock(float* outL, float* outR, int numSamples) {
    if (!ready_ || !outLArray_ || !outRArray_ || numSamples <= 0) return;
    JNIEnv* env = getEnvForCurrentThread();
    if (!env) return;

    int count = (numSamples <= maxSamples_) ? numSamples : maxSamples_;
    env->CallStaticVoidMethod(bridgeClass_, mProcessBlock_, outLArray_, outRArray_, static_cast<jint>(count));
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
        return;
    }
    env->GetFloatArrayRegion(outLArray_, 0, count, outL);
    env->GetFloatArrayRegion(outRArray_, 0, count, outR);
}
