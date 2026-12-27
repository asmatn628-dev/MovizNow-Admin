package com.moviznow.admin

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlaylistAddCheck
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.firebase.MovizNowFirebase
import com.moviznow.admin.data.local.LocalAdminCache
import com.moviznow.admin.data.model.AdminUpdateInfo
import com.moviznow.admin.data.model.AppNotification
import com.moviznow.admin.data.security.BiometricLockManager
import com.moviznow.admin.data.security.GitHubAuthSecurity
import com.moviznow.admin.data.updater.AdminUpdateManager
import com.moviznow.admin.data.util.CatalogSyncMode
import com.moviznow.admin.data.util.CatalogSyncPayloadBuilder
import com.moviznow.admin.data.util.SyncTargetType
import com.moviznow.admin.ui.components.AppUpdateDialog
import com.moviznow.admin.ui.components.ContentSyncTargetsDialog
import com.moviznow.admin.ui.components.PendingChangesReviewDialog
import com.moviznow.admin.ui.screens.AnalyticsAndIncomeScreen
import com.moviznow.admin.ui.screens.ContentScreen
import com.moviznow.admin.ui.screens.DashboardScreen
import com.moviznow.admin.ui.screens.EmailsScreen
import com.moviznow.admin.ui.screens.ErrorLinksScreen
import com.moviznow.admin.ui.screens.LoginScreen
import com.moviznow.admin.ui.screens.NotificationsScreen
import com.moviznow.admin.ui.screens.OrdersScreen
import com.moviznow.admin.ui.screens.RequestsAndReportsScreen
import com.moviznow.admin.ui.screens.ReviewsScreen
import com.moviznow.admin.ui.screens.SelectedContentScreen
import com.moviznow.admin.ui.screens.SyncAndSettingsScreen
import com.moviznow.admin.ui.screens.TaxonomyScreen
import com.moviznow.admin.ui.screens.UserManagersScreen
import com.moviznow.admin.ui.screens.UsersScreen
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.MovizNowAdminTheme
import com.moviznow.admin.ui.theme.roleLabel
import com.moviznow.admin.ui.viewmodel.AdminNavDestination
import com.moviznow.admin.ui.viewmodel.AdminViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    private var latestIntent by mutableStateOf<Intent?>(null)
    private val requestNotificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        latestIntent = intent
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            MovizNowAdminTheme {
                MovizNowAdminRoot(incomingIntent = latestIntent)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        latestIntent = intent
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovizNowAdminRoot(
    incomingIntent: Intent? = null,
    vm: AdminViewModel = viewModel()
) {
    val state by vm.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var currentDest by remember { mutableStateOf(AdminNavDestination.DASHBOARD) }
    var showPendingReviewModal by remember { mutableStateOf(false) }
    var showContentSyncTargetsModal by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val activity = context as? FragmentActivity
    var lastBackPressMs by remember { mutableLongStateOf(0L) }

    // Device Biometrics Lock state
    var biometricLockEnabled by remember { mutableStateOf(LocalAdminCache.isBiometricLockEnabled) }
    var biometricLockTimeoutSec by remember { mutableIntStateOf(LocalAdminCache.biometricLockTimeoutSec) }
    var isAppLocked by remember { mutableStateOf(LocalAdminCache.isBiometricLockEnabled) }
    var isBiometricPromptActive by remember { mutableStateOf(false) }
    var lockErrorMessage by remember { mutableStateOf<String?>(null) }
    var lastBackgroundedAtMs by remember { mutableLongStateOf(0L) }

    val latestLockEnabled by rememberUpdatedState(biometricLockEnabled)
    val latestTimeoutSec by rememberUpdatedState(biometricLockTimeoutSec)
    val latestPromptActive by rememberUpdatedState(isBiometricPromptActive)
    val latestAppLocked by rememberUpdatedState(isAppLocked)

    fun triggerBiometricUnlock() {
        val host = activity ?: return
        if (!isAppLocked || isBiometricPromptActive) return
        val cap = BiometricLockManager.checkCapability(host)
        if (!cap.canAuthenticate) {
            // If user removed device PIN/biometrics in Android Settings, do not permanently lock them out
            LocalAdminCache.isBiometricLockEnabled = false
            biometricLockEnabled = false
            isAppLocked = false
            lockErrorMessage = null
            Toast.makeText(host, "Device screen lock removed; Biometrics Lock disabled.", Toast.LENGTH_LONG).show()
            return
        }
        isBiometricPromptActive = true
        lockErrorMessage = null
        BiometricLockManager.authenticate(
            activity = host,
            title = "Unlock ${state.appSettings.headerText.ifBlank { "MovizNow" }} Admin",
            subtitle = "Use fingerprint, face, or device PIN",
            onSuccess = {
                isBiometricPromptActive = false
                isAppLocked = false
                lockErrorMessage = null
                lastBackgroundedAtMs = 0L
            },
            onCancelled = {
                isBiometricPromptActive = false
                lockErrorMessage = "Authentication cancelled. Tap Unlock to try again."
            },
            onError = { err ->
                isBiometricPromptActive = false
                lockErrorMessage = err
            }
        )
    }

    fun handleToggleBiometricLock(wantEnabled: Boolean) {
        val host = activity ?: return
        if (wantEnabled) {
            val cap = BiometricLockManager.checkCapability(host)
            if (!cap.canAuthenticate) {
                Toast.makeText(
                    host,
                    "Please enroll a fingerprint, face unlock, or device PIN in Android Settings first.",
                    Toast.LENGTH_LONG
                ).show()
                return
            }
        }
        if (isBiometricPromptActive) return
        isBiometricPromptActive = true
        BiometricLockManager.authenticate(
            activity = host,
            title = if (wantEnabled) "Enable Biometrics Lock" else "Disable Biometrics Lock",
            subtitle = if (wantEnabled) {
                "Verify your identity to protect MovizNow Admin"
            } else {
                "Verify your identity to turn off device lock"
            },
            onSuccess = {
                isBiometricPromptActive = false
                LocalAdminCache.isBiometricLockEnabled = wantEnabled
                biometricLockEnabled = wantEnabled
                if (!wantEnabled) {
                    isAppLocked = false
                    lockErrorMessage = null
                }
                Toast.makeText(
                    host,
                    if (wantEnabled) "Device Biometrics Lock enabled" else "Device Biometrics Lock disabled",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onCancelled = {
                isBiometricPromptActive = false
            },
            onError = { err ->
                isBiometricPromptActive = false
                Toast.makeText(host, err, Toast.LENGTH_SHORT).show()
            }
        )
    }

    DisposableEffect(activity) {
        val lifecycle = activity?.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (latestLockEnabled && !latestPromptActive && !latestAppLocked) {
                        lastBackgroundedAtMs = System.currentTimeMillis()
                    }
                }
                Lifecycle.Event.ON_START -> {
                    if (latestLockEnabled && !latestPromptActive && lastBackgroundedAtMs > 0L) {
                        val elapsedMs = System.currentTimeMillis() - lastBackgroundedAtMs
                        if (elapsedMs >= latestTimeoutSec * 1000L) {
                            isAppLocked = true
                            lockErrorMessage = null
                        }
                        lastBackgroundedAtMs = 0L
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    vm.onAppForegrounded()
                }
                else -> Unit
            }
        }
        lifecycle?.addObserver(observer)
        onDispose {
            lifecycle?.removeObserver(observer)
        }
    }

    LaunchedEffect(isAppLocked) {
        if (isAppLocked) {
            delay(180L)
            triggerBiometricUnlock()
        }
    }

    BackHandler(enabled = true) {
        when {
            isAppLocked -> {
                activity?.finish()
            }
            drawerState.isOpen -> {
                scope.launch { drawerState.close() }
            }
            showContentSyncTargetsModal -> {
                if (!state.isSyncingContent && !state.isSyncingLocalGitHub && !state.isSyncingLocalR2) {
                    showContentSyncTargetsModal = false
                }
            }
            showPendingReviewModal -> {
                showPendingReviewModal = false
            }
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs <= 2000L) {
                    activity?.finish()
                } else {
                    lastBackPressMs = now
                    Toast.makeText(context, "Press back again to exit", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LaunchedEffect(incomingIntent) {
        val notifId = incomingIntent?.getIntExtra("notification_id", -1) ?: -1
        if (notifId > 0) {
            runCatching {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancel(notifId)
            }
        }
        val extraTitle = incomingIntent?.getStringExtra("title")?.trim().orEmpty()
        val extraBody = incomingIntent?.getStringExtra("body")?.trim().orEmpty()
        if (extraTitle.isNotBlank() || extraBody.isNotBlank()) {
            runCatching {
                LocalAdminCache.init(context)
                val parsedTargetUids = buildList {
                    incomingIntent?.getStringExtra("targetUserIds")
                        ?.split(",")
                        ?.map { it.trim() }
                        ?.filter { it.isNotBlank() }
                        ?.forEach { add(it) }
                    incomingIntent?.getStringExtra("targetUserId")?.trim()?.takeIf { it.isNotBlank() }?.let { add(it) }
                    incomingIntent?.getStringExtra("userId")?.trim()?.takeIf { it.isNotBlank() }?.let { add(it) }
                }.distinct()
                val audience = incomingIntent?.getStringExtra("targetAudience")?.trim()?.takeIf { it.isNotBlank() }
                    ?: if (parsedTargetUids.isNotEmpty()) "specific" else "all"
                LocalAdminCache.appendNotificationHistory(
                    AppNotification(
                        id = incomingIntent?.getStringExtra("id")?.trim()?.takeIf { it.isNotBlank() }
                            ?: incomingIntent?.getStringExtra("notifId")?.trim()?.takeIf { it.isNotBlank() }
                            ?: "fcm_tap_${System.currentTimeMillis()}_${(1000..9999).random()}",
                        title = extraTitle.ifBlank { "MovizNow Admin Alert" },
                        body = extraBody.ifBlank { "Notification opened" },
                        contentId = incomingIntent?.getStringExtra("contentId")?.trim()?.takeIf { it.isNotBlank() },
                        posterUrl = (incomingIntent?.getStringExtra("posterUrl")
                            ?: incomingIntent?.getStringExtra("imageUrl"))?.trim()?.takeIf { it.isNotBlank() },
                        type = incomingIntent?.getStringExtra("type")?.trim()?.ifBlank { "custom" } ?: "custom",
                        targetAudience = audience,
                        targetUserIds = parsedTargetUids,
                        buttonLabel = incomingIntent?.getStringExtra("buttonLabel")?.trim()?.takeIf { it.isNotBlank() },
                        buttonUrl = (incomingIntent?.getStringExtra("buttonUrl")
                            ?: incomingIntent?.getStringExtra("url"))?.trim()?.takeIf { it.isNotBlank() },
                        sendFcm = true,
                        sendEmail = false,
                        isFcmDisabled = false,
                        createdAt = incomingIntent?.getStringExtra("createdAt")?.trim()?.takeIf { it.isNotBlank() }
                            ?: ChunkCodec.getNowUtcIso(),
                        createdBy = "FCM"
                    )
                )
            }
        }
        val uri = incomingIntent?.data
        val emailNotifTypes = setOf(
            "new_email",
            "email_bounced",
            "email_failed",
            "email_complained",
            "email_suppressed",
            "email_delivery_delayed"
        )
        if (uri != null) {
            val isOrderUri =
                (uri.scheme.equals("moviznowadmin", ignoreCase = true) && uri.host.equals("orders", ignoreCase = true)) ||
                (uri.path?.startsWith("/admin/orders", ignoreCase = true) == true)
            val isEmailUri =
                (uri.scheme.equals("moviznowadmin", ignoreCase = true) && uri.host.equals("emails", ignoreCase = true)) ||
                (uri.path?.startsWith("/admin/emails", ignoreCase = true) == true)
            if (isOrderUri) {
                currentDest = AdminNavDestination.ORDERS
                val orderId = uri.getQueryParameter("orderId").orEmpty().trim()
                val userId = uri.getQueryParameter("userId")?.trim()
                val action = uri.getQueryParameter("action")?.trim()
                if (orderId.isNotBlank()) {
                    vm.handleOrderDeepLink(orderId = orderId, userId = userId, action = action)
                }
            } else if (isEmailUri) {
                currentDest = AdminNavDestination.EMAILS
            }
        } else {
            val extraOrderId = incomingIntent?.getStringExtra("orderId").orEmpty().trim()
            val extraType = incomingIntent?.getStringExtra("type").orEmpty().trim().lowercase()
            val extraUrl = incomingIntent?.getStringExtra("url").orEmpty().trim().lowercase()
            if (extraOrderId.isNotBlank() || extraType == "new_order") {
                currentDest = AdminNavDestination.ORDERS
                if (extraOrderId.isNotBlank()) {
                    val extraUserId = incomingIntent?.getStringExtra("userId")?.trim()
                    val extraAction = incomingIntent?.getStringExtra("action")?.trim()
                    vm.handleOrderDeepLink(orderId = extraOrderId, userId = extraUserId, action = extraAction)
                }
            } else if (extraType in emailNotifTypes || extraUrl.startsWith("/admin/emails")) {
                currentDest = AdminNavDestination.EMAILS
            }
        }
    }
    val updateManager = remember(context) { AdminUpdateManager(context) }
    var pendingUpdateInfo by remember { mutableStateOf<AdminUpdateInfo?>(null) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var productionBuildDateTime by remember { mutableStateOf(updateManager.getCachedProductionBuildDateTime()) }

    LaunchedEffect(state.appSettings.githubToken, state.appSettings.githubRepo) {
        val repo = state.appSettings.githubRepo.trim()
        if (repo.isBlank() || repo.equals("moviznow/MovizNow", ignoreCase = true)) {
            GitHubAuthSecurity.setRemoteToken(state.appSettings.githubToken)
        } else {
            GitHubAuthSecurity.setRemoteToken(null)
        }
    }

    LaunchedEffect(Unit) {
        try {
            val updateResult = updateManager.checkForAppUpdate()
            updateResult.onSuccess { info ->
                val cachedTime = updateManager.getCachedProductionBuildDateTime()
                if (cachedTime.isNotBlank()) {
                    productionBuildDateTime = cachedTime
                }
                if (info != null && info.isUpdateAvailable) {
                    pendingUpdateInfo = info
                }
            }
        } catch (_: Exception) {
            // Silent catch on background startup check
        }
    }

    fun checkForUpdatesManual() {
        if (isCheckingUpdate) return
        scope.launch {
            isCheckingUpdate = true
            val res = updateManager.checkForAppUpdate()
            isCheckingUpdate = false
            val cachedTime = updateManager.getCachedProductionBuildDateTime()
            if (cachedTime.isNotBlank()) {
                productionBuildDateTime = cachedTime
            }
            res.onSuccess { info ->
                if (info != null && info.isUpdateAvailable) {
                    pendingUpdateInfo = info
                } else {
                    vm.showToast("MovizNow Admin is up to date (v${BuildConfig.VERSION_NAME})")
                }
            }.onFailure { err ->
                vm.showToast(
                    AdminUpdateManager.sanitizeErrorMessage(
                        err,
                        "Unable to reach update server. Please try again."
                    )
                )
            }
        }
    }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearToast()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val admin = state.currentAdmin
        if (state.isCheckingAuth) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MovizColors.BgPrimary),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MovizColors.Emerald)
            }
        } else if (admin == null) {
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
        } else {
            val allowed = remember(
                admin.role,
                admin.isUserManager,
                admin.permissions,
                state.appSettings.adminTabsOrder,
                state.appSettings.hiddenAdminTabs
            ) {
                vm.allowedDestinations()
            }
            if (!allowed.contains(currentDest) && allowed.isNotEmpty()) {
                currentDest = allowed.first()
            }

            ModalNavigationDrawer(
                drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MovizColors.BgSurface,
                windowInsets = WindowInsets(0, 0, 0, 0)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 20.dp)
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
                    Spacer(modifier = Modifier.height(8.dp))

                    allowed.forEach { dest ->
                        val badgeCount = when (dest) {
                            AdminNavDestination.USERS -> state.pendingChangesCount
                            AdminNavDestination.CONTENT -> state.pendingContentChangesCount
                            AdminNavDestination.TAXONOMY -> state.pendingTaxonomyChangesCount
                            AdminNavDestination.ORDERS -> state.pendingOrdersCount
                            AdminNavDestination.REQUESTS_REPORTS -> state.pendingRequestsCount + state.pendingReportedLinksCount
                            AdminNavDestination.ERROR_LINKS -> state.catalogErrorLinks.size
                            else -> 0
                        }
                        NavigationDrawerItem(
                            label = { Text(dest.label, fontSize = 14.sp) },
                            icon = { Icon(iconForDest(dest), contentDescription = null) },
                            badge = if (badgeCount > 0) {
                                {
                                    Badge(
                                        containerColor = MovizColors.Emerald,
                                        contentColor = MovizColors.BgPrimary
                                    ) {
                                        Text("$badgeCount", fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else null,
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
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MovizColors.Border)
                    NavigationDrawerItem(
                        label = {
                            Column {
                                Text(
                                    text = if (isCheckingUpdate) "Checking Updates..." else "Check for Updates",
                                    color = MovizColors.TextPrimary,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                    color = MovizColors.TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        },
                        icon = {
                            if (isCheckingUpdate) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MovizColors.Emerald,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = MovizColors.Emerald)
                            }
                        },
                        badge = if (pendingUpdateInfo != null) {
                            {
                                Badge(
                                    containerColor = MovizColors.Emerald,
                                    contentColor = MovizColors.BgPrimary
                                ) {
                                    Text("NEW", fontWeight = FontWeight.Bold)
                                }
                            }
                        } else null,
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            if (pendingUpdateInfo == null) {
                                checkForUpdatesManual()
                            }
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                    )
                    if (biometricLockEnabled) {
                        NavigationDrawerItem(
                            label = { Text("Lock App Now", color = MovizColors.Amber) },
                            icon = { Icon(Icons.Default.Lock, contentDescription = null, tint = MovizColors.Amber) },
                            selected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                isAppLocked = true
                                lockErrorMessage = null
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                        )
                    }
                    NavigationDrawerItem(
                        label = { Text("Sign Out", color = MovizColors.Red) },
                        icon = { Icon(Icons.Default.Logout, contentDescription = null, tint = MovizColors.Red) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            vm.signOut()
                        },
                        modifier = Modifier.padding(10.dp)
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
                    windowInsets = TopAppBarDefaults.windowInsets,
                    actions = {
                        if (state.totalPendingCount > 0) {
                            IconButton(onClick = { showPendingReviewModal = true }) {
                                BadgedBox(badge = { Badge { Text("${state.totalPendingCount}") } }) {
                                    Icon(Icons.Default.CloudUpload, contentDescription = "Review & Sync Pending", tint = MovizColors.Amber)
                                }
                            }
                        }
                        if (allowed.contains(AdminNavDestination.SETTINGS_SYNC)) {
                            IconButton(
                                onClick = {
                                    vm.setManagedByFilter(null)
                                    currentDest = AdminNavDestination.SETTINGS_SYNC
                                }
                            ) {
                                Icon(
                                    Icons.Default.Settings,
                                    contentDescription = "Settings & Sync",
                                    tint = if (currentDest == AdminNavDestination.SETTINGS_SYNC) MovizColors.Emerald else MovizColors.TextSecondary
                                )
                            }
                        }
                        IconButton(
                            enabled = !state.isRefreshing,
                            onClick = {
                                when (currentDest) {
                                    AdminNavDestination.USERS,
                                    AdminNavDestination.USER_MANAGERS,
                                    AdminNavDestination.SELECTED_CONTENT,
                                    AdminNavDestination.ORDERS,
                                    AdminNavDestination.REQUESTS_REPORTS,
                                    AdminNavDestination.REVIEWS -> vm.refreshUsersDelta()
                                    AdminNavDestination.CONTENT,
                                    AdminNavDestination.TAXONOMY,
                                    AdminNavDestination.ERROR_LINKS -> vm.refreshCatalogViaR2()
                                    AdminNavDestination.ANALYTICS_INCOME -> vm.refreshAnalyticsData()
                                    AdminNavDestination.NOTIFICATIONS -> vm.refreshNotificationsOnly()
                                    AdminNavDestination.EMAILS -> {
                                        vm.refreshReceivedEmails()
                                        if (state.sentEmails.isNotEmpty()) {
                                            vm.refreshSentEmails(silent = true)
                                        }
                                    }
                                    AdminNavDestination.SETTINGS_SYNC -> vm.refreshSettingsAndSyncMetaOnly()
                                    AdminNavDestination.DASHBOARD -> vm.loadAllAdminData(isManualRefresh = true)
                                }
                            }
                        ) {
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
                val primaryNavCandidates = remember {
                    listOf(
                        AdminNavDestination.DASHBOARD,
                        AdminNavDestination.USERS,
                        AdminNavDestination.ORDERS,
                        AdminNavDestination.CONTENT
                    )
                }
                val bottomItems = remember(allowed) {
                    allowed.filter { primaryNavCandidates.contains(it) }.ifEmpty { allowed.take(4) }
                }
                if (bottomItems.size > 1) {
                    Column {
                        HorizontalDivider(color = MovizColors.Border)
                        NavigationBar(
                            containerColor = MovizColors.BgSurface,
                            windowInsets = NavigationBarDefaults.windowInsets
                        ) {
                        bottomItems.forEach { dest ->
                            NavigationBarItem(
                                selected = currentDest == dest,
                                onClick = { currentDest = dest },
                                icon = {
                                    val count = when (dest) {
                                        AdminNavDestination.ORDERS -> state.pendingOrdersCount
                                        AdminNavDestination.USERS -> state.pendingChangesCount
                                        AdminNavDestination.CONTENT -> state.pendingContentChangesCount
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
            },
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
                    Crossfade(
                        targetState = currentDest,
                        animationSpec = tween(durationMillis = 140),
                        label = "admin_dest_crossfade"
                    ) { activeDest ->
                    SelectionContainer {
                    when (activeDest) {
                        AdminNavDestination.DASHBOARD -> DashboardScreen(
                            state = state,
                            onNavigate = { currentDest = it },
                            onSyncUsers = vm::syncPendingUserChanges,
                            onRunExpiryCheck = { vm.runExpiryCheck() }
                        )
                        AdminNavDestination.USERS -> UsersScreen(
                            state = state,
                            onQueueUserUpdate = vm::queueUserUpdate,
                            onQueueBulkUserUpdates = vm::queueBulkUserUpdates,
                            onSyncPending = vm::syncPendingUserChanges,
                            onToggleWhitelist = vm::toggleUserWhitelist,
                            onDeleteUser = { uid -> vm.deleteUser(uid) },
                            onDeleteUsersBulk = { uids -> vm.deleteUsers(uids) },
                            onCreateManualUser = { e, n, p, c, r, s, ex, cs -> vm.createManualUser(e, n, p, c, r, s, ex, cs) },
                            onClaimPendingUser = { uid, e, n, p, c, r, s, ex, cs -> vm.claimPendingUser(uid, e, n, p, c, r, s, ex, cs) },
                            onAdminResetPassword = vm::adminResetUserPassword,
                            onSendStatusEmail = { u -> vm.notifyUserMembershipEmail(u) },
                            onSetManagedByFilter = vm::setManagedByFilter,
                            onClearManagedByFilter = { vm.setManagedByFilter(null) },
                            onLoadUserReviews = vm::loadReviewsForUser,
                            onUpdateNotificationPref = vm::updateUserNotificationPreference,
                            onSaveNotificationPreferences = vm::saveUserNotificationPreferences,
                            onSaveRawField = vm::saveUserRawField,
                            onDeleteRawField = vm::deleteUserRawField,
                            onSaveRawBatch = vm::saveUserRawBatch,
                            onSaveDataFieldsJson = vm::saveUserDataFieldsJson,
                            onCheckFcmRegistry = vm::checkFcmRegistryForUser,
                            onMergeTwoUsers = vm::mergeTwoUsers,
                            onLoadWhitelist = { vm.loadWhitelistedPhones(forceNetwork = true) },
                            onAddWhitelistEntry = vm::addWhitelistPhoneEntry,
                            onRemoveWhitelistEntry = vm::removeWhitelistPhoneEntry,
                            onLoadChunkMeta = vm::loadChunkMetaDoc,
                            onCleanChunkMeta = vm::cleanChunkMetaDoc,
                            onMergeChunkMetaDotFields = vm::mergeLegacyChunkMetaDotFields,
                            onSaveChunkMetaRawJson = vm::saveChunkMetaRawJson,
                            onDeleteChunkMetaKey = vm::deleteChunkMetaKey,
                            onSelectContactsAccount = vm::selectContactsAccount,
                            onRefreshContactsPermission = vm::refreshLocalContactsState,
                            onCompareContacts = { vm.compareGoogleContacts() },
                            onToggleContactSelection = vm::toggleContactComparisonSelection,
                            onSyncSelectedContacts = vm::syncSelectedGoogleContacts,
                            onSyncSingleUserContact = vm::syncSingleUserToGoogleContacts,
                            onToggleContactsBridge = vm::toggleContactsBridge,
                            onSaveAllContactsFromJson = { vm.saveAllContactsFromJsonToSelectedAccount() },
                            onPushContactsJsonToR2 = { vm.pushContactsJsonToR2() },
                            onPullContactsJsonFromR2 = vm::pullContactsJsonFromR2,
                            onImportContactsJson = { raw -> vm.importContactsJsonAndSave(raw, saveToTarget = true) },
                            onBuildContactsExportJson = vm::getOrBuildContactsJsonForExport,
                            onSyncWaFlowBridgeNow = vm::syncWaFlowBridgeNow,
                            onUpdateMovieRequestStatus = { req, newStatus -> vm.updateMovieRequestStatus(req, newStatus) },
                            onDeleteMovieRequest = vm::deleteMovieRequest,
                            onRunExpiryCheck = { vm.runExpiryCheck(true) },
                            onShowToast = vm::showToast,
                            onDiscardPending = vm::discardPendingUserChanges,
                            onOpenPendingReview = { showPendingReviewModal = true },
                            onRefreshUsersDelta = { forceFull -> vm.refreshUsersDelta(forceFull) },
                            onSendUserEmailRich = { user, cb -> vm.notifyUserMembershipEmail(user, cb) },
                            onSendUserMembershipUpdate = { user, prevExp, cb -> vm.sendUserMembershipUpdateAlert(user, prevExp, cb) },
                            onSendUserCustomEmail = { user, title, body, cb -> vm.sendDirectUserCustomEmail(user, title, body, cb) },
                            onSendUserPush = { user, title, body, btnLabel, btnUrl, alsoEmail, cb ->
                                vm.sendDirectUserPush(user, title, body, btnLabel, btnUrl, alsoEmail, cb)
                            },
                            onRunUserExpiryCheck = { user, cb -> vm.runExpiryCheck(force = true, targetUserId = user.uid, onComplete = cb) },
                            onCreateManualUserRich = { e, n, p, c, r, s, ex, cs, cb ->
                                vm.createManualUser(e, n, p, c, r, s, ex, cs, cb)
                            },
                            onClaimPendingUserRich = { uid, e, n, p, c, r, s, ex, cs, cb ->
                                vm.claimPendingUser(uid, e, n, p, c, r, s, ex, cs, cb)
                            },
                            onDeleteUsersRich = { uids, cb -> vm.deleteUsers(uids, cb) }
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
                        AdminNavDestination.ORDERS -> OrdersScreen(
                            state = state,
                            onApproveOrder = { o, p, e -> vm.approveOrder(o, p, e) },
                            onDeclineOrder = { o -> vm.declineOrder(o) },
                            onEditOrder = { o, a, t, sb, m, s -> vm.editOrder(o, a, t, sb, m, s) },
                            onDeleteOrder = { o -> vm.deleteOrder(o) },
                            onClearReviewOrder = vm::clearReviewOrderId,
                            onApproveOrderRich = { o, p, e, cb -> vm.approveOrder(o, p, e, cb) },
                            onDeclineOrderRich = { o, cb -> vm.declineOrder(o, cb) },
                            onEditOrderRich = { o, a, t, sb, m, s, cb ->
                                vm.editOrder(o, a, t, sb, m, s, cb)
                            },
                            onDeleteOrderRich = { o, cb -> vm.deleteOrder(o, cb) }
                        )
                        AdminNavDestination.CONTENT -> ContentScreen(
                            state = state,
                            onSaveContent = vm::saveContent,
                            onDeleteContent = vm::deleteContent,
                            onBulkUpdateStatus = vm::bulkUpdateContentStatus,
                            onBulkDeleteContent = vm::bulkDeleteContent,
                            onSaveAdjustedOrders = vm::saveAdjustedContentOrders,
                            onMergeContents = vm::mergeContents,
                            onMergeSpecificDuplicate = vm::mergeSpecificDuplicate,
                            onUpdateQuickQuality = vm::updateQuickQuality,
                            onAddContentToCollection = vm::addContentToCollection,
                            onSearchTmdb = vm::searchTmdb,
                            onClearTmdb = vm::clearTmdbResults,
                            onMasterFetchTmdb = vm::masterFetchTmdbDetails,
                            onMasterFetchByImdb = vm::masterFetchByImdb,
                            onFetchImdb = vm::fetchImdbDetails,
                            onSearchYoutube = { q, cb -> vm.findYoutubeTrailer(q, cb) },
                            onShortenUrl = vm::shortenLinkTinyUrl,
                            onDetectLinkMeta = vm::detectLinkMetadataOnBlur,
                            onExtractLinks = vm::extractLinksFromSourceUrl,
                            onClearExtracted = vm::clearExtractedLinks,
                            onInspectLinks = vm::inspectLinksInLinkChecker,
                            onRunWaterfall = vm::runWaterfallBatchImport,
                            onStopLinkChecker = vm::stopLinkChecker,
                            onLoadCatalogPosts = vm::loadCatalogPosts,
                            onCancelCatalogLoad = vm::cancelCatalogLoad,
                            onFetchMDriveSubEpisodes = vm::fetchMDriveSubEpisodes,
                            onOpenBatchReview = vm::openBatchReviewModal,
                            onDismissBatchReview = vm::dismissBatchReviewModal,
                            onUpdateBatchReviewItem = vm::updateBatchReviewItem,
                            onRemoveBatchReviewItem = vm::removeBatchReviewItem,
                            onAddExtraBatchReviewQuery = vm::addExtraBatchReviewQuery,
                            onCommitBatchReview = vm::commitBatchReviewItemsToLibrary,
                            onSaveDomainSettings = vm::saveDomainSettings,
                            onUpdateBatchMediaPrefs = vm::updateBatchMediaPrefs,
                            onStartBatchFetch = vm::batchFetchMissingMedia,
                            onScanUpgrades = vm::scanQualityUpgrades,
                            onRescanSingleUpgrade = vm::rescanSingleUpgradeCandidate,
                            onToggleUpgradeSelection = vm::toggleUpgradeCandidateSelection,
                            onApplyUpgrades = vm::applySelectedUpgrades,
                            onAddUpgradeAsNew = vm::addCandidateAsNewContent,
                            onAddAllUpgradesAsNew = vm::addAllSelectedCandidatesAsNew,
                            onPrepareShare = vm::prepareContentShare,
                            onPrepareShareMultiSeason = vm::prepareContentShareMultiSeason,
                            onSendContentPushAlert = { c -> vm.sendContentPushAlert(c) },
                            onSendContentEmailAlertCustom = { c, d, a -> vm.sendContentEmailAlertCustom(c, d, a) },
                            onSendContentPushRich = { c, title, body, audience, alsoEmail, cb ->
                                vm.sendContentPushAlert(c, title, body, audience, alsoEmail, cb)
                            },
                            onSendContentEmailRich = { c, desc, allSubs, customMsg, cb ->
                                vm.sendContentEmailAlertCustom(c, desc, allSubs, customMsg, cb)
                            },
                            onResolveTelegramLink = vm::resolveTelegramLink,
                            onClearTelegramResult = vm::clearTelegramResult,
                            onTriggerGitHubExport = vm::triggerGitHubExport,
                            onSaveGenre = vm::saveGenre,
                            onDeleteGenre = vm::deleteGenre,
                            onSaveLanguage = vm::saveLanguage,
                            onDeleteLanguage = vm::deleteLanguage,
                            onSaveQuality = vm::saveQuality,
                            onDeleteQuality = vm::deleteQuality,
                            onSaveCollection = vm::saveCollection,
                            onMoveCollection = vm::moveCollection,
                            onDeleteCollection = vm::deleteCollection,
                            onRefreshCatalogDelta = { forceFull -> vm.refreshCatalogDelta(forceFull) },
                            onSyncPendingContent = vm::syncPendingContentChanges,
                            onOpenContentSyncTargets = { showContentSyncTargetsModal = true },
                            onDiscardPendingContent = vm::discardPendingContentChanges,
                            onOpenPendingReview = { showPendingReviewModal = true },
                            onFetchYoutubeTitle = vm::fetchYoutubeTitleForUrl,
                            onRetryUrls = vm::retryLinkCheckerUrls,
                            onSaveContentWithCollections = { item, notify, trend, newly, cb -> vm.saveContentWithCollections(item, notify, trend, newly, cb) },
                            onSearchTmdbRanked = { q, t, y, st -> vm.searchTmdb(q, t, y, st) },
                            onMasterFetchByImdbTyped = { id, ft, cb -> vm.masterFetchByImdb(id, ft, cb) },
                            onPrepareShareRich = { c, s, w, enrich, cb -> vm.prepareContentShareMultiSeason(c, s, w, enrich, cb) },
                            onClearLinkCheckerResults = vm::clearLinkCheckerResults,
                            onBatchFetchLinks = vm::batchFetchLinks,
                            onMoveGenre = vm::moveGenre,
                            onSetGenreOrder = vm::setGenreOrder,
                            onMoveLanguage = vm::moveLanguage,
                            onSetLanguageOrder = vm::setLanguageOrder,
                            onMoveQuality = vm::moveQuality,
                            onSetQualityOrder = vm::setQualityOrder,
                            onSetCollectionOrder = vm::setCollectionOrder
                        )
                        AdminNavDestination.TAXONOMY -> TaxonomyScreen(
                            state = state,
                            onRefreshCatalogDelta = { forceFull -> vm.refreshCatalogDelta(forceFull) },
                            onSyncPendingContent = vm::syncPendingContentChanges,
                            onOpenContentSyncTargets = { showContentSyncTargetsModal = true },
                            onDiscardPendingContent = vm::discardPendingContentChanges,
                            onOpenPendingReview = { showPendingReviewModal = true },
                            onSaveGenre = vm::saveGenre,
                            onMoveGenre = vm::moveGenre,
                            onDeleteGenre = vm::deleteGenre,
                            onSaveLanguage = vm::saveLanguage,
                            onMoveLanguage = vm::moveLanguage,
                            onDeleteLanguage = vm::deleteLanguage,
                            onSaveQuality = vm::saveQuality,
                            onMoveQuality = vm::moveQuality,
                            onDeleteQuality = vm::deleteQuality,
                            onSaveCollection = vm::saveCollection,
                            onMoveCollection = vm::moveCollection,
                            onDeleteCollection = vm::deleteCollection,
                            onSetGenreOrder = vm::setGenreOrder,
                            onSetLanguageOrder = vm::setLanguageOrder,
                            onSetQualityOrder = vm::setQualityOrder,
                            onSetCollectionOrder = vm::setCollectionOrder
                        )
                        AdminNavDestination.ERROR_LINKS -> ErrorLinksScreen(
                            state = state,
                            onStartScan = vm::startCatalogLinkScan,
                            onPauseScan = vm::pauseCatalogLinkScan,
                            onResumeScan = vm::resumeCatalogLinkScan,
                            onStopScan = vm::stopCatalogLinkScan,
                            onRecheckFiltered = vm::recheckFilteredErrorLinks,
                            onFixLink = vm::fixCatalogErrorLink,
                            onDeleteLink = vm::deleteCatalogErrorLink,
                            onAddManualLink = vm::addManualLinkToContent,
                            onInspectLinks = vm::inspectLinksInLinkChecker,
                            onRunWaterfall = vm::runWaterfallBatchImport,
                            onStopLinkChecker = vm::stopLinkChecker,
                            onLoadCatalogPosts = vm::loadCatalogPosts,
                            onCancelCatalogLoad = vm::cancelCatalogLoad,
                            onFetchMDriveSubEpisodes = vm::fetchMDriveSubEpisodes,
                            onOpenBatchReview = {
                                vm.openBatchReviewModal()
                                currentDest = AdminNavDestination.CONTENT
                            },
                            onSaveDomainSettings = vm::saveDomainSettings,
                            onRetryUrls = vm::retryLinkCheckerUrls
                        )
                        AdminNavDestination.REQUESTS_REPORTS -> RequestsAndReportsScreen(
                            state = state,
                            onUpdateRequestStatus = vm::updateMovieRequestStatus,
                            onSaveRequestComment = vm::saveMovieRequestComment,
                            onDeleteMovieRequest = vm::deleteMovieRequest,
                            onResolveReport = vm::resolveReportedLink,
                            onFixReportedLink = vm::fixReportedLinkInCatalog,
                            onNotifyReportUser = vm::notifyReportedLinkUser,
                            onDeleteReport = vm::deleteReportedLink,
                            onCheckLinkHealth = vm::checkLinkHealth,
                            onDetectLinkMeta = vm::detectLinkMetadataOnBlur,
                            onInspectLinks = vm::inspectLinksInLinkChecker,
                            onRunWaterfall = vm::runWaterfallBatchImport,
                            onStopLinkChecker = vm::stopLinkChecker,
                            onLoadCatalogPosts = vm::loadCatalogPosts,
                            onCancelCatalogLoad = vm::cancelCatalogLoad,
                            onFetchMDriveSubEpisodes = vm::fetchMDriveSubEpisodes,
                            onOpenBatchReview = {
                                vm.openBatchReviewModal()
                                currentDest = AdminNavDestination.CONTENT
                            },
                            onSaveDomainSettings = vm::saveDomainSettings,
                            onOpenErrorLinksScanner = { currentDest = AdminNavDestination.ERROR_LINKS },
                            onRetryUrls = vm::retryLinkCheckerUrls
                        )
                        AdminNavDestination.REVIEWS -> ReviewsScreen(
                            state = state,
                            onRefreshReviews = { vm.refreshAllUserReviews() },
                            onSaveReview = vm::saveUserReview,
                            onDeleteReview = vm::deleteUserReview
                        )
                        AdminNavDestination.NOTIFICATIONS -> NotificationsScreen(
                            state = state,
                            onSendNotification = { t, b, a, u, p, cid, ct, bl, bu, fcm, em ->
                                vm.sendNotification(t, b, a, u, p, cid, ct, bl, bu, fcm, em)
                            },
                            onRunExpiryCheck = { force -> vm.runExpiryCheck(force) },
                            onSaveTemplate = vm::saveTemplate,
                            onUpdateTemplate = vm::saveOrUpdateTemplate,
                            onDeleteTemplate = vm::deleteTemplate,
                            onSendNotificationRich = { t, b, a, u, p, cid, ct, bl, bu, fcm, em, cb ->
                                vm.sendNotification(t, b, a, u, p, cid, ct, bl, bu, fcm, em, cb)
                            },
                            onDeleteNotificationHistory = vm::deleteNotificationHistoryItem,
                            onClearExpirySummary = vm::clearExpiryCheckSummary,
                            onRefreshUsers = { vm.refreshUsersDelta(forceFull = false, silent = false) }
                        )
                        AdminNavDestination.EMAILS -> EmailsScreen(
                            state = state,
                            onRefreshEmails = { vm.refreshReceivedEmails() },
                            onLoadMoreEmails = { vm.loadMoreReceivedEmails() },
                            onOpenEmail = { vm.openReceivedEmail(it) },
                            onCloseEmail = { vm.closeReceivedEmail() },
                            onToggleRead = { id, read -> vm.toggleReceivedEmailRead(id, read) },
                            onOpenAttachment = { eid, aid, cb -> vm.openReceivedEmailAttachment(eid, aid, cb) },
                            onSendReply = { eid, to, cc, sub, body, cb ->
                                vm.replyToReceivedEmail(eid, to, sub, body, cc, cb)
                            },
                            onRefreshSent = { vm.refreshSentEmails() },
                            onLoadMoreSent = { vm.loadMoreSentEmails() },
                            onOpenSent = { vm.openSentEmail(it) },
                            onCloseSent = { vm.closeSentEmail() },
                            onSendNewEmail = { to, cc, bcc, replyTo, fromEmail, senderName, subject, body, mode, inReplyTo, cb ->
                                vm.sendNewEmail(
                                    to = to,
                                    cc = cc,
                                    bcc = bcc,
                                    replyTo = replyTo,
                                    fromEmail = fromEmail,
                                    senderName = senderName,
                                    subject = subject,
                                    body = body,
                                    mode = mode,
                                    inReplyTo = inReplyTo,
                                    onDone = cb
                                )
                            }
                        )
                        AdminNavDestination.ANALYTICS_INCOME -> AnalyticsAndIncomeScreen(
                            state = state,
                            onAddIncome = vm::addIncomeRecord,
                            onDeleteIncome = vm::deleteIncomeRecord,
                            onRefreshAnalytics = { vm.refreshAnalyticsData(silent = true) }
                        )
                        AdminNavDestination.SETTINGS_SYNC -> SyncAndSettingsScreen(
                            state = state,
                            onSaveSettings = vm::saveAppSettings,
                            onTestSmtpEmail = vm::testSmtpEmail,
                            onCheckSyncStatus = vm::checkDatabaseSyncStatus,
                            onCompareDatabases = vm::compareDatabases,
                            onPushSync = vm::pushDatabaseSync,
                            onPullSync = vm::pullDatabaseSync,
                            onClearSyncLogs = vm::clearSyncLogs,
                            onRegisterDeviceFcm = vm::registerDeviceFcmToken,
                            isCheckingUpdate = isCheckingUpdate,
                            productionBuildDateTime = productionBuildDateTime,
                            onCheckAppUpdate = ::checkForUpdatesManual,
                            biometricLockEnabled = biometricLockEnabled,
                            biometricLockTimeoutSec = biometricLockTimeoutSec,
                            onToggleBiometricLock = ::handleToggleBiometricLock,
                            onChangeBiometricTimeout = { sec ->
                                LocalAdminCache.biometricLockTimeoutSec = sec
                                biometricLockTimeoutSec = sec
                            },
                            onLockAppNow = {
                                if (biometricLockEnabled) {
                                    isAppLocked = true
                                    lockErrorMessage = null
                                }
                            }
                        )
                    }
                    }
                    }
                }
            }
        }
            }

            if (!isAppLocked && showPendingReviewModal) {
                PendingChangesReviewDialog(
                    items = state.pendingChangeItems,
                    isSyncingUsers = state.isSyncingUsers,
                    isSyncingContent = state.isSyncingContent,
                    isSyncingLocalGitHub = state.isSyncingLocalGitHub,
                    isSyncingLocalR2 = state.isSyncingLocalR2,
                    onDismiss = { showPendingReviewModal = false },
                    onDiscardSingle = vm::discardSinglePendingChange,
                    onDiscardAllContent = vm::discardPendingContentChanges,
                    onDiscardAllUsers = vm::discardPendingUserChanges,
                    onSyncContent = vm::syncPendingContentChanges,
                    onSyncUsers = vm::syncPendingUserChanges,
                    onSyncAll = vm::syncAllPendingChanges,
                    onOpenContentSyncTargets = { showContentSyncTargetsModal = true }
                )
            }

            if (!isAppLocked && showContentSyncTargetsModal) {
                val seriesCount = remember(state.contentList) { state.contentList.count { CatalogSyncPayloadBuilder.isSeriesItem(it) } }
                val movieCount = state.contentList.size - seriesCount
                val canSyncSettings = remember(state.currentAdmin) {
                    val admin = state.currentAdmin
                    val role = admin?.role?.trim()?.lowercase().orEmpty()
                    role == "admin" || role == "owner" || (admin != null && MovizNowFirebase.isOwnerEmail(admin.email))
                }
                ContentSyncTargetsDialog(
                    contentCount = state.contentList.size,
                    movieCount = movieCount,
                    seriesCount = seriesCount,
                    genresCount = state.genres.size,
                    languagesCount = state.languages.size,
                    qualitiesCount = state.qualities.size,
                    collectionsCount = state.collections.size,
                    pendingContentCount = state.pendingContentChangesCount + state.pendingTaxonomyChangesCount,
                    defaultGitHubRepo = state.appSettings.githubRepo,
                    defaultGitHubPat = state.appSettings.githubToken,
                    canSyncAppSettings = canSyncSettings,
                    includeAppSettings = state.includeFirestoreSettingsSync,
                    targetSyncStates = state.targetSyncStates,
                    localPlayStoreState = state.localPlayStoreState,
                    onToggleIncludeAppSettings = vm::toggleIncludeFirestoreSettingsSync,
                    onUpdatePlayStoreField = { playVersion, playBuildRaw, playWhatsNew, markEdited, resetWhatsNew, seedTarget ->
                        vm.updateLocalPlayStoreField(playVersion, playBuildRaw, playWhatsNew, markEdited, resetWhatsNew, seedTarget)
                    },
                    onSyncPlayStore = { target, isPush, repoOverride, patOverride ->
                        vm.syncSinglePlayStoreAction(target, isPush, repoOverride, patOverride)
                    },
                    onInspectTarget = { target, repoOverride, patOverride ->
                        vm.inspectTargetCatalog(target, repoOverride, patOverride)
                    },
                    onRunTargetAction = { target, mode, repoOverride, patOverride ->
                        vm.runTargetCatalogAction(target, mode, repoOverride, patOverride)
                    },
                    onClearTargetBanners = vm::clearTargetSyncBanners,
                    onDismiss = { showContentSyncTargetsModal = false }
                )
            }

            if (!isAppLocked) {
                pendingUpdateInfo?.let { updateInfo ->
                    AppUpdateDialog(
                        updateInfo = updateInfo,
                        onDownloadClick = { apkUrl ->
                            updateManager.openDownloadPage(apkUrl)
                            if (!updateInfo.mandatory) {
                                pendingUpdateInfo = null
                            }
                        },
                        onDismiss = { pendingUpdateInfo = null }
                    )
                }
            }
        }

        if (isAppLocked) {
            BiometricLockOverlay(
                appTitle = state.appSettings.headerText.ifBlank { "MovizNow" },
                isPromptActive = isBiometricPromptActive,
                errorMessage = lockErrorMessage,
                onUnlockClick = { triggerBiometricUnlock() }
            )
        }
    }
}

@Composable
private fun BiometricLockOverlay(
    appTitle: String,
    isPromptActive: Boolean,
    errorMessage: String?,
    onUnlockClick: () -> Unit
) {
    val noRipple = remember { MutableInteractionSource() }
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(999f)
            .clickable(interactionSource = noRipple, indication = null) { },
        color = MovizColors.BgPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = MovizColors.Emerald.copy(alpha = 0.14f),
                border = BorderStroke(1.5.dp, MovizColors.Emerald.copy(alpha = 0.45f)),
                modifier = Modifier.size(84.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = "Biometric Lock",
                        tint = MovizColors.Emerald,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "$appTitle Admin Locked",
                color = MovizColors.TextPrimary,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Authenticate with your fingerprint, face, or device PIN to access the admin dashboard.",
                color = MovizColors.TextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MovizColors.Red.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = errorMessage,
                        color = MovizColors.Red,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(28.dp))
            Button(
                onClick = onUnlockClick,
                enabled = !isPromptActive,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MovizColors.Emerald,
                    contentColor = MovizColors.BgPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isPromptActive) "Verifying..." else "Unlock with Biometrics",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

private fun iconForDest(dest: AdminNavDestination): ImageVector = when (dest) {
    AdminNavDestination.DASHBOARD -> Icons.Default.Dashboard
    AdminNavDestination.USERS -> Icons.Default.People
    AdminNavDestination.USER_MANAGERS -> Icons.Default.SupervisorAccount
    AdminNavDestination.SELECTED_CONTENT -> Icons.Default.PlaylistAddCheck
    AdminNavDestination.ORDERS -> Icons.Default.ReceiptLong
    AdminNavDestination.CONTENT -> Icons.Default.Movie
    AdminNavDestination.TAXONOMY -> Icons.Default.Category
    AdminNavDestination.ERROR_LINKS -> Icons.Default.LinkOff
    AdminNavDestination.REQUESTS_REPORTS -> Icons.Default.ReportProblem
    AdminNavDestination.REVIEWS -> Icons.Default.Star
    AdminNavDestination.NOTIFICATIONS -> Icons.Default.Notifications
    AdminNavDestination.EMAILS -> Icons.Default.Email
    AdminNavDestination.ANALYTICS_INCOME -> Icons.Default.Analytics
    AdminNavDestination.SETTINGS_SYNC -> Icons.Default.Settings
}
