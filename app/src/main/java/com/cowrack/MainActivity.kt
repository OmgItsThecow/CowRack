package com.cowrack

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cowrack.dsp.ModuleTelemetry
import com.cowrack.ui.components.LinkSyncDialog
import com.cowrack.ui.components.ManualHelpDialog
import com.cowrack.ui.components.MidiBluetoothDialog
import com.cowrack.ui.components.ModuleBrowserDialog
import com.cowrack.ui.components.ModuleFocusSheet
import com.cowrack.ui.components.PatchLibraryDialog
import com.cowrack.ui.components.PerformanceMorphBar
import com.cowrack.ui.components.PerformanceView
import com.cowrack.ui.components.QuickPerformanceDock
import com.cowrack.ui.components.RackCanvasView
import com.cowrack.ui.components.TopStudioBar
import com.cowrack.ui.components.UpdateDialog
import com.cowrack.ui.theme.CowRackColors
import com.cowrack.ui.theme.CowRackTheme
import com.cowrack.update.AndroidAppUpdater
import com.cowrack.viewmodel.RackViewModel
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : ComponentActivity() {
    companion object {
        private val crashHandlerInstalled = AtomicBoolean(false)
        const val LAST_CRASH_FILE = "last_crash.txt"
    }

    private var rackVm: RackViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        installCrashReporter()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        rackVm = ViewModelProvider(this)[RackViewModel::class.java]
        setContent {
            CowRackTheme {
                CowRackApp(vm = rackVm!!)
            }
        }
    }

    private fun installCrashReporter() {
        if (crashHandlerInstalled.getAndSet(true)) return
        val crashDir = applicationContext.filesDir
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                val report = buildString {
                    appendLine("CowRack Modular Synth v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                    appendLine("Time: $stamp")
                    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE} / SDK ${Build.VERSION.SDK_INT})")
                    appendLine("Thread: ${thread.name}")
                    appendLine()
                    append(sw.toString().take(8000))
                }
                File(crashDir, LAST_CRASH_FILE).writeText(report, Charsets.UTF_8)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (rackVm?.handleKeyEvent(event) == true) return true
        return super.dispatchKeyEvent(event)
    }
}

