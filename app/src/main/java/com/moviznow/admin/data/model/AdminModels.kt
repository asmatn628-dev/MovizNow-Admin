package com.moviznow.admin.data.model

data class WebDeviceInfo(
    val osVersion: String = "Unknown",
    val deviceName: String = "Unknown",
    val model: String = "Unknown",
    val osName: String = "Unknown",
    val osType: String = "desktop",
    val ram: String = "Unknown",
    val rom: String = "Unknown"
)

data class AndroidDeviceInfo(
    val androidVersion: String = "Unknown",
    val deviceName: String = "Unknown",
    val model: String = "Unknown",
    val osName: String = "Android",
    val ram: String = "Unknown",
    val rom: String = "Unknown"
)

data class UserProfile(
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoURL: String? = null,
    val role: String = "user",
    val status: String = "pending",
    val phone: String? = null,
    val city: String? = null,
    val dob: String? = null,
    val gender: String? = null,
    val expiryDate: String? = null,
    val previousStatus: String? = null,
    val preferredLanguage: String? = null,
    val assignedContent: List<String> = emptyList(),
    val watchLater: List<String> = emptyList(),
    val favorites: List<String> = emptyList(),
    val clickHistory: List<ClickHistoryEntry> = emptyList(),
    val webClickHistory: List<ClickHistoryEntry> = emptyList(),
    val createdAt: String = "",
    val updatedAt: String? = null,
    val lastActive: String? = null,
    val sessionsCount: Int = 0,
    val timeSpent: Long = 0L,
    val androidTimeSpent: Long = 0L,
    val fcmToken: String? = null,
    val notification: String? = null,
    val emailNotificationsEnabled: Boolean = true,
    val emailNotificationsDisabled: Boolean = false,
    val isEmailUnsubscribed: Boolean = false,
    val isFcmDisabled: Boolean = false,
    val expiryNoticeSent: Boolean = false,
    val expiryNoticeSentDate: String? = null,
    val lastExpiryNoticeFor: String? = null,
    val lastExpiryNoticeSentAt: String? = null,
    val web: Boolean = false,
    val android: Boolean = false,
    val conshare: Boolean = false,
    val isUserManager: Boolean = false,
    val managedBy: String? = null,
    val deviceOs: String? = null,
    val deviceModel: String? = null,
    val deviceType: String? = null,
    val webDevice: WebDeviceInfo? = null,
    val androidDevice: AndroidDeviceInfo? = null,
    val orders: List<OrderRecord> = emptyList(),
    val playSub: Map<String, Any?>? = null,
    val movieRequests: List<MovieRequestRecord> = emptyList(),
    val reportedLinks: List<ReportedLinkRecord> = emptyList(),
    val isWhitelisted: Boolean = false,
    val hasPassword: Boolean = false,
    val requirePasswordReset: Boolean = false,
    val isGoogleUser: Boolean = false,
    val trialActivated: Boolean = false,
    val referralCode: String? = null,
    val referredBy: String? = null,
    val permissions: List<String> = emptyList(),
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    val hasRegistryFcm: Boolean = false,
    val hasWebRegistryFcm: Boolean = false,
    val hasAndroidRegistryFcm: Boolean = false,
    val rawFields: Map<String, Any?> = emptyMap()
) {
    val effectiveName: String
        get() = displayName.takeIf { it.isNotBlank() && it != "No Name" && it != "null" }
            ?: email.takeIf { it.isNotBlank() && !it.endsWith("@moviznow.com") }
            ?: phone?.takeIf { it.isNotBlank() }
            ?: "User"

    val isAndroidUser: Boolean
        get() = android || androidDevice != null || deviceOs.equals("android", ignoreCase = true)

    val isWebUser: Boolean
        get() = web || webDevice != null

    val totalTimeSpent: Long
        get() = timeSpent + androidTimeSpent

    val isWebFcmActive: Boolean
        get() = hasWebRegistryFcm && notificationPreferences.fcm.enabled && notification != "no" && !isFcmDisabled

    val isAndroidFcmActive: Boolean
        get() = hasAndroidRegistryFcm && notificationPreferences.androidFcm.all

    val fcmStatus: FcmStatus
        get() {
            val hasToken = hasWebRegistryFcm || hasAndroidRegistryFcm
            val webEnabled = notificationPreferences.fcm.enabled && notification != "no" && !isFcmDisabled
            val androidEnabled = notificationPreferences.androidFcm.all
            return when {
                isWebFcmActive || isAndroidFcmActive -> FcmStatus.ACTIVE
                hasToken -> FcmStatus.DISABLED_IN_SETTINGS
                !(webEnabled || androidEnabled) -> FcmStatus.OPTED_OUT
                else -> FcmStatus.NOT_REGISTERED
            }
        }
}

