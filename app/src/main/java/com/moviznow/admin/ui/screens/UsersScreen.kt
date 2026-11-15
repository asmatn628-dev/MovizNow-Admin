package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import coil.compose.AsyncImage
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.MovieRequestRecord
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.data.model.WhitelistEntry
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.roleColor
import com.moviznow.admin.ui.theme.roleLabel
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.util.Locale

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
    CONSHARE("ConShare"),
    ANDROID("Android"),
    WEB("Web"),
    FCM_ACTIVE("FCM Active")
}

private enum class UserSortField(val label: String) {
    LAST_ACTIVE("Last Active"),
    CREATED_AT("Joined"),
    DISPLAY_NAME("Name"),
    PHONE("Phone"),
    EXPIRY("Expiry")
}

private enum class WhitelistFilter(val label: String) {
    ALL("All"),
    WHITELISTED("Whitelisted"),
    NOT_WHITELISTED("Not Whitelisted")
}

private enum class LangFilter(val code: String, val label: String) {
    ALL("all", "All Langs"),
    EN("en", "EN"),
    UR("ur", "UR"),
    UR_ROMAN("ur-roman", "Roman UR"),
    NONE("none", "No Lang")
}

@Composable
fun UsersScreen(
    state: AdminUiState,
    onRefreshUsers: () -> Unit,
    onQueueUserUpdate: (String, Map<String, Any?>) -> Unit,
    onQueueBulkUserUpdates: (Map<String, Map<String, Any?>>) -> Unit,
    onSaveUserEditWithCascade: (UserProfile, Map<String, Any?>, Boolean) -> Unit,
    onSyncPending: () -> Unit,
    onToggleWhitelist: (UserProfile) -> Unit,
    onLoadWhitelistEntries: () -> Unit,
    onAddWhitelistPhone: (String) -> Unit,
    onRemoveWhitelistEntry: (WhitelistEntry) -> Unit,
    onDeleteUser: (String) -> Unit,
    onDeleteUsersBulk: (List<String>) -> Unit,
    onCreateOrClaimUser: (String, String, String?, String?, String, String, String?, String?) -> Unit,
    onMergeUsers: (UserProfile, UserProfile) -> Unit,
    onAdminResetPassword: (UserProfile, String?, Boolean, Boolean, (Boolean, String?) -> Unit) -> Unit,
    onSendStatusEmail: (UserProfile, (Boolean, String) -> Unit) -> Unit,
    onLoadChunkMetaDoc: () -> Unit,
    onSaveChunkMetaDoc: (Map<String, Any?>, Set<String>, () -> Unit) -> Unit,
    onCompareGoogleContacts: () -> Unit,
    onSyncContactsBatch: (List<UserProfile>) -> Unit,
    onSyncPendingContactsQueue: () -> Unit,
    onSyncSingleContact: (UserProfile) -> Unit,
    onUpdateUserMovieRequest: (String, MovieRequestRecord, String) -> Unit,
    onDeleteUserMovieRequest: (String, MovieRequestRecord) -> Unit,
    onClearManagedByFilter: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val currentAdmin = state.currentAdmin
    val isManagerRole = currentAdmin?.role == "user_manager" || currentAdmin?.role == "manager"
    val isAdminOrOwner = currentAdmin?.role == "owner" || currentAdmin?.role == "admin"

    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(UserFilter.ALL) }
    var sortField by remember { mutableStateOf(UserSortField.LAST_ACTIVE) }
    var sortAscending by remember { mutableStateOf(false) }
    var whitelistFilter by remember { mutableStateOf(WhitelistFilter.ALL) }
    var langFilter by remember { mutableStateOf(LangFilter.ALL) }
    var hideInvalidAccounts by remember { mutableStateOf(true) }
    var showAdvancedFilters by remember { mutableStateOf(false) }

    var detailUser by remember { mutableStateOf<UserProfile?>(null) }
    var detailInitialTab by remember { mutableIntStateOf(0) }
    var assigningUser by remember { mutableStateOf<UserProfile?>(null) }
    var allFieldsUser by remember { mutableStateOf<UserProfile?>(null) }
    var passwordResetUser by remember { mutableStateOf<UserProfile?>(null) }
    var emailConfirmUser by remember { mutableStateOf<UserProfile?>(null) }
    var userToDelete by remember { mutableStateOf<UserProfile?>(null) }

    var showCreateUserDialog by remember { mutableStateOf(false) }
    var showWhitelistDialog by remember { mutableStateOf(false) }
    var showChunkMetaDialog by remember { mutableStateOf(false) }
    var showGoogleContactsDialog by remember { mutableStateOf(false) }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedUids by remember { mutableStateOf(setOf<String>()) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    var showBulkRoleDialog by remember { mutableStateOf(false) }
    var showMergeDialog by remember { mutableStateOf(false) }

    val userLookup = remember(state.users) {
        state.users.associateBy { it.uid }
    }

    val filteredUsers = remember(
        state.users,
        searchQuery,
        activeFilter,
        sortField,
        sortAscending,
        whitelistFilter,
        langFilter,
        hideInvalidAccounts,
        state.managedByFilterUid,
        state.fcmRegisteredUids,
        state.fcmRegisteredEmails,
        currentAdmin?.uid,
        isManagerRole
    ) {
        val tokens = searchQuery.trim().lowercase(Locale.US)
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

        val list = state.users.filter { u ->
            if (u.role == "owner" || u.status == "deleted") return@filter false
            if (isManagerRole && u.managedBy != currentAdmin?.uid) return@filter false
            if (state.managedByFilterUid != null && u.managedBy != state.managedByFilterUid) return@filter false
            if (hideInvalidAccounts && !ChunkCodec.isValidAccountUser(u)) return@filter false

            val matchesFilter = when (activeFilter) {
                UserFilter.ALL -> true
                UserFilter.ACTIVE -> u.status == "active"
                UserFilter.PENDING -> u.status == "pending"
                UserFilter.EXPIRED -> u.status == "expired"
                UserFilter.SUSPENDED -> u.status == "suspended"
                UserFilter.VIP -> u.role == "vip"
                UserFilter.BASIC -> u.role == "basic"
                UserFilter.SELECTED -> u.role == "selected_content"
                UserFilter.TRIAL -> u.role == "trial"
                UserFilter.MANAGERS -> u.isUserManager || u.role == "user_manager" || u.role == "manager"
                UserFilter.CONSHARE -> u.conshare
                UserFilter.ANDROID -> u.isAndroidUser
                UserFilter.WEB -> u.web
                UserFilter.FCM_ACTIVE -> isUserFcmActive(u, state)
            }
            if (!matchesFilter) return@filter false

            val matchesWhitelist = when (whitelistFilter) {
                WhitelistFilter.ALL -> true
                WhitelistFilter.WHITELISTED -> u.isWhitelisted
                WhitelistFilter.NOT_WHITELISTED -> !u.isWhitelisted && !u.isGoogleUser
            }
            if (!matchesWhitelist) return@filter false

            val userLang = u.preferredLanguage?.trim()?.lowercase(Locale.US).orEmpty()
            val matchesLang = when (langFilter) {
                LangFilter.ALL -> true
                LangFilter.NONE -> userLang.isBlank()
                else -> userLang == langFilter.code
            }
            if (!matchesLang) return@filter false

            if (tokens.isEmpty()) true else {
                val haystack = buildString {
                    append(u.effectiveName).append(' ')
                    append(u.displayName).append(' ')
                    append(u.email).append(' ')
                    append(u.phone.orEmpty()).append(' ')
                    append(u.uid).append(' ')
                    append(u.city.orEmpty()).append(' ')
                    append(u.preferredLanguage.orEmpty()).append(' ')
                    append(u.deviceOs.orEmpty()).append(' ')
                    append(u.deviceModel.orEmpty()).append(' ')
                    append(u.deviceType.orEmpty())
                }.lowercase(Locale.US)
                tokens.all { haystack.contains(it) }
            }
        }

        val comparator = when (sortField) {
            UserSortField.LAST_ACTIVE -> compareBy<UserProfile> { ChunkCodec.parseIsoMillis(it.lastActive) ?: 0L }
            UserSortField.CREATED_AT -> compareBy { ChunkCodec.parseIsoMillis(it.createdAt) ?: 0L }
            UserSortField.DISPLAY_NAME -> compareBy { it.effectiveName.lowercase(Locale.US) }
            UserSortField.PHONE -> compareBy { it.phone.orEmpty() }
            UserSortField.EXPIRY -> compareBy {
                when {
                    it.expiryDate == "Lifetime" -> Long.MAX_VALUE
                    it.expiryDate.isNullOrBlank() -> 0L
                    else -> ChunkCodec.parseIsoMillis(it.expiryDate) ?: 0L
                }
            }
        }
        if (sortAscending) list.sortedWith(comparator) else list.sortedWith(comparator.reversed())
    }

    val pendingContactsCount = state.googleContactsConfig.pendingSyncUids.size

    Column(modifier = Modifier.fillMaxSize()) {
        if (state.managedByFilterUid != null) {
            val mgr = userLookup[state.managedByFilterUid]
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

        // Top Search + Toolbar
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search name, email, phone, device...", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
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
                    onClick = { showCreateUserDialog = true },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add / Claim User", tint = MovizColors.Emerald)
                }
            }

            // Secondary Action Toolbar (Refresh, Whitelist, Google Contacts, ChunkMeta, Advanced Filters, Bulk Select)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onRefreshUsers,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Emerald)
                    Text(" Refresh", fontSize = 11.sp)
                }

                OutlinedButton(
                    onClick = { showWhitelistDialog = true },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Sky)
                    Text(" Whitelist", fontSize = 11.sp)
                }

                if (isAdminOrOwner) {
                    OutlinedButton(
                        onClick = { showGoogleContactsDialog = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        if (pendingContactsCount > 0) {
                            BadgedBox(badge = {
                                Badge(containerColor = MovizColors.Amber, contentColor = Color.Black) {
                                    Text("$pendingContactsCount", fontSize = 9.sp)
                                }
                            }) {
                                Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Emerald)
                            }
                        } else {
                            Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Emerald)
                        }
                        Text(" Contacts", fontSize = 11.sp)
                    }

                    OutlinedButton(
                        onClick = { showChunkMetaDialog = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Storage, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Purple)
                        Text(" ChunkMeta", fontSize = 11.sp)
                    }
                }

                OutlinedButton(
                    onClick = { showAdvancedFilters = !showAdvancedFilters },
                    border = BorderStroke(1.dp, if (showAdvancedFilters) MovizColors.Emerald else MovizColors.BorderMuted),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(14.dp), tint = if (showAdvancedFilters) MovizColors.Emerald else MovizColors.TextSecondary)
                    Text(" Sort/Lang", fontSize = 11.sp)
                }

                OutlinedButton(
                    onClick = {
                        selectionMode = !selectionMode
                        if (!selectionMode) selectedUids = emptySet()
                    },
                    border = BorderStroke(1.dp, if (selectionMode) MovizColors.Emerald else MovizColors.BorderMuted),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.CheckBox, contentDescription = null, modifier = Modifier.size(14.dp), tint = if (selectionMode) MovizColors.Emerald else MovizColors.TextSecondary)
                    Text(" Bulk", fontSize = 11.sp)
                }
            }
        }

        // Advanced Sort, Language, Whitelist & Hide Anonymous Panel
        if (showAdvancedFilters) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = MovizColors.BgSurface,
                border = BorderStroke(1.dp, MovizColors.Border)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Sort By", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { sortAscending = !sortAscending },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(if (sortAscending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(13.dp))
                                Text(if (sortAscending) " Asc" else " Desc", fontSize = 10.sp)
                            }
                            TextButton(onClick = {
                                searchQuery = ""
                                activeFilter = UserFilter.ALL
                                sortField = UserSortField.LAST_ACTIVE
                                sortAscending = false
                                whitelistFilter = WhitelistFilter.ALL
                                langFilter = LangFilter.ALL
                                hideInvalidAccounts = true
                            }) { Text("Reset", fontSize = 11.sp, color = MovizColors.Amber) }
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        UserSortField.entries.forEach { sf ->
                            FilterChip(
                                selected = sortField == sf,
                                onClick = { sortField = sf },
                                label = { Text(sf.label, fontSize = 10.sp) }
                            )
                        }
                    }

                    Text("Language", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LangFilter.entries.forEach { lf ->
                            FilterChip(
                                selected = langFilter == lf,
                                onClick = { langFilter = lf },
                                label = { Text(lf.label, fontSize = 10.sp) }
                            )
                        }
                    }

                    Text("Whitelist Status", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WhitelistFilter.entries.forEach { wf ->
                            FilterChip(
                                selected = whitelistFilter == wf,
                                onClick = { whitelistFilter = wf },
                                label = { Text(wf.label, fontSize = 10.sp) }
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Hide Anonymous & Invalid Accounts", color = MovizColors.TextPrimary, fontSize = 12.sp)
                        Switch(
                            checked = hideInvalidAccounts,
                            onCheckedChange = { hideInvalidAccounts = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald)
                        )
                    }
                }
            }
        }

        // Bulk Actions Bar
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
                                selectedUids = filteredUsers.filter { it.role != "owner" && it.uid != currentAdmin?.uid }.map { it.uid }.toSet()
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
                            }) { Text("Set Active", fontSize = 11.sp, color = MovizColors.Emerald) }

                            OutlinedButton(onClick = {
                                val map = selectedUids.associateWith { mapOf<String, Any?>("status" to "pending") }
                                onQueueBulkUserUpdates(map)
                            }) { Text("Set Pending", fontSize = 11.sp, color = MovizColors.Amber) }

                            OutlinedButton(onClick = {
                                val map = selectedUids.associateWith { mapOf<String, Any?>("status" to "expired") }
                                onQueueBulkUserUpdates(map)
                            }) { Text("Set Expired", fontSize = 11.sp, color = MovizColors.Red) }

                            if (isAdminOrOwner) {
                                OutlinedButton(onClick = {
                                    val map = selectedUids.associateWith { mapOf<String, Any?>("status" to "suspended") }
                                    onQueueBulkUserUpdates(map)
                                }) { Text("Suspend", fontSize = 11.sp, color = MovizColors.Pink) }
                            }

                            OutlinedButton(onClick = { showBulkRoleDialog = true }) {
                                Text("Set Role", fontSize = 11.sp)
                            }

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

                            if (isAdminOrOwner) {
                                OutlinedButton(onClick = {
                                    val targets = state.users.filter { selectedUids.contains(it.uid) }
                                    onSyncContactsBatch(targets)
                                }) {
                                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(13.dp), tint = MovizColors.Sky)
                                    Text(" Sync Contacts", fontSize = 11.sp, color = MovizColors.Sky)
                                }

                                if (selectedUids.size == 2) {
                                    OutlinedButton(onClick = { showMergeDialog = true }) {
                                        Icon(Icons.Default.MergeType, contentDescription = null, modifier = Modifier.size(13.dp), tint = MovizColors.Purple)
                                        Text(" Merge 2", fontSize = 11.sp, color = MovizColors.Purple)
                                    }
                                }

                                OutlinedButton(
                                    onClick = { showBulkDeleteConfirm = true },
                                    border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f))
                                ) { Text("Delete (${selectedUids.size})", fontSize = 11.sp, color = MovizColors.Red) }
                            }
                        }
                    }
                }
            }
        }

        // Quick Filter Chips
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
                    state = state,
                    managerName = user.managedBy?.let { userLookup[it]?.effectiveName ?: it },
                    referrerName = user.referredBy?.let { rid ->
                        state.users.find {
                            it.uid == rid || it.email.equals(rid, ignoreCase = true) ||
                                ChunkCodec.standardizePhone(it.phone) == ChunkCodec.standardizePhone(rid)
                        }?.effectiveName ?: rid
                    },
                    hasPending = state.pendingUserUpdates.containsKey(user.uid),
                    selectionMode = selectionMode,
                    isSelected = selectedUids.contains(user.uid),
                    isAdminOrOwner = isAdminOrOwner,
                    canDelete = isAdminOrOwner && user.role != "owner" && user.uid != currentAdmin?.uid,
                    onToggleSelect = {
                        if (user.role != "owner") {
                            selectedUids = if (selectedUids.contains(user.uid)) selectedUids - user.uid else selectedUids + user.uid
                        }
                    },
                    onOpenDetails = {
                        detailInitialTab = 0
                        detailUser = user
                    },
                    onOpenEdit = {
                        detailInitialTab = 1
                        detailUser = user
                    },
                    onWhatsApp = {
                        val ok = openWhatsAppSmartReminder(context, user, state.appSettings.headerText)
                        if (!ok) onShowMessage("User does not have a WhatsApp number set")
                    },
                    onSendEmail = { emailConfirmUser = user },
                    onAssignContent = { assigningUser = user },
                    onOpenAllFields = { allFieldsUser = user },
                    onToggleWhitelist = { onToggleWhitelist(user) },
                    onSyncGoogleContact = { onSyncSingleContact(user) },
                    onDelete = { userToDelete = user }
                )
            }
        }
    }

    // ==================== DIALOGS ====================

    detailUser?.let { target ->
        val freshUser = state.users.find { it.uid == target.uid } ?: target
        UserDetailsAndEditDialog(
            user = freshUser,
            state = state,
            initialTab = detailInitialTab,
            onDismiss = { detailUser = null },
            onSaveEditWithCascade = onSaveUserEditWithCascade,
            onSaveNotificationPrefs = { uid, updates -> onQueueUserUpdate(uid, updates) },
            onRemovePermission = { u, perm ->
                val nextPerms = u.permissions.filterNot { it == perm }
                onQueueUserUpdate(u.uid, mapOf("permissions" to nextPerms))
            },
            onRemoveAssignedContent = { u, cid ->
                val nextIds = u.assignedContent.filterNot { it == cid }
                onQueueUserUpdate(u.uid, mapOf("assignedContent" to nextIds))
            },
            onOpenAssignContent = { u -> assigningUser = u },
            onOpenAllFields = { u -> allFieldsUser = u },
            onOpenPasswordReset = { u -> passwordResetUser = u },
            onOpenStatusEmail = { u -> emailConfirmUser = u },
            onToggleWhitelist = onToggleWhitelist,
            onSyncGoogleContact = onSyncSingleContact,
            onUpdateUserRequest = onUpdateUserMovieRequest,
            onDeleteUserRequest = onDeleteUserMovieRequest,
            onShowMessage = onShowMessage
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

    allFieldsUser?.let { target ->
        val freshUser = state.users.find { it.uid == target.uid } ?: target
        UserDataFieldsDialog(
            user = freshUser,
            onSaveUserFields = { delta ->
                onQueueUserUpdate(freshUser.uid, delta)
            },
            onDismiss = { allFieldsUser = null }
        )
    }

    passwordResetUser?.let { target ->
        val freshUser = state.users.find { it.uid == target.uid } ?: target
        AdminPasswordResetDialog(
            user = freshUser,
            onResetPassword = onAdminResetPassword,
            onDismiss = { passwordResetUser = null }
        )
    }

    emailConfirmUser?.let { target ->
        val freshUser = state.users.find { it.uid == target.uid } ?: target
        SendEmailConfirmDialog(
            user = freshUser,
            onSendConfirmed = onSendStatusEmail,
            onDismiss = { emailConfirmUser = null }
        )
    }

    if (showWhitelistDialog) {
        PhoneWhitelistDialog(
            entries = state.whitelistEntries,
            isLoading = state.isLoadingWhitelist,
            onRefresh = onLoadWhitelistEntries,
            onAddPhone = onAddWhitelistPhone,
            onRemoveEntry = onRemoveWhitelistEntry,
            onDismiss = { showWhitelistDialog = false }
        )
    }

    if (showChunkMetaDialog) {
        ChunkMetaDocDialog(
            chunkMetaDoc = state.chunkMetaDoc,
            isLoading = state.isLoadingChunkMeta,
            isSaving = state.isSavingChunkMeta,
            onRefresh = onLoadChunkMetaDoc,
            onSave = onSaveChunkMetaDoc,
            onDismiss = { showChunkMetaDialog = false }
        )
    }

    if (showGoogleContactsDialog) {
        GoogleContactsCompareDialog(
            config = state.googleContactsConfig,
            report = state.contactsReport,
            isComparing = state.isComparingContacts,
            isSyncing = state.isSyncingContacts,
            syncProgress = state.contactsSyncProgress,
            onRefreshCompare = onCompareGoogleContacts,
            onSyncSelected = onSyncContactsBatch,
            onSyncPendingQueue = onSyncPendingContactsQueue,
            onDismiss = { showGoogleContactsDialog = false }
        )
    }

    if (showCreateUserDialog) {
        AddOrClaimUserDialog(
            currentAdmin = currentAdmin,
            allUsers = state.users,
            onDismiss = { showCreateUserDialog = false },
            onCreateOrClaim = onCreateOrClaimUser
        )
    }

    if (showBulkRoleDialog) {
        val roles = if (isManagerRole) {
            listOf("vip", "basic", "user", "trial")
        } else {
            listOf("vip", "basic", "selected_content", "trial", "user", "user_manager", "content_manager", "manager", "admin")
        }
        var chosenRole by remember { mutableStateOf("vip") }
        AlertDialog(
            onDismissRequest = { showBulkRoleDialog = false },
            containerColor = MovizColors.BgSurface,
            title = { Text("Assign Role (${selectedUids.size} users)", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    roles.forEach { r ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (chosenRole == r) MovizColors.Emerald.copy(alpha = 0.14f) else MovizColors.BgElevated,
                            border = BorderStroke(1.dp, if (chosenRole == r) MovizColors.Emerald else MovizColors.Border),
                            modifier = Modifier.fillMaxWidth().clickable { chosenRole = r }
                        ) {
                            Text(roleLabel(r), color = MovizColors.TextPrimary, modifier = Modifier.padding(10.dp), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val map = selectedUids.associateWith { mapOf<String, Any?>("role" to chosenRole) }
                        onQueueBulkUserUpdates(map)
                        showBulkRoleDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Apply Role", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showBulkRoleDialog = false }) { Text("Cancel") } }
        )
    }

    if (showMergeDialog && selectedUids.size == 2) {
        val pair = selectedUids.mapNotNull { userLookup[it] }
        if (pair.size == 2) {
            var keepFirst by remember { mutableStateOf(true) }
            val primary = if (keepFirst) pair[0] else pair[1]
            val secondary = if (keepFirst) pair[1] else pair[0]
            AlertDialog(
                onDismissRequest = { showMergeDialog = false },
                containerColor = MovizColors.BgSurface,
                title = { Text("Merge 2 User Accounts", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Pick which account stays as Primary (kept) and which gets merged & deleted:", color = MovizColors.TextSecondary, fontSize = 12.sp)
                        listOf(true to pair[0], false to pair[1]).forEach { (isFirst, u) ->
                            val selected = keepFirst == isFirst
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MovizColors.Emerald.copy(alpha = 0.14f) else MovizColors.BgElevated,
                                border = BorderStroke(1.dp, if (selected) MovizColors.Emerald else MovizColors.Border),
                                modifier = Modifier.fillMaxWidth().clickable { keepFirst = isFirst }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(if (selected) "KEEP PRIMARY: ${u.effectiveName}" else "MERGE & DELETE: ${u.effectiveName}", color = if (selected) MovizColors.Emerald else MovizColors.Amber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text("${u.email.ifBlank { "No email" }} • ${u.phone ?: "No phone"}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onMergeUsers(primary, secondary)
                            selectedUids = emptySet()
                            selectionMode = false
                            showMergeDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) { Text("Merge Accounts", fontWeight = FontWeight.Bold) }
                },
                dismissButton = { TextButton(onClick = { showMergeDialog = false }) { Text("Cancel") } }
            )
        }
    }

    if (showBulkDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            containerColor = MovizColors.BgSurface,
            title = { Text("Delete ${selectedUids.size} Users?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("This permanently deletes the selected accounts from Firebase Auth, Firestore chunks, and Whitelist.", color = MovizColors.TextSecondary) },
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
                    "Permanently delete ${target.effectiveName} (${target.email.ifBlank { target.phone ?: target.uid }})?",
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
    state: AdminUiState,
    managerName: String?,
    referrerName: String?,
    hasPending: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    isAdminOrOwner: Boolean,
    canDelete: Boolean,
    onToggleSelect: () -> Unit,
    onOpenDetails: () -> Unit,
    onOpenEdit: () -> Unit,
    onWhatsApp: () -> Unit,
    onSendEmail: () -> Unit,
    onAssignContent: () -> Unit,
    onOpenAllFields: () -> Unit,
    onToggleWhitelist: () -> Unit,
    onSyncGoogleContact: () -> Unit,
    onDelete: () -> Unit
) {
    val isOnline = remember(user.lastActive) { ChunkCodec.isOnlineNow(user.lastActive) }
    val relActive = remember(user.lastActive) { ChunkCodec.formatRelativeTime(user.lastActive) }
    val fcmReg = remember(user, state.fcmRegisteredUids, state.fcmRegisteredEmails) { isUserFcmRegistered(user, state) }
    val fcmAct = remember(user, state.fcmRegisteredUids, state.fcmRegisteredEmails) { isUserFcmActive(user, state) }
    val isSyncingSingle = state.singleSyncingUserId == user.uid

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = if (selectionMode) onToggleSelect else onOpenDetails),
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

                Box {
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
                    if (isOnline) {
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(MovizColors.Emerald)
                        )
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
                        if (user.uid.startsWith("pending_")) {
                            StatusBadge(text = "Pending Auth", color = MovizColors.Amber)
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
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = if (isOnline) MovizColors.Emerald else MovizColors.TextMuted, modifier = Modifier.size(12.dp))
                        Text(
                            text = if (isOnline) "Online now" else "Active: $relActive",
                            color = if (isOnline) MovizColors.Emerald else MovizColors.TextMuted,
                            fontWeight = if (isOnline) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 11.sp
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusBadge(text = roleLabel(user.role), color = roleColor(user.role))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusBadge(text = user.status.uppercase(Locale.US), color = statusColor(user.status))
                        Icon(
                            imageVector = if (fcmAct) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                            contentDescription = null,
                            tint = when {
                                fcmAct -> MovizColors.Emerald
                                fcmReg -> MovizColors.Amber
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
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState())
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
                    if (!user.phone.isNullOrBlank()) {
                        Box(modifier = Modifier.clickable { onToggleWhitelist() }) {
                            StatusBadge(
                                text = if (user.isWhitelisted) "Whitelisted" else "Not Whitelisted",
                                color = if (user.isWhitelisted) MovizColors.Emerald else MovizColors.Amber
                            ) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = if (user.isWhitelisted) MovizColors.Emerald else MovizColors.Amber, modifier = Modifier.size(10.dp))
                            }
                        }
                    }
                    if (user.conshare) {
                        StatusBadge(text = "ConShare", color = MovizColors.Purple) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = MovizColors.Purple, modifier = Modifier.size(10.dp))
                        }
                    }
                    if (!managerName.isNullOrBlank()) {
                        StatusBadge(text = "Mgr: $managerName", color = MovizColors.Cyan)
                    }
                    if (!referrerName.isNullOrBlank()) {
                        StatusBadge(text = "Ref: $referrerName", color = MovizColors.Sky)
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = ChunkCodec.formatExpiryDisplay(user.expiryDate),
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
                    IconButton(onClick = onWhatsApp, enabled = !user.phone.isNullOrBlank(), modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.Chat, contentDescription = "WhatsApp", tint = if (!user.phone.isNullOrBlank()) MovizColors.Emerald else MovizColors.TextMuted, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onSendEmail, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.Email, contentDescription = "Status Email", tint = MovizColors.Sky, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onAssignContent, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.Movie, contentDescription = "Assign Content", tint = MovizColors.Pink, modifier = Modifier.size(18.dp))
                    }
                    if (isAdminOrOwner) {
                        IconButton(onClick = onOpenAllFields, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.Tune, contentDescription = "All Fields", tint = MovizColors.Purple, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onSyncGoogleContact, enabled = !isSyncingSingle, modifier = Modifier.size(34.dp)) {
                            if (isSyncingSingle) {
                                CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = MovizColors.Emerald)
                            } else {
                                Icon(Icons.Default.Sync, contentDescription = "Sync Contact", tint = MovizColors.Amber, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onOpenEdit, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MovizColors.TextPrimary, modifier = Modifier.size(18.dp))
                    }
                    if (canDelete) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
