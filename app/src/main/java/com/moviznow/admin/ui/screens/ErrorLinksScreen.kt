package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import com.moviznow.admin.data.model.CatalogErrorLink
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.viewmodel.AdminUiState

@Composable
fun ErrorLinksScreen(
    state: AdminUiState,
    onStartScan: (Boolean) -> Unit,
    onStopScan: () -> Unit,
    onFixLink: (CatalogErrorLink, String, String, String, String) -> Unit,
    onDeleteLink: (CatalogErrorLink) -> Unit,
    onRecheckFiltered: (List<CatalogErrorLink>) -> Unit = {},
    onAddReplacementLink: (CatalogErrorLink, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onExtractAndCheckUrl: (String, (String, String?, String?, String) -> Unit) -> Unit = { u, cb -> cb(u, null, null, "") }
) {
    var search by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("All") }
    var typeFilter by remember { mutableStateOf("all") } // all | movie | series
    var sortBy by remember { mutableStateOf("date") } // date | title | error
    var sortAsc by remember { mutableStateOf(false) }

    var editingError by remember { mutableStateOf<CatalogErrorLink?>(null) }
    var addingReplacementFor by remember { mutableStateOf<CatalogErrorLink?>(null) }
    var deletingError by remember { mutableStateOf<CatalogErrorLink?>(null) }

    val categories = remember(state.catalogErrorLinks) {
        listOf("All") + state.catalogErrorLinks.map { it.category }.distinct().sorted()
    }

    val filtered = remember(state.catalogErrorLinks, search, categoryFilter, typeFilter, sortBy, sortAsc) {
        val q = search.trim().lowercase()
        val list = state.catalogErrorLinks.filter { e ->
            val matchCat = categoryFilter == "All" || e.category == categoryFilter
            val matchType = typeFilter == "all" || e.contentType == typeFilter
            val matchQ = q.isEmpty() ||
                e.contentTitle.lowercase().contains(q) ||
                e.link.url.lowercase().contains(q) ||
                e.link.name.lowercase().contains(q) ||
                e.location.lowercase().contains(q) ||
                e.errorDetail.lowercase().contains(q)
            matchCat && matchType && matchQ
        }
        val sorted = when (sortBy) {
            "title" -> list.sortedBy { it.contentTitle.lowercase() }
            "error" -> list.sortedBy { it.category.lowercase() }
            else -> list.sortedBy { it.createdAt }
        }
        if (sortAsc) sorted else sorted.reversed()
    }

    val moviesErrCount = state.catalogErrorLinks.count { it.contentType == "movie" }
    val seriesErrCount = state.catalogErrorLinks.count { it.contentType == "series" }

    Column(modifier = Modifier.fillMaxSize()) {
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
                        color = MovizColors.Emerald,
                        trackColor = MovizColors.BgElevated,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Checked ${state.linkScanProgress} / ${state.linkScanTotal} • ${state.catalogErrorLinks.size} issue(s) found",
                        color = MovizColors.TextMuted,
                        fontSize = 11.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.isScanningCatalogLinks) {
                        Button(
                            onClick = onStopScan,
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" Stop Scan", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    } else {
                        Button(
                            onClick = { onStartScan(false) },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" Deep Scan", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        OutlinedButton(onClick = { onStartScan(true) }) {
                            Text("Force All", fontSize = 12.sp)
                        }
                        if (filtered.isNotEmpty()) {
                            OutlinedButton(onClick = { onRecheckFiltered(filtered) }) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text(" Re-check (${filtered.size})", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        // Summary Stats Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ErrorStatBox("Total", "${state.catalogErrorLinks.size}", MovizColors.Red, Modifier.weight(1f))
            ErrorStatBox("Filtered", "${filtered.size}", MovizColors.Amber, Modifier.weight(1f))
            ErrorStatBox("Movies", "$moviesErrCount", MovizColors.Sky, Modifier.weight(1f))
            ErrorStatBox("Series", "$seriesErrCount", MovizColors.Purple, Modifier.weight(1f))
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Filter flagged links by title, URL, error...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (search.isNotEmpty()) {
                    IconButton(onClick = { search = "" }) {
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        )

        // Category + Type + Sort Filters
        if (categories.size > 1) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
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

        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("all" to "All Types", "movie" to "Movies", "series" to "Series").forEach { (k, lbl) ->
                FilterChip(selected = typeFilter == k, onClick = { typeFilter = k }, label = { Text(lbl, fontSize = 11.sp) })
            }
            Spacer(modifier = Modifier.width(4.dp))
            listOf("date" to "Date", "title" to "Title", "error" to "Error").forEach { (k, lbl) ->
                FilterChip(selected = sortBy == k, onClick = { sortBy = k }, label = { Text("Sort: $lbl", fontSize = 11.sp) })
            }
            OutlinedButton(
                onClick = { sortAsc = !sortAsc },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    if (sortAsc) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Text(if (sortAsc) " Asc" else " Desc", fontSize = 11.sp)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (state.catalogErrorLinks.isEmpty()) "No broken links flagged yet. Run Deep Scan to audit your catalog."
                            else "No links match the current filters.",
                            color = MovizColors.TextSecondary,
                            fontSize = 13.sp
                        )
                        if (search.isNotEmpty() || categoryFilter != "All" || typeFilter != "all") {
                            OutlinedButton(onClick = {
                                search = ""
                                categoryFilter = "All"
                                typeFilter = "all"
                            }) { Text("Clear Filters", fontSize = 12.sp) }
                        }
                    }
                }
            }
            items(filtered, key = { it.uid }) { err ->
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(err.contentTitle, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(
                                    "${err.contentType.uppercase()} • ${err.location} • ${err.link.name.ifBlank { "Unnamed Link" }}",
                                    color = MovizColors.TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            StatusBadge(text = err.category.uppercase(), color = MovizColors.Red)
                        }
                        Text(err.errorDetail, color = MovizColors.Amber, fontSize = 11.sp)
                        if (!err.fetchedSize.isNullOrBlank()) {
                            Text(
                                text = "Detected Size: ${err.fetchedSize} ${err.fetchedUnit ?: "MB"}",
                                color = MovizColors.Sky,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = err.link.url.ifBlank { "(empty URL)" },
                            color = MovizColors.TextMuted,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { addingReplacementFor = err },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Emerald)
                                Text(" Add Link", color = MovizColors.Emerald, fontSize = 11.sp)
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            OutlinedButton(
                                onClick = { editingError = err },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text(" Fix Link", fontSize = 11.sp)
                            }
                            IconButton(onClick = { deletingError = err }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove Link", tint = MovizColors.Red)
                            }
                        }
                    }
                }
            }
        }
    }

    editingError?.let { target ->
        ErrorLinkEditDialog(
            title = "Fix Link • ${target.contentTitle}",
            subtitle = target.location,
            initialName = target.link.name,
            initialUrl = target.link.url,
            initialSize = target.link.size,
            initialUnit = target.link.unit.ifBlank { "MB" },
            detectedSize = target.fetchedSize,
            detectedUnit = target.fetchedUnit,
            confirmLabel = "Save Fix",
            onExtractAndCheckUrl = onExtractAndCheckUrl,
            onDismiss = { editingError = null },
            onSave = { name, url, size, unit ->
                onFixLink(target, name, url, size, unit)
                editingError = null
            }
        )
    }

    addingReplacementFor?.let { target ->
        ErrorLinkEditDialog(
            title = "Add Link • ${target.contentTitle}",
            subtitle = "Adds new link to ${target.location}",
            initialName = target.link.name,
            initialUrl = "",
            initialSize = "",
            initialUnit = "GB",
            detectedSize = null,
            detectedUnit = null,
            confirmLabel = "Add Link",
            onExtractAndCheckUrl = onExtractAndCheckUrl,
            onDismiss = { addingReplacementFor = null },
            onSave = { name, url, size, unit ->
                onAddReplacementLink(target, name, url, size, unit)
                addingReplacementFor = null
            }
        )
    }

    deletingError?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingError = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Remove Broken Link?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Remove '${target.link.name.ifBlank { "Link" }}' (${target.location}) from '${target.contentTitle}' permanently?",
                    color = MovizColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteLink(target)
                        deletingError = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Remove Link", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deletingError = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ErrorStatBox(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MovizColors.BgSurface,
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(label, color = MovizColors.TextSecondary, fontSize = 10.sp)
            Text(value, color = color, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
    }
}

