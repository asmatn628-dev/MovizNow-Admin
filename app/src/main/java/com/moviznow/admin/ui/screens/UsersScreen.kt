package com.moviznow.admin.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.FcmStatus
import com.moviznow.admin.data.model.MovieRequestRecord
import com.moviznow.admin.data.model.NotificationPreferences
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.ui.components.AdminPasswordResetModal
import com.moviznow.admin.ui.components.ChunkMetaDocModal
import com.moviznow.admin.ui.components.CreateOrEditUserModal
import com.moviznow.admin.ui.components.GoogleContactsCompareModal
import com.moviznow.admin.ui.components.GranularAssignContentModal
import com.moviznow.admin.ui.components.LoadingButton
import com.moviznow.admin.ui.components.LoadingIconButton
import com.moviznow.admin.ui.components.LoadingOutlinedButton
import com.moviznow.admin.ui.components.MergeTwoUsersDialog
import com.moviznow.admin.ui.components.PhoneWhitelistManagerModal
import com.moviznow.admin.ui.components.SelectableAlertDialog
import com.moviznow.admin.ui.components.SendEmailConfirmModal
import com.moviznow.admin.ui.components.UserDataFieldsViewModal
import com.moviznow.admin.ui.components.UserEditModal
import com.moviznow.admin.ui.components.UserPushNotificationModal
import com.moviznow.admin.ui.components.UserViewModal
import com.moviznow.admin.ui.theme.MiniPillBadge
import com.moviznow.admin.ui.theme.MovizColors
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
    UPDATED("Updated"),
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
    onClaimPendingUser: (String, String, String, String?, String?, String, String, String?, Boolean) -> Unit,
    onAdminResetPassword: (UserProfile, String?, Boolean, Boolean, ((Boolean, String?, String?) -> Unit)?) -> Unit,
    onSendStatusEmail: (UserProfile) -> Unit,
    onSetManagedByFilter: (String?) -> Unit,
    onClearManagedByFilter: () -> Unit,
    onLoadUserReviews: (String) -> Unit,
    onUpdateNotificationPref: (String, Boolean, String, Boolean) -> Unit,
    onSaveRawField: (String, String, Any?) -> Unit,
    onDeleteRawField: (String, String) -> Unit,
    onSaveRawBatch: (String, Map<String, Any?>, Set<String>) -> Unit,
    onSaveDataFieldsJson: (String, String) -> Unit,
    onCheckFcmRegistry: (String) -> Unit,
    onMergeTwoUsers: (String, String) -> Unit,
    onLoadWhitelist: () -> Unit,
    onAddWhitelistEntry: (String, String?) -> Unit,
    onRemoveWhitelistEntry: (String) -> Unit,
    onLoadChunkMeta: () -> Unit,
    onCleanChunkMeta: () -> Unit,
    onMergeChunkMetaDotFields: () -> Unit,
    onSaveChunkMetaRawJson: (String) -> Unit,
    onDeleteChunkMetaKey: (String) -> Unit,
    onSelectContactsAccount: (String) -> Unit,
    onRefreshContactsPermission: () -> Unit,
    onCompareContacts: () -> Unit,
    onToggleContactSelection: (String) -> Unit,
    onSyncSelectedContacts: () -> Unit,
    onSyncSingleUserContact: (UserProfile) -> Unit,
    onToggleContactsBridge: (Boolean) -> Unit = {},
    onSaveAllContactsFromJson: () -> Unit = {},
    onPushContactsJsonToR2: () -> Unit = {},
    onPullContactsJsonFromR2: () -> Unit = {},
    onImportContactsJson: (String) -> Unit = {},
    onBuildContactsExportJson: () -> Pair<String, String> = { "waflow_contacts.json" to "{}" },
    onSyncWaFlowBridgeNow: () -> Unit = {},
    onUpdateMovieRequestStatus: (MovieRequestRecord, String) -> Unit,
    onDeleteMovieRequest: (MovieRequestRecord) -> Unit,
    onRunExpiryCheck: () -> Unit,
    onShowToast: (String) -> Unit,
    onDiscardPending: () -> Unit = {},
    onOpenPendingReview: () -> Unit = {},
    onRefreshUsersDelta: (Boolean) -> Unit = {},
    onSaveNotificationPreferences: (String, NotificationPreferences, () -> Unit) -> Unit = { _, _, done -> done() },
    onSendUserEmailRich: (UserProfile, (Boolean, String) -> Unit) -> Unit = { u, cb ->
        onSendStatusEmail(u)
        cb(true, "Status email dispatched")
    },
    onSendUserMembershipUpdate: (UserProfile, String?, (Boolean, String) -> Unit) -> Unit = { _, _, cb ->
        cb(false, "Membership update endpoint not connected")
    },
    onSendUserCustomEmail: (UserProfile, String, String, (Boolean, String) -> Unit) -> Unit = { _, _, _, cb ->
        cb(false, "Custom email endpoint not connected")
    },
    onSendUserPush: (UserProfile, String, String, String?, String?, Boolean, (Boolean, String) -> Unit) -> Unit = { _, _, _, _, _, _, cb ->
        cb(false, "Direct push endpoint not connected")
    },
    onRunUserExpiryCheck: (UserProfile, (Boolean, String) -> Unit) -> Unit = { _, cb ->
        onRunExpiryCheck()
        cb(true, "Expiry check triggered")
    },
    onCreateManualUserRich: (String, String, String?, String?, String, String, String?, Boolean, (Boolean, String) -> Unit) -> Unit = { e, n, p, c, r, s, ex, cs, cb ->
        onCreateManualUser(e, n, p, c, r, s, ex, cs)
        cb(true, "User created")
    },
    onClaimPendingUserRich: (String, String, String, String?, String?, String, String, String?, Boolean, (Boolean, String) -> Unit) -> Unit = { uid, e, n, p, c, r, s, ex, cs, cb ->
        onClaimPendingUser(uid, e, n, p, c, r, s, ex, cs)
        cb(true, "Pending user claimed")
    },
    onDeleteUsersRich: (List<String>, (Boolean) -> Unit) -> Unit = { uids, cb ->
        onDeleteUsersBulk(uids)
        cb(true)
    }
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(UserFilter.ALL) }
    var activeSort by remember { mutableStateOf(UserSort.CREATED) }
    var langFilter by remember { mutableStateOf("all") } // all | en | ur | ur-roman | not_set
    var hideAnonymousInvalid by remember { mutableStateOf(true) }
    var pendingSyncContactUser by remember { mutableStateOf<UserProfile?>(null) }
    var nowTickMs by remember { mutableStateOf(System.currentTimeMillis()) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(30_000L)
            nowTickMs = System.currentTimeMillis()
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = (grants[Manifest.permission.READ_CONTACTS] == true &&
            grants[Manifest.permission.WRITE_CONTACTS] == true) ||
            com.moviznow.admin.data.local.LocalContactsManager.hasContactsPermission(context)
        onRefreshContactsPermission()
        val queued = pendingSyncContactUser
        pendingSyncContactUser = null
        if (granted && queued != null) {
            onSyncSingleUserContact(queued)
        } else if (!granted) {
            onShowToast("Contacts permission is required to sync contacts")
        }
    }

    val handleSyncSingleUserContact: (UserProfile) -> Unit = { targetUser ->
        if (com.moviznow.admin.data.local.LocalContactsManager.hasContactsPermission(context)) {
            onSyncSingleUserContact(targetUser)
        } else {
            pendingSyncContactUser = targetUser
            contactsPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_CONTACTS,
                    Manifest.permission.WRITE_CONTACTS
                )
            )
        }
    }

    // Modal state holder isolated from UsersScreen list composition
    val modals = remember { UsersModalHolder() }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedUids by remember { mutableStateOf(setOf<String>()) }

    val filteredUsers = remember(
        state.users,
        searchQuery,
        activeFilter,
        activeSort,
        langFilter,
        hideAnonymousInvalid,
        state.managedByFilterUid,
        nowTickMs
    ) {
        val q = searchQuery.trim().lowercase()
        val list = state.users.filter { u ->
            if (hideAnonymousInvalid) {
                val isAnon = (u.email.isBlank() || u.email.endsWith("@moviznow.com")) &&
                    u.phone.isNullOrBlank() &&
                    (u.displayName.isBlank() || u.displayName == "No Name")
                if (isAnon) return@filter false
            }
            val matchManager = state.managedByFilterUid == null || u.managedBy == state.managedByFilterUid
            val matchLang = when (langFilter) {
                "en" -> u.preferredLanguage.equals("en", true)
                "ur" -> u.preferredLanguage.equals("ur", true)
                "ur-roman" -> u.preferredLanguage.equals("ur-roman", true)
                "not_set" -> u.preferredLanguage.isNullOrBlank()
                else -> true
            }
            val matchesFilter = when (activeFilter) {
                UserFilter.ALL -> u.status != "deleted"
                UserFilter.ACTIVE -> u.status == "active"
                UserFilter.PENDING -> u.status == "pending"
                UserFilter.EXPIRED -> u.status == "expired"
                UserFilter.SUSPENDED -> u.status == "suspended"
                UserFilter.VIP -> u.role == "vip"
                UserFilter.BASIC -> u.role == "basic"
                UserFilter.SELECTED -> u.role == "selected_content"
                UserFilter.TRIAL -> u.role == "trial" || u.trialActivated
                UserFilter.MANAGERS -> u.isUserManager || u.role == "user_manager" || u.role == "manager"
                UserFilter.WHITELISTED -> u.isWhitelisted
                UserFilter.CONSHARE -> u.conshare
                UserFilter.ANDROID -> u.isAndroidUser
                UserFilter.WEB -> u.isWebUser
                UserFilter.FCM_ACTIVE -> u.fcmStatus == FcmStatus.ACTIVE
                UserFilter.NO_EMAIL -> u.email.isBlank() || u.email.endsWith("@moviznow.com")
                UserFilter.DELETED -> u.status == "deleted"
            }
            val matchesQuery = q.isEmpty() ||
                u.effectiveName.lowercase().contains(q) ||
                u.email.lowercase().contains(q) ||
                u.phone.orEmpty().lowercase().contains(q) ||
                u.city.orEmpty().lowercase().contains(q) ||
                u.uid.lowercase().contains(q) ||
                u.webDevice?.let { w ->
                    "${w.deviceName} ${w.model} ${w.osName} ${w.osVersion} ${w.osType} ${w.ram} ${w.rom}"
                }.orEmpty().lowercase().contains(q) ||
                u.androidDevice?.let { a ->
                    "${a.deviceName} ${a.model} ${a.osName} ${a.androidVersion} ${a.ram} ${a.rom}"
                }.orEmpty().lowercase().contains(q) ||
                "${u.deviceOs.orEmpty()} ${u.deviceModel.orEmpty()}".lowercase().contains(q)
            matchManager && matchLang && matchesFilter && matchesQuery
        }
        when (activeSort) {
            UserSort.CREATED -> list.sortedByDescending { ChunkCodec.parseVersionTime(it.createdAt) }
            UserSort.LAST_ACTIVE -> list.sortedWith(
                compareByDescending<UserProfile> { ChunkCodec.isUserOnline(it.lastActive, nowTickMs) }
                    .thenByDescending { ChunkCodec.parseVersionTime(it.lastActive) > 0L }
                    .thenByDescending { ChunkCodec.parseVersionTime(it.lastActive) }
                    .thenByDescending { ChunkCodec.parseVersionTime(it.updatedAt) }
                    .thenByDescending { ChunkCodec.parseVersionTime(it.createdAt) }
            )
            UserSort.UPDATED -> list.sortedWith(
                compareByDescending<UserProfile> {
                    maxOf(
                        ChunkCodec.parseVersionTime(it.updatedAt),
                        ChunkCodec.parseVersionTime(it.lastActive)
                    )
                }
                    .thenByDescending { ChunkCodec.isUserOnline(it.lastActive, nowTickMs) }
                    .thenByDescending { ChunkCodec.parseVersionTime(it.createdAt) }
            )
            UserSort.EXPIRY -> list.sortedBy { u ->
                when {
                    u.role == "owner" || u.expiryDate.equals("Lifetime", ignoreCase = true) -> Long.MAX_VALUE - 1
                    u.expiryDate.isNullOrBlank() || u.expiryDate == "null" -> Long.MAX_VALUE
                    else -> ChunkCodec.parseVersionTime(u.expiryDate).takeIf { it > 0L } ?: Long.MAX_VALUE - 2
                }
            }
            UserSort.NAME -> list.sortedBy { it.effectiveName.lowercase() }
        }
    }

    val usersById = remember(state.users) { state.users.associateBy { it.uid } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "users_header") {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Web-Parity KPI Summary Strip
                val nonDeleted = remember(state.users) { state.users.filter { it.status != "deleted" } }
                val activeCount = remember(nonDeleted) { nonDeleted.count { it.status == "active" } }
                val onlineCount = remember(nonDeleted, nowTickMs) { nonDeleted.count { ChunkCodec.isUserOnline(it.lastActive, nowTickMs) } }
                val expiredCount = remember(nonDeleted) { nonDeleted.count { it.status == "expired" } }
                val pendingCount = remember(nonDeleted) { nonDeleted.count { it.status == "pending" } }
                val fcmReadyCount = remember(nonDeleted) { nonDeleted.count { it.fcmStatus == FcmStatus.ACTIVE } }

                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        Triple("TOTAL", nonDeleted.size, MovizColors.TextPrimary to UserFilter.ALL),
                        Triple("ACTIVE", activeCount, MovizColors.Emerald to UserFilter.ACTIVE),
                        Triple("ONLINE", onlineCount, MovizColors.Sky to UserFilter.ALL),
                        Triple("EXPIRED", expiredCount, MovizColors.Red to UserFilter.EXPIRED),
                        Triple("PENDING", pendingCount, MovizColors.Amber to UserFilter.PENDING),
                        Triple("FCM", fcmReadyCount, MovizColors.Purple to UserFilter.FCM_ACTIVE)
                    ).forEach { (label, count, pair) ->
                        val (accent, targetFilter) = pair
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.BgSurface,
                            border = BorderStroke(
                                1.dp,
                                if (activeFilter == targetFilter && label != "ONLINE") accent.copy(alpha = 0.5f) else MovizColors.Border
                            ),
                            modifier = Modifier.clickable {
                                activeFilter = targetFilter
                                if (label == "ONLINE") activeSort = UserSort.LAST_ACTIVE
                            }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(label, color = MovizColors.TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text("$count", color = accent, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }

                // Web-Parity Admin User Tools Toolbar
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { modals.showCreateUserModal = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Create User", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    LoadingOutlinedButton(
                        onClick = onRunExpiryCheck,
                        isLoading = state.isRunningExpiryCheck,
                        loadingText = "Checking...",
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Timer, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(15.dp))
                        Text(" Check Expiry", fontSize = 12.sp, color = MovizColors.Amber)
                    }
                    OutlinedButton(
                        onClick = {
                            onLoadWhitelist()
                            modals.showWhitelistModal = true
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(15.dp))
                        Text(" Whitelist (${state.whitelistEntries.size})", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { modals.showGoogleContactsModal = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Contacts, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(15.dp))
                        Text(" Contacts Sync", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { modals.showMergeUsersModal = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.MergeType, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(15.dp))
                        Text(" Merge 2 Users", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            onLoadChunkMeta()
                            modals.showChunkMetaModal = true
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Storage, contentDescription = null, tint = MovizColors.Purple, modifier = Modifier.size(15.dp))
                        Text(" ChunkMeta", fontSize = 12.sp)
                    }
                    LoadingOutlinedButton(
                        onClick = { onRefreshUsersDelta(false) },
                        isLoading = state.isRefreshing,
                        loadingText = "Syncing...",
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(15.dp))
                        Text(" Delta", fontSize = 12.sp, color = MovizColors.Emerald)
                    }
                    LoadingOutlinedButton(
                        onClick = { onRefreshUsersDelta(true) },
                        isLoading = state.isRefreshing,
                        loadingText = "Loading...",
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(15.dp))
                        Text(" Full", fontSize = 12.sp, color = MovizColors.Amber)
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
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${state.pendingChangesCount} unsynced user edit(s)",
                                    color = MovizColors.Emerald,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                LoadingButton(
                                    onClick = onSyncPending,
                                    isLoading = state.isSyncingUsers,
                                    loadingText = "Syncing...",
                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Text(" Sync Pending", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onOpenPendingReview,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) { Text("Review Queue", fontSize = 11.sp, color = MovizColors.Sky) }
                                OutlinedButton(
                                    onClick = onDiscardPending,
                                    border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.45f)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) { Text("Discard All", fontSize = 11.sp, color = MovizColors.Red) }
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

                if (selectionMode || selectedUids.isNotEmpty()) {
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

                                    listOf(3 to "+3d", 7 to "+7d").forEach { (days, btnLabel) ->
                                        OutlinedButton(onClick = {
                                            val map = selectedUids.associateWith { uid ->
                                                val u = state.users.find { it.uid == uid }
                                                val nextRole = if (u?.role == "user") "trial" else u?.role
                                                buildMap<String, Any?> {
                                                    put("status", "active")
                                                    put("expiryDate", ChunkCodec.addDaysToExpiryIso(u?.expiryDate, days))
                                                    if (nextRole != null && nextRole != u?.role) put("role", nextRole)
                                                }
                                            }
                                            onQueueBulkUserUpdates(map)
                                        }) { Text(btnLabel, fontSize = 11.sp, color = MovizColors.Sky) }
                                    }

                                    listOf(1 to "+1M", 3 to "+3M", 6 to "+6M", 12 to "+1Y").forEach { (months, btnLabel) ->
                                        OutlinedButton(onClick = {
                                            val map = selectedUids.associateWith { uid ->
                                                val u = state.users.find { it.uid == uid }
                                                val nextRole = if (u?.role == "user" || u?.role == "trial") "vip" else u?.role
                                                buildMap<String, Any?> {
                                                    put("status", "active")
                                                    put("expiryDate", ChunkCodec.extendExpiryIso(u?.expiryDate, months))
                                                    if (nextRole != null && nextRole != u?.role) put("role", nextRole)
                                                }
                                            }
                                            onQueueBulkUserUpdates(map)
                                        }) { Text(btnLabel, fontSize = 11.sp, color = MovizColors.Emerald) }
                                    }

                                    OutlinedButton(
                                        onClick = { modals.showBulkDeleteConfirm = true },
                                        border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f))
                                    ) { Text("Delete (${selectedUids.size})", fontSize = 11.sp, color = MovizColors.Red) }
                                }
                            }
                        }
                    }
                }

                // Main Filter Chips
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

                // Language Filter + Hide Anonymous/Invalid Toggle
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = hideAnonymousInvalid,
                        onClick = { hideAnonymousInvalid = !hideAnonymousInvalid },
                        leadingIcon = { Icon(Icons.Default.VisibilityOff, contentDescription = null, modifier = Modifier.size(13.dp)) },
                        label = { Text(if (hideAnonymousInvalid) "Hiding Anon/Invalid" else "Showing All Docs", fontSize = 10.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MovizColors.Amber.copy(alpha = 0.18f),
                            selectedLabelColor = MovizColors.Amber
                        )
                    )
                    listOf("all" to "Lang: All", "en" to "EN", "ur" to "Urdu", "ur-roman" to "Roman", "not_set" to "No Lang").forEach { (k, lbl) ->
                        FilterChip(
                            selected = langFilter == k,
                            onClick = { langFilter = k },
                            label = { Text(lbl, fontSize = 10.sp) }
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
            }
        }

        items(filteredUsers, key = { it.uid }, contentType = { "user_card" }) { user ->
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                UserAdminCard(
                    user = user,
                    usersById = usersById,
                    nowTickMs = nowTickMs,
                    hasPending = state.pendingUserUpdates.containsKey(user.uid),
                    selectionMode = selectionMode || selectedUids.isNotEmpty(),
                    isSelected = selectedUids.contains(user.uid),
                    onToggleSelect = {
                        if (user.role != "owner") {
                            selectedUids = if (selectedUids.contains(user.uid)) selectedUids - user.uid else selectedUids + user.uid
                        }
                    },
                    onViewDetails = {
                        modals.viewingUser = user
                        onLoadUserReviews(user.uid)
                    },
                    onEditClick = {
                        modals.editingUser = user
                    },
                    onFilterManager = { mgrUid -> onSetManagedByFilter(mgrUid) },
                    onSyncSingleContact = { handleSyncSingleUserContact(user) },
                    onWhatsApp = {
                        val digits = ChunkCodec.standardizePhone(user.phone).removePrefix("+")
                        if (digits.isNotBlank()) {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits")))
                        }
                    },
                    onSendEmail = { modals.sendEmailUser = user },
                    onSendPush = { modals.pushAlertUser = user },
                    isSyncingContact = "contact_${user.uid}" in state.busyActionKeys,
                    onAssignContent = { modals.assigningUser = user },
                    onPasswordReset = { modals.passwordResetUser = user },
                    onDataFields = { modals.rawFieldsUser = user },
                    onDelete = { modals.userToDelete = user }
                )
            }
        }
    }

    UsersScreenModals(
        modals = modals,
        state = state,
        usersById = usersById,
        selectedUids = selectedUids,
        onClearSelection = {
            selectedUids = emptySet()
            selectionMode = false
        },
        onQueueUserUpdate = onQueueUserUpdate,
        onToggleWhitelist = onToggleWhitelist,
        onAdminResetPassword = onAdminResetPassword,
        onSendStatusEmail = onSendStatusEmail,
        onSetManagedByFilter = onSetManagedByFilter,
        onUpdateNotificationPref = onUpdateNotificationPref,
        onSaveRawField = onSaveRawField,
        onDeleteRawField = onDeleteRawField,
        onSaveRawBatch = onSaveRawBatch,
        onSaveDataFieldsJson = onSaveDataFieldsJson,
        onCheckFcmRegistry = onCheckFcmRegistry,
        onMergeTwoUsers = onMergeTwoUsers,
        onLoadWhitelist = onLoadWhitelist,
        onAddWhitelistEntry = onAddWhitelistEntry,
        onRemoveWhitelistEntry = onRemoveWhitelistEntry,
        onLoadChunkMeta = onLoadChunkMeta,
        onCleanChunkMeta = onCleanChunkMeta,
        onMergeChunkMetaDotFields = onMergeChunkMetaDotFields,
        onSaveChunkMetaRawJson = onSaveChunkMetaRawJson,
        onDeleteChunkMetaKey = onDeleteChunkMetaKey,
        onSelectContactsAccount = onSelectContactsAccount,
        onRefreshContactsPermission = onRefreshContactsPermission,
        onCompareContacts = onCompareContacts,
        onToggleContactSelection = onToggleContactSelection,
        onSyncSelectedContacts = onSyncSelectedContacts,
        onSyncSingleUserContact = handleSyncSingleUserContact,
        onToggleContactsBridge = onToggleContactsBridge,
        onSaveAllContactsFromJson = onSaveAllContactsFromJson,
        onPushContactsJsonToR2 = onPushContactsJsonToR2,
        onPullContactsJsonFromR2 = onPullContactsJsonFromR2,
        onImportContactsJson = onImportContactsJson,
        onBuildContactsExportJson = onBuildContactsExportJson,
        onSyncWaFlowBridgeNow = onSyncWaFlowBridgeNow,
        onUpdateMovieRequestStatus = onUpdateMovieRequestStatus,
        onDeleteMovieRequest = onDeleteMovieRequest,
        onRunExpiryCheck = onRunExpiryCheck,
        onShowToast = onShowToast,
        onSaveNotificationPreferences = onSaveNotificationPreferences,
        onSendUserEmailRich = onSendUserEmailRich,
        onSendUserMembershipUpdate = onSendUserMembershipUpdate,
        onSendUserCustomEmail = onSendUserCustomEmail,
        onSendUserPush = onSendUserPush,
        onRunUserExpiryCheck = onRunUserExpiryCheck,
        onCreateManualUserRich = onCreateManualUserRich,
        onClaimPendingUserRich = onClaimPendingUserRich,
        onDeleteUsersRich = onDeleteUsersRich
    )
}

