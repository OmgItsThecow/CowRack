package com.cowrack.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import com.cowrack.data.PerformanceMappings
import com.cowrack.model.ModuleInstance
import com.cowrack.model.PerformanceControl
import com.cowrack.model.PerformanceGroups
import com.cowrack.model.RackPatch
import com.cowrack.ui.theme.CowRackColors

private fun groupColor(g: String): Color = when (g) {
    "Tone" -> CowRackColors.Amber
    "Rhythm" -> CowRackColors.Rose
    "Motion" -> CowRackColors.Violet
    else -> CowRackColors.Turquoise
}

private data class Resolved(val c: PerformanceControl, val m: ModuleInstance, val lo: Float, val hi: Float, val value: Float,
                            val spec: com.cowrack.model.ParamSpec)

private fun resolve(patch: RackPatch, c: PerformanceControl): Resolved? {
    val m = patch.modules.firstOrNull { it.id == c.moduleId } ?: return null
    val spec = m.type.paramById(c.paramId) ?: return null
    val lo = (c.min ?: spec.min).coerceIn(spec.min, spec.max)
    val hi = (c.max ?: spec.max).coerceIn(lo, spec.max)
    return Resolved(c, m, lo, hi, m.params[c.paramId] ?: spec.defaultValue, spec)
}

