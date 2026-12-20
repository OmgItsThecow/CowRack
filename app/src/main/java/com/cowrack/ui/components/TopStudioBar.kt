package com.cowrack.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cowrack.R
import com.cowrack.ui.theme.CowRackColors
import kotlin.math.roundToInt

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.cowrack.dsp.EngineTelemetry
import kotlinx.coroutines.flow.StateFlow

@Composable
fun TopStudioBar(
    patchName: String,
    isPlaying: Boolean,
    isMuted: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    telemetryFlow: StateFlow<EngineTelemetry>,
    connectedMidiCount: Int,
    showQuickDock: Boolean,
    showPerformanceBar: Boolean = false,
    groupSelectMode: Boolean = false,
    linkEnabled: Boolean = false,
    linkPeerCount: Int = 0,
    onTogglePlay: () -> Unit,
    onSyncClocks: () -> Unit,
    onToggleMute: () -> Unit,
    onPanic: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onOpenAddModule: () -> Unit,
    onOpenPatches: () -> Unit,
    onOpenMidi: () -> Unit,
    onToggleQuickDock: () -> Unit,
    onTogglePerformanceBar: () -> Unit = {},
    onToggleGroupMode: () -> Unit = {},
    onOpenLinkDialog: () -> Unit = {},
    onOpenHelp: () -> Unit,
    onCheckUpdates: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(CowRackColors.BgPanel)
            .border(0.8.dp, CowRackColors.BorderHairline)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        // Brand Badge + Active Patch Title
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(CowRackColors.BgCard)
                .clickable { onOpenPatches() }
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                contentDescription = "CowRack Modular Synth",
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(6.dp))
            )
            Spacer(Modifier.width(6.dp))
            Column {
                Text("COWRACK MODULAR SYNTH", color = CowRackColors.Amber, fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
                Text(
                    text = patchName,
                    color = CowRackColors.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Play / Pause + Sync
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (isPlaying) CowRackColors.Turquoise else CowRackColors.BgCard)
                .border(1.dp, CowRackColors.Turquoise, RoundedCornerShape(8.dp))
                .clickable { onTogglePlay() }
                .padding(horizontal = 9.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = "Play/Pause",
                tint = if (isPlaying) Color.Black else CowRackColors.Turquoise,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(3.dp))
            Text(
                text = if (isPlaying) "RUN" else "PAUSED",
                color = if (isPlaying) Color.Black else CowRackColors.Turquoise,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        TopChip("SYNC", CowRackColors.Sky, Icons.Default.Refresh) { onSyncClocks() }

        // + Module
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(CowRackColors.Amber)
                .clickable { onOpenAddModule() }
                .padding(horizontal = 9.dp, vertical = 6.dp)
        ) {
            Icon(Icons.Default.Add, null, tint = Color.Black, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(3.dp))
            Text("MODULE", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
        }

        // Patches
        TopChip("PATCHES", CowRackColors.TextPrimary, Icons.Default.FolderOpen) { onOpenPatches() }

        // Scenes / Morph Bar Toggle
        TopChip(
            label = "SCENES",
            color = if (showPerformanceBar) CowRackColors.Turquoise else CowRackColors.TextSecondary,
            icon = Icons.Default.Tune,
            highlighted = showPerformanceBar
        ) { onTogglePerformanceBar() }

        // Group Multi-Select Toggle
        TopChip(
            label = "GROUP",
            color = if (groupSelectMode) CowRackColors.Amber else CowRackColors.TextSecondary,
            icon = Icons.Default.SelectAll,
            highlighted = groupSelectMode
        ) { onToggleGroupMode() }

        // CowLink LAN & Inter-App Sync Pill
        TopChip(
            label = if (linkPeerCount > 0) "LINK ($linkPeerCount)" else "LINK",
            color = if (linkEnabled) CowRackColors.Emerald else CowRackColors.TextSecondary,
            icon = Icons.Default.Link,
            highlighted = linkEnabled
        ) { onOpenLinkDialog() }

        // BLE & USB MIDI Pill
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (connectedMidiCount > 0) CowRackColors.Turquoise.copy(alpha = 0.18f) else CowRackColors.BgCard)
                .border(
                    1.dp,
                    if (connectedMidiCount > 0) CowRackColors.Turquoise else CowRackColors.BorderHairline,
                    RoundedCornerShape(8.dp)
                )
                .clickable { onOpenMidi() }
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Icon(
                Icons.Default.Bluetooth,
                null,
                tint = if (connectedMidiCount > 0) CowRackColors.Turquoise else CowRackColors.TextSecondary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (connectedMidiCount > 0) "MIDI ($connectedMidiCount)" else "BLE MIDI",
                color = if (connectedMidiCount > 0) CowRackColors.Turquoise else CowRackColors.TextPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Quick Perform Dock Toggle
        TopChip(
            label = "KEYS",
            color = if (showQuickDock) CowRackColors.Amber else CowRackColors.TextSecondary,
            icon = Icons.Default.Piano,
            highlighted = showQuickDock
        ) { onToggleQuickDock() }

        // Undo / Redo
        TopChip(
            label = "UNDO",
            color = if (canUndo) CowRackColors.TextPrimary else CowRackColors.TextMuted.copy(alpha = 0.4f),
            icon = Icons.AutoMirrored.Filled.Undo,
            highlighted = false
        ) { if (canUndo) onUndo() }
        TopChip(
            label = "REDO",
            color = if (canRedo) CowRackColors.TextPrimary else CowRackColors.TextMuted.copy(alpha = 0.4f),
            icon = Icons.AutoMirrored.Filled.Redo,
            highlighted = false
        ) { if (canRedo) onRedo() }

        // Mute + Panic
        TopChip(
            label = "MUTE",
            color = if (isMuted) CowRackColors.Rose else CowRackColors.Turquoise,
            icon = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
            highlighted = isMuted
        ) { onToggleMute() }

        TopChip("PANIC", CowRackColors.Rose, Icons.Default.WarningAmber) { onPanic() }

        StudioTelemetryPill(telemetryFlow)

        TopChip("HELP", CowRackColors.TextSecondary, Icons.AutoMirrored.Filled.HelpOutline) { onOpenHelp() }
        TopChip("UPDATE", CowRackColors.TextSecondary, Icons.Default.SystemUpdate) { onCheckUpdates() }
    }
}

@Composable
private fun StudioTelemetryPill(telemetryFlow: StateFlow<EngineTelemetry>) {
    val telemetry by telemetryFlow.collectAsState()
    val dspCpuLoad = telemetry.dspCpuLoad
    val vuLeft = telemetry.vuLeft
    val vuRight = telemetry.vuRight
    val audioBackendInfo = telemetry.audioBackendInfo
    Column(
        horizontalAlignment = Alignment.End,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(CowRackColors.BgOled)
            .border(0.7.dp, CowRackColors.BorderHairline, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = audioBackendInfo,
                color = CowRackColors.TextSecondary,
                fontSize = 7.5.sp,
                fontFamily = FontFamily.Monospace
            )
            if (telemetry.ringUnderrunCount > 0) {
                Text(
                    text = "DROP ${telemetry.ringUnderrunCount}",
                    color = CowRackColors.Rose,
                    fontSize = 7.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
            val cpuPct = if (dspCpuLoad.isFinite()) (dspCpuLoad * 100f).roundToInt().coerceIn(0, 999) else 0
            Text(
                text = "DSP ${cpuPct}%",
                color = if (dspCpuLoad.isFinite() && dspCpuLoad > 0.75f) CowRackColors.Rose else CowRackColors.Turquoise,
                fontSize = 8.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            MiniLevelStrip(vuLeft)
            MiniLevelStrip(vuRight)
        }
    }
}

@Composable
private fun TopChip(
    label: String,
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (highlighted) color.copy(alpha = 0.16f) else CowRackColors.BgCard)
            .border(1.dp, if (highlighted) color else CowRackColors.BorderHairline, RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun IconSquareButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(CowRackColors.BgCard)
            .border(0.8.dp, CowRackColors.BorderHairline, RoundedCornerShape(7.dp))
            .clickable(enabled = enabled) { onClick() }
    ) {
        Icon(icon, null, tint = if (enabled) tint else CowRackColors.TextMuted.copy(alpha = 0.4f), modifier = Modifier.size(15.dp))
    }
}

@Composable
private fun MiniLevelStrip(level: Float) {
    val safeLvl = if (level.isFinite()) level.coerceIn(0f, 1f) else 0f
    Box(
        modifier = Modifier
            .width(18.dp)
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color(0xFF1A202C))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(safeLvl)
                .height(4.dp)
                .background(if (safeLvl > 0.85f) CowRackColors.Rose else CowRackColors.Turquoise)
        )
    }
}