enum class FcmStatus {
    ACTIVE,
    DISABLED_IN_SETTINGS,
    OPTED_OUT,
    NOT_REGISTERED
}

data class FcmChannelPrefs(
    val enabled: Boolean = true,
    val newContent: Boolean = true,
    val membership: Boolean = true,
    val orders: Boolean = true
)

data class AndroidFcmChannelPrefs(
    val all: Boolean = true,
    val content: Boolean = true,
    val membership: Boolean = true,
    val orders: Boolean = true,
    val general: Boolean = true
) {
    fun toCompactMap(): Map<String, Boolean> = mapOf(
        "all" to all,
        "c" to content,
        "m" to membership,
        "o" to orders,
        "g" to general
    )

    companion object {
        fun fromMap(raw: Map<*, *>?): AndroidFcmChannelPrefs {
            if (raw == null) return AndroidFcmChannelPrefs()
            return AndroidFcmChannelPrefs(
                all = raw["all"] != false,
                content = (raw["c"] ?: raw["content"]) != false,
                membership = (raw["m"] ?: raw["membership"]) != false,
                orders = (raw["o"] ?: raw["orders"]) != false,
                general = (raw["g"] ?: raw["general"]) != false
            )
        }
    }
}

data class EmailChannelPrefs(
    val enabled: Boolean = true,
    val loginAlerts: Boolean = true,
    val newContent: Boolean = true,
    val membership: Boolean = true,
    val orders: Boolean = true
)

data class NotificationPreferences(
    val fcm: FcmChannelPrefs = FcmChannelPrefs(),
    val androidFcm: AndroidFcmChannelPrefs = AndroidFcmChannelPrefs(),
    val email: EmailChannelPrefs = EmailChannelPrefs(),
    val androidChannels: Map<String, Boolean> = emptyMap()
)

data class UserReview(
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val city: String = "",
    val rating: Double = 5.0,
    val comment: String = "",
    val createdAt: String = ""
)

data class ClickHistoryEntry(
    val id: String = "unknown",
    val label: String = "",
    val title: String = "",
    val clicks: Int = 1,
    val links: Map<String, Int> = emptyMap(),
    val lastClickedAt: String? = null,
    val platform: String = ""
)

data class CartItem(
    val contentId: String = "",
    val title: String = "",
    val type: String = "movie",
    val seasonId: String? = null,
    val seasonNumber: Int? = null,
    val price: Double = 0.0
)

data class OrderRecord(
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val userRole: String = "user",
    val type: String = "membership", // membership | content
    val amount: Double = 0.0,
    val status: String = "pending", // pending | approved | declined | cancelled
    val createdAt: String = "",
    val months: Int = 1,
    val planName: String? = null,
    val planRole: String? = null,
    val items: List<CartItem> = emptyList(),
    val trxId: String? = null,
    val senderBank: String? = null,
    val scrnsht: String = "no",
    val paymentScreenshotUrl: String? = null,
    val isPlayOrder: Boolean = false,
    val playSub: Map<String, Any?>? = null
) {
    val hasScreenshot: Boolean
        get() = scrnsht.equals("yes", ignoreCase = true) || !paymentScreenshotUrl.isNullOrBlank()
}

data class MovieRequestRecord(
    val id: String = "",
    val title: String = "",
    val type: String = "movie", // movie | series
    val year: String? = null,
    val status: String = "pending", // pending | added | rejected
    val createdAt: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val requestedBy: List<String> = emptyList(),
    val requestCount: Int = 1,
    val linkedContentId: String? = null,
    val adminComment: String? = null
)

data class ReportedLinkRecord(
    val id: String = "",
    val clid: String = "",
    val userId: String = "",
    val userName: String = "",
    val contentId: String = "",
    val contentTitle: String = "",
    val contentType: String = "movie",
    val linkId: String = "",
    val linkName: String = "",
    val linkUrl: String = "",
    val reason: String? = null,
    val status: String = "pending", // pending | resolved
    val platform: String = "w", // w | a
    val createdAt: String = "",
    val updatedAt: String = ""
)