private class UsersModalHolder {
    var viewingUser by mutableStateOf<UserProfile?>(null)
    var editingUser by mutableStateOf<UserProfile?>(null)
    var showCreateUserModal by mutableStateOf(false)
    var rawFieldsUser by mutableStateOf<UserProfile?>(null)
    var passwordResetUser by mutableStateOf<UserProfile?>(null)
    var sendEmailUser by mutableStateOf<UserProfile?>(null)
    var pushAlertUser by mutableStateOf<UserProfile?>(null)
    var assigningUser by mutableStateOf<UserProfile?>(null)
    var userToDelete by mutableStateOf<UserProfile?>(null)
    var showWhitelistModal by mutableStateOf(false)
    var showGoogleContactsModal by mutableStateOf(false)
    var showChunkMetaModal by mutableStateOf(false)
    var showMergeUsersModal by mutableStateOf(false)
    var showBulkDeleteConfirm by mutableStateOf(false)
}

@Composable
private fun UsersScreenModals(
    modals: UsersModalHolder,
    state: AdminUiState,
    usersById: Map<String, UserProfile>,
    selectedUids: Set<String>,
    onClearSelection: () -> Unit,
    onQueueUserUpdate: (String, Map<String, Any?>) -> Unit,
    onToggleWhitelist: (UserProfile) -> Unit,
    onAdminResetPassword: (UserProfile, String?, Boolean, Boolean, ((Boolean, String?, String?) -> Unit)?) -> Unit,
    onSendStatusEmail: (UserProfile) -> Unit,
    onSetManagedByFilter: (String?) -> Unit,
    onUpdateNotificationPref: (String, Boolean, String, Boolean) -> Unit,
    onSaveRawField: (String, String, Any?) -> Unit,
    onDeleteRawField: (String, String) -> Unit,
    onSaveRawBatch: (String, Map<String, Any?>, Set<String>) -> Unit,
    onSaveDataFieldsJson: (String, String) -> Unit,
    onCheckFcmRegistry: (String) -> Unit,
    onMergeTwoUsers: (String, String) -> Unit,
    onLoadWhitelist: () -> Unit,
    onAddWhitelistEntry: (String, String?) -> Unit,
    onRemoveWhitelistEntry: (String) -> Unit,
    onLoadChunkMeta: () -> Unit,
    onCleanChunkMeta: () -> Unit,
    onMergeChunkMetaDotFields: () -> Unit,
    onSaveChunkMetaRawJson: (String) -> Unit,
    onDeleteChunkMetaKey: (String) -> Unit,
    onSelectContactsAccount: (String) -> Unit,
    onRefreshContactsPermission: () -> Unit,
    onCompareContacts: () -> Unit,
    onToggleContactSelection: (String) -> Unit,
    onSyncSelectedContacts: () -> Unit,
    onSyncSingleUserContact: (UserProfile) -> Unit,
    onToggleContactsBridge: (Boolean) -> Unit,
    onSaveAllContactsFromJson: () -> Unit,
    onPushContactsJsonToR2: () -> Unit,
    onPullContactsJsonFromR2: () -> Unit,
    onImportContactsJson: (String) -> Unit,
    onBuildContactsExportJson: () -> Pair<String, String>,
    onSyncWaFlowBridgeNow: () -> Unit,
    onUpdateMovieRequestStatus: (MovieRequestRecord, String) -> Unit,
    onDeleteMovieRequest: (MovieRequestRecord) -> Unit,
    onRunExpiryCheck: () -> Unit,
    onShowToast: (String) -> Unit,
    onSaveNotificationPreferences: (String, NotificationPreferences, () -> Unit) -> Unit,
    onSendUserEmailRich: (UserProfile, (Boolean, String) -> Unit) -> Unit,
    onSendUserMembershipUpdate: (UserProfile, String?, (Boolean, String) -> Unit) -> Unit,
    onSendUserCustomEmail: (UserProfile, String, String, (Boolean, String) -> Unit) -> Unit,
    onSendUserPush: (UserProfile, String, String, String?, String?, Boolean, (Boolean, String) -> Unit) -> Unit,
    onRunUserExpiryCheck: (UserProfile, (Boolean, String) -> Unit) -> Unit,
    onCreateManualUserRich: (String, String, String?, String?, String, String, String?, Boolean, (Boolean, String) -> Unit) -> Unit,
    onClaimPendingUserRich: (String, String, String, String?, String?, String, String, String?, Boolean, (Boolean, String) -> Unit) -> Unit,
    onDeleteUsersRich: (List<String>, (Boolean) -> Unit) -> Unit
) {
    // Separate User View Modal
    modals.viewingUser?.let { target ->
        val fresh = usersById[target.uid] ?: target
        UserViewModal(
            user = fresh,
            allUsers = state.users,
            allContent = state.contentList,
            fcmRegistryInfo = state.fcmRegistryInfo?.takeIf { it.uid == fresh.uid },
            reviews = state.selectedUserReviews,
            isLoadingReviews = state.isLoadingUserReviews,
            onDismiss = { modals.viewingUser = null },
            onSwitchToEdit = { u ->
                modals.viewingUser = null
                modals.editingUser = u
            },
            onQueueUpdate = onQueueUserUpdate,
            onToggleWhitelist = onToggleWhitelist,
            onOpenPasswordReset = { modals.passwordResetUser = it },
            onOpenSendEmail = { modals.sendEmailUser = it },
            onOpenAssignContent = { modals.assigningUser = it },
            onCheckFcmRegistry = onCheckFcmRegistry,
            onUpdateNotificationPref = onUpdateNotificationPref,
            onSaveRawField = onSaveRawField,
            onDeleteRawField = onDeleteRawField,
            onSaveRawBatch = onSaveRawBatch,
            onSaveDataFieldsJson = onSaveDataFieldsJson,
            onUpdateMovieRequestStatus = onUpdateMovieRequestStatus,
            onDeleteMovieRequest = onDeleteMovieRequest,
            onRunExpiryCheck = onRunExpiryCheck,
            onSyncSingleContact = onSyncSingleUserContact,
            onFilterByManager = onSetManagedByFilter,
            onShowToast = onShowToast,
            isSavingNotifPrefs = state.isSavingNotifPrefs,
            onSaveNotificationPreferences = onSaveNotificationPreferences,
            isCheckingFcm = state.isCheckingFcm,
            isRunningExpiryCheck = state.isRunningExpiryCheck,
            busyActionKeys = state.busyActionKeys,
            onOpenPushModal = { modals.pushAlertUser = it },
            onRunUserExpiryCheck = { u -> onRunUserExpiryCheck(u) { _, _ -> } }
        )
    }

    // Separate User Edit Modal
    modals.editingUser?.let { target ->
        val fresh = usersById[target.uid] ?: target
        UserEditModal(
            user = fresh,
            allUsers = state.users,
            onDismiss = { modals.editingUser = null },
            onQueueUpdate = { uid, fields, alsoEmail ->
                onQueueUserUpdate(uid, fields)
                modals.editingUser = null
                if (alsoEmail) {
                    modals.sendEmailUser = fresh.copy(
                        displayName = (fields["displayName"] as? String) ?: fresh.displayName,
                        email = (fields["email"] as? String) ?: fresh.email,
                        role = (fields["role"] as? String) ?: fresh.role,
                        status = (fields["status"] as? String) ?: fresh.status,
                        expiryDate = (fields["expiryDate"] as? String)?.takeUnless { it == "__DELETE_FIELD__" }
                    )
                }
            },
            onToggleWhitelist = onToggleWhitelist,
            onOpenPasswordReset = { modals.passwordResetUser = it },
            onOpenAssignContent = { modals.assigningUser = it },
            onOpenRawFields = { modals.rawFieldsUser = it },
            busyActionKeys = state.busyActionKeys
        )
    }

    // Create User Modal (with Pending User Claim)
    if (modals.showCreateUserModal) {
        CreateOrEditUserModal(
            initialUser = null,
            allUsers = state.users,
            onDismiss = { if (!state.isCreatingUser) modals.showCreateUserModal = false },
            onCreateUser = { email, name, phone, city, role, status, expiry, conshare ->
                onCreateManualUserRich(email, name, phone, city, role, status, expiry, conshare) { ok, _ ->
                    if (ok) modals.showCreateUserModal = false
                }
            },
            onClaimPendingUser = { pendingUid, email, name, phone, city, role, status, expiry, conshare ->
                onClaimPendingUserRich(pendingUid, email, name, phone, city, role, status, expiry, conshare) { ok, _ ->
                    if (ok) modals.showCreateUserModal = false
                }
            },
            onQueueUpdate = { _, _ -> },
            onToggleWhitelist = onToggleWhitelist,
            onOpenPasswordReset = { modals.passwordResetUser = it },
            onOpenSendEmail = { modals.sendEmailUser = it },
            onOpenAssignContent = { modals.assigningUser = it },
            onOpenRawFields = { modals.rawFieldsUser = it },
            isSubmitting = state.isCreatingUser
        )
    }

    modals.rawFieldsUser?.let { target ->
        val fresh = usersById[target.uid] ?: target
        UserDataFieldsViewModal(
            user = fresh,
            allContent = state.contentList,
            fcmRegistryInfo = state.fcmRegistryInfo?.takeIf { it.uid == fresh.uid },
            onDismiss = { modals.rawFieldsUser = null },
            onSaveRawField = onSaveRawField,
            onDeleteRawField = onDeleteRawField,
            onSaveRawBatch = onSaveRawBatch,
            onSaveDataFieldsJson = onSaveDataFieldsJson,
            onCheckFcmRegistry = onCheckFcmRegistry,
            onShowToast = onShowToast
        )
    }

    modals.passwordResetUser?.let { target ->
        val fresh = usersById[target.uid] ?: target
        AdminPasswordResetModal(
            user = fresh,
            onDismiss = { modals.passwordResetUser = null },
            onResetPassword = { pw, reqReset, clearPw, onResult ->
                onAdminResetPassword(fresh, pw, reqReset, clearPw, onResult)
            }
        )
    }

    modals.sendEmailUser?.let { target ->
        val fresh = usersById[target.uid] ?: target
        SendEmailConfirmModal(
            user = fresh,
            onDismiss = { modals.sendEmailUser = null },
            onConfirmSend = {
                onSendStatusEmail(fresh)
                modals.sendEmailUser = null
            },
            isSendingEmail = state.isSendingUserEmail,
            isSendingPush = state.isSendingUserPush,
            onSendStatusEmailRich = { cb -> onSendUserEmailRich(fresh, cb) },
            onSendMembershipUpdateRich = { cb -> onSendUserMembershipUpdate(fresh, null, cb) },
            onSendCustomEmailRich = { subj, body, cb -> onSendUserCustomEmail(fresh, subj, body, cb) }
        )
    }

    modals.pushAlertUser?.let { target ->
        val fresh = usersById[target.uid] ?: target
        UserPushNotificationModal(
            user = fresh,
            isSendingPush = state.isSendingUserPush,
            isRunningExpiryCheck = state.isRunningExpiryCheck,
            onDismiss = { modals.pushAlertUser = null },
            onSendDirectPush = { t, b, btnLbl, btnUrl, alsoEmail, cb ->
                onSendUserPush(fresh, t, b, btnLbl, btnUrl, alsoEmail, cb)
            },
            onSendMembershipUpdate = { cb ->
                onSendUserMembershipUpdate(fresh, null, cb)
            },
            onRunUserExpiryCheck = { cb ->
                onRunUserExpiryCheck(fresh, cb)
            }
        )
    }

    modals.assigningUser?.let { target ->
        val fresh = usersById[target.uid] ?: target
        GranularAssignContentModal(
            user = fresh,
            contentList = state.contentList,
            onDismiss = { modals.assigningUser = null },
            onSave = { ids ->
                onQueueUserUpdate(fresh.uid, mapOf("assignedContent" to ids))
                modals.assigningUser = null
            }
        )
    }

    if (modals.showWhitelistModal) {
        PhoneWhitelistManagerModal(
            entries = state.whitelistEntries,
            users = state.users,
            onDismiss = { modals.showWhitelistModal = false },
            onRefresh = onLoadWhitelist,
            onAddEntry = onAddWhitelistEntry,
            onRemoveEntry = onRemoveWhitelistEntry
        )
    }

    if (modals.showGoogleContactsModal) {
        GoogleContactsCompareModal(
            state = state,
            onDismiss = { modals.showGoogleContactsModal = false },
            onSelectAccount = onSelectContactsAccount,
            onRefreshPermissionAndAccounts = onRefreshContactsPermission,
            onCompare = onCompareContacts,
            onToggleSelection = onToggleContactSelection,
            onSyncSelected = onSyncSelectedContacts,
            onToggleContactsBridge = onToggleContactsBridge,
            onSaveAllFromJson = onSaveAllContactsFromJson,
            onPushContactsJson = onPushContactsJsonToR2,
            onPullContactsJson = onPullContactsJsonFromR2,
            onImportContactsJson = onImportContactsJson,
            onBuildExportJson = onBuildContactsExportJson,
            onSyncBridgeNow = onSyncWaFlowBridgeNow
        )
    }

    if (modals.showChunkMetaModal) {
        ChunkMetaDocModal(
            entries = state.chunkMetaEntries,
            rawJson = state.chunkMetaRawJson,
            isLoading = state.isLoadingChunkMeta,
            onDismiss = { modals.showChunkMetaModal = false },
            onRefresh = onLoadChunkMeta,
            onCleanLegacy = onCleanChunkMeta,
            onMergeDotFields = onMergeChunkMetaDotFields,
            onSaveRawJson = onSaveChunkMetaRawJson,
            onDeleteKey = onDeleteChunkMetaKey
        )
    }

    if (modals.showMergeUsersModal) {
        MergeTwoUsersDialog(
            users = state.users,
            onDismiss = { modals.showMergeUsersModal = false },
            onMerge = { primaryUid, secondaryUid ->
                onMergeTwoUsers(primaryUid, secondaryUid)
                modals.showMergeUsersModal = false
            }
        )
    }

    if (modals.showBulkDeleteConfirm) {
        SelectableAlertDialog(
            onDismissRequest = { if (!state.isDeletingUsers) modals.showBulkDeleteConfirm = false },
            containerColor = MovizColors.BgSurface,
            title = { Text("Delete ${selectedUids.size} Users?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("This permanently deletes the selected accounts from Firebase Auth & Firestore.", color = MovizColors.TextSecondary) },
            confirmButton = {
                LoadingButton(
                    onClick = {
                        val targets = selectedUids.toList()
                        onDeleteUsersRich(targets) { ok ->
                            if (ok) {
                                onClearSelection()
                                modals.showBulkDeleteConfirm = false
                            }
                        }
                    },
                    isLoading = state.isDeletingUsers,
                    loadingText = "Deleting...",
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Delete All") }
            },
            dismissButton = {
                TextButton(onClick = { modals.showBulkDeleteConfirm = false }, enabled = !state.isDeletingUsers) { Text("Cancel") }
            }
        )
    }

    modals.userToDelete?.let { target ->
        SelectableAlertDialog(
            onDismissRequest = { if (!state.isDeletingUsers) modals.userToDelete = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Delete User?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Permanently delete ${target.effectiveName} (${target.email})?", color = MovizColors.TextSecondary) },
            confirmButton = {
                LoadingButton(
                    onClick = {
                        onDeleteUsersRich(listOf(target.uid)) { ok ->
                            if (ok) modals.userToDelete = null
                        }
                    },
                    isLoading = state.isDeletingUsers,
                    loadingText = "Deleting...",
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { modals.userToDelete = null }, enabled = !state.isDeletingUsers) { Text("Cancel", color = MovizColors.TextSecondary) }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserAdminCard(
    user: UserProfile,
    usersById: Map<String, UserProfile>,
    nowTickMs: Long,
    hasPending: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onViewDetails: () -> Unit,
    onEditClick: () -> Unit,
    onFilterManager: (String) -> Unit,
    onSyncSingleContact: () -> Unit,
    onWhatsApp: () -> Unit,
    onSendEmail: () -> Unit,
    onSendPush: () -> Unit,
    isSyncingContact: Boolean = false,
    onAssignContent: () -> Unit,
    onPasswordReset: () -> Unit,
    onDataFields: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val isOnline = remember(user.lastActive, nowTickMs) { ChunkCodec.isUserOnline(user.lastActive, nowTickMs) }
    val formattedLastActive = remember(user.lastActive, nowTickMs) { ChunkCodec.formatRelativeTime(user.lastActive) }
    val avatarRequest = remember(user.photoURL, context) {
        user.photoURL?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(128)
                .crossfade(false)
                .build()
        }
    }
    val mgrName = remember(user.managedBy, usersById) {
        user.managedBy?.let { mid -> usersById[mid]?.effectiveName ?: mid }
    }
    val referrerName = remember(user.referredBy, usersById) {
        user.referredBy?.let { rid -> usersById[rid]?.effectiveName ?: rid }
    }

    val roleTint = roleColor(user.role)
    val compactRoleLabel = when (user.role.lowercase()) {
        "selected_content" -> "Selected"
        "content_manager" -> "Content Mgr"
        "user_manager" -> "User Mgr"
        else -> roleLabel(user.role)
    }
    val statusTint = statusColor(user.status)

    val hasExpiry = !user.expiryDate.isNullOrBlank() && user.expiryDate != "null"
    val isExpiredDate = remember(user.expiryDate, user.status) {
        hasExpiry && (user.status == "expired" || ChunkCodec.isUserExpired(user.expiryDate))
    }
    val expiryLabel = when {
        !hasExpiry -> "No Expiry"
        user.expiryDate.equals("Lifetime", ignoreCase = true) -> "Lifetime"
        else -> "Exp: ${user.expiryDate!!.take(10)}"
    }
    val expiryColor = when {
        !hasExpiry -> MovizColors.TextMuted
        isExpiredDate -> MovizColors.Red
        else -> MovizColors.Emerald
    }

    val normalizedCity = remember(user.city) {
        user.city?.trim()?.takeIf { it.isNotBlank() }?.let { raw ->
            val words = raw.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (words.size > 3) words.take(3).joinToString(" ") + "…" else raw
        }
    }

    val langBadgeText = remember(user.preferredLanguage) {
        when (user.preferredLanguage?.lowercase()) {
            "en" -> "EN"
            "ur" -> "Urdu"
            "ur-roman" -> "Roman"
            null, "" -> null
            else -> user.preferredLanguage.uppercase()
        }
    }

    val hasExtraChips = user.isWhitelisted ||
        user.conshare ||
        (user.trialActivated && user.role != "trial") ||
        !langBadgeText.isNullOrBlank() ||
        user.assignedContent.isNotEmpty() ||
        hasPending ||
        !referrerName.isNullOrBlank() ||
        (!user.managedBy.isNullOrBlank() && !mgrName.isNullOrBlank())

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = if (selectionMode) onToggleSelect else onViewDetails),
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
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // LEFT COLUMN: Profile picture (top-left selection overlay + top-right FCM active pop-up overlay) -> Role mini pill -> Status mini pill
                Column(
                    modifier = Modifier.width(68.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier.size(58.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatarRequest != null) {
                            AsyncImage(
                                model = avatarRequest,
                                contentDescription = user.effectiveName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = MovizColors.BgElevated,
                                border = BorderStroke(1.dp, MovizColors.BorderMuted),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = user.effectiveName.firstOrNull()?.uppercase() ?: "?",
                                        color = MovizColors.TextSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                }
                            }
                        }

                        // Top-left selection overlay on profile icon (for non-owner users)
                        if (user.role != "owner") {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(
                                        if (isSelected) MovizColors.Emerald else Color.Black.copy(alpha = 0.72f)
                                    )
                                    .clickable(onClick = onToggleSelect),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(5.dp),
                                    color = Color.Transparent,
                                    border = BorderStroke(
                                        1.2.dp,
                                        if (isSelected) MovizColors.Emerald else Color.White.copy(alpha = 0.8f)
                                    ),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    if (isSelected) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected",
                                                tint = Color.Black,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Top-right FCM enabled notification overlay pop-up badge
                        if (user.fcmStatus == FcmStatus.ACTIVE) {
                            Surface(
                                shape = CircleShape,
                                color = MovizColors.Emerald,
                                border = BorderStroke(1.5.dp, MovizColors.BgSurface),
                                shadowElevation = 3.dp,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(20.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Icon(
                                        imageVector = Icons.Default.NotificationsActive,
                                        contentDescription = "FCM Enabled",
                                        tint = Color(0xFF022C22),
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                        }

                        // Bottom-right online pulse indicator (isolated draw-phase animation, zero parent recompositions)
                        if (isOnline) {
                            OnlinePulseDot(modifier = Modifier.align(Alignment.BottomEnd))
                        }
                    }

                    // Role in mini pill chip
                    MiniPillBadge(
                        text = compactRoleLabel,
                        bgColor = roleTint.copy(alpha = 0.16f),
                        textColor = roleTint,
                        borderColor = roleTint.copy(alpha = 0.45f)
                    )

                    // Status in mini pill chip
                    MiniPillBadge(
                        text = user.status.uppercase(),
                        bgColor = statusTint.copy(alpha = 0.16f),
                        textColor = statusTint,
                        borderColor = statusTint.copy(alpha = 0.45f)
                    )

                    // Web & Android compact icon-only badges in a single row under Status
                    if (user.web || user.isAndroidUser) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (user.web) {
                                Surface(
                                    shape = CircleShape,
                                    color = MovizColors.Blue.copy(alpha = 0.16f),
                                    border = BorderStroke(0.75.dp, MovizColors.Blue.copy(alpha = 0.45f)),
                                    modifier = Modifier.size(18.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                        Icon(
                                            imageVector = Icons.Default.Language,
                                            contentDescription = "Web",
                                            tint = MovizColors.Blue,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }
                            }
                            if (user.isAndroidUser) {
                                Surface(
                                    shape = CircleShape,
                                    color = MovizColors.Emerald.copy(alpha = 0.16f),
                                    border = BorderStroke(0.75.dp, MovizColors.Emerald.copy(alpha = 0.45f)),
                                    modifier = Modifier.size(18.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                        Icon(
                                            imageVector = Icons.Default.Android,
                                            contentDescription = "Android",
                                            tint = MovizColors.Emerald,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // RIGHT COLUMN: Name + City (priority to Name) -> Email -> Phone -> Last Active + Expiry (same row, green/red) -> Small data pill chips
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    NamePriorityCityRow(
                        name = user.effectiveName,
                        city = normalizedCity,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = if (user.email.endsWith("@moviznow.com")) "${user.phone ?: ""} (Phone)" else user.email.ifBlank { "No Email" },
                        color = MovizColors.TextSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.Phone, contentDescription = null, tint = MovizColors.TextMuted, modifier = Modifier.size(11.dp))
                        Text(
                            text = user.phone ?: "No phone",
                            color = MovizColors.TextMuted,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Same row: Last Active + Expiry Date (green/red)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = if (isOnline) MovizColors.Emerald else MovizColors.TextMuted,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = if (isOnline) "Online now" else "Active: $formattedLastActive",
                                color = if (isOnline) MovizColors.Emerald else MovizColors.TextMuted,
                                fontSize = 10.5.sp,
                                fontWeight = if (isOnline) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = expiryLabel,
                            color = expiryColor,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }

                    // Remaining data in compact mini chips pills
                    if (hasExtraChips) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (user.isWhitelisted) {
                                UserMiniDataPill(text = "Whitelisted", color = MovizColors.Emerald) {
                                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(9.dp))
                                }
                            }
                            if (user.conshare) {
                                UserMiniDataPill(text = "ConShare", color = MovizColors.Purple) {
                                    Icon(Icons.Default.Share, contentDescription = null, tint = MovizColors.Purple, modifier = Modifier.size(9.dp))
                                }
                            }
                            if (user.trialActivated && user.role != "trial") {
                                UserMiniDataPill(text = "Trial", color = Color(0xFFEAB308))
                            }
                            if (!langBadgeText.isNullOrBlank()) {
                                UserMiniDataPill(text = langBadgeText, color = MovizColors.Cyan)
                            }
                            if (user.assignedContent.isNotEmpty()) {
                                UserMiniDataPill(text = "${user.assignedContent.size} Content", color = MovizColors.Pink)
                            }
                            if (hasPending) {
                                UserMiniDataPill(text = "Unsynced", color = MovizColors.Amber)
                            }
                            if (!referrerName.isNullOrBlank()) {
                                UserMiniDataPill(text = "Ref: $referrerName", color = MovizColors.Amber)
                            }
                            if (!user.managedBy.isNullOrBlank() && !mgrName.isNullOrBlank()) {
                                UserMiniDataPill(
                                    text = "Mgr: $mgrName",
                                    color = MovizColors.Sky,
                                    modifier = Modifier.clickable { onFilterManager(user.managedBy) }
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MovizColors.Border)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onWhatsApp, enabled = !user.phone.isNullOrBlank(), modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Chat, contentDescription = "WhatsApp", tint = MovizColors.Emerald, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onSendEmail, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Email, contentDescription = "Email & Alert", tint = MovizColors.Sky, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onSendPush, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.Default.NotificationsActive,
                            contentDescription = "Send Push",
                            tint = if (user.fcmStatus == FcmStatus.ACTIVE) MovizColors.Purple else MovizColors.TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(onClick = onAssignContent, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Movie, contentDescription = "Assign Content", tint = MovizColors.Pink, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onPasswordReset, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Key, contentDescription = "Password", tint = MovizColors.Amber, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onDataFields, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Storage, contentDescription = "Data Fields", tint = MovizColors.Purple, modifier = Modifier.size(16.dp))
                    }
                    LoadingIconButton(
                        onClick = onSyncSingleContact,
                        isLoading = isSyncingContact,
                        enabled = !user.phone.isNullOrBlank(),
                        spinnerSize = 14.dp,
                        spinnerColor = MovizColors.Emerald,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = "Sync Contact", tint = MovizColors.Emerald, modifier = Modifier.size(16.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onEditClick, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MovizColors.TextPrimary, modifier = Modifier.size(16.dp))
                    }
                    if (user.role != "owner") {
                        IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NamePriorityCityRow(
    name: String,
    city: String?,
    modifier: Modifier = Modifier
) {
    if (city.isNullOrBlank()) {
        Text(
            text = name,
            color = MovizColors.TextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )
        return
    }

    Layout(
        modifier = modifier,
        content = {
            Text(
                text = name,
                color = MovizColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "• $city",
                color = MovizColors.TextMuted,
                fontSize = 11.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    ) { measurables, constraints ->
        val gapPx = 5.dp.roundToPx()
        val minCityReservePx = 42.dp.roundToPx() // Reserves ~3 chars + ellipsis when name is very long

        val nameMeasurable = measurables[0]
        val cityMeasurable = measurables[1]

        val nameNatural = nameMeasurable.maxIntrinsicWidth(constraints.maxHeight)
        val cityNatural = cityMeasurable.maxIntrinsicWidth(constraints.maxHeight)
        val maxW = if (constraints.hasBoundedWidth) constraints.maxWidth else (nameNatural + gapPx + cityNatural)

        val nameTargetMax: Int
        val cityTargetMax: Int
        if (nameNatural + gapPx + cityNatural <= maxW) {
            nameTargetMax = nameNatural
            cityTargetMax = cityNatural
        } else {
            val reservedCity = minOf(cityNatural, minCityReservePx)
            nameTargetMax = (maxW - gapPx - reservedCity).coerceAtLeast(0)
            val actualNameAlloc = minOf(nameNatural, nameTargetMax)
            cityTargetMax = (maxW - gapPx - actualNameAlloc).coerceAtLeast(0)
        }

        val namePlaceable = nameMeasurable.measure(constraints.copy(minWidth = 0, maxWidth = nameTargetMax))
        val cityRemaining = (maxW - gapPx - namePlaceable.width).coerceAtLeast(0)
        val cityPlaceable = cityMeasurable.measure(constraints.copy(minWidth = 0, maxWidth = minOf(cityTargetMax, cityRemaining)))

        val totalHeight = maxOf(namePlaceable.height, cityPlaceable.height)
        layout(maxW, totalHeight) {
            namePlaceable.placeRelative(0, (totalHeight - namePlaceable.height) / 2)
            if (cityPlaceable.width > 0) {
                cityPlaceable.placeRelative(
                    namePlaceable.width + gapPx,
                    (totalHeight - cityPlaceable.height) / 2
                )
            }
        }
    }
}

@Composable
private fun UserMiniDataPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(0.75.dp, color.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (leadingIcon != null) {
                leadingIcon()
            }
            Text(
                text = text,
                color = color,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun OnlinePulseDot(modifier: Modifier = Modifier) {
    val pulseTransition = rememberInfiniteTransition(label = "online_dot_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "online_dot_alpha"
    )
    Surface(
        shape = CircleShape,
        color = MovizColors.Emerald,
        border = BorderStroke(1.5.dp, MovizColors.BgSurface),
        modifier = modifier
            .size(11.dp)
            .graphicsLayer { alpha = pulseAlpha }
    ) {}
}
