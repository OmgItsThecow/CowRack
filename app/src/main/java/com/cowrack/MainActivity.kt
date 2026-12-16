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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cowrack.ui.components.ManualHelpDialog
import com.cowrack.ui.components.MidiBluetoothDialog
import com.cowrack.ui.components.ModuleBrowserDialog
import com.cowrack.ui.components.PatchLibraryDialog
import com.cowrack.ui.components.QuickPerformanceDock
import com.cowrack.ui.components.RackCanvasView
import com.cowrack.ui.components.TopStudioBar
import com.cowrack.ui.components.UpdateDialog
import com.cowrack.ui.theme.CowRackColors
import com.cowrack.ui.theme.CowRackTheme
import com.cowrack.update.AndroidAppUpdater
import com.cowrack.viewmodel.RackViewModel

class MainActivity : ComponentActivity() {
    private var rackVm: RackViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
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

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (rackVm?.handleKeyEvent(event) == true) return true
        return super.dispatchKeyEvent(event)
    }
}

@Composable
fun CowRackApp(vm: RackViewModel = viewModel()) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsState()
    val telemetry by vm.telemetry.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var showModuleBrowser by remember { mutableStateOf(false) }
    var targetAddRow by remember { mutableIntStateOf(-1) }
    var showPatches by remember { mutableStateOf(false) }
    var showMidiDialog by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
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
            snackbarHostState.showSnackbar(msg)
            vm.clearStatus()
        }
    }

    Scaffold(
        containerColor = CowRackColors.BgChassis,
        snackbarHost = { SnackbarHost(snackbarHostState) }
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
                dspCpuLoad = telemetry.dspCpuLoad,
                vuLeft = telemetry.vuLeft,
                vuRight = telemetry.vuRight,
                connectedMidiCount = state.connectedMidiDevices.size,
                showQuickDock = state.showQuickDock,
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
                onOpenHelp = { showHelp = true },
                onCheckUpdates = { vm.checkForUpdates(manual = true) }
            )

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

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                RackCanvasView(
                    patch = state.patch,
                    telemetry = telemetry,
                    selectedModuleId = state.selectedModuleId,
                    cableOpacity = state.cableOpacity,
                    midiLearnTarget = state.midiLearnTarget,
                    midiLog = state.midiMonitorLog,
                    mappedCcSlots = vm.audioEngine.context.midiState.mappedCcSlot,
                    onSelectModule = vm::selectModule,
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
                    }
                )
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
            onAddModule = vm::addModule,
            onDismiss = { showModuleBrowser = false }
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