data class LinkDef(
    val id: String = "",
    val name: String = "",
    val url: String = "",
    val size: String = "",
    val unit: String = "MB",
    val tinyUrl: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val isFullSeasonMkv: Boolean = false,
    val isFullSeasonZip: Boolean = false,
    val isSample: Boolean = false
)

data class TrailerItem(
    val id: String = "",
    val title: String = "",
    val url: String = "",
    val youtubeTitle: String? = null,
    val seasonNumber: Int? = null
)

data class Episode(
    val id: String = "",
    val episodeNumber: Int = 1,
    val title: String = "",
    val description: String = "",
    val duration: String = "",
    val links: List<LinkDef> = emptyList(),
    val isUpcoming: Boolean = false,
    val airDate: String = ""
)

data class Season(
    val id: String = "",
    val seasonNumber: Int = 1,
    val title: String = "",
    val year: Int? = null,
    val trailerUrl: String = "",
    val isFullSeasonMkv: Boolean = false,
    val folderLink: String = "",
    val zipLinks: List<LinkDef> = emptyList(),
    val mkvLinks: List<LinkDef> = emptyList(),
    val episodes: List<Episode> = emptyList(),
    val isUpcoming: Boolean = false,
    val airDate: String = ""
)

data class ContentItem(
    val id: String = "",
    val type: String = "movie", // movie | series
    val title: String = "",
    val secondTitle: String? = null,
    val description: String = "",
    val posterUrl: String = "",
    val backdropUrl: String? = null,
    val trailerUrl: String = "",
    val trailerTitle: String? = null,
    val trailerYoutubeTitle: String? = null,
    val trailerSeasonNumber: Int? = null,
    val trailers: List<TrailerItem> = emptyList(),
    val sampleUrl: String? = null,
    val imdbLink: String? = null,
    val imdbRating: String? = null,
    val genreIds: List<String> = emptyList(),
    val languageIds: List<String> = emptyList(),
    val qualityId: String? = null,
    val cast: List<String> = emptyList(),
    val year: Int = 2027,
    val releaseDate: String? = null,
    val runtime: String? = null,
    val country: String? = null,
    val ottPlatform: String? = null,
    val subtitles: Boolean = false,
    val status: String = "published", // published | draft | selected_content
    val isUpcoming: Boolean = false,
    val upcomingDate: String? = null,
    val order: Int = 0,
    val chunkId: String? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
    val addedBy: String? = null,
    val addedByRole: String? = null,
    val addedByName: String? = null,
    val movieLinks: List<LinkDef> = emptyList(),
    val fullSeasonZip: List<LinkDef> = emptyList(),
    val fullSeasonMkv: List<LinkDef> = emptyList(),
    val seasons: List<Season> = emptyList()
)

data class Genre(
    val id: String = "",
    val name: String = "",
    val order: Int = 0
)

data class Language(
    val id: String = "",
    val name: String = "",
    val order: Int = 0
)

data class Quality(
    val id: String = "",
    val name: String = "",
    val color: String? = null,
    val order: Int = 0
)

data class AppCollection(
    val id: String = "",
    val title: String = "",
    val description: String? = null,
    val contentIds: List<String> = emptyList(),
    val order: Int = 0,
    val createdAt: String = "",
    val updatedAt: String = ""
)

data class IncomeRecord(
    val id: String = "",
    val userId: String? = null,
    val userName: String = "Anonymous",
    val amount: Double = 0.0,
    val description: String = "",
    val date: String = ""
)

data class AppNotification(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val contentId: String? = null,
    val posterUrl: String? = null,
    val type: String = "custom",
    val targetAudience: String = "all",
    val targetUserIds: List<String> = emptyList(),
    val targetUserNames: List<String> = emptyList(),
    val buttonLabel: String? = null,
    val buttonUrl: String? = null,
    val sendFcm: Boolean = true,
    val sendEmail: Boolean = false,
    val isFcmDisabled: Boolean = false,
    val createdAt: String = "",
    val createdBy: String = ""
)

data class ExpiryCheckResult(
    val totalUsersChecked: Int = 0,
    val expiredUsersFound: Int = 0,
    val notificationsSent: Int = 0,
    val emailsSent: Int = 0,
    val fcmSent: Int = 0,
    val inAppCreated: Int = 0,
    val skippedAlreadyNotified: Int = 0,
    val errors: List<String> = emptyList()
)

