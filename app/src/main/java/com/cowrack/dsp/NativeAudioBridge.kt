package com.cowrack.dsp

/**
 * JNI bridge into libcowrack_native.so (Google Oboe C++20 low-latency AAudio backend + NEON SIMD DSP kernels).
 * Gracefully sets isNativeAvailable = false under desktop JVM unit tests so all tests run purely without .so loading.
 */
object NativeAudioBridge {
    val isNativeAvailable: Boolean = try {
        System.loadLibrary("cowrack_native")
        true
    } catch (_: Throwable) {
        false
    }

    fun startOboe(sampleRate: Int = 48_000): Boolean =
        if (isNativeAvailable) {
            try {
                nativeStartOboe(sampleRate)
            } catch (_: Throwable) {
                false
            }
        } else false

    fun stopOboe() {
        if (isNativeAvailable) {
            try {
                nativeStopOboe()
            } catch (_: Throwable) {
            }
        }
    }

    fun writeStereoBlock(left: FloatArray, right: FloatArray, frames: Int): Int =
        if (isNativeAvailable) {
            try {
                nativeWriteStereoBlock(left, right, frames)
            } catch (_: Throwable) {
                0
            }
        } else 0

    fun availableWriteFrames(): Int =
        if (isNativeAvailable) {
            try {
                nativeAvailableWriteFrames()
            } catch (_: Throwable) {
                0
            }
        } else 0

    fun callbackCount(): Long =
        if (isNativeAvailable) {
            try {
                nativeGetCallbackCount()
            } catch (_: Throwable) {
                0L
            }
        } else 0L

    fun backendInfo(): String =
        if (isNativeAvailable) {
            try {
                nativeGetBackendInfo()
            } catch (_: Throwable) {
                "AudioTrack 48kHz"
            }
        } else "AudioTrack 48kHz"

    fun latencyMs(): Float =
        if (isNativeAvailable) {
            try {
                nativeGetLatencyMs().let { if (it.isFinite()) it else 10.7f }
            } catch (_: Throwable) {
                10.7f
            }
        } else 10.7f

    fun xRunCount(): Int =
        if (isNativeAvailable) {
            try {
                nativeGetXRunCount()
            } catch (_: Throwable) {
                0
            }
        } else 0

    fun framesPerBurst(): Int =
        if (isNativeAvailable) {
            try {
                nativeGetFramesPerBurst()
            } catch (_: Throwable) {
                0
            }
        } else 0

    /** Ring-buffer underrun events: audible dropouts xRun counts miss. */
    fun underrunCount(): Int =
        if (isNativeAvailable) {
            try {
                nativeGetUnderrunCount()
            } catch (_: Throwable) {
                0
            }
        } else 0

    fun mixAddBlock(dst: FloatArray, src: FloatArray, gain: Float, count: Int) {
        val safeCount = minOf(count, dst.size, src.size)
        if (safeCount <= 0) return
        if (safeCount > 256 && isNativeAvailable) {
            val ok = try {
                nativeMixAddBlock(dst, src, gain, safeCount)
                true
            } catch (_: Throwable) {
                false
            }
            if (ok) return
        }
        if (gain == 1f) {
            for (i in 0 until safeCount) dst[i] += src[i]
        } else {
            for (i in 0 until safeCount) dst[i] += src[i] * gain
        }
    }

