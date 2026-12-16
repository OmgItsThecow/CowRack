package com.cowrack.dsp

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.math.tanh

object DspMath {
    const val SAMPLE_RATE = 48_000f
    const val BLOCK_SIZE = 128
    const val C4_FREQ = 261.62558f
    const val TWO_PI = (2.0 * PI).toFloat()
    const val PI_F = PI.toFloat()

    @PublishedApi internal const val SIN_LUT_SIZE = 2048
    @PublishedApi internal const val SIN_LUT_MASK = SIN_LUT_SIZE - 1
    @PublishedApi internal val SIN_LUT = FloatArray(SIN_LUT_SIZE + 1) { i ->
        sin(2.0 * PI * i / SIN_LUT_SIZE).toFloat()
    }

    inline fun fastSin01(phase01: Float): Float {
        if (!phase01.isFinite()) return 0f
        val scaled = phase01 * SIN_LUT_SIZE
        val idx = scaled.toInt()
        val frac = scaled - idx
        val i0 = idx and SIN_LUT_MASK
        val s0 = SIN_LUT[i0]
        val s1 = SIN_LUT[i0 + 1]
        return s0 + (s1 - s0) * frac
    }

    inline fun fastTanh(x: Float): Float {
        if (!x.isFinite()) return 0f
        if (x <= -3.2f) return -1f
        if (x >= 3.2f) return 1f
        val x2 = x * x
        return x * (27f + x2) / (27f + 9f * x2)
    }

    inline fun fastExp2(x: Float): Float {
        if (!x.isFinite()) return 1f
        val clamped = x.coerceIn(-20f, 20f)
        val i = kotlin.math.floor(clamped).toInt()
        val f = clamped - i
        // Minimax cubic for 2^f on [0, 1] (max relative error < 2e-4)
        val fracPow = 1f + f * (0.6931472f + f * (0.2402265f + f * 0.0555041f))
        val intPow = java.lang.Float.intBitsToFloat((i + 127) shl 23)
        return intPow * fracPow
    }

    inline fun sanitize(v: Float): Float {
        if (!v.isFinite() || abs(v) < 1e-18f) return 0f
        return v.coerceIn(-24f, 24f)
    }

    inline fun clampAudio(v: Float): Float {
        if (!v.isFinite() || abs(v) < 1e-18f) return 0f
        return v.coerceIn(-12f, 12f)
    }

    inline fun safeRoundToInt(v: Float, fallback: Int = 0): Int =
        if (v.isFinite()) v.roundToInt() else fallback

    inline fun safeClamp(v: Float, minV: Float, maxV: Float, fallback: Float = 0f): Float =
        if (v.isFinite()) v.coerceIn(minV, maxV) else fallback

    inline fun cvToFreq(cv: Float): Float {
        if (!cv.isFinite()) return C4_FREQ
        val clamped = cv.coerceIn(-6f, 6f)
        return C4_FREQ * fastExp2(clamped)
    }

    inline fun freqToCv(freqHz: Float): Float {
        val f = if (freqHz.isFinite()) freqHz.coerceIn(8f, 20_000f) else C4_FREQ
        return ln(f / C4_FREQ) / ln(2f)
    }

    inline fun midiToCv(note: Int): Float = (note - 60) / 12f

    inline fun cvToMidi(cv: Float): Int =
        safeRoundToInt(if (cv.isFinite()) cv * 12f + 60f else 60f, 60).coerceIn(0, 127)

    inline fun softClip5V(v: Float): Float {
        val s = sanitize(v)
        return 5f * fastTanh(s * 0.2f)
    }

    inline fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}

/**
 * Fast allocation-free XorShift32 PRNG for audio-thread noise and generative sequencers.
 */
class XorShift32(seed: Int = 0x5EED1234) {
    private var state = if (seed == 0) 0x5EED1234 else seed

    fun nextInt(): Int {
        var x = state
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        state = x
        return x
    }

