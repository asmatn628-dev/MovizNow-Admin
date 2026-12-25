package com.moviznow.admin.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.AppSettings
import com.moviznow.admin.ui.components.DragHandleButton
import com.moviznow.admin.ui.components.draggableReorderItem
import com.moviznow.admin.data.model.BankAccount
import com.moviznow.admin.data.model.EmailSettings
import com.moviznow.admin.data.model.ServiceAccountTarget
import com.moviznow.admin.data.model.ServiceAccountsConfig
import com.moviznow.admin.data.model.SyncDiffItem
import com.moviznow.admin.data.remote.ApiClient
import com.moviznow.admin.data.remote.DomainOverrideSupport
import com.moviznow.admin.data.security.BiometricLockManager
import com.moviznow.admin.ui.components.LoadingButton
import com.moviznow.admin.ui.components.LoadingOutlinedButton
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
    onClearSyncLogs: () -> Unit = {},
    onRegisterDeviceFcm: () -> Unit = {},
    isCheckingUpdate: Boolean = false,
    productionBuildDateTime: String = "",
    onCheckAppUpdate: () -> Unit = {},
    biometricLockEnabled: Boolean = false,
    biometricLockTimeoutSec: Int = 0,
    onToggleBiometricLock: (Boolean) -> Unit = {},
    onChangeBiometricTimeout: (Int) -> Unit = {},
    onLockAppNow: () -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val cur = state.appSettings

    // General & App Settings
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
    var resendWebhookSecret by remember(cur) { mutableStateOf(cur.emailSettings.resendWebhookSecret) }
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

    // DB Sync states
    val context = LocalContext.current
    val syncTargets = remember(cur.serviceAccounts.targets, state.rawSettingsData) {
        if (cur.serviceAccounts.targets.isNotEmpty()) {
            cur.serviceAccounts.targets.mapIndexed { idx, t ->
                idx to t.title.ifBlank { t.databaseId.ifBlank { "Target #${idx + 1}" } }
            }
        } else {
            val sa = state.rawSettingsData["serviceAccounts"] as? Map<*, *> ?: emptyMap<Any, Any>()
            val list = (sa["targets"] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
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
            resendWebhookSecret = resendWebhookSecret.trim(),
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
                DomainOverrideSupport.BackendServerUrlField(defaultUrl = ApiClient.getBaseUrl())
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
                        LoadingOutlinedButton(
                            onClick = onRegisterDeviceFcm,
                            isLoading = state.isRegisteringFcm,
                            loadingText = "Registering..."
                        ) {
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
                val biometricCapability = remember(context) { BiometricLockManager.checkCapability(context) }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MovizColors.BgSurface,
                    border = BorderStroke(
                        1.dp,
                        if (biometricLockEnabled) MovizColors.Emerald.copy(alpha = 0.45f) else MovizColors.Border
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (biometricLockEnabled) {
                                        MovizColors.Emerald.copy(alpha = 0.16f)
                                    } else {
                                        MovizColors.BgElevated
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Fingerprint,
                                            contentDescription = null,
                                            tint = if (biometricLockEnabled) MovizColors.Emerald else MovizColors.TextSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Device Biometrics Lock",
                                        color = MovizColors.TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = biometricCapability.statusLabel,
                                        color = if (biometricCapability.canAuthenticate) MovizColors.TextSecondary else MovizColors.Amber,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            Switch(
                                checked = biometricLockEnabled,
                                onCheckedChange = { want -> onToggleBiometricLock(want) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MovizColors.BgPrimary,
                                    checkedTrackColor = MovizColors.Emerald
                                )
                            )
                        }
                        if (biometricLockEnabled) {
                            HorizontalDivider(color = MovizColors.Border)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Auto-lock after leaving app",
                                    color = MovizColors.TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                OutlinedButton(
                                    onClick = onLockAppNow,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = MovizColors.Amber,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Lock Now", fontSize = 11.sp, color = MovizColors.Amber)
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(0, 30, 60, 300).forEach { seconds ->
                                    val selected = biometricLockTimeoutSec == seconds
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onChangeBiometricTimeout(seconds) },
                                        label = {
                                            Text(
                                                text = BiometricLockManager.timeoutLabel(seconds),
                                                fontSize = 11.sp
                                            )
                                        }
                                    )
                                }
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

                // Bank Accounts CRUD (Unified with Web PaymentMethods & AdminSettings fallback)
                val previewSettings = remember(accountTitle, accountNumber, bankAccounts) {
                    cur.copy(accountTitle = accountTitle, accountNumber = accountNumber, bankAccounts = bankAccounts)
                }
                val displayedBanks = remember(bankAccounts) {
                    bankAccounts.ifEmpty { ChunkCodec.DEFAULT_BANK_ACCOUNTS }
                }
                val isUsingDefaultBanks = bankAccounts.isEmpty()

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Bank Accounts (${displayedBanks.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        if (isUsingDefaultBanks) {
                            Text("Showing default 4 wallets (inheriting global number)", color = MovizColors.TextMuted, fontSize = 10.sp)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (isUsingDefaultBanks) {
                            OutlinedButton(
                                onClick = { bankAccounts = ChunkCodec.DEFAULT_BANK_ACCOUNTS },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("Customize Defaults", fontSize = 11.sp, color = MovizColors.Sky)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                editingBank = BankAccount(id = "bank_${UUID.randomUUID().toString().take(8)}")
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" Add Bank", fontSize = 12.sp)
                        }
                    }
                }
                displayedBanks.forEach { bank ->
                    val effectiveTitle = ChunkCodec.effectiveBankTitle(bank, previewSettings)
                    val effectiveNum = ChunkCodec.effectiveBankNumber(bank, previewSettings)
                    val isInheritedNum = bank.accountNumber.isBlank()
                    val isIban = ChunkCodec.isIbanNumber(effectiveNum)
                    val accentColor = remember(bank.labelColor, bank.color) {
                        val hex = (bank.labelColor ?: bank.color).trim()
                        runCatching { Color(android.graphics.Color.parseColor(if (hex.startsWith("#")) hex else "#$hex")) }
                            .getOrDefault(MovizColors.Emerald)
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MovizColors.BgSurface,
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(bank.name.ifBlank { "Bank Account" }, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    StatusBadge(text = if (isIban) "IBAN" else "ACCT", color = accentColor)
                                    if (isInheritedNum) {
                                        StatusBadge(text = "DEFAULT", color = MovizColors.TextMuted)
                                    }
                                }
                                Text(
                                    text = effectiveNum,
                                    color = accentColor,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = effectiveTitle,
                                    color = MovizColors.TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(effectiveNum))
                                    Toast.makeText(context, "Copied ${bank.name} number: $effectiveNum", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy Number", tint = MovizColors.Emerald, modifier = Modifier.size(17.dp))
                            }
                            IconButton(
                                onClick = {
                                    if (isUsingDefaultBanks) {
                                        bankAccounts = ChunkCodec.DEFAULT_BANK_ACCOUNTS
                                    }
                                    editingBank = bank
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MovizColors.TextSecondary, modifier = Modifier.size(17.dp))
                            }
                            if (!isUsingDefaultBanks) {
                                IconButton(
                                    onClick = { bankAccounts = bankAccounts.filterNot { it.id == bank.id } },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red, modifier = Modifier.size(17.dp))
                                }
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
                            OutlinedTextField(value = resendWebhookSecret, onValueChange = { resendWebhookSecret = it }, label = { Text("Resend Webhook Signing Secret (whsec_...)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
                                LoadingOutlinedButton(
                                    onClick = { onTestSmtpEmail(testSmtpRecipient.trim()) },
                                    isLoading = state.isTestingSmtp,
                                    loadingText = "Sending...",
                                    enabled = testSmtpRecipient.isNotBlank()
                                ) {
                                    Text("Test SMTP", fontSize = 11.sp)
                                }
                            }
                            state.lastSmtpTestResult?.let { (ok, msg) ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = (if (ok) MovizColors.Emerald else MovizColors.Red).copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, (if (ok) MovizColors.Emerald else MovizColors.Red).copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = msg,
                                        color = if (ok) MovizColors.Emerald else MovizColors.Red,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(8.dp)
                                    )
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
                                key("tab_$tabKey") {
                                    val isHidden = hiddenAdminTabs.contains(tabKey)
                                    var isDragging by remember { mutableStateOf(false) }
                                    var dragOffsetY by remember { mutableFloatStateOf(0f) }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .draggableReorderItem(isDragging, dragOffsetY),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        DragHandleButton(
                                            enabled = adminTabsOrder.size > 1,
                                            canMoveUp = idx > 0,
                                            canMoveDown = idx < adminTabsOrder.lastIndex,
                                            stepDp = 38.dp,
                                            onMoveUp = {
                                                val curIdx = adminTabsOrder.indexOf(tabKey)
                                                if (curIdx > 0) {
                                                    val mut = adminTabsOrder.toMutableList()
                                                    val tmp = mut[curIdx - 1]
                                                    mut[curIdx - 1] = mut[curIdx]
                                                    mut[curIdx] = tmp
                                                    adminTabsOrder = mut
                                                }
                                            },
                                            onMoveDown = {
                                                val curIdx = adminTabsOrder.indexOf(tabKey)
                                                if (curIdx >= 0 && curIdx < adminTabsOrder.lastIndex) {
                                                    val mut = adminTabsOrder.toMutableList()
                                                    val tmp = mut[curIdx + 1]
                                                    mut[curIdx + 1] = mut[curIdx]
                                                    mut[curIdx] = tmp
                                                    adminTabsOrder = mut
                                                }
                                            },
                                            onDragStateChange = { d, y -> isDragging = d; dragOffsetY = y }
                                        )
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
                            DomainOverrideSupport.applyPendingBaseUrl()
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

                Spacer(modifier = Modifier.height(24.dp))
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
                            LoadingOutlinedButton(
                                onClick = { onCheckSyncStatus(selectedTargetIdx) },
                                isLoading = state.isRunningSync,
                                loadingText = "Checking..."
                            ) {
                                Text("Check Status", fontSize = 12.sp)
                            }
                            LoadingOutlinedButton(
                                onClick = { onCompareDatabases(selectedTargetIdx, onlyPublished, syncAllData) },
                                isLoading = state.isRunningSync,
                                loadingText = "Comparing..."
                            ) {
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
                            LoadingButton(
                                onClick = { onPushSync(syncMode, selectedTargetIdx, onlyPublished, syncAllData, null) },
                                isLoading = state.isRunningSync,
                                loadingText = "Syncing...",
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                            ) {
                                Text("Push (${syncMode.uppercase()})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            LoadingOutlinedButton(
                                onClick = { onPullSync(syncMode, selectedTargetIdx, onlyPublished, syncAllData, null) },
                                isLoading = state.isRunningSync,
                                loadingText = "Syncing..."
                            ) {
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
                                    LoadingButton(
                                        onClick = { onPushSync("specific", selectedTargetIdx, onlyPublished, syncAllData, specificMap) },
                                        isLoading = state.isRunningSync,
                                        loadingText = "Pushing...",
                                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Push Selected ($totalSelectedIds)", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                    LoadingOutlinedButton(
                                        onClick = { onPullSync("specific", selectedTargetIdx, onlyPublished, syncAllData, specificMap) },
                                        isLoading = state.isRunningSync,
                                        loadingText = "Pulling...",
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

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    editingBank?.let { bank ->
        BankAccountEditorDialog(
            initial = bank,
            globalDefaultTitle = accountTitle.trim().ifBlank { "Asmat Ullah" },
            globalDefaultNumber = accountNumber.trim().ifBlank { "03416286423" },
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
    globalDefaultTitle: String,
    globalDefaultNumber: String,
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

    val previewNumber = number.trim().ifBlank { globalDefaultNumber }
    val previewTitle = title.trim().ifBlank { globalDefaultTitle }
    val previewIsIban = ChunkCodec.isIbanNumber(previewNumber)

    SelectableDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            shape = RoundedCornerShape(16.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Bank Account", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Bank / Wallet Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Account Title (blank = $globalDefaultTitle)") },
                    placeholder = { Text(globalDefaultTitle) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = number,
                    onValueChange = { number = it },
                    label = { Text("Account Number / IBAN (blank = $globalDefaultNumber)") },
                    placeholder = { Text(globalDefaultNumber) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MovizColors.BgElevated,
                    border = BorderStroke(1.dp, MovizColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "LIVE PREVIEW (${if (previewIsIban) "IBAN" else "ACCOUNT NUMBER"})",
                            color = MovizColors.TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(previewNumber, color = MovizColors.Emerald, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(previewTitle, color = MovizColors.TextSecondary, fontSize = 11.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = color, onValueChange = { color = it }, label = { Text("Card Hex") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = labelColor, onValueChange = { labelColor = it }, label = { Text("Label Hex") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = textColor, onValueChange = { textColor = it }, label = { Text("Text Hex") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = iconUrl, onValueChange = { iconUrl = it }, label = { Text("Icon URL") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (name.isNotBlank()) {
                                onSave(
                                    initial.copy(
                                        name = name.trim(),
                                        accountTitle = title.trim(),
                                        accountNumber = number.trim(),
                                        color = color.trim().ifBlank { "#10B981" },
                                        labelColor = labelColor.trim().ifBlank { null },
                                        textColor = textColor.trim().ifBlank { null },
                                        iconUrl = iconUrl.trim().ifBlank { null }
                                    )
                                )
                            }
                        },
                        enabled = name.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) { Text("Apply", fontWeight = FontWeight.Bold) }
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
