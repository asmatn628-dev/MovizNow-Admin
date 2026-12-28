package com.moviznow.admin.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.AppCollection
import com.moviznow.admin.data.model.AppSettings
import com.moviznow.admin.data.model.BatchMediaPreferences
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.Genre
import com.moviznow.admin.data.model.Language
import com.moviznow.admin.data.model.PendingChangeItem
import com.moviznow.admin.data.model.Quality
import com.moviznow.admin.data.model.SharePrepResult
import com.moviznow.admin.data.model.TelegramDownloadResult
import com.moviznow.admin.data.model.UpgradeCandidate
import com.moviznow.admin.data.util.CatalogSyncEngine
import com.moviznow.admin.data.util.CatalogSyncMode
import com.moviznow.admin.data.util.LocalRemoteDiffItem
import com.moviznow.admin.data.util.LocalSyncCategory
import com.moviznow.admin.data.util.PlayStoreVersionState
import com.moviznow.admin.data.util.SyncAction
import com.moviznow.admin.data.util.SyncDiffStatus
import com.moviznow.admin.data.util.SyncTargetType
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.parseHexColorOrDefault
import com.moviznow.admin.ui.viewmodel.TargetCatalogSyncState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

@Composable
fun BatchFetchDialog(
    contentList: List<ContentItem>,
    prefs: BatchMediaPreferences,
    isSavingPrefs: Boolean = false,
    isBatchFetching: Boolean,
    progress: Pair<Int, Int>?,
    statusMap: Map<String, String> = emptyMap(),
    preselectedIds: Set<String> = emptySet(),
    initialMode: String = "media",
    onDismiss: () -> Unit,
    onUpdatePrefs: (BatchMediaPreferences, () -> Unit) -> Unit,
    onStartBatchFetch: (List<ContentItem>) -> Unit,
    onStartBatchFetchLinks: ((List<ContentItem>) -> Unit)? = null
) {
    var fetchMode by remember(initialMode) { mutableStateOf(initialMode) }
    var scopeFilter by remember(preselectedIds, fetchMode) {
        mutableStateOf(
            when {
                preselectedIds.isNotEmpty() -> "selected"
                fetchMode == "links" -> "missing_links"
                else -> "missing_media"
            }
        )
    }
    var draftPrefs by remember(prefs) { mutableStateOf(prefs) }
    val hasPrefChanges = draftPrefs != prefs

    val targets by produceState(initialValue = emptyList<ContentItem>(), contentList, scopeFilter, preselectedIds) {
        value = withContext(Dispatchers.Default) {
            when (scopeFilter) {
                "selected" -> contentList.filter { preselectedIds.contains(it.id) }
                "missing_media" -> contentList.filter {
                    it.posterUrl.isBlank() || it.description.isBlank() || it.backdropUrl.isNullOrBlank() || it.trailerUrl.isBlank()
                }
                "missing_links" -> contentList.filter {
                    if (it.type == "movie") it.movieLinks.none { l -> l.url.isNotBlank() }
                    else it.seasons.isEmpty() || it.seasons.all { s -> s.zipLinks.isEmpty() && s.mkvLinks.isEmpty() && s.episodes.isEmpty() }
                }
                "movies" -> contentList.filter { it.type == "movie" }
                "series" -> contentList.filter { it.type == "series" }
                else -> contentList
            }
        }
    }

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MovizColors.Emerald)
                        Column {
                            Text(
                                text = if (fetchMode == "links") "Batch Fetch Missing Links" else "Batch Fetch Missing Media",
                                color = MovizColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text("Target items: ${targets.size}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                        }
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                if (onStartBatchFetchLinks != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = fetchMode == "media", onClick = { fetchMode = "media" }, label = { Text("Missing Media (TMDB)", fontSize = 11.sp) })
                        FilterChip(selected = fetchMode == "links", onClick = { fetchMode = "links" }, label = { Text("Batch Fetch Links", fontSize = 11.sp) })
                    }
                }

                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val chips = buildList {
                        if (preselectedIds.isNotEmpty()) add("selected" to "Selected (${preselectedIds.size})")
                        if (fetchMode == "links") add("missing_links" to "Missing Links") else add("missing_media" to "Missing Media Only")
                        add("movies" to "All Movies")
                        add("series" to "All Series")
                        add("all" to "Entire Catalog")
                    }
                    chips.forEach { (k, lbl) ->
                        FilterChip(selected = scopeFilter == k, onClick = { scopeFilter = k }, label = { Text(lbl, fontSize = 11.sp) })
                    }
                }

                if (progress != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { if (progress.second > 0) progress.first.toFloat() / progress.second else 0f },
                            color = MovizColors.Emerald,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Processing ${progress.first} / ${progress.second}...", color = MovizColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (fetchMode == "media") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                    Text("Fields to Auto-Populate from TMDB:", color = MovizColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    OutlinedButton(
                        onClick = {
                            if (!isSavingPrefs) {
                                onUpdatePrefs(draftPrefs) {}
                            }
                        },
                        enabled = !isSavingPrefs && hasPrefChanges,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        if (isSavingPrefs) {
                            CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp, color = MovizColors.Emerald)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Saving...", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        } else {
                            Text(if (hasPrefChanges) "Save Settings" else "Saved", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                    val toggles = remember(draftPrefs) {
                        listOf(
                            Triple("Overwrite Title", draftPrefs.fetchTitle) { v: Boolean -> draftPrefs = draftPrefs.copy(fetchTitle = v) },
                            Triple("Second Title", draftPrefs.fetchSecondTitle) { v: Boolean -> draftPrefs = draftPrefs.copy(fetchSecondTitle = v) },
                            Triple("Poster URL", draftPrefs.fetchPoster) { v: Boolean -> draftPrefs = draftPrefs.copy(fetchPoster = v) },
                            Triple("Backdrop URL", draftPrefs.fetchBackdrop) { v: Boolean -> draftPrefs = draftPrefs.copy(fetchBackdrop = v) },
                            Triple("Description", draftPrefs.fetchDescription) { v: Boolean -> draftPrefs = draftPrefs.copy(fetchDescription = v) },
                            Triple("YouTube Trailer", draftPrefs.fetchTrailer) { v: Boolean -> draftPrefs = draftPrefs.copy(fetchTrailer = v) },
                            Triple("Genres", draftPrefs.fetchGenres) { v: Boolean -> draftPrefs = draftPrefs.copy(fetchGenres = v) },
                            Triple("Languages", draftPrefs.fetchLanguages) { v: Boolean -> draftPrefs = draftPrefs.copy(fetchLanguages = v) },
                            Triple("Quality", draftPrefs.fetchQuality) { v: Boolean -> draftPrefs = draftPrefs.copy(fetchQuality = v) },
                            Triple("Cast List", draftPrefs.fetchCast) { v: Boolean -> draftPrefs = draftPrefs.copy(fetchCast = v) },
                            Triple("IMDb Link", draftPrefs.fetchImdbLink) { v: Boolean -> draftPrefs = draftPrefs.copy(fetchImdbLink = v) },
                            Triple("IMDb Rating", draftPrefs.fetchImdbRating) { v: Boolean -> draftPrefs = draftPrefs.copy(fetchImdbRating = v) },
                            Triple("Year", draftPrefs.fetchYear) { v: Boolean -> draftPrefs = draftPrefs.copy(fetchYear = v) },
                            Triple("Release Date", draftPrefs.fetchReleaseDate) { v: Boolean -> draftPrefs = draftPrefs.copy(fetchReleaseDate = v) },
                            Triple("Runtime", draftPrefs.fetchRuntime) { v: Boolean -> draftPrefs = draftPrefs.copy(fetchRuntime = v) },
                            Triple("Country", draftPrefs.fetchCountry) { v: Boolean -> draftPrefs = draftPrefs.copy(fetchCountry = v) },
                            Triple("OTT Platform", draftPrefs.fetchOttPlatform) { v: Boolean -> draftPrefs = draftPrefs.copy(fetchOttPlatform = v) },
                            Triple("Subtitles", draftPrefs.fetchSubtitles) { v: Boolean -> draftPrefs = draftPrefs.copy(fetchSubtitles = v) },
                            Triple("Fetch Seasons (Series)", draftPrefs.fetchSeasons) { v: Boolean -> draftPrefs = draftPrefs.copy(fetchSeasons = v) },
                            Triple("Add Upcoming Episodes", draftPrefs.addUpcomingEpisodes) { v: Boolean -> draftPrefs = draftPrefs.copy(addUpcomingEpisodes = v) },
                            Triple("Air Dates", draftPrefs.airDates) { v: Boolean -> draftPrefs = draftPrefs.copy(airDates = v) }
                        )
                    }
                    LazyColumn(
                        modifier = Modifier.height(220.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(toggles, key = { it.first }) { (label, checked, onChange) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onChange(!checked) },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = checked, onCheckedChange = onChange, colors = CheckboxDefaults.colors(checkedColor = MovizColors.Emerald))
                                Text(label, color = MovizColors.TextPrimary, fontSize = 13.sp)
                            }
                        }
                    }
                } else {
                    Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, border = BorderStroke(1.dp, MovizColors.Sky.copy(alpha = 0.35f)), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Runs the 5-stage scraper waterfall across selected or missing-links items and opens Batch Review so you can verify & commit new links safely.",
                            color = MovizColors.TextSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (statusMap.isNotEmpty()) {
                    HorizontalDivider(color = MovizColors.Border)
                    Text("Live Progress Queue (${statusMap.size})", color = MovizColors.Sky, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    LazyColumn(
                        modifier = Modifier.height(130.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(targets.take(40), key = { it.id }) { item ->
                            val st = statusMap[item.id] ?: "Pending"
                            val color = when (st) {
                                "Updated" -> MovizColors.Emerald
                                "Processing" -> MovizColors.Sky
                                "Failed" -> MovizColors.Red
                                else -> MovizColors.TextMuted
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(item.title, color = MovizColors.TextPrimary, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                StatusBadge(text = st.uppercase(), color = color)
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Close", color = MovizColors.TextSecondary) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (fetchMode == "links" && onStartBatchFetchLinks != null) {
                                onStartBatchFetchLinks(targets)
                            } else if (hasPrefChanges) {
                                onUpdatePrefs(draftPrefs) {
                                    onStartBatchFetch(targets)
                                }
                            } else {
                                onStartBatchFetch(targets)
                            }
                        },
                        enabled = !isBatchFetching && !isSavingPrefs && targets.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) {
                        if (isBatchFetching || isSavingPrefs) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = Color(0xFF022C22))
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            if (isBatchFetching) "Running..."
                            else if (fetchMode == "links") "Fetch Links (${targets.size})"
                            else "Run Batch Fetch (${targets.size})",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AdjustContentsDialog(
    contentList: List<ContentItem>,
    onDismiss: () -> Unit,
    onSaveOrders: (List<ContentItem>) -> Unit
) {
    var ordered by remember(contentList) { mutableStateOf<List<ContentItem>>(emptyList()) }
    var isInitialSorting by remember(contentList) { mutableStateOf(true) }
    LaunchedEffect(contentList) {
        ordered = withContext(Dispatchers.Default) {
            contentList.sortedWith(compareByDescending<ContentItem> { it.order }.thenByDescending { it.createdAt })
        }
        isInitialSorting = false
    }
    var search by remember { mutableStateOf("") }
    var visibleLimit by remember { mutableIntStateOf(50) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var moveIndexInput by remember { mutableStateOf("1") }

    val isSearchActive = search.isNotBlank()
    val visible by produceState(initialValue = emptyList<Pair<Int, ContentItem>>(), ordered, search) {
        value = withContext(Dispatchers.Default) {
            val q = search.trim().lowercase()
            ordered.mapIndexed { idx, item -> idx to item }
                .filter { q.isEmpty() || it.second.title.lowercase().contains(q) }
        }
    }

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.90f)
                .padding(12.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Adjust Display Order (${ordered.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search title to inspect...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (isSearchActive) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MovizColors.Amber.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Reordering and Reset Sequential are disabled while searching so relative catalog order cannot be corrupted.",
                            color = MovizColors.Amber,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                // Batch Move & Reset Controls
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        enabled = !isSearchActive,
                        onClick = {
                            ordered = ordered.mapIndexed { idx, c -> c.copy(order = ordered.size - idx) }
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) { Text("Reset Sequential", fontSize = 11.sp, color = if (isSearchActive) MovizColors.TextMuted else MovizColors.Amber) }

                    OutlinedButton(
                        onClick = {
                            ordered = ordered.sortedWith(compareByDescending<ContentItem> { it.order }.thenByDescending { it.createdAt })
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) { Text("Sort by Order #", fontSize = 11.sp, color = MovizColors.Sky) }

                    if (selectedIds.isNotEmpty()) {
                        OutlinedButton(
                            enabled = !isSearchActive,
                            onClick = {
                                val picked = ordered.filter { selectedIds.contains(it.id) }
                                val rest = ordered.filterNot { selectedIds.contains(it.id) }
                                val combined = picked + rest
                                ordered = combined.mapIndexed { idx, c -> c.copy(order = combined.size - idx) }
                                selectedIds = emptySet()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) { Text("Move ${selectedIds.size} to Top", fontSize = 11.sp, color = if (isSearchActive) MovizColors.TextMuted else MovizColors.Sky) }

                        OutlinedTextField(
                            value = moveIndexInput,
                            onValueChange = { moveIndexInput = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Pos #") },
                            enabled = !isSearchActive,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.width(68.dp)
                        )

                        Button(
                            enabled = !isSearchActive,
                            onClick = {
                                val pos = ((moveIndexInput.toIntOrNull() ?: 1) - 1).coerceIn(0, ordered.size)
                                val picked = ordered.filter { selectedIds.contains(it.id) }
                                val rest = ordered.filterNot { selectedIds.contains(it.id) }.toMutableList()
                                rest.addAll(pos.coerceIn(0, rest.size), picked)
                                ordered = rest.mapIndexed { idx, c -> c.copy(order = rest.size - idx) }
                                selectedIds = emptySet()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) { Text("Move & Cascade", fontSize = 11.sp, fontWeight = FontWeight.Bold) }

                        TextButton(onClick = { selectedIds = emptySet() }) { Text("Clear", fontSize = 10.sp) }
                    }
                }

                if (isInitialSorting) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MovizColors.Emerald)
                    }
                } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(visible.take(visibleLimit), key = { it.second.id }) { (idx, item) ->
                        val isChecked = selectedIds.contains(item.id)
                        var isDragging by remember { mutableStateOf(false) }
                        var dragOffsetY by remember { mutableFloatStateOf(0f) }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isDragging) MovizColors.Emerald.copy(alpha = 0.14f) else if (isChecked) MovizColors.Emerald.copy(alpha = 0.08f) else MovizColors.BgElevated,
                            border = if (isDragging || isChecked) BorderStroke(1.dp, MovizColors.Emerald) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .draggableReorderItem(isDragging, dragOffsetY)
                        ) {
                            Row(
                                modifier = Modifier.padding(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                DragHandleButton(
                                    enabled = !isSearchActive,
                                    canMoveUp = !isSearchActive && idx > 0,
                                    canMoveDown = !isSearchActive && idx < ordered.lastIndex,
                                    stepDp = 64.dp,
                                    onMoveUp = {
                                        if (idx > 0) {
                                            val mut = ordered.toMutableList()
                                            val tmp = mut[idx - 1]
                                            mut[idx - 1] = mut[idx]
                                            mut[idx] = tmp
                                            ordered = mut
                                        }
                                    },
                                    onMoveDown = {
                                        if (idx < ordered.lastIndex) {
                                            val mut = ordered.toMutableList()
                                            val tmp = mut[idx + 1]
                                            mut[idx + 1] = mut[idx]
                                            mut[idx] = tmp
                                            ordered = mut
                                        }
                                    },
                                    onDragStateChange = { d, y -> isDragging = d; dragOffsetY = y }
                                )
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { selectedIds = if (isChecked) selectedIds - item.id else selectedIds + item.id },
                                    modifier = Modifier.size(28.dp)
                                )
                                Text("#${idx + 1}", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.width(32.dp))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(item.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("${item.type.uppercase()} • ${item.year}", color = MovizColors.TextSecondary, fontSize = 10.sp)
                                        if (item.status != "published") {
                                            StatusBadge(text = item.status.replace("_", " ").uppercase(), color = MovizColors.Amber)
                                        }
                                        if (item.isUpcoming) {
                                            StatusBadge(text = "UPCOMING", color = MovizColors.Purple)
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = item.order.toString(),
                                    enabled = !isSearchActive,
                                    onValueChange = { raw ->
                                        val nextOrd = raw.filter { it.isDigit() || it == '-' }.toIntOrNull() ?: 0
                                        ordered = ordered.mapIndexed { i, old -> if (i == idx) old.copy(order = nextOrd) else old }
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.width(62.dp)
                                )
                                IconButton(
                                    onClick = {
                                        if (idx > 0) {
                                            val mut = ordered.toMutableList()
                                            val picked = mut.removeAt(idx)
                                            mut.add(0, picked)
                                            ordered = mut
                                        }
                                    },
                                    enabled = !isSearchActive && idx > 0,
                                    modifier = Modifier.size(26.dp)
                                ) { Icon(Icons.Default.VerticalAlignTop, contentDescription = "Move Top", tint = MovizColors.Sky, modifier = Modifier.size(15.dp)) }
                                IconButton(
                                    onClick = {
                                        if (idx > 0) {
                                            val mut = ordered.toMutableList()
                                            val tmp = mut[idx - 1]
                                            mut[idx - 1] = mut[idx]
                                            mut[idx] = tmp
                                            ordered = mut
                                        }
                                    },
                                    enabled = !isSearchActive && idx > 0,
                                    modifier = Modifier.size(26.dp)
                                ) { Icon(Icons.Default.ArrowUpward, contentDescription = "Up", modifier = Modifier.size(15.dp)) }
                                IconButton(
                                    onClick = {
                                        if (idx < ordered.lastIndex) {
                                            val mut = ordered.toMutableList()
                                            val tmp = mut[idx + 1]
                                            mut[idx + 1] = mut[idx]
                                            mut[idx] = tmp
                                            ordered = mut
                                        }
                                    },
                                    enabled = !isSearchActive && idx < ordered.lastIndex,
                                    modifier = Modifier.size(26.dp)
                                ) { Icon(Icons.Default.ArrowDownward, contentDescription = "Down", modifier = Modifier.size(15.dp)) }
                            }
                        }
                    }
                    if (visible.size > visibleLimit) {
                        item {
                            OutlinedButton(
                                onClick = { visibleLimit += 50 },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Load More (+50) • Showing $visibleLimit of ${visible.size}", fontSize = 11.sp, color = MovizColors.Sky)
                            }
                        }
                    }
                }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSaveOrders(ordered)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) { Text("Save Order", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QualityUpgradeAlertsDialog(
    candidates: List<UpgradeCandidate>,
    isScanning: Boolean,
    onDismiss: () -> Unit,
    onScan: (scanAllContent: Boolean) -> Unit,
    onToggleSelection: (String) -> Unit,
    onApplySelected: () -> Unit,
    onRescanItem: (ContentItem) -> Unit = {},
    onAddAsNew: (UpgradeCandidate) -> Unit = {},
    onAddAllAsNew: () -> Unit = {}
) {
    var scanAllMode by remember { mutableStateOf(false) }
    val selectedCnt = candidates.count { it.selected }

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.90f)
                .padding(12.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("HD Quality Upgrade Scanner", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("Scans CAM/SD/Empty or All Content via 5-Stage Waterfall", color = MovizColors.TextSecondary, fontSize = 11.sp)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !scanAllMode,
                        onClick = { scanAllMode = false },
                        label = { Text("Low Quality Prints", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = scanAllMode,
                        onClick = { scanAllMode = true },
                        label = { Text("All Content", fontSize = 11.sp) }
                    )
                }

                Button(
                    onClick = { onScan(scanAllMode) },
                    enabled = !isScanning,
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color(0xFF082F49)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isScanning) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF082F49))
                    else Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(if (isScanning) " Scanning Waterfall..." else if (scanAllMode) " Scan All Movies" else " Scan CAM / Missing Quality", fontWeight = FontWeight.Bold)
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(candidates, key = { it.content.id }) { cand ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.BgElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleSelection(cand.content.id) }
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Checkbox(
                                        checked = cand.selected,
                                        onCheckedChange = { onToggleSelection(cand.content.id) },
                                        colors = CheckboxDefaults.colors(checkedColor = MovizColors.Emerald)
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("${cand.content.title} (${cand.content.year})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text(
                                            "Was: ${cand.currentMaxQuality} (${cand.currentLinksCount} links) → Found: ${cand.newProvider} (${cand.newQualitySummary})",
                                            color = MovizColors.Emerald,
                                            fontSize = 11.sp
                                        )
                                    }
                                    IconButton(onClick = { onRescanItem(cand.content) }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Default.Refresh, contentDescription = "Re-Scan", tint = MovizColors.Sky, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { onAddAsNew(cand) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.height(26.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(13.dp), tint = MovizColors.Amber)
                                        Text(" Add as New Content", fontSize = 10.sp, color = MovizColors.Amber)
                                    }
                                }
                            }
                        }
                    }
                }

                FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = onDismiss) { Text("Close", color = MovizColors.TextSecondary) }
                    OutlinedButton(
                        onClick = onAddAllAsNew,
                        enabled = selectedCnt > 0
                    ) { Text("Add $selectedCnt as New", fontSize = 11.sp, color = MovizColors.Amber, fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = onApplySelected,
                        enabled = selectedCnt > 0,
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) { Text("Upgrade $selectedCnt", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
fun ManageTaxonomyDialog(
    genres: List<Genre>,
    languages: List<Language>,
    qualities: List<Quality>,
    onDismiss: () -> Unit,
    onSaveGenre: (String?, String) -> Unit,
    onDeleteGenre: (String) -> Unit,
    onSaveLanguage: (String?, String) -> Unit,
    onDeleteLanguage: (String) -> Unit,
    onSaveQuality: (String?, String, String?) -> Unit,
    onDeleteQuality: (String) -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    var newGenre by remember { mutableStateOf("") }
    var editingGenreId by remember { mutableStateOf<String?>(null) }
    var newLang by remember { mutableStateOf("") }
    var editingLangId by remember { mutableStateOf<String?>(null) }
    var newQual by remember { mutableStateOf("") }
    var newQualColor by remember { mutableStateOf("#10B981") }
    var editingQualId by remember { mutableStateOf<String?>(null) }

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Manage Taxonomy (Genres / Langs / Quality)", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                TabRow(selectedTabIndex = tab, containerColor = MovizColors.BgElevated, contentColor = MovizColors.Emerald) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Genres (${genres.size})", fontSize = 11.sp) })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Languages (${languages.size})", fontSize = 11.sp) })
                    Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Qualities (${qualities.size})", fontSize = 11.sp) })
                }

                when (tab) {
                    0 -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = newGenre, onValueChange = { newGenre = it }, label = { Text("Genre Name") }, singleLine = true, modifier = Modifier.weight(1f))
                            Button(onClick = {
                                if (newGenre.isNotBlank()) {
                                    onSaveGenre(editingGenreId, newGenre.trim())
                                    newGenre = ""
                                    editingGenreId = null
                                }
                            }) { Text(if (editingGenreId != null) "Update" else "Add", fontSize = 11.sp) }
                        }
                        LazyColumn(modifier = Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(genres, key = { it.id }) { g ->
                                Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(g.name, color = MovizColors.TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                        IconButton(onClick = { editingGenreId = g.id; newGenre = g.name }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MovizColors.Sky, modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(onClick = { onDeleteGenre(g.id) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = newLang, onValueChange = { newLang = it }, label = { Text("Language Name") }, singleLine = true, modifier = Modifier.weight(1f))
                            Button(onClick = {
                                if (newLang.isNotBlank()) {
                                    onSaveLanguage(editingLangId, newLang.trim())
                                    newLang = ""
                                    editingLangId = null
                                }
                            }) { Text(if (editingLangId != null) "Update" else "Add", fontSize = 11.sp) }
                        }
                        LazyColumn(modifier = Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(languages, key = { it.id }) { l ->
                                Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(l.name, color = MovizColors.TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                        IconButton(onClick = { editingLangId = l.id; newLang = l.name }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MovizColors.Sky, modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(onClick = { onDeleteLanguage(l.id) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        val presetColors = remember {
                            listOf("#10B981", "#3B82F6", "#06B6D4", "#8B5CF6", "#EC4899", "#F59E0B", "#F97316", "#EF4444", "#84CC16", "#64748B")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = newQual, onValueChange = { newQual = it }, label = { Text("Quality Name") }, singleLine = true, modifier = Modifier.weight(1.2f))
                            OutlinedTextField(value = newQualColor, onValueChange = { newQualColor = it }, label = { Text("Hex") }, singleLine = true, modifier = Modifier.weight(0.8f))
                            Button(onClick = {
                                if (newQual.isNotBlank()) {
                                    onSaveQuality(editingQualId, newQual.trim(), newQualColor.trim().ifBlank { "#10B981" })
                                    newQual = ""
                                    editingQualId = null
                                }
                            }) { Text(if (editingQualId != null) "Save" else "Add", fontSize = 11.sp) }
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            presetColors.forEach { hex ->
                                val isSel = newQualColor.equals(hex, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(parseHexColorOrDefault(hex, MovizColors.Emerald))
                                        .clickable { newQualColor = hex },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSel) {
                                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color.White))
                                    }
                                }
                            }
                            StatusBadge(
                                text = newQual.ifBlank { "Preview" },
                                color = parseHexColorOrDefault(newQualColor, MovizColors.Emerald)
                            )
                        }
                        LazyColumn(modifier = Modifier.height(270.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(qualities, key = { it.id }) { q ->
                                val qColor = parseHexColorOrDefault(q.color, MovizColors.Emerald)
                                Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(qColor))
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                StatusBadge(text = q.name, color = qColor)
                                                Text(q.color ?: "#10B981", color = MovizColors.TextMuted, fontSize = 10.sp)
                                            }
                                        }
                                        IconButton(onClick = { editingQualId = q.id; newQual = q.name; newQualColor = q.color ?: "#10B981" }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MovizColors.Sky, modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(onClick = { onDeleteQuality(q.id) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red, modifier = Modifier.size(16.dp))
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContentShareDialog(
    content: ContentItem,
    genres: List<Genre>,
    languages: List<Language>,
    qualities: List<Quality>,
    initialWhatsappMode: Boolean = true,
    onDismiss: () -> Unit,
    onPrepareShare: (ContentItem, Int?, (List<Pair<String, String>>) -> Unit) -> Unit,
    onPrepareShareMultiSeason: ((ContentItem, Set<Int>, Boolean, (String, Map<String, String>) -> Unit) -> Unit)? = null,
    onPrepareShareRich: ((ContentItem, Set<Int>, Boolean, Boolean, (SharePrepResult) -> Unit) -> Unit)? = null,
    onSaveEnrichedContent: ((ContentItem) -> Unit)? = null,
    headerText: String = "MovizNow",
    supportNumber: String = "+923359753034"
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeContent by remember(content.id) { mutableStateOf(content) }
    var selectedSeasons by remember(content.id) {
        mutableStateOf(
            if (content.type == "series") content.seasons.map { it.seasonNumber }.toSet() else emptySet()
        )
    }
    var whatsappMode by remember(content.id, initialWhatsappMode) { mutableStateOf(initialWhatsappMode) }
    var resolvedLinks by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var resolvedUrlMap by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var customResolvedText by remember(content.id) { mutableStateOf<String?>(null) }
    var editableText by remember(content.id) { mutableStateOf("") }
    var isResolving by remember { mutableStateOf(false) }
    var isSharingImage by remember { mutableStateOf(false) }
    var missingPromptReason by remember(content.id) { mutableStateOf<String?>(null) }
    var enrichedToSave by remember(content.id) { mutableStateOf<ContentItem?>(null) }
    var complianceMeets by remember(content.id) { mutableStateOf(true) }
    var complianceWarnings by remember(content.id) { mutableStateOf<List<String>>(emptyList()) }
    var pendingShareConfirm by remember(content.id) { mutableStateOf<(() -> Unit)?>(null) }

    val qualName = remember(activeContent.qualityId, qualities) {
        qualities.find { it.id == activeContent.qualityId }?.name
    }
    val langNames = remember(activeContent.languageIds, languages) {
        activeContent.languageIds.mapNotNull { id -> languages.find { it.id == id }?.name }
    }
    val genreNames = remember(activeContent.genreIds, genres) {
        activeContent.genreIds.mapNotNull { id -> genres.find { it.id == id }?.name }
    }

    val previewMessage by produceState(
        initialValue = customResolvedText.orEmpty(),
        activeContent,
        resolvedLinks,
        resolvedUrlMap,
        customResolvedText,
        selectedSeasons,
        whatsappMode,
        headerText,
        supportNumber,
        qualName,
        langNames,
        genreNames
    ) {
        value = customResolvedText ?: withContext(Dispatchers.Default) {
            val fallbackLinks = if (resolvedLinks.isNotEmpty()) resolvedLinks else {
                activeContent.movieLinks.filter { it.url.isNotBlank() }.map {
                    val label = listOfNotNull(it.name.ifBlank { null }, if (it.size.isNotBlank()) "${it.size} ${it.unit}" else null)
                        .joinToString(" ").ifBlank { "Download" }
                    label to (it.tinyUrl ?: it.url)
                }
            }
            ChunkCodec.formatShareMessage(
                item = activeContent,
                shortenedLinks = fallbackLinks,
                qualityName = qualName,
                languageNames = langNames,
                genreNames = genreNames,
                whatsappMode = whatsappMode,
                selectedSeasonNumbers = selectedSeasons,
                shortenedUrlMap = resolvedUrlMap,
                headerText = headerText,
                supportNumber = supportNumber
            )
        }
    }

    LaunchedEffect(previewMessage) {
        editableText = previewMessage
    }

    fun runResolve(allowAutoEnrich: Boolean) {
        isResolving = true
        missingPromptReason = null
        if (onPrepareShareRich != null) {
            onPrepareShareRich(activeContent, selectedSeasons, whatsappMode, allowAutoEnrich) { res ->
                isResolving = false
                if (res.missingFieldsPrompt) {
                    missingPromptReason = res.missingReason
                    if (res.updatedContent != activeContent) {
                        activeContent = res.updatedContent
                        enrichedToSave = res.updatedContent
                    }
                } else {
                    if (res.updatedContent != activeContent) {
                        activeContent = res.updatedContent
                        enrichedToSave = res.updatedContent
                    }
                    resolvedUrlMap = res.urlMap
                    customResolvedText = res.formattedText
                    editableText = res.formattedText
                    complianceMeets = res.meetsRequirements
                    complianceWarnings = res.warnings
                }
            }
        } else if (onPrepareShareMultiSeason != null) {
            onPrepareShareMultiSeason(activeContent, selectedSeasons, whatsappMode) { msg, urlMap ->
                customResolvedText = msg
                editableText = msg
                resolvedUrlMap = urlMap
                isResolving = false
            }
        } else {
            onPrepareShare(activeContent, selectedSeasons.firstOrNull()) { list ->
                resolvedLinks = list
                customResolvedText = null
                isResolving = false
            }
        }
    }

    LaunchedEffect(content.id, whatsappMode, selectedSeasons) {
        runResolve(allowAutoEnrich = true)
    }

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Share Content (${activeContent.title})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                if (activeContent.type == "series" && activeContent.seasons.isNotEmpty()) {
                    Text("Select Seasons to Include:", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        activeContent.seasons.sortedBy { it.seasonNumber }.forEach { s ->
                            val isChecked = selectedSeasons.contains(s.seasonNumber)
                            FilterChip(
                                selected = isChecked,
                                onClick = {
                                    selectedSeasons = if (isChecked) selectedSeasons - s.seasonNumber else selectedSeasons + s.seasonNumber
                                    customResolvedText = null
                                },
                                label = { Text("S${s.seasonNumber}", fontSize = 11.sp) }
                            )
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("WhatsApp (*bold*)", color = MovizColors.TextSecondary, fontSize = 12.sp)
                        Switch(checked = whatsappMode, onCheckedChange = {
                            whatsappMode = it
                            customResolvedText = null
                        })
                    }
                    OutlinedButton(
                        onClick = { runResolve(allowAutoEnrich = true) },
                        enabled = !isResolving
                    ) {
                        if (isResolving) CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Text(if (isResolving) " Resolving..." else "Resolve + TinyURL", fontSize = 11.sp, color = MovizColors.Emerald)
                    }
                }

                if (missingPromptReason != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MovizColors.Amber.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Missing Fields Detected", color = MovizColors.Amber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(missingPromptReason.orEmpty(), color = MovizColors.TextPrimary, fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { runResolve(allowAutoEnrich = false) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) { Text("Share Anyway", fontSize = 11.sp, color = MovizColors.Amber) }
                            }
                        }
                    }
                }

                if (enrichedToSave != null && onSaveEnrichedContent != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MovizColors.Emerald.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("TMDB enriched missing metadata", color = MovizColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                enrichedToSave?.let { onSaveEnrichedContent(it) }
                                enrichedToSave = null
                            }) { Text("Save to Catalog", fontSize = 11.sp, color = MovizColors.Emerald, fontWeight = FontWeight.Bold) }
                        }
                    }
                }

                if (!complianceMeets && complianceWarnings.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MovizColors.Amber.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Link Requirement Warning", color = MovizColors.Amber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            complianceWarnings.forEach { warn ->
                                Text("• $warn", color = MovizColors.TextPrimary, fontSize = 11.sp)
                            }
                            Text("Only Pixeldrain and FSL/FSLv2 links are included. You will be asked to confirm before sharing.", color = MovizColors.TextSecondary, fontSize = 10.sp)
                        }
                    }
                }

                OutlinedTextField(
                    value = editableText,
                    onValueChange = { editableText = it },
                    label = { Text("Share Message (Editable)") },
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = MovizColors.TextPrimary),
                    minLines = 7,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth()
                )

                fun runWithComplianceCheck(action: () -> Unit) {
                    if (editableText.isBlank()) {
                        Toast.makeText(
                            context,
                            complianceWarnings.firstOrNull() ?: "No compliant Pixeldrain/FSL links available to share.",
                            Toast.LENGTH_SHORT
                        ).show()
                        return
                    }
                    if (!complianceMeets && complianceWarnings.isNotEmpty()) {
                        pendingShareConfirm = action
                    } else {
                        action()
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            runWithComplianceCheck {
                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cb.setPrimaryClip(ClipData.newPlainText("MovizNow Share", editableText))
                                Toast.makeText(context, "Copied share message!", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text(" Copy", fontSize = 11.sp)
                    }
                    Button(
                        onClick = {
                            runWithComplianceCheck {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, editableText)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share ${activeContent.title}"))
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color(0xFF082F49))
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text(" Text", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            runWithComplianceCheck {
                                val resolvedSharePoster = com.moviznow.admin.data.util.PosterUrlUtils.resolvePosterUrl(
                                    activeContent.posterUrl,
                                    activeContent.id,
                                    activeContent.updatedAt
                                )
                                if (resolvedSharePoster.isBlank()) {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, editableText)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share ${activeContent.title}"))
                                    return@runWithComplianceCheck
                                }
                                isSharingImage = true
                                scope.launch {
                                    val uri = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val dir = File(context.cacheDir, "shared_images").apply { mkdirs() }
                                            val outFile = File(dir, "poster_${System.currentTimeMillis()}.jpg")
                                            val conn = (URL(resolvedSharePoster).openConnection() as HttpURLConnection).apply {
                                                connectTimeout = 10000
                                                readTimeout = 10000
                                                doInput = true
                                                connect()
                                            }
                                            conn.inputStream.use { inp ->
                                                FileOutputStream(outFile).use { out -> inp.copyTo(out) }
                                            }
                                            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                                        }.getOrNull()
                                    }
                                    isSharingImage = false
                                    if (uri != null) {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "image/*"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            putExtra(Intent.EXTRA_TEXT, editableText)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Share Poster + Details"))
                                    } else {
                                        Toast.makeText(context, "Poster download failed, sharing text", Toast.LENGTH_SHORT).show()
                                        val fallback = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, editableText)
                                        }
                                        context.startActivity(Intent.createChooser(fallback, "Share ${activeContent.title}"))
                                    }
                                }
                            }
                        },
                        enabled = !isSharingImage,
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Purple)
                    ) {
                        if (isSharingImage) CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Color.White)
                        else Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text(" Poster + Text", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            runWithComplianceCheck {
                                runCatching {
                                    val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=${Uri.encode(editableText)}"))
                                    context.startActivity(waIntent)
                                }.onFailure {
                                    val fallback = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, editableText)
                                    }
                                    context.startActivity(Intent.createChooser(fallback, "Share via WhatsApp"))
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) {
                        Text("WhatsApp", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                pendingShareConfirm?.let { confirmAction ->
                    AlertDialog(
                        onDismissRequest = { pendingShareConfirm = null },
                        title = { Text("Confirm Share Requirements") },
                        text = {
                            Text(
                                complianceWarnings.joinToString("\n• ", prefix = "• ") +
                                    "\n\nOnly compliant Pixeldrain and FSL/FSLv2 links are included. Share anyway?"
                            )
                        },
                        confirmButton = {
                            Button(onClick = {
                                pendingShareConfirm = null
                                confirmAction()
                            }) {
                                Text("Confirm & Share")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { pendingShareConfirm = null }) {
                                Text("Cancel")
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun MergeDuplicatesDialog(
    contentList: List<ContentItem>,
    onDismiss: () -> Unit,
    onMerge: (Set<String>, String?, Int?) -> Unit
) {
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var search by remember { mutableStateOf("") }
    var overrideTitle by remember { mutableStateOf("") }
    var overrideYear by remember { mutableStateOf("") }

    val duplicateGroups by produceState(initialValue = emptySet<String>(), contentList) {
        value = withContext(Dispatchers.Default) {
            contentList.groupBy { ChunkCodec.getDuplicateKey(it) }
                .values.filter { it.size > 1 }
                .flatten()
                .map { it.id }
                .toSet()
        }
    }

    val visible by produceState(initialValue = emptyList<ContentItem>(), contentList, search, duplicateGroups) {
        value = withContext(Dispatchers.Default) {
            val q = search.trim().lowercase()
            contentList.filter { q.isEmpty() || it.title.lowercase().contains(q) }
                .sortedByDescending { duplicateGroups.contains(it.id) }
        }
    }

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.MergeType, contentDescription = null, tint = MovizColors.Purple)
                        Column {
                            Text("Merge Duplicate Content", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("${duplicateGroups.size} auto-detected duplicate item(s)", color = MovizColors.Amber, fontSize = 11.sp)
                        }
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search titles to merge...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = overrideTitle,
                        onValueChange = { overrideTitle = it },
                        label = { Text("Final Title (Optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = overrideYear,
                        onValueChange = { overrideYear = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Year (Opt)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }

                LazyColumn(modifier = Modifier.height(270.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(visible.take(80), key = { it.id }) { item ->
                        val isDup = duplicateGroups.contains(item.id)
                        val isChecked = selectedIds.contains(item.id)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.BgElevated,
                            border = BorderStroke(1.dp, if (isChecked) MovizColors.Purple else if (isDup) MovizColors.Amber.copy(alpha = 0.4f) else MovizColors.Border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedIds = if (isChecked) selectedIds - item.id else selectedIds + item.id }
                        ) {
                            Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Checkbox(checked = isChecked, onCheckedChange = { selectedIds = if (isChecked) selectedIds - item.id else selectedIds + item.id })
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${item.title} (${item.year})", color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                    Text(
                                        "${item.type.uppercase()} • ${if (item.type == "movie") "${item.movieLinks.size} links" else "${item.seasons.size} seasons"} • ${item.status}",
                                        color = MovizColors.TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                if (isDup) StatusBadge(text = "DUP MATCH", color = MovizColors.Amber)
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onMerge(selectedIds, overrideTitle.trim().ifBlank { null }, overrideYear.toIntOrNull())
                            onDismiss()
                        },
                        enabled = selectedIds.size >= 2,
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Purple)
                    ) { Text("Merge ${selectedIds.size} Selected", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
fun TelegramDownloadModal(
    initialTitle: String = "",
    result: TelegramDownloadResult?,
    isResolving: Boolean,
    onResolve: (String) -> Unit,
    onClearResult: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var urlInput by remember { mutableStateOf("") }

    SelectableDialog(onDismissRequest = {
        onClearResult()
        onDismiss()
    }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Telegram Direct Download", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        if (initialTitle.isNotBlank()) {
                            Text("Target: $initialTitle", color = MovizColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    IconButton(onClick = {
                        onClearResult()
                        onDismiss()
                    }) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("Paste Telegram Link (https://t.me/...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = { onResolve(urlInput.trim()) },
                    enabled = !isResolving && urlInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color(0xFF082F49)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isResolving) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF082F49))
                    else Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(if (isResolving) " Resolving Telegram Link..." else " Resolve Direct Link", fontWeight = FontWeight.Bold)
                }

                if (result != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MovizColors.BgElevated,
                        border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(result.title.ifBlank { result.fileName.ifBlank { "Resolved Telegram File" } }, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            if (result.fileName.isNotBlank()) {
                                Text("File: ${result.fileName}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                            }
                            if (result.size.isNotBlank()) {
                                Text("Size: ${result.size}", color = MovizColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            if (result.directUrl.isNotBlank()) {
                                Text(result.directUrl, color = MovizColors.Sky, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = {
                                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cb.setPrimaryClip(ClipData.newPlainText("Telegram Direct URL", result.directUrl))
                                            Toast.makeText(context, "Copied URL", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Text(" Copy", fontSize = 11.sp)
                                    }
                                    Button(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(result.directUrl)))
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Text(" Open / DL", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else if (result.rawJson.isNotBlank()) {
                                Text(result.rawJson.take(350), color = MovizColors.TextMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GitHubExportDialog(
    contentList: List<ContentItem>,
    appSettings: AppSettings,
    genres: List<Genre> = emptyList(),
    languages: List<Language> = emptyList(),
    qualities: List<Quality> = emptyList(),
    collections: List<AppCollection> = emptyList(),
    onDismiss: () -> Unit,
    onTriggerWorkflow: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isExporting by remember { mutableStateOf(false) }
    val catalogCounts = remember(contentList) {
        var movies = 0
        var series = 0
        contentList.forEach { if (it.type == "movie") movies++ else if (it.type == "series") series++ }
        movies to series
    }

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Catalog Export & GitHub Backup", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                Text("Catalog Size: ${contentList.size} items (${catalogCounts.first} movies, ${catalogCounts.second} series)", color = MovizColors.TextSecondary, fontSize = 12.sp)
                Text("Taxonomy: ${genres.size} genres • ${languages.size} langs • ${qualities.size} qualities • ${collections.size} collections", color = MovizColors.TextMuted, fontSize = 11.sp)
                Text("Configured GitHub Repo: ${appSettings.githubRepo.ifBlank { "Not configured in Settings" }}", color = MovizColors.Sky, fontSize = 12.sp)

                Button(
                    onClick = {
                        if (isExporting) return@Button
                        isExporting = true
                        scope.launch {
                            val (fileUri, jsonStr) = withContext(Dispatchers.IO) {
                                val rootJson = JSONObject().apply {
                                    put("exportedAt", System.currentTimeMillis())
                                    put("totalItems", contentList.size)
                                    put("genres", JSONArray().apply {
                                        genres.forEach { g -> put(JSONObject().apply { put("id", g.id); put("name", g.name) }) }
                                    })
                                    put("languages", JSONArray().apply {
                                        languages.forEach { l -> put(JSONObject().apply { put("id", l.id); put("name", l.name) }) }
                                    })
                                    put("qualities", JSONArray().apply {
                                        qualities.forEach { q -> put(JSONObject().apply { put("id", q.id); put("name", q.name); put("color", q.color ?: "") }) }
                                    })
                                    put("collections", JSONArray().apply {
                                        collections.forEach { col ->
                                            put(JSONObject().apply {
                                                put("id", col.id)
                                                put("title", col.title)
                                                put("order", col.order)
                                                put("contentIds", JSONArray(col.contentIds))
                                            })
                                        }
                                    })
                                    put("contents", JSONArray().apply {
                                        contentList.forEach { c ->
                                            put(JSONObject().apply {
                                                put("id", c.id)
                                                put("type", c.type)
                                                put("title", c.title)
                                                put("secondTitle", c.secondTitle ?: "")
                                                put("year", c.year)
                                                put("status", c.status)
                                                put("isUpcoming", c.isUpcoming)
                                                put("imdbLink", c.imdbLink ?: "")
                                                put("imdbRating", c.imdbRating ?: "")
                                                put("posterUrl", c.posterUrl)
                                                put("trailerUrl", c.trailerUrl)
                                                put("qualityId", c.qualityId ?: "")
                                                put("genreIds", JSONArray(c.genreIds))
                                                put("languageIds", JSONArray(c.languageIds))
                                                put("order", c.order)
                                                put("movieLinksCount", c.movieLinks.size)
                                                put("seasonsCount", c.seasons.size)
                                            })
                                        }
                                    })
                                }
                                val encoded = rootJson.toString(2)
                                val uri = runCatching {
                                    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                                    val file = File(dir, "moviznow_catalog_${System.currentTimeMillis()}.json")
                                    file.writeText(encoded)
                                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                }.getOrNull()
                                uri to encoded
                            }
                            isExporting = false
                            val sendIntent = if (fileUri != null) {
                                Intent(Intent.ACTION_SEND).apply {
                                    type = "application/json"
                                    putExtra(Intent.EXTRA_SUBJECT, "MovizNow Catalog Export (${contentList.size} items)")
                                    putExtra(Intent.EXTRA_STREAM, fileUri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                            } else {
                                Intent(Intent.ACTION_SEND).apply {
                                    type = "application/json"
                                    putExtra(Intent.EXTRA_SUBJECT, "MovizNow Catalog Export (${contentList.size} items)")
                                    putExtra(Intent.EXTRA_TEXT, jsonStr)
                                }
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Export Catalog JSON"))
                        }
                    },
                    enabled = !isExporting,
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color(0xFF082F49)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF082F49))
                    } else {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Text(if (isExporting) " Preparing JSON Export..." else " Share / Save Full Catalog JSON", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        onTriggerWorkflow()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(" Dispatch GitHub Daily Export Workflow", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PendingChangesReviewDialog(
    items: List<PendingChangeItem>,
    isSyncingUsers: Boolean,
    isSyncingContent: Boolean,
    isSyncingLocalGitHub: Boolean = false,
    isSyncingLocalR2: Boolean = false,
    onDismiss: () -> Unit,
    onDiscardSingle: (category: String, id: String) -> Unit,
    onDiscardAllContent: () -> Unit,
    onDiscardAllUsers: () -> Unit,
    onSyncContent: () -> Unit,
    onSyncUsers: () -> Unit,
    onSyncAll: () -> Unit,
    onOpenContentSyncTargets: (() -> Unit)? = null
) {
    val userItems = remember(items) { items.filter { it.category == "user" } }
    val contentItems = remember(items) { items.filter { it.category != "user" } }
    val isAnyContentSyncing = isSyncingContent || isSyncingLocalGitHub || isSyncingLocalR2
    val isBusy = isSyncingUsers || isAnyContentSyncing

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Pending Local Changes (${items.size})",
                            color = MovizColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            "Users: ${userItems.size} • Content/Taxonomy: ${contentItems.size}",
                            color = MovizColors.Amber,
                            fontSize = 11.sp
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                if (items.isEmpty()) {
                    Text(
                        "All local changes are synced cleanly to Firestore.",
                        color = MovizColors.Emerald,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 18.dp)
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusBadge(text = "${userItems.size} USER", color = MovizColors.Sky)
                        StatusBadge(text = "${contentItems.count { it.category == "content" }} CONTENT", color = MovizColors.Emerald)
                        StatusBadge(text = "${contentItems.count { it.category != "content" }} TAXONOMY", color = MovizColors.Purple)
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(items, key = { "${it.category}_${it.id}" }) { change ->
                            val catColor = when (change.category) {
                                "user" -> MovizColors.Sky
                                "content" -> MovizColors.Emerald
                                "collection" -> MovizColors.Pink
                                "quality" -> MovizColors.Purple
                                else -> MovizColors.Amber
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MovizColors.BgElevated,
                                border = BorderStroke(1.dp, MovizColors.Border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            StatusBadge(text = change.category.uppercase(), color = catColor)
                                            StatusBadge(text = change.action, color = if (change.action.contains("Delete", true)) MovizColors.Red else MovizColors.Amber)
                                        }
                                        Text(
                                            text = change.title.ifBlank { change.id },
                                            color = MovizColors.TextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (change.detail.isNotBlank()) {
                                            Text(
                                                text = change.detail,
                                                color = MovizColors.TextMuted,
                                                fontSize = 10.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onDiscardSingle(change.category, change.id) },
                                        enabled = !isBusy,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Discard change", tint = MovizColors.Red, modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MovizColors.Border)

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (userItems.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onDiscardAllUsers,
                            enabled = !isBusy,
                            border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f))
                        ) { Text("Discard Users", color = MovizColors.Red, fontSize = 11.sp) }
                        OutlinedButton(
                            onClick = onSyncUsers,
                            enabled = !isBusy
                        ) { Text(if (isSyncingUsers) "Syncing..." else "Sync Users (${userItems.size})", color = MovizColors.Sky, fontSize = 11.sp) }
                    }
                    if (contentItems.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onDiscardAllContent,
                            enabled = !isBusy,
                            border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f))
                        ) { Text("Discard Content", color = MovizColors.Red, fontSize = 11.sp) }
                        OutlinedButton(
                            onClick = onSyncContent,
                            enabled = !isBusy
                        ) { Text(if (isSyncingContent) "Syncing..." else "Sync Content (${contentItems.size})", color = MovizColors.Emerald, fontSize = 11.sp) }
                        if (onOpenContentSyncTargets != null) {
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onOpenContentSyncTargets()
                                },
                                enabled = !isBusy,
                                border = BorderStroke(1.dp, MovizColors.Sky.copy(alpha = 0.5f))
                            ) {
                                Text("GitHub / R2 / All", color = MovizColors.Sky, fontSize = 11.sp)
                            }
                        }
                    }
                    if (items.isNotEmpty()) {
                        Button(
                            onClick = {
                                onSyncAll()
                                onDismiss()
                            },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(15.dp))
                            Text(" Sync All (${items.size})", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ContentSyncTargetsDialog(
    contentCount: Int,
    movieCount: Int,
    seriesCount: Int,
    genresCount: Int,
    languagesCount: Int,
    qualitiesCount: Int,
    collectionsCount: Int,
    pendingContentCount: Int,
    defaultGitHubRepo: String,
    defaultGitHubPat: String,
    canSyncAppSettings: Boolean,
    includeAppSettings: Boolean,
    targetSyncStates: Map<SyncTargetType, TargetCatalogSyncState>,
    localPlayStoreState: PlayStoreVersionState? = null,
    onToggleIncludeAppSettings: (Boolean) -> Unit,
    onUpdatePlayStoreField: (
        playVersion: String?,
        playBuildRaw: String?,
        playWhatsNew: String?,
        markWhatsNewEdited: Boolean,
        resetWhatsNew: Boolean,
        seedTarget: SyncTargetType?
    ) -> Unit = { _, _, _, _, _, _ -> },
    onSyncPlayStore: (
        target: SyncTargetType,
        isPush: Boolean,
        repoOverride: String?,
        patOverride: String?
    ) -> Unit = { _, _, _, _ -> },
    onInspectTarget: (target: SyncTargetType, repoOverride: String?, patOverride: String?) -> Unit,
    onRunTargetAction: (
        target: SyncTargetType,
        mode: CatalogSyncMode,
        repoOverride: String?,
        patOverride: String?
    ) -> Unit,
    onClearTargetBanners: (SyncTargetType) -> Unit,
    onDismiss: () -> Unit
) {
    var activeTarget by remember { mutableStateOf(SyncTargetType.R2) }
    var sessionInspectedTargets by remember { mutableStateOf(emptySet<SyncTargetType>()) }
    var showGitHubOverrides by remember { mutableStateOf(false) }
    var repoInput by remember(defaultGitHubRepo) { mutableStateOf(defaultGitHubRepo) }
    var patInput by remember(defaultGitHubPat) { mutableStateOf(defaultGitHubPat) }

    val activeState = targetSyncStates[activeTarget] ?: TargetCatalogSyncState()
    val anyTargetBusy = targetSyncStates.values.any { it.isBusy }
    val busy = activeState.isBusy

    val repoArg = if (activeTarget == SyncTargetType.GITHUB) repoInput.trim() else null
    val patArg = if (activeTarget == SyncTargetType.GITHUB) patInput.trim() else null

    LaunchedEffect(activeTarget) {
        if (!sessionInspectedTargets.contains(activeTarget)) {
            sessionInspectedTargets = sessionInspectedTargets + activeTarget
            if (!(targetSyncStates[activeTarget]?.isBusy == true)) {
                onInspectTarget(activeTarget, repoArg, patArg)
            }
        }
    }

    val visibleDiffItems = remember(activeState.diffItems, activeTarget, canSyncAppSettings, includeAppSettings) {
        if (activeTarget == SyncTargetType.FIRESTORE && !(canSyncAppSettings && includeAppSettings)) {
            activeState.diffItems.filter { it.category != LocalSyncCategory.SETTINGS }
        } else {
            activeState.diffItems
        }
    }
    val playStoreDiffItem = remember(visibleDiffItems, activeTarget) {
        if (activeTarget == SyncTargetType.FIRESTORE) null
        else visibleDiffItems.firstOrNull { it.category == LocalSyncCategory.PLAYSTORE }
    }
    val regularDiffItems = remember(visibleDiffItems, playStoreDiffItem) {
        if (playStoreDiffItem != null) {
            visibleDiffItems.filter { it.category != LocalSyncCategory.PLAYSTORE }
        } else {
            visibleDiffItems
        }
    }
    val remotePlayStoreState = remember(activeTarget, activeState.remoteVersionJson) {
        if (activeTarget == SyncTargetType.FIRESTORE) null
        else CatalogSyncEngine.extractPlayStoreFromVersionJson(activeState.remoteVersionJson)
    }

    val syncPlan = remember(visibleDiffItems) { CatalogSyncEngine.getBidirectionalSyncPlan(visibleDiffItems) }
    val pullCount = syncPlan.itemsToPull.size
    val pushCount = syncPlan.itemsToPush.size + syncPlan.itemsToRemove.size
    val inSyncCount = remember(visibleDiffItems) { visibleDiffItems.count { it.status == SyncDiffStatus.IN_SYNC } }
    val forcePullCount = remember(visibleDiffItems) { CatalogSyncEngine.getPullableDiffItems(visibleDiffItems, forceAll = true).size }
    val forcePushSplit = remember(visibleDiffItems) { CatalogSyncEngine.getPushableDiffItems(visibleDiffItems, forceAll = true) }
    val forcePushCount = forcePushSplit.itemsToSync.size + forcePushSplit.itemsToRemove.size

    val accentColor = when (activeTarget) {
        SyncTargetType.GITHUB -> MovizColors.Sky
        SyncTargetType.R2 -> MovizColors.Purple
        SyncTargetType.FIRESTORE -> MovizColors.Emerald
    }
    val movieChunks = if (movieCount <= 0) 0 else ((movieCount + ChunkCodec.CONTENT_CHUNK_MOVIE_SIZE - 1) / ChunkCodec.CONTENT_CHUNK_MOVIE_SIZE)
    val seriesChunks = if (seriesCount <= 0) 0 else ((seriesCount + ChunkCodec.CONTENT_CHUNK_SERIES_SIZE - 1) / ChunkCodec.CONTENT_CHUNK_SERIES_SIZE)

    val remoteLastSyncText = remember(activeTarget, activeState.remoteVersionJson, activeState.remoteFirestoreVersions, visibleDiffItems) {
        val explicit = when (activeTarget) {
            SyncTargetType.GITHUB, SyncTargetType.R2 -> {
                activeState.remoteVersionJson.optString("updatedAt")
                    .takeIf { it.isNotBlank() && it != "null" }
                    ?: activeState.remoteVersionJson.optString("lastGlobalUpdate")
                        .takeIf { it.isNotBlank() && it != "null" }
            }
            SyncTargetType.FIRESTORE -> {
                activeState.remoteFirestoreVersions["lastGlobalUpdate"]?.toString()
                    ?.takeIf { it.isNotBlank() && it != "null" }
            }
        }
        explicit ?: visibleDiffItems
            .mapNotNull { it.remoteVersion.takeIf { v -> v.isNotBlank() } }
            .maxByOrNull { ChunkCodec.parseVersionTime(it) }
    }

    SelectableDialog(
        onDismissRequest = { if (!anyTargetBusy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(12.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Local Cache ↔ ${activeTarget.displayName}",
                            color = MovizColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            "Compare local chunks vs remote • Pull, Push, Force Pull, Force Push & Sync",
                            color = MovizColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    IconButton(onClick = onDismiss, enabled = !anyTargetBusy) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                // Unified Scrollable Body (Play Store card moves naturally with chunk rows)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "sync_controls_top") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Target Tabs (GitHub / Cloudflare R2 / Firestore)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SyncTargetType.entries.forEach { target ->
                        val selected = target == activeTarget
                        val tState = targetSyncStates[target]
                        val tAccent = when (target) {
                            SyncTargetType.GITHUB -> MovizColors.Sky
                            SyncTargetType.R2 -> MovizColors.Purple
                            SyncTargetType.FIRESTORE -> MovizColors.Emerald
                        }
                        val tDiffs = if (tState?.hasInspected == true) {
                            val list = if (target == SyncTargetType.FIRESTORE && !(canSyncAppSettings && includeAppSettings)) {
                                tState.diffItems.filter { it.category != LocalSyncCategory.SETTINGS }
                            } else tState.diffItems
                            CatalogSyncEngine.getBidirectionalSyncPlan(list).totalChanges
                        } else null

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) tAccent.copy(alpha = 0.16f) else MovizColors.BgElevated,
                            border = BorderStroke(1.dp, if (selected) tAccent else MovizColors.Border),
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = !busy) { activeTarget = target }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        target.shortName,
                                        color = if (selected) tAccent else MovizColors.TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                    if (tState?.isBusy == true) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(11.dp),
                                            strokeWidth = 1.8.dp,
                                            color = tAccent
                                        )
                                    } else if (tDiffs != null && tDiffs > 0) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MovizColors.Amber.copy(alpha = 0.22f)
                                        ) {
                                            Text(
                                                tDiffs.toString(),
                                                color = MovizColors.Amber,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    } else if (tState?.hasInspected == true && tState.diffItems.isNotEmpty()) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = "In sync",
                                            tint = MovizColors.Emerald,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                                Text(
                                    when (target) {
                                        SyncTargetType.GITHUB -> "data/*.json"
                                        SyncTargetType.R2 -> "Worker R2"
                                        SyncTargetType.FIRESTORE -> "Cloud DB"
                                    },
                                    color = MovizColors.TextMuted,
                                    fontSize = 9.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Local Cache Overview
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MovizColors.BgElevated,
                    border = BorderStroke(1.dp, MovizColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Local: $contentCount items ($movieCount movies • $seriesCount series) • $collectionsCount collections",
                            color = MovizColors.TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        )
                        Text(
                            "$movieChunks movie chunk(s) • $seriesChunks series chunk(s) • $genresCount genres • $languagesCount langs • $qualitiesCount qualities",
                            color = MovizColors.TextMuted,
                            fontSize = 10.sp
                        )
                    }
                }

                // Target-specific options
                if (activeTarget == SyncTargetType.GITHUB) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MovizColors.BgElevated,
                        border = BorderStroke(1.dp, MovizColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("GitHub Target", color = MovizColors.TextSecondary, fontSize = 10.sp)
                                    Text(
                                        repoInput.trim().ifBlank { activeState.targetLabel.ifBlank { "Server default (moviznow/MovizNow)" } },
                                        color = MovizColors.Sky,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(
                                    onClick = { showGitHubOverrides = !showGitHubOverrides },
                                    enabled = !busy,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(if (showGitHubOverrides) "Hide" else "Edit Repo/PAT", fontSize = 11.sp, color = MovizColors.Sky)
                                }
                            }
                            if (showGitHubOverrides) {
                                OutlinedTextField(
                                    value = repoInput,
                                    onValueChange = { repoInput = it },
                                    label = { Text("Repo (owner/repo, optional)") },
                                    singleLine = true,
                                    enabled = !busy,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = patInput,
                                    onValueChange = { patInput = it },
                                    label = { Text("GitHub PAT (blank for server default)") },
                                    singleLine = true,
                                    enabled = !busy,
                                    visualTransformation = PasswordVisualTransformation(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                } else if (activeTarget == SyncTargetType.FIRESTORE) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (canSyncAppSettings) MovizColors.Emerald.copy(alpha = 0.08f) else MovizColors.BgElevated,
                        border = BorderStroke(
                            1.dp,
                            if (canSyncAppSettings) MovizColors.Emerald.copy(alpha = 0.35f) else MovizColors.Border
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !busy && canSyncAppSettings) {
                                onToggleIncludeAppSettings(!includeAppSettings)
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Checkbox(
                                checked = canSyncAppSettings && includeAppSettings,
                                onCheckedChange = { if (!busy && canSyncAppSettings) onToggleIncludeAppSettings(it) },
                                enabled = !busy && canSyncAppSettings,
                                colors = CheckboxDefaults.colors(checkedColor = MovizColors.Emerald)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.Settings, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(13.dp))
                                    Text(
                                        "Include App Settings (Public + Admin Config)",
                                        color = MovizColors.TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp
                                    )
                                }
                                Text(
                                    if (canSyncAppSettings) {
                                        "Syncs settings/app_settings & settings/admin_settings" +
                                            if (pendingContentCount > 0) " • $pendingContentCount local change(s) queued" else ""
                                    } else {
                                        "Requires Admin or Owner role"
                                    },
                                    color = MovizColors.TextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }

                // Compare Status Summary & Re-Check Bar
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MovizColors.BgElevated,
                    border = BorderStroke(1.dp, MovizColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            when {
                                activeState.isInspecting -> {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = accentColor)
                                    Text(
                                        "Comparing local cache vs ${activeTarget.shortName}...",
                                        color = MovizColors.TextSecondary,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 11.sp
                                    )
                                }
                                syncPlan.totalChanges > 0 -> {
                                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(15.dp))
                                    Text(
                                        "${syncPlan.totalChanges} change(s) ($pullCount pull, $pushCount push • $inSyncCount in sync)",
                                        color = MovizColors.TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp
                                    )
                                }
                                visibleDiffItems.isNotEmpty() -> {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(15.dp))
                                    Text(
                                        "All $inSyncCount local item(s) match ${activeTarget.shortName}",
                                        color = MovizColors.Emerald,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp
                                    )
                                }
                                else -> {
                                    Text(
                                        if (activeState.hasInspected) "No chunks found locally or on ${activeTarget.shortName}" else "Not compared yet",
                                        color = MovizColors.TextMuted,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { onInspectTarget(activeTarget, repoArg, patArg) },
                            enabled = !busy,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp), tint = accentColor)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Compare", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MovizColors.TextPrimary)
                        }
                    }
                }

                // Error Banner
                activeState.inspectError?.takeIf { it.isNotBlank() }?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MovizColors.Red.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(15.dp))
                            Text(err, color = MovizColors.Red, fontSize = 11.sp, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onClearTargetBanners(activeTarget) }, modifier = Modifier.size(22.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = MovizColors.Red, modifier = Modifier.size(13.dp))
                            }
                        }
                    }
                }

                // Pull Banner
                activeState.lastPullSummary?.takeIf { it.isNotBlank() }?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MovizColors.Indigo.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, MovizColors.Indigo.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = MovizColors.Indigo, modifier = Modifier.size(15.dp))
                            Text(msg, color = MovizColors.TextPrimary, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        }
                    }
                }

                // Push / Sync Banner
                activeState.lastSyncSummary?.takeIf { it.isNotBlank() }?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accentColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, tint = accentColor, modifier = Modifier.size(15.dp))
                            Text(msg, color = MovizColors.TextPrimary, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        }
                    }
                }
                        }
                    }

                    // Play Store Version Card (scrolls naturally with all other rows)
                    if (playStoreDiffItem != null) {
                        item(key = "playstore_sync_card") {
                            PlayStoreSyncCard(
                                targetShortName = activeTarget.shortName,
                                targetAccent = accentColor,
                                diffItem = playStoreDiffItem,
                                localPlayStore = localPlayStoreState,
                                remotePlayStore = remotePlayStoreState,
                                busy = busy,
                                onChangeField = { playVer, playBuildRaw, playWhatsNew, markEdited, resetWhatsNew ->
                                    onUpdatePlayStoreField(playVer, playBuildRaw, playWhatsNew, markEdited, resetWhatsNew, activeTarget)
                                },
                                onQuickPush = { onSyncPlayStore(activeTarget, true, repoArg, patArg) },
                                onQuickPull = { onSyncPlayStore(activeTarget, false, repoArg, patArg) }
                            )
                        }
                    }

                    // Per-Chunk Comparison List (same unified scroll container)
                    if (regularDiffItems.isNotEmpty()) {
                        items(regularDiffItems, key = { "diff_${it.key}" }) { item ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MovizColors.BgElevated,
                                border = BorderStroke(1.dp, MovizColors.Border.copy(alpha = 0.75f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                DiffComparisonRow(
                                    item = item,
                                    targetShortName = activeTarget.shortName,
                                    targetAccent = accentColor
                                )
                            }
                        }
                    }

                    // Explanation + Remote Timestamp
                    item(key = "sync_explanation_footer") {
                        Text(
                            buildString {
                                append("Sync keeps the newer version per chunk (pulls newer ")
                                append(activeTarget.shortName)
                                append(" chunks, pushes newer local chunks). Use Pull / Push for incremental one-way sync, or Force Pull / Force Push to overwrite.")
                                if (!remoteLastSyncText.isNullOrBlank()) {
                                    append(" Last ")
                                    append(activeTarget.shortName)
                                    append(" update: ")
                                    append(ChunkCodec.formatLocalDateTime(remoteLastSyncText))
                                    append(".")
                                }
                            },
                            color = MovizColors.TextMuted,
                            fontSize = 10.sp
                        )
                    }
                }

                HorizontalDivider(color = MovizColors.Border)

                // Directional Actions: Pull / Push / Force Pull / Force Push
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onRunTargetAction(activeTarget, CatalogSyncMode.PULL_ONLY, repoArg, patArg) },
                        enabled = !busy && pullCount > 0,
                        border = BorderStroke(1.dp, if (pullCount > 0 && !busy) MovizColors.Indigo.copy(alpha = 0.6f) else MovizColors.Border),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Indigo)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            "Pull ($pullCount)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MovizColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { onRunTargetAction(activeTarget, CatalogSyncMode.PUSH_ONLY, repoArg, patArg) },
                        enabled = !busy && pushCount > 0,
                        border = BorderStroke(1.dp, if (pushCount > 0 && !busy) MovizColors.Sky.copy(alpha = 0.6f) else MovizColors.Border),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Sky)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            "Push ($pushCount)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MovizColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onRunTargetAction(activeTarget, CatalogSyncMode.FORCE_PULL, repoArg, patArg) },
                        enabled = !busy && forcePullCount > 0,
                        border = BorderStroke(1.dp, if (forcePullCount > 0 && !busy) MovizColors.Indigo.copy(alpha = 0.6f) else MovizColors.Border),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (activeState.isPulling) {
                            CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp, color = MovizColors.Indigo)
                        } else {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Indigo)
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            if (activeState.isPulling) "Pulling..." else "Force Pull ($forcePullCount)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MovizColors.Indigo,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { onRunTargetAction(activeTarget, CatalogSyncMode.FORCE_PUSH, repoArg, patArg) },
                        enabled = !busy && forcePushCount > 0,
                        border = BorderStroke(1.dp, if (forcePushCount > 0 && !busy) MovizColors.Amber.copy(alpha = 0.65f) else MovizColors.Border),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Amber)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            "Force Push ($forcePushCount)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MovizColors.Amber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Primary Bidirectional Sync Button (Newer Wins)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !anyTargetBusy,
                        modifier = Modifier.weight(0.38f)
                    ) {
                        Text("Close", fontSize = 12.sp)
                    }
                    Button(
                        onClick = { onRunTargetAction(activeTarget, CatalogSyncMode.SMART_SYNC, repoArg, patArg) },
                        enabled = !busy && syncPlan.totalChanges > 0,
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF022C22)),
                        modifier = Modifier.weight(0.62f)
                    ) {
                        if (activeState.isPulling || activeState.isPushing) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = Color(0xFF022C22))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (activeState.isPulling) "Pulling..." else "Syncing...",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        } else {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Sync (${syncPlan.totalChanges})",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatCompactSyncTimestamp(raw: String): String {
    val clean = raw.trim()
    if (clean.isBlank()) return "—"
    if (clean == "Local cache ready") return clean
    return clean.replace('T', ' ')
}

@Composable
private fun DiffComparisonRow(
    item: LocalRemoteDiffItem,
    targetShortName: String,
    targetAccent: Color
) {
    val localTsNewer = item.localVersion.isNotBlank() &&
        item.remoteVersion.isNotBlank() &&
        CatalogSyncEngine.isPureTimestampOutdated(item.localVersion, item.remoteVersion)
    val remoteTsNewer = item.localVersion.isNotBlank() &&
        item.remoteVersion.isNotBlank() &&
        CatalogSyncEngine.isPureTimestampOutdated(item.remoteVersion, item.localVersion)

    val (badgeText, badgeColor) = when (item.status) {
        SyncDiffStatus.IN_SYNC -> "In Sync" to MovizColors.Emerald
        SyncDiffStatus.MISSING -> "Push • Local Only" to targetAccent
        SyncDiffStatus.REMOVED -> if (item.syncAction == SyncAction.DELETE_REMOTE) {
            "Remove on $targetShortName" to MovizColors.Red
        } else {
            "Pull • Missing Locally" to MovizColors.Indigo
        }
        SyncDiffStatus.OUTDATED -> if (item.syncAction == SyncAction.PULL) {
            (if (remoteTsNewer) "Pull • $targetShortName Newer" else "Pull • Differs") to MovizColors.Indigo
        } else {
            (if (localTsNewer) "Push • Local Newer" else "Push • Differs") to MovizColors.Amber
        }
    }

    val countsDiffer = item.localCount != null && item.remoteCount != null && item.localCount != item.remoteCount
    val deltaVal = if (countsDiffer) (item.localCount!! - item.remoteCount!!) else 0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(
                item.label,
                color = MovizColors.TextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = badgeColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
            ) {
                Text(
                    badgeText,
                    color = badgeColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        if (item.localCount != null || item.remoteCount != null) {
            val countStr = buildString {
                append(if (item.localCount != null) "Local: ${item.localCount}" else "Local: —")
                if (item.remoteCount != null) {
                    append(" • $targetShortName: ${item.remoteCount}")
                }
                if (countsDiffer) {
                    val sign = if (deltaVal > 0) "+$deltaVal" else deltaVal.toString()
                    append(" (Δ $sign)")
                }
            }
            Text(
                countStr,
                color = if (countsDiffer) MovizColors.Amber else MovizColors.TextMuted,
                fontWeight = if (countsDiffer) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (item.status != SyncDiffStatus.IN_SYNC && item.diffReason.isNotBlank()) {
            Text(
                item.diffReason,
                color = badgeColor.copy(alpha = 0.9f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text(
            "L: ${formatCompactSyncTimestamp(item.localVersion)}",
            color = if (localTsNewer) MovizColors.Amber else MovizColors.TextSecondary,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            maxLines = 2
        )
        Text(
            "R: ${formatCompactSyncTimestamp(item.remoteVersion).ifBlank { "Not set" }}",
            color = if (remoteTsNewer) MovizColors.Indigo else MovizColors.TextSecondary,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            maxLines = 2
        )
    }
}

@Composable
private fun PlayStoreSyncCard(
    targetShortName: String,
    targetAccent: Color,
    diffItem: LocalRemoteDiffItem,
    localPlayStore: PlayStoreVersionState?,
    remotePlayStore: PlayStoreVersionState?,
    busy: Boolean,
    onChangeField: (
        playVersion: String?,
        playBuildRaw: String?,
        playWhatsNew: String?,
        markWhatsNewEdited: Boolean,
        resetWhatsNew: Boolean
    ) -> Unit,
    onQuickPush: () -> Unit,
    onQuickPull: () -> Unit
) {
    var whatsNewExpanded by remember { mutableStateOf(false) }

    val (badgeText, badgeColor) = when (diffItem.status) {
        SyncDiffStatus.IN_SYNC -> "In Sync" to MovizColors.Emerald
        SyncDiffStatus.MISSING -> "Push • Local Only" to targetAccent
        SyncDiffStatus.REMOVED -> "Pull • Missing Locally" to MovizColors.Indigo
        SyncDiffStatus.OUTDATED -> if (diffItem.syncAction == SyncAction.PULL) {
            "Pull • $targetShortName Newer" to MovizColors.Indigo
        } else {
            "Push • Local Newer" to MovizColors.Amber
        }
    }

    val versionValue = localPlayStore?.playVersion.orEmpty()
    val buildValue = localPlayStore?.playBuild?.toString().orEmpty()
    val whatsNewEdited = localPlayStore?.whatsNewEdited == true
    val whatsNewValue = if (whatsNewEdited) {
        localPlayStore?.playWhatsNew.orEmpty()
    } else {
        localPlayStore?.playWhatsNew?.takeIf { it.isNotBlank() } ?: remotePlayStore?.playWhatsNew.orEmpty()
    }
    val localSummary = CatalogSyncEngine.formatPlayStoreSummary(localPlayStore)
    val remoteSummary = CatalogSyncEngine.formatPlayStoreSummary(remotePlayStore)
    val isValidForPush = CatalogSyncEngine.isValidPlayStoreForPush(localPlayStore)
    val hasPartialInput = (versionValue.isNotBlank() || buildValue.isNotBlank()) && !isValidForPush
    val canQuickPush = diffItem.syncAction == SyncAction.PUSH && isValidForPush
    val canQuickPull = diffItem.syncAction == SyncAction.PULL && remoteSummary.isNotBlank()

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = targetAccent.copy(alpha = 0.06f),
        border = BorderStroke(1.dp, targetAccent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.PhoneAndroid,
                        contentDescription = null,
                        tint = targetAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "Play Store Update",
                                color = MovizColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MovizColors.BgElevated,
                                border = BorderStroke(1.dp, MovizColors.Border)
                            ) {
                                Text(
                                    "version.json",
                                    color = MovizColors.TextMuted,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Text(
                            "Local: ${localSummary.ifBlank { "Not set" }} • $targetShortName: ${remoteSummary.ifBlank { "Not set" }}",
                            color = MovizColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
                ) {
                    Text(
                        badgeText,
                        color = badgeColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = versionValue,
                    onValueChange = { onChangeField(it, null, null, false, false) },
                    label = { Text("Version", fontSize = 10.sp) },
                    placeholder = { Text("e.g. 5.5.3", fontSize = 11.sp) },
                    singleLine = true,
                    enabled = !busy,
                    textStyle = TextStyle(fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = buildValue,
                    onValueChange = { v ->
                        val digits = v.filter { it.isDigit() }
                        onChangeField(null, digits, null, false, false)
                    },
                    label = { Text("Build #", fontSize = 10.sp) },
                    placeholder = { Text("e.g. 553", fontSize = 11.sp) },
                    singleLine = true,
                    enabled = !busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = TextStyle(fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                    modifier = Modifier.weight(0.8f)
                )
            }

            if (hasPartialInput) {
                Text(
                    "Enter both Play Store version and numeric build number to push.",
                    color = MovizColors.Amber,
                    fontSize = 10.sp
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { whatsNewExpanded = !whatsNewExpanded }
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        if (whatsNewExpanded) Icons.Default.ExpandMore else Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MovizColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        "What's New",
                        color = MovizColors.TextPrimary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp
                    )
                    Text(
                        if (whatsNewEdited) "(modified)" else "(kept unchanged)",
                        color = if (whatsNewEdited) MovizColors.Amber else MovizColors.TextMuted,
                        fontSize = 10.sp
                    )
                }
                if (whatsNewEdited) {
                    TextButton(
                        onClick = { onChangeField(null, null, null, false, true) },
                        enabled = !busy,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                    ) {
                        Text("Reset", fontSize = 10.sp, color = MovizColors.TextSecondary)
                    }
                }
            }

            if (whatsNewExpanded) {
                OutlinedTextField(
                    value = whatsNewValue,
                    onValueChange = { onChangeField(null, null, it, true, false) },
                    label = { Text("Release notes (optional)", fontSize = 10.sp) },
                    enabled = !busy,
                    minLines = 2,
                    maxLines = 4,
                    textStyle = TextStyle(fontSize = 11.sp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (canQuickPull || canQuickPush) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    if (canQuickPull) {
                        OutlinedButton(
                            onClick = onQuickPull,
                            enabled = !busy,
                            border = BorderStroke(1.dp, MovizColors.Indigo.copy(alpha = 0.55f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = MovizColors.Indigo, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Pull Version", fontSize = 11.sp, color = MovizColors.Indigo)
                        }
                    }
                    if (canQuickPush) {
                        Button(
                            onClick = onQuickPush,
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(containerColor = targetAccent, contentColor = Color(0xFF022C22)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Update Version", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}


