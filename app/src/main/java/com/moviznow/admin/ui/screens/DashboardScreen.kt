package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlaylistAddCheck
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moviznow.admin.ui.components.MovizCard
import com.moviznow.admin.ui.components.MovizSectionHeader
import com.moviznow.admin.ui.components.MovizStatCard
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.formatShortDate
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminNavDestination
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.text.NumberFormat
import java.util.Locale

@Composable
fun DashboardScreen(
    state: AdminUiState,
    allowedDestinations: List<AdminNavDestination>,
    onNavigate: (AdminNavDestination) -> Unit,
    onSyncUsers: () -> Unit,
    onRunExpiryCheck: () -> Unit
) {
    val activeUsers = state.users.count { it.status == "active" }
    val expiredUsers = state.users.count { it.status == "expired" }
    val expiringSoon = state.expiringSoonUsersCount
    val moviesCount = state.contentList.count { it.type == "movie" }
    val seriesCount = state.contentList.count { it.type == "series" }
    val totalIncome = state.incomeRecords.sumOf { it.amount }
    val nf = NumberFormat.getNumberInstance(Locale.US)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.pendingChangesCount > 0) {
            item {
                MovizCard(borderColor = MovizColors.Amber.copy(alpha = 0.55f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${state.pendingChangesCount} Unsaved User Change(s)",
                                color = MovizColors.Amber,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                "Staged user edits are awaiting Firestore sync.",
                                color = MovizColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Button(
                            onClick = onSyncUsers,
                            enabled = !state.isSyncingUsers,
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Amber, contentColor = Color.Black),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(if (state.isSyncingUsers) "Syncing..." else "Sync Now", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        if (expiringSoon > 0) {
            item {
                MovizCard(borderColor = MovizColors.Amber.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = MovizColors.Amber)
                            Column {
                                Text(
                                    "$expiringSoon Membership(s) Expiring Soon",
                                    color = MovizColors.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    "Expiring within 5 days. Send reminders or extend.",
                                    color = MovizColors.TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onRunExpiryCheck,
                            border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Timer, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Notify", color = MovizColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MovizStatCard(
                        title = "Total Users",
                        value = "${state.users.size}",
                        subtitle = "$activeUsers active • $expiredUsers exp",
                        icon = Icons.Default.People,
                        accent = MovizColors.Emerald,
                        modifier = Modifier.weight(1f),
                        onClick = if (allowedDestinations.contains(AdminNavDestination.USERS)) ({ onNavigate(AdminNavDestination.USERS) }) else null
                    )
                    MovizStatCard(
                        title = "Catalog Items",
                        value = "${state.contentList.size}",
                        subtitle = "$moviesCount mov • $seriesCount ser",
                        icon = Icons.Default.Movie,
                        accent = MovizColors.Sky,
                        modifier = Modifier.weight(1f),
                        onClick = if (allowedDestinations.contains(AdminNavDestination.CONTENT)) ({ onNavigate(AdminNavDestination.CONTENT) }) else null
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MovizStatCard(
                        title = "Pending Orders",
                        value = "${state.pendingOrdersCount}",
                        subtitle = "${state.pendingRequestsCount} req • ${state.pendingReportedLinksCount} rep",
                        icon = Icons.Default.ReceiptLong,
                        accent = MovizColors.Amber,
                        modifier = Modifier.weight(1f),
                        onClick = if (allowedDestinations.contains(AdminNavDestination.ORDERS)) ({ onNavigate(AdminNavDestination.ORDERS) }) else null
                    )
                    MovizStatCard(
                        title = "Total Income",
                        value = "Rs ${nf.format(totalIncome.toLong())}",
                        subtitle = "${state.incomeRecords.size} entries",
                        icon = Icons.Default.MonetizationOn,
                        accent = MovizColors.Purple,
                        modifier = Modifier.weight(1f),
                        onClick = if (allowedDestinations.contains(AdminNavDestination.INCOME)) ({ onNavigate(AdminNavDestination.INCOME) }) else null
                    )
                }
            }
        }

        item {
            MovizCard {
                MovizSectionHeader(
                    title = "Admin Sections",
                    subtitle = "Unified navigation matching Web Admin modules",
                    icon = Icons.Default.Tv,
                    accent = MovizColors.Emerald
                )
                Spacer(modifier = Modifier.height(4.dp))
                val quickDests = allowedDestinations.filter { it != AdminNavDestination.DASHBOARD }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    quickDests.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { dest ->
                                val badgeCount = when (dest) {
                                    AdminNavDestination.ORDERS -> state.pendingOrdersCount
                                    AdminNavDestination.REQUESTS -> state.pendingRequestsCount
                                    AdminNavDestination.REPORTED_LINKS -> state.pendingReportedLinksCount
                                    AdminNavDestination.USERS -> state.pendingChangesCount
                                    AdminNavDestination.ERROR_LINKS -> state.catalogErrorLinks.size
                                    else -> 0
                                }
                                QuickSectionTile(
                                    label = dest.label,
                                    icon = dashIconFor(dest),
                                    accent = dashAccentFor(dest),
                                    badge = badgeCount,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onNavigate(dest) }
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        val recentPendingOrders = state.orders.filter { it.status == "pending" }.take(5)
        if (recentPendingOrders.isNotEmpty() && allowedDestinations.contains(AdminNavDestination.ORDERS)) {
            item {
                MovizCard {
                    MovizSectionHeader(
                        title = "Pending Orders (${state.pendingOrdersCount})",
                        subtitle = "Tap to review payment screenshots & Trx IDs",
                        icon = Icons.Default.ReceiptLong,
                        accent = MovizColors.Amber,
                        trailing = {
                            Surface(
                                onClick = { onNavigate(AdminNavDestination.ORDERS) },
                                shape = RoundedCornerShape(8.dp),
                                color = MovizColors.Amber.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    "Open All",
                                    color = MovizColors.Amber,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    )
                    recentPendingOrders.forEach { ord ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigate(AdminNavDestination.ORDERS) },
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.BgElevated
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        ord.userName.ifBlank { ord.userEmail },
                                        color = MovizColors.TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${ord.type.uppercase()} • Rs ${ord.amount.toInt()} • ${ord.trxId ?: "No Trx ID"}",
                                        color = MovizColors.TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                StatusBadge("Pending", MovizColors.Amber)
                            }
                        }
                    }
                }
            }
        }

        val recentPendingRequests = state.movieRequests.filter { it.status == "pending" }.take(5)
        if (recentPendingRequests.isNotEmpty() && allowedDestinations.contains(AdminNavDestination.REQUESTS)) {
            item {
                MovizCard {
                    MovizSectionHeader(
                        title = "Top Movie Requests (${state.pendingRequestsCount})",
                        subtitle = "Aggregated by user demand",
                        icon = Icons.Default.Movie,
                        accent = MovizColors.Pink,
                        trailing = {
                            Surface(
                                onClick = { onNavigate(AdminNavDestination.REQUESTS) },
                                shape = RoundedCornerShape(8.dp),
                                color = MovizColors.Pink.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    "Manage",
                                    color = MovizColors.Pink,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    )
                    recentPendingRequests.forEach { req ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigate(AdminNavDestination.REQUESTS) },
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.BgElevated
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(req.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text(
                                        "${req.type.uppercase()} ${req.year ?: ""} • ${formatShortDate(req.createdAt)}",
                                        color = MovizColors.TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                StatusBadge("${req.requestCount}x", statusColor(req.status))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickSectionTile(
    label: String,
    icon: ImageVector,
    accent: Color,
    badge: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MovizColors.BgElevated,
        border = BorderStroke(1.dp, MovizColors.BorderMuted)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = accent.copy(alpha = 0.16f)
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.padding(6.dp).size(16.dp))
            }
            Text(
                text = label,
                color = MovizColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (badge > 0) {
                StatusBadge("$badge", accent)
            }
        }
    }
}

private fun dashIconFor(dest: AdminNavDestination): ImageVector = when (dest) {
    AdminNavDestination.DASHBOARD -> Icons.Default.Analytics
    AdminNavDestination.ANALYTICS -> Icons.Default.Analytics
    AdminNavDestination.ORDERS -> Icons.Default.ReceiptLong
    AdminNavDestination.CONTENT -> Icons.Default.Movie
    AdminNavDestination.COLLECTIONS -> Icons.Default.CollectionsBookmark
    AdminNavDestination.USERS -> Icons.Default.People
    AdminNavDestination.USER_MANAGERS -> Icons.Default.SupervisorAccount
    AdminNavDestination.SELECTED_CONTENT -> Icons.Default.PlaylistAddCheck
    AdminNavDestination.INCOME -> Icons.Default.MonetizationOn
    AdminNavDestination.ERROR_LINKS -> Icons.Default.LinkOff
    AdminNavDestination.REPORTED_LINKS -> Icons.Default.ReportProblem
    AdminNavDestination.NOTIFICATIONS -> Icons.Default.Notifications
    AdminNavDestination.REQUESTS -> Icons.Default.Movie
    AdminNavDestination.SYNC -> Icons.Default.Sync
    AdminNavDestination.SETTINGS -> Icons.Default.Settings
}

private fun dashAccentFor(dest: AdminNavDestination): Color = when (dest) {
    AdminNavDestination.ANALYTICS -> MovizColors.Sky
    AdminNavDestination.ORDERS -> MovizColors.Amber
    AdminNavDestination.CONTENT -> MovizColors.Emerald
    AdminNavDestination.COLLECTIONS -> MovizColors.Indigo
    AdminNavDestination.USERS -> MovizColors.Emerald
    AdminNavDestination.USER_MANAGERS -> MovizColors.Cyan
    AdminNavDestination.SELECTED_CONTENT -> MovizColors.Pink
    AdminNavDestination.INCOME -> MovizColors.Purple
    AdminNavDestination.ERROR_LINKS -> MovizColors.Red
    AdminNavDestination.REPORTED_LINKS -> MovizColors.Red
    AdminNavDestination.NOTIFICATIONS -> MovizColors.Blue
    AdminNavDestination.REQUESTS -> MovizColors.Pink
    AdminNavDestination.SYNC -> MovizColors.Cyan
    AdminNavDestination.SETTINGS -> MovizColors.TextSecondary
    AdminNavDestination.DASHBOARD -> MovizColors.Emerald
}
