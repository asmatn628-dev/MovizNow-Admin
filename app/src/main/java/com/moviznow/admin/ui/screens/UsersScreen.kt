package com.moviznow.admin.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.ui.components.MovizCard
import com.moviznow.admin.ui.components.MovizConfirmDialog
import com.moviznow.admin.ui.components.MovizEmptyState
import com.moviznow.admin.ui.components.MovizFilterChip
import com.moviznow.admin.ui.components.MovizSearchBar
import com.moviznow.admin.ui.components.MovizTextField
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.formatDurationSeconds
import com.moviznow.admin.ui.theme.formatShortDate
import com.moviznow.admin.ui.theme.roleColor
import com.moviznow.admin.ui.theme.roleLabel
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.util.Locale

@Composable
fun UsersScreen(
    state: AdminUiState,
    onQueueUserUpdate: (uid: String, fields: Map<String, Any?>) -> Unit,
    onQueueBulkUserUpdates: (Map<String, Map<String, Any?>>) -> Unit,
    onSyncPending: () -> Unit,
    onToggleWhitelist: (UserProfile) -> Unit,
    onLoadWhitelistedPhones: () -> Unit,
    onAddWhitelistPhoneDirect: (String) -> Unit,
    onRemoveWhitelistPhoneDirect: (String) -> Unit,
    onLoadChunkMetaDoc: () -> Unit,
    onSaveChunkMetaDoc: (Map<String, Any?>, Set<String>) -> Unit,
    onDeleteUser: (String) -> Unit,
    onDeleteUsersBulk: (List<String>) -> Unit,
    onCreateManualUser: (
        email: String,
        displayName: String,
        phone: String?,
        city: String?,
        role: String,
        status: String,
        expiryDate: String?
    ) -> Unit,
    onAdminResetPassword: (
        user: UserProfile,
        newPassword: String?,
        requirePasswordReset: Boolean,
        clearPassword: Boolean
    ) -> Unit,
    onSendStatusEmail: (UserProfile) -> Unit,
    onSendMembershipUpdateEmail: (UserProfile, newRole: String, newStatus: String, newExpiryDate: String?) -> Unit,
    onClearManagedByFilter: () -> Unit
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var roleFilter by remember { mutableStateOf("all") }
    var statusFilter by remember { mutableStateOf("all") }
    var platformFilter by remember { mutableStateOf("all") }
    var extraFilter by remember { mutableStateOf("all") } // all | expiring_soon | whitelisted | pending_changes
    var sortBy by remember { mutableStateOf("lastActive") } // lastActive | sessions | timeSpent | name | created

    var selectionMode by remember { mutableStateOf(false) }
    var selectedUids by remember { mutableStateOf(setOf<String>()) }

    var detailUser by remember { mutableStateOf<UserProfile?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showWhitelistDialog by remember { mutableStateOf(false) }
    var showChunkMetaDialog by remember { mutableStateOf(false) }
    var confirmBulkDelete by remember { mutableStateOf(false) }

    val managers = remember(state.users) {
        state.users.filter { it.isUserManager || it.role == "user_manager" || it.role == "manager" }
    }

    val filtered = remember(
        state.users,
        state.managedByFilterUid,
        state.pendingUserUpdates,
        search,
        roleFilter,
        statusFilter,
        platformFilter,
        extraFilter,
        sortBy
    ) {
        val q = search.trim().lowercase(Locale.US)
        state.users.filter { u ->
            val okMgr = state.managedByFilterUid == null || u.managedBy == state.managedByFilterUid
            val okRole = roleFilter == "all" || u.role == roleFilter
            val okStatus = statusFilter == "all" || u.status == statusFilter
            val okPlatform = when (platformFilter) {
                "android" -> u.isAndroidUser
                "web" -> u.web && !u.isAndroidUser
                else -> true
            }
            val okExtra = when (extraFilter) {
                "expiring_soon" -> u.status == "active" && (ChunkCodec.daysUntilExpiry(u.expiryDate) ?: 99) in 0..5
                "whitelisted" -> u.isWhitelisted
                "pending_changes" -> state.pendingUserUpdates.containsKey(u.uid)
                else -> true
            }
            val okSearch = q.isEmpty() ||
                u.effectiveName.lowercase(Locale.US).contains(q) ||
                u.email.lowercase(Locale.US).contains(q) ||
                u.phone.orEmpty().lowercase(Locale.US).contains(q) ||
                u.city.orEmpty().lowercase(Locale.US).contains(q) ||
                u.uid.lowercase(Locale.US).contains(q)
            okMgr && okRole && okStatus && okPlatform && okExtra && okSearch
        }.let { list ->
            when (sortBy) {
                "sessions" -> list.sortedByDescending { it.sessionsCount }
                "timeSpent" -> list.sortedByDescending { it.timeSpent }
                "name" -> list.sortedBy { it.effectiveName.lowercase(Locale.US) }
                "created" -> list.sortedByDescending { it.createdAt }
                else -> list.sortedByDescending { it.lastActive ?: "" }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (state.managedByFilterUid != null) {
            val mgrName = state.users.find { it.uid == state.managedByFilterUid }?.effectiveName ?: state.managedByFilterUid
            item {
                MovizCard(borderColor = MovizColors.Cyan.copy(alpha = 0.5f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Filtered by Manager: $mgrName", color = MovizColors.Cyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        OutlinedButton(onClick = onClearManagedByFilter) {
                            Text("Show All", color = MovizColors.Cyan, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        if (state.pendingChangesCount > 0) {
            item {
                MovizCard(borderColor = MovizColors.Amber.copy(alpha = 0.55f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${state.pendingChangesCount} user change(s) staged locally",
                            color = MovizColors.Amber,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Button(
                            onClick = onSyncPending,
                            enabled = !state.isSyncingUsers,
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Amber, contentColor = Color.Black),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(if (state.isSyncingUsers) "Syncing..." else "Sync Now", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Button(
                        onClick = { showCreateDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Add User", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                item {
                    OutlinedButton(
                        onClick = {
                            onLoadWhitelistedPhones()
                            showWhitelistDialog = true
                        },
                        border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Whitelist", color = MovizColors.Emerald, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                item {
                    OutlinedButton(
                        onClick = {
                            onLoadChunkMetaDoc()
                            showChunkMetaDialog = true
                        },
                        border = BorderStroke(1.dp, MovizColors.Sky.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.CleaningServices, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("ChunkMeta", color = MovizColors.Sky, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                item {
                    OutlinedButton(
                        onClick = {
                            selectionMode = !selectionMode
                            if (!selectionMode) selectedUids = emptySet()
                        },
                        border = BorderStroke(1.dp, if (selectionMode) MovizColors.Purple else MovizColors.BorderMuted),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.SelectAll, contentDescription = null, tint = if (selectionMode) MovizColors.Purple else MovizColors.TextSecondary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(if (selectionMode) "Done (${selectedUids.size})" else "Select", color = if (selectionMode) MovizColors.Purple else MovizColors.TextPrimary, fontSize = 12.sp)
                    }
                }
            }
        }

        if (selectionMode && selectedUids.isNotEmpty()) {
            item {
                MovizCard(borderColor = MovizColors.Purple.copy(alpha = 0.5f)) {
                    Text("${selectedUids.size} user(s) selected", color = MovizColors.Purple, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            OutlinedButton(onClick = {
                                selectedUids = filtered.map { it.uid }.toSet()
                            }) { Text("Select Visible", fontSize = 11.sp, color = MovizColors.TextPrimary) }
                        }
                        item {
                            OutlinedButton(onClick = {
                                val map = selectedUids.associateWith { mapOf<String, Any?>("role" to "vip", "status" to "active") }
                                onQueueBulkUserUpdates(map)
                            }) { Text("Set VIP", fontSize = 11.sp, color = MovizColors.Amber) }
                        }
                        item {
                            OutlinedButton(onClick = {
                                val map = selectedUids.associateWith { uid ->
                                    val u = state.users.find { it.uid == uid }
                                    mapOf<String, Any?>("status" to "active", "expiryDate" to ChunkCodec.extendExpiryIso(u?.expiryDate, 1))
                                }
                                onQueueBulkUserUpdates(map)
                            }) { Text("+1 Mo", fontSize = 11.sp, color = MovizColors.Emerald) }
                        }
                        item {
                            OutlinedButton(onClick = {
                                val map = selectedUids.associateWith { mapOf<String, Any?>("status" to "expired") }
                                onQueueBulkUserUpdates(map)
                            }) { Text("Expire", fontSize = 11.sp, color = MovizColors.Red) }
                        }
                        item {
                            Button(
                                onClick = { confirmBulkDelete = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red, contentColor = Color.White)
                            ) { Text("Delete", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }

        item {
            MovizSearchBar(search, { search = it }, placeholder = "Search name, email, phone, city, UID...")
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("all" to "All (${state.users.size})", "active" to "Active", "expired" to "Expired", "pending" to "Pending", "suspended" to "Suspended")
                        .forEach { (k, lbl) ->
                            item { MovizFilterChip(statusFilter == k, lbl, { statusFilter = k }, if (k == "all") MovizColors.Emerald else statusColor(k)) }
                        }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("all", "vip", "basic", "trial", "selected_content", "user", "content_manager", "user_manager", "manager", "admin", "owner")
                        .forEach { r ->
                            item { MovizFilterChip(roleFilter == r, if (r == "all") "All Roles" else roleLabel(r), { roleFilter = r }, if (r == "all") MovizColors.Sky else roleColor(r)) }
                        }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item { MovizFilterChip(platformFilter == "all", "All Platforms", { platformFilter = "all" }) }
                    item { MovizFilterChip(platformFilter == "android", "Android", { platformFilter = "android" }, MovizColors.Sky) }
                    item { MovizFilterChip(platformFilter == "web", "Web", { platformFilter = "web" }, MovizColors.Purple) }
                    item { MovizFilterChip(extraFilter == "expiring_soon", "Expiring <=5d (${state.expiringSoonUsersCount})", { extraFilter = if (extraFilter == "expiring_soon") "all" else "expiring_soon" }, MovizColors.Amber) }
                    item { MovizFilterChip(extraFilter == "whitelisted", "Whitelisted", { extraFilter = if (extraFilter == "whitelisted") "all" else "whitelisted" }, MovizColors.Emerald) }
                    item { MovizFilterChip(extraFilter == "pending_changes", "Staged (${state.pendingChangesCount})", { extraFilter = if (extraFilter == "pending_changes") "all" else "pending_changes" }, MovizColors.Amber) }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("lastActive" to "Sort: Last Active", "sessions" to "Sessions", "timeSpent" to "Time Spent", "name" to "Name", "created" to "Newest")
                        .forEach { (k, lbl) ->
                            item { MovizFilterChip(sortBy == k, lbl, { sortBy = k }, MovizColors.Indigo) }
                        }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                MovizEmptyState(
                    icon = Icons.Default.People,
                    title = "No matching users",
                    subtitle = "Adjust filters or search criteria above."
                )
            }
        } else {
            items(filtered, key = { it.uid }) { user ->
                val isStaged = state.pendingUserUpdates.containsKey(user.uid)
                val isSelected = selectedUids.contains(user.uid)
                val daysLeft = ChunkCodec.daysUntilExpiry(user.expiryDate)

                MovizCard(
                    borderColor = when {
                        isSelected -> MovizColors.Purple.copy(alpha = 0.7f)
                        isStaged -> MovizColors.Amber.copy(alpha = 0.55f)
                        else -> MovizColors.Border
                    },
                    onClick = {
                        if (selectionMode) {
                            selectedUids = if (isSelected) selectedUids - user.uid else selectedUids + user.uid
                        } else {
                            detailUser = user
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (selectionMode) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { checked ->
                                    selectedUids = if (checked) selectedUids + user.uid else selectedUids - user.uid
                                },
                                colors = CheckboxDefaults.colors(checkedColor = MovizColors.Purple)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    user.effectiveName,
                                    color = MovizColors.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                StatusBadge(roleLabel(user.role), roleColor(user.role))
                                StatusBadge(user.status.uppercase(), statusColor(user.status))
                                if (user.isWhitelisted) {
                                    StatusBadge("WL", MovizColors.Emerald)
                                }
                            }
                            Text(
                                listOfNotNull(
                                    user.email.takeIf { it.isNotBlank() && !it.endsWith("@moviznow.com") },
                                    user.phone?.takeIf { it.isNotBlank() },
                                    user.city?.takeIf { it.isNotBlank() }
                                ).joinToString(" • ").ifBlank { user.uid },
                                color = MovizColors.TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "Exp: ${formatShortDate(user.expiryDate)}" +
                                        (daysLeft?.let { if (it in 0..5) " (${it}d left!)" else "" }.orEmpty()),
                                    color = if (daysLeft != null && daysLeft in 0..5) MovizColors.Amber else MovizColors.TextMuted,
                                    fontSize = 11.sp,
                                    fontWeight = if (daysLeft != null && daysLeft in 0..5) FontWeight.Bold else FontWeight.Normal
                                )
                                Text("• ${user.sessionsCount} sess • ${formatDurationSeconds(user.timeSpent)}", color = MovizColors.TextMuted, fontSize = 11.sp)
                            }
                        }
                        Icon(
                            imageVector = if (user.isAndroidUser) Icons.Default.Android else Icons.Default.Language,
                            contentDescription = null,
                            tint = if (user.isAndroidUser) MovizColors.Sky else MovizColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    detailUser?.let { selected ->
        val freshUser = state.users.find { it.uid == selected.uid } ?: selected
        UserDetailDialog(
            user = freshUser,
            managers = managers,
            onDismiss = { detailUser = null },
            onQueueUpdate = { fields -> onQueueUserUpdate(freshUser.uid, fields) },
            onToggleWhitelist = { onToggleWhitelist(freshUser) },
            onAdminResetPassword = { newPass, reqReset, clearPass ->
                onAdminResetPassword(freshUser, newPass, reqReset, clearPass)
            },
            onSendStatusEmail = { onSendStatusEmail(freshUser) },
            onSendMembershipUpdateEmail = { nr, ns, ne -> onSendMembershipUpdateEmail(freshUser, nr, ns, ne) },
            onOpenWhatsApp = { phone ->
                val clean = ChunkCodec.standardizePhone(phone).removePrefix("+")
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$clean"))
                runCatching { context.startActivity(intent) }
            },
            onDelete = {
                onDeleteUser(freshUser.uid)
                detailUser = null
            }
        )
    }

    if (showCreateDialog) {
        CreateUserDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { email, name, phone, city, role, status, exp ->
                onCreateManualUser(email, name, phone, city, role, status, exp)
                showCreateDialog = false
            }
        )
    }

    if (showWhitelistDialog) {
        WhitelistManagerDialog(
            entries = state.whitelistedPhoneEntries,
            isLoading = state.isLoadingWhitelist,
            onAdd = onAddWhitelistPhoneDirect,
            onRemove = onRemoveWhitelistPhoneDirect,
            onDismiss = { showWhitelistDialog = false }
        )
    }

    if (showChunkMetaDialog) {
        ChunkMetaInspectorDialog(
            doc = state.chunkMetaDoc,
            isLoading = state.isLoadingChunkMeta,
            onSave = onSaveChunkMetaDoc,
            onDismiss = { showChunkMetaDialog = false }
        )
    }

    if (confirmBulkDelete) {
        MovizConfirmDialog(
            title = "Delete ${selectedUids.size} User(s)?",
            message = "Permanently delete the selected accounts from Firestore & Firebase Auth?",
            confirmLabel = "Delete All",
            onConfirm = {
                onDeleteUsersBulk(selectedUids.toList())
                selectedUids = emptySet()
                selectionMode = false
            },
            onDismiss = { confirmBulkDelete = false }
        )
    }
}

@Composable
private fun UserDetailDialog(
    user: UserProfile,
    managers: List<UserProfile>,
    onDismiss: () -> Unit,
    onQueueUpdate: (Map<String, Any?>) -> Unit,
    onToggleWhitelist: () -> Unit,
    onAdminResetPassword: (String?, Boolean, Boolean) -> Unit,
    onSendStatusEmail: () -> Unit,
    onSendMembershipUpdateEmail: (String, String, String?) -> Unit,
    onOpenWhatsApp: (String) -> Unit,
    onDelete: () -> Unit
) {
    var tab by remember { mutableStateOf("controls") } // controls | history | raw
    var displayName by remember(user) { mutableStateOf(user.displayName) }
    var phone by remember(user) { mutableStateOf(user.phone.orEmpty()) }
    var city by remember(user) { mutableStateOf(user.city.orEmpty()) }
    var role by remember(user) { mutableStateOf(user.role) }
    var status by remember(user) { mutableStateOf(user.status) }
    var expiryDate by remember(user) { mutableStateOf(user.expiryDate.orEmpty()) }
    var conshare by remember(user) { mutableStateOf(user.conshare) }
    var managedBy by remember(user) { mutableStateOf(user.managedBy.orEmpty()) }

    var showPassDialog by remember { mutableStateOf(false) }
    var showEmailConfirm by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MovizColors.BgSurface,
        title = {
            Column {
                Text(user.effectiveName, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(user.uid, color = MovizColors.TextMuted, fontSize = 10.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item { MovizFilterChip(tab == "controls", "Controls", { tab = "controls" }) }
                    item { MovizFilterChip(tab == "history", "Clicks (${user.clickHistory.size})", { tab = "history" }, MovizColors.Sky) }
                    item { MovizFilterChip(tab == "raw", "All Fields (${user.rawFields.size})", { tab = "raw" }, MovizColors.Purple) }
                }

                LazyColumn(modifier = Modifier.height(370.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (tab) {
                        "controls" -> {
                            item { MovizTextField(displayName, { displayName = it }, "Display Name") }
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MovizTextField(phone, { phone = it }, "WhatsApp / Phone", modifier = Modifier.weight(1f))
                                    if (phone.isNotBlank()) {
                                        IconButton(onClick = { onOpenWhatsApp(phone) }) {
                                            Icon(Icons.Default.Phone, contentDescription = "WhatsApp", tint = MovizColors.Emerald)
                                        }
                                    }
                                }
                            }
                            item { MovizTextField(city, { city = it }, "City") }
                            item {
                                Text("Role", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("user", "vip", "basic", "trial", "selected_content", "content_manager", "user_manager", "manager", "admin")
                                        .forEach { r ->
                                            item { MovizFilterChip(role == r, roleLabel(r), { role = r }, roleColor(r)) }
                                        }
                                }
                            }
                            item {
                                Text("Status", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("active", "expired", "pending", "suspended").forEach { st ->
                                        item { MovizFilterChip(status == st, st.uppercase(), { status = st }, statusColor(st)) }
                                    }
                                }
                            }
                            item {
                                MovizTextField(expiryDate, { expiryDate = it }, "Expiry Date (ISO or Lifetime)")
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("+1m" to 1, "+3m" to 3, "+1y" to 12).forEach { (lbl, mo) ->
                                        OutlinedButton(
                                            onClick = {
                                                expiryDate = ChunkCodec.extendExpiryIso(expiryDate.ifBlank { null }, mo)
                                                status = "active"
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                        ) { Text(lbl, fontSize = 11.sp, color = MovizColors.Emerald) }
                                    }
                                    OutlinedButton(
                                        onClick = { expiryDate = "Lifetime"; status = "active" },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) { Text("Lifetime", fontSize = 11.sp, color = MovizColors.Purple) }
                                }
                            }
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Conshare (Allow Sharing)", color = MovizColors.TextPrimary, fontSize = 12.sp)
                                    Switch(
                                        checked = conshare,
                                        onCheckedChange = { conshare = it },
                                        colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald)
                                    )
                                }
                            }
                            if (managers.isNotEmpty()) {
                                item {
                                    Text("Managed By", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        item { MovizFilterChip(managedBy.isBlank(), "None", { managedBy = "" }) }
                                        managers.forEach { mgr ->
                                            item { MovizFilterChip(managedBy == mgr.uid, mgr.effectiveName, { managedBy = mgr.uid }, MovizColors.Cyan) }
                                        }
                                    }
                                }
                            }
                            item {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = onToggleWhitelist, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.Shield, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.size(4.dp))
                                        Text(if (user.isWhitelisted) "Unwhitelist" else "Whitelist", fontSize = 11.sp, color = MovizColors.Emerald)
                                    }
                                    OutlinedButton(onClick = { showPassDialog = true }, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.LockReset, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.size(4.dp))
                                        Text("Password", fontSize = 11.sp, color = MovizColors.Sky)
                                    }
                                }
                            }
                            item {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { showEmailConfirm = true }, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.Email, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.size(4.dp))
                                        Text("Notify Update", fontSize = 11.sp, color = MovizColors.Amber)
                                    }
                                    OutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.size(4.dp))
                                        Text("Delete", fontSize = 11.sp, color = MovizColors.Red)
                                    }
                                }
                            }
                        }

                        "history" -> {
                            if (user.clickHistory.isEmpty()) {
                                item { Text("No click history recorded.", color = MovizColors.TextMuted, fontSize = 12.sp) }
                            } else {
                                items(user.clickHistory.sortedByDescending { it.clicks }) { ch ->
                                    Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(ch.title, color = MovizColors.TextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                            StatusBadge("${ch.clicks}x", MovizColors.Sky)
                                        }
                                    }
                                }
                            }
                        }

                        "raw" -> {
                            val entries = user.rawFields.entries.sortedBy { it.key }
                            items(entries) { (k, v) ->
                                Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                                        Text(k, color = MovizColors.Emerald, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Text(v?.toString() ?: "null", color = MovizColors.TextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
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
                onClick = {
                    val fields = buildMap<String, Any?> {
                        put("displayName", displayName.trim())
                        put("phone", phone.trim().ifBlank { null })
                        put("city", city.trim().ifBlank { null })
                        put("role", role)
                        put("status", status)
                        put("conshare", conshare)
                        put("expiryDate", expiryDate.trim().ifBlank { "__DELETE_FIELD__" })
                        put("managedBy", managedBy.trim().ifBlank { "__DELETE_FIELD__" })
                        put("isUserManager", role == "user_manager" || role == "manager")
                    }
                    onQueueUpdate(fields)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black)
            ) { Text("Stage Update", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Close", color = MovizColors.TextSecondary) }
        }
    )

    if (showPassDialog) {
        var newPass by remember { mutableStateOf("") }
        var requireReset by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showPassDialog = false },
            containerColor = MovizColors.BgSurface,
            title = { Text("Manage Password", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MovizTextField(newPass, { newPass = it }, "New Password (min 6 chars)")
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Checkbox(checked = requireReset, onCheckedChange = { requireReset = it })
                        Text("Force password reset on next login", color = MovizColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPass.length >= 6) {
                            onAdminResetPassword(newPass, requireReset, false)
                            showPassDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black)
                ) { Text("Set Password", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = {
                        onAdminResetPassword(null, false, true)
                        showPassDialog = false
                    }) { Text("Clear Pass", color = MovizColors.Red) }
                    OutlinedButton(onClick = { showPassDialog = false }) { Text("Cancel", color = MovizColors.TextSecondary) }
                }
            }
        )
    }

    if (showEmailConfirm) {
        AlertDialog(
            onDismissRequest = { showEmailConfirm = false },
            containerColor = MovizColors.BgSurface,
            title = { Text("Send Membership Notification?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Send email/push alert to ${user.effectiveName} with role ${roleLabel(role)}, status $status, expiry ${formatShortDate(expiryDate.ifBlank { null })}?",
                    color = MovizColors.TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSendMembershipUpdateEmail(role, status, expiryDate.ifBlank { null })
                        showEmailConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Amber, contentColor = Color.Black)
                ) { Text("Send Update Alert", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = {
                        onSendStatusEmail()
                        showEmailConfirm = false
                    }) { Text("Status Email", color = MovizColors.Sky) }
                    OutlinedButton(onClick = { showEmailConfirm = false }) { Text("Cancel", color = MovizColors.TextSecondary) }
                }
            }
        )
    }

    if (confirmDelete) {
        MovizConfirmDialog(
            title = "Delete ${user.effectiveName}?",
            message = "Permanently delete this user profile and Firebase Auth account?",
            confirmLabel = "Delete",
            onConfirm = onDelete,
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
private fun CreateUserDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, String?, String?, String, String, String?) -> Unit
) {
    var email by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("vip") }
    var status by remember { mutableStateOf("active") }
    var expiry by remember { mutableStateOf(ChunkCodec.extendExpiryIso(null, 1)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MovizColors.BgSurface,
        title = { Text("Create User Record", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { MovizTextField(name, { name = it }, "Full Name") }
                item { MovizTextField(email, { email = it }, "Email (optional if phone set)") }
                item { MovizTextField(phone, { phone = it }, "WhatsApp Phone") }
                item { MovizTextField(city, { city = it }, "City") }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("vip", "basic", "selected_content", "trial", "user_manager", "content_manager").forEach { r ->
                            item { MovizFilterChip(role == r, roleLabel(r), { role = r }, roleColor(r)) }
                        }
                    }
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("active", "pending", "expired").forEach { st ->
                            item { MovizFilterChip(status == st, st.uppercase(), { status = st }, statusColor(st)) }
                        }
                    }
                }
                item { MovizTextField(expiry, { expiry = it }, "Expiry Date (ISO or Lifetime)") }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (email.isNotBlank() || phone.isNotBlank()) {
                        onCreate(email, name, phone.ifBlank { null }, city.ifBlank { null }, role, status, expiry.ifBlank { null })
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black)
            ) { Text("Create", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) } }
    )
}

@Composable
private fun WhitelistManagerDialog(
    entries: List<com.moviznow.admin.data.model.WhitelistedPhoneEntry>,
    isLoading: Boolean,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var phoneInput by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }

    val visible = remember(entries, search) {
        val q = search.trim().lowercase(Locale.US)
        if (q.isEmpty()) entries else entries.filter {
            it.standardizedPhone.lowercase(Locale.US).contains(q) ||
                it.rawEntry.lowercase(Locale.US).contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MovizColors.BgSurface,
        title = { Text("Phone Whitelist (${entries.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MovizTextField(phoneInput, { phoneInput = it }, "Add Phone (03xx... / +92...)", modifier = Modifier.weight(1f))
                    Button(
                        onClick = {
                            if (phoneInput.isNotBlank()) {
                                onAdd(phoneInput)
                                phoneInput = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black)
                    ) { Text("Add", fontWeight = FontWeight.Bold) }
                }
                MovizSearchBar(search, { search = it }, placeholder = "Filter whitelisted phones...")
                if (isLoading) {
                    CircularProgressIndicator(color = MovizColors.Emerald, modifier = Modifier.size(22.dp))
                }
                LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(visible, key = { it.standardizedPhone }) { e ->
                        Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(e.standardizedPhone, color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    if (!e.linkedUid.isNullOrBlank()) {
                                        Text("UID: ${e.linkedUid}", color = MovizColors.TextMuted, fontSize = 10.sp)
                                    }
                                }
                                IconButton(onClick = { onRemove(e.standardizedPhone) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove", tint = MovizColors.Red, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { OutlinedButton(onClick = onDismiss) { Text("Close", color = MovizColors.TextPrimary) } }
    )
}

@Composable
private fun ChunkMetaInspectorDialog(
    doc: Map<String, Any?>,
    isLoading: Boolean,
    onSave: (Map<String, Any?>, Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var workingMap by remember(doc) { mutableStateOf(doc.toMutableMap()) }
    var deletedKeys by remember(doc) { mutableStateOf(setOf<String>()) }
    var editingKey by remember { mutableStateOf<String?>(null) }
    var editingVal by remember { mutableStateOf("") }

    LaunchedEffect(doc) {
        workingMap = doc.toMutableMap()
        deletedKeys = emptySet()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MovizColors.BgSurface,
        title = { Text("chunk_meta/versions Inspector", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            val keysToDelete = workingMap.keys.filter { it.startsWith("users.") || it.contains("dup", true) }
                            keysToDelete.forEach { workingMap.remove(it) }
                            deletedKeys = deletedKeys + keysToDelete
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) { Text("Clean Dot/Dup Keys", fontSize = 11.sp, color = MovizColors.Amber) }
                    if (isLoading) {
                        CircularProgressIndicator(color = MovizColors.Emerald, modifier = Modifier.size(20.dp))
                    }
                }
                LazyColumn(modifier = Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(workingMap.keys.sorted().toList()) { key ->
                        val v = workingMap[key]
                        Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(key, color = MovizColors.Emerald, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text(v?.toString() ?: "null", color = MovizColors.TextSecondary, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = {
                                    editingKey = key
                                    editingVal = v?.toString().orEmpty()
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(16.dp))
                                }
                                IconButton(onClick = {
                                    workingMap = workingMap.toMutableMap().apply { remove(key) }
                                    deletedKeys = deletedKeys + key
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(workingMap, deletedKeys)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black)
            ) { Text("Save to Firestore", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Close", color = MovizColors.TextSecondary) } }
    )

    editingKey?.let { key ->
        AlertDialog(
            onDismissRequest = { editingKey = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Edit $key", color = MovizColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold) },
            text = {
                MovizTextField(editingVal, { editingVal = it }, "Value", singleLine = false)
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed: Any = editingVal.toLongOrNull() ?: editingVal
                        workingMap = workingMap.toMutableMap().apply { put(key, parsed) }
                        editingKey = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black)
                ) { Text("Apply") }
            },
            dismissButton = { OutlinedButton(onClick = { editingKey = null }) { Text("Cancel") } }
        )
    }
}
