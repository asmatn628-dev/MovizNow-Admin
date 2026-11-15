package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Scanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
    onFixReportedLink: (ReportedLinkRecord, String, String, String?, String?) -> Unit,
    onDeleteReport: (ReportedLinkRecord) -> Unit,
    onCheckLinkHealth: (String) -> Unit,
    onOpenErrorLinksScanner: () -> Unit,
    onNotifyReportedUser: (ReportedLinkRecord) -> Unit = {},
    onExtractAndCheckUrl: (String, (String, String?, String?, String) -> Unit) -> Unit = { u, cb -> cb(u, null, null, "") }
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    // Requests filters & sort
    var reqSearch by remember { mutableStateOf("") }
    var reqStatusFilter by remember { mutableStateOf("pending") }
    var reqTypeFilter by remember { mutableStateOf("all") }
    var reqSortBy by remember { mutableStateOf("count") } // count | date
    var reqSortAsc by remember { mutableStateOf(false) }

    // Reports filters
    var reportStatusFilter by remember { mutableStateOf("pending") }
    var reportSearch by remember { mutableStateOf("") }
    var testUrl by remember { mutableStateOf("") }

    var editingRequest by remember { mutableStateOf<Pair<MovieRequestRecord, String>?>(null) } // req + initial targetStatus
    var deletingRequest by remember { mutableStateOf<MovieRequestRecord?>(null) }
    var fixingReport by remember { mutableStateOf<ReportedLinkRecord?>(null) }
    var deletingReport by remember { mutableStateOf<ReportedLinkRecord?>(null) }

    val totalReqs = state.movieRequests.size
    val pendingReqs = state.movieRequests.count { it.status == "pending" }
    val addedReqs = state.movieRequests.count { it.status == "added" }

    val filteredRequests = remember(state.movieRequests, reqSearch, reqStatusFilter, reqTypeFilter, reqSortBy, reqSortAsc) {
        val q = reqSearch.trim().lowercase()
        val list = state.movieRequests.filter { r ->
            val matchStatus = reqStatusFilter == "all" || r.status == reqStatusFilter
            val matchType = reqTypeFilter == "all" || r.type == reqTypeFilter
            val matchQ = q.isEmpty() ||
                r.title.lowercase().contains(q) ||
                r.userName.lowercase().contains(q) ||
                r.userEmail.lowercase().contains(q) ||
                r.adminComment.orEmpty().lowercase().contains(q)
            matchStatus && matchType && matchQ
        }
        val sorted = when (reqSortBy) {
            "date" -> list.sortedBy { it.createdAt }
            else -> list.sortedBy { it.requestCount }
        }
        if (reqSortAsc) sorted else sorted.reversed()
    }

    val filteredReports = remember(state.reportedLinks, reportStatusFilter, reportSearch) {
        val q = reportSearch.trim().lowercase()
        state.reportedLinks.filter { rep ->
            val matchStatus = reportStatusFilter == "all" || rep.status == reportStatusFilter
            val matchQ = q.isEmpty() ||
                rep.contentTitle.lowercase().contains(q) ||
                rep.linkName.lowercase().contains(q) ||
                rep.linkUrl.lowercase().contains(q) ||
                rep.userName.lowercase().contains(q) ||
                rep.reason.orEmpty().lowercase().contains(q)
            matchStatus && matchQ
        }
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
            // Summary Stats Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RequestStatPill("Total", "$totalReqs", MovizColors.Sky, Modifier.weight(1f))
                RequestStatPill("Pending", "$pendingReqs", MovizColors.Amber, Modifier.weight(1f))
                RequestStatPill("Added", "$addedReqs", MovizColors.Emerald, Modifier.weight(1f))
            }

            OutlinedTextField(
                value = reqSearch,
                onValueChange = { reqSearch = it },
                placeholder = { Text("Search title, user, email, comment...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (reqSearch.isNotEmpty()) {
                        IconButton(onClick = { reqSearch = "" }) {
                            Icon(Icons.Default.Close, contentDescription = null)
                        }
                    }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MovizColors.Emerald,
                    unfocusedBorderColor = MovizColors.Border,
                    focusedContainerColor = MovizColors.BgSurface,
                    unfocusedContainerColor = MovizColors.BgSurface,
                    focusedTextColor = MovizColors.TextPrimary,
                    unfocusedTextColor = MovizColors.TextPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp)
            )

            // Status filter row
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("pending" to "Pending", "added" to "Added", "rejected" to "Rejected", "all" to "All")
                    .forEach { (k, lbl) ->
                        FilterChip(selected = reqStatusFilter == k, onClick = { reqStatusFilter = k }, label = { Text(lbl, fontSize = 12.sp) })
                    }
            }

            // Type + Sort row
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("all" to "All Types", "movie" to "Movies", "series" to "Series")
                    .forEach { (k, lbl) ->
                        FilterChip(selected = reqTypeFilter == k, onClick = { reqTypeFilter = k }, label = { Text(lbl, fontSize = 11.sp) })
                    }
                Spacer(modifier = Modifier.width(4.dp))
                FilterChip(
                    selected = reqSortBy == "count",
                    onClick = { reqSortBy = "count" },
                    label = { Text("Sort: Count", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = reqSortBy == "date",
                    onClick = { reqSortBy = "date" },
                    label = { Text("Sort: Date", fontSize = 11.sp) }
                )
                OutlinedButton(
                    onClick = { reqSortAsc = !reqSortAsc },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        if (reqSortAsc) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(if (reqSortAsc) " Asc" else " Desc", fontSize = 11.sp)
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filteredRequests.isEmpty()) {
                    item {
                        Text(
                            text = "No requests matching current filters.",
                            color = MovizColors.TextSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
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
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(req.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text(
                                        text = "${req.type.uppercase()}${req.year?.let { " ($it)" } ?: ""} • ${req.requestCount} Request(s)",
                                        color = MovizColors.Emerald,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    val requesterLine = listOfNotNull(
                                        req.userName.takeIf { it.isNotBlank() },
                                        req.userEmail.takeIf { it.isNotBlank() && !it.endsWith("@moviznow.com") },
                                        req.createdAt.takeIf { it.isNotBlank() }?.take(10)
                                    ).joinToString(" • ")
                                    if (requesterLine.isNotBlank()) {
                                        Text("By $requesterLine", color = MovizColors.TextMuted, fontSize = 11.sp)
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    StatusBadge(text = req.status.uppercase(), color = statusColor(req.status))
                                    IconButton(onClick = { deletingRequest = req }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Request", tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            if (!req.adminComment.isNullOrBlank()) {
                                Text("Admin Note: ${req.adminComment}", color = MovizColors.Sky, fontSize = 12.sp)
                            }
                            if (!req.linkedContentId.isNullOrBlank()) {
                                val linked = state.contentList.find { it.id == req.linkedContentId }
                                if (linked != null) {
                                    Text("Linked Catalog: ${linked.title}", color = MovizColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }

                            // Allow updating status & admin note on ANY request
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (req.status != "added") {
                                    Button(
                                        onClick = { editingRequest = req to "added" },
                                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Text(" Mark Added", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }
                                }
                                if (req.status != "rejected") {
                                    OutlinedButton(
                                        onClick = { editingRequest = req to "rejected" },
                                        border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f)),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(14.dp))
                                        Text(" Reject", color = MovizColors.Red, fontSize = 11.sp)
                                    }
                                }
                                if (req.status != "pending") {
                                    OutlinedButton(
                                        onClick = { onUpdateRequestStatus(req, "pending", req.adminComment, req.linkedContentId) },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text("Re-open Pending", fontSize = 11.sp)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { editingRequest = req to req.status },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Text(" Edit Note / Link", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            OutlinedTextField(
                value = reportSearch,
                onValueChange = { reportSearch = it },
                placeholder = { Text("Search reported content, link, user...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MovizColors.Emerald,
                    unfocusedBorderColor = MovizColors.Border,
                    focusedContainerColor = MovizColors.BgSurface,
                    unfocusedContainerColor = MovizColors.BgSurface,
                    focusedTextColor = MovizColors.TextPrimary,
                    unfocusedTextColor = MovizColors.TextPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )

            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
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
                                IconButton(onClick = { deletingReport = rep }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                                }
                            }
                            Text(
                                "Link: ${rep.linkName} • Reported by ${rep.userName.ifBlank { rep.userId }} • ${rep.createdAt.take(10)}",
                                color = MovizColors.TextSecondary,
                                fontSize = 12.sp
                            )
                            if (!rep.reason.isNullOrBlank()) {
                                Text("Reason: ${rep.reason}", color = MovizColors.Amber, fontSize = 11.sp)
                            }
                            Text(rep.linkUrl, color = MovizColors.TextMuted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(onClick = { onCheckLinkHealth(rep.linkUrl) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                    Text("Check", fontSize = 11.sp)
                                }
                                OutlinedButton(onClick = { fixingReport = rep }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                    Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Text(" Fix Link", fontSize = 11.sp)
                                }
                                OutlinedButton(
                                    onClick = { onNotifyReportedUser(rep) },
                                    border = BorderStroke(1.dp, MovizColors.Sky.copy(alpha = 0.5f)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(13.dp))
                                    Text(" Notify User", color = MovizColors.Sky, fontSize = 11.sp)
                                }
                                if (rep.status == "pending") {
                                    Button(
                                        onClick = { onResolveReport(rep) },
                                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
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

    editingRequest?.let { (req, targetStatus) ->
        var statusChoice by remember(req.id, targetStatus) { mutableStateOf(targetStatus) }
        var comment by remember(req.id) {
            mutableStateOf(
                req.adminComment ?: when (targetStatus) {
                    "added" -> "Added to catalog!"
                    "rejected" -> "Currently unavailable"
                    else -> ""
                }
            )
        }
        var searchContent by remember(req.id) { mutableStateOf(req.title) }
        var selectedCid by remember(req.id) { mutableStateOf(req.linkedContentId) }

        val candidates = remember(state.contentList, searchContent) {
            val q = searchContent.trim().lowercase()
            state.contentList.filter { q.isEmpty() || it.title.lowercase().contains(q) }.take(15)
        }

        AlertDialog(
            onDismissRequest = { editingRequest = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Manage Request • ${req.title}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("pending", "added", "rejected").forEach { st ->
                            FilterChip(
                                selected = statusChoice == st,
                                onClick = { statusChoice = st },
                                label = { Text(st.uppercase(), fontSize = 10.sp) }
                            )
                        }
                    }
                    OutlinedTextField(value = comment, onValueChange = { comment = it }, label = { Text("Admin Comment") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = searchContent, onValueChange = { searchContent = it }, label = { Text("Link to Catalog Title (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    LazyColumn(modifier = Modifier.height(140.dp)) {
                        items(candidates, key = { it.id }) { c ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedCid = if (selectedCid == c.id) null else c.id }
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
                        onUpdateRequestStatus(req, statusChoice, comment.ifBlank { null }, selectedCid)
                        editingRequest = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Save Request", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editingRequest = null }) { Text("Cancel") } }
        )
    }

    deletingRequest?.let { req ->
        AlertDialog(
            onDismissRequest = { deletingRequest = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Delete Request", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Delete request '${req.title}' across ${req.requestedBy.size} user record(s)?", color = MovizColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMovieRequest(req)
                        deletingRequest = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { deletingRequest = null }) { Text("Cancel") } }
        )
    }

    fixingReport?.let { rep ->
        var newUrl by remember(rep.id) { mutableStateOf(rep.linkUrl) }
        var newName by remember(rep.id) { mutableStateOf(rep.linkName) }
        var newSize by remember(rep.id) { mutableStateOf("") }
        var newUnit by remember(rep.id) { mutableStateOf("GB") }
        var isChecking by remember(rep.id) { mutableStateOf(false) }
        var checkStatusNote by remember(rep.id) { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { fixingReport = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Fix Link in Catalog", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(rep.contentTitle, color = MovizColors.Emerald, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("Link Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newUrl, onValueChange = { newUrl = it }, label = { Text("New Working URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (newUrl.contains("/api/file/")) {
                            OutlinedButton(onClick = { newUrl = newUrl.replace("/api/file/", "/u/") }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                                Text("Convert -> /u/", fontSize = 10.sp)
                            }
                        }
                        if (newUrl.contains("/api/list/")) {
                            OutlinedButton(onClick = { newUrl = newUrl.replace("/api/list/", "/l/") }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                                Text("Convert -> /l/", fontSize = 10.sp)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                isChecking = true
                                onExtractAndCheckUrl(newUrl) { resolvedUrl, extractedSize, extractedUnit, note ->
                                    isChecking = false
                                    if (resolvedUrl.isNotBlank()) newUrl = resolvedUrl
                                    if (!extractedSize.isNullOrBlank()) newSize = extractedSize
                                    if (!extractedUnit.isNullOrBlank()) newUnit = extractedUnit
                                    if (note.isNotBlank()) checkStatusNote = note
                                }
                            },
                            enabled = !isChecking && newUrl.isNotBlank(),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            if (isChecking) CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
                            else Text("Check & Extract", fontSize = 10.sp)
                        }
                    }
                    checkStatusNote?.let { note ->
                        Text(note, color = MovizColors.Sky, fontSize = 11.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = newSize, onValueChange = { newSize = it }, label = { Text("Size (Optional)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = newUnit, onValueChange = { newUnit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(0.7f))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onFixReportedLink(rep, newUrl, newName, newSize.ifBlank { null }, newUnit.ifBlank { null })
                        fixingReport = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Save & Resolve", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { fixingReport = null }) { Text("Cancel") } }
        )
    }

    deletingReport?.let { rep ->
        AlertDialog(
            onDismissRequest = { deletingReport = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Delete Reported Link", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Delete report for '${rep.contentTitle}' (${rep.linkName})?", color = MovizColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteReport(rep)
                        deletingReport = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { deletingReport = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun RequestStatPill(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MovizColors.BgSurface,
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, color = MovizColors.TextSecondary, fontSize = 10.sp)
            Text(value, color = color, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}
