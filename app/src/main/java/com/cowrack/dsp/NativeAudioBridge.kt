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
        if (isNativeAvailable) nativeStartOboe(sampleRate) else false

    fun stopOboe() {
        if (isNativeAvailable) nativeStopOboe()
    }

    fun writeStereoBlock(left: FloatArray, right: FloatArray, frames: Int): Int =
        if (isNativeAvailable) nativeWriteStereoBlock(left, right, frames) else 0

    fun availableWriteFrames(): Int =
        if (isNativeAvailable) nativeAvailableWriteFrames() else 0

    fun backendInfo(): String =
        if (isNativeAvailable) nativeGetBackendInfo() else "AudioTrack 48kHz"

    fun latencyMs(): Float =
        if (isNativeAvailable) nativeGetLatencyMs() else 10.7f

    fun xRunCount(): Int =
        if (isNativeAvailable) nativeGetXRunCount() else 0

    fun mixAddBlock(dst: FloatArray, src: FloatArray, gain: Float, count: Int) {
        if (isNativeAvailable) {
            nativeMixAddBlock(dst, src, gain, count)
        } else {
            for (i in 0 until count) dst[i] += src[i] * gain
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
        if (!isNativeAvailable) return false
        nativeZdfSvfBlock(
            inBuf, cutBuf, hasCut, resBuf, hasRes,
            lpOut, bpOut, hpOut, notchOut, state2,
            cutoff, res, cvAmt, drive, sampleRate, count
        )
        return true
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
        if (!isNativeAvailable) return false
        nativeSupersawBlock(
            outL, outR, pitchBuf, hasPitch, envBuf,
            phases, detuneTable, waves, detune, gain, sampleRate, count
        )
        return true
    }

    private external fun nativeStartOboe(sampleRate: Int): Boolean
    private external fun nativeStopOboe()
    private external fun nativeWriteStereoBlock(left: FloatArray, right: FloatArray, frames: Int): Int
    private external fun nativeAvailableWriteFrames(): Int
    private external fun nativeGetBackendInfo(): String
    private external fun nativeGetLatencyMs(): Float
    private external fun nativeGetXRunCount(): Int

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
}
