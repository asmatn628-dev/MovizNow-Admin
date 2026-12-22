package com.moviznow.admin.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.moviznow.admin.ui.components.DragHandleButton
import com.moviznow.admin.ui.components.SelectableDialog
import com.moviznow.admin.ui.components.draggableReorderItem
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.AppCollection
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.Genre
import com.moviznow.admin.data.model.Language
import com.moviznow.admin.data.model.Quality
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.viewmodel.AdminUiState

private val PRESET_QUALITY_COLORS = listOf(
    "#10B981", "#3B82F6", "#8B5CF6", "#EC4899",
    "#F59E0B", "#EF4444", "#06B6D4", "#6366F1"
)

private fun parseHexColorSafe(hex: String?, fallback: Color = MovizColors.Emerald): Color {
    if (hex.isNullOrBlank()) return fallback
    return runCatching {
        val cleaned = hex.trim().removePrefix("#")
        val value = when (cleaned.length) {
            6 -> ("FF$cleaned").toLong(16)
            8 -> cleaned.toLong(16)
            else -> return fallback
        }
        Color(value)
    }.getOrDefault(fallback)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaxonomyScreen(
    state: AdminUiState,
    onRefreshCatalogDelta: (Boolean) -> Unit,
    onSyncPendingContent: () -> Unit,
    onOpenContentSyncTargets: () -> Unit = {},
    onDiscardPendingContent: () -> Unit,
    onOpenPendingReview: () -> Unit,
    onSaveGenre: (String?, String) -> Unit,
    onMoveGenre: (String, Boolean) -> Unit,
    onDeleteGenre: (String) -> Unit,
    onSaveLanguage: (String?, String) -> Unit,
    onMoveLanguage: (String, Boolean) -> Unit,
    onDeleteLanguage: (String) -> Unit,
    onSaveQuality: (String?, String, String?) -> Unit,
    onMoveQuality: (String, Boolean) -> Unit,
    onDeleteQuality: (String) -> Unit,
    onSaveCollection: (AppCollection) -> Unit,
    onMoveCollection: (String, Boolean) -> Unit,
    onDeleteCollection: (String) -> Unit,
    onSetGenreOrder: (String, Int) -> Unit = { _, _ -> },
    onSetLanguageOrder: (String, Int) -> Unit = { _, _ -> },
    onSetQualityOrder: (String, Int) -> Unit = { _, _ -> },
    onSetCollectionOrder: (String, Int) -> Unit = { _, _ -> }
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf("order") } // order | name_asc | name_desc | newest
    var orderJumpTarget by remember { mutableStateOf<Triple<String, String, Int>?>(null) } // type, id, currentOrder

    var newGenreName by remember { mutableStateOf("") }
    var newLangName by remember { mutableStateOf("") }
    var newQualName by remember { mutableStateOf("") }
    var newQualColor by remember { mutableStateOf("#10B981") }
    var newColTitle by remember { mutableStateOf("") }
    var newColDesc by remember { mutableStateOf("") }

    var editingGenre by remember { mutableStateOf<Genre?>(null) }
    var editingLang by remember { mutableStateOf<Language?>(null) }
    var editingQual by remember { mutableStateOf<Quality?>(null) }
    var editingCol by remember { mutableStateOf<AppCollection?>(null) }
    var pickingItemsCol by remember { mutableStateOf<AppCollection?>(null) }

    val totalContentTaxPending = state.pendingContentChangesCount + state.pendingTaxonomyChangesCount

    Column(modifier = Modifier.fillMaxSize()) {
        if (totalContentTaxPending > 0) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                color = MovizColors.Emerald.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${totalContentTaxPending} unsynced catalog/taxonomy edit(s)",
                        color = MovizColors.Emerald,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Button(
                            onClick = onSyncPendingContent,
                            enabled = !state.isSyncingContent && !state.isSyncingLocalGitHub && !state.isSyncingLocalR2,
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text(if (state.isSyncingContent) " Syncing..." else " Sync", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = onOpenContentSyncTargets,
                            enabled = !state.isSyncingContent && !state.isSyncingLocalGitHub && !state.isSyncingLocalR2,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("GitHub / R2 / All", fontSize = 11.sp, color = MovizColors.Sky)
                        }
                        TextButton(onClick = onOpenPendingReview, contentPadding = PaddingValues(horizontal = 6.dp)) {
                            Text("Review", fontSize = 11.sp, color = MovizColors.TextPrimary)
                        }
                        TextButton(
                            onClick = onDiscardPendingContent,
                            enabled = !state.isSyncingContent && !state.isSyncingLocalGitHub && !state.isSyncingLocalR2,
                            contentPadding = PaddingValues(horizontal = 6.dp)
                        ) {
                            Text("Discard", fontSize = 11.sp, color = MovizColors.Red)
                        }
                    }
                }
            }
        }

        // Top Search & Refresh Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Filter taxonomy & collections...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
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
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = { onRefreshCatalogDelta(false) },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Delta Refresh", tint = MovizColors.Emerald, modifier = Modifier.size(16.dp))
                Text(" Delta", fontSize = 11.sp, color = MovizColors.Emerald)
            }
            OutlinedButton(
                onClick = { onRefreshCatalogDelta(true) },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text("Full", fontSize = 11.sp, color = MovizColors.Amber)
            }
            IconButton(
                onClick = onOpenContentSyncTargets,
                enabled = !state.isSyncingContent && !state.isSyncingLocalGitHub && !state.isSyncingLocalR2
            ) {
                Icon(Icons.Default.CloudUpload, contentDescription = "Sync Targets (GitHub / R2 / Firestore)", tint = MovizColors.Purple)
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MovizColors.BgSurface,
            contentColor = MovizColors.Emerald,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = MovizColors.Emerald
                )
            }
        ) {
            listOf(
                "Genres (${state.genres.size})",
                "Langs (${state.languages.size})",
                "Qualities (${state.qualities.size})",
                "Collections (${state.collections.size})"
            ).forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = {
                        Text(
                            label,
                            fontSize = 11.sp,
                            fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Normal,
                            color = if (selectedTab == idx) MovizColors.Emerald else MovizColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                )
            }
        }

        val q = searchQuery.trim().lowercase()
        val canReorder = q.isEmpty() && sortMode == "order"

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Sort:", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            listOf(
                "order" to "Order #",
                "name_asc" to "Name A-Z",
                "name_desc" to "Name Z-A",
                "newest" to "Newest"
            ).forEach { (k, lbl) ->
                val active = sortMode == k
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) MovizColors.Emerald.copy(alpha = 0.2f) else MovizColors.BgSurface,
                    border = BorderStroke(1.dp, if (active) MovizColors.Emerald else MovizColors.Border),
                    modifier = Modifier.clickable { sortMode = k }
                ) {
                    Text(
                        text = lbl,
                        color = if (active) MovizColors.Emerald else MovizColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
            if (!canReorder) {
                Text("Clear search & use Order # to reorder", color = MovizColors.Amber, fontSize = 10.sp)
            }
        }

        when (selectedTab) {
            0 -> {
                val filteredGenres = remember(state.genres, q, sortMode) {
                    val base = if (q.isEmpty()) state.genres else state.genres.filter { it.name.lowercase().contains(q) }
                    when (sortMode) {
                        "name_asc" -> base.sortedBy { it.name.lowercase() }
                        "name_desc" -> base.sortedByDescending { it.name.lowercase() }
                        "newest" -> base.reversed()
                        else -> base.sortedBy { it.order }
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MovizColors.BgSurface,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newGenreName,
                                    onValueChange = { newGenreName = it },
                                    label = { Text("Add Genre (e.g. Action)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        if (newGenreName.isNotBlank()) {
                                            onSaveGenre(null, newGenreName.trim())
                                            newGenreName = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text("Add", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    itemsIndexed(filteredGenres, key = { _, g -> g.id }) { idx, g ->
                        TaxonomyRowCard(
                            orderNumber = g.order.takeIf { it > 0 } ?: (idx + 1),
                            title = g.name,
                            subtitle = "ID: ${g.id}",
                            badgeHex = null,
                            canMoveUp = canReorder && idx > 0,
                            canMoveDown = canReorder && idx < filteredGenres.lastIndex,
                            canSetOrder = canReorder,
                            onSetOrderClick = { orderJumpTarget = Triple("genre", g.id, g.order.takeIf { it > 0 } ?: (idx + 1)) },
                            onMoveUp = { onMoveGenre(g.id, true) },
                            onMoveDown = { onMoveGenre(g.id, false) },
                            onEdit = { editingGenre = g },
                            onDelete = { onDeleteGenre(g.id) }
                        )
                    }
                }
            }

            1 -> {
                val filteredLangs = remember(state.languages, q, sortMode) {
                    val base = if (q.isEmpty()) state.languages else state.languages.filter { it.name.lowercase().contains(q) }
                    when (sortMode) {
                        "name_asc" -> base.sortedBy { it.name.lowercase() }
                        "name_desc" -> base.sortedByDescending { it.name.lowercase() }
                        "newest" -> base.reversed()
                        else -> base.sortedBy { it.order }
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MovizColors.BgSurface,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newLangName,
                                    onValueChange = { newLangName = it },
                                    label = { Text("Add Language (e.g. Hindi Dubbed)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        if (newLangName.isNotBlank()) {
                                            onSaveLanguage(null, newLangName.trim())
                                            newLangName = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text("Add", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    itemsIndexed(filteredLangs, key = { _, l -> l.id }) { idx, l ->
                        TaxonomyRowCard(
                            orderNumber = l.order.takeIf { it > 0 } ?: (idx + 1),
                            title = l.name,
                            subtitle = "ID: ${l.id}",
                            badgeHex = null,
                            canMoveUp = canReorder && idx > 0,
                            canMoveDown = canReorder && idx < filteredLangs.lastIndex,
                            canSetOrder = canReorder,
                            onSetOrderClick = { orderJumpTarget = Triple("language", l.id, l.order.takeIf { it > 0 } ?: (idx + 1)) },
                            onMoveUp = { onMoveLanguage(l.id, true) },
                            onMoveDown = { onMoveLanguage(l.id, false) },
                            onEdit = { editingLang = l },
                            onDelete = { onDeleteLanguage(l.id) }
                        )
                    }
                }
            }

            2 -> {
                val filteredQuals = remember(state.qualities, q, sortMode) {
                    val base = if (q.isEmpty()) state.qualities else state.qualities.filter { it.name.lowercase().contains(q) }
                    when (sortMode) {
                        "name_asc" -> base.sortedBy { it.name.lowercase() }
                        "name_desc" -> base.sortedByDescending { it.name.lowercase() }
                        "newest" -> base.reversed()
                        else -> base.sortedBy { it.order }
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MovizColors.BgSurface,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Add Print / Release Quality", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = newQualName,
                                        onValueChange = { newQualName = it },
                                        label = { Text("Quality Name (e.g. 4K WEB-DL)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.3f)
                                    )
                                    OutlinedTextField(
                                        value = newQualColor,
                                        onValueChange = { newQualColor = it },
                                        label = { Text("Hex") },
                                        singleLine = true,
                                        modifier = Modifier.weight(0.8f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PRESET_QUALITY_COLORS.forEach { hex ->
                                        val isSel = newQualColor.equals(hex, true)
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(parseHexColorSafe(hex))
                                                .clickable { newQualColor = hex }
                                        ) {
                                            if (isSel) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .align(Alignment.Center)
                                                        .clip(CircleShape)
                                                        .background(Color.White)
                                                )
                                            }
                                        }
                                    }
                                    StatusBadge(
                                        text = newQualName.ifBlank { "Preview" },
                                        color = parseHexColorSafe(newQualColor)
                                    )
                                }
                                Button(
                                    onClick = {
                                        if (newQualName.isNotBlank()) {
                                            onSaveQuality(null, newQualName.trim(), newQualColor.trim().ifBlank { "#10B981" })
                                            newQualName = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" Add Quality", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    itemsIndexed(filteredQuals, key = { _, qual -> qual.id }) { idx, qual ->
                        TaxonomyRowCard(
                            orderNumber = qual.order.takeIf { it > 0 } ?: (idx + 1),
                            title = qual.name,
                            subtitle = qual.color?.let { "Badge Color: $it" } ?: "Default Color",
                            badgeHex = qual.color,
                            canMoveUp = canReorder && idx > 0,
                            canMoveDown = canReorder && idx < filteredQuals.lastIndex,
                            canSetOrder = canReorder,
                            onSetOrderClick = { orderJumpTarget = Triple("quality", qual.id, qual.order.takeIf { it > 0 } ?: (idx + 1)) },
                            onMoveUp = { onMoveQuality(qual.id, true) },
                            onMoveDown = { onMoveQuality(qual.id, false) },
                            onEdit = { editingQual = qual },
                            onDelete = { onDeleteQuality(qual.id) }
                        )
                    }
                }
            }

            3 -> {
                val filteredCols = remember(state.collections, q, sortMode) {
                    val base = if (q.isEmpty()) state.collections else state.collections.filter {
                        it.title.lowercase().contains(q) || it.description.orEmpty().lowercase().contains(q)
                    }
                    when (sortMode) {
                        "name_asc" -> base.sortedBy { it.title.lowercase() }
                        "name_desc" -> base.sortedByDescending { it.title.lowercase() }
                        "newest" -> base.sortedByDescending { ChunkCodec.parseVersionTime(it.createdAt) }
                        else -> base.sortedBy { it.order }
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MovizColors.BgSurface,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Create Curated Collection", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                OutlinedTextField(value = newColTitle, onValueChange = { newColTitle = it }, label = { Text("Collection Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = newColDesc, onValueChange = { newColDesc = it }, label = { Text("Description (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Button(
                                    onClick = {
                                        if (newColTitle.isNotBlank()) {
                                            onSaveCollection(
                                                AppCollection(
                                                    title = newColTitle.trim(),
                                                    description = newColDesc.trim().ifBlank { null },
                                                    order = state.collections.size + 1
                                                )
                                            )
                                            newColTitle = ""
                                            newColDesc = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" Add Collection", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    itemsIndexed(filteredCols, key = { _, c -> c.id }) { idx, col ->
                        val isTrending = col.title.contains("trending", true)
                        val isNewlyAdded = col.title.contains("newly added", true)
                        var isDragging by remember { mutableStateOf(false) }
                        var dragOffsetY by remember { mutableFloatStateOf(0f) }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDragging) MovizColors.Emerald.copy(alpha = 0.12f) else MovizColors.BgSurface,
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isDragging -> MovizColors.Emerald
                                    isTrending -> MovizColors.Amber.copy(alpha = 0.55f)
                                    isNewlyAdded -> MovizColors.Sky.copy(alpha = 0.55f)
                                    else -> MovizColors.Border
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .draggableReorderItem(isDragging, dragOffsetY)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DragHandleButton(
                                    enabled = canReorder,
                                    canMoveUp = canReorder && idx > 0,
                                    canMoveDown = canReorder && idx < filteredCols.lastIndex,
                                    stepDp = 72.dp,
                                    onMoveUp = { onMoveCollection(col.id, true) },
                                    onMoveDown = { onMoveCollection(col.id, false) },
                                    onDragStateChange = { d, y -> isDragging = d; dragOffsetY = y }
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Box(modifier = if (canReorder) Modifier.clickable { orderJumpTarget = Triple("collection", col.id, col.order.takeIf { it > 0 } ?: (idx + 1)) } else Modifier) {
                                            StatusBadge(text = "#${col.order.takeIf { it > 0 } ?: (idx + 1)}", color = MovizColors.Emerald)
                                        }
                                        Text(col.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        if (isTrending) StatusBadge(text = "PRIORITY: TRENDING", color = MovizColors.Amber)
                                        if (isNewlyAdded) StatusBadge(text = "PRIORITY: NEW", color = MovizColors.Sky)
                                    }
                                    if (!col.description.isNullOrBlank()) {
                                        Text(col.description, color = MovizColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text("${col.contentIds.size} item(s) • Order #${col.order}", color = MovizColors.Emerald, fontSize = 12.sp)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { pickingItemsCol = col }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Default.ListAlt, contentDescription = "Manage Items", tint = MovizColors.Sky, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onMoveCollection(col.id, true) },
                                        enabled = canReorder && idx > 0,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", tint = if (canReorder && idx > 0) MovizColors.TextSecondary else MovizColors.TextMuted, modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = { onMoveCollection(col.id, false) },
                                        enabled = canReorder && idx < filteredCols.lastIndex,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", tint = if (canReorder && idx < filteredCols.lastIndex) MovizColors.TextSecondary else MovizColors.TextMuted, modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(onClick = { editingCol = col }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MovizColors.TextSecondary, modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(onClick = { onDeleteCollection(col.id) }, modifier = Modifier.size(30.dp)) {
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

    editingGenre?.let { g ->
        var name by remember(g.id) { mutableStateOf(g.name) }
        SelectableDialog(onDismissRequest = { editingGenre = null }) {
            Surface(shape = RoundedCornerShape(16.dp), color = MovizColors.BgSurface) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Edit Genre", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Genre Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { editingGenre = null }) { Text("Cancel") }
                        Button(
                            onClick = {
                                if (name.isNotBlank()) {
                                    onSaveGenre(g.id, name.trim())
                                    editingGenre = null
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                        ) { Text("Save", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }

    editingLang?.let { l ->
        var name by remember(l.id) { mutableStateOf(l.name) }
        SelectableDialog(onDismissRequest = { editingLang = null }) {
            Surface(shape = RoundedCornerShape(16.dp), color = MovizColors.BgSurface) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Edit Language", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Language Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { editingLang = null }) { Text("Cancel") }
                        Button(
                            onClick = {
                                if (name.isNotBlank()) {
                                    onSaveLanguage(l.id, name.trim())
                                    editingLang = null
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                        ) { Text("Save", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }

    editingQual?.let { qItem ->
        var name by remember(qItem.id) { mutableStateOf(qItem.name) }
        var colorHex by remember(qItem.id) { mutableStateOf(qItem.color?.ifBlank { "#10B981" } ?: "#10B981") }
        SelectableDialog(onDismissRequest = { editingQual = null }) {
            Surface(shape = RoundedCornerShape(16.dp), color = MovizColors.BgSurface) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Edit Print Quality", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        StatusBadge(text = name.ifBlank { "Preview" }, color = parseHexColorSafe(colorHex))
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Quality Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = colorHex, onValueChange = { colorHex = it }, label = { Text("Badge Color Hex") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PRESET_QUALITY_COLORS.forEach { hex ->
                            val isSel = colorHex.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(parseHexColorSafe(hex))
                                    .clickable { colorHex = hex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSel) {
                                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Color.White))
                                }
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { editingQual = null }) { Text("Cancel") }
                        Button(
                            onClick = {
                                if (name.isNotBlank()) {
                                    onSaveQuality(qItem.id, name.trim(), colorHex.trim().ifBlank { "#10B981" })
                                    editingQual = null
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                        ) { Text("Save", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }

    editingCol?.let { col ->
        var title by remember(col.id) { mutableStateOf(col.title) }
        var desc by remember(col.id) { mutableStateOf(col.description.orEmpty()) }
        SelectableDialog(onDismissRequest = { editingCol = null }) {
            Surface(shape = RoundedCornerShape(16.dp), color = MovizColors.BgSurface) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Edit Collection", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { editingCol = null }) { Text("Cancel") }
                        Button(
                            onClick = {
                                if (title.isNotBlank()) {
                                    onSaveCollection(col.copy(title = title.trim(), description = desc.trim().ifBlank { null }))
                                    editingCol = null
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                        ) { Text("Save", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }

    pickingItemsCol?.let { col ->
        EnhancedCollectionItemsDialog(
            collection = col,
            catalog = state.contentList,
            onDismiss = { pickingItemsCol = null },
            onSaveIds = { orderedIds ->
                onSaveCollection(col.copy(contentIds = orderedIds))
                pickingItemsCol = null
            }
        )
    }

    orderJumpTarget?.let { (kind, itemId, curOrder) ->
        var orderInput by remember(itemId) { mutableStateOf(curOrder.toString()) }
        SelectableDialog(onDismissRequest = { orderJumpTarget = null }) {
            Surface(shape = RoundedCornerShape(16.dp), color = MovizColors.BgSurface) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Set Position Order #", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    OutlinedTextField(
                        value = orderInput,
                        onValueChange = { orderInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Order Number (1+)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { orderJumpTarget = null }) { Text("Cancel") }
                        Button(
                            onClick = {
                                val target = orderInput.toIntOrNull()
                                if (target != null && target >= 1) {
                                    when (kind) {
                                        "genre" -> onSetGenreOrder(itemId, target)
                                        "language" -> onSetLanguageOrder(itemId, target)
                                        "quality" -> onSetQualityOrder(itemId, target)
                                        "collection" -> onSetCollectionOrder(itemId, target)
                                    }
                                    orderJumpTarget = null
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                        ) { Text("Move", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaxonomyRowCard(
    orderNumber: Int,
    title: String,
    subtitle: String,
    badgeHex: String?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    canSetOrder: Boolean = false,
    onSetOrderClick: () -> Unit = {},
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val dragEnabled = canMoveUp || canMoveDown
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isDragging) MovizColors.Emerald.copy(alpha = 0.12f) else MovizColors.BgSurface,
        border = BorderStroke(1.dp, if (isDragging) MovizColors.Emerald else MovizColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .draggableReorderItem(isDragging, dragOffsetY)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                DragHandleButton(
                    enabled = dragEnabled,
                    canMoveUp = canMoveUp,
                    canMoveDown = canMoveDown,
                    stepDp = 56.dp,
                    onMoveUp = onMoveUp,
                    onMoveDown = onMoveDown,
                    onDragStateChange = { d, y -> isDragging = d; dragOffsetY = y }
                )
                Box(modifier = if (canSetOrder) Modifier.clickable(onClick = onSetOrderClick) else Modifier) {
                    StatusBadge(text = "#$orderNumber", color = MovizColors.TextSecondary)
                }
                if (!badgeHex.isNullOrBlank()) {
                    val badgeColor = parseHexColorSafe(badgeHex)
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(badgeColor)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        StatusBadge(text = title, color = badgeColor)
                        Text(subtitle, color = MovizColors.TextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(subtitle, color = MovizColors.TextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.ArrowUpward, contentDescription = "Up", tint = if (canMoveUp) MovizColors.TextSecondary else MovizColors.TextMuted, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onMoveDown, enabled = canMoveDown, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.ArrowDownward, contentDescription = "Down", tint = if (canMoveDown) MovizColors.TextSecondary else MovizColors.TextMuted, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MovizColors.Sky, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
fun EnhancedCollectionItemsDialog(
    collection: AppCollection,
    catalog: List<ContentItem>,
    onDismiss: () -> Unit,
    onSaveIds: (List<String>) -> Unit
) {
    var orderedIds by remember(collection.id) { mutableStateOf(collection.contentIds) }
    var search by remember { mutableStateOf("") }
    var pickerTab by remember { mutableIntStateOf(0) } // 0 = In Collection (Reorder), 1 = Add from Catalog

    val catalogMap by produceState(initialValue = emptyMap<String, ContentItem>(), catalog) {
        value = withContext(Dispatchers.Default) {
            catalog.associateBy { it.id }
        }
    }
    val selectedSet = remember(orderedIds) { orderedIds.toSet() }
    val filteredCatalog by produceState(initialValue = emptyList<ContentItem>(), catalog, search, pickerTab) {
        value = if (pickerTab != 1) {
            emptyList()
        } else {
            withContext(Dispatchers.Default) {
                val q = search.trim().lowercase()
                if (q.isEmpty()) catalog else catalog.filter {
                    it.title.lowercase().contains(q) || it.year.toString().contains(q)
                }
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
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(collection.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("${orderedIds.size} item(s) in collection (order preserved)", color = MovizColors.Emerald, fontSize = 11.sp)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                TabRow(selectedTabIndex = pickerTab, containerColor = MovizColors.BgElevated, contentColor = MovizColors.Emerald) {
                    Tab(selected = pickerTab == 0, onClick = { pickerTab = 0 }, text = { Text("In Collection (${orderedIds.size})", fontSize = 11.sp) })
                    Tab(selected = pickerTab == 1, onClick = { pickerTab = 1 }, text = { Text("Catalog (${catalog.size})", fontSize = 11.sp) })
                }

                if (pickerTab == 0) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        if (orderedIds.isNotEmpty()) {
                            TextButton(onClick = { orderedIds = emptyList() }) {
                                Text("Clear All", color = MovizColors.Red, fontSize = 11.sp)
                            }
                        }
                    }
                    if (orderedIds.isEmpty()) {
                        Text("No items in this collection yet. Switch to Catalog tab to add.", color = MovizColors.TextMuted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 24.dp))
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 330.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            itemsIndexed(orderedIds.distinct(), key = { _, cid -> cid }) { idx, cid ->
                                val c = catalogMap[cid]
                                var isDragging by remember { mutableStateOf(false) }
                                var dragOffsetY by remember { mutableFloatStateOf(0f) }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isDragging) MovizColors.Emerald.copy(alpha = 0.14f) else MovizColors.BgElevated,
                                    border = if (isDragging) BorderStroke(1.dp, MovizColors.Emerald) else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .draggableReorderItem(isDragging, dragOffsetY)
                                ) {
                                    Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        DragHandleButton(
                                            enabled = orderedIds.size > 1,
                                            canMoveUp = idx > 0,
                                            canMoveDown = idx < orderedIds.lastIndex,
                                            stepDp = 50.dp,
                                            onMoveUp = {
                                                val curIdx = orderedIds.indexOf(cid)
                                                if (curIdx > 0) {
                                                    val mut = orderedIds.toMutableList()
                                                    val tmp = mut[curIdx - 1]; mut[curIdx - 1] = mut[curIdx]; mut[curIdx] = tmp
                                                    orderedIds = mut
                                                }
                                            },
                                            onMoveDown = {
                                                val curIdx = orderedIds.indexOf(cid)
                                                if (curIdx >= 0 && curIdx < orderedIds.lastIndex) {
                                                    val mut = orderedIds.toMutableList()
                                                    val tmp = mut[curIdx + 1]; mut[curIdx + 1] = mut[curIdx]; mut[curIdx] = tmp
                                                    orderedIds = mut
                                                }
                                            },
                                            onDragStateChange = { d, y -> isDragging = d; dragOffsetY = y }
                                        )
                                        StatusBadge(text = "#${idx + 1}", color = MovizColors.Emerald)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(c?.title ?: cid, color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (c != null) {
                                                Text("${c.type.uppercase()} • ${c.year}", color = MovizColors.TextSecondary, fontSize = 10.sp)
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                if (idx > 0) {
                                                    val mut = orderedIds.toMutableList()
                                                    val tmp = mut[idx - 1]; mut[idx - 1] = mut[idx]; mut[idx] = tmp
                                                    orderedIds = mut
                                                }
                                            },
                                            enabled = idx > 0,
                                            modifier = Modifier.size(28.dp)
                                        ) { Icon(Icons.Default.ArrowUpward, contentDescription = "Up", modifier = Modifier.size(15.dp)) }
                                        IconButton(
                                            onClick = {
                                                if (idx < orderedIds.lastIndex) {
                                                    val mut = orderedIds.toMutableList()
                                                    val tmp = mut[idx + 1]; mut[idx + 1] = mut[idx]; mut[idx] = tmp
                                                    orderedIds = mut
                                                }
                                            },
                                            enabled = idx < orderedIds.lastIndex,
                                            modifier = Modifier.size(28.dp)
                                        ) { Icon(Icons.Default.ArrowDownward, contentDescription = "Down", modifier = Modifier.size(15.dp)) }
                                        IconButton(
                                            onClick = { orderedIds = orderedIds.filterNot { it == cid } },
                                            modifier = Modifier.size(28.dp)
                                        ) { Icon(Icons.Default.Close, contentDescription = "Remove", tint = MovizColors.Red, modifier = Modifier.size(15.dp)) }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Search catalog by title or year...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(filteredCatalog, key = { it.id }) { item ->
                            val checked = selectedSet.contains(item.id)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        orderedIds = if (checked) orderedIds.filterNot { it == item.id } else orderedIds + item.id
                                    }
                                    .padding(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { c ->
                                        orderedIds = if (c) (orderedIds + item.id).distinct() else orderedIds.filterNot { it == item.id }
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = MovizColors.Emerald)
                                )
                                Text("${item.title} (${item.year} • ${item.type})", color = MovizColors.TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                HorizontalDivider(color = MovizColors.Border)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSaveIds(orderedIds) },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) { Text("Save Items (${orderedIds.size})", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