data class NotificationTemplate(
    val id: String = "",
    val name: String = "",
    val title: String = "",
    val body: String = "",
    val buttonLabel: String? = null,
    val buttonUrl: String? = null,
    val createdAt: String = ""
)

data class BankAccount(
    val id: String = "",
    val name: String = "",
    val accountNumber: String = "",
    val accountTitle: String = "",
    val color: String = "#10B981",
    val labelColor: String? = null,
    val textColor: String? = null,
    val iconUrl: String? = null
)

data class EmailSettings(
    val resendApiKey: String = "",
    val resendWebhookSecret: String = "",
    val emailProvider: String = "auto", // auto | resend | smtp
    val smtpHost: String = "",
    val smtpPort: Int = 465,
    val smtpUser: String = "",
    val smtpPass: String = "",
    val smtpSecure: Boolean = true,
    val senderName: String = "MovizNow",
    val senderEmail: String = "",
    val enableWelcomeEmail: Boolean = true,
    val enableNewContentEmail: Boolean = true
)

data class ServiceAccountTarget(
    val id: String = "",
    val title: String = "",
    val key: String = "",
    val databaseId: String = "moviznow-app"
)

data class ServiceAccountsConfig(
    val sourceKey: String = "",
    val targets: List<ServiceAccountTarget> = emptyList()
)

data class AppSettings(
    val headerText: String = "MovizNow",
    val membershipFee: Double = 200.0,
    val movieFee: Double = 50.0,
    val seasonFee: Double = 100.0,
    val supportNumber: String = "3416286423",
    val accountTitle: String = "Asmat Ullah",
    val accountNumber: String = "03416286423",
    val defaultAppImage: String = "",
    val paymentDetails: String = "",
    val itemsPerPage: Int = 20,
    val recentViewLimit: Int = 20,
    val recommendedLimit: Int = 12,
    val isTrialEnabled: Boolean = true,
    val isPhoneLoginEnabled: Boolean = true,
    val isAdminContactEnabled: Boolean = true,
    val isPaymentEnabled: Boolean = true,
    val isMaintenanceModeEnabled: Boolean = false,
    val maintenanceMessage: String = "App is currently under maintenance. Please try again later.",
    val maintenanceEndTime: String? = null,
    val whatsappChannelLink: String = "",
    val whatsappClipsLink: String = "",
    val scrollingText: String = "",
    val apkDownloadUrl: String = "",
    val apkVersion: String = "",
    val bankAccounts: List<BankAccount> = emptyList(),
    val hiddenAdminTabs: List<String> = emptyList(),
    val adminTabsOrder: List<String> = listOf(
        "dashboard", "users", "user_managers", "orders", "content", "taxonomy", "error_links",
        "notifications", "emails", "analytics", "income", "requests", "reported_links",
        "selected_content", "sync", "settings"
    ),
    val emailSettings: EmailSettings = EmailSettings(),
    val serviceAccounts: ServiceAccountsConfig = ServiceAccountsConfig(),
    val githubToken: String = "",
    val githubRepo: String = ""
)

data class DomainSettings(
    val hubcloud: String = "https://hubcloud.mov",
    val moviesdrive: String = "https://new3.moviesdrive.christmas",
    val skymovies: String = "https://new4.skymovieshd.clinic",
    val filmygo: String = "https://filmycab.im",
    val hdhub4u: String = "https://new5.hdhub4u.cl",
    val filmyfly: String = "https://filmyfly.army"
)

data class YoutubeTrailerOption(
    val id: String = "",
    val title: String = "",
    val url: String = ""
)

data class SharePrepResult(
    val formattedText: String = "",
    val urlMap: Map<String, String> = emptyMap(),
    val updatedContent: ContentItem = ContentItem(),
    val missingFieldsPrompt: Boolean = false,
    val missingReason: String = "",
    val meetsRequirements: Boolean = true,
    val warnings: List<String> = emptyList()
)

