package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.ui.components.SelectableDialog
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

    val filteredUsers = remember(state.users, search, roleFilter, statusFilter) {
        val q = search.trim().lowercase()
        state.users.filter { u ->
            val matchRole = roleFilter == "all" || u.role == roleFilter
            val matchStatus = statusFilter == "all" || u.status == statusFilter
            val matchQ = q.isEmpty() ||
                u.effectiveName.lowercase().contains(q) ||
                u.email.lowercase().contains(q) ||
                u.phone.orEmpty().lowercase().contains(q)
            u.status != "deleted" && matchRole && matchStatus && matchQ
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "selected_content_header") {
            Column(modifier = Modifier.fillMaxWidth()) {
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
                                onClick = onSyncPending,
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
                    listOf("selected_content" to "Selected Only", "user" to "User", "all" to "All Roles")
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
                    listOf("all" to "All Status", "active" to "Active", "pending" to "Pending", "expired" to "Expired")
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
            }
        }

        items(filteredUsers, key = { it.uid }) { user ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MovizColors.BgSurface,
                border = BorderStroke(1.dp, MovizColors.Border),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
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
                            text = "${user.assignedContent.size} assigned item(s)",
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

    val filtered = remember(contentList, search) {
        val q = search.trim().lowercase()
        contentList.filter {
            q.isEmpty() || it.title.lowercase().contains(q) || it.year.toString().contains(q)
        }.take(100)
    }

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(600.dp)
                .padding(14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Manage Access • ${user.effectiveName}",
                    color = MovizColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search movies & series...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val isFullyAssigned = assignedIds.contains(item.id)
                        val hasPartial = !isFullyAssigned && item.seasons.any { assignedIds.contains("${item.id}:${it.id}") }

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
                                        .clickable {
                                            val next = assignedIds.toMutableSet()
                                            if (isFullyAssigned) {
                                                next.remove(item.id)
                                                item.seasons.forEach { next.remove("${item.id}:${it.id}") }
                                            } else {
                                                next.add(item.id)
                                                item.seasons.forEach { next.remove("${item.id}:${it.id}") }
                                            }
                                            assignedIds = next
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(
                                        checked = isFullyAssigned,
                                        onCheckedChange = { checked ->
                                            val next = assignedIds.toMutableSet()
                                            if (!checked) {
                                                next.remove(item.id)
                                                item.seasons.forEach { next.remove("${item.id}:${it.id}") }
                                            } else {
                                                next.add(item.id)
                                                item.seasons.forEach { next.remove("${item.id}:${it.id}") }
                                            }
                                            assignedIds = next
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = MovizColors.Emerald)
                                    )
                                    AsyncImage(
                                        model = com.moviznow.admin.data.util.PosterUrlUtils.resolvePosterUrl(item.posterUrl, item.id, item.updatedAt),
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

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
                    Button(
                        onClick = { onSave(assignedIds.toList()) },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) {
                        Text("Save (${assignedIds.size})", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