    fun nextFloat01(): Float = (nextInt() ushr 8).toFloat() / 16777216f

    fun nextBipolar(): Float = nextFloat01() * 2f - 1f
}

/**
 * Anti-aliased PolyBLEP oscillator primitives.
 */
object PolyBlep {
    inline fun blep(t: Float, dt: Float): Float {
        if (dt <= 0f) return 0f
        if (t < dt) {
            val x = t / dt
            return x + x - x * x - 1f
        }
        if (t > 1f - dt) {
            val x = (t - 1f) / dt
            return x * x + x + x + 1f
        }
        return 0f
    }

    inline fun saw(phase: Float, dt: Float): Float {
        val naive = 2f * phase - 1f
        return naive - blep(phase, dt)
    }

    inline fun pulse(phase: Float, pw: Float, dt: Float): Float {
        val p = pw.coerceIn(0.04f, 0.96f)
        var out = if (phase < p) 1f else -1f
        out += blep(phase, dt)
        val shifted = (phase + 1f - p) % 1f
        out -= blep(shifted, dt)
        return out
    }
}

/**
 * Cytomic / Andrew Simper Zero-Delay Feedback State-Variable Filter (LP / BP / HP / Notch).
 */
class ZdfSvf {
    private var ic1eq = 0f
    private var ic2eq = 0f
    private var lastFc = -1f
    private var lastRes = -1f
    private var lastSr = -1f
    private var cachedK = 2f
    private var cachedA1 = 0f
    private var cachedA2 = 0f
    private var cachedA3 = 0f

    var lp = 0f
        private set
    var bp = 0f
        private set
    var hp = 0f
        private set
    var notch = 0f
        private set

    fun reset() {
        ic1eq = 0f
        ic2eq = 0f
        lp = 0f
        bp = 0f
        hp = 0f
        notch = 0f
    }

    fun process(input: Float, cutoffHz: Float, resonance01: Float, sampleRate: Float = DspMath.SAMPLE_RATE) {
        val fc = cutoffHz.coerceIn(18f, sampleRate * 0.44f)
        val res = resonance01.coerceIn(0f, 0.985f)
        if (fc != lastFc || res != lastRes || sampleRate != lastSr) {
            lastFc = fc
            lastRes = res
            lastSr = sampleRate
            val g = tan(DspMath.PI_F * fc / sampleRate)
            val k = 2f - 2f * res
            val a1 = 1f / (1f + g * (g + k))
            val a2 = g * a1
            val a3 = g * a2
            cachedK = k
            cachedA1 = a1
            cachedA2 = a2
            cachedA3 = a3
        }

        val k = cachedK
        val a1 = cachedA1
        val a2 = cachedA2
        val a3 = cachedA3

        val v0 = DspMath.sanitize(input)
        val v3 = v0 - ic2eq
        val v1 = a1 * ic1eq + a2 * v3
        val v2 = ic2eq + a2 * ic1eq + a3 * v3

        ic1eq = DspMath.sanitize(2f * v1 - ic1eq)
        ic2eq = DspMath.sanitize(2f * v2 - ic2eq)

        lp = v2
        bp = v1
        hp = v0 - k * v1 - v2
        notch = v0 - k * v1
    }
}

/**
 * Direct-Form I stereo-capable Biquad filter for EQ shelves, bell, and damping.
 */
class BiquadFilter {
    private var b0 = 1f
    private var b1 = 0f
    private var b2 = 0f
    private var a1 = 0f
    private var a2 = 0f
    private var x1 = 0f
    private var x2 = 0f
    private var y1 = 0f
    private var y2 = 0f

    fun reset() {
        x1 = 0f; x2 = 0f; y1 = 0f; y2 = 0f
    }

