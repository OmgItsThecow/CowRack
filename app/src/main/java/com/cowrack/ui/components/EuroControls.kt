package com.cowrack.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cowrack.model.ParamSpec
import com.cowrack.model.PortDirection
import com.cowrack.model.PortRef
import com.cowrack.model.PortSpec
import com.cowrack.ui.theme.CowRackColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private fun safeRound(v: Float, fallback: Int = 0): Int =
    if (v.isFinite()) v.roundToInt() else fallback

fun formatParamValue(spec: ParamSpec, value: Float): String {
    val safeVal = if (value.isFinite()) value else spec.defaultValue
    if (spec.steppedLabels.isNotEmpty()) {
        val idx = safeRound(safeVal - spec.min).coerceIn(0, spec.steppedLabels.lastIndex)
        return spec.steppedLabels[idx]
    }
    return when {
        spec.unit == "Hz" && safeVal >= 1000f -> "${String.format("%.1f", safeVal / 1000f)}k"
        spec.unit == "Hz" -> "${safeRound(safeVal)}Hz"
        spec.unit == "ms" -> "${safeRound(safeVal)}ms"
        spec.unit == "bpm" -> "${safeRound(safeVal)}"
        spec.unit == "midi" -> {
            val names = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
            val m = safeRound(safeVal, 60).coerceIn(0, 127)
            "${names[m % 12]}${m / 12 - 1}"
        }
        spec.unit == "st" || spec.unit == "oct" || spec.unit == "bit" -> "${safeRound(safeVal)}${spec.unit}"
        spec.max - spec.min >= 10f -> "${safeRound(safeVal)}${spec.unit}"
        else -> "${String.format("%.2f", safeVal)}${spec.unit}"
    }
}

private fun valueToNorm(spec: ParamSpec, value: Float): Float {
    val safeVal = if (value.isFinite()) value else spec.defaultValue
    val v = safeVal.coerceIn(spec.min, spec.max)
    return if (spec.logarithmic && spec.min > 0f && spec.max > spec.min) {
        (ln(v / spec.min) / ln(spec.max / spec.min)).let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0f }
    } else {
        ((v - spec.min) / (spec.max - spec.min).coerceAtLeast(1e-6f)).let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0f }
    }
}

private fun normToValue(spec: ParamSpec, norm: Float): Float {
    val t = if (norm.isFinite()) norm.coerceIn(0f, 1f) else 0f
    val raw = if (spec.logarithmic && spec.min > 0f && spec.max > spec.min) {
        spec.min * (spec.max / spec.min).pow(t)
    } else {
        spec.min + (spec.max - spec.min) * t
    }
    val finiteRaw = if (raw.isFinite()) raw else spec.defaultValue
    return if (spec.steppedLabels.isNotEmpty()) {
        safeRound(finiteRaw).toFloat().coerceIn(spec.min, spec.max)
    } else finiteRaw
}

