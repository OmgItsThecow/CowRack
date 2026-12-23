[English](README.md) | [Español](README.es.md)

<p align="center">
  <img src="assets/icon/app_icon.png" width="140" alt="Icono de CowRack Modular Synth" />
</p>

# CowRack Modular Synth

Un **sintetizador modular Eurorack** nativo para Android, Windows Desktop y Windows VST3 con **72 módulos**, **cables de parche polifónicos de 8 voces**, **BLE y USB MIDI bidireccional nativo**, **plantillas macro de Sub-Rack**, **Performance Morph Snapshots** y **sincronización LAN e inter-app CowLink**.

## Descarga

- **Última versión:** [Releases de CowRack (`v2.0.56`)](https://github.com/OmgItsThecow/CowRack/releases/latest)
- **Plataformas compatibles y artefactos:**
  - **Android** (`minSdk = 26`, `arm64-v8a`, `armeabi-v7a`, `x86_64`): `CowRack-Modular-Synth-v<version>.apk` (APK de release firmado con actualización automática en la app)
  - **Windows Desktop** (Compose Multiplatform): `CowRack-Modular-Synth-Windows-v<version>.msi` / `.exe`
  - **Windows VST3** (JUCE + puente DSP JVM): `CowRack-Modular-Synth-VST3-Windows-v<version>.zip` (`CowRack Modular Synth.vst3`)

---

## Por qué CowRack v2.0 Va Más Allá

- **Núcleo DSP en C++20 / Google Oboe (`AAudio` Exclusive) + ARM NEON SIMD**: Flujo de audio nativo en punto flotante Oboe de ultra baja latencia junto con un buffer circular estéreo SPSC sin bloqueos y kernels NEON SIMD (`VCF`, `SUPERSAW`, mezcla por bloques, soft clip de 5V), además de respaldo automático `AudioTrack` en tiempo de ejecución y telemetría de backend/latencia en vivo en la barra de estudio.
- **Cables de Parche Polifónicos Reales de 8 Voces**: Conecta los jacks polifónicos `POLY CV`, `POLY GT` y `POLY VEL` de `MIDI:POLY` usando un único cable multi-hilo hacia `VCO`, `WT:VCO`, `PLUCK`, `SUPERSAW`, `FM:OP`, `VCF`, `VCA`, `ENV`, `QUANT`, `SLW`, `SPL` y `TRANS` — con plegado automático de poli a mono/estéreo en mezcladores, efectos y `OUT`, además de insignias `8v` en los cables.
- **4 Módulos de Hardware Exclusivos (72 Módulos en Total)**:
  - **`PLUCK`**: Sintetizador de modelado físico polifónico de 8 voces con cuerda pulsada Karplus-Strong + resonador modal de 4 bandas.
  - **`WT:VCO`**: Oscilador wavetable morphing de 16 frames y polifonía de 8 voces en 8 bancos de hardware + wavefolder + importación de WAV de ciclo único personalizado (`WAV+`).
  - **`MATHS`**: Generador de funciones dual Rise/Fall inspirado en Make Noise (`RISE`/`FALL`/`CURVE`/`CYCLE`), atenuadores invertibles duales y salidas lógicas analógicas `SUM`, `INV`, `OR`, `AND`, `EOC`, `EOR`.
  - **`EQ:COMP`**: EQ paramétrico estéreo de 4 bandas + compresor de bus VCA con bombeo sidechain externo `SC IN` y medidor de reducción de ganancia en vivo.
- **Sub-Racks Pre-parcheados y Edición Multi-selección**: Activa el modo `GROUP` para seleccionar múltiples módulos, duplicar sub-cadenas, mover grupos entre filas o guardar cualquier selección como un Sub-Rack reutilizable `.cowsub` — junto con 4 Sub-Racks integrados (*West-Coast Acid Voice*, *8-Voice Poly Synth Core*, *Euclidean 3-Piece Drum Bus*, *Ambient Shimmer FX Chain*).
- **Performance Morph Snapshots (`SCENES`)**: Captura hasta 8 escenas de parámetros del rack (`S1`–`S8`) por patch y realiza **morphing de fundido cruzado A↔B** fluido con interpolación logarítmica de frecuencia/tiempo y MIDI CC Learn directo en el deslizador Morph.
- **CowLink LAN y Sincronización Inter-App CowSuite (`LINK`)**: Multicast UDP Wi-Fi al estilo Ableton Link (`224.76.78.75:20808`) y puente de broadcast Android (`com.cowsuite.action.CLOCK_SYNC`) que sincronizan tempo, fase de pulso, transporte y escalas musicales `QUANT` entre dispositivos, así como con **CowDrums** y **Spellchord**.
- **Ergonomía Táctil Moderna**:
  - **Vista de Enfoque / Zoom con Doble Toque (`ModuleFocusSheet`)**: Perillas sobredimensionadas de `58.dp`, deslizador de micro-precisión `-1% / +1%`, monitor OLED ampliado y **Gestor Rápido de Patches** a 1 toque.
  - **Rastreador de Ruta de Señal (`TRACE`)**: Aísla todos los módulos y cables aguas arriba y aguas abajo del módulo seleccionado mientras atenúa el resto.
  - **Modos de Color de Cable**: Alterna entre paleta, selección manual exacta o coloreado automático por tipo de señal (`1V/Oct`, `Audio`, `Gate`, `CV`).
- **BLE y USB MIDI Bidireccional Nativo + Racks de Fábrica**: Escáner BLE GATT sin filtros y de baja latencia (M-VAVE **SMC-PAD**, **SMK-37 Pro**, **SMK-25 Mini**, Sinco, Cuvave, WIDI, etc.), jacks MIDI OUT en `MIDI`, MIDI CC Learn por perilla, Deshacer/Rehacer de 20 niveles y racks de fábrica integrados que cubren acid, psytrance, techno, deep house, dub, escuela de Berlín, generativo Krell, ambient, monosinte tocable y ejecución MIDI polifónica.

---

## Catálogo de Módulos (72 Módulos)

| Categoría | Módulos |
|---|---|
| **Entrada / Salida (10)** | `OUT`, `MIDI`, `MIDI:POLY` *(CowRack+ 8-Voice)*, `KEYBD:1`, `KEYBD:2`, `TOUCH`, `BTNS`, `KNOBS`, `NOTES`, `INKEYS` |
| **Fuentes de Señal (13)** | `VCO`, `SIN`, `NOISE`, `PAD`, `DTMF`, `MIC`, `SAMPLER`, `SPEECH`, `TAPE`, `RADIO`, `DRUM:VOICE` *(CowRack+)*, `PLUCK` *(CowRack+)*, `WT:VCO` *(CowRack+)* |
| **Sintetizadores (3)** | `SUPERSAW` (1–9 Stereo Saws + SIMD), `UNISON` (16-Voice), `FM:OP` *(CowRack+ 2-Op PM/FM)* |
| **Relojes y Lógica (5)** | `CLOCK`, `BINARY`, `CHANCE`, `LOGIC`, `EUCLID` *(CowRack+ 4-Ch Euclidean)* |
| **Secuenciadores (10)** | `SEQ:STEP`, `SEQ:DRUM`, `SEQ:CHORD`, `SEQ:GRID`, `SEQ:ROLL`, `SEQ:RAND`, `SEQ:FISH`, `SEQ:LOTTO`, `SEQ:TECH`, `SEQ:TWEAK` |
| **Utilidades (15)** | `VCF` (SIMD + 8v), `VCA` (8v), `ENV` (8v), `LFO`, `ATT`, `FLW`, `HOLD`, `MUX`, `LIM`, `QUANT` (8v), `SOL` (8v), `SLW` (8v), `SPL` (8v), `TRANS` (8v), `MATHS` *(CowRack+)* |
| **Efectos (9)** | `FX:BIT`, `FX:DIST`, `FX:DLY1`, `FX:GRAIN`, `FX:PHASE`, `FX:RVB1`, `FX:RVB2`, `FX:VINYL`, `EQ:COMP` *(CowRack+ 4-Band EQ + SC Comp)* |
| **Mezcladores y Notas (5)** | `ADD` (8v), `FADE`, `LABEL`, `MIX:4`, `MIX:HEX` |
| **Medidores (2)** | `SCOPE` (Dual + XY Lissajous), `SPECTRUM` (Stereo 256-pt FFT + Waterfall) |

---

## Compilación y Pruebas

### Android
Requiere JDK `21`, Gradle `8.8+`, Android SDK API `35`, Android NDK `27.2.12479018` y CMake `3.22.1`.

```bash
gradle testDebugUnitTest assembleRelease --no-daemon
```

El APK de release firmado (que contiene `libcowrack_native.so` y `liboboe.so` para `arm64-v8a`, `armeabi-v7a` y `x86_64`) se genera en `app/build/outputs/apk/release/app-release.apk`.

### Desktop (Windows)
El módulo `desktop` es una aplicación Compose Multiplatform que comparte el modelo, el DSP y la UI del rack con Android.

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

Las compilaciones automatizadas de CI y GitHub Releases se ejecutan mediante [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml).

## Parte de la Cow Music Suite

Explora todas las aplicaciones de la suite en [omgitsthecow.github.io](https://omgitsthecow.github.io).

## Licencia

Copyright (C) 2026 **OmgItsThecow** — Licenciado bajo la **GNU General Public License v3.0 (GPL-3.0)**. Consulta [`LICENSE`](LICENSE).
