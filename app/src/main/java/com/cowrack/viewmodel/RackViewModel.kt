package com.cowrack.viewmodel

import android.app.Application
import android.net.Uri
import android.view.KeyEvent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cowrack.data.FactoryPatches
import com.cowrack.data.PatchRepository
import com.cowrack.dsp.EngineTelemetry
import com.cowrack.dsp.MidiOutSink
import com.cowrack.dsp.ModularAudioEngine
import com.cowrack.dsp.SamplerDsp
import com.cowrack.dsp.TapeDsp
import com.cowrack.dsp.WavCodec
import com.cowrack.midi.CowRackMidiManager
import com.cowrack.midi.MidiInputListener
import com.cowrack.model.MidiCcBinding
import com.cowrack.model.MidiControllerProfiles
import com.cowrack.model.MidiDeviceEntry
import com.cowrack.model.MidiMessageLogEntry
import com.cowrack.model.MidiTransportAction
import com.cowrack.model.ModuleInstance
import com.cowrack.model.ModuleType
import com.cowrack.model.PatchCable
import com.cowrack.model.PortDirection
import com.cowrack.model.RackPatch
import com.cowrack.update.AndroidAppUpdater
import com.cowrack.update.ReleaseUpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class RackUiState(
    val patch: RackPatch = FactoryPatches.defaultPatch(),
    val userPatches: List<RackPatch> = emptyList(),
    val isPlaying: Boolean = true,
    val isMuted: Boolean = false,
    val cableOpacity: Float = 0.86f,
    val nextCableColorIdx: Int = 0,
    val selectedModuleId: String? = null,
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
    val autoCheckUpdates: Boolean = true
)

class RackViewModel(app: Application) : AndroidViewModel(app) {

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

            val learn = _uiState.value.midiLearnTarget
            if (learn != null) {
                bindMidiCc(channel, cc, learn.first, learn.second)
                _uiState.update {
                    it.copy(
                        midiLearnTarget = null,
                        statusMessage = "Mapped CC$cc (CH${channel + 1}) -> ${learn.second}"
                    )
                }
            } else {
                // Apply any bound MIDI CC to target module parameters smoothly
                val patch = _uiState.value.patch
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
        _uiState.update {
            it.copy(
                patch = restored,
                userPatches = savedList,
                autoCheckUpdates = AndroidAppUpdater.isAutoCheckEnabled(app)
            )
        }
        audioEngine.setMidiOutSink(object : MidiOutSink {
            override fun sendNoteOn(channel: Int, note: Int, velocity: Int) = midiManager.sendNoteOn(channel, note, velocity)
            override fun sendNoteOff(channel: Int, note: Int) = midiManager.sendNoteOff(channel, note)
            override fun sendControlChange(channel: Int, cc: Int, value: Int) = midiManager.sendControlChange(channel, cc, value)
            override fun sendClockPulse() = midiManager.sendClockPulse()
        })
        audioEngine.updatePatch(restored)
        audioEngine.startEngine()
        midiManager.start()

        if (AndroidAppUpdater.isAutoCheckEnabled(app)) {
            checkForUpdates(manual = false)
        }
    }

    private fun applyPatch(newPatch: RackPatch, pushUndo: Boolean = true) {
        val cur = _uiState.value.patch
        if (pushUndo && cur != newPatch) {
            if (undoStack.size >= 20) undoStack.removeFirst()
            undoStack.addLast(cur)
            redoStack.clear()
        }
        audioEngine.updatePatch(newPatch)
        repo.saveLastActivePatch(newPatch)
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

    fun setPlaying(play: Boolean) {
        audioEngine.setGlobalPlay(play)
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
        val cur = _uiState.value.cableOpacity
        val next = when {
            cur > 0.9f -> 0.35f
            cur > 0.6f -> 1.0f
            cur > 0.2f -> 0.0f
            else -> 0.86f
        }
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

    fun addModule(type: ModuleType, targetRow: Int = -1) {
        val cur = _uiState.value.patch
        val row = if (targetRow in 0 until cur.rowCount) targetRow else {
            val counts = IntArray(cur.rowCount) { r -> cur.modules.count { it.row == r } }
            counts.indices.minByOrNull { counts[it] } ?: 0
        }
        val nextSlot = (cur.modules.filter { it.row == row }.maxOfOrNull { it.slotIndex } ?: -1) + 1
        val inst = ModuleInstance(
            id = "${type.name.lowercase()}_${UUID.randomUUID().toString().take(6)}",
            type = type,
            row = row,
            slotIndex = nextSlot
        )
        applyPatch(cur.copy(modules = cur.modules + inst))
        _uiState.update { it.copy(selectedModuleId = inst.id, statusMessage = "Added ${type.code} to Row ${row + 1}") }
    }

    fun duplicateModule(moduleId: String) {
        val cur = _uiState.value.patch
        val src = cur.modules.firstOrNull { it.id == moduleId } ?: return
        val rowMods = cur.modules.filter { it.row == src.row }.sortedBy { it.slotIndex }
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
            val nextSlot = (cur.modules.filter { it.row == targetRow }.maxOfOrNull { it.slotIndex } ?: -1) + 1
            val updated = cur.modules.map { if (it.id == moduleId) it.copy(row = targetRow, slotIndex = nextSlot) else it }
            applyPatch(cur.copy(modules = updated))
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
        if (cur.rowCount >= 4) return
        applyPatch(cur.copy(rowCount = cur.rowCount + 1))
        _uiState.update { it.copy(statusMessage = "Expanded case to ${cur.rowCount + 1} rows") }
    }

    fun setModuleParam(moduleId: String, paramId: String, value: Float, pushUndo: Boolean = false) {
        audioEngine.updateModuleParam(moduleId, paramId, value)
        val cur = _uiState.value.patch
        val updated = cur.modules.map { m ->
            if (m.id == moduleId) m.copy(params = m.params + (paramId to value)) else m
        }
        val newPatch = cur.copy(modules = updated)
        if (pushUndo) {
            applyPatch(newPatch, pushUndo = true)
        } else {
            repo.saveLastActivePatch(newPatch)
            _uiState.update { it.copy(patch = newPatch) }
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

        val colorIdx = _uiState.value.nextCableColorIdx
        val cable = PatchCable(
            id = "cab_${UUID.randomUUID().toString().take(6)}",
            fromModuleId = fromM,
            fromPortId = fromP,
            toModuleId = toM,
            toPortId = toP,
            colorIndex = colorIdx
        )
        applyPatch(cur.copy(cables = cur.cables + cable))
        _uiState.update { it.copy(nextCableColorIdx = (colorIdx + 1) % 8) }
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

    fun loadFactoryPatch(patch: RackPatch) {
        applyPatch(patch.copy(updatedAtMs = System.currentTimeMillis()), pushUndo = true)
        _uiState.update { it.copy(selectedModuleId = null, statusMessage = "Loaded \"${patch.name}\"") }
    }

    fun saveCurrentPatchAs(name: String, description: String) {
        val trimmed = name.trim().ifEmpty { "My CowRack Patch" }
        val newId = "user_${trimmed.lowercase().replace(Regex("[^a-z0-9]+"), "_")}_${System.currentTimeMillis() % 10000}"
        val saved = repo.saveUserPatch(
            _uiState.value.patch.copy(id = newId, name = trimmed, description = description.trim(), author = "User")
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
                    _uiState.update { it.copy(statusMessage = "CowRack v${AndroidAppUpdater.currentVersion} is up to date!") }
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

    override fun onCleared() {
        super.onCleared()
        midiManager.close()
        audioEngine.stopEngine()
    }
}
