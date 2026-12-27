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
                            title = "Getting Started (30-Second Tour)",
                            body = "1. Tap PATCHES and load a factory rack, then tap RUN to hear it.\n" +
                                "2. Tap + MODULE to add modules; drag from any jack to another jack to patch a cable.\n" +
                                "3. Drag knobs vertically to turn them; double-tap a knob to reset it.\n" +
                                "4. Tap a module to select it and open its focus sheet; tap TRACE, then a module, to isolate its whole signal chain.\n" +
                                "5. Tap KEYS for the playable keyboard dock, SCENES for morph snapshots, and ? anytime to reopen this guide."
                        )
                    }
                    item {
                        GuideCard(
                            title = "Icon Guide — Top Bar",
                            body = "• RUN / PAUSED: start or stop the audio engine. SYNC: re-sync all clocks & sequencers.\n" +
                                "• + MODULE: add a module. PATCHES: factory/user patch library.\n" +
                                "• SCENES: snapshot/morph performance bar. GROUP: multi-select modules to move/duplicate/delete together.\n" +
                                "• LINK: CowLink local network & inter-app sync. Bluetooth MIDI: Bluetooth/USB MIDI controllers.\n" +
                                "• KEYS: quick keyboard performance dock. Curved arrows: undo / redo.\n" +
                                "• Speaker: mute. PANIC: kill stuck notes/gates. ? : this manual. Update arrow: check for app updates.\n" +
                                "• Telemetry pill: audio backend + latency, audio CPU %, and DROP n if audio dropouts were detected."
                        )
                    }
                    item {
                        GuideCard(
                            title = "Icon Guide — Rack Toolbar",
                            body = "• R/C indicator + arrows: jump between rows and columns; tap the indicator to return to the top-left.\n" +
                                "• TRACE: highlight one module's upstream/downstream signal chain and dim everything else.\n" +
                                "• Colored dot: pick the next cable color. Cable %: cycle cable opacity.\n" +
                                "• +ROW: add another rack row (up to 8)."
                        )
                    }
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
                            title = "Bluetooth & USB MIDI",
                            body = "• Tap BLE MIDI in the top bar -> Scan Bluetooth.\n" +
                                "• Direct GATT high-priority connection works with M-VAVE SMC-PAD, SMK-37 Pro, SMK-25 Mini, WIDI, Korg, Akai, Roland, Arturia, etc.\n" +
                                "• Bidirectional: patch any sequencer into MIDI OUT CV / OUT GT to drive external synths!\n" +
                                "• Add MIDI:POLY for instant 8-voice polyphonic modular patches."
                        )
                    }
                    item {
                        GuideCard(
                            title = "Eurorack Signal Convention (48 kHz 32-bit Float)",
                            body = "• Audio: ±5.0 V nominal (OUT module applies equalizer & soft limiting).\n" +
                                "• Pitch CV (1V/Oct): 0.0 V = C4 (261.63 Hz, MIDI 60); +1.0 V = C5.\n" +
                                "• Gates & Triggers: +5.0 V High / 0.0 V Low (1.5 V rising threshold)."
                        )
                    }
                    item {
                        GuideCard(
                            title = "Abbreviation Glossary",
                            body = "• ATT / DEC / SUS / REL: Attack, Decay, Sustain, Release (how a sound fades in and out).\n" +
                                "• ADSR: 4-stage envelope combining Attack, Decay, Sustain, and Release.\n" +
                                "• AUX / SND / RET: Auxiliary, Send, Return (routing audio to/from shared effects).\n" +
                                "• BLE: Bluetooth Low Energy (wireless MIDI controllers).\n" +
                                "• BPM: Beats Per Minute (tempo).\n" +
                                "• CC: Control Change (MIDI message used to automate knobs).\n" +
                                "• CV: Control Voltage (a signal that modulates pitch, volume, or other knobs).\n" +
                                "• DSP: Digital Signal Processing (the audio engine).\n" +
                                "• EQ: Equalizer (boosts or cuts bass, mid, and treble frequencies).\n" +
                                "• FX: Audio Effects (delay, reverb, distortion, etc.).\n" +
                                "• LFO: Low-Frequency Oscillator (slow repeating wave used for wobble/modulation).\n" +
                                "• MIDI: Musical Instrument Digital Interface (notes & controls from keyboards/pads).\n" +
                                "• S&H: Sample & Hold (grabs random/stepped values on each clock pulse).\n" +
                                "• VCA / VCF / VCO: Voltage-Controlled Amplifier (volume), Filter (tone), Oscillator (sound source).\n" +
                                "• WAV: Uncompressed audio file format."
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
