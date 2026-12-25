package com.moviznow.admin.data.util

import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.local.LocalAdminCache
import com.moviznow.admin.data.model.AppCollection
import com.moviznow.admin.data.model.AppSettings
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.Genre
import com.moviznow.admin.data.model.Language
import com.moviznow.admin.data.model.Quality
import com.moviznow.admin.data.model.UserReview
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import kotlin.math.abs

enum class SyncTargetType(val key: String, val displayName: String, val shortName: String) {
    GITHUB("github", "GitHub Repository", "GitHub"),
    R2("r2", "Cloudflare R2", "R2"),
    FIRESTORE("firestore", "Firestore Database", "Firestore")
}

enum class LocalSyncCategory {
    CONTENT,
    METADATA,
    COLLECTIONS,
    REVIEWS,
    SETTINGS,
    PLAYSTORE
}

enum class SyncDiffStatus {
    IN_SYNC,
    OUTDATED,
    MISSING,
    REMOVED
}

enum class SyncAction {
    IN_SYNC,
    PULL,
    PUSH,
    DELETE_REMOTE
}

enum class NewerSide {
    SAME,
    LOCAL,
    REMOTE
}

enum class CatalogSyncMode {
    SMART_SYNC,
    PULL_ONLY,
    PUSH_ONLY,
    FORCE_PULL,
    FORCE_PUSH
}

data class SavedRemoteSyncRecord(
    val digest: String,
    val remoteVersion: String = "",
    val playVersion: String = "",
    val playBuild: Int? = null
)

data class PlayStoreVersionState(
    val playVersion: String = "",
    val playBuild: Int? = null,
    val playWhatsNew: String = "",
    val whatsNewEdited: Boolean = false,
    val updatedAt: String = ""
)

data class RemoteTargetDigestEntry(
    val digest: String? = null,
    val updatedAt: String = "",
    val count: Int? = null,
    val latestChunkId: String? = null
)

data class CompactVersionEntry(
    val updatedAt: String = "",
    val count: Int? = null,
    val latestChunkId: String? = null
)

data class LocalRemoteDiffItem(
    val key: String,
    val category: LocalSyncCategory,
    val label: String,
    val filePath: String,
    val localVersion: String,
    val remoteVersion: String,
    val localCount: Int? = null,
    val remoteCount: Int? = null,
    val latestChunkId: String? = null,
    val remoteLatestChunkId: String? = null,
    val hasLocalPending: Boolean = false,
    val fileExistsOnRemote: Boolean = false,
    val canDeleteRemote: Boolean = false,
    val status: SyncDiffStatus = SyncDiffStatus.IN_SYNC,
    val syncAction: SyncAction = SyncAction.IN_SYNC,
    val newerSide: NewerSide = NewerSide.SAME,
    val diffReason: String = ""
)

data class BidirectionalSyncPlan(
    val itemsToPull: List<LocalRemoteDiffItem>,
    val itemsToPush: List<LocalRemoteDiffItem>,
    val itemsToRemove: List<LocalRemoteDiffItem>,
    val totalChanges: Int
)

data class R2RefreshPlan(
    val itemsToPush: List<LocalRemoteDiffItem>,
    val itemsToRemove: List<LocalRemoteDiffItem>,
    val newerRemoteItems: List<LocalRemoteDiffItem>
) {
    val totalActions: Int get() = itemsToPush.size + itemsToRemove.size + newerRemoteItems.size
}

data class PushableItemsSplit(
    val itemsToSync: List<LocalRemoteDiffItem>,
    val itemsToRemove: List<LocalRemoteDiffItem>
)

data class LocalContentChunkSnapshot(
    val chunkId: String,
    val type: String,
    val itemsMap: Map<String, Map<String, Any?>>,
    val itemsList: List<ContentItem>,
    val count: Int,
    val digest: String,
    val canonicalItemsStr: String,
    val maxItemUpdatedAt: String
)

data class LocalMetadataSnapshot(
    val hasData: Boolean,
    val genres: List<Map<String, Any>>,
    val languages: List<Map<String, Any>>,
    val qualities: List<Map<String, Any>>,
    val digest: String,
    val pending: Boolean
)

data class LocalCollectionsSnapshot(
    val hasData: Boolean,
    val itemsMap: Map<String, Map<String, Any>>,
    val count: Int,
    val latestChunkId: String,
    val digest: String,
    val pending: Boolean
)

data class LocalFullSettingsSnapshot(
    val hasData: Boolean,
    val publicSettings: Map<String, Any?>,
    val adminSettings: Map<String, Any?>,
    val mergedFullSettings: Map<String, Any?>,
    val version: String,
    val publicDigest: String,
    val fullDigest: String,
    val pending: Boolean
)

data class LocalReviewsSnapshot(
    val hasData: Boolean,
    val compactReviews: List<Map<String, Any>>,
    val count: Int,
    val latestUpdatedAt: String,
    val digest: String
)

data class LocalCatalogSnapshots(
    val contentChunks: Map<String, LocalContentChunkSnapshot>,
    val metadata: LocalMetadataSnapshot,
    val collections: LocalCollectionsSnapshot,
    val settings: LocalFullSettingsSnapshot,
    val reviews: LocalReviewsSnapshot = LocalReviewsSnapshot(
        hasData = false,
        compactReviews = emptyList(),
        count = 0,
        latestUpdatedAt = "",
        digest = ""
    ),
    val playStore: PlayStoreVersionState? = null,
    val localMetaVersions: Map<String, Any?>,
    val syncedFirestoreChunkSignatures: Map<String, String>,
    val pendingChunkIds: Set<String>
) {
    val hasAnyLocalContentChunks: Boolean get() = contentChunks.isNotEmpty()
}

data class EvaluatedDiffResult(
    val items: List<LocalRemoteDiffItem>,
    val pathsToVerify: List<String>,
    val keysNeedingRemoteVerify: List<FirestoreVerifyKey>,
    val digestsToPersist: Map<String, SavedRemoteSyncRecord>
)

data class FirestoreVerifyKey(
    val key: String,
    val category: LocalSyncCategory,
    val remoteLatestChunkId: String? = null
)

data class SelectiveUploadPayload(
    val files: JSONArray,
    val deletePaths: JSONArray,
    val versionUpdates: JSONObject,
    val stagedDigestsByKey: Map<String, String>,
    val stagedRemoteVersionsByKey: Map<String, String>,
    val stagedLocalVersionsByKey: Map<String, String>,
    val syncedContentSignatures: Map<String, String>,
    val fileCount: Int,
    val deleteCount: Int
)

object CatalogSyncEngine {
    const val VERSION_JSON_PATH = "data/version.json"
    const val PLAYSTORE_DIFF_KEY = "playstore"
    const val DIRECT_METADATA_PATH = "data/metadata.json"
    const val DIRECT_COLLECTIONS_PATH = "data/collections.json"
    const val DIRECT_APP_SETTINGS_PATH = "data/appsettings.json"
    const val DIRECT_USER_REVIEWS_PATH = "data/UserReviews.json"

    private const val DEFAULT_SUPPORT_NUMBER = "3416286423"
    private const val DEFAULT_WHATSAPP_CHANNEL = "https://whatsapp.com/channel/0029Vb7PxRC9MF96ZZVGdx2n"
    private const val DEFAULT_WHATSAPP_CLIPS = "https://chat.whatsapp.com/DJvn1Vssg8pCC6JTosnOQQ"

    private val PUBLIC_APP_SETTINGS_KEYS = listOf(
        "headerText",
        "defaultAppImage",
        "scrollingText",
        "itemsPerPage",
        "recentViewLimit",
        "recommendedLimit",
        "membershipFee",
        "movieFee",
        "seasonFee",
        "paymentDetails",
        "accountTitle",
        "accountNumber",
        "bankAccounts",
        "isPaymentEnabled",
        "supportNumber",
        "whatsappChannelLink",
        "whatsappClipsLink",
        "apkVersion",
        "apkDownloadUrl",
        "isTrialEnabled",
        "isVipTrialEnabled",
        "isPhoneLoginEnabled",
        "isAdminContactEnabled",
        "isMaintenanceModeEnabled",
        "maintenanceMessage",
        "maintenanceEndTime",
        "adProvider",
        "adSenseClientId",
        "adSenseSlotId",
        "adSkipTimer",
        "adVideoUrl",
        "adBannerCtaText",
        "adBannerLink",
        "bannerAdHeight",
        "bannerAdKey",
        "bannerAdScriptUrl",
        "bannerAdWidth",
        "updatedAt"
    )
    private val PUBLIC_APP_SETTINGS_SET = PUBLIC_APP_SETTINGS_KEYS.toSet()

    private val PUBLIC_BANK_ACCOUNT_KEYS = listOf(
        "id",
        "name",
        "accountNumber",
        "accountTitle",
        "color",
        "labelColor",
        "textColor",
        "iconUrl"
    )

    // ==================== CANONICAL JSON & SHA-256 ====================

