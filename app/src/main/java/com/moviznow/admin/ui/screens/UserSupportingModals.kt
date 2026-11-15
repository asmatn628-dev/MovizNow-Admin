package com.moviznow.admin.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.ContactComparisonItem
import com.moviznow.admin.data.model.ContactsComparisonReport
import com.moviznow.admin.data.model.GoogleContactsConfig
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.data.model.WhitelistEntry
import com.moviznow.admin.data.remote.GoogleContactsManager
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.roleLabel
import com.moviznow.admin.ui.theme.statusColor
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale

internal fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
}

internal fun anyToJsonPretty(value: Any?): String {
    return try {
        when (value) {
            null -> "null"
            is Map<*, *> -> JSONObject(value).toString(2)
            is List<*> -> JSONArray(value).toString(2)
            else -> value.toString()
        }
    } catch (_: Exception) {
        value.toString()
    }
}

internal fun valueTypeLabel(v: Any?): String = when (v) {
    null -> "null"
    is Boolean -> "boolean"
    is Number -> "number"
    is List<*> -> "array"
    is Map<*, *> -> "object"
    else -> "string"
}

internal fun parseFieldValueInput(raw: String, typeChoice: String): Any? {
    return when (typeChoice) {
        "null" -> null
        "boolean" -> raw.trim().equals("true", ignoreCase = true)
        "number" -> raw.trim().toLongOrNull() ?: raw.trim().toDoubleOrNull() ?: 0
        "array" -> {
            val arr = JSONArray(raw.trim().ifBlank { "[]" })
            (0 until arr.length()).map { jsonValToKotlin(arr.opt(it)) }
        }
        "object" -> {
            val obj = JSONObject(raw.trim().ifBlank { "{}" })
            jsonObjToKotlinMap(obj)
        }
        else -> raw
    }
}

private fun jsonValToKotlin(v: Any?): Any? = when (v) {
    null, JSONObject.NULL -> null
    is JSONObject -> jsonObjToKotlinMap(v)
    is JSONArray -> (0 until v.length()).map { jsonValToKotlin(v.opt(it)) }
    else -> v
}

private fun jsonObjToKotlinMap(obj: JSONObject): Map<String, Any?> {
    val map = linkedMapOf<String, Any?>()
    val keys = obj.keys()
    while (keys.hasNext()) {
        val k = keys.next()
        map[k] = jsonValToKotlin(obj.opt(k))
    }
    return map
}

// ==================== 1. PHONE WHITELIST MANAGER DIALOG ====================

