package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.ui.components.MovizCard
import com.moviznow.admin.ui.components.MovizConfirmDialog
import com.moviznow.admin.ui.components.MovizEmptyState
import com.moviznow.admin.ui.components.MovizSectionHeader
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.roleColor
import com.moviznow.admin.ui.theme.roleLabel
import com.moviznow.admin.ui.viewmodel.AdminUiState

@Composable
fun UserManagersScreen(
    state: AdminUiState,
    onOpenManagedUsers: (managerUid: String) -> Unit,
    onRemoveUserManager: (managerUid: String) -> Unit
) {
    var removingManager by remember { mutableStateOf<UserProfile?>(null) }

    val managers = remember(state.users) {
        state.users.filter {
            it.isUserManager || it.role == "user_manager" || it.role == "manager"
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            MovizCard {
                MovizSectionHeader(
                    title = "User Managers (${managers.size})",
                    subtitle = "Inspect reseller/manager user portfolios or revoke manager access",
                    icon = Icons.Default.SupervisorAccount,
                    accent = MovizColors.Cyan
                )
            }
        }

        if (managers.isEmpty()) {
            item {
                MovizEmptyState(
                    icon = Icons.Default.SupervisorAccount,
                    title = "No User Managers",
                    subtitle = "Assign the User Manager or Manager role from Membership to see them here."
                )
            }
        } else {
            items(managers, key = { it.uid }) { mgr ->
                val managed = state.users.filter { it.managedBy == mgr.uid }
                val activeCount = managed.count { it.status == "active" }
                val expiredCount = managed.count { it.status == "expired" }

                MovizCard(borderColor = MovizColors.Cyan.copy(alpha = 0.3f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(mgr.effectiveName, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                StatusBadge(roleLabel(mgr.role), roleColor(mgr.role))
                            }
                            Text(mgr.phone ?: mgr.email, color = MovizColors.TextSecondary, fontSize = 11.sp)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusBadge("${managed.size} total", MovizColors.Sky)
                        StatusBadge("$activeCount active", MovizColors.Emerald)
                        StatusBadge("$expiredCount expired", MovizColors.Red)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onOpenManagedUsers(mgr.uid) },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Cyan, contentColor = Color.Black),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("View Managed Users", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { removingManager = mgr },
                            border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Revoke", color = MovizColors.Red, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    removingManager?.let { mgr ->
        MovizConfirmDialog(
            title = "Revoke Manager Access?",
            message = "Remove manager status from ${mgr.effectiveName} and stage their active managed users as expired (Remember to Sync Pending User Changes)?",
            confirmLabel = "Revoke & Stage",
            onConfirm = { onRemoveUserManager(mgr.uid) },
            onDismiss = { removingManager = null }
        )
    }
}
