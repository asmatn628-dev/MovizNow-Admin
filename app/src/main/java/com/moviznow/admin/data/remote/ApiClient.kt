package com.moviznow.admin.data.remote

import com.moviznow.admin.BuildConfig
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.firebase.LinkCheckerUtils
import com.moviznow.admin.data.util.PosterUrlUtils
import com.moviznow.admin.data.util.RemoteTargetDigestEntry
import com.moviznow.admin.data.model.CatalogPostItem
import com.moviznow.admin.data.model.CatalogPostsPageResult
import com.moviznow.admin.data.model.DomainSettings
import com.moviznow.admin.data.model.EmailSettings
import com.moviznow.admin.data.model.ExtractedLinkCandidate
import com.moviznow.admin.data.model.Language
import com.moviznow.admin.data.model.LinkCheckCandidate
import com.moviznow.admin.data.model.LinkCheckResult
import com.moviznow.admin.data.model.Quality
import com.moviznow.admin.data.model.ReceivedEmailAttachment
import com.moviznow.admin.data.model.ReceivedEmailDetail
import com.moviznow.admin.data.model.ReceivedEmailSummary
import com.moviznow.admin.data.model.SentEmailDetail
import com.moviznow.admin.data.model.SentEmailSummary
import com.moviznow.admin.data.model.Season
import com.moviznow.admin.data.model.Episode
import com.moviznow.admin.data.model.SyncDiffItem
import com.moviznow.admin.data.model.SyncDiffSummary
import com.moviznow.admin.data.model.SyncStatusResult
import com.moviznow.admin.data.model.TelegramDownloadResult
import com.moviznow.admin.data.model.TmdbSearchResult
import com.moviznow.admin.data.model.YoutubeTrailerOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

data class BatchLinkHealthItem(
    val ok: Boolean,
    val statusLabel: String,
    val message: String,
    val fileSizeText: String? = null
)

data class ProviderScrapeResponse(
    val providerName: String = "",
    val isSearch: Boolean = false,
    val posts: List<CatalogPostItem> = emptyList(),
    val hits: List<ExtractedLinkCandidate> = emptyList(),
    val extractedUrl: String? = null,
    val isMovie: Boolean = false,
    val isSeries: Boolean = false,
    val postTitle: String? = null,
    val totalFound: Int = 0,
    val totalPages: Int = 1,
    val hasMore: Boolean = false
)

data class ReceivedEmailsListResult(
    val configured: Boolean = true,
    val senderDomain: String = "",
    val emails: List<ReceivedEmailSummary> = emptyList(),
    val hasMore: Boolean = false,
    val lastId: String? = null,
    val error: String? = null,
    val hint: String? = null
)

data class SentEmailsListResult(
    val configured: Boolean = true,
    val senderEmail: String = "",
    val senderDomain: String = "",
    val emails: List<SentEmailSummary> = emptyList(),
    val eventCounts: Map<String, Int> = emptyMap(),
    val hasMore: Boolean = false,
    val lastId: String? = null,
    val error: String? = null,
    val hint: String? = null
)

class ApiHttpException(val statusCode: Int, message: String) : Exception(message)

object ApiClient {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val syncClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    private val catalogClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .callTimeout(40, TimeUnit.SECONDS)
        .build()

    private val defaultBaseUrl: String = BuildConfig.API_BASE_URL.trimEnd('/')

    fun setBaseUrl(url: String) {
        DomainOverrideSupport.updateBaseUrl(url)
    }

    fun getBaseUrl(): String = DomainOverrideSupport.resolveBaseUrl(defaultBaseUrl)

    private suspend fun postJsonWithClient(
        httpClient: OkHttpClient,
        path: String,
        body: JSONObject,
        headers: Map<String, String> = emptyMap()
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        try {
            val url = if (path.startsWith("http")) path else "${getBaseUrl()}$path"
            val builder = Request.Builder()
                .url(url)
                .post(body.toString().toRequestBody(jsonMediaType))
                .header("Accept", "application/json")
            headers.forEach { (k, v) -> builder.header(k, v) }
            httpClient.newCall(builder.build()).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                val json = try {
                    if (raw.trim().startsWith("{")) JSONObject(raw)
                    else JSONObject().put("raw", raw)
                } catch (_: Exception) {
                    JSONObject().put("raw", raw)
                }
                if (!res.isSuccessful) {
                    val friendlyHttp = when (res.code) {
                        504 -> "HTTP 504 Gateway Timeout (server timed out)"
                        502, 503 -> "HTTP ${res.code} Service temporarily unavailable"
                        else -> "HTTP ${res.code}"
                    }
                    val errMsg = json.optString("error")
                        .ifBlank { json.optString("reason") }
                        .ifBlank { json.optString("message") }
                        .ifBlank { json.optJSONObject("error")?.optString("message").orEmpty() }
                        .ifBlank { friendlyHttp }
                    Result.failure(ApiHttpException(res.code, errMsg))
                } else {
                    Result.success(json)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun getJsonWithClient(
        httpClient: OkHttpClient,
        path: String,
        headers: Map<String, String> = emptyMap()
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        try {
            val url = if (path.startsWith("http")) path else "${getBaseUrl()}$path"
            val builder = Request.Builder()
                .url(url)
                .get()
                .header("Accept", "application/json")
            headers.forEach { (k, v) -> builder.header(k, v) }
            httpClient.newCall(builder.build()).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                val json = try {
                    if (raw.trim().startsWith("{")) JSONObject(raw)
                    else JSONObject().put("raw", raw)
                } catch (_: Exception) {
                    JSONObject().put("raw", raw)
                }
                if (!res.isSuccessful) {
                    val friendlyHttp = when (res.code) {
                        504 -> "HTTP 504 Gateway Timeout (server timed out)"
                        502, 503 -> "HTTP ${res.code} Service temporarily unavailable"
                        else -> "HTTP ${res.code}"
                    }
                    val errMsg = json.optString("error")
                        .ifBlank { json.optString("reason") }
                        .ifBlank { json.optString("message") }
                        .ifBlank { friendlyHttp }
                    val hint = json.optString("hint")
                    val fullMsg = if (hint.isNotBlank()) "$errMsg\n$hint" else errMsg
                    Result.failure(ApiHttpException(res.code, fullMsg))
                } else {
                    Result.success(json)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun postJson(
        path: String,
        body: JSONObject,
        headers: Map<String, String> = emptyMap()
    ): Result<JSONObject> = postJsonWithClient(client, path, body, headers)

    suspend fun patchJson(
        path: String,
        body: JSONObject,
        headers: Map<String, String> = emptyMap()
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        try {
            val url = if (path.startsWith("http")) path else "${getBaseUrl()}$path"
            val builder = Request.Builder()
                .url(url)
                .patch(body.toString().toRequestBody(jsonMediaType))
                .header("Accept", "application/json")
            headers.forEach { (k, v) -> builder.header(k, v) }
            client.newCall(builder.build()).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                val json = try {
                    if (raw.trim().startsWith("{")) JSONObject(raw) else JSONObject().put("raw", raw)
                } catch (_: Exception) {
                    JSONObject().put("raw", raw)
                }
                if (!res.isSuccessful) {
                    val errMsg = json.optString("error")
                        .ifBlank { json.optString("message") }
                        .ifBlank { json.optJSONObject("error")?.optString("message").orEmpty() }
                        .ifBlank { "HTTP ${res.code}" }
                    Result.failure(Exception(errMsg))
                } else {
                    Result.success(json)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getJson(
        path: String,
        headers: Map<String, String> = emptyMap()
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        try {
            val url = if (path.startsWith("http")) path else "${getBaseUrl()}$path"
            val builder = Request.Builder()
                .url(url)
                .get()
                .header("Accept", "application/json")
            headers.forEach { (k, v) -> builder.header(k, v) }
            client.newCall(builder.build()).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                val json = try {
                    if (raw.trim().startsWith("{")) JSONObject(raw)
                    else JSONObject().put("raw", raw)
                } catch (_: Exception) {
                    JSONObject().put("raw", raw)
                }
                if (!res.isSuccessful) {
                    val errMsg = json.optString("error")
                        .ifBlank { json.optString("message") }
                        .ifBlank { json.optJSONObject("error")?.optString("message").orEmpty() }
                        .ifBlank { "HTTP ${res.code}" }
                    Result.failure(Exception(errMsg))
                } else {
                    Result.success(json)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getScraperJson(
        path: String,
        headers: Map<String, String> = emptyMap()
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        suspendCancellableCoroutine { cont ->
            try {
                val url = if (path.startsWith("http")) path else "${getBaseUrl()}$path"
                val builder = Request.Builder()
                    .url(url)
                    .get()
                    .header("Accept", "application/json")
                headers.forEach { (k, v) -> builder.header(k, v) }
                val call = catalogClient.newCall(builder.build())
                cont.invokeOnCancellation {
                    runCatching { call.cancel() }
                }
                call.enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (cont.isActive) cont.resume(Result.failure(e))
                    }

                    override fun onResponse(call: Call, response: Response) {
                        response.use { res ->
                            try {
                                val raw = res.body?.string().orEmpty()
                                val json = try {
                                    if (raw.trim().startsWith("{")) JSONObject(raw)
                                    else JSONObject().put("raw", raw)
                                } catch (_: Exception) {
                                    JSONObject().put("raw", raw)
                                }
                                if (!res.isSuccessful) {
                                    val errMsg = json.optString("error")
                                        .ifBlank { json.optString("message") }
                                        .ifBlank { json.optJSONObject("error")?.optString("message").orEmpty() }
                                        .ifBlank { "HTTP ${res.code}" }
                                    if (cont.isActive) cont.resume(Result.failure(Exception(errMsg)))
                                } else {
                                    if (cont.isActive) cont.resume(Result.success(json))
                                }
                            } catch (e: Exception) {
                                if (cont.isActive) cont.resume(Result.failure(e))
                            }
                        }
                    }
                })
            } catch (e: Exception) {
                if (cont.isActive) cont.resume(Result.failure(e))
            }
        }
    }

    // ==================== AUTH & PASSWORD ENDPOINTS ====================

    suspend fun setInitialPassword(
        uid: String,
        phone: String,
        password: String,
        displayName: String? = null,
        email: String? = null
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("uid", uid)
            put("phone", phone)
            put("password", password)
            if (!displayName.isNullOrBlank()) put("displayName", displayName.trim())
            if (!email.isNullOrBlank()) put("email", email.trim())
        }
        return postJson("/api/auth/set-initial-password", payload)
    }

    suspend fun sendLoginOtp(
        uid: String,
        phone: String,
        email: String,
        displayName: String? = null
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("uid", uid)
            put("phone", phone)
            put("email", email)
            if (!displayName.isNullOrBlank()) put("displayName", displayName)
        }
        return postJson("/api/email/send-login-otp", payload)
    }

    suspend fun verifyLoginOtp(uid: String, otp: String): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("uid", uid)
            put("otp", otp.trim())
        }
        return postJson("/api/email/verify-login-otp", payload)
    }

    suspend fun completePhonePasswordSetup(
        uid: String,
        phone: String,
        password: String,
        verifyToken: String
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("uid", uid)
            put("phone", phone)
            put("password", password)
            put("verifyToken", verifyToken)
        }
        return postJson("/api/email/complete-phone-password-setup", payload)
    }

    suspend fun adminResetPassword(
        uid: String,
        adminUid: String,
        newPassword: String? = null,
        requirePasswordReset: Boolean = true,
        clearPassword: Boolean = false
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("uid", uid)
            put("adminUid", adminUid)
            if (!newPassword.isNullOrBlank()) put("newPassword", newPassword.trim())
            put("requirePasswordReset", requirePasswordReset)
            put("clearPassword", clearPassword)
        }
        return postJson("/api/admin/reset-password", payload)
    }

    // ==================== NOTIFICATIONS, EMAIL & USERS ====================

    suspend fun sendNotification(
        title: String,
        body: String,
        targetAudience: String,
        targetUserIds: List<String>,
        posterUrl: String? = null,
        contentId: String? = null,
        contentType: String? = null,
        buttonLabel: String? = null,
        buttonUrl: String? = null,
        sendFcm: Boolean = true,
        sendEmail: Boolean = false,
        id: String? = null,
        createdAt: String? = null
    ): Result<JSONObject> {
        val cleanAudience = targetAudience.trim().lowercase(Locale.US).ifBlank { "all" }
        val rawBtnUrl = buttonUrl?.trim()?.takeIf { it.isNotBlank() }
        val normalizedBtnUrl = rawBtnUrl?.let { raw ->
            when {
                raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true) -> raw
                raw.startsWith("/") -> raw
                else -> "/$raw"
            }
        }
        val resolvedUrl = normalizedBtnUrl
            ?: if (!contentId.isNullOrBlank()) {
                val pathPrefix = if (contentType.equals("series", ignoreCase = true)) "/series/" else "/movie/"
                "$pathPrefix$contentId"
            } else "/"

        val rawPoster = posterUrl?.trim()?.takeIf { it.isNotBlank() }?.let { p ->
            val resolved = PosterUrlUtils.resolvePosterUrl(p, contentId)
            if (resolved.startsWith("//")) "https:$resolved" else resolved
        }
        val cleanPoster = rawPoster?.takeIf {
            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
        }

        val payload = JSONObject().apply {
            if (!id.isNullOrBlank()) put("id", id.trim())
            if (!createdAt.isNullOrBlank()) put("createdAt", createdAt.trim())
            put("title", title.trim())
            put("body", body.trim())
            put("targetAudience", cleanAudience)
            if (cleanAudience == "specific" && targetUserIds.isNotEmpty()) {
                put("targetUserIds", JSONArray(targetUserIds))
            }
            if (!cleanPoster.isNullOrBlank()) {
                put("posterUrl", cleanPoster)
                put("imageUrl", cleanPoster)
            }
            if (!contentId.isNullOrBlank()) put("contentId", contentId.trim())
            if (!contentType.isNullOrBlank()) put("contentType", contentType.trim())
            if (!buttonLabel.isNullOrBlank()) put("buttonLabel", buttonLabel.trim())
            if (!normalizedBtnUrl.isNullOrBlank()) put("buttonUrl", normalizedBtnUrl)
            put("url", resolvedUrl)
            put("sendFcm", sendFcm)
            put("sendEmail", sendEmail)
        }
        return postJson("/api/notifications/send", payload)
    }

    suspend fun unsubscribeNotificationToken(token: String, userId: String? = null): Result<JSONObject> {
        val cleanToken = token.trim()
        if (cleanToken.isBlank()) return Result.failure(IllegalArgumentException("Token required"))
        val payload = JSONObject().apply {
            put("token", cleanToken)
            userId?.trim()?.takeIf { it.isNotBlank() }?.let { put("userId", it) }
        }
        return postJson("/api/notifications/unsubscribe", payload)
    }

    suspend fun sendMovieEmailNotification(
        movieTitle: String,
        moviePoster: String = "",
        movieDescription: String = "",
        contentId: String? = null,
        contentType: String = "movie",
        year: Int? = null,
        quality: String? = null,
        recipientEmails: List<String> = emptyList(),
        targetUserIds: List<String> = emptyList(),
        secondTitle: String? = null,
        customMessage: String? = null,
        isManual: Boolean = true,
        smtpSettings: EmailSettings? = null,
        appUrl: String = getBaseUrl(),
        explicitEmptyTargets: Boolean = false,
        buttonLabel: String? = null,
        buttonUrl: String? = null
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("title", movieTitle)
            put("movieTitle", movieTitle)
            if (!secondTitle.isNullOrBlank()) put("secondTitle", secondTitle)
            val resolvedEmailPoster = PosterUrlUtils.resolvePosterUrl(moviePoster, contentId)
            if (resolvedEmailPoster.isNotBlank()) {
                put("posterUrl", resolvedEmailPoster)
                put("moviePoster", resolvedEmailPoster)
            }
            if (movieDescription.isNotBlank()) {
                put("description", movieDescription)
                put("movieDescription", movieDescription)
            }
            if (!contentId.isNullOrBlank()) put("contentId", contentId)
            put("type", contentType)
            put("contentType", contentType)
            if (year != null && year > 0) put("year", year)
            if (!quality.isNullOrBlank()) put("quality", quality)
            if (!customMessage.isNullOrBlank()) put("customMessage", customMessage)
            if (!buttonLabel.isNullOrBlank()) put("buttonLabel", buttonLabel.trim())
            if (!buttonUrl.isNullOrBlank()) put("buttonUrl", buttonUrl.trim())
            if (recipientEmails.isNotEmpty() || explicitEmptyTargets) {
                val arr = JSONArray(recipientEmails)
                put("targetEmails", arr)
                put("recipientEmails", arr)
            }
            if (targetUserIds.isNotEmpty()) put("targetUserIds", JSONArray(targetUserIds))
            put("isManual", isManual)
            put("appUrl", appUrl)
            if (smtpSettings != null) {
                put(
                    "smtpSettings",
                    JSONObject().apply {
                        put("resendApiKey", smtpSettings.resendApiKey)
                        put("emailProvider", smtpSettings.emailProvider)
                        put("smtpHost", smtpSettings.smtpHost)
                        put("smtpPort", smtpSettings.smtpPort)
                        put("smtpUser", smtpSettings.smtpUser)
                        put("smtpPass", smtpSettings.smtpPass)
                        put("smtpSecure", smtpSettings.smtpSecure)
                        put("senderName", smtpSettings.senderName)
                        put("senderEmail", smtpSettings.senderEmail)
                    }
                )
            }
        }
        return postJson("/api/email/send-movie-notification", payload)
    }

    suspend fun testSmtpSettings(
        toEmail: String,
        emailSettings: EmailSettings? = null
    ): Result<JSONObject> {
        val clean = toEmail.trim()
        val payload = JSONObject().apply {
            put("recipientEmail", clean)
            put("to", clean)
            put("testEmail", clean)
            if (emailSettings != null) {
                if (emailSettings.resendApiKey.isNotBlank()) put("resendApiKey", emailSettings.resendApiKey)
                if (emailSettings.smtpHost.isNotBlank()) put("host", emailSettings.smtpHost)
                if (emailSettings.smtpPort > 0) put("port", emailSettings.smtpPort)
                put("secure", emailSettings.smtpSecure)
                if (emailSettings.smtpUser.isNotBlank()) put("user", emailSettings.smtpUser)
                if (emailSettings.smtpPass.isNotBlank()) put("pass", emailSettings.smtpPass)
                if (emailSettings.senderName.isNotBlank()) put("senderName", emailSettings.senderName)
                if (emailSettings.senderEmail.isNotBlank()) put("senderEmail", emailSettings.senderEmail)
            }
        }
        return postJson("/api/email/test-smtp", payload)
    }

    suspend fun runExpiryCheck(
        adminUid: String? = null,
        force: Boolean = false,
        targetUserId: String? = null,
        targetUserIds: List<String> = emptyList()
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            if (!adminUid.isNullOrBlank()) put("adminUid", adminUid)
            put("force", force)
            if (!targetUserId.isNullOrBlank()) put("targetUserId", targetUserId)
            if (targetUserIds.isNotEmpty()) put("targetUserIds", JSONArray(targetUserIds))
        }
        return postJson("/api/notifications/check-expiry", payload)
    }

