package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moviznow.admin.data.model.ReportedLinkRecord
import com.moviznow.admin.ui.components.MovizCard
import com.moviznow.admin.ui.components.MovizConfirmDialog
import com.moviznow.admin.ui.components.MovizEmptyState
import com.moviznow.admin.ui.components.MovizFilterChip
import com.moviznow.admin.ui.components.MovizSearchBar
import com.moviznow.admin.ui.components.MovizSectionHeader
import com.moviznow.admin.ui.components.MovizTextField
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.formatShortDate
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.util.Locale

@Composable
fun ReportedLinksScreen(
    state: AdminUiState,
    onCheckLinkHealth: (url: String) -> Unit,
    onFixReportedLink: (report: ReportedLinkRecord, newUrl: String, newName: String) -> Unit,
    onResolveReport: (report: ReportedLinkRecord, notifyUser: Boolean) -> Unit,
    onDeleteReport: (report: ReportedLinkRecord) -> Unit,
    onOpenErrorScanner: () -> Unit
) {
    var statusFilter by remember { mutableStateOf("pending") }
    var search by remember { mutableStateOf("") }
    var fixingReport by remember { mutableStateOf<ReportedLinkRecord?>(null) }
    var resolvingReport by remember { mutableStateOf<ReportedLinkRecord?>(null) }
    var deletingReport by remember { mutableStateOf<ReportedLinkRecord?>(null) }

    val filtered = remember(state.reportedLinks, statusFilter, search) {
        val q = search.trim().lowercase(Locale.US)
        state.reportedLinks.filter { r ->
            val okStatus = statusFilter == "all" || r.status == statusFilter
            val okSearch = q.isEmpty() ||
                r.contentTitle.lowercase(Locale.US).contains(q) ||
                r.linkName.lowercase(Locale.US).contains(q) ||
                r.userName.lowercase(Locale.US).contains(q) ||
                r.linkUrl.lowercase(Locale.US).contains(q)
            okStatus && okSearch
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            MovizCard(borderColor = MovizColors.Red.copy(alpha = 0.3f)) {
                MovizSectionHeader(
                    title = "User Reported Broken Links",
                    subtitle = "Verify link health, update catalog URLs, and notify reporters",
                    icon = Icons.Default.ReportProblem,
                    accent = MovizColors.Red,
                    trailing = {
                        OutlinedButton(onClick = onOpenErrorScanner) {
                            Text("Scanner", color = MovizColors.Red, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                )
                if (!state.linkCheckOutput.isNullOrBlank()) {
                    Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated) {
                        Text(
                            "Health Result: ${state.linkCheckOutput}",
                            color = MovizColors.Sky,
                            fontSize = 12.sp,
                            modifier = Modifier.fillMaxWidth().padding(8.dp)
                        )
                    }
                }
            }
        }

        item {
            MovizSearchBar(search, { search = it }, placeholder = "Search title, reporter, link name, URL...")
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { MovizFilterChip(statusFilter == "pending", "Pending (${state.pendingReportedLinksCount})", { statusFilter = "pending" }, MovizColors.Amber) }
                item { MovizFilterChip(statusFilter == "resolved", "Resolved", { statusFilter = "resolved" }, MovizColors.Emerald) }
                item { MovizFilterChip(statusFilter == "all", "All (${state.reportedLinks.size})", { statusFilter = "all" }) }
            }
        }

        if (filtered.isEmpty()) {
            item {
                MovizEmptyState(
                    icon = Icons.Default.ReportProblem,
                    title = "No reported links",
                    subtitle = "User broken-link reports will appear here."
                )
            }
        } else {
            items(filtered, key = { "${it.userId}_${it.id}" }) { report ->
                MovizCard(borderColor = statusColor(report.status).copy(alpha = 0.35f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(report.contentTitle.ifBlank { report.contentId }, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        StatusBadge(report.status.uppercase(), statusColor(report.status))
                    }
                    Text("${report.linkName} • Reported by ${report.userName.ifBlank { report.userId }} • ${formatShortDate(report.createdAt)}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                    if (!report.reason.isNullOrBlank()) {
                        Text("Reason: ${report.reason}", color = MovizColors.Amber, fontSize = 11.sp)
                    }
                    Text(report.linkUrl, color = MovizColors.TextMuted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { onCheckLinkHealth(report.linkUrl) },
                            border = BorderStroke(1.dp, MovizColors.Sky.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(9.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Test", color = MovizColors.Sky, fontSize = 11.sp)
                        }
                        if (report.status == "pending") {
                            Button(
                                onClick = { fixingReport = report },
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black),
                                shape = RoundedCornerShape(9.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Fix URL", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { resolvingReport = report },
                                border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(9.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(14.dp))
                                Text("Resolve", color = MovizColors.Emerald, fontSize = 11.sp)
                            }
                        }
                        IconButton(onClick = { deletingReport = report }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red)
                        }
                    }
                }
            }
        }
    }

    fixingReport?.let { rep ->
        var newUrl by remember(rep) { mutableStateOf(rep.linkUrl) }
        var newName by remember(rep) { mutableStateOf(rep.linkName) }

        AlertDialog(
            onDismissRequest = { fixingReport = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Fix Link in Catalog", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(rep.contentTitle, color = MovizColors.Emerald, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    MovizTextField(newName, { newName = it }, "Link Label")
                    MovizTextField(newUrl, { newUrl = it }, "Replacement URL", singleLine = false)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onFixReportedLink(rep, newUrl, newName)
                        fixingReport = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black)
                ) { Text("Update & Resolve", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { OutlinedButton(onClick = { fixingReport = null }) { Text("Cancel") } }
        )
    }

    resolvingReport?.let { rep ->
        var notify by remember(rep) { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { resolvingReport = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Resolve Report?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Mark \"${rep.linkName}\" on ${rep.contentTitle} as resolved?", color = MovizColors.TextSecondary, fontSize = 12.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = notify, onCheckedChange = { notify = it })
                        Text("Send push notification to ${rep.userName.ifBlank { "reporter" }}", color = MovizColors.TextPrimary, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResolveReport(rep, notify)
                        resolvingReport = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black)
                ) { Text("Confirm Resolve", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { OutlinedButton(onClick = { resolvingReport = null }) { Text("Cancel") } }
        )
    }

    deletingReport?.let { rep ->
        MovizConfirmDialog(
            title = "Delete Report?",
            message = "Delete reported link entry for ${rep.contentTitle}?",
            confirmLabel = "Delete",
            onConfirm = { onDeleteReport(rep) },
            onDismiss = { deletingReport = null }
        )
    }
}