data class TmdbSearchResult(
    val id: Int,
    val title: String,
    val type: String,
    val year: Int,
    val overview: String,
    val posterUrl: String,
    val backdropUrl: String? = null,
    val voteAverage: String,
    val releaseDate: String,
    val imdbId: String? = null,
    val runtime: String? = null,
    val country: String? = null,
    val genres: List<String> = emptyList(),
    val cast: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    val ottPlatform: String? = null,
    val trailerUrl: String? = null,
    val trailerTitle: String? = null,
    val secondTitle: String? = null,
    val originalTitle: String? = null,
    val popularity: Double = 0.0,
    val voteCount: Int = 0,
    val trailerSource: String? = null,
    val youtubeTrailerOptions: List<YoutubeTrailerOption> = emptyList()
)

data class LinkCheckCandidate(
    val text: String = "",
    val href: String = ""
)

data class LinkCheckResult(
    val url: String = "",
    val finalUrl: String? = null,
    val ok: Boolean = false,
    val statusLabel: String = "UNKNOWN", // WORKING | REDIRECT | BROKEN | EXPIRED | TIMEOUT | SERVER_DOWN | UNREACHABLE | SMALL_FILE | MISSING_FILENAME | MISSING_METADATA | SIZE_MISMATCH | UNKNOWN
    val message: String = "",
    val fileName: String? = null,
    val fileSize: Long = 0L,
    val fileSizeText: String? = null,
    val qualityLabel: String? = null,
    val codecLabel: String? = null,
    val audioLabel: String? = null,
    val printQualityLabel: String? = null,
    val subtitleLabel: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val isFullSeasonMkv: Boolean = false,
    val isFullSeasonZip: Boolean = false,
    val isSample: Boolean = false,
    val isHevc: Boolean = false,
    val isDual: Boolean = false,
    val hasPixeldrain: Boolean = false,
    val candidates: List<LinkCheckCandidate> = emptyList(),
    val source: String? = null,
    val confidenceScore: Int = 0,
    val mismatchWarnings: List<String> = emptyList(),
    val year: Int? = null,
    val locationTag: String? = null,
    val locationName: String? = null,
    val linkName: String? = null
)

data class BatchMediaPreferences(
    val fetchTitle: Boolean = false,
    val fetchSecondTitle: Boolean = true,
    val fetchPoster: Boolean = true,
    val fetchBackdrop: Boolean = true,
    val fetchDescription: Boolean = true,
    val fetchTrailer: Boolean = true,
    val fetchGenres: Boolean = true,
    val fetchLanguages: Boolean = true,
    val fetchQuality: Boolean = true,
    val fetchCast: Boolean = true,
    val fetchImdbLink: Boolean = true,
    val fetchImdbRating: Boolean = true,
    val fetchYear: Boolean = true,
    val fetchReleaseDate: Boolean = true,
    val fetchRuntime: Boolean = true,
    val fetchCountry: Boolean = true,
    val fetchOttPlatform: Boolean = true,
    val fetchSubtitles: Boolean = true,
    val fetchSeasons: Boolean = true,
    val addUpcomingEpisodes: Boolean = false,
    val airDates: Boolean = true
)

data class BatchReviewItem(
    val id: String = "",
    val originalQuery: String = "",
    val sourceTitle: String = "",
    val title: String = "",
    val secondTitle: String? = null,
    val year: Int = 2027,
    val type: String = "movie",
    val imdbId: String? = null,
    val tmdbId: Int? = null,
    val posterUrl: String = "",
    val backdropUrl: String? = null,
    val description: String = "",
    val cast: List<String> = emptyList(),
    val genreIds: List<String> = emptyList(),
    val languageIds: List<String> = emptyList(),
    val qualityId: String? = null,
    val runtime: String? = null,
    val country: String? = null,
    val imdbRating: String? = null,
    val releaseDate: String? = null,
    val trailerUrl: String = "",
    val trailerTitle: String? = null,
    val sampleUrl: String? = null,
    val ottPlatform: String? = null,
    val subtitles: Boolean = false,
    val status: String = "published",
    val links: List<LinkDef> = emptyList(),
    val seasons: List<Season> = emptyList(),
    val isComplete: Boolean = false,
    val providerUsed: String = "",
    val selected: Boolean = true,
    val isDuplicate: Boolean = false,
    val existingContentId: String? = null,
    val yearWarning: Boolean = false,
    val error: String? = null
)

data class TelegramDownloadResult(
    val title: String = "",
    val directUrl: String = "",
    val fileName: String = "",
    val size: String = "",
    val rawJson: String = ""
)

