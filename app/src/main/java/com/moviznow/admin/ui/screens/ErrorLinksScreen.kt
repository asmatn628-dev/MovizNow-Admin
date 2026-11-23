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
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moviznow.admin.data.model.CatalogErrorLink
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.DomainSettings
import com.moviznow.admin.ui.components.LinkCheckerModalDialog
import com.moviznow.admin.ui.components.SelectableAlertDialog
import com.moviznow.admin.ui.components.SelectableDialog
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.viewmodel.AdminUiState

@Composable
fun ErrorLinksScreen(
    state: AdminUiState,
    onStartScan: (Boolean) -> Unit,
    onPauseScan: () -> Unit,
    onResumeScan: () -> Unit,
    onStopScan: () -> Unit,
    onRecheckFiltered: (List<CatalogErrorLink>) -> Unit,
    onFixLink: (CatalogErrorLink, String, String, String, String) -> Unit,
    onDeleteLink: (CatalogErrorLink) -> Unit,
    onAddManualLink: (
        contentId: String,
        listType: String,
        seasonNumber: Int?,
        episodeNumber: Int?,
        name: String,
        url: String,
        size: String,
        unit: String
    ) -> Unit,
    onInspectLinks: (String, ContentItem?) -> Unit,
    onRunWaterfall: (String) -> Unit,
    onStopLinkChecker: () -> Unit,
    onLoadCatalogPosts: (String, String, Int) -> Unit,
    onCancelCatalogLoad: () -> Unit = {},
    onFetchMDriveSubEpisodes: (String) -> Unit = {},
    onOpenBatchReview: () -> Unit,
    onSaveDomainSettings: (DomainSettings, () -> Unit) -> Unit,
    onRetryUrls: (List<String>, ContentItem?) -> Unit = { _, _ -> }
) {
    var search by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("All") }
    var editingError by remember { mutableStateOf<CatalogErrorLink?>(null) }
    var showAddManualDialog by remember { mutableStateOf(false) }
    var showLinkCheckerModal by remember { mutableStateOf(false) }
    var checkerTargetContent by remember { mutableStateOf<ContentItem?>(null) }

    val categories = remember(state.catalogErrorLinks) {
        listOf("All") + state.catalogErrorLinks.map { it.category }.distinct().sorted()
    }

    val filtered = remember(state.catalogErrorLinks, search, categoryFilter) {
        val q = search.trim().lowercase()
        state.catalogErrorLinks.filter { e ->
            val matchCat = categoryFilter == "All" || e.category == categoryFilter
            val matchQ = q.isEmpty() ||
                e.contentTitle.lowercase().contains(q) ||
                e.link.url.lowercase().contains(q) ||
                e.location.lowercase().contains(q)
            matchCat && matchQ
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "error_links_header") {
            Column(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MovizColors.BgSurface,
                    border = BorderStroke(1.dp, MovizColors.Border)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Full Catalog Link Scanner", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            text = "Scans every movie, season ZIP, MKV, and episode link across ${state.contentList.size} catalog item(s).",
                            color = MovizColors.TextSecondary,
                            fontSize = 12.sp
                        )
                        if (state.isScanningCatalogLinks || state.linkScanTotal > 0) {
                            val pct = if (state.linkScanTotal > 0) state.linkScanProgress.toFloat() / state.linkScanTotal.toFloat() else 0f
                            LinearProgressIndicator(
                                progress = { pct.coerceIn(0f, 1f) },
                                color = if (state.isPausedLinkScan) MovizColors.Amber else MovizColors.Emerald,
                                trackColor = MovizColors.BgElevated,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Checked ${state.linkScanProgress} / ${state.linkScanTotal} • ${state.catalogErrorLinks.size} issue(s)${if (state.isPausedLinkScan) " (PAUSED)" else ""}",
                                color = if (state.isPausedLinkScan) MovizColors.Amber else MovizColors.TextMuted,
                                fontSize = 11.sp
                            )
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (state.isScanningCatalogLinks) {
                                if (state.isPausedLinkScan) {
                                    Button(
                                        onClick = onResumeScan,
                                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(" Resume", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                } else {
                                    OutlinedButton(onClick = onPauseScan) {
                                        Icon(Icons.Default.Pause, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(16.dp))
                                        Text(" Pause", color = MovizColors.Amber, fontSize = 12.sp)
                                    }
                                }
                                Button(
                                    onClick = onStopScan,
                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" Stop", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            } else {
                                Button(
                                    onClick = { onStartScan(false) },
                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" Deep Scan", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                OutlinedButton(onClick = { onStartScan(true) }) {
                                    Text("Force Scan", fontSize = 12.sp)
                                }
                            }

                            if (filtered.isNotEmpty() && !state.isScanningCatalogLinks) {
                                OutlinedButton(onClick = { onRecheckFiltered(filtered) }) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(15.dp))
                                    Text(" Re-check (${filtered.size})", fontSize = 12.sp, color = MovizColors.Sky)
                                }
                            }

                            OutlinedButton(onClick = {
                                checkerTargetContent = null
                                showLinkCheckerModal = true
                            }) {
                                Icon(Icons.Default.Link, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(15.dp))
                                Text(" LinkChecker", fontSize = 12.sp)
                            }

                            OutlinedButton(onClick = { showAddManualDialog = true }) {
                                Icon(Icons.Default.AddLink, contentDescription = null, tint = MovizColors.Pink, modifier = Modifier.size(15.dp))
                                Text(" Add Manual Link", fontSize = 12.sp)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Filter flagged links...") },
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
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )

                if (categories.size > 1) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = categoryFilter == cat,
                                onClick = { categoryFilter = cat },
                                label = { Text(cat, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            }
        }

        items(filtered, key = { it.uid }) { err ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MovizColors.BgSurface,
                border = BorderStroke(1.dp, MovizColors.Border),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(err.contentTitle, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("${err.location} • ${err.link.name.ifBlank { "Unnamed Link" }}", color = MovizColors.TextSecondary, fontSize = 12.sp)
                        }
                        StatusBadge(text = err.category.uppercase(), color = MovizColors.Red)
                    }
                    Text(err.errorDetail, color = MovizColors.Amber, fontSize = 11.sp)
                    Text(
                        text = err.link.url.ifBlank { "(empty URL)" },
                        color = MovizColors.TextMuted,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = {
                            checkerTargetContent = state.contentList.find { it.id == err.contentId }
                            showLinkCheckerModal = true
                        }) {
                            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Sky)
                            Text(" Find Replacement", fontSize = 11.sp)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        OutlinedButton(onClick = { editingError = err }) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text(" Fix", fontSize = 11.sp)
                        }
                        IconButton(onClick = { onDeleteLink(err) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove Link", tint = MovizColors.Red)
                        }
                    }
                }
            }
        }
    }

    editingError?.let { target ->
        var name by remember(target.uid) { mutableStateOf(target.link.name) }
        var url by remember(target.uid) { mutableStateOf(target.link.url) }
        var size by remember(target.uid) { mutableStateOf(target.link.size) }
        var unit by remember(target.uid) { mutableStateOf(target.link.unit.ifBlank { "MB" }) }

        SelectableAlertDialog(
            onDismissRequest = { editingError = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Fix Link • ${target.contentTitle}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(target.location, color = MovizColors.Emerald, fontSize = 12.sp)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = size, onValueChange = { size = it }, label = { Text("Size") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit (MB/GB)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onFixLink(target, name, url, size, unit)
                        editingError = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Save Fix", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { editingError = null }) { Text("Cancel") }
            }
        )
    }

    if (showAddManualDialog) {
        AddManualLinkDialog(
            catalog = state.contentList,
            onDismiss = { showAddManualDialog = false },
            onAdd = { cid, listType, sNum, eNum, name, url, size, unit ->
                onAddManualLink(cid, listType, sNum, eNum, name, url, size, unit)
                showAddManualDialog = false
            }
        )
    }

    if (showLinkCheckerModal) {
        LinkCheckerModalDialog(
            state = state,
            targetContent = checkerTargetContent,
            initialQuery = checkerTargetContent?.title.orEmpty(),
            onDismiss = { showLinkCheckerModal = false },
            onInspectLinks = onInspectLinks,
            onRunWaterfall = onRunWaterfall,
            onStop = onStopLinkChecker,
            onLoadCatalogPosts = onLoadCatalogPosts,
            onCancelCatalogLoad = onCancelCatalogLoad,
            onFetchMDriveSubEpisodes = onFetchMDriveSubEpisodes,
            onAddLinksToContent = { links ->
                val tgt = checkerTargetContent
                if (tgt != null) {
                    links.forEach { lnk ->
                        onAddManualLink(tgt.id, "movie", lnk.season, lnk.episode, lnk.name, lnk.url, lnk.size, lnk.unit)
                    }
                }
                showLinkCheckerModal = false
            },
            onOpenBatchReview = {
                showLinkCheckerModal = false
                onOpenBatchReview()
            },
            onSaveDomainSettings = onSaveDomainSettings,
            onRetryUrls = onRetryUrls
        )
    }
}

