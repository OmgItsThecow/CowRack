package com.cowrack.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.cowrack.model.ModuleType
import com.cowrack.ui.theme.CowRackColors

@Composable
fun ManualHelpDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = CowRackColors.BgPanel,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, CowRackColors.BorderHairline, RoundedCornerShape(12.dp))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("CowRack Modular Synth Manual", color = CowRackColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Close, "Close", tint = CowRackColors.TextSecondary)
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp)
                ) {
                    item {
                        GuideCard(
                            title = "Patching & Gestures",
                            body = "• Drag from ANY jack (Output -> Input OR Input -> Output) to patch a cable.\n" +
                                "• Both 1-to-many stacked Outputs AND many-to-1 summed Inputs work seamlessly!\n" +
                                "• Tap a patched jack to unplug its cable.\n" +
                                "• Drag vertically on knobs for precision tuning; double-tap any knob to reset.\n" +
                                "• Long-press ANY knob on ANY module to activate MIDI CC Learn!\n" +
                                "• Pinch to zoom (45%–155%) and drag the rack background to pan."
                        )
                    }
                    item {
                        GuideCard(
                            title = "Native BLE & USB MIDI",
                            body = "• Tap BLE MIDI in the top bar -> Scan BLE MIDI.\n" +
                                "• Direct GATT high-priority connection works with M-VAVE SMC-PAD, SMK-37 Pro, SMK-25 Mini, WIDI, Korg, Akai, Roland, Arturia, etc.\n" +
                                "• Bidirectional: patch any sequencer into MIDI OUT CV / OUT GT to drive external synths!\n" +
                                "• Add MIDI:POLY for instant 8-voice polyphonic modular patches."
                        )
                    }
                    item {
                        GuideCard(
                            title = "Eurorack Signal Convention (48 kHz 32-bit Float)",
                            body = "• Audio: ±5.0 V nominal (OUT module applies EQ & soft limiting).\n" +
                                "• Pitch CV (1V/Oct): 0.0 V = C4 (261.63 Hz, MIDI 60); +1.0 V = C5.\n" +
                                "• Gates & Triggers: +5.0 V High / 0.0 V Low (1.5 V rising threshold)."
                        )
                    }
                    item {
                        HorizontalDivider(color = CowRackColors.BorderHairline)
                        Text("MODULE REFERENCE (${ModuleType.entries.size} MODULES)", color = CowRackColors.Amber, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    }
                    items(ModuleType.entries, key = { it.name }) { mod ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(CowRackColors.BgCard)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = "${mod.code} — ${mod.displayName}",
                                color = mod.category.accentColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(mod.description, color = CowRackColors.TextSecondary, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideCard(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CowRackColors.BgCard)
            .border(0.8.dp, CowRackColors.BorderHairline, RoundedCornerShape(8.dp))
            .padding(10.dp)
    ) {
        Text(title, color = CowRackColors.Turquoise, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text(body, color = CowRackColors.TextPrimary, fontSize = 10.5.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp))
    }
}