data class UpgradeCandidate(
    val content: ContentItem,
    val currentMaxQuality: String = "SD/CAM",
    val currentLinksCount: Int = 0,
    val newLinks: List<LinkDef> = emptyList(),
    val newProvider: String = "",
    val newQualitySummary: String = "",
    val detectedLanguages: List<String> = emptyList(),
    val printQuality: String? = null,
    val subtitles: Boolean = false,
    val sampleUrl: String? = null,
    val selected: Boolean = true
)

data class CatalogPostItem(
    val title: String = "",
    val url: String = "",
    val poster: String? = null,
    val provider: String = "",
    val year: Int? = null,
    val isAvailableInLibrary: Boolean = false,
    val matchedContentId: String? = null,
    val matchedContentTitle: String? = null,
    val availabilityReason: String? = null,
    val availabilityBadge: String = "Missing",
    val matchedContentYear: Int? = null,
    val parsedTitle: String? = null,
    val parsedSeason: Int? = null,
    val parsedEpisode: Int? = null
)

data class CatalogPostsPageResult(
    val posts: List<CatalogPostItem> = emptyList(),
    val totalFound: Int = 0,
    val totalPages: Int = 1,
    val hasMore: Boolean = false,
    val pageUrl: String = "",
    val page: Int = 1
)

data class WaterfallSearchResult(
    val links: List<LinkDef> = emptyList(),
    val results: List<LinkCheckResult> = emptyList(),
    val tmdbData: TmdbSearchResult? = null,
    val detectedLanguages: List<String> = emptyList(),
    val printQuality: String? = null,
    val subtitles: Boolean = false,
    val sampleUrl: String? = null,
    val providerUsed: String = "",
    val isComplete: Boolean = false,
    val has480p: Boolean = false,
    val has720p: Boolean = false,
    val has1080p: Boolean = false,
    val has2160p: Boolean = false,
    val hasHdVersion: Boolean = false,
    val stoppedReason: String? = null,
    val logs: List<String> = emptyList()
)

data class SyncStatusResult(
    val sourceConnected: Boolean = false,
    val targetConnected: Boolean = false,
    val sourceKeyExists: Boolean = false,
    val targetKeyExists: Boolean = false,
    val message: String = ""
)

data class SyncDiffItem(
    val id: String = "",
    val label: String = "",
    val type: String = "different", // missing_in_target | missing_in_source | different
    val sourceTime: String? = null,
    val targetTime: String? = null,
    val details: String? = null,
    val sourceDataJson: String? = null,
    val targetDataJson: String? = null
)

data class SyncDiffSummary(
    val collection: String = "",
    val missingInTarget: Int = 0,
    val missingInSource: Int = 0,
    val different: Int = 0,
    val items: List<SyncDiffItem> = emptyList()
)

data class CatalogErrorLink(
    val uid: String = "",
    val contentId: String = "",
    val contentTitle: String = "",
    val contentYear: Int? = null,
    val contentType: String = "movie",
    val listType: String = "movie", // movie | zip | mkv | episode
    val seasonIndex: Int? = null,
    val episodeIndex: Int? = null,
    val linkIndex: Int = 0,
    val location: String = "",
    val link: LinkDef = LinkDef(),
    val errorDetail: String = "",
    val category: String = "Unknown",
    val createdAt: String? = null
)

data class ExtractedLinkCandidate(
    val title: String = "",
    val url: String = "",
    val size: String = "",
    val unit: String = "MB",
    val quality: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val rawQuality: String? = null,
    val fileName: String? = null,
    val isSample: Boolean = false,
    val isPack: Boolean = false,
    val isSingleEpisode: Boolean = false,
    val isHevc: Boolean = false,
    val seasonEpLabel: String? = null,
    val bytes: Long = 0L,
    val headingText: String? = null,
    val postUrl: String? = null
)

data class WhatsAppLookupResult(
    val isWhitelisted: Boolean = false,
    val standardizedPhone: String = "",
    val uid: String? = null,
    val email: String = "",
    val displayName: String = "",
    val hasPassword: Boolean = false,
    val isGoogleUser: Boolean = false,
    val role: String = "user",
    val status: String = "active"
)

