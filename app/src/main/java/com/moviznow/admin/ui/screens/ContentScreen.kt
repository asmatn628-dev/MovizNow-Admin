package com.moviznow.admin.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TrendingUp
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.moviznow.admin.ui.components.DragHandleButton
import com.moviznow.admin.ui.components.draggableReorderItem
import coil.request.ImageRequest
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.AppCollection
import com.moviznow.admin.data.model.BatchMediaPreferences
import com.moviznow.admin.data.model.BatchReviewItem
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.DomainSettings
import com.moviznow.admin.data.model.Episode
import com.moviznow.admin.data.model.LinkCheckResult
import com.moviznow.admin.data.model.Quality
import com.moviznow.admin.data.model.Season
import com.moviznow.admin.data.model.SharePrepResult
import com.moviznow.admin.data.model.TmdbSearchResult
import com.moviznow.admin.data.model.UpgradeCandidate
import com.moviznow.admin.ui.components.AdjustContentsDialog
import com.moviznow.admin.ui.components.BatchFetchDialog
import com.moviznow.admin.ui.components.BatchReviewDialog
import com.moviznow.admin.ui.components.ContentFormDialog
import com.moviznow.admin.ui.components.ContentShareDialog
import com.moviznow.admin.ui.components.DomainSettingsDialog
import com.moviznow.admin.ui.components.GitHubExportDialog
import com.moviznow.admin.ui.components.LinkCheckerModalDialog
import com.moviznow.admin.ui.components.LoadingButton
import com.moviznow.admin.ui.components.LoadingOutlinedButton
import com.moviznow.admin.ui.components.ManageTaxonomyDialog
import com.moviznow.admin.ui.components.MergeDuplicatesDialog
import com.moviznow.admin.ui.components.QualityUpgradeAlertsDialog
import com.moviznow.admin.ui.components.SelectableAlertDialog
import com.moviznow.admin.ui.components.SelectableDialog
import com.moviznow.admin.ui.components.TelegramDownloadModal
import com.moviznow.admin.ui.theme.MiniPillBadge
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.getOttBadgeStyle
import com.moviznow.admin.ui.theme.getQualityPillColors
import com.moviznow.admin.ui.theme.parseHexColorOrDefault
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
    onMergeContents: (Set<String>, String?, Int?) -> Unit,
    onMergeSpecificDuplicate: (ContentItem) -> Unit = {},
    onUpdateQuickQuality: (ContentItem, String?) -> Unit = { _, _ -> },
    onAddContentToCollection: (String, String) -> Unit = { _, _ -> },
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
    onCancelCatalogLoad: () -> Unit = {},
    onFetchMDriveSubEpisodes: (String) -> Unit = {},
    onOpenBatchReview: () -> Unit,
    onDismissBatchReview: () -> Unit,
    onUpdateBatchReviewItem: (BatchReviewItem) -> Unit,
    onRemoveBatchReviewItem: (String) -> Unit = {},
    onAddExtraBatchReviewQuery: (String) -> Unit = {},
    onCommitBatchReview: () -> Unit,
    onSaveDomainSettings: (DomainSettings, () -> Unit) -> Unit,
    onUpdateBatchMediaPrefs: (BatchMediaPreferences, () -> Unit) -> Unit,
    onStartBatchFetch: (List<ContentItem>) -> Unit,
    onScanUpgrades: (Boolean) -> Unit,
    onRescanSingleUpgrade: (ContentItem) -> Unit = {},
    onToggleUpgradeSelection: (String) -> Unit,
    onApplyUpgrades: () -> Unit,
    onAddUpgradeAsNew: (UpgradeCandidate) -> Unit = {},
    onAddAllUpgradesAsNew: () -> Unit = {},
    onPrepareShare: (ContentItem, Int?, (List<Pair<String, String>>) -> Unit) -> Unit,
    onPrepareShareMultiSeason: (ContentItem, Set<Int>, Boolean, (String, Map<String, String>) -> Unit) -> Unit = { _, _, _, _ -> },
    onSendContentPushAlert: (ContentItem) -> Unit,
    onSendContentEmailAlertCustom: (ContentItem, String?, Boolean) -> Unit = { _, _, _ -> },
    onResolveTelegramLink: (String) -> Unit = {},
    onClearTelegramResult: () -> Unit = {},
    onTriggerGitHubExport: () -> Unit,
    onSaveGenre: (String?, String) -> Unit,
    onDeleteGenre: (String) -> Unit,
    onSaveLanguage: (String?, String) -> Unit,
    onDeleteLanguage: (String) -> Unit,
    onSaveQuality: (String?, String, String?) -> Unit,
    onDeleteQuality: (String) -> Unit,
    onSaveCollection: (AppCollection) -> Unit,
    onMoveCollection: (String, Boolean) -> Unit,
    onDeleteCollection: (String) -> Unit,
    onRefreshCatalogDelta: (Boolean) -> Unit = {},
    onSyncPendingContent: () -> Unit = {},
    onOpenContentSyncTargets: () -> Unit = {},
    onDiscardPendingContent: () -> Unit = {},
    onOpenPendingReview: () -> Unit = {},
    onFetchYoutubeTitle: (String, (String) -> Unit) -> Unit = { _, _ -> },
    onRetryUrls: (List<String>, ContentItem?) -> Unit = { _, _ -> },
    onSaveContentWithCollections: (ContentItem, Boolean, Boolean, Boolean, () -> Unit) -> Unit = { c, n, _, _, cb -> onSaveContent(c, n, cb) },
    onSearchTmdbRanked: (String, String, Int?, String?) -> Unit = { q, t, _, _ -> onSearchTmdb(q, t) },
    onMasterFetchByImdbTyped: (String, String?, (TmdbSearchResult, List<Season>) -> Unit) -> Unit = { id, _, cb -> onMasterFetchByImdb(id, cb) },
    onPrepareShareRich: ((ContentItem, Set<Int>, Boolean, Boolean, (SharePrepResult) -> Unit) -> Unit)? = null,
    onClearLinkCheckerResults: () -> Unit = {},
    onBatchFetchLinks: (List<ContentItem>) -> Unit = {},
    onMoveGenre: (String, Boolean) -> Unit = { _, _ -> },
    onSetGenreOrder: (String, Int) -> Unit = { _, _ -> },
    onMoveLanguage: (String, Boolean) -> Unit = { _, _ -> },
    onSetLanguageOrder: (String, Int) -> Unit = { _, _ -> },
    onMoveQuality: (String, Boolean) -> Unit = { _, _ -> },
    onSetQualityOrder: (String, Int) -> Unit = { _, _ -> },
    onSetCollectionOrder: (String, Int) -> Unit = { _, _ -> },
    onSendContentPushRich: (ContentItem, String?, String?, String, Boolean, (Boolean, String) -> Unit) -> Unit = { c, _, _, _, _, cb ->
        onSendContentPushAlert(c)
        cb(true, "Push dispatched")
    },
    onSendContentEmailRich: (ContentItem, String?, Boolean, String?, (Boolean, String) -> Unit) -> Unit = { c, d, a, _, cb ->
        onSendContentEmailAlertCustom(c, d, a)
        cb(true, "Email dispatched")
    }
) {
    val context = LocalContext.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var filterType by remember { mutableStateOf("all") } // all | movie | series
    var filterStatus by remember { mutableStateOf("all") } // all | published | draft | selected_content | upcoming | missing_media
    var missingFilter by remember { mutableStateOf("none") }
    var missingThisOneOnly by remember { mutableStateOf(false) }
    var showDuplicatesOnly by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf("default") } // default | reverse | newest | oldest
    var showAdvancedFilters by remember { mutableStateOf(false) }
    var yearFilter by remember { mutableStateOf("") }
    var genreFilter by remember { mutableStateOf("") }
    var languageFilter by remember { mutableStateOf("") }
    var qualityFilter by remember { mutableStateOf("") }
    var addedByFilter by remember { mutableStateOf("") }
    var visibleLimit by remember { mutableIntStateOf(50) }

    // Modal state holder isolated from ContentScreen list composition
    val modals = remember { ContentModalHolder() }

    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var showSelectionTools by remember { mutableStateOf(false) }
    var rangeFromInput by remember { mutableStateOf("1") }
    var rangeToInput by remember { mutableStateOf("20") }

    fun openCheckLinksForItem(item: ContentItem, selectedSeasons: Set<Int>? = null) {
        modals.openCheckLinksForItem(item, selectedSeasons)
    }

    val genresMap = remember(state.genres) { state.genres.associate { it.id to it.name } }
    val langsMap = remember(state.languages) { state.languages.associate { it.id to it.name } }
    val qualsMap = remember(state.qualities) { state.qualities.associate { it.id to it.name } }
    val qualObjMap = remember(state.qualities) { state.qualities.associateBy { it.id } }
    val trendingIds = remember(state.collections) {
        state.collections.firstOrNull { it.title.equals("Trending", ignoreCase = true) }?.contentIds?.toSet().orEmpty()
    }
    val newlyAddedIds = remember(state.collections) {
        state.collections.firstOrNull { it.title.equals("Newly Added", ignoreCase = true) }?.contentIds?.toSet().orEmpty()
    }

    val uniqueYears = remember(state.contentList) {
        state.contentList.map { it.year }.filter { it > 1900 }.distinct().sortedDescending()
    }
    val uniqueAddedByNames = remember(state.contentList) {
        state.contentList.mapNotNull { it.addedByName?.takeIf { n -> n.isNotBlank() } }.distinct().sorted()
    }
    val isPrivilegedAdmin = state.currentAdmin?.role in setOf("admin", "owner", "super_admin")

    LaunchedEffect(
        searchQuery, filterType, filterStatus, missingFilter, missingThisOneOnly, showDuplicatesOnly,
        sortMode, yearFilter, genreFilter, languageFilter, qualityFilter, addedByFilter
    ) {
        visibleLimit = 50
    }

    val duplicateKeysSet = remember(state.contentList) {
        state.contentList.groupBy { ChunkCodec.getDuplicateKey(it) }
            .filter { it.value.size > 1 }
            .keys
    }

    val liveSearchSuggestions = remember(searchQuery, state.contentList) {
        val q = searchQuery.trim().lowercase()
        if (q.length < 2) emptyList()
        else state.contentList.filter {
            it.title.lowercase().contains(q) ||
                (it.secondTitle?.lowercase()?.contains(q) == true) ||
                it.year.toString().contains(q)
        }.take(5)
    }

    val hasActiveFilters = searchQuery.isNotBlank() || filterType != "all" || filterStatus != "all" ||
        missingFilter != "none" || showDuplicatesOnly || yearFilter.isNotBlank() || genreFilter.isNotBlank() ||
        languageFilter.isNotBlank() || qualityFilter.isNotBlank() || addedByFilter.isNotBlank()

    val filteredCatalog = remember(
        state.contentList, searchQuery, filterType, filterStatus, missingFilter, missingThisOneOnly,
        showDuplicatesOnly, sortMode, duplicateKeysSet, yearFilter, genreFilter,
        languageFilter, qualityFilter, addedByFilter
    ) {
        val q = searchQuery.trim().lowercase()
        val yTarget = yearFilter.toIntOrNull()
        val base = state.contentList.filter { item ->
            val matchesType = when (filterType) {
                "movie" -> item.type == "movie"
                "series" -> item.type == "series"
                else -> true
            }
            val matchesStatus = when (filterStatus) {
                "published" -> item.status == "published"
                "draft" -> item.status == "draft"
                "selected_content" -> item.status == "selected_content"
                "upcoming" -> item.isUpcoming
                "missing_media" -> item.posterUrl.isBlank() || item.description.isBlank() || item.backdropUrl.isNullOrBlank()
                else -> true
            }
            val matchesMissing = ChunkCodec.matchesMissingFilter(item, missingFilter, missingThisOneOnly)
            val matchesDup = !showDuplicatesOnly || duplicateKeysSet.contains(ChunkCodec.getDuplicateKey(item))
            val matchesYear = yTarget == null || item.year == yTarget
            val matchesGenre = genreFilter.isBlank() || item.genreIds.contains(genreFilter)
            val matchesLang = languageFilter.isBlank() || item.languageIds.contains(languageFilter)
            val matchesQual = qualityFilter.isBlank() || item.qualityId == qualityFilter
            val matchesAddedBy = addedByFilter.isBlank() || item.addedByName == addedByFilter
            val matchesQ = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                (item.secondTitle?.lowercase()?.contains(q) == true) ||
                item.year.toString().contains(q) ||
                (item.imdbLink?.lowercase()?.contains(q) == true)
            matchesType && matchesStatus && matchesMissing && matchesDup && matchesYear &&
                matchesGenre && matchesLang && matchesQual && matchesAddedBy && matchesQ
        }
        ChunkCodec.sortAndGroupContentList(base, sortMode, showDuplicatesOnly, searchQuery)
    }

    Scaffold(
        containerColor = MovizColors.BgPrimary,
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = { modals.editingContent = ContentItem() },
                    containerColor = MovizColors.Emerald,
                    contentColor = Color(0xFF022C22)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Content")
                }
            }
        }
    ) { innerPadding ->
        val tabsBar: @Composable () -> Unit = {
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
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> {
                    val visibleCatalog = remember(filteredCatalog, visibleLimit) {
                        filteredCatalog.take(visibleLimit)
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item(key = "catalog_header") {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                tabsBar()

                                // Web-Parity Content Tools Bar
                                Row(
                                    modifier = Modifier
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { modals.editingContent = ContentItem() },
                                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(" Add Content", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            modals.linkCheckerTargetItem = null
                                            modals.linkCheckerSeasonNum = null
                                            modals.linkCheckerInitQuery = null
                                            modals.linkCheckerInitMode = "urls"
                                            modals.linkCheckerAutoInspect = false
                                            modals.linkCheckerAutoWaterfall = false
                                            modals.showLinkCheckerModal = true
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.Link, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(15.dp))
                                        Text(" LinkChecker", fontSize = 12.sp, color = MovizColors.Sky)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            modals.batchPreselectedIds = emptySet()
                                            modals.showBatchFetchModal = true
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(15.dp))
                                        Text(" Batch Fetch", fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { modals.showAdjustOrderModal = true },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.SwapVert, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(15.dp))
                                        Text(" Adjust Order", fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { modals.showUpgradeAlertsModal = true },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.Bolt, contentDescription = null, tint = MovizColors.Pink, modifier = Modifier.size(15.dp))
                                        Text(" Upgrades", fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { modals.showMergeDuplicatesModal = true },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.MergeType, contentDescription = null, tint = MovizColors.Purple, modifier = Modifier.size(15.dp))
                                        Text(" Duplicates", fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { modals.telegramTargetTitle = "" },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(15.dp))
                                        Text(" TG DL", fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { modals.showDomainSettingsModal = true },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.Settings, contentDescription = null, tint = MovizColors.TextSecondary, modifier = Modifier.size(15.dp))
                                        Text(" Domains", fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { modals.showGitHubExportModal = true },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, tint = MovizColors.Cyan, modifier = Modifier.size(15.dp))
                                        Text(" Export", fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = onOpenContentSyncTargets,
                                        enabled = !state.isSyncingContent && !state.isSyncingLocalGitHub && !state.isSyncingLocalR2,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.CloudUpload, contentDescription = null, tint = MovizColors.Purple, modifier = Modifier.size(15.dp))
                                        Text(
                                            if (state.isSyncingLocalGitHub || state.isSyncingLocalR2 || state.isSyncingContent) " Syncing..." else " Sync Targets",
                                            fontSize = 12.sp,
                                            color = MovizColors.Purple
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onRefreshCatalogDelta(false) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(15.dp))
                                        Text(" Delta", fontSize = 12.sp, color = MovizColors.Emerald)
                                    }
                                    OutlinedButton(
                                        onClick = { onRefreshCatalogDelta(true) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text("Full Reload", fontSize = 12.sp, color = MovizColors.Amber)
                                    }
                                }

                                val pendingContentTotal = state.pendingContentChangesCount + state.pendingTaxonomyChangesCount
                                if (pendingContentTotal > 0) {
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        color = MovizColors.Amber.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.45f))
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "$pendingContentTotal pending catalog/taxonomy edit(s)",
                                                    color = MovizColors.Amber,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                LoadingButton(
                                                    onClick = onSyncPendingContent,
                                                    isLoading = state.isSyncingContent,
                                                    enabled = !state.isSyncingLocalGitHub && !state.isSyncingLocalR2,
                                                    loadingText = "Syncing...",
                                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Amber, contentColor = Color(0xFF451A03)),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                                ) {
                                                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Text(" Sync Now", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                }
                                            }
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = onOpenContentSyncTargets,
                                                    enabled = !state.isSyncingContent && !state.isSyncingLocalGitHub && !state.isSyncingLocalR2,
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                                ) {
                                                    Text("GitHub / R2 / All", fontSize = 11.sp, color = MovizColors.Sky)
                                                }
                                                OutlinedButton(onClick = onOpenPendingReview, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                                                    Text("Review Queue", fontSize = 11.sp, color = MovizColors.TextPrimary)
                                                }
                                                TextButton(
                                                    onClick = onDiscardPendingContent,
                                                    enabled = !state.isSyncingContent && !state.isSyncingLocalGitHub && !state.isSyncingLocalR2,
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                                ) {
                                                    Text("Discard All", fontSize = 11.sp, color = MovizColors.Red)
                                                }
                                            }
                                        }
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
                                            showSelectionTools = !showSelectionTools
                                        }
                                    ) {
                                        Icon(
                                            Icons.Default.CheckBox,
                                            contentDescription = "Selection Tools",
                                            tint = if (showSelectionTools || selectedIds.isNotEmpty()) MovizColors.Emerald else MovizColors.TextSecondary
                                        )
                                    }
                                }

                                if (liveSearchSuggestions.isNotEmpty()) {
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 2.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        color = MovizColors.BgElevated,
                                        border = BorderStroke(1.dp, MovizColors.Sky.copy(alpha = 0.4f))
                                    ) {
                                        Column(modifier = Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            liveSearchSuggestions.forEach { sug ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            searchQuery = ""
                                                            modals.editingContent = sug
                                                        }
                                                        .padding(4.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    val sugPoster = com.moviznow.admin.data.util.PosterUrlUtils.resolvePosterUrl(sug.posterUrl, sug.id, sug.updatedAt)
                                                    if (sugPoster.isNotBlank()) {
                                                        AsyncImage(
                                                            model = sugPoster,
                                                            contentDescription = sug.title,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier
                                                                .width(26.dp)
                                                                .height(36.dp)
                                                                .clip(RoundedCornerShape(4.dp))
                                                        )
                                                    }
                                                    Text(
                                                        "${sug.title} (${sug.year})",
                                                        color = MovizColors.TextPrimary,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.weight(1f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    StatusBadge(text = sug.type.uppercase(), color = MovizColors.Sky)
                                                }
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${filteredCatalog.size} item(s) matching",
                                        color = MovizColors.TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        FilterChip(
                                            selected = showAdvancedFilters,
                                            onClick = { showAdvancedFilters = !showAdvancedFilters },
                                            label = { Text("Filters", fontSize = 10.sp) }
                                        )
                                        if (hasActiveFilters) {
                                            TextButton(
                                                onClick = {
                                                    searchQuery = ""
                                                    filterType = "all"
                                                    filterStatus = "all"
                                                    missingFilter = "none"
                                                    missingThisOneOnly = false
                                                    showDuplicatesOnly = false
                                                    yearFilter = ""
                                                    genreFilter = ""
                                                    languageFilter = ""
                                                    qualityFilter = ""
                                                    addedByFilter = ""
                                                },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                                modifier = Modifier.height(26.dp)
                                            ) {
                                                Text("Clear Filters", fontSize = 10.sp, color = MovizColors.Red)
                                            }
                                        }
                                    }
                                }

                                if (showAdvancedFilters) {
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        color = MovizColors.BgElevated,
                                        border = BorderStroke(1.dp, MovizColors.Border)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (uniqueYears.isNotEmpty()) {
                                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Text("Year:", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                    FilterChip(selected = yearFilter.isBlank(), onClick = { yearFilter = "" }, label = { Text("All", fontSize = 10.sp) })
                                                    uniqueYears.take(15).forEach { y ->
                                                        val ys = y.toString()
                                                        FilterChip(selected = yearFilter == ys, onClick = { yearFilter = if (yearFilter == ys) "" else ys }, label = { Text(ys, fontSize = 10.sp) })
                                                    }
                                                }
                                            }
                                            if (state.genres.isNotEmpty()) {
                                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Text("Genre:", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                    FilterChip(selected = genreFilter.isBlank(), onClick = { genreFilter = "" }, label = { Text("All", fontSize = 10.sp) })
                                                    state.genres.forEach { g ->
                                                        FilterChip(selected = genreFilter == g.id, onClick = { genreFilter = if (genreFilter == g.id) "" else g.id }, label = { Text(g.name, fontSize = 10.sp) })
                                                    }
                                                }
                                            }
                                            if (state.languages.isNotEmpty()) {
                                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Text("Lang:", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                    FilterChip(selected = languageFilter.isBlank(), onClick = { languageFilter = "" }, label = { Text("All", fontSize = 10.sp) })
                                                    state.languages.forEach { l ->
                                                        FilterChip(selected = languageFilter == l.id, onClick = { languageFilter = if (languageFilter == l.id) "" else l.id }, label = { Text(l.name, fontSize = 10.sp) })
                                                    }
                                                }
                                            }
                                            if (state.qualities.isNotEmpty()) {
                                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Text("Quality:", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                    FilterChip(selected = qualityFilter.isBlank(), onClick = { qualityFilter = "" }, label = { Text("All", fontSize = 10.sp) })
                                                    state.qualities.forEach { q ->
                                                        FilterChip(selected = qualityFilter == q.id, onClick = { qualityFilter = if (qualityFilter == q.id) "" else q.id }, label = { Text(q.name, fontSize = 10.sp) })
                                                    }
                                                }
                                            }
                                            if (isPrivilegedAdmin && uniqueAddedByNames.isNotEmpty()) {
                                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Text("Added By:", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                    FilterChip(selected = addedByFilter.isBlank(), onClick = { addedByFilter = "" }, label = { Text("All", fontSize = 10.sp) })
                                                    uniqueAddedByNames.forEach { nm ->
                                                        FilterChip(selected = addedByFilter == nm, onClick = { addedByFilter = if (addedByFilter == nm) "" else nm }, label = { Text(nm, fontSize = 10.sp) })
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Always-available Compact Selection & Bulk Actions Bar (Web Parity)
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MovizColors.BgElevated,
                                    border = BorderStroke(1.dp, if (selectedIds.isNotEmpty()) MovizColors.Emerald.copy(alpha = 0.5f) else MovizColors.Border)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val allVisibleSelected = filteredCatalog.isNotEmpty() && filteredCatalog.all { selectedIds.contains(it.id) }
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Checkbox(
                                                    checked = allVisibleSelected,
                                                    onCheckedChange = { checked ->
                                                        selectedIds = if (checked) {
                                                            selectedIds + filteredCatalog.map { it.id }
                                                        } else {
                                                            selectedIds - filteredCatalog.map { it.id }.toSet()
                                                        }
                                                    },
                                                    modifier = Modifier.size(28.dp),
                                                    colors = CheckboxDefaults.colors(checkedColor = MovizColors.Emerald)
                                                )
                                                Text(
                                                    text = if (selectedIds.isNotEmpty()) "${selectedIds.size} selected" else "Select All (${filteredCatalog.size})",
                                                    color = MovizColors.TextPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                                if (selectedIds.size >= 2) {
                                                    TextButton(
                                                        onClick = {
                                                            val indices = filteredCatalog.mapIndexedNotNull { idx, it -> if (selectedIds.contains(it.id)) idx else null }
                                                            if (indices.size >= 2) {
                                                                val minIdx = indices.min()
                                                                val maxIdx = indices.max()
                                                                selectedIds = selectedIds + filteredCatalog.subList(minIdx, maxIdx + 1).map { it.id }
                                                            }
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                                    ) {
                                                        Text("Range Selection", fontSize = 11.sp, color = MovizColors.Sky)
                                                    }
                                                }
                                                if (selectedIds.isNotEmpty()) {
                                                    TextButton(
                                                        onClick = { selectedIds = emptySet() },
                                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                                    ) {
                                                        Text("Clear", fontSize = 11.sp, color = MovizColors.TextSecondary)
                                                    }
                                                }
                                            }
                                        }
                                        if (showSelectionTools) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                OutlinedTextField(
                                                    value = rangeFromInput,
                                                    onValueChange = { rangeFromInput = it.filter { ch -> ch.isDigit() } },
                                                    label = { Text("From #") },
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                    modifier = Modifier.width(74.dp)
                                                )
                                                OutlinedTextField(
                                                    value = rangeToInput,
                                                    onValueChange = { rangeToInput = it.filter { ch -> ch.isDigit() } },
                                                    label = { Text("To #") },
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                    modifier = Modifier.width(74.dp)
                                                )
                                                OutlinedButton(onClick = {
                                                    val start = ((rangeFromInput.toIntOrNull() ?: 1) - 1).coerceAtLeast(0)
                                                    val end = ((rangeToInput.toIntOrNull() ?: filteredCatalog.size) - 1).coerceAtMost(filteredCatalog.lastIndex)
                                                    if (start <= end && filteredCatalog.isNotEmpty()) {
                                                        selectedIds = selectedIds + filteredCatalog.subList(start, end + 1).map { it.id }
                                                    }
                                                }) { Text("Select #", fontSize = 11.sp, color = MovizColors.Sky) }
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
                                                OutlinedButton(onClick = {
                                                    val targets = filteredCatalog.filter { selectedIds.contains(it.id) }
                                                    if (targets.isNotEmpty()) onBatchFetchLinks(targets)
                                                }) {
                                                    Text("Batch Fetch Links (${selectedIds.size})", fontSize = 11.sp, color = MovizColors.Emerald)
                                                }
                                                OutlinedButton(onClick = {
                                                    modals.batchPreselectedIds = selectedIds
                                                    modals.showBatchFetchModal = true
                                                }) {
                                                    Text("Batch Media", fontSize = 11.sp, color = MovizColors.Emerald)
                                                }
                                                OutlinedButton(onClick = {
                                                    val qLines = filteredCatalog.filter { selectedIds.contains(it.id) }
                                                        .joinToString("\n") { "${it.title} (${it.year})" }
                                                    modals.linkCheckerTargetItem = null
                                                    modals.linkCheckerSeasonNum = null
                                                    modals.linkCheckerInitQuery = qLines
                                                    modals.linkCheckerInitMode = "waterfall"
                                                    modals.linkCheckerAutoInspect = false
                                                    modals.linkCheckerAutoWaterfall = true
                                                    modals.showLinkCheckerModal = true
                                                }) {
                                                    Text("Waterfall Links", fontSize = 11.sp, color = MovizColors.Cyan)
                                                }
                                                if (selectedIds.size >= 2) {
                                                    OutlinedButton(onClick = {
                                                        onMergeContents(selectedIds, null, null)
                                                        selectedIds = emptySet()
                                                    }) {
                                                        Text("Merge (${selectedIds.size})", fontSize = 11.sp, color = MovizColors.Purple)
                                                    }
                                                }
                                                OutlinedButton(
                                                    onClick = { modals.showBulkDeleteConfirm = true },
                                                    border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f))
                                                ) {
                                                    Text("Delete (${selectedIds.size})", fontSize = 11.sp, color = MovizColors.Red)
                                                }
                                            }
                                        }
                                    }
                                }

                                // Primary Type + Duplicate + Sort Chips
                                Row(
                                    modifier = Modifier
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Type:", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    listOf(
                                        "all" to "All",
                                        "movie" to "Movies",
                                        "series" to "Series"
                                    ).forEach { (key, label) ->
                                        FilterChip(
                                            selected = filterType == key,
                                            onClick = { filterType = key },
                                            label = { Text(label, fontSize = 11.sp) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MovizColors.Emerald.copy(alpha = 0.2f),
                                                selectedLabelColor = MovizColors.Emerald,
                                                containerColor = MovizColors.BgSurface,
                                                labelColor = MovizColors.TextSecondary
                                            )
                                        )
                                    }
                                    FilterChip(
                                        selected = showDuplicatesOnly,
                                        onClick = { showDuplicatesOnly = !showDuplicatesOnly },
                                        label = { Text("Duplicates (${duplicateKeysSet.size})", fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MovizColors.Purple.copy(alpha = 0.22f),
                                            selectedLabelColor = MovizColors.Purple
                                        )
                                    )
                                    listOf("default" to "Default", "reverse" to "Reverse", "newest" to "Newest", "oldest" to "Oldest").forEach { (k, lbl) ->
                                        FilterChip(
                                            selected = sortMode == k,
                                            onClick = { sortMode = k },
                                            label = { Text(lbl, fontSize = 11.sp) }
                                        )
                                    }
                                }

                                // Independent Status Filter Strip (combines with Type e.g. Series + Draft)
                                Row(
                                    modifier = Modifier
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Status:", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    listOf(
                                        "all" to "All Status",
                                        "published" to "Published",
                                        "draft" to "Drafts",
                                        "selected_content" to "Selected",
                                        "upcoming" to "Upcoming",
                                        "missing_media" to "Missing Media"
                                    ).forEach { (key, label) ->
                                        FilterChip(
                                            selected = filterStatus == key,
                                            onClick = { filterStatus = key },
                                            label = { Text(label, fontSize = 11.sp) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MovizColors.Sky.copy(alpha = 0.2f),
                                                selectedLabelColor = MovizColors.Sky,
                                                containerColor = MovizColors.BgSurface,
                                                labelColor = MovizColors.TextSecondary
                                            )
                                        )
                                    }
                                }

                                // Missing Quality / Field Filter Strip + "This One Only"
                                Row(
                                    modifier = Modifier
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    listOf(
                                        "none" to "Any Field",
                                        "missing" to "Has Missing",
                                        "complete" to "Complete",
                                        "480p" to "No 480p",
                                        "720p" to "No 720p",
                                        "1080p" to "No 1080p",
                                        "genre" to "No Genre",
                                        "language" to "No Lang",
                                        "quality" to "No Quality",
                                        "poster" to "No Poster",
                                        "year" to "No Year",
                                        "disabled" to "Disabled"
                                    ).forEach { (k, lbl) ->
                                        FilterChip(
                                            selected = missingFilter == k,
                                            onClick = { missingFilter = k },
                                            label = { Text(lbl, fontSize = 10.sp) }
                                        )
                                    }
                                    if (missingFilter != "none" && missingFilter != "missing" && missingFilter != "complete" && missingFilter != "disabled") {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.clickable { missingThisOneOnly = !missingThisOneOnly }
                                        ) {
                                            Checkbox(checked = missingThisOneOnly, onCheckedChange = { missingThisOneOnly = it }, modifier = Modifier.size(26.dp))
                                            Text("This One Only", color = MovizColors.Amber, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }

                        items(visibleCatalog, key = { it.id }, contentType = { "content_card" }) { item ->
                            val isSelected = selectedIds.contains(item.id)
                            val missingLabels = remember(item) {
                                ChunkCodec.getMissingLabels(item, genresMap, langsMap, qualsMap)
                            }
                            val isDupGroup = duplicateKeysSet.contains(ChunkCodec.getDuplicateKey(item))
                            val dupLinkStatus = remember(item, state.contentList) {
                                if (isDupGroup) ChunkCodec.getDuplicateLinkStatus(item, state.contentList) else null
                            }
                            val noHubcloud = remember(item) { ChunkCodec.hasNoHubcloud(item) }
                            var showQualityMenu by remember(item.id) { mutableStateOf(false) }
                            var showShareMenu by remember(item.id) { mutableStateOf(false) }
                            var showMoreMenu by remember(item.id) { mutableStateOf(false) }

                            val languageNamesText = remember(item.languageIds, langsMap) {
                                item.languageIds.mapNotNull { langsMap[it] }.joinToString(", ")
                            }
                            val genreNamesText = remember(item.genreIds, genresMap) {
                                item.genreIds.mapNotNull { genresMap[it] }.joinToString(", ")
                            }
                            val formattedRuntime = remember(item.id, item.runtime) {
                                ChunkCodec.formatRuntime(item.runtime)
                            }
                            val cleanRating = remember(item.id, item.imdbRating) {
                                ChunkCodec.cleanImdbRating(item.imdbRating)
                            }
                            val totalLinksCount = remember(item) {
                                if (item.type == "series") {
                                    item.seasons.sumOf { s ->
                                        s.zipLinks.count { it.url.isNotBlank() } +
                                            s.mkvLinks.count { it.url.isNotBlank() } +
                                            s.episodes.sumOf { ep -> ep.links.count { it.url.isNotBlank() } }
                                    }
                                } else {
                                    item.movieLinks.count { it.url.isNotBlank() }
                                }
                            }
                            val qualityObj = item.qualityId?.let { qualObjMap[it] }
                            val ottStyle = remember(item.ottPlatform) { getOttBadgeStyle(item.ottPlatform) }
                            val inTrending = trendingIds.contains(item.id)
                            val inNewlyAdded = newlyAddedIds.contains(item.id)

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MovizColors.Emerald.copy(alpha = 0.08f) else MovizColors.BgSurface,
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        isSelected -> MovizColors.Emerald
                                        isDupGroup -> MovizColors.Red.copy(alpha = 0.7f)
                                        else -> MovizColors.Border
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .clickable {
                                        if (selectedIds.isNotEmpty()) {
                                            selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                        } else {
                                            modals.editingContent = item
                                        }
                                    }
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        // LEFT COLUMN: Poster (with top-left selection overlay & print quality overlay) -> Type chip -> Year
                                        Column(
                                            modifier = Modifier.width(74.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(74.dp)
                                                    .height(106.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(MovizColors.BgElevated)
                                            ) {
                                                val resolvedPosterUrl = remember(item.posterUrl, item.id, item.updatedAt) {
                                                    com.moviznow.admin.data.util.PosterUrlUtils.resolvePosterUrl(item.posterUrl, item.id, item.updatedAt)
                                                }
                                                val posterReq = remember(resolvedPosterUrl, context) {
                                                    ImageRequest.Builder(context)
                                                        .data(resolvedPosterUrl)
                                                        .size(180, 256)
                                                        .crossfade(false)
                                                        .build()
                                                }
                                                AsyncImage(
                                                    model = posterReq,
                                                    contentDescription = item.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )

                                                // Selection icon overlay on top-left of poster
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopStart)
                                                        .padding(3.dp)
                                                        .size(22.dp)
                                                        .clip(RoundedCornerShape(5.dp))
                                                        .background(
                                                            if (isSelected) MovizColors.Emerald else Color.Black.copy(alpha = 0.65f)
                                                        )
                                                        .clickable {
                                                            selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Surface(
                                                        shape = RoundedCornerShape(5.dp),
                                                        color = Color.Transparent,
                                                        border = BorderStroke(
                                                            1.2.dp,
                                                            if (isSelected) MovizColors.Emerald else Color.White.copy(alpha = 0.8f)
                                                        ),
                                                        modifier = Modifier.fillMaxSize()
                                                    ) {
                                                        if (isSelected) {
                                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                                                Icon(
                                                                    imageVector = Icons.Default.Check,
                                                                    contentDescription = "Selected",
                                                                    tint = Color.Black,
                                                                    modifier = Modifier.size(14.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }

                                                // Print Quality mini chip overlay on poster (exact User App getQualityPillColors + contrast) + quick picker
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomCenter)
                                                        .padding(3.dp)
                                                ) {
                                                    val (qBg, qFg) = if (qualityObj != null) {
                                                        getQualityPillColors(qualityObj.name, qualityObj.color)
                                                    } else {
                                                        Color(0xFFF59E0B) to Color.White
                                                    }
                                                    MiniPillBadge(
                                                        text = qualityObj?.name?.trim()?.ifBlank { "Set Q" } ?: "Set Q",
                                                        bgColor = qBg,
                                                        textColor = qFg,
                                                        borderColor = if (qualityObj != null) qFg.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.25f),
                                                        fontSize = 7.5.sp,
                                                        fontWeight = FontWeight.Black,
                                                        letterSpacing = 0.2.sp,
                                                        borderWidth = 0.5.dp,
                                                        horizontalPadding = 6.dp,
                                                        verticalPadding = 2.dp,
                                                        modifier = Modifier.clickable { showQualityMenu = true }
                                                    )
                                                    DropdownMenu(expanded = showQualityMenu, onDismissRequest = { showQualityMenu = false }) {
                                                        DropdownMenuItem(
                                                            text = { Text("Clear Quality", fontSize = 12.sp) },
                                                            onClick = { showQualityMenu = false; onUpdateQuickQuality(item, null) }
                                                        )
                                                        state.qualities.forEach { q ->
                                                            val (dotClr, _) = getQualityPillColors(q.name, q.color)
                                                            DropdownMenuItem(
                                                                text = {
                                                                    Row(
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                                    ) {
                                                                        Box(
                                                                            modifier = Modifier
                                                                                .size(8.dp)
                                                                                .clip(CircleShape)
                                                                                .background(dotClr)
                                                                        )
                                                                        Text(q.name, fontSize = 12.sp)
                                                                    }
                                                                },
                                                                onClick = { showQualityMenu = false; onUpdateQuickQuality(item, q.id) }
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            // Under poster: Content Type chip bubble (exact User App colors & borders: Blue-600 Movie / Purple-600 Series)
                                            val typeBg = if (item.type.equals("movie", ignoreCase = true)) Color(0xFF2563EB) else Color(0xFF9333EA)
                                            MiniPillBadge(
                                                text = item.type.trim().uppercase().ifBlank { "MOVIE" },
                                                bgColor = typeBg,
                                                textColor = Color.White,
                                                borderColor = Color.White.copy(alpha = 0.25f),
                                                fontSize = 7.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = 0.2.sp,
                                                borderWidth = 0.5.dp,
                                                horizontalPadding = 7.dp,
                                                verticalPadding = 2.dp
                                            )
                                        }

                                        // RIGHT COLUMN: Title -> 2nd Title (if available) -> Year • Languages -> Genres -> Other labels
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = item.title,
                                                color = MovizColors.TextPrimary,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 13.5.sp,
                                                lineHeight = 17.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val secondTitleText = item.secondTitle?.trim().orEmpty()
                                            if (secondTitleText.isNotEmpty() && !secondTitleText.equals(item.title.trim(), ignoreCase = true)) {
                                                Text(
                                                    text = secondTitleText,
                                                    color = MovizColors.TextMuted,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            val yearAndLanguagesText = listOfNotNull(
                                                item.year.takeIf { it > 0 }?.toString(),
                                                languageNamesText.takeIf { it.isNotBlank() }
                                            ).joinToString(" • ")
                                            if (yearAndLanguagesText.isNotBlank()) {
                                                Text(
                                                    text = yearAndLanguagesText,
                                                    color = MovizColors.Cyan,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (genreNamesText.isNotBlank()) {
                                                Text(
                                                    text = genreNamesText,
                                                    color = MovizColors.TextSecondary,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(1.dp))

                                            // Other labels: IMDb Rating, Status, Total Links, OTT, Runtime, Duplicate markers, Missing items
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                if (formattedRuntime.isNotBlank()) {
                                                    MiniPillBadge(
                                                        text = formattedRuntime,
                                                        bgColor = MovizColors.BgElevated,
                                                        textColor = MovizColors.TextSecondary,
                                                        borderColor = MovizColors.Border
                                                    )
                                                }
                                                // 1. IMDb Rating badge (exact User App ImdbBadgeBg & StarYellow)
                                                if (cleanRating.isNotEmpty()) {
                                                    MiniPillBadge(
                                                        text = cleanRating,
                                                        bgColor = Color.Black.copy(alpha = 0.85f),
                                                        textColor = Color(0xFFFACC15),
                                                        borderColor = Color(0xFFEAB308).copy(alpha = 0.45f),
                                                        borderWidth = 0.8.dp,
                                                        fontSize = 8.5.sp,
                                                        fontWeight = FontWeight.Black,
                                                        leadingIcon = {
                                                            Icon(
                                                                imageVector = Icons.Default.Star,
                                                                contentDescription = null,
                                                                tint = Color(0xFFFACC15),
                                                                modifier = Modifier.size(9.dp)
                                                            )
                                                        }
                                                    )
                                                }

                                                // 2. Content Status badge (exact User App DraftBadgeBg & ScoBadgeBg + Star)
                                                when (item.status.lowercase()) {
                                                    "published" -> MiniPillBadge(
                                                        text = "PUBLISHED",
                                                        bgColor = MovizColors.Emerald.copy(alpha = 0.20f),
                                                        textColor = MovizColors.Emerald,
                                                        borderColor = MovizColors.Emerald.copy(alpha = 0.5f)
                                                    )
                                                    "draft" -> MiniPillBadge(
                                                        text = "DRAFT",
                                                        bgColor = Color(0xFFF59E0B),
                                                        textColor = Color.White,
                                                        borderColor = Color.White.copy(alpha = 0.25f)
                                                    )
                                                    "selected_content" -> MiniPillBadge(
                                                        text = "SCO",
                                                        bgColor = Color(0xFFEC4899),
                                                        textColor = Color.White,
                                                        borderColor = Color.White.copy(alpha = 0.25f),
                                                        leadingIcon = {
                                                            Icon(
                                                                imageVector = Icons.Default.Star,
                                                                contentDescription = null,
                                                                tint = Color.White,
                                                                modifier = Modifier.size(8.5.dp)
                                                            )
                                                        }
                                                    )
                                                    else -> MiniPillBadge(
                                                        text = item.status.replace("_", " ").uppercase(),
                                                        bgColor = MovizColors.Amber.copy(alpha = 0.22f),
                                                        textColor = MovizColors.Amber,
                                                        borderColor = MovizColors.Amber.copy(alpha = 0.5f)
                                                    )
                                                }

                                                // 3. Total links
                                                val linksLabel = if (item.type == "series") {
                                                    "${item.seasons.size}S • $totalLinksCount Link${if (totalLinksCount == 1) "" else "s"}"
                                                } else {
                                                    "$totalLinksCount Link${if (totalLinksCount == 1) "" else "s"}"
                                                }
                                                MiniPillBadge(
                                                    text = linksLabel,
                                                    bgColor = MovizColors.Sky.copy(alpha = 0.16f),
                                                    textColor = MovizColors.Sky,
                                                    borderColor = MovizColors.Sky.copy(alpha = 0.4f)
                                                )

                                                // 4. OTT Platform (exact User App OttBadge color, border & exact label)
                                                if (ottStyle != null) {
                                                    MiniPillBadge(
                                                        text = ottStyle.label,
                                                        bgColor = ottStyle.bg,
                                                        textColor = ottStyle.fg,
                                                        borderColor = ottStyle.border,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                }

                                                if (item.isUpcoming) {
                                                    MiniPillBadge(
                                                        text = "UPCOMING",
                                                        bgColor = MovizColors.Amber.copy(alpha = 0.2f),
                                                        textColor = MovizColors.Amber,
                                                        borderColor = MovizColors.Amber.copy(alpha = 0.5f)
                                                    )
                                                }
                                                if (isDupGroup) {
                                                    MiniPillBadge(
                                                        text = "DUPLICATE",
                                                        bgColor = Color(0xFFDC2626),
                                                        textColor = Color.White,
                                                        borderColor = Color(0xFFF87171)
                                                    )
                                                }
                                                if (dupLinkStatus == "all_same") {
                                                    MiniPillBadge(
                                                        text = "ALL SAME LINKS",
                                                        bgColor = Color(0xFF9333EA),
                                                        textColor = Color.White,
                                                        borderColor = Color(0xFFC084FC)
                                                    )
                                                } else if (dupLinkStatus == "same_link") {
                                                    MiniPillBadge(
                                                        text = "SAME LINK",
                                                        bgColor = Color(0xFFD97706),
                                                        textColor = Color.White,
                                                        borderColor = Color(0xFFFBBF24)
                                                    )
                                                }
                                                if (noHubcloud) {
                                                    MiniPillBadge(
                                                        text = "NO HC",
                                                        bgColor = Color(0xFF0284C7),
                                                        textColor = Color.White,
                                                        borderColor = Color(0xFF38BDF8)
                                                    )
                                                }

                                                // 4. Missing items as in Web (Amber for Missing Print Quality, Red for others)
                                                missingLabels.take(5).forEach { m ->
                                                    val isQualityMissing = m.equals("Missing Print Quality", ignoreCase = true)
                                                    MiniPillBadge(
                                                        text = m,
                                                        bgColor = if (isQualityMissing) Color(0xFFD97706) else Color(0xFFDC2626).copy(alpha = 0.9f),
                                                        textColor = Color.White,
                                                        borderColor = if (isQualityMissing) Color(0xFFF59E0B) else Color(0xFFEF4444),
                                                        modifier = if (isQualityMissing) Modifier.clickable { showQualityMenu = true } else Modifier
                                                    )
                                                }
                                                if (missingLabels.size > 5) {
                                                    MiniPillBadge(
                                                        text = "+${missingLabels.size - 5} missing",
                                                        bgColor = Color(0xFF991B1B),
                                                        textColor = Color.White,
                                                        borderColor = Color(0xFFEF4444)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    HorizontalDivider(color = MovizColors.Border)

                                    // Bottom Bar: Icons ONLY (no order text) in exact order:
                                    // Share, Push, Email, Add to Trending, Add to Newly Added, Check Links, Delete, More (...)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // 1. Share
                                        Box {
                                            IconButton(onClick = { showShareMenu = true }, modifier = Modifier.size(32.dp)) {
                                                Icon(Icons.Default.Share, contentDescription = "Share", tint = MovizColors.Emerald, modifier = Modifier.size(18.dp))
                                            }
                                            DropdownMenu(expanded = showShareMenu, onDismissRequest = { showShareMenu = false }) {
                                                DropdownMenuItem(
                                                    text = { Text("WhatsApp Format (*bold*)") },
                                                    onClick = { showShareMenu = false; modals.sharingState = item to true }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Standard Format") },
                                                    onClick = { showShareMenu = false; modals.sharingState = item to false }
                                                )
                                            }
                                        }

                                        // 2. Push
                                        IconButton(onClick = { modals.pushAlertTarget = item }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.Notifications, contentDescription = "Push Notification", tint = MovizColors.Blue, modifier = Modifier.size(18.dp))
                                        }

                                        // 3. Email
                                        IconButton(onClick = { modals.emailAlertTarget = item }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.Email, contentDescription = "Email Alert", tint = Color(0xFFF43F5E), modifier = Modifier.size(18.dp))
                                        }

                                        // 4. Add to Trending
                                        IconButton(
                                            onClick = { onAddContentToCollection(item.id, "Trending") },
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(if (inTrending) MovizColors.Amber.copy(alpha = 0.18f) else Color.Transparent)
                                        ) {
                                            Icon(Icons.Default.TrendingUp, contentDescription = "Add to Trending", tint = MovizColors.Amber, modifier = Modifier.size(18.dp))
                                        }

                                        // 5. Add to Newly Added
                                        IconButton(
                                            onClick = { onAddContentToCollection(item.id, "Newly Added") },
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(if (inNewlyAdded) MovizColors.Emerald.copy(alpha = 0.18f) else Color.Transparent)
                                        ) {
                                            Icon(Icons.Default.NewReleases, contentDescription = "Add to Newly Added", tint = MovizColors.Emerald, modifier = Modifier.size(18.dp))
                                        }

                                        // 6. Check Links
                                        IconButton(
                                            onClick = {
                                                if (item.type == "series" && item.seasons.size > 1) {
                                                    modals.seasonPickerTarget = item
                                                } else {
                                                    openCheckLinksForItem(item)
                                                }
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Link, contentDescription = "Check Links", tint = MovizColors.Cyan, modifier = Modifier.size(18.dp))
                                        }

                                        // 7. Delete
                                        IconButton(onClick = { modals.contentToDelete = item }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red, modifier = Modifier.size(18.dp))
                                        }

                                        // 8. More (others all)
                                        Box {
                                            IconButton(onClick = { showMoreMenu = true }, modifier = Modifier.size(32.dp)) {
                                                Icon(Icons.Default.MoreVert, contentDescription = "More", tint = MovizColors.TextSecondary, modifier = Modifier.size(18.dp))
                                            }
                                            DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                                                DropdownMenuItem(
                                                    text = { Text("Edit Content") },
                                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                                    onClick = { showMoreMenu = false; modals.editingContent = item }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Telegram Direct DL") },
                                                    leadingIcon = { Icon(Icons.Default.Download, contentDescription = null, tint = Color(0xFF24A1DE), modifier = Modifier.size(16.dp)) },
                                                    onClick = { showMoreMenu = false; modals.telegramTargetTitle = item.title }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Copy Data (Share Text)") },
                                                    leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                                    onClick = {
                                                        showMoreMenu = false
                                                        val copyText = ChunkCodec.formatShareMessage(
                                                            item = item,
                                                            shortenedLinks = item.movieLinks.map { it.name to it.url },
                                                            qualityName = qualsMap[item.qualityId],
                                                            languageNames = item.languageIds.mapNotNull { langsMap[it] },
                                                            genreNames = item.genreIds.mapNotNull { genresMap[it] },
                                                            whatsappMode = false
                                                        )
                                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                        cb.setPrimaryClip(ClipData.newPlainText(item.title, copyText))
                                                        Toast.makeText(context, "Copied content details!", Toast.LENGTH_SHORT).show()
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Set Print Quality") },
                                                    onClick = { showMoreMenu = false; showQualityMenu = true }
                                                )
                                                if (isDupGroup) {
                                                    DropdownMenuItem(
                                                        text = { Text("Merge Duplicates", color = MovizColors.Purple) },
                                                        leadingIcon = { Icon(Icons.Default.MergeType, contentDescription = null, tint = MovizColors.Purple, modifier = Modifier.size(16.dp)) },
                                                        onClick = { showMoreMenu = false; modals.mergeConfirmTarget = item }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (filteredCatalog.size > visibleLimit) {
                            item(key = "load_more_btn") {
                                OutlinedButton(
                                    onClick = { visibleLimit += 50 },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                ) {
                                    Text(
                                        "Load More (+50) • Showing $visibleLimit of ${filteredCatalog.size}",
                                        fontSize = 12.sp,
                                        color = MovizColors.Emerald,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> CollectionsSubTab(
                    header = tabsBar,
                    collections = state.collections,
                    catalog = state.contentList,
                    onSaveCollection = onSaveCollection,
                    onMoveCollection = onMoveCollection,
                    onSetCollectionOrder = onSetCollectionOrder,
                    onDeleteCollection = onDeleteCollection
                )

                2 -> TaxonomySubTab(
                    header = tabsBar,
                    state = state,
                    onOpenManageDialog = { modals.showManageTaxonomyModal = true },
                    onSaveGenre = onSaveGenre,
                    onMoveGenre = onMoveGenre,
                    onSetGenreOrder = onSetGenreOrder,
                    onDeleteGenre = onDeleteGenre,
                    onSaveLanguage = onSaveLanguage,
                    onMoveLanguage = onMoveLanguage,
                    onSetLanguageOrder = onSetLanguageOrder,
                    onDeleteLanguage = onDeleteLanguage,
                    onSaveQuality = onSaveQuality,
                    onMoveQuality = onMoveQuality,
                    onSetQualityOrder = onSetQualityOrder,
                    onDeleteQuality = onDeleteQuality
                )
            }
        }
    }

    ContentScreenModals(
        modals = modals,
        state = state,
        genresMap = genresMap,
        langsMap = langsMap,
        qualsMap = qualsMap,
        selectedIds = selectedIds,
        onClearSelection = { selectedIds = emptySet() },
        onSaveContent = onSaveContent,
        onDeleteContent = onDeleteContent,
        onBulkDeleteContent = onBulkDeleteContent,
        onSaveAdjustedOrders = onSaveAdjustedOrders,
        onMergeContents = onMergeContents,
        onMergeSpecificDuplicate = onMergeSpecificDuplicate,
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
        onCancelCatalogLoad = onCancelCatalogLoad,
        onFetchMDriveSubEpisodes = onFetchMDriveSubEpisodes,
        onOpenBatchReview = onOpenBatchReview,
        onDismissBatchReview = onDismissBatchReview,
        onUpdateBatchReviewItem = onUpdateBatchReviewItem,
        onRemoveBatchReviewItem = onRemoveBatchReviewItem,
        onAddExtraBatchReviewQuery = onAddExtraBatchReviewQuery,
        onCommitBatchReview = onCommitBatchReview,
        onSaveDomainSettings = onSaveDomainSettings,
        onUpdateBatchMediaPrefs = onUpdateBatchMediaPrefs,
        onStartBatchFetch = onStartBatchFetch,
        onScanUpgrades = onScanUpgrades,
        onRescanSingleUpgrade = onRescanSingleUpgrade,
        onToggleUpgradeSelection = onToggleUpgradeSelection,
        onApplyUpgrades = onApplyUpgrades,
        onAddUpgradeAsNew = onAddUpgradeAsNew,
        onAddAllUpgradesAsNew = onAddAllUpgradesAsNew,
        onPrepareShare = onPrepareShare,
        onPrepareShareMultiSeason = onPrepareShareMultiSeason,
        onResolveTelegramLink = onResolveTelegramLink,
        onClearTelegramResult = onClearTelegramResult,
        onTriggerGitHubExport = onTriggerGitHubExport,
        onSaveGenre = onSaveGenre,
        onDeleteGenre = onDeleteGenre,
        onSaveLanguage = onSaveLanguage,
        onDeleteLanguage = onDeleteLanguage,
        onSaveQuality = onSaveQuality,
        onDeleteQuality = onDeleteQuality,
        onFetchYoutubeTitle = onFetchYoutubeTitle,
        onRetryUrls = onRetryUrls,
        onSaveContentWithCollections = onSaveContentWithCollections,
        onSearchTmdbRanked = onSearchTmdbRanked,
        onMasterFetchByImdbTyped = onMasterFetchByImdbTyped,
        onPrepareShareRich = onPrepareShareRich,
        onClearLinkCheckerResults = onClearLinkCheckerResults,
        onBatchFetchLinks = onBatchFetchLinks,
        onSendContentPushRich = onSendContentPushRich,
        onSendContentEmailRich = onSendContentEmailRich
    )
}

private class ContentModalHolder {
    var editingContent by mutableStateOf<ContentItem?>(null)
    var contentToDelete by mutableStateOf<ContentItem?>(null)
    var mergeConfirmTarget by mutableStateOf<ContentItem?>(null)
    var sharingState by mutableStateOf<Pair<ContentItem, Boolean>?>(null)
    var pushAlertTarget by mutableStateOf<ContentItem?>(null)
    var emailAlertTarget by mutableStateOf<ContentItem?>(null)
    var telegramTargetTitle by mutableStateOf<String?>(null)

    var linkCheckerTargetItem by mutableStateOf<ContentItem?>(null)
    var linkCheckerSeasonNum by mutableStateOf<Int?>(null)
    var linkCheckerInitQuery by mutableStateOf<String?>(null)
    var linkCheckerInitMode by mutableStateOf("urls")
    var linkCheckerAutoWaterfall by mutableStateOf(false)
    var linkCheckerAutoInspect by mutableStateOf(false)
    var seasonPickerTarget by mutableStateOf<ContentItem?>(null)

    var showBulkDeleteConfirm by mutableStateOf(false)
    var showLinkCheckerModal by mutableStateOf(false)
    var showBatchFetchModal by mutableStateOf(false)
    var batchPreselectedIds by mutableStateOf<Set<String>>(emptySet())
    var showAdjustOrderModal by mutableStateOf(false)
    var showUpgradeAlertsModal by mutableStateOf(false)
    var showMergeDuplicatesModal by mutableStateOf(false)
    var showDomainSettingsModal by mutableStateOf(false)
    var showGitHubExportModal by mutableStateOf(false)
    var showManageTaxonomyModal by mutableStateOf(false)

    fun openCheckLinksForItem(item: ContentItem, selectedSeasons: Set<Int>? = null) {
        val urls = ChunkCodec.extractAllUrlsForLinkChecker(item, selectedSeasons)
        val singleSeason = if (selectedSeasons?.size == 1) selectedSeasons.first() else null
        linkCheckerTargetItem = item
        linkCheckerSeasonNum = singleSeason
        if (urls.isNotBlank()) {
            linkCheckerInitQuery = urls
            linkCheckerInitMode = "urls"
            linkCheckerAutoInspect = true
            linkCheckerAutoWaterfall = false
        } else {
            linkCheckerInitQuery = if (singleSeason != null) {
                "${item.title} Season $singleSeason"
            } else {
                "${item.title} ${item.year}"
            }
            linkCheckerInitMode = "waterfall"
            linkCheckerAutoInspect = false
            linkCheckerAutoWaterfall = true
        }
        showLinkCheckerModal = true
    }
}

@Composable
private fun ContentScreenModals(
    modals: ContentModalHolder,
    state: AdminUiState,
    genresMap: Map<String, String>,
    langsMap: Map<String, String>,
    qualsMap: Map<String, String>,
    selectedIds: Set<String>,
    onClearSelection: () -> Unit,
    onSaveContent: (ContentItem, Boolean, () -> Unit) -> Unit,
    onDeleteContent: (ContentItem) -> Unit,
    onBulkDeleteContent: (Set<String>) -> Unit,
    onSaveAdjustedOrders: (List<ContentItem>) -> Unit,
    onMergeContents: (Set<String>, String?, Int?) -> Unit,
    onMergeSpecificDuplicate: (ContentItem) -> Unit,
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
    onCancelCatalogLoad: () -> Unit,
    onFetchMDriveSubEpisodes: (String) -> Unit,
    onOpenBatchReview: () -> Unit,
    onDismissBatchReview: () -> Unit,
    onUpdateBatchReviewItem: (BatchReviewItem) -> Unit,
    onRemoveBatchReviewItem: (String) -> Unit,
    onAddExtraBatchReviewQuery: (String) -> Unit,
    onCommitBatchReview: () -> Unit,
    onSaveDomainSettings: (DomainSettings, () -> Unit) -> Unit,
    onUpdateBatchMediaPrefs: (BatchMediaPreferences, () -> Unit) -> Unit,
    onStartBatchFetch: (List<ContentItem>) -> Unit,
    onScanUpgrades: (Boolean) -> Unit,
    onRescanSingleUpgrade: (ContentItem) -> Unit,
    onToggleUpgradeSelection: (String) -> Unit,
    onApplyUpgrades: () -> Unit,
    onAddUpgradeAsNew: (UpgradeCandidate) -> Unit,
    onAddAllUpgradesAsNew: () -> Unit,
    onPrepareShare: (ContentItem, Int?, (List<Pair<String, String>>) -> Unit) -> Unit,
    onPrepareShareMultiSeason: (ContentItem, Set<Int>, Boolean, (String, Map<String, String>) -> Unit) -> Unit,
    onResolveTelegramLink: (String) -> Unit,
    onClearTelegramResult: () -> Unit,
    onTriggerGitHubExport: () -> Unit,
    onSaveGenre: (String?, String) -> Unit,
    onDeleteGenre: (String) -> Unit,
    onSaveLanguage: (String?, String) -> Unit,
    onDeleteLanguage: (String) -> Unit,
    onSaveQuality: (String?, String, String?) -> Unit,
    onDeleteQuality: (String) -> Unit,
    onFetchYoutubeTitle: (String, (String) -> Unit) -> Unit,
    onRetryUrls: (List<String>, ContentItem?) -> Unit,
    onSaveContentWithCollections: (ContentItem, Boolean, Boolean, Boolean, () -> Unit) -> Unit,
    onSearchTmdbRanked: (String, String, Int?, String?) -> Unit,
    onMasterFetchByImdbTyped: (String, String?, (TmdbSearchResult, List<Season>) -> Unit) -> Unit,
    onPrepareShareRich: ((ContentItem, Set<Int>, Boolean, Boolean, (SharePrepResult) -> Unit) -> Unit)?,
    onClearLinkCheckerResults: () -> Unit,
    onBatchFetchLinks: (List<ContentItem>) -> Unit,
    onSendContentPushRich: (ContentItem, String?, String?, String, Boolean, (Boolean, String) -> Unit) -> Unit,
    onSendContentEmailRich: (ContentItem, String?, Boolean, String?, (Boolean, String) -> Unit) -> Unit
) {
    // Unified Content Add/Edit Modal
    modals.editingContent?.let { item ->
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
            onCancelCatalogLoad = onCancelCatalogLoad,
            onOpenBatchReview = onOpenBatchReview,
            onSaveDomainSettings = onSaveDomainSettings,
            onSaveGenre = onSaveGenre,
            onDeleteGenre = onDeleteGenre,
            onSaveLanguage = onSaveLanguage,
            onDeleteLanguage = onDeleteLanguage,
            onSaveQuality = onSaveQuality,
            onDeleteQuality = onDeleteQuality,
            onFetchMDriveSubEpisodes = onFetchMDriveSubEpisodes,
            onOpenExistingContent = { existing -> modals.editingContent = existing },
            onFetchYoutubeTitle = onFetchYoutubeTitle,
            onRetryUrls = onRetryUrls,
            onSearchTmdbRanked = onSearchTmdbRanked,
            onMasterFetchByImdbTyped = onMasterFetchByImdbTyped,
            onClearLinkCheckerResults = onClearLinkCheckerResults,
            onSaveWithCollections = { updated, notify, trend, newly ->
                onSaveContentWithCollections(updated, notify, trend, newly) {
                    modals.editingContent = null
                }
            },
            onDismiss = {
                onClearTmdb()
                onClearExtracted()
                modals.editingContent = null
            },
            onSave = { updated, notify ->
                onSaveContent(updated, notify) {
                    modals.editingContent = null
                }
            }
        )
    }

    modals.seasonPickerTarget?.let { target ->
        SelectableAlertDialog(
            onDismissRequest = { modals.seasonPickerTarget = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Select Season for LinkChecker", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${target.title} (${target.year})", color = MovizColors.TextSecondary, fontSize = 12.sp)
                    OutlinedButton(
                        onClick = {
                            modals.seasonPickerTarget = null
                            modals.openCheckLinksForItem(target, null)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("All Seasons (Extract & Inspect All)") }
                    target.seasons.sortedBy { it.seasonNumber }.forEach { s ->
                        OutlinedButton(
                            onClick = {
                                modals.seasonPickerTarget = null
                                modals.openCheckLinksForItem(target, setOf(s.seasonNumber))
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Season ${s.seasonNumber}${s.year?.let { " ($it)" } ?: ""} • ${s.zipLinks.size} ZIP, ${s.episodes.size} eps") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { modals.seasonPickerTarget = null }) { Text("Cancel") } }
        )
    }

    if (modals.showLinkCheckerModal) {
        val tItem = modals.linkCheckerTargetItem
        val initQ = modals.linkCheckerInitQuery ?: when {
            tItem != null && modals.linkCheckerSeasonNum != null -> "${tItem.title} Season ${modals.linkCheckerSeasonNum}"
            tItem != null -> "${tItem.title} ${tItem.year}"
            else -> ""
        }
        LinkCheckerModalDialog(
            state = state,
            targetContent = tItem,
            initialQuery = initQ,
            seasonNumberFilter = modals.linkCheckerSeasonNum,
            initialInputMode = modals.linkCheckerInitMode,
            initialAutoStartWaterfall = modals.linkCheckerAutoWaterfall,
            initialAutoStartInspect = modals.linkCheckerAutoInspect,
            onDismiss = {
                modals.showLinkCheckerModal = false
                modals.linkCheckerInitQuery = null
                modals.linkCheckerInitMode = "urls"
                modals.linkCheckerAutoInspect = false
                modals.linkCheckerAutoWaterfall = false
            },
            onInspectLinks = onInspectLinks,
            onRunWaterfall = onRunWaterfall,
            onStop = onStopLinkChecker,
            onClearResults = onClearLinkCheckerResults,
            onLoadCatalogPosts = onLoadCatalogPosts,
            onCancelCatalogLoad = onCancelCatalogLoad,
            onFetchMDriveSubEpisodes = onFetchMDriveSubEpisodes,
            onAddLinksToContent = { links ->
                if (links.isNotEmpty()) {
                    if (tItem == null) {
                        modals.editingContent = ChunkCodec.mergeLinksIntoContent(ContentItem(), links)
                    } else {
                        val merged = ChunkCodec.mergeLinksIntoContent(
                            current = tItem,
                            newLinks = links,
                            seasonOverride = modals.linkCheckerSeasonNum,
                            forcedType = tItem.type
                        ).copy(isUpcoming = false)
                        onSaveContent(merged, false) {}
                    }
                }
                modals.showLinkCheckerModal = false
                modals.linkCheckerInitQuery = null
                modals.linkCheckerInitMode = "urls"
                modals.linkCheckerAutoInspect = false
                modals.linkCheckerAutoWaterfall = false
            },
            onOpenBatchReview = {
                modals.showLinkCheckerModal = false
                onOpenBatchReview()
            },
            onSaveDomainSettings = onSaveDomainSettings,
            onRetryUrls = onRetryUrls
        )
    }

    if (state.showBatchReviewModal) {
        BatchReviewDialog(
            items = state.batchReviewItems,
            onDismiss = onDismissBatchReview,
            onUpdateItem = onUpdateBatchReviewItem,
            onCommitAll = onCommitBatchReview,
            onRemoveItem = onRemoveBatchReviewItem,
            onAddExtraQuery = onAddExtraBatchReviewQuery,
            isRunningExtra = state.isRunningLinkChecker
        )
    }

    if (modals.showBatchFetchModal) {
        BatchFetchDialog(
            contentList = state.contentList,
            prefs = state.batchMediaPrefs,
            isBatchFetching = state.isBatchFetching,
            isSavingPrefs = state.isSavingBatchPrefs,
            progress = state.batchFetchProgress,
            statusMap = state.batchFetchStatusMap,
            preselectedIds = modals.batchPreselectedIds,
            onDismiss = {
                modals.showBatchFetchModal = false
                modals.batchPreselectedIds = emptySet()
            },
            onUpdatePrefs = onUpdateBatchMediaPrefs,
            onStartBatchFetch = onStartBatchFetch,
            onStartBatchFetchLinks = onBatchFetchLinks
        )
    }

    if (modals.showAdjustOrderModal) {
        AdjustContentsDialog(
            contentList = state.contentList,
            onDismiss = { modals.showAdjustOrderModal = false },
            onSaveOrders = {
                onSaveAdjustedOrders(it)
                modals.showAdjustOrderModal = false
            }
        )
    }

    if (modals.showUpgradeAlertsModal) {
        QualityUpgradeAlertsDialog(
            candidates = state.upgradeCandidates,
            isScanning = state.isScanningUpgrades,
            onDismiss = { modals.showUpgradeAlertsModal = false },
            onScan = onScanUpgrades,
            onToggleSelection = onToggleUpgradeSelection,
            onApplySelected = onApplyUpgrades,
            onRescanItem = onRescanSingleUpgrade,
            onAddAsNew = onAddUpgradeAsNew,
            onAddAllAsNew = onAddAllUpgradesAsNew
        )
    }

    if (modals.showMergeDuplicatesModal) {
        MergeDuplicatesDialog(
            contentList = state.contentList,
            onDismiss = { modals.showMergeDuplicatesModal = false },
            onMerge = { ids, titleOverride, yearOverride ->
                onMergeContents(ids, titleOverride, yearOverride)
                modals.showMergeDuplicatesModal = false
            }
        )
    }

    if (modals.showDomainSettingsModal) {
        DomainSettingsDialog(
            current = state.domainSettings,
            isSaving = state.isSavingDomainSettings,
            onDismiss = { if (!state.isSavingDomainSettings) modals.showDomainSettingsModal = false },
            onSave = {
                onSaveDomainSettings(it) {
                    modals.showDomainSettingsModal = false
                }
            }
        )
    }

    if (modals.showGitHubExportModal) {
        GitHubExportDialog(
            contentList = state.contentList,
            appSettings = state.appSettings,
            genres = state.genres,
            languages = state.languages,
            qualities = state.qualities,
            collections = state.collections,
            onDismiss = { modals.showGitHubExportModal = false },
            onTriggerWorkflow = onTriggerGitHubExport
        )
    }

    if (modals.showManageTaxonomyModal) {
        ManageTaxonomyDialog(
            genres = state.genres,
            languages = state.languages,
            qualities = state.qualities,
            onDismiss = { modals.showManageTaxonomyModal = false },
            onSaveGenre = onSaveGenre,
            onDeleteGenre = onDeleteGenre,
            onSaveLanguage = onSaveLanguage,
            onDeleteLanguage = onDeleteLanguage,
            onSaveQuality = onSaveQuality,
            onDeleteQuality = onDeleteQuality
        )
    }

    modals.sharingState?.let { (item, waMode) ->
        ContentShareDialog(
            content = item,
            genres = state.genres,
            languages = state.languages,
            qualities = state.qualities,
            initialWhatsappMode = waMode,
            onDismiss = { modals.sharingState = null },
            onPrepareShare = onPrepareShare,
            onPrepareShareMultiSeason = onPrepareShareMultiSeason,
            onPrepareShareRich = onPrepareShareRich,
            onSaveEnrichedContent = { enriched -> onSaveContent(enriched, false) {} },
            headerText = state.appSettings.headerText,
            supportNumber = state.appSettings.supportNumber
        )
    }

    modals.mergeConfirmTarget?.let { target ->
        SelectableAlertDialog(
            onDismissRequest = { modals.mergeConfirmTarget = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Merge Duplicate Group?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Merge all duplicate entries matching '${target.title}' (${target.year}) into one combined item?",
                    color = MovizColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onMergeSpecificDuplicate(target)
                        modals.mergeConfirmTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Purple)
                ) { Text("Merge All") }
            },
            dismissButton = {
                TextButton(onClick = { modals.mergeConfirmTarget = null }) { Text("Cancel") }
            }
        )
    }

    modals.pushAlertTarget?.let { target ->
        val (defaultTitle, defaultBody) = remember(target.id, langsMap, genresMap, qualsMap) {
            val typeLabel = if (target.type == "series") "Series" else "Movie"
            val langNames = target.languageIds.mapNotNull { langsMap[it] }
            val pickedLang = when {
                langNames.size > 1 -> langNames[1]
                langNames.size == 1 -> langNames[0]
                else -> ""
            }
            val langText = if (pickedLang.isNotBlank()) "$pickedLang " else ""
            val sec = target.secondTitle?.trim().orEmpty()
            val secondTitleText = if (sec.isNotBlank() &&
                !sec.equals(target.title.trim(), ignoreCase = true) &&
                ChunkCodec.isRomanized(sec)
            ) " – $sec" else ""
            val yearText = if (target.year > 0) " (${target.year})" else ""
            val typeEmoji = if (target.type == "series") "📺" else "🎬"
            val dTitle = "$typeEmoji New $langText$typeLabel Added: ${target.title}$secondTitleText$yearText"
            val genreNames = target.genreIds.mapNotNull { genresMap[it] }
            val qualName = qualsMap[target.qualityId].orEmpty()
            val dBody = when {
                genreNames.isNotEmpty() -> {
                    val qualSuffix = if (qualName.isNotBlank()) " • ✨ $qualName" else ""
                    "🎭 ${genreNames.joinToString(", ")} $typeLabel$qualSuffix 🍿"
                }
                qualName.isNotBlank() -> "✨ $qualName $typeLabel • 🍿 Watch now on MovizNow!"
                target.description.isNotBlank() -> {
                    val desc = target.description.take(100)
                    "📝 $desc${if (target.description.length > 100) "..." else ""}"
                }
                else -> "🍿 Watch or download $typeLabel on MovizNow!"
            }
            dTitle to dBody
        }

        var notifTitle by remember(target.id) { mutableStateOf(defaultTitle) }
        var notifBody by remember(target.id) { mutableStateOf(defaultBody) }
        var targetAudience by remember(target.id) { mutableStateOf("all") }
        var alsoSendEmail by remember(target.id) { mutableStateOf(false) }
        var statusResult by remember(target.id) { mutableStateOf<Pair<Boolean, String>?>(null) }

        SelectableDialog(
            onDismissRequest = { if (!state.isSendingContentPush) modals.pushAlertTarget = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(18.dp),
                color = MovizColors.BgSurface,
                border = BorderStroke(1.dp, MovizColors.Border)
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Notifications, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(20.dp))
                            Text("Send Content Push Notification", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                        IconButton(onClick = { if (!state.isSendingContentPush) modals.pushAlertTarget = null }) {
                            Icon(Icons.Default.Close, contentDescription = null)
                        }
                    }

                    // Rich Preview Card (Unified with Web ContentManagement.tsx)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MovizColors.BgElevated,
                        border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            val targetPoster = com.moviznow.admin.data.util.PosterUrlUtils.resolvePosterUrl(target.posterUrl, target.id, target.updatedAt)
                            if (targetPoster.isNotBlank()) {
                                AsyncImage(
                                    model = targetPoster,
                                    contentDescription = target.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.width(46.dp).height(66.dp).clip(RoundedCornerShape(8.dp))
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(notifTitle, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(notifBody, color = MovizColors.TextSecondary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusBadge(text = "▶ WATCH NOW", color = MovizColors.Emerald)
                                    StatusBadge(
                                        text = when (targetAudience) {
                                            "registered" -> "REGISTERED"
                                            "guests" -> "GUESTS"
                                            else -> "ALL USERS"
                                        },
                                        color = MovizColors.Sky
                                    )
                                }
                            }
                        }
                    }

                    Text("Target Audience", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("all" to "All Users", "registered" to "Registered", "guests" to "Guests").forEach { (k, lbl) ->
                            FilterChip(
                                selected = targetAudience == k,
                                onClick = {
                                    targetAudience = k
                                    statusResult = null
                                },
                                label = { Text(lbl, fontSize = 11.sp) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = notifTitle,
                        onValueChange = { notifTitle = it },
                        label = { Text("Notification Title") },
                        singleLine = false,
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notifBody,
                        onValueChange = { notifBody = it },
                        label = { Text("Notification Message") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Also Send Release Email", color = MovizColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text(
                                if (targetAudience == "guests") "Unavailable for Guest-only push broadcasts"
                                else "Sends to next 50 least-recently-active Gmail subscribers",
                                color = MovizColors.TextMuted,
                                fontSize = 10.sp
                            )
                        }
                        Switch(
                            checked = alsoSendEmail && targetAudience != "guests",
                            onCheckedChange = { alsoSendEmail = it },
                            enabled = targetAudience != "guests"
                        )
                    }

                    statusResult?.let { (ok, msg) ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = (if (ok) MovizColors.Emerald else MovizColors.Red).copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, (if (ok) MovizColors.Emerald else MovizColors.Red).copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = msg,
                                color = if (ok) MovizColors.Emerald else MovizColors.Red,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { modals.pushAlertTarget = null },
                            enabled = !state.isSendingContentPush
                        ) { Text(if (statusResult?.first == true) "Close" else "Cancel") }
                        Spacer(modifier = Modifier.width(8.dp))
                        LoadingButton(
                            onClick = {
                                statusResult = null
                                onSendContentPushRich(target, notifTitle, notifBody, targetAudience, alsoSendEmail && targetAudience != "guests") { ok, msg ->
                                    statusResult = ok to msg
                                }
                            },
                            isLoading = state.isSendingContentPush,
                            enabled = notifTitle.isNotBlank() && notifBody.isNotBlank(),
                            loadingText = "Sending...",
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                        ) {
                            Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(15.dp))
                            Text(" Send Push", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    modals.emailAlertTarget?.let { target ->
        var customDesc by remember(target.id) { mutableStateOf(target.description) }
        var customNote by remember(target.id) { mutableStateOf("") }
        var allSubs by remember(target.id) { mutableStateOf(false) }
        var statusResult by remember(target.id) { mutableStateOf<Pair<Boolean, String>?>(null) }

        val eligibleCount by produceState(initialValue = 0, state.users) {
            value = withContext(Dispatchers.Default) {
                ChunkCodec.selectLeastActiveEmailUsers(
                    users = state.users,
                    limit = 0,
                    requireNewContentPref = true
                ).size
            }
        }
        val batchCount = if (allSubs) eligibleCount else eligibleCount.coerceAtMost(50)

        SelectableDialog(
            onDismissRequest = { if (!state.isSendingContentEmail) modals.emailAlertTarget = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(18.dp),
                color = MovizColors.BgSurface,
                border = BorderStroke(1.dp, MovizColors.Border)
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Email, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(20.dp))
                            Text("Send Release Email Alert", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                        IconButton(onClick = { if (!state.isSendingContentEmail) modals.emailAlertTarget = null }) {
                            Icon(Icons.Default.Close, contentDescription = null)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        val targetPoster = com.moviznow.admin.data.util.PosterUrlUtils.resolvePosterUrl(target.posterUrl, target.id, target.updatedAt)
                        if (targetPoster.isNotBlank()) {
                            AsyncImage(
                                model = targetPoster,
                                contentDescription = target.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.width(44.dp).height(64.dp).clip(RoundedCornerShape(8.dp))
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${target.title} (${target.year})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            val batchInfo = if (allSubs && eligibleCount > 50) {
                                "Will deliver to $batchCount subscribers across ${(eligibleCount + 49) / 50} batches of 50"
                            } else {
                                "Will deliver to $batchCount of $eligibleCount eligible Gmail subscriber(s)"
                            }
                            Text(batchInfo, color = MovizColors.TextSecondary, fontSize = 11.sp)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !allSubs,
                            onClick = { allSubs = false },
                            label = { Text("Next 50 Inactive (${eligibleCount.coerceAtMost(50)})", fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = allSubs,
                            onClick = { allSubs = true },
                            label = { Text("All Subscribers ($eligibleCount)", fontSize = 11.sp) }
                        )
                    }

                    OutlinedTextField(
                        value = customDesc,
                        onValueChange = { customDesc = it },
                        label = { Text("Email Description Preview (auto-fetches TMDB if blank)") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customNote,
                        onValueChange = { customNote = it },
                        label = { Text("Optional Custom Note / Banner Message") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    statusResult?.let { (ok, msg) ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = (if (ok) MovizColors.Emerald else MovizColors.Red).copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, (if (ok) MovizColors.Emerald else MovizColors.Red).copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = msg,
                                color = if (ok) MovizColors.Emerald else MovizColors.Red,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { modals.emailAlertTarget = null },
                            enabled = !state.isSendingContentEmail
                        ) { Text(if (statusResult?.first == true) "Close" else "Cancel") }
                        Spacer(modifier = Modifier.width(8.dp))
                        LoadingButton(
                            onClick = {
                                statusResult = null
                                onSendContentEmailRich(
                                    target,
                                    customDesc.trim().ifBlank { null },
                                    allSubs,
                                    customNote.trim().ifBlank { null }
                                ) { ok, msg ->
                                    statusResult = ok to msg
                                }
                            },
                            isLoading = state.isSendingContentEmail,
                            enabled = batchCount > 0,
                            loadingText = "Sending...",
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color(0xFF082F49))
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(15.dp))
                            Text(" Dispatch Email", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    modals.telegramTargetTitle?.let { tgTitle ->
        TelegramDownloadModal(
            initialTitle = tgTitle,
            result = state.telegramResult,
            isResolving = state.isResolvingTelegram,
            onResolve = onResolveTelegramLink,
            onClearResult = onClearTelegramResult,
            onDismiss = { modals.telegramTargetTitle = null }
        )
    }

    if (modals.showBulkDeleteConfirm) {
        SelectableAlertDialog(
            onDismissRequest = { modals.showBulkDeleteConfirm = false },
            containerColor = MovizColors.BgSurface,
            title = { Text("Delete ${selectedIds.size} Items?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("This removes the selected items from Firestore chunks permanently.", color = MovizColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onBulkDeleteContent(selectedIds)
                        onClearSelection()
                        modals.showBulkDeleteConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Delete All") }
            },
            dismissButton = { TextButton(onClick = { modals.showBulkDeleteConfirm = false }) { Text("Cancel") } }
        )
    }

    modals.contentToDelete?.let { target ->
        SelectableAlertDialog(
            onDismissRequest = { modals.contentToDelete = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Delete Content?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Delete '${target.title}' (${target.year}) permanently?", color = MovizColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteContent(target)
                        modals.contentToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { modals.contentToDelete = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun CollectionsSubTab(
    header: @Composable () -> Unit = {},
    collections: List<AppCollection>,
    catalog: List<ContentItem>,
    onSaveCollection: (AppCollection) -> Unit,
    onMoveCollection: (String, Boolean) -> Unit,
    onSetCollectionOrder: (String, Int) -> Unit = { _, _ -> },
    onDeleteCollection: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf("order") } // order | name_asc | name_desc | newest
    var editingCollection by remember { mutableStateOf<AppCollection?>(null) }
    var pickingItemsCollection by remember { mutableStateOf<AppCollection?>(null) }
    var orderJumpTarget by remember { mutableStateOf<Pair<String, Int>?>(null) }

    val canReorder = search.isBlank() && sortMode == "order"
    val displayedCollections = remember(collections, search, sortMode) {
        val q = search.trim().lowercase()
        val filtered = if (q.isEmpty()) collections else collections.filter { it.title.lowercase().contains(q) }
        when (sortMode) {
            "name_asc" -> filtered.sortedBy { it.title.lowercase() }
            "name_desc" -> filtered.sortedByDescending { it.title.lowercase() }
            "newest" -> filtered.sortedByDescending { it.order }
            else -> filtered.sortedBy { it.order }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "collections_header") {
            Column(modifier = Modifier.fillMaxWidth()) {
                header()
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MovizColors.BgSurface,
                    border = BorderStroke(1.dp, MovizColors.Border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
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
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            placeholder = { Text("Filter collections...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Sort:", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            listOf("order" to "Order #", "name_asc" to "Name A-Z", "name_desc" to "Name Z-A", "newest" to "Newest").forEach { (k, lbl) ->
                                FilterChip(selected = sortMode == k, onClick = { sortMode = k }, label = { Text(lbl, fontSize = 10.sp) })
                            }
                        }
                    }
                }
            }
        }
        items(displayedCollections, key = { it.id }) { col ->
            val colIdx = displayedCollections.indexOfFirst { it.id == col.id }
            var isDragging by remember { mutableStateOf(false) }
            var dragOffsetY by remember { mutableFloatStateOf(0f) }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isDragging) MovizColors.Emerald.copy(alpha = 0.12f) else MovizColors.BgSurface,
                border = BorderStroke(1.dp, if (isDragging) MovizColors.Emerald else MovizColors.Border),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .draggableReorderItem(isDragging, dragOffsetY)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DragHandleButton(
                        enabled = canReorder,
                        canMoveUp = canReorder && colIdx > 0,
                        canMoveDown = canReorder && colIdx in 0 until displayedCollections.lastIndex,
                        stepDp = 72.dp,
                        onMoveUp = { onMoveCollection(col.id, true) },
                        onMoveDown = { onMoveCollection(col.id, false) },
                        onDragStateChange = { d, y -> isDragging = d; dragOffsetY = y }
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(col.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold)
                        if (!col.description.isNullOrBlank()) {
                            Text(col.description, color = MovizColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Box(modifier = if (canReorder) Modifier.clickable { orderJumpTarget = col.id to col.order } else Modifier) {
                            Text("${col.contentIds.size} item(s) • Order #${col.order}", color = MovizColors.Emerald, fontSize = 12.sp)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { pickingItemsCollection = col }) {
                            Icon(Icons.Default.ListAlt, contentDescription = "Manage Items", tint = MovizColors.Sky)
                        }
                        IconButton(onClick = { onMoveCollection(col.id, true) }, enabled = canReorder) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", tint = if (canReorder) MovizColors.TextSecondary else MovizColors.TextMuted)
                        }
                        IconButton(onClick = { onMoveCollection(col.id, false) }, enabled = canReorder) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", tint = if (canReorder) MovizColors.TextSecondary else MovizColors.TextMuted)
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

    orderJumpTarget?.let { (colId, curOrder) ->
        var orderInput by remember(colId) { mutableStateOf(curOrder.toString()) }
        SelectableDialog(onDismissRequest = { orderJumpTarget = null }) {
            Surface(shape = RoundedCornerShape(16.dp), color = MovizColors.BgSurface) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Set Collection Order #", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    OutlinedTextField(
                        value = orderInput,
                        onValueChange = { orderInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Order Number (1+)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { orderJumpTarget = null }) { Text("Cancel") }
                        Button(
                            onClick = {
                                val targetOrder = orderInput.toIntOrNull()
                                if (targetOrder != null && targetOrder >= 1) {
                                    onSetCollectionOrder(colId, targetOrder)
                                    orderJumpTarget = null
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                        ) { Text("Move", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }

    editingCollection?.let { target ->
        var editTitle by remember(target.id) { mutableStateOf(target.title) }
        var editDesc by remember(target.id) { mutableStateOf(target.description.orEmpty()) }
        SelectableDialog(onDismissRequest = { editingCollection = null }) {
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
        EnhancedCollectionItemsDialog(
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
private fun TaxonomySubTab(
    header: @Composable () -> Unit = {},
    state: AdminUiState,
    onOpenManageDialog: () -> Unit,
    onSaveGenre: (String?, String) -> Unit,
    onMoveGenre: (String, Boolean) -> Unit,
    onSetGenreOrder: (String, Int) -> Unit,
    onDeleteGenre: (String) -> Unit,
    onSaveLanguage: (String?, String) -> Unit,
    onMoveLanguage: (String, Boolean) -> Unit,
    onSetLanguageOrder: (String, Int) -> Unit,
    onDeleteLanguage: (String) -> Unit,
    onSaveQuality: (String?, String, String?) -> Unit,
    onMoveQuality: (String, Boolean) -> Unit,
    onSetQualityOrder: (String, Int) -> Unit,
    onDeleteQuality: (String) -> Unit
) {
    var genreInput by remember { mutableStateOf("") }
    var langInput by remember { mutableStateOf("") }
    var qualInput by remember { mutableStateOf("") }
    var qualColor by remember { mutableStateOf("#10B981") }
    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf("order") } // order | name_asc | name_desc | newest
    var orderJumpTarget by remember { mutableStateOf<Triple<String, String, Int>?>(null) }
    var editingQual by remember { mutableStateOf<Quality?>(null) }
    val presetQualityColors = remember {
        listOf(
            "#10B981", "#3B82F6", "#06B6D4", "#8B5CF6", "#EC4899",
            "#F59E0B", "#F97316", "#EF4444", "#84CC16", "#64748B"
        )
    }

    val canReorder = searchQuery.isBlank() && sortMode == "order"
    val qLower = searchQuery.trim().lowercase()

    val sortedGenres = remember(state.genres, qLower, sortMode) {
        val base = if (qLower.isEmpty()) state.genres else state.genres.filter { it.name.lowercase().contains(qLower) }
        when (sortMode) {
            "name_asc" -> base.sortedBy { it.name.lowercase() }
            "name_desc" -> base.sortedByDescending { it.name.lowercase() }
            "newest" -> base.sortedByDescending { it.order }
            else -> base.sortedBy { it.order }
        }
    }
    val sortedLanguages = remember(state.languages, qLower, sortMode) {
        val base = if (qLower.isEmpty()) state.languages else state.languages.filter { it.name.lowercase().contains(qLower) }
        when (sortMode) {
            "name_asc" -> base.sortedBy { it.name.lowercase() }
            "name_desc" -> base.sortedByDescending { it.name.lowercase() }
            "newest" -> base.sortedByDescending { it.order }
            else -> base.sortedBy { it.order }
        }
    }
    val sortedQualities = remember(state.qualities, qLower, sortMode) {
        val base = if (qLower.isEmpty()) state.qualities else state.qualities.filter { it.name.lowercase().contains(qLower) }
        when (sortMode) {
            "name_asc" -> base.sortedBy { it.name.lowercase() }
            "name_desc" -> base.sortedByDescending { it.name.lowercase() }
            "newest" -> base.sortedByDescending { it.order }
            else -> base.sortedBy { it.order }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        header()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(onClick = onOpenManageDialog, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" Open Full Taxonomy Modal (Edit / Rename)", fontSize = 12.sp)
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search genres, languages, qualities...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sort:", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                listOf("order" to "Order #", "name_asc" to "Name A-Z", "name_desc" to "Name Z-A", "newest" to "Newest").forEach { (k, lbl) ->
                    FilterChip(selected = sortMode == k, onClick = { sortMode = k }, label = { Text(lbl, fontSize = 10.sp) })
                }
            }

            Text("Genres (${sortedGenres.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = genreInput, onValueChange = { genreInput = it }, label = { Text("Add Genre") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(onClick = { if (genreInput.isNotBlank()) { onSaveGenre(null, genreInput.trim()); genreInput = "" } }) { Text("Add") }
            }
            sortedGenres.forEachIndexed { idx, g ->
                key("genre_${g.id}") {
                    var isDragging by remember { mutableStateOf(false) }
                    var dragOffsetY by remember { mutableFloatStateOf(0f) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .draggableReorderItem(isDragging, dragOffsetY),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                            DragHandleButton(
                                enabled = canReorder,
                                canMoveUp = canReorder && idx > 0,
                                canMoveDown = canReorder && idx < sortedGenres.lastIndex,
                                stepDp = 42.dp,
                                onMoveUp = { onMoveGenre(g.id, true) },
                                onMoveDown = { onMoveGenre(g.id, false) },
                                onDragStateChange = { d, y -> isDragging = d; dragOffsetY = y }
                            )
                            Box(modifier = if (canReorder) Modifier.clickable { orderJumpTarget = Triple("genre", g.id, g.order) } else Modifier) {
                                StatusBadge(text = "#${g.order}", color = MovizColors.TextSecondary)
                            }
                            Text(g.name, color = MovizColors.TextSecondary)
                        }
                        Row {
                            IconButton(onClick = { onMoveGenre(g.id, true) }, enabled = canReorder, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = if (canReorder) MovizColors.TextSecondary else MovizColors.TextMuted, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { onMoveGenre(g.id, false) }, enabled = canReorder, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = if (canReorder) MovizColors.TextSecondary else MovizColors.TextMuted, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { onDeleteGenre(g.id) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MovizColors.Border)
            Text("Languages (${sortedLanguages.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = langInput, onValueChange = { langInput = it }, label = { Text("Add Language") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(onClick = { if (langInput.isNotBlank()) { onSaveLanguage(null, langInput.trim()); langInput = "" } }) { Text("Add") }
            }
            sortedLanguages.forEachIndexed { idx, l ->
                key("lang_${l.id}") {
                    var isDragging by remember { mutableStateOf(false) }
                    var dragOffsetY by remember { mutableFloatStateOf(0f) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .draggableReorderItem(isDragging, dragOffsetY),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                            DragHandleButton(
                                enabled = canReorder,
                                canMoveUp = canReorder && idx > 0,
                                canMoveDown = canReorder && idx < sortedLanguages.lastIndex,
                                stepDp = 42.dp,
                                onMoveUp = { onMoveLanguage(l.id, true) },
                                onMoveDown = { onMoveLanguage(l.id, false) },
                                onDragStateChange = { d, y -> isDragging = d; dragOffsetY = y }
                            )
                            Box(modifier = if (canReorder) Modifier.clickable { orderJumpTarget = Triple("language", l.id, l.order) } else Modifier) {
                                StatusBadge(text = "#${l.order}", color = MovizColors.TextSecondary)
                            }
                            Text(l.name, color = MovizColors.TextSecondary)
                        }
                        Row {
                            IconButton(onClick = { onMoveLanguage(l.id, true) }, enabled = canReorder, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = if (canReorder) MovizColors.TextSecondary else MovizColors.TextMuted, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { onMoveLanguage(l.id, false) }, enabled = canReorder, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = if (canReorder) MovizColors.TextSecondary else MovizColors.TextMuted, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { onDeleteLanguage(l.id) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MovizColors.Border)
            Text("Print Qualities (${sortedQualities.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold)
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
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                presetQualityColors.forEach { hex ->
                    val isSel = qualColor.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(parseHexColorOrDefault(hex, MovizColors.Emerald))
                            .clickable { qualColor = hex },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSel) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                        }
                    }
                }
                StatusBadge(
                    text = qualInput.ifBlank { "Preview" },
                    color = parseHexColorOrDefault(qualColor, MovizColors.Emerald)
                )
            }
            sortedQualities.forEachIndexed { idx, q ->
                key("qual_${q.id}") {
                    var isDragging by remember { mutableStateOf(false) }
                    var dragOffsetY by remember { mutableFloatStateOf(0f) }
                    val qColor = parseHexColorOrDefault(q.color, MovizColors.Emerald)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .draggableReorderItem(isDragging, dragOffsetY),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                            DragHandleButton(
                                enabled = canReorder,
                                canMoveUp = canReorder && idx > 0,
                                canMoveDown = canReorder && idx < sortedQualities.lastIndex,
                                stepDp = 42.dp,
                                onMoveUp = { onMoveQuality(q.id, true) },
                                onMoveDown = { onMoveQuality(q.id, false) },
                                onDragStateChange = { d, y -> isDragging = d; dragOffsetY = y }
                            )
                            Box(modifier = if (canReorder) Modifier.clickable { orderJumpTarget = Triple("quality", q.id, q.order) } else Modifier) {
                                StatusBadge(text = "#${q.order}", color = MovizColors.TextSecondary)
                            }
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(qColor)
                                    .clickable { editingQual = q }
                            )
                            StatusBadge(text = q.name, color = qColor)
                            if (!q.color.isNullOrBlank()) {
                                Text(q.color, color = MovizColors.TextMuted, fontSize = 10.sp)
                            }
                        }
                        Row {
                            IconButton(onClick = { onMoveQuality(q.id, true) }, enabled = canReorder, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = if (canReorder) MovizColors.TextSecondary else MovizColors.TextMuted, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { onMoveQuality(q.id, false) }, enabled = canReorder, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = if (canReorder) MovizColors.TextSecondary else MovizColors.TextMuted, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { editingQual = q }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Quality Color", tint = MovizColors.Sky, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { onDeleteQuality(q.id) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    editingQual?.let { qItem ->
        var editName by remember(qItem.id) { mutableStateOf(qItem.name) }
        var editHex by remember(qItem.id) { mutableStateOf(qItem.color?.ifBlank { "#10B981" } ?: "#10B981") }
        SelectableDialog(onDismissRequest = { editingQual = null }) {
            Surface(shape = RoundedCornerShape(16.dp), color = MovizColors.BgSurface) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Edit Print Quality & Color", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        StatusBadge(text = editName.ifBlank { "Preview" }, color = parseHexColorOrDefault(editHex, MovizColors.Emerald))
                    }
                    OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text("Quality Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = editHex, onValueChange = { editHex = it }, label = { Text("Badge Color Hex") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        presetQualityColors.forEach { hex ->
                            val isSel = editHex.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(parseHexColorOrDefault(hex, MovizColors.Emerald))
                                    .clickable { editHex = hex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSel) {
                                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Color.White))
                                }
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { editingQual = null }) { Text("Cancel") }
                        Button(
                            onClick = {
                                if (editName.isNotBlank()) {
                                    onSaveQuality(qItem.id, editName.trim(), editHex.trim().ifBlank { "#10B981" })
                                    editingQual = null
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                        ) { Text("Save", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }

    orderJumpTarget?.let { (kind, itemId, curOrder) ->
        var orderInput by remember(itemId) { mutableStateOf(curOrder.toString()) }
        SelectableDialog(onDismissRequest = { orderJumpTarget = null }) {
            Surface(shape = RoundedCornerShape(16.dp), color = MovizColors.BgSurface) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Set Position Order #", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    OutlinedTextField(
                        value = orderInput,
                        onValueChange = { orderInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Order Number (1+)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { orderJumpTarget = null }) { Text("Cancel") }
                        Button(
                            onClick = {
                                val targetOrder = orderInput.toIntOrNull()
                                if (targetOrder != null && targetOrder >= 1) {
                                    when (kind) {
                                        "genre" -> onSetGenreOrder(itemId, targetOrder)
                                        "language" -> onSetLanguageOrder(itemId, targetOrder)
                                        "quality" -> onSetQualityOrder(itemId, targetOrder)
                                    }
                                    orderJumpTarget = null
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                        ) { Text("Move", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}