@Composable
private fun ErrorLinkEditDialog(
    title: String,
    subtitle: String,
    initialName: String,
    initialUrl: String,
    initialSize: String,
    initialUnit: String,
    detectedSize: String?,
    detectedUnit: String?,
    confirmLabel: String,
    onExtractAndCheckUrl: (String, (String, String?, String?, String) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var url by remember { mutableStateOf(initialUrl) }
    var size by remember { mutableStateOf(initialSize) }
    var unit by remember { mutableStateOf(initialUnit) }
    var isChecking by remember { mutableStateOf(false) }
    var checkNote by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MovizColors.BgSurface,
        title = { Text(title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(subtitle, color = MovizColors.Emerald, fontSize = 12.sp)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (url.contains("/api/file/")) {
                        OutlinedButton(onClick = { url = url.replace("/api/file/", "/u/") }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                            Text("Convert -> /u/", fontSize = 10.sp)
                        }
                    }
                    if (url.contains("/api/list/")) {
                        OutlinedButton(onClick = { url = url.replace("/api/list/", "/l/") }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                            Text("Convert -> /l/", fontSize = 10.sp)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            isChecking = true
                            onExtractAndCheckUrl(url) { resolved, extSize, extUnit, note ->
                                isChecking = false
                                if (resolved.isNotBlank()) url = resolved
                                if (!extSize.isNullOrBlank()) size = extSize
                                if (!extUnit.isNullOrBlank()) unit = extUnit
                                if (note.isNotBlank()) checkNote = note
                            }
                        },
                        enabled = !isChecking && url.isNotBlank(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        if (isChecking) CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
                        else Text("Check & Extract Size", fontSize = 10.sp)
                    }
                    if (!detectedSize.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = {
                                size = detectedSize
                                if (!detectedUnit.isNullOrBlank()) unit = detectedUnit
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("Apply $detectedSize ${detectedUnit ?: "MB"}", fontSize = 10.sp, color = MovizColors.Sky)
                        }
                    }
                }

                checkNote?.let { note ->
                    Text(note, color = MovizColors.Sky, fontSize = 11.sp)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = size, onValueChange = { size = it }, label = { Text("Size") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit (MB/GB)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, url, size, unit) },
                enabled = url.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
            ) { Text(confirmLabel, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
