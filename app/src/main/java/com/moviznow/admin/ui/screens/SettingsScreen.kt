package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moviznow.admin.data.model.AppSettings
import com.moviznow.admin.data.model.BankAccount
import com.moviznow.admin.data.model.DEFAULT_ADMIN_TABS_ORDER
import com.moviznow.admin.data.model.EmailSettings
import com.moviznow.admin.data.model.SyncTargetAccount
import com.moviznow.admin.ui.components.MovizCard
import com.moviznow.admin.ui.components.MovizConfirmDialog
import com.moviznow.admin.ui.components.MovizFilterChip
import com.moviznow.admin.ui.components.MovizSectionHeader
import com.moviznow.admin.ui.components.MovizTextField
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.parseHexColor
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.util.UUID

@Composable
fun SettingsScreen(
    state: AdminUiState,
    onSaveSettings: (AppSettings) -> Unit,
    onTestSmtp: (EmailSettings, recipient: String) -> Unit,
    onLoadApkInfo: () -> Unit,
    onDeduplicateFcm: () -> Unit,
    onRefreshGmailStatus: () -> Unit,
    onSyncGmailTokenManual: (token: String, email: String?) -> Unit,
    onDisconnectGmail: () -> Unit,
    onTestBankSearch: () -> Unit
) {
    var draft by remember(state.appSettings) { mutableStateOf(state.appSettings) }
    var testEmailRecipient by remember { mutableStateOf(state.currentAdmin?.email.orEmpty()) }
    var editingBank by remember { mutableStateOf<BankAccount?>(null) }
    var editingTarget by remember { mutableStateOf<SyncTargetAccount?>(null) }
    var showManualGmailDialog by remember { mutableStateOf(false) }
    var confirmDisconnectGmail by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (state.adminApkInfo == null && state.userApkInfo == null) {
            onLoadApkInfo()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            MovizCard(borderColor = MovizColors.Emerald.copy(alpha = 0.5f)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Owner App Settings", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Bumps chunk_meta/versions settings timestamp automatically", color = MovizColors.TextSecondary, fontSize = 11.sp)
                    }
                    Button(
                        onClick = { onSaveSettings(draft) },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Save All", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        // 1. General & Branding
        item {
            MovizCard {
                MovizSectionHeader("General & Branding", icon = Icons.Default.Settings, accent = MovizColors.Emerald)
                MovizTextField(draft.headerText, { draft = draft.copy(headerText = it) }, "App Header Title")
                MovizTextField(draft.supportNumber, { draft = draft.copy(supportNumber = it) }, "Support WhatsApp Number")
                MovizTextField(draft.scrollingText, { draft = draft.copy(scrollingText = it) }, "Scrolling Ticker Announcement", singleLine = false)
                MovizTextField(draft.defaultAppImage, { draft = draft.copy(defaultAppImage = it) }, "Default App Poster / Share Image URL")
                MovizTextField(draft.whatsappChannelLink, { draft = draft.copy(whatsappChannelLink = it) }, "WhatsApp Channel Link")
                MovizTextField(draft.whatsappClipsLink, { draft = draft.copy(whatsappClipsLink = it) }, "WhatsApp Clips Group Link")
            }
        }

        // 2. Display Limits
        item {
            MovizCard {
                MovizSectionHeader("Display & Feed Limits", icon = Icons.Default.Tune, accent = MovizColors.Sky)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MovizTextField(
                        draft.itemsPerPage.toString(),
                        { draft = draft.copy(itemsPerPage = it.toIntOrNull() ?: 20) },
                        "Items/Page",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    MovizTextField(
                        draft.recentViewLimit.toString(),
                        { draft = draft.copy(recentViewLimit = it.toIntOrNull() ?: 10) },
                        "Recent Limit",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    MovizTextField(
                        draft.recommendedLimit.toString(),
                        { draft = draft.copy(recommendedLimit = it.toIntOrNull() ?: 10) },
                        "Rec Limit",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3. Maintenance Mode
        item {
            MovizCard(borderColor = if (draft.isMaintenanceModeEnabled) MovizColors.Red.copy(alpha = 0.6f) else MovizColors.Border) {
                MovizSectionHeader("Maintenance Mode", icon = Icons.Default.Build, accent = MovizColors.Red)
                SwitchRow("Enable Maintenance Lock", draft.isMaintenanceModeEnabled) { draft = draft.copy(isMaintenanceModeEnabled = it) }
                MovizTextField(draft.maintenanceMessage, { draft = draft.copy(maintenanceMessage = it) }, "Maintenance Notice", singleLine = false)
                MovizTextField(draft.maintenanceEndTime, { draft = draft.copy(maintenanceEndTime = it) }, "Estimated End Time (ISO or text)")
            }
        }

        // 4. Feature Toggles & Pricing
        item {
            MovizCard {
                MovizSectionHeader("Access Toggles & Pricing Fees", icon = Icons.Default.Tune, accent = MovizColors.Purple)
                SwitchRow("Enable Trial Access", draft.isTrialEnabled) { draft = draft.copy(isTrialEnabled = it) }
                SwitchRow("Enable Phone / WhatsApp Login", draft.isPhoneLoginEnabled) { draft = draft.copy(isPhoneLoginEnabled = it) }
                SwitchRow("Show Admin Contact", draft.isAdminContactEnabled) { draft = draft.copy(isAdminContactEnabled = it) }
                SwitchRow("Enable Payment / Orders", draft.isPaymentEnabled) { draft = draft.copy(isPaymentEnabled = it) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MovizTextField(draft.membershipFee.toInt().toString(), { draft = draft.copy(membershipFee = it.toDoubleOrNull() ?: 200.0) }, "VIP Fee", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    MovizTextField(draft.movieFee.toInt().toString(), { draft = draft.copy(movieFee = it.toDoubleOrNull() ?: 50.0) }, "Movie Fee", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    MovizTextField(draft.seasonFee.toInt().toString(), { draft = draft.copy(seasonFee = it.toDoubleOrNull() ?: 100.0) }, "Season Fee", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                MovizTextField(draft.accountTitle, { draft = draft.copy(accountTitle = it) }, "Legacy Fallback Account Title")
                MovizTextField(draft.accountNumber, { draft = draft.copy(accountNumber = it) }, "Legacy Fallback Account Number")
                MovizTextField(draft.paymentDetails, { draft = draft.copy(paymentDetails = it) }, "Payment Instructions", singleLine = false)
            }
        }

        // 5. Bank Accounts CRUD
        item {
            MovizCard {
                MovizSectionHeader(
                    title = "Bank Accounts (${draft.bankAccounts.size})",
                    icon = Icons.Default.AccountBalance,
                    accent = MovizColors.Emerald,
                    trailing = {
                        Button(
                            onClick = { editingBank = BankAccount(id = "bank_${UUID.randomUUID().toString().take(6)}") },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) { Text("+ Bank", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                )
                draft.bankAccounts.forEach { bank ->
                    Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated) {
                        Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(modifier = Modifier.size(18.dp).clip(RoundedCornerShape(5.dp)).background(parseHexColor(bank.color, MovizColors.Emerald)))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bank.name, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text("${bank.accountTitle} • ${bank.accountNumber}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                            }
                            if (bank.allowAutoApproval) StatusBadge("Auto-AI", MovizColors.Sky)
                            IconButton(onClick = { editingBank = bank }) { Icon(Icons.Default.Edit, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(16.dp)) }
                            IconButton(onClick = { draft = draft.copy(bankAccounts = draft.bankAccounts.filterNot { it.id == bank.id }) }) {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // 6. Email / SMTP / Resend Config
        item {
            val es = draft.emailSettings
            MovizCard(borderColor = MovizColors.Amber.copy(alpha = 0.35f)) {
                MovizSectionHeader("Email Delivery (SMTP / Resend)", icon = Icons.Default.Email, accent = MovizColors.Amber)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("auto", "resend", "smtp").forEach { prov ->
                        item { MovizFilterChip(es.emailProvider == prov, prov.uppercase(), { draft = draft.copy(emailSettings = es.copy(emailProvider = prov)) }, MovizColors.Amber) }
                    }
                }
                MovizTextField(es.resendApiKey, { draft = draft.copy(emailSettings = es.copy(resendApiKey = it)) }, "Resend API Key")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MovizTextField(es.smtpHost, { draft = draft.copy(emailSettings = es.copy(smtpHost = it)) }, "SMTP Host", modifier = Modifier.weight(2f))
                    MovizTextField(es.smtpPort.toString(), { draft = draft.copy(emailSettings = es.copy(smtpPort = it.toIntOrNull() ?: 587)) }, "Port", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                MovizTextField(es.smtpUser, { draft = draft.copy(emailSettings = es.copy(smtpUser = it)) }, "SMTP User")
                MovizTextField(es.smtpPass, { draft = draft.copy(emailSettings = es.copy(smtpPass = it)) }, "SMTP App Password")
                SwitchRow("SMTP SSL/TLS (port 465)", es.smtpSecure) { draft = draft.copy(emailSettings = es.copy(smtpSecure = it)) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MovizTextField(es.senderName, { draft = draft.copy(emailSettings = es.copy(senderName = it)) }, "Sender Name", modifier = Modifier.weight(1f))
                    MovizTextField(es.senderEmail, { draft = draft.copy(emailSettings = es.copy(senderEmail = it)) }, "Sender Email", modifier = Modifier.weight(1f))
                }
                SwitchRow("Auto Welcome Emails", es.enableWelcomeEmail) { draft = draft.copy(emailSettings = es.copy(enableWelcomeEmail = it)) }
                SwitchRow("Auto New Content Emails", es.enableNewContentEmail) { draft = draft.copy(emailSettings = es.copy(enableNewContentEmail = it)) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MovizTextField(testEmailRecipient, { testEmailRecipient = it }, "Test Recipient Email", modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { onTestSmtp(es, testEmailRecipient) }) {
                        Text("Test SMTP", color = MovizColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (!state.smtpTestResult.isNullOrBlank()) {
                    Text(state.smtpTestResult, color = if (state.smtpTestResult.startsWith("OK")) MovizColors.Emerald else MovizColors.Red, fontSize = 11.sp)
                }
            }
        }

        // 7. Gmail OAuth Token for AI Bank Verification
        item {
            MovizCard(borderColor = MovizColors.Sky.copy(alpha = 0.35f)) {
                MovizSectionHeader("Gmail AI Payment Connection", icon = Icons.Default.AutoAwesome, accent = MovizColors.Sky)
                Text(
                    state.gmailStatus?.let {
                        if (it.connected && it.isValid) "Connected: ${it.connectedEmail ?: "Valid"}" else "Not connected (${it.errorDetail ?: "Refresh required"})"
                    } ?: "Tap Refresh to check token status.",
                    color = MovizColors.TextSecondary,
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = onRefreshGmailStatus, modifier = Modifier.weight(1f)) { Text("Check Status", fontSize = 11.sp, color = MovizColors.Sky) }
                    OutlinedButton(onClick = onTestBankSearch, modifier = Modifier.weight(1f)) { Text("Test Search", fontSize = 11.sp, color = MovizColors.Emerald) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { showManualGmailDialog = true }, modifier = Modifier.weight(1f)) { Text("Manual Token", fontSize = 11.sp, color = MovizColors.Amber) }
                    OutlinedButton(onClick = { confirmDisconnectGmail = true }, modifier = Modifier.weight(1f)) { Text("Disconnect", fontSize = 11.sp, color = MovizColors.Red) }
                }
            }
        }

        // 8. Admin Panel Tabs Order & Visibility
        item {
            val orderedTabs = remember(draft.adminTabsOrder) {
                (draft.adminTabsOrder + DEFAULT_ADMIN_TABS_ORDER).distinct().filter { it != "Settings" }
            }
            MovizCard {
                MovizSectionHeader("Admin Tabs Visibility & Order", icon = Icons.Default.ViewList, accent = MovizColors.Indigo)
                orderedTabs.forEachIndexed { idx, tabId ->
                    val isHidden = draft.hiddenAdminTabs.contains(tabId)
                    Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated) {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(tabId, color = if (isHidden) MovizColors.TextMuted else MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = {
                                    if (idx > 0) {
                                        val mut = orderedTabs.toMutableList()
                                        val t = mut[idx]; mut[idx] = mut[idx - 1]; mut[idx - 1] = t
                                        draft = draft.copy(adminTabsOrder = mut)
                                    }
                                },
                                enabled = idx > 0,
                                modifier = Modifier.size(28.dp)
                            ) { Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = MovizColors.TextSecondary, modifier = Modifier.size(16.dp)) }
                            IconButton(
                                onClick = {
                                    if (idx < orderedTabs.lastIndex) {
                                        val mut = orderedTabs.toMutableList()
                                        val t = mut[idx]; mut[idx] = mut[idx + 1]; mut[idx + 1] = t
                                        draft = draft.copy(adminTabsOrder = mut)
                                    }
                                },
                                enabled = idx < orderedTabs.lastIndex,
                                modifier = Modifier.size(28.dp)
                            ) { Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = MovizColors.TextSecondary, modifier = Modifier.size(16.dp)) }
                            Switch(
                                checked = !isHidden,
                                onCheckedChange = { visible ->
                                    val nextHidden = if (visible) draft.hiddenAdminTabs - tabId else (draft.hiddenAdminTabs + tabId).distinct()
                                    draft = draft.copy(hiddenAdminTabs = nextHidden)
                                }
                            )
                        }
                    }
                }
            }
        }

        // 9. Service Accounts (Sync)
        item {
            val sa = draft.serviceAccounts
            MovizCard(borderColor = MovizColors.Cyan.copy(alpha = 0.35f)) {
                MovizSectionHeader(
                    title = "Sync Service Accounts (${sa.targets.size})",
                    icon = Icons.Default.Sync,
                    accent = MovizColors.Cyan,
                    trailing = {
                        OutlinedButton(onClick = {
                            editingTarget = SyncTargetAccount(id = "tgt_${UUID.randomUUID().toString().take(6)}", databaseId = "(default)")
                        }) { Text("+ Target", fontSize = 11.sp, color = MovizColors.Cyan) }
                    }
                )
                MovizTextField(sa.sourceKey, { draft = draft.copy(serviceAccounts = sa.copy(sourceKey = it)) }, "Source Service Account JSON", singleLine = false)
                sa.targets.forEach { tgt ->
                    Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated) {
                        Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tgt.title.ifBlank { "Unnamed Target" }, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text("DB: ${tgt.databaseId}", color = MovizColors.TextMuted, fontSize = 10.sp)
                            }
                            IconButton(onClick = { editingTarget = tgt }) { Icon(Icons.Default.Edit, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(16.dp)) }
                            IconButton(onClick = {
                                draft = draft.copy(serviceAccounts = sa.copy(targets = sa.targets.filterNot { it.id == tgt.id }))
                            }) { Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(16.dp)) }
                        }
                    }
                }
            }
        }

        // 10. APK Releases & FCM Deduplication
        item {
            MovizCard {
                MovizSectionHeader(
                    title = "Android APK & FCM Tools",
                    icon = Icons.Default.Android,
                    accent = MovizColors.Emerald,
                    trailing = {
                        IconButton(onClick = onLoadApkInfo) { Icon(Icons.Default.Refresh, contentDescription = null, tint = MovizColors.Emerald) }
                    }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MovizTextField(draft.apkVersion, { draft = draft.copy(apkVersion = it) }, "User APK Version", modifier = Modifier.weight(1f))
                    MovizTextField(draft.apkDownloadUrl, { draft = draft.copy(apkDownloadUrl = it) }, "User APK URL", modifier = Modifier.weight(2f))
                }
                state.userApkInfo?.let { info ->
                    Text("GitHub User Release: v${info.versionName} (code ${info.versionCode}) • ${info.size}", color = MovizColors.Sky, fontSize = 11.sp)
                }
                state.adminApkInfo?.let { info ->
                    Text("GitHub Admin Release: v${info.versionName} (code ${info.versionCode}) • ${info.size}", color = MovizColors.Emerald, fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = onDeduplicateFcm,
                    border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Notifications, contentDescription = null, tint = MovizColors.Amber, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Deduplicate FCM Token Registry", color = MovizColors.Amber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }

    editingBank?.let { b ->
        var name by remember(b) { mutableStateOf(b.name) }
        var title by remember(b) { mutableStateOf(b.accountTitle) }
        var number by remember(b) { mutableStateOf(b.accountNumber) }
        var color by remember(b) { mutableStateOf(b.color) }
        var iconUrl by remember(b) { mutableStateOf(b.iconUrl) }
        var autoApp by remember(b) { mutableStateOf(b.allowAutoApproval) }

        AlertDialog(
            onDismissRequest = { editingBank = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Bank Account", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MovizTextField(name, { name = it }, "Bank / Wallet Name")
                    MovizTextField(title, { title = it }, "Account Title")
                    MovizTextField(number, { number = it }, "Account Number / IBAN")
                    MovizTextField(color, { color = it }, "Badge Hex Color")
                    MovizTextField(iconUrl, { iconUrl = it }, "Icon URL (optional)")
                    SwitchRow("Allow AI Auto-Approval", autoApp) { autoApp = it }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            val built = b.copy(
                                name = name.trim(),
                                accountTitle = title.trim(),
                                accountNumber = number.trim(),
                                color = color.trim().ifBlank { "#10B981" },
                                labelColor = color.trim().ifBlank { "#10B981" },
                                iconUrl = iconUrl.trim(),
                                allowAutoApproval = autoApp
                            )
                            val exists = draft.bankAccounts.any { it.id == built.id }
                            draft = draft.copy(
                                bankAccounts = if (exists) draft.bankAccounts.map { if (it.id == built.id) built else it }
                                else draft.bankAccounts + built
                            )
                            editingBank = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color.Black)
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { OutlinedButton(onClick = { editingBank = null }) { Text("Cancel") } }
        )
    }

    editingTarget?.let { tgt ->
        var title by remember(tgt) { mutableStateOf(tgt.title) }
        var dbId by remember(tgt) { mutableStateOf(tgt.databaseId) }
        var key by remember(tgt) { mutableStateOf(tgt.key) }

        AlertDialog(
            onDismissRequest = { editingTarget = null },
            containerColor = MovizColors.BgSurface,
            title = { Text("Sync Target Database", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MovizTextField(title, { title = it }, "Display Name")
                    MovizTextField(dbId, { dbId = it }, "Firestore Database ID")
                    MovizTextField(key, { key = it }, "Target Service Account JSON", singleLine = false)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val built = tgt.copy(title = title.trim(), databaseId = dbId.trim().ifBlank { "(default)" }, key = key.trim())
                        val sa = draft.serviceAccounts
                        val exists = sa.targets.any { it.id == built.id }
                        val nextTargets = if (exists) sa.targets.map { if (it.id == built.id) built else it } else sa.targets + built
                        draft = draft.copy(serviceAccounts = sa.copy(targets = nextTargets))
                        editingTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Cyan, contentColor = Color.Black)
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { OutlinedButton(onClick = { editingTarget = null }) { Text("Cancel") } }
        )
    }

    if (showManualGmailDialog) {
        var token by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showManualGmailDialog = false },
            containerColor = MovizColors.BgSurface,
            title = { Text("Sync Gmail OAuth Refresh Token", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MovizTextField(email, { email = it }, "Gmail Address (optional)")
                    MovizTextField(token, { token = it }, "OAuth Refresh Token", singleLine = false)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSyncGmailTokenManual(token.trim(), email.trim().ifBlank { null })
                        showManualGmailDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Amber, contentColor = Color.Black)
                ) { Text("Sync Token", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { OutlinedButton(onClick = { showManualGmailDialog = false }) { Text("Cancel") } }
        )
    }

    if (confirmDisconnectGmail) {
        MovizConfirmDialog(
            title = "Disconnect Gmail AI?",
            message = "Remove the stored Gmail OAuth refresh token from server settings?",
            confirmLabel = "Disconnect",
            onConfirm = onDisconnectGmail,
            onDismiss = { confirmDisconnectGmail = false }
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = MovizColors.TextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald)
        )
    }
}
