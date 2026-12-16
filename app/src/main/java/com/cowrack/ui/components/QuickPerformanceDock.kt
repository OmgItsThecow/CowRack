package com.cowrack.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cowrack.ui.theme.CowRackColors

@Composable
fun QuickPerformanceDock(
    octave: Int,
    onShiftOctave: (Int) -> Unit,
    onNoteEvent: (midiNote: Int, down: Boolean) -> Unit,
    onClose: () -> Unit
) {
    val activeMap = remember { mutableStateMapOf<Int, Boolean>() }
    val noteNames = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CowRackColors.BgPanel)
            .border(1.dp, CowRackColors.BorderHairline)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "MIDI PERFORMANCE KEYS",
                color = CowRackColors.Turquoise,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(CowRackColors.BgCard)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Icon(
                    Icons.Default.ChevronLeft,
                    "Octave Down",
                    tint = CowRackColors.TextPrimary,
                    modifier = Modifier.size(18.dp).clickable { onShiftOctave(-1) }
                )
                Text("OCT C$octave", color = CowRackColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                Icon(
                    Icons.Default.ChevronRight,
                    "Octave Up",
                    tint = CowRackColors.TextPrimary,
                    modifier = Modifier.size(18.dp).clickable { onShiftOctave(1) }
                )
            }
            Text(
                text = "Drives MIDI & MIDI:POLY modules live",
                color = CowRackColors.TextMuted,
                fontSize = 9.5.sp,
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.Default.Close,
                "Hide Keyboard",
                tint = CowRackColors.TextSecondary,
                modifier = Modifier.size(18.dp).clickable { onClose() }
            )
        }
        Spacer(Modifier.height(5.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
        ) {
            for (semi in 0..17) {
                val midi = (octave + 1) * 12 + semi
                val pc = semi % 12
                val isSharp = pc in setOf(1, 3, 6, 8, 10)
                val pressed = activeMap[midi] == true
                Box(
                    contentAlignment = Alignment.BottomCenter,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(if (isSharp) 0.72f else 1f)
                        .clip(RoundedCornerShape(bottomStart = 5.dp, bottomEnd = 5.dp, topStart = 2.dp, topEnd = 2.dp))
                        .background(
                            when {
                                pressed -> CowRackColors.Turquoise
                                isSharp -> Color(0xFF1D222D)
                                else -> Color(0xFFECEFF4)
                            }
                        )
                        .border(0.6.dp, Color.Black.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                        .pointerInput(midi) {
                            detectTapGestures(
                                onPress = {
                                    activeMap[midi] = true
                                    onNoteEvent(midi, true)
                                    tryAwaitRelease()
                                    activeMap[midi] = false
                                    onNoteEvent(midi, false)
                                }
                            )
                        }
                        .padding(bottom = 4.dp)
                ) {
                    if (pc == 0 || pressed) {
                        Text(
                            text = noteNames[pc],
                            color = if (pressed || !isSharp) Color.Black else CowRackColors.TextSecondary,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
