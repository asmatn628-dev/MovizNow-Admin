package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.moviznow.admin.data.model.AppSettings
import com.moviznow.admin.data.model.BankAccount
import com.moviznow.admin.data.remote.ApiClient
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.util.UUID

@Composable
fun SyncAndSettingsScreen(
    state: AdminUiState,
    onSaveSettings: (AppSettings) -> Unit,
    onCheckSyncStatus: (Int) -> Unit,
    onCompareDatabases: (Int, Boolean, Boolean) -> Unit,
    onPushSync: (String, Int, Boolean, Boolean) -> Unit,
    onPullSync: (String, Int, Boolean, Boolean) -> Unit,
    onRefreshGmailStatus: () -> Unit,
    onSyncGmailTokenManual: (String, String?) -> Unit,
    onTestBankSearch: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val cur = state.appSettings

    var apiBaseUrl by remember { mutableStateOf(ApiClient.getBaseUrl()) }
    var headerText by remember(cur) { mutableStateOf(cur.headerText) }
    var defaultAppImage by remember(cur) { mutableStateOf(cur.defaultAppImage) }
    var itemsPerPage by remember(cur) { mutableStateOf(cur.itemsPerPage.toString()) }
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
    var trialEnabled by remember(cur) { mutableStateOf(cur.isTrialEnabled) }
    var phoneLoginEnabled by remember(cur) { mutableStateOf(cur.isPhoneLoginEnabled) }
    var paymentEnabled by remember(cur) { mutableStateOf(cur.isPaymentEnabled) }
    var contactEnabled by remember(cur) { mutableStateOf(cur.isAdminContactEnabled) }

    var gmailTokenInput by remember { mutableStateOf("") }
    var gmailEmailInput by remember { mutableStateOf("") }

    // DB Sync states
    @Suppress("UNCHECKED_CAST")
    val syncTargets = remember(state.rawSettingsData) {
        val sa = state.rawSettingsData["serviceAccounts"] as? Map<String, Any?> ?: emptyMap()
        val list = sa["targets"] as? List<Map<String, Any?>> ?: emptyList()
        list.mapIndexed { idx, m ->
            val label = m["name"]?.toString()?.takeIf { it.isNotBlank() }
                ?: m["databaseId"]?.toString()?.takeIf { it.isNotBlank() }
                ?: "Target #${idx + 1}"
            idx to label
        }.ifEmpty { listOf(0 to "Primary Target") }
    }
    var selectedTargetIdx by remember { mutableIntStateOf(0) }
    var onlyPublished by remember { mutableStateOf(false) }
    var syncAllData by remember { mutableStateOf(false) }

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
                OutlinedTextField(value = defaultAppImage, onValueChange = { defaultAppImage = it }, label = { Text("Default App Poster / Image URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())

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

                SettingToggleRow("Maintenance Mode", maintenanceMode) { maintenanceMode = it }
                if (maintenanceMode) {
                    OutlinedTextField(value = maintenanceMsg, onValueChange = { maintenanceMsg = it }, label = { Text("Maintenance Message") }, modifier = Modifier.fillMaxWidth())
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

                Button(
                    onClick = {
                        onSaveSettings(
                            cur.copy(
                                headerText = headerText.trim(),
                                defaultAppImage = defaultAppImage.trim(),
                                itemsPerPage = itemsPerPage.toIntOrNull()?.coerceIn(5, 100) ?: cur.itemsPerPage,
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
                                isTrialEnabled = trialEnabled,
                                isPhoneLoginEnabled = phoneLoginEnabled,
                                isPaymentEnabled = paymentEnabled,
                                isAdminContactEnabled = contactEnabled
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Settings to Firestore", fontWeight = FontWeight.Bold)
                }

                HorizontalDivider(color = MovizColors.Border)

                // Gmail AI Manual Token Sync Card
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
                        OutlinedButton(onClick = onTestBankSearch, enabled = !state.isTestingBankSearch, modifier = Modifier.fillMaxWidth()) {
                            Text(if (state.isTestingBankSearch) "Searching Bank Emails..." else "Test Bank Email Search", fontSize = 12.sp)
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

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            Button(
                                onClick = { onPushSync("changed", selectedTargetIdx, onlyPublished, syncAllData) },
                                enabled = !state.isRunningSync,
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                            ) {
                                Text(if (state.isRunningSync) "Syncing..." else "Push Changed", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            OutlinedButton(onClick = { onPushSync("all", selectedTargetIdx, onlyPublished, syncAllData) }, enabled = !state.isRunningSync) {
                                Text("Push All", fontSize = 12.sp)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            OutlinedButton(onClick = { onPullSync("missing", selectedTargetIdx, onlyPublished, syncAllData) }, enabled = !state.isRunningSync) {
                                Text("Pull Missing", fontSize = 12.sp)
                            }
                            OutlinedButton(onClick = { onPullSync("changed", selectedTargetIdx, onlyPublished, syncAllData) }, enabled = !state.isRunningSync) {
                                Text("Pull Changed", fontSize = 12.sp)
                            }
                            OutlinedButton(onClick = { onPullSync("all", selectedTargetIdx, onlyPublished, syncAllData) }, enabled = !state.isRunningSync) {
                                Text("Pull All", fontSize = 12.sp)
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
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Database Diff Summary", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            state.syncDiffs.forEach { d ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(d.collection, color = MovizColors.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                                    Text(
                                        "+T:${d.missingInTarget}  +S:${d.missingInSource}  Δ:${d.different}",
                                        color = MovizColors.TextSecondary,
                                        fontSize = 12.sp
                                    )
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
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Sync Logs", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            state.syncLogs.take(30).forEach { line ->
                                Text(line, color = MovizColors.TextSecondary, fontSize = 11.sp)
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
    var allowAuto by remember { mutableStateOf(initial.allowAutoApproval) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(16.dp), color = MovizColors.BgSurface) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Bank Account", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Bank / Wallet Name (e.g. Easypaisa)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Account Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = number, onValueChange = { number = it }, label = { Text("Account Number / IBAN") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = color, onValueChange = { color = it }, label = { Text("Accent Color Hex") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