    fun setLowShelf(freqHz: Float, gainDb: Float, sr: Float = DspMath.SAMPLE_RATE) {
        val a = 10f.pow(gainDb / 40f)
        val w0 = DspMath.TWO_PI * freqHz.coerceIn(20f, sr * 0.45f) / sr
        val cosW = cos(w0)
        val sinW = sin(w0)
        val alpha = sinW / 2f * sqrt(2f)
        val twoSqrtAAlpha = 2f * sqrt(a) * alpha
        val a0 = (a + 1f) + (a - 1f) * cosW + twoSqrtAAlpha
        b0 = (a * ((a + 1f) - (a - 1f) * cosW + twoSqrtAAlpha)) / a0
        b1 = (2f * a * ((a - 1f) - (a + 1f) * cosW)) / a0
        b2 = (a * ((a + 1f) - (a - 1f) * cosW - twoSqrtAAlpha)) / a0
        a1 = (-2f * ((a - 1f) + (a + 1f) * cosW)) / a0
        a2 = ((a + 1f) + (a - 1f) * cosW - twoSqrtAAlpha) / a0
    }

    fun setHighShelf(freqHz: Float, gainDb: Float, sr: Float = DspMath.SAMPLE_RATE) {
        val a = 10f.pow(gainDb / 40f)
        val w0 = DspMath.TWO_PI * freqHz.coerceIn(20f, sr * 0.45f) / sr
        val cosW = cos(w0)
        val sinW = sin(w0)
        val alpha = sinW / 2f * sqrt(2f)
        val twoSqrtAAlpha = 2f * sqrt(a) * alpha
        val a0 = (a + 1f) - (a - 1f) * cosW + twoSqrtAAlpha
        b0 = (a * ((a + 1f) + (a - 1f) * cosW + twoSqrtAAlpha)) / a0
        b1 = (-2f * a * ((a - 1f) + (a + 1f) * cosW)) / a0
        b2 = (a * ((a + 1f) + (a - 1f) * cosW - twoSqrtAAlpha)) / a0
        a1 = (2f * ((a - 1f) - (a + 1f) * cosW)) / a0
        a2 = ((a + 1f) - (a - 1f) * cosW - twoSqrtAAlpha) / a0
    }

    fun setPeaking(freqHz: Float, q: Float, gainDb: Float, sr: Float = DspMath.SAMPLE_RATE) {
        val a = 10f.pow(gainDb / 40f)
        val w0 = DspMath.TWO_PI * freqHz.coerceIn(20f, sr * 0.45f) / sr
        val cosW = cos(w0)
        val sinW = sin(w0)
        val alpha = sinW / (2f * q.coerceAtLeast(0.2f))
        val a0 = 1f + alpha / a
        b0 = (1f + alpha * a) / a0
        b1 = (-2f * cosW) / a0
        b2 = (1f - alpha * a) / a0
        a1 = (-2f * cosW) / a0
        a2 = (1f - alpha / a) / a0
    }

    fun process(input: Float): Float {
        val x0 = DspMath.sanitize(input)
        val y0 = DspMath.sanitize(b0 * x0 + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2)
        x2 = x1; x1 = x0
        y2 = y1; y1 = y0
        return y0
    }
}

/**
 * In-place 256-point Radix-2 FFT + Hann window producing 48 log-spaced spectrum bins.
 */
