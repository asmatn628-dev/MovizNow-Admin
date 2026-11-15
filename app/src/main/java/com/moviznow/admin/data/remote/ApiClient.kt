package com.moviznow.admin.data.remote

import com.moviznow.admin.BuildConfig
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.BankEmailPreview
import com.moviznow.admin.data.model.CatalogPostItem
import com.moviznow.admin.data.model.ExtractedLinkCandidate
import com.moviznow.admin.data.model.GmailStatusResult
import com.moviznow.admin.data.model.GoogleContactPerson
import com.moviznow.admin.data.model.LinkCheckCandidate
import com.moviznow.admin.data.model.LinkCheckResult
import com.moviznow.admin.data.model.Season
import com.moviznow.admin.data.model.Episode
import com.moviznow.admin.data.model.SyncDiffItem
import com.moviznow.admin.data.model.SyncDiffSummary
import com.moviznow.admin.data.model.SyncStatusResult
import com.moviznow.admin.data.model.TelegramDownloadResult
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
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private var baseUrl: String = BuildConfig.API_BASE_URL.trimEnd('/')

    fun setBaseUrl(url: String) {
        if (url.isNotBlank()) {
            baseUrl = url.trim().trimEnd('/')
        }
    }

    fun getBaseUrl(): String = baseUrl

    suspend fun postJson(
        path: String,
        body: JSONObject,
        headers: Map<String, String> = emptyMap()
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        try {
            val url = if (path.startsWith("http")) path else "$baseUrl$path"
            val builder = Request.Builder()
                .url(url)
                .post(body.toString().toRequestBody(jsonMediaType))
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

    suspend fun patchJson(
        path: String,
        body: JSONObject,
        headers: Map<String, String> = emptyMap()
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        try {
            val url = if (path.startsWith("http")) path else "$baseUrl$path"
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
            val url = if (path.startsWith("http")) path else "$baseUrl$path"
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

    suspend fun sendMovieEmailNotification(
        movieTitle: String,
        moviePoster: String,
        movieDescription: String,
        contentId: String,
        contentType: String,
        year: Int?,
        quality: String?,
        recipientEmails: List<String>,
        targetUserIds: List<String> = emptyList()
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("movieTitle", movieTitle)
            put("title", movieTitle)
            put("posterUrl", moviePoster)
            put("moviePoster", moviePoster)
            put("description", movieDescription)
            put("movieDescription", movieDescription)
            put("contentId", contentId)
            put("contentType", contentType)
            if (year != null && year > 0) put("year", year)
            if (!quality.isNullOrBlank()) put("quality", quality)
            put("recipientEmails", JSONArray(recipientEmails))
            if (targetUserIds.isNotEmpty()) put("targetUserIds", JSONArray(targetUserIds))
        }
        return postJson("/api/email/send-movie-notification", payload)
    }

    suspend fun testSmtpSettings(toEmail: String): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("to", toEmail.trim())
            put("testEmail", toEmail.trim())
        }
        return postJson("/api/email/test-smtp", payload)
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

    // ==================== ORDERS, GMAIL & GOOGLE CONTACTS ====================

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
                targetEmail = json.optString("targetEmail").takeIf { it.isNotBlank() && it != "null" },
                messagesTotal = if (json.has("messagesTotal") && !json.isNull("messagesTotal")) json.optInt("messagesTotal") else null,
                lastUpdated = json.optString("lastUpdated").takeIf { it.isNotBlank() && it != "null" },
                errorDetail = json.optString("errorDetail").takeIf { it.isNotBlank() && it != "null" },
                clientId = json.optString("clientId").takeIf { it.isNotBlank() && it != "null" },
                clientSecret = json.optString("clientSecret").takeIf { it.isNotBlank() && it != "null" },
                hasRefreshToken = json.optBoolean("hasRefreshToken", false)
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

    suspend fun disconnectGmail(): Result<JSONObject> =
        postJson("/api/orders/disconnect-gmail", JSONObject())

    suspend fun exchangeOauthCode(
        code: String,
        redirectUri: String? = null,
        clientId: String? = null,
        clientSecret: String? = null,
        scopes: String? = null
    ): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("code", code.trim())
            if (!redirectUri.isNullOrBlank()) put("redirectUri", redirectUri.trim())
            if (!clientId.isNullOrBlank()) put("clientId", clientId.trim())
            if (!clientSecret.isNullOrBlank()) put("clientSecret", clientSecret.trim())
            if (!scopes.isNullOrBlank()) put("scopes", scopes.trim())
        }
        return postJson("/api/orders/exchange-oauth-code", payload)
    }

    suspend fun refreshContactsToken(): Result<JSONObject> =
        postJson("/api/orders/refresh-contacts-token", JSONObject())

    suspend fun fetchAllGoogleContacts(accessToken: String): Result<List<GoogleContactPerson>> =
        withContext(Dispatchers.IO) {
            try {
                val out = mutableListOf<GoogleContactPerson>()
                var pageToken: String? = null
                do {
                    val base = "https://people.googleapis.com/v1/people/me/connections" +
                        "?personFields=names,phoneNumbers,emailAddresses,birthdays,biographies,photos&pageSize=1000"
                    val url = if (!pageToken.isNullOrBlank()) "$base&pageToken=${URLEncoder.encode(pageToken, "UTF-8")}" else base
                    val res = getJson(url, mapOf("Authorization" to "Bearer $accessToken")).getOrThrow()
                    val arr = res.optJSONArray("connections") ?: JSONArray()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val names = obj.optJSONArray("names")
                        val displayName = names?.optJSONObject(0)?.optString("displayName")
                            ?: names?.optJSONObject(0)?.optString("givenName").orEmpty()
                        val phonesArr = obj.optJSONArray("phoneNumbers")
                        val phones = (0 until (phonesArr?.length() ?: 0)).mapNotNull { idx ->
                            phonesArr?.optJSONObject(idx)?.optString("value")?.takeIf { it.isNotBlank() }
                        }
                        val emailsArr = obj.optJSONArray("emailAddresses")
                        val emails = (0 until (emailsArr?.length() ?: 0)).mapNotNull { idx ->
                            emailsArr?.optJSONObject(idx)?.optString("value")?.takeIf { it.isNotBlank() }
                        }
                        val bio = obj.optJSONArray("biographies")?.optJSONObject(0)?.optString("value")
                        val photo = obj.optJSONArray("photos")?.optJSONObject(0)?.optString("url")
                        val bdayObj = obj.optJSONArray("birthdays")?.optJSONObject(0)?.optJSONObject("date")
                        val birthday = if (bdayObj != null) {
                            String.format(
                                Locale.US, "%04d-%02d-%02d",
                                bdayObj.optInt("year", 2000),
                                bdayObj.optInt("month", 1),
                                bdayObj.optInt("day", 1)
                            )
                        } else null

                        out.add(
                            GoogleContactPerson(
                                resourceName = obj.optString("resourceName"),
                                etag = obj.optString("etag"),
                                displayName = displayName,
                                phoneNumbers = phones,
                                emailAddresses = emails,
                                biography = bio,
                                birthday = birthday,
                                photoUrl = photo
                            )
                        )
                    }
                    pageToken = res.optString("nextPageToken").takeIf { it.isNotBlank() && it != "null" }
                } while (pageToken != null)
                Result.success(out)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun getOrCreateContactGroup(groupName: String, accessToken: String): String? {
        val headers = mapOf("Authorization" to "Bearer $accessToken")
        val listRes = getJson("https://people.googleapis.com/v1/contactGroups?pageSize=1000", headers).getOrNull()
        val groups = listRes?.optJSONArray("contactGroups")
        if (groups != null) {
            for (i in 0 until groups.length()) {
                val g = groups.optJSONObject(i) ?: continue
                if (g.optString("name") == groupName || g.optString("formattedName") == groupName) {
                    return g.optString("resourceName")
                }
            }
        }
        val body = JSONObject().put("contactGroup", JSONObject().put("name", groupName))
        val created = postJson("https://people.googleapis.com/v1/contactGroups", body, headers).getOrNull()
        return created?.optString("resourceName")?.takeIf { it.isNotBlank() }
    }

    suspend fun upsertGoogleContact(
        accessToken: String,
        existing: GoogleContactPerson?,
        formattedName: String,
        phone: String,
        email: String?,
        note: String,
        groupResourceName: String?
    ): Result<JSONObject> {
        val headers = mapOf("Authorization" to "Bearer $accessToken")
        val person = JSONObject().apply {
            put("names", JSONArray().put(JSONObject().put("givenName", formattedName)))
            put("phoneNumbers", JSONArray().put(JSONObject().put("value", phone).put("type", "mobile")))
            if (!email.isNullOrBlank() && !email.endsWith("@moviznow.com")) {
                put("emailAddresses", JSONArray().put(JSONObject().put("value", email)))
            }
            if (note.isNotBlank()) {
                put("biographies", JSONArray().put(JSONObject().put("value", note).put("contentType", "TEXT_PLAIN")))
            }
            if (!groupResourceName.isNullOrBlank()) {
                put(
                    "memberships",
                    JSONArray().put(
                        JSONObject().put(
                            "contactGroupMembership",
                            JSONObject().put("contactGroupResourceName", groupResourceName)
                        )
                    )
                )
            }
        }
        return if (existing == null || existing.resourceName.isBlank()) {
            postJson("https://people.googleapis.com/v1/people:createContact", person, headers)
        } else {
            person.put("etag", existing.etag)
            val fields = if (!groupResourceName.isNullOrBlank()) {
                "names,phoneNumbers,emailAddresses,biographies,memberships"
            } else {
                "names,phoneNumbers,emailAddresses,biographies"
            }
            patchJson(
                "https://people.googleapis.com/v1/${existing.resourceName}:updateContact?updatePersonFields=$fields",
                person,
                headers
            )
        }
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

    suspend fun extractHubCloudDirectLink(url: String): Result<JSONObject> {
        val payload = JSONObject().apply {
            put("url", ChunkCodec.normalizeHubcloudDomain(url.trim()))
        }
        return postJson("/api/hubcloud/direct-link", payload)
    }

    suspend fun scrapeProviderPosts(
        provider: String,
        domain: String,
        query: String = "",
        page: Int = 1
    ): Result<List<CatalogPostItem>> {
        val cleanDomain = domain.trimEnd('/')
        val qEnc = URLEncoder.encode(query.trim(), "UTF-8")
        val targetUrl = when (provider.lowercase(Locale.US)) {
            "filmygo" -> if (query.isNotBlank()) "$cleanDomain/site-search.html?to-search=$qEnc&to-page=$page" else "$cleanDomain/page/$page"
            "moviesdrive" -> if (query.isNotBlank()) "$cleanDomain/search.html?q=$qEnc&page=$page" else "$cleanDomain/page/$page"
            "hdhub4u" -> if (query.isNotBlank()) "$cleanDomain/search.html?q=$qEnc&page=$page" else "$cleanDomain/page/$page"
            "skymovies" -> if (query.isNotBlank()) "$cleanDomain/search.php?search=$qEnc&page=$page&cat=All" else "$cleanDomain/page/$page"
            else -> if (query.isNotBlank()) "$cleanDomain/search.html?search=$qEnc&page=$page" else "$cleanDomain/page/$page"
        }
        val endpoint = when (provider.lowercase(Locale.US)) {
            "filmygo" -> "/api/filmygo"
            "moviesdrive" -> "/api/moviesdrive"
            "hdhub4u" -> "/api/hdhub4u"
            "skymovies" -> "/api/skymovieshd"
            else -> "/api/filmyfly"
        }
        val urlParam = URLEncoder.encode(targetUrl, "UTF-8")
        val extra = if (provider.equals("filmyfly", true) && query.isNotBlank()) "&search=$qEnc" else ""
        return getJson("$endpoint?url=$urlParam$extra").map { json ->
            val arr = json.optJSONArray("posts") ?: JSONArray()
            (0 until arr.length()).mapNotNull { i ->
                val p = arr.optJSONObject(i) ?: return@mapNotNull null
                val title = p.optString("title")
                val postUrl = p.optString("url")
                if (title.isBlank() || postUrl.isBlank()) return@mapNotNull null
                val (_, yr) = ChunkCodec.extractTitleAndYear(title)
                CatalogPostItem(
                    title = title,
                    url = postUrl,
                    poster = p.optString("image").takeIf { it.isNotBlank() && it != "null" },
                    provider = provider,
                    year = yr
                )
            }
        }
    }

    suspend fun scrapeProviderPostLinks(provider: String, postUrl: String): Result<List<ExtractedLinkCandidate>> {
        val endpoint = when (provider.lowercase(Locale.US)) {
            "filmygo" -> "/api/filmygo"
            "moviesdrive" -> "/api/moviesdrive"
            "hdhub4u" -> "/api/hdhub4u"
            "skymovies" -> "/api/skymovieshd"
            else -> "/api/filmyfly"
        }
        val encoded = URLEncoder.encode(postUrl.trim(), "UTF-8")
        return getJson("$endpoint?url=$encoded").map { json ->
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
            lower.contains("howblogs.xyz") -> {
                getJson("/api/howblogs?url=$encoded").getOrNull()?.optString("url")?.takeIf { it.isNotBlank() } ?: url
            }
            lower.contains("filesdl.") -> {
                getJson("/api/filesdl?url=$encoded").getOrNull()?.optString("url")?.takeIf { it.isNotBlank() } ?: url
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
        return getJson("/api/moviesdrive?url=$encoded").map { json ->
            val arr = json.optJSONArray("hits")
                ?: json.optJSONArray("candidates")
                ?: json.optJSONArray("links")
                ?: JSONArray()
            parseHitsArray(arr)
        }
    }

    private fun parseHitsArray(hits: JSONArray?): List<ExtractedLinkCandidate> {
        if (hits == null) return emptyList()
        val out = mutableListOf<ExtractedLinkCandidate>()
        for (i in 0 until hits.length()) {
            val h = hits.optJSONObject(i) ?: continue
            val u = h.optString("url").ifBlank { h.optString("href") }
            if (u.isBlank()) continue
            val rawSize = h.optString("size").takeIf { it.isNotBlank() && it != "null" }.orEmpty()
            val unit = when {
                rawSize.contains("GB", ignoreCase = true) -> "GB"
                rawSize.contains("KB", ignoreCase = true) -> "KB"
                else -> "MB"
            }
            val numSize = rawSize.replace(Regex("[^0-9.]"), "")
            val title = h.optString("file_name").ifBlank { h.optString("label") }.ifBlank { h.optString("text") }.ifBlank { "File ${i + 1}" }
            val seasonMatch = Regex("""(?:S|Season\s*)0?(\d+)""", RegexOption.IGNORE_CASE).find(title)
            val epMatch = Regex("""(?:E|Ep|Episode\s*)0?(\d+)""", RegexOption.IGNORE_CASE).find(title)
            val jsonSeason = if (h.has("season") && !h.isNull("season")) h.optInt("season") else null
            val jsonEp = if (h.has("episode") && !h.isNull("episode")) h.optInt("episode") else null
            out.add(
                ExtractedLinkCandidate(
                    title = title,
                    url = u,
                    size = numSize,
                    unit = unit,
                    quality = h.optString("quality").takeIf { it.isNotBlank() && it != "null" },
                    season = jsonSeason ?: seasonMatch?.groupValues?.getOrNull(1)?.toIntOrNull(),
                    episode = jsonEp ?: epMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
                )
            )
        }
        return out
    }

    suspend fun shortenTinyUrl(url: String): Result<String> {
        val encoded = URLEncoder.encode(url.trim(), "UTF-8")
        return getJson("/api/tinyurl?url=$encoded").map { json ->
            val raw = json.optString("raw").trim()
            if (raw.startsWith("http")) raw else throw Exception(json.optString("error").ifBlank { "Invalid TinyURL response" })
        }
    }

    // ==================== METADATA SEARCH (TMDB / IMDB / KINOCHECK / YOUTUBE) ====================

    suspend fun searchTmdb(query: String, type: String = "multi"): Result<List<TmdbSearchResult>> {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val path = when (type) {
            "movie" -> "/api/tmdb/search/movie?query=$encoded&include_adult=false"
            "tv", "series" -> "/api/tmdb/search/tv?query=$encoded&include_adult=false"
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
                val date = if (mediaType == "movie") item.optString("release_date") else item.optString("first_air_date")
                val year = date.take(4).toIntOrNull() ?: 2026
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
                        year = year,
                        overview = item.optString("overview"),
                        posterUrl = posterUrl,
                        backdropUrl = backdropUrl,
                        voteAverage = rating,
                        releaseDate = date
                    )
                )
            }
            out
        }
    }

    suspend fun findTmdbByImdb(imdbIdOrUrl: String): Result<TmdbSearchResult> {
        val imdbId = Regex("""tt\d+""").find(imdbIdOrUrl)?.value ?: imdbIdOrUrl.trim()
        return getJson("/api/tmdb/find/$imdbId?external_source=imdb_id").map { json ->
            val movies = json.optJSONArray("movie_results")
            val tvs = json.optJSONArray("tv_results")
            val isMovie = (movies?.length() ?: 0) > 0
            val item = (if (isMovie) movies?.optJSONObject(0) else tvs?.optJSONObject(0))
                ?: throw Exception("No TMDB match found for $imdbId")
            val date = if (isMovie) item.optString("release_date") else item.optString("first_air_date")
            val posterPath = item.optString("poster_path")
            val backdropPath = item.optString("backdrop_path")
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
                imdbId = imdbId
            )
        }
    }

    suspend fun getTmdbFullDetails(tmdbId: Int, type: String): Result<TmdbSearchResult> {
        val endpointType = if (type == "series" || type == "tv") "tv" else "movie"
        return getJson("/api/tmdb/$endpointType/$tmdbId?append_to_response=credits,videos,external_ids,watch/providers,keywords,release_dates,content_ratings").map { d ->
            val title = if (endpointType == "movie") d.optString("title") else d.optString("name")
            val date = if (endpointType == "movie") d.optString("release_date") else d.optString("first_air_date")
            val posterPath = d.optString("poster_path")
            val backdropPath = d.optString("backdrop_path")
            val genresArr = d.optJSONArray("genres") ?: JSONArray()
            val genres = (0 until genresArr.length()).mapNotNull { genresArr.optJSONObject(it)?.optString("name")?.takeIf { n -> n.isNotBlank() } }
            val castArr = d.optJSONObject("credits")?.optJSONArray("cast") ?: JSONArray()
            val cast = (0 until minOf(castArr.length(), 10)).mapNotNull { castArr.optJSONObject(it)?.optString("name")?.takeIf { n -> n.isNotBlank() } }
            val countriesArr = d.optJSONArray("production_countries")
            val originArr = d.optJSONArray("origin_country")
            val country = countriesArr?.optJSONObject(0)?.optString("name")?.takeIf { it.isNotBlank() }
                ?: originArr?.optString(0)?.takeIf { it.isNotBlank() }
            val runtimeMins = if (endpointType == "movie") {
                d.optInt("runtime", 0)
            } else {
                d.optJSONArray("episode_run_time")?.optInt(0, 0) ?: 0
            }
            val runtimeStr = if (runtimeMins > 0) {
                val h = runtimeMins / 60
                val m = runtimeMins % 60
                if (h > 0) "${h}h ${m}m" else "${m}m"
            } else null
            val imdbId = d.optJSONObject("external_ids")?.optString("imdb_id")?.takeIf { it.isNotBlank() && it != "null" }
                ?: d.optString("imdb_id").takeIf { it.isNotBlank() && it != "null" }

            val videosArr = d.optJSONObject("videos")?.optJSONArray("results") ?: JSONArray()
            var trailerUrl: String? = null
            var trailerTitle: String? = null
            for (i in 0 until videosArr.length()) {
                val v = videosArr.optJSONObject(i) ?: continue
                if (v.optString("site").equals("YouTube", true) &&
                    (v.optString("type").equals("Trailer", true) || v.optString("type").equals("Teaser", true))
                ) {
                    val key = v.optString("key")
                    if (key.isNotBlank()) {
                        trailerUrl = "https://www.youtube.com/watch?v=$key"
                        trailerTitle = v.optString("name")
                        if (v.optString("type").equals("Trailer", true)) break
                    }
                }
            }

            val spokenArr = d.optJSONArray("spoken_languages") ?: JSONArray()
            val langs = (0 until spokenArr.length()).mapNotNull {
                spokenArr.optJSONObject(it)?.optString("english_name")?.takeIf { s -> s.isNotBlank() }
            }

            val networksArr = d.optJSONArray("networks")
            val ott = networksArr?.optJSONObject(0)?.optString("name")?.takeIf { it.isNotBlank() }

            TmdbSearchResult(
                id = tmdbId,
                title = title,
                type = if (endpointType == "tv") "series" else "movie",
                year = date.take(4).toIntOrNull() ?: 2026,
                overview = d.optString("overview"),
                posterUrl = if (posterPath.isNotBlank()) "https://image.tmdb.org/t/p/w500$posterPath" else "",
                backdropUrl = if (backdropPath.isNotBlank()) "https://image.tmdb.org/t/p/original$backdropPath" else null,
                voteAverage = String.format(Locale.US, "%.1f", d.optDouble("vote_average", 0.0)),
                releaseDate = date,
                imdbId = imdbId,
                runtime = runtimeStr,
                country = country,
                genres = genres,
                cast = cast,
                languages = langs,
                ottPlatform = ott,
                trailerUrl = trailerUrl,
                trailerTitle = trailerTitle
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
                val detailRes = getJson("/api/tmdb/tv/$tmdbId/season/$sn").getOrNull()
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
                            isUpcoming = true,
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
                        episodes = episodes,
                        isUpcoming = true,
                        airDate = sAir
                    )
                )
            }
            out
        }
    }

    suspend fun fetchKinocheckTrailer(tmdbId: Int, type: String): Pair<String, String>? {
        val seg = if (type == "series" || type == "tv") "shows" else "movies"
        val res = getJson("https://api.kinocheck.com/$seg?tmdb_id=$tmdbId").getOrNull() ?: return null
        val trailer = res.optJSONObject("trailer") ?: return null
        val ytId = trailer.optString("youtube_video_id")
        if (ytId.isBlank()) return null
        return "https://www.youtube.com/watch?v=$ytId" to trailer.optString("title", "Official Trailer")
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
}