    private fun quoteJsonString(s: String): String {
        val sb = StringBuilder(s.length + 2)
        sb.append('"')
        for (i in s.indices) {
            val ch = s[i]
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append(String.format("\\u%04x", ch.code))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    fun canonicalizeJson(value: Any?): String {
        if (value == null || value == JSONObject.NULL) return "null"
        return when (value) {
            is Boolean -> if (value) "true" else "false"
            is Byte, is Short, is Int, is Long -> value.toString()
            is Float -> {
                val d = value.toDouble()
                formatDoubleCanonical(d)
            }
            is Double -> formatDoubleCanonical(value)
            is Number -> value.toString()
            is String -> quoteJsonString(value)
            is JSONArray -> {
                val parts = ArrayList<String>(value.length())
                for (i in 0 until value.length()) {
                    parts.add(canonicalizeJson(value.opt(i)))
                }
                "[${parts.joinToString(",")}]"
            }
            is List<*> -> {
                val parts = ArrayList<String>(value.size)
                for (el in value) {
                    parts.add(canonicalizeJson(el))
                }
                "[${parts.joinToString(",")}]"
            }
            is Array<*> -> {
                val parts = ArrayList<String>(value.size)
                for (el in value) {
                    parts.add(canonicalizeJson(el))
                }
                "[${parts.joinToString(",")}]"
            }
            is JSONObject -> {
                val keys = mutableListOf<String>()
                val it = value.keys()
                while (it.hasNext()) {
                    keys.add(it.next())
                }
                keys.sort()
                val parts = ArrayList<String>(keys.size)
                for (k in keys) {
                    parts.add("${quoteJsonString(k)}:${canonicalizeJson(value.opt(k))}")
                }
                "{${parts.joinToString(",")}}"
            }
            is Map<*, *> -> {
                val entries = value.entries
                    .mapNotNull { (k, v) -> k?.toString()?.let { it to v } }
                    .sortedBy { it.first }
                val parts = ArrayList<String>(entries.size)
                for ((k, v) in entries) {
                    parts.add("${quoteJsonString(k)}:${canonicalizeJson(v)}")
                }
                "{${parts.joinToString(",")}}"
            }
            else -> quoteJsonString(value.toString())
        }
    }

    private fun formatDoubleCanonical(d: Double): String {
        if (!d.isFinite()) return "null"
        if (d == 0.0) return "0"
        if (d % 1.0 == 0.0 && abs(d) < 9e15) {
            return d.toLong().toString()
        }
        return d.toString()
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            val v = b.toInt() and 0xFF
            sb.append(Character.forDigit(v ushr 4, 16))
            sb.append(Character.forDigit(v and 0x0F, 16))
        }
        return sb.toString()
    }

    fun computeChunkPayloadDigest(category: LocalSyncCategory, raw: Any?): String {
        val comparable = extractComparableChunkPayload(category, raw)
        return sha256Hex(canonicalizeJson(comparable))
    }

    fun computeFullAppSettingsDigest(raw: Map<String, Any?>): String {
        val publicPart = sanitizePublicAppSettingsMap(raw).apply { remove("updatedAt") }
        val adminPart = extractAdminOnlyAppSettingsMap(raw).apply {
            remove("adminUpdatedAt")
            remove("updatedAt")
        }
        val merged = linkedMapOf<String, Any?>()
        merged.putAll(publicPart)
        merged.putAll(adminPart)
        return sha256Hex(canonicalizeJson(merged))
    }

    private fun extractComparableChunkPayload(category: LocalSyncCategory, raw: Any?): Map<String, Any?> {
        return when (category) {
            LocalSyncCategory.CONTENT -> {
                when (raw) {
                    is JSONObject -> {
                        val items = raw.optJSONObject("items")
                        if (items != null) ChunkCodec.jsonToMap(items) else ChunkCodec.jsonToMap(raw)
                    }
                    is Map<*, *> -> {
                        val items = raw["items"] as? Map<*, *>
                        @Suppress("UNCHECKED_CAST")
                        (items as? Map<String, Any?>) ?: (raw as Map<String, Any?>)
                    }
                    else -> emptyMap()
                }
            }
            LocalSyncCategory.METADATA -> {
                val rawMap: Map<String, Any?> = when (raw) {
                    is JSONObject -> ChunkCodec.jsonToMap(raw)
                    is Map<*, *> -> {
                        @Suppress("UNCHECKED_CAST")
                        raw as Map<String, Any?>
                    }
                    else -> emptyMap()
                }
                mapOf(
                    "genres" to ((rawMap["genres"] as? List<*>) ?: emptyList<Any?>()),
                    "languages" to ((rawMap["languages"] as? List<*>) ?: emptyList<Any?>()),
                    "qualities" to ((rawMap["qualities"] as? List<*>) ?: emptyList<Any?>())
                )
            }
            LocalSyncCategory.SETTINGS -> {
                val rawMap: Map<String, Any?> = when (raw) {
                    is JSONObject -> ChunkCodec.jsonToMap(raw)
                    is Map<*, *> -> {
                        @Suppress("UNCHECKED_CAST")
                        raw as Map<String, Any?>
                    }
                    else -> emptyMap()
                }
                sanitizePublicAppSettingsMap(rawMap).apply { remove("updatedAt") }
            }
            LocalSyncCategory.COLLECTIONS -> {
                when (raw) {
                    is JSONObject -> {
                        val items = raw.optJSONObject("items")
                        if (items != null) ChunkCodec.jsonToMap(items) else ChunkCodec.jsonToMap(raw)
                    }
                    is Map<*, *> -> {
                        val items = raw["items"] as? Map<*, *>
                        @Suppress("UNCHECKED_CAST")
                        (items as? Map<String, Any?>) ?: (raw as Map<String, Any?>)
                    }
                    else -> emptyMap()
                }
            }
            LocalSyncCategory.REVIEWS -> {
                val rawList: List<Any?> = when (raw) {
                    is JSONArray -> (0 until raw.length()).map { raw.opt(it) }
                    is List<*> -> raw
                    is JSONObject -> {
                        val itemsArr = raw.optJSONArray("items")
                        val reviewsArr = raw.optJSONArray("reviews")
                        val itemsObj = raw.optJSONObject("items")
                        when {
                            itemsArr != null -> (0 until itemsArr.length()).map { itemsArr.opt(it) }
                            reviewsArr != null -> (0 until reviewsArr.length()).map { reviewsArr.opt(it) }
                            itemsObj != null -> {
                                val out = mutableListOf<Any?>()
                                val keys = itemsObj.keys()
                                while (keys.hasNext()) {
                                    val k = keys.next()
                                    val obj = itemsObj.optJSONObject(k) ?: continue
                                    val m = ChunkCodec.jsonToMap(obj).toMutableMap()
                                    if (m["id"]?.toString().isNullOrBlank()) m["id"] = k
                                    out.add(m)
                                }
                                out
                            }
                            else -> emptyList()
                        }
                    }
                    is Map<*, *> -> {
                        val itemsVal = raw["items"]
                        val reviewsVal = raw["reviews"]
                        when {
                            itemsVal is List<*> -> itemsVal
                            reviewsVal is List<*> -> reviewsVal
                            itemsVal is Map<*, *> -> itemsVal.entries.mapNotNull { (k, v) ->
                                val vm = (v as? Map<*, *>) ?: return@mapNotNull null
                                val m = vm.entries.associate { it.key.toString() to it.value }.toMutableMap()
                                if (m["id"]?.toString().isNullOrBlank() && k != null) m["id"] = k.toString()
                                m
                            }
                            else -> emptyList()
                        }
                    }
                    else -> emptyList()
                }
                val outMap = linkedMapOf<String, Any?>()
                for (entry in rawList) {
                    val compact = toCompactPublishedReview(entry) ?: continue
                    val id = compact["id"]?.toString().orEmpty()
                    if (id.isNotBlank()) outMap[id] = compact
                }
                outMap
            }
            LocalSyncCategory.PLAYSTORE -> {
                val m = when (raw) {
                    is JSONObject -> ChunkCodec.jsonToMap(raw)
                    is Map<*, *> -> {
                        @Suppress("UNCHECKED_CAST")
                        raw as Map<String, Any?>
                    }
                    else -> emptyMap()
                }
                m
            }
        }
    }

    /**
     * Converts any review entry into strict public R2/GitHub compact format: { id, t, r, u, n, c? }.
     * Strips private userId/uid/userEmail fields.
     */
    fun toCompactPublishedReview(entry: Any?): Map<String, Any>? {
        val m: Map<String, Any?> = when (entry) {
            is UserReview -> mapOf(
                "id" to entry.id,
                "t" to entry.comment,
                "r" to entry.rating,
                "u" to entry.createdAt,
                "n" to entry.userName,
                "c" to entry.city
            )
            is JSONObject -> ChunkCodec.jsonToMap(entry)
            is Map<*, *> -> entry.entries.mapNotNull { (k, v) -> k?.toString()?.let { it to v } }.toMap()
            else -> return null
        }
        val id = m["id"]?.toString()?.trim().orEmpty()
        if (id.isBlank()) return null
        val t = (m["t"] ?: m["text"] ?: m["comment"])?.toString()?.trim().orEmpty()
        if (t.isBlank()) return null
        val rawRating = (m["r"] ?: m["rating"])
        val parsedRating = when (rawRating) {
            is Number -> rawRating.toDouble()
            is String -> rawRating.toDoubleOrNull()
            else -> null
        }
        val r = if (parsedRating != null && parsedRating.isFinite() && parsedRating in 1.0..5.0) {
            kotlin.math.round(parsedRating).toInt()
        } else 5
        val u = (m["u"] ?: m["date"] ?: m["createdAt"])?.toString()?.trim().orEmpty()
        val n = (m["n"] ?: m["userName"])?.toString()?.trim().orEmpty().ifBlank { "User" }
        val c = (m["c"] ?: m["city"])?.toString()?.trim().orEmpty()
        return linkedMapOf<String, Any>(
            "id" to id,
            "t" to t,
            "r" to r,
            "u" to u,
            "n" to n
        ).apply {
            if (c.isNotBlank()) put("c", c)
        }
    }

    private fun resolveLocalReviewsVersion(latestItemUpdatedAt: String, metaEntry: Any?): String {
        val metaVer = extractVersionString(metaEntry)
        val itemVer = latestItemUpdatedAt.trim()
        return if (metaVer.isNotBlank() && (itemVer.isBlank() || parsePureVersionTime(metaVer) >= parsePureVersionTime(itemVer))) {
            metaVer
        } else {
            itemVer
        }
    }

    // ==================== PLAY STORE SYNC HELPERS ====================

    fun parsePlayBuildNumber(raw: Any?): Int? {
        if (raw == null || raw == JSONObject.NULL) return null
        val num = when (raw) {
            is Number -> raw.toInt()
            is String -> raw.trim().toIntOrNull()
            else -> null
        }
        return num?.takeIf { it > 0 }
    }

    fun extractPlayStoreFromVersionJson(versionJson: JSONObject?): PlayStoreVersionState? {
        if (versionJson == null) return null
        val playVersion = versionJson.optString("playVersion").trim()
            .takeIf { it.isNotBlank() && it != "null" }
            ?: versionJson.optString("playStoreVersion").trim()
                .takeIf { it.isNotBlank() && it != "null" }
            ?: ""
        val playBuild = parsePlayBuildNumber(versionJson.opt("playBuild"))
            ?: parsePlayBuildNumber(versionJson.opt("playStoreVersionCode"))
        val playWhatsNew = versionJson.optString("playWhatsNew").trim()
            .takeIf { it.isNotBlank() && it != "null" }
            ?: versionJson.optString("playStoreWhatsNew").trim()
                .takeIf { it.isNotBlank() && it != "null" }
            ?: ""
        if (playVersion.isBlank() && playBuild == null && playWhatsNew.isBlank()) return null
        return PlayStoreVersionState(
            playVersion = playVersion,
            playBuild = playBuild,
            playWhatsNew = playWhatsNew
        )
    }

    fun formatPlayStoreSummary(state: PlayStoreVersionState?): String {
        if (state == null) return ""
        val ver = state.playVersion.trim()
        val build = state.playBuild?.takeIf { it > 0 }
        return when {
            ver.isNotBlank() && build != null -> "$ver (Build $build)"
            ver.isNotBlank() -> ver
            build != null -> "Build $build"
            else -> ""
        }
    }

    fun isValidPlayStoreForPush(state: PlayStoreVersionState?): Boolean {
        if (state == null) return false
        return state.playVersion.trim().isNotBlank() && (state.playBuild ?: 0) > 0
    }

    fun computePlayStoreDigest(state: PlayStoreVersionState): String {
        val obj = linkedMapOf<String, Any?>(
            "playVersion" to state.playVersion.trim(),
            "playBuild" to state.playBuild?.takeIf { it > 0 }
        )
        if (state.whatsNewEdited) {
            obj["playWhatsNew"] = state.playWhatsNew.trim()
        }
        return sha256Hex(canonicalizeJson(obj))
    }

    fun buildSavedPlayStoreSyncRecord(state: PlayStoreVersionState): SavedRemoteSyncRecord {
        val ver = state.playVersion.trim()
        val build = state.playBuild?.takeIf { it > 0 }
        return SavedRemoteSyncRecord(
            digest = computePlayStoreDigest(state),
            remoteVersion = formatPlayStoreSummary(state.copy(playVersion = ver, playBuild = build)),
            playVersion = ver,
            playBuild = build
        )
    }

    private fun compareSemverStrings(a: String, b: String): Int {
        val partsA = a.replace(Regex("^v", RegexOption.IGNORE_CASE), "").split(".").map { it.toIntOrNull() ?: 0 }
        val partsB = b.replace(Regex("^v", RegexOption.IGNORE_CASE), "").split(".").map { it.toIntOrNull() ?: 0 }
        val len = maxOf(partsA.size, partsB.size)
        for (i in 0 until len) {
            val na = partsA.getOrElse(i) { 0 }
            val nb = partsB.getOrElse(i) { 0 }
            if (na != nb) return na.compareTo(nb)
        }
        return a.compareTo(b)
    }

    fun evaluatePlayStoreVsRemote(
        localPlayStore: PlayStoreVersionState?,
        versionJson: JSONObject?,
        savedPlayStoreSync: SavedRemoteSyncRecord?
    ): LocalRemoteDiffItem {
        val remotePlayStore = extractPlayStoreFromVersionJson(versionJson)
        val localVer = localPlayStore?.playVersion?.trim().orEmpty()
        val localBuild = localPlayStore?.playBuild?.takeIf { it > 0 }
        val hasLocal = localVer.isNotBlank() || localBuild != null

        val remoteVer = remotePlayStore?.playVersion?.trim().orEmpty()
        val remoteBuild = remotePlayStore?.playBuild?.takeIf { it > 0 }
        val hasRemote = remoteVer.isNotBlank() || remoteBuild != null

        val localDisplay = formatPlayStoreSummary(localPlayStore)
        val remoteDisplay = formatPlayStoreSummary(remotePlayStore)

        fun buildItem(
            hasLocalPending: Boolean,
            status: SyncDiffStatus,
            action: SyncAction,
            newerSide: NewerSide,
            diffReason: String = ""
        ) = LocalRemoteDiffItem(
            key = PLAYSTORE_DIFF_KEY,
            category = LocalSyncCategory.PLAYSTORE,
            label = "Play Store Update (Build & Version)",
            filePath = VERSION_JSON_PATH,
            localVersion = if (hasLocal) localDisplay else "",
            remoteVersion = if (hasRemote) remoteDisplay else "",
            hasLocalPending = hasLocalPending,
            fileExistsOnRemote = hasRemote,
            canDeleteRemote = false,
            status = status,
            syncAction = action,
            newerSide = newerSide,
            diffReason = diffReason
        )

        if (!hasLocal && !hasRemote) return buildItem(false, SyncDiffStatus.IN_SYNC, SyncAction.IN_SYNC, NewerSide.SAME)
        if (!hasLocal && hasRemote) return buildItem(false, SyncDiffStatus.REMOVED, SyncAction.PULL, NewerSide.REMOTE, "Missing locally")
        if (hasLocal && !hasRemote) return buildItem(true, SyncDiffStatus.MISSING, SyncAction.PUSH, NewerSide.LOCAL, "Not set on remote")

        val versionMatches = localVer == remoteVer
        val buildMatches = (localBuild ?: 0) == (remoteBuild ?: 0)
        val whatsNewEdited = localPlayStore?.whatsNewEdited == true
        val localWhatsNew = localPlayStore?.playWhatsNew?.trim().orEmpty()
        val remoteWhatsNew = remotePlayStore?.playWhatsNew?.trim().orEmpty()
        val whatsNewDiffers = whatsNewEdited && localWhatsNew.isNotBlank() && localWhatsNew != remoteWhatsNew

        if (versionMatches && buildMatches && !whatsNewDiffers) {
            return buildItem(false, SyncDiffStatus.IN_SYNC, SyncAction.IN_SYNC, NewerSide.SAME)
        }

        if (savedPlayStoreSync != null && (savedPlayStoreSync.playVersion.isNotBlank() || savedPlayStoreSync.playBuild != null)) {
            val savedVer = savedPlayStoreSync.playVersion.trim()
            val savedBuild = savedPlayStoreSync.playBuild ?: 0
            val localMatchesSaved = localVer == savedVer && (localBuild ?: 0) == savedBuild && !whatsNewDiffers
            val remoteMatchesSaved = remoteVer == savedVer && (remoteBuild ?: 0) == savedBuild
            if (localMatchesSaved && !remoteMatchesSaved) {
                return buildItem(false, SyncDiffStatus.OUTDATED, SyncAction.PULL, NewerSide.REMOTE, "Remote updated")
            }
            if (!localMatchesSaved && remoteMatchesSaved) {
                return buildItem(true, SyncDiffStatus.OUTDATED, SyncAction.PUSH, NewerSide.LOCAL, "Local updated")
            }
        }

        if ((remoteBuild ?: 0) > (localBuild ?: 0) && !whatsNewDiffers) {
            return buildItem(false, SyncDiffStatus.OUTDATED, SyncAction.PULL, NewerSide.REMOTE, "Remote build newer")
        }
        if ((localBuild ?: 0) > (remoteBuild ?: 0)) {
            return buildItem(true, SyncDiffStatus.OUTDATED, SyncAction.PUSH, NewerSide.LOCAL, "Local build newer")
        }
        if (localVer != remoteVer && compareSemverStrings(localVer, remoteVer) < 0 && !whatsNewDiffers) {
            return buildItem(false, SyncDiffStatus.OUTDATED, SyncAction.PULL, NewerSide.REMOTE, "Remote version newer")
        }
        val reason = if (whatsNewDiffers && versionMatches && buildMatches) "What's New modified" else "Local version newer"
        return buildItem(true, SyncDiffStatus.OUTDATED, SyncAction.PUSH, NewerSide.LOCAL, reason)
    }

    fun applyPlayStoreFieldChange(
        currentLocal: PlayStoreVersionState?,
        remoteSeed: PlayStoreVersionState?,
        playVersion: String? = null,
        playBuildRaw: String? = null,
        playWhatsNew: String? = null,
        markWhatsNewEdited: Boolean = false,
        resetWhatsNew: Boolean = false,
        nowIso: String = ChunkCodec.getNowUtcIso()
    ): PlayStoreVersionState? {
        val baseVersion = currentLocal?.playVersion ?: remoteSeed?.playVersion.orEmpty()
        val baseBuild = if (currentLocal != null) currentLocal.playBuild else remoteSeed?.playBuild
        val nextVersion = playVersion ?: baseVersion
        val nextBuild = if (playBuildRaw != null) {
            val trimmed = playBuildRaw.trim()
            if (trimmed.isEmpty()) null else parsePlayBuildNumber(trimmed)
        } else baseBuild
        var nextWhatsNew = currentLocal?.playWhatsNew.orEmpty()
        var nextWhatsNewEdited = currentLocal?.whatsNewEdited == true
        if (resetWhatsNew) {
            nextWhatsNew = remoteSeed?.playWhatsNew?.trim().orEmpty()
            nextWhatsNewEdited = false
        } else if (markWhatsNewEdited) {
            nextWhatsNew = playWhatsNew.orEmpty()
            val baseline = remoteSeed?.playWhatsNew?.trim().orEmpty()
            nextWhatsNewEdited = nextWhatsNew.trim() != baseline
        }
        if (nextVersion.isBlank() && nextBuild == null && !nextWhatsNewEdited && playVersion == null && playBuildRaw == null) {
            return null
        }
        return PlayStoreVersionState(
            playVersion = nextVersion,
            playBuild = nextBuild,
            playWhatsNew = nextWhatsNew,
            whatsNewEdited = nextWhatsNewEdited,
            updatedAt = nowIso
        )
    }

    // ==================== SETTINGS SANITIZATION ====================

    private fun sanitizeBankAccountsList(raw: Any?): List<Map<String, Any?>> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapNotNull { entry ->
            val map = entry as? Map<*, *> ?: return@mapNotNull null
            val clean = linkedMapOf<String, Any?>()
            for (k in PUBLIC_BANK_ACCOUNT_KEYS) {
                if (map.containsKey(k) && map[k] != null) {
                    clean[k] = map[k]
                }
            }
            clean
        }
    }

