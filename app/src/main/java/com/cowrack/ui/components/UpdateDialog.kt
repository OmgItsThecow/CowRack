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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.cowrack.ui.theme.CowRackColors
import com.cowrack.update.AndroidAppUpdater
import com.cowrack.update.ReleaseUpdateInfo

@Composable
fun UpdateDialog(
    info: ReleaseUpdateInfo,
    downloadProgress: Float?,
    statusMessage: String?,
    autoCheckEnabled: Boolean,
    onToggleAutoCheck: (Boolean) -> Unit,
    onDownloadAndInstall: () -> Unit,
    onOpenReleasesPage: () -> Unit,
    onSkipVersion: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDownloading = downloadProgress != null
    Dialog(onDismissRequest = { if (!isDownloading) onDismiss() }) {
        Surface(
            color = CowRackColors.BgPanel,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, CowRackColors.BorderHairline, RoundedCornerShape(12.dp))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SystemUpdate, null, tint = CowRackColors.Turquoise, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("CowRack Modular Synth Update Ready", color = CowRackColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text("v${AndroidAppUpdater.currentVersion} -> v${info.version}", color = CowRackColors.Turquoise, fontSize = 11.5.sp)
                    }
                    if (!isDownloading) {
                        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, "Close", tint = CowRackColors.TextSecondary)
                        }
                    }
                }

                if (info.notes.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 140.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(CowRackColors.BgCard)
                            .padding(10.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(info.notes, color = CowRackColors.TextSecondary, fontSize = 11.sp)
                    }
                }

                if (isDownloading && downloadProgress != null) {
                    LinearProgressIndicator(
                        progress = { downloadProgress },
                        modifier = Modifier.fillMaxWidth(),
                        color = CowRackColors.Turquoise
                    )
                }

                if (!statusMessage.isNullOrBlank()) {
                    Text(statusMessage, color = CowRackColors.Amber, fontSize = 11.sp)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = autoCheckEnabled,
                        onCheckedChange = onToggleAutoCheck,
                        colors = CheckboxDefaults.colors(checkedColor = CowRackColors.Turquoise)
                    )
                    Text("Auto-check updates on launch", color = CowRackColors.TextSecondary, fontSize = 11.5.sp)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(CowRackColors.Turquoise)
                            .clickable(enabled = !isDownloading) {
                                if (info.downloadUrl != null) onDownloadAndInstall() else onOpenReleasesPage()
                            }
                            .padding(vertical = 10.dp)
                    ) {
                        Text("Download & Install", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(CowRackColors.BgCard)
                            .clickable(enabled = !isDownloading) { onSkipVersion() }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text("Skip", color = CowRackColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