@Composable
fun PhoneWhitelistDialog(
    entries: List<WhitelistEntry>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onAddPhone: (String) -> Unit,
    onRemoveEntry: (WhitelistEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var newPhone by remember { mutableStateOf("") }
    var confirmRemove by remember { mutableStateOf<WhitelistEntry?>(null) }

    LaunchedEffect(Unit) { onRefresh() }

    val filtered = remember(entries, search) {
        val q = search.trim().lowercase(Locale.US)
        if (q.isEmpty()) entries else entries.filter { e ->
            e.phone.lowercase(Locale.US).contains(q) ||
                e.uid.lowercase(Locale.US).contains(q) ||
                e.displayName.orEmpty().lowercase(Locale.US).contains(q) ||
                e.email.orEmpty().lowercase(Locale.US).contains(q)
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Phone, contentDescription = null, tint = MovizColors.Emerald)
                        Column {
                            Text("Whitelisted Phones (${entries.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text("settings/whitelisted_phones", color = MovizColors.TextMuted, fontSize = 11.sp)
                        }
                    }
                    Row {
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = MovizColors.Emerald)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = MovizColors.TextSecondary)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newPhone,
                        onValueChange = { newPhone = it },
                        placeholder = { Text("Add number (03001234567)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MovizColors.Emerald,
                            unfocusedBorderColor = MovizColors.Border
                        )
                    )
                    Button(
                        onClick = {
                            if (newPhone.isNotBlank()) {
                                onAddPhone(newPhone)
                                newPhone = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Add", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search phone, name, UID...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (isLoading) {
                    Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MovizColors.Emerald)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().height(340.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { it.phone }) { item ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MovizColors.BgElevated,
                                border = BorderStroke(1.dp, MovizColors.Border)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(item.phone, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                                            StatusBadge(
                                                text = if (item.isPendingUid) "PENDING" else "LINKED",
                                                color = if (item.isPendingUid) MovizColors.Amber else MovizColors.Emerald
                                            )
                                        }
                                        if (!item.displayName.isNullOrBlank()) {
                                            Text(item.displayName, color = MovizColors.Sky, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                        Text(
                                            text = listOfNotNull(item.email, item.uid.takeIf { it.isNotBlank() }).joinToString(" • ").ifBlank { item.rawEntry },
                                            color = MovizColors.TextMuted,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row {
                                        IconButton(onClick = { copyToClipboard(context, "Phone", item.phone) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = MovizColors.TextSecondary, modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(onClick = { confirmRemove = item }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "Remove", tint = MovizColors.Red, modifier = Modifier.size(16.dp))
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

    confirmRemove?.let { entry ->
        AlertDialog(
            onDismissRequest = { confirmRemove = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Remove Whitelist?", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Remove ${entry.phone} (${entry.displayName ?: "Unlinked"}) from whitelist?", color = MovizColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveEntry(entry)
                        confirmRemove = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red)
                ) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = null }) { Text("Cancel") } }
        )
    }
}

// ==================== 2. SEND EMAIL CONFIRM MODAL ====================

@Composable
fun SendEmailConfirmDialog(
    user: UserProfile,
    onSendConfirmed: (UserProfile, (Boolean, String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var isSending by remember { mutableStateOf(false) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var isSuccess by remember { mutableStateOf(false) }
    val hasValidEmail = user.email.isNotBlank() && !user.email.endsWith("@moviznow.com")

    AlertDialog(
        onDismissRequest = { if (!isSending) onDismiss() },
        containerColor = MovizColors.BgSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Email, contentDescription = null, tint = MovizColors.Sky)
                Text("Send Membership Status Email", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Recipient: ${user.effectiveName}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                            text = if (hasValidEmail) user.email else "No real Gmail/email on this account",
                            color = if (hasValidEmail) MovizColors.Sky else MovizColors.Red,
                            fontSize = 12.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusBadge(text = user.status.uppercase(), color = statusColor(user.status))
                            StatusBadge(text = roleLabel(user.role), color = MovizColors.Purple)
                        }
                        Text("Expiry: ${ChunkCodec.formatExpiryDisplay(user.expiryDate)}", color = MovizColors.TextSecondary, fontSize = 12.sp)
                    }
                }
                Text(
                    text = if (user.status == "expired") {
                        "Will send an Expired Membership renewal notice with your payment instructions."
                    } else {
                        "Will send an Active Membership confirmation & subscription summary."
                    },
                    color = MovizColors.TextSecondary,
                    fontSize = 12.sp
                )
                resultMessage?.let { msg ->
                    Text(msg, color = if (isSuccess) MovizColors.Emerald else MovizColors.Red, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            if (!isSuccess) {
                Button(
                    onClick = {
                        isSending = true
                        onSendConfirmed(user) { ok, msg ->
                            isSending = false
                            isSuccess = ok
                            resultMessage = msg
                        }
                    },
                    enabled = hasValidEmail && !isSending,
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) {
                    Text(if (isSending) "Sending..." else "Confirm & Send Email", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(onClick = onDismiss) { Text("Done") }
            }
        },
        dismissButton = {
            if (!isSuccess) {
                TextButton(onClick = onDismiss, enabled = !isSending) { Text("Cancel") }
            }
        }
    )
}

// ==================== 3. ADMIN PASSWORD RESET DIALOG ====================

@Composable
fun AdminPasswordResetDialog(
    user: UserProfile,
    onResetPassword: (UserProfile, String?, Boolean, Boolean, (Boolean, String?) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var tempPassword by remember { mutableStateOf("") }
    var requireReset by remember { mutableStateOf(true) }
    var confirmClear by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var successTempPw by remember { mutableStateOf<String?>(null) }
    var wasCleared by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = { if (!isProcessing) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Key, contentDescription = null, tint = MovizColors.Amber)
                        Column {
                            Text("Password Management", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text(user.effectiveName, color = MovizColors.TextSecondary, fontSize = 12.sp)
                        }
                    }
                    IconButton(onClick = { if (!isProcessing) onDismiss() }) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = MovizColors.TextSecondary)
                    }
                }

                if (successTempPw != null || wasCleared) {
                    Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.Emerald.copy(alpha = 0.12f), border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.4f))) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (wasCleared) "Password Cleared Successfully" else "Temporary Password Applied",
                                color = MovizColors.Emerald,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            if (successTempPw != null) {
                                Text("Temp Password: $successTempPw", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, fontSize = 16.sp)
                                val waMsg = buildString {
                                    appendLine("Assalam-o-Alaikum ${user.effectiveName},")
                                    appendLine("Your MovizNow password has been reset by Admin.")
                                    appendLine("Phone: ${user.phone ?: user.email}")
                                    appendLine("Temporary Password: $successTempPw")
                                    if (requireReset) appendLine("Please change your password after signing in.")
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (!user.phone.isNullOrBlank()) {
                                        Button(
                                            onClick = {
                                                val digits = ChunkCodec.standardizePhone(user.phone).removePrefix("+")
                                                val url = "https://wa.me/$digits?text=${URLEncoder.encode(waMsg, "UTF-8")}"
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Send WhatsApp", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                    }
                                    OutlinedButton(
                                        onClick = { copyToClipboard(context, "MovizNow Password", waMsg) },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Copy Details", fontSize = 12.sp) }
                                }
                            }
                            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Done") }
                        }
                    }
                } else {
                    Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated) {
                        Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Phone: ${user.phone ?: "None"} • Email: ${user.email.ifBlank { "None" }}", color = MovizColors.TextSecondary, fontSize = 12.sp)
                            Text("Password Set: ${if (user.hasPassword) "Yes" else "No"} • Force Reset: ${if (user.requirePasswordReset) "Yes" else "No"}", color = MovizColors.Amber, fontSize = 12.sp)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = tempPassword,
                            onValueChange = { tempPassword = it },
                            label = { Text("Temporary Password (min 6)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = {
                            tempPassword = (100000..999999).random().toString()
                        }) { Text("Generate PIN", fontSize = 11.sp) }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Force password change on next login", color = MovizColors.TextPrimary, fontSize = 13.sp)
                        Switch(checked = requireReset, onCheckedChange = { requireReset = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                    }

                    errorMsg?.let { Text(it, color = MovizColors.Red, fontSize = 12.sp) }

                    Button(
                        onClick = {
                            if (tempPassword.trim().length < 6) {
                                errorMsg = "Password must be at least 6 characters."
                                return@Button
                            }
                            isProcessing = true
                            errorMsg = null
                            val pw = tempPassword.trim()
                            onResetPassword(user, pw, requireReset, false) { ok, msg ->
                                isProcessing = false
                                if (ok) successTempPw = pw else errorMsg = msg
                            }
                        },
                        enabled = !isProcessing,
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (isProcessing) "Applying..." else "Set Temporary Password", fontWeight = FontWeight.Bold) }

                    HorizontalDivider(color = MovizColors.Border)

                    if (!confirmClear) {
                        OutlinedButton(
                            onClick = { confirmClear = true },
                            enabled = !isProcessing,
                            border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Clear Password (Allow First-Time Setup)", color = MovizColors.Red, fontSize = 12.sp) }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    isProcessing = true
                                    errorMsg = null
                                    onResetPassword(user, null, false, true) { ok, msg ->
                                        isProcessing = false
                                        if (ok) wasCleared = true else errorMsg = msg
                                    }
                                },
                                enabled = !isProcessing,
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Red),
                                modifier = Modifier.weight(1f)
                            ) { Text("Confirm Clear", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                            OutlinedButton(onClick = { confirmClear = false }, modifier = Modifier.weight(1f)) {
                                Text("Cancel", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== 4. USER DATA FIELDS ("ALL FIELDS") INSPECTOR & EDITOR ====================

@Composable
fun UserDataFieldsDialog(
    user: UserProfile,
    onSaveUserFields: (Map<String, Any?>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val initialFields = remember(user.uid, user.rawFields) {
        val ignored = setOf("contactLastSyncedAt", "contactSyncPendingAt", "contactSyncStatus")
        val map = linkedMapOf<String, Any?>()
        user.rawFields.forEach { (k, v) -> if (!ignored.contains(k)) map[k] = v }
        if (!map.containsKey("uid")) map["uid"] = user.uid
        map
    }
    var viewMode by remember { mutableIntStateOf(0) } // 0 = Table, 1 = Raw JSON
    var search by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("all") }
    val editedData = remember(user.uid) { mutableStateMapOf<String, Any?>().apply { putAll(initialFields) } }
    var deletedKeys by remember(user.uid) { mutableStateOf(setOf<String>()) }
    var expandedKeys by remember { mutableStateOf(setOf<String>()) }
    var editingKey by remember { mutableStateOf<String?>(null) }
    var editValueText by remember { mutableStateOf("") }
    var editValueType by remember { mutableStateOf("string") }
    var showAddForm by remember { mutableStateOf(false) }
    var newKey by remember { mutableStateOf("") }
    var newVal by remember { mutableStateOf("") }
    var newType by remember { mutableStateOf("string") }
    var parseError by remember { mutableStateOf<String?>(null) }

    val changesCount = remember(editedData.toMap(), deletedKeys) {
        var count = deletedKeys.size
        editedData.forEach { (k, v) ->
            if (!initialFields.containsKey(k) || initialFields[k] != v) count++
        }
        count
    }

    val filteredKeys = remember(editedData.toMap(), search, typeFilter) {
        val q = search.trim().lowercase(Locale.US)
        editedData.keys.sorted().filter { k ->
            val v = editedData[k]
            val t = valueTypeLabel(v)
            val matchType = typeFilter == "all" || t == typeFilter
            val matchSearch = q.isEmpty() || k.lowercase(Locale.US).contains(q) || anyToJsonPretty(v).lowercase(Locale.US).contains(q)
            matchType && matchSearch
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("All Firestore Fields • ${user.effectiveName}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("${editedData.size} fields • users/${user.uid}", color = MovizColors.TextMuted, fontSize = 11.sp)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null, tint = MovizColors.TextSecondary) }
                }

                TabRow(selectedTabIndex = viewMode, containerColor = MovizColors.BgElevated, contentColor = MovizColors.Emerald) {
                    Tab(selected = viewMode == 0, onClick = { viewMode = 0 }, text = { Text("Fields Table", fontSize = 12.sp) })
                    Tab(selected = viewMode == 1, onClick = { viewMode = 1 }, text = { Text("Raw JSON", fontSize = 12.sp) })
                }

                if (viewMode == 1) {
                    val pretty = remember(editedData.toMap()) { anyToJsonPretty(editedData.toMap()) }
                    Column(modifier = Modifier.height(410.dp).verticalScroll(rememberScrollState())) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { copyToClipboard(context, "User JSON", pretty) }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text(" Copy JSON", fontSize = 11.sp)
                            }
                        }
                        Surface(color = MovizColors.BgPrimary, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(pretty, color = MovizColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.padding(10.dp))
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            placeholder = { Text("Filter field key or value...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = { showAddForm = !showAddForm }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                            Text("Field", fontSize = 11.sp)
                        }
                    }

                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("all", "string", "number", "boolean", "object", "array", "null").forEach { tf ->
                            FilterChip(
                                selected = typeFilter == tf,
                                onClick = { typeFilter = tf },
                                label = { Text(tf.uppercase(Locale.US), fontSize = 10.sp) }
                            )
                        }
                    }

                    if (showAddForm) {
                        Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.4f))) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Add New Field", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                OutlinedTextField(value = newKey, onValueChange = { newKey = it }, label = { Text("Field Key") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf("string", "number", "boolean", "object", "array", "null").forEach { t ->
                                        FilterChip(selected = newType == t, onClick = { newType = t }, label = { Text(t, fontSize = 10.sp) })
                                    }
                                }
                                if (newType != "null") {
                                    OutlinedTextField(value = newVal, onValueChange = { newVal = it }, label = { Text("Value") }, modifier = Modifier.fillMaxWidth())
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        val k = newKey.trim()
                                        if (k.isBlank()) return@Button
                                        try {
                                            editedData[k] = parseFieldValueInput(newVal, newType)
                                            deletedKeys = deletedKeys - k
                                            newKey = ""; newVal = ""; showAddForm = false; parseError = null
                                        } catch (e: Exception) {
                                            parseError = "Invalid $newType: ${e.message}"
                                        }
                                    }) { Text("Add", fontSize = 11.sp) }
                                    TextButton(onClick = { showAddForm = false }) { Text("Cancel", fontSize = 11.sp) }
                                }
                            }
                        }
                    }

                    parseError?.let { Text(it, color = MovizColors.Red, fontSize = 11.sp) }

                    LazyColumn(modifier = Modifier.fillMaxWidth().height(340.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(filteredKeys, key = { it }) { key ->
                            val value = editedData[key]
                            val type = valueTypeLabel(value)
                            val isExpanded = expandedKeys.contains(key)
                            val isEditing = editingKey == key

                            Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, border = BorderStroke(1.dp, MovizColors.Border)) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                            Text(key, color = MovizColors.Emerald, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            StatusBadge(text = type, color = MovizColors.Sky)
                                        }
                                        Row {
                                            IconButton(onClick = { copyToClipboard(context, key, anyToJsonPretty(value)) }, modifier = Modifier.size(28.dp)) {
                                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = MovizColors.TextSecondary, modifier = Modifier.size(14.dp))
                                            }
                                            if (key != "uid") {
                                                IconButton(onClick = {
                                                    editingKey = key
                                                    editValueType = type
                                                    editValueText = if (type == "object" || type == "array") anyToJsonPretty(value) else (value?.toString() ?: "")
                                                }, modifier = Modifier.size(28.dp)) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MovizColors.Sky, modifier = Modifier.size(14.dp))
                                                }
                                                IconButton(onClick = {
                                                    editedData.remove(key)
                                                    deletedKeys = deletedKeys + key
                                                }, modifier = Modifier.size(28.dp)) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red, modifier = Modifier.size(14.dp))
                                                }
                                            }
                                        }
                                    }

                                    if (isEditing) {
                                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            listOf("string", "number", "boolean", "object", "array", "null").forEach { t ->
                                                FilterChip(selected = editValueType == t, onClick = { editValueType = t }, label = { Text(t, fontSize = 10.sp) })
                                            }
                                        }
                                        if (editValueType != "null") {
                                            OutlinedTextField(value = editValueText, onValueChange = { editValueText = it }, modifier = Modifier.fillMaxWidth())
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(onClick = {
                                                try {
                                                    editedData[key] = parseFieldValueInput(editValueText, editValueType)
                                                    deletedKeys = deletedKeys - key
                                                    editingKey = null; parseError = null
                                                } catch (e: Exception) {
                                                    parseError = "Invalid $editValueType: ${e.message}"
                                                }
                                            }) { Text("Apply", fontSize = 11.sp) }
                                            TextButton(onClick = { editingKey = null }) { Text("Cancel", fontSize = 11.sp) }
                                        }
                                    } else if (type == "boolean") {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                            Text(if (value == true) "true" else "false", color = if (value == true) MovizColors.Emerald else MovizColors.Amber, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                                            if (key != "uid") {
                                                Switch(
                                                    checked = value == true,
                                                    onCheckedChange = { editedData[key] = it },
                                                    colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald)
                                                )
                                            }
                                        }
                                    } else if (type == "object" || type == "array") {
                                        val countLabel = if (value is List<*>) "Array (${value.size} items)" else "Object (${(value as? Map<*, *>)?.size ?: 0} keys)"
                                        Row(modifier = Modifier.clickable {
                                            expandedKeys = if (isExpanded) expandedKeys - key else expandedKeys + key
                                        }, verticalAlignment = Alignment.CenterVertically) {
                                            Icon(if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(16.dp))
                                            Text(countLabel, color = MovizColors.Amber, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                        }
                                        if (isExpanded) {
                                            Surface(color = MovizColors.BgPrimary, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                                                Text(anyToJsonPretty(value), color = MovizColors.TextSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.sp, modifier = Modifier.padding(8.dp))
                                            }
                                        }
                                    } else {
                                        Text(value?.toString() ?: "null", color = MovizColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MovizColors.Border)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (changesCount > 0) "$changesCount change(s) pending" else "No pending changes",
                        color = if (changesCount > 0) MovizColors.Amber else MovizColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (changesCount > 0) {
                            OutlinedButton(onClick = {
                                editedData.clear()
                                editedData.putAll(initialFields)
                                deletedKeys = emptySet()
                                editingKey = null
                            }) {
                                Icon(Icons.Default.Undo, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text(" Reset", fontSize = 11.sp)
                            }
                        }
                        Button(
                            onClick = {
                                val delta = mutableMapOf<String, Any?>()
                                editedData.forEach { (k, v) ->
                                    if (!initialFields.containsKey(k) || initialFields[k] != v) {
                                        delta[k] = v
                                    }
                                }
                                deletedKeys.forEach { dk -> delta[dk] = "__DELETE_FIELD__" }
                                if (delta.isNotEmpty()) onSaveUserFields(delta)
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                            Text(" Stage to User", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// ==================== 5. CHUNK_META/VERSIONS INSPECTOR & CLEANUP DIALOG ====================

@Composable
fun ChunkMetaDocDialog(
    chunkMetaDoc: Map<String, Any?>,
    isLoading: Boolean,
    isSaving: Boolean,
    onRefresh: () -> Unit,
    onSave: (Map<String, Any?>, Set<String>, () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { onRefresh() }

    val edited = remember(chunkMetaDoc) { mutableStateMapOf<String, Any?>().apply { putAll(chunkMetaDoc) } }
    var deletedKeys by remember(chunkMetaDoc) { mutableStateOf(setOf<String>()) }
    var viewMode by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var expandedKeys by remember { mutableStateOf(setOf<String>()) }
    var nestedSearch by remember { mutableStateOf(mapOf<String, String>()) }
    var editingKey by remember { mutableStateOf<String?>(null) }
    var editText by remember { mutableStateOf("") }
    var editType by remember { mutableStateOf("string") }
    var showAddForm by remember { mutableStateOf(false) }
    var newKey by remember { mutableStateOf("") }
    var newVal by remember { mutableStateOf("") }
    var newType by remember { mutableStateOf("string") }
    var errText by remember { mutableStateOf<String?>(null) }

    val legacyDotKeys = remember(edited.toMap()) {
        edited.keys.filter { it.startsWith("users.") && it != "users" }
    }
    val duplicateChunkKeys = remember(edited.toMap()) {
        edited.keys.filter { it.startsWith("content_chunk_") }
    }

    val changesCount = remember(edited.toMap(), deletedKeys, chunkMetaDoc) {
        var c = deletedKeys.size
        edited.forEach { (k, v) -> if (!chunkMetaDoc.containsKey(k) || chunkMetaDoc[k] != v) c++ }
        c
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("chunk_meta/versions Inspector", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("${edited.size} top-level keys", color = MovizColors.TextMuted, fontSize = 11.sp)
                    }
                    Row {
                        IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = MovizColors.Emerald) }
                        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close", tint = MovizColors.TextSecondary) }
                    }
                }

                if (duplicateChunkKeys.isNotEmpty()) {
                    OutlinedButton(
                        onClick = {
                            duplicateChunkKeys.forEach { k ->
                                edited.remove(k)
                                deletedKeys = deletedKeys + k
                            }
                        },
                        border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Remove ${duplicateChunkKeys.size} Duplicate content_chunk_* Keys", color = MovizColors.Amber, fontSize = 11.sp) }
                }

                if (legacyDotKeys.isNotEmpty()) {
                    @Suppress("UNCHECKED_CAST")
                    OutlinedButton(
                        onClick = {
                            val mergedUsers = ((edited["users"] as? Map<String, Any?>) ?: emptyMap()).toMutableMap()
                            legacyDotKeys.forEach { dotKey ->
                                val uid = dotKey.removePrefix("users.")
                                val v = edited[dotKey]
                                if (!mergedUsers.containsKey(uid)) mergedUsers[uid] = v
                                edited.remove(dotKey)
                                deletedKeys = deletedKeys + dotKey
                            }
                            edited["users"] = mergedUsers
                        },
                        border = BorderStroke(1.dp, MovizColors.Sky.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Merge ${legacyDotKeys.size} Legacy users.* Dot Fields", color = MovizColors.Sky, fontSize = 11.sp) }
                }

                TabRow(selectedTabIndex = viewMode, containerColor = MovizColors.BgElevated, contentColor = MovizColors.Emerald) {
                    Tab(selected = viewMode == 0, onClick = { viewMode = 0 }, text = { Text("Fields Table", fontSize = 12.sp) })
                    Tab(selected = viewMode == 1, onClick = { viewMode = 1 }, text = { Text("Raw JSON", fontSize = 12.sp) })
                }

                if (isLoading) {
                    Box(modifier = Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MovizColors.Emerald)
                    }
                } else if (viewMode == 1) {
                    val pretty = remember(edited.toMap()) { anyToJsonPretty(edited.toMap()) }
                    Column(modifier = Modifier.height(340.dp).verticalScroll(rememberScrollState())) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { copyToClipboard(context, "ChunkMeta JSON", pretty) }) { Text("Copy JSON", fontSize = 11.sp) }
                        }
                        Surface(color = MovizColors.BgPrimary, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(pretty, color = MovizColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 10.sp, modifier = Modifier.padding(10.dp))
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = search, onValueChange = { search = it }, placeholder = { Text("Search keys...") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { showAddForm = !showAddForm }) { Text("+ Field", fontSize = 11.sp) }
                    }
                    if (showAddForm) {
                        Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(value = newKey, onValueChange = { newKey = it }, label = { Text("Key") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf("string", "number", "boolean", "object", "array", "null").forEach { t ->
                                        FilterChip(selected = newType == t, onClick = { newType = t }, label = { Text(t, fontSize = 10.sp) })
                                    }
                                }
                                if (newType != "null") OutlinedTextField(value = newVal, onValueChange = { newVal = it }, label = { Text("Value") }, modifier = Modifier.fillMaxWidth())
                                Button(onClick = {
                                    if (newKey.isBlank()) return@Button
                                    try {
                                        edited[newKey.trim()] = parseFieldValueInput(newVal, newType)
                                        deletedKeys = deletedKeys - newKey.trim()
                                        newKey = ""; newVal = ""; showAddForm = false; errText = null
                                    } catch (e: Exception) { errText = e.message }
                                }) { Text("Add Field", fontSize = 11.sp) }
                            }
                        }
                    }
                    errText?.let { Text(it, color = MovizColors.Red, fontSize = 11.sp) }

                    val keys = remember(edited.toMap(), search) {
                        val q = search.trim().lowercase(Locale.US)
                        edited.keys.sorted().filter { q.isEmpty() || it.lowercase(Locale.US).contains(q) }
                    }
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(keys, key = { it }) { k ->
                            val v = edited[k]
                            val type = valueTypeLabel(v)
                            val isExp = expandedKeys.contains(k)
                            Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                            Text(k, color = MovizColors.Emerald, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            StatusBadge(text = type, color = MovizColors.Sky)
                                        }
                                        Row {
                                            IconButton(onClick = {
                                                editingKey = k; editType = type
                                                editText = if (type == "object" || type == "array") anyToJsonPretty(v) else (v?.toString() ?: "")
                                            }, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.Edit, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(14.dp)) }
                                            IconButton(onClick = { edited.remove(k); deletedKeys = deletedKeys + k }, modifier = Modifier.size(28.dp)) {
                                                Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                    }
                                    if (editingKey == k) {
                                        OutlinedTextField(value = editText, onValueChange = { editText = it }, modifier = Modifier.fillMaxWidth())
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(onClick = {
                                                try {
                                                    edited[k] = parseFieldValueInput(editText, editType)
                                                    deletedKeys = deletedKeys - k
                                                    editingKey = null; errText = null
                                                } catch (e: Exception) { errText = e.message }
                                            }) { Text("Apply", fontSize = 11.sp) }
                                            TextButton(onClick = { editingKey = null }) { Text("Cancel", fontSize = 11.sp) }
                                        }
                                    } else if (type == "object" || type == "array") {
                                        Row(modifier = Modifier.clickable { expandedKeys = if (isExp) expandedKeys - k else expandedKeys + k }, verticalAlignment = Alignment.CenterVertically) {
                                            Icon(if (isExp) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(15.dp))
                                            Text(if (v is Map<*, *>) "Object (${v.size} entries)" else "Array (${(v as? List<*>)?.size ?: 0})", color = MovizColors.Amber, fontSize = 11.sp)
                                        }
                                        if (isExp) {
                                            if (v is Map<*, *> && v.size > 5) {
                                                OutlinedTextField(
                                                    value = nestedSearch[k].orEmpty(),
                                                    onValueChange = { nestedSearch = nestedSearch + (k to it) },
                                                    placeholder = { Text("Filter $k entries...") },
                                                    singleLine = true,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                            val displayObj = if (v is Map<*, *> && !nestedSearch[k].isNullOrBlank()) {
                                                val nq = nestedSearch[k]!!.lowercase(Locale.US)
                                                v.filter { (sk, sv) -> sk.toString().lowercase(Locale.US).contains(nq) || sv.toString().lowercase(Locale.US).contains(nq) }
                                            } else v
                                            Surface(color = MovizColors.BgPrimary, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp).verticalScroll(rememberScrollState())) {
                                                Text(anyToJsonPretty(displayObj), color = MovizColors.TextSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.sp, modifier = Modifier.padding(8.dp))
                                            }
                                        }
                                    } else {
                                        Text(v?.toString() ?: "null", color = MovizColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MovizColors.Border)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (changesCount > 0) "$changesCount change(s)" else "In sync", color = if (changesCount > 0) MovizColors.Amber else MovizColors.TextMuted, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (changesCount > 0) {
                            OutlinedButton(onClick = { edited.clear(); edited.putAll(chunkMetaDoc); deletedKeys = emptySet() }) { Text("Reset", fontSize = 11.sp) }
                        }
                        Button(
                            onClick = { onSave(edited.toMap(), deletedKeys, onDismiss) },
                            enabled = !isSaving,
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                        ) { Text(if (isSaving) "Saving..." else "Save to Firestore", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}

// ==================== 6. GOOGLE CONTACTS COMPARE & BATCH SYNC DIALOG ====================

@Composable
fun GoogleContactsCompareDialog(
    config: GoogleContactsConfig,
    report: ContactsComparisonReport?,
    isComparing: Boolean,
    isSyncing: Boolean,
    syncProgress: String?,
    onRefreshCompare: () -> Unit,
    onSyncSelected: (List<UserProfile>) -> Unit,
    onSyncPendingQueue: () -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Mismatches, 1 = Missing, 2 = Synced
    var search by remember { mutableStateOf("") }
    var selectedUids by remember { mutableStateOf(setOf<String>()) }

    LaunchedEffect(Unit) {
        if (report == null && !isComparing) onRefreshCompare()
    }

    val currentList: List<ContactComparisonItem> = remember(report, activeTab, search) {
        val base = when (activeTab) {
            0 -> report?.mismatches.orEmpty()
            1 -> report?.missing.orEmpty()
            else -> report?.synced.orEmpty()
        }
        val q = search.trim().lowercase(Locale.US)
        if (q.isEmpty()) base else base.filter {
            it.user.effectiveName.lowercase(Locale.US).contains(q) ||
                it.phone.lowercase(Locale.US).contains(q) ||
                it.currentGoogleName.lowercase(Locale.US).contains(q) ||
                it.expectedTargetName.lowercase(Locale.US).contains(q)
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = MovizColors.Emerald)
                        Column {
                            Text("Google Contacts Verification", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(
                                text = if (config.connected) "Connected: ${config.email ?: "wmoviznow@gmail.com"}" else "Not authorized (Check Web Auth)",
                                color = if (config.connected) MovizColors.Emerald else MovizColors.Amber,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Row {
                        IconButton(onClick = onRefreshCompare, enabled = !isComparing && !isSyncing) {
                            Icon(Icons.Default.Refresh, contentDescription = "Rescan", tint = MovizColors.Emerald)
                        }
                        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close", tint = MovizColors.TextSecondary) }
                    }
                }

                if (config.pendingSyncUids.isNotEmpty()) {
                    Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.Amber.copy(alpha = 0.14f), border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.4f))) {
                        Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${config.pendingSyncUids.size} pending in auto-retry queue", color = MovizColors.Amber, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Button(
                                onClick = onSyncPendingQueue,
                                enabled = !isSyncing,
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Amber, contentColor = Color.Black),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) { Text("Sync Queue", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }

                TabRow(selectedTabIndex = activeTab, containerColor = MovizColors.BgElevated, contentColor = MovizColors.Emerald) {
                    Tab(selected = activeTab == 0, onClick = { activeTab = 0; selectedUids = emptySet() }, text = {
                        Text("Mismatch (${report?.mismatches?.size ?: 0})", fontSize = 11.sp, color = MovizColors.Amber)
                    })
                    Tab(selected = activeTab == 1, onClick = { activeTab = 1; selectedUids = emptySet() }, text = {
                        Text("Missing (${report?.missing?.size ?: 0})", fontSize = 11.sp, color = MovizColors.Red)
                    })
                    Tab(selected = activeTab == 2, onClick = { activeTab = 2; selectedUids = emptySet() }, text = {
                        Text("Synced (${report?.synced?.size ?: 0})", fontSize = 11.sp, color = MovizColors.Emerald)
                    })
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = search, onValueChange = { search = it }, placeholder = { Text("Search name, phone, prefix...") }, singleLine = true, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        selectedUids = if (selectedUids.size == currentList.size) emptySet() else currentList.map { it.user.uid }.toSet()
                    }) { Text(if (selectedUids.size == currentList.size && currentList.isNotEmpty()) "None" else "All", fontSize = 11.sp) }
                }

                if (isComparing || isSyncing) {
                    Box(modifier = Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(color = MovizColors.Emerald)
                            Text(syncProgress ?: if (isSyncing) "Batch syncing contacts..." else "Scanning Google Contacts...", color = MovizColors.TextSecondary, fontSize = 12.sp)
                        }
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(currentList, key = { it.user.uid }) { item ->
                            val checked = selectedUids.contains(item.user.uid)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (checked) MovizColors.Emerald.copy(alpha = 0.08f) else MovizColors.BgElevated,
                                border = BorderStroke(1.dp, if (checked) MovizColors.Emerald else MovizColors.Border),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    selectedUids = if (checked) selectedUids - item.user.uid else selectedUids + item.user.uid
                                }
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Checkbox(checked = checked, onCheckedChange = {
                                        selectedUids = if (checked) selectedUids - item.user.uid else selectedUids + item.user.uid
                                    }, colors = CheckboxDefaults.colors(checkedColor = MovizColors.Emerald))
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("${item.user.effectiveName} • ${item.normalizedPhone.ifBlank { item.phone }}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(item.changeReason, color = MovizColors.Amber, fontSize = 11.sp)
                                        Text("Current: ${item.currentGoogleName}", color = MovizColors.TextMuted, fontSize = 11.sp)
                                        Text("Target: ${item.expectedTargetName}", color = MovizColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${selectedUids.size} selected", color = MovizColors.TextSecondary, fontSize = 12.sp)
                    Button(
                        onClick = {
                            val users = currentList.filter { selectedUids.contains(it.user.uid) }.map { it.user }
                            onSyncSelected(users)
                            selectedUids = emptySet()
                        },
                        enabled = selectedUids.isNotEmpty() && !isSyncing && !isComparing,
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Sync Selected (${selectedUids.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ==================== 7. ADD OR CLAIM USER DIALOG ====================

@Composable
fun AddOrClaimUserDialog(
    currentAdmin: UserProfile?,
    allUsers: List<UserProfile>,
    onDismiss: () -> Unit,
    onCreateOrClaim: (
        email: String,
        displayName: String,
        phone: String?,
        city: String?,
        role: String,
        status: String,
        expiryDate: String?,
        claimUserUid: String?
    ) -> Unit
) {
    val isManager = currentAdmin?.role == "user_manager" || currentAdmin?.role == "manager"
    var managerTab by remember { mutableIntStateOf(if (isManager) 0 else 1) } // 0 = Claim Pending, 1 = Create/Update
    var claimSearch by remember { mutableStateOf("") }
    var selectedPendingUser by remember { mutableStateOf<UserProfile?>(null) }

    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(if (isManager) "vip" else "vip") }
    var status by remember { mutableStateOf("active") }
    var expiryDate by remember { mutableStateOf(ChunkCodec.toDateInputYmd(ChunkCodec.extendExpiryIso(null, 1))) }

    val pendingCandidates = remember(allUsers, claimSearch) {
        val q = claimSearch.trim().lowercase(Locale.US)
        allUsers.filter { u ->
            u.status == "pending" && u.managedBy.isNullOrBlank() && u.role != "owner" && u.role != "admin" &&
                (q.isEmpty() || u.effectiveName.lowercase(Locale.US).contains(q) ||
                    u.phone.orEmpty().lowercase(Locale.US).contains(q) ||
                    u.email.lowercase(Locale.US).contains(q))
        }.take(20)
    }

    val existingMatch = remember(allUsers, phone, email, managerTab) {
        if (managerTab == 0) null else {
            val std = ChunkCodec.standardizePhone(phone)
            val em = email.trim().lowercase(Locale.US)
            allUsers.find { u ->
                (std.isNotBlank() && ChunkCodec.standardizePhone(u.phone) == std) ||
                    (em.isNotBlank() && u.email.trim().lowercase(Locale.US) == em)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MovizColors.BgSurface,
        title = {
            Text(
                text = if (isManager) "Claim or Add User" else "Add / Update User Account",
                color = MovizColors.TextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isManager) {
                    TabRow(selectedTabIndex = managerTab, containerColor = MovizColors.BgElevated, contentColor = MovizColors.Emerald) {
                        Tab(selected = managerTab == 0, onClick = { managerTab = 0 }, text = { Text("Claim Pending", fontSize = 12.sp) })
                        Tab(selected = managerTab == 1, onClick = { managerTab = 1 }, text = { Text("Create New", fontSize = 12.sp) })
                    }
                }

                if (managerTab == 0) {
                    OutlinedTextField(
                        value = claimSearch,
                        onValueChange = { claimSearch = it },
                        label = { Text("Search pending user by phone/name/email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Column(modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        pendingCandidates.forEach { pu ->
                            val isSel = selectedPendingUser?.uid == pu.uid
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSel) MovizColors.Emerald.copy(alpha = 0.14f) else MovizColors.BgElevated,
                                border = BorderStroke(1.dp, if (isSel) MovizColors.Emerald else MovizColors.Border),
                                modifier = Modifier.fillMaxWidth().clickable { selectedPendingUser = pu }
                            ) {
                                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pu.effectiveName, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text("${pu.phone ?: "No phone"} • ${pu.email.ifBlank { pu.uid }}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                    }
                                    if (isSel) Icon(Icons.Default.Check, contentDescription = null, tint = MovizColors.Emerald)
                                }
                            }
                        }
                        if (pendingCandidates.isEmpty()) {
                            Text("No unclaimed pending users matching search.", color = MovizColors.TextMuted, fontSize = 12.sp)
                        }
                    }
                    if (selectedPendingUser != null) {
                        OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Override Name (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                } else {
                    if (existingMatch != null) {
                        Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.Amber.copy(alpha = 0.14f), border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.4f))) {
                            Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(16.dp))
                                Text("Matches existing: ${existingMatch.effectiveName}. Saving will update & whitelist!", color = MovizColors.Amber, fontSize = 11.sp)
                            }
                        }
                    }
                    OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("WhatsApp Phone (e.g. 03001234567)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Gmail / Email (Optional if phone)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                    val allowedRoles = if (isManager) listOf("vip", "basic", "user") else listOf("vip", "basic", "selected_content", "trial", "user", "user_manager", "content_manager", "manager", "admin")
                    Text("Role", color = MovizColors.TextSecondary, fontSize = 11.sp)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        allowedRoles.forEach { r ->
                            FilterChip(selected = role == r, onClick = { role = r }, label = { Text(roleLabel(r), fontSize = 11.sp) })
                        }
                    }
                    Text("Status", color = MovizColors.TextSecondary, fontSize = 11.sp)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("active", "pending", "expired", "suspended").forEach { s ->
                            FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s.uppercase(Locale.US), fontSize = 11.sp) })
                        }
                    }
                    OutlinedTextField(value = expiryDate, onValueChange = { expiryDate = it }, label = { Text("Expiry (YYYY-MM-DD or Lifetime)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1 to "+1M", 3 to "+3M", 6 to "+6M", 12 to "+1Y").forEach { (m, lbl) ->
                            OutlinedButton(onClick = { expiryDate = ChunkCodec.toDateInputYmd(ChunkCodec.extendExpiryIso(null, m)); status = "active" }) {
                                Text(lbl, fontSize = 11.sp, color = MovizColors.Emerald)
                            }
                        }
                        OutlinedButton(onClick = { expiryDate = "Lifetime"; status = "active" }) {
                            Text("Lifetime", fontSize = 11.sp, color = MovizColors.Amber)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (managerTab == 0) {
                        val pu = selectedPendingUser ?: return@Button
                        onCreateOrClaim(pu.email, displayName, pu.phone, city.ifBlank { pu.city }, pu.role, "active", null, pu.uid)
                        onDismiss()
                    } else if (displayName.isNotBlank() || phone.isNotBlank() || email.isNotBlank()) {
                        onCreateOrClaim(email, displayName, phone.ifBlank { null }, city.ifBlank { null }, role, status, expiryDate.ifBlank { null }, null)
                        onDismiss()
                    }
                },
                enabled = (managerTab == 0 && selectedPendingUser != null) || (managerTab == 1 && (displayName.isNotBlank() || phone.isNotBlank() || email.isNotBlank())),
                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
            ) { Text(if (managerTab == 0) "Claim & Activate (+1M)" else if (existingMatch != null) "Update Existing" else "Create Account", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
