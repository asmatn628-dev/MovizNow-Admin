package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.Episode
import com.moviznow.admin.data.model.Genre
import com.moviznow.admin.data.model.Language
import com.moviznow.admin.data.model.LinkDef
import com.moviznow.admin.data.model.Quality
import com.moviznow.admin.data.model.Season
import com.moviznow.admin.data.model.TmdbFullDetails
import com.moviznow.admin.data.model.TmdbSearchResult
import com.moviznow.admin.data.model.TmdbSeasonDetails
import com.moviznow.admin.data.model.Trailer
import com.moviznow.admin.ui.components.MovizCard
import com.moviznow.admin.ui.components.MovizConfirmDialog
import com.moviznow.admin.ui.components.MovizEmptyState
import com.moviznow.admin.ui.components.MovizFilterChip
import com.moviznow.admin.ui.components.MovizPosterThumb
import com.moviznow.admin.ui.components.MovizSearchBar
import com.moviznow.admin.ui.components.MovizSectionHeader
import com.moviznow.admin.ui.components.MovizTextField
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.isLightHex
import com.moviznow.admin.ui.theme.parseHexColor
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminUiState
import com.moviznow.admin.ui.viewmodel.QualityUpgradeSuggestion
import java.util.Locale
import java.util.UUID

@Composable
fun ContentScreen(
    state: AdminUiState,
    onSaveContent: (item: ContentItem, notifyFcm: Boolean, notifyEmail: Boolean, customEmailMessage: String?, onDone: () -> Unit) -> Unit,
    onDeleteContent: (ContentItem) -> Unit,
    onBatchUpdateStatus: (Set<String>, String) -> Unit,
    onBatchDeleteContents: (Set<String>) -> Unit,
    onSaveContentOrders: (List<ContentItem>) -> Unit,
    onScanQualityUpgrades: () -> List<QualityUpgradeSuggestion>,
    onApplyQualityUpgrade: (QualityUpgradeSuggestion) -> Unit,
    onBatchEnrichTmdb: (Set<String>) -> Unit,
    onSearchTmdb: (String) -> Unit,
    onClearTmdb: () -> Unit,
    onFetchTmdbFull: (TmdbSearchResult, (TmdbFullDetails, List<String>) -> Unit) -> Unit,
    onFetchTmdbSeason: (Int, Int, (TmdbSeasonDetails) -> Unit) -> Unit,
    onFetchImdb: (String, (String?, String?, String?, List<String>, String?) -> Unit) -> Unit,
    onSearchYoutube: (String, (String, String?) -> Unit) -> Unit,
    onShortenUrl: (String, (String) -> Unit) -> Unit,
    onExtractLinks: (String) -> Unit,
    onClearExtracted: () -> Unit,
    onSaveGenre: (id: String?, name: String) -> Unit,
    onDeleteGenre: (id: String) -> Unit,
    onSaveLanguage: (id: String?, name: String) -> Unit,
    onDeleteLanguage: (id: String) -> Unit,
    onSaveQuality: (id: String?, name: String, color: String?) -> Unit,
    onDeleteQuality: (id: String) -> Unit
) {
    var activeTab by remember { mutableStateOf("catalog") } // catalog | genres | languages | qualities

    var search by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("all") } // all | movie | series | upcoming
    var statusFilter by remember { mutableStateOf("all") } // all | published | draft | selected_content
    var missingFilter by remember { mutableStateOf("all") } // all | no_poster | no_trailer | no_imdb | no_links | duplicates
    var addedByFilter by remember { mutableStateOf("all") }
    var sortBy by remember { mutableStateOf("order") } // order | newest | title | year

    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var confirmBatchDelete by remember { mutableStateOf(false) }

    var editingContent by remember { mutableStateOf<ContentItem?>(null) }
    var deletingContent by remember { mutableStateOf<ContentItem?>(null) }
    var showReorderDialog by remember { mutableStateOf(false) }
    var upgradeSuggestions by remember { mutableStateOf<List<QualityUpgradeSuggestion>?>(null) }

    val qualityById = remember(state.qualities) { state.qualities.associateBy { it.id } }
    val contributors = remember(state.contentList) {
        state.contentList.mapNotNull { it.addedByName?.takeIf { n -> n.isNotBlank() } }.distinct().sorted()
    }
    val duplicateTitles = remember(state.contentList) {
        state.contentList.groupBy { it.title.trim().lowercase(Locale.US) }.filterValues { it.size > 1 }.keys
    }

    val filtered = remember(
        state.contentList,
        search,
        typeFilter,
        statusFilter,
        missingFilter,
        addedByFilter,
        sortBy,
        duplicateTitles
    ) {
        val q = search.trim().lowercase(Locale.US)
        state.contentList.filter { item ->
            val okType = when (typeFilter) {
                "movie" -> item.type == "movie"
                "series" -> item.type == "series"
                "upcoming" -> item.isUpcoming
                else -> true
            }
            val okStatus = statusFilter == "all" || item.status == statusFilter
            val hasLinks = if (item.type == "movie") item.movieLinks.isNotEmpty()
            else item.seasons.any { it.zipLinks.isNotEmpty() || it.mkvLinks.isNotEmpty() || it.episodes.any { e -> e.links.isNotEmpty() } }
            val okMissing = when (missingFilter) {
                "no_poster" -> item.posterUrl.isBlank()
                "no_trailer" -> item.trailerUrl.isBlank() && item.trailers.isEmpty()
                "no_imdb" -> item.imdbLink.isNullOrBlank()
                "no_links" -> !hasLinks
                "duplicates" -> duplicateTitles.contains(item.title.trim().lowercase(Locale.US))
                else -> true
            }
            val okAddedBy = addedByFilter == "all" || item.addedByName == addedByFilter
            val okSearch = q.isEmpty() ||
                item.title.lowercase(Locale.US).contains(q) ||
                item.secondTitle.orEmpty().lowercase(Locale.US).contains(q) ||
                item.year.toString().contains(q)
            okType && okStatus && okMissing && okAddedBy && okSearch
        }.let { list ->
            when (sortBy) {
                "newest" -> list.sortedByDescending { it.createdAt }
                "title" -> list.sortedBy { it.title.lowercase(Locale.US) }
                "year" -> list.sortedByDescending { it.year }
                else -> list.sortedWith(compareByDescending<ContentItem> { it.order }.thenByDescending { it.createdAt })
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(MovizColors.BgSurface)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item { MovizFilterChip(activeTab == "catalog", "Catalog (${state.contentList.size})", { activeTab = "catalog" }) }
            item { MovizFilterChip(activeTab == "genres", "Genres (${state.genres.size})", { activeTab = "genres" }, MovizColors.Sky) }
            item { MovizFilterChip(activeTab == "languages", "Languages (${state.languages.size})", { activeTab = "languages" }, MovizColors.Purple) }
            item { MovizFilterChip(activeTab == "qualities", "Qualities (${state.qualities.size})", { activeTab = "qualities" }, MovizColors.Amber) }
        }
        HorizontalDivider(color = MovizColors.Border)

        when (activeTab) {
            "catalog" -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                Button(
                                    onClick = { editingContent = ContentItem(order = state.contentList.size + 1) },
                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Add Content", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                            item {
                                OutlinedButton(
                                    onClick = {
                                        selectionMode = !selectionMode
                                        if (!selectionMode) selectedIds = emptySet()
                                    },
                                    border = BorderStroke(1.dp, if (selectionMode) MovizColors.Purple else MovizColors.BorderMuted),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.SelectAll, contentDescription = null, tint = if (selectionMode) MovizColors.Purple else MovizColors.TextSecondary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text(if (selectionMode) "Done (${selectedIds.size})" else "Select", color = if (selectionMode) MovizColors.Purple else MovizColors.TextPrimary, fontSize = 12.sp)
                                }
                            }
                            item {
                                OutlinedButton(
                                    onClick = { showReorderDialog = true },
                                    border = BorderStroke(1.dp, MovizColors.Sky.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Order", color = MovizColors.Sky, fontSize = 12.sp)
                                }
                            }
                            item {
                                OutlinedButton(
                                    onClick = { upgradeSuggestions = onScanQualityUpgrades() },
                                    border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.Upgrade, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Quality Scan", color = MovizColors.Amber, fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    if (state.isBatchEnriching) {
                        item {
                            MovizCard(borderColor = MovizColors.Sky.copy(alpha = 0.5f)) {
                                Text("Enriching from TMDB: ${state.batchEnrichProgress}/${state.batchEnrichTotal}", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                LinearProgressIndicator(
                                    progress = { if (state.batchEnrichTotal > 0) state.batchEnrichProgress.toFloat() / state.batchEnrichTotal else 0f },
                                    color = MovizColors.Sky,
                                    trackColor = MovizColors.BgElevated,
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
                                )
                            }
                        }
                    }

                    if (selectionMode && selectedIds.isNotEmpty()) {
                        item {
                            MovizCard(borderColor = MovizColors.Purple.copy(alpha = 0.5f)) {
                                Text("${selectedIds.size} item(s) selected", color = MovizColors.Purple, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    item { OutlinedButton(onClick = { selectedIds = filtered.map { it.id }.toSet() }) { Text("Select All", fontSize = 11.sp, color = MovizColors.TextPrimary) } }
                                    item { OutlinedButton(onClick = { onBatchUpdateStatus(selectedIds, "published") }) { Text("Publish", fontSize = 11.sp, color = MovizColors.Emerald) } }
                                    item { OutlinedButton(onClick = { onBatchUpdateStatus(selectedIds, "draft") }) { Text("Draft", fontSize = 11.sp, color = MovizColors.TextSecondary) } }
                                    item { OutlinedButton(onClick = { onBatchUpdateStatus(selectedIds, "selected_content") }) { Text("Selected Only", fontSize = 11.sp, color = MovizColors.Pink) } }
                                    item {
                                        OutlinedButton(onClick = { onBatchEnrichTmdb(selectedIds) }, enabled = !state.isBatchEnriching) {
                                            Text("TMDB Enrich", fontSize = 11.sp, color = MovizColors.Sky)
                                        }
                                    }
                                    item {
                                        Button(
                                            onClick = { confirmBatchDelete = true },
                                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red, contentColor = Color.White)
                                        ) { Text("Delete", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        MovizSearchBar(search, { search = it }, placeholder = "Search titles, second titles, year...")
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("all" to "All", "movie" to "Movies", "series" to "Series", "upcoming" to "Upcoming")
                                    .forEach { (k, lbl) -> item { MovizFilterChip(typeFilter == k, lbl, { typeFilter = k }) } }
                                listOf("published" to "Published", "draft" to "Draft", "selected_content" to "Selected")
                                    .forEach { (k, lbl) ->
                                        item { MovizFilterChip(statusFilter == k, lbl, { statusFilter = if (statusFilter == k) "all" else k }, statusColor(k)) }
                                    }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    "all" to "All Health",
                                    "no_poster" to "No Poster",
                                    "no_trailer" to "No Trailer",
                                    "no_imdb" to "No IMDb",
                                    "no_links" to "No Links",
                                    "duplicates" to "Duplicates (${duplicateTitles.size})"
                                ).forEach { (k, lbl) ->
                                    item { MovizFilterChip(missingFilter == k, lbl, { missingFilter = k }, MovizColors.Amber) }
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("order" to "Sort: Order", "newest" to "Newest", "title" to "A-Z", "year" to "Year")
                                    .forEach { (k, lbl) -> item { MovizFilterChip(sortBy == k, lbl, { sortBy = k }, MovizColors.Indigo) } }
                                if (contributors.isNotEmpty()) {
                                    item { MovizFilterChip(addedByFilter == "all", "By: Anyone", { addedByFilter = "all" }, MovizColors.Cyan) }
                                    contributors.forEach { cName ->
                                        item { MovizFilterChip(addedByFilter == cName, "By: $cName", { addedByFilter = cName }, MovizColors.Cyan) }
                                    }
                                }
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            MovizEmptyState(
                                icon = Icons.Default.Movie,
                                title = "No matching content",
                                subtitle = "Try clearing filters or add a new movie/series."
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { item ->
                            val q = item.qualityId?.let { qualityById[it] }
                            val isSel = selectedIds.contains(item.id)
                            MovizCard(
                                borderColor = if (isSel) MovizColors.Purple.copy(alpha = 0.7f) else MovizColors.Border,
                                onClick = {
                                    if (selectionMode) {
                                        selectedIds = if (isSel) selectedIds - item.id else selectedIds + item.id
                                    } else {
                                        editingContent = item
                                    }
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (selectionMode) {
                                        Checkbox(
                                            checked = isSel,
                                            onCheckedChange = { c -> selectedIds = if (c) selectedIds + item.id else selectedIds - item.id },
                                            colors = CheckboxDefaults.colors(checkedColor = MovizColors.Purple)
                                        )
                                    }
                                    MovizPosterThumb(item.posterUrl, width = 54.dp, height = 78.dp)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(item.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                            if (item.isUpcoming) StatusBadge("UPCOMING", MovizColors.Amber)
                                        }
                                        if (!item.secondTitle.isNullOrBlank()) {
                                            Text(item.secondTitle, color = MovizColors.TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            StatusBadge(item.type.uppercase(), if (item.type == "series") MovizColors.Purple else MovizColors.Sky)
                                            StatusBadge(item.status.uppercase(), statusColor(item.status))
                                            if (q != null) {
                                                val bg = parseHexColor(q.color, MovizColors.Amber)
                                                Surface(shape = RoundedCornerShape(6.dp), color = bg) {
                                                    Text(
                                                        q.name,
                                                        color = if (isLightHex(q.color)) Color.Black else Color.White,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        val linkCount = if (item.type == "movie") item.movieLinks.size else item.seasons.size
                                        Text(
                                            "${item.year} • ${if (item.type == "movie") "$linkCount link(s)" else "$linkCount season(s)"}" +
                                                (item.addedByName?.let { " • by $it" }.orEmpty()),
                                            color = MovizColors.TextSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Column {
                                        IconButton(onClick = { editingContent = item }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MovizColors.Sky)
                                        }
                                        IconButton(onClick = { deletingContent = item }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "genres" -> SimpleTaxonomyList(
                title = "Genres",
                items = state.genres.map { Triple(it.id, it.name, null as String?) },
                onSave = { id, name, _ -> onSaveGenre(id, name) },
                onDelete = onDeleteGenre
            )

            "languages" -> SimpleTaxonomyList(
                title = "Languages",
                items = state.languages.map { Triple(it.id, it.name, null as String?) },
                onSave = { id, name, _ -> onSaveLanguage(id, name) },
                onDelete = onDeleteLanguage
            )

            "qualities" -> SimpleTaxonomyList(
                title = "Qualities",
                items = state.qualities.map { Triple(it.id, it.name, it.color) },
                withColor = true,
                onSave = onSaveQuality,
                onDelete = onDeleteQuality
            )
        }
    }

    editingContent?.let { item ->
        ContentEditorDialog(
            initial = item,
            genres = state.genres,
            languages = state.languages,
            qualities = state.qualities,
            tmdbResults = state.tmdbResults,
            isSearchingTmdb = state.isSearchingTmdb,
            isFetchingTmdb = state.isFetchingTmdbDetails,
            extractedLinks = state.extractedLinks,
            isExtractingLinks = state.isExtractingLinks,
            onSearchTmdb = onSearchTmdb,
            onClearTmdb = onClearTmdb,
            onFetchTmdbFull = onFetchTmdbFull,
            onFetchTmdbSeason = onFetchTmdbSeason,
            onFetchImdb = onFetchImdb,
            onSearchYoutube = onSearchYoutube,
            onShortenUrl = onShortenUrl,
            onExtractLinks = onExtractLinks,
            onClearExtracted = onClearExtracted,
            onDismiss = {
                onClearTmdb()
                onClearExtracted()
                editingContent = null
            },
            onSave = { saved, nFcm, nEmail, customMsg ->
                onSaveContent(saved, nFcm, nEmail, customMsg) {
                    onClearTmdb()
                    onClearExtracted()
                    editingContent = null
                }
            }
        )
    }

    deletingContent?.let { item ->
        MovizConfirmDialog(
            title = "Delete \"${item.title}\"?",
            message = "Remove this ${item.type} permanently from Firestore chunk storage?",
            confirmLabel = "Delete",
            onConfirm = { onDeleteContent(item) },
            onDismiss = { deletingContent = null }
        )
    }

    if (confirmBatchDelete) {
        MovizConfirmDialog(
            title = "Delete ${selectedIds.size} Item(s)?",
            message = "Permanently remove the selected movies/series from catalog?",
            confirmLabel = "Delete All",
            onConfirm = {
                onBatchDeleteContents(selectedIds)
                selectedIds = emptySet()
                selectionMode = false
            },
            onDismiss = { confirmBatchDelete = false }
        )
    }

    if (showReorderDialog) {
        ReorderContentDialog(
            items = state.contentList.sortedWith(compareByDescending<ContentItem> { it.order }.thenByDescending { it.createdAt }),
            onSave = {
                onSaveContentOrders(it)
                showReorderDialog = false
            },
            onDismiss = { showReorderDialog = false }
        )
    }

    upgradeSuggestions?.let { list ->
        AlertDialog(
            onDismissRequest = { upgradeSuggestions = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Quality Upgrade Scanner (${list.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                if (list.isEmpty()) {
                    Text("All catalog items match the resolution tags detected in their links!", color = MovizColors.Emerald, fontSize = 13.sp)
                } else {
                    LazyColumn(modifier = Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(list, key = { it.content.id }) { sug ->
                            Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sug.content.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        Text("Detected ${sug.detectedLabel} -> Set ${sug.suggestedQualityName}", color = MovizColors.Amber, fontSize = 11.sp)
                                    }
                                    Button(
                                        onClick = {
                                            onApplyQualityUpgrade(sug)
                                            upgradeSuggestions = list.filterNot { it.content.id == sug.content.id }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) { Text("Apply", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { OutlinedButton(onClick = { upgradeSuggestions = null }) { Text("Close", color = MovizColors.TextPrimary) } }
        )
    }
}

@Composable
private fun SimpleTaxonomyList(
    title: String,
    items: List<Triple<String, String, String?>>,
    withColor: Boolean = false,
    onSave: (id: String?, name: String, color: String?) -> Unit,
    onDelete: (id: String) -> Unit
) {
    var editing by remember { mutableStateOf<Triple<String?, String, String?>?>(null) }
    var deletingId by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            MovizCard {
                MovizSectionHeader(
                    title = "$title (${items.size})",
                    icon = Icons.Default.VideoLibrary,
                    accent = MovizColors.Emerald,
                    trailing = {
                        Button(
                            onClick = { editing = Triple(null, "", if (withColor) "#10B981" else null) },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Add", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                )
            }
        }
        items(items, key = { it.first }) { (id, name, hex) ->
            MovizCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (withColor) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(parseHexColor(hex, MovizColors.Amber))
                            )
                        }
                        Column {
                            Text(name, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            if (withColor && !hex.isNullOrBlank()) {
                                Text(hex, color = MovizColors.TextMuted, fontSize = 11.sp)
                            }
                        }
                    }
                    Row {
                        IconButton(onClick = { editing = Triple(id, name, hex) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MovizColors.Sky)
                        }
                        IconButton(onClick = { deletingId = id }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red)
                        }
                    }
                }
            }
        }
    }

    editing?.let { (id, initName, initHex) ->
        var name by remember { mutableStateOf(initName) }
        var hex by remember { mutableStateOf(initHex ?: "#10B981") }
        AlertDialog(
            onDismissRequest = { editing = null },
            containerColor = MovizColors.BgSurface,
            title = { Text(if (id == null) "Add $title" else "Edit $title", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MovizTextField(name, { name = it }, "Name")
                    if (withColor) {
                        MovizTextField(hex, { hex = it }, "Hex Color (e.g. #10B981)")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onSave(id, name.trim(), if (withColor) hex.trim() else null)
                            editing = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black)
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { OutlinedButton(onClick = { editing = null }) { Text("Cancel") } }
        )
    }

    deletingId?.let { id ->
        MovizConfirmDialog(
            title = "Delete Entry?",
            message = "Remove this item from taxonomy?",
            confirmLabel = "Delete",
            onConfirm = { onDelete(id) },
            onDismiss = { deletingId = null }
        )
    }
}

@Composable
private fun ReorderContentDialog(
    items: List<ContentItem>,
    onSave: (List<ContentItem>) -> Unit,
    onDismiss: () -> Unit
) {
    var list by remember(items) { mutableStateOf(items) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            shape = RoundedCornerShape(16.dp),
            color = MovizColors.BgSurface
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Adjust Display Order (${list.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null, tint = MovizColors.TextSecondary) }
                }
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(list.take(80), key = { _, it -> it.id }) { idx, item ->
                        Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("#${idx + 1}", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                MovizPosterThumb(item.posterUrl, width = 30.dp, height = 42.dp, cornerRadius = 6.dp)
                                Text(item.title, color = MovizColors.TextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                IconButton(
                                    onClick = {
                                        val mut = list.toMutableList()
                                        val moving = mut.removeAt(idx)
                                        mut.add(0, moving)
                                        list = mut
                                    },
                                    enabled = idx > 0
                                ) { Text("Top", color = MovizColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                                IconButton(
                                    onClick = {
                                        val mut = list.toMutableList()
                                        val t = mut[idx]; mut[idx] = mut[idx - 1]; mut[idx - 1] = t
                                        list = mut
                                    },
                                    enabled = idx > 0
                                ) { Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = MovizColors.TextPrimary, modifier = Modifier.size(16.dp)) }
                                IconButton(
                                    onClick = {
                                        val mut = list.toMutableList()
                                        val t = mut[idx]; mut[idx] = mut[idx + 1]; mut[idx + 1] = t
                                        list = mut
                                    },
                                    enabled = idx < list.lastIndex
                                ) { Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = MovizColors.TextPrimary, modifier = Modifier.size(16.dp)) }
                            }
                        }
                    }
                }
                Button(
                    onClick = { onSave(list) },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save Order to Catalog", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun ContentEditorDialog(
    initial: ContentItem,
    genres: List<Genre>,
    languages: List<Language>,
    qualities: List<Quality>,
    tmdbResults: List<TmdbSearchResult>,
    isSearchingTmdb: Boolean,
    isFetchingTmdb: Boolean,
    extractedLinks: List<com.moviznow.admin.data.model.ExtractedLinkCandidate>,
    isExtractingLinks: Boolean,
    onSearchTmdb: (String) -> Unit,
    onClearTmdb: () -> Unit,
    onFetchTmdbFull: (TmdbSearchResult, (TmdbFullDetails, List<String>) -> Unit) -> Unit,
    onFetchTmdbSeason: (Int, Int, (TmdbSeasonDetails) -> Unit) -> Unit,
    onFetchImdb: (String, (String?, String?, String?, List<String>, String?) -> Unit) -> Unit,
    onSearchYoutube: (String, (String, String?) -> Unit) -> Unit,
    onShortenUrl: (String, (String) -> Unit) -> Unit,
    onExtractLinks: (String) -> Unit,
    onClearExtracted: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (ContentItem, notifyFcm: Boolean, notifyEmail: Boolean, customEmailMessage: String?) -> Unit
) {
    var tmdbQuery by remember { mutableStateOf(initial.title) }
    var lastTmdbTvId by remember { mutableStateOf<Int?>(null) }

    var type by remember(initial) { mutableStateOf(initial.type) }
    var title by remember(initial) { mutableStateOf(initial.title) }
    var secondTitle by remember(initial) { mutableStateOf(initial.secondTitle.orEmpty()) }
    var status by remember(initial) { mutableStateOf(initial.status) }
    var year by remember(initial) { mutableStateOf(initial.year.toString()) }
    var releaseDate by remember(initial) { mutableStateOf(initial.releaseDate.orEmpty()) }
    var runtime by remember(initial) { mutableStateOf(initial.runtime.orEmpty()) }
    var country by remember(initial) { mutableStateOf(initial.country.orEmpty()) }
    var ottPlatform by remember(initial) { mutableStateOf(initial.ottPlatform.orEmpty()) }
    var imdbLink by remember(initial) { mutableStateOf(initial.imdbLink.orEmpty()) }
    var imdbRating by remember(initial) { mutableStateOf(initial.imdbRating.orEmpty()) }
    var posterUrl by remember(initial) { mutableStateOf(initial.posterUrl) }
    var backdropUrl by remember(initial) { mutableStateOf(initial.backdropUrl.orEmpty()) }
    var trailerUrl by remember(initial) { mutableStateOf(initial.trailerUrl) }
    var trailerTitle by remember(initial) { mutableStateOf(initial.trailerTitle.orEmpty()) }
    var trailers by remember(initial) { mutableStateOf(initial.trailers) }
    var sampleUrl by remember(initial) { mutableStateOf(initial.sampleUrl.orEmpty()) }
    var description by remember(initial) { mutableStateOf(initial.description) }
    var castText by remember(initial) { mutableStateOf(initial.cast.joinToString(", ")) }
    var subtitles by remember(initial) { mutableStateOf(initial.subtitles) }
    var isUpcoming by remember(initial) { mutableStateOf(initial.isUpcoming) }
    var upcomingDate by remember(initial) { mutableStateOf(initial.upcomingDate.orEmpty()) }
    var qualityId by remember(initial) { mutableStateOf(initial.qualityId) }
    var genreIds by remember(initial) { mutableStateOf(initial.genreIds.toSet()) }
    var languageIds by remember(initial) { mutableStateOf(initial.languageIds.toSet()) }

    var movieLinks by remember(initial) { mutableStateOf(initial.movieLinks) }
    var seasons by remember(initial) { mutableStateOf(initial.seasons) }
    var editingSeasonIndex by remember { mutableStateOf<Int?>(null) }

    var extractSourceUrl by remember { mutableStateOf("") }
    var notifyFcm by remember { mutableStateOf(initial.id.isBlank()) }
    var notifyEmail by remember { mutableStateOf(false) }
    var customEmailMsg by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(10.dp),
            shape = RoundedCornerShape(16.dp),
            color = MovizColors.BgPrimary
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MovizColors.BgSurface)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (initial.id.isBlank()) "Add New Content" else "Edit: ${initial.title}",
                        color = MovizColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = MovizColors.TextSecondary)
                    }
                }
                HorizontalDivider(color = MovizColors.Border)

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        MovizCard(borderColor = MovizColors.Sky.copy(alpha = 0.4f)) {
                            MovizSectionHeader("TMDB Auto-Fill", icon = Icons.Default.AutoAwesome, accent = MovizColors.Sky)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MovizTextField(tmdbQuery, { tmdbQuery = it }, "Search TMDB Title...", modifier = Modifier.weight(1f))
                                Button(
                                    onClick = { onSearchTmdb(tmdbQuery) },
                                    enabled = !isSearchingTmdb,
                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color.Black)
                                ) {
                                    if (isSearchingTmdb || isFetchingTmdb) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.Black)
                                    } else {
                                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            if (tmdbResults.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    tmdbResults.take(6).forEach { r ->
                                        Surface(
                                            onClick = {
                                                onFetchTmdbFull(r) { details, mappedGenres ->
                                                    if (r.type == "series" || details.type == "series") {
                                                        lastTmdbTvId = r.id
                                                    }
                                                    type = details.type
                                                    title = details.title
                                                    if (!details.secondTitle.isNullOrBlank()) secondTitle = details.secondTitle
                                                    description = details.overview
                                                    if (details.posterUrl.isNotBlank()) posterUrl = details.posterUrl
                                                    if (!details.backdropUrl.isNullOrBlank()) backdropUrl = details.backdropUrl
                                                    year = details.year.toString()
                                                    releaseDate = details.releaseDate
                                                    runtime = details.runtime
                                                    if (!details.imdbLink.isNullOrBlank()) imdbLink = details.imdbLink
                                                    if (!details.imdbRating.isNullOrBlank()) imdbRating = details.imdbRating
                                                    if (!details.country.isNullOrBlank()) country = details.country
                                                    if (!details.ottPlatform.isNullOrBlank()) ottPlatform = details.ottPlatform
                                                    if (details.cast.isNotEmpty()) castText = details.cast.joinToString(", ")
                                                    if (mappedGenres.isNotEmpty()) genreIds = mappedGenres.toSet()
                                                    if (details.trailerUrl.isNotBlank()) {
                                                        trailerUrl = details.trailerUrl
                                                        trailerTitle = details.trailerTitle.orEmpty()
                                                    }
                                                    onClearTmdb()
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            color = MovizColors.BgElevated
                                        ) {
                                            Row(modifier = Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                MovizPosterThumb(r.posterUrl, width = 34.dp, height = 48.dp, cornerRadius = 6.dp)
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("${r.title} (${r.year})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                    Text("${r.type.uppercase()} • ★ ${r.voteAverage}", color = MovizColors.Sky, fontSize = 11.sp)
                                                }
                                                StatusBadge("Apply", MovizColors.Emerald)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        MovizCard {
                            Text("Type & Status", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item { MovizFilterChip(type == "movie", "Movie", { type = "movie" }, MovizColors.Sky) }
                                item { MovizFilterChip(type == "series", "Series", { type = "series" }, MovizColors.Purple) }
                                listOf("published", "draft", "selected_content").forEach { st ->
                                    item { MovizFilterChip(status == st, st.uppercase(), { status = st }, statusColor(st)) }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MovizTextField(title, { title = it }, "Primary Title", modifier = Modifier.weight(1f))
                                IconButton(onClick = {
                                    val t = title; title = secondTitle; secondTitle = t
                                }) {
                                    Icon(Icons.Default.SwapHoriz, contentDescription = "Swap Titles", tint = MovizColors.Amber)
                                }
                            }
                            MovizTextField(secondTitle, { secondTitle = it }, "Secondary / Original Title (optional)")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MovizTextField(year, { year = it }, "Year", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                                MovizTextField(runtime, { runtime = it }, "Runtime", modifier = Modifier.weight(1f))
                                MovizTextField(imdbRating, { imdbRating = it }, "IMDb ★", modifier = Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MovizTextField(releaseDate, { releaseDate = it }, "Release Date", modifier = Modifier.weight(1f))
                                MovizTextField(country, { country = it }, "Country", modifier = Modifier.weight(1f))
                            }
                            MovizTextField(ottPlatform, { ottPlatform = it }, "OTT Platform (Netflix, Prime, etc.)")
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MovizTextField(imdbLink, { imdbLink = it }, "IMDb URL or tt-ID", modifier = Modifier.weight(1f))
                                OutlinedButton(onClick = {
                                    onFetchImdb(imdbLink) { t, desc, rt, _, rat ->
                                        if (title.isBlank() && !t.isNullOrBlank()) title = t
                                        if (description.isBlank() && !desc.isNullOrBlank()) description = desc
                                        if (runtime.isBlank() && !rt.isNullOrBlank()) runtime = rt
                                        if (imdbRating.isBlank() && !rat.isNullOrBlank()) imdbRating = rat
                                    }
                                }) { Text("Fetch", fontSize = 11.sp, color = MovizColors.Amber) }
                            }
                            MovizTextField(description, { description = it }, "Overview / Synopsis", singleLine = false)
                            MovizTextField(castText, { castText = it }, "Cast (comma separated)")
                            MovizTextField(posterUrl, { posterUrl = it }, "Poster Image URL")
                            MovizTextField(backdropUrl, { backdropUrl = it }, "Backdrop Image URL")
                            MovizTextField(sampleUrl, { sampleUrl = it }, "Sample Video URL (optional)")
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Subtitles Available", color = MovizColors.TextPrimary, fontSize = 12.sp)
                                Switch(checked = subtitles, onCheckedChange = { subtitles = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Upcoming / Coming Soon", color = MovizColors.TextPrimary, fontSize = 12.sp)
                                Switch(checked = isUpcoming, onCheckedChange = { isUpcoming = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Amber))
                            }
                            if (isUpcoming) {
                                MovizTextField(upcomingDate, { upcomingDate = it }, "Upcoming Date (e.g. 2026-12-25)")
                            }
                        }
                    }

                    item {
                        MovizCard {
                            Text("Quality", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                qualities.forEach { q ->
                                    item { MovizFilterChip(qualityId == q.id, q.name, { qualityId = if (qualityId == q.id) null else q.id }, parseHexColor(q.color, MovizColors.Amber)) }
                                }
                            }
                            Text("Genres (${genreIds.size})", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                genres.forEach { g ->
                                    item { MovizFilterChip(genreIds.contains(g.id), g.name, { genreIds = if (genreIds.contains(g.id)) genreIds - g.id else genreIds + g.id }) }
                                }
                            }
                            Text("Languages (${languageIds.size})", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                languages.forEach { l ->
                                    item { MovizFilterChip(languageIds.contains(l.id), l.name, { languageIds = if (languageIds.contains(l.id)) languageIds - l.id else languageIds + l.id }, MovizColors.Purple) }
                                }
                            }
                        }
                    }

                    item {
                        MovizCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Trailers (${trailers.size + if (trailerUrl.isNotBlank()) 1 else 0})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                OutlinedButton(onClick = {
                                    onSearchYoutube(title.ifBlank { tmdbQuery }) { url, yt ->
                                        trailerUrl = url
                                        if (!yt.isNullOrBlank()) trailerTitle = yt
                                    }
                                }) { Text("Find YouTube", fontSize = 11.sp, color = MovizColors.Red) }
                            }
                            MovizTextField(trailerUrl, { trailerUrl = it }, "Primary Trailer URL")
                            MovizTextField(trailerTitle, { trailerTitle = it }, "Primary Trailer Label")
                            trailers.forEachIndexed { idx, tr ->
                                Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(tr.title.ifBlank { "Trailer ${idx + 1}" }, color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                            Text(tr.url, color = MovizColors.TextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        IconButton(onClick = { trailers = trailers.filterIndexed { i, _ -> i != idx } }) {
                                            Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                            OutlinedButton(onClick = {
                                if (trailerUrl.isNotBlank()) {
                                    trailers = trailers + Trailer(id = "tr_${System.currentTimeMillis()}", url = trailerUrl, title = trailerTitle.ifBlank { "Official Trailer" })
                                }
                            }) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(15.dp))
                                Text("Add Current to Multi-Trailers List", fontSize = 11.sp, color = MovizColors.Emerald)
                            }
                        }
                    }

                    item {
                        MovizCard(borderColor = MovizColors.Purple.copy(alpha = 0.4f)) {
                            MovizSectionHeader(
                                title = "Smart Link Extractor",
                                subtitle = "MDrive, HubCloud, HDHub4u, MoviesDrive, FilesDL, HowBlogs, FilmyGo/Fly, SkyMoviesHD",
                                icon = Icons.Default.Link,
                                accent = MovizColors.Purple
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MovizTextField(extractSourceUrl, { extractSourceUrl = it }, "Paste source page URL...", modifier = Modifier.weight(1f))
                                Button(
                                    onClick = { onExtractLinks(extractSourceUrl) },
                                    enabled = !isExtractingLinks,
                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Purple, contentColor = Color.White)
                                ) {
                                    if (isExtractingLinks) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                    else Text("Extract", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (extractedLinks.isNotEmpty()) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("${extractedLinks.size} link(s) found", color = MovizColors.Emerald, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Button(
                                        onClick = {
                                            val newLinks = extractedLinks.map {
                                                LinkDef(
                                                    id = "ext_${UUID.randomUUID().toString().take(6)}",
                                                    name = it.title.ifBlank { "Download" },
                                                    url = it.url,
                                                    size = it.size,
                                                    unit = it.unit,
                                                    season = it.season,
                                                    episode = it.episode,
                                                    isFullSeasonMKV = it.isFullSeasonMKV,
                                                    isFullSeasonZIP = it.isFullSeasonZIP,
                                                    isSample = it.isSample
                                                )
                                            }
                                            if (type == "movie") {
                                                movieLinks = movieLinks + newLinks
                                            } else {
                                                val sNum = newLinks.firstNotNullOfOrNull { it.season } ?: 1
                                                val existingIdx = seasons.indexOfFirst { it.seasonNumber == sNum }
                                                val targetSeason = if (existingIdx >= 0) seasons[existingIdx] else Season(id = "s$sNum", seasonNumber = sNum, title = "Season $sNum")
                                                val zips = targetSeason.zipLinks + newLinks.filter { it.isFullSeasonZIP }
                                                val mkvs = targetSeason.mkvLinks + newLinks.filter { it.isFullSeasonMKV || (!it.isFullSeasonZIP && it.episode == null) }
                                                val updatedEpMap = targetSeason.episodes.associateBy { it.episodeNumber }.toMutableMap()
                                                newLinks.filter { it.episode != null }.forEach { lnk ->
                                                    val eNum = lnk.episode!!
                                                    val cur = updatedEpMap[eNum] ?: Episode(id = "e$eNum", episodeNumber = eNum, title = "Episode $eNum")
                                                    updatedEpMap[eNum] = cur.copy(links = cur.links + lnk)
                                                }
                                                val nextSeason = targetSeason.copy(
                                                    zipLinks = zips,
                                                    mkvLinks = mkvs,
                                                    episodes = updatedEpMap.values.sortedBy { it.episodeNumber }
                                                )
                                                seasons = if (existingIdx >= 0) {
                                                    seasons.mapIndexed { idx, s -> if (idx == existingIdx) nextSeason else s }
                                                } else {
                                                    (seasons + nextSeason).sortedBy { it.seasonNumber }
                                                }
                                            }
                                            onClearExtracted()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) { Text("Import All", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }

                    if (type == "movie") {
                        item {
                            LinksListEditorCard(
                                title = "Movie Download Links (${movieLinks.size})",
                                links = movieLinks,
                                onChange = { movieLinks = it },
                                onShortenUrl = onShortenUrl
                            )
                        }
                    } else {
                        item {
                            MovizCard {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Series Seasons (${seasons.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (lastTmdbTvId != null) {
                                            OutlinedButton(onClick = {
                                                val nextNum = (seasons.maxOfOrNull { it.seasonNumber } ?: 0) + 1
                                                onFetchTmdbSeason(lastTmdbTvId!!, nextNum) { tSeason ->
                                                    val newS = Season(
                                                        id = "s${tSeason.seasonNumber}",
                                                        seasonNumber = tSeason.seasonNumber,
                                                        title = tSeason.title,
                                                        year = tSeason.year,
                                                        airDate = tSeason.airDate,
                                                        episodes = tSeason.episodes.map {
                                                            Episode(id = "e${it.episodeNumber}", episodeNumber = it.episodeNumber, title = it.title, description = it.description, duration = it.duration, airDate = it.airDate)
                                                        }
                                                    )
                                                    seasons = (seasons + newS).sortedBy { it.seasonNumber }
                                                }
                                            }) { Text("TMDB S+", fontSize = 11.sp, color = MovizColors.Sky) }
                                        }
                                        Button(
                                            onClick = {
                                                val nextNum = (seasons.maxOfOrNull { it.seasonNumber } ?: 0) + 1
                                                seasons = seasons + Season(id = "s$nextNum", seasonNumber = nextNum, title = "Season $nextNum")
                                                editingSeasonIndex = seasons.lastIndex
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Purple, contentColor = Color.White),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) { Text("+ Season", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                    }
                                }
                                seasons.forEachIndexed { idx, s ->
                                    Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated) {
                                        Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Season ${s.seasonNumber}: ${s.title.ifBlank { "Untitled" }}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                Text("${s.zipLinks.size} ZIP • ${s.mkvLinks.size} MKV • ${s.episodes.size} Ep(s)", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                            }
                                            IconButton(onClick = { editingSeasonIndex = idx }) { Icon(Icons.Default.Edit, contentDescription = null, tint = MovizColors.Sky) }
                                            IconButton(onClick = { seasons = seasons.filterIndexed { i, _ -> i != idx } }) { Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red) }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (status == "published") {
                        item {
                            MovizCard(borderColor = MovizColors.Emerald.copy(alpha = 0.35f)) {
                                Text("Release Notifications", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Send Push Notification (FCM)", color = MovizColors.TextPrimary, fontSize = 12.sp)
                                    Switch(checked = notifyFcm, onCheckedChange = { notifyFcm = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Send Email Newsletter", color = MovizColors.TextPrimary, fontSize = 12.sp)
                                    Switch(checked = notifyEmail, onCheckedChange = { notifyEmail = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Amber))
                                }
                                if (notifyEmail) {
                                    MovizTextField(customEmailMsg, { customEmailMsg = it }, "Custom Email Message (optional)", singleLine = false)
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MovizColors.Border)
                Row(
                    modifier = Modifier.fillMaxWidth().background(MovizColors.BgSurface).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Cancel", color = MovizColors.TextSecondary)
                    }
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                val updated = initial.copy(
                                    type = type,
                                    title = title.trim(),
                                    secondTitle = secondTitle.trim().takeIf { it.isNotBlank() },
                                    description = description.trim(),
                                    posterUrl = posterUrl.trim(),
                                    backdropUrl = backdropUrl.trim().takeIf { it.isNotBlank() },
                                    trailerUrl = trailerUrl.trim(),
                                    trailerTitle = trailerTitle.trim().takeIf { it.isNotBlank() },
                                    trailers = trailers,
                                    sampleUrl = sampleUrl.trim().takeIf { it.isNotBlank() },
                                    imdbLink = imdbLink.trim().takeIf { it.isNotBlank() },
                                    imdbRating = imdbRating.trim().takeIf { it.isNotBlank() },
                                    genreIds = genreIds.toList(),
                                    languageIds = languageIds.toList(),
                                    qualityId = qualityId,
                                    cast = castText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                    year = year.toIntOrNull() ?: 2026,
                                    releaseDate = releaseDate.trim().takeIf { it.isNotBlank() },
                                    runtime = runtime.trim().takeIf { it.isNotBlank() },
                                    country = country.trim().takeIf { it.isNotBlank() },
                                    ottPlatform = ottPlatform.trim().takeIf { it.isNotBlank() },
                                    subtitles = subtitles,
                                    status = status,
                                    isUpcoming = isUpcoming,
                                    upcomingDate = upcomingDate.trim().takeIf { it.isNotBlank() },
                                    movieLinks = if (type == "movie") movieLinks else emptyList(),
                                    seasons = if (type == "series") seasons else emptyList()
                                )
                                onSave(updated, notifyFcm, notifyEmail, customEmailMsg.trim().takeIf { it.isNotBlank() })
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black),
                        modifier = Modifier.weight(1f)
                    ) { Text("Save Content", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }

    editingSeasonIndex?.let { sIdx ->
        val season = seasons.getOrNull(sIdx)
        if (season != null) {
            SeasonEditorDialog(
                season = season,
                tmdbTvId = lastTmdbTvId,
                onFetchTmdbSeason = onFetchTmdbSeason,
                onShortenUrl = onShortenUrl,
                onSave = { updated ->
                    seasons = seasons.mapIndexed { i, s -> if (i == sIdx) updated else s }
                    editingSeasonIndex = null
                },
                onDismiss = { editingSeasonIndex = null }
            )
        }
    }
}

@Composable
private fun LinksListEditorCard(
    title: String,
    links: List<LinkDef>,
    onChange: (List<LinkDef>) -> Unit,
    onShortenUrl: (String, (String) -> Unit) -> Unit
) {
    var addingLink by remember { mutableStateOf(false) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }

    MovizCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Button(
                onClick = { addingLink = true },
                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) { Text("+ Link", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
        }
        links.forEachIndexed { idx, l ->
            Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated) {
                Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${l.name.ifBlank { "Download" }} (${l.size} ${l.unit})", color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(l.url, color = MovizColors.TextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { editingIndex = idx }) { Icon(Icons.Default.Edit, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(16.dp)) }
                    IconButton(onClick = { onChange(links.filterIndexed { i, _ -> i != idx }) }) { Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(16.dp)) }
                }
            }
        }
    }

    if (addingLink || editingIndex != null) {
        val existing = editingIndex?.let { links.getOrNull(it) }
        var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
        var url by remember(existing) { mutableStateOf(existing?.url.orEmpty()) }
        var tiny by remember(existing) { mutableStateOf(existing?.tinyUrl.orEmpty()) }
        var size by remember(existing) { mutableStateOf(existing?.size.orEmpty()) }
        var unit by remember(existing) { mutableStateOf(existing?.unit ?: "GB") }
        var isSample by remember(existing) { mutableStateOf(existing?.isSample ?: false) }

        AlertDialog(
            onDismissRequest = { addingLink = false; editingIndex = null },
            containerColor = MovizColors.BgSurface,
            title = { Text(if (existing == null) "Add Link" else "Edit Link", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MovizTextField(name, { name = it }, "Label (e.g. 1080p x264)")
                    MovizTextField(url, { url = it }, "Download URL", singleLine = false)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MovizTextField(tiny, { tiny = it }, "TinyURL (optional)", modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { onShortenUrl(url) { tiny = it } }) { Text("Tiny", fontSize = 11.sp, color = MovizColors.Amber) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MovizTextField(size, { size = it }, "Size", modifier = Modifier.weight(1f))
                        MovizTextField(unit, { unit = it }, "Unit (MB/GB)", modifier = Modifier.weight(1f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isSample, onCheckedChange = { isSample = it })
                        Text("Sample Clip Link", color = MovizColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (url.isNotBlank()) {
                            val built = (existing ?: LinkDef(id = "lnk_${UUID.randomUUID().toString().take(6)}")).copy(
                                name = name.trim(),
                                url = url.trim(),
                                tinyUrl = tiny.trim().takeIf { it.isNotBlank() },
                                size = size.trim(),
                                unit = unit.trim().ifBlank { "MB" },
                                isSample = isSample
                            )
                            onChange(if (editingIndex != null) links.mapIndexed { i, x -> if (i == editingIndex) built else x } else links + built)
                            addingLink = false
                            editingIndex = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black)
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { OutlinedButton(onClick = { addingLink = false; editingIndex = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SeasonEditorDialog(
    season: Season,
    tmdbTvId: Int?,
    onFetchTmdbSeason: (Int, Int, (TmdbSeasonDetails) -> Unit) -> Unit,
    onShortenUrl: (String, (String) -> Unit) -> Unit,
    onSave: (Season) -> Unit,
    onDismiss: () -> Unit
) {
    var seasonNum by remember(season) { mutableStateOf(season.seasonNumber.toString()) }
    var title by remember(season) { mutableStateOf(season.title) }
    var year by remember(season) { mutableStateOf(season.year?.toString().orEmpty()) }
    var trailerUrl by remember(season) { mutableStateOf(season.trailerUrl) }
    var folderLink by remember(season) { mutableStateOf(season.folderLink) }
    var isUpcoming by remember(season) { mutableStateOf(season.isUpcoming) }
    var airDate by remember(season) { mutableStateOf(season.airDate.orEmpty()) }
    var zipLinks by remember(season) { mutableStateOf(season.zipLinks) }
    var mkvLinks by remember(season) { mutableStateOf(season.mkvLinks) }
    var episodes by remember(season) { mutableStateOf(season.episodes) }
    var editingEpIndex by remember { mutableStateOf<Int?>(null) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize().padding(12.dp), shape = RoundedCornerShape(16.dp), color = MovizColors.BgPrimary) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().background(MovizColors.BgSurface).padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Edit Season ${season.seasonNumber}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null, tint = MovizColors.TextSecondary) }
                }
                LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        MovizCard {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MovizTextField(seasonNum, { seasonNum = it }, "Season #", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                                MovizTextField(year, { year = it }, "Year", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            }
                            MovizTextField(title, { title = it }, "Season Title")
                            MovizTextField(trailerUrl, { trailerUrl = it }, "Season Trailer URL")
                            MovizTextField(folderLink, { folderLink = it }, "Folder Link")
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Upcoming Season", color = MovizColors.TextPrimary, fontSize = 12.sp)
                                Switch(checked = isUpcoming, onCheckedChange = { isUpcoming = it })
                            }
                            if (isUpcoming) MovizTextField(airDate, { airDate = it }, "Air Date")
                            if (tmdbTvId != null) {
                                OutlinedButton(onClick = {
                                    val sn = seasonNum.toIntOrNull() ?: season.seasonNumber
                                    onFetchTmdbSeason(tmdbTvId, sn) { ts ->
                                        title = ts.title
                                        year = ts.year?.toString().orEmpty()
                                        airDate = ts.airDate.orEmpty()
                                        episodes = ts.episodes.map {
                                            Episode(id = "e${it.episodeNumber}", episodeNumber = it.episodeNumber, title = it.title, description = it.description, duration = it.duration, airDate = it.airDate)
                                        }
                                    }
                                }) { Text("Sync Episodes from TMDB", color = MovizColors.Sky, fontSize = 11.sp) }
                            }
                        }
                    }
                    item { LinksListEditorCard("Full Season ZIP Links (${zipLinks.size})", zipLinks, { zipLinks = it }, onShortenUrl) }
                    item { LinksListEditorCard("Full Season MKV Links (${mkvLinks.size})", mkvLinks, { mkvLinks = it }, onShortenUrl) }
                    item {
                        MovizCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Episodes (${episodes.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Button(
                                    onClick = {
                                        val nextEp = (episodes.maxOfOrNull { it.episodeNumber } ?: 0) + 1
                                        episodes = episodes + Episode(id = "e$nextEp", episodeNumber = nextEp, title = "Episode $nextEp")
                                        editingEpIndex = episodes.lastIndex
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color.Black),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) { Text("+ Ep", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            }
                            episodes.forEachIndexed { idx, ep ->
                                Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("E${ep.episodeNumber}: ${ep.title}", color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                            Text("${ep.links.size} link(s) • ${ep.duration}", color = MovizColors.TextMuted, fontSize = 10.sp)
                                        }
                                        IconButton(onClick = { editingEpIndex = idx }) { Icon(Icons.Default.Edit, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(16.dp)) }
                                        IconButton(onClick = { episodes = episodes.filterIndexed { i, _ -> i != idx } }) { Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(16.dp)) }
                                    }
                                }
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().background(MovizColors.BgSurface).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                    Button(
                        onClick = {
                            onSave(
                                season.copy(
                                    seasonNumber = seasonNum.toIntOrNull() ?: season.seasonNumber,
                                    title = title.trim(),
                                    year = year.toIntOrNull(),
                                    trailerUrl = trailerUrl.trim(),
                                    folderLink = folderLink.trim(),
                                    isUpcoming = isUpcoming,
                                    airDate = airDate.trim().takeIf { it.isNotBlank() },
                                    zipLinks = zipLinks,
                                    mkvLinks = mkvLinks,
                                    episodes = episodes
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black),
                        modifier = Modifier.weight(1f)
                    ) { Text("Save Season", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }

    editingEpIndex?.let { idx ->
        val ep = episodes.getOrNull(idx)
        if (ep != null) {
            var epNum by remember(ep) { mutableStateOf(ep.episodeNumber.toString()) }
            var epTitle by remember(ep) { mutableStateOf(ep.title) }
            var epDesc by remember(ep) { mutableStateOf(ep.description) }
            var epDur by remember(ep) { mutableStateOf(ep.duration) }
            var epLinks by remember(ep) { mutableStateOf(ep.links) }

            AlertDialog(
                onDismissRequest = { editingEpIndex = null },
                containerColor = MovizColors.BgSurface,
                title = { Text("Episode ${ep.episodeNumber}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { MovizTextField(epNum, { epNum = it }, "Episode #", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)) }
                        item { MovizTextField(epTitle, { epTitle = it }, "Title") }
                        item { MovizTextField(epDur, { epDur = it }, "Duration (e.g. 48m)") }
                        item { MovizTextField(epDesc, { epDesc = it }, "Description", singleLine = false) }
                        item { LinksListEditorCard("Episode Links (${epLinks.size})", epLinks, { epLinks = it }, onShortenUrl) }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val updated = ep.copy(
                                episodeNumber = epNum.toIntOrNull() ?: ep.episodeNumber,
                                title = epTitle.trim(),
                                description = epDesc.trim(),
                                duration = epDur.trim(),
                                links = epLinks
                            )
                            episodes = episodes.mapIndexed { i, x -> if (i == idx) updated else x }
                            editingEpIndex = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black)
                    ) { Text("Save Ep", fontWeight = FontWeight.Bold) }
                },
                dismissButton = { OutlinedButton(onClick = { editingEpIndex = null }) { Text("Cancel") } }
            )
        }
    }
}
