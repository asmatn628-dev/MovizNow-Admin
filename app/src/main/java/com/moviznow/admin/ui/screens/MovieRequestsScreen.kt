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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moviznow.admin.data.model.MovieRequestRecord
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
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.util.Locale

@Composable
fun MovieRequestsScreen(
    state: AdminUiState,
    onUpdateRequestStatus: (request: MovieRequestRecord, newStatus: String, adminComment: String?, linkedContentId: String?) -> Unit,
    onDeleteMovieRequest: (MovieRequestRecord) -> Unit
) {
    var statusFilter by remember { mutableStateOf("pending") }
    var search by remember { mutableStateOf("") }
    var linkingRequest by remember { mutableStateOf<MovieRequestRecord?>(null) }
    var rejectingRequest by remember { mutableStateOf<MovieRequestRecord?>(null) }
    var deletingRequest by remember { mutableStateOf<MovieRequestRecord?>(null) }

    val catalogById = remember(state.contentList) { state.contentList.associateBy { it.id } }

    val filtered = remember(state.movieRequests, statusFilter, search) {
        val q = search.trim().lowercase(Locale.US)
        state.movieRequests.filter { req ->
            val okStatus = statusFilter == "all" || req.status == statusFilter
            val okSearch = q.isEmpty() ||
                req.title.lowercase(Locale.US).contains(q) ||
                req.userName.lowercase(Locale.US).contains(q) ||
                req.year.orEmpty().contains(q)
            okStatus && okSearch
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            MovizCard(borderColor = MovizColors.Pink.copy(alpha = 0.35f)) {
                MovizSectionHeader(
                    title = "Movie & Series Requests (${state.movieRequests.size})",
                    subtitle = "Aggregated by title & demand count across all users",
                    icon = Icons.Default.Movie,
                    accent = MovizColors.Pink
                )
            }
        }

        item {
            MovizSearchBar(search, { search = it }, placeholder = "Search requested title, year, user...")
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { MovizFilterChip(statusFilter == "pending", "Pending (${state.pendingRequestsCount})", { statusFilter = "pending" }, MovizColors.Amber) }
                item { MovizFilterChip(statusFilter == "added", "Added", { statusFilter = "added" }, MovizColors.Emerald) }
                item { MovizFilterChip(statusFilter == "rejected", "Rejected", { statusFilter = "rejected" }, MovizColors.Red) }
                item { MovizFilterChip(statusFilter == "all", "All (${state.movieRequests.size})", { statusFilter = "all" }) }
            }
        }

        if (filtered.isEmpty()) {
            item {
                MovizEmptyState(
                    icon = Icons.Default.Movie,
                    title = "No requests found",
                    subtitle = "Submitted user requests will aggregate here."
                )
            }
        } else {
            items(filtered, key = { it.id }) { req ->
                val linked = req.linkedContentId?.let { catalogById[it] }
                MovizCard(borderColor = statusColor(req.status).copy(alpha = 0.35f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(req.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f, fill = false))
                                StatusBadge("${req.requestCount}x", MovizColors.Pink)
                                StatusBadge(req.status.uppercase(), statusColor(req.status))
                            }
                            Text(
                                "${req.type.uppercase()}${req.year?.let { " ($it)" }.orEmpty()} • Latest by ${req.userName.ifBlank { req.userEmail }} • ${formatShortDate(req.createdAt)}",
                                color = MovizColors.TextSecondary,
                                fontSize = 11.sp
                            )
                            if (linked != null) {
                                Text("Linked to catalog: ${linked.title}", color = MovizColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            if (!req.adminComment.isNullOrBlank()) {
                                Text("Admin Note: ${req.adminComment}", color = MovizColors.Sky, fontSize = 11.sp)
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = { linkingRequest = req },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black),
                            shape = RoundedCornerShape(9.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(if (req.status == "added") "Update Link" else "Mark Added & Link", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        if (req.status != "rejected") {
                            OutlinedButton(
                                onClick = { rejectingRequest = req },
                                border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(9.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(14.dp))
                                Text("Reject", color = MovizColors.Red, fontSize = 11.sp)
                            }
                        }
                        IconButton(onClick = { deletingRequest = req }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red)
                        }
                    }
                }
            }
        }
    }

    linkingRequest?.let { req ->
        var comment by remember(req) { mutableStateOf(req.adminComment.orEmpty()) }
        var selectedContentId by remember(req) { mutableStateOf(req.linkedContentId) }
        var catalogSearch by remember(req) { mutableStateOf(req.title) }

        val matches = remember(state.contentList, catalogSearch) {
            val q = catalogSearch.trim().lowercase(Locale.US)
            state.contentList.filter { q.isEmpty() || it.title.lowercase(Locale.US).contains(q) }.take(20)
        }

        AlertDialog(
            onDismissRequest = { linkingRequest = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Fulfill \"${req.title}\"", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MovizTextField(comment, { comment = it }, "Admin Comment (optional)")
                    MovizSearchBar(catalogSearch, { catalogSearch = it }, placeholder = "Search catalog item to link...")
                    LazyColumn(modifier = Modifier.height(210.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(matches, key = { it.id }) { item ->
                            val isSel = selectedContentId == item.id
                            Surface(
                                onClick = { selectedContentId = if (isSel) null else item.id },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSel) MovizColors.Emerald.copy(alpha = 0.16f) else MovizColors.BgElevated,
                                border = if (isSel) BorderStroke(1.dp, MovizColors.Emerald) else null
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MovizPosterThumb(item.posterUrl, width = 28.dp, height = 40.dp, cornerRadius = 6.dp)
                                    Text("${item.title} (${item.year})", color = MovizColors.TextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    if (isSel) Icon(Icons.Default.Check, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateRequestStatus(req, "added", comment.trim().ifBlank { null }, selectedContentId)
                        linkingRequest = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black)
                ) { Text("Mark Added", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { OutlinedButton(onClick = { linkingRequest = null }) { Text("Cancel") } }
        )
    }

    rejectingRequest?.let { req ->
        var reason by remember(req) { mutableStateOf(req.adminComment.orEmpty()) }
        AlertDialog(
            onDismissRequest = { rejectingRequest = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Reject \"${req.title}\"?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                MovizTextField(reason, { reason = it }, "Rejection note for users (optional)")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateRequestStatus(req, "rejected", reason.trim().ifBlank { null }, null)
                        rejectingRequest = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red, contentColor = Color.White)
                ) { Text("Reject Request", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { OutlinedButton(onClick = { rejectingRequest = null }) { Text("Cancel") } }
        )
    }

    deletingRequest?.let { req ->
        MovizConfirmDialog(
            title = "Delete Request?",
            message = "Delete request \"${req.title}\" (${req.requestCount} requester(s))?",
            confirmLabel = "Delete",
            onConfirm = { onDeleteMovieRequest(req) },
            onDismiss = { deletingRequest = null }
        )
    }
}
