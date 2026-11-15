package com.moviznow.admin.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.AppCollection
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.Genre
import com.moviznow.admin.data.model.Language
import com.moviznow.admin.data.model.Quality
import com.moviznow.admin.data.model.TmdbDetailedMetadata
import com.moviznow.admin.data.remote.BatchLinkHealthItem
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContentScreen(
    state: AdminUiState,
    onSaveContent: (ContentItem, Boolean, Boolean, Boolean, () -> Unit) -> Unit,
    onDeleteContent: (ContentItem) -> Unit,
    onBulkUpdateStatus: (List<ContentItem>, String) -> Unit,
    onBulkDeleteContents: (List<ContentItem>) -> Unit,
    onQuickUpdateQuality: (ContentItem, String) -> Unit,
    onSaveOrderAdjustments: (List<ContentItem>, () -> Unit) -> Unit,
    onMergeContents: (List<ContentItem>, String, Int, () -> Unit) -> Unit,
    onBatchEnrichTmdb: (List<ContentItem>, (Int, Int, String) -> Unit, (Int) -> Unit) -> Unit,
    onSearchTmdb: (String) -> Unit,
    onFetchTmdbDetails: (Int, String, (TmdbDetailedMetadata) -> Unit) -> Unit,
    onClearTmdb: () -> Unit,
    onFetchImdb: (String, (title: String?, overview: String?, runtime: String?, genres: List<String>) -> Unit) -> Unit,
    onSearchYoutube: (String, (String) -> Unit) -> Unit,
    onShortenUrl: (String, (String) -> Unit) -> Unit,
    onExtractLinks: (String) -> Unit,
    onExtractDirectSize: (String, (String, String?, String?) -> Unit) -> Unit,
    onClearExtracted: () -> Unit,
    onResolveTelegram: (String, (Result<String>) -> Unit) -> Unit,
    onPrepareShareText: (ContentItem, String, List<Int>?, (String?, String?) -> Unit) -> Unit,
    onSendEmailAlert: (ContentItem, String, (Boolean, String) -> Unit) -> Unit,
    onSendPushNotification: (title: String, body: String, targetAudience: String, targetUserIds: List<String>, posterUrl: String?, contentId: String?, contentType: String?, buttonLabel: String?, buttonUrl: String?, sendFcm: Boolean, sendEmail: Boolean) -> Unit,
    onCheckUrlsHealth: (List<String>, Boolean, (Result<Map<String, BatchLinkHealthItem>>) -> Unit) -> Unit,
    onAddToSpecialCollection: (String, String) -> Unit,
    onRefreshCollections: () -> Unit,
    onBuildExportJson: () -> String,
    onTriggerGithubExport: (String, String, (Boolean, String) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit,
    onSaveGenre: (String?, String) -> Unit,
    onMoveGenre: (String, Boolean) -> Unit,
    onDeleteGenre: (String) -> Unit,
    onSaveLanguage: (String?, String) -> Unit,
    onMoveLanguage: (String, Boolean) -> Unit,
    onDeleteLanguage: (String) -> Unit,
    onSaveQuality: (String?, String, String?) -> Unit,
    onMoveQuality: (String, Boolean) -> Unit,
    onDeleteQuality: (String) -> Unit,
    onSaveCollection: (AppCollection) -> Unit,
    onMoveCollection: (String, Boolean) -> Unit,
    onDeleteCollection: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val adminRole = state.currentAdmin?.role ?: "user"
    val isManagerOnly = adminRole == "content_manager" || adminRole == "manager"
    val isOwnerOrAdmin = adminRole == "owner" || adminRole == "admin"

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showFiltersPanel by remember { mutableStateOf(false) }

    // Filters & Sorting
    var typeFilter by remember { mutableStateOf("all") } // all | movie | series
    var statusFilter by remember { mutableStateOf("all") } // all | published | draft | selected_content
    var genreFilter by remember { mutableStateOf("all") }
    var langFilter by remember { mutableStateOf("all") }
    var qualityFilter by remember { mutableStateOf("all") }
    var yearFilter by remember { mutableStateOf("all") }
    var addedByFilter by remember { mutableStateOf("all") }
    var missingFilter by remember { mutableStateOf("none") } // none | missing | complete | 480p | 720p | 1080p | genre | language | quality | poster | year | disabled
    var missingOnlyThis by remember { mutableStateOf(false) }
    var showDuplicatesOnly by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf("order_desc") } // order_desc | order_asc | created_desc | created_asc

    // Multi-Selection
    var selectionMode by remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateListOf<String>() }

    // Modals State
    var editingContent by remember { mutableStateOf<ContentItem?>(null) }
    var deletingSingleContent by remember { mutableStateOf<ContentItem?>(null) }
    var isBulkDeleteConfirmOpen by remember { mutableStateOf(false) }
    var isAdjustOrdersOpen by remember { mutableStateOf(false) }
    var mergeTargets by remember { mutableStateOf<List<ContentItem>?>(null) }
    var telegramTarget by remember { mutableStateOf<ContentItem?>(null) }
    var shareTarget by remember { mutableStateOf<Pair<ContentItem, String>?>(null) } // item to mode
    var emailAlertTarget by remember { mutableStateOf<ContentItem?>(null) }
    var pushNotifyTarget by remember { mutableStateOf<ContentItem?>(null) }
    var linkCheckerTarget by remember { mutableStateOf<ContentItem?>(null) }
    var isQualityAlertsOpen by remember { mutableStateOf(false) }
    var isGithubSyncOpen by remember { mutableStateOf(false) }
    var batchEnrichTargets by remember { mutableStateOf<List<ContentItem>?>(null) }
    var quickQualityTarget by remember { mutableStateOf<ContentItem?>(null) }

    val roleScopedList = remember(state.contentList, isManagerOnly, state.currentAdmin?.uid) {
        if (isManagerOnly) state.contentList.filter { it.addedBy == state.currentAdmin?.uid }
        else state.contentList
    }

    val dupAnalysis = remember(roleScopedList) { analyzeDuplicates(roleScopedList) }

    val uniqueYears = remember(roleScopedList) {
        roleScopedList.map { it.year }.filter { it > 0 }.distinct().sortedDescending()
    }

    val distinctAdders = remember(roleScopedList) {
        roleScopedList.mapNotNull { c ->
            val uid = c.addedBy?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            uid to (c.addedByName?.takeIf { it.isNotBlank() } ?: uid.take(8))
        }.distinctBy { it.first }
    }

    val filteredCatalog = remember(
        roleScopedList, searchQuery, typeFilter, statusFilter, genreFilter, langFilter,
        qualityFilter, yearFilter, addedByFilter, missingFilter, missingOnlyThis,
        showDuplicatesOnly, sortMode, dupAnalysis, adminRole
    ) {
        val tokens = searchQuery.trim().lowercase(Locale.US).split(Regex("\\s+")).filter { it.isNotEmpty() }
        val filtered = roleScopedList.filter { item ->
            val matchesSearch = if (tokens.isEmpty()) true else {
                val haystack = "${item.title} ${item.secondTitle.orEmpty()} ${item.year} ${item.country.orEmpty()} ${item.cast.joinToString(" ")}".lowercase(Locale.US)
                tokens.all { haystack.contains(it) }
            }
            val matchesType = typeFilter == "all" || item.type == typeFilter
            val matchesStatus = statusFilter == "all" || item.status == statusFilter
            val matchesGenre = genreFilter == "all" || item.genreIds.contains(genreFilter)
            val matchesLang = langFilter == "all" || item.languageIds.contains(langFilter)
            val matchesQuality = qualityFilter == "all" || item.qualityId == qualityFilter
            val matchesYear = yearFilter == "all" || item.year.toString() == yearFilter
            val matchesAdder = addedByFilter == "all" || item.addedBy == addedByFilter
            val matchesDup = !showDuplicatesOnly || dupAnalysis.duplicateIds.contains(item.id)

            val matchesMissing = when (missingFilter) {
                "none" -> true
                "disabled" -> item.status == "draft"
                else -> {
                    val labels = computeMissingLabels(item, adminRole)
                    val matchedLabel: Boolean = when (missingFilter) {
                        "missing" -> labels.isNotEmpty()
                        "complete" -> labels.isEmpty()
                        "480p" -> labels.any { it.contains("480p", true) }
                        "720p" -> labels.any { it.contains("720p", true) }
                        "1080p" -> labels.any { it.contains("1080p", true) }
                        "genre" -> labels.contains("Missing Genre")
                        "language" -> labels.contains("Missing Language")
                        "quality" -> labels.contains("Missing Print Quality")
                        "poster" -> labels.contains("Missing Poster")
                        "year" -> labels.any { it.contains("Year") }
                        else -> true
                    }
                    if (missingOnlyThis && missingFilter !in listOf("missing", "complete", "none", "disabled")) {
                        matchedLabel && labels.size == 1
                    } else {
                        matchedLabel
                    }
                }
            }

            matchesSearch && matchesType && matchesStatus && matchesGenre && matchesLang &&
                matchesQuality && matchesYear && matchesAdder && matchesDup && matchesMissing
        }

        when (sortMode) {
            "order_asc" -> filtered.sortedWith(compareBy<ContentItem> { it.order }.thenBy { it.createdAt })
            "created_desc" -> filtered.sortedByDescending { ChunkCodec.parseIsoMillis(it.createdAt) ?: 0L }
            "created_asc" -> filtered.sortedBy { ChunkCodec.parseIsoMillis(it.createdAt) ?: Long.MAX_VALUE }
            else -> filtered.sortedWith(compareByDescending<ContentItem> { it.order }.thenByDescending { it.createdAt })
        }
    }

    val activeFilterCount = listOf(
        typeFilter != "all",
        statusFilter != "all",
        genreFilter != "all",
        langFilter != "all",
        qualityFilter != "all",
        yearFilter != "all",
        addedByFilter != "all",
        missingFilter != "none",
        showDuplicatesOnly
    ).count { it }

    Scaffold(
        containerColor = MovizColors.BgPrimary,
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = { editingContent = ContentItem(status = if (isManagerOnly) "draft" else "published") },
                    containerColor = MovizColors.Emerald,
                    contentColor = Color(0xFF022C22)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Content")
                }
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MovizColors.BgSurface,
                contentColor = MovizColors.Emerald,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = MovizColors.Emerald
                    )
                }
            ) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Catalog (${roleScopedList.size})", fontSize = 12.sp) })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Collections (${state.collections.size})", fontSize = 12.sp) })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Taxonomy", fontSize = 12.sp) })
            }

            when (selectedTab) {
                0 -> {
                    // Search + Filter & Tools Bar
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                modifier = Modifier.weight(1f),
                                placeholder = { Text("Search title, cast, country, year...", fontSize = 13.sp) },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MovizColors.TextMuted) },
                                trailingIcon = {
                                    if (searchQuery.isNotBlank()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(Icons.Default.Close, contentDescription = null, tint = MovizColors.TextMuted)
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MovizColors.Emerald,
                                    unfocusedBorderColor = MovizColors.Border,
                                    focusedTextColor = MovizColors.TextPrimary,
                                    unfocusedTextColor = MovizColors.TextPrimary,
                                    focusedContainerColor = MovizColors.BgSurface,
                                    unfocusedContainerColor = MovizColors.BgSurface
                                )
                            )
                            Surface(
                                color = if (showFiltersPanel || activeFilterCount > 0) MovizColors.Emerald.copy(0.16f) else MovizColors.BgSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (activeFilterCount > 0) MovizColors.Emerald else MovizColors.Border),
                                modifier = Modifier.clickable { showFiltersPanel = !showFiltersPanel }
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.FilterList, contentDescription = "Filters", tint = if (activeFilterCount > 0) MovizColors.Emerald else MovizColors.TextSecondary, modifier = Modifier.size(18.dp))
                                    if (activeFilterCount > 0) {
                                        Spacer(Modifier.width(4.dp))
                                        Text("$activeFilterCount", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                            Surface(
                                color = if (selectionMode) MovizColors.Emerald.copy(0.16f) else MovizColors.BgSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (selectionMode) MovizColors.Emerald else MovizColors.Border),
                                modifier = Modifier.clickable {
                                    selectionMode = !selectionMode
                                    if (!selectionMode) selectedIds.clear()
                                }
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp)) {
                                    Icon(Icons.Default.CheckBox, contentDescription = "Select", tint = if (selectionMode) MovizColors.Emerald else MovizColors.TextSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        // Action Tools Row
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isOwnerOrAdmin) {
                                FilterChip(
                                    selected = false,
                                    onClick = { isAdjustOrdersOpen = true },
                                    leadingIcon = { Icon(Icons.Default.Sort, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                    label = { Text("Adjust Order", fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = showDuplicatesOnly,
                                    onClick = { showDuplicatesOnly = !showDuplicatesOnly },
                                    leadingIcon = { Icon(Icons.Default.MergeType, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                    label = { Text("Duplicates (${dupAnalysis.duplicateIds.size})", fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MovizColors.Red.copy(0.18f),
                                        selectedLabelColor = MovizColors.Red
                                    )
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { isQualityAlertsOpen = true },
                                    leadingIcon = { Icon(Icons.Default.Upgrade, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                    label = { Text("Quality Alerts", fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        val json = onBuildExportJson()
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "MovizNow Catalog Export (${state.contentList.size} items)")
                                            putExtra(Intent.EXTRA_TEXT, json)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Export Catalog JSON"))
                                    },
                                    leadingIcon = { Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                    label = { Text("Export JSON", fontSize = 11.sp) }
                                )
                            }
                            if (adminRole == "owner") {
                                FilterChip(
                                    selected = false,
                                    onClick = { isGithubSyncOpen = true },
                                    leadingIcon = { Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                    label = { Text("GitHub Sync", fontSize = 11.sp) }
                                )
                            }
                        }

                        // Collapsible Advanced Filters
                        if (showFiltersPanel) {
                            Surface(color = MovizColors.BgSurface, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MovizColors.Border)) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Filters & Sort (${filteredCatalog.size} shown)", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        if (activeFilterCount > 0) {
                                            TextButton(onClick = {
                                                typeFilter = "all"; statusFilter = "all"; genreFilter = "all"
                                                langFilter = "all"; qualityFilter = "all"; yearFilter = "all"
                                                addedByFilter = "all"; missingFilter = "none"; missingOnlyThis = false
                                                showDuplicatesOnly = false
                                            }) { Text("Clear Filters", fontSize = 11.sp) }
                                        }
                                    }
                                    // Type & Status
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf("all" to "All Types", "movie" to "Movies", "series" to "Series").forEach { (k, l) ->
                                            FilterChip(selected = typeFilter == k, onClick = { typeFilter = k }, label = { Text(l, fontSize = 11.sp) })
                                        }
                                        listOf("all" to "All Status", "published" to "Published", "draft" to "Draft", "selected_content" to "SCO").forEach { (k, l) ->
                                            FilterChip(selected = statusFilter == k, onClick = { statusFilter = k }, label = { Text(l, fontSize = 11.sp) })
                                        }
                                    }
                                    // Sort
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf("order_desc" to "Order High→Low", "order_asc" to "Order Low→High", "created_desc" to "Newest Added", "created_asc" to "Oldest Added").forEach { (k, l) ->
                                            FilterChip(selected = sortMode == k, onClick = { sortMode = k }, label = { Text(l, fontSize = 11.sp) })
                                        }
                                    }
                                    // Missing Info Filter
                                    Text("Missing Details Filter:", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(
                                            "none" to "Any",
                                            "missing" to "Missing Info",
                                            "complete" to "Complete",
                                            "480p" to "No 480p",
                                            "720p" to "No 720p",
                                            "1080p" to "No 1080p",
                                            "genre" to "No Genre",
                                            "language" to "No Lang",
                                            "quality" to "No Quality",
                                            "poster" to "No Poster",
                                            "year" to "No Year",
                                            "disabled" to "Drafts"
                                        ).forEach { (k, l) ->
                                            FilterChip(selected = missingFilter == k, onClick = { missingFilter = k }, label = { Text(l, fontSize = 11.sp) })
                                        }
                                    }
                                    if (missingFilter !in listOf("none", "missing", "complete", "disabled")) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Checkbox(checked = missingOnlyThis, onCheckedChange = { missingOnlyThis = it })
                                            Text("Missing this one item ONLY", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                        }
                                    }
                                    // Dropdown-style horizontal chip selectors for Year / Genre / Language / Quality / AddedBy
                                    if (uniqueYears.isNotEmpty()) {
                                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("Year:", color = MovizColors.TextMuted, fontSize = 11.sp)
                                            FilterChip(selected = yearFilter == "all", onClick = { yearFilter = "all" }, label = { Text("All", fontSize = 11.sp) })
                                            uniqueYears.take(15).forEach { yr ->
                                                FilterChip(selected = yearFilter == yr.toString(), onClick = { yearFilter = yr.toString() }, label = { Text("$yr", fontSize = 11.sp) })
                                            }
                                        }
                                    }
                                    if (state.qualities.isNotEmpty()) {
                                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("Quality:", color = MovizColors.TextMuted, fontSize = 11.sp)
                                            FilterChip(selected = qualityFilter == "all", onClick = { qualityFilter = "all" }, label = { Text("All", fontSize = 11.sp) })
                                            state.qualities.forEach { q ->
                                                FilterChip(selected = qualityFilter == q.id, onClick = { qualityFilter = q.id }, label = { Text(q.name, fontSize = 11.sp) })
                                            }
                                        }
                                    }
                                    if (state.genres.isNotEmpty()) {
                                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("Genre:", color = MovizColors.TextMuted, fontSize = 11.sp)
                                            FilterChip(selected = genreFilter == "all", onClick = { genreFilter = "all" }, label = { Text("All", fontSize = 11.sp) })
                                            state.genres.forEach { g ->
                                                FilterChip(selected = genreFilter == g.id, onClick = { genreFilter = g.id }, label = { Text(g.name, fontSize = 11.sp) })
                                            }
                                        }
                                    }
                                    if (state.languages.isNotEmpty()) {
                                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("Lang:", color = MovizColors.TextMuted, fontSize = 11.sp)
                                            FilterChip(selected = langFilter == "all", onClick = { langFilter = "all" }, label = { Text("All", fontSize = 11.sp) })
                                            state.languages.forEach { l ->
                                                FilterChip(selected = langFilter == l.id, onClick = { langFilter = l.id }, label = { Text(l.name, fontSize = 11.sp) })
                                            }
                                        }
                                    }
                                    if (isOwnerOrAdmin && distinctAdders.isNotEmpty()) {
                                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("Added By:", color = MovizColors.TextMuted, fontSize = 11.sp)
                                            FilterChip(selected = addedByFilter == "all", onClick = { addedByFilter = "all" }, label = { Text("All", fontSize = 11.sp) })
                                            distinctAdders.forEach { (uid, nm) ->
                                                FilterChip(selected = addedByFilter == uid, onClick = { addedByFilter = uid }, label = { Text(nm, fontSize = 11.sp) })
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Multi-Selection & Bulk Action Bar
                        if (selectionMode) {
                            val selectedItems = roleScopedList.filter { selectedIds.contains(it.id) }
                            Surface(color = MovizColors.Emerald.copy(alpha = 0.10f), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MovizColors.Emerald.copy(0.35f))) {
                                Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("${selectedIds.size} selected", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            TextButton(onClick = {
                                                selectedIds.clear()
                                                selectedIds.addAll(filteredCatalog.map { it.id })
                                            }) { Text("All (${filteredCatalog.size})", fontSize = 11.sp) }
                                            TextButton(
                                                enabled = selectedIds.size >= 2,
                                                onClick = {
                                                    val indices = filteredCatalog.mapIndexedNotNull { idx, c -> if (selectedIds.contains(c.id)) idx else null }
                                                    if (indices.size >= 2) {
                                                        val start = indices.first()
                                                        val end = indices.last()
                                                        for (i in start..end) {
                                                            val cid = filteredCatalog[i].id
                                                            if (!selectedIds.contains(cid)) selectedIds.add(cid)
                                                        }
                                                    }
                                                }
                                            ) { Text("Range Fill", fontSize = 11.sp) }
                                            TextButton(onClick = { selectedIds.clear() }) { Text("Clear", fontSize = 11.sp) }
                                        }
                                    }
                                    if (selectedItems.isNotEmpty()) {
                                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (!isManagerOnly) {
                                                Button(
                                                    onClick = { onBulkUpdateStatus(selectedItems, "published"); selectedIds.clear() },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                                                ) { Text("Publish", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                                Button(
                                                    onClick = { onBulkUpdateStatus(selectedItems, "draft"); selectedIds.clear() },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Amber, contentColor = Color.Black)
                                                ) { Text("Draft", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                                Button(
                                                    onClick = { onBulkUpdateStatus(selectedItems, "selected_content"); selectedIds.clear() },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Blue)
                                                ) { Text("SCO", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                            }
                                            Button(
                                                onClick = { batchEnrichTargets = selectedItems },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Purple)
                                            ) { Text("TMDB Enrich", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                            if (selectedItems.size >= 2 && isOwnerOrAdmin) {
                                                Button(
                                                    onClick = { mergeTargets = selectedItems },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9333EA))
                                                ) { Text("Merge (${selectedItems.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                            }
                                            if (!isManagerOnly) {
                                                Button(
                                                    onClick = { isBulkDeleteConfirmOpen = true },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                                                ) { Text("Delete", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredCatalog, key = { it.id }) { item ->
                            val isSelected = selectedIds.contains(item.id)
                            val missingLabels = remember(item, adminRole) { computeMissingLabels(item, adminRole) }
                            val qualityObj = state.qualities.find { it.id == item.qualityId }
                            val isDup = dupAnalysis.duplicateIds.contains(item.id)
                            val noHub = dupAnalysis.noHubcloudIds.contains(item.id)
                            val allSame = dupAnalysis.allSameLinkIds.contains(item.id)
                            val someSame = dupAnalysis.someSameLinkIds.contains(item.id)
                            var menuExpanded by remember { mutableStateOf(false) }

                            Surface(
                                color = if (isSelected) MovizColors.Emerald.copy(alpha = 0.08f) else MovizColors.BgSurface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, if (isSelected) MovizColors.Emerald else MovizColors.Border),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    if (selectionMode) {
                                        if (isSelected) selectedIds.remove(item.id) else selectedIds.add(item.id)
                                    } else {
                                        editingContent = item
                                    }
                                }
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.Top) {
                                        if (selectionMode) {
                                            Checkbox(
                                                checked = isSelected,
                                                onCheckedChange = { chk -> if (chk) selectedIds.add(item.id) else selectedIds.remove(item.id) },
                                                colors = CheckboxDefaults.colors(checkedColor = MovizColors.Emerald)
                                            )
                                        }
                                        if (item.posterUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = item.posterUrl,
                                                contentDescription = item.title,
                                                modifier = Modifier.size(56.dp, 80.dp).clip(RoundedCornerShape(8.dp)).background(MovizColors.BgElevated),
                                                contentScale = ContentScale.Crop
                                            )
                                            Spacer(Modifier.width(10.dp))
                                        }
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(item.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (!item.secondTitle.isNullOrBlank()) {
                                                Text(item.secondTitle, color = MovizColors.TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text("${item.year} • ${item.type.uppercase()} • #${item.order}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                                StatusBadge(item.status.uppercase(), statusColor(item.status))
                                                if (qualityObj != null) {
                                                    val qCol = parseHexColorSafe(qualityObj.color, MovizColors.Amber)
                                                    StatusBadge(qualityObj.name, qCol)
                                                }
                                            }
                                            if (isOwnerOrAdmin && !item.addedByName.isNullOrBlank() && item.addedByRole !in listOf("owner", "admin")) {
                                                Text("By ${item.addedByName}", color = MovizColors.TextMuted, fontSize = 10.sp)
                                            }
                                        }
                                        Box {
                                            IconButton(onClick = { menuExpanded = true }) {
                                                Icon(Icons.Default.MoreVert, contentDescription = "Actions", tint = MovizColors.TextSecondary)
                                            }
                                            DropdownMenu(
                                                expanded = menuExpanded,
                                                onDismissRequest = { menuExpanded = false },
                                                modifier = Modifier.background(MovizColors.BgSurface)
                                            ) {
                                                DropdownMenuItem(text = { Text("Edit", color = MovizColors.TextPrimary) }, onClick = { menuExpanded = false; editingContent = item })
                                                DropdownMenuItem(text = { Text("Copy Data", color = MovizColors.TextPrimary) }, onClick = {
                                                    menuExpanded = false
                                                    clipboard.setText(AnnotatedString(formatCopyDataText(item, state.genres, state.languages, state.qualities)))
                                                    onShowMessage("Catalog data copied to clipboard")
                                                })
                                                DropdownMenuItem(text = { Text("WhatsApp Share", color = MovizColors.Emerald) }, onClick = { menuExpanded = false; shareTarget = item to "whatsapp" })
                                                DropdownMenuItem(text = { Text("Standard Share", color = MovizColors.TextPrimary) }, onClick = { menuExpanded = false; shareTarget = item to "standard" })
                                                DropdownMenuItem(text = { Text("Telegram Download", color = MovizColors.Blue) }, onClick = { menuExpanded = false; telegramTarget = item })
                                                DropdownMenuItem(text = { Text("Check Links Health", color = MovizColors.TextPrimary) }, onClick = { menuExpanded = false; linkCheckerTarget = item })
                                                if (isOwnerOrAdmin) {
                                                    DropdownMenuItem(text = { Text("Add to Trending", color = MovizColors.Amber) }, onClick = { menuExpanded = false; onAddToSpecialCollection(item.id, "trending") })
                                                    DropdownMenuItem(text = { Text("Add to Newly Added", color = MovizColors.Amber) }, onClick = { menuExpanded = false; onAddToSpecialCollection(item.id, "newly_added") })
                                                    DropdownMenuItem(text = { Text("Push Notification", color = MovizColors.TextPrimary) }, onClick = { menuExpanded = false; pushNotifyTarget = item })
                                                    DropdownMenuItem(text = { Text("Email Release Alert", color = MovizColors.Blue) }, onClick = { menuExpanded = false; emailAlertTarget = item })
                                                    if (isDup) {
                                                        val group = dupAnalysis.groupMap[duplicateGroupKey(item)].orEmpty()
                                                        if (group.size >= 2) {
                                                            DropdownMenuItem(text = { Text("Merge Duplicates (${group.size})", color = MovizColors.Purple) }, onClick = { menuExpanded = false; mergeTargets = group })
                                                        }
                                                    }
                                                }
                                                if (!isManagerOnly || item.addedBy == state.currentAdmin?.uid) {
                                                    DropdownMenuItem(text = { Text("Delete", color = MovizColors.Red) }, onClick = { menuExpanded = false; deletingSingleContent = item })
                                                }
                                            }
                                        }
                                    }

                                    // Duplicate / Missing Info / Quick Quality Badges Row
                                    if (isDup || missingLabels.isNotEmpty() || item.qualityId.isNullOrBlank()) {
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (isDup) {
                                                StatusBadge("DUPLICATE", MovizColors.Red)
                                                if (noHub) StatusBadge("NO HUBCLOUD", MovizColors.Blue)
                                                if (allSame) StatusBadge("ALL SAME LINKS", MovizColors.Purple)
                                                else if (someSame) StatusBadge("SAME LINK", MovizColors.Amber)
                                                if (isOwnerOrAdmin) {
                                                    val group = dupAnalysis.groupMap[duplicateGroupKey(item)].orEmpty()
                                                    if (group.size >= 2) {
                                                        Surface(
                                                            color = MovizColors.Purple.copy(0.2f),
                                                            shape = RoundedCornerShape(6.dp),
                                                            modifier = Modifier.clickable { mergeTargets = group }
                                                        ) {
                                                            Text("Merge Group", color = MovizColors.Purple, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                                        }
                                                    }
                                                }
                                            }
                                            if (item.qualityId.isNullOrBlank()) {
                                                Surface(
                                                    color = MovizColors.Amber.copy(0.18f),
                                                    shape = RoundedCornerShape(6.dp),
                                                    border = BorderStroke(1.dp, MovizColors.Amber.copy(0.45f)),
                                                    modifier = Modifier.clickable { quickQualityTarget = item }
                                                ) {
                                                    Text("+ Set Quality", color = MovizColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                                }
                                            }
                                            missingLabels.take(4).forEach { lbl ->
                                                StatusBadge("Missing: $lbl", MovizColors.Amber)
                                            }
                                            if (missingLabels.size > 4) {
                                                StatusBadge("+${missingLabels.size - 4} more", MovizColors.TextMuted)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> CollectionsTab(
                    state = state,
                    onRefreshCollections = onRefreshCollections,
                    onSaveCollection = onSaveCollection,
                    onMoveCollection = onMoveCollection,
                    onDeleteCollection = onDeleteCollection
                )

                2 -> TaxonomyTab(
                    state = state,
                    onSaveGenre = onSaveGenre,
                    onMoveGenre = onMoveGenre,
                    onDeleteGenre = onDeleteGenre,
                    onSaveLanguage = onSaveLanguage,
                    onMoveLanguage = onMoveLanguage,
                    onDeleteLanguage = onDeleteLanguage,
                    onSaveQuality = onSaveQuality,
                    onMoveQuality = onMoveQuality,
                    onDeleteQuality = onDeleteQuality
                )
            }
        }
    }

    // ==================== DIALOGS & MODALS ====================

    editingContent?.let { item ->
        ContentEditorDialog(
            initial = item,
            state = state,
            onDismiss = { editingContent = null },
            onSave = { updated, notify, addTrending, addNewly ->
                onSaveContent(updated, notify, addTrending, addNewly) {
                    editingContent = null
                }
            },
            onSearchTmdb = onSearchTmdb,
            onFetchTmdbDetails = onFetchTmdbDetails,
            onClearTmdb = onClearTmdb,
            onFetchImdb = onFetchImdb,
            onSearchYoutube = onSearchYoutube,
            onShortenUrl = onShortenUrl,
            onExtractLinks = onExtractLinks,
            onExtractDirectSize = onExtractDirectSize,
            onClearExtracted = onClearExtracted
        )
    }

    deletingSingleContent?.let { item ->
        AlertDialog(
            onDismissRequest = { deletingSingleContent = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Delete Content", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Permanently delete \"${item.title} (${item.year})\" from Firestore?", color = MovizColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteContent(item)
                        deletingSingleContent = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { deletingSingleContent = null }) { Text("Cancel") } }
        )
    }

    if (isBulkDeleteConfirmOpen) {
        val selectedItems = roleScopedList.filter { selectedIds.contains(it.id) }
        AlertDialog(
            onDismissRequest = { isBulkDeleteConfirmOpen = false },
            containerColor = MovizColors.BgSurface,
            title = { Text("Bulk Delete (${selectedItems.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Permanently delete ${selectedItems.size} selected catalog item(s)?", color = MovizColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onBulkDeleteContents(selectedItems)
                        selectedIds.clear()
                        selectionMode = false
                        isBulkDeleteConfirmOpen = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Delete All", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { isBulkDeleteConfirmOpen = false }) { Text("Cancel") } }
        )
    }

    quickQualityTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { quickQualityTarget = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Set Quality • ${target.title}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            text = {
                Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.qualities.forEach { q ->
                        val qColor = parseHexColorSafe(q.color, MovizColors.Amber)
                        Surface(
                            color = MovizColors.BgElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, qColor.copy(0.4f)),
                            modifier = Modifier.fillMaxWidth().clickable {
                                onQuickUpdateQuality(target, q.id)
                                quickQualityTarget = null
                            }
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(qColor))
                                Text(q.name, color = MovizColors.TextPrimary, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { quickQualityTarget = null }) { Text("Cancel") } }
        )
    }

    if (isAdjustOrdersOpen) {
        AdjustContentsDialog(
            contentList = roleScopedList,
            qualities = state.qualities,
            onDismiss = { isAdjustOrdersOpen = false },
            onSaveOrders = onSaveOrderAdjustments
        )
    }

    mergeTargets?.let { targets ->
        MergeContentDialog(
            itemsToMerge = targets,
            onDismiss = { mergeTargets = null },
            onConfirmMerge = { list, finalTitle, finalYear, done ->
                onMergeContents(list, finalTitle, finalYear) {
                    selectedIds.clear()
                    done()
                }
            }
        )
    }

    telegramTarget?.let { target ->
        TelegramDownloadDialog(
            content = target,
            onResolveTelegram = onResolveTelegram,
            onDismiss = { telegramTarget = null }
        )
    }

    shareTarget?.let { (target, mode) ->
        ContentShareDialog(
            content = target,
            initialMode = mode,
            onPrepareShare = onPrepareShareText,
            onDismiss = { shareTarget = null }
        )
    }

    emailAlertTarget?.let { target ->
        ContentEmailAlertDialog(
            content = target,
            onSendEmailAlert = onSendEmailAlert,
            onDismiss = { emailAlertTarget = null }
        )
    }

    pushNotifyTarget?.let { target ->
        ContentPushNotifyDialog(
            content = target,
            onSendPush = { t, b, poster, cid, ctype ->
                onSendPushNotification(t, b, "all", emptyList(), poster, cid, ctype, null, null, true, false)
            },
            onDismiss = { pushNotifyTarget = null }
        )
    }

    linkCheckerTarget?.let { target ->
        SingleContentLinkCheckerDialog(
            content = target,
            onCheckUrlsHealth = onCheckUrlsHealth,
            onDismiss = { linkCheckerTarget = null }
        )
    }

    if (isQualityAlertsOpen) {
        QualityUpgradeAlertsDialog(
            contentList = roleScopedList,
            qualities = state.qualities,
            onEditContent = { c -> editingContent = c },
            onDismiss = { isQualityAlertsOpen = false }
        )
    }

    if (isGithubSyncOpen) {
        GithubSyncDialog(
            onTriggerGithubExport = onTriggerGithubExport,
            onDismiss = { isGithubSyncOpen = false }
        )
    }

    batchEnrichTargets?.let { targets ->
        BatchTmdbEnrichDialog(
            items = targets,
            onStartEnrich = onBatchEnrichTmdb,
            onDismiss = {
                batchEnrichTargets = null
                selectedIds.clear()
            }
        )
    }
}

// ==================== COLLECTIONS TAB ====================

@Composable
private fun CollectionsTab(
    state: AdminUiState,
    onRefreshCollections: () -> Unit,
    onSaveCollection: (AppCollection) -> Unit,
    onMoveCollection: (String, Boolean) -> Unit,
    onDeleteCollection: (String) -> Unit
) {
    var editingMetaCol by remember { mutableStateOf<AppCollection?>(null) }
    var managingItemsCol by remember { mutableStateOf<AppCollection?>(null) }
    var deletingCol by remember { mutableStateOf<AppCollection?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("App Collections (${state.collections.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(onClick = onRefreshCollections) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh Collections", tint = MovizColors.TextSecondary)
                }
                Button(
                    onClick = { editingMetaCol = AppCollection(order = state.collections.size + 1) },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Collection", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(state.collections, key = { it.id }) { col ->
                Surface(color = MovizColors.BgSurface, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MovizColors.Border)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(col.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                if (!col.description.isNullOrBlank()) {
                                    Text(col.description, color = MovizColors.TextSecondary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                Text("${col.contentIds.size} ordered item(s) • Order #${col.order}", color = MovizColors.TextMuted, fontSize = 11.sp)
                            }
                            IconButton(onClick = { onMoveCollection(col.id, true) }) { Icon(Icons.Default.ArrowUpward, contentDescription = "Up", tint = MovizColors.TextSecondary) }
                            IconButton(onClick = { onMoveCollection(col.id, false) }) { Icon(Icons.Default.ArrowDownward, contentDescription = "Down", tint = MovizColors.TextSecondary) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { editingMetaCol = col }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Edit", fontSize = 11.sp)
                            }
                            OutlinedButton(onClick = { managingItemsCol = col }, modifier = Modifier.weight(1.2f)) {
                                Icon(Icons.Default.ListAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Manage Items", fontSize = 11.sp)
                            }
                            IconButton(onClick = { deletingCol = col }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red)
                            }
                        }
                    }
                }
            }
        }
    }

    editingMetaCol?.let { col ->
        var title by remember { mutableStateOf(col.title) }
        var desc by remember { mutableStateOf(col.description.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editingMetaCol = null },
            containerColor = MovizColors.BgSurface,
            title = { Text(if (col.id.isBlank()) "Create Collection" else "Edit Collection", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EditorField("Collection Title", title) { title = it }
                    EditorField("Description (optional)", desc, singleLine = false) { desc = it }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCollection(col.copy(title = title.trim(), description = desc.trim().ifBlank { null }))
                        editingMetaCol = null
                    },
                    enabled = title.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editingMetaCol = null }) { Text("Cancel") } }
        )
    }

    managingItemsCol?.let { col ->
        OrderedCollectionItemsDialog(
            collection = col,
            allContent = state.contentList,
            onDismiss = { managingItemsCol = null },
            onSave = { updatedIds ->
                onSaveCollection(col.copy(contentIds = updatedIds))
                managingItemsCol = null
            }
        )
    }

    deletingCol?.let { col ->
        AlertDialog(
            onDismissRequest = { deletingCol = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Delete Collection", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Delete collection \"${col.title}\"?", color = MovizColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCollection(col.id)
                        deletingCol = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { deletingCol = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun OrderedCollectionItemsDialog(
    collection: AppCollection,
    allContent: List<ContentItem>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    val isPrependCollection = collection.title.equals("Trending", ignoreCase = true) ||
        collection.title.equals("Newly Added", ignoreCase = true)
    val orderedIds = remember(collection.id) { mutableStateListOf<String>().apply { addAll(collection.contentIds) } }
    var search by remember { mutableStateOf("") }
    val contentById = remember(allContent) { allContent.associateBy { it.id } }

    val availableToAdd = remember(allContent, orderedIds.toList(), search) {
        val q = search.trim().lowercase(Locale.US)
        allContent.filter { item ->
            !orderedIds.contains(item.id) && (
                q.isBlank() ||
                    item.title.lowercase(Locale.US).contains(q) ||
                    (item.secondTitle ?: "").lowercase(Locale.US).contains(q) ||
                    item.year.toString().contains(q) ||
                    item.type.lowercase(Locale.US).contains(q)
                )
        }.take(60)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MovizColors.BgSurface,
        title = {
            Column {
                Text("Manage \"${collection.title}\"", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    if (isPrependCollection) "New additions auto-prepend to #1" else "Ordered list (${orderedIds.size} items)",
                    color = MovizColors.Emerald,
                    fontSize = 11.sp
                )
            }
        },
        text = {
            Column(modifier = Modifier.heightIn(max = 500.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Current Items (${orderedIds.size})", color = MovizColors.TextSecondary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    if (orderedIds.isNotEmpty()) {
                        TextButton(onClick = { orderedIds.clear() }) {
                            Text("Clear All", color = MovizColors.Red, fontSize = 11.sp)
                        }
                    }
                }
                LazyColumn(modifier = Modifier.heightIn(max = 190.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    itemsIndexed(orderedIds, key = { idx, id -> "${id}_$idx" }) { idx, cid ->
                        val item = contentById[cid]
                        Surface(color = MovizColors.BgElevated, shape = RoundedCornerShape(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("#${idx + 1}", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.width(28.dp))
                                Text(item?.title ?: cid, color = MovizColors.TextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                IconButton(
                                    onClick = {
                                        if (idx > 0) {
                                            val tmp = orderedIds[idx - 1]
                                            orderedIds[idx - 1] = orderedIds[idx]
                                            orderedIds[idx] = tmp
                                        }
                                    },
                                    modifier = Modifier.size(26.dp)
                                ) { Icon(Icons.Default.ArrowUpward, contentDescription = null, modifier = Modifier.size(15.dp), tint = MovizColors.TextSecondary) }
                                IconButton(
                                    onClick = {
                                        if (idx < orderedIds.lastIndex) {
                                            val tmp = orderedIds[idx + 1]
                                            orderedIds[idx + 1] = orderedIds[idx]
                                            orderedIds[idx] = tmp
                                        }
                                    },
                                    modifier = Modifier.size(26.dp)
                                ) { Icon(Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(15.dp), tint = MovizColors.TextSecondary) }
                                IconButton(onClick = { orderedIds.removeAt(idx) }, modifier = Modifier.size(26.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(15.dp), tint = MovizColors.Red)
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = MovizColors.Border)
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search catalog to add...", fontSize = 12.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MovizColors.Emerald,
                        unfocusedBorderColor = MovizColors.Border,
                        focusedTextColor = MovizColors.TextPrimary,
                        unfocusedTextColor = MovizColors.TextPrimary
                    )
                )
                LazyColumn(modifier = Modifier.heightIn(max = 170.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(availableToAdd, key = { it.id }) { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (isPrependCollection) orderedIds.add(0, item.id) else orderedIds.add(item.id)
                            }.padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("${item.title} (${item.year})", color = MovizColors.TextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.type.uppercase(), color = MovizColors.TextMuted, fontSize = 10.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(orderedIds.toList()) },
                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
            ) { Text("Save (${orderedIds.size})", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// ==================== TAXONOMY TAB ====================

@Composable
private fun TaxonomyTab(
    state: AdminUiState,
    onSaveGenre: (String?, String) -> Unit,
    onMoveGenre: (String, Boolean) -> Unit,
    onDeleteGenre: (String) -> Unit,
    onSaveLanguage: (String?, String) -> Unit,
    onMoveLanguage: (String, Boolean) -> Unit,
    onDeleteLanguage: (String) -> Unit,
    onSaveQuality: (String?, String, String?) -> Unit,
    onMoveQuality: (String, Boolean) -> Unit,
    onDeleteQuality: (String) -> Unit
) {
    var editingDialog by remember { mutableStateOf<TaxonomyDialogState?>(null) }
    var deletingConfirm by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) } // label, name, action

    var genreQuery by remember { mutableStateOf("") }
    var langQuery by remember { mutableStateOf("") }
    var qualQuery by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Genres
        TaxonomySectionCard(
            title = "Genres (${state.genres.size})",
            searchQuery = genreQuery,
            onSearchChange = { genreQuery = it },
            onAddClick = { editingDialog = TaxonomyDialogState("genre", null, "", null) }
        ) {
            state.genres.filter { it.name.contains(genreQuery, ignoreCase = true) }.forEach { g ->
                TaxonomyRowItem(
                    name = g.name,
                    order = g.order,
                    colorHex = null,
                    onMoveUp = { onMoveGenre(g.id, true) },
                    onMoveDown = { onMoveGenre(g.id, false) },
                    onEdit = { editingDialog = TaxonomyDialogState("genre", g.id, g.name, null) },
                    onDelete = { deletingConfirm = Triple("Genre", g.name) { onDeleteGenre(g.id) } }
                )
            }
        }

        // Languages
        TaxonomySectionCard(
            title = "Languages (${state.languages.size})",
            searchQuery = langQuery,
            onSearchChange = { langQuery = it },
            onAddClick = { editingDialog = TaxonomyDialogState("language", null, "", null) }
        ) {
            state.languages.filter { it.name.contains(langQuery, ignoreCase = true) }.forEach { l ->
                TaxonomyRowItem(
                    name = l.name,
                    order = l.order,
                    colorHex = null,
                    onMoveUp = { onMoveLanguage(l.id, true) },
                    onMoveDown = { onMoveLanguage(l.id, false) },
                    onEdit = { editingDialog = TaxonomyDialogState("language", l.id, l.name, null) },
                    onDelete = { deletingConfirm = Triple("Language", l.name) { onDeleteLanguage(l.id) } }
                )
            }
        }

        // Qualities
        TaxonomySectionCard(
            title = "Print Qualities (${state.qualities.size})",
            searchQuery = qualQuery,
            onSearchChange = { qualQuery = it },
            onAddClick = { editingDialog = TaxonomyDialogState("quality", null, "", "#10B981") }
        ) {
            state.qualities.filter { it.name.contains(qualQuery, ignoreCase = true) }.forEach { q ->
                TaxonomyRowItem(
                    name = q.name,
                    order = q.order,
                    colorHex = q.color,
                    onMoveUp = { onMoveQuality(q.id, true) },
                    onMoveDown = { onMoveQuality(q.id, false) },
                    onEdit = { editingDialog = TaxonomyDialogState("quality", q.id, q.name, q.color ?: "#10B981") },
                    onDelete = { deletingConfirm = Triple("Quality", q.name) { onDeleteQuality(q.id) } }
                )
            }
        }
        Spacer(Modifier.height(40.dp))
    }

    editingDialog?.let { dlg ->
        var name by remember(dlg) { mutableStateOf(dlg.initialName) }
        var colorHex by remember(dlg) { mutableStateOf(dlg.initialColor ?: "#10B981") }
        val presetColors = listOf("#10B981", "#3B82F6", "#F59E0B", "#EF4444", "#8B5CF6", "#EC4899", "#14B8A6")

        AlertDialog(
            onDismissRequest = { editingDialog = null },
            containerColor = MovizColors.BgSurface,
            title = {
                Text(
                    "${if (dlg.id == null) "Add" else "Edit"} ${dlg.kind.replaceFirstChar { it.titlecase(Locale.US) }}",
                    color = MovizColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    EditorField("Name", name) { name = it }
                    if (dlg.kind == "quality") {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(modifier = Modifier.size(28.dp).clip(CircleShape).background(parseHexColorSafe(colorHex, MovizColors.Emerald)))
                            Box(Modifier.weight(1f)) { EditorField("Badge Hex Color (#10B981)", colorHex) { colorHex = it } }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            presetColors.forEach { hex ->
                                Box(
                                    modifier = Modifier.size(24.dp).clip(CircleShape)
                                        .background(parseHexColorSafe(hex))
                                        .clickable { colorHex = hex }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when (dlg.kind) {
                            "genre" -> onSaveGenre(dlg.id, name)
                            "language" -> onSaveLanguage(dlg.id, name)
                            "quality" -> onSaveQuality(dlg.id, name, colorHex)
                        }
                        editingDialog = null
                    },
                    enabled = name.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editingDialog = null }) { Text("Cancel") } }
        )
    }

    deletingConfirm?.let { (kind, name, action) ->
        AlertDialog(
            onDismissRequest = { deletingConfirm = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Delete $kind", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to delete \"$name\"?", color = MovizColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        action()
                        deletingConfirm = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { deletingConfirm = null }) { Text("Cancel") } }
        )
    }
}

private data class TaxonomyDialogState(
    val kind: String,
    val id: String?,
    val initialName: String,
    val initialColor: String?
)

@Composable
private fun TaxonomySectionCard(
    title: String,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onAddClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(color = MovizColors.BgSurface, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MovizColors.Border)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Button(
                    onClick = onAddClick,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Filter...", fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp), tint = MovizColors.TextMuted) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MovizColors.Emerald,
                    unfocusedBorderColor = MovizColors.Border,
                    focusedTextColor = MovizColors.TextPrimary,
                    unfocusedTextColor = MovizColors.TextPrimary
                )
            )
            content()
        }
    }
}

@Composable
private fun TaxonomyRowItem(
    name: String,
    order: Int,
    colorHex: String?,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(color = MovizColors.BgElevated, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, MovizColors.Border)) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!colorHex.isNullOrBlank()) {
                Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(parseHexColorSafe(colorHex)))
                Spacer(Modifier.width(8.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(name, color = MovizColors.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                Text("#$order${colorHex?.let { " • $it" }.orEmpty()}", color = MovizColors.TextMuted, fontSize = 10.sp)
            }
            IconButton(onClick = onMoveUp, modifier = Modifier.size(30.dp)) { Icon(Icons.Default.ArrowUpward, contentDescription = "Up", tint = MovizColors.TextSecondary, modifier = Modifier.size(16.dp)) }
            IconButton(onClick = onMoveDown, modifier = Modifier.size(30.dp)) { Icon(Icons.Default.ArrowDownward, contentDescription = "Down", tint = MovizColors.TextSecondary, modifier = Modifier.size(16.dp)) }
            IconButton(onClick = onEdit, modifier = Modifier.size(30.dp)) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MovizColors.Emerald, modifier = Modifier.size(16.dp)) }
            IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red, modifier = Modifier.size(16.dp)) }
        }
    }
}
