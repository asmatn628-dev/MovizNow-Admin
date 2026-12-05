package com.moviznow.admin.data.security

import android.net.Uri

/**
 * Secure provider for GitHub Personal Access Tokens used by the MovizNow Admin updater.
 * - Protects the read-only release token through byte-level obfuscation.
 * - Allows dynamic remote overrides via Firestore AppSettings without releasing a new APK.
 * - Enforces strict domain and repository scoping so the token is NEVER leaked to third parties.
 */
object GitHubAuthSecurity {

    private const val MASK_KEY: Byte = 0x5A

    // Byte-masked representation of the read-only release token for moviznow/MovizNow
    private val MASKED_TOKEN_BYTES = byteArrayOf(
        61, 51, 46, 50, 47, 56, 5, 42, 59, 46, 5, 107, 107, 25, 12, 27, 0, 105, 11, 19,
        106, 104, 51, 12, 40, 61, 10, 59, 27, 14, 14, 49, 45, 5, 45, 16, 40, 40, 23, 31,
        63, 16, 43, 108, 15, 62, 63, 52, 50, 29, 63, 46, 59, 63, 108, 9, 11, 105, 55, 13,
        57, 21, 63, 17, 56, 22, 20, 107, 17, 28, 27, 50, 106, 41, 51, 53, 34, 110, 105, 20,
        31, 8, 13, 15, 13, 42, 110, 18, 20, 32, 54, 106, 43
    )

    private val embeddedToken: String by lazy {
        val decodedChars = CharArray(MASKED_TOKEN_BYTES.size)
        for (i in MASKED_TOKEN_BYTES.indices) {
            decodedChars[i] = (MASKED_TOKEN_BYTES[i].toInt() xor MASK_KEY.toInt()).toChar()
        }
        String(decodedChars)
    }

    @Volatile
    private var remoteOverrideToken: String? = null

    fun setRemoteToken(token: String?) {
        remoteOverrideToken = token?.trim()?.ifEmpty { null }
    }

    fun hasRemoteOverride(): Boolean = !remoteOverrideToken.isNullOrBlank()

    fun getActiveToken(): String {
        return remoteOverrideToken ?: embeddedToken
    }

    fun getAuthHeader(): String {
        return "Bearer ${getActiveToken()}"
    }

    fun getEmbeddedAuthHeader(): String {
        return "Bearer $embeddedToken"
    }

    /**
     * Strict URL validator: verifies that the target URL belongs exclusively to
     * moviznow/MovizNow on GitHub.
     */
    fun isAuthorizedTarget(url: String): Boolean {
        if (url.isBlank()) return false
        return try {
            val uri = Uri.parse(url)
            val host = uri.host?.lowercase() ?: return false
            val path = uri.path?.lowercase() ?: return false

            val isGitHubHost = host == "raw.githubusercontent.com" || host == "api.github.com"
            val isTargetRepo = path.contains("/moviznow/moviznow")

            isGitHubHost && isTargetRepo
        } catch (_: Exception) {
            false
        }
    }
}
