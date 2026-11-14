package com.moviznow.admin.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moviznow.admin.ui.components.MovizCard
import com.moviznow.admin.ui.components.MovizEmptyState
import com.moviznow.admin.ui.components.MovizFilterChip
import com.moviznow.admin.ui.components.MovizSectionHeader
import com.moviznow.admin.ui.components.MovizStatCard
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.formatDurationSeconds
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@Composable
fun AnalyticsScreen(state: AdminUiState) {
    var period by remember { mutableStateOf("all") } // all | today | 7d | 30d

    val nowMs = System.currentTimeMillis()
    val cutoffMs = when (period) {
        "today" -> nowMs - 24L * 3600L * 1000L
        "7d" -> nowMs - 7L * 24L * 3600L * 1000L
        "30d" -> nowMs - 30L * 24L * 3600L * 1000L
        else -> 0L
    }

    val filteredUsers = remember(state.users, period) {
        if (cutoffMs == 0L) state.users
        else state.users.filter { u ->
            val ms = parseIsoMillis(u.lastActive) ?: 0L
            ms >= cutoffMs
        }
    }

    val webUsersCount = filteredUsers.count { it.web }
    val androidUsersCount = filteredUsers.count { it.isAndroidUser }
    val activeUsersCount = filteredUsers.count { it.status == "active" }
    val totalSessions = filteredUsers.sumOf { it.sessionsCount }
    val totalTimeSpent = filteredUsers.sumOf { it.timeSpent }

    val topClicked = state.topClickedContent
    val maxClicks = (topClicked.maxOfOrNull { it.clicks } ?: 1).coerceAtLeast(1)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { MovizFilterChip(period == "all", "All Time", { period = "all" }) }
                item { MovizFilterChip(period == "today", "Today (24h)", { period = "today" }, accent = MovizColors.Sky) }
                item { MovizFilterChip(period == "7d", "Last 7 Days", { period = "7d" }, accent = MovizColors.Purple) }
                item { MovizFilterChip(period == "30d", "Last 30 Days", { period = "30d" }, accent = MovizColors.Amber) }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MovizStatCard(
                        title = "Active Users",
                        value = "$activeUsersCount",
                        subtitle = "${filteredUsers.size} in period",
                        icon = Icons.Default.People,
                        accent = MovizColors.Emerald,
                        modifier = Modifier.weight(1f)
                    )
                    MovizStatCard(
                        title = "Total Sessions",
                        value = "$totalSessions",
                        subtitle = formatDurationSeconds(totalTimeSpent),
                        icon = Icons.Default.Schedule,
                        accent = MovizColors.Amber,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MovizStatCard(
                        title = "Android App Users",
                        value = "$androidUsersCount",
                        subtitle = "Mobile APK",
                        icon = Icons.Default.Android,
                        accent = MovizColors.Sky,
                        modifier = Modifier.weight(1f)
                    )
                    MovizStatCard(
                        title = "Web App Users",
                        value = "$webUsersCount",
                        subtitle = "Browser",
                        icon = Icons.Default.Language,
                        accent = MovizColors.Purple,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            MovizCard {
                MovizSectionHeader(
                    title = "Top Clicked Content",
                    subtitle = "Aggregated across all user click histories",
                    icon = Icons.Default.TrendingUp,
                    accent = MovizColors.Emerald
                )
                if (topClicked.isEmpty()) {
                    Text("No click analytics recorded yet.", color = MovizColors.TextMuted, fontSize = 12.sp)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        topClicked.forEachIndexed { idx, stat ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${idx + 1}. ${stat.title}",
                                        color = MovizColors.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatusBadge("${stat.clicks} clicks", MovizColors.Emerald)
                                }
                                LinearProgressIndicator(
                                    progress = { stat.clicks.toFloat() / maxClicks.toFloat() },
                                    color = MovizColors.Emerald,
                                    trackColor = MovizColors.BgElevated,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            MovizCard {
                MovizSectionHeader(
                    title = "Top Users by Sessions",
                    subtitle = "Most frequent visitors",
                    icon = Icons.Default.Analytics,
                    accent = MovizColors.Sky
                )
                val topSess = filteredUsers.filter { it.sessionsCount > 0 }.sortedByDescending { it.sessionsCount }.take(10)
                if (topSess.isEmpty()) {
                    Text("No session activity in this period.", color = MovizColors.TextMuted, fontSize = 12.sp)
                } else {
                    topSess.forEach { u ->
                        Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(u.effectiveName, color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text(
                                        "${if (u.isAndroidUser) "Android" else "Web"} • ${u.city ?: u.email}",
                                        color = MovizColors.TextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                StatusBadge("${u.sessionsCount} sess", MovizColors.Sky)
                            }
                        }
                    }
                }
            }
        }

        item {
            MovizCard {
                MovizSectionHeader(
                    title = "Top Users by Time Spent",
                    subtitle = "Longest cumulative watch & browse duration",
                    icon = Icons.Default.Schedule,
                    accent = MovizColors.Amber
                )
                val topTime = filteredUsers.filter { it.timeSpent > 0 }.sortedByDescending { it.timeSpent }.take(10)
                if (topTime.isEmpty()) {
                    Text("No time-spent metrics in this period.", color = MovizColors.TextMuted, fontSize = 12.sp)
                } else {
                    topTime.forEach { u ->
                        Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(u.effectiveName, color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text("${u.sessionsCount} sessions", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                }
                                StatusBadge(formatDurationSeconds(u.timeSpent), MovizColors.Amber)
                            }
                        }
                    }
                }
            }
        }

        if (filteredUsers.isEmpty()) {
            item {
                MovizEmptyState(
                    icon = Icons.Default.Analytics,
                    title = "No users active in this window",
                    subtitle = "Switch period filter above to view all-time statistics."
                )
            }
        }
    }
}

private fun parseIsoMillis(iso: String?): Long? {
    if (iso.isNullOrBlank()) return null
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd"
    )
    for (p in patterns) {
        try {
            val fmt = SimpleDateFormat(p, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
            val clean = if (p == "yyyy-MM-dd") iso.substringBefore("T") else iso
            val d = fmt.parse(clean)
            if (d != null) return d.time
        } catch (_: Exception) {
        }
    }
    return null
}