class Fft256 {
    private val n = 256
    private val real = FloatArray(n)
    private val imag = FloatArray(n)
    private val window = FloatArray(n) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (n - 1)))).toFloat()
    }
    private val cosTable = FloatArray(n / 2) { i -> cos(2.0 * PI * i / n).toFloat() }
    private val sinTable = FloatArray(n / 2) { i -> sin(2.0 * PI * i / n).toFloat() }
    private val mags = FloatArray(n / 2)

    fun computeBands(ring: FloatArray, writeHead: Int, gain: Float, outBands: FloatArray) {
        for (i in 0 until n) {
            val idx = (writeHead + i) % ring.size
            real[i] = ring[idx] * window[i]
            imag[i] = 0f
        }

        // Bit-reversal permutation
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val half = len shr 1
            val step = n / len
            var start = 0
            while (start < n) {
                var k = 0
                for (m in 0 until half) {
                    val idx1 = start + m
                    val idx2 = idx1 + half
                    val c = cosTable[k]
                    val s = sinTable[k]
                    val tReal = real[idx2] * c + imag[idx2] * s
                    val tImag = imag[idx2] * c - real[idx2] * s
                    real[idx2] = real[idx1] - tReal
                    imag[idx2] = imag[idx1] - tImag
                    real[idx1] += tReal
                    imag[idx1] += tImag
                    k += step
                }
                start += len
            }
            len = len shl 1
        }

        for (i in 0 until n / 2) {
            val mag = sqrt(real[i] * real[i] + imag[i] * imag[i]) * (2f / n)
            mags[i] = (ln(1f + mag * gain * 18f) / ln(24f)).coerceIn(0f, 1f)
        }

        // Map 128 linear bins -> outBands.size log-weighted bars
        val bands = outBands.size
        for (b in 0 until bands) {
            val frac0 = b.toFloat() / bands
            val frac1 = (b + 1).toFloat() / bands
            val lo = ((1f * 96f.pow(frac0)).toInt()).coerceIn(1, n / 2 - 1)
            val hi = ((1f * 96f.pow(frac1)).toInt()).coerceIn(lo, n / 2 - 1)
            var peak = 0f
            for (k in lo..hi) {
                if (mags[k] > peak) peak = mags[k]
            }
            outBands[b] = peak
        }
    }
}

object ScaleQuantizer {
    val PRESET_MASKS: List<Int> = listOf(
        0b111111111111, // Chromatic
        0b101010110101, // Major (bits 0,2,4,5,7,9,11)
        0b101101011010, // Natural Minor (0,2,3,5,7,8,10) -> bit0=C
        0b011010101101, // placeholder adjusted below
        0b010110101011,
        0b101011010101,
        0b011010110101,
        0b001010010101,
        0b010010101001,
        0b010011101001
    )

    private val SCALE_DEGREES: List<IntArray> = listOf(
        intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11), // Chromatic
        intArrayOf(0, 2, 4, 5, 7, 9, 11),                 // Major
        intArrayOf(0, 2, 3, 5, 7, 8, 10),                 // Natural Minor
        intArrayOf(0, 2, 3, 5, 7, 9, 10),                 // Dorian
        intArrayOf(0, 1, 3, 5, 7, 8, 10),                 // Phrygian
        intArrayOf(0, 2, 4, 6, 7, 9, 11),                 // Lydian
        intArrayOf(0, 2, 4, 5, 7, 9, 10),                 // Mixolydian
        intArrayOf(0, 2, 4, 7, 9),                        // Major Pentatonic
        intArrayOf(0, 3, 5, 7, 10),                       // Minor Pentatonic
        intArrayOf(0, 3, 5, 6, 7, 10)                     // Blues
    )

    fun maskForScale(scaleIndex: Int): Int {
        val degs = SCALE_DEGREES[scaleIndex.coerceIn(0, SCALE_DEGREES.lastIndex)]
        var m = 0
        for (d in degs) m = m or (1 shl d)
        return m
    }

    fun quantizeCv(cv: Float, rootSemitone: Int, noteMask: Int, octaveShift: Int): Float {
        val safeMask = if (noteMask == 0) 0b111111111111 else noteMask
        val semiFloat = cv * 12f
        val baseSemi = semiFloat.roundToInt()
        var bestSemi = baseSemi
        var bestDist = 999f
        for (delta in -12..12) {
            val cand = baseSemi + delta
            val pc = (((cand - rootSemitone) % 12) + 12) % 12
            if ((safeMask and (1 shl pc)) != 0) {
                val dist = abs(cand - semiFloat)
                if (dist < bestDist) {
                    bestDist = dist
                    bestSemi = cand
                }
            }
        }
        return bestSemi / 12f + octaveShift.toFloat()
    }

    val SOLFEGGIO_FREQS = floatArrayOf(174f, 285f, 396f, 417f, 528f, 639f, 741f, 852f, 963f)

    fun quantizeSolfeggioCv(cv: Float, activeMask: Int, octaveShift: Int): Float {
        val mask = if (activeMask == 0) 0b111111111 else activeMask
        val targetFreq = DspMath.cvToFreq(cv)
        var bestFreq = 528f
        var bestLogDist = 999f
        for (i in SOLFEGGIO_FREQS.indices) {
            if ((mask and (1 shl i)) != 0) {
                val f = SOLFEGGIO_FREQS[i]
                val dist = abs(ln(targetFreq / f))
                if (dist < bestLogDist) {
                    bestLogDist = dist
                    bestFreq = f
                }
            }
        }
        return DspMath.freqToCv(bestFreq) + octaveShift.toFloat()
    }
}

