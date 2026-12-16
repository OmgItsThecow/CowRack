package com.cowrack.ui.components

import android.content.res.Configuration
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
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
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
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun RackCanvasView(
    patch: RackPatch,
    telemetry: EngineTelemetry,
    selectedModuleId: String?,
    cableOpacity: Float,
    groupSelectMode: Boolean = false,
    groupSelectedIds: Set<String> = emptySet(),
    highlightSignalPath: Boolean = false,
    nextCableColorIdx: Int = 0,
    cableColorMode: Int = 0,
    midiLearnTarget: Pair<String, String>?,
    midiLog: List<MidiMessageLogEntry>,
    mappedCcSlots: IntArray,
    onSelectModule: (String?) -> Unit,
    onFocusModule: (String) -> Unit = {},
    onToggleGroupSelect: (String) -> Unit = {},
    onDuplicateGroup: () -> Unit = {},
    onMoveGroupToRow: (Int) -> Unit = {},
    onDeleteGroup: () -> Unit = {},
    onSaveGroupAsSubRack: () -> Unit = {},
    onClearGroup: () -> Unit = {},
    onToggleHighlightPath: () -> Unit = {},
    onSelectCableColor: (Int) -> Unit = {},
    onCycleCableColorMode: () -> Unit = {},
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
    onOpenAddModuleForRow: (Int) -> Unit,
    onViewportLayoutChanged: (Boolean, Float) -> Unit = { _, _ -> }
) {
    var zoom by remember { mutableFloatStateOf(0.92f) }
    var panOffset by remember { mutableStateOf(Offset(24f, 20f)) }
    var showColorPicker by remember { mutableStateOf(false) }

    var rackRootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var rackContentSize by remember { mutableStateOf(IntSize.Zero) }
    val jackPositions = remember { mutableStateMapOf<Pair<String, String>, Offset>() }
    val jackRefs = remember { mutableStateMapOf<Pair<String, String>, PortRef>() }

    var dragSource by remember { mutableStateOf<PortRef?>(null) }
    var dragCurrentPos by remember { mutableStateOf<Offset?>(null) }
    var dragHoveredTarget by remember { mutableStateOf<PortRef?>(null) }
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val isPortrait = if (viewportSize.width > 0 && viewportSize.height > 0) {
        viewportSize.height > viewportSize.width
    } else {
        configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    }
    val portraitMaxRowDp = if (viewportSize.width > 0) {
        val vpWidthDp = with(density) { viewportSize.width.toDp().value }
        ((vpWidthDp - 48f) / zoom.coerceAtLeast(0.45f)).coerceAtLeast(180f)
    } else {
        360f
    }
    LaunchedEffect(isPortrait, portraitMaxRowDp) {
        onViewportLayoutChanged(isPortrait, portraitMaxRowDp)
    }
    val textMeasurer = rememberTextMeasurer()

    fun findHoveredTarget(src: PortRef, pos: Offset): PortRef? {
        var bestRef: PortRef? = null
        var bestDist = 48f
        for ((key, jPos) in jackPositions) {
            val cand = jackRefs[key] ?: continue
            if (cand.direction == src.direction) continue
            if (cand.moduleId == src.moduleId && cand.portId == src.portId) continue
            val d = hypot(jPos.x - pos.x, jPos.y - pos.y)
            if (d < bestDist) {
                bestDist = d
                bestRef = cand
            }
        }
        return bestRef
    }

    fun clampPan(raw: Offset): Offset {
        val minX = min(-3600f, viewportSize.width - rackContentSize.width * zoom - 64f)
        val minY = min(-1600f, viewportSize.height - rackContentSize.height * zoom - 64f)
        return Offset(
            x = raw.x.coerceIn(minX, 360f),
            y = raw.y.coerceIn(minY, 260f)
        )
    }

    LaunchedEffect(dragSource) {
        if (dragSource == null) return@LaunchedEffect
        val edgeMarginPx = with(density) { 64.dp.toPx() }
        val maxSpeedPxPerSec = with(density) { 780.dp.toPx() }
        var lastFrameNs = 0L
        while (dragSource != null) {
            withFrameNanos { frameNs ->
                if (lastFrameNs == 0L) {
                    lastFrameNs = frameNs
                    return@withFrameNanos
                }
                val dt = ((frameNs - lastFrameNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastFrameNs = frameNs
                val cur = dragCurrentPos ?: return@withFrameNanos
                val src = dragSource ?: return@withFrameNanos
                if (viewportSize.width <= 0 || viewportSize.height <= 0) return@withFrameNanos

                val screenX = panOffset.x + cur.x * zoom
                val screenY = panOffset.y + cur.y * zoom

                var vx = 0f
                var vy = 0f
                if (screenX < edgeMarginPx) {
                    val t = ((edgeMarginPx - screenX) / edgeMarginPx).coerceIn(0f, 1f)
                    vx = maxSpeedPxPerSec * t
                } else if (screenX > viewportSize.width - edgeMarginPx) {
                    val t = ((screenX - (viewportSize.width - edgeMarginPx)) / edgeMarginPx).coerceIn(0f, 1f)
                    vx = -maxSpeedPxPerSec * t
                }
                if (screenY < edgeMarginPx) {
                    val t = ((edgeMarginPx - screenY) / edgeMarginPx).coerceIn(0f, 1f)
                    vy = maxSpeedPxPerSec * t
                } else if (screenY > viewportSize.height - edgeMarginPx) {
                    val t = ((screenY - (viewportSize.height - edgeMarginPx)) / edgeMarginPx).coerceIn(0f, 1f)
                    vy = -maxSpeedPxPerSec * t
                }

                if (vx != 0f || vy != 0f) {
                    val nextPan = clampPan(Offset(panOffset.x + vx * dt, panOffset.y + vy * dt))
                    val appliedDx = nextPan.x - panOffset.x
                    val appliedDy = nextPan.y - panOffset.y
                    if (appliedDx != 0f || appliedDy != 0f) {
                        panOffset = nextPan
                        val nextDragPos = cur + Offset(-appliedDx / zoom, -appliedDy / zoom)
                        dragCurrentPos = nextDragPos
                        dragHoveredTarget = findHoveredTarget(src, nextDragPos)
                    }
                }
            }
        }
    }
    val voiceBadgeLayouts: Map<Int, TextLayoutResult> = remember(textMeasurer) {
        (2..8).associateWith { ch ->
            textMeasurer.measure(
                text = "${ch}v",
                style = TextStyle(
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
            )
        }
    }

    // Trace active upstream & downstream signal path around selected module
    val (tracedModules, tracedCables) = remember(highlightSignalPath, selectedModuleId, patch.cables) {
        if (!highlightSignalPath || selectedModuleId == null) {
            emptySet<String>() to emptySet<String>()
        } else {
            val mSet = HashSet<String>().apply { add(selectedModuleId) }
            val cSet = HashSet<String>()
            val qDown = ArrayDeque<String>().apply { add(selectedModuleId) }
            val seenDown = HashSet<String>().apply { add(selectedModuleId) }
            while (qDown.isNotEmpty()) {
                val curId = qDown.removeFirst()
                for (c in patch.cables) {
                    if (c.fromModuleId == curId) {
                        cSet.add(c.id)
                        mSet.add(c.toModuleId)
                        if (seenDown.add(c.toModuleId)) qDown.addLast(c.toModuleId)
                    }
                }
            }
            val qUp = ArrayDeque<String>().apply { add(selectedModuleId) }
            val seenUp = HashSet<String>().apply { add(selectedModuleId) }
            while (qUp.isNotEmpty()) {
                val curId = qUp.removeFirst()
                for (c in patch.cables) {
                    if (c.toModuleId == curId) {
                        cSet.add(c.id)
                        mSet.add(c.fromModuleId)
                        if (seenUp.add(c.fromModuleId)) qUp.addLast(c.fromModuleId)
                    }
                }
            }
            mSet to cSet
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CowRackColors.BgChassis)
            .clipToBounds()
            .onSizeChanged { viewportSize = it }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoomChange, _ ->
                    val newZoom = (zoom * zoomChange).coerceIn(0.45f, 1.55f)
                    zoom = newZoom
                    panOffset = clampPan(Offset(panOffset.x + pan.x, panOffset.y + pan.y))
                }
            }
    ) {
        // Transformed Rack Case Surface (Modules + Overlaid Patch Cables in exact same coordinate space!)
        Box(
            modifier = Modifier
                .wrapContentSize(unbounded = true, align = Alignment.TopStart)
                .graphicsLayer(
                    translationX = panOffset.x,
                    translationY = panOffset.y,
                    scaleX = zoom,
                    scaleY = zoom,
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                )
                .onGloballyPositioned { coords ->
                    rackRootCoords = coords
                    rackContentSize = coords.size
                }
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                for (rowIdx in 0 until patch.rowCount) {
                    val rowModules = remember(patch.modules, rowIdx) {
                        patch.modules.filter { it.row == rowIdx }.sortedBy { it.slotIndex }
                    }
                    val subRows: List<List<ModuleInstance>> = remember(rowModules, isPortrait, portraitMaxRowDp) {
                        if (!isPortrait || rowModules.isEmpty()) {
                            listOf(rowModules)
                        } else {
                            val chunks = ArrayList<List<ModuleInstance>>()
                            var current = ArrayList<ModuleInstance>()
                            var usedDp = 0f
                            for (mod in rowModules) {
                                val modW = (mod.type.hpWidth * 13.5f).coerceAtLeast(156f)
                                val needed = if (current.isEmpty()) modW else (usedDp + 6f + modW)
                                if (current.isNotEmpty() && needed > portraitMaxRowDp) {
                                    chunks.add(current)
                                    current = ArrayList()
                                    usedDp = 0f
                                }
                                current.add(mod)
                                usedDp = if (current.size == 1) modW else (usedDp + 6f + modW)
                            }
                            if (current.isNotEmpty()) chunks.add(current)
                            chunks
                        }
                    }

                    for ((subIdx, subMods) in subRows.withIndex()) {
                        val isLastSubRow = subIdx == subRows.lastIndex
                        val subModsWidth = subMods.sumOf { (it.type.hpWidth * 13.5).coerceAtLeast(156.0) + 6.0 }
                        val showAddOnThisRail = isLastSubRow && (!isPortrait || subMods.isEmpty() || (subModsWidth + 76.0 <= portraitMaxRowDp))
                        val rowWidthDp = (subModsWidth + (if (showAddOnThisRail) 76.0 else 0.0) + 16.0).dp
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF0A0C10))
                                .border(1.5.dp, CowRackColors.BorderRail, RoundedCornerShape(8.dp))
                        ) {
                            EuroRail(modifier = Modifier.width(rowWidthDp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                for (mod in subMods) {
                                    val isDimmed = highlightSignalPath && selectedModuleId != null && mod.id !in tracedModules
                                    val isOutMod = mod.type == com.cowrack.model.ModuleType.OUT
                                    EurorackModuleCard(
                                        module = mod,
                                        telemetry = telemetry.moduleTelemetry[mod.id] ?: ModuleTelemetry(),
                                        dspCpuLoad = if (isOutMod) telemetry.dspCpuLoad else 0f,
                                        vuLeft = if (isOutMod) telemetry.vuLeft else 0f,
                                        vuRight = if (isOutMod) telemetry.vuRight else 0f,
                                        cables = patch.cables,
                                        cableRms = telemetry.cableRms,
                                        ccBindings = patch.ccBindings,
                                        midiLearnTarget = midiLearnTarget,
                                        midiLog = midiLog,
                                        mappedCcSlots = mappedCcSlots,
                                        dragSourcePort = dragSource,
                                        isSelected = selectedModuleId == mod.id,
                                        groupSelectMode = groupSelectMode,
                                        isGroupSelected = mod.id in groupSelectedIds,
                                        isDimmedByTrace = isDimmed,
                                        rowCount = patch.rowCount,
                                        onSelect = {
                                            if (groupSelectMode) onToggleGroupSelect(mod.id) else onSelectModule(mod.id)
                                        },
                                        onDoubleTapFocus = { onFocusModule(mod.id) },
                                        onOpenFocusSheet = { onFocusModule(mod.id) },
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
                                                val rel = runCatching { root.localPositionOf(coords, center) }.getOrNull()
                                                if (rel != null && rel.x.isFinite() && rel.y.isFinite()) {
                                                    val key = ref.moduleId to ref.portId
                                                    if (jackPositions[key] != rel) {
                                                        jackPositions[key] = rel
                                                    }
                                                    if (jackRefs[key] != ref) {
                                                        jackRefs[key] = ref
                                                    }
                                                }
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
                                                dragHoveredTarget = findHoveredTarget(src, next)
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

                                if (showAddOnThisRail) {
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
                            }
                            EuroRail(modifier = Modifier.width(rowWidthDp))
                        }

                        if (isLastSubRow && !showAddOnThisRail) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .width(120.dp)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF10131A))
                                    .border(1.dp, CowRackColors.BorderHairline, RoundedCornerShape(6.dp))
                                    .clickable { onOpenAddModuleForRow(rowIdx) }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Add, null, tint = CowRackColors.Turquoise, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("ADD ROW ${rowIdx + 1}", color = CowRackColors.TextSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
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
                        val rawRms = telemetry.cableRms[cable.id] ?: 0f
                        val rms = if (rawRms.isFinite()) rawRms.coerceIn(0f, 1f) else 0f
                        val dimmed = highlightSignalPath && selectedModuleId != null && cable.id !in tracedCables
                        val cableAlpha = if (dimmed) effOpacity * 0.15f else effOpacity
                        val channels = telemetry.cableChannels[cable.id] ?: 1
                        drawCatenaryCable(p1, p2, baseColor, cableAlpha, rms, channels, voiceBadgeLayouts)
                    }
                }

                // Active drag preview cable
                val src = dragSource
                val cur = dragCurrentPos
                if (src != null && cur != null) {
                    val pStart = jackPositions[src.moduleId to src.portId] ?: cur
                    val pEnd = dragHoveredTarget?.let { jackPositions[it.moduleId to it.portId] } ?: cur
                    val snapColor = if (dragHoveredTarget != null) CowRackColors.Turquoise else CowRackColors.Amber
                    drawCatenaryCable(pStart, pEnd, snapColor, 0.96f, 0.8f, 1, voiceBadgeLayouts)
                    drawCircle(snapColor, 9f, pEnd)
                }
            }
        }

        // Group Action Floating Bar (bottom-center when GROUP multi-select active)
        if (groupSelectMode) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(CowRackColors.BgPanel.copy(alpha = 0.95f))
                    .border(1.2.dp, CowRackColors.Amber, RoundedCornerShape(18.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "${groupSelectedIds.size} SEL",
                    color = CowRackColors.Amber,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
                GroupActionBtn("DUP", CowRackColors.Turquoise, enabled = groupSelectedIds.isNotEmpty()) {
                    onDuplicateGroup()
                }
                if (patch.rowCount > 1) {
                    val firstRow = patch.modules.firstOrNull { it.id in groupSelectedIds }?.row ?: 0
                    val nextRow = (firstRow + 1) % patch.rowCount
                    GroupActionBtn("ROW ${nextRow + 1}", CowRackColors.Sky, enabled = groupSelectedIds.isNotEmpty()) {
                        onMoveGroupToRow(nextRow)
                    }
                }
                GroupActionBtn("SAVE SUB", CowRackColors.Amber, enabled = groupSelectedIds.isNotEmpty()) {
                    onSaveGroupAsSubRack()
                }
                GroupActionBtn("DEL", CowRackColors.Rose, enabled = groupSelectedIds.isNotEmpty()) {
                    onDeleteGroup()
                }
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Exit Group Mode",
                    tint = CowRackColors.TextSecondary,
                    modifier = Modifier.size(16.dp).clickable { onClearGroup() }
                )
            }
        }

        // Cable Color Swatch Picker Popover + Floating Controls (bottom-right)
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
        ) {
            if (showColorPicker) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(CowRackColors.BgPanel.copy(alpha = 0.96f))
                        .border(1.dp, CowRackColors.BorderRail, RoundedCornerShape(16.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    for (idx in CablePalette.COLORS.indices) {
                        val c = CablePalette.colorAt(idx)
                        val active = cableColorMode == 1 && nextCableColorIdx == idx
                        Box(
                            modifier = Modifier
                                .size(if (active) 20.dp else 16.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(if (active) 2.dp else 0.6.dp, if (active) Color.White else Color.Black, CircleShape)
                                .clickable {
                                    onSelectCableColor(idx)
                                    showColorPicker = false
                                }
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = when (cableColorMode) {
                            0 -> "MODE: CYCLE"
                            1 -> "MODE: PICK"
                            else -> "MODE: KIND"
                        },
                        color = CowRackColors.Turquoise,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(CowRackColors.BgCard)
                            .clickable { onCycleCableColorMode() }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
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
                val zoomPct = if (zoom.isFinite()) (zoom * 100f).roundToInt() else 92
                Text(
                    text = "${zoomPct}%",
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
                Spacer(Modifier.width(2.dp))
                // TRACE Signal Chain Toggle
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (highlightSignalPath) CowRackColors.Amber.copy(alpha = 0.22f) else CowRackColors.BgCard)
                        .border(0.7.dp, if (highlightSignalPath) CowRackColors.Amber else CowRackColors.BorderHairline, RoundedCornerShape(10.dp))
                        .clickable { onToggleHighlightPath() }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Icon(Icons.Default.Timeline, null, tint = if (highlightSignalPath) CowRackColors.Amber else CowRackColors.TextSecondary, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("TRACE", color = if (highlightSignalPath) CowRackColors.Amber else CowRackColors.TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                // Cable Color Picker Pill
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(CablePalette.colorAt(nextCableColorIdx))
                        .border(1.dp, if (showColorPicker) Color.White else CowRackColors.BorderRail, CircleShape)
                        .clickable { showColorPicker = !showColorPicker }
                )
                // Cable Opacity Pill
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
                    val opPct = if (cableOpacity.isFinite()) (cableOpacity * 100).roundToInt() else 86
                    Text("${opPct}%", color = CowRackColors.Turquoise, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace)
                }
                if (patch.rowCount < 8) {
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
}

@Composable
private fun GroupActionBtn(label: String, color: Color, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (enabled) color.copy(alpha = 0.16f) else CowRackColors.BgCard)
            .border(0.8.dp, if (enabled) color else CowRackColors.BorderHairline, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 7.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = if (enabled) color else CowRackColors.TextMuted,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCatenaryCable(
    p1: Offset,
    p2: Offset,
    color: Color,
    alpha: Float,
    signalGlow: Float,
    channels: Int,
    voiceLayouts: Map<Int, TextLayoutResult>
) {
    val dist = hypot(p2.x - p1.x, p2.y - p1.y)
    val sag = (38f + dist * 0.22f).coerceAtMost(185f)
    val ctrl1 = Offset(p1.x + (p2.x - p1.x) * 0.25f, maxOf(p1.y, p2.y) * 0.25f + p1.y * 0.75f + sag)
    val ctrl2 = Offset(p1.x + (p2.x - p1.x) * 0.75f, maxOf(p1.y, p2.y) * 0.25f + p2.y * 0.75f + sag)

    val path = Path().apply {
        moveTo(p1.x, p1.y)
        cubicTo(ctrl1.x, ctrl1.y, ctrl2.x, ctrl2.y, p2.x, p2.y)
    }

    if (channels > 1) {
        val strands = min(channels, 4)
        drawPath(path, Color.Black.copy(alpha = 0.48f * alpha), style = Stroke(width = 11.5f, cap = StrokeCap.Round))
        if (signalGlow > 0.08f) {
            drawPath(path, color.copy(alpha = (0.42f * signalGlow * alpha).coerceIn(0f, 0.48f)), style = Stroke(width = 14f, cap = StrokeCap.Round))
        }
        val midOffset = (strands - 1) * 0.5f
        for (s in 0 until strands) {
            val dOff = (s - midOffset) * 2.3f
            val sp = Path().apply {
                moveTo(p1.x, p1.y + dOff * 0.45f)
                cubicTo(ctrl1.x, ctrl1.y + dOff, ctrl2.x, ctrl2.y + dOff, p2.x, p2.y + dOff * 0.45f)
            }
            val strandColor = if (s % 2 == 0) color else color.copy(alpha = 0.85f)
            drawPath(sp, strandColor.copy(alpha = alpha), style = Stroke(width = 2.6f, cap = StrokeCap.Round))
        }
    } else {
        drawPath(path, Color.Black.copy(alpha = 0.42f * alpha), style = Stroke(width = 7.5f, cap = StrokeCap.Round))
        if (signalGlow > 0.08f) {
            drawPath(path, color.copy(alpha = (0.38f * signalGlow * alpha).coerceIn(0f, 0.45f)), style = Stroke(width = 10f, cap = StrokeCap.Round))
        }
        drawPath(path, color.copy(alpha = alpha), style = Stroke(width = 4.2f, cap = StrokeCap.Round))
        drawPath(path, Color.White.copy(alpha = 0.24f * alpha), style = Stroke(width = 1.2f, cap = StrokeCap.Round))
    }

    // Plug collars
    drawCircle(color.copy(alpha = alpha), if (channels > 1) 6.5f else 5.5f, p1)
    drawCircle(color.copy(alpha = alpha), if (channels > 1) 6.5f else 5.5f, p2)

    // Voice count pill on polyphonic cables when visible
    if (channels > 1 && alpha > 0.22f && dist > 60f) {
        val measured = voiceLayouts[channels.coerceIn(2, 8)] ?: return
        val midX = 0.125f * p1.x + 0.375f * ctrl1.x + 0.375f * ctrl2.x + 0.125f * p2.x
        val midY = 0.125f * p1.y + 0.375f * ctrl1.y + 0.375f * ctrl2.y + 0.125f * p2.y
        val pw = measured.size.width + 10f
        val ph = measured.size.height + 4f
        drawRoundRect(
            color = Color(0xFF0A0E14).copy(alpha = (alpha * 0.92f).coerceIn(0f, 1f)),
            topLeft = Offset(midX - pw / 2f, midY - ph / 2f),
            size = Size(pw, ph),
            cornerRadius = CornerRadius(6f, 6f)
        )
        drawRoundRect(
            color = color.copy(alpha = alpha),
            topLeft = Offset(midX - pw / 2f, midY - ph / 2f),
            size = Size(pw, ph),
            cornerRadius = CornerRadius(6f, 6f),
            style = Stroke(width = 1.2f)
        )
        drawText(
            textLayoutResult = measured,
            color = color,
            topLeft = Offset(midX - measured.size.width / 2f, midY - measured.size.height / 2f),
            alpha = alpha
        )
    }
}