@Composable
fun CowRackApp(vm: RackViewModel = viewModel()) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val state by vm.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var lastCrashReport by remember {
        mutableStateOf(
            runCatching {
                val f = File(context.filesDir, MainActivity.LAST_CRASH_FILE)
                if (f.exists()) f.readText(Charsets.UTF_8).takeIf { it.isNotBlank() } else null
            }.getOrNull()
        )
    }
    var showModuleBrowser by remember { mutableStateOf(false) }
    var targetAddRow by remember { mutableIntStateOf(-1) }
    var showPatches by remember { mutableStateOf(false) }
    var showMidiDialog by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var showSaveSubRackDialog by remember { mutableStateOf(false) }
    var subRackName by remember { mutableStateOf("") }
    var subRackDesc by remember { mutableStateOf("") }
    var showHelp by remember { mutableStateOf(false) }
    // Explore-first welcome: shown once, never blocks the rack. New users
    // land on an already-patched factory rack; the card just points at RUN,
    // PATCHES and the icon guide, then gets out of the way for good.
    var showWelcome by remember {
        mutableStateOf(
            runCatching {
                !context.getSharedPreferences("cowrack_onboarding", android.content.Context.MODE_PRIVATE)
                    .getBoolean("seen_welcome_v1", false)
            }.getOrDefault(false)
        )
    }
    fun dismissWelcome() {
        showWelcome = false
        runCatching {
            context.getSharedPreferences("cowrack_onboarding", android.content.Context.MODE_PRIVATE)
                .edit().putBoolean("seen_welcome_v1", true).apply()
        }
    }
    var pendingWavImportModId by remember { mutableStateOf<String?>(null) }
    var pendingWavExportModId by remember { mutableStateOf<String?>(null) }

    val wavImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val modId = pendingWavImportModId
        pendingWavImportModId = null
        if (uri != null && modId != null) vm.importWavToModule(modId, uri)
    }

    val wavExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/wav")
    ) { uri ->
        val modId = pendingWavExportModId
        pendingWavExportModId = null
        if (uri != null && modId != null) vm.exportWavFromModule(modId, uri)
    }

    val patchImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.importPatchUri(uri)
    }

    val patchExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) vm.exportPatchUri(uri)
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) vm.startBluetoothMidiScan()
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        vm.onMicPermissionGranted(granted)
    }

    fun requestBleScan() {
        val needed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        val missing = needed.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) vm.startBluetoothMidiScan()
        else btPermissionLauncher.launch(missing.toTypedArray())
    }

    LaunchedEffect(Unit) {
        val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (hasMic) vm.onMicPermissionGranted(true)
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            vm.clearStatus()
        }
    }

    Scaffold(
        containerColor = CowRackColors.BgChassis,
        // Lift status messages above the bottom rack toolbar (TRACE,
        // cable color/opacity, +ROW) so the message box never covers
        // the button the user just tapped and may need to tap again.
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 84.dp)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(CowRackColors.BgChassis)
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
        ) {
            TopStudioBar(
                patchName = state.patch.name,
                isPlaying = state.isPlaying,
                isMuted = state.isMuted,
                canUndo = state.canUndo,
                canRedo = state.canRedo,
                telemetryFlow = vm.telemetry,
                connectedMidiCount = state.connectedMidiDevices.size,
                showQuickDock = state.showQuickDock,
                showPerformanceBar = state.showPerformanceBar,
                groupSelectMode = state.groupSelectMode,
                linkEnabled = state.linkSyncState.enabled,
                linkPeerCount = state.linkSyncState.peers.size,
                onTogglePlay = vm::togglePlay,
                onSyncClocks = vm::triggerGlobalSync,
                onToggleMute = vm::toggleMute,
                onPanic = vm::panic,
                onUndo = vm::undo,
                onRedo = vm::redo,
                onOpenAddModule = {
                    targetAddRow = -1
                    showModuleBrowser = true
                },
                onOpenPatches = { showPatches = true },
                onOpenMidi = { showMidiDialog = true },
                onToggleQuickDock = vm::toggleQuickDock,
                onTogglePerformanceBar = vm::togglePerformanceBar,
                onToggleGroupMode = vm::toggleGroupMode,
                onOpenLinkDialog = { showLinkDialog = true },
                onOpenHelp = { showHelp = true },
                onCheckUpdates = { vm.checkForUpdates(manual = true) }
            )

            if (showWelcome) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CowRackColors.BgCard)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "New here? This rack is already patched — tap RUN to hear it, drag any knob, and explore. PATCHES loads other factory racks; ? explains every icon.",
                            color = CowRackColors.TextPrimary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "✕",
                            color = CowRackColors.TextSecondary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { dismissWelcome() }.padding(4.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(CowRackColors.Turquoise)
                                .clickable {
                                    vm.setPlaying(true)
                                    dismissWelcome()
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("▶ Hear it now", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(CowRackColors.Amber.copy(alpha = 0.2f))
                                .clickable {
                                    dismissWelcome()
                                    showPatches = true
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Explore patches", color = CowRackColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(CowRackColors.BgChassis)
                                .clickable {
                                    dismissWelcome()
                                    showHelp = true
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Icon guide", color = CowRackColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (state.showPerformanceBar) {
                PerformanceMorphBar(
                    snapshots = state.patch.snapshots,
                    sceneA = state.morphSceneA,
                    sceneB = state.morphSceneB,
                    morphAmount = state.morphAmount,
                    morphCcBinding = state.morphCcBinding,
                    learningMorphCc = state.learningMorphCc,
                    onRecallSnapshot = vm::recallSnapshot,
                    onCaptureSnapshot = vm::captureSnapshot,
                    onCycleSceneA = vm::cycleMorphSceneA,
                    onCycleSceneB = vm::cycleMorphSceneB,
                    onMorphChange = vm::setMorphAmount,
                    onLearnMorphCc = vm::startMorphMidiLearn,
                    onClearMorphCc = vm::clearMorphCcBinding
                )
            }

            // Active MIDI Learn Banner
            if (state.midiLearnTarget != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CowRackColors.Amber.copy(alpha = 0.22f))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "MIDI CC LEARN ACTIVE: Move a knob/fader on your controller for \"${state.midiLearnTarget?.second}\"",
                        color = CowRackColors.Amber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(CowRackColors.Amber)
                            .clickable { vm.cancelMidiCcLearn() }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("CANCEL", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            // View switch: audio engine and patch state are shared, nothing is reset.
            Row(
                modifier = Modifier.fillMaxWidth().background(CowRackColors.BgRail).padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("RACK VIEW" to false, "PERFORMANCE VIEW" to true).forEach { (label, perf) ->
                    val active = state.performanceView == perf
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) CowRackColors.Turquoise else CowRackColors.BgCard)
                            .clickable { vm.setPerformanceView(perf) }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(label, color = if (active) Color.Black else CowRackColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                RackCanvasView(
                    patch = state.patch,
                    telemetryFlow = vm.telemetry,
                    selectedModuleId = state.selectedModuleId,
                    cableOpacity = state.cableOpacity,
                    groupSelectMode = state.groupSelectMode,
                    groupSelectedIds = state.groupSelectedIds,
                    highlightSignalPath = state.highlightSignalPath,
                    nextCableColorIdx = state.nextCableColorIdx,
                    cableColorMode = state.cableColorMode,
                    midiLearnTarget = state.midiLearnTarget,
                    midiLog = state.midiMonitorLog,
                    mappedCcSlots = vm.audioEngine.context.midiState.mappedCcSlot,
                    onSelectModule = vm::selectModule,
                    onFocusModule = { id -> vm.focusModule(id) },
                    onToggleGroupSelect = vm::toggleModuleInGroup,
                    onDuplicateGroup = vm::duplicateSelectedGroup,
                    onMoveGroupToRow = vm::moveSelectedGroupToRow,
                    onDeleteGroup = vm::deleteSelectedGroup,
                    onSaveGroupAsSubRack = {
                        subRackName = ""
                        subRackDesc = ""
                        showSaveSubRackDialog = true
                    },
                    onClearGroup = vm::clearGroupSelection,
                    onToggleHighlightPath = vm::toggleHighlightSignalPath,
                    onSelectCableColor = vm::selectCableColor,
                    onCycleCableColorMode = { vm.setCableColorMode((state.cableColorMode + 1) % 3) },
                    onParamChange = { mId, pId, v, push ->
                        if (pId == "run" && v >= 0.5f &&
                            state.patch.modules.any { it.id == mId && it.type.code == "MIC" } &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
                        ) {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                        vm.setModuleParam(mId, pId, v, push)
                    },
                    onCustomDataChange = vm::setModuleCustomData,
                    onCommand = vm::sendModuleCommand,
                    onStartMidiLearn = vm::startMidiCcLearn,
                    onMidiModuleSlotLearn = vm::triggerMidiModuleSlotLearn,
                    onOpenMidiDialog = { showMidiDialog = true },
                    onImportWav = { mId ->
                        pendingWavImportModId = mId
                        wavImportLauncher.launch(arrayOf("audio/wav", "audio/x-wav", "audio/*"))
                    },
                    onExportWav = { mId ->
                        pendingWavExportModId = mId
                        wavExportLauncher.launch("cowrack_recording.wav")
                    },
                    onMoveModule = vm::moveModule,
                    onDuplicateModule = vm::duplicateModule,
                    onDeleteModule = vm::deleteModule,
                    onConnectPorts = { a, b ->
                        vm.connectPorts(a.moduleId, a.portId, a.direction, b.moduleId, b.portId, b.direction)
                    },
                    onDisconnectPort = { ref -> vm.disconnectPort(ref.moduleId, ref.portId) },
                    onAddRow = vm::addRackRow,
                    onCycleCableOpacity = vm::cycleCableOpacity,
                    onOpenAddModuleForRow = { rowIdx ->
                        targetAddRow = rowIdx
                        showModuleBrowser = true
                    },
                    onViewportLayoutChanged = vm::updateLayoutViewport
                )
                if (state.performanceView) {
                    PerformanceView(
                        patch = state.patch,
                        editMode = state.performanceEditMode,
                        onSetParam = { m, p, v -> vm.setModuleParam(m, p, v) },
                        onReset = vm::resetPerformanceToPreset,
                        onMutate = { vm.mutatePerformance() },
                        onToggleEdit = vm::setPerformanceEditMode,
                        onMappingChange = vm::commitPerformanceMapping,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            if (state.showQuickDock) {
                QuickPerformanceDock(
                    octave = state.dockOctave,
                    onShiftOctave = vm::shiftDockOctave,
                    onNoteEvent = vm::triggerDockNote,
                    onClose = vm::toggleQuickDock
                )
            }
        }
    }

    if (showModuleBrowser) {
        ModuleBrowserDialog(
            targetRow = targetAddRow,
            userSubRacks = state.userSubRacks,
            onAddModule = vm::addModule,
            onInsertSubRack = vm::insertSubRack,
            onDeleteUserSubRack = vm::deleteUserSubRack,
            onDismiss = { showModuleBrowser = false }
        )
    }

    state.focusedModuleId?.let { fId ->
        val mod = state.patch.modules.firstOrNull { it.id == fId }
        if (mod != null) {
            val focusTelemetry by vm.telemetry.collectAsState()
            val boundParams = state.patch.ccBindings.filter { it.moduleId == mod.id }.map { it.paramId }.toSet()
            ModuleFocusSheet(
                module = mod,
                allModules = state.patch.modules,
                cables = state.patch.cables,
                cableChannels = focusTelemetry.cableChannels,
                telemetry = focusTelemetry.moduleTelemetry[mod.id] ?: ModuleTelemetry(),
                midiLearnTarget = state.midiLearnTarget,
                ccBoundParamIds = boundParams,
                highlightSignalPath = state.highlightSignalPath,
                onToggleHighlightPath = vm::toggleHighlightSignalPath,
                onParamChange = { pId, v, push -> vm.setModuleParam(mod.id, pId, v, push) },
                onStartMidiLearn = { pId -> vm.startMidiCcLearn(mod.id, pId) },
                onConnectPorts = { a, b -> vm.connectPorts(a.moduleId, a.portId, a.direction, b.moduleId, b.portId, b.direction) },
                onRemoveCable = vm::removeCable,
                onImportWav = {
                    pendingWavImportModId = mod.id
                    wavImportLauncher.launch(arrayOf("audio/wav", "audio/x-wav", "audio/*"))
                },
                onDismiss = { vm.focusModule(null) }
            )
        }
    }

    if (showLinkDialog) {
        LinkSyncDialog(
            linkState = state.linkSyncState,
            onSetEnabled = vm::setLinkEnabled,
            onSetScaleSync = vm::setLinkScaleSync,
            onSetQuantum = vm::setLinkQuantum,
            onDismiss = { showLinkDialog = false }
        )
    }

    if (showSaveSubRackDialog) {
        AlertDialog(
            onDismissRequest = { showSaveSubRackDialog = false },
            containerColor = CowRackColors.BgPanel,
            title = { Text("Save Group as Sub-Rack", color = CowRackColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Packages ${state.groupSelectedIds.size} selected modules & internal cables into a reusable Sub-Rack.",
                        color = CowRackColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = subRackName,
                        onValueChange = { subRackName = it },
                        label = { Text("Sub-Rack Name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = subRackDesc,
                        onValueChange = { subRackDesc = it },
                        label = { Text("Description (optional)") },
                        maxLines = 2
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.saveSelectedAsSubRack(subRackName, subRackDesc)
                    showSaveSubRackDialog = false
                }) { Text("Save Sub-Rack", color = CowRackColors.Amber) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveSubRackDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showPatches) {
        PatchLibraryDialog(
            activePatch = state.patch,
            userPatches = state.userPatches,
            onLoadPatch = vm::loadFactoryPatch,
            onSavePatchAs = vm::saveCurrentPatchAs,
            onDeleteUserPatch = vm::deleteUserPatch,
            onImportPatchFile = { patchImportLauncher.launch(arrayOf("application/json", "*/*")) },
            onExportPatchFile = {
                val safe = state.patch.name.replace(Regex("[^A-Za-z0-9_-]"), "_")
                patchExportLauncher.launch("$safe.cowrack")
            },
            onDismiss = { showPatches = false }
        )
    }

    if (showMidiDialog) {
        MidiBluetoothDialog(
            connectedDevices = state.connectedMidiDevices,
            bleDevices = state.bleDiscoveredDevices,
            isScanning = state.isBleScanning,
            showAllBleDevices = state.showAllBleDevices,
            selectedProfileId = state.selectedMidiProfileId,
            lastMidiActivity = state.lastMidiActivity,
            midiLog = state.midiMonitorLog,
            onScanBluetooth = ::requestBleScan,
            onStopScan = vm::stopBluetoothMidiScan,
            onToggleShowAllBle = vm::toggleShowAllBle,
            onRefreshUsb = vm::refreshUsbMidi,
            onConnectBleDevice = vm::connectBleDevice,
            onDisconnectDevice = vm::disconnectMidiDevice,
            onApplyProfile = vm::applyMidiControllerProfile,
            onDismiss = { showMidiDialog = false }
        )
    }

    if (showHelp) {
        ManualHelpDialog(onDismiss = { showHelp = false })
    }

    lastCrashReport?.let { crashText ->
        AlertDialog(
            onDismissRequest = {
                runCatching { File(context.filesDir, MainActivity.LAST_CRASH_FILE).delete() }
                lastCrashReport = null
            },
            containerColor = CowRackColors.BgPanel,
            title = {
                Text(
                    "Previous Crash Log Captured",
                    color = CowRackColors.Rose,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "CowRack Modular Synth recovered from an unexpected exit. Copy or inspect this trace:",
                        color = CowRackColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    Text(
                        text = crashText,
                        color = CowRackColors.TextPrimary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .background(CowRackColors.BgOled, RoundedCornerShape(6.dp))
                            .padding(8.dp)
                            .verticalScroll(rememberScrollState())
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    @Suppress("DEPRECATION")
                    clipboard.setText(AnnotatedString(crashText))
                    runCatching { File(context.filesDir, MainActivity.LAST_CRASH_FILE).delete() }
                    lastCrashReport = null
                }) { Text("Copy Log", color = CowRackColors.Amber) }
            },
            dismissButton = {
                TextButton(onClick = {
                    runCatching { File(context.filesDir, MainActivity.LAST_CRASH_FILE).delete() }
                    lastCrashReport = null
                }) { Text("Dismiss", color = CowRackColors.TextSecondary) }
            }
        )
    }

    state.updateAvailable?.let { info ->
        UpdateDialog(
            info = info,
            downloadProgress = state.updateDownloadProgress,
            statusMessage = state.updateStatusMessage,
            autoCheckEnabled = state.autoCheckUpdates,
            onToggleAutoCheck = vm::setAutoCheckUpdates,
            onDownloadAndInstall = { vm.downloadAndInstallUpdate(info) },
            onOpenReleasesPage = { AndroidAppUpdater.openReleasePage(context, info.htmlUrl) },
            onSkipVersion = { vm.skipUpdateVersion(info.version) },
            onDismiss = vm::dismissUpdateDialog
        )
    }
}
