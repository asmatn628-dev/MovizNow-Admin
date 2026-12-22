package com.moviznow.admin.data.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.roundToInt

object PosterUrlUtils {
    const val R2_POSTER_SENTINEL = "r2"
    const val R2_PUBLIC_BASE_URL = "https://app-moviznow.asmatullah9327.workers.dev"
    const val R2_POSTER_PREFIX = "posters"

    private val SAFE_CONTENT_ID_REGEX = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,79}$")
    private val NON_TOKEN_REGEX = Regex("[^A-Za-z0-9._-]")

    fun isR2PosterSentinel(value: String?): Boolean {
        return value?.trim()?.equals(R2_POSTER_SENTINEL, ignoreCase = true) == true
    }

    fun isLocalGalleryUri(value: String?): Boolean {
        val trimmed = value?.trim().orEmpty()
        return trimmed.startsWith("content://", ignoreCase = true) ||
            trimmed.startsWith("file://", ignoreCase = true)
    }

    fun sanitizeContentId(rawId: String?): String? {
        val clean = rawId?.trim().orEmpty()
        if (clean.isEmpty() || clean.contains("..") || clean.contains('/') || clean.contains('\\')) {
            return null
        }
        return if (SAFE_CONTENT_ID_REGEX.matches(clean)) clean else null
    }

    private fun parseVersionToken(updatedAt: String?): String {
        val raw = updatedAt?.trim().orEmpty()
        if (raw.isEmpty()) return ""
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX"
        )
        for (pattern in patterns) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val ms = fmt.parse(raw)?.time
                if (ms != null && ms > 0L) return ms.toString()
            } catch (_: Exception) {
            }
        }
        return raw.replace(NON_TOKEN_REGEX, "").take(32)
    }

    fun buildR2PosterUrl(contentId: String?, updatedAt: String? = null): String {
        val safeId = sanitizeContentId(contentId) ?: return ""
        val encodedId = URLEncoder.encode(safeId, "UTF-8").replace("+", "%20")
        val base = "$R2_PUBLIC_BASE_URL/$R2_POSTER_PREFIX/$encodedId.jpg"
        val versionToken = parseVersionToken(updatedAt)
        return if (versionToken.isNotEmpty()) {
            "$base?v=${URLEncoder.encode(versionToken, "UTF-8")}"
        } else {
            base
        }
    }

    fun resolvePosterUrl(posterUrl: String?, contentId: String?, updatedAt: String? = null): String {
        val trimmed = posterUrl?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        return if (isR2PosterSentinel(trimmed)) {
            buildR2PosterUrl(contentId, updatedAt)
        } else {
            trimmed
        }
    }

    /**
     * Reads a picked gallery image URI, scales down to max 600x900 keeping aspect ratio,
     * and compresses to JPEG bytes ready for upload to public R2 /posters/<contentId>.jpg.
     */
    fun compressGalleryPosterToJpeg(context: Context, uriString: String): ByteArray {
        val uri = Uri.parse(uriString)
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Could not read selected image.")
        if (rawBytes.isEmpty()) {
            throw IllegalStateException("Selected image is empty.")
        }

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
            throw IllegalStateException("Selected file is not a valid image.")
        }

        var sampleSize = 1
        while (boundsOpts.outWidth / sampleSize > 1200 || boundsOpts.outHeight / sampleSize > 1800) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: throw IllegalStateException("Could not decode selected image.")

        val maxW = 600f
        val maxH = 900f
        val w = decoded.width.toFloat()
        val h = decoded.height.toFloat()
        val scale = if (w > h) {
            if (w > maxW) maxW / w else 1f
        } else {
            if (h > maxH) maxH / h else 1f
        }

        val targetW = max(1, (w * scale).roundToInt())
        val targetH = max(1, (h * scale).roundToInt())
        val scaled = if (targetW != decoded.width || targetH != decoded.height) {
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        return try {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
            val compressed = out.toByteArray()
            if (compressed.size > 2 * 1024 * 1024) {
                out.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, 65, out)
                out.toByteArray()
            } else {
                compressed
            }
        } finally {
            scaled.recycle()
        }
    }
}
