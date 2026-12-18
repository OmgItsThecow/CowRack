package com.cowrack.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.cowrack.dsp.ModuleTelemetry
import com.cowrack.model.CablePalette
import com.cowrack.model.ModuleInstance
import com.cowrack.model.ModuleType
import com.cowrack.model.ParamSpec
import com.cowrack.model.PatchCable
import com.cowrack.model.PortDirection
import com.cowrack.model.PortRef
import com.cowrack.model.PortSpec
import com.cowrack.ui.theme.CowRackColors
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

private fun focusValToNorm(spec: ParamSpec, value: Float): Float {
    val v = value.coerceIn(spec.min, spec.max)
    return if (spec.logarithmic && spec.min > 0f && spec.max > spec.min) {
        (ln(v / spec.min) / ln(spec.max / spec.min)).coerceIn(0f, 1f)
    } else {
        ((v - spec.min) / (spec.max - spec.min).coerceAtLeast(1e-6f)).coerceIn(0f, 1f)
    }
}

private fun focusNormToVal(spec: ParamSpec, norm: Float): Float {
    val t = norm.coerceIn(0f, 1f)
    val raw = if (spec.logarithmic && spec.min > 0f && spec.max > spec.min) {
        spec.min * (spec.max / spec.min).pow(t)
    } else {
        spec.min + (spec.max - spec.min) * t
    }
    return if (spec.steppedLabels.isNotEmpty()) raw.roundToInt().toFloat().coerceIn(spec.min, spec.max) else raw
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModuleFocusSheet(
    module: ModuleInstance,
    allModules: List<ModuleInstance>,
    cables: List<PatchCable>,
    cableChannels: Map<String, Int>,
    telemetry: ModuleTelemetry,
    midiLearnTarget: Pair<String, String>?,
    ccBoundParamIds: Set<String>,
    highlightSignalPath: Boolean,
    onToggleHighlightPath: () -> Unit,
    onParamChange: (String, Float, Boolean) -> Unit,
    onStartMidiLearn: (String) -> Unit,
    onConnectPorts: (PortRef, PortRef) -> Unit,
    onRemoveCable: (String) -> Unit,
    onImportWav: () -> Unit,
    onDismiss: () -> Unit
) {
    val type = module.type
    val accent = type.category.accentColor
    var selectedParamId by remember(module.id) { mutableStateOf(type.params.firstOrNull()?.id) }
    var patchingFromPort by remember(module.id) { mutableStateOf<PortSpec?>(null) }

    val activeSpec = type.params.firstOrNull { it.id == selectedParamId } ?: type.params.firstOrNull()
    val relatedCables = cables.filter { it.fromModuleId == module.id || it.toModuleId == module.id }
    val moduleLookup = remember(allModules) { allModules.associateBy { it.id } }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = CowRackColors.BgPanel,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.2.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(accent)
                    )
                    Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(
                            text = "${type.code} · ${type.displayName}",
                            color = CowRackColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = type.description,
                            color = CowRackColors.TextSecondary,
                            fontSize = 10.sp,
                            maxLines = 2
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (highlightSignalPath) CowRackColors.Amber.copy(alpha = 0.22f) else CowRackColors.BgCard)
                            .border(0.8.dp, if (highlightSignalPath) CowRackColors.Amber else CowRackColors.BorderHairline, RoundedCornerShape(8.dp))
                            .clickable { onToggleHighlightPath() }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Icon(Icons.Default.Timeline, null, tint = if (highlightSignalPath) CowRackColors.Amber else CowRackColors.TextSecondary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("TRACE", color = if (highlightSignalPath) CowRackColors.Amber else CowRackColors.TextSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, null, tint = CowRackColors.TextSecondary)
                    }
                }

                // Enlarged OLED Monitor (if active waveform / wavetable / spectrum / gain reduction)
                val wave = telemetry.wavetablePreview ?: telemetry.waveformPreview ?: telemetry.scopeCh1
                val bars = telemetry.spectrumBars
                if (wave != null || bars != null || type == ModuleType.EQ_COMP || type == ModuleType.WT_VCO) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(CowRackColors.BgOled)
                            .border(0.8.dp, CowRackColors.BorderHairline, RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = telemetry.statusText.ifEmpty { "${type.code} LIVE MONITOR" },
                                color = accent,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.weight(1f)
                            )
                            if (type == ModuleType.EQ_COMP) {
                                Text(
                                    text = "GR -${String.format("%.1f", telemetry.gainReductionDb)} dB",
                                    color = CowRackColors.Rose,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (type == ModuleType.WT_VCO || type == ModuleType.SAMPLER || type == ModuleType.TAPE) {
                                Text(
                                    text = "LOAD WAV+",
                                    color = CowRackColors.Turquoise,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(CowRackColors.Turquoise.copy(alpha = 0.16f))
                                        .clickable { onImportWav() }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (wave != null && wave.size >= 4) {
                            Spacer(Modifier.height(4.dp))
                            val wavePath = remember { Path() }
                            Canvas(modifier = Modifier.fillMaxWidth().height(54.dp)) {
                                wavePath.reset()
                                val stepX = size.width / (wave.size - 1).coerceAtLeast(1)
                                for (i in wave.indices) {
                                    val x = i * stepX
                                    val y = (size.height * 0.5f) - wave[i].coerceIn(-1f, 1f) * (size.height * 0.42f)
                                    if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
                                }
                                drawLine(Color.White.copy(alpha = 0.12f), Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f))
                                drawPath(wavePath, accent, style = Stroke(width = 2.2f, cap = StrokeCap.Round))
                            }
                        } else if (bars != null && bars.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Canvas(modifier = Modifier.fillMaxWidth().height(54.dp)) {
                                val w = size.width / bars.size
                                for (i in bars.indices) {
                                    val h = bars[i].coerceIn(0f, 1f) * size.height
                                    drawRect(accent, Offset(i * w + 1f, size.height - h), androidx.compose.ui.geometry.Size((w - 2f).coerceAtLeast(1f), h))
                                }
                            }
                        }
                    }
                }

                // Oversized 58.dp Precision Knobs Grid
                if (type.params.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        for (spec in type.params) {
                            val valCur = module.params[spec.id] ?: spec.defaultValue
                            val isActiveParam = activeSpec?.id == spec.id
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isActiveParam) accent.copy(alpha = 0.12f) else CowRackColors.BgCard)
                                    .border(
                                        width = if (isActiveParam) 1.2.dp else 0.7.dp,
                                        color = if (isActiveParam) accent else CowRackColors.BorderHairline,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { selectedParamId = spec.id }
                                    .padding(horizontal = 6.dp, vertical = 6.dp)
                            ) {
                                EuroKnob(
                                    spec = spec,
                                    value = valCur,
                                    accentColor = accent,
                                    isMidiLearning = midiLearnTarget == (module.id to spec.id),
                                    hasMidiBinding = spec.id in ccBoundParamIds,
                                    size = 58.dp,
                                    onValueChange = { nv ->
                                        selectedParamId = spec.id
                                        onParamChange(spec.id, nv, false)
                                    },
                                    onResetDefault = {
                                        selectedParamId = spec.id
                                        onParamChange(spec.id, spec.defaultValue, true)
                                    },
                                    onLongPressMidiLearn = {
                                        selectedParamId = spec.id
                                        onStartMidiLearn(spec.id)
                                    }
                                )
                            }
                        }
                    }
                }

                // Micro-Precision Fine-Tune Bar for active knob
                if (activeSpec != null) {
                    val curVal = module.params[activeSpec.id] ?: activeSpec.defaultValue
                    val norm = focusValToNorm(activeSpec, curVal)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(CowRackColors.BgCard)
                            .border(0.8.dp, CowRackColors.BorderHairline, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "FINE TUNE · ${activeSpec.label}: ${formatParamValue(activeSpec, curVal)}",
                                color = CowRackColors.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "MIDI LEARN",
                                color = CowRackColors.Violet,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(CowRackColors.Violet.copy(alpha = 0.16f))
                                    .clickable { onStartMidiLearn(activeSpec.id) }
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "RESET",
                                color = CowRackColors.Amber,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(CowRackColors.Amber.copy(alpha = 0.16f))
                                    .clickable { onParamChange(activeSpec.id, activeSpec.defaultValue, true) }
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "-1%",
                                color = CowRackColors.TextSecondary,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(CowRackColors.BgPanel)
                                    .clickable { onParamChange(activeSpec.id, focusNormToVal(activeSpec, (norm - 0.01f).coerceIn(0f, 1f)), true) }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                            Slider(
                                value = norm,
                                onValueChange = { onParamChange(activeSpec.id, focusNormToVal(activeSpec, it), false) },
                                colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "+1%",
                                color = CowRackColors.TextSecondary,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(CowRackColors.BgPanel)
                                    .clickable { onParamChange(activeSpec.id, focusNormToVal(activeSpec, (norm + 0.01f).coerceIn(0f, 1f)), true) }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Quick Patch Manager (1-tap Patch To... + Unplug)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(CowRackColors.BgCard)
                        .border(0.8.dp, CowRackColors.BorderHairline, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Cable, null, tint = CowRackColors.Turquoise, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("QUICK PATCH MANAGER", color = CowRackColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        for (port in type.ports) {
                            val selected = patchingFromPort?.id == port.id
                            val dirTag = if (port.direction == PortDirection.OUTPUT) "OUT" else "IN"
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (selected) CowRackColors.Turquoise.copy(alpha = 0.25f) else CowRackColors.BgPanel)
                                    .border(0.8.dp, if (selected) CowRackColors.Turquoise else port.kind.color.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                    .clickable {
                                        patchingFromPort = if (selected) null else port
                                    }
                                    .padding(horizontal = 7.dp, vertical = 4.dp)
                            ) {
                                Text(dirTag, color = port.kind.color, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
                                Spacer(Modifier.width(4.dp))
                                Text(port.label, color = CowRackColors.TextPrimary, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }

                    val srcPort = patchingFromPort
                    if (srcPort != null) {
                        val wantedDir = if (srcPort.direction == PortDirection.OUTPUT) PortDirection.INPUT else PortDirection.OUTPUT
                        Text(
                            text = "Patch ${type.code}.${srcPort.label} ->",
                            color = CowRackColors.Turquoise,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 120.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            for (other in allModules) {
                                if (other.id == module.id) continue
                                for (targetPort in other.type.ports) {
                                    if (targetPort.direction != wantedDir) continue
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(CowRackColors.BgPanel)
                                            .clickable {
                                                onConnectPorts(
                                                    PortRef(module.id, srcPort.id, srcPort.direction, srcPort.kind),
                                                    PortRef(other.id, targetPort.id, targetPort.direction, targetPort.kind)
                                                )
                                                patchingFromPort = null
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text("${other.type.code} · ${targetPort.label}", color = CowRackColors.TextPrimary, fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                                        Text(targetPort.kind.shortTag, color = targetPort.kind.color, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    if (relatedCables.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text("ACTIVE CABLES (${relatedCables.size})", color = CowRackColors.TextSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                        for (c in relatedCables) {
                            val fromName = moduleLookup[c.fromModuleId]?.type?.code ?: c.fromModuleId
                            val toName = moduleLookup[c.toModuleId]?.type?.code ?: c.toModuleId
                            val ch = cableChannels[c.id] ?: 1
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(CowRackColors.BgPanel)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(CablePalette.colorAt(c.colorIndex)))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "$fromName.${c.fromPortId} -> $toName.${c.toPortId}",
                                    color = CowRackColors.TextPrimary,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.weight(1f)
                                )
                                if (ch > 1) {
                                    Text("${ch}v ", color = CowRackColors.Amber, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                }
                                Text(
                                    text = "UNPLUG",
                                    color = CowRackColors.Rose,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clickable { onRemoveCable(c.id) }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
