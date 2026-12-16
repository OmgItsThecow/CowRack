package com.cowrack.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cowrack.dsp.EngineTelemetry
import com.cowrack.dsp.ModuleTelemetry
import com.cowrack.model.CablePalette
import com.cowrack.model.MidiCcBinding
import com.cowrack.model.MidiMessageLogEntry
import com.cowrack.model.ModuleInstance
import com.cowrack.model.PortRef
import com.cowrack.model.RackPatch
import com.cowrack.ui.theme.CowRackColors
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun RackCanvasView(
    patch: RackPatch,
    telemetry: EngineTelemetry,
    selectedModuleId: String?,
    cableOpacity: Float,
    midiLearnTarget: Pair<String, String>?,
    midiLog: List<MidiMessageLogEntry>,
    mappedCcSlots: IntArray,
    onSelectModule: (String?) -> Unit,
    onParamChange: (String, String, Float, Boolean) -> Unit,
    onCustomDataChange: (String, String, String) -> Unit,
    onCommand: (String, String, String) -> Unit,
    onStartMidiLearn: (String, String) -> Unit,
    onMidiModuleSlotLearn: (Int) -> Unit,
    onOpenMidiDialog: () -> Unit,
    onImportWav: (String) -> Unit,
    onExportWav: (String) -> Unit,
    onMoveModule: (String, Int, Int?) -> Unit,
    onDuplicateModule: (String) -> Unit,
    onDeleteModule: (String) -> Unit,
    onConnectPorts: (PortRef, PortRef) -> Unit,
    onDisconnectPort: (PortRef) -> Unit,
    onAddRow: () -> Unit,
    onCycleCableOpacity: () -> Unit,
    onOpenAddModuleForRow: (Int) -> Unit
) {
    var zoom by remember { mutableFloatStateOf(0.92f) }
    var panOffset by remember { mutableStateOf(Offset(24f, 20f)) }

    var rackRootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val jackPositions = remember { mutableStateMapOf<Pair<String, String>, Offset>() }
    val jackRefs = remember { mutableStateMapOf<Pair<String, String>, PortRef>() }

    var dragSource by remember { mutableStateOf<PortRef?>(null) }
    var dragCurrentPos by remember { mutableStateOf<Offset?>(null) }
    var dragHoveredTarget by remember { mutableStateOf<PortRef?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CowRackColors.BgChassis)
            .clipToBounds()
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoomChange, _ ->
                    val newZoom = (zoom * zoomChange).coerceIn(0.45f, 1.55f)
                    zoom = newZoom
                    panOffset = Offset(
                        x = (panOffset.x + pan.x).coerceIn(-3600f, 360f),
                        y = (panOffset.y + pan.y).coerceIn(-1600f, 260f)
                    )
                }
            }
    ) {
        // Transformed Rack Case Surface (Modules + Overlaid Patch Cables in exact same coordinate space!)
        Box(
            modifier = Modifier
                .graphicsLayer(
                    translationX = panOffset.x,
                    translationY = panOffset.y,
                    scaleX = zoom,
                    scaleY = zoom,
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                )
                .onGloballyPositioned { coords -> rackRootCoords = coords }
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                for (rowIdx in 0 until patch.rowCount) {
                    val rowModules = remember(patch.modules, rowIdx) {
                        patch.modules.filter { it.row == rowIdx }.sortedBy { it.slotIndex }
                    }
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0A0C10))
                            .border(1.5.dp, CowRackColors.BorderRail, RoundedCornerShape(8.dp))
                    ) {
                        EuroRail()
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            for (mod in rowModules) {
                                EurorackModuleCard(
                                    module = mod,
                                    telemetry = telemetry.moduleTelemetry[mod.id] ?: ModuleTelemetry(),
                                    dspCpuLoad = telemetry.dspCpuLoad,
                                    vuLeft = telemetry.vuLeft,
                                    vuRight = telemetry.vuRight,
                                    cables = patch.cables,
                                    cableRms = telemetry.cableRms,
                                    ccBindings = patch.ccBindings,
                                    midiLearnTarget = midiLearnTarget,
                                    midiLog = midiLog,
                                    mappedCcSlots = mappedCcSlots,
                                    dragSourcePort = dragSource,
                                    isSelected = selectedModuleId == mod.id,
                                    rowCount = patch.rowCount,
                                    onSelect = { onSelectModule(mod.id) },
                                    onDoubleTapFocus = {
                                        zoom = if (zoom < 1.1f) 1.25f else 0.85f
                                    },
                                    onParamChange = { pId, v, push -> onParamChange(mod.id, pId, v, push) },
                                    onCustomDataChange = { k, v -> onCustomDataChange(mod.id, k, v) },
                                    onCommand = { cmd, arg -> onCommand(mod.id, cmd, arg) },
                                    onStartMidiLearn = { pId -> onStartMidiLearn(mod.id, pId) },
                                    onMidiModuleSlotLearn = onMidiModuleSlotLearn,
                                    onOpenMidiDialog = onOpenMidiDialog,
                                    onImportWav = { onImportWav(mod.id) },
                                    onExportWav = { onExportWav(mod.id) },
                                    onMoveModule = { dSlot, targetRow -> onMoveModule(mod.id, dSlot, targetRow) },
                                    onDuplicateModule = { onDuplicateModule(mod.id) },
                                    onDeleteModule = { onDeleteModule(mod.id) },
                                    onJackPositioned = { ref, coords ->
                                        val root = rackRootCoords
                                        if (root != null && root.isAttached && coords.isAttached) {
                                            val center = Offset(coords.size.width / 2f, coords.size.height / 2f)
                                            val rel = root.localPositionOf(coords, center)
                                            val key = ref.moduleId to ref.portId
                                            jackPositions[key] = rel
                                            jackRefs[key] = ref
                                        }
                                    },
                                    onTapJack = { ref -> onDisconnectPort(ref) },
                                    onJackDragStart = { ref, _ ->
                                        val start = jackPositions[ref.moduleId to ref.portId]
                                        if (start != null) {
                                            dragSource = ref
                                            dragCurrentPos = start
                                            dragHoveredTarget = null
                                        }
                                    },
                                    onJackDragDelta = { delta ->
                                        val cur = dragCurrentPos ?: return@EurorackModuleCard
                                        val next = cur + delta
                                        dragCurrentPos = next
                                        val src = dragSource
                                        if (src != null) {
                                            var bestRef: PortRef? = null
                                            var bestDist = 48f
                                            for ((key, pos) in jackPositions) {
                                                val cand = jackRefs[key] ?: continue
                                                if (cand.direction == src.direction) continue
                                                if (cand.moduleId == src.moduleId && cand.portId == src.portId) continue
                                                val d = hypot(pos.x - next.x, pos.y - next.y)
                                                if (d < bestDist) {
                                                    bestDist = d
                                                    bestRef = cand
                                                }
                                            }
                                            dragHoveredTarget = bestRef
                                        }
                                    },
                                    onJackDragEnd = {
                                        val src = dragSource
                                        val tgt = dragHoveredTarget
                                        if (src != null && tgt != null) {
                                            onConnectPorts(src, tgt)
                                        }
                                        dragSource = null
                                        dragCurrentPos = null
                                        dragHoveredTarget = null
                                    }
                                )
                            }

                            // End-of-row Add Module Slot
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .width(76.dp)
                                    .height(372.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF10131A))
                                    .border(1.dp, CowRackColors.BorderHairline, RoundedCornerShape(6.dp))
                                    .clickable { onOpenAddModuleForRow(rowIdx) }
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.Add, null, tint = CowRackColors.Turquoise, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.height(4.dp))
                                    Text("ADD\nROW ${rowIdx + 1}", color = CowRackColors.TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        EuroRail()
                    }
                }
            }

            // Catenary Patch Cable Overlay Canvas (drawn directly over modules in rack space!)
            Canvas(modifier = Modifier.matchParentSize()) {
                val effOpacity = if (dragSource != null) max(cableOpacity, 0.45f) else cableOpacity
                if (effOpacity > 0.01f) {
                    for (cable in patch.cables) {
                        val p1 = jackPositions[cable.fromModuleId to cable.fromPortId] ?: continue
                        val p2 = jackPositions[cable.toModuleId to cable.toPortId] ?: continue
                        val baseColor = CablePalette.colorAt(cable.colorIndex)
                        val rms = (telemetry.cableRms[cable.id] ?: 0f).coerceIn(0f, 1f)
                        drawCatenaryCable(p1, p2, baseColor, effOpacity, rms)
                    }
                }

                // Active drag preview cable
                val src = dragSource
                val cur = dragCurrentPos
                if (src != null && cur != null) {
                    val pStart = jackPositions[src.moduleId to src.portId] ?: cur
                    val pEnd = dragHoveredTarget?.let { jackPositions[it.moduleId to it.portId] } ?: cur
                    val snapColor = if (dragHoveredTarget != null) CowRackColors.Turquoise else CowRackColors.Amber
                    drawCatenaryCable(pStart, pEnd, snapColor, 0.96f, 0.8f)
                    drawCircle(snapColor, 9f, pEnd)
                }
            }
        }

        // Compact Floating Zoom, Row Jump & Cable Opacity Bar (bottom-right)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(CowRackColors.BgPanel.copy(alpha = 0.92f))
                .border(1.dp, CowRackColors.BorderHairline, RoundedCornerShape(20.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Icon(
                imageVector = Icons.Default.ZoomOut,
                contentDescription = "Zoom Out",
                tint = CowRackColors.TextSecondary,
                modifier = Modifier.size(17.dp).clickable { zoom = (zoom - 0.15f).coerceIn(0.45f, 1.55f) }
            )
            Text(
                text = "${(zoom * 100f).roundToInt()}%",
                color = CowRackColors.TextPrimary,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.clickable {
                    zoom = 0.92f
                    panOffset = Offset(24f, 20f)
                }
            )
            Icon(
                imageVector = Icons.Default.ZoomIn,
                contentDescription = "Zoom In",
                tint = CowRackColors.TextSecondary,
                modifier = Modifier.size(17.dp).clickable { zoom = (zoom + 0.15f).coerceIn(0.45f, 1.55f) }
            )
            Spacer(Modifier.width(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(CowRackColors.BgCard)
                    .clickable { onCycleCableOpacity() }
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Icon(Icons.Default.Cable, null, tint = CowRackColors.Turquoise, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(3.dp))
                Text("${(cableOpacity * 100).roundToInt()}%", color = CowRackColors.Turquoise, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace)
            }
            if (patch.rowCount < 4) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(CowRackColors.BgCard)
                        .clickable { onAddRow() }
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text("+ROW", color = CowRackColors.Amber, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCatenaryCable(
    p1: Offset,
    p2: Offset,
    color: Color,
    alpha: Float,
    signalGlow: Float
) {
    val dist = hypot(p2.x - p1.x, p2.y - p1.y)
    val sag = (38f + dist * 0.22f).coerceAtMost(185f)
    val ctrl1 = Offset(p1.x + (p2.x - p1.x) * 0.25f, maxOf(p1.y, p2.y) * 0.25f + p1.y * 0.75f + sag)
    val ctrl2 = Offset(p1.x + (p2.x - p1.x) * 0.75f, maxOf(p1.y, p2.y) * 0.25f + p2.y * 0.75f + sag)

    val path = Path().apply {
        moveTo(p1.x, p1.y)
        cubicTo(ctrl1.x, ctrl1.y, ctrl2.x, ctrl2.y, p2.x, p2.y)
    }

    // Soft cable drop shadow
    drawPath(path, Color.Black.copy(alpha = 0.42f * alpha), style = Stroke(width = 7.5f, cap = StrokeCap.Round))
    // Outer signal-reactive glow
    if (signalGlow > 0.08f) {
        drawPath(path, color.copy(alpha = (0.38f * signalGlow * alpha).coerceIn(0f, 0.45f)), style = Stroke(width = 10f, cap = StrokeCap.Round))
    }
    // Braided core cable
    drawPath(path, color.copy(alpha = alpha), style = Stroke(width = 4.2f, cap = StrokeCap.Round))
    // Specular highlight thread
    drawPath(path, Color.White.copy(alpha = 0.24f * alpha), style = Stroke(width = 1.2f, cap = StrokeCap.Round))
    // Plug collars
    drawCircle(color.copy(alpha = alpha), 5.5f, p1)
    drawCircle(color.copy(alpha = alpha), 5.5f, p2)
}
