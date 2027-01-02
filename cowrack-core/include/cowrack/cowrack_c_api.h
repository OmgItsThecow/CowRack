#pragma once

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

typedef struct CowRackEngine CowRackEngine;

/** Create/destroy an isolated CowRack DSP engine instance (safe for multi-instance VST3/AUv3). */
CowRackEngine* cowrack_engine_create(void);
void cowrack_engine_destroy(CowRackEngine* engine);

/** Load a full .cowrack JSON patch (replaces current rack). Returns 1 on success, 0 on error. */
int cowrack_engine_load_patch_json(CowRackEngine* engine, const char* jsonUtf8,
                                   char* errBuf, size_t errBufLen);

/** Append a .cowsub Sub-Rack onto the current rack with an ID prefix. Returns 1 on success. */
int cowrack_engine_append_subrack_json(CowRackEngine* engine, const char* jsonUtf8,
                                       const char* idPrefix, char* errBuf, size_t errBufLen);

/** Serialize the current rack to JSON. Returns required byte length (excluding NUL). */
size_t cowrack_engine_save_patch_json(const CowRackEngine* engine, const char* patchName,
                                      float bpm, char* outBuf, size_t outBufLen);

int cowrack_engine_module_count(const CowRackEngine* engine);
int cowrack_engine_cable_count(const CowRackEngine* engine);
int cowrack_engine_find_module(const CowRackEngine* engine, const char* moduleId);

/** Set/get module parameter (RT-safe, zero heap allocation). */
int cowrack_engine_set_param(CowRackEngine* engine, int moduleIndex, int paramIndex, float value);
float cowrack_engine_get_param(const CowRackEngine* engine, int moduleIndex, int paramIndex, float fallback);

/** Load mono float PCM samples into a SAMPLER or TAPE module (call from control/loader thread). */
int cowrack_engine_load_module_audio(CowRackEngine* engine, int moduleIndex,
                                     const float* samples, int numFrames, float sampleRate);

/** Reset DSP states and silence delay/reverb tails. */
void cowrack_engine_reset(CowRackEngine* engine);

/** Host MIDI note input (RT-safe). */
void cowrack_engine_note_on(CowRackEngine* engine, int midiNote, float velocity);
void cowrack_engine_note_off(CowRackEngine* engine, int midiNote);

/** Lock-free host MIC / RADIO stereo audio feeds. Returns frames accepted. */
size_t cowrack_engine_push_mic_stereo(CowRackEngine* engine, const float* inL, const float* inR, size_t frames);
size_t cowrack_engine_push_radio_stereo(CowRackEngine* engine, const float* inL, const float* inR, size_t frames);

/** Scene snapshots (slots 0..7) & RT-safe A<->B morphing. */
int cowrack_engine_capture_scene(CowRackEngine* engine, int slot, const char* name);
int cowrack_engine_apply_scene_morph(CowRackEngine* engine, int slotA, int slotB, float t);

/**
 * Render one stereo block into non-interleaved float buffers outL / outR.
 * Strictly real-time safe (zero heap allocations, zero locks) once patch is loaded.
 */
void cowrack_engine_render_block(CowRackEngine* engine, float* outL, float* outR,
                                 int frames, float sampleRate, float bpm, int playing);

/** Read lock-free module telemetry (SCOPE trace, SPECTRUM bands, EQ:COMP gain reduction). */
int cowrack_engine_read_telemetry(const CowRackEngine* engine, int moduleIndex,
                                  float* outFloats, int maxFloats);

/** Read latest stereo master peak levels (volts). */
void cowrack_engine_get_peaks(const CowRackEngine* engine, float* outPeakL, float* outPeakR);

#ifdef __cplusplus
} // extern "C"
#endif
