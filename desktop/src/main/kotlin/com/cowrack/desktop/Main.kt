package com.cowrack.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import com.cowrack.data.FactoryPatches
import com.cowrack.data.SubRackLibrary
import com.cowrack.model.ModuleCategory
import com.cowrack.model.ModuleType
import com.cowrack.ui.components.RackCanvasView
import com.cowrack.ui.theme.CowRackColors
import com.cowrack.ui.theme.CowRackTheme

fun main() = application {
    val controller = remember { RackController() }
    Window(
        onCloseRequest = { controller.shutdown(); exitApplication() },
        title = "CowRack Modular Synth",
        state = WindowState(width = 1360.dp, height = 860.dp),
        onKeyEvent = {
            if (it.type == KeyEventType.KeyDown) {
                when {
                    it.key == Key.Spacebar -> { controller.play(!controller.isPlaying); true }
                    it.isCtrlPressed && it.key == Key.Z -> { controller.undo(); true }
                    it.isCtrlPressed && it.key == Key.Y -> { controller.redo(); true }
                    else -> false
                }
            } else false
        }
    ) {
        CowRackTheme { DesktopApp(controller) }
    }
}

@Composable
private fun DesktopApp(c: RackController) {
    var showAdd by remember { mutableStateOf(false) }
    var addRow by remember { mutableStateOf(-1) }
    val cpu by c.telemetry.collectAsState()

    Column(Modifier.fillMaxSize().background(CowRackColors.BgChassis)) {
        TopBar(c, cpu.dspCpuLoad, onAdd = { addRow = -1; showAdd = true })
        if (c.showSceneBar) {
            Row(
                Modifier.fillMaxWidth().background(CowRackColors.BgCard).padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(onClick = c::captureSceneA) { Text("CAP A", color = CowRackColors.Turquoise) }
                Slider(
                    value = c.morphValue,
                    onValueChange = { c.applySceneMorph(it) },
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = c::captureSceneB) { Text("CAP B", color = CowRackColors.Amber) }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            RackCanvasView(
                patch = c.patch,
                telemetryFlow = c.telemetry,
                selectedModuleId = c.selectedModuleId,
                cableOpacity = c.cableOpacity,
                highlightSignalPath = c.highlightSignalPath,
                midiLearnTarget = c.midiLearnTarget,
                midiLog = c.midiLog,
                mappedCcSlots = IntArray(16),
                nextCableColorIdx = c.nextCableColor,
                onSelectModule = { c.selectedModuleId = it },
                onParamChange = { m, p, v, _ -> c.setParam(m, p, v) },
                onCustomDataChange = { m, k, v -> c.setCustomData(m, k, v) },
                onCommand = { m, cmd, arg -> c.engine.sendModuleCommand(m, cmd, arg) },
                onStartMidiLearn = c::startMidiLearn,
                onMidiModuleSlotLearn = {},
                onOpenMidiDialog = c::refreshMidi,
                onImportWav = {},
                onExportWav = {},
                onMoveModule = c::moveModule,
                onDuplicateModule = c::duplicateModule,
                onDeleteModule = c::deleteModule,
                onConnectPorts = c::connect,
                onDisconnectPort = c::disconnect,
                onAddRow = c::addRow,
                onCycleCableOpacity = c::cycleCableOpacity,
                onOpenAddModuleForRow = { addRow = it; showAdd = true }
            )
        }
        c.status?.let {
            Text(it, color = CowRackColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
        }
    }
    if (showAdd) AddModuleDialog(onPick = { c.addModule(it, addRow); showAdd = false }, onDismiss = { showAdd = false })
}

@Composable
private fun TopBar(c: RackController, cpu: Float, onAdd: () -> Unit) {
    var presets by remember { mutableStateOf(false) }
    var subRacks by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().background(CowRackColors.BgRail).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("COWRACK", color = CowRackColors.Turquoise, fontSize = 17.sp)
        TextButton(onClick = { c.play(!c.isPlaying) }) { Text(if (c.isPlaying) "⏸ PAUSE" else "▶ PLAY") }
        TextButton(onClick = { c.mute(!c.isMuted) }) { Text(if (c.isMuted) "🔇 MUTED" else "🔊 MUTE") }
        TextButton(onClick = onAdd) { Text("+ MOD") }
        Box {
            TextButton(onClick = { subRacks = true }) { Text("+ SUB-RACK ▾") }
            DropdownMenu(expanded = subRacks, onDismissRequest = { subRacks = false }) {
                SubRackLibrary.BUILT_IN.forEach { sr ->
                    DropdownMenuItem(text = { Text(sr.name) }, onClick = { c.addSubRack(sr); subRacks = false })
                }
            }
        }
        Box {
            TextButton(onClick = { presets = true }) { Text("PRESETS ▾ ${c.patch.name}") }
            DropdownMenu(expanded = presets, onDismissRequest = { presets = false }) {
                FactoryPatches.ALL.forEach { p ->
                    DropdownMenuItem(text = { Text(p.name) }, onClick = { c.loadPatch(p); presets = false })
                }
                c.userPatches().forEach { p ->
                    DropdownMenuItem(text = { Text("★ ${p.name}") }, onClick = { c.loadPatch(p); presets = false })
                }
            }
        }
        TextButton(onClick = c::undo, enabled = c.canUndo) { Text("↶") }
        TextButton(onClick = c::redo, enabled = c.canRedo) { Text("↷") }
        TextButton(onClick = { c.showSceneBar = !c.showSceneBar }) {
            Text("MORPH", color = if (c.showSceneBar) CowRackColors.Turquoise else CowRackColors.TextSecondary)
        }
        TextButton(onClick = { c.highlightSignalPath = !c.highlightSignalPath }) {
            Text("TRACE", color = if (c.highlightSignalPath) CowRackColors.Amber else CowRackColors.TextSecondary)
        }
        TextButton(onClick = c::refreshMidi) { Text("MIDI") }
        TextButton(onClick = c::toggleCowLink) {
            Text("LINK", color = if (c.isCowLinkEnabled) CowRackColors.Turquoise else CowRackColors.TextSecondary)
        }
        TextButton(onClick = c::toggleMic) {
            Text("MIC", color = if (c.isMicEnabled) CowRackColors.Rose else CowRackColors.TextSecondary)
        }
        TextButton(onClick = c::saveUserPatch) { Text("SAVE") }
        Box(Modifier.weight(1f))
        Text("CPU ${(cpu * 100).toInt()}%  ·  ${c.telemetry.value.audioBackendInfo}", color = CowRackColors.TextSecondary, fontSize = 11.sp)
    }
}

@Composable
private fun AddModuleDialog(onPick: (ModuleType) -> Unit, onDismiss: () -> Unit) {
    var cat by remember { mutableStateOf(ModuleCategory.entries.first()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Text("Add module") },
        text = {
            Row(Modifier.height(420.dp).width(640.dp)) {
                LazyColumn(Modifier.width(200.dp)) {
                    items(ModuleCategory.entries.toList()) {
                        Text(
                            it.displayName,
                            color = if (it == cat) it.accentColor else CowRackColors.TextSecondary,
                            modifier = Modifier.fillMaxWidth().clickable { cat = it }.padding(8.dp)
                        )
                    }
                }
                LazyColumn(Modifier.weight(1f)) {
                    items(ModuleType.entries.filter { it.category == cat }) { t ->
                        Column(Modifier.fillMaxWidth().clickable { onPick(t) }.padding(8.dp)) {
                            Text("${t.code} — ${t.displayName}  (${t.hpWidth} HP)", color = CowRackColors.TextPrimary)
                            Text(t.description, color = CowRackColors.TextMuted, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    )
}
