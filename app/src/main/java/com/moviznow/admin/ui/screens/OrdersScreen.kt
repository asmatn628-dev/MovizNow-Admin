package com.moviznow.admin.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.firebase.MovizNowFirebase
import com.moviznow.admin.data.model.OrderRecord
import com.moviznow.admin.data.remote.ApiClient
import com.moviznow.admin.ui.components.ExpiryDateSettingField
import com.moviznow.admin.ui.components.LoadingButton
import com.moviznow.admin.ui.components.LoadingIconButton
import com.moviznow.admin.ui.components.LoadingOutlinedButton
import com.moviznow.admin.ui.components.SelectableAlertDialog
import com.moviznow.admin.ui.components.SelectableDialog
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private fun decodeReceiptDataUriBitmap(src: String?): Bitmap? {
    if (src.isNullOrBlank() || !src.startsWith("data:image")) return null
    return try {
        val commaIdx = src.indexOf(',')
        if (commaIdx <= 0) return null
        val bytes = Base64.decode(src.substring(commaIdx + 1), Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
        null
    }
}

@Composable
fun OrdersScreen(
    state: AdminUiState,
    onApproveOrder: (OrderRecord, String?, String?) -> Unit,
    onDeclineOrder: (OrderRecord) -> Unit,
    onEditOrder: (OrderRecord, Double, String?, String?, Int, String) -> Unit,
    onDeleteOrder: (OrderRecord) -> Unit,
    onClearReviewOrder: () -> Unit = {},
    onApproveOrderRich: (OrderRecord, String?, String?, (Boolean) -> Unit) -> Unit = { o, p, e, cb ->
        onApproveOrder(o, p, e)
        cb(true)
    },
    onDeclineOrderRich: (OrderRecord, (Boolean) -> Unit) -> Unit = { o, cb ->
        onDeclineOrder(o)
        cb(true)
    },
    onEditOrderRich: (OrderRecord, Double, String?, String?, Int, String, (Boolean) -> Unit) -> Unit = { o, a, t, sb, m, s, cb ->
        onEditOrder(o, a, t, sb, m, s)
        cb(true)
    },
    onDeleteOrderRich: (OrderRecord, (Boolean) -> Unit) -> Unit = { o, cb ->
        onDeleteOrder(o)
        cb(true)
    }
) {
    val context = LocalContext.current
    var statusFilter by remember { mutableStateOf("pending") }
    var roleFilter by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }

    var selectedOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var previewScreenshotOrder by remember { mutableStateOf<OrderRecord?>(null) }
    val receiptBitmapCache = remember { mutableStateMapOf<String, Bitmap>() }
    var approvingOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var editingOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var deletingOrder by remember { mutableStateOf<OrderRecord?>(null) }

    LaunchedEffect(state.reviewOrderId, state.orders) {
        val targetOrderId = state.reviewOrderId?.trim()
        if (!targetOrderId.isNullOrBlank()) {
            statusFilter = "all"
            roleFilter = "all"
            searchQuery = targetOrderId
            val matched = state.orders.firstOrNull { it.id == targetOrderId }
            if (matched != null) {
                selectedOrder = matched
                onClearReviewOrder()
            }
        }
    }

    val usersById = remember(state.users) { state.users.associateBy { it.uid } }
    val contentById = remember(state.contentList) { state.contentList.associateBy { it.id } }
    val statusCounts = remember(state.orders) {
        mapOf(
            "pending" to state.orders.count { it.status == "pending" },
            "approved" to state.orders.count { it.status == "approved" },
            "declined" to state.orders.count { it.status == "declined" },
            "cancelled" to state.orders.count { it.status == "cancelled" }
        )
    }

    val filtered = remember(state.orders, usersById, statusFilter, roleFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        state.orders.filter { o ->
            val matchStatus = if (statusFilter == "all") true else o.status == statusFilter
            val userRole = usersById[o.userId]?.role?.ifBlank { o.userRole } ?: o.userRole
            val matchRole = roleFilter == "all" || userRole == roleFilter || o.userRole == roleFilter
            val matchPlaySub = o.playSub?.entries?.any { (k, v) ->
                k.lowercase().contains(q) || (v?.toString()?.lowercase()?.contains(q) == true)
            } == true
            val matchQ = q.isEmpty() ||
                o.userName.lowercase().contains(q) ||
                o.userEmail.lowercase().contains(q) ||
                o.trxId.orEmpty().lowercase().contains(q) ||
                o.senderBank.orEmpty().lowercase().contains(q) ||
                o.id.lowercase().contains(q) ||
                matchPlaySub
            matchStatus && matchRole && matchQ
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "orders_header") {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search ID, name, email, Trx ID, bank...", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = MovizColors.TextMuted)
                            }
                        }
                    } else null,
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

                // Status filter chips with live counts
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "pending" to "Pending (${statusCounts["pending"] ?: 0})",
                        "approved" to "Approved (${statusCounts["approved"] ?: 0})",
                        "declined" to "Declined (${statusCounts["declined"] ?: 0})",
                        "cancelled" to "Cancelled (${statusCounts["cancelled"] ?: 0})",
                        "all" to "All (${state.orders.size})"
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
            items(filtered, key = { "${it.userId}_${it.id}" }, contentType = { "order_card" }) { order ->
                val linkedUser = usersById[order.userId]
                val userPhone = linkedUser?.phone?.takeIf { it.isNotBlank() }.orEmpty()
                val displayContact = userPhone.ifBlank { order.userEmail.ifBlank { order.userId } }
                val isOrderBusy = order.id in state.processingOrderIds

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MovizColors.BgSurface,
                    border = BorderStroke(
                        1.dp,
                        if (order.status == "pending") MovizColors.Amber.copy(alpha = 0.35f) else MovizColors.Border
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
                                val shortOrderId = if (order.id.startsWith("GP_")) order.id else order.id.takeLast(6)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = order.userName.ifBlank { order.userEmail.ifBlank { order.userId } },
                                        color = MovizColors.TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        text = "$displayContact • #$shortOrderId • ${order.userRole.uppercase()}",
                                        color = MovizColors.TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    StatusBadge(text = order.status.uppercase(), color = statusColor(order.status))
                                    if (!order.isPlayOrder) {
                                        IconButton(onClick = { editingOrder = order }, enabled = !isOrderBusy, modifier = Modifier.size(30.dp)) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit Order", tint = MovizColors.TextSecondary, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    LoadingIconButton(
                                        onClick = { deletingOrder = order },
                                        isLoading = isOrderBusy,
                                        spinnerSize = 14.dp,
                                        spinnerColor = MovizColors.Red,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Order", tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            if (order.isPlayOrder && !order.playSub.isNullOrEmpty()) {
                                val playStateRaw = (order.playSub["st"] ?: order.playSub["state"])?.toString()
                                val playActive = (order.playSub["act"] as? Boolean) ?: (order.playSub["active"] as? Boolean) ?: false
                                val isPlayTest = (order.playSub["tst"] as? Boolean) == true || (order.playSub["isTestPurchase"] as? Boolean) == true
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusBadge(
                                        text = ChunkCodec.formatPlayStateShort(playStateRaw),
                                        color = if (playActive) MovizColors.Emerald else MovizColors.TextMuted
                                    )
                                    if (isPlayTest) {
                                        StatusBadge(text = "TEST", color = MovizColors.Amber)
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
                                            text = ChunkCodec.formatLocalDateTime(order.createdAt),
                                            color = MovizColors.TextMuted,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                                if (order.isPlayOrder && order.amount == 0.0) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MovizColors.Sky.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, MovizColors.Sky.copy(alpha = 0.3f))
                                    ) {
                                        Text(
                                            text = "Google Play",
                                            color = MovizColors.Sky,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MovizColors.Emerald.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.3f))
                                    ) {
                                        Text(
                                            text = "Rs ${order.amount.roundToInt()}",
                                            color = MovizColors.Emerald,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 14.sp,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }

                            if (order.items.isNotEmpty()) {
                                val itemLabels = order.items.map { item ->
                                    val resolved = item.title.ifBlank {
                                        contentById[item.contentId]?.title ?: item.contentId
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
                                order.senderBank?.takeIf { it.isNotBlank() }?.let { "Bank: $it" },
                                order.trxId?.takeIf { it.isNotBlank() }?.let { "Trx: $it" }
                            )
                            if (metaParts.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MovizColors.BgElevated,
                                    border = BorderStroke(1.dp, MovizColors.Border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = metaParts.joinToString(" • "),
                                        color = MovizColors.TextSecondary,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            if (order.hasScreenshot || userPhone.isNotBlank()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (order.hasScreenshot) {
                                        OutlinedButton(
                                            onClick = { previewScreenshotOrder = order },
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Sky)
                                            Text(" Receipt", fontSize = 11.sp, color = MovizColors.Sky)
                                        }
                                    }
                                    if (userPhone.isNotBlank()) {
                                        OutlinedButton(
                                            onClick = {
                                                val digits = ChunkCodec.standardizePhone(userPhone).replace(Regex("[^0-9]"), "")
                                                val msg = ChunkCodec.buildOrderWhatsAppMessage(order, state.appSettings)
                                                val waUrl = "https://wa.me/$digits?text=${ChunkCodec.urlEncode(msg)}"
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)))
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.45f)),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Emerald)
                                            Text(" WhatsApp", fontSize = 11.sp, color = MovizColors.Emerald)
                                        }
                                    }
                                }
                            }

                            if (order.status == "pending" && !order.isPlayOrder) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    LoadingButton(
                                        onClick = { approvingOrder = order },
                                        isLoading = isOrderBusy,
                                        loadingText = "Working...",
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
                                    LoadingOutlinedButton(
                                        onClick = { onDeclineOrderRich(order) {} },
                                        isLoading = isOrderBusy,
                                        loadingText = "Declining...",
                                        border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f)),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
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

    // Order Details Modal
    selectedOrder?.let { target ->
        val linkedUser = usersById[target.userId]
        val userPhone = linkedUser?.phone.orEmpty()
        val userExpiry = linkedUser?.expiryDate.orEmpty()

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
                            Text("Review payment proofs & order details", color = MovizColors.TextSecondary, fontSize = 11.sp)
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
                                    Text(if (target.isPlayOrder && target.amount == 0.0) "BILLING" else "AMOUNT", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    if (target.isPlayOrder && target.amount == 0.0) {
                                        Text("Google Play", color = MovizColors.Sky, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                                    } else {
                                        Text("Rs ${target.amount.roundToInt()}", color = MovizColors.Emerald, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                                    }
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("TYPE", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text(if (target.isPlayOrder) "GOOGLE PLAY" else target.type.uppercase(), color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("CREATED", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        ChunkCodec.formatLocalDateTime(target.createdAt, fallback = "N/A"),
                                        color = MovizColors.TextSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }

                    if (target.isPlayOrder && !target.playSub.isNullOrEmpty()) {
                        val playSub = target.playSub
                        val playStateRaw = (playSub["st"] ?: playSub["state"])?.toString()
                        val playActive = (playSub["act"] as? Boolean) ?: (playSub["active"] as? Boolean) ?: false
                        val isPlayTest = (playSub["tst"] as? Boolean) == true || (playSub["isTestPurchase"] as? Boolean) == true
                        val keyLabels = remember {
                            mapOf(
                                "oid" to "Order ID",
                                "orderId" to "Order ID",
                                "loid" to "Latest Order ID",
                                "latestOrderId" to "Latest Order ID",
                                "pid" to "Product ID",
                                "productId" to "Product ID",
                                "bpid" to "Base Plan ID",
                                "basePlanId" to "Base Plan ID",
                                "plid" to "Plan ID",
                                "planId" to "Plan ID",
                                "st" to "State",
                                "state" to "State",
                                "act" to "Active",
                                "active" to "Active",
                                "ar" to "Auto Renew",
                                "autoRenew" to "Auto Renew",
                                "exp" to "Expiry Time",
                                "expiryTime" to "Expiry Time",
                                "cr" to "Created At",
                                "createdAt" to "Created At",
                                "u" to "Updated At",
                                "updatedAt" to "Updated At",
                                "tst" to "Test Purchase",
                                "isTestPurchase" to "Test Purchase",
                                "th" to "Token Hash",
                                "tokenHash" to "Token Hash"
                            )
                        }
                        val preferredOrder = remember {
                            listOf(
                                "oid", "orderId",
                                "loid", "latestOrderId",
                                "pid", "productId",
                                "bpid", "basePlanId",
                                "plid", "planId",
                                "st", "state",
                                "act", "active",
                                "ar", "autoRenew",
                                "exp", "expiryTime",
                                "cr", "createdAt",
                                "u", "updatedAt",
                                "tst", "isTestPurchase",
                                "th", "tokenHash"
                            )
                        }
                        val orderedKeys = remember(playSub) {
                            preferredOrder.filter { playSub.containsKey(it) && playSub[it] != null } +
                                playSub.keys.filter { it !in preferredOrder && playSub[it] != null }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MovizColors.BgElevated,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("GOOGLE PLAY SUBSCRIPTION (playSub)", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusBadge(
                                            text = ChunkCodec.formatPlayStateShort(playStateRaw),
                                            color = if (playActive) MovizColors.Emerald else MovizColors.TextMuted
                                        )
                                        if (isPlayTest) {
                                            StatusBadge(text = "TEST", color = MovizColors.Amber)
                                        }
                                    }
                                }
                                orderedKeys.forEach { key ->
                                    val rawVal = playSub[key]
                                    val formattedVal = when {
                                        rawVal is Boolean -> if (rawVal) "Yes (true)" else "No (false)"
                                        key in setOf("exp", "expiryTime", "cr", "createdAt", "u", "updatedAt") && rawVal is String -> {
                                            val local = ChunkCodec.formatLocalDateTime(rawVal, fallback = rawVal)
                                            if (local != rawVal) "$local ($rawVal)" else rawVal
                                        }
                                        else -> rawVal?.toString().orEmpty()
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MovizColors.BgSurface,
                                        border = BorderStroke(1.dp, MovizColors.Border),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = keyLabels[key] ?: key,
                                                    color = MovizColors.TextMuted,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = MovizColors.BgElevated
                                                ) {
                                                    Text(
                                                        text = key,
                                                        color = MovizColors.Sky,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 10.sp,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = formattedVal,
                                                color = MovizColors.TextPrimary,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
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
                                target.senderBank?.takeIf { it.isNotBlank() }?.let {
                                    StatusBadge(text = it, color = MovizColors.Emerald)
                                }
                            }
                            Text("Sender Bank: ${target.senderBank?.ifBlank { null } ?: "N/A"}", color = MovizColors.TextPrimary, fontSize = 12.sp)
                            Text("Transaction ID / TID: ${target.trxId?.ifBlank { null } ?: "N/A"}", color = MovizColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp)

                            if (target.hasScreenshot) {
                                HorizontalDivider(color = MovizColors.Border)
                                Text("Payment Receipt Screenshot (Tap to zoom)", color = MovizColors.TextMuted, fontSize = 10.sp)
                                OrderReceiptImageBox(
                                    order = target,
                                    bitmapCache = receiptBitmapCache,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.Black.copy(alpha = 0.4f))
                                        .clickable { previewScreenshotOrder = target }
                                )
                            }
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
                                        contentById[item.contentId]?.title ?: item.contentId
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

                    if (!target.isPlayOrder) {
                    // Active Payment Accounts (Unified from Web)
                    val activeBanks = remember(state.appSettings) { ChunkCodec.effectiveBankAccounts(state.appSettings) }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MovizColors.BgElevated,
                        border = BorderStroke(1.dp, MovizColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("PAYMENT ACCOUNTS", color = MovizColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            activeBanks.forEach { bank ->
                                val num = ChunkCodec.effectiveBankNumber(bank, state.appSettings)
                                val title = ChunkCodec.effectiveBankTitle(bank, state.appSettings)
                                val lbl = if (ChunkCodec.isIbanNumber(num)) "IBAN" else "Acct"
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${bank.name} ($lbl) • $title", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                        Text(num, color = MovizColors.Emerald, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    IconButton(
                                        onClick = {
                                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cb.setPrimaryClip(ClipData.newPlainText(bank.name, num))
                                            Toast.makeText(context, "Copied ${bank.name}: $num", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy Account", tint = MovizColors.Emerald, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }
                    }
                    }

                    // Modal Footer Actions
                    HorizontalDivider(color = MovizColors.Border)
                    if (target.status == "pending" && !target.isPlayOrder) {
                        val isTargetBusy = target.id in state.processingOrderIds
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LoadingOutlinedButton(
                                onClick = {
                                    onDeclineOrderRich(target) { ok ->
                                        if (ok) selectedOrder = null
                                    }
                                },
                                isLoading = isTargetBusy,
                                loadingText = "Declining...",
                                border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Decline", color = MovizColors.Red, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            LoadingButton(
                                onClick = {
                                    approvingOrder = target
                                    selectedOrder = null
                                },
                                isLoading = isTargetBusy,
                                loadingText = "Working...",
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Approve", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (target.isPlayOrder) Arrangement.End else Arrangement.SpaceBetween
                        ) {
                            if (!target.isPlayOrder) {
                                OutlinedButton(onClick = {
                                    editingOrder = target
                                    selectedOrder = null
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Text(" Edit Order", fontSize = 12.sp)
                                }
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
        val matchingUsers = state.users.filter { u ->
            u.uid == target.userId ||
                (!target.userEmail.isBlank() && !target.userEmail.endsWith("@moviznow.com") && u.email.equals(target.userEmail, ignoreCase = true))
        }
        val primaryUser = usersById[target.userId] ?: matchingUsers.firstOrNull()
        val bestExistingExpiry = matchingUsers
            .mapNotNull { it.expiryDate?.takeIf { exp -> exp.isNotBlank() && exp != "null" && (exp == "Lifetime" || !ChunkCodec.isUserExpired(exp)) } }
            .maxByOrNull { exp -> if (exp == "Lifetime") "9999-12-31" else ChunkCodec.getExpiryDateInputValue(exp) }
            ?: primaryUser?.expiryDate

        val defaultExpiryInput = remember(target.id, bestExistingExpiry) {
            ChunkCodec.getExpiryDateInputValue(
                if (target.type == "membership") ChunkCodec.extendExpiryIso(bestExistingExpiry, target.months)
                else bestExistingExpiry
            )
        }
        var phoneOverride by remember(target.id) { mutableStateOf(primaryUser?.phone.orEmpty()) }
        var approvalStatus by remember(target.id) { mutableStateOf("active") }
        var expiryOverride by remember(target.id, defaultExpiryInput) {
            mutableStateOf(defaultExpiryInput)
        }
        val isApproving = target.id in state.processingOrderIds
        SelectableAlertDialog(
            onDismissRequest = { if (!isApproving) approvingOrder = null },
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
                            role = primaryUser?.role ?: "vip"
                        )
                    }
                }
            },
            confirmButton = {
                LoadingButton(
                    onClick = {
                        // Only pass an explicit expiryOverride when admin manually modified the date in the dialog;
                        // otherwise let AdminRepository extend directly from the freshest Firestore user expiryDate!
                        val explicitExpiryOverride = if (expiryOverride != defaultExpiryInput) {
                            ChunkCodec.normalizeExpiryForSave(expiryOverride)
                        } else null
                        onApproveOrderRich(target, phoneOverride.ifBlank { null }, explicitExpiryOverride) { ok ->
                            if (ok) approvingOrder = null
                        }
                    },
                    isLoading = isApproving,
                    loadingText = "Approving...",
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Approve & Activate", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { approvingOrder = null }, enabled = !isApproving) { Text("Cancel") } }
        )
    }

    editingOrder?.let { target ->
        var amount by remember(target.id) { mutableStateOf(target.amount.roundToInt().toString()) }
        var trxId by remember(target.id) { mutableStateOf(target.trxId.orEmpty()) }
        var senderBank by remember(target.id) { mutableStateOf(target.senderBank.orEmpty()) }
        var months by remember(target.id) { mutableStateOf(target.months.toString()) }
        var st by remember(target.id) { mutableStateOf(target.status) }
        val isEditingBusy = target.id in state.processingOrderIds

        SelectableAlertDialog(
            onDismissRequest = { if (!isEditingBusy) editingOrder = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Edit Order #${target.id.takeLast(6)}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount (Rs)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = months, onValueChange = { months = it }, label = { Text("Months") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = senderBank, onValueChange = { senderBank = it }, label = { Text("Sender Bank") }, singleLine = true)
                    OutlinedTextField(value = trxId, onValueChange = { trxId = it }, label = { Text("Trx ID") }, singleLine = true)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("pending", "approved", "declined", "cancelled").forEach { s ->
                            FilterChip(selected = st == s, onClick = { st = s }, label = { Text(s.uppercase(), fontSize = 10.sp) })
                        }
                    }
                }
            },
            confirmButton = {
                LoadingButton(
                    onClick = {
                        onEditOrderRich(
                            target,
                            amount.toDoubleOrNull() ?: target.amount,
                            trxId.ifBlank { null },
                            senderBank.ifBlank { null },
                            months.toIntOrNull() ?: target.months,
                            st
                        ) { ok ->
                            if (ok) editingOrder = null
                        }
                    },
                    isLoading = isEditingBusy,
                    loadingText = "Saving...",
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editingOrder = null }, enabled = !isEditingBusy) { Text("Cancel") } }
        )
    }

    deletingOrder?.let { target ->
        val isDeletingBusy = target.id in state.processingOrderIds
        SelectableAlertDialog(
            onDismissRequest = { if (!isDeletingBusy) deletingOrder = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Delete Order?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                val displayOid = if (target.id.startsWith("GP_")) target.id else target.id.takeLast(6)
                Text("Remove order #$displayOid (${target.userName})?", color = MovizColors.TextSecondary)
            },
            confirmButton = {
                LoadingButton(
                    onClick = {
                        onDeleteOrderRich(target) { ok ->
                            if (ok) deletingOrder = null
                        }
                    },
                    isLoading = isDeletingBusy,
                    loadingText = "Deleting...",
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingOrder = null }, enabled = !isDeletingBusy) { Text("Cancel") } }
        )
    }

    previewScreenshotOrder?.let { order ->
        SelectableDialog(onDismissRequest = { previewScreenshotOrder = null }) {
            Surface(shape = RoundedCornerShape(16.dp), color = MovizColors.BgSurface) {
                Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.End) {
                    IconButton(onClick = { previewScreenshotOrder = null }) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = MovizColors.TextPrimary)
                    }
                    OrderReceiptImageBox(
                        order = order,
                        bitmapCache = receiptBitmapCache,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.4f))
                    )
                }
            }
        }
    }
}

@Composable
private fun OrderReceiptImageBox(
    order: OrderRecord,
    bitmapCache: MutableMap<String, Bitmap>,
    modifier: Modifier = Modifier
) {
    val legacyUrl = order.paymentScreenshotUrl
    val cachedBitmap = bitmapCache[order.id]
    val dataUriBitmap = remember(legacyUrl) { decodeReceiptDataUriBitmap(legacyUrl) }
    var isLoading by remember(order.id) { mutableStateOf(false) }
    var loadError by remember(order.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(order.id, order.scrnsht, legacyUrl) {
        if (bitmapCache[order.id] == null && dataUriBitmap == null && legacyUrl.isNullOrBlank() && order.scrnsht.equals("yes", ignoreCase = true)) {
            isLoading = true
            loadError = null
            val bmpRes = withContext(Dispatchers.IO) {
                runCatching {
                    val token = MovizNowFirebase.auth.currentUser?.getIdToken(false)?.await()?.token.orEmpty()
                    if (token.isBlank()) throw Exception("Not signed in")
                    val bytes = ApiClient.fetchOrderScreenshotBytes(order.id, token).getOrThrow()
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: throw Exception("Invalid image")
                }
            }
            bmpRes.onSuccess { bmp ->
                bitmapCache[order.id] = bmp
            }.onFailure { err ->
                loadError = err.message ?: "Failed to load receipt"
            }
            isLoading = false
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        val displayBmp = cachedBitmap ?: dataUriBitmap
        when {
            displayBmp != null -> {
                Image(
                    bitmap = displayBmp.asImageBitmap(),
                    contentDescription = "Payment Receipt",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            !legacyUrl.isNullOrBlank() -> {
                AsyncImage(
                    model = legacyUrl,
                    contentDescription = "Payment Receipt",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            isLoading -> {
                CircularProgressIndicator(color = MovizColors.Sky, modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
            }
            else -> {
                Text(loadError ?: "Receipt unavailable", color = MovizColors.TextMuted, fontSize = 12.sp)
            }
        }
    }
}