    fun zdfSvfBlock(
        inBuf: FloatArray,
        cutBuf: FloatArray,
        hasCut: Boolean,
        resBuf: FloatArray,
        hasRes: Boolean,
        lpOut: FloatArray,
        bpOut: FloatArray,
        hpOut: FloatArray,
        notchOut: FloatArray,
        state2: FloatArray,
        cutoff: Float,
        res: Float,
        cvAmt: Float,
        drive: Float,
        sampleRate: Float,
        count: Int
    ): Boolean {
        if (!isNativeAvailable || state2.size < 2 || count <= 0) return false
        return try {
            nativeZdfSvfBlock(
                inBuf, cutBuf, hasCut, resBuf, hasRes,
                lpOut, bpOut, hpOut, notchOut, state2,
                cutoff, res, cvAmt, drive, sampleRate, count
            )
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun supersawBlock(
        outL: FloatArray,
        outR: FloatArray,
        pitchBuf: FloatArray,
        hasPitch: Boolean,
        envBuf: FloatArray,
        phases: FloatArray,
        detuneTable: FloatArray,
        waves: Int,
        detune: Float,
        gain: Float,
        sampleRate: Float,
        count: Int
    ): Boolean {
        if (!isNativeAvailable || count <= 0) return false
        return try {
            nativeSupersawBlock(
                outL, outR, pitchBuf, hasPitch, envBuf,
                phases, detuneTable, waves, detune, gain, sampleRate, count
            )
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun setDirectCoreMode(enabled: Boolean) {
        if (isNativeAvailable) runCatching { nativeCoreSetDirectMode(enabled) }
    }

    fun loadDirectPatchJson(json: String): Boolean {
        if (!isNativeAvailable) return false
        return runCatching { nativeCoreLoadPatchJson(json) }.getOrDefault(false)
    }

    fun setDirectParam(modIdx: Int, paramIdx: Int, value: Float) {
        if (isNativeAvailable) runCatching { nativeCoreSetParam(modIdx, paramIdx, value) }
    }

    fun directNoteOn(note: Int, velocity: Float) {
        if (isNativeAvailable) runCatching { nativeCoreNoteOn(note, velocity) }
    }

    fun directNoteOff(note: Int) {
        if (isNativeAvailable) runCatching { nativeCoreNoteOff(note) }
    }

    fun setDirectTransport(bpm: Float, playing: Boolean) {
        if (isNativeAvailable) runCatching { nativeCoreSetTransport(bpm, playing) }
    }

    fun captureDirectScene(slot: Int) {
        if (isNativeAvailable) runCatching { nativeCoreCaptureScene(slot) }
    }

    fun applyDirectSceneMorph(slotA: Int, slotB: Int, t: Float) {
        if (isNativeAvailable) runCatching { nativeCoreApplySceneMorph(slotA, slotB, t) }
    }

    private external fun nativeStartOboe(sampleRate: Int): Boolean
    private external fun nativeStopOboe()
    private external fun nativeWriteStereoBlock(left: FloatArray, right: FloatArray, frames: Int): Int
    private external fun nativeAvailableWriteFrames(): Int
    private external fun nativeGetCallbackCount(): Long
    private external fun nativeGetBackendInfo(): String
    private external fun nativeGetLatencyMs(): Float
    private external fun nativeGetXRunCount(): Int
    private external fun nativeGetFramesPerBurst(): Int
    private external fun nativeGetUnderrunCount(): Int
    private external fun nativeCoreSetDirectMode(enabled: Boolean)
    private external fun nativeCoreLoadPatchJson(json: String): Boolean
    private external fun nativeCoreSetParam(modIdx: Int, paramIdx: Int, value: Float)
    private external fun nativeCoreNoteOn(note: Int, velocity: Float)
    private external fun nativeCoreNoteOff(note: Int)
    private external fun nativeCoreSetTransport(bpm: Float, playing: Boolean)
    private external fun nativeCoreCaptureScene(slot: Int)
    private external fun nativeCoreApplySceneMorph(slotA: Int, slotB: Int, t: Float)

    private external fun nativeMixAddBlock(dst: FloatArray, src: FloatArray, gain: Float, count: Int)
    private external fun nativeSoftClip5VBlock(buf: FloatArray, count: Int)
    private external fun nativeZdfSvfBlock(
        inBuf: FloatArray,
        cutBuf: FloatArray,
        hasCut: Boolean,
        resBuf: FloatArray,
        hasRes: Boolean,
        lpOut: FloatArray,
        bpOut: FloatArray,
        hpOut: FloatArray,
        notchOut: FloatArray,
        state2: FloatArray,
        cutoff: Float,
        res: Float,
        cvAmt: Float,
        drive: Float,
        sampleRate: Float,
        count: Int
    )

    fun freeverbBlock(
        inL: FloatArray,
        inR: FloatArray,
        sizeCv: FloatArray,
        hasSizeCv: Boolean,
        outL: FloatArray,
        outR: FloatArray,
        combBuf: FloatArray,
        combPos: IntArray,
        combFilt: FloatArray,
        apBuf: FloatArray,
        apPos: IntArray,
        baseSize: Float,
        damp: Float,
        width: Float,
        mix: Float,
        count: Int
    ): Boolean {
        if (!isNativeAvailable || count <= 0) return false
        return try {
            nativeFreeverbBlock(
                inL, inR, sizeCv, hasSizeCv, outL, outR,
                combBuf, combPos, combFilt, apBuf, apPos,
                baseSize, damp, width, mix, count
            )
            true
        } catch (_: Throwable) {
            false
        }
    }

    private external fun nativeSupersawBlock(
        outL: FloatArray,
        outR: FloatArray,
        pitchBuf: FloatArray,
        hasPitch: Boolean,
        envBuf: FloatArray,
        phases: FloatArray,
        detuneTable: FloatArray,
        waves: Int,
        detune: Float,
        gain: Float,
        sampleRate: Float,
        count: Int
    )

    fun vcoVoiceBlock(
        pitchBuf: FloatArray,
        hasPitch: Boolean,
        fmBuf: FloatArray,
        hasFm: Boolean,
        pwmBuf: FloatArray,
        hasPwm: Boolean,
        syncBuf: FloatArray,
        hasSync: Boolean,
        outSin: FloatArray,
        outTri: FloatArray,
        outSaw: FloatArray,
        outPls: FloatArray,
        state3: FloatArray,
        baseSemiOffset: Float,
        fmAmt: Float,
        basePw: Float,
        pwmAmt: Float,
        driftAmt: Float,
        sampleRate: Float,
        count: Int
    ): Boolean {
        if (!isNativeAvailable || state3.size < 3 || count <= 0) return false
        return try {
            nativeVcoVoiceBlock(
                pitchBuf, hasPitch, fmBuf, hasFm, pwmBuf, hasPwm, syncBuf, hasSync,
                outSin, outTri, outSaw, outPls, state3,
                baseSemiOffset, fmAmt, basePw, pwmAmt, driftAmt, sampleRate, count
            )
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun stereoDelayBlock(
        inL: FloatArray,
        inR: FloatArray,
        timeCv: FloatArray,
        hasTimeCv: Boolean,
        fbCv: FloatArray,
        hasFbCv: Boolean,
        outL: FloatArray,
        outR: FloatArray,
        bufL: FloatArray,
        bufR: FloatArray,
        state5: FloatArray,
        baseTimeL: Float,
        baseTimeR: Float,
        baseFb: Float,
        pingPong: Float,
        dampHz: Float,
        mix: Float,
        syncedMs: Float,
        sampleRate: Float,
        count: Int
    ): Boolean {
        if (!isNativeAvailable || state5.size < 5 || count <= 0) return false
        return try {
            nativeStereoDelayBlock(
                inL, inR, timeCv, hasTimeCv, fbCv, hasFbCv,
                outL, outR, bufL, bufR, state5,
                baseTimeL, baseTimeR, baseFb, pingPong, dampHz, mix, syncedMs, sampleRate, count
            )
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun shimmerFdnBlock(
        inL: FloatArray,
        inR: FloatArray,
        shimCv: FloatArray,
        hasShimCv: Boolean,
        outL: FloatArray,
        outR: FloatArray,
        lineBuf: FloatArray,
        writeIdx: IntArray,
        svfState: FloatArray,
        shimmerBuf: FloatArray,
        scalarState: FloatArray,
        decay: Float,
        baseShim: Float,
        modAmt: Float,
        dampHz: Float,
        mix: Float,
        sampleRate: Float,
        count: Int
    ): Boolean {
        if (!isNativeAvailable || count <= 0) return false
        return try {
            nativeShimmerFdnBlock(
                inL, inR, shimCv, hasShimCv, outL, outR,
                lineBuf, writeIdx, svfState, shimmerBuf, scalarState,
                decay, baseShim, modAmt, dampHz, mix, sampleRate, count
            )
            true
        } catch (_: Throwable) {
            false
        }
    }

    private external fun nativeFreeverbBlock(
        inL: FloatArray,
        inR: FloatArray,
        sizeCv: FloatArray,
        hasSizeCv: Boolean,
        outL: FloatArray,
        outR: FloatArray,
        combBuf: FloatArray,
        combPos: IntArray,
        combFilt: FloatArray,
        apBuf: FloatArray,
        apPos: IntArray,
        baseSize: Float,
        damp: Float,
        width: Float,
        mix: Float,
        count: Int
    )

    private external fun nativeVcoVoiceBlock(
        pitchBuf: FloatArray,
        hasPitch: Boolean,
        fmBuf: FloatArray,
        hasFm: Boolean,
        pwmBuf: FloatArray,
        hasPwm: Boolean,
        syncBuf: FloatArray,
        hasSync: Boolean,
        outSin: FloatArray,
        outTri: FloatArray,
        outSaw: FloatArray,
        outPls: FloatArray,
        state3: FloatArray,
        baseSemiOffset: Float,
        fmAmt: Float,
        basePw: Float,
        pwmAmt: Float,
        driftAmt: Float,
        sampleRate: Float,
        count: Int
    )

    private external fun nativeStereoDelayBlock(
        inL: FloatArray,
        inR: FloatArray,
        timeCv: FloatArray,
        hasTimeCv: Boolean,
        fbCv: FloatArray,
        hasFbCv: Boolean,
        outL: FloatArray,
        outR: FloatArray,
        bufL: FloatArray,
        bufR: FloatArray,
        state5: FloatArray,
        baseTimeL: Float,
        baseTimeR: Float,
        baseFb: Float,
        pingPong: Float,
        dampHz: Float,
        mix: Float,
        syncedMs: Float,
        sampleRate: Float,
        count: Int
    )

    private external fun nativeShimmerFdnBlock(
        inL: FloatArray,
        inR: FloatArray,
        shimCv: FloatArray,
        hasShimCv: Boolean,
        outL: FloatArray,
        outR: FloatArray,
        lineBuf: FloatArray,
        writeIdx: IntArray,
        svfState: FloatArray,
        shimmerBuf: FloatArray,
        scalarState: FloatArray,
        decay: Float,
        baseShim: Float,
        modAmt: Float,
        dampHz: Float,
        mix: Float,
        sampleRate: Float,
        count: Int
    )
}
