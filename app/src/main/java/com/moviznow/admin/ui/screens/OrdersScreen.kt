package com.moviznow.admin.ui.screens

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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.AppSettings
import com.moviznow.admin.data.model.OrderRecord
import com.moviznow.admin.ui.components.ExpiryDateSettingField
import com.moviznow.admin.ui.components.SelectableAlertDialog
import com.moviznow.admin.ui.components.SelectableDialog
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminUiState
import kotlin.math.roundToInt

private fun isOrderAutoApprovalSupported(order: OrderRecord, settings: AppSettings): Boolean {
    if (!order.allowAutoApproval) return false
    if (!order.paymentMethodId.isNullOrBlank()) {
        val bank = settings.bankAccounts.find { it.id == order.paymentMethodId }
        if (bank != null && !bank.allowAutoApproval) return false
    } else if (!order.senderBank.isNullOrBlank()) {
        val bank = settings.bankAccounts.find { it.name.equals(order.senderBank, ignoreCase = true) }
        if (bank != null && !bank.allowAutoApproval) return false
    }
    return true
}

@Composable
fun OrdersScreen(
    state: AdminUiState,
    onApproveOrder: (OrderRecord, String?, String?) -> Unit,
    onDeclineOrder: (OrderRecord) -> Unit,
    onEditOrder: (OrderRecord, Double, String?, String?, String?, String?, String?, Int, String) -> Unit,
    onDeleteOrder: (OrderRecord) -> Unit,
    onAiVerifyOrder: (OrderRecord) -> Unit,
    onRefreshGmailStatus: () -> Unit,
    onTestBankSearch: (String?) -> Unit
) {
    val context = LocalContext.current
    var statusFilter by remember { mutableStateOf("pending") }
    var roleFilter by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }

    var selectedOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var previewScreenshotUrl by remember { mutableStateOf<String?>(null) }
    var approvingOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var editingOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var deletingOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var showBankEmailPreview by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (state.gmailStatus == null) onRefreshGmailStatus()
    }

    val filtered = remember(state.orders, state.users, statusFilter, roleFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        state.orders.filter { o ->
            val isAi = o.verifiedBy?.contains("AI", ignoreCase = true) == true
            val matchStatus = when (statusFilter) {
                "all" -> true
                "ai_approved" -> isAi
                else -> o.status == statusFilter
            }
            val userRole = state.users.find { it.uid == o.userId }?.role?.ifBlank { o.userRole } ?: o.userRole
            val matchRole = roleFilter == "all" || userRole == roleFilter || o.userRole == roleFilter
            val matchQ = q.isEmpty() ||
                o.userName.lowercase().contains(q) ||
                o.userEmail.lowercase().contains(q) ||
                o.trxId.orEmpty().lowercase().contains(q) ||
                o.accountTitle.orEmpty().lowercase().contains(q) ||
                o.accountNumberLast4.orEmpty().lowercase().contains(q) ||
                o.id.lowercase().contains(q)
            matchStatus && matchRole && matchQ
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "orders_header") {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Gmail AI Verification Status Card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MovizColors.BgSurface,
                    border = BorderStroke(
                        1.dp,
                        if (state.gmailStatus?.isValid == true) MovizColors.Emerald.copy(alpha = 0.4f) else MovizColors.Border
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Email,
                                contentDescription = null,
                                tint = if (state.gmailStatus?.isValid == true) MovizColors.Emerald else MovizColors.Amber,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = when {
                                        state.isCheckingGmail -> "Checking Gmail AI connection..."
                                        state.gmailStatus?.isValid == true -> "Gmail AI Active (${state.gmailStatus.connectedEmail ?: "Connected"})"
                                        state.gmailStatus?.connected == true -> "Gmail Token Needs Refresh"
                                        else -> "Gmail Not Connected"
                                    },
                                    color = MovizColors.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                state.gmailStatus?.errorDetail?.let {
                                    Text(it, color = MovizColors.Amber, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(
                                onClick = {
                                    onTestBankSearch(null)
                                    showBankEmailPreview = true
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) { Text("Test Bank", fontSize = 11.sp) }
                            IconButton(onClick = onRefreshGmailStatus, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh Gmail", tint = MovizColors.TextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search ID, name, email, Trx ID, sender title, last 4...") },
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
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )

                // Status filter chips
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "pending" to "Pending",
                        "ai_approved" to "⚡ AI Approved",
                        "approved" to "Approved",
                        "declined" to "Declined",
                        "cancelled" to "Cancelled",
                        "all" to "All (${state.orders.size})"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = statusFilter == key,
                            onClick = { statusFilter = key },
                            label = { Text(label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (key == "ai_approved") MovizColors.Purple.copy(alpha = 0.22f) else MovizColors.Emerald.copy(alpha = 0.2f),
                                selectedLabelColor = if (key == "ai_approved") MovizColors.Purple else MovizColors.Emerald,
                                containerColor = MovizColors.BgSurface,
                                labelColor = MovizColors.TextSecondary
                            )
                        )
                    }
                }

                // Role filter chips
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "all" to "All Roles",
                        "user" to "User",
                        "trial" to "Trial",
                        "selected_content" to "Selected Content",
                        "basic" to "Basic",
                        "vip" to "VIP"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = roleFilter == key,
                            onClick = { roleFilter = key },
                            label = { Text(label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MovizColors.Sky.copy(alpha = 0.2f),
                                selectedLabelColor = MovizColors.Sky,
                                containerColor = MovizColors.BgSurface,
                                labelColor = MovizColors.TextSecondary
                            )
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No orders matching current filters", color = MovizColors.TextMuted, fontSize = 13.sp)
                }
            }
        } else {
            items(filtered, key = { "${it.userId}_${it.id}" }) { order ->
                val isAiApproved = order.verifiedBy?.contains("AI", ignoreCase = true) == true
                val autoAllowed = isOrderAutoApprovalSupported(order, state.appSettings)
                val linkedUser = state.users.find { it.uid == order.userId }
                val displayContact = linkedUser?.phone?.takeIf { it.isNotBlank() } ?: order.userEmail.ifBlank { order.userId }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MovizColors.BgSurface,
                    border = BorderStroke(
                        1.dp,
                        if (isAiApproved) MovizColors.Purple.copy(alpha = 0.4f) else MovizColors.Border
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { selectedOrder = order }
                ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = order.userName.ifBlank { order.userEmail.ifBlank { order.userId } },
                                        color = MovizColors.TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        text = "$displayContact • #${order.id.takeLast(6)} • ${order.userRole.uppercase()}",
                                        color = MovizColors.TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (isAiApproved) {
                                        StatusBadge(text = "AI", color = MovizColors.Purple)
                                    }
                                    StatusBadge(text = order.status.uppercase(), color = statusColor(order.status))
                                    IconButton(onClick = { editingOrder = order }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit Order", tint = MovizColors.TextSecondary, modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(onClick = { deletingOrder = order }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Order", tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = order.planName ?: if (order.type == "content") "Selected Content (${order.items.size})" else "${order.months} Month(s) Membership",
                                        color = MovizColors.TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                    if (order.createdAt.isNotBlank()) {
                                        Text(
                                            text = order.createdAt.take(16).replace("T", " "),
                                            color = MovizColors.TextMuted,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                                Text(
                                    text = "Rs ${order.amount.roundToInt()}",
                                    color = MovizColors.Emerald,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                            }

                            if (order.items.isNotEmpty()) {
                                val itemLabels = order.items.map { item ->
                                    val resolved = item.title.ifBlank {
                                        state.contentList.find { it.id == item.contentId }?.title ?: item.contentId
                                    }
                                    if (item.seasonNumber != null) "$resolved (S${item.seasonNumber})" else resolved
                                }
                                Text(
                                    text = "Items: ${itemLabels.joinToString(", ")}",
                                    color = MovizColors.Sky,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            val metaParts = listOfNotNull(
                                order.paymentMethodName?.takeIf { it.isNotBlank() },
                                order.senderBank?.takeIf { it.isNotBlank() }?.let { "Bank: $it" },
                                order.trxId?.takeIf { it.isNotBlank() }?.let { "Trx: $it" },
                                order.accountTitle?.takeIf { it.isNotBlank() }?.let { "Sender: $it" },
                                order.accountNumberLast4?.takeIf { it.isNotBlank() }?.let { "****$it" },
                                order.paymentDateTime?.takeIf { it.isNotBlank() },
                                order.verifiedBy?.takeIf { it.isNotBlank() }?.let { "By: $it" }
                            )
                            if (metaParts.isNotEmpty()) {
                                Text(
                                    text = metaParts.joinToString(" • "),
                                    color = MovizColors.TextSecondary,
                                    fontSize = 11.sp
                                )
                            }

                            if (!order.aiVerificationReason.isNullOrBlank()) {
                                Text(
                                    text = "AI Note: ${order.aiVerificationReason}",
                                    color = MovizColors.Cyan,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!order.paymentScreenshotUrl.isNullOrBlank()) {
                                    OutlinedButton(
                                        onClick = { previewScreenshotUrl = order.paymentScreenshotUrl },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Text(" Receipt", fontSize = 11.sp)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { selectedOrder = order },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Text(" Audit Details", fontSize = 11.sp)
                                }
                            }

                            if (order.status == "pending") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { approvingOrder = order },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MovizColors.Emerald,
                                            contentColor = Color(0xFF022C22)
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(" Approve", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    if (autoAllowed) {
                                        OutlinedButton(
                                            onClick = { onAiVerifyOrder(order) },
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(16.dp))
                                            Text(" AI", color = MovizColors.Amber, fontSize = 12.sp)
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onDeclineOrder(order) },
                                        border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f)),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                                        Text(" Decline", color = MovizColors.Red, fontSize = 12.sp)
                                    }
                                }
                        }
                    }
                }
            }
        }
    }

    // Order Details & AI Audit Trail Modal
    selectedOrder?.let { target ->
        val linkedUser = state.users.find { it.uid == target.userId }
        val userPhone = linkedUser?.phone.orEmpty()
        val userExpiry = linkedUser?.expiryDate.orEmpty()
        val autoAllowed = isOrderAutoApprovalSupported(target, state.appSettings)
        val hasAiAudit = !target.verifiedBy.isNullOrBlank() ||
            !target.aiVerificationReason.isNullOrBlank() ||
            !target.matchedEmailSubject.isNullOrBlank() ||
            !target.matchedEmailSnippet.isNullOrBlank() ||
            !target.aiConfidence.isNullOrBlank()

        SelectableDialog(
            onDismissRequest = { selectedOrder = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                shape = RoundedCornerShape(18.dp),
                color = MovizColors.BgSurface,
                border = BorderStroke(1.dp, MovizColors.Border)
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Order #${target.id}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("Review payment proofs & AI audit trail", color = MovizColors.TextSecondary, fontSize = 11.sp)
                        }
                        IconButton(onClick = { selectedOrder = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = MovizColors.TextSecondary)
                        }
                    }

                    // Status / Amount / Type / Date Summary
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MovizColors.BgElevated,
                        border = BorderStroke(1.dp, MovizColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("STATUS", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(2.dp))
                                    StatusBadge(text = target.status.uppercase(), color = statusColor(target.status))
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("AMOUNT", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text("Rs ${target.amount.roundToInt()}", color = MovizColors.Emerald, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("TYPE", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text(target.type.uppercase(), color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("CREATED", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        target.createdAt.take(16).replace("T", " ").ifBlank { "N/A" },
                                        color = MovizColors.TextSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }

                    // AI Verification Audit Trail
                    if (hasAiAudit) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MovizColors.Purple.copy(alpha = 0.1f),
                            border = BorderStroke(1.dp, MovizColors.Purple.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MovizColors.Purple, modifier = Modifier.size(16.dp))
                                        Text("AI Verification Audit", color = MovizColors.Purple, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        target.verifiedBy?.takeIf { it.isNotBlank() }?.let {
                                            StatusBadge(text = it, color = MovizColors.Purple)
                                        }
                                        target.aiConfidence?.takeIf { it.isNotBlank() }?.let {
                                            StatusBadge(text = it, color = MovizColors.Cyan)
                                        }
                                    }
                                }
                                target.aiVerificationReason?.takeIf { it.isNotBlank() }?.let {
                                    Text("Verdict: $it", color = MovizColors.TextPrimary, fontSize = 12.sp)
                                }
                                if (!target.matchedEmailSubject.isNullOrBlank() || !target.matchedEmailSnippet.isNullOrBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MovizColors.BgPrimary.copy(alpha = 0.6f),
                                        border = BorderStroke(1.dp, MovizColors.Purple.copy(alpha = 0.25f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text("Matched Bank Email", color = MovizColors.Purple, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                            target.matchedEmailSubject?.takeIf { it.isNotBlank() }?.let {
                                                Text("Subject: $it", color = MovizColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                                            }
                                            target.matchedEmailDate?.takeIf { it.isNotBlank() }?.let {
                                                Text("Date: $it", color = MovizColors.TextSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                                            }
                                            target.matchedEmailSnippet?.takeIf { it.isNotBlank() }?.let {
                                                HorizontalDivider(color = MovizColors.Border)
                                                Text("\"$it\"", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // User Submitted Payment Proof
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MovizColors.BgElevated,
                        border = BorderStroke(1.dp, MovizColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("USER PAYMENT PROOF", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                (target.senderBank ?: target.paymentMethodName)?.takeIf { it.isNotBlank() }?.let {
                                    StatusBadge(text = it, color = MovizColors.Emerald)
                                }
                            }
                            Text("Transaction ID / TID: ${target.trxId?.ifBlank { null } ?: "N/A"}", color = MovizColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text("Sender Account Title: ${target.accountTitle?.ifBlank { null } ?: "N/A"}", color = MovizColors.TextPrimary, fontSize = 12.sp)
                            Text(
                                "Account Last 4: ${target.accountNumberLast4?.takeIf { it.isNotBlank() }?.let { "•••• $it" } ?: "N/A"}",
                                color = MovizColors.TextPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp
                            )
                            Text("Payment Time: ${target.paymentDateTime?.ifBlank { null } ?: "N/A"}", color = MovizColors.TextSecondary, fontSize = 12.sp)

                            if (!target.paymentScreenshotUrl.isNullOrBlank()) {
                                HorizontalDivider(color = MovizColors.Border)
                                Text("Payment Receipt Screenshot (Tap to zoom)", color = MovizColors.TextMuted, fontSize = 10.sp)
                                AsyncImage(
                                    model = target.paymentScreenshotUrl,
                                    contentDescription = "Payment Receipt",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.Black.copy(alpha = 0.4f))
                                        .clickable { previewScreenshotUrl = target.paymentScreenshotUrl }
                                )
                            }
                        }
                    }

                    // User Information + WhatsApp Deep Link
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MovizColors.BgElevated,
                        border = BorderStroke(1.dp, MovizColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("USER INFORMATION", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("Name: ${target.userName.ifBlank { linkedUser?.effectiveName ?: "User" }}", color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            Text("Email: ${target.userEmail.ifBlank { linkedUser?.email ?: "N/A" }}", color = MovizColors.TextSecondary, fontSize = 12.sp)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Phone: ${userPhone.ifBlank { "N/A" }}", color = MovizColors.TextSecondary, fontSize = 12.sp)
                                if (userPhone.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = {
                                            val digits = ChunkCodec.standardizePhone(userPhone).replace(Regex("[^0-9]"), "")
                                            val msg = ChunkCodec.buildOrderWhatsAppMessage(target, state.appSettings)
                                            val waUrl = "https://wa.me/$digits?text=${ChunkCodec.urlEncode(msg)}"
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)))
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.5f))
                                    ) {
                                        Icon(Icons.Default.Chat, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("WhatsApp", color = MovizColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Text(
                                "Role: ${(linkedUser?.role ?: target.userRole).uppercase()}",
                                color = MovizColors.Emerald,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            val expired = userExpiry.isNotBlank() && userExpiry != "Lifetime" && ChunkCodec.isUserExpired(userExpiry)
                            Text(
                                text = "Expiry: ${if (userExpiry == "Lifetime") "Lifetime" else userExpiry.take(10).ifBlank { "N/A" }}",
                                color = when {
                                    userExpiry == "Lifetime" -> MovizColors.Emerald
                                    expired -> MovizColors.Red
                                    else -> MovizColors.TextSecondary
                                },
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }
                    }

                    // Order Items Card
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MovizColors.BgElevated,
                        border = BorderStroke(1.dp, MovizColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("ORDER ITEMS", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            if (target.type == "membership") {
                                Text(
                                    "Membership Plan: ${target.months} Month(s) (${target.planName ?: "VIP Plan"})",
                                    color = MovizColors.TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                            } else if (target.items.isEmpty()) {
                                Text("No individual items attached.", color = MovizColors.TextMuted, fontSize = 12.sp)
                            } else {
                                target.items.forEach { item ->
                                    val resolvedTitle = item.title.ifBlank {
                                        state.contentList.find { it.id == item.contentId }?.title ?: item.contentId
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(resolvedTitle, color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                            Text(
                                                buildString {
                                                    append(item.type.uppercase())
                                                    item.seasonNumber?.let { append(" • Season $it") }
                                                },
                                                color = MovizColors.TextMuted,
                                                fontSize = 10.sp
                                            )
                                        }
                                        Text("Rs ${item.price.roundToInt()}", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }

                    // Modal Footer Actions
                    HorizontalDivider(color = MovizColors.Border)
                    if (target.status == "pending") {
                        if (!autoAllowed) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MovizColors.BgElevated,
                                border = BorderStroke(1.dp, MovizColors.Border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Schedule, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(15.dp))
                                    Text("Manual Review Method (AI Auto-Approval Disabled)", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (autoAllowed) {
                                OutlinedButton(
                                    onClick = { onAiVerifyOrder(target) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MovizColors.Purple, modifier = Modifier.size(15.dp))
                                    Text(" AI Verify", color = MovizColors.Purple, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    onDeclineOrder(target)
                                    selectedOrder = null
                                },
                                border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Decline", color = MovizColors.Red, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    approvingOrder = target
                                    selectedOrder = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Approve", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            OutlinedButton(onClick = {
                                editingOrder = target
                                selectedOrder = null
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                Text(" Edit Order", fontSize = 12.sp)
                            }
                            Button(
                                onClick = {
                                    deletingOrder = target
                                    selectedOrder = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(15.dp))
                                Text(" Delete Permanently", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    approvingOrder?.let { target ->
        val user = state.users.find { it.uid == target.userId }
        var phoneOverride by remember(target.id) { mutableStateOf(user?.phone.orEmpty()) }
        var approvalStatus by remember(target.id) { mutableStateOf("active") }
        var expiryOverride by remember(target.id) {
            mutableStateOf(
                ChunkCodec.getExpiryDateInputValue(
                    if (target.type == "membership") ChunkCodec.extendExpiryIso(user?.expiryDate, target.months)
                    else user?.expiryDate
                )
            )
        }
        SelectableAlertDialog(
            onDismissRequest = { approvingOrder = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Confirm Order Approval", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${target.userName} • Rs ${target.amount.roundToInt()} • ${target.months}M",
                        color = MovizColors.Emerald,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = phoneOverride,
                        onValueChange = { phoneOverride = it },
                        label = { Text("WhatsApp Phone (auto-whitelist)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (target.type == "membership") {
                        ExpiryDateSettingField(
                            expiryInput = expiryOverride,
                            onExpiryChange = { expiryOverride = it },
                            status = approvalStatus,
                            onStatusChange = { approvalStatus = it },
                            role = user?.role ?: "vip"
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val normalizedExpiry = ChunkCodec.normalizeExpiryForSave(expiryOverride)
                        onApproveOrder(target, phoneOverride.ifBlank { null }, normalizedExpiry)
                        approvingOrder = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Approve & Activate", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { approvingOrder = null }) { Text("Cancel") } }
        )
    }

    editingOrder?.let { target ->
        var amount by remember(target.id) { mutableStateOf(target.amount.roundToInt().toString()) }
        var trxId by remember(target.id) { mutableStateOf(target.trxId.orEmpty()) }
        var senderBank by remember(target.id) { mutableStateOf(target.senderBank.orEmpty()) }
        var accountTitle by remember(target.id) { mutableStateOf(target.accountTitle.orEmpty()) }
        var accLast4 by remember(target.id) { mutableStateOf(target.accountNumberLast4.orEmpty()) }
        var payDt by remember(target.id) { mutableStateOf(target.paymentDateTime.orEmpty()) }
        var months by remember(target.id) { mutableStateOf(target.months.toString()) }
        var st by remember(target.id) { mutableStateOf(target.status) }

        SelectableAlertDialog(
            onDismissRequest = { editingOrder = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Edit Order #${target.id.takeLast(6)}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount (Rs)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = months, onValueChange = { months = it }, label = { Text("Months") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = trxId, onValueChange = { trxId = it }, label = { Text("Trx ID") }, singleLine = true)
                    OutlinedTextField(value = senderBank, onValueChange = { senderBank = it }, label = { Text("Sender Bank") }, singleLine = true)
                    OutlinedTextField(value = accountTitle, onValueChange = { accountTitle = it }, label = { Text("Sender Title") }, singleLine = true)
                    OutlinedTextField(value = accLast4, onValueChange = { accLast4 = it }, label = { Text("Last 4 Digits") }, singleLine = true)
                    OutlinedTextField(value = payDt, onValueChange = { payDt = it }, label = { Text("Payment Date/Time") }, singleLine = true)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("pending", "approved", "declined", "cancelled").forEach { s ->
                            FilterChip(selected = st == s, onClick = { st = s }, label = { Text(s.uppercase(), fontSize = 10.sp) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onEditOrder(
                            target,
                            amount.toDoubleOrNull() ?: target.amount,
                            trxId.ifBlank { null },
                            senderBank.ifBlank { null },
                            accountTitle.ifBlank { null },
                            accLast4.ifBlank { null },
                            payDt.ifBlank { null },
                            months.toIntOrNull() ?: target.months,
                            st
                        )
                        editingOrder = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editingOrder = null }) { Text("Cancel") } }
        )
    }

    deletingOrder?.let { target ->
        SelectableAlertDialog(
            onDismissRequest = { deletingOrder = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Delete Order?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Remove order #${target.id.takeLast(6)} (${target.userName})?", color = MovizColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteOrder(target)
                        deletingOrder = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingOrder = null }) { Text("Cancel") } }
        )
    }

    if (showBankEmailPreview) {
        SelectableAlertDialog(
            onDismissRequest = { showBankEmailPreview = false },
            containerColor = MovizColors.BgSurface,
            title = { Text("Recent Bank Emails (${state.bankEmailsPreview.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.isTestingBankSearch) {
                        Text("Searching Gmail inbox...", color = MovizColors.Emerald, fontSize = 12.sp)
                    } else if (state.bankEmailsPreview.isEmpty()) {
                        Text("No matching bank transaction emails found.", color = MovizColors.TextSecondary, fontSize = 12.sp)
                    } else {
                        state.bankEmailsPreview.forEach { email ->
                            Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(email.subject, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text(email.from, color = MovizColors.Emerald, fontSize = 10.sp)
                                    Text(email.snippet, color = MovizColors.TextSecondary, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBankEmailPreview = false }) { Text("Close") }
            }
        )
    }

    previewScreenshotUrl?.let { url ->
        SelectableDialog(onDismissRequest = { previewScreenshotUrl = null }) {
            Surface(shape = RoundedCornerShape(16.dp), color = MovizColors.BgSurface) {
                Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.End) {
                    IconButton(onClick = { previewScreenshotUrl = null }) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = MovizColors.TextPrimary)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp)
                    ) {
                        AsyncImage(
                            model = url,
                            contentDescription = "Payment Receipt",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                }
            }
        }
    }
}