@Composable
private fun AddManualLinkDialog(
    catalog: List<ContentItem>,
    onDismiss: () -> Unit,
    onAdd: (
        contentId: String,
        listType: String,
        seasonNumber: Int?,
        episodeNumber: Int?,
        name: String,
        url: String,
        size: String,
        unit: String
    ) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selectedContent by remember { mutableStateOf<ContentItem?>(null) }
    var listType by remember { mutableStateOf("movie") }
    var seasonNum by remember { mutableStateOf("1") }
    var episodeNum by remember { mutableStateOf("1") }
    var name by remember { mutableStateOf("720p WEB-DL") }
    var url by remember { mutableStateOf("") }
    var size by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("GB") }

    val candidates = remember(catalog, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) catalog.take(15) else catalog.filter { it.title.lowercase().contains(q) }.take(20)
    }

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            shape = RoundedCornerShape(16.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Add Manual Link to Catalog", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search content title...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    candidates.take(6).forEach { c ->
                        val active = selectedContent?.id == c.id
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) MovizColors.Emerald.copy(alpha = 0.14f) else MovizColors.BgElevated,
                            border = if (active) BorderStroke(1.dp, MovizColors.Emerald) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedContent = c
                                    listType = if (c.type == "movie") "movie" else "zip"
                                }
                        ) {
                            Text(
                                "${c.title} (${c.year} • ${c.type})",
                                color = if (active) MovizColors.Emerald else MovizColors.TextPrimary,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(8.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (selectedContent?.type == "series") {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("zip" to "Season ZIP", "mkv" to "Season MKV", "episode" to "Episode").forEach { (k, lbl) ->
                            FilterChip(selected = listType == k, onClick = { listType = k }, label = { Text(lbl, fontSize = 11.sp) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = seasonNum, onValueChange = { seasonNum = it }, label = { Text("Season #") }, singleLine = true, modifier = Modifier.weight(1f))
                        if (listType == "episode") {
                            OutlinedTextField(value = episodeNum, onValueChange = { episodeNum = it }, label = { Text("Episode #") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
                }

                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Link Label (e.g. 1080p HEVC)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Download URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = size, onValueChange = { size = it }, label = { Text("Size (1.4)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit (MB/GB)") }, singleLine = true, modifier = Modifier.weight(1f))
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val target = selectedContent ?: return@Button
                            if (url.isBlank()) return@Button
                            onAdd(
                                target.id,
                                listType,
                                seasonNum.toIntOrNull(),
                                episodeNum.toIntOrNull(),
                                name,
                                url,
                                size,
                                unit
                            )
                        },
                        enabled = selectedContent != null && url.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) { Text("Add Link", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
