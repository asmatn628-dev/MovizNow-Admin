package com.moviznow.admin.data.model

data class FcmNotificationPrefs(
    val enabled: Boolean = true,
    val newContent: Boolean = true,
    val membershipAlerts: Boolean = true,
    val orders: Boolean = true
)

data class EmailNotificationPrefs(
    val enabled: Boolean = true,
    val loginAlerts: Boolean = true,
    val newContent: Boolean = true,
    val membershipAlerts: Boolean = true,
    val orders: Boolean = true
)

data class NotificationPreferences(
    val fcm: FcmNotificationPrefs = FcmNotificationPrefs(),
    val email: EmailNotificationPrefs = EmailNotificationPrefs()
)

data class UserProfile(
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoURL: String? = null,
    val role: String = "user",
    val status: String = "pending",
    val previousStatus: String? = null,
    val phone: String? = null,
    val city: String? = null,
    val gender: String? = null,
    val dob: String? = null,
    val preferredLanguage: String? = null,
    val referredBy: String? = null,
    val expiryDate: String? = null,
    val assignedContent: List<String> = emptyList(),
    val permissions: List<String> = emptyList(),
    val watchLater: List<String> = emptyList(),
    val favorites: List<String> = emptyList(),
    val clickHistory: List<ClickHistoryEntry> = emptyList(),
    val createdAt: String = "",
    val updatedAt: String? = null,
    val lastActive: String? = null,
    val sessionsCount: Int = 0,
    val timeSpent: Long = 0L,
    val fcmToken: String? = null,
    val notification: String? = null,
    val emailNotificationsEnabled: Boolean = true,
    val isFcmDisabled: Boolean = false,
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    val web: Boolean = false,
    val android: Boolean = false,
    val conshare: Boolean = false,
    val isUserManager: Boolean = false,
    val managedBy: String? = null,
    val deviceOs: String? = null,
    val deviceModel: String? = null,
    val deviceType: String? = null,
    val orders: List<OrderRecord> = emptyList(),
    val movieRequests: List<MovieRequestRecord> = emptyList(),
    val reportedLinks: List<ReportedLinkRecord> = emptyList(),
    val isWhitelisted: Boolean = false,
    val hasPassword: Boolean = false,
    val requirePasswordReset: Boolean = false,
    val isGoogleUser: Boolean = false,
    val rawFields: Map<String, Any?> = emptyMap()
) {
    val effectiveName: String
        get() = displayName.takeIf { it.isNotBlank() && it != "No Name" && it != "null" }
            ?: email.takeIf { it.isNotBlank() && !it.endsWith("@moviznow.com") }
            ?: phone?.takeIf { it.isNotBlank() }
            ?: "User"

    val isAndroidUser: Boolean
        get() = android || deviceOs.equals("android", ignoreCase = true)

    val fcmStatus: FcmStatus
        get() = when {
            !fcmToken.isNullOrBlank() && notification != "no" && !isFcmDisabled -> FcmStatus.ACTIVE
            !fcmToken.isNullOrBlank() -> FcmStatus.DISABLED_IN_SETTINGS
            notification == "no" -> FcmStatus.OPTED_OUT
            else -> FcmStatus.NOT_REGISTERED
        }
}

enum class FcmStatus {
    ACTIVE,
    DISABLED_IN_SETTINGS,
    OPTED_OUT,
    NOT_REGISTERED
}

data class UserReview(
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val rating: Int = 5,
    val comment: String = "",
    val date: String = ""
)

data class WhitelistEntry(
    val rawEntry: String = "",
    val phone: String = "",
    val uid: String = "",
    val isPendingUid: Boolean = false,
    val displayName: String? = null,
    val email: String? = null,
    val status: String? = null
)

data class GoogleContactPerson(
    val resourceName: String = "",
    val etag: String = "*",
    val displayName: String = "",
    val givenName: String = "",
    val familyName: String = "",
    val phones: List<String> = emptyList(),
    val emails: List<String> = emptyList(),
    val dobString: String? = null,
    val membershipGroupResourceNames: List<String> = emptyList()
)

