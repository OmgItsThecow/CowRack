[English](README.md) | [Español](README.es.md)

<p align="center">
  <img src="assets/icon/app_icon.png" width="140" alt="CowRack Modular Synth Icon" />
</p>

# CowRack Modular Synth

A native **Eurorack modular synthesizer** for Android, Windows Desktop, and Windows VST3 featuring **72 modules**, **8-voice polyphonic patch cables**, **native bidirectional BLE & USB MIDI**, **Sub-Rack macro templates**, **Performance Morph Snapshots**, and **CowLink LAN & Inter-App Sync**.

## Download

- **Latest release:** [CowRack Releases (`v2.0.56`)](https://github.com/OmgItsThecow/CowRack/releases/latest)
- **Supported platforms & artifacts:**
  - **Android** (`minSdk = 26`, `arm64-v8a`, `armeabi-v7a`, `x86_64`): `CowRack-Modular-Synth-v<version>.apk` (signed release APK with in-app auto-update)
  - **Windows Desktop** (Compose Multiplatform): `CowRack-Modular-Synth-Windows-v<version>.msi` / `.exe`
  - **Windows VST3** (JUCE + JVM DSP bridge): `CowRack-Modular-Synth-VST3-Windows-v<version>.zip` (`CowRack Modular Synth.vst3`)

---

## Why CowRack v2.0 Goes Further

- **C++20 / Google Oboe (`AAudio` Exclusive) + ARM NEON SIMD DSP Core**: Ultra-low-latency native float Oboe audio stream paired with a lock-free SPSC stereo ring buffer and NEON SIMD kernels (`VCF`, `SUPERSAW`, block mixing, 5V soft clip), plus automatic `AudioTrack` runtime fallback and live backend/latency telemetry in the studio bar.
- **True 8-Voice Polyphonic Patch Cables**: Patch `MIDI:POLY`'s polyphonic `POLY CV`, `POLY GT`, and `POLY VEL` jacks using a single multi-strand cable into `VCO`, `WT:VCO`, `PLUCK`, `SUPERSAW`, `FM:OP`, `VCF`, `VCA`, `ENV`, `QUANT`, `SLW`, `SPL`, and `TRANS` — with automatic poly-to-mono/stereo folding into mixers, FX, and `OUT` plus `8v` cable badges.
- **4 Exclusive Hardware Modules (72 Total Modules)**:
  - **`PLUCK`**: 8-voice polyphonic Karplus-Strong plucked string + 4-band Modal Resonator physical modeling synth.
  - **`WT:VCO`**: 8-voice polyphonic morphing 16-frame wavetable oscillator across 8 hardware banks + wavefolder + custom single-cycle WAV import (`WAV+`).
  - **`MATHS`**: Make Noise–inspired dual Rise/Fall function generator (`RISE`/`FALL`/`CURVE`/`CYCLE`), dual attenuverters, and analog `SUM`, `INV`, `OR`, `AND`, `EOC`, `EOR` logic outputs.
  - **`EQ:COMP`**: Stereo 4-band parametric EQ + VCA bus compressor with external `SC IN` sidechain pumping and live gain-reduction meter.
- **Pre-Patched Sub-Racks & Multi-Select Rack Editing**: Enable `GROUP` mode to multi-select modules, duplicate sub-chains, move groups between rows, or save any selection as a reusable `.cowsub` Sub-Rack — alongside 4 built-in Sub-Racks (*West-Coast Acid Voice*, *8-Voice Poly Synth Core*, *Euclidean 3-Piece Drum Bus*, *Ambient Shimmer FX Chain*).
- **Performance Morph Snapshots (`SCENES`)**: Capture up to 8 rack parameter scenes (`S1`–`S8`) per patch and perform seamless **A↔B crossfade morphing** with log-aware frequency/time interpolation and direct MIDI CC Learn on the Morph slider.
- **CowLink LAN & CowSuite Inter-App Sync (`LINK`)**: Ableton Link–style Wi-Fi UDP multicast (`224.76.78.75:20808`) and Android broadcast bridge (`com.cowsuite.action.CLOCK_SYNC`) synchronizing tempo, beat phase, transport, and `QUANT` musical scales across devices as well as **CowDrums** and **Spellchord**.
- **Modern Touch Ergonomics**:
  - **Double-Tap / Focus Zoom View (`ModuleFocusSheet`)**: Oversized `58.dp` knobs, `-1% / +1%` micro-precision slider, enlarged OLED monitor, and 1-tap **Quick Patch Manager**.
  - **Signal Path Tracer (`TRACE`)**: Isolates all upstream and downstream modules & cables for the selected module while dimming unrelated clutter.
  - **Cable Color Modes**: Cycle palette, pick exact manual color swatches, or auto-color by Signal Type (`1V/Oct`, `Audio`, `Gate`, `CV`).
- **Native Bidirectional BLE & USB MIDI + Factory Racks**: Unfiltered low-latency BLE GATT scanner (M-VAVE **SMC-PAD**, **SMK-37 Pro**, **SMK-25 Mini**, Sinco, Cuvave, WIDI, etc.), MIDI OUT jacks on `MIDI`, per-knob MIDI CC Learn, 20-level Undo/Redo, and built-in factory racks covering acid, psytrance, techno, deep house, dub, Berlin school, Krell generative, ambient, playable monosynth, and poly-MIDI performance.

---

## Module Catalog (72 Modules)

| Category | Modules |
|---|---|
| **Input / Output (10)** | `OUT`, `MIDI`, `MIDI:POLY` *(CowRack+ 8-Voice)*, `KEYBD:1`, `KEYBD:2`, `TOUCH`, `BTNS`, `KNOBS`, `NOTES`, `INKEYS` |
| **Signal Sources (13)** | `VCO`, `SIN`, `NOISE`, `PAD`, `DTMF`, `MIC`, `SAMPLER`, `SPEECH`, `TAPE`, `RADIO`, `DRUM:VOICE` *(CowRack+)*, `PLUCK` *(CowRack+)*, `WT:VCO` *(CowRack+)* |
| **Synthesizers (3)** | `SUPERSAW` (1–9 Stereo Saws + SIMD), `UNISON` (16-Voice), `FM:OP` *(CowRack+ 2-Op PM/FM)* |
| **Clocks & Logic (5)** | `CLOCK`, `BINARY`, `CHANCE`, `LOGIC`, `EUCLID` *(CowRack+ 4-Ch Euclidean)* |
| **Sequencers (10)** | `SEQ:STEP`, `SEQ:DRUM`, `SEQ:CHORD`, `SEQ:GRID`, `SEQ:ROLL`, `SEQ:RAND`, `SEQ:FISH`, `SEQ:LOTTO`, `SEQ:TECH`, `SEQ:TWEAK` |
| **Utilities (15)** | `VCF` (SIMD + 8v), `VCA` (8v), `ENV` (8v), `LFO`, `ATT`, `FLW`, `HOLD`, `MUX`, `LIM`, `QUANT` (8v), `SOL` (8v), `SLW` (8v), `SPL` (8v), `TRANS` (8v), `MATHS` *(CowRack+)* |
| **Effects (9)** | `FX:BIT`, `FX:DIST`, `FX:DLY1`, `FX:GRAIN`, `FX:PHASE`, `FX:RVB1`, `FX:RVB2`, `FX:VINYL`, `EQ:COMP` *(CowRack+ 4-Band EQ + SC Comp)* |
| **Mixers & Notes (5)** | `ADD` (8v), `FADE`, `LABEL`, `MIX:4`, `MIX:HEX` |
| **Meters (2)** | `SCOPE` (Dual + XY Lissajous), `SPECTRUM` (Stereo 256-pt FFT + Waterfall) |

---

## Build & Test

### Android
Requires JDK `21`, Gradle `8.8+`, Android SDK API `35`, Android NDK `27.2.12479018`, and CMake `3.22.1`.

```bash
gradle testDebugUnitTest assembleRelease --no-daemon
```

The signed release APK (containing `libcowrack_native.so` and `liboboe.so` across `arm64-v8a`, `armeabi-v7a`, and `x86_64`) is generated at `app/build/outputs/apk/release/app-release.apk`.

### Desktop (Windows)
The `desktop` module is a Compose Multiplatform app sharing the model, DSP, and rack UI with Android.

```bash
gradle :desktop:run --no-daemon
gradle :desktop:packageMsi :desktop:packageExe --no-daemon
```

### Windows VST3
```bash
gradle :desktop:vstLibs --no-daemon
cmake -S vst3 -B vst3/build -DCMAKE_BUILD_TYPE=Release
cmake --build vst3/build --config Release --target CowRackVST3_VST3 --parallel
```

Automated CI builds & GitHub Releases run via [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml).

## Part of the Cow Music Suite

Explore all apps in the suite at [omgitsthecow.github.io](https://omgitsthecow.github.io).

## License

Copyright (C) 2026 **OmgItsThecow** — Licensed under the **GNU General Public License v3.0 (GPL-3.0)**. See [`LICENSE`](LICENSE).
