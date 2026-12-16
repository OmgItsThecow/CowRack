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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.cowrack.data.FactoryPatches
import com.cowrack.model.RackPatch
import com.cowrack.ui.theme.CowRackColors

@Composable
fun PatchLibraryDialog(
    activePatch: RackPatch,
    userPatches: List<RackPatch>,
    onLoadPatch: (RackPatch) -> Unit,
    onSavePatchAs: (String, String) -> Unit,
    onDeleteUserPatch: (String) -> Unit,
    onImportPatchFile: () -> Unit,
    onExportPatchFile: () -> Unit,
    onDismiss: () -> Unit
) {
    var saveName by remember(activePatch.name) { mutableStateOf("${activePatch.name} Mod") }
    var saveDesc by remember { mutableStateOf("") }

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
                    Text(
                        text = "Rack Patches & Library",
                        color = CowRackColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Close, "Close", tint = CowRackColors.TextSecondary)
                    }
                }

                // Save Current Rack As + Import/Export .cowrack
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = saveName,
                        onValueChange = { saveName = it },
                        label = { Text("Patch Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(CowRackColors.Turquoise)
                            .clickable { onSavePatchAs(saveName, saveDesc) }
                            .padding(horizontal = 12.dp, vertical = 14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Save, null, tint = Color.Black, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("SAVE", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(CowRackColors.BgCard)
                            .border(1.dp, CowRackColors.BorderHairline, RoundedCornerShape(6.dp))
                            .clickable { onImportPatchFile(); onDismiss() }
                            .padding(vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.FileUpload, null, tint = CowRackColors.Amber, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Import .cowrack", color = CowRackColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(CowRackColors.BgCard)
                            .border(1.dp, CowRackColors.BorderHairline, RoundedCornerShape(6.dp))
                            .clickable { onExportPatchFile() }
                            .padding(vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.FileDownload, null, tint = CowRackColors.Turquoise, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export .cowrack", color = CowRackColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }

                HorizontalDivider(color = CowRackColors.BorderHairline)

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp)
                ) {
                    if (userPatches.isNotEmpty()) {
                        item {
                            Text("SAVED USER PATCHES", color = CowRackColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        items(userPatches, key = { it.id }) { patch ->
                            PatchRowItem(
                                patch = patch,
                                isActive = patch.id == activePatch.id,
                                isUser = true,
                                onLoad = { onLoadPatch(patch); onDismiss() },
                                onDelete = { onDeleteUserPatch(patch.id) }
                            )
                        }
                    }

                    item {
                        Text("FACTORY RACKS (FREE TO SAVE & REMIX)", color = CowRackColors.Turquoise, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    items(FactoryPatches.ALL, key = { it.id }) { patch ->
                        PatchRowItem(
                            patch = patch,
                            isActive = patch.id == activePatch.id,
                            isUser = false,
                            onLoad = { onLoadPatch(patch); onDismiss() },
                            onDelete = {}
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PatchRowItem(
    patch: RackPatch,
    isActive: Boolean,
    isUser: Boolean,
    onLoad: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isActive) CowRackColors.Turquoise.copy(alpha = 0.14f) else CowRackColors.BgCard)
            .border(1.dp, if (isActive) CowRackColors.Turquoise else CowRackColors.BorderHairline, RoundedCornerShape(8.dp))
            .clickable { onLoad() }
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = patch.name,
                color = CowRackColors.TextPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${patch.modules.size} modules · ${patch.cables.size} cables — ${patch.description}",
                color = CowRackColors.TextSecondary,
                fontSize = 10.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (isUser) {
            IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Delete, "Delete", tint = CowRackColors.Rose, modifier = Modifier.size(16.dp))
            }
        }
    }
}
