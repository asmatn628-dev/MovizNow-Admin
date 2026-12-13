package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.ui.components.LoadingButton
import com.moviznow.admin.ui.components.LoadingIconButton
import com.moviznow.admin.ui.components.SelectableAlertDialog
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AnalyticsAndIncomeScreen(
    state: AdminUiState,
    onAddIncome: (Double, String, String, String) -> Unit,
    onDeleteIncome: (String) -> Unit,
    onRefreshAnalytics: (() -> Unit)? = null
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var isAddDialogOpen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onRefreshAnalytics?.invoke()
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
            listOf("Analytics", "Income Ledger").forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = {
                        Text(
                            label,
                            fontSize = 13.sp,
                            fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Normal,
                            color = if (selectedTab == idx) MovizColors.Emerald else MovizColors.TextSecondary
                        )
                    }
                )
            }
        }

        if (selectedTab == 0) {
            val topSessions = remember(state.topUsersBySessions) {
                state.topUsersBySessions.filter { it.sessionsCount > 0 }
            }
            val topTime = remember(state.topUsersByTime) {
                state.topUsersByTime.filter { it.totalTimeSpent > 0L }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text("Most Clicked Content", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                if (state.topClickedContent.isEmpty()) {
                    item {
                        Text("No click analytics recorded yet.", color = MovizColors.TextMuted, fontSize = 12.sp)
                    }
                } else {
                    itemsIndexed(state.topClickedContent, key = { idx, s -> "clk_${idx}_${s.title}" }) { idx, stat ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.BgSurface,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "#${idx + 1}",
                                    color = if (idx < 3) MovizColors.Emerald else MovizColors.TextMuted,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(stat.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        buildString {
                                            append("ID: ${stat.id}")
                                            append(" • Web: ${stat.webClicks} • Android: ${stat.androidClicks}")
                                            if (stat.linkOpens > 0) append(" • ${stat.linkOpens} link open${if (stat.linkOpens == 1) "" else "s"}")
                                        },
                                        color = MovizColors.TextMuted,
                                        fontSize = 11.sp
                                    )
                                }
                                StatusBadge(text = "${stat.clicks} clicks", color = MovizColors.Emerald)
                            }
                        }
                    }
                }

                item {
                    Text(
                        "Most Opened Links",
                        color = MovizColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                if (state.topOpenedLinks.isEmpty()) {
                    item {
                        Text("No link open analytics recorded yet.", color = MovizColors.TextMuted, fontSize = 12.sp)
                    }
                } else {
                    itemsIndexed(state.topOpenedLinks, key = { idx, s -> "lnk_${idx}_${s.key}" }) { idx, linkStat ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.BgSurface,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "#${idx + 1}",
                                    color = if (idx < 3) MovizColors.Sky else MovizColors.TextMuted,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        linkStat.linkName,
                                        color = MovizColors.TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        buildString {
                                            append(linkStat.contentTitle)
                                            if (linkStat.contentId.isNotBlank() && linkStat.contentId != "unknown") {
                                                append(" • ID: ${linkStat.contentId}")
                                            }
                                            append(" • Web: ${linkStat.webOpens} • Android: ${linkStat.androidOpens}")
                                        },
                                        color = MovizColors.TextMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                StatusBadge(text = "${linkStat.opens} opens", color = MovizColors.Sky)
                            }
                        }
                    }
                }

                item {
                    Text(
                        "Most Active Users (Lifetime Sessions)",
                        color = MovizColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                if (topSessions.isEmpty()) {
                    item {
                        Text("No user session data available.", color = MovizColors.TextMuted, fontSize = 12.sp)
                    }
                } else {
                    itemsIndexed(topSessions, key = { _, u -> "sess_${u.uid}" }) { idx, user ->
                        AnalyticsUserRow(
                            rank = idx + 1,
                            user = user,
                            badgeText = "${user.sessionsCount} sessions",
                            badgeColor = MovizColors.Sky
                        )
                    }
                }

                item {
                    Text(
                        "Most Active Users (Watch Time)",
                        color = MovizColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                if (topTime.isEmpty()) {
                    item {
                        Text("No user time data available.", color = MovizColors.TextMuted, fontSize = 12.sp)
                    }
                } else {
                    itemsIndexed(topTime, key = { _, u -> "time_${u.uid}" }) { idx, user ->
                        AnalyticsUserRow(
                            rank = idx + 1,
                            user = user,
                            badgeText = ChunkCodec.formatTimeSpent(user.totalTimeSpent),
                            badgeColor = MovizColors.Purple,
                            extraSubtitle = "Web: ${ChunkCodec.formatTimeSpent(user.timeSpent)} • Android: ${ChunkCodec.formatTimeSpent(user.androidTimeSpent)}"
                        )
                    }
                }
            }
        } else {
            val totalIncome = state.incomeRecords.sumOf { it.amount }.roundToInt()
            val thisMonthIncome = remember(state.incomeRecords) {
                val nowMs = System.currentTimeMillis()
                state.incomeRecords
                    .filter { ChunkCodec.isSameLocalMonth(it.date, nowMs) }
                    .sumOf { it.amount }
                    .roundToInt()
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MovizColors.BgSurface,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("Total Earnings", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                Text("Rs $totalIncome", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MovizColors.BgSurface,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("This Month", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                Text("Rs $thisMonthIncome", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = { isAddDialogOpen = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Add Income Entry", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }

                if (state.incomeRecords.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No income records found.", color = MovizColors.TextMuted, fontSize = 13.sp)
                        }
                    }
                } else {
                    items(state.incomeRecords, key = { it.id }) { rec ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MovizColors.BgSurface,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rec.description, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text("${rec.userName} • ${ChunkCodec.formatLocalDate(rec.date, rec.date.take(10))}", color = MovizColors.TextSecondary, fontSize = 12.sp)
                                }
                                Text("Rs ${rec.amount.roundToInt()}", color = MovizColors.Emerald, fontWeight = FontWeight.Bold)
                                LoadingIconButton(
                                    onClick = { onDeleteIncome(rec.id) },
                                    isLoading = "del_income_${rec.id}" in state.busyActionKeys,
                                    spinnerColor = MovizColors.Red
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (isAddDialogOpen) {
        val defaultDate = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
        var amount by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var user by remember { mutableStateOf("") }
        var dateInput by remember { mutableStateOf(defaultDate) }

        SelectableAlertDialog(
            onDismissRequest = { isAddDialogOpen = false },
            containerColor = MovizColors.BgSurface,
            title = { Text("Add Income Record", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        label = { Text("Amount (Rs)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("User / Source Name (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = dateInput,
                        onValueChange = { dateInput = it },
                        label = { Text("Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                LoadingButton(
                    onClick = {
                        val amt = amount.toDoubleOrNull() ?: return@LoadingButton
                        if (desc.isNotBlank()) {
                            val trimmedDate = dateInput.trim()
                            val isoDate = if (Regex("""^\d{4}-\d{2}-\d{2}$""").matches(trimmedDate)) {
                                "${trimmedDate}T12:00:00.000Z"
                            } else {
                                ChunkCodec.getNowUtcIso()
                            }
                            onAddIncome(amt, desc.trim(), user.trim().ifBlank { "Anonymous" }, isoDate)
                            isAddDialogOpen = false
                        }
                    },
                    isLoading = "add_income" in state.busyActionKeys,
                    loadingText = "Saving...",
                    enabled = amount.toDoubleOrNull() != null && desc.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(
                    onClick = { isAddDialogOpen = false },
                    enabled = "add_income" !in state.busyActionKeys
                ) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AnalyticsUserRow(
    rank: Int,
    user: UserProfile,
    badgeText: String,
    badgeColor: Color,
    extraSubtitle: String? = null
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MovizColors.BgSurface,
        border = BorderStroke(1.dp, MovizColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "#$rank",
                color = if (rank <= 3) badgeColor else MovizColors.TextMuted,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp
            )
            if (!user.photoURL.isNullOrBlank()) {
                AsyncImage(
                    model = user.photoURL,
                    contentDescription = user.effectiveName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MovizColors.BgElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        user.effectiveName.firstOrNull()?.uppercase() ?: "U",
                        color = MovizColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(user.effectiveName, color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${user.email.ifBlank { user.phone ?: user.uid }} • ${user.role.replace("_", " ").uppercase()}",
                    color = MovizColors.TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!extraSubtitle.isNullOrBlank()) {
                    Text(
                        extraSubtitle,
                        color = MovizColors.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            StatusBadge(text = badgeText, color = badgeColor)
        }
    }
}
