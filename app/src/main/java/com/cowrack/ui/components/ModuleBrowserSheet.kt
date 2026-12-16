package com.cowrack.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.cowrack.model.ModuleCategory
import com.cowrack.model.ModuleType
import com.cowrack.ui.theme.CowRackColors

@Composable
fun ModuleBrowserDialog(
    targetRow: Int,
    onAddModule: (ModuleType, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<ModuleCategory?>(null) }

    val filtered = remember(query, selectedCategory) {
        val q = query.trim().lowercase()
        ModuleType.entries.filter { mod ->
            val catOk = selectedCategory == null || mod.category == selectedCategory
            val qOk = q.isEmpty() ||
                mod.code.lowercase().contains(q) ||
                mod.displayName.lowercase().contains(q) ||
                mod.description.lowercase().contains(q) ||
                mod.searchTags.any { it.lowercase().contains(q) }
            catOk && qOk
        }
    }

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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Add Eurorack Module (${ModuleType.entries.size} Available)",
                            color = CowRackColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (targetRow >= 0) "Inserting into Row ${targetRow + 1}" else "Auto-places in balanced row",
                            color = CowRackColors.Turquoise,
                            fontSize = 11.sp
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Close, "Close", tint = CowRackColors.TextSecondary)
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search VCO, FM, Euclid, Fish, Reverb, BLE...") },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = CowRackColors.TextSecondary) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Category Filter Chips
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    CategoryChip("ALL (${ModuleType.entries.size})", selectedCategory == null, CowRackColors.Turquoise) {
                        selectedCategory = null
                    }
                    for (cat in ModuleCategory.entries) {
                        val cnt = ModuleType.entries.count { it.category == cat }
                        CategoryChip("${cat.displayName} ($cnt)", selectedCategory == cat, cat.accentColor) {
                            selectedCategory = if (selectedCategory == cat) null else cat
                        }
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 390.dp)
                ) {
                    items(filtered, key = { it.name }) { mod ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(CowRackColors.BgCard)
                                .border(0.8.dp, CowRackColors.BorderHairline, RoundedCornerShape(8.dp))
                                .clickable {
                                    onAddModule(mod, targetRow)
                                    onDismiss()
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(mod.category.accentColor)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = mod.code,
                                        color = mod.category.accentColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Text(
                                        text = mod.displayName,
                                        color = CowRackColors.TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (mod.isCowRackExclusive) {
                                        Text(
                                            text = "COW+",
                                            color = CowRackColors.Amber,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(CowRackColors.Amber.copy(alpha = 0.16f))
                                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = mod.description,
                                    color = CowRackColors.TextSecondary,
                                    fontSize = 10.5.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text("${mod.hpWidth}HP", color = CowRackColors.TextMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                                Spacer(Modifier.height(3.dp))
                                Icon(Icons.Default.Add, null, tint = CowRackColors.Turquoise, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryChip(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) accent else CowRackColors.BgCard)
            .border(1.dp, if (selected) accent else CowRackColors.BorderHairline, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.Black else CowRackColors.TextPrimary,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
