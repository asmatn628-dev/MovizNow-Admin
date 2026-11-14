package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moviznow.admin.data.model.SyncDocDiff
import com.moviznow.admin.ui.components.MovizCard
import com.moviznow.admin.ui.components.MovizConfirmDialog
import com.moviznow.admin.ui.components.MovizEmptyState
import com.moviznow.admin.ui.components.MovizFilterChip
import com.moviznow.admin.ui.components.MovizSectionHeader
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.viewmodel.AdminUiState

@Composable
fun ContentSyncScreen(
    state: AdminUiState,
    onCheckSyncStatus: (targetIndex: Int) -> Unit,
    onCompareDatabases: (targetIndex: Int, onlyPublished: Boolean, syncAllData: Boolean) -> Unit,
    onPushSync: (mode: String, targetIndex: Int, onlyPublished: Boolean, syncAllData: Boolean, specificIds: Map<String, List<String>>?) -> Unit,
    onPullSync: (mode: String, targetIndex: Int, onlyPublished: Boolean, syncAllData: Boolean, specificIds: Map<String, List<String>>?) -> Unit,
    onClearLogs: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val targets = state.appSettings.serviceAccounts.targets
    var selectedTargetIdx by remember { mutableIntStateOf(0) }
    var onlyPublished by remember { mutableStateOf(false) }
    var syncAllData by remember { mutableStateOf(false) }

    var expandedCollections by remember { mutableStateOf(setOf<String>()) }
    var selectedDocIdsByCol by remember { mutableStateOf(mapOf<String, Set<String>>()) }
    var inspectingDiff by remember { mutableStateOf<SyncDocDiff?>(null) }
    var confirmAction by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    val totalSelectedSpecific = selectedDocIdsByCol.values.sumOf { it.size }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            MovizCard(borderColor = MovizColors.Cyan.copy(alpha = 0.35f)) {
                MovizSectionHeader(
                    title = "Cross-Database Content Sync",
                    subtitle = "Compare, push, or pull chunks between Source and Target Firestore",
                    icon = Icons.Default.Sync,
                    accent = MovizColors.Cyan,
                    trailing = {
                        IconButton(onClick = { onCheckSyncStatus(selectedTargetIdx) }, enabled = !state.isRunningSync) {
                            if (state.isRunningSync) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MovizColors.Cyan)
                            else Icon(Icons.Default.Refresh, contentDescription = "Check Status", tint = MovizColors.Cyan)
                        }
                    }
                )

                if (targets.isEmpty()) {
                    Text("No target service accounts configured yet. Add targets in App Settings > Service Accounts.", color = MovizColors.Amber, fontSize = 12.sp)
                } else {
                    Text("Target Database:", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(targets) { idx, t ->
                            MovizFilterChip(
                                selected = selectedTargetIdx == idx,
                                label = "${t.title.ifBlank { "Target ${idx + 1}" }} (${t.databaseId})",
                                onClick = { selectedTargetIdx = idx },
                                accent = MovizColors.Cyan
                            )
                        }
                    }
                }

                state.syncStatus?.let { st ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusBadge(if (st.sourceConnected) "Source OK" else "Source Err", if (st.sourceConnected) MovizColors.Emerald else MovizColors.Red)
                        StatusBadge(if (st.targetConnected) "Target OK" else "Target Err", if (st.targetConnected) MovizColors.Emerald else MovizColors.Red)
                    }
                    if (st.message.isNotBlank()) {
                        Text(st.message, color = MovizColors.TextSecondary, fontSize = 11.sp)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Only Published Content", color = MovizColors.TextPrimary, fontSize = 12.sp)
                    Switch(checked = onlyPublished, onCheckedChange = { onlyPublished = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Sync All Collections (Users, Orders, Settings)", color = MovizColors.TextPrimary, fontSize = 12.sp)
                    Switch(checked = syncAllData, onCheckedChange = { syncAllData = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Amber))
                }

                Button(
                    onClick = { onCompareDatabases(selectedTargetIdx, onlyPublished, syncAllData) },
                    enabled = !state.isRunningSync && targets.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Cyan, contentColor = Color.Black),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Compare Source vs Target", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (targets.isNotEmpty()) {
            item {
                MovizCard {
                    Text("Bulk Push / Pull Operations", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { confirmAction = "Push Missing Docs?" to { onPushSync("missing", selectedTargetIdx, onlyPublished, syncAllData, null) } },
                            enabled = !state.isRunningSync,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Push Missing", fontSize = 11.sp, color = MovizColors.Emerald)
                        }
                        OutlinedButton(
                            onClick = { confirmAction = "Push Changed & Missing?" to { onPushSync("changed", selectedTargetIdx, onlyPublished, syncAllData, null) } },
                            enabled = !state.isRunningSync,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Push Changed", fontSize = 11.sp, color = MovizColors.Amber)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { confirmAction = "Full Replace Target?" to { onPushSync("full", selectedTargetIdx, onlyPublished, syncAllData, null) } },
                            enabled = !state.isRunningSync,
                            border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Full Push (Overwrite)", fontSize = 11.sp, color = MovizColors.Red)
                        }
                        OutlinedButton(
                            onClick = { confirmAction = "Pull Changed & Missing from Target?" to { onPullSync("changed", selectedTargetIdx, onlyPublished, syncAllData, null) } },
                            enabled = !state.isRunningSync,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Pull Changed", fontSize = 11.sp, color = MovizColors.Sky)
                        }
                    }
                }
            }
        }

        if (totalSelectedSpecific > 0) {
            item {
                MovizCard(borderColor = MovizColors.Emerald.copy(alpha = 0.55f)) {
                    Text("$totalSelectedSpecific specific document(s) checked", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val mapList = selectedDocIdsByCol.mapValues { it.value.toList() }.filterValues { it.isNotEmpty() }
                        Button(
                            onClick = { onPushSync("changed", selectedTargetIdx, onlyPublished, syncAllData, mapList) },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black),
                            modifier = Modifier.weight(1f)
                        ) { Text("Push Selected", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        Button(
                            onClick = { onPullSync("changed", selectedTargetIdx, onlyPublished, syncAllData, mapList) },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color.Black),
                            modifier = Modifier.weight(1f)
                        ) { Text("Pull Selected", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }

        if (state.syncDiffs.isNotEmpty()) {
            item {
                Text("Comparison Diffs (${state.syncDiffs.size} Collections)", color = MovizColors.TextSecondary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            items(state.syncDiffs, key = { it.collection }) { diffCol ->
                val isExp = expandedCollections.contains(diffCol.collection)
                val checkedIds = selectedDocIdsByCol[diffCol.collection].orEmpty()

                MovizCard {
                    Surface(
                        onClick = {
                            expandedCollections = if (isExp) expandedCollections - diffCol.collection else expandedCollections + diffCol.collection
                        },
                        color = Color.Transparent
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(diffCol.collection, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (diffCol.missingInTarget > 0) StatusBadge("+${diffCol.missingInTarget} new", MovizColors.Emerald)
                                    if (diffCol.different > 0) StatusBadge("${diffCol.different} diff", MovizColors.Amber)
                                    if (diffCol.missingInSource > 0) StatusBadge("${diffCol.missingInSource} only target", MovizColors.Sky)
                                }
                            }
                            Icon(if (isExp) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = MovizColors.TextSecondary)
                        }
                    }

                    if (isExp && diffCol.items.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            diffCol.items.take(60).forEach { doc ->
                                val isChecked = checkedIds.contains(doc.id)
                                Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = { c ->
                                                val nextSet = if (c) checkedIds + doc.id else checkedIds - doc.id
                                                selectedDocIdsByCol = selectedDocIdsByCol + (diffCol.collection to nextSet)
                                            }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(doc.title.ifBlank { doc.id }, color = MovizColors.TextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${doc.id} • ${doc.type}", color = MovizColors.TextMuted, fontSize = 10.sp)
                                        }
                                        if (doc.sourceJson.isNotBlank() || doc.targetJson.isNotBlank()) {
                                            IconButton(onClick = { inspectingDiff = doc }) {
                                                Icon(Icons.Default.Info, contentDescription = "Inspect JSON", tint = MovizColors.Sky, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (state.syncLogs.isEmpty()) {
            item {
                MovizEmptyState(
                    icon = Icons.Default.Sync,
                    title = "Ready to compare databases",
                    subtitle = "Select a target database and tap Compare Source vs Target."
                )
            }
        }

        if (state.syncLogs.isNotEmpty()) {
            item {
                MovizCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Sync Console Logs", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Row {
                            IconButton(onClick = { clipboard.setText(AnnotatedString(state.syncLogs.joinToString("\n"))) }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy Logs", tint = MovizColors.Sky, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = onClearLogs) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = "Clear Logs", tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgPrimary) {
                        Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            state.syncLogs.take(40).forEach { line ->
                                Text(line, color = MovizColors.Emerald, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }
        }
    }

    inspectingDiff?.let { doc ->
        AlertDialog(
            onDismissRequest = { inspectingDiff = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("JSON Diff: ${doc.title.ifBlank { doc.id }}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            text = {
                LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Text("Source DB:", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgPrimary) {
                            Text(doc.sourceJson.ifBlank { "<missing>" }, color = MovizColors.TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.fillMaxWidth().padding(8.dp))
                        }
                    }
                    item {
                        Text("Target DB:", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgPrimary) {
                            Text(doc.targetJson.ifBlank { "<missing>" }, color = MovizColors.TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.fillMaxWidth().padding(8.dp))
                        }
                    }
                }
            },
            confirmButton = { OutlinedButton(onClick = { inspectingDiff = null }) { Text("Close") } }
        )
    }

    confirmAction?.let { (title, action) ->
        MovizConfirmDialog(
            title = title,
            message = "Execute this cross-database sync operation against Target #${selectedTargetIdx + 1}?",
            confirmLabel = "Proceed",
            confirmColor = MovizColors.Cyan,
            onConfirm = action,
            onDismiss = { confirmAction = null }
        )
    }
}
