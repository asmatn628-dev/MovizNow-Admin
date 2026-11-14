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
import com.moviznow.admin.data.model.CatalogErrorLink
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.ExtractedLinkCandidate
import com.moviznow.admin.data.model.Genre
import com.moviznow.admin.data.model.GmailStatusResult
import com.moviznow.admin.data.model.IncomeRecord
import com.moviznow.admin.data.model.Language
import com.moviznow.admin.data.model.LinkDef
import com.moviznow.admin.data.model.MovieRequestRecord
import com.moviznow.admin.data.model.NotificationTemplate
import com.moviznow.admin.data.model.OrderRecord
import com.moviznow.admin.data.model.Quality
import com.moviznow.admin.data.model.ReportedLinkRecord
import com.moviznow.admin.data.model.SyncDiffSummary
import com.moviznow.admin.data.model.SyncStatusResult
import com.moviznow.admin.data.model.TmdbSearchResult
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.data.model.WhatsAppLookupResult
import com.moviznow.admin.data.remote.ApiClient
import com.moviznow.admin.data.repository.AdminRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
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

    val contentList: List<ContentItem> = emptyList(),
    val genres: List<Genre> = emptyList(),
    val languages: List<Language> = emptyList(),
    val qualities: List<Quality> = emptyList(),
    val collections: List<AppCollection> = emptyList(),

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

    val isScanningCatalogLinks: Boolean = false,
    val linkScanProgress: Int = 0,
    val linkScanTotal: Int = 0,
    val catalogErrorLinks: List<CatalogErrorLink> = emptyList(),

    val syncStatus: SyncStatusResult? = null,
    val syncDiffs: List<SyncDiffSummary> = emptyList(),
    val syncLogs: List<String> = emptyList(),
    val isRunningSync: Boolean = false,
    val linkCheckOutput: String? = null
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

    init {
        checkExistingSession()
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    private fun showToast(msg: String) {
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

    fun allowedDestinations(): List<AdminNavDestination> {
        val role = _uiState.value.currentAdmin?.role ?: return emptyList()
        val hidden = _uiState.value.appSettings.hiddenAdminTabs
        val list = when (role) {
            "content_manager" -> listOf(AdminNavDestination.DASHBOARD, AdminNavDestination.CONTENT, AdminNavDestination.ERROR_LINKS)
            "user_manager" -> listOf(AdminNavDestination.DASHBOARD, AdminNavDestination.USERS, AdminNavDestination.SELECTED_CONTENT)
            "manager" -> listOf(
                AdminNavDestination.DASHBOARD,
                AdminNavDestination.USERS,
                AdminNavDestination.SELECTED_CONTENT,
                AdminNavDestination.CONTENT
            )
            "owner" -> AdminNavDestination.entries
            else -> AdminNavDestination.entries.filter { it != AdminNavDestination.SETTINGS_SYNC }
        }
        return if (role == "owner") list else list.filterNot { hidden.contains(it.id) }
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
                        rawSettingsData = settingsPair?.second ?: state.rawSettingsData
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

    private fun applyLocalFields(u: UserProfile, fields: Map<String, Any?>): UserProfile {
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
            phone = if (fields.containsKey("phone")) fields["phone"]?.toString() else u.phone,
            city = if (fields.containsKey("city")) fields["city"]?.toString() else u.city,
            assignedContent = (fields["assignedContent"] as? List<String>) ?: u.assignedContent,
            isUserManager = (fields["isUserManager"] as? Boolean) ?: u.isUserManager,
            managedBy = if (fields.containsKey("managedBy")) fields["managedBy"]?.toString() else u.managedBy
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
        expiryDate: String?
    ) {
        viewModelScope.launch {
            try {
                val created = repo.createManualUser(email, displayName, phone, city, role, status, expiryDate)
                _uiState.update { it.copy(users = listOf(created) + it.users) }
                showToast("Created ${created.effectiveName}")
            } catch (e: Exception) {
                showToast("Create failed: ${e.message}")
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

    fun adminResetUserPassword(
        user: UserProfile,
        newPassword: String?,
        requirePasswordReset: Boolean,
        clearPassword: Boolean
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
            }.onFailure { err ->
                showToast("Password reset failed: ${err.message}")
            }
        }
    }

    fun deleteUser(uid: String) {
        deleteUsers(listOf(uid))
    }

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
            val res = ApiClient.sendUserStatusEmail(
                userId = user.uid,
                email = user.email,
                displayName = user.effectiveName,
                status = user.status,
                role = user.role,
                expiryDate = user.expiryDate
            )
            res.onSuccess {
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
            val res = ApiClient.verifyOrderWithAi(order.userId, order.id)
            res.onSuccess { json ->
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

    // ==================== CONTENT, EXTRACTORS & TAXONOMY ====================

    fun saveContent(item: ContentItem, notifyUsers: Boolean = false, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                val saved = repo.saveContentItem(item)
                _uiState.update { state ->
                    val exists = state.contentList.any { it.id == saved.id }
                    val updated = if (exists) {
                        state.contentList.map { if (it.id == saved.id) saved else it }
                    } else {
                        listOf(saved) + state.contentList
                    }
                    state.copy(contentList = updated)
                }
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
            // 1. Metadata validation immediately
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
                            category = "Missing URL"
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
                                category = "Missing Size"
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
                                    category = res.statusLabel.ifBlank { "Broken" }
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
                                category = "Unavailable"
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

    fun fixReportedLinkInCatalog(report: ReportedLinkRecord, newUrl: String, newName: String) {
        viewModelScope.launch {
            val content = _uiState.value.contentList.find { it.id == report.contentId }
            if (content == null) {
                showToast("Content item not found in catalog")
                return@launch
            }
            try {
                var savedContent: ContentItem? = null
                if (content.type == "movie") {
                    val idx = content.movieLinks.indexOfFirst {
                        it.id == report.linkId || it.url == report.linkUrl || it.name == report.linkName
                    }
                    if (idx >= 0) {
                        val old = content.movieLinks[idx]
                        savedContent = repo.updateLinkInContent(
                            content, "movie", null, null, idx,
                            old.copy(name = newName.trim().ifBlank { old.name }, url = newUrl.trim())
                        )
                    }
                } else {
                    outer@ for ((sIdx, s) in content.seasons.withIndex()) {
                        val zIdx = s.zipLinks.indexOfFirst { it.id == report.linkId || it.url == report.linkUrl }
                        if (zIdx >= 0) {
                            savedContent = repo.updateLinkInContent(content, "zip", sIdx, null, zIdx, s.zipLinks[zIdx].copy(name = newName.trim().ifBlank { s.zipLinks[zIdx].name }, url = newUrl.trim()))
                            break@outer
                        }
                        val mIdx = s.mkvLinks.indexOfFirst { it.id == report.linkId || it.url == report.linkUrl }
                        if (mIdx >= 0) {
                            savedContent = repo.updateLinkInContent(content, "mkv", sIdx, null, mIdx, s.mkvLinks[mIdx].copy(name = newName.trim().ifBlank { s.mkvLinks[mIdx].name }, url = newUrl.trim()))
                            break@outer
                        }
                        for ((eIdx, ep) in s.episodes.withIndex()) {
                            val lIdx = ep.links.indexOfFirst { it.id == report.linkId || it.url == report.linkUrl }
                            if (lIdx >= 0) {
                                savedContent = repo.updateLinkInContent(content, "episode", sIdx, eIdx, lIdx, ep.links[lIdx].copy(name = newName.trim().ifBlank { ep.links[lIdx].name }, url = newUrl.trim()))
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

    // ==================== TAXONOMY & COLLECTIONS ====================

    fun saveGenre(id: String?, name: String) {
        viewModelScope.launch {
            try {
                val order = _uiState.value.genres.size + 1
                repo.saveGenre(id, name, order)
                _uiState.update { it.copy(genres = repo.fetchGenres()) }
                showToast("Genre saved")
            } catch (e: Exception) {
                showToast("Error: ${e.message}")
            }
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
                val order = _uiState.value.languages.size + 1
                repo.saveLanguage(id, name, order)
                _uiState.update { it.copy(languages = repo.fetchLanguages()) }
                showToast("Language saved")
            } catch (e: Exception) {
                showToast("Error: ${e.message}")
            }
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
                val order = _uiState.value.qualities.size + 1
                repo.saveQuality(id, name, color, order)
                _uiState.update { it.copy(qualities = repo.fetchQualities()) }
                showToast("Quality saved")
            } catch (e: Exception) {
                showToast("Error: ${e.message}")
            }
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
            showToast("Running automated expiry check...")
            val adminUid = _uiState.value.currentAdmin?.uid
            val res = ApiClient.runExpiryCheck(adminUid = adminUid, force = force)
            res.onSuccess { json ->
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
                    NotificationTemplate(
                        id = "tpl_${System.currentTimeMillis()}",
                        name = name,
                        title = title,
                        body = body,
                        buttonLabel = buttonLabel,
                        buttonUrl = buttonUrl,
                        createdAt = ChunkCodec.getNowUtcIso()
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

    @Suppress("UNCHECKED_CAST")
    private fun extractSyncTarget(targetIndex: Int): Triple<String, String, String>? {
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

    fun pushDatabaseSync(mode: String = "changed", targetIndex: Int = 0, onlyPublished: Boolean = false, syncAllData: Boolean = false) {
        val (sourceKey, targetKey, targetDbId) = extractSyncTarget(targetIndex) ?: run {
            showToast("No target DB configured in Admin Settings")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningSync = true) }
            val res = ApiClient.pushSync(sourceKey, targetKey, targetDbId, mode, onlyPublished, syncAllData)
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

    fun pullDatabaseSync(mode: String = "missing", targetIndex: Int = 0, onlyPublished: Boolean = false, syncAllData: Boolean = false) {
        val (sourceKey, targetKey, targetDbId) = extractSyncTarget(targetIndex) ?: run {
            showToast("No target DB configured in Admin Settings")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningSync = true) }
            val res = ApiClient.pullSync(sourceKey, targetKey, targetDbId, mode, onlyPublished, syncAllData)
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
}
