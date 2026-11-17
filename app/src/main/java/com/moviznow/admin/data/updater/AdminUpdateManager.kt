package com.moviznow.admin.data.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import com.moviznow.admin.BuildConfig
import com.moviznow.admin.data.model.AdminUpdateInfo
import com.moviznow.admin.data.security.GitHubAuthSecurity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit

class AdminUpdateManager(private val context: Context) {

    private val prefs = context.getSharedPreferences("moviznow_admin_updater_prefs", Context.MODE_PRIVATE)

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    companion object {
        private const val TAG = "AdminUpdateManager"
        const val DEFAULT_VERSION_URL = "https://raw.githubusercontent.com/moviznow/MovizNow/main/admin/apk-version.json"
        private const val KEY_CUSTOM_VERSION_URL = "custom_admin_version_url"
        private const val KEY_LAST_UPDATE_CHECK = "last_admin_update_check"
        private const val KEY_PRODUCTION_BUILD_DATETIME = "admin_production_build_datetime"

        private val HOST_SCRUB_REGEX = Regex(
            pattern = """(?i)(https?://\S+|[\w.-]*github[\w.-]*|asmatullah-dev|asmatn628-dev|moviznow-dt|moviznow/moviznow)"""
        )

        fun sanitizeErrorText(
            rawMessage: String?,
            fallback: String = "Unable to connect to cloud server. Please check your internet connection."
        ): String {
            val msg = rawMessage?.trim().orEmpty()
            if (msg.isBlank()) return fallback
            val lower = msg.lowercase(Locale.ROOT)
            return when {
                lower.contains("unable to resolve host") || lower.contains("no address associated with hostname") ->
                    "Unable to reach cloud server. Please check your internet connection."
                lower.contains("failed to connect to") || lower.contains("connection refused") ->
                    "Failed to connect to cloud server. Please try again."
                lower.contains("timed out") || lower.contains("timeout") ->
                    "Connection to cloud server timed out. Please try again."
                lower.contains("ssl") || lower.contains("handshake") || lower.contains("cert") ->
                    "Secure connection to cloud server failed. Please try again."
                HOST_SCRUB_REGEX.containsMatchIn(msg) -> {
                    val scrubbed = HOST_SCRUB_REGEX.replace(msg, "cloud server")
                        .replace(Regex("""\s{2,}"""), " ")
                        .trim()
                    scrubbed.ifBlank { fallback }
                }
                else -> msg
            }
        }

        fun sanitizeErrorMessage(
            error: Throwable?,
            fallback: String = "Unable to connect to cloud server. Please check your internet connection."
        ): String {
            if (error == null) return fallback
            return when (error) {
                is java.net.UnknownHostException -> "Unable to reach cloud server. Please check your internet connection."
                is java.net.ConnectException -> "Failed to connect to cloud server. Please try again."
                is java.net.SocketTimeoutException -> "Connection to cloud server timed out. Please try again."
                is javax.net.ssl.SSLException -> "Secure connection to cloud server failed. Please try again."
                else -> sanitizeErrorText(error.localizedMessage ?: error.message, fallback)
            }
        }

        fun withCacheBuster(url: String): String {
            val trimmed = url.trim()
            val separator = if (trimmed.contains("?")) "&" else "?"
            return "${trimmed}${separator}_cb=${System.currentTimeMillis()}"
        }

        fun toUncachedGitHubApiUrl(rawUrl: String): String? {
            val cleanUrl = rawUrl.trim().substringBefore("?")
            val prefix = "https://raw.githubusercontent.com/"
            if (!cleanUrl.startsWith(prefix, ignoreCase = true)) return null
            val remainder = cleanUrl.substring(prefix.length)
            val parts = remainder.split("/", limit = 4)
            if (parts.size < 4) return null
            val owner = parts[0]
            val repo = parts[1]
            val branch = parts[2]
            val filePath = parts[3]
            return "https://api.github.com/repos/$owner/$repo/contents/$filePath?ref=$branch&_cb=${System.currentTimeMillis()}"
        }

        fun fetchFreshUrlBody(client: OkHttpClient, targetUrl: String): Result<String> {
            val apiUrl = toUncachedGitHubApiUrl(targetUrl)
            if (apiUrl != null) {
                try {
                    val apiReqBuilder = Request.Builder()
                        .url(apiUrl)
                        .header("Accept", "application/vnd.github.v3.raw")
                        .header("Cache-Control", "no-cache, no-store, must-revalidate")
                        .header("Pragma", "no-cache")
                        .header("Expires", "0")
                        .header("User-Agent", "MovizNow-Admin-Android/${BuildConfig.VERSION_NAME}")

                    if (GitHubAuthSecurity.isAuthorizedTarget(apiUrl)) {
                        apiReqBuilder.header("Authorization", GitHubAuthSecurity.getAuthHeader())
                    }

                    client.newCall(apiReqBuilder.build()).execute().use { response ->
                        if (response.isSuccessful) {
                            val body = response.body?.string()
                            if (!body.isNullOrBlank()) {
                                return Result.success(body)
                            }
                        } else if ((response.code == 401 || response.code == 403 || response.code == 404) &&
                            GitHubAuthSecurity.isAuthorizedTarget(apiUrl) &&
                            GitHubAuthSecurity.hasRemoteOverride()
                        ) {
                            val fallbackReq = Request.Builder()
                                .url(apiUrl)
                                .header("Accept", "application/vnd.github.v3.raw")
                                .header("Cache-Control", "no-cache, no-store, must-revalidate")
                                .header("Pragma", "no-cache")
                                .header("Expires", "0")
                                .header("User-Agent", "MovizNow-Admin-Android/${BuildConfig.VERSION_NAME}")
                                .header("Authorization", GitHubAuthSecurity.getEmbeddedAuthHeader())
                                .build()
                            client.newCall(fallbackReq).execute().use { fallbackRes ->
                                if (fallbackRes.isSuccessful) {
                                    GitHubAuthSecurity.setRemoteToken(null)
                                    val body = fallbackRes.body?.string()
                                    if (!body.isNullOrBlank()) {
                                        return Result.success(body)
                                    }
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "GitHub API raw fetch fallback for $targetUrl: ${e.message}")
                }
            }

            return try {
                val bustedUrl = withCacheBuster(targetUrl)
                val reqBuilder = Request.Builder()
                    .url(bustedUrl)
                    .header("Cache-Control", "no-cache, no-store, must-revalidate")
                    .header("Pragma", "no-cache")
                    .header("Expires", "0")
                    .header("User-Agent", "MovizNow-Admin-Android/${BuildConfig.VERSION_NAME}")

                if (GitHubAuthSecurity.isAuthorizedTarget(bustedUrl)) {
                    reqBuilder.header("Authorization", GitHubAuthSecurity.getAuthHeader())
                }

                client.newCall(reqBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful) {
                        return Result.failure(Exception("Server error (HTTP ${response.code})"))
                    }
                    val body = response.body?.string()
                        ?: return Result.failure(Exception("Empty response from cloud server"))
                    Result.success(body)
                }
            } catch (e: Exception) {
                Result.failure(Exception(sanitizeErrorMessage(e), e))
            }
        }
    }

    fun getVersionUrl(): String {
        val saved = prefs.getString(KEY_CUSTOM_VERSION_URL, null)?.trim()
        if (saved.isNullOrEmpty() || saved.contains("asmatullah-dev/MovizNow-dt", ignoreCase = true)) {
            if (!saved.isNullOrEmpty()) {
                prefs.edit().remove(KEY_CUSTOM_VERSION_URL).apply()
            }
            return DEFAULT_VERSION_URL
        }
        return saved
    }

    fun getLastUpdateCheckTime(): Long = prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L)

    fun getCachedProductionBuildDateTime(): String =
        prefs.getString(KEY_PRODUCTION_BUILD_DATETIME, null).orEmpty()

    private fun parseBuildDateTimeFromJson(json: JSONObject): String {
        val direct = json.optString("productionBuildDateTime", "")
            .ifBlank { json.optString("builtAtPkt", "") }
            .ifBlank { json.optString("buildDateTime", "") }
            .ifBlank { json.optString("builtAt", "") }
            .ifBlank { json.optString("updatedAt", "") }
            .trim()
        if (direct.isNotBlank()) return direct

        val buildDate = json.optString("buildDate", "").trim()
        val buildTime = json.optString("buildTime", "").trim()
        return listOf(buildDate, buildTime).filter { it.isNotBlank() }.joinToString(" • ")
    }

    suspend fun fetchProductionBuildDateTime(): Result<String> = withContext(Dispatchers.IO) {
        try {
            val bodyResult = fetchFreshUrlBody(client, getVersionUrl())
            val body = bodyResult.getOrElse { return@withContext Result.failure(it) }
            val json = JSONObject(body)
            val buildDateTime = parseBuildDateTimeFromJson(json)
            if (buildDateTime.isNotBlank()) {
                prefs.edit().putString(KEY_PRODUCTION_BUILD_DATETIME, buildDateTime).apply()
            }
            Result.success(buildDateTime)
        } catch (e: Exception) {
            Log.e(TAG, "fetchProductionBuildDateTime failed", e)
            Result.failure(Exception(sanitizeErrorMessage(e), e))
        }
    }

    suspend fun checkForAppUpdate(): Result<AdminUpdateInfo?> = withContext(Dispatchers.IO) {
        try {
            val url = getVersionUrl()
            Log.d(TAG, "Checking for admin updates at $url")

            val bodyResult = fetchFreshUrlBody(client, url)
            val body = bodyResult.getOrElse { return@withContext Result.failure(it) }
            val json = JSONObject(body)

            val resolvedVersionName = json.optString("latestVersionName", "")
                .ifBlank { json.optString("versionName", "") }
                .ifBlank { json.optString("version", "") }
                .trim()
                .removePrefix("v")
                .removePrefix("V")

            val buildDateTime = parseBuildDateTimeFromJson(json)
            if (buildDateTime.isNotBlank()) {
                prefs.edit().putString(KEY_PRODUCTION_BUILD_DATETIME, buildDateTime).apply()
            }

            val updateInfo = AdminUpdateInfo(
                latestVersionCode = json.optInt("latestVersionCode", json.optInt("versionCode", 0)),
                latestVersionName = resolvedVersionName,
                minSupportedVersionCode = json.optInt("minSupportedVersionCode", 1),
                releaseNotes = json.optString("releaseNotes", "Updated MovizNow Admin Android build."),
                apkUrl = json.optString("apkUrl", json.optString("downloadUrl", "")),
                fileName = json.optString("fileName", ""),
                sizeBytes = json.optLong("sizeBytes", 0L),
                size = json.optString("size", ""),
                productionBuildDateTime = buildDateTime,
                mandatory = json.optBoolean("mandatory", json.optBoolean("forceUpdate", false))
            )

            prefs.edit().putLong(KEY_LAST_UPDATE_CHECK, System.currentTimeMillis()).apply()

            if (updateInfo.isUpdateAvailable) {
                Result.success(updateInfo)
            } else {
                Result.success(null)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Admin update check failed", e)
            Result.failure(Exception(sanitizeErrorMessage(e), e))
        }
    }

    suspend fun downloadApk(
        apkUrl: String,
        versionName: String,
        onProgress: (progressFraction: Float, downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        if (apkUrl.isBlank()) {
            return@withContext Result.failure(Exception("APK download URL is empty"))
        }
        try {
            val downloadClient = OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(120, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()

            val targetUrl = withCacheBuster(apkUrl)
            fun buildRequest(useEmbeddedAuth: Boolean): Request {
                val reqBuilder = Request.Builder()
                    .url(targetUrl)
                    .header("Accept", "application/octet-stream, */*")
                    .header("Cache-Control", "no-cache")
                    .header("User-Agent", "MovizNow-Admin-Android/${BuildConfig.VERSION_NAME}")

                if (GitHubAuthSecurity.isAuthorizedTarget(targetUrl)) {
                    val auth = if (useEmbeddedAuth) GitHubAuthSecurity.getEmbeddedAuthHeader() else GitHubAuthSecurity.getAuthHeader()
                    reqBuilder.header("Authorization", auth)
                }
                return reqBuilder.build()
            }

            var response = downloadClient.newCall(buildRequest(useEmbeddedAuth = false)).execute()
            if (!response.isSuccessful &&
                (response.code == 401 || response.code == 403 || response.code == 404) &&
                GitHubAuthSecurity.isAuthorizedTarget(targetUrl) &&
                GitHubAuthSecurity.hasRemoteOverride()
            ) {
                response.close()
                response = downloadClient.newCall(buildRequest(useEmbeddedAuth = true)).execute()
                if (response.isSuccessful) {
                    GitHubAuthSecurity.setRemoteToken(null)
                }
            }

            response.use { res ->
                if (!res.isSuccessful) {
                    return@withContext Result.failure(Exception("Server download failed (HTTP ${res.code})"))
                }

                val body = res.body ?: return@withContext Result.failure(Exception("Empty response from update server"))
                val totalBytes = body.contentLength()
                val safeVer = versionName.replace(Regex("[^a-zA-Z0-9._-]"), "").ifBlank { "latest" }
                val destFile = File(context.cacheDir, "MovizNowAdmin-$safeVer.apk")
                val tempFile = File(context.cacheDir, "MovizNowAdmin-$safeVer.apk.tmp")

                if (tempFile.exists()) tempFile.delete()

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var bytesRead: Int
                        var downloadedBytes = 0L
                        var lastEmitTime = 0L

                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            output.write(buffer, 0, bytesRead)
                            downloadedBytes += bytesRead
                            val now = System.currentTimeMillis()
                            if (now - lastEmitTime >= 60L || (totalBytes > 0 && downloadedBytes >= totalBytes)) {
                                lastEmitTime = now
                                val fraction = if (totalBytes > 0) {
                                    (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    -1f
                                }
                                withContext(Dispatchers.Main) {
                                    onProgress(fraction, downloadedBytes, totalBytes)
                                }
                            }
                        }
                        output.flush()
                        withContext(Dispatchers.Main) {
                            onProgress(1f, downloadedBytes, if (totalBytes > 0) totalBytes else downloadedBytes)
                        }
                    }
                }

                if (destFile.exists()) destFile.delete()
                if (!tempFile.renameTo(destFile)) {
                    tempFile.copyTo(destFile, overwrite = true)
                    tempFile.delete()
                }

                Result.success(destFile)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to download Admin APK", e)
            Result.failure(Exception(sanitizeErrorMessage(e, "Failed to download update from cloud server. Please try again."), e))
        }
    }

    fun installApk(apkFile: File): Result<Unit> {
        return try {
            if (!apkFile.exists()) {
                return Result.failure(Exception("Downloaded APK file not found"))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (!context.packageManager.canRequestPackageInstalls()) {
                    val settingsIntent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(settingsIntent)
                    return Result.failure(
                        Exception("Please allow 'Install unknown apps' for MovizNow Admin, then tap Install Update.")
                    )
                }
            }

            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch Admin APK installer", e)
            Result.failure(e)
        }
    }

    fun openDownloadPage(apkUrl: String) {
        if (apkUrl.isEmpty()) return
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(apkUrl)).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch browser for Admin APK download", e)
        }
    }
}
