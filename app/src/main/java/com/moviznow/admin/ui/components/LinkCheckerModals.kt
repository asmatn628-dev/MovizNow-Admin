package com.moviznow.admin.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.firebase.LinkCheckerUtils
import com.moviznow.admin.data.model.BatchReviewItem
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.DomainSettings
import com.moviznow.admin.data.model.ExtractedLinkCandidate
import com.moviznow.admin.data.model.LinkCheckResult
import com.moviznow.admin.data.model.LinkDef
import com.moviznow.admin.data.remote.ApiClient
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.viewmodel.AdminUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val CLIP_URL_REGEX = Regex("""https?://[^\s"'<>]+""", RegexOption.IGNORE_CASE)
private val SERIES_HINT_REGEX = Regex("""s\d{1,2}e\d{1,2}|season\s*\d+|episode""", RegexOption.IGNORE_CASE)
private val SIZE_CLEAN_REGEX = Regex("[^0-9.]")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LinkCheckerModalDialog(
    state: AdminUiState,
    targetContent: ContentItem? = null,
    initialQuery: String = "",
    initialSection: Int = 0,
    seasonNumberFilter: Int? = null,
    onDismiss: () -> Unit,
    onInspectLinks: (String, ContentItem?) -> Unit,
    onRunWaterfall: (String) -> Unit,
    onStop: () -> Unit,
    onLoadCatalogPosts: (provider: String, query: String, page: Int) -> Unit,
    onCancelCatalogLoad: () -> Unit = {},
    onAddLinksToContent: (List<LinkDef>) -> Unit,
    onOpenBatchReview: () -> Unit,
    onSaveDomainSettings: (DomainSettings, () -> Unit) -> Unit,
    onFetchMDriveSubEpisodes: (String) -> Unit = {},
    onRetryUrls: (List<String>, ContentItem?) -> Unit = { _, _ -> },
    onClearResults: () -> Unit = {},
    initialInputMode: String = "urls",
    initialAutoStartWaterfall: Boolean = false,
    initialAutoStartInspect: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var inputMode by remember(initialInputMode) { mutableStateOf(initialInputMode) } // urls | waterfall
    var autoWaterfall by remember(initialAutoStartWaterfall) { mutableStateOf(initialAutoStartWaterfall) }
    var autoClipboard by remember { mutableStateOf(false) }
    var lastObservedClip by remember { mutableStateOf("") }
    var inputText by remember(initialQuery) { mutableStateOf(initialQuery) }
    var activeSection by remember(initialSection) { mutableIntStateOf(initialSection) } // 0 = Checker/Waterfall, 1 = Provider Explorer
    var selectedResultFilter by remember { mutableStateOf("all") } // all | working | broken | recovery | non_hubcloud | sample | hevc | dual | no_pd | 480p | 720p | 1080p | 4k | warnings
    var resultGroupBy by remember(targetContent?.id, seasonNumberFilter) {
        mutableStateOf(if (targetContent?.type == "series" || seasonNumberFilter != null) "series" else "flat")
    } // flat | series | quality | episode
    var selectedUrls by remember { mutableStateOf(setOf<String>()) }
    var showLogs by remember { mutableStateOf(false) }
    var showDomainDialog by remember { mutableStateOf(false) }

    // Catalog Explorer state
    var explorerProvider by remember { mutableStateOf(state.catalogActiveProvider.ifBlank { "FilmyGo" }) }
    var explorerQuery by remember(initialQuery) { mutableStateOf(initialQuery.trim()) }
    var explorerPage by remember { mutableIntStateOf(state.catalogCurrentPage.coerceAtLeast(1)) }
    var pageJumpInput by remember { mutableStateOf("") }
    var explorerLibFilter by remember { mutableStateOf("all") } // all | missing | available
    var explorerCompactView by remember { mutableStateOf(false) }
    var selectedPostUrls by remember { mutableStateOf(setOf<String>()) }
    var skymoviesVisibleLimit by remember { mutableIntStateOf(25) }

    // Hits Hierarchy state
    var selectedPostHits by remember { mutableStateOf<List<ExtractedLinkCandidate>>(emptyList()) }
    var selectedPostTitle by remember { mutableStateOf<String?>(null) }
    var selectedPostProvider by remember { mutableStateOf<String?>(null) }
    var seriesAutoSelectNotice by remember { mutableStateOf<String?>(null) }
    var isLoadingPostHits by remember { mutableStateOf(false) }
    var fetchingHitUrls by remember { mutableStateOf(setOf<String>()) }
    var hitTypeFilter by remember { mutableStateOf("all") } // all | packs | episodes
    var hitQualityFilter by remember { mutableStateOf("all") } // all | 480p | 720p | 1080p | 2160p
    var selectedHitUrls by remember { mutableStateOf(setOf<String>()) }
    var expandedMDriveUrls by remember { mutableStateOf(setOf<String>()) }
    var collapsedSeasons by remember { mutableStateOf(setOf<Int?>()) }

    LaunchedEffect(state.catalogCurrentPage) {
        explorerPage = state.catalogCurrentPage.coerceAtLeast(1)
    }

    LaunchedEffect(state.catalogPosts, explorerProvider, explorerPage) {
        skymoviesVisibleLimit = 25
    }

    LaunchedEffect(initialAutoStartWaterfall, initialAutoStartInspect, initialQuery, initialInputMode) {
        if (initialAutoStartInspect && initialQuery.contains("http", true) && !state.isRunningLinkChecker) {
            inputMode = "urls"
            onInspectLinks(initialQuery, targetContent)
        } else if (initialAutoStartWaterfall && initialQuery.isNotBlank() && !state.isRunningLinkChecker) {
            inputMode = "waterfall"
            onRunWaterfall(initialQuery)
        }
    }

    // Auto-select working results when a scan/waterfall finishes (matching Web LinkCheckerModal)
    var wasRunning by remember { mutableStateOf(state.isRunningLinkChecker) }
    LaunchedEffect(state.isRunningLinkChecker, state.linkCheckerResults.size) {
        if (wasRunning && !state.isRunningLinkChecker) {
            if (state.linkCheckerResults.isNotEmpty() && selectedUrls.isEmpty()) {
                selectedUrls = state.linkCheckerResults.filter { it.ok && !it.isSample }.map { it.url }.toSet()
            }
        }
        wasRunning = state.isRunningLinkChecker
    }

    // Only switch to Provider Explorer when a new inspect action explicitly populates search results
    var lastAutoExplorerSeq by remember { mutableIntStateOf(state.catalogAutoOpenExplorerSeq) }
    LaunchedEffect(state.catalogAutoOpenExplorerSeq) {
        if (state.catalogAutoOpenExplorerSeq > lastAutoExplorerSeq) {
            lastAutoExplorerSeq = state.catalogAutoOpenExplorerSeq
            activeSection = 1
        }
    }

    LaunchedEffect(autoClipboard) {
        while (autoClipboard) {
            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clipText = cb.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty().trim()
            if (clipText.isNotBlank() && clipText != lastObservedClip && clipText.contains("http", true)) {
                lastObservedClip = clipText
                val incomingUrls = CLIP_URL_REGEX
                    .findAll(clipText).map { it.value.trim() }.toList()
                val existing = CLIP_URL_REGEX
                    .findAll(inputText).map { it.value.trim() }.toSet()
                val fresh = incomingUrls.filterNot { existing.contains(it) }
                if (fresh.isNotEmpty()) {
                    inputText = if (inputText.isBlank()) fresh.joinToString("\n") else "$inputText\n${fresh.joinToString("\n")}"
                    inputMode = "urls"
                    Toast.makeText(context, "Clipboard detected +${fresh.size} URL(s)", Toast.LENGTH_SHORT).show()
                }
            }
            delay(3000L)
        }
    }

    LaunchedEffect(activeSection) {
        if (activeSection == 1 && state.catalogPosts.isEmpty() && !state.isLoadingCatalog && state.catalogError == null) {
            onLoadCatalogPosts(explorerProvider, explorerQuery, explorerPage)
        }
    }

    val filteredResults = remember(state.linkCheckerResults, selectedResultFilter) {
        when (selectedResultFilter) {
            "working" -> state.linkCheckerResults.filter { it.ok }
            "broken" -> state.linkCheckerResults.filter { !it.ok }
            "recovery" -> state.linkCheckerResults.filter { !it.ok || it.statusLabel in setOf("SMALL_FILE", "MISSING_FILENAME", "MISSING_METADATA", "SIZE_MISMATCH", "REDIRECT") }
            "missing_meta" -> state.linkCheckerResults.filter { it.statusLabel in setOf("MISSING_METADATA", "MISSING_FILENAME") }
            "size_mismatch" -> state.linkCheckerResults.filter { it.statusLabel in setOf("SIZE_MISMATCH", "SMALL_FILE") }
            "non_hubcloud" -> state.linkCheckerResults.filter { !ChunkCodec.isHubcloudLibraryLink(it.url) }
            "sample" -> state.linkCheckerResults.filter { it.isSample }
            "hevc" -> state.linkCheckerResults.filter { it.isHevc }
            "dual" -> state.linkCheckerResults.filter { it.isDual }
            "no_pd" -> state.linkCheckerResults.filter { ChunkCodec.isMissingPixeldrain(it) }
            "480p" -> state.linkCheckerResults.filter { LinkCheckerUtils.getItemQualityCategory(it) == "480p" }
            "720p" -> state.linkCheckerResults.filter { LinkCheckerUtils.getItemQualityCategory(it) == "720p" }
            "1080p" -> state.linkCheckerResults.filter { LinkCheckerUtils.getItemQualityCategory(it) == "1080p" }
            "4k" -> state.linkCheckerResults.filter {
                val q = LinkCheckerUtils.getItemQualityCategory(it)
                q == "2160p" || q.contains("4k", true)
            }
            "warnings" -> state.linkCheckerResults.filter { it.mismatchWarnings.isNotEmpty() }
            else -> state.linkCheckerResults
        }
    }

    // Off-main-thread gallery availability check (prevents opening freeze on large content libraries)
    val postsWithAvailability by produceState(
        initialValue = state.catalogPosts,
        state.catalogPosts,
        state.contentList,
        state.qualities,
        state.languages,
        activeSection
    ) {
        val rawPosts = state.catalogPosts
        if (rawPosts.isEmpty() || activeSection != 1) {
            value = rawPosts
        } else {
            value = withContext(Dispatchers.Default) {
                val titleIndex = LinkCheckerUtils.buildContentTitleIndex(state.contentList)
                rawPosts.map { post ->
                    val avail = LinkCheckerUtils.checkGalleryAvailability(
                        postTitle = post.title,
                        contentList = state.contentList,
                        qualities = state.qualities,
                        languages = state.languages,
                        titleIndex = titleIndex
                    )
                    post.copy(
                        isAvailableInLibrary = avail.isAvailable,
                        matchedContentId = avail.matchedContent?.id,
                        matchedContentTitle = avail.matchedContent?.title,
                        availabilityReason = avail.reason,
                        availabilityBadge = avail.badgeLabel,
                        matchedContentYear = avail.matchedContent?.year,
                        parsedTitle = avail.parsed.title.takeIf { it.isNotBlank() } ?: post.parsedTitle,
                        parsedSeason = avail.parsed.season ?: post.parsedSeason,
                        parsedEpisode = avail.parsed.episode ?: post.parsedEpisode
                    )
                }
            }
        }
    }

    val filteredPosts = remember(postsWithAvailability, explorerLibFilter) {
        when (explorerLibFilter) {
            "missing" -> postsWithAvailability.filter { !it.isAvailableInLibrary }
            "available" -> postsWithAvailability.filter { it.isAvailableInLibrary }
            else -> postsWithAvailability
        }
    }

    val filteredHits = remember(selectedPostHits, hitTypeFilter, hitQualityFilter, seasonNumberFilter) {
        selectedPostHits.filter { h ->
            val seasonMatch = seasonNumberFilter == null || h.season == null || h.season == seasonNumberFilter
            val isEp = LinkCheckerUtils.isHitSingleEpisode(h)
            val isPack = LinkCheckerUtils.isHitZipOrPack(h) || !isEp
            val typeMatch = when (hitTypeFilter) {
                "packs" -> isPack
                "episodes" -> isEp
                else -> true
            }
            val qCat = LinkCheckerUtils.getHitQualityCategory(h)
            val qualMatch = when (hitQualityFilter) {
                "480p" -> qCat == "480p"
                "720p" -> qCat == "720p"
                "1080p" -> qCat == "1080p"
                "2160p" -> qCat == "2160p"
                else -> true
            }
            seasonMatch && typeMatch && qualMatch
        }
    }

    fun loadHitsForPost(postTitle: String, postProvider: String, postUrl: String) {
        selectedPostTitle = postTitle
        selectedPostProvider = postProvider
        seriesAutoSelectNotice = null
        isLoadingPostHits = true
        selectedHitUrls = emptySet()
        hitQualityFilter = "all"
        hitTypeFilter = "all"
        scope.launch {
            val hits = ApiClient.scrapeProviderPostLinks(postProvider, postUrl).getOrDefault(emptyList())
            val expanded = mutableListOf<ExtractedLinkCandidate>()
            for (h in hits.take(24)) {
                val lower = h.url.lowercase(Locale.US)
                if (lower.contains("gdflix") || ChunkCodec.isHubcloudRecoveryLink(h.url)) continue
                when {
                    lower.contains("mdrive.lol") || lower.contains("mdrvie.lol") -> {
                        expanded.add(h)
                        val mSubs = ApiClient.extractMDrive(h.url).getOrDefault(emptyList())
                        if (mSubs.size == 1) {
                            expanded.removeAt(expanded.lastIndex)
                            expanded.add(mSubs.first())
                        } else {
                            expanded.addAll(mSubs)
                        }
                    }
                    lower.contains("howblogs.xyz") || lower.contains("sky-blogs.xyz") || lower.contains("filesdl.") || lower.contains("linkmake.") -> {
                        val unwrapped = ApiClient.unwrapIntermediateLink(h.url)
                        expanded.add(h.copy(url = unwrapped))
                    }
                    else -> expanded.add(h)
                }
            }
            val sortedHits = LinkCheckerUtils.sortHitsByEpisodeAndQuality(
                expanded.distinctBy { ChunkCodec.normalizeUrl(it.url) }
            )
            selectedPostHits = sortedHits

            val isMdOrHd = postProvider.contains("moviesdrive", true) ||
                postProvider.contains("hdhub4u", true) ||
                postUrl.contains("moviesdrive", true) ||
                postUrl.contains("hdhub4u", true)
            if (isMdOrHd && LinkCheckerUtils.isSeriesPostOrHits(sortedHits, postUrl)) {
                val autoRes = LinkCheckerUtils.selectMoviesdriveOrHdhub4uSeriesLinks(sortedHits, postUrl)
                if (autoRes.canAutoSelect && autoRes.selectedHits.isNotEmpty()) {
                    selectedHitUrls = autoRes.selectedHits.map { it.url }.toSet()
                    seriesAutoSelectNotice = "Auto-selected ${autoRes.selectedHits.size} balanced series link(s) (480p/720p/1080p packs + 720p EPs)."
                } else if (!autoRes.reason.isNullOrBlank()) {
                    seriesAutoSelectNotice = "Manual review needed: ${autoRes.reason}"
                }
            }
            isLoadingPostHits = false
        }
    }

    val sectionTabsRow: @Composable () -> Unit = {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = activeSection == 0,
                onClick = { activeSection = 0 },
                label = { Text("Inspector & Waterfall", fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MovizColors.Emerald.copy(alpha = 0.2f), selectedLabelColor = MovizColors.Emerald)
            )
            FilterChip(
                selected = activeSection == 1,
                onClick = { activeSection = 1 },
                label = { Text("Provider Explorer", fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MovizColors.Sky.copy(alpha = 0.2f), selectedLabelColor = MovizColors.Sky)
            )
            if (state.batchReviewItems.isNotEmpty()) {
                OutlinedButton(
                    onClick = onOpenBatchReview,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                ) {
                    Text("Review (${state.batchReviewItems.size})", fontSize = 11.sp, color = MovizColors.Amber, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    SelectableDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        selectable = false
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(8.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                // Compact top title bar only (controls below scroll naturally with content)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("LinkCheckerModal & Scraper", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (seasonNumberFilter != null) {
                                StatusBadge(text = "S$seasonNumberFilter", color = MovizColors.Amber)
                            }
                        }
                        Text(
                            targetContent?.let { "Target: ${it.title} (${it.year})" } ?: "5-Stage Waterfall • HubCloud Inspector • Explorer",
                            color = MovizColors.TextSecondary,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { showDomainDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "Site Domains", tint = MovizColors.Amber, modifier = Modifier.size(14.dp))
                            Text(" Site Domains", fontSize = 10.sp, color = MovizColors.Amber)
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }
                }
                HorizontalDivider(color = MovizColors.Border)
                // Always-visible pinned section tabs so users can never get stuck in Provider Explorer while scrolled
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    sectionTabsRow()
                }
                HorizontalDivider(color = MovizColors.Border.copy(alpha = 0.6f))

                if (activeSection == 0) {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(key = "checker_input_controls") {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = inputMode == "urls",
                                    onClick = { inputMode = "urls" },
                                    label = { Text("Check URLs", fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = inputMode == "waterfall",
                                    onClick = { inputMode = "waterfall" },
                                    label = { Text("5-Stage Waterfall", fontSize = 11.sp) }
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Auto-Waterfall", color = MovizColors.TextSecondary, fontSize = 10.sp)
                                Switch(
                                    checked = autoWaterfall,
                                    onCheckedChange = { enabled ->
                                        autoWaterfall = enabled
                                        if (enabled) {
                                            inputMode = "waterfall"
                                            if (inputText.isNotBlank() && !state.isRunningLinkChecker) {
                                                onRunWaterfall(inputText)
                                            }
                                        }
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Amber)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Auto-Clipboard (3s)", color = if (autoClipboard) MovizColors.Emerald else MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Switch(
                                    checked = autoClipboard,
                                    onCheckedChange = { autoClipboard = it },
                                    colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald)
                                )
                            }
                            if (autoClipboard) {
                                StatusBadge(text = "LISTENING", color = MovizColors.Emerald)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                            OutlinedTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                label = {
                                    SingleLineFieldLabel(
                                        if (inputMode == "urls") "Paste HubCloud / MDrive / Download URLs"
                                        else "Enter Movie/Series Titles (one per line)"
                                    )
                                },
                                minLines = 3,
                                maxLines = 5,
                                modifier = Modifier.weight(1f)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = {
                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val clipText = cb.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                        if (clipText.isNotBlank()) {
                                            inputText = if (inputText.isBlank()) clipText else "$inputText\n$clipText"
                                            if (clipText.contains("http", true)) {
                                                inputMode = "urls"
                                            }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.ContentPaste, contentDescription = "Paste Clipboard", tint = MovizColors.Sky)
                                }
                                if (inputText.isNotBlank()) {
                                    IconButton(onClick = { inputText = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear", tint = MovizColors.TextMuted)
                                    }
                                }
                            }
                        }

                        val detectedUrlCount = remember(inputText) {
                            CLIP_URL_REGEX.findAll(inputText).map { it.value }.distinct().count()
                        }
                        val detectedLineCount = remember(inputText) {
                            inputText.lines().count { it.isNotBlank() }
                        }
                        val inferredInputType = remember(targetContent, inputText, inputMode) {
                            when {
                                targetContent != null -> targetContent.type.replaceFirstChar { it.uppercaseChar() }
                                inputMode == "waterfall" -> "Title Batch"
                                SERIES_HINT_REGEX.containsMatchIn(inputText) -> "Series"
                                detectedUrlCount > 0 -> "Movie / Direct"
                                else -> "Auto"
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Detected type: $inferredInputType • $detectedUrlCount URL(s) • $detectedLineCount line(s)",
                                color = MovizColors.TextSecondary,
                                fontSize = 10.sp
                            )
                        }

                        // Quick Provider Explorer Jump Pills
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Explore:", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            listOf("FilmyGo", "MoviesDrive", "HDHub4U", "SkyMoviesHD", "FilmyFly").forEach { prov ->
                                OutlinedButton(
                                    onClick = {
                                        val q = initialQuery.ifBlank { inputText.lines().firstOrNull()?.trim().orEmpty() }
                                        explorerProvider = prov
                                        explorerQuery = q
                                        explorerPage = 1
                                        activeSection = 1
                                        onLoadCatalogPosts(prov, q, 1)
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(26.dp)
                                ) {
                                    Text(prov, fontSize = 10.sp, color = MovizColors.Sky)
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (state.isRunningLinkChecker) {
                                Button(
                                    onClick = onStop,
                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" Stop Running Job", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            } else {
                                Button(
                                    onClick = {
                                        selectedUrls = emptySet()
                                        val hasUrls = detectedUrlCount > 0
                                        if (hasUrls) {
                                            inputMode = "urls"
                                            onInspectLinks(inputText, targetContent)
                                        } else {
                                            inputMode = "waterfall"
                                            onRunWaterfall(inputText)
                                        }
                                    },
                                    enabled = inputText.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(
                                        if (detectedUrlCount > 0) " Extract & Check ($detectedUrlCount)"
                                        else " Run 5-Stage Waterfall",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                            OutlinedButton(onClick = { showLogs = !showLogs }) {
                                Text("Logs (${state.linkCheckerLogs.size})", fontSize = 11.sp)
                            }
                        }
                            }
                        }

                        if (state.isRunningLinkChecker) {
                            item(key = "checker_running_banner") {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MovizColors.Emerald.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    LinearProgressIndicator(
                                        color = MovizColors.Emerald,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text(
                                        text = state.linkCheckerLogs.lastOrNull() ?: "Running LinkChecker / 5-Stage Waterfall...",
                                        color = MovizColors.Emerald,
                                        fontSize = 11.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            }
                        }

                        if (showLogs && state.linkCheckerLogs.isNotEmpty()) {
                            item(key = "checker_logs_panel") {
                            Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgPrimary, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    state.linkCheckerLogs.takeLast(15).forEach { line ->
                                        Text(line, color = MovizColors.TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                    }
                                }
                            }
                            }
                        }

                        if (state.linkCheckerResults.isNotEmpty()) {
                            item(key = "checker_results_toolbar") {
                            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val allRes = state.linkCheckerResults
                            val brokenUrls = allRes.filter { !it.ok }.map { it.url }
                            val missingPdUrls = allRes.filter { ChunkCodec.isMissingPixeldrain(it) }.map { it.url }
                            val warningsCount = allRes.count { it.mismatchWarnings.isNotEmpty() }
                            val missingMetaCount = allRes.count { it.statusLabel in setOf("MISSING_METADATA", "MISSING_FILENAME") }
                            val sizeMismatchCount = allRes.count { it.statusLabel in setOf("SIZE_MISMATCH", "SMALL_FILE") }

                            HorizontalDivider(color = MovizColors.Border)

                            // 12-Tile Interactive Stats / Filter Grid
                            val tiles = listOf(
                                Triple("working", "Working", allRes.count { it.ok } to MovizColors.Emerald),
                                Triple("broken", "Broken", brokenUrls.size to MovizColors.Red),
                                Triple("recovery", "Recovery", allRes.count { !it.ok || it.statusLabel in setOf("SMALL_FILE", "MISSING_FILENAME", "MISSING_METADATA", "SIZE_MISMATCH", "REDIRECT") } to MovizColors.Amber),
                                Triple("non_hubcloud", "Non-HC", allRes.count { !ChunkCodec.isHubcloudLibraryLink(it.url) } to MovizColors.Purple),
                                Triple("sample", "Sample", allRes.count { it.isSample } to MovizColors.Pink),
                                Triple("hevc", "HEVC", allRes.count { it.isHevc } to MovizColors.Purple),
                                Triple("dual", "Dual", allRes.count { it.isDual } to MovizColors.Cyan),
                                Triple("no_pd", "No PD", missingPdUrls.size to MovizColors.Amber),
                                Triple("480p", "480p", allRes.count { LinkCheckerUtils.getItemQualityCategory(it) == "480p" } to MovizColors.Sky),
                                Triple("720p", "720p", allRes.count { LinkCheckerUtils.getItemQualityCategory(it) == "720p" } to MovizColors.Sky),
                                Triple("1080p", "1080p", allRes.count { LinkCheckerUtils.getItemQualityCategory(it) == "1080p" } to MovizColors.Emerald),
                                Triple("4k", "4K", allRes.count {
                                    val q = LinkCheckerUtils.getItemQualityCategory(it)
                                    q == "2160p" || q.contains("4k", true)
                                } to MovizColors.Amber)
                            )

                            tiles.chunked(4).forEach { rowTiles ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    rowTiles.forEach { (key, label, countAndColor) ->
                                        val (cnt, tileColor) = countAndColor
                                        val isActive = selectedResultFilter == key
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isActive) tileColor.copy(alpha = 0.22f) else MovizColors.BgElevated,
                                            border = BorderStroke(
                                                1.dp,
                                                if (isActive) tileColor else MovizColors.Border
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable {
                                                    selectedResultFilter = if (isActive) "all" else key
                                                }
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(vertical = 5.dp, horizontal = 4.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(
                                                    "$cnt",
                                                    color = if (cnt > 0 || isActive) tileColor else MovizColors.TextMuted,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 13.sp
                                                )
                                                Text(
                                                    label,
                                                    color = if (isActive) MovizColors.TextPrimary else MovizColors.TextSecondary,
                                                    fontSize = 9.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // All Reset + Warnings + Missing Meta + Size Mismatch + Grouping + Retry Failed / Missing PD
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = selectedResultFilter == "all",
                                    onClick = { selectedResultFilter = "all" },
                                    label = { Text("All (${allRes.size})", fontSize = 10.sp) }
                                )
                                if (warningsCount > 0) {
                                    FilterChip(
                                        selected = selectedResultFilter == "warnings",
                                        onClick = { selectedResultFilter = if (selectedResultFilter == "warnings") "all" else "warnings" },
                                        label = { Text("Warnings ($warningsCount)", fontSize = 10.sp, color = MovizColors.Amber) }
                                    )
                                }
                                if (missingMetaCount > 0) {
                                    FilterChip(
                                        selected = selectedResultFilter == "missing_meta",
                                        onClick = { selectedResultFilter = if (selectedResultFilter == "missing_meta") "all" else "missing_meta" },
                                        label = { Text("Missing Meta ($missingMetaCount)", fontSize = 10.sp, color = MovizColors.Amber) }
                                    )
                                }
                                if (sizeMismatchCount > 0) {
                                    FilterChip(
                                        selected = selectedResultFilter == "size_mismatch",
                                        onClick = { selectedResultFilter = if (selectedResultFilter == "size_mismatch") "all" else "size_mismatch" },
                                        label = { Text("Size Issues ($sizeMismatchCount)", fontSize = 10.sp, color = MovizColors.Red) }
                                    )
                                }
                                listOf("series" to "Series Tree", "flat" to "Flat", "quality" to "By Quality", "episode" to "By Episode").forEach { (gKey, gLbl) ->
                                    FilterChip(
                                        selected = resultGroupBy == gKey,
                                        onClick = { resultGroupBy = gKey },
                                        label = { Text(gLbl, fontSize = 10.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MovizColors.Sky.copy(alpha = 0.2f),
                                            selectedLabelColor = MovizColors.Sky
                                        )
                                    )
                                }
                                if (brokenUrls.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = { onRetryUrls(brokenUrls, targetContent) },
                                        enabled = !state.isRunningLinkChecker,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(13.dp))
                                        Text(" Retry Failed (${brokenUrls.size})", fontSize = 10.sp, color = MovizColors.Red)
                                    }
                                }
                                if (missingPdUrls.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = { onRetryUrls(missingPdUrls, targetContent) },
                                        enabled = !state.isRunningLinkChecker,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(13.dp))
                                        Text(" Retry No-PD (${missingPdUrls.size})", fontSize = 10.sp, color = MovizColors.Amber)
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = {
                                    selectedUrls = filteredResults.filter { r ->
                                        r.ok && (!ChunkCodec.isHubcloudLibraryLink(r.url) || r.hasPixeldrain || r.candidates.any { c -> c.text.contains("pixel", true) })
                                    }.map { it.url }.toSet()
                                }) { Text("Eligible PD", fontSize = 10.sp, color = MovizColors.Cyan) }
                                TextButton(onClick = {
                                    selectedUrls = filteredResults.filter { it.ok }.map { it.url }.toSet()
                                }) { Text("Select Working", fontSize = 10.sp, color = MovizColors.Emerald) }
                                TextButton(onClick = {
                                    selectedUrls = filteredResults.filter { r ->
                                        val isPack = r.isFullSeasonZip || r.isFullSeasonMkv || ChunkCodec.isEpisodeRangeText("${r.fileName.orEmpty()} ${r.url}")
                                        r.ok && (r.episode != null && !isPack)
                                    }.map { it.url }.toSet()
                                }) { Text("Episodes", fontSize = 10.sp, color = MovizColors.Sky) }
                                TextButton(onClick = {
                                    selectedUrls = filteredResults.filter { r ->
                                        val isPack = r.isFullSeasonZip || r.isFullSeasonMkv || ChunkCodec.isEpisodeRangeText("${r.fileName.orEmpty()} ${r.url}")
                                        r.ok && isPack
                                    }.map { it.url }.toSet()
                                }) { Text("Packs", fontSize = 10.sp, color = MovizColors.Purple) }
                                listOf("480p", "720p", "1080p", "4K").forEach { qLbl ->
                                    TextButton(onClick = {
                                        selectedUrls = filteredResults.filter { r ->
                                            val cat = ChunkCodec.getItemQualityCategory(r)
                                            r.ok && (cat.equals(qLbl, true) || (qLbl == "4K" && cat == "2160p"))
                                        }.map { it.url }.toSet()
                                    }) { Text(qLbl, fontSize = 10.sp, color = MovizColors.Amber) }
                                }
                                TextButton(onClick = {
                                    val working = filteredResults.filter { it.ok }.joinToString("\n") { it.url }
                                    if (working.isNotBlank()) {
                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cb.setPrimaryClip(ClipData.newPlainText("Working Links", working))
                                        Toast.makeText(context, "Copied ${filteredResults.count { it.ok }} working URLs", Toast.LENGTH_SHORT).show()
                                    }
                                }) { Text("Copy Working", fontSize = 10.sp, color = MovizColors.Cyan) }
                                TextButton(onClick = {
                                    selectedUrls = emptySet()
                                    onClearResults()
                                }) { Text("Reset", fontSize = 10.sp, color = MovizColors.Red) }
                                if (selectedUrls.isNotEmpty()) {
                                    TextButton(onClick = { selectedUrls = emptySet() }) {
                                        Text("Clear (${selectedUrls.size})", fontSize = 10.sp, color = MovizColors.TextMuted)
                                    }
                                }
                            }

                            if (selectedUrls.isNotEmpty()) {
                                Button(
                                    onClick = {
                                        val chosen = state.linkCheckerResults.filter { selectedUrls.contains(it.url) }.mapIndexed { idx, r ->
                                            buildLinkDefFromCheck(r, state.domainSettings.hubcloud, idx, seasonNumberFilter)
                                        }
                                        onAddLinksToContent(chosen)
                                        selectedUrls = emptySet()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Text(" Add Selected (${selectedUrls.size}) to Content", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            }
                            }

                            when (resultGroupBy) {
                                "series" -> {
                                    val isPackCheck: (LinkCheckResult) -> Boolean = { r ->
                                        r.isFullSeasonZip || r.isFullSeasonMkv ||
                                            r.url.contains(".zip", true) ||
                                            (r.fileName?.contains(".zip", true) == true) ||
                                            ChunkCodec.isEpisodeRangeText("${r.fileName.orEmpty()} ${r.url}")
                                    }
                                    val packsList = filteredResults.filter { isPackCheck(it) }
                                    val episodesList = filteredResults.filter { !isPackCheck(it) && (it.episode != null || it.season != null) }
                                    val otherList = filteredResults.filter { !isPackCheck(it) && it.episode == null && it.season == null }

                                    if (packsList.isNotEmpty()) {
                                        item(key = "hdr_packs") {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MovizColors.Purple.copy(alpha = 0.14f),
                                                border = BorderStroke(1.dp, MovizColors.Purple.copy(alpha = 0.4f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text("Complete Season Packs (${packsList.size})", color = MovizColors.Purple, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                    TextButton(
                                                        onClick = {
                                                            selectedUrls = selectedUrls + packsList.filter { it.ok }.map { it.url }
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                                        modifier = Modifier.height(24.dp)
                                                    ) { Text("+ Select Working Packs", fontSize = 10.sp, color = MovizColors.Emerald) }
                                                }
                                            }
                                        }
                                        val packsBySeason = packsList.groupBy { it.season ?: seasonNumberFilter ?: 1 }.toSortedMap()
                                        packsBySeason.forEach { (sNum, sPacks) ->
                                            item(key = "hdr_packs_s$sNum") {
                                                StatusBadge(text = "Season $sNum Packs (${sPacks.size})", color = MovizColors.Amber)
                                            }
                                            itemsIndexed(
                                                items = sPacks,
                                                key = { idx, res -> "pack_s${sNum}_${idx}_${res.url}" },
                                                contentType = { _, _ -> "link_result" }
                                            ) { _, res ->
                                                LinkCheckResultRow(
                                                    res = res,
                                                    isChecked = selectedUrls.contains(res.url),
                                                    onToggle = { selectedUrls = if (selectedUrls.contains(res.url)) selectedUrls - res.url else selectedUrls + res.url },
                                                    onCopy = {
                                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                        cb.setPrimaryClip(ClipData.newPlainText("url", res.url))
                                                    },
                                                    onAddSingle = {
                                                        onAddLinksToContent(listOf(buildLinkDefFromCheck(res, state.domainSettings.hubcloud, 0, seasonNumberFilter)))
                                                    },
                                                    onRetrySingle = { onRetryUrls(listOf(res.url), targetContent) }
                                                )
                                            }
                                        }
                                    }

                                    if (episodesList.isNotEmpty()) {
                                        val epsBySeason = episodesList.groupBy { it.season ?: seasonNumberFilter ?: 1 }.toSortedMap()
                                        epsBySeason.forEach { (sNum, sEps) ->
                                            item(key = "hdr_eps_s$sNum") {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = MovizColors.Sky.copy(alpha = 0.14f),
                                                    border = BorderStroke(1.dp, MovizColors.Sky.copy(alpha = 0.4f)),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text("Season $sNum Episodes (${sEps.size})", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                        TextButton(
                                                            onClick = {
                                                                selectedUrls = selectedUrls + sEps.filter { it.ok }.map { it.url }
                                                            },
                                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                                            modifier = Modifier.height(24.dp)
                                                        ) { Text("+ Select S$sNum Working", fontSize = 10.sp, color = MovizColors.Emerald) }
                                                    }
                                                }
                                            }
                                            val epsByQuality = sEps.groupBy { ChunkCodec.getItemQualityCategory(it) }
                                            epsByQuality.forEach { (qCat, qEps) ->
                                                item(key = "hdr_eps_s${sNum}_q$qCat") {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        StatusBadge(text = "S$sNum • $qCat (${qEps.size})", color = MovizColors.Emerald)
                                                        TextButton(
                                                            onClick = {
                                                                selectedUrls = selectedUrls + qEps.filter { it.ok }.map { it.url }
                                                            },
                                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                                            modifier = Modifier.height(24.dp)
                                                        ) { Text("Select $qCat", fontSize = 10.sp, color = MovizColors.Amber) }
                                                    }
                                                }
                                                itemsIndexed(
                                                    items = qEps.sortedBy { it.episode ?: Int.MAX_VALUE },
                                                    key = { idx, res -> "ep_s${sNum}_${qCat}_${idx}_${res.url}" },
                                                    contentType = { _, _ -> "link_result" }
                                                ) { _, res ->
                                                    LinkCheckResultRow(
                                                        res = res,
                                                        isChecked = selectedUrls.contains(res.url),
                                                        onToggle = { selectedUrls = if (selectedUrls.contains(res.url)) selectedUrls - res.url else selectedUrls + res.url },
                                                        onCopy = {
                                                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                            cb.setPrimaryClip(ClipData.newPlainText("url", res.url))
                                                        },
                                                        onAddSingle = {
                                                            onAddLinksToContent(listOf(buildLinkDefFromCheck(res, state.domainSettings.hubcloud, 0, seasonNumberFilter)))
                                                        },
                                                        onRetrySingle = { onRetryUrls(listOf(res.url), targetContent) }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (otherList.isNotEmpty()) {
                                        item(key = "hdr_other") {
                                            StatusBadge(text = "General / Unparsed (${otherList.size})", color = MovizColors.TextSecondary)
                                        }
                                        itemsIndexed(
                                            items = otherList,
                                            key = { idx, res -> "other_${idx}_${res.url}" },
                                            contentType = { _, _ -> "link_result" }
                                        ) { _, res ->
                                            LinkCheckResultRow(
                                                res = res,
                                                isChecked = selectedUrls.contains(res.url),
                                                onToggle = { selectedUrls = if (selectedUrls.contains(res.url)) selectedUrls - res.url else selectedUrls + res.url },
                                                onCopy = {
                                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    cb.setPrimaryClip(ClipData.newPlainText("url", res.url))
                                                },
                                                onAddSingle = {
                                                    onAddLinksToContent(listOf(buildLinkDefFromCheck(res, state.domainSettings.hubcloud, 0, seasonNumberFilter)))
                                                },
                                                onRetrySingle = { onRetryUrls(listOf(res.url), targetContent) }
                                            )
                                        }
                                    }
                                }
                                "quality" -> {
                                    val byQuality = filteredResults.groupBy { ChunkCodec.getItemQualityCategory(it) }
                                    byQuality.forEach { (qLabel, groupList) ->
                                        item(key = "hdr_qual_$qLabel") {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                StatusBadge(text = "$qLabel (${groupList.size})", color = MovizColors.Sky)
                                                TextButton(
                                                    onClick = { selectedUrls = selectedUrls + groupList.filter { it.ok }.map { it.url } },
                                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                                    modifier = Modifier.height(24.dp)
                                                ) { Text("Select Working", fontSize = 10.sp, color = MovizColors.Emerald) }
                                            }
                                        }
                                        itemsIndexed(
                                            items = groupList,
                                            key = { idx, res -> "qual_${qLabel}_${idx}_${res.url}" },
                                            contentType = { _, _ -> "link_result" }
                                        ) { _, res ->
                                            LinkCheckResultRow(
                                                res = res,
                                                isChecked = selectedUrls.contains(res.url),
                                                onToggle = { selectedUrls = if (selectedUrls.contains(res.url)) selectedUrls - res.url else selectedUrls + res.url },
                                                onCopy = {
                                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    cb.setPrimaryClip(ClipData.newPlainText("url", res.url))
                                                },
                                                onAddSingle = {
                                                    onAddLinksToContent(listOf(buildLinkDefFromCheck(res, state.domainSettings.hubcloud, 0, seasonNumberFilter)))
                                                },
                                                onRetrySingle = { onRetryUrls(listOf(res.url), targetContent) }
                                            )
                                        }
                                    }
                                }
                                "episode" -> {
                                    val byEp = filteredResults.groupBy { r ->
                                        when {
                                            r.season != null && r.episode != null -> "Season ${r.season} • Episode ${r.episode}"
                                            r.season != null -> "Season ${r.season} • Pack / General"
                                            r.episode != null -> "Episode ${r.episode}"
                                            else -> "General / Movie"
                                        }
                                    }
                                    byEp.forEach { (epLabel, groupList) ->
                                        item(key = "hdr_ep_$epLabel") {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                StatusBadge(text = "$epLabel (${groupList.size})", color = MovizColors.Amber)
                                                TextButton(
                                                    onClick = { selectedUrls = selectedUrls + groupList.filter { it.ok }.map { it.url } },
                                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                                    modifier = Modifier.height(24.dp)
                                                ) { Text("Select Working", fontSize = 10.sp, color = MovizColors.Emerald) }
                                            }
                                        }
                                        itemsIndexed(
                                            items = groupList,
                                            key = { idx, res -> "ep_${epLabel}_${idx}_${res.url}" },
                                            contentType = { _, _ -> "link_result" }
                                        ) { _, res ->
                                            LinkCheckResultRow(
                                                res = res,
                                                isChecked = selectedUrls.contains(res.url),
                                                onToggle = { selectedUrls = if (selectedUrls.contains(res.url)) selectedUrls - res.url else selectedUrls + res.url },
                                                onCopy = {
                                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    cb.setPrimaryClip(ClipData.newPlainText("url", res.url))
                                                },
                                                onAddSingle = {
                                                    onAddLinksToContent(listOf(buildLinkDefFromCheck(res, state.domainSettings.hubcloud, 0, seasonNumberFilter)))
                                                },
                                                onRetrySingle = { onRetryUrls(listOf(res.url), targetContent) }
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    itemsIndexed(
                                        items = filteredResults,
                                        key = { idx, res -> "flat_${idx}_${res.url}" },
                                        contentType = { _, _ -> "link_result" }
                                    ) { _, res ->
                                        LinkCheckResultRow(
                                            res = res,
                                            isChecked = selectedUrls.contains(res.url),
                                            onToggle = { selectedUrls = if (selectedUrls.contains(res.url)) selectedUrls - res.url else selectedUrls + res.url },
                                            onCopy = {
                                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cb.setPrimaryClip(ClipData.newPlainText("url", res.url))
                                            },
                                            onAddSingle = {
                                                onAddLinksToContent(listOf(buildLinkDefFromCheck(res, state.domainSettings.hubcloud, 0, seasonNumberFilter)))
                                            },
                                            onRetrySingle = { onRetryUrls(listOf(res.url), targetContent) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Provider Explorer — unified LazyColumn with pinned tabs above
                    val displayPosts = remember(filteredPosts, explorerProvider, skymoviesVisibleLimit) {
                        if (explorerProvider.equals("SkyMoviesHD", true)) {
                            filteredPosts.take(skymoviesVisibleLimit)
                        } else {
                            filteredPosts
                        }
                    }
                    val postPairs = remember(displayPosts) { displayPosts.chunked(2) }
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(key = "explorer_controls") {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("FilmyGo", "MoviesDrive", "HDHub4U", "SkyMoviesHD", "FilmyFly").forEach { prov ->
                                        FilterChip(
                                            selected = explorerProvider == prov,
                                            onClick = {
                                                explorerProvider = prov
                                                explorerPage = 1
                                                skymoviesVisibleLimit = 25
                                                selectedPostHits = emptyList()
                                                selectedPostTitle = null
                                                selectedPostProvider = null
                                                seriesAutoSelectNotice = null
                                                selectedPostUrls = emptySet()
                                                onLoadCatalogPosts(prov, explorerQuery, 1)
                                            },
                                            label = { Text(prov, fontSize = 11.sp) }
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = explorerQuery,
                                        onValueChange = { explorerQuery = it },
                                        placeholder = { Text("Search $explorerProvider...") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(onClick = {
                                        explorerPage = 1
                                        skymoviesVisibleLimit = 25
                                        onLoadCatalogPosts(explorerProvider, explorerQuery, 1)
                                    }) {
                                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(onClick = { explorerCompactView = !explorerCompactView }) {
                                        Icon(
                                            if (explorerCompactView) Icons.Default.ViewAgenda else Icons.Default.ViewList,
                                            contentDescription = "Toggle Compact View",
                                            tint = MovizColors.Sky
                                        )
                                    }
                                }

                                // Explorer Lib Filter Chips with live reactive Counts + Poster Grid/Compact View Toggle
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    listOf(
                                        "all" to "All (${postsWithAvailability.size})",
                                        "missing" to "Missing (${postsWithAvailability.count { !it.isAvailableInLibrary }})",
                                        "available" to "In Lib (${postsWithAvailability.count { it.isAvailableInLibrary }})"
                                    ).forEach { (k, lbl) ->
                                        FilterChip(selected = explorerLibFilter == k, onClick = { explorerLibFilter = k }, label = { Text(lbl, fontSize = 10.sp) })
                                    }
                                    FilterChip(
                                        selected = !explorerCompactView,
                                        onClick = { explorerCompactView = !explorerCompactView },
                                        label = { Text(if (explorerCompactView) "Compact List" else "2-Col Posters", fontSize = 10.sp) },
                                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MovizColors.Sky.copy(alpha = 0.2f), selectedLabelColor = MovizColors.Sky)
                                    )
                                }

                                // Pagination metadata summary + Web getPaginationPages + Inline Page Jump
                                val effectiveTotalPages = maxOf(state.catalogTotalPages, explorerPage).coerceAtLeast(1)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Total Found: ${state.catalogTotalFound.coerceAtLeast(postsWithAvailability.size)} • Page $explorerPage of $effectiveTotalPages",
                                        color = MovizColors.TextSecondary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            explorerPage = 1
                                            skymoviesVisibleLimit = 25
                                            onLoadCatalogPosts(explorerProvider, explorerQuery, 1)
                                        },
                                        enabled = explorerPage > 1,
                                        modifier = Modifier.size(28.dp)
                                    ) { Icon(Icons.Default.FirstPage, contentDescription = "First", modifier = Modifier.size(16.dp)) }
                                    TextButton(
                                        onClick = {
                                            if (explorerPage > 1) {
                                                explorerPage--
                                                skymoviesVisibleLimit = 25
                                                onLoadCatalogPosts(explorerProvider, explorerQuery, explorerPage)
                                            }
                                        },
                                        enabled = explorerPage > 1,
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                    ) { Text("<", fontWeight = FontWeight.Bold, fontSize = 12.sp) }

                                    val pageItems = remember(explorerPage, effectiveTotalPages) {
                                        LinkCheckerUtils.getPaginationPages(explorerPage, effectiveTotalPages)
                                    }
                                    pageItems.forEach { pgNum ->
                                        if (pgNum == null) {
                                            Text(
                                                "...",
                                                color = MovizColors.TextMuted,
                                                fontSize = 11.sp,
                                                modifier = Modifier.padding(horizontal = 4.dp)
                                            )
                                        } else {
                                            val isCur = pgNum == explorerPage
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = if (isCur) MovizColors.Emerald else MovizColors.BgElevated,
                                                border = BorderStroke(1.dp, if (isCur) MovizColors.Emerald else MovizColors.Border),
                                                modifier = Modifier.clickable {
                                                    explorerPage = pgNum
                                                    skymoviesVisibleLimit = 25
                                                    onLoadCatalogPosts(explorerProvider, explorerQuery, pgNum)
                                                }
                                            ) {
                                                Text(
                                                    "$pgNum",
                                                    color = if (isCur) Color(0xFF022C22) else MovizColors.TextPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }

                                    TextButton(
                                        onClick = {
                                            explorerPage++
                                            skymoviesVisibleLimit = 25
                                            onLoadCatalogPosts(explorerProvider, explorerQuery, explorerPage)
                                        },
                                        enabled = state.catalogHasMore || explorerPage < effectiveTotalPages,
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                    ) { Text(">", fontWeight = FontWeight.Bold, fontSize = 12.sp) }

                                    Spacer(modifier = Modifier.width(6.dp))
                                    OutlinedTextField(
                                        value = pageJumpInput,
                                        onValueChange = { pageJumpInput = it.filter { ch -> ch.isDigit() }.take(4) },
                                        placeholder = { Text("Pg#", fontSize = 10.sp) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.width(64.dp)
                                    )
                                    TextButton(
                                        onClick = {
                                            val target = pageJumpInput.toIntOrNull()
                                            if (target != null && target >= 1) {
                                                val clamped = if (effectiveTotalPages > 1) target.coerceAtMost(effectiveTotalPages) else target
                                                explorerPage = clamped
                                                skymoviesVisibleLimit = 25
                                                onLoadCatalogPosts(explorerProvider, explorerQuery, clamped)
                                                pageJumpInput = ""
                                            }
                                        },
                                        enabled = (pageJumpInput.toIntOrNull() ?: 0) >= 1,
                                        contentPadding = PaddingValues(horizontal = 6.dp)
                                    ) { Text("Go", fontSize = 11.sp, color = MovizColors.Emerald, fontWeight = FontWeight.Bold) }
                                }

                                if (selectedPostUrls.isNotEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MovizColors.Emerald.copy(alpha = 0.1f),
                                        border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.4f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("${selectedPostUrls.size} post(s) checked", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                TextButton(onClick = { selectedPostUrls = emptySet() }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                                                    Text("Clear", fontSize = 10.sp)
                                                }
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                                Button(
                                                    onClick = {
                                                        val postUrls = filteredPosts.filter { selectedPostUrls.contains(it.url) }.joinToString("\n") { it.url }
                                                        inputText = postUrls
                                                        inputMode = "urls"
                                                        activeSection = 0
                                                        selectedPostUrls = emptySet()
                                                        onInspectLinks(postUrls, targetContent)
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) { Text("Inspect Links", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                                OutlinedButton(
                                                    onClick = {
                                                        val titles = filteredPosts.filter { selectedPostUrls.contains(it.url) }.joinToString("\n") { it.title }
                                                        inputText = titles
                                                        inputMode = "waterfall"
                                                        activeSection = 0
                                                        selectedPostUrls = emptySet()
                                                        onRunWaterfall(titles)
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) { Text("Batch Waterfall", fontSize = 11.sp, color = MovizColors.Sky, fontWeight = FontWeight.Bold) }
                                            }
                                        }
                                    }
                                }

                                if (selectedPostTitle != null) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MovizColors.BgElevated,
                                        border = BorderStroke(1.dp, MovizColors.Sky.copy(alpha = 0.4f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .padding(10.dp)
                                                .heightIn(max = 320.dp)
                                                .verticalScroll(rememberScrollState()),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Text("Hits: $selectedPostTitle", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                TextButton(onClick = {
                                                    selectedPostTitle = null
                                                    selectedPostProvider = null
                                                    seriesAutoSelectNotice = null
                                                    selectedPostHits = emptyList()
                                                    selectedHitUrls = emptySet()
                                                }) { Text("Close", fontSize = 11.sp) }
                                            }
                                            if (!seriesAutoSelectNotice.isNullOrBlank()) {
                                                val isWarn = seriesAutoSelectNotice!!.startsWith("Manual", true)
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = (if (isWarn) MovizColors.Amber else MovizColors.Emerald).copy(alpha = 0.12f),
                                                    border = BorderStroke(1.dp, (if (isWarn) MovizColors.Amber else MovizColors.Emerald).copy(alpha = 0.45f)),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = seriesAutoSelectNotice!!,
                                                        color = if (isWarn) MovizColors.Amber else MovizColors.Emerald,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                            if (isLoadingPostHits) {
                                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                            } else {
                                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    listOf("all" to "All (${selectedPostHits.size})", "packs" to "Packs Only", "episodes" to "Episodes Only").forEach { (k, lbl) ->
                                                        FilterChip(selected = hitTypeFilter == k, onClick = { hitTypeFilter = k }, label = { Text(lbl, fontSize = 10.sp) })
                                                    }
                                                }
                                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    listOf("all" to "All Qualities", "480p" to "480p", "720p" to "720p", "1080p" to "1080p", "2160p" to "4K").forEach { (qKey, qLbl) ->
                                                        FilterChip(
                                                            selected = hitQualityFilter == qKey,
                                                            onClick = { hitQualityFilter = qKey },
                                                            label = { Text(qLbl, fontSize = 10.sp) },
                                                            colors = FilterChipDefaults.filterChipColors(
                                                                selectedContainerColor = MovizColors.Amber.copy(alpha = 0.2f),
                                                                selectedLabelColor = MovizColors.Amber
                                                            )
                                                        )
                                                    }
                                                }
                                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    listOf("480p", "720p", "1080p").forEach { qTag ->
                                                        OutlinedButton(
                                                            onClick = {
                                                                val matched = filteredHits.filter { LinkCheckerUtils.getHitQualityCategory(it) == qTag }.map { it.url }.toSet()
                                                                selectedHitUrls = selectedHitUrls + matched
                                                            },
                                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                            modifier = Modifier.height(26.dp)
                                                        ) { Text("Select $qTag", fontSize = 10.sp) }
                                                    }
                                                    OutlinedButton(
                                                        onClick = {
                                                            selectedHitUrls = filteredHits.filter { !LinkCheckerUtils.isHitSingleEpisode(it) }.map { it.url }.toSet()
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                        modifier = Modifier.height(26.dp)
                                                    ) { Text("Select Packs", fontSize = 10.sp) }
                                                    OutlinedButton(
                                                        onClick = {
                                                            selectedHitUrls = filteredHits.filter { LinkCheckerUtils.isHitSingleEpisode(it) }.map { it.url }.toSet()
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                        modifier = Modifier.height(26.dp)
                                                    ) { Text("Select Episodes", fontSize = 10.sp) }
                                                }
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                                    val activePool = if (selectedHitUrls.isNotEmpty()) filteredHits.filter { selectedHitUrls.contains(it.url) } else filteredHits
                                                    Button(
                                                        onClick = {
                                                            inputText = activePool.joinToString("\n") { it.url }
                                                            inputMode = "urls"
                                                            activeSection = 0
                                                            onInspectLinks(inputText, targetContent)
                                                        },
                                                        enabled = activePool.isNotEmpty(),
                                                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Text("Inspect ${activePool.size} Hit(s)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                    if (selectedHitUrls.isNotEmpty()) {
                                                        OutlinedButton(
                                                            onClick = {
                                                                val direct = activePool.mapIndexed { idx, h ->
                                                                    LinkDef(
                                                                        id = "hit_${System.currentTimeMillis()}_$idx",
                                                                        name = h.quality ?: h.title.ifBlank { "Download" },
                                                                        url = ChunkCodec.normalizeHubcloudDomain(h.url, state.domainSettings.hubcloud),
                                                                        size = h.size,
                                                                        unit = h.unit.ifBlank { "MB" },
                                                                        season = h.season ?: seasonNumberFilter,
                                                                        episode = h.episode,
                                                                        isFullSeasonZip = h.title.contains("zip", true) || h.isPack
                                                                    )
                                                                }
                                                                onAddLinksToContent(direct)
                                                                selectedHitUrls = emptySet()
                                                            }
                                                        ) { Text("Add (${selectedHitUrls.size})", fontSize = 11.sp, color = MovizColors.Sky) }
                                                    }
                                                }

                                                val grouped = filteredHits.groupBy { it.season }
                                                grouped.forEach { (sNum, seasonHits) ->
                                                    val isCollapsed = collapsedSeasons.contains(sNum)
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = MovizColors.BgSurface,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable {
                                                                collapsedSeasons = if (isCollapsed) collapsedSeasons - sNum else collapsedSeasons + sNum
                                                            }
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = if (sNum != null) "Season $sNum (${seasonHits.size})" else "General / Movie Links (${seasonHits.size})",
                                                                color = MovizColors.Amber,
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 11.sp
                                                            )
                                                            Icon(
                                                                if (isCollapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                                                                contentDescription = null,
                                                                tint = MovizColors.Amber,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                    if (!isCollapsed) {
                                                        val byQuality = seasonHits.groupBy { h ->
                                                            val cat = LinkCheckerUtils.getHitQualityCategory(h)
                                                            if (cat == "2160p") "2160p / 4K" else if (cat != "Other") cat else (h.quality?.takeIf { it.isNotBlank() } ?: "Other")
                                                        }
                                                        byQuality.forEach { (qGroup, qHits) ->
                                                            Text(
                                                                text = "$qGroup (${qHits.size})",
                                                                color = MovizColors.Sky,
                                                                fontWeight = FontWeight.SemiBold,
                                                                fontSize = 10.sp,
                                                                modifier = Modifier.padding(start = 6.dp, top = 2.dp)
                                                            )
                                                            qHits.forEach { h ->
                                                                val isChecked = selectedHitUrls.contains(h.url)
                                                                val isEpisodePage = h.url.contains("mdrive", true) || h.url.contains("mdrvie", true) || h.title.contains("single episode", true)
                                                                val isExpanded = expandedMDriveUrls.contains(h.url)
                                                                val subEps = state.mdriveSubEpisodesCache[h.url].orEmpty()
                                                                val isSubLoading = state.mdriveLoadingUrls.contains(h.url)
                                                                val isFetchingSize = fetchingHitUrls.contains(h.url)
                                                                val isHubUrl = ChunkCodec.isHubcloudLibraryLink(h.url)

                                                                Column(modifier = Modifier.fillMaxWidth().padding(start = 6.dp)) {
                                                                    Row(
                                                                        modifier = Modifier
                                                                            .fillMaxWidth()
                                                                            .clickable { selectedHitUrls = if (isChecked) selectedHitUrls - h.url else selectedHitUrls + h.url },
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                                    ) {
                                                                        Checkbox(
                                                                            checked = isChecked,
                                                                            onCheckedChange = { selectedHitUrls = if (isChecked) selectedHitUrls - h.url else selectedHitUrls + h.url },
                                                                            modifier = Modifier.size(28.dp)
                                                                        )
                                                                        Column(modifier = Modifier.weight(1f)) {
                                                                            Text((h.fileName ?: h.title).ifBlank { h.url }, color = MovizColors.TextPrimary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                                                if (h.title.contains("zip", true) || h.isPack || (h.season != null && h.episode == null && !isEpisodePage)) {
                                                                                    StatusBadge(text = "Zip Pack", color = MovizColors.Purple)
                                                                                } else if (h.episode != null || isEpisodePage) {
                                                                                    StatusBadge(text = if (h.episode != null) "Episode ${h.episode}" else "Single Episode", color = MovizColors.Sky)
                                                                                }
                                                                                if (h.size.isNotBlank()) {
                                                                                    StatusBadge(text = "${h.size} ${h.unit}", color = MovizColors.Emerald)
                                                                                }
                                                                            }
                                                                        }
                                                                        if (isHubUrl && h.size.isBlank()) {
                                                                            TextButton(
                                                                                onClick = {
                                                                                    if (!isFetchingSize) {
                                                                                        fetchingHitUrls = fetchingHitUrls + h.url
                                                                                        scope.launch {
                                                                                            val dRes = ApiClient.extractHubCloudDirectLink(h.url).getOrNull()
                                                                                            if (dRes != null) {
                                                                                                val sz = dRes.optString("size").takeIf { it.isNotBlank() && it != "null" }.orEmpty()
                                                                                                val un = dRes.optString("unit").takeIf { it.isNotBlank() && it != "null" }.orEmpty().ifBlank { "MB" }
                                                                                                val fn = dRes.optString("original_title").takeIf { it.isNotBlank() && it != "null" }
                                                                                                    ?: dRes.optString("title").takeIf { it.isNotBlank() && it != "null" }
                                                                                                selectedPostHits = selectedPostHits.map { cur ->
                                                                                                    if (cur.url == h.url) {
                                                                                                        cur.copy(
                                                                                                            size = sz.replace(Regex("[^0-9.]"), "").ifBlank { cur.size },
                                                                                                            unit = if (sz.isNotBlank()) un.uppercase(Locale.US) else cur.unit,
                                                                                                            fileName = fn ?: cur.fileName
                                                                                                        )
                                                                                                    } else cur
                                                                                                }
                                                                                            }
                                                                                            fetchingHitUrls = fetchingHitUrls - h.url
                                                                                        }
                                                                                    }
                                                                                },
                                                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                                                            ) {
                                                                                if (isFetchingSize) CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
                                                                                else Text("Fetch Size", fontSize = 9.sp, color = MovizColors.Cyan)
                                                                            }
                                                                        }
                                                                        if (isEpisodePage) {
                                                                            TextButton(
                                                                                onClick = {
                                                                                    expandedMDriveUrls = if (isExpanded) expandedMDriveUrls - h.url else expandedMDriveUrls + h.url
                                                                                    if (!isExpanded && subEps.isEmpty()) {
                                                                                        onFetchMDriveSubEpisodes(h.url)
                                                                                    }
                                                                                },
                                                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                                                            ) {
                                                                                if (isSubLoading) CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
                                                                                else Text(if (isExpanded) "Hide Eps" else "Sub-Eps", fontSize = 10.sp, color = MovizColors.Amber)
                                                                            }
                                                                        }
                                                                    }
                                                                    if (isExpanded && subEps.isNotEmpty()) {
                                                                        Column(modifier = Modifier.padding(start = 24.dp, top = 2.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                            subEps.forEach { se ->
                                                                                val seChecked = selectedHitUrls.contains(se.url)
                                                                                Row(
                                                                                    modifier = Modifier
                                                                                        .fillMaxWidth()
                                                                                        .clickable { selectedHitUrls = if (seChecked) selectedHitUrls - se.url else selectedHitUrls + se.url },
                                                                                    verticalAlignment = Alignment.CenterVertically
                                                                                ) {
                                                                                    Checkbox(
                                                                                        checked = seChecked,
                                                                                        onCheckedChange = { selectedHitUrls = if (seChecked) selectedHitUrls - se.url else selectedHitUrls + se.url },
                                                                                        modifier = Modifier.size(24.dp)
                                                                                    )
                                                                                    Text(
                                                                                        "${se.episode?.let { e -> "E$e • " }.orEmpty()}${se.title} (${se.size} ${se.unit})",
                                                                                        color = MovizColors.TextSecondary,
                                                                                        fontSize = 10.sp,
                                                                                        maxLines = 1,
                                                                                        overflow = TextOverflow.Ellipsis
                                                                                    )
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
                                        }
                                    }
                                }
                            }
                        }

                        if (state.isLoadingCatalog) {
                            item(key = "explorer_loading") {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MovizColors.Sky.copy(alpha = 0.08f),
                                    border = BorderStroke(1.dp, MovizColors.Sky.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            CircularProgressIndicator(
                                                color = MovizColors.Sky,
                                                modifier = Modifier.size(20.dp),
                                                strokeWidth = 2.5.dp
                                            )
                                            Text(
                                                text = "Loading $explorerProvider (Page $explorerPage)...",
                                                color = MovizColors.TextPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedButton(
                                                onClick = onCancelCatalogLoad,
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                                modifier = Modifier.height(30.dp)
                                            ) {
                                                Icon(Icons.Default.Stop, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(14.dp))
                                                Text(" Cancel", fontSize = 11.sp, color = MovizColors.Red, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        LinearProgressIndicator(
                                            color = MovizColors.Sky,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        } else if (!state.catalogError.isNullOrBlank()) {
                            item(key = "explorer_error") {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MovizColors.Red.copy(alpha = 0.08f),
                                    border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = state.catalogError,
                                            color = MovizColors.Red,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { onLoadCatalogPosts(explorerProvider, explorerQuery, explorerPage) },
                                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Text(" Retry", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                            OutlinedButton(
                                                onClick = { showDomainDialog = true },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Icon(Icons.Default.Settings, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(14.dp))
                                                Text(" Site Domains", fontSize = 11.sp, color = MovizColors.Amber)
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (filteredPosts.isEmpty()) {
                            item(key = "explorer_empty") {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MovizColors.BgElevated,
                                    border = BorderStroke(1.dp, MovizColors.Border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = if (postsWithAvailability.isEmpty()) {
                                                "No catalog posts found for $explorerProvider."
                                            } else {
                                                "No posts match the \"$explorerLibFilter\" filter (${postsWithAvailability.size} loaded)."
                                            },
                                            color = MovizColors.TextSecondary,
                                            fontSize = 12.sp
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (postsWithAvailability.isNotEmpty() && explorerLibFilter != "all") {
                                                OutlinedButton(
                                                    onClick = { explorerLibFilter = "all" },
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                    modifier = Modifier.height(32.dp)
                                                ) { Text("Show All (${postsWithAvailability.size})", fontSize = 11.sp) }
                                            }
                                            OutlinedButton(
                                                onClick = { onLoadCatalogPosts(explorerProvider, explorerQuery, explorerPage) },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Text(" Reload", fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (!explorerCompactView) {
                            // 2-Column Poster Cards Grid View
                            items(
                                items = postPairs,
                                key = { pair -> pair.joinToString("|") { it.url } },
                                contentType = { "poster_pair" }
                            ) { pair ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    pair.forEach { post ->
                                        val postChecked = selectedPostUrls.contains(post.url)
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MovizColors.BgElevated,
                                            border = BorderStroke(
                                                1.dp,
                                                if (postChecked) MovizColors.Emerald else MovizColors.Border
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { loadHitsForPost(post.title, post.provider, post.url) }
                                        ) {
                                            Column(modifier = Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Box {
                                                    if (!post.poster.isNullOrBlank()) {
                                                        val posterReq = remember(post.poster, context) {
                                                            ImageRequest.Builder(context)
                                                                .data(post.poster)
                                                                .size(320, 240)
                                                                .crossfade(false)
                                                                .build()
                                                        }
                                                        AsyncImage(
                                                            model = posterReq,
                                                            contentDescription = post.title,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(120.dp)
                                                                .clip(RoundedCornerShape(8.dp))
                                                        )
                                                    } else {
                                                        Surface(
                                                            color = MovizColors.BgSurface,
                                                            shape = RoundedCornerShape(8.dp),
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(120.dp)
                                                        ) {
                                                            Box(contentAlignment = Alignment.Center) {
                                                                Text(post.provider, color = MovizColors.TextMuted, fontSize = 11.sp)
                                                            }
                                                        }
                                                    }
                                                    Checkbox(
                                                        checked = postChecked,
                                                        onCheckedChange = { checked ->
                                                            selectedPostUrls = if (checked) selectedPostUrls + post.url else selectedPostUrls - post.url
                                                        },
                                                        colors = CheckboxDefaults.colors(checkedColor = MovizColors.Emerald),
                                                        modifier = Modifier.align(Alignment.TopEnd).size(26.dp)
                                                    )
                                                }
                                                Text(
                                                    post.title,
                                                    color = MovizColors.TextPrimary,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 11.sp,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    post.year?.let { StatusBadge(text = it.toString(), color = MovizColors.Sky) }
                                                    StatusBadge(
                                                        text = if (post.isAvailableInLibrary) "IN LIB" else "MISSING",
                                                        color = if (post.isAvailableInLibrary) MovizColors.Emerald else MovizColors.Amber
                                                    )
                                                }
                                                if (!post.availabilityReason.isNullOrBlank()) {
                                                    Text(
                                                        text = post.availabilityReason,
                                                        color = if (post.isAvailableInLibrary) MovizColors.Emerald else MovizColors.Amber,
                                                        fontSize = 9.sp,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            // Compact List View
                            items(
                                items = displayPosts,
                                key = { it.url },
                                contentType = { "compact_post" }
                            ) { post ->
                                val postChecked = selectedPostUrls.contains(post.url)
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MovizColors.BgElevated,
                                    border = if (postChecked) BorderStroke(1.dp, MovizColors.Emerald) else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { loadHitsForPost(post.title, post.provider, post.url) }
                                ) {
                                    Row(modifier = Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = postChecked,
                                            onCheckedChange = { checked ->
                                                selectedPostUrls = if (checked) selectedPostUrls + post.url else selectedPostUrls - post.url
                                            },
                                            modifier = Modifier.size(28.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(post.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                post.year?.let { StatusBadge(text = it.toString(), color = MovizColors.Sky) }
                                                StatusBadge(
                                                    text = if (post.isAvailableInLibrary) "IN LIBRARY" else "MISSING",
                                                    color = if (post.isAvailableInLibrary) MovizColors.Emerald else MovizColors.Amber
                                                )
                                                if (!post.availabilityReason.isNullOrBlank()) {
                                                    Text(
                                                        text = post.availabilityReason,
                                                        color = if (post.isAvailableInLibrary) MovizColors.Emerald else MovizColors.Amber,
                                                        fontSize = 10.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (!state.isLoadingCatalog && explorerProvider.equals("SkyMoviesHD", true) && filteredPosts.size > skymoviesVisibleLimit) {
                            item(key = "skymovies_load_more") {
                                OutlinedButton(
                                    onClick = { skymoviesVisibleLimit += 25 },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "Load More (+25) • Showing ${displayPosts.size} of ${filteredPosts.size}",
                                        fontSize = 11.sp,
                                        color = MovizColors.Sky,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDomainDialog) {
        DomainSettingsDialog(
            current = state.domainSettings,
            isSaving = state.isSavingDomainSettings,
            onDismiss = { if (!state.isSavingDomainSettings) showDomainDialog = false },
            onSave = {
                onSaveDomainSettings(it) {
                    showDomainDialog = false
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinkCheckResultRow(
    res: LinkCheckResult,
    isChecked: Boolean,
    onToggle: () -> Unit,
    onCopy: () -> Unit,
    onAddSingle: () -> Unit,
    onRetrySingle: () -> Unit
) {
    val context = LocalContext.current
    var showDetails by remember { mutableStateOf(false) }
    val missingPd = remember(res) { ChunkCodec.isMissingPixeldrain(res) }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MovizColors.BgElevated,
        border = BorderStroke(
            1.dp,
            when {
                res.mismatchWarnings.isNotEmpty() -> MovizColors.Amber.copy(alpha = 0.5f)
                res.ok -> MovizColors.Emerald.copy(alpha = 0.35f)
                else -> MovizColors.Red.copy(alpha = 0.4f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Checkbox(
                    checked = isChecked,
                    onCheckedChange = { onToggle() },
                    colors = CheckboxDefaults.colors(checkedColor = MovizColors.Emerald)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val isRangeMkv = res.isFullSeasonMkv || (!res.isFullSeasonZip && LinkCheckerUtils.isEpisodeRange("${res.fileName.orEmpty()} ${res.url}"))
                        StatusBadge(text = res.statusLabel, color = if (res.ok) MovizColors.Emerald else MovizColors.Red)
                        if (!res.ok && !res.locationTag.isNullOrBlank()) {
                            StatusBadge(text = res.locationTag, color = MovizColors.Purple)
                        }
                        res.qualityLabel?.let { StatusBadge(text = it, color = MovizColors.Sky) }
                        res.year?.let { StatusBadge(text = it.toString(), color = MovizColors.Sky) }
                        if (res.isFullSeasonZip) StatusBadge(text = "ZIP PACK", color = MovizColors.Purple)
                        if (isRangeMkv) StatusBadge(text = "FULL MKV", color = MovizColors.Cyan)
                        if (res.isHevc) StatusBadge(text = "HEVC", color = MovizColors.Purple)
                        if (res.isDual) StatusBadge(text = "Dual", color = MovizColors.Cyan)
                        if (res.hasPixeldrain) StatusBadge(text = "PD", color = MovizColors.Cyan)
                        if (res.isSample) StatusBadge(text = "SAMPLE", color = MovizColors.Pink)
                        if (res.season != null) StatusBadge(text = "S${res.season}${if (!isRangeMkv && res.episode != null) "E${res.episode}" else ""}", color = MovizColors.Amber)
                        StatusBadge(text = "${res.confidenceScore}%", color = if (res.confidenceScore >= 70) MovizColors.Emerald else MovizColors.Amber)
                    }
                    Text(
                        res.fileName ?: res.url,
                        color = MovizColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        listOfNotNull(res.fileSizeText, res.audioLabel, res.printQualityLabel, res.message.ifBlank { null }).joinToString(" • "),
                        color = MovizColors.TextSecondary,
                        fontSize = 11.sp
                    )
                    res.mismatchWarnings.forEach { w ->
                        Text("⚠ $w", color = MovizColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(onClick = onCopy, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = MovizColors.TextSecondary, modifier = Modifier.size(15.dp))
                    }
                    if (res.ok) {
                        IconButton(onClick = onAddSingle, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Add, contentDescription = "Add Single", tint = MovizColors.Emerald, modifier = Modifier.size(16.dp))
                        }
                    }
                    if (missingPd || !res.ok) {
                        IconButton(onClick = onRetrySingle, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Refresh, contentDescription = "Retry", tint = MovizColors.Amber, modifier = Modifier.size(15.dp))
                        }
                    }
                    IconButton(onClick = { showDetails = !showDetails }, modifier = Modifier.size(28.dp)) {
                        Icon(if (showDetails) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = "Details", tint = MovizColors.Sky, modifier = Modifier.size(16.dp))
                    }
                }
            }

            if (res.candidates.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Downloads:", color = MovizColors.TextMuted, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterVertically))
                    res.candidates.forEach { cand ->
                        val isPd = ChunkCodec.isPixeldrainUrl(cand.href) || cand.text.contains("pixel", true)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = (if (isPd) MovizColors.Cyan else MovizColors.Sky).copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, (if (isPd) MovizColors.Cyan else MovizColors.Sky).copy(alpha = 0.45f)),
                            modifier = Modifier.clickable {
                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cb.setPrimaryClip(ClipData.newPlainText(cand.text, cand.href))
                                Toast.makeText(context, "Copied ${cand.text}", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Text(
                                text = cand.text.ifBlank { if (isPd) "Pixeldrain" else "Server" },
                                color = if (isPd) MovizColors.Cyan else MovizColors.Sky,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            if (showDetails) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MovizColors.BgPrimary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("URL: ${res.url}", color = MovizColors.TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        if (!res.finalUrl.isNullOrBlank() && res.finalUrl != res.url) {
                            Text("Final: ${res.finalUrl}", color = MovizColors.Sky, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                        Text(
                            "Size: ${res.fileSizeText ?: "-"} (${res.fileSize} B) • Audio: ${res.audioLabel ?: "-"} • Print: ${res.printQualityLabel ?: "-"} • Subs: ${res.subtitleLabel ?: "-"}",
                            color = MovizColors.TextMuted,
                            fontSize = 10.sp
                        )
                        if (!res.source.isNullOrBlank()) {
                            Text("Source: ${res.source}", color = MovizColors.TextMuted, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}

private fun buildLinkDefFromCheck(r: LinkCheckResult, hubDomain: String, idx: Int, seasonOverride: Int? = null): LinkDef {
    val qCat = ChunkCodec.getItemQualityCategory(r)
    val szText = r.fileSizeText.orEmpty()
    val num = szText.replace(SIZE_CLEAN_REGEX, "")
    val unit = if (szText.contains("GB", true)) "GB" else "MB"
    val cleanUrl = ChunkCodec.getHubcloudLibraryUrl(r.url, r.finalUrl, hubDomain).ifBlank {
        ChunkCodec.normalizeHubcloudDomain(r.url, hubDomain)
    }
    val isZipPack = r.isFullSeasonZip || cleanUrl.contains(".zip", true) || (r.fileName?.contains(".zip", true) == true)
    val isRangeMkv = !isZipPack && (r.isFullSeasonMkv || ChunkCodec.isEpisodeRangeText("${r.fileName.orEmpty()} $cleanUrl"))
    return LinkDef(
        id = "lc_${System.currentTimeMillis()}_$idx",
        name = buildString {
            append(qCat)
            if (r.isHevc) append(" HEVC")
            if (r.isDual) append(" Dual")
        },
        url = cleanUrl,
        size = num,
        unit = unit,
        season = r.season ?: seasonOverride,
        episode = if (isZipPack || isRangeMkv) null else r.episode,
        isFullSeasonZip = isZipPack,
        isFullSeasonMkv = isRangeMkv,
        isSample = r.isSample
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BatchReviewDialog(
    items: List<BatchReviewItem>,
    onDismiss: () -> Unit,
    onUpdateItem: (BatchReviewItem) -> Unit,
    onCommitAll: () -> Unit,
    onRemoveItem: (String) -> Unit = {},
    onAddExtraQuery: (String) -> Unit = {},
    isRunningExtra: Boolean = false
) {
    val selectedCount = items.count { it.selected && it.title.isNotBlank() }
    var extraQuery by remember { mutableStateOf("") }
    var expandedIds by remember { mutableStateOf(setOf<String>()) }

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(10.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Batch Review (${items.size} items)", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("Verify titles, years, duplicates, seasons & links before saving", color = MovizColors.TextSecondary, fontSize = 11.sp)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                // Add Extra custom query row
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = extraQuery,
                        onValueChange = { extraQuery = it },
                        label = { SingleLineFieldLabel("Add Extra Title (e.g. Movie 2025)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (extraQuery.isNotBlank()) {
                                onAddExtraQuery(extraQuery)
                                extraQuery = ""
                            }
                        },
                        enabled = !isRunningExtra && extraQuery.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color(0xFF082F49))
                    ) {
                        if (isRunningExtra) CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items, key = { it.id }) { item ->
                        val isExpanded = expandedIds.contains(item.id)
                        val missingYear = item.year <= 1900
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.BgElevated,
                            border = BorderStroke(
                                1.dp,
                                when {
                                    missingYear || item.yearWarning -> MovizColors.Red.copy(alpha = 0.6f)
                                    item.isDuplicate -> MovizColors.Amber.copy(alpha = 0.55f)
                                    else -> MovizColors.Border
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Checkbox(
                                        checked = item.selected,
                                        onCheckedChange = { onUpdateItem(item.copy(selected = it)) },
                                        colors = CheckboxDefaults.colors(checkedColor = MovizColors.Emerald),
                                        modifier = Modifier.size(28.dp)
                                    )
                                    if (item.posterUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = item.posterUrl,
                                            contentDescription = item.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .width(42.dp)
                                                .height(60.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            val nextType = if (item.type == "series") "movie" else "series"
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = (if (item.type == "series") MovizColors.Purple else MovizColors.Sky).copy(alpha = 0.18f),
                                                border = BorderStroke(1.dp, (if (item.type == "series") MovizColors.Purple else MovizColors.Sky).copy(alpha = 0.5f)),
                                                modifier = Modifier.clickable { onUpdateItem(item.copy(type = nextType)) }
                                            ) {
                                                Text(
                                                    text = "${item.type.uppercase()} ✎",
                                                    color = if (item.type == "series") MovizColors.Purple else MovizColors.Sky,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            StatusBadge(text = item.providerUsed.ifBlank { "No Provider" }, color = MovizColors.Sky)
                                            StatusBadge(
                                                text = if (item.type == "series" && item.seasons.isNotEmpty()) "${item.seasons.size} season(s)" else "${item.links.size} links",
                                                color = if (item.links.isNotEmpty() || item.seasons.isNotEmpty()) MovizColors.Emerald else MovizColors.Red
                                            )
                                            if (item.languageIds.isNotEmpty()) StatusBadge(text = "${item.languageIds.size} lang", color = MovizColors.Cyan)
                                            if (!item.qualityId.isNullOrBlank()) StatusBadge(text = "QUALITY", color = MovizColors.Emerald)
                                            if (item.isDuplicate) StatusBadge(text = "DUPLICATE", color = MovizColors.Amber)
                                            if (missingYear) StatusBadge(text = "YEAR REQUIRED", color = MovizColors.Red)
                                            else if (item.yearWarning) StatusBadge(text = "YEAR MISMATCH", color = MovizColors.Red)
                                            if (item.subtitles) StatusBadge(text = "SUB", color = MovizColors.Purple)
                                            if (item.isComplete) StatusBadge(text = "720p+1080p", color = MovizColors.Emerald)
                                        }
                                        if (!item.secondTitle.isNullOrBlank()) {
                                            Text("Alt: ${item.secondTitle}", color = MovizColors.Sky, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Text("Query: ${item.originalQuery}", color = MovizColors.TextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        IconButton(
                                            onClick = { expandedIds = if (isExpanded) expandedIds - item.id else expandedIds + item.id },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = "Details", tint = MovizColors.TextSecondary, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onRemoveItem(item.id) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "Remove", tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = item.title,
                                        onValueChange = { onUpdateItem(item.copy(title = it)) },
                                        label = { SingleLineFieldLabel("Title") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.5f)
                                    )
                                    OutlinedTextField(
                                        value = if (item.year > 0) item.year.toString() else "",
                                        onValueChange = { raw ->
                                            val digits = raw.filter { it.isDigit() }.take(4)
                                            onUpdateItem(item.copy(year = digits.toIntOrNull() ?: 0))
                                        },
                                        label = { SingleLineFieldLabel("Year") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(0.7f)
                                    )
                                }
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("published", "draft", "selected_content").forEach { st ->
                                        FilterChip(selected = item.status == st, onClick = { onUpdateItem(item.copy(status = st)) }, label = { Text(st.replace("_", " ").uppercase(), fontSize = 10.sp) })
                                    }
                                }
                                if (isExpanded) {
                                    HorizontalDivider(color = MovizColors.Border)
                                    if (item.links.isNotEmpty()) {
                                        Text("Scraped Links (${item.links.size}):", color = MovizColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        item.links.forEach { l ->
                                            Text("• ${l.name} (${l.size} ${l.unit}): ${l.url}", color = MovizColors.TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    if (item.seasons.isNotEmpty()) {
                                        Text("Seasons (${item.seasons.size}):", color = MovizColors.Sky, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        item.seasons.forEach { s ->
                                            val packCount = s.zipLinks.size + s.mkvLinks.size
                                            Text("• S${s.seasonNumber}: $packCount pack link(s), ${s.episodes.size} episode(s)", color = MovizColors.TextSecondary, fontSize = 10.sp)
                                        }
                                    }
                                    item.error?.let { err ->
                                        Text("Error: $err", color = MovizColors.Red, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Close", color = MovizColors.TextSecondary) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onCommitAll,
                        enabled = selectedCount > 0,
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) {
                        Text("Commit $selectedCount Item(s)", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun DomainSettingsDialog(
    current: DomainSettings,
    isSaving: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (DomainSettings) -> Unit
) {
    var hubcloud by remember { mutableStateOf(current.hubcloud) }
    var moviesdrive by remember { mutableStateOf(current.moviesdrive) }
    var skymovies by remember { mutableStateOf(current.skymovies) }
    var filmygo by remember { mutableStateOf(current.filmygo) }
    var hdhub4u by remember { mutableStateOf(current.hdhub4u) }
    var filmyfly by remember { mutableStateOf(current.filmyfly) }
    var detectingHubcloud by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    SelectableDialog(onDismissRequest = { if (!isSaving) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Scraper & HubCloud Domains", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    IconButton(onClick = onDismiss, enabled = !isSaving) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = hubcloud,
                        onValueChange = { hubcloud = it },
                        label = { SingleLineFieldLabel("HubCloud Active Domain") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            if (!detectingHubcloud && !isSaving) {
                                detectingHubcloud = true
                                scope.launch {
                                    val resolved = runCatching { ApiClient.resolveLatestHubcloudDomain(force = true) }.getOrNull()
                                    if (!resolved.isNullOrBlank()) {
                                        hubcloud = resolved
                                    }
                                    detectingHubcloud = false
                                }
                            }
                        },
                        enabled = !detectingHubcloud && !isSaving,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        if (detectingHubcloud) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Auto-detect", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Auto", fontSize = 12.sp)
                        }
                    }
                }
                OutlinedTextField(value = filmygo, onValueChange = { filmygo = it }, label = { SingleLineFieldLabel("FilmyGo / FilmyCab Domain") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = moviesdrive, onValueChange = { moviesdrive = it }, label = { SingleLineFieldLabel("MoviesDrive Domain") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = hdhub4u, onValueChange = { hdhub4u = it }, label = { SingleLineFieldLabel("HDHub4U Domain") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = skymovies, onValueChange = { skymovies = it }, label = { SingleLineFieldLabel("SkyMoviesHD Domain") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = filmyfly, onValueChange = { filmyfly = it }, label = { SingleLineFieldLabel("FilmyFly Domain") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(
                        onClick = {
                            val d = DomainSettings()
                            hubcloud = d.hubcloud
                            moviesdrive = d.moviesdrive
                            skymovies = d.skymovies
                            filmygo = d.filmygo
                            hdhub4u = d.hdhub4u
                            filmyfly = d.filmyfly
                        },
                        enabled = !isSaving
                    ) { Text("Reset Defaults", color = MovizColors.Amber) }

                    Button(
                        onClick = {
                            if (!isSaving) {
                                onSave(
                                    DomainSettings(
                                        hubcloud = hubcloud.trim(),
                                        moviesdrive = moviesdrive.trim(),
                                        skymovies = skymovies.trim(),
                                        filmygo = filmygo.trim(),
                                        hdhub4u = hdhub4u.trim(),
                                        filmyfly = filmyfly.trim()
                                    )
                                )
                            }
                        },
                        enabled = !isSaving,
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = Color(0xFF022C22))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Saving...", fontWeight = FontWeight.Bold)
                        } else {
                            Text("Save Domains", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
