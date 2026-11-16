package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import com.moviznow.admin.data.model.EmailSettings
import com.moviznow.admin.data.model.ServiceAccountTarget
import com.moviznow.admin.data.model.ServiceAccountsConfig
import com.moviznow.admin.data.model.SyncDiffItem
import com.moviznow.admin.data.remote.ApiClient
import com.moviznow.admin.ui.components.SelectableDialog
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SyncAndSettingsScreen(
    state: AdminUiState,
    onSaveSettings: (AppSettings) -> Unit,
    onTestSmtpEmail: (String) -> Unit,
    onCheckSyncStatus: (Int) -> Unit,
    onCompareDatabases: (Int, Boolean, Boolean) -> Unit,
    onPushSync: (String, Int, Boolean, Boolean, Map<String, List<String>>?) -> Unit,
    onPullSync: (String, Int, Boolean, Boolean, Map<String, List<String>>?) -> Unit,
    onRefreshGmailStatus: () -> Unit,
    onSyncGmailTokenManual: (String, String?) -> Unit,
    onDisconnectGmail: () -> Unit,
    onExchangeGmailOauthCode: (String, String?) -> Unit,
    onTestBankSearch: () -> Unit,
    onClearSyncLogs: () -> Unit = {},
    onExchangeGmailOauthCodeWithClient: (String, String?, String?, String?, String?) -> Unit = { c, r, _, _, _ -> onExchangeGmailOauthCode(c, r) },
    onRegisterDeviceFcm: () -> Unit = {},
    isCheckingUpdate: Boolean = false,
    productionBuildDateTime: String = "",
    onCheckAppUpdate: () -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val cur = state.appSettings

    // General & App Settings
    var apiBaseUrl by remember { mutableStateOf(ApiClient.getBaseUrl()) }
    var headerText by remember(cur) { mutableStateOf(cur.headerText) }
    var defaultAppImage by remember(cur) { mutableStateOf(cur.defaultAppImage) }
    var itemsPerPage by remember(cur) { mutableStateOf(cur.itemsPerPage.toString()) }
    var recentViewLimit by remember(cur) { mutableStateOf(cur.recentViewLimit.toString()) }
    var recommendedLimit by remember(cur) { mutableStateOf(cur.recommendedLimit.toString()) }
    var apkVersion by remember(cur) { mutableStateOf(cur.apkVersion) }
    var apkDownloadUrl by remember(cur) { mutableStateOf(cur.apkDownloadUrl) }

    // Pricing & Payment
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

    // Ticker & Maintenance & Feature Flags
    var scrollingText by remember(cur) { mutableStateOf(cur.scrollingText) }
    var maintenanceMode by remember(cur) { mutableStateOf(cur.isMaintenanceModeEnabled) }
    var maintenanceMsg by remember(cur) { mutableStateOf(cur.maintenanceMessage) }
    var maintenanceEndTime by remember(cur) { mutableStateOf(cur.maintenanceEndTime.orEmpty()) }
    var trialEnabled by remember(cur) { mutableStateOf(cur.isTrialEnabled) }
    var phoneLoginEnabled by remember(cur) { mutableStateOf(cur.isPhoneLoginEnabled) }
    var paymentEnabled by remember(cur) { mutableStateOf(cur.isPaymentEnabled) }
    var contactEnabled by remember(cur) { mutableStateOf(cur.isAdminContactEnabled) }

    // Email / SMTP Settings
    var emailProvider by remember(cur) { mutableStateOf(cur.emailSettings.emailProvider) }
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
    var testSmtpRecipient by remember { mutableStateOf(state.currentAdmin?.email.orEmpty()) }

    // GitHub Export Settings
    var githubToken by remember(cur) { mutableStateOf(cur.githubToken) }
    var githubRepo by remember(cur) { mutableStateOf(cur.githubRepo) }

    // Admin Tabs Order & Hidden Tabs
    var adminTabsOrder by remember(cur) { mutableStateOf(cur.adminTabsOrder) }
    var hiddenAdminTabs by remember(cur) { mutableStateOf(cur.hiddenAdminTabs) }

    // Service Accounts Config
    var sourceKey by remember(cur) { mutableStateOf(cur.serviceAccounts.sourceKey) }
    var serviceTargets by remember(cur) { mutableStateOf(cur.serviceAccounts.targets) }
    var editingTarget by remember { mutableStateOf<ServiceAccountTarget?>(null) }

    // Collapsible sections in Settings tab
    var showEmailSection by remember { mutableStateOf(false) }
    var showTabsSection by remember { mutableStateOf(false) }
    var showServiceAccountsSection by remember { mutableStateOf(false) }
    var showGmailSection by remember { mutableStateOf(false) }

    // Gmail inputs
    var gmailTokenInput by remember { mutableStateOf("") }
    var gmailEmailInput by remember { mutableStateOf("") }
    var gmailOauthCode by remember { mutableStateOf("") }
    var gmailRedirectUri by remember { mutableStateOf("https://moviznow.com/auth/callback") }
    var gmailClientId by remember(state.gmailStatus?.clientId) { mutableStateOf(state.gmailStatus?.clientId.orEmpty()) }
    var gmailClientSecret by remember(state.gmailStatus?.clientSecret) { mutableStateOf(state.gmailStatus?.clientSecret.orEmpty()) }
    var showGmailBlockedHelp by remember { mutableStateOf(false) }

    // DB Sync states
    val syncTargets = remember(cur.serviceAccounts.targets, state.rawSettingsData) {
        if (cur.serviceAccounts.targets.isNotEmpty()) {
            cur.serviceAccounts.targets.mapIndexed { idx, t ->
                idx to t.title.ifBlank { t.databaseId.ifBlank { "Target #${idx + 1}" } }
            }
        } else {
            @Suppress("UNCHECKED_CAST")
            val sa = state.rawSettingsData["serviceAccounts"] as? Map<String, Any?> ?: emptyMap()
            @Suppress("UNCHECKED_CAST")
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
    var syncMode by remember { mutableStateOf("changed") } // changed | all | missing

    // Granular Sync Diff Selection: collection -> Set<docId>
    var selectedDiffIds by remember(state.syncDiffs) {
        mutableStateOf<Map<String, Set<String>>>(emptyMap())
    }
    var expandedDiffCollections by remember { mutableStateOf(setOf<String>()) }
    var comparingItem by remember { mutableStateOf<Pair<String, SyncDiffItem>?>(null) }
    var showDebugConsole by remember { mutableStateOf(true) }

    fun buildCurrentSettings(): AppSettings = cur.copy(
        headerText = headerText.trim(),
        defaultAppImage = defaultAppImage.trim(),
        itemsPerPage = itemsPerPage.toIntOrNull()?.coerceIn(5, 100) ?: cur.itemsPerPage,
        recentViewLimit = recentViewLimit.toIntOrNull()?.coerceIn(1, 100) ?: cur.recentViewLimit,
        recommendedLimit = recommendedLimit.toIntOrNull()?.coerceIn(1, 50) ?: cur.recommendedLimit,
        apkVersion = apkVersion.trim(),
        apkDownloadUrl = apkDownloadUrl.trim(),
        membershipFee = membershipFee.toDoubleOrNull() ?: cur.membershipFee,
        movieFee = movieFee.toDoubleOrNull() ?: cur.movieFee,
        seasonFee = seasonFee.toDoubleOrNull() ?: cur.seasonFee,
        supportNumber = supportNumber.trim(),
        accountTitle = accountTitle.trim(),
        accountNumber = accountNumber.trim(),
        paymentDetails = paymentDetails.trim(),
        whatsappChannelLink = whatsappChannelLink.trim(),
        whatsappClipsLink = whatsappClipsLink.trim(),
        scrollingText = scrollingText.trim(),
        bankAccounts = bankAccounts,
        isMaintenanceModeEnabled = maintenanceMode,
        maintenanceMessage = maintenanceMsg.trim(),
        maintenanceEndTime = maintenanceEndTime.trim().ifBlank { null },
        isTrialEnabled = trialEnabled,
        isPhoneLoginEnabled = phoneLoginEnabled,
        isPaymentEnabled = paymentEnabled,
        isAdminContactEnabled = contactEnabled,
        githubToken = githubToken.trim(),
        githubRepo = githubRepo.trim(),
        adminTabsOrder = adminTabsOrder,
        hiddenAdminTabs = hiddenAdminTabs,
        emailSettings = EmailSettings(
            resendApiKey = resendApiKey.trim(),
            emailProvider = emailProvider,
            smtpHost = smtpHost.trim(),
            smtpPort = smtpPort.toIntOrNull() ?: 465,
            smtpUser = smtpUser.trim(),
            smtpPass = smtpPass.trim(),
            smtpSecure = smtpSecure,
            senderName = senderName.trim(),
            senderEmail = senderEmail.trim(),
            enableWelcomeEmail = enableWelcomeEmail,
            enableNewContentEmail = enableNewContentEmail
        ),
        serviceAccounts = ServiceAccountsConfig(
            sourceKey = sourceKey.trim(),
            targets = serviceTargets
        )
    )

    Column(modifier = Modifier.fillMaxSize()) {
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

        if (selectedTab == 0) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = apiBaseUrl,
                    onValueChange = {
                        apiBaseUrl = it
                    },
                    label = { Text("Backend Server URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MovizColors.BgSurface,
                    border = BorderStroke(1.dp, MovizColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Admin Push Notifications (FCM)", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                state.fcmRegistryInfo?.let { if (it.tokenFound) "Registered: ${it.tokenPreview ?: "Active"}" else "Not registered on this device" }
                                    ?: "Register this Android device to receive Admin Push Alerts.",
                                color = MovizColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        OutlinedButton(onClick = onRegisterDeviceFcm) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(15.dp))
                            Text(" Register Device", fontSize = 11.sp, color = MovizColors.Emerald)
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MovizColors.BgSurface,
                    border = BorderStroke(1.dp, MovizColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "MovizNow Admin v${com.moviznow.admin.BuildConfig.VERSION_NAME} (Build ${com.moviznow.admin.BuildConfig.VERSION_CODE})",
                                color = MovizColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = if (productionBuildDateTime.isNotBlank()) {
                                    "Built: $productionBuildDateTime"
                                } else {
                                    "Check for new Admin APK releases."
                                },
                                color = MovizColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        OutlinedButton(
                            onClick = onCheckAppUpdate,
                            enabled = !isCheckingUpdate
                        ) {
                            if (isCheckingUpdate) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    color = MovizColors.Emerald,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Checking...", fontSize = 11.sp, color = MovizColors.Emerald)
                            } else {
                                Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(15.dp))
                                Text(" Check Update", fontSize = 11.sp, color = MovizColors.Emerald)
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = headerText, onValueChange = { headerText = it }, label = { Text("Site / App Title") }, singleLine = true, modifier = Modifier.weight(1.5f))
                    OutlinedTextField(value = itemsPerPage, onValueChange = { itemsPerPage = it }, label = { Text("Per Page") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.8f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = recentViewLimit, onValueChange = { recentViewLimit = it }, label = { Text("Recent Limit") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = recommendedLimit, onValueChange = { recommendedLimit = it }, label = { Text("Recommended") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = defaultAppImage, onValueChange = { defaultAppImage = it }, label = { Text("Default App Poster / Image URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = apkVersion, onValueChange = { apkVersion = it }, label = { Text("APK Version") }, singleLine = true, modifier = Modifier.weight(0.8f))
                    OutlinedTextField(value = apkDownloadUrl, onValueChange = { apkDownloadUrl = it }, label = { Text("APK Download URL") }, singleLine = true, modifier = Modifier.weight(1.4f))
                }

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
                OutlinedTextField(value = scrollingText, onValueChange = { scrollingText = it }, label = { Text("Scrolling Marquee Announcement") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = whatsappChannelLink, onValueChange = { whatsappChannelLink = it }, label = { Text("WhatsApp Channel Link") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = whatsappClipsLink, onValueChange = { whatsappClipsLink = it }, label = { Text("WhatsApp Clips Group Link") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                SettingToggleRow("Maintenance Mode", maintenanceMode) { maintenanceMode = it }
                if (maintenanceMode) {
                    OutlinedTextField(value = maintenanceMsg, onValueChange = { maintenanceMsg = it }, label = { Text("Maintenance Message") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = maintenanceEndTime, onValueChange = { maintenanceEndTime = it }, label = { Text("Maintenance End Time (ISO Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                SettingToggleRow("Enable Free Trial", trialEnabled) { trialEnabled = it }
                SettingToggleRow("Enable Phone Login", phoneLoginEnabled) { phoneLoginEnabled = it }
                SettingToggleRow("Enable Payments", paymentEnabled) { paymentEnabled = it }
                SettingToggleRow("Enable Admin Contact", contactEnabled) { contactEnabled = it }

                HorizontalDivider(color = MovizColors.Border)

                // Bank Accounts CRUD
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Bank Accounts (${bankAccounts.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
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

                // GitHub Export Config
                HorizontalDivider(color = MovizColors.Border)
                Text("GitHub Daily Export Config", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = githubRepo, onValueChange = { githubRepo = it }, label = { Text("GitHub Repo (owner/repo)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = githubToken, onValueChange = { githubToken = it }, label = { Text("GitHub PAT") }, singleLine = true, modifier = Modifier.weight(1f))
                }

                // Email / SMTP Settings Section
                HorizontalDivider(color = MovizColors.Border)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MovizColors.BgSurface,
                    border = BorderStroke(1.dp, MovizColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showEmailSection = !showEmailSection },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Email & SMTP Settings (${emailProvider.uppercase()})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Icon(if (showEmailSection) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
                        }
                        if (showEmailSection) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("auto", "resend", "smtp").forEach { prov ->
                                    FilterChip(selected = emailProvider == prov, onClick = { emailProvider = prov }, label = { Text(prov.uppercase(), fontSize = 11.sp) })
                                }
                            }
                            OutlinedTextField(value = resendApiKey, onValueChange = { resendApiKey = it }, label = { Text("Resend API Key") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = smtpHost, onValueChange = { smtpHost = it }, label = { Text("SMTP Host") }, singleLine = true, modifier = Modifier.weight(1.4f))
                                OutlinedTextField(value = smtpPort, onValueChange = { smtpPort = it }, label = { Text("Port") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.6f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = smtpUser, onValueChange = { smtpUser = it }, label = { Text("SMTP User") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = smtpPass, onValueChange = { smtpPass = it }, label = { Text("SMTP Pass") }, singleLine = true, modifier = Modifier.weight(1f))
                            }
                            SettingToggleRow("SMTP TLS/SSL Secure", smtpSecure) { smtpSecure = it }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = senderName, onValueChange = { senderName = it }, label = { Text("Sender Name") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = senderEmail, onValueChange = { senderEmail = it }, label = { Text("Sender Email") }, singleLine = true, modifier = Modifier.weight(1f))
                            }
                            SettingToggleRow("Enable Welcome Emails", enableWelcomeEmail) { enableWelcomeEmail = it }
                            SettingToggleRow("Enable New Content Emails", enableNewContentEmail) { enableNewContentEmail = it }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(value = testSmtpRecipient, onValueChange = { testSmtpRecipient = it }, label = { Text("Test Recipient Email") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedButton(onClick = { onTestSmtpEmail(testSmtpRecipient.trim()) }) {
                                    Text("Test SMTP", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                // Admin Tabs Order & Hidden Visibility
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MovizColors.BgSurface,
                    border = BorderStroke(1.dp, MovizColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showTabsSection = !showTabsSection },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Admin Tabs Order & Visibility (${hiddenAdminTabs.size} hidden)", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Icon(if (showTabsSection) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
                        }
                        if (showTabsSection) {
                            adminTabsOrder.forEachIndexed { idx, tabKey ->
                                val isHidden = hiddenAdminTabs.contains(tabKey)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${idx + 1}. $tabKey",
                                        color = if (isHidden) MovizColors.TextMuted else MovizColors.TextPrimary,
                                        fontSize = 13.sp,
                                        modifier = Modifier.weight(1f)
                                    )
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
                                            modifier = Modifier.size(30.dp)
                                        ) { Icon(Icons.Default.ArrowUpward, contentDescription = "Up", modifier = Modifier.size(16.dp)) }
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
                                            modifier = Modifier.size(30.dp)
                                        ) { Icon(Icons.Default.ArrowDownward, contentDescription = "Down", modifier = Modifier.size(16.dp)) }
                                        IconButton(
                                            onClick = {
                                                hiddenAdminTabs = if (isHidden) hiddenAdminTabs - tabKey else hiddenAdminTabs + tabKey
                                            },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                if (isHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = "Toggle Visibility",
                                                tint = if (isHidden) MovizColors.Red else MovizColors.Emerald,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Service Accounts CRUD
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MovizColors.BgSurface,
                    border = BorderStroke(1.dp, MovizColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showServiceAccountsSection = !showServiceAccountsSection },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Sync Service Accounts (${serviceTargets.size} target)", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Icon(if (showServiceAccountsSection) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
                        }
                        if (showServiceAccountsSection) {
                            OutlinedTextField(
                                value = sourceKey,
                                onValueChange = { sourceKey = it },
                                label = { Text("Source Service Account JSON") },
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Target Databases", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                OutlinedButton(onClick = {
                                    editingTarget = ServiceAccountTarget(id = "tgt_${UUID.randomUUID().toString().take(6)}", title = "Backup DB", databaseId = "moviznow-app")
                                }) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Text(" Add Target", fontSize = 11.sp)
                                }
                            }
                            serviceTargets.forEach { tgt ->
                                Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(tgt.title.ifBlank { "Target" }, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            Text("DB ID: ${tgt.databaseId} • Key: ${if (tgt.key.isNotBlank()) "Present (${tgt.key.length} chars)" else "Empty"}", color = MovizColors.TextMuted, fontSize = 11.sp)
                                        }
                                        IconButton(onClick = { editingTarget = tgt }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.Edit, contentDescription = null, tint = MovizColors.TextSecondary, modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(onClick = { serviceTargets = serviceTargets.filterNot { it.id == tgt.id } }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        if (!state.isSavingSettings) {
                            ApiClient.setBaseUrl(apiBaseUrl.trim())
                            onSaveSettings(buildCurrentSettings())
                        }
                    },
                    enabled = !state.isSavingSettings,
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (state.isSavingSettings) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF022C22)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Saving Settings...", fontWeight = FontWeight.Bold)
                    } else {
                        Text("Save All Settings to Firestore", fontWeight = FontWeight.Bold)
                    }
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showGmailSection = !showGmailSection },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Email, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(18.dp))
                                Text("Gmail AI Payment Monitor", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = onRefreshGmailStatus, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = MovizColors.Emerald)
                                }
                                Icon(if (showGmailSection) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
                            }
                        }
                        val gm = state.gmailStatus
                        Text(
                            text = when {
                                gm == null -> "Tap Refresh to check connected Gmail OAuth status."
                                gm.isValid -> "Connected: ${gm.connectedEmail ?: gm.targetEmail ?: "Verified"} (${gm.messagesTotal ?: 0} msgs)"
                                else -> "Disconnected / Expired: ${gm.errorDetail ?: "Needs fresh OAuth token"}"
                            },
                            color = if (gm?.isValid == true) MovizColors.Emerald else MovizColors.TextSecondary,
                            fontSize = 12.sp
                        )
                        if (gm != null) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusBadge(
                                    text = if (gm.hasRefreshToken) "OFFLINE REFRESH ACTIVE" else "TOKEN EXPIRES IN 1H",
                                    color = if (gm.hasRefreshToken) MovizColors.Emerald else MovizColors.Amber
                                )
                                gm.targetEmail?.takeIf { it.isNotBlank() }?.let { tgt ->
                                    StatusBadge(text = "Target: $tgt", color = MovizColors.Sky)
                                }
                                gm.lastUpdated?.takeIf { it.isNotBlank() }?.let { upd ->
                                    StatusBadge(text = "Updated: ${upd.take(16)}", color = MovizColors.TextSecondary)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onTestBankSearch, enabled = !state.isTestingBankSearch, modifier = Modifier.weight(1f)) {
                                Text(if (state.isTestingBankSearch) "Searching..." else "Test Bank Search", fontSize = 11.sp)
                            }
                            if (gm?.connected == true) {
                                OutlinedButton(onClick = onDisconnectGmail, border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.5f))) {
                                    Text("Disconnect", fontSize = 11.sp, color = MovizColors.Red)
                                }
                            }
                        }
                        if (showGmailSection) {
                            HorizontalDivider(color = MovizColors.Border)
                            Text("Method 1: Permanent Offline Access (OAuth Client + Scopes)", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            OutlinedTextField(
                                value = gmailClientId,
                                onValueChange = { gmailClientId = it },
                                label = { Text("Google OAuth Client ID") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = gmailClientSecret,
                                onValueChange = { gmailClientSecret = it },
                                label = { Text("Google OAuth Client Secret") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(value = gmailOauthCode, onValueChange = { gmailOauthCode = it }, label = { Text("Authorization Code") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = gmailRedirectUri, onValueChange = { gmailRedirectUri = it }, label = { Text("Redirect URI") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Button(
                                onClick = {
                                    if (gmailOauthCode.isNotBlank()) {
                                        onExchangeGmailOauthCodeWithClient(
                                            gmailOauthCode.trim(),
                                            gmailRedirectUri.trim().ifBlank { null },
                                            gmailClientId.trim().ifBlank { null },
                                            gmailClientSecret.trim().ifBlank { null },
                                            "gmail contacts"
                                        )
                                        gmailOauthCode = ""
                                    }
                                },
                                enabled = gmailOauthCode.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Exchange Offline Code (gmail contacts)", fontWeight = FontWeight.Bold, fontSize = 12.sp) }

                            TextButton(onClick = { showGmailBlockedHelp = !showGmailBlockedHelp }) {
                                Text(
                                    if (showGmailBlockedHelp) "Hide 'Google Blocked / Unverified App' Help" else "Seeing 'App is blocked' or 'Unverified App' Error?",
                                    color = MovizColors.Amber,
                                    fontSize = 11.sp
                                )
                            }
                            if (showGmailBlockedHelp) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MovizColors.Amber.copy(alpha = 0.1f),
                                    border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "1. In Google Cloud Console -> OAuth consent screen, add your Gmail under 'Test users'.\n" +
                                            "2. On the warning screen click 'Advanced' -> 'Go to MovizNow (unsafe)'.\n" +
                                            "3. Grant both Gmail Read-Only and Google Contacts scopes, copy the ?code=... param and paste above.",
                                        color = MovizColors.TextSecondary,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            HorizontalDivider(color = MovizColors.Border)
                            Text("Method 2: Paste Direct Access Token (1-Hour Fallback)", color = MovizColors.TextSecondary, fontSize = 12.sp)
                            OutlinedTextField(value = gmailEmailInput, onValueChange = { gmailEmailInput = it }, label = { Text("Gmail Address (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = gmailTokenInput, onValueChange = { gmailTokenInput = it }, label = { Text("Paste Fresh Gmail OAuth Access Token") }, minLines = 2, modifier = Modifier.fillMaxWidth())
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
            }
        } else {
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
                            else "Source: ${if (st.sourceConnected) "Connected" else "Missing"} • Target: ${if (st.targetConnected) "Connected" else "Missing"}",
                            color = MovizColors.TextSecondary,
                            fontSize = 12.sp
                        )

                        SettingToggleRow("Only Published Content", onlyPublished) { onlyPublished = it }
                        SettingToggleRow("Sync All Data Collections", syncAllData) { syncAllData = it }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            OutlinedButton(onClick = { onCheckSyncStatus(selectedTargetIdx) }, enabled = !state.isRunningSync) {
                                Text("Check Status", fontSize = 12.sp)
                            }
                            OutlinedButton(onClick = { onCompareDatabases(selectedTargetIdx, onlyPublished, syncAllData) }, enabled = !state.isRunningSync) {
                                Text("Compare DBs", fontSize = 12.sp)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            listOf("changed" to "Mode: Changed", "all" to "Mode: All", "missing" to "Mode: Missing").forEach { (m, lbl) ->
                                FilterChip(
                                    selected = syncMode == m,
                                    onClick = { syncMode = m },
                                    label = { Text(lbl, fontSize = 11.sp) }
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            Button(
                                onClick = { onPushSync(syncMode, selectedTargetIdx, onlyPublished, syncAllData, null) },
                                enabled = !state.isRunningSync,
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                            ) {
                                Text(if (state.isRunningSync) "Syncing..." else "Push (${syncMode.uppercase()})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            OutlinedButton(onClick = { onPullSync(syncMode, selectedTargetIdx, onlyPublished, syncAllData, null) }, enabled = !state.isRunningSync) {
                                Text("Pull (${syncMode.uppercase()})", fontSize = 12.sp)
                            }
                            OutlinedButton(onClick = { onPushSync("all", selectedTargetIdx, onlyPublished, syncAllData, null) }, enabled = !state.isRunningSync) {
                                Text("Push All", fontSize = 12.sp)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            OutlinedButton(onClick = { onPullSync("missing", selectedTargetIdx, onlyPublished, syncAllData, null) }, enabled = !state.isRunningSync) {
                                Text("Pull Missing", fontSize = 12.sp)
                            }
                            OutlinedButton(onClick = { onPullSync("changed", selectedTargetIdx, onlyPublished, syncAllData, null) }, enabled = !state.isRunningSync) {
                                Text("Pull Changed", fontSize = 12.sp)
                            }
                            OutlinedButton(onClick = { onPullSync("all", selectedTargetIdx, onlyPublished, syncAllData, null) }, enabled = !state.isRunningSync) {
                                Text("Pull All", fontSize = 12.sp)
                            }
                        }
                    }
                }

                if (state.syncDiffs.isNotEmpty()) {
                    val totalSelectedIds = selectedDiffIds.values.sumOf { it.size }
                    val totalMissingInTarget = state.syncDiffs.sumOf { it.missingInTarget }
                    val totalMissingInSource = state.syncDiffs.sumOf { it.missingInSource }
                    val totalDifferent = state.syncDiffs.sumOf { it.different }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MovizColors.BgSurface,
                        border = BorderStroke(1.dp, MovizColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Database Diff Summary", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                if (totalSelectedIds > 0) {
                                    Text("$totalSelectedIds ID(s) selected", color = MovizColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusBadge(text = "Missing in Target: $totalMissingInTarget", color = MovizColors.Emerald)
                                StatusBadge(text = "Missing in Source: $totalMissingInSource", color = MovizColors.Sky)
                                StatusBadge(text = "Different: $totalDifferent", color = MovizColors.Amber)
                            }

                            if (totalSelectedIds > 0) {
                                val specificMap = selectedDiffIds.mapValues { it.value.toList() }.filterValues { it.isNotEmpty() }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onPushSync("specific", selectedTargetIdx, onlyPublished, syncAllData, specificMap) },
                                        enabled = !state.isRunningSync,
                                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Push Selected ($totalSelectedIds)", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                    OutlinedButton(
                                        onClick = { onPullSync("specific", selectedTargetIdx, onlyPublished, syncAllData, specificMap) },
                                        enabled = !state.isRunningSync,
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Pull Selected ($totalSelectedIds)", fontSize = 11.sp) }
                                }
                            }

                            state.syncDiffs.forEach { d ->
                                val isExpanded = expandedDiffCollections.contains(d.collection)
                                val colSelected = selectedDiffIds[d.collection].orEmpty()
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MovizColors.BgElevated,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    expandedDiffCollections = if (isExpanded) expandedDiffCollections - d.collection else expandedDiffCollections + d.collection
                                                },
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(d.collection, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text("+T:${d.missingInTarget} +S:${d.missingInSource} Δ:${d.different}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                                Icon(if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        if (isExpanded && d.items.isNotEmpty()) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                TextButton(onClick = {
                                                    selectedDiffIds = selectedDiffIds + (d.collection to d.items.map { it.id }.toSet())
                                                }, contentPadding = PaddingValues(4.dp)) { Text("Select All (${d.items.size})", fontSize = 10.sp) }
                                                TextButton(onClick = {
                                                    selectedDiffIds = selectedDiffIds - d.collection
                                                }, contentPadding = PaddingValues(4.dp)) { Text("Clear", fontSize = 10.sp) }
                                            }
                                            d.items.take(80).forEach { item ->
                                                val checked = colSelected.contains(item.id)
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            val next = if (checked) colSelected - item.id else colSelected + item.id
                                                            selectedDiffIds = selectedDiffIds + (d.collection to next)
                                                        },
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Checkbox(
                                                        checked = checked,
                                                        onCheckedChange = { c ->
                                                            val next = if (c) colSelected + item.id else colSelected - item.id
                                                            selectedDiffIds = selectedDiffIds + (d.collection to next)
                                                        },
                                                        colors = CheckboxDefaults.colors(checkedColor = MovizColors.Emerald)
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(item.label.ifBlank { item.id }, color = MovizColors.TextPrimary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text("${item.type} • ${item.details ?: item.id}", color = MovizColors.TextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                    if (!item.sourceDataJson.isNullOrBlank() || !item.targetDataJson.isNullOrBlank()) {
                                                        IconButton(
                                                            onClick = { comparingItem = d.collection to item },
                                                            modifier = Modifier.size(30.dp)
                                                        ) {
                                                            Icon(Icons.Default.SwapHoriz, contentDescription = "Compare JSON", tint = MovizColors.Sky, modifier = Modifier.size(16.dp))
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
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showDebugConsole = !showDebugConsole },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Sync Debug Console (${state.syncLogs.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(
                                        onClick = { clipboard.setText(AnnotatedString(state.syncLogs.joinToString("\n"))) },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Text(" Copy", fontSize = 10.sp)
                                    }
                                    TextButton(
                                        onClick = onClearSyncLogs,
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                    ) { Text("Clear", fontSize = 10.sp, color = MovizColors.Red) }
                                    Icon(if (showDebugConsole) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (showDebugConsole) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    state.syncLogs.take(40).forEach { line ->
                                        Text(line, color = MovizColors.TextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                    }
                                }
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
                bankAccounts = if (exists) bankAccounts.map { if (it.id == saved.id) saved else it } else bankAccounts + saved
                editingBank = null
            }
        )
    }

    editingTarget?.let { tgt ->
        ServiceAccountTargetDialog(
            initial = tgt,
            onDismiss = { editingTarget = null },
            onSave = { saved ->
                val exists = serviceTargets.any { it.id == saved.id }
                serviceTargets = if (exists) serviceTargets.map { if (it.id == saved.id) saved else it } else serviceTargets + saved
                editingTarget = null
            }
        )
    }

    comparingItem?.let { (collection, diffItem) ->
        SelectableDialog(onDismissRequest = { comparingItem = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                shape = RoundedCornerShape(16.dp),
                color = MovizColors.BgSurface,
                border = BorderStroke(1.dp, MovizColors.Border)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Compare: ${diffItem.label.ifBlank { diffItem.id }}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("$collection • ${diffItem.type}", color = MovizColors.Sky, fontSize = 11.sp)
                        }
                        IconButton(onClick = { comparingItem = null }) { Text("X", color = MovizColors.TextSecondary, fontWeight = FontWeight.Bold) }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.BgElevated,
                            border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.35f))
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("SOURCE (${diffItem.sourceTime ?: "—"})", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                Column(
                                    modifier = Modifier
                                        .heightIn(min = 140.dp, max = 280.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    Text(diffItem.sourceDataJson ?: "(missing in source)", color = MovizColors.TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.BgElevated,
                            border = BorderStroke(1.dp, MovizColors.Sky.copy(alpha = 0.35f))
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("TARGET (${diffItem.targetTime ?: "—"})", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                Column(
                                    modifier = Modifier
                                        .heightIn(min = 140.dp, max = 280.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    Text(diffItem.targetDataJson ?: "(missing in target)", color = MovizColors.TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onPushSync("specific", selectedTargetIdx, onlyPublished, syncAllData, mapOf(collection to listOf(diffItem.id)))
                                comparingItem = null
                            },
                            enabled = !state.isRunningSync,
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                            modifier = Modifier.weight(1f)
                        ) { Text("Push This Version", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                        OutlinedButton(
                            onClick = {
                                onPullSync("specific", selectedTargetIdx, onlyPublished, syncAllData, mapOf(collection to listOf(diffItem.id)))
                                comparingItem = null
                            },
                            enabled = !state.isRunningSync,
                            modifier = Modifier.weight(1f)
                        ) { Text("Pull This Version", fontSize = 11.sp, color = MovizColors.Sky) }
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
    var labelColor by remember { mutableStateOf(initial.labelColor.orEmpty()) }
    var textColor by remember { mutableStateOf(initial.textColor.orEmpty()) }
    var iconUrl by remember { mutableStateOf(initial.iconUrl.orEmpty()) }
    var allowAuto by remember { mutableStateOf(initial.allowAutoApproval) }

    SelectableDialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(16.dp), color = MovizColors.BgSurface) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Bank Account", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Bank / Wallet Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Account Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = number, onValueChange = { number = it }, label = { Text("Account Number / IBAN") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = color, onValueChange = { color = it }, label = { Text("Card Hex") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = labelColor, onValueChange = { labelColor = it }, label = { Text("Label Hex") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = textColor, onValueChange = { textColor = it }, label = { Text("Text Hex") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = iconUrl, onValueChange = { iconUrl = it }, label = { Text("Icon URL") }, singleLine = true, modifier = Modifier.weight(1f))
                }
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
                                        labelColor = labelColor.trim().ifBlank { null },
                                        textColor = textColor.trim().ifBlank { null },
                                        iconUrl = iconUrl.trim().ifBlank { null },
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
    var dbId by remember { mutableStateOf(initial.databaseId) }
    var key by remember { mutableStateOf(initial.key) }

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            color = MovizColors.BgSurface
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Target Database Account", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Target Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = dbId, onValueChange = { dbId = it }, label = { Text("Firestore Database ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = key, onValueChange = { key = it }, label = { Text("Target Service Account JSON") }, minLines = 4, maxLines = 8, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(initial.copy(title = title.trim(), databaseId = dbId.trim().ifBlank { "moviznow-app" }, key = key.trim()))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) { Text("Save Target") }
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
