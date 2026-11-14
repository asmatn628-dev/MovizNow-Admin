package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moviznow.admin.data.model.CatalogErrorLink
import com.moviznow.admin.ui.components.MovizCard
import com.moviznow.admin.ui.components.MovizConfirmDialog
import com.moviznow.admin.ui.components.MovizEmptyState
import com.moviznow.admin.ui.components.MovizFilterChip
import com.moviznow.admin.ui.components.MovizSearchBar
import com.moviznow.admin.ui.components.MovizSectionHeader
import com.moviznow.admin.ui.components.MovizTextField
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.util.Locale

@Composable
fun ErrorLinksScreen(
    state: AdminUiState,
    onStartScan: (force: Boolean) -> Unit,
    onStopScan: () -> Unit,
    onFixLink: (err: CatalogErrorLink, newName: String, newUrl: String, newSize: String, newUnit: String) -> Unit,
    onDeleteLink: (err: CatalogErrorLink) -> Unit
) {
    var forceRecheck by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("All") }
    var fixingError by remember { mutableStateOf<CatalogErrorLink?>(null) }
    var deletingError by remember { mutableStateOf<CatalogErrorLink?>(null) }

    val categories = remember(state.catalogErrorLinks) {
        listOf("All") + state.catalogErrorLinks.map { it.category }.distinct().sorted()
    }

    val filtered = remember(state.catalogErrorLinks, search, categoryFilter) {
        val q = search.trim().lowercase(Locale.US)
        state.catalogErrorLinks.filter { e ->
            val okCat = categoryFilter == "All" || e.category == categoryFilter
            val okSearch = q.isEmpty() ||
                e.contentTitle.lowercase(Locale.US).contains(q) ||
                e.location.lowercase(Locale.US).contains(q) ||
                e.link.url.lowercase(Locale.US).contains(q)
            okCat && okSearch
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            MovizCard(borderColor = MovizColors.Red.copy(alpha = 0.35f)) {
                MovizSectionHeader(
                    title = "Catalog Link Scanner",
                    subtitle = "Scan all movie & series download links for dead hosts or missing sizes",
                    icon = Icons.Default.LinkOff,
                    accent = MovizColors.Red
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Checkbox(checked = forceRecheck, onCheckedChange = { forceRecheck = it })
                    Text("Force bypass server cache (live check)", color = MovizColors.TextSecondary, fontSize = 12.sp)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onStartScan(forceRecheck) },
                        enabled = !state.isScanningCatalogLinks,
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(if (state.isScanningCatalogLinks) "Scanning..." else "Start Full Scan", fontWeight = FontWeight.Bold)
                    }
                    if (state.isScanningCatalogLinks) {
                        Button(
                            onClick = onStopScan,
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red, contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Stop", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (state.isScanningCatalogLinks || state.linkScanTotal > 0) {
                    val prog = if (state.linkScanTotal > 0) {
                        state.linkScanProgress.toFloat() / state.linkScanTotal.toFloat()
                    } else 0f
                    LinearProgressIndicator(
                        progress = { prog.coerceIn(0f, 1f) },
                        color = MovizColors.Emerald,
                        trackColor = MovizColors.BgElevated,
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
                    )
                    Text(
                        "${state.linkScanProgress} / ${state.linkScanTotal} links checked • ${state.catalogErrorLinks.size} issue(s)",
                        color = MovizColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }

        if (state.catalogErrorLinks.isNotEmpty()) {
            item {
                MovizSearchBar(search, { search = it }, placeholder = "Filter by title, season/ep, URL...")
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories) { cat ->
                        MovizFilterChip(categoryFilter == cat, cat, { categoryFilter = cat }, MovizColors.Red)
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                MovizEmptyState(
                    icon = Icons.Default.LinkOff,
                    title = if (state.catalogErrorLinks.isEmpty()) "No broken links detected" else "No errors match filter",
                    subtitle = "Run 'Start Full Scan' to inspect all catalog links."
                )
            }
        } else {
            items(filtered, key = { it.uid }) { err ->
                MovizCard(borderColor = MovizColors.Red.copy(alpha = 0.35f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(err.contentTitle, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f, fill = false))
                                StatusBadge(err.category, MovizColors.Red)
                            }
                            Text("${err.location} • ${err.link.name.ifBlank { "Unnamed Link" }}", color = MovizColors.Sky, fontSize = 12.sp)
                            Text(err.link.url.ifBlank { "<empty url>" }, color = MovizColors.TextMuted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(err.errorDetail, color = MovizColors.Amber, fontSize = 11.sp)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { fixingError = err },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color.Black),
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Fix Link", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { deletingError = err },
                            border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(9.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Remove", color = MovizColors.Red, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }

    fixingError?.let { err ->
        var name by remember(err) { mutableStateOf(err.link.name) }
        var url by remember(err) { mutableStateOf(err.link.url) }
        var size by remember(err) { mutableStateOf(err.link.size) }
        var unit by remember(err) { mutableStateOf(err.link.unit) }

        AlertDialog(
            onDismissRequest = { fixingError = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Fix ${err.contentTitle}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(err.location, color = MovizColors.Sky, fontSize = 12.sp)
                    MovizTextField(name, { name = it }, "Link Label / Quality")
                    MovizTextField(url, { url = it }, "Direct / Host URL", singleLine = false)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MovizTextField(size, { size = it }, "Size", modifier = Modifier.weight(1f))
                        MovizTextField(unit, { unit = it }, "Unit (MB/GB)", modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onFixLink(err, name, url, size, unit)
                        fixingError = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black)
                ) { Text("Save Fix", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { OutlinedButton(onClick = { fixingError = null }) { Text("Cancel", color = MovizColors.TextSecondary) } }
        )
    }

    deletingError?.let { err ->
        MovizConfirmDialog(
            title = "Remove Link?",
            message = "Delete \"${err.link.name.ifBlank { err.location }}\" from ${err.contentTitle}?",
            confirmLabel = "Remove",
            onConfirm = { onDeleteLink(err) },
            onDismiss = { deletingError = null }
        )
    }
}
