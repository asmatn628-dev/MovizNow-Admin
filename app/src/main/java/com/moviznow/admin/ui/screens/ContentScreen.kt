package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.AppCollection
import com.moviznow.admin.data.model.BatchMediaPreferences
import com.moviznow.admin.data.model.BatchReviewItem
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.DomainSettings
import com.moviznow.admin.data.model.LinkCheckResult
import com.moviznow.admin.data.model.Season
import com.moviznow.admin.data.model.TmdbSearchResult
import com.moviznow.admin.ui.components.AdjustContentsDialog
import com.moviznow.admin.ui.components.BatchFetchDialog
import com.moviznow.admin.ui.components.BatchReviewDialog
import com.moviznow.admin.ui.components.ContentFormDialog
import com.moviznow.admin.ui.components.ContentShareDialog
import com.moviznow.admin.ui.components.DomainSettingsDialog
import com.moviznow.admin.ui.components.GitHubExportDialog
import com.moviznow.admin.ui.components.LinkCheckerModalDialog
import com.moviznow.admin.ui.components.ManageTaxonomyDialog
import com.moviznow.admin.ui.components.MergeDuplicatesDialog
import com.moviznow.admin.ui.components.QualityUpgradeAlertsDialog
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContentScreen(
    state: AdminUiState,
    onSaveContent: (ContentItem, Boolean, () -> Unit) -> Unit,
    onDeleteContent: (ContentItem) -> Unit,
    onBulkUpdateStatus: (Set<String>, String) -> Unit,
    onBulkDeleteContent: (Set<String>) -> Unit,
    onSaveAdjustedOrders: (List<ContentItem>) -> Unit,
    onMergeContents: (Set<String>) -> Unit,
    onSearchTmdb: (String, String) -> Unit,
    onClearTmdb: () -> Unit,
    onMasterFetchTmdb: (Int, String, (TmdbSearchResult, List<Season>) -> Unit) -> Unit,
    onMasterFetchByImdb: (String, (TmdbSearchResult, List<Season>) -> Unit) -> Unit,
    onFetchImdb: (String, (title: String?, overview: String?, runtime: String?, genres: List<String>) -> Unit) -> Unit,
    onSearchYoutube: (String, (String, String?) -> Unit) -> Unit,
    onShortenUrl: (String, (String) -> Unit) -> Unit,
    onDetectLinkMeta: (String, (LinkCheckResult) -> Unit) -> Unit,
    onExtractLinks: (String) -> Unit,
    onClearExtracted: () -> Unit,
    onInspectLinks: (String, ContentItem?) -> Unit,
    onRunWaterfall: (String) -> Unit,
    onStopLinkChecker: () -> Unit,
    onLoadCatalogPosts: (String, String, Int) -> Unit,
    onOpenBatchReview: () -> Unit,
    onDismissBatchReview: () -> Unit,
    onUpdateBatchReviewItem: (BatchReviewItem) -> Unit,
    onCommitBatchReview: () -> Unit,
    onSaveDomainSettings: (DomainSettings) -> Unit,
    onUpdateBatchMediaPrefs: (BatchMediaPreferences) -> Unit,
    onStartBatchFetch: (List<ContentItem>) -> Unit,
    onScanUpgrades: () -> Unit,
    onToggleUpgradeSelection: (String) -> Unit,
    onApplyUpgrades: () -> Unit,
    onPrepareShare: (ContentItem, Int?, (List<Pair<String, String>>) -> Unit) -> Unit,
    onSendContentPushAlert: (ContentItem) -> Unit,
    onSendContentEmailAlertTo50: (ContentItem) -> Unit,
    onTriggerGitHubExport: () -> Unit,
    onSaveGenre: (String?, String) -> Unit,
    onDeleteGenre: (String) -> Unit,
    onSaveLanguage: (String?, String) -> Unit,
    onDeleteLanguage: (String) -> Unit,
    onSaveQuality: (String?, String, String?) -> Unit,
    onDeleteQuality: (String) -> Unit,
    onSaveCollection: (AppCollection) -> Unit,
    onMoveCollection: (String, Boolean) -> Unit,
    onDeleteCollection: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("all") }
    var editingContent by remember { mutableStateOf<ContentItem?>(null) }
    var contentToDelete by remember { mutableStateOf<ContentItem?>(null) }
    var sharingContent by remember { mutableStateOf<ContentItem?>(null) }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }

    // Tools modals
    var showLinkCheckerModal by remember { mutableStateOf(false) }
    var showBatchFetchModal by remember { mutableStateOf(false) }
    var showAdjustOrderModal by remember { mutableStateOf(false) }
    var showUpgradeAlertsModal by remember { mutableStateOf(false) }
    var showMergeDuplicatesModal by remember { mutableStateOf(false) }
    var showDomainSettingsModal by remember { mutableStateOf(false) }
    var showGitHubExportModal by remember { mutableStateOf(false) }
    var showManageTaxonomyModal by remember { mutableStateOf(false) }

    val genresMap = remember(state.genres) { state.genres.associate { it.id to it.name } }
    val langsMap = remember(state.languages) { state.languages.associate { it.id to it.name } }
    val qualsMap = remember(state.qualities) { state.qualities.associate { it.id to it.name } }

    val filteredCatalog = remember(state.contentList, searchQuery, typeFilter) {
        val q = searchQuery.trim().lowercase()
        state.contentList.filter { item ->
            val matchesFilter = when (typeFilter) {
                "movie" -> item.type == "movie"
                "series" -> item.type == "series"
                "published" -> item.status == "published"
                "draft" -> item.status == "draft"
                "selected_content" -> item.status == "selected_content"
                "upcoming" -> item.isUpcoming
                "missing_media" -> item.posterUrl.isBlank() || item.description.isBlank() || item.backdropUrl.isNullOrBlank()
                else -> true
            }
            val matchesQ = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                (item.secondTitle?.lowercase()?.contains(q) == true) ||
                item.year.toString().contains(q) ||
                (item.imdbLink?.lowercase()?.contains(q) == true)
            matchesFilter && matchesQ
        }
    }

    Scaffold(
        containerColor = MovizColors.BgPrimary,
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = { editingContent = ContentItem() },
                    containerColor = MovizColors.Emerald,
                    contentColor = Color(0xFF022C22)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Content")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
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
                listOf("Catalog (${state.contentList.size})", "Collections (${state.collections.size})", "Taxonomy").forEachIndexed { i, title ->
                    Tab(
                        selected = selectedTab == i,
                        onClick = { selectedTab = i },
                        text = {
                            Text(
                                text = title,
                                fontSize = 12.sp,
                                fontWeight = if (selectedTab == i) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedTab == i) MovizColors.Emerald else MovizColors.TextSecondary
                            )
                        }
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    // Web-Parity Content Tools Bar
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { editingContent = ContentItem() },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" Add Content", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { showLinkCheckerModal = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(15.dp))
                            Text(" LinkChecker", fontSize = 12.sp, color = MovizColors.Sky)
                        }
                        OutlinedButton(
                            onClick = { showBatchFetchModal = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(15.dp))
                            Text(" Batch Fetch", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { showAdjustOrderModal = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.SwapVert, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(15.dp))
                            Text(" Adjust Order", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { showUpgradeAlertsModal = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = MovizColors.Pink, modifier = Modifier.size(15.dp))
                            Text(" Upgrades", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { showMergeDuplicatesModal = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.MergeType, contentDescription = null, tint = MovizColors.Purple, modifier = Modifier.size(15.dp))
                            Text(" Duplicates", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { showDomainSettingsModal = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = null, tint = MovizColors.TextSecondary, modifier = Modifier.size(15.dp))
                            Text(" Domains", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { showGitHubExportModal = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = MovizColors.Cyan, modifier = Modifier.size(15.dp))
                            Text(" Export", fontSize = 12.sp)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search movies, series, alt title, year...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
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
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                selectionMode = !selectionMode
                                if (!selectionMode) selectedIds = emptySet()
                            }
                        ) {
                            Icon(
                                Icons.Default.CheckBox,
                                contentDescription = "Bulk Select",
                                tint = if (selectionMode) MovizColors.Emerald else MovizColors.TextSecondary
                            )
                        }
                    }

                    if (selectionMode) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MovizColors.BgElevated,
                            border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.4f))
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${selectedIds.size} selected", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = { selectedIds = filteredCatalog.map { it.id }.toSet() }) {
                                            Text("Select All", fontSize = 11.sp, color = MovizColors.Emerald)
                                        }
                                        TextButton(onClick = { selectedIds = emptySet() }) {
                                            Text("Clear", fontSize = 11.sp, color = MovizColors.TextSecondary)
                                        }
                                    }
                                }
                                if (selectedIds.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedButton(onClick = { onBulkUpdateStatus(selectedIds, "published") }) {
                                            Text("Publish", fontSize = 11.sp, color = MovizColors.Emerald)
                                        }
                                        OutlinedButton(onClick = { onBulkUpdateStatus(selectedIds, "draft") }) {
                                            Text("Draft", fontSize = 11.sp, color = MovizColors.Amber)
                                        }
                                        OutlinedButton(onClick = { onBulkUpdateStatus(selectedIds, "selected_content") }) {
                                            Text("Selected", fontSize = 11.sp, color = MovizColors.Sky)
                                        }
                                        OutlinedButton(
                                            onClick = { showBulkDeleteConfirm = true },
                                            border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f))
                                        ) {
                                            Text("Delete (${selectedIds.size})", fontSize = 11.sp, color = MovizColors.Red)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "all" to "All",
                            "movie" to "Movies",
                            "series" to "Series",
                            "published" to "Published",
                            "draft" to "Drafts",
                            "selected_content" to "Selected",
                            "upcoming" to "Upcoming",
                            "missing_media" to "Missing Media"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = typeFilter == key,
                                onClick = { typeFilter = key },
                                label = { Text(label, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MovizColors.Emerald.copy(alpha = 0.2f),
                                    selectedLabelColor = MovizColors.Emerald,
                                    containerColor = MovizColors.BgSurface,
                                    labelColor = MovizColors.TextSecondary
                                )
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredCatalog, key = { it.id }) { item ->
                            val isSelected = selectedIds.contains(item.id)
                            val missingLabels = remember(item) {
                                ChunkCodec.getMissingLabels(item, genresMap, langsMap, qualsMap)
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MovizColors.Emerald.copy(alpha = 0.08f) else MovizColors.BgSurface,
                                border = BorderStroke(1.dp, if (isSelected) MovizColors.Emerald else MovizColors.Border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (selectionMode) {
                                            selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                        } else {
                                            editingContent = item
                                        }
                                    }
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (selectionMode) {
                                            Checkbox(
                                                checked = isSelected,
                                                onCheckedChange = { checked ->
                                                    selectedIds = if (checked) selectedIds + item.id else selectedIds - item.id
                                                },
                                                colors = CheckboxDefaults.colors(checkedColor = MovizColors.Emerald)
                                            )
                                        }
                                        AsyncImage(
                                            model = item.posterUrl,
                                            contentDescription = item.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .width(56.dp)
                                                .height(80.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = item.title,
                                                color = MovizColors.TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (!item.secondTitle.isNullOrBlank()) {
                                                Text(
                                                    text = item.secondTitle,
                                                    color = MovizColors.TextMuted,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = "${item.type.uppercase()} • ${item.year}${item.imdbRating?.let { " • ★ $it" } ?: ""}",
                                                color = MovizColors.TextSecondary,
                                                fontSize = 12.sp
                                            )
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                StatusBadge(text = item.status.replace("_", " ").uppercase(), color = statusColor(item.status))
                                                val linksSummary = if (item.type == "series") "${item.seasons.size} season(s)" else "${item.movieLinks.size} link(s)"
                                                StatusBadge(text = linksSummary, color = MovizColors.Sky)
                                                if (item.isUpcoming) {
                                                    StatusBadge(text = "UPCOMING", color = MovizColors.Amber)
                                                }
                                                qualsMap[item.qualityId]?.let { qName ->
                                                    StatusBadge(text = qName, color = MovizColors.Purple)
                                                }
                                            }
                                            if (missingLabels.isNotEmpty()) {
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    missingLabels.take(3).forEach { m ->
                                                        StatusBadge(text = "No $m", color = MovizColors.Amber)
                                                    }
                                                    if (missingLabels.size > 3) {
                                                        StatusBadge(text = "+${missingLabels.size - 3} missing", color = MovizColors.Red)
                                                    }
                                                }
                                            }
                                        }
                                        Column {
                                            IconButton(onClick = { sharingContent = item }, modifier = Modifier.size(32.dp)) {
                                                Icon(Icons.Default.Share, contentDescription = "Share", tint = MovizColors.Emerald, modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(onClick = { editingContent = item }, modifier = Modifier.size(32.dp)) {
                                                Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MovizColors.TextSecondary, modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(onClick = { contentToDelete = item }, modifier = Modifier.size(32.dp)) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                    HorizontalDivider(color = MovizColors.Border)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Order #${item.order}${item.addedByName?.let { " • by $it" } ?: ""}",
                                            color = MovizColors.TextMuted,
                                            fontSize = 10.sp
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            OutlinedButton(
                                                onClick = { onSendContentPushAlert(item) },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                modifier = Modifier.height(26.dp)
                                            ) {
                                                Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(12.dp), tint = MovizColors.Emerald)
                                                Text(" Push", fontSize = 10.sp)
                                            }
                                            OutlinedButton(
                                                onClick = { onSendContentEmailAlertTo50(item) },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                modifier = Modifier.height(26.dp)
                                            ) {
                                                Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(12.dp), tint = MovizColors.Sky)
                                                Text(" Email 50", fontSize = 10.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> CollectionsSubTab(
                    collections = state.collections,
                    catalog = state.contentList,
                    onSaveCollection = onSaveCollection,
                    onMoveCollection = onMoveCollection,
                    onDeleteCollection = onDeleteCollection
                )

                2 -> TaxonomySubTab(
                    state = state,
                    onOpenManageDialog = { showManageTaxonomyModal = true },
                    onSaveGenre = onSaveGenre,
                    onDeleteGenre = onDeleteGenre,
                    onSaveLanguage = onSaveLanguage,
                    onDeleteLanguage = onDeleteLanguage,
                    onSaveQuality = onSaveQuality,
                    onDeleteQuality = onDeleteQuality
                )
            }
        }
    }

    // Unified Content Add/Edit Modal
    editingContent?.let { item ->
        ContentFormDialog(
            initial = item,
            state = state,
            onSearchTmdb = onSearchTmdb,
            onClearTmdb = onClearTmdb,
            onMasterFetchTmdb = onMasterFetchTmdb,
            onMasterFetchByImdb = onMasterFetchByImdb,
            onFetchImdb = onFetchImdb,
            onSearchYoutube = onSearchYoutube,
            onShortenUrl = onShortenUrl,
            onDetectLinkMeta = onDetectLinkMeta,
            onExtractLinks = onExtractLinks,
            onClearExtracted = onClearExtracted,
            onInspectLinks = onInspectLinks,
            onRunWaterfall = onRunWaterfall,
            onStopLinkChecker = onStopLinkChecker,
            onLoadCatalogPosts = onLoadCatalogPosts,
            onOpenBatchReview = onOpenBatchReview,
            onSaveDomainSettings = onSaveDomainSettings,
            onSaveGenre = onSaveGenre,
            onDeleteGenre = onDeleteGenre,
            onSaveLanguage = onSaveLanguage,
            onDeleteLanguage = onDeleteLanguage,
            onSaveQuality = onSaveQuality,
            onDeleteQuality = onDeleteQuality,
            onDismiss = {
                onClearTmdb()
                onClearExtracted()
                editingContent = null
            },
            onSave = { updated, notify ->
                onSaveContent(updated, notify) {
                    editingContent = null
                }
            }
        )
    }

    if (showLinkCheckerModal) {
        LinkCheckerModalDialog(
            state = state,
            targetContent = null,
            initialQuery = "",
            onDismiss = { showLinkCheckerModal = false },
            onInspectLinks = onInspectLinks,
            onRunWaterfall = onRunWaterfall,
            onStop = onStopLinkChecker,
            onLoadCatalogPosts = onLoadCatalogPosts,
            onAddLinksToContent = { links ->
                if (links.isNotEmpty()) {
                    editingContent = ContentItem(movieLinks = links)
                    showLinkCheckerModal = false
                }
            },
            onOpenBatchReview = {
                showLinkCheckerModal = false
                onOpenBatchReview()
            },
            onSaveDomainSettings = onSaveDomainSettings
        )
    }

    if (state.showBatchReviewModal) {
        BatchReviewDialog(
            items = state.batchReviewItems,
            onDismiss = onDismissBatchReview,
            onUpdateItem = onUpdateBatchReviewItem,
            onCommitAll = onCommitBatchReview
        )
    }

    if (showBatchFetchModal) {
        BatchFetchDialog(
            contentList = state.contentList,
            prefs = state.batchMediaPrefs,
            isBatchFetching = state.isBatchFetching,
            progress = state.batchFetchProgress,
            onDismiss = { showBatchFetchModal = false },
            onUpdatePrefs = onUpdateBatchMediaPrefs,
            onStartBatchFetch = onStartBatchFetch
        )
    }

    if (showAdjustOrderModal) {
        AdjustContentsDialog(
            contentList = state.contentList,
            onDismiss = { showAdjustOrderModal = false },
            onSaveOrders = {
                onSaveAdjustedOrders(it)
                showAdjustOrderModal = false
            }
        )
    }

    if (showUpgradeAlertsModal) {
        QualityUpgradeAlertsDialog(
            candidates = state.upgradeCandidates,
            isScanning = state.isScanningUpgrades,
            onDismiss = { showUpgradeAlertsModal = false },
            onScan = onScanUpgrades,
            onToggleSelection = onToggleUpgradeSelection,
            onApplySelected = onApplyUpgrades
        )
    }

    if (showMergeDuplicatesModal) {
        MergeDuplicatesDialog(
            contentList = state.contentList,
            onDismiss = { showMergeDuplicatesModal = false },
            onMerge = { ids ->
                onMergeContents(ids)
                showMergeDuplicatesModal = false
            }
        )
    }

    if (showDomainSettingsModal) {
        DomainSettingsDialog(
            current = state.domainSettings,
            onDismiss = { showDomainSettingsModal = false },
            onSave = {
                onSaveDomainSettings(it)
                showDomainSettingsModal = false
            }
        )
    }

    if (showGitHubExportModal) {
        GitHubExportDialog(
            contentList = state.contentList,
            appSettings = state.appSettings,
            onDismiss = { showGitHubExportModal = false },
            onTriggerWorkflow = onTriggerGitHubExport
        )
    }

    if (showManageTaxonomyModal) {
        ManageTaxonomyDialog(
            genres = state.genres,
            languages = state.languages,
            qualities = state.qualities,
            onDismiss = { showManageTaxonomyModal = false },
            onSaveGenre = onSaveGenre,
            onDeleteGenre = onDeleteGenre,
            onSaveLanguage = onSaveLanguage,
            onDeleteLanguage = onDeleteLanguage,
            onSaveQuality = onSaveQuality,
            onDeleteQuality = onDeleteQuality
        )
    }

    sharingContent?.let { item ->
        ContentShareDialog(
            content = item,
            genres = state.genres,
            languages = state.languages,
            qualities = state.qualities,
            onDismiss = { sharingContent = null },
            onPrepareShare = onPrepareShare
        )
    }

    if (showBulkDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            containerColor = MovizColors.BgSurface,
            title = { Text("Delete ${selectedIds.size} Items?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("This removes the selected items from Firestore chunks permanently.", color = MovizColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onBulkDeleteContent(selectedIds)
                        selectedIds = emptySet()
                        selectionMode = false
                        showBulkDeleteConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Delete All") }
            },
            dismissButton = { TextButton(onClick = { showBulkDeleteConfirm = false }) { Text("Cancel") } }
        )
    }

    contentToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { contentToDelete = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Delete Content?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Delete '${target.title}' (${target.year}) permanently?", color = MovizColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteContent(target)
                        contentToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { contentToDelete = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun CollectionsSubTab(
    collections: List<AppCollection>,
    catalog: List<ContentItem>,
    onSaveCollection: (AppCollection) -> Unit,
    onMoveCollection: (String, Boolean) -> Unit,
    onDeleteCollection: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var editingCollection by remember { mutableStateOf<AppCollection?>(null) }
    var pickingItemsCollection by remember { mutableStateOf<AppCollection?>(null) }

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
                    Text("Create Collection", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Collection Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                onSaveCollection(
                                    AppCollection(
                                        title = title.trim(),
                                        description = description.trim().ifBlank { null },
                                        order = collections.size + 1
                                    )
                                )
                                title = ""
                                description = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Add Collection", fontWeight = FontWeight.Bold) }
                }
            }
        }
        items(collections, key = { it.id }) { col ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MovizColors.BgSurface,
                border = BorderStroke(1.dp, MovizColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(col.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold)
                        if (!col.description.isNullOrBlank()) {
                            Text(col.description, color = MovizColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("${col.contentIds.size} item(s) • Order #${col.order}", color = MovizColors.Emerald, fontSize = 12.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { pickingItemsCollection = col }) {
                            Icon(Icons.Default.ListAlt, contentDescription = "Manage Items", tint = MovizColors.Sky)
                        }
                        IconButton(onClick = { onMoveCollection(col.id, true) }) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", tint = MovizColors.TextSecondary)
                        }
                        IconButton(onClick = { onMoveCollection(col.id, false) }) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", tint = MovizColors.TextSecondary)
                        }
                        IconButton(onClick = { editingCollection = col }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MovizColors.TextSecondary)
                        }
                        IconButton(onClick = { onDeleteCollection(col.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red)
                        }
                    }
                }
            }
        }
    }

    editingCollection?.let { target ->
        var editTitle by remember(target.id) { mutableStateOf(target.title) }
        var editDesc by remember(target.id) { mutableStateOf(target.description.orEmpty()) }
        Dialog(onDismissRequest = { editingCollection = null }) {
            Surface(shape = RoundedCornerShape(16.dp), color = MovizColors.BgSurface) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Edit Collection", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    OutlinedTextField(value = editTitle, onValueChange = { editTitle = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = editDesc, onValueChange = { editDesc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { editingCollection = null }) { Text("Cancel") }
                        Button(
                            onClick = {
                                if (editTitle.isNotBlank()) {
                                    onSaveCollection(target.copy(title = editTitle.trim(), description = editDesc.trim().ifBlank { null }))
                                    editingCollection = null
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                        ) { Text("Save") }
                    }
                }
            }
        }
    }

    pickingItemsCollection?.let { target ->
        CollectionItemsPickerDialog(
            collection = target,
            catalog = catalog,
            onDismiss = { pickingItemsCollection = null },
            onSaveIds = { updatedIds ->
                onSaveCollection(target.copy(contentIds = updatedIds))
                pickingItemsCollection = null
            }
        )
    }
}

