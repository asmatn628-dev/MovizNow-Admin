package com.moviznow.admin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlaylistAddCheck
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moviznow.admin.ui.components.MovizConfirmDialog
import com.moviznow.admin.ui.screens.AnalyticsScreen
import com.moviznow.admin.ui.screens.CollectionsScreen
import com.moviznow.admin.ui.screens.ContentScreen
import com.moviznow.admin.ui.screens.ContentSyncScreen
import com.moviznow.admin.ui.screens.DashboardScreen
import com.moviznow.admin.ui.screens.ErrorLinksScreen
import com.moviznow.admin.ui.screens.IncomeScreen
import com.moviznow.admin.ui.screens.LoginScreen
import com.moviznow.admin.ui.screens.MovieRequestsScreen
import com.moviznow.admin.ui.screens.NotificationsScreen
import com.moviznow.admin.ui.screens.OrdersScreen
import com.moviznow.admin.ui.screens.ReportedLinksScreen
import com.moviznow.admin.ui.screens.SelectedContentScreen
import com.moviznow.admin.ui.screens.SettingsScreen
import com.moviznow.admin.ui.screens.UserManagersScreen
import com.moviznow.admin.ui.screens.UsersScreen
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.MovizNowAdminTheme
import com.moviznow.admin.ui.theme.roleLabel
import com.moviznow.admin.ui.viewmodel.AdminNavDestination
import com.moviznow.admin.ui.viewmodel.AdminViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MovizNowAdminTheme {
                MovizNowAdminRoot()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovizNowAdminRoot(vm: AdminViewModel = viewModel()) {
    val state by vm.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var currentDest by remember { mutableStateOf(AdminNavDestination.DASHBOARD) }
    var confirmSignOut by remember { mutableStateOf(false) }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearToast()
        }
    }

    if (state.isCheckingAuth) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MovizColors.BgPrimary),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = MovizColors.Emerald)
        }
        return
    }

    val admin = state.currentAdmin
    if (admin == null) {
        LoginScreen(
            isLoggingIn = state.isLoggingIn,
            authError = state.authError,
            authInfoMessage = state.authInfoMessage,
            whatsappStep = state.whatsappStep,
            whatsappLookup = state.whatsappLookup,
            supportNumber = state.appSettings.supportNumber,
            onSignInEmail = vm::signIn,
            onSignInGoogleIdToken = vm::signInWithGoogleIdToken,
            onSignInGoogleOAuth = vm::signInWithGoogleOAuth,
            onReportAuthError = vm::reportAuthError,
            onLookupWhatsApp = vm::lookupWhatsAppNumber,
            onSignInWhatsAppPassword = vm::signInWithWhatsAppPassword,
            onSetWhatsAppInitialPassword = vm::setWhatsAppInitialPassword,
            onSendWhatsAppOtp = vm::sendWhatsAppLoginOtp,
            onVerifyOtpAndSetPassword = vm::verifyOtpAndSetPassword,
            onSendPasswordReset = vm::sendPasswordResetForWhatsApp,
            onResetWhatsAppFlow = vm::resetWhatsAppFlow
        )
        return
    }

    val allowed = vm.allowedDestinations()
    if (!allowed.contains(currentDest) && allowed.isNotEmpty()) {
        currentDest = allowed.first()
    }

    val drawerSections = listOf(
        "Overview" to listOf(AdminNavDestination.DASHBOARD, AdminNavDestination.ANALYTICS),
        "Catalog" to listOf(AdminNavDestination.CONTENT, AdminNavDestination.COLLECTIONS),
        "Users & Access" to listOf(AdminNavDestination.USERS, AdminNavDestination.USER_MANAGERS, AdminNavDestination.SELECTED_CONTENT),
        "Operations" to listOf(AdminNavDestination.ORDERS, AdminNavDestination.INCOME, AdminNavDestination.REQUESTS, AdminNavDestination.REPORTED_LINKS, AdminNavDestination.ERROR_LINKS),
        "Tools" to listOf(AdminNavDestination.NOTIFICATIONS, AdminNavDestination.SYNC, AdminNavDestination.SETTINGS)
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = MovizColors.BgSurface) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = state.appSettings.headerText,
                            color = MovizColors.Emerald,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                        Text(
                            text = "${admin.effectiveName} • ${roleLabel(admin.role)}",
                            color = MovizColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    HorizontalDivider(color = MovizColors.Border)
                    Spacer(modifier = Modifier.height(6.dp))

                    drawerSections.forEach { (sectionTitle, sectionDests) ->
                        val visibleInSection = sectionDests.filter { allowed.contains(it) }
                        if (visibleInSection.isNotEmpty()) {
                            Text(
                                text = sectionTitle.uppercase(),
                                color = MovizColors.TextMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                            )
                            visibleInSection.forEach { dest ->
                                val badgeCount = when (dest) {
                                    AdminNavDestination.ORDERS -> state.pendingOrdersCount
                                    AdminNavDestination.REPORTED_LINKS -> state.pendingReportedLinksCount
                                    AdminNavDestination.REQUESTS -> state.pendingRequestsCount
                                    AdminNavDestination.USERS -> state.pendingChangesCount
                                    else -> 0
                                }
                                NavigationDrawerItem(
                                    label = { Text(dest.label, fontSize = 14.sp) },
                                    icon = { Icon(iconForDest(dest), contentDescription = null) },
                                    badge = if (badgeCount > 0) ({
                                        Badge(containerColor = MovizColors.Amber) { Text("$badgeCount", color = androidx.compose.ui.graphics.Color.Black) }
                                    }) else null,
                                    selected = currentDest == dest,
                                    onClick = {
                                        if (dest != AdminNavDestination.USERS) {
                                            vm.setManagedByFilter(null)
                                        }
                                        currentDest = dest
                                        scope.launch { drawerState.close() }
                                    },
                                    colors = NavigationDrawerItemDefaults.colors(
                                        selectedContainerColor = MovizColors.Emerald.copy(alpha = 0.14f),
                                        selectedIconColor = MovizColors.Emerald,
                                        selectedTextColor = MovizColors.Emerald,
                                        unselectedIconColor = MovizColors.TextSecondary,
                                        unselectedTextColor = MovizColors.TextSecondary
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))
                    HorizontalDivider(color = MovizColors.Border)
                    NavigationDrawerItem(
                        label = { Text("Sign Out", color = MovizColors.Red) },
                        icon = { Icon(Icons.Default.Logout, contentDescription = null, tint = MovizColors.Red) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            confirmSignOut = true
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                    Text(
                        text = "MovizNow Admin v${BuildConfig.VERSION_NAME}",
                        color = MovizColors.TextMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }
        }
    ) {
        Scaffold(
            containerColor = MovizColors.BgPrimary,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MovizColors.BgSurface,
                        titleContentColor = MovizColors.TextPrimary
                    ),
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Menu", tint = MovizColors.TextPrimary)
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = currentDest.label,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            )
                            Text(
                                text = "${state.appSettings.headerText} Admin",
                                color = MovizColors.Emerald,
                                fontSize = 11.sp
                            )
                        }
                    },
                    actions = {
                        if (state.pendingChangesCount > 0) {
                            IconButton(onClick = vm::syncPendingUserChanges) {
                                BadgedBox(badge = { Badge { Text("${state.pendingChangesCount}") } }) {
                                    Icon(Icons.Default.CloudUpload, contentDescription = "Sync Pending", tint = MovizColors.Amber)
                                }
                            }
                        }
                        IconButton(onClick = { vm.loadAllAdminData(isManualRefresh = true) }) {
                            if (state.isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MovizColors.Emerald,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = MovizColors.TextSecondary)
                            }
                        }
                    }
                )
            },
            bottomBar = {
                val primaryNavCandidates = listOf(
                    AdminNavDestination.DASHBOARD,
                    AdminNavDestination.USERS,
                    AdminNavDestination.ORDERS,
                    AdminNavDestination.CONTENT
                )
                val bottomItems = allowed.filter { primaryNavCandidates.contains(it) }.ifEmpty { allowed.take(4) }
                if (bottomItems.size > 1) {
                    NavigationBar(containerColor = MovizColors.BgSurface) {
                        bottomItems.forEach { dest ->
                            NavigationBarItem(
                                selected = currentDest == dest,
                                onClick = { currentDest = dest },
                                icon = {
                                    val count = when (dest) {
                                        AdminNavDestination.ORDERS -> state.pendingOrdersCount
                                        AdminNavDestination.USERS -> state.pendingChangesCount
                                        else -> 0
                                    }
                                    if (count > 0) {
                                        BadgedBox(badge = { Badge { Text("$count") } }) {
                                            Icon(iconForDest(dest), contentDescription = dest.label)
                                        }
                                    } else {
                                        Icon(iconForDest(dest), contentDescription = dest.label)
                                    }
                                },
                                label = { Text(dest.id, fontSize = 10.sp) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MovizColors.Emerald,
                                    selectedTextColor = MovizColors.Emerald,
                                    indicatorColor = MovizColors.Emerald.copy(alpha = 0.14f),
                                    unselectedIconColor = MovizColors.TextMuted,
                                    unselectedTextColor = MovizColors.TextMuted
                                )
                            )
                        }
                    }
                }
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                if (state.isLoading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = MovizColors.Emerald)
                            Text("Loading moviznow-app data...", color = MovizColors.TextSecondary, fontSize = 13.sp)
                        }
                    }
                } else {
                    when (currentDest) {
                        AdminNavDestination.DASHBOARD -> DashboardScreen(
                            state = state,
                            allowedDestinations = allowed,
                            onNavigate = { currentDest = it },
                            onSyncUsers = vm::syncPendingUserChanges,
                            onRunExpiryCheck = { vm.runExpiryCheck(false) }
                        )
                        AdminNavDestination.ANALYTICS -> AnalyticsScreen(state = state)
                        AdminNavDestination.ORDERS -> OrdersScreen(
                            state = state,
                            onApproveOrder = vm::approveOrder,
                            onDeclineOrder = vm::declineOrder,
                            onEditOrder = vm::editOrder,
                            onDeleteOrder = vm::deleteOrder,
                            onAiVerifyOrder = vm::verifyOrderWithAi,
                            onVerifyAllPendingWithAi = vm::verifyAllPendingOrdersWithAi,
                            onRefreshGmailStatus = vm::refreshGmailStatus,
                            onTestBankSearch = vm::testBankEmailSearch
                        )
                        AdminNavDestination.CONTENT -> ContentScreen(
                            state = state,
                            onSaveContent = vm::saveContent,
                            onDeleteContent = vm::deleteContent,
                            onBatchUpdateStatus = vm::batchUpdateContentStatus,
                            onBatchDeleteContents = vm::batchDeleteContents,
                            onSaveContentOrders = vm::saveContentOrders,
                            onScanQualityUpgrades = vm::scanQualityUpgrades,
                            onApplyQualityUpgrade = vm::applyQualityUpgrade,
                            onBatchEnrichTmdb = vm::batchEnrichMissingMetadata,
                            onSearchTmdb = vm::searchTmdb,
                            onClearTmdb = vm::clearTmdbResults,
                            onFetchTmdbFull = vm::fetchTmdbFullAndApply,
                            onFetchTmdbSeason = vm::fetchTmdbSeason,
                            onFetchImdb = vm::fetchImdbDetails,
                            onSearchYoutube = vm::findYoutubeTrailer,
                            onShortenUrl = vm::shortenLinkTinyUrl,
                            onExtractLinks = vm::extractLinksFromSourceUrl,
                            onClearExtracted = vm::clearExtractedLinks,
                            onSaveGenre = vm::saveGenre,
                            onDeleteGenre = vm::deleteGenre,
                            onSaveLanguage = vm::saveLanguage,
                            onDeleteLanguage = vm::deleteLanguage,
                            onSaveQuality = vm::saveQuality,
                            onDeleteQuality = vm::deleteQuality
                        )
                        AdminNavDestination.COLLECTIONS -> CollectionsScreen(
                            state = state,
                            onSaveCollection = vm::saveCollection,
                            onMoveCollection = vm::moveCollection,
                            onDeleteCollection = vm::deleteCollection
                        )
                        AdminNavDestination.USERS -> UsersScreen(
                            state = state,
                            onQueueUserUpdate = vm::queueUserUpdate,
                            onQueueBulkUserUpdates = vm::queueBulkUserUpdates,
                            onSyncPending = vm::syncPendingUserChanges,
                            onToggleWhitelist = vm::toggleUserWhitelist,
                            onLoadWhitelistedPhones = vm::loadWhitelistedPhones,
                            onAddWhitelistPhoneDirect = vm::addWhitelistedPhoneDirect,
                            onRemoveWhitelistPhoneDirect = vm::removeWhitelistedPhoneDirect,
                            onLoadChunkMetaDoc = vm::loadChunkMetaDoc,
                            onSaveChunkMetaDoc = vm::saveChunkMetaDoc,
                            onDeleteUser = vm::deleteUser,
                            onDeleteUsersBulk = vm::deleteUsers,
                            onCreateManualUser = vm::createManualUser,
                            onAdminResetPassword = vm::adminResetUserPassword,
                            onSendStatusEmail = vm::notifyUserMembershipEmail,
                            onSendMembershipUpdateEmail = vm::sendMembershipUpdateNotificationEmail,
                            onClearManagedByFilter = { vm.setManagedByFilter(null) }
                        )
                        AdminNavDestination.USER_MANAGERS -> UserManagersScreen(
                            state = state,
                            onOpenManagedUsers = { mgrUid ->
                                vm.setManagedByFilter(mgrUid)
                                currentDest = AdminNavDestination.USERS
                            },
                            onRemoveUserManager = vm::removeUserManager
                        )
                        AdminNavDestination.SELECTED_CONTENT -> SelectedContentScreen(
                            state = state,
                            onQueueUserUpdate = vm::queueUserUpdate,
                            onSyncPending = vm::syncPendingUserChanges
                        )
                        AdminNavDestination.INCOME -> IncomeScreen(
                            state = state,
                            onAddIncome = vm::addIncomeRecord,
                            onUpdateIncome = vm::updateIncomeRecord,
                            onDeleteIncome = vm::deleteIncomeRecord
                        )
                        AdminNavDestination.ERROR_LINKS -> ErrorLinksScreen(
                            state = state,
                            onStartScan = vm::startCatalogLinkScan,
                            onStopScan = vm::stopCatalogLinkScan,
                            onFixLink = vm::fixCatalogErrorLink,
                            onDeleteLink = vm::deleteCatalogErrorLink
                        )
                        AdminNavDestination.REPORTED_LINKS -> ReportedLinksScreen(
                            state = state,
                            onCheckLinkHealth = vm::checkLinkHealth,
                            onFixReportedLink = vm::fixReportedLinkInCatalog,
                            onResolveReport = vm::resolveReportedLink,
                            onDeleteReport = vm::deleteReportedLink,
                            onOpenErrorScanner = { currentDest = AdminNavDestination.ERROR_LINKS }
                        )
                        AdminNavDestination.NOTIFICATIONS -> NotificationsScreen(
                            state = state,
                            onResolveAudienceUserIds = vm::resolveAudienceUserIds,
                            onSendNotification = vm::sendNotification,
                            onDeleteNotificationHistory = vm::deleteNotificationHistoryItem,
                            onRunExpiryCheck = vm::runExpiryCheck,
                            onSaveTemplate = vm::saveTemplate,
                            onDeleteTemplate = vm::deleteTemplate
                        )
                        AdminNavDestination.REQUESTS -> MovieRequestsScreen(
                            state = state,
                            onUpdateRequestStatus = vm::updateMovieRequestStatus,
                            onDeleteMovieRequest = vm::deleteMovieRequest
                        )
                        AdminNavDestination.SYNC -> ContentSyncScreen(
                            state = state,
                            onCheckSyncStatus = vm::checkDatabaseSyncStatus,
                            onCompareDatabases = vm::compareDatabases,
                            onPushSync = vm::pushDatabaseSync,
                            onPullSync = vm::pullDatabaseSync,
                            onClearLogs = vm::clearSyncLogs
                        )
                        AdminNavDestination.SETTINGS -> SettingsScreen(
                            state = state,
                            onSaveSettings = vm::saveAppSettings,
                            onTestSmtp = vm::testSmtpConnection,
                            onLoadApkInfo = vm::loadApkReleaseInfo,
                            onDeduplicateFcm = vm::deduplicateFcmRegistry,
                            onRefreshGmailStatus = vm::refreshGmailStatus,
                            onSyncGmailTokenManual = vm::syncGmailTokenManual,
                            onDisconnectGmail = vm::disconnectGmail,
                            onTestBankSearch = { vm.testBankEmailSearch(null) }
                        )
                    }
                }
            }
        }
    }

    if (confirmSignOut) {
        MovizConfirmDialog(
            title = "Sign Out?",
            message = "Sign out of ${admin.effectiveName}'s admin session?",
            confirmLabel = "Sign Out",
            onConfirm = vm::signOut,
            onDismiss = { confirmSignOut = false }
        )
    }
}

