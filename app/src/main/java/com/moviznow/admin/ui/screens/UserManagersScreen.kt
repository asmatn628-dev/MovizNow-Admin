package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.ui.components.SelectableAlertDialog
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.roleColor
import com.moviznow.admin.ui.theme.roleLabel
import com.moviznow.admin.ui.viewmodel.AdminUiState

@Composable
fun UserManagersScreen(
    state: AdminUiState,
    onOpenManagedUsers: (String) -> Unit,
    onRemoveUserManager: (String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var managerToRemove by remember { mutableStateOf<UserProfile?>(null) }

    val managers = remember(state.users, search) {
        val q = search.trim().lowercase()
        state.users.filter { u ->
            (u.isUserManager || u.role == "user_manager" || u.role == "manager") &&
                (q.isEmpty() ||
                    u.effectiveName.lowercase().contains(q) ||
                    u.email.lowercase().contains(q) ||
                    u.phone.orEmpty().lowercase().contains(q))
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search user managers...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (search.isNotEmpty()) {
                    IconButton(onClick = { search = "" }) {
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
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )

        if (managers.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.SupervisorAccount, contentDescription = null, tint = MovizColors.TextMuted, modifier = Modifier.size(40.dp))
                    Text("No User Managers found", color = MovizColors.TextSecondary, fontSize = 14.sp)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(managers, key = { it.uid }) { mgr ->
                    val managedCount = state.users.count { it.managedBy == mgr.uid }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MovizColors.BgSurface,
                        border = BorderStroke(1.dp, MovizColors.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenManagedUsers(mgr.uid) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (!mgr.photoURL.isNullOrBlank()) {
                                    AsyncImage(
                                        model = mgr.photoURL,
                                        contentDescription = mgr.effectiveName,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Surface(shape = CircleShape, color = MovizColors.BgElevated, modifier = Modifier.size(44.dp)) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = mgr.effectiveName.firstOrNull()?.uppercase() ?: "?",
                                                color = MovizColors.Emerald,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mgr.effectiveName,
                                        color = MovizColors.TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = mgr.email.ifBlank { mgr.phone.orEmpty() },
                                        color = MovizColors.TextSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                IconButton(onClick = { managerToRemove = mgr }) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove Manager", tint = MovizColors.Red)
                                }
                                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MovizColors.TextMuted)
                            }

                            HorizontalDivider(color = MovizColors.Border)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusBadge(text = roleLabel(mgr.role), color = roleColor(mgr.role))
                                StatusBadge(text = "$managedCount Managed User(s)", color = MovizColors.Emerald)
                            }
                        }
                    }
                }
            }
        }
    }

    managerToRemove?.let { target ->
        SelectableAlertDialog(
            onDismissRequest = { managerToRemove = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Remove User Manager?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Remove ${target.effectiveName} from User Managers? Their active managed users will be staged as expired.",
                    color = MovizColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveUserManager(target.uid)
                        managerToRemove = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { managerToRemove = null }) {
                    Text("Cancel", color = MovizColors.TextSecondary)
                }
            }
        )
    }
}
