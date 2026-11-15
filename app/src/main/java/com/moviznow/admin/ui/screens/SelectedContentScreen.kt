package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.roleColor
import com.moviznow.admin.ui.theme.roleLabel
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminUiState

@Composable
fun SelectedContentScreen(
    state: AdminUiState,
    onQueueUserUpdate: (String, Map<String, Any?>) -> Unit,
    onSyncPending: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var roleFilter by remember { mutableStateOf("selected_content") }
    var statusFilter by remember { mutableStateOf("all") }
    var managingUser by remember { mutableStateOf<UserProfile?>(null) }
    var isSyncConfirmOpen by remember { mutableStateOf(false) }

    val filteredUsers = remember(state.users, search, roleFilter, statusFilter) {
        val tokens = search.trim().lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
        state.users.filter { u ->
            if (u.status == "deleted") return@filter false
            val matchRole = roleFilter == "all" || u.role == roleFilter
            val matchStatus = statusFilter == "all" || u.status == statusFilter
            val matchQ = tokens.isEmpty() || run {
                val hay = "${u.effectiveName} ${u.email} ${u.phone.orEmpty()}".lowercase()
                tokens.all { hay.contains(it) }
            }
            matchRole && matchStatus && matchQ
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (state.pendingChangesCount > 0) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                color = MovizColors.Amber.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${state.pendingChangesCount} unsynced change(s)",
                        color = MovizColors.Amber,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Button(
                        onClick = { isSyncConfirmOpen = true },
                        enabled = !state.isSyncingUsers,
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Amber, contentColor = Color.Black),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text(if (state.isSyncingUsers) " Syncing..." else " Sync Pending", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search users by name, phone, email...") },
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
                .padding(horizontal = 16.dp, vertical = 6.dp)
        )

        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("selected_content" to "Selected Content Only", "user" to "User", "all" to "All Roles")
                .forEach { (k, lbl) ->
                    FilterChip(
                        selected = roleFilter == k,
                        onClick = { roleFilter = k },
                        label = { Text(lbl, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MovizColors.Emerald.copy(alpha = 0.2f),
                            selectedLabelColor = MovizColors.Emerald
                        )
                    )
                }
            listOf("all" to "All Statuses", "active" to "Active", "pending" to "Pending", "expired" to "Expired")
                .forEach { (k, lbl) ->
                    FilterChip(
                        selected = statusFilter == k,
                        onClick = { statusFilter = k },
                        label = { Text(lbl, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MovizColors.Sky.copy(alpha = 0.2f),
                            selectedLabelColor = MovizColors.Sky
                        )
                    )
                }
        }

        if (filteredUsers.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No users found matching the filters.", color = MovizColors.TextSecondary, fontSize = 14.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredUsers, key = { it.uid }) { user ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MovizColors.BgSurface,
                        border = BorderStroke(1.dp, MovizColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(user.effectiveName, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text(
                                        text = if (user.email.endsWith("@moviznow.com")) user.phone ?: "Phone user" else user.email,
                                        color = MovizColors.TextSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    StatusBadge(text = user.status.uppercase(), color = statusColor(user.status))
                                    StatusBadge(text = roleLabel(user.role), color = roleColor(user.role))
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${user.assignedContent.size} item(s) assigned",
                                    color = MovizColors.Emerald,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                OutlinedButton(onClick = { managingUser = user }) {
                                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" Manage Access", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    managingUser?.let { target ->
        val fresh = state.users.find { it.uid == target.uid } ?: target
        GranularAssignContentDialog(
            user = fresh,
            contentList = state.contentList,
            onDismiss = { managingUser = null },
            onSave = { updatedIds ->
                onQueueUserUpdate(fresh.uid, mapOf("assignedContent" to updatedIds))
                managingUser = null
            }
        )
    }

    if (isSyncConfirmOpen) {
        AlertDialog(
            onDismissRequest = { isSyncConfirmOpen = false },
            containerColor = MovizColors.BgSurface,
            title = { Text("Sync Pending User Changes", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to upload all pending user changes to Firestore?", color = MovizColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        isSyncConfirmOpen = false
                        onSyncPending()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Upload & Sync Changes", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { isSyncConfirmOpen = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun GranularAssignContentDialog(
    user: UserProfile,
    contentList: List<ContentItem>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var assignedIds by remember(user.uid) { mutableStateOf(user.assignedContent.toSet()) }

    val sortedCatalog = remember(contentList) {
        contentList.sortedWith(
            compareByDescending<ContentItem> { it.order }
                .thenByDescending { it.createdAt }
        )
    }

    val filtered = remember(sortedCatalog, search) {
        val tokens = search.trim().lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) {
            sortedCatalog
        } else {
            sortedCatalog.filter { item ->
                val hay = "${item.title} ${item.secondTitle.orEmpty()} ${item.year} ${item.type} ${item.cast.joinToString(" ")}".lowercase()
                tokens.all { hay.contains(it) }
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(620.dp)
                .padding(14.dp),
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
                            text = "Manage Access • ${user.effectiveName}",
                            color = MovizColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${filtered.size} content item(s) • ${assignedIds.size} selected",
                            color = MovizColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = MovizColors.TextSecondary)
                    }
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search movies & series...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (search.isNotEmpty()) {
                            IconButton(onClick = { search = "" }) {
                                Icon(Icons.Default.Close, contentDescription = null)
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("No content available.", color = MovizColors.TextMuted, fontSize = 13.sp)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { it.id }) { item ->
                            val isFullyAssigned = assignedIds.contains(item.id)
                            val hasPartial = !isFullyAssigned && item.seasons.any { assignedIds.contains("${item.id}:${it.id}") }
                            val toggleState = when {
                                isFullyAssigned -> ToggleableState.On
                                hasPartial -> ToggleableState.Indeterminate
                                else -> ToggleableState.Off
                            }

                            val toggleWholeContent = {
                                val next = assignedIds.toMutableSet()
                                if (isFullyAssigned) {
                                    next.remove(item.id)
                                    item.seasons.forEach { next.remove("${item.id}:${it.id}") }
                                } else {
                                    next.add(item.id)
                                    item.seasons.forEach { next.remove("${item.id}:${it.id}") }
                                }
                                assignedIds = next
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isFullyAssigned) MovizColors.Emerald.copy(alpha = 0.1f)
                                else if (hasPartial) MovizColors.Sky.copy(alpha = 0.08f)
                                else MovizColors.BgElevated,
                                border = BorderStroke(1.dp, MovizColors.Border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { toggleWholeContent() },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        TriStateCheckbox(
                                            state = toggleState,
                                            onClick = toggleWholeContent,
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = MovizColors.Emerald,
                                                indeterminateColor = MovizColors.Emerald
                                            )
                                        )
                                        AsyncImage(
                                            model = item.posterUrl,
                                            contentDescription = item.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(34.dp, 48.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                color = MovizColors.TextPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${item.type.uppercase()} • ${item.year}${if (hasPartial) " • Partial" else ""}",
                                                color = MovizColors.TextSecondary,
                                                fontSize = 11.sp
                                            )
                                        }
                                        if (item.status == "draft") {
                                            StatusBadge(text = "DRAFT", color = MovizColors.Amber)
                                        }
                                    }

                                    if (item.type == "series" && item.seasons.isNotEmpty()) {
                                        HorizontalDivider(color = MovizColors.Border, modifier = Modifier.padding(vertical = 4.dp))
                                        Column(modifier = Modifier.padding(start = 36.dp)) {
                                            item.seasons.forEach { season ->
                                                val sKey = "${item.id}:${season.id}"
                                                val sChecked = isFullyAssigned || assignedIds.contains(sKey)
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            val next = assignedIds.toMutableSet()
                                                            if (isFullyAssigned) {
                                                                next.remove(item.id)
                                                                item.seasons.forEach { s ->
                                                                    if (s.id != season.id) next.add("${item.id}:${s.id}")
                                                                }
                                                            } else if (next.contains(sKey)) {
                                                                next.remove(sKey)
                                                            } else {
                                                                next.add(sKey)
                                                                if (item.seasons.all { next.contains("${item.id}:${it.id}") }) {
                                                                    item.seasons.forEach { next.remove("${item.id}:${it.id}") }
                                                                    next.add(item.id)
                                                                }
                                                            }
                                                            assignedIds = next
                                                        },
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Checkbox(
                                                        checked = sChecked,
                                                        onCheckedChange = null,
                                                        colors = CheckboxDefaults.colors(checkedColor = MovizColors.Emerald)
                                                    )
                                                    Text(
                                                        text = "Season ${season.seasonNumber}",
                                                        color = MovizColors.TextSecondary,
                                                        fontSize = 12.sp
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

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
                    Button(
                        onClick = { onSave(assignedIds.toList()) },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) {
                        Text("Save Changes (${assignedIds.size})", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
