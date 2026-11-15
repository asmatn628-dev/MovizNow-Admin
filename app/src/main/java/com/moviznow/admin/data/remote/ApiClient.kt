package com.moviznow.admin.data.remote

import com.moviznow.admin.BuildConfig
import com.moviznow.admin.data.model.BankEmailPreview
import com.moviznow.admin.data.model.EmailSettingsConfig
import com.moviznow.admin.data.model.ExtractedLinkCandidate
import com.moviznow.admin.data.model.GmailStatusResult
import com.moviznow.admin.data.model.SyncDiffItem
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
                    Result.failure(Exception("${res.code}: $errMsg"))
                } else {
                    Result.success(json)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun requestJsonWithBearer(
        method: String,
        url: String,
        bearerToken: String,
        body: JSONObject? = null
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        try {
            val builder = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $bearerToken")
                .header("Accept", "application/json")
            when (method.uppercase(Locale.US)) {
                "GET" -> builder.get()
                "POST" -> builder.post((body ?: JSONObject()).toString().toRequestBody(jsonMediaType))
                "PATCH" -> builder.patch((body ?: JSONObject()).toString().toRequestBody(jsonMediaType))
                "DELETE" -> builder.delete()
                else -> builder.get()
            }
            client.newCall(builder.build()).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                val json = try {
                    if (raw.trim().startsWith("{")) JSONObject(raw)
                    else JSONObject().put("raw", raw)
                } catch (_: Exception) {
                    JSONObject().put("raw", raw)
                }
                if (!res.isSuccessful) {
                    val errMsg = json.optJSONObject("error")?.optString("message")
                        ?: json.optString("error").takeIf { it.isNotBlank() }
                        ?: json.optString("message").takeIf { it.isNotBlank() }
                        ?: raw.take(180).ifBlank { "HTTP ${res.code}" }
                    Result.failure(Exception("${res.code}: $errMsg"))
                } else {
                    Result.success(json)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun refreshContactsToken(): Result<JSONObject> {
        return postJson("/api/orders/refresh-contacts-token", JSONObject())
    }

    suspend fun updateGoogleContactPhoto(
        resourceName: String,
        photoUrl: String,
        accessToken: String
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("resourceName", resourceName)
            put("photoUrl", photoUrl)
            put("accessToken", accessToken)
        }
        return postJson("/api/contacts/update-photo", payload)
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

    suspend fun disconnectGmail(): Result<JSONObject> {
        return postJson("/api/orders/disconnect-gmail", JSONObject())
    }

    suspend fun testSmtp(
        emailSettings: EmailSettingsConfig,
        fallbackRecipient: String? = null
    ): Result<JSONObject> {
        val recipient = emailSettings.senderEmail.trim()
            .ifBlank { emailSettings.smtpUser.trim() }
            .ifBlank { fallbackRecipient?.trim().orEmpty() }
        val payload = JSONObject().apply {
            put("resendApiKey", emailSettings.resendApiKey.trim())
            put("host", emailSettings.smtpHost.trim())
            put("port", emailSettings.smtpPort)
            put("secure", emailSettings.smtpSecure)
            put("user", emailSettings.smtpUser.trim())
            put("pass", emailSettings.smtpPass)
            put("senderName", emailSettings.senderName.trim())
            put("senderEmail", emailSettings.senderEmail.trim())
            put("recipientEmail", recipient)
        }
        return postJson("/api/email/test-smtp", payload)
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

    suspend fun shortenTinyUrl(url: String, aliasPrefix: String? = null): Result<String> {
        val encoded = URLEncoder.encode(url.trim(), "UTF-8")
        if (!aliasPrefix.isNullOrBlank()) {
            val randomSuffix = java.util.UUID.randomUUID().toString().replace("-", "").take(6)
            val alias = URLEncoder.encode("${aliasPrefix}_$randomSuffix", "UTF-8")
            val aliased = getJson("/api/tinyurl?url=$encoded&alias=$alias")
            val aliasedRaw = aliased.getOrNull()?.optString("raw")?.trim().orEmpty()
            if (aliasedRaw.startsWith("http") && !aliasedRaw.lowercase().contains("<html")) {
                return Result.success(aliasedRaw)
            }
        }
        return getJson("/api/tinyurl?url=$encoded").map { json ->
            val raw = json.optString("raw").trim()
            if (raw.startsWith("http") && !raw.lowercase().contains("<html")) raw
            else throw Exception(json.optString("error").ifBlank { "Invalid TinyURL response" })
        }
    }

    suspend fun resolveTelegramUrl(url: String): Result<String> {
        val encoded = URLEncoder.encode(url.trim(), "UTF-8")
        return getJson("/api/resolve-tg?url=$encoded").map { json ->
            val resolved = json.optString("url").trim()
            if (resolved.isNotBlank()) resolved else throw Exception(json.optString("error").ifBlank { "No Telegram link found" })
        }
    }

    suspend fun extractDirectLinkFast(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        val lower = trimmed.lowercase(Locale.US)
        val isExtractable = lower.contains("hubcloud") || lower.contains("vcloud") ||
            lower.contains("gdflix") || lower.contains("hubdrive") || lower.contains("gamerxyt") ||
            lower.contains("filepress") || lower.contains("hubcdn")
        if (trimmed.isBlank() || !isExtractable) return trimmed

        val payload = JSONObject().apply {
            put("url", trimmed)
            put("force", true)
        }
        val res = postJson("/api/hubcloud/direct-link", payload).getOrNull() ?: return trimmed
        var direct = res.optString("url").trim()
        if (direct.isBlank() || direct == trimmed || direct.lowercase(Locale.US).contains("hubcloud")) {
            val candidates = res.optJSONArray("candidates")
            if (candidates != null && candidates.length() > 0) {
                var pixelCandidate: String? = null
                var otherCandidate: String? = null
                for (i in 0 until candidates.length()) {
                    val c = candidates.optJSONObject(i) ?: continue
                    val href = c.optString("href").trim()
                    val text = c.optString("text").lowercase(Locale.US)
                    if (href.isBlank()) continue
                    if (href.contains("pixeldrain", ignoreCase = true) || text.contains("pixel")) {
                        pixelCandidate = href
                        break
                    }
                    if (!href.contains("hubcloud", ignoreCase = true) && otherCandidate == null) {
                        otherCandidate = href
                    }
                }
                direct = pixelCandidate ?: otherCandidate ?: direct
            }
        }
        return if (direct.isNotBlank() && !direct.lowercase(Locale.US).contains("<html")) direct else trimmed
    }

    suspend fun fetchKinocheckTrailer(tmdbId: Int, type: String): String? = withContext(Dispatchers.IO) {
        try {
            val endpoint = if (type == "series" || type == "tv") "shows" else "movies"
            val res = getJson("https://api.kinocheck.de/$endpoint?tmdb_id=$tmdbId&language=en").getOrNull()
                ?: return@withContext null
            val trailerObj = res.optJSONObject("trailer") ?: return@withContext null
            val ytId = trailerObj.optString("youtube_video_id").trim()
            if (ytId.isNotBlank()) "https://www.youtube.com/watch?v=$ytId" else null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fetchTmdbDetailsFull(
        tmdbId: Int,
        type: String,
        includeSeasons: Boolean = true
    ): Result<com.moviznow.admin.data.model.TmdbDetailedMetadata> = withContext(Dispatchers.IO) {
        try {
            val mediaPath = if (type == "series" || type == "tv") "tv" else "movie"
            val detailsJson = getJson(
                "/api/tmdb/$mediaPath/$tmdbId?append_to_response=credits,videos,external_ids,alternative_titles,translations,watch/providers,release_dates,content_ratings"
            ).getOrThrow()

            val title = detailsJson.optString("title").ifBlank { detailsJson.optString("name") }
            val releaseDate = detailsJson.optString("release_date").ifBlank { detailsJson.optString("first_air_date") }
            val year = releaseDate.take(4).toIntOrNull() ?: 2026
            val overview = detailsJson.optString("overview")
            val posterPath = detailsJson.optString("poster_path")
            val posterUrl = if (posterPath.isNotBlank()) "https://image.tmdb.org/t/p/w500$posterPath" else ""
            val backdropPath = detailsJson.optString("backdrop_path")
            val backdropUrl = if (backdropPath.isNotBlank()) "https://image.tmdb.org/t/p/original$backdropPath" else ""

            val originalTitle = detailsJson.optString("original_title").ifBlank { detailsJson.optString("original_name") }
            val secondTitle = originalTitle.takeIf {
                it.isNotBlank() && !it.equals(title, ignoreCase = true) && it.all { ch -> ch.code < 256 }
            }

            val castList = mutableListOf<String>()
            val castArr = detailsJson.optJSONObject("credits")?.optJSONArray("cast")
            if (castArr != null) {
                for (i in 0 until minOf(10, castArr.length())) {
                    val actorName = castArr.optJSONObject(i)?.optString("name")?.trim()
                    if (!actorName.isNullOrBlank()) castList.add(actorName)
                }
            }

            val genreNames = mutableListOf<String>()
            val gArr = detailsJson.optJSONArray("genres")
            if (gArr != null) {
                for (i in 0 until gArr.length()) {
                    val gn = gArr.optJSONObject(i)?.optString("name")?.trim()
                    if (!gn.isNullOrBlank()) genreNames.add(gn)
                }
            }

            val country = detailsJson.optJSONArray("production_countries")?.optJSONObject(0)?.optString("name")
                ?.takeIf { it.isNotBlank() }
                ?: detailsJson.optJSONArray("origin_country")?.optString(0)?.takeIf { it.isNotBlank() }

            val runtimeMinutes = detailsJson.optInt("runtime", 0).let { rt ->
                if (rt > 0) rt else detailsJson.optJSONArray("episode_run_time")?.optInt(0, 0) ?: 0
            }
            val runtime = if (runtimeMinutes > 0) "$runtimeMinutes min" else null

            val imdbId = detailsJson.optJSONObject("external_ids")?.optString("imdb_id")?.takeIf { it.isNotBlank() && it != "null" }
            val imdbLink = imdbId?.let { "https://www.imdb.com/title/$it/" }

            var ottPlatform: String? = null
            val wpResults = detailsJson.optJSONObject("watch/providers")?.optJSONObject("results")
            for (region in listOf("IN", "PK", "US", "GB")) {
                val flatrate = wpResults?.optJSONObject(region)?.optJSONArray("flatrate")
                if (flatrate != null && flatrate.length() > 0) {
                    val pName = flatrate.optJSONObject(0)?.optString("provider_name")?.trim()
                    if (!pName.isNullOrBlank()) {
                        ottPlatform = pName
                        break
                    }
                }
            }
            if (ottPlatform == null && mediaPath == "tv") {
                ottPlatform = detailsJson.optJSONArray("networks")?.optJSONObject(0)?.optString("name")?.takeIf { it.isNotBlank() }
            }

            var trailerUrl = ""
            val vArr = detailsJson.optJSONObject("videos")?.optJSONArray("results")
            if (vArr != null) {
                var fallbackKey: String? = null
                for (i in 0 until vArr.length()) {
                    val v = vArr.optJSONObject(i) ?: continue
                    if (!v.optString("site").equals("YouTube", ignoreCase = true)) continue
                    val key = v.optString("key")
                    if (key.isBlank()) continue
                    val vType = v.optString("type")
                    val official = v.optBoolean("official", false)
                    if (vType.equals("Trailer", ignoreCase = true) && official) {
                        trailerUrl = "https://www.youtube.com/watch?v=$key"
                        break
                    }
                    if (vType.equals("Trailer", ignoreCase = true) && fallbackKey == null) {
                        fallbackKey = key
                    } else if (fallbackKey == null) {
                        fallbackKey = key
                    }
                }
                if (trailerUrl.isBlank() && fallbackKey != null) {
                    trailerUrl = "https://www.youtube.com/watch?v=$fallbackKey"
                }
            }
            if (trailerUrl.isBlank()) {
                trailerUrl = fetchKinocheckTrailer(tmdbId, mediaPath).orEmpty()
            }
            if (trailerUrl.isBlank() && title.isNotBlank()) {
                val yt = searchYoutube("$title $year official trailer").getOrNull()
                trailerUrl = yt?.optString("url").orEmpty()
            }

            var imdbRating: String? = null
            if (imdbId != null) {
                val imdbRes = fetchImdb(imdbId).getOrNull()
                val ratingNum = imdbRes?.optJSONObject("rating")?.optDouble("aggregateRating", 0.0)
                    ?: imdbRes?.optDouble("rating", 0.0)
                    ?: 0.0
                if (ratingNum > 0.0) {
                    imdbRating = String.format(Locale.US, "%.1f/10", ratingNum)
                }
            }
            if (imdbRating == null) {
                val voteAvg = detailsJson.optDouble("vote_average", 0.0)
                if (voteAvg > 0.0) imdbRating = String.format(Locale.US, "%.1f/10", voteAvg)
            }

            val parsedSeasons = mutableListOf<com.moviznow.admin.data.model.Season>()
            if (includeSeasons && mediaPath == "tv") {
                val sArr = detailsJson.optJSONArray("seasons")
                if (sArr != null) {
                    for (i in 0 until minOf(15, sArr.length())) {
                        val sObj = sArr.optJSONObject(i) ?: continue
                        val sNum = sObj.optInt("season_number", 0)
                        if (sNum <= 0) continue
                        val sDetail = getJson("/api/tmdb/tv/$tmdbId/season/$sNum").getOrNull()
                        val sAirDate = (sDetail?.optString("air_date") ?: sObj.optString("air_date")).takeIf { it.isNotBlank() && it != "null" }
                        val sYear = sAirDate?.take(4)?.toIntOrNull()
                        val epsList = mutableListOf<com.moviznow.admin.data.model.Episode>()
                        val epArr = sDetail?.optJSONArray("episodes")
                        if (epArr != null) {
                            for (eIdx in 0 until epArr.length()) {
                                val eObj = epArr.optJSONObject(eIdx) ?: continue
                                val eNum = eObj.optInt("episode_number", eIdx + 1)
                                val eAirDate = eObj.optString("air_date").takeIf { it.isNotBlank() && it != "null" }
                                val eRuntime = eObj.optInt("runtime", 0)
                                val isFuture = isFutureDateString(eAirDate)
                                epsList.add(
                                    com.moviznow.admin.data.model.Episode(
                                        id = "e$eNum",
                                        episodeNumber = eNum,
                                        title = eObj.optString("name").ifBlank { "Episode $eNum" },
                                        description = eObj.optString("overview"),
                                        duration = if (eRuntime > 0) "${eRuntime}m" else "",
                                        airDate = eAirDate,
                                        isUpcoming = isFuture,
                                        links = emptyList()
                                    )
                                )
                            }
                        }
                        parsedSeasons.add(
                            com.moviznow.admin.data.model.Season(
                                id = "s$sNum",
                                seasonNumber = sNum,
                                title = sObj.optString("name").ifBlank { "Season $sNum" },
                                year = sYear,
                                airDate = sAirDate,
                                isUpcoming = isFutureDateString(sAirDate),
                                episodes = epsList
                            )
                        )
                    }
                }
            }

            Result.success(
                com.moviznow.admin.data.model.TmdbDetailedMetadata(
                    tmdbId = tmdbId,
                    title = title,
                    secondTitle = secondTitle,
                    type = if (mediaPath == "tv") "series" else "movie",
                    year = year,
                    releaseDate = releaseDate,
                    overview = overview,
                    posterUrl = posterUrl,
                    backdropUrl = backdropUrl,
                    trailerUrl = trailerUrl,
                    imdbId = imdbId,
                    imdbLink = imdbLink,
                    imdbRating = imdbRating,
                    runtime = runtime,
                    country = country,
                    ottPlatform = ottPlatform,
                    cast = castList,
                    genreNames = genreNames,
                    seasons = parsedSeasons
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun isFutureDateString(dateStr: String?): Boolean {
        if (dateStr.isNullOrBlank()) return false
        return try {
            val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val parsed = fmt.parse(dateStr.take(10)) ?: return false
            parsed.time > System.currentTimeMillis()
        } catch (_: Exception) {
            false
        }
    }

    suspend fun sendMovieEmailNotification(
        contentId: String,
        title: String,
        secondTitle: String?,
        posterUrl: String,
        description: String,
        year: Int,
        type: String,
        customMessage: String,
        targetEmails: List<String>
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("contentId", contentId)
            put("title", title)
            if (!secondTitle.isNullOrBlank()) put("secondTitle", secondTitle)
            put("posterUrl", posterUrl)
            put("description", description)
            put("year", year)
            put("type", type)
            put("customMessage", customMessage)
            put("appUrl", baseUrl)
            if (targetEmails.isNotEmpty()) put("targetEmails", JSONArray(targetEmails))
            put("isManual", true)
        }
        return postJson("/api/email/send-movie-notification", payload)
    }

    suspend fun triggerGithubWorkflowDispatch(
        repo: String,
        pat: String,
        ref: String = "main"
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().apply { put("ref", ref) }
            val req = Request.Builder()
                .url("https://api.github.com/repos/${repo.trim()}/actions/workflows/daily-export.yml/dispatches")
                .post(body.toString().toRequestBody(jsonMediaType))
                .header("Accept", "application/vnd.github.v3+json")
                .header("Authorization", "Bearer ${pat.trim()}")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    val raw = res.body?.string().orEmpty()
                    Result.failure(Exception("GitHub ${res.code}: ${raw.take(180)}"))
                } else {
                    Result.success(Unit)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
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
                val diffItems = mutableListOf<SyncDiffItem>()
                for (i in 0 until arr.length()) {
                    val itemObj = arr.optJSONObject(i) ?: continue
                    val type = itemObj.optString("type")
                    when (type) {
                        "missing_in_target" -> missingTarget++
                        "missing_in_source" -> missingSource++
                        "different" -> different++
                    }
                    val itemId = itemObj.optString("id").ifBlank { "item_$i" }
                    val itemTitle = itemObj.optString("title")
                        .ifBlank { itemObj.optString("name") }
                        .ifBlank { itemId }
                    val srcJsonStr = when (val src = itemObj.opt("sourceData")) {
                        is JSONObject -> src.toString(2)
                        is JSONArray -> src.toString(2)
                        null, JSONObject.NULL -> ""
                        else -> src.toString()
                    }
                    val tgtJsonStr = when (val tgt = itemObj.opt("targetData")) {
                        is JSONObject -> tgt.toString(2)
                        is JSONArray -> tgt.toString(2)
                        null, JSONObject.NULL -> ""
                        else -> tgt.toString()
                    }
                    diffItems.add(
                        SyncDiffItem(
                            id = itemId,
                            title = itemTitle,
                            type = type,
                            sourceJson = srcJsonStr,
                            targetJson = tgtJsonStr
                        )
                    )
                }
                out.add(
                    SyncDiffSummary(
                        collection = colName,
                        missingInTarget = missingTarget,
                        missingInSource = missingSource,
                        different = different,
                        items = diffItems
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
                val specObj = JSONObject()
                specificIds.forEach { (col, ids) ->
                    if (ids.isNotEmpty()) specObj.put(col, JSONArray(ids))
                }
                if (specObj.length() > 0) put("specificIds", specObj)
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
                val specObj = JSONObject()
                specificIds.forEach { (col, ids) ->
                    if (ids.isNotEmpty()) specObj.put(col, JSONArray(ids))
                }
                if (specObj.length() > 0) put("specificIds", specObj)
            }
        }
        return postJson("/api/sync/pull", payload)
    }
}
