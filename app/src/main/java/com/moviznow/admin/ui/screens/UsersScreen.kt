package com.moviznow.admin.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.FcmStatus
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.roleColor
import com.moviznow.admin.ui.theme.roleLabel
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminUiState
import kotlin.math.roundToInt

private enum class UserFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    PENDING("Pending"),
    EXPIRED("Expired"),
    SUSPENDED("Suspended"),
    VIP("VIP"),
    BASIC("Basic"),
    SELECTED("Selected"),
    MANAGERS("Managers"),
    WHITELISTED("Whitelisted"),
    CONSHARE("ConShare"),
    ANDROID("Android"),
    WEB("Web"),
    FCM_ACTIVE("FCM Active")
}

@Composable
fun UsersScreen(
    state: AdminUiState,
    onQueueUserUpdate: (String, Map<String, Any?>) -> Unit,
    onQueueBulkUserUpdates: (Map<String, Map<String, Any?>>) -> Unit,
    onSyncPending: () -> Unit,
    onToggleWhitelist: (UserProfile) -> Unit,
    onDeleteUser: (String) -> Unit,
    onDeleteUsersBulk: (List<String>) -> Unit,
    onCreateManualUser: (String, String, String?, String?, String, String, String?) -> Unit,
    onAdminResetPassword: (UserProfile, String?, Boolean, Boolean) -> Unit,
    onSendStatusEmail: (UserProfile) -> Unit,
    onClearManagedByFilter: () -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(UserFilter.ALL) }
    var editingUser by remember { mutableStateOf<UserProfile?>(null) }
    var assigningUser by remember { mutableStateOf<UserProfile?>(null) }
    var userToDelete by remember { mutableStateOf<UserProfile?>(null) }
    var showCreateUserDialog by remember { mutableStateOf(false) }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedUids by remember { mutableStateOf(setOf<String>()) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }

    val filteredUsers = remember(state.users, searchQuery, activeFilter, state.managedByFilterUid) {
        val q = searchQuery.trim().lowercase()
        state.users.filter { u ->
            val matchManager = state.managedByFilterUid == null || u.managedBy == state.managedByFilterUid
            val matchesFilter = when (activeFilter) {
                UserFilter.ALL -> u.status != "deleted"
                UserFilter.ACTIVE -> u.status == "active"
                UserFilter.PENDING -> u.status == "pending"
                UserFilter.EXPIRED -> u.status == "expired"
                UserFilter.SUSPENDED -> u.status == "suspended"
                UserFilter.VIP -> u.role == "vip"
                UserFilter.BASIC -> u.role == "basic"
                UserFilter.SELECTED -> u.role == "selected_content"
                UserFilter.MANAGERS -> u.isUserManager || u.role == "user_manager" || u.role == "manager"
                UserFilter.WHITELISTED -> u.isWhitelisted
                UserFilter.CONSHARE -> u.conshare
                UserFilter.ANDROID -> u.isAndroidUser
                UserFilter.WEB -> u.web
                UserFilter.FCM_ACTIVE -> u.fcmStatus == FcmStatus.ACTIVE
            }
            val matchesQuery = q.isEmpty() ||
                u.effectiveName.lowercase().contains(q) ||
                u.email.lowercase().contains(q) ||
                u.phone.orEmpty().lowercase().contains(q) ||
                u.city.orEmpty().lowercase().contains(q) ||
                u.uid.lowercase().contains(q)
            matchManager && matchesFilter && matchesQuery
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (state.managedByFilterUid != null) {
            val mgr = state.users.find { it.uid == state.managedByFilterUid }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                color = MovizColors.Sky.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, MovizColors.Sky.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Managed by: ${mgr?.effectiveName ?: state.managedByFilterUid}",
                        color = MovizColors.Sky,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    TextButton(onClick = onClearManagedByFilter) {
                        Text("Clear", color = MovizColors.TextPrimary, fontSize = 12.sp)
                    }
                }
            }
        }

        if (state.pendingChangesCount > 0) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                color = MovizColors.Emerald.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${state.pendingChangesCount} unsynced user edit(s)",
                        color = MovizColors.Emerald,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Button(
                        onClick = onSyncPending,
                        enabled = !state.isSyncingUsers,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MovizColors.Emerald,
                            contentColor = Color(0xFF022C22)
                        ),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text(
                            text = if (state.isSyncingUsers) " Syncing..." else " Sync Pending",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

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
                placeholder = { Text("Search name, email, phone, city...") },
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

            IconButton(
                onClick = {
                    selectionMode = !selectionMode
                    if (!selectionMode) selectedUids = emptySet()
                }
            ) {
                Icon(
                    Icons.Default.CheckBox,
                    contentDescription = "Bulk Select",
                    tint = if (selectionMode) MovizColors.Emerald else MovizColors.TextSecondary
                )
            }

            IconButton(onClick = { showCreateUserDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add User", tint = MovizColors.Emerald)
            }
        }

        if (selectionMode) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = MovizColors.BgElevated,
                border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${selectedUids.size} selected", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                selectedUids = filteredUsers.filter { it.role != "owner" }.map { it.uid }.toSet()
                            }) { Text("Select All", fontSize = 11.sp, color = MovizColors.Emerald) }
                            TextButton(onClick = { selectedUids = emptySet() }) {
                                Text("Clear", fontSize = 11.sp, color = MovizColors.TextSecondary)
                            }
                        }
                    }
                    if (selectedUids.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(onClick = {
                                val map = selectedUids.associateWith { mapOf<String, Any?>("status" to "active") }
                                onQueueBulkUserUpdates(map)
                            }) { Text("Set Active", fontSize = 11.sp) }

                            OutlinedButton(onClick = {
                                val map = selectedUids.associateWith { mapOf<String, Any?>("role" to "vip") }
                                onQueueBulkUserUpdates(map)
                            }) { Text("Set VIP", fontSize = 11.sp) }

                            OutlinedButton(onClick = {
                                val map = selectedUids.associateWith { uid ->
                                    val u = state.users.find { it.uid == uid }
                                    mapOf<String, Any?>(
                                        "status" to "active",
                                        "expiryDate" to ChunkCodec.extendExpiryIso(u?.expiryDate, 1)
                                    )
                                }
                                onQueueBulkUserUpdates(map)
                            }) { Text("+1 Month", fontSize = 11.sp, color = MovizColors.Emerald) }

                            OutlinedButton(
                                onClick = { showBulkDeleteConfirm = true },
                                border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f))
                            ) { Text("Delete (${selectedUids.size})", fontSize = 11.sp, color = MovizColors.Red) }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            UserFilter.entries.forEach { filter ->
                FilterChip(
                    selected = activeFilter == filter,
                    onClick = { activeFilter = filter },
                    label = { Text(filter.label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MovizColors.Emerald.copy(alpha = 0.2f),
                        selectedLabelColor = MovizColors.Emerald,
                        containerColor = MovizColors.BgSurface,
                        labelColor = MovizColors.TextSecondary
                    )
                )
            }
        }

        Text(
            text = "${filteredUsers.size} user(s)",
            color = MovizColors.TextMuted,
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filteredUsers, key = { it.uid }) { user ->
                UserAdminCard(
                    user = user,
                    hasPending = state.pendingUserUpdates.containsKey(user.uid),
                    selectionMode = selectionMode,
                    isSelected = selectedUids.contains(user.uid),
                    onToggleSelect = {
                        if (user.role != "owner") {
                            selectedUids = if (selectedUids.contains(user.uid)) selectedUids - user.uid else selectedUids + user.uid
                        }
                    },
                    onClick = { editingUser = user },
                    onWhatsApp = {
                        val digits = ChunkCodec.standardizePhone(user.phone).removePrefix("+")
                        if (digits.isNotBlank()) {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits")))
                        }
                    },
                    onSendEmail = { onSendStatusEmail(user) },
                    onAssignContent = { assigningUser = user },
                    onDelete = { userToDelete = user }
                )
            }
        }
    }

    editingUser?.let { target ->
        val freshUser = state.users.find { it.uid == target.uid } ?: target
        UserEditDialog(
            user = freshUser,
            onDismiss = { editingUser = null },
            onSaveFields = { fields ->
                onQueueUserUpdate(freshUser.uid, fields)
                editingUser = null
            },
            onToggleWhitelist = { onToggleWhitelist(freshUser) },
            onAdminResetPassword = { newPw, reqReset, clearPw ->
                onAdminResetPassword(freshUser, newPw, reqReset, clearPw)
            },
            onOpenAssignContent = {
                editingUser = null
                assigningUser = freshUser
            }
        )
    }

    assigningUser?.let { target ->
        val freshUser = state.users.find { it.uid == target.uid } ?: target
        GranularAssignContentDialog(
            user = freshUser,
            contentList = state.contentList,
            onDismiss = { assigningUser = null },
            onSave = { ids ->
                onQueueUserUpdate(freshUser.uid, mapOf("assignedContent" to ids))
                assigningUser = null
            }
        )
    }

    if (showCreateUserDialog) {
        CreateManualUserDialog(
            onDismiss = { showCreateUserDialog = false },
            onCreate = { email, name, phone, city, role, status, expiry ->
                onCreateManualUser(email, name, phone, city, role, status, expiry)
                showCreateUserDialog = false
            }
        )
    }

    if (showBulkDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            containerColor = MovizColors.BgSurface,
            title = { Text("Delete ${selectedUids.size} Users?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("This permanently deletes the selected accounts from Firebase Auth & Firestore.", color = MovizColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteUsersBulk(selectedUids.toList())
                        selectedUids = emptySet()
                        selectionMode = false
                        showBulkDeleteConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Delete All") }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    userToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { userToDelete = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Delete User?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Permanently delete ${target.effectiveName} (${target.email})?",
                    color = MovizColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteUser(target.uid)
                        userToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { userToDelete = null }) {
                    Text("Cancel", color = MovizColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun UserAdminCard(
    user: UserProfile,
    hasPending: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onClick: () -> Unit,
    onWhatsApp: () -> Unit,
    onSendEmail: () -> Unit,
    onAssignContent: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = if (selectionMode) onToggleSelect else onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) MovizColors.Emerald.copy(alpha = 0.08f) else MovizColors.BgSurface,
        border = BorderStroke(
            1.dp,
            when {
                isSelected -> MovizColors.Emerald
                hasPending -> MovizColors.Amber.copy(alpha = 0.6f)
                else -> MovizColors.Border
            }
        )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (selectionMode && user.role != "owner") {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onToggleSelect() },
                        colors = CheckboxDefaults.colors(checkedColor = MovizColors.Emerald)
                    )
                }

                if (!user.photoURL.isNullOrBlank()) {
                    AsyncImage(
                        model = user.photoURL,
                        contentDescription = user.effectiveName,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = MovizColors.BgElevated,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = user.effectiveName.firstOrNull()?.uppercase() ?: "?",
                                color = MovizColors.TextSecondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = user.effectiveName,
                            color = MovizColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!user.city.isNullOrBlank()) {
                            Text(text = "(${user.city})", color = MovizColors.TextMuted, fontSize = 12.sp)
                        }
                    }

                    Text(
                        text = if (user.email.endsWith("@moviznow.com")) "${user.phone ?: ""} (Phone)" else user.email.ifBlank { "No Email" },
                        color = MovizColors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.Phone, contentDescription = null, tint = MovizColors.TextMuted, modifier = Modifier.size(12.dp))
                        Text(
                            text = user.phone ?: "No phone",
                            color = MovizColors.TextMuted,
                            fontSize = 12.sp
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = MovizColors.TextMuted, modifier = Modifier.size(12.dp))
                        Text(
                            text = "Active: ${user.lastActive?.take(16)?.replace("T", " ") ?: "Never"}",
                            color = MovizColors.TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusBadge(text = roleLabel(user.role), color = roleColor(user.role))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusBadge(text = user.status.uppercase(), color = statusColor(user.status))
                        Icon(
                            imageVector = if (user.fcmStatus == FcmStatus.ACTIVE) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                            contentDescription = null,
                            tint = when (user.fcmStatus) {
                                FcmStatus.ACTIVE -> MovizColors.Emerald
                                FcmStatus.DISABLED_IN_SETTINGS -> MovizColors.Amber
                                else -> MovizColors.TextMuted
                            },
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (user.web) {
                        StatusBadge(text = "Web", color = MovizColors.Blue) {
                            Icon(Icons.Default.Language, contentDescription = null, tint = MovizColors.Blue, modifier = Modifier.size(10.dp))
                        }
                    }
                    if (user.isAndroidUser) {
                        StatusBadge(text = "Android", color = MovizColors.Emerald) {
                            Icon(Icons.Default.Smartphone, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(10.dp))
                        }
                    }
                    if (user.isWhitelisted) {
                        StatusBadge(text = "Whitelisted", color = MovizColors.Emerald) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(10.dp))
                        }
                    }
                    if (user.conshare) {
                        StatusBadge(text = "ConShare", color = MovizColors.Purple) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = MovizColors.Purple, modifier = Modifier.size(10.dp))
                        }
                    }
                }

                Text(
                    text = user.expiryDate?.take(10) ?: "No Expiry",
                    color = if (user.status == "expired") MovizColors.Red else MovizColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            HorizontalDivider(color = MovizColors.Border)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onWhatsApp, enabled = !user.phone.isNullOrBlank(), modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.Chat, contentDescription = "WhatsApp", tint = MovizColors.Emerald, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onSendEmail, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.Email, contentDescription = "Status Email", tint = MovizColors.Sky, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onAssignContent, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.Movie, contentDescription = "Assign Content", tint = MovizColors.Pink, modifier = Modifier.size(18.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onClick, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MovizColors.TextPrimary, modifier = Modifier.size(18.dp))
                    }
                    if (user.role != "owner") {
                        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserEditDialog(
    user: UserProfile,
    onDismiss: () -> Unit,
    onSaveFields: (Map<String, Any?>) -> Unit,
    onToggleWhitelist: () -> Unit,
    onAdminResetPassword: (String?, Boolean, Boolean) -> Unit,
    onOpenAssignContent: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) } // 0 = Edit, 1 = Security/Password, 2 = Activity/Orders
    var displayName by remember { mutableStateOf(user.displayName) }
    var role by remember { mutableStateOf(user.role) }
    var status by remember { mutableStateOf(user.status) }
    var expiryDate by remember { mutableStateOf(user.expiryDate.orEmpty()) }
    var conshare by remember { mutableStateOf(user.conshare) }
    var isUserManager by remember { mutableStateOf(user.isUserManager) }
    var phone by remember { mutableStateOf(user.phone.orEmpty()) }
    var city by remember { mutableStateOf(user.city.orEmpty()) }

    var tempPassword by remember { mutableStateOf("moviznow123") }
    var requirePwReset by remember { mutableStateOf(user.requirePasswordReset) }

    val roles = listOf("user", "basic", "vip", "selected_content", "trial", "user_manager", "content_manager", "manager", "admin")
    val statuses = listOf("pending", "active", "expired", "suspended")

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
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
                        Text(user.effectiveName, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(user.email.ifBlank { user.uid }, color = MovizColors.TextSecondary, fontSize = 12.sp)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = MovizColors.TextSecondary)
                    }
                }

                TabRow(selectedTabIndex = tab, containerColor = MovizColors.BgElevated, contentColor = MovizColors.Emerald) {
                    listOf("Account", "Password", "Activity").forEachIndexed { idx, lbl ->
                        Tab(selected = tab == idx, onClick = { tab = idx }, text = { Text(lbl, fontSize = 12.sp) })
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .height(440.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (tab) {
                        0 -> {
                            OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                            Text("Role", color = MovizColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                roles.forEach { r ->
                                    FilterChip(selected = role == r, onClick = { role = r }, label = { Text(roleLabel(r), fontSize = 11.sp) })
                                }
                            }

                            Text("Status", color = MovizColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                statuses.forEach { s ->
                                    FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s.uppercase(), fontSize = 11.sp) })
                                }
                            }

                            OutlinedTextField(
                                value = expiryDate,
                                onValueChange = { expiryDate = it },
                                label = { Text("Expiry Date (ISO or Lifetime)") },
                                leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                listOf(1 to "+1M", 3 to "+3M", 6 to "+6M", 12 to "+1Y").forEach { (m, label) ->
                                    OutlinedButton(
                                        onClick = {
                                            expiryDate = ChunkCodec.extendExpiryIso(expiryDate.ifBlank { null }, m)
                                            status = "active"
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) { Text(label, fontSize = 11.sp, color = MovizColors.Emerald) }
                                }
                                OutlinedButton(
                                    onClick = {
                                        expiryDate = "Lifetime"
                                        status = "active"
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) { Text("Lifetime", fontSize = 11.sp, color = MovizColors.Amber) }
                            }

                            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("ConShare Permission", color = MovizColors.TextPrimary, fontSize = 14.sp)
                                Switch(checked = conshare, onCheckedChange = { conshare = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("User Manager Flag", color = MovizColors.TextPrimary, fontSize = 14.sp)
                                Switch(checked = isUserManager, onCheckedChange = { isUserManager = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = onToggleWhitelist, modifier = Modifier.weight(1f)) {
                                    Text(if (user.isWhitelisted) "Remove Whitelist" else "Whitelist Phone", fontSize = 12.sp)
                                }
                                OutlinedButton(onClick = onOpenAssignContent, modifier = Modifier.weight(1f)) {
                                    Text("Assigned (${user.assignedContent.size})", fontSize = 12.sp)
                                }
                            }
                        }

                        1 -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MovizColors.BgElevated,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.Key, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(18.dp))
                                        Text("Admin Password Reset", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    }
                                    Text(
                                        text = "Password Set: ${if (user.hasPassword) "Yes" else "No"} • Force Reset: ${if (user.requirePasswordReset) "Yes" else "No"}",
                                        color = MovizColors.TextSecondary,
                                        fontSize = 12.sp
                                    )
                                    OutlinedTextField(
                                        value = tempPassword,
                                        onValueChange = { tempPassword = it },
                                        label = { Text("New / Temporary Password") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Require password change on login", color = MovizColors.TextSecondary, fontSize = 12.sp)
                                        Switch(checked = requirePwReset, onCheckedChange = { requirePwReset = it })
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onAdminResetPassword(tempPassword, requirePwReset, false) },
                                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Set Password", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                        OutlinedButton(
                                            onClick = { onAdminResetPassword(null, false, true) },
                                            border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f)),
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Clear Password", fontSize = 12.sp, color = MovizColors.Red) }
                                    }
                                }
                            }
                        }

                        2 -> {
                            val mins = (user.timeSpent / 60).coerceAtLeast(0)
                            Text(
                                text = "Sessions: ${user.sessionsCount} • Watch Time: ${mins}m • Device: ${user.deviceModel ?: user.deviceOs ?: "Unknown"}",
                                color = MovizColors.TextSecondary,
                                fontSize = 12.sp
                            )
                            Text("Orders (${user.orders.size})", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            user.orders.take(10).forEach { o ->
                                Text("• #${o.id.takeLast(6)} • Rs ${o.amount.roundToInt()} • ${o.status.uppercase()}", color = MovizColors.TextPrimary, fontSize = 12.sp)
                            }
                            Text("Watch Later: ${user.watchLater.size} • Favorites: ${user.favorites.size}", color = MovizColors.Sky, fontSize = 12.sp)
                            Text("Top Clicks (${user.clickHistory.size})", color = MovizColors.Amber, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            user.clickHistory.take(12).forEach { c ->
                                Text("• ${c.title} (${c.clicks}x)", color = MovizColors.TextSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = MovizColors.TextSecondary)
                    }
                    if (tab == 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val fields = mutableMapOf<String, Any?>(
                                    "displayName" to displayName.trim(),
                                    "role" to role,
                                    "status" to status,
                                    "conshare" to conshare,
                                    "isUserManager" to isUserManager,
                                    "phone" to phone.trim(),
                                    "city" to city.trim(),
                                    "expiryDate" to (expiryDate.trim().ifBlank { "__DELETE_FIELD__" })
                                )
                                onSaveFields(fields)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MovizColors.Emerald,
                                contentColor = Color(0xFF022C22)
                            )
                        ) {
                            Text("Stage Changes", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateManualUserDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, String?, String?, String, String, String?) -> Unit
) {
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("vip") }
    var status by remember { mutableStateOf("active") }
    var expiryDate by remember { mutableStateOf(ChunkCodec.extendExpiryIso(null, 1)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MovizColors.BgSurface,
        title = { Text("Create User Account", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Display Name") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("WhatsApp Phone (e.g. 03001234567)") }, singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email (Optional if phone set)") }, singleLine = true)
                OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City (Optional)") }, singleLine = true)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("vip", "basic", "selected_content", "user", "user_manager").forEach { r ->
                        FilterChip(selected = role == r, onClick = { role = r }, label = { Text(roleLabel(r), fontSize = 11.sp) })
                    }
                }
                OutlinedTextField(value = expiryDate, onValueChange = { expiryDate = it }, label = { Text("Expiry (ISO or Lifetime)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (displayName.isNotBlank() || phone.isNotBlank() || email.isNotBlank()) {
                        onCreate(email, displayName, phone.ifBlank { null }, city.ifBlank { null }, role, status, expiryDate.ifBlank { null })
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
            ) { Text("Create", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
