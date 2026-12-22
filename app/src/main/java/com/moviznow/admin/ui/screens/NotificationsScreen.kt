package com.moviznow.admin.ui.screens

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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.firebase.ChunkCodec.BulkSelectionCriteria
import com.moviznow.admin.data.model.AppNotification
import com.moviznow.admin.data.model.FcmStatus
import com.moviznow.admin.data.model.NotificationTemplate
import com.moviznow.admin.ui.components.LoadingButton
import com.moviznow.admin.ui.components.LoadingIconButton
import com.moviznow.admin.ui.components.SelectableAlertDialog
import com.moviznow.admin.ui.components.SelectableDialog
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.viewmodel.AdminUiState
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

private fun bulkPresetToneColor(criteria: BulkSelectionCriteria): Color = when (criteria) {
    BulkSelectionCriteria.ALL -> MovizColors.Emerald
    BulkSelectionCriteria.LEAST_ACTIVE_50 -> MovizColors.Sky
    BulkSelectionCriteria.ACTIVE -> MovizColors.Emerald
    BulkSelectionCriteria.EXPIRED -> MovizColors.Red
    BulkSelectionCriteria.PENDING -> MovizColors.Amber
    BulkSelectionCriteria.USER_ROLE -> MovizColors.Blue
    BulkSelectionCriteria.SELECTED_CONTENT -> MovizColors.Purple
}