data class ContactComparisonItem(
    val user: UserProfile,
    val status: String, // mismatch | missing | synced
    val googlePerson: GoogleContactPerson? = null,
    val currentGoogleName: String = "",
    val expectedTargetName: String = "",
    val changeReason: String = "",
    val oldPrefix: String = "",
    val newPrefix: String = "",
    val phone: String = "",
    val normalizedPhone: String = ""
)

data class ContactsComparisonReport(
    val totalChecked: Int = 0,
    val mismatches: List<ContactComparisonItem> = emptyList(),
    val missing: List<ContactComparisonItem> = emptyList(),
    val synced: List<ContactComparisonItem> = emptyList()
)

data class GoogleContactsConfig(
    val connected: Boolean = false,
    val email: String? = null,
    val accessToken: String? = null,
    val expiryMillis: Long = 0L,
    val hasRefreshToken: Boolean = false,
    val updatedAt: String? = null,
    val pendingSyncUids: List<String> = emptyList()
)

data class ClickHistoryEntry(
    val id: String = "unknown",
    val label: String = "",
    val title: String = "",
    val clicks: Int = 1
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
    val accountTitle: String? = null,
    val accountNumberLast4: String? = null,
    val paymentDateTime: String? = null,
    val paymentScreenshotUrl: String? = null,
    val senderBank: String? = null,
    val paymentMethodId: String? = null,
    val paymentMethodName: String? = null,
    val verifiedBy: String? = null,
    val verifiedAt: String? = null,
    val matchedEmailId: String? = null,
    val matchedEmailSubject: String? = null,
    val matchedEmailSnippet: String? = null,
    val matchedEmailDate: String? = null,
    val aiVerificationAttempted: Boolean = false,
    val aiVerificationReason: String? = null,
    val aiConfidence: String? = null,
    val allowAutoApproval: Boolean = true
)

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
    val createdAt: String = ""
)

data class LinkDef(
    val id: String = "",
    val name: String = "",
    val url: String = "",
    val size: String = "",
    val unit: String = "MB",
    val tinyUrl: String? = null
)

data class TrailerItem(
    val id: String = "",
    val url: String = "",
    val title: String = "",
    val youtubeTitle: String? = null,
    val seasonNumber: Int? = null
)

data class Episode(
    val id: String = "",
    val episodeNumber: Int = 1,
    val title: String = "",
    val description: String = "",
    val duration: String = "",
    val airDate: String? = null,
    val isUpcoming: Boolean = false,
    val links: List<LinkDef> = emptyList()
)

data class Season(
    val id: String = "",
    val seasonNumber: Int = 1,
    val title: String = "",
    val year: Int? = null,
    val airDate: String? = null,
    val isUpcoming: Boolean = false,
    val trailerUrl: String = "",
    val isFullSeasonMkv: Boolean = false,
    val folderLink: String = "",
    val zipLinks: List<LinkDef> = emptyList(),
    val mkvLinks: List<LinkDef> = emptyList(),
    val episodes: List<Episode> = emptyList()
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
    val year: Int = 2026,
    val releaseDate: String? = null,
    val runtime: String? = null,
    val country: String? = null,
    val ottPlatform: String? = null,
    val subtitles: Boolean = false,
    val status: String = "published", // published | draft | selected_content
    val isUpcoming: Boolean = false,
    val order: Int = 0,
    val chunkId: String? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
    val addedBy: String? = null,
    val addedByName: String? = null,
    val addedByRole: String? = null,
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
    val createdAt: String = "",
    val createdBy: String = ""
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
    val labelColor: String = "",
    val textColor: String = "#FFFFFF",
    val iconUrl: String = "",
    val allowAutoApproval: Boolean = true
)

data class EmailSettingsConfig(
    val resendApiKey: String = "",
    val smtpHost: String = "smtp.gmail.com",
    val smtpPort: Int = 587,
    val smtpUser: String = "",
    val smtpPass: String = "",
    val smtpSecure: Boolean = false,
    val senderName: String = "MovizNow",
    val senderEmail: String = "",
    val enableWelcomeEmail: Boolean = true,
    val enableNewContentEmail: Boolean = true
)

