package com.cowrack.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.StateFlow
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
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
import com.cowrack.model.ModuleType
import com.cowrack.model.PortDirection
import com.cowrack.model.PortRef
import com.cowrack.model.RackPatch
import com.cowrack.ui.theme.CowRackColors
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.roundToInt

private data class DisplayRail(
    val logicalRowIdx: Int,
    val modules: List<ModuleInstance>,
    val usedHp: Int,
    val maxHp: Int,
    val showAddOnRail: Boolean,
    val showAddBelow: Boolean,
    val railWidthDp: Float
)

@Composable
fun RackCanvasView(
    patch: RackPatch,
    telemetryFlow: StateFlow<EngineTelemetry>,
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
    val telemetryState = telemetryFlow.collectAsState()
    var currentRowIdx by remember { mutableIntStateOf(0) }
    var currentColIdx by remember { mutableIntStateOf(0) }
    var showColorPicker by remember { mutableStateOf(false) }

    var rackRootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var rackContentSize by remember { mutableStateOf(IntSize.Zero) }
    val jackPositions = remember { mutableStateMapOf<Pair<String, String>, Offset>() }
    val railTopY = remember { mutableStateMapOf<Int, Float>() }
    val moduleLeftX = remember { mutableStateMapOf<String, Float>() }
    val addSlotLeftX = remember { mutableStateMapOf<Int, Float>() }

    var pendingPatchPort by remember { mutableStateOf<PortRef?>(null) }
    var showPatchHint by remember { mutableStateOf(true) }

    var isOverviewMode by remember { mutableStateOf(false) }
    var overviewScale by remember { mutableFloatStateOf(0.45f) }
    var overviewPanX by remember { mutableFloatStateOf(0f) }
    var overviewPanY by remember { mutableFloatStateOf(0f) }

    val density = LocalDensity.current
    val overviewPadPx = with(density) { 28.dp.toPx() }
    fun computeFitScale(): Float {
        if (viewportSize.width <= 0 || viewportSize.height <= 0 ||
            rackContentSize.width <= 0 || rackContentSize.height <= 0
        ) {
            return 0.45f
        }
        val availW = (viewportSize.width - overviewPadPx).coerceAtLeast(100f)
        val availH = (viewportSize.height - overviewPadPx).coerceAtLeast(100f)
        return min(availW / rackContentSize.width.toFloat(), availH / rackContentSize.height.toFloat())
            .coerceIn(0.16f, 0.85f)
    }
    fun resetOverviewFit() {
        val fit = computeFitScale()
        overviewScale = fit
        overviewPanX = (viewportSize.width - rackContentSize.width * fit) * 0.5f
        overviewPanY = (viewportSize.height - rackContentSize.height * fit) * 0.5f
    }
    fun enterOverviewMode() {
        pendingPatchPort = null
        resetOverviewFit()
        isOverviewMode = true
    }
    fun adjustOverviewZoom(factor: Float) {
        val minS = min(computeFitScale(), 0.16f)
        val newScale = (overviewScale * factor).coerceIn(minS, 0.92f)
        val ratio = newScale / overviewScale.coerceAtLeast(0.01f)
        val cx = viewportSize.width * 0.5f
        val cy = viewportSize.height * 0.5f
        overviewPanX = cx - (cx - overviewPanX) * ratio
        overviewPanY = cy - (cy - overviewPanY) * ratio
        overviewScale = newScale
    }
    val isPortrait = if (viewportSize.width > 0 && viewportSize.height > 0) {
        viewportSize.height > viewportSize.width
    } else {
        false
    }
    val portraitMaxRowDp = if (viewportSize.width > 0) {
        val vpWidthDp = with(density) { viewportSize.width.toDp().value }
        (vpWidthDp - 36f).coerceAtLeast(180f)
    } else {
        360f
    }
    LaunchedEffect(isPortrait, portraitMaxRowDp) {
        onViewportLayoutChanged(isPortrait, portraitMaxRowDp)
    }

    val textMeasurer = rememberTextMeasurer()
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

    // Build unified Eurorack display rails (104 HP per row, consistent across portrait and landscape)
    val maxRowHp = com.cowrack.model.RackLimits.MAX_ROW_HP
    val displayRails: List<DisplayRail> = remember(patch.modules, patch.rowCount) {
        val rails = ArrayList<DisplayRail>(patch.rowCount)
        for (rowIdx in 0 until patch.rowCount) {
            val rowModules = patch.modules.filter { it.row == rowIdx }.sortedBy { it.slotIndex }
            val usedHp = rowModules.sumOf { it.type.hpWidth }
            val modsWidth = rowModules.sumOf { (it.type.hpWidth * 13.5).coerceAtLeast(156.0) + 6.0 }.toFloat()
            val showAddOnThisRail = usedHp < maxRowHp || rowModules.isEmpty()
            val railW = (modsWidth + (if (showAddOnThisRail) 76f else 0f) + 16f).coerceAtLeast(220f)
            rails.add(
                DisplayRail(
                    logicalRowIdx = rowIdx,
                    modules = rowModules,
                    usedHp = usedHp,
                    maxHp = maxRowHp,
                    showAddOnRail = showAddOnThisRail,
                    showAddBelow = false,
                    railWidthDp = railW
                )
            )
        }
        rails
    }

    val safeRowIdx = currentRowIdx.coerceIn(0, (displayRails.size - 1).coerceAtLeast(0))
    val activeRail = displayRails.getOrNull(safeRowIdx)
    val maxColInActiveRow = if (activeRail == null) {
        0
    } else if (activeRail.modules.isEmpty()) {
        0
    } else if (activeRail.showAddOnRail) {
        activeRail.modules.size
    } else {
        (activeRail.modules.size - 1).coerceAtLeast(0)
    }
    val safeColIdx = currentColIdx.coerceIn(0, maxColInActiveRow)
    if (safeRowIdx != currentRowIdx) currentRowIdx = safeRowIdx
    if (safeColIdx != currentColIdx) currentColIdx = safeColIdx

    val padPx = with(density) { 12.dp.toPx() }
    val activeModId = activeRail?.modules?.getOrNull(safeColIdx)?.id
    val targetX = if (safeColIdx == 0) {
        0f
    } else if (activeModId != null) {
        val modX = moduleLeftX[activeModId] ?: 0f
        (-(modX - padPx)).coerceAtMost(0f)
    } else {
        val addX = addSlotLeftX[safeRowIdx] ?: 0f
        (-(addX - padPx)).coerceAtMost(0f)
    }
    val targetY = if (safeRowIdx == 0) {
        0f
    } else {
        val ry = railTopY[safeRowIdx] ?: 0f
        (-(ry - padPx)).coerceAtMost(0f)
    }

    val animX by animateFloatAsState(
        targetValue = targetX,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "rackStepX"
    )
    val animY by animateFloatAsState(
        targetValue = targetY,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "rackStepY"
    )
    val renderScale by animateFloatAsState(
        targetValue = if (isOverviewMode) overviewScale else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "rackOverviewScale"
    )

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

    val swipeThresholdPx = with(density) { 36.dp.toPx() }
    val latestDisplayRails by rememberUpdatedState(displayRails)
    val latestMaxCol by rememberUpdatedState(maxColInActiveRow)
    val latestIsOverview by rememberUpdatedState(isOverviewMode)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CowRackColors.BgChassis)
            .clipToBounds()
            .onSizeChanged { viewportSize = it }
            .pointerInput(Unit) {
                var accX = 0f
                var accY = 0f
                var stepped = false
                detectDragGestures(
                    onDragStart = {
                        accX = 0f
                        accY = 0f
                        stepped = false
                    },
                    onDragEnd = {
                        accX = 0f
                        accY = 0f
                        stepped = false
                    },
                    onDragCancel = {
                        accX = 0f
                        accY = 0f
                        stepped = false
                    },
                    onDrag = { change, dragAmount ->
                        if (latestIsOverview) return@detectDragGestures
                        change.consume()
                        if (stepped) return@detectDragGestures
                        accX += dragAmount.x
                        accY += dragAmount.y
                        if (hypot(accX, accY) >= swipeThresholdPx) {
                            stepped = true
                            val rails = latestDisplayRails
                            val maxCol = latestMaxCol
                            if (abs(accY) > abs(accX)) {
                                // Natural vertical step: swipe up -> next row down (rack slides up), swipe down -> previous row up
                                val nextRow = if (accY < 0f) {
                                    (currentRowIdx + 1).coerceAtMost((rails.size - 1).coerceAtLeast(0))
                                } else {
                                    (currentRowIdx - 1).coerceAtLeast(0)
                                }
                                currentRowIdx = nextRow
                                val nextRail = rails.getOrNull(nextRow)
                                val nextMaxCol = when {
                                    nextRail == null || nextRail.modules.isEmpty() -> 0
                                    nextRail.showAddOnRail -> nextRail.modules.size
                                    else -> (nextRail.modules.size - 1).coerceAtLeast(0)
                                }
                                currentColIdx = currentColIdx.coerceIn(0, nextMaxCol)
                            } else {
                                // Natural horizontal step: swipe left -> next column (rack slides left), swipe right -> previous column
                                currentColIdx = if (accX < 0f) {
                                    (currentColIdx + 1).coerceAtMost(maxCol)
                                } else {
                                    (currentColIdx - 1).coerceAtLeast(0)
                                }
                            }
                        }
                    }
                )
            }
    ) {
        // Structured Rack Case Surface stepped by (Row, Col) or zoomed out in panoramic overview
        Box(
            modifier = Modifier
                .wrapContentSize(unbounded = true, align = Alignment.TopStart)
                .graphicsLayer(
                    transformOrigin = TransformOrigin(0f, 0f),
                    scaleX = renderScale,
                    scaleY = renderScale,
                    translationX = if (isOverviewMode) overviewPanX else animX,
                    translationY = if (isOverviewMode) overviewPanY else animY
                )
                .onGloballyPositioned { coords ->
                    rackRootCoords = coords
                    if (rackContentSize != coords.size) {
                        rackContentSize = coords.size
                    }
                }
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                for ((railIdx, rail) in displayRails.withIndex()) {
                    Column(
                        modifier = Modifier
                            .onGloballyPositioned { coords ->
                                val root = rackRootCoords
                                if (root != null && root.isAttached && coords.isAttached) {
                                    val rel = runCatching { root.localPositionOf(coords, Offset.Zero) }.getOrNull()
                                    if (rel != null && rel.y.isFinite() && railTopY[railIdx] != rel.y) {
                                        railTopY[railIdx] = rel.y
                                    }
                                }
                            }
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0A0C10))
                            .border(1.5.dp, CowRackColors.BorderRail, RoundedCornerShape(8.dp))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .width(rail.railWidthDp.dp)
                                .background(Color(0xFF131720))
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "ROW ${rail.logicalRowIdx + 1}",
                                color = CowRackColors.TextSecondary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        EuroRail(modifier = Modifier.width(rail.railWidthDp.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.height(IntrinsicSize.Max).padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            for (mod in rail.modules) {
                                val isDimmed = highlightSignalPath && selectedModuleId != null && mod.id !in tracedModules
                                val isOutMod = mod.type == ModuleType.OUT
                                Box(
                                    modifier = Modifier.onGloballyPositioned { coords ->
                                        val root = rackRootCoords
                                        if (root != null && root.isAttached && coords.isAttached) {
                                            val rel = runCatching { root.localPositionOf(coords, Offset.Zero) }.getOrNull()
                                            if (rel != null && rel.x.isFinite() && moduleLeftX[mod.id] != rel.x) {
                                                moduleLeftX[mod.id] = rel.x
                                            }
                                        }
                                    }
                                ) {
                                    EurorackModuleCard(
                                        module = mod,
                                        telemetryState = telemetryState,
                                        cables = patch.cables,
                                        ccBindings = patch.ccBindings,
                                        midiLearnTarget = midiLearnTarget,
                                        midiLog = midiLog,
                                        mappedCcSlots = mappedCcSlots,
                                        dragSourcePort = pendingPatchPort,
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
                                                }
                                            }
                                        },
                                        onTapJack = { ref ->
                                            val pending = pendingPatchPort
                                            when {
                                                pending == null -> {
                                                    pendingPatchPort = ref
                                                }
                                                pending.moduleId == ref.moduleId && pending.portId == ref.portId -> {
                                                    val hasCable = patch.cables.any {
                                                        (it.fromModuleId == ref.moduleId && it.fromPortId == ref.portId) ||
                                                            (it.toModuleId == ref.moduleId && it.toPortId == ref.portId)
                                                    }
                                                    if (hasCable) onDisconnectPort(ref)
                                                    pendingPatchPort = null
                                                }
                                                pending.direction != ref.direction -> {
                                                    onConnectPorts(pending, ref)
                                                    pendingPatchPort = null
                                                }
                                                else -> {
                                                    pendingPatchPort = ref
                                                }
                                            }
                                        },
                                        onLongPressJack = { ref ->
                                            onDisconnectPort(ref)
                                            if (pendingPatchPort?.moduleId == ref.moduleId && pendingPatchPort?.portId == ref.portId) {
                                                pendingPatchPort = null
                                            }
                                        }
                                    )
                                    if (isOverviewMode) {
                                        CartoonOverviewModuleOverlay(
                                            module = mod,
                                            isDimmed = isDimmed,
                                            modifier = Modifier.matchParentSize()
                                        )
                                    }
                                }
                            }

                            if (rail.showAddOnRail) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .onGloballyPositioned { coords ->
                                            val root = rackRootCoords
                                            if (root != null && root.isAttached && coords.isAttached) {
                                                val rel = runCatching { root.localPositionOf(coords, Offset.Zero) }.getOrNull()
                                                if (rel != null && rel.x.isFinite() && addSlotLeftX[railIdx] != rel.x) {
                                                    addSlotLeftX[railIdx] = rel.x
                                                }
                                            }
                                        }
                                        .width(76.dp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF10131A))
                                        .border(1.dp, CowRackColors.BorderHairline, RoundedCornerShape(6.dp))
                                        .clickable { onOpenAddModuleForRow(rail.logicalRowIdx) }
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Default.Add, null, tint = CowRackColors.Turquoise, modifier = Modifier.size(22.dp))
                                        Spacer(Modifier.height(4.dp))
                                        Text("ADD\nROW ${rail.logicalRowIdx + 1}", color = CowRackColors.TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        EuroRail(modifier = Modifier.width(rail.railWidthDp.dp))
                    }

                    if (rail.showAddBelow) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .width(120.dp)
                                .height(44.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF10131A))
                                .border(1.dp, CowRackColors.BorderHairline, RoundedCornerShape(6.dp))
                                .clickable { onOpenAddModuleForRow(rail.logicalRowIdx) }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Add, null, tint = CowRackColors.Turquoise, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("ADD ROW ${rail.logicalRowIdx + 1}", color = CowRackColors.TextSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Catenary Patch Cable Overlay Canvas (drawn directly over modules in rack space!)
            val reusableCablePath = remember { Path() }
            Canvas(modifier = Modifier.matchParentSize()) {
                if (cableOpacity > 0.01f) {
                    val tele = telemetryState.value
                    for (cable in patch.cables) {
                        val p1 = jackPositions[cable.fromModuleId to cable.fromPortId] ?: continue
                        val p2 = jackPositions[cable.toModuleId to cable.toPortId] ?: continue
                        val baseColor = CablePalette.colorAt(cable.colorIndex)
                        val rawRms = tele.cableRms[cable.id] ?: 0f
                        val rms = if (rawRms.isFinite()) rawRms.coerceIn(0f, 1f) else 0f
                        val dimmed = highlightSignalPath && selectedModuleId != null && cable.id !in tracedCables
                        val cableAlpha = if (dimmed) cableOpacity * 0.15f else cableOpacity
                        val channels = tele.cableChannels[cable.id] ?: 1
                        drawCatenaryCable(p1, p2, baseColor, cableAlpha, rms, channels, voiceBadgeLayouts, reusableCablePath)
                    }
                }

                // Highlight ring on pending tap-to-patch source jack
                pendingPatchPort?.let { src ->
                    jackPositions[src.moduleId to src.portId]?.let { p ->
                        drawCircle(CowRackColors.Amber, 16f, p, style = Stroke(width = 3f))
                    }
                }
            }
        }

        // Read-Only Panoramic Overview Shield: blocks all knob/slider/jack/button interactions while zoomed out
        if (isOverviewMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { centroid, pan, zoom, _ ->
                            val oldScale = overviewScale
                            val minS = min(computeFitScale(), 0.16f)
                            val newScale = (oldScale * zoom).coerceIn(minS, 0.92f)
                            val ratio = newScale / oldScale.coerceAtLeast(0.01f)
                            overviewPanX = centroid.x - (centroid.x - overviewPanX) * ratio + pan.x
                            overviewPanY = centroid.y - (centroid.y - overviewPanY) * ratio + pan.y
                            overviewScale = newScale
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = { isOverviewMode = false }
                        )
                    }
            )
        }

        // Panoramic Overview Read-Only Banner (top-center when zoomed out)
        if (isOverviewMode) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp, start = 12.dp, end = 12.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(CowRackColors.BgPanel.copy(alpha = 0.94f))
                    .border(1.2.dp, CowRackColors.Amber, RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Visibility,
                    contentDescription = null,
                    tint = CowRackColors.Amber,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "OVERVIEW • READ-ONLY",
                    color = CowRackColors.Amber,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "100%",
                    color = Color.Black,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(CowRackColors.Amber)
                        .clickable { isOverviewMode = false }
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        // Active Tap-to-Patch Banner (top-center when a jack is selected)
        if (pendingPatchPort != null && showPatchHint) {
            showPatchHint = false
        }
        if (!isOverviewMode && pendingPatchPort == null && showPatchHint) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp, start = 12.dp, end = 12.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(CowRackColors.BgPanel.copy(alpha = 0.88f))
                    .border(0.8.dp, CowRackColors.BorderHairline, RoundedCornerShape(14.dp))
                    .clickable { showPatchHint = false }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Cable,
                    contentDescription = null,
                    tint = CowRackColors.Turquoise,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "Tap a jack to patch cables",
                    color = CowRackColors.TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss hint",
                    tint = CowRackColors.TextMuted,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        pendingPatchPort?.let { src ->
            val mod = patch.modules.firstOrNull { it.id == src.moduleId }
            val portLabel = mod?.type?.portById(src.portId)?.label ?: src.portId
            val targetDir = if (src.direction == PortDirection.OUTPUT) "INPUT" else "OUTPUT"
            val hasCable = patch.cables.any {
                (it.fromModuleId == src.moduleId && it.fromPortId == src.portId) ||
                    (it.toModuleId == src.moduleId && it.toPortId == src.portId)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp, start = 12.dp, end = 12.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(CowRackColors.BgPanel.copy(alpha = 0.96f))
                    .border(1.2.dp, CowRackColors.Turquoise, RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "PATCH: ${mod?.type?.code ?: ""} $portLabel -> Tap $targetDir",
                    color = CowRackColors.Turquoise,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                if (hasCable) {
                    Text(
                        text = "UNPLUG",
                        color = CowRackColors.Rose,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(CowRackColors.Rose.copy(alpha = 0.16f))
                            .clickable {
                                onDisconnectPort(src)
                                pendingPatchPort = null
                            }
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Cancel Patch",
                    tint = CowRackColors.TextSecondary,
                    modifier = Modifier.size(16.dp).clickable { pendingPatchPort = null }
                )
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

        // Cable Color Swatch Picker Popover + Trackpad Row/Col HUD (bottom-right)
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(CowRackColors.BgPanel.copy(alpha = 0.94f))
                    .border(1.2.dp, CowRackColors.BorderHairline, RoundedCornerShape(24.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                if (isOverviewMode) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(CowRackColors.BgCard)
                            .border(0.9.dp, CowRackColors.BorderHairline, RoundedCornerShape(10.dp))
                            .clickable { adjustOverviewZoom(0.82f) }
                            .padding(horizontal = 9.dp, vertical = 7.dp)
                    ) {
                        Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out", tint = CowRackColors.TextPrimary, modifier = Modifier.size(18.dp))
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(CowRackColors.BgCard)
                            .border(0.9.dp, CowRackColors.BorderHairline, RoundedCornerShape(10.dp))
                            .clickable { resetOverviewFit() }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = "FIT ${(overviewScale * 100f).roundToInt()}%",
                            color = CowRackColors.Amber,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(CowRackColors.BgCard)
                            .border(0.9.dp, CowRackColors.BorderHairline, RoundedCornerShape(10.dp))
                            .clickable { adjustOverviewZoom(1.22f) }
                            .padding(horizontal = 9.dp, vertical = 7.dp)
                    ) {
                        Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In", tint = CowRackColors.TextPrimary, modifier = Modifier.size(18.dp))
                    }
                }

                // Panoramic Read-Only Overview Toggle
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isOverviewMode) CowRackColors.Amber.copy(alpha = 0.22f) else CowRackColors.BgCard)
                        .border(0.9.dp, if (isOverviewMode) CowRackColors.Amber else CowRackColors.BorderHairline, RoundedCornerShape(12.dp))
                        .clickable {
                            if (isOverviewMode) {
                                isOverviewMode = false
                            } else {
                                enterOverviewMode()
                            }
                        }
                        .padding(horizontal = 11.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ZoomOutMap,
                        contentDescription = null,
                        tint = if (isOverviewMode) CowRackColors.Amber else CowRackColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (isOverviewMode) "EXIT VIEW" else "OVERVIEW",
                        color = if (isOverviewMode) CowRackColors.Amber else CowRackColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                // Show/Hide Cables Toggle (static label)
                val cablesVisible = cableOpacity > 0.5f
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (cablesVisible) CowRackColors.Turquoise.copy(alpha = 0.2f) else CowRackColors.BgCard)
                        .border(0.9.dp, if (cablesVisible) CowRackColors.Turquoise else CowRackColors.BorderHairline, RoundedCornerShape(12.dp))
                        .clickable { onCycleCableOpacity() }
                        .padding(horizontal = 11.dp, vertical = 7.dp)
                ) {
                    Icon(Icons.Default.Cable, null, tint = if (cablesVisible) CowRackColors.Turquoise else CowRackColors.TextSecondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (cablesVisible) "HIDE CABLES" else "SHOW CABLES", color = if (cablesVisible) CowRackColors.Turquoise else CowRackColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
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
    voiceLayouts: Map<Int, TextLayoutResult>,
    path: Path
) {
    val dist = hypot(p2.x - p1.x, p2.y - p1.y)
    val sag = (38f + dist * 0.22f).coerceAtMost(185f)
    val ctrl1 = Offset(p1.x + (p2.x - p1.x) * 0.25f, maxOf(p1.y, p2.y) * 0.25f + p1.y * 0.75f + sag)
    val ctrl2 = Offset(p1.x + (p2.x - p1.x) * 0.75f, maxOf(p1.y, p2.y) * 0.25f + p2.y * 0.75f + sag)

    path.reset()
    path.moveTo(p1.x, p1.y)
    path.cubicTo(ctrl1.x, ctrl1.y, ctrl2.x, ctrl2.y, p2.x, p2.y)

    if (channels > 1) {
        val strands = min(channels, 4)
        drawPath(path, Color.Black.copy(alpha = 0.48f * alpha), style = Stroke(width = 11.5f, cap = StrokeCap.Round))
        if (signalGlow > 0.08f) {
            drawPath(path, color.copy(alpha = (0.42f * signalGlow * alpha).coerceIn(0f, 0.48f)), style = Stroke(width = 14f, cap = StrokeCap.Round))
        }
        val midOffset = (strands - 1) * 0.5f
        for (s in 0 until strands) {
            val dOff = (s - midOffset) * 2.3f
            path.reset()
            path.moveTo(p1.x, p1.y + dOff * 0.45f)
            path.cubicTo(ctrl1.x, ctrl1.y + dOff, ctrl2.x, ctrl2.y + dOff, p2.x, p2.y + dOff * 0.45f)
            val strandColor = if (s % 2 == 0) color else color.copy(alpha = 0.85f)
            drawPath(path, strandColor.copy(alpha = alpha), style = Stroke(width = 2.6f, cap = StrokeCap.Round))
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

@Composable
private fun CartoonOverviewModuleOverlay(
    module: ModuleInstance,
    isDimmed: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = module.type.category.accentColor
    val alpha = if (isDimmed) 0.4f else 1f
    val cardBg = Color(0xFF1A2230)
    val inkColor = Color(0xFF090C11)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg.copy(alpha = alpha))
            .border(4.dp, inkColor.copy(alpha = alpha), RoundedCornerShape(14.dp))
            .border(2.5.dp, accent.copy(alpha = alpha * 0.9f), RoundedCornerShape(14.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Bold cartoon header badge
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = alpha))
                    .border(2.5.dp, inkColor.copy(alpha = alpha), RoundedCornerShape(10.dp))
                    .padding(horizontal = 6.dp, vertical = 8.dp)
            ) {
                Text(
                    text = module.type.code,
                    color = inkColor,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )
            }

            // Stylized cartoon illustration per module category
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 10.dp, vertical = 12.dp)
            ) {
                val w = size.width
                val h = size.height
                val cx = w / 2f
                val cy = h / 2f
                val r = min(w, h) * 0.28f

                when (module.type.category) {
                    com.cowrack.model.ModuleCategory.SEQUENCERS -> {
                        // Chunky cartoon step pads grid
                        val cols = 4
                        val rows = 3
                        val gap = min(w, h) * 0.08f
                        val padW = (w - gap * (cols - 1)) / cols
                        val padH = (h - gap * (rows - 1)) / rows
                        for (rr in 0 until rows) {
                            for (cc in 0 until cols) {
                                val lit = (rr + cc) % 2 == 0
                                val topLeft = Offset(cc * (padW + gap), rr * (padH + gap))
                                drawRoundRect(
                                    color = if (lit) accent.copy(alpha = alpha) else Color(0xFF2D3A4E).copy(alpha = alpha),
                                    topLeft = topLeft,
                                    size = Size(padW, padH),
                                    cornerRadius = CornerRadius(10f, 10f)
                                )
                                drawRoundRect(
                                    color = inkColor.copy(alpha = alpha),
                                    topLeft = topLeft,
                                    size = Size(padW, padH),
                                    cornerRadius = CornerRadius(10f, 10f),
                                    style = Stroke(width = 4f)
                                )
                            }
                        }
                    }

                    com.cowrack.model.ModuleCategory.SOURCES,
                    com.cowrack.model.ModuleCategory.SYNTHS -> {
                        // Playful bold sine wave
                        val path = Path()
                        val steps = 28
                        for (i in 0..steps) {
                            val t = i.toFloat() / steps
                            val px = t * w
                            val py = cy + sin(t * 4f * Math.PI.toFloat()) * (h * 0.28f)
                            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                        }
                        drawPath(path, color = inkColor.copy(alpha = alpha), style = Stroke(width = 16f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                        drawPath(path, color = accent.copy(alpha = alpha), style = Stroke(width = 9f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                    }

                    com.cowrack.model.ModuleCategory.MIXERS,
                    com.cowrack.model.ModuleCategory.METERS -> {
                        // Chunky equalizer bars
                        val heights = listOf(0.45f, 0.85f, 0.65f, 0.92f)
                        val gap = w * 0.08f
                        val barW = (w - gap * (heights.size - 1)) / heights.size
                        heights.forEachIndexed { idx, frac ->
                            val bh = h * frac
                            val tl = Offset(idx * (barW + gap), h - bh)
                            drawRoundRect(
                                color = accent.copy(alpha = alpha),
                                topLeft = tl,
                                size = Size(barW, bh),
                                cornerRadius = CornerRadius(10f, 10f)
                            )
                            drawRoundRect(
                                color = inkColor.copy(alpha = alpha),
                                topLeft = tl,
                                size = Size(barW, bh),
                                cornerRadius = CornerRadius(10f, 10f),
                                style = Stroke(width = 4f)
                            )
                        }
                    }

                    else -> {
                        // Big chunky cartoon dial / knob
                        drawCircle(color = inkColor.copy(alpha = alpha), radius = r + 6f, center = Offset(cx, cy))
                        drawCircle(color = accent.copy(alpha = alpha), radius = r, center = Offset(cx, cy))
                        drawCircle(color = Color.White.copy(alpha = alpha * 0.85f), radius = r * 0.68f, center = Offset(cx, cy))
                        drawCircle(color = inkColor.copy(alpha = alpha), radius = r * 0.68f, center = Offset(cx, cy), style = Stroke(width = 5f))
                        // Indicator tick
                        drawLine(
                            color = inkColor.copy(alpha = alpha),
                            start = Offset(cx, cy),
                            end = Offset(cx + r * 0.42f, cy - r * 0.42f),
                            strokeWidth = 8f,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                        )
                    }
                }
            }

            // Bottom chunky name pill
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF0E141E).copy(alpha = alpha))
                    .border(2.dp, accent.copy(alpha = alpha * 0.7f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Text(
                    text = module.type.displayName.uppercase(),
                    color = Color.White.copy(alpha = alpha),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }
    }
}

