package com.moviznow.admin.data.util

import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.local.LocalAdminCache
import com.moviznow.admin.data.model.AppCollection
import com.moviznow.admin.data.model.AppSettings
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.Genre
import com.moviznow.admin.data.model.Language
import com.moviznow.admin.data.model.Quality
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
    SETTINGS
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
    val remoteVersion: String = ""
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
    val newerSide: NewerSide = NewerSide.SAME
)

data class BidirectionalSyncPlan(
    val itemsToPull: List<LocalRemoteDiffItem>,
    val itemsToPush: List<LocalRemoteDiffItem>,
    val itemsToRemove: List<LocalRemoteDiffItem>,
    val totalChanges: Int
)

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

data class LocalCatalogSnapshots(
    val contentChunks: Map<String, LocalContentChunkSnapshot>,
    val metadata: LocalMetadataSnapshot,
    val collections: LocalCollectionsSnapshot,
    val settings: LocalFullSettingsSnapshot,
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
        }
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
        }
        out["whatsappChannelLink"] = appSettings.whatsappChannelLink
        out["whatsappClipsLink"] = appSettings.whatsappClipsLink
        out["scrollingText"] = appSettings.scrollingText
        out["apkDownloadUrl"] = appSettings.apkDownloadUrl
        out["apkVersion"] = appSettings.apkVersion
        out["bankAccounts"] = appSettings.bankAccounts.map { b ->
            linkedMapOf<String, Any?>().apply {
                put("id", b.id.ifBlank { "bank_${System.currentTimeMillis()}" })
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
        val verifiedInSync: Boolean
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
                verifiedInSync = false
            )
        }

        if (!fileExistsOnRemote || remoteVersion.isBlank()) {
            return EvalStatusResult(
                status = SyncDiffStatus.MISSING,
                syncAction = SyncAction.PUSH,
                newerSide = NewerSide.LOCAL,
                hasLocalPending = false,
                needsRemoteVerify = false,
                verifiedInSync = false
            )
        }

        fun timestampsMatch(a: String, b: String): Boolean {
            if (a.isBlank() || b.isBlank()) return false
            if (a == b) return true
            return !isPureTimestampOutdated(a, b) && !isPureTimestampOutdated(b, a)
        }

        val countsDiffer = remoteCount != null && localCount != null && localCount != remoteCount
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
            return SyncAction.PUSH to NewerSide.LOCAL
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
                verifiedInSync = false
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
                    verifiedInSync = true
                )
            }
            val (act, side) = resolveOutdatedDirection()
            return EvalStatusResult(
                status = SyncDiffStatus.OUTDATED,
                syncAction = act,
                newerSide = side,
                hasLocalPending = changedSinceLastSync || hasFirestorePendingFlag || side == NewerSide.LOCAL,
                needsRemoteVerify = false,
                verifiedInSync = false
            )
        }

        if (matchesLastSync) {
            return EvalStatusResult(
                status = SyncDiffStatus.IN_SYNC,
                syncAction = SyncAction.IN_SYNC,
                newerSide = NewerSide.SAME,
                hasLocalPending = false,
                needsRemoteVerify = false,
                verifiedInSync = false
            )
        }

        val hasPotentialDiff = hasFirestorePendingFlag ||
            localIsNewer ||
            remoteIsNewer ||
            changedSinceLastSync ||
            (localVersion.isNotBlank() && remoteVersion.isNotBlank() && !timestampsMatch(localVersion, remoteVersion))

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
            verifiedInSync = false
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
        syncedFirestoreChunkSignatures: Map<String, String> = LocalAdminCache.loadSyncedFirestoreChunkSignatures()
    ): LocalCatalogSnapshots {
        val sortedContent = allContent
            .sortedWith(
                compareByDescending<ContentItem> { it.order }
                    .thenByDescending { it.createdAt }
            )
            .distinctBy { it.id }

        val (series, movies) = sortedContent.partition { CatalogSyncPayloadBuilder.isSeriesItem(it) }
        val chunkSnapshots = linkedMapOf<String, LocalContentChunkSnapshot>()
        val pendingChunkIds = linkedSetOf<String>()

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

        // Metadata snapshot
        val sortedGenres = genres.sortedBy { it.order }.mapIndexed { idx, g ->
            mapOf("id" to g.id, "name" to g.name, "order" to (idx + 1))
        }
        val sortedLangs = languages.sortedBy { it.order }.mapIndexed { idx, l ->
            mapOf("id" to l.id, "name" to l.name, "order" to (idx + 1))
        }
        val sortedQuals = qualities.sortedBy { it.order }.mapIndexed { idx, q ->
            linkedMapOf<String, Any>(
                "id" to q.id,
                "name" to q.name,
                "order" to (idx + 1)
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

        // Collections snapshot
        val sortedCols = collections.sortedBy { it.order }
        val colItemsMap = linkedMapOf<String, Map<String, Any>>()
        val fallbackColTs = extractVersionString(localMetaVersions["collections"])
            .ifBlank { ChunkCodec.getNowUtcIso() }
        sortedCols.forEachIndexed { idx, col ->
            colItemsMap[col.id] = linkedMapOf<String, Any>(
                "id" to col.id,
                "title" to col.title,
                "description" to (col.description ?: ""),
                "contentIds" to col.contentIds,
                "order" to (idx + 1),
                "createdAt" to col.createdAt.ifBlank { fallbackColTs },
                "updatedAt" to col.updatedAt.ifBlank { fallbackColTs }
            )
        }
        val hasCols = colItemsMap.isNotEmpty()
        val colPending = pendingBundle.collectionUpdates.isNotEmpty() ||
            pendingBundle.deletedCollectionIds.isNotEmpty() ||
            pendingBundle.collectionsReordered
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

        // Settings snapshot
        val mergedRawSettings = buildRawSettingsMapFromState(appSettings, rawSettingsData)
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
            pending = false
        )

        return LocalCatalogSnapshots(
            contentChunks = chunkSnapshots,
            metadata = metaSnap,
            collections = colSnap,
            settings = settingsSnap,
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
                    newerSide = evalRes.newerSide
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
                    newerSide = evalRes.newerSide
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
                    newerSide = evalRes.newerSide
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
                    newerSide = evalRes.newerSide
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
                    newerSide = evalRes.newerSide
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
                    newerSide = evalRes.newerSide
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
                    newerSide = evalRes.newerSide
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
                        newerSide = evalRes.newerSide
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
                itemsToSync = diffItems.filter { it.status != SyncDiffStatus.REMOVED },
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
}
