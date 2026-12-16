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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.cowrack.data.SubRackLibrary
import com.cowrack.model.ModuleCategory
import com.cowrack.model.ModuleType
import com.cowrack.model.SubRackTemplate
import com.cowrack.ui.theme.CowRackColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModuleBrowserDialog(
    targetRow: Int,
    userSubRacks: List<SubRackTemplate> = emptyList(),
    onAddModule: (ModuleType, Int) -> Unit,
    onInsertSubRack: (SubRackTemplate, Int) -> Unit = { _, _ -> },
    onDeleteUserSubRack: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Modules, 1 = Sub-Racks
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

    val allSubRacks = remember(userSubRacks) {
        userSubRacks.map { it to true } + SubRackLibrary.BUILT_IN.map { it to false }
    }
    val filteredSubRacks = remember(query, allSubRacks) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) allSubRacks else allSubRacks.filter { (t, _) ->
            t.name.lowercase().contains(q) || t.description.lowercase().contains(q)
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
                            text = if (selectedTab == 0) {
                                "Add Eurorack Module (${ModuleType.entries.size})"
                            } else {
                                "Insert Pre-Patched Sub-Rack (${allSubRacks.size})"
                            },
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

                // Segmented Modules vs Sub-Racks Toggle
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CategoryChip(
                        label = "Modules (${ModuleType.entries.size})",
                        selected = selectedTab == 0,
                        accent = CowRackColors.Turquoise
                    ) { selectedTab = 0 }
                    CategoryChip(
                        label = "Sub-Racks (${allSubRacks.size})",
                        selected = selectedTab == 1,
                        accent = CowRackColors.Amber
                    ) { selectedTab = 1 }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(if (selectedTab == 0) "Search VCO, Pluck, Wavetable, Maths, Eq..." else "Search Sub-Racks...") },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = CowRackColors.TextSecondary) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (selectedTab == 0) {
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
                            .heightIn(max = 370.dp)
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
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 400.dp)
                    ) {
                        items(filteredSubRacks, key = { (t, _) -> t.id }) { (tmpl, isUser) ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CowRackColors.BgCard)
                                    .border(0.8.dp, if (isUser) CowRackColors.Amber.copy(alpha = 0.5f) else CowRackColors.BorderHairline, RoundedCornerShape(8.dp))
                                    .clickable {
                                        onInsertSubRack(tmpl, targetRow)
                                        onDismiss()
                                    }
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = tmpl.name,
                                        color = CowRackColors.TextPrimary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = if (isUser) "USER" else "BUILT-IN",
                                        color = if (isUser) CowRackColors.Amber else CowRackColors.Turquoise,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(3.dp))
                                            .background((if (isUser) CowRackColors.Amber else CowRackColors.Turquoise).copy(alpha = 0.16f))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                    if (isUser) {
                                        Spacer(Modifier.width(4.dp))
                                        IconButton(onClick = { onDeleteUserSubRack(tmpl.id) }, modifier = Modifier.size(24.dp)) {
                                            Icon(Icons.Default.Delete, "Delete Sub-Rack", tint = CowRackColors.Rose, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }
                                Text(
                                    text = tmpl.description,
                                    color = CowRackColors.TextSecondary,
                                    fontSize = 10.5.sp
                                )
                                Text(
                                    text = "${tmpl.modules.size} modules · ${tmpl.cables.size} internal cables",
                                    color = CowRackColors.Turquoise,
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                if (tmpl.macros.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        for (m in tmpl.macros) {
                                            Text(
                                                text = m.label,
                                                color = CowRackColors.TextSecondary,
                                                fontSize = 8.5.sp,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(CowRackColors.BgPanel)
                                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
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
