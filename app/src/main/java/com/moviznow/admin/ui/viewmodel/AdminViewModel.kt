package com.moviznow.admin.ui.viewmodel

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.firebase.MovizNowFirebase
import com.moviznow.admin.data.model.AiVerifyBanner
import com.moviznow.admin.data.model.AppCollection
import com.moviznow.admin.data.model.AppNotification
import com.moviznow.admin.data.model.AppSettings
import com.moviznow.admin.data.model.BankEmailPreview
import com.moviznow.admin.data.model.CatalogErrorLink
import com.moviznow.admin.data.model.ContactsComparisonReport
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.EmailNotificationPrefs
import com.moviznow.admin.data.model.EmailSettingsConfig
import com.moviznow.admin.data.model.ExpiryCheckResult
import com.moviznow.admin.data.model.ExtractedLinkCandidate
import com.moviznow.admin.data.model.FcmNotificationPrefs
import com.moviznow.admin.data.model.Genre
import com.moviznow.admin.data.model.GmailStatusResult
import com.moviznow.admin.data.model.GoogleContactsConfig
import com.moviznow.admin.data.model.IncomeRecord
import com.moviznow.admin.data.model.Language
import com.moviznow.admin.data.model.LinkDef
import com.moviznow.admin.data.model.MovieRequestRecord
import com.moviznow.admin.data.model.NotificationPreferences
import com.moviznow.admin.data.model.NotificationTemplate
import com.moviznow.admin.data.model.OrderRecord
import com.moviznow.admin.data.model.Quality
import com.moviznow.admin.data.model.ReportedLinkRecord
import com.moviznow.admin.data.model.SmtpTestResult
import com.moviznow.admin.data.model.SyncDiffSummary
import com.moviznow.admin.data.model.SyncStatusResult
import com.moviznow.admin.data.model.TmdbDetailedMetadata
import com.moviznow.admin.data.model.TmdbSearchResult
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.data.model.UserReview
import com.moviznow.admin.data.model.WhatsAppLookupResult
import com.moviznow.admin.data.model.WhitelistEntry
import com.moviznow.admin.data.remote.ApiClient
import com.moviznow.admin.data.remote.BatchLinkHealthItem
import com.moviznow.admin.data.remote.GoogleContactsManager
import com.moviznow.admin.data.repository.AdminRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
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

    val contentList: List<ContentItem> = emptyList(),
    val genres: List<Genre> = emptyList(),
    val languages: List<Language> = emptyList(),
    val qualities: List<Quality> = emptyList(),
    val collections: List<AppCollection> = emptyList(),

    val orders: List<OrderRecord> = emptyList(),
    val aiVerifyingOrderId: String? = null,
    val aiVerifyBanner: AiVerifyBanner? = null,
    val gmailStatus: GmailStatusResult? = null,
    val isCheckingGmail: Boolean = false,
    val isDisconnectingGmail: Boolean = false,
    val bankEmailsPreview: List<BankEmailPreview> = emptyList(),
    val isTestingBankSearch: Boolean = false,

    val movieRequests: List<MovieRequestRecord> = emptyList(),
    val reportedLinks: List<ReportedLinkRecord> = emptyList(),
    val incomeRecords: List<IncomeRecord> = emptyList(),
    val notificationHistory: List<AppNotification> = emptyList(),
    val notificationTemplates: List<NotificationTemplate> = emptyList(),
    val isCheckingExpiry: Boolean = false,
    val expiryCheckResult: ExpiryCheckResult? = null,
    val appSettings: AppSettings = AppSettings(),
    val rawSettingsData: Map<String, Any?> = emptyMap(),
    val isTestingSmtp: Boolean = false,
    val smtpTestResult: SmtpTestResult? = null,

    val tmdbResults: List<TmdbSearchResult> = emptyList(),
    val isSearchingTmdb: Boolean = false,
    val extractedLinks: List<ExtractedLinkCandidate> = emptyList(),
    val isExtractingLinks: Boolean = false,

    val isScanningCatalogLinks: Boolean = false,
    val linkScanProgress: Int = 0,
    val linkScanTotal: Int = 0,
    val catalogErrorLinks: List<CatalogErrorLink> = emptyList(),

    val syncStatus: SyncStatusResult? = null,
    val syncDiffs: List<SyncDiffSummary> = emptyList(),
    val syncLogs: List<String> = emptyList(),
    val isRunningSync: Boolean = false,
    val linkCheckOutput: String? = null,

    val fcmRegisteredUids: Set<String> = emptySet(),
    val fcmRegisteredEmails: Set<String> = emptySet(),
    val whitelistEntries: List<WhitelistEntry> = emptyList(),
    val isLoadingWhitelist: Boolean = false,
    val userReviews: List<UserReview> = emptyList(),
    val chunkMetaDoc: Map<String, Any?> = emptyMap(),
    val isLoadingChunkMeta: Boolean = false,
    val isSavingChunkMeta: Boolean = false,
    val googleContactsConfig: GoogleContactsConfig = GoogleContactsConfig(),
    val contactsReport: ContactsComparisonReport? = null,
    val isComparingContacts: Boolean = false,
    val isSyncingContacts: Boolean = false,
    val contactsSyncProgress: String? = null,
    val singleSyncingUserId: String? = null
) {
    val pendingChangesCount: Int get() = pendingUserUpdates.size
    val pendingOrdersCount: Int get() = orders.count { it.status == "pending" }
    val pendingRequestsCount: Int get() = movieRequests.count { it.status == "pending" }
    val pendingReportedLinksCount: Int get() = reportedLinks.count { it.status == "pending" }

    fun isOrderAutoApprovalSupported(order: OrderRecord): Boolean {
        if (!order.allowAutoApproval) return false
        if (!order.paymentMethodId.isNullOrBlank()) {
            val bank = appSettings.bankAccounts.find { it.id == order.paymentMethodId }
            if (bank != null && !bank.allowAutoApproval) return false
        } else if (!order.senderBank.isNullOrBlank()) {
            val bank = appSettings.bankAccounts.find { it.name.equals(order.senderBank, ignoreCase = true) }
            if (bank != null && !bank.allowAutoApproval) return false
        }
        return true
    }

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
            return counts.values.sortedByDescending { it.clicks }.take(10)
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

    // ==================== AUTHENTICATION (EMAIL, GOOGLE, WHATSAPP) ====================

    private fun checkExistingSession() {
        viewModelScope.launch {
            MovizNowFirebase.verifyConnection()
            // Also preload support settings so Login screen has support WhatsApp number if needed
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
                val nextStep = if (lookup.hasPassword) {
                    WhatsAppAuthStep.PASSWORD_LOGIN
                } else {
                    WhatsAppAuthStep.SET_INITIAL_PASSWORD
                }
                _uiState.update {
                    it.copy(
                        isLoggingIn = false,
                        whatsappLookup = lookup,
                        whatsappStep = nextStep,
                        authError = null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isLoggingIn = false, authError = err.message ?: "Phone lookup failed.")
                }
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
                _uiState.update {
                    it.copy(isLoggingIn = false, authError = err.message ?: "Incorrect password.")
                }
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
                    val tokenRes = repo.signInWithCustomToken(customToken)
                    tokenRes.onSuccess { profile ->
                        _uiState.update {
                            it.copy(
                                isLoggingIn = false,
                                currentAdmin = profile,
                                authError = null,
                                whatsappStep = WhatsAppAuthStep.PHONE_INPUT,
                                whatsappLookup = null
                            )
                        }
                        loadAllAdminData()
                        return@onSuccess
                    }.onFailure { err ->
                        _uiState.update { it.copy(isLoggingIn = false, authError = err.message) }
                    }
                } else {
                    val pwRes = repo.signInWithWhatsAppPassword(lookup.standardizedPhone, lookup.email, password)
                    pwRes.onSuccess { profile ->
                        _uiState.update {
                            it.copy(
                                isLoggingIn = false,
                                currentAdmin = profile,
                                authError = null,
                                whatsappStep = WhatsAppAuthStep.PHONE_INPUT,
                                whatsappLookup = null
                            )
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
            val verifyRes = ApiClient.verifyLoginOtp(uid, otp)
            verifyRes.onSuccess { json ->
                val verifyToken = json.optString("verifyToken")
                val setupRes = ApiClient.completePhonePasswordSetup(uid, lookup.standardizedPhone, newPassword, verifyToken)
                setupRes.onSuccess { setupJson ->
                    val customToken = setupJson.optString("customToken").takeIf { it.isNotBlank() && it != "null" }
                    if (customToken != null) {
                        repo.signInWithCustomToken(customToken).onSuccess { profile ->
                            _uiState.update {
                                it.copy(
                                    isLoggingIn = false,
                                    currentAdmin = profile,
                                    whatsappStep = WhatsAppAuthStep.PHONE_INPUT,
                                    whatsappLookup = null
                                )
                            }
                            loadAllAdminData()
                        }.onFailure { e ->
                            _uiState.update { it.copy(isLoggingIn = false, authError = e.message) }
                        }
                    } else {
                        repo.signInWithWhatsAppPassword(lookup.standardizedPhone, lookup.email, newPassword).onSuccess { profile ->
                            _uiState.update {
                                it.copy(
                                    isLoggingIn = false,
                                    currentAdmin = profile,
                                    whatsappStep = WhatsAppAuthStep.PHONE_INPUT,
                                    whatsappLookup = null
                                )
                            }
                            loadAllAdminData()
                        }.onFailure { e ->
                            _uiState.update { it.copy(isLoggingIn = false, authError = e.message) }
                        }
                    }
                }.onFailure { e ->
                    _uiState.update { it.copy(isLoggingIn = false, authError = e.message) }
                }
            }.onFailure { e ->
                _uiState.update { it.copy(isLoggingIn = false, authError = e.message ?: "Invalid OTP") }
            }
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
            val res = repo.sendPasswordResetEmail(email)
            res.onSuccess {
                _uiState.update {
                    it.copy(isLoggingIn = false, authInfoMessage = "Password reset link sent to $email")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isLoggingIn = false, authError = err.message ?: "Failed to send reset link.")
                }
            }
        }
    }

    fun resetWhatsAppFlow() {
        _uiState.update {
            it.copy(
                whatsappStep = WhatsAppAuthStep.PHONE_INPUT,
                whatsappLookup = null,
                authError = null,
                authInfoMessage = null
            )
        }
    }

    fun signOut() {
        scanJob?.cancel()
        repo.signOut()
        _uiState.value = AdminUiState(isCheckingAuth = false)
    }

    private fun webTabIdsFor(dest: AdminNavDestination): List<String> = when (dest) {
        AdminNavDestination.DASHBOARD -> listOf("Dashboard")
        AdminNavDestination.USERS -> listOf("Users")
        AdminNavDestination.USER_MANAGERS -> listOf("UserManagers")
        AdminNavDestination.SELECTED_CONTENT -> listOf("SelectedContent")
        AdminNavDestination.ORDERS -> listOf("Orders")
        AdminNavDestination.CONTENT -> listOf("Content", "Collections")
        AdminNavDestination.ERROR_LINKS -> listOf("ErrorLinks")
        AdminNavDestination.REQUESTS_REPORTS -> listOf("Requests", "ReportedLinks")
        AdminNavDestination.NOTIFICATIONS -> listOf("Notifications")
        AdminNavDestination.ANALYTICS_INCOME -> listOf("Analytics", "Income")
        AdminNavDestination.SETTINGS_SYNC -> listOf("Sync")
    }

    fun allowedDestinations(): List<AdminNavDestination> {
        val role = _uiState.value.currentAdmin?.role ?: return emptyList()
        val settings = _uiState.value.appSettings
        val hidden = settings.hiddenAdminTabs
        val order = settings.adminTabsOrder

        val baseList = when (role) {
            "content_manager" -> listOf(AdminNavDestination.CONTENT)
            "user_manager" -> listOf(AdminNavDestination.USERS)
            "manager" -> listOf(AdminNavDestination.CONTENT, AdminNavDestination.USERS)
            "owner" -> AdminNavDestination.entries
            else -> AdminNavDestination.entries
        }

        val visible = if (role == "owner") {
            baseList
        } else {
            baseList.filterNot { dest ->
                val ids = webTabIdsFor(dest)
                ids.all { hidden.contains(it) }
            }
        }

        return visible.sortedWith(
            compareBy<AdminNavDestination> { dest ->
                val indices = webTabIdsFor(dest).map { order.indexOf(it) }.filter { it >= 0 }
                indices.minOrNull() ?: Int.MAX_VALUE
            }.thenBy { it.ordinal }
        )
    }

    fun setManagedByFilter(managerUid: String?) {
        _uiState.update { it.copy(managedByFilterUid = managerUid) }
    }

    // ==================== DATA LOADING ====================

    fun loadAllAdminData(isManualRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                if (isManualRefresh) it.copy(isRefreshing = true) else it.copy(isLoading = true)
            }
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
                val fcmRegDef = async { runCatching { repo.fetchFcmRegistry() }.getOrDefault(emptySet<String>() to emptySet<String>()) }
                val reviewsDef = async { runCatching { repo.fetchUserReviews() }.getOrDefault(emptyList()) }
                val gContactsDef = async { runCatching { GoogleContactsManager.fetchGoogleContactsConfig() }.getOrDefault(GoogleContactsConfig()) }

                val users = usersDef.await()
                val rawContent = contentDef.await()
                val usersByUid = users.associateBy { it.uid }
                val content = rawContent.map { item ->
                    val adder = item.addedBy?.let { usersByUid[it] }
                    if (adder != null) {
                        item.copy(
                            addedByName = item.addedByName ?: adder.effectiveName,
                            addedByRole = item.addedByRole ?: adder.role
                        )
                    } else item
                }
                val genres = genresDef.await()
                val langs = langsDef.await()
                val quals = qualsDef.await()
                val colls = collsDef.await()
                val incomes = incomeDef.await()
                val notifHistory = notifHistDef.await()
                val notifTemplates = notifTplDef.await()
                val settingsPair = settingsDef.await()
                val fcmReg = fcmRegDef.await()
                val reviews = reviewsDef.await()
                val gContactsCfg = gContactsDef.await()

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
                        fcmRegisteredUids = fcmReg.first,
                        fcmRegisteredEmails = fcmReg.second,
                        userReviews = reviews,
                        googleContactsConfig = gContactsCfg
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
                    map[key] = req.copy(
                        id = key,
                        userId = req.userId.ifBlank { u.uid },
                        userName = req.userName.ifBlank { u.effectiveName },
                        userEmail = req.userEmail.ifBlank { u.email },
                        requestedBy = listOf(u.uid),
                        requestCount = 1
                    )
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

    // ==================== USER MANAGEMENT ====================

    fun queueUserUpdate(uid: String, fields: Map<String, Any?>) {
        _uiState.update { state ->
            val updatedUsers = state.users.map { u ->
                if (u.uid != uid) u else applyLocalFields(u, fields)
            }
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

    @Suppress("UNCHECKED_CAST")
    private fun applyLocalFields(u: UserProfile, fields: Map<String, Any?>): UserProfile {
        val nextRaw = u.rawFields.toMutableMap()
        fields.forEach { (k, v) ->
            if (v == "__DELETE_FIELD__") nextRaw.remove(k) else nextRaw[k] = v
        }

        val notifPrefsMap = fields["notificationPreferences"] as? Map<*, *>
        val nextNotifPrefs = if (notifPrefsMap != null) {
            val fcmMap = notifPrefsMap["fcm"] as? Map<*, *>
            val emailMap = notifPrefsMap["email"] as? Map<*, *>
            NotificationPreferences(
                fcm = FcmNotificationPrefs(
                    enabled = (fcmMap?.get("enabled") as? Boolean) ?: u.notificationPreferences.fcm.enabled,
                    newContent = (fcmMap?.get("newContent") as? Boolean) ?: u.notificationPreferences.fcm.newContent,
                    membershipAlerts = (fcmMap?.get("membershipAlerts") as? Boolean) ?: u.notificationPreferences.fcm.membershipAlerts,
                    orders = (fcmMap?.get("orders") as? Boolean) ?: u.notificationPreferences.fcm.orders
                ),
                email = EmailNotificationPrefs(
                    enabled = (emailMap?.get("enabled") as? Boolean) ?: u.notificationPreferences.email.enabled,
                    loginAlerts = (emailMap?.get("loginAlerts") as? Boolean) ?: u.notificationPreferences.email.loginAlerts,
                    newContent = (emailMap?.get("newContent") as? Boolean) ?: u.notificationPreferences.email.newContent,
                    membershipAlerts = (emailMap?.get("membershipAlerts") as? Boolean) ?: u.notificationPreferences.email.membershipAlerts,
                    orders = (emailMap?.get("orders") as? Boolean) ?: u.notificationPreferences.email.orders
                )
            )
        } else u.notificationPreferences

        fun strField(key: String, fallback: String?): String? {
            if (!fields.containsKey(key)) return fallback
            val v = fields[key]?.toString()
            return if (v == "__DELETE_FIELD__") null else v
        }

        val nextEmail = strField("email", u.email).orEmpty()
        val updated = u.copy(
            email = nextEmail,
            isGoogleUser = nextEmail.isNotBlank() && !nextEmail.endsWith("@moviznow.com"),
            role = fields["role"]?.toString() ?: u.role,
            status = fields["status"]?.toString() ?: u.status,
            previousStatus = strField("previousStatus", u.previousStatus),
            expiryDate = strField("expiryDate", u.expiryDate),
            conshare = (fields["conshare"] as? Boolean) ?: u.conshare,
            displayName = strField("displayName", u.displayName).orEmpty(),
            phone = strField("phone", u.phone),
            city = strField("city", u.city),
            gender = strField("gender", u.gender),
            dob = strField("dob", u.dob),
            preferredLanguage = strField("preferredLanguage", u.preferredLanguage),
            referredBy = strField("referredBy", u.referredBy),
            assignedContent = (fields["assignedContent"] as? List<String>) ?: u.assignedContent,
            permissions = (fields["permissions"] as? List<String>) ?: u.permissions,
            isUserManager = (fields["isUserManager"] as? Boolean) ?: u.isUserManager,
            managedBy = strField("managedBy", u.managedBy),
            watchLater = (fields["watchLater"] as? List<String>) ?: u.watchLater,
            favorites = (fields["favorites"] as? List<String>) ?: u.favorites,
            sessionsCount = (fields["sessionsCount"] as? Number)?.toInt() ?: u.sessionsCount,
            timeSpent = (fields["timeSpent"] as? Number)?.toLong() ?: u.timeSpent,
            emailNotificationsEnabled = (fields["emailNotificationsEnabled"] as? Boolean) ?: u.emailNotificationsEnabled,
            isFcmDisabled = (fields["isFcmDisabled"] as? Boolean) ?: u.isFcmDisabled,
            notification = strField("notification", u.notification),
            notificationPreferences = nextNotifPrefs,
            rawFields = nextRaw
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

    fun saveUserEditWithCascade(
        originalUser: UserProfile,
        updates: Map<String, Any?>,
        notifyIfExpiryChanged: Boolean = true
    ) {
        val bulkMap = mutableMapOf<String, MutableMap<String, Any?>>()
        val mainFields = updates.toMutableMap()

        val newStatus = mainFields["status"]?.toString() ?: originalUser.status
        val newExpiry = if (mainFields.containsKey("expiryDate")) {
            val raw = mainFields["expiryDate"]?.toString()
            if (raw == "__DELETE_FIELD__") null else raw
        } else originalUser.expiryDate

        if (newStatus == "active") {
            mainFields["expiryNoticeSent"] = false
            mainFields["expiryNoticeSentDate"] = "__DELETE_FIELD__"
            mainFields["lastExpiryNoticeFor"] = "__DELETE_FIELD__"
            mainFields["lastExpiryNoticeSentAt"] = "__DELETE_FIELD__"
        }
        bulkMap[originalUser.uid] = mainFields

        val newIsManager = (mainFields["isUserManager"] as? Boolean) ?: originalUser.isUserManager
        val newRole = mainFields["role"]?.toString() ?: originalUser.role
        val wasMgr = originalUser.isUserManager || originalUser.role == "user_manager" || originalUser.role == "manager"
        val isNowMgr = newIsManager || newRole == "user_manager" || newRole == "manager"

        val managedUsers = _uiState.value.users.filter { it.managedBy == originalUser.uid }
        if (wasMgr && !isNowMgr && managedUsers.isNotEmpty()) {
            managedUsers.forEach { mu ->
                if (mu.status != "pending") {
                    bulkMap[mu.uid] = mutableMapOf(
                        "status" to "expired",
                        "previousStatus" to mu.status.ifBlank { "active" }
                    )
                }
            }
        } else if (!wasMgr && isNowMgr && managedUsers.isNotEmpty()) {
            managedUsers.forEach { mu ->
                if (mu.status == "expired") {
                    val isExp = !mu.expiryDate.isNullOrBlank() && mu.expiryDate != "Lifetime" && ChunkCodec.isUserExpired(mu.expiryDate)
                    val restored = mu.previousStatus?.takeIf { it.isNotBlank() } ?: if (isExp) "expired" else "active"
                    bulkMap[mu.uid] = mutableMapOf(
                        "status" to restored,
                        "previousStatus" to "__DELETE_FIELD__"
                    )
                }
            }
        }

        queueBulkUserUpdates(bulkMap)

        if (notifyIfExpiryChanged && newExpiry != originalUser.expiryDate && !newExpiry.isNullOrBlank()) {
            val adminName = _uiState.value.currentAdmin?.effectiveName ?: "Admin"
            viewModelScope.launch {
                ApiClient.notifyMembershipUpdate(
                    userId = originalUser.uid,
                    userEmail = mainFields["email"]?.toString() ?: originalUser.email,
                    userDisplayName = mainFields["displayName"]?.toString() ?: originalUser.displayName,
                    newExpiryDate = newExpiry,
                    previousExpiryDate = originalUser.expiryDate,
                    role = newRole,
                    status = newStatus,
                    adminName = adminName
                )
            }
        }
    }

    fun createOrClaimManualUser(
        email: String,
        displayName: String,
        phone: String?,
        city: String?,
        role: String,
        status: String,
        expiryDate: String?,
        claimUserUid: String? = null
    ) {
        val currentAdmin = _uiState.value.currentAdmin ?: return
        val isManagerRole = currentAdmin.role == "user_manager" || currentAdmin.role == "manager"
        val stdPhone = ChunkCodec.standardizePhone(phone)
        val cleanEmail = email.trim().lowercase(Locale.US)

        viewModelScope.launch {
            try {
                if (!claimUserUid.isNullOrBlank()) {
                    val target = _uiState.value.users.find { it.uid == claimUserUid }
                    if (target == null) {
                        showToast("Selected pending user not found")
                        return@launch
                    }
                    val oneMonthExpiry = ChunkCodec.extendExpiryIso(null, 1)
                    val fields = mutableMapOf<String, Any?>(
                        "managedBy" to currentAdmin.uid,
                        "status" to "active",
                        "expiryDate" to oneMonthExpiry
                    )
                    if (displayName.isNotBlank()) fields["displayName"] = displayName.trim()
                    if (!city.isNullOrBlank()) fields["city"] = city.trim()
                    queueUserUpdate(target.uid, fields)
                    showToast("Claimed ${target.effectiveName} under your management (staged for sync)")
                    return@launch
                }

                // Check for existing user by phone or email for Admin/Owner
                val existing = _uiState.value.users.find { u ->
                    val phoneMatch = stdPhone.isNotBlank() && ChunkCodec.standardizePhone(u.phone) == stdPhone
                    val emailMatch = cleanEmail.isNotBlank() && u.email.trim().lowercase(Locale.US) == cleanEmail
                    phoneMatch || emailMatch
                }

                if (existing != null) {
                    if (isManagerRole) {
                        showToast("This user already exists in the system.")
                        return@launch
                    }
                    val updates = mutableMapOf<String, Any?>(
                        "displayName" to displayName.trim().ifBlank { existing.displayName },
                        "role" to role,
                        "status" to status
                    )
                    if (stdPhone.isNotBlank()) updates["phone"] = stdPhone
                    if (!city.isNullOrBlank()) updates["city"] = city.trim()
                    if (!expiryDate.isNullOrBlank()) updates["expiryDate"] = ChunkCodec.toPktEndOfDayIso(expiryDate)
                    queueUserUpdate(existing.uid, updates)
                    if (stdPhone.isNotBlank() && !existing.isWhitelisted) {
                        runCatching { repo.toggleWhitelistPhone(stdPhone, existing.uid, true) }
                    }
                    showToast("Updated existing account ${existing.effectiveName} (staged for sync)")
                } else {
                    val managedBy = if (isManagerRole) currentAdmin.uid else null
                    val created = repo.createManualUser(
                        email = email,
                        displayName = displayName,
                        phone = phone,
                        city = city,
                        role = role,
                        status = status,
                        expiryDate = expiryDate,
                        managedBy = managedBy
                    )
                    _uiState.update { it.copy(users = listOf(created) + it.users) }
                    showToast("Created ${created.effectiveName} & whitelisted")
                }
            } catch (e: Exception) {
                showToast("User save failed: ${e.message}")
            }
        }
    }

    fun mergeUsers(user1: UserProfile, user2: UserProfile) {
        val adminUid = _uiState.value.currentAdmin?.uid ?: return
        viewModelScope.launch {
            try {
                val mergedEmail = if (user1.email.isNotBlank() && !user1.email.endsWith("@moviznow.com")) {
                    user1.email
                } else if (user2.email.isNotBlank() && !user2.email.endsWith("@moviznow.com")) {
                    user2.email
                } else {
                    user1.email.ifBlank { user2.email }
                }
                val mergedPhone = user1.phone?.takeIf { it.isNotBlank() } ?: user2.phone
                val mergedTimeSpent = user1.timeSpent + user2.timeSpent
                val mergedSessions = user1.sessionsCount + user2.sessionsCount

                val exp1 = user1.expiryDate
                val exp2 = user2.expiryDate
                val mergedExpiry: String? = when {
                    exp1 == "Lifetime" || exp2 == "Lifetime" -> "Lifetime"
                    !exp1.isNullOrBlank() && !exp2.isNullOrBlank() -> {
                        val ms1 = ChunkCodec.parseIsoMillis(exp1) ?: 0L
                        val ms2 = ChunkCodec.parseIsoMillis(exp2) ?: 0L
                        if (ms1 >= ms2) exp1 else exp2
                    }
                    else -> exp1 ?: exp2
                }
                val mergedStatus = if (user1.status == "active" || user2.status == "active") {
                    "active"
                } else if (!mergedExpiry.isNullOrBlank() && (mergedExpiry == "Lifetime" || !ChunkCodec.isUserExpired(mergedExpiry))) {
                    "active"
                } else {
                    user1.status.ifBlank { user2.status }
                }

                val mergedAssigned = (user1.assignedContent + user2.assignedContent).distinct()
                val mergedFavs = (user1.favorites + user2.favorites).distinct()
                val mergedWatchLater = (user1.watchLater + user2.watchLater).distinct()
                val mergedRole = if (user1.role == "user" && user2.role != "user") user2.role else user1.role

                val mergedFields = mutableMapOf<String, Any?>(
                    "email" to mergedEmail,
                    "role" to mergedRole,
                    "status" to mergedStatus,
                    "timeSpent" to mergedTimeSpent,
                    "sessionsCount" to mergedSessions,
                    "assignedContent" to mergedAssigned,
                    "favorites" to mergedFavs,
                    "watchLater" to mergedWatchLater
                )
                if (!mergedPhone.isNullOrBlank()) mergedFields["phone"] = mergedPhone
                if (!mergedExpiry.isNullOrBlank()) mergedFields["expiryDate"] = mergedExpiry
                if (user1.displayName.isBlank() && user2.displayName.isNotBlank()) mergedFields["displayName"] = user2.displayName
                if (user1.photoURL.isNullOrBlank() && !user2.photoURL.isNullOrBlank()) mergedFields["photoURL"] = user2.photoURL
                if (user1.city.isNullOrBlank() && !user2.city.isNullOrBlank()) mergedFields["city"] = user2.city
                if (user1.gender.isNullOrBlank() && !user2.gender.isNullOrBlank()) mergedFields["gender"] = user2.gender
                if (user1.dob.isNullOrBlank() && !user2.dob.isNullOrBlank()) mergedFields["dob"] = user2.dob
                if (user1.fcmToken.isNullOrBlank() && !user2.fcmToken.isNullOrBlank()) mergedFields["fcmToken"] = user2.fcmToken

                runCatching { repo.reassignContentAddedBy(user2.uid, user1.uid) }
                val phonesToRemove = listOfNotNull(user2.phone?.takeIf { it.isNotBlank() && it != mergedPhone })
                repo.deleteUsersImmediate(listOf(user2.uid), adminUid, phonesToRemove)

                val nextPending = _uiState.value.pendingUserUpdates.toMutableMap().apply {
                    remove(user2.uid)
                    val cur = (this[user1.uid] ?: emptyMap()).toMutableMap()
                    cur.putAll(mergedFields)
                    this[user1.uid] = cur
                }

                _uiState.update { state ->
                    state.copy(
                        users = state.users
                            .filterNot { it.uid == user2.uid }
                            .map { if (it.uid == user1.uid) applyLocalFields(it, mergedFields) else it },
                        pendingUserUpdates = nextPending
                    )
                }
                showToast("Merged ${user2.effectiveName} into ${user1.effectiveName}. Tap Sync Pending to persist!")
            } catch (e: Exception) {
                showToast("Merge failed: ${e.message}")
            }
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
                        users = state.users.map {
                            if (it.uid == user.uid) it.copy(isWhitelisted = targetState) else it
                        }
                    )
                }
                showToast(if (targetState) "Phone whitelisted" else "Removed from whitelist")
            } catch (e: Exception) {
                showToast("Whitelist update failed: ${e.message}")
            }
        }
    }

    fun loadWhitelistEntries() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingWhitelist = true) }
            try {
                val entries = repo.fetchWhitelistEntries(_uiState.value.users)
                _uiState.update { it.copy(isLoadingWhitelist = false, whitelistEntries = entries) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoadingWhitelist = false) }
                showToast("Whitelist load failed: ${e.message}")
            }
        }
    }

    fun addWhitelistPhone(rawPhone: String) {
        val std = ChunkCodec.standardizePhone(rawPhone)
        if (std.isBlank() || std.filter { it.isDigit() }.length < 10) {
            showToast("Enter a valid phone number")
            return
        }
        viewModelScope.launch {
            try {
                val matchedUser = _uiState.value.users.find { ChunkCodec.standardizePhone(it.phone) == std }
                repo.toggleWhitelistPhone(std, matchedUser?.uid, true)
                _uiState.update { state ->
                    state.copy(
                        users = state.users.map {
                            if (ChunkCodec.standardizePhone(it.phone) == std) it.copy(isWhitelisted = true) else it
                        }
                    )
                }
                loadWhitelistEntries()
                showToast("Whitelisted $std")
            } catch (e: Exception) {
                showToast("Add whitelist failed: ${e.message}")
            }
        }
    }

    fun removeWhitelistEntry(entry: WhitelistEntry) {
        viewModelScope.launch {
            try {
                repo.removeWhitelistEntry(entry.rawEntry.ifBlank { entry.phone })
                _uiState.update { state ->
                    state.copy(
                        users = state.users.map {
                            if (ChunkCodec.standardizePhone(it.phone) == entry.phone) it.copy(isWhitelisted = false) else it
                        }
                    )
                }
                loadWhitelistEntries()
                showToast("Removed ${entry.phone} from whitelist")
            } catch (e: Exception) {
                showToast("Remove failed: ${e.message}")
            }
        }
    }

    fun loadChunkMetaDoc() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingChunkMeta = true) }
            try {
                val doc = repo.fetchChunkMetaDoc()
                _uiState.update { it.copy(isLoadingChunkMeta = false, chunkMetaDoc = doc) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoadingChunkMeta = false) }
                showToast("ChunkMeta load error: ${e.message}")
            }
        }
    }

    fun saveChunkMetaDoc(updatedFields: Map<String, Any?>, deletedKeys: Set<String>, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingChunkMeta = true) }
            try {
                repo.saveChunkMetaDoc(updatedFields, deletedKeys)
                val refreshed = repo.fetchChunkMetaDoc()
                _uiState.update { it.copy(isSavingChunkMeta = false, chunkMetaDoc = refreshed) }
                showToast("chunk_meta/versions saved to Firestore")
                onDone()
            } catch (e: Exception) {
                _uiState.update { it.copy(isSavingChunkMeta = false) }
                showToast("Save ChunkMeta error: ${e.message}")
            }
        }
    }

    fun updateSingleUserMovieRequest(uid: String, req: MovieRequestRecord, newStatus: String) {
        viewModelScope.launch {
            try {
                val db = MovizNowFirebase.db
                val u = _uiState.value.users.find { it.uid == uid } ?: return@launch
                val targetTitle = req.title.lowercase(Locale.US).trim()
                val updatedList = u.movieRequests.map { r ->
                    buildMap<String, Any> {
                        put("title", r.title)
                        put("type", r.type)
                        put("status", if (r.title.lowercase(Locale.US).trim() == targetTitle && r.type == req.type) newStatus else r.status)
                        put("createdAt", r.createdAt)
                        r.year?.let { put("year", it) }
                        r.adminComment?.let { put("adminComment", it) }
                        r.linkedContentId?.let { put("linkedContentId", it) }
                    }
                }
                db.collection("users").document(uid).update("movieRequests", updatedList).await()
                val localReqs = u.movieRequests.map {
                    if (it.title.lowercase(Locale.US).trim() == targetTitle && it.type == req.type) it.copy(status = newStatus) else it
                }
                _uiState.update { state ->
                    val nextUsers = state.users.map { if (it.uid == uid) it.copy(movieRequests = localReqs) else it }
                    state.copy(users = nextUsers, movieRequests = aggregateMovieRequests(nextUsers))
                }
                showToast("Request marked $newStatus")
            } catch (e: Exception) {
                showToast("Update request failed: ${e.message}")
            }
        }
    }

    fun deleteSingleUserMovieRequest(uid: String, req: MovieRequestRecord) {
        viewModelScope.launch {
            try {
                val db = MovizNowFirebase.db
                val u = _uiState.value.users.find { it.uid == uid } ?: return@launch
                val targetTitle = req.title.lowercase(Locale.US).trim()
                val remaining = u.movieRequests.filterNot {
                    it.title.lowercase(Locale.US).trim() == targetTitle && it.type == req.type
                }
                val serialized = remaining.map { r ->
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
                db.collection("users").document(uid).update("movieRequests", serialized).await()
                _uiState.update { state ->
                    val nextUsers = state.users.map { if (it.uid == uid) it.copy(movieRequests = remaining) else it }
                    state.copy(users = nextUsers, movieRequests = aggregateMovieRequests(nextUsers))
                }
                showToast("Request removed")
            } catch (e: Exception) {
                showToast("Delete request failed: ${e.message}")
            }
        }
    }

    fun adminResetUserPassword(
        user: UserProfile,
        newPassword: String?,
        requirePasswordReset: Boolean,
        clearPassword: Boolean,
        onResult: ((Boolean, String?) -> Unit)? = null
    ) {
        val adminUid = _uiState.value.currentAdmin?.uid ?: return
        viewModelScope.launch {
            val res = ApiClient.adminResetPassword(
                uid = user.uid,
                adminUid = adminUid,
                newPassword = newPassword,
                requirePasswordReset = requirePasswordReset,
                clearPassword = clearPassword
            )
            res.onSuccess { json ->
                val msg = json.optString("message").ifBlank { "Password updated" }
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
                onResult?.invoke(true, msg)
            }.onFailure { err ->
                val errMsg = err.message ?: "Failed to update password"
                showToast("Password reset failed: $errMsg")
                onResult?.invoke(false, errMsg)
            }
        }
    }

    fun deleteUser(uid: String) {
        deleteUsers(listOf(uid))
    }

    fun deleteUsers(uids: List<String>) {
        if (uids.isEmpty()) return
        val adminUid = _uiState.value.currentAdmin?.uid ?: return
        val phonesToRemove = _uiState.value.users
            .filter { uids.contains(it.uid) && !it.phone.isNullOrBlank() }
            .mapNotNull { it.phone }
        viewModelScope.launch {
            try {
                repo.deleteUsersImmediate(uids, adminUid, phonesToRemove)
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

    fun notifyUserMembershipEmail(
        user: UserProfile,
        onResult: ((Boolean, String) -> Unit)? = null
    ) {
        if (user.email.isBlank() || user.email.endsWith("@moviznow.com")) {
            val msg = "No valid Gmail/email on this account"
            showToast(msg)
            onResult?.invoke(false, msg)
            return
        }
        viewModelScope.launch {
            val res = ApiClient.sendUserStatusEmail(
                userId = user.uid,
                email = user.email,
                displayName = user.effectiveName,
                status = user.status,
                role = user.role,
                expiryDate = user.expiryDate
            )
            res.onSuccess {
                val msg = "Status email sent to ${user.email}"
                showToast(msg)
                onResult?.invoke(true, msg)
            }.onFailure { err ->
                val msg = err.message ?: "Failed to send email"
                showToast("Email failed: $msg")
                onResult?.invoke(false, msg)
            }
        }
    }

    // ==================== GOOGLE CONTACTS COMPARE & SYNC ====================

    fun refreshGoogleContactsConfig() {
        viewModelScope.launch {
            runCatching { GoogleContactsManager.fetchGoogleContactsConfig() }
                .onSuccess { cfg -> _uiState.update { it.copy(googleContactsConfig = cfg) } }
        }
    }

    fun compareGoogleContacts(usersToCompare: List<UserProfile>? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isComparingContacts = true) }
            val tokenRes = GoogleContactsManager.getValidAccessToken()
            val token = tokenRes.getOrElse { err ->
                _uiState.update { it.copy(isComparingContacts = false) }
                showToast(err.message ?: "Google Contacts token unavailable")
                return@launch
            }
            val targets = (usersToCompare ?: _uiState.value.users)
                .filter { it.role != "owner" && (!it.phone.isNullOrBlank() || (it.email.isNotBlank() && !it.email.endsWith("@moviznow.com"))) }
            val reportRes = GoogleContactsManager.compareUsersWithGoogleContacts(targets, token)
            reportRes.onSuccess { report ->
                _uiState.update { it.copy(isComparingContacts = false, contactsReport = report) }
                refreshGoogleContactsConfig()
            }.onFailure { err ->
                _uiState.update { it.copy(isComparingContacts = false) }
                showToast("Compare contacts failed: ${err.message}")
            }
        }
    }

    fun syncGoogleContactsBatch(usersToSync: List<UserProfile>, onDone: () -> Unit = {}) {
        if (usersToSync.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingContacts = true, contactsSyncProgress = "Authorizing...") }
            val token = GoogleContactsManager.getValidAccessToken().getOrElse { err ->
                _uiState.update { it.copy(isSyncingContacts = false, contactsSyncProgress = null) }
                showToast(err.message ?: "Google Contacts token unavailable")
                return@launch
            }
            val result = GoogleContactsManager.batchSyncUsersContacts(usersToSync, token) { done, total ->
                _uiState.update { it.copy(contactsSyncProgress = "$done / $total processed") }
            }
            _uiState.update { it.copy(isSyncingContacts = false, contactsSyncProgress = null) }
            showToast("Contacts Sync: ${result.created} created, ${result.updated} updated, ${result.failed} failed")
            refreshGoogleContactsConfig()
            compareGoogleContacts()
            onDone()
        }
    }

    fun syncPendingGoogleContactsQueue() {
        val pendingIds = _uiState.value.googleContactsConfig.pendingSyncUids.toSet()
        if (pendingIds.isEmpty()) {
            showToast("No pending Google Contacts in queue")
            return
        }
        val targets = _uiState.value.users.filter { pendingIds.contains(it.uid) }
        if (targets.isEmpty()) {
            viewModelScope.launch {
                pendingIds.forEach { GoogleContactsManager.removeFromPendingContactsSync(it) }
                refreshGoogleContactsConfig()
                showToast("Cleared stale pending sync queue")
            }
            return
        }
        syncGoogleContactsBatch(targets)
    }

    fun syncSingleUserGoogleContact(user: UserProfile) {
        viewModelScope.launch {
            _uiState.update { it.copy(singleSyncingUserId = user.uid) }
            val token = GoogleContactsManager.getValidAccessToken().getOrElse { err ->
                GoogleContactsManager.addToPendingContactsSync(user, err.message ?: "Token missing")
                _uiState.update { it.copy(singleSyncingUserId = null) }
                refreshGoogleContactsConfig()
                showToast("Queued for sync (token refresh needed): ${err.message}")
                return@launch
            }
            val res = GoogleContactsManager.syncSingleUserContact(user, token)
            _uiState.update { it.copy(singleSyncingUserId = null) }
            if (res.success) {
                val actionWord = if (res.created) "Created" else "Updated"
                showToast("$actionWord contact: ${res.contactName}")
                refreshGoogleContactsConfig()
            } else {
                if (res.isTokenError) {
                    GoogleContactsManager.addToPendingContactsSync(user, res.error ?: "Token error")
                    refreshGoogleContactsConfig()
                }
                showToast("Contact sync failed: ${res.error}")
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

    fun dismissAiVerifyBanner() {
        _uiState.update { it.copy(aiVerifyBanner = null) }
    }

    fun verifyOrderWithAi(order: OrderRecord) {
        viewModelScope.launch {
            _uiState.update { it.copy(aiVerifyingOrderId = order.id, aiVerifyBanner = null) }
            showToast("Running Gemini AI verification...")
            val res = ApiClient.verifyOrderWithAi(order.userId, order.id)
            res.onSuccess { json ->
                val matched = json.optBoolean("matched", false)
                val autoApproved = json.optBoolean("autoApproved", false)
                val verified = (matched && autoApproved) ||
                    json.optBoolean("verified", false) ||
                    json.optBoolean("approved", false)
                val verdictReason = json.optJSONObject("verdict")?.optString("reason")
                    ?.takeIf { it.isNotBlank() && it != "null" }
                val reason = verdictReason
                    ?: json.optString("reason").takeIf { it.isNotBlank() && it != "null" }
                    ?: json.optString("message").takeIf { it.isNotBlank() && it != "null" }
                    ?: json.optString("error").takeIf { it.isNotBlank() && it != "null" }
                    ?: if (verified) "User account updated!" else "No matching bank email found."
                val bannerMsg = if (verified) {
                    "⚡ AI Auto-Approved Order #${order.id.takeLast(8)} (Rs ${order.amount.toInt()}): $reason"
                } else {
                    "AI Result for #${order.id.takeLast(8)}: $reason"
                }
                _uiState.update {
                    it.copy(
                        aiVerifyingOrderId = null,
                        aiVerifyBanner = AiVerifyBanner(orderId = order.id, success = verified, message = bannerMsg)
                    )
                }
                showToast(bannerMsg)
                loadAllAdminData(isManualRefresh = true)
            }.onFailure { err ->
                val errMsg = "AI Verification error: ${err.message}"
                _uiState.update {
                    it.copy(
                        aiVerifyingOrderId = null,
                        aiVerifyBanner = AiVerifyBanner(orderId = order.id, success = false, message = errMsg)
                    )
                }
                showToast(errMsg)
            }
        }
    }

    fun refreshGmailStatus() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingGmail = true) }
            val res = ApiClient.getGmailStatus()
            res.onSuccess { st ->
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
            val res = ApiClient.testBankSearch(paymentDateTime)
            res.onSuccess { list ->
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
            val res = ApiClient.syncGmailToken(token, email)
            res.onSuccess { json ->
                showToast(json.optString("message").ifBlank { "Gmail token synced!" })
                refreshGmailStatus()
            }.onFailure { err ->
                showToast("Gmail sync failed: ${err.message}")
            }
        }
    }

    fun disconnectGmail() {
        viewModelScope.launch {
            _uiState.update { it.copy(isDisconnectingGmail = true) }
            val res = ApiClient.disconnectGmail()
            res.onSuccess {
                _uiState.update {
                    it.copy(
                        isDisconnectingGmail = false,
                        gmailStatus = GmailStatusResult(connected = false, isValid = false, connectedEmail = null)
                    )
                }
                showToast("Gmail disconnected")
            }.onFailure { err ->
                _uiState.update { it.copy(isDisconnectingGmail = false) }
                showToast("Disconnect failed: ${err.message}")
            }
        }
    }

    // ==================== CONTENT, EXTRACTORS & TAXONOMY ====================

    fun saveContent(
        item: ContentItem,
        notifyUsers: Boolean = false,
        addToTrending: Boolean = false,
        addToNewlyAdded: Boolean = false,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                val admin = _uiState.value.currentAdmin
                val maxOrder = _uiState.value.contentList.maxOfOrNull { it.order } ?: 0
                val isNew = item.id.isBlank()
                val existing = if (!isNew) _uiState.value.contentList.find { it.id == item.id } else null
                val promotedFromDraft = existing?.status == "draft" && item.status == "published"
                val prepared = item.copy(
                    addedBy = item.addedBy?.takeIf { it.isNotBlank() } ?: admin?.uid,
                    addedByName = item.addedByName?.takeIf { it.isNotBlank() } ?: admin?.effectiveName,
                    addedByRole = item.addedByRole?.takeIf { it.isNotBlank() } ?: admin?.role,
                    order = when {
                        item.order > 0 && !promotedFromDraft -> item.order
                        isNew || promotedFromDraft -> maxOrder + 1
                        else -> item.order
                    },
                    createdAt = if (promotedFromDraft) ChunkCodec.getNowUtcIso() else item.createdAt
                )
                val saved = repo.saveContentItem(prepared)
                _uiState.update { state ->
                    val exists = state.contentList.any { it.id == saved.id }
                    val updated = if (exists) {
                        state.contentList.map { if (it.id == saved.id) saved else it }
                    } else {
                        listOf(saved) + state.contentList
                    }
                    state.copy(
                        contentList = updated.sortedWith(
                            compareByDescending<ContentItem> { it.order }.thenByDescending { it.createdAt }
                        )
                    )
                }
                if (addToTrending) addToSpecialCollection(saved.id, "trending")
                if (addToNewlyAdded) addToSpecialCollection(saved.id, "newly_added")
                if (notifyUsers && saved.status == "published") {
                    ApiClient.sendNotification(
                        title = "New Release: ${saved.title}",
                        body = "Now streaming on MovizNow (${saved.year}). Tap to watch or download!",
                        targetAudience = "all",
                        targetUserIds = emptyList(),
                        posterUrl = saved.posterUrl.ifBlank { null },
                        contentId = saved.id,
                        contentType = saved.type
                    )
                }
                showToast("${saved.title} saved to Firestore")
                onDone()
            } catch (e: Exception) {
                showToast("Save content error: ${e.message}")
            }
        }
    }

    fun deleteContent(item: ContentItem) {
        viewModelScope.launch {
            try {
                repo.deleteContentItem(item)
                _uiState.update { state ->
                    state.copy(contentList = state.contentList.filterNot { it.id == item.id })
                }
                showToast("Deleted ${item.title}")
            } catch (e: Exception) {
                showToast("Delete failed: ${e.message}")
            }
        }
    }

    fun searchTmdb(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingTmdb = true) }
            val res = ApiClient.searchTmdb(query)
            res.onSuccess { list ->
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

    fun findYoutubeTrailer(title: String, onResult: (String) -> Unit) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val res = ApiClient.searchYoutube("$title official trailer")
            res.onSuccess { json ->
                val url = json.optString("url")
                if (url.isNotBlank()) {
                    onResult(url)
                    showToast("Found trailer: ${json.optString("title")}")
                }
            }.onFailure { err ->
                showToast("YouTube lookup failed: ${err.message}")
            }
        }
    }

    fun fetchImdbDetails(imdbUrlOrId: String, onResult: (title: String?, overview: String?, runtime: String?, genres: List<String>) -> Unit) {
        if (imdbUrlOrId.isBlank()) return
        viewModelScope.launch {
            val res = ApiClient.fetchImdb(imdbUrlOrId)
            res.onSuccess { json ->
                val name = json.optString("name").takeIf { it.isNotBlank() }
                val summary = json.optString("summary")
                    .replace(Regex("<[^>]*>"), "")
                    .trim()
                    .takeIf { it.isNotBlank() }
                val runtimeInt = json.optInt("averageRuntime", json.optInt("runtime", 0))
                val runtimeStr = if (runtimeInt > 0) "${runtimeInt} min" else null
                val genresArr = json.optJSONArray("genres")
                val gList = mutableListOf<String>()
                if (genresArr != null) {
                    for (i in 0 until genresArr.length()) {
                        gList.add(genresArr.optString(i))
                    }
                }
                onResult(name, summary, runtimeStr, gList)
                showToast("IMDb metadata loaded")
            }.onFailure { err ->
                showToast("IMDb fetch failed: ${err.message}")
            }
        }
    }

    fun shortenLinkTinyUrl(url: String, onResult: (String) -> Unit) {
        if (url.isBlank()) return
        viewModelScope.launch {
            val res = ApiClient.shortenTinyUrl(url)
            res.onSuccess { short ->
                onResult(short)
                showToast("Shortened with TinyURL")
            }.onFailure { err ->
                showToast("TinyURL failed: ${err.message}")
            }
        }
    }

    fun extractLinksFromSourceUrl(url: String) {
        if (url.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExtractingLinks = true, extractedLinks = emptyList()) }
            val trimmed = url.trim()
            if (trimmed.contains("mdrive", ignoreCase = true) || trimmed.contains("mdrvie", ignoreCase = true)) {
                val res = ApiClient.extractMDrive(trimmed)
                res.onSuccess { list ->
                    _uiState.update { it.copy(isExtractingLinks = false, extractedLinks = list) }
                    if (list.isEmpty()) showToast("No HubCloud links found on page")
                }.onFailure { err ->
                    _uiState.update { it.copy(isExtractingLinks = false) }
                    showToast("MDrive extract failed: ${err.message}")
                }
            } else {
                val res = ApiClient.extractHubCloud(trimmed, force = true)
                res.onSuccess { json ->
                    val directUrl = json.optString("url").ifBlank { trimmed }
                    val title = json.optString("title").ifBlank { json.optString("original_title") }.ifBlank { "Extracted File" }
                    val size = json.optString("size")
                    val unit = json.optString("unit").ifBlank { "MB" }
                    val candidate = ExtractedLinkCandidate(title = title, url = directUrl, size = size, unit = unit)
                    _uiState.update { it.copy(isExtractingLinks = false, extractedLinks = listOf(candidate)) }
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

    fun fetchTmdbDetailsForEditor(tmdbId: Int, type: String, onResult: (TmdbDetailedMetadata) -> Unit) {
        viewModelScope.launch {
            showToast("Fetching full TMDB metadata...")
            val res = ApiClient.fetchTmdbDetailsFull(tmdbId, type, includeSeasons = true)
            res.onSuccess { meta ->
                onResult(meta)
                showToast("Loaded TMDB details for ${meta.title}")
            }.onFailure { err ->
                showToast("TMDB details failed: ${err.message}")
            }
        }
    }

    fun quickUpdateContentQuality(item: ContentItem, qualityId: String) {
        viewModelScope.launch {
            try {
                val updated = repo.saveContentItem(item.copy(qualityId = qualityId.ifBlank { null }))
                _uiState.update { st ->
                    st.copy(contentList = st.contentList.map { if (it.id == updated.id) updated else it })
                }
                showToast("Quality updated")
            } catch (e: Exception) {
                showToast("Quality update failed: ${e.message}")
            }
        }
    }

    fun bulkUpdateContentStatus(items: List<ContentItem>, newStatus: String) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            try {
                var maxOrder = _uiState.value.contentList.maxOfOrNull { it.order } ?: 0
                val nowIso = ChunkCodec.getNowUtcIso()
                val toSave = items.map { item ->
                    val shouldPromoteOrder = newStatus == "published" && item.status == "draft"
                    item.copy(
                        status = newStatus,
                        order = if (shouldPromoteOrder) ++maxOrder else item.order,
                        createdAt = if (shouldPromoteOrder) nowIso else item.createdAt
                    )
                }
                val saved = repo.batchSaveContentItems(toSave)
                val savedMap = saved.associateBy { it.id }
                _uiState.update { st ->
                    st.copy(
                        contentList = st.contentList.map { savedMap[it.id] ?: it }
                            .sortedWith(compareByDescending<ContentItem> { it.order }.thenByDescending { it.createdAt })
                    )
                }
                showToast("Updated ${saved.size} item(s) to $newStatus")
            } catch (e: Exception) {
                showToast("Bulk update failed: ${e.message}")
            }
        }
    }

    fun bulkDeleteContents(items: List<ContentItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            try {
                repo.deleteMultipleContents(items)
                val deletedIds = items.map { it.id }.toSet()
                _uiState.update { st ->
                    st.copy(contentList = st.contentList.filterNot { deletedIds.contains(it.id) })
                }
                showToast("Deleted ${items.size} item(s)")
            } catch (e: Exception) {
                showToast("Bulk delete failed: ${e.message}")
            }
        }
    }

    fun saveContentOrderAdjustments(reordered: List<ContentItem>, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                val origMap = _uiState.value.contentList.associateBy { it.id }
                val changed = reordered.filter { item -> origMap[item.id]?.order != item.order }
                if (changed.isEmpty()) {
                    showToast("No order changes to save")
                    onDone()
                    return@launch
                }
                val saved = repo.batchSaveContentItems(changed)
                val savedMap = saved.associateBy { it.id }
                _uiState.update { st ->
                    st.copy(
                        contentList = st.contentList.map { savedMap[it.id] ?: it }
                            .sortedWith(compareByDescending<ContentItem> { it.order }.thenByDescending { it.createdAt })
                    )
                }
                showToast("Saved order for ${saved.size} item(s)")
                onDone()
            } catch (e: Exception) {
                showToast("Save order failed: ${e.message}")
            }
        }
    }

    private fun sizeMb(link: LinkDef): Double {
        val num = link.size.replace(",", "").toDoubleOrNull() ?: 0.0
        val u = link.unit.uppercase(Locale.US)
        return when {
            u.contains("TB") -> num * 1_000_000.0
            u.contains("GB") -> num * 1000.0
            else -> num
        }
    }

    private fun mergeLinksLists(a: List<LinkDef>, b: List<LinkDef>): List<LinkDef> {
        val map = linkedMapOf<String, LinkDef>()
        (a + b).forEach { l ->
            val url = l.url.trim()
            if (url.isNotBlank() && !map.containsKey(url)) {
                map[url] = l
            }
        }
        return map.values.sortedBy { sizeMb(it) }
    }

    fun mergeContentItems(
        itemsToMerge: List<ContentItem>,
        finalTitle: String,
        finalYear: Int,
        onDone: () -> Unit = {}
    ) {
        if (itemsToMerge.size < 2) return
        viewModelScope.launch {
            try {
                val sorted = itemsToMerge.sortedBy { ChunkCodec.parseIsoMillis(it.createdAt) ?: Long.MAX_VALUE }
                var base = sorted.first()
                val duplicates = sorted.drop(1)
                duplicates.forEach { dup ->
                    val mergedGenres = (base.genreIds + dup.genreIds).distinct()
                    val mergedLangs = (base.languageIds + dup.languageIds).distinct()
                    val mergedCast = (base.cast + dup.cast).distinct()
                    val mergedTrailers = (base.trailers + dup.trailers).distinctBy { it.url.trim() }
                    val mergedMovieLinks = mergeLinksLists(base.movieLinks, dup.movieLinks)
                    val mergedFullZip = mergeLinksLists(base.fullSeasonZip, dup.fullSeasonZip)
                    val mergedFullMkv = mergeLinksLists(base.fullSeasonMkv, dup.fullSeasonMkv)

                    val seasonMap = base.seasons.associateBy { it.seasonNumber }.toMutableMap()
                    dup.seasons.forEach { ds ->
                        val ex = seasonMap[ds.seasonNumber]
                        if (ex == null) {
                            seasonMap[ds.seasonNumber] = ds
                        } else {
                            val epMap = ex.episodes.associateBy { it.episodeNumber }.toMutableMap()
                            ds.episodes.forEach { dep ->
                                val eEx = epMap[dep.episodeNumber]
                                epMap[dep.episodeNumber] = if (eEx == null) dep else eEx.copy(
                                    title = dep.title.ifBlank { eEx.title },
                                    description = dep.description.ifBlank { eEx.description },
                                    duration = dep.duration.ifBlank { eEx.duration },
                                    airDate = dep.airDate ?: eEx.airDate,
                                    isUpcoming = eEx.isUpcoming && dep.isUpcoming,
                                    links = mergeLinksLists(eEx.links, dep.links)
                                )
                            }
                            seasonMap[ds.seasonNumber] = ex.copy(
                                title = ds.title.ifBlank { ex.title },
                                year = ds.year ?: ex.year,
                                airDate = ds.airDate ?: ex.airDate,
                                trailerUrl = ds.trailerUrl.ifBlank { ex.trailerUrl },
                                folderLink = ds.folderLink.ifBlank { ex.folderLink },
                                zipLinks = mergeLinksLists(ex.zipLinks, ds.zipLinks),
                                mkvLinks = mergeLinksLists(ex.mkvLinks, ds.mkvLinks),
                                episodes = epMap.values.sortedBy { it.episodeNumber }
                            )
                        }
                    }

                    base = base.copy(
                        secondTitle = dup.secondTitle?.takeIf { it.isNotBlank() } ?: base.secondTitle,
                        description = dup.description.ifBlank { base.description },
                        posterUrl = dup.posterUrl.ifBlank { base.posterUrl },
                        backdropUrl = dup.backdropUrl?.takeIf { it.isNotBlank() } ?: base.backdropUrl,
                        trailerUrl = dup.trailerUrl.ifBlank { base.trailerUrl },
                        trailerTitle = dup.trailerTitle?.takeIf { it.isNotBlank() } ?: base.trailerTitle,
                        sampleUrl = dup.sampleUrl?.takeIf { it.isNotBlank() } ?: base.sampleUrl,
                        imdbLink = dup.imdbLink?.takeIf { it.isNotBlank() } ?: base.imdbLink,
                        imdbRating = dup.imdbRating?.takeIf { it.isNotBlank() } ?: base.imdbRating,
                        qualityId = dup.qualityId?.takeIf { it.isNotBlank() } ?: base.qualityId,
                        releaseDate = dup.releaseDate?.takeIf { it.isNotBlank() } ?: base.releaseDate,
                        runtime = dup.runtime?.takeIf { it.isNotBlank() } ?: base.runtime,
                        country = dup.country?.takeIf { it.isNotBlank() } ?: base.country,
                        ottPlatform = dup.ottPlatform?.takeIf { it.isNotBlank() } ?: base.ottPlatform,
                        subtitles = base.subtitles || dup.subtitles,
                        genreIds = mergedGenres,
                        languageIds = mergedLangs,
                        cast = mergedCast,
                        trailers = mergedTrailers,
                        movieLinks = mergedMovieLinks,
                        fullSeasonZip = mergedFullZip,
                        fullSeasonMkv = mergedFullMkv,
                        seasons = seasonMap.values.sortedBy { it.seasonNumber }
                    )
                }

                val maxOrder = _uiState.value.contentList.maxOfOrNull { it.order } ?: base.order
                val finalMerged = base.copy(
                    title = finalTitle.trim().ifBlank { base.title },
                    year = finalYear,
                    order = maxOrder + 1
                )

                val saved = repo.saveContentItem(finalMerged)
                repo.deleteMultipleContents(duplicates)
                val removedIds = duplicates.map { it.id }.toSet()
                _uiState.update { st ->
                    st.copy(
                        contentList = st.contentList
                            .filterNot { removedIds.contains(it.id) }
                            .map { if (it.id == saved.id) saved else it }
                            .sortedWith(compareByDescending<ContentItem> { it.order }.thenByDescending { it.createdAt })
                    )
                }
                showToast("Merged ${itemsToMerge.size} items into ${saved.title}")
                onDone()
            } catch (e: Exception) {
                showToast("Merge failed: ${e.message}")
            }
        }
    }

    fun batchEnrichContentsTmdb(
        items: List<ContentItem>,
        onProgress: (done: Int, total: Int, currentTitle: String) -> Unit,
        onComplete: (enrichedCount: Int) -> Unit
    ) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val allGenres = _uiState.value.genres
            val updatedItems = mutableListOf<ContentItem>()
            items.forEachIndexed { idx, item ->
                onProgress(idx, items.size, item.title)
                val cleanTitle = item.title
                    .replace(Regex("\\s*\\((19|20)\\d{2}\\)\\s*"), " ")
                    .trim()
                val searchRes = ApiClient.searchTmdb(cleanTitle).getOrNull().orEmpty()
                val match = searchRes.firstOrNull {
                    it.type == item.type && it.year == item.year
                } ?: searchRes.firstOrNull {
                    it.type == item.type
                } ?: searchRes.firstOrNull()

                if (match != null) {
                    val details = ApiClient.fetchTmdbDetailsFull(match.id, item.type, includeSeasons = item.type == "series").getOrNull()
                    if (details != null) {
                        val matchedGenreIds = details.genreNames.mapNotNull { gn ->
                            allGenres.find { g ->
                                g.name.equals(gn, ignoreCase = true) ||
                                    (gn.contains("Science Fiction", ignoreCase = true) && g.name.contains("Sci", ignoreCase = true)) ||
                                    (gn.equals("History", ignoreCase = true) && g.name.equals("Historical", ignoreCase = true))
                            }?.id
                        }
                        val mergedSeasons = if (item.type == "series" && details.seasons.isNotEmpty()) {
                            val existingMap = item.seasons.associateBy { it.seasonNumber }
                            val tmdbMap = details.seasons.associateBy { it.seasonNumber }
                            (existingMap.keys + tmdbMap.keys).sorted().map { sn ->
                                val ex = existingMap[sn]
                                val tm = tmdbMap[sn]
                                when {
                                    ex == null -> tm!!
                                    tm == null -> ex
                                    else -> {
                                        val exEpMap = ex.episodes.associateBy { it.episodeNumber }
                                        val tmEpMap = tm.episodes.associateBy { it.episodeNumber }
                                        val mergedEps = (exEpMap.keys + tmEpMap.keys).sorted().map { en ->
                                            val eEx = exEpMap[en]
                                            val eTm = tmEpMap[en]
                                            when {
                                                eEx == null -> eTm!!
                                                eTm == null -> eEx
                                                else -> eEx.copy(
                                                    title = eEx.title.ifBlank { eTm.title },
                                                    description = eEx.description.ifBlank { eTm.description },
                                                    duration = eEx.duration.ifBlank { eTm.duration },
                                                    airDate = eEx.airDate ?: eTm.airDate,
                                                    isUpcoming = if (eEx.links.isNotEmpty()) false else (eEx.isUpcoming || eTm.isUpcoming)
                                                )
                                            }
                                        }
                                        ex.copy(
                                            title = ex.title.ifBlank { tm.title },
                                            year = ex.year ?: tm.year,
                                            airDate = ex.airDate ?: tm.airDate,
                                            episodes = mergedEps
                                        )
                                    }
                                }
                            }
                        } else item.seasons

                        val enriched = item.copy(
                            secondTitle = item.secondTitle?.takeIf { it.isNotBlank() } ?: details.secondTitle,
                            description = item.description.ifBlank { details.overview },
                            posterUrl = item.posterUrl.ifBlank { details.posterUrl },
                            backdropUrl = item.backdropUrl?.takeIf { it.isNotBlank() } ?: details.backdropUrl.ifBlank { null },
                            trailerUrl = item.trailerUrl.ifBlank { details.trailerUrl },
                            imdbLink = item.imdbLink?.takeIf { it.isNotBlank() } ?: details.imdbLink,
                            imdbRating = item.imdbRating?.takeIf { it.isNotBlank() } ?: details.imdbRating,
                            releaseDate = item.releaseDate?.takeIf { it.isNotBlank() } ?: details.releaseDate.ifBlank { null },
                            runtime = item.runtime?.takeIf { it.isNotBlank() } ?: details.runtime,
                            country = item.country?.takeIf { it.isNotBlank() } ?: details.country,
                            ottPlatform = item.ottPlatform?.takeIf { it.isNotBlank() } ?: details.ottPlatform,
                            cast = if (item.cast.isNotEmpty()) item.cast else details.cast,
                            genreIds = if (item.genreIds.isNotEmpty()) item.genreIds else matchedGenreIds,
                            seasons = mergedSeasons
                        )
                        updatedItems.add(enriched)
                    }
                }
                onProgress(idx + 1, items.size, item.title)
            }

            if (updatedItems.isNotEmpty()) {
                runCatching {
                    val saved = repo.batchSaveContentItems(updatedItems)
                    val savedMap = saved.associateBy { it.id }
                    _uiState.update { st ->
                        st.copy(contentList = st.contentList.map { savedMap[it.id] ?: it })
                    }
                }
            }
            showToast("Batch TMDB enrich complete: ${updatedItems.size}/${items.size} updated")
            onComplete(updatedItems.size)
        }
    }

    fun resolveTelegramLink(url: String, onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            onResult(ApiClient.resolveTelegramUrl(url))
        }
    }

    fun checkContentUrlsHealth(
        urls: List<String>,
        force: Boolean = true,
        onResult: (Result<Map<String, BatchLinkHealthItem>>) -> Unit
    ) {
        viewModelScope.launch {
            if (urls.isEmpty()) {
                onResult(Result.success(emptyMap()))
                return@launch
            }
            val merged = mutableMapOf<String, BatchLinkHealthItem>()
            urls.distinct().chunked(20).forEach { chunk ->
                val res = ApiClient.checkLinksBatch(chunk, force)
                res.onSuccess { merged.putAll(it) }
                    .onFailure {
                        onResult(Result.failure(it))
                        return@launch
                    }
            }
            onResult(Result.success(merged))
        }
    }

    fun extractDirectLinkAndSize(rawUrl: String, onResult: (url: String, size: String?, unit: String?) -> Unit) {
        viewModelScope.launch {
            val res = ApiClient.extractHubCloud(rawUrl, force = true)
            res.onSuccess { json ->
                val url = json.optString("url").ifBlank { rawUrl }
                val size = json.optString("size").takeIf { it.isNotBlank() && it != "null" }
                val unit = json.optString("unit").takeIf { it.isNotBlank() && it != "null" }
                onResult(url, size, unit)
            }.onFailure {
                onResult(rawUrl, null, null)
            }
        }
    }

    fun prepareContentShareText(
        content: ContentItem,
        mode: String, // "whatsapp" | "standard"
        selectedSeasonNumbers: List<Int>?,
        onResult: (text: String?, error: String?) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val genresMap = _uiState.value.genres.associateBy { it.id }
                val langsMap = _uiState.value.languages.associateBy { it.id }
                val qualsMap = _uiState.value.qualities.associateBy { it.id }

                val contentLangs = content.languageIds.mapNotNull { langsMap[it]?.name }
                val contentGenres = content.genreIds.mapNotNull { genresMap[it]?.name }.joinToString(", ")
                val qualityName = content.qualityId?.let { qualsMap[it]?.name }.orEmpty()

                val aliasPrefix = run {
                    val rawPhone = _uiState.value.appSettings.supportNumber.ifBlank { "3416286423" }
                    val digits = rawPhone.filter { it.isDigit() }
                    when {
                        digits.length >= 10 && digits.startsWith("923") -> digits.substring(2)
                        digits.length >= 11 && digits.startsWith("03") -> digits.substring(1)
                        else -> digits.ifBlank { "3416286423" }
                    }
                }

                suspend fun processLink(link: LinkDef): LinkDef {
                    val raw = link.url.trim()
                    if (raw.isBlank() || raw.lowercase(Locale.US).contains("<html")) return link.copy(url = "")
                    val extracted = ApiClient.extractDirectLinkFast(raw)
                    val isPixel = extracted.contains("pixeldrain", ignoreCase = true) || extracted.contains("pixel.drain", ignoreCase = true) || extracted.contains("pixeldra.in", ignoreCase = true)
                    val stillExtractable = extracted.contains("hubcloud", ignoreCase = true) || extracted.contains("gdflix", ignoreCase = true) || extracted.contains("hubdrive", ignoreCase = true)
                    val tiny = if (!isPixel && !stillExtractable && extracted.length > 100) {
                        link.tinyUrl?.takeIf { it.startsWith("http") } ?: ApiClient.shortenTinyUrl(extracted, aliasPrefix).getOrNull()
                    } else null
                    return link.copy(url = extracted, tinyUrl = tiny)
                }

                fun sortLinksForShare(list: List<LinkDef>): List<LinkDef> {
                    return list.filter { it.url.isNotBlank() && !it.url.lowercase(Locale.US).contains("<html") }
                        .sortedWith(compareBy<LinkDef> { l ->
                            val nm = l.name.lowercase(Locale.US)
                            val ur = l.url.lowercase(Locale.US)
                            when {
                                nm.contains("pixeldrain") || ur.contains("pixeldrain") -> 1
                                nm.contains("fsl") || ur.contains("fsl") || nm.contains("server 2") || nm.contains("server2") -> 2
                                else -> 3
                            }
                        }.thenBy { sizeMb(it) })
                }

                if (mode == "whatsapp") {
                    val cUpper = (content.country ?: "").uppercase(Locale.US)
                    val origin = when {
                        cUpper.contains("INDIA") || cUpper == "IN" -> when {
                            contentLangs.size >= 2 -> contentLangs[1]
                            contentLangs.size == 1 -> contentLangs[0]
                            else -> "Indian"
                        }
                        cUpper.isNotBlank() -> countryDemonym(content.country.orEmpty())
                        else -> ""
                    }
                    if (origin.isBlank() && contentLangs.isEmpty()) {
                        onResult(null, "Country or Language is required for WhatsApp sharing.")
                        return@launch
                    }
                    val typeStr = if (content.type == "movie") {
                        "Movie"
                    } else {
                        val sel = (selectedSeasonNumbers ?: emptyList()).sorted()
                        when (sel.size) {
                            0 -> "Series"
                            1 -> "Season ${sel[0]}"
                            2 -> "Season ${sel[0]},${sel[1]}"
                            else -> "Season ${sel.first()}-${sel.last()}"
                        }
                    }
                    val partsStr = listOf(origin, contentGenres, typeStr).filter { it.isNotBlank() }.joinToString(" ")
                    val secTitle = content.secondTitle?.takeIf {
                        it.isNotBlank() && !it.equals(content.title, ignoreCase = true) && it.all { ch -> ch.code < 256 }
                    }?.let { " – $it" }.orEmpty()

                    val sb = StringBuilder("*${content.title}$secTitle ${content.year}*\n$partsStr")
                    if (qualityName.isNotBlank()) sb.append("\n📺 Quality: $qualityName")
                    if (contentLangs.isNotEmpty()) sb.append("\n🗣️ Languages: ${contentLangs.joinToString(", ")}")

                    if (content.type == "movie") {
                        val processed = sortLinksForShare(content.movieLinks.map { processLink(it) })
                        if (processed.isNotEmpty()) {
                            sb.append("\n\n📥 *Download Links:*\n")
                            processed.forEach { l ->
                                val finalUrl = l.tinyUrl ?: l.url
                                sb.append("▪️ ${l.name.ifBlank { "Download" }} (${l.size}${l.unit})\n$finalUrl\n")
                            }
                        }
                    } else {
                        val seasonsToShare = if (selectedSeasonNumbers.isNullOrEmpty()) content.seasons
                        else content.seasons.filter { selectedSeasonNumbers.contains(it.seasonNumber) }

                        seasonsToShare.forEach { s ->
                            sb.append("\n\n📺 *Season ${s.seasonNumber} (${s.year ?: content.year})*\n")
                            val zipLinks = sortLinksForShare(s.zipLinks.map { processLink(it) })
                            val mkvLinks = sortLinksForShare(s.mkvLinks.map { processLink(it) })
                            if (zipLinks.isNotEmpty()) {
                                sb.append("📦 *Full Season ZIP:*\n")
                                zipLinks.forEach { l ->
                                    sb.append("  ▪️ ${l.name} (${l.size}${l.unit})\n  ${l.tinyUrl ?: l.url}\n")
                                }
                            }
                            if (mkvLinks.isNotEmpty()) {
                                sb.append("\n🎞️ *Full Season MKV:*\n")
                                mkvLinks.forEach { l ->
                                    sb.append("  ▪️ ${l.name} (${l.size}${l.unit})\n  ${l.tinyUrl ?: l.url}\n")
                                }
                            }
                            val availEps = s.episodes.filter { !it.isUpcoming && it.links.any { l -> l.url.isNotBlank() } }
                            if (availEps.isNotEmpty()) {
                                sb.append("\n🎬 *Episodes:*\n")
                                availEps.forEach { ep ->
                                    sb.append("E${ep.episodeNumber}: ${ep.title.ifBlank { "Episode ${ep.episodeNumber}" }}\n")
                                    sortLinksForShare(ep.links.map { processLink(it) }).forEach { l ->
                                        sb.append("  ▪️ ${l.name} (${l.size}${l.unit}): ${l.tinyUrl ?: l.url}\n")
                                    }
                                }
                            }
                        }
                    }
                    val watchUrl = "${ApiClient.getBaseUrl()}/movie/${content.id}"
                    sb.append("\n\n🌐 *Watch / Stream Online:*\n$watchUrl")
                    val ch = _uiState.value.appSettings.whatsappChannelLink
                    if (ch.isNotBlank()) sb.append("\n\n📢 *Join WhatsApp Channel:*\n$ch")
                    onResult(sb.toString().trim(), null)
                } else {
                    val sb = StringBuilder()
                    sb.append("🎬 *${content.title}* (${content.year})\n")
                    if (!content.secondTitle.isNullOrBlank()) sb.append("Also Known As: ${content.secondTitle}\n")
                    sb.append("Type: ${if (content.type == "series") "Series" else "Movie"}\n")
                    if (contentGenres.isNotBlank()) sb.append("🎭 Genres: $contentGenres\n")
                    if (contentLangs.isNotEmpty()) sb.append("🗣️ Languages: ${contentLangs.joinToString(", ")}\n")
                    if (qualityName.isNotBlank()) sb.append("📺 Quality: $qualityName\n")
                    if (!content.releaseDate.isNullOrBlank()) sb.append("📅 Release: ${content.releaseDate}\n")
                    if (!content.imdbLink.isNullOrBlank()) sb.append("⭐ IMDb: ${content.imdbLink}\n")
                    if (content.trailerUrl.isNotBlank()) sb.append("🎥 Trailer: ${content.trailerUrl}\n")
                    if (content.cast.isNotEmpty()) sb.append("👥 Cast: ${content.cast.joinToString(", ")}\n")
                    if (content.description.isNotBlank()) sb.append("\n📝 ${content.description}\n")
                    sb.append("\n🌐 Watch on ${_uiState.value.appSettings.headerText}: ${ApiClient.getBaseUrl()}/movie/${content.id}")
                    onResult(sb.toString().trim(), null)
                }
            } catch (e: Exception) {
                onResult(null, e.message ?: "Share preparation failed")
            }
        }
    }

    private fun countryDemonym(countryStr: String): String {
        val c = countryStr.lowercase(Locale.US)
        return when {
            c.contains("united states") || c == "us" || c == "usa" -> "American"
            c.contains("korea") || c == "kr" -> "Korean"
            c.contains("united kingdom") || c == "uk" || c.contains("britain") -> "British"
            c.contains("japan") || c == "jp" -> "Japanese"
            c.contains("china") || c == "cn" -> "Chinese"
            c.contains("france") || c == "fr" -> "French"
            c.contains("germany") || c == "de" -> "German"
            c.contains("spain") || c == "es" -> "Spanish"
            c.contains("italy") || c == "it" -> "Italian"
            c.contains("canada") || c == "ca" -> "Canadian"
            c.contains("australia") || c == "au" -> "Australian"
            c.contains("turkey") || c == "tr" -> "Turkish"
            c.contains("thailand") || c == "th" -> "Thai"
            c.contains("mexico") || c == "mx" -> "Mexican"
            c.contains("brazil") || c == "br" -> "Brazilian"
            else -> countryStr.split(" ").joinToString(" ") { w ->
                w.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
            }
        }
    }

    fun sendContentEmailAlert(
        content: ContentItem,
        customMessage: String,
        onComplete: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val eligibleUsers = _uiState.value.users.filter { u ->
                val email = u.email.trim().lowercase(Locale.US)
                val validEmail = email.contains("@") && !email.endsWith("@moviznow.com")
                val enabled = u.emailNotificationsEnabled &&
                    u.notificationPreferences.email.enabled &&
                    u.notificationPreferences.email.newContent
                validEmail && enabled
            }.sortedBy { u ->
                ChunkCodec.parseIsoMillis(u.lastActive) ?: ChunkCodec.parseIsoMillis(u.createdAt) ?: 0L
            }.take(50)

            val emails = eligibleUsers.map { it.email.trim() }
            val res = ApiClient.sendMovieEmailNotification(
                contentId = content.id,
                title = content.title,
                secondTitle = content.secondTitle,
                posterUrl = content.posterUrl,
                description = content.description,
                year = content.year,
                type = content.type,
                customMessage = customMessage.trim(),
                targetEmails = emails
            )
            res.onSuccess { json ->
                val msg = json.optString("message").ifBlank { "Email alert sent to ${emails.size} user(s)!" }
                showToast(msg)
                onComplete(true, msg)
            }.onFailure { err ->
                val msg = err.message ?: "Failed to send email alert"
                showToast(msg)
                onComplete(false, msg)
            }
        }
    }

    fun addToSpecialCollection(contentId: String, type: String) {
        viewModelScope.launch {
            try {
                val targetTitle = if (type == "trending") "Trending" else "Newly Added"
                val existing = _uiState.value.collections.find { it.title.equals(targetTitle, ignoreCase = true) }
                val updatedCol = if (existing != null) {
                    val nextIds = listOf(contentId) + existing.contentIds.filterNot { it == contentId }
                    existing.copy(contentIds = nextIds)
                } else {
                    AppCollection(
                        id = "col_${System.currentTimeMillis()}",
                        title = targetTitle,
                        description = if (type == "trending") "Trending releases" else "Newly added releases",
                        contentIds = listOf(contentId),
                        order = _uiState.value.collections.size + 1
                    )
                }
                repo.saveCollection(updatedCol)
                _uiState.update { it.copy(collections = repo.fetchCollections()) }
                showToast("Added to $targetTitle")
            } catch (e: Exception) {
                showToast("Failed to update collection: ${e.message}")
            }
        }
    }

    fun refreshCollections() {
        viewModelScope.launch {
            try {
                val cols = repo.fetchCollections()
                _uiState.update { it.copy(collections = cols) }
                showToast("Collections refreshed (${cols.size})")
            } catch (e: Exception) {
                showToast("Refresh failed: ${e.message}")
            }
        }
    }

    fun buildCatalogExportJson(): String {
        val arr = JSONArray()
        _uiState.value.contentList.forEach { item ->
            arr.put(JSONObject(ChunkCodec.minifyContent(item)))
        }
        return arr.toString(2)
    }

    fun triggerGithubExport(repoPath: String, pat: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val res = ApiClient.triggerGithubWorkflowDispatch(repoPath, pat)
            res.onSuccess {
                showToast("GitHub export workflow triggered!")
                onResult(true, "Workflow triggered on $repoPath")
            }.onFailure { err ->
                val msg = err.message ?: "Failed to trigger GitHub workflow"
                showToast(msg)
                onResult(false, msg)
            }
        }
    }

    // ==================== CATALOG ERROR LINKS SCANNER ====================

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
                        allTargets.add(
                            ScanTarget(
                                uid = "${content.id}_mov_$idx",
                                content = content,
                                listType = "movie",
                                seasonIndex = null,
                                episodeIndex = null,
                                linkIndex = idx,
                                location = "Movie Link",
                                link = lnk
                            )
                        )
                    }
                } else {
                    content.seasons.forEachIndexed { sIdx, s ->
                        s.zipLinks.forEachIndexed { lIdx, lnk ->
                            allTargets.add(
                                ScanTarget(
                                    uid = "${content.id}_s${sIdx}_zip_$lIdx",
                                    content = content,
                                    listType = "zip",
                                    seasonIndex = sIdx,
                                    episodeIndex = null,
                                    linkIndex = lIdx,
                                    location = "S${s.seasonNumber} ZIP",
                                    link = lnk
                                )
                            )
                        }
                        s.mkvLinks.forEachIndexed { lIdx, lnk ->
                            allTargets.add(
                                ScanTarget(
                                    uid = "${content.id}_s${sIdx}_mkv_$lIdx",
                                    content = content,
                                    listType = "mkv",
                                    seasonIndex = sIdx,
                                    episodeIndex = null,
                                    linkIndex = lIdx,
                                    location = "S${s.seasonNumber} MKV",
                                    link = lnk
                                )
                            )
                        }
                        s.episodes.forEachIndexed { eIdx, ep ->
                            ep.links.forEachIndexed { lIdx, lnk ->
                                allTargets.add(
                                    ScanTarget(
                                        uid = "${content.id}_s${sIdx}_e${eIdx}_$lIdx",
                                        content = content,
                                        listType = "episode",
                                        seasonIndex = sIdx,
                                        episodeIndex = eIdx,
                                        linkIndex = lIdx,
                                        location = "S${s.seasonNumber} E${ep.episodeNumber}",
                                        link = lnk
                                    )
                                )
                            }
                        }
                    }
                }
            }

            _uiState.update {
                it.copy(
                    isScanningCatalogLinks = true,
                    linkScanProgress = 0,
                    linkScanTotal = allTargets.size,
                    catalogErrorLinks = emptyList()
                )
            }

            val errorsFound = mutableListOf<CatalogErrorLink>()
            errorsFound.clear()
            val urlTargets = mutableListOf<ScanTarget>()
            allTargets.forEach { t ->
                if (t.link.url.isBlank()) {
                    errorsFound.add(
                        CatalogErrorLink(
                            uid = t.uid,
                            contentId = t.content.id,
                            contentTitle = t.content.title,
                            contentType = t.content.type,
                            listType = t.listType,
                            seasonIndex = t.seasonIndex,
                            episodeIndex = t.episodeIndex,
                            linkIndex = t.linkIndex,
                            location = t.location,
                            link = t.link,
                            errorDetail = "Missing URL",
                            category = "Missing URL",
                            createdAt = t.content.createdAt
                        )
                    )
                } else {
                    if (t.link.size.isBlank()) {
                        errorsFound.add(
                            CatalogErrorLink(
                                uid = "${t.uid}_size",
                                contentId = t.content.id,
                                contentTitle = t.content.title,
                                contentType = t.content.type,
                                listType = t.listType,
                                seasonIndex = t.seasonIndex,
                                episodeIndex = t.episodeIndex,
                                linkIndex = t.linkIndex,
                                location = t.location,
                                link = t.link,
                                errorDetail = "Missing Size",
                                category = "Missing Size",
                                createdAt = t.content.createdAt
                            )
                        )
                    }
                    urlTargets.add(t)
                }
            }

            // 2. Batch HTTP probe chunks of 20 URLs via /api/check-links-batch
            val chunkSize = 20
            var processed = allTargets.size - urlTargets.size
            val chunks = urlTargets.chunked(chunkSize)

            for (chunk in chunks) {
                val distinctUrls = chunk.map { it.link.url }.distinct()
                val batchResult = ApiClient.checkLinksBatch(distinctUrls, force)
                batchResult.onSuccess { map ->
                    chunk.forEach { t ->
                        val res = map[t.link.url]
                        if (res != null && !res.ok) {
                            val (fSize, fUnit) = parseFileSizeText(res.fileSizeText)
                            val detail = "${res.statusLabel}: ${res.message}".trim()
                            errorsFound.add(
                                CatalogErrorLink(
                                    uid = t.uid,
                                    contentId = t.content.id,
                                    contentTitle = t.content.title,
                                    contentType = t.content.type,
                                    listType = t.listType,
                                    seasonIndex = t.seasonIndex,
                                    episodeIndex = t.episodeIndex,
                                    linkIndex = t.linkIndex,
                                    location = t.location,
                                    link = t.link,
                                    errorDetail = detail,
                                    category = res.statusLabel.ifBlank { "Broken" },
                                    fetchedSize = fSize,
                                    fetchedUnit = fUnit,
                                    createdAt = t.content.createdAt
                                )
                            )
                        }
                    }
                }.onFailure { err ->
                    chunk.forEach { t ->
                        errorsFound.add(
                            CatalogErrorLink(
                                uid = t.uid,
                                contentId = t.content.id,
                                contentTitle = t.content.title,
                                contentType = t.content.type,
                                listType = t.listType,
                                seasonIndex = t.seasonIndex,
                                episodeIndex = t.episodeIndex,
                                linkIndex = t.linkIndex,
                                location = t.location,
                                link = t.link,
                                errorDetail = err.message ?: "Scan network error",
                                category = "Unavailable",
                                createdAt = t.content.createdAt
                            )
                        )
                    }
                }
                processed += chunk.size
                _uiState.update {
                    it.copy(
                        linkScanProgress = processed.coerceAtMost(allTargets.size),
                        catalogErrorLinks = errorsFound.toList()
                    )
                }
            }

            _uiState.update {
                it.copy(
                    isScanningCatalogLinks = false,
                    linkScanProgress = allTargets.size,
                    catalogErrorLinks = errorsFound.toList()
                )
            }
            showToast("Link scan complete: ${errorsFound.size} issue(s) found")
        }
    }

    private fun parseFileSizeText(raw: String?): Pair<String?, String?> {
        if (raw.isNullOrBlank()) return null to null
        val match = Regex("([0-9]+(?:\\.[0-9]+)?)\\s*(TB|GB|MB|KB)", RegexOption.IGNORE_CASE).find(raw)
        return if (match != null) {
            match.groupValues[1] to match.groupValues[2].uppercase(Locale.US)
        } else {
            val digits = raw.replace(Regex("[^0-9.]"), "").takeIf { it.isNotBlank() }
            digits to (if (digits != null) "MB" else null)
        }
    }

    fun recheckFilteredErrorLinks(targets: List<CatalogErrorLink>) {
        if (_uiState.value.isScanningCatalogLinks || targets.isEmpty()) return
        val checkable = targets.filter { it.link.url.isNotBlank() }
        if (checkable.isEmpty()) {
            showToast("No non-empty URLs in filtered items to re-check")
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(isScanningCatalogLinks = true, linkScanProgress = 0, linkScanTotal = checkable.size)
            }
            val resolvedUids = mutableSetOf<String>()
            val updatedItems = mutableMapOf<String, CatalogErrorLink>()
            var done = 0
            checkable.chunked(20).forEach { chunk ->
                val urls = chunk.map { it.link.url }.distinct()
                ApiClient.checkLinksBatch(urls, force = true).onSuccess { map ->
                    chunk.forEach { errItem ->
                        val res = map[errItem.link.url]
                        if (res != null) {
                            if (res.ok && errItem.category != "Missing Size") {
                                resolvedUids.add(errItem.uid)
                            } else {
                                val (fSize, fUnit) = parseFileSizeText(res.fileSizeText)
                                updatedItems[errItem.uid] = errItem.copy(
                                    errorDetail = if (res.ok) errItem.errorDetail else "${res.statusLabel}: ${res.message}".trim(),
                                    category = if (res.ok) errItem.category else res.statusLabel.ifBlank { "Broken" },
                                    fetchedSize = fSize ?: errItem.fetchedSize,
                                    fetchedUnit = fUnit ?: errItem.fetchedUnit
                                )
                            }
                        }
                    }
                }
                done += chunk.size
                _uiState.update { it.copy(linkScanProgress = done.coerceAtMost(checkable.size)) }
            }
            _uiState.update { st ->
                st.copy(
                    isScanningCatalogLinks = false,
                    catalogErrorLinks = st.catalogErrorLinks
                        .filterNot { resolvedUids.contains(it.uid) }
                        .map { updatedItems[it.uid] ?: it }
                )
            }
            showToast("Re-checked ${checkable.size} link(s): ${resolvedUids.size} fixed")
        }
    }

    fun extractAndCheckErrorLinkUrl(
        rawUrl: String,
        onResult: (url: String, size: String?, unit: String?, statusNote: String) -> Unit
    ) {
        val url = rawUrl.trim()
        if (url.isBlank()) return
        viewModelScope.launch {
            val health = ApiClient.checkLinkHealth(url, force = true).getOrNull()
            val healthOk = health?.optBoolean("ok", false) == true || health?.optBoolean("working", false) == true
            val healthLabel = health?.optString("statusLabel").orEmpty()
            val healthMsg = health?.optString("message").orEmpty()
            val (hSize, hUnit) = parseFileSizeText(health?.optString("fileSizeText"))

            val lower = url.lowercase(Locale.US)
            val isExtractable = lower.contains("hubcloud") || lower.contains("vcloud") ||
                lower.contains("gdflix") || lower.contains("hubdrive") || lower.contains("hubcdn")
            if (isExtractable) {
                val ext = ApiClient.extractHubCloud(url, force = true).getOrNull()
                val extUrl = ext?.optString("url")?.takeIf { it.isNotBlank() && !it.contains("<html", ignoreCase = true) } ?: url
                val extSize = ext?.optString("size")?.takeIf { it.isNotBlank() && it != "null" } ?: hSize
                val extUnit = ext?.optString("unit")?.takeIf { it.isNotBlank() && it != "null" } ?: hUnit
                val note = if (healthOk) "WORKING" else healthLabel.ifBlank { "Checked" }
                onResult(extUrl, extSize, extUnit, note)
            } else {
                val note = if (healthOk) "WORKING • $healthMsg".trim(' ', '•') else "${healthLabel.ifBlank { "CHECKED" }} • $healthMsg".trim(' ', '•')
                onResult(url, hSize, hUnit, note)
            }
        }
    }

    fun addReplacementLinkFromError(
        errItem: CatalogErrorLink,
        name: String,
        url: String,
        size: String,
        unit: String
    ) {
        viewModelScope.launch {
            val content = _uiState.value.contentList.find { it.id == errItem.contentId } ?: return@launch
            try {
                val newLink = LinkDef(
                    id = "lnk_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
                    name = name.trim().ifBlank { errItem.link.name.ifBlank { "Download" } },
                    url = url.trim(),
                    size = size.trim(),
                    unit = unit.trim().ifBlank { "MB" }
                )
                val saved = repo.addLinkToContent(
                    content = content,
                    listType = errItem.listType,
                    seasonIndex = errItem.seasonIndex,
                    episodeIndex = errItem.episodeIndex,
                    newLink = newLink
                )
                _uiState.update { state ->
                    state.copy(contentList = state.contentList.map { if (it.id == saved.id) saved else it })
                }
                showToast("New link added to ${errItem.contentTitle}")
            } catch (e: Exception) {
                showToast("Add link failed: ${e.message}")
            }
        }
    }

    fun stopCatalogLinkScan() {
        scanJob?.cancel()
        scanJob = null
        _uiState.update { it.copy(isScanningCatalogLinks = false) }
        showToast("Link scan stopped")
    }

    fun fixCatalogErrorLink(errItem: CatalogErrorLink, newName: String, newUrl: String, newSize: String, newUnit: String) {
        viewModelScope.launch {
            val content = _uiState.value.contentList.find { it.id == errItem.contentId } ?: return@launch
            try {
                val updatedLink = errItem.link.copy(
                    name = newName.trim(),
                    url = newUrl.trim(),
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
                val saved = repo.updateLinkInContent(
                    content = content,
                    listType = errItem.listType,
                    seasonIndex = errItem.seasonIndex,
                    episodeIndex = errItem.episodeIndex,
                    linkIndex = errItem.linkIndex,
                    replacement = null
                )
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
        newSize: String? = null,
        newUnit: String? = null
    ) {
        viewModelScope.launch {
            val content = _uiState.value.contentList.find { it.id == report.contentId }
            if (content == null) {
                showToast("Content item not found in catalog")
                return@launch
            }
            try {
                var savedContent: ContentItem? = null
                fun applyChanges(old: LinkDef): LinkDef = old.copy(
                    name = newName.trim().ifBlank { old.name },
                    url = newUrl.trim(),
                    size = newSize?.trim()?.takeIf { it.isNotBlank() } ?: old.size,
                    unit = newUnit?.trim()?.takeIf { it.isNotBlank() } ?: old.unit
                )
                if (content.type == "movie") {
                    val idx = content.movieLinks.indexOfFirst {
                        it.id == report.linkId || it.url == report.linkUrl || it.name == report.linkName
                    }
                    if (idx >= 0) {
                        savedContent = repo.updateLinkInContent(
                            content, "movie", null, null, idx, applyChanges(content.movieLinks[idx])
                        )
                    }
                } else {
                    outer@ for ((sIdx, s) in content.seasons.withIndex()) {
                        val zIdx = s.zipLinks.indexOfFirst { it.id == report.linkId || it.url == report.linkUrl }
                        if (zIdx >= 0) {
                            savedContent = repo.updateLinkInContent(content, "zip", sIdx, null, zIdx, applyChanges(s.zipLinks[zIdx]))
                            break@outer
                        }
                        val mIdx = s.mkvLinks.indexOfFirst { it.id == report.linkId || it.url == report.linkUrl }
                        if (mIdx >= 0) {
                            savedContent = repo.updateLinkInContent(content, "mkv", sIdx, null, mIdx, applyChanges(s.mkvLinks[mIdx]))
                            break@outer
                        }
                        for ((eIdx, ep) in s.episodes.withIndex()) {
                            val lIdx = ep.links.indexOfFirst { it.id == report.linkId || it.url == report.linkUrl }
                            if (lIdx >= 0) {
                                savedContent = repo.updateLinkInContent(content, "episode", sIdx, eIdx, lIdx, applyChanges(ep.links[lIdx]))
                                break@outer
                            }
                        }
                    }
                }
                if (savedContent != null) {
                    _uiState.update { state ->
                        state.copy(contentList = state.contentList.map { if (it.id == savedContent.id) savedContent else it })
                    }
                    resolveReportedLink(report)
                } else {
                    showToast("Matching link index not found; open Content editor manually")
                }
            } catch (e: Exception) {
                showToast("Fix error: ${e.message}")
            }
        }
    }

    fun notifyReportedLinkFixed(report: ReportedLinkRecord) {
        if (report.userId.isBlank()) {
            showToast("Reporter user ID missing")
            return
        }
        val matchedContent = _uiState.value.contentList.find { it.id == report.contentId }
        viewModelScope.launch {
            val res = ApiClient.sendNotification(
                title = "Broken Link Fixed: ${report.contentTitle}",
                body = "Good news! The broken link you reported (${report.linkName}) in ${report.contentTitle} has been fixed and updated.",
                targetAudience = "specific",
                targetUserIds = listOf(report.userId),
                posterUrl = matchedContent?.posterUrl?.ifBlank { null },
                contentId = report.contentId,
                contentType = report.contentType,
                buttonLabel = "Watch Now",
                buttonUrl = "/${report.contentType}/${report.contentId}",
                sendFcm = true,
                sendEmail = true
            )
            res.onSuccess {
                showToast("Notification sent to ${report.userName.ifBlank { "reporter" }}")
                if (report.status != "resolved") {
                    resolveReportedLink(report)
                }
            }.onFailure { err ->
                showToast("Notify failed: ${err.message}")
            }
        }
    }

    // ==================== TAXONOMY & COLLECTIONS ====================

    fun saveGenre(id: String?, name: String) {
        viewModelScope.launch {
            try {
                val existingOrder = id?.let { gid -> _uiState.value.genres.find { it.id == gid }?.order }
                val order = existingOrder ?: ((_uiState.value.genres.maxOfOrNull { it.order } ?: 0) + 1)
                repo.saveGenre(id, name.trim(), order)
                _uiState.update { it.copy(genres = repo.fetchGenres()) }
                showToast("Genre saved")
            } catch (e: Exception) {
                showToast("Error: ${e.message}")
            }
        }
    }

    fun moveGenre(id: String, moveUp: Boolean) {
        val current = _uiState.value.genres.toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return
        val swapIdx = if (moveUp) idx - 1 else idx + 1
        if (swapIdx !in current.indices) return
        val tmp = current[idx]
        current[idx] = current[swapIdx]
        current[swapIdx] = tmp
        val renumbered = current.mapIndexed { i, g -> g.copy(order = i + 1) }
        _uiState.update { it.copy(genres = renumbered) }
        viewModelScope.launch {
            runCatching { repo.saveGenresOrder(renumbered) }
                .onFailure { showToast("Reorder save failed: ${it.message}") }
        }
    }

    fun deleteGenre(id: String) {
        viewModelScope.launch {
            try {
                repo.deleteGenre(id)
                _uiState.update { it.copy(genres = it.genres.filterNot { g -> g.id == id }) }
                showToast("Genre deleted")
            } catch (e: Exception) {
                showToast("Error: ${e.message}")
            }
        }
    }

    fun saveLanguage(id: String?, name: String) {
        viewModelScope.launch {
            try {
                val existingOrder = id?.let { lid -> _uiState.value.languages.find { it.id == lid }?.order }
                val order = existingOrder ?: ((_uiState.value.languages.maxOfOrNull { it.order } ?: 0) + 1)
                repo.saveLanguage(id, name.trim(), order)
                _uiState.update { it.copy(languages = repo.fetchLanguages()) }
                showToast("Language saved")
            } catch (e: Exception) {
                showToast("Error: ${e.message}")
            }
        }
    }

    fun moveLanguage(id: String, moveUp: Boolean) {
        val current = _uiState.value.languages.toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return
        val swapIdx = if (moveUp) idx - 1 else idx + 1
        if (swapIdx !in current.indices) return
        val tmp = current[idx]
        current[idx] = current[swapIdx]
        current[swapIdx] = tmp
        val renumbered = current.mapIndexed { i, l -> l.copy(order = i + 1) }
        _uiState.update { it.copy(languages = renumbered) }
        viewModelScope.launch {
            runCatching { repo.saveLanguagesOrder(renumbered) }
                .onFailure { showToast("Reorder save failed: ${it.message}") }
        }
    }

    fun deleteLanguage(id: String) {
        viewModelScope.launch {
            try {
                repo.deleteLanguage(id)
                _uiState.update { it.copy(languages = it.languages.filterNot { l -> l.id == id }) }
                showToast("Language deleted")
            } catch (e: Exception) {
                showToast("Error: ${e.message}")
            }
        }
    }

    fun saveQuality(id: String?, name: String, color: String?) {
        viewModelScope.launch {
            try {
                val existingOrder = id?.let { qid -> _uiState.value.qualities.find { it.id == qid }?.order }
                val order = existingOrder ?: ((_uiState.value.qualities.maxOfOrNull { it.order } ?: 0) + 1)
                repo.saveQuality(id, name.trim(), color?.trim(), order)
                _uiState.update { it.copy(qualities = repo.fetchQualities()) }
                showToast("Quality saved")
            } catch (e: Exception) {
                showToast("Error: ${e.message}")
            }
        }
    }

    fun moveQuality(id: String, moveUp: Boolean) {
        val current = _uiState.value.qualities.toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return
        val swapIdx = if (moveUp) idx - 1 else idx + 1
        if (swapIdx !in current.indices) return
        val tmp = current[idx]
        current[idx] = current[swapIdx]
        current[swapIdx] = tmp
        val renumbered = current.mapIndexed { i, q -> q.copy(order = i + 1) }
        _uiState.update { it.copy(qualities = renumbered) }
        viewModelScope.launch {
            runCatching { repo.saveQualitiesOrder(renumbered) }
                .onFailure { showToast("Reorder save failed: ${it.message}") }
        }
    }

    fun deleteQuality(id: String) {
        viewModelScope.launch {
            try {
                repo.deleteQuality(id)
                _uiState.update { it.copy(qualities = it.qualities.filterNot { q -> q.id == id }) }
                showToast("Quality deleted")
            } catch (e: Exception) {
                showToast("Error: ${e.message}")
            }
        }
    }

    fun saveCollection(col: AppCollection) {
        viewModelScope.launch {
            try {
                repo.saveCollection(col)
                _uiState.update { it.copy(collections = repo.fetchCollections()) }
                showToast("Collection saved")
            } catch (e: Exception) {
                showToast("Error: ${e.message}")
            }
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
            } catch (e: Exception) {
                showToast("Error: ${e.message}")
            }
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
            } catch (e: Exception) {
                showToast("Failed: ${e.message}")
            }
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
            } catch (e: Exception) {
                showToast("Delete failed: ${e.message}")
            }
        }
    }

    fun checkLinkHealth(url: String) {
        if (url.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(linkCheckOutput = "Checking $url...") }
            val res = ApiClient.checkLinkHealth(url, force = true)
            res.onSuccess { json ->
                val ok = json.optBoolean("ok", false) || json.optBoolean("working", false)
                val statusLabel = json.optString("statusLabel").ifBlank { if (ok) "WORKING" else "BROKEN" }
                val msg = json.optString("message").ifBlank { json.optString("detail") }
                _uiState.update {
                    it.copy(linkCheckOutput = "$statusLabel • $msg".trim())
                }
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
            val res = ApiClient.sendNotification(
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
            )
            res.onSuccess {
                showToast("Notification dispatched")
                loadAllAdminData(isManualRefresh = true)
            }.onFailure { err ->
                showToast("Send failed: ${err.message}")
            }
        }
    }

    fun runExpiryCheck(force: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingExpiry = true) }
            val adminUid = _uiState.value.currentAdmin?.uid
            val res = ApiClient.runExpiryCheck(adminUid = adminUid, force = force)
            res.onSuccess { json ->
                val errs = mutableListOf<String>()
                val errArr = json.optJSONArray("errors")
                if (errArr != null) {
                    for (i in 0 until errArr.length()) {
                        val s = errArr.optString(i)
                        if (s.isNotBlank()) errs.add(s)
                    }
                }
                val parsed = ExpiryCheckResult(
                    totalUsersChecked = json.optInt("totalUsersChecked", json.optInt("checked", 0)),
                    expiredUsersFound = json.optInt("expiredUsersFound", json.optInt("expired", 0)),
                    emailsSent = json.optInt("emailsSent", json.optInt("sentCount", 0)),
                    inAppCreated = json.optInt("inAppCreated", json.optInt("notified", 0)),
                    skippedAlreadyNotified = json.optInt("skippedAlreadyNotified", 0),
                    errors = errs
                )
                _uiState.update { it.copy(isCheckingExpiry = false, expiryCheckResult = parsed) }
                if (parsed.inAppCreated > 0) {
                    runCatching { repo.fetchNotificationHistory() }.onSuccess { hist ->
                        _uiState.update { it.copy(notificationHistory = hist) }
                    }
                }
                showToast("Expiry check complete (${parsed.expiredUsersFound} expired, ${parsed.emailsSent} email(s))")
            }.onFailure { err ->
                _uiState.update { it.copy(isCheckingExpiry = false) }
                showToast("Expiry check failed: ${err.message}")
            }
        }
    }

    fun clearExpiryCheckResult() {
        _uiState.update { it.copy(expiryCheckResult = null) }
    }

    fun deleteNotification(id: String) {
        viewModelScope.launch {
            try {
                repo.deleteNotificationHistoryItem(id)
                _uiState.update { st ->
                    st.copy(notificationHistory = st.notificationHistory.filterNot { it.id == id })
                }
                showToast("Notification deleted from history")
            } catch (e: Exception) {
                showToast("Delete failed: ${e.message}")
            }
        }
    }

    fun saveTemplate(
        name: String,
        title: String,
        body: String,
        buttonLabel: String?,
        buttonUrl: String?,
        id: String? = null
    ) {
        viewModelScope.launch {
            try {
                val existing = id?.let { eid -> _uiState.value.notificationTemplates.find { it.id == eid } }
                repo.saveNotificationTemplate(
                    NotificationTemplate(
                        id = id?.takeIf { it.isNotBlank() } ?: "tpl_${System.currentTimeMillis()}",
                        name = name,
                        title = title,
                        body = body,
                        buttonLabel = buttonLabel,
                        buttonUrl = buttonUrl,
                        createdAt = existing?.createdAt?.ifBlank { ChunkCodec.getNowUtcIso() } ?: ChunkCodec.getNowUtcIso()
                    )
                )
                _uiState.update { it.copy(notificationTemplates = repo.fetchNotificationTemplates()) }
                showToast("Template saved")
            } catch (e: Exception) {
                showToast("Template error: ${e.message}")
            }
        }
    }

    fun deleteTemplate(id: String) {
        viewModelScope.launch {
            try {
                repo.deleteNotificationTemplate(id)
                _uiState.update { state ->
                    state.copy(notificationTemplates = state.notificationTemplates.filterNot { it.id == id })
                }
                showToast("Template removed")
            } catch (e: Exception) {
                showToast("Delete failed: ${e.message}")
            }
        }
    }

    // ==================== INCOME ====================

    fun addIncomeRecord(amount: Double, description: String, userName: String, dateIso: String) {
        viewModelScope.launch {
            try {
                val newRec = IncomeRecord(
                    id = "inc_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
                    amount = amount,
                    description = description,
                    userName = userName.ifBlank { "Anonymous" },
                    date = dateIso
                )
                val updated = (listOf(newRec) + _uiState.value.incomeRecords).sortedByDescending { it.date }
                repo.saveIncomeRecords(updated)
                _uiState.update { it.copy(incomeRecords = updated) }
                showToast("Income recorded")
            } catch (e: Exception) {
                showToast("Error: ${e.message}")
            }
        }
    }

    fun deleteIncomeRecord(id: String) {
        viewModelScope.launch {
            try {
                val updated = _uiState.value.incomeRecords.filterNot { it.id == id }
                repo.saveIncomeRecords(updated)
                _uiState.update { it.copy(incomeRecords = updated) }
                showToast("Income entry deleted")
            } catch (e: Exception) {
                showToast("Error: ${e.message}")
            }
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

    fun testSmtpSettings(emailSettings: EmailSettingsConfig) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingSmtp = true, smtpTestResult = null) }
            val res = ApiClient.testSmtp(emailSettings, _uiState.value.currentAdmin?.email)
            res.onSuccess { json ->
                val msg = json.optString("message").ifBlank { "Test email sent successfully!" }
                _uiState.update {
                    it.copy(isTestingSmtp = false, smtpTestResult = SmtpTestResult(success = true, message = msg))
                }
                showToast(msg)
            }.onFailure { err ->
                val msg = err.message ?: "SMTP connection test failed"
                _uiState.update {
                    it.copy(isTestingSmtp = false, smtpTestResult = SmtpTestResult(success = false, message = msg))
                }
                showToast(msg)
            }
        }
    }

    fun clearSmtpTestResult() {
        _uiState.update { it.copy(smtpTestResult = null) }
    }

    @Suppress("UNCHECKED_CAST")
    private fun extractSyncTarget(targetIndex: Int): Triple<String, String, String>? {
        val saConfig = _uiState.value.appSettings.serviceAccounts
        if (saConfig.targets.isNotEmpty()) {
            val t = saConfig.targets.getOrNull(targetIndex) ?: return null
            return Triple(saConfig.sourceKey, t.key, t.databaseId)
        }
        val serviceAccounts = _uiState.value.rawSettingsData["serviceAccounts"] as? Map<String, Any?> ?: emptyMap()
        val sourceKey = serviceAccounts["sourceKey"]?.toString().orEmpty()
        val targets = serviceAccounts["targets"] as? List<Map<String, Any?>> ?: emptyList()
        val target = targets.getOrNull(targetIndex) ?: return null
        val targetKey = target["key"]?.toString().orEmpty()
        val targetDbId = target["databaseId"]?.toString().orEmpty()
        return Triple(sourceKey, targetKey, targetDbId)
    }

    fun checkDatabaseSyncStatus(targetIndex: Int = 0) {
        val (sourceKey, targetKey, targetDbId) = extractSyncTarget(targetIndex) ?: Triple("", "", "")
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningSync = true) }
            val res = ApiClient.checkSyncStatus(sourceKey, targetKey, targetDbId)
            res.onSuccess { status ->
                _uiState.update {
                    it.copy(
                        isRunningSync = false,
                        syncStatus = status,
                        syncLogs = listOf("Status: src=${status.sourceConnected}, tgt=${status.targetConnected}") + it.syncLogs
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isRunningSync = false,
                        syncLogs = listOf("Status check failed: ${err.message}") + it.syncLogs
                    )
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
            val res = ApiClient.compareDatabases(sourceKey, targetKey, targetDbId, onlyPublished, syncAllData)
            res.onSuccess { diffs ->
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
            val res = ApiClient.pushSync(sourceKey, targetKey, targetDbId, mode, onlyPublished, syncAllData, specificIds)
            res.onSuccess { json ->
                val logsArr = json.optJSONArray("logs")
                val serverLogs = mutableListOf<String>()
                if (logsArr != null) {
                    for (i in 0 until logsArr.length()) {
                        serverLogs.add(logsArr.optString(i))
                    }
                }
                _uiState.update {
                    it.copy(
                        isRunningSync = false,
                        syncLogs = (serverLogs.ifEmpty { listOf("Push ($mode) completed") }) + it.syncLogs
                    )
                }
                showToast("Database push ($mode) finished")
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isRunningSync = false,
                        syncLogs = listOf("Push error: ${err.message}") + it.syncLogs
                    )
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
            val res = ApiClient.pullSync(sourceKey, targetKey, targetDbId, mode, onlyPublished, syncAllData, specificIds)
            res.onSuccess { json ->
                val logsArr = json.optJSONArray("logs")
                val serverLogs = mutableListOf<String>()
                if (logsArr != null) {
                    for (i in 0 until logsArr.length()) {
                        serverLogs.add(logsArr.optString(i))
                    }
                }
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
                    it.copy(
                        isRunningSync = false,
                        syncLogs = listOf("Pull error: ${err.message}") + it.syncLogs
                    )
                }
                showToast("Sync pull failed: ${err.message}")
            }
        }
    }

    fun clearSyncLogs() {
        _uiState.update { it.copy(syncLogs = emptyList()) }
    }
}
