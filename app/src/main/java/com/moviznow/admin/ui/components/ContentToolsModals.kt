package com.moviznow.admin.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerticalAlignTop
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.AppSettings
import com.moviznow.admin.data.model.BatchMediaPreferences
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.Genre
import com.moviznow.admin.data.model.Language
import com.moviznow.admin.data.model.Quality
import com.moviznow.admin.data.model.UpgradeCandidate
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

@Composable
fun BatchFetchDialog(
    contentList: List<ContentItem>,
    prefs: BatchMediaPreferences,
    isBatchFetching: Boolean,
    progress: Pair<Int, Int>?,
    onDismiss: () -> Unit,
    onUpdatePrefs: (BatchMediaPreferences) -> Unit,
    onStartBatchFetch: (List<ContentItem>) -> Unit
) {
    var scopeFilter by remember { mutableStateOf("missing_media") } // missing_media | all | movies | series

    val targets = remember(contentList, scopeFilter) {
        when (scopeFilter) {
            "missing_media" -> contentList.filter { it.posterUrl.isBlank() || it.description.isBlank() || it.backdropUrl.isNullOrBlank() || it.trailerUrl.isBlank() }
            "movies" -> contentList.filter { it.type == "movie" }
            "series" -> contentList.filter { it.type == "series" }
            else -> contentList
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MovizColors.Emerald)
                        Column {
                            Text("Batch Fetch Missing Media", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("Target items: ${targets.size}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                        }
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "missing_media" to "Missing Media Only",
                        "movies" to "All Movies",
                        "series" to "All Series",
                        "all" to "Entire Catalog"
                    ).forEach { (k, lbl) ->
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

                Text("Fields to Auto-Populate from TMDB:", color = MovizColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Column(
                    modifier = Modifier
                        .height(270.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val toggles = listOf(
                        Triple("Overwrite Title", prefs.fetchTitle) { v: Boolean -> onUpdatePrefs(prefs.copy(fetchTitle = v)) },
                        Triple("Poster URL", prefs.fetchPoster) { v: Boolean -> onUpdatePrefs(prefs.copy(fetchPoster = v)) },
                        Triple("Backdrop URL", prefs.fetchBackdrop) { v: Boolean -> onUpdatePrefs(prefs.copy(fetchBackdrop = v)) },
                        Triple("Description", prefs.fetchDescription) { v: Boolean -> onUpdatePrefs(prefs.copy(fetchDescription = v)) },
                        Triple("YouTube Trailer", prefs.fetchTrailer) { v: Boolean -> onUpdatePrefs(prefs.copy(fetchTrailer = v)) },
                        Triple("Genres", prefs.fetchGenres) { v: Boolean -> onUpdatePrefs(prefs.copy(fetchGenres = v)) },
                        Triple("Languages", prefs.fetchLanguages) { v: Boolean -> onUpdatePrefs(prefs.copy(fetchLanguages = v)) },
                        Triple("Cast List", prefs.fetchCast) { v: Boolean -> onUpdatePrefs(prefs.copy(fetchCast = v)) },
                        Triple("IMDb Link", prefs.fetchImdbLink) { v: Boolean -> onUpdatePrefs(prefs.copy(fetchImdbLink = v)) },
                        Triple("IMDb Rating", prefs.fetchImdbRating) { v: Boolean -> onUpdatePrefs(prefs.copy(fetchImdbRating = v)) },
                        Triple("Runtime", prefs.fetchRuntime) { v: Boolean -> onUpdatePrefs(prefs.copy(fetchRuntime = v)) },
                        Triple("Country", prefs.fetchCountry) { v: Boolean -> onUpdatePrefs(prefs.copy(fetchCountry = v)) },
                        Triple("Release Date", prefs.fetchReleaseDate) { v: Boolean -> onUpdatePrefs(prefs.copy(fetchReleaseDate = v)) },
                        Triple("OTT Platform", prefs.fetchOttPlatform) { v: Boolean -> onUpdatePrefs(prefs.copy(fetchOttPlatform = v)) }
                    )
                    toggles.forEach { (label, checked, onChange) ->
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

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Close", color = MovizColors.TextSecondary) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onStartBatchFetch(targets) },
                        enabled = !isBatchFetching && targets.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) {
                        Text(if (isBatchFetching) "Running..." else "Run Batch Fetch (${targets.size})", fontWeight = FontWeight.Bold)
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
    var ordered by remember(contentList) {
        mutableStateOf(contentList.sortedWith(compareByDescending<ContentItem> { it.order }.thenByDescending { it.createdAt }))
    }
    var search by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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
                    Text("Adjust Display Order (${ordered.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search title to reorder...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                val visible = remember(ordered, search) {
                    val q = search.trim().lowercase()
                    ordered.mapIndexed { idx, item -> idx to item }
                        .filter { q.isEmpty() || it.second.title.lowercase().contains(q) }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(350.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(visible, key = { it.second.id }) { (idx, item) ->
                        Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("#${idx + 1}", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.width(34.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${item.type.uppercase()} • ${item.year} • Ord ${item.order}", color = MovizColors.TextSecondary, fontSize = 10.sp)
                                }
                                IconButton(
                                    onClick = {
                                        if (idx > 0) {
                                            val mut = ordered.toMutableList()
                                            val picked = mut.removeAt(idx)
                                            mut.add(0, picked)
                                            ordered = mut
                                        }
                                    },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(30.dp)
                                ) { Icon(Icons.Default.VerticalAlignTop, contentDescription = "Move Top", tint = MovizColors.Sky, modifier = Modifier.size(16.dp)) }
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
                                    enabled = idx > 0,
                                    modifier = Modifier.size(30.dp)
                                ) { Icon(Icons.Default.ArrowUpward, contentDescription = "Up", modifier = Modifier.size(16.dp)) }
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
                                    enabled = idx < ordered.lastIndex,
                                    modifier = Modifier.size(30.dp)
                                ) { Icon(Icons.Default.ArrowDownward, contentDescription = "Down", modifier = Modifier.size(16.dp)) }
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

@Composable
fun QualityUpgradeAlertsDialog(
    candidates: List<UpgradeCandidate>,
    isScanning: Boolean,
    onDismiss: () -> Unit,
    onScan: () -> Unit,
    onToggleSelection: (String) -> Unit,
    onApplySelected: () -> Unit
) {
    val selectedCnt = candidates.count { it.selected }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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
                        Text("HD Quality Upgrade Scanner", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("Scans CAM/SD/Empty movies via 5-Stage Waterfall", color = MovizColors.TextSecondary, fontSize = 11.sp)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                Button(
                    onClick = onScan,
                    enabled = !isScanning,
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color(0xFF082F49)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isScanning) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF082F49))
                    else Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(if (isScanning) " Scanning Waterfall..." else " Scan CAM / Missing Quality", fontWeight = FontWeight.Bold)
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(310.dp),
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
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Close", color = MovizColors.TextSecondary) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onApplySelected,
                        enabled = selectedCnt > 0,
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) { Text("Upgrade $selectedCnt Item(s)", fontWeight = FontWeight.Bold) }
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

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = newQual, onValueChange = { newQual = it }, label = { Text("Quality Name") }, singleLine = true, modifier = Modifier.weight(1.2f))
                            OutlinedTextField(value = newQualColor, onValueChange = { newQualColor = it }, label = { Text("Hex") }, singleLine = true, modifier = Modifier.weight(0.8f))
                            Button(onClick = {
                                if (newQual.isNotBlank()) {
                                    onSaveQuality(editingQualId, newQual.trim(), newQualColor.trim())
                                    newQual = ""
                                    editingQualId = null
                                }
                            }) { Text(if (editingQualId != null) "Save" else "Add", fontSize = 11.sp) }
                        }
                        LazyColumn(modifier = Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(qualities, key = { it.id }) { q ->
                                Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(q.name, color = MovizColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                            Text(q.color ?: "#10B981", color = MovizColors.TextMuted, fontSize = 10.sp)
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

@Composable
fun ContentShareDialog(
    content: ContentItem,
    genres: List<Genre>,
    languages: List<Language>,
    qualities: List<Quality>,
    onDismiss: () -> Unit,
    onPrepareShare: (ContentItem, Int?, (List<Pair<String, String>>) -> Unit) -> Unit
) {
    val context = LocalContext.current
    var selectedSeason by remember { mutableStateOf<Int?>(content.seasons.firstOrNull()?.seasonNumber) }
    var whatsappMode by remember { mutableStateOf(true) }
    var resolvedLinks by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var isResolving by remember { mutableStateOf(false) }

    val qualName = qualities.find { it.id == content.qualityId }?.name
    val langNames = content.languageIds.mapNotNull { id -> languages.find { it.id == id }?.name }
    val genreNames = content.genreIds.mapNotNull { id -> genres.find { it.id == id }?.name }

    val previewMessage = remember(content, resolvedLinks, selectedSeason, whatsappMode) {
        val fallbackLinks = if (resolvedLinks.isNotEmpty()) resolvedLinks else {
            val raw = when {
                content.type == "movie" -> content.movieLinks
                selectedSeason != null -> {
                    val s = content.seasons.find { it.seasonNumber == selectedSeason }
                    (s?.zipLinks.orEmpty() + s?.mkvLinks.orEmpty()).ifEmpty { s?.episodes?.flatMap { it.links }.orEmpty() }
                }
                else -> emptyList()
            }
            raw.take(8).map { (it.name.ifBlank { "Download" }) to (it.tinyUrl ?: it.url) }
        }
        ChunkCodec.formatShareMessage(
            item = content,
            shortenedLinks = fallbackLinks,
            qualityName = qualName,
            languageNames = langNames,
            genreNames = genreNames,
            seasonNumber = if (content.type == "series") selectedSeason else null,
            whatsappMode = whatsappMode
        )
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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
                    Text("Share Content (${content.title})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                if (content.type == "series" && content.seasons.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        content.seasons.forEach { s ->
                            FilterChip(
                                selected = selectedSeason == s.seasonNumber,
                                onClick = { selectedSeason = s.seasonNumber; resolvedLinks = emptyList() },
                                label = { Text("Season ${s.seasonNumber}", fontSize = 11.sp) }
                            )
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("WhatsApp Formatting", color = MovizColors.TextSecondary, fontSize = 12.sp)
                        Switch(checked = whatsappMode, onCheckedChange = { whatsappMode = it })
                    }
                    OutlinedButton(
                        onClick = {
                            isResolving = true
                            onPrepareShare(content, selectedSeason) { list ->
                                resolvedLinks = list
                                isResolving = false
                            }
                        },
                        enabled = !isResolving
                    ) {
                        if (isResolving) CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Text(if (isResolving) " Extracting..." else "Resolve Direct + TinyURL", fontSize = 11.sp, color = MovizColors.Emerald)
                    }
                }

                Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgPrimary, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = previewMessage,
                        color = MovizColors.TextPrimary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .padding(10.dp)
                            .height(210.dp)
                            .verticalScroll(rememberScrollState())
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("MovizNow Share", previewMessage))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text(" Copy", fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, previewMessage)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share ${content.title}"))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color(0xFF082F49)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text(" Share", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=${Uri.encode(previewMessage)}"))
                            context.startActivity(waIntent)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("WhatsApp", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun MergeDuplicatesDialog(
    contentList: List<ContentItem>,
    onDismiss: () -> Unit,
    onMerge: (Set<String>) -> Unit
) {
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var search by remember { mutableStateOf("") }

    val duplicateGroups = remember(contentList) {
        contentList.groupBy { "${it.title.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")}_${it.type}" }
            .values.filter { it.size > 1 }
            .flatten()
            .map { it.id }
            .toSet()
    }

    val visible = remember(contentList, search, duplicateGroups) {
        val q = search.trim().lowercase()
        contentList.filter { q.isEmpty() || it.title.lowercase().contains(q) }
            .sortedByDescending { duplicateGroups.contains(it.id) }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.MergeType, contentDescription = null, tint = MovizColors.Purple)
                        Column {
                            Text("Merge Duplicate Content", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("${duplicateGroups.size} auto-detected possible duplicate(s)", color = MovizColors.Amber, fontSize = 11.sp)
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

                LazyColumn(modifier = Modifier.height(310.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            onMerge(selectedIds)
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
fun GitHubExportDialog(
    contentList: List<ContentItem>,
    appSettings: AppSettings,
    onDismiss: () -> Unit,
    onTriggerWorkflow: () -> Unit
) {
    val context = LocalContext.current

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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

                Text("Catalog Size: ${contentList.size} items (${contentList.count { it.type == "movie" }} movies, ${contentList.count { it.type == "series" }} series)", color = MovizColors.TextSecondary, fontSize = 12.sp)
                Text("Configured GitHub Repo: ${appSettings.githubRepo.ifBlank { "Not configured in Settings" }}", color = MovizColors.Sky, fontSize = 12.sp)

                Button(
                    onClick = {
                        val arr = JSONArray()
                        contentList.forEach { c ->
                            arr.put(JSONObject().apply {
                                put("id", c.id)
                                put("type", c.type)
                                put("title", c.title)
                                put("year", c.year)
                                put("status", c.status)
                                put("imdbLink", c.imdbLink ?: "")
                                put("linksCount", if (c.type == "movie") c.movieLinks.size else c.seasons.sumOf { it.zipLinks.size + it.mkvLinks.size + it.episodes.sumOf { ep -> ep.links.size } })
                            })
                        }
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_SUBJECT, "MovizNow Catalog Export (${contentList.size} items)")
                            putExtra(Intent.EXTRA_TEXT, arr.toString(2))
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Export Catalog JSON"))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color(0xFF082F49)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(" Share / Save Catalog JSON", fontWeight = FontWeight.Bold)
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