private fun iconForDest(dest: AdminNavDestination): ImageVector = when (dest) {
    AdminNavDestination.DASHBOARD -> Icons.Default.Dashboard
    AdminNavDestination.ANALYTICS -> Icons.Default.Analytics
    AdminNavDestination.ORDERS -> Icons.Default.ReceiptLong
    AdminNavDestination.CONTENT -> Icons.Default.Movie
    AdminNavDestination.COLLECTIONS -> Icons.Default.CollectionsBookmark
    AdminNavDestination.USERS -> Icons.Default.People
    AdminNavDestination.USER_MANAGERS -> Icons.Default.SupervisorAccount
    AdminNavDestination.SELECTED_CONTENT -> Icons.Default.PlaylistAddCheck
    AdminNavDestination.INCOME -> Icons.Default.MonetizationOn
    AdminNavDestination.ERROR_LINKS -> Icons.Default.LinkOff
    AdminNavDestination.REPORTED_LINKS -> Icons.Default.ReportProblem
    AdminNavDestination.NOTIFICATIONS -> Icons.Default.Notifications
    AdminNavDestination.REQUESTS -> Icons.Default.Movie
    AdminNavDestination.SYNC -> Icons.Default.Sync
    AdminNavDestination.SETTINGS -> Icons.Default.Settings
}