    fun sanitizePublicAppSettingsMap(
        rawSettings: Map<String, Any?>?,
        updatedAtOverride: String? = null
    ): MutableMap<String, Any?> {
        val src = rawSettings ?: emptyMap()
        val out = linkedMapOf<String, Any?>()
        for (key in PUBLIC_APP_SETTINGS_KEYS) {
            if (!src.containsKey(key)) continue
            val value = src[key] ?: continue
            if (key == "bankAccounts") {
                out[key] = sanitizeBankAccountsList(value)
            } else {
                out[key] = value
            }
        }
        val support = out["supportNumber"]?.toString()?.trim().orEmpty()
        if (support == "3363284466" || support == "03363284466") {
            out["supportNumber"] = DEFAULT_SUPPORT_NUMBER
        }
        if (out["whatsappChannelLink"]?.toString()?.isBlank() != false) {
            out["whatsappChannelLink"] = DEFAULT_WHATSAPP_CHANNEL
        }
        if (out["whatsappClipsLink"]?.toString()?.isBlank() != false) {
            out["whatsappClipsLink"] = DEFAULT_WHATSAPP_CLIPS
        }
        val effVer = (updatedAtOverride?.takeIf { it.isNotBlank() } ?: out["updatedAt"]?.toString()).orEmpty().trim()
        if (effVer.isNotBlank()) {
            out["updatedAt"] = effVer
        }
        return out
    }

    fun extractAdminOnlyAppSettingsMap(rawSettings: Map<String, Any?>?): MutableMap<String, Any?> {
        val src = rawSettings ?: emptyMap()
        val out = linkedMapOf<String, Any?>()
        for ((k, v) in src) {
            if (v == null) continue
            if (PUBLIC_APP_SETTINGS_SET.contains(k)) continue
            out[k] = v
        }
        return out
    }

    fun buildRawSettingsMapFromState(
        appSettings: AppSettings,
        rawSettingsData: Map<String, Any?>
    ): MutableMap<String, Any?> {
        val out = rawSettingsData.toMutableMap()
        out["headerText"] = appSettings.headerText
        out["membershipFee"] = appSettings.membershipFee
        out["movieFee"] = appSettings.movieFee
        out["seasonFee"] = appSettings.seasonFee
        out["supportNumber"] = appSettings.supportNumber
        out["accountTitle"] = appSettings.accountTitle
        out["accountNumber"] = appSettings.accountNumber
        out["defaultAppImage"] = appSettings.defaultAppImage
        out["paymentDetails"] = appSettings.paymentDetails
        out["itemsPerPage"] = appSettings.itemsPerPage
        out["recentViewLimit"] = appSettings.recentViewLimit
        out["recommendedLimit"] = appSettings.recommendedLimit
        out["isTrialEnabled"] = appSettings.isTrialEnabled
        out["isPhoneLoginEnabled"] = appSettings.isPhoneLoginEnabled
        out["isAdminContactEnabled"] = appSettings.isAdminContactEnabled
        out["isPaymentEnabled"] = appSettings.isPaymentEnabled
        out["isMaintenanceModeEnabled"] = appSettings.isMaintenanceModeEnabled
        out["maintenanceMessage"] = appSettings.maintenanceMessage
        if (!appSettings.maintenanceEndTime.isNullOrBlank()) {
            out["maintenanceEndTime"] = appSettings.maintenanceEndTime
        } else {
            out.remove("maintenanceEndTime")
        }
        out["whatsappChannelLink"] = appSettings.whatsappChannelLink
        out["whatsappClipsLink"] = appSettings.whatsappClipsLink
        out["scrollingText"] = appSettings.scrollingText
        out["apkDownloadUrl"] = appSettings.apkDownloadUrl
        out["apkVersion"] = appSettings.apkVersion
        out["bankAccounts"] = appSettings.bankAccounts.map { b ->
            linkedMapOf<String, Any?>().apply {
                if (b.id.isNotBlank()) put("id", b.id.trim())
                put("name", b.name.trim())
                put("accountNumber", b.accountNumber.trim())
                put("accountTitle", b.accountTitle.trim())
                put("color", b.color)
                b.labelColor?.takeIf { it.isNotBlank() }?.let { put("labelColor", it) }
                b.textColor?.takeIf { it.isNotBlank() }?.let { put("textColor", it) }
                b.iconUrl?.takeIf { it.isNotBlank() }?.let { put("iconUrl", it) }
            }
        }
        out["hiddenAdminTabs"] = appSettings.hiddenAdminTabs
        out["adminTabsOrder"] = appSettings.adminTabsOrder
        out["emailSettings"] = mapOf(
            "resendApiKey" to appSettings.emailSettings.resendApiKey.trim(),
            "resendWebhookSecret" to appSettings.emailSettings.resendWebhookSecret.trim(),
            "emailProvider" to appSettings.emailSettings.emailProvider,
            "smtpHost" to appSettings.emailSettings.smtpHost.trim(),
            "smtpPort" to appSettings.emailSettings.smtpPort,
            "smtpUser" to appSettings.emailSettings.smtpUser.trim(),
            "smtpPass" to appSettings.emailSettings.smtpPass,
            "smtpSecure" to appSettings.emailSettings.smtpSecure,
            "senderName" to appSettings.emailSettings.senderName.trim(),
            "senderEmail" to appSettings.emailSettings.senderEmail.trim(),
            "enableWelcomeEmail" to appSettings.emailSettings.enableWelcomeEmail,
            "enableNewContentEmail" to appSettings.emailSettings.enableNewContentEmail
        )
        out["serviceAccounts"] = mapOf(
            "sourceKey" to appSettings.serviceAccounts.sourceKey,
            "targets" to appSettings.serviceAccounts.targets.map { t ->
                mapOf(
                    "id" to t.id.ifBlank { "tgt_${System.currentTimeMillis()}" },
                    "title" to t.title,
                    "key" to t.key,
                    "databaseId" to t.databaseId.ifBlank { "moviznow-app" }
                )
            }
        )
        out["githubToken"] = appSettings.githubToken
        out["githubRepo"] = appSettings.githubRepo
        return out
    }

    // ==================== VERSION & COMPACT SCHEMA HELPERS ====================

    fun extractVersionString(entry: Any?): String {
        if (entry == null) return ""
        return when (entry) {
            is Map<*, *> -> (entry["updatedAt"] ?: entry["version"] ?: "").toString().trim()
            is JSONObject -> entry.optString("updatedAt").ifBlank { entry.optString("version") }.trim()
            else -> entry.toString().trim().takeIf { it != "null" && it != "undefined" }.orEmpty()
        }
    }

