package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.OrderRecord
import com.moviznow.admin.ui.components.MovizCard
import com.moviznow.admin.ui.components.MovizConfirmDialog
import com.moviznow.admin.ui.components.MovizEmptyState
import com.moviznow.admin.ui.components.MovizFilterChip
import com.moviznow.admin.ui.components.MovizSearchBar
import com.moviznow.admin.ui.components.MovizSectionHeader
import com.moviznow.admin.ui.components.MovizTextField
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.formatShortDate
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.util.Locale

@Composable
fun OrdersScreen(
    state: AdminUiState,
    onApproveOrder: (OrderRecord, phoneOverride: String?, expiryOverride: String?) -> Unit,
    onDeclineOrder: (OrderRecord) -> Unit,
    onEditOrder: (
        order: OrderRecord,
        amount: Double,
        trxId: String?,
        senderBank: String?,
        accountTitle: String?,
        accountLast4: String?,
        paymentDateTime: String?,
        months: Int,
        status: String
    ) -> Unit,
    onDeleteOrder: (OrderRecord) -> Unit,
    onAiVerifyOrder: (OrderRecord) -> Unit,
    onVerifyAllPendingWithAi: () -> Unit,
    onRefreshGmailStatus: () -> Unit,
    onTestBankSearch: (String?) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var search by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("pending") } // all | pending | approved | declined
    var typeFilter by remember { mutableStateOf("all") } // all | membership | content | ai_verified
    var editingOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var approvingOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var decliningOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var deletingOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var previewScreenshotUrl by remember { mutableStateOf<String?>(null) }

    val filtered = remember(state.orders, search, statusFilter, typeFilter) {
        val q = search.trim().lowercase(Locale.US)
        state.orders.filter { ord ->
            val okStatus = statusFilter == "all" || ord.status == statusFilter
            val okType = when (typeFilter) {
                "membership" -> ord.type == "membership"
                "content" -> ord.type == "content"
                "ai_verified" -> !ord.aiVerificationReason.isNullOrBlank() || ord.verifiedBy?.contains("AI", true) == true
                else -> true
            }
            val okSearch = q.isEmpty() ||
                ord.userName.lowercase(Locale.US).contains(q) ||
                ord.userEmail.lowercase(Locale.US).contains(q) ||
                ord.trxId.orEmpty().lowercase(Locale.US).contains(q) ||
                ord.senderBank.orEmpty().lowercase(Locale.US).contains(q) ||
                ord.accountTitle.orEmpty().lowercase(Locale.US).contains(q)
            okStatus && okType && okSearch
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            MovizCard(borderColor = MovizColors.Sky.copy(alpha = 0.35f)) {
                MovizSectionHeader(
                    title = "Gmail AI Auto-Verification",
                    subtitle = state.gmailStatus?.let {
                        if (it.connected && it.isValid) "Connected: ${it.connectedEmail ?: "Active"}"
                        else "Disconnected (${it.errorDetail ?: "Configure in App Settings"})"
                    } ?: "Check bank email verification status",
                    icon = Icons.Default.AutoAwesome,
                    accent = MovizColors.Sky,
                    trailing = {
                        IconButton(onClick = onRefreshGmailStatus) {
                            if (state.isCheckingGmail) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MovizColors.Sky)
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh Gmail", tint = MovizColors.Sky)
                            }
                        }
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onVerifyAllPendingWithAi,
                        enabled = !state.isVerifyingAllPendingOrders && state.pendingOrdersCount > 0,
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color.Black),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (state.isVerifyingAllPendingOrders) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.Black)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            if (state.isVerifyingAllPendingOrders) "Verifying..." else "Verify All Pending AI (${state.pendingOrdersCount})",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = { onTestBankSearch(null) },
                        enabled = !state.isTestingBankSearch,
                        border = BorderStroke(1.dp, MovizColors.BorderMuted),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(if (state.isTestingBankSearch) "Testing..." else "Test Search", color = MovizColors.TextPrimary, fontSize = 11.sp)
                    }
                }
                if (state.bankEmailsPreview.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Recent Bank Emails (${state.bankEmailsPreview.size}):", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        state.bankEmailsPreview.take(3).forEach { mail ->
                            Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated) {
                                Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                                    Text(mail.subject, color = MovizColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(mail.snippet, color = MovizColors.TextMuted, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            MovizSearchBar(
                value = search,
                onValueChange = { search = it },
                placeholder = "Search user, Trx ID, bank, account title..."
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { MovizFilterChip(statusFilter == "pending", "Pending (${state.orders.count { it.status == "pending" }})", { statusFilter = "pending" }, MovizColors.Amber) }
                    item { MovizFilterChip(statusFilter == "approved", "Approved (${state.orders.count { it.status == "approved" }})", { statusFilter = "approved" }, MovizColors.Emerald) }
                    item { MovizFilterChip(statusFilter == "declined", "Declined", { statusFilter = "declined" }, MovizColors.Red) }
                    item { MovizFilterChip(statusFilter == "all", "All (${state.orders.size})", { statusFilter = "all" }) }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { MovizFilterChip(typeFilter == "all", "All Types", { typeFilter = "all" }) }
                    item { MovizFilterChip(typeFilter == "membership", "Membership", { typeFilter = "membership" }, MovizColors.Purple) }
                    item { MovizFilterChip(typeFilter == "content", "Content", { typeFilter = "content" }, MovizColors.Pink) }
                    item { MovizFilterChip(typeFilter == "ai_verified", "AI Audited", { typeFilter = "ai_verified" }, MovizColors.Sky) }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                MovizEmptyState(
                    icon = Icons.Default.ReceiptLong,
                    title = "No matching orders",
                    subtitle = "Try changing the status filter or search query."
                )
            }
        } else {
            items(filtered, key = { "${it.userId}_${it.id}" }) { ord ->
                MovizCard(borderColor = statusColor(ord.status).copy(alpha = 0.35f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(ord.userName.ifBlank { ord.userEmail }, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                StatusBadge(ord.status.uppercase(), statusColor(ord.status))
                                StatusBadge(ord.type.uppercase(), if (ord.type == "content") MovizColors.Pink else MovizColors.Purple)
                            }
                            Text(ord.userEmail, color = MovizColors.TextSecondary, fontSize = 11.sp)
                            Text(
                                "Rs ${ord.amount.toInt()} • ${if (ord.type == "membership") "${ord.months} mo (${ord.planName ?: ord.planRole ?: "VIP"})" else "${ord.items.size} item(s)"} • ${formatShortDate(ord.createdAt)}",
                                color = MovizColors.Emerald,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                            if (!ord.trxId.isNullOrBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Trx ID: ${ord.trxId}", color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                    IconButton(
                                        onClick = { clipboard.setText(AnnotatedString(ord.trxId)) },
                                        modifier = Modifier.size(22.dp)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy Trx", tint = MovizColors.Sky, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                            val bankMeta = listOfNotNull(
                                ord.senderBank?.takeIf { it.isNotBlank() },
                                ord.accountTitle?.takeIf { it.isNotBlank() },
                                ord.accountNumberLast4?.takeIf { it.isNotBlank() }?.let { "••$it" },
                                ord.paymentDateTime?.takeIf { it.isNotBlank() }
                            ).joinToString(" • ")
                            if (bankMeta.isNotBlank()) {
                                Text(bankMeta, color = MovizColors.TextSecondary, fontSize = 11.sp)
                            }
                            if (ord.items.isNotEmpty()) {
                                Text(
                                    "Items: ${ord.items.joinToString { "${it.title}${it.seasonNumber?.let { s -> " S$s" }.orEmpty()}" }}",
                                    color = MovizColors.TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            if (!ord.aiVerificationReason.isNullOrBlank()) {
                                Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.Sky.copy(alpha = 0.1f)) {
                                    Text(
                                        "AI: ${ord.aiVerificationReason} ${ord.aiConfidence?.let { "($it)" }.orEmpty()}",
                                        color = MovizColors.Sky,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                        }
                        if (!ord.paymentScreenshotUrl.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp, 96.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MovizColors.BgElevated)
                                    .clickable { previewScreenshotUrl = ord.paymentScreenshotUrl },
                                contentAlignment = Alignment.BottomEnd
                            ) {
                                AsyncImage(
                                    model = ord.paymentScreenshotUrl,
                                    contentDescription = "Receipt",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(shape = RoundedCornerShape(6.dp), color = Color.Black.copy(alpha = 0.65f)) {
                                    Icon(Icons.Default.ZoomIn, contentDescription = "Zoom", tint = Color.White, modifier = Modifier.padding(3.dp).size(14.dp))
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (ord.status == "pending") {
                            Button(
                                onClick = { approvingOrder = ord },
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black),
                                shape = RoundedCornerShape(9.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Approve", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onAiVerifyOrder(ord) },
                                border = BorderStroke(1.dp, MovizColors.Sky.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(9.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("AI", color = MovizColors.Sky, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { decliningOrder = ord },
                                border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(9.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(15.dp))
                            }
                        }
                        IconButton(onClick = { editingOrder = ord }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Order", tint = MovizColors.TextSecondary)
                        }
                        IconButton(onClick = { deletingOrder = ord }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Order", tint = MovizColors.Red)
                        }
                    }
                }
            }
        }
    }

    previewScreenshotUrl?.let { url ->
        Dialog(onDismissRequest = { previewScreenshotUrl = null }) {
            Surface(shape = RoundedCornerShape(16.dp), color = MovizColors.BgSurface) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Payment Screenshot", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { previewScreenshotUrl = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = MovizColors.TextSecondary)
                        }
                    }
                    AsyncImage(
                        model = url,
                        contentDescription = "Receipt Full",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
            }
        }
    }

    approvingOrder?.let { ord ->
        val matchedUser = state.users.find { it.uid == ord.userId }
        val defaultExpiry = ChunkCodec.extendExpiryIso(matchedUser?.expiryDate, ord.months.coerceAtLeast(1))
        var phoneOverride by remember(ord) { mutableStateOf(matchedUser?.phone.orEmpty()) }
        var expiryOverride by remember(ord) { mutableStateOf(defaultExpiry) }

        AlertDialog(
            onDismissRequest = { approvingOrder = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Approve Order #${ord.id.takeLast(6)}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Approve Rs ${ord.amount.toInt()} for ${ord.userName.ifBlank { ord.userEmail }}? Income will be logged automatically.",
                        color = MovizColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    if (ord.type == "membership") {
                        MovizTextField(
                            value = expiryOverride,
                            onValueChange = { expiryOverride = it },
                            label = "New Expiry Date (ISO)"
                        )
                    }
                    MovizTextField(
                        value = phoneOverride,
                        onValueChange = { phoneOverride = it },
                        label = "Phone Override (optional)"
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onApproveOrder(
                            ord,
                            phoneOverride.trim().takeIf { it.isNotBlank() },
                            if (ord.type == "membership") expiryOverride.trim().takeIf { it.isNotBlank() } else null
                        )
                        approvingOrder = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black)
                ) {
                    Text("Approve & Activate", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { approvingOrder = null }) {
                    Text("Cancel", color = MovizColors.TextSecondary)
                }
            }
        )
    }

    decliningOrder?.let { ord ->
        MovizConfirmDialog(
            title = "Decline Order?",
            message = "Mark order #${ord.id.takeLast(6)} by ${ord.userName.ifBlank { ord.userEmail }} as declined?",
            confirmLabel = "Decline",
            onConfirm = { onDeclineOrder(ord) },
            onDismiss = { decliningOrder = null }
        )
    }

    deletingOrder?.let { ord ->
        MovizConfirmDialog(
            title = "Delete Order?",
            message = "Permanently delete order #${ord.id.takeLast(6)} from user's orders list?",
            confirmLabel = "Delete",
            onConfirm = { onDeleteOrder(ord) },
            onDismiss = { deletingOrder = null }
        )
    }

    editingOrder?.let { ord ->
        var amountStr by remember(ord) { mutableStateOf(ord.amount.toInt().toString()) }
        var trxId by remember(ord) { mutableStateOf(ord.trxId.orEmpty()) }
        var senderBank by remember(ord) { mutableStateOf(ord.senderBank.orEmpty()) }
        var accountTitle by remember(ord) { mutableStateOf(ord.accountTitle.orEmpty()) }
        var accountLast4 by remember(ord) { mutableStateOf(ord.accountNumberLast4.orEmpty()) }
        var paymentDateTime by remember(ord) { mutableStateOf(ord.paymentDateTime.orEmpty()) }
        var monthsStr by remember(ord) { mutableStateOf(ord.months.toString()) }
        var status by remember(ord) { mutableStateOf(ord.status) }

        AlertDialog(
            onDismissRequest = { editingOrder = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Edit Order", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(340.dp)) {
                    item {
                        MovizTextField(amountStr, { amountStr = it }, "Amount (Rs)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    }
                    item {
                        MovizTextField(trxId, { trxId = it }, "Transaction ID")
                    }
                    item {
                        MovizTextField(senderBank, { senderBank = it }, "Sender Bank")
                    }
                    item {
                        MovizTextField(accountTitle, { accountTitle = it }, "Account Title")
                    }
                    item {
                        MovizTextField(accountLast4, { accountLast4 = it }, "Account Last 4")
                    }
                    item {
                        MovizTextField(paymentDateTime, { paymentDateTime = it }, "Payment Date/Time")
                    }
                    item {
                        MovizTextField(monthsStr, { monthsStr = it }, "Months", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("pending", "approved", "declined").forEach { st ->
                                item { MovizFilterChip(status == st, st.uppercase(), { status = st }, statusColor(st)) }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onEditOrder(
                            ord,
                            amountStr.toDoubleOrNull() ?: ord.amount,
                            trxId.takeIf { it.isNotBlank() },
                            senderBank.takeIf { it.isNotBlank() },
                            accountTitle.takeIf { it.isNotBlank() },
                            accountLast4.takeIf { it.isNotBlank() },
                            paymentDateTime.takeIf { it.isNotBlank() },
                            monthsStr.toIntOrNull() ?: ord.months,
                            status
                        )
                        editingOrder = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black)
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { editingOrder = null }) { Text("Cancel", color = MovizColors.TextSecondary) }
            }
        )
    }
}
