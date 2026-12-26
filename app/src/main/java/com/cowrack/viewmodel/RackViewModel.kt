package com.cowrack.viewmodel

import android.app.Application
import android.net.Uri
import android.view.KeyEvent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cowrack.data.FactoryPatches
import com.cowrack.data.PatchRepository
import com.cowrack.data.SubRackLibrary
import com.cowrack.dsp.EngineTelemetry
import com.cowrack.dsp.MidiOutSink
import com.cowrack.dsp.ModularAudioEngine
import com.cowrack.dsp.SamplerDsp
import com.cowrack.dsp.TapeDsp
import com.cowrack.dsp.WavCodec
import com.cowrack.dsp.WtVcoDsp
import com.cowrack.midi.CowRackMidiManager
import com.cowrack.midi.MidiInputListener
import com.cowrack.model.MidiCcBinding
import com.cowrack.model.MidiControllerProfiles
import com.cowrack.model.MidiDeviceEntry
import com.cowrack.model.MidiMessageLogEntry
import com.cowrack.model.MidiTransportAction
import com.cowrack.model.ModuleInstance
import com.cowrack.model.ModuleType
import com.cowrack.model.ParamSpec
import com.cowrack.model.PatchCable
import com.cowrack.model.PortDirection
import com.cowrack.model.RackPatch
import com.cowrack.model.PerformanceControl
import com.cowrack.data.PerformanceMappings
import com.cowrack.model.RackSnapshot
import com.cowrack.model.SignalKind
import com.cowrack.model.SubRackTemplate
import com.cowrack.sync.CowLinkSyncManager
import com.cowrack.sync.LinkSyncState
import com.cowrack.update.AndroidAppUpdater
import com.cowrack.update.ReleaseUpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

