package com.moviznow.admin.ui.components

import android.Manifest
import android.accounts.AccountManager
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.local.LocalContactsManager
import com.moviznow.admin.data.model.ChunkMetaEntry
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.FcmRegistryInfo
import com.moviznow.admin.data.model.FcmStatus
import com.moviznow.admin.data.model.GoogleContactComparisonItem
import com.moviznow.admin.data.model.MovieRequestRecord
import com.moviznow.admin.data.model.NotificationPreferences
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.data.model.UserReview
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.roleColor
import com.moviznow.admin.ui.theme.roleLabel
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

private fun mapToPrettyJson(map: Map<String, Any?>): String {
    fun toJsonVal(v: Any?): Any = when (v) {
        null -> JSONObject.NULL
        is Map<*, *> -> JSONObject().apply {
            v.forEach { (k, valItem) -> if (k != null) put(k.toString(), toJsonVal(valItem)) }
        }
        is List<*> -> JSONArray().apply { v.forEach { put(toJsonVal(it)) } }
        else -> v
    }
    return JSONObject().apply {
        map.toSortedMap().forEach { (k, v) -> put(k, toJsonVal(v)) }
    }.toString(2)
}

private fun fieldTypeLabel(v: Any?): String = when (v) {
    is Boolean -> "Boolean"
    is Number -> "Number"
    is List<*> -> "Array"
    is Map<*, *> -> "Object"
    else -> "String"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserViewModal(
    user: UserProfile,
    allUsers: List<UserProfile>,
    allContent: List<ContentItem>,
    fcmRegistryInfo: FcmRegistryInfo?,
    reviews: List<UserReview>,
    isLoadingReviews: Boolean,
    onDismiss: () -> Unit,
    onSwitchToEdit: (UserProfile) -> Unit,
    onQueueUpdate: (uid: String, fields: Map<String, Any?>) -> Unit,
    onToggleWhitelist: (UserProfile) -> Unit,
    onOpenPasswordReset: (UserProfile) -> Unit,
    onOpenSendEmail: (UserProfile) -> Unit,
    onOpenAssignContent: (UserProfile) -> Unit,
    onCheckFcmRegistry: (String) -> Unit,
    onUpdateNotificationPref: (uid: String, isFcm: Boolean, channel: String, enabled: Boolean) -> Unit,
    onSaveRawField: (String, String, Any?) -> Unit,
    onDeleteRawField: (String, String) -> Unit,
    onSaveRawBatch: (String, Map<String, Any?>, Set<String>) -> Unit,
    onSaveDataFieldsJson: (String, String) -> Unit,
    onUpdateMovieRequestStatus: (MovieRequestRecord, String) -> Unit,
    onDeleteMovieRequest: (MovieRequestRecord) -> Unit,
    onRunExpiryCheck: () -> Unit,
    onSyncSingleContact: (UserProfile) -> Unit,
    onFilterByManager: (String) -> Unit,
    onShowToast: (String) -> Unit,
    isSavingNotifPrefs: Boolean = false,
    onSaveNotificationPreferences: (uid: String, prefs: NotificationPreferences, onDone: () -> Unit) -> Unit = { _, _, done -> done() },
    isCheckingFcm: Boolean = false,
    isRunningExpiryCheck: Boolean = false,
    busyActionKeys: Set<String> = emptySet(),
    onOpenPushModal: ((UserProfile) -> Unit)? = null,
    onRunUserExpiryCheck: ((UserProfile) -> Unit)? = null
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var activeTab by remember(user.uid) { mutableIntStateOf(0) } // 0 = Profile & Access, 1 = Activity & Lists, 2 = Raw Data Fields
    var draftNotifPrefs by remember(user.uid, user.notificationPreferences) {
        mutableStateOf(user.notificationPreferences)
    }
    val hasNotifChanges =
        draftNotifPrefs.fcm != user.notificationPreferences.fcm ||
        draftNotifPrefs.androidFcm != user.notificationPreferences.androidFcm ||
        draftNotifPrefs.email != user.notificationPreferences.email

    val pulseTransition = rememberInfiniteTransition(label = "online_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(800), repeatMode = RepeatMode.Reverse),
        label = "pulse_alpha"
    )
    val isOnline = remember(user.lastActive) { ChunkCodec.isUserOnline(user.lastActive) }
    val usersById by produceState(initialValue = emptyMap<String, UserProfile>(), allUsers) {
        value = withContext(Dispatchers.Default) { allUsers.associateBy { it.uid } }
    }
    val contentById by produceState(initialValue = emptyMap<String, ContentItem>(), allContent) {
        value = withContext(Dispatchers.Default) { allContent.associateBy { it.id } }
    }
    val age = remember(user.dob) { ChunkCodec.calculateAge(user.dob) }

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        if (!user.photoURL.isNullOrBlank()) {
                            AsyncImage(
                                model = user.photoURL,
                                contentDescription = user.effectiveName,
                                modifier = Modifier.size(44.dp).clip(CircleShape)
                            )
                        } else {
                            Surface(shape = CircleShape, color = MovizColors.BgElevated, modifier = Modifier.size(44.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        user.effectiveName.firstOrNull()?.uppercase() ?: "?",
                                        color = MovizColors.Emerald,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp
                                    )
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = user.effectiveName,
                                    color = MovizColors.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isOnline) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .alpha(pulseAlpha)
                                            .clip(CircleShape)
                                            .background(MovizColors.Emerald)
                                    )
                                }
                                if (user.uid.startsWith("pending_")) {
                                    StatusBadge(text = "Pending Auth", color = MovizColors.Amber)
                                }
                            }
                            Text(
                                text = listOfNotNull(
                                    user.city?.takeIf { it.isNotBlank() },
                                    if (user.email.endsWith("@moviznow.com")) "${user.phone ?: ""} (Phone)" else user.email.ifBlank { null }
                                ).joinToString(" • ").ifBlank { user.phone ?: "No Contact" },
                                color = MovizColors.TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = MovizColors.TextSecondary)
                    }
                }

                TabRow(selectedTabIndex = activeTab, containerColor = MovizColors.BgElevated, contentColor = MovizColors.Emerald) {
                    Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Profile & Access", fontSize = 11.sp) })
                    Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Activity & Lists", fontSize = 11.sp) })
                    Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("Raw Data (${user.rawFields.size})", fontSize = 11.sp) })
                }

                when (activeTab) {
                    0 -> {
                        // ==================== TAB 0: PROFILE & ACCESS ====================
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 480.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item("identity") {
                                // Identity & Quick Status Card
                                Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            StatusBadge(text = roleLabel(user.role), color = roleColor(user.role))
                                            StatusBadge(text = user.status.uppercase(), color = statusColor(user.status))
                                        }
                                        OutlinedButton(
                                            onClick = { onOpenPasswordReset(user) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(13.dp), tint = MovizColors.Amber)
                                            Text(" Reset / Set PW", fontSize = 10.sp, color = MovizColors.Amber)
                                        }
                                    }

                                    // Copyable UID
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                clipboard.setText(AnnotatedString(user.uid))
                                                onShowToast("Copied UID: ${user.uid}")
                                            },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("UID: ${user.uid}", color = MovizColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy UID", tint = MovizColors.Sky, modifier = Modifier.size(14.dp))
                                    }

                                    // Phone + Whitelist toggle
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Phone: ${user.phone ?: "Not set"}", color = MovizColors.TextPrimary, fontSize = 12.sp)
                                        if (!user.phone.isNullOrBlank()) {
                                            val wlBusy = "wl_${user.uid}" in busyActionKeys
                                            FilterChip(
                                                selected = user.isWhitelisted,
                                                enabled = !wlBusy,
                                                onClick = { onToggleWhitelist(user) },
                                                leadingIcon = if (wlBusy) {
                                                    { CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.5.dp, color = MovizColors.Emerald) }
                                                } else null,
                                                label = { Text(if (wlBusy) "Updating..." else if (user.isWhitelisted) "Whitelisted ✓" else "Whitelist Phone", fontSize = 10.sp) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MovizColors.Emerald.copy(alpha = 0.2f),
                                                    selectedLabelColor = MovizColors.Emerald
                                                )
                                            )
                                        }
                                    }

                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (user.isWebUser) StatusBadge(text = "Web", color = MovizColors.Blue)
                                        if (user.isAndroidUser) StatusBadge(text = "Android", color = MovizColors.Emerald)
                                        if (user.conshare) StatusBadge(text = "ConShare", color = MovizColors.Purple)
                                        if (user.isGoogleUser) StatusBadge(text = "Google Auth", color = MovizColors.Sky)
                                        if (!user.preferredLanguage.isNullOrBlank()) StatusBadge(text = "Lang: ${user.preferredLanguage}", color = MovizColors.TextSecondary)
                                    }

                                    user.webDevice?.let { w ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MovizColors.Blue.copy(alpha = 0.08f),
                                            border = BorderStroke(1.dp, MovizColors.Blue.copy(alpha = 0.25f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text("Web Device", color = MovizColors.Blue, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                Text(
                                                    "${w.deviceName} • Model: ${w.model}",
                                                    color = MovizColors.TextPrimary,
                                                    fontSize = 11.sp
                                                )
                                                Text(
                                                    "OS: ${w.osName} ${w.osVersion} (${w.osType}) • RAM: ${w.ram} • ROM: ${w.rom}",
                                                    color = MovizColors.TextSecondary,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                    }
                                    user.androidDevice?.let { a ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MovizColors.Emerald.copy(alpha = 0.08f),
                                            border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.25f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text("Android Device", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                Text(
                                                    "${a.deviceName} • Model: ${a.model}",
                                                    color = MovizColors.TextPrimary,
                                                    fontSize = 11.sp
                                                )
                                                Text(
                                                    "OS: ${a.osName} ${a.androidVersion} • RAM: ${a.ram} • ROM: ${a.rom}",
                                                    color = MovizColors.TextSecondary,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                    }
                                    if (user.webDevice == null && user.androidDevice == null && (!user.deviceOs.isNullOrBlank() || !user.deviceModel.isNullOrBlank())) {
                                        Text(
                                            "Device: ${user.deviceOs ?: ""} ${user.deviceModel ?: ""}${if (!user.deviceType.isNullOrBlank()) " (${user.deviceType})" else ""}".trim(),
                                            color = MovizColors.TextSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Text("Joined: ${ChunkCodec.formatLocalDateTime(user.createdAt, fallback = "Unknown")}", color = MovizColors.TextSecondary, fontSize = 11.sp)

                                    if (!user.gender.isNullOrBlank() || !user.dob.isNullOrBlank()) {
                                        Text(
                                            "Gender: ${user.gender ?: "N/A"} • DOB: ${user.dob ?: "N/A"}" + if (age != null) " ($age yrs)" else "",
                                            color = MovizColors.TextSecondary,
                                            fontSize = 11.sp
                                        )
                                    }

                                    if (user.expiryDate == "Lifetime") {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MovizColors.Amber.copy(alpha = 0.16f),
                                            border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.4f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Lifetime Access", color = MovizColors.Amber, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(8.dp))
                                        }
                                    } else {
                                        Text(
                                            "Expiry: ${ChunkCodec.formatExpiryDisplay(user.expiryDate, "None")}",
                                            color = if (user.status == "expired") MovizColors.Red else MovizColors.Emerald,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp
                                        )
                                    }
                                    }
                                }
                            }

                            item("notif") {
                                // Notification Services Configured
                                Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Notification Services Configured", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        LoadingOutlinedButton(
                                            onClick = { onCheckFcmRegistry(user.uid) },
                                            isLoading = isCheckingFcm,
                                            loadingText = "Checking...",
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) { Text("Check fcm_tokens", fontSize = 10.sp, color = MovizColors.Emerald) }
                                    }
                                    val prefs = draftNotifPrefs
                                    val webReg = fcmRegistryInfo?.webRegistered ?: user.hasWebRegistryFcm
                                    val androidReg = fcmRegistryInfo?.androidRegistered ?: user.hasAndroidRegistryFcm
                                    val webStatusText = when {
                                        webReg && prefs.fcm.enabled -> "Active (Registered)"
                                        webReg -> "Disabled (Registered)"
                                        !prefs.fcm.enabled -> "Not Reg (Off)"
                                        else -> "Not Reg"
                                    }
                                    val androidStatusText = when {
                                        androidReg && prefs.androidFcm.all -> "Active (Registered)"
                                        androidReg -> "Disabled (Registered)"
                                        !prefs.androidFcm.all -> "Not Reg (Off)"
                                        else -> "Not Reg"
                                    }
                                    Text(
                                        text = "Web FCM: $webStatusText • Android FCM: $androidStatusText",
                                        color = MovizColors.TextSecondary,
                                        fontSize = 11.sp
                                    )
                                    if (fcmRegistryInfo != null) {
                                        val hasUserTokens = fcmRegistryInfo.webRegistered || fcmRegistryInfo.androidRegistered
                                        Text(
                                            if (hasUserTokens) {
                                                "fcm_tokens: FOUND (${fcmRegistryInfo.tokenPreview}) • Web=${if (fcmRegistryInfo.webRegistered) "Yes" else "No"}, Android=${if (fcmRegistryInfo.androidRegistered) "Yes" else "No"}"
                                            } else {
                                                "fcm_tokens: NOT FOUND (User Web/Android)"
                                            },
                                            color = if (hasUserTokens) MovizColors.Emerald else MovizColors.Amber,
                                            fontSize = 11.sp
                                        )
                                    }

                                    HorizontalDivider(color = MovizColors.Border)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column {
                                            Text("Web Push (FCM) Master", color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = if (webReg) {
                                                    if (prefs.fcm.enabled) "Web token registered • Active" else "Web token registered • Disabled"
                                                } else {
                                                    "Not registered in fcm_tokens"
                                                },
                                                color = if (webReg && prefs.fcm.enabled) MovizColors.Emerald else if (webReg) MovizColors.Amber else MovizColors.TextMuted,
                                                fontSize = 10.sp
                                            )
                                        }
                                        Switch(
                                            checked = prefs.fcm.enabled,
                                            onCheckedChange = { draftNotifPrefs = draftNotifPrefs.copy(fcm = draftNotifPrefs.fcm.copy(enabled = it)) },
                                            colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Purple)
                                        )
                                    }
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChip(selected = prefs.fcm.newContent, onClick = { draftNotifPrefs = draftNotifPrefs.copy(fcm = draftNotifPrefs.fcm.copy(newContent = !prefs.fcm.newContent)) }, label = { Text("New Content", fontSize = 10.sp) })
                                        FilterChip(selected = prefs.fcm.membership, onClick = { draftNotifPrefs = draftNotifPrefs.copy(fcm = draftNotifPrefs.fcm.copy(membership = !prefs.fcm.membership)) }, label = { Text("Membership", fontSize = 10.sp) })
                                        FilterChip(selected = prefs.fcm.orders, onClick = { draftNotifPrefs = draftNotifPrefs.copy(fcm = draftNotifPrefs.fcm.copy(orders = !prefs.fcm.orders)) }, label = { Text("Orders", fontSize = 10.sp) })
                                    }

                                    HorizontalDivider(color = MovizColors.Border.copy(alpha = 0.5f))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column {
                                            Text("Android Push (FCM) Master", color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = if (androidReg) {
                                                    if (prefs.androidFcm.all) "Android token registered • Active" else "Android token registered • Disabled"
                                                } else {
                                                    "Not registered in fcm_tokens"
                                                },
                                                color = if (androidReg && prefs.androidFcm.all) MovizColors.Emerald else if (androidReg) MovizColors.Amber else MovizColors.TextMuted,
                                                fontSize = 10.sp
                                            )
                                        }
                                        Switch(
                                            checked = prefs.androidFcm.all,
                                            onCheckedChange = { enabled ->
                                                val nextAndroid = draftNotifPrefs.androidFcm.copy(all = enabled)
                                                draftNotifPrefs = draftNotifPrefs.copy(
                                                    androidFcm = nextAndroid,
                                                    androidChannels = nextAndroid.toCompactMap()
                                                )
                                            },
                                            colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald)
                                        )
                                    }
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChip(
                                            selected = prefs.androidFcm.content,
                                            onClick = {
                                                val nextAndroid = draftNotifPrefs.androidFcm.copy(content = !prefs.androidFcm.content)
                                                draftNotifPrefs = draftNotifPrefs.copy(androidFcm = nextAndroid, androidChannels = nextAndroid.toCompactMap())
                                            },
                                            label = { Text("New Content", fontSize = 10.sp) }
                                        )
                                        FilterChip(
                                            selected = prefs.androidFcm.membership,
                                            onClick = {
                                                val nextAndroid = draftNotifPrefs.androidFcm.copy(membership = !prefs.androidFcm.membership)
                                                draftNotifPrefs = draftNotifPrefs.copy(androidFcm = nextAndroid, androidChannels = nextAndroid.toCompactMap())
                                            },
                                            label = { Text("Membership", fontSize = 10.sp) }
                                        )
                                        FilterChip(
                                            selected = prefs.androidFcm.orders,
                                            onClick = {
                                                val nextAndroid = draftNotifPrefs.androidFcm.copy(orders = !prefs.androidFcm.orders)
                                                draftNotifPrefs = draftNotifPrefs.copy(androidFcm = nextAndroid, androidChannels = nextAndroid.toCompactMap())
                                            },
                                            label = { Text("Orders", fontSize = 10.sp) }
                                        )
                                        FilterChip(
                                            selected = prefs.androidFcm.general,
                                            onClick = {
                                                val nextAndroid = draftNotifPrefs.androidFcm.copy(general = !prefs.androidFcm.general)
                                                draftNotifPrefs = draftNotifPrefs.copy(androidFcm = nextAndroid, androidChannels = nextAndroid.toCompactMap())
                                            },
                                            label = { Text("General", fontSize = 10.sp) }
                                        )
                                    }

                                    HorizontalDivider(color = MovizColors.Border.copy(alpha = 0.5f))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Email Notifications Master", color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        Switch(
                                            checked = prefs.email.enabled,
                                            onCheckedChange = { draftNotifPrefs = draftNotifPrefs.copy(email = draftNotifPrefs.email.copy(enabled = it)) },
                                            colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Sky)
                                        )
                                    }
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChip(selected = prefs.email.loginAlerts, onClick = { draftNotifPrefs = draftNotifPrefs.copy(email = draftNotifPrefs.email.copy(loginAlerts = !prefs.email.loginAlerts)) }, label = { Text("Login Alerts", fontSize = 10.sp) })
                                        FilterChip(selected = prefs.email.newContent, onClick = { draftNotifPrefs = draftNotifPrefs.copy(email = draftNotifPrefs.email.copy(newContent = !prefs.email.newContent)) }, label = { Text("New Content", fontSize = 10.sp) })
                                        FilterChip(selected = prefs.email.membership, onClick = { draftNotifPrefs = draftNotifPrefs.copy(email = draftNotifPrefs.email.copy(membership = !prefs.email.membership)) }, label = { Text("Membership", fontSize = 10.sp) })
                                        FilterChip(selected = prefs.email.orders, onClick = { draftNotifPrefs = draftNotifPrefs.copy(email = draftNotifPrefs.email.copy(orders = !prefs.email.orders)) }, label = { Text("Orders", fontSize = 10.sp) })
                                    }
                                    Button(
                                        onClick = {
                                            if (!isSavingNotifPrefs) {
                                                onSaveNotificationPreferences(user.uid, draftNotifPrefs) {}
                                            }
                                        },
                                        enabled = !isSavingNotifPrefs && hasNotifChanges,
                                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (isSavingNotifPrefs) {
                                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = Color(0xFF022C22))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Saving...", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        } else {
                                            Text(if (hasNotifChanges) "Save Notification Settings" else "Notification Settings Saved", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                            }

                            // Management & Permissions
                            if (user.permissions.isNotEmpty() || user.isUserManager || !user.managedBy.isNullOrBlank()) {
                                item("mgmt") {
                                    Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("Management & Access", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            if (user.isUserManager) StatusBadge(text = "User Manager", color = MovizColors.Purple)
                                            if (!user.managedBy.isNullOrBlank()) {
                                                val mgr = usersById[user.managedBy]
                                                Text(
                                                    text = "Managed By: ${mgr?.effectiveName ?: user.managedBy} (tap to filter)",
                                                    color = MovizColors.Sky,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.clickable {
                                                        onFilterByManager(user.managedBy)
                                                        onDismiss()
                                                    }
                                                )
                                            }
                                            if (user.permissions.isNotEmpty()) {
                                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    user.permissions.forEach { p -> StatusBadge(text = p, color = MovizColors.Emerald) }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item("assigned") {
                                // Assigned Content with inline X unassign
                                Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("Assigned Content (${user.assignedContent.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            OutlinedButton(
                                                onClick = { onOpenAssignContent(user) },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) { Text("+ Manage", fontSize = 11.sp, color = MovizColors.Pink) }
                                        }
                                        if (user.assignedContent.isEmpty()) {
                                            Text("No individual assigned content", color = MovizColors.TextMuted, fontSize = 11.sp)
                                        } else {
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                user.assignedContent.forEach { rawId ->
                                                    val parts = rawId.split(":")
                                                    val contentId = parts.firstOrNull().orEmpty()
                                                    val seasonKey = parts.getOrNull(1)
                                                    val c = contentById[contentId]
                                                    val label = buildString {
                                                        append(c?.title ?: contentId)
                                                        if (seasonKey != null) {
                                                            val sNum = c?.seasons?.find { it.id == seasonKey || "s${it.seasonNumber}" == seasonKey }?.seasonNumber
                                                            append(" - ${if (sNum != null) "Season $sNum" else seasonKey}")
                                                        }
                                                    }
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = MovizColors.Pink.copy(alpha = 0.16f),
                                                        border = BorderStroke(1.dp, MovizColors.Pink.copy(alpha = 0.35f))
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                            modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 3.dp, bottom = 3.dp)
                                                        ) {
                                                            Text(label, color = MovizColors.Pink, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                            Icon(
                                                                Icons.Default.Close,
                                                                contentDescription = "Unassign",
                                                                tint = MovizColors.Red,
                                                                modifier = Modifier
                                                                    .size(14.dp)
                                                                    .clickable {
                                                                        val updated = user.assignedContent.filterNot { it == rawId }
                                                                        onQueueUpdate(user.uid, mapOf("assignedContent" to updated))
                                                                    }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item("requests") {
                                // User's Movie Requests
                                Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Movie Requests (${user.movieRequests.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        if (user.movieRequests.isEmpty()) {
                                            Text("No movie/series requests", color = MovizColors.TextMuted, fontSize = 11.sp)
                                        } else {
                                            user.movieRequests.forEach { req ->
                                                val enrichedReq = req.copy(requestedBy = listOf(user.uid))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text("${req.title} (${req.type.uppercase()})", color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                                        Text("Status: ${req.status.uppercase()}", color = statusColor(req.status), fontSize = 10.sp)
                                                    }
                                                    Row {
                                                        TextButton(onClick = { onUpdateMovieRequestStatus(enrichedReq, "added") }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                                                            Text("Added", fontSize = 10.sp, color = MovizColors.Emerald)
                                                        }
                                                        TextButton(onClick = { onUpdateMovieRequestStatus(enrichedReq, "rejected") }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                                                            Text("Reject", fontSize = 10.sp, color = MovizColors.Amber)
                                                        }
                                                        IconButton(onClick = { onDeleteMovieRequest(enrichedReq) }, modifier = Modifier.size(24.dp)) {
                                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red, modifier = Modifier.size(14.dp))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item("reviews") {
                                // App Rating & Reviews
                                Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("App Rating & Reviews (${reviews.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        if (isLoadingReviews) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MovizColors.Emerald, strokeWidth = 2.dp)
                                        } else if (reviews.isEmpty()) {
                                            Text("No reviews submitted by this user", color = MovizColors.TextMuted, fontSize = 11.sp)
                                        } else {
                                            reviews.forEach { rev ->
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Default.Star, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(14.dp))
                                                    Text("${rev.rating}/5", color = MovizColors.Amber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                    Text(rev.comment.ifBlank { "Rated" }, color = MovizColors.TextSecondary, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        // ==================== TAB 1: ACTIVITY & LISTS ====================
                        val favTitles = remember(user.favorites, contentById) {
                            user.favorites.map { id -> contentById[id]?.title ?: id }
                        }
                        val wlTitles = remember(user.watchLater, contentById) {
                            user.watchLater.map { id -> contentById[id]?.title ?: id }
                        }
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 480.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item("telemetry") {
                                Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("Telemetry & Presence", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            LoadingOutlinedButton(
                                                onClick = {
                                                    if (onRunUserExpiryCheck != null) onRunUserExpiryCheck(user)
                                                    else onRunExpiryCheck()
                                                },
                                                isLoading = isRunningExpiryCheck,
                                                loadingText = "Checking...",
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) { Text("Check Expiry", fontSize = 10.sp, color = MovizColors.Sky) }
                                        }
                                        Text(
                                            "Last Active: ${if (isOnline) "Online now" else ChunkCodec.formatRelativeTime(user.lastActive)} • Sessions: ${user.sessionsCount} • Time: Web ${ChunkCodec.formatTimeSpent(user.timeSpent)} • Android ${ChunkCodec.formatTimeSpent(user.androidTimeSpent)}",
                                            color = if (isOnline) MovizColors.Emerald else MovizColors.TextSecondary,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }

                            item("favorites") {
                                Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Favorites (${favTitles.size})", color = MovizColors.Pink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        if (favTitles.isEmpty()) Text("No favorites saved", color = MovizColors.TextMuted, fontSize = 11.sp)
                                        else favTitles.forEachIndexed { i, t -> Text("${i + 1}. $t", color = MovizColors.TextSecondary, fontSize = 11.sp) }
                                    }
                                }
                            }

                            item("watch_later") {
                                Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Watch Later (${wlTitles.size})", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        if (wlTitles.isEmpty()) Text("Watch Later is empty", color = MovizColors.TextMuted, fontSize = 11.sp)
                                        else wlTitles.forEachIndexed { i, t -> Text("${i + 1}. $t", color = MovizColors.TextSecondary, fontSize = 11.sp) }
                                    }
                                }
                            }

                            item("clicks") {
                                val legacyWebFromClickHistory = user.clickHistory.filter { legacy ->
                                    legacy.platform.equals("web", ignoreCase = true) && user.webClickHistory.none { w ->
                                        (legacy.id.isNotBlank() && legacy.id != "unknown" && w.id == legacy.id) ||
                                            w.title.trim().equals(legacy.title.trim(), ignoreCase = true)
                                    }
                                }
                                val webList = (user.webClickHistory + legacyWebFromClickHistory).take(5)
                                val androidList = user.clickHistory.filter { !it.platform.equals("web", ignoreCase = true) }.take(5)

                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Text("Web Click History (Last 5)", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                StatusBadge(text = "WEB • ${webList.size}", color = MovizColors.Sky)
                                            }
                                            if (webList.isEmpty()) {
                                                Text("No web clicks recorded", color = MovizColors.TextMuted, fontSize = 11.sp)
                                            } else {
                                                webList.forEach { ch ->
                                                    val displayTitle = contentById[ch.id]?.title?.takeIf { it.isNotBlank() } ?: ch.title
                                                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                            Text("• $displayTitle", color = MovizColors.TextSecondary, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                            StatusBadge(text = "${ch.clicks}x", color = MovizColors.Sky)
                                                        }
                                                        if (ch.links.isNotEmpty()) {
                                                            val linksText = ch.links.entries.joinToString(", ") { (k, v) -> "$k ($v)" }
                                                            Text(
                                                                "   Links: $linksText",
                                                                color = MovizColors.TextMuted,
                                                                fontSize = 10.sp
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Text("Android Click History (Last 5)", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                StatusBadge(text = "ANDROID • ${androidList.size}", color = MovizColors.Emerald)
                                            }
                                            if (androidList.isEmpty()) {
                                                Text("No Android clicks recorded", color = MovizColors.TextMuted, fontSize = 11.sp)
                                            } else {
                                                androidList.forEach { ch ->
                                                    val displayTitle = contentById[ch.id]?.title?.takeIf { it.isNotBlank() } ?: ch.title
                                                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                            Text("• $displayTitle", color = MovizColors.TextSecondary, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                            StatusBadge(text = "${ch.clicks}x", color = MovizColors.Emerald)
                                                        }
                                                        if (ch.links.isNotEmpty()) {
                                                            val linksText = ch.links.entries.joinToString(", ") { (k, v) -> "$k ($v)" }
                                                            Text(
                                                                "   Links: $linksText",
                                                                color = MovizColors.TextMuted,
                                                                fontSize = 10.sp
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item("reported_links") {
                                Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Reported Links (${user.reportedLinks.size})", color = MovizColors.Red, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        if (user.reportedLinks.isEmpty()) {
                                            Text("No reported links", color = MovizColors.TextMuted, fontSize = 11.sp)
                                        } else {
                                            user.reportedLinks.take(15).forEach { rawRl ->
                                                val rl = ChunkCodec.hydrateReportedLink(rawRl, contentById)
                                                val platTag = if (rl.platform.equals("a", ignoreCase = true)) "A" else "W"
                                                Text("• [${platTag}] ${rl.contentTitle} - ${rl.linkName} [${rl.status.uppercase()}]", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        // ==================== TAB 2: ALL FIELDS (DATA INSPECTOR & RAW JSON) ====================
                        UserAllFieldsTabContent(
                            user = user,
                            onSaveRawField = onSaveRawField,
                            onDeleteRawField = onDeleteRawField,
                            onSaveRawBatch = onSaveRawBatch,
                            onSaveDataFieldsJson = onSaveDataFieldsJson,
                            onShowToast = onShowToast
                        )
                    }
                }

                // View Footer Actions (always visible)
                HorizontalDivider(color = MovizColors.Border)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val digits = ChunkCodec.standardizePhone(user.phone).removePrefix("+")
                            if (digits.isNotBlank()) {
                                val msg = Uri.encode(ChunkCodec.buildMembershipWhatsAppMessage(user))
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits?text=$msg")))
                            } else {
                                onShowToast("User has no valid phone number")
                            }
                        }
                    ) {
                        Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Emerald)
                        Text(" WhatsApp", fontSize = 11.sp, color = MovizColors.Emerald)
                    }
                    OutlinedButton(onClick = { onOpenSendEmail(user) }) {
                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Sky)
                        Text(" Email / Alert", fontSize = 11.sp, color = MovizColors.Sky)
                    }
                    if (onOpenPushModal != null) {
                        OutlinedButton(onClick = { onOpenPushModal(user) }) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Purple)
                            Text(" Push", fontSize = 11.sp, color = MovizColors.Purple)
                        }
                    }
                    LoadingOutlinedButton(
                        onClick = { onSyncSingleContact(user) },
                        isLoading = "contact_${user.uid}" in busyActionKeys,
                        loadingText = "Syncing..."
                    ) {
                        Icon(Icons.Default.Contacts, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Amber)
                        Text(" Sync Contact", fontSize = 11.sp, color = MovizColors.Amber)
                    }
                    Button(
                        onClick = {
                            onDismiss()
                            onSwitchToEdit(user)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text(" Edit User", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun UserAllFieldsTabContent(
    user: UserProfile,
    onSaveRawField: (String, String, Any?) -> Unit,
    onDeleteRawField: (String, String) -> Unit,
    onSaveRawBatch: (String, Map<String, Any?>, Set<String>) -> Unit,
    onSaveDataFieldsJson: (String, String) -> Unit,
    onShowToast: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var showRawJsonEditor by remember(user.uid) { mutableStateOf(false) }
    var rawJsonText by remember(user.uid, user.rawFields) { mutableStateOf("") }
    LaunchedEffect(showRawJsonEditor, user.uid, user.rawFields) {
        if (showRawJsonEditor && rawJsonText.isEmpty()) {
            rawJsonText = withContext(Dispatchers.Default) { mapToPrettyJson(user.rawFields) }
        }
    }
    var typeFilter by remember { mutableStateOf("All") }
    var fieldSearch by remember { mutableStateOf("") }
    var newKey by remember { mutableStateOf("") }
    var newVal by remember { mutableStateOf("") }
    var newType by remember { mutableStateOf("String") }
    var editingKey by remember { mutableStateOf<String?>(null) }
    var editingVal by remember { mutableStateOf("") }
    val expandedKeys = remember { mutableStateMapOf<String, Boolean>() }
    var stagedUpdates by remember(user.uid) { mutableStateOf<Map<String, Any?>>(emptyMap()) }
    var stagedDeletes by remember(user.uid) { mutableStateOf<Set<String>>(emptySet()) }

    val mergedFields = remember(user.rawFields, stagedUpdates, stagedDeletes) {
        val m = user.rawFields.toMutableMap()
        stagedDeletes.forEach { m.remove(it) }
        m.putAll(stagedUpdates)
        m
    }

    val filteredFields by produceState(initialValue = emptyList<Map.Entry<String, Any?>>(), mergedFields, fieldSearch, typeFilter) {
        value = withContext(Dispatchers.Default) {
            val q = fieldSearch.trim().lowercase()
            mergedFields.entries
                .filter { typeFilter == "All" || fieldTypeLabel(it.value) == typeFilter }
                .filter { q.isEmpty() || it.key.lowercase().contains(q) || it.value.toString().lowercase().contains(q) }
                .sortedBy { it.key }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            FilterChip(
                selected = showRawJsonEditor,
                onClick = { showRawJsonEditor = !showRawJsonEditor },
                label = { Text(if (showRawJsonEditor) "Back to Fields List" else "Raw JSON Editor", fontSize = 11.sp) }
            )
            Text("${filteredFields.size} / ${mergedFields.size} fields", color = MovizColors.TextMuted, fontSize = 11.sp)
        }

        if (showRawJsonEditor) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = {
                    runCatching { rawJsonText = JSONObject(rawJsonText).toString(2) }
                        .onFailure { onShowToast("Invalid JSON: ${it.message}") }
                }) { Text("Prettify", fontSize = 11.sp) }
                OutlinedButton(onClick = {
                    clipboard.setText(AnnotatedString(rawJsonText))
                    onShowToast("JSON copied")
                }) { Text("Copy JSON", fontSize = 11.sp) }
                Button(
                    onClick = { onSaveDataFieldsJson(user.uid, rawJsonText) },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Apply JSON", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
            OutlinedTextField(
                value = rawJsonText,
                onValueChange = { rawJsonText = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = MovizColors.TextPrimary)
            )
        } else {
            if (stagedUpdates.isNotEmpty() || stagedDeletes.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MovizColors.Amber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${stagedUpdates.size + stagedDeletes.size} staged change(s)", color = MovizColors.Amber, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = {
                                stagedUpdates = emptyMap()
                                stagedDeletes = emptySet()
                            }) { Text("Discard", fontSize = 11.sp, color = MovizColors.Red) }
                            Button(
                                onClick = {
                                    onSaveRawBatch(user.uid, stagedUpdates, stagedDeletes)
                                    stagedUpdates = emptyMap()
                                    stagedDeletes = emptySet()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) { Text("Save All Changes", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }

            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("All", "String", "Number", "Boolean", "Array", "Object").forEach { t ->
                    FilterChip(selected = typeFilter == t, onClick = { typeFilter = t }, label = { Text(t, fontSize = 10.sp) })
                }
            }

            OutlinedTextField(
                value = fieldSearch,
                onValueChange = { fieldSearch = it },
                placeholder = { Text("Search field key or value...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filteredFields, key = { it.key }) { entry ->
                    val isEditing = editingKey == entry.key
                    val typeLbl = fieldTypeLabel(entry.value)
                    val isExpandable = typeLbl == "Array" || typeLbl == "Object"
                    val isExpanded = expandedKeys[entry.key] == true
                    Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                    Text(entry.key, color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                                    StatusBadge(text = typeLbl, color = MovizColors.Sky)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (entry.value is Boolean) {
                                        Switch(
                                            checked = entry.value == true,
                                            onCheckedChange = { b -> stagedUpdates = stagedUpdates + (entry.key to b) },
                                            colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald)
                                        )
                                    }
                                    if (isExpandable) {
                                        IconButton(onClick = { expandedKeys[entry.key] = !isExpanded }, modifier = Modifier.size(26.dp)) {
                                            Icon(if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = MovizColors.TextSecondary, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                    IconButton(onClick = {
                                        editingKey = if (isEditing) null else entry.key
                                        editingVal = entry.value?.toString().orEmpty()
                                    }, modifier = Modifier.size(26.dp)) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit Field", tint = MovizColors.Sky, modifier = Modifier.size(15.dp))
                                    }
                                    IconButton(onClick = { stagedDeletes = stagedDeletes + entry.key }, modifier = Modifier.size(26.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = "Stage Delete", tint = MovizColors.Red, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                            if (isEditing) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(value = editingVal, onValueChange = { editingVal = it }, singleLine = true, modifier = Modifier.weight(1f))
                                    Button(onClick = {
                                        val parsed: Any = when {
                                            editingVal.equals("true", true) -> true
                                            editingVal.equals("false", true) -> false
                                            editingVal.toLongOrNull() != null -> editingVal.toLong()
                                            editingVal.toDoubleOrNull() != null -> editingVal.toDouble()
                                            else -> editingVal
                                        }
                                        stagedUpdates = stagedUpdates + (entry.key to parsed)
                                        editingKey = null
                                    }) { Text("Stage", fontSize = 11.sp) }
                                }
                            } else {
                                Text(
                                    text = if (isExpanded && entry.value is Map<*, *>) {
                                        @Suppress("UNCHECKED_CAST")
                                        mapToPrettyJson(entry.value as Map<String, Any?>)
                                    } else {
                                        entry.value?.toString() ?: "null"
                                    },
                                    color = MovizColors.TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = if (isExpanded) 25 else 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MovizColors.Border)
            Text("Add / Override Field", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("String", "Number", "Boolean", "JSON").forEach { t ->
                    FilterChip(selected = newType == t, onClick = { newType = t }, label = { Text(t, fontSize = 10.sp) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = newKey, onValueChange = { newKey = it }, label = { Text("Key") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = newVal, onValueChange = { newVal = it }, label = { Text("Value") }, singleLine = true, modifier = Modifier.weight(1.2f))
                Button(onClick = {
                    if (newKey.isNotBlank()) {
                        val parsed: Any? = when (newType) {
                            "Boolean" -> newVal.equals("true", true)
                            "Number" -> newVal.toLongOrNull() ?: newVal.toDoubleOrNull() ?: 0
                            "JSON" -> runCatching {
                                if (newVal.trim().startsWith("[")) {
                                    val arr = JSONArray(newVal)
                                    (0 until arr.length()).map { arr.opt(it) }
                                } else {
                                    val obj = JSONObject(newVal)
                                    buildMap<String, Any?> {
                                        obj.keys().forEach { k -> put(k, obj.opt(k)) }
                                    }
                                }
                            }.getOrElse { newVal }
                            else -> newVal
                        }
                        stagedUpdates = stagedUpdates + (newKey.trim() to parsed)
                        newKey = ""
                        newVal = ""
                    }
                }) { Text("Add", fontSize = 11.sp) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserEditModal(
    user: UserProfile,
    allUsers: List<UserProfile>,
    onDismiss: () -> Unit,
    onQueueUpdate: (uid: String, fields: Map<String, Any?>, notifyEmail: Boolean) -> Unit,
    onToggleWhitelist: (UserProfile) -> Unit,
    onOpenPasswordReset: (UserProfile) -> Unit,
    onOpenAssignContent: (UserProfile) -> Unit,
    onOpenRawFields: (UserProfile) -> Unit,
    busyActionKeys: Set<String> = emptySet()
) {
    var displayName by remember(user.uid) { mutableStateOf(user.displayName) }
    var email by remember(user.uid) { mutableStateOf(user.email) }
    var role by remember(user.uid) { mutableStateOf(user.role) }
    var status by remember(user.uid) { mutableStateOf(user.status) }
    var expiryDate by remember(user.uid) { mutableStateOf(ChunkCodec.getExpiryDateInputValue(user.expiryDate)) }
    var phone by remember(user.uid) { mutableStateOf(user.phone.orEmpty()) }
    var city by remember(user.uid) { mutableStateOf(user.city.orEmpty()) }
    var gender by remember(user.uid) { mutableStateOf(user.gender.orEmpty()) }
    var dob by remember(user.uid) { mutableStateOf(user.dob.orEmpty()) }
    var conshare by remember(user.uid) { mutableStateOf(user.conshare) }
    var isUserManager by remember(user.uid) { mutableStateOf(user.isUserManager) }
    var permissions by remember(user.uid) { mutableStateOf(user.permissions.toSet()) }
    var managedBy by remember(user.uid) { mutableStateOf(user.managedBy.orEmpty()) }
    var showManagerPicker by remember { mutableStateOf(false) }
    var notifyOnSave by remember { mutableStateOf(false) }

    val roles = remember { listOf("user", "basic", "vip", "selected_content", "trial", "user_manager", "content_manager", "manager", "admin") }
    val statuses = remember { listOf("pending", "active", "expired", "suspended") }
    val availablePermissions = remember { listOf("user_manager", "content_manager", "manager", "admin") }
    val managerCandidates by produceState(initialValue = emptyList<UserProfile>(), allUsers, showManagerPicker) {
        if (showManagerPicker) {
            value = withContext(Dispatchers.Default) {
                allUsers.filter { it.isUserManager || it.role in setOf("user_manager", "manager", "admin", "owner") }
            }
        }
    }
    val mgrName by produceState(initialValue = managedBy.ifBlank { "None" }, allUsers, managedBy) {
        value = if (managedBy.isBlank()) {
            "None"
        } else {
            withContext(Dispatchers.Default) {
                allUsers.find { it.uid == managedBy }?.effectiveName ?: managedBy
            }
        }
    }
    val computedAge = remember(dob) { ChunkCodec.calculateAge(dob) }

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Edit User: ${user.effectiveName}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("UID: ${user.uid}", color = MovizColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = MovizColors.TextSecondary)
                    }
                }

                // Quick shortcuts row (mirrors Web modal header shortcuts)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { onOpenPasswordReset(user) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                        Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(13.dp), tint = MovizColors.Amber)
                        Text(" Reset PW", fontSize = 11.sp, color = MovizColors.Amber)
                    }
                    OutlinedButton(onClick = { onOpenAssignContent(user) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                        Icon(Icons.Default.Movie, contentDescription = null, modifier = Modifier.size(13.dp), tint = MovizColors.Pink)
                        Text(" Assign Content (${user.assignedContent.size})", fontSize = 11.sp, color = MovizColors.Pink)
                    }
                    OutlinedButton(onClick = { onOpenRawFields(user) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                        Icon(Icons.Default.Storage, contentDescription = null, modifier = Modifier.size(13.dp), tint = MovizColors.Sky)
                        Text(" Raw Fields", fontSize = 11.sp, color = MovizColors.Sky)
                    }
                }

                LazyColumn(
                    modifier = Modifier.heightIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item("identity_fields") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone (+92...)") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.weight(1f))
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(value = dob, onValueChange = { dob = it }, label = { Text("DOB (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.weight(1f))
                                if (computedAge != null) {
                                    StatusBadge(text = "$computedAge yrs", color = MovizColors.Sky)
                                }
                            }
                        }
                    }

                    item("gender_role") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Gender", color = MovizColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("" to "Unknown", "male" to "Male", "female" to "Female", "other" to "Other").forEach { (gVal, gLbl) ->
                                    FilterChip(selected = gender.equals(gVal, true), onClick = { gender = gVal }, label = { Text(gLbl, fontSize = 11.sp) })
                                }
                            }

                            Text("Role", color = MovizColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                roles.forEach { r ->
                                    FilterChip(
                                        selected = role == r,
                                        onClick = { role = r },
                                        label = { Text(roleLabel(r), fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = roleColor(r).copy(alpha = 0.2f), selectedLabelColor = roleColor(r))
                                    )
                                }
                            }
                        }
                    }

                    item("perms_status") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Explicit Permissions", color = MovizColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                availablePermissions.forEach { perm ->
                                    val hasPerm = permissions.contains(perm)
                                    FilterChip(
                                        selected = hasPerm,
                                        onClick = {
                                            permissions = if (hasPerm) permissions - perm else permissions + perm
                                        },
                                        label = { Text(perm.replace("_", " ").uppercase(), fontSize = 10.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MovizColors.Purple.copy(alpha = 0.22f),
                                            selectedLabelColor = MovizColors.Purple
                                        )
                                    )
                                }
                            }

                            Text("Status", color = MovizColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                statuses.forEach { s ->
                                    FilterChip(
                                        selected = status == s,
                                        onClick = { status = s },
                                        label = { Text(s.uppercase(), fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = statusColor(s).copy(alpha = 0.2f), selectedLabelColor = statusColor(s))
                                    )
                                }
                            }
                        }
                    }

                    item("expiry_field") {
                        ExpiryDateSettingField(
                            expiryInput = expiryDate,
                            onExpiryChange = { expiryDate = it },
                            status = status,
                            onStatusChange = { status = it },
                            role = role
                        )
                    }

                    item("manager_and_flags") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MovizColors.BgElevated,
                                modifier = Modifier.fillMaxWidth().clickable { showManagerPicker = !showManagerPicker }
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Managed By: $mgrName", color = MovizColors.TextPrimary, fontSize = 12.sp)
                                        Icon(if (showManagerPicker) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = MovizColors.TextSecondary)
                                    }
                                    if (showManagerPicker) {
                                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            FilterChip(selected = managedBy.isBlank(), onClick = { managedBy = "" }, label = { Text("None", fontSize = 11.sp) })
                                            managerCandidates.forEach { m ->
                                                FilterChip(selected = managedBy == m.uid, onClick = { managedBy = m.uid }, label = { Text(m.effectiveName, fontSize = 11.sp) })
                                            }
                                        }
                                    }
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("User Manager Flag", color = MovizColors.TextPrimary, fontSize = 13.sp)
                                Switch(checked = isUserManager, onCheckedChange = { isUserManager = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("ConShare Permission", color = MovizColors.TextPrimary, fontSize = 13.sp)
                                Switch(checked = conshare, onCheckedChange = { conshare = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                            }

                            LoadingOutlinedButton(
                                onClick = { onToggleWhitelist(user) },
                                isLoading = "wl_${user.uid}" in busyActionKeys,
                                loadingText = "Updating Whitelist...",
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp), tint = if (user.isWhitelisted) MovizColors.Red else MovizColors.Emerald)
                                Text(
                                    if (user.isWhitelisted) " Remove Phone From Whitelist" else " Whitelist User Phone",
                                    color = if (user.isWhitelisted) MovizColors.Red else MovizColors.Emerald,
                                    fontSize = 12.sp
                                )
                            }

                            Row(modifier = Modifier.fillMaxWidth().clickable { notifyOnSave = !notifyOnSave }, verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = notifyOnSave, onCheckedChange = { notifyOnSave = it }, colors = CheckboxDefaults.colors(checkedColor = MovizColors.Sky))
                                Text("Notify user via status email after saving", color = MovizColors.TextSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                }

                HorizontalDivider(color = MovizColors.Border)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val normalizedExpiry = ChunkCodec.normalizeExpiryForSave(expiryDate)
                            val prevNormalizedExpiry = ChunkCodec.normalizeExpiryForSave(user.expiryDate)
                            val cleanDisplayName = displayName.trim()
                            val cleanEmail = email.trim()
                            val cleanPhone = phone.trim()
                            val stdPhone = if (cleanPhone.isBlank()) "" else ChunkCodec.standardizePhone(cleanPhone).ifBlank { cleanPhone }
                            val prevStdPhone = user.phone?.trim()?.takeIf { it.isNotBlank() }
                                ?.let { ChunkCodec.standardizePhone(it).ifBlank { it } }
                                .orEmpty()
                            val cleanCity = city.trim()
                            val cleanGender = gender.trim()
                            val cleanDob = dob.trim()
                            val cleanManagedBy = managedBy.trim()

                            val map = mutableMapOf<String, Any?>()
                            if (cleanDisplayName != user.displayName.trim()) {
                                map["displayName"] = cleanDisplayName
                            }
                            if (cleanEmail != user.email.trim()) {
                                map["email"] = cleanEmail
                            }
                            if (role != user.role) {
                                map["role"] = role
                            }
                            if (status != user.status) {
                                map["status"] = status
                            }
                            val expiryChanged = (normalizedExpiry ?: "") != (prevNormalizedExpiry ?: "")
                            if (expiryChanged) {
                                map["expiryDate"] = (normalizedExpiry ?: "__DELETE_FIELD__")
                                map["exN"] = "__DELETE_FIELD__"
                                map["expiryNoticeSent"] = "__DELETE_FIELD__"
                                map["expiryNoticeSentDate"] = "__DELETE_FIELD__"
                                map["lastExpiryNoticeFor"] = "__DELETE_FIELD__"
                                map["lastExpiryNoticeSentAt"] = "__DELETE_FIELD__"
                            }
                            if (stdPhone != prevStdPhone) {
                                map["phone"] = (stdPhone.ifBlank { "__DELETE_FIELD__" })
                            }
                            if (cleanCity != user.city.orEmpty().trim()) {
                                map["city"] = (cleanCity.ifBlank { "__DELETE_FIELD__" })
                            }
                            if (cleanGender != user.gender.orEmpty().trim()) {
                                map["gender"] = (cleanGender.ifBlank { "__DELETE_FIELD__" })
                            }
                            if (cleanDob != user.dob.orEmpty().trim()) {
                                map["dob"] = (cleanDob.ifBlank { "__DELETE_FIELD__" })
                            }
                            if (conshare != user.conshare) {
                                map["conshare"] = conshare
                            }
                            if (isUserManager != user.isUserManager) {
                                map["isUserManager"] = isUserManager
                            }
                            if (permissions != user.permissions.toSet()) {
                                map["permissions"] = permissions.toList()
                            }
                            if (cleanManagedBy != user.managedBy.orEmpty().trim()) {
                                map["managedBy"] = (cleanManagedBy.ifBlank { "__DELETE_FIELD__" })
                            }

                            if (map.isNotEmpty() || notifyOnSave) {
                                onQueueUpdate(user.uid, map, notifyOnSave)
                            }
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) {
                        Text("Stage Changes", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun CreateOrEditUserModal(
    initialUser: UserProfile?, // null = create mode
    allUsers: List<UserProfile>,
    onDismiss: () -> Unit,
    onCreateUser: (
        email: String,
        displayName: String,
        phone: String?,
        city: String?,
        role: String,
        status: String,
        expiryDate: String?,
        conshare: Boolean
    ) -> Unit,
    onClaimPendingUser: (
        pendingUid: String,
        email: String,
        displayName: String,
        phone: String?,
        city: String?,
        role: String,
        status: String,
        expiryDate: String?,
        conshare: Boolean
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onQueueUpdate: (uid: String, fields: Map<String, Any?>) -> Unit,
    onToggleWhitelist: (UserProfile) -> Unit,
    onOpenPasswordReset: (UserProfile) -> Unit,
    onOpenSendEmail: (UserProfile) -> Unit,
    onOpenAssignContent: (UserProfile) -> Unit,
    onOpenRawFields: (UserProfile) -> Unit,
    isSubmitting: Boolean = false
) {
    val isCreate = initialUser == null
    val user = initialUser ?: UserProfile()

    var pendingClaimUid by remember { mutableStateOf<String?>(null) }
    var pendingSearch by remember { mutableStateOf("") }
    var email by remember { mutableStateOf(user.email) }
    var displayName by remember { mutableStateOf(user.displayName) }
    var role by remember { mutableStateOf(if (isCreate) "basic" else user.role) }
    var status by remember { mutableStateOf(if (isCreate) "active" else user.status) }
    var expiryDate by remember {
        mutableStateOf(
            ChunkCodec.getExpiryDateInputValue(
                if (isCreate) ChunkCodec.extendExpiryIso(null, 1) else user.expiryDate
            )
        )
    }
    var phone by remember { mutableStateOf(user.phone.orEmpty()) }
    var city by remember { mutableStateOf(user.city.orEmpty()) }
    var conshare by remember { mutableStateOf(user.conshare) }
    var isUserManager by remember { mutableStateOf(user.isUserManager) }
    var managedBy by remember { mutableStateOf(user.managedBy.orEmpty()) }
    var showManagerPicker by remember { mutableStateOf(false) }

    val pendingUsers by produceState(initialValue = emptyList<UserProfile>(), isCreate, allUsers, pendingSearch) {
        if (!isCreate) {
            value = emptyList()
        } else {
            value = withContext(Dispatchers.Default) {
                val q = pendingSearch.trim().lowercase()
                allUsers.filter { it.uid.startsWith("pending_") }.filter {
                    q.isEmpty() || it.effectiveName.lowercase().contains(q) || it.phone.orEmpty().lowercase().contains(q) || it.email.lowercase().contains(q)
                }
            }
        }
    }
    val roles = remember { listOf("user", "basic", "vip", "selected_content", "trial", "user_manager", "content_manager", "manager", "admin") }
    val statuses = remember { listOf("pending", "active", "expired", "suspended") }
    val managerCandidates by produceState(initialValue = emptyList<UserProfile>(), allUsers, showManagerPicker, isCreate) {
        if (!isCreate && showManagerPicker) {
            value = withContext(Dispatchers.Default) {
                allUsers.filter { it.isUserManager || it.role in setOf("user_manager", "manager", "admin", "owner") }
            }
        }
    }
    val mgrName by produceState(initialValue = managedBy.ifBlank { "None" }, allUsers, managedBy, isCreate) {
        value = if (isCreate || managedBy.isBlank()) {
            "None"
        } else {
            withContext(Dispatchers.Default) {
                allUsers.find { it.uid == managedBy }?.effectiveName ?: managedBy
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
                        Text(
                            text = if (isCreate) (if (pendingClaimUid != null) "Claim Pending Account" else "Create Manual User") else user.effectiveName,
                            color = MovizColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        if (pendingClaimUid != null) {
                            Text("Claiming UID: $pendingClaimUid", color = MovizColors.Amber, fontSize = 11.sp)
                        }
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null, tint = MovizColors.TextSecondary) }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(max = 480.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isCreate && pendingUsers.isNotEmpty()) {
                        item("pending_claim") {
                            Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.Amber.copy(alpha = 0.08f), border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.35f)), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Claim Existing Pending User (${pendingUsers.size})", color = MovizColors.Amber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        if (pendingClaimUid != null) {
                                            TextButton(onClick = { pendingClaimUid = null }) { Text("Clear Claim", fontSize = 10.sp, color = MovizColors.Red) }
                                        }
                                    }
                                    OutlinedTextField(
                                        value = pendingSearch,
                                        onValueChange = { pendingSearch = it },
                                        placeholder = { Text("Search pending by phone or name...") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        pendingUsers.take(10).forEach { pu ->
                                            FilterChip(
                                                selected = pendingClaimUid == pu.uid,
                                                onClick = {
                                                    pendingClaimUid = pu.uid
                                                    displayName = pu.displayName.takeIf { it.isNotBlank() && it != "No Name" } ?: displayName
                                                    phone = pu.phone.orEmpty()
                                                    city = pu.city.orEmpty()
                                                    email = if (pu.email.endsWith("@moviznow.com")) "" else pu.email
                                                },
                                                label = { Text("${pu.effectiveName} (${pu.phone ?: "No phone"})", fontSize = 10.sp) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item("core_fields") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (isCreate) {
                                OutlinedTextField(
                                    value = email,
                                    onValueChange = { email = it },
                                    label = { Text("Email (leave blank for phone-only)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone (+92...)") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    item("role_status") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Role", color = MovizColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                roles.forEach { r ->
                                    FilterChip(
                                        selected = role == r,
                                        onClick = { role = r },
                                        label = { Text(roleLabel(r), fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = roleColor(r).copy(alpha = 0.2f), selectedLabelColor = roleColor(r))
                                    )
                                }
                            }

                            Text("Status", color = MovizColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                statuses.forEach { s ->
                                    FilterChip(
                                        selected = status == s,
                                        onClick = { status = s },
                                        label = { Text(s.uppercase(), fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = statusColor(s).copy(alpha = 0.2f), selectedLabelColor = statusColor(s))
                                    )
                                }
                            }
                        }
                    }

                    item("expiry_and_flags") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ExpiryDateSettingField(
                                expiryInput = expiryDate,
                                onExpiryChange = { expiryDate = it },
                                status = status,
                                onStatusChange = { status = it },
                                role = role
                            )

                            if (!isCreate) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MovizColors.BgElevated,
                                    modifier = Modifier.fillMaxWidth().clickable { showManagerPicker = !showManagerPicker }
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("Managed By: $mgrName", color = MovizColors.TextPrimary, fontSize = 12.sp)
                                            Icon(if (showManagerPicker) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = MovizColors.TextSecondary)
                                        }
                                        if (showManagerPicker) {
                                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                FilterChip(selected = managedBy.isBlank(), onClick = { managedBy = "" }, label = { Text("None", fontSize = 11.sp) })
                                                managerCandidates.forEach { m ->
                                                    FilterChip(selected = managedBy == m.uid, onClick = { managedBy = m.uid }, label = { Text(m.effectiveName, fontSize = 11.sp) })
                                                }
                                            }
                                        }
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("User Manager Flag", color = MovizColors.TextPrimary, fontSize = 13.sp)
                                    Switch(checked = isUserManager, onCheckedChange = { isUserManager = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("ConShare Permission", color = MovizColors.TextPrimary, fontSize = 13.sp)
                                Switch(checked = conshare, onCheckedChange = { conshare = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                            }

                            if (!isCreate) {
                                OutlinedButton(onClick = { onToggleWhitelist(user) }, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp), tint = if (user.isWhitelisted) MovizColors.Red else MovizColors.Emerald)
                                    Text(if (user.isWhitelisted) " Remove Phone From Whitelist" else " Whitelist User Phone", color = if (user.isWhitelisted) MovizColors.Red else MovizColors.Emerald, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
                    Spacer(modifier = Modifier.width(8.dp))
                    LoadingButton(
                        onClick = {
                            val normalizedExpiry = ChunkCodec.normalizeExpiryForSave(expiryDate)
                            if (isCreate) {
                                if (displayName.isBlank() && email.isBlank() && phone.isBlank()) return@LoadingButton
                                val claimId = pendingClaimUid
                                if (claimId != null) {
                                    onClaimPendingUser(
                                        claimId,
                                        email.trim(),
                                        displayName.trim(),
                                        phone.trim().ifBlank { null },
                                        city.trim().ifBlank { null },
                                        role,
                                        status,
                                        normalizedExpiry,
                                        conshare
                                    )
                                } else {
                                    onCreateUser(
                                        email.trim(),
                                        displayName.trim(),
                                        phone.trim().ifBlank { null },
                                        city.trim().ifBlank { null },
                                        role,
                                        status,
                                        normalizedExpiry,
                                        conshare
                                    )
                                }
                            } else {
                                val prevNormalizedExpiry = ChunkCodec.normalizeExpiryForSave(user.expiryDate)
                                val cleanDisplayName = displayName.trim()
                                val cleanPhone = phone.trim()
                                val stdPhone = if (cleanPhone.isBlank()) "" else ChunkCodec.standardizePhone(cleanPhone).ifBlank { cleanPhone }
                                val prevStdPhone = user.phone?.trim()?.takeIf { it.isNotBlank() }
                                    ?.let { ChunkCodec.standardizePhone(it).ifBlank { it } }
                                    .orEmpty()
                                val cleanCity = city.trim()
                                val cleanManagedBy = managedBy.trim()

                                val map = mutableMapOf<String, Any?>()
                                if (cleanDisplayName != user.displayName.trim()) map["displayName"] = cleanDisplayName
                                if (role != user.role) map["role"] = role
                                if (status != user.status) map["status"] = status
                                if ((normalizedExpiry ?: "") != (prevNormalizedExpiry ?: "")) {
                                    map["expiryDate"] = (normalizedExpiry ?: "__DELETE_FIELD__")
                                }
                                if (stdPhone != prevStdPhone) map["phone"] = (stdPhone.ifBlank { "__DELETE_FIELD__" })
                                if (cleanCity != user.city.orEmpty().trim()) map["city"] = (cleanCity.ifBlank { "__DELETE_FIELD__" })
                                if (conshare != user.conshare) map["conshare"] = conshare
                                if (isUserManager != user.isUserManager) map["isUserManager"] = isUserManager
                                if (cleanManagedBy != user.managedBy.orEmpty().trim()) map["managedBy"] = (cleanManagedBy.ifBlank { "__DELETE_FIELD__" })

                                if (map.isNotEmpty()) {
                                    onQueueUpdate(user.uid, map)
                                }
                                onDismiss()
                            }
                        },
                        isLoading = isSubmitting,
                        loadingText = if (pendingClaimUid != null) "Claiming..." else "Creating...",
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) {
                        Text(if (isCreate) (if (pendingClaimUid != null) "Claim & Activate" else "Create User") else "Stage Changes", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun UserDataFieldsViewModal(
    user: UserProfile,
    allContent: List<ContentItem>,
    fcmRegistryInfo: FcmRegistryInfo?,
    onDismiss: () -> Unit,
    onSaveRawField: (String, String, Any?) -> Unit,
    onDeleteRawField: (String, String) -> Unit,
    onSaveRawBatch: (String, Map<String, Any?>, Set<String>) -> Unit = { _, _, _ -> },
    onSaveDataFieldsJson: (String, String) -> Unit = { _, _ -> },
    onCheckFcmRegistry: (String) -> Unit,
    onShowToast: (String) -> Unit = {}
) {
    var tab by remember { mutableIntStateOf(0) } // 0 = Raw Fields & JSON, 1 = Activity & FCM

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("User Data Fields Inspector", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("${user.effectiveName} • ${user.rawFields.size} field(s)", color = MovizColors.TextSecondary, fontSize = 12.sp)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                TabRow(selectedTabIndex = tab, containerColor = MovizColors.BgElevated, contentColor = MovizColors.Emerald) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Firestore Fields", fontSize = 12.sp) })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Activity & FCM", fontSize = 12.sp) })
                }

                when (tab) {
                    0 -> UserAllFieldsTabContent(
                        user = user,
                        onSaveRawField = onSaveRawField,
                        onDeleteRawField = onDeleteRawField,
                        onSaveRawBatch = onSaveRawBatch,
                        onSaveDataFieldsJson = onSaveDataFieldsJson,
                        onShowToast = onShowToast
                    )

                    1 -> {
                        Column(
                            modifier = Modifier.height(390.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("FCM Token Registry", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        OutlinedButton(onClick = { onCheckFcmRegistry(user.uid) }) {
                                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Text(" Check fcm_tokens", fontSize = 11.sp)
                                        }
                                    }
                                    Text(
                                        text = "Registry Status: ${if (user.hasWebRegistryFcm || user.hasAndroidRegistryFcm) "Registered in fcm_tokens" else "Not registered"} (Web=${if (user.hasWebRegistryFcm) "Yes" else "No"}, Android=${if (user.hasAndroidRegistryFcm) "Yes" else "No"})",
                                        color = MovizColors.TextSecondary,
                                        fontSize = 11.sp
                                    )
                                    if (fcmRegistryInfo != null) {
                                        val hasUserTokens = fcmRegistryInfo.webRegistered || fcmRegistryInfo.androidRegistered
                                        Text(
                                            text = if (hasUserTokens) "Registry: FOUND (${fcmRegistryInfo.tokenPreview}) • Web=${if (fcmRegistryInfo.webRegistered) "Yes" else "No"}, Android=${if (fcmRegistryInfo.androidRegistered) "Yes" else "No"} • Updated: ${ChunkCodec.formatLocalDateTime(fcmRegistryInfo.updatedAt, fallback = "N/A")}"
                                            else "Registry: NOT FOUND in fcm_tokens",
                                            color = if (hasUserTokens) MovizColors.Emerald else MovizColors.Amber,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                            Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Telemetry", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(
                                        "Sessions: ${user.sessionsCount} • Total: ${ChunkCodec.formatTimeSpent(user.totalTimeSpent)} (Web: ${ChunkCodec.formatTimeSpent(user.timeSpent)} • Android: ${ChunkCodec.formatTimeSpent(user.androidTimeSpent)})",
                                        color = MovizColors.TextSecondary,
                                        fontSize = 12.sp
                                    )
                                    user.webDevice?.let { w ->
                                        Text(
                                            "Web Device: ${w.deviceName} (${w.model}) • ${w.osName} ${w.osVersion} [${w.osType}] • RAM: ${w.ram}, ROM: ${w.rom}",
                                            color = MovizColors.Blue,
                                            fontSize = 11.sp
                                        )
                                    }
                                    user.androidDevice?.let { a ->
                                        Text(
                                            "Android Device: ${a.deviceName} (${a.model}) • ${a.osName} ${a.androidVersion} • RAM: ${a.ram}, ROM: ${a.rom}",
                                            color = MovizColors.Emerald,
                                            fontSize = 11.sp
                                        )
                                    }
                                    if (user.webDevice == null && user.androidDevice == null) {
                                        Text("Device: ${user.deviceOs ?: "-"} ${user.deviceModel ?: ""} • Web=${user.web}, Android=${user.android}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                    } else {
                                        Text("Platforms: Web=${user.isWebUser}, Android=${user.isAndroidUser}", color = MovizColors.TextMuted, fontSize = 11.sp)
                                    }
                                    Text("Created: ${ChunkCodec.formatLocalDateTime(user.createdAt, fallback = "Unknown")}", color = MovizColors.TextMuted, fontSize = 11.sp)
                                }
                            }
                            val modalLegacyWeb = user.clickHistory.filter { legacy ->
                                legacy.platform.equals("web", ignoreCase = true) && user.webClickHistory.none { w ->
                                    (legacy.id.isNotBlank() && legacy.id != "unknown" && w.id == legacy.id) ||
                                        w.title.trim().equals(legacy.title.trim(), ignoreCase = true)
                                }
                            }
                            val modalContentById = remember(allContent) { allContent.associateBy { it.id } }
                            val modalWebList = (user.webClickHistory + modalLegacyWeb).take(5)
                            val modalAndroidList = user.clickHistory.filter { !it.platform.equals("web", ignoreCase = true) }.take(5)
                            Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Web Click History (Last 5)", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        StatusBadge(text = "WEB • ${modalWebList.size}", color = MovizColors.Sky)
                                    }
                                    if (modalWebList.isEmpty()) {
                                        Text("No web clicks recorded", color = MovizColors.TextMuted, fontSize = 11.sp)
                                    } else {
                                        modalWebList.forEach { ch ->
                                            val displayTitle = modalContentById[ch.id]?.title?.takeIf { it.isNotBlank() } ?: ch.title
                                            val linksSuffix = if (ch.links.isNotEmpty()) {
                                                " — " + ch.links.entries.joinToString(", ") { (k, v) -> "$k ($v)" }
                                            } else ""
                                            Text("• $displayTitle (${ch.clicks}x)$linksSuffix", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                            Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Android Click History (Last 5)", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        StatusBadge(text = "ANDROID • ${modalAndroidList.size}", color = MovizColors.Emerald)
                                    }
                                    if (modalAndroidList.isEmpty()) {
                                        Text("No Android clicks recorded", color = MovizColors.TextMuted, fontSize = 11.sp)
                                    } else {
                                        modalAndroidList.forEach { ch ->
                                            val displayTitle = modalContentById[ch.id]?.title?.takeIf { it.isNotBlank() } ?: ch.title
                                            val linksSuffix = if (ch.links.isNotEmpty()) {
                                                " — " + ch.links.entries.joinToString(", ") { (k, v) -> "$k ($v)" }
                                            } else ""
                                            Text("• $displayTitle (${ch.clicks}x)$linksSuffix", color = MovizColors.TextSecondary, fontSize = 11.sp)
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
}

@Composable
fun AdminPasswordResetModal(
    user: UserProfile,
    onDismiss: () -> Unit,
    onResetPassword: (
        newPassword: String?,
        requireReset: Boolean,
        clearPassword: Boolean,
        onResult: (Boolean, String?, String?) -> Unit
    ) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var modeTab by remember { mutableIntStateOf(0) } // 0 = Set Temp Password, 1 = Clear Password
    var tempPassword by remember { mutableStateOf("moviznow123") }
    var requireReset by remember { mutableStateOf(user.requirePasswordReset) }
    var isSubmitting by remember { mutableStateOf(false) }
    var resultTempPassword by remember { mutableStateOf<String?>(null) }
    var resultMessage by remember { mutableStateOf<String?>(null) }

    SelectableAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MovizColors.BgSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Key, contentDescription = null, tint = MovizColors.Amber)
                Text("Password Control: ${user.effectiveName}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            if (resultTempPassword != null || resultMessage != null) {
                val tp = resultTempPassword
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.Emerald.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(resultMessage ?: "Password Updated", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            if (tp != null) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Temp Password: $tp", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
                                    IconButton(onClick = { clipboard.setText(AnnotatedString(tp)) }) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = MovizColors.Sky, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                    if (tp != null) {
                        val waMsg = ChunkCodec.buildPasswordResetWhatsAppMessage(user, tp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    val digits = ChunkCodec.standardizePhone(user.phone).removePrefix("+")
                                    if (digits.isNotBlank()) {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits?text=${Uri.encode(waMsg)}")))
                                    }
                                },
                                enabled = !user.phone.isNullOrBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text(" Send via WhatsApp", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = { clipboard.setText(AnnotatedString(waMsg)) }) {
                                Text("Copy Msg", fontSize = 11.sp)
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Phone: ${user.phone ?: "N/A"} • Email: ${user.email.ifBlank { "N/A" }} • Has Password: ${if (user.hasPassword) "Yes" else "No"}",
                        color = MovizColors.TextSecondary,
                        fontSize = 11.sp
                    )
                    TabRow(selectedTabIndex = modeTab, containerColor = MovizColors.BgElevated, contentColor = MovizColors.Amber) {
                        Tab(selected = modeTab == 0, onClick = { modeTab = 0 }, text = { Text("Set Temp Password", fontSize = 11.sp) })
                        Tab(selected = modeTab == 1, onClick = { modeTab = 1 }, text = { Text("Clear Password", fontSize = 11.sp) })
                    }
                    if (modeTab == 0) {
                        OutlinedTextField(
                            value = tempPassword,
                            onValueChange = { tempPassword = it },
                            label = { Text("Temporary Password (min 6 chars)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = { tempPassword = (100000..999999).random().toString() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Generate 6-Digit PIN", fontSize = 11.sp, color = MovizColors.Sky)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Force user to change password on next login", color = MovizColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Switch(checked = requireReset, onCheckedChange = { requireReset = it })
                        }
                    } else {
                        Text(
                            "Clears stored password so user must verify & create a fresh password during next WhatsApp login.",
                            color = MovizColors.Red,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (resultTempPassword != null || resultMessage != null) {
                Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            } else if (modeTab == 0) {
                LoadingButton(
                    onClick = {
                        if (tempPassword.length >= 6 && !isSubmitting) {
                            isSubmitting = true
                            onResetPassword(tempPassword, requireReset, false) { ok, usedTemp, msg ->
                                isSubmitting = false
                                if (ok) {
                                    resultTempPassword = usedTemp ?: tempPassword
                                    resultMessage = msg ?: "Temporary password updated"
                                } else {
                                    resultMessage = msg ?: "Password update failed"
                                }
                            }
                        }
                    },
                    isLoading = isSubmitting,
                    loadingText = "Saving...",
                    enabled = tempPassword.length >= 6,
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Set Password", fontWeight = FontWeight.Bold) }
            } else {
                LoadingButton(
                    onClick = {
                        if (!isSubmitting) {
                            isSubmitting = true
                            onResetPassword(null, false, true) { ok, _, msg ->
                                isSubmitting = false
                                resultMessage = msg ?: if (ok) "Password cleared" else "Failed to clear password"
                            }
                        }
                    },
                    isLoading = isSubmitting,
                    loadingText = "Clearing...",
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Clear Password", fontWeight = FontWeight.Bold) }
            }
        },
        dismissButton = {
            if (resultTempPassword == null && resultMessage == null) {
                TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancel", color = MovizColors.TextSecondary) }
            }
        }
    )
}

@Composable
fun SendEmailConfirmModal(
    user: UserProfile,
    onDismiss: () -> Unit,
    onConfirmSend: () -> Unit,
    isSendingEmail: Boolean = false,
    isSendingPush: Boolean = false,
    onSendStatusEmailRich: (((Boolean, String) -> Unit) -> Unit)? = null,
    onSendMembershipUpdateRich: (((Boolean, String) -> Unit) -> Unit)? = null,
    onSendCustomEmailRich: ((String, String, (Boolean, String) -> Unit) -> Unit)? = null
) {
    val hasValidGmail = ChunkCodec.isValidGmailAddress(user.email)
    val effectiveStatus = ChunkCodec.computeEffectiveMembershipStatus(user)
    val isExpired = effectiveStatus == "expired"
    val templateName = when {
        isExpired -> "Membership Expired Notice"
        user.status == "suspended" -> "Account Suspended Notice"
        else -> "Active Access Confirmation"
    }
    val subjectPreview = when {
        isExpired -> "⚠️ MovizNow Membership Expired: Action Required"
        user.status == "suspended" -> "MovizNow: Account Suspended Notice (${user.effectiveName})"
        else -> "⭐ MovizNow Membership Status: Active Access"
    }

    var modeTab by remember(user.uid) { mutableIntStateOf(0) } // 0 = Status Email, 1 = Membership Push+Email, 2 = Custom Email
    var customSubject by remember(user.uid) { mutableStateOf("Update regarding your MovizNow account") }
    var customMessage by remember(user.uid) {
        mutableStateOf(
            "Hello ${user.effectiveName},\n\nYour account (${roleLabel(user.role)}) status is ${effectiveStatus.uppercase()}." +
                (user.expiryDate?.takeIf { it.isNotBlank() }?.let { " Expiry: ${it.take(10)}." } ?: "") +
                "\n\nThank you for using MovizNow!"
        )
    }
    var resultState by remember(user.uid) { mutableStateOf<Pair<Boolean, String>?>(null) }
    val isBusy = isSendingEmail || isSendingPush

    SelectableDialog(onDismissRequest = { if (!isBusy) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        if (!user.photoURL.isNullOrBlank()) {
                            AsyncImage(model = user.photoURL, contentDescription = null, modifier = Modifier.size(38.dp).clip(CircleShape))
                        } else {
                            Surface(shape = CircleShape, color = MovizColors.BgElevated, modifier = Modifier.size(38.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(user.effectiveName.firstOrNull()?.uppercase() ?: "?", color = MovizColors.Sky, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Email & Membership Alert", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(user.effectiveName, color = MovizColors.TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    IconButton(onClick = { if (!isBusy) onDismiss() }) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = MovizColors.TextSecondary)
                    }
                }

                // Recipient Summary
                Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (!hasValidGmail) "No valid Gmail address" else user.email,
                                color = if (!hasValidGmail) MovizColors.Red else MovizColors.Emerald,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            StatusBadge(
                                text = if (user.fcmStatus == FcmStatus.ACTIVE) "FCM Active" else "No FCM",
                                color = if (user.fcmStatus == FcmStatus.ACTIVE) MovizColors.Emerald else MovizColors.TextMuted
                            )
                        }
                        Text(
                            "Role: ${roleLabel(user.role)} • Status: ${effectiveStatus.uppercase()} • Expiry: ${user.expiryDate?.take(10) ?: "None"}",
                            color = MovizColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                TabRow(selectedTabIndex = modeTab, containerColor = MovizColors.BgElevated, contentColor = MovizColors.Sky) {
                    Tab(selected = modeTab == 0, onClick = { modeTab = 0; resultState = null }, text = { Text("Status Email", fontSize = 11.sp) })
                    Tab(selected = modeTab == 1, onClick = { modeTab = 1; resultState = null }, text = { Text("Push + Email", fontSize = 11.sp) })
                    Tab(selected = modeTab == 2, onClick = { modeTab = 2; resultState = null }, text = { Text("Custom Email", fontSize = 11.sp) })
                }

                Column(
                    modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (modeTab) {
                        0 -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MovizColors.BgElevated,
                                border = BorderStroke(1.dp, MovizColors.Sky.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("WEB-UNIFIED EMAIL PREVIEW", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                    Text("Template: $templateName", color = MovizColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text("Subject: $subjectPreview", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                    Text(
                                        "Sends the official formatted membership status email via backend /api/notifications/send-user-status-email.",
                                        color = MovizColors.TextMuted,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            if (!hasValidGmail) {
                                Text("Warning: Only valid Gmail addresses (@gmail.com / @googlemail.com) receive external emails.", color = MovizColors.Red, fontSize = 11.sp)
                            }
                        }
                        1 -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MovizColors.BgElevated,
                                border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("MEMBERSHIP UPDATE ALERT (PUSH + EMAIL)", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                    Text("Triggers /api/notifications/notify-membership-update", color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "Automatically dispatches a Push Notification (if FCM active) and a Membership Update Email (if valid email & opted-in) reflecting ${roleLabel(user.role)} / ${user.status.uppercase()} / Expiry ${user.expiryDate?.take(10) ?: "None"}.",
                                        color = MovizColors.TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                        2 -> {
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = {
                                    customSubject = "Your MovizNow Membership is Active!"
                                    customMessage = "Hello ${user.effectiveName},\n\nYour ${roleLabel(user.role)} membership is active until ${user.expiryDate?.take(10) ?: "Lifetime"}. Enjoy unlimited streaming & downloads!"
                                }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                                    Text("Active Preset", fontSize = 10.sp, color = MovizColors.Emerald)
                                }
                                OutlinedButton(onClick = {
                                    val cleanExp = user.expiryDate?.takeIf { it.isNotBlank() && it != "Lifetime" }?.take(10)
                                    if (isExpired) {
                                        customSubject = "⚠️ MovizNow Membership Expired"
                                        customMessage = "Hello ${user.effectiveName},\n\nYour MovizNow membership has expired${cleanExp?.let { " on $it" } ?: ""}. Please renew from Top-Up to restore uninterrupted access."
                                    } else {
                                        customSubject = "MovizNow Membership Expiring Soon"
                                        customMessage = "Hello ${user.effectiveName},\n\nYour MovizNow membership expires${cleanExp?.let { " on $it" } ?: " soon"}. Please renew from Top-Up to continue uninterrupted access."
                                    }
                                }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                                    Text(
                                        if (isExpired) "Expired Preset" else "Expiring Soon Preset",
                                        fontSize = 10.sp,
                                        color = if (isExpired) MovizColors.Red else MovizColors.Amber
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = customSubject,
                                onValueChange = { customSubject = it },
                                label = { Text("Email Subject / Heading") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = customMessage,
                                onValueChange = { customMessage = it },
                                label = { Text("Custom Message Body") },
                                minLines = 4,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (!hasValidGmail) {
                                Text("Warning: Only valid Gmail addresses (@gmail.com / @googlemail.com) receive external emails.", color = MovizColors.Red, fontSize = 11.sp)
                            }
                        }
                    }

                    resultState?.let { (ok, msg) ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (ok) MovizColors.Emerald.copy(alpha = 0.14f) else MovizColors.Red.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, if (ok) MovizColors.Emerald.copy(alpha = 0.4f) else MovizColors.Red.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = msg,
                                color = if (ok) MovizColors.Emerald else MovizColors.Red,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = MovizColors.Border)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss, enabled = !isBusy) {
                        Text(if (resultState?.first == true) "Close" else "Cancel", color = MovizColors.TextSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    when (modeTab) {
                        0 -> LoadingButton(
                            onClick = {
                                resultState = null
                                if (onSendStatusEmailRich != null) {
                                    onSendStatusEmailRich { ok, msg -> resultState = ok to msg }
                                } else {
                                    onConfirmSend()
                                    onDismiss()
                                }
                            },
                            isLoading = isSendingEmail,
                            loadingText = "Sending...",
                            enabled = hasValidGmail,
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color(0xFF082F49))
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(15.dp))
                            Text(" Send Status Email", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        1 -> LoadingButton(
                            onClick = {
                                resultState = null
                                if (onSendMembershipUpdateRich != null) {
                                    onSendMembershipUpdateRich { ok, msg -> resultState = ok to msg }
                                } else {
                                    onConfirmSend()
                                    onDismiss()
                                }
                            },
                            isLoading = isSendingPush,
                            loadingText = "Sending...",
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(15.dp))
                            Text(" Send Push + Email", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        2 -> LoadingButton(
                            onClick = {
                                resultState = null
                                if (onSendCustomEmailRich != null) {
                                    onSendCustomEmailRich(customSubject.trim(), customMessage.trim()) { ok, msg ->
                                        resultState = ok to msg
                                    }
                                }
                            },
                            isLoading = isSendingEmail,
                            loadingText = "Sending...",
                            enabled = hasValidGmail && customSubject.isNotBlank() && customMessage.isNotBlank() && onSendCustomEmailRich != null,
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color(0xFF082F49))
                        ) {
                            Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                            Text(" Send Custom Email", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UserPushNotificationModal(
    user: UserProfile,
    isSendingPush: Boolean,
    isRunningExpiryCheck: Boolean,
    onDismiss: () -> Unit,
    onSendDirectPush: (
        title: String,
        body: String,
        buttonLabel: String?,
        buttonUrl: String?,
        alsoSendEmail: Boolean,
        onComplete: (Boolean, String) -> Unit
    ) -> Unit,
    onSendMembershipUpdate: ((Boolean, String) -> Unit) -> Unit,
    onRunUserExpiryCheck: ((Boolean, String) -> Unit) -> Unit
) {
    val hasValidEmail = ChunkCodec.isValidGmailAddress(user.email)
    val effectiveStatus = ChunkCodec.computeEffectiveMembershipStatus(user)
    val isExpired = effectiveStatus == "expired"
    var title by remember(user.uid) { mutableStateOf("MovizNow Notification") }
    var body by remember(user.uid) { mutableStateOf("") }
    var buttonLabel by remember(user.uid) { mutableStateOf("") }
    var buttonUrl by remember(user.uid) { mutableStateOf("") }
    var alsoSendEmail by remember(user.uid) { mutableStateOf(false) }
    var resultState by remember(user.uid) { mutableStateOf<Pair<Boolean, String>?>(null) }
    val isBusy = isSendingPush || isRunningExpiryCheck

    SelectableDialog(onDismissRequest = { if (!isBusy) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = MovizColors.Purple)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Send Push to User", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(user.effectiveName, color = MovizColors.TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    IconButton(onClick = { if (!isBusy) onDismiss() }) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = MovizColors.TextSecondary)
                    }
                }

                Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(10.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "FCM: ${user.fcmStatus.name.replace("_", " ")}",
                                color = when (user.fcmStatus) {
                                    FcmStatus.ACTIVE -> MovizColors.Emerald
                                    FcmStatus.DISABLED_IN_SETTINGS -> MovizColors.Amber
                                    else -> MovizColors.Red
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            val webModalStatus = when {
                                user.hasWebRegistryFcm && user.notificationPreferences.fcm.enabled -> "Active (Reg)"
                                user.hasWebRegistryFcm -> "Disabled (Reg)"
                                !user.notificationPreferences.fcm.enabled -> "No Reg (Off)"
                                else -> "No Reg"
                            }
                            val androidModalStatus = when {
                                user.hasAndroidRegistryFcm && user.notificationPreferences.androidFcm.all -> "Active (Reg)"
                                user.hasAndroidRegistryFcm -> "Disabled (Reg)"
                                !user.notificationPreferences.androidFcm.all -> "No Reg (Off)"
                                else -> "No Reg"
                            }
                            Text(
                                text = "Web: $webModalStatus • Android: $androidModalStatus",
                                color = MovizColors.TextSecondary,
                                fontSize = 10.sp
                            )
                            Text(
                                text = "Target: user_${user.uid} • ${if (hasValidEmail) user.email else "No external email"}",
                                color = MovizColors.TextMuted,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = if (user.fcmStatus == FcmStatus.ACTIVE) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                            contentDescription = null,
                            tint = if (user.fcmStatus == FcmStatus.ACTIVE) MovizColors.Emerald else MovizColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Quick Message Presets", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = {
                            title = "Membership Activated!"
                            body = "Hi ${user.effectiveName}, your ${roleLabel(user.role)} membership is active${user.expiryDate?.take(10)?.let { " until $it" } ?: ""}. Enjoy MovizNow!"
                            buttonLabel = "Open App"
                            buttonUrl = "/"
                        }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                            Text("Active", fontSize = 10.sp, color = MovizColors.Emerald)
                        }
                        OutlinedButton(onClick = {
                            val cleanExp = user.expiryDate?.takeIf { it.isNotBlank() && it != "Lifetime" }?.take(10)
                            if (isExpired) {
                                title = "Membership Expired"
                                body = "Hi ${user.effectiveName}, your MovizNow membership has expired${cleanExp?.let { " on $it" } ?: ""}. Renew now to restore access without interruption."
                            } else {
                                title = "Membership Expiring Soon"
                                body = "Hi ${user.effectiveName}, your membership expires on ${cleanExp ?: "soon"}. Renew now to keep watching without interruption."
                            }
                            buttonLabel = "Renew Now"
                            buttonUrl = "/top-up"
                        }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                            Text(
                                if (isExpired) "Expired Notice" else "Expiry Warning",
                                fontSize = 10.sp,
                                color = if (isExpired) MovizColors.Red else MovizColors.Amber
                            )
                        }
                        OutlinedButton(onClick = {
                            title = "Your Requested Content is Live!"
                            body = "Hi ${user.effectiveName}, your requested movie/series is now available on MovizNow. Tap below to watch!"
                            buttonLabel = "Browse Now"
                            buttonUrl = "/"
                        }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                            Text("Request Live", fontSize = 10.sp, color = MovizColors.Sky)
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Notification Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Message Body") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = buttonLabel,
                            onValueChange = { buttonLabel = it },
                            label = { Text("Button Label") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = buttonUrl,
                            onValueChange = { buttonUrl = it },
                            label = { Text("URL / Path") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Also Send Email Copy", color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (hasValidEmail) "Send to ${user.email}" else "Unavailable (no external email)",
                                color = MovizColors.TextMuted,
                                fontSize = 10.sp
                            )
                        }
                        Switch(
                            checked = alsoSendEmail && hasValidEmail,
                            onCheckedChange = { alsoSendEmail = it },
                            enabled = hasValidEmail,
                            colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Sky)
                        )
                    }

                    HorizontalDivider(color = MovizColors.Border)
                    Text("Quick Automated Alerts", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        LoadingOutlinedButton(
                            onClick = {
                                resultState = null
                                onSendMembershipUpdate { ok, msg -> resultState = ok to msg }
                            },
                            isLoading = isSendingPush,
                            loadingText = "Sending...",
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text("Membership Alert", fontSize = 11.sp, color = MovizColors.Emerald)
                        }
                        LoadingOutlinedButton(
                            onClick = {
                                resultState = null
                                onRunUserExpiryCheck { ok, msg -> resultState = ok to msg }
                            },
                            isLoading = isRunningExpiryCheck,
                            loadingText = "Checking...",
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(13.dp), tint = MovizColors.Amber)
                            Text(" Expiry Check", fontSize = 11.sp, color = MovizColors.Amber)
                        }
                    }

                    resultState?.let { (ok, msg) ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (ok) MovizColors.Emerald.copy(alpha = 0.14f) else MovizColors.Red.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, if (ok) MovizColors.Emerald.copy(alpha = 0.4f) else MovizColors.Red.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = msg,
                                color = if (ok) MovizColors.Emerald else MovizColors.Red,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = MovizColors.Border)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, enabled = !isBusy) {
                        Text(if (resultState?.first == true) "Close" else "Cancel", color = MovizColors.TextSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    LoadingButton(
                        onClick = {
                            resultState = null
                            onSendDirectPush(
                                title.trim(),
                                body.trim(),
                                buttonLabel.trim().ifBlank { null },
                                buttonUrl.trim().ifBlank { null },
                                alsoSendEmail && hasValidEmail
                            ) { ok, msg ->
                                resultState = ok to msg
                            }
                        },
                        isLoading = isSendingPush,
                        loadingText = "Sending...",
                        enabled = title.isNotBlank() && body.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Purple, contentColor = Color.White)
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text(" Send Push", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun PhoneWhitelistManagerModal(
    entries: List<String>,
    users: List<UserProfile>,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onAddEntry: (String, String?) -> Unit,
    onRemoveEntry: (String) -> Unit
) {
    var phoneInput by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }

    val userMaps by produceState(initialValue = Triple(emptyMap<String, UserProfile>(), emptyMap<String, UserProfile>(), emptyMap<String, UserProfile>()), users) {
        value = withContext(Dispatchers.Default) {
            val byUid = users.associateBy { it.uid }
            val byStd = buildMap<String, UserProfile> {
                users.forEach { u ->
                    if (u.uid.isBlank() || u.uid.startsWith("pending_") || u.status.equals("deleted", ignoreCase = true)) return@forEach
                    val std = ChunkCodec.standardizePhone(u.phone)
                    if (std.isNotBlank() && !containsKey(std)) put(std, u)
                }
            }
            val byPhone = buildMap<String, UserProfile> {
                users.forEach { u ->
                    if (u.uid.isBlank() || u.uid.startsWith("pending_") || u.status.equals("deleted", ignoreCase = true)) return@forEach
                    val pk = ChunkCodec.phoneMatchKey(u.phone)
                    if (pk.isNotBlank() && !containsKey(pk)) put(pk, u)
                }
            }
            Triple(byUid, byStd, byPhone)
        }
    }
    val usersByUid = userMaps.first
    val usersByStdPhone = userMaps.second
    val usersByPhoneKey = userMaps.third

    val filtered by produceState(initialValue = entries, entries, usersByUid, usersByPhoneKey, search) {
        value = withContext(Dispatchers.Default) {
            val q = search.trim().lowercase()
            if (q.isEmpty()) {
                entries
            } else {
                entries.filter { entry ->
                    val sepIdx = entry.indexOfFirst { it == ':' || it == '|' }
                    val phonePart = if (sepIdx >= 0) entry.substring(0, sepIdx).trim() else entry.trim()
                    val uidPart = if (sepIdx >= 0) entry.substring(sepIdx + 1).trim().takeIf { it.isNotBlank() } else null
                    val hasRealUid = !uidPart.isNullOrBlank() && !uidPart.startsWith("pending_")
                    val owner = if (hasRealUid) {
                        usersByUid[uidPart]
                    } else {
                        ChunkCodec.standardizePhone(phonePart).takeIf { it.isNotBlank() }?.let { usersByStdPhone[it] }
                            ?: ChunkCodec.phoneMatchKey(phonePart).takeIf { it.length >= 10 }?.let { usersByPhoneKey[it] }
                    }
                    entry.lowercase().contains(q) ||
                        owner?.effectiveName?.lowercase()?.contains(q) == true ||
                        owner?.email?.lowercase()?.contains(q) == true
                }
            }
        }
    }

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Whitelisted Phones (${entries.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("settings/whitelisted_phones", color = MovizColors.TextSecondary, fontSize = 11.sp)
                    }
                    Row {
                        IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = MovizColors.Emerald) }
                        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it },
                        label = { Text("Add Phone (e.g. 03001234567)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (phoneInput.isNotBlank()) {
                                val std = ChunkCodec.standardizePhone(phoneInput)
                                val pk = ChunkCodec.phoneMatchKey(phoneInput)
                                val matchedUser = std.takeIf { it.isNotBlank() }?.let { usersByStdPhone[it] }
                                    ?: pk.takeIf { it.length >= 10 }?.let { usersByPhoneKey[it] }
                                onAddEntry(phoneInput, matchedUser?.uid)
                                phoneInput = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Add", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Filter by phone, owner name or email...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered) { entry ->
                        val sepIdx = entry.indexOfFirst { it == ':' || it == '|' }
                        val phonePart = if (sepIdx >= 0) entry.substring(0, sepIdx).trim() else entry.trim()
                        val uidPart = if (sepIdx >= 0) entry.substring(sepIdx + 1).trim().takeIf { it.isNotBlank() } else null
                        val hasRealUid = !uidPart.isNullOrBlank() && !uidPart.startsWith("pending_")
                        val ownerUser = remember(entry, usersByUid, usersByStdPhone, usersByPhoneKey) {
                            if (hasRealUid) {
                                usersByUid[uidPart]
                            } else {
                                ChunkCodec.standardizePhone(phonePart).takeIf { it.isNotBlank() }?.let { usersByStdPhone[it] }
                                    ?: ChunkCodec.phoneMatchKey(phonePart).takeIf { it.length >= 10 }?.let { usersByPhoneKey[it] }
                            }
                        }
                        Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(phonePart, color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        StatusBadge(
                                            text = if (hasRealUid || ownerUser != null) "Registered" else "Pending Login",
                                            color = if (hasRealUid || ownerUser != null) MovizColors.Emerald else MovizColors.Amber
                                        )
                                    }
                                    Text(
                                        ownerUser?.let { "${it.effectiveName} • ${it.email.ifBlank { roleLabel(it.role) }}" }
                                            ?: (uidPart?.let { "UID: $it" } ?: "Not yet linked to a user"),
                                        color = MovizColors.TextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onRemoveEntry(entry) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove", tint = MovizColors.Red, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoogleContactsCompareModal(
    state: AdminUiState,
    onDismiss: () -> Unit,
    onSelectAccount: (String) -> Unit,
    onRefreshPermissionAndAccounts: () -> Unit,
    onCompare: () -> Unit,
    onToggleSelection: (String) -> Unit,
    onSyncSelected: () -> Unit,
    onToggleContactsBridge: (Boolean) -> Unit = {},
    onSaveAllFromJson: () -> Unit = {},
    onPushContactsJson: () -> Unit = {},
    onPullContactsJson: () -> Unit = {},
    onImportContactsJson: (String) -> Unit = {},
    onBuildExportJson: () -> Pair<String, String> = { "waflow_contacts.json" to "{}" },
    onSyncBridgeNow: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var filterAction by remember { mutableStateOf("needs_action") }
    var customEmailInput by remember { mutableStateOf("") }
    var pendingExportJson by remember { mutableStateOf<String?>(null) }
    var hasLivePerm by remember(state.hasContactsPermission) {
        mutableStateOf(state.hasContactsPermission || LocalContactsManager.hasContactsPermission(context))
    }

    LaunchedEffect(Unit) {
        onRefreshPermissionAndAccounts()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.READ_CONTACTS] == true &&
            grants[Manifest.permission.WRITE_CONTACTS] == true
        hasLivePerm = granted || LocalContactsManager.hasContactsPermission(context)
        onRefreshPermissionAndAccounts()
    }

    val accountPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val picked = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)?.trim().orEmpty()
            if (picked.isNotBlank()) {
                onSelectAccount(picked)
            }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        val payload = pendingExportJson
        pendingExportJson = null
        if (uri != null && !payload.isNullOrBlank()) {
            coroutineScope.launch(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                }
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch(Dispatchers.IO) {
                val raw = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                }.getOrNull()
                if (!raw.isNullOrBlank()) {
                    withContext(Dispatchers.Main) {
                        onImportContactsJson(raw)
                    }
                }
            }
        }
    }

    val list by produceState(initialValue = emptyList<GoogleContactComparisonItem>(), state.googleContactComparisons, filterAction) {
        value = withContext(Dispatchers.Default) {
            when (filterAction) {
                "needs_action" -> state.googleContactComparisons.filter { it.action == "create" || it.action == "update" }
                "create" -> state.googleContactComparisons.filter { it.action == "create" }
                "update" -> state.googleContactComparisons.filter { it.action == "update" }
                "skip_unlabeled" -> state.googleContactComparisons.filter { it.action == "skip_unlabeled" }
                "synced" -> state.googleContactComparisons.filter { it.action == "synced" }
                else -> state.googleContactComparisons
            }
        }
    }

    val contactCounts by produceState(initialValue = listOf(0, 0, 0, 0, 0), state.googleContactComparisons) {
        value = withContext(Dispatchers.Default) {
            var createCnt = 0
            var updateCnt = 0
            var syncedCnt = 0
            var skippedCnt = 0
            var selectedCnt = 0
            state.googleContactComparisons.forEach { c ->
                when (c.action) {
                    "create" -> createCnt++
                    "update" -> updateCnt++
                    "skip_unlabeled" -> skippedCnt++
                    "synced" -> syncedCnt++
                }
                if (c.selected && (c.action == "create" || c.action == "update")) selectedCnt++
            }
            listOf(createCnt, updateCnt, syncedCnt, skippedCnt, selectedCnt)
        }
    }
    val createCnt = contactCounts[0]
    val updateCnt = contactCounts[1]
    val syncedCnt = contactCounts[2]
    val skippedCnt = contactCounts[3]
    val selectedToSync = contactCounts[4]

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 18.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val targetLabel = LocalContactsManager.formatTargetAccountLabel(state.selectedContactsAccount)
                // Pinned header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Contacts,
                        contentDescription = null,
                        tint = MovizColors.Emerald,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Device Contacts Sync",
                            color = MovizColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (hasLivePerm) "Target: $targetLabel" else "Contacts Permission Needed",
                            color = if (hasLivePerm) MovizColors.Emerald else MovizColors.Amber,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = MovizColors.TextSecondary)
                    }
                }

                HorizontalDivider(color = MovizColors.Border)

                // Scrollable middle (hugs content before scan, scrolls smoothly with pinned header/footer after scan)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    item(key = "controls") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MovizColors.BgElevated,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (!hasLivePerm) {
                                    Text(
                                        "Reads & saves customer contacts directly in your selected Google account (or Phone local contacts) via Android Contacts—no OAuth needed.",
                                        color = MovizColors.TextSecondary,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp
                                    )
                                    Button(
                                        onClick = {
                                            permissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.READ_CONTACTS,
                                                    Manifest.permission.WRITE_CONTACTS
                                                )
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Amber, contentColor = Color(0xFF451A03)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Default.Contacts, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Text(" Grant Contacts Permission", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    Text(
                                        "Save target (selected Google account auto-syncs to cloud, or Phone Only):",
                                        color = MovizColors.TextSecondary,
                                        fontSize = 11.sp
                                    )
                                    if (state.availableContactsAccounts.isNotEmpty()) {
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            state.availableContactsAccounts.forEach { acc ->
                                                val chipLabel = LocalContactsManager.formatTargetAccountLabel(acc)
                                                FilterChip(
                                                    selected = state.selectedContactsAccount.equals(acc, ignoreCase = true),
                                                    onClick = { onSelectAccount(acc) },
                                                    label = {
                                                        Text(
                                                            chipLabel,
                                                            fontSize = 11.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = customEmailInput,
                                            onValueChange = { customEmailInput = it },
                                            label = { Text("Other Google Email", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    if (customEmailInput.isNotBlank()) {
                                                        onSelectAccount(customEmailInput.trim())
                                                        customEmailInput = ""
                                                    }
                                                },
                                                modifier = Modifier.weight(1f).height(38.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                                            ) { Text("Use Email", fontSize = 11.sp, maxLines = 1) }
                                            OutlinedButton(
                                                onClick = {
                                                    val intent = AccountManager.newChooseAccountIntent(
                                                        null,
                                                        null,
                                                        arrayOf(LocalContactsManager.GOOGLE_ACCOUNT_TYPE),
                                                        null,
                                                        null,
                                                        null,
                                                        null
                                                    )
                                                    accountPickerLauncher.launch(intent)
                                                },
                                                modifier = Modifier.weight(1f).height(38.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                                            ) { Text("Pick Account", fontSize = 11.sp, maxLines = 1) }
                                        }
                                    }
                                }

                                HorizontalDivider(color = MovizColors.Border.copy(alpha = 0.6f))

                                // Versioned All-Contacts JSON Snapshot card
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MovizColors.BgSurface,
                                    border = BorderStroke(1.dp, MovizColors.Border.copy(alpha = 0.7f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    Icons.Default.Storage,
                                                    contentDescription = null,
                                                    tint = MovizColors.Sky,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    "All-Contacts JSON & Version",
                                                    color = MovizColors.TextPrimary,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            StatusBadge(
                                                text = if (state.isContactsJsonSavedToCurrentAccount) "Saved ✓" else "Pending Save",
                                                color = if (state.isContactsJsonSavedToCurrentAccount) MovizColors.Emerald else MovizColors.Amber
                                            )
                                        }

                                        val kbSize = if (state.contactsJsonBytes > 0) {
                                            String.format(java.util.Locale.US, "%.1f KB", state.contactsJsonBytes / 1024.0)
                                        } else {
                                            "0 KB"
                                        }
                                        Text(
                                            "Version: ${state.contactsJsonVersionHash.ifBlank { "Not built" }} · ${state.contactsJsonCount} contacts ($kbSize)",
                                            color = MovizColors.TextSecondary,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                        val r2StatusText = if (state.contactsR2VersionHash.isNotBlank()) {
                                            val matchTag = if (state.contactsR2VersionHash == state.contactsJsonVersionHash) "Synced ✓" else "Differs"
                                            "R2: ${state.contactsR2VersionHash} ($matchTag)"
                                        } else {
                                            "R2: Not pushed yet"
                                        }
                                        Text(
                                            r2StatusText,
                                            color = if (state.contactsR2VersionHash.isNotBlank() && state.contactsR2VersionHash == state.contactsJsonVersionHash) {
                                                MovizColors.Emerald
                                            } else {
                                                MovizColors.TextMuted
                                            },
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace
                                        )

                                        Button(
                                            onClick = onSaveAllFromJson,
                                            enabled = hasLivePerm && !state.isSavingAllContactsFromJson && !state.isSyncingContacts,
                                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                            modifier = Modifier.fillMaxWidth().height(38.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                                        ) {
                                            if (state.isSavingAllContactsFromJson) {
                                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Color(0xFF022C22))
                                            } else {
                                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                                            }
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                if (state.isSavingAllContactsFromJson) {
                                                    "Saving All Contacts..."
                                                } else {
                                                    "Save All Contacts → $targetLabel"
                                                },
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = onPushContactsJson,
                                                enabled = !state.isPushingContactsJson && !state.isPullingContactsJson,
                                                modifier = Modifier.weight(1f).height(34.dp),
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                            ) {
                                                if (state.isPushingContactsJson) {
                                                    CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
                                                } else {
                                                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(13.dp))
                                                }
                                                Spacer(Modifier.width(4.dp))
                                                Text("Push R2", fontSize = 10.sp, maxLines = 1)
                                            }
                                            OutlinedButton(
                                                onClick = onPullContactsJson,
                                                enabled = !state.isPullingContactsJson && !state.isPushingContactsJson,
                                                modifier = Modifier.weight(1f).height(34.dp),
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                            ) {
                                                if (state.isPullingContactsJson) {
                                                    CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
                                                } else {
                                                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(13.dp))
                                                }
                                                Spacer(Modifier.width(4.dp))
                                                Text("Pull R2", fontSize = 10.sp, maxLines = 1)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    val (fileName, jsonText) = onBuildExportJson()
                                                    pendingExportJson = jsonText
                                                    exportJsonLauncher.launch(fileName)
                                                },
                                                modifier = Modifier.weight(1f).height(34.dp),
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                            ) {
                                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(13.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Export", fontSize = 10.sp, maxLines = 1)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    importJsonLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                                                },
                                                enabled = hasLivePerm && !state.isSavingAllContactsFromJson,
                                                modifier = Modifier.weight(1f).height(34.dp),
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                            ) {
                                                Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(13.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Import", fontSize = 10.sp, maxLines = 1)
                                            }
                                        }
                                    }
                                }

                                HorizontalDivider(color = MovizColors.Border.copy(alpha = 0.6f))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "Live WaFlow Contacts Bridge",
                                            color = MovizColors.TextPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            lineHeight = 16.sp
                                        )
                                        val bridgeSub = if (state.isContactsBridgeEnabled) {
                                            if (state.lastContactsBridgeSyncAt.isNotBlank()) {
                                                "Active → $targetLabel · Last: ${state.lastContactsBridgeSyncAt.substringBefore("T")}"
                                            } else {
                                                "Active → $targetLabel · Instant FCM push"
                                            }
                                        } else {
                                            "Turn ON on this phone to auto-save WaFlow edits"
                                        }
                                        Text(
                                            bridgeSub,
                                            color = if (state.isContactsBridgeEnabled) MovizColors.Emerald else MovizColors.TextMuted,
                                            fontSize = 10.sp
                                        )
                                    }
                                    Switch(
                                        checked = state.isContactsBridgeEnabled,
                                        onCheckedChange = onToggleContactsBridge,
                                        enabled = hasLivePerm,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color(0xFF022C22),
                                            checkedTrackColor = MovizColors.Emerald
                                        )
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "WaFlow edits push instantly via FCM · Unlabeled personal contacts are always skipped.",
                                        color = MovizColors.TextMuted,
                                        fontSize = 10.sp,
                                        lineHeight = 14.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = onSyncBridgeNow,
                                        enabled = hasLivePerm && !state.isSyncingContacts,
                                        modifier = Modifier.height(34.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                                    ) {
                                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Sync WaFlow Now", fontSize = 10.sp, maxLines = 1)
                                    }
                                }

                                if (state.isContactsBridgeEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                    val pm = remember(context) {
                                        context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                                    }
                                    val isIgnoringBattery = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
                                    if (!isIgnoringBattery) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "Allow unrestricted battery so WaFlow updates save instantly even when the app is closed.",
                                                color = MovizColors.Amber,
                                                fontSize = 10.sp,
                                                lineHeight = 14.sp,
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedButton(
                                                onClick = {
                                                    runCatching {
                                                        context.startActivity(
                                                            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                                                data = Uri.parse("package:${context.packageName}")
                                                            }
                                                        )
                                                    }.onFailure {
                                                        runCatching {
                                                            context.startActivity(
                                                                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                                            )
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.height(32.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                                            ) {
                                                Text("Allow", fontSize = 10.sp, maxLines = 1)
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = onCompare,
                                        enabled = !state.isComparingContacts && hasLivePerm,
                                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color(0xFF082F49)),
                                        modifier = Modifier.weight(1f).height(40.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                                    ) {
                                        if (state.isComparingContacts) {
                                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                        } else {
                                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(15.dp))
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            if (state.googleContactComparisons.isEmpty()) "Scan & Compare Contacts" else "Re-Scan Contacts",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = onRefreshPermissionAndAccounts,
                                        modifier = Modifier.size(width = 48.dp, height = 40.dp),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                        }
                    }

                    if (state.contactsSyncProgress != null) {
                        val (done, total) = state.contactsSyncProgress
                        item(key = "progress") {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Syncing contacts: $done / $total", color = MovizColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                LinearProgressIndicator(
                                    progress = { if (total > 0) done.toFloat() / total else 0f },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MovizColors.Emerald
                                )
                            }
                        }
                    }

                    if (state.googleContactComparisons.isNotEmpty()) {
                        item(key = "kpis") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    Triple("Update", updateCnt, MovizColors.Amber),
                                    Triple("Missing", createCnt, MovizColors.Sky),
                                    Triple("Skipped", skippedCnt, MovizColors.TextSecondary),
                                    Triple("Synced", syncedCnt, MovizColors.Emerald)
                                ).forEach { (lbl, cnt, clr) ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MovizColors.BgElevated,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text("$cnt", color = clr, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                                            Text(lbl, color = MovizColors.TextMuted, fontSize = 10.sp, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "filters") {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                listOf(
                                    "needs_action" to "Pending (${createCnt + updateCnt})",
                                    "create" to "Create ($createCnt)",
                                    "update" to "Update ($updateCnt)",
                                    "skip_unlabeled" to "Skipped ($skippedCnt)",
                                    "synced" to "Synced ($syncedCnt)",
                                    "all" to "All (${state.googleContactComparisons.size})"
                                ).forEach { (k, lbl) ->
                                    FilterChip(
                                        selected = filterAction == k,
                                        onClick = { filterAction = k },
                                        label = { Text(lbl, fontSize = 11.sp, maxLines = 1) }
                                    )
                                }
                            }
                        }

                        if (list.isEmpty()) {
                            item(key = "empty_filter") {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MovizColors.BgElevated,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "No contacts in this filter.",
                                        color = MovizColors.TextMuted,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        } else {
                            items(list, key = { it.user.uid }) { item ->
                                val isActionable = item.action == "create" || item.action == "update"
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MovizColors.BgElevated,
                                    border = BorderStroke(1.dp, MovizColors.Border.copy(alpha = 0.6f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = isActionable) { onToggleSelection(item.user.uid) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (isActionable) {
                                            Checkbox(
                                                checked = item.selected,
                                                onCheckedChange = { onToggleSelection(item.user.uid) },
                                                modifier = Modifier.size(22.dp).padding(top = 2.dp),
                                                colors = CheckboxDefaults.colors(checkedColor = MovizColors.Emerald)
                                            )
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                StatusBadge(
                                                    text = if (item.action == "skip_unlabeled") "SKIPPED" else item.action.uppercase(),
                                                    color = when (item.action) {
                                                        "create" -> MovizColors.Sky
                                                        "update" -> MovizColors.Amber
                                                        "skip_unlabeled" -> MovizColors.TextSecondary
                                                        else -> MovizColors.Emerald
                                                    }
                                                )
                                                Text(
                                                    item.user.phone.orEmpty(),
                                                    color = MovizColors.TextMuted,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                if (item.currentContactName.isNotBlank() && item.currentContactName != item.expectedContactName) {
                                                    "${item.currentContactName} → ${item.expectedContactName}"
                                                } else {
                                                    item.expectedContactName
                                                },
                                                color = MovizColors.TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                lineHeight = 16.sp
                                            )
                                            Text(
                                                item.diffReason,
                                                color = MovizColors.TextSecondary,
                                                fontSize = 11.sp,
                                                lineHeight = 15.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Pinned bottom action bar
                if (state.googleContactComparisons.isNotEmpty()) {
                    HorizontalDivider(color = MovizColors.Border)
                    Button(
                        onClick = onSyncSelected,
                        enabled = !state.isSyncingContacts && selectedToSync > 0,
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                    ) {
                        if (state.isSyncingContacts) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF022C22))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            if (state.isSyncingContacts) "Syncing..." else "Sync Selected ($selectedToSync)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChunkMetaDocModal(
    entries: List<ChunkMetaEntry>,
    rawJson: String = "{}",
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onCleanLegacy: () -> Unit,
    onMergeDotFields: () -> Unit = {},
    onSaveRawJson: (String) -> Unit = {},
    onDeleteKey: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var tab by remember { mutableIntStateOf(0) } // 0 = Keys Inspector, 1 = Raw JSON Editor
    var typeFilter by remember { mutableStateOf("All") }
    var search by remember { mutableStateOf("") }
    var jsonText by remember(rawJson) { mutableStateOf(rawJson) }

    val filtered by produceState(initialValue = entries, entries, typeFilter, search) {
        value = withContext(Dispatchers.Default) {
            val q = search.trim().lowercase()
            entries.filter { e ->
                val matchType = when (typeFilter) {
                    "User Chunks" -> e.key.contains("user", true)
                    "Content Chunks" -> e.key.startsWith("movie", true) || e.key.startsWith("series", true) || e.key.contains("chunk", true)
                    "Legacy" -> e.key.startsWith("content_chunk_") || e.key.contains(".")
                    else -> true
                }
                val matchQ = q.isEmpty() || e.key.lowercase().contains(q) || e.rawValue.lowercase().contains(q)
                matchType && matchQ
            }
        }
    }

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Chunk Meta Versions Inspector", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("chunk_meta/versions (${entries.size} keys)", color = MovizColors.TextSecondary, fontSize = 11.sp)
                    }
                    Row {
                        IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = MovizColors.Emerald) }
                        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                    }
                }

                TabRow(selectedTabIndex = tab, containerColor = MovizColors.BgElevated, contentColor = MovizColors.Emerald) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Keys (${entries.size})", fontSize = 12.sp) })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Raw JSON Editor", fontSize = 12.sp) })
                }

                if (tab == 0) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onCleanLegacy, border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.5f))) {
                            Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Amber)
                            Text(" Clean Legacy Keys", color = MovizColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(onClick = onMergeDotFields, border = BorderStroke(1.dp, MovizColors.Purple.copy(alpha = 0.5f))) {
                            Icon(Icons.Default.MergeType, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Purple)
                            Text(" Merge Legacy Dot Fields", color = MovizColors.Purple, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("All", "User Chunks", "Content Chunks", "Legacy").forEach { t ->
                            FilterChip(selected = typeFilter == t, onClick = { typeFilter = t }, label = { Text(t, fontSize = 10.sp) })
                        }
                    }

                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Search keys or nested map values...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (isLoading) {
                        Row(modifier = Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center) {
                            CircularProgressIndicator(color = MovizColors.Emerald)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().height(260.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(filtered, key = { it.key }) { e ->
                                val isLegacy = e.key.startsWith("content_chunk_") || e.key.contains(".")
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MovizColors.BgElevated,
                                    border = BorderStroke(1.dp, if (isLegacy) MovizColors.Amber.copy(alpha = 0.4f) else MovizColors.Border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text(e.key, color = if (isLegacy) MovizColors.Amber else MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                                                if (e.count != null) {
                                                    StatusBadge(text = "${e.count} items", color = MovizColors.Sky)
                                                }
                                            }
                                            Text(e.rawValue.ifBlank { e.updatedAt }, color = MovizColors.TextSecondary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        IconButton(onClick = { onDeleteKey(e.key) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete Key", tint = MovizColors.Red, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = {
                            runCatching { jsonText = JSONObject(jsonText).toString(2) }
                        }) { Text("Prettify", fontSize = 11.sp) }
                        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(jsonText)) }) {
                            Text("Copy", fontSize = 11.sp)
                        }
                        Button(
                            onClick = { onSaveRawJson(jsonText) },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                        ) { Text("Apply JSON", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                    OutlinedTextField(
                        value = jsonText,
                        onValueChange = { jsonText = it },
                        modifier = Modifier.fillMaxWidth().height(320.dp),
                        textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = MovizColors.TextPrimary)
                    )
                }
            }
        }
    }
}

@Composable
fun MergeTwoUsersDialog(
    users: List<UserProfile>,
    onDismiss: () -> Unit,
    onMerge: (primaryUid: String, secondaryUid: String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var primaryUid by remember { mutableStateOf<String?>(null) }
    var secondaryUid by remember { mutableStateOf<String?>(null) }

    val usersByUid by produceState(initialValue = emptyMap<String, UserProfile>(), users) {
        value = withContext(Dispatchers.Default) { users.associateBy { it.uid } }
    }
    val filtered by produceState(initialValue = emptyList<UserProfile>(), users, search) {
        value = withContext(Dispatchers.Default) {
            val q = search.trim().lowercase()
            users.filter { it.role != "owner" && it.status != "deleted" }
                .filter { q.isEmpty() || it.effectiveName.lowercase().contains(q) || it.email.lowercase().contains(q) || it.phone.orEmpty().lowercase().contains(q) }
        }
    }

    val pUser = primaryUid?.let { usersByUid[it] }
    val sUser = secondaryUid?.let { usersByUid[it] }

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.MergeType, contentDescription = null, tint = MovizColors.Purple)
                        Text("Merge Two User Accounts", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                Text("Step 1: Select Primary (Kept). Step 2: Select Secondary (Merged into Primary & Deleted).", color = MovizColors.TextSecondary, fontSize = 11.sp)

                Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Primary (Kept): ${pUser?.effectiveName ?: "None"} ${pUser?.phone?.let { "($it)" } ?: ""}", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text("Secondary (Deleted): ${sUser?.effectiveName ?: "None"} ${sUser?.phone?.let { "($it)" } ?: ""}", color = MovizColors.Red, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search user name, email or phone...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered.take(60), key = { it.uid }) { u ->
                        val isPrimary = u.uid == primaryUid
                        val isSecondary = u.uid == secondaryUid
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.BgElevated,
                            border = BorderStroke(1.dp, when { isPrimary -> MovizColors.Emerald; isSecondary -> MovizColors.Red; else -> MovizColors.Border }),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(u.effectiveName, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${u.phone ?: u.email} • ${roleLabel(u.role)}", color = MovizColors.TextSecondary, fontSize = 11.sp, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (secondaryUid == u.uid) secondaryUid = null
                                        primaryUid = if (isPrimary) null else u.uid
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) { Text(if (isPrimary) "Primary ✓" else "Set Primary", fontSize = 10.sp, color = MovizColors.Emerald) }
                                OutlinedButton(
                                    onClick = {
                                        if (primaryUid == u.uid) primaryUid = null
                                        secondaryUid = if (isSecondary) null else u.uid
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) { Text(if (isSecondary) "Secondary ✓" else "Set Secondary", fontSize = 10.sp, color = MovizColors.Red) }
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (primaryUid != null && secondaryUid != null && primaryUid != secondaryUid) {
                                onMerge(primaryUid!!, secondaryUid!!)
                                onDismiss()
                            }
                        },
                        enabled = primaryUid != null && secondaryUid != null && primaryUid != secondaryUid,
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Purple)
                    ) { Text("Merge Accounts", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
fun GranularAssignContentModal(
    user: UserProfile,
    contentList: List<ContentItem>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    var selected by remember(user.uid) { mutableStateOf(user.assignedContent.toSet()) }
    var search by remember { mutableStateOf("") }
    var onlySelected by remember { mutableStateOf(false) }

    val filtered by produceState(initialValue = emptyList<ContentItem>(), contentList, search, onlySelected, selected) {
        value = withContext(Dispatchers.Default) {
            val q = search.trim().lowercase()
            contentList.filter { item ->
                val matchQ = q.isEmpty() || item.title.lowercase().contains(q) || item.year.toString().contains(q)
                val hasItemOrSeason = selected.contains(item.id) ||
                    item.seasons.any { s -> selected.contains("${item.id}:${s.id}") || selected.contains("${item.id}:s${s.seasonNumber}") }
                val matchSel = !onlySelected || hasItemOrSeason
                matchQ && matchSel
            }
        }
    }

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Assign Content & Seasons", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("${user.effectiveName} • ${selected.size} entry(ies)", color = MovizColors.TextSecondary, fontSize = 12.sp)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search movies or series...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(selected = onlySelected, onClick = { onlySelected = !onlySelected }, label = { Text("Selected Only", fontSize = 11.sp) })
                    Row {
                        TextButton(onClick = { selected = selected + filtered.map { it.id } }) { Text("Select Filtered", fontSize = 11.sp, color = MovizColors.Emerald) }
                        TextButton(onClick = { selected = emptySet() }) { Text("Clear All", fontSize = 11.sp, color = MovizColors.Red) }
                    }
                }

                LazyColumn(modifier = Modifier.fillMaxWidth().height(330.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(filtered, key = { it.id }) { item ->
                        val wholeSelected = selected.contains(item.id)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.BgElevated,
                            border = BorderStroke(1.dp, if (wholeSelected) MovizColors.Emerald.copy(alpha = 0.5f) else MovizColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable { selected = if (wholeSelected) selected - item.id else selected + item.id },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = wholeSelected,
                                        onCheckedChange = { selected = if (wholeSelected) selected - item.id else selected + item.id },
                                        colors = CheckboxDefaults.colors(checkedColor = MovizColors.Emerald)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${item.type.uppercase()} • ${item.year}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                    }
                                }
                                if (item.type == "series" && item.seasons.isNotEmpty()) {
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()).padding(start = 36.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        item.seasons.forEach { s ->
                                            val key = "${item.id}:${s.id}"
                                            val sSelected = selected.contains(key) || wholeSelected
                                            FilterChip(
                                                selected = sSelected,
                                                onClick = { selected = if (selected.contains(key)) selected - key else selected + key },
                                                label = { Text("S${s.seasonNumber}", fontSize = 10.sp) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(selected.toList())
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) { Text("Save (${selected.size})", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
