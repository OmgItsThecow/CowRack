package com.cowrack.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cowrack.model.RackSnapshot
import com.cowrack.ui.theme.CowRackColors
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PerformanceMorphBar(
    snapshots: List<RackSnapshot>,
    sceneA: Int,
    sceneB: Int,
    morphAmount: Float,
    morphCcBinding: Pair<Int, Int>?,
    learningMorphCc: Boolean,
    onRecallSnapshot: (Int) -> Unit,
    onCaptureSnapshot: (Int) -> Unit,
    onCycleSceneA: () -> Unit,
    onCycleSceneB: () -> Unit,
    onMorphChange: (Float) -> Unit,
    onLearnMorphCc: () -> Unit,
    onClearMorphCc: () -> Unit
) {
    var storeArmed by remember { mutableStateOf(false) }
    val bySlot = remember(snapshots) { snapshots.associateBy { it.slotIndex } }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF10131B))
            .border(0.7.dp, CowRackColors.BorderHairline)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        // Store / Capture toggle
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(if (storeArmed) CowRackColors.Amber else CowRackColors.BgCard)
                .border(
                    1.dp,
                    if (storeArmed) CowRackColors.Amber else CowRackColors.BorderHairline,
                    RoundedCornerShape(6.dp)
                )
                .clickable { storeArmed = !storeArmed }
                .padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            Text(
                text = if (storeArmed) "TAP SLOT" else "SAVE",
                color = if (storeArmed) Color(0xFF140D02) else CowRackColors.Amber,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace
            )
        }

        // S1..S8 Snapshot Pads
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1.15f)
                .horizontalScroll(rememberScrollState())
        ) {
            for (slot in 0..7) {
                val snap = bySlot[slot]
                val isA = slot == sceneA
                val isB = slot == sceneB
                val borderCol = when {
                    storeArmed -> CowRackColors.Amber
                    isA && isB -> CowRackColors.Turquoise
                    isA -> CowRackColors.Turquoise
                    isB -> CowRackColors.Amber
                    snap != null -> CowRackColors.BorderRail
                    else -> CowRackColors.BorderHairline
                }
                val bgCol = when {
                    snap == null -> Color(0xFF0B0E14)
                    isA -> CowRackColors.Turquoise.copy(alpha = 0.2f)
                    isB -> CowRackColors.Amber.copy(alpha = 0.2f)
                    else -> CowRackColors.BgCard
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(bgCol)
                        .border(if (isA || isB) 1.3.dp else 0.8.dp, borderCol, RoundedCornerShape(6.dp))
                        .combinedClickable(
                            onClick = {
                                if (storeArmed) {
                                    onCaptureSnapshot(slot)
                                    storeArmed = false
                                } else {
                                    onRecallSnapshot(slot)
                                }
                            },
                            onLongClick = {
                                onCaptureSnapshot(slot)
                                storeArmed = false
                            }
                        )
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "S${slot + 1}",
                            color = if (snap != null) CowRackColors.TextPrimary else CowRackColors.TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        if (isA) {
                            Text("A", color = CowRackColors.Turquoise, fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        if (isB) {
                            Text("B", color = CowRackColors.Amber, fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    if (snap != null) {
                        Text(
                            text = snap.name.take(7),
                            color = CowRackColors.TextSecondary,
                            fontSize = 7.5.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // A <-> B Morph Selector & Crossfader
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(CowRackColors.Turquoise.copy(alpha = 0.16f))
                    .border(0.8.dp, CowRackColors.Turquoise, RoundedCornerShape(5.dp))
                    .clickable { onCycleSceneA() }
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Text(
                    "A:S${sceneA + 1}",
                    color = CowRackColors.Turquoise,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(26.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(CowRackColors.Turquoise, CowRackColors.Amber)
                            )
                        )
                )
                Slider(
                    value = morphAmount,
                    onValueChange = onMorphChange,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.Transparent,
                        inactiveTrackColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(CowRackColors.Amber.copy(alpha = 0.16f))
                    .border(0.8.dp, CowRackColors.Amber, RoundedCornerShape(5.dp))
                    .clickable { onCycleSceneB() }
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Text(
                    "B:S${sceneB + 1}",
                    color = CowRackColors.Amber,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            Text(
                text = "${(morphAmount * 100f).roundToInt()}%",
                color = CowRackColors.TextSecondary,
                fontSize = 9.5.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.width(30.dp)
            )

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(
                        when {
                            learningMorphCc -> CowRackColors.Rose.copy(alpha = 0.25f)
                            morphCcBinding != null -> CowRackColors.Violet.copy(alpha = 0.22f)
                            else -> CowRackColors.BgCard
                        }
                    )
                    .border(
                        0.8.dp,
                        if (learningMorphCc) CowRackColors.Rose else if (morphCcBinding != null) CowRackColors.Violet else CowRackColors.BorderHairline,
                        RoundedCornerShape(5.dp)
                    )
                    .combinedClickable(
                        onClick = { onLearnMorphCc() },
                        onLongClick = { onClearMorphCc() }
                    )
                    .padding(horizontal = 5.dp, vertical = 3.dp)
            ) {
                Text(
                    text = when {
                        learningMorphCc -> "CC..."
                        morphCcBinding != null -> "CC${morphCcBinding.second}"
                        else -> "MIDI"
                    },
                    color = if (learningMorphCc) CowRackColors.Rose else CowRackColors.Violet,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}
