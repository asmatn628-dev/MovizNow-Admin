package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.TrendingUp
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.IncomeRecord
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.roleLabel
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AnalyticsAndIncomeScreen(
    state: AdminUiState,
    onAddIncome: (Double, String, String, String) -> Unit,
    onDeleteIncome: (String) -> Unit
) {
    val isOwner = state.currentAdmin?.role == "owner"
    val hidden = state.appSettings.hiddenAdminTabs
    val showAnalytics = isOwner || !hidden.contains("Analytics")
    val showIncome = isOwner || !hidden.contains("Income")

    val tabs = remember(showAnalytics, showIncome) {
        buildList {
            if (showAnalytics) add("analytics" to "Analytics")
            if (showIncome) add("income" to "Income / Earnings")
        }.ifEmpty { listOf("analytics" to "Analytics") }
    }

    var selectedTab by remember(tabs.size) { mutableIntStateOf(0) }
    val activeKey = tabs.getOrNull(selectedTab)?.first ?: "analytics"

    var isAddDialogOpen by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<IncomeRecord?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (tabs.size > 1) {
            TabRow(
                selectedTabIndex = selectedTab.coerceIn(0, tabs.lastIndex),
                containerColor = MovizColors.BgSurface,
                contentColor = MovizColors.Emerald,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab.coerceIn(0, tabs.lastIndex)]),
                        color = MovizColors.Emerald
                    )
                }
            ) {
                tabs.forEachIndexed { idx, (_, label) ->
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
        }

        if (activeKey == "analytics") {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Analytics Dashboard", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("Track usage, content popularity, and user engagement.", color = MovizColors.TextSecondary, fontSize = 12.sp)
                    }
                }

                item {
                    Text(
                        "Most Clicked Content",
                        color = MovizColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                if (state.topClickedContent.isEmpty()) {
                    item {
                        EmptyBox("No content click data available.")
                    }
                } else {
                    itemsIndexed(state.topClickedContent, key = { idx, item -> "clk_${idx}_${item.title}" }) { idx, stat ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MovizColors.BgSurface,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    color = MovizColors.TextMuted,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    modifier = Modifier.width(24.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stat.title,
                                        color = MovizColors.TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "ID: ${stat.id}",
                                        color = MovizColors.TextMuted,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                StatusBadge(
                                    text = "${stat.clicks} click${if (stat.clicks != 1) "s" else ""}",
                                    color = MovizColors.Emerald
                                )
                            }
                        }
                    }
                }

                item {
                    Text(
                        "Most Active Users (Lifetime Sessions)",
                        color = MovizColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }

                if (state.topUsersBySessions.isEmpty()) {
                    item { EmptyBox("No user session data available.") }
                } else {
                    itemsIndexed(state.topUsersBySessions, key = { _, u -> "sess_${u.uid}" }) { idx, user ->
                        RankedUserAnalyticsCard(
                            rank = idx + 1,
                            user = user,
                            metricText = "${user.sessionsCount} sessions",
                            metricColor = MovizColors.Sky
                        )
                    }
                }

                item {
                    Text(
                        "Most Active Users (Lifetime Time Spent)",
                        color = MovizColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }

                if (state.topUsersByTime.isEmpty()) {
                    item { EmptyBox("No user time data available.") }
                } else {
                    itemsIndexed(state.topUsersByTime, key = { _, u -> "time_${u.uid}" }) { idx, user ->
                        val mins = user.timeSpent / 60L
                        val secs = user.timeSpent % 60L
                        RankedUserAnalyticsCard(
                            rank = idx + 1,
                            user = user,
                            metricText = "${mins}m ${secs}s",
                            metricColor = MovizColors.Purple
                        )
                    }
                }
            }
        } else {
            val nowCal = remember { Calendar.getInstance() }
            val currentMonth = nowCal.get(Calendar.MONTH)
            val currentYear = nowCal.get(Calendar.YEAR)

            val totalIncome = remember(state.incomeRecords) {
                state.incomeRecords.sumOf { it.amount }.roundToInt()
            }
            val thisMonthIncome = remember(state.incomeRecords) {
                state.incomeRecords.filter { rec ->
                    val parsed = parseFlexibleDate(rec.date)
                    if (parsed != null) {
                        val c = Calendar.getInstance().apply { time = parsed }
                        c.get(Calendar.MONTH) == currentMonth && c.get(Calendar.YEAR) == currentYear
                    } else false
                }.sumOf { it.amount }.roundToInt()
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Income / Earnings",
                            color = MovizColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Button(
                            onClick = { isAddDialogOpen = true },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" Add Income", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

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
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MovizColors.Emerald.copy(alpha = 0.14f),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.AttachMoney, contentDescription = null, tint = MovizColors.Emerald)
                                    }
                                }
                                Column {
                                    Text("Total Earnings", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                    Text("Rs $totalIncome", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MovizColors.BgSurface,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MovizColors.Blue.copy(alpha = 0.14f),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.TrendingUp, contentDescription = null, tint = MovizColors.Blue)
                                    }
                                }
                                Column {
                                    Text("This Month", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                    Text("Rs $thisMonthIncome", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                }
                            }
                        }
                    }
                }

                if (state.incomeRecords.isEmpty()) {
                    item {
                        EmptyBox("No income records found.")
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
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(rec.description, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(rec.userName, color = MovizColors.Emerald, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                        Text("•", color = MovizColors.TextMuted, fontSize = 12.sp)
                                        Icon(Icons.Default.CalendarToday, contentDescription = null, tint = MovizColors.TextMuted, modifier = Modifier.size(12.dp))
                                        Text(formatDisplayDate(rec.date), color = MovizColors.TextSecondary, fontSize = 12.sp)
                                    }
                                }
                                Text("Rs ${rec.amount.roundToInt()}", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                IconButton(onClick = { deleteCandidate = rec }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (isAddDialogOpen) {
        val todayStr = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
        var amount by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var user by remember { mutableStateOf("") }
        var dateInput by remember { mutableStateOf(todayStr) }

        AlertDialog(
            onDismissRequest = { isAddDialogOpen = false },
            containerColor = MovizColors.BgSurface,
            title = { Text("Add Income Record", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        label = { Text("Amount (Rs)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = user,
                        onValueChange = { user = it },
                        label = { Text("User / Source Name (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Description") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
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
                Button(
                    onClick = {
                        val amt = amount.toDoubleOrNull() ?: return@Button
                        if (desc.isNotBlank()) {
                            val finalIso = normalizeDateInputToIso(dateInput.trim())
                            onAddIncome(amt, desc.trim(), user.trim(), finalIso)
                            isAddDialogOpen = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Save Record", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { isAddDialogOpen = false }) { Text("Cancel") }
            }
        )
    }

    deleteCandidate?.let { rec ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Delete Income Record", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Are you sure you want to delete \"${rec.description}\" (Rs ${rec.amount.roundToInt()})? This action cannot be undone.",
                    color = MovizColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteIncome(rec.id)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun RankedUserAnalyticsCard(
    rank: Int,
    user: UserProfile,
    metricText: String,
    metricColor: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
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
                text = "$rank",
                color = MovizColors.TextMuted,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                modifier = Modifier.width(22.dp)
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
                Surface(shape = CircleShape, color = MovizColors.BgElevated, modifier = Modifier.size(34.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = (user.email.firstOrNull() ?: user.effectiveName.firstOrNull() ?: '?').uppercase(),
                            color = MovizColors.TextSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.effectiveName,
                    color = MovizColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${user.email.ifBlank { user.phone.orEmpty() }} • ${roleLabel(user.role)}",
                    color = MovizColors.TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StatusBadge(text = metricText, color = metricColor)
        }
    }
}

@Composable
private fun EmptyBox(message: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MovizColors.BgSurface,
        border = BorderStroke(1.dp, MovizColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            color = MovizColors.TextMuted,
            fontSize = 13.sp,
            modifier = Modifier.padding(16.dp)
        )
    }
}

private fun parseFlexibleDate(raw: String): Date? {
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
            val fmt = SimpleDateFormat(pat, Locale.US)
            return fmt.parse(raw)
        } catch (_: Exception) {
        }
    }
    return try {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(raw.take(10))
    } catch (_: Exception) {
        null
    }
}

private fun formatDisplayDate(raw: String): String {
    val d = parseFlexibleDate(raw) ?: return raw.take(10)
    return SimpleDateFormat("MMM dd, yyyy", Locale.US).format(d)
}

private fun normalizeDateInputToIso(input: String): String {
    if (Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(input)) {
        return "${input}T12:00:00.000Z"
    }
    val parsed = parseFlexibleDate(input)
    return if (parsed != null) {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).format(parsed)
    } else {
        ChunkCodec.getNowUtcIso()
    }
}