@Composable
fun EuroKnob(
    spec: ParamSpec,
    value: Float,
    accentColor: Color,
    isMidiLearning: Boolean = false,
    hasMidiBinding: Boolean = false,
    size: Dp = 40.dp,
    onValueChange: (Float) -> Unit,
    onResetDefault: () -> Unit,
    onLongPressMidiLearn: () -> Unit
) {
    val latestValue by rememberUpdatedState(value)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestOnReset by rememberUpdatedState(onResetDefault)
    val latestOnLearn by rememberUpdatedState(onLongPressMidiLearn)
    var dragNorm by remember { mutableFloatStateOf(valueToNorm(spec, value)) }
    var dragging by remember { mutableStateOf(false) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(size + 12.dp)
    ) {
        Text(
            text = spec.label,
            color = if (isMidiLearning) CowRackColors.Amber else CowRackColors.TextSecondary,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Clip,
            letterSpacing = 0.4.sp
        )
        val learnScope = rememberCoroutineScope()
        var learnJob by remember { mutableStateOf<Job?>(null) }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .pointerInput(spec.id) {
                    detectTapGestures(
                        onDoubleTap = {
                            learnJob?.cancel()
                            latestOnReset()
                        }
                    )
                }
                .pointerInput(spec.id) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startPos = down.position
                        learnJob?.cancel()
                        learnJob = learnScope.launch {
                            delay(1100L)
                            if (!dragging) latestOnLearn()
                        }
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                if ((change.position - startPos).getDistance() > 6f) {
                                    learnJob?.cancel()
                                }
                            }
                        } finally {
                            learnJob?.cancel()
                        }
                    }
                }
                .pointerInput(spec.id) {
                    detectDragGestures(
                        onDragStart = {
                            learnJob?.cancel()
                            dragging = true
                            dragNorm = valueToNorm(spec, latestValue)
                        },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            learnJob?.cancel()
                            val delta = (-dragAmount.y + dragAmount.x * 0.25f) / 520f
                            dragNorm = (dragNorm + delta).coerceIn(0f, 1f)
                            latestOnChange(normToValue(spec, dragNorm))
                        }
                    )
                }
        ) {
            val norm = valueToNorm(spec, value)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = this.size.minDimension / 2f
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f
                val arcR = r - 3.dp.toPx()

                // Track arc (135 deg -> 405 deg = 270 deg sweep)
                drawArc(
                    color = Color(0xFF283040),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = Offset(cx - arcR, cy - arcR),
                    size = Size(arcR * 2, arcR * 2),
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )

                val arcColor = if (isMidiLearning) CowRackColors.Amber else accentColor
                drawArc(
                    color = arcColor,
                    startAngle = 135f,
                    sweepAngle = 270f * norm,
                    useCenter = false,
                    topLeft = Offset(cx - arcR, cy - arcR),
                    size = Size(arcR * 2, arcR * 2),
                    style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                )

                // Brushed aluminum knob cap
                val capR = r - 6.5.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF333B4C), Color(0xFF1A1E28)),
                        center = Offset(cx - capR * 0.25f, cy - capR * 0.25f),
                        radius = capR * 1.4f
                    ),
                    radius = capR,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = if (isMidiLearning) CowRackColors.Amber else if (dragging) accentColor else Color(0xFF475168),
                    radius = capR,
                    center = Offset(cx, cy),
                    style = Stroke(width = if (isMidiLearning) 1.8.dp.toPx() else 1.dp.toPx())
                )

                // Indicator pointer line
                val angleRad = (135f + 270f * norm) * (PI.toFloat() / 180f)
                val pStart = Offset(cx + cos(angleRad) * (capR * 0.28f), cy + sin(angleRad) * (capR * 0.28f))
                val pEnd = Offset(cx + cos(angleRad) * (capR * 0.88f), cy + sin(angleRad) * (capR * 0.88f))
                drawLine(
                    color = if (dragging || isMidiLearning) Color.White else accentColor,
                    start = pStart,
                    end = pEnd,
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            if (hasMidiBinding) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(CowRackColors.Amber)
                )
            }
        }
        Text(
            text = formatParamValue(spec, value),
            color = if (dragging) accentColor else CowRackColors.TextPrimary,
            fontSize = 8.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (dragging) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
fun EuroSegmentSwitch(
    spec: ParamSpec,
    value: Float,
    accentColor: Color,
    onValueChange: (Float) -> Unit
) {
    val labels = spec.steppedLabels.ifEmpty { listOf("OFF", "ON") }
    val curIdx = safeRound(value - spec.min).coerceIn(0, labels.lastIndex)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = spec.label,
            color = CowRackColors.TextSecondary,
            fontSize = 8.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(CowRackColors.BgChassis)
                .border(1.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                .clickable {
                    val next = (curIdx + 1) % labels.size
                    onValueChange(spec.min + next.toFloat())
                }
                .padding(horizontal = 6.dp, vertical = 3.dp)
        ) {
            Text(
                text = labels[curIdx],
                color = accentColor,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1
            )
        }
    }
}

