package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Scanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.moviznow.admin.data.model.MovieRequestRecord
import com.moviznow.admin.data.model.ReportedLinkRecord
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminUiState

@Composable
fun RequestsAndReportsScreen(
    state: AdminUiState,
    onUpdateRequestStatus: (MovieRequestRecord, String, String?, String?) -> Unit,
    onDeleteMovieRequest: (MovieRequestRecord) -> Unit,
    onResolveReport: (ReportedLinkRecord) -> Unit,
    onFixReportedLink: (ReportedLinkRecord, String, String) -> Unit,
    onDeleteReport: (ReportedLinkRecord) -> Unit,
    onCheckLinkHealth: (String) -> Unit,
    onOpenErrorLinksScanner: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var reqStatusFilter by remember { mutableStateOf("pending") }
    var reportStatusFilter by remember { mutableStateOf("pending") }
    var testUrl by remember { mutableStateOf("") }

    var fulfillingRequest by remember { mutableStateOf<MovieRequestRecord?>(null) }
    var rejectingRequest by remember { mutableStateOf<MovieRequestRecord?>(null) }
    var fixingReport by remember { mutableStateOf<ReportedLinkRecord?>(null) }

    val filteredRequests = remember(state.movieRequests, reqStatusFilter) {
        state.movieRequests.filter { reqStatusFilter == "all" || it.status == reqStatusFilter }
    }
    val filteredReports = remember(state.reportedLinks, reportStatusFilter) {
        state.reportedLinks.filter { reportStatusFilter == "all" || it.status == reportStatusFilter }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MovizColors.BgSurface,
            contentColor = MovizColors.Emerald,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = MovizColors.Emerald
                )
            }
        ) {
            listOf(
                "Requests (${state.pendingRequestsCount})",
                "Reported Links (${state.pendingReportedLinksCount})"
            ).forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = {
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Normal,
                            color = if (selectedTab == idx) MovizColors.Emerald else MovizColors.TextSecondary
                        )
                    }
                )
            }
        }

        if (selectedTab == 0) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("pending" to "Pending", "added" to "Added", "rejected" to "Rejected", "all" to "All")
                    .forEach { (k, lbl) ->
                        FilterChip(selected = reqStatusFilter == k, onClick = { reqStatusFilter = k }, label = { Text(lbl, fontSize = 12.sp) })
                    }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredRequests, key = { it.id }) { req ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MovizColors.BgSurface,
                        border = BorderStroke(1.dp, MovizColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(req.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text(
                                        text = "${req.type.uppercase()}${req.year?.let { " ($it)" } ?: ""} • Requested ${req.requestCount} time(s)",
                                        color = MovizColors.TextSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                                StatusBadge(text = req.status.uppercase(), color = statusColor(req.status))
                                IconButton(onClick = { onDeleteMovieRequest(req) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Request", tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                                }
                            }

                            if (!req.adminComment.isNullOrBlank()) {
                                Text("Note: ${req.adminComment}", color = MovizColors.Sky, fontSize = 12.sp)
                            }
                            if (!req.linkedContentId.isNullOrBlank()) {
                                val linked = state.contentList.find { it.id == req.linkedContentId }
                                if (linked != null) {
                                    Text("Linked to: ${linked.title}", color = MovizColors.Emerald, fontSize = 11.sp)
                                }
                            }

                            if (req.status == "pending") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { fulfillingRequest = req },
                                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Text(" Mark Added", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { rejectingRequest = req },
                                        border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f)),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(15.dp))
                                        Text(" Reject", color = MovizColors.Red, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("pending" to "Pending", "resolved" to "Resolved", "all" to "All")
                    .forEach { (k, lbl) ->
                        FilterChip(selected = reportStatusFilter == k, onClick = { reportStatusFilter = k }, label = { Text(lbl, fontSize = 12.sp) })
                    }
                OutlinedButton(onClick = onOpenErrorLinksScanner, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Icon(Icons.Default.Scanner, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Emerald)
                    Text(" Deep Catalog Scan", fontSize = 11.sp, color = MovizColors.Emerald)
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MovizColors.BgSurface,
                        border = BorderStroke(1.dp, MovizColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Link Health Checker", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = testUrl,
                                    onValueChange = { testUrl = it },
                                    placeholder = { Text("Paste download URL to verify...") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(onClick = { onCheckLinkHealth(testUrl) }) {
                                    Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }
                            if (!state.linkCheckOutput.isNullOrBlank()) {
                                Text(state.linkCheckOutput, color = MovizColors.Emerald, fontSize = 12.sp)
                            }
                        }
                    }
                }

                items(filteredReports, key = { "${it.userId}_${it.id}" }) { rep ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MovizColors.BgSurface,
                        border = BorderStroke(1.dp, MovizColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(rep.contentTitle, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                StatusBadge(text = rep.status.uppercase(), color = statusColor(rep.status))
                                IconButton(onClick = { onDeleteReport(rep) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                                }
                            }
                            Text("Link: ${rep.linkName} • By ${rep.userName}", color = MovizColors.TextSecondary, fontSize = 12.sp)
                            if (!rep.reason.isNullOrBlank()) {
                                Text("Reason: ${rep.reason}", color = MovizColors.Amber, fontSize = 11.sp)
                            }
                            Text(rep.linkUrl, color = MovizColors.TextMuted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onCheckLinkHealth(rep.linkUrl) }) {
                                    Text("Check", fontSize = 11.sp)
                                }
                                OutlinedButton(onClick = { fixingReport = rep }) {
                                    Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Text(" Fix Link", fontSize = 11.sp)
                                }
                                if (rep.status == "pending") {
                                    Button(
                                        onClick = { onResolveReport(rep) },
                                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                                    ) {
                                        Text("Resolve", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fulfillingRequest?.let { req ->
        var comment by remember(req.id) { mutableStateOf("Added to catalog!") }
        var searchContent by remember(req.id) { mutableStateOf(req.title) }
        var selectedCid by remember(req.id) { mutableStateOf<String?>(null) }

        val candidates = remember(state.contentList, searchContent) {
            val q = searchContent.trim().lowercase()
            state.contentList.filter { q.isEmpty() || it.title.lowercase().contains(q) }.take(15)
        }

        AlertDialog(
            onDismissRequest = { fulfillingRequest = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Mark Added • ${req.title}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = comment, onValueChange = { comment = it }, label = { Text("Admin Comment") }, singleLine = true)
                    OutlinedTextField(value = searchContent, onValueChange = { searchContent = it }, label = { Text("Link to Catalog Title") }, singleLine = true)
                    LazyColumn(modifier = Modifier.height(160.dp)) {
                        items(candidates, key = { it.id }) { c ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedCid = c.id }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${c.title} (${c.year})", color = if (selectedCid == c.id) MovizColors.Emerald else MovizColors.TextPrimary, fontSize = 12.sp)
                                if (selectedCid == c.id) {
                                    Text("Selected", color = MovizColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateRequestStatus(req, "added", comment.ifBlank { null }, selectedCid)
                        fulfillingRequest = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Mark Added", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { fulfillingRequest = null }) { Text("Cancel") } }
        )
    }

    rejectingRequest?.let { req ->
        var reason by remember(req.id) { mutableStateOf("Currently unavailable in good quality") }
        AlertDialog(
            onDismissRequest = { rejectingRequest = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Reject Request • ${req.title}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Rejection Reason / Admin Note") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateRequestStatus(req, "rejected", reason.trim().ifBlank { null }, null)
                        rejectingRequest = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Confirm Reject") }
            },
            dismissButton = { TextButton(onClick = { rejectingRequest = null }) { Text("Cancel") } }
        )
    }

    fixingReport?.let { rep ->
        var newUrl by remember(rep.id) { mutableStateOf(rep.linkUrl) }
        var newName by remember(rep.id) { mutableStateOf(rep.linkName) }

        AlertDialog(
            onDismissRequest = { fixingReport = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Fix Link in Catalog", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(rep.contentTitle, color = MovizColors.Emerald, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("Link Label") }, singleLine = true)
                    OutlinedTextField(value = newUrl, onValueChange = { newUrl = it }, label = { Text("New Working URL") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onFixReportedLink(rep, newUrl, newName)
                        fixingReport = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Save & Resolve", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { fixingReport = null }) { Text("Cancel") } }
        )
    }
}
