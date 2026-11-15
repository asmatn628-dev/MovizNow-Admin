package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.AppNotification
import com.moviznow.admin.data.model.NotificationTemplate
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val APP_PAGE_PRESETS = listOf(
    "Home" to "/",
    "Watch Later" to "/watch-later",
    "Favorites" to "/favorites",
    "Movie Requests" to "/requests",
    "Top Up" to "/top-up",
    "Cart" to "/cart",
    "Settings" to "/settings",
    "Install App" to "/app"
)

@Composable
fun NotificationsScreen(
    state: AdminUiState,
    onSendNotification: (
        title: String,
        body: String,
        targetAudience: String,
        targetUserIds: List<String>,
        posterUrl: String?,
        contentId: String?,
        contentType: String?,
        buttonLabel: String?,
        buttonUrl: String?,
        sendFcm: Boolean,
        sendEmail: Boolean
    ) -> Unit,
    onRunExpiryCheck: () -> Unit,
    onSaveTemplate: (String, String, String, String?, String?, String?) -> Unit,
    onDeleteTemplate: (String) -> Unit,
    onDeleteNotification: (String) -> Unit = {},
    onClearExpiryResult: () -> Unit = {},
    onRefreshUsers: () -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var targetType by remember { mutableStateOf("all") }
    var selectedUserIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var posterUrl by remember { mutableStateOf("") }
    var contentId by remember { mutableStateOf<String?>(null) }
    var contentType by remember { mutableStateOf<String?>(null) }
    var buttonLabel by remember { mutableStateOf("") }
    var buttonUrl by remember { mutableStateOf("") }
    var sendFcm by remember { mutableStateOf(true) }
    var sendEmail by remember { mutableStateOf(true) }
    var tplName by remember { mutableStateOf("") }

    var showUserPicker by remember { mutableStateOf(false) }
    var showContentPicker by remember { mutableStateOf(false) }

    // History filters & modals
    var historySearch by remember { mutableStateOf("") }
    var historyAudienceFilter by remember { mutableStateOf("all") }
    var viewingHistoryItem by remember { mutableStateOf<AppNotification?>(null) }
    var deletingHistoryItem by remember { mutableStateOf<AppNotification?>(null) }

    // Templates editor & delete confirm
    var editingTemplate by remember { mutableStateOf<NotificationTemplate?>(null) }
    var isCreatingTemplate by remember { mutableStateOf(false) }
    var deletingTemplate by remember { mutableStateOf<NotificationTemplate?>(null) }

    val todayKey = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val todaySentCount = remember(state.notificationHistory, todayKey) {
        state.notificationHistory.count { n ->
            val ms = ChunkCodec.parseIsoMillis(n.createdAt)
            if (ms != null) {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(ms)) == todayKey
            } else {
                n.createdAt.startsWith(todayKey)
            }
        }
    }

    val filteredHistory = remember(state.notificationHistory, historySearch, historyAudienceFilter) {
        val q = historySearch.trim().lowercase()
        state.notificationHistory.filter { n ->
            val matchAud = historyAudienceFilter == "all" || n.targetAudience == historyAudienceFilter
            val matchQ = q.isEmpty() ||
                n.title.lowercase().contains(q) ||
                n.body.lowercase().contains(q) ||
                n.targetUserNames.any { it.lowercase().contains(q) }
            matchAud && matchQ
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header stats bar: Today's Sent Count
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            shape = RoundedCornerShape(12.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Notifications Center", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("Dispatch push alerts, emails & expiry reminders", color = MovizColors.TextSecondary, fontSize = 11.sp)
                }
                StatusBadge(text = "Today Sent: $todaySentCount", color = MovizColors.Emerald)
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MovizColors.BgSurface,
            contentColor = MovizColors.Emerald,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = MovizColors.Emerald
                )
            }
        ) {
            listOf(
                "Compose",
                "History (${state.notificationHistory.size})",
                "Templates (${state.notificationTemplates.size})"
            ).forEachIndexed { i, t ->
                Tab(
                    selected = selectedTab == i,
                    onClick = { selectedTab = i },
                    text = {
                        Text(
                            t,
                            fontSize = 12.sp,
                            color = if (selectedTab == i) MovizColors.Emerald else MovizColors.TextSecondary
                        )
                    }
                )
            }
        }

        when (selectedTab) {
            0 -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onRunExpiryCheck,
                    enabled = !state.isCheckingExpiry,
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.BgSurface, contentColor = MovizColors.Amber),
                    border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (state.isCheckingExpiry) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MovizColors.Amber)
                        Text(" Checking Expired Users...", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    } else {
                        Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Trigger Automated Expiry Check Now", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }

                OutlinedButton(
                    onClick = { showContentPicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = MovizColors.Emerald)
                    Text(" Quick-Fill from Catalog Content", color = MovizColors.Emerald, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }

                if (!contentId.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MovizColors.BgSurface,
                        border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Linked: ${contentType?.uppercase() ?: "CONTENT"} • $contentId",
                                color = MovizColors.Emerald,
                                fontSize = 12.sp
                            )
                            IconButton(
                                onClick = { contentId = null; contentType = null },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Unlink", tint = MovizColors.TextMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                Text("Target Audience", color = MovizColors.TextSecondary, fontSize = 12.sp)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "all" to "All Devices",
                        "registered" to "Registered Users",
                        "guests" to "Guests",
                        "specific" to "Specific Users"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = targetType == key,
                            onClick = { targetType = key },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }

                if (targetType == "specific") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MovizColors.BgSurface,
                        border = BorderStroke(1.dp, MovizColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${selectedUserIds.size} target user(s) selected",
                                    color = if (selectedUserIds.isEmpty()) MovizColors.Amber else MovizColors.Emerald,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                                OutlinedButton(onClick = { showUserPicker = true }) {
                                    Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" Pick Users", fontSize = 12.sp)
                                }
                            }
                            if (selectedUserIds.isNotEmpty()) {
                                val names = state.users
                                    .filter { selectedUserIds.contains(it.uid) }
                                    .joinToString(", ") { it.effectiveName }
                                Text(names, color = MovizColors.TextSecondary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Notification Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Message Body") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = posterUrl, onValueChange = { posterUrl = it }, label = { Text("Poster / Image URL (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = buttonLabel, onValueChange = { buttonLabel = it }, label = { Text("Button Label (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = buttonUrl, onValueChange = { buttonUrl = it }, label = { Text("Action URL / App Page (e.g. /top-up)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Text("Quick App Page Links", color = MovizColors.TextSecondary, fontSize = 11.sp)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    APP_PAGE_PRESETS.forEach { (label, route) ->
                        FilterChip(
                            selected = buttonUrl == route,
                            onClick = {
                                buttonUrl = route
                                if (buttonLabel.isBlank()) buttonLabel = "Open $label"
                            },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Send Push (FCM)", color = MovizColors.TextPrimary, fontSize = 14.sp)
                    Switch(checked = sendFcm, onCheckedChange = { sendFcm = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Send Email", color = MovizColors.TextPrimary, fontSize = 14.sp)
                    Switch(checked = sendEmail, onCheckedChange = { sendEmail = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                }

                Button(
                    onClick = {
                        onSendNotification(
                            title,
                            body,
                            targetType,
                            if (targetType == "specific") selectedUserIds.toList() else emptyList(),
                            posterUrl.ifBlank { null },
                            contentId,
                            contentType,
                            buttonLabel.ifBlank { null },
                            buttonUrl.ifBlank { null },
                            sendFcm,
                            sendEmail
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(" Send Notification", fontWeight = FontWeight.Bold)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = tplName, onValueChange = { tplName = it }, label = { Text("Save as Template Name") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = {
                        if (tplName.isNotBlank() && title.isNotBlank() && body.isNotBlank()) {
                            onSaveTemplate(tplName.trim(), title, body, buttonLabel.ifBlank { null }, buttonUrl.ifBlank { null }, null)
                            tplName = ""
                        }
                    }) { Text("Save") }
                }
            }

            1 -> Column(modifier = Modifier.fillMaxSize()) {
                OutlinedTextField(
                    value = historySearch,
                    onValueChange = { historySearch = it },
                    placeholder = { Text("Search sent notifications or recipient...") },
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
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "all" to "All",
                        "registered" to "Registered",
                        "guests" to "Guests",
                        "specific" to "Specific"
                    ).forEach { (k, lbl) ->
                        FilterChip(
                            selected = historyAudienceFilter == k,
                            onClick = { historyAudienceFilter = k },
                            label = { Text(lbl, fontSize = 11.sp) }
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredHistory, key = { it.id }) { notif ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MovizColors.BgSurface,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewingHistoryItem = notif }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                if (!notif.posterUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = notif.posterUrl,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            notif.title,
                                            color = MovizColors.TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatusBadge(text = notif.targetAudience.uppercase(), color = MovizColors.Sky)
                                    }
                                    Text(notif.body, color = MovizColors.TextSecondary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    if (notif.targetAudience == "specific" && notif.targetUserNames.isNotEmpty()) {
                                        Text(
                                            "Recipients: ${notif.targetUserNames.joinToString(", ")}",
                                            color = MovizColors.Emerald,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(notif.createdAt.take(16).replace("T", " "), color = MovizColors.TextMuted, fontSize = 11.sp)
                                        Row {
                                            IconButton(onClick = { viewingHistoryItem = notif }, modifier = Modifier.size(28.dp)) {
                                                Icon(Icons.Default.Visibility, contentDescription = "View Details", tint = MovizColors.Sky, modifier = Modifier.size(16.dp))
                                            }
                                            IconButton(onClick = { deletingHistoryItem = notif }, modifier = Modifier.size(28.dp)) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete Notification", tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Saved Templates (${state.notificationTemplates.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Button(
                        onClick = { isCreatingTemplate = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text(" New Template", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.notificationTemplates, key = { it.id }) { tpl ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MovizColors.BgSurface,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(tpl.name, color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                    Row {
                                        IconButton(onClick = { editingTemplate = tpl }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit Template", tint = MovizColors.TextSecondary, modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(onClick = { deletingTemplate = tpl }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete Template", tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                                Text(tpl.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(tpl.body, color = MovizColors.TextSecondary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (!tpl.buttonUrl.isNullOrBlank()) {
                                    Text("Button: ${tpl.buttonLabel.orEmpty()} (${tpl.buttonUrl})", color = MovizColors.Sky, fontSize = 11.sp)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    OutlinedButton(
                                        onClick = {
                                            title = tpl.title
                                            body = tpl.body
                                            buttonLabel = tpl.buttonLabel.orEmpty()
                                            buttonUrl = tpl.buttonUrl.orEmpty()
                                            selectedTab = 0
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                    ) { Text("Use Template", fontSize = 11.sp, color = MovizColors.Emerald) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showUserPicker) {
        TargetUsersPickerDialog(
            state = state,
            initialSelected = selectedUserIds,
            onRefreshUsers = onRefreshUsers,
            onDismiss = { showUserPicker = false },
            onApply = {
                selectedUserIds = it
                showUserPicker = false
            }
        )
    }

    if (showContentPicker) {
        NotificationContentPickerDialog(
            state = state,
            onDismiss = { showContentPicker = false },
            onSelect = { item ->
                title = "New Release: ${item.title}"
                body = "${item.title} (${item.year}) is now available on ${state.appSettings.headerText}. Watch or download now!"
                posterUrl = item.posterUrl
                contentId = item.id
                contentType = item.type
                buttonLabel = "Watch Now"
                buttonUrl = "/${item.type}/${item.id}"
                showContentPicker = false
            }
        )
    }

    // View History Details Dialog
    viewingHistoryItem?.let { notif ->
        AlertDialog(
            onDismissRequest = { viewingHistoryItem = null },
            containerColor = MovizColors.BgSurface,
            title = { Text(notif.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusBadge(text = "Audience: ${notif.targetAudience.uppercase()}", color = MovizColors.Sky)
                    if (!notif.posterUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = notif.posterUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                    Text(notif.body, color = MovizColors.TextPrimary, fontSize = 13.sp)
                    if (!notif.buttonLabel.isNullOrBlank() || !notif.buttonUrl.isNullOrBlank()) {
                        Text("Button: ${notif.buttonLabel.orEmpty()} -> ${notif.buttonUrl.orEmpty()}", color = MovizColors.Emerald, fontSize = 12.sp)
                    }
                    if (notif.targetUserNames.isNotEmpty()) {
                        Text("Target Users: ${notif.targetUserNames.joinToString(", ")}", color = MovizColors.TextSecondary, fontSize = 12.sp)
                    } else if (notif.targetUserIds.isNotEmpty()) {
                        Text("Target User IDs (${notif.targetUserIds.size}): ${notif.targetUserIds.joinToString(", ")}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                    }
                    Text("Created: ${notif.createdAt.take(19).replace("T", " ")}", color = MovizColors.TextMuted, fontSize = 11.sp)
                }
            },
            confirmButton = { TextButton(onClick = { viewingHistoryItem = null }) { Text("Close") } }
        )
    }

    deletingHistoryItem?.let { notif ->
        AlertDialog(
            onDismissRequest = { deletingHistoryItem = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Delete Notification?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Remove '${notif.title}' from notification history?", color = MovizColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteNotification(notif.id)
                        deletingHistoryItem = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { deletingHistoryItem = null }) { Text("Cancel") } }
        )
    }

    if (isCreatingTemplate || editingTemplate != null) {
        val initial = editingTemplate
        var tName by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
        var tTitle by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
        var tBody by remember(initial) { mutableStateOf(initial?.body.orEmpty()) }
        var tBtnLbl by remember(initial) { mutableStateOf(initial?.buttonLabel.orEmpty()) }
        var tBtnUrl by remember(initial) { mutableStateOf(initial?.buttonUrl.orEmpty()) }

        AlertDialog(
            onDismissRequest = {
                isCreatingTemplate = false
                editingTemplate = null
            },
            containerColor = MovizColors.BgSurface,
            title = {
                Text(
                    if (initial == null) "New Template" else "Edit Template",
                    color = MovizColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = tName, onValueChange = { tName = it }, label = { Text("Template Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tTitle, onValueChange = { tTitle = it }, label = { Text("Notification Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tBody, onValueChange = { tBody = it }, label = { Text("Message Body") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tBtnLbl, onValueChange = { tBtnLbl = it }, label = { Text("Button Label (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tBtnUrl, onValueChange = { tBtnUrl = it }, label = { Text("Action URL (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (tName.isNotBlank() && tTitle.isNotBlank() && tBody.isNotBlank()) {
                            onSaveTemplate(
                                tName.trim(),
                                tTitle.trim(),
                                tBody.trim(),
                                tBtnLbl.trim().ifBlank { null },
                                tBtnUrl.trim().ifBlank { null },
                                initial?.id
                            )
                            isCreatingTemplate = false
                            editingTemplate = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Save Template", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = {
                    isCreatingTemplate = false
                    editingTemplate = null
                }) { Text("Cancel") }
            }
        )
    }

    deletingTemplate?.let { tpl ->
        AlertDialog(
            onDismissRequest = { deletingTemplate = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Delete Template?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Delete template '${tpl.name}'?", color = MovizColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTemplate(tpl.id)
                        deletingTemplate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { deletingTemplate = null }) { Text("Cancel") } }
        )
    }

    // Expiry Check Results Modal
    state.expiryCheckResult?.let { res ->
        AlertDialog(
            onDismissRequest = onClearExpiryResult,
            containerColor = MovizColors.BgSurface,
            title = { Text("Automated Expiry Check Complete", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExpiryStatCard("Scanned", "${res.totalUsersChecked}", MovizColors.Sky, Modifier.weight(1f))
                        ExpiryStatCard("Expired", "${res.expiredUsersFound}", MovizColors.Amber, Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExpiryStatCard("Emails Sent", "${res.emailsSent}", MovizColors.Emerald, Modifier.weight(1f))
                        ExpiryStatCard("In-App / FCM", "${res.inAppCreated}", MovizColors.Purple, Modifier.weight(1f))
                    }
                    if (res.skippedAlreadyNotified > 0) {
                        Text(
                            "Skipped ${res.skippedAlreadyNotified} user(s) already notified today.",
                            color = MovizColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    if (res.errors.isNotEmpty()) {
                        HorizontalDivider(color = MovizColors.Border)
                        Text("Errors (${res.errors.size}):", color = MovizColors.Red, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        res.errors.forEach { err ->
                            Text("• $err", color = MovizColors.Red, fontSize = 11.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onClearExpiryResult,
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Done", fontWeight = FontWeight.Bold) }
            }
        )
    }
}

@Composable
private fun ExpiryStatCard(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MovizColors.BgPrimary,
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, color = MovizColors.TextSecondary, fontSize = 10.sp)
            Text(value, color = color, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
private fun TargetUsersPickerDialog(
    state: AdminUiState,
    initialSelected: Set<String>,
    onRefreshUsers: () -> Unit,
    onDismiss: () -> Unit,
    onApply: (Set<String>) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(initialSelected) }
    val filtered = remember(state.users, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) state.users else state.users.filter {
            it.effectiveName.lowercase().contains(q) ||
                it.email.lowercase().contains(q) ||
                (it.phone?.lowercase()?.contains(q) == true)
        }
    }

    fun toggleGroup(groupUids: List<String>) {
        if (groupUids.isEmpty()) return
        val allIn = groupUids.all { selected.contains(it) }
        selected = if (allIn) selected - groupUids.toSet() else selected + groupUids.toSet()
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            color = MovizColors.BgSurface
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Select Specific Users (${selected.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    OutlinedButton(onClick = onRefreshUsers, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text(" Sync Users", fontSize = 11.sp)
                    }
                }
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search name, email, phone...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                // Bulk-select group pills matching Web Admin Notifications.tsx
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val pendingUids = state.users.filter { it.status == "pending" }.map { it.uid }
                    val expiredUids = state.users.filter { it.status == "expired" || (!it.expiryDate.isNullOrBlank() && ChunkCodec.isUserExpired(it.expiryDate)) }.map { it.uid }
                    val activeUids = state.users.filter { it.status == "active" }.map { it.uid }
                    val userRoleUids = state.users.filter { it.role == "user" }.map { it.uid }
                    val scUids = state.users.filter { it.role == "selected_content" }.map { it.uid }

                    listOf(
                        "Pending (${pendingUids.size})" to pendingUids,
                        "Expiry (${expiredUids.size})" to expiredUids,
                        "Active (${activeUids.size})" to activeUids,
                        "User (${userRoleUids.size})" to userRoleUids,
                        "Selected Content (${scUids.size})" to scUids
                    ).forEach { (label, uids) ->
                        val allSelected = uids.isNotEmpty() && uids.all { selected.contains(it) }
                        FilterChip(
                            selected = allSelected,
                            onClick = { toggleGroup(uids) },
                            label = { Text(label, fontSize = 10.sp) }
                        )
                    }
                    OutlinedButton(onClick = { selected = filtered.map { it.uid }.toSet() }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        Text("Select Filtered", fontSize = 10.sp)
                    }
                    OutlinedButton(onClick = { selected = emptySet() }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        Text("Clear", fontSize = 10.sp)
                    }
                }

                LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(filtered, key = { it.uid }) { user ->
                        val checked = selected.contains(user.uid)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selected = if (checked) selected - user.uid else selected + user.uid }
                                .padding(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { selected = if (it) selected + user.uid else selected - user.uid }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.effectiveName, color = MovizColors.TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOfNotNull(
                                        user.status.uppercase(),
                                        user.role,
                                        user.email.takeIf { it.isNotBlank() && !it.endsWith("@moviznow.com") },
                                        user.phone
                                    ).joinToString(" • "),
                                    color = MovizColors.TextMuted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onApply(selected) },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) { Text("Apply (${selected.size})", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun NotificationContentPickerDialog(
    state: AdminUiState,
    onDismiss: () -> Unit,
    onSelect: (com.moviznow.admin.data.model.ContentItem) -> Unit
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(state.contentList, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) state.contentList else state.contentList.filter { it.title.lowercase().contains(q) }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            color = MovizColors.BgSurface
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Pick Catalog Content", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search movies or series...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(filtered, key = { it.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.BgElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(item) }
                        ) {
                            Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(item.title, color = MovizColors.TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${item.type.uppercase()} • ${item.year}", color = MovizColors.Emerald, fontSize = 11.sp)
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
            }
        }
    }
}