@Composable
private fun PerfChip(text: String, active: Boolean, color: Color = CowRackColors.Turquoise, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(8.dp))
            .background(if (active) color else CowRackColors.BgCard)
            .border(1.dp, if (active) color else CowRackColors.BorderHairline, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(text, color = if (active) Color.Black else CowRackColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BigKnob(r: Resolved, color: Color, onChange: (Float) -> Unit) {
    val span = (r.hi - r.lo).coerceAtLeast(1e-6f)
    val norm = ((r.value - r.lo) / span).coerceIn(0f, 1f)
    val latest by androidx.compose.runtime.rememberUpdatedState(r)
    val shown = norm
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(96.dp)) {
        Canvas(
            Modifier.size(84.dp).pointerInput(r.lo, r.hi) {
                var n = 0f
                detectDragGestures(onDragStart = { n = ((latest.value - latest.lo) / (latest.hi - latest.lo).coerceAtLeast(1e-6f)).coerceIn(0f, 1f) }) { change, drag ->
                    change.consume()
                    n = (n - drag.y / 260f + drag.x / 520f).coerceIn(0f, 1f)
                    onChange(latest.lo + n * (latest.hi - latest.lo))
                }
            }
        ) {
            val stroke = 9.dp.toPx()
            val inset = stroke / 2
            val sz = Size(size.width - stroke, size.height - stroke)
            drawArc(CowRackColors.BgJackBay, 135f, 270f, false, Offset(inset, inset), sz, style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(color, 135f, 270f * shown, false, Offset(inset, inset), sz, style = Stroke(stroke, cap = StrokeCap.Round))
            val ang = Math.toRadians((135f + 270f * shown).toDouble())
            val c = Offset(size.width / 2, size.height / 2)
            val rad = size.width / 2 - stroke * 1.6f
            drawLine(CowRackColors.TextPrimary, c, Offset(c.x + (rad * Math.cos(ang)).toFloat(), c.y + (rad * Math.sin(ang)).toFloat()),
                strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
        }
        Text(r.c.label, color = CowRackColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1)
        Text(formatParamValue(r.spec, r.value), color = color, fontSize = 10.sp)
    }
}

@Composable
private fun BigSlider(r: Resolved, color: Color, onChange: (Float) -> Unit) {
    Column(Modifier.width(210.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(r.c.label, color = CowRackColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(formatParamValue(r.spec, r.value), color = color, fontSize = 10.sp)
        }
        Slider(
            value = r.value.coerceIn(r.lo, r.hi),
            onValueChange = onChange,
            valueRange = r.lo..(if (r.hi > r.lo) r.hi else r.lo + 1e-4f),
            modifier = Modifier.height(44.dp),
            colors = SliderDefaults.colors(thumbColor = color, activeTrackColor = color, inactiveTrackColor = CowRackColors.BgJackBay)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PerformanceView(
    patch: RackPatch,
    editMode: Boolean,
    onSetParam: (String, String, Float) -> Unit,
    onReset: () -> Unit,
    onMutate: () -> Unit,
    onToggleEdit: (Boolean) -> Unit,
    onMappingChange: (List<PerformanceControl>) -> Unit,
    modifier: Modifier = Modifier
) {
    val mapping = PerformanceMappings.effective(patch)
    Column(
        modifier.background(CowRackColors.BgChassis).pointerInput(Unit) { detectTapGestures { } }
            .padding(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text("PERFORMANCE", color = CowRackColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                Text(patch.name, color = CowRackColors.TextMuted, fontSize = 11.sp, maxLines = 1)
            }
            PerfChip("Reset to Preset", false, onClick = onReset)
            PerfChip("Mutate", true, CowRackColors.Amber, onClick = onMutate)
            PerfChip(if (editMode) "Editing" else "Edit Mapping", editMode, CowRackColors.Violet) { onToggleEdit(!editMode) }
        }
        Spacer(Modifier.height(8.dp))
        if (editMode) {
            MappingEditor(patch, mapping, onMappingChange)
        } else if (mapping.mapNotNull { resolve(patch, it) }.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "No performance controls for this patch yet.\nTap \"Edit Mapping\" to pick the parameters you want to play.",
                    color = CowRackColors.TextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                items(PerformanceGroups.ALL.filter { g -> mapping.any { it.group == g && resolve(patch, it) != null } }) { g ->
                    val col = groupColor(g)
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CowRackColors.BgPanel)
                            .border(1.dp, col.copy(alpha = 0.5f), RoundedCornerShape(12.dp)).padding(12.dp)
                    ) {
                        Text(g.uppercase(), color = col, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            mapping.filter { it.group == g }.mapNotNull { resolve(patch, it) }.forEach { r ->
                                val set = { v: Float -> onSetParam(r.c.moduleId, r.c.paramId, v) }
                                if (r.c.controlType == "slider") BigSlider(r, col, set) else BigKnob(r, col, set)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MappingEditor(patch: RackPatch, mapping: List<PerformanceControl>, onChange: (List<PerformanceControl>) -> Unit) {
    val editable = patch.modules.filter { it.type.params.any { p -> p.steppedLabels.isEmpty() } }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
        item {
            PerfChip("+ Add control", true, CowRackColors.Emerald) {
                val m = editable.firstOrNull() ?: return@PerfChip
                val p = m.type.params.first { it.steppedLabels.isEmpty() }
                onChange(mapping + PerformanceControl(m.id, p.id, p.label.lowercase().replaceFirstChar { it.uppercase() }, "knob", "Tone"))
            }
        }
        items(mapping.size) { i ->
            val c = mapping[i]
            val upd = { n: PerformanceControl -> onChange(mapping.toMutableList().also { it[i] = n }) }
            val mod = patch.modules.firstOrNull { it.id == c.moduleId }
            val spec = mod?.type?.paramById(c.paramId)
            var modMenu by remember { mutableStateOf(false) }
            var parMenu by remember { mutableStateOf(false) }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(CowRackColors.BgCard)
                    .border(1.dp, groupColor(c.group).copy(alpha = 0.6f), RoundedCornerShape(10.dp)).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = c.label, onValueChange = { upd(c.copy(label = it.take(14))) }, singleLine = true,
                        label = { Text("Label") }, modifier = Modifier.weight(1f)
                    )
                    PerfChip("▲", false) { if (i > 0) onChange(mapping.toMutableList().also { val t = it[i]; it[i] = it[i - 1]; it[i - 1] = t }) }
                    PerfChip("▼", false) { if (i < mapping.lastIndex) onChange(mapping.toMutableList().also { val t = it[i]; it[i] = it[i + 1]; it[i + 1] = t }) }
                    PerfChip("✕", true, CowRackColors.RedAlert) { onChange(mapping.toMutableList().also { it.removeAt(i) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box {
                        PerfChip("Module: ${mod?.let { it.type.displayName + " (" + it.id + ")" } ?: c.moduleId}", false) { modMenu = true }
                        DropdownMenu(modMenu, { modMenu = false }) {
                            editable.forEach { m ->
                                DropdownMenuItem(text = { Text("${m.type.displayName} (${m.id})") }, onClick = {
                                    val p = m.type.params.firstOrNull { it.id == c.paramId && it.steppedLabels.isEmpty() }
                                        ?: m.type.params.first { it.steppedLabels.isEmpty() }
                                    upd(c.copy(moduleId = m.id, paramId = p.id, min = null, max = null)); modMenu = false
                                })
                            }
                        }
                    }
                    Box {
                        PerfChip("Param: ${spec?.label ?: c.paramId}", false) { parMenu = true }
                        DropdownMenu(parMenu, { parMenu = false }) {
                            mod?.type?.params?.filter { it.steppedLabels.isEmpty() }?.forEach { p ->
                                DropdownMenuItem(text = { Text(p.label) }, onClick = {
                                    upd(c.copy(paramId = p.id, min = null, max = null)); parMenu = false
                                })
                            }
                        }
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("knob", "slider").forEach { t -> PerfChip(t, c.controlType == t) { upd(c.copy(controlType = t)) } }
                    Spacer(Modifier.width(8.dp))
                    PerformanceGroups.ALL.forEach { g -> PerfChip(g, c.group == g, groupColor(g)) { upd(c.copy(group = g)) } }
                }
                if (spec != null && spec.max > spec.min) {
                    val lo = (c.min ?: spec.min).coerceIn(spec.min, spec.max)
                    val hi = (c.max ?: spec.max).coerceIn(lo, spec.max)
                    Text("Safe range: ${formatParamValue(spec, lo)} – ${formatParamValue(spec, hi)}", color = CowRackColors.TextSecondary, fontSize = 10.sp)
                    RangeSlider(
                        value = lo..hi,
                        onValueChange = { upd(c.copy(min = it.start, max = it.endInclusive)) },
                        valueRange = spec.min..spec.max
                    )
                }
            }
        }
    }
}
