package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moviznow.admin.data.model.AppNotification
import com.moviznow.admin.ui.components.MovizCard
import com.moviznow.admin.ui.components.MovizConfirmDialog
import com.moviznow.admin.ui.components.MovizEmptyState
import com.moviznow.admin.ui.components.MovizFilterChip
import com.moviznow.admin.ui.components.MovizPosterThumb
import com.moviznow.admin.ui.components.MovizSearchBar
import com.moviznow.admin.ui.components.MovizSectionHeader
import com.moviznow.admin.ui.components.MovizTextField
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.formatShortDate
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.util.Locale

@Composable
fun NotificationsScreen(
    state: AdminUiState,
    onResolveAudienceUserIds: (String) -> List<String>,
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
    onDeleteNotificationHistory: (id: String) -> Unit,
    onRunExpiryCheck: (force: Boolean) -> Unit,
    onSaveTemplate: (name: String, title: String, body: String, buttonLabel: String?, buttonUrl: String?) -> Unit,
    onDeleteTemplate: (id: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var targetAudience by remember { mutableStateOf("all") }
    var selectedUserIds by remember { mutableStateOf(setOf<String>()) }
    var posterUrl by remember { mutableStateOf("") }
    var contentId by remember { mutableStateOf<String?>(null) }
    var contentType by remember { mutableStateOf<String?>(null) }
    var buttonLabel by remember { mutableStateOf("") }
    var buttonUrl by remember { mutableStateOf("") }
    var sendFcm by remember { mutableStateOf(true) }
    var sendEmail by remember { mutableStateOf(false) }

    var forceExpiry by remember { mutableStateOf(false) }
    var showContentPicker by remember { mutableStateOf(false) }
    var showUserPicker by remember { mutableStateOf(false) }
    var showSaveTplDialog by remember { mutableStateOf(false) }
    var deletingHistory by remember { mutableStateOf<AppNotification?>(null) }

    val segmentCount = remember(targetAudience, selectedUserIds, state.users) {
        when (targetAudience) {
            "all", "registered", "guests" -> null
            "specific" -> selectedUserIds.size
            else -> onResolveAudienceUserIds(targetAudience).size
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            MovizCard(borderColor = MovizColors.Amber.copy(alpha = 0.4f)) {
                MovizSectionHeader(
                    title = "Automated Expiry Alerts",
                    subtitle = "Scan active/expired users and send renewal reminders",
                    icon = Icons.Default.Timer,
                    accent = MovizColors.Amber
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = forceExpiry, onCheckedChange = { forceExpiry = it })
                    Text("Force re-notify even if recently notified", color = MovizColors.TextSecondary, fontSize = 12.sp)
                }
                Button(
                    onClick = { onRunExpiryCheck(forceExpiry) },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Amber, contentColor = Color.Black),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Run Expiry Check Now", fontWeight = FontWeight.Bold)
                }
                if (!state.expiryCheckSummary.isNullOrBlank()) {
                    Text(state.expiryCheckSummary, color = MovizColors.Emerald, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (state.notificationTemplates.isNotEmpty()) {
            item {
                MovizCard {
                    Text("Saved Templates", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.notificationTemplates, key = { it.id }) { tpl ->
                            Surface(
                                onClick = {
                                    title = tpl.title
                                    body = tpl.body
                                    buttonLabel = tpl.buttonLabel.orEmpty()
                                    buttonUrl = tpl.buttonUrl.orEmpty()
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MovizColors.BgElevated,
                                border = BorderStroke(1.dp, MovizColors.BorderMuted)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(tpl.name, color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    IconButton(onClick = { onDeleteTemplate(tpl.id) }, modifier = Modifier.size(18.dp)) {
                                        Icon(Icons.Default.Close, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            MovizCard(borderColor = MovizColors.Blue.copy(alpha = 0.35f)) {
                MovizSectionHeader(
                    title = "Compose Notification",
                    subtitle = segmentCount?.let { "Estimated targets: $it user(s)" } ?: "Broadcast to audience segment",
                    icon = Icons.Default.Notifications,
                    accent = MovizColors.Blue,
                    trailing = {
                        IconButton(onClick = { showSaveTplDialog = true }) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = "Save Template", tint = MovizColors.Sky)
                        }
                    }
                )

                Text("Target Audience", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "all" to "All",
                        "registered" to "Registered",
                        "guests" to "Guests",
                        "vip" to "VIP",
                        "active" to "Active",
                        "expired" to "Expired",
                        "expiring_soon" to "Expiring <=5d",
                        "android" to "Android",
                        "web" to "Web",
                        "specific" to "Specific (${selectedUserIds.size})"
                    ).forEach { (k, lbl) ->
                        item {
                            MovizFilterChip(targetAudience == k, lbl, {
                                targetAudience = k
                                if (k == "specific") showUserPicker = true
                            }, MovizColors.Blue)
                        }
                    }
                }

                if (targetAudience == "specific") {
                    OutlinedButton(onClick = { showUserPicker = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.People, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Pick Target Users (${selectedUserIds.size} selected)", color = MovizColors.Sky)
                    }
                }

                OutlinedButton(onClick = { showContentPicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Movie, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(if (contentId == null) "Attach Movie/Series (Auto-fill)" else "Attached ID: $contentId (Tap to Change)", color = MovizColors.Emerald, fontSize = 12.sp)
                }

                MovizTextField(title, { title = it }, "Notification Title")
                MovizTextField(body, { body = it }, "Message Body", singleLine = false)
                MovizTextField(posterUrl, { posterUrl = it }, "Poster / Banner Image URL (optional)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MovizTextField(buttonLabel, { buttonLabel = it }, "CTA Label", modifier = Modifier.weight(1f))
                    MovizTextField(buttonUrl, { buttonUrl = it }, "CTA URL", modifier = Modifier.weight(1f))
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Deliver via Push (FCM)", color = MovizColors.TextPrimary, fontSize = 12.sp)
                    Switch(checked = sendFcm, onCheckedChange = { sendFcm = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Deliver via Email (SMTP/Resend)", color = MovizColors.TextPrimary, fontSize = 12.sp)
                    Switch(checked = sendEmail, onCheckedChange = { sendEmail = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Amber))
                }

                Button(
                    onClick = {
                        onSendNotification(
                            title.trim(),
                            body.trim(),
                            targetAudience,
                            selectedUserIds.toList(),
                            posterUrl.trim().takeIf { it.isNotBlank() },
                            contentId,
                            contentType,
                            buttonLabel.trim().takeIf { it.isNotBlank() },
                            buttonUrl.trim().takeIf { it.isNotBlank() },
                            sendFcm,
                            sendEmail
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Dispatch Notification", fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            Text("Sent History (${state.notificationHistory.size})", color = MovizColors.TextSecondary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }

        if (state.notificationHistory.isEmpty()) {
            item {
                MovizEmptyState(icon = Icons.Default.Notifications, title = "No notifications sent yet")
            }
        } else {
            items(state.notificationHistory, key = { it.id }) { n ->
                MovizCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(n.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f, fill = false))
                                StatusBadge(n.targetAudience.uppercase(), MovizColors.Blue)
                            }
                            Text(n.body, color = MovizColors.TextSecondary, fontSize = 12.sp)
                            Text("${formatShortDate(n.createdAt)} • by ${n.createdBy.ifBlank { "Admin" }}", color = MovizColors.TextMuted, fontSize = 10.sp)
                        }
                        IconButton(onClick = { deletingHistory = n }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showContentPicker) {
        var q by remember { mutableStateOf("") }
        val list = remember(state.contentList, q) {
            val lq = q.trim().lowercase(Locale.US)
            state.contentList.filter { lq.isEmpty() || it.title.lowercase(Locale.US).contains(lq) }.take(25)
        }
        AlertDialog(
            onDismissRequest = { showContentPicker = false },
            containerColor = MovizColors.BgSurface,
            title = { Text("Attach Content", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MovizSearchBar(q, { q = it }, placeholder = "Search catalog...")
                    LazyColumn(modifier = Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(list, key = { it.id }) { item ->
                            Surface(
                                onClick = {
                                    contentId = item.id
                                    contentType = item.type
                                    if (title.isBlank()) title = "New Release: ${item.title}"
                                    if (body.isBlank()) body = "Now streaming on MovizNow (${item.year}). Tap to watch!"
                                    if (posterUrl.isBlank()) posterUrl = item.posterUrl
                                    showContentPicker = false
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = MovizColors.BgElevated
                            ) {
                                Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MovizPosterThumb(item.posterUrl, width = 30.dp, height = 42.dp, cornerRadius = 6.dp)
                                    Text("${item.title} (${item.year})", color = MovizColors.TextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { OutlinedButton(onClick = { showContentPicker = false }) { Text("Close") } }
        )
    }

    if (showUserPicker) {
        var uq by remember { mutableStateOf("") }
        val matched = remember(state.users, uq) {
            val lq = uq.trim().lowercase(Locale.US)
            state.users.filter {
                lq.isEmpty() || it.effectiveName.lowercase(Locale.US).contains(lq) || it.phone.orEmpty().contains(lq) || it.email.lowercase(Locale.US).contains(lq)
            }.take(40)
        }
        AlertDialog(
            onDismissRequest = { showUserPicker = false },
            containerColor = MovizColors.BgSurface,
            title = { Text("Select Users (${selectedUserIds.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MovizSearchBar(uq, { uq = it }, placeholder = "Search users...")
                    LazyColumn(modifier = Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(matched, key = { it.uid }) { u ->
                            val isSel = selectedUserIds.contains(u.uid)
                            Surface(
                                onClick = { selectedUserIds = if (isSel) selectedUserIds - u.uid else selectedUserIds + u.uid },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSel) MovizColors.Blue.copy(alpha = 0.18f) else MovizColors.BgElevated
                            ) {
                                Row(modifier = Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(u.effectiveName, color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        Text(u.phone ?: u.email, color = MovizColors.TextMuted, fontSize = 10.sp)
                                    }
                                    if (isSel) Icon(Icons.Default.Check, contentDescription = null, tint = MovizColors.Blue, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showUserPicker = false }, colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Blue, contentColor = Color.White)) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showSaveTplDialog) {
        var tplName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveTplDialog = false },
            containerColor = MovizColors.BgSurface,
            title = { Text("Save Notification Template", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { MovizTextField(tplName, { tplName = it }, "Template Name") },
            confirmButton = {
                Button(
                    onClick = {
                        if (tplName.isNotBlank() && title.isNotBlank() && body.isNotBlank()) {
                            onSaveTemplate(tplName.trim(), title.trim(), body.trim(), buttonLabel.ifBlank { null }, buttonUrl.ifBlank { null })
                            showSaveTplDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black)
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { OutlinedButton(onClick = { showSaveTplDialog = false }) { Text("Cancel") } }
        )
    }

    deletingHistory?.let { item ->
        MovizConfirmDialog(
            title = "Delete Notification Entry?",
            message = "Remove \"${item.title}\" from sent notification chunks?",
            confirmLabel = "Delete",
            onConfirm = { onDeleteNotificationHistory(item.id) },
            onDismiss = { deletingHistory = null }
        )
    }
}
