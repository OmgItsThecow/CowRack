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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.cowrack.sync.CowLinkSyncManager
import com.cowrack.sync.LinkSyncState
import com.cowrack.ui.theme.CowRackColors
import kotlin.math.roundToInt

@Composable
fun LinkSyncDialog(
    linkState: LinkSyncState,
    onSetEnabled: (Boolean) -> Unit,
    onSetScaleSync: (Boolean) -> Unit,
    onSetQuantum: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val activeBeat = (linkState.beatPhase * linkState.quantum).toInt().coerceIn(0, (linkState.quantum - 1).coerceAtLeast(0))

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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Link, null, tint = CowRackColors.Turquoise, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(
                            text = "CowLink Local Network & CowSuite Sync",
                            color = CowRackColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "UDP ${CowLinkSyncManager.MULTICAST_GROUP}:${CowLinkSyncManager.SYNC_PORT} + CowDrums / Spellchord Bridge",
                            color = CowRackColors.TextSecondary,
                            fontSize = 10.sp
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, null, tint = CowRackColors.TextSecondary)
                    }
                }

                // Enable Switch + BPM Readout
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(CowRackColors.BgCard)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Enable CowLink Network Sync", color = CowRackColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (linkState.enabled) "Active · ${linkState.sessionBpm.roundToInt()} BPM" else "Standby",
                            color = if (linkState.enabled) CowRackColors.Emerald else CowRackColors.TextMuted,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Switch(
                        checked = linkState.enabled,
                        onCheckedChange = onSetEnabled,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = CowRackColors.Turquoise)
                    )
                }

                // Live Beat Phase Bar Meter
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(CowRackColors.BgOled)
                        .border(0.8.dp, CowRackColors.BorderHairline, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "BAR PHASE (${activeBeat + 1}/${linkState.quantum})",
                            color = CowRackColors.Turquoise,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${linkState.sessionBpm.roundToInt()} BPM",
                            color = CowRackColors.Amber,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val cells = linkState.quantum.coerceIn(1, 16)
                        for (b in 0 until cells) {
                            val lit = linkState.enabled && b <= activeBeat
                            val isDownbeat = b == 0
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        when {
                                            lit && isDownbeat -> CowRackColors.Amber
                                            lit -> CowRackColors.Turquoise
                                            else -> Color(0xFF1A2230)
                                        }
                                    )
                            )
                        }
                    }
                }

                // Quantum Selector + Scale Sync
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("QUANTUM (BEATS PER BAR)", color = CowRackColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        for (q in listOf(1, 2, 4, 8, 16)) {
                            val sel = linkState.quantum == q
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (sel) CowRackColors.Turquoise.copy(alpha = 0.22f) else CowRackColors.BgCard)
                                    .border(1.dp, if (sel) CowRackColors.Turquoise else CowRackColors.BorderHairline, RoundedCornerShape(6.dp))
                                    .clickable { onSetQuantum(q) }
                                    .padding(vertical = 6.dp)
                            ) {
                                Text("$q", color = if (sel) CowRackColors.Turquoise else CowRackColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(CowRackColors.BgCard)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sync Musical Key & Scale", color = CowRackColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Last Key: ${linkState.syncedKeyLabel}", color = CowRackColors.Violet, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                    Switch(
                        checked = linkState.scaleSyncEnabled,
                        onCheckedChange = onSetScaleSync,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = CowRackColors.Violet)
                    )
                }

                // Discovered Peers
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "CONNECTED PEERS (${linkState.peers.size})",
                        color = CowRackColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (linkState.peers.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(CowRackColors.BgCard)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = if (linkState.enabled) {
                                    "Listening for CowRack, CowDrums & Spellchord on Wi-Fi / Android Broadcast..."
                                } else {
                                    "Turn on CowLink Sync above to discover local network & CowSuite peers."
                                },
                                color = CowRackColors.TextMuted,
                                fontSize = 11.sp
                            )
                        }
                    } else {
                        for (peer in linkState.peers) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(CowRackColors.BgCard)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(peer.appName, color = CowRackColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Text("${peer.bpm.roundToInt()} BPM", color = CowRackColors.Turquoise, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }
        }
    }
}
