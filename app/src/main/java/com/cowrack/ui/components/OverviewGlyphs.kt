package com.cowrack.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.cowrack.model.ModuleCategory
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Overview-mode illustrations. Each module gets a glyph that depicts the audio/signal
 * behaviour it performs (waveform shape, filter curve, envelope, echo taps, ...) rather
 * than a generic category icon.
 */
internal fun DrawScope.drawOverviewGlyph(
    code: String,
    category: ModuleCategory,
    accent: Color,
    ink: Color,
    alpha: Float
) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val cy = h / 2f
    val a = accent.copy(alpha = alpha)
    val k = ink.copy(alpha = alpha)
    val dim = Color(0xFF2D3A4E).copy(alpha = alpha)
    val white = Color.White.copy(alpha = alpha * 0.9f)
    val tau = (2 * PI).toFloat()

    fun line(p: Path, col: Color = a, thick: Float = 8f) {
        drawPath(p, k, style = Stroke(width = thick + 7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(p, col, style = Stroke(width = thick, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    fun fn(steps: Int = 60, f: (Float) -> Float): Path {
        val p = Path()
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val x = t * w
            val y = cy - f(t) * h * 0.38f
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        return p
    }
    fun poly(vararg pts: Pair<Float, Float>): Path {
        val p = Path()
        pts.forEachIndexed { i, (x, y) -> if (i == 0) p.moveTo(x * w, y * h) else p.lineTo(x * w, y * h) }
        return p
    }
    fun box(x: Float, y: Float, bw: Float, bh: Float, col: Color, r: Float = 8f) {
        drawRoundRect(col, Offset(x, y), Size(bw, bh), CornerRadius(r, r))
        drawRoundRect(k, Offset(x, y), Size(bw, bh), CornerRadius(r, r), style = Stroke(4f))
    }
    fun dot(x: Float, y: Float, rad: Float, col: Color = a) {
        drawCircle(k, rad + 3f, Offset(x, y)); drawCircle(col, rad, Offset(x, y))
    }
    fun saw(t: Float, cycles: Float) = 2f * ((t * cycles) % 1f) - 1f
    fun sq(t: Float, cycles: Float) = if ((t * cycles) % 1f < 0.5f) 1f else -1f
    fun tri(t: Float, cycles: Float) = 1f - 4f * abs(((t * cycles) % 1f) - 0.5f)
    fun noise(i: Int): Float {
        var s = i * 374761393 + 668265263
        s = (s xor (s ushr 13)) * 1274126177
        return ((s xor (s ushr 16)) and 0xFFFF) / 32768f - 1f
    }
    fun bars(vals: List<Float>, col: Color = a) {
        val gap = w * 0.06f
        val bw = (w - gap * (vals.size - 1)) / vals.size
        vals.forEachIndexed { i, v -> box(i * (bw + gap), h - h * v, bw, h * v, col, 6f) }
    }
    fun grid(cols: Int, rows: Int, lit: (Int, Int) -> Boolean) {
        val gap = min(w, h) * 0.07f
        val pw = (w - gap * (cols - 1)) / cols
        val ph = (h - gap * (rows - 1)) / rows
        for (r in 0 until rows) for (c in 0 until cols)
            box(c * (pw + gap), r * (ph + gap), pw, ph, if (lit(r, c)) a else dim, 8f)
    }
    fun curve(f: (Float) -> Float, col: Color = a, steps: Int = 60) = line(fn(steps, f), col)
    fun ring(r: Float, col: Color = a, thick: Float = 8f) {
        drawCircle(k, r, Offset(cx, cy), style = Stroke(thick + 7f))
        drawCircle(col, r, Offset(cx, cy), style = Stroke(thick))
    }
    val r = min(w, h) * 0.3f

    when (code) {
        // ---- Oscillators: draw the actual waveform ----
        "VCO" -> curve({ saw(it, 2.5f) }, steps = 200)
        "SIN" -> curve({ sin(it * tau * 2f) })
        "WT:VCO" -> {
            // morphing wavetable: three stacked slices from sine toward saw
            for (j in 0..2) {
                val m = j / 2f
                val p = Path()
                for (i in 0..60) {
                    val t = i / 60f
                    val v = (1f - m) * sin(t * tau * 1.5f) + m * saw(t, 1.5f)
                    val x = t * w * 0.8f + j * w * 0.1f
                    val y = h * (0.2f + 0.3f * j) - v * h * 0.12f
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                line(p, if (j == 2) a else dim, 6f)
            }
        }
        "SUPERSAW", "UNISON" -> {
            val n = if (code == "SUPERSAW") 5 else 3
            for (j in 0 until n) {
                val det = 1.8f + (j - n / 2) * 0.12f
                val p = fn(200) { saw(it, det) * 0.8f }
                drawPath(p, if (j == n / 2) a else a.copy(alpha = alpha * 0.45f), style = Stroke(6f, cap = StrokeCap.Round))
            }
        }
        "FM:OP" -> curve({ sin(it * tau * 2f + 3.2f * sin(it * tau * 6f)) }, steps = 200)
        "NOISE" -> curve({ noise((it * 90).toInt()) * 0.9f }, steps = 90)
        "PAD" -> {
            val env = { t: Float -> sin(t * PI.toFloat()).coerceAtLeast(0f) }
            val top = fn(80) { env(it) * (0.8f + 0.15f * sin(it * tau * 5f)) }
            line(top, a, 7f)
            line(fn(80) { -env(it) * (0.8f + 0.15f * sin(it * tau * 5f + 1f)) }, a.copy(alpha = alpha * 0.6f), 7f)
        }
        "DTMF" -> grid(3, 4) { rr, cc -> (rr + cc) % 3 == 0 }
        "MIC" -> {
            box(cx - r * 0.45f, cy - r * 1.3f, r * 0.9f, r * 1.5f, a, r * 0.45f)
            line(poly(0.3f to 0.55f, 0.3f to 0.65f, 0.5f to 0.78f, 0.7f to 0.65f, 0.7f to 0.55f), a, 6f)
            line(poly(0.5f to 0.78f, 0.5f to 0.95f), a, 6f)
        }
        "SAMPLER" -> {
            val n = 16
            for (i in 0 until n) {
                val amp = (abs(sin(i * 0.55f)) * 0.7f + 0.2f) * h * 0.45f
                val x = (i + 0.5f) / n * w
                drawLine(k, Offset(x, cy - amp), Offset(x, cy + amp), 13f, StrokeCap.Round)
                drawLine(a, Offset(x, cy - amp), Offset(x, cy + amp), 7f, StrokeCap.Round)
            }
        }
        "SPEECH" -> {
            // mouth with formant bands
            val mouth = Path().apply {
                moveTo(w * 0.1f, cy); quadraticBezierTo(cx, cy - h * 0.45f, w * 0.9f, cy)
                quadraticBezierTo(cx, cy + h * 0.45f, w * 0.1f, cy)
            }
            line(mouth, a)
            for (j in -1..1) drawLine(k, Offset(w * 0.3f, cy + j * h * 0.12f), Offset(w * 0.7f, cy + j * h * 0.12f), 6f, StrokeCap.Round)
        }
        "TAPE" -> {
            val rr = min(w * 0.22f, h * 0.38f)
            for (s in listOf(0.27f, 0.73f)) {
                drawCircle(k, rr + 4f, Offset(w * s, cy)); drawCircle(a, rr, Offset(w * s, cy))
                drawCircle(k, rr * 0.35f, Offset(w * s, cy)); drawCircle(white, rr * 0.2f, Offset(w * s, cy))
            }
            line(poly(0.27f to 0.5f + 0.0f, 0.5f to 0.88f, 0.73f to 0.5f), white, 4f)
        }
        "RADIO" -> {
            for (j in 1..3) {
                val rr = j * r * 0.55f
                drawArc(k, -50f, 100f, false, Offset(w * 0.3f - rr, cy - rr), Size(rr * 2, rr * 2), style = Stroke(14f, cap = StrokeCap.Round))
                drawArc(a, -50f, 100f, false, Offset(w * 0.3f - rr, cy - rr), Size(rr * 2, rr * 2), style = Stroke(7f, cap = StrokeCap.Round))
            }
            dot(w * 0.3f, cy, r * 0.2f, white)
        }
        "DRUM:VOICE" -> {
            // kick: drum head plus pitch-drop sweep
            drawCircle(k, r + 6f, Offset(cx, cy)); drawCircle(a, r, Offset(cx, cy))
            drawCircle(white, r * 0.7f, Offset(cx, cy)); drawCircle(k, r * 0.7f, Offset(cx, cy), style = Stroke(5f))
            for (j in 1..2) drawCircle(a.copy(alpha = alpha * (0.6f - j * 0.2f)), r + j * r * 0.35f, Offset(cx, cy), style = Stroke(6f))
        }
        "PLUCK" -> {
            // plucked string ringing down
            curve({ sin(it * tau * 7f) * (1f - it) * 1.1f }, steps = 160)
            drawLine(k.copy(alpha = alpha * 0.5f), Offset(0f, cy), Offset(w, cy), 3f)
        }

        // ---- Clocks & logic ----
        "CLOCK" -> curve({ sq(it, 4f) * 0.8f }, steps = 400)
        "BINARY" -> {
            val top = fn(400) { sq(it, 8f) * 0.25f - 0.55f }
            val bot = fn(400) { sq(it, 2f) * 0.25f + 0.55f }
            line(top, a, 6f); line(bot, a, 6f)
        }
        "CHANCE" -> {
            val s = min(w, h) * 0.8f
            box(cx - s / 2, cy - s / 2, s, s, a, 18f)
            for ((dx, dy) in listOf(-1f to -1f, 1f to -1f, 0f to 0f, -1f to 1f, 1f to 1f))
                dot(cx + dx * s * 0.25f, cy + dy * s * 0.25f, s * 0.07f, white)
        }
        "LOGIC" -> {
            val gate = Path().apply {
                moveTo(w * 0.25f, h * 0.15f); lineTo(w * 0.5f, h * 0.15f)
                arcTo(androidx.compose.ui.geometry.Rect(w * 0.25f, h * 0.15f, w * 0.85f, h * 0.85f), -90f, 180f, false)
                lineTo(w * 0.25f, h * 0.85f); close()
            }
            drawPath(gate, a); drawPath(gate, k, style = Stroke(5f))
            drawLine(k, Offset(0f, h * 0.35f), Offset(w * 0.25f, h * 0.35f), 6f, StrokeCap.Round)
            drawLine(k, Offset(0f, h * 0.65f), Offset(w * 0.25f, h * 0.65f), 6f, StrokeCap.Round)
            drawLine(k, Offset(w * 0.85f, cy), Offset(w, cy), 6f, StrokeCap.Round)
        }
        "EUCLID" -> {
            ring(r, dim, 5f)
            val n = 8
            val hits = setOf(0, 3, 6)
            for (i in 0 until n) {
                val ang = i * tau / n - PI.toFloat() / 2
                dot(cx + cos(ang) * r, cy + sin(ang) * r, r * 0.17f, if (i in hits) a else dim)
            }
        }

        // ---- Sequencers ----
        "SEQ:STEP", "SEQ:TECH", "SEQ:TWEAK", "SEQ:FISH", "SEQ:LOTTO" ->
            bars(listOf(0.35f, 0.7f, 0.5f, 0.95f, 0.6f, 0.4f))
        "SEQ:RAND" -> bars(List(6) { 0.25f + 0.7f * abs(noise(it + 3)) })
        "SEQ:DRUM" -> grid(4, 3) { rr, cc -> when (rr) { 0 -> cc % 2 == 0; 1 -> cc == 1 || cc == 3; else -> true } }
        "SEQ:GRID" -> grid(4, 4) { rr, cc -> (rr * 3 + cc * 5) % 4 == 0 }
        "SEQ:CHORD" -> {
            for (c in 0..2) for (rw in 0..2) if ((c + rw) % 2 == 0 || rw == 1)
                dot(w * (0.2f + 0.3f * c), h * (0.2f + 0.3f * rw), min(w, h) * 0.09f)
        }
        "SEQ:ROLL" -> {
            val notes = listOf(Triple(0.0f, 0.15f, 0.6f), Triple(0.25f, 0.45f, 0.35f), Triple(0.55f, 0.35f, 0.7f), Triple(0.3f, 0.25f, 0.15f))
            notes.forEach { (x, wd, y) -> box(x * w, y * h, wd * w + w * 0.1f, h * 0.15f, a, 6f) }
        }

        // ---- Utilities: depict the transfer behaviour ----
        "VCF" -> {
            // low-pass magnitude with resonant peak
            val p = fn(100) { t -> if (t < 0.5f) 0.35f + 0.45f * kotlin.math.exp(-((t - 0.5f) * 25f) * ((t - 0.5f) * 25f)) else 0.35f - (t - 0.5f) * 3f }
            line(p)
        }
        "VCA" -> {
            drawPath(poly(0.1f to 0.15f, 0.9f to 0.5f, 0.1f to 0.85f).also { it.close() }, a)
            drawPath(poly(0.1f to 0.15f, 0.9f to 0.5f, 0.1f to 0.85f).also { it.close() }, k, style = Stroke(5f, join = StrokeJoin.Round))
        }
        "ENV" -> line(poly(0f to 0.9f, 0.2f to 0.1f, 0.4f to 0.45f, 0.7f to 0.45f, 1f to 0.9f))
        "LFO" -> curve({ tri(it, 1.5f) }, steps = 120)
        "ATT" -> {
            line(poly(0f to 0.85f, 1f to 0.15f), dim)
            line(poly(0f to 0.85f, 1f to 0.55f), a)
        }
        "FLW" -> {
            curve({ sin(it * tau * 9f) * (0.2f + 0.7f * sin(it * PI.toFloat())) }, a.copy(alpha = alpha * 0.55f), 200)
            line(fn(60) { (0.2f + 0.7f * sin(it * PI.toFloat())) }, white, 5f)
        }
        "HOLD" -> {
            val p = Path()
            val lv = listOf(0.3f, -0.5f, 0.6f, -0.1f, 0.8f)
            lv.forEachIndexed { i, v ->
                val x0 = i / 5f * w; val x1 = (i + 1) / 5f * w; val y = cy - v * h * 0.38f
                if (i == 0) p.moveTo(x0, y) else p.lineTo(x0, y)
                p.lineTo(x1, y)
            }
            line(p)
        }
        "MUX" -> {
            for (j in 0..2) line(poly(0f to 0.2f + 0.3f * j, 0.55f to 0.5f), if (j == 1) a else dim, 6f)
            line(poly(0.55f to 0.5f, 1f to 0.5f), a)
        }
        "SPL" -> {
            line(poly(0f to 0.5f, 0.45f to 0.5f), a)
            line(poly(0.45f to 0.5f, 1f to 0.2f), a, 6f); line(poly(0.45f to 0.5f, 1f to 0.8f), a, 6f)
        }
        "LIM" -> {
            curve({ (sin(it * tau * 2f) * 1.6f).coerceIn(-0.6f, 0.6f) }, a, 120)
            drawLine(white, Offset(0f, cy - h * 0.38f * 0.6f), Offset(w, cy - h * 0.38f * 0.6f), 4f)
            drawLine(white, Offset(0f, cy + h * 0.38f * 0.6f), Offset(w, cy + h * 0.38f * 0.6f), 4f)
        }
        "QUANT" -> {
            val p = Path()
            for (i in 0..4) {
                val y = h * (0.85f - i * 0.17f)
                if (i == 0) p.moveTo(0f, y) else p.lineTo(i * 0.2f * w, y)
                p.lineTo((i + 1) * 0.2f * w, y)
            }
            line(p); line(poly(0f to 0.85f, 1f to 0.17f), dim, 4f)
        }
        "SLW" -> line(Path().apply {
            moveTo(0f, h * 0.8f); lineTo(w * 0.2f, h * 0.8f)
            cubicTo(w * 0.45f, h * 0.8f, w * 0.35f, h * 0.2f, w * 0.6f, h * 0.2f); lineTo(w, h * 0.2f)
        })
        "TRANS" -> {
            line(poly(0.5f to 0.9f, 0.5f to 0.15f), a); line(poly(0.25f to 0.4f, 0.5f to 0.15f, 0.75f to 0.4f), a)
        }
        "MATHS" -> {
            line(poly(0.1f to 0.3f, 0.5f to 0.3f), a); line(poly(0.3f to 0.1f, 0.3f to 0.5f), a)
            line(poly(0.55f to 0.8f, 0.95f to 0.8f), white)
        }
        "SOL" -> { // solo/mute style cutout
            dot(cx, cy, r, a); dot(cx, cy, r * 0.4f, white)
        }

        // ---- Effects ----
        "FX:BIT" -> {
            val p = Path()
            val n = 14
            for (i in 0 until n) {
                val v = (kotlin.math.round(sin(i.toFloat() / n * tau * 2f) * 3f) / 3f)
                val y = cy - v * h * 0.38f
                val x0 = i.toFloat() / n * w; val x1 = (i + 1f) / n * w
                if (i == 0) p.moveTo(x0, y) else p.lineTo(x0, y)
                p.lineTo(x1, y)
            }
            line(p)
        }
        "FX:DIST" -> curve({ (sin(it * tau * 2f) * 3f).coerceIn(-0.8f, 0.8f) * 1f }, a, 160)
        "FX:DLY1" -> bars(listOf(1f, 0.0f, 0.7f, 0.0f, 0.45f, 0.0f, 0.25f).map { if (it == 0f) 0.04f else it })
        "FX:GRAIN" -> {
            for (i in 0 until 18) dot(w * (0.5f + noise(i) * 0.45f), h * (0.5f + noise(i + 50) * 0.42f), min(w, h) * (0.04f + 0.04f * abs(noise(i + 99))))
        }
        "FX:PHASE" -> {
            curve({ sin(it * tau * 2f) * 0.8f }, a.copy(alpha = alpha * 0.55f))
            curve({ sin(it * tau * 2f + 1.6f) * 0.8f }, a)
        }
        "FX:RVB1", "FX:RVB2" -> {
            val n = if (code == "FX:RVB1") 8 else 16
            for (i in 0 until n) {
                val x = w * (0.05f + 0.9f * i / n)
                val amp = (1f - i.toFloat() / n) * (0.5f + 0.5f * abs(noise(i)))
                drawLine(k, Offset(x, cy - amp * h * 0.45f), Offset(x, cy + amp * h * 0.45f), 12f, StrokeCap.Round)
                drawLine(a, Offset(x, cy - amp * h * 0.45f), Offset(x, cy + amp * h * 0.45f), 6f, StrokeCap.Round)
            }
        }
        "FX:VINYL" -> {
            drawCircle(k, r * 1.3f + 4f, Offset(cx, cy)); drawCircle(Color(0xFF111820).copy(alpha = alpha), r * 1.3f, Offset(cx, cy))
            drawCircle(a, r * 0.45f, Offset(cx, cy)); drawCircle(k, r * 0.08f, Offset(cx, cy))
            drawCircle(dim, r, Offset(cx, cy), style = Stroke(3f)); drawCircle(dim, r * 0.75f, Offset(cx, cy), style = Stroke(3f))
        }
        "EQ:COMP" -> {
            line(poly(0f to 0.9f, 0.5f to 0.5f, 1f to 0.35f), a)
            line(poly(0f to 0.9f, 1f to 0.1f), dim, 4f)
        }

        // ---- Mixers ----
        "ADD" -> { line(poly(0.15f to 0.5f, 0.85f to 0.5f)); line(poly(0.5f to 0.15f, 0.5f to 0.85f)) }
        "FADE" -> { line(poly(0.05f to 0.9f, 0.95f to 0.1f), a); line(poly(0.05f to 0.1f, 0.95f to 0.9f), dim) }
        "MIX:4", "MIX:HEX" -> {
            val n = if (code == "MIX:4") 4 else 6
            val lv = listOf(0.7f, 0.4f, 0.85f, 0.55f, 0.3f, 0.65f)
            for (i in 0 until n) {
                val x = (i + 0.5f) / n * w
                drawLine(k, Offset(x, h * 0.05f), Offset(x, h * 0.95f), 10f, StrokeCap.Round)
                box(x - w * 0.06f, h * (0.9f - lv[i] * 0.8f), w * 0.12f, h * 0.14f, a, 4f)
            }
        }
        "LABEL" -> {
            for (j in 0..2) line(poly(0.1f to 0.2f + 0.3f * j, (if (j == 2) 0.55f else 0.9f) to 0.2f + 0.3f * j), if (j == 0) a else dim, 7f)
        }

        // ---- Meters ----
        "SCOPE" -> {
            for (j in 1..3) drawLine(dim, Offset(0f, h * j / 4f), Offset(w, h * j / 4f), 2f)
            for (j in 1..3) drawLine(dim, Offset(w * j / 4f, 0f), Offset(w * j / 4f, h), 2f)
            curve({ sin(it * tau * 2f) * 0.75f }, a, 120)
        }
        "SPECTRUM" -> bars(listOf(0.9f, 0.7f, 0.55f, 0.6f, 0.35f, 0.2f, 0.12f))

        // ---- IO ----
        "OUT" -> {
            val sp = poly(0.1f to 0.35f, 0.3f to 0.35f, 0.5f to 0.15f, 0.5f to 0.85f, 0.3f to 0.65f, 0.1f to 0.65f).also { it.close() }
            drawPath(sp, a); drawPath(sp, k, style = Stroke(5f, join = StrokeJoin.Round))
            for (j in 1..2) {
                drawArc(k, -45f, 90f, false, Offset(w * 0.5f - r * 0.3f * j + w * 0.05f, cy - r * 0.5f * j), Size(r * j, r * j), style = Stroke(13f, cap = StrokeCap.Round))
                drawArc(a, -45f, 90f, false, Offset(w * 0.5f - r * 0.3f * j + w * 0.05f, cy - r * 0.5f * j), Size(r * j, r * j), style = Stroke(7f, cap = StrokeCap.Round))
            }
        }
        "MIDI", "MIDI:POLY" -> {
            ring(r, a, 7f)
            for (i in 0 until 5) {
                val ang = PI.toFloat() * (1.15f + 0.175f * i)
                dot(cx + cos(ang) * r * 0.6f, cy + sin(ang) * r * 0.6f, r * 0.11f, white)
            }
            if (code == "MIDI:POLY") dot(cx, cy + r * 0.3f, r * 0.11f, white)
        }
        "KEYBD:1", "KEYBD:2", "INKEYS" -> {
            val n = 5
            val kw = w / n
            for (i in 0 until n) box(i * kw, h * 0.1f, kw, h * 0.8f, white, 4f)
            for (i in listOf(0, 1, 3)) box((i + 0.65f) * kw, h * 0.1f, kw * 0.7f, h * 0.5f, k, 4f)
        }
        "TOUCH" -> { ring(r * 0.4f, white, 5f); ring(r * 0.8f, a, 6f) }
        "BTNS" -> grid(3, 2) { rr, cc -> (rr + cc) % 2 == 0 }
        "KNOBS" -> {
            drawCircle(k, r + 6f, Offset(cx, cy)); drawCircle(a, r, Offset(cx, cy))
            drawLine(k, Offset(cx, cy), Offset(cx + r * 0.6f, cy - r * 0.6f), 8f, StrokeCap.Round)
        }
        "NOTES" -> {
            dot(w * 0.35f, h * 0.75f, r * 0.35f, a)
            line(poly(0.35f to 0.75f, 0.35f to 0.15f, 0.7f to 0.25f), a, 6f)
        }

        else -> when (category) {
            ModuleCategory.SOURCES, ModuleCategory.SYNTHS -> curve({ sin(it * tau * 2f) })
            ModuleCategory.METERS -> bars(listOf(0.9f, 0.7f, 0.55f, 0.35f))
            ModuleCategory.MIXERS -> bars(listOf(0.5f, 0.8f, 0.6f, 0.9f))
            ModuleCategory.SEQUENCERS -> grid(4, 3) { rr, cc -> (rr + cc) % 2 == 0 }
            else -> {
                drawCircle(k, r + 6f, Offset(cx, cy)); drawCircle(a, r, Offset(cx, cy))
                drawLine(k, Offset(cx, cy), Offset(cx + r * 0.6f, cy - r * 0.6f), 8f, StrokeCap.Round)
            }
        }
    }
}
