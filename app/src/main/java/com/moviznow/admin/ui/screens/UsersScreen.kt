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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Storage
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.FcmStatus
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.ui.components.AdminPasswordResetModal
import com.moviznow.admin.ui.components.ChunkMetaDocModal
import com.moviznow.admin.ui.components.CreateOrEditUserModal
import com.moviznow.admin.ui.components.GoogleContactsCompareModal
import com.moviznow.admin.ui.components.GranularAssignContentModal
import com.moviznow.admin.ui.components.MergeTwoUsersDialog
import com.moviznow.admin.ui.components.PhoneWhitelistManagerModal
import com.moviznow.admin.ui.components.SendEmailConfirmModal
import com.moviznow.admin.ui.components.UserDataFieldsViewModal
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.roleColor
import com.moviznow.admin.ui.theme.roleLabel
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminUiState

private enum class UserFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    PENDING("Pending"),
    EXPIRED("Expired"),
    SUSPENDED("Suspended"),
    VIP("VIP"),
    BASIC("Basic"),
    SELECTED("Selected"),
    TRIAL("Trial"),
    MANAGERS("Managers"),
    WHITELISTED("Whitelisted"),
    CONSHARE("ConShare"),
    ANDROID("Android"),
    WEB("Web"),
    FCM_ACTIVE("FCM Active"),
    NO_EMAIL("No Email"),
    DELETED("Deleted")
}