data class RackUiState(
    val patch: RackPatch = FactoryPatches.defaultPatch(),
    val userPatches: List<RackPatch> = emptyList(),
    val userSubRacks: List<SubRackTemplate> = emptyList(),
    val isPlaying: Boolean = false,
    val isMuted: Boolean = false,
    val cableOpacity: Float = 0.86f,
    val nextCableColorIdx: Int = 0,
    val cableColorMode: Int = 0, // 0=Cycle, 1=Manual Palette, 2=By SignalKind
    val selectedModuleId: String? = null,
    val focusedModuleId: String? = null,
    val highlightSignalPath: Boolean = false,
    val groupSelectMode: Boolean = false,
    val groupSelectedIds: Set<String> = emptySet(),
    val showPerformanceBar: Boolean = false,
    val morphSceneA: Int = 0,
    val morphSceneB: Int = 1,
    val morphAmount: Float = 0f,
    val morphCcBinding: Pair<Int, Int>? = null,
    val learningMorphCc: Boolean = false,
    val linkSyncState: LinkSyncState = LinkSyncState(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val midiLearnTarget: Pair<String, String>? = null, // (moduleId, paramId)
    val connectedMidiDevices: List<MidiDeviceEntry> = emptyList(),
    val bleDiscoveredDevices: List<MidiDeviceEntry> = emptyList(),
    val isBleScanning: Boolean = false,
    val showAllBleDevices: Boolean = false,
    val selectedMidiProfileId: String = "generic_ble",
    val midiMonitorLog: List<MidiMessageLogEntry> = emptyList(),
    val lastMidiActivity: String? = null,
    val showQuickDock: Boolean = false,
    val dockOctave: Int = 4,
    val statusMessage: String? = null,
    val updateAvailable: ReleaseUpdateInfo? = null,
    val updateDownloadProgress: Float? = null,
    val updateStatusMessage: String? = null,
    val autoCheckUpdates: Boolean = true,
    val performanceView: Boolean = false,
    val performanceEditMode: Boolean = false
)

class RackViewModel(app: Application) : AndroidViewModel(app) {

    companion object {
        const val MAX_ROW_HP = 104
        const val MAX_ROWS = 8

        fun interpolateParamValue(spec: ParamSpec, vA: Float, vB: Float, t: Float): Float {
            val clampedT = t.coerceIn(0f, 1f)
            return when {
                spec.steppedLabels.isNotEmpty() -> if (clampedT < 0.5f) vA else vB
                spec.logarithmic && vA > 0f && vB > 0f -> {
                    val lA = ln(vA.toDouble())
                    val lB = ln(vB.toDouble())
                    exp(lA + (lB - lA) * clampedT).toFloat().coerceIn(spec.min, spec.max)
                }
                else -> (vA + (vB - vA) * clampedT).coerceIn(spec.min, spec.max)
            }
        }
    }

    private val repo = PatchRepository(app)

    private val _uiState = MutableStateFlow(RackUiState())
    val uiState: StateFlow<RackUiState> = _uiState.asStateFlow()

    private val _telemetry = MutableStateFlow(EngineTelemetry())
    val telemetry: StateFlow<EngineTelemetry> = _telemetry.asStateFlow()

    private val undoStack = ArrayDeque<RackPatch>(24)
    private val redoStack = ArrayDeque<RackPatch>(24)

    val audioEngine = ModularAudioEngine { tele ->
        _telemetry.value = tele
    }

    val linkManager = CowLinkSyncManager(
        context = app,
        onRemoteBpmChanged = { bpm ->
            val cur = _uiState.value.patch
            var changed = false
            val updated = cur.modules.map { m ->
                if (m.type == ModuleType.CLOCK) {
                    changed = true
                    audioEngine.updateModuleParam(m.id, "bpm", bpm)
                    m.copy(params = m.params + ("bpm" to bpm))
                } else m
            }
            if (changed) {
                val np = cur.copy(modules = updated)
                repo.saveLastActivePatch(np)
                _uiState.update { it.copy(patch = np) }
            }
        },
        onRemotePlayChanged = { play ->
            setPlaying(play, fromRemote = true)
        },
        onRemoteScaleChanged = { root, scaleIdx ->
            val cur = _uiState.value.patch
            var changed = false
            val updated = cur.modules.map { m ->
                if (m.type == ModuleType.QUANT) {
                    changed = true
                    audioEngine.updateModuleParam(m.id, "root", root.toFloat())
                    audioEngine.updateModuleParam(m.id, "scale", scaleIdx.toFloat())
                    m.copy(params = m.params + ("root" to root.toFloat()) + ("scale" to scaleIdx.toFloat()))
                } else m
            }
            if (changed) {
                val np = cur.copy(modules = updated)
                repo.saveLastActivePatch(np)
                _uiState.update { it.copy(patch = np) }
            }
        }
    )

    private val midiListener = object : MidiInputListener {
        override fun onNoteOn(channel: Int, note: Int, velocity: Float) {
            audioEngine.context.midiState.noteOn(channel, note, velocity)
            _uiState.update { it.copy(lastMidiActivity = "Note #${note} vel=${(velocity * 127).toInt()} (CH${channel + 1})") }
        }

        override fun onNoteOff(channel: Int, note: Int) {
            audioEngine.context.midiState.noteOff(channel, note)
        }

        override fun onControlChange(channel: Int, cc: Int, value: Float) {
            audioEngine.context.midiState.onCc(channel, cc, value)

            val st = _uiState.value
            if (st.learningMorphCc) {
                _uiState.update {
                    it.copy(
                        learningMorphCc = false,
                        morphCcBinding = channel to cc,
                        statusMessage = "Bound Morph Slider to CC$cc (CH${channel + 1})"
                    )
                }
            } else {
                val learn = st.midiLearnTarget
                if (learn != null) {
                    bindMidiCc(channel, cc, learn.first, learn.second)
                    _uiState.update {
                        it.copy(
                            midiLearnTarget = null,
                            statusMessage = "Mapped CC$cc (CH${channel + 1}) -> ${learn.second}"
                        )
                    }
                } else {
                    val morphBind = st.morphCcBinding
                    if (morphBind != null && morphBind.second == cc && (morphBind.first < 0 || morphBind.first == channel)) {
                        setMorphAmount(value)
                    }
                    // Apply any bound MIDI CC to target module parameters smoothly
                    val patch = st.patch
                    val matches = patch.ccBindings.filter { it.cc == cc && (it.channel < 0 || it.channel == channel) }
                    if (matches.isNotEmpty()) {
                        for (b in matches) {
                            val mod = patch.modules.firstOrNull { it.id == b.moduleId } ?: continue
                            val spec = mod.type.paramById(b.paramId) ?: continue
                            val mapped = spec.min + (spec.max - spec.min) * value
                            setModuleParam(b.moduleId, b.paramId, mapped, pushUndo = false)
                        }
                    }
                }
            }

            _uiState.update { it.copy(lastMidiActivity = "CC$cc = ${(value * 127).toInt()} (CH${channel + 1})") }
        }

        override fun onPitchBend(channel: Int, normalizedBipolar: Float) {
            audioEngine.context.midiState.pitchBend = normalizedBipolar
        }

        override fun onAftertouch(channel: Int, normalized: Float) {
            audioEngine.context.midiState.aftertouch = normalized
        }

        override fun onClockTick() {
            audioEngine.context.midiState.onClockTick()
        }

        override fun onTransport(action: MidiTransportAction) {
            when (action) {
                MidiTransportAction.START -> setPlaying(true)
                MidiTransportAction.STOP -> setPlaying(false)
                MidiTransportAction.PLAY_PAUSE -> togglePlay()
                MidiTransportAction.REWIND -> triggerGlobalSync()
                else -> {}
            }
        }

        override fun onRawHex(hex: String, summary: String) {
            val entry = MidiMessageLogEntry(System.currentTimeMillis(), hex, summary)
            _uiState.update { state ->
                state.copy(midiMonitorLog = (listOf(entry) + state.midiMonitorLog).take(14))
            }
        }
    }

    val midiManager = CowRackMidiManager(
        context = app,
        listener = midiListener,
        onConnectedDevicesChanged = { list ->
            _uiState.update { it.copy(connectedMidiDevices = list) }
        },
        onBleDevicesChanged = { list ->
            _uiState.update { it.copy(bleDiscoveredDevices = list) }
        },
        onScanningChanged = { scanning ->
            _uiState.update { it.copy(isBleScanning = scanning) }
        },
        onStatus = { msg ->
            _uiState.update { it.copy(statusMessage = msg) }
        }
    )

    init {
        val restored = repo.loadLastActivePatch() ?: FactoryPatches.defaultPatch()
        val savedList = repo.listUserPatches()
        val savedSubRacks = repo.listSubRacks()
        val initialBpm = restored.modules.firstOrNull { it.type == ModuleType.CLOCK }?.params?.get("bpm") ?: 124f
        linkManager.updateLocalState(initialBpm, false)
        _uiState.update {
            it.copy(
                patch = restored,
                userPatches = savedList,
                userSubRacks = savedSubRacks,
                isPlaying = false,
                autoCheckUpdates = AndroidAppUpdater.isAutoCheckEnabled(app)
            )
        }
        viewModelScope.launch {
            linkManager.state.collect { ls ->
                _uiState.update { it.copy(linkSyncState = ls) }
            }
        }
        audioEngine.setMidiOutSink(object : MidiOutSink {
            override fun sendNoteOn(channel: Int, note: Int, velocity: Int) = midiManager.sendNoteOn(channel, note, velocity)
            override fun sendNoteOff(channel: Int, note: Int) = midiManager.sendNoteOff(channel, note)
            override fun sendControlChange(channel: Int, cc: Int, value: Int) = midiManager.sendControlChange(channel, cc, value)
            override fun sendClockPulse() = midiManager.sendClockPulse()
        })
        audioEngine.setGlobalPlay(false)
        audioEngine.updatePatch(restored)
        audioEngine.startEngine()
        midiManager.start()

        if (AndroidAppUpdater.isAutoCheckEnabled(app)) {
            checkForUpdates(manual = false)
        }
    }

    /** Param values the active preset was loaded with (target of "Reset to Preset"). */
    private var presetBaseline: RackPatch? = null

    private fun applyPatch(newPatch: RackPatch, pushUndo: Boolean = true) {
        val cur = _uiState.value.patch
        if (presetBaseline?.id != newPatch.id) presetBaseline = newPatch
        if (pushUndo && cur != newPatch) {
            if (undoStack.size >= 20) undoStack.removeFirst()
            undoStack.addLast(cur)
            redoStack.clear()
        }
        audioEngine.updatePatch(newPatch)
        scheduleSaveActivePatch(newPatch, immediate = true)
        val bpm = newPatch.modules.firstOrNull { it.type == ModuleType.CLOCK }?.params?.get("bpm") ?: linkManager.localBpm
        linkManager.updateLocalState(bpm, _uiState.value.isPlaying)
        _uiState.update {
            it.copy(
                patch = newPatch,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_uiState.value.patch)
        audioEngine.updatePatch(prev)
        repo.saveLastActivePatch(prev)
        _uiState.update {
            it.copy(
                patch = prev,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                statusMessage = "Undid last rack change"
            )
        }
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_uiState.value.patch)
        audioEngine.updatePatch(next)
        repo.saveLastActivePatch(next)
        _uiState.update {
            it.copy(
                patch = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                statusMessage = "Redid rack change"
            )
        }
    }

    fun togglePlay() = setPlaying(!_uiState.value.isPlaying)

    fun setPlaying(play: Boolean, fromRemote: Boolean = false) {
        audioEngine.setGlobalPlay(play)
        if (!fromRemote) {
            linkManager.updateLocalState(linkManager.localBpm, play)
        }
        _uiState.update { it.copy(isPlaying = play) }
    }

    fun toggleMute() {
        val m = !_uiState.value.isMuted
        audioEngine.setMuted(m)
        _uiState.update { it.copy(isMuted = m, statusMessage = if (m) "Master audio muted" else "Audio unmuted") }
    }

    fun panic() {
        audioEngine.context.midiState.panic()
        _uiState.update { it.copy(statusMessage = "All MIDI notes & stuck gates reset") }
    }

    fun triggerGlobalSync() {
        audioEngine.triggerGlobalSync()
        _uiState.update { it.copy(statusMessage = "All clocks & sequencers synced") }
    }

    fun cycleCableOpacity() {
        val next = if (_uiState.value.cableOpacity > 0.5f) 0f else 1f
        _uiState.update { it.copy(cableOpacity = next) }
    }

    fun toggleQuickDock() {
        _uiState.update { it.copy(showQuickDock = !it.showQuickDock) }
    }

    fun shiftDockOctave(delta: Int) {
        _uiState.update { it.copy(dockOctave = (it.dockOctave + delta).coerceIn(1, 6)) }
    }

    fun triggerDockNote(midiNote: Int, down: Boolean) {
        if (down) {
            audioEngine.context.midiState.noteOn(0, midiNote, 0.9f)
        } else {
            audioEngine.context.midiState.noteOff(0, midiNote)
        }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun selectModule(moduleId: String?) {
        _uiState.update { it.copy(selectedModuleId = moduleId) }
    }


    @Suppress("UNUSED_PARAMETER")
    fun updateLayoutViewport(isPortrait: Boolean, rowBudgetDp: Float) {
        // Row capacity is governed by Eurorack HP (MAX_ROW_HP) consistently in portrait and landscape.
    }

    private fun rowUsedHp(patch: RackPatch, row: Int, excludeId: String? = null): Int =
        patch.modules.filter { it.row == row && it.id != excludeId }.sumOf { it.type.hpWidth }

    private fun canFitInRow(patch: RackPatch, row: Int, extraType: ModuleType, excludeId: String? = null): Boolean {
        val existing = patch.modules.filter { it.row == row && it.id != excludeId }
        if (existing.isEmpty()) return true
        return existing.sumOf { it.type.hpWidth } + extraType.hpWidth <= MAX_ROW_HP
    }

    private fun findFittingRow(patch: RackPatch, startRow: Int, type: ModuleType, excludeId: String? = null): Pair<Int, Int>? {
        val safeStart = startRow.coerceIn(0, (patch.rowCount - 1).coerceAtLeast(0))
        for (r in safeStart until patch.rowCount) {
            if (canFitInRow(patch, r, type, excludeId)) return r to patch.rowCount
        }
        for (r in 0 until safeStart) {
            if (canFitInRow(patch, r, type, excludeId)) return r to patch.rowCount
        }
        if (patch.rowCount < MAX_ROWS) {
            val expandedRows = patch.rowCount + 1
            return (expandedRows - 1) to expandedRows
        }
        return null
    }

    fun addModule(type: ModuleType, targetRow: Int = -1) {
        val cur = _uiState.value.patch
        val preferredRow = if (targetRow in 0 until cur.rowCount) targetRow else {
            val usedHps = IntArray(cur.rowCount) { r -> rowUsedHp(cur, r) }
            usedHps.indices.minByOrNull { usedHps[it] } ?: 0
        }
        val fit = findFittingRow(cur, preferredRow, type)
        if (fit == null) {
            _uiState.update { it.copy(statusMessage = "All $MAX_ROWS rows are full ($MAX_ROW_HP HP max per row)") }
            return
        }
        val (row, newRowCount) = fit
        val nextSlot = (cur.modules.filter { it.row == row }.maxOfOrNull { it.slotIndex } ?: -1) + 1
        val inst = ModuleInstance(
            id = "${type.name.lowercase()}_${UUID.randomUUID().toString().take(6)}",
            type = type,
            row = row,
            slotIndex = nextSlot
        )
        applyPatch(cur.copy(rowCount = newRowCount, modules = cur.modules + inst))
        val msg = if (row != preferredRow) {
            "Row ${preferredRow + 1} full ($MAX_ROW_HP HP) — placed ${type.code} on Row ${row + 1}"
        } else {
            "Added ${type.code} to Row ${row + 1} (${rowUsedHp(cur, row) + type.hpWidth}/$MAX_ROW_HP HP)"
        }
        _uiState.update { it.copy(selectedModuleId = inst.id, statusMessage = msg) }
    }

    fun duplicateModule(moduleId: String) {
        val cur = _uiState.value.patch
        val src = cur.modules.firstOrNull { it.id == moduleId } ?: return
        if (!canFitInRow(cur, src.row, src.type)) {
            val fit = findFittingRow(cur, (src.row + 1) % cur.rowCount.coerceAtLeast(1), src.type)
            if (fit == null) {
                _uiState.update { it.copy(statusMessage = "All $MAX_ROWS rows are full ($MAX_ROW_HP HP max per row)") }
                return
            }
            val (row, newRowCount) = fit
            val nextSlot = (cur.modules.filter { it.row == row }.maxOfOrNull { it.slotIndex } ?: -1) + 1
            val dup = src.copy(
                id = "${src.type.name.lowercase()}_${UUID.randomUUID().toString().take(6)}",
                row = row,
                slotIndex = nextSlot
            )
            applyPatch(cur.copy(rowCount = newRowCount, modules = cur.modules + dup))
            _uiState.update {
                it.copy(
                    selectedModuleId = dup.id,
                    statusMessage = "Duplicated ${src.type.code} to Row ${row + 1} (Row ${src.row + 1} at $MAX_ROW_HP HP)"
                )
            }
            return
        }
        val newSlot = src.slotIndex + 1
        val shifted = cur.modules.map { m ->
            if (m.row == src.row && m.slotIndex >= newSlot) m.copy(slotIndex = m.slotIndex + 1) else m
        }
        val dup = src.copy(
            id = "${src.type.name.lowercase()}_${UUID.randomUUID().toString().take(6)}",
            slotIndex = newSlot
        )
        applyPatch(cur.copy(modules = shifted + dup))
        _uiState.update { it.copy(selectedModuleId = dup.id, statusMessage = "Duplicated ${src.type.code}") }
    }

    fun deleteModule(moduleId: String) {
        val cur = _uiState.value.patch
        val mod = cur.modules.firstOrNull { it.id == moduleId } ?: return
        if (mod.type == ModuleType.OUT && cur.modules.count { it.type == ModuleType.OUT } <= 1) {
            _uiState.update { it.copy(statusMessage = "Keep at least one Master OUT module in the rack") }
            return
        }
        val remaining = cur.modules.filterNot { it.id == moduleId }
        val remainingCables = cur.cables.filterNot { it.fromModuleId == moduleId || it.toModuleId == moduleId }
        val remainingBindings = cur.ccBindings.filterNot { it.moduleId == moduleId }
        applyPatch(cur.copy(modules = remaining, cables = remainingCables, ccBindings = remainingBindings))
        _uiState.update { it.copy(selectedModuleId = null, statusMessage = "Removed ${mod.type.code}") }
    }

    fun moveModule(moduleId: String, deltaSlot: Int = 0, targetRow: Int? = null) {
        val cur = _uiState.value.patch
        val target = cur.modules.firstOrNull { it.id == moduleId } ?: return
        if (targetRow != null && targetRow != target.row && targetRow in 0 until cur.rowCount) {
            val fit = if (!canFitInRow(cur, targetRow, target.type, excludeId = moduleId)) {
                findFittingRow(cur, (targetRow + 1) % cur.rowCount.coerceAtLeast(1), target.type, excludeId = moduleId)
            } else {
                targetRow to cur.rowCount
            }
            if (fit == null) {
                _uiState.update { it.copy(statusMessage = "Row ${targetRow + 1} full ($MAX_ROW_HP HP max)") }
                return
            }
            val (chosenRow, newRowCount) = fit
            val nextSlot = (cur.modules.filter { it.row == chosenRow && it.id != moduleId }.maxOfOrNull { it.slotIndex } ?: -1) + 1
            val updated = cur.modules.map { if (it.id == moduleId) it.copy(row = chosenRow, slotIndex = nextSlot) else it }
            applyPatch(cur.copy(rowCount = newRowCount, modules = updated))
            if (chosenRow != targetRow) {
                _uiState.update { it.copy(statusMessage = "Row ${targetRow + 1} full ($MAX_ROW_HP HP) — moved to Row ${chosenRow + 1}") }
            }
            return
        }
        val rowMods = cur.modules.filter { it.row == target.row }.sortedBy { it.slotIndex }.toMutableList()
        val idx = rowMods.indexOfFirst { it.id == moduleId }
        val swapIdx = (idx + deltaSlot).coerceIn(0, rowMods.lastIndex)
        if (idx < 0 || idx == swapIdx) return
        val item = rowMods.removeAt(idx)
        rowMods.add(swapIdx, item)
        val reindexed = rowMods.mapIndexed { i, m -> m.copy(slotIndex = i) }.associateBy { it.id }
        val updated = cur.modules.map { reindexed[it.id] ?: it }
        applyPatch(cur.copy(modules = updated))
    }

    fun addRackRow() {
        val cur = _uiState.value.patch
        if (cur.rowCount >= MAX_ROWS) return
        applyPatch(cur.copy(rowCount = cur.rowCount + 1))
        _uiState.update { it.copy(statusMessage = "Expanded case to ${cur.rowCount + 1} rows") }
    }

    private var pendingSaveJob: Job? = null

    private fun scheduleSaveActivePatch(patch: RackPatch, immediate: Boolean = false) {
        pendingSaveJob?.cancel()
        pendingSaveJob = viewModelScope.launch(Dispatchers.IO) {
            if (!immediate) delay(350L)
            repo.saveLastActivePatch(patch)
        }
    }

    fun setModuleParam(moduleId: String, paramId: String, value: Float, pushUndo: Boolean = false) {
        audioEngine.updateModuleParam(moduleId, paramId, value)
        val cur = _uiState.value.patch
        var targetType: ModuleType? = null
        var updatedMod: ModuleInstance? = null
        val updated = cur.modules.map { m ->
            if (m.id == moduleId) {
                targetType = m.type
                m.copy(params = m.params + (paramId to value)).also { updatedMod = it }
            } else m
        }
        if (targetType == ModuleType.CLOCK && paramId == "bpm") {
            linkManager.updateLocalState(value, _uiState.value.isPlaying)
        } else if (targetType == ModuleType.QUANT && (paramId == "root" || paramId == "scale")) {
            val um = updatedMod
            if (um != null) {
                val r = (um.params["root"] ?: 0f).roundToInt()
                val s = (um.params["scale"] ?: 2f).roundToInt()
                linkManager.updateLocalScale(r, s)
            }
        }
        val newPatch = cur.copy(modules = updated)
        if (pushUndo) {
            applyPatch(newPatch, pushUndo = true)
        } else {
            _uiState.update { it.copy(patch = newPatch) }
            scheduleSaveActivePatch(newPatch, immediate = false)
        }
    }

    fun setModuleCustomData(moduleId: String, key: String, value: String) {
        val cur = _uiState.value.patch
        var newMap: Map<String, String> = emptyMap()
        val updated = cur.modules.map { m ->
            if (m.id == moduleId) {
                newMap = m.customData + (key to value)
                m.copy(customData = newMap)
            } else m
        }
        audioEngine.updateModuleCustomData(moduleId, newMap)
        val newPatch = cur.copy(modules = updated)
        repo.saveLastActivePatch(newPatch)
        _uiState.update { it.copy(patch = newPatch) }
    }

    fun sendModuleCommand(moduleId: String, command: String, arg: String = "") {
        audioEngine.sendModuleCommand(moduleId, command, arg)
    }

    fun connectPorts(
        m1: String, p1: String, d1: PortDirection,
        m2: String, p2: String, d2: PortDirection
    ) {
        if (d1 == d2) {
            _uiState.update { it.copy(statusMessage = "Connect an Output jack to an Input jack") }
            return
        }
        val (fromM, fromP, toM, toP) = if (d1 == PortDirection.OUTPUT) {
            arrayOf(m1, p1, m2, p2)
        } else {
            arrayOf(m2, p2, m1, p1)
        }
        val cur = _uiState.value.patch
        val duplicate = cur.cables.any {
            it.fromModuleId == fromM && it.fromPortId == fromP && it.toModuleId == toM && it.toPortId == toP
        }
        if (duplicate) return

        val st = _uiState.value
        val colorIdx = when (st.cableColorMode) {
            1 -> st.nextCableColorIdx
            2 -> {
                val mod = cur.modules.firstOrNull { it.id == fromM }
                val port = mod?.type?.ports?.firstOrNull { it.id == fromP }
                when (port?.kind) {
                    SignalKind.AUDIO -> 0
                    SignalKind.CV_PITCH -> 1
                    SignalKind.GATE_TRIG -> 2
                    SignalKind.CV_MOD, null -> 3
                }
            }
            else -> st.nextCableColorIdx
        }
        val cable = PatchCable(
            id = "cab_${UUID.randomUUID().toString().take(6)}",
            fromModuleId = fromM,
            fromPortId = fromP,
            toModuleId = toM,
            toPortId = toP,
            colorIndex = colorIdx
        )
        applyPatch(cur.copy(cables = cur.cables + cable))
        if (st.cableColorMode == 0) {
            _uiState.update { it.copy(nextCableColorIdx = (colorIdx + 1) % 8) }
        }
    }

    fun removeCable(cableId: String) {
        val cur = _uiState.value.patch
        applyPatch(cur.copy(cables = cur.cables.filterNot { it.id == cableId }))
    }

    fun disconnectPort(moduleId: String, portId: String) {
        val cur = _uiState.value.patch
        val matching = cur.cables.filter {
            (it.fromModuleId == moduleId && it.fromPortId == portId) ||
                (it.toModuleId == moduleId && it.toPortId == portId)
        }
        if (matching.isEmpty()) return
        // Remove the most recently added cable on that jack first
        val targetId = matching.last().id
        applyPatch(cur.copy(cables = cur.cables.filterNot { it.id == targetId }))
        _uiState.update { it.copy(statusMessage = "Unplugged cable") }
    }

    fun startMidiCcLearn(moduleId: String, paramId: String) {
        _uiState.update {
            it.copy(
                midiLearnTarget = moduleId to paramId,
                statusMessage = "Move a knob or fader on your BLE/USB MIDI controller to bind $paramId..."
            )
        }
    }

    fun cancelMidiCcLearn() {
        _uiState.update { it.copy(midiLearnTarget = null) }
    }

    fun triggerMidiModuleSlotLearn(slot: Int) {
        audioEngine.context.midiState.pendingLearnSlot.set(slot.coerceIn(0, 15))
        _uiState.update { it.copy(statusMessage = "Listening for CC to assign to MIDI slot ${slot + 1}...") }
    }

    private fun bindMidiCc(channel: Int, cc: Int, moduleId: String, paramId: String) {
        val cur = _uiState.value.patch
        val filtered = cur.ccBindings.filterNot { it.moduleId == moduleId && it.paramId == paramId }
        val added = filtered + MidiCcBinding(cc = cc, channel = channel, moduleId = moduleId, paramId = paramId)
        applyPatch(cur.copy(ccBindings = added), pushUndo = false)
    }

    // ===================== Performance View =====================

    fun setPerformanceView(on: Boolean) {
        _uiState.update { it.copy(performanceView = on, performanceEditMode = if (on) it.performanceEditMode else false) }
    }

    fun setPerformanceEditMode(on: Boolean) {
        if (on) commitPerformanceMapping(PerformanceMappings.effective(_uiState.value.patch))
        _uiState.update { it.copy(performanceEditMode = on) }
    }

    /** Stores [mapping] on the active patch only (factory presets in code are never touched). */
    fun commitPerformanceMapping(mapping: List<PerformanceControl>) {
        val newPatch = _uiState.value.patch.copy(performanceMapping = mapping)
        _uiState.update { it.copy(patch = newPatch) }
        scheduleSaveActivePatch(newPatch, immediate = true)
    }

    private fun pushUndoSnapshot() {
        if (undoStack.size >= 20) undoStack.removeFirst()
        undoStack.addLast(_uiState.value.patch)
        redoStack.clear()
        _uiState.update { it.copy(canUndo = true, canRedo = false) }
    }

    fun resetPerformanceToPreset() {
        val cur = _uiState.value.patch
        val base = FactoryPatches.ALL.firstOrNull { it.id == cur.id } ?: presetBaseline?.takeIf { it.id == cur.id } ?: cur
        val mapping = PerformanceMappings.effective(cur)
        pushUndoSnapshot()
        mapping.forEach { c ->
            val v = base.modules.firstOrNull { it.id == c.moduleId }?.params?.get(c.paramId) ?: return@forEach
            setModuleParam(c.moduleId, c.paramId, v)
        }
        _uiState.update { it.copy(statusMessage = "Performance controls reset to preset") }
    }

    /** Subtle random drift (about +/-8% of each control's range), kept inside its safe min/max. */
    fun mutatePerformance(amount: Float = 0.08f) {
        val cur = _uiState.value.patch
        pushUndoSnapshot()
        PerformanceMappings.effective(cur).forEach { c ->
            val m = cur.modules.firstOrNull { it.id == c.moduleId } ?: return@forEach
            val spec = m.type.paramById(c.paramId) ?: return@forEach
            if (spec.steppedLabels.isNotEmpty()) return@forEach
            val lo = (c.min ?: spec.min).coerceIn(spec.min, spec.max)
            val hi = (c.max ?: spec.max).coerceIn(lo, spec.max)
            val v = m.params[c.paramId] ?: spec.defaultValue
            val delta = (kotlin.random.Random.nextFloat() * 2f - 1f) * amount * (hi - lo)
            setModuleParam(c.moduleId, c.paramId, (v + delta).coerceIn(lo, hi))
        }
        _uiState.update { it.copy(statusMessage = "Mutated") }
    }

    fun loadFactoryPatch(patch: RackPatch) {
        applyPatch(patch.copy(updatedAtMs = System.currentTimeMillis()), pushUndo = true)
        _uiState.update { it.copy(selectedModuleId = null, statusMessage = "Loaded \"${patch.name}\"") }
    }

    fun saveCurrentPatchAs(name: String, description: String) {
        val trimmed = name.trim().ifEmpty { "My CowRack Patch" }
        val newId = "user_${trimmed.lowercase().replace(Regex("[^a-z0-9]+"), "_")}_${System.currentTimeMillis() % 10000}"
        val saved = repo.saveUserPatch(
            _uiState.value.patch.let { it.copy(performanceMapping = PerformanceMappings.effective(it)) }.copy(id = newId, name = trimmed, description = description.trim(), author = "User")
        )
        applyPatch(saved, pushUndo = false)
        _uiState.update {
            it.copy(
                userPatches = repo.listUserPatches(),
                statusMessage = "Saved \"$trimmed\""
            )
        }
    }

    fun deleteUserPatch(patchId: String) {
        repo.deleteUserPatch(patchId)
        _uiState.update { it.copy(userPatches = repo.listUserPatches(), statusMessage = "Deleted patch") }
    }

    fun exportPatchUri(uri: Uri) {
        val ok = repo.exportPatchToUri(_uiState.value.patch, uri)
        _uiState.update { it.copy(statusMessage = if (ok) "Exported .cowrack patch" else "Patch export failed") }
    }

    fun importPatchUri(uri: Uri) {
        val loaded = repo.importPatchFromUri(uri)
        if (loaded != null) {
            val saved = repo.saveUserPatch(loaded)
            applyPatch(saved)
            _uiState.update {
                it.copy(
                    userPatches = repo.listUserPatches(),
                    statusMessage = "Imported \"${loaded.name}\""
                )
            }
        } else {
            _uiState.update { it.copy(statusMessage = "Could not read .cowrack JSON file") }
        }
    }

    fun importWavToModule(moduleId: String, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val wave = getApplication<Application>().contentResolver.openInputStream(uri)?.use {
                WavCodec.readWavTo48k(it)
            }
            if (wave == null) {
                _uiState.update { it.copy(statusMessage = "Unsupported WAV format (use PCM 8/16/24/32-bit)") }
                return@launch
            }
            when (val dsp = audioEngine.modulePool[moduleId]) {
                is SamplerDsp -> dsp.loadWave(wave)
                is TapeDsp -> dsp.loadWave(wave)
                is WtVcoDsp -> dsp.loadCustomWavetable(wave)
            }
            _uiState.update { it.copy(statusMessage = "Loaded WAV (${wave.left.size / 48000f}s @ 48kHz)") }
        }
    }

    fun exportWavFromModule(moduleId: String, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val dsp = audioEngine.modulePool[moduleId]
            val ok = getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                when (dsp) {
                    is TapeDsp -> {
                        val len = dsp.validFrames.coerceAtLeast(48000)
                        WavCodec.write48kStereoWav(dsp.tapeL, dsp.tapeR, len, out)
                        true
                    }
                    is SamplerDsp -> {
                        WavCodec.write48kStereoWav(dsp.bufferL, dsp.bufferR, dsp.recordedFrames, out)
                        true
                    }
                    else -> false
                }
            } ?: false
            _uiState.update {
                it.copy(statusMessage = if (ok) "Exported 48kHz 16-bit stereo WAV" else "Nothing recorded to export yet")
            }
        }
    }

    fun onMicPermissionGranted(granted: Boolean) {
        audioEngine.ensureMicLoopStarted(granted)
    }

    // Hardware QWERTY keyboard routing for KEYBD:1, KEYBD:2, and INKEYS
    fun handleKeyEvent(event: KeyEvent): Boolean {
        val isDown = event.action == KeyEvent.ACTION_DOWN
        val isUp = event.action == KeyEvent.ACTION_UP
        if (!isDown && !isUp) return false
        val state = audioEngine.context.midiState

        val lowerMap = mapOf(
            KeyEvent.KEYCODE_Z to 0, KeyEvent.KEYCODE_S to 1, KeyEvent.KEYCODE_X to 2,
            KeyEvent.KEYCODE_D to 3, KeyEvent.KEYCODE_C to 4, KeyEvent.KEYCODE_V to 5,
            KeyEvent.KEYCODE_G to 6, KeyEvent.KEYCODE_B to 7, KeyEvent.KEYCODE_H to 8,
            KeyEvent.KEYCODE_N to 9, KeyEvent.KEYCODE_J to 10, KeyEvent.KEYCODE_M to 11,
            KeyEvent.KEYCODE_COMMA to 12
        )
        val upperMap = mapOf(
            KeyEvent.KEYCODE_Q to 0, KeyEvent.KEYCODE_2 to 1, KeyEvent.KEYCODE_W to 2,
            KeyEvent.KEYCODE_3 to 3, KeyEvent.KEYCODE_E to 4, KeyEvent.KEYCODE_R to 5,
            KeyEvent.KEYCODE_5 to 6, KeyEvent.KEYCODE_T to 7, KeyEvent.KEYCODE_6 to 8,
            KeyEvent.KEYCODE_Y to 9, KeyEvent.KEYCODE_7 to 10, KeyEvent.KEYCODE_U to 11,
            KeyEvent.KEYCODE_I to 12
        )
        val inkeyCodes = intArrayOf(
            KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_4,
            KeyEvent.KEYCODE_5, KeyEvent.KEYCODE_6, KeyEvent.KEYCODE_7, KeyEvent.KEYCODE_8
        )

        lowerMap[event.keyCode]?.let { idx ->
            state.qwertyLowerKeys[idx] = isDown
            if (isDown) state.lastLowerIndex = idx
            return true
        }
        upperMap[event.keyCode]?.let { idx ->
            state.qwertyUpperKeys[idx] = isDown
            if (isDown) state.lastUpperIndex = idx
            return true
        }
        val inIdx = inkeyCodes.indexOf(event.keyCode)
        if (inIdx >= 0) {
            state.inkeysState[inIdx] = isDown
            return true
        }
        return false
    }

    // BLE / USB MIDI Actions
    fun startBluetoothMidiScan() = midiManager.startBluetoothMidiScan()
    fun stopBluetoothMidiScan() = midiManager.stopBluetoothMidiScan()
    fun toggleShowAllBle(showAll: Boolean) {
        midiManager.setShowAllBleDevices(showAll)
        _uiState.update { it.copy(showAllBleDevices = showAll) }
    }
    fun refreshUsbMidi() = midiManager.refreshConnectedDevices()
    fun connectBleDevice(address: String) = midiManager.connectBluetoothDevice(address)
    fun disconnectMidiDevice(id: String) = midiManager.disconnectDevice(id)
    fun applyMidiControllerProfile(profileId: String) {
        val prof = MidiControllerProfiles.findById(profileId)
        val slotArr = audioEngine.context.midiState.mappedCcSlot
        for (i in 0..15) {
            slotArr[i] = prof.defaultCcs.getOrElse(i) { i + 1 }
        }
        _uiState.update {
            it.copy(
                selectedMidiProfileId = prof.id,
                statusMessage = "Applied ${prof.brand} ${prof.model} CC map"
            )
        }
    }

    // Updater
    fun setAutoCheckUpdates(enabled: Boolean) {
        AndroidAppUpdater.setAutoCheckEnabled(getApplication(), enabled)
        _uiState.update { it.copy(autoCheckUpdates = enabled) }
    }

    fun checkForUpdates(manual: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = AndroidAppUpdater.checkForUpdate(getApplication(), includeSkipped = manual)
            res.onSuccess { info ->
                if (info != null) {
                    _uiState.update { it.copy(updateAvailable = info, updateStatusMessage = null) }
                } else if (manual) {
                    _uiState.update { it.copy(statusMessage = "CowRack Modular Synth v${AndroidAppUpdater.currentVersion} is up to date!") }
                }
            }.onFailure { err ->
                if (manual) {
                    _uiState.update { it.copy(statusMessage = "Update check failed: ${err.message}") }
                }
            }
        }
    }

    fun dismissUpdateDialog() {
        _uiState.update { it.copy(updateAvailable = null, updateDownloadProgress = null, updateStatusMessage = null) }
    }

    fun skipUpdateVersion(ver: String) {
        AndroidAppUpdater.setSkippedVersion(getApplication(), ver)
        dismissUpdateDialog()
    }

    fun downloadAndInstallUpdate(info: ReleaseUpdateInfo) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(updateDownloadProgress = 0.01f, updateStatusMessage = "Downloading ${info.tagName}...") }
            val dl = AndroidAppUpdater.downloadApk(getApplication(), info) { d, total ->
                val p = if (total > 0) (d.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0.5f
                _uiState.update { it.copy(updateDownloadProgress = p) }
            }
            dl.onSuccess { file ->
                _uiState.update { it.copy(updateDownloadProgress = 1f) }
                val inst = AndroidAppUpdater.installDownloadedApk(getApplication(), file)
                _uiState.update {
                    it.copy(
                        updateDownloadProgress = null,
                        updateStatusMessage = inst.getOrElse { e -> e.message }
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        updateDownloadProgress = null,
                        updateStatusMessage = "Download failed: ${err.message}"
                    )
                }
            }
        }
    }

    // Focus Sheet, Trace Signal Path, Cable Color Controls
    fun focusModule(moduleId: String?) {
        _uiState.update {
            it.copy(
                focusedModuleId = moduleId,
                selectedModuleId = moduleId ?: it.selectedModuleId
            )
        }
    }

    fun toggleHighlightSignalPath() {
        val next = !_uiState.value.highlightSignalPath
        _uiState.update {
            it.copy(
                highlightSignalPath = next,
                statusMessage = if (next) "TRACE ON: tap any module to isolate its signal chain" else "TRACE OFF"
            )
        }
    }

    fun setCableColorMode(mode: Int) {
        val m = mode.coerceIn(0, 2)
        val label = when (m) {
            1 -> "Manual Swatch Color"
            2 -> "By Signal Type (1V/Oct, Audio, Gate, CV)"
            else -> "Cycle All 8 Colors"
        }
        _uiState.update { it.copy(cableColorMode = m, statusMessage = "Cable Color: $label") }
    }

    fun selectCableColor(index: Int) {
        _uiState.update {
            it.copy(
                nextCableColorIdx = index.coerceIn(0, 7),
                cableColorMode = 1,
                statusMessage = "Selected cable color #${index.coerceIn(0, 7) + 1}"
            )
        }
    }

    // Performance Morph Snapshots
    fun togglePerformanceBar() {
        _uiState.update { it.copy(showPerformanceBar = !it.showPerformanceBar) }
    }

    fun captureSnapshot(slot: Int, customName: String? = null) {
        val s = slot.coerceIn(0, 7)
        val cur = _uiState.value.patch
        val captured = RackSnapshot(
            slotIndex = s,
            name = customName?.trim()?.ifEmpty { null } ?: "Scene ${s + 1}",
            moduleParams = cur.modules.associate { it.id to it.params }
        )
        val updatedSnaps = (cur.snapshots.filterNot { it.slotIndex == s } + captured)
            .sortedBy { it.slotIndex }
        applyPatch(cur.copy(snapshots = updatedSnaps), pushUndo = false)
        _uiState.update { it.copy(statusMessage = "Captured Scene S${s + 1}") }
    }

    fun recallSnapshot(slot: Int) {
        val s = slot.coerceIn(0, 7)
        val cur = _uiState.value.patch
        val snap = cur.snapshots.firstOrNull { it.slotIndex == s }
        if (snap == null) {
            _uiState.update { it.copy(statusMessage = "Slot S${s + 1} is empty — tap STORE or long-press to capture") }
            return
        }
        val updatedMods = cur.modules.map { mod ->
            val stored = snap.moduleParams[mod.id]
            if (stored != null) {
                for ((k, v) in stored) audioEngine.updateModuleParam(mod.id, k, v)
                mod.copy(params = mod.params + stored)
            } else mod
        }
        val np = cur.copy(modules = updatedMods)
        repo.saveLastActivePatch(np)
        _uiState.update {
            it.copy(
                patch = np,
                morphSceneA = s,
                morphAmount = 0f,
                statusMessage = "Recalled S${s + 1}: ${snap.name}"
            )
        }
    }

    fun cycleMorphSceneA() {
        val st = _uiState.value
        val slots = st.patch.snapshots.map { it.slotIndex }.sorted().ifEmpty { (0..7).toList() }
        val nextIdx = (slots.indexOf(st.morphSceneA) + 1) % slots.size
        _uiState.update { it.copy(morphSceneA = slots[nextIdx]) }
    }

    fun cycleMorphSceneB() {
        val st = _uiState.value
        val slots = st.patch.snapshots.map { it.slotIndex }.sorted().ifEmpty { (0..7).toList() }
        val nextIdx = (slots.indexOf(st.morphSceneB) + 1) % slots.size
        _uiState.update { it.copy(morphSceneB = slots[nextIdx]) }
    }

    fun setMorphAmount(t: Float) {
        val clampedT = t.coerceIn(0f, 1f)
        val st = _uiState.value
        val cur = st.patch
        val snapA = cur.snapshots.firstOrNull { it.slotIndex == st.morphSceneA }
        val snapB = cur.snapshots.firstOrNull { it.slotIndex == st.morphSceneB }
        if (snapA != null && snapB != null) {
            val updatedMods = cur.modules.map { mod ->
                val mapA = snapA.moduleParams[mod.id]
                val mapB = snapB.moduleParams[mod.id]
                if (mapA == null && mapB == null) {
                    mod
                } else {
                    val newParams = HashMap(mod.params)
                    for (spec in mod.type.params) {
                        val vA = mapA?.get(spec.id)
                        val vB = mapB?.get(spec.id)
                        if (vA != null || vB != null) {
                            val a = vA ?: (mod.params[spec.id] ?: spec.defaultValue)
                            val b = vB ?: (mod.params[spec.id] ?: spec.defaultValue)
                            val interp = interpolateParamValue(spec, a, b, clampedT)
                            newParams[spec.id] = interp
                            audioEngine.updateModuleParam(mod.id, spec.id, interp)
                        }
                    }
                    mod.copy(params = newParams)
                }
            }
            val np = cur.copy(modules = updatedMods)
            _uiState.update { it.copy(patch = np, morphAmount = clampedT) }
            scheduleSaveActivePatch(np, immediate = false)
        } else {
            _uiState.update { it.copy(morphAmount = clampedT) }
        }
    }

    fun startMorphMidiLearn() {
        _uiState.update {
            it.copy(
                learningMorphCc = true,
                midiLearnTarget = null,
                statusMessage = "Move a CC fader/knob to control Morph A<->B..."
            )
        }
    }

    fun clearMorphCcBinding() {
        _uiState.update {
            it.copy(
                morphCcBinding = null,
                learningMorphCc = false,
                statusMessage = "Cleared Morph MIDI CC binding"
            )
        }
    }

    // Multi-Select Grouping & Sub-Racks
    fun toggleGroupMode() {
        val next = !_uiState.value.groupSelectMode
        _uiState.update {
            it.copy(
                groupSelectMode = next,
                groupSelectedIds = if (next) it.groupSelectedIds else emptySet(),
                statusMessage = if (next) "GROUP mode: tap modules to multi-select" else null
            )
        }
    }

    fun toggleModuleInGroup(moduleId: String) {
        _uiState.update { st ->
            val next = if (moduleId in st.groupSelectedIds) st.groupSelectedIds - moduleId else st.groupSelectedIds + moduleId
            st.copy(groupSelectedIds = next, selectedModuleId = moduleId)
        }
    }

    fun clearGroupSelection() {
        _uiState.update { it.copy(groupSelectedIds = emptySet(), groupSelectMode = false) }
    }

    fun duplicateSelectedGroup() {
        val st = _uiState.value
        val cur = st.patch
        val ids = st.groupSelectedIds
        if (ids.isEmpty()) return
        val tmpl = SubRackLibrary.extractSubRack(cur, ids, "Group Copy") ?: return
        val targetRow = cur.modules.firstOrNull { it.id in ids }?.row ?: 0
        val res = SubRackLibrary.instantiateSubRack(tmpl, cur, targetRow, st.nextCableColorIdx)
        applyPatch(res.patch, pushUndo = true)
        _uiState.update {
            it.copy(
                groupSelectedIds = res.addedModuleIds.toSet(),
                statusMessage = "Duplicated ${res.addedModuleIds.size} modules & internal cables"
            )
        }
    }

    fun moveSelectedGroupToRow(targetRow: Int) {
        val st = _uiState.value
        val cur = st.patch
        val ids = st.groupSelectedIds
        if (ids.isEmpty() || targetRow !in 0 until cur.rowCount) return
        val baseSlot = (cur.modules.filter { it.row == targetRow && it.id !in ids }.maxOfOrNull { it.slotIndex } ?: -1) + 1
        val movingSorted = cur.modules.filter { it.id in ids }.sortedWith(compareBy({ it.row }, { it.slotIndex }))
        val newSlotMap = movingSorted.withIndex().associate { (i, m) -> m.id to (baseSlot + i) }
        val updated = cur.modules.map { m ->
            val ns = newSlotMap[m.id]
            if (ns != null) m.copy(row = targetRow, slotIndex = ns) else m
        }
        applyPatch(cur.copy(modules = updated), pushUndo = true)
        _uiState.update { it.copy(statusMessage = "Moved ${movingSorted.size} modules to Row ${targetRow + 1}") }
    }

    fun deleteSelectedGroup() {
        val st = _uiState.value
        val cur = st.patch
        val ids = st.groupSelectedIds
        if (ids.isEmpty()) return
        val allOuts = cur.modules.filter { it.type == ModuleType.OUT }
        val keepOutId = if (allOuts.isNotEmpty() && allOuts.all { it.id in ids }) allOuts.first().id else null
        val removeIds = if (keepOutId != null) ids - keepOutId else ids
        if (removeIds.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "Keep at least one Master OUT module in the rack") }
            return
        }
        val remaining = cur.modules.filterNot { it.id in removeIds }
        val remainingCables = cur.cables.filterNot { it.fromModuleId in removeIds || it.toModuleId in removeIds }
        val remainingBindings = cur.ccBindings.filterNot { it.moduleId in removeIds }
        applyPatch(cur.copy(modules = remaining, cables = remainingCables, ccBindings = remainingBindings), pushUndo = true)
        _uiState.update {
            it.copy(
                groupSelectedIds = emptySet(),
                selectedModuleId = null,
                statusMessage = if (keepOutId != null) "Deleted ${removeIds.size} modules (kept OUT)" else "Deleted ${removeIds.size} modules"
            )
        }
    }

    fun saveSelectedAsSubRack(name: String, description: String = "") {
        val st = _uiState.value
        val tmpl = SubRackLibrary.extractSubRack(st.patch, st.groupSelectedIds, name, description)
        if (tmpl == null) {
            _uiState.update { it.copy(statusMessage = "Select at least one module to save a Sub-Rack") }
            return
        }
        val saved = repo.saveSubRack(tmpl)
        _uiState.update {
            it.copy(
                userSubRacks = repo.listSubRacks(),
                groupSelectMode = false,
                groupSelectedIds = emptySet(),
                statusMessage = "Saved Sub-Rack \"${saved.name}\""
            )
        }
    }

    fun insertSubRack(template: SubRackTemplate, targetRow: Int = -1) {
        val st = _uiState.value
        val cur = st.patch
        val row = if (targetRow in 0 until cur.rowCount) targetRow else {
            val counts = IntArray(cur.rowCount) { r -> cur.modules.count { it.row == r } }
            counts.indices.minByOrNull { counts[it] } ?: 0
        }
        val res = SubRackLibrary.instantiateSubRack(template, cur, row, st.nextCableColorIdx)
        applyPatch(res.patch, pushUndo = true)
        _uiState.update {
            it.copy(
                selectedModuleId = res.addedModuleIds.firstOrNull(),
                statusMessage = "Inserted \"${template.name}\" (${res.addedModuleIds.size} modules) into Row ${row + 1}"
            )
        }
    }

    fun deleteUserSubRack(templateId: String) {
        repo.deleteSubRack(templateId)
        _uiState.update { it.copy(userSubRacks = repo.listSubRacks(), statusMessage = "Deleted Sub-Rack template") }
    }

    // CowLink LAN & Inter-App Sync
    fun setLinkEnabled(enabled: Boolean) {
        linkManager.setEnabled(enabled)
        _uiState.update { it.copy(statusMessage = if (enabled) "CowLink Sync Enabled" else "CowLink Sync Off") }
    }

    fun setLinkScaleSync(enabled: Boolean) {
        linkManager.setScaleSyncEnabled(enabled)
    }

    fun setLinkQuantum(q: Int) {
        linkManager.setQuantum(q)
    }

    override fun onCleared() {
        super.onCleared()
        linkManager.stop()
        midiManager.close()
        audioEngine.stopEngine()
    }
}
