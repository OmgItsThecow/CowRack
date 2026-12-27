package com.cowrack.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.cowrack.model.MidiControllerProfiles
import com.cowrack.model.MidiDeviceEntry
import com.cowrack.model.MidiMessageLogEntry
import com.cowrack.ui.theme.CowRackColors

@Composable
fun MidiBluetoothDialog(
    connectedDevices: List<MidiDeviceEntry>,
    bleDevices: List<MidiDeviceEntry>,
    isScanning: Boolean,
    showAllBleDevices: Boolean,
    selectedProfileId: String,
    lastMidiActivity: String?,
    midiLog: List<MidiMessageLogEntry>,
    onScanBluetooth: () -> Unit,
    onStopScan: () -> Unit,
    onToggleShowAllBle: (Boolean) -> Unit,
    onRefreshUsb: () -> Unit,
    onConnectBleDevice: (String) -> Unit,
    onDisconnectDevice: (String) -> Unit,
    onApplyProfile: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = CowRackColors.BgPanel,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, CowRackColors.BorderHairline, RoundedCornerShape(12.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Bluetooth, null, tint = CowRackColors.Turquoise, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Bluetooth & USB MIDI",
                        color = CowRackColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Close, "Close", tint = CowRackColors.TextSecondary)
                    }
                }

                // Scan BLE + Refresh USB
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1.35f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(CowRackColors.Turquoise)
                            .clickable { if (isScanning) onStopScan() else onScanBluetooth() }
                            .padding(vertical = 9.dp, horizontal = 10.dp)
                    ) {
                        Icon(
                            imageVector = if (isScanning) Icons.AutoMirrored.Filled.BluetoothSearching else Icons.Default.Bluetooth,
                            contentDescription = "Scan Bluetooth",
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isScanning) "Scanning Bluetooth..." else "Scan Bluetooth",
                            color = Color.Black,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(0.65f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(CowRackColors.BgCard)
                            .border(1.dp, CowRackColors.BorderHairline, RoundedCornerShape(8.dp))
                            .clickable { onRefreshUsb() }
                            .padding(vertical = 9.dp, horizontal = 8.dp)
                    ) {
                        Icon(Icons.Default.Refresh, null, tint = CowRackColors.TextPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("USB", color = CowRackColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Controller Profile Selector
                Text("CONTROLLER CC PROFILE", color = CowRackColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                    MidiControllerProfiles.ALL.forEach { profile ->
                        val selected = profile.id == selectedProfileId
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (selected) CowRackColors.Amber else CowRackColors.BgCard)
                                .border(1.dp, if (selected) CowRackColors.Amber else CowRackColors.BorderHairline, RoundedCornerShape(6.dp))
                                .clickable { onApplyProfile(profile.id) }
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = profile.model,
                                color = if (selected) Color.Black else CowRackColors.TextPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                val activeProfile = MidiControllerProfiles.findById(selectedProfileId)
                Text(activeProfile.hardwareSummary, color = CowRackColors.Turquoise, fontSize = 10.sp)
                Text(activeProfile.pairingHint, color = CowRackColors.TextSecondary, fontSize = 10.sp)

                // Live MIDI Telemetry Box
                OledDisplayFrame(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(2.dp)) {
                        Text(
                            text = lastMidiActivity ?: "Waiting for MIDI input (long-press any knob to CC Learn)...",
                            color = if (lastMidiActivity != null) CowRackColors.Turquoise else CowRackColors.TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (midiLog.isNotEmpty()) {
                            Text(
                                text = midiLog.take(3).joinToString("  |  ") { it.hex },
                                color = CowRackColors.Amber,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Show All BLE checkbox
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Checkbox(
                        checked = showAllBleDevices,
                        onCheckedChange = onToggleShowAllBle,
                        colors = CheckboxDefaults.colors(checkedColor = CowRackColors.Turquoise)
                    )
                    Text(
                        text = "Show all nearby Bluetooth devices (unfiltered)",
                        color = CowRackColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }

                HorizontalDivider(color = CowRackColors.BorderHairline)

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)
                ) {
                    if (connectedDevices.isNotEmpty()) {
                        item {
                            Text("CONNECTED (${connectedDevices.size})", color = CowRackColors.Turquoise, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        items(connectedDevices, key = { it.id }) { dev ->
                            MidiDeviceRow(dev, actionLabel = "Disconnect", actionColor = CowRackColors.Rose) {
                                onDisconnectDevice(dev.id)
                            }
                        }
                    }

                    item {
                        Text("DISCOVERED BLUETOOTH DEVICES", color = CowRackColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    if (bleDevices.isEmpty()) {
                        item {
                            Text(
                                text = if (isScanning) "Searching for Bluetooth MIDI hardware..." else "Tap Scan Bluetooth to discover controllers.",
                                color = CowRackColors.TextMuted,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }
                    } else {
                        items(bleDevices, key = { it.id }) { dev ->
                            MidiDeviceRow(
                                entry = dev,
                                actionLabel = if (dev.connected) "Connected" else "Connect",
                                actionColor = if (dev.connected) CowRackColors.Turquoise else CowRackColors.Amber
                            ) {
                                onConnectBleDevice(dev.id)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MidiDeviceRow(
    entry: MidiDeviceEntry,
    actionLabel: String,
    actionColor: Color,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(7.dp))
            .background(CowRackColors.BgCard)
            .border(0.8.dp, if (entry.connected) CowRackColors.Turquoise else CowRackColors.BorderHairline, RoundedCornerShape(7.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Icon(
            imageVector = if (entry.isBluetooth) Icons.Default.Bluetooth else Icons.Default.Piano,
            contentDescription = null,
            tint = if (entry.connected) CowRackColors.Turquoise else CowRackColors.Amber,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(entry.name, color = CowRackColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(entry.detail, color = CowRackColors.TextSecondary, fontSize = 9.5.sp, maxLines = 1)
        }
        Text(actionLabel, color = actionColor, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
    }
}