private enum class UserSort(val label: String) {
    CREATED("Created"),
    LAST_ACTIVE("Last Active"),
    EXPIRY("Expiry"),
    NAME("Name A-Z")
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
    onCreateManualUser: (String, String, String?, String?, String, String, String?, Boolean) -> Unit,
    onAdminResetPassword: (UserProfile, String?, Boolean, Boolean) -> Unit,
    onSendStatusEmail: (UserProfile) -> Unit,
    onClearManagedByFilter: () -> Unit,
    onSaveRawField: (String, String, Any?) -> Unit,
    onDeleteRawField: (String, String) -> Unit,
    onCheckFcmRegistry: (String) -> Unit,
    onMergeTwoUsers: (String, String) -> Unit,
    onLoadWhitelist: () -> Unit,
    onAddWhitelistEntry: (String, String?) -> Unit,
    onRemoveWhitelistEntry: (String) -> Unit,
    onLoadChunkMeta: () -> Unit,
    onCleanChunkMeta: () -> Unit,
    onDeleteChunkMetaKey: (String) -> Unit,
    onSaveManualContactsToken: (String, String) -> Unit,
    onRefreshContactsServerToken: () -> Unit,
    onDisconnectContacts: () -> Unit,
    onCompareContacts: () -> Unit,
    onToggleContactSelection: (String) -> Unit,
    onSyncSelectedContacts: () -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(UserFilter.ALL) }
    var activeSort by remember { mutableStateOf(UserSort.CREATED) }

    // Modal states
    var modalEditUser by remember { mutableStateOf<UserProfile?>(null) }
    var showCreateUserModal by remember { mutableStateOf(false) }
    var rawFieldsUser by remember { mutableStateOf<UserProfile?>(null) }
    var passwordResetUser by remember { mutableStateOf<UserProfile?>(null) }
    var sendEmailUser by remember { mutableStateOf<UserProfile?>(null) }
    var assigningUser by remember { mutableStateOf<UserProfile?>(null) }
    var userToDelete by remember { mutableStateOf<UserProfile?>(null) }

    var showWhitelistModal by remember { mutableStateOf(false) }
    var showGoogleContactsModal by remember { mutableStateOf(false) }
    var showChunkMetaModal by remember { mutableStateOf(false) }
    var showMergeUsersModal by remember { mutableStateOf(false) }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedUids by remember { mutableStateOf(setOf<String>()) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }

    val filteredUsers = remember(state.users, searchQuery, activeFilter, activeSort, state.managedByFilterUid) {
        val q = searchQuery.trim().lowercase()
        val list = state.users.filter { u ->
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
                UserFilter.TRIAL -> u.role == "trial" || u.trialUsed
                UserFilter.MANAGERS -> u.isUserManager || u.role == "user_manager" || u.role == "manager"
                UserFilter.WHITELISTED -> u.isWhitelisted
                UserFilter.CONSHARE -> u.conshare
                UserFilter.ANDROID -> u.isAndroidUser
                UserFilter.WEB -> u.web
                UserFilter.FCM_ACTIVE -> u.fcmStatus == FcmStatus.ACTIVE
                UserFilter.NO_EMAIL -> u.email.isBlank() || u.email.endsWith("@moviznow.com")
                UserFilter.DELETED -> u.status == "deleted"
            }
            val matchesQuery = q.isEmpty() ||
                u.effectiveName.lowercase().contains(q) ||
                u.email.lowercase().contains(q) ||
                u.phone.orEmpty().lowercase().contains(q) ||
                u.city.orEmpty().lowercase().contains(q) ||
                u.uid.lowercase().contains(q)
            matchManager && matchesFilter && matchesQuery
        }
        when (activeSort) {
            UserSort.CREATED -> list.sortedByDescending { it.createdAt }
            UserSort.LAST_ACTIVE -> list.sortedByDescending { it.lastActive.orEmpty() }
            UserSort.EXPIRY -> list.sortedBy { it.expiryDate ?: "9999" }
            UserSort.NAME -> list.sortedBy { it.effectiveName.lowercase() }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Web-Parity Admin User Tools Toolbar
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { showCreateUserModal = true },
                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" Create User", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = {
                    onLoadWhitelist()
                    showWhitelistModal = true
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(15.dp))
                Text(" Whitelist (${state.whitelistEntries.size})", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = { showGoogleContactsModal = true },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.Contacts, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(15.dp))
                Text(" Google Contacts", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = { showMergeUsersModal = true },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.MergeType, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(15.dp))
                Text(" Merge 2 Users", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = {
                    onLoadChunkMeta()
                    showChunkMetaModal = true
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.Storage, contentDescription = null, tint = MovizColors.Purple, modifier = Modifier.size(15.dp))
                Text(" ChunkMeta", fontSize = 12.sp)
            }
        }

        if (state.managedByFilterUid != null) {
            val mgr = state.users.find { it.uid == state.managedByFilterUid }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = MovizColors.Sky.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, MovizColors.Sky.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = MovizColors.Emerald.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search name, email, phone, city, UID...") },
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
                                onQueueBulkUserUpdates(selectedUids.associateWith { mapOf<String, Any?>("role" to "basic") })
                            }) { Text("Set Basic", fontSize = 11.sp) }

                            OutlinedButton(onClick = {
                                onQueueBulkUserUpdates(selectedUids.associateWith { mapOf<String, Any?>("role" to "vip") })
                            }) { Text("Set VIP", fontSize = 11.sp, color = MovizColors.Amber) }

                            OutlinedButton(onClick = {
                                onQueueBulkUserUpdates(selectedUids.associateWith { mapOf<String, Any?>("status" to "active") })
                            }) { Text("Set Active", fontSize = 11.sp, color = MovizColors.Emerald) }

                            OutlinedButton(onClick = {
                                onQueueBulkUserUpdates(selectedUids.associateWith { mapOf<String, Any?>("status" to "suspended") })
                            }) { Text("Suspend", fontSize = 11.sp, color = MovizColors.Red) }

                            OutlinedButton(onClick = {
                                val map = selectedUids.associateWith { uid ->
                                    val u = state.users.find { it.uid == uid }
                                    mapOf<String, Any?>(
                                        "status" to "active",
                                        "expiryDate" to ChunkCodec.addDaysToExpiryIso(u?.expiryDate, 7)
                                    )
                                }
                                onQueueBulkUserUpdates(map)
                            }) { Text("+7d", fontSize = 11.sp, color = MovizColors.Sky) }

                            OutlinedButton(onClick = {
                                val map = selectedUids.associateWith { uid ->
                                    val u = state.users.find { it.uid == uid }
                                    mapOf<String, Any?>(
                                        "status" to "active",
                                        "expiryDate" to ChunkCodec.extendExpiryIso(u?.expiryDate, 1)
                                    )
                                }
                                onQueueBulkUserUpdates(map)
                            }) { Text("+1M", fontSize = 11.sp, color = MovizColors.Emerald) }

                            OutlinedButton(
                                onClick = { showBulkDeleteConfirm = true },
                                border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f))
                            ) { Text("Delete (${selectedUids.size})", fontSize = 11.sp, color = MovizColors.Red) }
                        }
                    }
                }
            }
        }

        // Filter Chips
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            UserFilter.entries.forEach { filter ->
                FilterChip(
                    selected = activeFilter == filter,
                    onClick = { activeFilter = filter },
                    label = { Text(filter.label, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MovizColors.Emerald.copy(alpha = 0.2f),
                        selectedLabelColor = MovizColors.Emerald,
                        containerColor = MovizColors.BgSurface,
                        labelColor = MovizColors.TextSecondary
                    )
                )
            }
        }

        // Sort Selector + Count
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${filteredUsers.size} user(s)",
                color = MovizColors.TextMuted,
                fontSize = 11.sp
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Sort, contentDescription = null, tint = MovizColors.TextMuted, modifier = Modifier.size(14.dp))
                UserSort.entries.forEach { sort ->
                    TextButton(
                        onClick = { activeSort = sort },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            sort.label,
                            fontSize = 11.sp,
                            fontWeight = if (activeSort == sort) FontWeight.Bold else FontWeight.Normal,
                            color = if (activeSort == sort) MovizColors.Emerald else MovizColors.TextMuted
                        )
                    }
                }
            }
        }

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
                    onClick = { modalEditUser = user },
                    onWhatsApp = {
                        val digits = ChunkCodec.standardizePhone(user.phone).removePrefix("+")
                        if (digits.isNotBlank()) {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits")))
                        }
                    },
                    onSendEmail = { sendEmailUser = user },
                    onAssignContent = { assigningUser = user },
                    onPasswordReset = { passwordResetUser = user },
                    onDataFields = { rawFieldsUser = user },
                    onDelete = { userToDelete = user }
                )
            }
        }
    }

    // Create or Edit User Modal
    if (showCreateUserModal || modalEditUser != null) {
        val target = modalEditUser?.let { u -> state.users.find { it.uid == u.uid } ?: u }
        CreateOrEditUserModal(
            initialUser = target,
            onDismiss = {
                showCreateUserModal = false
                modalEditUser = null
            },
            onCreateUser = { email, name, phone, city, role, status, expiry, conshare ->
                onCreateManualUser(email, name, phone, city, role, status, expiry, conshare)
                showCreateUserModal = false
            },
            onQueueUpdate = { uid, fields ->
                onQueueUserUpdate(uid, fields)
                modalEditUser = null
            },
            onToggleWhitelist = { onToggleWhitelist(it) },
            onOpenPasswordReset = { passwordResetUser = it },
            onOpenSendEmail = { sendEmailUser = it },
            onOpenAssignContent = { assigningUser = it },
            onOpenRawFields = { rawFieldsUser = it }
        )
    }

    rawFieldsUser?.let { target ->
        val fresh = state.users.find { it.uid == target.uid } ?: target
        UserDataFieldsViewModal(
            user = fresh,
            allContent = state.contentList,
            fcmRegistryInfo = state.fcmRegistryInfo,
            onDismiss = { rawFieldsUser = null },
            onSaveRawField = onSaveRawField,
            onDeleteRawField = onDeleteRawField,
            onCheckFcmRegistry = onCheckFcmRegistry
        )
    }

    passwordResetUser?.let { target ->
        val fresh = state.users.find { it.uid == target.uid } ?: target
        AdminPasswordResetModal(
            user = fresh,
            onDismiss = { passwordResetUser = null },
            onResetPassword = { pw, reqReset, clearPw ->
                onAdminResetPassword(fresh, pw, reqReset, clearPw)
                passwordResetUser = null
            }
        )
    }

    sendEmailUser?.let { target ->
        SendEmailConfirmModal(
            user = target,
            onDismiss = { sendEmailUser = null },
            onConfirmSend = {
                onSendStatusEmail(target)
                sendEmailUser = null
            }
        )
    }

    assigningUser?.let { target ->
        val fresh = state.users.find { it.uid == target.uid } ?: target
        GranularAssignContentModal(
            user = fresh,
            contentList = state.contentList,
            onDismiss = { assigningUser = null },
            onSave = { ids ->
                onQueueUserUpdate(fresh.uid, mapOf("assignedContent" to ids))
                assigningUser = null
            }
        )
    }

    if (showWhitelistModal) {
        PhoneWhitelistManagerModal(
            entries = state.whitelistEntries,
            users = state.users,
            onDismiss = { showWhitelistModal = false },
            onRefresh = onLoadWhitelist,
            onAddEntry = onAddWhitelistEntry,
            onRemoveEntry = onRemoveWhitelistEntry
        )
    }

    if (showGoogleContactsModal) {
        GoogleContactsCompareModal(
            state = state,
            onDismiss = { showGoogleContactsModal = false },
            onSaveManualToken = onSaveManualContactsToken,
            onRefreshServerToken = onRefreshContactsServerToken,
            onDisconnect = onDisconnectContacts,
            onCompare = onCompareContacts,
            onToggleSelection = onToggleContactSelection,
            onSyncSelected = onSyncSelectedContacts
        )
    }

    if (showChunkMetaModal) {
        ChunkMetaDocModal(
            entries = state.chunkMetaEntries,
            isLoading = state.isLoadingChunkMeta,
            onDismiss = { showChunkMetaModal = false },
            onRefresh = onLoadChunkMeta,
            onCleanLegacy = onCleanChunkMeta,
            onDeleteKey = onDeleteChunkMetaKey
        )
    }

    if (showMergeUsersModal) {
        MergeTwoUsersDialog(
            users = state.users,
            onDismiss = { showMergeUsersModal = false },
            onMerge = { primaryUid, secondaryUid ->
                onMergeTwoUsers(primaryUid, secondaryUid)
                showMergeUsersModal = false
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
            dismissButton = { TextButton(onClick = { showBulkDeleteConfirm = false }) { Text("Cancel") } }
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
                ) { Text("Delete") }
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
    onPasswordReset: () -> Unit,
    onDataFields: () -> Unit,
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
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onWhatsApp, enabled = !user.phone.isNullOrBlank(), modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Chat, contentDescription = "WhatsApp", tint = MovizColors.Emerald, modifier = Modifier.size(17.dp))
                    }
                    IconButton(onClick = onSendEmail, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Email, contentDescription = "Status Email", tint = MovizColors.Sky, modifier = Modifier.size(17.dp))
                    }
                    IconButton(onClick = onAssignContent, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Movie, contentDescription = "Assign Content", tint = MovizColors.Pink, modifier = Modifier.size(17.dp))
                    }
                    IconButton(onClick = onPasswordReset, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Key, contentDescription = "Password", tint = MovizColors.Amber, modifier = Modifier.size(17.dp))
                    }
                    IconButton(onClick = onDataFields, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Storage, contentDescription = "Data Fields", tint = MovizColors.Purple, modifier = Modifier.size(17.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onClick, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MovizColors.TextPrimary, modifier = Modifier.size(17.dp))
                    }
                    if (user.role != "owner") {
                        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }
    }
}
