package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.data.model.UserReview
import com.moviznow.admin.ui.components.LoadingButton
import com.moviznow.admin.ui.components.SelectableAlertDialog
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.viewmodel.AdminUiState

@Composable
fun ReviewsScreen(
    state: AdminUiState,
    onRefreshReviews: () -> Unit,
    onSaveReview: (uid: String, text: String, rating: Int, reviewId: String?, onDone: (Boolean) -> Unit) -> Unit,
    onDeleteReview: (uid: String, reviewId: String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var sortDesc by remember { mutableStateOf(true) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var editingReview by remember { mutableStateOf<UserReview?>(null) }
    var selectedUid by remember { mutableStateOf("") }
    var userSearch by remember { mutableStateOf("") }
    var reviewText by remember { mutableStateOf("") }
    var reviewRating by remember { mutableStateOf(5) }
    var isSaving by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<UserReview?>(null) }

    val reviews = state.allUserReviews
    val filteredReviews = remember(reviews, search, sortDesc) {
        val q = search.trim().lowercase()
        val matched = if (q.isBlank()) {
            reviews
        } else {
            reviews.filter { r ->
                r.id.lowercase().contains(q) ||
                    r.userName.lowercase().contains(q) ||
                    r.userEmail.lowercase().contains(q) ||
                    r.city.lowercase().contains(q) ||
                    r.userId.lowercase().contains(q) ||
                    r.comment.lowercase().contains(q)
            }
        }
        if (sortDesc) {
            matched.sortedByDescending { ChunkCodec.parseVersionTime(it.createdAt) }
        } else {
            matched.sortedBy { ChunkCodec.parseVersionTime(it.createdAt) }
        }
    }

    val pickerUsers = remember(state.users, userSearch) {
        val active = state.users.filter { !it.status.equals("deleted", ignoreCase = true) }
        val q = userSearch.trim().lowercase()
        if (q.isBlank()) active.take(30)
        else active.filter { u ->
            u.effectiveName.lowercase().contains(q) ||
                u.email.lowercase().contains(q) ||
                (u.phone ?: "").lowercase().contains(q) ||
                u.uid.lowercase().contains(q)
        }.take(30)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Reviews Manager (${reviews.size})",
                    color = MovizColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Text(
                    text = "Stored in users/{uid}.reviews (6-char IDs)",
                    color = MovizColors.TextSecondary,
                    fontSize = 12.sp
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onRefreshReviews) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh Reviews",
                        tint = MovizColors.TextSecondary
                    )
                }
                Button(
                    onClick = {
                        editingReview = null
                        selectedUid = ""
                        userSearch = ""
                        reviewText = ""
                        reviewRating = 5
                        showEditorDialog = true
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MovizColors.Emerald,
                        contentColor = MovizColors.BgPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search name, ID, city, or text...", fontSize = 12.sp) },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = MovizColors.TextMuted)
                },
                trailingIcon = {
                    if (search.isNotBlank()) {
                        IconButton(onClick = { search = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear", tint = MovizColors.TextMuted)
                        }
                    }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MovizColors.Emerald,
                    unfocusedBorderColor = MovizColors.Border,
                    focusedTextColor = MovizColors.TextPrimary,
                    unfocusedTextColor = MovizColors.TextPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )

            OutlinedButton(
                onClick = { sortDesc = !sortDesc },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MovizColors.Border),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
            ) {
                Icon(
                    imageVector = if (sortDesc) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                    contentDescription = "Sort Order",
                    tint = MovizColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (sortDesc) "New" else "Old",
                    color = MovizColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (filteredReviews.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (search.isBlank()) "No user reviews found." else "No reviews match \"$search\".",
                    color = MovizColors.TextMuted,
                    fontSize = 13.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filteredReviews, key = { "${it.userId}_${it.id}" }) { rev ->
                    AdminReviewCard(
                        review = rev,
                        onEditClick = {
                            editingReview = rev
                            selectedUid = rev.userId
                            reviewText = rev.comment
                            reviewRating = rev.rating.toInt().coerceIn(1, 5)
                            showEditorDialog = true
                        },
                        onDeleteClick = { deleteCandidate = rev }
                    )
                }
            }
        }
    }

    if (showEditorDialog) {
        SelectableAlertDialog(
            onDismissRequest = { if (!isSaving) showEditorDialog = false },
            containerColor = MovizColors.BgSurface,
            titleContentColor = MovizColors.TextPrimary,
            textContentColor = MovizColors.TextSecondary,
            title = {
                Text(
                    text = if (editingReview != null) "Edit Review #${editingReview!!.id}" else "Add Review",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (editingReview == null) {
                        OutlinedTextField(
                            value = userSearch,
                            onValueChange = { userSearch = it },
                            label = { Text("Search User (name / phone / email)") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MovizColors.Emerald,
                                unfocusedBorderColor = MovizColors.Border,
                                focusedTextColor = MovizColors.TextPrimary,
                                unfocusedTextColor = MovizColors.TextPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(pickerUsers, key = { it.uid }) { user: UserProfile ->
                                val isSelected = selectedUid == user.uid
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isSelected) MovizColors.Emerald.copy(alpha = 0.16f) else MovizColors.BgElevated,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) MovizColors.Emerald else MovizColors.Border
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedUid = user.uid }
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text(
                                            text = user.effectiveName,
                                            color = MovizColors.TextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = listOfNotNull(
                                                user.email.takeIf { it.isNotBlank() },
                                                user.phone?.takeIf { it.isNotBlank() },
                                                user.city?.takeIf { it.isNotBlank() }
                                            ).joinToString(" • ").ifBlank { user.uid },
                                            color = MovizColors.TextMuted,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "${editingReview!!.userName} (${editingReview!!.userId})",
                            color = MovizColors.TextPrimary,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Rating:",
                            color = MovizColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        for (star in 1..5) {
                            IconButton(
                                onClick = { reviewRating = star },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "$star stars",
                                    tint = if (star <= reviewRating) Color(0xFFF59E0B) else MovizColors.TextMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = reviewText,
                        onValueChange = { if (it.length <= 400) reviewText = it },
                        label = { Text("Review Text") },
                        minLines = 3,
                        maxLines = 5,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MovizColors.Emerald,
                            unfocusedBorderColor = MovizColors.Border,
                            focusedTextColor = MovizColors.TextPrimary,
                            unfocusedTextColor = MovizColors.TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                LoadingButton(
                    isLoading = isSaving,
                    enabled = !isSaving && selectedUid.isNotBlank() && reviewText.isNotBlank(),
                    onClick = {
                        isSaving = true
                        onSaveReview(selectedUid, reviewText.trim(), reviewRating, editingReview?.id) { ok ->
                            isSaving = false
                            if (ok) {
                                showEditorDialog = false
                                editingReview = null
                            }
                        }
                    }
                ) {
                    Text(if (editingReview != null) "Save" else "Add")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { if (!isSaving) showEditorDialog = false },
                    enabled = !isSaving
                ) {
                    Text("Cancel", color = MovizColors.TextSecondary)
                }
            }
        )
    }

    deleteCandidate?.let { rev ->
        SelectableAlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Delete Review #${rev.id}?", color = MovizColors.TextPrimary) },
            text = {
                Text(
                    "Remove this review by ${rev.userName} from users/${rev.userId}?",
                    color = MovizColors.TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteReview(rev.userId, rev.id)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFEF4444),
                        contentColor = Color.White
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("Cancel", color = MovizColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun AdminReviewCard(
    review: UserReview,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MovizColors.BgSurface,
        border = BorderStroke(1.dp, MovizColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = review.userName.ifBlank { "User" },
                            color = MovizColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MovizColors.Emerald.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "#${review.id}",
                                color = MovizColors.Emerald,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    val meta = listOfNotNull(
                        review.city.takeIf { it.isNotBlank() },
                        review.userEmail.takeIf { it.isNotBlank() },
                        review.userId.takeIf { it.isNotBlank() }?.let { "UID: ${it.take(10)}..." }
                    ).joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            color = MovizColors.TextMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = Color(0xFFF59E0B),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = review.rating.toInt().toString(),
                        color = MovizColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = review.comment,
                color = MovizColors.TextSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MovizColors.Border)
            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = review.createdAt.ifBlank { "—" },
                    color = MovizColors.TextMuted,
                    fontSize = 10.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = onEditClick, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Review",
                            tint = MovizColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(onClick = onDeleteClick, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Review",
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
