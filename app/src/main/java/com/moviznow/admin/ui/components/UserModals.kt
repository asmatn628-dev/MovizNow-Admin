package com.moviznow.admin.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.ChunkMetaEntry
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.FcmRegistryInfo
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.roleColor
import com.moviznow.admin.ui.theme.roleLabel
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminUiState
import kotlin.math.roundToInt

@Composable
fun CreateOrEditUserModal(
    initialUser: UserProfile?, // null = create mode
    allUsers: List<UserProfile>,
    onDismiss: () -> Unit,
    onCreateUser: (
        email: String,
        displayName: String,
        phone: String?,
        city: String?,
        role: String,
        status: String,
        expiryDate: String?,
        conshare: Boolean
    ) -> Unit,
    onQueueUpdate: (uid: String, fields: Map<String, Any?>) -> Unit,
    onToggleWhitelist: (UserProfile) -> Unit,
    onOpenPasswordReset: (UserProfile) -> Unit,
    onOpenSendEmail: (UserProfile) -> Unit,
    onOpenAssignContent: (UserProfile) -> Unit,
    onOpenRawFields: (UserProfile) -> Unit
) {
    val isCreate = initialUser == null
    val user = initialUser ?: UserProfile()

    var email by remember { mutableStateOf(user.email) }
    var displayName by remember { mutableStateOf(user.displayName) }
    var role by remember { mutableStateOf(if (isCreate) "basic" else user.role) }
    var status by remember { mutableStateOf(if (isCreate) "active" else user.status) }
    var expiryDate by remember {
        mutableStateOf(
            if (isCreate) ChunkCodec.extendExpiryIso(null, 1) else user.expiryDate.orEmpty()
        )
    }
    var phone by remember { mutableStateOf(user.phone.orEmpty()) }
    var city by remember { mutableStateOf(user.city.orEmpty()) }
    var conshare by remember { mutableStateOf(user.conshare) }
    var isUserManager by remember { mutableStateOf(user.isUserManager) }
    var managedBy by remember { mutableStateOf(user.managedBy.orEmpty()) }
    var showManagerPicker by remember { mutableStateOf(false) }

    val roles = listOf(
        "user", "basic", "vip", "selected_content", "trial",
        "user_manager", "content_manager", "manager", "admin"
    )
    val statuses = listOf("pending", "active", "expired", "suspended")
    val managerCandidates = remember(allUsers) {
        allUsers.filter { it.isUserManager || it.role in setOf("user_manager", "manager", "admin", "owner") }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isCreate) "Create Manual User" else user.effectiveName,
                            color = MovizColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        if (!isCreate) {
                            Text(
                                text = "${user.email.ifBlank { "Phone Account" }} • UID: ${user.uid.take(10)}",
                                color = MovizColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = MovizColors.TextSecondary)
                    }
                }

                if (!isCreate) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onOpenPasswordReset(user) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Amber)
                            Text(" Password", fontSize = 11.sp, color = MovizColors.Amber)
                        }
                        OutlinedButton(
                            onClick = { onOpenSendEmail(user) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Sky)
                            Text(" Send Email", fontSize = 11.sp, color = MovizColors.Sky)
                        }
                        OutlinedButton(
                            onClick = { onOpenAssignContent(user) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Movie, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Pink)
                            Text(" Assign (${user.assignedContent.size})", fontSize = 11.sp, color = MovizColors.Pink)
                        }
                        OutlinedButton(
                            onClick = { onOpenRawFields(user) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Storage, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Purple)
                            Text(" Data Fields", fontSize = 11.sp, color = MovizColors.Purple)
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(max = 480.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isCreate) {
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Email (leave blank for phone-only)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Phone (+92...)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = city,
                            onValueChange = { city = it },
                            label = { Text("City") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("Role", color = MovizColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        roles.forEach { r ->
                            FilterChip(
                                selected = role == r,
                                onClick = { role = r },
                                label = { Text(roleLabel(r), fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = roleColor(r).copy(alpha = 0.2f),
                                    selectedLabelColor = roleColor(r)
                                )
                            )
                        }
                    }

                    Text("Status", color = MovizColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        statuses.forEach { s ->
                            FilterChip(
                                selected = status == s,
                                onClick = { status = s },
                                label = { Text(s.uppercase(), fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = statusColor(s).copy(alpha = 0.2f),
                                    selectedLabelColor = statusColor(s)
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = expiryDate,
                        onValueChange = { expiryDate = it },
                        label = { Text("Expiry Date (ISO or Lifetime)") },
                        leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        OutlinedButton(
                            onClick = {
                                expiryDate = ChunkCodec.addDaysToExpiryIso(expiryDate.ifBlank { null }, 7)
                                status = "active"
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) { Text("+7d Trial", fontSize = 11.sp, color = MovizColors.Sky) }
                        listOf(1 to "+1M", 3 to "+3M", 6 to "+6M", 12 to "+1Y").forEach { (m, label) ->
                            OutlinedButton(
                                onClick = {
                                    expiryDate = ChunkCodec.extendExpiryIso(expiryDate.ifBlank { null }, m)
                                    status = "active"
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) { Text(label, fontSize = 11.sp, color = MovizColors.Emerald) }
                        }
                        OutlinedButton(
                            onClick = {
                                expiryDate = "Lifetime"
                                status = "active"
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) { Text("Lifetime", fontSize = 11.sp, color = MovizColors.Amber) }
                        OutlinedButton(
                            onClick = { expiryDate = "" },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) { Text("Clear", fontSize = 11.sp, color = MovizColors.Red) }
                    }

                    if (!isCreate) {
                        val mgrName = allUsers.find { it.uid == managedBy }?.effectiveName ?: managedBy.ifBlank { "None" }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.BgElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showManagerPicker = !showManagerPicker }
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Managed By: $mgrName", color = MovizColors.TextPrimary, fontSize = 12.sp)
                                    Icon(if (showManagerPicker) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = MovizColors.TextSecondary)
                                }
                                if (showManagerPicker) {
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChip(selected = managedBy.isBlank(), onClick = { managedBy = "" }, label = { Text("None", fontSize = 11.sp) })
                                        managerCandidates.forEach { m ->
                                            FilterChip(
                                                selected = managedBy == m.uid,
                                                onClick = { managedBy = m.uid },
                                                label = { Text(m.effectiveName, fontSize = 11.sp) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("User Manager Flag", color = MovizColors.TextPrimary, fontSize = 13.sp)
                            Switch(checked = isUserManager, onCheckedChange = { isUserManager = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("ConShare Permission", color = MovizColors.TextPrimary, fontSize = 13.sp)
                        Switch(checked = conshare, onCheckedChange = { conshare = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                    }

                    if (!isCreate) {
                        OutlinedButton(onClick = { onToggleWhitelist(user) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp), tint = if (user.isWhitelisted) MovizColors.Red else MovizColors.Emerald)
                            Text(
                                if (user.isWhitelisted) " Remove Phone From Whitelist" else " Whitelist User Phone",
                                color = if (user.isWhitelisted) MovizColors.Red else MovizColors.Emerald,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (isCreate) {
                                if (displayName.isBlank() && email.isBlank() && phone.isBlank()) return@Button
                                onCreateUser(
                                    email.trim(),
                                    displayName.trim(),
                                    phone.trim().ifBlank { null },
                                    city.trim().ifBlank { null },
                                    role,
                                    status,
                                    expiryDate.trim().ifBlank { null },
                                    conshare
                                )
                            } else {
                                onQueueUpdate(
                                    user.uid,
                                    mapOf(
                                        "displayName" to displayName.trim(),
                                        "role" to role,
                                        "status" to status,
                                        "expiryDate" to (expiryDate.trim().ifBlank { "__DELETE_FIELD__" }),
                                        "phone" to (phone.trim().ifBlank { "__DELETE_FIELD__" }),
                                        "city" to (city.trim().ifBlank { "__DELETE_FIELD__" }),
                                        "conshare" to conshare,
                                        "isUserManager" to isUserManager,
                                        "managedBy" to (managedBy.trim().ifBlank { "__DELETE_FIELD__" })
                                    )
                                )
                            }
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) {
                        Text(if (isCreate) "Create User" else "Stage Changes", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun UserDataFieldsViewModal(
    user: UserProfile,
    allContent: List<ContentItem>,
    fcmRegistryInfo: FcmRegistryInfo?,
    onDismiss: () -> Unit,
    onSaveRawField: (String, String, Any?) -> Unit,
    onDeleteRawField: (String, String) -> Unit,
    onCheckFcmRegistry: (String) -> Unit
) {
    var tab by remember { mutableIntStateOf(0) } // 0 = Raw Fields, 1 = Activity & Lists
    var newKey by remember { mutableStateOf("") }
    var newVal by remember { mutableStateOf("") }
    var editingKey by remember { mutableStateOf<String?>(null) }
    var editingVal by remember { mutableStateOf("") }
    var fieldSearch by remember { mutableStateOf("") }

    val sortedFields = remember(user.rawFields, fieldSearch) {
        val q = fieldSearch.trim().lowercase()
        user.rawFields.entries
            .filter { q.isEmpty() || it.key.lowercase().contains(q) || it.value.toString().lowercase().contains(q) }
            .sortedBy { it.key }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("User Data Fields Inspector", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("${user.effectiveName} • ${user.rawFields.size} field(s)", color = MovizColors.TextSecondary, fontSize = 12.sp)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                TabRow(selectedTabIndex = tab, containerColor = MovizColors.BgElevated, contentColor = MovizColors.Emerald) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Firestore Fields", fontSize = 12.sp) })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Activity & FCM", fontSize = 12.sp) })
                }

                when (tab) {
                    0 -> {
                        OutlinedTextField(
                            value = fieldSearch,
                            onValueChange = { fieldSearch = it },
                            placeholder = { Text("Filter field name or value...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(320.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(sortedFields, key = { it.key }) { entry ->
                                val isEditing = editingKey == entry.key
                                Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(entry.key, color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                                            Row {
                                                IconButton(onClick = {
                                                    editingKey = if (isEditing) null else entry.key
                                                    editingVal = entry.value?.toString().orEmpty()
                                                }, modifier = Modifier.size(26.dp)) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Edit Field", tint = MovizColors.Sky, modifier = Modifier.size(15.dp))
                                                }
                                                IconButton(onClick = { onDeleteRawField(user.uid, entry.key) }, modifier = Modifier.size(26.dp)) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete Field", tint = MovizColors.Red, modifier = Modifier.size(15.dp))
                                                }
                                            }
                                        }
                                        if (isEditing) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                OutlinedTextField(value = editingVal, onValueChange = { editingVal = it }, singleLine = true, modifier = Modifier.weight(1f))
                                                Button(onClick = {
                                                    val parsed: Any = when {
                                                        editingVal.equals("true", true) -> true
                                                        editingVal.equals("false", true) -> false
                                                        editingVal.toLongOrNull() != null -> editingVal.toLong()
                                                        editingVal.toDoubleOrNull() != null -> editingVal.toDouble()
                                                        else -> editingVal
                                                    }
                                                    onSaveRawField(user.uid, entry.key, parsed)
                                                    editingKey = null
                                                }) { Text("Save", fontSize = 11.sp) }
                                            }
                                        } else {
                                            Text(
                                                text = entry.value?.toString() ?: "null",
                                                color = MovizColors.TextSecondary,
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace,
                                                maxLines = 4,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MovizColors.Border)
                        Text("Add / Override Scalar Field", color = MovizColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = newKey, onValueChange = { newKey = it }, label = { Text("Key") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = newVal, onValueChange = { newVal = it }, label = { Text("Value") }, singleLine = true, modifier = Modifier.weight(1.2f))
                            Button(onClick = {
                                if (newKey.isNotBlank()) {
                                    val parsed: Any = when {
                                        newVal.equals("true", true) -> true
                                        newVal.equals("false", true) -> false
                                        newVal.toLongOrNull() != null -> newVal.toLong()
                                        else -> newVal
                                    }
                                    onSaveRawField(user.uid, newKey.trim(), parsed)
                                    newKey = ""
                                    newVal = ""
                                }
                            }) { Text("Set", fontSize = 11.sp) }
                        }
                    }

                    1 -> {
                        Column(
                            modifier = Modifier
                                .height(390.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("FCM Token Registry", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        OutlinedButton(onClick = { onCheckFcmRegistry(user.uid) }) {
                                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Text(" Check fcm_tokens", fontSize = 11.sp)
                                        }
                                    }
                                    Text("Profile Token: ${user.fcmToken?.take(28) ?: "None"}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                    if (fcmRegistryInfo != null) {
                                        Text(
                                            text = if (fcmRegistryInfo.tokenFound) {
                                                "Registry: FOUND (${fcmRegistryInfo.tokenPreview}) • Updated: ${fcmRegistryInfo.updatedAt ?: "N/A"}"
                                            } else "Registry: NOT FOUND in fcm_tokens",
                                            color = if (fcmRegistryInfo.tokenFound) MovizColors.Emerald else MovizColors.Amber,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }

                            Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Telemetry", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("Sessions: ${user.sessionsCount} • Time Spent: ${(user.timeSpent / 60.0).roundToInt()} min", color = MovizColors.TextSecondary, fontSize = 12.sp)
                                    Text("Device: ${user.deviceOs ?: "-"} ${user.deviceModel ?: ""} • Web=${user.web}, Android=${user.android}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                    Text("Created: ${user.createdAt.take(19).replace("T", " ")}", color = MovizColors.TextMuted, fontSize = 11.sp)
                                }
                            }

                            Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Click History (${user.clickHistory.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    user.clickHistory.take(15).forEach { ch ->
                                        Text("• ${ch.title} (${ch.clicks}x)", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                    }
                                }
                            }

                            val favTitles = user.favorites.mapNotNull { id -> allContent.find { it.id == id }?.title ?: id }
                            val wlTitles = user.watchLater.mapNotNull { id -> allContent.find { it.id == id }?.title ?: id }
                            Text("Favorites (${favTitles.size}): ${favTitles.take(8).joinToString(", ")}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                            Text("Watch Later (${wlTitles.size}): ${wlTitles.take(8).joinToString(", ")}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminPasswordResetModal(
    user: UserProfile,
    onDismiss: () -> Unit,
    onResetPassword: (newPassword: String?, requireReset: Boolean, clearPassword: Boolean) -> Unit
) {
    var tempPassword by remember { mutableStateOf("moviznow123") }
    var requireReset by remember { mutableStateOf(user.requirePasswordReset) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MovizColors.BgSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Key, contentDescription = null, tint = MovizColors.Amber)
                Text("Password Control: ${user.effectiveName}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Phone: ${user.phone ?: "N/A"} • Has Password: ${if (user.hasPassword) "Yes" else "No"}",
                    color = MovizColors.TextSecondary,
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = tempPassword,
                    onValueChange = { tempPassword = it },
                    label = { Text("New / Temporary Password") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Force user to change password on next login", color = MovizColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Switch(checked = requireReset, onCheckedChange = { requireReset = it })
                }
                OutlinedButton(
                    onClick = {
                        onResetPassword(null, false, true)
                        onDismiss()
                    },
                    border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Clear Stored Password (Force Fresh Setup)", color = MovizColors.Red, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (tempPassword.length >= 6) {
                        onResetPassword(tempPassword, requireReset, false)
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
            ) { Text("Set Password", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
        }
    )
}

@Composable
fun SendEmailConfirmModal(
    user: UserProfile,
    onDismiss: () -> Unit,
    onConfirmSend: () -> Unit
) {
    val isSynthetic = user.email.isBlank() || user.email.endsWith("@moviznow.com")
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MovizColors.BgSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Email, contentDescription = null, tint = MovizColors.Sky)
                Text("Send Membership Email?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Recipient: ${user.effectiveName}", color = MovizColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("Email: ${user.email.ifBlank { "None" }}", color = if (isSynthetic) MovizColors.Red else MovizColors.Emerald, fontSize = 12.sp)
                Text("Role: ${roleLabel(user.role)} • Status: ${user.status.uppercase()}", color = MovizColors.TextSecondary, fontSize = 12.sp)
                Text("Expiry: ${user.expiryDate ?: "None"}", color = MovizColors.TextSecondary, fontSize = 12.sp)
                if (isSynthetic) {
                    Text("Warning: Synthetic @moviznow.com phone email cannot receive external emails.", color = MovizColors.Red, fontSize = 11.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmSend()
                    onDismiss()
                },
                enabled = !isSynthetic,
                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color(0xFF082F49))
            ) { Text("Send Status Email", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
        }
    )
}

@Composable
fun PhoneWhitelistManagerModal(
    entries: List<String>,
    users: List<UserProfile>,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onAddEntry: (String, String?) -> Unit,
    onRemoveEntry: (String) -> Unit
) {
    var phoneInput by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }

    val filtered = remember(entries, search) {
        val q = search.trim().lowercase()
        entries.filter { q.isEmpty() || it.lowercase().contains(q) }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Whitelisted Phones (${entries.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("settings/whitelisted_phones", color = MovizColors.TextSecondary, fontSize = 11.sp)
                    }
                    Row {
                        IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = MovizColors.Emerald) }
                        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it },
                        label = { Text("Add Phone (e.g. 03001234567)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (phoneInput.isNotBlank()) {
                                val matchedUser = users.find { ChunkCodec.phoneMatchKey(it.phone) == ChunkCodec.phoneMatchKey(phoneInput) }
                                onAddEntry(phoneInput, matchedUser?.uid)
                                phoneInput = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Add", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Filter whitelisted phones...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered) { entry ->
                        val phonePart = entry.substringBefore(":")
                        val uidPart = entry.substringAfter(":", "").takeIf { it.isNotBlank() }
                        val ownerUser = users.find { u ->
                            (uidPart != null && u.uid == uidPart) || ChunkCodec.phoneMatchKey(u.phone) == ChunkCodec.phoneMatchKey(phonePart)
                        }
                        Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(phonePart, color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(
                                        ownerUser?.let { "${it.effectiveName} (${it.role})" } ?: (uidPart?.let { "UID: $it" } ?: "Unlinked"),
                                        color = MovizColors.TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                IconButton(onClick = { onRemoveEntry(entry) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove", tint = MovizColors.Red, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GoogleContactsCompareModal(
    state: AdminUiState,
    onDismiss: () -> Unit,
    onSaveManualToken: (String, String) -> Unit,
    onRefreshServerToken: () -> Unit,
    onDisconnect: () -> Unit,
    onCompare: () -> Unit,
    onToggleSelection: (String) -> Unit,
    onSyncSelected: () -> Unit
) {
    var tokenInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf(state.googleContactsEmail ?: "wmoviznow@gmail.com") }
    var filterAction by remember { mutableStateOf("needs_action") }

    val list = remember(state.googleContactComparisons, filterAction) {
        when (filterAction) {
            "needs_action" -> state.googleContactComparisons.filter { it.action != "synced" }
            "create" -> state.googleContactComparisons.filter { it.action == "create" }
            "update" -> state.googleContactComparisons.filter { it.action == "update" }
            "synced" -> state.googleContactComparisons.filter { it.action == "synced" }
            else -> state.googleContactComparisons
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Contacts, contentDescription = null, tint = MovizColors.Emerald)
                        Column {
                            Text("Google Contacts Compare & Sync", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(
                                if (state.googleContactsAuthorized) "Connected: ${state.googleContactsEmail ?: "Authorized"}" else "Not Authorized",
                                color = if (state.googleContactsAuthorized) MovizColors.Emerald else MovizColors.Amber,
                                fontSize = 11.sp
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            OutlinedButton(onClick = onRefreshServerToken) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text(" Refresh Server Token", fontSize = 11.sp)
                            }
                            Button(
                                onClick = onCompare,
                                enabled = !state.isComparingContacts && !state.googleContactsAccessToken.isNullOrBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color(0xFF082F49))
                            ) {
                                if (state.isComparingContacts) CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                else Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text(" Compare Contacts", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            if (state.googleContactsAuthorized) {
                                OutlinedButton(onClick = onDisconnect, border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f))) {
                                    Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Red)
                                    Text(" Disconnect", fontSize = 11.sp, color = MovizColors.Red)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = tokenInput,
                                onValueChange = { tokenInput = it },
                                label = { Text("Paste OAuth Access Token (optional)") },
                                singleLine = true,
                                modifier = Modifier.weight(1.4f)
                            )
                            OutlinedTextField(
                                value = emailInput,
                                onValueChange = { emailInput = it },
                                label = { Text("Email") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = {
                                if (tokenInput.isNotBlank()) {
                                    onSaveManualToken(tokenInput, emailInput)
                                    tokenInput = ""
                                }
                            }) { Text("Save", fontSize = 11.sp) }
                        }
                    }
                }

                if (state.googleContactComparisons.isNotEmpty()) {
                    val createCnt = state.googleContactComparisons.count { it.action == "create" }
                    val updateCnt = state.googleContactComparisons.count { it.action == "update" }
                    val syncedCnt = state.googleContactComparisons.count { it.action == "synced" }

                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "needs_action" to "Pending (${createCnt + updateCnt})",
                            "create" to "Create ($createCnt)",
                            "update" to "Update ($updateCnt)",
                            "synced" to "Synced ($syncedCnt)",
                            "all" to "All (${state.googleContactComparisons.size})"
                        ).forEach { (k, lbl) ->
                            FilterChip(selected = filterAction == k, onClick = { filterAction = k }, label = { Text(lbl, fontSize = 11.sp) })
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(270.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(list, key = { it.user.uid }) { item ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MovizColors.BgElevated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = item.action != "synced") { onToggleSelection(item.user.uid) }
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (item.action != "synced") {
                                        Checkbox(
                                            checked = item.selected,
                                            onCheckedChange = { onToggleSelection(item.user.uid) },
                                            colors = CheckboxDefaults.colors(checkedColor = MovizColors.Emerald)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            StatusBadge(
                                                text = item.action.uppercase(),
                                                color = when (item.action) {
                                                    "create" -> MovizColors.Sky
                                                    "update" -> MovizColors.Amber
                                                    else -> MovizColors.Emerald
                                                }
                                            )
                                            Text(item.user.phone.orEmpty(), color = MovizColors.TextMuted, fontSize = 11.sp)
                                        }
                                        Text(item.expectedContactName, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(item.diffReason, color = MovizColors.TextSecondary, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }

                    val selectedToSync = state.googleContactComparisons.count { it.selected && it.action != "synced" }
                    Button(
                        onClick = onSyncSelected,
                        enabled = !state.isSyncingContacts && selectedToSync > 0,
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (state.isSyncingContacts) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF022C22))
                        Text(if (state.isSyncingContacts) " Syncing..." else "Sync Selected ($selectedToSync)", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun ChunkMetaDocModal(
    entries: List<ChunkMetaEntry>,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onCleanLegacy: () -> Unit,
    onDeleteKey: (String) -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Chunk Meta Versions Inspector", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("chunk_meta/versions (${entries.size} keys)", color = MovizColors.TextSecondary, fontSize = 11.sp)
                    }
                    Row {
                        IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = MovizColors.Emerald) }
                        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                    }
                }

                OutlinedButton(
                    onClick = onCleanLegacy,
                    border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp), tint = MovizColors.Amber)
                    Text(" Clean Legacy content_chunk_* Keys", color = MovizColors.Amber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                if (isLoading) {
                    Row(modifier = Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(color = MovizColors.Emerald)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(entries, key = { it.key }) { e ->
                            val isLegacy = e.key.startsWith("content_chunk_")
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MovizColors.BgElevated,
                                border = BorderStroke(1.dp, if (isLegacy) MovizColors.Amber.copy(alpha = 0.4f) else MovizColors.Border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(e.key, color = if (isLegacy) MovizColors.Amber else MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                                            if (e.count != null) {
                                                StatusBadge(text = "${e.count} items", color = MovizColors.Sky)
                                            }
                                        }
                                        Text(e.updatedAt.ifBlank { e.rawValue }, color = MovizColors.TextSecondary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { onDeleteKey(e.key) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Key", tint = MovizColors.Red, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MergeTwoUsersDialog(
    users: List<UserProfile>,
    onDismiss: () -> Unit,
    onMerge: (primaryUid: String, secondaryUid: String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var primaryUid by remember { mutableStateOf<String?>(null) }
    var secondaryUid by remember { mutableStateOf<String?>(null) }

    val filtered = remember(users, search) {
        val q = search.trim().lowercase()
        users.filter { it.role != "owner" && it.status != "deleted" }
            .filter {
                q.isEmpty() || it.effectiveName.lowercase().contains(q) ||
                    it.email.lowercase().contains(q) || it.phone.orEmpty().lowercase().contains(q)
            }
    }

    val pUser = users.find { it.uid == primaryUid }
    val sUser = users.find { it.uid == secondaryUid }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.MergeType, contentDescription = null, tint = MovizColors.Purple)
                        Text("Merge Two User Accounts", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                Text(
                    "Step 1: Select Primary (Kept). Step 2: Select Secondary (Merged into Primary & Deleted).",
                    color = MovizColors.TextSecondary,
                    fontSize = 11.sp
                )

                Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Primary (Kept): ${pUser?.effectiveName ?: "None"} ${pUser?.phone?.let { "($it)" } ?: ""}", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text("Secondary (Deleted): ${sUser?.effectiveName ?: "None"} ${sUser?.phone?.let { "($it)" } ?: ""}", color = MovizColors.Red, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search user name, email or phone...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered.take(60), key = { it.uid }) { u ->
                        val isPrimary = u.uid == primaryUid
                        val isSecondary = u.uid == secondaryUid
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.BgElevated,
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isPrimary -> MovizColors.Emerald
                                    isSecondary -> MovizColors.Red
                                    else -> MovizColors.Border
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(u.effectiveName, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${u.phone ?: u.email} • ${roleLabel(u.role)}", color = MovizColors.TextSecondary, fontSize = 11.sp, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (secondaryUid == u.uid) secondaryUid = null
                                        primaryUid = if (isPrimary) null else u.uid
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) { Text(if (isPrimary) "Primary ✓" else "Set Primary", fontSize = 10.sp, color = MovizColors.Emerald) }
                                OutlinedButton(
                                    onClick = {
                                        if (primaryUid == u.uid) primaryUid = null
                                        secondaryUid = if (isSecondary) null else u.uid
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) { Text(if (isSecondary) "Secondary ✓" else "Set Secondary", fontSize = 10.sp, color = MovizColors.Red) }
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (primaryUid != null && secondaryUid != null && primaryUid != secondaryUid) {
                                onMerge(primaryUid!!, secondaryUid!!)
                                onDismiss()
                            }
                        },
                        enabled = primaryUid != null && secondaryUid != null && primaryUid != secondaryUid,
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Purple)
                    ) { Text("Merge Accounts", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
fun GranularAssignContentModal(
    user: UserProfile,
    contentList: List<ContentItem>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    var selected by remember(user.uid) { mutableStateOf(user.assignedContent.toSet()) }
    var search by remember { mutableStateOf("") }
    var onlySelected by remember { mutableStateOf(false) }

    val filtered = remember(contentList, search, onlySelected, selected) {
        val q = search.trim().lowercase()
        contentList.filter { item ->
            val matchQ = q.isEmpty() || item.title.lowercase().contains(q) || item.year.toString().contains(q)
            val hasItemOrSeason = selected.contains(item.id) ||
                item.seasons.any { s -> selected.contains("${item.id}:${s.id}") || selected.contains("${item.id}:s${s.seasonNumber}") }
            val matchSel = !onlySelected || hasItemOrSeason
            matchQ && matchSel
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Assign Content & Seasons", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("${user.effectiveName} • ${selected.size} entry(ies)", color = MovizColors.TextSecondary, fontSize = 12.sp)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search movies or series...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = onlySelected,
                        onClick = { onlySelected = !onlySelected },
                        label = { Text("Selected Only", fontSize = 11.sp) }
                    )
                    Row {
                        TextButton(onClick = { selected = selected + filtered.map { it.id } }) {
                            Text("Select Filtered", fontSize = 11.sp, color = MovizColors.Emerald)
                        }
                        TextButton(onClick = { selected = emptySet() }) {
                            Text("Clear All", fontSize = 11.sp, color = MovizColors.Red)
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(330.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val wholeSelected = selected.contains(item.id)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.BgElevated,
                            border = BorderStroke(1.dp, if (wholeSelected) MovizColors.Emerald.copy(alpha = 0.5f) else MovizColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selected = if (wholeSelected) selected - item.id else selected + item.id
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = wholeSelected,
                                        onCheckedChange = {
                                            selected = if (wholeSelected) selected - item.id else selected + item.id
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = MovizColors.Emerald)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${item.type.uppercase()} • ${item.year}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                    }
                                }
                                if (item.type == "series" && item.seasons.isNotEmpty()) {
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()).padding(start = 36.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        item.seasons.forEach { s ->
                                            val key = "${item.id}:${s.id}"
                                            val sSelected = selected.contains(key) || wholeSelected
                                            FilterChip(
                                                selected = sSelected,
                                                onClick = {
                                                    selected = if (selected.contains(key)) selected - key else selected + key
                                                },
                                                label = { Text("S${s.seasonNumber}", fontSize = 10.sp) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(selected.toList())
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) { Text("Save (${selected.size})", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
