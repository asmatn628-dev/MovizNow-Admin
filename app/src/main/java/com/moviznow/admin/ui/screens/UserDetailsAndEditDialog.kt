package com.moviznow.admin.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.MovieRequestRecord
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.roleColor
import com.moviznow.admin.ui.theme.roleLabel
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

internal fun isUserFcmRegistered(u: UserProfile, state: AdminUiState): Boolean {
    val rawNotifPrefs = u.rawFields["notificationPreferences"] as? Map<*, *>
    val rawFcmEnabled = (rawNotifPrefs?.get("fcm") as? Map<*, *>)?.get("enabled") as? Boolean
    return !u.fcmToken.isNullOrBlank() ||
        state.fcmRegisteredUids.contains(u.uid) ||
        (u.email.isNotBlank() && state.fcmRegisteredEmails.contains(u.email.lowercase(Locale.US).trim())) ||
        u.notification == "yes" ||
        rawFcmEnabled == true
}

internal fun isUserFcmActive(u: UserProfile, state: AdminUiState): Boolean {
    if (!isUserFcmRegistered(u, state)) return false
    val disabled = u.notification == "no" || u.isFcmDisabled || !u.notificationPreferences.fcm.enabled
    return !disabled
}

internal fun openWhatsAppSmartReminder(context: Context, user: UserProfile, headerText: String): Boolean {
    val rawPhone = user.phone?.trim().orEmpty()
    if (rawPhone.isBlank()) return false
    val digits = ChunkCodec.standardizePhone(rawPhone).filter { it.isDigit() }
    if (digits.isBlank()) return false

    val name = user.displayName.takeIf { it.isNotBlank() && it != "No Name" } ?: "there"
    val appTitle = headerText.ifBlank { "MovizNow" }
    val todayYmd = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val isJoiningDate = user.createdAt.take(10) == todayYmd
    val welcomeText = if (isJoiningDate) "Welcome to $appTitle App. " else ""
    val membershipType = if (user.role == "trial") "Trial" else "Membership"
    val isExpired = user.status == "expired" ||
        (!user.expiryDate.isNullOrBlank() && user.expiryDate != "Lifetime" && ChunkCodec.isUserExpired(user.expiryDate))

    val message = if (isExpired) {
        "Assalam O Alaikum! $name,\n\nYour $membershipType for $appTitle app is Expired. Please renew to continue enjoying our services.\nVisit Now: MovizNow.com\nThank You"
    } else if (!user.expiryDate.isNullOrBlank() && user.expiryDate != "Lifetime") {
        val cleanYmd = ChunkCodec.toDateInputYmd(user.expiryDate).ifBlank { user.expiryDate.substringBefore("T") }
        val parts = cleanYmd.split("-")
        var diffDays = 30L
        if (parts.size == 3) {
            val y = parts[0].toIntOrNull()
            val m = parts[1].toIntOrNull()
            val d = parts[2].toIntOrNull()
            if (y != null && m != null && d != null) {
                val targetCal = Calendar.getInstance().apply {
                    set(y, m - 1, d, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val todayCal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                diffDays = ceil((targetCal.timeInMillis - todayCal.timeInMillis) / (1000.0 * 60.0 * 60.0 * 24.0)).toLong()
            }
        }
        val expiryStr = ChunkCodec.formatExpiryDisplay(user.expiryDate)
        when {
            diffDays <= 0 -> "Assalam O Alaikum! $name,\n\nYour $membershipType for $appTitle app is Expired. Please renew to continue enjoying our services.\nVisit Now: MovizNow.com\nThank You"
            diffDays > 5 -> "Assalam O Alaikum! $name,\n\nYour Membership Expiry date for MovizNow is *$expiryStr*\nEnjoy all Unlimited new latest & old Movies & Series on MovizNow without any restrictions with Direct Play (MX Player, VLC and All Video Players) & Download (Also download able with telegram)\nVisit Now: MovizNow.com\nThank You"
            diffDays > 3 -> "Assalam O Alaikum! $name,\n\n${welcomeText}Your $membershipType for $appTitle app will expire on $expiryStr.\nVisit Now: MovizNow.com\nThank You"
            else -> "Assalam O Alaikum! $name,\n\n${welcomeText}Your $membershipType for $appTitle app is expiring very soon on $expiryStr. Please renew to continue enjoying our services.\nVisit Now: MovizNow.com\nThank You"
        }
    } else {
        "Assalam O Alaikum! $name,\n\n${welcomeText}This is a friendly reminder regarding your $appTitle $membershipType.\nVisit Now: MovizNow.com\nThank You"
    }

    val encoded = URLEncoder.encode(message, "UTF-8").replace("+", "%20")
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits?text=$encoded")))
    return true
}

internal fun calculateAgeYears(dob: String?): Int? {
    if (dob.isNullOrBlank()) return null
    val parts = dob.substringBefore("T").split("-")
    if (parts.size != 3) return null
    val y = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    val d = parts[2].toIntOrNull() ?: return null
    val now = Calendar.getInstance()
    var age = now.get(Calendar.YEAR) - y
    val curM = now.get(Calendar.MONTH) + 1
    val curD = now.get(Calendar.DAY_OF_MONTH)
    if (curM < m || (curM == m && curD < d)) age--
    return age.takeIf { it in 1..120 }
}

@Composable
fun UserDetailsAndEditDialog(
    user: UserProfile,
    state: AdminUiState,
    initialTab: Int = 0, // 0 = Details, 1 = Edit, 2 = Activity
    onDismiss: () -> Unit,
    onSaveEditWithCascade: (UserProfile, Map<String, Any?>, Boolean) -> Unit,
    onSaveNotificationPrefs: (String, Map<String, Any?>) -> Unit,
    onRemovePermission: (UserProfile, String) -> Unit,
    onRemoveAssignedContent: (UserProfile, String) -> Unit,
    onOpenAssignContent: (UserProfile) -> Unit,
    onOpenAllFields: (UserProfile) -> Unit,
    onOpenPasswordReset: (UserProfile) -> Unit,
    onOpenStatusEmail: (UserProfile) -> Unit,
    onToggleWhitelist: (UserProfile) -> Unit,
    onSyncGoogleContact: (UserProfile) -> Unit,
    onUpdateUserRequest: (String, MovieRequestRecord, String) -> Unit,
    onDeleteUserRequest: (String, MovieRequestRecord) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val currentAdmin = state.currentAdmin
    val isManagerRole = currentAdmin?.role == "user_manager" || currentAdmin?.role == "manager"
    val isAdminOrOwner = currentAdmin?.role == "owner" || currentAdmin?.role == "admin"

    var tab by remember(user.uid, initialTab) { mutableIntStateOf(initialTab) }

    // Edit form state
    var displayName by remember(user.uid) { mutableStateOf(user.displayName) }
    var email by remember(user.uid) { mutableStateOf(user.email) }
    var phone by remember(user.uid) { mutableStateOf(user.phone.orEmpty()) }
    var city by remember(user.uid) { mutableStateOf(user.city.orEmpty()) }
    var gender by remember(user.uid) { mutableStateOf(user.gender.orEmpty()) }
    var dob by remember(user.uid) { mutableStateOf(user.dob.orEmpty()) }
    var preferredLanguage by remember(user.uid) { mutableStateOf(user.preferredLanguage.orEmpty()) }
    var role by remember(user.uid) { mutableStateOf(user.role) }
    var status by remember(user.uid) { mutableStateOf(user.status) }
    var expiryYmd by remember(user.uid) {
        mutableStateOf(
            if (user.expiryDate == "Lifetime") "Lifetime" else ChunkCodec.toDateInputYmd(user.expiryDate)
        )
    }
    var conshare by remember(user.uid) { mutableStateOf(user.conshare) }
    var isUserManager by remember(user.uid) { mutableStateOf(user.isUserManager) }
    var validationError by remember(user.uid) { mutableStateOf<String?>(null) }

    val availableRoles = if (isManagerRole) {
        listOf("user", "basic", "vip", "trial")
    } else {
        listOf("user", "basic", "vip", "selected_content", "trial", "user_manager", "content_manager", "manager", "admin")
    }
    val statuses = listOf("pending", "active", "expired", "suspended")

    val isOnline = remember(user.lastActive) { ChunkCodec.isOnlineNow(user.lastActive) }
    val relLastActive = remember(user.lastActive) { ChunkCodec.formatRelativeTime(user.lastActive) }
    val fcmReg = remember(user, state.fcmRegisteredUids, state.fcmRegisteredEmails) { isUserFcmRegistered(user, state) }
    val fcmAct = remember(user, state.fcmRegisteredUids, state.fcmRegisteredEmails) { isUserFcmActive(user, state) }
    val isSingleSyncing = state.singleSyncingUserId == user.uid

    val managerName = remember(user.managedBy, state.users) {
        user.managedBy?.let { mid -> state.users.find { it.uid == mid }?.effectiveName ?: mid }
    }
    val referrerName = remember(user.referredBy, state.users) {
        user.referredBy?.let { rid ->
            state.users.find {
                it.uid == rid || it.email.equals(rid, ignoreCase = true) ||
                    ChunkCodec.standardizePhone(it.phone) == ChunkCodec.standardizePhone(rid)
            }?.effectiveName ?: rid
        }
    }

    val userReviews = remember(state.userReviews, user.uid, user.email) {
        val lowerEmail = user.email.trim().lowercase(Locale.US)
        val hasRealEmail = lowerEmail.isNotBlank() && !lowerEmail.endsWith("@moviznow.com")
        state.userReviews.filter { r ->
            r.userId == user.uid || (hasRealEmail && r.userEmail.trim().lowercase(Locale.US) == lowerEmail)
        }
    }

    val contentLookup = remember(state.contentList) {
        state.contentList.associateBy { it.id }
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
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            if (!user.photoURL.isNullOrBlank()) {
                                AsyncImage(
                                    model = user.photoURL,
                                    contentDescription = user.effectiveName,
                                    modifier = Modifier.size(46.dp).clip(CircleShape)
                                )
                            } else {
                                Surface(shape = CircleShape, color = MovizColors.BgElevated, modifier = Modifier.size(46.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = user.effectiveName.firstOrNull()?.uppercase() ?: "?",
                                            color = MovizColors.TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp
                                        )
                                    }
                                }
                            }
                            if (isOnline) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .align(Alignment.BottomEnd)
                                        .clip(CircleShape)
                                        .background(MovizColors.Emerald)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = user.effectiveName,
                                    color = MovizColors.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (user.uid.startsWith("pending_")) {
                                    StatusBadge(text = "Pending Auth", color = MovizColors.Amber)
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.clickable {
                                    copyToClipboard(context, "UID", user.uid)
                                    onShowMessage("UID copied: ${user.uid}")
                                }
                            ) {
                                Text(
                                    text = "UID: ${user.uid.take(18)}${if (user.uid.length > 18) "…" else ""}",
                                    color = MovizColors.TextMuted,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp
                                )
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy UID", tint = MovizColors.TextMuted, modifier = Modifier.size(11.dp))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                StatusBadge(text = roleLabel(user.role), color = roleColor(user.role))
                                StatusBadge(text = user.status.uppercase(Locale.US), color = statusColor(user.status))
                                Text(
                                    text = if (isOnline) "Online" else relLastActive,
                                    color = if (isOnline) MovizColors.Emerald else MovizColors.TextMuted,
                                    fontSize = 10.sp,
                                    fontWeight = if (isOnline) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    Row {
                        if (isAdminOrOwner) {
                            IconButton(onClick = { onOpenAllFields(user) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.Tune, contentDescription = "All Fields", tint = MovizColors.Sky, modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = MovizColors.TextSecondary)
                        }
                    }
                }

                TabRow(selectedTabIndex = tab, containerColor = MovizColors.BgElevated, contentColor = MovizColors.Emerald) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Details", fontSize = 12.sp) })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Edit", fontSize = 12.sp) })
                    Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Activity", fontSize = 12.sp) })
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .height(450.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (tab) {
                        0 -> {
                            // Profile Grid Card
                            Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, border = BorderStroke(1.dp, MovizColors.Border)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Account Details", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    DetailRow("Email", if (user.email.endsWith("@moviznow.com")) "${user.phone ?: ""} (Phone Account)" else user.email.ifBlank { "None" })
                                    DetailRow("Phone", user.phone ?: "Not set")
                                    DetailRow("City", user.city?.takeIf { it.isNotBlank() } ?: "Not set")
                                    val age = calculateAgeYears(user.dob)
                                    val dobDisp = buildString {
                                        append(user.dob?.takeIf { it.isNotBlank() } ?: "Not set")
                                        if (age != null) append(" ($age yrs)")
                                    }
                                    DetailRow("Gender / DOB", "${user.gender?.takeIf { it.isNotBlank() } ?: "—"} • $dobDisp")
                                    DetailRow("Language", user.preferredLanguage?.takeIf { it.isNotBlank() } ?: "Default (en)")
                                    DetailRow("Expiry Date", ChunkCodec.formatExpiryDisplay(user.expiryDate))
                                    DetailRow("Joined", user.createdAt.take(10).ifBlank { "Unknown" })
                                    val devInfo = listOfNotNull(
                                        user.deviceOs?.takeIf { it.isNotBlank() },
                                        user.deviceModel?.takeIf { it.isNotBlank() },
                                        user.deviceType?.takeIf { it.isNotBlank() }
                                    ).joinToString(" • ").ifBlank { "Unknown" }
                                    DetailRow("Device", devInfo)
                                    if (!managerName.isNullOrBlank()) DetailRow("Managed By", managerName)
                                    if (!referrerName.isNullOrBlank()) DetailRow("Referred By", referrerName)
                                }
                            }

                            // Notification Services Configured (Admin Editable)
                            val fcmPref = user.notificationPreferences.fcm
                            val emailPref = user.notificationPreferences.email
                            val isFcmMaster = fcmPref.enabled && user.notification != "no" && !user.isFcmDisabled
                            val isEmailMaster = emailPref.enabled && user.emailNotificationsEnabled

                            Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, border = BorderStroke(1.dp, MovizColors.Border)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Notification Services (Admin Editable)", color = MovizColors.Purple, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        StatusBadge(
                                            text = if (fcmReg) (if (fcmAct) "FCM Registered" else "FCM Disabled") else "Not Registered",
                                            color = if (fcmAct) MovizColors.Emerald else if (fcmReg) MovizColors.Amber else MovizColors.TextMuted
                                        )
                                    }

                                    // FCM Master + sub-channels
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(if (isFcmMaster) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff, contentDescription = null, tint = MovizColors.Purple, modifier = Modifier.size(16.dp))
                                            Text("FCM Push Master", color = MovizColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                        Switch(
                                            checked = isFcmMaster,
                                            onCheckedChange = { next ->
                                                val updates = mapOf<String, Any?>(
                                                    "notification" to if (next) "yes" else "no",
                                                    "isFcmDisabled" to !next,
                                                    "notificationPreferences" to mapOf(
                                                        "fcm" to mapOf(
                                                            "enabled" to next,
                                                            "newContent" to fcmPref.newContent,
                                                            "membershipAlerts" to fcmPref.membershipAlerts,
                                                            "membershipExpiry" to fcmPref.membershipAlerts,
                                                            "orders" to fcmPref.orders
                                                        ),
                                                        "email" to mapOf(
                                                            "enabled" to isEmailMaster,
                                                            "loginAlerts" to emailPref.loginAlerts,
                                                            "newContent" to emailPref.newContent,
                                                            "membershipAlerts" to emailPref.membershipAlerts,
                                                            "membershipExpiry" to emailPref.membershipAlerts,
                                                            "orders" to emailPref.orders
                                                        )
                                                    )
                                                )
                                                onSaveNotificationPrefs(user.uid, updates)
                                            },
                                            colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald)
                                        )
                                    }
                                    if (isFcmMaster) {
                                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            FilterChip(
                                                selected = fcmPref.newContent,
                                                onClick = {
                                                    onSaveNotificationPrefs(user.uid, mapOf(
                                                        "notificationPreferences" to mapOf(
                                                            "fcm" to mapOf("enabled" to true, "newContent" to !fcmPref.newContent, "membershipAlerts" to fcmPref.membershipAlerts, "membershipExpiry" to fcmPref.membershipAlerts, "orders" to fcmPref.orders),
                                                            "email" to mapOf("enabled" to isEmailMaster, "loginAlerts" to emailPref.loginAlerts, "newContent" to emailPref.newContent, "membershipAlerts" to emailPref.membershipAlerts, "membershipExpiry" to emailPref.membershipAlerts, "orders" to emailPref.orders)
                                                        )
                                                    ))
                                                },
                                                label = { Text("New Content", fontSize = 10.sp) }
                                            )
                                            FilterChip(
                                                selected = fcmPref.membershipAlerts,
                                                onClick = {
                                                    val nextVal = !fcmPref.membershipAlerts
                                                    onSaveNotificationPrefs(user.uid, mapOf(
                                                        "notificationPreferences" to mapOf(
                                                            "fcm" to mapOf("enabled" to true, "newContent" to fcmPref.newContent, "membershipAlerts" to nextVal, "membershipExpiry" to nextVal, "orders" to fcmPref.orders),
                                                            "email" to mapOf("enabled" to isEmailMaster, "loginAlerts" to emailPref.loginAlerts, "newContent" to emailPref.newContent, "membershipAlerts" to emailPref.membershipAlerts, "membershipExpiry" to emailPref.membershipAlerts, "orders" to emailPref.orders)
                                                        )
                                                    ))
                                                },
                                                label = { Text("Membership", fontSize = 10.sp) }
                                            )
                                            FilterChip(
                                                selected = fcmPref.orders,
                                                onClick = {
                                                    onSaveNotificationPrefs(user.uid, mapOf(
                                                        "notificationPreferences" to mapOf(
                                                            "fcm" to mapOf("enabled" to true, "newContent" to fcmPref.newContent, "membershipAlerts" to fcmPref.membershipAlerts, "membershipExpiry" to fcmPref.membershipAlerts, "orders" to !fcmPref.orders),
                                                            "email" to mapOf("enabled" to isEmailMaster, "loginAlerts" to emailPref.loginAlerts, "newContent" to emailPref.newContent, "membershipAlerts" to emailPref.membershipAlerts, "membershipExpiry" to emailPref.membershipAlerts, "orders" to emailPref.orders)
                                                        )
                                                    ))
                                                },
                                                label = { Text("Orders", fontSize = 10.sp) }
                                            )
                                        }
                                    }

                                    HorizontalDivider(color = MovizColors.Border)

                                    // Email Master + sub-channels
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Default.Email, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(16.dp))
                                            Text("Email Notifications Master", color = MovizColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                        Switch(
                                            checked = isEmailMaster,
                                            onCheckedChange = { next ->
                                                val updates = mapOf<String, Any?>(
                                                    "emailNotificationsEnabled" to next,
                                                    "emailNotificationsDisabled" to !next,
                                                    "unsubscribed" to !next,
                                                    "notificationPreferences" to mapOf(
                                                        "fcm" to mapOf("enabled" to isFcmMaster, "newContent" to fcmPref.newContent, "membershipAlerts" to fcmPref.membershipAlerts, "membershipExpiry" to fcmPref.membershipAlerts, "orders" to fcmPref.orders),
                                                        "email" to mapOf("enabled" to next, "loginAlerts" to emailPref.loginAlerts, "newContent" to emailPref.newContent, "membershipAlerts" to emailPref.membershipAlerts, "membershipExpiry" to emailPref.membershipAlerts, "orders" to emailPref.orders)
                                                    )
                                                )
                                                onSaveNotificationPrefs(user.uid, updates)
                                            },
                                            colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald)
                                        )
                                    }
                                    if (isEmailMaster) {
                                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            FilterChip(
                                                selected = emailPref.loginAlerts,
                                                onClick = {
                                                    onSaveNotificationPrefs(user.uid, mapOf(
                                                        "notificationPreferences" to mapOf(
                                                            "fcm" to mapOf("enabled" to isFcmMaster, "newContent" to fcmPref.newContent, "membershipAlerts" to fcmPref.membershipAlerts, "membershipExpiry" to fcmPref.membershipAlerts, "orders" to fcmPref.orders),
                                                            "email" to mapOf("enabled" to true, "loginAlerts" to !emailPref.loginAlerts, "newContent" to emailPref.newContent, "membershipAlerts" to emailPref.membershipAlerts, "membershipExpiry" to emailPref.membershipAlerts, "orders" to emailPref.orders)
                                                        )
                                                    ))
                                                },
                                                label = { Text("Login Alerts", fontSize = 10.sp) }
                                            )
                                            FilterChip(
                                                selected = emailPref.newContent,
                                                onClick = {
                                                    onSaveNotificationPrefs(user.uid, mapOf(
                                                        "notificationPreferences" to mapOf(
                                                            "fcm" to mapOf("enabled" to isFcmMaster, "newContent" to fcmPref.newContent, "membershipAlerts" to fcmPref.membershipAlerts, "membershipExpiry" to fcmPref.membershipAlerts, "orders" to fcmPref.orders),
                                                            "email" to mapOf("enabled" to true, "loginAlerts" to emailPref.loginAlerts, "newContent" to !emailPref.newContent, "membershipAlerts" to emailPref.membershipAlerts, "membershipExpiry" to emailPref.membershipAlerts, "orders" to emailPref.orders)
                                                        )
                                                    ))
                                                },
                                                label = { Text("New Content", fontSize = 10.sp) }
                                            )
                                            FilterChip(
                                                selected = emailPref.membershipAlerts,
                                                onClick = {
                                                    val nextVal = !emailPref.membershipAlerts
                                                    onSaveNotificationPrefs(user.uid, mapOf(
                                                        "notificationPreferences" to mapOf(
                                                            "fcm" to mapOf("enabled" to isFcmMaster, "newContent" to fcmPref.newContent, "membershipAlerts" to fcmPref.membershipAlerts, "membershipExpiry" to fcmPref.membershipAlerts, "orders" to fcmPref.orders),
                                                            "email" to mapOf("enabled" to true, "loginAlerts" to emailPref.loginAlerts, "newContent" to emailPref.newContent, "membershipAlerts" to nextVal, "membershipExpiry" to nextVal, "orders" to emailPref.orders)
                                                        )
                                                    ))
                                                },
                                                label = { Text("Membership", fontSize = 10.sp) }
                                            )
                                            FilterChip(
                                                selected = emailPref.orders,
                                                onClick = {
                                                    onSaveNotificationPrefs(user.uid, mapOf(
                                                        "notificationPreferences" to mapOf(
                                                            "fcm" to mapOf("enabled" to isFcmMaster, "newContent" to fcmPref.newContent, "membershipAlerts" to fcmPref.membershipAlerts, "membershipExpiry" to fcmPref.membershipAlerts, "orders" to fcmPref.orders),
                                                            "email" to mapOf("enabled" to true, "loginAlerts" to emailPref.loginAlerts, "newContent" to emailPref.newContent, "membershipAlerts" to emailPref.membershipAlerts, "membershipExpiry" to emailPref.membershipAlerts, "orders" to !emailPref.orders)
                                                        )
                                                    ))
                                                },
                                                label = { Text("Orders", fontSize = 10.sp) }
                                            )
                                        }
                                    }
                                }
                            }

                            // Permissions section
                            if (user.permissions.isNotEmpty()) {
                                Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, border = BorderStroke(1.dp, MovizColors.Border)) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Permissions (${user.permissions.size})", color = MovizColors.Amber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            user.permissions.forEach { perm ->
                                                Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgSurface, border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.4f))) {
                                                    Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        Text(perm, color = MovizColors.TextPrimary, fontSize = 11.sp)
                                                        if (isAdminOrOwner) {
                                                            Icon(
                                                                Icons.Default.Close,
                                                                contentDescription = "Remove permission",
                                                                tint = MovizColors.Red,
                                                                modifier = Modifier.size(13.dp).clickable { onRemovePermission(user, perm) }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Assigned Content
                            Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, border = BorderStroke(1.dp, MovizColors.Border)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Assigned Content (${user.assignedContent.size})", color = MovizColors.Pink, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        OutlinedButton(
                                            onClick = { onOpenAssignContent(user) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Icon(Icons.Default.Movie, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Text(" Manage Access", fontSize = 11.sp)
                                        }
                                    }
                                    if (user.assignedContent.isEmpty()) {
                                        Text("No specific content assigned.", color = MovizColors.TextMuted, fontSize = 11.sp)
                                    } else {
                                        user.assignedContent.take(15).forEach { cid ->
                                            val resolvedLabel = if (cid.contains(":")) {
                                                val parts = cid.split(":")
                                                val item = contentLookup[parts[0]]
                                                val season = item?.seasons?.find { it.id == parts[1] }
                                                "${item?.title ?: parts[0]} (S${season?.seasonNumber ?: parts[1]})"
                                            } else {
                                                contentLookup[cid]?.title ?: cid
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("• $resolvedLabel", color = MovizColors.TextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                                IconButton(onClick = { onRemoveAssignedContent(user, cid) }, modifier = Modifier.size(24.dp)) {
                                                    Icon(Icons.Default.Close, contentDescription = "Unassign", tint = MovizColors.Red, modifier = Modifier.size(14.dp))
                                                }
                                            }
                                        }
                                        if (user.assignedContent.size > 15) {
                                            Text("+${user.assignedContent.size - 15} more assigned item(s)", color = MovizColors.TextMuted, fontSize = 10.sp)
                                        }
                                    }
                                }
                            }

                            // User's Movie Requests
                            if (user.movieRequests.isNotEmpty()) {
                                Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, border = BorderStroke(1.dp, MovizColors.Border)) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("User's Movie Requests (${user.movieRequests.size})", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        user.movieRequests.forEach { req ->
                                            Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgSurface) {
                                                Row(modifier = Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text("${req.title}${req.year?.let { " ($it)" }.orEmpty()}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                            StatusBadge(text = req.type.uppercase(Locale.US), color = MovizColors.Sky)
                                                            StatusBadge(text = req.status.uppercase(Locale.US), color = statusColor(req.status))
                                                        }
                                                    }
                                                    Row {
                                                        if (req.status != "added") {
                                                            IconButton(onClick = { onUpdateUserRequest(user.uid, req, "added") }, modifier = Modifier.size(28.dp)) {
                                                                Icon(Icons.Default.Check, contentDescription = "Mark Added", tint = MovizColors.Emerald, modifier = Modifier.size(16.dp))
                                                            }
                                                        }
                                                        if (req.status != "rejected") {
                                                            IconButton(onClick = { onUpdateUserRequest(user.uid, req, "rejected") }, modifier = Modifier.size(28.dp)) {
                                                                Icon(Icons.Default.Close, contentDescription = "Reject", tint = MovizColors.Amber, modifier = Modifier.size(16.dp))
                                                            }
                                                        }
                                                        IconButton(onClick = { onDeleteUserRequest(user.uid, req) }, modifier = Modifier.size(28.dp)) {
                                                            Icon(Icons.Default.Delete, contentDescription = "Delete Request", tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // User App Reviews
                            if (userReviews.isNotEmpty()) {
                                Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, border = BorderStroke(1.dp, MovizColors.Border)) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("App Reviews (${userReviews.size})", color = MovizColors.Amber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        userReviews.forEach { rev ->
                                            Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgSurface) {
                                                Column(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                            Icon(Icons.Default.Star, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(14.dp))
                                                            Text("${rev.rating}/5", color = MovizColors.Amber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                        }
                                                        Text(rev.date.take(10), color = MovizColors.TextMuted, fontSize = 10.sp)
                                                    }
                                                    if (rev.comment.isNotBlank()) {
                                                        Text(rev.comment, color = MovizColors.TextPrimary, fontSize = 12.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Quick Action Tools Row
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        onClick = {
                                            val ok = openWhatsAppSmartReminder(context, user, state.appSettings.headerText)
                                            if (!ok) onShowMessage("User does not have a WhatsApp phone number")
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Text(" WhatsApp", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenStatusEmail(user) },
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Default.Email, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(15.dp))
                                        Text(" Status Email", fontSize = 11.sp)
                                    }
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { onOpenPasswordReset(user) },
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Default.Key, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(15.dp))
                                        Text(" Password", fontSize = 11.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { onToggleWhitelist(user) },
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = if (user.isWhitelisted) MovizColors.Emerald else MovizColors.TextSecondary, modifier = Modifier.size(15.dp))
                                        Text(if (user.isWhitelisted) " Unwhitelist" else " Whitelist", fontSize = 11.sp)
                                    }
                                }

                                if (isAdminOrOwner) {
                                    OutlinedButton(
                                        onClick = { onSyncGoogleContact(user) },
                                        enabled = !isSingleSyncing,
                                        modifier = Modifier.fillMaxWidth(),
                                        contentPadding = PaddingValues(vertical = 8.dp)
                                    ) {
                                        if (isSingleSyncing) {
                                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = MovizColors.Emerald)
                                            Text(" Syncing to Google Contacts...", fontSize = 11.sp)
                                        } else {
                                            Icon(Icons.Default.Sync, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(15.dp))
                                            Text(" Sync to Google Contacts", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }

                        1 -> {
                            validationError?.let { err ->
                                Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.Red.copy(alpha = 0.14f), border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.45f))) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.Warning, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                                        Text(err, color = MovizColors.Red, fontSize = 12.sp)
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = displayName,
                                onValueChange = { displayName = it },
                                label = { Text("Display Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = email,
                                onValueChange = { if (!isManagerRole) email = it },
                                enabled = !isManagerRole,
                                label = { Text(if (isManagerRole) "Email (Locked for Managers)" else "Email") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = { Text("WhatsApp Phone") },
                                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = city,
                                    onValueChange = { city = it },
                                    label = { Text("City") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = dob,
                                    onValueChange = { dob = it },
                                    label = { Text("DOB (YYYY-MM-DD)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Text("Gender", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("" to "Unspecified", "male" to "Male", "female" to "Female", "other" to "Other").forEach { (gVal, gLbl) ->
                                    FilterChip(
                                        selected = gender.equals(gVal, ignoreCase = true),
                                        onClick = { gender = gVal },
                                        label = { Text(gLbl, fontSize = 11.sp) }
                                    )
                                }
                            }

                            Text("Preferred Language", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("en" to "English", "ur" to "Urdu", "ur-roman" to "Roman Urdu", "" to "Default").forEach { (lVal, lLbl) ->
                                    FilterChip(
                                        selected = preferredLanguage == lVal,
                                        onClick = { preferredLanguage = lVal },
                                        label = { Text(lLbl, fontSize = 11.sp) }
                                    )
                                }
                            }

                            Text("Role", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                availableRoles.forEach { r ->
                                    FilterChip(selected = role == r, onClick = { role = r }, label = { Text(roleLabel(r), fontSize = 11.sp) })
                                }
                            }

                            Text("Status", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                statuses.forEach { s ->
                                    FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s.uppercase(Locale.US), fontSize = 11.sp) })
                                }
                            }

                            OutlinedTextField(
                                value = expiryYmd,
                                onValueChange = { expiryYmd = it },
                                label = { Text("Expiry Date (YYYY-MM-DD or Lifetime)") },
                                leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(1 to "+1M", 3 to "+3M", 6 to "+6M", 12 to "+1Y").forEach { (m, lbl) ->
                                    OutlinedButton(
                                        onClick = {
                                            val currentIso = if (expiryYmd.isBlank() || expiryYmd == "Lifetime") null else ChunkCodec.toPktEndOfDayIso(expiryYmd)
                                            expiryYmd = ChunkCodec.toDateInputYmd(ChunkCodec.extendExpiryIso(currentIso, m))
                                            status = "active"
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) { Text(lbl, fontSize = 11.sp, color = MovizColors.Emerald) }
                                }
                                OutlinedButton(
                                    onClick = { expiryYmd = "Lifetime"; status = "active" },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) { Text("Lifetime", fontSize = 11.sp, color = MovizColors.Amber) }
                                OutlinedButton(
                                    onClick = { expiryYmd = "" },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) { Text("Clear", fontSize = 11.sp, color = MovizColors.TextSecondary) }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("ConShare Permission", color = MovizColors.TextPrimary, fontSize = 13.sp)
                                Switch(checked = conshare, onCheckedChange = { conshare = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                            }

                            if (isAdminOrOwner) {
                                Column {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("User Manager Flag", color = MovizColors.TextPrimary, fontSize = 13.sp)
                                        Switch(checked = isUserManager, onCheckedChange = { isUserManager = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                                    }
                                    Text(
                                        text = "Toggling User Manager status cascades expire/restore to their managed users on Save.",
                                        color = MovizColors.TextMuted,
                                        fontSize = 10.sp
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    val trimEmail = email.trim().lowercase(Locale.US)
                                    val stdPhone = ChunkCodec.standardizePhone(phone)
                                    if (trimEmail.isNotBlank() && !trimEmail.endsWith("@moviznow.com")) {
                                        val dupEmail = state.users.find {
                                            it.uid != user.uid && it.email.trim().lowercase(Locale.US) == trimEmail
                                        }
                                        if (dupEmail != null) {
                                            validationError = "Duplicate Email: matches ${dupEmail.effectiveName} (${dupEmail.uid})"
                                            return@Button
                                        }
                                    }
                                    if (stdPhone.isNotBlank()) {
                                        val dupPhone = state.users.find {
                                            it.uid != user.uid && ChunkCodec.standardizePhone(it.phone) == stdPhone
                                        }
                                        if (dupPhone != null) {
                                            validationError = "Duplicate Phone: matches ${dupPhone.effectiveName} (${dupPhone.uid})"
                                            return@Button
                                        }
                                    }
                                    validationError = null

                                    val finalExpiry: Any = when {
                                        expiryYmd.isBlank() -> "__DELETE_FIELD__"
                                        expiryYmd.equals("Lifetime", ignoreCase = true) -> "Lifetime"
                                        else -> ChunkCodec.toPktEndOfDayIso(expiryYmd)
                                    }

                                    val updates = mutableMapOf<String, Any?>(
                                        "displayName" to displayName.trim(),
                                        "role" to role,
                                        "status" to status,
                                        "conshare" to conshare,
                                        "expiryDate" to finalExpiry
                                    )
                                    if (!isManagerRole) {
                                        updates["email"] = email.trim()
                                    }
                                    updates["phone"] = if (phone.isBlank()) "__DELETE_FIELD__" else stdPhone.ifBlank { phone.trim() }
                                    updates["city"] = if (city.isBlank()) "__DELETE_FIELD__" else city.trim()
                                    updates["gender"] = if (gender.isBlank()) "__DELETE_FIELD__" else gender.trim()
                                    updates["dob"] = if (dob.isBlank()) "__DELETE_FIELD__" else dob.trim()
                                    updates["preferredLanguage"] = if (preferredLanguage.isBlank()) "__DELETE_FIELD__" else preferredLanguage.trim()
                                    if (isAdminOrOwner) {
                                        updates["isUserManager"] = isUserManager
                                    }

                                    onSaveEditWithCascade(user, updates, true)
                                    onDismiss()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Save Changes", fontWeight = FontWeight.Bold)
                            }
                        }

                        2 -> {
                            // Usage Metrics Summary
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, modifier = Modifier.weight(1f)) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("Time Spent", color = MovizColors.TextMuted, fontSize = 10.sp)
                                        Text(ChunkCodec.formatDurationHuman(user.timeSpent), color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    }
                                }
                                Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, modifier = Modifier.weight(1f)) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("Sessions", color = MovizColors.TextMuted, fontSize = 10.sp)
                                        Text("${user.sessionsCount}", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    }
                                }
                            }

                            // Favorites
                            Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, border = BorderStroke(1.dp, MovizColors.Border)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.Favorite, contentDescription = null, tint = MovizColors.Pink, modifier = Modifier.size(15.dp))
                                        Text("Favorites (${user.favorites.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    if (user.favorites.isEmpty()) {
                                        Text("No favorite items.", color = MovizColors.TextMuted, fontSize = 11.sp)
                                    } else {
                                        user.favorites.take(15).forEach { fid ->
                                            Text("• ${contentLookup[fid]?.title ?: fid}", color = MovizColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }

                            // Watch Later
                            Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, border = BorderStroke(1.dp, MovizColors.Border)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.Bookmark, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(15.dp))
                                        Text("Watch Later (${user.watchLater.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    if (user.watchLater.isEmpty()) {
                                        Text("No watch later items.", color = MovizColors.TextMuted, fontSize = 11.sp)
                                    } else {
                                        user.watchLater.take(15).forEach { wid ->
                                            Text("• ${contentLookup[wid]?.title ?: wid}", color = MovizColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }

                            // Click History
                            Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, border = BorderStroke(1.dp, MovizColors.Border)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.Schedule, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(15.dp))
                                        Text("Recent Clicks (${user.clickHistory.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    if (user.clickHistory.isEmpty()) {
                                        Text("No click history recorded.", color = MovizColors.TextMuted, fontSize = 11.sp)
                                    } else {
                                        user.clickHistory.take(15).forEach { click ->
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(click.title.ifBlank { click.label.ifBlank { click.id } }, color = MovizColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                                Text("${click.clicks}x", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }

                            // Orders
                            Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, border = BorderStroke(1.dp, MovizColors.Border)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(15.dp))
                                        Text("Orders (${user.orders.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    if (user.orders.isEmpty()) {
                                        Text("No orders placed.", color = MovizColors.TextMuted, fontSize = 11.sp)
                                    } else {
                                        user.orders.sortedByDescending { it.createdAt }.forEach { ord ->
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Text("#${ord.id.takeLast(6)} • Rs ${ord.amount.toInt()} (${ord.type})", color = MovizColors.TextPrimary, fontSize = 11.sp)
                                                StatusBadge(text = ord.status.uppercase(Locale.US), color = statusColor(ord.status))
                                            }
                                        }
                                    }
                                }
                            }

                            // Reported Links
                            if (user.reportedLinks.isNotEmpty()) {
                                Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, border = BorderStroke(1.dp, MovizColors.Border)) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Reported Links (${user.reportedLinks.size})", color = MovizColors.Red, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        user.reportedLinks.forEach { rep ->
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("${rep.contentTitle} (${rep.linkName})", color = MovizColors.TextSecondary, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                StatusBadge(text = rep.status.uppercase(Locale.US), color = statusColor(rep.status))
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
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(label, color = MovizColors.TextMuted, fontSize = 11.sp, modifier = Modifier.width(100.dp))
        Text(value, color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
    }
}