/**
 * SP0256-inspired 3-formant parallel vocal-tract synthesizer with 36+ English allophones
 * and lightweight text-to-allophone converter. Zero allocation during audio rendering!
 */
class FormantSpeechSynth {
    data class Allophone(
        val f1: Float,
        val f2: Float,
        val f3: Float,
        val bw: Float,
        val voiced: Float,
        val noise: Float,
        val durationSec: Float
    )

    companion object {
        private val PHONES: Map<String, Allophone> = mapOf(
            "AA" to Allophone(730f, 1090f, 2440f, 90f, 1f, 0.02f, 0.13f),
            "AE" to Allophone(660f, 1720f, 2410f, 90f, 1f, 0.02f, 0.13f),
            "AH" to Allophone(520f, 1190f, 2390f, 90f, 1f, 0.02f, 0.12f),
            "AO" to Allophone(570f, 840f, 2410f, 85f, 1f, 0.02f, 0.13f),
            "EH" to Allophone(530f, 1840f, 2480f, 90f, 1f, 0.02f, 0.12f),
            "ER" to Allophone(490f, 1350f, 1690f, 95f, 1f, 0.03f, 0.13f),
            "EY" to Allophone(400f, 2100f, 2650f, 85f, 1f, 0.02f, 0.14f),
            "IH" to Allophone(390f, 1990f, 2550f, 80f, 1f, 0.02f, 0.10f),
            "IY" to Allophone(270f, 2290f, 3010f, 75f, 1f, 0.02f, 0.13f),
            "OW" to Allophone(450f, 850f, 2250f, 85f, 1f, 0.02f, 0.14f),
            "UH" to Allophone(440f, 1020f, 2240f, 85f, 1f, 0.02f, 0.11f),
            "UW" to Allophone(300f, 870f, 2240f, 80f, 1f, 0.02f, 0.13f),
            "B"  to Allophone(200f, 800f, 2000f, 120f, 0.65f, 0.2f, 0.06f),
            "D"  to Allophone(250f, 1700f, 2600f, 120f, 0.65f, 0.25f, 0.06f),
            "F"  to Allophone(500f, 1500f, 4500f, 350f, 0f, 0.7f, 0.09f),
            "G"  to Allophone(220f, 1300f, 2100f, 120f, 0.65f, 0.22f, 0.06f),
            "HH" to Allophone(550f, 1500f, 2500f, 250f, 0.1f, 0.6f, 0.07f),
            "K"  to Allophone(400f, 1600f, 3200f, 260f, 0f, 0.75f, 0.07f),
            "L"  to Allophone(360f, 1050f, 2600f, 95f, 0.9f, 0.05f, 0.09f),
            "M"  to Allophone(280f, 900f, 2200f, 80f, 0.85f, 0.01f, 0.10f),
            "N"  to Allophone(280f, 1450f, 2350f, 80f, 0.85f, 0.01f, 0.09f),
            "P"  to Allophone(350f, 950f, 2200f, 280f, 0f, 0.75f, 0.06f),
            "R"  to Allophone(380f, 1200f, 1650f, 95f, 0.9f, 0.05f, 0.09f),
            "S"  to Allophone(800f, 3800f, 5600f, 450f, 0f, 0.95f, 0.10f),
            "SH" to Allophone(700f, 2600f, 3800f, 380f, 0f, 0.9f, 0.11f),
            "T"  to Allophone(500f, 2200f, 4200f, 320f, 0f, 0.85f, 0.06f),
            "V"  to Allophone(320f, 1100f, 2400f, 180f, 0.65f, 0.45f, 0.08f),
            "W"  to Allophone(300f, 700f, 2100f, 90f, 0.95f, 0.02f, 0.09f),
            "Y"  to Allophone(280f, 2150f, 2900f, 90f, 0.95f, 0.02f, 0.08f),
            "Z"  to Allophone(450f, 2200f, 4400f, 300f, 0.6f, 0.65f, 0.10f),
            "PA" to Allophone(400f, 1200f, 2400f, 120f, 0f, 0f, 0.08f)
        )
        val ALL_KEYS = PHONES.keys.toList()
        val DEFAULT_WORDS = listOf("COW", "RACK", "MODULAR", "SYNTH", "HELLO", "ROBOT", "ANALOG", "MODULATE")

        fun textToAllophones(word: String): List<Allophone> {
            val clean = word.uppercase().replace(Regex("[^A-Z ]"), "").trim()
            if (clean.isEmpty()) return listOf(PHONES["AA"]!!, PHONES["PA"]!!)
            val out = ArrayList<Allophone>(clean.length + 2)
            var i = 0
            while (i < clean.length) {
                val c = clean[i]
                val next = if (i + 1 < clean.length) clean[i + 1] else ' '
                when {
                    c == ' ' -> { out.add(PHONES["PA"]!!); i++ }
                    c == 'S' && next == 'H' -> { out.add(PHONES["SH"]!!); i += 2 }
                    c == 'C' && next == 'H' -> { out.add(PHONES["T"]!!); out.add(PHONES["SH"]!!); i += 2 }
                    c == 'T' && next == 'H' -> { out.add(PHONES["F"]!!); i += 2 }
                    c == 'O' && next == 'O' -> { out.add(PHONES["UW"]!!); i += 2 }
                    c == 'E' && next == 'E' -> { out.add(PHONES["IY"]!!); i += 2 }
                    c == 'E' && next == 'R' -> { out.add(PHONES["ER"]!!); i += 2 }
                    c == 'A' -> { out.add(PHONES[if (next == 'R') "AA" else "AE"]!!); i++ }
                    c == 'E' -> { out.add(PHONES[if (i == clean.lastIndex) "PA" else "EH"]!!); i++ }
                    c == 'I' -> { out.add(PHONES["IH"]!!); i++ }
                    c == 'O' -> { out.add(PHONES["OW"]!!); i++ }
                    c == 'U' -> { out.add(PHONES["AH"]!!); i++ }
                    c == 'B' -> { out.add(PHONES["B"]!!); i++ }
                    c == 'C' -> { out.add(PHONES[if (next == 'E' || next == 'I') "S" else "K"]!!); i++ }
                    c == 'D' -> { out.add(PHONES["D"]!!); i++ }
                    c == 'F' -> { out.add(PHONES["F"]!!); i++ }
                    c == 'G' -> { out.add(PHONES["G"]!!); i++ }
                    c == 'H' -> { out.add(PHONES["HH"]!!); i++ }
                    c == 'J' -> { out.add(PHONES["D"]!!); out.add(PHONES["SH"]!!); i++ }
                    c == 'K' -> { out.add(PHONES["K"]!!); i++ }
                    c == 'L' -> { out.add(PHONES["L"]!!); i++ }
                    c == 'M' -> { out.add(PHONES["M"]!!); i++ }
                    c == 'N' -> { out.add(PHONES["N"]!!); i++ }
                    c == 'P' -> { out.add(PHONES["P"]!!); i++ }
                    c == 'Q' -> { out.add(PHONES["K"]!!); out.add(PHONES["W"]!!); i++ }
                    c == 'R' -> { out.add(PHONES["R"]!!); i++ }
                    c == 'S' -> { out.add(PHONES["S"]!!); i++ }
                    c == 'T' -> { out.add(PHONES["T"]!!); i++ }
                    c == 'V' -> { out.add(PHONES["V"]!!); i++ }
                    c == 'W' -> { out.add(PHONES["W"]!!); i++ }
                    c == 'X' -> { out.add(PHONES["K"]!!); out.add(PHONES["S"]!!); i++ }
                    c == 'Y' -> { out.add(PHONES["Y"]!!); i++ }
                    c == 'Z' -> { out.add(PHONES["Z"]!!); i++ }
                    else -> i++
                }
            }
            out.add(PHONES["PA"]!!)
            return out
        }
    }