    fun parseCompactVersionEntry(raw: Any?): CompactVersionEntry {
        if (raw == null || raw == JSONObject.NULL) return CompactVersionEntry()
        if (raw is String) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed == "null" || trimmed == "undefined") return CompactVersionEntry()
            val commaIdx = trimmed.indexOf(',')
            if (commaIdx == -1) return CompactVersionEntry(updatedAt = trimmed)
            val ts = trimmed.substring(0, commaIdx).trim()
            val rest = trimmed.substring(commaIdx + 1).trim()
            val cnt = rest.toIntOrNull()
            return CompactVersionEntry(updatedAt = ts, count = cnt)
        }
        if (raw is JSONObject) {
            val ts = extractVersionString(raw)
            val cnt = if (raw.has("count") && !raw.isNull("count")) raw.optInt("count") else null
            val latest = raw.optString("latestChunkId").takeIf { it.isNotBlank() && it != "null" }
            return CompactVersionEntry(updatedAt = ts, count = cnt, latestChunkId = latest)
        }
        if (raw is Map<*, *>) {
            val ts = extractVersionString(raw)
            val cnt = (raw["count"] as? Number)?.toInt()
            val latest = raw["latestChunkId"]?.toString()?.takeIf { it.isNotBlank() && it != "null" }
            return CompactVersionEntry(updatedAt = ts, count = cnt, latestChunkId = latest)
        }
        return CompactVersionEntry()
    }

    fun getCompactChunksMap(versionJson: JSONObject?): Map<String, CompactVersionEntry> {
        if (versionJson == null) return emptyMap()
        val out = linkedMapOf<String, CompactVersionEntry>()
        versionJson.optJSONObject("movie_chunks")?.let { mObj ->
            val keys = mObj.keys()
            while (keys.hasNext()) {
                val idx = keys.next()
                val parsed = parseCompactVersionEntry(mObj.opt(idx))
                if (parsed.updatedAt.isNotBlank()) {
                    out["movie_chunk_$idx"] = parsed
                }
            }
        }
        versionJson.optJSONObject("series_chunks")?.let { sObj ->
            val keys = sObj.keys()
            while (keys.hasNext()) {
                val idx = keys.next()
                val parsed = parseCompactVersionEntry(sObj.opt(idx))
                if (parsed.updatedAt.isNotBlank()) {
                    out["series_chunk_$idx"] = parsed
                }
            }
        }
        return out
    }

    fun parsePureVersionTime(valAny: Any?): Long {
        if (valAny == null) return 0L
        return ChunkCodec.parseVersionTime(valAny)
    }

    fun isPureTimestampOutdated(localVer: String, remoteVer: String): Boolean {
        if (localVer.isBlank()) return false
        if (remoteVer.isBlank()) return true
        val localMs = parsePureVersionTime(localVer)
        val remoteMs = parsePureVersionTime(remoteVer)
        if (localMs > 0L && remoteMs > 0L) {
            return localMs > remoteMs
        }
        return localVer != remoteVer
    }

    fun nextMonotonicUtcVersion(prevA: Any? = null, prevB: Any? = null): String {
        val nowMs = System.currentTimeMillis()
        val maxPrevMs = maxOf(parsePureVersionTime(prevA), parsePureVersionTime(prevB))
        val targetMs = if (maxPrevMs >= nowMs) maxPrevMs + 1000L else nowMs
        return ChunkCodec.toUtcIso(targetMs)
    }

    fun sortContentChunkIds(ids: Iterable<String>): List<String> {
        return ids.distinct().sortedWith { a, b ->
            val aType = if (a.startsWith("movie_")) 0 else 1
            val bType = if (b.startsWith("movie_")) 0 else 1
            if (aType != bType) return@sortedWith aType - bType
            val aNum = Regex("\\D+").replace(a, "").toIntOrNull() ?: 0
            val bNum = Regex("\\D+").replace(b, "").toIntOrNull() ?: 0
            if (aNum != bNum) return@sortedWith aNum - bNum
            a.compareTo(b)
        }
    }

    fun enumerateCollectionChunkIds(latestChunkId: String?): List<String> {
        val raw = latestChunkId?.trim()?.ifBlank { null } ?: "collection_chunk_0"
        val match = Regex("""(\d+)$""").find(raw)
        val maxIdx = (match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0).coerceAtLeast(0)
        return (0..maxIdx).map { "collection_chunk_$it" }
    }

    // ==================== CORE STATUS EVALUATOR (1:1 WEB PARITY) ====================

    data class EvalStatusResult(
        val status: SyncDiffStatus,
        val syncAction: SyncAction,
        val newerSide: NewerSide,
        val hasLocalPending: Boolean,
        val needsRemoteVerify: Boolean,
        val verifiedInSync: Boolean,
        val diffReason: String = ""
    )

    fun evaluateLocalVsRemoteStatus(
        hasLocalData: Boolean,
        hasAnyLocalContentChunks: Boolean = false,
        fileExistsOnRemote: Boolean = false,
        localVersion: String = "",
        remoteVersion: String = "",
        localCount: Int? = null,
        remoteCount: Int? = null,
        localDigest: String? = null,
        savedRemoteSync: SavedRemoteSyncRecord? = null,
        remoteDigest: String? = null,
        hasFirestorePendingFlag: Boolean = false
    ): EvalStatusResult {
        val savedVersion = savedRemoteSync?.remoteVersion.orEmpty()

        if (!hasLocalData) {
            val existsRemotely = fileExistsOnRemote || remoteVersion.isNotBlank()
            if (!existsRemotely) {
                return EvalStatusResult(
                    status = SyncDiffStatus.IN_SYNC,
                    syncAction = SyncAction.IN_SYNC,
                    newerSide = NewerSide.SAME,
                    hasLocalPending = false,
                    needsRemoteVerify = false,
                    verifiedInSync = false
                )
            }
            val remoteUpdatedAfterSync = savedRemoteSync != null &&
                remoteVersion.isNotBlank() &&
                savedVersion.isNotBlank() &&
                isPureTimestampOutdated(remoteVersion, savedVersion)
            val wasDeletedLocallyAfterSync = hasAnyLocalContentChunks &&
                savedRemoteSync != null &&
                !remoteUpdatedAfterSync

            return EvalStatusResult(
                status = SyncDiffStatus.REMOVED,
                syncAction = if (wasDeletedLocallyAfterSync) SyncAction.DELETE_REMOTE else SyncAction.PULL,
                newerSide = if (wasDeletedLocallyAfterSync) NewerSide.LOCAL else NewerSide.REMOTE,
                hasLocalPending = false,
                needsRemoteVerify = false,
                verifiedInSync = false,
                diffReason = if (wasDeletedLocallyAfterSync) "Deleted locally after sync" else "Missing locally"
            )
        }

        if (!fileExistsOnRemote || remoteVersion.isBlank()) {
            return EvalStatusResult(
                status = SyncDiffStatus.MISSING,
                syncAction = SyncAction.PUSH,
                newerSide = NewerSide.LOCAL,
                hasLocalPending = false,
                needsRemoteVerify = false,
                verifiedInSync = false,
                diffReason = "Not found on remote"
            )
        }

        fun timestampsMatch(a: String, b: String): Boolean {
            if (a.isBlank() || b.isBlank()) return false
            if (a == b) return true
            return !isPureTimestampOutdated(a, b) && !isPureTimestampOutdated(b, a)
        }

        val countsDiffer = remoteCount != null && localCount != null && localCount != remoteCount
        val sameTimestamp = timestampsMatch(localVersion, remoteVersion)
        val matchesLastSync = savedRemoteSync != null &&
            !localDigest.isNullOrBlank() &&
            savedRemoteSync.digest == localDigest &&
            timestampsMatch(savedVersion, remoteVersion)
        val changedSinceLastSync = savedRemoteSync != null &&
            !localDigest.isNullOrBlank() &&
            savedRemoteSync.digest != localDigest

        val remoteIsNewer = remoteVersion.isNotBlank() && (
            if (localVersion.isNotBlank()) isPureTimestampOutdated(remoteVersion, localVersion)
            else (!changedSinceLastSync && !hasFirestorePendingFlag)
            )
        val localIsNewer = localVersion.isNotBlank() && isPureTimestampOutdated(localVersion, remoteVersion)

        fun resolveOutdatedDirection(): Pair<SyncAction, NewerSide> {
            if (remoteIsNewer && !localIsNewer) return SyncAction.PULL to NewerSide.REMOTE
            if (localIsNewer && !remoteIsNewer) return SyncAction.PUSH to NewerSide.LOCAL
            if (
                savedRemoteSync != null &&
                !localDigest.isNullOrBlank() &&
                savedRemoteSync.digest == localDigest &&
                !hasFirestorePendingFlag &&
                !timestampsMatch(remoteVersion, savedVersion)
            ) {
                return SyncAction.PULL to NewerSide.REMOTE
            }
            if (sameTimestamp && !hasFirestorePendingFlag && !changedSinceLastSync && savedRemoteSync != null && savedRemoteSync.digest == localDigest) {
                return SyncAction.PULL to NewerSide.REMOTE
            }
            return SyncAction.PUSH to NewerSide.LOCAL
        }

        fun buildReason(side: NewerSide, countDiff: Boolean, digestMismatch: Boolean): String {
            val delta = if (countDiff && localCount != null && remoteCount != null) localCount - remoteCount else 0
            val deltaStr = if (delta > 0) "+$delta" else delta.toString()
            return when {
                countDiff && remoteIsNewer && !localIsNewer -> "Remote newer • Count differs ($deltaStr)"
                countDiff && localIsNewer && !remoteIsNewer -> "Local newer • Count differs ($deltaStr)"
                countDiff -> "Count differs ($deltaStr) • Same timestamp"
                remoteIsNewer && !localIsNewer -> "Remote timestamp newer"
                localIsNewer && !remoteIsNewer -> "Local timestamp newer"
                digestMismatch && sameTimestamp -> "Content differs • Same timestamp"
                digestMismatch -> "Payload digest mismatch"
                hasFirestorePendingFlag -> "Local pending edit"
                changedSinceLastSync -> "Modified since last sync"
                side == NewerSide.REMOTE -> "Remote differs"
                else -> "Local differs"
            }
        }

        if (countsDiffer) {
            val hasPending = changedSinceLastSync ||
                (!remoteIsNewer && (hasFirestorePendingFlag || !matchesLastSync)) ||
                (hasFirestorePendingFlag && !matchesLastSync)
            val (act, side) = resolveOutdatedDirection()
            return EvalStatusResult(
                status = SyncDiffStatus.OUTDATED,
                syncAction = act,
                newerSide = side,
                hasLocalPending = hasPending,
                needsRemoteVerify = false,
                verifiedInSync = false,
                diffReason = buildReason(side, countDiff = true, digestMismatch = false)
            )
        }

        if (!remoteDigest.isNullOrBlank()) {
            if (!localDigest.isNullOrBlank() && remoteDigest == localDigest) {
                return EvalStatusResult(
                    status = SyncDiffStatus.IN_SYNC,
                    syncAction = SyncAction.IN_SYNC,
                    newerSide = NewerSide.SAME,
                    hasLocalPending = false,
                    needsRemoteVerify = false,
                    verifiedInSync = true,
                    diffReason = "Digest verified match"
                )
            }
            val (act, side) = resolveOutdatedDirection()
            return EvalStatusResult(
                status = SyncDiffStatus.OUTDATED,
                syncAction = act,
                newerSide = side,
                hasLocalPending = changedSinceLastSync || hasFirestorePendingFlag || localIsNewer,
                needsRemoteVerify = false,
                verifiedInSync = false,
                diffReason = buildReason(side, countDiff = false, digestMismatch = true)
            )
        }

        if (matchesLastSync) {
            return EvalStatusResult(
                status = SyncDiffStatus.IN_SYNC,
                syncAction = SyncAction.IN_SYNC,
                newerSide = NewerSide.SAME,
                hasLocalPending = false,
                needsRemoteVerify = false,
                verifiedInSync = false,
                diffReason = "Matches last sync"
            )
        }

        val hasPotentialDiff = hasFirestorePendingFlag ||
            localIsNewer ||
            remoteIsNewer ||
            changedSinceLastSync ||
            (localVersion.isNotBlank() && remoteVersion.isNotBlank() && !sameTimestamp)

        if (!hasPotentialDiff) {
            return EvalStatusResult(
                status = SyncDiffStatus.IN_SYNC,
                syncAction = SyncAction.IN_SYNC,
                newerSide = NewerSide.SAME,
                hasLocalPending = false,
                needsRemoteVerify = false,
                verifiedInSync = false
            )
        }

        val (act, side) = resolveOutdatedDirection()
        return EvalStatusResult(
            status = SyncDiffStatus.OUTDATED,
            syncAction = act,
            newerSide = side,
            hasLocalPending = changedSinceLastSync || hasFirestorePendingFlag || localIsNewer,
            needsRemoteVerify = !localDigest.isNullOrBlank(),
            verifiedInSync = false,
            diffReason = buildReason(side, countDiff = false, digestMismatch = false)
        )
    }

    // ==================== BUILD LOCAL SNAPSHOTS ====================

    fun buildLocalCatalogSnapshots(
        allContent: List<ContentItem>,
        genres: List<Genre>,
        languages: List<Language>,
        qualities: List<Quality>,
        collections: List<AppCollection>,
        appSettings: AppSettings,
        rawSettingsData: Map<String, Any?>,
        pendingBundle: LocalAdminCache.PendingContentBundle,
        localMetaVersions: Map<String, Any?> = LocalAdminCache.loadChunkMetaVersions(),
        syncedFirestoreChunkSignatures: Map<String, String> = LocalAdminCache.loadSyncedFirestoreChunkSignatures(),
        allUserReviews: List<UserReview> = emptyList(),
        localPlayStore: PlayStoreVersionState? = LocalAdminCache.loadLocalPlayStoreState(),
        pendingSettingsUpdates: Boolean = LocalAdminCache.pendingSettingsUpdates,
        cachedRawChunks: Map<String, Map<String, Map<String, Any?>>>? = null,
        cachedR2ReviewsJson: String? = null
    ): LocalCatalogSnapshots {
        val chunkSnapshots = linkedMapOf<String, LocalContentChunkSnapshot>()
        val pendingChunkIds = linkedSetOf<String>()

        val validCachedChunks = cachedRawChunks
            ?.filterKeys { it.startsWith("movie_chunk_") || it.startsWith("series_chunk_") }
            .orEmpty()
        val canUseCachedLayout = validCachedChunks.isNotEmpty() && !pendingBundle.contentReordered

        if (canUseCachedLayout) {
            // Preserve exact remote chunk IDs and raw item JSON maps so digests match R2/GitHub/Firestore byte-for-byte.
            val workingChunks = linkedMapOf<String, LinkedHashMap<String, Map<String, Any?>>>()
            val itemToChunk = mutableMapOf<String, String>()
            for (cid in sortContentChunkIds(validCachedChunks.keys)) {
                val mapCopy = LinkedHashMap<String, Map<String, Any?>>()
                validCachedChunks[cid].orEmpty().forEach { (itemId, rawMap) ->
                    mapCopy[itemId] = rawMap
                    itemToChunk[itemId] = cid
                }
                workingChunks[cid] = mapCopy
            }

            // Apply pending deletions in-place
            for (delId in pendingBundle.deletedContentIds) {
                val ownerCid = itemToChunk.remove(delId)
                if (ownerCid != null) {
                    workingChunks[ownerCid]?.remove(delId)
                    pendingChunkIds.add(ownerCid)
                }
            }

            // Apply pending updates / additions in-place
            for ((itemId, item) in pendingBundle.contentUpdates) {
                if (pendingBundle.deletedContentIds.contains(itemId)) continue
                val isSeries = CatalogSyncPayloadBuilder.isSeriesItem(item)
                val targetPrefix = if (isSeries) "series_chunk_" else "movie_chunk_"
                val existingCid = itemToChunk[itemId]
                val itemChunkId = item.chunkId
                val destCid = when {
                    existingCid != null && existingCid.startsWith(targetPrefix) -> existingCid
                    !itemChunkId.isNullOrBlank() && itemChunkId.startsWith(targetPrefix) && workingChunks.containsKey(itemChunkId) -> itemChunkId
                    else -> sortContentChunkIds(workingChunks.keys.filter { it.startsWith(targetPrefix) }).lastOrNull()
                        ?: "${targetPrefix}0"
                }
                if (existingCid != null && existingCid != destCid) {
                    workingChunks[existingCid]?.remove(itemId)
                    pendingChunkIds.add(existingCid)
                }
                val destMap = workingChunks.getOrPut(destCid) { linkedMapOf() }
                val normalizedItem = item.copy(type = if (isSeries) "series" else "movie", chunkId = destCid)
                destMap[itemId] = CatalogSyncPayloadBuilder.minifyPreservingUpdatedAt(normalizedItem)
                itemToChunk[itemId] = destCid
                pendingChunkIds.add(destCid)
            }

            for (cid in sortContentChunkIds(workingChunks.keys)) {
                val itemsMap = workingChunks[cid].orEmpty()
                if (itemsMap.isEmpty()) continue
                val normalizedType = if (cid.startsWith("series_chunk_")) "series" else "movie"
                val fixedItems = ArrayList<ContentItem>(itemsMap.size)
                var maxUpdated = ""
                var maxUpdatedMs = 0L
                itemsMap.forEach { (itemId, rawMap) ->
                    val expanded = pendingBundle.contentUpdates[itemId]?.copy(
                        type = normalizedType,
                        chunkId = cid
                    ) ?: ChunkCodec.expandContent(itemId, rawMap, cid)
                    fixedItems.add(expanded)
                    val itemTs = expanded.updatedAt.ifBlank { expanded.createdAt }
                    val itemMs = parsePureVersionTime(itemTs)
                    if (itemMs > maxUpdatedMs) {
                        maxUpdatedMs = itemMs
                        maxUpdated = itemTs
                    }
                }
                val canonicalStr = canonicalizeJson(itemsMap)
                val digest = sha256Hex(canonicalStr)
                val syncedSig = syncedFirestoreChunkSignatures[cid]
                if (syncedSig != null && syncedSig != digest) {
                    pendingChunkIds.add(cid)
                }
                chunkSnapshots[cid] = LocalContentChunkSnapshot(
                    chunkId = cid,
                    type = normalizedType,
                    itemsMap = itemsMap,
                    itemsList = fixedItems,
                    count = itemsMap.size,
                    digest = digest,
                    canonicalItemsStr = canonicalStr,
                    maxItemUpdatedAt = maxUpdated
                )
            }
        } else {
            val sortedContent = allContent
                .sortedWith(
                    compareByDescending<ContentItem> { it.order }
                        .thenByDescending { it.createdAt }
                )
                .distinctBy { it.id }

            val (series, movies) = sortedContent.partition { CatalogSyncPayloadBuilder.isSeriesItem(it) }

            fun emitSnapshot(chunkId: String, normalizedType: String, slice: List<ContentItem>) {
                val itemsMap = linkedMapOf<String, Map<String, Any?>>()
                val fixedItems = ArrayList<ContentItem>(slice.size)
                var maxUpdated = ""
                var maxUpdatedMs = 0L
                var hasPendingUpdate = pendingBundle.contentReordered || pendingBundle.deletedContentIds.isNotEmpty()
                for (item in slice) {
                    val withChunk = item.copy(type = normalizedType, chunkId = chunkId)
                    fixedItems.add(withChunk)
                    val minified = CatalogSyncPayloadBuilder.minifyPreservingUpdatedAt(withChunk)
                    itemsMap[withChunk.id] = minified
                    if (pendingBundle.contentUpdates.containsKey(withChunk.id)) {
                        hasPendingUpdate = true
                    }
                    val itemTs = withChunk.updatedAt.ifBlank { withChunk.createdAt }
                    val itemMs = parsePureVersionTime(itemTs)
                    if (itemMs > maxUpdatedMs) {
                        maxUpdatedMs = itemMs
                        maxUpdated = itemTs
                    }
                }
                val canonicalStr = canonicalizeJson(itemsMap)
                val digest = sha256Hex(canonicalStr)
                val syncedSig = syncedFirestoreChunkSignatures[chunkId]
                if (hasPendingUpdate || (syncedSig != null && syncedSig != digest)) {
                    pendingChunkIds.add(chunkId)
                }
                chunkSnapshots[chunkId] = LocalContentChunkSnapshot(
                    chunkId = chunkId,
                    type = normalizedType,
                    itemsMap = itemsMap,
                    itemsList = fixedItems,
                    count = itemsMap.size,
                    digest = digest,
                    canonicalItemsStr = canonicalStr,
                    maxItemUpdatedAt = maxUpdated
                )
            }

            movies.chunked(ChunkCodec.CONTENT_CHUNK_MOVIE_SIZE).forEachIndexed { idx, slice ->
                emitSnapshot("movie_chunk_$idx", "movie", slice)
            }
            series.chunked(ChunkCodec.CONTENT_CHUNK_SERIES_SIZE).forEachIndexed { idx, slice ->
                emitSnapshot("series_chunk_$idx", "series", slice)
            }
        }

        // Metadata snapshot (preserve exact pulled order when not reordered locally)
        val sortedGenres = genres.sortedBy { it.order }.mapIndexed { idx, g ->
            val ord = if (pendingBundle.genresReordered || g.order <= 0) idx + 1 else g.order
            mapOf("id" to g.id, "name" to g.name, "order" to ord)
        }
        val sortedLangs = languages.sortedBy { it.order }.mapIndexed { idx, l ->
            val ord = if (pendingBundle.languagesReordered || l.order <= 0) idx + 1 else l.order
            mapOf("id" to l.id, "name" to l.name, "order" to ord)
        }
        val sortedQuals = qualities.sortedBy { it.order }.mapIndexed { idx, q ->
            val ord = if (pendingBundle.qualitiesReordered || q.order <= 0) idx + 1 else q.order
            linkedMapOf<String, Any>(
                "id" to q.id,
                "name" to q.name,
                "order" to ord
            ).apply {
                if (!q.color.isNullOrBlank()) put("color", q.color)
            }
        }
        val hasMeta = sortedGenres.isNotEmpty() || sortedLangs.isNotEmpty() || sortedQuals.isNotEmpty()
        val metaPending = pendingBundle.genreUpdates.isNotEmpty() ||
            pendingBundle.deletedGenreIds.isNotEmpty() ||
            pendingBundle.genresReordered ||
            pendingBundle.languageUpdates.isNotEmpty() ||
            pendingBundle.deletedLanguageIds.isNotEmpty() ||
            pendingBundle.languagesReordered ||
            pendingBundle.qualityUpdates.isNotEmpty() ||
            pendingBundle.deletedQualityIds.isNotEmpty() ||
            pendingBundle.qualitiesReordered
        val metaDigest = if (hasMeta) {
            computeChunkPayloadDigest(
                LocalSyncCategory.METADATA,
                mapOf(
                    "genres" to sortedGenres,
                    "languages" to sortedLangs,
                    "qualities" to sortedQuals
                )
            )
        } else ""
        val metaSnap = LocalMetadataSnapshot(
            hasData = hasMeta,
            genres = sortedGenres,
            languages = sortedLangs,
            qualities = sortedQuals,
            digest = metaDigest,
            pending = metaPending
        )

        // Collections snapshot (preserve pulled order and timestamps unless locally modified)
        val colPending = pendingBundle.collectionUpdates.isNotEmpty() ||
            pendingBundle.deletedCollectionIds.isNotEmpty() ||
            pendingBundle.collectionsReordered
        val sortedCols = collections.sortedBy { it.order }
        val colItemsMap = linkedMapOf<String, Map<String, Any>>()
        val fallbackColTs = if (colPending) {
            extractVersionString(localMetaVersions["collections"]).ifBlank { ChunkCodec.getNowUtcIso() }
        } else {
            ""
        }
        sortedCols.forEachIndexed { idx, col ->
            val ord = if (pendingBundle.collectionsReordered) idx + 1 else col.order
            colItemsMap[col.id] = linkedMapOf<String, Any>(
                "id" to col.id,
                "title" to col.title,
                "description" to (col.description ?: ""),
                "contentIds" to col.contentIds,
                "order" to ord,
                "createdAt" to col.createdAt.ifBlank { fallbackColTs },
                "updatedAt" to col.updatedAt.ifBlank { fallbackColTs }
            )
        }
        val hasCols = colItemsMap.isNotEmpty()
        val colDigest = if (hasCols) {
            computeChunkPayloadDigest(LocalSyncCategory.COLLECTIONS, colItemsMap)
        } else ""
        val colSnap = LocalCollectionsSnapshot(
            hasData = hasCols,
            itemsMap = colItemsMap,
            count = colItemsMap.size,
            latestChunkId = "collection_chunk_0",
            digest = colDigest,
            pending = colPending
        )

        // Settings snapshot (use rawSettingsData directly when no local edit is pending to avoid injecting default keys)
        val mergedRawSettings = if (!pendingSettingsUpdates && rawSettingsData.isNotEmpty()) {
            rawSettingsData.toMutableMap()
        } else {
            buildRawSettingsMapFromState(appSettings, rawSettingsData)
        }
        val hasSettings = mergedRawSettings.isNotEmpty()
        val publicSettings = sanitizePublicAppSettingsMap(mergedRawSettings)
        val adminSettings = extractAdminOnlyAppSettingsMap(mergedRawSettings)
        val settingsVersion = extractVersionString(mergedRawSettings["updatedAt"])
            .ifBlank { extractVersionString(localMetaVersions["settings"]) }
        val publicSettingsDigest = if (hasSettings) {
            computeChunkPayloadDigest(LocalSyncCategory.SETTINGS, publicSettings)
        } else ""
        val fullSettingsDigest = if (hasSettings) {
            computeFullAppSettingsDigest(mergedRawSettings)
        } else ""
        val settingsSnap = LocalFullSettingsSnapshot(
            hasData = hasSettings,
            publicSettings = publicSettings,
            adminSettings = adminSettings,
            mergedFullSettings = mergedRawSettings,
            version = settingsVersion,
            publicDigest = publicSettingsDigest,
            fullDigest = fullSettingsDigest,
            pending = pendingSettingsUpdates
        )

        // Reviews snapshot (compact public reviews for R2 / GitHub data/UserReviews.json)
        val compactById = linkedMapOf<String, Map<String, Any>>()
        for (rev in allUserReviews) {
            val compact = toCompactPublishedReview(rev) ?: continue
            val rid = compact["id"]?.toString().orEmpty()
            if (rid.isNotBlank()) compactById[rid] = compact
        }
        val adminReviewsList = compactById.values.sortedWith(
            compareByDescending<Map<String, Any>> { parsePureVersionTime(it["u"]) }
                .thenBy { it["id"]?.toString().orEmpty() }
        )
        var adminLatestRevAt = ""
        var adminLatestRevMs = 0L
        for (r in adminReviewsList) {
            val ts = r["u"]?.toString().orEmpty()
            val ms = parsePureVersionTime(ts)
            if (ms > adminLatestRevMs) {
                adminLatestRevMs = ms
                adminLatestRevAt = ts
            }
        }
        val cachedR2Parsed = cachedR2ReviewsJson?.takeIf { it.isNotBlank() }?.let { raw ->
            runCatching { parsePulledReviewsChunk(JSONObject(raw)) }.getOrNull()
        }
        val cachedR2Ms = parsePureVersionTime(cachedR2Parsed?.updatedAt)
        val useCachedR2Reviews = cachedR2Parsed != null && cachedR2Parsed.compactReviews.isNotEmpty() && (
            adminReviewsList.isEmpty() || cachedR2Ms >= adminLatestRevMs
            )
        val compactReviewsList = if (useCachedR2Reviews) cachedR2Parsed!!.compactReviews else adminReviewsList
        val latestRevAt = if (useCachedR2Reviews) cachedR2Parsed!!.updatedAt.ifBlank { adminLatestRevAt } else adminLatestRevAt
        val hasReviews = compactReviewsList.isNotEmpty()
        val reviewsDigest = if (hasReviews) {
            computeChunkPayloadDigest(LocalSyncCategory.REVIEWS, compactReviewsList)
        } else ""
        val reviewsSnap = LocalReviewsSnapshot(
            hasData = hasReviews,
            compactReviews = compactReviewsList,
            count = compactReviewsList.size,
            latestUpdatedAt = latestRevAt,
            digest = reviewsDigest
        )

        return LocalCatalogSnapshots(
            contentChunks = chunkSnapshots,
            metadata = metaSnap,
            collections = colSnap,
            settings = settingsSnap,
            reviews = reviewsSnap,
            playStore = localPlayStore,
            localMetaVersions = localMetaVersions,
            syncedFirestoreChunkSignatures = syncedFirestoreChunkSignatures,
            pendingChunkIds = pendingChunkIds
        )
    }

    // ==================== EVALUATE GITHUB / R2 TARGET DIFF ====================

    fun evaluateLocalTargetCatalogDiff(
        snapshots: LocalCatalogSnapshots,
        savedDigests: Map<String, SavedRemoteSyncRecord>,
        versionJson: JSONObject,
        existingFiles: List<String>,
        settingsFileExists: Boolean? = null,
        remoteDigests: Map<String, RemoteTargetDigestEntry> = emptyMap()
    ): EvaluatedDiffResult {
        val localMeta = snapshots.localMetaVersions
        val existingSet = existingFiles.map { it.trim().removePrefix("/").removePrefix("data/") }.toSet()
        val hasAnyLocalContent = snapshots.hasAnyLocalContentChunks
        val remoteChunksMap = getCompactChunksMap(versionJson)

        val allContentKeys = linkedSetOf<String>()
        allContentKeys.addAll(snapshots.contentChunks.keys)
        allContentKeys.addAll(remoteChunksMap.keys)
        existingSet.forEach { fname ->
            if ((fname.startsWith("movie_chunk_") || fname.startsWith("series_chunk_")) && fname.endsWith(".json")) {
                allContentKeys.add(fname.removeSuffix(".json"))
            }
        }
        val sortedContentKeys = sortContentChunkIds(allContentKeys)

        val items = mutableListOf<LocalRemoteDiffItem>()
        val pathsToVerify = mutableListOf<String>()
        val digestsToPersist = linkedMapOf<String, SavedRemoteSyncRecord>()

        // 0. Play Store Update (data/version.json)
        items.add(
            evaluatePlayStoreVsRemote(
                localPlayStore = snapshots.playStore,
                versionJson = versionJson,
                savedPlayStoreSync = savedDigests[PLAYSTORE_DIFF_KEY]
            )
        )

        // 1. Content chunks
        for (cid in sortedContentKeys) {
            val localChunk = snapshots.contentChunks[cid]
            val hasLocal = localChunk != null
            val hasFsPending = snapshots.pendingChunkIds.contains(cid)
            val metaVer = extractVersionString(localMeta[cid])
            val localVer = if (hasLocal) {
                if (hasFsPending && localChunk != null && localChunk.maxItemUpdatedAt.isNotBlank() &&
                    isPureTimestampOutdated(localChunk.maxItemUpdatedAt, metaVer)
                ) {
                    localChunk.maxItemUpdatedAt
                } else {
                    metaVer
                }
            } else ""

            val remoteEntryVer = remoteChunksMap[cid]
            val remoteVer = remoteEntryVer?.updatedAt.orEmpty()
            val remoteCount = remoteEntryVer?.count
            val filePath = "data/$cid.json"
            val fileExists = existingSet.contains("$cid.json")
            val verifiedDigest = remoteDigests[filePath]?.digest?.takeIf { it.isNotBlank() }

            val evalRes = evaluateLocalVsRemoteStatus(
                hasLocalData = hasLocal,
                hasAnyLocalContentChunks = hasAnyLocalContent,
                fileExistsOnRemote = fileExists,
                localVersion = localVer,
                remoteVersion = remoteVer,
                localCount = localChunk?.count,
                remoteCount = remoteCount,
                localDigest = localChunk?.digest,
                savedRemoteSync = savedDigests[cid],
                remoteDigest = verifiedDigest,
                hasFirestorePendingFlag = hasFsPending
            )

            if (evalRes.needsRemoteVerify && verifiedDigest == null) {
                pathsToVerify.add(filePath)
            }
            if (evalRes.verifiedInSync && localChunk != null && remoteVer.isNotBlank()) {
                digestsToPersist[cid] = SavedRemoteSyncRecord(digest = localChunk.digest, remoteVersion = remoteVer)
            }

            items.add(
                LocalRemoteDiffItem(
                    key = cid,
                    category = LocalSyncCategory.CONTENT,
                    label = cid,
                    filePath = filePath,
                    localVersion = if (hasLocal) localVer.ifBlank { "Local cache ready" } else "",
                    remoteVersion = remoteVer,
                    localCount = localChunk?.count,
                    remoteCount = remoteCount,
                    hasLocalPending = evalRes.hasLocalPending,
                    fileExistsOnRemote = fileExists,
                    canDeleteRemote = !hasLocal && fileExists && evalRes.syncAction == SyncAction.DELETE_REMOTE,
                    status = evalRes.status,
                    syncAction = evalRes.syncAction,
                    newerSide = evalRes.newerSide,
                    diffReason = evalRes.diffReason
                )
            )
        }

        // 2. Metadata
        val remoteMetaVer = parseCompactVersionEntry(versionJson.opt("metadata")).updatedAt
        val metaExists = existingSet.contains("metadata.json")
        if (snapshots.metadata.hasData || metaExists || remoteMetaVer.isNotBlank()) {
            val localMetaVer = if (snapshots.metadata.hasData) extractVersionString(localMeta["metadata"]) else ""
            val verifiedDigest = remoteDigests[DIRECT_METADATA_PATH]?.digest?.takeIf { it.isNotBlank() }
            val evalRes = evaluateLocalVsRemoteStatus(
                hasLocalData = snapshots.metadata.hasData,
                fileExistsOnRemote = metaExists,
                localVersion = localMetaVer,
                remoteVersion = remoteMetaVer,
                localDigest = snapshots.metadata.digest.takeIf { it.isNotBlank() },
                savedRemoteSync = savedDigests["metadata"],
                remoteDigest = verifiedDigest,
                hasFirestorePendingFlag = snapshots.metadata.pending
            )
            if (evalRes.needsRemoteVerify && verifiedDigest == null) {
                pathsToVerify.add(DIRECT_METADATA_PATH)
            }
            if (evalRes.verifiedInSync && snapshots.metadata.digest.isNotBlank() && remoteMetaVer.isNotBlank()) {
                digestsToPersist["metadata"] = SavedRemoteSyncRecord(
                    digest = snapshots.metadata.digest,
                    remoteVersion = remoteMetaVer
                )
            }
            items.add(
                LocalRemoteDiffItem(
                    key = "metadata",
                    category = LocalSyncCategory.METADATA,
                    label = "Metadata (Genres / Languages / Qualities)",
                    filePath = DIRECT_METADATA_PATH,
                    localVersion = if (snapshots.metadata.hasData) localMetaVer.ifBlank { "Local cache ready" } else "",
                    remoteVersion = remoteMetaVer,
                    hasLocalPending = evalRes.hasLocalPending,
                    fileExistsOnRemote = metaExists,
                    canDeleteRemote = false,
                    status = evalRes.status,
                    syncAction = evalRes.syncAction,
                    newerSide = evalRes.newerSide,
                    diffReason = evalRes.diffReason
                )
            )
        }

        // 3. Collections
        val parsedRemoteCol = parseCompactVersionEntry(versionJson.opt("Collections") ?: versionJson.opt("collections"))
        val remoteColVer = parsedRemoteCol.updatedAt
        val colExists = existingSet.contains("collections.json")
        if (snapshots.collections.hasData || colExists || remoteColVer.isNotBlank()) {
            val localColVer = if (snapshots.collections.hasData) extractVersionString(localMeta["collections"]) else ""
            val verifiedDigest = remoteDigests[DIRECT_COLLECTIONS_PATH]?.digest?.takeIf { it.isNotBlank() }
            val evalRes = evaluateLocalVsRemoteStatus(
                hasLocalData = snapshots.collections.hasData,
                fileExistsOnRemote = colExists,
                localVersion = localColVer,
                remoteVersion = remoteColVer,
                localCount = if (snapshots.collections.hasData) snapshots.collections.count else null,
                remoteCount = parsedRemoteCol.count,
                localDigest = snapshots.collections.digest.takeIf { it.isNotBlank() },
                savedRemoteSync = savedDigests["collections"],
                remoteDigest = verifiedDigest,
                hasFirestorePendingFlag = snapshots.collections.pending
            )
            if (evalRes.needsRemoteVerify && verifiedDigest == null) {
                pathsToVerify.add(DIRECT_COLLECTIONS_PATH)
            }
            if (evalRes.verifiedInSync && snapshots.collections.digest.isNotBlank() && remoteColVer.isNotBlank()) {
                digestsToPersist["collections"] = SavedRemoteSyncRecord(
                    digest = snapshots.collections.digest,
                    remoteVersion = remoteColVer
                )
            }
            items.add(
                LocalRemoteDiffItem(
                    key = "collections",
                    category = LocalSyncCategory.COLLECTIONS,
                    label = "Collections (Curated Packs)",
                    filePath = DIRECT_COLLECTIONS_PATH,
                    localVersion = if (snapshots.collections.hasData) localColVer.ifBlank { "Local cache ready" } else "",
                    remoteVersion = remoteColVer,
                    localCount = if (snapshots.collections.hasData) snapshots.collections.count else null,
                    remoteCount = parsedRemoteCol.count,
                    latestChunkId = snapshots.collections.latestChunkId,
                    hasLocalPending = evalRes.hasLocalPending,
                    fileExistsOnRemote = colExists,
                    canDeleteRemote = false,
                    status = evalRes.status,
                    syncAction = evalRes.syncAction,
                    newerSide = evalRes.newerSide,
                    diffReason = evalRes.diffReason
                )
            )
        }

        // 4. App Settings (data/appsettings.json)
        val remoteSetVer = parseCompactVersionEntry(versionJson.opt("Settings") ?: versionJson.opt("settings")).updatedAt
        val setExists = settingsFileExists ?: remoteSetVer.isNotBlank()
        if (snapshots.settings.hasData || setExists || remoteSetVer.isNotBlank()) {
            val localSetVer = if (snapshots.settings.hasData) {
                snapshots.settings.version.ifBlank { extractVersionString(localMeta["settings"]) }
            } else ""
            val verifiedDigest = remoteDigests[DIRECT_APP_SETTINGS_PATH]?.digest?.takeIf { it.isNotBlank() }
            val evalRes = evaluateLocalVsRemoteStatus(
                hasLocalData = snapshots.settings.hasData,
                fileExistsOnRemote = setExists,
                localVersion = localSetVer,
                remoteVersion = remoteSetVer,
                localDigest = snapshots.settings.publicDigest.takeIf { it.isNotBlank() },
                savedRemoteSync = savedDigests["settings"],
                remoteDigest = verifiedDigest,
                hasFirestorePendingFlag = snapshots.settings.pending
            )
            if (evalRes.needsRemoteVerify && verifiedDigest == null) {
                pathsToVerify.add(DIRECT_APP_SETTINGS_PATH)
            }
            if (evalRes.verifiedInSync && snapshots.settings.publicDigest.isNotBlank() && remoteSetVer.isNotBlank()) {
                digestsToPersist["settings"] = SavedRemoteSyncRecord(
                    digest = snapshots.settings.publicDigest,
                    remoteVersion = remoteSetVer
                )
            }
            items.add(
                LocalRemoteDiffItem(
                    key = "settings",
                    category = LocalSyncCategory.SETTINGS,
                    label = "App Settings (Public Config)",
                    filePath = DIRECT_APP_SETTINGS_PATH,
                    localVersion = if (snapshots.settings.hasData) localSetVer.ifBlank { "Local cache ready" } else "",
                    remoteVersion = remoteSetVer,
                    hasLocalPending = evalRes.hasLocalPending,
                    fileExistsOnRemote = setExists,
                    canDeleteRemote = false,
                    status = evalRes.status,
                    syncAction = evalRes.syncAction,
                    newerSide = evalRes.newerSide,
                    diffReason = evalRes.diffReason
                )
            )
        }

        // 5. User Reviews (data/UserReviews.json)
        val parsedRemoteRev = parseCompactVersionEntry(versionJson.opt("UserReviews") ?: versionJson.opt("userReviews"))
        val remoteRevVer = parsedRemoteRev.updatedAt
        val revExists = existingSet.contains("UserReviews.json")
        if (snapshots.reviews.hasData || revExists || remoteRevVer.isNotBlank()) {
            val localRevVer = if (snapshots.reviews.hasData) {
                resolveLocalReviewsVersion(
                    latestItemUpdatedAt = snapshots.reviews.latestUpdatedAt,
                    metaEntry = localMeta["userReviews"]
                )
            } else ""
            val verifiedDigest = remoteDigests[DIRECT_USER_REVIEWS_PATH]?.digest?.takeIf { it.isNotBlank() }
            val evalRes = evaluateLocalVsRemoteStatus(
                hasLocalData = snapshots.reviews.hasData,
                fileExistsOnRemote = revExists,
                localVersion = localRevVer,
                remoteVersion = remoteRevVer,
                localCount = if (snapshots.reviews.hasData) snapshots.reviews.count else null,
                remoteCount = parsedRemoteRev.count,
                localDigest = snapshots.reviews.digest.takeIf { it.isNotBlank() },
                savedRemoteSync = savedDigests["userReviews"],
                remoteDigest = verifiedDigest,
                hasFirestorePendingFlag = false
            )
            if (evalRes.needsRemoteVerify && verifiedDigest == null) {
                pathsToVerify.add(DIRECT_USER_REVIEWS_PATH)
            }
            if (evalRes.verifiedInSync && snapshots.reviews.digest.isNotBlank() && remoteRevVer.isNotBlank()) {
                digestsToPersist["userReviews"] = SavedRemoteSyncRecord(
                    digest = snapshots.reviews.digest,
                    remoteVersion = remoteRevVer
                )
            }
            items.add(
                LocalRemoteDiffItem(
                    key = "reviews",
                    category = LocalSyncCategory.REVIEWS,
                    label = "User Reviews (UserRatings & Feedback)",
                    filePath = DIRECT_USER_REVIEWS_PATH,
                    localVersion = if (snapshots.reviews.hasData) localRevVer.ifBlank { "Local cache ready" } else "",
                    remoteVersion = remoteRevVer,
                    localCount = if (snapshots.reviews.hasData) snapshots.reviews.count else null,
                    remoteCount = parsedRemoteRev.count,
                    hasLocalPending = evalRes.hasLocalPending,
                    fileExistsOnRemote = revExists,
                    canDeleteRemote = false,
                    status = evalRes.status,
                    syncAction = evalRes.syncAction,
                    newerSide = evalRes.newerSide,
                    diffReason = evalRes.diffReason
                )
            )
        }

        return EvaluatedDiffResult(
            items = items,
            pathsToVerify = pathsToVerify,
            keysNeedingRemoteVerify = emptyList(),
            digestsToPersist = digestsToPersist
        )
    }

    // ==================== EVALUATE FIRESTORE TARGET DIFF ====================

    fun evaluateLocalFirestoreDiff(
        snapshots: LocalCatalogSnapshots,
        savedDigests: Map<String, SavedRemoteSyncRecord>,
        remoteVersions: Map<String, Any?>,
        includeSettings: Boolean = true,
        remoteDigests: Map<String, RemoteTargetDigestEntry> = emptyMap()
    ): EvaluatedDiffResult {
        val localMeta = snapshots.localMetaVersions
        val hasAnyLocalContent = snapshots.hasAnyLocalContentChunks
        val remoteContentKeys = remoteVersions.keys
            .filter { it.startsWith("movie_chunk_") || it.startsWith("series_chunk_") }
        val sortedContentKeys = sortContentChunkIds(snapshots.contentChunks.keys + remoteContentKeys)

        val items = mutableListOf<LocalRemoteDiffItem>()
        val keysNeedingVerify = mutableListOf<FirestoreVerifyKey>()
        val digestsToPersist = linkedMapOf<String, SavedRemoteSyncRecord>()

        // 1. Content chunks
        for (cid in sortedContentKeys) {
            val localChunk = snapshots.contentChunks[cid]
            val hasLocal = localChunk != null
            val hasFsPending = snapshots.pendingChunkIds.contains(cid)
            val metaVer = extractVersionString(localMeta[cid])
            val localVer = if (hasLocal) {
                if (hasFsPending && localChunk != null && localChunk.maxItemUpdatedAt.isNotBlank() &&
                    isPureTimestampOutdated(localChunk.maxItemUpdatedAt, metaVer)
                ) {
                    localChunk.maxItemUpdatedAt
                } else {
                    metaVer
                }
            } else ""

            val remoteEntry = remoteVersions[cid]
            val remoteVer = extractVersionString(remoteEntry)
            val parsedEntry = parseCompactVersionEntry(remoteEntry)
            val remoteDigestEntry = remoteDigests[cid]
            val remoteCount = parsedEntry.count ?: remoteDigestEntry?.count
            val existsOnRemote = remoteEntry != null

            val evalRes = evaluateLocalVsRemoteStatus(
                hasLocalData = hasLocal,
                hasAnyLocalContentChunks = hasAnyLocalContent,
                fileExistsOnRemote = existsOnRemote,
                localVersion = localVer,
                remoteVersion = remoteVer,
                localCount = localChunk?.count,
                remoteCount = remoteCount,
                localDigest = localChunk?.digest,
                savedRemoteSync = savedDigests[cid],
                remoteDigest = remoteDigestEntry?.digest,
                hasFirestorePendingFlag = hasFsPending
            )

            if (evalRes.needsRemoteVerify && remoteDigestEntry == null) {
                keysNeedingVerify.add(FirestoreVerifyKey(key = cid, category = LocalSyncCategory.CONTENT))
            }
            if (evalRes.verifiedInSync && localChunk != null && remoteVer.isNotBlank()) {
                digestsToPersist[cid] = SavedRemoteSyncRecord(digest = localChunk.digest, remoteVersion = remoteVer)
            }

            items.add(
                LocalRemoteDiffItem(
                    key = cid,
                    category = LocalSyncCategory.CONTENT,
                    label = cid,
                    filePath = "content_chunks/$cid",
                    localVersion = if (hasLocal) localVer.ifBlank { "Local cache ready" } else "",
                    remoteVersion = remoteVer,
                    localCount = localChunk?.count,
                    remoteCount = remoteCount,
                    hasLocalPending = evalRes.hasLocalPending,
                    fileExistsOnRemote = existsOnRemote,
                    canDeleteRemote = !hasLocal && existsOnRemote && evalRes.syncAction == SyncAction.DELETE_REMOTE,
                    status = evalRes.status,
                    syncAction = evalRes.syncAction,
                    newerSide = evalRes.newerSide,
                    diffReason = evalRes.diffReason
                )
            )
        }

        // 2. Metadata
        val remoteMetaEntry = remoteVersions["metadata"]
        val remoteMetaVer = extractVersionString(remoteMetaEntry)
        val metaExists = remoteMetaEntry != null
        if (snapshots.metadata.hasData || metaExists) {
            val localMetaVer = if (snapshots.metadata.hasData) extractVersionString(localMeta["metadata"]) else ""
            val remoteDigestEntry = remoteDigests["metadata"]
            val evalRes = evaluateLocalVsRemoteStatus(
                hasLocalData = snapshots.metadata.hasData,
                fileExistsOnRemote = metaExists,
                localVersion = localMetaVer,
                remoteVersion = remoteMetaVer,
                localDigest = snapshots.metadata.digest.takeIf { it.isNotBlank() },
                savedRemoteSync = savedDigests["metadata"],
                remoteDigest = remoteDigestEntry?.digest,
                hasFirestorePendingFlag = snapshots.metadata.pending
            )
            if (evalRes.needsRemoteVerify && remoteDigestEntry == null) {
                keysNeedingVerify.add(FirestoreVerifyKey(key = "metadata", category = LocalSyncCategory.METADATA))
            }
            if (evalRes.verifiedInSync && snapshots.metadata.digest.isNotBlank() && remoteMetaVer.isNotBlank()) {
                digestsToPersist["metadata"] = SavedRemoteSyncRecord(
                    digest = snapshots.metadata.digest,
                    remoteVersion = remoteMetaVer
                )
            }
            items.add(
                LocalRemoteDiffItem(
                    key = "metadata",
                    category = LocalSyncCategory.METADATA,
                    label = "Metadata (Genres / Languages / Qualities)",
                    filePath = "content_chunks/metadata",
                    localVersion = if (snapshots.metadata.hasData) localMetaVer.ifBlank { "Local cache ready" } else "",
                    remoteVersion = remoteMetaVer,
                    hasLocalPending = evalRes.hasLocalPending,
                    fileExistsOnRemote = metaExists,
                    canDeleteRemote = false,
                    status = evalRes.status,
                    syncAction = evalRes.syncAction,
                    newerSide = evalRes.newerSide,
                    diffReason = evalRes.diffReason
                )
            )
        }

        // 3. Collections
        val remoteColEntry = remoteVersions["collections"] ?: remoteVersions["Collections"]
        val remoteColVer = extractVersionString(remoteColEntry)
        val parsedColEntry = parseCompactVersionEntry(remoteColEntry)
        val remoteColLatest = parsedColEntry.latestChunkId ?: if (remoteColEntry != null) "collection_chunk_0" else null
        val colExists = remoteColEntry != null
        if (snapshots.collections.hasData || colExists) {
            val localColVer = if (snapshots.collections.hasData) extractVersionString(localMeta["collections"]) else ""
            val remoteDigestEntry = remoteDigests["collections"]
            val remoteColCount = parsedColEntry.count ?: remoteDigestEntry?.count
            val evalRes = evaluateLocalVsRemoteStatus(
                hasLocalData = snapshots.collections.hasData,
                fileExistsOnRemote = colExists,
                localVersion = localColVer,
                remoteVersion = remoteColVer,
                localCount = if (snapshots.collections.hasData) snapshots.collections.count else null,
                remoteCount = remoteColCount,
                localDigest = snapshots.collections.digest.takeIf { it.isNotBlank() },
                savedRemoteSync = savedDigests["collections"],
                remoteDigest = remoteDigestEntry?.digest,
                hasFirestorePendingFlag = snapshots.collections.pending
            )
            if (evalRes.needsRemoteVerify && remoteDigestEntry == null) {
                keysNeedingVerify.add(
                    FirestoreVerifyKey(
                        key = "collections",
                        category = LocalSyncCategory.COLLECTIONS,
                        remoteLatestChunkId = remoteColLatest
                    )
                )
            }
            if (evalRes.verifiedInSync && snapshots.collections.digest.isNotBlank() && remoteColVer.isNotBlank()) {
                digestsToPersist["collections"] = SavedRemoteSyncRecord(
                    digest = snapshots.collections.digest,
                    remoteVersion = remoteColVer
                )
            }
            items.add(
                LocalRemoteDiffItem(
                    key = "collections",
                    category = LocalSyncCategory.COLLECTIONS,
                    label = "Collections (Curated Packs)",
                    filePath = "collection_chunks",
                    localVersion = if (snapshots.collections.hasData) localColVer.ifBlank { "Local cache ready" } else "",
                    remoteVersion = remoteColVer,
                    localCount = if (snapshots.collections.hasData) snapshots.collections.count else null,
                    remoteCount = remoteColCount,
                    latestChunkId = snapshots.collections.latestChunkId,
                    remoteLatestChunkId = remoteColLatest,
                    hasLocalPending = evalRes.hasLocalPending,
                    fileExistsOnRemote = colExists,
                    canDeleteRemote = false,
                    status = evalRes.status,
                    syncAction = evalRes.syncAction,
                    newerSide = evalRes.newerSide,
                    diffReason = evalRes.diffReason
                )
            )
        }

        // 4. App Settings (Full Admin + Public Config)
        if (includeSettings) {
            val remoteSetEntry = remoteVersions["settings"] ?: remoteVersions["Settings"]
            val remoteDigestEntry = remoteDigests["settings"]
            val remoteSetVer = extractVersionString(remoteSetEntry).ifBlank {
                extractVersionString(remoteDigestEntry?.updatedAt)
            }
            val setExists = remoteSetEntry != null || remoteDigestEntry != null
            if (snapshots.settings.hasData || setExists) {
                val localSetVer = if (snapshots.settings.hasData) {
                    snapshots.settings.version.ifBlank { extractVersionString(localMeta["settings"]) }
                } else ""
                val evalRes = evaluateLocalVsRemoteStatus(
                    hasLocalData = snapshots.settings.hasData,
                    fileExistsOnRemote = setExists,
                    localVersion = localSetVer,
                    remoteVersion = remoteSetVer,
                    localDigest = snapshots.settings.fullDigest.takeIf { it.isNotBlank() },
                    savedRemoteSync = savedDigests["settings"],
                    remoteDigest = remoteDigestEntry?.digest,
                    hasFirestorePendingFlag = snapshots.settings.pending
                )
                if (evalRes.needsRemoteVerify && remoteDigestEntry == null) {
                    keysNeedingVerify.add(FirestoreVerifyKey(key = "settings", category = LocalSyncCategory.SETTINGS))
                }
                if (evalRes.verifiedInSync && snapshots.settings.fullDigest.isNotBlank() && remoteSetVer.isNotBlank()) {
                    digestsToPersist["settings"] = SavedRemoteSyncRecord(
                        digest = snapshots.settings.fullDigest,
                        remoteVersion = remoteSetVer
                    )
                }
                items.add(
                    LocalRemoteDiffItem(
                        key = "settings",
                        category = LocalSyncCategory.SETTINGS,
                        label = "App Settings (Full Admin + Public Config)",
                        filePath = "settings/app_settings + settings/admin_settings",
                        localVersion = if (snapshots.settings.hasData) localSetVer.ifBlank { "Local cache ready" } else "",
                        remoteVersion = remoteSetVer,
                        hasLocalPending = evalRes.hasLocalPending,
                        fileExistsOnRemote = setExists,
                        canDeleteRemote = false,
                        status = evalRes.status,
                        syncAction = evalRes.syncAction,
                        newerSide = evalRes.newerSide,
                        diffReason = evalRes.diffReason
                    )
                )
            }
        }

        return EvaluatedDiffResult(
            items = items,
            pathsToVerify = emptyList(),
            keysNeedingRemoteVerify = keysNeedingVerify,
            digestsToPersist = digestsToPersist
        )
    }

    // ==================== PLAN HELPERS (PULL / PUSH / FORCE / SMART) ====================

    fun getPullableDiffItems(diffItems: List<LocalRemoteDiffItem>, forceAll: Boolean): List<LocalRemoteDiffItem> {
        return diffItems.filter { item ->
            val existsRemotely = item.fileExistsOnRemote || item.remoteVersion.isNotBlank()
            if (!existsRemotely) {
                false
            } else if (forceAll) {
                true
            } else {
                item.syncAction == SyncAction.PULL
            }
        }
    }

    fun getPushableDiffItems(diffItems: List<LocalRemoteDiffItem>, forceAll: Boolean): PushableItemsSplit {
        if (forceAll) {
            return PushableItemsSplit(
                itemsToSync = diffItems.filter {
                    it.status != SyncDiffStatus.REMOVED &&
                        !(it.category == LocalSyncCategory.PLAYSTORE && it.localVersion.isBlank())
                },
                itemsToRemove = diffItems.filter { it.status == SyncDiffStatus.REMOVED && it.canDeleteRemote }
            )
        }
        return PushableItemsSplit(
            itemsToSync = diffItems.filter { it.syncAction == SyncAction.PUSH },
            itemsToRemove = diffItems.filter { it.syncAction == SyncAction.DELETE_REMOTE && it.canDeleteRemote }
        )
    }

    fun getBidirectionalSyncPlan(diffItems: List<LocalRemoteDiffItem>): BidirectionalSyncPlan {
        val itemsToPull = getPullableDiffItems(diffItems, forceAll = false)
        val pushSplit = getPushableDiffItems(diffItems, forceAll = false)
        return BidirectionalSyncPlan(
            itemsToPull = itemsToPull,
            itemsToPush = pushSplit.itemsToSync,
            itemsToRemove = pushSplit.itemsToRemove,
            totalChanges = itemsToPull.size + pushSplit.itemsToSync.size + pushSplit.itemsToRemove.size
        )
    }

    /**
     * Plans the Content-tab R2 refresh flow:
     * - Checks and compares local cache vs R2.
     * - Pushes items that need pushing (local newer / local-only / deleted locally after sync).
     * - Fetches ONLY newer versions from R2 (plus remote chunks missing locally), never force-pulling.
     */
    fun extractR2RefreshPlan(diffItems: List<LocalRemoteDiffItem>): R2RefreshPlan {
        val catalogItems = diffItems.filter { it.category != LocalSyncCategory.PLAYSTORE }
        val pushSplit = getPushableDiffItems(catalogItems, forceAll = false)
        val newerRemote = catalogItems.filter { item ->
            item.syncAction == SyncAction.PULL &&
                (item.fileExistsOnRemote || item.remoteVersion.isNotBlank()) &&
                (
                    item.status == SyncDiffStatus.REMOVED ||
                        (item.status == SyncDiffStatus.OUTDATED && item.newerSide == NewerSide.REMOTE)
                    )
        }
        return R2RefreshPlan(
            itemsToPush = pushSplit.itemsToSync,
            itemsToRemove = pushSplit.itemsToRemove,
            newerRemoteItems = newerRemote
        )
    }

    // ==================== SELECTIVE PAYLOAD BUILDER (GITHUB & R2) ====================

    fun buildSelectiveUploadPayload(
        snapshots: LocalCatalogSnapshots,
        itemsToSync: List<LocalRemoteDiffItem>,
        itemsToRemove: List<LocalRemoteDiffItem>,
        remoteVersionJson: JSONObject
    ): SelectiveUploadPayload {
        val files = JSONArray()
        val deletePaths = JSONArray()
        val removeChunkIds = JSONArray()
        val chunksVersionMap = JSONObject()
        val versionUpdates = JSONObject()
        val stagedDigests = linkedMapOf<String, String>()
        val stagedRemoteVersions = linkedMapOf<String, String>()
        val stagedLocalVersions = linkedMapOf<String, String>()
        val syncedSigs = linkedMapOf<String, String>()

        val remoteChunksMap = getCompactChunksMap(remoteVersionJson)
        var hasChunkEntries = false

        fun resolveEffectiveUploadVer(localRaw: String, remoteRaw: String): String {
            val cleanLocal = localRaw.trim().takeIf { it != "Local cache ready" }.orEmpty()
            return if (cleanLocal.isNotBlank() && isPureTimestampOutdated(cleanLocal, remoteRaw)) {
                cleanLocal
            } else {
                nextMonotonicUtcVersion(cleanLocal, remoteRaw)
            }
        }

        for (item in itemsToSync) {
            when (item.category) {
                LocalSyncCategory.CONTENT -> {
                    val snap = snapshots.contentChunks[item.key] ?: continue
                    val remoteTs = remoteChunksMap[snap.chunkId]?.updatedAt.orEmpty()
                    val localTs = item.localVersion.takeIf { it.isNotBlank() && it != "Local cache ready" }
                        ?: extractVersionString(snapshots.localMetaVersions[snap.chunkId])
                    val updatedAt = resolveEffectiveUploadVer(localTs, remoteTs)

                    val itemsJson = JSONObject()
                    snap.itemsMap.forEach { (itemId, rawMap) ->
                        itemsJson.put(itemId, ChunkCodec.mapToJson(rawMap))
                    }
                    val filePath = "data/${snap.chunkId}.json"
                    val payloadObj = JSONObject().apply {
                        put("chunkId", snap.chunkId)
                        put("updatedAt", updatedAt)
                        put("count", snap.count)
                        put("items", itemsJson)
                    }
                    files.put(
                        JSONObject().apply {
                            put("path", filePath)
                            put("content", payloadObj.toString())
                        }
                    )
                    chunksVersionMap.put(
                        snap.chunkId,
                        JSONObject().apply {
                            put("updatedAt", updatedAt)
                            put("count", snap.count)
                            put("path", filePath)
                        }
                    )
                    hasChunkEntries = true
                    stagedDigests[snap.chunkId] = snap.digest
                    stagedRemoteVersions[snap.chunkId] = updatedAt
                    stagedLocalVersions[snap.chunkId] = updatedAt
                    syncedSigs[snap.chunkId] = snap.digest
                }

                LocalSyncCategory.METADATA -> {
                    if (!snapshots.metadata.hasData) continue
                    val remoteTs = parseCompactVersionEntry(remoteVersionJson.opt("metadata")).updatedAt
                    val localTs = extractVersionString(snapshots.localMetaVersions["metadata"])
                    val updatedAt = resolveEffectiveUploadVer(localTs, remoteTs)

                    val genresArr = JSONArray().apply {
                        snapshots.metadata.genres.forEach { g -> put(ChunkCodec.mapToJson(g)) }
                    }
                    val langsArr = JSONArray().apply {
                        snapshots.metadata.languages.forEach { l -> put(ChunkCodec.mapToJson(l)) }
                    }
                    val qualsArr = JSONArray().apply {
                        snapshots.metadata.qualities.forEach { q -> put(ChunkCodec.mapToJson(q)) }
                    }
                    val payloadObj = JSONObject().apply {
                        put("updatedAt", updatedAt)
                        put("genres", genresArr)
                        put("languages", langsArr)
                        put("qualities", qualsArr)
                    }
                    files.put(
                        JSONObject().apply {
                            put("path", DIRECT_METADATA_PATH)
                            put("content", payloadObj.toString())
                        }
                    )
                    versionUpdates.put(
                        "metadata",
                        JSONObject().apply {
                            put("updatedAt", updatedAt)
                            put("path", DIRECT_METADATA_PATH)
                        }
                    )
                    stagedDigests["metadata"] = snapshots.metadata.digest
                    stagedRemoteVersions["metadata"] = updatedAt
                    stagedLocalVersions["metadata"] = updatedAt
                }

                LocalSyncCategory.COLLECTIONS -> {
                    if (!snapshots.collections.hasData) continue
                    val remoteTs = parseCompactVersionEntry(
                        remoteVersionJson.opt("Collections") ?: remoteVersionJson.opt("collections")
                    ).updatedAt
                    val localTs = extractVersionString(snapshots.localMetaVersions["collections"])
                    val updatedAt = resolveEffectiveUploadVer(localTs, remoteTs)

                    val itemsJson = JSONObject()
                    snapshots.collections.itemsMap.forEach { (id, m) ->
                        itemsJson.put(id, ChunkCodec.mapToJson(m))
                    }
                    val payloadObj = JSONObject().apply {
                        put("updatedAt", updatedAt)
                        put("latestChunkId", snapshots.collections.latestChunkId)
                        put("count", snapshots.collections.count)
                        put("items", itemsJson)
                    }
                    files.put(
                        JSONObject().apply {
                            put("path", DIRECT_COLLECTIONS_PATH)
                            put("content", payloadObj.toString())
                        }
                    )
                    versionUpdates.put(
                        "collections",
                        JSONObject().apply {
                            put("updatedAt", updatedAt)
                            put("latestChunkId", snapshots.collections.latestChunkId)
                            put("count", snapshots.collections.count)
                            put("path", DIRECT_COLLECTIONS_PATH)
                        }
                    )
                    stagedDigests["collections"] = snapshots.collections.digest
                    stagedRemoteVersions["collections"] = updatedAt
                    stagedLocalVersions["collections"] = updatedAt
                }

                LocalSyncCategory.SETTINGS -> {
                    if (!snapshots.settings.hasData) continue
                    val remoteTs = parseCompactVersionEntry(
                        remoteVersionJson.opt("Settings") ?: remoteVersionJson.opt("settings")
                    ).updatedAt
                    val localTs = snapshots.settings.version.ifBlank {
                        extractVersionString(snapshots.localMetaVersions["settings"])
                    }
                    val updatedAt = resolveEffectiveUploadVer(localTs, remoteTs)
                    val cleanPublic = sanitizePublicAppSettingsMap(
                        snapshots.settings.publicSettings,
                        updatedAtOverride = updatedAt
                    )
                    files.put(
                        JSONObject().apply {
                            put("path", DIRECT_APP_SETTINGS_PATH)
                            put("content", ChunkCodec.mapToJson(cleanPublic).toString())
                        }
                    )
                    versionUpdates.put(
                        "settings",
                        JSONObject().apply {
                            put("updatedAt", updatedAt)
                            put("path", DIRECT_APP_SETTINGS_PATH)
                        }
                    )
                    stagedDigests["settings"] = snapshots.settings.publicDigest
                    stagedRemoteVersions["settings"] = updatedAt
                    stagedLocalVersions["settings"] = updatedAt
                }

                LocalSyncCategory.REVIEWS -> {
                    if (!snapshots.reviews.hasData) continue
                    val remoteTs = parseCompactVersionEntry(
                        remoteVersionJson.opt("UserReviews") ?: remoteVersionJson.opt("userReviews")
                    ).updatedAt
                    val localTs = resolveLocalReviewsVersion(
                        latestItemUpdatedAt = snapshots.reviews.latestUpdatedAt,
                        metaEntry = snapshots.localMetaVersions["userReviews"]
                    )
                    val updatedAt = resolveEffectiveUploadVer(localTs, remoteTs)
                    val reviewsArr = JSONArray().apply {
                        snapshots.reviews.compactReviews.forEach { r -> put(ChunkCodec.mapToJson(r)) }
                    }
                    val payloadObj = JSONObject().apply {
                        put("updatedAt", updatedAt)
                        put("count", snapshots.reviews.count)
                        put("items", reviewsArr)
                    }
                    files.put(
                        JSONObject().apply {
                            put("path", DIRECT_USER_REVIEWS_PATH)
                            put("content", payloadObj.toString())
                        }
                    )
                    versionUpdates.put(
                        "userReviews",
                        JSONObject().apply {
                            put("updatedAt", updatedAt)
                            put("count", snapshots.reviews.count)
                            put("path", DIRECT_USER_REVIEWS_PATH)
                        }
                    )
                    stagedDigests["userReviews"] = snapshots.reviews.digest
                    stagedRemoteVersions["userReviews"] = updatedAt
                    stagedLocalVersions["userReviews"] = updatedAt
                }

                LocalSyncCategory.PLAYSTORE -> {
                    val ps = snapshots.playStore ?: continue
                    if (!isValidPlayStoreForPush(ps)) continue
                    val playVer = ps.playVersion.trim()
                    val playBuild = ps.playBuild ?: continue
                    versionUpdates.put(
                        "playStore",
                        JSONObject().apply {
                            put("playVersion", playVer)
                            put("playBuild", playBuild)
                            if (ps.whatsNewEdited && ps.playWhatsNew.trim().isNotBlank()) {
                                put("playWhatsNew", ps.playWhatsNew.trim())
                                put("updateWhatsNew", true)
                            }
                        }
                    )
                }
            }
        }

        for (rem in itemsToRemove) {
            if (rem.category == LocalSyncCategory.CONTENT) {
                deletePaths.put("data/${rem.key}.json")
                removeChunkIds.put(rem.key)
            }
        }

        if (hasChunkEntries) {
            versionUpdates.put("chunks", chunksVersionMap)
        }
        if (removeChunkIds.length() > 0) {
            versionUpdates.put("removeChunkIds", removeChunkIds)
        }

        return SelectiveUploadPayload(
            files = files,
            deletePaths = deletePaths,
            versionUpdates = versionUpdates,
            stagedDigestsByKey = stagedDigests,
            stagedRemoteVersionsByKey = stagedRemoteVersions,
            stagedLocalVersionsByKey = stagedLocalVersions,
            syncedContentSignatures = syncedSigs,
            fileCount = files.length(),
            deleteCount = deletePaths.length()
        )
    }

    // ==================== PULLED PAYLOAD PARSERS ====================

    data class PulledContentResult(
        val chunkId: String,
        val itemsMap: MutableMap<String, Map<String, Any?>>,
        val itemsList: List<ContentItem>,
        val updatedAt: String,
        val digest: String
    )

    data class PulledMetadataResult(
        val genres: List<Genre>,
        val languages: List<Language>,
        val qualities: List<Quality>,
        val updatedAt: String,
        val digest: String
    )

    data class PulledCollectionsResult(
        val collections: List<AppCollection>,
        val updatedAt: String,
        val digest: String
    )

    data class PulledSettingsResult(
        val rawMap: Map<String, Any?>,
        val updatedAt: String,
        val publicDigest: String,
        val fullDigest: String
    )

    fun parsePulledContentChunk(
        rawObj: JSONObject,
        chunkId: String,
        fallbackVersion: String = ""
    ): PulledContentResult {
        val itemsObj = rawObj.optJSONObject("items") ?: rawObj
        val itemsMap = linkedMapOf<String, Map<String, Any?>>()
        val expandedList = mutableListOf<ContentItem>()

        val keys = itemsObj.keys()
        while (keys.hasNext()) {
            val itemId = keys.next()
            val entryObj = itemsObj.optJSONObject(itemId) ?: continue
            val entryMap = ChunkCodec.jsonToMap(entryObj)
            itemsMap[itemId] = entryMap
            expandedList.add(ChunkCodec.expandContent(itemId, entryMap, chunkId))
        }

        val updatedAt = rawObj.optString("updatedAt").trim()
            .takeIf { it.isNotBlank() && it != "null" }
            ?: fallbackVersion
        val digest = computeChunkPayloadDigest(LocalSyncCategory.CONTENT, mapOf("items" to itemsMap))
        return PulledContentResult(
            chunkId = chunkId,
            itemsMap = itemsMap,
            itemsList = expandedList,
            updatedAt = updatedAt,
            digest = digest
        )
    }

    fun parsePulledMetadataChunk(
        rawObj: JSONObject,
        fallbackVersion: String = ""
    ): PulledMetadataResult {
        val genresArr = rawObj.optJSONArray("genres") ?: JSONArray()
        val langsArr = rawObj.optJSONArray("languages") ?: JSONArray()
        val qualsArr = rawObj.optJSONArray("qualities") ?: JSONArray()

        val genres = (0 until genresArr.length()).mapIndexedNotNull { idx, i ->
            val o = genresArr.optJSONObject(i) ?: return@mapIndexedNotNull null
            Genre(
                id = o.optString("id"),
                name = o.optString("name"),
                order = if (o.has("order") && !o.isNull("order")) o.optInt("order", idx + 1) else idx + 1
            )
        }.sortedBy { it.order }

        val langs = (0 until langsArr.length()).mapIndexedNotNull { idx, i ->
            val o = langsArr.optJSONObject(i) ?: return@mapIndexedNotNull null
            Language(
                id = o.optString("id"),
                name = o.optString("name"),
                order = if (o.has("order") && !o.isNull("order")) o.optInt("order", idx + 1) else idx + 1
            )
        }.sortedBy { it.order }

        val quals = (0 until qualsArr.length()).mapIndexedNotNull { idx, i ->
            val o = qualsArr.optJSONObject(i) ?: return@mapIndexedNotNull null
            Quality(
                id = o.optString("id"),
                name = o.optString("name"),
                color = o.optString("color").takeIf { it.isNotBlank() && it != "null" },
                order = if (o.has("order") && !o.isNull("order")) o.optInt("order", idx + 1) else idx + 1
            )
        }.sortedBy { it.order }

        val normGenres = genres.mapIndexed { idx, g -> mapOf("id" to g.id, "name" to g.name, "order" to (idx + 1)) }
        val normLangs = langs.mapIndexed { idx, l -> mapOf("id" to l.id, "name" to l.name, "order" to (idx + 1)) }
        val normQuals = quals.mapIndexed { idx, q ->
            linkedMapOf<String, Any>("id" to q.id, "name" to q.name, "order" to (idx + 1)).apply {
                if (!q.color.isNullOrBlank()) put("color", q.color)
            }
        }
        val digest = computeChunkPayloadDigest(
            LocalSyncCategory.METADATA,
            mapOf("genres" to normGenres, "languages" to normLangs, "qualities" to normQuals)
        )
        val updatedAt = rawObj.optString("updatedAt").trim()
            .takeIf { it.isNotBlank() && it != "null" }
            ?: fallbackVersion

        return PulledMetadataResult(
            genres = genres,
            languages = langs,
            qualities = quals,
            updatedAt = updatedAt,
            digest = digest
        )
    }

    fun parsePulledCollectionsChunk(
        rawObj: JSONObject,
        fallbackVersion: String = ""
    ): PulledCollectionsResult {
        val itemsObj = rawObj.optJSONObject("items") ?: rawObj
        val list = mutableListOf<AppCollection>()
        val itemsMap = linkedMapOf<String, Map<String, Any>>()

        val keys = itemsObj.keys()
        while (keys.hasNext()) {
            val cid = keys.next()
            val o = itemsObj.optJSONObject(cid) ?: continue
            val colId = o.optString("id").ifBlank { cid }
            val cidsArr = o.optJSONArray("contentIds")
            val contentIds = (0 until (cidsArr?.length() ?: 0)).mapNotNull { idx ->
                cidsArr?.optString(idx)?.takeIf { it.isNotBlank() }
            }
            val created = o.optString("createdAt")
            val updated = o.optString("updatedAt")
            val desc = o.optString("description").takeIf { it.isNotBlank() && it != "null" }
            val ord = if (o.has("order") && !o.isNull("order")) o.optInt("order", 0) else 0
            list.add(
                AppCollection(
                    id = colId,
                    title = o.optString("title"),
                    description = desc,
                    contentIds = contentIds,
                    order = ord,
                    createdAt = created,
                    updatedAt = updated
                )
            )
            itemsMap[colId] = linkedMapOf<String, Any>(
                "id" to colId,
                "title" to o.optString("title"),
                "description" to (desc ?: ""),
                "contentIds" to contentIds,
                "order" to ord,
                "createdAt" to created,
                "updatedAt" to updated
            )
        }
        val sorted = list.sortedBy { it.order }
        val updatedAt = rawObj.optString("updatedAt").trim()
            .takeIf { it.isNotBlank() && it != "null" }
            ?: fallbackVersion
        val digest = computeChunkPayloadDigest(LocalSyncCategory.COLLECTIONS, itemsMap)
        return PulledCollectionsResult(
            collections = sorted,
            updatedAt = updatedAt,
            digest = digest
        )
    }

    fun parsePulledPublicSettingsChunk(
        rawObj: JSONObject,
        existingRawSettings: Map<String, Any?>,
        fallbackVersion: String = ""
    ): PulledSettingsResult {
        val rawMap = ChunkCodec.jsonToMap(rawObj)
        val updatedAt = extractVersionString(rawMap["updatedAt"]).ifBlank { fallbackVersion }
        val cleanPublic = sanitizePublicAppSettingsMap(rawMap, updatedAtOverride = updatedAt)
        val merged = existingRawSettings.toMutableMap()
        // Keep existing admin-only keys while applying pulled public keys
        PUBLIC_APP_SETTINGS_KEYS.forEach { k ->
            if (cleanPublic.containsKey(k)) {
                merged[k] = cleanPublic[k]
            } else if (k != "updatedAt") {
                merged.remove(k)
            }
        }
        if (updatedAt.isNotBlank()) {
            merged["updatedAt"] = updatedAt
        }
        return PulledSettingsResult(
            rawMap = merged,
            updatedAt = updatedAt,
            publicDigest = computeChunkPayloadDigest(LocalSyncCategory.SETTINGS, cleanPublic),
            fullDigest = computeFullAppSettingsDigest(merged)
        )
    }

    data class PulledReviewsResult(
        val compactReviews: List<Map<String, Any>>,
        val count: Int,
        val updatedAt: String,
        val digest: String
    )

    fun parsePulledReviewsChunk(
        rawObj: JSONObject,
        fallbackVersion: String = ""
    ): PulledReviewsResult {
        val rawArr = rawObj.optJSONArray("items") ?: rawObj.optJSONArray("reviews")
        val compactById = linkedMapOf<String, Map<String, Any>>()
        if (rawArr != null) {
            for (i in 0 until rawArr.length()) {
                val item = rawArr.opt(i) ?: continue
                val compact = toCompactPublishedReview(item) ?: continue
                val id = compact["id"]?.toString().orEmpty()
                if (id.isNotBlank()) compactById[id] = compact
            }
        } else {
            val itemsObj = rawObj.optJSONObject("items")
            if (itemsObj != null) {
                val keys = itemsObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val obj = itemsObj.optJSONObject(k) ?: continue
                    val m = ChunkCodec.jsonToMap(obj).toMutableMap()
                    if (m["id"]?.toString().isNullOrBlank()) m["id"] = k
                    val compact = toCompactPublishedReview(m) ?: continue
                    val id = compact["id"]?.toString().orEmpty()
                    if (id.isNotBlank()) compactById[id] = compact
                }
            }
        }
        val sorted = compactById.values.sortedWith(
            compareByDescending<Map<String, Any>> { parsePureVersionTime(it["u"]) }
                .thenBy { it["id"]?.toString().orEmpty() }
        )
        val updatedAt = rawObj.optString("updatedAt").trim()
            .takeIf { it.isNotBlank() && it != "null" }
            ?: fallbackVersion
        val digest = computeChunkPayloadDigest(LocalSyncCategory.REVIEWS, sorted)
        return PulledReviewsResult(
            compactReviews = sorted,
            count = sorted.size,
            updatedAt = updatedAt,
            digest = digest
        )
    }
}
