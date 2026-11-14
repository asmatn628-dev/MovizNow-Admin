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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.PlaylistAddCheck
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
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.ui.components.MovizCard
import com.moviznow.admin.ui.components.MovizEmptyState
import com.moviznow.admin.ui.components.MovizFilterChip
import com.moviznow.admin.ui.components.MovizPosterThumb
import com.moviznow.admin.ui.components.MovizSearchBar
import com.moviznow.admin.ui.components.MovizSectionHeader
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.roleColor
import com.moviznow.admin.ui.theme.roleLabel
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.util.Locale

@Composable
fun SelectedContentScreen(
    state: AdminUiState,
    onQueueUserUpdate: (uid: String, fields: Map<String, Any?>) -> Unit,
    onSyncPending: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var onlyRoleSelected by remember { mutableStateOf(true) }
    var assigningForUser by remember { mutableStateOf<UserProfile?>(null) }

    val contentById = remember(state.contentList) { state.contentList.associateBy { it.id } }

    val targetUsers = remember(state.users, search, onlyRoleSelected) {
        val q = search.trim().lowercase(Locale.US)
        state.users.filter { u ->
            val roleOk = if (onlyRoleSelected) (u.role == "selected_content" || u.assignedContent.isNotEmpty()) else true
            val queryOk = q.isEmpty() ||
                u.effectiveName.lowercase(Locale.US).contains(q) ||
                u.email.lowercase(Locale.US).contains(q) ||
                u.phone.orEmpty().contains(q)
            roleOk && queryOk
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (state.pendingChangesCount > 0) {
            item {
                MovizCard(borderColor = MovizColors.Amber.copy(alpha = 0.5f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${state.pendingChangesCount} pending user update(s)", color = MovizColors.Amber, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Button(
                            onClick = onSyncPending,
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Amber, contentColor = Color.Black),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Sync", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        item {
            MovizCard {
                MovizSectionHeader(
                    title = "Selected Content Assignments",
                    subtitle = "Assign full movies, full series, or specific seasons (id:seasonId)",
                    icon = Icons.Default.PlaylistAddCheck,
                    accent = MovizColors.Pink
                )
                MovizSearchBar(search, { search = it }, placeholder = "Search users by name, email, phone...")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MovizFilterChip(onlyRoleSelected, "Selected-Content & Assigned (${targetUsers.size})", { onlyRoleSelected = true }, MovizColors.Pink)
                    MovizFilterChip(!onlyRoleSelected, "All Users (${state.users.size})", { onlyRoleSelected = false }, MovizColors.Sky)
                }
            }
        }

        if (targetUsers.isEmpty()) {
            item {
                MovizEmptyState(
                    icon = Icons.Default.PlaylistAddCheck,
                    title = "No users found",
                    subtitle = "Switch filter to 'All Users' to assign content to any account."
                )
            }
        } else {
            items(targetUsers, key = { it.uid }) { user ->
                MovizCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(user.effectiveName, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                StatusBadge(roleLabel(user.role), roleColor(user.role))
                            }
                            Text(user.phone ?: user.email, color = MovizColors.TextSecondary, fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = { assigningForUser = user },
                            border = BorderStroke(1.dp, MovizColors.Pink.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = MovizColors.Pink, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Assign (${user.assignedContent.size})", color = MovizColors.Pink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (user.assignedContent.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            user.assignedContent.forEach { key ->
                                val parts = key.split(":")
                                val cId = parts[0]
                                val seasonPart = parts.getOrNull(1)
                                val item = contentById[cId]
                                val label = if (item != null) {
                                    if (seasonPart != null) "${item.title} ($seasonPart)" else item.title
                                } else key

                                Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(label, color = MovizColors.TextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                        IconButton(
                                            onClick = {
                                                val next = user.assignedContent.filterNot { it == key }
                                                onQueueUserUpdate(user.uid, mapOf("assignedContent" to next))
                                            },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Unassign", tint = MovizColors.Red, modifier = Modifier.size(14.dp))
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

    assigningForUser?.let { user ->
        val freshUser = state.users.find { it.uid == user.uid } ?: user
        AssignContentDialog(
            user = freshUser,
            catalog = state.contentList,
            onDismiss = { assigningForUser = null },
            onSave = { nextAssigned ->
                onQueueUserUpdate(
                    freshUser.uid,
                    mapOf(
                        "assignedContent" to nextAssigned,
                        "role" to if (freshUser.role == "user" || freshUser.role == "pending") "selected_content" else freshUser.role
                    )
                )
                assigningForUser = null
            }
        )
    }
}

@Composable
private fun AssignContentDialog(
    user: UserProfile,
    catalog: List<ContentItem>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    var selected by remember(user) { mutableStateOf(user.assignedContent.toSet()) }
    var search by remember { mutableStateOf("") }

    val matching = remember(catalog, search) {
        val q = search.trim().lowercase(Locale.US)
        catalog.filter {
            q.isEmpty() || it.title.lowercase(Locale.US).contains(q)
        }.take(40)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MovizColors.BgSurface,
        title = { Text("Assign to ${user.effectiveName}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MovizSearchBar(search, { search = it }, placeholder = "Search movies or series...")
                LazyColumn(modifier = Modifier.height(360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(matching, key = { it.id }) { item ->
                        val wholeSelected = selected.contains(item.id)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (wholeSelected) MovizColors.Pink.copy(alpha = 0.14f) else MovizColors.BgElevated,
                            border = if (wholeSelected) BorderStroke(1.dp, MovizColors.Pink.copy(alpha = 0.4f)) else null
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MovizPosterThumb(item.posterUrl, width = 32.dp, height = 44.dp, cornerRadius = 6.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.title, color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${item.type.uppercase()} • ${item.year}", color = MovizColors.TextMuted, fontSize = 10.sp)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            selected = if (wholeSelected) selected - item.id else selected + item.id
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        if (wholeSelected) Icon(Icons.Default.Check, contentDescription = null, tint = MovizColors.Pink, modifier = Modifier.size(14.dp))
                                        Text(if (wholeSelected) "Assigned" else "All", fontSize = 10.sp, color = if (wholeSelected) MovizColors.Pink else MovizColors.TextPrimary)
                                    }
                                }
                                if (item.type == "series" && item.seasons.isNotEmpty()) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        item.seasons.take(4).forEach { season ->
                                            val skey = "${item.id}:${season.id}"
                                            val isS = selected.contains(skey)
                                            MovizFilterChip(
                                                selected = isS,
                                                label = "S${season.seasonNumber}",
                                                onClick = { selected = if (isS) selected - skey else selected + skey },
                                                accent = MovizColors.Pink
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selected.toList()) },
                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Pink, contentColor = Color.White)
            ) {
                Text("Stage (${selected.size})", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
        }
    )
}
