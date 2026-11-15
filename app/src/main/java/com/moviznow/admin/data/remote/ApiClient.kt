package com.moviznow.admin.data.remote

import com.moviznow.admin.BuildConfig
import com.moviznow.admin.data.model.BankEmailPreview
import com.moviznow.admin.data.model.ExtractedLinkCandidate
import com.moviznow.admin.data.model.GmailStatusResult
import com.moviznow.admin.data.model.SyncDiffSummary
import com.moviznow.admin.data.model.SyncStatusResult
import com.moviznow.admin.data.model.TmdbSearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

data class BatchLinkHealthItem(
    val ok: Boolean,
    val statusLabel: String,
    val message: String,
    val fileSizeText: String? = null
)

object ApiClient {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private var baseUrl: String = BuildConfig.API_BASE_URL.trimEnd('/')

    fun setBaseUrl(url: String) {
        if (url.isNotBlank()) {
            baseUrl = url.trim().trimEnd('/')
        }
    }

    fun getBaseUrl(): String = baseUrl

    suspend fun postJson(path: String, body: JSONObject): Result<JSONObject> = withContext(Dispatchers.IO) {
        try {
            val url = if (path.startsWith("http")) path else "$baseUrl$path"
            val req = Request.Builder()
                .url(url)
                .post(body.toString().toRequestBody(jsonMediaType))
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                val json = try {
                    if (raw.trim().startsWith("{")) JSONObject(raw)
                    else JSONObject().put("raw", raw)
                } catch (_: Exception) {
                    JSONObject().put("raw", raw)
                }
                if (!res.isSuccessful) {
                    val errMsg = json.optString("error").ifBlank { json.optString("message") }.ifBlank { "HTTP ${res.code}" }
                    Result.failure(Exception(errMsg))
                } else {
                    Result.success(json)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getJson(path: String): Result<JSONObject> = withContext(Dispatchers.IO) {
        try {
            val url = if (path.startsWith("http")) path else "$baseUrl$path"
            val req = Request.Builder()
                .url(url)
                .get()
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                val json = try {
                    if (raw.trim().startsWith("{")) JSONObject(raw)
                    else JSONObject().put("raw", raw)
                } catch (_: Exception) {
                    JSONObject().put("raw", raw)
                }
                if (!res.isSuccessful) {
                    val errMsg = json.optString("error").ifBlank { json.optString("message") }.ifBlank { "HTTP ${res.code}" }
                    Result.failure(Exception(errMsg))
                } else {
                    Result.success(json)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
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

    // ==================== NOTIFICATIONS & USERS ====================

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
        sendEmail: Boolean = false
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("title", title)
            put("body", body)
            put("targetAudience", targetAudience)
            if (targetUserIds.isNotEmpty()) {
                put("targetUserIds", JSONArray(targetUserIds))
            }
            if (!posterUrl.isNullOrBlank()) {
                put("posterUrl", posterUrl)
                put("imageUrl", posterUrl)
            }
            if (!contentId.isNullOrBlank()) put("contentId", contentId)
            if (!contentType.isNullOrBlank()) put("contentType", contentType)
            if (!buttonLabel.isNullOrBlank()) put("buttonLabel", buttonLabel)
            if (!buttonUrl.isNullOrBlank()) put("buttonUrl", buttonUrl)
            put("sendFcm", sendFcm)
            put("sendEmail", sendEmail)
        }
        return postJson("/api/notifications/send", payload)
    }

    suspend fun runExpiryCheck(adminUid: String? = null, force: Boolean = false): Result<JSONObject> {
        val payload = JSONObject().apply {
            if (!adminUid.isNullOrBlank()) put("adminUid", adminUid)
            put("force", force)
        }
        return postJson("/api/notifications/check-expiry", payload)
    }

    suspend fun notifyOrderApproved(
        userId: String,
        orderId: String,
        orderType: String,
        newExpiryDate: String?
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("userId", userId)
            put("orderId", orderId)
            put("orderType", orderType)
            if (!newExpiryDate.isNullOrBlank()) put("newExpiryDate", newExpiryDate)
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
        adminName: String
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("userId", userId)
            if (!userEmail.isNullOrBlank()) put("userEmail", userEmail)
            if (!userDisplayName.isNullOrBlank()) put("userDisplayName", userDisplayName)
            put("newExpiryDate", newExpiryDate?.takeIf { it.isNotBlank() } ?: "Lifetime")
            if (!previousExpiryDate.isNullOrBlank()) put("previousExpiryDate", previousExpiryDate)
            put("role", role)
            put("status", status)
            put("adminName", adminName)
        }
        return postJson("/api/notifications/notify-membership-update", payload)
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

    // ==================== ORDERS & GMAIL AI ====================

    suspend fun verifyOrderWithAi(userId: String, orderId: String): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("userId", userId)
            put("orderId", orderId)
        }
        return postJson("/api/orders/admin-verify-order", payload)
    }

    suspend fun getGmailStatus(): Result<GmailStatusResult> =
        getJson("/api/orders/gmail-status").map { json ->
            GmailStatusResult(
                connected = json.optBoolean("connected", false),
                isValid = json.optBoolean("isValid", false),
                connectedEmail = json.optString("connectedEmail").takeIf { it.isNotBlank() && it != "null" },
                messagesTotal = if (json.has("messagesTotal") && !json.isNull("messagesTotal")) json.optInt("messagesTotal") else null,
                errorDetail = json.optString("errorDetail").takeIf { it.isNotBlank() && it != "null" }
            )
        }

    suspend fun testBankSearch(paymentDateTime: String? = null): Result<List<BankEmailPreview>> {
        val payload = JSONObject().apply {
            if (!paymentDateTime.isNullOrBlank()) put("paymentDateTime", paymentDateTime)
        }
        return postJson("/api/orders/test-bank-search", payload).map { json ->
            val arr = json.optJSONArray("emails") ?: JSONArray()
            val list = mutableListOf<BankEmailPreview>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                list.add(
                    BankEmailPreview(
                        id = item.optString("id"),
                        subject = item.optString("subject"),
                        from = item.optString("from"),
                        date = item.optString("date"),
                        snippet = item.optString("snippet")
                    )
                )
            }
            list
        }
    }

    suspend fun syncGmailToken(token: String, email: String? = null): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("token", token.trim())
            if (!email.isNullOrBlank()) put("email", email.trim())
        }
        return postJson("/api/orders/sync-gmail-token", payload)
    }

    // ==================== LINK HEALTH & EXTRACTION ====================

    suspend fun checkLinkHealth(url: String, force: Boolean = true): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("url", url)
            put("force", force)
        }
        return postJson("/api/check-link", payload)
    }

    suspend fun checkLinksBatch(urls: List<String>, force: Boolean = false): Result<Map<String, BatchLinkHealthItem>> {
        val payload = JSONObject().apply {
            put("urls", JSONArray(urls))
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

    suspend fun extractMDrive(url: String): Result<List<ExtractedLinkCandidate>> {
        val encoded = URLEncoder.encode(url.trim(), "UTF-8")
        return getJson("/api/mdrive?url=$encoded").map { json ->
            val hits = json.optJSONArray("hits") ?: JSONArray()
            val out = mutableListOf<ExtractedLinkCandidate>()
            for (i in 0 until hits.length()) {
                val h = hits.optJSONObject(i) ?: continue
                val rawSize = h.optString("size").takeIf { it.isNotBlank() && it != "null" }.orEmpty()
                val unit = when {
                    rawSize.contains("GB", ignoreCase = true) -> "GB"
                    rawSize.contains("KB", ignoreCase = true) -> "KB"
                    else -> "MB"
                }
                val numSize = rawSize.replace(Regex("[^0-9.]"), "")
                out.add(
                    ExtractedLinkCandidate(
                        title = h.optString("file_name").ifBlank { "File ${i + 1}" },
                        url = h.optString("url"),
                        size = numSize,
                        unit = unit
                    )
                )
            }
            out
        }
    }

    suspend fun extractHubCloud(url: String, force: Boolean = false): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("url", url.trim())
            put("forceExtract", true)
            put("force", force)
        }
        return postJson("/api/hubcloud/extract", payload)
    }

    suspend fun shortenTinyUrl(url: String): Result<String> {
        val encoded = URLEncoder.encode(url.trim(), "UTF-8")
        return getJson("/api/tinyurl?url=$encoded").map { json ->
            val raw = json.optString("raw").trim()
            if (raw.startsWith("http")) raw else throw Exception(json.optString("error").ifBlank { "Invalid TinyURL response" })
        }
    }

    // ==================== METADATA SEARCH ====================

    suspend fun searchTmdb(query: String): Result<List<TmdbSearchResult>> {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        return getJson("/api/tmdb/search/multi?query=$encoded&include_adult=false").map { json ->
            val arr = json.optJSONArray("results") ?: JSONArray()
            val out = mutableListOf<TmdbSearchResult>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val mediaType = item.optString("media_type")
                if (mediaType != "movie" && mediaType != "tv") continue
                val title = if (mediaType == "movie") item.optString("title") else item.optString("name")
                val date = if (mediaType == "movie") item.optString("release_date") else item.optString("first_air_date")
                val year = date.take(4).toIntOrNull() ?: 2026
                val posterPath = item.optString("poster_path")
                val posterUrl = if (posterPath.isNotBlank()) "https://image.tmdb.org/t/p/w500$posterPath" else ""
                val rating = String.format(Locale.US, "%.1f", item.optDouble("vote_average", 0.0))
                out.add(
                    TmdbSearchResult(
                        id = item.optInt("id"),
                        title = title,
                        type = if (mediaType == "tv") "series" else "movie",
                        year = year,
                        overview = item.optString("overview"),
                        posterUrl = posterUrl,
                        voteAverage = rating,
                        releaseDate = date
                    )
                )
            }
            out
        }
    }

    suspend fun searchYoutube(query: String): Result<JSONObject> {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        return getJson("/api/youtube/search?q=$encoded")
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
                for (i in 0 until arr.length()) {
                    when (arr.optJSONObject(i)?.optString("type")) {
                        "missing_in_target" -> missingTarget++
                        "missing_in_source" -> missingSource++
                        "different" -> different++
                    }
                }
                out.add(
                    SyncDiffSummary(
                        collection = colName,
                        missingInTarget = missingTarget,
                        missingInSource = missingSource,
                        different = different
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
        syncAllData: Boolean = false
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("sourceKey", sourceKey)
            put("targetKey", targetKey)
            put("targetDbId", targetDbId)
            put("mode", mode)
            put("onlyPublished", onlyPublished)
            put("syncAllData", syncAllData)
        }
        return postJson("/api/sync/push", payload)
    }

    suspend fun pullSync(
        sourceKey: String,
        targetKey: String,
        targetDbId: String,
        mode: String,
        onlyPublished: Boolean = false,
        syncAllData: Boolean = false
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("sourceKey", sourceKey)
            put("targetKey", targetKey)
            put("targetDbId", targetDbId)
            put("mode", mode)
            put("onlyPublished", onlyPublished)
            put("syncAllData", syncAllData)
        }
        return postJson("/api/sync/pull", payload)
    }
}