data class ServiceAccountTarget(
    val id: String = "",
    val title: String = "",
    val databaseId: String = "(default)",
    val key: String = ""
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
    val scrollingText: String = "",
    val itemsPerPage: Int = 20,
    val recentViewLimit: Int = 10,
    val recommendedLimit: Int = 10,
    val isTrialEnabled: Boolean = true,
    val isPhoneLoginEnabled: Boolean = true,
    val isAdminContactEnabled: Boolean = true,
    val isPaymentEnabled: Boolean = true,
    val isMaintenanceModeEnabled: Boolean = false,
    val maintenanceMessage: String = "App is currently under maintenance. Please try again later.",
    val maintenanceEndTime: String? = null,
    val whatsappChannelLink: String = "",
    val whatsappClipsLink: String = "",
    val bankAccounts: List<BankAccount> = emptyList(),
    val adminTabsOrder: List<String> = listOf(
        "Dashboard", "Analytics", "Orders", "Content", "Collections", "Users",
        "UserManagers", "SelectedContent", "Income", "ErrorLinks",
        "ReportedLinks", "Notifications", "Requests", "Sync"
    ),
    val hiddenAdminTabs: List<String> = emptyList(),
    val emailSettings: EmailSettingsConfig = EmailSettingsConfig(),
    val serviceAccounts: ServiceAccountsConfig = ServiceAccountsConfig()
)

data class TmdbSearchResult(
    val id: Int,
    val title: String,
    val type: String,
    val year: Int,
    val overview: String,
    val posterUrl: String,
    val voteAverage: String,
    val releaseDate: String
)

data class TmdbDetailedMetadata(
    val tmdbId: Int = 0,
    val title: String = "",
    val secondTitle: String? = null,
    val type: String = "movie",
    val year: Int = 2026,
    val releaseDate: String = "",
    val overview: String = "",
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val trailerUrl: String = "",
    val imdbId: String? = null,
    val imdbLink: String? = null,
    val imdbRating: String? = null,
    val runtime: String? = null,
    val country: String? = null,
    val ottPlatform: String? = null,
    val cast: List<String> = emptyList(),
    val genreNames: List<String> = emptyList(),
    val seasons: List<Season> = emptyList()
)

data class SyncStatusResult(
    val sourceConnected: Boolean = false,
    val targetConnected: Boolean = false,
    val sourceKeyExists: Boolean = false,
    val targetKeyExists: Boolean = false,
    val message: String = ""
)

data class CatalogErrorLink(
    val uid: String = "",
    val contentId: String = "",
    val contentTitle: String = "",
    val contentType: String = "movie",
    val listType: String = "movie", // movie | zip | mkv | episode
    val seasonIndex: Int? = null,
    val episodeIndex: Int? = null,
    val linkIndex: Int = 0,
    val location: String = "",
    val link: LinkDef = LinkDef(),
    val errorDetail: String = "",
    val category: String = "Unknown",
    val fetchedSize: String? = null,
    val fetchedUnit: String? = null,
    val createdAt: String = ""
)

data class ExtractedLinkCandidate(
    val title: String = "",
    val url: String = "",
    val size: String = "",
    val unit: String = "MB"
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

data class GmailStatusResult(
    val connected: Boolean = false,
    val isValid: Boolean = false,
    val connectedEmail: String? = null,
    val messagesTotal: Int? = null,
    val errorDetail: String? = null
)

data class BankEmailPreview(
    val id: String = "",
    val subject: String = "",
    val from: String = "",
    val date: String = "",
    val snippet: String = ""
)

data class SyncDiffItem(
    val id: String = "",
    val title: String = "",
    val type: String = "", // missing_in_target | missing_in_source | different
    val sourceJson: String = "",
    val targetJson: String = ""
)

data class SyncDiffSummary(
    val collection: String = "",
    val missingInTarget: Int = 0,
    val missingInSource: Int = 0,
    val different: Int = 0,
    val items: List<SyncDiffItem> = emptyList()
)

data class ExpiryCheckResult(
    val totalUsersChecked: Int = 0,
    val expiredUsersFound: Int = 0,
    val emailsSent: Int = 0,
    val inAppCreated: Int = 0,
    val skippedAlreadyNotified: Int = 0,
    val errors: List<String> = emptyList()
)

data class AiVerifyBanner(
    val orderId: String = "",
    val success: Boolean = false,
    val message: String = ""
)

data class SmtpTestResult(
    val success: Boolean = false,
    val message: String = ""
)
