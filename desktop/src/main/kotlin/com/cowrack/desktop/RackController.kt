package com.cowrack.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cowrack.data.FactoryPatches
import com.cowrack.dsp.EngineTelemetry
import com.cowrack.model.ModuleInstance
import com.cowrack.model.ModuleType
import com.cowrack.model.PatchCable
import com.cowrack.model.PortDirection
import com.cowrack.model.PortRef
import com.cowrack.model.RackLimits
import com.cowrack.model.RackPatch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

/** Desktop state holder: owns the patch, the audio engine and on-disk storage (~/.cowrack). */
class RackController {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }
    private val dir = File(System.getProperty("user.home"), ".cowrack").apply { mkdirs() }
    private val activeFile = File(dir, "active.cowrack")
    private val userDir = File(dir, "patches").apply { mkdirs() }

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
    var status by mutableStateOf<String?>(null)
    var nextCableColor by mutableStateOf(0)
        private set

    init {
        engine.setGlobalPlay(false)
        engine.updatePatch(patch)
        engine.start()
    }

    private fun loadActive(): RackPatch =
        runCatching { json.decodeFromString<RackPatch>(activeFile.readText()) }.getOrNull() ?: FactoryPatches.defaultPatch()

    private fun apply(p: RackPatch) {
        patch = p
        engine.updatePatch(p)
        runCatching { activeFile.writeText(json.encodeToString(p)) }
    }

    fun loadPatch(p: RackPatch) {
        play(false)
        selectedModuleId = null
        apply(p)
        status = "Loaded ${p.name}"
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

    fun play(p: Boolean) { isPlaying = p; engine.setGlobalPlay(p) }
    fun mute(m: Boolean) { isMuted = m; engine.setMuted(m) }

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
        apply(patch.copy(modules = patch.modules.map { if (it.id == added) it.copy(params = src.params, customData = src.customData) else it }))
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
        patch = patch.copy(modules = patch.modules.map { if (it.id == moduleId) it.copy(params = it.params + (paramId to value)) else it })
        runCatching { activeFile.writeText(json.encodeToString(patch)) }
    }

    fun setCustomData(moduleId: String, key: String, value: String) {
        var merged: Map<String, String> = emptyMap()
        patch = patch.copy(modules = patch.modules.map {
            if (it.id == moduleId) { merged = it.customData + (key to value); it.copy(customData = merged) } else it
        })
        engine.updateModuleCustomData(moduleId, merged)
    }

    fun shutdown() { engine.stop() }
}
