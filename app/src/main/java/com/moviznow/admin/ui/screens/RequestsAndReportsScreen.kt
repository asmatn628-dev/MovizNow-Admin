package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Scanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.DomainSettings
import com.moviznow.admin.data.model.LinkCheckResult
import com.moviznow.admin.data.model.MovieRequestRecord
import com.moviznow.admin.data.model.ReportedLinkRecord
import com.moviznow.admin.ui.components.LinkCheckerModalDialog
import com.moviznow.admin.ui.components.LoadingButton
import com.moviznow.admin.ui.components.LoadingIconButton
import com.moviznow.admin.ui.components.LoadingOutlinedButton
import com.moviznow.admin.ui.components.SelectableAlertDialog
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminUiState

@Composable
fun RequestsAndReportsScreen(
    state: AdminUiState,
    onUpdateRequestStatus: (MovieRequestRecord, String, String?, String?) -> Unit,
    onSaveRequestComment: (MovieRequestRecord, String) -> Unit,
    onDeleteMovieRequest: (MovieRequestRecord) -> Unit,
    onResolveReport: (ReportedLinkRecord) -> Unit,
    onFixReportedLink: (ReportedLinkRecord, String, String, String, String) -> Unit,
    onNotifyReportUser: (ReportedLinkRecord) -> Unit,
    onDeleteReport: (ReportedLinkRecord) -> Unit,
    onCheckLinkHealth: (String) -> Unit,
    onDetectLinkMeta: (String, (LinkCheckResult) -> Unit) -> Unit,
    onInspectLinks: (String, ContentItem?) -> Unit,
    onRunWaterfall: (String) -> Unit,
    onStopLinkChecker: () -> Unit,
    onLoadCatalogPosts: (String, String, Int) -> Unit,
    onCancelCatalogLoad: () -> Unit = {},
    onFetchMDriveSubEpisodes: (String) -> Unit,
    onOpenBatchReview: () -> Unit,
    onSaveDomainSettings: (DomainSettings, () -> Unit) -> Unit,
    onOpenErrorLinksScanner: () -> Unit,
    onRetryUrls: (List<String>, ContentItem?) -> Unit = { _, _ -> }
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    // Requests filters/sort
    var reqSearch by remember { mutableStateOf("") }
    var reqStatusFilter by remember { mutableStateOf("pending") }
    var reqTypeFilter by remember { mutableStateOf("all") } // all | movie | series
    var reqSortBy by remember { mutableStateOf("count") } // count | date
    var reqSortDesc by remember { mutableStateOf(true) }

    // Reports filters & checker
    var reportStatusFilter by remember { mutableStateOf("pending") }
    var testUrl by remember { mutableStateOf("") }

    // Modals
    var fulfillingRequest by remember { mutableStateOf<MovieRequestRecord?>(null) }
    var rejectingRequest by remember { mutableStateOf<MovieRequestRecord?>(null) }
    var commentingRequest by remember { mutableStateOf<MovieRequestRecord?>(null) }
    var deletingRequest by remember { mutableStateOf<MovieRequestRecord?>(null) }
    var viewingLinkedContent by remember { mutableStateOf<ContentItem?>(null) }

    var fixingReport by remember { mutableStateOf<ReportedLinkRecord?>(null) }
    var showLinkCheckerForReport by remember { mutableStateOf(false) }
    var linkCheckerInitialQuery by remember { mutableStateOf("") }
    var linkCheckerTargetContent by remember { mutableStateOf<ContentItem?>(null) }
    var fixApplyCallback by remember { mutableStateOf<((url: String, name: String, size: String, unit: String) -> Unit)?>(null) }

    val filteredRequests = remember(state.movieRequests, reqSearch, reqStatusFilter, reqTypeFilter, reqSortBy, reqSortDesc) {
        val q = reqSearch.trim().lowercase()
        val list = state.movieRequests.filter { req ->
            val matchStatus = reqStatusFilter == "all" || req.status == reqStatusFilter
            val matchType = reqTypeFilter == "all" || req.type == reqTypeFilter
            val matchQ = q.isEmpty() ||
                req.title.lowercase().contains(q) ||
                req.userName.lowercase().contains(q) ||
                req.userEmail.lowercase().contains(q)
            matchStatus && matchType && matchQ
        }
        val sorted = when (reqSortBy) {
            "date" -> list.sortedBy { ChunkCodec.parseIsoMillis(it.createdAt) ?: 0L }
            else -> list.sortedBy { it.requestCount }
        }
        if (reqSortDesc) sorted.reversed() else sorted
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
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "requests_header") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // KPI Strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val totalReqs = state.movieRequests.size
                            val pendingReqs = state.movieRequests.count { it.status == "pending" }
                            val addedReqs = state.movieRequests.count { it.status == "added" }
                            listOf(
                                Triple("TOTAL", "$totalReqs", MovizColors.TextPrimary),
                                Triple("PENDING", "$pendingReqs", MovizColors.Amber),
                                Triple("ADDED", "$addedReqs", MovizColors.Emerald)
                            ).forEach { (lbl, value, color) ->
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    color = MovizColors.BgSurface,
                                    border = BorderStroke(1.dp, MovizColors.Border)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(lbl, color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Text(value, color = color, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = reqSearch,
                            onValueChange = { reqSearch = it },
                            placeholder = { Text("Search requested title, user, email...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MovizColors.Emerald,
                                unfocusedBorderColor = MovizColors.Border,
                                focusedContainerColor = MovizColors.BgSurface,
                                unfocusedContainerColor = MovizColors.BgSurface
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 2.dp)
                        )

                        // Status filter chips
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("pending" to "Pending", "added" to "Added", "rejected" to "Rejected", "all" to "All")
                                .forEach { (k, lbl) ->
                                    FilterChip(
                                        selected = reqStatusFilter == k,
                                        onClick = { reqStatusFilter = k },
                                        label = { Text(lbl, fontSize = 11.sp) }
                                    )
                                }
                        }

                        // Type + Sort chips
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf("all" to "All Types", "movie" to "Movies", "series" to "Series").forEach { (k, lbl) ->
                                FilterChip(
                                    selected = reqTypeFilter == k,
                                    onClick = { reqTypeFilter = k },
                                    label = { Text(lbl, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MovizColors.Sky.copy(alpha = 0.2f),
                                        selectedLabelColor = MovizColors.Sky
                                    )
                                )
                            }
                            listOf("count" to "Popularity", "date" to "Date").forEach { (k, lbl) ->
                                FilterChip(
                                    selected = reqSortBy == k,
                                    onClick = { reqSortBy = k },
                                    label = { Text("Sort: $lbl", fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MovizColors.Purple.copy(alpha = 0.2f),
                                        selectedLabelColor = MovizColors.Purple
                                    )
                                )
                            }
                            OutlinedButton(
                                onClick = { reqSortDesc = !reqSortDesc },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    if (reqSortDesc) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                                    contentDescription = "Sort Order",
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(if (reqSortDesc) " Desc" else " Asc", fontSize = 11.sp)
                            }
                        }
                    }
                }

                if (filteredRequests.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No movie requests matching filters", color = MovizColors.TextMuted, fontSize = 13.sp)
                        }
                    }
                } else {
                    items(filteredRequests, key = { it.id }) { req ->
                        val linked = req.linkedContentId?.let { cid -> state.contentList.find { it.id == cid } }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MovizColors.BgSurface,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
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
                                            text = "${req.type.uppercase()}${req.year?.let { " ($it)" } ?: ""} • ${req.requestCount} request(s)",
                                            color = MovizColors.TextSecondary,
                                            fontSize = 12.sp
                                        )
                                        Text(
                                            text = "${req.userName.ifBlank { "User" }} (${req.userEmail.ifBlank { req.userId }}) • ${ChunkCodec.formatLocalDateTime(req.createdAt, fallback = req.createdAt.take(10))}",
                                            color = MovizColors.TextMuted,
                                            fontSize = 10.sp
                                        )
                                    }
                                    StatusBadge(text = req.status.uppercase(), color = statusColor(req.status))
                                    IconButton(onClick = { deletingRequest = req }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Request", tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                                    }
                                }

                                if (!req.adminComment.isNullOrBlank()) {
                                    Text("Admin Note: ${req.adminComment}", color = MovizColors.Sky, fontSize = 12.sp)
                                }
                                if (linked != null) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MovizColors.Emerald.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.35f)),
                                        modifier = Modifier.clickable { viewingLinkedContent = linked }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Default.Visibility, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(14.dp))
                                            Text("Linked: ${linked.title} (${linked.year})", color = MovizColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }

                                // Inline status selector for ALL statuses + Comment + Link picker
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    listOf("pending" to "Pending", "added" to "Added", "rejected" to "Rejected").forEach { (stKey, stLbl) ->
                                        FilterChip(
                                            selected = req.status == stKey,
                                            onClick = {
                                                if (stKey != req.status) {
                                                    when (stKey) {
                                                        "added" -> fulfillingRequest = req
                                                        "rejected" -> rejectingRequest = req
                                                        else -> onUpdateRequestStatus(req, "pending", req.adminComment, req.linkedContentId)
                                                    }
                                                }
                                            },
                                            label = { Text(stLbl, fontSize = 11.sp) }
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { commentingRequest = req },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.Message, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Text(
                                            if (req.adminComment.isNullOrBlank()) " Comment" else " Edit Note",
                                            fontSize = 11.sp
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { fulfillingRequest = req },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(13.dp))
                                        Text(" Link Content", color = MovizColors.Emerald, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "reports_header") {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 2.dp),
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
                        OutlinedButton(
                            onClick = {
                                linkCheckerInitialQuery = ""
                                linkCheckerTargetContent = null
                                fixApplyCallback = null
                                showLinkCheckerForReport = true
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Sky)
                            Text(" Link Checker", fontSize = 11.sp, color = MovizColors.Sky)
                        }
                    }
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MovizColors.BgSurface,
                        border = BorderStroke(1.dp, MovizColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Quick Link Health Checker", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = testUrl,
                                    onValueChange = { testUrl = it },
                                    placeholder = { Text("Paste download URL to verify...") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                LoadingButton(
                                    onClick = { onCheckLinkHealth(testUrl) },
                                    isLoading = "check_link_$testUrl" in state.busyActionKeys,
                                    enabled = testUrl.isNotBlank()
                                ) {
                                    Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }
                            if (!state.linkCheckOutput.isNullOrBlank()) {
                                Text(state.linkCheckOutput, color = MovizColors.Emerald, fontSize = 12.sp)
                            }
                        }
                    }
                }

                if (filteredReports.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No reported links matching filter", color = MovizColors.TextMuted, fontSize = 13.sp)
                        }
                    }
                } else {
                    items(filteredReports, key = { "${it.userId}_${it.clid.ifBlank { it.id }}" }) { rep ->
                        val reportKeySuffix = rep.clid.ifBlank { rep.id }
                        val platLabel = if (rep.platform.equals("a", ignoreCase = true) || rep.platform.equals("android", ignoreCase = true)) "ANDROID" else "WEB"
                        val platColor = if (platLabel == "ANDROID") MovizColors.Emerald else MovizColors.Sky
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
                                    StatusBadge(text = platLabel, color = platColor)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    StatusBadge(text = rep.status.uppercase(), color = statusColor(rep.status))
                                    LoadingIconButton(
                                        onClick = { onDeleteReport(rep) },
                                        isLoading = "rep_del_$reportKeySuffix" in state.busyActionKeys,
                                        spinnerSize = 14.dp,
                                        spinnerColor = MovizColors.Red,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Text(
                                    "Link: ${rep.linkName} • By ${rep.userName} • ${ChunkCodec.formatLocalDateTime(rep.createdAt, fallback = rep.createdAt.take(10))}",
                                    color = MovizColors.TextSecondary,
                                    fontSize = 12.sp
                                )
                                if (!rep.reason.isNullOrBlank()) {
                                    Text("Reason: ${rep.reason}", color = MovizColors.Amber, fontSize = 11.sp)
                                }
                                if (rep.linkUrl.isNotBlank()) {
                                    Text(rep.linkUrl, color = MovizColors.TextMuted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (rep.linkUrl.isNotBlank()) {
                                        LoadingOutlinedButton(
                                            onClick = { onCheckLinkHealth(rep.linkUrl) },
                                            isLoading = "check_link_${rep.linkUrl}" in state.busyActionKeys,
                                            loadingText = "Checking..."
                                        ) {
                                            Text("Check", fontSize = 11.sp)
                                        }
                                    }
                                    OutlinedButton(onClick = { fixingReport = rep }) {
                                        Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Text(" Fix Link", fontSize = 11.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { onNotifyReportUser(rep) },
                                        border = BorderStroke(1.dp, MovizColors.Sky.copy(alpha = 0.5f))
                                    ) {
                                        Icon(Icons.Default.Notifications, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(13.dp))
                                        Text(" Notify User", color = MovizColors.Sky, fontSize = 11.sp)
                                    }
                                    if (rep.status == "pending") {
                                        LoadingButton(
                                            onClick = { onResolveReport(rep) },
                                            isLoading = "rep_res_$reportKeySuffix" in state.busyActionKeys,
                                            loadingText = "Resolving...",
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
    }

    fulfillingRequest?.let { req ->
        var comment by remember(req.id) { mutableStateOf(req.adminComment ?: "Added to catalog!") }
        var searchContent by remember(req.id) { mutableStateOf(req.title) }
        var selectedCid by remember(req.id) { mutableStateOf(req.linkedContentId) }

        val candidates = remember(state.contentList, searchContent) {
            val q = searchContent.trim().lowercase()
            state.contentList.filter { q.isEmpty() || it.title.lowercase().contains(q) }.take(20)
        }

        SelectableAlertDialog(
            onDismissRequest = { fulfillingRequest = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Mark Added • ${req.title}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = comment, onValueChange = { comment = it }, label = { Text("Admin Comment") }, singleLine = true)
                    OutlinedTextField(value = searchContent, onValueChange = { searchContent = it }, label = { Text("Link to Catalog Title") }, singleLine = true)
                    LazyColumn(modifier = Modifier.height(170.dp)) {
                        items(candidates, key = { it.id }) { c ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedCid = c.id }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${c.title} (${c.year})", color = if (selectedCid == c.id) MovizColors.Emerald else MovizColors.TextPrimary, fontSize = 12.sp)
                                    Text(c.type.uppercase(), color = MovizColors.TextMuted, fontSize = 10.sp)
                                }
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
        var reason by remember(req.id) { mutableStateOf(req.adminComment ?: "Currently unavailable in good quality") }
        SelectableAlertDialog(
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

    // Standalone Admin Comment Modal
    commentingRequest?.let { req ->
        var commentText by remember(req.id) { mutableStateOf(req.adminComment.orEmpty()) }
        SelectableAlertDialog(
            onDismissRequest = { commentingRequest = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Admin Comment • ${req.title}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { commentText = it },
                    label = { Text("Message visible to user") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveRequestComment(req, commentText)
                        commentingRequest = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Save Comment", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { commentingRequest = null }) { Text("Cancel") } }
        )
    }

    deletingRequest?.let { req ->
        SelectableAlertDialog(
            onDismissRequest = { deletingRequest = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Delete Request?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Remove request for \"${req.title}\" across ${req.requestedBy.size} user(s)?", color = MovizColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMovieRequest(req)
                        deletingRequest = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingRequest = null }) { Text("Cancel") } }
        )
    }

    // Linked Content Preview Dialog
    viewingLinkedContent?.let { content ->
        SelectableAlertDialog(
            onDismissRequest = { viewingLinkedContent = null },
            containerColor = MovizColors.BgSurface,
            title = { Text(content.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val linkedPoster = com.moviznow.admin.data.util.PosterUrlUtils.resolvePosterUrl(content.posterUrl, content.id, content.updatedAt)
                    if (linkedPoster.isNotBlank()) {
                        AsyncImage(
                            model = linkedPoster,
                            contentDescription = content.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                    Text("${content.type.uppercase()} • ${content.year} • ${content.status.uppercase()}", color = MovizColors.Emerald, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    val genreNames = content.genreIds.mapNotNull { gid -> state.genres.find { it.id == gid }?.name }
                    if (genreNames.isNotEmpty()) {
                        Text("Genres: ${genreNames.joinToString(", ")}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                    }
                    Text(content.description, color = MovizColors.TextSecondary, fontSize = 12.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
            },
            confirmButton = {
                TextButton(onClick = { viewingLinkedContent = null }) { Text("Close") }
            }
        )
    }

    // Enhanced Fix Link Dialog (Label + URL + Size + MB/GB + Auto-Detect + LinkChecker integration)
    fixingReport?.let { rep ->
        var newUrl by remember(rep.id) { mutableStateOf(rep.linkUrl) }
        var newName by remember(rep.id) { mutableStateOf(rep.linkName) }
        var newSize by remember(rep.id) { mutableStateOf("") }
        var newUnit by remember(rep.id) { mutableStateOf("MB") }
        val linkedContent = state.contentList.find { it.id == rep.contentId }

        SelectableAlertDialog(
            onDismissRequest = { fixingReport = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Fix Reported Link", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(rep.contentTitle, color = MovizColors.Emerald, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("Link Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newUrl, onValueChange = { newUrl = it }, label = { Text("New Working URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = newSize, onValueChange = { newSize = it }, label = { Text("Size (e.g. 1.4)") }, singleLine = true, modifier = Modifier.weight(1f))
                        listOf("MB", "GB").forEach { unitOption ->
                            FilterChip(
                                selected = newUnit.equals(unitOption, ignoreCase = true),
                                onClick = { newUnit = unitOption },
                                label = { Text(unitOption, fontSize = 11.sp) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LoadingOutlinedButton(
                            onClick = {
                                if (newUrl.isNotBlank()) {
                                    onDetectLinkMeta(newUrl) { res ->
                                        val sz = res.fileSizeText.orEmpty()
                                        val num = sz.replace(Regex("[^0-9.]"), "")
                                        val un = if (sz.contains("GB", true)) "GB" else "MB"
                                        if (num.isNotBlank()) {
                                            newSize = num
                                            newUnit = un
                                        }
                                        if (newName.isBlank()) {
                                            val q = res.qualityLabel?.takeIf { it.isNotBlank() } ?: ChunkCodec.getItemQualityCategory(res)
                                            if (q.isNotBlank()) newName = q
                                        }
                                    }
                                }
                            },
                            isLoading = "detect_$newUrl" in state.busyActionKeys,
                            loadingText = "Detecting...",
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text(" Detect Meta", fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                linkCheckerInitialQuery = rep.contentTitle
                                linkCheckerTargetContent = linkedContent
                                fixApplyCallback = { u, n, sz, un ->
                                    newUrl = u
                                    if (n.isNotBlank()) newName = n
                                    if (sz.isNotBlank()) newSize = sz
                                    if (un.isNotBlank()) newUnit = un
                                }
                                showLinkCheckerForReport = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text(" LinkChecker", fontSize = 11.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onFixReportedLink(rep, newUrl, newName, newSize, newUnit)
                        fixingReport = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Save & Resolve", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { fixingReport = null }) { Text("Cancel") } }
        )
    }

    if (showLinkCheckerForReport) {
        LinkCheckerModalDialog(
            state = state,
            targetContent = linkCheckerTargetContent,
            initialQuery = linkCheckerInitialQuery,
            onDismiss = { showLinkCheckerForReport = false },
            onInspectLinks = onInspectLinks,
            onRunWaterfall = onRunWaterfall,
            onStop = onStopLinkChecker,
            onLoadCatalogPosts = onLoadCatalogPosts,
            onCancelCatalogLoad = onCancelCatalogLoad,
            onFetchMDriveSubEpisodes = onFetchMDriveSubEpisodes,
            onAddLinksToContent = { links ->
                val first = links.firstOrNull()
                if (first != null && fixApplyCallback != null) {
                    fixApplyCallback?.invoke(first.url, first.name, first.size, first.unit)
                }
                showLinkCheckerForReport = false
            },
            onOpenBatchReview = {
                showLinkCheckerForReport = false
                onOpenBatchReview()
            },
            onSaveDomainSettings = onSaveDomainSettings,
            onRetryUrls = onRetryUrls
        )
    }
}
