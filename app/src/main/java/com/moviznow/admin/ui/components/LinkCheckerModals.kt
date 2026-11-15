package com.moviznow.admin.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.BatchReviewItem
import com.moviznow.admin.data.model.CatalogPostItem
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.DomainSettings
import com.moviznow.admin.data.model.ExtractedLinkCandidate
import com.moviznow.admin.data.model.LinkCheckResult
import com.moviznow.admin.data.model.LinkDef
import com.moviznow.admin.data.model.TmdbSearchResult
import com.moviznow.admin.data.remote.ApiClient
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.viewmodel.AdminUiState
import kotlinx.coroutines.launch

@Composable
fun LinkCheckerModalDialog(
    state: AdminUiState,
    targetContent: ContentItem? = null,
    initialQuery: String = "",
    onDismiss: () -> Unit,
    onInspectLinks: (String, ContentItem?) -> Unit,
    onRunWaterfall: (String) -> Unit,
    onStop: () -> Unit,
    onLoadCatalogPosts: (provider: String, query: String, page: Int) -> Unit,
    onAddLinksToContent: (List<LinkDef>) -> Unit,
    onOpenBatchReview: () -> Unit,
    onSaveDomainSettings: (DomainSettings) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var inputMode by remember { mutableStateOf("urls") } // urls | waterfall
    var inputText by remember(initialQuery) { mutableStateOf(initialQuery) }
    var activeSection by remember { mutableIntStateOf(0) } // 0 = Checker/Waterfall, 1 = Provider Explorer
    var selectedResultFilter by remember { mutableStateOf("all") } // all | working | broken | mismatch | no_pd
    var selectedUrls by remember { mutableStateOf(setOf<String>()) }
    var showLogs by remember { mutableStateOf(false) }
    var showDomainDialog by remember { mutableStateOf(false) }

    // Catalog Explorer state
    var explorerProvider by remember { mutableStateOf("FilmyGo") }
    var explorerQuery by remember { mutableStateOf("") }
    var explorerPage by remember { mutableIntStateOf(1) }
    var explorerLibFilter by remember { mutableStateOf("all") } // all | missing | available
    var selectedPostHits by remember { mutableStateOf<List<ExtractedLinkCandidate>>(emptyList()) }
    var selectedPostTitle by remember { mutableStateOf<String?>(null) }
    var isLoadingPostHits by remember { mutableStateOf(false) }

    val filteredResults = remember(state.linkCheckerResults, selectedResultFilter) {
        when (selectedResultFilter) {
            "working" -> state.linkCheckerResults.filter { it.ok }
            "broken" -> state.linkCheckerResults.filter { !it.ok }
            "mismatch" -> state.linkCheckerResults.filter { it.mismatchWarnings.isNotEmpty() }
            "no_pd" -> state.linkCheckerResults.filter { ChunkCodec.isMissingPixeldrain(it) }
            else -> state.linkCheckerResults
        }
    }

    val filteredPosts = remember(state.catalogPosts, explorerLibFilter) {
        when (explorerLibFilter) {
            "missing" -> state.catalogPosts.filter { !it.isAvailableInLibrary }
            "available" -> state.catalogPosts.filter { it.isAvailableInLibrary }
            else -> state.catalogPosts
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("LinkCheckerModal & Scraper", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(
                            targetContent?.let { "Target: ${it.title} (${it.year})" } ?: "5-Stage Waterfall • HubCloud Inspector • Explorer",
                            color = MovizColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Row {
                        IconButton(onClick = { showDomainDialog = true }) {
                            Icon(Icons.Default.Settings, contentDescription = "Domain Settings", tint = MovizColors.Amber)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = null)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = activeSection == 0,
                        onClick = { activeSection = 0 },
                        label = { Text("Inspector & Waterfall", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MovizColors.Emerald.copy(alpha = 0.2f), selectedLabelColor = MovizColors.Emerald)
                    )
                    FilterChip(
                        selected = activeSection == 1,
                        onClick = {
                            activeSection = 1
                            if (state.catalogPosts.isEmpty()) onLoadCatalogPosts(explorerProvider, explorerQuery, explorerPage)
                        },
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

                if (activeSection == 0) {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 520.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(
                                selected = inputMode == "urls",
                                onClick = { inputMode = "urls" },
                                label = { Text("Check Direct / HubCloud URLs", fontSize = 11.sp) }
                            )
                            FilterChip(
                                selected = inputMode == "waterfall",
                                onClick = { inputMode = "waterfall" },
                                label = { Text("5-Stage Waterfall Title Import", fontSize = 11.sp) }
                            )
                        }

                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            label = {
                                Text(
                                    if (inputMode == "urls") "Paste HubCloud / MDrive / Download URLs (one or multiple)"
                                    else "Enter Movie/Series Titles (e.g. Pushpa 2 2024, one per line)"
                                )
                            },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth()
                        )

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
                                        if (inputMode == "urls") onInspectLinks(inputText, targetContent)
                                        else onRunWaterfall(inputText)
                                    },
                                    enabled = inputText.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(if (inputMode == "urls") " Inspect Links" else " Run 5-Stage Waterfall", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                            OutlinedButton(onClick = { showLogs = !showLogs }) {
                                Text("Logs (${state.linkCheckerLogs.size})", fontSize = 11.sp)
                            }
                        }

                        if (showLogs && state.linkCheckerLogs.isNotEmpty()) {
                            Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgPrimary, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    state.linkCheckerLogs.takeLast(12).forEach { line ->
                                        Text(line, color = MovizColors.TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                    }
                                }
                            }
                        }

                        if (state.linkCheckerResults.isNotEmpty()) {
                            HorizontalDivider(color = MovizColors.Border)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    "all" to "All (${state.linkCheckerResults.size})",
                                    "working" to "Working (${state.linkCheckerResults.count { it.ok }})",
                                    "broken" to "Broken (${state.linkCheckerResults.count { !it.ok }})",
                                    "mismatch" to "Warnings (${state.linkCheckerResults.count { it.mismatchWarnings.isNotEmpty() }})",
                                    "no_pd" to "No PixelDrain"
                                ).forEach { (k, lbl) ->
                                    FilterChip(selected = selectedResultFilter == k, onClick = { selectedResultFilter = k }, label = { Text(lbl, fontSize = 11.sp) })
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = {
                                    selectedUrls = filteredResults.filter { it.ok }.map { it.url }.toSet()
                                }) { Text("Select All Working", fontSize = 11.sp, color = MovizColors.Emerald) }

                                if (selectedUrls.isNotEmpty()) {
                                    Button(
                                        onClick = {
                                            val chosen = state.linkCheckerResults.filter { selectedUrls.contains(it.url) }.mapIndexed { idx, r ->
                                                buildLinkDefFromCheck(r, state.domainSettings.hubcloud, idx)
                                            }
                                            onAddLinksToContent(chosen)
                                            selectedUrls = emptySet()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Text(" Add Selected (${selectedUrls.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            filteredResults.forEach { res ->
                                val isChecked = selectedUrls.contains(res.url)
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
                                        .clickable {
                                            selectedUrls = if (isChecked) selectedUrls - res.url else selectedUrls + res.url
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Checkbox(
                                                checked = isChecked,
                                                onCheckedChange = { selectedUrls = if (isChecked) selectedUrls - res.url else selectedUrls + res.url },
                                                colors = CheckboxDefaults.colors(checkedColor = MovizColors.Emerald)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    StatusBadge(text = res.statusLabel, color = if (res.ok) MovizColors.Emerald else MovizColors.Red)
                                                    res.qualityLabel?.let { StatusBadge(text = it, color = MovizColors.Sky) }
                                                    if (res.isHevc) StatusBadge(text = "HEVC", color = MovizColors.Purple)
                                                    if (res.hasPixeldrain) StatusBadge(text = "PD", color = MovizColors.Cyan)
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
                                            Column {
                                                IconButton(onClick = {
                                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    cb.setPrimaryClip(ClipData.newPlainText("url", res.url))
                                                }, modifier = Modifier.size(28.dp)) {
                                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = MovizColors.TextSecondary, modifier = Modifier.size(15.dp))
                                                }
                                                if (res.ok) {
                                                    IconButton(onClick = {
                                                        onAddLinksToContent(listOf(buildLinkDefFromCheck(res, state.domainSettings.hubcloud, 0)))
                                                    }, modifier = Modifier.size(28.dp)) {
                                                        Icon(Icons.Default.Add, contentDescription = "Add Single", tint = MovizColors.Emerald, modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Provider Explorer
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("FilmyGo", "MoviesDrive", "HDHub4U", "SkyMoviesHD", "FilmyFly").forEach { prov ->
                                FilterChip(
                                    selected = explorerProvider == prov,
                                    onClick = {
                                        explorerProvider = prov
                                        explorerPage = 1
                                        selectedPostHits = emptyList()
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
                                onLoadCatalogPosts(explorerProvider, explorerQuery, 1)
                            }) {
                                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("all" to "All", "missing" to "Missing", "available" to "In Lib").forEach { (k, lbl) ->
                                    FilterChip(selected = explorerLibFilter == k, onClick = { explorerLibFilter = k }, label = { Text(lbl, fontSize = 10.sp) })
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = {
                                    if (explorerPage > 1) {
                                        explorerPage--
                                        onLoadCatalogPosts(explorerProvider, explorerQuery, explorerPage)
                                    }
                                }, enabled = explorerPage > 1) { Text("<", fontWeight = FontWeight.Bold) }
                                Text("Pg $explorerPage", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                TextButton(onClick = {
                                    explorerPage++
                                    onLoadCatalogPosts(explorerProvider, explorerQuery, explorerPage)
                                }) { Text(">", fontWeight = FontWeight.Bold) }
                            }
                        }

                        if (selectedPostTitle != null) {
                            Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, border = BorderStroke(1.dp, MovizColors.Sky.copy(alpha = 0.4f)), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Hits: $selectedPostTitle", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        TextButton(onClick = {
                                            selectedPostTitle = null
                                            selectedPostHits = emptyList()
                                        }) { Text("Close", fontSize = 11.sp) }
                                    }
                                    if (isLoadingPostHits) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    } else {
                                        Button(
                                            onClick = {
                                                inputText = selectedPostHits.joinToString("\n") { it.url }
                                                inputMode = "urls"
                                                activeSection = 0
                                                onInspectLinks(inputText, targetContent)
                                            },
                                            enabled = selectedPostHits.isNotEmpty(),
                                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Send All ${selectedPostHits.size} Hit(s) to Inspector", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                        selectedPostHits.take(15).forEach { h ->
                                            Text("• ${h.title.ifBlank { h.url }}", color = MovizColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }

                        if (state.isLoadingCatalog) {
                            Row(modifier = Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center) {
                                CircularProgressIndicator(color = MovizColors.Emerald)
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(290.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(filteredPosts) { post ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MovizColors.BgElevated,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedPostTitle = post.title
                                                isLoadingPostHits = true
                                                scope.launch {
                                                    val hits = ApiClient.scrapeProviderPostLinks(post.provider, post.url).getOrDefault(emptyList())
                                                    val expanded = mutableListOf<ExtractedLinkCandidate>()
                                                    for (h in hits.take(12)) {
                                                        if (h.url.contains("mdrive", true) || h.url.contains("mdrvie", true)) {
                                                            expanded.addAll(ApiClient.extractMDrive(h.url).getOrDefault(emptyList()))
                                                        } else {
                                                            expanded.add(h)
                                                        }
                                                    }
                                                    selectedPostHits = expanded.distinctBy { it.url }
                                                    isLoadingPostHits = false
                                                }
                                            }
                                    ) {
                                        Row(modifier = Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            if (!post.poster.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = post.poster,
                                                    contentDescription = post.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .width(42.dp)
                                                        .height(60.dp)
                                                        .clip(RoundedCornerShape(6.dp))
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(post.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    post.year?.let { StatusBadge(text = it.toString(), color = MovizColors.Sky) }
                                                    StatusBadge(
                                                        text = if (post.isAvailableInLibrary) "IN LIBRARY" else "MISSING",
                                                        color = if (post.isAvailableInLibrary) MovizColors.Emerald else MovizColors.Amber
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

    if (showDomainDialog) {
        DomainSettingsDialog(
            current = state.domainSettings,
            onDismiss = { showDomainDialog = false },
            onSave = {
                onSaveDomainSettings(it)
                showDomainDialog = false
            }
        )
    }
}

private fun buildLinkDefFromCheck(r: LinkCheckResult, hubDomain: String, idx: Int): LinkDef {
    val qCat = ChunkCodec.getItemQualityCategory(r)
    val szText = r.fileSizeText.orEmpty()
    val num = szText.replace(Regex("[^0-9.]"), "")
    val unit = if (szText.contains("GB", true)) "GB" else "MB"
    val cleanUrl = ChunkCodec.getHubcloudLibraryUrl(r.url, r.finalUrl, hubDomain).ifBlank {
        ChunkCodec.normalizeHubcloudDomain(r.url, hubDomain)
    }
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
        season = r.season,
        episode = r.episode
    )
}

@Composable
fun BatchReviewDialog(
    items: List<BatchReviewItem>,
    onDismiss: () -> Unit,
    onUpdateItem: (BatchReviewItem) -> Unit,
    onCommitAll: () -> Unit
) {
    val selectedCount = items.count { it.selected && it.title.isNotBlank() }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Batch Review (${items.size} items)", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("Verify titles, years, duplicates & scraped links before saving", color = MovizColors.TextSecondary, fontSize = 11.sp)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items, key = { it.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.BgElevated,
                            border = BorderStroke(1.dp, if (item.isDuplicate) MovizColors.Amber.copy(alpha = 0.5f) else MovizColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Checkbox(
                                        checked = item.selected,
                                        onCheckedChange = { onUpdateItem(item.copy(selected = it)) },
                                        colors = CheckboxDefaults.colors(checkedColor = MovizColors.Emerald)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            StatusBadge(text = item.providerUsed.ifBlank { "No Provider" }, color = MovizColors.Sky)
                                            StatusBadge(text = "${item.links.size} links", color = if (item.links.isNotEmpty()) MovizColors.Emerald else MovizColors.Red)
                                            if (item.isDuplicate) StatusBadge(text = "DUPLICATE (MERGE)", color = MovizColors.Amber)
                                        }
                                        Text("Query: ${item.originalQuery}", color = MovizColors.TextMuted, fontSize = 10.sp)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = item.title,
                                        onValueChange = { onUpdateItem(item.copy(title = it)) },
                                        label = { Text("Title") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.5f)
                                    )
                                    OutlinedTextField(
                                        value = item.year.toString(),
                                        onValueChange = { onUpdateItem(item.copy(year = it.toIntOrNull() ?: item.year)) },
                                        label = { Text("Year") },
                                        singleLine = true,
                                        modifier = Modifier.weight(0.7f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("movie", "series").forEach { t ->
                                        FilterChip(selected = item.type == t, onClick = { onUpdateItem(item.copy(type = t)) }, label = { Text(t.uppercase(), fontSize = 10.sp) })
                                    }
                                    listOf("published", "draft").forEach { st ->
                                        FilterChip(selected = item.status == st, onClick = { onUpdateItem(item.copy(status = st)) }, label = { Text(st.uppercase(), fontSize = 10.sp) })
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
    onDismiss: () -> Unit,
    onSave: (DomainSettings) -> Unit
) {
    var hubcloud by remember { mutableStateOf(current.hubcloud) }
    var moviesdrive by remember { mutableStateOf(current.moviesdrive) }
    var skymovies by remember { mutableStateOf(current.skymovies) }
    var filmygo by remember { mutableStateOf(current.filmygo) }
    var hdhub4u by remember { mutableStateOf(current.hdhub4u) }
    var filmyfly by remember { mutableStateOf(current.filmyfly) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                OutlinedTextField(value = hubcloud, onValueChange = { hubcloud = it }, label = { Text("HubCloud Active Domain") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = filmygo, onValueChange = { filmygo = it }, label = { Text("FilmyGo / FilmyCab Domain") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = moviesdrive, onValueChange = { moviesdrive = it }, label = { Text("MoviesDrive Domain") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = hdhub4u, onValueChange = { hdhub4u = it }, label = { Text("HDHub4U Domain") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = skymovies, onValueChange = { skymovies = it }, label = { Text("SkyMoviesHD Domain") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = filmyfly, onValueChange = { filmyfly = it }, label = { Text("FilmyFly Domain") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = {
                        val d = DomainSettings()
                        hubcloud = d.hubcloud
                        moviesdrive = d.moviesdrive
                        skymovies = d.skymovies
                        filmygo = d.filmygo
                        hdhub4u = d.hdhub4u
                        filmyfly = d.filmyfly
                    }) { Text("Reset Defaults", color = MovizColors.Amber) }

                    Button(
                        onClick = {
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
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) { Text("Save Domains", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
