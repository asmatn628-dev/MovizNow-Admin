package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.OrderRecord
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminUiState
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
    onTestBankSearch: (String?) -> Unit
) {
    var statusFilter by remember { mutableStateOf("pending") }
    var searchQuery by remember { mutableStateOf("") }
    var previewScreenshotUrl by remember { mutableStateOf<String?>(null) }
    var approvingOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var editingOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var deletingOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var showBankEmailPreview by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (state.gmailStatus == null) onRefreshGmailStatus()
    }

    val filtered = remember(state.orders, statusFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        state.orders.filter { o ->
            val matchStatus = statusFilter == "all" || o.status == statusFilter
            val matchQ = q.isEmpty() ||
                o.userName.lowercase().contains(q) ||
                o.userEmail.lowercase().contains(q) ||
                o.trxId.orEmpty().lowercase().contains(q) ||
                o.accountTitle.orEmpty().lowercase().contains(q) ||
                o.id.lowercase().contains(q)
            matchStatus && matchQ
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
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
                            Text(it, color = MovizColors.Amber, fontSize = 10.sp, maxLines = 1)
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
            placeholder = { Text("Search user, email, Trx ID, sender title...") },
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

        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "pending" to "Pending",
                "approved" to "Approved",
                "declined" to "Declined",
                "cancelled" to "Cancelled",
                "all" to "All"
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

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(filtered, key = { "${it.userId}_${it.id}" }) { order ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MovizColors.BgSurface,
                    border = BorderStroke(1.dp, MovizColors.Border),
                    modifier = Modifier.fillMaxWidth()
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
                                    text = "${order.userEmail.ifBlank { order.userId }} • #${order.id.takeLast(6)}",
                                    color = MovizColors.TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = order.planName ?: if (order.type == "content") "Selected Content (${order.items.size})" else "${order.months} Month(s) Membership",
                                color = MovizColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "Rs ${order.amount.roundToInt()}",
                                color = MovizColors.Emerald,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }

                        if (order.items.isNotEmpty()) {
                            val itemTitles = order.items.mapNotNull { id ->
                                state.contentList.find { it.id == id }?.title ?: id
                            }
                            Text(
                                text = "Items: ${itemTitles.joinToString(", ")}",
                                color = MovizColors.Sky,
                                fontSize = 11.sp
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
                                fontSize = 12.sp
                            )
                        }

                        if (!order.aiVerificationReason.isNullOrBlank()) {
                            Text(
                                text = "AI Note: ${order.aiVerificationReason}",
                                color = MovizColors.Cyan,
                                fontSize = 11.sp
                            )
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
                                OutlinedButton(
                                    onClick = { onAiVerifyOrder(order) },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(16.dp))
                                    Text(" AI", color = MovizColors.Amber, fontSize = 12.sp)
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

    approvingOrder?.let { target ->
        val user = state.users.find { it.uid == target.userId }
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
                        text = "${target.userName} • Rs ${target.amount.roundToInt()} • ${target.months}M",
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
        AlertDialog(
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
