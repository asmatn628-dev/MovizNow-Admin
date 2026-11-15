package com.moviznow.admin.ui.viewmodel

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.firebase.MovizNowFirebase
import com.moviznow.admin.data.model.AppCollection
import com.moviznow.admin.data.model.AppNotification
import com.moviznow.admin.data.model.AppSettings
import com.moviznow.admin.data.model.BankEmailPreview
import com.moviznow.admin.data.model.BatchMediaPreferences
import com.moviznow.admin.data.model.BatchReviewItem
import com.moviznow.admin.data.model.CatalogErrorLink
import com.moviznow.admin.data.model.CatalogPostItem
import com.moviznow.admin.data.model.ChunkMetaEntry
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.DomainSettings
import com.moviznow.admin.data.model.ExtractedLinkCandidate
import com.moviznow.admin.data.model.FcmRegistryInfo
import com.moviznow.admin.data.model.Genre
import com.moviznow.admin.data.model.GmailStatusResult
import com.moviznow.admin.data.model.GoogleContactComparisonItem
import com.moviznow.admin.data.model.GoogleContactPerson
import com.moviznow.admin.data.model.IncomeRecord
import com.moviznow.admin.data.model.Language
import com.moviznow.admin.data.model.LinkCheckResult
import com.moviznow.admin.data.model.LinkDef
import com.moviznow.admin.data.model.MovieRequestRecord
import com.moviznow.admin.data.model.NotificationPreferences
import com.moviznow.admin.data.model.NotificationTemplate
import com.moviznow.admin.data.model.OrderRecord
import com.moviznow.admin.data.model.Quality
import com.moviznow.admin.data.model.ReportedLinkRecord
import com.moviznow.admin.data.model.Season
import com.moviznow.admin.data.model.SyncDiffSummary
import com.moviznow.admin.data.model.SyncStatusResult
import com.moviznow.admin.data.model.TelegramDownloadResult
import com.moviznow.admin.data.model.TmdbSearchResult
import com.moviznow.admin.data.model.UpgradeCandidate
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.data.model.UserReview
import com.moviznow.admin.data.model.WaterfallSearchResult
import com.moviznow.admin.data.model.WhatsAppLookupResult
import com.moviznow.admin.data.remote.ApiClient
import com.moviznow.admin.data.repository.AdminRepository
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Locale
import java.util.UUID

data class AnalyticsClickStat(
    val id: String,
    val title: String,
    val clicks: Int
)

enum class WhatsAppAuthStep {
    PHONE_INPUT,
    PASSWORD_LOGIN,
    SET_INITIAL_PASSWORD,
    OTP_VERIFY_AND_SET
}

data class AdminUiState(
    val isCheckingAuth: Boolean = true,
    val currentAdmin: UserProfile? = null,
    val authError: String? = null,
    val authInfoMessage: String? = null,
    val isLoggingIn: Boolean = false,
    val whatsappStep: WhatsAppAuthStep = WhatsAppAuthStep.PHONE_INPUT,
    val whatsappLookup: WhatsAppLookupResult? = null,

    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val toastMessage: String? = null,

    val users: List<UserProfile> = emptyList(),
    val pendingUserUpdates: Map<String, Map<String, Any?>> = emptyMap(),
    val isSyncingUsers: Boolean = false,
    val managedByFilterUid: String? = null,
    val whitelistEntries: List<String> = emptyList(),
    val fcmRegistryInfo: FcmRegistryInfo? = null,
    val chunkMetaEntries: List<ChunkMetaEntry> = emptyList(),
    val isLoadingChunkMeta: Boolean = false,

    // Google Contacts
    val googleContactsAccessToken: String? = null,
    val googleContactsEmail: String? = null,
    val googleContactsAuthorized: Boolean = false,
    val googleContactComparisons: List<GoogleContactComparisonItem> = emptyList(),
    val isComparingContacts: Boolean = false,
    val isSyncingContacts: Boolean = false,

    val contentList: List<ContentItem> = emptyList(),
    val genres: List<Genre> = emptyList(),
    val languages: List<Language> = emptyList(),
    val qualities: List<Quality> = emptyList(),
    val collections: List<AppCollection> = emptyList(),
    val domainSettings: DomainSettings = DomainSettings(),
    val batchMediaPrefs: BatchMediaPreferences = BatchMediaPreferences(),

    val orders: List<OrderRecord> = emptyList(),
    val gmailStatus: GmailStatusResult? = null,
    val isCheckingGmail: Boolean = false,
    val bankEmailsPreview: List<BankEmailPreview> = emptyList(),
    val isTestingBankSearch: Boolean = false,

    val movieRequests: List<MovieRequestRecord> = emptyList(),
    val reportedLinks: List<ReportedLinkRecord> = emptyList(),
    val incomeRecords: List<IncomeRecord> = emptyList(),
    val notificationHistory: List<AppNotification> = emptyList(),
    val notificationTemplates: List<NotificationTemplate> = emptyList(),
    val appSettings: AppSettings = AppSettings(),
    val rawSettingsData: Map<String, Any?> = emptyMap(),

    val tmdbResults: List<TmdbSearchResult> = emptyList(),
    val isSearchingTmdb: Boolean = false,
    val extractedLinks: List<ExtractedLinkCandidate> = emptyList(),
    val isExtractingLinks: Boolean = false,

    // LinkCheckerModal, Catalog Explorer & Batch Review
    val linkCheckerResults: List<LinkCheckResult> = emptyList(),
    val isRunningLinkChecker: Boolean = false,
    val linkCheckerLogs: List<String> = emptyList(),
    val catalogPosts: List<CatalogPostItem> = emptyList(),
    val isLoadingCatalog: Boolean = false,
    val batchReviewItems: List<BatchReviewItem> = emptyList(),
    val showBatchReviewModal: Boolean = false,

    // Batch Fetch & Quality Upgrades
    val isBatchFetching: Boolean = false,
    val batchFetchProgress: Pair<Int, Int>? = null,
    val isScanningUpgrades: Boolean = false,
    val upgradeCandidates: List<UpgradeCandidate> = emptyList(),

    // Error Links Scanner
    val isScanningCatalogLinks: Boolean = false,
    val isPausedLinkScan: Boolean = false,
    val linkScanProgress: Int = 0,
    val linkScanTotal: Int = 0,
    val catalogErrorLinks: List<CatalogErrorLink> = emptyList(),

    // Database Sync
    val syncStatus: SyncStatusResult? = null,
    val syncDiffs: List<SyncDiffSummary> = emptyList(),
    val syncLogs: List<String> = emptyList(),
    val isRunningSync: Boolean = false,
    val linkCheckOutput: String? = null,

    // User profile details, reviews, chunk meta raw JSON, Telegram & MDrive helpers
    val selectedUserReviews: List<UserReview> = emptyList(),
    val isLoadingUserReviews: Boolean = false,
    val batchFetchStatusMap: Map<String, String> = emptyMap(),
    val chunkMetaRawJson: String = "{}",
    val telegramResult: TelegramDownloadResult? = null,
    val isResolvingTelegram: Boolean = false,
    val contactsSyncProgress: Pair<Int, Int>? = null,
    val mdriveSubEpisodesCache: Map<String, List<ExtractedLinkCandidate>> = emptyMap(),
    val mdriveLoadingUrls: Set<String> = emptySet()
) {
    val pendingChangesCount: Int get() = pendingUserUpdates.size
    val pendingOrdersCount: Int get() = orders.count { it.status == "pending" }
    val pendingRequestsCount: Int get() = movieRequests.count { it.status == "pending" }
    val pendingReportedLinksCount: Int get() = reportedLinks.count { it.status == "pending" }

    val topClickedContent: List<AnalyticsClickStat>
        get() {
            val counts = mutableMapOf<String, AnalyticsClickStat>()
            users.forEach { u ->
                u.clickHistory.forEach { entry ->
                    val existing = counts[entry.title]
                    if (existing == null) {
                        counts[entry.title] = AnalyticsClickStat(entry.id, entry.title, entry.clicks)
                    } else {
                        counts[entry.title] = existing.copy(
                            id = if (existing.id == "unknown" && entry.id != "unknown") entry.id else existing.id,
                            clicks = existing.clicks + entry.clicks
                        )
                    }
                }
            }
            return counts.values.sortedByDescending { it.clicks }.take(15)
        }

    val topUsersBySessions: List<UserProfile>
        get() = users.filter { it.sessionsCount > 0 }.sortedByDescending { it.sessionsCount }.take(10)

    val topUsersByTime: List<UserProfile>
        get() = users.filter { it.timeSpent > 0 }.sortedByDescending { it.timeSpent }.take(10)
}

enum class AdminNavDestination(val id: String, val label: String) {
    DASHBOARD("Dashboard", "Dashboard"),
    USERS("Users", "Users & Members"),
    USER_MANAGERS("UserManagers", "User Managers"),
    SELECTED_CONTENT("Selected", "Selected Content"),
    ORDERS("Orders", "Orders"),
    CONTENT("Content", "Movies & Series"),
    ERROR_LINKS("ErrorLinks", "Error Links"),
    REQUESTS_REPORTS("Requests", "Requests & Reports"),
    NOTIFICATIONS("Notifications", "Notifications"),
    ANALYTICS_INCOME("Analytics", "Analytics & Income"),
    SETTINGS_SYNC("Settings", "Settings & Sync")
}