data class GoogleContactPerson(
    val resourceName: String = "",
    val etag: String = "",
    val displayName: String = "",
    val phoneNumbers: List<String> = emptyList(),
    val emailAddresses: List<String> = emptyList(),
    val biography: String? = null,
    val birthday: String? = null,
    val photoUrl: String? = null,
    val city: String? = null,
    val organizationCompany: String? = null,
    val organizationTitle: String? = null,
    val expiryEventDate: String? = null,
    val groupTitles: List<String> = emptyList(),
    val isPhoneLocalAccount: Boolean = false,
    val noteRowCount: Int = 0
)

data class GoogleContactComparisonItem(
    val user: UserProfile,
    val matchedContact: GoogleContactPerson? = null,
    val expectedContactName: String = "",
    val currentContactName: String = "",
    val action: String = "create", // create | update | synced
    val diffReason: String = "",
    val selected: Boolean = true,
    val isManagedByMovizNow: Boolean = false
)

data class ChunkMetaEntry(
    val key: String = "",
    val updatedAt: String = "",
    val count: Int? = null,
    val rawValue: String = ""
)

data class FcmRegistryInfo(
    val uid: String = "",
    val tokenFound: Boolean = false,
    val tokenPreview: String? = null,
    val updatedAt: String? = null,
    val deviceInfo: String? = null,
    val webRegistered: Boolean = false,
    val androidRegistered: Boolean = false,
    val adminRegistered: Boolean = false
)

data class PendingChangeItem(
    val category: String, // content | collection | genre | language | quality | user
    val id: String,
    val title: String,
    val action: String, // Update / Add | Delete | Reorder
    val detail: String = ""
)

data class AdminUpdateInfo(
    val latestVersionCode: Int,
    val latestVersionName: String,
    val minSupportedVersionCode: Int = 1,
    val releaseNotes: String = "",
    val apkUrl: String = "",
    val fileName: String = "",
    val sizeBytes: Long = 0L,
    val size: String = "",
    val productionBuildDateTime: String = "",
    val mandatory: Boolean = false
) {
    val isUpdateAvailable: Boolean
        get() = latestVersionCode > com.moviznow.admin.BuildConfig.VERSION_CODE
}

data class ReceivedEmailAttachment(
    val id: String = "",
    val filename: String = "attachment",
    val size: Long = 0L,
    val contentType: String = "application/octet-stream",
    val contentId: String? = null,
    val contentDisposition: String? = null
)

data class ReceivedEmailSummary(
    val id: String = "",
    val from: String = "",
    val fromName: String = "",
    val fromEmail: String = "",
    val to: List<String> = emptyList(),
    val cc: List<String> = emptyList(),
    val replyTo: List<String> = emptyList(),
    val subject: String = "(No subject)",
    val createdAt: String = "",
    val messageId: String = "",
    val attachmentCount: Int = 0,
    val attachments: List<ReceivedEmailAttachment> = emptyList()
)

data class ReceivedEmailDetail(
    val id: String = "",
    val from: String = "",
    val fromName: String = "",
    val fromEmail: String = "",
    val suggestedReplyTo: String = "",
    val to: List<String> = emptyList(),
    val cc: List<String> = emptyList(),
    val replyTo: List<String> = emptyList(),
    val subject: String = "(No subject)",
    val createdAt: String = "",
    val messageId: String = "",
    val html: String = "",
    val text: String = "",
    val hasHtml: Boolean = false,
    val attachments: List<ReceivedEmailAttachment> = emptyList()
)

data class SentEmailSummary(
    val id: String = "",
    val from: String = "",
    val fromName: String = "",
    val fromEmail: String = "",
    val to: List<String> = emptyList(),
    val cc: List<String> = emptyList(),
    val bcc: List<String> = emptyList(),
    val replyTo: List<String> = emptyList(),
    val subject: String = "(No subject)",
    val createdAt: String = "",
    val scheduledAt: String? = null,
    val messageId: String = "",
    val lastEvent: String = "sent"
)

data class SentEmailDetail(
    val id: String = "",
    val from: String = "",
    val fromName: String = "",
    val fromEmail: String = "",
    val to: List<String> = emptyList(),
    val cc: List<String> = emptyList(),
    val bcc: List<String> = emptyList(),
    val replyTo: List<String> = emptyList(),
    val subject: String = "(No subject)",
    val createdAt: String = "",
    val scheduledAt: String? = null,
    val messageId: String = "",
    val lastEvent: String = "sent",
    val html: String = "",
    val text: String = "",
    val hasHtml: Boolean = false
)

