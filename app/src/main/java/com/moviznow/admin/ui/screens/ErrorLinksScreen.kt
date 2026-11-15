package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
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
    onDeleteLink: (CatalogErrorLink) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("All") }
    var editingError by remember { mutableStateOf<CatalogErrorLink?>(null) }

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
                            Text(" Start Deep Scan", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        OutlinedButton(onClick = { onStartScan(true) }) {
                            Text("Force Re-check", fontSize = 12.sp)
                        }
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

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            OutlinedButton(onClick = { editingError = err }) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text(" Fix Link", fontSize = 12.sp)
                            }
                            IconButton(onClick = { onDeleteLink(err) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove Link", tint = MovizColors.Red)
                            }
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

        AlertDialog(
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
}
