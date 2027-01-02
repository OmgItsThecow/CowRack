#include "cowrack/cowrack_c_api.h"
#include "cowrack/PatchJson.h"
#include "cowrack/RackGraph.h"

#include <algorithm>
#include <cstring>
#include <string>

struct CowRackEngine {
    cowrack::RackGraph graph;
};

namespace {

void copyError(const std::string& msg, char* buf, size_t len) {
    if (!buf || len == 0) return;
    const size_t n = std::min(msg.size(), len - 1);
    std::memcpy(buf, msg.data(), n);
    buf[n] = '\0';
}

} // namespace

extern "C" {

CowRackEngine* cowrack_engine_create(void) {
    return new CowRackEngine();
}

void cowrack_engine_destroy(CowRackEngine* engine) {
    delete engine;
}

int cowrack_engine_load_patch_json(CowRackEngine* engine, const char* jsonUtf8,
                                   char* errBuf, size_t errBufLen) {
    if (!engine || !jsonUtf8) {
        copyError("Invalid engine or JSON pointer", errBuf, errBufLen);
        return 0;
    }
    const auto res = cowrack::loadPatchFromJson(jsonUtf8, engine->graph);
    if (!res.ok) {
        copyError(res.error, errBuf, errBufLen);
        return 0;
    }
    return 1;
}

int cowrack_engine_append_subrack_json(CowRackEngine* engine, const char* jsonUtf8,
                                       const char* idPrefix, char* errBuf, size_t errBufLen) {
    if (!engine || !jsonUtf8) {
        copyError("Invalid engine or JSON pointer", errBuf, errBufLen);
        return 0;
    }
    const auto res = cowrack::appendSubRackFromJson(
        jsonUtf8, engine->graph, idPrefix ? std::string_view(idPrefix) : std::string_view("sub_")
    );
    if (!res.ok) {
        copyError(res.error, errBuf, errBufLen);
        return 0;
    }
    return 1;
}

size_t cowrack_engine_save_patch_json(const CowRackEngine* engine, const char* patchName,
                                      float bpm, char* outBuf, size_t outBufLen) {
    if (!engine) return 0;
    const std::string json = cowrack::savePatchToJson(
        engine->graph, patchName ? std::string_view(patchName) : std::string_view("CowRack Patch"), bpm
    );
    if (outBuf && outBufLen > 0) {
        const size_t n = std::min(json.size(), outBufLen - 1);
        std::memcpy(outBuf, json.data(), n);
        outBuf[n] = '\0';
    }
    return json.size();
}

int cowrack_engine_module_count(const CowRackEngine* engine) {
    return engine ? static_cast<int>(engine->graph.moduleCount()) : 0;
}

int cowrack_engine_cable_count(const CowRackEngine* engine) {
    return engine ? static_cast<int>(engine->graph.cableCount()) : 0;
}

int cowrack_engine_find_module(const CowRackEngine* engine, const char* moduleId) {
    if (!engine || !moduleId) return -1;
    return engine->graph.findModuleIndex(moduleId);
}

int cowrack_engine_set_param(CowRackEngine* engine, int moduleIndex, int paramIndex, float value) {
    if (!engine) return 0;
    return engine->graph.setModuleParam(moduleIndex, paramIndex, value) ? 1 : 0;
}

float cowrack_engine_get_param(const CowRackEngine* engine, int moduleIndex, int paramIndex, float fallback) {
    if (!engine) return fallback;
    return engine->graph.getModuleParam(moduleIndex, paramIndex, fallback);
}

int cowrack_engine_load_module_audio(CowRackEngine* engine, int moduleIndex,
                                     const float* samples, int numFrames, float sampleRate) {
    if (!engine) return 0;
    return engine->graph.loadModuleAudio(moduleIndex, samples, numFrames, sampleRate) ? 1 : 0;
}

void cowrack_engine_reset(CowRackEngine* engine) {
    if (engine) engine->graph.reset();
}

void cowrack_engine_note_on(CowRackEngine* engine, int midiNote, float velocity) {
    if (engine) engine->graph.noteOn(midiNote, velocity);
}

void cowrack_engine_note_off(CowRackEngine* engine, int midiNote) {
    if (engine) engine->graph.noteOff(midiNote);
}

size_t cowrack_engine_push_mic_stereo(CowRackEngine* engine, const float* inL, const float* inR, size_t frames) {
    if (!engine) return 0;
    return engine->graph.pushMicStereo(inL, inR, frames);
}

size_t cowrack_engine_push_radio_stereo(CowRackEngine* engine, const float* inL, const float* inR, size_t frames) {
    if (!engine) return 0;
    return engine->graph.pushRadioStereo(inL, inR, frames);
}

int cowrack_engine_capture_scene(CowRackEngine* engine, int slot, const char* name) {
    if (!engine) return 0;
    return engine->graph.captureScene(slot, name ? std::string(name) : std::string()) ? 1 : 0;
}

int cowrack_engine_apply_scene_morph(CowRackEngine* engine, int slotA, int slotB, float t) {
    if (!engine) return 0;
    return engine->graph.applySceneMorph(slotA, slotB, t) ? 1 : 0;
}

void cowrack_engine_render_block(CowRackEngine* engine, float* outL, float* outR,
                                 int frames, float sampleRate, float bpm, int playing) {
    if (!engine) return;
    engine->graph.renderBlock(outL, outR, frames, sampleRate, bpm, playing != 0);
}

int cowrack_engine_read_telemetry(const CowRackEngine* engine, int moduleIndex,
                                  float* outFloats, int maxFloats) {
    if (!engine) return 0;
    return engine->graph.readModuleTelemetry(moduleIndex, outFloats, maxFloats);
}

void cowrack_engine_get_peaks(const CowRackEngine* engine, float* outPeakL, float* outPeakR) {
    if (!engine) return;
    if (outPeakL) *outPeakL = engine->graph.lastPeakL();
    if (outPeakR) *outPeakR = engine->graph.lastPeakR();
}

} // extern "C"