@OptIn(ExperimentalLayoutApi::class)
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
    onRunExpiryCheck: (Boolean) -> Unit,
    onSaveTemplate: (String, String, String, String?, String?, () -> Unit) -> Unit,
    onUpdateTemplate: (String?, String, String, String, String?, String?, () -> Unit) -> Unit = { _, n, t, b, bl, bu, done ->
        onSaveTemplate(n, t, b, bl, bu, done)
    },
    onDeleteTemplate: (String) -> Unit,
    onSendNotificationRich: (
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
        sendEmail: Boolean,
        onComplete: (Boolean, String) -> Unit
    ) -> Unit = { t, b, a, u, p, cid, ct, bl, bu, fcm, em, cb ->
        onSendNotification(t, b, a, u, p, cid, ct, bl, bu, fcm, em)
        cb(true, "Notification dispatched")
    },
    onDeleteNotificationHistory: (String) -> Unit = {},
    onClearExpirySummary: () -> Unit = {},
    onRefreshUsers: () -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var targetType by remember { mutableStateOf("all") }
    var selectedUserIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showAllSelectedPills by remember { mutableStateOf(false) }
    var posterUrl by remember { mutableStateOf("") }
    var contentId by remember { mutableStateOf<String?>(null) }
    var contentType by remember { mutableStateOf<String?>(null) }
    var enableCustomAction by remember { mutableStateOf(false) }
    var buttonLabel by remember { mutableStateOf("") }
    var buttonUrl by remember { mutableStateOf("") }
    var sendFcm by remember { mutableStateOf(true) }
    var sendEmail by remember { mutableStateOf(true) }
    var forceExpiryCheck by remember { mutableStateOf(false) }
    var tplName by remember { mutableStateOf("") }
    var sendResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var viewingHistoryItem by remember { mutableStateOf<AppNotification?>(null) }

    var historySearch by remember { mutableStateOf("") }
    var historyAudienceFilter by remember { mutableStateOf("all_filter") }

    var showUserPicker by remember { mutableStateOf(false) }
    var showContentPicker by remember { mutableStateOf(false) }
    var editingTemplateDialog by remember { mutableStateOf<NotificationTemplate?>(null) }
    var creatingTemplateDialog by remember { mutableStateOf(false) }

    val nonDeletedUsers = remember(state.users) {
        state.users.filter { it.uid.isNotBlank() && it.status != "deleted" }
    }
    val userMap = remember(state.users) {
        state.users.associateBy { it.uid }
    }

    val presetGroups = remember(nonDeletedUsers) {
        BulkSelectionCriteria.entries.associateWith { criteria ->
            ChunkCodec.getUsersForBulkCriteria(nonDeletedUsers, criteria)
        }
    }

    val estimatedFcmCount = remember(nonDeletedUsers, targetType, selectedUserIds) {
        when (targetType) {
            "specific" -> nonDeletedUsers.count { selectedUserIds.contains(it.uid) && it.fcmStatus == FcmStatus.ACTIVE }
            "guests" -> nonDeletedUsers.count { it.email.isBlank() && it.fcmStatus == FcmStatus.ACTIVE }
            "registered" -> nonDeletedUsers.count { it.email.isNotBlank() && it.fcmStatus == FcmStatus.ACTIVE }
            else -> nonDeletedUsers.count { it.fcmStatus == FcmStatus.ACTIVE }
        }
    }

    val requireNewContentPref = !contentId.isNullOrBlank()
    val totalEligibleEmailCount = remember(nonDeletedUsers, targetType, selectedUserIds, requireNewContentPref) {
        when (targetType) {
            "guests" -> 0
            "specific" -> nonDeletedUsers
                .filter { selectedUserIds.contains(it.uid) && ChunkCodec.isEligibleEmailSubscriber(it, requireNewContentPref) }
                .distinctBy { it.email.trim().lowercase(Locale.US) }
                .size
            else -> ChunkCodec.selectLeastActiveEmailUsers(
                users = nonDeletedUsers,
                limit = 0,
                requireNewContentPref = requireNewContentPref
            ).size
        }
    }
    val estimatedEmailBatchCount = remember(totalEligibleEmailCount) {
        totalEligibleEmailCount.coerceAtMost(50)
    }

    val sentTodayCount = remember(state.notificationHistory) {
        val nowMs = System.currentTimeMillis()
        state.notificationHistory.count { ChunkCodec.isSameLocalDay(it.createdAt, nowMs) }
    }
    val filteredHistory = remember(state.notificationHistory, historySearch, historyAudienceFilter) {
        val q = historySearch.trim().lowercase(Locale.US)
        state.notificationHistory.filter { item ->
            val matchesQuery = q.isEmpty() ||
                item.title.lowercase(Locale.US).contains(q) ||
                item.body.lowercase(Locale.US).contains(q) ||
                item.targetUserNames.any { it.lowercase(Locale.US).contains(q) } ||
                item.createdBy.lowercase(Locale.US).contains(q)
            if (!matchesQuery) return@filter false

            val hasSpecificIds = item.targetAudience.equals("specific", ignoreCase = true) ||
                item.targetUserIds.isNotEmpty()
            when (historyAudienceFilter) {
                "all_filter" -> true
                "guests" -> item.targetAudience.equals("guests", ignoreCase = true)
                "registered" -> item.targetAudience.equals("registered", ignoreCase = true)
                "specific" -> hasSpecificIds
                "all" -> !hasSpecificIds && (item.targetAudience.isBlank() || item.targetAudience.equals("all", ignoreCase = true))
                else -> true
            }
        }
    }

    fun reuseHistoryItemInComposer(item: AppNotification) {
        title = item.title
        body = item.body
        posterUrl = com.moviznow.admin.data.util.PosterUrlUtils.resolvePosterUrl(item.posterUrl, item.contentId)
        contentId = item.contentId
        contentType = state.contentList.find { it.id == item.contentId }?.type
            ?: item.buttonUrl?.let { url ->
                when {
                    url.startsWith("/series/") -> "series"
                    url.startsWith("/movie/") -> "movie"
                    else -> item.type.takeIf { it == "movie" || it == "series" }
                }
            }
        val restoredAudience = item.targetAudience.trim().lowercase(Locale.US).ifBlank {
            if (item.targetUserIds.isNotEmpty()) "specific" else "all"
        }
        targetType = if (item.targetUserIds.isNotEmpty()) "specific" else restoredAudience
        selectedUserIds = if (item.targetUserIds.isNotEmpty()) item.targetUserIds.toSet() else emptySet()
        showAllSelectedPills = false
        buttonLabel = item.buttonLabel.orEmpty()
        buttonUrl = item.buttonUrl.orEmpty()
        enableCustomAction = !item.buttonLabel.isNullOrBlank() || !item.buttonUrl.isNullOrBlank()
        sendFcm = item.sendFcm
        sendEmail = item.sendEmail
        sendResult = null
        selectedTab = 0
    }

    Column(modifier = Modifier.fillMaxSize()) {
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
                            fontWeight = if (selectedTab == i) FontWeight.Bold else FontWeight.Medium,
                            color = if (selectedTab == i) MovizColors.Emerald else MovizColors.TextSecondary
                        )
                    }
                )
            }
        }

        // Compact Overview Stats Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MovizColors.BgPrimary)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NotificationStatCard(
                label = "Sent Today",
                value = sentTodayCount.toString(),
                accent = MovizColors.Emerald,
                modifier = Modifier.weight(1f)
            )
            NotificationStatCard(
                label = "History",
                value = state.notificationHistory.size.toString(),
                accent = MovizColors.Sky,
                modifier = Modifier.weight(1f)
            )
            NotificationStatCard(
                label = "Templates",
                value = state.notificationTemplates.size.toString(),
                accent = MovizColors.Purple,
                modifier = Modifier.weight(1f)
            )
            NotificationStatCard(
                label = "Users",
                value = nonDeletedUsers.size.toString(),
                accent = MovizColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        when (selectedTab) {
            0 -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MovizColors.BgSurface,
                    border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Membership Expiry Sweep", color = MovizColors.Amber, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text("Force Re-notify bypasses 24h cooldown", color = MovizColors.TextMuted, fontSize = 11.sp)
                            }
                            Switch(
                                checked = forceExpiryCheck,
                                onCheckedChange = { forceExpiryCheck = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Amber)
                            )
                        }
                        LoadingButton(
                            onClick = { onRunExpiryCheck(forceExpiryCheck) },
                            isLoading = state.isRunningExpiryCheck,
                            loadingText = "Running Expiry Check...",
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.BgElevated, contentColor = MovizColors.Amber),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(
                                if (forceExpiryCheck) " Force Run Expiry Check" else " Trigger Automated Expiry Check",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                // Quick Template Picker Strip inside Compose
                if (state.notificationTemplates.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Quick Templates", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            state.notificationTemplates.forEach { tpl ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MovizColors.BgSurface,
                                    border = BorderStroke(1.dp, MovizColors.Border),
                                    modifier = Modifier.clickable {
                                        title = tpl.title
                                        body = tpl.body
                                        buttonLabel = tpl.buttonLabel.orEmpty()
                                        buttonUrl = tpl.buttonUrl.orEmpty()
                                        enableCustomAction = !tpl.buttonLabel.isNullOrBlank() || !tpl.buttonUrl.isNullOrBlank()
                                        sendResult = null
                                    }
                                ) {
                                    Text(
                                        text = tpl.name,
                                        color = MovizColors.TextPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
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
                                "Linked: ${contentType?.uppercase() ?: "CONTENT"} · $contentId",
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

                Text("Target Audience", color = MovizColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "all" to "All Users",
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
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${selectedUserIds.size} target user(s) selected",
                                    color = if (selectedUserIds.isEmpty()) MovizColors.Amber else MovizColors.Emerald,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (selectedUserIds.isNotEmpty()) {
                                        TextButton(
                                            onClick = {
                                                selectedUserIds = emptySet()
                                                showAllSelectedPills = false
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text("Clear", fontSize = 11.sp, color = MovizColors.Red)
                                        }
                                    }
                                    IconButton(
                                        onClick = onRefreshUsers,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Refresh,
                                            contentDescription = "Sync Users",
                                            tint = MovizColors.Sky,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { showUserPicker = true },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Text(" Pick Users", fontSize = 11.sp)
                                    }
                                }
                            }

                            // Unified Web-Parity Additive Preset Pills
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BulkSelectionCriteria.entries.forEach { preset ->
                                    val groupUsers = presetGroups[preset].orEmpty()
                                    val isGroupActive = ChunkCodec.isBulkGroupFullySelected(selectedUserIds, groupUsers)
                                    val toneColor = bulkPresetToneColor(preset)
                                    FilterChip(
                                        selected = isGroupActive,
                                        enabled = groupUsers.isNotEmpty(),
                                        onClick = {
                                            selectedUserIds = ChunkCodec.toggleBulkSelectionGroup(selectedUserIds, groupUsers)
                                        },
                                        leadingIcon = if (isGroupActive) {
                                            {
                                                Icon(
                                                    Icons.Default.Check,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(13.dp),
                                                    tint = toneColor
                                                )
                                            }
                                        } else null,
                                        label = {
                                            Text(
                                                "${preset.label} (${groupUsers.size})",
                                                fontSize = 11.sp,
                                                fontWeight = if (isGroupActive) FontWeight.Bold else FontWeight.Medium,
                                                color = when {
                                                    groupUsers.isEmpty() -> MovizColors.TextMuted
                                                    isGroupActive -> toneColor
                                                    else -> MovizColors.TextPrimary
                                                }
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = MovizColors.BgElevated,
                                            selectedContainerColor = toneColor.copy(alpha = 0.16f)
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = groupUsers.isNotEmpty(),
                                            selected = isGroupActive,
                                            borderColor = MovizColors.BorderMuted,
                                            selectedBorderColor = toneColor.copy(alpha = 0.6f)
                                        )
                                    )
                                }
                            }

                            // Individual Removable User Pills (Web Parity)
                            if (selectedUserIds.isNotEmpty()) {
                                val orderedIds = selectedUserIds.toList()
                                val visibleIds = if (showAllSelectedPills) orderedIds else orderedIds.take(40)
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    visibleIds.forEach { uid ->
                                        val label = userMap[uid]?.effectiveName ?: uid
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MovizColors.BgElevated,
                                            border = BorderStroke(1.dp, MovizColors.BorderMuted)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .clickable { selectedUserIds = selectedUserIds - uid }
                                                    .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = label,
                                                    color = MovizColors.TextPrimary,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = "Remove $label",
                                                    tint = MovizColors.TextMuted,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (orderedIds.size > 40) {
                                        TextButton(
                                            onClick = { showAllSelectedPills = !showAllSelectedPills },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                if (showAllSelectedPills) "Show fewer" else "+${orderedIds.size - 40} more",
                                                fontSize = 11.sp,
                                                color = MovizColors.Sky,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    "Use preset chips above or Pick Users to target specific accounts.",
                                    color = MovizColors.TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MovizColors.BgElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val audienceDesc = when (targetType) {
                        "registered" -> "Registered Users"
                        "guests" -> "Guests Only"
                        "specific" -> "Specific (${selectedUserIds.size} user(s))"
                        else -> "All Users (Registered + Guests)"
                    }
                    val emailSummaryText = when {
                        !sendEmail -> "0 email(s)"
                        targetType == "guests" -> "0 email(s) (Guests excluded)"
                        totalEligibleEmailCount > 50 ->
                            "$estimatedEmailBatchCount email batch (of $totalEligibleEmailCount eligible)"
                        else -> "$estimatedEmailBatchCount email subscriber(s)"
                    }
                    Text(
                        text = "Reach: $audienceDesc · ~${if (sendFcm) estimatedFcmCount else 0} push user(s) · $emailSummaryText",
                        color = MovizColors.Emerald,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp)
                    )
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = posterUrl,
                        onValueChange = { posterUrl = it },
                        label = { Text("Poster / Image URL (Optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    if (posterUrl.isNotBlank()) {
                        AsyncImage(
                            model = posterUrl.trim(),
                            contentDescription = "Poster preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(42.dp)
                                .height(56.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )
                    }
                }

                // Live Notification Preview
                if (title.isNotBlank() || body.isNotBlank()) {
                    val normalizedPreviewUrl = ChunkCodec.normalizeNotificationActionUrl(buttonUrl)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MovizColors.BgSurface,
                        border = BorderStroke(1.dp, MovizColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            if (posterUrl.isNotBlank()) {
                                AsyncImage(
                                    model = posterUrl.trim(),
                                    contentDescription = "Preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(46.dp)
                                        .height(64.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MovizColors.Emerald.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Notifications, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(18.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("LIVE PREVIEW", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = title.ifBlank { "Notification Title" },
                                    color = MovizColors.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = body.ifBlank { "Notification message body..." },
                                    color = MovizColors.TextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (enableCustomAction && (buttonLabel.isNotBlank() || normalizedPreviewUrl.isNotBlank())) {
                                    Text(
                                        text = "${buttonLabel.ifBlank { "Open" }} -> ${normalizedPreviewUrl.ifBlank { "/" }}",
                                        color = MovizColors.Emerald,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                // Custom Action Button / Quick App Pages (Web Notifications.tsx parity)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MovizColors.BgSurface,
                    border = BorderStroke(1.dp, MovizColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Custom Action Button / Link", color = MovizColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Switch(
                                checked = enableCustomAction,
                                onCheckedChange = { enabled ->
                                    enableCustomAction = enabled
                                    if (!enabled) {
                                        buttonLabel = ""
                                        buttonUrl = ""
                                    }
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald)
                            )
                        }
                        if (enableCustomAction) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                APP_PAGE_PRESETS.forEach { (pageLabel, pagePath) ->
                                    FilterChip(
                                        selected = buttonUrl == pagePath,
                                        onClick = {
                                            buttonLabel = if (pagePath == "/") "Open Home" else "Open $pageLabel"
                                            buttonUrl = pagePath
                                        },
                                        label = { Text(pageLabel, fontSize = 11.sp) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = buttonLabel,
                                onValueChange = { buttonLabel = it },
                                label = { Text("Button Label (e.g. Watch Now)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = buttonUrl,
                                onValueChange = { buttonUrl = it },
                                label = { Text("Action URL / Path (e.g. /top-up)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Styled Delivery Channel Cards
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MovizColors.BgSurface,
                        border = BorderStroke(1.dp, if (sendFcm) MovizColors.Emerald.copy(alpha = 0.45f) else MovizColors.Border),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { sendFcm = !sendFcm }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.Notifications, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(14.dp))
                                    Text("Push (FCM)", color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Text("In-App & Push", color = MovizColors.TextMuted, fontSize = 10.sp)
                            }
                            Switch(checked = sendFcm, onCheckedChange = { sendFcm = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MovizColors.BgSurface,
                        border = BorderStroke(1.dp, if (sendEmail && targetType != "guests") MovizColors.Sky.copy(alpha = 0.45f) else MovizColors.Border),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { sendEmail = !sendEmail }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.Email, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(14.dp))
                                    Text("Send Email", color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Text(
                                    if (targetType == "guests" && sendEmail) "Guests skipped" else "Up to 50 Gmail",
                                    color = if (targetType == "guests" && sendEmail) MovizColors.Amber else MovizColors.TextMuted,
                                    fontSize = 10.sp
                                )
                            }
                            Switch(checked = sendEmail, onCheckedChange = { sendEmail = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Sky))
                        }
                    }
                }

                if (!sendFcm && !sendEmail) {
                    Text(
                        "Enable at least one delivery method (Push or Email) to send.",
                        color = MovizColors.Red,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                sendResult?.let { (ok, msg) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (ok) MovizColors.Emerald.copy(alpha = 0.14f) else MovizColors.Red.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, if (ok) MovizColors.Emerald.copy(alpha = 0.4f) else MovizColors.Red.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = msg,
                                color = if (ok) MovizColors.Emerald else MovizColors.Red,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { sendResult = null }, modifier = Modifier.size(22.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = MovizColors.TextMuted, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }

                val effectiveBtnLabel = if (enableCustomAction) buttonLabel.trim().ifBlank { null } else null
                val effectiveBtnUrl = if (enableCustomAction) {
                    ChunkCodec.normalizeNotificationActionUrl(buttonUrl).ifBlank { null }
                } else null

                LoadingButton(
                    onClick = {
                        sendResult = null
                        onSendNotificationRich(
                            title,
                            body,
                            targetType,
                            if (targetType == "specific") selectedUserIds.toList() else emptyList(),
                            posterUrl.ifBlank { null },
                            contentId,
                            contentType,
                            effectiveBtnLabel,
                            effectiveBtnUrl,
                            sendFcm,
                            sendEmail
                        ) { ok, msg ->
                            sendResult = ok to msg
                            if (ok) {
                                title = ""
                                body = ""
                                targetType = "all"
                                selectedUserIds = emptySet()
                                showAllSelectedPills = false
                                posterUrl = ""
                                contentId = null
                                contentType = null
                                enableCustomAction = false
                                buttonLabel = ""
                                buttonUrl = ""
                            }
                        }
                    },
                    isLoading = state.isSendingNotification,
                    loadingText = "Sending Notification...",
                    enabled = (sendFcm || sendEmail) &&
                        title.isNotBlank() &&
                        body.isNotBlank() &&
                        (targetType != "specific" || selectedUserIds.isNotEmpty()),
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(" Send Notification", fontWeight = FontWeight.Bold)
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 12.dp)
                ) {
                    OutlinedTextField(
                        value = tplName,
                        onValueChange = { tplName = it },
                        label = { Text("Save as Template Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            if (!state.isSavingTemplate && tplName.isNotBlank() && title.isNotBlank() && body.isNotBlank()) {
                                onSaveTemplate(tplName.trim(), title, body, effectiveBtnLabel, effectiveBtnUrl) {
                                    tplName = ""
                                }
                            }
                        },
                        enabled = !state.isSavingTemplate && tplName.isNotBlank() && title.isNotBlank() && body.isNotBlank()
                    ) {
                        if (state.isSavingTemplate) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = MovizColors.Emerald)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Saving...")
                        } else {
                            Text("Save")
                        }
                    }
                }
            }

            1 -> Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Showing ${filteredHistory.size} of ${state.notificationHistory.size}",
                            color = MovizColors.TextSecondary,
                            fontSize = 11.sp
                        )
                        StatusBadge(text = "Sent Today: $sentTodayCount", color = MovizColors.Emerald)
                    }
                    OutlinedTextField(
                        value = historySearch,
                        onValueChange = { historySearch = it },
                        placeholder = { Text("Search title, message, target user...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (historySearch.isNotEmpty()) {
                                IconButton(onClick = { historySearch = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "all_filter" to "All",
                            "all" to "All Devices",
                            "registered" to "Registered",
                            "guests" to "Guests",
                            "specific" to "Specific"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = historyAudienceFilter == key,
                                onClick = { historyAudienceFilter = key },
                                label = { Text(label, fontSize = 11.sp) }
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filteredHistory.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MovizColors.BgSurface,
                                border = BorderStroke(1.dp, MovizColors.Border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (state.notificationHistory.isEmpty()) {
                                        "No notifications dispatched yet."
                                    } else {
                                        "No notifications match the current filters."
                                    },
                                    color = MovizColors.TextMuted,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(24.dp)
                                )
                            }
                        }
                    } else {
                        items(filteredHistory, key = { it.id }) { notif ->
                            val deleting = "del_notif_${notif.id}" in state.busyActionKeys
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
                                    val resolvedNotifPoster = com.moviznow.admin.data.util.PosterUrlUtils.resolvePosterUrl(notif.posterUrl, notif.contentId)
                                    if (resolvedNotifPoster.isNotBlank()) {
                                        AsyncImage(
                                            model = resolvedNotifPoster,
                                            contentDescription = notif.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .width(44.dp)
                                                .height(62.dp)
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
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = { reuseHistoryItemInComposer(notif) },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.ContentCopy,
                                                        contentDescription = "Reuse in Composer",
                                                        tint = MovizColors.Emerald,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                                LoadingIconButton(
                                                    onClick = { onDeleteNotificationHistory(notif.id) },
                                                    isLoading = deleting,
                                                    spinnerSize = 14.dp,
                                                    spinnerColor = MovizColors.Red,
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                        val audienceLabel = if (notif.targetAudience.equals("specific", true) || notif.targetUserIds.isNotEmpty()) {
                                            if (notif.targetUserIds.isNotEmpty()) "Specific (${notif.targetUserIds.size})" else "Specific"
                                        } else {
                                            notif.targetAudience.uppercase(Locale.US).ifBlank { "ALL" }
                                        }
                                        val channelsLabel = listOfNotNull(
                                            if (notif.sendFcm && !notif.isFcmDisabled) "Push" else "In-App",
                                            if (notif.sendEmail) "Email" else null
                                        ).joinToString(" · ")
                                        Text(
                                            "$audienceLabel · $channelsLabel",
                                            color = MovizColors.Emerald,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(notif.body, color = MovizColors.TextSecondary, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            buildString {
                                                append(ChunkCodec.formatLocalDateTime(notif.createdAt))
                                                if (notif.createdBy.isNotBlank()) append(" · By ${notif.createdBy}")
                                            },
                                            color = MovizColors.TextMuted,
                                            fontSize = 11.sp
                                        )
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
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${state.notificationTemplates.size} saved template(s)",
                        color = MovizColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    Button(
                        onClick = { creatingTemplateDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" New Template", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.notificationTemplates.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MovizColors.BgSurface,
                                border = BorderStroke(1.dp, MovizColors.Border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "No templates saved yet. Tap New Template to create one.",
                                    color = MovizColors.TextMuted,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(24.dp)
                                )
                            }
                        }
                    } else {
                        items(state.notificationTemplates, key = { it.id }) { tpl ->
                            val deletingTpl = "del_tpl_${tpl.id}" in state.busyActionKeys
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MovizColors.BgSurface,
                                border = BorderStroke(1.dp, MovizColors.Border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        title = tpl.title
                                        body = tpl.body
                                        buttonLabel = tpl.buttonLabel.orEmpty()
                                        buttonUrl = tpl.buttonUrl.orEmpty()
                                        enableCustomAction = !tpl.buttonLabel.isNullOrBlank() || !tpl.buttonUrl.isNullOrBlank()
                                        sendResult = null
                                        selectedTab = 0
                                    }
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(tpl.name, color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text(tpl.title, color = MovizColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                        Text(tpl.body, color = MovizColors.TextSecondary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        if (!tpl.buttonLabel.isNullOrBlank() || !tpl.buttonUrl.isNullOrBlank()) {
                                            Text(
                                                "CTA: ${tpl.buttonLabel ?: "Open"} (${tpl.buttonUrl ?: "/"})",
                                                color = MovizColors.TextMuted,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { editingTemplateDialog = tpl },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit Template", tint = MovizColors.Sky, modifier = Modifier.size(17.dp))
                                    }
                                    LoadingIconButton(
                                        onClick = { onDeleteTemplate(tpl.id) },
                                        isLoading = deletingTpl,
                                        spinnerSize = 16.dp,
                                        spinnerColor = MovizColors.Red
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Template", tint = MovizColors.Red, modifier = Modifier.size(18.dp))
                                    }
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
                val genres = item.genreIds.mapNotNull { gid -> state.genres.find { it.id == gid }?.name }
                val langs = item.languageIds.mapNotNull { lid -> state.languages.find { it.id == lid }?.name }
                val pickedLang = when {
                    langs.size > 1 -> langs[1]
                    langs.size == 1 -> langs[0]
                    else -> ""
                }
                val typeLabel = if (item.type == "series") "Series" else "Movie"
                val sec = item.secondTitle?.trim().orEmpty()
                val secondTitleText = if (sec.isNotBlank() &&
                    !sec.equals(item.title.trim(), ignoreCase = true) &&
                    ChunkCodec.isRomanized(sec)
                ) " – $sec" else ""
                val langPrefix = if (pickedLang.isNotBlank()) "$pickedLang " else ""
                val yearSuffix = if (item.year > 0) " (${item.year})" else ""
                val typeEmoji = if (item.type == "series") "📺" else "🎬"
                title = "$typeEmoji New $langPrefix$typeLabel Added: ${item.title}$secondTitleText$yearSuffix"

                val qualName = state.qualities.find { it.id == item.qualityId }?.name.orEmpty()
                body = when {
                    genres.isNotEmpty() -> {
                        val qualSuffix = if (qualName.isNotBlank()) " • ✨ $qualName" else ""
                        "🎭 ${genres.joinToString(", ")} $typeLabel$qualSuffix 🍿"
                    }
                    qualName.isNotBlank() -> "✨ $qualName $typeLabel • 🍿 Watch now on MovizNow!"
                    item.description.isNotBlank() -> {
                        val desc = item.description.take(100)
                        "📝 $desc${if (item.description.length > 100) "..." else ""}"
                    }
                    else -> "🍿 Watch or download $typeLabel on MovizNow!"
                }
                posterUrl = com.moviznow.admin.data.util.PosterUrlUtils.resolvePosterUrl(item.posterUrl, item.id, item.updatedAt)
                contentId = item.id
                contentType = item.type
                enableCustomAction = true
                buttonLabel = "▶ Watch Now"
                buttonUrl = "/${if (item.type == "series") "series" else "movie"}/${item.id}"
                showContentPicker = false
            }
        )
    }

    if (creatingTemplateDialog || editingTemplateDialog != null) {
        TemplateEditorDialog(
            initial = editingTemplateDialog,
            isSaving = state.isSavingTemplate,
            onDismiss = {
                creatingTemplateDialog = false
                editingTemplateDialog = null
            },
            onSave = { id, name, t, b, bl, bu ->
                val cleanUrl = ChunkCodec.normalizeNotificationActionUrl(bu).ifBlank { null }
                onUpdateTemplate(id, name, t, b, bl?.ifBlank { null }, cleanUrl) {
                    creatingTemplateDialog = false
                    editingTemplateDialog = null
                }
            }
        )
    }

    viewingHistoryItem?.let { item ->
        SelectableAlertDialog(
            onDismissRequest = { viewingHistoryItem = null },
            containerColor = MovizColors.BgSurface,
            title = { Text(item.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusBadge(text = item.targetAudience.uppercase(), color = MovizColors.Sky)
                        StatusBadge(
                            text = if (item.sendFcm && !item.isFcmDisabled) "PUSH" else "IN-APP",
                            color = if (item.sendFcm && !item.isFcmDisabled) MovizColors.Purple else MovizColors.Amber
                        )
                        if (item.sendEmail) {
                            StatusBadge(text = "EMAIL", color = MovizColors.Emerald)
                        }
                        if (item.targetUserIds.isNotEmpty()) {
                            StatusBadge(text = "${item.targetUserIds.size} user(s)", color = MovizColors.Pink)
                        }
                    }
                    Text(item.body, color = MovizColors.TextSecondary, fontSize = 13.sp)
                    if (!item.buttonLabel.isNullOrBlank() || !item.buttonUrl.isNullOrBlank()) {
                        Text(
                            "Action: ${item.buttonLabel ?: "Open"} -> ${item.buttonUrl ?: "/"}",
                            color = MovizColors.Emerald,
                            fontSize = 11.sp
                        )
                    }
                    Text(
                        "Sent: ${ChunkCodec.formatLocalDateTime(item.createdAt)}${if (item.createdBy.isNotBlank()) " by ${item.createdBy}" else ""}",
                        color = MovizColors.TextMuted,
                        fontSize = 11.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        reuseHistoryItemInComposer(item)
                        viewingHistoryItem = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Reuse in Composer", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { viewingHistoryItem = null }) { Text("Close") }
            }
        )
    }

    if (state.lastExpiryCheckResult != null || state.lastExpiryCheckSummary != null) {
        val res = state.lastExpiryCheckResult
        SelectableAlertDialog(
            onDismissRequest = onClearExpirySummary,
            containerColor = MovizColors.BgSurface,
            title = { Text("Expiry Check Result", color = MovizColors.Amber, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (res != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            Surface(color = MovizColors.BgElevated, shape = RoundedCornerShape(8.dp), modifier = Modifier.weight(1f)) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text("Checked", color = MovizColors.TextMuted, fontSize = 10.sp)
                                    Text("${res.totalUsersChecked}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                }
                            }
                            Surface(color = MovizColors.BgElevated, shape = RoundedCornerShape(8.dp), modifier = Modifier.weight(1f)) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text("Expired", color = MovizColors.TextMuted, fontSize = 10.sp)
                                    Text("${res.expiredUsersFound}", color = MovizColors.Amber, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                }
                            }
                            Surface(color = MovizColors.BgElevated, shape = RoundedCornerShape(8.dp), modifier = Modifier.weight(1f)) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text("Notified", color = MovizColors.TextMuted, fontSize = 10.sp)
                                    Text("${res.notificationsSent}", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                }
                            }
                        }
                        Text(
                            "Breakdown: ${res.emailsSent} Email(s) · ${res.fcmSent} Push(es) · ${res.inAppCreated} In-App · ${res.skippedAlreadyNotified} Skipped (24h cooldown)",
                            color = MovizColors.TextSecondary,
                            fontSize = 12.sp
                        )
                        if (res.errors.isNotEmpty()) {
                            Surface(
                                color = MovizColors.Red.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.35f)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Errors (${res.errors.size}):\n" + res.errors.take(5).joinToString("\n"),
                                    color = MovizColors.Red,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    } else {
                        Text(state.lastExpiryCheckSummary.orEmpty(), color = MovizColors.TextPrimary, fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onClearExpirySummary,
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("OK", fontWeight = FontWeight.Bold) }
            }
        )
    }
}

@Composable
private fun NotificationStatCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MovizColors.BgSurface,
        border = BorderStroke(1.dp, MovizColors.Border)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, color = MovizColors.TextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, color = accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TemplateEditorDialog(
    initial: NotificationTemplate?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (id: String?, name: String, title: String, body: String, buttonLabel: String?, buttonUrl: String?) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var body by remember(initial) { mutableStateOf(initial?.body.orEmpty()) }
    var buttonLabel by remember(initial) { mutableStateOf(initial?.buttonLabel.orEmpty()) }
    var buttonUrl by remember(initial) { mutableStateOf(initial?.buttonUrl.orEmpty()) }

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            color = MovizColors.BgSurface
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    if (initial == null) "Create Template" else "Edit Template",
                    color = MovizColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Template Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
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
                OutlinedTextField(
                    value = buttonLabel,
                    onValueChange = { buttonLabel = it },
                    label = { Text("Button Label (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = buttonUrl,
                    onValueChange = { buttonUrl = it },
                    label = { Text("Action URL / Path (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    LoadingButton(
                        onClick = {
                            onSave(
                                initial?.id,
                                name.trim(),
                                title.trim(),
                                body.trim(),
                                buttonLabel.trim(),
                                buttonUrl.trim()
                            )
                        },
                        isLoading = isSaving,
                        loadingText = "Saving...",
                        enabled = name.isNotBlank() && title.isNotBlank() && body.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) {
                        Text("Save Template", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun TargetUsersPickerDialog(
    state: AdminUiState,
    initialSelected: Set<String>,
    onDismiss: () -> Unit,
    onApply: (Set<String>) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(initialSelected) }
    val filtered = remember(state.users, search) {
        val q = search.trim().lowercase(Locale.US)
        val nonDeleted = state.users.filter { it.uid.isNotBlank() && it.status != "deleted" }
        if (q.isEmpty()) nonDeleted else nonDeleted.filter {
            it.effectiveName.lowercase(Locale.US).contains(q) ||
                it.email.lowercase(Locale.US).contains(q) ||
                (it.phone?.lowercase(Locale.US)?.contains(q) == true)
        }
    }

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            color = MovizColors.BgSurface
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Select Specific Users (${selected.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search name, email, phone...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                    listOfNotNull(user.email.takeIf { ChunkCodec.isValidGmailAddress(it) }, user.phone).joinToString(" · "),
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
        val q = search.trim().lowercase(Locale.US)
        if (q.isEmpty()) state.contentList else state.contentList.filter { it.title.lowercase(Locale.US).contains(q) }
    }

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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
                                Text("${item.type.uppercase(Locale.US)} · ${item.year}", color = MovizColors.Emerald, fontSize = 11.sp)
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