@Composable
private fun CollectionItemsPickerDialog(
    collection: AppCollection,
    catalog: List<ContentItem>,
    onDismiss: () -> Unit,
    onSaveIds: (List<String>) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selectedIds by remember(collection.id) { mutableStateOf(collection.contentIds.toSet()) }

    val filtered = remember(catalog, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) catalog else catalog.filter { it.title.lowercase().contains(q) }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            color = MovizColors.BgSurface
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${collection.title} Items (${selectedIds.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search catalog...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(filtered, key = { it.id }) { item ->
                        val checked = selectedIds.contains(item.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedIds = if (checked) selectedIds - item.id else selectedIds + item.id
                                }
                                .padding(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    selectedIds = if (it) selectedIds + item.id else selectedIds - item.id
                                }
                            )
                            Text("${item.title} (${item.year} • ${item.type})", color = MovizColors.TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSaveIds(selectedIds.toList()) },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) { Text("Save Items", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun TaxonomySubTab(
    state: AdminUiState,
    onOpenManageDialog: () -> Unit,
    onSaveGenre: (String?, String) -> Unit,
    onDeleteGenre: (String) -> Unit,
    onSaveLanguage: (String?, String) -> Unit,
    onDeleteLanguage: (String) -> Unit,
    onSaveQuality: (String?, String, String?) -> Unit,
    onDeleteQuality: (String) -> Unit
) {
    var genreInput by remember { mutableStateOf("") }
    var langInput by remember { mutableStateOf("") }
    var qualInput by remember { mutableStateOf("") }
    var qualColor by remember { mutableStateOf("#10B981") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        OutlinedButton(onClick = onOpenManageDialog, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(" Open Full Taxonomy Modal (Edit / Rename)", fontSize = 12.sp)
        }

        Text("Genres (${state.genres.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = genreInput, onValueChange = { genreInput = it }, label = { Text("Add Genre") }, singleLine = true, modifier = Modifier.weight(1f))
            Button(onClick = { if (genreInput.isNotBlank()) { onSaveGenre(null, genreInput.trim()); genreInput = "" } }) { Text("Add") }
        }
        state.genres.forEach { g ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(g.name, color = MovizColors.TextSecondary)
                IconButton(onClick = { onDeleteGenre(g.id) }) { Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red) }
            }
        }

        HorizontalDivider(color = MovizColors.Border)
        Text("Languages (${state.languages.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = langInput, onValueChange = { langInput = it }, label = { Text("Add Language") }, singleLine = true, modifier = Modifier.weight(1f))
            Button(onClick = { if (langInput.isNotBlank()) { onSaveLanguage(null, langInput.trim()); langInput = "" } }) { Text("Add") }
        }
        state.languages.forEach { l ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(l.name, color = MovizColors.TextSecondary)
                IconButton(onClick = { onDeleteLanguage(l.id) }) { Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red) }
            }
        }

        HorizontalDivider(color = MovizColors.Border)
        Text("Qualities (${state.qualities.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = qualInput, onValueChange = { qualInput = it }, label = { Text("Quality (4K HDR)") }, singleLine = true, modifier = Modifier.weight(1.3f))
            OutlinedTextField(value = qualColor, onValueChange = { qualColor = it }, label = { Text("Color Hex") }, singleLine = true, modifier = Modifier.weight(1f))
            Button(onClick = {
                if (qualInput.isNotBlank()) {
                    onSaveQuality(null, qualInput.trim(), qualColor.trim().ifBlank { "#10B981" })
                    qualInput = ""
                }
            }) { Text("Add") }
        }
        state.qualities.forEach { q ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${q.name}${q.color?.let { " ($it)" } ?: ""}", color = MovizColors.TextSecondary)
                IconButton(onClick = { onDeleteQuality(q.id) }) { Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red) }
            }
        }
    }
}
