package com.cowrack.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cowrack.dsp.DtmfDsp
import com.cowrack.dsp.EngineTelemetry
import com.cowrack.dsp.EuclidDsp
import com.cowrack.dsp.FormantSpeechSynth
import com.cowrack.dsp.ModuleTelemetry
import com.cowrack.dsp.ScaleQuantizer
import com.cowrack.dsp.SeqChordDsp
import com.cowrack.model.MidiCcBinding
import com.cowrack.model.MidiMessageLogEntry
import com.cowrack.model.ModuleInstance
import com.cowrack.model.ModuleType
import com.cowrack.model.PatchCable
import com.cowrack.model.PortDirection
import com.cowrack.model.PortRef
import com.cowrack.model.PortSpec
import com.cowrack.ui.theme.CowRackColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EurorackModuleCard(
    module: ModuleInstance,
    telemetryState: State<EngineTelemetry>,
    cables: List<PatchCable>,
    ccBindings: List<MidiCcBinding>,
    midiLearnTarget: Pair<String, String>?,
    midiLog: List<MidiMessageLogEntry>,
    mappedCcSlots: IntArray,
    dragSourcePort: PortRef?,
    isSelected: Boolean,
    groupSelectMode: Boolean = false,
    isGroupSelected: Boolean = false,
    isDimmedByTrace: Boolean = false,
    rowCount: Int,
    onSelect: () -> Unit,
    onDoubleTapFocus: () -> Unit,
    onOpenFocusSheet: () -> Unit = onDoubleTapFocus,
    onParamChange: (String, Float, Boolean) -> Unit,
    onCustomDataChange: (String, String) -> Unit,
    onCommand: (String, String) -> Unit,
    onStartMidiLearn: (String) -> Unit,
    onMidiModuleSlotLearn: (Int) -> Unit,
    onOpenMidiDialog: () -> Unit,
    onImportWav: () -> Unit,
    onExportWav: () -> Unit,
    onMoveModule: (Int, Int?) -> Unit,
    onDuplicateModule: () -> Unit,
    onDeleteModule: () -> Unit,
    onJackPositioned: (PortRef, LayoutCoordinates) -> Unit,
    onTapJack: (PortRef) -> Unit,
    onLongPressJack: (PortRef) -> Unit = {}
) {
    val type = module.type
    val accent = type.category.accentColor
    val panelWidth = (type.hpWidth * 13.5f).coerceAtLeast(156f).dp
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .width(panelWidth)
            .heightIn(min = 372.dp)
            .graphicsLayer { alpha = if (isDimmedByTrace) 0.34f else 1f }
            .clip(RoundedCornerShape(6.dp))
            .background(
                Brush.verticalGradient(
                    listOf(CowRackColors.BgPanelHeader, CowRackColors.BgPanel, Color(0xFF11141B))
                )
            )
            .border(
                width = when {
                    isGroupSelected -> 2.dp
                    isSelected -> 1.5.dp
                    else -> 1.dp
                },
                color = when {
                    isGroupSelected -> CowRackColors.Amber
                    isSelected -> accent
                    else -> CowRackColors.BorderHairline
                },
                shape = RoundedCornerShape(6.dp)
            )
            .pointerInput(module.id, groupSelectMode) {
                detectTapGestures(
                    onTap = { onSelect() },
                    onDoubleTap = { onDoubleTapFocus() }
                )
            }
    ) {
        // Top Category Color Strip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(if (isGroupSelected) CowRackColors.Amber else accent)
        )

        // Header Bar with Screws, Code, Badge, Overflow Menu
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(CowRackColors.BgPanelHeader.copy(alpha = 0.85f))
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            EuroScrew()
            Spacer(Modifier.width(5.dp))
            Text(
                text = type.code,
                color = CowRackColors.TextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (isGroupSelected) {
                Text(
                    text = "SEL",
                    color = Color.Black,
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(CowRackColors.Amber)
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
                Spacer(Modifier.width(3.dp))
            }
            ModuleHeaderLed(moduleId = module.id, telemetryState = telemetryState, color = accent)
            Spacer(Modifier.width(3.dp))
            Box {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Module Actions",
                    tint = CowRackColors.TextSecondary,
                    modifier = Modifier
                        .size(22.dp)
                        .clickable { menuExpanded = true }
                )
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = CowRackColors.BgCard
                ) {
                    DropdownMenuItem(
                        text = { Text("Focus / Zoom View", color = CowRackColors.Amber, fontSize = 13.sp, fontWeight = FontWeight.Bold) },
                        leadingIcon = { Icon(Icons.Default.ZoomIn, null, tint = CowRackColors.Amber, modifier = Modifier.size(16.dp)) },
                        onClick = { menuExpanded = false; onOpenFocusSheet() }
                    )
                    DropdownMenuItem(
                        text = { Text("Move Left", color = CowRackColors.TextPrimary, fontSize = 13.sp) },
                        onClick = { menuExpanded = false; onMoveModule(-1, null) }
                    )
                    DropdownMenuItem(
                        text = { Text("Move Right", color = CowRackColors.TextPrimary, fontSize = 13.sp) },
                        onClick = { menuExpanded = false; onMoveModule(1, null) }
                    )
                    for (r in 0 until rowCount) {
                        if (r != module.row) {
                            DropdownMenuItem(
                                text = { Text("Move to Row ${r + 1}", color = CowRackColors.TextPrimary, fontSize = 13.sp) },
                                onClick = { menuExpanded = false; onMoveModule(0, r) }
                            )
                        }
                    }
                    DropdownMenuItem(
                        text = { Text("Duplicate", color = CowRackColors.Turquoise, fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Default.ContentCopy, null, tint = CowRackColors.Turquoise, modifier = Modifier.size(16.dp)) },
                        onClick = { menuExpanded = false; onDuplicateModule() }
                    )
                    DropdownMenuItem(
                        text = { Text("Remove Module", color = CowRackColors.Rose, fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = CowRackColors.Rose, modifier = Modifier.size(16.dp)) },
                        onClick = { menuExpanded = false; onDeleteModule() }
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            EuroScrew()
        }

        // Main Interactive Control Faceplate
        val bodyScrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(bodyScrollState, enabled = bodyScrollState.maxValue > 0)
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ModuleCustomBody(
                module = module,
                telemetryState = telemetryState,
                accent = accent,
                ccBindings = ccBindings,
                midiLearnTarget = midiLearnTarget,
                midiLog = midiLog,
                mappedCcSlots = mappedCcSlots,
                onParamChange = onParamChange,
                onCustomDataChange = onCustomDataChange,
                onCommand = onCommand,
                onStartMidiLearn = onStartMidiLearn,
                onMidiModuleSlotLearn = onMidiModuleSlotLearn,
                onOpenMidiDialog = onOpenMidiDialog,
                onImportWav = onImportWav,
                onExportWav = onExportWav
            )
        }

        // Lower Jack Patch Bay (clean Input & Output grouping)
        if (type.ports.isNotEmpty()) {
            val inputs = remember(type) { type.ports.filter { it.direction == PortDirection.INPUT } }
            val outputs = remember(type) { type.ports.filter { it.direction == PortDirection.OUTPUT } }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CowRackColors.BgJackBay)
                    .border(0.5.dp, CowRackColors.BorderHairline)
                    .padding(horizontal = 5.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (inputs.isNotEmpty()) {
                    JackGroupRow(
                        ports = inputs,
                        moduleId = module.id,
                        cables = cables,
                        telemetryState = telemetryState,
                        dragSourcePort = dragSourcePort,
                        onJackPositioned = onJackPositioned,
                        onTapJack = onTapJack,
                        onLongPressJack = onLongPressJack
                    )
                }
                if (outputs.isNotEmpty()) {
                    JackGroupRow(
                        ports = outputs,
                        moduleId = module.id,
                        cables = cables,
                        telemetryState = telemetryState,
                        dragSourcePort = dragSourcePort,
                        isOutputGroup = true,
                        onJackPositioned = onJackPositioned,
                        onTapJack = onTapJack,
                        onLongPressJack = onLongPressJack
                    )
                }
            }
        }

        // Bottom Rail Screw Footer
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .background(CowRackColors.BgChassis.copy(alpha = 0.6f))
                .padding(horizontal = 6.dp, vertical = 3.dp)
        ) {
            EuroScrew()
            EuroScrew()
        }
    }
}