@Composable
fun EuroJack(
    moduleId: String,
    port: PortSpec,
    cableCount: Int,
    signalLevel: Float,
    isDragSource: Boolean,
    isCompatibleTarget: Boolean,
    onJackPositioned: (PortRef, LayoutCoordinates) -> Unit,
    onTapJack: () -> Unit,
    onLongPressJack: () -> Unit = {}
) {
    val ref = remember(moduleId, port.id) { PortRef(moduleId, port.id, port.direction, port.kind) }
    val latestOnTap by rememberUpdatedState(onTapJack)
    val latestOnLongPress by rememberUpdatedState(onLongPressJack)
    val kindColor = port.kind.color
    val isOutput = port.direction == PortDirection.OUTPUT

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(36.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .onGloballyPositioned { coords ->
                    onJackPositioned(ref, coords)
                }
                .pointerInput(moduleId, port.id) {
                    detectTapGestures(
                        onTap = { latestOnTap() },
                        onLongPress = { latestOnLongPress() }
                    )
                }
        ) {
            val hexPath = remember { Path() }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val outerR = size.minDimension / 2f - 2.dp.toPx()

                // Highlight ring while dragging a cable
                if (isDragSource || isCompatibleTarget) {
                    drawCircle(
                        color = (if (isDragSource) Color.White else kindColor).copy(alpha = 0.45f),
                        radius = outerR + 3.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                }

                // Live signal activity halo
                if (cableCount > 0 && signalLevel > 0.04f) {
                    drawCircle(
                        color = kindColor.copy(alpha = (signalLevel * 0.45f).coerceIn(0f, 0.5f)),
                        radius = outerR + 2.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                }

                // Machined Eurorack hex nut silhouette
                hexPath.reset()
                for (k in 0 until 6) {
                    val a = (k * 60f - 30f) * (PI.toFloat() / 180f)
                    val px = cx + cos(a) * outerR
                    val py = cy + sin(a) * outerR
                    if (k == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
                }
                hexPath.close()
                drawPath(
                    path = hexPath,
                    color = if (isOutput) Color(0xFF283244) else Color(0xFF1D222D)
                )
                drawPath(
                    path = hexPath,
                    color = kindColor.copy(alpha = if (cableCount > 0) 0.95f else 0.55f),
                    style = Stroke(width = if (isOutput) 1.7.dp.toPx() else 1.1.dp.toPx())
                )

                // Dark 3.5 mm jack hole
                val holeR = outerR * 0.46f
                drawCircle(color = Color(0xFF06080B), radius = holeR, center = Offset(cx, cy))
                if (cableCount > 0) {
                    drawCircle(color = kindColor, radius = holeR * 0.55f, center = Offset(cx, cy))
                }
            }
        }
        Text(
            text = port.label,
            color = if (isOutput) CowRackColors.TextPrimary else CowRackColors.TextSecondary,
            fontSize = 7.5.sp,
            fontWeight = if (isOutput) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Clip,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun EuroScrew(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(10.dp)) {
        val r = size.minDimension / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color = Color(0xFF3E4658), radius = r, center = c)
        drawCircle(color = Color(0xFF1A1E27), radius = r * 0.72f, center = c, style = Stroke(1.dp.toPx()))
        drawLine(
            color = Color(0xFF13161D),
            start = Offset(c.x - r * 0.45f, c.y),
            end = Offset(c.x + r * 0.45f, c.y),
            strokeWidth = 1.2.dp.toPx()
        )
        drawLine(
            color = Color(0xFF13161D),
            start = Offset(c.x, c.y - r * 0.45f),
            end = Offset(c.x, c.y + r * 0.45f),
            strokeWidth = 1.2.dp.toPx()
        )
    }
}

@Composable
fun EuroRail(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF2B3240), Color(0xFF191D26), Color(0xFF0E1117))
                )
            )
            .border(0.5.dp, CowRackColors.BorderRail)
    )
}

@Composable
fun OledDisplayFrame(
    modifier: Modifier = Modifier,
    borderColor: Color = CowRackColors.BorderHairline,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(CowRackColors.BgOled)
            .border(1.dp, borderColor, RoundedCornerShape(6.dp))
            .padding(4.dp)
    ) {
        content()
    }
}

@Composable
fun VuMeterBar(level: Float, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .width(10.dp)
            .height(68.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(CowRackColors.BgOled)
            .border(0.8.dp, CowRackColors.BorderHairline, RoundedCornerShape(3.dp))
            .padding(1.5.dp)
    ) {
        val segs = 12
        val gap = 1.5.dp.toPx()
        val segH = (size.height - gap * (segs - 1)) / segs
        val safeLvl = if (level.isFinite()) level.coerceIn(0f, 1f) else 0f
        val lit = safeRound(safeLvl * segs)
        for (s in 0 until segs) {
            val idxFromBottom = segs - 1 - s
            val active = idxFromBottom < lit
            val c = when {
                idxFromBottom >= 10 -> CowRackColors.RedAlert
                idxFromBottom >= 7 -> CowRackColors.Amber
                else -> CowRackColors.Turquoise
            }
            drawRect(
                color = if (active) c else c.copy(alpha = 0.12f),
                topLeft = Offset(0f, s * (segH + gap)),
                size = Size(size.width, segH)
            )
        }
    }
}

@Composable
fun EuroLedDot(active: Boolean, color: Color, size: Dp = 7.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (active) color else color.copy(alpha = 0.18f))
            .border(0.6.dp, Color.Black.copy(alpha = 0.5f), CircleShape)
    )
}