    suspend fun notifyOrderApproved(
        userId: String,
        orderId: String,
        orderType: String,
        newExpiryDate: String?,
        orderStatus: String = "approved",
        userEmail: String? = null,
        userDisplayName: String? = null,
        smtpSettings: EmailSettings? = null
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("userId", userId)
            put("orderId", orderId)
            put("orderType", orderType)
            put("orderStatus", orderStatus)
            if (!newExpiryDate.isNullOrBlank()) put("newExpiryDate", newExpiryDate)
            if (!userEmail.isNullOrBlank()) put("userEmail", userEmail.trim())
            if (!userDisplayName.isNullOrBlank()) put("userDisplayName", userDisplayName.trim())
            if (smtpSettings != null) {
                put(
                    "smtpSettings",
                    JSONObject().apply {
                        put("resendApiKey", smtpSettings.resendApiKey)
                        put("emailProvider", smtpSettings.emailProvider)
                        put("smtpHost", smtpSettings.smtpHost)
                        put("smtpPort", smtpSettings.smtpPort)
                        put("smtpUser", smtpSettings.smtpUser)
                        put("smtpPass", smtpSettings.smtpPass)
                        put("smtpSecure", smtpSettings.smtpSecure)
                        put("senderName", smtpSettings.senderName)
                        put("senderEmail", smtpSettings.senderEmail)
                    }
                )
            }
        }
        return postJson("/api/notifications/notify-order-approved", payload)
    }

    suspend fun notifyMembershipUpdate(
        userId: String,
        userEmail: String?,
        userDisplayName: String?,
        newExpiryDate: String?,
        previousExpiryDate: String?,
        role: String,
        status: String,
        adminName: String,
        previousRole: String? = null,
        previousStatus: String? = null
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("userId", userId)
            if (!userEmail.isNullOrBlank()) put("userEmail", userEmail)
            if (!userDisplayName.isNullOrBlank()) put("userDisplayName", userDisplayName)
            put("newExpiryDate", newExpiryDate?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }.orEmpty())
            if (!previousExpiryDate.isNullOrBlank()) put("previousExpiryDate", previousExpiryDate)
            put("role", role)
            if (!previousRole.isNullOrBlank()) put("previousRole", previousRole)
            put("status", status)
            if (!previousStatus.isNullOrBlank()) put("previousStatus", previousStatus)
            put("adminName", adminName)
        }
        return postJson("/api/notifications/notify-membership-update", payload)
    }

    suspend fun notifyAssignedContent(
        userId: String,
        addedContentIds: List<String>,
        addedContentTitles: List<String>,
        adminName: String
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("userId", userId)
            put("addedContentIds", JSONArray(addedContentIds))
            if (addedContentTitles.isNotEmpty()) {
                put("addedContentTitles", JSONArray(addedContentTitles))
            }
            put("adminName", adminName)
        }
        return postJson("/api/notifications/notify-assigned-content", payload)
    }

    suspend fun sendUserStatusEmail(
        userId: String,
        email: String,
        displayName: String,
        status: String,
        role: String,
        expiryDate: String?
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("userId", userId)
            put("userEmail", email)
            put("userDisplayName", displayName)
            put("status", status)
            put("role", role)
            if (!expiryDate.isNullOrBlank()) put("expiryDate", expiryDate)
        }
        return postJson("/api/notifications/send-user-status-email", payload)
    }

    suspend fun deleteUsersFromServer(uids: List<String>, adminUid: String): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("uids", JSONArray(uids))
            if (uids.size == 1) put("uid", uids.first())
            put("adminUid", adminUid)
        }
        return postJson("/api/admin/users/delete", payload)
    }

    // ==================== LINK HEALTH, EXTRACTION & PROVIDERS ====================

    suspend fun checkLinkHealth(url: String, force: Boolean = true): Result<LinkCheckResult> {
        val payload = JSONObject().apply {
            put("url", ChunkCodec.normalizeHubcloudDomain(url.trim()))
            put("force", force)
        }
        return postJson("/api/check-link", payload).map { json ->
            parseLinkCheckResult(url, json)
        }
    }

    suspend fun checkLinksBatch(urls: List<String>, force: Boolean = false): Result<Map<String, BatchLinkHealthItem>> {
        val payload = JSONObject().apply {
            put("urls", JSONArray(urls.map { ChunkCodec.normalizeHubcloudDomain(it.trim()) }))
            put("force", force)
        }
        return postJson("/api/check-links-batch", payload).map { json ->
            val resultsObj = json.optJSONObject("results") ?: JSONObject()
            val out = mutableMapOf<String, BatchLinkHealthItem>()
            val keys = resultsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val obj = resultsObj.optJSONObject(k) ?: continue
                out[k] = BatchLinkHealthItem(
                    ok = obj.optBoolean("ok", false),
                    statusLabel = obj.optString("statusLabel", "UNKNOWN"),
                    message = obj.optString("message", ""),
                    fileSizeText = obj.optString("fileSizeText").takeIf { it.isNotBlank() && it != "null" }
                )
            }
            out
        }
    }

    suspend fun checkLinksBatchDetailed(urls: List<String>, force: Boolean = false): Result<List<LinkCheckResult>> {
        val payload = JSONObject().apply {
            put("urls", JSONArray(urls.map { ChunkCodec.normalizeHubcloudDomain(it.trim()) }))
            put("force", force)
        }
        return postJson("/api/check-links-batch", payload).map { json ->
            val resultsObj = json.optJSONObject("results") ?: JSONObject()
            urls.map { origUrl ->
                val norm = ChunkCodec.normalizeHubcloudDomain(origUrl.trim())
                val obj = resultsObj.optJSONObject(norm) ?: resultsObj.optJSONObject(origUrl) ?: JSONObject()
                parseLinkCheckResult(origUrl, obj)
            }
        }
    }

    private fun parseLinkCheckResult(url: String, obj: JSONObject): LinkCheckResult {
        val candArr = obj.optJSONArray("candidates") ?: JSONArray()
        val candidates = (0 until candArr.length()).mapNotNull { i ->
            val c = candArr.optJSONObject(i) ?: return@mapNotNull null
            LinkCheckCandidate(
                text = c.optString("text"),
                href = c.optString("href")
            )
        }
        val warningsArr = obj.optJSONArray("mismatchWarnings") ?: JSONArray()
        val warnings = (0 until warningsArr.length()).mapNotNull { i ->
            warningsArr.optString(i).takeIf { it.isNotBlank() }
        }
        val fileName = obj.optString("fileName").takeIf { it.isNotBlank() && it != "null" }
        val finalUrl = obj.optString("finalUrl").takeIf { it.isNotBlank() && it != "null" }
        val hasPix = obj.optBoolean("hasPixeldrain", false) ||
            (finalUrl ?: url).contains("pixeldrain", true) ||
            candidates.any { it.text.contains("pixeldrain", true) || it.href.contains("pixeldrain", true) }
        val rawText = "${fileName.orEmpty()} ${finalUrl ?: url}".lowercase(Locale.US)
        return LinkCheckResult(
            url = url,
            finalUrl = finalUrl,
            ok = obj.optBoolean("ok", false),
            statusLabel = obj.optString("statusLabel", if (obj.optBoolean("ok")) "WORKING" else "UNKNOWN"),
            message = obj.optString("message", ""),
            fileName = fileName,
            fileSize = obj.optLong("fileSize", 0L),
            fileSizeText = obj.optString("fileSizeText").takeIf { it.isNotBlank() && it != "null" },
            qualityLabel = obj.optString("qualityLabel").takeIf { it.isNotBlank() && it != "null" },
            codecLabel = obj.optString("codecLabel").takeIf { it.isNotBlank() && it != "null" },
            audioLabel = obj.optString("audioLabel").takeIf { it.isNotBlank() && it != "null" },
            printQualityLabel = obj.optString("printQualityLabel").takeIf { it.isNotBlank() && it != "null" },
            subtitleLabel = obj.optString("subtitleLabel").takeIf { it.isNotBlank() && it != "null" },
            season = if (obj.has("season") && !obj.isNull("season")) obj.optInt("season") else null,
            episode = if (obj.has("episode") && !obj.isNull("episode")) obj.optInt("episode") else null,
            isFullSeasonMkv = obj.optBoolean("isFullSeasonMKV", false),
            isFullSeasonZip = obj.optBoolean("isFullSeasonZIP", false),
            isSample = obj.optBoolean("isSample", false) || rawText.contains("sample"),
            isHevc = obj.optString("codecLabel").equals("HEVC", true) || rawText.contains("hevc") || rawText.contains("x265"),
            isDual = rawText.contains("dual") || rawText.contains("multi"),
            hasPixeldrain = hasPix,
            candidates = candidates,
            source = obj.optString("source").takeIf { it.isNotBlank() && it != "null" },
            confidenceScore = obj.optInt("confidenceScore", if (obj.optBoolean("ok")) 80 else 0),
            mismatchWarnings = warnings
        )
    }

    suspend fun extractMDrive(url: String): Result<List<ExtractedLinkCandidate>> {
        val encoded = URLEncoder.encode(url.trim(), "UTF-8")
        return getJson("/api/mdrive?url=$encoded").map { json ->
            parseHitsArray(json.optJSONArray("hits") ?: json.optJSONArray("links"))
        }
    }

    suspend fun extractHubCloud(url: String, force: Boolean = false): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("url", ChunkCodec.normalizeHubcloudDomain(url.trim()))
            put("forceExtract", true)
            put("force", force)
        }
        return postJson("/api/hubcloud/extract", payload)
    }

    suspend fun resolveLatestHubcloudDomain(force: Boolean = false): String? {
        val path = if (force) "/api/domains/hubcloud?force=1" else "/api/domains/hubcloud"
        val res = getJson(path).getOrNull() ?: return null
        val candidate = res.optString("hubcloud")
            .ifBlank { res.optString("domain") }
            .trim()
            .takeIf { it.isNotBlank() && it != "null" }
            ?: return null
        return ChunkCodec.setActiveHubcloudDomain(candidate)
    }

    suspend fun extractHubCloudDirectLink(url: String, force: Boolean = false, checkOnly: Boolean = false): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("url", ChunkCodec.normalizeHubcloudDomain(url.trim()))
            put("checkOnly", checkOnly)
            put("force", force)
        }
        return postJson("/api/hubcloud/direct-link", payload)
    }

    private fun normalizeProviderKey(provider: String): String {
        val p = provider.trim().lowercase(Locale.US)
        return when {
            p.contains("filmygo") || p.contains("filmycab") -> "filmygo"
            p.contains("moviesdrive") || p.contains("mdrive") -> "moviesdrive"
            p.contains("hdhub4u") -> "hdhub4u"
            p.contains("skymovies") -> "skymovies"
            else -> "filmyfly"
        }
    }

    private fun providerApiEndpoint(provider: String): String = when (normalizeProviderKey(provider)) {
        "filmygo" -> "/api/filmygo"
        "moviesdrive" -> "/api/moviesdrive"
        "hdhub4u" -> "/api/hdhub4u"
        "skymovies" -> "/api/skymovieshd"
        else -> "/api/filmyfly"
    }

    private fun hostToken(domainOrUrl: String): String {
        return domainOrUrl.trim()
            .lowercase(Locale.US)
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .substringBefore("/")
            .trim()
    }

    fun isExtractableWrapperUrl(url: String, domainSettings: DomainSettings): Boolean {
        val norm = url.trim().lowercase(Locale.US)
        if (!norm.startsWith("http")) return false
        val mdHost = hostToken(domainSettings.moviesdrive)
        val skyHost = hostToken(domainSettings.skymovies)
        val fgHost = hostToken(domainSettings.filmygo)
        val hdHost = hostToken(domainSettings.hdhub4u)
        val ffHost = hostToken(domainSettings.filmyfly)
        return norm.contains("howblogs.xyz") ||
            norm.contains("sky-blogs.xyz") ||
            norm.contains("filesdl.") ||
            norm.contains("linkmake.") ||
            norm.contains("mdrive.lol") ||
            norm.contains("mdrvie.lol") ||
            norm.contains("moviesdrive.") ||
            norm.contains("moviesdrives.") ||
            norm.contains("workers.dev") ||
            norm.contains("telegra.ph") ||
            norm.contains("filmygo.") ||
            norm.contains("filmycab.") ||
            norm.contains("skymovies") ||
            norm.contains("hdhub4u") ||
            norm.contains("filmyfly") ||
            (mdHost.isNotBlank() && norm.contains(mdHost)) ||
            (skyHost.isNotBlank() && norm.contains(skyHost)) ||
            (fgHost.isNotBlank() && norm.contains(fgHost)) ||
            (hdHost.isNotBlank() && norm.contains(hdHost)) ||
            (ffHost.isNotBlank() && norm.contains(ffHost))
    }

    suspend fun scrapeAnyProviderUrl(
        url: String,
        domainSettings: DomainSettings
    ): Result<ProviderScrapeResponse> {
        val cleanUrl = url.trim()
        val norm = cleanUrl.lowercase(Locale.US)
        val encoded = URLEncoder.encode(cleanUrl, "UTF-8")
        val mdHost = hostToken(domainSettings.moviesdrive)
        val skyHost = hostToken(domainSettings.skymovies)
        val fgHost = hostToken(domainSettings.filmygo)
        val hdHost = hostToken(domainSettings.hdhub4u)
        val ffHost = hostToken(domainSettings.filmyfly)

        return when {
            norm.contains("mdrive.lol") || norm.contains("mdrvie.lol") -> {
                getJson("/api/mdrive?url=$encoded").map { json ->
                    ProviderScrapeResponse(
                        providerName = "MoviesDrive",
                        isSearch = false,
                        hits = parseHitsArray(json.optJSONArray("hits") ?: json.optJSONArray("links")),
                        isMovie = json.optBoolean("is_movie", false),
                        isSeries = json.optBoolean("is_series", false),
                        postTitle = json.optString("post_title").takeIf { it.isNotBlank() && it != "null" }
                    )
                }
            }
            norm.contains("howblogs.xyz") || norm.contains("sky-blogs.xyz") -> {
                getJson("/api/howblogs?url=$encoded").map { json ->
                    val single = json.optString("url").takeIf { it.isNotBlank() && it != "null" }
                    ProviderScrapeResponse(
                        providerName = "HowBlogs",
                        extractedUrl = single,
                        hits = parseHitsArray(json.optJSONArray("hits") ?: json.optJSONArray("links"))
                    )
                }
            }
            norm.contains("filesdl.") || norm.contains("linkmake.") -> {
                getJson("/api/filesdl?url=$encoded").map { json ->
                    val single = json.optString("url").takeIf { it.isNotBlank() && it != "null" }
                    ProviderScrapeResponse(
                        providerName = "FilesDL",
                        extractedUrl = single,
                        hits = parseHitsArray(json.optJSONArray("hits") ?: json.optJSONArray("links"))
                    )
                }
            }
            norm.contains("moviesdrives.") || norm.contains("moviesdrive.") || norm.contains("workers.dev") || norm.contains("telegra.ph") || (mdHost.isNotBlank() && norm.contains(mdHost)) -> {
                getJson("/api/moviesdrive?url=$encoded").map { parseProviderScrapeJson("MoviesDrive", it) }
            }
            norm.contains("filmygo.") || norm.contains("filmycab.") || (fgHost.isNotBlank() && norm.contains(fgHost)) -> {
                getJson("/api/filmygo?url=$encoded").map { parseProviderScrapeJson("FilmyGo", it) }
            }
            norm.contains("hdhub4u") || (hdHost.isNotBlank() && norm.contains(hdHost)) -> {
                getJson("/api/hdhub4u?url=$encoded").map { parseProviderScrapeJson("HDHub4U", it) }
            }
            norm.contains("skymovies") || (skyHost.isNotBlank() && norm.contains(skyHost)) -> {
                getJson("/api/skymovieshd?url=$encoded").map { parseProviderScrapeJson("SkyMoviesHD", it) }
            }
            norm.contains("filmyfly") || (ffHost.isNotBlank() && norm.contains(ffHost)) -> {
                getJson("/api/filmyfly?url=$encoded").map { parseProviderScrapeJson("FilmyFly", it) }
            }
            else -> Result.success(ProviderScrapeResponse(providerName = "Direct", extractedUrl = cleanUrl))
        }
    }

    private fun parsePostsArray(providerLabel: String, arr: JSONArray): List<CatalogPostItem> {
        return (0 until arr.length()).mapNotNull { i ->
            val p = arr.optJSONObject(i) ?: return@mapNotNull null
            val title = p.optString("title")
            val postUrl = p.optString("url")
            if (title.isBlank() || postUrl.isBlank()) return@mapNotNull null
            val parsed = LinkCheckerUtils.extractTitleAndYear(title)
            CatalogPostItem(
                title = title,
                url = postUrl,
                poster = p.optString("image").takeIf { it.isNotBlank() && it != "null" },
                provider = providerLabel,
                year = parsed.year,
                parsedTitle = parsed.title.takeIf { it.isNotBlank() },
                parsedSeason = parsed.season,
                parsedEpisode = parsed.episode
            )
        }
    }

    private fun readTotalFound(json: JSONObject, fallback: Int): Int {
        val raw = when {
            json.has("total_found") && !json.isNull("total_found") -> json.optInt("total_found", 0)
            json.has("totalFound") && !json.isNull("totalFound") -> json.optInt("totalFound", 0)
            json.has("found") && !json.isNull("found") -> json.optInt("found", 0)
            else -> 0
        }
        return if (raw > 0) raw else fallback
    }

    private fun readTotalPages(json: JSONObject, currentPage: Int, hasMore: Boolean): Int {
        val raw = when {
            json.has("total_pages") && !json.isNull("total_pages") -> json.optInt("total_pages", 0)
            json.has("totalPages") && !json.isNull("totalPages") -> json.optInt("totalPages", 0)
            else -> 0
        }
        return when {
            raw > 0 -> maxOf(raw, currentPage)
            hasMore -> currentPage + 1
            else -> currentPage.coerceAtLeast(1)
        }
    }

    private fun parseProviderScrapeJson(providerLabel: String, json: JSONObject): ProviderScrapeResponse {
        val isSearch = json.optBoolean("is_search", false)
        val postsArr = json.optJSONArray("posts") ?: JSONArray()
        val posts = parsePostsArray(providerLabel, postsArr)
        val hitsArr = json.optJSONArray("hits")
            ?: json.optJSONArray("candidates")
            ?: json.optJSONArray("links")
            ?: JSONArray()
        val explicitHasMore = json.optBoolean("has_more", false) || json.optBoolean("hasMore", false)
        val totalPages = readTotalPages(json, 1, explicitHasMore)
        val hasMore = explicitHasMore || totalPages > 1
        val totalFound = readTotalFound(json, posts.size)
        return ProviderScrapeResponse(
            providerName = providerLabel,
            isSearch = isSearch || (posts.isNotEmpty() && hitsArr.length() == 0),
            posts = posts,
            hits = parseHitsArray(hitsArr),
            extractedUrl = json.optString("url").takeIf { it.isNotBlank() && it != "null" },
            isMovie = json.optBoolean("is_movie", false),
            isSeries = json.optBoolean("is_series", false),
            postTitle = json.optString("post_title").takeIf { it.isNotBlank() && it != "null" },
            totalFound = totalFound,
            totalPages = totalPages,
            hasMore = hasMore
        )
    }

    suspend fun scrapeProviderPostsPaged(
        provider: String,
        domain: String,
        query: String = "",
        page: Int = 1
    ): Result<CatalogPostsPageResult> {
        val cleanDomain = domain.trim().trimEnd('/')
        val cleanQuery = query.trim()
        val qEnc = URLEncoder.encode(cleanQuery, "UTF-8")
        val normProvider = normalizeProviderKey(provider)
        val safePage = page.coerceAtLeast(1)

        // Exact Web URL patterns from LinkCheckerModal.tsx
        val targetUrl = when (normProvider) {
            "filmygo" -> if (cleanQuery.isNotBlank()) {
                "$cleanDomain/site-search.html?to-search=$qEnc&to-page=$safePage"
            } else {
                "$cleanDomain/?to-page=$safePage"
            }
            "moviesdrive" -> if (cleanQuery.isNotBlank()) {
                if (safePage <= 1) "$cleanDomain/search.html?q=$qEnc" else "$cleanDomain/search.html?q=$qEnc&page=$safePage"
            } else {
                if (safePage <= 1) "$cleanDomain/" else "$cleanDomain/page/$safePage/"
            }
            "hdhub4u" -> if (cleanQuery.isNotBlank()) {
                if (safePage <= 1) "$cleanDomain/search.html?q=$qEnc" else "$cleanDomain/search.html?q=$qEnc&page=$safePage"
            } else {
                if (safePage <= 1) "$cleanDomain/" else "$cleanDomain/page/$safePage/"
            }
            "skymovies" -> if (cleanQuery.isNotBlank()) {
                "$cleanDomain/search.php?search=$qEnc&cat=All&page=$safePage"
            } else {
                if (safePage <= 1) "$cleanDomain/" else "$cleanDomain/page/$safePage/"
            }
            else -> if (cleanQuery.isNotBlank()) {
                "$cleanDomain/search.html?search=$qEnc&page=$safePage"
            } else {
                if (safePage <= 1) "$cleanDomain/" else "$cleanDomain/?page=$safePage"
            }
        }
        val endpoint = providerApiEndpoint(normProvider)
        val urlParam = URLEncoder.encode(targetUrl, "UTF-8")
        val extra = if (normProvider == "filmyfly" && cleanQuery.isNotBlank()) "&search=$qEnc" else ""
        return getScraperJson("$endpoint?url=$urlParam$extra").map { json ->
            val arr = json.optJSONArray("posts") ?: JSONArray()
            val posts = parsePostsArray(provider, arr)
            val explicitHasMore = json.optBoolean("has_more", false) || json.optBoolean("hasMore", false)
            val totalPages = readTotalPages(json, safePage, explicitHasMore)
            val hasMore = explicitHasMore || (safePage < totalPages)
            val totalFound = readTotalFound(json, posts.size)
            CatalogPostsPageResult(
                posts = posts,
                totalFound = totalFound,
                totalPages = totalPages,
                hasMore = hasMore,
                pageUrl = targetUrl,
                page = safePage
            )
        }
    }

    suspend fun scrapeProviderPosts(
        provider: String,
        domain: String,
        query: String = "",
        page: Int = 1
    ): Result<List<CatalogPostItem>> {
        return scrapeProviderPostsPaged(provider, domain, query, page).map { it.posts }
    }

    suspend fun scrapeProviderPostLinks(provider: String, postUrl: String): Result<List<ExtractedLinkCandidate>> {
        val endpoint = providerApiEndpoint(provider)
        val encoded = URLEncoder.encode(postUrl.trim(), "UTF-8")
        return getScraperJson("$endpoint?url=$encoded").map { json ->
            val arr = json.optJSONArray("hits")
                ?: json.optJSONArray("candidates")
                ?: json.optJSONArray("links")
                ?: JSONArray()
            parseHitsArray(arr)
        }
    }

    suspend fun unwrapIntermediateLink(url: String): String {
        val lower = url.lowercase(Locale.US)
        val encoded = URLEncoder.encode(url.trim(), "UTF-8")
        return when {
            lower.contains("howblogs.xyz") || lower.contains("sky-blogs.xyz") -> {
                getJson("/api/howblogs?url=$encoded").getOrNull()?.optString("url")?.takeIf { it.isNotBlank() && it != "null" } ?: url
            }
            lower.contains("filesdl.") || lower.contains("linkmake.") -> {
                getJson("/api/filesdl?url=$encoded").getOrNull()?.optString("url")?.takeIf { it.isNotBlank() && it != "null" } ?: url
            }
            else -> url
        }
    }

    suspend fun resolveTelegramLink(url: String): Result<TelegramDownloadResult> {
        val encoded = URLEncoder.encode(url.trim(), "UTF-8")
        return getJson("/api/resolve-tg?url=$encoded").map { json ->
            TelegramDownloadResult(
                title = json.optString("title").ifBlank { json.optString("fileName") }.ifBlank { json.optString("file_name") },
                directUrl = json.optString("url").ifBlank { json.optString("directUrl") }.ifBlank { json.optString("downloadUrl") },
                fileName = json.optString("fileName").ifBlank { json.optString("file_name") },
                size = json.optString("size").takeIf { it.isNotBlank() && it != "null" }.orEmpty(),
                rawJson = json.toString(2)
            )
        }
    }

    suspend fun fetchMDriveSubEpisodes(url: String): Result<List<ExtractedLinkCandidate>> {
        val encoded = URLEncoder.encode(url.trim(), "UTF-8")
        // Unified with Web LinkCheckerModal.tsx: MDrive sub-episodes live on /api/mdrive
        return getJson("/api/mdrive?url=$encoded").map { json ->
            val arr = json.optJSONArray("hits")
                ?: json.optJSONArray("candidates")
                ?: json.optJSONArray("links")
                ?: JSONArray()
            parseHitsArray(arr)
        }
    }

    private fun isHubCloudFamily(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        return lower.contains("hubcloud") ||
            lower.contains("vcloud") ||
            lower.contains("hubdrive") ||
            lower.contains("drivehub") ||
            lower.contains("hubcdn") ||
            lower.contains("hblinks")
    }

    private fun isPixeldrainUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        return lower.contains("pixeldrain.") || lower.contains("pixel.drain") || lower.contains("pixeldra.in")
    }

    private fun parseSizeBytes(sizeText: String?): Long {
        if (sizeText.isNullOrBlank()) return 0L
        val m = Regex("""(\d+(?:\.\d+)?)\s*(TB|GB|MB|KB|B)""", RegexOption.IGNORE_CASE).find(sizeText) ?: return 0L
        val num = m.groupValues[1].toDoubleOrNull() ?: return 0L
        return when (m.groupValues[2].uppercase(Locale.US)) {
            "TB" -> (num * 1024.0 * 1024.0 * 1024.0 * 1024.0).toLong()
            "GB" -> (num * 1024.0 * 1024.0 * 1024.0).toLong()
            "MB" -> (num * 1024.0 * 1024.0).toLong()
            "KB" -> (num * 1024.0).toLong()
            else -> num.toLong()
        }
    }

    private fun extractFilenameFromUrlPath(url: String): String? {
        return runCatching {
            val path = URI(url).path ?: return null
            val seg = path.substringAfterLast('/').trim()
            if (seg.isBlank() || seg.length < 4 || !seg.contains('.')) return null
            val decoded = URLDecoder.decode(seg, "UTF-8")
            if (Regex("""\.(mkv|mp4|avi|mov|zip|rar|7z|webm|m4v)$""", RegexOption.IGNORE_CASE).containsMatchIn(decoded)) {
                decoded
            } else null
        }.getOrNull()
    }

    private fun enrichLinkCheckMetadata(
        raw: LinkCheckResult,
        languages: List<Language> = emptyList(),
        qualities: List<Quality> = emptyList(),
        expectedSize: String? = null,
        expectedUnit: String? = null,
        extractedMeta: LinkCheckerUtils.DetectedLinkMetadata? = null
    ): LinkCheckResult {
        val resolvedName = raw.fileName?.takeIf { it.isNotBlank() }
            ?: extractFilenameFromUrlPath(raw.finalUrl ?: raw.url)
        val resolvedFinal = raw.finalUrl ?: raw.url
        val combined = "${resolvedName.orEmpty()} $resolvedFinal ${raw.url}"
        val lower = combined.lowercase(Locale.US)

        val detected = LinkCheckerUtils.detectFromFilename(
            fileName = resolvedName,
            finalUrl = resolvedFinal,
            languages = languages,
            qualities = qualities,
            rawUrl = raw.url
        )

        val qualityLabel = raw.qualityLabel?.takeIf { it.isNotBlank() }
            ?: detected.qualityLabel
            ?: extractedMeta?.qualityLabel

        val codecLabel = raw.codecLabel?.takeIf { it.isNotBlank() }
            ?: detected.codecLabel
            ?: extractedMeta?.codecLabel

        val audioLabel = raw.audioLabel?.takeIf { it.isNotBlank() }
            ?: detected.audioLabel
            ?: extractedMeta?.audioLabel

        val printQualityLabel = raw.printQualityLabel?.takeIf { it.isNotBlank() }
            ?: detected.printQualityLabel
            ?: extractedMeta?.printQualityLabel

        val subtitleLabel = raw.subtitleLabel?.takeIf { it.isNotBlank() }
            ?: detected.subtitleLabel
            ?: extractedMeta?.subtitleLabel

        val parsedSeason = raw.season ?: detected.season ?: extractedMeta?.season
        val isZip = raw.isFullSeasonZip || detected.isFullSeasonZip ||
            (detected.episode == null && extractedMeta?.isFullSeasonZip == true) ||
            lower.contains(".zip")
        val isRangeMkv = !isZip && (raw.isFullSeasonMkv || detected.isFullSeasonMkv ||
            (detected.episode == null && extractedMeta?.isFullSeasonMkv == true) ||
            LinkCheckerUtils.isEpisodeRange(combined))
        val parsedEpisode = if (isZip || isRangeMkv) null else {
            raw.episode ?: detected.episode ?: extractedMeta?.episode
        }
        val parsedYear = raw.year ?: detected.year ?: extractedMeta?.year

        val isSample = raw.isSample || Regex("""\bsample\b""", RegexOption.IGNORE_CASE).containsMatchIn(combined)
        val isHevc = raw.isHevc || codecLabel.equals("HEVC", true) || lower.contains("hevc") || lower.contains("x265")
        val isDual = raw.isDual || lower.contains("dual") || lower.contains("multi")
        val hasPix = raw.hasPixeldrain ||
            isPixeldrainUrl(resolvedFinal) ||
            raw.candidates.any { it.text.contains("pixel", true) || it.href.contains("pixeldrain", true) }

        val sizeBytes = if (raw.fileSize > 0L) raw.fileSize else parseSizeBytes(raw.fileSizeText)

        // Check expected size mismatch (> 50MB tolerance, matching Web linkScanner.ts:1251-1255)
        var sizeMismatchMsg: String? = null
        if (raw.ok && !expectedSize.isNullOrBlank() && sizeBytes > 0L) {
            val expBytes = LinkCheckerUtils.parseSizeToBytes(
                size = expectedSize,
                unit = expectedUnit
            )
            if (expBytes > 0L && kotlin.math.abs(sizeBytes - expBytes) > 50_000_000L) {
                val actualLabel = raw.fileSizeText?.takeIf { it.isNotBlank() }
                    ?: String.format(Locale.US, "%.2f MB", sizeBytes / 1_000_000.0)
                val expLabel = if (!expectedUnit.isNullOrBlank() && !expectedSize.contains(expectedUnit, true)) {
                    "$expectedSize $expectedUnit"
                } else expectedSize
                sizeMismatchMsg = "File size mismatch (Expected: $expLabel, Actual: $actualLabel)"
            }
        }

        var statusLabel = raw.statusLabel
        var finalOk = raw.ok
        var finalMsg = raw.message

        if (raw.ok) {
            when {
                !isSample && sizeBytes in 1L until 20_000_000L -> {
                    statusLabel = "SMALL_FILE"
                    finalOk = false
                    finalMsg = "File too small (likely broken or placeholder)"
                }
                sizeMismatchMsg != null -> {
                    statusLabel = "SIZE_MISMATCH"
                    finalOk = false
                    finalMsg = sizeMismatchMsg
                }
                resolvedName.isNullOrBlank() -> {
                    statusLabel = "MISSING_FILENAME"
                }
                !isSample && qualityLabel.isNullOrBlank() -> {
                    statusLabel = "MISSING_METADATA"
                    finalMsg = "Missing Quality in filename"
                }
                !isSample && audioLabel.isNullOrBlank() -> {
                    statusLabel = "MISSING_METADATA"
                    finalMsg = "Missing Language in filename"
                }
            }
        }

        return raw.copy(
            ok = finalOk,
            statusLabel = statusLabel,
            message = finalMsg,
            fileName = resolvedName,
            fileSize = sizeBytes,
            qualityLabel = qualityLabel,
            codecLabel = codecLabel,
            audioLabel = audioLabel,
            printQualityLabel = printQualityLabel,
            subtitleLabel = subtitleLabel,
            season = parsedSeason,
            episode = parsedEpisode,
            year = parsedYear,
            isFullSeasonZip = isZip,
            isFullSeasonMkv = isRangeMkv,
            isSample = isSample,
            isHevc = isHevc,
            isDual = isDual,
            hasPixeldrain = hasPix
        )
    }

    /**
     * Unified with Web src/utils/linkScanner.ts performFullLinkScan:
     * - HubCloud/VCloud/HubDrive -> /api/hubcloud/direct-link with 2-attempt retry for Pixeldrain candidates
     * - Token stripping retry (?token=)
     * - Pixeldrain .dev fallback
     * - Redirect follow & automatic double-check for failed/unknown links
     * - Full filename/quality/codec/audio/print/season/episode enrichment & Web validations
     */
    suspend fun performFullLinkScan(
        url: String,
        force: Boolean = false,
        contextTitle: String? = null,
        contextSize: String? = null,
        hubcloudDomain: String = ChunkCodec.DEFAULT_HUBCLOUD_DOMAIN,
        languages: List<Language> = emptyList(),
        qualities: List<Quality> = emptyList(),
        expectedSize: String? = null,
        expectedUnit: String? = null,
        extractedMeta: LinkCheckerUtils.DetectedLinkMetadata? = null
    ): LinkCheckResult {
        val trimmed = url.trim()
        val normalizedUrl = ChunkCodec.normalizeHubcloudDomain(trimmed, hubcloudDomain)
        var base: LinkCheckResult? = null
        var finalUrlToUse = normalizedUrl

        if (isHubCloudFamily(normalizedUrl)) {
            for (attempt in 1..2) {
                val curForce = if (attempt == 2) true else force
                val dRes = extractHubCloudDirectLink(normalizedUrl, force = curForce, checkOnly = false).getOrNull()
                if (dRes != null) {
                    val isNotFound = dRes.optBoolean("isNotFound", false)
                    if (isNotFound) {
                        base = LinkCheckResult(
                            url = normalizedUrl,
                            finalUrl = normalizedUrl,
                            ok = false,
                            statusLabel = "BROKEN",
                            message = "File Not Found",
                            source = "HubCloud"
                        )
                        break
                    }
                    val rawCand = dRes.optJSONArray("candidates") ?: JSONArray()
                    val filteredCandidates = (0 until rawCand.length()).mapNotNull { i ->
                        val c = rawCand.optJSONObject(i) ?: return@mapNotNull null
                        val txt = c.optString("text")
                        val href = c.optString("href")
                        val lt = txt.lowercase(Locale.US)
                        val lh = href.lowercase(Locale.US)
                        if (lt.contains("login") || lh.contains("login") ||
                            lt.contains("moviesdrive") || lh.contains("moviesdrive") ||
                            lt.contains("mdrive") || lh.contains("mdrive") ||
                            lt.contains("telegram") || lh.contains("telegram")
                        ) null else LinkCheckCandidate(text = txt, href = href)
                    }
                    val resolvedTitle = dRes.optString("original_title").takeIf { it.isNotBlank() && it != "null" }
                        ?: dRes.optString("title").takeIf { it.isNotBlank() && it != "null" }
                        ?: contextTitle?.takeIf { it.isNotBlank() }
                    val szVal = dRes.optString("size").takeIf { it.isNotBlank() && it != "null" }
                    val unitVal = dRes.optString("unit").takeIf { it.isNotBlank() && it != "null" }
                    val resolvedSize = when {
                        szVal != null && unitVal != null && !szVal.contains(unitVal, true) -> "$szVal $unitVal"
                        szVal != null -> szVal
                        !contextSize.isNullOrBlank() -> contextSize
                        else -> null
                    }
                    val hasPix = filteredCandidates.any {
                        it.text.contains("pixel", true) || it.href.contains("pixeldrain", true)
                    }
                    base = LinkCheckResult(
                        url = normalizedUrl,
                        finalUrl = normalizedUrl,
                        ok = true,
                        statusLabel = if (!resolvedTitle.isNullOrBlank()) "WORKING" else "MISSING_FILENAME",
                        message = if (filteredCandidates.isNotEmpty()) "${filteredCandidates.size} mirror(s)" else "HubCloud verified",
                        fileName = resolvedTitle,
                        fileSizeText = resolvedSize,
                        hasPixeldrain = hasPix,
                        candidates = filteredCandidates,
                        source = "HubCloud"
                    )
                    if (filteredCandidates.isNotEmpty() || attempt == 2) break
                    delay(250L)
                } else {
                    if (attempt == 2) {
                        base = checkLinkHealth(normalizedUrl, force = true).getOrNull() ?: LinkCheckResult(
                            url = normalizedUrl,
                            finalUrl = normalizedUrl,
                            ok = false,
                            statusLabel = "UNREACHABLE",
                            message = "HubCloud check failed",
                            fileName = contextTitle,
                            fileSizeText = contextSize,
                            source = "HubCloud"
                        )
                    } else {
                        delay(250L)
                    }
                }
            }
        } else if (normalizedUrl.contains("?token=") || normalizedUrl.contains("&token=")) {
            val stripped = normalizedUrl
                .replace(Regex("""([?&])token=[^&]*&?"""), "$1")
                .trimEnd('?', '&')
            val noTok = if (stripped.isNotBlank() && stripped != normalizedUrl) {
                checkLinkHealth(stripped, force = force).getOrNull()
            } else null
            if (noTok != null && noTok.ok) {
                base = noTok
                finalUrlToUse = stripped
            } else {
                base = checkLinkHealth(normalizedUrl, force = force).getOrNull()
            }
        } else {
            base = checkLinkHealth(normalizedUrl, force = force).getOrNull()
        }

        var current = base ?: LinkCheckResult(
            url = normalizedUrl,
            finalUrl = finalUrlToUse,
            ok = false,
            statusLabel = "UNREACHABLE",
            message = "Check failed",
            fileName = contextTitle,
            fileSizeText = contextSize
        )

        // Pixeldrain .dev fallback (matching Web linkScanner.ts:1102-1132)
        if (!current.ok && isPixeldrainUrl(normalizedUrl)) {
            val devUrl = normalizedUrl
                .replace(Regex("""pixeldrain\.(com|net)""", RegexOption.IGNORE_CASE), "pixeldrain.dev")
                .replace(Regex("""pixel\.drain""", RegexOption.IGNORE_CASE), "pixeldrain.dev")
                .replace(Regex("""pixeldra\.in""", RegexOption.IGNORE_CASE), "pixeldrain.dev")
            if (devUrl != normalizedUrl) {
                val devRes = checkLinkHealth(devUrl, force = force).getOrNull()
                if (devRes != null && devRes.ok) {
                    current = devRes.copy(url = normalizedUrl, finalUrl = devUrl, hasPixeldrain = true)
                    finalUrlToUse = devUrl
                }
            }
        }

        // Redirect follow check
        if ((!current.ok || current.statusLabel == "REDIRECT") && !current.finalUrl.isNullOrBlank() && current.finalUrl != normalizedUrl) {
            val retryRedirect = checkLinkHealth(current.finalUrl!!, force = force).getOrNull()
            if (retryRedirect != null && retryRedirect.ok) {
                current = retryRedirect.copy(url = normalizedUrl)
                finalUrlToUse = retryRedirect.finalUrl ?: current.finalUrl!!
            }
        }

        // Automatic double-check for UNKNOWN/failed non-HubCloud links
        if (!isHubCloudFamily(normalizedUrl) && (!current.ok || current.statusLabel == "UNKNOWN")) {
            delay(650L)
            val recheck = checkLinkHealth(finalUrlToUse, force = force).getOrNull()
            if (recheck != null && recheck.ok) {
                current = recheck.copy(url = normalizedUrl)
            }
        }

        // Apply scraped context fallback if server returned empty filename/size
        if (current.fileName.isNullOrBlank() && !contextTitle.isNullOrBlank()) {
            current = current.copy(fileName = contextTitle)
        }
        if (current.fileSizeText.isNullOrBlank() && !contextSize.isNullOrBlank()) {
            current = current.copy(fileSizeText = contextSize)
        }

        return enrichLinkCheckMetadata(
            raw = current,
            languages = languages,
            qualities = qualities,
            expectedSize = expectedSize,
            expectedUnit = expectedUnit,
            extractedMeta = extractedMeta
        )
    }

    private fun parseHitsArray(hits: JSONArray?): List<ExtractedLinkCandidate> {
        if (hits == null) return emptyList()
        val out = mutableListOf<ExtractedLinkCandidate>()
        for (i in 0 until hits.length()) {
            val h = hits.optJSONObject(i) ?: continue
            val u = h.optString("url").ifBlank { h.optString("href") }.trim()
            if (u.isBlank()) continue
            val fileNameVal = h.optString("file_name").takeIf { it.isNotBlank() && it != "null" }
                ?: h.optString("fileName").takeIf { it.isNotBlank() && it != "null" }
            val title = fileNameVal
                ?: h.optString("label").takeIf { it.isNotBlank() && it != "null" }
                ?: h.optString("text").takeIf { it.isNotBlank() && it != "null" }
                ?: "File ${i + 1}"
            // Unified with Web: always filter out gdflix & hubcloud recovery links
            if (u.contains("gdflix", true) || title.contains("gdflix", true) || ChunkCodec.isHubcloudRecoveryLink(u)) {
                continue
            }
            val rawSize = h.optString("size").takeIf { it.isNotBlank() && it != "null" }
                ?: h.optString("fileSize").takeIf { it.isNotBlank() && it != "null" }
                ?: Regex("""\[?\s*(\d+(?:\.\d+)?\s*(?:GB|MB|KB))\s*\]?""", RegexOption.IGNORE_CASE)
                    .find(title)?.groupValues?.getOrNull(1)?.uppercase(Locale.US)
                ?: ""
            val unit = h.optString("unit").takeIf { it.isNotBlank() && it != "null" }?.uppercase(Locale.US)
                ?: when {
                    rawSize.contains("GB", ignoreCase = true) -> "GB"
                    rawSize.contains("KB", ignoreCase = true) -> "KB"
                    else -> "MB"
                }
            val numSize = rawSize.replace(Regex("[^0-9.]"), "")
            val rawQual = h.optString("rawQuality").takeIf { it.isNotBlank() && it != "null" }
                ?: h.optString("quality").takeIf { it.isNotBlank() && it != "null" }
            val qual = h.optString("quality").takeIf { it.isNotBlank() && it != "null" } ?: rawQual
            val seasonMatch = Regex("""(?:S|Season\s*)0?(\d+)""", RegexOption.IGNORE_CASE).find(title)
            val epMatch = Regex("""(?:E|Ep|Episode\s*)0?(\d+)""", RegexOption.IGNORE_CASE).find(title)
            val jsonSeason = if (h.has("season") && !h.isNull("season")) h.optInt("season") else null
            val jsonEp = if (h.has("episode") && !h.isNull("episode")) h.optInt("episode") else null
            val isSampleVal = h.optBoolean("is_sample", false) ||
                h.optBoolean("isSample", false) ||
                Regex("""\bsample\b""", RegexOption.IGNORE_CASE).containsMatchIn("$title ${qual.orEmpty()} $u")
            val isPackVal = h.optBoolean("isPack", false) ||
                h.optBoolean("isZip", false) ||
                h.optBoolean("isFullSeasonZIP", false) ||
                h.optBoolean("isFullSeasonMKV", false) ||
                LinkCheckerUtils.isEpisodeRange(title) ||
                title.lowercase(Locale.US).contains(".zip")
            val parsedEp = jsonEp ?: if (isPackVal) null else epMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
            val isSingleEpVal = h.optBoolean("isEpisode", false) || (parsedEp != null && !isPackVal)
            val isHevcVal = h.optBoolean("hevc", false) ||
                h.optBoolean("isHevc", false) ||
                "$title ${qual.orEmpty()}".contains("hevc", true) ||
                "$title ${qual.orEmpty()}".contains("x265", true) ||
                "$title ${qual.orEmpty()}".contains("h265", true) ||
                "$title ${qual.orEmpty()}".contains("10bit", true)
            val bytesVal = if (h.has("bytes") && !h.isNull("bytes")) h.optLong("bytes", 0L)
            else if (numSize.isNotBlank()) LinkCheckerUtils.parseSizeToBytes(size = numSize, unit = unit) else 0L
            val seLabel = h.optString("seasonEpLabel").takeIf { it.isNotBlank() && it != "null" }
            val heading = h.optString("headingText").takeIf { it.isNotBlank() && it != "null" }
                ?: h.optString("heading").takeIf { it.isNotBlank() && it != "null" }
            val postUrl = h.optString("postUrl").takeIf { it.isNotBlank() && it != "null" }

            out.add(
                ExtractedLinkCandidate(
                    title = title,
                    url = u,
                    size = numSize,
                    unit = unit,
                    quality = qual,
                    season = jsonSeason ?: seasonMatch?.groupValues?.getOrNull(1)?.toIntOrNull(),
                    episode = parsedEp,
                    rawQuality = rawQual,
                    fileName = fileNameVal ?: title,
                    isSample = isSampleVal,
                    isPack = isPackVal,
                    isSingleEpisode = isSingleEpVal,
                    isHevc = isHevcVal,
                    seasonEpLabel = seLabel,
                    bytes = bytesVal,
                    headingText = heading,
                    postUrl = postUrl
                )
            )
        }
        return out
    }

    suspend fun shortenTinyUrl(url: String, alias: String? = null): Result<String> {
        val encoded = URLEncoder.encode(url.trim(), "UTF-8")
        val aliasParam = alias?.takeIf { it.isNotBlank() }?.let { "&alias=${URLEncoder.encode(it.trim(), "UTF-8")}" }.orEmpty()
        return getJson("/api/tinyurl?url=$encoded$aliasParam").map { json ->
            val raw = json.optString("raw").trim()
            if (raw.startsWith("http")) raw else throw Exception(json.optString("error").ifBlank { "Invalid TinyURL response" })
        }
    }

    // ==================== METADATA SEARCH (TMDB / IMDB / KINOCHECK / YOUTUBE) ====================

    suspend fun searchTmdb(query: String, type: String = "multi", year: Int? = null): Result<List<TmdbSearchResult>> {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val yearParam = if (year != null && year > 1900) {
            when (type) {
                "movie" -> "&year=$year"
                "tv", "series" -> if (year != 2026) "&first_air_date_year=$year" else ""
                else -> ""
            }
        } else ""
        val path = when (type) {
            "movie" -> "/api/tmdb/search/movie?query=$encoded&include_adult=false$yearParam"
            "tv", "series" -> "/api/tmdb/search/tv?query=$encoded&include_adult=false$yearParam"
            else -> "/api/tmdb/search/multi?query=$encoded&include_adult=false"
        }
        return getJson(path).map { json ->
            val arr = json.optJSONArray("results") ?: JSONArray()
            val out = mutableListOf<TmdbSearchResult>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val mediaType = item.optString("media_type").ifBlank {
                    if (type == "series" || type == "tv") "tv" else "movie"
                }
                if (mediaType != "movie" && mediaType != "tv") continue
                val title = if (mediaType == "movie") item.optString("title") else item.optString("name")
                val origTitle = if (mediaType == "movie") item.optString("original_title") else item.optString("original_name")
                val date = if (mediaType == "movie") item.optString("release_date") else item.optString("first_air_date")
                val itemYear = date.take(4).toIntOrNull() ?: 2026
                val posterPath = item.optString("poster_path")
                val backdropPath = item.optString("backdrop_path")
                val posterUrl = if (posterPath.isNotBlank()) "https://image.tmdb.org/t/p/w500$posterPath" else ""
                val backdropUrl = if (backdropPath.isNotBlank()) "https://image.tmdb.org/t/p/original$backdropPath" else null
                val rating = String.format(Locale.US, "%.1f", item.optDouble("vote_average", 0.0))
                out.add(
                    TmdbSearchResult(
                        id = item.optInt("id"),
                        title = title,
                        type = if (mediaType == "tv") "series" else "movie",
                        year = itemYear,
                        overview = item.optString("overview"),
                        posterUrl = posterUrl,
                        backdropUrl = backdropUrl,
                        voteAverage = rating,
                        releaseDate = date,
                        originalTitle = origTitle.takeIf { it.isNotBlank() },
                        popularity = item.optDouble("popularity", 0.0),
                        voteCount = item.optInt("vote_count", 0)
                    )
                )
            }
            out
        }
    }

    suspend fun findTmdbByImdb(imdbIdOrUrl: String, forceType: String? = null): Result<TmdbSearchResult> {
        val imdbId = Regex("""tt\d+""").find(imdbIdOrUrl)?.value ?: imdbIdOrUrl.trim()
        return getJson("/api/tmdb/find/$imdbId?external_source=imdb_id").map { json ->
            val movies = json.optJSONArray("movie_results")
            val tvs = json.optJSONArray("tv_results")
            val hasMovies = (movies?.length() ?: 0) > 0
            val hasTvs = (tvs?.length() ?: 0) > 0
            val isMovie = when {
                forceType == "movie" && hasMovies -> true
                (forceType == "series" || forceType == "tv") && hasTvs -> false
                hasMovies -> true
                else -> false
            }
            val item = (if (isMovie) movies?.optJSONObject(0) else tvs?.optJSONObject(0))
                ?: throw Exception("No TMDB match found for $imdbId")
            val date = if (isMovie) item.optString("release_date") else item.optString("first_air_date")
            val posterPath = item.optString("poster_path")
            val backdropPath = item.optString("backdrop_path")
            val origTitle = if (isMovie) item.optString("original_title") else item.optString("original_name")
            TmdbSearchResult(
                id = item.optInt("id"),
                title = if (isMovie) item.optString("title") else item.optString("name"),
                type = if (isMovie) "movie" else "series",
                year = date.take(4).toIntOrNull() ?: 2026,
                overview = item.optString("overview"),
                posterUrl = if (posterPath.isNotBlank()) "https://image.tmdb.org/t/p/w500$posterPath" else "",
                backdropUrl = if (backdropPath.isNotBlank()) "https://image.tmdb.org/t/p/original$backdropPath" else null,
                voteAverage = String.format(Locale.US, "%.1f", item.optDouble("vote_average", 0.0)),
                releaseDate = date,
                imdbId = imdbId,
                originalTitle = origTitle.takeIf { it.isNotBlank() }
            )
        }
    }

    fun isLatinString(s: String): Boolean {
        if (s.isBlank()) return false
        return !Regex("""[^\x00-\u024F\u1E00-\u1EFF\u2000-\u206F]""").containsMatchIn(s)
    }

    private fun extractBestAlternativeTitle(d: JSONObject, endpointType: String): String? {
        val primaryTitle = (if (endpointType == "movie") d.optString("title") else d.optString("name")).trim()
        val originalTitle = (if (endpointType == "movie") d.optString("original_title") else d.optString("original_name")).trim()
        if (primaryTitle.isBlank()) return null

        val originCountries = mutableSetOf<String>()
        val ocArr = d.optJSONArray("origin_country")
        if (ocArr != null) {
            for (i in 0 until ocArr.length()) {
                ocArr.optString(i).takeIf { it.isNotBlank() }?.let { originCountries.add(it.uppercase(Locale.US)) }
            }
        }
        val pcArr = d.optJSONArray("production_countries")
        if (pcArr != null) {
            for (i in 0 until pcArr.length()) {
                pcArr.optJSONObject(i)?.optString("iso_3166_1")?.takeIf { it.isNotBlank() }?.let { originCountries.add(it.uppercase(Locale.US)) }
            }
        }

        if (isLatinString(originalTitle)) {
            return if (!originalTitle.equals(primaryTitle, ignoreCase = true)) originalTitle else null
        }

        val altObj = d.optJSONObject("alternative_titles") ?: return null
        val altsArr = altObj.optJSONArray("titles") ?: altObj.optJSONArray("results") ?: return null
        data class AltEntry(val title: String, val iso: String, val type: String)
        val alts = (0 until altsArr.length()).mapNotNull { i ->
            val a = altsArr.optJSONObject(i) ?: return@mapNotNull null
            val t = a.optString("title").trim()
            if (t.isBlank()) null else AltEntry(t, a.optString("iso_3166_1").uppercase(Locale.US), a.optString("type").lowercase(Locale.US))
        }
        if (alts.isEmpty()) return null

        val hasOriginPrimary = alts.any { originCountries.contains(it.iso) && it.title.equals(primaryTitle, ignoreCase = true) }
        if (hasOriginPrimary && isLatinString(primaryTitle)) return null

        var latinAlts = alts.filter { isLatinString(it.title) && !it.title.equals(primaryTitle, ignoreCase = true) }
        if (latinAlts.isEmpty()) return null

        val fullLatin = latinAlts.filter { a ->
            !a.type.contains("short") && !a.type.contains("initialism") && !a.type.contains("abbrev") && !a.type.contains("informal")
        }
        if (fullLatin.isNotEmpty()) latinAlts = fullLatin

        latinAlts.firstOrNull { originCountries.contains(it.iso) }?.let { return it.title }
        latinAlts.firstOrNull { it.type.contains("romaji") || it.type.contains("romaniz") || it.type.contains("translit") }?.let { return it.title }
        latinAlts.firstOrNull { it.iso in setOf("IN", "US", "GB", "WW", "001") }?.let { return it.title }
        return latinAlts.firstOrNull()?.title
    }

    private fun normalizeOttName(raw: String): String {
        val lower = raw.lowercase(Locale.US)
        return when {
            lower.contains("netflix") -> "Netflix"
            lower.contains("amazon") || lower.contains("prime video") -> "Amazon Prime Video"
            lower.contains("hotstar") || lower.contains("jiohotstar") -> "JioHotstar"
            lower.contains("disney") -> "Disney+"
            lower.contains("jiocinema") || lower.contains("jio cinema") -> "JioCinema"
            lower.contains("zee5") -> "ZEE5"
            lower.contains("sonyliv") || lower.contains("sony liv") -> "SonyLIV"
            lower.contains("apple") -> "Apple TV+"
            lower.contains("hbo") || lower == "max" -> "Max"
            lower.contains("hulu") -> "Hulu"
            lower.contains("paramount") -> "Paramount+"
            lower.contains("peacock") -> "Peacock"
            lower.contains("crunchyroll") -> "Crunchyroll"
            lower.contains("mx player") -> "MX Player"
            lower.contains("altbalaji") -> "ALTBalaji"
            lower.contains("hoichoi") -> "Hoichoi"
            lower.contains("lionsgate") -> "Lionsgate Play"
            lower.contains("discovery") -> "Discovery+"
            else -> raw
        }
    }

    private fun extractOttPlatform(d: JSONObject): String? {
        val results = d.optJSONObject("watch/providers")?.optJSONObject("results")
        if (results != null) {
            val regions = listOf("IN", "US", "GB")
            for (reg in regions) {
                val regObj = results.optJSONObject(reg) ?: continue
                val flatrate = regObj.optJSONArray("flatrate") ?: regObj.optJSONArray("ads") ?: regObj.optJSONArray("free")
                val name = flatrate?.optJSONObject(0)?.optString("provider_name")?.takeIf { it.isNotBlank() }
                if (name != null) return normalizeOttName(name)
            }
        }
        val netName = d.optJSONArray("networks")?.optJSONObject(0)?.optString("name")?.takeIf { it.isNotBlank() }
        return netName?.let { normalizeOttName(it) }
    }

    private fun extractBestTmdbTrailer(videosObj: JSONObject?): Pair<String, String>? {
        val arr = videosObj?.optJSONArray("results") ?: return null
        data class Vid(val key: String, val name: String, val lang: String, val type: String, val official: Boolean)
        val ytVids = (0 until arr.length()).mapNotNull { i ->
            val v = arr.optJSONObject(i) ?: return@mapNotNull null
            if (!v.optString("site").equals("YouTube", true)) return@mapNotNull null
            val key = v.optString("key").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Vid(key, v.optString("name", "Trailer"), v.optString("iso_639_1"), v.optString("type"), v.optBoolean("official", false))
        }
        if (ytVids.isEmpty()) return null
        fun pickInSet(set: List<Vid>): Vid? {
            return set.firstOrNull { it.type.equals("Trailer", true) && it.official }
                ?: set.firstOrNull { it.type.equals("Trailer", true) }
                ?: set.firstOrNull { it.type.equals("Teaser", true) && it.official }
                ?: set.firstOrNull { it.type.equals("Teaser", true) }
                ?: set.firstOrNull { it.type.equals("Clip", true) || it.type.equals("Featurette", true) }
        }
        val best = pickInSet(ytVids.filter { it.lang == "hi" })
            ?: pickInSet(ytVids.filter { it.lang == "en" })
            ?: pickInSet(ytVids)
            ?: return null
        return "https://www.youtube.com/watch?v=${best.key}" to best.name
    }

    suspend fun getTmdbFullDetails(tmdbId: Int, type: String): Result<TmdbSearchResult> {
        val endpointType = if (type == "series" || type == "tv") "tv" else "movie"
        return getJson("/api/tmdb/$endpointType/$tmdbId?append_to_response=credits,videos,external_ids,alternative_titles,watch/providers,keywords,release_dates,content_ratings&include_video_language=hi,en,es,fr,de,it,pt,ru,zh,ja,ko,null").map { d ->
            val title = if (endpointType == "movie") d.optString("title") else d.optString("name")
            val origTitle = if (endpointType == "movie") d.optString("original_title") else d.optString("original_name")
            val secondTitle = extractBestAlternativeTitle(d, endpointType)
            val date = if (endpointType == "movie") d.optString("release_date") else d.optString("first_air_date")
            val posterPath = d.optString("poster_path")
            val backdropPath = d.optString("backdrop_path")
            val genresArr = d.optJSONArray("genres") ?: JSONArray()
            val genres = (0 until genresArr.length()).mapNotNull { genresArr.optJSONObject(it)?.optString("name")?.takeIf { n -> n.isNotBlank() } }
            val castArr = d.optJSONObject("credits")?.optJSONArray("cast") ?: JSONArray()
            val cast = (0 until minOf(castArr.length(), 8)).mapNotNull { castArr.optJSONObject(it)?.optString("name")?.takeIf { n -> n.isNotBlank() } }
            val countriesArr = d.optJSONArray("production_countries")
            val originArr = d.optJSONArray("origin_country")
            val countriesList = if (countriesArr != null) {
                (0 until countriesArr.length()).mapNotNull { countriesArr.optJSONObject(it)?.optString("name")?.takeIf { c -> c.isNotBlank() } }
            } else emptyList()
            val originList = if (originArr != null) {
                (0 until originArr.length()).mapNotNull { originArr.optString(it).takeIf { c -> c.isNotBlank() } }
            } else emptyList()
            val country = countriesList.takeIf { it.isNotEmpty() }?.joinToString(", ")
                ?: originList.takeIf { it.isNotEmpty() }?.joinToString(", ")
            val runtimeMins = if (endpointType == "movie") {
                d.optInt("runtime", 0)
            } else {
                d.optJSONArray("episode_run_time")?.optInt(0, 0) ?: 0
            }
            val runtimeStr = if (runtimeMins > 0) {
                if (endpointType == "movie") "$runtimeMins min" else "$runtimeMins min/episode"
            } else null
            val imdbId = d.optJSONObject("external_ids")?.optString("imdb_id")?.takeIf { it.isNotBlank() && it != "null" }
                ?: d.optString("imdb_id").takeIf { it.isNotBlank() && it != "null" }

            val bestTrailer = extractBestTmdbTrailer(d.optJSONObject("videos"))
            val trailerUrl = bestTrailer?.first
            val trailerTitle = bestTrailer?.second

            val spokenArr = d.optJSONArray("spoken_languages") ?: JSONArray()
            val langs = (0 until spokenArr.length()).mapNotNull {
                spokenArr.optJSONObject(it)?.optString("english_name")?.takeIf { s -> s.isNotBlank() }
            }

            val ott = extractOttPlatform(d)
            val voteAvg = d.optDouble("vote_average", 0.0)
            val voteStr = if (voteAvg > 0) String.format(Locale.US, "%.1f", voteAvg) else ""

            TmdbSearchResult(
                id = tmdbId,
                title = title,
                type = if (endpointType == "tv") "series" else "movie",
                year = date.take(4).toIntOrNull() ?: 2026,
                overview = d.optString("overview"),
                posterUrl = if (posterPath.isNotBlank()) "https://image.tmdb.org/t/p/w500$posterPath" else "",
                backdropUrl = if (backdropPath.isNotBlank()) "https://image.tmdb.org/t/p/original$backdropPath" else null,
                voteAverage = voteStr,
                releaseDate = date,
                imdbId = imdbId,
                runtime = runtimeStr,
                country = country,
                genres = genres,
                cast = cast,
                languages = langs,
                ottPlatform = ott,
                trailerUrl = trailerUrl,
                trailerTitle = trailerTitle,
                secondTitle = secondTitle,
                originalTitle = origTitle.takeIf { it.isNotBlank() },
                popularity = d.optDouble("popularity", 0.0),
                voteCount = d.optInt("vote_count", 0),
                trailerSource = if (trailerUrl != null) "tmdb" else null
            )
        }
    }

    suspend fun getTmdbTvSeasons(tmdbId: Int): Result<List<Season>> {
        return getJson("/api/tmdb/tv/$tmdbId").map { show ->
            val seasonsArr = show.optJSONArray("seasons") ?: JSONArray()
            val out = mutableListOf<Season>()
            for (i in 0 until seasonsArr.length()) {
                val sObj = seasonsArr.optJSONObject(i) ?: continue
                val sn = sObj.optInt("season_number", 0)
                if (sn <= 0) continue
                val detailRes = getJson("/api/tmdb/tv/$tmdbId/season/$sn?append_to_response=videos&include_video_language=hi,en,null").getOrNull()
                val sTrailer = detailRes?.let { extractBestTmdbTrailer(it.optJSONObject("videos"))?.first }.orEmpty()
                val epsArr = detailRes?.optJSONArray("episodes") ?: JSONArray()
                val episodes = mutableListOf<Episode>()
                for (j in 0 until epsArr.length()) {
                    val eObj = epsArr.optJSONObject(j) ?: continue
                    val en = eObj.optInt("episode_number", j + 1)
                    val airDate = eObj.optString("air_date")
                    val dur = eObj.optInt("runtime", 0)
                    episodes.add(
                        Episode(
                            id = "e$en",
                            episodeNumber = en,
                            title = eObj.optString("name").ifBlank { "Episode $en" },
                            description = eObj.optString("overview"),
                            duration = if (dur > 0) "${dur}m" else "",
                            isUpcoming = ChunkCodec.isFutureAirDate(airDate),
                            airDate = airDate
                        )
                    )
                }
                val sAir = sObj.optString("air_date")
                out.add(
                    Season(
                        id = "s$sn",
                        seasonNumber = sn,
                        title = sObj.optString("name").ifBlank { "Season $sn" },
                        year = sAir.take(4).toIntOrNull(),
                        trailerUrl = sTrailer,
                        episodes = episodes,
                        isUpcoming = ChunkCodec.isFutureAirDate(sAir),
                        airDate = sAir
                    )
                )
            }
            out
        }
    }

    suspend fun fetchOmdbRating(imdbId: String): String? {
        val cleanId = Regex("""tt\d+""").find(imdbId)?.value ?: return null
        val json = getJson("https://www.omdbapi.com/?i=$cleanId&apikey=19daa310").getOrNull() ?: return null
        if (!json.optString("Response").equals("True", true)) return null
        val r = json.optString("imdbRating")
        return r.takeIf { it.isNotBlank() && it != "N/A" }
    }

    suspend fun fetchKinocheckTrailer(tmdbId: Int, type: String): Pair<String, String>? {
        val seg = if (type == "series" || type == "tv") "shows" else "movies"
        val langs = listOf("hi", "en", "")
        for (lang in langs) {
            val langParam = if (lang.isNotBlank()) "&language=$lang" else ""
            val res = getJson("https://api.kinocheck.de/$seg?tmdb_id=$tmdbId$langParam").getOrNull()
                ?: getJson("https://api.kinocheck.com/$seg?tmdb_id=$tmdbId$langParam").getOrNull()
                ?: continue
            val trailer = res.optJSONObject("trailer") ?: continue
            val ytId = trailer.optString("youtube_video_id")
            if (ytId.isNotBlank()) {
                return "https://www.youtube.com/watch?v=$ytId" to trailer.optString("title", "Official Trailer")
            }
        }
        return null
    }

    suspend fun fetchYoutubeVideoTitle(youtubeUrl: String): String? {
        val enc = URLEncoder.encode(youtubeUrl.trim(), "UTF-8")
        val res = getJson("https://www.youtube.com/oembed?url=$enc&format=json").getOrNull() ?: return null
        return res.optString("title").takeIf { it.isNotBlank() }
    }

    suspend fun searchYoutube(query: String): Result<JSONObject> {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        return getJson("/api/youtube/search?q=$encoded")
    }

    suspend fun searchYoutubeOptions(title: String, type: String): List<YoutubeTrailerOption> = withContext(Dispatchers.IO) {
        val typeLabel = if (type == "series" || type == "tv") "Series" else "Movie"
        val q = "${title.trim()} $typeLabel Hindi Trailer"
        val out = mutableListOf<YoutubeTrailerOption>()
        try {
            val req = Request.Builder()
                .url("https://www.youtube.com/results?search_query=${URLEncoder.encode(q, "UTF-8")}")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36")
                .header("Accept-Language", "en-US,en;q=0.9")
                .get()
                .build()
            client.newCall(req).execute().use { res ->
                val html = res.body?.string().orEmpty()
                val regex = Regex("\"videoId\":\"([a-zA-Z0-9_-]{11})\".*?\"title\":\\{\"runs\":\\[\\{\"text\":\"([^\"]+)\"")
                val seen = mutableSetOf<String>()
                for (m in regex.findAll(html)) {
                    val vid = m.groupValues[1]
                    val vTitle = m.groupValues[2].replace("\\\"", "\"")
                    if (seen.add(vid)) {
                        out.add(YoutubeTrailerOption(id = vid, title = vTitle, url = "https://www.youtube.com/watch?v=$vid"))
                        if (out.size >= 8) break
                    }
                }
            }
        } catch (_: Exception) {}
        if (out.isEmpty()) {
            val proxy = searchYoutube(q).getOrNull()
            val url = proxy?.optString("url").orEmpty()
            val vid = proxy?.optString("videoId").orEmpty()
            val vTitle = proxy?.optString("title").orEmpty().ifBlank { "$title Trailer" }
            if (url.isNotBlank()) {
                out.add(YoutubeTrailerOption(id = vid, title = vTitle, url = url))
            }
        }
        val sorted = out.sortedBy { opt ->
            val lower = opt.title.lowercase(Locale.US)
            when {
                lower.contains("official trailer") -> 0
                lower.contains("trailer") -> 1
                lower.contains("teaser") -> 2
                lower.contains("clip") -> 3
                else -> 4
            }
        }
        sorted
    }

    suspend fun fetchImdb(imdbUrlOrId: String): Result<JSONObject> {
        val normalizedUrl = if (imdbUrlOrId.trim().startsWith("http")) {
            imdbUrlOrId.trim()
        } else {
            "https://www.imdb.com/title/${imdbUrlOrId.trim()}/"
        }
        val encoded = URLEncoder.encode(normalizedUrl, "UTF-8")
        return getJson("/api/imdb-fetch?url=$encoded")
    }

    // ==================== GITHUB EXPORT DISPATCH ====================

    suspend fun triggerGitHubExportWorkflow(githubToken: String, githubRepo: String): Result<Unit> {
        val cleanRepo = githubRepo.trim().removePrefix("https://github.com/").trim('/')
        val body = JSONObject().put("ref", "main")
        val headers = mapOf(
            "Authorization" to "Bearer ${githubToken.trim()}",
            "Accept" to "application/vnd.github.v3+json"
        )
        return postJson(
            "https://api.github.com/repos/$cleanRepo/actions/workflows/daily-export.yml/dispatches",
            body,
            headers
        ).map { }
    }

    // ==================== DATABASE SYNC ====================

    suspend fun checkSyncStatus(sourceKey: String, targetKey: String, targetDbId: String): Result<SyncStatusResult> {
        val payload = JSONObject().apply {
            put("sourceKey", sourceKey)
            put("targetKey", targetKey)
            put("targetDbId", targetDbId)
        }
        return postJson("/api/sync/status", payload).map { json ->
            SyncStatusResult(
                sourceConnected = json.optBoolean("sourceConnected", false),
                targetConnected = json.optBoolean("targetConnected", false),
                sourceKeyExists = json.optBoolean("sourceKeyExists", false),
                targetKeyExists = json.optBoolean("targetKeyExists", false),
                message = json.optString("message", "")
            )
        }
    }

    suspend fun compareDatabases(
        sourceKey: String,
        targetKey: String,
        targetDbId: String,
        onlyPublished: Boolean = false,
        syncAllData: Boolean = false
    ): Result<List<SyncDiffSummary>> {
        val payload = JSONObject().apply {
            put("sourceKey", sourceKey)
            put("targetKey", targetKey)
            put("targetDbId", targetDbId)
            put("onlyPublished", onlyPublished)
            put("syncAllData", syncAllData)
        }
        return postJson("/api/sync/compare", payload).map { json ->
            val out = mutableListOf<SyncDiffSummary>()
            val keys = json.keys()
            while (keys.hasNext()) {
                val colName = keys.next()
                val arr = json.optJSONArray(colName) ?: continue
                var missingTarget = 0
                var missingSource = 0
                var different = 0
                val items = mutableListOf<SyncDiffItem>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val t = obj.optString("type")
                    when (t) {
                        "missing_in_target" -> missingTarget++
                        "missing_in_source" -> missingSource++
                        "different" -> different++
                    }
                    val srcJson = when (val sd = obj.opt("sourceData")) {
                        is JSONObject -> sd.toString(2)
                        is JSONArray -> sd.toString(2)
                        null, JSONObject.NULL -> null
                        else -> sd.toString()
                    }
                    val tgtJson = when (val td = obj.opt("targetData")) {
                        is JSONObject -> td.toString(2)
                        is JSONArray -> td.toString(2)
                        null, JSONObject.NULL -> null
                        else -> td.toString()
                    }
                    items.add(
                        SyncDiffItem(
                            id = obj.optString("id"),
                            label = obj.optString("label").ifBlank { obj.optString("title") }.ifBlank { obj.optString("name") }.ifBlank { obj.optString("id") },
                            type = t,
                            sourceTime = obj.optString("sourceTime").takeIf { it.isNotBlank() && it != "null" },
                            targetTime = obj.optString("targetTime").takeIf { it.isNotBlank() && it != "null" },
                            details = obj.optString("details").takeIf { it.isNotBlank() && it != "null" },
                            sourceDataJson = srcJson,
                            targetDataJson = tgtJson
                        )
                    )
                }
                out.add(
                    SyncDiffSummary(
                        collection = colName,
                        missingInTarget = missingTarget,
                        missingInSource = missingSource,
                        different = different,
                        items = items
                    )
                )
            }
            out.sortedBy { it.collection }
        }
    }

    suspend fun pushSync(
        sourceKey: String,
        targetKey: String,
        targetDbId: String,
        mode: String,
        onlyPublished: Boolean = false,
        syncAllData: Boolean = false,
        specificIds: Map<String, List<String>>? = null
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("sourceKey", sourceKey)
            put("targetKey", targetKey)
            put("targetDbId", targetDbId)
            put("mode", mode)
            put("onlyPublished", onlyPublished)
            put("syncAllData", syncAllData)
            if (!specificIds.isNullOrEmpty()) {
                val mapObj = JSONObject()
                specificIds.forEach { (col, ids) -> mapObj.put(col, JSONArray(ids)) }
                put("specificIds", mapObj)
            }
        }
        return postJson("/api/sync/push", payload)
    }

    suspend fun pullSync(
        sourceKey: String,
        targetKey: String,
        targetDbId: String,
        mode: String,
        onlyPublished: Boolean = false,
        syncAllData: Boolean = false,
        specificIds: Map<String, List<String>>? = null
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("sourceKey", sourceKey)
            put("targetKey", targetKey)
            put("targetDbId", targetDbId)
            put("mode", mode)
            put("onlyPublished", onlyPublished)
            put("syncAllData", syncAllData)
            if (!specificIds.isNullOrEmpty()) {
                val mapObj = JSONObject()
                specificIds.forEach { (col, ids) -> mapObj.put(col, JSONArray(ids)) }
                put("specificIds", mapObj)
            }
        }
        return postJson("/api/sync/pull", payload)
    }

    // ==================== ORDER SCREENSHOTS (CLOUDFLARE R2 PRIVATE STORAGE) ====================

    suspend fun fetchOrderScreenshotBytes(orderId: String, idToken: String): Result<ByteArray> = withContext(Dispatchers.IO) {
        try {
            val encodedId = URLEncoder.encode(orderId.trim(), "UTF-8")
            val req = Request.Builder()
                .url("${getBaseUrl()}/api/orders/screenshot/$encodedId")
                .header("Authorization", "Bearer $idToken")
                .header("Accept", "image/*")
                .get()
                .build()
            client.newCall(req).execute().use { res ->
                val bytes = res.body?.bytes()
                if (!res.isSuccessful || bytes == null || bytes.isEmpty()) {
                    Result.failure(Exception("Screenshot HTTP ${res.code}"))
                } else {
                    Result.success(bytes)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteOrderScreenshot(orderId: String, idToken: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val encodedId = URLEncoder.encode(orderId.trim(), "UTF-8")
            val req = Request.Builder()
                .url("${getBaseUrl()}/api/orders/screenshot/$encodedId")
                .header("Authorization", "Bearer $idToken")
                .header("Accept", "application/json")
                .delete()
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful && res.code != 404) {
                    Result.failure(Exception("Delete screenshot HTTP ${res.code}"))
                } else {
                    Result.success(Unit)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadPosterToR2(
        contentId: String,
        jpegBytes: ByteArray,
        idToken: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val safeId = PosterUrlUtils.sanitizeContentId(contentId)
                ?: return@withContext Result.failure(IllegalArgumentException("Invalid content ID for poster upload"))
            val encodedId = URLEncoder.encode(safeId, "UTF-8").replace("+", "%20")
            val body = jpegBytes.toRequestBody("image/jpeg".toMediaType())
            val req = Request.Builder()
                .url("${getBaseUrl()}/api/r2/poster/$encodedId")
                .header("Authorization", "Bearer $idToken")
                .header("Accept", "application/json")
                .post(body)
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                val json = try {
                    if (raw.trim().startsWith("{")) JSONObject(raw) else JSONObject()
                } catch (_: Exception) {
                    JSONObject()
                }
                if (!res.isSuccessful || !json.optBoolean("success", false)) {
                    val errMsg = json.optString("error").ifBlank { "Poster upload HTTP ${res.code}" }
                    Result.failure(Exception(errMsg))
                } else {
                    Result.success(json.optString("posterValue", PosterUrlUtils.R2_POSTER_SENTINEL))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePosterFromR2(contentId: String, idToken: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val safeId = PosterUrlUtils.sanitizeContentId(contentId)
                ?: return@withContext Result.success(Unit)
            val encodedId = URLEncoder.encode(safeId, "UTF-8").replace("+", "%20")
            val req = Request.Builder()
                .url("${getBaseUrl()}/api/r2/poster/$encodedId")
                .header("Authorization", "Bearer $idToken")
                .header("Accept", "application/json")
                .delete()
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful && res.code != 404) {
                    Result.failure(Exception("Delete poster HTTP ${res.code}"))
                } else {
                    Result.success(Unit)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ==================== CATALOG CHUNK SYNC (GITHUB & CLOUDFLARE R2) ====================

    data class RemoteChunkInspectResult(
        val targetLabel: String,
        val versionFileExists: Boolean,
        val versionJson: JSONObject,
        val existingFiles: List<String>,
        val settingsFileExists: Boolean
    )

    data class RemoteChunkSyncResult(
        val targetLabel: String,
        val syncedPaths: List<String>,
        val deletedPaths: List<String>,
        val versionJson: JSONObject,
        val commitSha: String? = null,
        val batches: Int? = null,
        val idIndexUpdated: Boolean? = null
    )

    data class RemoteChunkPullResult(
        val targetLabel: String,
        val versionJson: JSONObject?,
        val chunks: Map<String, JSONObject>,
        val digests: Map<String, RemoteTargetDigestEntry>,
        val missingPaths: List<String>
    )

    private fun parseInspectResponse(json: JSONObject, defaultLabel: String): RemoteChunkInspectResult {
        val existingList = mutableListOf<String>()
        val arr = json.optJSONArray("existingFiles")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val name = arr.optString(i).trim()
                if (name.isNotBlank()) existingList.add(name)
            }
        }
        val label = json.optString("repo").ifBlank { json.optString("workerUrl") }.ifBlank { defaultLabel }
        return RemoteChunkInspectResult(
            targetLabel = label,
            versionFileExists = json.optBoolean("versionFileExists", false),
            versionJson = json.optJSONObject("versionJson") ?: JSONObject(),
            existingFiles = existingList,
            settingsFileExists = json.optBoolean("settingsFileExists", false)
        )
    }

    private fun parseDigestsMap(digestsObj: JSONObject?): Map<String, RemoteTargetDigestEntry> {
        if (digestsObj == null) return emptyMap()
        val out = linkedMapOf<String, RemoteTargetDigestEntry>()
        val keys = digestsObj.keys()
        while (keys.hasNext()) {
            val path = keys.next()
            val entry = digestsObj.optJSONObject(path) ?: continue
            val digest = entry.optString("digest").trim().takeIf { it.isNotBlank() && it != "null" }
            val upd = entry.optString("updatedAt").trim().takeIf { it.isNotBlank() && it != "null" }.orEmpty()
            out[path] = RemoteTargetDigestEntry(digest = digest, updatedAt = upd)
        }
        return out
    }

    private fun parsePullResponse(json: JSONObject, defaultLabel: String): RemoteChunkPullResult {
        val chunksMap = linkedMapOf<String, JSONObject>()
        json.optJSONObject("chunks")?.let { chunksObj ->
            val keys = chunksObj.keys()
            while (keys.hasNext()) {
                val path = keys.next()
                val obj = chunksObj.optJSONObject(path) ?: continue
                chunksMap[path] = obj
            }
        }
        val missing = mutableListOf<String>()
        json.optJSONArray("missingPaths")?.let { arr ->
            for (i in 0 until arr.length()) {
                val p = arr.optString(i).trim()
                if (p.isNotBlank()) missing.add(p)
            }
        }
        val label = json.optString("repo").ifBlank { json.optString("workerUrl") }.ifBlank { defaultLabel }
        return RemoteChunkPullResult(
            targetLabel = label,
            versionJson = json.optJSONObject("versionJson"),
            chunks = chunksMap,
            digests = parseDigestsMap(json.optJSONObject("digests")),
            missingPaths = missing
        )
    }

    private fun parseSyncResponse(json: JSONObject, defaultLabel: String): RemoteChunkSyncResult {
        val synced = mutableListOf<String>()
        json.optJSONArray("syncedPaths")?.let { arr ->
            for (i in 0 until arr.length()) {
                val p = arr.optString(i).trim()
                if (p.isNotBlank()) synced.add(p)
            }
        }
        val deleted = mutableListOf<String>()
        json.optJSONArray("deletedPaths")?.let { arr ->
            for (i in 0 until arr.length()) {
                val p = arr.optString(i).trim()
                if (p.isNotBlank()) deleted.add(p)
            }
        }
        val label = json.optString("repo").ifBlank { json.optString("workerUrl") }.ifBlank { defaultLabel }
        return RemoteChunkSyncResult(
            targetLabel = label,
            syncedPaths = synced,
            deletedPaths = deleted,
            versionJson = json.optJSONObject("versionJson") ?: JSONObject(),
            commitSha = json.optString("commitSha").takeIf { it.isNotBlank() && it != "null" },
            batches = if (json.has("batches") && !json.isNull("batches")) json.optInt("batches") else null,
            idIndexUpdated = if (json.has("idIndexUpdated") && !json.isNull("idIndexUpdated")) json.optBoolean("idIndexUpdated") else null
        )
    }

    private fun normalizeGitHubRepo(raw: String?): String {
        return raw?.trim()
            ?.removePrefix("https://github.com/")
            ?.removePrefix("http://github.com/")
            ?.removeSuffix(".git")
            ?.trim('/')
            .orEmpty()
    }

    suspend fun inspectGitHubChunks(
        repo: String? = null,
        pat: String? = null,
        idToken: String
    ): Result<RemoteChunkInspectResult> {
        val cleanRepo = normalizeGitHubRepo(repo)
        val body = JSONObject().apply {
            val cleanPat = pat?.trim().orEmpty()
            if (cleanRepo.isNotBlank()) put("repo", cleanRepo)
            if (cleanPat.isNotBlank()) put("pat", cleanPat)
        }
        val headers = if (idToken.isNotBlank()) mapOf("Authorization" to "Bearer $idToken") else emptyMap()
        return postJson("/api/github/inspect-chunks", body, headers).mapCatching { json ->
            if (!json.optBoolean("success", true)) {
                throw Exception(json.optString("error").ifBlank { "GitHub inspect failed" })
            }
            parseInspectResponse(json, cleanLabelOrDefault(cleanRepo, "GitHub"))
        }
    }

    suspend fun inspectGitHubChunkDigests(
        repo: String? = null,
        pat: String? = null,
        paths: List<String>,
        idToken: String
    ): Result<Map<String, RemoteTargetDigestEntry>> {
        if (paths.isEmpty()) return Result.success(emptyMap())
        val cleanRepo = normalizeGitHubRepo(repo)
        val body = JSONObject().apply {
            val cleanPat = pat?.trim().orEmpty()
            if (cleanRepo.isNotBlank()) put("repo", cleanRepo)
            if (cleanPat.isNotBlank()) put("pat", cleanPat)
            put("paths", JSONArray(paths))
        }
        val headers = if (idToken.isNotBlank()) mapOf("Authorization" to "Bearer $idToken") else emptyMap()
        return postJsonWithClient(syncClient, "/api/github/inspect-chunk-digests", body, headers).mapCatching { json ->
            if (!json.optBoolean("success", true)) {
                throw Exception(json.optString("error").ifBlank { "GitHub digest check failed" })
            }
            parseDigestsMap(json.optJSONObject("digests"))
        }
    }

    suspend fun pullGitHubChunks(
        repo: String? = null,
        pat: String? = null,
        paths: List<String>,
        includeVersion: Boolean,
        idToken: String
    ): Result<RemoteChunkPullResult> {
        val cleanRepo = normalizeGitHubRepo(repo)
        val body = JSONObject().apply {
            val cleanPat = pat?.trim().orEmpty()
            if (cleanRepo.isNotBlank()) put("repo", cleanRepo)
            if (cleanPat.isNotBlank()) put("pat", cleanPat)
            put("paths", JSONArray(paths))
            put("includeVersion", includeVersion)
        }
        val headers = if (idToken.isNotBlank()) mapOf("Authorization" to "Bearer $idToken") else emptyMap()
        return postJsonWithClient(syncClient, "/api/github/pull-chunks", body, headers).mapCatching { json ->
            if (!json.optBoolean("success", true)) {
                throw Exception(json.optString("error").ifBlank { "GitHub pull failed" })
            }
            parsePullResponse(json, cleanLabelOrDefault(cleanRepo, "GitHub"))
        }
    }

    suspend fun syncGitHubChunks(
        repo: String? = null,
        pat: String? = null,
        files: JSONArray,
        deletePaths: JSONArray,
        versionUpdates: JSONObject,
        idToken: String,
        commitMessage: String? = null
    ): Result<RemoteChunkSyncResult> {
        val cleanRepo = normalizeGitHubRepo(repo)
        val body = JSONObject().apply {
            val cleanPat = pat?.trim().orEmpty()
            if (cleanRepo.isNotBlank()) put("repo", cleanRepo)
            if (cleanPat.isNotBlank()) put("pat", cleanPat)
            put("files", files)
            put("deletePaths", deletePaths)
            put("versionUpdates", versionUpdates)
            if (!commitMessage.isNullOrBlank()) put("commitMessage", commitMessage.trim())
        }
        val headers = if (idToken.isNotBlank()) mapOf("Authorization" to "Bearer $idToken") else emptyMap()
        return postJsonWithClient(syncClient, "/api/github/sync-chunks", body, headers).mapCatching { json ->
            if (!json.optBoolean("success", true)) {
                throw Exception(json.optString("error").ifBlank { "GitHub sync failed" })
            }
            parseSyncResponse(json, cleanLabelOrDefault(cleanRepo, "GitHub"))
        }
    }

    suspend fun inspectR2Chunks(idToken: String): Result<RemoteChunkInspectResult> {
        val headers = if (idToken.isNotBlank()) mapOf("Authorization" to "Bearer $idToken") else emptyMap()
        return postJson("/api/r2/inspect-chunks", JSONObject(), headers).mapCatching { json ->
            if (!json.optBoolean("success", true)) {
                throw Exception(json.optString("error").ifBlank { "R2 inspect failed" })
            }
            parseInspectResponse(json, "Cloudflare R2")
        }
    }

    suspend fun inspectR2ChunkDigests(
        paths: List<String>,
        idToken: String
    ): Result<Map<String, RemoteTargetDigestEntry>> {
        if (paths.isEmpty()) return Result.success(emptyMap())
        val body = JSONObject().put("paths", JSONArray(paths))
        val headers = if (idToken.isNotBlank()) mapOf("Authorization" to "Bearer $idToken") else emptyMap()
        return postJsonWithClient(syncClient, "/api/r2/inspect-chunk-digests", body, headers).mapCatching { json ->
            if (!json.optBoolean("success", true)) {
                throw Exception(json.optString("error").ifBlank { "R2 digest check failed" })
            }
            parseDigestsMap(json.optJSONObject("digests"))
        }
    }

    suspend fun pullR2Chunks(
        paths: List<String>,
        includeVersion: Boolean,
        idToken: String
    ): Result<RemoteChunkPullResult> {
        val body = JSONObject().apply {
            put("paths", JSONArray(paths))
            put("includeVersion", includeVersion)
        }
        val headers = if (idToken.isNotBlank()) mapOf("Authorization" to "Bearer $idToken") else emptyMap()
        return postJsonWithClient(syncClient, "/api/r2/pull-chunks", body, headers).mapCatching { json ->
            if (!json.optBoolean("success", true)) {
                throw Exception(json.optString("error").ifBlank { "R2 pull failed" })
            }
            parsePullResponse(json, "Cloudflare R2")
        }
    }

    suspend fun syncR2Chunks(
        files: JSONArray,
        deletePaths: JSONArray,
        versionUpdates: JSONObject,
        idToken: String
    ): Result<RemoteChunkSyncResult> {
        val body = JSONObject().apply {
            put("files", files)
            put("deletePaths", deletePaths)
            put("versionUpdates", versionUpdates)
        }
        val headers = if (idToken.isNotBlank()) mapOf("Authorization" to "Bearer $idToken") else emptyMap()
        return postJsonWithClient(syncClient, "/api/r2/sync-chunks", body, headers).mapCatching { json ->
            if (!json.optBoolean("success", true)) {
                throw Exception(json.optString("error").ifBlank { "R2 sync failed" })
            }
            parseSyncResponse(json, "Cloudflare R2")
        }
    }

    suspend fun syncR2Settings(
        settingsJson: JSONObject,
        updatedAt: String,
        idToken: String
    ): Result<JSONObject> {
        val body = JSONObject().apply {
            put("settings", settingsJson)
            if (updatedAt.isNotBlank()) put("updatedAt", updatedAt.trim())
        }
        val headers = if (idToken.isNotBlank()) mapOf("Authorization" to "Bearer $idToken") else emptyMap()
        return postJsonWithClient(syncClient, "/api/r2/sync-settings", body, headers).mapCatching { json ->
            if (!json.optBoolean("success", true)) {
                throw Exception(json.optString("error").ifBlank { "R2 settings sync failed" })
            }
            json
        }
    }

    private fun parseReceivedAttachments(arr: JSONArray?): List<ReceivedEmailAttachment> {
        if (arr == null) return emptyList()
        val out = mutableListOf<ReceivedEmailAttachment>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id").trim()
            if (id.isBlank()) continue
            out.add(
                ReceivedEmailAttachment(
                    id = id,
                    filename = o.optString("filename").ifBlank { "attachment" },
                    size = o.optLong("size", 0L).coerceAtLeast(0L),
                    contentType = o.optString("contentType").ifBlank { "application/octet-stream" },
                    contentId = o.optString("contentId").takeIf { it.isNotBlank() && it != "null" },
                    contentDisposition = o.optString("contentDisposition").takeIf { it.isNotBlank() && it != "null" }
                )
            )
        }
        return out
    }

    private fun jsonStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val out = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val s = arr.optString(i).trim()
            if (s.isNotBlank()) out.add(s)
        }
        return out
    }

    suspend fun fetchReceivedEmails(
        idToken: String,
        limit: Int = 50,
        after: String? = null
    ): Result<ReceivedEmailsListResult> {
        val qs = buildString {
            append("?limit=").append(limit.coerceIn(1, 100))
            if (!after.isNullOrBlank()) {
                append("&after=").append(URLEncoder.encode(after.trim(), "UTF-8"))
            }
        }
        val headers = if (idToken.isNotBlank()) mapOf("Authorization" to "Bearer $idToken") else emptyMap()
        return getJsonWithClient(client, "/api/email/received$qs", headers).mapCatching { json ->
            val configured = json.optBoolean("configured", true)
            val err = json.optString("error").takeIf { it.isNotBlank() }
            val hint = json.optString("hint").takeIf { it.isNotBlank() }
            if (!json.optBoolean("success", true) && configured) {
                throw Exception(listOfNotNull(err, hint).joinToString("\n").ifBlank { "Failed to load received emails" })
            }
            val arr = json.optJSONArray("emails")
            val emails = mutableListOf<ReceivedEmailSummary>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val atts = parseReceivedAttachments(o.optJSONArray("attachments"))
                    emails.add(
                        ReceivedEmailSummary(
                            id = o.optString("id"),
                            from = o.optString("from"),
                            fromName = o.optString("fromName").ifBlank { o.optString("fromEmail") },
                            fromEmail = o.optString("fromEmail"),
                            to = jsonStringList(o.optJSONArray("to")),
                            cc = jsonStringList(o.optJSONArray("cc")),
                            replyTo = jsonStringList(o.optJSONArray("replyTo")),
                            subject = o.optString("subject").ifBlank { "(No subject)" },
                            createdAt = o.optString("createdAt"),
                            messageId = o.optString("messageId"),
                            attachmentCount = o.optInt("attachmentCount", atts.size),
                            attachments = atts
                        )
                    )
                }
            }
            ReceivedEmailsListResult(
                configured = configured,
                senderDomain = json.optString("senderDomain"),
                emails = emails,
                hasMore = json.optBoolean("hasMore", false),
                lastId = json.optString("lastId").takeIf { it.isNotBlank() && it != "null" },
                error = err,
                hint = hint
            )
        }
    }

    suspend fun fetchReceivedEmailDetail(
        emailId: String,
        idToken: String
    ): Result<ReceivedEmailDetail> {
        val safeId = URLEncoder.encode(emailId.trim(), "UTF-8")
        val headers = if (idToken.isNotBlank()) mapOf("Authorization" to "Bearer $idToken") else emptyMap()
        return getJsonWithClient(client, "/api/email/received/$safeId", headers).mapCatching { json ->
            if (!json.optBoolean("success", true)) {
                throw Exception(json.optString("error").ifBlank { "Failed to load email detail" })
            }
            val o = json.optJSONObject("email") ?: throw Exception("Email content missing from response")
            val html = o.optString("html")
            ReceivedEmailDetail(
                id = o.optString("id").ifBlank { emailId },
                from = o.optString("from"),
                fromName = o.optString("fromName").ifBlank { o.optString("fromEmail") },
                fromEmail = o.optString("fromEmail"),
                suggestedReplyTo = o.optString("suggestedReplyTo").ifBlank { o.optString("fromEmail") },
                to = jsonStringList(o.optJSONArray("to")),
                cc = jsonStringList(o.optJSONArray("cc")),
                replyTo = jsonStringList(o.optJSONArray("replyTo")),
                subject = o.optString("subject").ifBlank { "(No subject)" },
                createdAt = o.optString("createdAt"),
                messageId = o.optString("messageId"),
                html = html,
                text = o.optString("text"),
                hasHtml = o.optBoolean("hasHtml", html.isNotBlank()),
                attachments = parseReceivedAttachments(o.optJSONArray("attachments"))
            )
        }
    }

    suspend fun fetchReceivedEmailAttachmentUrl(
        emailId: String,
        attachmentId: String,
        idToken: String
    ): Result<String> {
        val safeEmailId = URLEncoder.encode(emailId.trim(), "UTF-8")
        val safeAttId = URLEncoder.encode(attachmentId.trim(), "UTF-8")
        val headers = if (idToken.isNotBlank()) mapOf("Authorization" to "Bearer $idToken") else emptyMap()
        return getJsonWithClient(client, "/api/email/received/$safeEmailId/attachments/$safeAttId", headers)
            .mapCatching { json ->
                if (!json.optBoolean("success", true)) {
                    throw Exception(json.optString("error").ifBlank { "Failed to get attachment link" })
                }
                val url = json.optJSONObject("attachment")?.optString("downloadUrl").orEmpty().trim()
                if (!url.startsWith("https://")) {
                    throw Exception("Unsafe or missing attachment download URL")
                }
                url
            }
    }

    suspend fun replyToReceivedEmail(
        emailId: String,
        to: String,
        subject: String,
        bodyText: String,
        idToken: String,
        cc: String = ""
    ): Result<JSONObject> {
        val safeEmailId = URLEncoder.encode(emailId.trim(), "UTF-8")
        val payload = JSONObject().apply {
            put("to", to.trim())
            if (cc.isNotBlank()) put("cc", cc.trim())
            put("subject", subject.trim())
            put("body", bodyText.trim())
        }
        val headers = if (idToken.isNotBlank()) mapOf("Authorization" to "Bearer $idToken") else emptyMap()
        return postJson("/api/email/received/$safeEmailId/reply", payload, headers).mapCatching { json ->
            if (!json.optBoolean("success", true)) {
                throw Exception(json.optString("error").ifBlank { "Failed to send reply" })
            }
            json
        }
    }

    suspend fun fetchSentEmails(
        idToken: String,
        limit: Int = 50,
        after: String? = null
    ): Result<SentEmailsListResult> {
        val qs = buildString {
            append("?limit=").append(limit.coerceIn(1, 100))
            if (!after.isNullOrBlank()) {
                append("&after=").append(URLEncoder.encode(after.trim(), "UTF-8"))
            }
        }
        val headers = if (idToken.isNotBlank()) mapOf("Authorization" to "Bearer $idToken") else emptyMap()
        return getJsonWithClient(client, "/api/email/sent$qs", headers).mapCatching { json ->
            val configured = json.optBoolean("configured", true)
            val err = json.optString("error").takeIf { it.isNotBlank() }
            val hint = json.optString("hint").takeIf { it.isNotBlank() }
            if (!json.optBoolean("success", true) && configured) {
                throw Exception(listOfNotNull(err, hint).joinToString("\n").ifBlank { "Failed to load sent emails" })
            }
            val arr = json.optJSONArray("emails")
            val emails = mutableListOf<SentEmailSummary>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    emails.add(
                        SentEmailSummary(
                            id = o.optString("id"),
                            from = o.optString("from"),
                            fromName = o.optString("fromName").ifBlank { o.optString("fromEmail") },
                            fromEmail = o.optString("fromEmail"),
                            to = jsonStringList(o.optJSONArray("to")),
                            cc = jsonStringList(o.optJSONArray("cc")),
                            bcc = jsonStringList(o.optJSONArray("bcc")),
                            replyTo = jsonStringList(o.optJSONArray("replyTo")),
                            subject = o.optString("subject").ifBlank { "(No subject)" },
                            createdAt = o.optString("createdAt"),
                            scheduledAt = o.optString("scheduledAt").takeIf { it.isNotBlank() && it != "null" },
                            messageId = o.optString("messageId"),
                            lastEvent = o.optString("lastEvent").ifBlank { "sent" }.lowercase()
                        )
                    )
                }
            }
            val countsObj = json.optJSONObject("eventCounts")
            val eventCounts = mutableMapOf<String, Int>()
            if (countsObj != null) {
                val keys = countsObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    eventCounts[k.lowercase()] = countsObj.optInt(k, 0)
                }
            }
            SentEmailsListResult(
                configured = configured,
                senderEmail = json.optString("senderEmail"),
                senderDomain = json.optString("senderDomain"),
                emails = emails,
                eventCounts = eventCounts,
                hasMore = json.optBoolean("hasMore", false),
                lastId = json.optString("lastId").takeIf { it.isNotBlank() && it != "null" },
                error = err,
                hint = hint
            )
        }
    }

    suspend fun fetchSentEmailDetail(
        emailId: String,
        idToken: String
    ): Result<SentEmailDetail> {
        val safeId = URLEncoder.encode(emailId.trim(), "UTF-8")
        val headers = if (idToken.isNotBlank()) mapOf("Authorization" to "Bearer $idToken") else emptyMap()
        return getJsonWithClient(client, "/api/email/sent/$safeId", headers).mapCatching { json ->
            if (!json.optBoolean("success", true)) {
                throw Exception(json.optString("error").ifBlank { "Failed to load sent email detail" })
            }
            val o = json.optJSONObject("email") ?: throw Exception("Email content missing from response")
            val html = o.optString("html")
            SentEmailDetail(
                id = o.optString("id").ifBlank { emailId },
                from = o.optString("from"),
                fromName = o.optString("fromName").ifBlank { o.optString("fromEmail") },
                fromEmail = o.optString("fromEmail"),
                to = jsonStringList(o.optJSONArray("to")),
                cc = jsonStringList(o.optJSONArray("cc")),
                bcc = jsonStringList(o.optJSONArray("bcc")),
                replyTo = jsonStringList(o.optJSONArray("replyTo")),
                subject = o.optString("subject").ifBlank { "(No subject)" },
                createdAt = o.optString("createdAt"),
                scheduledAt = o.optString("scheduledAt").takeIf { it.isNotBlank() && it != "null" },
                messageId = o.optString("messageId"),
                lastEvent = o.optString("lastEvent").ifBlank { "sent" }.lowercase(),
                html = html,
                text = o.optString("text"),
                hasHtml = o.optBoolean("hasHtml", html.isNotBlank())
            )
        }
    }

    suspend fun sendAdminEmail(
        to: String,
        cc: String,
        bcc: String,
        replyTo: String,
        fromEmail: String,
        senderName: String,
        subject: String,
        bodyText: String,
        mode: String,
        inReplyTo: String,
        idToken: String
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("to", to.trim())
            if (cc.isNotBlank()) put("cc", cc.trim())
            if (bcc.isNotBlank()) put("bcc", bcc.trim())
            if (replyTo.isNotBlank()) put("replyTo", replyTo.trim())
            if (fromEmail.isNotBlank()) put("fromEmail", fromEmail.trim())
            if (senderName.isNotBlank()) put("senderName", senderName.trim())
            put("subject", subject.trim())
            put("body", bodyText)
            put("mode", if (mode.equals("html", ignoreCase = true)) "html" else "text")
            if (inReplyTo.isNotBlank()) put("inReplyTo", inReplyTo.trim())
        }
        val headers = if (idToken.isNotBlank()) mapOf("Authorization" to "Bearer $idToken") else emptyMap()
        return postJson("/api/email/send", payload, headers).mapCatching { json ->
            if (!json.optBoolean("success", true)) {
                throw Exception(json.optString("error").ifBlank { "Failed to send email" })
            }
            json
        }
    }

    suspend fun registerContactsBridge(
        idToken: String,
        fcmToken: String,
        enabled: Boolean,
        accountEmail: String,
        deviceId: String,
        deviceLabel: String = "Android Admin Bridge",
        replaceOthers: Boolean = false
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("enabled", enabled)
            put("token", fcmToken.trim())
            put("accountEmail", accountEmail.trim())
            put("deviceId", deviceId.trim())
            put("deviceLabel", deviceLabel.trim())
            put("replaceOthers", replaceOthers)
        }
        val headers = if (idToken.isNotBlank()) mapOf("Authorization" to "Bearer $idToken") else emptyMap()
        return postJson("/api/contacts/bridge-register", payload, headers)
    }

    suspend fun fetchContactsVersion(
        idToken: String,
        fresh: Boolean = true
    ): Result<JSONObject> {
        val qs = if (fresh) "?fresh=1" else ""
        val headers = if (idToken.isNotBlank()) mapOf("Authorization" to "Bearer $idToken") else emptyMap()
        return getJson("/api/contacts/version$qs", headers).mapCatching { json ->
            if (!json.optBoolean("success", true)) {
                throw Exception(json.optString("error").ifBlank { "Contacts version check failed" })
            }
            json
        }
    }

    suspend fun pushContactsSnapshot(
        idToken: String,
        compactSnapshotJson: String,
        force: Boolean = false
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("snapshot", JSONObject(compactSnapshotJson))
            put("force", force)
        }
        val headers = if (idToken.isNotBlank()) mapOf("Authorization" to "Bearer $idToken") else emptyMap()
        return postJson("/api/contacts/push", payload, headers).mapCatching { json ->
            if (!json.optBoolean("success", true)) {
                throw Exception(json.optString("error").ifBlank { "Contacts R2 push failed" })
            }
            json
        }
    }

    suspend fun fetchContactsSnapshot(
        idToken: String,
        fresh: Boolean = true
    ): Result<JSONObject> {
        val qs = if (fresh) "?fresh=1" else ""
        val headers = if (idToken.isNotBlank()) mapOf("Authorization" to "Bearer $idToken") else emptyMap()
        return getJson("/api/contacts/snapshot$qs", headers).mapCatching { json ->
            if (!json.optBoolean("success", true)) {
                throw Exception(json.optString("error").ifBlank { "Contacts R2 fetch failed" })
            }
            json
        }
    }

    private fun cleanLabelOrDefault(value: String?, fallback: String): String {
        val trimmed = value?.trim().orEmpty()
        return if (trimmed.isNotBlank()) trimmed else fallback
    }
}
