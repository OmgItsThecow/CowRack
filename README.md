<p align="center">
  <img src="assets/icon/app_icon.png" width="140" alt="CowRack Modular Synth Icon" />
</p>

# CowRack Modular Synth

**CowRack Modular Synth** is a native Android **Eurorack modular synthesizer** (Kotlin + Jetpack Compose + 48 kHz 32-bit float DSP engine) built to deliver everything **Hexen Modular Synthesizer** offers — and go further with a sleek modern hardware-inspired UI, **native bidirectional Bluetooth LE (BLE) & USB MIDI**, **68 modules** (all 64 Hexen V2.38 modules + 4 CowRack exclusives), **free unlimited patch saving/exporting**, and **20-level Undo/Redo**.

---

## Why CowRack Goes Beyond Hexen

- **Modern Tactile Eurorack UI (No 3D Camera Friction)**: Deep obsidian & brushed anodized aluminum panels (`#0C0E12`–`#151820`), Spellchord turquoise (`#4FD1C5`) and analog amber (`#F2A63B`) legends, machined hex-nut jacks, smooth catenary signal-glow patch cables with opacity toggle (`0% / 35% / 86% / 100%`), pinch-to-zoom (`45%–155%`), and instant drag patching from **either direction** (Output → Input or Input → Output).
- **Native Bidirectional BLE MIDI & USB MIDI**:
  - Unfiltered low-latency BLE GATT scanner (`CONNECTION_PRIORITY_HIGH`, MTU 128) — works out of the box with controllers that omit the BLE-MIDI UUID in advertisements (M-VAVE **SMC-PAD**, **SMK-37 Pro**, **SMK-25 Mini**, Sinco, Cuvave, WIDI, Korg, Akai, Arturia, Roland, Yamaha).
  - **Bidirectional MIDI OUT**: patch any CowRack sequencer into the `MIDI` module's `OUT CV` / `OUT GT` jacks to sequence external BLE or USB hardware synthesizers.
  - **Long-Press Any Knob to MIDI CC Learn**: map any physical knob or fader to any parameter on any module in the rack, plus 16 dedicated CC Learn outputs on the `MIDI` module.
  - **4-Voice Polyphonic MIDI (`MIDI:POLY`)**: CowRack-exclusive polyphonic voice allocator (`ROTATE`, `RESET`, `LOW`, `HIGH`, `UNISON`).
- **Auto-Summing Stacked Inputs & 1-to-Many Outputs**: Plug multiple cables into a single input jack (sums cleanly) OR fan one output out to any number of inputs.
- **Live OLED Meters & Physics Sequencers**: Real-time 256-pt Stereo FFT Spectrum + Scrolling Waterfall (`SPECTRUM`), dual triggered/XY Oscilloscope (`SCOPE`), swimming fish aquarium (`SEQ:FISH`), spinning lottery drum (`SEQ:LOTTO`), SP0256 formant vocal tract (`SPEECH`), 12-slice `SAMPLER`, 60-second `TAPE` cassette recorder with WAV import/export, and SomaFM/Shortwave `RADIO`.
- **100% Free Saving, Exporting & 7 Factory Racks**: Save unlimited `.cowrack` patches locally, share/import `.cowrack` JSON files, and jump straight into 7 pre-patched factory racks.

---

## Module Catalog (68 Modules)

| Category | Modules |
|---|---|
| **Input / Output (10)** | `OUT`, `MIDI`, `MIDI:POLY` *(CowRack+)*, `KEYBD:1`, `KEYBD:2`, `TOUCH`, `BTNS`, `KNOBS`, `NOTES`, `INKEYS` |
| **Signal Sources (11)** | `VCO` (PolyBLEP + FM + PWM + Sync), `SIN`, `NOISE` (White/Pink/Brown/Water), `PAD` (32 Vintage Banks), `DTMF`, `MIC`, `SAMPLER` (12-Slice + WAV), `SPEECH` (SP0256 Formant), `TAPE` (50–200% Speed + WAV), `RADIO` (SomaFM + Shortwave), `DRUM:VOICE` *(CowRack+ 7-Engine Perc)* |
| **Synthesizers (3)** | `SUPERSAW` (1–9 Stereo Saws + CV ADSR), `UNISON` (16-Voice Super Synth), `FM:OP` *(CowRack+ 2-Op PM/FM)* |
| **Clocks & Logic (5)** | `CLOCK` (6 Phase-Locked Clocks + Swing), `BINARY` (/2–/64), `CHANCE` (4-Ch Bernoulli), `LOGIC` (NOT/AND/OR/XOR), `EUCLID` *(CowRack+ 4-Ch Euclidean)* |
| **Sequencers (10)** | `SEQ:STEP`, `SEQ:DRUM` (8×16), `SEQ:CHORD`, `SEQ:GRID` (8×8 Walker), `SEQ:ROLL`, `SEQ:RAND` (Turing), `SEQ:FISH` (Aquarium), `SEQ:LOTTO` (Tumbler), `SEQ:TECH` (303 Acid), `SEQ:TWEAK` (4×16 CV Lanes) |
| **Utilities (14)** | `VCF` (ZDF SVF LP/BP/HP/Notch), `VCA`, `ENV` (ADSR + Exp + Cycle + EOC), `LFO`, `ATT`, `FLW`, `HOLD`, `MUX`, `LIM`, `QUANT` (10 Scales + Mask), `SOL` (9 Solfeggio Hz), `SLW`, `SPL` (1→4 + 1→2), `TRANS` |
| **Effects (8)** | `FX:BIT`, `FX:DIST` (Tube/Hard/Fold/Rect), `FX:DLY1` (Ping-Pong + Sync), `FX:GRAIN` (Granular + Freeze), `FX:PHASE` (6-Stage), `FX:RVB1` (Hall), `FX:RVB2` (Shimmer FDN), `FX:VINYL` |
| **Mixers & Notes (5)** | `ADD`, `FADE`, `LABEL`, `MIX:4`, `MIX:HEX` (6-Ch + Aux Send/Return) |
| **Meters (2)** | `SCOPE` (Dual + XY Lissajous), `SPECTRUM` (Stereo 256-pt FFT + Waterfall) |

---

## Build & Test

```bash
gradle testDebugUnitTest assembleDebug --no-daemon
```

The signed debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. Automated CI builds & GitHub Releases run via [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml).

## License

Copyright (C) 2026 **OmgItsThecow** — Licensed under the **GNU General Public License v3.0 (GPL-3.0)**. See [`LICENSE`](LICENSE).
