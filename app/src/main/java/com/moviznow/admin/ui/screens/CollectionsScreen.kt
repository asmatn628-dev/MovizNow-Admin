package com.moviznow.admin.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.AppCollection
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.ui.components.MovizCard
import com.moviznow.admin.ui.components.MovizConfirmDialog
import com.moviznow.admin.ui.components.MovizEmptyState
import com.moviznow.admin.ui.components.MovizPosterThumb
import com.moviznow.admin.ui.components.MovizSearchBar
import com.moviznow.admin.ui.components.MovizSectionHeader
import com.moviznow.admin.ui.components.MovizTextField
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.util.Locale

@Composable
fun CollectionsScreen(
    state: AdminUiState,
    onSaveCollection: (AppCollection) -> Unit,
    onMoveCollection: (id: String, moveUp: Boolean) -> Unit,
    onDeleteCollection: (id: String) -> Unit
) {
    var editingCollection by remember { mutableStateOf<AppCollection?>(null) }
    var deletingCollection by remember { mutableStateOf<AppCollection?>(null) }
    val contentById = remember(state.contentList) { state.contentList.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            MovizCard {
                MovizSectionHeader(
                    title = "Curated Collections (${state.collections.size})",
                    subtitle = "Create playlists, reorder rows, and curate movies/series",
                    icon = Icons.Default.CollectionsBookmark,
                    accent = MovizColors.Indigo,
                    trailing = {
                        Button(
                            onClick = {
                                editingCollection = AppCollection(
                                    id = "",
                                    title = "",
                                    description = "",
                                    contentIds = emptyList(),
                                    order = state.collections.size + 1,
                                    createdAt = ChunkCodec.getNowUtcIso()
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("New", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                )
            }
        }

        if (state.collections.isEmpty()) {
            item {
                MovizEmptyState(
                    icon = Icons.Default.CollectionsBookmark,
                    title = "No collections yet",
                    subtitle = "Create curated collections shown on the Home feed.",
                    actionLabel = "Create First Collection",
                    onAction = {
                        editingCollection = AppCollection(order = 1, createdAt = ChunkCodec.getNowUtcIso())
                    }
                )
            }
        } else {
            itemsIndexed(state.collections, key = { _, c -> c.id }) { idx, col ->
                MovizCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(col.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                StatusBadge("${col.contentIds.size} items", MovizColors.Indigo)
                            }
                            if (!col.description.isNullOrBlank()) {
                                Text(col.description, color = MovizColors.TextSecondary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Row {
                            IconButton(onClick = { onMoveCollection(col.id, true) }, enabled = idx > 0) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", tint = if (idx > 0) MovizColors.TextPrimary else MovizColors.TextMuted)
                            }
                            IconButton(onClick = { onMoveCollection(col.id, false) }, enabled = idx < state.collections.lastIndex) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", tint = if (idx < state.collections.lastIndex) MovizColors.TextPrimary else MovizColors.TextMuted)
                            }
                            IconButton(onClick = { editingCollection = col }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MovizColors.Sky)
                            }
                            IconButton(onClick = { deletingCollection = col }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red)
                            }
                        }
                    }

                    if (col.contentIds.isNotEmpty()) {
                        val previewTitles = col.contentIds.mapNotNull { contentById[it]?.title }.take(4)
                        Text(
                            previewTitles.joinToString(" • ") + if (col.contentIds.size > 4) " (+${col.contentIds.size - 4} more)" else "",
                            color = MovizColors.TextMuted,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    editingCollection?.let { col ->
        CollectionEditorDialog(
            initial = col,
            catalog = state.contentList,
            onDismiss = { editingCollection = null },
            onSave = { updated ->
                onSaveCollection(updated)
                editingCollection = null
            }
        )
    }

    deletingCollection?.let { col ->
        MovizConfirmDialog(
            title = "Delete Collection?",
            message = "Delete collection \"${col.title}\" (${col.contentIds.size} linked items)? Content itself will not be deleted.",
            confirmLabel = "Delete",
            onConfirm = { onDeleteCollection(col.id) },
            onDismiss = { deletingCollection = null }
        )
    }
}

@Composable
private fun CollectionEditorDialog(
    initial: AppCollection,
    catalog: List<ContentItem>,
    onDismiss: () -> Unit,
    onSave: (AppCollection) -> Unit
) {
    var title by remember(initial) { mutableStateOf(initial.title) }
    var description by remember(initial) { mutableStateOf(initial.description.orEmpty()) }
    var selectedIds by remember(initial) { mutableStateOf(initial.contentIds) }
    var search by remember { mutableStateOf("") }

    val catalogById = remember(catalog) { catalog.associateBy { it.id } }
    val matchingCatalog = remember(catalog, selectedIds, search) {
        val q = search.trim().lowercase(Locale.US)
        catalog.filter { c ->
            !selectedIds.contains(c.id) && (q.isEmpty() || c.title.lowercase(Locale.US).contains(q))
        }.take(25)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MovizColors.BgSurface,
        title = { Text(if (initial.id.isBlank()) "Create Collection" else "Edit Collection", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                modifier = Modifier.height(430.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    MovizTextField(title, { title = it }, "Collection Title")
                }
                item {
                    MovizTextField(description, { description = it }, "Description (optional)", singleLine = false)
                }
                item {
                    Text("Selected Items (${selectedIds.size})", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                itemsIndexed(selectedIds) { idx, cid ->
                    val item = catalogById[cid]
                    Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MovizPosterThumb(item?.posterUrl, width = 32.dp, height = 44.dp, cornerRadius = 6.dp)
                            Text(item?.title ?: cid, color = MovizColors.TextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            IconButton(
                                onClick = {
                                    if (idx > 0) {
                                        val mut = selectedIds.toMutableList()
                                        val t = mut[idx]; mut[idx] = mut[idx - 1]; mut[idx - 1] = t
                                        selectedIds = mut
                                    }
                                },
                                enabled = idx > 0,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = MovizColors.TextSecondary, modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = {
                                    if (idx < selectedIds.lastIndex) {
                                        val mut = selectedIds.toMutableList()
                                        val t = mut[idx]; mut[idx] = mut[idx + 1]; mut[idx + 1] = t
                                        selectedIds = mut
                                    }
                                },
                                enabled = idx < selectedIds.lastIndex,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = MovizColors.TextSecondary, modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = { selectedIds = selectedIds.filterNot { it == cid } },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                item {
                    MovizSearchBar(search, { search = it }, placeholder = "Search catalog to add...")
                }
                itemsIndexed(matchingCatalog) { _, item ->
                    Surface(
                        onClick = { selectedIds = selectedIds + item.id },
                        shape = RoundedCornerShape(10.dp),
                        color = MovizColors.BgPrimary.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MovizPosterThumb(item.posterUrl, width = 30.dp, height = 42.dp, cornerRadius = 6.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, color = MovizColors.TextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${item.type.uppercase()} • ${item.year}", color = MovizColors.TextMuted, fontSize = 10.sp)
                            }
                            Icon(Icons.Default.Add, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            initial.copy(
                                title = title.trim(),
                                description = description.trim().takeIf { it.isNotBlank() },
                                contentIds = selectedIds,
                                updatedAt = ChunkCodec.getNowUtcIso()
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black)
            ) {
                Text("Save Collection", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
        }
    )
}
