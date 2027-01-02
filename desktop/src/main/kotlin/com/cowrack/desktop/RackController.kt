package com.cowrack.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cowrack.data.FactoryPatches
import com.cowrack.data.SubRackLibrary
import com.cowrack.dsp.EngineTelemetry
import com.cowrack.model.MidiCcBinding
import com.cowrack.model.MidiMessageLogEntry
import com.cowrack.model.ModuleInstance
import com.cowrack.model.ModuleType
import com.cowrack.model.PatchCable
import com.cowrack.model.PortDirection
import com.cowrack.model.PortRef
import com.cowrack.model.RackLimits
import com.cowrack.model.RackPatch
import com.cowrack.model.SubRackTemplate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.pow

/** Desktop state holder: owns the patch, audio engine, MIDI, CowLink, Undo/Redo, Scenes, and debounced storage. */
class RackController {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }
    private val dir = File(System.getProperty("user.home"), ".cowrack").apply { mkdirs() }
    private val activeFile = File(dir, "active.cowrack")
    private val userDir = File(dir, "patches").apply { mkdirs() }

    private val saveExecutor = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "CowRack-AutoSave").apply { isDaemon = true }
    }
    private var pendingSave: ScheduledFuture<*>? = null

    private val _telemetry = MutableStateFlow(EngineTelemetry())
    val telemetry: StateFlow<EngineTelemetry> = _telemetry
    val engine = DesktopAudioEngine { _telemetry.value = it }

    var patch by mutableStateOf(loadActive())
        private set
    var selectedModuleId by mutableStateOf<String?>(null)
    var isPlaying by mutableStateOf(false)
        private set
    var isMuted by mutableStateOf(false)
        private set
    var isMicEnabled by mutableStateOf(false)
        private set
    var isCowLinkEnabled by mutableStateOf(false)
        private set
    var highlightSignalPath by mutableStateOf(false)
    var showSceneBar by mutableStateOf(false)
    var cableOpacity by mutableStateOf(0.86f)
        private set
    var status by mutableStateOf<String?>(null)
    var nextCableColor by mutableStateOf(0)
        private set
    var midiLearnTarget by mutableStateOf<Pair<String, String>?>(null)
        private set
    var midiLog by mutableStateOf<List<MidiMessageLogEntry>>(emptyList())
        private set
    var morphValue by mutableStateOf(0f)
        private set

    // 24-level Undo/Redo stacks
    private val undoStack = ArrayDeque<RackPatch>()
    private val redoStack = ArrayDeque<RackPatch>()
    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set

    // Scene Snapshots A (0) & B (1): moduleId -> (paramId -> value)
    private var sceneA: Map<String, Map<String, Float>>? = null
    private var sceneB: Map<String, Map<String, Float>>? = null

    val midiManager = DesktopMidiManager(
        onNoteOn = { ch, note, vel -> engine.noteOn(ch, note, vel) },
        onNoteOff = { ch, note -> engine.noteOff(ch, note) },
        onControlChange = { ch, cc, norm -> handleMidiCc(ch, cc, norm) },
        onPitchBend = { bend -> engine.pitchBend(bend) },
        onLog = { msg ->
            midiLog = (midiLog + MidiMessageLogEntry(System.currentTimeMillis(), "IN", msg)).takeLast(12)
        }
    )

    val cowLink = DesktopCowLinkManager { remoteBpm ->
        val clk = patch.modules.firstOrNull { it.type == ModuleType.CLOCK }
        if (clk != null) {
            setParam(clk.id, "bpm", remoteBpm)
        }
    }

    init {
        engine.setGlobalPlay(false)
        engine.updatePatch(patch)
        engine.start()
        val midiDevs = midiManager.refreshDevices()
        if (midiDevs.isNotEmpty()) {
            status = "MIDI connected: ${midiDevs.joinToString(", ")}"
        }
        captureSceneA()
    }

    private fun loadActive(): RackPatch =
        runCatching { json.decodeFromString<RackPatch>(activeFile.readText()) }.getOrNull() ?: FactoryPatches.defaultPatch()

    private fun scheduleSave(p: RackPatch) {
        pendingSave?.cancel(false)
        pendingSave = saveExecutor.schedule({
            runCatching { activeFile.writeText(json.encodeToString(p)) }
        }, 400, TimeUnit.MILLISECONDS)
    }

    private fun pushUndo() {
        undoStack.addLast(patch)
        while (undoStack.size > 24) undoStack.removeFirst()
        redoStack.clear()
        canUndo = undoStack.isNotEmpty()
        canRedo = false
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        redoStack.addLast(patch)
        val prev = undoStack.removeLast()
        patch = prev
        engine.updatePatch(prev)
        scheduleSave(prev)
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
        status = "Undo"
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack.addLast(patch)
        val next = redoStack.removeLast()
        patch = next
        engine.updatePatch(next)
        scheduleSave(next)
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
        status = "Redo"
    }

    private fun apply(p: RackPatch, recordUndo: Boolean = true) {
        if (recordUndo) pushUndo()
        patch = p
        engine.updatePatch(p)
        scheduleSave(p)
    }

    fun loadPatch(p: RackPatch) {
        play(false)
        selectedModuleId = null
        morphValue = 0f
        apply(p)
        captureSceneA()
        sceneB = null
        status = "Loaded ${p.name}"
    }

    fun addSubRack(template: SubRackTemplate) {
        val targetRow = (0 until patch.rowCount).minByOrNull { usedHp(patch, it) } ?: 0
        val inst = SubRackLibrary.instantiateSubRack(template, patch, targetRow, nextCableColor)
        nextCableColor = (nextCableColor + inst.cables.size) % 8
        val neededRows = maxOf(patch.rowCount, (inst.modules.maxOfOrNull { it.row } ?: 0) + 1)
            .coerceAtMost(RackLimits.MAX_ROWS)
        apply(
            patch.copy(
                rowCount = neededRows,
                modules = patch.modules + inst.modules,
                cables = patch.cables + inst.cables
            )
        )
        status = "Added Sub-Rack: ${template.name} (${inst.modules.size} modules)"
    }

    fun userPatches(): List<RackPatch> =
        (userDir.listFiles { _, n -> n.endsWith(".cowrack") } ?: emptyArray()).mapNotNull {
            runCatching { json.decodeFromString<RackPatch>(it.readText()) }.getOrNull()
        }.sortedByDescending { it.updatedAtMs }

    fun saveUserPatch() {
        val stamped = patch.copy(updatedAtMs = System.currentTimeMillis())
        File(userDir, stamped.id.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".cowrack").writeText(json.encodeToString(stamped))
        status = "Saved ${stamped.name} to ${userDir.path}"
    }

    fun play(p: Boolean) {
        isPlaying = p
        engine.setGlobalPlay(p)
        if (isCowLinkEnabled) {
            val bpm = patch.modules.firstOrNull { it.type == ModuleType.CLOCK }?.params?.get("bpm") ?: 120f
            cowLink.broadcastTempo(bpm, p)
        }
    }

    fun mute(m: Boolean) { isMuted = m; engine.setMuted(m) }

    fun toggleMic() {
        isMicEnabled = !isMicEnabled
        engine.setMicEnabled(isMicEnabled)
        status = if (isMicEnabled) "MIC input active" else "MIC input muted"
    }

    fun toggleCowLink() {
        if (isCowLinkEnabled) {
            cowLink.stop()
            isCowLinkEnabled = false
            status = "CowLink disconnected"
        } else {
            isCowLinkEnabled = cowLink.start()
            status = if (isCowLinkEnabled) "CowLink LAN active (224.76.78.75:20808)" else "CowLink failed to bind multicast"
        }
    }

    fun refreshMidi() {
        val devs = midiManager.refreshDevices()
        status = if (devs.isEmpty()) "No MIDI devices found" else "MIDI: ${devs.joinToString(", ")}"
    }

    fun startMidiLearn(moduleId: String, paramId: String) {
        midiLearnTarget = if (midiLearnTarget == (moduleId to paramId)) null else (moduleId to paramId)
        status = midiLearnTarget?.let { "MIDI Learn: twist a CC knob for ${it.second}..." } ?: "MIDI Learn cancelled"
    }

    private fun handleMidiCc(channel: Int, cc: Int, norm: Float) {
        engine.controlChange(channel, cc, norm)
        val learn = midiLearnTarget
        if (learn != null) {
            val binding = MidiCcBinding(cc = cc, channel = -1, moduleId = learn.first, paramId = learn.second)
            val filtered = patch.ccBindings.filterNot { it.moduleId == learn.first && it.paramId == learn.second }
            patch = patch.copy(ccBindings = filtered + binding)
            scheduleSave(patch)
            midiLearnTarget = null
            status = "Mapped CC $cc -> ${learn.second}"
            return
        }
        // Apply existing CC bindings
        for (b in patch.ccBindings) {
            if (b.cc == cc && (b.channel < 0 || b.channel == channel)) {
                val mod = patch.modules.firstOrNull { it.id == b.moduleId } ?: continue
                val def = mod.type.params.firstOrNull { it.id == b.paramId } ?: continue
                val scaled = def.min + norm * (def.max - def.min)
                setParam(b.moduleId, b.paramId, scaled)
            }
        }
    }

    fun cycleCableOpacity() {
        cableOpacity = when {
            cableOpacity > 0.7f -> 0.42f
            cableOpacity > 0.1f -> 0.0f
            else -> 0.86f
        }
    }

    fun captureSceneA() {
        sceneA = patch.modules.associate { it.id to it.params.toMap() }
        status = "Captured Scene A"
    }

    fun captureSceneB() {
        sceneB = patch.modules.associate { it.id to it.params.toMap() }
        status = "Captured Scene B"
    }

    fun applySceneMorph(t: Float) {
        val clamped = t.coerceIn(0f, 1f)
        morphValue = clamped
        val a = sceneA ?: return
        val b = sceneB ?: return
        val updatedMods = patch.modules.map { mod ->
            val pA = a[mod.id] ?: return@map mod
            val pB = b[mod.id] ?: return@map mod
            val newParams = mod.params.toMutableMap()
            for ((k, vA) in pA) {
                val vB = pB[k] ?: continue
                val v = if (vA > 10f && vB > 10f && (vA / vB > 2f || vB / vA > 2f)) {
                    vA * (vB / vA).pow(clamped)
                } else {
                    vA + (vB - vA) * clamped
                }
                if (abs(v - (newParams[k] ?: v)) > 1e-5f) {
                    newParams[k] = v
                    engine.updateModuleParam(mod.id, k, v)
                }
            }
            mod.copy(params = newParams)
        }
        patch = patch.copy(modules = updatedMods)
    }

    private fun usedHp(p: RackPatch, row: Int, exclude: String? = null) =
        p.modules.filter { it.row == row && it.id != exclude }.sumOf { it.type.hpWidth }

    private fun fits(p: RackPatch, row: Int, t: ModuleType, exclude: String? = null): Boolean {
        val used = usedHp(p, row, exclude)
        return used == 0 || used + t.hpWidth <= RackLimits.MAX_ROW_HP
    }

    private fun findRow(p: RackPatch, start: Int, t: ModuleType, exclude: String? = null): Pair<Int, Int>? {
        val s = start.coerceIn(0, (p.rowCount - 1).coerceAtLeast(0))
        for (r in (s until p.rowCount) + (0 until s)) if (fits(p, r, t, exclude)) return r to p.rowCount
        if (p.rowCount < RackLimits.MAX_ROWS) return p.rowCount to (p.rowCount + 1)
        return null
    }

    fun addModule(type: ModuleType, targetRow: Int = -1) {
        val cur = patch
        val pref = if (targetRow in 0 until cur.rowCount) targetRow
        else (0 until cur.rowCount).minByOrNull { usedHp(cur, it) } ?: 0
        val (row, rows) = findRow(cur, pref, type) ?: run {
            status = "All ${RackLimits.MAX_ROWS} rows are full (${RackLimits.MAX_ROW_HP} HP max per row)"; return
        }
        val slot = (cur.modules.filter { it.row == row }.maxOfOrNull { it.slotIndex } ?: -1) + 1
        val inst = ModuleInstance("${type.name.lowercase()}_${UUID.randomUUID().toString().take(6)}", type, row, slot)
        apply(cur.copy(rowCount = rows, modules = cur.modules + inst))
        selectedModuleId = inst.id
        status = "Added ${type.code} to Row ${row + 1}"
    }

    fun addRow() {
        if (patch.rowCount < RackLimits.MAX_ROWS) apply(patch.copy(rowCount = patch.rowCount + 1))
    }

    fun deleteModule(id: String) {
        val cur = patch
        apply(
            cur.copy(
                modules = cur.modules.filterNot { it.id == id },
                cables = cur.cables.filterNot { it.fromModuleId == id || it.toModuleId == id },
                ccBindings = cur.ccBindings.filterNot { it.moduleId == id }
            )
        )
        if (selectedModuleId == id) selectedModuleId = null
    }

    fun duplicateModule(id: String) {
        val src = patch.modules.firstOrNull { it.id == id } ?: return
        addModule(src.type, src.row)
        val added = selectedModuleId ?: return
        apply(
            patch.copy(modules = patch.modules.map { if (it.id == added) it.copy(params = src.params, customData = src.customData) else it }),
            recordUndo = false
        )
    }

    fun moveModule(id: String, delta: Int, targetRow: Int?) {
        val cur = patch
        val m = cur.modules.firstOrNull { it.id == id } ?: return
        if (targetRow != null && targetRow != m.row && targetRow in 0 until cur.rowCount) {
            if (!fits(cur, targetRow, m.type, id)) { status = "Row ${targetRow + 1} full"; return }
            val slot = (cur.modules.filter { it.row == targetRow && it.id != id }.maxOfOrNull { it.slotIndex } ?: -1) + 1
            apply(cur.copy(modules = cur.modules.map { if (it.id == id) it.copy(row = targetRow, slotIndex = slot) else it }))
            return
        }
        val row = cur.modules.filter { it.row == m.row }.sortedBy { it.slotIndex }.toMutableList()
        val i = row.indexOfFirst { it.id == id }
        val j = (i + delta).coerceIn(0, row.lastIndex)
        if (i < 0 || i == j) return
        row.add(j, row.removeAt(i))
        val re = row.mapIndexed { k, mm -> mm.copy(slotIndex = k) }.associateBy { it.id }
        apply(cur.copy(modules = cur.modules.map { re[it.id] ?: it }))
    }

    fun connect(a: PortRef, b: PortRef) {
        if (a.direction == b.direction) { status = "Connect an output jack to an input jack"; return }
        val (from, to) = if (a.direction == PortDirection.OUTPUT) a to b else b to a
        val cur = patch
        if (cur.cables.any { it.fromModuleId == from.moduleId && it.fromPortId == from.portId && it.toModuleId == to.moduleId && it.toPortId == to.portId }) return
        val cable = PatchCable("cab_${UUID.randomUUID().toString().take(6)}", from.moduleId, from.portId, to.moduleId, to.portId, nextCableColor)
        nextCableColor = (nextCableColor + 1) % 8
        apply(cur.copy(cables = cur.cables + cable))
    }

    fun disconnect(ref: PortRef) {
        val cur = patch
        val last = cur.cables.lastOrNull {
            (it.fromModuleId == ref.moduleId && it.fromPortId == ref.portId) || (it.toModuleId == ref.moduleId && it.toPortId == ref.portId)
        } ?: return
        apply(cur.copy(cables = cur.cables.filterNot { it.id == last.id }))
    }

    fun setParam(moduleId: String, paramId: String, value: Float) {
        engine.updateModuleParam(moduleId, paramId, value)
        val updated = patch.copy(modules = patch.modules.map { if (it.id == moduleId) it.copy(params = it.params + (paramId to value)) else it })
        patch = updated
        // Off-thread debounced auto-save (eliminates UI-thread disk stalls during knob drags).
        scheduleSave(updated)
    }

    fun setCustomData(moduleId: String, key: String, value: String) {
        var merged: Map<String, String> = emptyMap()
        val updated = patch.copy(modules = patch.modules.map {
            if (it.id == moduleId) { merged = it.customData + (key to value); it.copy(customData = merged) } else it
        })
        patch = updated
        engine.updateModuleCustomData(moduleId, merged)
        scheduleSave(updated)
    }

    fun shutdown() {
        pendingSave?.cancel(false)
        runCatching { activeFile.writeText(json.encodeToString(patch)) }
        saveExecutor.shutdownNow()
        cowLink.stop()
        midiManager.closeAll()
        engine.stop()
    }
}
