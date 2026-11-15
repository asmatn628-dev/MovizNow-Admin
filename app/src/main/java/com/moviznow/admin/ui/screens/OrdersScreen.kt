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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.roleColor
import com.moviznow.admin.ui.theme.roleLabel
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun OrdersScreen(
    state: AdminUiState,
    onApproveOrder: (OrderRecord, String?, String?) -> Unit,
    onDeclineOrder: (OrderRecord) -> Unit,
    onEditOrder: (OrderRecord, Double, String?, String?, String?, String?, String?, Int, String) -> Unit,
    onDeleteOrder: (OrderRecord) -> Unit,
    onAiVerifyOrder: (OrderRecord) -> Unit,
    onRefreshGmailStatus: () -> Unit,
    onTestBankSearch: (String?) -> Unit,
    onSyncPending: () -> Unit,
    onDismissAiBanner: () -> Unit = {}
) {
    val context = LocalContext.current

    var roleFilter by remember { mutableStateOf("all") }
    var statusFilter by remember { mutableStateOf("all") }
    var includeArchive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    var selectedOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var previewScreenshotUrl by remember { mutableStateOf<String?>(null) }
    var approvingOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var decliningOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var editingOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var deletingOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var showBankEmailPreview by remember { mutableStateOf(false) }
    var isSyncConfirmOpen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (state.gmailStatus == null) onRefreshGmailStatus()
    }

    // Keep selectedOrder synchronized if orders list refreshes
    val activeSelectedOrder = remember(selectedOrder, state.orders) {
        selectedOrder?.let { cur ->
            state.orders.find { it.id == cur.id && it.userId == cur.userId } ?: cur
        }
    }

    val userById = remember(state.users) { state.users.associateBy { it.uid } }

    val filtered = remember(state.orders, userById, roleFilter, statusFilter, includeArchive, searchQuery) {
        val nowMs = System.currentTimeMillis()
        val sevenDaysMs = 7L * 24L * 60L * 60L * 1000L
        val twentyFourHoursMs = 24L * 60L * 60L * 1000L
        val q = searchQuery.trim().lowercase()

        state.orders.filter { o ->
            if (!includeArchive) {
                val createdMs = parseOrderTimestampMs(o.createdAt)
                if (createdMs != null) {
                    if (o.status == "pending" && (nowMs - createdMs) > sevenDaysMs) return@filter false
                    if (o.status == "cancelled" && (nowMs - createdMs) > twentyFourHoursMs) return@filter false
                }
            }

            if (roleFilter != "all" && o.userRole != roleFilter) return@filter false

            val matchStatus = when (statusFilter) {
                "all" -> true
                "pending" -> o.status == "pending"
                "approved" -> o.status == "approved"
                "declined" -> o.status == "declined"
                "ai_approved" -> o.verifiedBy?.contains("AI", ignoreCase = true) == true
                else -> true
            }
            if (!matchStatus) return@filter false

            if (q.isNotEmpty()) {
                val uPhone = userById[o.userId]?.phone.orEmpty()
                val matchQ = o.userName.lowercase().contains(q) ||
                    o.userEmail.lowercase().contains(q) ||
                    o.id.lowercase().contains(q) ||
                    o.trxId.orEmpty().lowercase().contains(q) ||
                    o.accountTitle.orEmpty().lowercase().contains(q) ||
                    o.accountNumberLast4.orEmpty().lowercase().contains(q) ||
                    o.senderBank.orEmpty().lowercase().contains(q) ||
                    uPhone.lowercase().contains(q)
                if (!matchQ) return@filter false
            }
            true
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (state.pendingChangesCount > 0) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = MovizColors.Amber.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${state.pendingChangesCount} unsynced user change(s)",
                        color = MovizColors.Amber,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Button(
                        onClick = { isSyncConfirmOpen = true },
                        enabled = !state.isSyncingUsers,
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Amber, contentColor = Color.Black),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text(if (state.isSyncingUsers) " Syncing..." else " Sync Pending", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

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
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                state.gmailStatus?.isValid == true -> "Gmail AI Connected (${state.gmailStatus.connectedEmail ?: "Active"})"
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

        if (state.aiVerifyingOrderId != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 3.dp),
                shape = RoundedCornerShape(10.dp),
                color = MovizColors.Purple.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, MovizColors.Purple.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = MovizColors.Purple)
                    Text(
                        text = "AI verifying order #${state.aiVerifyingOrderId.takeLast(8)} against Gmail...",
                        color = MovizColors.Purple,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                }
            }
        }

        state.aiVerifyBanner?.let { banner ->
            val accent = if (banner.success) MovizColors.Emerald else MovizColors.Amber
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = banner.message,
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismissAiBanner, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = accent, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search user, email, ID, TID, account title, last 4...") },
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        )

        // Status filter row
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "all" to "All Statuses",
                "pending" to "Pending",
                "ai_approved" to "⚡ AI Approved",
                "approved" to "Approved",
                "declined" to "Declined"
            ).forEach { (key, label) ->
                FilterChip(
                    selected = statusFilter == key,
                    onClick = { statusFilter = key },
                    label = { Text(label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MovizColors.Emerald.copy(alpha = 0.2f),
                        selectedLabelColor = MovizColors.Emerald,
                        containerColor = MovizColors.BgSurface,
                        labelColor = MovizColors.TextSecondary
                    )
                )
            }
        }

        // Role filter & Retention toggle row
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
                "selected_content" to "Selected Content"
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
            FilterChip(
                selected = includeArchive,
                onClick = { includeArchive = !includeArchive },
                label = { Text(if (includeArchive) "Showing >7d Archive" else "Hide >7d Pending", fontSize = 11.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MovizColors.Amber.copy(alpha = 0.2f),
                    selectedLabelColor = MovizColors.Amber,
                    containerColor = MovizColors.BgSurface,
                    labelColor = MovizColors.TextMuted
                )
            )
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No orders found matching your filters.", color = MovizColors.TextSecondary, fontSize = 14.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { "${it.userId}_${it.id}" }) { order ->
                    val autoSupported = state.isOrderAutoApprovalSupported(order)
                    val isAiVerifying = state.aiVerifyingOrderId == order.id

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MovizColors.BgSurface,
                        border = BorderStroke(1.dp, MovizColors.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedOrder = order }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = order.userName.ifBlank { order.userEmail.ifBlank { order.userId } },
                                            color = MovizColors.TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        StatusBadge(text = roleLabel(order.userRole), color = roleColor(order.userRole))
                                    }
                                    Text(
                                        text = "${order.userEmail} • #${order.id.takeLast(8)}",
                                        color = MovizColors.TextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    StatusBadge(text = order.status.uppercase(), color = statusColor(order.status))
                                    IconButton(onClick = { editingOrder = order }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit Order", tint = MovizColors.TextSecondary, modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(onClick = { deletingOrder = order }, modifier = Modifier.size(28.dp)) {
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
                                        text = order.planName ?: if (order.type == "content") "Selected Content (${order.items.size} item${if (order.items.size == 1) "" else "s"})" else "${order.months} Month(s) Membership",
                                        color = MovizColors.TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = formatOrderDateTime(order.createdAt),
                                        color = MovizColors.TextMuted,
                                        fontSize = 11.sp
                                    )
                                }
                                Text(
                                    text = "Rs ${order.amount.roundToInt()}",
                                    color = MovizColors.Emerald,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                            }

                            val metaParts = listOfNotNull(
                                order.paymentMethodName?.takeIf { it.isNotBlank() },
                                order.senderBank?.takeIf { it.isNotBlank() }?.let { "Bank: $it" },
                                order.trxId?.takeIf { it.isNotBlank() }?.let { "TID: $it" },
                                order.accountTitle?.takeIf { it.isNotBlank() }?.let { "Sender: $it" },
                                order.accountNumberLast4?.takeIf { it.isNotBlank() }?.let { "••••$it" },
                                order.paymentDateTime?.takeIf { it.isNotBlank() }
                            )
                            if (metaParts.isNotEmpty()) {
                                Text(
                                    text = metaParts.joinToString(" • "),
                                    color = MovizColors.TextSecondary,
                                    fontSize = 12.sp
                                )
                            }

                            if (!order.verifiedBy.isNullOrBlank() || !order.aiVerificationReason.isNullOrBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    order.verifiedBy?.takeIf { it.isNotBlank() }?.let { vb ->
                                        StatusBadge(
                                            text = if (vb.contains("AI", ignoreCase = true)) "⚡ $vb" else vb,
                                            color = if (vb.contains("AI", ignoreCase = true)) MovizColors.Purple else MovizColors.Cyan
                                        )
                                    }
                                    order.aiVerificationReason?.takeIf { it.isNotBlank() }?.let { reason ->
                                        Text(
                                            text = reason,
                                            color = MovizColors.Cyan,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            if (!order.paymentScreenshotUrl.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = { previewScreenshotUrl = order.paymentScreenshotUrl },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" View Payment Receipt", fontSize = 12.sp)
                                }
                            }

                            if (order.status == "pending") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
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
                                    if (autoSupported) {
                                        OutlinedButton(
                                            onClick = { onAiVerifyOrder(order) },
                                            enabled = !isAiVerifying,
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            if (isAiVerifying) {
                                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = MovizColors.Purple)
                                            } else {
                                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MovizColors.Purple, modifier = Modifier.size(16.dp))
                                            }
                                            Text(" AI", color = MovizColors.Purple, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    } else {
                                        StatusBadge(text = "MANUAL METHOD", color = MovizColors.TextMuted)
                                    }
                                    OutlinedButton(
                                        onClick = { decliningOrder = order },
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
    }

    // Full Order Details Modal (matching Web OrdersManagement.tsx)
    activeSelectedOrder?.let { order ->
        val user = userById[order.userId]
        val userPhone = user?.phone.orEmpty()
        val userExpiry = user?.expiryDate
        val autoSupported = state.isOrderAutoApprovalSupported(order)
        val isAiVerifying = state.aiVerifyingOrderId == order.id

        Dialog(
            onDismissRequest = { selectedOrder = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 680.dp)
                    .padding(14.dp),
                shape = RoundedCornerShape(20.dp),
                color = MovizColors.BgSurface,
                border = BorderStroke(1.dp, MovizColors.Border)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Order #${order.id}",
                                color = MovizColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Review payment proofs and AI verification audit trail",
                                color = MovizColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        IconButton(onClick = { selectedOrder = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = MovizColors.TextSecondary)
                        }
                    }

                    HorizontalDivider(color = MovizColors.Border, modifier = Modifier.padding(vertical = 8.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Summary 2x2 Grid
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MovizColors.BgPrimary,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("STATUS", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Spacer(modifier = Modifier.height(2.dp))
                                        StatusBadge(text = order.status.uppercase(), color = statusColor(order.status))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("AMOUNT", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Text("Rs ${order.amount.roundToInt()}", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("TYPE", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Text(order.type.replaceFirstChar { it.uppercase() }, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("DATE", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Text(formatOrderDateTime(order.createdAt), color = MovizColors.TextSecondary, fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        // AI Verification Report
                        if (!order.verifiedBy.isNullOrBlank() || !order.aiVerificationReason.isNullOrBlank() || !order.matchedEmailSnippet.isNullOrBlank() || !order.matchedEmailSubject.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MovizColors.Purple.copy(alpha = 0.1f),
                                border = BorderStroke(1.dp, MovizColors.Purple.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MovizColors.Purple, modifier = Modifier.size(16.dp))
                                            Text("AI Verification Details", color = MovizColors.Purple, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            order.aiConfidence?.takeIf { it.isNotBlank() }?.let { conf ->
                                                StatusBadge(text = "Conf: ${conf.uppercase()}", color = MovizColors.Sky)
                                            }
                                            order.verifiedBy?.takeIf { it.isNotBlank() }?.let { vb ->
                                                StatusBadge(text = vb, color = MovizColors.Purple)
                                            }
                                        }
                                    }

                                    order.aiVerificationReason?.takeIf { it.isNotBlank() }?.let { reason ->
                                        Text("Verdict: $reason", color = MovizColors.TextPrimary, fontSize = 12.sp)
                                    }

                                    if (!order.matchedEmailSubject.isNullOrBlank() || !order.matchedEmailSnippet.isNullOrBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MovizColors.BgPrimary.copy(alpha = 0.7f),
                                            border = BorderStroke(1.dp, MovizColors.Purple.copy(alpha = 0.25f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Text("Matched Bank Email:", color = MovizColors.Purple, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                order.matchedEmailSubject?.takeIf { it.isNotBlank() }?.let { subj ->
                                                    Text("Subject: $subj", color = MovizColors.TextPrimary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                                }
                                                order.matchedEmailDate?.takeIf { it.isNotBlank() }?.let { dt ->
                                                    Text("Date: $dt", color = MovizColors.TextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                                }
                                                order.matchedEmailSnippet?.takeIf { it.isNotBlank() }?.let { snip ->
                                                    HorizontalDivider(color = MovizColors.Purple.copy(alpha = 0.2f), modifier = Modifier.padding(vertical = 3.dp))
                                                    Text("\"$snip\"", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // User Submitted Payment Proof
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MovizColors.BgPrimary,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("USER SUBMITTED PAYMENT PROOF", color = MovizColors.TextMuted, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    order.senderBank?.takeIf { it.isNotBlank() }?.let { bank ->
                                        StatusBadge(text = bank, color = MovizColors.Emerald)
                                    }
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ProofFieldBox("TRANSACTION ID / TID", order.trxId.orEmpty().ifBlank { "N/A" }, modifier = Modifier.weight(1f), monospace = true)
                                    ProofFieldBox("SENDER ACCOUNT TITLE", order.accountTitle.orEmpty().ifBlank { "N/A" }, modifier = Modifier.weight(1f))
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ProofFieldBox(
                                        "SENDER ACCT (LAST 4)",
                                        order.accountNumberLast4?.takeIf { it.isNotBlank() }?.let { "•••• $it" } ?: "N/A",
                                        modifier = Modifier.weight(1f),
                                        monospace = true
                                    )
                                    ProofFieldBox("PAYMENT TIME / DATE", order.paymentDateTime.orEmpty().ifBlank { "N/A" }, modifier = Modifier.weight(1f))
                                }

                                if (!order.paymentScreenshotUrl.isNullOrBlank()) {
                                    Text("PAYMENT RECEIPT / SCREENSHOT", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.Black.copy(alpha = 0.4f),
                                        border = BorderStroke(1.dp, MovizColors.Border),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(170.dp)
                                            .clickable { previewScreenshotUrl = order.paymentScreenshotUrl }
                                    ) {
                                        AsyncImage(
                                            model = order.paymentScreenshotUrl,
                                            contentDescription = "Payment Proof",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }

                        // User Information Card
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MovizColors.BgPrimary,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("USER INFORMATION", color = MovizColors.TextMuted, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                InfoLineRow("Name", order.userName.ifBlank { user?.effectiveName ?: "User" })
                                InfoLineRow("Email", order.userEmail.ifBlank { "N/A" }, monospace = true)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Phone:", color = MovizColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.width(86.dp))
                                        Text(userPhone.ifBlank { "N/A" }, color = MovizColors.TextPrimary, fontSize = 12.sp)
                                    }
                                    if (userPhone.isNotBlank()) {
                                        OutlinedButton(
                                            onClick = {
                                                val digits = userPhone.filter { it.isDigit() }
                                                val msg = buildOrderWhatsAppMessage(order, state.appSettings)
                                                val url = "https://wa.me/$digits?text=${Uri.encode(msg)}"
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                                }
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Icon(Icons.Default.Chat, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(14.dp))
                                            Text(" WhatsApp", color = MovizColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                InfoLineRow("Current Role", roleLabel(user?.role ?: order.userRole), valueColor = MovizColors.Emerald)
                                val expiryLabel = when {
                                    userExpiry == "Lifetime" -> "Lifetime"
                                    !userExpiry.isNullOrBlank() -> formatShortDate(userExpiry)
                                    else -> "N/A"
                                }
                                val expiryColor = when {
                                    userExpiry == "Lifetime" -> MovizColors.Emerald
                                    !userExpiry.isNullOrBlank() && ChunkCodec.isUserExpired(userExpiry) -> MovizColors.Red
                                    else -> MovizColors.TextSecondary
                                }
                                InfoLineRow("Expiry", expiryLabel, valueColor = expiryColor)
                            }
                        }

                        // Order Items Card
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MovizColors.BgPrimary,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("ORDER ITEMS", color = MovizColors.TextMuted, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                if (order.type == "membership") {
                                    Text(
                                        text = "Membership Plan: ${order.months} Month(s) (${order.planName ?: "VIP Plan"})",
                                        color = MovizColors.TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                } else if (order.items.isEmpty()) {
                                    Text("Selected content order", color = MovizColors.TextSecondary, fontSize = 12.sp)
                                } else {
                                    order.items.forEach { item ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MovizColors.BgSurface,
                                            border = BorderStroke(1.dp, MovizColors.Border),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(item.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                                Text("Rs ${item.price.roundToInt()}", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MovizColors.Border, modifier = Modifier.padding(vertical = 8.dp))

                    // Modal Footer Actions
                    if (order.status == "pending") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (autoSupported) {
                                Button(
                                    onClick = { onAiVerifyOrder(order) },
                                    enabled = !isAiVerifying,
                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Purple, contentColor = Color.White),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (isAiVerifying) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                    } else {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                    Text(" AI Re-Verify with Gmail", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MovizColors.BgElevated,
                                    border = BorderStroke(1.dp, MovizColors.Border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Default.Schedule, contentDescription = null, tint = MovizColors.TextSecondary, modifier = Modifier.size(15.dp))
                                        Text("Manual Review Method (Auto-Approval Disabled)", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { decliningOrder = order },
                                    border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Decline", color = MovizColors.Red, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                Button(
                                    onClick = { approvingOrder = order },
                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Manual Approve", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            OutlinedButton(
                                onClick = { editingOrder = order },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                Text(" Edit Order", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { deletingOrder = order },
                                border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(15.dp))
                                Text(" Delete Permanently", color = MovizColors.Red, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    // Confirm Approve Dialog
    approvingOrder?.let { target ->
        val user = userById[target.userId]
        var phoneOverride by remember(target.id) { mutableStateOf(user?.phone.orEmpty()) }
        var expiryOverride by remember(target.id) {
            mutableStateOf(
                if (target.type == "membership") ChunkCodec.extendExpiryIso(user?.expiryDate, target.months)
                else user?.expiryDate.orEmpty()
            )
        }
        AlertDialog(
            onDismissRequest = { approvingOrder = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Confirm Order Approval", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${target.userName} • Rs ${target.amount.roundToInt()} • ${if (target.type == "membership") "${target.months}M" else "${target.items.size} items"}",
                        color = MovizColors.Emerald,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(value = phoneOverride, onValueChange = { phoneOverride = it }, label = { Text("WhatsApp Phone (auto-whitelist)") }, singleLine = true)
                    if (target.type == "membership") {
                        OutlinedTextField(value = expiryOverride, onValueChange = { expiryOverride = it }, label = { Text("New Expiry ISO") }, singleLine = true)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onApproveOrder(target, phoneOverride.ifBlank { null }, expiryOverride.ifBlank { null })
                        approvingOrder = null
                        if (selectedOrder?.id == target.id) selectedOrder = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Approve & Activate", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { approvingOrder = null }) { Text("Cancel") } }
        )
    }

    // Confirm Decline Dialog
    decliningOrder?.let { target ->
        AlertDialog(
            onDismissRequest = { decliningOrder = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Decline Order", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to decline order #${target.id.takeLast(8)} (${target.userName})?", color = MovizColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeclineOrder(target)
                        decliningOrder = null
                        if (selectedOrder?.id == target.id) selectedOrder = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Decline", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { decliningOrder = null }) { Text("Cancel") } }
        )
    }

    // Edit Order Dialog
    editingOrder?.let { target ->
        var amount by remember(target.id) { mutableStateOf(target.amount.roundToInt().toString()) }
        var trxId by remember(target.id) { mutableStateOf(target.trxId.orEmpty()) }
        var senderBank by remember(target.id) { mutableStateOf(target.senderBank.orEmpty()) }
        var accountTitle by remember(target.id) { mutableStateOf(target.accountTitle.orEmpty()) }
        var accLast4 by remember(target.id) { mutableStateOf(target.accountNumberLast4.orEmpty()) }
        var payDt by remember(target.id) { mutableStateOf(target.paymentDateTime.orEmpty()) }
        var months by remember(target.id) { mutableStateOf(target.months.toString()) }
        var st by remember(target.id) { mutableStateOf(target.status) }

        AlertDialog(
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
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("pending", "approved", "declined").forEach { s ->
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

    // Confirm Delete Dialog
    deletingOrder?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingOrder = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Delete Order", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to delete order #${target.id.takeLast(8)} (${target.userName}) permanently? This will remove it from all records.", color = MovizColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteOrder(target)
                        deletingOrder = null
                        if (selectedOrder?.id == target.id) selectedOrder = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { deletingOrder = null }) { Text("Cancel") } }
        )
    }

    if (isSyncConfirmOpen) {
        AlertDialog(
            onDismissRequest = { isSyncConfirmOpen = false },
            containerColor = MovizColors.BgSurface,
            title = { Text("Sync Pending Changes", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Upload all pending order and user changes to Firestore?", color = MovizColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        isSyncConfirmOpen = false
                        onSyncPending()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Upload & Sync", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { isSyncConfirmOpen = false }) { Text("Cancel") } }
        )
    }

    if (showBankEmailPreview) {
        AlertDialog(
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
        Dialog(onDismissRequest = { previewScreenshotUrl = null }) {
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

@Composable
private fun ProofFieldBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    monospace: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MovizColors.BgSurface,
        border = BorderStroke(1.dp, MovizColors.Border),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, color = MovizColors.TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text(
                text = value,
                color = MovizColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default
            )
        }
    }
}

@Composable
private fun InfoLineRow(
    label: String,
    value: String,
    monospace: Boolean = false,
    valueColor: Color = MovizColors.TextPrimary
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("$label:", color = MovizColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.width(86.dp))
        Text(
            text = value,
            color = valueColor,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun buildOrderWhatsAppMessage(order: OrderRecord, settings: AppSettings): String {
    if (order.status == "approved") {
        return "Thanks for your Payment, Your order ${order.id} has been approved.\n🍿 Enjoy watching on ${settings.headerText.ifBlank { "MovizNow" }}!"
    }
    if (order.status != "pending") return ""

    val base = "*Ap ke Order ka Shukriya!*\nAp ke Order ${order.id} ki total payment Rs ${order.amount.roundToInt()} hai. Order ke Approval ke liye Payment kar ke Screenshot bhej dain."
    if (!settings.isPaymentEnabled) return base

    val paymentDetailsStr = when {
        settings.paymentDetails.isNotBlank() -> settings.paymentDetails
        settings.bankAccounts.isNotEmpty() -> settings.bankAccounts.joinToString("\n") { b ->
            val accNo = b.accountNumber.ifBlank { settings.accountNumber.ifBlank { "03416286423" } }
            val accTitle = b.accountTitle.ifBlank { settings.accountTitle.ifBlank { "Asmat Ullah" } }
            val typeLabel = if (Regex("^[A-Za-z]{2}[0-9]{2}[A-Za-z0-9]{4,30}$").matches(accNo.replace(" ", ""))) "IBAN" else "Account Number"
            "*${b.name}*\n*$typeLabel:* $accNo\n*Title:* $accTitle"
        }
        else -> "*Banks :* Easypaisa, Jazzcash, NayaPay, SadaPay \n*Account Number :* ${settings.accountNumber.ifBlank { "03416286423" }}\n*Account Title :* ${settings.accountTitle.ifBlank { "Asmat Ullah" }}"
    }
    return "$base\n\n*Payment Details:*\n$paymentDetailsStr"
}

private fun parseOrderTimestampMs(raw: String): Long? {
    if (raw.isBlank()) return null
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd"
    )
    for (pat in patterns) {
        try {
            val d = SimpleDateFormat(pat, Locale.US).parse(raw)
            if (d != null) return d.time
        } catch (_: Exception) {
        }
    }
    return null
}

private fun formatOrderDateTime(raw: String): String {
    val ms = parseOrderTimestampMs(raw) ?: return raw.take(16).ifBlank { "N/A" }
    return SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(Date(ms))
}

private fun formatShortDate(raw: String): String {
    val ms = parseOrderTimestampMs(raw) ?: return raw.take(10)
    return SimpleDateFormat("MMM dd, yyyy", Locale.US).format(Date(ms))
}
