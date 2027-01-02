# `cowrack-core`

Standalone, dependency-free **C++20 DSP engine** for CowRack Modular Synth — designed to unify **Android**, **Windows Desktop**, **Windows VST3**, and **iOS** onto one codebase, one 72-module catalog, and one JSON patch format.

## Current Status
- **72-module catalog** (`ModuleType` enum matching `app/src/main/java/com/cowrack/model/ModuleType.kt`, enforced via `static_assert`).
- **8-voice polyphonic patch cables** (`PolySignal` with automatic `foldToMono()`).
- **14 full C++20 DSP modules implemented** (with remaining catalog entries registered as clean passthrough stubs):
  - I/O: `OUT`, `MIDI_POLY` (with direct `noteOn` / `noteOff` voice allocation)
  - Oscillators & Synths: `VCO`, `SUPERSAW` (1–9 stereo saws), `FM_OP`, `PLUCK` (Karplus-Strong)
  - Utilities & Modulation: `VCF` (ZDF SVF), `VCA`, `ENV` (ADSR), `LFO`
  - Effects & Mixers: `FX_DIST`, `FX_DLY1` (stereo ping-pong), `FX_RVB1` (stereo Freeverb), `MIX_4`
- **Lock-free SPSC stereo ring buffer** (`include/cowrack/SpscRingBuffer.h`).
- **Dependency-free JSON patch loader** (`include/cowrack/PatchJson.h`).
- **Optional VST3 hook** in `../vst3/CMakeLists.txt` via `-DCOWRACK_USE_NATIVE_CORE=ON`.

## Build & Test

```bash
cmake -S cowrack-core -B cowrack-core/build -DCMAKE_BUILD_TYPE=Release
cmake --build cowrack-core/build --parallel
ctest --test-dir cowrack-core/build --output-on-failure
```

## Platform Integration Roadmap
1. **Windows VST3:** Build with `-DCOWRACK_USE_NATIVE_CORE=ON` and replace `JvmBridge` calls in `PluginProcessor.cpp` with `cowrack::RackGraph`.
2. **Android:** Link `cowrack_core` from `app/src/main/cpp/CMakeLists.txt` alongside Oboe (`AAudio`).
3. **iOS (`CowRack-iOS`):** Add `cowrack-core` as a Swift/Objective-C++ static library inside `AVAudioEngine` / `AUv3`.
4. **Windows Desktop:** Link `cowrack_core` via JNI or build as a JUCE standalone target.