@Composable
private fun ModuleHeaderLed(
    moduleId: String,
    telemetryState: State<EngineTelemetry>,
    color: Color
) {
    val active by remember(moduleId, telemetryState) {
        derivedStateOf {
            val lvl = telemetryState.value.moduleTelemetry[moduleId]?.ledLevel ?: 0f
            lvl.isFinite() && lvl > 0.05f
        }
    }
    EuroLedDot(active = active, color = color, size = 6.dp)
}

@Composable
private fun PatchedEuroJack(
    moduleId: String,
    port: PortSpec,
    matching: List<PatchCable>,
    telemetryState: State<EngineTelemetry>,
    isDragSource: Boolean,
    isCompatibleTarget: Boolean,
    onJackPositioned: (PortRef, LayoutCoordinates) -> Unit,
    onTapJack: () -> Unit,
    onLongPressJack: () -> Unit
) {
    val level by remember(matching, telemetryState) {
        derivedStateOf {
            val rmsMap = telemetryState.value.cableRms
            matching.maxOfOrNull { rmsMap[it.id] ?: 0f } ?: 0f
        }
    }
    EuroJack(
        moduleId = moduleId,
        port = port,
        cableCount = matching.size,
        signalLevel = level,
        isDragSource = isDragSource,
        isCompatibleTarget = isCompatibleTarget,
        onJackPositioned = onJackPositioned,
        onTapJack = onTapJack,
        onLongPressJack = onLongPressJack
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JackGroupRow(
    ports: List<PortSpec>,
    moduleId: String,
    cables: List<PatchCable>,
    telemetryState: State<EngineTelemetry>,
    dragSourcePort: PortRef?,
    isOutputGroup: Boolean = false,
    onJackPositioned: (PortRef, LayoutCoordinates) -> Unit,
    onTapJack: (PortRef) -> Unit,
    onLongPressJack: (PortRef) -> Unit
) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(if (isOutputGroup) Color(0xFF171D28) else Color(0xFF0E1218))
            .padding(horizontal = 3.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        for (port in ports) {
            val matching = cables.filter {
                (it.fromModuleId == moduleId && it.fromPortId == port.id) ||
                    (it.toModuleId == moduleId && it.toPortId == port.id)
            }
            val isSrc = dragSourcePort?.moduleId == moduleId && dragSourcePort.portId == port.id
            val isCompat = dragSourcePort != null && dragSourcePort.direction != port.direction && !isSrc
            val ref = PortRef(moduleId, port.id, port.direction, port.kind)

            if (matching.isEmpty()) {
                EuroJack(
                    moduleId = moduleId,
                    port = port,
                    cableCount = 0,
                    signalLevel = 0f,
                    isDragSource = isSrc,
                    isCompatibleTarget = isCompat,
                    onJackPositioned = onJackPositioned,
                    onTapJack = { onTapJack(ref) },
                    onLongPressJack = { onLongPressJack(ref) }
                )
            } else {
                PatchedEuroJack(
                    moduleId = moduleId,
                    port = port,
                    matching = matching,
                    telemetryState = telemetryState,
                    isDragSource = isSrc,
                    isCompatibleTarget = isCompat,
                    onJackPositioned = onJackPositioned,
                    onTapJack = { onTapJack(ref) },
                    onLongPressJack = { onLongPressJack(ref) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StandardParamsGrid(
    module: ModuleInstance,
    accent: Color,
    ccBindings: List<MidiCcBinding>,
    midiLearnTarget: Pair<String, String>?,
    onParamChange: (String, Float, Boolean) -> Unit,
    onStartMidiLearn: (String) -> Unit,
    filterOutIds: Set<String> = emptySet(),
    knobSize: Int = 38
) {
    val specs = module.type.params.filterNot { it.id in filterOutIds }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        for (spec in specs) {
            val curVal = module.params[spec.id] ?: spec.defaultValue
            if (spec.steppedLabels.isNotEmpty() && spec.steppedLabels.size <= 4) {
                EuroSegmentSwitch(
                    spec = spec,
                    value = curVal,
                    accentColor = accent,
                    onValueChange = { onParamChange(spec.id, it, true) }
                )
            } else {
                EuroKnob(
                    spec = spec,
                    value = curVal,
                    accentColor = accent,
                    isMidiLearning = midiLearnTarget == (module.id to spec.id),
                    hasMidiBinding = ccBindings.any { it.moduleId == module.id && it.paramId == spec.id },
                    size = knobSize.dp,
                    onValueChange = { onParamChange(spec.id, it, false) },
                    onResetDefault = { onParamChange(spec.id, spec.defaultValue, true) },
                    onLongPressMidiLearn = { onStartMidiLearn(spec.id) }
                )
            }
        }
    }
}

@Composable
private fun ModuleCustomBody(
    module: ModuleInstance,
    telemetryState: State<EngineTelemetry>,
    accent: Color,
    ccBindings: List<MidiCcBinding>,
    midiLearnTarget: Pair<String, String>?,
    midiLog: List<MidiMessageLogEntry>,
    mappedCcSlots: IntArray,
    onParamChange: (String, Float, Boolean) -> Unit,
    onCustomDataChange: (String, String) -> Unit,
    onCommand: (String, String) -> Unit,
    onStartMidiLearn: (String) -> Unit,
    onMidiModuleSlotLearn: (Int) -> Unit,
    onOpenMidiDialog: () -> Unit,
    onImportWav: () -> Unit,
    onExportWav: () -> Unit
) {
    val needsLiveTelemetry = when (module.type) {
        ModuleType.OUT, ModuleType.SCOPE, ModuleType.SPECTRUM, ModuleType.EQ_COMP,
        ModuleType.SEQ_FISH, ModuleType.SEQ_LOTTO, ModuleType.SEQ_TECH, ModuleType.SEQ_RAND, ModuleType.SEQ_CHORD,
        ModuleType.EUCLID, ModuleType.CLOCK, ModuleType.BINARY, ModuleType.PLUCK, ModuleType.WT_VCO,
        ModuleType.SAMPLER, ModuleType.TAPE, ModuleType.RADIO, ModuleType.SPEECH, ModuleType.KEYBD_2,
        ModuleType.PAD, ModuleType.DTMF, ModuleType.MIDI, ModuleType.MIDI_POLY -> true
        else -> false
    }
    val engineTele = if (needsLiveTelemetry) telemetryState.value else null
    val telemetry = engineTele?.moduleTelemetry?.get(module.id) ?: ModuleTelemetry()
    val dspCpuLoad = engineTele?.dspCpuLoad ?: 0f
    val vuLeft = engineTele?.vuLeft ?: 0f
    val vuRight = engineTele?.vuRight ?: 0f

    when (module.type) {
        ModuleType.OUT -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
            ) {
                VuMeterBar(level = vuLeft)
                VuMeterBar(level = vuRight)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OledDisplayFrame(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Text("MASTER BUS", color = CowRackColors.Turquoise, fontSize = 8.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            val cpuPct = if (dspCpuLoad.isFinite()) (dspCpuLoad * 100f).roundToInt().coerceIn(0, 999) else 0
                            Text("DSP ${cpuPct}% · 48kHz", color = CowRackColors.TextSecondary, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                    StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 34)
                }
            }
        }

        ModuleType.SCOPE -> {
            val xy = (module.params["xyMode"] ?: 0f) >= 0.5f
            val scopeP1 = remember { Path() }
            val scopeP2 = remember { Path() }
            OledDisplayFrame(modifier = Modifier.fillMaxWidth().height(126.dp), borderColor = accent.copy(alpha = 0.5f)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width; val h = size.height
                    // Graticule lines
                    for (g in 1..3) {
                        drawLine(Color(0xFF182430), Offset(0f, h * g / 4f), Offset(w, h * g / 4f), 0.8.dp.toPx())
                        drawLine(Color(0xFF182430), Offset(w * g / 4f, 0f), Offset(w * g / 4f, h), 0.8.dp.toPx())
                    }
                    val c1 = telemetry.scopeCh1
                    val c2 = telemetry.scopeCh2
                    if (c1 != null && c2 != null && c1.size > 1) {
                        if (xy) {
                            scopeP1.reset()
                            for (i in c1.indices) {
                                val s1 = c1[i].let { if (it.isFinite()) it.coerceIn(-1.2f, 1.2f) else 0f }
                                val s2 = c2[i].let { if (it.isFinite()) it.coerceIn(-1.2f, 1.2f) else 0f }
                                val x = (s1 * 0.45f + 0.5f) * w
                                val y = (-s2 * 0.45f + 0.5f) * h
                                if (i == 0) scopeP1.moveTo(x, y) else scopeP1.lineTo(x, y)
                            }
                            drawPath(scopeP1, CowRackColors.Turquoise, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
                        } else {
                            scopeP1.reset()
                            scopeP2.reset()
                            for (i in c1.indices) {
                                val s1 = c1[i].let { if (it.isFinite()) it.coerceIn(-1.2f, 1.2f) else 0f }
                                val s2 = c2[i].let { if (it.isFinite()) it.coerceIn(-1.2f, 1.2f) else 0f }
                                val x = (i.toFloat() / (c1.size - 1)) * w
                                val y1 = (0.5f - s1 * 0.44f) * h
                                val y2 = (0.5f - s2 * 0.44f) * h
                                if (i == 0) { scopeP1.moveTo(x, y1); scopeP2.moveTo(x, y2) }
                                else { scopeP1.lineTo(x, y1); scopeP2.lineTo(x, y2) }
                            }
                            drawPath(scopeP2, CowRackColors.Amber.copy(alpha = 0.85f), style = Stroke(1.4.dp.toPx()))
                            drawPath(scopeP1, CowRackColors.Turquoise, style = Stroke(1.8.dp.toPx()))
                        }
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 36)
        }

        ModuleType.SPECTRUM -> {
            val pal = (module.params["palette"] ?: 0f).roundToInt()
            OledDisplayFrame(modifier = Modifier.fillMaxWidth().height(132.dp), borderColor = accent.copy(alpha = 0.5f)) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Upper Panadapter Bars
                    Canvas(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        val bars = telemetry.spectrumBars ?: return@Canvas
                        val bw = size.width / bars.size.coerceAtLeast(1)
                        for (i in bars.indices) {
                            val bh = bars[i].coerceIn(0.02f, 1f) * size.height
                            val col = when (pal) {
                                1 -> CowRackColors.Amber
                                2 -> Brush.verticalGradient(listOf(CowRackColors.Rose, CowRackColors.Amber, CowRackColors.Turquoise))
                                else -> null
                            }
                            if (col is Brush) {
                                drawRect(col, Offset(i * bw, size.height - bh), Size((bw - 1f).coerceAtLeast(1f), bh))
                            } else {
                                val c = if (pal == 1) CowRackColors.Amber else CowRackColors.Turquoise
                                drawRect(c, Offset(i * bw, size.height - bh), Size((bw - 1f).coerceAtLeast(1f), bh))
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    // Lower Scrolling Waterfall Spectrogram
                    Canvas(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        val rows = telemetry.waterfallRows ?: return@Canvas
                        if (rows.isEmpty()) return@Canvas
                        val rh = size.height / 18f
                        for (rIdx in rows.indices) {
                            val row = rows[rIdx]
                            val bw = size.width / row.size.coerceAtLeast(1)
                            for (cIdx in row.indices) {
                                val v = row[cIdx].coerceIn(0f, 1f)
                                val color = when {
                                    v > 0.72f -> CowRackColors.Amber
                                    v > 0.35f -> CowRackColors.Turquoise
                                    else -> Color(0xFF102A3A).copy(alpha = (v * 3f).coerceIn(0.08f, 1f))
                                }
                                drawRect(color, Offset(cIdx * bw, rIdx * rh), Size(bw, rh + 0.5f))
                            }
                        }
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 32)
        }

        ModuleType.SEQ_FISH -> {
            OledDisplayFrame(modifier = Modifier.fillMaxWidth().height(128.dp), borderColor = Color(0xFF38BDF8)) {
                Canvas(modifier = Modifier.fillMaxSize().background(Color(0xFF061522))) {
                    // Center scanner beam
                    drawLine(
                        color = CowRackColors.Turquoise.copy(alpha = 0.5f),
                        start = Offset(size.width * 0.5f, 0f),
                        end = Offset(size.width * 0.5f, size.height),
                        strokeWidth = 1.5.dp.toPx()
                    )
                    val fish = telemetry.fishList.orEmpty()
                    val colors = listOf(CowRackColors.Turquoise, CowRackColors.Amber, CowRackColors.Rose, CowRackColors.Violet, CowRackColors.Sky, CowRackColors.Emerald)
                    for (f in fish) {
                        val cx = f.x * size.width
                        val cy = f.y * size.height
                        val c = colors[f.hueIndex % colors.size]
                        if (f.flashing) {
                            drawCircle(Color.White.copy(alpha = 0.45f), 11.dp.toPx(), Offset(cx, cy))
                        }
                        drawOval(c, Offset(cx - 7.dp.toPx(), cy - 3.5.dp.toPx()), Size(14.dp.toPx(), 7.dp.toPx()))
                        drawCircle(Color.Black, 1.3.dp.toPx(), Offset(cx + 3.dp.toPx(), cy - 1.dp.toPx()))
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 35)
        }

        ModuleType.SEQ_LOTTO -> {
            OledDisplayFrame(modifier = Modifier.fillMaxWidth().height(128.dp), borderColor = accent.copy(alpha = 0.6f)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension * 0.44f
                    val c = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(Color(0xFF283244), r, c, style = Stroke(2.dp.toPx()))
                    val balls = telemetry.lottoBalls.orEmpty()
                    for (b in balls) {
                        val bx = b.x * size.width
                        val by = b.y * size.height
                        drawCircle(
                            color = if (b.active) CowRackColors.Amber else CowRackColors.Turquoise.copy(alpha = 0.85f),
                            radius = if (b.active) 7.dp.toPx() else 5.dp.toPx(),
                            center = Offset(bx, by)
                        )
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 35)
        }

        ModuleType.EUCLID -> {
            OledDisplayFrame(modifier = Modifier.fillMaxWidth().height(92.dp), borderColor = accent.copy(alpha = 0.5f)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val ringColors = listOf(CowRackColors.Turquoise, CowRackColors.Amber, CowRackColors.Rose, CowRackColors.Violet)
                    val curStep = telemetry.activeStep.coerceAtLeast(0)
                    for (ch in 0..3) {
                        val len = (module.params["s${ch + 1}"] ?: 16f).roundToInt().coerceIn(1, 16)
                        val hits = (module.params["f${ch + 1}"] ?: 4f).roundToInt().coerceIn(0, len)
                        val rot = (module.params["r${ch + 1}"] ?: 0f).roundToInt().coerceIn(0, 15)
                        val rad = size.minDimension * (0.16f + ch * 0.095f)
                        drawCircle(ringColors[ch].copy(alpha = 0.16f), rad, Offset(cx, cy), style = Stroke(1.dp.toPx()))
                        for (s in 0 until len) {
                            val a = (s.toFloat() / len) * 2f * PI.toFloat() - PI.toFloat() / 2f
                            val px = cx + cos(a) * rad
                            val py = cy + sin(a) * rad
                            val hit = EuclidDsp.isHit(s, len, hits, rot)
                            val activeNow = (curStep % len) == s
                            drawCircle(
                                color = if (activeNow && hit) Color.White else if (hit) ringColors[ch] else Color(0xFF283040),
                                radius = if (hit) 2.8.dp.toPx() else 1.4.dp.toPx(),
                                center = Offset(px, py)
                            )
                        }
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 30)
        }

        ModuleType.CLOCK -> {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                SmallActionChip("SYNCH", accent) { onCommand("synch", "") }
                val running = (module.params["run"] ?: 1f) >= 0.5f
                SmallActionChip(if (running) "STOP" else "RUN", if (running) CowRackColors.Turquoise else CowRackColors.Rose) {
                    onParamChange("run", if (running) 0f else 1f, true)
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, filterOutIds = setOf("run"), knobSize = 34)
        }

        ModuleType.MIDI -> {
            val latestHex = midiLog.firstOrNull()?.hex ?: "READY · BLE & USB"
            OledDisplayFrame(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(latestHex, color = CowRackColors.Turquoise, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, maxLines = 1)
                        Text(midiLog.firstOrNull()?.summary ?: "Tap BLE button to pair gear", color = CowRackColors.TextSecondary, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(CowRackColors.Turquoise)
                            .clickable { onOpenMidiDialog() }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Bluetooth, null, tint = Color.Black, modifier = Modifier.size(11.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("BLE", color = Color.Black, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            // 4x4 CC Learn slots
            Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
                for (r in 0..3) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
                        for (c in 0..3) {
                            val slot = r * 4 + c
                            val ccNum = mappedCcSlots.getOrElse(slot) { slot + 1 }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(CowRackColors.BgCard)
                                    .border(0.7.dp, CowRackColors.BorderHairline, RoundedCornerShape(3.dp))
                                    .clickable { onMidiModuleSlotLearn(slot) }
                                    .padding(vertical = 3.dp)
                            ) {
                                Text("CC$ccNum", color = CowRackColors.TextPrimary, fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 32)
        }

        ModuleType.KEYBD_1, ModuleType.KEYBD_2 -> {
            val is4Oct = module.type == ModuleType.KEYBD_2
            val keyCount = if (is4Oct) 24 else 13
            Text(
                text = "Tap keys to play (Oct ${(module.params["octave"] ?: 4f).roundToInt()})",
                color = CowRackColors.TextSecondary,
                fontSize = 8.5.sp
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF0A0C10))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(1.5.dp)
            ) {
                for (k in 0 until keyCount) {
                    val semi = k % 12
                    val isSharp = semi in setOf(1, 3, 6, 8, 10)
                    val active = telemetry.activeStep == k && telemetry.ledLevel > 0.1f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(if (isSharp) 0.65f else 1f)
                            .clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp))
                            .background(
                                when {
                                    active -> accent
                                    isSharp -> Color(0xFF1E222D)
                                    else -> Color(0xFFE5E7EB)
                                }
                            )
                            .pointerInput(module.id, k) {
                                detectTapGestures(
                                    onPress = {
                                        onCommand("note_down", k.toString())
                                        tryAwaitRelease()
                                        onCommand("note_up", k.toString())
                                    }
                                )
                            }
                    )
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 35)
        }

        ModuleType.TOUCH -> {
            var dotPos by remember { mutableStateOf(Offset(0.5f, 0.5f)) }
            OledDisplayFrame(modifier = Modifier.fillMaxWidth().height(112.dp), borderColor = accent.copy(alpha = 0.6f)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(module.id) {
                            detectDragGestures(
                                onDragStart = { p ->
                                    val nx = (p.x / size.width).coerceIn(0f, 1f)
                                    val ny = (1f - p.y / size.height).coerceIn(0f, 1f)
                                    dotPos = Offset(nx, ny)
                                    onCommand("touch", "$nx,$ny")
                                },
                                onDragEnd = { onCommand("release", "") },
                                onDragCancel = { onCommand("release", "") },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                                    val ny = (1f - change.position.y / size.height).coerceIn(0f, 1f)
                                    dotPos = Offset(nx, ny)
                                    onCommand("touch", "$nx,$ny")
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = dotPos.x * size.width
                        val cy = (1f - dotPos.y) * size.height
                        drawLine(accent.copy(alpha = 0.35f), Offset(cx, 0f), Offset(cx, size.height), 1.dp.toPx())
                        drawLine(accent.copy(alpha = 0.35f), Offset(0f, cy), Offset(size.width, cy), 1.dp.toPx())
                        drawCircle(accent, 7.dp.toPx(), Offset(cx, cy))
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 32)
        }

        ModuleType.BTNS -> {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                for (r in 0..2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        for (c in 0..1) {
                            val idx = r * 2 + c
                            var down by remember { mutableStateOf(false) }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (down) accent else CowRackColors.BgCard)
                                    .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(5.dp))
                                    .pointerInput(module.id, idx) {
                                        detectTapGestures(
                                            onPress = {
                                                down = true
                                                onCommand("down", idx.toString())
                                                tryAwaitRelease()
                                                down = false
                                                onCommand("up", idx.toString())
                                            }
                                        )
                                    }
                            ) {
                                Text("B${idx + 1}", color = if (down) Color.Black else CowRackColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn)
        }

        ModuleType.DTMF -> {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
                for (r in 0..3) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
                        for (c in 0..3) {
                            val idx = r * 4 + c
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(26.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(CowRackColors.BgCard)
                                    .border(0.8.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                                    .pointerInput(module.id, idx) {
                                        detectTapGestures(
                                            onPress = {
                                                onCommand("key_down", idx.toString())
                                                tryAwaitRelease()
                                                onCommand("key_up", "")
                                            }
                                        )
                                    }
                            ) {
                                Text(DtmfDsp.LABELS[idx], color = CowRackColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 33)
        }

        ModuleType.SAMPLER -> {
            OledDisplayFrame(modifier = Modifier.fillMaxWidth().height(54.dp), borderColor = accent.copy(alpha = 0.5f)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val wf = telemetry.waveformPreview
                    if (wf != null && wf.isNotEmpty()) {
                        val bw = size.width / wf.size
                        for (i in wf.indices) {
                            val bh = (wf[i] * size.height).coerceAtLeast(2f)
                            drawRect(accent.copy(alpha = 0.85f), Offset(i * bw, (size.height - bh) / 2f), Size((bw - 1f).coerceAtLeast(1f), bh))
                        }
                    }
                    val phX = telemetry.playhead01 * size.width
                    drawLine(Color.White, Offset(phX, 0f), Offset(phX, size.height), 1.5.dp.toPx())
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                SmallActionChip(if (telemetry.recording) "STOP REC" else "REC", if (telemetry.recording) CowRackColors.RedAlert else CowRackColors.Rose) {
                    onCommand("toggle_rec", "")
                }
                SmallActionChip("AUTO", accent) { onCommand("auto_chop", "") }
                SmallActionChip("ZER", accent) { onCommand("zero_snap", "") }
                SmallActionChip("WAV+", CowRackColors.Turquoise) { onImportWav() }
                SmallActionChip("SAVE", CowRackColors.Sky) { onExportWav() }
            }
            // 12 finger-drum slice pads
            Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
                for (r in 0..2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
                        for (c in 0..3) {
                            val pad = r * 4 + c
                            val active = telemetry.activeStep == pad
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(22.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (active) accent.copy(alpha = 0.35f) else CowRackColors.BgCard)
                                    .border(0.8.dp, if (active) accent else CowRackColors.BorderHairline, RoundedCornerShape(3.dp))
                                    .pointerInput(module.id, pad) {
                                        detectTapGestures(
                                            onPress = {
                                                onCommand("pad_down", pad.toString())
                                                tryAwaitRelease()
                                                onCommand("pad_up", "")
                                            }
                                        )
                                    }
                            ) {
                                Text("S${pad + 1}", color = CowRackColors.TextPrimary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 30)
        }

        ModuleType.TAPE -> {
            OledDisplayFrame(modifier = Modifier.fillMaxWidth().height(54.dp), borderColor = accent.copy(alpha = 0.55f)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp)) {
                    // Cassette spinning reels visualization
                    Canvas(modifier = Modifier.size(44.dp)) {
                        val r = size.minDimension * 0.35f
                        drawCircle(CowRackColors.TextSecondary, r, Offset(size.width * 0.28f, size.height * 0.5f), style = Stroke(1.8.dp.toPx()))
                        drawCircle(CowRackColors.TextSecondary, r, Offset(size.width * 0.72f, size.height * 0.5f), style = Stroke(1.8.dp.toPx()))
                        val a = telemetry.tapeSeconds * 6f
                        drawLine(accent, Offset(size.width * 0.28f, size.height * 0.5f), Offset(size.width * 0.28f + cos(a) * r, size.height * 0.5f + sin(a) * r), 1.5.dp.toPx())
                        drawLine(accent, Offset(size.width * 0.72f, size.height * 0.5f), Offset(size.width * 0.72f + cos(a) * r, size.height * 0.5f + sin(a) * r), 1.5.dp.toPx())
                    }
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text(
                            text = String.format("%05.1f s", telemetry.tapeSeconds),
                            color = if (telemetry.recording) CowRackColors.RedAlert else CowRackColors.Turquoise,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = when {
                                telemetry.recording -> "RECORDING"
                                telemetry.playing -> "PLAYING"
                                else -> "STOPPED"
                            },
                            color = CowRackColors.TextSecondary,
                            fontSize = 8.sp
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                SmallActionChip("PLAY", if (telemetry.playing && !telemetry.recording) CowRackColors.Turquoise else CowRackColors.BgCard) { onCommand("play", "") }
                SmallActionChip("REC", if (telemetry.recording) CowRackColors.RedAlert else CowRackColors.Rose) { onCommand("rec", "") }
                SmallActionChip("STOP", CowRackColors.TextSecondary) { onCommand("stop", "") }
                SmallActionChip("REW", CowRackColors.TextSecondary) { onCommand("rewind", "") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                SmallActionChip("-0.1s", CowRackColors.TextSecondary) { onCommand("nudge_back", "") }
                SmallActionChip("+0.1s", CowRackColors.TextSecondary) { onCommand("nudge_fwd", "") }
                SmallActionChip("WAV+", CowRackColors.Turquoise) { onImportWav() }
                SmallActionChip("EXP", CowRackColors.Amber) { onExportWav() }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 31)
        }

        ModuleType.SPEECH -> {
            val rawWords = module.customData["words"] ?: FormantSpeechSynth.DEFAULT_WORDS.joinToString("|")
            val words = remember(rawWords) { rawWords.split("|").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { FormantSpeechSynth.DEFAULT_WORDS } }
            val idx = (module.params["wordIdx"] ?: 0f).roundToInt().coerceIn(0, words.lastIndex)
            var showAddWord by remember { mutableStateOf(false) }
            var newWordText by remember { mutableStateOf("") }

            OledDisplayFrame(modifier = Modifier.fillMaxWidth()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Text("SP0256 VOCAL TRACT", color = CowRackColors.TextMuted, fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
                    Text(words[idx], color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, maxLines = 1)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                SmallActionChip("<", CowRackColors.TextSecondary) {
                    onParamChange("wordIdx", ((idx - 1 + words.size) % words.size).toFloat(), false)
                }
                SmallActionChip("SPEAK", accent) { onCommand("trig", "") }
                SmallActionChip(">", CowRackColors.TextSecondary) {
                    onParamChange("wordIdx", ((idx + 1) % words.size).toFloat(), false)
                }
                SmallActionChip("+WRD", CowRackColors.Turquoise) { showAddWord = true }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, filterOutIds = setOf("wordIdx"), knobSize = 34)

            if (showAddWord) {
                AlertDialog(
                    onDismissRequest = { showAddWord = false },
                    containerColor = CowRackColors.BgPanel,
                    title = { Text("Add Speech Word", color = CowRackColors.TextPrimary) },
                    text = {
                        OutlinedTextField(
                            value = newWordText,
                            onValueChange = { newWordText = it },
                            label = { Text("Word or short phrase") },
                            singleLine = true
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            if (newWordText.isNotBlank()) {
                                val updated = (words + newWordText.trim().uppercase()).joinToString("|")
                                onCustomDataChange("words", updated)
                                onCommand("add_word", newWordText.trim().uppercase())
                            }
                            newWordText = ""
                            showAddWord = false
                        }) { Text("Add", color = CowRackColors.Turquoise) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddWord = false }) { Text("Cancel") }
                    }
                )
            }
        }

        ModuleType.RADIO -> {
            OledDisplayFrame(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text(telemetry.radioTrackInfo.ifEmpty { "Online Radio & HF Synth" }, color = accent, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(3.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF1A2230))) {
                        Box(modifier = Modifier.fillMaxWidth(telemetry.radioBufferFill.coerceIn(0.08f, 1f)).fillMaxHeight().background(CowRackColors.Turquoise))
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 35)
        }

        ModuleType.SEQ_STEP -> {
            val notesStr = module.customData["notes"] ?: "48,55,51,58,60,55,53,50"
            val gatesStr = module.customData["gates"] ?: "1,1,1,1,1,0,1,1"
            val notes = remember(notesStr) { notesStr.split(",").mapNotNull { it.toIntOrNull() }.let { if (it.size == 8) it else listOf(48, 55, 51, 58, 60, 55, 53, 50) } }
            val gates = remember(gatesStr) { gatesStr.split(",").map { it == "1" }.let { if (it.size == 8) it else List(8) { true } } }
            val noteNames = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
                for (s in 0..7) {
                    val active = telemetry.activeStep == s
                    val m = notes[s]
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (active) accent.copy(alpha = 0.25f) else CowRackColors.BgCard)
                            .border(0.7.dp, if (active) accent else CowRackColors.BorderHairline, RoundedCornerShape(4.dp))
                            .padding(vertical = 3.dp)
                    ) {
                        Text(
                            text = "${noteNames[m % 12]}${m / 12 - 1}",
                            color = CowRackColors.TextPrimary,
                            fontSize = 7.5.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.clickable {
                                val next = notes.toMutableList()
                                next[s] = if (next[s] >= 72) 36 else next[s] + 2
                                onCustomDataChange("notes", next.joinToString(","))
                            }
                        )
                        Spacer(Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(if (gates[s]) accent else Color(0xFF283040))
                                .clickable {
                                    val nextG = gates.toMutableList()
                                    nextG[s] = !nextG[s]
                                    onCustomDataChange("gates", nextG.joinToString(",") { if (it) "1" else "0" })
                                }
                        )
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 33)
        }

        ModuleType.SEQ_TECH -> {
            var selStep by remember { mutableIntStateOf(0) }
            val notes = remember(module.customData["notes"]) {
                (module.customData["notes"] ?: "0,0,12,0,3,0,7,10,0,0,12,7,5,3,0,10")
                    .split(",").mapNotNull { it.toIntOrNull() }.let { if (it.size == 16) it else List(16) { 0 } }
            }
            val gatesStr = module.customData["gates"] ?: "1111101111111011"
            val accStr = module.customData["accents"] ?: "1000001000100010"
            val sldStr = module.customData["slides"] ?: "0010000100010000"
            val names = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                for (row in 0..1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        for (col in 0..7) {
                            val s = row * 8 + col
                            val playNow = telemetry.activeStep == s
                            val gOn = gatesStr.getOrNull(s) == '1'
                            val aOn = accStr.getOrNull(s) == '1'
                            val currentNotes by rememberUpdatedState(notes)
                            val currentOnCustomDataChange by rememberUpdatedState(onCustomDataChange)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        when {
                                            playNow -> accent
                                            selStep == s -> accent.copy(alpha = 0.35f)
                                            gOn -> CowRackColors.BgCard
                                            else -> Color(0xFF0E1117)
                                        }
                                    )
                                    .border(0.8.dp, if (aOn) CowRackColors.Amber else CowRackColors.BorderHairline, RoundedCornerShape(4.dp))
                                    .clickable { selStep = s }
                                    .pointerInput(s) {
                                        var dragAccum = 0f
                                        val stepPx = 18.dp.toPx()
                                        detectVerticalDragGestures(
                                            onDragStart = {
                                                selStep = s
                                                dragAccum = 0f
                                            },
                                            onVerticalDrag = { change, dragAmount ->
                                                change.consume()
                                                dragAccum -= dragAmount
                                                val delta = (dragAccum / stepPx).toInt()
                                                if (delta != 0) {
                                                    dragAccum -= delta * stepPx
                                                    val m = currentNotes.toMutableList()
                                                    m[s] = ((m[s] + delta) % 12 + 12) % 12
                                                    currentOnCustomDataChange("notes", m.joinToString(","))
                                                }
                                            }
                                        )
                                    }
                            ) {
                                Text(names[notes[s] % 12], color = if (playNow) Color.Black else CowRackColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                SmallActionChip("NOTE+", accent) {
                    val m = notes.toMutableList(); m[selStep] = (m[selStep] + 1) % 12
                    onCustomDataChange("notes", m.joinToString(","))
                }
                SmallActionChip("GATE", if (gatesStr.getOrNull(selStep) == '1') CowRackColors.Turquoise else CowRackColors.TextMuted) {
                    val arr = gatesStr.padEnd(16, '1').toCharArray()
                    arr[selStep] = if (arr[selStep] == '1') '0' else '1'
                    onCustomDataChange("gates", String(arr))
                }
                SmallActionChip("ACC", if (accStr.getOrNull(selStep) == '1') CowRackColors.Amber else CowRackColors.TextMuted) {
                    val arr = accStr.padEnd(16, '0').toCharArray()
                    arr[selStep] = if (arr[selStep] == '1') '0' else '1'
                    onCustomDataChange("accents", String(arr))
                }
                SmallActionChip("SLIDE", if (sldStr.getOrNull(selStep) == '1') CowRackColors.Violet else CowRackColors.TextMuted) {
                    val arr = sldStr.padEnd(16, '0').toCharArray()
                    arr[selStep] = if (arr[selStep] == '1') '0' else '1'
                    onCustomDataChange("slides", String(arr))
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 31)
        }

        ModuleType.SEQ_DRUM -> {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
                for (t in 0..7) {
                    val rowStr = (module.customData["r$t"] ?: when (t) {
                        0 -> "1000100010001000"
                        1 -> "0000100000001000"
                        2 -> "1010101010101010"
                        else -> "0000000000000000"
                    }).padEnd(16, '0')
                    Row(horizontalArrangement = Arrangement.spacedBy(1.5.dp), modifier = Modifier.fillMaxWidth()) {
                        for (s in 0..15) {
                            val on = rowStr[s] == '1'
                            val playNow = telemetry.activeStep == s
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(
                                        when {
                                            playNow && on -> Color.White
                                            on -> accent
                                            playNow -> accent.copy(alpha = 0.25f)
                                            s % 4 == 0 -> Color(0xFF232936)
                                            else -> Color(0xFF141820)
                                        }
                                    )
                                    .clickable {
                                        val arr = rowStr.toCharArray()
                                        arr[s] = if (arr[s] == '1') '0' else '1'
                                        onCustomDataChange("r$t", String(arr))
                                    }
                            )
                        }
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 30)
        }

        ModuleType.SEQ_GRID -> {
            val bits = telemetry.customGridBits
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
                for (y in 0..7) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
                        for (x in 0..7) {
                            val bitIdx = y * 8 + x
                            val on = ((bits ushr bitIdx) and 1L) != 0L
                            val activeNow = telemetry.activeStep == bitIdx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(
                                        when {
                                            activeNow -> Color.White
                                            on -> accent
                                            else -> Color(0xFF171C25)
                                        }
                                    )
                                    .clickable {
                                        val toggled = bits xor (1L shl bitIdx)
                                        onCustomDataChange("bits", toggled.toString())
                                    }
                            )
                        }
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 31)
        }

        ModuleType.SEQ_CHORD -> {
            val roots = remember(module.customData["roots"]) {
                (module.customData["roots"] ?: "0,9,5,7,0,4,5,7").split(",").mapNotNull { it.toIntOrNull() }.let { if (it.size == 8) it else listOf(0, 9, 5, 7, 0, 4, 5, 7) }
            }
            val types = remember(module.customData["types"]) {
                (module.customData["types"] ?: "0,1,2,4,3,1,2,4").split(",").mapNotNull { it.toIntOrNull() }.let { if (it.size == 8) it else listOf(0, 1, 2, 4, 3, 1, 2, 4) }
            }
            val names = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
            Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
                for (r in 0..1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
                        for (c in 0..3) {
                            val s = r * 4 + c
                            val active = telemetry.activeStep == s
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (active) accent.copy(alpha = 0.3f) else CowRackColors.BgCard)
                                    .border(0.8.dp, if (active) accent else CowRackColors.BorderHairline, RoundedCornerShape(4.dp))
                                    .padding(vertical = 8.dp)
                            ) {
                                Text(
                                    text = names[roots[s] % 12],
                                    color = CowRackColors.TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable {
                                        val next = roots.toMutableList(); next[s] = (next[s] + 1) % 12
                                        onCustomDataChange("roots", next.joinToString(","))
                                    }
                                )
                                Text(
                                    text = SeqChordDsp.CHORD_TYPES[types[s] % 8],
                                    color = accent,
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.clickable {
                                        val next = types.toMutableList(); next[s] = (next[s] + 1) % 8
                                        onCustomDataChange("types", next.joinToString(","))
                                    }
                                )
                            }
                        }
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 33)
        }

        ModuleType.SEQ_ROLL -> {
            val steps = remember(module.customData["steps"]) {
                (module.customData["steps"] ?: "0,-1,7,10,12,-1,7,3,5,-1,7,10,12,10,7,3")
                    .split(",").mapNotNull { it.toIntOrNull() }.let { if (it.size == 16) it else List(16) { 0 } }
            }
            val names = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B", "C2", "D2", "E2", "G2")
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                for (r in 0..1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        for (c in 0..7) {
                            val s = r * 8 + c
                            val active = telemetry.activeStep == s
                            val v = steps[s]
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (active) accent else if (v >= 0) CowRackColors.BgCard else Color(0xFF0E1117))
                                    .border(0.8.dp, if (v >= 0) accent.copy(alpha = 0.5f) else CowRackColors.BorderHairline, RoundedCornerShape(4.dp))
                                    .clickable {
                                        val next = steps.toMutableList()
                                        next[s] = if (next[s] >= 15) -1 else next[s] + 1
                                        onCustomDataChange("steps", next.joinToString(","))
                                    }
                            ) {
                                Text(
                                    text = if (v >= 0) names[v.coerceIn(0, 15)] else "--",
                                    color = if (active) Color.Black else CowRackColors.TextPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 33)
        }

        ModuleType.SEQ_TWEAK -> {
            var activeLane by remember { mutableIntStateOf(0) }
            val laneStr = module.customData["l$activeLane"] ?: "0.5,0.7,0.9,0.8,0.6,0.3,0.1,0.2,0.4,0.6,0.8,0.95,0.75,0.5,0.35,0.45"
            val vals = remember(laneStr) {
                laneStr.split(",").mapNotNull { it.toFloatOrNull() }.let { if (it.size == 16) it else List(16) { 0.5f } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (l in 0..3) {
                    SmallActionChip("L${l + 1}", if (activeLane == l) accent else CowRackColors.TextMuted) { activeLane = l }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(CowRackColors.BgOled)
                    .padding(4.dp)
            ) {
                for (s in 0..15) {
                    val v = vals[s].coerceIn(0.05f, 1f)
                    val active = telemetry.activeStep == s
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable {
                                val next = vals.toMutableList()
                                next[s] = ((next[s] + 0.2f) % 1.05f).coerceIn(0.05f, 1f)
                                onCustomDataChange("l$activeLane", next.joinToString(",") { String.format("%.2f", it) })
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .fillMaxHeight(v)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (active) Color.White else accent)
                        )
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 33)
        }

        ModuleType.QUANT -> {
            val scaleIdx = (module.params["scale"] ?: 2f).roundToInt()
            val mask = module.customData["mask"]?.toIntOrNull() ?: ScaleQuantizer.maskForScale(scaleIdx)
            val names = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
                for (n in 0..11) {
                    val on = (mask and (1 shl n)) != 0
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (on) accent else CowRackColors.BgCard)
                            .clickable {
                                val toggled = mask xor (1 shl n)
                                onCustomDataChange("mask", toggled.toString())
                            }
                    ) {
                        Text(names[n], color = if (on) Color.Black else CowRackColors.TextMuted, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 33)
        }

        ModuleType.SOL -> {
            val mask = module.customData["solMask"]?.toIntOrNull() ?: 0b111111111
            Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
                for (r in 0..2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
                        for (c in 0..2) {
                            val idx = r * 3 + c
                            val on = (mask and (1 shl idx)) != 0
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(24.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (on) accent else CowRackColors.BgCard)
                                    .clickable {
                                        onCustomDataChange("solMask", (mask xor (1 shl idx)).toString())
                                    }
                            ) {
                                Text("${ScaleQuantizer.SOLFEGGIO_FREQS[idx].toInt()}", color = if (on) Color.Black else CowRackColors.TextSecondary, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn)
        }

        ModuleType.LABEL -> {
            var editing by remember { mutableStateOf(false) }
            var title by remember(module.customData["title"]) { mutableStateOf(module.customData["title"] ?: "RACK NOTES") }
            var body by remember(module.customData["body"]) { mutableStateOf(module.customData["body"] ?: "Tap to edit performance notes, patch hints, or BPM markings.") }
            OledDisplayFrame(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp)
                    .clickable { editing = true },
                borderColor = accent.copy(alpha = 0.5f)
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                    Text(title, color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    Spacer(Modifier.height(4.dp))
                    Text(body, color = CowRackColors.TextPrimary, fontSize = 10.sp, lineHeight = 14.sp)
                }
            }
            if (editing) {
                AlertDialog(
                    onDismissRequest = { editing = false },
                    containerColor = CowRackColors.BgPanel,
                    title = { Text("Edit Rack Note", color = CowRackColors.TextPrimary) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                            OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Notes") }, minLines = 3)
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            onCustomDataChange("title", title)
                            onCustomDataChange("body", body)
                            editing = false
                        }) { Text("Save", color = CowRackColors.Turquoise) }
                    },
                    dismissButton = {
                        TextButton(onClick = { editing = false }) { Text("Cancel") }
                    }
                )
            }
        }

        ModuleType.PLUCK -> {
            val eng = (module.params["engine"] ?: 0f).roundToInt()
            val struct = module.params["structure"] ?: 0.35f
            val brt = module.params["brightness"] ?: 0.65f
            OledDisplayFrame(
                modifier = Modifier.fillMaxWidth().height(54.dp),
                borderColor = accent.copy(alpha = 0.45f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp)) {
                    val ringsPath = remember { Path() }
                    Canvas(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        val cy = size.height * 0.5f
                        val pts = 24
                        ringsPath.reset()
                        for (k in 0 until pts) {
                            val x = size.width * k / (pts - 1).toFloat()
                            val env = 1f - k / (pts - 1f)
                            val amp = sin(k * (1.2f + struct * 2.5f)) * env * (0.28f + brt * 0.65f) * cy
                            if (k == 0) ringsPath.moveTo(x, cy + amp) else ringsPath.lineTo(x, cy + amp)
                        }
                        drawLine(Color.White.copy(alpha = 0.1f), Offset(0f, cy), Offset(size.width, cy))
                        drawPath(ringsPath, accent, style = Stroke(width = 1.8f, cap = StrokeCap.Round))
                    }
                    Spacer(Modifier.width(4.dp))
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = if (eng == 0) "STRING" else "MODAL",
                            color = accent,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        SmallActionChip("STRUM", CowRackColors.Amber) {
                            onCommand("strum", "")
                        }
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 33)
        }

        ModuleType.WT_VCO -> {
            val bankIdx = (module.params["bank"] ?: 0f).roundToInt()
            val bankName = module.type.params.firstOrNull()?.steppedLabels?.getOrNull(bankIdx) ?: "WT"
            OledDisplayFrame(
                modifier = Modifier.fillMaxWidth().height(58.dp),
                borderColor = accent.copy(alpha = 0.45f)
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(horizontal = 3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(bankName, color = accent, fontSize = 8.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                        SmallActionChip("WAV+", CowRackColors.Turquoise) { onImportWav() }
                    }
                    val wtPath = remember { Path() }
                    Canvas(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        val pts = telemetry.wavetablePreview
                        val cy = size.height * 0.5f
                        wtPath.reset()
                        if (pts != null && pts.size >= 4) {
                            for (k in pts.indices) {
                                val x = size.width * k / (pts.size - 1).coerceAtLeast(1)
                                val y = cy - pts[k].coerceIn(-1f, 1f) * (cy * 0.8f)
                                if (k == 0) wtPath.moveTo(x, y) else wtPath.lineTo(x, y)
                            }
                        } else {
                            for (k in 0..31) {
                                val x = size.width * k / 31f
                                val y = cy - sin(k * 0.2f) * (cy * 0.7f)
                                if (k == 0) wtPath.moveTo(x, y) else wtPath.lineTo(x, y)
                            }
                        }
                        drawPath(wtPath, CowRackColors.Turquoise, style = Stroke(width = 1.8f, cap = StrokeCap.Round))
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 33)
        }

        ModuleType.MATHS -> {
            val r1 = (module.params["rise1"] ?: 0.02f).coerceIn(0.001f, 3f)
            val f1 = (module.params["fall1"] ?: 0.28f).coerceIn(0.002f, 4f)
            val r4 = (module.params["rise4"] ?: 0.05f).coerceIn(0.001f, 3f)
            val f4 = (module.params["fall4"] ?: 0.45f).coerceIn(0.002f, 4f)
            OledDisplayFrame(
                modifier = Modifier.fillMaxWidth().height(54.dp),
                borderColor = accent.copy(alpha = 0.45f)
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(horizontal = 3.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("FUNCTION / LOGIC", color = CowRackColors.TextSecondary, fontSize = 7.5.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                        SmallActionChip("TRG1", CowRackColors.Turquoise) { onCommand("trig1", "") }
                        SmallActionChip("TRG4", CowRackColors.Amber) { onCommand("trig4", "") }
                    }
                    val p1 = remember { Path() }
                    val p4 = remember { Path() }
                    Canvas(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        val mid = (r1 / (r1 + f1)).coerceIn(0.1f, 0.85f) * size.width
                        p1.reset()
                        p1.moveTo(0f, size.height * 0.9f)
                        p1.lineTo(mid, size.height * 0.14f)
                        p1.lineTo(size.width, size.height * 0.9f)
                        val mid4 = (r4 / (r4 + f4)).coerceIn(0.1f, 0.85f) * size.width
                        p4.reset()
                        p4.moveTo(0f, size.height * 0.9f)
                        p4.lineTo(mid4, size.height * 0.22f)
                        p4.lineTo(size.width, size.height * 0.9f)
                        drawPath(p1, CowRackColors.Turquoise, style = Stroke(width = 1.6f, cap = StrokeCap.Round))
                        drawPath(p4, CowRackColors.Amber, style = Stroke(width = 1.6f, cap = StrokeCap.Round))
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 29)
        }

        ModuleType.EQ_COMP -> {
            val g1 = (module.params["lowDb"] ?: 1.5f) / 12f
            val g2 = (module.params["lMidDb"] ?: 0f) / 12f
            val g3 = (module.params["hMidDb"] ?: 0.5f) / 12f
            val g4 = (module.params["highDb"] ?: 1.5f) / 12f
            val gr = telemetry.gainReductionDb.coerceIn(0f, 18f)
            OledDisplayFrame(
                modifier = Modifier.fillMaxWidth().height(54.dp),
                borderColor = accent.copy(alpha = 0.45f)
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(horizontal = 3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("4-BAND EQ · COMP", color = accent, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                        Text("GR -${String.format("%.1f", gr)}dB", color = CowRackColors.Rose, fontSize = 7.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    }
                    val eqPath = remember { Path() }
                    Canvas(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        val cy = size.height * 0.52f
                        val scale = size.height * 0.36f
                        eqPath.reset()
                        eqPath.moveTo(0f, cy - g1 * scale)
                        eqPath.lineTo(size.width * 0.22f, cy - g1 * scale)
                        eqPath.lineTo(size.width * 0.48f, cy - g2 * scale)
                        eqPath.lineTo(size.width * 0.76f, cy - g3 * scale)
                        eqPath.lineTo(size.width, cy - g4 * scale)
                        drawLine(Color.White.copy(alpha = 0.12f), Offset(0f, cy), Offset(size.width, cy))
                        drawPath(eqPath, CowRackColors.Turquoise, style = Stroke(width = 1.8f, cap = StrokeCap.Round))
                        // Gain Reduction Bar along top
                        val grW = (gr / 18f) * size.width
                        if (grW > 1f) {
                            drawRect(CowRackColors.Rose, Offset(size.width - grW, 0f), Size(grW, 3.dp.toPx()))
                        }
                    }
                }
            }
            StandardParamsGrid(module, accent, ccBindings, midiLearnTarget, onParamChange, onStartMidiLearn, knobSize = 30)
        }

        else -> {
            // Clean modern Eurorack knob & switch layout for all synth/utility/effect/mixer modules
            StandardParamsGrid(
                module = module,
                accent = accent,
                ccBindings = ccBindings,
                midiLearnTarget = midiLearnTarget,
                onParamChange = onParamChange,
                onStartMidiLearn = onStartMidiLearn,
                knobSize = if (module.type.params.size > 10) 30 else 36
            )
            if (module.type.params.isEmpty()) {
                Text(
                    text = module.type.displayName,
                    color = CowRackColors.TextSecondary,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun SmallActionChip(label: String, color: Color, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(CowRackColors.BgCard)
            .border(0.8.dp, color.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}
