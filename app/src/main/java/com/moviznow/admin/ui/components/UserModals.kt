package com.moviznow.admin.ui.components

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.moviznow.admin.data.model.ChunkMetaEntry
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.FcmRegistryInfo
import com.moviznow.admin.data.model.FcmStatus
import com.moviznow.admin.data.model.MovieRequestRecord
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.data.model.UserReview
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.roleColor
import com.moviznow.admin.ui.theme.roleLabel
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminUiState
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
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var activeTab by remember(user.uid) { mutableIntStateOf(0) } // 0 = Profile & Access, 1 = Activity & Lists, 2 = Raw Data Fields

    val pulseTransition = rememberInfiniteTransition(label = "online_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(800), repeatMode = RepeatMode.Reverse),
        label = "pulse_alpha"
    )
    val isOnline = remember(user.lastActive) { ChunkCodec.isUserOnline(user.lastActive) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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
                        Column(
                            modifier = Modifier
                                .heightIn(max = 480.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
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
                                            FilterChip(
                                                selected = user.isWhitelisted,
                                                onClick = { onToggleWhitelist(user) },
                                                label = { Text(if (user.isWhitelisted) "Whitelisted ✓" else "Whitelist Phone", fontSize = 10.sp) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MovizColors.Emerald.copy(alpha = 0.2f),
                                                    selectedLabelColor = MovizColors.Emerald
                                                )
                                            )
                                        }
                                    }

                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (user.web) StatusBadge(text = "Web", color = MovizColors.Blue)
                                        if (user.isAndroidUser) StatusBadge(text = "Android", color = MovizColors.Emerald)
                                        if (user.conshare) StatusBadge(text = "ConShare", color = MovizColors.Purple)
                                        if (user.isGoogleUser) StatusBadge(text = "Google Auth", color = MovizColors.Sky)
                                        if (!user.preferredLanguage.isNullOrBlank()) StatusBadge(text = "Lang: ${user.preferredLanguage}", color = MovizColors.TextSecondary)
                                    }

                                    if (!user.deviceOs.isNullOrBlank() || !user.deviceModel.isNullOrBlank()) {
                                        Text("Device: ${user.deviceOs ?: ""} ${user.deviceModel ?: ""}".trim(), color = MovizColors.TextSecondary, fontSize = 11.sp)
                                    }
                                    Text("Joined: ${user.createdAt.take(19).replace("T", " ").ifBlank { "Unknown" }}", color = MovizColors.TextSecondary, fontSize = 11.sp)

                                    val age = ChunkCodec.calculateAge(user.dob)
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
                                            "Expiry: ${user.expiryDate?.take(19)?.replace("T", " ") ?: "None"}",
                                            color = if (user.status == "expired") MovizColors.Red else MovizColors.Emerald,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }

                            // Notification Services Configured
                            Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Notification Services Configured", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        OutlinedButton(
                                            onClick = { onCheckFcmRegistry(user.uid) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) { Text("Check fcm_tokens", fontSize = 10.sp, color = MovizColors.Emerald) }
                                    }
                                    Text("FCM Status: ${user.fcmStatus.name} (${user.fcmToken?.take(18) ?: "No Token"})", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                    if (fcmRegistryInfo != null) {
                                        Text(
                                            if (fcmRegistryInfo.tokenFound) "fcm_tokens: FOUND (${fcmRegistryInfo.tokenPreview})" else "fcm_tokens: NOT FOUND",
                                            color = if (fcmRegistryInfo.tokenFound) MovizColors.Emerald else MovizColors.Amber,
                                            fontSize = 11.sp
                                        )
                                    }

                                    HorizontalDivider(color = MovizColors.Border)
                                    val prefs = user.notificationPreferences
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("FCM Push Master", color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        Switch(
                                            checked = prefs.fcm.enabled,
                                            onCheckedChange = { onUpdateNotificationPref(user.uid, true, "enabled", it) },
                                            colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald)
                                        )
                                    }
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChip(selected = prefs.fcm.newContent, onClick = { onUpdateNotificationPref(user.uid, true, "newContent", !prefs.fcm.newContent) }, label = { Text("New Content", fontSize = 10.sp) })
                                        FilterChip(selected = prefs.fcm.membership, onClick = { onUpdateNotificationPref(user.uid, true, "membership", !prefs.fcm.membership) }, label = { Text("Membership", fontSize = 10.sp) })
                                        FilterChip(selected = prefs.fcm.orders, onClick = { onUpdateNotificationPref(user.uid, true, "orders", !prefs.fcm.orders) }, label = { Text("Orders", fontSize = 10.sp) })
                                    }

                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Email Notifications Master", color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        Switch(
                                            checked = prefs.email.enabled,
                                            onCheckedChange = { onUpdateNotificationPref(user.uid, false, "enabled", it) },
                                            colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Sky)
                                        )
                                    }
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChip(selected = prefs.email.loginAlerts, onClick = { onUpdateNotificationPref(user.uid, false, "loginAlerts", !prefs.email.loginAlerts) }, label = { Text("Login Alerts", fontSize = 10.sp) })
                                        FilterChip(selected = prefs.email.newContent, onClick = { onUpdateNotificationPref(user.uid, false, "newContent", !prefs.email.newContent) }, label = { Text("New Content", fontSize = 10.sp) })
                                        FilterChip(selected = prefs.email.membership, onClick = { onUpdateNotificationPref(user.uid, false, "membership", !prefs.email.membership) }, label = { Text("Membership", fontSize = 10.sp) })
                                        FilterChip(selected = prefs.email.orders, onClick = { onUpdateNotificationPref(user.uid, false, "orders", !prefs.email.orders) }, label = { Text("Orders", fontSize = 10.sp) })
                                    }
                                }
                            }

                            // Management & Permissions
                            if (user.permissions.isNotEmpty() || user.isUserManager || !user.managedBy.isNullOrBlank()) {
                                Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Management & Access", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        if (user.isUserManager) StatusBadge(text = "User Manager", color = MovizColors.Purple)
                                        if (!user.managedBy.isNullOrBlank()) {
                                            val mgr = allUsers.find { it.uid == user.managedBy }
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
                                                val c = allContent.find { it.id == contentId }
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

                    1 -> {
                        // ==================== TAB 1: ACTIVITY & LISTS ====================
                        Column(
                            modifier = Modifier
                                .heightIn(max = 480.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Telemetry & Presence", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        OutlinedButton(
                                            onClick = onRunExpiryCheck,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) { Text("Scan Activity / Expiry", fontSize = 10.sp, color = MovizColors.Sky) }
                                    }
                                    Text(
                                        "Last Active: ${if (isOnline) "Online now" else ChunkCodec.formatRelativeTime(user.lastActive)} • Sessions: ${user.sessionsCount} • Time: ${ChunkCodec.formatTimeSpent(user.timeSpent)}",
                                        color = if (isOnline) MovizColors.Emerald else MovizColors.TextSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            val favTitles = user.favorites.map { id -> allContent.find { it.id == id }?.title ?: id }
                            Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Favorites (${favTitles.size})", color = MovizColors.Pink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    if (favTitles.isEmpty()) Text("No favorites saved", color = MovizColors.TextMuted, fontSize = 11.sp)
                                    else favTitles.forEachIndexed { i, t -> Text("${i + 1}. $t", color = MovizColors.TextSecondary, fontSize = 11.sp) }
                                }
                            }

                            val wlTitles = user.watchLater.map { id -> allContent.find { it.id == id }?.title ?: id }
                            Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Watch Later (${wlTitles.size})", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    if (wlTitles.isEmpty()) Text("Watch Later is empty", color = MovizColors.TextMuted, fontSize = 11.sp)
                                    else wlTitles.forEachIndexed { i, t -> Text("${i + 1}. $t", color = MovizColors.TextSecondary, fontSize = 11.sp) }
                                }
                            }

                            Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Click History (${user.clickHistory.size})", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    if (user.clickHistory.isEmpty()) {
                                        Text("No clicks recorded", color = MovizColors.TextMuted, fontSize = 11.sp)
                                    } else {
                                        user.clickHistory.take(25).forEach { ch ->
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("• ${ch.title}", color = MovizColors.TextSecondary, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                StatusBadge(text = "${ch.clicks}x", color = MovizColors.Sky)
                                            }
                                        }
                                    }
                                }
                            }

                            Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Reported Links (${user.reportedLinks.size})", color = MovizColors.Red, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    if (user.reportedLinks.isEmpty()) {
                                        Text("No reported links", color = MovizColors.TextMuted, fontSize = 11.sp)
                                    } else {
                                        user.reportedLinks.take(15).forEach { rl ->
                                            Text("• ${rl.contentTitle} - ${rl.linkName} [${rl.status.uppercase()}]", color = MovizColors.TextSecondary, fontSize = 11.sp)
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
                        Text(" Send Email", fontSize = 11.sp, color = MovizColors.Sky)
                    }
                    OutlinedButton(onClick = { onSyncSingleContact(user) }) {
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
    var rawJsonText by remember(user.uid, user.rawFields) { mutableStateOf(mapToPrettyJson(user.rawFields)) }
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

    val filteredFields = remember(mergedFields, fieldSearch, typeFilter) {
        val q = fieldSearch.trim().lowercase()
        mergedFields.entries
            .filter { typeFilter == "All" || fieldTypeLabel(it.value) == typeFilter }
            .filter { q.isEmpty() || it.key.lowercase().contains(q) || it.value.toString().lowercase().contains(q) }
            .sortedBy { it.key }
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
    onOpenRawFields: (UserProfile) -> Unit
) {
    var displayName by remember(user.uid) { mutableStateOf(user.displayName) }
    var email by remember(user.uid) { mutableStateOf(user.email) }
    var role by remember(user.uid) { mutableStateOf(user.role) }
    var status by remember(user.uid) { mutableStateOf(user.status) }
    var expiryDate by remember(user.uid) { mutableStateOf(user.expiryDate.orEmpty()) }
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

    val roles = listOf("user", "basic", "vip", "selected_content", "trial", "user_manager", "content_manager", "manager", "admin")
    val statuses = listOf("pending", "active", "expired", "suspended")
    val availablePermissions = listOf("user_manager", "content_manager", "manager", "admin")
    val managerCandidates = remember(allUsers) {
        allUsers.filter { it.isUserManager || it.role in setOf("user_manager", "manager", "admin", "owner") }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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

                Column(
                    modifier = Modifier
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone (+92...)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.weight(1f))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = dob, onValueChange = { dob = it }, label = { Text("DOB (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.weight(1f))
                        val computedAge = ChunkCodec.calculateAge(dob)
                        if (computedAge != null) {
                            StatusBadge(text = "$computedAge yrs", color = MovizColors.Sky)
                        }
                    }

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

                    if (expiryDate == "Lifetime") {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.Amber.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Lifetime Access Enabled", color = MovizColors.Amber, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(10.dp))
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
                        OutlinedButton(
                            onClick = {
                                expiryDate = ChunkCodec.addDaysToExpiryIso(expiryDate.ifBlank { null }, 7)
                                status = "active"
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) { Text("+7d Trial", fontSize = 11.sp, color = MovizColors.Sky) }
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
                        OutlinedButton(
                            onClick = { expiryDate = "" },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) { Text("Clear", fontSize = 11.sp, color = MovizColors.Red) }
                    }

                    val mgrName = allUsers.find { it.uid == managedBy }?.effectiveName ?: managedBy.ifBlank { "None" }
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

                    OutlinedButton(onClick = { onToggleWhitelist(user) }, modifier = Modifier.fillMaxWidth()) {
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

                HorizontalDivider(color = MovizColors.Border)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val map = mutableMapOf<String, Any?>(
                                "displayName" to displayName.trim(),
                                "email" to email.trim(),
                                "role" to role,
                                "status" to status,
                                "expiryDate" to (expiryDate.trim().ifBlank { "__DELETE_FIELD__" }),
                                "phone" to (phone.trim().ifBlank { "__DELETE_FIELD__" }),
                                "city" to (city.trim().ifBlank { "__DELETE_FIELD__" }),
                                "gender" to (gender.trim().ifBlank { "__DELETE_FIELD__" }),
                                "dob" to (dob.trim().ifBlank { "__DELETE_FIELD__" }),
                                "conshare" to conshare,
                                "isUserManager" to isUserManager,
                                "permissions" to permissions.toList(),
                                "managedBy" to (managedBy.trim().ifBlank { "__DELETE_FIELD__" })
                            )
                            if (expiryDate.trim() != user.expiryDate.orEmpty().trim()) {
                                map["expiryNoticeSent"] = false
                                map["expiryNoticeSentDate"] = "__DELETE_FIELD__"
                                map["lastExpiryNoticeFor"] = "__DELETE_FIELD__"
                                map["lastExpiryNoticeSentAt"] = "__DELETE_FIELD__"
                            }
                            onQueueUpdate(user.uid, map, notifyOnSave)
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
    onOpenRawFields: (UserProfile) -> Unit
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
        mutableStateOf(if (isCreate) ChunkCodec.extendExpiryIso(null, 1) else user.expiryDate.orEmpty())
    }
    var phone by remember { mutableStateOf(user.phone.orEmpty()) }
    var city by remember { mutableStateOf(user.city.orEmpty()) }
    var conshare by remember { mutableStateOf(user.conshare) }
    var isUserManager by remember { mutableStateOf(user.isUserManager) }
    var managedBy by remember { mutableStateOf(user.managedBy.orEmpty()) }
    var showManagerPicker by remember { mutableStateOf(false) }

    val pendingUsers = remember(allUsers, pendingSearch) {
        val q = pendingSearch.trim().lowercase()
        allUsers.filter { it.uid.startsWith("pending_") }.filter {
            q.isEmpty() || it.effectiveName.lowercase().contains(q) || it.phone.orEmpty().lowercase().contains(q) || it.email.lowercase().contains(q)
        }
    }
    val roles = listOf("user", "basic", "vip", "selected_content", "trial", "user_manager", "content_manager", "manager", "admin")
    val statuses = listOf("pending", "active", "expired", "suspended")
    val managerCandidates = remember(allUsers) {
        allUsers.filter { it.isUserManager || it.role in setOf("user_manager", "manager", "admin", "owner") }
    }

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

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(max = 480.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isCreate && pendingUsers.isNotEmpty()) {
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

                    OutlinedTextField(
                        value = expiryDate,
                        onValueChange = { expiryDate = it },
                        label = { Text("Expiry Date (ISO or Lifetime)") },
                        leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        OutlinedButton(onClick = { expiryDate = ChunkCodec.addDaysToExpiryIso(expiryDate.ifBlank { null }, 7); status = "active" }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                            Text("+7d Trial", fontSize = 11.sp, color = MovizColors.Sky)
                        }
                        listOf(1 to "+1M", 3 to "+3M", 6 to "+6M", 12 to "+1Y").forEach { (m, label) ->
                            OutlinedButton(onClick = { expiryDate = ChunkCodec.extendExpiryIso(expiryDate.ifBlank { null }, m); status = "active" }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                Text(label, fontSize = 11.sp, color = MovizColors.Emerald)
                            }
                        }
                        OutlinedButton(onClick = { expiryDate = "Lifetime"; status = "active" }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                            Text("Lifetime", fontSize = 11.sp, color = MovizColors.Amber)
                        }
                        OutlinedButton(onClick = { expiryDate = "" }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                            Text("Clear", fontSize = 11.sp, color = MovizColors.Red)
                        }
                    }

                    if (!isCreate) {
                        val mgrName = allUsers.find { it.uid == managedBy }?.effectiveName ?: managedBy.ifBlank { "None" }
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

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (isCreate) {
                                if (displayName.isBlank() && email.isBlank() && phone.isBlank()) return@Button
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
                                        expiryDate.trim().ifBlank { null },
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
                                        expiryDate.trim().ifBlank { null },
                                        conshare
                                    )
                                }
                            } else {
                                onQueueUpdate(
                                    user.uid,
                                    mapOf(
                                        "displayName" to displayName.trim(),
                                        "role" to role,
                                        "status" to status,
                                        "expiryDate" to (expiryDate.trim().ifBlank { "__DELETE_FIELD__" }),
                                        "phone" to (phone.trim().ifBlank { "__DELETE_FIELD__" }),
                                        "city" to (city.trim().ifBlank { "__DELETE_FIELD__" }),
                                        "conshare" to conshare,
                                        "isUserManager" to isUserManager,
                                        "managedBy" to (managedBy.trim().ifBlank { "__DELETE_FIELD__" })
                                    )
                                )
                            }
                            onDismiss()
                        },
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

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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
                                    Text("Profile Token: ${user.fcmToken?.take(28) ?: "None"}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                    if (fcmRegistryInfo != null) {
                                        Text(
                                            text = if (fcmRegistryInfo.tokenFound) "Registry: FOUND (${fcmRegistryInfo.tokenPreview}) • Updated: ${fcmRegistryInfo.updatedAt ?: "N/A"}"
                                            else "Registry: NOT FOUND in fcm_tokens",
                                            color = if (fcmRegistryInfo.tokenFound) MovizColors.Emerald else MovizColors.Amber,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                            Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Telemetry", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("Sessions: ${user.sessionsCount} • Time Spent: ${ChunkCodec.formatTimeSpent(user.timeSpent)}", color = MovizColors.TextSecondary, fontSize = 12.sp)
                                    Text("Device: ${user.deviceOs ?: "-"} ${user.deviceModel ?: ""} • Web=${user.web}, Android=${user.android}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                    Text("Created: ${user.createdAt.take(19).replace("T", " ")}", color = MovizColors.TextMuted, fontSize = 11.sp)
                                }
                            }
                            Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Click History (${user.clickHistory.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    user.clickHistory.take(15).forEach { ch ->
                                        Text("• ${ch.title} (${ch.clicks}x)", color = MovizColors.TextSecondary, fontSize = 11.sp)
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

    AlertDialog(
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
                Button(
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
                    enabled = !isSubmitting && tempPassword.length >= 6,
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text(if (isSubmitting) "Saving..." else "Set Password", fontWeight = FontWeight.Bold) }
            } else {
                Button(
                    onClick = {
                        if (!isSubmitting) {
                            isSubmitting = true
                            onResetPassword(null, false, true) { ok, _, msg ->
                                isSubmitting = false
                                resultMessage = msg ?: if (ok) "Password cleared" else "Failed to clear password"
                            }
                        }
                    },
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text(if (isSubmitting) "Clearing..." else "Clear Password", fontWeight = FontWeight.Bold) }
            }
        },
        dismissButton = {
            if (resultTempPassword == null && resultMessage == null) {
                TextButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
            }
        }
    )
}

@Composable
fun SendEmailConfirmModal(
    user: UserProfile,
    onDismiss: () -> Unit,
    onConfirmSend: () -> Unit
) {
    val isSynthetic = user.email.isBlank() || user.email.endsWith("@moviznow.com")
    val templateName = when {
        user.status == "expired" -> "Membership Expired Alert"
        user.status == "suspended" -> "Account Suspended Notice"
        user.role == "vip" && user.status == "active" -> "VIP Membership Activated"
        user.status == "active" -> "Membership Activated / Renewed"
        else -> "Account Status Update"
    }
    val subjectPreview = "MovizNow: $templateName (${user.effectiveName})"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MovizColors.BgSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!user.photoURL.isNullOrBlank()) {
                    AsyncImage(model = user.photoURL, contentDescription = null, modifier = Modifier.size(36.dp).clip(CircleShape))
                } else {
                    Surface(shape = CircleShape, color = MovizColors.BgElevated, modifier = Modifier.size(36.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(user.effectiveName.firstOrNull()?.uppercase() ?: "?", color = MovizColors.Sky, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text("Send Membership Email?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Recipient: ${user.effectiveName}", color = MovizColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("Email: ${user.email.ifBlank { "None" }}", color = if (isSynthetic) MovizColors.Red else MovizColors.Emerald, fontSize = 12.sp)
                Text("Role: ${roleLabel(user.role)} • Status: ${user.status.uppercase()} • Expiry: ${user.expiryDate ?: "None"}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Email Notification Preview", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Text("Template: $templateName", color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("Subject: $subjectPreview", color = MovizColors.TextSecondary, fontSize = 11.sp)
                    }
                }
                if (isSynthetic) {
                    Text("Warning: Synthetic @moviznow.com phone email cannot receive external emails.", color = MovizColors.Red, fontSize = 11.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmSend()
                    onDismiss()
                },
                enabled = !isSynthetic,
                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color(0xFF082F49))
            ) { Text("Send Status Email", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
        }
    )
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

    val filtered = remember(entries, users, search) {
        val q = search.trim().lowercase()
        entries.filter { entry ->
            if (q.isEmpty()) return@filter true
            val phonePart = entry.substringBefore(":")
            val uidPart = entry.substringAfter(":", "").takeIf { it.isNotBlank() }
            val owner = users.find { u ->
                (uidPart != null && u.uid == uidPart) || ChunkCodec.phoneMatchKey(u.phone) == ChunkCodec.phoneMatchKey(phonePart)
            }
            entry.lowercase().contains(q) ||
                owner?.effectiveName?.lowercase()?.contains(q) == true ||
                owner?.email?.lowercase()?.contains(q) == true
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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
                                val matchedUser = users.find { ChunkCodec.phoneMatchKey(it.phone) == ChunkCodec.phoneMatchKey(phoneInput) }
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
                        val phonePart = entry.substringBefore(":")
                        val uidPart = entry.substringAfter(":", "").takeIf { it.isNotBlank() }
                        val ownerUser = users.find { u ->
                            (uidPart != null && u.uid == uidPart) || ChunkCodec.phoneMatchKey(u.phone) == ChunkCodec.phoneMatchKey(phonePart)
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
                                            text = if (ownerUser != null) "Registered" else "Pending Login",
                                            color = if (ownerUser != null) MovizColors.Emerald else MovizColors.Amber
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

@Composable
fun GoogleContactsCompareModal(
    state: AdminUiState,
    onDismiss: () -> Unit,
    onSaveManualToken: (String, String) -> Unit,
    onRefreshServerToken: () -> Unit,
    onDisconnect: () -> Unit,
    onCompare: () -> Unit,
    onToggleSelection: (String) -> Unit,
    onSyncSelected: () -> Unit
) {
    var tokenInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf(state.googleContactsEmail ?: "wmoviznow@gmail.com") }
    var filterAction by remember { mutableStateOf("needs_action") }

    val list = remember(state.googleContactComparisons, filterAction) {
        when (filterAction) {
            "needs_action" -> state.googleContactComparisons.filter { it.action != "synced" }
            "create" -> state.googleContactComparisons.filter { it.action == "create" }
            "update" -> state.googleContactComparisons.filter { it.action == "update" }
            "synced" -> state.googleContactComparisons.filter { it.action == "synced" }
            else -> state.googleContactComparisons
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Contacts, contentDescription = null, tint = MovizColors.Emerald)
                        Column {
                            Text("Google Contacts Compare & Sync", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(
                                if (state.googleContactsAuthorized) "Connected: ${state.googleContactsEmail ?: "Authorized"}" else "Not Authorized",
                                color = if (state.googleContactsAuthorized) MovizColors.Emerald else MovizColors.Amber,
                                fontSize = 11.sp
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            OutlinedButton(onClick = onRefreshServerToken) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text(" Refresh Server Token", fontSize = 11.sp)
                            }
                            Button(
                                onClick = onCompare,
                                enabled = !state.isComparingContacts && !state.googleContactsAccessToken.isNullOrBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color(0xFF082F49))
                            ) {
                                if (state.isComparingContacts) CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                else Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text(if (state.googleContactComparisons.isEmpty()) " Compare Contacts" else " Re-Scan", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            if (state.googleContactsAuthorized) {
                                OutlinedButton(onClick = onDisconnect, border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f))) {
                                    Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Red)
                                    Text(" Disconnect", fontSize = 11.sp, color = MovizColors.Red)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = tokenInput,
                                onValueChange = { tokenInput = it },
                                label = { Text("Paste OAuth Access Token") },
                                singleLine = true,
                                modifier = Modifier.weight(1.4f)
                            )
                            OutlinedTextField(
                                value = emailInput,
                                onValueChange = { emailInput = it },
                                label = { Text("Email") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = {
                                if (tokenInput.isNotBlank()) {
                                    onSaveManualToken(tokenInput, emailInput)
                                    tokenInput = ""
                                }
                            }) { Text("Save", fontSize = 11.sp) }
                        }
                    }
                }

                if (state.contactsSyncProgress != null) {
                    val (done, total) = state.contactsSyncProgress
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Syncing contacts: $done / $total", color = MovizColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        LinearProgressIndicator(
                            progress = { if (total > 0) done.toFloat() / total else 0f },
                            modifier = Modifier.fillMaxWidth(),
                            color = MovizColors.Emerald
                        )
                    }
                }

                if (state.googleContactComparisons.isNotEmpty()) {
                    val createCnt = state.googleContactComparisons.count { it.action == "create" }
                    val updateCnt = state.googleContactComparisons.count { it.action == "update" }
                    val syncedCnt = state.googleContactComparisons.count { it.action == "synced" }

                    // KPI Summary Strip
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            Triple("Checked", state.googleContactComparisons.size, MovizColors.TextPrimary),
                            Triple("Mismatch", updateCnt, MovizColors.Amber),
                            Triple("Missing", createCnt, MovizColors.Sky),
                            Triple("Synced", syncedCnt, MovizColors.Emerald)
                        ).forEach { (lbl, cnt, clr) ->
                            Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated, modifier = Modifier.weight(1f)) {
                                Column(modifier = Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("$cnt", color = clr, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text(lbl, color = MovizColors.TextMuted, fontSize = 10.sp)
                                }
                            }
                        }
                    }

                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "needs_action" to "Pending (${createCnt + updateCnt})",
                            "create" to "Create ($createCnt)",
                            "update" to "Update ($updateCnt)",
                            "synced" to "Synced ($syncedCnt)",
                            "all" to "All (${state.googleContactComparisons.size})"
                        ).forEach { (k, lbl) ->
                            FilterChip(selected = filterAction == k, onClick = { filterAction = k }, label = { Text(lbl, fontSize = 11.sp) })
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().height(230.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(list, key = { it.user.uid }) { item ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MovizColors.BgElevated,
                                modifier = Modifier.fillMaxWidth().clickable(enabled = item.action != "synced") { onToggleSelection(item.user.uid) }
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (item.action != "synced") {
                                        Checkbox(
                                            checked = item.selected,
                                            onCheckedChange = { onToggleSelection(item.user.uid) },
                                            colors = CheckboxDefaults.colors(checkedColor = MovizColors.Emerald)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            StatusBadge(
                                                text = item.action.uppercase(),
                                                color = when (item.action) {
                                                    "create" -> MovizColors.Sky
                                                    "update" -> MovizColors.Amber
                                                    else -> MovizColors.Emerald
                                                }
                                            )
                                            Text(item.user.phone.orEmpty(), color = MovizColors.TextMuted, fontSize = 11.sp)
                                        }
                                        if (item.currentContactName.isNotBlank() && item.currentContactName != item.expectedContactName) {
                                            Text("${item.currentContactName} → ${item.expectedContactName}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        } else {
                                            Text(item.expectedContactName, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                        Text(item.diffReason, color = MovizColors.TextSecondary, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }

                    val selectedToSync = state.googleContactComparisons.count { it.selected && it.action != "synced" }
                    Button(
                        onClick = onSyncSelected,
                        enabled = !state.isSyncingContacts && selectedToSync > 0,
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (state.isSyncingContacts) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF022C22))
                        Text(if (state.isSyncingContacts) " Syncing..." else "Sync Selected ($selectedToSync)", fontWeight = FontWeight.Bold)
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

    val filtered = remember(entries, typeFilter, search) {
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

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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

    val filtered = remember(users, search) {
        val q = search.trim().lowercase()
        users.filter { it.role != "owner" && it.status != "deleted" }
            .filter { q.isEmpty() || it.effectiveName.lowercase().contains(q) || it.email.lowercase().contains(q) || it.phone.orEmpty().lowercase().contains(q) }
    }

    val pUser = users.find { it.uid == primaryUid }
    val sUser = users.find { it.uid == secondaryUid }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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

    val filtered = remember(contentList, search, onlySelected, selected) {
        val q = search.trim().lowercase()
        contentList.filter { item ->
            val matchQ = q.isEmpty() || item.title.lowercase().contains(q) || item.year.toString().contains(q)
            val hasItemOrSeason = selected.contains(item.id) ||
                item.seasons.any { s -> selected.contains("${item.id}:${s.id}") || selected.contains("${item.id}:s${s.seasonNumber}") }
            val matchSel = !onlySelected || hasItemOrSeason
            matchQ && matchSel
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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