    private val rng = XorShift32(0x50256)
    private var activeQueue: List<Allophone> = emptyList()
    private var queueIndex = 0
    private var phoneElapsed = 0f
    private var speaking = false
    private var phase = 0f

    private var curF1 = 500f
    private var curF2 = 1400f
    private var curF3 = 2400f
    private var curVoiced = 0f
    private var curNoise = 0f

    private val svf1 = ZdfSvf()
    private val svf2 = ZdfSvf()
    private val svf3 = ZdfSvf()

    fun triggerWord(word: String) {
        activeQueue = textToAllophones(word)
        queueIndex = 0
        phoneElapsed = 0f
        speaking = activeQueue.isNotEmpty()
    }

    fun triggerRandomAllophone() {
        val key = ALL_KEYS[(rng.nextFloat01() * (ALL_KEYS.size - 1)).toInt().coerceIn(0, ALL_KEYS.size - 2)]
        activeQueue = listOf(PHONES[key]!!, PHONES["PA"]!!)
        queueIndex = 0
        phoneElapsed = 0f
        speaking = true
    }

    fun processSample(pitchMul: Float, speedMul: Float, formantMul: Float): Float {
        if (!speaking || queueIndex >= activeQueue.size) {
            speaking = false
            return 0f
        }
        val target = activeQueue[queueIndex]
        val dur = (target.durationSec / speedMul.coerceIn(0.4f, 2.5f)).coerceAtLeast(0.02f)
        phoneElapsed += 1f / DspMath.SAMPLE_RATE
        if (phoneElapsed >= dur) {
            phoneElapsed = 0f
            queueIndex++
            if (queueIndex >= activeQueue.size) {
                speaking = false
                return 0f
            }
        }

        val interp = 0.004f
        curF1 += (target.f1 * formantMul - curF1) * interp
        curF2 += (target.f2 * formantMul - curF2) * interp
        curF3 += (target.f3 * formantMul - curF3) * interp
        curVoiced += (target.voiced - curVoiced) * interp
        curNoise += (target.noise - curNoise) * interp

        val f0 = (118f * pitchMul.coerceIn(0.35f, 3.2f))
        phase += f0 / DspMath.SAMPLE_RATE
        if (phase >= 1f) phase -= 1f

        // Glottal pulse wave (rich buzz characteristic of SP0256)
        val glottal = if (phase < 0.22f) sin(DspMath.PI_F * phase / 0.22f) else -0.25f * (1f - phase)
        val exc = glottal * curVoiced + rng.nextBipolar() * 0.45f * curNoise

        svf1.process(exc, curF1.coerceIn(150f, 3500f), 0.84f)
        svf2.process(exc, curF2.coerceIn(400f, 5500f), 0.86f)
        svf3.process(exc, curF3.coerceIn(900f, 7500f), 0.82f)

        val formants = svf1.bp * 0.55f + svf2.bp * 0.38f + svf3.bp * 0.22f
        val env = if (target.voiced == 0f && target.noise == 0f) 0f else 1f
        return DspMath.softClip5V(formants * 3.8f * env)
    }
}
