package com.moviznow.admin.ui.viewmodel

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.Source
import com.google.firebase.messaging.FirebaseMessaging
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.firebase.LinkCheckerUtils
import com.moviznow.admin.data.firebase.MovizNowFirebase
import com.moviznow.admin.data.local.ContactsSnapshotManager
import com.moviznow.admin.data.local.LocalAdminCache
import com.moviznow.admin.data.util.CatalogSyncEngine
import com.moviznow.admin.data.util.CatalogSyncMode
import com.moviznow.admin.data.util.CatalogSyncPayloadBuilder
import com.moviznow.admin.data.util.LocalCatalogSnapshots
import com.moviznow.admin.data.util.LocalRemoteDiffItem
import com.moviznow.admin.data.util.LocalSyncCategory
import com.moviznow.admin.data.util.PlayStoreVersionState
import com.moviznow.admin.data.util.PosterUrlUtils
import com.moviznow.admin.data.util.RemoteTargetDigestEntry
import com.moviznow.admin.data.util.SavedRemoteSyncRecord
import com.moviznow.admin.data.util.SyncTargetType
import com.moviznow.admin.data.local.LocalContactsManager
import com.moviznow.admin.data.model.AppCollection
import com.moviznow.admin.data.model.AppNotification
import com.moviznow.admin.data.model.AppSettings
import com.moviznow.admin.data.model.BatchMediaPreferences
import com.moviznow.admin.data.model.BatchReviewItem
import com.moviznow.admin.data.model.CatalogErrorLink
import com.moviznow.admin.data.model.CatalogPostItem
import com.moviznow.admin.data.model.ChunkMetaEntry
import com.moviznow.admin.data.model.ClickHistoryEntry
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.DomainSettings
import com.moviznow.admin.data.model.Episode
import com.moviznow.admin.data.model.ExpiryCheckResult
import com.moviznow.admin.data.model.ExtractedLinkCandidate
import com.moviznow.admin.data.model.FcmRegistryInfo
import com.moviznow.admin.data.model.Genre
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
import com.moviznow.admin.data.model.PendingChangeItem
import com.moviznow.admin.data.model.Quality
import com.moviznow.admin.data.model.ReceivedEmailDetail
import com.moviznow.admin.data.model.ReceivedEmailSummary
import com.moviznow.admin.data.model.SentEmailDetail
import com.moviznow.admin.data.model.SentEmailSummary
import com.moviznow.admin.data.model.ReportedLinkRecord
import com.moviznow.admin.data.model.Season
import com.moviznow.admin.data.model.SharePrepResult
import com.moviznow.admin.data.model.SyncDiffSummary
import com.moviznow.admin.data.model.SyncStatusResult
import com.moviznow.admin.data.model.TelegramDownloadResult
import com.moviznow.admin.data.model.TmdbSearchResult
import com.moviznow.admin.data.model.UpgradeCandidate
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.data.model.UserReview
import com.moviznow.admin.data.model.WaterfallSearchResult
import com.moviznow.admin.data.model.WhatsAppLookupResult
import com.moviznow.admin.data.model.YoutubeTrailerOption
import com.moviznow.admin.data.remote.ApiClient
import com.moviznow.admin.data.repository.AdminRepository
import com.moviznow.admin.data.service.AdminFirebaseMessagingService
import com.moviznow.admin.data.service.ContactsSyncWorker
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class AnalyticsClickStat(
    val id: String,
    val title: String,
    val clicks: Int,
    val webClicks: Int = 0,
    val androidClicks: Int = 0,
    val linkOpens: Int = 0
)

data class AnalyticsLinkStat(
    val key: String,
    val contentId: String,
    val contentTitle: String,
    val linkName: String,
    val opens: Int,
    val webOpens: Int = 0,
    val androidOpens: Int = 0
)

enum class WhatsAppAuthStep {
    PHONE_INPUT,
    PASSWORD_LOGIN,
    SET_INITIAL_PASSWORD,
    OTP_VERIFY_AND_SET
}

data class TargetCatalogSyncState(
    val isInspecting: Boolean = false,
    val isPulling: Boolean = false,
    val isPushing: Boolean = false,
    val hasInspected: Boolean = false,
    val targetLabel: String = "",
    val diffItems: List<LocalRemoteDiffItem> = emptyList(),
    val remoteVersionJson: JSONObject = JSONObject(),
    val remoteFirestoreVersions: Map<String, Any?> = emptyMap(),
    val inspectError: String? = null,
    val lastPullSummary: String? = null,
    val lastSyncSummary: String? = null,
    val lastCommitSha: String? = null
) {
    val isBusy: Boolean get() = isInspecting || isPulling || isPushing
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

    // Local Device Google / Phone Contacts Sync & Versioned All-Contacts JSON
    val selectedContactsAccount: String = LocalAdminCache.loadSelectedContactsAccount(),
    val availableContactsAccounts: List<String> = listOf(LocalContactsManager.PHONE_LOCAL_ACCOUNT_KEY) + LocalContactsManager.KNOWN_ADMIN_ACCOUNTS,
    val hasContactsPermission: Boolean = false,
    val googleContactComparisons: List<GoogleContactComparisonItem> = emptyList(),
    val isComparingContacts: Boolean = false,
    val isSyncingContacts: Boolean = false,
    val isContactsBridgeEnabled: Boolean = LocalAdminCache.isContactsBridgeEnabled(),
    val lastContactsBridgeSyncAt: String = LocalAdminCache.loadLastContactsBridgeDeltaAt(),
    val contactsJsonVersionHash: String = "",
    val contactsJsonCount: Int = 0,
    val contactsJsonBytes: Int = 0,
    val contactsJsonUpdatedAt: String = "",
    val contactsR2VersionHash: String = "",
    val contactsR2FileKey: String = "",
    val contactsR2UpdatedAt: String = "",
    val contactsSavedAccountVersions: Map<String, String> = emptyMap(),
    val isPushingContactsJson: Boolean = false,
    val isPullingContactsJson: Boolean = false,
    val isSavingAllContactsFromJson: Boolean = false,

    val contentList: List<ContentItem> = emptyList(),
    val genres: List<Genre> = emptyList(),
    val languages: List<Language> = emptyList(),
    val qualities: List<Quality> = emptyList(),
    val collections: List<AppCollection> = emptyList(),
    val pendingContentBundle: LocalAdminCache.PendingContentBundle = LocalAdminCache.PendingContentBundle(),
    val isSyncingContent: Boolean = false,
    val isSyncingLocalGitHub: Boolean = false,
    val isSyncingLocalR2: Boolean = false,
    val lastContentSyncSummary: String? = null,
    val targetSyncStates: Map<SyncTargetType, TargetCatalogSyncState> = emptyMap(),
    val localPlayStoreState: PlayStoreVersionState? = LocalAdminCache.loadLocalPlayStoreState(),
    val includeFirestoreSettingsSync: Boolean = LocalAdminCache.includeFirestoreSettingsSync,
    val domainSettings: DomainSettings = DomainSettings(),
    val batchMediaPrefs: BatchMediaPreferences = BatchMediaPreferences(),

    val orders: List<OrderRecord> = emptyList(),
    val reviewOrderId: String? = null,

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
    val catalogError: String? = null,
    val catalogTotalFound: Int = 0,
    val catalogTotalPages: Int = 1,
    val catalogHasMore: Boolean = false,
    val catalogCurrentPage: Int = 1,
    val catalogActiveProvider: String = "FilmyGo",
    val catalogActiveQuery: String = "",
    val catalogAutoOpenExplorerSeq: Int = 0,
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
    val allUserReviews: List<UserReview> = emptyList(),
    val isLoadingUserReviews: Boolean = false,
    // Received Emails (Resend Receiving API)
    val receivedEmails: List<ReceivedEmailSummary> = emptyList(),
    val isLoadingReceivedEmails: Boolean = false,
    val isLoadingMoreReceivedEmails: Boolean = false,
    val receivedEmailsHasMore: Boolean = false,
    val receivedEmailsLastId: String? = null,
    val receivedEmailsDomain: String = "",
    val receivedEmailsError: String? = null,
    val receivedEmailsHint: String? = null,
    val readEmailIds: Set<String> = emptySet(),
    val selectedReceivedEmail: ReceivedEmailDetail? = null,
    val isLoadingEmailDetail: Boolean = false,
    val isSendingEmailReply: Boolean = false,
    // Sent Emails & Compose (Resend API)
    val sentEmails: List<SentEmailSummary> = emptyList(),
    val sentEmailEventCounts: Map<String, Int> = emptyMap(),
    val isLoadingSentEmails: Boolean = false,
    val isLoadingMoreSentEmails: Boolean = false,
    val sentEmailsHasMore: Boolean = false,
    val sentEmailsLastId: String? = null,
    val sentEmailsSenderEmail: String = "",
    val sentEmailsDomain: String = "",
    val sentEmailsError: String? = null,
    val sentEmailsHint: String? = null,
    val selectedSentEmail: SentEmailDetail? = null,
    val isLoadingSentEmailDetail: Boolean = false,
    val isSendingNewEmail: Boolean = false,
    val batchFetchStatusMap: Map<String, String> = emptyMap(),
    val chunkMetaRawJson: String = "{}",
    val telegramResult: TelegramDownloadResult? = null,
    val isResolvingTelegram: Boolean = false,
    val contactsSyncProgress: Pair<Int, Int>? = null,
    val mdriveSubEpisodesCache: Map<String, List<ExtractedLinkCandidate>> = emptyMap(),
    val mdriveLoadingUrls: Set<String> = emptySet(),

    // Save / Done / Action spinner guards to prevent duplicate clicks
    val isSavingSettings: Boolean = false,
    val isSavingDomainSettings: Boolean = false,
    val isSavingBatchPrefs: Boolean = false,
    val isSavingNotifPrefs: Boolean = false,
    val isSavingTemplate: Boolean = false,
    val isSavingContent: Boolean = false,
    val isSendingNotification: Boolean = false,
    val isSendingContentPush: Boolean = false,
    val isSendingContentEmail: Boolean = false,
    val isRunningExpiryCheck: Boolean = false,
    val lastExpiryCheckSummary: String? = null,
    val lastExpiryCheckResult: ExpiryCheckResult? = null,
    val isSendingUserEmail: Boolean = false,
    val isSendingUserPush: Boolean = false,
    val isResettingPassword: Boolean = false,
    val isDeletingUsers: Boolean = false,
    val isCreatingUser: Boolean = false,
    val isCheckingFcm: Boolean = false,
    val isTestingSmtp: Boolean = false,
    val lastSmtpTestResult: Pair<Boolean, String>? = null,
    val isRegisteringFcm: Boolean = false,
    val processingOrderIds: Set<String> = emptySet(),
    val busyActionKeys: Set<String> = emptySet()
) {
    val pendingChangesCount: Int get() = pendingUserUpdates.size
    val pendingContentChangesCount: Int get() = pendingContentBundle.contentCount
    val pendingTaxonomyChangesCount: Int get() = pendingContentBundle.taxonomyCount
    val totalPendingCount: Int get() = pendingChangesCount + pendingContentChangesCount + pendingTaxonomyChangesCount
    val pendingOrdersCount: Int get() = orders.count { it.status == "pending" }
    val pendingRequestsCount: Int get() = movieRequests.count { it.status == "pending" }
    val pendingReportedLinksCount: Int get() = reportedLinks.count { it.status == "pending" }
    val contactsCurrentAccountSavedHash: String
        get() = contactsSavedAccountVersions[selectedContactsAccount.trim().lowercase(Locale.US)].orEmpty()
    val isContactsJsonSavedToCurrentAccount: Boolean
        get() = contactsJsonVersionHash.isNotBlank() && contactsJsonVersionHash == contactsCurrentAccountSavedHash

    val pendingChangeItems: List<PendingChangeItem>
        get() {
            val out = mutableListOf<PendingChangeItem>()
            pendingContentBundle.contentUpdates.values.forEach { c ->
                val isNew = c.createdAt == c.updatedAt || (c.id.startsWith("mov_") && c.chunkId.isNullOrBlank())
                out.add(PendingChangeItem("content", c.id, c.title, if (isNew) "Add / Update" else "Update", "${c.type.uppercase()} (${c.year})"))
            }
            pendingContentBundle.deletedContentIds.forEach { id ->
                out.add(PendingChangeItem("content", id, "Content #$id", "Delete", "Marked for chunk removal"))
            }
            if (pendingContentBundle.contentReordered) {
                out.add(PendingChangeItem("content", "__REORDER__", "Catalog Display Order", "Reorder", "Updated item order positions"))
            }
            pendingContentBundle.collectionUpdates.values.forEach { col ->
                out.add(PendingChangeItem("collection", col.id, col.title, "Update / Add", "${col.contentIds.size} item(s)"))
            }
            pendingContentBundle.deletedCollectionIds.forEach { id ->
                out.add(PendingChangeItem("collection", id, "Collection #$id", "Delete", "Marked for removal"))
            }
            if (pendingContentBundle.collectionsReordered) {
                out.add(PendingChangeItem("collection", "__REORDER__", "Collections Order", "Reorder", "Updated collections priority"))
            }
            pendingContentBundle.genreUpdates.values.forEach { g ->
                out.add(PendingChangeItem("genre", g.id, g.name, "Update / Add", "Genre"))
            }
            pendingContentBundle.deletedGenreIds.forEach { id ->
                out.add(PendingChangeItem("genre", id, "Genre #$id", "Delete", "Marked for removal"))
            }
            if (pendingContentBundle.genresReordered) {
                out.add(PendingChangeItem("genre", "__REORDER__", "Genres Order", "Reorder", "Reordered genres"))
            }
            pendingContentBundle.languageUpdates.values.forEach { l ->
                out.add(PendingChangeItem("language", l.id, l.name, "Update / Add", "Language"))
            }
            pendingContentBundle.deletedLanguageIds.forEach { id ->
                out.add(PendingChangeItem("language", id, "Language #$id", "Delete", "Marked for removal"))
            }
            if (pendingContentBundle.languagesReordered) {
                out.add(PendingChangeItem("language", "__REORDER__", "Languages Order", "Reorder", "Reordered languages"))
            }
            pendingContentBundle.qualityUpdates.values.forEach { q ->
                out.add(PendingChangeItem("quality", q.id, q.name, "Update / Add", q.color ?: "Quality"))
            }
            pendingContentBundle.deletedQualityIds.forEach { id ->
                out.add(PendingChangeItem("quality", id, "Quality #$id", "Delete", "Marked for removal"))
            }
            if (pendingContentBundle.qualitiesReordered) {
                out.add(PendingChangeItem("quality", "__REORDER__", "Qualities Order", "Reorder", "Reordered qualities"))
            }
            pendingUserUpdates.forEach { (uid, fields) ->
                val userObj = users.find { it.uid == uid }
                val label = userObj?.effectiveName ?: fields["displayName"]?.toString() ?: uid
                val action = if (fields["__DELETE_USER__"] == true) "Delete" else "Update"
                val detail = if (action == "Delete") "Delete user document" else fields.keys.filterNot { it.startsWith("__") }.joinToString(", ")
                out.add(PendingChangeItem("user", uid, label, action, detail))
            }
            return out
        }

    val topClickedContent: List<AnalyticsClickStat>
        get() {
            val contentTitleById = contentList.associate { it.id to it.title }
            val counts = linkedMapOf<String, AnalyticsClickStat>()
            val titleToKey = mutableMapOf<String, String>()

            fun accumulate(entries: List<ClickHistoryEntry>, defaultPlatform: String) {
                entries.forEach { entry ->
                    val cleanId = entry.id.trim().takeIf { it.isNotBlank() && it != "unknown" }
                    val resolvedFromCatalog = cleanId?.let { contentTitleById[it] }?.trim()
                    val cleanTitle = when {
                        !resolvedFromCatalog.isNullOrBlank() -> resolvedFromCatalog
                        entry.title.trim().isNotBlank() -> entry.title.trim()
                        cleanId != null -> cleanId
                        else -> ""
                    }
                    if (cleanTitle.isBlank()) return@forEach
                    val normTitle = cleanTitle.lowercase(Locale.ROOT)
                    val existingKey = cleanId?.let { id -> "id:$id".takeIf { counts.containsKey(it) } }
                        ?: titleToKey[normTitle]
                    val targetKey = existingKey ?: (cleanId?.let { "id:$it" } ?: "title:$normTitle")
                    val linksCount = entry.links.values.sum()
                    val isWeb = (entry.platform.ifBlank { defaultPlatform }).equals("web", ignoreCase = true)
                    val existing = counts[targetKey]
                    if (existing == null) {
                        counts[targetKey] = AnalyticsClickStat(
                            id = cleanId ?: "unknown",
                            title = cleanTitle,
                            clicks = entry.clicks,
                            webClicks = if (isWeb) entry.clicks else 0,
                            androidClicks = if (isWeb) 0 else entry.clicks,
                            linkOpens = linksCount
                        )
                        titleToKey[normTitle] = targetKey
                    } else {
                        val merged = existing.copy(
                            id = if (existing.id == "unknown" && cleanId != null) cleanId else existing.id,
                            title = if (existing.title == existing.id && cleanTitle != existing.id) cleanTitle else existing.title,
                            clicks = existing.clicks + entry.clicks,
                            webClicks = existing.webClicks + (if (isWeb) entry.clicks else 0),
                            androidClicks = existing.androidClicks + (if (isWeb) 0 else entry.clicks),
                            linkOpens = existing.linkOpens + linksCount
                        )
                        if (existing.id == "unknown" && cleanId != null && !targetKey.startsWith("id:")) {
                            val newKey = "id:$cleanId"
                            counts.remove(targetKey)
                            counts[newKey] = merged
                            titleToKey[normTitle] = newKey
                        } else {
                            counts[targetKey] = merged
                        }
                    }
                }
            }

            users.forEach { u ->
                accumulate(u.webClickHistory, "web")
                accumulate(u.clickHistory, "android")
            }
            return counts.values.sortedWith(compareByDescending<AnalyticsClickStat> { it.clicks }.thenByDescending { it.linkOpens }).take(15)
        }

    val topOpenedLinks: List<AnalyticsLinkStat>
        get() {
            val contentTitleById = contentList.associate { it.id to it.title }
            val counts = linkedMapOf<String, AnalyticsLinkStat>()
            val titleToId = mutableMapOf<String, String>()
            users.forEach { u ->
                (u.webClickHistory + u.clickHistory).forEach { entry ->
                    val cid = entry.id.trim().takeIf { it.isNotBlank() && it != "unknown" }
                    val titleCandidate = (cid?.let { contentTitleById[it] } ?: entry.title).trim().lowercase(Locale.ROOT)
                    if (cid != null && titleCandidate.isNotBlank()) {
                        titleToId[titleCandidate] = cid
                    }
                }
            }

            fun accumulateLinks(entries: List<ClickHistoryEntry>, defaultPlatform: String) {
                entries.forEach { entry ->
                    val rawCid = entry.id.trim().takeIf { it.isNotBlank() && it != "unknown" }
                    val resolvedTitle = (rawCid?.let { contentTitleById[it] } ?: entry.title).trim().ifBlank { rawCid.orEmpty() }
                    if (resolvedTitle.isBlank()) return@forEach
                    val normTitle = resolvedTitle.lowercase(Locale.ROOT)
                    val resolvedId = rawCid ?: titleToId[normTitle] ?: "unknown"
                    val isWeb = (entry.platform.ifBlank { defaultPlatform }).equals("web", ignoreCase = true)
                    val contentKey = if (resolvedId != "unknown") "id:$resolvedId" else "title:$normTitle"
                    entry.links.forEach { (rawLinkName, rawCount) ->
                        val cleanLink = rawLinkName.trim()
                        if (cleanLink.isBlank() || rawCount <= 0) return@forEach
                        val fullKey = "$contentKey|${cleanLink.lowercase(Locale.ROOT)}"
                        val existing = counts[fullKey]
                        if (existing == null) {
                            counts[fullKey] = AnalyticsLinkStat(
                                key = fullKey,
                                contentId = resolvedId,
                                contentTitle = resolvedTitle,
                                linkName = cleanLink,
                                opens = rawCount,
                                webOpens = if (isWeb) rawCount else 0,
                                androidOpens = if (isWeb) 0 else rawCount
                            )
                        } else {
                            counts[fullKey] = existing.copy(
                                opens = existing.opens + rawCount,
                                webOpens = existing.webOpens + (if (isWeb) rawCount else 0),
                                androidOpens = existing.androidOpens + (if (isWeb) 0 else rawCount)
                            )
                        }
                    }
                }
            }

            users.forEach { u ->
                accumulateLinks(u.webClickHistory, "web")
                accumulateLinks(u.clickHistory, "android")
            }
            return counts.values.sortedByDescending { it.opens }.take(15)
        }

    val topUsersBySessions: List<UserProfile>
        get() = users.filter { it.sessionsCount > 0 }.sortedByDescending { it.sessionsCount }.take(10)

    val topUsersByTime: List<UserProfile>
        get() = users.filter { it.totalTimeSpent > 0L }.sortedByDescending { it.totalTimeSpent }.take(10)
}

enum class AdminNavDestination(val id: String, val label: String) {
    DASHBOARD("Dashboard", "Dashboard"),
    USERS("Users", "Users & Members"),
    USER_MANAGERS("UserManagers", "User Managers"),
    SELECTED_CONTENT("Selected", "Selected Content"),
    ORDERS("Orders", "Orders"),
    CONTENT("Content", "Movies & Series"),
    TAXONOMY("Taxonomy", "Taxonomy & Collections"),
    ERROR_LINKS("ErrorLinks", "Error Links"),
    REQUESTS_REPORTS("Requests", "Requests & Reports"),
    REVIEWS("Reviews", "Reviews Manager"),
    NOTIFICATIONS("Notifications", "Notifications"),
    EMAILS("Emails", "Emails"),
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
    private var catalogLoadJob: Job? = null

    private data class OrderDeepLinkRequest(
        val orderId: String,
        val userId: String?,
        val action: String?
    )

    private var pendingOrderDeepLink: OrderDeepLinkRequest? = null
    private var lastProcessedDeepLinkKey: String? = null
    @Volatile
    private var lastForegroundContactsSyncMs: Long = 0L

    init {
        viewModelScope.launch {
            LocalAdminCache.notificationHistoryUpdates.collect { updatedHistory ->
                _uiState.update { st -> st.copy(notificationHistory = updatedHistory) }
            }
        }
        viewModelScope.launch {
            LocalAdminCache.contactsBridgeUpdates.collect { updatedAt ->
                _uiState.update { st -> st.copy(lastContactsBridgeSyncAt = updatedAt) }
            }
        }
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
            val current = repo.getCurrentFirebaseUser()
            if (current == null) {
                val settingsPair = withContext(Dispatchers.IO) {
                    runCatching { repo.fetchAppSettings(cacheOnly = true) }.getOrNull()
                }
                _uiState.update {
                    it.copy(
                        isCheckingAuth = false,
                        currentAdmin = null,
                        appSettings = settingsPair?.first ?: it.appSettings,
                        rawSettingsData = settingsPair?.second ?: it.rawSettingsData
                    )
                }
                return@launch
            }
            val profile = withContext(Dispatchers.IO) {
                repo.buildLocalFallbackAdminProfile(
                    current.uid,
                    current.email.orEmpty(),
                    current.displayName.orEmpty()
                )
            } ?: repo.fetchOrBuildAdminProfile(
                current.uid,
                current.email.orEmpty(),
                current.displayName.orEmpty()
            )
            if (profile != null) {
                _uiState.update {
                    it.copy(currentAdmin = profile)
                }
                loadAllAdminData(isManualRefresh = false, forceFull = false, cacheOnly = true)
                executePendingOrderDeepLinkIfReady()
            } else {
                repo.signOut()
                withContext(Dispatchers.IO) { LocalAdminCache.clearAdminProfile() }
                val settingsPair = runCatching { repo.fetchAppSettings(cacheOnly = true) }.getOrNull()
                _uiState.update {
                    it.copy(
                        isCheckingAuth = false,
                        currentAdmin = null,
                        appSettings = settingsPair?.first ?: it.appSettings,
                        rawSettingsData = settingsPair?.second ?: it.rawSettingsData,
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
                val hasCache = withContext(Dispatchers.IO) { LocalAdminCache.hasStoredAdminData() }
                _uiState.update { it.copy(isLoggingIn = false, currentAdmin = adminProfile, authError = null) }
                loadAllAdminData(isManualRefresh = false, forceFull = false, cacheOnly = hasCache)
                executePendingOrderDeepLinkIfReady()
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
                val hasCache = withContext(Dispatchers.IO) { LocalAdminCache.hasStoredAdminData() }
                _uiState.update { it.copy(isLoggingIn = false, currentAdmin = adminProfile, authError = null) }
                loadAllAdminData(isManualRefresh = false, forceFull = false, cacheOnly = hasCache)
                executePendingOrderDeepLinkIfReady()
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
                val hasCache = withContext(Dispatchers.IO) { LocalAdminCache.hasStoredAdminData() }
                _uiState.update { it.copy(isLoggingIn = false, currentAdmin = adminProfile, authError = null) }
                loadAllAdminData(isManualRefresh = false, forceFull = false, cacheOnly = hasCache)
                executePendingOrderDeepLinkIfReady()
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
                val hasCache = withContext(Dispatchers.IO) { LocalAdminCache.hasStoredAdminData() }
                _uiState.update {
                    it.copy(
                        isLoggingIn = false,
                        currentAdmin = adminProfile,
                        authError = null,
                        whatsappStep = WhatsAppAuthStep.PHONE_INPUT,
                        whatsappLookup = null
                    )
                }
                loadAllAdminData(isManualRefresh = false, forceFull = false, cacheOnly = hasCache)
                executePendingOrderDeepLinkIfReady()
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
                        val hasCache = withContext(Dispatchers.IO) { LocalAdminCache.hasStoredAdminData() }
                        _uiState.update {
                            it.copy(isLoggingIn = false, currentAdmin = profile, authError = null, whatsappStep = WhatsAppAuthStep.PHONE_INPUT, whatsappLookup = null)
                        }
                        loadAllAdminData(isManualRefresh = false, forceFull = false, cacheOnly = hasCache)
                    }.onFailure { err ->
                        _uiState.update { it.copy(isLoggingIn = false, authError = err.message) }
                    }
                } else {
                    repo.signInWithWhatsAppPassword(lookup.standardizedPhone, lookup.email, password).onSuccess { profile ->
                        val hasCache = withContext(Dispatchers.IO) { LocalAdminCache.hasStoredAdminData() }
                        _uiState.update {
                            it.copy(isLoggingIn = false, currentAdmin = profile, authError = null, whatsappStep = WhatsAppAuthStep.PHONE_INPUT, whatsappLookup = null)
                        }
                        loadAllAdminData(isManualRefresh = false, forceFull = false, cacheOnly = hasCache)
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
                        val hasCache = withContext(Dispatchers.IO) { LocalAdminCache.hasStoredAdminData() }
                        _uiState.update {
                            it.copy(isLoggingIn = false, currentAdmin = profile, whatsappStep = WhatsAppAuthStep.PHONE_INPUT, whatsappLookup = null)
                        }
                        loadAllAdminData(isManualRefresh = false, forceFull = false, cacheOnly = hasCache)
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
        val prevUid = _uiState.value.currentAdmin?.uid ?: repo.getCurrentFirebaseUser()?.uid
        scanJob?.cancel()
        linkCheckerJob?.cancel()
        repo.signOut()
        viewModelScope.launch(Dispatchers.IO) {
            LocalAdminCache.clearAdminProfile()
            repo.cleanupAdminFcmOnSignOut(prevUid)
        }
        _uiState.value = AdminUiState(isCheckingAuth = false)
    }

    private fun mapSettingsTabKeyToDest(tabKey: String): AdminNavDestination? = when (tabKey) {
        "dashboard", "Dashboard" -> AdminNavDestination.DASHBOARD
        "users", "Users" -> AdminNavDestination.USERS
        "user_managers", "UserManagers" -> AdminNavDestination.USER_MANAGERS
        "selected_content", "Selected" -> AdminNavDestination.SELECTED_CONTENT
        "orders", "Orders" -> AdminNavDestination.ORDERS
        "content", "Content" -> AdminNavDestination.CONTENT
        "taxonomy", "genres", "languages", "qualities", "collections", "Taxonomy" -> AdminNavDestination.TAXONOMY
        "error_links", "ErrorLinks" -> AdminNavDestination.ERROR_LINKS
        "requests", "reported_links", "Requests" -> AdminNavDestination.REQUESTS_REPORTS
        "reviews", "Reviews" -> AdminNavDestination.REVIEWS
        "notifications", "Notifications" -> AdminNavDestination.NOTIFICATIONS
        "emails", "Emails" -> AdminNavDestination.EMAILS
        "analytics", "income", "Analytics" -> AdminNavDestination.ANALYTICS_INCOME
        "sync", "settings", "Settings" -> AdminNavDestination.SETTINGS_SYNC
        else -> null
    }

    fun allowedDestinations(): List<AdminNavDestination> {
        val role = _uiState.value.currentAdmin?.role?.trim()?.lowercase(Locale.US) ?: return emptyList()
        val settings = _uiState.value.appSettings
        val normalizedHidden = settings.hiddenAdminTabs.map { it.trim().lowercase(Locale.US) }.toSet()

        val baseList = when (role) {
            "content_manager" -> listOf(AdminNavDestination.DASHBOARD, AdminNavDestination.CONTENT, AdminNavDestination.TAXONOMY, AdminNavDestination.ERROR_LINKS)
            "user_manager" -> listOf(AdminNavDestination.DASHBOARD, AdminNavDestination.USERS, AdminNavDestination.SELECTED_CONTENT)
            "manager" -> listOf(AdminNavDestination.DASHBOARD, AdminNavDestination.USERS, AdminNavDestination.SELECTED_CONTENT, AdminNavDestination.CONTENT, AdminNavDestination.TAXONOMY)
            "owner", "admin", "super_admin", "superadmin" -> AdminNavDestination.entries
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

        return if (role == "owner" || role == "super_admin" || role == "superadmin") ordered else ordered.filterNot { dest ->
            dest != AdminNavDestination.SETTINGS_SYNC && (
                normalizedHidden.contains(dest.id.lowercase(Locale.US)) ||
                normalizedHidden.contains(dest.name.lowercase(Locale.US))
            )
        }
    }

    fun setManagedByFilter(managerUid: String?) {
        _uiState.update { it.copy(managedByFilterUid = managerUid) }
    }

    // ==================== DATA LOADING, CACHE & DELTA REFRESH ====================

    private fun applyPendingBundleOverlay(
        bundle: LocalAdminCache.PendingContentBundle,
        content: List<ContentItem>,
        genres: List<Genre>,
        languages: List<Language>,
        qualities: List<Quality>,
        collections: List<AppCollection>
    ): Tuple5Content {
        val cMap = linkedMapOf<String, ContentItem>()
        content.forEach { c ->
            if (!bundle.deletedContentIds.contains(c.id)) {
                cMap[c.id] = bundle.contentUpdates[c.id] ?: c
            }
        }
        bundle.contentUpdates.forEach { (id, upd) ->
            if (!bundle.deletedContentIds.contains(id) && !cMap.containsKey(id)) {
                cMap[id] = upd
            }
        }
        val nextContent = cMap.values.sortedWith(
            compareByDescending<ContentItem> { it.order }
                .thenByDescending { it.createdAt }
        )

        val gMap = linkedMapOf<String, Genre>()
        genres.forEach { if (!bundle.deletedGenreIds.contains(it.id)) gMap[it.id] = bundle.genreUpdates[it.id] ?: it }
        bundle.genreUpdates.forEach { (id, g) -> if (!bundle.deletedGenreIds.contains(id)) gMap[id] = g }
        val nextGenres = gMap.values.sortedBy { it.order }

        val lMap = linkedMapOf<String, Language>()
        languages.forEach { if (!bundle.deletedLanguageIds.contains(it.id)) lMap[it.id] = bundle.languageUpdates[it.id] ?: it }
        bundle.languageUpdates.forEach { (id, l) -> if (!bundle.deletedLanguageIds.contains(id)) lMap[id] = l }
        val nextLangs = lMap.values.sortedBy { it.order }

        val qMap = linkedMapOf<String, Quality>()
        qualities.forEach { if (!bundle.deletedQualityIds.contains(it.id)) qMap[it.id] = bundle.qualityUpdates[it.id] ?: it }
        bundle.qualityUpdates.forEach { (id, q) -> if (!bundle.deletedQualityIds.contains(id)) qMap[id] = q }
        val nextQuals = qMap.values.sortedBy { it.order }

        val colMap = linkedMapOf<String, AppCollection>()
        collections.forEach { if (!bundle.deletedCollectionIds.contains(it.id)) colMap[it.id] = bundle.collectionUpdates[it.id] ?: it }
        bundle.collectionUpdates.forEach { (id, col) -> if (!bundle.deletedCollectionIds.contains(id)) colMap[id] = col }
        val nextCols = colMap.values.sortedBy { it.order }

        return Tuple5Content(nextContent, nextGenres, nextLangs, nextQuals, nextCols)
    }

    private data class Tuple5Content(
        val content: List<ContentItem>,
        val genres: List<Genre>,
        val languages: List<Language>,
        val qualities: List<Quality>,
        val collections: List<AppCollection>
    )

    private fun applyPendingUsersOverlay(
        users: List<UserProfile>,
        pending: Map<String, Map<String, Any?>>
    ): List<UserProfile> {
        if (pending.isEmpty()) return users
        val existingUids = users.mapTo(mutableSetOf()) { it.uid }
        val overlaid = users.mapNotNull { u ->
            val fields = pending[u.uid] ?: return@mapNotNull u
            if (fields["__DELETE_USER__"] == true) null else applyLocalFields(u, fields)
        }.toMutableList()

        // Preserve any locally added pending users not yet present in server users list
        pending.forEach { (uid, fields) ->
            if (!existingUids.contains(uid) && fields["__DELETE_USER__"] != true) {
                if (uid.startsWith("pending_") || fields.containsKey("email") || fields.containsKey("phone") || fields.containsKey("displayName")) {
                    val base = UserProfile(
                        uid = uid,
                        email = fields["email"]?.toString().orEmpty(),
                        displayName = fields["displayName"]?.toString().orEmpty(),
                        phone = fields["phone"]?.toString(),
                        city = fields["city"]?.toString(),
                        role = fields["role"]?.toString() ?: "user",
                        status = fields["status"]?.toString() ?: "pending",
                        expiryDate = fields["expiryDate"]?.toString()?.takeIf { it != "__DELETE_FIELD__" },
                        createdAt = fields["createdAt"]?.toString() ?: ChunkCodec.getNowUtcIso(),
                        updatedAt = fields["updatedAt"]?.toString() ?: ChunkCodec.getNowUtcIso(),
                        rawFields = fields.filterValues { it != "__DELETE_FIELD__" }
                    )
                    overlaid.add(0, applyLocalFields(base, fields))
                }
            }
        }
        return overlaid
    }

    private var autoRegisteredFcmUid: String? = null

    fun loadAllAdminData(
        isManualRefresh: Boolean = false,
        forceFull: Boolean = false,
        cacheOnly: Boolean = !isManualRefresh
    ) {
        val signedInAdmin = _uiState.value.currentAdmin
        if (signedInAdmin != null && (autoRegisteredFcmUid != signedInAdmin.uid || isManualRefresh || forceFull)) {
            autoRegisteredFcmUid = signedInAdmin.uid
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    repo.registerAdminFcmToken(
                        uid = signedInAdmin.uid,
                        email = signedInAdmin.email,
                        force = isManualRefresh || forceFull
                    )
                }
            }
        }
        viewModelScope.launch {
            val savedBundle = withContext(Dispatchers.IO) { LocalAdminCache.loadPendingContentBundle() }
            val savedUserPending = withContext(Dispatchers.IO) { LocalAdminCache.loadPendingUserUpdates() }
            val savedBatchPrefs = withContext(Dispatchers.IO) { LocalAdminCache.loadBatchMediaPrefs() }

            if (isManualRefresh || !cacheOnly) {
                _uiState.update {
                    if (isManualRefresh) {
                        it.copy(
                            isRefreshing = true,
                            pendingContentBundle = savedBundle,
                            pendingUserUpdates = savedUserPending,
                            batchMediaPrefs = savedBatchPrefs ?: it.batchMediaPrefs
                        )
                    } else {
                        it.copy(
                            isLoading = true,
                            pendingContentBundle = savedBundle,
                            pendingUserUpdates = savedUserPending,
                            batchMediaPrefs = savedBatchPrefs ?: it.batchMediaPrefs
                        )
                    }
                }
            }

            try {
                val fbUser = if (isManualRefresh) repo.getCurrentFirebaseUser() else null
                val adminDef = if (isManualRefresh && fbUser != null) {
                    async {
                        runCatching {
                            repo.fetchOrBuildAdminProfile(
                                fbUser.uid,
                                fbUser.email.orEmpty(),
                                fbUser.displayName.orEmpty()
                            )
                        }.getOrNull()
                    }
                } else null
                val usersDef = async {
                    runCatching {
                        repo.deltaRefreshUsers(
                            manual = isManualRefresh,
                            forceFull = forceFull,
                            cacheOnly = cacheOnly
                        )
                    }.getOrNull()
                }
                val catalogDef = async {
                    runCatching {
                        repo.deltaRefreshCatalog(
                            manual = isManualRefresh,
                            forceFull = forceFull,
                            cacheOnly = cacheOnly
                        )
                    }.getOrNull()
                }
                val incomeDef = async {
                    runCatching { repo.fetchIncomeRecords(forceNetwork = isManualRefresh, cacheOnly = cacheOnly) }
                        .getOrElse { withContext(Dispatchers.IO) { LocalAdminCache.loadIncomeRecords() } }
                }
                val notifHistDef = async {
                    runCatching { repo.fetchNotificationHistory(forceNetwork = isManualRefresh, cacheOnly = cacheOnly) }
                        .getOrElse { withContext(Dispatchers.IO) { LocalAdminCache.loadNotificationHistory() } }
                }
                val notifTplDef = async {
                    runCatching { repo.fetchNotificationTemplates(forceNetwork = isManualRefresh, cacheOnly = cacheOnly) }
                        .getOrElse { withContext(Dispatchers.IO) { LocalAdminCache.loadNotificationTemplates() } }
                }
                val settingsDef = async {
                    runCatching { repo.fetchAppSettings(forceNetwork = isManualRefresh, cacheOnly = cacheOnly) }.getOrNull()
                }
                val domainsDef = async {
                    runCatching { repo.fetchDomainSettings(forceNetwork = isManualRefresh, cacheOnly = cacheOnly) }.getOrNull()
                }
                val wlDef = async {
                    runCatching { repo.fetchWhitelistedPhoneEntries(forceNetwork = isManualRefresh, cacheOnly = cacheOnly) }
                        .getOrElse { withContext(Dispatchers.IO) { LocalAdminCache.loadWhitelistPhones() } }
                }
                val localContactsDef = async {
                    val ctx = LocalAdminCache.appContextOrNull()
                    val savedAcc = LocalAdminCache.loadSelectedContactsAccount()
                    val hasPerm = ctx != null && LocalContactsManager.hasContactsPermission(ctx)
                    val accounts = if (ctx != null) {
                        LocalContactsManager.discoverGoogleAccounts(ctx, savedAcc)
                    } else {
                        LocalContactsManager.KNOWN_ADMIN_ACCOUNTS
                    }
                    val effectiveAcc = if (ctx != null) {
                        LocalContactsManager.resolveEffectiveGoogleAccount(ctx, savedAcc).also { resolved ->
                            if (resolved != savedAcc) {
                                LocalAdminCache.saveSelectedContactsAccount(resolved)
                            }
                        }
                    } else savedAcc
                    Triple(effectiveAcc, accounts, hasPerm)
                }

                val refreshedAdmin = adminDef?.await()
                val usersDelta = usersDef.await()
                val catalogDelta = catalogDef.await()
                val incomes = incomeDef.await()
                val notifHistory = notifHistDef.await()
                val notifTemplates = notifTplDef.await()
                val settingsPair = settingsDef.await()
                val domains = domainsDef.await()
                val wl = wlDef.await()
                val (savedAcc, discoveredAccounts, hasContactsPerm) = localContactsDef.await()

                val rawUsers = usersDelta?.users ?: _uiState.value.users
                val users = applyPendingUsersOverlay(rawUsers, savedUserPending)
                val overlayed = if (catalogDelta != null) {
                    applyPendingBundleOverlay(
                        savedBundle,
                        catalogDelta.content,
                        catalogDelta.genres,
                        catalogDelta.languages,
                        catalogDelta.qualities,
                        catalogDelta.collections
                    )
                } else {
                    Tuple5Content(
                        _uiState.value.contentList,
                        _uiState.value.genres,
                        _uiState.value.languages,
                        _uiState.value.qualities,
                        _uiState.value.collections
                    )
                }

                val derivedOrders = ChunkCodec.deriveOrdersFromUsers(users)
                val derivedRequests = aggregateMovieRequests(users)
                val contentById = overlayed.content.associateBy { it.id }
                val derivedReports = users.flatMap { u ->
                    u.reportedLinks.map { r ->
                        ChunkCodec.hydrateReportedLink(r, contentById)
                    }
                }.sortedByDescending { ChunkCodec.parseVersionTime(it.createdAt) }

                if (isManualRefresh) {
                    LocalAdminCache.lastFullRefreshAt = System.currentTimeMillis()
                }

                _uiState.update { state ->
                    state.copy(
                        isCheckingAuth = false,
                        isLoading = false,
                        isRefreshing = false,
                        currentAdmin = refreshedAdmin ?: state.currentAdmin,
                        users = users,
                        allUserReviews = repo.getAllCachedUserReviews(),
                        contentList = overlayed.content,
                        genres = overlayed.genres,
                        languages = overlayed.languages,
                        qualities = overlayed.qualities,
                        collections = overlayed.collections,
                        pendingContentBundle = savedBundle,
                        pendingUserUpdates = savedUserPending,
                        batchMediaPrefs = savedBatchPrefs ?: state.batchMediaPrefs,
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
                        selectedContactsAccount = savedAcc,
                        availableContactsAccounts = discoveredAccounts,
                        hasContactsPermission = hasContactsPerm
                    )
                }
                if (LocalAdminCache.isContactsBridgeEnabled()) {
                    LocalAdminCache.appContextOrNull()?.let { ContactsSyncWorker.syncPeriodicSchedule(it, true) }
                    viewModelScope.launch(Dispatchers.IO) {
                        syncBridgeRegistrationSilently(savedAcc)
                        catchUpContactsBridgeDeltasInternal(manual = false)
                        rebuildContactsJsonFromUsersInternal(users, autoPushR2 = true)
                    }
                } else {
                    rebuildContactsJsonFromUsers(users, autoPushR2 = !cacheOnly)
                }
                if (isManualRefresh) {
                    val cChunks = catalogDelta?.fetchedChunks ?: 0
                    val uUpd = usersDelta?.updatedCount ?: 0
                    showToast("Full refresh complete ($cChunks catalog chunk(s), $uUpd user(s))")
                }
                if (usersDelta != null && !usersDelta.fromCache && usersDelta.updatedUsers.isNotEmpty()) {
                    autoSyncUserContactsSilently(usersDelta.updatedUsers)
                } else if (catalogDelta != null && !catalogDelta.fromCache && catalogDelta.fetchedChunks > 0) {
                    autoSyncContactsDiffSilently(users)
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isCheckingAuth = false, isLoading = false, isRefreshing = false) }
                if (isManualRefresh || !cacheOnly) {
                    showToast("Refresh error: ${e.message}")
                }
            }
        }
    }

    fun refreshCatalogDelta(forceFull: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            runCatching { repo.deltaRefreshCatalog(manual = true, forceFull = forceFull) }
                .onSuccess { delta ->
                    val bundle = _uiState.value.pendingContentBundle
                    val overlayed = applyPendingBundleOverlay(bundle, delta.content, delta.genres, delta.languages, delta.qualities, delta.collections)
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            contentList = overlayed.content,
                            genres = overlayed.genres,
                            languages = overlayed.languages,
                            qualities = overlayed.qualities,
                            collections = overlayed.collections
                        )
                    }
                    showToast(if (forceFull) "Full catalog reloaded" else "Catalog synced (${delta.fetchedChunks} chunk(s))")
                    if (delta.fetchedChunks > 0) {
                        viewModelScope.launch(Dispatchers.IO) {
                            autoSyncContactsDiffSilently(_uiState.value.users)
                        }
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isRefreshing = false) }
                    showToast("Catalog refresh failed: ${err.message}")
                }
        }
    }

    /**
     * Content-tab main Refresh button handler:
     * - Checks and compares local cache against Cloudflare R2.
     * - Pushes local chunks that need pushing (local newer / local-only / deleted locally after sync).
     * - Fetches ONLY newer versions from R2 (never force-pulls or overwrites local pending edits).
     */
    fun refreshCatalogViaR2() {
        val curState = _uiState.value
        if (curState.isRefreshing) return
        if (curState.targetSyncStates[SyncTargetType.R2]?.isBusy == true) {
            showToast("R2 sync already in progress...")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            try {
                val inspectedState = inspectTargetInternal(
                    target = SyncTargetType.R2,
                    repoOverride = null,
                    patOverride = null,
                    preserveBanners = false
                )
                if (!inspectedState.inspectError.isNullOrBlank() && inspectedState.diffItems.isEmpty()) {
                    throw Exception(inspectedState.inspectError)
                }

                val plan = CatalogSyncEngine.extractR2RefreshPlan(inspectedState.diffItems)
                if (plan.totalActions == 0) {
                    _uiState.update { it.copy(isRefreshing = false) }
                    showToast("R2 refresh: all catalog items are up to date")
                    return@launch
                }

                var idToken = getFirebaseIdToken(forceRefresh = false).ifBlank {
                    getFirebaseIdToken(forceRefresh = true)
                }
                if (idToken.isBlank()) {
                    throw Exception("Authentication required. Please sign in again.")
                }

                var pushedCount = 0
                var deletedCount = 0
                var updatedNewerCount = 0

                // Phase 1: Push items that need pushing to R2
                if (plan.itemsToPush.isNotEmpty() || plan.itemsToRemove.isNotEmpty()) {
                    val freshSnapshots = withContext(Dispatchers.IO) { buildCurrentLocalSnapshots(_uiState.value) }
                    val validPushSync = plan.itemsToPush.filter { item ->
                        when (item.category) {
                            LocalSyncCategory.CONTENT -> freshSnapshots.contentChunks.containsKey(item.key)
                            LocalSyncCategory.METADATA -> freshSnapshots.metadata.hasData
                            LocalSyncCategory.COLLECTIONS -> freshSnapshots.collections.hasData
                            LocalSyncCategory.SETTINGS -> freshSnapshots.settings.hasData
                            LocalSyncCategory.REVIEWS -> freshSnapshots.reviews.hasData
                            LocalSyncCategory.PLAYSTORE -> false
                        }
                    }
                    if (validPushSync.isNotEmpty() || plan.itemsToRemove.isNotEmpty()) {
                        updateTargetSyncState(SyncTargetType.R2) { it.copy(isPushing = true, inspectError = null) }
                        val uploadPayload = withContext(Dispatchers.IO) {
                            CatalogSyncEngine.buildSelectiveUploadPayload(
                                snapshots = freshSnapshots,
                                itemsToSync = validPushSync,
                                itemsToRemove = plan.itemsToRemove,
                                remoteVersionJson = inspectedState.remoteVersionJson
                            )
                        }
                        if (uploadPayload.fileCount > 0 || uploadPayload.deleteCount > 0) {
                            val (syncRes, tokNext) = executeWithTokenRefresh(idToken) { tok ->
                                ApiClient.syncR2Chunks(
                                    files = uploadPayload.files,
                                    deletePaths = uploadPayload.deletePaths,
                                    versionUpdates = uploadPayload.versionUpdates,
                                    idToken = tok
                                ).getOrThrow()
                            }
                            idToken = tokNext
                            pushedCount = syncRes.syncedPaths.size
                            deletedCount = syncRes.deletedPaths.size

                            withContext(Dispatchers.IO) {
                                val savedDigests = LocalAdminCache.loadTargetSyncedDigests(SyncTargetType.R2)
                                uploadPayload.stagedDigestsByKey.forEach { (k, dig) ->
                                    val rVer = uploadPayload.stagedRemoteVersionsByKey[k].orEmpty()
                                    savedDigests[k] = SavedRemoteSyncRecord(digest = dig, remoteVersion = rVer)
                                }
                                plan.itemsToRemove.forEach { rem -> savedDigests.remove(rem.key) }
                                LocalAdminCache.saveTargetSyncedDigests(SyncTargetType.R2, savedDigests)

                                val localMeta = LocalAdminCache.loadChunkMetaVersions()
                                uploadPayload.stagedLocalVersionsByKey.forEach { (k, ver) ->
                                    when {
                                        k.startsWith("movie_chunk_") || k.startsWith("series_chunk_") -> {
                                            val cnt = freshSnapshots.contentChunks[k]?.count ?: 0
                                            localMeta[k] = mapOf("updatedAt" to ver, "count" to cnt)
                                        }
                                        k == "collections" -> {
                                            localMeta[k] = mapOf(
                                                "updatedAt" to ver,
                                                "latestChunkId" to freshSnapshots.collections.latestChunkId,
                                                "count" to freshSnapshots.collections.count
                                            )
                                        }
                                        k == "userReviews" -> {
                                            localMeta[k] = mapOf(
                                                "updatedAt" to ver,
                                                "count" to freshSnapshots.reviews.count
                                            )
                                        }
                                        else -> localMeta[k] = mapOf("updatedAt" to ver)
                                    }
                                }
                                plan.itemsToRemove.forEach { rem -> localMeta.remove(rem.key) }
                                LocalAdminCache.saveChunkMetaVersions(localMeta)
                                uploadPayload.stagedLocalVersionsByKey["settings"]?.let { settingsVer ->
                                    val curRaw = _uiState.value.rawSettingsData.toMutableMap()
                                    curRaw["updatedAt"] = settingsVer
                                    LocalAdminCache.saveAppSettingsRaw(curRaw)
                                    LocalAdminCache.pendingSettingsUpdates = false
                                    _uiState.update { stCur -> stCur.copy(rawSettingsData = curRaw) }
                                }
                            }
                        }
                        updateTargetSyncState(SyncTargetType.R2) {
                            it.copy(
                                isPushing = false,
                                lastSyncSummary = if (pushedCount > 0 || deletedCount > 0) {
                                    buildString {
                                        append("Pushed $pushedCount item(s)")
                                        if (deletedCount > 0) append(", removed $deletedCount")
                                        append(" to R2.")
                                    }
                                } else it.lastSyncSummary
                            )
                        }
                    }
                }

                // Phase 2: Fetch ONLY newer remote versions from R2 (no full pull / no overwrite of local edits)
                if (plan.newerRemoteItems.isNotEmpty()) {
                    updateTargetSyncState(SyncTargetType.R2) { it.copy(isPulling = true, inspectError = null) }
                    val allPaths = plan.newerRemoteItems.map { it.filePath }.distinct()
                    val pulledChunksMap = linkedMapOf<String, JSONObject>()
                    val pulledDigestsMap = linkedMapOf<String, RemoteTargetDigestEntry>()
                    var latestVersionJson = inspectedState.remoteVersionJson
                    for ((idx, batch) in allPaths.chunked(20).withIndex()) {
                        val (pullRes, tokNext) = executeWithTokenRefresh(idToken) { tok ->
                            ApiClient.pullR2Chunks(batch, idx == 0, tok).getOrThrow()
                        }
                        idToken = tokNext
                        pulledChunksMap.putAll(pullRes.chunks)
                        pulledDigestsMap.putAll(pullRes.digests)
                        if (pullRes.versionJson != null) {
                            latestVersionJson = pullRes.versionJson
                        }
                    }
                    updatedNewerCount = applyPulledTargetChunksToLocal(
                        target = SyncTargetType.R2,
                        isForcePull = false,
                        pulledByPath = pulledChunksMap,
                        diffByPath = plan.newerRemoteItems.associateBy { it.filePath },
                        serverDigests = pulledDigestsMap,
                        remoteVersionJsonFallback = latestVersionJson,
                        clearFirestorePending = false
                    )
                    updateTargetSyncState(SyncTargetType.R2) {
                        it.copy(
                            isPulling = false,
                            lastPullSummary = if (updatedNewerCount > 0) {
                                "Updated $updatedNewerCount newer item(s) from R2."
                            } else it.lastPullSummary
                        )
                    }
                }

                inspectTargetInternal(
                    target = SyncTargetType.R2,
                    repoOverride = null,
                    patOverride = null,
                    preserveBanners = true
                )
                _uiState.update { it.copy(isRefreshing = false) }
                val parts = buildList {
                    if (pushedCount > 0) add("pushed $pushedCount")
                    if (deletedCount > 0) add("removed $deletedCount")
                    if (updatedNewerCount > 0) add("updated $updatedNewerCount newer")
                }
                showToast(
                    if (parts.isNotEmpty()) "R2 refresh: ${parts.joinToString(", ")}"
                    else "R2 refresh: all catalog items are up to date"
                )
            } catch (err: Exception) {
                updateTargetSyncState(SyncTargetType.R2) {
                    it.copy(
                        isInspecting = false,
                        isPulling = false,
                        isPushing = false,
                        inspectError = err.message ?: "R2 refresh failed"
                    )
                }
                _uiState.update { it.copy(isRefreshing = false) }
                showToast("R2 refresh failed: ${err.message}")
            }
        }
    }

    fun refreshUsersDelta(forceFull: Boolean = false, silent: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            runCatching { repo.deltaRefreshUsers(manual = true, forceFull = forceFull) }
                .onSuccess { delta ->
                    val cachedPending = withContext(Dispatchers.IO) { LocalAdminCache.loadPendingUserUpdates() }
                    val pending = if (cachedPending.isNotEmpty()) {
                        val merged = cachedPending.toMutableMap()
                        _uiState.value.pendingUserUpdates.forEach { (uid, fields) ->
                            val existing = (merged[uid] ?: emptyMap()).toMutableMap()
                            existing.putAll(fields)
                            merged[uid] = existing
                        }
                        merged
                    } else {
                        _uiState.value.pendingUserUpdates
                    }
                    val mergedUsers = applyPendingUsersOverlay(delta.users, pending)
                    val catalogById = _uiState.value.contentList.associateBy { it.id }
                    val derivedReports = mergedUsers.flatMap { u ->
                        u.reportedLinks.map { r ->
                            ChunkCodec.hydrateReportedLink(r, catalogById)
                        }
                    }.sortedByDescending { ChunkCodec.parseVersionTime(it.createdAt) }
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            users = mergedUsers,
                            allUserReviews = repo.getAllCachedUserReviews(),
                            pendingUserUpdates = pending,
                            orders = ChunkCodec.deriveOrdersFromUsers(mergedUsers),
                            movieRequests = aggregateMovieRequests(mergedUsers),
                            reportedLinks = derivedReports
                        )
                    }
                    if (!silent) {
                        showToast(if (forceFull) "All ${mergedUsers.size} users reloaded" else "Users synced (${delta.updatedCount} updated, ${delta.deletedCount} removed)")
                    }
                    if (!delta.fromCache) {
                        rebuildContactsJsonFromUsers(mergedUsers, autoPushR2 = true)
                    }
                    if (!delta.fromCache && delta.updatedUsers.isNotEmpty()) {
                        autoSyncUserContactsSilently(delta.updatedUsers)
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isRefreshing = false) }
                    showToast("Users refresh failed: ${err.message}")
                }
        }
    }

    fun refreshIncomeOnly() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            runCatching { repo.fetchIncomeRecords(forceNetwork = true) }
                .onSuccess { list ->
                    _uiState.update { it.copy(isRefreshing = false, incomeRecords = list) }
                    showToast("Income records synced (${list.size})")
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isRefreshing = false) }
                    showToast("Income refresh failed: ${err.message}")
                }
        }
    }

    fun refreshAnalyticsData(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) {
                _uiState.update { it.copy(isRefreshing = true) }
            }
            runCatching {
                coroutineScope {
                    val usersDef = async { repo.deltaRefreshUsers(manual = true, forceFull = false) }
                    val incomeDef = async { repo.fetchIncomeRecords(forceNetwork = true) }
                    usersDef.await() to incomeDef.await()
                }
            }.onSuccess { (delta, incomes) ->
                val cachedPending = withContext(Dispatchers.IO) { LocalAdminCache.loadPendingUserUpdates() }
                val pending = if (cachedPending.isNotEmpty()) {
                    val merged = cachedPending.toMutableMap()
                    _uiState.value.pendingUserUpdates.forEach { (uid, fields) ->
                        val existing = (merged[uid] ?: emptyMap()).toMutableMap()
                        existing.putAll(fields)
                        merged[uid] = existing
                    }
                    merged
                } else {
                    _uiState.value.pendingUserUpdates
                }
                val mergedUsers = applyPendingUsersOverlay(delta.users, pending)
                val catalogById = _uiState.value.contentList.associateBy { it.id }
                val derivedReports = mergedUsers.flatMap { u ->
                    u.reportedLinks.map { r ->
                        ChunkCodec.hydrateReportedLink(r, catalogById)
                    }
                }.sortedByDescending { ChunkCodec.parseVersionTime(it.createdAt) }
                _uiState.update {
                    it.copy(
                        isRefreshing = false,
                        users = mergedUsers,
                        allUserReviews = repo.getAllCachedUserReviews(),
                        pendingUserUpdates = pending,
                        orders = ChunkCodec.deriveOrdersFromUsers(mergedUsers),
                        movieRequests = aggregateMovieRequests(mergedUsers),
                        reportedLinks = derivedReports,
                        incomeRecords = incomes
                    )
                }
                if (!silent) {
                    showToast("Analytics & income synced (${delta.updatedCount} user update(s))")
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isRefreshing = false) }
                if (!silent) {
                    showToast("Analytics refresh failed: ${err.message}")
                }
            }
        }
    }

    fun refreshNotificationsOnly() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            runCatching {
                coroutineScope {
                    val histDef = async { repo.fetchNotificationHistory(forceNetwork = true) }
                    val tplDef = async { repo.fetchNotificationTemplates(forceNetwork = true) }
                    histDef.await() to tplDef.await()
                }
            }.onSuccess { (history, templates) ->
                _uiState.update {
                    it.copy(isRefreshing = false, notificationHistory = history, notificationTemplates = templates)
                }
                showToast("Notifications & templates synced (${history.size} logs, ${templates.size} templates)")
            }.onFailure { err ->
                _uiState.update { it.copy(isRefreshing = false) }
                showToast("Notifications refresh failed: ${err.message}")
            }
        }
    }

    fun refreshSettingsAndSyncMetaOnly() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            runCatching {
                coroutineScope {
                    val sDef = async { repo.fetchAppSettings(forceNetwork = true) }
                    val dDef = async { repo.fetchDomainSettings(forceNetwork = true) }
                    val wDef = async { repo.fetchWhitelistedPhoneEntries(forceNetwork = true) }
                    Triple(sDef.await(), dDef.await(), wDef.await())
                }
            }.onSuccess { (settingsPair, domains, wl) ->
                refreshLocalContactsState()
                _uiState.update { state ->
                    state.copy(
                        isRefreshing = false,
                        appSettings = settingsPair.first,
                        rawSettingsData = settingsPair.second,
                        domainSettings = domains,
                        whitelistEntries = wl
                    )
                }
                showToast("Settings & configuration synced from Firestore")
            }.onFailure { err ->
                _uiState.update { it.copy(isRefreshing = false) }
                showToast("Settings refresh failed: ${err.message}")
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

    private fun normalizeQueuedFields(fields: Map<String, Any?>): Map<String, Any?> {
        if (!fields.containsKey("expiryDate") && !fields.containsKey("phone")) return fields
        val copy = fields.toMutableMap()
        if (copy.containsKey("expiryDate")) {
            val rawExp = copy["expiryDate"]?.toString()
            if (rawExp != null && rawExp != "__DELETE_FIELD__") {
                val norm = ChunkCodec.normalizeExpiryForSave(rawExp)
                copy["expiryDate"] = norm ?: "__DELETE_FIELD__"
            }
        }
        if (copy.containsKey("phone")) {
            val rawPhone = copy["phone"]?.toString()
            if (rawPhone != null && rawPhone != "__DELETE_FIELD__") {
                val trimmed = rawPhone.trim()
                if (trimmed.isBlank()) {
                    copy["phone"] = "__DELETE_FIELD__"
                } else {
                    copy["phone"] = ChunkCodec.standardizePhone(trimmed).ifBlank { trimmed }
                }
            }
        }
        return copy
    }

    fun queueUserUpdate(uid: String, fields: Map<String, Any?>) {
        if (fields.isEmpty()) return
        val normFields = normalizeQueuedFields(fields)
        val stagedPhone = normFields["phone"]?.toString()?.takeIf { it.isNotBlank() && it != "__DELETE_FIELD__" }
        if (stagedPhone != null) {
            val conflictUser = _uiState.value.users.firstOrNull { other ->
                other.uid != uid && ChunkCodec.standardizePhone(other.phone) == stagedPhone
            }
            if (conflictUser != null) {
                showToast("WhatsApp number $stagedPhone is already used by ${conflictUser.effectiveName}")
                return
            }
        }
        _uiState.update { state ->
            val prevUser = state.users.find { it.uid == uid }
            if (prevUser != null && normFields["__DELETE_USER__"] != true) {
                val mBaseline = LocalAdminCache.loadPendingMembershipBaseline().toMutableMap()
                val existingEntry = mBaseline[uid]
                if (existingEntry == null) {
                    mBaseline[uid] = LocalAdminCache.PendingMembershipBaseline(
                        snapshot = ChunkCodec.normalizeMembershipSnapshot(prevUser),
                        rawExpiryDate = prevUser.expiryDate,
                        skipNotif = false
                    )
                    LocalAdminCache.savePendingMembershipBaseline(mBaseline)
                } else if (existingEntry.skipNotif) {
                    mBaseline[uid] = existingEntry.copy(skipNotif = false)
                    LocalAdminCache.savePendingMembershipBaseline(mBaseline)
                }
            }
            if (normFields.containsKey("assignedContent")) {
                val baseline = LocalAdminCache.loadPendingAssignedBaseline().toMutableMap()
                if (!baseline.containsKey(uid)) {
                    val prevIds = prevUser?.assignedContent ?: emptyList()
                    baseline[uid] = prevIds
                    LocalAdminCache.savePendingAssignedBaseline(baseline)
                }
            }
            val updatedUsers = state.users.map { u -> if (u.uid != uid) u else applyLocalFields(u, normFields) }
            val currentPending = state.pendingUserUpdates.toMutableMap()
            val merged = (currentPending[uid] ?: emptyMap()).toMutableMap()
            merged.putAll(normFields)
            currentPending[uid] = merged
            LocalAdminCache.savePendingUserUpdates(currentPending)
            state.copy(users = updatedUsers, pendingUserUpdates = currentPending)
        }
        showToast("Staged user change for sync")
    }

    fun queueBulkUserUpdates(updatesMap: Map<String, Map<String, Any?>>, skipMembershipNotif: Boolean = false) {
        if (updatesMap.isEmpty()) return
        val normalizedMap = updatesMap.mapValues { (_, fields) -> normalizeQueuedFields(fields) }
        _uiState.update { state ->
            val baseline = LocalAdminCache.loadPendingAssignedBaseline().toMutableMap()
            var baselineDirty = false
            val mBaseline = LocalAdminCache.loadPendingMembershipBaseline().toMutableMap()
            var mBaselineDirty = false
            val usersById = state.users.associateBy { it.uid }
            normalizedMap.forEach { (uid, fields) ->
                val prevUser = usersById[uid]
                if (prevUser != null && fields["__DELETE_USER__"] != true) {
                    val existingEntry = mBaseline[uid]
                    if (existingEntry == null) {
                        mBaseline[uid] = LocalAdminCache.PendingMembershipBaseline(
                            snapshot = ChunkCodec.normalizeMembershipSnapshot(prevUser),
                            rawExpiryDate = prevUser.expiryDate,
                            skipNotif = skipMembershipNotif
                        )
                        mBaselineDirty = true
                    } else if (!skipMembershipNotif && existingEntry.skipNotif) {
                        mBaseline[uid] = existingEntry.copy(skipNotif = false)
                        mBaselineDirty = true
                    }
                }
                if (fields.containsKey("assignedContent") && !baseline.containsKey(uid)) {
                    baseline[uid] = prevUser?.assignedContent ?: emptyList()
                    baselineDirty = true
                }
            }
            if (baselineDirty) {
                LocalAdminCache.savePendingAssignedBaseline(baseline)
            }
            if (mBaselineDirty) {
                LocalAdminCache.savePendingMembershipBaseline(mBaseline)
            }
            val updatedUsers = state.users.map { u ->
                val f = normalizedMap[u.uid]
                if (f == null) u else applyLocalFields(u, f)
            }
            val currentPending = state.pendingUserUpdates.toMutableMap()
            normalizedMap.forEach { (uid, fields) ->
                val merged = (currentPending[uid] ?: emptyMap()).toMutableMap()
                merged.putAll(fields)
                currentPending[uid] = merged
            }
            LocalAdminCache.savePendingUserUpdates(currentPending)
            state.copy(users = updatedUsers, pendingUserUpdates = currentPending)
        }
        showToast("Staged ${normalizedMap.size} user update(s) for sync")
    }

    private fun applyLocalFields(u: UserProfile, fields: Map<String, Any?>): UserProfile {
        val normalizedPhone = if (fields.containsKey("phone")) {
            val raw = fields["phone"]?.toString()?.trim()
            if (raw.isNullOrBlank() || raw == "__DELETE_FIELD__") null
            else ChunkCodec.standardizePhone(raw).ifBlank { raw }
        } else {
            u.phone
        }
        @Suppress("UNCHECKED_CAST")
        val updatedRaw = u.rawFields.toMutableMap().apply {
            fields.forEach { (k, v) ->
                if (v == "__DELETE_FIELD__") {
                    remove(k)
                } else if (k == "phone") {
                    if (normalizedPhone == null) remove(k) else put(k, normalizedPhone)
                } else {
                    put(k, v)
                }
            }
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
            phone = normalizedPhone,
            city = if (fields.containsKey("city")) fields["city"]?.toString()?.takeIf { it != "__DELETE_FIELD__" } else u.city,
            gender = if (fields.containsKey("gender")) fields["gender"]?.toString()?.takeIf { it != "__DELETE_FIELD__" } else u.gender,
            dob = if (fields.containsKey("dob")) fields["dob"]?.toString()?.takeIf { it != "__DELETE_FIELD__" } else u.dob,
            favorites = (fields["favorites"] as? List<String>) ?: u.favorites,
            watchLater = (fields["watchLater"] as? List<String>) ?: u.watchLater,
            assignedContent = (fields["assignedContent"] as? List<String>) ?: u.assignedContent,
            timeSpent = (fields["timeSpent"] as? Number)?.toLong() ?: u.timeSpent,
            androidTimeSpent = (fields["android_timeSpent"] as? Number)?.toLong() ?: u.androidTimeSpent,
            sessionsCount = (fields["sessionsCount"] as? Number)?.toInt() ?: u.sessionsCount,
            permissions = (fields["permissions"] as? List<String>) ?: u.permissions,
            isUserManager = (fields["isUserManager"] as? Boolean) ?: u.isUserManager,
            managedBy = if (fields.containsKey("managedBy")) fields["managedBy"]?.toString()?.takeIf { it != "__DELETE_FIELD__" } else u.managedBy,
            expiryNoticeSent = if (fields.containsKey("exN")) {
                fields["exN"] != "__DELETE_FIELD__"
            } else {
                (fields["expiryNoticeSent"] as? Boolean) ?: u.expiryNoticeSent
            },
            playSub = if (fields.containsKey("playSub")) {
                if (fields["playSub"] == "__DELETE_FIELD__") null
                else ChunkCodec.normalizePlaySubMap(fields["playSub"])
            } else {
                u.playSub
            },
            rawFields = updatedRaw
        )
        return ChunkCodec.normalizeUser(updated)
    }

    fun syncPendingUserChanges() {
        val pending = _uiState.value.pendingUserUpdates
        if (pending.isEmpty()) return
        val adminName = _uiState.value.currentAdmin?.effectiveName ?: "Admin"
        val usersByUid = _uiState.value.users.associateBy { it.uid }
        val contentById = _uiState.value.contentList.associateBy { it.id }
        val assignedBaseline = LocalAdminCache.loadPendingAssignedBaseline()
        val membershipBaseline = LocalAdminCache.loadPendingMembershipBaseline()
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingUsers = true) }
            try {
                repo.commitPendingUserUpdates(pending)
                LocalAdminCache.savePendingUserUpdates(emptyMap())
                LocalAdminCache.savePendingAssignedBaseline(emptyMap())
                LocalAdminCache.savePendingMembershipBaseline(emptyMap())
                val deletedUids = pending.filterValues { it["__DELETE_USER__"] == true }.keys
                _uiState.update { state ->
                    val nextUsers = if (deletedUids.isEmpty()) {
                        state.users
                    } else {
                        state.users.filterNot { it.uid in deletedUids }
                    }
                    val catalogById = state.contentList.associateBy { it.id }
                    val derivedReports = nextUsers.flatMap { u ->
                        u.reportedLinks.map { r -> ChunkCodec.hydrateReportedLink(r, catalogById) }
                    }.sortedByDescending { ChunkCodec.parseVersionTime(it.createdAt) }
                    state.copy(
                        isSyncingUsers = false,
                        pendingUserUpdates = emptyMap(),
                        users = nextUsers,
                        orders = ChunkCodec.deriveOrdersFromUsers(nextUsers),
                        movieRequests = aggregateMovieRequests(nextUsers),
                        reportedLinks = derivedReports
                    )
                }
                pending.forEach { (uid, fields) ->
                    if (fields["__DELETE_USER__"] != true) {
                        val baselineEntry = membershipBaseline[uid]
                        val afterUser = usersByUid[uid]
                        if (baselineEntry != null && !baselineEntry.skipNotif && afterUser != null) {
                            val afterSnap = ChunkCodec.normalizeMembershipSnapshot(afterUser)
                            if (ChunkCodec.hasMembershipChanged(baselineEntry.snapshot, afterSnap)) {
                                launch {
                                    runCatching {
                                        val resolvedEmail = (fields["email"]?.toString() ?: afterUser.email)
                                            .takeIf { ChunkCodec.isValidGmailAddress(it) }
                                        ApiClient.notifyMembershipUpdate(
                                            userId = uid,
                                            userEmail = resolvedEmail,
                                            userDisplayName = fields["displayName"]?.toString() ?: afterUser.effectiveName,
                                            newExpiryDate = afterUser.expiryDate,
                                            previousExpiryDate = baselineEntry.rawExpiryDate,
                                            role = afterSnap.role,
                                            status = afterSnap.status,
                                            adminName = adminName,
                                            previousRole = baselineEntry.snapshot.role,
                                            previousStatus = baselineEntry.snapshot.status
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (fields["__DELETE_USER__"] != true && fields.containsKey("assignedContent")) {
                        val nextAssigned = (fields["assignedContent"] as? List<*>)
                            ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotEmpty() } }
                            ?: emptyList()
                        val prevSet = (assignedBaseline[uid] ?: emptyList()).toSet()
                        val addedIds = nextAssigned.filter { it !in prevSet }.distinct()
                        if (addedIds.isNotEmpty()) {
                            val addedTitles = addedIds.map { rawId ->
                                val parts = rawId.split(":", limit = 2)
                                val cid = parts[0]
                                val sid = parts.getOrNull(1)
                                val content = contentById[cid]
                                if (content == null) {
                                    rawId
                                } else {
                                    val seasonNum = if (!sid.isNullOrBlank()) {
                                        content.seasons.find { it.id == sid }?.seasonNumber
                                    } else null
                                    if (seasonNum != null) "${content.title} - Season $seasonNum" else content.title
                                }
                            }
                            launch {
                                runCatching {
                                    ApiClient.notifyAssignedContent(
                                        userId = uid,
                                        addedContentIds = addedIds,
                                        addedContentTitles = addedTitles,
                                        adminName = adminName
                                    )
                                }
                            }
                        }
                    }
                }
                val usersToContactSync = pending.entries.mapNotNull { (uid, fields) ->
                    if (fields["__DELETE_USER__"] == true) null else usersByUid[uid]
                }
                autoSyncUserContactsSilently(usersToContactSync)
                showToast("Synced ${pending.size} user update(s) to Firestore")
            } catch (e: Exception) {
                _uiState.update { it.copy(isSyncingUsers = false) }
                showToast("Sync failed: ${e.message}")
            }
        }
    }

    fun discardPendingUserChanges() {
        LocalAdminCache.savePendingUserUpdates(emptyMap())
        LocalAdminCache.savePendingAssignedBaseline(emptyMap())
        LocalAdminCache.savePendingMembershipBaseline(emptyMap())
        viewModelScope.launch {
            val cached = runCatching { repo.deltaRefreshUsers(cacheOnly = true) }.getOrNull()
            _uiState.update { state ->
                val baseUsers = cached?.users ?: state.users
                val catalogById = state.contentList.associateBy { it.id }
                val derivedReports = baseUsers.flatMap { u ->
                    u.reportedLinks.map { r -> ChunkCodec.hydrateReportedLink(r, catalogById) }
                }.sortedByDescending { ChunkCodec.parseVersionTime(it.createdAt) }
                state.copy(
                    pendingUserUpdates = emptyMap(),
                    users = baseUsers,
                    orders = ChunkCodec.deriveOrdersFromUsers(baseUsers),
                    movieRequests = aggregateMovieRequests(baseUsers),
                    reportedLinks = derivedReports
                )
            }
            showToast("Discarded pending user edits; reloaded cache")
        }
    }

    private fun setBusyKey(key: String, busy: Boolean) {
        _uiState.update { st ->
            st.copy(busyActionKeys = if (busy) st.busyActionKeys + key else st.busyActionKeys - key)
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
        conshare: Boolean = false,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        if (_uiState.value.isCreatingUser) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCreatingUser = true) }
            try {
                val created = repo.createManualUser(email, displayName, phone, city, role, status, expiryDate, conshare)
                _uiState.update { it.copy(isCreatingUser = false, users = listOf(created) + it.users) }
                autoSyncUserContactsSilently(listOf(created))
                val msg = "Created ${created.effectiveName}"
                showToast(msg)
                onComplete?.invoke(true, msg)
            } catch (e: Exception) {
                _uiState.update { it.copy(isCreatingUser = false) }
                val msg = "Create failed: ${e.message}"
                showToast(msg)
                onComplete?.invoke(false, msg)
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
        conshare: Boolean = false,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        if (_uiState.value.isCreatingUser) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCreatingUser = true) }
            try {
                val claimed = repo.claimPendingUser(pendingUid, email, displayName, phone, city, role, status, expiryDate, conshare)
                _uiState.update { state ->
                    state.copy(
                        isCreatingUser = false,
                        users = state.users.map { if (it.uid == pendingUid) claimed else it }
                    )
                }
                autoSyncUserContactsSilently(listOf(claimed))
                val msg = "Claimed & activated ${claimed.effectiveName}"
                showToast(msg)
                onComplete?.invoke(true, msg)
            } catch (e: Exception) {
                _uiState.update { it.copy(isCreatingUser = false) }
                val msg = "Claim failed: ${e.message}"
                showToast(msg)
                onComplete?.invoke(false, msg)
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

    fun refreshAllUserReviews() {
        viewModelScope.launch {
            val refreshed = withContext(Dispatchers.IO) { repo.getAllCachedUserReviews() }
            _uiState.update { it.copy(allUserReviews = refreshed) }
        }
    }

    // ==================== RECEIVED EMAILS (RESEND API) ====================

    fun refreshReceivedEmails(silent: Boolean = false) {
        if (_uiState.value.isLoadingReceivedEmails) return
        viewModelScope.launch {
            val savedReadIds = withContext(Dispatchers.IO) { LocalAdminCache.loadReadEmailIds() }
            _uiState.update {
                it.copy(
                    isLoadingReceivedEmails = true,
                    receivedEmailsError = null,
                    receivedEmailsHint = null,
                    readEmailIds = if (it.readEmailIds.isEmpty()) savedReadIds else it.readEmailIds
                )
            }
            try {
                val idToken = getFirebaseIdToken(forceRefresh = false).ifBlank {
                    getFirebaseIdToken(forceRefresh = true)
                }
                if (idToken.isBlank()) {
                    throw Exception("Authentication required. Please sign in again.")
                }
                val (res, _) = executeWithTokenRefresh(idToken) { tok ->
                    ApiClient.fetchReceivedEmails(tok, limit = 50).getOrThrow()
                }
                if (!res.configured) {
                    _uiState.update {
                        it.copy(
                            isLoadingReceivedEmails = false,
                            receivedEmails = emptyList(),
                            receivedEmailsHasMore = false,
                            receivedEmailsLastId = null,
                            receivedEmailsError = res.error ?: "Resend API key is not configured.",
                            receivedEmailsHint = res.hint
                        )
                    }
                    return@launch
                }
                _uiState.update {
                    it.copy(
                        isLoadingReceivedEmails = false,
                        receivedEmails = res.emails,
                        receivedEmailsHasMore = res.hasMore,
                        receivedEmailsLastId = res.lastId,
                        receivedEmailsDomain = res.senderDomain,
                        receivedEmailsError = null,
                        receivedEmailsHint = null
                    )
                }
                if (!silent) {
                    showToast("Loaded ${res.emails.size} received email(s)")
                }
            } catch (err: Exception) {
                val raw = err.message ?: "Failed to load received emails."
                val lines = raw.split("\n", limit = 2)
                _uiState.update {
                    it.copy(
                        isLoadingReceivedEmails = false,
                        receivedEmailsError = lines.firstOrNull().orEmpty(),
                        receivedEmailsHint = lines.getOrNull(1)
                    )
                }
                if (!silent) showToast("Emails load failed: ${lines.firstOrNull().orEmpty()}")
            }
        }
    }

    fun loadMoreReceivedEmails() {
        val st = _uiState.value
        val cursor = st.receivedEmailsLastId
        if (!st.receivedEmailsHasMore || cursor.isNullOrBlank() || st.isLoadingMoreReceivedEmails) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMoreReceivedEmails = true) }
            try {
                val idToken = getFirebaseIdToken(forceRefresh = false).ifBlank {
                    getFirebaseIdToken(forceRefresh = true)
                }
                val (res, _) = executeWithTokenRefresh(idToken) { tok ->
                    ApiClient.fetchReceivedEmails(tok, limit = 50, after = cursor).getOrThrow()
                }
                _uiState.update { cur ->
                    val seen = cur.receivedEmails.map { it.id }.toHashSet()
                    val merged = cur.receivedEmails + res.emails.filterNot { seen.contains(it.id) }
                    cur.copy(
                        isLoadingMoreReceivedEmails = false,
                        receivedEmails = merged,
                        receivedEmailsHasMore = res.hasMore,
                        receivedEmailsLastId = res.lastId ?: cursor
                    )
                }
            } catch (err: Exception) {
                _uiState.update { it.copy(isLoadingMoreReceivedEmails = false) }
                showToast("Failed to load more emails: ${err.message}")
            }
        }
    }

    fun toggleReceivedEmailRead(emailId: String, isRead: Boolean) {
        val next = _uiState.value.readEmailIds.toMutableSet()
        if (isRead) next.add(emailId) else next.remove(emailId)
        _uiState.update { it.copy(readEmailIds = next) }
        viewModelScope.launch(Dispatchers.IO) {
            LocalAdminCache.saveReadEmailIds(next)
        }
    }

    fun openReceivedEmail(summary: ReceivedEmailSummary) {
        toggleReceivedEmailRead(summary.id, true)
        _uiState.update {
            it.copy(
                selectedReceivedEmail = ReceivedEmailDetail(
                    id = summary.id,
                    from = summary.from,
                    fromName = summary.fromName,
                    fromEmail = summary.fromEmail,
                    suggestedReplyTo = summary.replyTo.firstOrNull().orEmpty().ifBlank { summary.fromEmail },
                    to = summary.to,
                    cc = summary.cc,
                    replyTo = summary.replyTo,
                    subject = summary.subject,
                    createdAt = summary.createdAt,
                    messageId = summary.messageId,
                    attachments = summary.attachments
                ),
                isLoadingEmailDetail = true
            )
        }
        viewModelScope.launch {
            try {
                val idToken = getFirebaseIdToken(forceRefresh = false).ifBlank {
                    getFirebaseIdToken(forceRefresh = true)
                }
                val (detail, _) = executeWithTokenRefresh(idToken) { tok ->
                    ApiClient.fetchReceivedEmailDetail(summary.id, tok).getOrThrow()
                }
                _uiState.update {
                    if (it.selectedReceivedEmail?.id == summary.id) {
                        it.copy(selectedReceivedEmail = detail, isLoadingEmailDetail = false)
                    } else it.copy(isLoadingEmailDetail = false)
                }
            } catch (err: Exception) {
                _uiState.update { it.copy(isLoadingEmailDetail = false) }
                showToast("Failed to load email body: ${err.message}")
            }
        }
    }

    fun closeReceivedEmail() {
        _uiState.update { it.copy(selectedReceivedEmail = null, isLoadingEmailDetail = false) }
    }

    fun openReceivedEmailAttachment(
        emailId: String,
        attachmentId: String,
        onUrlReady: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val idToken = getFirebaseIdToken(forceRefresh = false).ifBlank {
                    getFirebaseIdToken(forceRefresh = true)
                }
                val (url, _) = executeWithTokenRefresh(idToken) { tok ->
                    ApiClient.fetchReceivedEmailAttachmentUrl(emailId, attachmentId, tok).getOrThrow()
                }
                onUrlReady(url)
            } catch (err: Exception) {
                showToast("Could not open attachment: ${err.message}")
            }
        }
    }

    fun replyToReceivedEmail(
        emailId: String,
        to: String,
        subject: String,
        body: String,
        cc: String = "",
        onDone: (Boolean) -> Unit
    ) {
        if (_uiState.value.isSendingEmailReply) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingEmailReply = true) }
            try {
                val idToken = getFirebaseIdToken(forceRefresh = false).ifBlank {
                    getFirebaseIdToken(forceRefresh = true)
                }
                executeWithTokenRefresh(idToken) { tok ->
                    ApiClient.replyToReceivedEmail(emailId, to, subject, body, tok, cc).getOrThrow()
                }
                _uiState.update { it.copy(isSendingEmailReply = false) }
                showToast("Reply sent to $to")
                onDone(true)
                refreshSentEmails(silent = true)
            } catch (err: Exception) {
                _uiState.update { it.copy(isSendingEmailReply = false) }
                showToast("Reply failed: ${err.message}")
                onDone(false)
            }
        }
    }

    // ==================== SENT EMAILS & COMPOSE (RESEND API) ====================

    fun refreshSentEmails(silent: Boolean = false) {
        if (_uiState.value.isLoadingSentEmails) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingSentEmails = true,
                    sentEmailsError = null,
                    sentEmailsHint = null
                )
            }
            try {
                val idToken = getFirebaseIdToken(forceRefresh = false).ifBlank {
                    getFirebaseIdToken(forceRefresh = true)
                }
                if (idToken.isBlank()) {
                    throw Exception("Authentication required. Please sign in again.")
                }
                val (res, _) = executeWithTokenRefresh(idToken) { tok ->
                    ApiClient.fetchSentEmails(tok, limit = 50).getOrThrow()
                }
                if (!res.configured) {
                    _uiState.update {
                        it.copy(
                            isLoadingSentEmails = false,
                            sentEmails = emptyList(),
                            sentEmailEventCounts = emptyMap(),
                            sentEmailsHasMore = false,
                            sentEmailsLastId = null,
                            sentEmailsError = res.error ?: "Resend API key is not configured.",
                            sentEmailsHint = res.hint
                        )
                    }
                    return@launch
                }
                _uiState.update {
                    it.copy(
                        isLoadingSentEmails = false,
                        sentEmails = res.emails,
                        sentEmailEventCounts = res.eventCounts,
                        sentEmailsHasMore = res.hasMore,
                        sentEmailsLastId = res.lastId,
                        sentEmailsSenderEmail = res.senderEmail,
                        sentEmailsDomain = res.senderDomain,
                        sentEmailsError = null,
                        sentEmailsHint = null
                    )
                }
                if (!silent) {
                    showToast("Loaded ${res.emails.size} sent email(s)")
                }
            } catch (err: Exception) {
                val raw = err.message ?: "Failed to load sent emails."
                val lines = raw.split("\n", limit = 2)
                _uiState.update {
                    it.copy(
                        isLoadingSentEmails = false,
                        sentEmailsError = lines.firstOrNull().orEmpty(),
                        sentEmailsHint = lines.getOrNull(1)
                    )
                }
                if (!silent) showToast("Sent emails load failed: ${lines.firstOrNull().orEmpty()}")
            }
        }
    }

    fun loadMoreSentEmails() {
        val st = _uiState.value
        val cursor = st.sentEmailsLastId
        if (!st.sentEmailsHasMore || cursor.isNullOrBlank() || st.isLoadingMoreSentEmails) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMoreSentEmails = true) }
            try {
                val idToken = getFirebaseIdToken(forceRefresh = false).ifBlank {
                    getFirebaseIdToken(forceRefresh = true)
                }
                val (res, _) = executeWithTokenRefresh(idToken) { tok ->
                    ApiClient.fetchSentEmails(tok, limit = 50, after = cursor).getOrThrow()
                }
                _uiState.update { cur ->
                    val seen = cur.sentEmails.map { it.id }.toHashSet()
                    val merged = cur.sentEmails + res.emails.filterNot { seen.contains(it.id) }
                    val counts = merged.groupingBy { it.lastEvent.lowercase() }.eachCount()
                    cur.copy(
                        isLoadingMoreSentEmails = false,
                        sentEmails = merged,
                        sentEmailEventCounts = counts,
                        sentEmailsHasMore = res.hasMore,
                        sentEmailsLastId = res.lastId ?: cursor
                    )
                }
            } catch (err: Exception) {
                _uiState.update { it.copy(isLoadingMoreSentEmails = false) }
                showToast("Failed to load more sent emails: ${err.message}")
            }
        }
    }

    fun openSentEmail(summary: SentEmailSummary) {
        _uiState.update {
            it.copy(
                selectedSentEmail = SentEmailDetail(
                    id = summary.id,
                    from = summary.from,
                    fromName = summary.fromName,
                    fromEmail = summary.fromEmail,
                    to = summary.to,
                    cc = summary.cc,
                    bcc = summary.bcc,
                    replyTo = summary.replyTo,
                    subject = summary.subject,
                    createdAt = summary.createdAt,
                    scheduledAt = summary.scheduledAt,
                    messageId = summary.messageId,
                    lastEvent = summary.lastEvent
                ),
                isLoadingSentEmailDetail = true
            )
        }
        viewModelScope.launch {
            try {
                val idToken = getFirebaseIdToken(forceRefresh = false).ifBlank {
                    getFirebaseIdToken(forceRefresh = true)
                }
                val (detail, _) = executeWithTokenRefresh(idToken) { tok ->
                    ApiClient.fetchSentEmailDetail(summary.id, tok).getOrThrow()
                }
                _uiState.update {
                    if (it.selectedSentEmail?.id == summary.id) {
                        it.copy(selectedSentEmail = detail, isLoadingSentEmailDetail = false)
                    } else it.copy(isLoadingSentEmailDetail = false)
                }
            } catch (err: Exception) {
                _uiState.update { it.copy(isLoadingSentEmailDetail = false) }
                showToast("Failed to load sent email body: ${err.message}")
            }
        }
    }

    fun closeSentEmail() {
        _uiState.update { it.copy(selectedSentEmail = null, isLoadingSentEmailDetail = false) }
    }

    fun sendNewEmail(
        to: String,
        cc: String,
        bcc: String,
        replyTo: String,
        fromEmail: String,
        senderName: String,
        subject: String,
        body: String,
        mode: String,
        inReplyTo: String = "",
        onDone: (Boolean) -> Unit
    ) {
        if (_uiState.value.isSendingNewEmail) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingNewEmail = true) }
            try {
                val idToken = getFirebaseIdToken(forceRefresh = false).ifBlank {
                    getFirebaseIdToken(forceRefresh = true)
                }
                executeWithTokenRefresh(idToken) { tok ->
                    ApiClient.sendAdminEmail(
                        to = to,
                        cc = cc,
                        bcc = bcc,
                        replyTo = replyTo,
                        fromEmail = fromEmail,
                        senderName = senderName,
                        subject = subject,
                        bodyText = body,
                        mode = mode,
                        inReplyTo = inReplyTo,
                        idToken = tok
                    ).getOrThrow()
                }
                _uiState.update { it.copy(isSendingNewEmail = false) }
                showToast("Email sent successfully")
                onDone(true)
                refreshSentEmails(silent = true)
            } catch (err: Exception) {
                _uiState.update { it.copy(isSendingNewEmail = false) }
                showToast("Send failed: ${err.message}")
                onDone(false)
            }
        }
    }

    fun saveUserReview(
        uid: String,
        text: String,
        rating: Int = 5,
        reviewId: String? = null,
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching { repo.saveUserReview(uid = uid, text = text, rating = rating, reviewId = reviewId) }
                .onSuccess { (savedId, _) ->
                    val nextReviews = withContext(Dispatchers.IO) { repo.getAllCachedUserReviews() }
                    val updatedSelected = if (_uiState.value.selectedUserReviews.any { it.userId == uid }) {
                        repo.fetchUserReviews(uid)
                    } else {
                        _uiState.value.selectedUserReviews
                    }
                    _uiState.update {
                        it.copy(
                            allUserReviews = nextReviews,
                            selectedUserReviews = updatedSelected
                        )
                    }
                    showToast("Review #$savedId saved to users/$uid")
                    onDone(true)
                }
                .onFailure { err ->
                    showToast("Failed to save review: ${err.message}")
                    onDone(false)
                }
        }
    }

    fun deleteUserReview(uid: String, reviewId: String) {
        viewModelScope.launch {
            runCatching { repo.deleteUserReview(uid = uid, reviewId = reviewId) }
                .onSuccess {
                    val nextReviews = withContext(Dispatchers.IO) { repo.getAllCachedUserReviews() }
                    _uiState.update { st ->
                        st.copy(
                            allUserReviews = nextReviews,
                            selectedUserReviews = st.selectedUserReviews.filterNot { it.id == reviewId }
                        )
                    }
                    showToast("Deleted review #$reviewId")
                }
                .onFailure { err ->
                    showToast("Failed to delete review: ${err.message}")
                }
        }
    }

    fun saveUserNotificationPreferences(uid: String, nextPrefs: NotificationPreferences, onDone: () -> Unit = {}) {
        if (_uiState.value.isSavingNotifPrefs) return
        val normalizedPrefs = nextPrefs.copy(androidChannels = nextPrefs.androidFcm.toCompactMap())
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingNotifPrefs = true) }
            runCatching { repo.updateUserNotificationPreferences(uid, normalizedPrefs) }
                .onSuccess {
                    _uiState.update { st ->
                        st.copy(
                            isSavingNotifPrefs = false,
                            users = st.users.map {
                                if (it.uid == uid) {
                                    it.copy(
                                        notificationPreferences = normalizedPrefs,
                                        notification = if (normalizedPrefs.fcm.enabled) "yes" else "no",
                                        isFcmDisabled = !normalizedPrefs.fcm.enabled,
                                        emailNotificationsEnabled = normalizedPrefs.email.enabled,
                                        emailNotificationsDisabled = !normalizedPrefs.email.enabled,
                                        isEmailUnsubscribed = !normalizedPrefs.email.enabled
                                    )
                                } else it
                            }
                        )
                    }
                    showToast("Notification preferences saved")
                    onDone()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isSavingNotifPrefs = false) }
                    showToast("Pref save failed: ${err.message}")
                }
        }
    }

    fun updateUserNotificationPreference(uid: String, isFcm: Boolean, channel: String, enabled: Boolean) {
        val user = _uiState.value.users.find { it.uid == uid } ?: return
        val cur = user.notificationPreferences
        val nextPrefs = if (isFcm && channel.startsWith("android:")) {
            val subKey = channel.removePrefix("android:")
            val a = when (subKey) {
                "enabled", "all" -> cur.androidFcm.copy(all = enabled)
                "content", "newContent" -> cur.androidFcm.copy(content = enabled)
                "membership" -> cur.androidFcm.copy(membership = enabled)
                "orders" -> cur.androidFcm.copy(orders = enabled)
                "general" -> cur.androidFcm.copy(general = enabled)
                else -> cur.androidFcm
            }
            cur.copy(androidFcm = a, androidChannels = a.toCompactMap())
        } else if (isFcm) {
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
        saveUserNotificationPreferences(uid, nextPrefs)
    }

    fun saveUserRawField(uid: String, key: String, value: Any?) {
        viewModelScope.launch {
            try {
                val normalizedVal = if (key == "phone" && value != null && value != "__DELETE_FIELD__") {
                    val trimmed = value.toString().trim()
                    if (trimmed.isBlank()) "__DELETE_FIELD__" else ChunkCodec.standardizePhone(trimmed).ifBlank { trimmed }
                } else value
                val deletions = if (normalizedVal == "__DELETE_FIELD__") setOf(key) else emptySet()
                val updates = if (normalizedVal == "__DELETE_FIELD__") emptyMap() else mapOf(key to normalizedVal)
                repo.saveUserRawFields(uid, updates, deletions)
                var updatedUser: UserProfile? = null
                _uiState.update { state ->
                    val nextUsers = state.users.map { u ->
                        if (u.uid != uid) u
                        else applyLocalFields(u, mapOf(key to normalizedVal)).also { updatedUser = it }
                    }
                    state.copy(users = nextUsers)
                }
                updatedUser?.let { autoSyncUserContactsSilently(listOf(it)) }
                showToast("Updated field '$key'")
            } catch (e: Exception) {
                showToast("Field update failed: ${e.message}")
            }
        }
    }

    fun saveUserRawBatch(uid: String, updates: Map<String, Any?>, deletions: Set<String> = emptySet()) {
        viewModelScope.launch {
            try {
                val normUpdates = normalizeQueuedFields(updates).toMutableMap()
                val allDeletions = deletions.toMutableSet()
                if (normUpdates["phone"] == "__DELETE_FIELD__") {
                    normUpdates.remove("phone")
                    allDeletions.add("phone")
                }
                repo.saveUserRawFields(uid, normUpdates, allDeletions)
                val mergedFields = normUpdates.toMutableMap().apply {
                    allDeletions.forEach { put(it, "__DELETE_FIELD__") }
                }
                var updatedUser: UserProfile? = null
                _uiState.update { state ->
                    val nextUsers = state.users.map { u ->
                        if (u.uid != uid) u
                        else applyLocalFields(u, mergedFields).also { updatedUser = it }
                    }
                    state.copy(users = nextUsers)
                }
                updatedUser?.let { autoSyncUserContactsSilently(listOf(it)) }
                showToast("Saved ${normUpdates.size + allDeletions.size} field change(s)")
            } catch (e: Exception) {
                showToast("Batch field save failed: ${e.message}")
            }
        }
    }

    fun saveUserDataFieldsJson(uid: String, jsonText: String) {
        viewModelScope.launch {
            try {
                val obj = JSONObject(jsonText)
                val parsed = normalizeQueuedFields(jsonObjectToKotlinMap(obj)).toMutableMap()
                val existingKeys = _uiState.value.users.find { it.uid == uid }?.rawFields?.keys ?: emptySet()
                val deletions = (existingKeys - parsed.keys).toMutableSet()
                if (parsed["phone"] == "__DELETE_FIELD__") {
                    parsed.remove("phone")
                    deletions.add("phone")
                }
                repo.saveUserRawFields(uid, parsed, deletions)
                val mergedFields = parsed.toMutableMap().apply {
                    deletions.forEach { put(it, "__DELETE_FIELD__") }
                }
                var updatedUser: UserProfile? = null
                _uiState.update { state ->
                    val nextUsers = state.users.map { u ->
                        if (u.uid != uid) u
                        else applyLocalFields(u, mergedFields).also { updatedUser = it }
                    }
                    state.copy(users = nextUsers)
                }
                updatedUser?.let { autoSyncUserContactsSilently(listOf(it)) }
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
                var updatedUser: UserProfile? = null
                _uiState.update { state ->
                    val nextUsers = state.users.map { u ->
                        if (u.uid != uid) u
                        else applyLocalFields(u, mapOf(key to "__DELETE_FIELD__")).also { updatedUser = it }
                    }
                    state.copy(users = nextUsers)
                }
                updatedUser?.let { autoSyncUserContactsSilently(listOf(it)) }
                showToast("Removed field '$key'")
            } catch (e: Exception) {
                showToast("Remove failed: ${e.message}")
            }
        }
    }

    fun checkFcmRegistryForUser(uid: String) {
        if (_uiState.value.isCheckingFcm) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingFcm = true, fcmRegistryInfo = null) }
            runCatching { repo.checkFcmRegistryToken(uid) }
                .onSuccess { info ->
                    val webSet = LocalAdminCache.loadFcmWebRegisteredUids().toMutableSet()
                    val androidSet = LocalAdminCache.loadFcmAndroidRegisteredUids().toMutableSet()
                    if (info.webRegistered) webSet.add(uid) else webSet.remove(uid)
                    if (info.androidRegistered) androidSet.add(uid) else androidSet.remove(uid)
                    val combinedSet = (webSet + androidSet).toSet()
                    LocalAdminCache.saveFcmWebRegisteredUids(webSet)
                    LocalAdminCache.saveFcmAndroidRegisteredUids(androidSet)
                    LocalAdminCache.saveFcmRegisteredUids(combinedSet)

                    _uiState.update { st ->
                        st.copy(
                            isCheckingFcm = false,
                            fcmRegistryInfo = info,
                            users = st.users.map { u ->
                                if (u.uid == uid) {
                                    u.copy(
                                        hasRegistryFcm = info.webRegistered || info.androidRegistered,
                                        hasWebRegistryFcm = info.webRegistered,
                                        hasAndroidRegistryFcm = info.androidRegistered
                                    )
                                } else u
                            }
                        )
                    }
                }
                .onFailure {
                    _uiState.update { it.copy(isCheckingFcm = false) }
                    showToast("FCM check failed: ${it.message}")
                }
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
                        put("st", o.status)
                        put("cr", o.createdAt.ifBlank { ChunkCodec.getNowUtcIso() })
                        val odVal: Any = if (o.type == "content") {
                            o.items.mapNotNull { itm ->
                                val cid = itm.contentId.trim()
                                if (cid.isBlank()) null else if (!itm.seasonId.isNullOrBlank()) "$cid:${itm.seasonId}" else cid
                            }
                        } else {
                            val rp = if (o.planRole.equals("basic", ignoreCase = true)) "basic" else "vip"
                            if (o.months >= 120) "${rp}L" else "$rp${o.months}"
                        }
                        put("od", odVal)
                        put("amnt", o.amount)
                        val b = o.senderBank?.trim().orEmpty()
                        val t = o.trxId?.trim().orEmpty()
                        val bnkid = when {
                            b.isNotBlank() && t.isNotBlank() -> "$b: $t"
                            b.isNotBlank() -> b
                            t.isNotBlank() -> ": $t"
                            else -> ""
                        }
                        if (bnkid.isNotBlank()) put("bnkid", bnkid)
                        put("scrnsht", if (o.status == "pending" && o.scrnsht == "yes") "yes" else "no")
                    }
                }
                val mergedWebTime = u1.timeSpent + u2.timeSpent
                val mergedAndroidTime = u1.androidTimeSpent + u2.androidTimeSpent
                val mergedSessions = u1.sessionsCount + u2.sessionsCount
                val updates = mutableMapOf<String, Any?>(
                    "assignedContent" to mergedAssigned,
                    "favorites" to mergedFavs,
                    "watchLater" to mergedWatchLater,
                    "timeSpent" to mergedWebTime,
                    "sessionsCount" to mergedSessions
                )
                if (mergedAndroidTime > 0L || u1.rawFields.containsKey("android_timeSpent") || u2.rawFields.containsKey("android_timeSpent")) {
                    updates["android_timeSpent"] = mergedAndroidTime
                }
                if (u1.phone.isNullOrBlank() && !u2.phone.isNullOrBlank()) {
                    updates["phone"] = ChunkCodec.standardizePhone(u2.phone).ifBlank { u2.phone }
                }
                if (u1.city.isNullOrBlank() && !u2.city.isNullOrBlank()) updates["city"] = u2.city
                if (u1.playSub == null && u2.playSub != null) updates["playSub"] = u2.playSub
                if (mergedOrders.isNotEmpty()) updates["orders"] = mergedOrders

                repo.saveUserRawFields(u1.uid, updates, ignoreConflictUids = setOf(u2.uid))
                repo.deleteUsersImmediate(listOf(u2.uid), adminUid)
                val updatedPrimary = applyLocalFields(u1, updates)
                _uiState.update { state ->
                    val nextUsers = state.users
                        .filterNot { it.uid == u2.uid }
                        .map { if (it.uid == u1.uid) updatedPrimary else it }
                    state.copy(
                        users = nextUsers,
                        orders = ChunkCodec.deriveOrdersFromUsers(nextUsers),
                        movieRequests = aggregateMovieRequests(nextUsers)
                    )
                }
                autoSyncUserContactsSilently(listOf(updatedPrimary))
                showToast("Merged ${u2.effectiveName} into ${u1.effectiveName}")
            } catch (e: Exception) {
                showToast("Merge users failed: ${e.message}")
            }
        }
    }

    fun loadWhitelistedPhones(forceNetwork: Boolean = false) {
        viewModelScope.launch {
            runCatching { repo.fetchWhitelistedPhoneEntries(forceNetwork = forceNetwork) }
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
        val targetKey = ChunkCodec.phoneMatchKey(std)
        viewModelScope.launch {
            try {
                val activeUsers = _uiState.value.users
                val inMemoryMatch = activeUsers.firstOrNull { u ->
                    u.uid.isNotBlank() &&
                        !u.uid.startsWith("pending_") &&
                        !u.status.equals("deleted", ignoreCase = true) &&
                        ChunkCodec.standardizePhone(u.phone) == std
                } ?: if (targetKey.length >= 10) {
                    activeUsers.firstOrNull { u ->
                        u.uid.isNotBlank() &&
                            !u.uid.startsWith("pending_") &&
                            !u.status.equals("deleted", ignoreCase = true) &&
                            ChunkCodec.phoneMatchKey(u.phone) == targetKey
                    }
                } else null

                val resolvedUid = uid?.trim()?.takeIf { it.isNotBlank() && !it.startsWith("pending_") }
                    ?: inMemoryMatch?.uid
                    ?: withContext(Dispatchers.IO) { repo.findLocalUserUidByPhone(std) }

                repo.toggleWhitelistPhone(std, resolvedUid, true)
                val updated = repo.fetchWhitelistedPhoneEntries(forceNetwork = false)
                val updatedKeys = updated.mapNotNull { entry ->
                    ChunkCodec.phoneMatchKey(entry).takeIf { it.isNotBlank() }
                }.toSet()
                _uiState.update { state ->
                    state.copy(
                        whitelistEntries = updated,
                        users = state.users.map { u ->
                            val uKey = ChunkCodec.phoneMatchKey(u.phone)
                            val shouldBeWl = (resolvedUid != null && u.uid == resolvedUid) ||
                                (uKey.isNotBlank() && uKey in updatedKeys)
                            if (u.isWhitelisted != shouldBeWl) u.copy(isWhitelisted = shouldBeWl) else u
                        }
                    )
                }
                val savedEntryUid = updated.firstOrNull { entry ->
                    val entryPhone = ChunkCodec.standardizePhone(entry)
                    val entryKey = ChunkCodec.phoneMatchKey(entryPhone)
                    entryPhone == std || (targetKey.length >= 10 && entryKey.length >= 10 && entryKey == targetKey)
                }?.let { entry ->
                    val sepIdx = entry.indexOfFirst { it == ':' || it == '|' }
                    if (sepIdx >= 0) entry.substring(sepIdx + 1).trim().takeIf { it.isNotBlank() && !it.startsWith("pending_") } else null
                } ?: resolvedUid

                if (!savedEntryUid.isNullOrBlank()) {
                    val matchedUser = _uiState.value.users.firstOrNull { it.uid == savedEntryUid }
                    val label = matchedUser?.effectiveName?.takeIf { it.isNotBlank() }
                        ?: matchedUser?.email?.takeIf { it.isNotBlank() }
                        ?: "UID ${savedEntryUid.take(12)}"
                    showToast("Added $std & connected to $label")
                } else {
                    showToast("Added $std to whitelist (pending login)")
                }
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
                val updatedKeys = updated.mapNotNull { e ->
                    ChunkCodec.phoneMatchKey(e).takeIf { it.isNotBlank() }
                }.toSet()
                _uiState.update { state ->
                    state.copy(
                        whitelistEntries = updated,
                        users = state.users.map { u ->
                            val uKey = ChunkCodec.phoneMatchKey(u.phone)
                            val shouldBeWl = uKey.isNotBlank() && uKey in updatedKeys
                            if (u.isWhitelisted != shouldBeWl) u.copy(isWhitelisted = shouldBeWl) else u
                        }
                    )
                }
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

    // ==================== LOCAL DEVICE GOOGLE CONTACTS COMPARE & SYNC ====================

    private fun applyContactsVersionStateToUi(vState: LocalAdminCache.ContactsVersionState) {
        _uiState.update {
            it.copy(
                contactsJsonVersionHash = vState.versionHash,
                contactsJsonCount = vState.count,
                contactsJsonBytes = vState.bytes,
                contactsJsonUpdatedAt = vState.generatedAt,
                contactsR2VersionHash = vState.r2VersionHash,
                contactsR2FileKey = vState.r2FileKey,
                contactsR2UpdatedAt = vState.r2UpdatedAt,
                contactsSavedAccountVersions = vState.savedAccountVersions
            )
        }
    }

    fun onAppForegrounded(force: Boolean = false) {
        if (_uiState.value.currentAdmin == null) return
        val ctx = LocalAdminCache.appContextOrNull() ?: return
        val now = System.currentTimeMillis()
        if (!force && now - lastForegroundContactsSyncMs < 20_000L) return
        lastForegroundContactsSyncMs = now

        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val hasPerm = LocalContactsManager.hasContactsPermission(ctx)
                val savedAcc = LocalAdminCache.loadSelectedContactsAccount()
                val discovered = LocalContactsManager.discoverGoogleAccounts(ctx, savedAcc)
                val effectiveAcc = LocalContactsManager.resolveEffectiveGoogleAccount(ctx, savedAcc)
                if (effectiveAcc != savedAcc) {
                    LocalAdminCache.saveSelectedContactsAccount(effectiveAcc)
                }
                _uiState.update {
                    it.copy(
                        selectedContactsAccount = effectiveAcc,
                        availableContactsAccounts = discovered,
                        hasContactsPermission = hasPerm,
                        isContactsBridgeEnabled = LocalAdminCache.isContactsBridgeEnabled(),
                        lastContactsBridgeSyncAt = LocalAdminCache.loadLastContactsBridgeDeltaAt()
                    )
                }
                if (LocalAdminCache.isContactsBridgeEnabled() && hasPerm) {
                    ContactsSyncWorker.syncPeriodicSchedule(ctx, true)
                    syncBridgeRegistrationSilently(effectiveAcc)
                    catchUpContactsBridgeDeltasInternal(manual = false)
                    val currUsers = _uiState.value.users
                    if (currUsers.isNotEmpty() || !LocalAdminCache.loadContactsSnapshotJson().isNullOrBlank()) {
                        rebuildContactsJsonFromUsersInternal(currUsers, autoPushR2 = true)
                    }
                }
            }
        }
    }

    private fun rebuildContactsJsonFromUsers(
        targetUsers: List<UserProfile> = _uiState.value.users,
        autoPushR2: Boolean = false
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            rebuildContactsJsonFromUsersInternal(targetUsers = targetUsers, autoPushR2 = autoPushR2)
        }
    }

    private suspend fun rebuildContactsJsonFromUsersInternal(
        targetUsers: List<UserProfile> = _uiState.value.users,
        autoPushR2: Boolean = false
    ) {
        runCatching {
            val ctx = LocalAdminCache.appContextOrNull()
            val hasPerm = ctx != null && LocalContactsManager.hasContactsPermission(ctx)
            val accountEmail = if (ctx != null) {
                LocalContactsManager.resolveEffectiveGoogleAccount(ctx, _uiState.value.selectedContactsAccount)
            } else {
                _uiState.value.selectedContactsAccount
            }
            val deviceContacts = if (hasPerm && ctx != null) {
                LocalContactsManager.fetchLocalGoogleContacts(ctx, accountEmail).getOrNull()
            } else {
                null
            }

            var shouldPushR2 = false
            AdminFirebaseMessagingService.contactsSyncMutex.withLock {
                val prevState = LocalAdminCache.loadContactsVersionState()
                val existingSnapshot = LocalAdminCache.loadContactsSnapshotJson()?.let {
                    ContactsSnapshotManager.parseAnyContactsJson(it)
                }
                if (targetUsers.isEmpty() && existingSnapshot != null && deviceContacts.isNullOrEmpty()) {
                    applyContactsVersionStateToUi(prevState)
                    return@withLock
                }
                val savedUaMap = LocalAdminCache.loadContactsUpdatedAtMap(accountEmail)
                val built = ContactsSnapshotManager.buildMergedSnapshot(
                    users = targetUsers,
                    deviceContacts = deviceContacts,
                    existingSnapshot = existingSnapshot,
                    phoneAccountSavedUaMap = savedUaMap
                )
                val hashChanged = built.versionHash != prevState.versionHash
                if (hashChanged || existingSnapshot == null) {
                    LocalAdminCache.saveContactsSnapshotJson(built.compactJson)
                    val nextState = prevState.copy(
                        versionHash = built.versionHash,
                        count = built.records.size,
                        bytes = built.byteSize,
                        generatedAt = built.generatedAt
                    )
                    LocalAdminCache.saveContactsVersionState(nextState)
                    applyContactsVersionStateToUi(nextState)
                } else {
                    applyContactsVersionStateToUi(prevState)
                }
                shouldPushR2 = autoPushR2 && built.records.isNotEmpty() && built.versionHash != prevState.r2VersionHash
            }
            if (shouldPushR2) {
                pushContactsJsonInternal(force = false, silent = true)
            }
        }
    }

    private suspend fun pushContactsJsonInternal(force: Boolean, silent: Boolean) {
        if (!silent) {
            _uiState.update { it.copy(isPushingContactsJson = true) }
        }
        try {
            val usersSnapshot = _uiState.value.users
            var rawJson = LocalAdminCache.loadContactsSnapshotJson()
            var built = rawJson?.let { ContactsSnapshotManager.parseAnyContactsJson(it) }
            val ctx = LocalAdminCache.appContextOrNull()
            val accountEmail = if (ctx != null) {
                LocalContactsManager.resolveEffectiveGoogleAccount(ctx, _uiState.value.selectedContactsAccount)
            } else {
                _uiState.value.selectedContactsAccount
            }
            val deviceContacts = if (ctx != null && LocalContactsManager.hasContactsPermission(ctx)) {
                LocalContactsManager.fetchLocalGoogleContacts(ctx, accountEmail).getOrNull()
            } else {
                null
            }
            if (usersSnapshot.isNotEmpty() || !deviceContacts.isNullOrEmpty()) {
                val merged = ContactsSnapshotManager.buildMergedSnapshot(
                    users = usersSnapshot,
                    deviceContacts = deviceContacts,
                    existingSnapshot = built,
                    phoneAccountSavedUaMap = LocalAdminCache.loadContactsUpdatedAtMap(accountEmail)
                )
                if (built == null || merged.versionHash != built.versionHash) {
                    built = merged
                    LocalAdminCache.saveContactsSnapshotJson(merged.compactJson)
                    val prev = LocalAdminCache.loadContactsVersionState()
                    val updated = prev.copy(
                        versionHash = merged.versionHash,
                        count = merged.records.size,
                        bytes = merged.byteSize,
                        generatedAt = merged.generatedAt
                    )
                    LocalAdminCache.saveContactsVersionState(updated)
                    applyContactsVersionStateToUi(updated)
                    rawJson = merged.compactJson
                }
            }
            if (rawJson.isNullOrBlank() || built == null) {
                if (!silent) showToast("No contacts snapshot ready to push")
                return
            }

            val idToken = getFirebaseIdToken(forceRefresh = false).ifBlank { getFirebaseIdToken(forceRefresh = true) }
            if (idToken.isBlank()) {
                if (!silent) showToast("Sign in as admin to push contacts JSON to R2")
                return
            }

            val (pushJson, _) = executeWithTokenRefresh(idToken) { tok ->
                ApiClient.pushContactsSnapshot(tok, rawJson, force).getOrThrow()
            }
            val fileKey = pushJson.optString("fileKey").trim()
            val versionHash = pushJson.optString("versionHash").trim().ifBlank { built.versionHash }
            val generatedAt = pushJson.optString("generatedAt").trim().ifBlank { built.generatedAt }
            val serverMergedCompact = pushJson.optJSONObject("compact")
                ?.let { ContactsSnapshotManager.parseAnyContactsJson(it.toString()) }
            val serverMergedNewer = serverMergedCompact != null && versionHash != built.versionHash
            val effectiveLocal = if (serverMergedNewer) (serverMergedCompact ?: built) else built
            if (serverMergedNewer) {
                LocalAdminCache.saveContactsSnapshotJson(effectiveLocal.compactJson)
            }
            val prev = LocalAdminCache.loadContactsVersionState()
            val nextState = prev.copy(
                versionHash = effectiveLocal.versionHash,
                count = effectiveLocal.records.size,
                bytes = effectiveLocal.byteSize,
                generatedAt = effectiveLocal.generatedAt,
                r2FileKey = fileKey.ifBlank { prev.r2FileKey },
                r2VersionHash = versionHash,
                r2UpdatedAt = generatedAt
            )
            LocalAdminCache.saveContactsVersionState(nextState)
            applyContactsVersionStateToUi(nextState)
            if (serverMergedNewer && LocalAdminCache.isContactsBridgeEnabled()) {
                catchUpContactsBridgeDeltas(manual = false)
            }
            if (!silent) {
                val unchanged = pushJson.optBoolean("unchanged", false)
                showToast(
                    if (unchanged) "Contacts JSON already up to date in R2 ($versionHash)"
                    else if (serverMergedNewer) "Synced & merged ${effectiveLocal.records.size} contacts ($versionHash) with R2"
                    else "Pushed ${effectiveLocal.records.size} contacts ($versionHash) to R2"
                )
            }
        } catch (e: Exception) {
            if (!silent) showToast("R2 Contacts push failed: ${e.message}")
        } finally {
            if (!silent) {
                _uiState.update { it.copy(isPushingContactsJson = false) }
            }
        }
    }

    fun pushContactsJsonToR2(force: Boolean = false) {
        if (_uiState.value.isPushingContactsJson) return
        viewModelScope.launch(Dispatchers.IO) {
            pushContactsJsonInternal(force = force, silent = false)
        }
    }

    fun pullContactsJsonFromR2() {
        if (_uiState.value.isPullingContactsJson) return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isPullingContactsJson = true) }
            try {
                val idToken = getFirebaseIdToken(forceRefresh = false).ifBlank { getFirebaseIdToken(forceRefresh = true) }
                if (idToken.isBlank()) {
                    showToast("Sign in as admin to pull contacts JSON from R2")
                    return@launch
                }
                val (resJson, _) = executeWithTokenRefresh(idToken) { tok ->
                    ApiClient.fetchContactsSnapshot(tok, fresh = true).getOrThrow()
                }
                if (!resJson.optBoolean("exists", false)) {
                    showToast("No saved contacts JSON found in R2 yet")
                    return@launch
                }
                val compactObj = resJson.optJSONObject("compact")
                if (compactObj == null) {
                    showToast("R2 contacts payload was empty")
                    return@launch
                }
                val parsed = ContactsSnapshotManager.parseAnyContactsJson(compactObj.toString())
                if (parsed == null) {
                    showToast("Invalid contacts JSON received from R2")
                    return@launch
                }
                LocalAdminCache.saveContactsSnapshotJson(parsed.compactJson)
                val manifest = resJson.optJSONObject("manifest")
                val fileKey = resJson.optString("fileKey").ifBlank { manifest?.optString("f").orEmpty() }
                val r2Hash = manifest?.optString("h").orEmpty().ifBlank { parsed.versionHash }
                val r2Updated = manifest?.optString("t").orEmpty().ifBlank { parsed.generatedAt }
                val prev = LocalAdminCache.loadContactsVersionState()
                val nextState = prev.copy(
                    versionHash = parsed.versionHash,
                    count = parsed.records.size,
                    bytes = parsed.byteSize,
                    generatedAt = parsed.generatedAt,
                    r2FileKey = fileKey.ifBlank { prev.r2FileKey },
                    r2VersionHash = r2Hash,
                    r2UpdatedAt = r2Updated
                )
                LocalAdminCache.saveContactsVersionState(nextState)
                applyContactsVersionStateToUi(nextState)
                if (LocalAdminCache.isContactsBridgeEnabled()) {
                    catchUpContactsBridgeDeltas(manual = false)
                }
                showToast("Pulled ${parsed.records.size} contacts (${parsed.versionHash}) from R2")
            } catch (e: Exception) {
                showToast("Pull R2 contacts failed: ${e.message}")
            } finally {
                _uiState.update { it.copy(isPullingContactsJson = false) }
            }
        }
    }

    fun getOrBuildContactsJsonForExport(): Pair<String, String> {
        val existingRaw = LocalAdminCache.loadContactsSnapshotJson()
        val parsed = existingRaw?.let { ContactsSnapshotManager.parseAnyContactsJson(it) }
            ?: ContactsSnapshotManager.buildFromUsers(_uiState.value.users)
        if (existingRaw.isNullOrBlank()) {
            LocalAdminCache.saveContactsSnapshotJson(parsed.compactJson)
            val prev = LocalAdminCache.loadContactsVersionState()
            val next = prev.copy(
                versionHash = parsed.versionHash,
                count = parsed.records.size,
                bytes = parsed.byteSize,
                generatedAt = parsed.generatedAt
            )
            LocalAdminCache.saveContactsVersionState(next)
            applyContactsVersionStateToUi(next)
        }
        return parsed.suggestedFileName to parsed.compactJson
    }

    fun importContactsJsonAndSave(rawJson: String, saveToTarget: Boolean = true) {
        val parsed = ContactsSnapshotManager.parseAnyContactsJson(rawJson)
        if (parsed == null) {
            showToast("Invalid contacts JSON file")
            return
        }
        LocalAdminCache.saveContactsSnapshotJson(parsed.compactJson)
        val prev = LocalAdminCache.loadContactsVersionState()
        val next = prev.copy(
            versionHash = parsed.versionHash,
            count = parsed.records.size,
            bytes = parsed.byteSize,
            generatedAt = parsed.generatedAt
        )
        LocalAdminCache.saveContactsVersionState(next)
        applyContactsVersionStateToUi(next)
        if (saveToTarget) {
            saveAllContactsFromJsonToSelectedAccount(parsed)
        } else {
            showToast("Imported ${parsed.records.size} contacts (${parsed.versionHash})")
        }
    }

    fun saveAllContactsFromJsonToSelectedAccount(overrideSnapshot: ContactsSnapshotManager.BuiltContactsSnapshot? = null) {
        val ctx = LocalAdminCache.appContextOrNull()
        if (ctx == null || !LocalContactsManager.hasContactsPermission(ctx)) {
            _uiState.update { it.copy(hasContactsPermission = false) }
            showToast("Grant Contacts permission before saving all contacts")
            return
        }
        if (_uiState.value.isSavingAllContactsFromJson || _uiState.value.isSyncingContacts) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSavingAllContactsFromJson = true, isSyncingContacts = true) }
            try {
                val built = overrideSnapshot ?: withContext(Dispatchers.IO) {
                    val savedRaw = LocalAdminCache.loadContactsSnapshotJson()
                    val parsed = savedRaw?.let { ContactsSnapshotManager.parseAnyContactsJson(it) }
                    parsed ?: ContactsSnapshotManager.buildFromUsers(_uiState.value.users).also { fresh ->
                        LocalAdminCache.saveContactsSnapshotJson(fresh.compactJson)
                        val prev = LocalAdminCache.loadContactsVersionState()
                        val updated = prev.copy(
                            versionHash = fresh.versionHash,
                            count = fresh.records.size,
                            bytes = fresh.byteSize,
                            generatedAt = fresh.generatedAt
                        )
                        LocalAdminCache.saveContactsVersionState(updated)
                        applyContactsVersionStateToUi(updated)
                    }
                }

                val targetAccount = LocalContactsManager.resolveEffectiveGoogleAccount(
                    context = ctx,
                    preferredAccount = _uiState.value.selectedContactsAccount
                )
                val targetLabel = LocalContactsManager.formatTargetAccountLabel(targetAccount)
                val targetUsers = built.toUserProfiles()
                if (targetUsers.isEmpty()) {
                    showToast("No valid contacts with phone numbers found in JSON")
                    return@launch
                }

                val existingContacts = LocalContactsManager.fetchLocalGoogleContacts(ctx, targetAccount)
                    .getOrElse { emptyList() }
                val createdGroupId = LocalContactsManager.getOrCreateLocalContactGroup(
                    ctx,
                    LocalContactsManager.GROUP_CREATED_BY_MOVIZNOW,
                    targetAccount
                )
                val modifiedGroupId = LocalContactsManager.getOrCreateLocalContactGroup(
                    ctx,
                    LocalContactsManager.GROUP_MODIFIED_BY_MOVIZNOW,
                    targetAccount
                )

                var created = 0
                var updated = 0
                var alreadySynced = 0
                var failed = 0
                val total = targetUsers.size
                _uiState.update { it.copy(contactsSyncProgress = 0 to total) }

                withContext(Dispatchers.IO) {
                    targetUsers.forEachIndexed { idx, u ->
                        _uiState.update { it.copy(contactsSyncProgress = (idx + 1) to total) }
                        val stdPhone = ChunkCodec.standardizePhone(u.phone)
                        if (stdPhone.isBlank()) return@forEachIndexed
                        val matched = LocalContactsManager.pickBestMatchingContact(existingContacts, stdPhone)
                        val fields = buildUserContactFields(u, matched)
                        if (matched != null && computeContactDiffs(matched, fields).isEmpty()) {
                            alreadySynced++
                            return@forEachIndexed
                        }
                        val isManagedRecord = ContactsSnapshotManager.isMovizNowAppOrWaFlowRecord(
                            uid = u.uid,
                            role = u.role,
                            status = u.status,
                            expiryDate = u.expiryDate
                        ) || LocalContactsManager.isMovizNowManagedContact(matched)
                        val groupId = if (!isManagedRecord) {
                            null
                        } else if (matched == null) {
                            createdGroupId
                        } else {
                            modifiedGroupId
                        }
                        val res = LocalContactsManager.upsertLocalGoogleContact(
                            context = ctx,
                            accountEmail = targetAccount,
                            existing = matched,
                            formattedName = fields.name,
                            phone = stdPhone,
                            email = fields.email,
                            note = fields.note,
                            groupId = groupId,
                            city = fields.city,
                            roleTitle = fields.roleTitle,
                            companyStatus = fields.companyStatus,
                            expiryEventDate = fields.expiryEventDate
                        )
                        if (res.isSuccess) {
                            if (matched == null) created++ else updated++
                        } else {
                            failed++
                        }
                    }
                }

                if (failed == 0) {
                    val savedState = withContext(Dispatchers.IO) {
                        val updatedMap = LocalAdminCache.loadContactsUpdatedAtMap(targetAccount).toMutableMap()
                        built.records.forEach { rec ->
                            val ua = rec.updatedAt?.takeIf { it.isNotBlank() } ?: ContactsSnapshotManager.DEFAULT_UPDATED_AT
                            val incomingMs = ChunkCodec.parseIsoTimestampMillis(ua)
                            if (rec.uid.isNotBlank()) {
                                val prevMs = ChunkCodec.parseIsoTimestampMillis(updatedMap[rec.uid])
                                if (incomingMs >= prevMs) updatedMap[rec.uid] = ua
                            }
                            val digits = rec.phone.filter { it.isDigit() }
                            if (digits.length >= 7) {
                                val pKey = "p:$digits"
                                val prevMs = ChunkCodec.parseIsoTimestampMillis(updatedMap[pKey])
                                if (incomingMs >= prevMs) updatedMap[pKey] = ua
                            }
                        }
                        LocalAdminCache.saveContactsUpdatedAtMap(targetAccount, updatedMap)
                        LocalAdminCache.markContactsAccountSaved(targetAccount, built.versionHash)
                    }
                    applyContactsVersionStateToUi(savedState)
                }

                showToast(
                    "Saved to $targetLabel: $created new, $updated updated, $alreadySynced unchanged" +
                        (if (failed > 0) ", $failed failed" else "")
                )
                compareGoogleContacts()
            } catch (e: Exception) {
                showToast("Save all contacts failed: ${e.message}")
            } finally {
                _uiState.update {
                    it.copy(
                        isSavingAllContactsFromJson = false,
                        isSyncingContacts = false,
                        contactsSyncProgress = null
                    )
                }
            }
        }
    }

    private suspend fun syncBridgeRegistrationSilently(accountEmail: String) {
        if (!LocalAdminCache.isContactsBridgeEnabled()) return
        runCatching {
            val user = MovizNowFirebase.auth.currentUser ?: return@runCatching
            val idToken = runCatching { Tasks.await(user.getIdToken(false)).token }.getOrNull().orEmpty()
            val fcmToken = runCatching { Tasks.await(FirebaseMessaging.getInstance().token) }.getOrNull().orEmpty()
            if (idToken.isBlank() || fcmToken.isBlank()) return@runCatching
            ApiClient.registerContactsBridge(
                idToken = idToken,
                fcmToken = fcmToken,
                enabled = true,
                accountEmail = accountEmail,
                deviceId = LocalAdminCache.getOrCreateContactsBridgeDeviceId()
            )
        }
    }

    fun refreshLocalContactsState() {
        val ctx = LocalAdminCache.appContextOrNull() ?: return
        viewModelScope.launch {
            val savedAcc = LocalAdminCache.loadSelectedContactsAccount()
            val hasPerm = LocalContactsManager.hasContactsPermission(ctx)
            val accounts = LocalContactsManager.discoverGoogleAccounts(ctx, savedAcc)
            val effectiveAcc = LocalContactsManager.resolveEffectiveGoogleAccount(ctx, savedAcc)
            if (effectiveAcc != savedAcc) {
                LocalAdminCache.saveSelectedContactsAccount(effectiveAcc)
            }
            val versionState = withContext(Dispatchers.IO) { LocalAdminCache.loadContactsVersionState() }
            _uiState.update {
                it.copy(
                    selectedContactsAccount = effectiveAcc,
                    availableContactsAccounts = accounts,
                    hasContactsPermission = hasPerm,
                    isContactsBridgeEnabled = LocalAdminCache.isContactsBridgeEnabled(),
                    lastContactsBridgeSyncAt = LocalAdminCache.loadLastContactsBridgeDeltaAt(),
                    contactsJsonVersionHash = versionState.versionHash,
                    contactsJsonCount = versionState.count,
                    contactsJsonBytes = versionState.bytes,
                    contactsJsonUpdatedAt = versionState.generatedAt,
                    contactsR2VersionHash = versionState.r2VersionHash,
                    contactsR2FileKey = versionState.r2FileKey,
                    contactsR2UpdatedAt = versionState.r2UpdatedAt,
                    contactsSavedAccountVersions = versionState.savedAccountVersions
                )
            }
            if (_uiState.value.users.isNotEmpty() && versionState.versionHash.isBlank()) {
                rebuildContactsJsonFromUsers(_uiState.value.users, autoPushR2 = false)
            }
        }
    }

    fun selectContactsAccount(email: String) {
        val trimmed = email.trim()
        val clean = when {
            trimmed.isBlank() -> LocalContactsManager.PHONE_LOCAL_ACCOUNT_KEY
            LocalContactsManager.isPhoneLocalTarget(trimmed) -> LocalContactsManager.PHONE_LOCAL_ACCOUNT_KEY
            else -> trimmed
        }
        LocalAdminCache.saveSelectedContactsAccount(clean)
        val currentList = _uiState.value.availableContactsAccounts
        val mergedAccounts = (listOf(clean) + currentList).distinct()
        _uiState.update {
            it.copy(
                selectedContactsAccount = clean,
                availableContactsAccounts = mergedAccounts,
                googleContactComparisons = emptyList()
            )
        }
        if (LocalAdminCache.isContactsBridgeEnabled()) {
            viewModelScope.launch(Dispatchers.IO) {
                syncBridgeRegistrationSilently(clean)
            }
            catchUpContactsBridgeDeltas(manual = false)
        }
        showToast("Contacts target set to ${LocalContactsManager.formatTargetAccountLabel(clean)}")
    }

    fun toggleContactsBridge(enabled: Boolean) {
        val ctx = LocalAdminCache.appContextOrNull()
        if (enabled && (ctx == null || !LocalContactsManager.hasContactsPermission(ctx))) {
            _uiState.update { it.copy(hasContactsPermission = false) }
            showToast("Grant Contacts permission before enabling Live Contacts Bridge")
            return
        }
        LocalAdminCache.saveContactsBridgeEnabled(enabled)
        _uiState.update { it.copy(isContactsBridgeEnabled = enabled) }
        ctx?.let { ContactsSyncWorker.syncPeriodicSchedule(it, enabled) }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val user = MovizNowFirebase.auth.currentUser
                if (user == null) {
                    showToast("Sign in as admin to register Live Contacts Bridge")
                    return@runCatching
                }
                val idToken = runCatching { Tasks.await(user.getIdToken(false)).token }.getOrNull().orEmpty()
                if (idToken.isBlank()) {
                    showToast("Unable to verify admin session for Contacts Bridge")
                    return@runCatching
                }
                val fcmToken = runCatching { Tasks.await(FirebaseMessaging.getInstance().token) }.getOrNull().orEmpty()
                val accountEmail = _uiState.value.selectedContactsAccount
                val targetLabel = LocalContactsManager.formatTargetAccountLabel(accountEmail)
                val deviceId = LocalAdminCache.getOrCreateContactsBridgeDeviceId()
                val regRes = ApiClient.registerContactsBridge(
                    idToken = idToken,
                    fcmToken = fcmToken,
                    enabled = enabled,
                    accountEmail = accountEmail,
                    deviceId = deviceId
                )
                if (regRes.isSuccess) {
                    showToast(
                        if (enabled) "Live Contacts Bridge enabled for $targetLabel"
                        else "Live Contacts Bridge disabled on this phone"
                    )
                    if (enabled) {
                        catchUpContactsBridgeDeltasInternal(manual = false)
                        rebuildContactsJsonFromUsersInternal(_uiState.value.users, autoPushR2 = true)
                    }
                } else {
                    showToast("Bridge registration failed: ${regRes.exceptionOrNull()?.message}")
                }
            }.onFailure { err ->
                showToast("Bridge toggle error: ${err.message}")
            }
        }
    }

    fun syncWaFlowBridgeNow() {
        val ctx = LocalAdminCache.appContextOrNull() ?: return
        if (!LocalContactsManager.hasContactsPermission(ctx)) {
            showToast("Grant Contacts permission first")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            catchUpContactsBridgeDeltasInternal(manual = true)
            rebuildContactsJsonFromUsersInternal(_uiState.value.users, autoPushR2 = true)
            if (_uiState.value.googleContactComparisons.isNotEmpty()) {
                compareGoogleContacts(_uiState.value.users)
            }
        }
    }

    fun catchUpContactsBridgeDeltas(manual: Boolean = false) {
        val ctx = LocalAdminCache.appContextOrNull() ?: return
        if (!manual && !LocalAdminCache.isContactsBridgeEnabled()) return
        if (!LocalContactsManager.hasContactsPermission(ctx)) {
            if (manual) showToast("Grant Contacts permission first")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            catchUpContactsBridgeDeltasInternal(manual = manual)
        }
    }

    private suspend fun catchUpContactsBridgeDeltasInternal(manual: Boolean = false) {
        val ctx = LocalAdminCache.appContextOrNull() ?: return
        if (!manual && !LocalAdminCache.isContactsBridgeEnabled()) return
        if (!LocalContactsManager.hasContactsPermission(ctx)) {
            if (manual) showToast("Grant Contacts permission first")
            return
        }
        AdminFirebaseMessagingService.contactsSyncMutex.withLock {
            runCatching {
                val user = MovizNowFirebase.auth.currentUser ?: run {
                    if (manual) showToast("Sign in as admin to sync contacts")
                    return@runCatching
                }
                val idToken = runCatching { Tasks.await(user.getIdToken(false)).token }.getOrNull().orEmpty()
                if (idToken.isBlank()) return@runCatching

                // 1) Lightweight R2 version check before downloading the full contacts JSON
                val versionRes = ApiClient.fetchContactsVersion(idToken = idToken, fresh = true).getOrNull()
                    ?: run {
                        if (manual) showToast("Could not check R2 contacts version")
                        return@runCatching
                    }
                if (!versionRes.optBoolean("exists", false)) {
                    if (manual) showToast("No contacts JSON found in R2 yet")
                    return@runCatching
                }
                val remoteManifest = versionRes.optJSONObject("manifest")
                val remoteFile = remoteManifest?.optString("f").orEmpty().trim()
                val remoteHash = remoteManifest?.optString("h").orEmpty().trim()
                val remoteUpdatedAt = remoteManifest?.optString("t").orEmpty().trim()

                val accountEmail = LocalContactsManager.resolveEffectiveGoogleAccount(
                    context = ctx,
                    preferredAccount = _uiState.value.selectedContactsAccount
                )
                val accountKey = accountEmail.trim().lowercase(Locale.US)
                val localState = LocalAdminCache.loadContactsVersionState()
                val localUaMap = LocalAdminCache.loadContactsUpdatedAtMap(accountEmail).toMutableMap()
                val accountSavedHash = localState.savedAccountVersions[accountKey].orEmpty()
                val versionMatchesAccount =
                    remoteHash.isNotBlank() &&
                        remoteHash == localState.r2VersionHash &&
                        accountSavedHash == remoteHash
                if (versionMatchesAccount && localUaMap.isNotEmpty() && !manual) {
                    return@runCatching
                }

                // 2) R2 version is newer for this phone account (or first sync / manual check): pull the main contacts JSON
                val snapshotRes = ApiClient.fetchContactsSnapshot(idToken = idToken, fresh = true).getOrNull()
                    ?: run {
                        if (manual) showToast("Could not fetch main contacts JSON from R2")
                        return@runCatching
                    }
                if (!snapshotRes.optBoolean("exists", false)) {
                    if (manual) showToast("No contacts JSON found in R2 yet")
                    return@runCatching
                }
                val compactObj = snapshotRes.optJSONObject("compact") ?: return@runCatching
                val parsed = ContactsSnapshotManager.parseAnyContactsJson(compactObj.toString()) ?: return@runCatching
                val finalManifest = snapshotRes.optJSONObject("manifest")
                val finalFileKey = snapshotRes.optString("fileKey")
                    .ifBlank { finalManifest?.optString("f").orEmpty() }
                    .ifBlank { remoteFile }
                val finalHash = finalManifest?.optString("h").orEmpty()
                    .ifBlank { remoteHash }
                    .ifBlank { parsed.versionHash }
                val finalUpdatedAt = finalManifest?.optString("t").orEmpty()
                    .ifBlank { remoteUpdatedAt }
                    .ifBlank { parsed.generatedAt }

                // 3) Check each contact's `ua` (updatedAt) against this account's local map and update ONLY new/newer contacts
                val targetLabel = LocalContactsManager.formatTargetAccountLabel(accountEmail)
                var createdGroupId: Long? = null
                var modifiedGroupId: Long? = null
                var newestIso = LocalAdminCache.loadLastContactsBridgeDeltaAt()
                var newestMs = ChunkCodec.parseIsoTimestampMillis(newestIso)
                var appliedCount = 0
                var failedCount = 0
                var skippedUnchanged = 0
                var mapChanged = false

                // Lazily load existing phone contacts only if we actually have updated records
                val toApply = parsed.records.filter { rec ->
                    val recUa = rec.updatedAt?.takeIf { it.isNotBlank() } ?: ContactsSnapshotManager.DEFAULT_UPDATED_AT
                    val remoteMs = ChunkCodec.parseIsoTimestampMillis(recUa)
                    val digits = rec.phone.filter { it.isDigit() }
                    val localMs = maxOf(
                        ChunkCodec.parseIsoTimestampMillis(localUaMap[rec.uid]),
                        if (digits.length >= 7) ChunkCodec.parseIsoTimestampMillis(localUaMap["p:$digits"]) else 0L
                    )
                    if (localMs > 0L && remoteMs > 0L && remoteMs <= localMs) {
                        skippedUnchanged++
                        false
                    } else {
                        true
                    }
                }

                if (toApply.isNotEmpty()) {
                    val existingContacts = LocalContactsManager.fetchLocalGoogleContacts(ctx, accountEmail)
                        .getOrElse { emptyList() }
                    for (rec in toApply) {
                        val stdPhone = ChunkCodec.standardizePhone(rec.phone)
                        if (stdPhone.isBlank()) continue
                        val recUa = rec.updatedAt?.takeIf { it.isNotBlank() } ?: ContactsSnapshotManager.DEFAULT_UPDATED_AT
                        val recMs = ChunkCodec.parseIsoTimestampMillis(recUa)
                        val digits = stdPhone.filter { it.isDigit() }

                        val matched = LocalContactsManager.pickBestMatchingContact(existingContacts, stdPhone)

                        val userProfile = UserProfile(
                            uid = rec.uid,
                            email = rec.email.orEmpty(),
                            displayName = rec.name,
                            role = rec.role,
                            status = rec.status,
                            phone = stdPhone,
                            city = rec.city,
                            expiryDate = rec.expiryDate,
                            updatedAt = recUa,
                            isUserManager = rec.isUserManager
                        )
                        val fields = buildUserContactFields(userProfile, matched)
                        if (matched != null && computeContactDiffs(matched, fields).isEmpty()) {
                            if (rec.uid.isNotBlank()) { localUaMap[rec.uid] = recUa; mapChanged = true }
                            if (digits.length >= 7) { localUaMap["p:$digits"] = recUa; mapChanged = true }
                            if (recMs > newestMs) { newestMs = recMs; newestIso = recUa }
                            continue
                        }

                        val isManagedRecord = ContactsSnapshotManager.isMovizNowAppOrWaFlowRecord(
                            uid = rec.uid,
                            role = rec.role,
                            status = rec.status,
                            expiryDate = rec.expiryDate
                        ) || LocalContactsManager.isMovizNowManagedContact(matched)

                        val groupId = if (!isManagedRecord) {
                            null
                        } else if (matched == null) {
                            createdGroupId ?: LocalContactsManager.getOrCreateLocalContactGroup(
                                ctx,
                                LocalContactsManager.GROUP_CREATED_BY_MOVIZNOW,
                                accountEmail
                            ).also { createdGroupId = it }
                        } else {
                            modifiedGroupId ?: LocalContactsManager.getOrCreateLocalContactGroup(
                                ctx,
                                LocalContactsManager.GROUP_MODIFIED_BY_MOVIZNOW,
                                accountEmail
                            ).also { modifiedGroupId = it }
                        }
                        val upRes = LocalContactsManager.upsertLocalGoogleContact(
                            context = ctx,
                            accountEmail = accountEmail,
                            existing = matched,
                            formattedName = fields.name,
                            phone = stdPhone,
                            email = fields.email,
                            note = fields.note,
                            groupId = groupId,
                            city = fields.city,
                            roleTitle = fields.roleTitle,
                            companyStatus = fields.companyStatus,
                            expiryEventDate = fields.expiryEventDate
                        )
                        if (upRes.isSuccess) {
                            appliedCount++
                            if (rec.uid.isNotBlank()) { localUaMap[rec.uid] = recUa; mapChanged = true }
                            if (digits.length >= 7) { localUaMap["p:$digits"] = recUa; mapChanged = true }
                            if (recMs > newestMs) { newestMs = recMs; newestIso = recUa }
                        } else {
                            failedCount++
                        }
                    }
                }

                // 4) Persist updated main snapshot, version manifest state, and account-scoped updatedAt map
                if (mapChanged) {
                    LocalAdminCache.saveContactsUpdatedAtMap(accountEmail, localUaMap)
                }
                LocalAdminCache.saveContactsSnapshotJson(parsed.compactJson)
                val updatedSavedVersions = if (failedCount == 0 && finalHash.isNotBlank()) {
                    localState.savedAccountVersions + (accountKey to finalHash)
                } else {
                    localState.savedAccountVersions
                }
                val nextState = localState.copy(
                    versionHash = parsed.versionHash,
                    count = parsed.records.size,
                    bytes = parsed.byteSize,
                    generatedAt = parsed.generatedAt,
                    r2FileKey = finalFileKey.ifBlank { localState.r2FileKey },
                    r2VersionHash = finalHash,
                    r2UpdatedAt = finalUpdatedAt,
                    savedAccountVersions = updatedSavedVersions
                )
                LocalAdminCache.saveContactsVersionState(nextState)
                applyContactsVersionStateToUi(nextState)

                val syncStamp = newestIso.ifBlank { finalUpdatedAt }
                if (syncStamp.isNotBlank()) {
                    LocalAdminCache.saveLastContactsBridgeDeltaAt(syncStamp)
                    _uiState.update { it.copy(lastContactsBridgeSyncAt = syncStamp) }
                }
                if (manual) {
                    showToast(
                        when {
                            failedCount > 0 -> "Synced $appliedCount contact(s) to $targetLabel ($failedCount failed, will retry)"
                            appliedCount == 0 -> "Contacts already up to date ($skippedUnchanged checked)"
                            else -> "Synced $appliedCount updated contact(s) to $targetLabel ($skippedUnchanged unchanged)"
                        }
                    )
                }
            }.onFailure { err ->
                if (manual) showToast("Contacts version sync failed: ${err.message}")
            }
        }
    }

    private fun buildUserContactFields(u: UserProfile, matched: GoogleContactPerson? = null): UserContactFields {
        val expectedName = ChunkCodec.formatCleanGoogleContactName(u, matched?.displayName)
        val cleanEmail = ChunkCodec.cleanContactEmail(u.email)
        val cleanCity = ChunkCodec.cleanContactCity(u.city)
        val isManagedRecord = ContactsSnapshotManager.isMovizNowAppOrWaFlowRecord(
            uid = u.uid,
            role = u.role,
            status = u.status,
            expiryDate = u.expiryDate
        ) || LocalContactsManager.isMovizNowManagedContact(matched)

        val roleTitle = if (isManagedRecord) ChunkCodec.formatContactRoleTitle(u.role) else null
        val companyStatus = if (isManagedRecord) ChunkCodec.formatContactCompanyStatus(u.status, u.expiryDate) else null
        val expiryEventDate = if (isManagedRecord) ChunkCodec.formatContactExpiryEventDate(u.expiryDate) else null
        val note = if (isManagedRecord) {
            ChunkCodec.buildStructuredContactNote(
                uid = u.uid,
                role = u.role,
                status = u.status,
                expiryDate = u.expiryDate,
                city = cleanCity,
                source = "MovizNow",
                updatedAt = u.updatedAt?.takeIf { it.isNotBlank() }
            )
        } else ""
        return UserContactFields(
            name = expectedName,
            email = cleanEmail,
            city = cleanCity,
            roleTitle = roleTitle,
            companyStatus = companyStatus,
            expiryEventDate = expiryEventDate,
            note = note
        )
    }

    private data class UserContactFields(
        val name: String,
        val email: String?,
        val city: String?,
        val roleTitle: String?,
        val companyStatus: String?,
        val expiryEventDate: String?,
        val note: String
    )

    private fun coreNoteKey(raw: String?): String {
        return raw.orEmpty()
            .split("|")
            .map { it.trim() }
            .filter {
                it.isNotBlank() &&
                    !it.startsWith("Source:", ignoreCase = true) &&
                    !it.startsWith("Updated:", ignoreCase = true)
            }
            .joinToString(" | ")
    }

    private fun computeContactDiffs(matched: GoogleContactPerson, f: UserContactFields): List<String> {
        val diffs = mutableListOf<String>()
        if (matched.displayName != f.name) {
            diffs.add("Name: \"${matched.displayName}\" -> \"${f.name}\"")
        }
        val rawCity = matched.city.orEmpty().trim()
        val existingCity = ChunkCodec.cleanContactCity(rawCity).orEmpty()
        if (f.city != null && !existingCity.equals(f.city, ignoreCase = true)) {
            diffs.add("City: ${f.city}")
        } else if (f.city == null && rawCity.isNotBlank() && existingCity.isBlank()) {
            diffs.add("Remove placeholder city")
        }
        val hasPlaceholderEmail = matched.emailAddresses.any {
            it.trim().lowercase(Locale.US).endsWith("@moviznow.com")
        }
        val existingEmail = matched.emailAddresses.firstNotNullOfOrNull { ChunkCodec.cleanContactEmail(it) }.orEmpty()
        if (f.email != null && !existingEmail.equals(f.email, ignoreCase = true)) {
            diffs.add("Email: ${f.email}")
        } else if (hasPlaceholderEmail) {
            diffs.add("Remove placeholder email")
        }
        if (f.roleTitle != null && matched.organizationTitle.orEmpty().trim() != f.roleTitle) {
            diffs.add("Role: ${f.roleTitle}")
        }
        if (f.companyStatus != null && matched.organizationCompany.orEmpty().trim() != f.companyStatus) {
            diffs.add("Status: ${f.companyStatus}")
        }
        val existingExpiry = matched.expiryEventDate.orEmpty().trim()
        if (f.expiryEventDate != null && existingExpiry != f.expiryEventDate) {
            diffs.add("Expiry: ${f.expiryEventDate}")
        } else if (f.expiryEventDate == null && existingExpiry.isNotBlank()) {
            diffs.add("Clear expiry")
        }
        if (f.note.isNotBlank() && coreNoteKey(matched.biography) != coreNoteKey(f.note)) {
            diffs.add("Details note")
        }
        return diffs
    }

    fun compareGoogleContacts(targetUsers: List<UserProfile> = _uiState.value.users) {
        val ctx = LocalAdminCache.appContextOrNull()
        if (ctx == null || !LocalContactsManager.hasContactsPermission(ctx)) {
            _uiState.update { it.copy(hasContactsPermission = false) }
            showToast("Grant Contacts permission first to scan device contacts")
            return
        }
        val accountEmail = _uiState.value.selectedContactsAccount
        val targetLabel = LocalContactsManager.formatTargetAccountLabel(accountEmail)
        viewModelScope.launch {
            _uiState.update { it.copy(isComparingContacts = true, hasContactsPermission = true) }
            val discovered = LocalContactsManager.discoverGoogleAccounts(ctx, accountEmail)
            LocalContactsManager.fetchLocalGoogleContacts(ctx, accountEmail).onSuccess { people ->
                val seenPhoneKeys = hashSetOf<String>()
                val comparisons = mutableListOf<GoogleContactComparisonItem>()

                // 1) All valid MovizNow app users (Firestore)
                val usersWithPhone = targetUsers.filter { !it.phone.isNullOrBlank() && it.status != "deleted" }
                for (u in usersWithPhone) {
                    val pk = ContactsSnapshotManager.snapshotPhoneKey(u.phone)
                    if (pk.isNotBlank()) seenPhoneKeys.add(pk)
                    val matched = LocalContactsManager.pickBestMatchingContact(people, u.phone)
                    val isManaged = LocalContactsManager.isMovizNowManagedContact(matched)
                    val fields = buildUserContactFields(u, matched)
                    val currentName = matched?.displayName.orEmpty()
                    val diffs = if (matched != null) computeContactDiffs(matched, fields) else emptyList()
                    val action = when {
                        matched == null -> "create"
                        diffs.isNotEmpty() -> "update"
                        else -> "synced"
                    }
                    val reason = when (action) {
                        "create" -> "Missing in $targetLabel (will create with clean name + details)"
                        "update" -> diffs.joinToString(" · ")
                        else -> "Up to date"
                    }
                    comparisons.add(
                        GoogleContactComparisonItem(
                            user = u,
                            matchedContact = matched,
                            expectedContactName = fields.name,
                            currentContactName = currentName,
                            action = action,
                            diffReason = reason,
                            selected = action == "create" || action == "update",
                            isManagedByMovizNow = isManaged
                        )
                    )
                }

                // 2) Additional R2 / WaFlow / multi-device contacts present in the local snapshot
                val snapshot = withContext(Dispatchers.IO) {
                    LocalAdminCache.loadContactsSnapshotJson()?.let { ContactsSnapshotManager.parseAnyContactsJson(it) }
                }
                if (snapshot != null) {
                    for (recProfile in snapshot.toUserProfiles()) {
                        val pk = ContactsSnapshotManager.snapshotPhoneKey(recProfile.phone)
                        if (pk.isBlank() || !seenPhoneKeys.add(pk)) continue
                        val matched = LocalContactsManager.pickBestMatchingContact(people, recProfile.phone)
                        val isManaged = LocalContactsManager.isMovizNowManagedContact(matched) ||
                            ContactsSnapshotManager.isMovizNowAppOrWaFlowRecord(
                                recProfile.uid, recProfile.role, recProfile.status, recProfile.expiryDate
                            )
                        val fields = buildUserContactFields(recProfile, matched)
                        val currentName = matched?.displayName.orEmpty()
                        val diffs = if (matched != null) computeContactDiffs(matched, fields) else emptyList()
                        val action = when {
                            matched == null -> "create"
                            diffs.isNotEmpty() -> "update"
                            else -> "synced"
                        }
                        val reason = when (action) {
                            "create" -> "Missing in $targetLabel (from WaFlow / R2)"
                            "update" -> diffs.joinToString(" · ")
                            else -> "Synced in $targetLabel (included in R2 & WaFlow)"
                        }
                        comparisons.add(
                            GoogleContactComparisonItem(
                                user = recProfile,
                                matchedContact = matched,
                                expectedContactName = fields.name,
                                currentContactName = currentName,
                                action = action,
                                diffReason = reason,
                                selected = action == "create" || action == "update",
                                isManagedByMovizNow = isManaged
                            )
                        )
                    }
                }

                // 3) Remaining contacts already in this Google Account / device address book
                for (person in people) {
                    for (rawPhone in person.phoneNumbers) {
                        val stdPhone = ContactsSnapshotManager.normalizePhoneForSnapshot(rawPhone) ?: continue
                        val pk = ContactsSnapshotManager.snapshotPhoneKey(stdPhone)
                        if (pk.isBlank() || !seenPhoneKeys.add(pk)) continue
                        val digits = stdPhone.filter { it.isDigit() }
                        val cleanEmail = person.emailAddresses.firstNotNullOfOrNull { ChunkCodec.cleanContactEmail(it) }.orEmpty()
                        val cleanCity = ChunkCodec.cleanContactCity(person.city)
                        val cleanName = ChunkCodec.stripOldContactPrefixesAndCity(person.displayName)
                            .ifBlank { cleanEmail.substringBefore("@").ifBlank { stdPhone } }
                        val proxyUser = UserProfile(
                            uid = "gcontact_$digits",
                            email = cleanEmail,
                            displayName = cleanName,
                            role = "user",
                            status = "unknown",
                            phone = stdPhone,
                            city = cleanCity
                        )
                        comparisons.add(
                            GoogleContactComparisonItem(
                                user = proxyUser,
                                matchedContact = person,
                                expectedContactName = cleanName,
                                currentContactName = person.displayName,
                                action = "synced",
                                diffReason = "Synced in $targetLabel (included in R2 & WaFlow)",
                                selected = false,
                                isManagedByMovizNow = LocalContactsManager.isMovizNowManagedContact(person)
                            )
                        )
                    }
                }

                val sortedComparisons = comparisons.sortedWith(
                    compareBy<GoogleContactComparisonItem> {
                        when (it.action) {
                            "create" -> 0
                            "update" -> 1
                            else -> 2
                        }
                    }.thenBy { it.expectedContactName.lowercase(Locale.US) }
                )
                _uiState.update {
                    it.copy(
                        isComparingContacts = false,
                        availableContactsAccounts = discovered,
                        googleContactComparisons = sortedComparisons
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isComparingContacts = false) }
                showToast("Device contacts scan failed: ${err.message}")
            }
        }
    }

    fun toggleContactComparisonSelection(uid: String) {
        _uiState.update { state ->
            state.copy(
                googleContactComparisons = state.googleContactComparisons.map {
                    if (it.user.uid == uid && (it.action == "create" || it.action == "update")) {
                        it.copy(selected = !it.selected)
                    } else {
                        it
                    }
                }
            )
        }
    }

    fun syncSelectedGoogleContacts() {
        val ctx = LocalAdminCache.appContextOrNull()
        if (ctx == null || !LocalContactsManager.hasContactsPermission(ctx)) {
            _uiState.update { it.copy(hasContactsPermission = false) }
            showToast("Grant Contacts permission first")
            return
        }
        val accountEmail = _uiState.value.selectedContactsAccount
        val targetLabel = LocalContactsManager.formatTargetAccountLabel(accountEmail)
        val selected = _uiState.value.googleContactComparisons.filter {
            it.selected && (it.action == "create" || it.action == "update")
        }
        if (selected.isEmpty()) {
            showToast("No pending contact changes selected")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingContacts = true, contactsSyncProgress = 0 to selected.size) }
            var success = 0
            var failed = 0
            val createdGroupId = LocalContactsManager.getOrCreateLocalContactGroup(
                ctx,
                LocalContactsManager.GROUP_CREATED_BY_MOVIZNOW,
                accountEmail
            )
            val modifiedGroupId = LocalContactsManager.getOrCreateLocalContactGroup(
                ctx,
                LocalContactsManager.GROUP_MODIFIED_BY_MOVIZNOW,
                accountEmail
            )
            selected.forEachIndexed { idx, item ->
                _uiState.update { it.copy(contactsSyncProgress = (idx + 1) to selected.size) }
                val stdPhone = ChunkCodec.standardizePhone(item.user.phone)
                if (stdPhone.isBlank()) return@forEachIndexed
                val fields = buildUserContactFields(item.user, item.matchedContact)
                val groupId = if (item.action == "create") createdGroupId else modifiedGroupId
                val res = LocalContactsManager.upsertLocalGoogleContact(
                    context = ctx,
                    accountEmail = accountEmail,
                    existing = item.matchedContact,
                    formattedName = fields.name,
                    phone = stdPhone,
                    email = fields.email,
                    note = fields.note,
                    groupId = groupId,
                    city = fields.city,
                    roleTitle = fields.roleTitle,
                    companyStatus = fields.companyStatus,
                    expiryEventDate = fields.expiryEventDate
                )
                if (res.isSuccess) success++ else failed++
            }
            _uiState.update { it.copy(isSyncingContacts = false, contactsSyncProgress = null) }
            showToast("Saved $success contact(s) to $targetLabel" + if (failed > 0) ", $failed failed" else "")
            compareGoogleContacts()
        }
    }

    fun syncSingleUserToGoogleContacts(user: UserProfile) {
        val ctx = LocalAdminCache.appContextOrNull()
        if (ctx == null || !LocalContactsManager.hasContactsPermission(ctx)) {
            _uiState.update { it.copy(hasContactsPermission = false) }
            showToast("Grant Contacts permission to sync contacts")
            return
        }
        val stdPhone = ChunkCodec.standardizePhone(user.phone)
        if (stdPhone.isBlank()) {
            showToast("User has no valid phone number")
            return
        }
        val key = "contact_${user.uid}"
        if (key in _uiState.value.busyActionKeys) return
        viewModelScope.launch {
            setBusyKey(key, true)
            _uiState.update { it.copy(isSyncingContacts = true, hasContactsPermission = true) }
            try {
                val accountEmail = LocalContactsManager.resolveEffectiveGoogleAccount(
                    context = ctx,
                    preferredAccount = _uiState.value.selectedContactsAccount
                )
                val targetLabel = LocalContactsManager.formatTargetAccountLabel(accountEmail)
                if (accountEmail != _uiState.value.selectedContactsAccount) {
                    LocalAdminCache.saveSelectedContactsAccount(accountEmail)
                    _uiState.update { it.copy(selectedContactsAccount = accountEmail) }
                }
                val lookupRes = LocalContactsManager.findLocalGoogleContactByPhone(ctx, accountEmail, user.phone)
                lookupRes.onSuccess { matched ->
                    val fields = buildUserContactFields(user, matched)
                    val groupId = LocalContactsManager.getOrCreateLocalContactGroup(
                        context = ctx,
                        groupTitle = if (matched == null) LocalContactsManager.GROUP_CREATED_BY_MOVIZNOW else LocalContactsManager.GROUP_MODIFIED_BY_MOVIZNOW,
                        accountEmail = accountEmail
                    )
                    LocalContactsManager.upsertLocalGoogleContact(
                        context = ctx,
                        accountEmail = accountEmail,
                        existing = matched,
                        formattedName = fields.name,
                        phone = stdPhone,
                        email = fields.email,
                        note = fields.note,
                        groupId = groupId,
                        city = fields.city,
                        roleTitle = fields.roleTitle,
                        companyStatus = fields.companyStatus,
                        expiryEventDate = fields.expiryEventDate
                    ).onSuccess {
                        showToast("Synced ${user.effectiveName} to $targetLabel (${fields.name})")
                    }.onFailure { err ->
                        showToast("Contact sync failed: ${err.message}")
                    }
                }.onFailure { err ->
                    showToast("Device contacts lookup failed: ${err.message}")
                }
            } catch (e: Exception) {
                showToast("Contact sync error: ${e.message}")
            } finally {
                _uiState.update { it.copy(isSyncingContacts = false) }
                setBusyKey(key, false)
            }
        }
    }

    /**
     * Immediately updates/creates all matching Google or Phone contacts in the selected account
     * whenever user data changes, writing clean names + native detail fields.
     * Also rebuilds versioned contacts JSON and auto-pushes updates to R2.
     */
    private fun autoSyncUserContactsSilently(usersToSync: List<UserProfile>) {
        rebuildContactsJsonFromUsers(_uiState.value.users, autoPushR2 = true)
        if (usersToSync.isEmpty()) return
        val ctx = LocalAdminCache.appContextOrNull() ?: return
        if (!LocalContactsManager.hasContactsPermission(ctx)) return
        val eligible = usersToSync.filter { !it.phone.isNullOrBlank() && it.status != "deleted" }
        if (eligible.isEmpty()) return

        viewModelScope.launch(Dispatchers.IO) {
            val accountEmail = LocalContactsManager.resolveEffectiveGoogleAccount(
                context = ctx,
                preferredAccount = _uiState.value.selectedContactsAccount
            )
            var createdGroupId: Long? = null
            var modifiedGroupId: Long? = null
            for (u in eligible) {
                runCatching {
                    val stdPhone = ChunkCodec.standardizePhone(u.phone)
                    if (stdPhone.isBlank()) return@runCatching
                    val matched = LocalContactsManager.findLocalGoogleContactByPhone(
                        context = ctx,
                        targetAccountEmail = accountEmail,
                        rawPhone = u.phone
                    ).getOrNull()
                    val fields = buildUserContactFields(u, matched)
                    if (matched != null && computeContactDiffs(matched, fields).isEmpty()) {
                        return@runCatching
                    }
                    val groupId = if (matched == null) {
                        createdGroupId ?: LocalContactsManager.getOrCreateLocalContactGroup(
                            context = ctx,
                            groupTitle = LocalContactsManager.GROUP_CREATED_BY_MOVIZNOW,
                            accountEmail = accountEmail
                        ).also { createdGroupId = it }
                    } else {
                        modifiedGroupId ?: LocalContactsManager.getOrCreateLocalContactGroup(
                            context = ctx,
                            groupTitle = LocalContactsManager.GROUP_MODIFIED_BY_MOVIZNOW,
                            accountEmail = accountEmail
                        ).also { modifiedGroupId = it }
                    }
                    LocalContactsManager.upsertLocalGoogleContact(
                        context = ctx,
                        accountEmail = accountEmail,
                        existing = matched,
                        formattedName = fields.name,
                        phone = stdPhone,
                        email = fields.email,
                        note = fields.note,
                        groupId = groupId,
                        city = fields.city,
                        roleTitle = fields.roleTitle,
                        companyStatus = fields.companyStatus,
                        expiryEventDate = fields.expiryEventDate
                    )
                }
            }
        }
    }

    /**
     * Batch-compares device Google / Phone Contacts and syncs all missing or changed contacts
     * in the selected account silently when catalog content updates during refresh.
     */
    private fun autoSyncContactsDiffSilently(users: List<UserProfile>) {
        if (users.isEmpty()) return
        val ctx = LocalAdminCache.appContextOrNull() ?: return
        if (!LocalContactsManager.hasContactsPermission(ctx)) return
        val eligible = users.filter { !it.phone.isNullOrBlank() && it.status != "deleted" }
        if (eligible.isEmpty()) return

        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val accountEmail = LocalContactsManager.resolveEffectiveGoogleAccount(
                    context = ctx,
                    preferredAccount = _uiState.value.selectedContactsAccount
                )
                val people = LocalContactsManager.fetchLocalGoogleContacts(ctx, accountEmail).getOrNull()
                    ?: return@runCatching
                var createdGroupId: Long? = null
                var modifiedGroupId: Long? = null
                for (u in eligible) {
                    val stdPhone = ChunkCodec.standardizePhone(u.phone)
                    if (stdPhone.isBlank()) continue
                    val matched = LocalContactsManager.pickBestMatchingContact(people, u.phone)
                    val fields = buildUserContactFields(u, matched)
                    if (matched != null && computeContactDiffs(matched, fields).isEmpty()) {
                        continue
                    }
                    val groupId = if (matched == null) {
                        createdGroupId ?: LocalContactsManager.getOrCreateLocalContactGroup(
                            context = ctx,
                            groupTitle = LocalContactsManager.GROUP_CREATED_BY_MOVIZNOW,
                            accountEmail = accountEmail
                        ).also { createdGroupId = it }
                    } else {
                        modifiedGroupId ?: LocalContactsManager.getOrCreateLocalContactGroup(
                            context = ctx,
                            groupTitle = LocalContactsManager.GROUP_MODIFIED_BY_MOVIZNOW,
                            accountEmail = accountEmail
                        ).also { modifiedGroupId = it }
                    }
                    LocalContactsManager.upsertLocalGoogleContact(
                        context = ctx,
                        accountEmail = accountEmail,
                        existing = matched,
                        formattedName = fields.name,
                        phone = stdPhone,
                        email = fields.email,
                        note = fields.note,
                        groupId = groupId,
                        city = fields.city,
                        roleTitle = fields.roleTitle,
                        companyStatus = fields.companyStatus,
                        expiryEventDate = fields.expiryEventDate
                    )
                }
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
        queueBulkUserUpdates(updates, skipMembershipNotif = true)
        showToast("Removed ${mgr.effectiveName} & staged managed user updates")
    }

    fun toggleUserWhitelist(user: UserProfile) {
        val phone = user.phone
        if (phone.isNullOrBlank()) {
            showToast("User has no phone number to whitelist")
            return
        }
        val key = "wl_${user.uid}"
        if (key in _uiState.value.busyActionKeys) return
        val targetState = !user.isWhitelisted
        viewModelScope.launch {
            setBusyKey(key, true)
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
            } finally {
                setBusyKey(key, false)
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
        if (_uiState.value.isResettingPassword) return
        viewModelScope.launch {
            _uiState.update { it.copy(isResettingPassword = true) }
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
                        isResettingPassword = false,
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
                _uiState.update { it.copy(isResettingPassword = false) }
                showToast("Password reset failed: ${err.message}")
                onResult?.invoke(false, null, err.message ?: "Password reset failed")
            }
        }
    }

    fun deleteUser(uid: String, onComplete: ((Boolean) -> Unit)? = null) = deleteUsers(listOf(uid), onComplete)

    fun deleteUsers(uids: List<String>, onComplete: ((Boolean) -> Unit)? = null) {
        if (uids.isEmpty() || _uiState.value.isDeletingUsers) return
        val adminUid = _uiState.value.currentAdmin?.uid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isDeletingUsers = true) }
            try {
                repo.deleteUsersImmediate(uids, adminUid)
                val set = uids.toSet()
                _uiState.update { state ->
                    val nextPending = state.pendingUserUpdates.toMutableMap().apply { set.forEach { remove(it) } }
                    state.copy(
                        isDeletingUsers = false,
                        users = state.users.filterNot { set.contains(it.uid) },
                        pendingUserUpdates = nextPending
                    )
                }
                rebuildContactsJsonFromUsers(_uiState.value.users, autoPushR2 = true)
                showToast("Deleted ${uids.size} user(s)")
                onComplete?.invoke(true)
            } catch (e: Exception) {
                _uiState.update { it.copy(isDeletingUsers = false) }
                showToast("Delete failed: ${e.message}")
                onComplete?.invoke(false)
            }
        }
    }

    fun notifyUserMembershipEmail(
        user: UserProfile,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        if (!ChunkCodec.isValidGmailAddress(user.email)) {
            val msg = "No valid Gmail address on this account"
            showToast(msg)
            onComplete?.invoke(false, msg)
            return
        }
        if (_uiState.value.isSendingUserEmail) return
        val effectiveStatus = ChunkCodec.computeEffectiveMembershipStatus(user)
        val effectiveExpiry = user.expiryDate?.takeIf { it.isNotBlank() } ?: "Lifetime"
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingUserEmail = true) }
            ApiClient.sendUserStatusEmail(
                userId = user.uid,
                email = user.email.trim(),
                displayName = user.effectiveName,
                status = effectiveStatus,
                role = user.role,
                expiryDate = effectiveExpiry
            ).onSuccess { json ->
                _uiState.update { it.copy(isSendingUserEmail = false) }
                val msg = json.optString("message").ifBlank { "Status email sent to ${user.email}" }
                showToast(msg)
                onComplete?.invoke(true, msg)
            }.onFailure { err ->
                _uiState.update { it.copy(isSendingUserEmail = false) }
                val msg = err.message ?: "Email send failed"
                showToast("Email failed: $msg")
                onComplete?.invoke(false, msg)
            }
        }
    }

    fun sendUserMembershipUpdateAlert(
        user: UserProfile,
        previousExpiryDate: String? = null,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        if (_uiState.value.isSendingUserPush) return
        val adminName = _uiState.value.currentAdmin?.effectiveName ?: "Admin"
        val effectiveStatus = ChunkCodec.computeEffectiveMembershipStatus(user)
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingUserPush = true) }
            ApiClient.notifyMembershipUpdate(
                userId = user.uid,
                userEmail = user.email.takeIf { ChunkCodec.isValidGmailAddress(it) },
                userDisplayName = user.effectiveName,
                newExpiryDate = user.expiryDate,
                previousExpiryDate = previousExpiryDate,
                role = user.role,
                status = effectiveStatus,
                adminName = adminName
            ).onSuccess { json ->
                _uiState.update { it.copy(isSendingUserPush = false) }
                val msg = json.optString("message").ifBlank { "Membership update Push & Email sent to ${user.effectiveName}" }
                showToast(msg)
                onComplete?.invoke(true, msg)
            }.onFailure { err ->
                _uiState.update { it.copy(isSendingUserPush = false) }
                val msg = err.message ?: "Membership update alert failed"
                showToast(msg)
                onComplete?.invoke(false, msg)
            }
        }
    }

    fun sendDirectUserCustomEmail(
        user: UserProfile,
        subjectTitle: String,
        messageBody: String,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        if (!ChunkCodec.isValidGmailAddress(user.email)) {
            val msg = "No valid Gmail address on this user account"
            showToast(msg)
            onComplete?.invoke(false, msg)
            return
        }
        if (subjectTitle.isBlank() || messageBody.isBlank()) {
            val msg = "Subject and message body are required"
            showToast(msg)
            onComplete?.invoke(false, msg)
            return
        }
        if (_uiState.value.isSendingUserEmail) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingUserEmail = true) }
            val emailSettings = _uiState.value.appSettings.emailSettings
            ApiClient.sendMovieEmailNotification(
                movieTitle = subjectTitle.trim(),
                movieDescription = messageBody.trim(),
                customMessage = messageBody.trim(),
                contentId = null,
                recipientEmails = listOf(user.email.trim()),
                targetUserIds = listOf(user.uid),
                isManual = true,
                smtpSettings = emailSettings,
                explicitEmptyTargets = true
            ).onSuccess { json ->
                _uiState.update { it.copy(isSendingUserEmail = false) }
                val msg = json.optString("message").ifBlank { "Custom email sent to ${user.email}" }
                showToast(msg)
                onComplete?.invoke(true, msg)
            }.onFailure { err ->
                _uiState.update { it.copy(isSendingUserEmail = false) }
                val msg = err.message ?: "Custom email failed"
                showToast("Email failed: $msg")
                onComplete?.invoke(false, msg)
            }
        }
    }

    fun sendDirectUserPush(
        user: UserProfile,
        title: String,
        body: String,
        buttonLabel: String? = null,
        buttonUrl: String? = null,
        alsoSendEmail: Boolean = false,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        if (title.isBlank() || body.isBlank()) {
            val msg = "Title and message are required"
            showToast(msg)
            onComplete?.invoke(false, msg)
            return
        }
        if (_uiState.value.isSendingUserPush) return
        val adminEmail = _uiState.value.currentAdmin?.email ?: "Admin"
        val emailSettings = _uiState.value.appSettings.emailSettings
        val canEmail = alsoSendEmail && ChunkCodec.isValidGmailAddress(user.email)
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingUserPush = true) }
            try {
                val notifId = "ntf_${System.currentTimeMillis()}_${(1000..9999).random()}"
                val createdAt = ChunkCodec.getNowUtcIso()
                val notif = AppNotification(
                    id = notifId,
                    title = title.trim(),
                    body = body.trim(),
                    type = "custom",
                    targetAudience = "specific",
                    targetUserIds = listOf(user.uid),
                    targetUserNames = listOf(user.effectiveName),
                    buttonLabel = buttonLabel?.trim()?.takeIf { it.isNotBlank() },
                    buttonUrl = buttonUrl?.trim()?.takeIf { it.isNotBlank() },
                    createdAt = createdAt,
                    createdBy = adminEmail,
                    sendFcm = true,
                    sendEmail = canEmail,
                    isFcmDisabled = false
                )
                val savedHistory = runCatching {
                    repo.saveNotificationLocally(notif, sendFcm = true, sendEmail = canEmail)
                }.getOrNull()
                if (savedHistory != null) {
                    _uiState.update { st ->
                        val nextHistory = listOf(savedHistory) + st.notificationHistory.filterNot { it.id == savedHistory.id }
                        st.copy(notificationHistory = nextHistory)
                    }
                }

                val fcmRes = ApiClient.sendNotification(
                    title = title.trim(),
                    body = body.trim(),
                    targetAudience = "specific",
                    targetUserIds = listOf(user.uid),
                    buttonLabel = buttonLabel?.trim()?.takeIf { it.isNotBlank() },
                    buttonUrl = buttonUrl?.trim()?.takeIf { it.isNotBlank() },
                    sendFcm = true,
                    sendEmail = canEmail,
                    id = notifId,
                    createdAt = createdAt
                )
                val parts = mutableListOf<String>()
                var fcmOk = false
                fcmRes.onSuccess { json ->
                    val okCount = json.optInt("successCount", 0)
                    val tokenCount = json.optInt("deliveredTokenCount", okCount).let { if (it > 0) it else okCount }
                    val failCount = json.optInt("tokenFailureCount", json.optInt("failureCount", 0))
                    val platArr = json.optJSONArray("deliveredPlatforms")
                    val platNames = if (platArr != null) {
                        (0 until platArr.length()).mapNotNull { i ->
                            when (platArr.optString(i).lowercase()) {
                                "web" -> "Web"
                                "android" -> "Android"
                                else -> null
                            }
                        }
                    } else emptyList()
                    val platSuffix = if (platNames.isNotEmpty()) " • ${platNames.joinToString(" & ")}" else ""
                    val srvSuccess = json.optBoolean("success", true)
                    if (srvSuccess && okCount > 0) {
                        fcmOk = true
                        parts.add(
                            if (failCount > 0) "Push partial ($tokenCount ok, $failCount fail$platSuffix)"
                            else "Push delivered ($tokenCount device token${if (tokenCount == 1) "" else "s"}$platSuffix)"
                        )
                    } else {
                        val reason = json.optString("error")
                            .ifBlank { json.optString("warning") }
                            .ifBlank { "No devices delivered" }
                        parts.add("Push failed: $reason")
                    }
                }.onFailure { err ->
                    parts.add("Push err: ${err.message}")
                }

                var emailOk = true
                if (canEmail) {
                    ApiClient.sendMovieEmailNotification(
                        movieTitle = title.trim(),
                        movieDescription = body.trim(),
                        customMessage = body.trim(),
                        contentId = null,
                        recipientEmails = listOf(user.email.trim()),
                        targetUserIds = listOf(user.uid),
                        isManual = true,
                        smtpSettings = emailSettings,
                        explicitEmptyTargets = true
                    ).onSuccess {
                        parts.add("Email sent")
                    }.onFailure { err ->
                        emailOk = false
                        parts.add("Email err: ${err.message}")
                    }
                }
                val ok = fcmOk && emailOk
                val summary = parts.joinToString(" • ").ifBlank { "Notification sent to ${user.effectiveName}" }
                _uiState.update { it.copy(isSendingUserPush = false) }
                showToast(summary)
                onComplete?.invoke(ok, summary)
            } catch (e: Exception) {
                _uiState.update { it.copy(isSendingUserPush = false) }
                val msg = e.message ?: "Push send failed"
                showToast(msg)
                onComplete?.invoke(false, msg)
            }
        }
    }

    // ==================== ORDERS MANAGEMENT ====================

    fun approveOrder(
        order: OrderRecord,
        phoneOverride: String? = null,
        expiryOverride: String? = null,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        if (order.id in _uiState.value.processingOrderIds) return
        viewModelScope.launch {
            _uiState.update { it.copy(processingOrderIds = it.processingOrderIds + order.id) }
            try {
                val res = repo.updateOrderStatusOnUser(
                    userId = order.userId,
                    orderId = order.id,
                    newStatus = "approved",
                    phoneOverride = phoneOverride,
                    expiryOverride = expiryOverride
                )
                val cachedIncomes = LocalAdminCache.loadIncomeRecords()
                var syncedTargetUser: UserProfile? = null
                _uiState.update { state ->
                    val updatedUsers = state.users.map { u ->
                        if (u.uid != order.userId) u
                        else {
                            val isContentOrder = order.type.equals("content", ignoreCase = true)
                            val newAssigned = if (isContentOrder) {
                                val addedIds = order.items.mapNotNull { itm ->
                                    val cid = itm.contentId.trim()
                                    if (cid.isBlank()) null
                                    else if (!itm.seasonId.isNullOrBlank()) "$cid:${itm.seasonId}"
                                    else cid
                                }
                                (u.assignedContent + addedIds).distinct()
                            } else u.assignedContent
                            val nextRole = res.updatedRole?.takeIf { it.isNotBlank() } ?: u.role
                            val nextStatus = res.updatedStatus?.takeIf { it.isNotBlank() } ?: u.status
                            val nextExpiry = res.updatedExpiryDate ?: u.expiryDate
                            val nextPhone = res.updatedPhone ?: u.phone
                            u.copy(
                                role = nextRole,
                                status = nextStatus,
                                expiryDate = nextExpiry,
                                phone = nextPhone,
                                assignedContent = newAssigned,
                                orders = u.orders.map { o ->
                                    if (o.id == order.id) o.copy(status = "approved", scrnsht = "no", paymentScreenshotUrl = null) else o
                                }
                            ).also { syncedTargetUser = it }
                        }
                    }
                    state.copy(
                        processingOrderIds = state.processingOrderIds - order.id,
                        incomeRecords = cachedIncomes,
                        users = updatedUsers,
                        orders = ChunkCodec.deriveOrdersFromUsers(updatedUsers)
                    )
                }
                syncedTargetUser?.let { autoSyncUserContactsSilently(listOf(it)) }
                val warnSuffix = res.notificationWarning?.let { " ($it)" }.orEmpty()
                val displayOid = if (order.id.startsWith("GP_")) order.id else order.id.takeLast(6)
                showToast("Order #$displayOid approved$warnSuffix")
                onComplete?.invoke(true)
            } catch (e: Exception) {
                _uiState.update { it.copy(processingOrderIds = it.processingOrderIds - order.id) }
                refreshUsersDelta(forceFull = false, silent = true)
                showToast(e.message ?: "Approve failed")
                onComplete?.invoke(false)
            }
        }
    }

    fun declineOrder(order: OrderRecord, onComplete: ((Boolean) -> Unit)? = null) {
        if (order.id in _uiState.value.processingOrderIds) return
        viewModelScope.launch {
            _uiState.update { it.copy(processingOrderIds = it.processingOrderIds + order.id) }
            try {
                val res = repo.updateOrderStatusOnUser(order.userId, order.id, "declined")
                _uiState.update { state ->
                    val updatedUsers = state.users.map { u ->
                        if (u.uid != order.userId) u
                        else u.copy(
                            orders = u.orders.map { o ->
                                if (o.id == order.id) o.copy(status = "declined", scrnsht = "no", paymentScreenshotUrl = null) else o
                            }
                        )
                    }
                    state.copy(
                        processingOrderIds = state.processingOrderIds - order.id,
                        users = updatedUsers,
                        orders = ChunkCodec.deriveOrdersFromUsers(updatedUsers)
                    )
                }
                val warnSuffix = res.notificationWarning?.let { " ($it)" }.orEmpty()
                val displayOid = if (order.id.startsWith("GP_")) order.id else order.id.takeLast(6)
                showToast("Order #$displayOid declined$warnSuffix")
                onComplete?.invoke(true)
            } catch (e: Exception) {
                _uiState.update { it.copy(processingOrderIds = it.processingOrderIds - order.id) }
                refreshUsersDelta(forceFull = false, silent = true)
                showToast(e.message ?: "Decline failed")
                onComplete?.invoke(false)
            }
        }
    }

    fun clearReviewOrderId() {
        _uiState.update { it.copy(reviewOrderId = null) }
    }

    fun handleOrderDeepLink(orderId: String, userId: String?, action: String?) {
        val cleanOrderId = orderId.trim()
        if (cleanOrderId.isBlank()) return
        val cleanUserId = userId?.trim()?.takeIf { it.isNotBlank() }
        val cleanAction = action?.trim()?.lowercase()?.takeIf { it == "approve" || it == "decline" || it == "review" }

        val key = "$cleanOrderId:${cleanAction ?: "review"}"
        if (cleanAction != "review" && cleanAction != null && lastProcessedDeepLinkKey == key) return

        pendingOrderDeepLink = OrderDeepLinkRequest(
            orderId = cleanOrderId,
            userId = cleanUserId,
            action = cleanAction
        )

        if (_uiState.value.currentAdmin == null) {
            showToast("Sign in to process Order #$cleanOrderId")
            return
        }

        executePendingOrderDeepLinkIfReady()
    }

    private fun executePendingOrderDeepLinkIfReady() {
        val req = pendingOrderDeepLink ?: return
        if (_uiState.value.currentAdmin == null) return
        pendingOrderDeepLink = null
        val key = "${req.orderId}:${req.action ?: "review"}"
        lastProcessedDeepLinkKey = key

        if (req.action == null || req.action == "review") {
            _uiState.update { it.copy(reviewOrderId = req.orderId) }
            showToast("Reviewing Order #${req.orderId}")
            refreshUsersDelta(forceFull = false, silent = true)
            return
        }

        val targetStatus = if (req.action == "approve") "approved" else "declined"
        viewModelScope.launch {
            try {
                showToast("${if (req.action == "approve") "Approving" else "Declining"} Order #${req.orderId}...")

                var resolvedUserId = req.userId
                var isResolvedPlayOrder = false
                if (resolvedUserId.isNullOrBlank()) {
                    val matchedOrder = _uiState.value.orders.firstOrNull { it.id == req.orderId }
                    if (matchedOrder != null) {
                        resolvedUserId = matchedOrder.userId
                        isResolvedPlayOrder = matchedOrder.isPlayOrder
                    } else {
                        val matchedUser = _uiState.value.users.firstOrNull { u ->
                            u.orders.any { it.id == req.orderId } || ChunkCodec.getPlaySubOrderId(u.playSub) == req.orderId
                        }
                        if (matchedUser != null) {
                            resolvedUserId = matchedUser.uid
                            isResolvedPlayOrder = ChunkCodec.getPlaySubOrderId(matchedUser.playSub) == req.orderId &&
                                matchedUser.orders.none { it.id == req.orderId }
                        }
                    }
                } else {
                    val matchedOrder = _uiState.value.orders.firstOrNull { it.id == req.orderId && it.userId == resolvedUserId }
                    isResolvedPlayOrder = matchedOrder?.isPlayOrder == true
                }

                if (resolvedUserId.isNullOrBlank()) {
                    val delta = withContext(Dispatchers.IO) {
                        runCatching { repo.deltaRefreshUsers(manual = true, forceFull = false) }.getOrNull()
                    }
                    if (delta != null) {
                        val matchedDeltaUser = delta.users.firstOrNull { u ->
                            u.orders.any { it.id == req.orderId } || ChunkCodec.getPlaySubOrderId(u.playSub) == req.orderId
                        }
                        if (matchedDeltaUser != null) {
                            resolvedUserId = matchedDeltaUser.uid
                            isResolvedPlayOrder = ChunkCodec.getPlaySubOrderId(matchedDeltaUser.playSub) == req.orderId &&
                                matchedDeltaUser.orders.none { it.id == req.orderId }
                        }
                        val merged = applyPendingUsersOverlay(delta.users, _uiState.value.pendingUserUpdates)
                        _uiState.update { st ->
                            st.copy(
                                users = merged,
                                orders = ChunkCodec.deriveOrdersFromUsers(merged)
                            )
                        }
                    }
                }

                if (resolvedUserId.isNullOrBlank()) {
                    showToast("Could not find user for Order #${req.orderId}")
                    return@launch
                }

                if (isResolvedPlayOrder) {
                    _uiState.update { it.copy(reviewOrderId = req.orderId) }
                    showToast("Google Play orders are verified automatically")
                    return@launch
                }

                val res = withContext(Dispatchers.IO) {
                    repo.updateOrderStatusOnUser(
                        userId = resolvedUserId,
                        orderId = req.orderId,
                        newStatus = targetStatus
                    )
                }

                val cachedIncomes = withContext(Dispatchers.IO) { LocalAdminCache.loadIncomeRecords() }
                var syncedTargetUser: UserProfile? = null
                _uiState.update { state ->
                    val updatedUsers = state.users.map { u ->
                        if (u.uid != resolvedUserId) u
                        else u.copy(
                            role = res.updatedRole?.takeIf { it.isNotBlank() } ?: u.role,
                            status = res.updatedStatus?.takeIf { it.isNotBlank() } ?: u.status,
                            expiryDate = res.updatedExpiryDate ?: u.expiryDate,
                            phone = res.updatedPhone ?: u.phone,
                            orders = u.orders.map { o ->
                                if (o.id == req.orderId) o.copy(status = targetStatus, scrnsht = "no", paymentScreenshotUrl = null) else o
                            }
                        ).also { syncedTargetUser = it }
                    }
                    state.copy(
                        incomeRecords = cachedIncomes,
                        users = updatedUsers,
                        orders = ChunkCodec.deriveOrdersFromUsers(updatedUsers)
                    )
                }
                if (targetStatus == "approved") {
                    syncedTargetUser?.let { autoSyncUserContactsSilently(listOf(it)) }
                }

                val warnSuffix = res.notificationWarning?.let { " ($it)" }.orEmpty()
                showToast("Order #${req.orderId} $targetStatus$warnSuffix")
            } catch (e: Exception) {
                refreshUsersDelta(forceFull = false, silent = true)
                showToast(e.message ?: "Shortcut ${req.action} failed")
            }
        }
    }

    fun editOrder(
        order: OrderRecord,
        amount: Double,
        trxId: String?,
        senderBank: String?,
        months: Int,
        status: String,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        if (order.id in _uiState.value.processingOrderIds) return
        viewModelScope.launch {
            _uiState.update { it.copy(processingOrderIds = it.processingOrderIds + order.id) }
            try {
                val notifyWarning = repo.updateOrderEditedOnUser(
                    userId = order.userId,
                    orderId = order.id,
                    amount = amount,
                    trxId = trxId,
                    senderBank = senderBank,
                    months = months,
                    status = status
                )
                _uiState.update { state ->
                    val updatedUsers = state.users.map { u ->
                        if (u.uid != order.userId) u
                        else u.copy(
                            orders = u.orders.map { o ->
                                if (o.id != order.id) o
                                else o.copy(
                                    amount = amount,
                                    trxId = trxId?.trim()?.takeIf { it.isNotBlank() },
                                    senderBank = senderBank?.trim()?.takeIf { it.isNotBlank() },
                                    months = months,
                                    status = status,
                                    scrnsht = if (status == "pending") o.scrnsht else "no",
                                    paymentScreenshotUrl = if (status == "pending") o.paymentScreenshotUrl else null
                                )
                            }
                        )
                    }
                    state.copy(
                        processingOrderIds = state.processingOrderIds - order.id,
                        users = updatedUsers,
                        orders = ChunkCodec.deriveOrdersFromUsers(updatedUsers)
                    )
                }
                val warnSuffix = notifyWarning?.let { " ($it)" }.orEmpty()
                showToast("Order updated$warnSuffix")
                onComplete?.invoke(true)
            } catch (e: Exception) {
                _uiState.update { it.copy(processingOrderIds = it.processingOrderIds - order.id) }
                showToast("Edit failed: ${e.message}")
                onComplete?.invoke(false)
            }
        }
    }

    fun deleteOrder(order: OrderRecord, onComplete: ((Boolean) -> Unit)? = null) {
        if (order.id in _uiState.value.processingOrderIds) return
        viewModelScope.launch {
            _uiState.update { it.copy(processingOrderIds = it.processingOrderIds + order.id) }
            try {
                repo.deleteOrderOnUser(order.userId, order.id, order.isPlayOrder)
                _uiState.update { state ->
                    val updatedUsers = state.users.map { u ->
                        if (u.uid != order.userId) u
                        else if (order.isPlayOrder) {
                            val playLoid = (u.playSub?.get("loid") ?: u.playSub?.get("latestOrderId"))?.toString()?.trim().orEmpty()
                            u.copy(
                                playSub = null,
                                orders = u.orders.filterNot { o ->
                                    o.id == order.id || (playLoid.isNotBlank() && (o.id == "GP_$playLoid" || o.id == playLoid))
                                },
                                rawFields = u.rawFields - "playSub"
                            )
                        } else {
                            u.copy(orders = u.orders.filterNot { it.id == order.id })
                        }
                    }
                    state.copy(
                        processingOrderIds = state.processingOrderIds - order.id,
                        users = updatedUsers,
                        orders = ChunkCodec.deriveOrdersFromUsers(updatedUsers)
                    )
                }
                showToast("Order deleted")
                onComplete?.invoke(true)
            } catch (e: Exception) {
                _uiState.update { it.copy(processingOrderIds = it.processingOrderIds - order.id) }
                showToast("Delete failed: ${e.message}")
                onComplete?.invoke(false)
            }
        }
    }

    fun registerDeviceFcmToken() {
        val admin = _uiState.value.currentAdmin ?: return
        if (_uiState.value.isRegisteringFcm) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRegisteringFcm = true) }
            runCatching { repo.registerAdminFcmToken(admin.uid, admin.email, force = true) }
                .onSuccess { token ->
                    autoRegisteredFcmUid = admin.uid
                    _uiState.update {
                        it.copy(
                            isRegisteringFcm = false,
                            fcmRegistryInfo = FcmRegistryInfo(
                                uid = admin.uid,
                                tokenFound = true,
                                tokenPreview = "${token.take(12)}...${token.takeLast(8)}",
                                updatedAt = ChunkCodec.getNowUtcIso(),
                                deviceInfo = "Android Admin",
                                adminRegistered = true
                            )
                        )
                    }
                    showToast("Device FCM token registered for notifications")
                }
                .onFailure {
                    _uiState.update { it.copy(isRegisteringFcm = false) }
                    showToast("FCM registration failed: ${it.message}")
                }
        }
    }

    // ==================== CONTENT, MASTER FETCH, BATCH, UPGRADES & SHARE ====================

    fun saveDomainSettings(domains: DomainSettings, onDone: () -> Unit = {}) {
        if (_uiState.value.isSavingDomainSettings) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingDomainSettings = true) }
            runCatching { repo.saveDomainSettings(domains) }
                .onSuccess {
                    _uiState.update { it.copy(domainSettings = domains, isSavingDomainSettings = false) }
                    showToast("Scraper domains saved")
                    onDone()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isSavingDomainSettings = false) }
                    showToast("Save domains failed: ${err.message}")
                }
        }
    }

    fun updateBatchMediaPrefs(prefs: BatchMediaPreferences, onDone: () -> Unit = {}) {
        if (_uiState.value.isSavingBatchPrefs) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingBatchPrefs = true) }
            runCatching { LocalAdminCache.saveBatchMediaPrefs(prefs) }
                .onSuccess {
                    _uiState.update { it.copy(batchMediaPrefs = prefs, isSavingBatchPrefs = false) }
                    showToast("Batch fetch settings saved")
                    onDone()
                }
                .onFailure {
                    _uiState.update { it.copy(isSavingBatchPrefs = false) }
                }
        }
    }

    private fun updatePendingBundle(transform: (LocalAdminCache.PendingContentBundle) -> LocalAdminCache.PendingContentBundle) {
        _uiState.update { state ->
            val nextBundle = transform(state.pendingContentBundle)
            LocalAdminCache.savePendingContentBundle(nextBundle)
            state.copy(pendingContentBundle = nextBundle)
        }
    }

    private fun reconcileCommittedBundle(
        current: LocalAdminCache.PendingContentBundle,
        committed: LocalAdminCache.PendingContentBundle,
        didCommitContent: Boolean,
        didCommitTaxonomy: Boolean,
        didCommitCollections: Boolean
    ): LocalAdminCache.PendingContentBundle {
        return current.copy(
            contentUpdates = if (didCommitContent) {
                current.contentUpdates.filter { (id, item) -> committed.contentUpdates[id] != item }
            } else current.contentUpdates,
            deletedContentIds = if (didCommitContent) {
                current.deletedContentIds - committed.deletedContentIds
            } else current.deletedContentIds,
            contentReordered = if (didCommitContent && committed.contentReordered) false else current.contentReordered,
            genreUpdates = if (didCommitTaxonomy) {
                current.genreUpdates.filter { (id, g) -> committed.genreUpdates[id] != g }
            } else current.genreUpdates,
            deletedGenreIds = if (didCommitTaxonomy) {
                current.deletedGenreIds - committed.deletedGenreIds
            } else current.deletedGenreIds,
            genresReordered = if (didCommitTaxonomy && committed.genresReordered) false else current.genresReordered,
            languageUpdates = if (didCommitTaxonomy) {
                current.languageUpdates.filter { (id, l) -> committed.languageUpdates[id] != l }
            } else current.languageUpdates,
            deletedLanguageIds = if (didCommitTaxonomy) {
                current.deletedLanguageIds - committed.deletedLanguageIds
            } else current.deletedLanguageIds,
            languagesReordered = if (didCommitTaxonomy && committed.languagesReordered) false else current.languagesReordered,
            qualityUpdates = if (didCommitTaxonomy) {
                current.qualityUpdates.filter { (id, q) -> committed.qualityUpdates[id] != q }
            } else current.qualityUpdates,
            deletedQualityIds = if (didCommitTaxonomy) {
                current.deletedQualityIds - committed.deletedQualityIds
            } else current.deletedQualityIds,
            qualitiesReordered = if (didCommitTaxonomy && committed.qualitiesReordered) false else current.qualitiesReordered,
            collectionUpdates = if (didCommitCollections) {
                current.collectionUpdates.filter { (id, col) -> committed.collectionUpdates[id] != col }
            } else current.collectionUpdates,
            deletedCollectionIds = if (didCommitCollections) {
                current.deletedCollectionIds - committed.deletedCollectionIds
            } else current.deletedCollectionIds,
            collectionsReordered = if (didCommitCollections && committed.collectionsReordered) false else current.collectionsReordered
        )
    }

    fun syncPendingContentChanges() {
        val st = _uiState.value
        val bundle = st.pendingContentBundle
        if (!bundle.hasAny || st.isSyncingContent || st.isSyncingLocalGitHub || st.isSyncingLocalR2) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingContent = true) }
            try {
                val wantContent = bundle.contentUpdates.isNotEmpty() || bundle.deletedContentIds.isNotEmpty() || bundle.contentReordered
                val wantTaxonomy = bundle.genreUpdates.isNotEmpty() || bundle.deletedGenreIds.isNotEmpty() || bundle.genresReordered ||
                    bundle.languageUpdates.isNotEmpty() || bundle.deletedLanguageIds.isNotEmpty() || bundle.languagesReordered ||
                    bundle.qualityUpdates.isNotEmpty() || bundle.deletedQualityIds.isNotEmpty() || bundle.qualitiesReordered
                val wantCols = bundle.collectionUpdates.isNotEmpty() || bundle.deletedCollectionIds.isNotEmpty() || bundle.collectionsReordered

                val hasLocalTaxonomy = st.genres.isNotEmpty() || st.languages.isNotEmpty() || st.qualities.isNotEmpty()
                val hasDeletedTax = bundle.deletedGenreIds.isNotEmpty() ||
                    bundle.deletedLanguageIds.isNotEmpty() ||
                    bundle.deletedQualityIds.isNotEmpty()

                val commitContent = wantContent && (st.contentList.isNotEmpty() || bundle.deletedContentIds.isNotEmpty())
                val commitTaxonomy = wantTaxonomy && (hasLocalTaxonomy || hasDeletedTax)
                val commitCols = wantCols && (st.collections.isNotEmpty() || bundle.deletedCollectionIds.isNotEmpty())

                if (!commitContent && !commitTaxonomy && !commitCols) {
                    _uiState.update { it.copy(isSyncingContent = false) }
                    showToast("Skipped Firestore sync: local catalog data is empty.")
                    return@launch
                }

                val finalContent = repo.commitPendingContentAndTaxonomyBatch(
                    allContent = st.contentList,
                    genres = st.genres,
                    languages = st.languages,
                    qualities = st.qualities,
                    collections = st.collections,
                    commitContent = commitContent,
                    commitTaxonomy = commitTaxonomy,
                    commitCollections = commitCols,
                    deletedGenreIds = bundle.deletedGenreIds,
                    deletedLanguageIds = bundle.deletedLanguageIds,
                    deletedQualityIds = bundle.deletedQualityIds
                )
                var remainingCount = 0
                _uiState.update { cur ->
                    val mergedBundle = reconcileCommittedBundle(
                        current = cur.pendingContentBundle,
                        committed = bundle,
                        didCommitContent = commitContent,
                        didCommitTaxonomy = commitTaxonomy,
                        didCommitCollections = commitCols
                    )
                    LocalAdminCache.savePendingContentBundle(mergedBundle)
                    remainingCount = mergedBundle.contentCount + mergedBundle.taxonomyCount
                    val nextContent = if (commitContent) {
                        applyPendingBundleOverlay(
                            mergedBundle,
                            finalContent,
                            cur.genres,
                            cur.languages,
                            cur.qualities,
                            cur.collections
                        ).content
                    } else cur.contentList
                    cur.copy(
                        isSyncingContent = false,
                        contentList = nextContent,
                        pendingContentBundle = mergedBundle
                    )
                }
                showToast(
                    if (remainingCount > 0) "Synced catalog changes to Firestore ($remainingCount pending kept queued)"
                    else "Synced all catalog & taxonomy changes to Firestore!"
                )
            } catch (e: Exception) {
                _uiState.update { it.copy(isSyncingContent = false) }
                showToast("Catalog sync failed: ${e.message}")
            }
        }
    }

    fun clearLastContentSyncSummary() {
        _uiState.update { it.copy(lastContentSyncSummary = null) }
    }

    fun syncContentLocalToGitHub(
        repoOverride: String? = null,
        patOverride: String? = null
    ) {
        syncContentLocalToTargets(
            syncGitHub = true,
            syncR2 = false,
            syncFirestore = false,
            repoOverride = repoOverride,
            patOverride = patOverride
        )
    }

    fun syncContentLocalToR2() {
        syncContentLocalToTargets(
            syncGitHub = false,
            syncR2 = true,
            syncFirestore = false
        )
    }

    private fun isAuthFailure(e: Throwable): Boolean {
        val msg = e.message?.lowercase().orEmpty()
        if (msg.contains("bad credentials") || msg.contains("personal access token") || msg.contains("github")) {
            return false
        }
        return msg.contains("authentication token") ||
            msg.contains("id token") ||
            msg.contains("unauthenticated") ||
            msg.contains("invalid or expired authentication")
    }

    private suspend fun getFirebaseIdToken(forceRefresh: Boolean): String {
        return runCatching {
            MovizNowFirebase.auth.currentUser?.getIdToken(forceRefresh)?.await()?.token.orEmpty()
        }.getOrDefault("")
    }

    private suspend fun <T> executeWithTokenRefresh(
        currentToken: String,
        block: suspend (String) -> T
    ): Pair<T, String> {
        return try {
            block(currentToken) to currentToken
        } catch (e: Exception) {
            if (!isAuthFailure(e)) throw e
            val refreshed = getFirebaseIdToken(forceRefresh = true)
            if (refreshed.isBlank()) throw e
            block(refreshed) to refreshed
        }
    }

    fun syncContentLocalToTargets(
        syncGitHub: Boolean,
        syncR2: Boolean,
        syncFirestore: Boolean,
        repoOverride: String? = null,
        patOverride: String? = null,
        forceFullFirestore: Boolean = false
    ) {
        if (!syncGitHub && !syncR2 && !syncFirestore) {
            showToast("Select at least one sync target")
            return
        }
        val st = _uiState.value
        if (st.isSyncingContent || st.isSyncingLocalGitHub || st.isSyncingLocalR2) {
            showToast("A content sync is already running...")
            return
        }

        val hasLocalContent = st.contentList.isNotEmpty()
        val hasLocalTaxonomy = st.genres.isNotEmpty() || st.languages.isNotEmpty() || st.qualities.isNotEmpty()
        val hasLocalCollections = st.collections.isNotEmpty()
        val hasPendingDeletes = st.pendingContentBundle.deletedContentIds.isNotEmpty() ||
            st.pendingContentBundle.deletedGenreIds.isNotEmpty() ||
            st.pendingContentBundle.deletedLanguageIds.isNotEmpty() ||
            st.pendingContentBundle.deletedQualityIds.isNotEmpty() ||
            st.pendingContentBundle.deletedCollectionIds.isNotEmpty()

        if (!hasLocalContent && !hasLocalTaxonomy && !hasLocalCollections && (!syncFirestore || !hasPendingDeletes)) {
            showToast("Local catalog is empty. Reload catalog before syncing.")
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncingContent = syncFirestore,
                    isSyncingLocalGitHub = syncGitHub,
                    isSyncingLocalR2 = syncR2,
                    lastContentSyncSummary = null
                )
            }

            val results = mutableListOf<String>()
            var anyFailed = false
            val snapshotContentList = st.contentList
            var committedFirestoreContent: List<ContentItem>? = null
            var didCommitFsContent = false
            var didCommitFsTaxonomy = false
            var didCommitFsCollections = false
            val snapshotBundle = st.pendingContentBundle

            // Distinguish null (use saved setting) from "" (explicitly cleared -> use server default)
            val resolvedRepo = if (repoOverride != null) {
                repoOverride.trim().takeIf { it.isNotBlank() }
            } else {
                st.appSettings.githubRepo.trim().takeIf { it.isNotBlank() }
            }
            val resolvedPat = if (patOverride != null) {
                patOverride.trim().takeIf { it.isNotBlank() }
            } else {
                st.appSettings.githubToken.trim().takeIf { it.isNotBlank() }
            }

            var idToken = if (syncGitHub || syncR2) {
                getFirebaseIdToken(forceRefresh = false).ifBlank {
                    getFirebaseIdToken(forceRefresh = true)
                }
            } else ""

            if ((syncGitHub || syncR2) && idToken.isBlank()) {
                val msg = "Authentication required. Please sign in again."
                _uiState.update {
                    it.copy(
                        isSyncingContent = false,
                        isSyncingLocalGitHub = false,
                        isSyncingLocalR2 = false,
                        lastContentSyncSummary = msg
                    )
                }
                showToast(msg)
                return@launch
            }

            // 1. Local -> GitHub
            if (syncGitHub) {
                try {
                    val (inspectRes, tokenAfterInspect) = executeWithTokenRefresh(idToken) { tok ->
                        ApiClient.inspectGitHubChunks(
                            repo = resolvedRepo,
                            pat = resolvedPat,
                            idToken = tok
                        ).getOrThrow()
                    }
                    idToken = tokenAfterInspect

                    val payload = withContext(Dispatchers.IO) {
                        CatalogSyncPayloadBuilder.build(
                            allContent = snapshotContentList,
                            genres = st.genres,
                            languages = st.languages,
                            qualities = st.qualities,
                            collections = st.collections,
                            remoteVersionJson = inspectRes.versionJson,
                            remoteExistingFiles = inspectRes.existingFiles,
                            includeContent = hasLocalContent,
                            includeTaxonomy = hasLocalTaxonomy,
                            includeCollections = hasLocalCollections
                        )
                    }

                    if (payload.fileCount == 0 && payload.deleteCount == 0) {
                        val reason = payload.skippedReasons.joinToString(", ").ifBlank { "no local data" }
                        results.add("GitHub: Skipped ($reason)")
                    } else {
                        val (syncRes, tokenAfterSync) = executeWithTokenRefresh(idToken) { tok ->
                            ApiClient.syncGitHubChunks(
                                repo = resolvedRepo,
                                pat = resolvedPat,
                                files = payload.files,
                                deletePaths = payload.deletePaths,
                                versionUpdates = payload.versionUpdates,
                                idToken = tok,
                                commitMessage = "chore(data): sync ${payload.fileCount} catalog file(s) from Android Admin"
                            ).getOrThrow()
                        }
                        idToken = tokenAfterSync

                        val shaNote = syncRes.commitSha?.take(7)?.let { " ($it)" }.orEmpty()
                        val delNote = if (syncRes.deletedPaths.isNotEmpty()) ", -${syncRes.deletedPaths.size} old" else ""
                        val skipNote = if (payload.skippedReasons.isNotEmpty()) " [Skipped: ${payload.skippedReasons.joinToString(", ")}]" else ""
                        results.add("GitHub: OK (${syncRes.syncedPaths.size} files$delNote)$shaNote$skipNote")
                    }
                } catch (e: Exception) {
                    anyFailed = true
                    results.add("GitHub: Failed (${e.message ?: "unknown error"})")
                } finally {
                    _uiState.update { it.copy(isSyncingLocalGitHub = false) }
                }
            }

            // 2. Local -> Cloudflare R2
            if (syncR2) {
                try {
                    val (inspectRes, tokenAfterInspect) = executeWithTokenRefresh(idToken) { tok ->
                        ApiClient.inspectR2Chunks(idToken = tok).getOrThrow()
                    }
                    idToken = tokenAfterInspect

                    val payload = withContext(Dispatchers.IO) {
                        CatalogSyncPayloadBuilder.build(
                            allContent = snapshotContentList,
                            genres = st.genres,
                            languages = st.languages,
                            qualities = st.qualities,
                            collections = st.collections,
                            remoteVersionJson = inspectRes.versionJson,
                            remoteExistingFiles = inspectRes.existingFiles,
                            includeContent = hasLocalContent,
                            includeTaxonomy = hasLocalTaxonomy,
                            includeCollections = hasLocalCollections
                        )
                    }

                    if (payload.fileCount == 0 && payload.deleteCount == 0) {
                        val reason = payload.skippedReasons.joinToString(", ").ifBlank { "no local data" }
                        results.add("R2: Skipped ($reason)")
                    } else {
                        val (syncRes, tokenAfterSync) = executeWithTokenRefresh(idToken) { tok ->
                            ApiClient.syncR2Chunks(
                                files = payload.files,
                                deletePaths = payload.deletePaths,
                                versionUpdates = payload.versionUpdates,
                                idToken = tok
                            ).getOrThrow()
                        }
                        idToken = tokenAfterSync

                        val delNote = if (syncRes.deletedPaths.isNotEmpty()) ", -${syncRes.deletedPaths.size} old" else ""
                        val skipNote = if (payload.skippedReasons.isNotEmpty()) " [Skipped: ${payload.skippedReasons.joinToString(", ")}]" else ""
                        results.add("R2: OK (${syncRes.syncedPaths.size} files$delNote)$skipNote")
                    }
                } catch (e: Exception) {
                    anyFailed = true
                    results.add("R2: Failed (${e.message ?: "unknown error"})")
                } finally {
                    _uiState.update { it.copy(isSyncingLocalR2 = false) }
                }
            }

            // 3. Local -> Firestore (LocalAdminCache is updated strictly inside commitPendingContentAndTaxonomyBatch)
            if (syncFirestore) {
                try {
                    val bundle = snapshotBundle
                    val wantContent = forceFullFirestore || !bundle.hasAny ||
                        bundle.contentUpdates.isNotEmpty() || bundle.deletedContentIds.isNotEmpty() || bundle.contentReordered
                    val wantTaxonomy = forceFullFirestore || !bundle.hasAny ||
                        bundle.genreUpdates.isNotEmpty() || bundle.deletedGenreIds.isNotEmpty() || bundle.genresReordered ||
                        bundle.languageUpdates.isNotEmpty() || bundle.deletedLanguageIds.isNotEmpty() || bundle.languagesReordered ||
                        bundle.qualityUpdates.isNotEmpty() || bundle.deletedQualityIds.isNotEmpty() || bundle.qualitiesReordered
                    val wantCols = forceFullFirestore || !bundle.hasAny ||
                        bundle.collectionUpdates.isNotEmpty() || bundle.deletedCollectionIds.isNotEmpty() || bundle.collectionsReordered

                    val hasDeletedTax = bundle.deletedGenreIds.isNotEmpty() ||
                        bundle.deletedLanguageIds.isNotEmpty() ||
                        bundle.deletedQualityIds.isNotEmpty()

                    val commitContent = wantContent && (snapshotContentList.isNotEmpty() || bundle.deletedContentIds.isNotEmpty())
                    val commitTaxonomy = wantTaxonomy && (hasLocalTaxonomy || hasDeletedTax)
                    val commitCols = wantCols && (hasLocalCollections || bundle.deletedCollectionIds.isNotEmpty())

                    val fsSkipped = mutableListOf<String>()
                    if (wantContent && !commitContent) fsSkipped.add("content")
                    if (wantTaxonomy && !commitTaxonomy) fsSkipped.add("metadata")
                    if (wantCols && !commitCols) fsSkipped.add("collections")

                    if (!commitContent && !commitTaxonomy && !commitCols) {
                        val reason = fsSkipped.joinToString(", ").ifBlank { "no local data" }
                        results.add("Firestore: Skipped ($reason local empty)")
                    } else {
                        val finalContent = repo.commitPendingContentAndTaxonomyBatch(
                            allContent = snapshotContentList,
                            genres = st.genres,
                            languages = st.languages,
                            qualities = st.qualities,
                            collections = st.collections,
                            commitContent = commitContent,
                            commitTaxonomy = commitTaxonomy,
                            commitCollections = commitCols,
                            deletedGenreIds = bundle.deletedGenreIds,
                            deletedLanguageIds = bundle.deletedLanguageIds,
                            deletedQualityIds = bundle.deletedQualityIds
                        )
                        committedFirestoreContent = finalContent
                        didCommitFsContent = commitContent
                        didCommitFsTaxonomy = commitTaxonomy
                        didCommitFsCollections = commitCols
                        if (fsSkipped.isEmpty()) {
                            results.add("Firestore: OK")
                        } else {
                            results.add("Firestore: OK [Skipped: ${fsSkipped.joinToString(", ")} local empty]")
                        }
                    }
                } catch (e: Exception) {
                    anyFailed = true
                    results.add("Firestore: Failed (${e.message ?: "unknown error"})")
                } finally {
                    _uiState.update { it.copy(isSyncingContent = false) }
                }
            }

            val fsContent = committedFirestoreContent
            var finalMergedBundle: LocalAdminCache.PendingContentBundle? = null
            _uiState.update { cur ->
                val mergedBundle = if (didCommitFsContent || didCommitFsTaxonomy || didCommitFsCollections) {
                    reconcileCommittedBundle(
                        current = cur.pendingContentBundle,
                        committed = snapshotBundle,
                        didCommitContent = didCommitFsContent,
                        didCommitTaxonomy = didCommitFsTaxonomy,
                        didCommitCollections = didCommitFsCollections
                    )
                } else {
                    cur.pendingContentBundle
                }
                finalMergedBundle = mergedBundle
                val nextContent = if (didCommitFsContent && fsContent != null) {
                    applyPendingBundleOverlay(
                        mergedBundle,
                        fsContent,
                        cur.genres,
                        cur.languages,
                        cur.qualities,
                        cur.collections
                    ).content
                } else {
                    cur.contentList
                }
                val pendingNote = if (mergedBundle.hasAny) " • Pending Firestore edits kept queued" else ""
                val summary = results.joinToString(" | ") + pendingNote
                cur.copy(
                    isSyncingContent = false,
                    isSyncingLocalGitHub = false,
                    isSyncingLocalR2 = false,
                    contentList = nextContent,
                    pendingContentBundle = mergedBundle,
                    lastContentSyncSummary = summary
                )
            }
            if ((didCommitFsContent || didCommitFsTaxonomy || didCommitFsCollections) && finalMergedBundle != null) {
                LocalAdminCache.savePendingContentBundle(finalMergedBundle!!)
            }
            val finalSummary = _uiState.value.lastContentSyncSummary.orEmpty()
            showToast(if (anyFailed) "Sync finished with errors: $finalSummary" else finalSummary)
        }
    }

    // ==================== PARITY TARGET COMPARE / PULL / PUSH / FORCE / SMART SYNC ====================

    private fun canSyncFirestoreSettings(): Boolean {
        val admin = _uiState.value.currentAdmin ?: return false
        val role = admin.role.trim().lowercase(Locale.US)
        return role == "admin" || role == "owner" || MovizNowFirebase.isOwnerEmail(admin.email)
    }

    private fun resolveGitHubTargetParams(
        repoOverride: String?,
        patOverride: String?
    ): Pair<String?, String?> {
        val st = _uiState.value
        val resolvedRepo = if (repoOverride != null) {
            repoOverride.trim().takeIf { it.isNotBlank() }
        } else {
            st.appSettings.githubRepo.trim().takeIf { it.isNotBlank() }
        }
        val resolvedPat = if (patOverride != null) {
            patOverride.trim().takeIf { it.isNotBlank() }
        } else {
            st.appSettings.githubToken.trim().takeIf { it.isNotBlank() }
        }
        return resolvedRepo to resolvedPat
    }

    private fun updateTargetSyncState(
        target: SyncTargetType,
        transform: (TargetCatalogSyncState) -> TargetCatalogSyncState
    ) {
        _uiState.update { st ->
            val current = st.targetSyncStates[target] ?: TargetCatalogSyncState()
            val nextMap = st.targetSyncStates.toMutableMap()
            nextMap[target] = transform(current)
            st.copy(targetSyncStates = nextMap)
        }
    }

    fun clearTargetSyncBanners(target: SyncTargetType) {
        updateTargetSyncState(target) {
            it.copy(inspectError = null, lastPullSummary = null, lastSyncSummary = null)
        }
    }

    fun toggleIncludeFirestoreSettingsSync(enabled: Boolean) {
        LocalAdminCache.includeFirestoreSettingsSync = enabled
        _uiState.update { it.copy(includeFirestoreSettingsSync = enabled) }
        if (enabled) {
            val fsState = _uiState.value.targetSyncStates[SyncTargetType.FIRESTORE]
            if (fsState?.hasInspected == true && fsState.diffItems.none { it.category == LocalSyncCategory.SETTINGS }) {
                inspectTargetCatalog(SyncTargetType.FIRESTORE)
            }
        }
    }

    fun updateLocalPlayStoreField(
        playVersion: String? = null,
        playBuildRaw: String? = null,
        playWhatsNew: String? = null,
        markWhatsNewEdited: Boolean = false,
        resetWhatsNew: Boolean = false,
        seedTarget: SyncTargetType? = null
    ) {
        val curState = _uiState.value
        val remoteSeed = seedTarget?.let { t ->
            CatalogSyncEngine.extractPlayStoreFromVersionJson(curState.targetSyncStates[t]?.remoteVersionJson)
        } ?: CatalogSyncEngine.extractPlayStoreFromVersionJson(
            curState.targetSyncStates[SyncTargetType.R2]?.remoteVersionJson
        ) ?: CatalogSyncEngine.extractPlayStoreFromVersionJson(
            curState.targetSyncStates[SyncTargetType.GITHUB]?.remoteVersionJson
        )

        val nextPlayStore = CatalogSyncEngine.applyPlayStoreFieldChange(
            currentLocal = curState.localPlayStoreState,
            remoteSeed = remoteSeed,
            playVersion = playVersion,
            playBuildRaw = playBuildRaw,
            playWhatsNew = playWhatsNew,
            markWhatsNewEdited = markWhatsNewEdited,
            resetWhatsNew = resetWhatsNew
        )
        LocalAdminCache.saveLocalPlayStoreState(nextPlayStore)

        val savedDigestsByTarget = listOf(SyncTargetType.R2, SyncTargetType.GITHUB).associateWith { target ->
            LocalAdminCache.loadTargetSyncedDigests(target)
        }

        _uiState.update { st ->
            val updatedTargets = st.targetSyncStates.toMutableMap()
            listOf(SyncTargetType.R2, SyncTargetType.GITHUB).forEach { target ->
                val tState = updatedTargets[target] ?: return@forEach
                if (!tState.hasInspected) return@forEach
                val savedDigests = savedDigestsByTarget[target].orEmpty()
                val nextDiffItem = CatalogSyncEngine.evaluatePlayStoreVsRemote(
                    localPlayStore = nextPlayStore,
                    versionJson = tState.remoteVersionJson,
                    savedPlayStoreSync = savedDigests[CatalogSyncEngine.PLAYSTORE_DIFF_KEY]
                )
                val nextDiffs = tState.diffItems.toMutableList()
                val existingIdx = nextDiffs.indexOfFirst { it.category == LocalSyncCategory.PLAYSTORE }
                if (existingIdx >= 0) {
                    nextDiffs[existingIdx] = nextDiffItem
                } else {
                    nextDiffs.add(0, nextDiffItem)
                }
                updatedTargets[target] = tState.copy(diffItems = nextDiffs)
            }
            st.copy(
                localPlayStoreState = nextPlayStore,
                targetSyncStates = updatedTargets
            )
        }
    }

    fun syncSinglePlayStoreAction(
        target: SyncTargetType,
        isPush: Boolean,
        repoOverride: String? = null,
        patOverride: String? = null
    ) {
        if (target == SyncTargetType.FIRESTORE) return
        val existingState = _uiState.value.targetSyncStates[target]
        if (existingState?.isBusy == true) {
            showToast("${target.shortName} sync already in progress...")
            return
        }
        viewModelScope.launch {
            try {
                updateTargetSyncState(target) {
                    it.copy(
                        isPulling = !isPush,
                        isPushing = isPush,
                        inspectError = null,
                        lastPullSummary = if (!isPush) null else it.lastPullSummary,
                        lastSyncSummary = if (isPush) null else it.lastSyncSummary
                    )
                }
                var idToken = getFirebaseIdToken(forceRefresh = false).ifBlank {
                    getFirebaseIdToken(forceRefresh = true)
                }
                if (idToken.isBlank()) throw Exception("Authentication required. Please sign in again.")
                val (resolvedRepo, resolvedPat) = resolveGitHubTargetParams(repoOverride, patOverride)

                if (isPush) {
                    val ps = _uiState.value.localPlayStoreState
                    if (!CatalogSyncEngine.isValidPlayStoreForPush(ps) || ps == null) {
                        throw Exception("Enter both Play Store version and build number before pushing.")
                    }
                    val playPayload = JSONObject().apply {
                        put("playVersion", ps.playVersion.trim())
                        put("playBuild", ps.playBuild!!)
                        if (ps.whatsNewEdited && ps.playWhatsNew.trim().isNotBlank()) {
                            put("playWhatsNew", ps.playWhatsNew.trim())
                            put("updateWhatsNew", true)
                        }
                    }
                    val versionUpdates = JSONObject().put("playStore", playPayload)
                    val (syncRes, _) = executeWithTokenRefresh(idToken) { tok ->
                        if (target == SyncTargetType.GITHUB) {
                            ApiClient.syncGitHubChunks(
                                repo = resolvedRepo,
                                pat = resolvedPat,
                                files = JSONArray(),
                                deletePaths = JSONArray(),
                                versionUpdates = versionUpdates,
                                idToken = tok,
                                commitMessage = "chore(playstore): update Play Store version in version.json"
                            ).getOrThrow()
                        } else {
                            ApiClient.syncR2Chunks(
                                files = JSONArray(),
                                deletePaths = JSONArray(),
                                versionUpdates = versionUpdates,
                                idToken = tok
                            ).getOrThrow()
                        }
                    }
                    withContext(Dispatchers.IO) {
                        val savedDigests = LocalAdminCache.loadTargetSyncedDigests(target)
                        savedDigests[CatalogSyncEngine.PLAYSTORE_DIFF_KEY] =
                            CatalogSyncEngine.buildSavedPlayStoreSyncRecord(ps)
                        LocalAdminCache.saveTargetSyncedDigests(target, savedDigests)
                    }
                    updateTargetSyncState(target) {
                        it.copy(
                            isPushing = false,
                            lastSyncSummary = "Updated Play Store version on ${target.shortName} (v${ps.playVersion.trim()} • ${ps.playBuild}).",
                            lastCommitSha = syncRes.commitSha ?: it.lastCommitSha
                        )
                    }
                    showToast("${target.shortName}: Play Store version updated")
                } else {
                    val (pullRes, _) = executeWithTokenRefresh(idToken) { tok ->
                        if (target == SyncTargetType.GITHUB) {
                            ApiClient.pullGitHubChunks(
                                repo = resolvedRepo,
                                pat = resolvedPat,
                                paths = emptyList(),
                                includeVersion = true,
                                idToken = tok
                            ).getOrThrow()
                        } else {
                            ApiClient.pullR2Chunks(
                                paths = emptyList(),
                                includeVersion = true,
                                idToken = tok
                            ).getOrThrow()
                        }
                    }
                    val vJson = pullRes.versionJson ?: existingState?.remoteVersionJson ?: JSONObject()
                    val remotePs = CatalogSyncEngine.extractPlayStoreFromVersionJson(vJson)
                        ?: throw Exception("No Play Store version found in ${target.shortName} version.json.")
                    val cleanPulled = remotePs.copy(whatsNewEdited = false)
                    withContext(Dispatchers.IO) {
                        LocalAdminCache.saveLocalPlayStoreState(cleanPulled)
                        val savedDigests = LocalAdminCache.loadTargetSyncedDigests(target)
                        savedDigests[CatalogSyncEngine.PLAYSTORE_DIFF_KEY] =
                            CatalogSyncEngine.buildSavedPlayStoreSyncRecord(cleanPulled)
                        LocalAdminCache.saveTargetSyncedDigests(target, savedDigests)
                    }
                    _uiState.update { it.copy(localPlayStoreState = cleanPulled) }
                    updateTargetSyncState(target) {
                        it.copy(
                            isPulling = false,
                            lastPullSummary = "Pulled Play Store version from ${target.shortName} (${CatalogSyncEngine.formatPlayStoreSummary(cleanPulled)})."
                        )
                    }
                    showToast("${target.shortName}: Play Store version pulled")
                }

                inspectTargetInternal(target, repoOverride, patOverride, preserveBanners = true)
            } catch (e: Exception) {
                val msg = e.message ?: "Play Store ${if (isPush) "update" else "pull"} failed"
                updateTargetSyncState(target) {
                    it.copy(isPulling = false, isPushing = false, inspectError = msg)
                }
                showToast(msg)
            }
        }
    }

    private fun buildCurrentLocalSnapshots(st: AdminUiState): LocalCatalogSnapshots {
        return CatalogSyncEngine.buildLocalCatalogSnapshots(
            allContent = st.contentList,
            genres = st.genres,
            languages = st.languages,
            qualities = st.qualities,
            collections = st.collections,
            appSettings = st.appSettings,
            rawSettingsData = st.rawSettingsData,
            pendingBundle = st.pendingContentBundle,
            localMetaVersions = LocalAdminCache.loadChunkMetaVersions(),
            syncedFirestoreChunkSignatures = LocalAdminCache.loadSyncedFirestoreChunkSignatures(),
            allUserReviews = st.allUserReviews,
            localPlayStore = st.localPlayStoreState,
            pendingSettingsUpdates = LocalAdminCache.pendingSettingsUpdates,
            cachedRawChunks = LocalAdminCache.loadCatalogChunks(),
            cachedR2ReviewsJson = LocalAdminCache.loadR2UserReviewsCache()
        )
    }

    private suspend fun inspectTargetInternal(
        target: SyncTargetType,
        repoOverride: String?,
        patOverride: String?,
        preserveBanners: Boolean = false
    ): TargetCatalogSyncState {
        val st = _uiState.value
        updateTargetSyncState(target) { cur ->
            cur.copy(
                isInspecting = true,
                inspectError = null,
                lastPullSummary = if (preserveBanners) cur.lastPullSummary else null,
                lastSyncSummary = if (preserveBanners) cur.lastSyncSummary else null
            )
        }

        return try {
            val snapshots = withContext(Dispatchers.IO) { buildCurrentLocalSnapshots(st) }
            val savedDigests = withContext(Dispatchers.IO) { LocalAdminCache.loadTargetSyncedDigests(target) }

            when (target) {
                SyncTargetType.GITHUB, SyncTargetType.R2 -> {
                    var idToken = getFirebaseIdToken(forceRefresh = false).ifBlank {
                        getFirebaseIdToken(forceRefresh = true)
                    }
                    if (idToken.isBlank()) {
                        throw Exception("Authentication required. Please sign in again.")
                    }
                    val (resolvedRepo, resolvedPat) = resolveGitHubTargetParams(repoOverride, patOverride)
                    val (inspectRes, tok1) = executeWithTokenRefresh(idToken) { tok ->
                        if (target == SyncTargetType.GITHUB) {
                            ApiClient.inspectGitHubChunks(resolvedRepo, resolvedPat, tok).getOrThrow()
                        } else {
                            ApiClient.inspectR2Chunks(tok).getOrThrow()
                        }
                    }
                    idToken = tok1

                    var evalRes = withContext(Dispatchers.IO) {
                        CatalogSyncEngine.evaluateLocalTargetCatalogDiff(
                            snapshots = snapshots,
                            savedDigests = savedDigests,
                            versionJson = inspectRes.versionJson,
                            existingFiles = inspectRes.existingFiles,
                            settingsFileExists = inspectRes.settingsFileExists
                        )
                    }

                    if (evalRes.pathsToVerify.isNotEmpty()) {
                        val verifiedDigests = linkedMapOf<String, RemoteTargetDigestEntry>()
                        for (batch in evalRes.pathsToVerify.chunked(100)) {
                            val (batchDigests, tokNext) = executeWithTokenRefresh(idToken) { tok ->
                                if (target == SyncTargetType.GITHUB) {
                                    ApiClient.inspectGitHubChunkDigests(resolvedRepo, resolvedPat, batch, tok).getOrThrow()
                                } else {
                                    ApiClient.inspectR2ChunkDigests(batch, tok).getOrThrow()
                                }
                            }
                            idToken = tokNext
                            verifiedDigests.putAll(batchDigests)
                        }
                        if (verifiedDigests.isNotEmpty()) {
                            evalRes = withContext(Dispatchers.IO) {
                                CatalogSyncEngine.evaluateLocalTargetCatalogDiff(
                                    snapshots = snapshots,
                                    savedDigests = savedDigests,
                                    versionJson = inspectRes.versionJson,
                                    existingFiles = inspectRes.existingFiles,
                                    settingsFileExists = inspectRes.settingsFileExists,
                                    remoteDigests = verifiedDigests
                                )
                            }
                        }
                    }

                    if (evalRes.digestsToPersist.isNotEmpty()) {
                        withContext(Dispatchers.IO) {
                            val merged = LocalAdminCache.loadTargetSyncedDigests(target)
                            merged.putAll(evalRes.digestsToPersist)
                            LocalAdminCache.saveTargetSyncedDigests(target, merged)
                        }
                    }

                    val existingCur = _uiState.value.targetSyncStates[target] ?: TargetCatalogSyncState()
                    val resultState = existingCur.copy(
                        isInspecting = false,
                        hasInspected = true,
                        targetLabel = inspectRes.targetLabel,
                        diffItems = evalRes.items,
                        remoteVersionJson = inspectRes.versionJson,
                        inspectError = null
                    )
                    updateTargetSyncState(target) { resultState }
                    resultState
                }

                SyncTargetType.FIRESTORE -> {
                    val includeSettings = canSyncFirestoreSettings() && st.includeFirestoreSettingsSync
                    val remoteVersions = repo.fetchFirestoreChunkMetaServer()
                    var evalRes = withContext(Dispatchers.IO) {
                        CatalogSyncEngine.evaluateLocalFirestoreDiff(
                            snapshots = snapshots,
                            savedDigests = savedDigests,
                            remoteVersions = remoteVersions,
                            includeSettings = includeSettings
                        )
                    }
                    if (evalRes.keysNeedingRemoteVerify.isNotEmpty()) {
                        val verified = repo.fetchFirestoreDigestsForKeys(evalRes.keysNeedingRemoteVerify, remoteVersions)
                        if (verified.isNotEmpty()) {
                            evalRes = withContext(Dispatchers.IO) {
                                CatalogSyncEngine.evaluateLocalFirestoreDiff(
                                    snapshots = snapshots,
                                    savedDigests = savedDigests,
                                    remoteVersions = remoteVersions,
                                    includeSettings = includeSettings,
                                    remoteDigests = verified
                                )
                            }
                        }
                    }
                    if (evalRes.digestsToPersist.isNotEmpty()) {
                        withContext(Dispatchers.IO) {
                            val merged = LocalAdminCache.loadTargetSyncedDigests(SyncTargetType.FIRESTORE)
                            merged.putAll(evalRes.digestsToPersist)
                            LocalAdminCache.saveTargetSyncedDigests(SyncTargetType.FIRESTORE, merged)
                        }
                    }

                    val existingCur = _uiState.value.targetSyncStates[target] ?: TargetCatalogSyncState()
                    val resultState = existingCur.copy(
                        isInspecting = false,
                        hasInspected = true,
                        targetLabel = "Firestore (moviznow-app)",
                        diffItems = evalRes.items,
                        remoteFirestoreVersions = remoteVersions,
                        inspectError = null
                    )
                    updateTargetSyncState(target) { resultState }
                    resultState
                }
            }
        } catch (e: Exception) {
            val errMsg = e.message ?: "Failed to compare ${target.displayName}"
            val existingCur = _uiState.value.targetSyncStates[target] ?: TargetCatalogSyncState()
            val errState = existingCur.copy(isInspecting = false, inspectError = errMsg)
            updateTargetSyncState(target) { errState }
            errState
        }
    }

    fun inspectTargetCatalog(
        target: SyncTargetType,
        repoOverride: String? = null,
        patOverride: String? = null
    ) {
        val cur = _uiState.value.targetSyncStates[target]
        if (cur?.isBusy == true) return
        viewModelScope.launch {
            inspectTargetInternal(target, repoOverride, patOverride, preserveBanners = false)
        }
    }

    fun runTargetCatalogAction(
        target: SyncTargetType,
        mode: CatalogSyncMode,
        repoOverride: String? = null,
        patOverride: String? = null
    ) {
        val existingState = _uiState.value.targetSyncStates[target]
        if (existingState?.isBusy == true) {
            showToast("${target.shortName} sync already in progress...")
            return
        }

        viewModelScope.launch {
            try {
                // Ensure fresh diff exists before running action
                val inspectedState = if (existingState == null || !existingState.hasInspected) {
                    inspectTargetInternal(target, repoOverride, patOverride, preserveBanners = false)
                } else {
                    existingState
                }
                if (!inspectedState.inspectError.isNullOrBlank() && inspectedState.diffItems.isEmpty()) {
                    return@launch
                }

                val stNow = _uiState.value
                val allowSettings = canSyncFirestoreSettings() && stNow.includeFirestoreSettingsSync
                val visibleDiffs = if (target == SyncTargetType.FIRESTORE && !allowSettings) {
                    inspectedState.diffItems.filter { it.category != LocalSyncCategory.SETTINGS }
                } else {
                    inspectedState.diffItems
                }

                val pullItems: List<LocalRemoteDiffItem>
                val pushSyncItems: List<LocalRemoteDiffItem>
                val pushRemoveItems: List<LocalRemoteDiffItem>

                when (mode) {
                    CatalogSyncMode.PULL_ONLY -> {
                        pullItems = CatalogSyncEngine.getPullableDiffItems(visibleDiffs, forceAll = false)
                        pushSyncItems = emptyList()
                        pushRemoveItems = emptyList()
                    }
                    CatalogSyncMode.FORCE_PULL -> {
                        pullItems = CatalogSyncEngine.getPullableDiffItems(visibleDiffs, forceAll = true)
                        pushSyncItems = emptyList()
                        pushRemoveItems = emptyList()
                    }
                    CatalogSyncMode.PUSH_ONLY -> {
                        pullItems = emptyList()
                        val split = CatalogSyncEngine.getPushableDiffItems(visibleDiffs, forceAll = false)
                        pushSyncItems = split.itemsToSync
                        pushRemoveItems = split.itemsToRemove
                    }
                    CatalogSyncMode.FORCE_PUSH -> {
                        pullItems = emptyList()
                        val split = CatalogSyncEngine.getPushableDiffItems(visibleDiffs, forceAll = true)
                        pushSyncItems = split.itemsToSync
                        pushRemoveItems = split.itemsToRemove
                    }
                    CatalogSyncMode.SMART_SYNC -> {
                        val plan = CatalogSyncEngine.getBidirectionalSyncPlan(visibleDiffs)
                        pullItems = plan.itemsToPull
                        pushSyncItems = plan.itemsToPush
                        pushRemoveItems = plan.itemsToRemove
                    }
                }

                if (pullItems.isEmpty() && pushSyncItems.isEmpty() && pushRemoveItems.isEmpty()) {
                    showToast("Nothing to ${mode.name.lowercase().replace('_', ' ')} for ${target.shortName}")
                    return@launch
                }

                var pulledCount = 0
                var pushedCount = 0
                var deletedCount = 0
                var commitShaResult: String? = null
                var batchesResult: Int? = null
                var idIndexUpdated: Boolean? = null

                // ---------------- PHASE A: PULL ----------------
                if (pullItems.isNotEmpty()) {
                    updateTargetSyncState(target) {
                        it.copy(isPulling = true, inspectError = null, lastPullSummary = null, lastSyncSummary = null)
                    }
                    when (target) {
                        SyncTargetType.GITHUB, SyncTargetType.R2 -> {
                            var idToken = getFirebaseIdToken(forceRefresh = false).ifBlank {
                                getFirebaseIdToken(forceRefresh = true)
                            }
                            if (idToken.isBlank()) throw Exception("Authentication required. Please sign in again.")
                            val (resolvedRepo, resolvedPat) = resolveGitHubTargetParams(repoOverride, patOverride)
                            val playStorePullItem = pullItems.firstOrNull { it.category == LocalSyncCategory.PLAYSTORE }
                            val filePullItems = pullItems.filter { it.category != LocalSyncCategory.PLAYSTORE }
                            val allPaths = filePullItems.map { it.filePath }.distinct()
                            val pulledChunksMap = linkedMapOf<String, JSONObject>()
                            val pulledDigestsMap = linkedMapOf<String, RemoteTargetDigestEntry>()
                            var latestVersionJson = inspectedState.remoteVersionJson

                            if (allPaths.isNotEmpty()) {
                                val batches = allPaths.chunked(20)
                                for ((idx, batch) in batches.withIndex()) {
                                    val (pullRes, tokNext) = executeWithTokenRefresh(idToken) { tok ->
                                        if (target == SyncTargetType.GITHUB) {
                                            ApiClient.pullGitHubChunks(resolvedRepo, resolvedPat, batch, idx == 0, tok).getOrThrow()
                                        } else {
                                            ApiClient.pullR2Chunks(batch, idx == 0, tok).getOrThrow()
                                        }
                                    }
                                    idToken = tokNext
                                    pulledChunksMap.putAll(pullRes.chunks)
                                    pulledDigestsMap.putAll(pullRes.digests)
                                    if (pullRes.versionJson != null) {
                                        latestVersionJson = pullRes.versionJson
                                    }
                                }
                            } else if (playStorePullItem != null) {
                                val (pullRes, tokNext) = executeWithTokenRefresh(idToken) { tok ->
                                    if (target == SyncTargetType.GITHUB) {
                                        ApiClient.pullGitHubChunks(resolvedRepo, resolvedPat, emptyList(), true, tok).getOrThrow()
                                    } else {
                                        ApiClient.pullR2Chunks(emptyList(), true, tok).getOrThrow()
                                    }
                                }
                                idToken = tokNext
                                if (pullRes.versionJson != null) {
                                    latestVersionJson = pullRes.versionJson
                                }
                            }

                            var appliedCount = 0
                            if (filePullItems.isNotEmpty()) {
                                val diffByPath = filePullItems.associateBy { it.filePath }
                                appliedCount += applyPulledTargetChunksToLocal(
                                    target = target,
                                    isForcePull = (mode == CatalogSyncMode.FORCE_PULL),
                                    pulledByPath = pulledChunksMap,
                                    diffByPath = diffByPath,
                                    serverDigests = pulledDigestsMap,
                                    remoteVersionJsonFallback = latestVersionJson,
                                    clearFirestorePending = false
                                )
                            }

                            if (playStorePullItem != null) {
                                val remotePs = CatalogSyncEngine.extractPlayStoreFromVersionJson(latestVersionJson)
                                if (remotePs != null) {
                                    val cleanPulled = remotePs.copy(whatsNewEdited = false)
                                    withContext(Dispatchers.IO) {
                                        LocalAdminCache.saveLocalPlayStoreState(cleanPulled)
                                        val savedDigests = LocalAdminCache.loadTargetSyncedDigests(target)
                                        savedDigests[CatalogSyncEngine.PLAYSTORE_DIFF_KEY] =
                                            CatalogSyncEngine.buildSavedPlayStoreSyncRecord(cleanPulled)
                                        LocalAdminCache.saveTargetSyncedDigests(target, savedDigests)
                                    }
                                    _uiState.update { it.copy(localPlayStoreState = cleanPulled) }
                                    appliedCount++
                                }
                            }
                            pulledCount = appliedCount
                        }

                        SyncTargetType.FIRESTORE -> {
                            val pullRes = repo.pullFirestoreDiffItems(
                                itemsToPull = pullItems,
                                remoteVersions = inspectedState.remoteFirestoreVersions,
                                existingRawSettings = _uiState.value.rawSettingsData
                            )
                            pulledCount = applyPulledFirestoreResultToLocal(
                                pullRes = pullRes,
                                isForcePull = (mode == CatalogSyncMode.FORCE_PULL),
                                diffByKey = pullItems.associateBy { it.key }
                            )
                        }
                    }
                    updateTargetSyncState(target) {
                        it.copy(
                            isPulling = false,
                            lastPullSummary = if (pulledCount > 0) {
                                "Pulled $pulledCount item(s) from ${target.shortName} into local cache."
                            } else null
                        )
                    }
                }

                // ---------------- PHASE B: PUSH / DELETE REMOTE ----------------
                if (pushSyncItems.isNotEmpty() || pushRemoveItems.isNotEmpty()) {
                    val freshState = _uiState.value
                    val freshSnapshots = withContext(Dispatchers.IO) { buildCurrentLocalSnapshots(freshState) }
                    if (pushSyncItems.any { it.category == LocalSyncCategory.PLAYSTORE } &&
                        !CatalogSyncEngine.isValidPlayStoreForPush(freshSnapshots.playStore)
                    ) {
                        throw Exception("Please enter both a Play Store Version and a positive Build number before pushing.")
                    }
                    val validPushSync = pushSyncItems.filter { item ->
                        when (item.category) {
                            LocalSyncCategory.CONTENT -> freshSnapshots.contentChunks.containsKey(item.key)
                            LocalSyncCategory.METADATA -> freshSnapshots.metadata.hasData
                            LocalSyncCategory.COLLECTIONS -> freshSnapshots.collections.hasData
                            LocalSyncCategory.SETTINGS -> freshSnapshots.settings.hasData
                            LocalSyncCategory.REVIEWS -> freshSnapshots.reviews.hasData
                            LocalSyncCategory.PLAYSTORE -> CatalogSyncEngine.isValidPlayStoreForPush(freshSnapshots.playStore)
                        }
                    }

                    if (validPushSync.isNotEmpty() || pushRemoveItems.isNotEmpty()) {
                        updateTargetSyncState(target) {
                            it.copy(isPushing = true, inspectError = null)
                        }
                        when (target) {
                            SyncTargetType.GITHUB, SyncTargetType.R2 -> {
                                var idToken = getFirebaseIdToken(forceRefresh = false).ifBlank {
                                    getFirebaseIdToken(forceRefresh = true)
                                }
                                if (idToken.isBlank()) throw Exception("Authentication required. Please sign in again.")
                                val (resolvedRepo, resolvedPat) = resolveGitHubTargetParams(repoOverride, patOverride)
                                val uploadPayload = withContext(Dispatchers.IO) {
                                    CatalogSyncEngine.buildSelectiveUploadPayload(
                                        snapshots = freshSnapshots,
                                        itemsToSync = validPushSync,
                                        itemsToRemove = pushRemoveItems,
                                        remoteVersionJson = inspectedState.remoteVersionJson
                                    )
                                }
                                val hasPlayStoreUpdate = uploadPayload.versionUpdates.has("playStore")
                                if (uploadPayload.fileCount > 0 || uploadPayload.deleteCount > 0 || hasPlayStoreUpdate) {
                                    val commitMsg = if (uploadPayload.fileCount == 0 && uploadPayload.deleteCount == 0 && hasPlayStoreUpdate) {
                                        "chore(playstore): update Play Store version in version.json"
                                    } else {
                                        "chore(data): sync ${uploadPayload.fileCount} catalog file(s) from Android Admin"
                                    }
                                    val (syncRes, _) = executeWithTokenRefresh(idToken) { tok ->
                                        if (target == SyncTargetType.GITHUB) {
                                            ApiClient.syncGitHubChunks(
                                                repo = resolvedRepo,
                                                pat = resolvedPat,
                                                files = uploadPayload.files,
                                                deletePaths = uploadPayload.deletePaths,
                                                versionUpdates = uploadPayload.versionUpdates,
                                                idToken = tok,
                                                commitMessage = commitMsg
                                            ).getOrThrow()
                                        } else {
                                            ApiClient.syncR2Chunks(
                                                files = uploadPayload.files,
                                                deletePaths = uploadPayload.deletePaths,
                                                versionUpdates = uploadPayload.versionUpdates,
                                                idToken = tok
                                            ).getOrThrow()
                                        }
                                    }
                                    pushedCount = syncRes.syncedPaths.size + (if (hasPlayStoreUpdate) 1 else 0)
                                    deletedCount = syncRes.deletedPaths.size
                                    commitShaResult = syncRes.commitSha
                                    batchesResult = syncRes.batches
                                    idIndexUpdated = syncRes.idIndexUpdated

                                    withContext(Dispatchers.IO) {
                                        val savedDigests = LocalAdminCache.loadTargetSyncedDigests(target)
                                        uploadPayload.stagedDigestsByKey.forEach { (k, dig) ->
                                            val rVer = uploadPayload.stagedRemoteVersionsByKey[k].orEmpty()
                                            savedDigests[k] = SavedRemoteSyncRecord(digest = dig, remoteVersion = rVer)
                                        }
                                        if (hasPlayStoreUpdate) {
                                            freshSnapshots.playStore?.let { ps ->
                                                savedDigests[CatalogSyncEngine.PLAYSTORE_DIFF_KEY] =
                                                    CatalogSyncEngine.buildSavedPlayStoreSyncRecord(ps)
                                            }
                                        }
                                        pushRemoveItems.forEach { rem -> savedDigests.remove(rem.key) }
                                        LocalAdminCache.saveTargetSyncedDigests(target, savedDigests)

                                        val localMeta = LocalAdminCache.loadChunkMetaVersions()
                                        uploadPayload.stagedLocalVersionsByKey.forEach { (k, ver) ->
                                            when {
                                                k.startsWith("movie_chunk_") || k.startsWith("series_chunk_") -> {
                                                    val cnt = freshSnapshots.contentChunks[k]?.count ?: 0
                                                    localMeta[k] = mapOf("updatedAt" to ver, "count" to cnt)
                                                }
                                                k == "collections" -> {
                                                    localMeta[k] = mapOf(
                                                        "updatedAt" to ver,
                                                        "latestChunkId" to freshSnapshots.collections.latestChunkId,
                                                        "count" to freshSnapshots.collections.count
                                                    )
                                                }
                                                k == "userReviews" -> {
                                                    localMeta[k] = mapOf(
                                                        "updatedAt" to ver,
                                                        "count" to freshSnapshots.reviews.count
                                                    )
                                                }
                                                else -> {
                                                    localMeta[k] = mapOf("updatedAt" to ver)
                                                }
                                            }
                                        }
                                        pushRemoveItems.forEach { rem -> localMeta.remove(rem.key) }
                                        LocalAdminCache.saveChunkMetaVersions(localMeta)
                                        uploadPayload.stagedLocalVersionsByKey["settings"]?.let { settingsVer ->
                                            val curRaw = _uiState.value.rawSettingsData.toMutableMap()
                                            curRaw["updatedAt"] = settingsVer
                                            LocalAdminCache.saveAppSettingsRaw(curRaw)
                                            LocalAdminCache.pendingSettingsUpdates = false
                                            _uiState.update { stCur -> stCur.copy(rawSettingsData = curRaw) }
                                        }
                                    }
                                }
                            }

                            SyncTargetType.FIRESTORE -> {
                                val fsRes = repo.pushFirestoreSelectiveDiffItems(
                                    snapshots = freshSnapshots,
                                    itemsToSync = validPushSync,
                                    itemsToRemove = pushRemoveItems,
                                    remoteVersions = inspectedState.remoteFirestoreVersions,
                                    includeSettings = canSyncFirestoreSettings() && _uiState.value.includeFirestoreSettingsSync
                                )
                                pushedCount = fsRes.pushedCount
                                deletedCount = fsRes.deletedCount

                                withContext(Dispatchers.IO) {
                                    // Update local cached chunks & chunk_meta & synced signatures & digests
                                    val cachedChunks = LocalAdminCache.loadCatalogChunks()
                                    val syncedSigs = LocalAdminCache.loadSyncedFirestoreChunkSignatures()
                                    validPushSync.filter { it.category == LocalSyncCategory.CONTENT }.forEach { item ->
                                        freshSnapshots.contentChunks[item.key]?.let { snap ->
                                            cachedChunks[item.key] = snap.itemsMap.toMutableMap()
                                            syncedSigs[item.key] = snap.digest
                                        }
                                    }
                                    pushRemoveItems.filter { it.category == LocalSyncCategory.CONTENT }.forEach { rem ->
                                        cachedChunks.remove(rem.key)
                                        syncedSigs.remove(rem.key)
                                    }
                                    LocalAdminCache.saveCatalogChunks(cachedChunks)
                                    LocalAdminCache.saveSyncedFirestoreChunkSignatures(syncedSigs)

                                    val localMeta = LocalAdminCache.loadChunkMetaVersions()
                                    fsRes.stagedLocalVersions.forEach { (k, ver) ->
                                        when {
                                            k.startsWith("movie_chunk_") || k.startsWith("series_chunk_") -> {
                                                val cnt = freshSnapshots.contentChunks[k]?.count ?: 0
                                                localMeta[k] = mapOf("updatedAt" to ver, "count" to cnt)
                                            }
                                            k == "collections" -> {
                                                localMeta[k] = mapOf(
                                                    "updatedAt" to ver,
                                                    "latestChunkId" to freshSnapshots.collections.latestChunkId,
                                                    "count" to freshSnapshots.collections.count
                                                )
                                            }
                                            else -> {
                                                localMeta[k] = mapOf("updatedAt" to ver)
                                            }
                                        }
                                    }
                                    pushRemoveItems.forEach { rem -> localMeta.remove(rem.key) }
                                    LocalAdminCache.saveChunkMetaVersions(localMeta)
                                    fsRes.stagedLocalVersions["settings"]?.let { settingsVer ->
                                        val curRaw = _uiState.value.rawSettingsData.toMutableMap()
                                        curRaw["updatedAt"] = settingsVer
                                        curRaw["adminUpdatedAt"] = settingsVer
                                        LocalAdminCache.saveAppSettingsRaw(curRaw)
                                        LocalAdminCache.pendingSettingsUpdates = false
                                        _uiState.update { stCur -> stCur.copy(rawSettingsData = curRaw) }
                                    }

                                    val fsDigests = LocalAdminCache.loadTargetSyncedDigests(SyncTargetType.FIRESTORE)
                                    fsDigests.putAll(fsRes.stagedDigests)
                                    pushRemoveItems.forEach { rem -> fsDigests.remove(rem.key) }
                                    LocalAdminCache.saveTargetSyncedDigests(SyncTargetType.FIRESTORE, fsDigests)
                                }

                                // Reconcile pending bundle for pushed categories
                                val pushedContent = validPushSync.any { it.category == LocalSyncCategory.CONTENT } || pushRemoveItems.isNotEmpty()
                                val pushedTax = validPushSync.any { it.category == LocalSyncCategory.METADATA }
                                val pushedCols = validPushSync.any { it.category == LocalSyncCategory.COLLECTIONS }
                                if (pushedContent || pushedTax || pushedCols) {
                                    _uiState.update { cur ->
                                        val nextBundle = reconcileCommittedBundle(
                                            current = cur.pendingContentBundle,
                                            committed = freshState.pendingContentBundle,
                                            didCommitContent = pushedContent,
                                            didCommitTaxonomy = pushedTax,
                                            didCommitCollections = pushedCols
                                        )
                                        LocalAdminCache.savePendingContentBundle(nextBundle)
                                        cur.copy(pendingContentBundle = nextBundle)
                                    }
                                }
                            }
                        }

                        val extra = buildList {
                            if (commitShaResult != null) add("commit ${commitShaResult.take(7)}")
                            if (batchesResult != null && batchesResult > 0) add("$batchesResult batch")
                            if (idIndexUpdated == true) add("id_index updated")
                        }.joinToString(", ")
                        val pushMsg = buildString {
                            append("Pushed $pushedCount item(s)")
                            if (deletedCount > 0) append(", removed $deletedCount")
                            append(" to ${target.shortName}")
                            if (extra.isNotBlank()) append(" ($extra)")
                            append(".")
                        }
                        updateTargetSyncState(target) {
                            it.copy(
                                isPushing = false,
                                lastSyncSummary = if (pushedCount > 0 || deletedCount > 0) pushMsg else null,
                                lastCommitSha = commitShaResult ?: it.lastCommitSha
                            )
                        }
                    }
                }

                // Refresh diff view immediately so all badges reflect the updated state
                inspectTargetInternal(target, repoOverride, patOverride, preserveBanners = true)

                val toastParts = buildList {
                    if (pulledCount > 0) add("Pulled $pulledCount")
                    if (pushedCount > 0) add("Pushed $pushedCount")
                    if (deletedCount > 0) add("Removed $deletedCount")
                }
                showToast(
                    if (toastParts.isNotEmpty()) "${target.shortName}: ${toastParts.joinToString(", ")}"
                    else "${target.shortName}: Already in sync"
                )
            } catch (e: Exception) {
                val msg = e.message ?: "${target.shortName} sync failed"
                updateTargetSyncState(target) {
                    it.copy(isInspecting = false, isPulling = false, isPushing = false, inspectError = msg)
                }
                showToast(msg)
            }
        }
    }

    private suspend fun applyPulledTargetChunksToLocal(
        target: SyncTargetType,
        isForcePull: Boolean,
        pulledByPath: Map<String, JSONObject>,
        diffByPath: Map<String, LocalRemoteDiffItem>,
        serverDigests: Map<String, RemoteTargetDigestEntry>,
        remoteVersionJsonFallback: JSONObject = JSONObject(),
        clearFirestorePending: Boolean = false
    ): Int = withContext(Dispatchers.IO) {
        val cachedChunks = LocalAdminCache.loadCatalogChunks()
        val localMeta = LocalAdminCache.loadChunkMetaVersions()
        val savedDigests = LocalAdminCache.loadTargetSyncedDigests(target)
        val syncedFsSigs = LocalAdminCache.loadSyncedFirestoreChunkSignatures()

        var genresOut = _uiState.value.genres
        var langsOut = _uiState.value.languages
        var qualsOut = _uiState.value.qualities
        var colsOut = _uiState.value.collections
        var appSettingsOut = _uiState.value.appSettings
        var rawSettingsOut = _uiState.value.rawSettingsData
        var contentUpdated = false
        var metaPulled = false
        var colsPulled = false
        var pulledCount = 0

        val pulledContentChunkKeys = linkedSetOf<String>()
        val syncedMatchedContentIds = linkedSetOf<String>()
        val remoteChunksFallbackMap = CatalogSyncEngine.getCompactChunksMap(remoteVersionJsonFallback)

        for ((filePath, rawObj) in pulledByPath) {
            val diffItem = diffByPath[filePath] ?: continue
            val fallbackVer = when (diffItem.category) {
                LocalSyncCategory.CONTENT -> diffItem.remoteVersion.ifBlank {
                    remoteChunksFallbackMap[diffItem.key]?.updatedAt.orEmpty()
                }
                LocalSyncCategory.METADATA -> diffItem.remoteVersion.ifBlank {
                    CatalogSyncEngine.parseCompactVersionEntry(remoteVersionJsonFallback.opt("metadata")).updatedAt
                }
                LocalSyncCategory.COLLECTIONS -> diffItem.remoteVersion.ifBlank {
                    CatalogSyncEngine.parseCompactVersionEntry(
                        remoteVersionJsonFallback.opt("Collections") ?: remoteVersionJsonFallback.opt("collections")
                    ).updatedAt
                }
                LocalSyncCategory.SETTINGS -> diffItem.remoteVersion.ifBlank {
                    CatalogSyncEngine.parseCompactVersionEntry(
                        remoteVersionJsonFallback.opt("Settings") ?: remoteVersionJsonFallback.opt("settings")
                    ).updatedAt
                }
                LocalSyncCategory.REVIEWS -> diffItem.remoteVersion.ifBlank {
                    CatalogSyncEngine.parseCompactVersionEntry(
                        remoteVersionJsonFallback.opt("UserReviews") ?: remoteVersionJsonFallback.opt("userReviews")
                    ).updatedAt
                }
                LocalSyncCategory.PLAYSTORE -> diffItem.remoteVersion
            }
            when (diffItem.category) {
                LocalSyncCategory.CONTENT -> {
                    val parsed = CatalogSyncEngine.parsePulledContentChunk(rawObj, diffItem.key, fallbackVer)
                    cachedChunks[diffItem.key] = parsed.itemsMap
                    pulledContentChunkKeys.add(diffItem.key)
                    if (syncedFsSigs[diffItem.key] != null && syncedFsSigs[diffItem.key] == parsed.digest) {
                        syncedMatchedContentIds.addAll(parsed.itemsMap.keys)
                    }
                    val verToStore = fallbackVer.ifBlank { parsed.updatedAt }.ifBlank { ChunkCodec.getNowUtcIso() }
                    localMeta[diffItem.key] = mapOf("updatedAt" to verToStore, "count" to parsed.itemsMap.size)
                    val digestStr = serverDigests[filePath]?.digest ?: parsed.digest
                    if (digestStr.isNotBlank()) {
                        savedDigests[diffItem.key] = SavedRemoteSyncRecord(digest = digestStr, remoteVersion = verToStore)
                    }
                    contentUpdated = true
                    pulledCount++
                }

                LocalSyncCategory.METADATA -> {
                    val parsed = CatalogSyncEngine.parsePulledMetadataChunk(rawObj, fallbackVer)
                    genresOut = parsed.genres
                    langsOut = parsed.languages
                    qualsOut = parsed.qualities
                    LocalAdminCache.saveGenres(genresOut)
                    LocalAdminCache.saveLanguages(langsOut)
                    LocalAdminCache.saveQualities(qualsOut)
                    val verToStore = fallbackVer.ifBlank { parsed.updatedAt }.ifBlank { ChunkCodec.getNowUtcIso() }
                    localMeta["metadata"] = mapOf("updatedAt" to verToStore)
                    val digestStr = serverDigests[filePath]?.digest ?: parsed.digest
                    if (digestStr.isNotBlank()) {
                        savedDigests["metadata"] = SavedRemoteSyncRecord(digest = digestStr, remoteVersion = verToStore)
                    }
                    metaPulled = true
                    pulledCount++
                }

                LocalSyncCategory.COLLECTIONS -> {
                    val parsed = CatalogSyncEngine.parsePulledCollectionsChunk(rawObj, fallbackVer)
                    colsOut = parsed.collections
                    LocalAdminCache.saveCollections(colsOut)
                    val verToStore = fallbackVer.ifBlank { parsed.updatedAt }.ifBlank { ChunkCodec.getNowUtcIso() }
                    val latestCollChunkId = rawObj.optString("latestChunkId")
                        .trim()
                        .takeIf { it.isNotBlank() && it != "null" }
                        ?: "collection_chunk_0"
                    localMeta["collections"] = mapOf(
                        "updatedAt" to verToStore,
                        "latestChunkId" to latestCollChunkId,
                        "count" to colsOut.size
                    )
                    val digestStr = serverDigests[filePath]?.digest ?: parsed.digest
                    if (digestStr.isNotBlank()) {
                        savedDigests["collections"] = SavedRemoteSyncRecord(digest = digestStr, remoteVersion = verToStore)
                    }
                    colsPulled = true
                    pulledCount++
                }

                LocalSyncCategory.SETTINGS -> {
                    val parsed = CatalogSyncEngine.parsePulledPublicSettingsChunk(rawObj, rawSettingsOut, fallbackVer)
                    rawSettingsOut = parsed.rawMap
                    appSettingsOut = repo.parseAppSettingsFromData(rawSettingsOut)
                    LocalAdminCache.saveAppSettingsRaw(rawSettingsOut)
                    LocalAdminCache.pendingSettingsUpdates = false
                    val verToStore = fallbackVer.ifBlank { parsed.updatedAt }.ifBlank { ChunkCodec.getNowUtcIso() }
                    localMeta["settings"] = mapOf("updatedAt" to verToStore)
                    val digestStr = serverDigests[filePath]?.digest ?: parsed.publicDigest
                    if (digestStr.isNotBlank()) {
                        savedDigests["settings"] = SavedRemoteSyncRecord(digest = digestStr, remoteVersion = verToStore)
                    }
                    pulledCount++
                }

                LocalSyncCategory.REVIEWS -> {
                    val parsed = CatalogSyncEngine.parsePulledReviewsChunk(rawObj, fallbackVer)
                    val verToStore = fallbackVer.ifBlank { parsed.updatedAt }.ifBlank { ChunkCodec.getNowUtcIso() }
                    val cacheObj = JSONObject().apply {
                        put("updatedAt", verToStore)
                        put("count", parsed.count)
                        put("items", JSONArray().apply {
                            parsed.compactReviews.forEach { put(ChunkCodec.mapToJson(it)) }
                        })
                    }
                    LocalAdminCache.saveR2UserReviewsCache(cacheObj.toString())
                    repo.syncAdminReviewsMetaFromCachedUsers(
                        targetLocalMeta = localMeta,
                        fallbackVersion = verToStore,
                        nowUtc = ChunkCodec.getNowUtcIso()
                    )
                    val digestStr = serverDigests[filePath]?.digest ?: parsed.digest
                    if (digestStr.isNotBlank()) {
                        savedDigests["userReviews"] = SavedRemoteSyncRecord(digest = digestStr, remoteVersion = verToStore)
                    }
                    pulledCount++
                }

                LocalSyncCategory.PLAYSTORE -> Unit
            }
        }

        if (isForcePull && pulledContentChunkKeys.isNotEmpty()) {
            val remoteKeys = diffByPath.values
                .filter { it.category == LocalSyncCategory.CONTENT }
                .map { it.key }
                .toSet()
            cachedChunks.keys.filter { !remoteKeys.contains(it) }.forEach { obsolete ->
                cachedChunks.remove(obsolete)
                localMeta.remove(obsolete)
                savedDigests.remove(obsolete)
            }
            contentUpdated = true
        }

        if (contentUpdated) {
            LocalAdminCache.saveCatalogChunks(cachedChunks)
            LocalAdminCache.lastCatalogRefreshAt = System.currentTimeMillis()
        }
        LocalAdminCache.saveChunkMetaVersions(localMeta)
        LocalAdminCache.saveTargetSyncedDigests(target, savedDigests)

        val rebuiltContent = if (contentUpdated) {
            val expanded = mutableListOf<ContentItem>()
            cachedChunks.forEach { (chunkId, itemsMap) ->
                itemsMap.forEach { (itemId, rawMap) ->
                    expanded.add(ChunkCodec.expandContent(itemId, rawMap, chunkId))
                }
            }
            expanded.sortedWith(
                compareByDescending<ContentItem> { it.order }
                    .thenByDescending { it.createdAt }
            )
        } else {
            _uiState.value.contentList
        }

        _uiState.update { st ->
            val curB = st.pendingContentBundle
            val nextBundle = when {
                clearFirestorePending -> LocalAdminCache.PendingContentBundle()
                isForcePull -> curB.copy(
                    contentUpdates = if (contentUpdated) emptyMap() else curB.contentUpdates,
                    deletedContentIds = if (contentUpdated) emptySet() else curB.deletedContentIds,
                    contentReordered = if (contentUpdated) false else curB.contentReordered,
                    genreUpdates = if (metaPulled) emptyMap() else curB.genreUpdates,
                    deletedGenreIds = if (metaPulled) emptySet() else curB.deletedGenreIds,
                    genresReordered = if (metaPulled) false else curB.genresReordered,
                    languageUpdates = if (metaPulled) emptyMap() else curB.languageUpdates,
                    deletedLanguageIds = if (metaPulled) emptySet() else curB.deletedLanguageIds,
                    languagesReordered = if (metaPulled) false else curB.languagesReordered,
                    qualityUpdates = if (metaPulled) emptyMap() else curB.qualityUpdates,
                    deletedQualityIds = if (metaPulled) emptySet() else curB.deletedQualityIds,
                    qualitiesReordered = if (metaPulled) false else curB.qualitiesReordered,
                    collectionUpdates = if (colsPulled) emptyMap() else curB.collectionUpdates,
                    deletedCollectionIds = if (colsPulled) emptySet() else curB.deletedCollectionIds,
                    collectionsReordered = if (colsPulled) false else curB.collectionsReordered
                )
                syncedMatchedContentIds.isNotEmpty() -> curB.copy(
                    contentUpdates = curB.contentUpdates - syncedMatchedContentIds,
                    deletedContentIds = curB.deletedContentIds - syncedMatchedContentIds
                )
                else -> curB
            }
            if (nextBundle != curB) {
                LocalAdminCache.savePendingContentBundle(nextBundle)
            }
            st.copy(
                contentList = rebuiltContent,
                genres = genresOut,
                languages = langsOut,
                qualities = qualsOut,
                collections = colsOut,
                appSettings = appSettingsOut,
                rawSettingsData = rawSettingsOut,
                pendingContentBundle = nextBundle
            )
        }
        pulledCount
    }

    private suspend fun applyPulledFirestoreResultToLocal(
        pullRes: AdminRepository.FirestorePullBundleResult,
        isForcePull: Boolean,
        diffByKey: Map<String, LocalRemoteDiffItem>
    ): Int = withContext(Dispatchers.IO) {
        val cachedChunks = LocalAdminCache.loadCatalogChunks()
        val localMeta = LocalAdminCache.loadChunkMetaVersions()
        val savedDigests = LocalAdminCache.loadTargetSyncedDigests(SyncTargetType.FIRESTORE)
        val syncedSigs = LocalAdminCache.loadSyncedFirestoreChunkSignatures()

        var genresOut = _uiState.value.genres
        var langsOut = _uiState.value.languages
        var qualsOut = _uiState.value.qualities
        var colsOut = _uiState.value.collections
        var appSettingsOut = _uiState.value.appSettings
        var rawSettingsOut = _uiState.value.rawSettingsData
        var contentUpdated = false

        val pulledContentIds = linkedSetOf<String>()
        pullRes.pulledContentChunks.forEach { (cid, parsed) ->
            cachedChunks[cid] = parsed.itemsMap
            pulledContentIds.addAll(parsed.itemsMap.keys)
            val ver = parsed.updatedAt.ifBlank { diffByKey[cid]?.remoteVersion.orEmpty() }
            if (ver.isNotBlank()) {
                localMeta[cid] = mapOf("updatedAt" to ver, "count" to parsed.itemsMap.size)
            }
            if (parsed.digest.isNotBlank()) {
                savedDigests[cid] = SavedRemoteSyncRecord(digest = parsed.digest, remoteVersion = ver)
                syncedSigs[cid] = parsed.digest
            }
            contentUpdated = true
        }

        if (isForcePull && pullRes.pulledContentChunks.isNotEmpty()) {
            val remoteKeys = diffByKey.values.filter { it.category == LocalSyncCategory.CONTENT }.map { it.key }.toSet()
            cachedChunks.keys.filter { !remoteKeys.contains(it) }.forEach { obsolete ->
                cachedChunks.remove(obsolete)
                localMeta.remove(obsolete)
                savedDigests.remove(obsolete)
                syncedSigs.remove(obsolete)
            }
            contentUpdated = true
        }

        pullRes.pulledMetadata?.let { meta ->
            genresOut = meta.genres
            langsOut = meta.languages
            qualsOut = meta.qualities
            LocalAdminCache.saveGenres(genresOut)
            LocalAdminCache.saveLanguages(langsOut)
            LocalAdminCache.saveQualities(qualsOut)
            val ver = meta.updatedAt.ifBlank { diffByKey["metadata"]?.remoteVersion.orEmpty() }
            if (ver.isNotBlank()) localMeta["metadata"] = mapOf("updatedAt" to ver)
            if (meta.digest.isNotBlank()) {
                savedDigests["metadata"] = SavedRemoteSyncRecord(digest = meta.digest, remoteVersion = ver)
            }
        }

        pullRes.pulledCollections?.let { colRes ->
            colsOut = colRes.collections
            LocalAdminCache.saveCollections(colsOut)
            val ver = colRes.updatedAt.ifBlank { diffByKey["collections"]?.remoteVersion.orEmpty() }
            if (ver.isNotBlank()) {
                localMeta["collections"] = mapOf(
                    "updatedAt" to ver,
                    "latestChunkId" to "collection_chunk_0",
                    "count" to colsOut.size
                )
            }
            if (colRes.digest.isNotBlank()) {
                savedDigests["collections"] = SavedRemoteSyncRecord(digest = colRes.digest, remoteVersion = ver)
            }
        }

        pullRes.pulledSettings?.let { setRes ->
            rawSettingsOut = setRes.rawMap
            appSettingsOut = repo.parseAppSettingsFromData(rawSettingsOut)
            LocalAdminCache.saveAppSettingsRaw(rawSettingsOut)
            LocalAdminCache.pendingSettingsUpdates = false
            val ver = setRes.updatedAt.ifBlank { diffByKey["settings"]?.remoteVersion.orEmpty() }
            if (ver.isNotBlank()) localMeta["settings"] = mapOf("updatedAt" to ver)
            if (setRes.fullDigest.isNotBlank()) {
                savedDigests["settings"] = SavedRemoteSyncRecord(digest = setRes.fullDigest, remoteVersion = ver)
            }
        }

        if (contentUpdated) {
            LocalAdminCache.saveCatalogChunks(cachedChunks)
            LocalAdminCache.lastCatalogRefreshAt = System.currentTimeMillis()
        }
        LocalAdminCache.saveChunkMetaVersions(localMeta)
        LocalAdminCache.saveTargetSyncedDigests(SyncTargetType.FIRESTORE, savedDigests)
        LocalAdminCache.saveSyncedFirestoreChunkSignatures(syncedSigs)

        val rebuiltContent = if (contentUpdated) {
            val expanded = mutableListOf<ContentItem>()
            cachedChunks.forEach { (chunkId, itemsMap) ->
                itemsMap.forEach { (itemId, rawMap) ->
                    expanded.add(ChunkCodec.expandContent(itemId, rawMap, chunkId))
                }
            }
            expanded.sortedWith(
                compareByDescending<ContentItem> { it.order }
                    .thenByDescending { it.createdAt }
            )
        } else {
            _uiState.value.contentList
        }

        _uiState.update { st ->
            val curB = st.pendingContentBundle
            val nextBundle = if (isForcePull) {
                curB.copy(
                    contentUpdates = if (contentUpdated) emptyMap() else curB.contentUpdates,
                    deletedContentIds = if (contentUpdated) emptySet() else curB.deletedContentIds,
                    contentReordered = if (contentUpdated) false else curB.contentReordered,
                    genreUpdates = if (pullRes.pulledMetadata != null) emptyMap() else curB.genreUpdates,
                    deletedGenreIds = if (pullRes.pulledMetadata != null) emptySet() else curB.deletedGenreIds,
                    genresReordered = if (pullRes.pulledMetadata != null) false else curB.genresReordered,
                    languageUpdates = if (pullRes.pulledMetadata != null) emptyMap() else curB.languageUpdates,
                    deletedLanguageIds = if (pullRes.pulledMetadata != null) emptySet() else curB.deletedLanguageIds,
                    languagesReordered = if (pullRes.pulledMetadata != null) false else curB.languagesReordered,
                    qualityUpdates = if (pullRes.pulledMetadata != null) emptyMap() else curB.qualityUpdates,
                    deletedQualityIds = if (pullRes.pulledMetadata != null) emptySet() else curB.deletedQualityIds,
                    qualitiesReordered = if (pullRes.pulledMetadata != null) false else curB.qualitiesReordered,
                    collectionUpdates = if (pullRes.pulledCollections != null) emptyMap() else curB.collectionUpdates,
                    deletedCollectionIds = if (pullRes.pulledCollections != null) emptySet() else curB.deletedCollectionIds,
                    collectionsReordered = if (pullRes.pulledCollections != null) false else curB.collectionsReordered
                )
            } else {
                curB.copy(
                    contentUpdates = curB.contentUpdates - pulledContentIds,
                    deletedContentIds = curB.deletedContentIds - pulledContentIds,
                    contentReordered = if (contentUpdated) false else curB.contentReordered,
                    genreUpdates = if (pullRes.pulledMetadata != null) emptyMap() else curB.genreUpdates,
                    deletedGenreIds = if (pullRes.pulledMetadata != null) emptySet() else curB.deletedGenreIds,
                    genresReordered = if (pullRes.pulledMetadata != null) false else curB.genresReordered,
                    languageUpdates = if (pullRes.pulledMetadata != null) emptyMap() else curB.languageUpdates,
                    deletedLanguageIds = if (pullRes.pulledMetadata != null) emptySet() else curB.deletedLanguageIds,
                    languagesReordered = if (pullRes.pulledMetadata != null) false else curB.languagesReordered,
                    qualityUpdates = if (pullRes.pulledMetadata != null) emptyMap() else curB.qualityUpdates,
                    deletedQualityIds = if (pullRes.pulledMetadata != null) emptySet() else curB.deletedQualityIds,
                    qualitiesReordered = if (pullRes.pulledMetadata != null) false else curB.qualitiesReordered,
                    collectionUpdates = if (pullRes.pulledCollections != null) emptyMap() else curB.collectionUpdates,
                    deletedCollectionIds = if (pullRes.pulledCollections != null) emptySet() else curB.deletedCollectionIds,
                    collectionsReordered = if (pullRes.pulledCollections != null) false else curB.collectionsReordered
                )
            }
            LocalAdminCache.savePendingContentBundle(nextBundle)
            st.copy(
                contentList = rebuiltContent,
                genres = genresOut,
                languages = langsOut,
                qualities = qualsOut,
                collections = colsOut,
                appSettings = appSettingsOut,
                rawSettingsData = rawSettingsOut,
                pendingContentBundle = nextBundle
            )
        }
        pullRes.pulledCount
    }

    fun discardPendingContentChanges() {
        val emptyBundle = LocalAdminCache.PendingContentBundle()
        LocalAdminCache.savePendingContentBundle(emptyBundle)
        _uiState.update { it.copy(pendingContentBundle = emptyBundle) }
        showToast("Discarded pending catalog & taxonomy changes")
        refreshCatalogDelta(forceFull = false)
    }

    fun syncAllPendingChanges() {
        val st = _uiState.value
        if (st.pendingContentBundle.hasAny) syncPendingContentChanges()
        if (st.pendingUserUpdates.isNotEmpty()) syncPendingUserChanges()
    }

    fun discardSinglePendingChange(category: String, id: String) {
        when (category) {
            "user" -> {
                _uiState.update { state ->
                    val nextMap = state.pendingUserUpdates.toMutableMap()
                    nextMap.remove(id)
                    LocalAdminCache.savePendingUserUpdates(nextMap)
                    val baseline = LocalAdminCache.loadPendingAssignedBaseline().toMutableMap()
                    if (baseline.remove(id) != null) {
                        LocalAdminCache.savePendingAssignedBaseline(baseline)
                    }
                    val mBaseline = LocalAdminCache.loadPendingMembershipBaseline().toMutableMap()
                    if (mBaseline.remove(id) != null) {
                        LocalAdminCache.savePendingMembershipBaseline(mBaseline)
                    }
                    state.copy(pendingUserUpdates = nextMap)
                }
                viewModelScope.launch {
                    val cached = runCatching { repo.deltaRefreshUsers(cacheOnly = true) }.getOrNull()
                    if (cached != null) {
                        val merged = applyPendingUsersOverlay(cached.users, _uiState.value.pendingUserUpdates)
                        _uiState.update { st ->
                            st.copy(
                                users = merged,
                                orders = ChunkCodec.deriveOrdersFromUsers(merged),
                                movieRequests = aggregateMovieRequests(merged)
                            )
                        }
                    }
                }
            }
            else -> {
                updatePendingBundle { b ->
                    when (category) {
                        "content" -> if (id == "__REORDER__") b.copy(contentReordered = false)
                        else b.copy(
                            contentUpdates = b.contentUpdates - id,
                            deletedContentIds = b.deletedContentIds - id
                        )
                        "collection" -> if (id == "__REORDER__") b.copy(collectionsReordered = false)
                        else b.copy(
                            collectionUpdates = b.collectionUpdates - id,
                            deletedCollectionIds = b.deletedCollectionIds - id
                        )
                        "genre" -> if (id == "__REORDER__") b.copy(genresReordered = false)
                        else b.copy(
                            genreUpdates = b.genreUpdates - id,
                            deletedGenreIds = b.deletedGenreIds - id
                        )
                        "language" -> if (id == "__REORDER__") b.copy(languagesReordered = false)
                        else b.copy(
                            languageUpdates = b.languageUpdates - id,
                            deletedLanguageIds = b.deletedLanguageIds - id
                        )
                        "quality" -> if (id == "__REORDER__") b.copy(qualitiesReordered = false)
                        else b.copy(
                            qualityUpdates = b.qualityUpdates - id,
                            deletedQualityIds = b.deletedQualityIds - id
                        )
                        else -> b
                    }
                }
                refreshCatalogDelta(forceFull = false)
            }
        }
        showToast("Removed staged change")
    }

    fun saveContent(item: ContentItem, notifyUsers: Boolean = false, onDone: () -> Unit = {}) {
        saveContentWithCollections(
            item = item,
            notifyUsers = notifyUsers,
            addToTrending = false,
            addToNewlyAdded = false,
            onDone = onDone
        )
    }

    fun saveContentWithCollections(
        item: ContentItem,
        notifyUsers: Boolean = false,
        addToTrending: Boolean = false,
        addToNewlyAdded: Boolean = false,
        onDone: () -> Unit = {}
    ) {
        if (_uiState.value.isSavingContent) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingContent = true) }
            try {
                val st = _uiState.value
                val maxOrder = st.contentList.maxOfOrNull { it.order } ?: 0
                val existingItem = st.contentList.find { it.id == item.id }
                val admin = st.currentAdmin
                val isNew = item.id.isBlank()
                val assignedId = item.id.ifBlank {
                    "${if (item.type == "series") "ser" else "mov"}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
                }
                val hadR2Poster = existingItem != null && PosterUrlUtils.isR2PosterSentinel(existingItem.posterUrl)
                var finalPosterUrl = item.posterUrl.trim()
                var shouldDeleteOldR2Poster = false
                if (PosterUrlUtils.isLocalGalleryUri(finalPosterUrl)) {
                    val ctx = LocalAdminCache.appContextOrNull()
                        ?: throw IllegalStateException("App context unavailable for poster upload")
                    val idToken = MovizNowFirebase.auth.currentUser?.getIdToken(false)?.await()?.token.orEmpty()
                    if (idToken.isBlank()) {
                        throw IllegalStateException("Please sign in again before uploading a poster")
                    }
                    val jpegBytes = withContext(Dispatchers.IO) {
                        PosterUrlUtils.compressGalleryPosterToJpeg(ctx, finalPosterUrl)
                    }
                    val uploadRes = ApiClient.uploadPosterToR2(assignedId, jpegBytes, idToken)
                    if (uploadRes.isFailure) {
                        throw (uploadRes.exceptionOrNull() ?: Exception("Poster upload to R2 failed"))
                    }
                    finalPosterUrl = PosterUrlUtils.R2_POSTER_SENTINEL
                } else if (hadR2Poster && !PosterUrlUtils.isR2PosterSentinel(finalPosterUrl)) {
                    shouldDeleteOldR2Poster = true
                }
                val computed = ChunkCodec.computeUnifiedSaveState(
                    item = item.copy(id = assignedId, posterUrl = finalPosterUrl),
                    existingMaxOrder = maxOrder,
                    previousStatus = existingItem?.status
                ).let {
                    if (it.addedBy.isNullOrBlank() && admin != null) {
                        it.copy(addedBy = admin.uid, addedByRole = admin.role, addedByName = admin.effectiveName)
                    } else it
                }
                withContext(Dispatchers.IO) {
                    val nextBundle = _uiState.value.pendingContentBundle.copy(
                        contentUpdates = _uiState.value.pendingContentBundle.contentUpdates + (computed.id to computed),
                        deletedContentIds = _uiState.value.pendingContentBundle.deletedContentIds - computed.id
                    )
                    LocalAdminCache.savePendingContentBundle(nextBundle)
                }
                if (shouldDeleteOldR2Poster) {
                    viewModelScope.launch(Dispatchers.IO) {
                        val token = runCatching {
                            MovizNowFirebase.auth.currentUser?.getIdToken(false)?.await()?.token.orEmpty()
                        }.getOrDefault("")
                        if (token.isNotBlank()) {
                            ApiClient.deletePosterFromR2(assignedId, token)
                        }
                    }
                }
                _uiState.update { state ->
                    val exists = state.contentList.any { it.id == computed.id }
                    val updated = if (exists) {
                        state.contentList.map { if (it.id == computed.id) computed else it }
                    } else {
                        listOf(computed) + state.contentList
                    }
                    val nextBundle = state.pendingContentBundle.copy(
                        contentUpdates = state.pendingContentBundle.contentUpdates + (computed.id to computed),
                        deletedContentIds = state.pendingContentBundle.deletedContentIds - computed.id
                    )
                    state.copy(
                        isSavingContent = false,
                        contentList = updated.sortedWith(compareByDescending<ContentItem> { it.order }.thenByDescending { it.createdAt }),
                        pendingContentBundle = nextBundle
                    )
                }
                if (addToTrending) addContentToCollection(assignedId, "Trending")
                if (addToNewlyAdded) addContentToCollection(assignedId, "Newly Added")
                if (notifyUsers && computed.status == "published") {
                    sendContentPushAlert(computed)
                }
                showToast(if (isNew) "Staged '${computed.title}' (tap Sync Changes to publish)" else "Staged update for '${computed.title}'")
                onDone()
            } catch (e: Exception) {
                _uiState.update { it.copy(isSavingContent = false) }
                showToast("Save failed: ${e.message}")
            }
        }
    }

    fun bulkUpdateContentStatus(ids: Set<String>, newStatus: String) {
        if (ids.isEmpty()) return
        var currentMax = _uiState.value.contentList.maxOfOrNull { it.order } ?: 0
        _uiState.update { st ->
            val modifiedMap = mutableMapOf<String, ContentItem>()
            val nextList = st.contentList.map { c ->
                if (ids.contains(c.id)) {
                    val prevStatus = c.status
                    val upd = ChunkCodec.computeUnifiedSaveState(
                        item = c.copy(status = newStatus),
                        existingMaxOrder = currentMax,
                        previousStatus = prevStatus
                    )
                    if (upd.order > currentMax) currentMax = upd.order
                    modifiedMap[upd.id] = upd
                    upd
                } else c
            }
            val nextBundle = st.pendingContentBundle.copy(
                contentUpdates = st.pendingContentBundle.contentUpdates + modifiedMap
            )
            LocalAdminCache.savePendingContentBundle(nextBundle)
            st.copy(contentList = nextList, pendingContentBundle = nextBundle)
        }
        showToast("Staged status '$newStatus' for ${ids.size} item(s)")
    }

    fun bulkDeleteContent(ids: Set<String>) {
        if (ids.isEmpty()) return
        val r2IdsToDelete = _uiState.value.contentList
            .filter { ids.contains(it.id) && PosterUrlUtils.isR2PosterSentinel(it.posterUrl) }
            .map { it.id }
        _uiState.update { st ->
            val nextBundle = st.pendingContentBundle.copy(
                contentUpdates = st.pendingContentBundle.contentUpdates - ids,
                deletedContentIds = st.pendingContentBundle.deletedContentIds + ids
            )
            LocalAdminCache.savePendingContentBundle(nextBundle)
            st.copy(
                contentList = st.contentList.filterNot { ids.contains(it.id) },
                pendingContentBundle = nextBundle
            )
        }
        if (r2IdsToDelete.isNotEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                val token = runCatching {
                    MovizNowFirebase.auth.currentUser?.getIdToken(false)?.await()?.token.orEmpty()
                }.getOrDefault("")
                if (token.isNotBlank()) {
                    r2IdsToDelete.forEach { contentId ->
                        ApiClient.deletePosterFromR2(contentId, token)
                    }
                }
            }
        }
        showToast("Staged deletion for ${ids.size} item(s)")
    }

    fun saveAdjustedContentOrders(reordered: List<ContentItem>) {
        val total = reordered.size
        if (total == 0) return
        val origOrderMap = _uiState.value.contentList.associate { it.id to it.order }
        val changedMap = mutableMapOf<String, ContentItem>()
        reordered.forEachIndexed { idx, c ->
            val newOrder = total - idx
            if (origOrderMap[c.id] != newOrder) {
                changedMap[c.id] = c.copy(order = newOrder)
            }
        }
        if (changedMap.isEmpty()) {
            showToast("No order changes to save")
            return
        }
        _uiState.update { st ->
            val nextList = st.contentList.map { changedMap[it.id] ?: it }
                .sortedWith(compareByDescending<ContentItem> { it.order }.thenByDescending { it.createdAt })
            val nextBundle = st.pendingContentBundle.copy(
                contentUpdates = st.pendingContentBundle.contentUpdates + changedMap,
                contentReordered = true
            )
            LocalAdminCache.savePendingContentBundle(nextBundle)
            st.copy(contentList = nextList, pendingContentBundle = nextBundle)
        }
        showToast("Staged order changes for ${changedMap.size} item(s)")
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
        val sorted = candidates.sortedBy {
            ChunkCodec.parseVersionTime(it.createdAt).takeIf { ms -> ms > 0L } ?: Long.MAX_VALUE
        }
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
            posterUrl = primary.posterUrl.ifBlank {
                others.firstNotNullOfOrNull { o ->
                    o.posterUrl.takeIf { it.isNotBlank() && !PosterUrlUtils.isR2PosterSentinel(it) }
                }.orEmpty()
            },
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
        val saved = ChunkCodec.computeUnifiedSaveState(mergedItem, maxOrder)
        val removedIds = others.map { it.id }.toSet()
        val deletedR2Ids = others
            .filter { PosterUrlUtils.isR2PosterSentinel(it.posterUrl) }
            .map { it.id }
        _uiState.update { st ->
            val nextBundle = st.pendingContentBundle.copy(
                contentUpdates = (st.pendingContentBundle.contentUpdates - removedIds) + (saved.id to saved),
                deletedContentIds = st.pendingContentBundle.deletedContentIds + removedIds
            )
            LocalAdminCache.savePendingContentBundle(nextBundle)
            st.copy(
                contentList = st.contentList.filterNot { removedIds.contains(it.id) }.map { if (it.id == saved.id) saved else it },
                pendingContentBundle = nextBundle
            )
        }
        if (deletedR2Ids.isNotEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                val token = runCatching {
                    MovizNowFirebase.auth.currentUser?.getIdToken(false)?.await()?.token.orEmpty()
                }.getOrDefault("")
                if (token.isNotBlank()) {
                    deletedR2Ids.forEach { contentId ->
                        ApiClient.deletePosterFromR2(contentId, token)
                    }
                }
            }
        }
        val skippedR2Note = if (deletedR2Ids.isNotEmpty()) " (custom R2 poster on duplicate was not copied)" else ""
        showToast("Staged merge of ${candidates.size} items into '${saved.title}'$skippedR2Note")
    }

    fun addContentToCollection(contentId: String, collectionTitle: String) {
        val col = _uiState.value.collections.find { it.title.equals(collectionTitle, true) }
        val updatedCol = if (col == null) {
            AppCollection(
                id = "col_${System.currentTimeMillis()}",
                title = collectionTitle,
                contentIds = listOf(contentId),
                order = _uiState.value.collections.size + 1,
                createdAt = ChunkCodec.getNowUtcIso(),
                updatedAt = ChunkCodec.getNowUtcIso()
            )
        } else {
            val isPriorityCol = col.title.contains("Trending", true) || col.title.contains("Newly", true) || col.title.contains("New", true)
            val nextIds = if (isPriorityCol) {
                (listOf(contentId) + col.contentIds).distinct()
            } else {
                if (col.contentIds.contains(contentId)) col.contentIds else col.contentIds + contentId
            }
            col.copy(contentIds = nextIds, updatedAt = ChunkCodec.getNowUtcIso())
        }
        saveCollection(updatedCol)
        showToast("Staged '${collectionTitle}' update")
    }

    private suspend fun searchTmdbRankedInternal(
        query: String,
        type: String = "all",
        year: Int? = null,
        secondTitle: String? = null
    ): List<TmdbSearchResult> = coroutineScope {
        fun cleanQuery(raw: String): String = raw
            .replace(Regex("[^a-zA-Z0-9\\u00C0-\\u024F\\u0600-\\u06FF\\u0900-\\u097F\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { raw.trim() }

        val queriesToRun = listOfNotNull(
            query.trim().takeIf { it.isNotBlank() }?.let { cleanQuery(it) },
            secondTitle?.trim()?.takeIf { it.isNotBlank() }?.let { cleanQuery(it) }
        ).distinctBy { it.lowercase(Locale.US) }
        if (queriesToRun.isEmpty()) return@coroutineScope emptyList()

        val seen = LinkedHashMap<String, TmdbSearchResult>()
        fun addAll(items: List<TmdbSearchResult>) {
            items.forEach { item ->
                val k = "${item.type}_${item.id}"
                if (!seen.containsKey(k)) seen[k] = item
            }
        }

        suspend fun runBatch(qList: List<String>, y: Int?) {
            val tasks = mutableListOf<kotlinx.coroutines.Deferred<List<TmdbSearchResult>>>()
            qList.forEach { q ->
                if (type == "all" || type == "multi" || type == "movie") {
                    tasks.add(async { ApiClient.searchTmdb(q, "movie", y).getOrDefault(emptyList()) })
                }
                if (type == "all" || type == "multi" || type == "series" || type == "tv") {
                    tasks.add(async { ApiClient.searchTmdb(q, "tv", y).getOrDefault(emptyList()) })
                }
            }
            tasks.awaitAll().forEach { addAll(it) }
        }

        runBatch(queriesToRun, year)

        if (seen.isEmpty() && year != null) {
            runBatch(queriesToRun, null)
        }

        if (seen.isEmpty()) {
            val splitBase = query.split(Regex("[:\\-/\\(|\\–]")).firstOrNull()?.trim().orEmpty()
            val cleanedSplit = cleanQuery(splitBase)
            if (cleanedSplit.length >= 2 && !cleanedSplit.equals(queriesToRun.first(), ignoreCase = true)) {
                runBatch(listOf(cleanedSplit), null)
            }
        }

        if (seen.isEmpty()) {
            queriesToRun.forEach { q ->
                addAll(ApiClient.searchTmdb(q, "multi", null).getOrDefault(emptyList()))
            }
        }

        ChunkCodec.rankTMDBResults(
            results = seen.values.toList(),
            searchTitle = query,
            searchYear = year?.toString(),
            forceType = if (type == "multi") "all" else type,
            searchSecondTitle = secondTitle
        )
    }

    fun searchTmdb(query: String, type: String = "multi", year: Int? = null, secondTitle: String? = null) {
        if (query.isBlank() && secondTitle.isNullOrBlank()) return
        val q = query.ifBlank { secondTitle.orEmpty() }
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingTmdb = true) }
            try {
                val ranked = searchTmdbRankedInternal(q, type, year, secondTitle)
                _uiState.update { it.copy(isSearchingTmdb = false, tmdbResults = ranked) }
            } catch (err: Exception) {
                _uiState.update { it.copy(isSearchingTmdb = false) }
                showToast("TMDB search error: ${err.message}")
            }
        }
    }

    fun searchTmdb(query: String, type: String = "multi") = searchTmdb(query, type, null, null)

    fun clearTmdbResults() {
        _uiState.update { it.copy(tmdbResults = emptyList()) }
    }

    private fun resolveUnifiedSecondTitle(
        primaryTitle: String,
        tmdbAltTitle: String?,
        inputTitle: String?,
        inputSecondTitle: String?
    ): String? {
        val cleanPrimary = primaryTitle.trim()
        val trimmedInput = inputTitle?.trim().orEmpty()
        val trimmedSecond = inputSecondTitle?.trim().orEmpty()
        val cleanAlt = tmdbAltTitle?.trim().orEmpty()

        fun normWords(s: String): Set<String> = s.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 }
            .toSet()

        val primaryWords = normWords(cleanPrimary)
        val inputWords = normWords(trimmedInput)
        val hasWordOverlap = primaryWords.isNotEmpty() && inputWords.isNotEmpty() && primaryWords.any { it in inputWords }

        val candidate: String? = when {
            trimmedInput.isNotBlank() &&
                !trimmedInput.equals(cleanPrimary, ignoreCase = true) &&
                !hasWordOverlap &&
                ApiClient.isLatinString(trimmedInput) -> trimmedInput
            cleanAlt.isNotBlank() && !cleanAlt.equals(cleanPrimary, ignoreCase = true) && ApiClient.isLatinString(cleanAlt) -> cleanAlt
            trimmedSecond.isNotBlank() && !trimmedSecond.equals(cleanPrimary, ignoreCase = true) && ApiClient.isLatinString(trimmedSecond) -> trimmedSecond
            trimmedInput.isNotBlank() && !trimmedInput.equals(cleanPrimary, ignoreCase = true) && ApiClient.isLatinString(trimmedInput) -> trimmedInput
            else -> null
        }

        return candidate?.takeIf {
            it.isNotBlank() && !it.equals(cleanPrimary, ignoreCase = true) && ApiClient.isLatinString(it)
        }
    }

    private suspend fun enrichTmdbDetailsInternal(
        tmdbId: Int,
        type: String,
        inputTitle: String? = null,
        inputSecondTitle: String? = null,
        fetchSeasons: Boolean = true
    ): Result<Pair<TmdbSearchResult, List<Season>>> = coroutineScope {
        val detailRes = ApiClient.getTmdbFullDetails(tmdbId, type)
        val details = detailRes.getOrElse { return@coroutineScope Result.failure(it) }

        val omdbDeferred = async {
            val imdb = details.imdbId
            if (!imdb.isNullOrBlank()) ApiClient.fetchOmdbRating(imdb) else null
        }
        val seasonsDeferred = async {
            if (fetchSeasons && details.type == "series") {
                ApiClient.getTmdbTvSeasons(tmdbId).getOrDefault(emptyList())
            } else emptyList()
        }
        val kcDeferred = async {
            if (details.trailerUrl.isNullOrBlank()) {
                ApiClient.fetchKinocheckTrailer(tmdbId, details.type)
            } else null
        }
        val oembedDeferred = async {
            val tUrl = details.trailerUrl
            if (!tUrl.isNullOrBlank() && details.trailerTitle.isNullOrBlank()) {
                ApiClient.fetchYoutubeVideoTitle(tUrl)
            } else null
        }

        var finalDetails = details
        val omdbRating = omdbDeferred.await()
        if (!omdbRating.isNullOrBlank()) {
            val formatted = if (omdbRating.contains("/")) omdbRating else "$omdbRating/10"
            finalDetails = finalDetails.copy(voteAverage = formatted)
        } else if (finalDetails.voteAverage.isNotBlank() && !finalDetails.voteAverage.contains("/")) {
            finalDetails = finalDetails.copy(voteAverage = "${finalDetails.voteAverage}/10")
        }

        val oembedTitle = oembedDeferred.await()
        if (!oembedTitle.isNullOrBlank()) {
            finalDetails = finalDetails.copy(trailerTitle = oembedTitle)
        }

        if (finalDetails.trailerUrl.isNullOrBlank()) {
            val kc = kcDeferred.await()
            if (kc != null) {
                finalDetails = finalDetails.copy(
                    trailerUrl = kc.first,
                    trailerTitle = kc.second,
                    trailerSource = "kinocheck"
                )
            } else {
                val ytOpts = ApiClient.searchYoutubeOptions(finalDetails.title, finalDetails.type)
                if (ytOpts.isNotEmpty()) {
                    finalDetails = finalDetails.copy(
                        trailerUrl = ytOpts.first().url,
                        trailerTitle = ytOpts.first().title,
                        trailerSource = "youtube",
                        youtubeTrailerOptions = ytOpts
                    )
                }
            }
        }

        val resolvedSecond = resolveUnifiedSecondTitle(
            primaryTitle = finalDetails.title,
            tmdbAltTitle = finalDetails.secondTitle,
            inputTitle = inputTitle,
            inputSecondTitle = inputSecondTitle
        )
        finalDetails = finalDetails.copy(secondTitle = resolvedSecond)

        Result.success(finalDetails to seasonsDeferred.await())
    }

    fun masterFetchTmdbDetails(
        tmdbId: Int,
        type: String,
        inputTitle: String? = null,
        inputSecondTitle: String? = null,
        onDone: (TmdbSearchResult, List<Season>) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingTmdb = true) }
            enrichTmdbDetailsInternal(tmdbId, type, inputTitle, inputSecondTitle, fetchSeasons = true)
                .onSuccess { (finalDetails, seasons) ->
                    _uiState.update { it.copy(isSearchingTmdb = false) }
                    onDone(finalDetails, seasons)
                }.onFailure { err ->
                    _uiState.update { it.copy(isSearchingTmdb = false) }
                    showToast("Master Fetch failed: ${err.message}")
                }
        }
    }

    fun masterFetchTmdbDetails(tmdbId: Int, type: String, onDone: (TmdbSearchResult, List<Season>) -> Unit) =
        masterFetchTmdbDetails(tmdbId, type, null, null, onDone)

    fun masterFetchByImdb(
        imdbUrlOrId: String,
        forceType: String? = null,
        inputTitle: String? = null,
        inputSecondTitle: String? = null,
        onDone: (TmdbSearchResult, List<Season>) -> Unit
    ) {
        val raw = imdbUrlOrId.trim()
        if (raw.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingTmdb = true) }
            val numericId = Regex("^\\d+$").find(raw)?.value?.toIntOrNull()
            if (numericId != null) {
                val primaryType = if (forceType == "series" || forceType == "tv") "tv" else "movie"
                val firstTry = enrichTmdbDetailsInternal(numericId, primaryType, inputTitle, inputSecondTitle)
                if (firstTry.isSuccess) {
                    val (d, s) = firstTry.getOrThrow()
                    _uiState.update { it.copy(isSearchingTmdb = false) }
                    onDone(d, s)
                    return@launch
                }
                if (forceType == null || forceType == "all") {
                    val altType = if (primaryType == "movie") "tv" else "movie"
                    val secondTry = enrichTmdbDetailsInternal(numericId, altType, inputTitle, inputSecondTitle)
                    if (secondTry.isSuccess) {
                        val (d, s) = secondTry.getOrThrow()
                        _uiState.update { it.copy(isSearchingTmdb = false) }
                        onDone(d, s)
                        return@launch
                    }
                }
                _uiState.update { it.copy(isSearchingTmdb = false) }
                showToast("TMDB ID $numericId not found")
                return@launch
            }

            ApiClient.findTmdbByImdb(raw, forceType).onSuccess { found ->
                enrichTmdbDetailsInternal(found.id, found.type, inputTitle, inputSecondTitle)
                    .onSuccess { (d, s) ->
                        _uiState.update { it.copy(isSearchingTmdb = false) }
                        onDone(d, s)
                    }.onFailure { err ->
                        _uiState.update { it.copy(isSearchingTmdb = false) }
                        showToast("Master Fetch failed: ${err.message}")
                    }
            }.onFailure { err ->
                _uiState.update { it.copy(isSearchingTmdb = false) }
                showToast("IMDb lookup failed: ${err.message}")
            }
        }
    }

    fun masterFetchByImdb(imdbUrlOrId: String, forceType: String? = null, onDone: (TmdbSearchResult, List<Season>) -> Unit) =
        masterFetchByImdb(imdbUrlOrId, forceType, null, null, onDone)

    fun masterFetchByImdb(imdbUrlOrId: String, onDone: (TmdbSearchResult, List<Season>) -> Unit) =
        masterFetchByImdb(imdbUrlOrId, null, null, null, onDone)

    fun findYoutubeTrailer(title: String, onResult: (String, String?) -> Unit) {
        if (title.isBlank()) return
        val key = "yt_search"
        viewModelScope.launch {
            setBusyKey(key, true)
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
            setBusyKey(key, false)
        }
    }

    fun findYoutubeTrailer(title: String, onResult: (String) -> Unit) = findYoutubeTrailer(title) { url, _ -> onResult(url) }

    fun fetchYoutubeTitleForUrl(url: String, onResult: (String) -> Unit) {
        if (url.isBlank()) return
        val key = "yt_title_$url"
        viewModelScope.launch {
            setBusyKey(key, true)
            val ytTitle = ApiClient.fetchYoutubeVideoTitle(url)
            if (!ytTitle.isNullOrBlank()) {
                onResult(ytTitle)
                showToast("Fetched YouTube title: $ytTitle")
            } else {
                showToast("Could not fetch YouTube video title")
            }
            setBusyKey(key, false)
        }
    }

    fun fetchImdbDetails(imdbUrlOrId: String, onResult: (title: String?, overview: String?, runtime: String?, genres: List<String>) -> Unit) {
        if (imdbUrlOrId.isBlank()) return
        val key = "imdb_fetch"
        viewModelScope.launch {
            setBusyKey(key, true)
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
            setBusyKey(key, false)
        }
    }

    fun detectLinkMetadataOnBlur(url: String, onDetected: (LinkCheckResult) -> Unit) {
        if (url.isBlank()) return
        val key = "detect_$url"
        viewModelScope.launch {
            setBusyKey(key, true)
            ApiClient.checkLinkHealth(url, force = false).onSuccess { onDetected(it) }
            setBusyKey(key, false)
        }
    }

    fun shortenLinkTinyUrl(url: String, onResult: (String) -> Unit) {
        if (url.isBlank()) return
        val key = "shorten_$url"
        viewModelScope.launch {
            setBusyKey(key, true)
            ApiClient.shortenTinyUrl(url).onSuccess { short ->
                onResult(short)
                showToast("Shortened with TinyURL")
            }.onFailure { err -> showToast("TinyURL failed: ${err.message}") }
            setBusyKey(key, false)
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
            val genresList = _uiState.value.genres
            val langsList = _uiState.value.languages
            val sem = Semaphore(5)
            val updatedList = java.util.Collections.synchronizedList(mutableListOf<ContentItem>())
            val doneCounter = java.util.concurrent.atomic.AtomicInteger(0)

            coroutineScope {
                items.map { item ->
                    async {
                        sem.withPermit {
                            _uiState.update { st ->
                                st.copy(batchFetchStatusMap = st.batchFetchStatusMap + (item.id to "Processing"))
                            }
                            val res = searchTmdbRankedInternal(
                                query = item.title,
                                type = if (item.type == "series") "tv" else "movie",
                                year = item.year.takeIf { it > 1900 },
                                secondTitle = item.secondTitle
                            )
                            val match = res.firstOrNull { kotlin.math.abs(it.year - item.year) <= 3 } ?: res.firstOrNull()
                            if (match != null) {
                                var details = ApiClient.getTmdbFullDetails(match.id, item.type).getOrNull() ?: match
                                if (prefs.fetchTrailer && item.trailerUrl.isBlank() && details.trailerUrl.isNullOrBlank()) {
                                    val kc = ApiClient.fetchKinocheckTrailer(match.id, item.type)
                                    if (kc != null) {
                                        details = details.copy(trailerUrl = kc.first, trailerTitle = kc.second)
                                    } else {
                                        val yt = ApiClient.searchYoutubeOptions(details.title, details.type).firstOrNull()
                                        if (yt != null) details = details.copy(trailerUrl = yt.url, trailerTitle = yt.title)
                                    }
                                }
                                if (prefs.fetchImdbRating && item.imdbRating.isNullOrBlank() && !details.imdbId.isNullOrBlank()) {
                                    ApiClient.fetchOmdbRating(details.imdbId!!)?.let {
                                        details = details.copy(voteAverage = it)
                                    }
                                }
                                val matchedGenres = details.genres.mapNotNull { ChunkCodec.findMatchingGenreId(it, genresList) }.distinct()
                                val matchedLangs = details.languages.mapNotNull { ChunkCodec.findMatchingLanguageId(it, langsList) }.distinct()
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
                                                val mergedExistingEps = ex.episodes.map { ep ->
                                                    val fEp = ft.episodes.find { it.episodeNumber == ep.episodeNumber }
                                                    if (fEp != null) {
                                                        ep.copy(
                                                            duration = ep.duration.ifBlank { fEp.duration },
                                                            airDate = if (prefs.airDates) ep.airDate.ifBlank { fEp.airDate } else ep.airDate,
                                                            description = ep.description.ifBlank { fEp.description }
                                                        )
                                                    } else ep
                                                }
                                                val combinedEps = if (prefs.addUpcomingEpisodes) {
                                                    (mergedExistingEps + ft.episodes.filter { !exEps.containsKey(it.episodeNumber) }).sortedBy { it.episodeNumber }
                                                } else mergedExistingEps
                                                ex.copy(
                                                    year = ex.year ?: ft.year,
                                                    airDate = if (prefs.airDates && ex.airDate.isBlank()) ft.airDate else ex.airDate,
                                                    trailerUrl = ex.trailerUrl.ifBlank { ft.trailerUrl },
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
                                    secondTitle = if (prefs.fetchSecondTitle && item.secondTitle.isNullOrBlank()) details.secondTitle else item.secondTitle,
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
                            val completed = doneCounter.incrementAndGet()
                            _uiState.update { st -> st.copy(batchFetchProgress = completed to items.size) }
                        }
                    }
                }.awaitAll()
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

    fun batchFetchLinks(items: List<ContentItem>) {
        if (items.isEmpty() || _uiState.value.isBatchFetching) return
        viewModelScope.launch {
            val initStatuses = items.associate { it.id to "Pending" }
            _uiState.update {
                it.copy(
                    isBatchFetching = true,
                    batchFetchProgress = 0 to items.size,
                    batchFetchStatusMap = initStatuses,
                    linkCheckerLogs = listOf("Starting Batch Fetch Links for ${items.size} selected item(s)...")
                )
            }
            val sem = Semaphore(3)
            val reviewResults = java.util.Collections.synchronizedList(mutableListOf<BatchReviewItem>())
            val doneCounter = java.util.concurrent.atomic.AtomicInteger(0)

            coroutineScope {
                items.mapIndexed { idx, item ->
                    async {
                        sem.withPermit {
                            _uiState.update { st ->
                                st.copy(batchFetchStatusMap = st.batchFetchStatusMap + (item.id to "Processing"))
                            }
                            val wf = executeWaterfallSearchInternal(
                                cleanTitle = item.title,
                                year = item.year.takeIf { it > 1900 },
                                type = item.type,
                                stopAfterFound = false,
                                secondTitle = item.secondTitle
                            )
                            val foundAny = wf.links.isNotEmpty()
                            val curState = _uiState.value
                            val mappedLangIds = (item.languageIds + wf.detectedLanguages.mapNotNull { lName ->
                                ChunkCodec.findMatchingLanguageId(lName, curState.languages)
                            }).distinct()
                            val mappedQualityId = wf.printQuality?.let { pq ->
                                ChunkCodec.findMatchingQualityId(pq, curState.qualities)
                            } ?: item.qualityId
                            val groupedSeasons = if (item.type == "series" && wf.links.isNotEmpty()) {
                                val bySeason = wf.links.groupBy { it.season ?: 1 }
                                bySeason.entries.sortedBy { it.key }.map { (sNum, sLinks) ->
                                    val fullLinks = sLinks.filter { it.episode == null || it.isFullSeasonZip || it.isFullSeasonMkv }
                                    val epLinks = sLinks.filter { it.episode != null && !it.isFullSeasonZip && !it.isFullSeasonMkv }
                                    val episodes = epLinks.groupBy { it.episode!! }.entries.sortedBy { it.key }.map { (epNum, eLinks) ->
                                        Episode(
                                            id = "e${sNum}_${epNum}",
                                            episodeNumber = epNum,
                                            title = "Episode $epNum",
                                            links = eLinks
                                        )
                                    }
                                    val zipLinks = fullLinks.filter { it.isFullSeasonZip || it.url.contains(".zip", true) }
                                    val mkvLinks = fullLinks.filterNot { it.isFullSeasonZip || it.url.contains(".zip", true) }
                                    Season(
                                        id = "s$sNum",
                                        seasonNumber = sNum,
                                        title = "Season $sNum",
                                        year = item.year,
                                        isFullSeasonMkv = mkvLinks.isNotEmpty(),
                                        zipLinks = zipLinks,
                                        mkvLinks = mkvLinks,
                                        episodes = episodes
                                    )
                                }
                            } else emptyList()

                            val br = BatchReviewItem(
                                id = "bl_${item.id}_${System.currentTimeMillis()}_$idx",
                                originalQuery = "${item.title} (${item.year})",
                                sourceTitle = item.title,
                                title = item.title,
                                secondTitle = item.secondTitle,
                                year = item.year,
                                type = item.type,
                                imdbId = item.imdbLink?.let { Regex("""tt\d+""").find(it)?.value },
                                posterUrl = PosterUrlUtils.resolvePosterUrl(item.posterUrl, item.id, item.updatedAt),
                                backdropUrl = item.backdropUrl,
                                description = item.description,
                                cast = item.cast,
                                genreIds = item.genreIds,
                                languageIds = mappedLangIds,
                                qualityId = mappedQualityId,
                                runtime = item.runtime,
                                country = item.country,
                                imdbRating = item.imdbRating,
                                releaseDate = item.releaseDate,
                                trailerUrl = item.trailerUrl,
                                trailerTitle = item.trailerTitle,
                                sampleUrl = wf.sampleUrl ?: item.sampleUrl,
                                ottPlatform = item.ottPlatform,
                                subtitles = wf.subtitles || item.subtitles,
                                links = if (groupedSeasons.isNotEmpty()) emptyList() else wf.links,
                                seasons = groupedSeasons,
                                status = item.status,
                                isComplete = wf.isComplete,
                                providerUsed = wf.providerUsed,
                                isDuplicate = false,
                                existingContentId = item.id,
                                selected = foundAny
                            )
                            reviewResults.add(br)
                            _uiState.update { st ->
                                val completed = doneCounter.incrementAndGet()
                                st.copy(
                                    batchFetchProgress = completed to items.size,
                                    batchFetchStatusMap = st.batchFetchStatusMap + (item.id to if (foundAny) "Updated" else "No Links")
                                )
                            }
                        }
                    }
                }.awaitAll()
            }
            val orderedReview = reviewResults.toList()
            _uiState.update { st ->
                st.copy(
                    isBatchFetching = false,
                    batchFetchProgress = null,
                    batchReviewItems = orderedReview,
                    showBatchReviewModal = orderedReview.isNotEmpty()
                )
            }
            showToast("Batch Link Fetch complete: ${orderedReview.count { it.links.isNotEmpty() || it.seasons.isNotEmpty() }}/${items.size} found links")
        }
    }

    // ==================== QUALITY UPGRADE ALERTS ====================

    fun scanQualityUpgrades(scanAllContent: Boolean = false) {
        val stVal = _uiState.value
        val candidates = stVal.contentList.filter { item ->
            if (item.type != "movie") return@filter false
            if (scanAllContent) return@filter true
            val qName = stVal.qualities.firstOrNull { it.id == item.qualityId }?.name.orEmpty()
            val text = ("$qName ${item.title} ${item.movieLinks.joinToString(" ") { "${it.name} ${it.url}" }}").lowercase(Locale.US)
            val digitalRegex = Regex("""\b(web-?dl|web-?rip|bluray|blu-?ray|bdrip|brrip|hd-?rip)\b""", RegexOption.IGNORE_CASE)
            val lowPrintRegex = Regex("""\b(cam|camrip|hdcam|predvd|pre-?dvd|telesync|hdts|hdtc|v2-?hdtc|hq-?hdtc|dvdscr|dvdrip)\b""", RegexOption.IGNORE_CASE)
            val hasDigital = digitalRegex.containsMatchIn(text) || Regex("""\b(1080p|2160p|4k)\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)
            val isLowPrint = lowPrintRegex.containsMatchIn(text) && !hasDigital
            item.movieLinks.isEmpty() || isLowPrint
        }.take(if (scanAllContent) 80 else 60)
        if (candidates.isEmpty()) {
            showToast("No CAM / low-quality items found in catalog")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningUpgrades = true, upgradeCandidates = emptyList()) }
            val sem = Semaphore(4)
            val found = java.util.Collections.synchronizedList(mutableListOf<UpgradeCandidate>())
            coroutineScope {
                candidates.map { c ->
                    async {
                        sem.withPermit {
                            val wf = executeWaterfallSearchInternal(
                                cleanTitle = c.title,
                                year = c.year.takeIf { it > 1900 },
                                type = "movie",
                                stopAfterFound = false,
                                secondTitle = c.secondTitle
                            )
                            val pqLower = wf.printQuality?.lowercase(Locale.US).orEmpty()
                            val isDigitalFound = wf.hasHdVersion && !Regex("""\b(cam|predvd|hdtc|hdts|hdcam)\b""").containsMatchIn(pqLower)
                            if (wf.links.isNotEmpty() && isDigitalFound) {
                                val qSummary = listOfNotNull(
                                    if (wf.has480p) "480p" else null,
                                    if (wf.has720p) "720p" else null,
                                    if (wf.has1080p) "1080p" else null,
                                    if (wf.has2160p) "4K" else null
                                ).joinToString(" • ")
                                val libQ = stVal.qualities.firstOrNull { it.id == c.qualityId }?.name.orEmpty()
                                found.add(
                                    UpgradeCandidate(
                                        content = c,
                                        currentMaxQuality = if (c.movieLinks.isEmpty()) "Missing" else libQ.ifBlank { "CAM / SD" },
                                        currentLinksCount = c.movieLinks.size,
                                        newLinks = wf.links,
                                        newProvider = wf.providerUsed,
                                        newQualitySummary = qSummary.ifBlank { wf.printQuality ?: "HD" },
                                        detectedLanguages = wf.detectedLanguages,
                                        printQuality = wf.printQuality,
                                        subtitles = wf.subtitles,
                                        sampleUrl = wf.sampleUrl
                                    )
                                )
                                _uiState.update { st -> st.copy(upgradeCandidates = found.toList()) }
                            }
                        }
                    }
                }.awaitAll()
            }
            _uiState.update { it.copy(isScanningUpgrades = false, upgradeCandidates = found.toList()) }
            showToast("Found ${found.size} HD upgrade(s)")
        }
    }

    fun rescanSingleUpgradeCandidate(item: ContentItem) {
        viewModelScope.launch {
            showToast("Re-scanning ${item.title}...")
            val wf = executeWaterfallSearchInternal(
                cleanTitle = item.title,
                year = item.year.takeIf { it > 1900 },
                type = item.type,
                stopAfterFound = false,
                secondTitle = item.secondTitle
            )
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

    private val directLinkCache = ConcurrentHashMap<String, Pair<String, Long>>()

    private suspend fun extractAndProcessShareUrl(rawUrl: String): String {
        if (rawUrl.isBlank() || rawUrl.lowercase(Locale.US).contains("<html")) return ""
        var direct = rawUrl.trim()
        if (ChunkCodec.isExtractableLink(direct)) {
            val now = System.currentTimeMillis()
            val cached = directLinkCache[direct]
            if (cached != null && (now - cached.second) < 30 * 60 * 1000L && !ChunkCodec.isExtractableLink(cached.first)) {
                direct = cached.first
            } else {
                val res = ApiClient.extractHubCloudDirectLink(direct).getOrNull()
                var resolved = res?.optString("url").orEmpty()
                if (resolved.isBlank() || resolved == direct || ChunkCodec.isExtractableLink(resolved)) {
                    val candArr = res?.optJSONArray("candidates")
                    if (candArr != null) {
                        var pixelHref: String? = null
                        var nonExtractHref: String? = null
                        for (i in 0 until candArr.length()) {
                            val c = candArr.optJSONObject(i) ?: continue
                            val href = c.optString("href")
                            val txt = c.optString("text")
                            if (href.isNotBlank() && (ChunkCodec.isPixeldrainUrl(href) || txt.contains("pixel", true))) {
                                pixelHref = href
                                break
                            }
                            if (nonExtractHref == null && href.isNotBlank() && !ChunkCodec.isExtractableLink(href) && !href.contains("hubcloud", true)) {
                                nonExtractHref = href
                            }
                        }
                        resolved = pixelHref ?: nonExtractHref ?: resolved
                    }
                }
                if (resolved.startsWith("http") && resolved != direct && !ChunkCodec.isExtractableLink(resolved)) {
                    directLinkCache[direct] = resolved to now
                    direct = resolved
                } else {
                    directLinkCache.remove(direct)
                }
            }
        }
        if (ChunkCodec.isExtractableLink(direct)) return direct
        if (ChunkCodec.isPixeldrainUrl(direct) || direct.contains("t.me", true)) return direct
        if (direct.length > 100) {
            val aliasPrefix = ChunkCodec.getTinyUrlAliasPrefix(_uiState.value.appSettings.supportNumber)
            val short = ApiClient.shortenTinyUrl(direct, "${aliasPrefix}_${(100..999).random()}").getOrNull()
                ?: ApiClient.shortenTinyUrl(direct).getOrNull()
            if (!short.isNullOrBlank() && short.startsWith("http") && !short.lowercase(Locale.US).contains("<html")) {
                return short
            }
        }
        return direct
    }

    fun checkShareMissingReason(content: ContentItem, whatsappMode: Boolean): String? {
        val missing = mutableListOf<String>()
        if (content.runtime.isNullOrBlank()) missing.add("Runtime")
        if (content.releaseDate.isNullOrBlank()) missing.add("Release Date")
        if (content.genreIds.isEmpty()) missing.add("Genres")
        if (whatsappMode) {
            if (content.country.isNullOrBlank()) missing.add("Country")
            if (content.languageIds.isEmpty()) missing.add("Languages")
        }
        if (content.type == "series") {
            val missingEps = content.seasons.any { s ->
                s.episodes.any { it.duration.isBlank() || it.airDate.isBlank() }
            }
            if (missingEps) missing.add("Episode durations / air dates")
        }
        return if (missing.isEmpty()) null else "Missing: ${missing.joinToString(", ")}"
    }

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
                    (s?.zipLinks.orEmpty() + s?.mkvLinks.orEmpty() + s?.episodes?.flatMap { it.links }.orEmpty()).take(12)
                }
                else -> content.seasons.flatMap { it.zipLinks + it.mkvLinks }.take(10)
            }
            val out = coroutineScope {
                rawLinks.filter { it.url.isNotBlank() }.map { lnk ->
                    async {
                        val resolved = extractAndProcessShareUrl(lnk.url)
                        val label = listOfNotNull(lnk.name.ifBlank { null }, if (lnk.size.isNotBlank()) "${lnk.size}${lnk.unit}" else null)
                            .joinToString(" ")
                            .ifBlank { "Download Link" }
                        label to resolved
                    }
                }.awaitAll()
            }
            onReady(out)
        }
    }

    fun prepareContentShareMultiSeason(
        content: ContentItem,
        selectedSeasons: Set<Int>,
        whatsappMode: Boolean,
        allowAutoEnrich: Boolean = true,
        onReady: (SharePrepResult) -> Unit
    ) {
        viewModelScope.launch {
            showToast("Preparing share message...")
            val missingReason = checkShareMissingReason(content, whatsappMode)
            var workingContent = content

            val tmdbTask = if (missingReason != null && allowAutoEnrich) {
                async {
                    var tmdbMatch: TmdbSearchResult? = null
                    val imdbTt = content.imdbLink?.let { Regex("""tt\d+""").find(it)?.value }
                    if (!imdbTt.isNullOrBlank()) {
                        tmdbMatch = ApiClient.findTmdbByImdb(imdbTt, content.type).getOrNull()
                    }
                    if (tmdbMatch == null) {
                        tmdbMatch = searchTmdbRankedInternal(
                            content.title,
                            if (content.type == "series") "tv" else "movie",
                            content.year.takeIf { it > 1900 },
                            content.secondTitle
                        ).firstOrNull()
                    }
                    if (tmdbMatch != null) {
                        var details = ApiClient.getTmdbFullDetails(tmdbMatch.id, tmdbMatch.type).getOrNull() ?: tmdbMatch
                        if (!details.imdbId.isNullOrBlank()) {
                            ApiClient.fetchOmdbRating(details.imdbId!!)?.let { details = details.copy(voteAverage = it) }
                        }
                        val fetchedSeasons = if (content.type == "series") {
                            ApiClient.getTmdbTvSeasons(tmdbMatch.id).getOrDefault(emptyList())
                        } else emptyList()
                        details to fetchedSeasons
                    } else null
                }
            } else null

            val urlMap = ConcurrentHashMap<String, String>()
            coroutineScope {
                val urlsToResolve = buildList {
                    if (!content.sampleUrl.isNullOrBlank()) add(content.sampleUrl)
                    if (content.type == "movie") {
                        addAll(content.movieLinks.map { it.url })
                    } else {
                        val seasons = content.seasons.filter { selectedSeasons.isEmpty() || selectedSeasons.contains(it.seasonNumber) }
                        seasons.forEach { s ->
                            addAll(s.zipLinks.map { it.url })
                            addAll(s.mkvLinks.map { it.url })
                            s.episodes.forEach { ep -> addAll(ep.links.map { it.url }) }
                        }
                    }
                }.filter { it.isNotBlank() }.distinct()

                urlsToResolve.map { raw ->
                    async {
                        urlMap[raw] = extractAndProcessShareUrl(raw)
                    }
                }.awaitAll()
            }

            if (tmdbTask != null) {
                val fetchedPair = tmdbTask.await()
                if (fetchedPair == null) {
                    onReady(
                        SharePrepResult(
                            updatedContent = workingContent,
                            missingFieldsPrompt = true,
                            missingReason = missingReason.orEmpty()
                        )
                    )
                    return@launch
                }
                val (details, fetchedSeasons) = fetchedPair
                val genresList = _uiState.value.genres
                val langsList = _uiState.value.languages
                val mergedGenres = if (workingContent.genreIds.isEmpty()) {
                    details.genres.mapNotNull { ChunkCodec.findMatchingGenreId(it, genresList) }.distinct()
                } else workingContent.genreIds
                val mergedLangs = if (workingContent.languageIds.isEmpty()) {
                    details.languages.mapNotNull { ChunkCodec.findMatchingLanguageId(it, langsList) }.distinct()
                } else workingContent.languageIds
                val mergedSeasons = if (workingContent.type == "series" && fetchedSeasons.isNotEmpty()) {
                    workingContent.seasons.map { s ->
                        val fs = fetchedSeasons.find { it.seasonNumber == s.seasonNumber }
                        if (fs != null) {
                            val existingEps = s.episodes.map { ep ->
                                val fep = fs.episodes.find { it.episodeNumber == ep.episodeNumber }
                                if (fep != null) {
                                    ep.copy(
                                        duration = ep.duration.ifBlank { fep.duration },
                                        airDate = ep.airDate.ifBlank { fep.airDate },
                                        description = ep.description.ifBlank { fep.description }
                                    )
                                } else ep
                            }.toMutableList()
                            fs.episodes.forEach { fep ->
                                if (existingEps.none { it.episodeNumber == fep.episodeNumber }) {
                                    existingEps.add(fep.copy(id = "ep_tmdb_${s.seasonNumber}_${fep.episodeNumber}", isUpcoming = true))
                                }
                            }
                            s.copy(episodes = existingEps.sortedBy { it.episodeNumber })
                        } else s
                    }
                } else workingContent.seasons

                workingContent = workingContent.copy(
                    description = workingContent.description.ifBlank { details.overview },
                    runtime = workingContent.runtime?.takeIf { it.isNotBlank() } ?: details.runtime,
                    releaseDate = workingContent.releaseDate?.takeIf { it.isNotBlank() } ?: details.releaseDate,
                    imdbRating = workingContent.imdbRating?.takeIf { it.isNotBlank() } ?: details.voteAverage,
                    country = workingContent.country?.takeIf { it.isNotBlank() } ?: details.country,
                    posterUrl = workingContent.posterUrl.ifBlank { details.posterUrl },
                    genreIds = mergedGenres,
                    languageIds = mergedLangs,
                    seasons = mergedSeasons
                )
            }

            if (whatsappMode && workingContent.country.isNullOrBlank() && workingContent.languageIds.isEmpty()) {
                onReady(
                    SharePrepResult(
                        updatedContent = workingContent,
                        missingFieldsPrompt = true,
                        missingReason = "Country or Language is required for WhatsApp sharing."
                    )
                )
                return@launch
            }

            val qName = _uiState.value.qualities.find { it.id == workingContent.qualityId }?.name
            val langs = _uiState.value.languages.filter { workingContent.languageIds.contains(it.id) }.map { it.name }
            val genres = _uiState.value.genres.filter { workingContent.genreIds.contains(it.id) }.map { it.name }
            val pairList = if (workingContent.type == "movie") {
                workingContent.movieLinks.filter { it.url.isNotBlank() }.map { l ->
                    val label = listOfNotNull(l.name.ifBlank { null }, if (l.size.isNotBlank()) "${l.size}${l.unit}" else null)
                        .joinToString(" ").ifBlank { "Download Link" }
                    label to (urlMap[l.url] ?: l.url)
                }
            } else emptyList()

            val msg = ChunkCodec.formatShareMessage(
                item = workingContent,
                shortenedLinks = pairList,
                qualityName = qName,
                languageNames = langs,
                genreNames = genres,
                whatsappMode = whatsappMode,
                selectedSeasonNumbers = selectedSeasons,
                shortenedUrlMap = urlMap,
                headerText = _uiState.value.appSettings.headerText,
                supportNumber = _uiState.value.appSettings.supportNumber
            )
            onReady(
                SharePrepResult(
                    formattedText = msg,
                    urlMap = urlMap,
                    updatedContent = workingContent,
                    missingFieldsPrompt = false
                )
            )
        }
    }

    fun prepareContentShareMultiSeason(
        content: ContentItem,
        selectedSeasons: Set<Int>,
        whatsappMode: Boolean,
        onReady: (String, Map<String, String>) -> Unit
    ) {
        prepareContentShareMultiSeason(content, selectedSeasons, whatsappMode, allowAutoEnrich = true) { res ->
            onReady(res.formattedText, res.urlMap)
        }
    }

    fun buildContentNotificationPreview(content: ContentItem): Pair<String, String> {
        val st = _uiState.value
        val typeLabel = if (content.type == "series") "Series" else "Movie"
        val langNames = content.languageIds.mapNotNull { lid -> st.languages.find { it.id == lid }?.name }
        val pickedLang = when {
            langNames.size > 1 -> langNames[1]
            langNames.size == 1 -> langNames[0]
            else -> ""
        }
        val languageText = if (pickedLang.isNotBlank()) "$pickedLang " else ""
        val sec = content.secondTitle?.trim().orEmpty()
        val secondTitleText = if (sec.isNotBlank() &&
            !sec.equals(content.title.trim(), ignoreCase = true) &&
            ChunkCodec.isRomanized(sec)
        ) " – $sec" else ""
        val yearText = if (content.year > 0) " (${content.year})" else ""
        val typeEmoji = if (content.type == "series") "📺" else "🎬"
        val title = "$typeEmoji New $languageText$typeLabel Added: ${content.title}$secondTitleText$yearText"

        val genreNames = content.genreIds.mapNotNull { gid -> st.genres.find { it.id == gid }?.name }
        val qualityName = st.qualities.find { it.id == content.qualityId }?.name.orEmpty()
        val body = when {
            genreNames.isNotEmpty() -> {
                val qualSuffix = if (qualityName.isNotBlank()) " • ✨ $qualityName" else ""
                "🎭 ${genreNames.joinToString(", ")} $typeLabel$qualSuffix 🍿"
            }
            qualityName.isNotBlank() -> "✨ $qualityName $typeLabel • 🍿 Watch now on MovizNow!"
            content.description.isNotBlank() -> {
                val desc = content.description.take(100)
                "📝 $desc${if (content.description.length > 100) "..." else ""}"
            }
            else -> "🍿 Watch or download $typeLabel on MovizNow!"
        }
        return title to body
    }

    private suspend fun resolveContentEmailDescription(content: ContentItem, seedDescription: String? = null): String {
        val initial = seedDescription?.trim()?.takeIf { it.isNotBlank() }
            ?: content.description.trim().takeIf { it.isNotBlank() }
        if (initial != null) return initial
        val imdbMatch = content.imdbLink?.let { Regex("tt\\d+").find(it)?.value }
        if (!imdbMatch.isNullOrBlank()) {
            val fromImdb = ApiClient.findTmdbByImdb(imdbMatch, content.type)
                .getOrNull()?.overview?.trim()?.takeIf { it.isNotBlank() }
            if (fromImdb != null) return fromImdb
        }
        val fromTmdb = ApiClient.searchTmdb(content.title, if (content.type == "series") "tv" else "movie", content.year)
            .getOrNull()?.firstOrNull()?.overview?.trim()?.takeIf { it.isNotBlank() }
        return fromTmdb.orEmpty()
    }

    fun sendContentPushAlert(
        content: ContentItem,
        customTitle: String? = null,
        customBody: String? = null,
        targetAudience: String = "all",
        alsoSendEmail: Boolean = false,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        if (_uiState.value.isSendingContentPush) return
        val (defaultTitle, defaultBody) = buildContentNotificationPreview(content)
        val finalTitle = customTitle?.trim()?.takeIf { it.isNotBlank() } ?: defaultTitle
        val finalBody = customBody?.trim()?.takeIf { it.isNotBlank() } ?: defaultBody
        val buttonUrl = "/${if (content.type == "series") "series" else "movie"}/${content.id}"
        val adminEmail = _uiState.value.currentAdmin?.email ?: "Admin"
        val willSendEmail = alsoSendEmail && targetAudience != "guests"

        viewModelScope.launch {
            _uiState.update { it.copy(isSendingContentPush = true) }
            try {
                val cleanAudience = targetAudience.trim().lowercase(Locale.US).ifBlank { "all" }
                val notifId = "ntf_${System.currentTimeMillis()}_${(1000..9999).random()}"
                val createdAt = ChunkCodec.getNowUtcIso()
                val notif = AppNotification(
                    id = notifId,
                    title = finalTitle,
                    body = finalBody,
                    contentId = content.id,
                    posterUrl = PosterUrlUtils.resolvePosterUrl(content.posterUrl, content.id, content.updatedAt).ifBlank { null },
                    type = content.type,
                    targetAudience = cleanAudience,
                    buttonLabel = "▶ Watch Now",
                    buttonUrl = buttonUrl,
                    createdAt = createdAt,
                    createdBy = adminEmail,
                    sendFcm = true,
                    sendEmail = willSendEmail,
                    isFcmDisabled = false
                )
                val saved = runCatching {
                    repo.saveNotificationLocally(notif, sendFcm = true, sendEmail = willSendEmail)
                }.getOrNull()
                if (saved != null) {
                    _uiState.update { st ->
                        val nextHistory = listOf(saved) + st.notificationHistory.filterNot { it.id == saved.id }
                        st.copy(notificationHistory = nextHistory)
                    }
                }

                val fcmRes = ApiClient.sendNotification(
                    title = finalTitle,
                    body = finalBody,
                    targetAudience = cleanAudience,
                    targetUserIds = emptyList(),
                    posterUrl = content.posterUrl.ifBlank { null },
                    contentId = content.id,
                    contentType = content.type,
                    buttonLabel = "▶ Watch Now",
                    buttonUrl = buttonUrl,
                    sendFcm = true,
                    sendEmail = willSendEmail,
                    id = notifId,
                    createdAt = createdAt
                )

                val summaryParts = mutableListOf<String>()
                var allOk = true
                fcmRes.onSuccess { json ->
                    val srvSuccess = json.optBoolean("success", true)
                    val okCount = json.optInt("successfulUsers", json.optInt("successCount", 0))
                    val report = formatPushDeliveryReport(json, cleanAudience)
                    if (srvSuccess && okCount > 0) {
                        summaryParts.add(report)
                    } else {
                        allOk = false
                        summaryParts.add(report)
                    }
                }.onFailure { err ->
                    allOk = false
                    summaryParts.add("Push error: ${err.message}")
                }

                if (alsoSendEmail) {
                    if (cleanAudience == "guests") {
                        summaryParts.add("Email skipped (Guests have no email)")
                    } else {
                        val recipients = ChunkCodec.selectLeastActiveEmailUsers(
                            users = _uiState.value.users,
                            limit = 50,
                            requireNewContentPref = true
                        )
                        if (recipients.isNotEmpty()) {
                            val emailDesc = resolveContentEmailDescription(content).ifBlank { finalBody }
                            val qualName = _uiState.value.qualities.find { it.id == content.qualityId }?.name
                            ApiClient.sendMovieEmailNotification(
                                movieTitle = content.title,
                                secondTitle = content.secondTitle,
                                moviePoster = content.posterUrl,
                                movieDescription = emailDesc,
                                contentId = content.id,
                                contentType = content.type,
                                year = content.year,
                                quality = qualName,
                                recipientEmails = recipients.map { it.email.trim() },
                                targetUserIds = recipients.map { it.uid },
                                isManual = true,
                                smtpSettings = _uiState.value.appSettings.emailSettings,
                                explicitEmptyTargets = true
                            ).onSuccess { json ->
                                val cnt = json.optInt("count", recipients.size)
                                summaryParts.add("Email sent to $cnt")
                            }.onFailure { err ->
                                allOk = false
                                summaryParts.add("Email error: ${err.message}")
                            }
                        } else {
                            summaryParts.add("No eligible emails")
                        }
                    }
                }

                val msg = summaryParts.joinToString("\n").ifBlank { "Push notification sent for ${content.title}" }
                _uiState.update { it.copy(isSendingContentPush = false) }
                showToast(msg.lineSequence().firstOrNull()?.takeIf { it.isNotBlank() } ?: msg)
                onComplete?.invoke(allOk, msg)
            } catch (e: Exception) {
                _uiState.update { it.copy(isSendingContentPush = false) }
                val msg = "Push failed: ${e.message}"
                showToast(msg)
                onComplete?.invoke(false, msg)
            }
        }
    }

    fun sendContentEmailAlertTo50(content: ContentItem) {
        sendContentEmailAlertCustom(content, customDescription = null, allSubscribers = false)
    }

    fun sendContentEmailAlertCustom(
        content: ContentItem,
        customDescription: String? = null,
        allSubscribers: Boolean = false,
        customMessage: String? = null,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        if (_uiState.value.isSendingContentEmail) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingContentEmail = true) }
            try {
                val description = resolveContentEmailDescription(content, customDescription)
                val recipients = ChunkCodec.selectLeastActiveEmailUsers(
                    users = _uiState.value.users,
                    limit = if (allSubscribers) 0 else 50,
                    requireNewContentPref = true
                )
                if (recipients.isEmpty()) {
                    _uiState.update { it.copy(isSendingContentEmail = false) }
                    val msg = "No eligible email subscribers found"
                    showToast(msg)
                    onComplete?.invoke(false, msg)
                    return@launch
                }
                val qualName = _uiState.value.qualities.find { it.id == content.qualityId }?.name
                val batches = recipients.chunked(50)
                var totalSent = 0
                var failedBatches = 0
                var lastError: String? = null

                for (batch in batches) {
                    ApiClient.sendMovieEmailNotification(
                        movieTitle = content.title,
                        secondTitle = content.secondTitle,
                        moviePoster = content.posterUrl,
                        movieDescription = description,
                        contentId = content.id,
                        contentType = content.type,
                        year = content.year,
                        quality = qualName,
                        recipientEmails = batch.map { it.email.trim() },
                        targetUserIds = batch.map { it.uid },
                        customMessage = customMessage?.trim()?.takeIf { it.isNotBlank() },
                        isManual = true,
                        smtpSettings = _uiState.value.appSettings.emailSettings,
                        explicitEmptyTargets = true
                    ).onSuccess { json ->
                        totalSent += json.optInt("count", batch.size)
                    }.onFailure { err ->
                        failedBatches++
                        lastError = err.message
                    }
                }

                _uiState.update { it.copy(isSendingContentEmail = false) }
                val ok = failedBatches == 0
                val msg = when {
                    failedBatches == 0 && batches.size > 1 ->
                        "Email alert sent to $totalSent subscriber(s) across ${batches.size} batches"
                    failedBatches == 0 ->
                        "Email alert sent to $totalSent subscriber(s)"
                    totalSent > 0 ->
                        "Partial send: $totalSent sent, $failedBatches batch(es) failed (${lastError ?: "error"})"
                    else ->
                        lastError ?: "Email alert failed"
                }
                showToast(msg)
                onComplete?.invoke(ok, msg)
            } catch (e: Exception) {
                _uiState.update { it.copy(isSendingContentEmail = false) }
                val msg = e.message ?: "Email alert failed"
                showToast("Email alert failed: $msg")
                onComplete?.invoke(false, msg)
            }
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

    fun cancelCatalogLoad() {
        catalogLoadJob?.cancel()
        catalogLoadJob = null
        _uiState.update { it.copy(isLoadingCatalog = false) }
    }

    fun loadCatalogPosts(provider: String, query: String, page: Int = 1) {
        catalogLoadJob?.cancel()
        catalogLoadJob = viewModelScope.launch {
            val prevProvider = _uiState.value.catalogActiveProvider
            _uiState.update {
                it.copy(
                    isLoadingCatalog = true,
                    catalogError = null,
                    catalogPosts = if (!prevProvider.equals(provider, ignoreCase = true)) emptyList() else it.catalogPosts,
                    catalogActiveProvider = provider,
                    catalogActiveQuery = query,
                    catalogCurrentPage = page.coerceAtLeast(1)
                )
            }
            val d = _uiState.value.domainSettings
            val pLower = provider.lowercase(Locale.US)
            val domain = when {
                pLower.contains("filmygo") || pLower.contains("filmycab") -> d.filmygo
                pLower.contains("moviesdrive") || pLower.contains("mdrive") -> d.moviesdrive
                pLower.contains("hdhub4u") -> d.hdhub4u
                pLower.contains("skymovies") -> d.skymovies
                else -> d.filmyfly
            }
            ApiClient.scrapeProviderPostsPaged(provider, domain, query, page).onSuccess { paged ->
                val matched = matchCatalogPostsAgainstLibrary(paged.posts)
                _uiState.update {
                    it.copy(
                        isLoadingCatalog = false,
                        catalogError = null,
                        catalogPosts = matched,
                        catalogTotalFound = paged.totalFound,
                        catalogTotalPages = paged.totalPages,
                        catalogHasMore = paged.hasMore,
                        catalogCurrentPage = paged.page,
                        catalogActiveProvider = provider,
                        catalogActiveQuery = query
                    )
                }
            }.onFailure { err ->
                if (err is kotlinx.coroutines.CancellationException) throw err
                val msg = err.message?.takeIf { it.isNotBlank() } ?: "Failed to load $provider catalog"
                _uiState.update {
                    it.copy(
                        isLoadingCatalog = false,
                        catalogError = msg
                    )
                }
                showToast("Catalog load error: $msg")
            }
        }
    }

    private suspend fun matchCatalogPostsAgainstLibrary(posts: List<CatalogPostItem>): List<CatalogPostItem> =
        withContext(Dispatchers.Default) {
            val stVal = _uiState.value
            val titleIndex = LinkCheckerUtils.buildContentTitleIndex(stVal.contentList)
            posts.map { post ->
                val avail = LinkCheckerUtils.checkGalleryAvailability(
                    postTitle = post.title,
                    contentList = stVal.contentList,
                    qualities = stVal.qualities,
                    languages = stVal.languages,
                    titleIndex = titleIndex
                )
                post.copy(
                    isAvailableInLibrary = avail.isAvailable,
                    matchedContentId = avail.matchedContent?.id,
                    matchedContentTitle = avail.matchedContent?.title,
                    availabilityReason = avail.reason,
                    availabilityBadge = avail.badgeLabel,
                    matchedContentYear = avail.matchedContent?.year,
                    parsedTitle = avail.parsed.title.takeIf { it.isNotBlank() } ?: post.parsedTitle,
                    parsedSeason = avail.parsed.season ?: post.parsedSeason,
                    parsedEpisode = avail.parsed.episode ?: post.parsedEpisode
                )
            }
        }

    private fun scoreCheckedResult(r: LinkCheckResult, targetContent: ContentItem?): LinkCheckResult {
        val warnings = r.mismatchWarnings.toMutableList()
        var score = when {
            !r.ok -> 15
            r.hasPixeldrain -> 95
            else -> 82
        }
        if (targetContent != null && !r.fileName.isNullOrBlank()) {
            val parsedFn = LinkCheckerUtils.extractTitleAndYear(r.fileName)
            val parsedTarget = LinkCheckerUtils.extractTitleAndYear(targetContent.title)
            val matchesPrimary = LinkCheckerUtils.isPreciseTitleMatch(parsedFn.title.ifBlank { r.fileName }, parsedTarget.title.ifBlank { targetContent.title })
            val matchesSecondary = !targetContent.secondTitle.isNullOrBlank() &&
                LinkCheckerUtils.isPreciseTitleMatch(parsedFn.title.ifBlank { r.fileName }, targetContent.secondTitle)
            if (parsedFn.title.isNotBlank() && !matchesPrimary && !matchesSecondary) {
                warnings.add("Title mismatch vs '${targetContent.title}'")
                score -= 25
            }
            if (parsedFn.year != null && targetContent.year > 1900 && kotlin.math.abs(parsedFn.year - targetContent.year) > 1) {
                warnings.add("Year mismatch (${parsedFn.year} vs ${targetContent.year})")
                score -= 20
            }
        }
        if (r.isSample) {
            warnings.add("Sample Clip Detected")
        }
        if (r.statusLabel == "SMALL_FILE") {
            warnings.add("File smaller than 20 MB")
            score -= 40
        }
        val isRangeMkv = !r.isFullSeasonZip &&
            (r.isFullSeasonMkv || LinkCheckerUtils.isEpisodeRange("${r.fileName.orEmpty()} ${r.url}"))
        return r.copy(
            episode = if (isRangeMkv) null else r.episode,
            isFullSeasonMkv = isRangeMkv,
            confidenceScore = score.coerceIn(0, 100),
            mismatchWarnings = warnings.distinct()
        )
    }

    private data class UnwrappedUrlsResult(
        val directUrls: List<String>,
        val candidateMeta: Map<String, ExtractedLinkCandidate>,
        val allCandidates: List<ExtractedLinkCandidate>,
        val searchPosts: List<CatalogPostItem>,
        val totalFound: Int = 0,
        val totalPages: Int = 1,
        val hasMore: Boolean = false
    )

    /**
     * Unified Web recursive URL extraction:
     * Unwraps provider post URLs, MDrive archive URLs, HowBlogs, FilesDL, workers.dev, etc.
     * Applies LinkCheckerUtils.filterHitsForProvider when provider hits are extracted.
     */
    private suspend fun recursivelyExtractUrlsWebParity(
        initialUrls: List<String>,
        providerHint: String? = null,
        onLog: (String) -> Unit
    ): UnwrappedUrlsResult {
        val d = _uiState.value.domainSettings
        val processed = mutableSetOf<String>()
        val candidateMeta = mutableMapOf<String, ExtractedLinkCandidate>()
        val allCollectedCandidates = mutableListOf<ExtractedLinkCandidate>()
        var frontier = initialUrls.distinct()
        val finalDirect = mutableListOf<String>()
        var searchPosts: List<CatalogPostItem> = emptyList()
        var lastTotalFound = 0
        var lastTotalPages = 1
        var lastHasMore = false

        for (depth in 1..4) {
            val extractables = frontier.filter { u ->
                val normKey = ChunkCodec.normalizeUrl(u)
                ApiClient.isExtractableWrapperUrl(u, d) && !processed.contains(normKey)
            }
            val directNow = frontier.filterNot { u ->
                val normKey = ChunkCodec.normalizeUrl(u)
                ApiClient.isExtractableWrapperUrl(u, d) && !processed.contains(normKey)
            }
            finalDirect.addAll(directNow)
            if (extractables.isEmpty()) break

            onLog("[Pass $depth] Unwrapping ${extractables.size} provider/wrapper link(s)...")
            val nextFrontier = mutableListOf<String>()
            val sem = Semaphore(5)
            val responses = coroutineScope {
                extractables.take(24).map { targetUrl ->
                    async(Dispatchers.IO) {
                        sem.withPermit {
                            targetUrl to ApiClient.scrapeAnyProviderUrl(targetUrl, d).getOrNull()
                        }
                    }
                }.awaitAll()
            }

            for ((origUrl, resp) in responses) {
                processed.add(ChunkCodec.normalizeUrl(origUrl))
                if (resp == null) {
                    onLog("Failed to extract: ${origUrl.take(65)}")
                    continue
                }
                if (resp.isSearch && resp.posts.isNotEmpty()) {
                    searchPosts = resp.posts
                    lastTotalFound = resp.totalFound.coerceAtLeast(resp.posts.size)
                    lastTotalPages = resp.totalPages.coerceAtLeast(1)
                    lastHasMore = resp.hasMore
                    onLog("Detected ${resp.providerName} catalog/search page (${resp.posts.size} posts).")
                    continue
                }
                val validHits = resp.hits.filter { h ->
                    h.url.startsWith("http", true) &&
                        !h.url.contains("gdflix", true) &&
                        !ChunkCodec.isHubcloudRecoveryLink(h.url)
                }
                allCollectedCandidates.addAll(validHits)
                if (validHits.isNotEmpty()) {
                    val providerKey = providerHint?.takeIf { it.isNotBlank() } ?: resp.providerName
                    val providerFiltered = LinkCheckerUtils.filterHitsForProvider(providerKey, validHits, origUrl)
                        .ifEmpty { validHits }
                    // Prefer HubCloud/VCloud/HubDrive direct hits when mixed with junk mirrors (matching Web)
                    val hubHits = providerFiltered.filter { h ->
                        Regex("""(hubcloud|vcloud|hubdrive|drivehub|hubcdn|hblinks)""", RegexOption.IGNORE_CASE)
                            .containsMatchIn(h.url)
                    }
                    val wrapperHits = providerFiltered.filter { h ->
                        ApiClient.isExtractableWrapperUrl(h.url, d)
                    }
                    val chosenHits = when {
                        providerFiltered.size == 1 -> providerFiltered
                        hubHits.isNotEmpty() && wrapperHits.isEmpty() -> hubHits
                        hubHits.isNotEmpty() -> (hubHits + wrapperHits).distinctBy { ChunkCodec.normalizeUrl(it.url) }
                        else -> providerFiltered
                    }
                    onLog("${resp.providerName}: extracted ${chosenHits.size}/${validHits.size} candidate link(s)")
                    for (h in chosenHits) {
                        val normU = ChunkCodec.normalizeHubcloudDomain(h.url, d.hubcloud)
                        val enrichedCand = h.copy(url = normU, postUrl = h.postUrl ?: origUrl)
                        candidateMeta[normU] = enrichedCand
                        candidateMeta[ChunkCodec.normalizeUrl(normU)] = enrichedCand
                        if (!processed.contains(ChunkCodec.normalizeUrl(normU))) {
                            nextFrontier.add(normU)
                        }
                    }
                } else if (!resp.extractedUrl.isNullOrBlank() && resp.extractedUrl != origUrl) {
                    val normU = ChunkCodec.normalizeHubcloudDomain(resp.extractedUrl, d.hubcloud)
                    onLog("${resp.providerName}: unwrapped -> ${normU.take(65)}")
                    val prevMeta = candidateMeta[origUrl] ?: candidateMeta[ChunkCodec.normalizeUrl(origUrl)]
                    if (prevMeta != null) {
                        candidateMeta[normU] = prevMeta.copy(url = normU)
                        candidateMeta[ChunkCodec.normalizeUrl(normU)] = prevMeta.copy(url = normU)
                    }
                    if (!processed.contains(ChunkCodec.normalizeUrl(normU))) {
                        nextFrontier.add(normU)
                    }
                }
            }
            frontier = nextFrontier.distinctBy { ChunkCodec.normalizeUrl(it) }
            if (frontier.isEmpty()) break
        }
        finalDirect.addAll(frontier)

        val cleaned = finalDirect
            .map { ChunkCodec.normalizeHubcloudDomain(it.trim(), d.hubcloud) }
            .filter { it.startsWith("http", true) && !it.contains("gdflix", true) && !ChunkCodec.isHubcloudRecoveryLink(it) }
            .distinctBy { ChunkCodec.normalizeUrl(it) }
        return UnwrappedUrlsResult(
            directUrls = cleaned,
            candidateMeta = candidateMeta,
            allCandidates = allCollectedCandidates,
            searchPosts = searchPosts,
            totalFound = lastTotalFound,
            totalPages = lastTotalPages,
            hasMore = lastHasMore
        )
    }

    private fun attachLocationAndWarnings(
        results: List<LinkCheckResult>,
        targetContent: ContentItem?
    ): List<LinkCheckResult> {
        val stVal = _uiState.value
        val searchPool = if (targetContent != null) {
            listOf(targetContent) + stVal.contentList.filter { it.id != targetContent.id }
        } else {
            stVal.contentList
        }
        val located = results.map { rawRes ->
            // Web LinkCheckerModal.tsx:1360-1369 searches library location specifically for non-working links
            var next = rawRes
            if (!rawRes.ok) {
                for (c in searchPool) {
                    val loc = LinkCheckerUtils.searchLocationInContent(c, rawRes.url, rawRes.finalUrl)
                    if (loc != null) {
                        next = next.copy(
                            season = next.season ?: loc.season,
                            episode = next.episode ?: loc.episode,
                            isFullSeasonZip = next.isFullSeasonZip || loc.isFullSeasonZip,
                            isFullSeasonMkv = next.isFullSeasonMkv || loc.isFullSeasonMkv,
                            qualityLabel = next.qualityLabel ?: loc.qualityLabel,
                            linkName = loc.linkName,
                            locationName = loc.locationName
                        )
                        break
                    }
                }
                next = next.copy(locationTag = LinkCheckerUtils.getLocationTag(next))
            } else {
                next = next.copy(locationName = null, linkName = null, locationTag = LinkCheckerUtils.getLocationTag(next))
            }
            next
        }
        val scored = located.map { r ->
            val mismatchList = LinkCheckerUtils.buildMismatchWarnings(r, located, stVal.languages, stVal.qualities)
            scoreCheckedResult(r.copy(mismatchWarnings = (r.mismatchWarnings + mismatchList).distinct()), targetContent)
        }
        return LinkCheckerUtils.sortResultsByEpisodeAndQuality(scored)
    }

    fun inspectLinksInLinkChecker(rawText: String, targetContent: ContentItem? = null) {
        val stVal = _uiState.value
        val d = stVal.domainSettings
        val urls = Regex("""https?://[^\s"'<>]+""", RegexOption.IGNORE_CASE)
            .findAll(rawText)
            .map { ChunkCodec.normalizeHubcloudDomain(it.value.trimEnd('.', ',', ';', ')'), d.hubcloud) }
            .filterNot { ChunkCodec.isHubcloudRecoveryLink(it) || it.contains("gdflix", true) }
            .distinctBy { ChunkCodec.normalizeUrl(it) }
            .toList()
        if (urls.isEmpty()) {
            showToast("No valid URLs found to check")
            return
        }
        val rawTextMetaByNormUrl = urls.associateBy(
            keySelector = { ChunkCodec.normalizeUrl(it) },
            valueTransform = { u -> LinkCheckerUtils.detectMetadataForLink(rawText, u, stVal.languages, stVal.qualities) }
        )
        linkCheckerJob?.cancel()
        linkCheckerJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRunningLinkChecker = true,
                    linkCheckerResults = emptyList(),
                    linkCheckerLogs = listOf("Starting Web-unified inspection for ${urls.size} URL(s)...")
                )
            }
            val logAppend: (String) -> Unit = { msg ->
                _uiState.update { it.copy(linkCheckerLogs = (it.linkCheckerLogs + msg).takeLast(60)) }
            }

            // Phase 1: Recursive Provider / Wrapper Unwrapping (mdrive, moviesdrive, filmygo, hdhub4u, skymovies, filmyfly, howblogs, filesdl)
            val unwrapped = recursivelyExtractUrlsWebParity(urls, onLog = logAppend)
            val resolvedUrls = unwrapped.directUrls
            val contextMeta = unwrapped.candidateMeta
            if (unwrapped.searchPosts.isNotEmpty() && resolvedUrls.isEmpty()) {
                val matched = matchCatalogPostsAgainstLibrary(unwrapped.searchPosts)
                _uiState.update {
                    it.copy(
                        isRunningLinkChecker = false,
                        catalogError = null,
                        catalogPosts = matched,
                        catalogTotalFound = unwrapped.totalFound.coerceAtLeast(matched.size),
                        catalogTotalPages = unwrapped.totalPages.coerceAtLeast(1),
                        catalogHasMore = unwrapped.hasMore,
                        catalogCurrentPage = 1,
                        catalogAutoOpenExplorerSeq = it.catalogAutoOpenExplorerSeq + 1,
                        linkCheckerLogs = it.linkCheckerLogs + "Loaded ${matched.size} posts into Provider Explorer!"
                    )
                }
                showToast("Loaded ${matched.size} posts into Provider Explorer")
                return@launch
            }

            if (resolvedUrls.isEmpty()) {
                _uiState.update {
                    it.copy(
                        isRunningLinkChecker = false,
                        linkCheckerLogs = it.linkCheckerLogs + "No downloadable links found after extraction."
                    )
                }
                return@launch
            }

            logAppend("Verifying ${resolvedUrls.size} direct link(s) via HubCloud & LinkScanner...")
            // Phase 2: Concurrent Web-parity performFullLinkScan (6 parallel workers, incremental streaming)
            val collected = mutableListOf<LinkCheckResult>()
            val sem = Semaphore(6)
            for (chunk in resolvedUrls.chunked(6)) {
                val scanned = coroutineScope {
                    chunk.map { targetUrl ->
                        async(Dispatchers.IO) {
                            sem.withPermit {
                                val normKey = ChunkCodec.normalizeUrl(targetUrl)
                                val cand = contextMeta[targetUrl] ?: contextMeta[normKey]
                                val rawMeta = rawTextMetaByNormUrl[normKey]
                                val candSize = cand?.size?.takeIf { it.isNotBlank() }?.let { "$it ${cand.unit.ifBlank { "MB" }}" }
                                ApiClient.performFullLinkScan(
                                    url = targetUrl,
                                    force = false,
                                    contextTitle = cand?.fileName ?: cand?.title,
                                    contextSize = candSize,
                                    hubcloudDomain = d.hubcloud,
                                    languages = stVal.languages,
                                    qualities = stVal.qualities,
                                    expectedSize = cand?.size?.takeIf { it.isNotBlank() },
                                    expectedUnit = cand?.unit?.takeIf { it.isNotBlank() },
                                    extractedMeta = rawMeta
                                )
                            }
                        }
                    }.awaitAll()
                }
                collected.addAll(scanned)
                val finalSoFar = attachLocationAndWarnings(collected.toList(), targetContent)
                _uiState.update { it.copy(linkCheckerResults = finalSoFar) }
            }

            val finalResults = attachLocationAndWarnings(collected.toList(), targetContent)
            val okCount = finalResults.count { it.ok }
            val pdCount = finalResults.count { it.ok && it.hasPixeldrain }
            _uiState.update {
                it.copy(
                    isRunningLinkChecker = false,
                    linkCheckerResults = finalResults,
                    linkCheckerLogs = it.linkCheckerLogs + "Done: $okCount/${finalResults.size} working ($pdCount with Pixeldrain)."
                )
            }
        }
    }

    fun stopLinkChecker() {
        linkCheckerJob?.cancel()
        linkCheckerJob = null
        _uiState.update { it.copy(isRunningLinkChecker = false) }
    }

    fun clearLinkCheckerResults() {
        linkCheckerJob?.cancel()
        linkCheckerJob = null
        _uiState.update {
            it.copy(
                isRunningLinkChecker = false,
                linkCheckerResults = emptyList(),
                linkCheckerLogs = emptyList()
            )
        }
    }

    fun retryLinkCheckerUrls(urls: List<String>, targetContent: ContentItem? = null) {
        val stVal = _uiState.value
        val d = stVal.domainSettings
        val distinct = urls.map { it.trim() }.filter { it.startsWith("http", true) }.distinct()
        if (distinct.isEmpty()) {
            showToast("No URLs matching retry criteria")
            return
        }
        linkCheckerJob?.cancel()
        linkCheckerJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRunningLinkChecker = true,
                    linkCheckerLogs = it.linkCheckerLogs + "Force-retrying ${distinct.size} URL(s) (HubCloud direct-link + Pixeldrain rescue)..."
                )
            }
            val existingByUrl = _uiState.value.linkCheckerResults.associateBy { it.url }
            val refreshed = mutableListOf<LinkCheckResult>()
            val sem = Semaphore(6)
            for (batch in distinct.chunked(6)) {
                val scanned = coroutineScope {
                    batch.map { targetUrl ->
                        async(Dispatchers.IO) {
                            sem.withPermit {
                                val prev = existingByUrl[targetUrl]
                                ApiClient.performFullLinkScan(
                                    url = targetUrl,
                                    force = true,
                                    contextTitle = prev?.fileName,
                                    contextSize = prev?.fileSizeText,
                                    hubcloudDomain = d.hubcloud,
                                    languages = stVal.languages,
                                    qualities = stVal.qualities
                                )
                            }
                        }
                    }.awaitAll()
                }
                refreshed.addAll(scanned)
                val mapNow = refreshed.associateBy { it.url }
                val merged = _uiState.value.linkCheckerResults.map { old -> mapNow[old.url] ?: old }
                _uiState.update { st ->
                    st.copy(linkCheckerResults = attachLocationAndWarnings(merged, targetContent))
                }
            }
            _uiState.update { st ->
                st.copy(
                    isRunningLinkChecker = false,
                    linkCheckerLogs = st.linkCheckerLogs + "Retry done: ${refreshed.count { it.ok }}/${refreshed.size} working (${refreshed.count { it.hasPixeldrain }} Pixeldrain)."
                )
            }
        }
    }

    private fun buildBatchReviewItem(
        id: String,
        originalQuery: String,
        cleanTitle: String,
        year: Int?,
        wf: WaterfallSearchResult
    ): BatchReviewItem {
        val stateVal = _uiState.value
        val tmdb = wf.tmdbData
        val resolvedTitle = tmdb?.title?.ifBlank { cleanTitle } ?: cleanTitle
        val isSeriesQuery = Regex("(?i)\\b(s\\d{1,2}|season\\s*\\d+|e\\d{1,2}|complete\\s+series)\\b").containsMatchIn(originalQuery)
        val hasSeriesLinks = wf.links.any { it.season != null || it.episode != null || it.isFullSeasonZip || it.isFullSeasonMkv }
        val resolvedType = when {
            tmdb?.type == "series" -> "series"
            isSeriesQuery || hasSeriesLinks -> "series"
            else -> tmdb?.type ?: "movie"
        }

        val mappedGenreIds = (tmdb?.genres ?: emptyList()).mapNotNull { gName ->
            ChunkCodec.findMatchingGenreId(gName, stateVal.genres)
                ?: stateVal.genres.firstOrNull { it.name.contains(gName, true) || gName.contains(it.name, true) }?.id
        }.distinct()

        val allLangLabels = (wf.detectedLanguages + (tmdb?.languages ?: emptyList())).distinct()
        val mappedLanguageIds = allLangLabels.mapNotNull { lName ->
            ChunkCodec.findMatchingLanguageId(lName, stateVal.languages)
                ?: stateVal.languages.firstOrNull {
                    it.name.equals(lName, true) ||
                        lName.contains(it.name, true) ||
                        (it.name.equals("Hindi", true) && lName.contains("dual", true))
                }?.id
        }.distinct()

        val mappedQualityId = wf.printQuality?.let { pq ->
            ChunkCodec.findMatchingQualityId(pq, stateVal.qualities)
                ?: stateVal.qualities.firstOrNull {
                    it.name.equals(pq, true) || it.name.contains(pq, true) || pq.contains(it.name, true)
                }?.id
        }

        val groupedSeasons = if (resolvedType == "series" && hasSeriesLinks) {
            val bySeason = wf.links.groupBy { it.season ?: 1 }
            bySeason.entries.sortedBy { it.key }.map { (sNum, sLinks) ->
                val fullLinks = sLinks.filter { it.episode == null || it.isFullSeasonZip || it.isFullSeasonMkv }
                val epLinks = sLinks.filter { it.episode != null && !it.isFullSeasonZip && !it.isFullSeasonMkv }
                val episodes = epLinks.groupBy { it.episode!! }.entries.sortedBy { it.key }.map { (epNum, eLinks) ->
                    Episode(
                        id = "e${sNum}_${epNum}",
                        episodeNumber = epNum,
                        title = "Episode $epNum",
                        links = eLinks
                    )
                }
                val zipLinks = fullLinks.filter { it.isFullSeasonZip || it.url.contains(".zip", true) }
                val mkvLinks = fullLinks.filterNot { it.isFullSeasonZip || it.url.contains(".zip", true) }
                Season(
                    id = "s$sNum",
                    seasonNumber = sNum,
                    title = "Season $sNum",
                    year = tmdb?.year ?: year,
                    isFullSeasonMkv = mkvLinks.isNotEmpty(),
                    zipLinks = zipLinks,
                    mkvLinks = mkvLinks,
                    episodes = episodes
                )
            }
        } else emptyList()

        val targetYear = tmdb?.year ?: year
        val dup = stateVal.contentList.firstOrNull { c ->
            val matchTitle = LinkCheckerUtils.isPreciseTitleMatch(resolvedTitle, c.title) ||
                (!c.secondTitle.isNullOrBlank() && LinkCheckerUtils.isPreciseTitleMatch(resolvedTitle, c.secondTitle))
            if (!matchTitle) return@firstOrNull false
            if (targetYear == null || targetYear <= 1900) return@firstOrNull true
            val years = buildList {
                if (c.year > 1900) add(c.year)
                c.seasons.forEach { s -> s.year?.let { add(it) } }
            }
            years.isEmpty() || years.any { kotlin.math.abs(it - targetYear) <= 1 }
        }
        return BatchReviewItem(
            id = id,
            originalQuery = originalQuery,
            sourceTitle = resolvedTitle,
            title = resolvedTitle,
            secondTitle = tmdb?.secondTitle,
            year = tmdb?.year ?: year ?: 2026,
            type = resolvedType,
            imdbId = tmdb?.imdbId,
            tmdbId = tmdb?.id,
            posterUrl = tmdb?.posterUrl.orEmpty(),
            backdropUrl = tmdb?.backdropUrl,
            description = tmdb?.overview.orEmpty(),
            cast = tmdb?.cast.orEmpty(),
            genreIds = mappedGenreIds,
            languageIds = mappedLanguageIds,
            qualityId = mappedQualityId,
            runtime = tmdb?.runtime,
            country = tmdb?.country,
            imdbRating = tmdb?.voteAverage,
            releaseDate = tmdb?.releaseDate,
            trailerUrl = tmdb?.trailerUrl.orEmpty(),
            trailerTitle = tmdb?.trailerTitle,
            sampleUrl = wf.sampleUrl,
            ottPlatform = tmdb?.ottPlatform,
            subtitles = wf.subtitles,
            links = if (groupedSeasons.isNotEmpty()) emptyList() else wf.links,
            seasons = groupedSeasons,
            isComplete = wf.isComplete,
            providerUsed = wf.providerUsed,
            isDuplicate = dup != null,
            existingContentId = dup?.id,
            yearWarning = (year != null && tmdb != null && kotlin.math.abs(tmdb.year - year) > 1),
            selected = wf.links.isNotEmpty()
        )
    }

    fun runWaterfallBatchImport(queriesRaw: String) {
        val lines = queriesRaw.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return
        val isSingleTitle = lines.size == 1
        linkCheckerJob?.cancel()
        linkCheckerJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRunningLinkChecker = true,
                    linkCheckerResults = emptyList(),
                    linkCheckerLogs = listOf(
                        if (isSingleTitle) "Starting 5-Stage Waterfall for '${lines.first()}'..."
                        else "Starting Bulk 5-Stage Waterfall for ${lines.size} title(s)..."
                    ),
                    batchReviewItems = emptyList()
                )
            }
            val reviewList = mutableListOf<BatchReviewItem>()
            val allScannedResults = mutableListOf<LinkCheckResult>()

            if (isSingleTitle) {
                val line = lines.first()
                val parsed = LinkCheckerUtils.extractTitleAndYear(line)
                val cleanTitle = parsed.title.ifBlank { line }
                val year = parsed.year
                val hintedType = if (parsed.season != null || parsed.episode != null ||
                    Regex("(?i)\\b(s\\d{1,2}|season\\s*\\d+|e\\d{1,2})\\b").containsMatchIn(line)
                ) "series" else "all"
                val wf = executeWaterfallSearchInternal(cleanTitle, year, hintedType, stopAfterFound = false)
                allScannedResults.addAll(wf.results)
                val item = buildBatchReviewItem(
                    id = "br_${System.currentTimeMillis()}_0",
                    originalQuery = line,
                    cleanTitle = cleanTitle,
                    year = year,
                    wf = wf
                )
                reviewList.add(item)
                val finalResults = LinkCheckerUtils.sortResultsByEpisodeAndQuality(
                    allScannedResults.distinctBy { r -> ChunkCodec.normalizeUrl(r.url) }
                )
                _uiState.update {
                    it.copy(
                        isRunningLinkChecker = false,
                        linkCheckerResults = finalResults,
                        batchReviewItems = reviewList.toList(),
                        linkCheckerLogs = (it.linkCheckerLogs + wf.logs + "Waterfall finished: ${wf.results.count { r -> r.ok }} working link(s) found (${wf.providerUsed}).").takeLast(60)
                    )
                }
            } else {
                val sem = Semaphore(4)
                for (chunk in lines.withIndex().chunked(4)) {
                    val batchOut = coroutineScope {
                        chunk.map { (idx, line) ->
                            async(Dispatchers.IO) {
                                sem.withPermit {
                                    val parsed = LinkCheckerUtils.extractTitleAndYear(line)
                                    val cleanTitle = parsed.title.ifBlank { line }
                                    val year = parsed.year
                                    val hintedType = if (parsed.season != null || parsed.episode != null ||
                                        Regex("(?i)\\b(s\\d{1,2}|season\\s*\\d+|e\\d{1,2})\\b").containsMatchIn(line)
                                    ) "series" else "all"
                                    _uiState.update { it.copy(linkCheckerLogs = (it.linkCheckerLogs + "[${idx + 1}/${lines.size}] Searching: $cleanTitle (${year ?: "Any"})").takeLast(60)) }
                                    val wf = executeWaterfallSearchInternal(cleanTitle, year, hintedType, stopAfterFound = false)
                                    val item = buildBatchReviewItem(
                                        id = "br_${System.currentTimeMillis()}_$idx",
                                        originalQuery = line,
                                        cleanTitle = cleanTitle,
                                        year = year,
                                        wf = wf
                                    )
                                    wf to item
                                }
                            }
                        }.awaitAll()
                    }
                    batchOut.forEach { (wf, item) ->
                        allScannedResults.addAll(wf.results)
                        reviewList.add(item)
                    }
                    _uiState.update {
                        it.copy(
                            linkCheckerResults = LinkCheckerUtils.sortResultsByEpisodeAndQuality(
                                allScannedResults.distinctBy { r -> ChunkCodec.normalizeUrl(r.url) }
                            ),
                            batchReviewItems = reviewList.toList(),
                            linkCheckerLogs = (it.linkCheckerLogs + batchOut.flatMap { p -> p.first.logs }).takeLast(60)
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
    }

    private fun linkCheckResultToScrapedItem(
        res: LinkCheckResult,
        providerName: String,
        postTitle: String?
    ): LinkCheckerUtils.ScrapedLinkItem {
        val qCat = LinkCheckerUtils.getItemQualityCategory(res)
        val szBytes = if (res.fileSize > 0L) res.fileSize else LinkCheckerUtils.parseSizeToBytes(fileSizeText = res.fileSizeText)
        return LinkCheckerUtils.ScrapedLinkItem(
            id = ChunkCodec.normalizeUrl(res.url),
            source = providerName,
            sourceTitle = postTitle,
            url = res.url,
            quality = qCat,
            label = buildString {
                append(qCat)
                if (res.isHevc) append(" HEVC")
            }.ifBlank { "Other" },
            rawQuality = res.qualityLabel,
            audio = res.audioLabel,
            size = res.fileSizeText,
            bytes = szBytes,
            season = res.season,
            episode = res.episode,
            isFullSeasonMkv = res.isFullSeasonMkv,
            isFullSeasonZip = res.isFullSeasonZip,
            isSample = res.isSample,
            isHevc = res.isHevc,
            isDual = res.isDual,
            status = res.statusLabel,
            fileName = res.fileName,
            finalUrl = res.finalUrl,
            hasPixeldrain = res.hasPixeldrain,
            candidates = res.candidates,
            printQualityLabel = res.printQualityLabel,
            subtitleLabel = res.subtitleLabel
        )
    }

    private suspend fun executeWaterfallSearchInternal(
        cleanTitle: String,
        year: Int?,
        type: String,
        stopAfterFound: Boolean,
        secondTitle: String? = null
    ): WaterfallSearchResult {
        val stVal = _uiState.value
        val d = stVal.domainSettings
        val logs = mutableListOf<String>()

        val rankedHits = searchTmdbRankedInternal(cleanTitle, type, year, secondTitle)
        val tmdbHit = rankedHits.firstOrNull()
        val tmdbDetails = if (tmdbHit != null) {
            enrichTmdbDetailsInternal(
                tmdbId = tmdbHit.id,
                type = tmdbHit.type,
                inputTitle = cleanTitle,
                inputSecondTitle = secondTitle,
                fetchSeasons = false
            ).getOrNull()?.first ?: tmdbHit
        } else null

        val effectiveType = when {
            type.equals("movie", true) -> "movie"
            type.equals("series", true) || type.equals("tv", true) -> "series"
            tmdbDetails?.type == "series" -> "series"
            else -> "movie"
        }
        val primaryTitle = tmdbDetails?.title?.takeIf { it.isNotBlank() } ?: cleanTitle
        val queryYear = tmdbDetails?.year ?: year

        // Web-parity pure-title query variations (no year appended to search query string!)
        val uniqueQueryVariations = listOfNotNull(
            tmdbDetails?.title,
            cleanTitle,
            cleanTitle.substringBefore(":").trim(),
            tmdbDetails?.secondTitle,
            secondTitle
        ).map { LinkCheckerUtils.extractTitleAndYear(it).title.ifBlank { it.trim() } }
            .filter { it.isNotBlank() }
            .distinctBy { LinkCheckerUtils.normalizeTitle(it) }
            .ifEmpty { listOf(cleanTitle.trim()) }

        val stages = listOf(
            "FilmyGo" to d.filmygo,
            "MoviesDrive" to d.moviesdrive,
            "HDHub4U" to d.hdhub4u,
            "SkyMoviesHD" to d.skymovies,
            "FilmyFly" to d.filmyfly
        )

        val allChecked = mutableListOf<LinkCheckResult>()
        val discoveredItems = mutableListOf<LinkCheckerUtils.ScrapedLinkItem>()
        val seenUrls = mutableSetOf<String>()
        var usedProvider = ""

        suspend fun queryProviderVerifiedPosts(providerName: String, domain: String): List<CatalogPostItem> {
            val primaryQ = uniqueQueryVariations.first()
            for (pageNum in 1..2) {
                val pPosts = ApiClient.scrapeProviderPosts(providerName, domain, primaryQ, pageNum).getOrDefault(emptyList())
                if (pPosts.isEmpty()) break
                val verified = LinkCheckerUtils.rankAndVerifyPosts(pPosts, primaryQ, queryYear, effectiveType)
                if (verified.isNotEmpty()) return verified
            }
            for (altQ in uniqueQueryVariations.drop(1)) {
                val pPosts = ApiClient.scrapeProviderPosts(providerName, domain, altQ, 1).getOrDefault(emptyList())
                val verified = LinkCheckerUtils.rankAndVerifyPosts(pPosts, altQ, queryYear, effectiveType)
                if (verified.isNotEmpty()) return verified
            }
            return emptyList()
        }

        fun isValidStrictFileMatch(res: LinkCheckResult): Boolean {
            if (!res.ok || res.isSample) return false
            if (!ChunkCodec.isHubcloudLibraryLink(res.url) && !LinkCheckerUtils.isPixeldrainUrl(res.finalUrl ?: res.url)) return false
            if (ChunkCodec.isHubcloudRecoveryLink(res.url)) return false

            val fn = res.fileName.orEmpty()
            if (effectiveType == "movie") {
                if (res.season != null || res.episode != null || res.isFullSeasonZip || res.isFullSeasonMkv) return false
                if (fn.isNotBlank() && Regex("""\b(s\d{1,2}e\d{1,2}|season\s*\d+|all\s*episodes)\b""", RegexOption.IGNORE_CASE).containsMatchIn(fn)) {
                    return false
                }
            }
            if (fn.isNotBlank()) {
                val parsedFn = LinkCheckerUtils.extractTitleAndYear(fn)
                val checkTitle = parsedFn.title.ifBlank { fn }
                val matchesVariant = uniqueQueryVariations.any { v ->
                    LinkCheckerUtils.isPreciseTitleMatch(checkTitle, v)
                }
                if (!matchesVariant) return false

                if (queryYear != null && queryYear > 1900) {
                    val yearsInFile = Regex("""\b(19\d\d|20[0-2]\d)\b""").findAll(fn)
                        .mapNotNull { it.groupValues.getOrNull(1)?.toIntOrNull() }
                        .toList()
                    if (yearsInFile.isNotEmpty()) {
                        val validYear = yearsInFile.any { y ->
                            y == queryYear || (y == queryYear - 1 && LinkCheckerUtils.isPreciseTitleMatch(checkTitle, primaryTitle))
                        }
                        if (!validYear) return false
                    }
                }
            }
            return true
        }

        for ((stageIdx, stagePair) in stages.withIndex()) {
            val (providerName, domain) = stagePair
            if (domain.isBlank()) continue
            logs.add("[Stage ${stageIdx + 1}/5] Querying $providerName for '$primaryTitle' (${queryYear ?: "Any"})...")
            val verifiedPosts = queryProviderVerifiedPosts(providerName, domain)
            if (verifiedPosts.isEmpty()) {
                logs.add("  No matching post found on $providerName.")
                continue
            }

            for (bestPost in verifiedPosts.take(2)) {
                logs.add("  Matched on $providerName: ${bestPost.title.take(65)}")
                val unwrapped = recursivelyExtractUrlsWebParity(listOf(bestPost.url), providerHint = providerName) { m ->
                    logs.add("  $m")
                }
                val freshUrls = unwrapped.directUrls
                    .filter { seenUrls.add(ChunkCodec.normalizeUrl(it)) }
                    .take(if (effectiveType == "series") 32 else 20)
                if (freshUrls.isEmpty()) continue

                val sem = Semaphore(6)
                val checkedBatch = coroutineScope {
                    freshUrls.map { u ->
                        async(Dispatchers.IO) {
                            sem.withPermit {
                                val cand = unwrapped.candidateMeta[u] ?: unwrapped.candidateMeta[ChunkCodec.normalizeUrl(u)]
                                val sz = cand?.size?.takeIf { it.isNotBlank() }?.let { "$it ${cand.unit.ifBlank { "MB" }}" }
                                var res = ApiClient.performFullLinkScan(
                                    url = u,
                                    force = false,
                                    contextTitle = cand?.fileName ?: cand?.title,
                                    contextSize = sz,
                                    hubcloudDomain = d.hubcloud,
                                    languages = stVal.languages,
                                    qualities = stVal.qualities,
                                    expectedSize = cand?.size?.takeIf { it.isNotBlank() },
                                    expectedUnit = cand?.unit?.takeIf { it.isNotBlank() }
                                )
                                // Missing Pixeldrain single-link rescue (matching Web bulkImporterWaterfall.ts:235-260)
                                val tempItem = linkCheckResultToScrapedItem(res, providerName, bestPost.title)
                                if (res.ok && !res.isSample && ChunkCodec.isHubcloudLibraryLink(res.url) &&
                                    !LinkCheckerUtils.hasPixeldrainDownload(tempItem, listOf(res))
                                ) {
                                    val rescued = ApiClient.performFullLinkScan(
                                        url = u,
                                        force = true,
                                        contextTitle = res.fileName ?: cand?.fileName ?: cand?.title,
                                        contextSize = res.fileSizeText ?: sz,
                                        hubcloudDomain = d.hubcloud,
                                        languages = stVal.languages,
                                        qualities = stVal.qualities
                                    )
                                    if (rescued.hasPixeldrain || rescued.ok) res = rescued
                                }
                                res
                            }
                        }
                    }.awaitAll()
                }.toMutableList()

                // Stage 1 (FilmyGo) 480p rescue (matching Web bulkImporterWaterfall.ts:1032-1057)
                if (stageIdx == 0 && checkedBatch.none { it.ok && !it.isSample && LinkCheckerUtils.getItemQualityCategory(it) == "480p" }) {
                    val raw480Cands = unwrapped.allCandidates.filter { cand ->
                        LinkCheckerUtils.getHitQualityCategory(cand) == "480p" &&
                            !LinkCheckerUtils.isSampleHit(cand) &&
                            ChunkCodec.normalizeUrl(cand.url).let { nk -> !seenUrls.contains(nk) }
                    }
                    if (raw480Cands.isNotEmpty()) {
                        val rescue480Urls = raw480Cands.take(3).map { ChunkCodec.normalizeHubcloudDomain(it.url, d.hubcloud) }
                        val unwrapped480 = recursivelyExtractUrlsWebParity(rescue480Urls, providerHint = providerName) { m -> logs.add("  [480p Rescue] $m") }
                        for (ru in unwrapped480.directUrls.filter { seenUrls.add(ChunkCodec.normalizeUrl(it)) }.take(3)) {
                            val r480 = ApiClient.performFullLinkScan(
                                url = ru,
                                force = true,
                                hubcloudDomain = d.hubcloud,
                                languages = stVal.languages,
                                qualities = stVal.qualities
                            )
                            checkedBatch.add(r480)
                        }
                    }
                }

                allChecked.addAll(checkedBatch)
                val validStageResults = checkedBatch.filter { isValidStrictFileMatch(it) }
                if (validStageResults.isNotEmpty()) {
                    if (usedProvider.isBlank()) usedProvider = providerName
                    validStageResults.forEach { r ->
                        discoveredItems.add(linkCheckResultToScrapedItem(r, providerName, bestPost.title))
                    }
                }

                val evalNow = LinkCheckerUtils.evaluateWaterfallSatisfaction(discoveredItems, effectiveType, allChecked)
                if (stopAfterFound && validStageResults.isNotEmpty()) break
                if (evalNow.isSatisfied) break
            }

            val evalStage = LinkCheckerUtils.evaluateWaterfallSatisfaction(discoveredItems, effectiveType, allChecked)
            if (stopAfterFound && discoveredItems.isNotEmpty()) {
                logs.add("  Stopped early after finding working links on $usedProvider.")
                break
            }
            if (evalStage.isSatisfied) {
                logs.add("  All compulsory qualities & Pixeldrain verified! Stopping waterfall.")
                break
            } else {
                logs.add("  Continuing waterfall: ${evalStage.missingReasons.joinToString("; ")}")
            }
        }

        val finalEval = LinkCheckerUtils.evaluateWaterfallSatisfaction(discoveredItems, effectiveType, allChecked)
        val finalDeduped = LinkCheckerUtils.deduplicateQualityLinks(discoveredItems, effectiveType, d.hubcloud)
        val linkDefs = finalDeduped.mapIndexed { idx, item ->
            val cleanNum = (item.size ?: "").replace(Regex("[^0-9.]"), "")
            val szUnit = when {
                (item.size ?: "").contains("GB", true) -> "GB"
                (item.size ?: "").contains("KB", true) -> "KB"
                item.bytes >= 1024L * 1024L * 1024L -> "GB"
                else -> "MB"
            }
            val derivedNum = if (cleanNum.isNotBlank()) cleanNum else if (item.bytes > 0L) {
                if (szUnit == "GB") String.format(Locale.US, "%.2f", item.bytes / (1024.0 * 1024.0 * 1024.0))
                else String.format(Locale.US, "%.0f", item.bytes / (1024.0 * 1024.0))
            } else ""
            LinkDef(
                id = "wf_${System.currentTimeMillis()}_$idx",
                name = item.label.ifBlank { item.quality },
                url = ChunkCodec.getHubcloudLibraryUrl(item.url, item.finalUrl, d.hubcloud),
                size = derivedNum,
                unit = szUnit,
                season = item.season,
                episode = item.episode,
                isFullSeasonZip = item.isFullSeasonZip,
                isFullSeasonMkv = item.isFullSeasonMkv,
                isSample = item.isSample
            )
        }
        val sampleRes = allChecked.firstOrNull { it.isSample }
        val sortedAllChecked = LinkCheckerUtils.sortResultsByEpisodeAndQuality(
            allChecked.distinctBy { ChunkCodec.normalizeUrl(it.url) }
        )

        return WaterfallSearchResult(
            links = linkDefs,
            results = sortedAllChecked,
            tmdbData = tmdbDetails,
            detectedLanguages = sortedAllChecked.mapNotNull { it.audioLabel }.distinct(),
            printQuality = sortedAllChecked.firstNotNullOfOrNull { it.printQualityLabel },
            subtitles = sortedAllChecked.any { !it.subtitleLabel.isNullOrBlank() },
            sampleUrl = sampleRes?.url,
            providerUsed = usedProvider.ifBlank { "None" },
            isComplete = finalEval.isSatisfied,
            has480p = finalDeduped.any { it.quality == "480p" },
            has720p = finalDeduped.any { it.quality == "720p" },
            has1080p = finalDeduped.any { it.quality == "1080p" },
            has2160p = finalDeduped.any { it.quality == "2160p" },
            hasHdVersion = LinkCheckerUtils.hasAnyHdLinks(finalDeduped),
            stoppedReason = if (!finalEval.isSatisfied) finalEval.missingReasons.joinToString("; ").takeIf { it.isNotBlank() } else null,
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
            val (cleanTitle, year) = LinkCheckerUtils.extractTitleAndYear(trimmed)
            val hintedType = if (Regex("(?i)\\b(s\\d{1,2}|season\\s*\\d+|e\\d{1,2})\\b").containsMatchIn(trimmed)) "series" else "all"
            val wf = executeWaterfallSearchInternal(cleanTitle, year, hintedType, stopAfterFound = false)
            val item = buildBatchReviewItem(
                id = "br_${System.currentTimeMillis()}_extra",
                originalQuery = trimmed,
                cleanTitle = cleanTitle,
                year = year,
                wf = wf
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
                val base = if (existing != null) {
                    var merged = ChunkCodec.mergeLinksIntoContent(
                        current = existing,
                        newLinks = br.links,
                        forcedType = br.type
                    )
                    if (br.seasons.isNotEmpty()) {
                        val seasonLinks = br.seasons.flatMap { s ->
                            s.zipLinks.map { it.copy(season = s.seasonNumber, isFullSeasonZip = true) } +
                                s.mkvLinks.map { it.copy(season = s.seasonNumber, isFullSeasonMkv = true) } +
                                s.episodes.flatMap { ep -> ep.links.map { it.copy(season = s.seasonNumber, episode = ep.episodeNumber) } }
                        }
                        merged = ChunkCodec.mergeLinksIntoContent(merged, seasonLinks, forcedType = "series")
                    }
                    merged.copy(
                        isUpcoming = false,
                        subtitles = merged.subtitles || br.subtitles,
                        sampleUrl = br.sampleUrl ?: merged.sampleUrl
                    )
                } else {
                    val freshBase = ContentItem(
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
                        movieLinks = if (br.type == "movie") br.links else emptyList(),
                        seasons = br.seasons
                    )
                    if (br.type == "series" && br.links.isNotEmpty()) {
                        ChunkCodec.mergeLinksIntoContent(freshBase, br.links, forcedType = "series")
                    } else freshBase
                }
                ChunkCodec.computeUnifiedSaveState(base, maxOrder, existing?.status)
            }
            val saved = repo.saveContentItemsBatch(toSave)
            _uiState.update { st ->
                val savedById = saved.associateBy { it.id }
                val nextContent = (saved + st.contentList.filterNot { savedById.containsKey(it.id) })
                    .sortedWith(compareByDescending<ContentItem> { it.order }.thenByDescending { it.createdAt })
                st.copy(showBatchReviewModal = false, batchReviewItems = emptyList(), contentList = nextContent)
            }
            showToast("Saved ${saved.size} batch item(s) to library")
            refreshCatalogDelta(forceFull = false)
        }
    }

    fun deleteContent(item: ContentItem) {
        val shouldDeleteR2Poster = PosterUrlUtils.isR2PosterSentinel(item.posterUrl)
        _uiState.update { state ->
            val nextBundle = state.pendingContentBundle.copy(
                contentUpdates = state.pendingContentBundle.contentUpdates - item.id,
                deletedContentIds = state.pendingContentBundle.deletedContentIds + item.id
            )
            LocalAdminCache.savePendingContentBundle(nextBundle)
            state.copy(
                contentList = state.contentList.filterNot { it.id == item.id },
                pendingContentBundle = nextBundle
            )
        }
        if (shouldDeleteR2Poster) {
            viewModelScope.launch(Dispatchers.IO) {
                val token = runCatching {
                    MovizNowFirebase.auth.currentUser?.getIdToken(false)?.await()?.token.orEmpty()
                }.getOrDefault("")
                if (token.isNotBlank()) {
                    ApiClient.deletePosterFromR2(item.id, token)
                }
            }
        }
        showToast("Staged deletion of '${item.title}' (tap Sync Changes to commit)")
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
                val (tagSeason, tagEp, tagQuality) = ChunkCodec.parseLinkTagSeriesInfo(report.linkName)
                val normTagQuality = tagQuality.lowercase(Locale.US)
                fun matchesReportedLink(lk: LinkDef): Boolean {
                    if (report.linkId.isNotBlank() && lk.id == report.linkId) return true
                    if (report.linkUrl.isNotBlank() && lk.url == report.linkUrl) return true
                    if (lk.name.trim().equals(report.linkName.trim(), ignoreCase = true)) return true
                    if (normTagQuality.isNotBlank() && lk.name.trim().lowercase(Locale.US).contains(normTagQuality)) return true
                    return false
                }
                if (content.type == "movie") {
                    val idx = content.movieLinks.indexOfFirst(::matchesReportedLink)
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
                    val candidateSeasons = if (tagSeason != null) {
                        content.seasons.mapIndexedNotNull { sIdx, s -> if (s.seasonNumber == tagSeason) sIdx to s else null }
                    } else {
                        content.seasons.mapIndexed { sIdx, s -> sIdx to s }
                    }
                    outer@ for ((sIdx, s) in candidateSeasons) {
                        if (tagEp != null) {
                            val epIdx = s.episodes.indexOfFirst { it.episodeNumber == tagEp }
                            if (epIdx >= 0) {
                                val ep = s.episodes[epIdx]
                                val lIdx = ep.links.indexOfFirst(::matchesReportedLink)
                                    .takeIf { it >= 0 } ?: if (ep.links.size == 1) 0 else -1
                                if (lIdx >= 0) {
                                    val old = ep.links[lIdx]
                                    savedContent = repo.updateLinkInContent(
                                        content, "episode", sIdx, epIdx, lIdx,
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
                        val zIdx = s.zipLinks.indexOfFirst(::matchesReportedLink)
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
                        val mIdx = s.mkvLinks.indexOfFirst(::matchesReportedLink)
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
                            val lIdx = ep.links.indexOfFirst(::matchesReportedLink)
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
            val title = "Reported Link Fixed"
            val body = "The link you reported for ${report.contentTitle} (${report.linkName}) has been fixed and updated. Enjoy watching!"
            val route = "/${if (report.contentType == "series") "series" else "movie"}/${report.contentId}"
            val adminEmail = _uiState.value.currentAdmin?.email ?: "Admin"
            val notifId = "ntf_${System.currentTimeMillis()}_${(1000..9999).random()}"
            val createdAt = ChunkCodec.getNowUtcIso()
            val notif = AppNotification(
                id = notifId,
                title = title,
                body = body,
                contentId = report.contentId.takeIf { it.isNotBlank() },
                type = report.contentType.takeIf { it.isNotBlank() } ?: "custom",
                targetAudience = "specific",
                targetUserIds = listOf(report.userId),
                targetUserNames = listOf(report.userName),
                buttonLabel = "Watch Now",
                buttonUrl = route,
                createdAt = createdAt,
                createdBy = adminEmail,
                sendFcm = true,
                sendEmail = false,
                isFcmDisabled = false
            )
            val saved = runCatching {
                repo.saveNotificationLocally(notif, sendFcm = true, sendEmail = false)
            }.getOrNull()
            if (saved != null) {
                _uiState.update { st ->
                    val nextHistory = listOf(saved) + st.notificationHistory.filterNot { it.id == saved.id }
                    st.copy(notificationHistory = nextHistory)
                }
            }
            ApiClient.sendNotification(
                title = title,
                body = body,
                targetAudience = "specific",
                targetUserIds = listOf(report.userId),
                contentId = report.contentId.takeIf { it.isNotBlank() },
                contentType = report.contentType.takeIf { it.isNotBlank() },
                buttonLabel = "Watch Now",
                buttonUrl = route,
                sendFcm = true,
                sendEmail = false,
                id = notifId,
                createdAt = createdAt
            ).onSuccess { json ->
                val okCount = json.optInt("successCount", 0)
                if (json.optBoolean("success", true) && okCount > 0) {
                    showToast("Notified ${report.userName} that link is fixed")
                } else {
                    val reason = json.optString("error").ifBlank { "No devices reached" }
                    showToast("Resolved report, push failed: $reason")
                }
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

    // ==================== TAXONOMY & COLLECTIONS (PENDING STAGED) ====================

    fun saveGenre(id: String?, name: String) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        val gid = id?.ifBlank { null } ?: "gen_${System.currentTimeMillis()}"
        val existing = _uiState.value.genres.find { it.id == gid }
        val entry = Genre(gid, cleanName, existing?.order ?: (_uiState.value.genres.size + 1))
        _uiState.update { st ->
            val updated = if (existing != null) st.genres.map { if (it.id == gid) entry else it }
            else st.genres + entry
            val bundle = st.pendingContentBundle.copy(
                genreUpdates = st.pendingContentBundle.genreUpdates + (gid to entry),
                deletedGenreIds = st.pendingContentBundle.deletedGenreIds - gid
            )
            LocalAdminCache.savePendingContentBundle(bundle)
            st.copy(genres = updated, pendingContentBundle = bundle)
        }
        showToast("Staged genre '$cleanName'")
    }

    fun moveGenre(id: String, moveUp: Boolean) {
        val current = _uiState.value.genres.toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return
        val swapIdx = if (moveUp) idx - 1 else idx + 1
        if (swapIdx !in current.indices) return
        val tmp = current[idx]; current[idx] = current[swapIdx]; current[swapIdx] = tmp
        val renumbered = current.mapIndexed { i, g -> g.copy(order = i + 1) }
        _uiState.update { st ->
            val bundle = st.pendingContentBundle.copy(
                genreUpdates = st.pendingContentBundle.genreUpdates + renumbered.associateBy { it.id },
                genresReordered = true
            )
            LocalAdminCache.savePendingContentBundle(bundle)
            st.copy(genres = renumbered, pendingContentBundle = bundle)
        }
    }

    fun setGenreOrder(id: String, targetOrder: Int) {
        val current = _uiState.value.genres.toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return
        val clamped = targetOrder.coerceIn(1, current.size) - 1
        val item = current.removeAt(idx)
        current.add(clamped, item)
        val renumbered = current.mapIndexed { i, g -> g.copy(order = i + 1) }
        _uiState.update { st ->
            val bundle = st.pendingContentBundle.copy(
                genreUpdates = st.pendingContentBundle.genreUpdates + renumbered.associateBy { it.id },
                genresReordered = true
            )
            LocalAdminCache.savePendingContentBundle(bundle)
            st.copy(genres = renumbered, pendingContentBundle = bundle)
        }
    }

    fun deleteGenre(id: String) {
        _uiState.update { st ->
            val bundle = st.pendingContentBundle.copy(
                genreUpdates = st.pendingContentBundle.genreUpdates - id,
                deletedGenreIds = st.pendingContentBundle.deletedGenreIds + id
            )
            LocalAdminCache.savePendingContentBundle(bundle)
            st.copy(genres = st.genres.filterNot { it.id == id }, pendingContentBundle = bundle)
        }
        showToast("Staged genre removal")
    }

    fun saveLanguage(id: String?, name: String) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        val lid = id?.ifBlank { null } ?: "lang_${System.currentTimeMillis()}"
        val existing = _uiState.value.languages.find { it.id == lid }
        val entry = Language(lid, cleanName, existing?.order ?: (_uiState.value.languages.size + 1))
        _uiState.update { st ->
            val updated = if (existing != null) st.languages.map { if (it.id == lid) entry else it }
            else st.languages + entry
            val bundle = st.pendingContentBundle.copy(
                languageUpdates = st.pendingContentBundle.languageUpdates + (lid to entry),
                deletedLanguageIds = st.pendingContentBundle.deletedLanguageIds - lid
            )
            LocalAdminCache.savePendingContentBundle(bundle)
            st.copy(languages = updated, pendingContentBundle = bundle)
        }
        showToast("Staged language '$cleanName'")
    }

    fun moveLanguage(id: String, moveUp: Boolean) {
        val current = _uiState.value.languages.toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return
        val swapIdx = if (moveUp) idx - 1 else idx + 1
        if (swapIdx !in current.indices) return
        val tmp = current[idx]; current[idx] = current[swapIdx]; current[swapIdx] = tmp
        val renumbered = current.mapIndexed { i, l -> l.copy(order = i + 1) }
        _uiState.update { st ->
            val bundle = st.pendingContentBundle.copy(
                languageUpdates = st.pendingContentBundle.languageUpdates + renumbered.associateBy { it.id },
                languagesReordered = true
            )
            LocalAdminCache.savePendingContentBundle(bundle)
            st.copy(languages = renumbered, pendingContentBundle = bundle)
        }
    }

    fun setLanguageOrder(id: String, targetOrder: Int) {
        val current = _uiState.value.languages.toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return
        val clamped = targetOrder.coerceIn(1, current.size) - 1
        val item = current.removeAt(idx)
        current.add(clamped, item)
        val renumbered = current.mapIndexed { i, l -> l.copy(order = i + 1) }
        _uiState.update { st ->
            val bundle = st.pendingContentBundle.copy(
                languageUpdates = st.pendingContentBundle.languageUpdates + renumbered.associateBy { it.id },
                languagesReordered = true
            )
            LocalAdminCache.savePendingContentBundle(bundle)
            st.copy(languages = renumbered, pendingContentBundle = bundle)
        }
    }

    fun deleteLanguage(id: String) {
        _uiState.update { st ->
            val bundle = st.pendingContentBundle.copy(
                languageUpdates = st.pendingContentBundle.languageUpdates - id,
                deletedLanguageIds = st.pendingContentBundle.deletedLanguageIds + id
            )
            LocalAdminCache.savePendingContentBundle(bundle)
            st.copy(languages = st.languages.filterNot { it.id == id }, pendingContentBundle = bundle)
        }
        showToast("Staged language removal")
    }

    fun saveQuality(id: String?, name: String, color: String?) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        val qid = id?.ifBlank { null } ?: "qual_${System.currentTimeMillis()}"
        val existing = _uiState.value.qualities.find { it.id == qid }
        val entry = Quality(qid, cleanName, color?.takeIf { it.isNotBlank() }, existing?.order ?: (_uiState.value.qualities.size + 1))
        _uiState.update { st ->
            val updated = if (existing != null) st.qualities.map { if (it.id == qid) entry else it }
            else st.qualities + entry
            val bundle = st.pendingContentBundle.copy(
                qualityUpdates = st.pendingContentBundle.qualityUpdates + (qid to entry),
                deletedQualityIds = st.pendingContentBundle.deletedQualityIds - qid
            )
            LocalAdminCache.savePendingContentBundle(bundle)
            st.copy(qualities = updated, pendingContentBundle = bundle)
        }
        showToast("Staged quality '$cleanName'")
    }

    fun moveQuality(id: String, moveUp: Boolean) {
        val current = _uiState.value.qualities.toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return
        val swapIdx = if (moveUp) idx - 1 else idx + 1
        if (swapIdx !in current.indices) return
        val tmp = current[idx]; current[idx] = current[swapIdx]; current[swapIdx] = tmp
        val renumbered = current.mapIndexed { i, q -> q.copy(order = i + 1) }
        _uiState.update { st ->
            val bundle = st.pendingContentBundle.copy(
                qualityUpdates = st.pendingContentBundle.qualityUpdates + renumbered.associateBy { it.id },
                qualitiesReordered = true
            )
            LocalAdminCache.savePendingContentBundle(bundle)
            st.copy(qualities = renumbered, pendingContentBundle = bundle)
        }
    }

    fun setQualityOrder(id: String, targetOrder: Int) {
        val current = _uiState.value.qualities.toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return
        val clamped = targetOrder.coerceIn(1, current.size) - 1
        val item = current.removeAt(idx)
        current.add(clamped, item)
        val renumbered = current.mapIndexed { i, q -> q.copy(order = i + 1) }
        _uiState.update { st ->
            val bundle = st.pendingContentBundle.copy(
                qualityUpdates = st.pendingContentBundle.qualityUpdates + renumbered.associateBy { it.id },
                qualitiesReordered = true
            )
            LocalAdminCache.savePendingContentBundle(bundle)
            st.copy(qualities = renumbered, pendingContentBundle = bundle)
        }
    }

    fun deleteQuality(id: String) {
        _uiState.update { st ->
            val bundle = st.pendingContentBundle.copy(
                qualityUpdates = st.pendingContentBundle.qualityUpdates - id,
                deletedQualityIds = st.pendingContentBundle.deletedQualityIds + id
            )
            LocalAdminCache.savePendingContentBundle(bundle)
            st.copy(qualities = st.qualities.filterNot { it.id == id }, pendingContentBundle = bundle)
        }
        showToast("Staged quality removal")
    }

    fun saveCollection(col: AppCollection) {
        val cid = col.id.ifBlank { "col_${System.currentTimeMillis()}" }
        val existing = _uiState.value.collections.find { it.id == cid }
        val entry = col.copy(
            id = cid,
            order = existing?.order ?: (col.order.takeIf { it > 0 } ?: (_uiState.value.collections.size + 1)),
            createdAt = col.createdAt.ifBlank { ChunkCodec.getNowUtcIso() },
            updatedAt = ChunkCodec.getNowUtcIso()
        )
        _uiState.update { st ->
            val updated = if (existing != null) st.collections.map { if (it.id == cid) entry else it }
            else st.collections + entry
            val bundle = st.pendingContentBundle.copy(
                collectionUpdates = st.pendingContentBundle.collectionUpdates + (cid to entry),
                deletedCollectionIds = st.pendingContentBundle.deletedCollectionIds - cid
            )
            LocalAdminCache.savePendingContentBundle(bundle)
            st.copy(collections = updated.sortedBy { it.order }, pendingContentBundle = bundle)
        }
        showToast("Staged collection '${entry.title}'")
    }

    fun moveCollection(id: String, moveUp: Boolean) {
        val current = _uiState.value.collections.toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return
        val swapIdx = if (moveUp) idx - 1 else idx + 1
        if (swapIdx !in current.indices) return
        val tmp = current[idx]; current[idx] = current[swapIdx]; current[swapIdx] = tmp
        val renumbered = current.mapIndexed { i, c -> c.copy(order = i + 1) }
        _uiState.update { st ->
            val bundle = st.pendingContentBundle.copy(
                collectionUpdates = st.pendingContentBundle.collectionUpdates + renumbered.associateBy { it.id },
                collectionsReordered = true
            )
            LocalAdminCache.savePendingContentBundle(bundle)
            st.copy(collections = renumbered, pendingContentBundle = bundle)
        }
        showToast("Staged collection reorder")
    }

    fun setCollectionOrder(id: String, targetOrder: Int) {
        val current = _uiState.value.collections.toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return
        val clamped = targetOrder.coerceIn(1, current.size) - 1
        val item = current.removeAt(idx)
        current.add(clamped, item)
        val renumbered = current.mapIndexed { i, c -> c.copy(order = i + 1) }
        _uiState.update { st ->
            val bundle = st.pendingContentBundle.copy(
                collectionUpdates = st.pendingContentBundle.collectionUpdates + renumbered.associateBy { it.id },
                collectionsReordered = true
            )
            LocalAdminCache.savePendingContentBundle(bundle)
            st.copy(collections = renumbered, pendingContentBundle = bundle)
        }
        showToast("Staged collection reorder")
    }

    fun deleteCollection(id: String) {
        _uiState.update { st ->
            val bundle = st.pendingContentBundle.copy(
                collectionUpdates = st.pendingContentBundle.collectionUpdates - id,
                deletedCollectionIds = st.pendingContentBundle.deletedCollectionIds + id
            )
            LocalAdminCache.savePendingContentBundle(bundle)
            st.copy(collections = st.collections.filterNot { it.id == id }, pendingContentBundle = bundle)
        }
        showToast("Staged collection deletion")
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
                val refreshedRequestsByUid = mutableMapOf<String, List<MovieRequestRecord>>()
                for (uid in request.requestedBy) {
                    val u = _uiState.value.users.find { it.uid == uid } ?: continue
                    val freshSnap = try {
                        db.collection("users").document(uid).get(Source.SERVER).await()
                    } catch (_: Exception) {
                        runCatching { db.collection("users").document(uid).get().await() }.getOrNull()
                    }
                    val freshList: List<MovieRequestRecord> = if (freshSnap != null && freshSnap.exists()) {
                        @Suppress("UNCHECKED_CAST")
                        val rawReqs = freshSnap.get("movieRequests") as? List<Map<String, Any?>> ?: emptyList()
                        rawReqs.mapNotNull { m ->
                            val title = m["title"]?.toString()?.trim().orEmpty()
                            if (title.isBlank()) return@mapNotNull null
                            MovieRequestRecord(
                                title = title,
                                type = m["type"]?.toString()?.ifBlank { "movie" } ?: "movie",
                                status = m["status"]?.toString()?.ifBlank { "pending" } ?: "pending",
                                createdAt = m["createdAt"]?.toString().orEmpty(),
                                year = m["year"]?.toString()?.takeIf { it.isNotBlank() },
                                adminComment = m["adminComment"]?.toString()?.takeIf { it.isNotBlank() },
                                linkedContentId = m["linkedContentId"]?.toString()?.takeIf { it.isNotBlank() },
                                requestedBy = listOf(uid)
                            )
                        }
                    } else {
                        u.movieRequests
                    }
                    val updatedRecords = freshList.map { r ->
                        if (r.title.lowercase(Locale.US).trim() == targetTitle && r.type == request.type) {
                            r.copy(
                                status = newStatus,
                                adminComment = adminComment ?: r.adminComment,
                                linkedContentId = linkedContentId ?: r.linkedContentId
                            )
                        } else r
                    }
                    refreshedRequestsByUid[uid] = updatedRecords
                    val updatedList = updatedRecords.map { r ->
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
                    batch.update(db.collection("users").document(uid), "movieRequests", updatedList)
                }
                batch.commit().await()
                _uiState.update { state ->
                    val updatedUsers = state.users.map { u ->
                        val refreshed = refreshedRequestsByUid[u.uid]
                        if (refreshed != null) u.copy(movieRequests = refreshed) else u
                    }
                    state.copy(users = updatedUsers, movieRequests = aggregateMovieRequests(updatedUsers))
                }
                showToast("Request marked $newStatus")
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
                val refreshedRequestsByUid = mutableMapOf<String, List<MovieRequestRecord>>()
                for (uid in request.requestedBy) {
                    val u = _uiState.value.users.find { it.uid == uid } ?: continue
                    val freshSnap = try {
                        db.collection("users").document(uid).get(Source.SERVER).await()
                    } catch (_: Exception) {
                        runCatching { db.collection("users").document(uid).get().await() }.getOrNull()
                    }
                    val freshList: List<MovieRequestRecord> = if (freshSnap != null && freshSnap.exists()) {
                        @Suppress("UNCHECKED_CAST")
                        val rawReqs = freshSnap.get("movieRequests") as? List<Map<String, Any?>> ?: emptyList()
                        rawReqs.mapNotNull { m ->
                            val title = m["title"]?.toString()?.trim().orEmpty()
                            if (title.isBlank()) return@mapNotNull null
                            MovieRequestRecord(
                                title = title,
                                type = m["type"]?.toString()?.ifBlank { "movie" } ?: "movie",
                                status = m["status"]?.toString()?.ifBlank { "pending" } ?: "pending",
                                createdAt = m["createdAt"]?.toString().orEmpty(),
                                year = m["year"]?.toString()?.takeIf { it.isNotBlank() },
                                adminComment = m["adminComment"]?.toString()?.takeIf { it.isNotBlank() },
                                linkedContentId = m["linkedContentId"]?.toString()?.takeIf { it.isNotBlank() },
                                requestedBy = listOf(uid)
                            )
                        }
                    } else {
                        u.movieRequests
                    }
                    val remainingRecords = freshList.filterNot {
                        it.title.lowercase(Locale.US).trim() == targetTitle && it.type == request.type
                    }
                    refreshedRequestsByUid[uid] = remainingRecords
                    val remaining = remainingRecords.map { r ->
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
                _uiState.update { state ->
                    val updatedUsers = state.users.map { u ->
                        val refreshed = refreshedRequestsByUid[u.uid]
                        if (refreshed != null) u.copy(movieRequests = refreshed) else u
                    }
                    state.copy(users = updatedUsers, movieRequests = aggregateMovieRequests(updatedUsers))
                }
                showToast("Request deleted")
            } catch (e: Exception) {
                showToast("Delete request failed: ${e.message}")
            }
        }
    }

    private fun matchesReportedLinkRecord(candidate: ReportedLinkRecord, target: ReportedLinkRecord): Boolean {
        if (target.clid.isNotBlank() && candidate.clid.isNotBlank() &&
            candidate.clid.trim().equals(target.clid.trim(), ignoreCase = true)
        ) {
            return true
        }
        return target.id.isNotBlank() && candidate.id == target.id
    }

    fun resolveReportedLink(report: ReportedLinkRecord) {
        val key = "rep_res_${report.clid.ifBlank { report.id }}"
        if (key in _uiState.value.busyActionKeys) return
        viewModelScope.launch {
            setBusyKey(key, true)
            try {
                val db = MovizNowFirebase.db
                val user = _uiState.value.users.find { it.uid == report.userId } ?: return@launch
                val freshSnap = try {
                    db.collection("users").document(user.uid).get(Source.SERVER).await()
                } catch (_: Exception) {
                    runCatching { db.collection("users").document(user.uid).get().await() }.getOrNull()
                }
                val freshLinks: List<ReportedLinkRecord> = if (freshSnap != null && freshSnap.exists()) {
                    @Suppress("UNCHECKED_CAST")
                    val rawLinks = freshSnap.get("reported_links") as? List<*> ?: emptyList<Any?>()
                    rawLinks.mapNotNull { item ->
                        ChunkCodec.parseReportedLinkEntry(
                            raw = item,
                            userId = user.uid,
                            userName = user.displayName,
                            fallbackPlatform = "w"
                        )
                    }
                } else {
                    user.reportedLinks
                }
                val nowIso = ChunkCodec.getNowUtcIso()
                val updatedRecords = freshLinks.map { r ->
                    if (matchesReportedLinkRecord(r, report)) {
                        r.copy(status = "resolved", updatedAt = nowIso)
                    } else r
                }
                val updated = updatedRecords.map { r ->
                    ChunkCodec.toFirestoreReportedLink(r)
                }
                db.collection("users").document(user.uid).update("reported_links", updated).await()
                val contentById = _uiState.value.contentList.associateBy { it.id }
                val hydratedUpdated = updatedRecords.map { ChunkCodec.hydrateReportedLink(it, contentById) }
                _uiState.update { state ->
                    val updatedUsers = state.users.map { u ->
                        if (u.uid != user.uid) u else u.copy(reportedLinks = hydratedUpdated)
                    }
                    state.copy(
                        users = updatedUsers,
                        reportedLinks = state.reportedLinks.map { r ->
                            if (r.userId == report.userId && matchesReportedLinkRecord(r, report)) {
                                r.copy(status = "resolved", updatedAt = nowIso)
                            } else r
                        }
                    )
                }
                showToast("Report marked resolved")
            } catch (e: Exception) {
                showToast("Failed: ${e.message}")
            } finally {
                setBusyKey(key, false)
            }
        }
    }

    fun deleteReportedLink(report: ReportedLinkRecord) {
        val key = "rep_del_${report.clid.ifBlank { report.id }}"
        if (key in _uiState.value.busyActionKeys) return
        viewModelScope.launch {
            setBusyKey(key, true)
            try {
                val db = MovizNowFirebase.db
                val user = _uiState.value.users.find { it.uid == report.userId } ?: return@launch
                val freshSnap = try {
                    db.collection("users").document(user.uid).get(Source.SERVER).await()
                } catch (_: Exception) {
                    runCatching { db.collection("users").document(user.uid).get().await() }.getOrNull()
                }
                val freshLinks: List<ReportedLinkRecord> = if (freshSnap != null && freshSnap.exists()) {
                    @Suppress("UNCHECKED_CAST")
                    val rawLinks = freshSnap.get("reported_links") as? List<*> ?: emptyList<Any?>()
                    rawLinks.mapNotNull { item ->
                        ChunkCodec.parseReportedLinkEntry(
                            raw = item,
                            userId = user.uid,
                            userName = user.displayName,
                            fallbackPlatform = "w"
                        )
                    }
                } else {
                    user.reportedLinks
                }
                val remainingRecords = freshLinks.filterNot { matchesReportedLinkRecord(it, report) }
                val remaining = remainingRecords.map { r ->
                    ChunkCodec.toFirestoreReportedLink(r)
                }
                db.collection("users").document(user.uid).update("reported_links", remaining).await()
                val contentById = _uiState.value.contentList.associateBy { it.id }
                val hydratedRemaining = remainingRecords.map { ChunkCodec.hydrateReportedLink(it, contentById) }
                _uiState.update { state ->
                    val updatedUsers = state.users.map { u ->
                        if (u.uid != user.uid) u else u.copy(reportedLinks = hydratedRemaining)
                    }
                    state.copy(
                        users = updatedUsers,
                        reportedLinks = state.reportedLinks.filterNot { r ->
                            r.userId == report.userId && matchesReportedLinkRecord(r, report)
                        }
                    )
                }
                showToast("Report deleted")
            } catch (e: Exception) {
                showToast("Delete failed: ${e.message}")
            } finally {
                setBusyKey(key, false)
            }
        }
    }

    fun checkLinkHealth(url: String) {
        if (url.isBlank()) return
        val key = "check_link_$url"
        viewModelScope.launch {
            setBusyKey(key, true)
            _uiState.update { it.copy(linkCheckOutput = "Checking $url...") }
            ApiClient.checkLinkHealth(url, force = true).onSuccess { r ->
                _uiState.update { it.copy(linkCheckOutput = "${r.statusLabel} • ${r.message}".trim()) }
            }.onFailure { err ->
                _uiState.update { it.copy(linkCheckOutput = "Check failed: ${err.message}") }
            }
            setBusyKey(key, false)
        }
    }

    // ==================== NOTIFICATIONS ====================

    private fun formatPushDeliveryReport(json: org.json.JSONObject, audience: String): String {
        val reason = json.optString("reason")
            .ifBlank { json.optString("error") }
            .ifBlank { json.optString("warning") }
        val totalUsers = json.optInt("totalUsers", -1)
        val okUsers = json.optInt("successfulUsers", json.optInt("successCount", 0))
        val failUsers = json.optInt("failedUsers", json.optInt("failureCount", 0))
        val totalTokens = json.optInt("totalTokens", json.optInt("attemptedTokenCount", -1))
        val okTokens = json.optInt("successfulTokens", json.optInt("deliveredTokenCount", json.optInt("deviceTokenCount", 0)))
        val failTokens = json.optInt("failedTokens", json.optInt("tokenFailureCount", 0))
        val skippedDisabled = json.optInt("skippedDisabledUsers", json.optInt("skippedDisabledCount", 0))
        val duplicateTokenUsers = json.optInt("duplicateTokenUsers", 0)
        val noTokenUsers = json.optInt("noTokenUsers", json.optInt("noTokenCount", 0))
        val prunedTokens = json.optInt("prunedTokens", 0)
        val deliveryMode = json.optString("deliveryMode", "")

        val lines = mutableListOf<String>()
        if (reason.isNotBlank()) {
            lines.add("Reason: $reason")
        } else {
            val tag = when (audience.lowercase(Locale.US)) {
                "registered" -> "Registered Users"
                "guests" -> "Guests"
                "specific" -> "Targeted Users"
                else -> "All Users"
            }
            lines.add(if (json.optBoolean("success", true)) "Push sent to $tag" else "Push delivery failed")
        }

        if (deliveryMode != "topic_fallback" && (totalUsers >= 0 || totalTokens >= 0)) {
            val uTotal = if (totalUsers >= 0) totalUsers else (okUsers + failUsers + skippedDisabled + duplicateTokenUsers + noTokenUsers)
            val tTotal = if (totalTokens >= 0) totalTokens else (okTokens + failTokens)
            lines.add("Users: $okUsers/$uTotal ok • $failUsers failed | Tokens: $okTokens/$tTotal ok • $failTokens failed")
            val extras = mutableListOf<String>()
            if (skippedDisabled > 0) extras.add("Skipped (Disabled): $skippedDisabled")
            if (duplicateTokenUsers > 0) extras.add("Duplicates Skipped: $duplicateTokenUsers")
            if (noTokenUsers > 0) extras.add("No Token: $noTokenUsers")
            if (prunedTokens > 0) extras.add("Cleaned: $prunedTokens")
            if (extras.isNotEmpty()) lines.add(extras.joinToString(" • "))
        }

        val reasonsArr = json.optJSONArray("failureReasons")
        if (reasonsArr != null && reasonsArr.length() > 0) {
            val topReasons = mutableListOf<String>()
            for (i in 0 until minOf(reasonsArr.length(), 3)) {
                val item = reasonsArr.optJSONObject(i) ?: continue
                val msg = item.optString("message").trim()
                val cnt = item.optInt("count", 0)
                if (msg.isNotBlank()) {
                    topReasons.add("$msg ($cnt)")
                }
            }
            if (topReasons.isNotEmpty()) {
                lines.add("Failure Details: ${topReasons.joinToString("; ")}")
            }
        }
        return lines.joinToString("\n")
    }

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
        sendEmail: Boolean,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        if (!sendFcm && !sendEmail) {
            val msg = "Select at least one delivery method (Push or Email)"
            showToast(msg)
            onComplete?.invoke(false, msg)
            return
        }
        if (title.isBlank() || body.isBlank()) {
            val msg = "Title and message body are required"
            showToast(msg)
            onComplete?.invoke(false, msg)
            return
        }
        val cleanAudience = targetAudience.trim().lowercase(Locale.US).ifBlank { "all" }
        val effectiveTargetIds = if (cleanAudience == "specific") targetUserIds else emptyList()
        if (cleanAudience == "specific" && effectiveTargetIds.isEmpty()) {
            val msg = "Select at least one target user"
            showToast(msg)
            onComplete?.invoke(false, msg)
            return
        }
        if (_uiState.value.isSendingNotification) return

        val st = _uiState.value
        val adminEmail = st.currentAdmin?.email ?: "Admin"
        val userMap = st.users.associateBy { it.uid }
        val targetNames = if (cleanAudience == "specific") {
            effectiveTargetIds.mapNotNull { uid -> userMap[uid]?.effectiveName }
        } else emptyList()
        val cleanContentId = contentId?.takeIf { it.isNotBlank() }
        val linkedContent = cleanContentId?.let { cid -> st.contentList.find { it.id == cid } }
        val resolvedType = linkedContent?.type ?: contentType?.takeIf { it.isNotBlank() } ?: "custom"
        val effectiveSendEmail = sendEmail && cleanAudience != "guests"

        val cleanButtonLabel = buttonLabel?.trim()?.takeIf { it.isNotBlank() }
        val cleanButtonUrl = ChunkCodec.normalizeNotificationActionUrl(buttonUrl).takeIf { it.isNotBlank() }

        viewModelScope.launch {
            _uiState.update { it.copy(isSendingNotification = true) }
            try {
                val notifId = "ntf_${System.currentTimeMillis()}_${(1000..9999).random()}"
                val createdAt = ChunkCodec.getNowUtcIso()
                val notif = AppNotification(
                    id = notifId,
                    title = title.trim(),
                    body = body.trim(),
                    contentId = cleanContentId,
                    posterUrl = posterUrl?.takeIf { it.isNotBlank() },
                    type = resolvedType,
                    targetAudience = cleanAudience,
                    targetUserIds = effectiveTargetIds,
                    targetUserNames = targetNames,
                    buttonLabel = cleanButtonLabel,
                    buttonUrl = cleanButtonUrl,
                    createdAt = createdAt,
                    createdBy = adminEmail,
                    sendFcm = sendFcm,
                    sendEmail = effectiveSendEmail,
                    isFcmDisabled = !sendFcm
                )

                val deliveredParts = mutableListOf<String>()
                val skipNotes = mutableListOf<String>()
                val errorParts = mutableListOf<String>()

                if (sendFcm) {
                    val uidChunks = if (cleanAudience == "specific" && effectiveTargetIds.size > 400) {
                        effectiveTargetIds.chunked(400)
                    } else {
                        listOf(effectiveTargetIds)
                    }

                    if (uidChunks.size == 1) {
                        ApiClient.sendNotification(
                            title = title.trim(),
                            body = body.trim(),
                            targetAudience = cleanAudience,
                            targetUserIds = uidChunks.first(),
                            posterUrl = posterUrl?.takeIf { it.isNotBlank() },
                            contentId = cleanContentId,
                            contentType = linkedContent?.type ?: contentType?.takeIf { it.isNotBlank() },
                            buttonLabel = cleanButtonLabel,
                            buttonUrl = cleanButtonUrl,
                            sendFcm = true,
                            sendEmail = effectiveSendEmail,
                            id = notifId,
                            createdAt = createdAt
                        ).onSuccess { json ->
                            val okCount = json.optInt("successfulUsers", json.optInt("successCount", 0))
                            val srvSuccess = json.optBoolean("success", true)
                            val report = formatPushDeliveryReport(json, cleanAudience)
                            if (srvSuccess && (okCount > 0 || cleanAudience != "specific")) {
                                deliveredParts.add(report)
                            } else {
                                errorParts.add(report)
                            }
                        }.onFailure { err ->
                            errorParts.add("Push failed: ${err.message}")
                        }
                    } else {
                        var sumTotalUsers = 0
                        var sumOkUsers = 0
                        var sumFailUsers = 0
                        var sumTotalTokens = 0
                        var sumOkTokens = 0
                        var sumFailTokens = 0
                        var sumSkippedDisabled = 0
                        var sumDuplicate = 0
                        var sumNoTokens = 0
                        var sumPruned = 0
                        var anyBatchOk = false
                        val batchErrors = mutableListOf<String>()

                        uidChunks.forEachIndexed { idx, chunkUids ->
                            ApiClient.sendNotification(
                                title = title.trim(),
                                body = body.trim(),
                                targetAudience = cleanAudience,
                                targetUserIds = chunkUids,
                                posterUrl = posterUrl?.takeIf { it.isNotBlank() },
                                contentId = cleanContentId,
                                contentType = linkedContent?.type ?: contentType?.takeIf { it.isNotBlank() },
                                buttonLabel = cleanButtonLabel,
                                buttonUrl = cleanButtonUrl,
                                sendFcm = true,
                                sendEmail = effectiveSendEmail,
                                id = "${notifId}_b${idx + 1}",
                                createdAt = createdAt
                            ).onSuccess { json ->
                                sumTotalUsers += json.optInt("totalUsers", chunkUids.size)
                                val uOk = json.optInt("successfulUsers", json.optInt("successCount", 0))
                                sumOkUsers += uOk
                                sumFailUsers += json.optInt("failedUsers", json.optInt("failureCount", 0))
                                sumTotalTokens += json.optInt("totalTokens", json.optInt("attemptedTokenCount", 0))
                                sumOkTokens += json.optInt("successfulTokens", json.optInt("deliveredTokenCount", 0))
                                sumFailTokens += json.optInt("failedTokens", json.optInt("tokenFailureCount", 0))
                                sumSkippedDisabled += json.optInt("skippedDisabledUsers", json.optInt("skippedDisabledCount", 0))
                                sumDuplicate += json.optInt("duplicateTokenUsers", 0)
                                sumNoTokens += json.optInt("noTokenUsers", json.optInt("noTokenCount", 0))
                                sumPruned += json.optInt("prunedTokens", 0)
                                if (json.optBoolean("success", true) && uOk > 0) {
                                    anyBatchOk = true
                                } else {
                                    val r = json.optString("reason").ifBlank { json.optString("error") }
                                    if (r.isNotBlank()) batchErrors.add(r)
                                }
                            }.onFailure { err ->
                                sumTotalUsers += chunkUids.size
                                batchErrors.add(err.message ?: "Batch ${idx + 1} failed")
                            }
                        }

                        val aggJson = JSONObject().apply {
                            put("success", anyBatchOk && batchErrors.isEmpty())
                            put("totalUsers", sumTotalUsers)
                            put("successfulUsers", sumOkUsers)
                            put("failedUsers", sumFailUsers)
                            put("totalTokens", sumTotalTokens)
                            put("successfulTokens", sumOkTokens)
                            put("failedTokens", sumFailTokens)
                            put("skippedDisabledUsers", sumSkippedDisabled)
                            put("duplicateTokenUsers", sumDuplicate)
                            put("noTokenUsers", sumNoTokens)
                            put("prunedTokens", sumPruned)
                            if (batchErrors.isNotEmpty()) put("reason", batchErrors.first())
                        }
                        val report = formatPushDeliveryReport(aggJson, cleanAudience)
                        if (anyBatchOk && batchErrors.isEmpty()) {
                            deliveredParts.add(report)
                        } else if (anyBatchOk) {
                            deliveredParts.add(report)
                            errorParts.add(batchErrors.first())
                        } else {
                            errorParts.add(report)
                        }
                    }
                }

                if (sendEmail) {
                    if (cleanAudience == "guests") {
                        skipNotes.add("Email skipped (Guests have no email addresses)")
                    } else {
                        val requireNewContent = cleanContentId != null
                        val targetUsersForEmail = if (cleanAudience == "specific") {
                            ChunkCodec.selectLeastActiveEmailUsers(
                                users = effectiveTargetIds.mapNotNull { userMap[it] },
                                limit = 50,
                                requireNewContentPref = requireNewContent
                            )
                        } else {
                            ChunkCodec.selectLeastActiveEmailUsers(
                                users = st.users,
                                limit = 50,
                                requireNewContentPref = requireNewContent
                            )
                        }

                        if (targetUsersForEmail.isNotEmpty()) {
                            val qualName = linkedContent?.qualityId?.let { qid -> st.qualities.find { it.id == qid }?.name }
                            ApiClient.sendMovieEmailNotification(
                                movieTitle = title.trim(),
                                secondTitle = linkedContent?.secondTitle,
                                moviePoster = posterUrl.orEmpty(),
                                movieDescription = body.trim(),
                                customMessage = body.trim(),
                                contentId = cleanContentId,
                                contentType = linkedContent?.type ?: contentType ?: "movie",
                                year = linkedContent?.year,
                                quality = qualName,
                                recipientEmails = targetUsersForEmail.map { it.email.trim() },
                                targetUserIds = targetUsersForEmail.map { it.uid },
                                isManual = true,
                                smtpSettings = st.appSettings.emailSettings,
                                explicitEmptyTargets = true,
                                buttonLabel = cleanButtonLabel,
                                buttonUrl = cleanButtonUrl
                            ).onSuccess { json ->
                                val msg = json.optString("message").takeIf { it.isNotBlank() }
                                val cnt = json.optInt("count", targetUsersForEmail.size)
                                deliveredParts.add(msg ?: "Email sent ($cnt)")
                            }.onFailure { err ->
                                errorParts.add("Email failed: ${err.message}")
                            }
                        } else {
                            skipNotes.add("Email skipped (0 eligible Gmail subscribers)")
                        }
                    }
                }

                val shouldPersistHistory = deliveredParts.isNotEmpty() || (errorParts.isEmpty() && skipNotes.isNotEmpty())
                if (shouldPersistHistory) {
                    val saved = runCatching {
                        repo.saveNotificationLocally(notif, sendFcm = sendFcm, sendEmail = effectiveSendEmail)
                    }.getOrNull()
                    if (saved != null) {
                        _uiState.update { state ->
                            val nextHistory = listOf(saved) + state.notificationHistory.filterNot { it.id == saved.id }
                            state.copy(notificationHistory = nextHistory)
                        }
                    }
                }

                val allOk = errorParts.isEmpty() && (deliveredParts.isNotEmpty() || skipNotes.isNotEmpty())
                val summary = (deliveredParts + skipNotes + errorParts)
                    .filter { it.isNotBlank() }
                    .joinToString("\n")
                    .ifBlank { "Notification dispatched" }
                _uiState.update { it.copy(isSendingNotification = false) }
                showToast(summary.lineSequence().firstOrNull()?.takeIf { it.isNotBlank() } ?: summary)
                onComplete?.invoke(allOk, summary)
            } catch (e: Exception) {
                _uiState.update { it.copy(isSendingNotification = false) }
                val msg = "Send failed: ${e.message}"
                showToast(msg)
                onComplete?.invoke(false, msg)
            }
        }
    }

    fun deleteNotificationHistoryItem(id: String) {
        val key = "del_notif_$id"
        if (key in _uiState.value.busyActionKeys) return
        viewModelScope.launch {
            setBusyKey(key, true)
            try {
                repo.deleteNotificationLocally(id)
                _uiState.update { state ->
                    val updated = state.notificationHistory.filterNot { it.id == id }
                    state.copy(notificationHistory = updated)
                }
                showToast("Notification deleted")
            } catch (e: Exception) {
                showToast("Delete failed: ${e.message}")
            } finally {
                setBusyKey(key, false)
            }
        }
    }

    fun clearExpiryCheckSummary() {
        _uiState.update { it.copy(lastExpiryCheckSummary = null, lastExpiryCheckResult = null) }
    }

    fun runExpiryCheck(
        force: Boolean = false,
        targetUserId: String? = null,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        if (_uiState.value.isRunningExpiryCheck) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningExpiryCheck = true) }
            val adminUid = _uiState.value.currentAdmin?.uid
            ApiClient.runExpiryCheck(
                adminUid = adminUid,
                force = force,
                targetUserId = targetUserId
            ).onSuccess { json ->
                val errorsArr = json.optJSONArray("errors")
                val errorsList = if (errorsArr != null) {
                    (0 until errorsArr.length()).mapNotNull { idx -> errorsArr.optString(idx).takeIf { it.isNotBlank() } }
                } else emptyList()
                val result = ExpiryCheckResult(
                    totalUsersChecked = json.optInt("totalUsersChecked", 0),
                    expiredUsersFound = json.optInt("expiredUsersFound", 0),
                    notificationsSent = json.optInt("notificationsSent", 0),
                    emailsSent = json.optInt("emailsSent", 0),
                    fcmSent = json.optInt("fcmSent", 0),
                    inAppCreated = json.optInt("inAppCreated", 0),
                    skippedAlreadyNotified = json.optInt("skippedAlreadyNotified", 0),
                    errors = errorsList
                )
                val summary = json.optString("message").takeIf { it.isNotBlank() } ?: buildString {
                    append("Checked ${result.totalUsersChecked} user(s) • Expired found: ${result.expiredUsersFound}")
                    append(" • Notified: ${result.notificationsSent}")
                    append(" (Email ${result.emailsSent}, Push ${result.fcmSent}, In-App ${result.inAppCreated})")
                    if (result.skippedAlreadyNotified > 0) append(" • Skipped: ${result.skippedAlreadyNotified}")
                    if (result.errors.isNotEmpty()) append(" • Errors: ${result.errors.size}")
                }
                _uiState.update {
                    it.copy(
                        isRunningExpiryCheck = false,
                        lastExpiryCheckSummary = summary,
                        lastExpiryCheckResult = result
                    )
                }
                showToast(summary)
                onComplete?.invoke(true, summary)
            }.onFailure { err ->
                val msg = "Expiry check failed: ${err.message}"
                _uiState.update { it.copy(isRunningExpiryCheck = false) }
                showToast(msg)
                onComplete?.invoke(false, msg)
            }
        }
    }

    fun saveTemplate(
        name: String,
        title: String,
        body: String,
        buttonLabel: String?,
        buttonUrl: String?,
        onDone: () -> Unit = {}
    ) {
        saveOrUpdateTemplate(null, name, title, body, buttonLabel, buttonUrl, onDone)
    }

    fun saveOrUpdateTemplate(
        templateId: String? = null,
        name: String,
        title: String,
        body: String,
        buttonLabel: String?,
        buttonUrl: String?,
        onDone: () -> Unit = {}
    ) {
        if (_uiState.value.isSavingTemplate) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingTemplate = true) }
            try {
                val id = templateId?.takeIf { it.isNotBlank() } ?: "tpl_${System.currentTimeMillis()}"
                val existingCreated = _uiState.value.notificationTemplates.find { it.id == id }?.createdAt
                repo.saveNotificationTemplate(
                    NotificationTemplate(id, name, title, body, buttonLabel, buttonUrl, existingCreated ?: ChunkCodec.getNowUtcIso())
                )
                val fresh = repo.fetchNotificationTemplates(forceNetwork = true)
                _uiState.update { it.copy(notificationTemplates = fresh, isSavingTemplate = false) }
                showToast(if (templateId.isNullOrBlank()) "Template saved" else "Template updated")
                onDone()
            } catch (e: Exception) {
                _uiState.update { it.copy(isSavingTemplate = false) }
                showToast("Template error: ${e.message}")
            }
        }
    }

    fun deleteTemplate(id: String) {
        val key = "del_tpl_$id"
        if (key in _uiState.value.busyActionKeys) return
        viewModelScope.launch {
            setBusyKey(key, true)
            try {
                repo.deleteNotificationTemplate(id)
                _uiState.update { state ->
                    val updated = state.notificationTemplates.filterNot { it.id == id }
                    LocalAdminCache.saveNotificationTemplates(updated)
                    state.copy(notificationTemplates = updated)
                }
                showToast("Template removed")
            } catch (e: Exception) {
                showToast("Delete failed: ${e.message}")
            } finally {
                setBusyKey(key, false)
            }
        }
    }

    // ==================== INCOME ====================

    fun addIncomeRecord(amount: Double, description: String, userName: String, dateIso: String) {
        val key = "add_income"
        if (key in _uiState.value.busyActionKeys) return
        viewModelScope.launch {
            setBusyKey(key, true)
            try {
                val newRec = IncomeRecord("inc_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}", null, userName.ifBlank { "Anonymous" }, amount, description, dateIso)
                val updated = (listOf(newRec) + _uiState.value.incomeRecords).sortedByDescending { it.date }
                repo.saveIncomeRecords(updated)
                _uiState.update { it.copy(incomeRecords = updated) }
                showToast("Income recorded")
            } catch (e: Exception) {
                showToast("Error: ${e.message}")
            } finally {
                setBusyKey(key, false)
            }
        }
    }

    fun deleteIncomeRecord(id: String) {
        val key = "del_income_$id"
        if (key in _uiState.value.busyActionKeys) return
        viewModelScope.launch {
            setBusyKey(key, true)
            try {
                val updated = _uiState.value.incomeRecords.filterNot { it.id == id }
                repo.saveIncomeRecords(updated)
                _uiState.update { it.copy(incomeRecords = updated) }
                showToast("Income entry deleted")
            } catch (e: Exception) {
                showToast("Error: ${e.message}")
            } finally {
                setBusyKey(key, false)
            }
        }
    }

    // ==================== SETTINGS & DB SYNC ====================

    fun saveAppSettings(updated: AppSettings, onDone: () -> Unit = {}) {
        if (_uiState.value.isSavingSettings) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingSettings = true) }
            try {
                val saved = repo.saveAppSettings(updated)
                _uiState.update {
                    it.copy(
                        appSettings = updated,
                        rawSettingsData = saved.rawMap,
                        isSavingSettings = false
                    )
                }

                var notice = "Admin settings saved; R2 publish skipped (not authenticated)"
                val idToken = getFirebaseIdToken(forceRefresh = false).ifBlank {
                    getFirebaseIdToken(forceRefresh = true)
                }
                if (idToken.isNotBlank()) {
                    val publicJson = ChunkCodec.mapToJson(saved.publicMap)
                    val r2Res = runCatching {
                        executeWithTokenRefresh(idToken) { tok ->
                            ApiClient.syncR2Settings(publicJson, saved.updatedAt, tok).getOrThrow()
                        }.first
                    }
                    r2Res.onSuccess { resp ->
                        val syncedVer = resp.optString("settingsVersion").trim().ifBlank { saved.updatedAt }
                        withContext(Dispatchers.IO) {
                            val publicDigest = CatalogSyncEngine.computeChunkPayloadDigest(
                                LocalSyncCategory.SETTINGS,
                                saved.publicMap
                            )
                            val r2Digests = LocalAdminCache.loadTargetSyncedDigests(SyncTargetType.R2)
                            r2Digests["settings"] = SavedRemoteSyncRecord(
                                digest = publicDigest,
                                remoteVersion = syncedVer
                            )
                            LocalAdminCache.saveTargetSyncedDigests(SyncTargetType.R2, r2Digests)
                            LocalAdminCache.pendingSettingsUpdates = false
                        }
                        notice = "Public appsettings.json published to Cloudflare R2. Admin settings saved separately."
                    }.onFailure { err ->
                        notice = "Admin settings saved, but R2 publish failed: ${err.message}"
                    }
                }
                showToast(notice)
                onDone()
            } catch (e: Exception) {
                _uiState.update { it.copy(isSavingSettings = false) }
                showToast("Save settings failed: ${e.message}")
            }
        }
    }

    fun testSmtpEmail(toEmail: String) {
        if (toEmail.isBlank()) {
            showToast("Enter a recipient email address to test")
            return
        }
        if (_uiState.value.isTestingSmtp) return
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingSmtp = true, lastSmtpTestResult = null) }
            ApiClient.testSmtpSettings(toEmail.trim(), _uiState.value.appSettings.emailSettings)
                .onSuccess { json ->
                    val prov = json.optString("provider").takeIf { it.isNotBlank() }?.let { " [$it]" }.orEmpty()
                    val msg = json.optString("message").ifBlank { "Test email sent to ${toEmail.trim()}" } + prov
                    _uiState.update { it.copy(isTestingSmtp = false, lastSmtpTestResult = true to msg) }
                    showToast(msg)
                }
                .onFailure { err ->
                    val msg = err.message ?: "SMTP test failed"
                    _uiState.update { it.copy(isTestingSmtp = false, lastSmtpTestResult = false to msg) }
                    showToast("SMTP test failed: $msg")
                }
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

    fun clearSyncLogs() {
        _uiState.update { it.copy(syncLogs = emptyList()) }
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
                loadAllAdminData(isManualRefresh = true, forceFull = true)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isRunningSync = false, syncLogs = listOf("Pull error: ${err.message}") + it.syncLogs)
                }
                showToast("Sync pull failed: ${err.message}")
            }
        }
    }
}