class AdminViewModel(
    private val repo: AdminRepository = AdminRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdminUiState())
    val uiState: StateFlow<AdminUiState> = _uiState.asStateFlow()
    private var scanJob: Job? = null
    private var linkCheckerJob: Job? = null

    init {
        checkExistingSession()
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
    }

    fun reportAuthError(msg: String) {
        _uiState.update { it.copy(isLoggingIn = false, authError = msg) }
    }

    // ==================== AUTHENTICATION ====================

    private fun checkExistingSession() {
        viewModelScope.launch {
            MovizNowFirebase.verifyConnection()
            val settingsPair = runCatching { repo.fetchAppSettings() }.getOrNull()
            val current = repo.getCurrentFirebaseUser()
            if (current == null) {
                _uiState.update {
                    it.copy(
                        isCheckingAuth = false,
                        currentAdmin = null,
                        appSettings = settingsPair?.first ?: it.appSettings
                    )
                }
                return@launch
            }
            val profile = repo.fetchOrBuildAdminProfile(
                current.uid,
                current.email.orEmpty(),
                current.displayName.orEmpty()
            )
            if (profile != null) {
                _uiState.update {
                    it.copy(
                        isCheckingAuth = false,
                        currentAdmin = profile,
                        appSettings = settingsPair?.first ?: it.appSettings
                    )
                }
                loadAllAdminData()
            } else {
                repo.signOut()
                _uiState.update {
                    it.copy(
                        isCheckingAuth = false,
                        currentAdmin = null,
                        appSettings = settingsPair?.first ?: it.appSettings,
                        authError = "Account lacks admin access."
                    )
                }
            }
        }
    }

    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(authError = "Enter email and password.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingIn = true, authError = null, authInfoMessage = null) }
            val res = repo.signInWithEmail(email, password)
            res.onSuccess { adminProfile ->
                _uiState.update { it.copy(isLoggingIn = false, currentAdmin = adminProfile, authError = null) }
                loadAllAdminData()
            }.onFailure { err ->
                _uiState.update { it.copy(isLoggingIn = false, authError = err.message ?: "Sign in failed") }
            }
        }
    }

    fun signInWithGoogleIdToken(idToken: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingIn = true, authError = null, authInfoMessage = null) }
            val res = repo.signInWithGoogleIdToken(idToken)
            res.onSuccess { adminProfile ->
                _uiState.update { it.copy(isLoggingIn = false, currentAdmin = adminProfile, authError = null) }
                loadAllAdminData()
            }.onFailure { err ->
                _uiState.update { it.copy(isLoggingIn = false, authError = err.message ?: "Google sign in failed") }
            }
        }
    }

    fun signInWithGoogleOAuth(activity: Activity) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingIn = true, authError = null, authInfoMessage = null) }
            val res = repo.signInWithGoogleOAuth(activity)
            res.onSuccess { adminProfile ->
                _uiState.update { it.copy(isLoggingIn = false, currentAdmin = adminProfile, authError = null) }
                loadAllAdminData()
            }.onFailure { err ->
                _uiState.update { it.copy(isLoggingIn = false, authError = err.message ?: "Google sign in failed") }
            }
        }
    }

    fun lookupWhatsAppNumber(phoneInput: String) {
        if (phoneInput.isBlank()) {
            _uiState.update { it.copy(authError = "Enter your WhatsApp phone number.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingIn = true, authError = null, authInfoMessage = null) }
            val res = repo.lookupWhatsAppAccount(phoneInput)
            res.onSuccess { lookup ->
                val nextStep = if (lookup.hasPassword) WhatsAppAuthStep.PASSWORD_LOGIN else WhatsAppAuthStep.SET_INITIAL_PASSWORD
                _uiState.update {
                    it.copy(isLoggingIn = false, whatsappLookup = lookup, whatsappStep = nextStep, authError = null)
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoggingIn = false, authError = err.message ?: "Phone lookup failed.") }
            }
        }
    }

    fun signInWithWhatsAppPassword(password: String) {
        val lookup = _uiState.value.whatsappLookup ?: return
        if (password.isBlank()) {
            _uiState.update { it.copy(authError = "Enter your password.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingIn = true, authError = null, authInfoMessage = null) }
            val res = repo.signInWithWhatsAppPassword(lookup.standardizedPhone, lookup.email, password)
            res.onSuccess { adminProfile ->
                _uiState.update {
                    it.copy(
                        isLoggingIn = false,
                        currentAdmin = adminProfile,
                        authError = null,
                        whatsappStep = WhatsAppAuthStep.PHONE_INPUT,
                        whatsappLookup = null
                    )
                }
                loadAllAdminData()
            }.onFailure { err ->
                _uiState.update { it.copy(isLoggingIn = false, authError = err.message ?: "Incorrect password.") }
            }
        }
    }

    fun setWhatsAppInitialPassword(password: String, displayName: String, email: String?) {
        val lookup = _uiState.value.whatsappLookup ?: return
        val uid = lookup.uid ?: return
        if (password.length < 6) {
            _uiState.update { it.copy(authError = "Password must be at least 6 characters.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingIn = true, authError = null, authInfoMessage = null) }
            val res = ApiClient.setInitialPassword(
                uid = uid,
                phone = lookup.standardizedPhone,
                password = password,
                displayName = displayName.ifBlank { lookup.displayName },
                email = email?.takeIf { it.isNotBlank() }
            )
            res.onSuccess { json ->
                val customToken = json.optString("customToken").takeIf { it.isNotBlank() && it != "null" }
                if (customToken != null) {
                    repo.signInWithCustomToken(customToken).onSuccess { profile ->
                        _uiState.update {
                            it.copy(isLoggingIn = false, currentAdmin = profile, authError = null, whatsappStep = WhatsAppAuthStep.PHONE_INPUT, whatsappLookup = null)
                        }
                        loadAllAdminData()
                    }.onFailure { err ->
                        _uiState.update { it.copy(isLoggingIn = false, authError = err.message) }
                    }
                } else {
                    repo.signInWithWhatsAppPassword(lookup.standardizedPhone, lookup.email, password).onSuccess { profile ->
                        _uiState.update {
                            it.copy(isLoggingIn = false, currentAdmin = profile, authError = null, whatsappStep = WhatsAppAuthStep.PHONE_INPUT, whatsappLookup = null)
                        }
                        loadAllAdminData()
                    }.onFailure { err ->
                        _uiState.update { it.copy(isLoggingIn = false, authError = err.message) }
                    }
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoggingIn = false, authError = err.message ?: "Could not set password.") }
            }
        }
    }

    fun sendWhatsAppLoginOtp() {
        val lookup = _uiState.value.whatsappLookup ?: return
        val uid = lookup.uid ?: return
        if (!lookup.isGoogleUser || lookup.email.isBlank() || lookup.email.endsWith("@moviznow.com")) {
            _uiState.update {
                it.copy(authError = "No real Gmail address linked to send OTP. Contact Owner on WhatsApp.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingIn = true, authError = null, authInfoMessage = null) }
            val res = ApiClient.sendLoginOtp(uid, lookup.standardizedPhone, lookup.email, lookup.displayName)
            res.onSuccess { json ->
                _uiState.update {
                    it.copy(
                        isLoggingIn = false,
                        whatsappStep = WhatsAppAuthStep.OTP_VERIFY_AND_SET,
                        authInfoMessage = json.optString("message").ifBlank { "Verification OTP sent to your email." }
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoggingIn = false, authError = err.message ?: "Failed to send OTP.") }
            }
        }
    }

    fun verifyOtpAndSetPassword(otp: String, newPassword: String) {
        val lookup = _uiState.value.whatsappLookup ?: return
        val uid = lookup.uid ?: return
        if (otp.trim().length < 4 || newPassword.length < 6) {
            _uiState.update { it.copy(authError = "Enter 6-digit OTP and password (min 6 chars).") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingIn = true, authError = null, authInfoMessage = null) }
            ApiClient.verifyLoginOtp(uid, otp).onSuccess { json ->
                val verifyToken = json.optString("verifyToken")
                ApiClient.completePhonePasswordSetup(uid, lookup.standardizedPhone, newPassword, verifyToken).onSuccess { setupJson ->
                    val customToken = setupJson.optString("customToken").takeIf { it.isNotBlank() && it != "null" }
                    val authRes = if (customToken != null) repo.signInWithCustomToken(customToken)
                    else repo.signInWithWhatsAppPassword(lookup.standardizedPhone, lookup.email, newPassword)
                    authRes.onSuccess { profile ->
                        _uiState.update {
                            it.copy(isLoggingIn = false, currentAdmin = profile, whatsappStep = WhatsAppAuthStep.PHONE_INPUT, whatsappLookup = null)
                        }
                        loadAllAdminData()
                    }.onFailure { e ->
                        _uiState.update { it.copy(isLoggingIn = false, authError = e.message) }
                    }
                }.onFailure { e -> _uiState.update { it.copy(isLoggingIn = false, authError = e.message) } }
            }.onFailure { e -> _uiState.update { it.copy(isLoggingIn = false, authError = e.message ?: "Invalid OTP") } }
        }
    }

    fun sendPasswordResetForWhatsApp() {
        val email = _uiState.value.whatsappLookup?.email.orEmpty()
        if (email.isBlank() || email.endsWith("@moviznow.com")) {
            _uiState.update {
                it.copy(authError = "Phone-only account has no recovery email. Ask Owner to clear password or contact WhatsApp support.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingIn = true, authError = null, authInfoMessage = null) }
            repo.sendPasswordResetEmail(email).onSuccess {
                _uiState.update { it.copy(isLoggingIn = false, authInfoMessage = "Password reset link sent to $email") }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoggingIn = false, authError = err.message ?: "Failed to send reset link.") }
            }
        }
    }

    fun resetWhatsAppFlow() {
        _uiState.update {
            it.copy(whatsappStep = WhatsAppAuthStep.PHONE_INPUT, whatsappLookup = null, authError = null, authInfoMessage = null)
        }
    }

    fun signOut() {
        scanJob?.cancel()
        linkCheckerJob?.cancel()
        repo.signOut()
        _uiState.value = AdminUiState(isCheckingAuth = false)
    }

    private fun mapSettingsTabKeyToDest(tabKey: String): AdminNavDestination? = when (tabKey) {
        "dashboard", "Dashboard" -> AdminNavDestination.DASHBOARD
        "users", "Users" -> AdminNavDestination.USERS
        "user_managers", "UserManagers" -> AdminNavDestination.USER_MANAGERS
        "selected_content", "Selected" -> AdminNavDestination.SELECTED_CONTENT
        "orders", "Orders" -> AdminNavDestination.ORDERS
        "content", "Content" -> AdminNavDestination.CONTENT
        "error_links", "ErrorLinks" -> AdminNavDestination.ERROR_LINKS
        "requests", "reported_links", "Requests" -> AdminNavDestination.REQUESTS_REPORTS
        "notifications", "Notifications" -> AdminNavDestination.NOTIFICATIONS
        "analytics", "income", "Analytics" -> AdminNavDestination.ANALYTICS_INCOME
        "sync", "settings", "Settings" -> AdminNavDestination.SETTINGS_SYNC
        else -> null
    }

    fun allowedDestinations(): List<AdminNavDestination> {
        val role = _uiState.value.currentAdmin?.role ?: return emptyList()
        val settings = _uiState.value.appSettings
        val hidden = settings.hiddenAdminTabs

        val baseList = when (role) {
            "content_manager" -> listOf(AdminNavDestination.DASHBOARD, AdminNavDestination.CONTENT, AdminNavDestination.ERROR_LINKS)
            "user_manager" -> listOf(AdminNavDestination.DASHBOARD, AdminNavDestination.USERS, AdminNavDestination.SELECTED_CONTENT)
            "manager" -> listOf(AdminNavDestination.DASHBOARD, AdminNavDestination.USERS, AdminNavDestination.SELECTED_CONTENT, AdminNavDestination.CONTENT)
            "owner" -> AdminNavDestination.entries
            else -> AdminNavDestination.entries.filter { it != AdminNavDestination.SETTINGS_SYNC }
        }

        val ordered = mutableListOf<AdminNavDestination>()
        settings.adminTabsOrder.forEach { tabKey ->
            val dest = mapSettingsTabKeyToDest(tabKey)
            if (dest != null && dest in baseList && dest !in ordered) {
                ordered.add(dest)
            }
        }
        baseList.forEach { dest -> if (dest !in ordered) ordered.add(dest) }

        return if (role == "owner") ordered else ordered.filterNot { dest ->
            hidden.contains(dest.id) || hidden.contains(dest.name.lowercase(Locale.US))
        }
    }

    fun setManagedByFilter(managerUid: String?) {
        _uiState.update { it.copy(managedByFilterUid = managerUid) }
    }

    // ==================== DATA LOADING ====================

    fun loadAllAdminData(isManualRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { if (isManualRefresh) it.copy(isRefreshing = true) else it.copy(isLoading = true) }
            try {
                val usersDef = async { runCatching { repo.fetchAllUsers() }.getOrDefault(emptyList()) }
                val contentDef = async { runCatching { repo.fetchAllContent() }.getOrDefault(emptyList()) }
                val genresDef = async { runCatching { repo.fetchGenres() }.getOrDefault(emptyList()) }
                val langsDef = async { runCatching { repo.fetchLanguages() }.getOrDefault(emptyList()) }
                val qualsDef = async { runCatching { repo.fetchQualities() }.getOrDefault(emptyList()) }
                val collsDef = async { runCatching { repo.fetchCollections() }.getOrDefault(emptyList()) }
                val incomeDef = async { runCatching { repo.fetchIncomeRecords() }.getOrDefault(emptyList()) }
                val notifHistDef = async { runCatching { repo.fetchNotificationHistory() }.getOrDefault(emptyList()) }
                val notifTplDef = async { runCatching { repo.fetchNotificationTemplates() }.getOrDefault(emptyList()) }
                val settingsDef = async { runCatching { repo.fetchAppSettings() }.getOrNull() }
                val domainsDef = async { runCatching { repo.fetchDomainSettings() }.getOrNull() }
                val wlDef = async { runCatching { repo.fetchWhitelistedPhoneEntries() }.getOrDefault(emptyList()) }
                val gcDef = async { runCatching { repo.fetchGoogleContactsAuth() }.getOrDefault(emptyMap()) }

                val users = usersDef.await()
                val content = contentDef.await()
                val genres = genresDef.await()
                val langs = langsDef.await()
                val quals = qualsDef.await()
                val colls = collsDef.await()
                val incomes = incomeDef.await()
                val notifHistory = notifHistDef.await()
                val notifTemplates = notifTplDef.await()
                val settingsPair = settingsDef.await()
                val domains = domainsDef.await()
                val wl = wlDef.await()
                val gcAuth = gcDef.await()

                val derivedOrders = users.flatMap { it.orders }.sortedByDescending { it.createdAt }
                val derivedRequests = aggregateMovieRequests(users)
                val derivedReports = users.flatMap { u ->
                    u.reportedLinks.map { r ->
                        val matchedContent = content.find { it.id == r.contentId }
                        if (matchedContent != null) r.copy(contentTitle = matchedContent.title) else r
                    }
                }.sortedByDescending { it.createdAt }

                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        isRefreshing = false,
                        users = users,
                        contentList = content,
                        genres = genres,
                        languages = langs,
                        qualities = quals,
                        collections = colls,
                        orders = derivedOrders,
                        movieRequests = derivedRequests,
                        reportedLinks = derivedReports,
                        incomeRecords = incomes,
                        notificationHistory = notifHistory,
                        notificationTemplates = notifTemplates,
                        appSettings = settingsPair?.first ?: state.appSettings,
                        rawSettingsData = settingsPair?.second ?: state.rawSettingsData,
                        domainSettings = domains ?: state.domainSettings,
                        whitelistEntries = wl,
                        googleContactsAccessToken = gcAuth["accessToken"]?.toString()?.takeIf { it.isNotBlank() },
                        googleContactsEmail = gcAuth["email"]?.toString()?.takeIf { it.isNotBlank() },
                        googleContactsAuthorized = gcAuth["isAuthorized"] == true
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, isRefreshing = false) }
                showToast("Refresh error: ${e.message}")
            }
        }
    }

    private fun aggregateMovieRequests(users: List<UserProfile>): List<MovieRequestRecord> {
        val map = linkedMapOf<String, MovieRequestRecord>()
        users.forEach { u ->
            u.movieRequests.forEach { req ->
                val key = "${req.title.lowercase(Locale.US).trim()}-${req.type}"
                val existing = map[key]
                if (existing == null) {
                    map[key] = req.copy(id = key, requestedBy = listOf(u.uid), requestCount = 1)
                } else {
                    map[key] = existing.copy(
                        requestedBy = (existing.requestedBy + u.uid).distinct(),
                        requestCount = existing.requestCount + 1
                    )
                }
            }
        }
        return map.values.sortedByDescending { it.requestCount }
    }

    // ==================== USER MANAGEMENT & MODALS ====================

    fun queueUserUpdate(uid: String, fields: Map<String, Any?>) {
        _uiState.update { state ->
            val updatedUsers = state.users.map { u -> if (u.uid != uid) u else applyLocalFields(u, fields) }
            val currentPending = state.pendingUserUpdates.toMutableMap()
            val merged = (currentPending[uid] ?: emptyMap()).toMutableMap()
            merged.putAll(fields)
            currentPending[uid] = merged
            state.copy(users = updatedUsers, pendingUserUpdates = currentPending)
        }
        showToast("Staged change for sync")
    }

    fun queueBulkUserUpdates(updatesMap: Map<String, Map<String, Any?>>) {
        if (updatesMap.isEmpty()) return
        _uiState.update { state ->
            val updatedUsers = state.users.map { u ->
                val f = updatesMap[u.uid]
                if (f == null) u else applyLocalFields(u, f)
            }
            val currentPending = state.pendingUserUpdates.toMutableMap()
            updatesMap.forEach { (uid, fields) ->
                val merged = (currentPending[uid] ?: emptyMap()).toMutableMap()
                merged.putAll(fields)
                currentPending[uid] = merged
            }
            state.copy(users = updatedUsers, pendingUserUpdates = currentPending)
        }
        showToast("Staged ${updatesMap.size} update(s) for sync")
    }

    private fun applyLocalFields(u: UserProfile, fields: Map<String, Any?>): UserProfile {
        @Suppress("UNCHECKED_CAST")
        val updatedRaw = u.rawFields.toMutableMap().apply {
            fields.forEach { (k, v) -> if (v == "__DELETE_FIELD__") remove(k) else put(k, v) }
        }
        @Suppress("UNCHECKED_CAST")
        val updated = u.copy(
            role = fields["role"]?.toString() ?: u.role,
            status = fields["status"]?.toString() ?: u.status,
            expiryDate = if (fields.containsKey("expiryDate")) {
                val raw = fields["expiryDate"]?.toString()
                if (raw == "__DELETE_FIELD__") null else raw
            } else u.expiryDate,
            conshare = (fields["conshare"] as? Boolean) ?: u.conshare,
            displayName = fields["displayName"]?.toString() ?: u.displayName,
            email = fields["email"]?.toString() ?: u.email,
            phone = if (fields.containsKey("phone")) fields["phone"]?.toString()?.takeIf { it != "__DELETE_FIELD__" } else u.phone,
            city = if (fields.containsKey("city")) fields["city"]?.toString()?.takeIf { it != "__DELETE_FIELD__" } else u.city,
            gender = if (fields.containsKey("gender")) fields["gender"]?.toString()?.takeIf { it != "__DELETE_FIELD__" } else u.gender,
            dob = if (fields.containsKey("dob")) fields["dob"]?.toString()?.takeIf { it != "__DELETE_FIELD__" } else u.dob,
            assignedContent = (fields["assignedContent"] as? List<String>) ?: u.assignedContent,
            isUserManager = (fields["isUserManager"] as? Boolean) ?: u.isUserManager,
            managedBy = if (fields.containsKey("managedBy")) fields["managedBy"]?.toString()?.takeIf { it != "__DELETE_FIELD__" } else u.managedBy,
            expiryNoticeSent = (fields["expiryNoticeSent"] as? Boolean) ?: u.expiryNoticeSent,
            rawFields = updatedRaw
        )
        return ChunkCodec.normalizeUser(updated)
    }

    fun syncPendingUserChanges() {
        val pending = _uiState.value.pendingUserUpdates
        if (pending.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingUsers = true) }
            try {
                repo.commitPendingUserUpdates(pending)
                _uiState.update { it.copy(isSyncingUsers = false, pendingUserUpdates = emptyMap()) }
                showToast("Synced ${pending.size} user update(s) to Firestore")
            } catch (e: Exception) {
                _uiState.update { it.copy(isSyncingUsers = false) }
                showToast("Sync failed: ${e.message}")
            }
        }
    }

    fun createManualUser(
        email: String,
        displayName: String,
        phone: String?,
        city: String?,
        role: String,
        status: String,
        expiryDate: String?,
        conshare: Boolean = false
    ) {
        viewModelScope.launch {
            try {
                val created = repo.createManualUser(email, displayName, phone, city, role, status, expiryDate, conshare)
                _uiState.update { it.copy(users = listOf(created) + it.users) }
                showToast("Created ${created.effectiveName}")
            } catch (e: Exception) {
                showToast("Create failed: ${e.message}")
            }
        }
    }

    fun claimPendingUser(
        pendingUid: String,
        email: String,
        displayName: String,
        phone: String?,
        city: String?,
        role: String,
        status: String,
        expiryDate: String?,
        conshare: Boolean = false
    ) {
        viewModelScope.launch {
            try {
                val claimed = repo.claimPendingUser(pendingUid, email, displayName, phone, city, role, status, expiryDate, conshare)
                _uiState.update { state ->
                    state.copy(users = state.users.map { if (it.uid == pendingUid) claimed else it })
                }
                showToast("Claimed & activated ${claimed.effectiveName}")
            } catch (e: Exception) {
                showToast("Claim failed: ${e.message}")
            }
        }
    }

    fun loadReviewsForUser(uid: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingUserReviews = true, selectedUserReviews = emptyList()) }
            val reviews = repo.fetchUserReviews(uid)
            _uiState.update { it.copy(isLoadingUserReviews = false, selectedUserReviews = reviews) }
        }
    }

    fun updateUserNotificationPreference(uid: String, isFcm: Boolean, channel: String, enabled: Boolean) {
        val user = _uiState.value.users.find { it.uid == uid } ?: return
        val cur = user.notificationPreferences
        val nextPrefs = if (isFcm) {
            val f = when (channel) {
                "enabled" -> cur.fcm.copy(enabled = enabled)
                "newContent" -> cur.fcm.copy(newContent = enabled)
                "membership" -> cur.fcm.copy(membership = enabled)
                "orders" -> cur.fcm.copy(orders = enabled)
                else -> cur.fcm
            }
            cur.copy(fcm = f)
        } else {
            val e = when (channel) {
                "enabled" -> cur.email.copy(enabled = enabled)
                "loginAlerts" -> cur.email.copy(loginAlerts = enabled)
                "newContent" -> cur.email.copy(newContent = enabled)
                "membership" -> cur.email.copy(membership = enabled)
                "orders" -> cur.email.copy(orders = enabled)
                else -> cur.email
            }
            cur.copy(email = e)
        }
        _uiState.update { st ->
            st.copy(
                users = st.users.map {
                    if (it.uid == uid) {
                        it.copy(
                            notificationPreferences = nextPrefs,
                            isFcmDisabled = !nextPrefs.fcm.enabled,
                            emailNotificationsEnabled = nextPrefs.email.enabled,
                            emailNotificationsDisabled = !nextPrefs.email.enabled
                        )
                    } else it
                }
            )
        }
        viewModelScope.launch {
            runCatching { repo.updateUserNotificationPreferences(uid, nextPrefs) }
                .onSuccess { showToast("Notification preferences updated") }
                .onFailure { showToast("Pref update failed: ${it.message}") }
        }
    }

    fun saveUserRawField(uid: String, key: String, value: Any?) {
        viewModelScope.launch {
            try {
                repo.saveUserRawFields(uid, mapOf(key to value))
                loadAllAdminData(isManualRefresh = true)
                showToast("Updated field '$key'")
            } catch (e: Exception) {
                showToast("Field update failed: ${e.message}")
            }
        }
    }

    fun saveUserRawBatch(uid: String, updates: Map<String, Any?>, deletions: Set<String> = emptySet()) {
        viewModelScope.launch {
            try {
                repo.saveUserRawFields(uid, updates, deletions)
                loadAllAdminData(isManualRefresh = true)
                showToast("Saved ${updates.size + deletions.size} field change(s)")
            } catch (e: Exception) {
                showToast("Batch field save failed: ${e.message}")
            }
        }
    }

    fun saveUserDataFieldsJson(uid: String, jsonText: String) {
        viewModelScope.launch {
            try {
                val obj = JSONObject(jsonText)
                val parsed = jsonObjectToKotlinMap(obj)
                val existingKeys = _uiState.value.users.find { it.uid == uid }?.rawFields?.keys ?: emptySet()
                val deletions = existingKeys - parsed.keys
                repo.saveUserRawFields(uid, parsed, deletions)
                loadAllAdminData(isManualRefresh = true)
                showToast("Applied raw JSON to user profile")
            } catch (e: Exception) {
                showToast("Invalid JSON or save error: ${e.message}")
            }
        }
    }

    private fun jsonObjectToKotlinMap(obj: JSONObject): Map<String, Any?> {
        val map = mutableMapOf<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            map[k] = jsonValueToKotlin(obj.opt(k))
        }
        return map
    }

    private fun jsonValueToKotlin(v: Any?): Any? = when (v) {
        null, JSONObject.NULL -> null
        is JSONObject -> jsonObjectToKotlinMap(v)
        is JSONArray -> (0 until v.length()).map { i -> jsonValueToKotlin(v.opt(i)) }
        else -> v
    }

    fun deleteUserRawField(uid: String, key: String) {
        viewModelScope.launch {
            try {
                repo.saveUserRawFields(uid, emptyMap(), setOf(key))
                loadAllAdminData(isManualRefresh = true)
                showToast("Removed field '$key'")
            } catch (e: Exception) {
                showToast("Remove failed: ${e.message}")
            }
        }
    }

    fun checkFcmRegistryForUser(uid: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(fcmRegistryInfo = null) }
            runCatching { repo.checkFcmRegistryToken(uid) }
                .onSuccess { info -> _uiState.update { it.copy(fcmRegistryInfo = info) } }
                .onFailure { showToast("FCM check failed: ${it.message}") }
        }
    }

    fun mergeTwoUsers(primaryUid: String, secondaryUid: String) {
        val u1 = _uiState.value.users.find { it.uid == primaryUid } ?: return
        val u2 = _uiState.value.users.find { it.uid == secondaryUid } ?: return
        val adminUid = _uiState.value.currentAdmin?.uid ?: return
        viewModelScope.launch {
            try {
                val mergedAssigned = (u1.assignedContent + u2.assignedContent).distinct()
                val mergedFavs = (u1.favorites + u2.favorites).distinct()
                val mergedWatchLater = (u1.watchLater + u2.watchLater).distinct()
                val mergedOrders = (u1.orders + u2.orders).distinctBy { it.id }.map { o ->
                    buildMap<String, Any> {
                        put("id", o.id)
                        put("type", o.type)
                        put("amount", o.amount)
                        put("status", o.status)
                        put("createdAt", o.createdAt)
                        put("months", o.months)
                        o.planName?.let { put("planName", it) }
                        o.trxId?.let { put("trxId", it) }
                        o.senderBank?.let { put("senderBank", it) }
                    }
                }
                val updates = mutableMapOf<String, Any?>(
                    "assignedContent" to mergedAssigned,
                    "favorites" to mergedFavs,
                    "watchLater" to mergedWatchLater
                )
                if (u1.phone.isNullOrBlank() && !u2.phone.isNullOrBlank()) updates["phone"] = u2.phone
                if (u1.city.isNullOrBlank() && !u2.city.isNullOrBlank()) updates["city"] = u2.city
                if (mergedOrders.isNotEmpty()) updates["orders"] = mergedOrders

                repo.saveUserRawFields(u1.uid, updates)
                repo.deleteUsersImmediate(listOf(u2.uid), adminUid)
                loadAllAdminData(isManualRefresh = true)
                showToast("Merged ${u2.effectiveName} into ${u1.effectiveName}")
            } catch (e: Exception) {
                showToast("Merge users failed: ${e.message}")
            }
        }
    }

    fun loadWhitelistedPhones() {
        viewModelScope.launch {
            runCatching { repo.fetchWhitelistedPhoneEntries() }
                .onSuccess { list -> _uiState.update { it.copy(whitelistEntries = list) } }
                .onFailure { showToast("Load whitelist failed: ${it.message}") }
        }
    }

    fun addWhitelistPhoneEntry(rawPhone: String, uid: String? = null) {
        val std = ChunkCodec.standardizePhone(rawPhone)
        if (std.isBlank()) {
            showToast("Enter a valid phone number")
            return
        }
        viewModelScope.launch {
            try {
                repo.toggleWhitelistPhone(std, uid, true)
                val updated = repo.fetchWhitelistedPhoneEntries()
                _uiState.update { it.copy(whitelistEntries = updated) }
                showToast("Added $std to whitelist")
            } catch (e: Exception) {
                showToast("Add failed: ${e.message}")
            }
        }
    }

    fun removeWhitelistPhoneEntry(entry: String) {
        viewModelScope.launch {
            try {
                val updated = _uiState.value.whitelistEntries.filterNot { it == entry }
                repo.saveWhitelistedPhoneEntries(updated)
                _uiState.update { it.copy(whitelistEntries = updated) }
                showToast("Removed from whitelist")
            } catch (e: Exception) {
                showToast("Remove failed: ${e.message}")
            }
        }
    }

    fun loadChunkMetaDoc() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingChunkMeta = true) }
            try {
                val raw = repo.fetchChunkMetaRaw()
                val prettyJson = kotlinToJsonObject(raw).toString(2)
                val entries = raw.entries.map { (k, v) ->
                    when (v) {
                        is Map<*, *> -> ChunkMetaEntry(
                            key = k,
                            updatedAt = v["updatedAt"]?.toString() ?: "",
                            count = (v["count"] as? Number)?.toInt() ?: v.size,
                            rawValue = v.toString()
                        )
                        else -> ChunkMetaEntry(
                            key = k,
                            updatedAt = v?.toString().orEmpty(),
                            count = null,
                            rawValue = v?.toString().orEmpty()
                        )
                    }
                }.sortedBy { it.key }
                _uiState.update { it.copy(isLoadingChunkMeta = false, chunkMetaEntries = entries, chunkMetaRawJson = prettyJson) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoadingChunkMeta = false) }
                showToast("ChunkMeta load error: ${e.message}")
            }
        }
    }

    private fun kotlinToJsonObject(map: Map<*, *>): JSONObject {
        val obj = JSONObject()
        map.forEach { (k, v) ->
            val key = k?.toString() ?: return@forEach
            obj.put(key, kotlinToJsonValue(v))
        }
        return obj
    }

    private fun kotlinToJsonValue(v: Any?): Any = when (v) {
        null -> JSONObject.NULL
        is Map<*, *> -> kotlinToJsonObject(v)
        is List<*> -> JSONArray().apply { v.forEach { put(kotlinToJsonValue(it)) } }
        else -> v
    }

    fun saveChunkMetaRawJson(jsonText: String) {
        viewModelScope.launch {
            try {
                val parsed = jsonObjectToKotlinMap(JSONObject(jsonText))
                repo.saveChunkMetaRawMap(parsed)
                showToast("Saved chunk_meta/versions JSON")
                loadChunkMetaDoc()
            } catch (e: Exception) {
                showToast("Invalid JSON or save error: ${e.message}")
            }
        }
    }

    fun mergeLegacyChunkMetaDotFields() {
        viewModelScope.launch {
            runCatching { repo.mergeLegacyUserDotFields() }
                .onSuccess { msg ->
                    showToast(msg)
                    loadChunkMetaDoc()
                }
                .onFailure { showToast("Merge dot fields failed: ${it.message}") }
        }
    }

    fun cleanChunkMetaDoc() {
        viewModelScope.launch {
            runCatching { repo.cleanChunkMetaDoc() }
                .onSuccess { msg ->
                    showToast(msg)
                    loadChunkMetaDoc()
                }
                .onFailure { showToast("Cleanup failed: ${it.message}") }
        }
    }

    fun deleteChunkMetaKey(key: String) {
        viewModelScope.launch {
            runCatching { repo.deleteChunkMetaKey(key) }
                .onSuccess {
                    showToast("Deleted key '$key'")
                    loadChunkMetaDoc()
                }
                .onFailure { showToast("Delete key failed: ${it.message}") }
        }
    }

    // ==================== GOOGLE CONTACTS COMPARE & SYNC ====================

    fun saveManualGoogleContactsToken(accessToken: String, email: String) {
        if (accessToken.isBlank()) return
        viewModelScope.launch {
            try {
                val expiry = System.currentTimeMillis() + 3500_000L
                repo.saveGoogleContactsAuth(accessToken.trim(), expiry, email.trim().ifBlank { "wmoviznow@gmail.com" })
                _uiState.update {
                    it.copy(
                        googleContactsAccessToken = accessToken.trim(),
                        googleContactsEmail = email.trim().ifBlank { "wmoviznow@gmail.com" },
                        googleContactsAuthorized = true
                    )
                }
                showToast("Google Contacts token saved")
            } catch (e: Exception) {
                showToast("Save token failed: ${e.message}")
            }
        }
    }

    fun refreshGoogleContactsServerToken() {
        viewModelScope.launch {
            ApiClient.refreshContactsToken().onSuccess { json ->
                val tok = json.optString("accessToken")
                val email = json.optString("email").ifBlank { "wmoviznow@gmail.com" }
                if (tok.isNotBlank()) {
                    repo.saveGoogleContactsAuth(tok, json.optLong("expiry", System.currentTimeMillis() + 3500_000L), email)
                    _uiState.update {
                        it.copy(googleContactsAccessToken = tok, googleContactsEmail = email, googleContactsAuthorized = true)
                    }
                    showToast("Refreshed Google Contacts token ($email)")
                }
            }.onFailure { showToast("Refresh failed: ${it.message}") }
        }
    }

    fun disconnectGoogleContacts() {
        viewModelScope.launch {
            repo.clearGoogleContactsAuth()
            _uiState.update {
                it.copy(googleContactsAccessToken = null, googleContactsAuthorized = false, googleContactComparisons = emptyList())
            }
            showToast("Google Contacts disconnected")
        }
    }

    fun compareGoogleContacts(targetUsers: List<UserProfile> = _uiState.value.users) {
        val token = _uiState.value.googleContactsAccessToken
        if (token.isNullOrBlank()) {
            showToast("Connect or paste a Google Contacts OAuth token first")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isComparingContacts = true) }
            ApiClient.fetchAllGoogleContacts(token).onSuccess { people ->
                val usersWithPhone = targetUsers.filter { !it.phone.isNullOrBlank() && it.status != "deleted" }
                val comparisons = usersWithPhone.map { u ->
                    val matched = people.firstOrNull { ChunkCodec.isPhoneMatchInContact(u.phone, it) }
                    val expectedName = ChunkCodec.formatGoogleContactName(u, matched?.displayName)
                    val currentName = matched?.displayName.orEmpty()
                    val action = when {
                        matched == null -> "create"
                        currentName != expectedName -> "update"
                        else -> "synced"
                    }
                    val reason = when (action) {
                        "create" -> "Missing in Google Contacts"
                        "update" -> "Name differs: \"$currentName\" -> \"$expectedName\""
                        else -> "Up to date"
                    }
                    GoogleContactComparisonItem(
                        user = u,
                        matchedContact = matched,
                        expectedContactName = expectedName,
                        currentContactName = currentName,
                        action = action,
                        diffReason = reason,
                        selected = action != "synced"
                    )
                }.sortedBy {
                    when (it.action) {
                        "create" -> 0
                        "update" -> 1
                        else -> 2
                    }
                }
                _uiState.update { it.copy(isComparingContacts = false, googleContactComparisons = comparisons) }
            }.onFailure { err ->
                _uiState.update { it.copy(isComparingContacts = false) }
                showToast("Contacts fetch failed: ${err.message}")
            }
        }
    }

    fun toggleContactComparisonSelection(uid: String) {
        _uiState.update { state ->
            state.copy(
                googleContactComparisons = state.googleContactComparisons.map {
                    if (it.user.uid == uid) it.copy(selected = !it.selected) else it
                }
            )
        }
    }

    fun syncSelectedGoogleContacts() {
        val token = _uiState.value.googleContactsAccessToken ?: return
        val selected = _uiState.value.googleContactComparisons.filter { it.selected && it.action != "synced" }
        if (selected.isEmpty()) {
            showToast("No pending contact changes selected")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingContacts = true, contactsSyncProgress = 0 to selected.size) }
            var success = 0
            var failed = 0
            val createdGroup = ApiClient.getOrCreateContactGroup("Created by MovizNow", token)
            val modifiedGroup = ApiClient.getOrCreateContactGroup("Modified by MovizNow", token)
            selected.forEachIndexed { idx, item ->
                _uiState.update { it.copy(contactsSyncProgress = (idx + 1) to selected.size) }
                val stdPhone = ChunkCodec.standardizePhone(item.user.phone)
                if (stdPhone.isBlank()) return@forEachIndexed
                val note = "UID: ${item.user.uid} | Role: ${item.user.role} | Status: ${item.user.status} | Expiry: ${item.user.expiryDate ?: "None"}"
                val groupRes = if (item.action == "create") createdGroup else modifiedGroup
                val res = ApiClient.upsertGoogleContact(
                    accessToken = token,
                    existing = item.matchedContact,
                    formattedName = item.expectedContactName,
                    phone = stdPhone,
                    email = item.user.email,
                    note = note,
                    groupResourceName = groupRes
                )
                if (res.isSuccess) success++ else failed++
            }
            _uiState.update { it.copy(isSyncingContacts = false, contactsSyncProgress = null) }
            showToast("Synced $success contact(s)" + if (failed > 0) ", $failed failed" else "")
            compareGoogleContacts()
        }
    }

    fun syncSingleUserToGoogleContacts(user: UserProfile) {
        val token = _uiState.value.googleContactsAccessToken
        if (token.isNullOrBlank()) {
            showToast("Connect Google Contacts in Tools -> Contacts Sync first")
            return
        }
        val stdPhone = ChunkCodec.standardizePhone(user.phone)
        if (stdPhone.isBlank()) {
            showToast("User has no valid phone number")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingContacts = true) }
            ApiClient.fetchAllGoogleContacts(token).onSuccess { people ->
                val matched = people.firstOrNull { ChunkCodec.isPhoneMatchInContact(user.phone, it) }
                val expected = ChunkCodec.formatGoogleContactName(user, matched?.displayName)
                val groupRes = ApiClient.getOrCreateContactGroup(
                    if (matched == null) "Created by MovizNow" else "Modified by MovizNow",
                    token
                )
                val note = "UID: ${user.uid} | Role: ${user.role} | Status: ${user.status} | Expiry: ${user.expiryDate ?: "None"}"
                ApiClient.upsertGoogleContact(token, matched, expected, stdPhone, user.email, note, groupRes)
                    .onSuccess {
                        showToast("Synced ${user.effectiveName} to Google Contacts ($expected)")
                    }
                    .onFailure { err -> showToast("Contact sync failed: ${err.message}") }
            }.onFailure { err ->
                showToast("Contacts lookup failed: ${err.message}")
            }
            _uiState.update { it.copy(isSyncingContacts = false) }
        }
    }

    fun removeUserManager(managerUid: String) {
        val allUsers = _uiState.value.users
        val mgr = allUsers.find { it.uid == managerUid } ?: return
        val newRole = if (mgr.role == "user_manager" || mgr.role == "manager") "user" else mgr.role
        val updates = mutableMapOf<String, Map<String, Any?>>(
            managerUid to mapOf("isUserManager" to false, "role" to newRole)
        )
        allUsers.filter { it.managedBy == managerUid && it.status != "pending" }.forEach { u ->
            updates[u.uid] = mapOf("status" to "expired", "previousStatus" to (u.status.ifBlank { "active" }))
        }
        queueBulkUserUpdates(updates)
        showToast("Removed ${mgr.effectiveName} & staged managed user updates")
    }

    fun toggleUserWhitelist(user: UserProfile) {
        val phone = user.phone
        if (phone.isNullOrBlank()) {
            showToast("User has no phone number to whitelist")
            return
        }
        val targetState = !user.isWhitelisted
        viewModelScope.launch {
            try {
                repo.toggleWhitelistPhone(phone, user.uid, targetState)
                _uiState.update { state ->
                    state.copy(
                        users = state.users.map { if (it.uid == user.uid) it.copy(isWhitelisted = targetState) else it }
                    )
                }
                showToast(if (targetState) "Phone whitelisted" else "Removed from whitelist")
            } catch (e: Exception) {
                showToast("Whitelist update failed: ${e.message}")
            }
        }
    }

    fun adminResetUserPassword(
        user: UserProfile,
        newPassword: String?,
        requirePasswordReset: Boolean,
        clearPassword: Boolean,
        onResult: ((Boolean, String?, String?) -> Unit)? = null
    ) {
        val adminUid = _uiState.value.currentAdmin?.uid ?: return
        viewModelScope.launch {
            ApiClient.adminResetPassword(
                uid = user.uid,
                adminUid = adminUid,
                newPassword = newPassword,
                requirePasswordReset = requirePasswordReset,
                clearPassword = clearPassword
            ).onSuccess { json ->
                val msg = json.optString("message").ifBlank { "Password updated" }
                val usedTemp = json.optString("tempPassword").ifBlank { newPassword.orEmpty() }.takeIf { !clearPassword && it.isNotBlank() }
                _uiState.update { state ->
                    state.copy(
                        users = state.users.map {
                            if (it.uid == user.uid) {
                                it.copy(
                                    hasPassword = !clearPassword,
                                    requirePasswordReset = if (clearPassword) false else requirePasswordReset
                                )
                            } else it
                        }
                    )
                }
                showToast(msg)
                onResult?.invoke(true, usedTemp, msg)
            }.onFailure { err ->
                showToast("Password reset failed: ${err.message}")
                onResult?.invoke(false, null, err.message ?: "Password reset failed")
            }
        }
    }

    fun deleteUser(uid: String) = deleteUsers(listOf(uid))

    fun deleteUsers(uids: List<String>) {
        if (uids.isEmpty()) return
        val adminUid = _uiState.value.currentAdmin?.uid ?: return
        viewModelScope.launch {
            try {
                repo.deleteUsersImmediate(uids, adminUid)
                val set = uids.toSet()
                _uiState.update { state ->
                    val nextPending = state.pendingUserUpdates.toMutableMap().apply { set.forEach { remove(it) } }
                    state.copy(
                        users = state.users.filterNot { set.contains(it.uid) },
                        pendingUserUpdates = nextPending
                    )
                }
                showToast("Deleted ${uids.size} user(s)")
            } catch (e: Exception) {
                showToast("Delete failed: ${e.message}")
            }
        }
    }

    fun notifyUserMembershipEmail(user: UserProfile) {
        if (user.email.isBlank() || user.email.endsWith("@moviznow.com")) {
            showToast("No valid Gmail/email on this account")
            return
        }
        viewModelScope.launch {
            ApiClient.sendUserStatusEmail(
                userId = user.uid,
                email = user.email,
                displayName = user.effectiveName,
                status = user.status,
                role = user.role,
                expiryDate = user.expiryDate
            ).onSuccess {
                showToast("Status email sent to ${user.email}")
            }.onFailure {
                showToast("Email failed: ${it.message}")
            }
        }
    }

    // ==================== ORDERS & GMAIL AI ====================

    fun approveOrder(order: OrderRecord, phoneOverride: String? = null, expiryOverride: String? = null) {
        viewModelScope.launch {
            try {
                val adminName = _uiState.value.currentAdmin?.effectiveName ?: "Android Admin"
                repo.updateOrderStatusOnUser(
                    userId = order.userId,
                    orderId = order.id,
                    newStatus = "approved",
                    verifiedBy = adminName,
                    phoneOverride = phoneOverride,
                    expiryOverride = expiryOverride
                )
                showToast("Order #${order.id.takeLast(6)} approved")
                loadAllAdminData(isManualRefresh = true)
            } catch (e: Exception) {
                showToast("Approve failed: ${e.message}")
            }
        }
    }

    fun declineOrder(order: OrderRecord) {
        viewModelScope.launch {
            try {
                val adminName = _uiState.value.currentAdmin?.effectiveName ?: "Android Admin"
                repo.updateOrderStatusOnUser(order.userId, order.id, "declined", adminName)
                showToast("Order #${order.id.takeLast(6)} declined")
                loadAllAdminData(isManualRefresh = true)
            } catch (e: Exception) {
                showToast("Decline failed: ${e.message}")
            }
        }
    }

    fun editOrder(
        order: OrderRecord,
        amount: Double,
        trxId: String?,
        senderBank: String?,
        accountTitle: String?,
        accountLast4: String?,
        paymentDateTime: String?,
        months: Int,
        status: String
    ) {
        viewModelScope.launch {
            try {
                repo.updateOrderEditedOnUser(
                    userId = order.userId,
                    orderId = order.id,
                    amount = amount,
                    trxId = trxId,
                    senderBank = senderBank,
                    accountTitle = accountTitle,
                    accountNumberLast4 = accountLast4,
                    paymentDateTime = paymentDateTime,
                    months = months,
                    status = status
                )
                showToast("Order updated")
                loadAllAdminData(isManualRefresh = true)
            } catch (e: Exception) {
                showToast("Edit failed: ${e.message}")
            }
        }
    }

    fun deleteOrder(order: OrderRecord) {
        viewModelScope.launch {
            try {
                repo.deleteOrderOnUser(order.userId, order.id)
                showToast("Order deleted")
                loadAllAdminData(isManualRefresh = true)
            } catch (e: Exception) {
                showToast("Delete failed: ${e.message}")
            }
        }
    }

    fun verifyOrderWithAi(order: OrderRecord) {
        viewModelScope.launch {
            showToast("Running Gemini AI verification...")
            ApiClient.verifyOrderWithAi(order.userId, order.id).onSuccess { json ->
                val verified = json.optBoolean("verified", false) || json.optBoolean("approved", false)
                val reason = json.optString("reason").ifBlank { json.optString("message") }
                showToast(if (verified) "AI Approved: $reason" else "AI Result: $reason")
                loadAllAdminData(isManualRefresh = true)
            }.onFailure {
                showToast("AI Verification error: ${it.message}")
            }
        }
    }

    fun refreshGmailStatus() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingGmail = true) }
            ApiClient.getGmailStatus().onSuccess { st ->
                _uiState.update { it.copy(isCheckingGmail = false, gmailStatus = st) }
            }.onFailure { err ->
                _uiState.update { it.copy(isCheckingGmail = false) }
                showToast("Gmail status error: ${err.message}")
            }
        }
    }

    fun testBankEmailSearch(paymentDateTime: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingBankSearch = true) }
            ApiClient.testBankSearch(paymentDateTime).onSuccess { list ->
                _uiState.update { it.copy(isTestingBankSearch = false, bankEmailsPreview = list) }
                showToast("Found ${list.size} matching bank email(s)")
            }.onFailure { err ->
                _uiState.update { it.copy(isTestingBankSearch = false) }
                showToast("Bank search failed: ${err.message}")
            }
        }
    }

    fun syncGmailTokenManual(token: String, email: String?) {
        if (token.isBlank()) return
        viewModelScope.launch {
            ApiClient.syncGmailToken(token, email).onSuccess { json ->
                showToast(json.optString("message").ifBlank { "Gmail token synced!" })
                refreshGmailStatus()
            }.onFailure { err ->
                showToast("Gmail sync failed: ${err.message}")
            }
        }
    }

    fun disconnectGmail() {
        viewModelScope.launch {
            ApiClient.disconnectGmail().onSuccess {
                showToast("Gmail disconnected")
                refreshGmailStatus()
            }.onFailure { showToast("Disconnect failed: ${it.message}") }
        }
    }

    fun exchangeGmailOauthCode(code: String, redirectUri: String?) {
        if (code.isBlank()) return
        viewModelScope.launch {
            ApiClient.exchangeOauthCode(code, redirectUri).onSuccess { json ->
                showToast(json.optString("message").ifBlank { "OAuth code exchanged" })
                refreshGmailStatus()
            }.onFailure { showToast("OAuth exchange failed: ${it.message}") }
        }
    }

    // ==================== CONTENT, MASTER FETCH, BATCH, UPGRADES & SHARE ====================

    fun saveDomainSettings(domains: DomainSettings) {
        viewModelScope.launch {
            runCatching { repo.saveDomainSettings(domains) }
                .onSuccess {
                    _uiState.update { it.copy(domainSettings = domains) }
                    showToast("Scraper domains saved")
                }
                .onFailure { showToast("Save domains failed: ${it.message}") }
        }
    }

    fun updateBatchMediaPrefs(prefs: BatchMediaPreferences) {
        _uiState.update { it.copy(batchMediaPrefs = prefs) }
    }

    fun saveContent(item: ContentItem, notifyUsers: Boolean = false, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                val maxOrder = _uiState.value.contentList.maxOfOrNull { it.order } ?: 0
                val admin = _uiState.value.currentAdmin
                val computed = ChunkCodec.computeUnifiedSaveState(item, maxOrder).let {
                    if (it.addedBy.isNullOrBlank() && admin != null) {
                        it.copy(addedBy = admin.uid, addedByRole = admin.role, addedByName = admin.effectiveName)
                    } else it
                }
                val saved = repo.saveContentItem(computed)
                _uiState.update { state ->
                    val exists = state.contentList.any { it.id == saved.id }
                    val updated = if (exists) {
                        state.contentList.map { if (it.id == saved.id) saved else it }
                    } else {
                        listOf(saved) + state.contentList
                    }
                    state.copy(contentList = updated.sortedWith(compareByDescending<ContentItem> { it.order }.thenByDescending { it.createdAt }))
                }
                if (notifyUsers && saved.status == "published") {
                    sendContentPushAlert(saved)
                }
                showToast("${saved.title} saved to Firestore")
                onDone()
            } catch (e: Exception) {
                showToast("Save content error: ${e.message}")
            }
        }
    }

    fun bulkUpdateContentStatus(ids: Set<String>, newStatus: String) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            try {
                val targets = _uiState.value.contentList.filter { ids.contains(it.id) }.map { it.copy(status = newStatus) }
                val saved = repo.saveContentItemsBatch(targets)
                val map = saved.associateBy { it.id }
                _uiState.update { st ->
                    st.copy(contentList = st.contentList.map { map[it.id] ?: it })
                }
                showToast("Updated ${saved.size} item(s) to $newStatus")
            } catch (e: Exception) {
                showToast("Bulk update failed: ${e.message}")
            }
        }
    }

    fun bulkDeleteContent(ids: Set<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            try {
                val targets = _uiState.value.contentList.filter { ids.contains(it.id) }
                targets.forEach { repo.deleteContentItem(it) }
                _uiState.update { st -> st.copy(contentList = st.contentList.filterNot { ids.contains(it.id) }) }
                showToast("Deleted ${targets.size} item(s)")
            } catch (e: Exception) {
                showToast("Bulk delete failed: ${e.message}")
            }
        }
    }

    fun saveAdjustedContentOrders(reordered: List<ContentItem>) {
        viewModelScope.launch {
            try {
                val total = reordered.size
                val updatedItems = reordered.mapIndexed { idx, c -> c.copy(order = total - idx) }
                val saved = repo.saveContentItemsBatch(updatedItems)
                val map = saved.associateBy { it.id }
                _uiState.update { st ->
                    val nextList = st.contentList.map { map[it.id] ?: it }
                        .sortedWith(compareByDescending<ContentItem> { it.order }.thenByDescending { it.createdAt })
                    st.copy(contentList = nextList)
                }
                showToast("Saved display order for ${saved.size} item(s)")
            } catch (e: Exception) {
                showToast("Save order failed: ${e.message}")
            }
        }
    }

    fun mergeSpecificDuplicate(content: ContentItem) {
        val key = ChunkCodec.getDuplicateKey(content)
        val siblings = _uiState.value.contentList.filter { ChunkCodec.getDuplicateKey(it) == key }
        if (siblings.size < 2) {
            showToast("No duplicate entries found for '${content.title}'")
            return
        }
        mergeContents(siblings.map { it.id }.toSet())
    }

    fun updateQuickQuality(content: ContentItem, qualityId: String?) {
        val updated = content.copy(qualityId = qualityId?.takeIf { it.isNotBlank() })
        saveContent(updated)
    }

    fun mergeContents(selectedIds: Set<String>, overrideTitle: String? = null, overrideYear: Int? = null) {
        val candidates = _uiState.value.contentList.filter { selectedIds.contains(it.id) }
        if (candidates.size < 2) {
            showToast("Select at least 2 items to merge")
            return
        }
        viewModelScope.launch {
            try {
                val sorted = candidates.sortedBy { it.createdAt.ifBlank { "9999" } }
                val primary = sorted.first()
                val others = sorted.drop(1)
                val mergedStatus = if (candidates.any { it.status == "published" }) "published"
                else if (candidates.any { it.status == "selected_content" }) "selected_content" else primary.status

                val mergedMovieLinks = (primary.movieLinks + others.flatMap { it.movieLinks })
                    .distinctBy { ChunkCodec.normalizeUrl(it.url) }
                val seasonsByNum = linkedMapOf<Int, Season>()
                (primary.seasons + others.flatMap { it.seasons }).forEach { s ->
                    val existing = seasonsByNum[s.seasonNumber]
                    if (existing == null) {
                        seasonsByNum[s.seasonNumber] = s
                    } else {
                        val epsMap = linkedMapOf<Int, com.moviznow.admin.data.model.Episode>()
                        (existing.episodes + s.episodes).forEach { ep ->
                            val curEp = epsMap[ep.episodeNumber]
                            if (curEp == null) epsMap[ep.episodeNumber] = ep
                            else epsMap[ep.episodeNumber] = curEp.copy(
                                links = (curEp.links + ep.links).distinctBy { ChunkCodec.normalizeUrl(it.url) }
                            )
                        }
                        seasonsByNum[s.seasonNumber] = existing.copy(
                            zipLinks = (existing.zipLinks + s.zipLinks).distinctBy { ChunkCodec.normalizeUrl(it.url) },
                            mkvLinks = (existing.mkvLinks + s.mkvLinks).distinctBy { ChunkCodec.normalizeUrl(it.url) },
                            episodes = epsMap.values.sortedBy { it.episodeNumber }
                        )
                    }
                }
                val mergedItem = primary.copy(
                    title = overrideTitle?.takeIf { it.isNotBlank() } ?: primary.title,
                    year = overrideYear ?: primary.year,
                    status = mergedStatus,
                    secondTitle = primary.secondTitle ?: others.firstNotNullOfOrNull { it.secondTitle },
                    description = primary.description.ifBlank { others.firstNotNullOfOrNull { o -> o.description.ifBlank { null } }.orEmpty() },
                    posterUrl = primary.posterUrl.ifBlank { others.firstNotNullOfOrNull { o -> o.posterUrl.ifBlank { null } }.orEmpty() },
                    backdropUrl = primary.backdropUrl ?: others.firstNotNullOfOrNull { it.backdropUrl },
                    trailerUrl = primary.trailerUrl.ifBlank { others.firstNotNullOfOrNull { o -> o.trailerUrl.ifBlank { null } }.orEmpty() },
                    trailers = (primary.trailers + others.flatMap { it.trailers }).distinctBy { it.url },
                    genreIds = (primary.genreIds + others.flatMap { it.genreIds }).distinct(),
                    languageIds = (primary.languageIds + others.flatMap { it.languageIds }).distinct(),
                    cast = (primary.cast + others.flatMap { it.cast }).distinct(),
                    qualityId = primary.qualityId ?: others.firstNotNullOfOrNull { it.qualityId },
                    imdbLink = primary.imdbLink ?: others.firstNotNullOfOrNull { it.imdbLink },
                    imdbRating = primary.imdbRating ?: others.firstNotNullOfOrNull { it.imdbRating },
                    ottPlatform = primary.ottPlatform ?: others.firstNotNullOfOrNull { it.ottPlatform },
                    movieLinks = mergedMovieLinks,
                    seasons = seasonsByNum.values.sortedBy { it.seasonNumber }
                )
                val maxOrder = _uiState.value.contentList.maxOfOrNull { it.order } ?: 0
                val saved = repo.saveContentItem(ChunkCodec.computeUnifiedSaveState(mergedItem, maxOrder))
                others.forEach { repo.deleteContentItem(it) }
                val removedIds = others.map { it.id }.toSet()
                _uiState.update { st ->
                    st.copy(contentList = st.contentList.filterNot { removedIds.contains(it.id) }.map { if (it.id == saved.id) saved else it })
                }
                showToast("Merged ${candidates.size} items into '${saved.title}'")
            } catch (e: Exception) {
                showToast("Merge failed: ${e.message}")
            }
        }
    }

    fun addContentToCollection(contentId: String, collectionTitle: String) {
        viewModelScope.launch {
            try {
                val col = _uiState.value.collections.find { it.title.equals(collectionTitle, true) }
                if (col == null) {
                    val created = AppCollection(
                        id = "col_${System.currentTimeMillis()}",
                        title = collectionTitle,
                        contentIds = listOf(contentId),
                        order = _uiState.value.collections.size + 1,
                        createdAt = ChunkCodec.getNowUtcIso()
                    )
                    repo.saveCollection(created)
                } else if (!col.contentIds.contains(contentId)) {
                    repo.saveCollection(col.copy(contentIds = listOf(contentId) + col.contentIds))
                }
                _uiState.update { it.copy(collections = repo.fetchCollections()) }
                showToast("Added to '$collectionTitle'")
            } catch (e: Exception) {
                showToast("Collection add failed: ${e.message}")
            }
        }
    }

    fun searchTmdb(query: String, type: String = "multi") {
        if (query.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingTmdb = true) }
            ApiClient.searchTmdb(query, type).onSuccess { list ->
                _uiState.update { it.copy(isSearchingTmdb = false, tmdbResults = list) }
            }.onFailure { err ->
                _uiState.update { it.copy(isSearchingTmdb = false) }
                showToast("TMDB search error: ${err.message}")
            }
        }
    }

    fun clearTmdbResults() {
        _uiState.update { it.copy(tmdbResults = emptyList()) }
    }

    fun masterFetchTmdbDetails(tmdbId: Int, type: String, onDone: (TmdbSearchResult, List<Season>) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingTmdb = true) }
            val detailRes = ApiClient.getTmdbFullDetails(tmdbId, type)
            detailRes.onSuccess { details ->
                var finalDetails = details
                if (finalDetails.trailerUrl.isNullOrBlank()) {
                    val kc = ApiClient.fetchKinocheckTrailer(tmdbId, type)
                    if (kc != null) {
                        finalDetails = finalDetails.copy(trailerUrl = kc.first, trailerTitle = kc.second)
                    }
                }
                val seasons = if (finalDetails.type == "series") {
                    ApiClient.getTmdbTvSeasons(tmdbId).getOrDefault(emptyList())
                } else emptyList()
                _uiState.update { it.copy(isSearchingTmdb = false) }
                onDone(finalDetails, seasons)
            }.onFailure { err ->
                _uiState.update { it.copy(isSearchingTmdb = false) }
                showToast("Master Fetch failed: ${err.message}")
            }
        }
    }

    fun masterFetchByImdb(imdbUrlOrId: String, onDone: (TmdbSearchResult, List<Season>) -> Unit) {
        if (imdbUrlOrId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingTmdb = true) }
            ApiClient.findTmdbByImdb(imdbUrlOrId).onSuccess { found ->
                masterFetchTmdbDetails(found.id, found.type, onDone)
            }.onFailure { err ->
                _uiState.update { it.copy(isSearchingTmdb = false) }
                showToast("IMDb lookup failed: ${err.message}")
            }
        }
    }

    fun findYoutubeTrailer(title: String, onResult: (String, String?) -> Unit) {
        if (title.isBlank()) return
        viewModelScope.launch {
            ApiClient.searchYoutube("$title official trailer").onSuccess { json ->
                val url = json.optString("url")
                val vTitle = json.optString("title").takeIf { it.isNotBlank() }
                if (url.isNotBlank()) {
                    onResult(url, vTitle)
                    showToast("Found trailer: ${vTitle ?: url}")
                }
            }.onFailure { err ->
                showToast("YouTube lookup failed: ${err.message}")
            }
        }
    }

    fun findYoutubeTrailer(title: String, onResult: (String) -> Unit) = findYoutubeTrailer(title) { url, _ -> onResult(url) }

    fun fetchImdbDetails(imdbUrlOrId: String, onResult: (title: String?, overview: String?, runtime: String?, genres: List<String>) -> Unit) {
        if (imdbUrlOrId.isBlank()) return
        viewModelScope.launch {
            ApiClient.fetchImdb(imdbUrlOrId).onSuccess { json ->
                val name = json.optString("name").takeIf { it.isNotBlank() }
                val summary = json.optString("summary").replace(Regex("<[^>]*>"), "").trim().takeIf { it.isNotBlank() }
                val runtimeInt = json.optInt("averageRuntime", json.optInt("runtime", 0))
                val runtimeStr = if (runtimeInt > 0) "${runtimeInt} min" else null
                val genresArr = json.optJSONArray("genres")
                val gList = (0 until (genresArr?.length() ?: 0)).mapNotNull { genresArr?.optString(it)?.takeIf { s -> s.isNotBlank() } }
                onResult(name, summary, runtimeStr, gList)
                showToast("IMDb metadata loaded")
            }.onFailure { err -> showToast("IMDb fetch failed: ${err.message}") }
        }
    }

    fun detectLinkMetadataOnBlur(url: String, onDetected: (LinkCheckResult) -> Unit) {
        if (url.isBlank()) return
        viewModelScope.launch {
            ApiClient.checkLinkHealth(url, force = false).onSuccess { onDetected(it) }
        }
    }

    fun shortenLinkTinyUrl(url: String, onResult: (String) -> Unit) {
        if (url.isBlank()) return
        viewModelScope.launch {
            ApiClient.shortenTinyUrl(url).onSuccess { short ->
                onResult(short)
                showToast("Shortened with TinyURL")
            }.onFailure { err -> showToast("TinyURL failed: ${err.message}") }
        }
    }

    fun extractLinksFromSourceUrl(url: String) {
        if (url.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExtractingLinks = true, extractedLinks = emptyList()) }
            val trimmed = url.trim()
            if (trimmed.contains("mdrive", true) || trimmed.contains("mdrvie", true)) {
                ApiClient.extractMDrive(trimmed).onSuccess { list ->
                    _uiState.update { it.copy(isExtractingLinks = false, extractedLinks = list) }
                    if (list.isEmpty()) showToast("No HubCloud links found on page")
                }.onFailure { err ->
                    _uiState.update { it.copy(isExtractingLinks = false) }
                    showToast("MDrive extract failed: ${err.message}")
                }
            } else {
                ApiClient.extractHubCloud(trimmed, force = true).onSuccess { json ->
                    val directUrl = json.optString("url").ifBlank { trimmed }
                    val title = json.optString("title").ifBlank { json.optString("original_title") }.ifBlank { "Extracted File" }
                    val size = json.optString("size")
                    val unit = json.optString("unit").ifBlank { "MB" }
                    _uiState.update {
                        it.copy(isExtractingLinks = false, extractedLinks = listOf(ExtractedLinkCandidate(title, directUrl, size, unit)))
                    }
                }.onFailure { err ->
                    _uiState.update { it.copy(isExtractingLinks = false) }
                    showToast("Extract failed: ${err.message}")
                }
            }
        }
    }

    fun clearExtractedLinks() {
        _uiState.update { it.copy(extractedLinks = emptyList()) }
    }

    // ==================== BATCH FETCH MISSING MEDIA & LINKS ====================

    fun batchFetchMissingMedia(items: List<ContentItem>) {
        if (items.isEmpty() || _uiState.value.isBatchFetching) return
        val prefs = _uiState.value.batchMediaPrefs
        viewModelScope.launch {
            val initStatuses = items.associate { it.id to "Pending" }
            _uiState.update { it.copy(isBatchFetching = true, batchFetchProgress = 0 to items.size, batchFetchStatusMap = initStatuses) }
            val genresMap = _uiState.value.genres.associateBy { it.name.lowercase(Locale.US) }
            val langsMap = _uiState.value.languages.associateBy { it.name.lowercase(Locale.US) }
            val updatedList = mutableListOf<ContentItem>()
            items.forEachIndexed { idx, item ->
                _uiState.update { st ->
                    st.copy(
                        batchFetchProgress = (idx + 1) to items.size,
                        batchFetchStatusMap = st.batchFetchStatusMap + (item.id to "Processing")
                    )
                }
                val res = ApiClient.searchTmdb(item.title, if (item.type == "series") "tv" else "movie").getOrNull()
                val match = res?.firstOrNull { it.year == item.year } ?: res?.firstOrNull()
                if (match != null) {
                    val details = ApiClient.getTmdbFullDetails(match.id, item.type).getOrNull() ?: match
                    val matchedGenres = details.genres.mapNotNull { genresMap[it.lowercase(Locale.US)]?.id }
                    val matchedLangs = details.languages.mapNotNull { langsMap[it.lowercase(Locale.US)]?.id }
                    val fetchedSeasons = if (prefs.fetchSeasons && item.type == "series") {
                        ApiClient.getTmdbTvSeasons(match.id).getOrDefault(emptyList())
                    } else emptyList()
                    val mergedSeasons = if (fetchedSeasons.isNotEmpty()) {
                        val existingByNum = item.seasons.associateBy { it.seasonNumber }
                        val allNums = (existingByNum.keys + fetchedSeasons.map { it.seasonNumber }).distinct().sorted()
                        allNums.mapNotNull { sn ->
                            val ex = existingByNum[sn]
                            val ft = fetchedSeasons.find { it.seasonNumber == sn }
                            when {
                                ex != null && ft != null -> {
                                    val exEps = ex.episodes.associateBy { it.episodeNumber }
                                    val combinedEps = if (prefs.addUpcomingEpisodes) {
                                        (ex.episodes + ft.episodes.filter { !exEps.containsKey(it.episodeNumber) }).sortedBy { it.episodeNumber }
                                    } else ex.episodes
                                    ex.copy(
                                        year = ex.year ?: ft.year,
                                        airDate = if (prefs.airDates && ex.airDate.isBlank()) ft.airDate else ex.airDate,
                                        episodes = combinedEps
                                    )
                                }
                                ex != null -> ex
                                prefs.addUpcomingEpisodes && ft != null -> ft
                                else -> null
                            }
                        }
                    } else item.seasons

                    val nextItem = item.copy(
                        title = if (prefs.fetchTitle && details.title.isNotBlank()) details.title else item.title,
                        year = if (prefs.fetchYear && item.year <= 0) details.year else item.year,
                        posterUrl = if (prefs.fetchPoster && item.posterUrl.isBlank()) details.posterUrl else item.posterUrl,
                        backdropUrl = if (prefs.fetchBackdrop && item.backdropUrl.isNullOrBlank()) details.backdropUrl else item.backdropUrl,
                        description = if (prefs.fetchDescription && item.description.isBlank()) details.overview else item.description,
                        trailerUrl = if (prefs.fetchTrailer && item.trailerUrl.isBlank()) (details.trailerUrl ?: item.trailerUrl) else item.trailerUrl,
                        trailerTitle = if (prefs.fetchTrailer && item.trailerTitle.isNullOrBlank()) details.trailerTitle else item.trailerTitle,
                        imdbLink = if (prefs.fetchImdbLink && item.imdbLink.isNullOrBlank() && !details.imdbId.isNullOrBlank()) "https://www.imdb.com/title/${details.imdbId}/" else item.imdbLink,
                        imdbRating = if (prefs.fetchImdbRating && item.imdbRating.isNullOrBlank()) details.voteAverage else item.imdbRating,
                        runtime = if (prefs.fetchRuntime && item.runtime.isNullOrBlank()) details.runtime else item.runtime,
                        country = if (prefs.fetchCountry && item.country.isNullOrBlank()) details.country else item.country,
                        releaseDate = if (prefs.fetchReleaseDate && item.releaseDate.isNullOrBlank()) details.releaseDate else item.releaseDate,
                        ottPlatform = if (prefs.fetchOttPlatform && item.ottPlatform.isNullOrBlank()) details.ottPlatform else item.ottPlatform,
                        cast = if (prefs.fetchCast && item.cast.isEmpty() && details.cast.isNotEmpty()) details.cast else item.cast,
                        genreIds = if (prefs.fetchGenres && item.genreIds.isEmpty() && matchedGenres.isNotEmpty()) matchedGenres else item.genreIds,
                        languageIds = if (prefs.fetchLanguages && item.languageIds.isEmpty() && matchedLangs.isNotEmpty()) matchedLangs else item.languageIds,
                        seasons = mergedSeasons
                    )
                    val savedOk = runCatching { repo.saveContentItem(nextItem) }.getOrNull()
                    if (savedOk != null) {
                        updatedList.add(savedOk)
                        _uiState.update { st -> st.copy(batchFetchStatusMap = st.batchFetchStatusMap + (item.id to "Updated")) }
                    } else {
                        _uiState.update { st -> st.copy(batchFetchStatusMap = st.batchFetchStatusMap + (item.id to "Failed")) }
                    }
                } else {
                    _uiState.update { st -> st.copy(batchFetchStatusMap = st.batchFetchStatusMap + (item.id to "Failed")) }
                }
            }
            val map = updatedList.associateBy { it.id }
            _uiState.update { st ->
                st.copy(
                    isBatchFetching = false,
                    batchFetchProgress = null,
                    contentList = st.contentList.map { map[it.id] ?: it }
                )
            }
            showToast("Batch updated ${updatedList.size} item(s)")
        }
    }

    // ==================== QUALITY UPGRADE ALERTS ====================

    fun scanQualityUpgrades(scanAllContent: Boolean = false) {
        val candidates = _uiState.value.contentList.filter { item ->
            if (item.type != "movie") return@filter false
            if (scanAllContent) return@filter true
            val text = item.movieLinks.joinToString(" ") { "${it.name} ${it.url}" }.lowercase(Locale.US)
            val isLowPrint = Regex("""\b(cam|camrip|hdcam|predvd|pre-dvd|telesync|hdts|480p)\b""").containsMatchIn(text) &&
                !Regex("""\b(1080p|2160p|4k|web-dl|bluray)\b""").containsMatchIn(text)
            item.movieLinks.isEmpty() || isLowPrint
        }.take(if (scanAllContent) 40 else 25)
        if (candidates.isEmpty()) {
            showToast("No CAM / low-quality items found in catalog")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningUpgrades = true, upgradeCandidates = emptyList()) }
            val found = mutableListOf<UpgradeCandidate>()
            for (c in candidates) {
                val wf = executeWaterfallSearchInternal(c.title, c.year, "movie", stopAfterFound = true)
                if (wf.links.isNotEmpty() && wf.hasHdVersion) {
                    val qSummary = listOfNotNull(
                        if (wf.has480p) "480p" else null,
                        if (wf.has720p) "720p" else null,
                        if (wf.has1080p) "1080p" else null,
                        if (wf.has2160p) "4K" else null
                    ).joinToString(" • ")
                    found.add(
                        UpgradeCandidate(
                            content = c,
                            currentMaxQuality = if (c.movieLinks.isEmpty()) "Missing" else "CAM / SD",
                            currentLinksCount = c.movieLinks.size,
                            newLinks = wf.links,
                            newProvider = wf.providerUsed,
                            newQualitySummary = qSummary,
                            detectedLanguages = wf.detectedLanguages,
                            printQuality = wf.printQuality,
                            subtitles = wf.subtitles,
                            sampleUrl = wf.sampleUrl
                        )
                    )
                }
            }
            _uiState.update { it.copy(isScanningUpgrades = false, upgradeCandidates = found) }
            showToast("Found ${found.size} HD upgrade(s)")
        }
    }

    fun rescanSingleUpgradeCandidate(item: ContentItem) {
        viewModelScope.launch {
            showToast("Re-scanning ${item.title}...")
            val wf = executeWaterfallSearchInternal(item.title, item.year, "movie", stopAfterFound = false)
            if (wf.links.isNotEmpty()) {
                val qSummary = listOfNotNull(
                    if (wf.has480p) "480p" else null,
                    if (wf.has720p) "720p" else null,
                    if (wf.has1080p) "1080p" else null,
                    if (wf.has2160p) "4K" else null
                ).joinToString(" • ")
                val newCand = UpgradeCandidate(
                    content = item,
                    currentMaxQuality = if (item.movieLinks.isEmpty()) "Missing" else "CAM / SD",
                    currentLinksCount = item.movieLinks.size,
                    newLinks = wf.links,
                    newProvider = wf.providerUsed,
                    newQualitySummary = qSummary.ifBlank { "HD Found" },
                    detectedLanguages = wf.detectedLanguages,
                    printQuality = wf.printQuality,
                    subtitles = wf.subtitles,
                    sampleUrl = wf.sampleUrl
                )
                _uiState.update { st ->
                    val exists = st.upgradeCandidates.any { it.content.id == item.id }
                    st.copy(
                        upgradeCandidates = if (exists) st.upgradeCandidates.map { if (it.content.id == item.id) newCand else it }
                        else listOf(newCand) + st.upgradeCandidates
                    )
                }
                showToast("Updated links for ${item.title} (${wf.providerUsed})")
            } else {
                showToast("No newer HD links found for ${item.title}")
            }
        }
    }

    fun toggleUpgradeCandidateSelection(contentId: String) {
        _uiState.update { st ->
            st.copy(
                upgradeCandidates = st.upgradeCandidates.map {
                    if (it.content.id == contentId) it.copy(selected = !it.selected) else it
                }
            )
        }
    }

    fun applySelectedUpgrades() {
        val selected = _uiState.value.upgradeCandidates.filter { it.selected }
        if (selected.isEmpty()) return
        viewModelScope.launch {
            val savedItems = mutableListOf<ContentItem>()
            for (cand in selected) {
                val hdQual = _uiState.value.qualities.firstOrNull {
                    it.name.contains("WEB-DL", true) || it.name.contains("HD", true)
                }
                val updated = cand.content.copy(
                    movieLinks = cand.newLinks,
                    qualityId = hdQual?.id ?: cand.content.qualityId,
                    subtitles = cand.subtitles || cand.content.subtitles,
                    sampleUrl = cand.sampleUrl ?: cand.content.sampleUrl,
                    isUpcoming = false
                )
                runCatching { repo.saveContentItem(updated) }.onSuccess { savedItems.add(it) }
            }
            val map = savedItems.associateBy { it.id }
            val upgradedIds = savedItems.map { it.id }.toSet()
            _uiState.update { st ->
                st.copy(
                    contentList = st.contentList.map { map[it.id] ?: it },
                    upgradeCandidates = st.upgradeCandidates.filterNot { upgradedIds.contains(it.content.id) }
                )
            }
            showToast("Upgraded ${savedItems.size} item(s) to HD")
        }
    }

    fun addCandidateAsNewContent(cand: UpgradeCandidate) {
        viewModelScope.launch {
            val hdQual = _uiState.value.qualities.firstOrNull {
                it.name.contains("WEB-DL", true) || it.name.contains("HD", true)
            }
            val maxOrder = (_uiState.value.contentList.maxOfOrNull { it.order } ?: 0) + 1
            val admin = _uiState.value.currentAdmin
            val copyItem = ChunkCodec.computeUnifiedSaveState(
                cand.content.copy(
                    id = "",
                    chunkId = null,
                    createdAt = "",
                    updatedAt = "",
                    order = maxOrder,
                    movieLinks = cand.newLinks,
                    qualityId = hdQual?.id ?: cand.content.qualityId,
                    subtitles = cand.subtitles || cand.content.subtitles,
                    sampleUrl = cand.sampleUrl ?: cand.content.sampleUrl,
                    isUpcoming = false,
                    addedBy = admin?.uid,
                    addedByRole = admin?.role,
                    addedByName = admin?.effectiveName
                ),
                maxOrder
            )
            runCatching { repo.saveContentItem(copyItem) }.onSuccess { saved ->
                _uiState.update { st ->
                    st.copy(
                        contentList = listOf(saved) + st.contentList,
                        upgradeCandidates = st.upgradeCandidates.filterNot { it.content.id == cand.content.id }
                    )
                }
                showToast("Added '${saved.title}' as new HD entry")
            }.onFailure { showToast("Add as new failed: ${it.message}") }
        }
    }

    fun addAllSelectedCandidatesAsNew() {
        val selected = _uiState.value.upgradeCandidates.filter { it.selected }
        if (selected.isEmpty()) return
        viewModelScope.launch {
            var maxOrder = _uiState.value.contentList.maxOfOrNull { it.order } ?: 0
            val hdQual = _uiState.value.qualities.firstOrNull {
                it.name.contains("WEB-DL", true) || it.name.contains("HD", true)
            }
            val admin = _uiState.value.currentAdmin
            val toSave = selected.map { cand ->
                maxOrder++
                ChunkCodec.computeUnifiedSaveState(
                    cand.content.copy(
                        id = "",
                        chunkId = null,
                        createdAt = "",
                        updatedAt = "",
                        order = maxOrder,
                        movieLinks = cand.newLinks,
                        qualityId = hdQual?.id ?: cand.content.qualityId,
                        subtitles = cand.subtitles || cand.content.subtitles,
                        sampleUrl = cand.sampleUrl ?: cand.content.sampleUrl,
                        isUpcoming = false,
                        addedBy = admin?.uid,
                        addedByRole = admin?.role,
                        addedByName = admin?.effectiveName
                    ),
                    maxOrder
                )
            }
            runCatching { repo.saveContentItemsBatch(toSave) }.onSuccess { saved ->
                val doneIds = selected.map { it.content.id }.toSet()
                _uiState.update { st ->
                    st.copy(
                        contentList = saved + st.contentList,
                        upgradeCandidates = st.upgradeCandidates.filterNot { doneIds.contains(it.content.id) }
                    )
                }
                showToast("Added ${saved.size} HD items as new content")
            }.onFailure { showToast("Bulk add failed: ${it.message}") }
        }
    }

    // ==================== CONTENT SHARE, EMAIL, PUSH & GITHUB EXPORT ====================

    fun prepareContentShare(
        content: ContentItem,
        seasonNumber: Int? = null,
        onReady: (List<Pair<String, String>>) -> Unit
    ) {
        viewModelScope.launch {
            showToast("Extracting & shortening share links...")
            val rawLinks = when {
                content.type == "movie" -> content.movieLinks
                seasonNumber != null -> {
                    val s = content.seasons.find { it.seasonNumber == seasonNumber }
                    (s?.zipLinks.orEmpty() + s?.mkvLinks.orEmpty() + s?.episodes?.flatMap { it.links }.orEmpty()).take(8)
                }
                else -> content.seasons.flatMap { it.zipLinks + it.mkvLinks }.take(6)
            }
            val out = mutableListOf<Pair<String, String>>()
            for (lnk in rawLinks) {
                if (lnk.url.isBlank()) continue
                val direct = ApiClient.extractHubCloudDirectLink(lnk.url).getOrNull()?.optString("url")
                    ?.takeIf { it.startsWith("http") } ?: lnk.url
                val tiny = ApiClient.shortenTinyUrl(direct).getOrNull() ?: direct
                val label = listOfNotNull(lnk.name.ifBlank { null }, if (lnk.size.isNotBlank()) "${lnk.size} ${lnk.unit}" else null)
                    .joinToString(" ")
                    .ifBlank { "Download Link" }
                out.add(label to tiny)
            }
            onReady(out)
        }
    }

    fun prepareContentShareMultiSeason(
        content: ContentItem,
        selectedSeasons: Set<Int>,
        whatsappMode: Boolean,
        onReady: (String, Map<String, String>) -> Unit
    ) {
        viewModelScope.launch {
            showToast("Preparing & shortening share links...")
            val urlMap = mutableMapOf<String, String>()
            val rawUrls = when {
                content.type == "movie" -> content.movieLinks.map { it.url }
                else -> {
                    val seasons = content.seasons.filter { selectedSeasons.isEmpty() || selectedSeasons.contains(it.seasonNumber) }
                    seasons.flatMap { s ->
                        s.zipLinks.map { it.url } + s.mkvLinks.map { it.url } + s.episodes.flatMap { ep -> ep.links.map { it.url } }
                    }.take(16)
                }
            }.filter { it.isNotBlank() }.distinct()

            for (raw in rawUrls) {
                val direct = ApiClient.extractHubCloudDirectLink(raw).getOrNull()?.optString("url")
                    ?.takeIf { it.startsWith("http") } ?: raw
                val tiny = ApiClient.shortenTinyUrl(direct).getOrNull() ?: direct
                urlMap[raw] = tiny
            }

            val qName = _uiState.value.qualities.find { it.id == content.qualityId }?.name
            val langs = _uiState.value.languages.filter { content.languageIds.contains(it.id) }.map { it.name }
            val genres = _uiState.value.genres.filter { content.genreIds.contains(it.id) }.map { it.name }
            val pairList = if (content.type == "movie") {
                content.movieLinks.filter { it.url.isNotBlank() }.map { l ->
                    val label = listOfNotNull(l.name.ifBlank { null }, if (l.size.isNotBlank()) "${l.size} ${l.unit}" else null)
                        .joinToString(" ").ifBlank { "Download Link" }
                    label to (urlMap[l.url] ?: l.url)
                }
            } else emptyList()

            val msg = ChunkCodec.formatShareMessage(
                item = content,
                shortenedLinks = pairList,
                qualityName = qName,
                languageNames = langs,
                genreNames = genres,
                whatsappMode = whatsappMode,
                selectedSeasonNumbers = selectedSeasons,
                shortenedUrlMap = urlMap
            )
            onReady(msg, urlMap)
        }
    }

    fun sendContentPushAlert(content: ContentItem) {
        viewModelScope.launch {
            ApiClient.sendNotification(
                title = "New Release: ${content.title}",
                body = "Now streaming on MovizNow (${content.year}). Tap to watch or download!",
                targetAudience = "all",
                targetUserIds = emptyList(),
                posterUrl = content.posterUrl.ifBlank { null },
                contentId = content.id,
                contentType = content.type
            ).onSuccess {
                showToast("Push notification sent for ${content.title}")
            }.onFailure { showToast("Push failed: ${it.message}") }
        }
    }

    fun sendContentEmailAlertTo50(content: ContentItem) {
        sendContentEmailAlertCustom(content, customDescription = null, allSubscribers = false)
    }

    fun sendContentEmailAlertCustom(
        content: ContentItem,
        customDescription: String? = null,
        allSubscribers: Boolean = false
    ) {
        viewModelScope.launch {
            var description = customDescription?.takeIf { it.isNotBlank() } ?: content.description
            if (description.isBlank()) {
                val match = ApiClient.searchTmdb(content.title, if (content.type == "series") "tv" else "movie")
                    .getOrNull()?.firstOrNull()
                if (match != null && match.overview.isNotBlank()) description = match.overview
            }
            val eligible = _uiState.value.users.filter {
                it.email.isNotBlank() &&
                    !it.email.endsWith("@moviznow.com") &&
                    it.emailNotificationsEnabled &&
                    !it.emailNotificationsDisabled &&
                    !it.isEmailUnsubscribed &&
                    it.status != "deleted"
            }
            val recipients = if (allSubscribers) eligible else eligible.sortedBy { it.lastActive ?: "" }.take(50)
            if (recipients.isEmpty()) {
                showToast("No eligible email subscribers found")
                return@launch
            }
            val qualName = _uiState.value.qualities.find { it.id == content.qualityId }?.name
            ApiClient.sendMovieEmailNotification(
                movieTitle = content.title,
                moviePoster = content.posterUrl,
                movieDescription = description,
                contentId = content.id,
                contentType = content.type,
                year = content.year,
                quality = qualName,
                recipientEmails = recipients.map { it.email },
                targetUserIds = recipients.map { it.uid }
            ).onSuccess {
                showToast("Movie email dispatched to ${recipients.size} user(s)")
            }.onFailure { showToast("Email alert failed: ${it.message}") }
        }
    }

    fun resolveTelegramLink(url: String) {
        if (url.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isResolvingTelegram = true, telegramResult = null) }
            ApiClient.resolveTelegramLink(url).onSuccess { res ->
                _uiState.update { it.copy(isResolvingTelegram = false, telegramResult = res) }
            }.onFailure { err ->
                _uiState.update { it.copy(isResolvingTelegram = false) }
                showToast("Telegram resolve failed: ${err.message}")
            }
        }
    }

    fun clearTelegramResult() {
        _uiState.update { it.copy(telegramResult = null) }
    }

    fun fetchMDriveSubEpisodes(url: String) {
        if (url.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(mdriveLoadingUrls = it.mdriveLoadingUrls + url) }
            ApiClient.fetchMDriveSubEpisodes(url).onSuccess { eps ->
                _uiState.update {
                    it.copy(
                        mdriveLoadingUrls = it.mdriveLoadingUrls - url,
                        mdriveSubEpisodesCache = it.mdriveSubEpisodesCache + (url to eps)
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(mdriveLoadingUrls = it.mdriveLoadingUrls - url) }
                showToast("Sub-episodes fetch failed: ${err.message}")
            }
        }
    }

    fun triggerGitHubExport() {
        val token = _uiState.value.appSettings.githubToken
        val repoPath = _uiState.value.appSettings.githubRepo
        if (token.isBlank() || repoPath.isBlank()) {
            showToast("Configure GitHub Token & Repo in Admin Settings first")
            return
        }
        viewModelScope.launch {
            ApiClient.triggerGitHubExportWorkflow(token, repoPath)
                .onSuccess { showToast("GitHub Daily Export workflow dispatched!") }
                .onFailure { showToast("GitHub dispatch failed: ${it.message}") }
        }
    }

    // ==================== LINKCHECKERMODAL, WATERFALL & CATALOG EXPLORER ====================

    fun loadCatalogPosts(provider: String, query: String, page: Int = 1) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCatalog = true) }
            val d = _uiState.value.domainSettings
            val domain = when (provider.lowercase(Locale.US)) {
                "filmygo" -> d.filmygo
                "moviesdrive" -> d.moviesdrive
                "hdhub4u" -> d.hdhub4u
                "skymovies" -> d.skymovies
                else -> d.filmyfly
            }
            ApiClient.scrapeProviderPosts(provider, domain, query, page).onSuccess { posts ->
                val libTitles = _uiState.value.contentList
                val matched = posts.map { post ->
                    val (cleanTitle, yr) = ChunkCodec.extractTitleAndYear(post.title)
                    val found = libTitles.firstOrNull { c ->
                        c.title.equals(cleanTitle, ignoreCase = true) && (yr == null || c.year == yr || kotlin.math.abs(c.year - yr) <= 1)
                    }
                    post.copy(
                        isAvailableInLibrary = found != null,
                        matchedContentId = found?.id,
                        matchedContentTitle = found?.title
                    )
                }
                _uiState.update { it.copy(isLoadingCatalog = false, catalogPosts = matched) }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoadingCatalog = false) }
                showToast("Catalog load error: ${err.message}")
            }
        }
    }

    fun inspectLinksInLinkChecker(rawText: String, targetContent: ContentItem? = null) {
        val urls = Regex("""https?://[^\s"'<>]+""", RegexOption.IGNORE_CASE)
            .findAll(rawText)
            .map { ChunkCodec.normalizeHubcloudDomain(it.value.trimEnd('.', ',', ';', ')'), _uiState.value.domainSettings.hubcloud) }
            .filterNot { ChunkCodec.isHubcloudRecoveryLink(it) }
            .distinct()
            .toList()
        if (urls.isEmpty()) {
            showToast("No valid URLs found to check")
            return
        }
        linkCheckerJob?.cancel()
        linkCheckerJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRunningLinkChecker = true,
                    linkCheckerResults = emptyList(),
                    linkCheckerLogs = listOf("Checking ${urls.size} URL(s)...")
                )
            }
            val collected = mutableListOf<LinkCheckResult>()
            val chunks = urls.chunked(12)
            for (batch in chunks) {
                val res = ApiClient.checkLinksBatchDetailed(batch, force = false).getOrNull()
                if (res != null) {
                    val scored = res.map { r ->
                        val warnings = mutableListOf<String>()
                        var score = if (r.ok) 85 else 15
                        if (targetContent != null && !r.fileName.isNullOrBlank()) {
                            val (fnTitle, fnYear) = ChunkCodec.extractTitleAndYear(r.fileName)
                            if (fnTitle.isNotBlank() && !r.fileName.contains(targetContent.title.take(5), true)) {
                                warnings.add("Title mismatch vs '${targetContent.title}'")
                                score -= 25
                            }
                            if (fnYear != null && kotlin.math.abs(fnYear - targetContent.year) > 1) {
                                warnings.add("Year mismatch ($fnYear vs ${targetContent.year})")
                                score -= 20
                            }
                        }
                        if (r.isSample) {
                            warnings.add("Sample Clip Detected")
                        }
                        r.copy(confidenceScore = score.coerceIn(0, 100), mismatchWarnings = warnings)
                    }
                    collected.addAll(scored)
                }
                _uiState.update { it.copy(linkCheckerResults = collected.toList()) }
            }
            _uiState.update {
                it.copy(
                    isRunningLinkChecker = false,
                    linkCheckerLogs = it.linkCheckerLogs + "Done: ${collected.count { r -> r.ok }} working / ${collected.size} total."
                )
            }
        }
    }

    fun stopLinkChecker() {
        linkCheckerJob?.cancel()
        linkCheckerJob = null
        _uiState.update { it.copy(isRunningLinkChecker = false) }
    }

    fun runWaterfallBatchImport(queriesRaw: String) {
        val lines = queriesRaw.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return
        linkCheckerJob?.cancel()
        linkCheckerJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRunningLinkChecker = true,
                    linkCheckerLogs = listOf("Starting 5-Stage Waterfall Import for ${lines.size} title(s)..."),
                    batchReviewItems = emptyList()
                )
            }
            val reviewList = mutableListOf<BatchReviewItem>()
            for ((idx, line) in lines.withIndex()) {
                val (cleanTitle, year) = ChunkCodec.extractTitleAndYear(line)
                _uiState.update { it.copy(linkCheckerLogs = it.linkCheckerLogs + "[${idx + 1}/${lines.size}] Searching: $cleanTitle (${year ?: "Any"})") }
                val wf = executeWaterfallSearchInternal(cleanTitle, year, "movie", stopAfterFound = false)
                val tmdb = wf.tmdbData
                val dup = _uiState.value.contentList.firstOrNull {
                    it.title.equals(tmdb?.title ?: cleanTitle, true) && (year == null || it.year == year || kotlin.math.abs(it.year - year) <= 1)
                }
                val item = BatchReviewItem(
                    id = "br_${System.currentTimeMillis()}_$idx",
                    originalQuery = line,
                    sourceTitle = tmdb?.title ?: cleanTitle,
                    title = tmdb?.title ?: cleanTitle,
                    year = tmdb?.year ?: year ?: 2026,
                    type = tmdb?.type ?: "movie",
                    imdbId = tmdb?.imdbId,
                    tmdbId = tmdb?.id,
                    posterUrl = tmdb?.posterUrl.orEmpty(),
                    backdropUrl = tmdb?.backdropUrl,
                    description = tmdb?.overview.orEmpty(),
                    cast = tmdb?.cast.orEmpty(),
                    runtime = tmdb?.runtime,
                    country = tmdb?.country,
                    imdbRating = tmdb?.voteAverage,
                    releaseDate = tmdb?.releaseDate,
                    trailerUrl = tmdb?.trailerUrl.orEmpty(),
                    trailerTitle = tmdb?.trailerTitle,
                    sampleUrl = wf.sampleUrl,
                    ottPlatform = tmdb?.ottPlatform,
                    subtitles = wf.subtitles,
                    links = wf.links,
                    isComplete = wf.isComplete,
                    providerUsed = wf.providerUsed,
                    isDuplicate = dup != null,
                    existingContentId = dup?.id,
                    yearWarning = (year != null && tmdb != null && kotlin.math.abs(tmdb.year - year) > 1),
                    selected = wf.links.isNotEmpty()
                )
                reviewList.add(item)
                _uiState.update {
                    it.copy(
                        batchReviewItems = reviewList.toList(),
                        linkCheckerLogs = it.linkCheckerLogs + wf.logs
                    )
                }
            }
            _uiState.update {
                it.copy(
                    isRunningLinkChecker = false,
                    showBatchReviewModal = reviewList.isNotEmpty()
                )
            }
        }
    }

    private suspend fun executeWaterfallSearchInternal(
        cleanTitle: String,
        year: Int?,
        type: String,
        stopAfterFound: Boolean
    ): WaterfallSearchResult {
        val logs = mutableListOf<String>()
        val tmdbHit = ApiClient.searchTmdb(cleanTitle, if (type == "series") "tv" else "multi").getOrNull()
            ?.let { list -> list.firstOrNull { year == null || it.year == year } ?: list.firstOrNull() }
        val tmdbDetails = if (tmdbHit != null) {
            ApiClient.getTmdbFullDetails(tmdbHit.id, tmdbHit.type).getOrNull() ?: tmdbHit
        } else null
        val queryTitle = tmdbDetails?.title ?: cleanTitle
        val queryYear = tmdbDetails?.year ?: year
        val targetType = tmdbDetails?.type ?: type
        val d = _uiState.value.domainSettings

        val stages = listOf(
            "FilmyGo" to d.filmygo,
            "MoviesDrive" to d.moviesdrive,
            "HDHub4U" to d.hdhub4u,
            "SkyMoviesHD" to d.skymovies,
            "FilmyFly" to d.filmyfly
        )

        val allChecked = mutableListOf<LinkCheckResult>()
        var usedProvider = ""
        for ((providerName, domain) in stages) {
            logs.add("Querying $providerName ($domain) for '$queryTitle'...")
            val posts = ApiClient.scrapeProviderPosts(providerName, domain, queryTitle, 1).getOrDefault(emptyList())
            val matchedPost = posts.firstOrNull { p ->
                p.title.contains(queryTitle.take(6), true) && (queryYear == null || p.year == null || kotlin.math.abs(p.year - queryYear) <= 1)
            } ?: posts.firstOrNull { it.title.contains(queryTitle.take(5), true) }
            if (matchedPost != null) {
                usedProvider = providerName
                val hits = ApiClient.scrapeProviderPostLinks(providerName, matchedPost.url).getOrDefault(emptyList())
                val expandedUrls = mutableListOf<String>()
                for (h in hits.take(10)) {
                    val lower = h.url.lowercase(Locale.US)
                    if (lower.contains("mdrive", true) || lower.contains("mdrvie", true)) {
                        ApiClient.extractMDrive(h.url).getOrDefault(emptyList()).forEach { mh ->
                            if (!mh.url.contains("gdflix", true)) expandedUrls.add(mh.url)
                        }
                    } else if (lower.contains("howblogs") || lower.contains("filesdl")) {
                        expandedUrls.add(ApiClient.unwrapIntermediateLink(h.url))
                    } else {
                        expandedUrls.add(h.url)
                    }
                }
                val validHubUrls = expandedUrls
                    .filter { !ChunkCodec.isHubcloudRecoveryLink(it) }
                    .map { ChunkCodec.normalizeHubcloudDomain(it, d.hubcloud) }
                    .distinct()
                    .take(12)
                if (validHubUrls.isNotEmpty()) {
                    val checked = ApiClient.checkLinksBatchDetailed(validHubUrls, force = false).getOrDefault(emptyList())
                    allChecked.addAll(checked.filter { it.ok })
                    val working = allChecked.filter { !it.isSample && ChunkCodec.isHubcloudLibraryLink(it.url) }
                    val has480 = working.any { ChunkCodec.getItemQualityCategory(it) == "480p" }
                    val has720 = working.any { ChunkCodec.getItemQualityCategory(it) == "720p" }
                    val has1080 = working.any { ChunkCodec.getItemQualityCategory(it) == "1080p" }
                    if (stopAfterFound && working.isNotEmpty()) break
                    if (has480 && has720 && has1080) break
                }
            }
        }

        val workingLibs = allChecked.filter { it.ok && !it.isSample && ChunkCodec.isHubcloudLibraryLink(it.url) }
            .distinctBy { ChunkCodec.normalizeUrl(it.url) }
        val linkDefs = workingLibs.mapIndexed { idx, r ->
            val qCat = ChunkCodec.getItemQualityCategory(r)
            val szText = r.fileSizeText.orEmpty()
            val num = szText.replace(Regex("[^0-9.]"), "")
            val unit = if (szText.contains("GB", true)) "GB" else "MB"
            LinkDef(
                id = "wf_${System.currentTimeMillis()}_$idx",
                name = buildString {
                    append(qCat)
                    if (r.isHevc) append(" HEVC")
                },
                url = ChunkCodec.getHubcloudLibraryUrl(r.url, r.finalUrl, d.hubcloud),
                size = num,
                unit = unit,
                season = r.season,
                episode = r.episode
            )
        }
        val sampleRes = allChecked.firstOrNull { it.isSample }
        return WaterfallSearchResult(
            links = linkDefs,
            results = allChecked,
            tmdbData = tmdbDetails,
            detectedLanguages = allChecked.mapNotNull { it.audioLabel }.distinct(),
            printQuality = allChecked.firstNotNullOfOrNull { it.printQualityLabel },
            subtitles = allChecked.any { !it.subtitleLabel.isNullOrBlank() },
            sampleUrl = sampleRes?.url,
            providerUsed = usedProvider.ifBlank { "None" },
            isComplete = workingLibs.any { ChunkCodec.getItemQualityCategory(it) == "720p" } &&
                workingLibs.any { ChunkCodec.getItemQualityCategory(it) == "1080p" },
            has480p = workingLibs.any { ChunkCodec.getItemQualityCategory(it) == "480p" },
            has720p = workingLibs.any { ChunkCodec.getItemQualityCategory(it) == "720p" },
            has1080p = workingLibs.any { ChunkCodec.getItemQualityCategory(it) == "1080p" },
            has2160p = workingLibs.any { ChunkCodec.getItemQualityCategory(it) == "2160p" },
            hasHdVersion = workingLibs.any { ChunkCodec.getItemQualityCategory(it) in setOf("720p", "1080p", "2160p") },
            logs = logs
        )
    }

    fun dismissBatchReviewModal() {
        _uiState.update { it.copy(showBatchReviewModal = false) }
    }

    fun openBatchReviewModal() {
        _uiState.update { it.copy(showBatchReviewModal = true) }
    }

    fun updateBatchReviewItem(updated: BatchReviewItem) {
        _uiState.update { st ->
            st.copy(batchReviewItems = st.batchReviewItems.map { if (it.id == updated.id) updated else it })
        }
    }

    fun removeBatchReviewItem(itemId: String) {
        _uiState.update { st ->
            st.copy(batchReviewItems = st.batchReviewItems.filterNot { it.id == itemId })
        }
    }

    fun addExtraBatchReviewQuery(queryRaw: String) {
        val trimmed = queryRaw.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningLinkChecker = true, linkCheckerLogs = it.linkCheckerLogs + "Extra query: $trimmed") }
            val (cleanTitle, year) = ChunkCodec.extractTitleAndYear(trimmed)
            val wf = executeWaterfallSearchInternal(cleanTitle, year, "movie", stopAfterFound = false)
            val tmdb = wf.tmdbData
            val dup = _uiState.value.contentList.firstOrNull {
                it.title.equals(tmdb?.title ?: cleanTitle, true) && (year == null || it.year == year || kotlin.math.abs(it.year - year) <= 1)
            }
            val item = BatchReviewItem(
                id = "br_${System.currentTimeMillis()}_extra",
                originalQuery = trimmed,
                sourceTitle = tmdb?.title ?: cleanTitle,
                title = tmdb?.title ?: cleanTitle,
                year = tmdb?.year ?: year ?: 2026,
                type = tmdb?.type ?: "movie",
                imdbId = tmdb?.imdbId,
                tmdbId = tmdb?.id,
                posterUrl = tmdb?.posterUrl.orEmpty(),
                backdropUrl = tmdb?.backdropUrl,
                description = tmdb?.overview.orEmpty(),
                cast = tmdb?.cast.orEmpty(),
                runtime = tmdb?.runtime,
                country = tmdb?.country,
                imdbRating = tmdb?.voteAverage,
                releaseDate = tmdb?.releaseDate,
                trailerUrl = tmdb?.trailerUrl.orEmpty(),
                trailerTitle = tmdb?.trailerTitle,
                sampleUrl = wf.sampleUrl,
                ottPlatform = tmdb?.ottPlatform,
                subtitles = wf.subtitles,
                links = wf.links,
                isComplete = wf.isComplete,
                providerUsed = wf.providerUsed,
                isDuplicate = dup != null,
                existingContentId = dup?.id,
                yearWarning = (year != null && tmdb != null && kotlin.math.abs(tmdb.year - year) > 1),
                selected = wf.links.isNotEmpty()
            )
            _uiState.update {
                it.copy(
                    isRunningLinkChecker = false,
                    batchReviewItems = it.batchReviewItems + item,
                    linkCheckerLogs = it.linkCheckerLogs + wf.logs
                )
            }
        }
    }

    fun commitBatchReviewItemsToLibrary() {
        val selected = _uiState.value.batchReviewItems.filter { it.selected && it.title.isNotBlank() }
        if (selected.isEmpty()) {
            showToast("No items selected in review")
            return
        }
        viewModelScope.launch {
            var maxOrder = _uiState.value.contentList.maxOfOrNull { it.order } ?: 0
            val admin = _uiState.value.currentAdmin
            val toSave = selected.map { br ->
                maxOrder++
                val existing = br.existingContentId?.let { eid -> _uiState.value.contentList.find { it.id == eid } }
                val base = existing?.copy(
                    movieLinks = (existing.movieLinks + br.links).distinctBy { ChunkCodec.normalizeUrl(it.url) },
                    seasons = if (br.seasons.isNotEmpty()) br.seasons else existing.seasons,
                    isUpcoming = false
                ) ?: ContentItem(
                    id = "",
                    type = br.type,
                    title = br.title,
                    secondTitle = br.secondTitle,
                    description = br.description,
                    posterUrl = br.posterUrl,
                    backdropUrl = br.backdropUrl,
                    trailerUrl = br.trailerUrl,
                    trailerTitle = br.trailerTitle,
                    sampleUrl = br.sampleUrl,
                    imdbLink = br.imdbId?.let { "https://www.imdb.com/title/$it/" },
                    imdbRating = br.imdbRating,
                    genreIds = br.genreIds,
                    languageIds = br.languageIds,
                    qualityId = br.qualityId,
                    cast = br.cast,
                    year = br.year,
                    releaseDate = br.releaseDate,
                    runtime = br.runtime,
                    country = br.country,
                    ottPlatform = br.ottPlatform,
                    subtitles = br.subtitles,
                    status = br.status,
                    order = maxOrder,
                    addedBy = admin?.uid,
                    addedByRole = admin?.role,
                    addedByName = admin?.effectiveName,
                    movieLinks = br.links,
                    seasons = br.seasons
                )
                ChunkCodec.computeUnifiedSaveState(base, maxOrder)
            }
            val saved = repo.saveContentItemsBatch(toSave)
            _uiState.update { it.copy(showBatchReviewModal = false, batchReviewItems = emptyList()) }
            showToast("Saved ${saved.size} batch item(s) to library")
            loadAllAdminData(isManualRefresh = true)
        }
    }

    fun deleteContent(item: ContentItem) {
        viewModelScope.launch {
            try {
                repo.deleteContentItem(item)
                _uiState.update { state -> state.copy(contentList = state.contentList.filterNot { it.id == item.id }) }
                showToast("Deleted ${item.title}")
            } catch (e: Exception) {
                showToast("Delete failed: ${e.message}")
            }
        }
    }

    // ==================== CATALOG ERROR LINKS SCANNER (START / PAUSE / RESUME / STOP) ====================

    fun pauseCatalogLinkScan() {
        _uiState.update { it.copy(isPausedLinkScan = true) }
        showToast("Link scan paused")
    }

    fun resumeCatalogLinkScan() {
        _uiState.update { it.copy(isPausedLinkScan = false) }
        showToast("Link scan resumed")
    }

    fun startCatalogLinkScan(force: Boolean = false) {
        if (_uiState.value.isScanningCatalogLinks) return
        val catalog = _uiState.value.contentList
        if (catalog.isEmpty()) {
            showToast("Catalog is empty")
            return
        }

        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            data class ScanTarget(
                val uid: String,
                val content: ContentItem,
                val listType: String,
                val seasonIndex: Int?,
                val episodeIndex: Int?,
                val linkIndex: Int,
                val location: String,
                val link: LinkDef
            )

            val allTargets = mutableListOf<ScanTarget>()
            catalog.forEach { content ->
                if (content.type == "movie") {
                    content.movieLinks.forEachIndexed { idx, lnk ->
                        allTargets.add(ScanTarget("${content.id}_mov_$idx", content, "movie", null, null, idx, "Movie Link", lnk))
                    }
                } else {
                    content.seasons.forEachIndexed { sIdx, s ->
                        s.zipLinks.forEachIndexed { lIdx, lnk ->
                            allTargets.add(ScanTarget("${content.id}_s${sIdx}_zip_$lIdx", content, "zip", sIdx, null, lIdx, "S${s.seasonNumber} ZIP", lnk))
                        }
                        s.mkvLinks.forEachIndexed { lIdx, lnk ->
                            allTargets.add(ScanTarget("${content.id}_s${sIdx}_mkv_$lIdx", content, "mkv", sIdx, null, lIdx, "S${s.seasonNumber} MKV", lnk))
                        }
                        s.episodes.forEachIndexed { eIdx, ep ->
                            ep.links.forEachIndexed { lIdx, lnk ->
                                allTargets.add(ScanTarget("${content.id}_s${sIdx}_e${eIdx}_$lIdx", content, "episode", sIdx, eIdx, lIdx, "S${s.seasonNumber} E${ep.episodeNumber}", lnk))
                            }
                        }
                    }
                }
            }

            _uiState.update {
                it.copy(
                    isScanningCatalogLinks = true,
                    isPausedLinkScan = false,
                    linkScanProgress = 0,
                    linkScanTotal = allTargets.size,
                    catalogErrorLinks = emptyList()
                )
            }

            val errorsFound = mutableListOf<CatalogErrorLink>()
            val urlTargets = mutableListOf<ScanTarget>()
            allTargets.forEach { t ->
                if (t.link.url.isBlank()) {
                    errorsFound.add(
                        CatalogErrorLink(t.uid, t.content.id, t.content.title, t.content.year, t.content.type, t.listType, t.seasonIndex, t.episodeIndex, t.linkIndex, t.location, t.link, "Missing URL", "Missing URL", t.content.createdAt)
                    )
                } else {
                    if (t.link.size.isBlank()) {
                        errorsFound.add(
                            CatalogErrorLink("${t.uid}_size", t.content.id, t.content.title, t.content.year, t.content.type, t.listType, t.seasonIndex, t.episodeIndex, t.linkIndex, t.location, t.link, "Missing Size", "Missing Size", t.content.createdAt)
                        )
                    }
                    urlTargets.add(t)
                }
            }

            var processed = allTargets.size - urlTargets.size
            for (chunk in urlTargets.chunked(20)) {
                while (_uiState.value.isPausedLinkScan) {
                    delay(350)
                }
                val distinctUrls = chunk.map { it.link.url }.distinct()
                val batchResult = ApiClient.checkLinksBatch(distinctUrls, force)
                batchResult.onSuccess { map ->
                    chunk.forEach { t ->
                        val res = map[t.link.url] ?: map[ChunkCodec.normalizeHubcloudDomain(t.link.url)]
                        if (res != null && !res.ok) {
                            errorsFound.add(
                                CatalogErrorLink(
                                    uid = t.uid,
                                    contentId = t.content.id,
                                    contentTitle = t.content.title,
                                    contentYear = t.content.year,
                                    contentType = t.content.type,
                                    listType = t.listType,
                                    seasonIndex = t.seasonIndex,
                                    episodeIndex = t.episodeIndex,
                                    linkIndex = t.linkIndex,
                                    location = t.location,
                                    link = t.link,
                                    errorDetail = "${res.statusLabel}: ${res.message}".trim(),
                                    category = res.statusLabel.ifBlank { "BROKEN" },
                                    createdAt = t.content.createdAt
                                )
                            )
                        }
                    }
                }.onFailure { err ->
                    chunk.forEach { t ->
                        errorsFound.add(
                            CatalogErrorLink(t.uid, t.content.id, t.content.title, t.content.year, t.content.type, t.listType, t.seasonIndex, t.episodeIndex, t.linkIndex, t.location, t.link, err.message ?: "Scan network error", "UNAVAILABLE", t.content.createdAt)
                        )
                    }
                }
                processed += chunk.size
                _uiState.update {
                    it.copy(linkScanProgress = processed.coerceAtMost(allTargets.size), catalogErrorLinks = errorsFound.toList())
                }
            }

            _uiState.update {
                it.copy(isScanningCatalogLinks = false, isPausedLinkScan = false, linkScanProgress = allTargets.size, catalogErrorLinks = errorsFound.toList())
            }
            showToast("Link scan complete: ${errorsFound.size} issue(s) found")
        }
    }

    fun recheckFilteredErrorLinks(subset: List<CatalogErrorLink>) {
        if (subset.isEmpty()) return
        viewModelScope.launch {
            showToast("Re-checking ${subset.size} link(s)...")
            val urls = subset.mapNotNull { it.link.url.takeIf { u -> u.isNotBlank() } }.distinct()
            val map = ApiClient.checkLinksBatch(urls, force = true).getOrDefault(emptyMap())
            val resolvedUids = mutableSetOf<String>()
            subset.forEach { item ->
                val res = map[item.link.url] ?: map[ChunkCodec.normalizeHubcloudDomain(item.link.url)]
                if (res != null && res.ok && item.category != "Missing Size") {
                    resolvedUids.add(item.uid)
                }
            }
            _uiState.update { st ->
                st.copy(catalogErrorLinks = st.catalogErrorLinks.filterNot { resolvedUids.contains(it.uid) })
            }
            showToast("Re-check complete: ${resolvedUids.size} recovered")
        }
    }

    fun addManualLinkToContent(
        contentId: String,
        listType: String,
        seasonNumber: Int?,
        episodeNumber: Int?,
        name: String,
        url: String,
        size: String,
        unit: String
    ) {
        val content = _uiState.value.contentList.find { it.id == contentId } ?: return
        viewModelScope.launch {
            val newLink = LinkDef(
                id = "lnk_${System.currentTimeMillis()}",
                name = name.trim(),
                url = ChunkCodec.normalizeHubcloudDomain(url.trim()),
                size = size.trim(),
                unit = unit.ifBlank { "MB" }
            )
            val updated = when {
                content.type == "movie" -> content.copy(movieLinks = content.movieLinks + newLink, isUpcoming = false)
                else -> {
                    val sNum = seasonNumber ?: 1
                    val seasons = content.seasons.toMutableList()
                    val sIdx = seasons.indexOfFirst { it.seasonNumber == sNum }
                    if (sIdx < 0) {
                        val newSeason = Season(id = "s$sNum", seasonNumber = sNum, zipLinks = if (listType == "zip") listOf(newLink) else emptyList(), mkvLinks = if (listType == "mkv") listOf(newLink) else emptyList())
                        seasons.add(newSeason)
                    } else {
                        val curS = seasons[sIdx]
                        seasons[sIdx] = when (listType) {
                            "zip" -> curS.copy(zipLinks = curS.zipLinks + newLink, isUpcoming = false)
                            "mkv" -> curS.copy(mkvLinks = curS.mkvLinks + newLink, isUpcoming = false)
                            else -> {
                                val epNum = episodeNumber ?: 1
                                val eps = curS.episodes.toMutableList()
                                val eIdx = eps.indexOfFirst { it.episodeNumber == epNum }
                                if (eIdx >= 0) eps[eIdx] = eps[eIdx].copy(links = eps[eIdx].links + newLink, isUpcoming = false)
                                else eps.add(com.moviznow.admin.data.model.Episode(id = "e$epNum", episodeNumber = epNum, title = "Episode $epNum", links = listOf(newLink), isUpcoming = false))
                                curS.copy(episodes = eps.sortedBy { it.episodeNumber }, isUpcoming = false)
                            }
                        }
                    }
                    content.copy(seasons = seasons.sortedBy { it.seasonNumber })
                }
            }
            saveContent(updated)
        }
    }

    fun stopCatalogLinkScan() {
        scanJob?.cancel()
        scanJob = null
        _uiState.update { it.copy(isScanningCatalogLinks = false, isPausedLinkScan = false) }
        showToast("Link scan stopped")
    }

    fun fixCatalogErrorLink(errItem: CatalogErrorLink, newName: String, newUrl: String, newSize: String, newUnit: String) {
        viewModelScope.launch {
            val content = _uiState.value.contentList.find { it.id == errItem.contentId } ?: return@launch
            try {
                val updatedLink = errItem.link.copy(
                    name = newName.trim(),
                    url = ChunkCodec.normalizeHubcloudDomain(newUrl.trim()),
                    size = newSize.trim(),
                    unit = newUnit.trim().ifBlank { "MB" }
                )
                val saved = repo.updateLinkInContent(
                    content = content,
                    listType = errItem.listType,
                    seasonIndex = errItem.seasonIndex,
                    episodeIndex = errItem.episodeIndex,
                    linkIndex = errItem.linkIndex,
                    replacement = updatedLink
                )
                _uiState.update { state ->
                    state.copy(
                        contentList = state.contentList.map { if (it.id == saved.id) saved else it },
                        catalogErrorLinks = state.catalogErrorLinks.filterNot { it.uid == errItem.uid }
                    )
                }
                showToast("Link fixed & saved")
            } catch (e: Exception) {
                showToast("Fix failed: ${e.message}")
            }
        }
    }

    fun deleteCatalogErrorLink(errItem: CatalogErrorLink) {
        viewModelScope.launch {
            val content = _uiState.value.contentList.find { it.id == errItem.contentId } ?: return@launch
            try {
                val saved = repo.updateLinkInContent(content, errItem.listType, errItem.seasonIndex, errItem.episodeIndex, errItem.linkIndex, null)
                _uiState.update { state ->
                    state.copy(
                        contentList = state.contentList.map { if (it.id == saved.id) saved else it },
                        catalogErrorLinks = state.catalogErrorLinks.filterNot { it.uid == errItem.uid }
                    )
                }
                showToast("Broken link removed from catalog")
            } catch (e: Exception) {
                showToast("Delete failed: ${e.message}")
            }
        }
    }

    fun fixReportedLinkInCatalog(
        report: ReportedLinkRecord,
        newUrl: String,
        newName: String,
        newSize: String = "",
        newUnit: String = "MB"
    ) {
        viewModelScope.launch {
            val content = _uiState.value.contentList.find { it.id == report.contentId }
            if (content == null) {
                showToast("Content item not found in catalog")
                return@launch
            }
            try {
                var savedContent: ContentItem? = null
                if (content.type == "movie") {
                    val idx = content.movieLinks.indexOfFirst { it.id == report.linkId || it.url == report.linkUrl || it.name == report.linkName }
                    if (idx >= 0) {
                        val old = content.movieLinks[idx]
                        savedContent = repo.updateLinkInContent(
                            content, "movie", null, null, idx,
                            old.copy(
                                name = newName.trim().ifBlank { old.name },
                                url = ChunkCodec.normalizeHubcloudDomain(newUrl.trim()),
                                size = newSize.trim().ifBlank { old.size },
                                unit = newUnit.trim().ifBlank { old.unit }
                            )
                        )
                    }
                } else {
                    outer@ for ((sIdx, s) in content.seasons.withIndex()) {
                        val zIdx = s.zipLinks.indexOfFirst { it.id == report.linkId || it.url == report.linkUrl }
                        if (zIdx >= 0) {
                            val old = s.zipLinks[zIdx]
                            savedContent = repo.updateLinkInContent(
                                content, "zip", sIdx, null, zIdx,
                                old.copy(
                                    name = newName.trim().ifBlank { old.name },
                                    url = ChunkCodec.normalizeHubcloudDomain(newUrl.trim()),
                                    size = newSize.trim().ifBlank { old.size },
                                    unit = newUnit.trim().ifBlank { old.unit }
                                )
                            )
                            break@outer
                        }
                        val mIdx = s.mkvLinks.indexOfFirst { it.id == report.linkId || it.url == report.linkUrl }
                        if (mIdx >= 0) {
                            val old = s.mkvLinks[mIdx]
                            savedContent = repo.updateLinkInContent(
                                content, "mkv", sIdx, null, mIdx,
                                old.copy(
                                    name = newName.trim().ifBlank { old.name },
                                    url = ChunkCodec.normalizeHubcloudDomain(newUrl.trim()),
                                    size = newSize.trim().ifBlank { old.size },
                                    unit = newUnit.trim().ifBlank { old.unit }
                                )
                            )
                            break@outer
                        }
                        for ((eIdx, ep) in s.episodes.withIndex()) {
                            val lIdx = ep.links.indexOfFirst { it.id == report.linkId || it.url == report.linkUrl }
                            if (lIdx >= 0) {
                                val old = ep.links[lIdx]
                                savedContent = repo.updateLinkInContent(
                                    content, "episode", sIdx, eIdx, lIdx,
                                    old.copy(
                                        name = newName.trim().ifBlank { old.name },
                                        url = ChunkCodec.normalizeHubcloudDomain(newUrl.trim()),
                                        size = newSize.trim().ifBlank { old.size },
                                        unit = newUnit.trim().ifBlank { old.unit }
                                    )
                                )
                                break@outer
                            }
                        }
                    }
                }
                if (savedContent != null) {
                    _uiState.update { state -> state.copy(contentList = state.contentList.map { if (it.id == savedContent.id) savedContent else it }) }
                    resolveReportedLink(report)
                } else {
                    showToast("Matching link index not found; open Content editor manually")
                }
            } catch (e: Exception) {
                showToast("Fix error: ${e.message}")
            }
        }
    }

    fun notifyReportedLinkUser(report: ReportedLinkRecord) {
        viewModelScope.launch {
            resolveReportedLink(report)
            ApiClient.sendNotification(
                title = "Reported Link Fixed",
                body = "The link you reported for ${report.contentTitle} (${report.linkName}) has been fixed and updated. Enjoy watching!",
                targetAudience = "specific",
                targetUserIds = listOf(report.userId),
                contentId = report.contentId,
                contentType = report.contentType
            ).onSuccess {
                showToast("Notified ${report.userName} that link is fixed")
            }.onFailure { err ->
                showToast("Resolved report, push failed: ${err.message}")
            }
        }
    }

    fun saveMovieRequestComment(request: MovieRequestRecord, comment: String) {
        updateMovieRequestStatus(
            request = request,
            newStatus = request.status,
            adminComment = comment.trim(),
            linkedContentId = request.linkedContentId
        )
    }

    // ==================== TAXONOMY & COLLECTIONS ====================

    fun saveGenre(id: String?, name: String) {
        viewModelScope.launch {
            try {
                val order = _uiState.value.genres.size + 1
                repo.saveGenre(id, name, order)
                _uiState.update { it.copy(genres = repo.fetchGenres()) }
                showToast("Genre saved")
            } catch (e: Exception) { showToast("Error: ${e.message}") }
        }
    }

    fun deleteGenre(id: String) {
        viewModelScope.launch {
            try {
                repo.deleteGenre(id)
                _uiState.update { it.copy(genres = it.genres.filterNot { g -> g.id == id }) }
                showToast("Genre deleted")
            } catch (e: Exception) { showToast("Error: ${e.message}") }
        }
    }

    fun saveLanguage(id: String?, name: String) {
        viewModelScope.launch {
            try {
                val order = _uiState.value.languages.size + 1
                repo.saveLanguage(id, name, order)
                _uiState.update { it.copy(languages = repo.fetchLanguages()) }
                showToast("Language saved")
            } catch (e: Exception) { showToast("Error: ${e.message}") }
        }
    }

    fun deleteLanguage(id: String) {
        viewModelScope.launch {
            try {
                repo.deleteLanguage(id)
                _uiState.update { it.copy(languages = it.languages.filterNot { l -> l.id == id }) }
                showToast("Language deleted")
            } catch (e: Exception) { showToast("Error: ${e.message}") }
        }
    }

    fun saveQuality(id: String?, name: String, color: String?) {
        viewModelScope.launch {
            try {
                val order = _uiState.value.qualities.size + 1
                repo.saveQuality(id, name, color, order)
                _uiState.update { it.copy(qualities = repo.fetchQualities()) }
                showToast("Quality saved")
            } catch (e: Exception) { showToast("Error: ${e.message}") }
        }
    }

    fun deleteQuality(id: String) {
        viewModelScope.launch {
            try {
                repo.deleteQuality(id)
                _uiState.update { it.copy(qualities = it.qualities.filterNot { q -> q.id == id }) }
                showToast("Quality deleted")
            } catch (e: Exception) { showToast("Error: ${e.message}") }
        }
    }

    fun saveCollection(col: AppCollection) {
        viewModelScope.launch {
            try {
                repo.saveCollection(col)
                _uiState.update { it.copy(collections = repo.fetchCollections()) }
                showToast("Collection saved")
            } catch (e: Exception) { showToast("Error: ${e.message}") }
        }
    }

    fun moveCollection(id: String, moveUp: Boolean) {
        val current = _uiState.value.collections.toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return
        val swapIdx = if (moveUp) idx - 1 else idx + 1
        if (swapIdx !in current.indices) return
        val tmp = current[idx]
        current[idx] = current[swapIdx]
        current[swapIdx] = tmp
        val renumbered = current.mapIndexed { i, c -> c.copy(order = i + 1) }
        _uiState.update { it.copy(collections = renumbered) }
        viewModelScope.launch {
            runCatching { repo.saveCollectionsOrder(renumbered) }
                .onFailure { showToast("Reorder save failed: ${it.message}") }
        }
    }

    fun deleteCollection(id: String) {
        viewModelScope.launch {
            try {
                repo.deleteCollection(id)
                _uiState.update { it.copy(collections = it.collections.filterNot { c -> c.id == id }) }
                showToast("Collection deleted")
            } catch (e: Exception) { showToast("Error: ${e.message}") }
        }
    }

    // ==================== REQUESTS & REPORTED LINKS ====================

    fun updateMovieRequestStatus(
        request: MovieRequestRecord,
        newStatus: String,
        adminComment: String? = null,
        linkedContentId: String? = null
    ) {
        viewModelScope.launch {
            try {
                val db = MovizNowFirebase.db
                val targetTitle = request.title.lowercase(Locale.US).trim()
                val batch = db.batch()
                request.requestedBy.forEach { uid ->
                    val u = _uiState.value.users.find { it.uid == uid } ?: return@forEach
                    val updatedList = u.movieRequests.map { r ->
                        if (r.title.lowercase(Locale.US).trim() == targetTitle && r.type == request.type) {
                            buildMap<String, Any> {
                                put("title", r.title)
                                put("type", r.type)
                                put("status", newStatus)
                                put("createdAt", r.createdAt)
                                r.year?.let { put("year", it) }
                                (adminComment ?: r.adminComment)?.let { put("adminComment", it) }
                                (linkedContentId ?: r.linkedContentId)?.let { put("linkedContentId", it) }
                            }
                        } else {
                            buildMap<String, Any> {
                                put("title", r.title)
                                put("type", r.type)
                                put("status", r.status)
                                put("createdAt", r.createdAt)
                                r.year?.let { put("year", it) }
                                r.adminComment?.let { put("adminComment", it) }
                                r.linkedContentId?.let { put("linkedContentId", it) }
                            }
                        }
                    }
                    batch.update(db.collection("users").document(uid), "movieRequests", updatedList)
                }
                batch.commit().await()
                showToast("Request marked $newStatus")
                loadAllAdminData(isManualRefresh = true)
            } catch (e: Exception) {
                showToast("Update request failed: ${e.message}")
            }
        }
    }

    fun deleteMovieRequest(request: MovieRequestRecord) {
        viewModelScope.launch {
            try {
                val db = MovizNowFirebase.db
                val targetTitle = request.title.lowercase(Locale.US).trim()
                val batch = db.batch()
                request.requestedBy.forEach { uid ->
                    val u = _uiState.value.users.find { it.uid == uid } ?: return@forEach
                    val remaining = u.movieRequests
                        .filterNot { it.title.lowercase(Locale.US).trim() == targetTitle && it.type == request.type }
                        .map { r ->
                            buildMap<String, Any> {
                                put("title", r.title)
                                put("type", r.type)
                                put("status", r.status)
                                put("createdAt", r.createdAt)
                                r.year?.let { put("year", it) }
                                r.adminComment?.let { put("adminComment", it) }
                                r.linkedContentId?.let { put("linkedContentId", it) }
                            }
                        }
                    batch.update(db.collection("users").document(uid), "movieRequests", remaining)
                }
                batch.commit().await()
                showToast("Request deleted")
                loadAllAdminData(isManualRefresh = true)
            } catch (e: Exception) {
                showToast("Delete request failed: ${e.message}")
            }
        }
    }

    fun resolveReportedLink(report: ReportedLinkRecord) {
        viewModelScope.launch {
            try {
                val db = MovizNowFirebase.db
                val user = _uiState.value.users.find { it.uid == report.userId } ?: return@launch
                val updated = user.reportedLinks.map { r ->
                    buildMap<String, Any> {
                        put("id", r.id)
                        put("contentId", r.contentId)
                        put("contentTitle", r.contentTitle)
                        put("contentType", r.contentType)
                        put("linkId", r.linkId)
                        put("linkName", r.linkName)
                        put("linkUrl", r.linkUrl)
                        put("status", if (r.id == report.id) "resolved" else r.status)
                        put("createdAt", r.createdAt)
                    }
                }
                db.collection("users").document(user.uid).update("reported_links", updated).await()
                showToast("Report marked resolved")
                loadAllAdminData(isManualRefresh = true)
            } catch (e: Exception) { showToast("Failed: ${e.message}") }
        }
    }

    fun deleteReportedLink(report: ReportedLinkRecord) {
        viewModelScope.launch {
            try {
                val db = MovizNowFirebase.db
                val user = _uiState.value.users.find { it.uid == report.userId } ?: return@launch
                val remaining = user.reportedLinks.filterNot { it.id == report.id }.map { r ->
                    buildMap<String, Any> {
                        put("id", r.id)
                        put("contentId", r.contentId)
                        put("contentTitle", r.contentTitle)
                        put("contentType", r.contentType)
                        put("linkId", r.linkId)
                        put("linkName", r.linkName)
                        put("linkUrl", r.linkUrl)
                        put("status", r.status)
                        put("createdAt", r.createdAt)
                    }
                }
                db.collection("users").document(user.uid).update("reported_links", remaining).await()
                showToast("Report deleted")
                loadAllAdminData(isManualRefresh = true)
            } catch (e: Exception) { showToast("Delete failed: ${e.message}") }
        }
    }

    fun checkLinkHealth(url: String) {
        if (url.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(linkCheckOutput = "Checking $url...") }
            ApiClient.checkLinkHealth(url, force = true).onSuccess { r ->
                _uiState.update { it.copy(linkCheckOutput = "${r.statusLabel} • ${r.message}".trim()) }
            }.onFailure { err ->
                _uiState.update { it.copy(linkCheckOutput = "Check failed: ${err.message}") }
            }
        }
    }

    // ==================== NOTIFICATIONS ====================

    fun sendNotification(
        title: String,
        body: String,
        targetAudience: String,
        targetUserIds: List<String>,
        posterUrl: String?,
        contentId: String?,
        contentType: String?,
        buttonLabel: String?,
        buttonUrl: String?,
        sendFcm: Boolean,
        sendEmail: Boolean
    ) {
        if (title.isBlank() || body.isBlank()) {
            showToast("Title and message body are required")
            return
        }
        if (targetAudience == "specific" && targetUserIds.isEmpty()) {
            showToast("Select at least one target user")
            return
        }
        viewModelScope.launch {
            ApiClient.sendNotification(
                title = title,
                body = body,
                targetAudience = targetAudience,
                targetUserIds = targetUserIds,
                posterUrl = posterUrl,
                contentId = contentId,
                contentType = contentType,
                buttonLabel = buttonLabel,
                buttonUrl = buttonUrl,
                sendFcm = sendFcm,
                sendEmail = sendEmail
            ).onSuccess {
                showToast("Notification dispatched")
                loadAllAdminData(isManualRefresh = true)
            }.onFailure { err ->
                showToast("Send failed: ${err.message}")
            }
        }
    }

    fun runExpiryCheck(force: Boolean = false) {
        viewModelScope.launch {
            showToast("Running automated expiry check...")
            val adminUid = _uiState.value.currentAdmin?.uid
            ApiClient.runExpiryCheck(adminUid = adminUid, force = force).onSuccess { json ->
                val sent = json.optInt("sentCount", json.optInt("notified", 0))
                showToast("Expiry check complete ($sent notified)")
            }.onFailure { err ->
                showToast("Expiry check failed: ${err.message}")
            }
        }
    }

    fun saveTemplate(name: String, title: String, body: String, buttonLabel: String?, buttonUrl: String?) {
        viewModelScope.launch {
            try {
                repo.saveNotificationTemplate(
                    NotificationTemplate("tpl_${System.currentTimeMillis()}", name, title, body, buttonLabel, buttonUrl, ChunkCodec.getNowUtcIso())
                )
                _uiState.update { it.copy(notificationTemplates = repo.fetchNotificationTemplates()) }
                showToast("Template saved")
            } catch (e: Exception) { showToast("Template error: ${e.message}") }
        }
    }

    fun deleteTemplate(id: String) {
        viewModelScope.launch {
            try {
                repo.deleteNotificationTemplate(id)
                _uiState.update { state -> state.copy(notificationTemplates = state.notificationTemplates.filterNot { it.id == id }) }
                showToast("Template removed")
            } catch (e: Exception) { showToast("Delete failed: ${e.message}") }
        }
    }

    // ==================== INCOME ====================

    fun addIncomeRecord(amount: Double, description: String, userName: String, dateIso: String) {
        viewModelScope.launch {
            try {
                val newRec = IncomeRecord("inc_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}", null, userName.ifBlank { "Anonymous" }, amount, description, dateIso)
                val updated = (listOf(newRec) + _uiState.value.incomeRecords).sortedByDescending { it.date }
                repo.saveIncomeRecords(updated)
                _uiState.update { it.copy(incomeRecords = updated) }
                showToast("Income recorded")
            } catch (e: Exception) { showToast("Error: ${e.message}") }
        }
    }

    fun deleteIncomeRecord(id: String) {
        viewModelScope.launch {
            try {
                val updated = _uiState.value.incomeRecords.filterNot { it.id == id }
                repo.saveIncomeRecords(updated)
                _uiState.update { it.copy(incomeRecords = updated) }
                showToast("Income entry deleted")
            } catch (e: Exception) { showToast("Error: ${e.message}") }
        }
    }

    // ==================== SETTINGS & DB SYNC ====================

    fun saveAppSettings(updated: AppSettings) {
        viewModelScope.launch {
            try {
                repo.saveAppSettings(updated)
                _uiState.update { it.copy(appSettings = updated) }
                showToast("App settings saved to Firestore")
            } catch (e: Exception) {
                showToast("Save settings failed: ${e.message}")
            }
        }
    }

    fun testSmtpEmail(toEmail: String) {
        if (toEmail.isBlank()) {
            showToast("Enter a recipient email address to test")
            return
        }
        viewModelScope.launch {
            ApiClient.testSmtpSettings(toEmail)
                .onSuccess { showToast("Test email sent to $toEmail") }
                .onFailure { showToast("SMTP test failed: ${it.message}") }
        }
    }

    private fun extractSyncTarget(targetIndex: Int): Triple<String, String, String>? {
        val sa = _uiState.value.appSettings.serviceAccounts
        val target = sa.targets.getOrNull(targetIndex)
        if (target != null) {
            return Triple(sa.sourceKey, target.key, target.databaseId)
        }
        @Suppress("UNCHECKED_CAST")
        val serviceAccounts = _uiState.value.rawSettingsData["serviceAccounts"] as? Map<String, Any?> ?: emptyMap()
        val sourceKey = serviceAccounts["sourceKey"]?.toString().orEmpty()
        @Suppress("UNCHECKED_CAST")
        val targets = serviceAccounts["targets"] as? List<Map<String, Any?>> ?: emptyList()
        val t = targets.getOrNull(targetIndex) ?: return null
        return Triple(sourceKey, t["key"]?.toString().orEmpty(), t["databaseId"]?.toString().orEmpty())
    }

    fun checkDatabaseSyncStatus(targetIndex: Int = 0) {
        val (sourceKey, targetKey, targetDbId) = extractSyncTarget(targetIndex) ?: Triple("", "", "")
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningSync = true) }
            ApiClient.checkSyncStatus(sourceKey, targetKey, targetDbId).onSuccess { status ->
                _uiState.update {
                    it.copy(
                        isRunningSync = false,
                        syncStatus = status,
                        syncLogs = listOf("Status: src=${status.sourceConnected}, tgt=${status.targetConnected}") + it.syncLogs
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isRunningSync = false, syncLogs = listOf("Status check failed: ${err.message}") + it.syncLogs)
                }
            }
        }
    }

    fun compareDatabases(targetIndex: Int = 0, onlyPublished: Boolean = false, syncAllData: Boolean = false) {
        val (sourceKey, targetKey, targetDbId) = extractSyncTarget(targetIndex) ?: run {
            showToast("No target DB configured in Admin Settings")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningSync = true) }
            ApiClient.compareDatabases(sourceKey, targetKey, targetDbId, onlyPublished, syncAllData).onSuccess { diffs ->
                _uiState.update {
                    it.copy(
                        isRunningSync = false,
                        syncDiffs = diffs,
                        syncLogs = listOf("Compared ${diffs.size} collection(s)") + it.syncLogs
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isRunningSync = false, syncLogs = listOf("Compare failed: ${err.message}") + it.syncLogs)
                }
                showToast("Compare failed: ${err.message}")
            }
        }
    }

    fun pushDatabaseSync(
        mode: String = "changed",
        targetIndex: Int = 0,
        onlyPublished: Boolean = false,
        syncAllData: Boolean = false,
        specificIds: Map<String, List<String>>? = null
    ) {
        val (sourceKey, targetKey, targetDbId) = extractSyncTarget(targetIndex) ?: run {
            showToast("No target DB configured in Admin Settings")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningSync = true) }
            ApiClient.pushSync(sourceKey, targetKey, targetDbId, mode, onlyPublished, syncAllData, specificIds).onSuccess { json ->
                val logsArr = json.optJSONArray("logs")
                val serverLogs = (0 until (logsArr?.length() ?: 0)).map { logsArr!!.optString(it) }
                _uiState.update {
                    it.copy(
                        isRunningSync = false,
                        syncLogs = (serverLogs.ifEmpty { listOf("Push ($mode) completed") }) + it.syncLogs
                    )
                }
                showToast("Database push ($mode) finished")
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isRunningSync = false, syncLogs = listOf("Push error: ${err.message}") + it.syncLogs)
                }
                showToast("Sync push failed: ${err.message}")
            }
        }
    }

    fun pullDatabaseSync(
        mode: String = "missing",
        targetIndex: Int = 0,
        onlyPublished: Boolean = false,
        syncAllData: Boolean = false,
        specificIds: Map<String, List<String>>? = null
    ) {
        val (sourceKey, targetKey, targetDbId) = extractSyncTarget(targetIndex) ?: run {
            showToast("No target DB configured in Admin Settings")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningSync = true) }
            ApiClient.pullSync(sourceKey, targetKey, targetDbId, mode, onlyPublished, syncAllData, specificIds).onSuccess { json ->
                val logsArr = json.optJSONArray("logs")
                val serverLogs = (0 until (logsArr?.length() ?: 0)).map { logsArr!!.optString(it) }
                _uiState.update {
                    it.copy(
                        isRunningSync = false,
                        syncLogs = (serverLogs.ifEmpty { listOf("Pull ($mode) completed") }) + it.syncLogs
                    )
                }
                showToast("Database pull ($mode) finished")
                loadAllAdminData(isManualRefresh = true)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isRunningSync = false, syncLogs = listOf("Pull error: ${err.message}") + it.syncLogs)
                }
                showToast("Sync pull failed: ${err.message}")
            }
        }
    }
}
