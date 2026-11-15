package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moviznow.admin.data.model.AppSettings
import com.moviznow.admin.data.model.BankAccount
import com.moviznow.admin.data.model.EmailSettingsConfig
import com.moviznow.admin.data.model.ServiceAccountTarget
import com.moviznow.admin.data.model.ServiceAccountsConfig
import com.moviznow.admin.data.model.SyncDiffItem
import com.moviznow.admin.data.remote.ApiClient
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.util.UUID

private val ALL_ADMIN_TABS = listOf(
    "Dashboard", "Analytics", "Orders", "Content", "Collections", "Users",
    "UserManagers", "SelectedContent", "Income", "ErrorLinks",
    "ReportedLinks", "Notifications", "Requests", "Sync"
)

@Composable
fun SyncAndSettingsScreen(
    state: AdminUiState,
    onSaveSettings: (AppSettings) -> Unit,
    onCheckSyncStatus: (Int) -> Unit,
    onCompareDatabases: (Int, Boolean, Boolean) -> Unit,
    onPushSync: (String, Int, Boolean, Boolean, Map<String, List<String>>?) -> Unit,
    onPullSync: (String, Int, Boolean, Boolean, Map<String, List<String>>?) -> Unit,
    onRefreshGmailStatus: () -> Unit,
    onSyncGmailTokenManual: (String, String?) -> Unit,
    onTestBankSearch: () -> Unit,
    onDisconnectGmail: () -> Unit = {},
    onTestSmtp: (EmailSettingsConfig) -> Unit = {},
    onClearSmtpResult: () -> Unit = {},
    onClearSyncLogs: () -> Unit = {},
    onShowMessage: (String) -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    val isOwner = state.currentAdmin?.role == "owner"
    var selectedTab by remember(isOwner) { mutableIntStateOf(if (isOwner) 0 else 1) }
    val cur = state.appSettings

    var apiBaseUrl by remember { mutableStateOf(ApiClient.getBaseUrl()) }
    var headerText by remember(cur) { mutableStateOf(cur.headerText) }
    var defaultAppImage by remember(cur) { mutableStateOf(cur.defaultAppImage) }
    var scrollingText by remember(cur) { mutableStateOf(cur.scrollingText) }
    var itemsPerPage by remember(cur) { mutableStateOf(cur.itemsPerPage.toString()) }
    var recentViewLimit by remember(cur) { mutableStateOf(cur.recentViewLimit.toString()) }
    var recommendedLimit by remember(cur) { mutableStateOf(cur.recommendedLimit.toString()) }
    var membershipFee by remember(cur) { mutableStateOf(cur.membershipFee.toInt().toString()) }
    var movieFee by remember(cur) { mutableStateOf(cur.movieFee.toInt().toString()) }
    var seasonFee by remember(cur) { mutableStateOf(cur.seasonFee.toInt().toString()) }
    var supportNumber by remember(cur) { mutableStateOf(cur.supportNumber) }
    var accountTitle by remember(cur) { mutableStateOf(cur.accountTitle) }
    var accountNumber by remember(cur) { mutableStateOf(cur.accountNumber) }
    var paymentDetails by remember(cur) { mutableStateOf(cur.paymentDetails) }
    var whatsappChannelLink by remember(cur) { mutableStateOf(cur.whatsappChannelLink) }
    var whatsappClipsLink by remember(cur) { mutableStateOf(cur.whatsappClipsLink) }
    var bankAccounts by remember(cur) { mutableStateOf(cur.bankAccounts) }
    var editingBank by remember { mutableStateOf<BankAccount?>(null) }

    var maintenanceMode by remember(cur) { mutableStateOf(cur.isMaintenanceModeEnabled) }
    var maintenanceMsg by remember(cur) { mutableStateOf(cur.maintenanceMessage) }
    var maintenanceEndTime by remember(cur) { mutableStateOf(cur.maintenanceEndTime.orEmpty()) }
    var trialEnabled by remember(cur) { mutableStateOf(cur.isTrialEnabled) }
    var phoneLoginEnabled by remember(cur) { mutableStateOf(cur.isPhoneLoginEnabled) }
    var paymentEnabled by remember(cur) { mutableStateOf(cur.isPaymentEnabled) }
    var contactEnabled by remember(cur) { mutableStateOf(cur.isAdminContactEnabled) }

    // Email settings
    var resendApiKey by remember(cur) { mutableStateOf(cur.emailSettings.resendApiKey) }
    var smtpHost by remember(cur) { mutableStateOf(cur.emailSettings.smtpHost) }
    var smtpPort by remember(cur) { mutableStateOf(cur.emailSettings.smtpPort.toString()) }
    var smtpUser by remember(cur) { mutableStateOf(cur.emailSettings.smtpUser) }
    var smtpPass by remember(cur) { mutableStateOf(cur.emailSettings.smtpPass) }
    var smtpSecure by remember(cur) { mutableStateOf(cur.emailSettings.smtpSecure) }
    var senderName by remember(cur) { mutableStateOf(cur.emailSettings.senderName) }
    var senderEmail by remember(cur) { mutableStateOf(cur.emailSettings.senderEmail) }
    var enableWelcomeEmail by remember(cur) { mutableStateOf(cur.emailSettings.enableWelcomeEmail) }
    var enableNewContentEmail by remember(cur) { mutableStateOf(cur.emailSettings.enableNewContentEmail) }

    // Admin Tabs Order & Visibility
    var adminTabsOrder by remember(cur) {
        mutableStateOf((cur.adminTabsOrder + ALL_ADMIN_TABS).distinct())
    }
    var hiddenAdminTabs by remember(cur) { mutableStateOf(cur.hiddenAdminTabs) }

    // Service Accounts
    var sourceServiceKey by remember(cur) { mutableStateOf(cur.serviceAccounts.sourceKey) }
    var serviceTargets by remember(cur) { mutableStateOf(cur.serviceAccounts.targets) }
    var editingServiceTarget by remember { mutableStateOf<ServiceAccountTarget?>(null) }

    // Gmail AI
    var gmailTokenInput by remember { mutableStateOf("") }
    var gmailEmailInput by remember { mutableStateOf("") }

    // DB Sync states
    val syncTargets = remember(cur.serviceAccounts, state.rawSettingsData) {
        if (cur.serviceAccounts.targets.isNotEmpty()) {
            cur.serviceAccounts.targets.mapIndexed { idx, t ->
                idx to t.title.ifBlank { t.databaseId.ifBlank { "Target #${idx + 1}" } }
            }
        } else {
            @Suppress("UNCHECKED_CAST")
            val sa = state.rawSettingsData["serviceAccounts"] as? Map<String, Any?> ?: emptyMap()
            val list = sa["targets"] as? List<Map<String, Any?>> ?: emptyList()
            list.mapIndexed { idx, m ->
                val label = m["title"]?.toString()?.takeIf { it.isNotBlank() }
                    ?: m["name"]?.toString()?.takeIf { it.isNotBlank() }
                    ?: m["databaseId"]?.toString()?.takeIf { it.isNotBlank() }
                    ?: "Target #${idx + 1}"
                idx to label
            }.ifEmpty { listOf(0 to "Primary Target") }
        }
    }
    var selectedTargetIdx by remember { mutableIntStateOf(0) }
    var onlyPublished by remember { mutableStateOf(false) }
    var syncAllData by remember { mutableStateOf(false) }
    var syncModePreset by remember { mutableStateOf("changed") } // changed | missing | all
    var expandedDiffCollections by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedDiffIds by remember(state.syncDiffs) { mutableStateOf<Map<String, Set<String>>>(emptyMap()) }
    var inspectingDiff by remember { mutableStateOf<Pair<String, SyncDiffItem>?>(null) }

    fun buildCurrentEmailConfig(): EmailSettingsConfig = EmailSettingsConfig(
        resendApiKey = resendApiKey.trim(),
        smtpHost = smtpHost.trim().ifBlank { "smtp.gmail.com" },
        smtpPort = smtpPort.toIntOrNull() ?: 587,
        smtpUser = smtpUser.trim(),
        smtpPass = smtpPass,
        smtpSecure = smtpSecure,
        senderName = senderName.trim().ifBlank { "MovizNow" },
        senderEmail = senderEmail.trim(),
        enableWelcomeEmail = enableWelcomeEmail,
        enableNewContentEmail = enableNewContentEmail
    )

    Column(modifier = Modifier.fillMaxSize()) {
        if (isOwner) {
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
                listOf("App Settings", "DB Sync").forEachIndexed { idx, label ->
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

        if (isOwner && selectedTab == 0) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("General & Branding", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                OutlinedTextField(
                    value = apiBaseUrl,
                    onValueChange = {
                        apiBaseUrl = it
                        ApiClient.setBaseUrl(it)
                    },
                    label = { Text("Backend Server URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = headerText, onValueChange = { headerText = it }, label = { Text("Site / App Title") }, singleLine = true, modifier = Modifier.weight(1.5f))
                    OutlinedTextField(value = itemsPerPage, onValueChange = { itemsPerPage = it }, label = { Text("Per Page") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.8f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = recentViewLimit, onValueChange = { recentViewLimit = it }, label = { Text("Recent Limit") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = recommendedLimit, onValueChange = { recommendedLimit = it }, label = { Text("Recommended Limit") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = defaultAppImage, onValueChange = { defaultAppImage = it }, label = { Text("Default App Poster / Image URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = scrollingText, onValueChange = { scrollingText = it }, label = { Text("Scrolling Marquee Banner Text") }, minLines = 2, modifier = Modifier.fillMaxWidth())

                HorizontalDivider(color = MovizColors.Border)
                Text("Pricing & Payment Details", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = membershipFee, onValueChange = { membershipFee = it }, label = { Text("VIP Fee") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = movieFee, onValueChange = { movieFee = it }, label = { Text("Movie Fee") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = seasonFee, onValueChange = { seasonFee = it }, label = { Text("Season Fee") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }

                OutlinedTextField(value = supportNumber, onValueChange = { supportNumber = it }, label = { Text("Support WhatsApp Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = accountTitle, onValueChange = { accountTitle = it }, label = { Text("Legacy Acct Title") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = accountNumber, onValueChange = { accountNumber = it }, label = { Text("Legacy Acct Number") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = paymentDetails, onValueChange = { paymentDetails = it }, label = { Text("Payment Instructions / Details") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = whatsappChannelLink, onValueChange = { whatsappChannelLink = it }, label = { Text("WhatsApp Channel Link") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = whatsappClipsLink, onValueChange = { whatsappClipsLink = it }, label = { Text("WhatsApp Clips Group Link") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                HorizontalDivider(color = MovizColors.Border)
                Text("Feature Toggles & Maintenance", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                SettingToggleRow("Maintenance Mode", maintenanceMode) { maintenanceMode = it }
                if (maintenanceMode) {
                    OutlinedTextField(value = maintenanceMsg, onValueChange = { maintenanceMsg = it }, label = { Text("Maintenance Message") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = maintenanceEndTime, onValueChange = { maintenanceEndTime = it }, label = { Text("Maintenance End Time (ISO or YYYY-MM-DD HH:MM)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                SettingToggleRow("Enable Free Trial", trialEnabled) { trialEnabled = it }
                SettingToggleRow("Enable Phone Login", phoneLoginEnabled) { phoneLoginEnabled = it }
                SettingToggleRow("Enable Payments", paymentEnabled) { paymentEnabled = it }
                SettingToggleRow("Enable Admin Contact", contactEnabled) { contactEnabled = it }

                HorizontalDivider(color = MovizColors.Border)

                // Bank Accounts CRUD
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Bank Accounts (${bankAccounts.size})", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    OutlinedButton(onClick = {
                        editingBank = BankAccount(id = "bank_${UUID.randomUUID().toString().take(8)}")
                    }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Add Bank", fontSize = 12.sp)
                    }
                }
                bankAccounts.forEach { bank ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MovizColors.BgSurface,
                        border = BorderStroke(1.dp, MovizColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(bank.name, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text("${bank.accountTitle} • ${bank.accountNumber}", color = MovizColors.TextSecondary, fontSize = 12.sp)
                                StatusBadge(
                                    text = if (bank.allowAutoApproval) "AUTO-APPROVAL ON" else "MANUAL ONLY",
                                    color = if (bank.allowAutoApproval) MovizColors.Emerald else MovizColors.Amber
                                )
                            }
                            IconButton(onClick = { editingBank = bank }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MovizColors.TextSecondary)
                            }
                            IconButton(onClick = { bankAccounts = bankAccounts.filterNot { it.id == bank.id } }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red)
                            }
                        }
                    }
                }

                HorizontalDivider(color = MovizColors.Border)

                // Email / Resend / SMTP Settings
                Text("Email / Resend / SMTP Settings", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                OutlinedTextField(value = resendApiKey, onValueChange = { resendApiKey = it }, label = { Text("Resend API Key (Priority if set)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = smtpHost, onValueChange = { smtpHost = it }, label = { Text("SMTP Host") }, singleLine = true, modifier = Modifier.weight(1.5f))
                    OutlinedTextField(value = smtpPort, onValueChange = { smtpPort = it }, label = { Text("Port") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.7f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = smtpUser, onValueChange = { smtpUser = it }, label = { Text("SMTP User / Email") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = smtpPass, onValueChange = { smtpPass = it }, label = { Text("SMTP App Password") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = senderName, onValueChange = { senderName = it }, label = { Text("Sender Name") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = senderEmail, onValueChange = { senderEmail = it }, label = { Text("Sender Email") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                SettingToggleRow("SMTP Secure (SSL/TLS Port 465)", smtpSecure) { smtpSecure = it }
                SettingToggleRow("Enable Welcome Emails", enableWelcomeEmail) { enableWelcomeEmail = it }
                SettingToggleRow("Enable New Content Emails", enableNewContentEmail) { enableNewContentEmail = it }

                OutlinedButton(
                    onClick = { onTestSmtp(buildCurrentEmailConfig()) },
                    enabled = !state.isTestingSmtp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (state.isTestingSmtp) {
                        CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = MovizColors.Emerald)
                        Text(" Testing Email Connection...", fontSize = 12.sp)
                    } else {
                        Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text(" Test Email / SMTP Connection", fontSize = 12.sp)
                    }
                }
                state.smtpTestResult?.let { res ->
                    val col = if (res.success) MovizColors.Emerald else MovizColors.Red
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = col.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, col.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(res.message, color = col, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            IconButton(onClick = onClearSmtpResult, modifier = Modifier.size(22.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = col, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }

                HorizontalDivider(color = MovizColors.Border)

                // Admin Panel Tabs Order & Visibility
                Text("Admin Tabs Order & Visibility (${adminTabsOrder.size})", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Controls drawer tab ordering and non-owner visibility across Web & Android Admin.", color = MovizColors.TextSecondary, fontSize = 11.sp)
                adminTabsOrder.forEachIndexed { idx, tabId ->
                    val isVisible = !hiddenAdminTabs.contains(tabId)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MovizColors.BgSurface,
                        border = BorderStroke(1.dp, MovizColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${idx + 1}. $tabId", color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        if (idx > 0) {
                                            val mut = adminTabsOrder.toMutableList()
                                            val tmp = mut[idx - 1]
                                            mut[idx - 1] = mut[idx]
                                            mut[idx] = tmp
                                            adminTabsOrder = mut
                                        }
                                    },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = {
                                        if (idx < adminTabsOrder.lastIndex) {
                                            val mut = adminTabsOrder.toMutableList()
                                            val tmp = mut[idx + 1]
                                            mut[idx + 1] = mut[idx]
                                            mut[idx] = tmp
                                            adminTabsOrder = mut
                                        }
                                    },
                                    enabled = idx < adminTabsOrder.lastIndex,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", modifier = Modifier.size(16.dp))
                                }
                                Switch(
                                    checked = isVisible,
                                    onCheckedChange = { checked ->
                                        hiddenAdminTabs = if (checked) hiddenAdminTabs - tabId else (hiddenAdminTabs + tabId).distinct()
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MovizColors.Border)

                // Service Accounts Editor (for DB Sync)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Database Sync Service Accounts", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    OutlinedButton(onClick = {
                        editingServiceTarget = ServiceAccountTarget(id = "tgt_${UUID.randomUUID().toString().take(8)}")
                    }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text(" Add Target", fontSize = 11.sp)
                    }
                }
                OutlinedTextField(
                    value = sourceServiceKey,
                    onValueChange = { sourceServiceKey = it },
                    label = { Text("Source Firebase Service Account JSON") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                serviceTargets.forEach { tgt ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MovizColors.BgSurface,
                        border = BorderStroke(1.dp, MovizColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tgt.title.ifBlank { "Unnamed Target" }, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text("DB ID: ${tgt.databaseId} • Key: ${if (tgt.key.isBlank()) "Empty" else "${tgt.key.length} chars"}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                            }
                            IconButton(onClick = { editingServiceTarget = tgt }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Target", tint = MovizColors.TextSecondary)
                            }
                            IconButton(onClick = { serviceTargets = serviceTargets.filterNot { it.id == tgt.id } }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete Target", tint = MovizColors.Red)
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        onSaveSettings(
                            cur.copy(
                                headerText = headerText.trim(),
                                defaultAppImage = defaultAppImage.trim(),
                                scrollingText = scrollingText.trim(),
                                itemsPerPage = itemsPerPage.toIntOrNull()?.coerceIn(5, 100) ?: cur.itemsPerPage,
                                recentViewLimit = recentViewLimit.toIntOrNull()?.coerceIn(1, 50) ?: cur.recentViewLimit,
                                recommendedLimit = recommendedLimit.toIntOrNull()?.coerceIn(1, 50) ?: cur.recommendedLimit,
                                membershipFee = membershipFee.toDoubleOrNull() ?: cur.membershipFee,
                                movieFee = movieFee.toDoubleOrNull() ?: cur.movieFee,
                                seasonFee = seasonFee.toDoubleOrNull() ?: cur.seasonFee,
                                supportNumber = supportNumber.trim(),
                                accountTitle = accountTitle.trim(),
                                accountNumber = accountNumber.trim(),
                                paymentDetails = paymentDetails.trim(),
                                whatsappChannelLink = whatsappChannelLink.trim(),
                                whatsappClipsLink = whatsappClipsLink.trim(),
                                bankAccounts = bankAccounts,
                                isMaintenanceModeEnabled = maintenanceMode,
                                maintenanceMessage = maintenanceMsg.trim(),
                                maintenanceEndTime = maintenanceEndTime.trim().ifBlank { null },
                                isTrialEnabled = trialEnabled,
                                isPhoneLoginEnabled = phoneLoginEnabled,
                                isPaymentEnabled = paymentEnabled,
                                isAdminContactEnabled = contactEnabled,
                                adminTabsOrder = adminTabsOrder,
                                hiddenAdminTabs = hiddenAdminTabs,
                                emailSettings = buildCurrentEmailConfig(),
                                serviceAccounts = ServiceAccountsConfig(
                                    sourceKey = sourceServiceKey.trim(),
                                    targets = serviceTargets
                                )
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save All Settings to Firestore", fontWeight = FontWeight.Bold)
                }

                HorizontalDivider(color = MovizColors.Border)

                // Gmail AI Payment Monitor Card
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MovizColors.BgSurface,
                    border = BorderStroke(1.dp, MovizColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Email, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(18.dp))
                                Text("Gmail AI Payment Monitor", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                            IconButton(onClick = onRefreshGmailStatus, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = MovizColors.Emerald)
                            }
                        }
                        val gm = state.gmailStatus
                        Text(
                            text = when {
                                gm == null -> "Tap Refresh to check connected Gmail OAuth status."
                                gm.isValid -> "Connected: ${gm.connectedEmail ?: "Verified"} (${gm.messagesTotal ?: 0} msgs)"
                                else -> "Disconnected / Expired: ${gm.errorDetail ?: "Needs fresh OAuth token"}"
                            },
                            color = if (gm?.isValid == true) MovizColors.Emerald else MovizColors.TextSecondary,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "Note: Uses offline refresh token stored on moviznow.com when connected.",
                            color = MovizColors.TextMuted,
                            fontSize = 11.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onTestBankSearch,
                                enabled = !state.isTestingBankSearch,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (state.isTestingBankSearch) "Searching..." else "Test Bank Emails", fontSize = 11.sp)
                            }
                            if (gm?.connected == true || gm?.isValid == true) {
                                OutlinedButton(
                                    onClick = onDisconnectGmail,
                                    enabled = !state.isDisconnectingGmail,
                                    border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.LinkOff, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(14.dp))
                                    Text(if (state.isDisconnectingGmail) " ..." else " Disconnect", color = MovizColors.Red, fontSize = 11.sp)
                                }
                            }
                        }
                        OutlinedTextField(
                            value = gmailEmailInput,
                            onValueChange = { gmailEmailInput = it },
                            label = { Text("Gmail Address (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = gmailTokenInput,
                            onValueChange = { gmailTokenInput = it },
                            label = { Text("Paste Fresh Gmail OAuth Access Token") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (gmailTokenInput.isNotBlank()) {
                                    onSyncGmailTokenManual(gmailTokenInput.trim(), gmailEmailInput.trim().ifBlank { null })
                                    gmailTokenInput = ""
                                }
                            },
                            enabled = gmailTokenInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color(0xFF082F49)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Sync Gmail OAuth Token", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            val totalSelectedItems = selectedDiffIds.values.sumOf { it.size }
            val specificIdsPayload = remember(selectedDiffIds) {
                selectedDiffIds.mapValues { it.value.toList() }.filterValues { it.isNotEmpty() }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MovizColors.BgSurface,
                    border = BorderStroke(1.dp, MovizColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Multi-Database Content Sync", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)

                        if (syncTargets.size > 1) {
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                syncTargets.forEach { (idx, label) ->
                                    FilterChip(
                                        selected = selectedTargetIdx == idx,
                                        onClick = { selectedTargetIdx = idx },
                                        label = { Text(label, fontSize = 12.sp) }
                                    )
                                }
                            }
                        }

                        val st = state.syncStatus
                        Text(
                            text = if (st == null) "Tap Check Status to verify service account keys."
                            else "Source: ${if (st.sourceConnected) "Connected" else "Missing"} • Target: ${if (st.targetConnected) "Connected" else "Missing"}${st.message.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""}",
                            color = if (st?.sourceConnected == true && st.targetConnected) MovizColors.Emerald else MovizColors.TextSecondary,
                            fontSize = 12.sp
                        )

                        SettingToggleRow("Only Published Content", onlyPublished) { onlyPublished = it }
                        SettingToggleRow("Sync All Data Collections", syncAllData) { syncAllData = it }

                        Text("Sync Mode", color = MovizColors.TextSecondary, fontSize = 11.sp)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "changed" to "Smart Sync (Changed)",
                                "missing" to "Missing Only",
                                "all" to "Full Sync (Overwrite All)"
                            ).forEach { (mKey, mLabel) ->
                                FilterChip(
                                    selected = syncModePreset == mKey,
                                    onClick = { syncModePreset = mKey },
                                    label = { Text(mLabel, fontSize = 11.sp) }
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            OutlinedButton(onClick = { onCheckSyncStatus(selectedTargetIdx) }, enabled = !state.isRunningSync) {
                                Text("Check Status", fontSize = 12.sp)
                            }
                            OutlinedButton(onClick = { onCompareDatabases(selectedTargetIdx, onlyPublished, syncAllData) }, enabled = !state.isRunningSync) {
                                Text("Compare DBs", fontSize = 12.sp)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { onPushSync(syncModePreset, selectedTargetIdx, onlyPublished, syncAllData, null) },
                                enabled = !state.isRunningSync,
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (state.isRunningSync) "Syncing..." else "Push (${syncModePreset.uppercase()})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { onPullSync(syncModePreset, selectedTargetIdx, onlyPublished, syncAllData, null) },
                                enabled = !state.isRunningSync,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Pull (${syncModePreset.uppercase()})", fontSize = 12.sp)
                            }
                        }
                    }
                }

                if (state.syncDiffs.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MovizColors.BgSurface,
                        border = BorderStroke(1.dp, MovizColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Database Diffs (${state.syncDiffs.size} collections)", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                if (totalSelectedItems > 0) {
                                    TextButton(onClick = { selectedDiffIds = emptyMap() }) {
                                        Text("Clear ($totalSelectedItems)", fontSize = 11.sp, color = MovizColors.Amber)
                                    }
                                }
                            }

                            if (totalSelectedItems > 0) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = { onPushSync("specific", selectedTargetIdx, onlyPublished, syncAllData, specificIdsPayload) },
                                        enabled = !state.isRunningSync,
                                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Push Selected ($totalSelectedItems)", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { onPullSync("specific", selectedTargetIdx, onlyPublished, syncAllData, specificIdsPayload) },
                                        enabled = !state.isRunningSync,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Pull Selected ($totalSelectedItems)", fontSize = 11.sp)
                                    }
                                }
                            }

                            state.syncDiffs.forEach { d ->
                                val isExpanded = expandedDiffCollections.contains(d.collection)
                                val colSelected = selectedDiffIds[d.collection].orEmpty()
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MovizColors.BgPrimary,
                                    border = BorderStroke(1.dp, MovizColors.Border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    expandedDiffCollections = if (isExpanded) {
                                                        expandedDiffCollections - d.collection
                                                    } else {
                                                        expandedDiffCollections + d.collection
                                                    }
                                                },
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(d.collection, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                Text(
                                                    "+Missing Target: ${d.missingInTarget}  •  +Missing Source: ${d.missingInSource}  •  Δ Diff: ${d.different}",
                                                    color = MovizColors.TextSecondary,
                                                    fontSize = 11.sp
                                                )
                                            }
                                            Icon(
                                                if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                contentDescription = null,
                                                tint = MovizColors.TextSecondary
                                            )
                                        }

                                        if (isExpanded && d.items.isNotEmpty()) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                val allSelectedInCol = colSelected.size == d.items.size
                                                TextButton(
                                                    onClick = {
                                                        val next = selectedDiffIds.toMutableMap()
                                                        if (allSelectedInCol) next.remove(d.collection)
                                                        else next[d.collection] = d.items.map { it.id }.toSet()
                                                        selectedDiffIds = next
                                                    }
                                                ) {
                                                    Text(if (allSelectedInCol) "Deselect All" else "Select All (${d.items.size})", fontSize = 11.sp)
                                                }
                                            }
                                            HorizontalDivider(color = MovizColors.Border)
                                            d.items.take(120).forEach { item ->
                                                val checked = colSelected.contains(item.id)
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 3.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Checkbox(
                                                        checked = checked,
                                                        onCheckedChange = { isChk ->
                                                            val next = selectedDiffIds.toMutableMap()
                                                            val curSet = next[d.collection].orEmpty()
                                                            val updatedSet = if (isChk) curSet + item.id else curSet - item.id
                                                            if (updatedSet.isEmpty()) next.remove(d.collection) else next[d.collection] = updatedSet
                                                            selectedDiffIds = next
                                                        }
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(item.title, color = MovizColors.TextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text("${item.id} • ${item.type}", color = MovizColors.TextMuted, fontSize = 10.sp)
                                                    }
                                                    IconButton(onClick = { inspectingDiff = d.collection to item }, modifier = Modifier.size(28.dp)) {
                                                        Icon(Icons.Default.Code, contentDescription = "Compare JSON", tint = MovizColors.Sky, modifier = Modifier.size(16.dp))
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

                if (state.syncLogs.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MovizColors.BgSurface,
                        border = BorderStroke(1.dp, MovizColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Sync Logs (${state.syncLogs.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Row {
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(state.syncLogs.joinToString("\n")))
                                            onShowMessage("Sync logs copied to clipboard")
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy Logs", tint = MovizColors.Sky, modifier = Modifier.size(15.dp))
                                    }
                                    IconButton(onClick = onClearSyncLogs, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = "Clear Logs", tint = MovizColors.Red, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                            state.syncLogs.take(40).forEach { line ->
                                Text(line, color = MovizColors.TextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }
        }
    }

    editingBank?.let { bank ->
        BankAccountEditorDialog(
            initial = bank,
            onDismiss = { editingBank = null },
            onSave = { saved ->
                val exists = bankAccounts.any { it.id == saved.id }
                bankAccounts = if (exists) {
                    bankAccounts.map { if (it.id == saved.id) saved else it }
                } else {
                    bankAccounts + saved
                }
                editingBank = null
            }
        )
    }

    editingServiceTarget?.let { target ->
        ServiceAccountTargetDialog(
            initial = target,
            onDismiss = { editingServiceTarget = null },
            onSave = { saved ->
                val exists = serviceTargets.any { it.id == saved.id }
                serviceTargets = if (exists) {
                    serviceTargets.map { if (it.id == saved.id) saved else it }
                } else {
                    serviceTargets + saved
                }
                editingServiceTarget = null
            }
        )
    }

    inspectingDiff?.let { (collectionName, item) ->
        Dialog(onDismissRequest = { inspectingDiff = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
                    .padding(14.dp),
                shape = RoundedCornerShape(16.dp),
                color = MovizColors.BgSurface,
                border = BorderStroke(1.dp, MovizColors.Border)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${item.title} ($collectionName)", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("ID: ${item.id} • ${item.type}", color = MovizColors.Emerald, fontSize = 11.sp)
                        }
                        IconButton(onClick = { inspectingDiff = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = MovizColors.TextSecondary)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("SOURCE DATA (PRIMARY)", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.BgPrimary,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = item.sourceJson.ifBlank { "(Not present in source)" },
                                color = MovizColors.TextPrimary,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Text("TARGET DATA (REPLICA)", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.BgPrimary,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = item.targetJson.ifBlank { "(Not present in target)" },
                                color = MovizColors.TextPrimary,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onPushSync("specific", selectedTargetIdx, onlyPublished, syncAllData, mapOf(collectionName to listOf(item.id)))
                                inspectingDiff = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                            modifier = Modifier.weight(1f)
                        ) { Text("Push This Version", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                        OutlinedButton(
                            onClick = {
                                onPullSync("specific", selectedTargetIdx, onlyPublished, syncAllData, mapOf(collectionName to listOf(item.id)))
                                inspectingDiff = null
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Pull Target Version", fontSize = 11.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun BankAccountEditorDialog(
    initial: BankAccount,
    onDismiss: () -> Unit,
    onSave: (BankAccount) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var title by remember { mutableStateOf(initial.accountTitle) }
    var number by remember { mutableStateOf(initial.accountNumber) }
    var color by remember { mutableStateOf(initial.color) }
    var labelColor by remember { mutableStateOf(initial.labelColor) }
    var textColor by remember { mutableStateOf(initial.textColor) }
    var iconUrl by remember { mutableStateOf(initial.iconUrl) }
    var allowAuto by remember { mutableStateOf(initial.allowAutoApproval) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(16.dp), color = MovizColors.BgSurface) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Bank Account", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Bank / Wallet Name (e.g. Easypaisa)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Account Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = number, onValueChange = { number = it }, label = { Text("Account Number / IBAN") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = iconUrl, onValueChange = { iconUrl = it }, label = { Text("Bank Logo / Icon URL (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = color, onValueChange = { color = it }, label = { Text("Card Color Hex") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = textColor, onValueChange = { textColor = it }, label = { Text("Text Color Hex") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = labelColor, onValueChange = { labelColor = it }, label = { Text("Label Color Hex (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                SettingToggleRow("Allow Gmail AI Auto-Approval", allowAuto) { allowAuto = it }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (name.isNotBlank() && number.isNotBlank()) {
                                onSave(
                                    initial.copy(
                                        name = name.trim(),
                                        accountTitle = title.trim(),
                                        accountNumber = number.trim(),
                                        color = color.trim().ifBlank { "#10B981" },
                                        labelColor = labelColor.trim(),
                                        textColor = textColor.trim().ifBlank { "#FFFFFF" },
                                        iconUrl = iconUrl.trim(),
                                        allowAutoApproval = allowAuto
                                    )
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) { Text("Apply") }
                }
            }
        }
    }
}

@Composable
private fun ServiceAccountTargetDialog(
    initial: ServiceAccountTarget,
    onDismiss: () -> Unit,
    onSave: (ServiceAccountTarget) -> Unit
) {
    var title by remember { mutableStateOf(initial.title) }
    var databaseId by remember { mutableStateOf(initial.databaseId) }
    var key by remember { mutableStateOf(initial.key) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(16.dp), color = MovizColors.BgSurface) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Target Sync Database", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Target Label (e.g. Replica DB)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = databaseId, onValueChange = { databaseId = it }, label = { Text("Firestore Database ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = key, onValueChange = { key = it }, label = { Text("Service Account JSON Key") }, minLines = 3, maxLines = 6, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                onSave(
                                    initial.copy(
                                        title = title.trim(),
                                        databaseId = databaseId.trim().ifBlank { "(default)" },
                                        key = key.trim()
                                    )
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) { Text("Apply") }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = MovizColors.TextPrimary, fontSize = 14.sp)
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald)
        )
    }
}
