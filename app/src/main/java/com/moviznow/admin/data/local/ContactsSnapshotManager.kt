package com.moviznow.admin.data.local

import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.UserProfile
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Produces and parses versioned all-contacts JSON snapshots matching the MovizNow/WaFlow
 * compact schema (`v`, `h`, `t`, `st`, `d`) and deterministic 64-bit FNV-1a version hash.
 */
object ContactsSnapshotManager {
    const val SCHEMA_VERSION = 1
    const val DEFAULT_UPDATED_AT = "2000-01-01T00:00:00.000Z"

    data class CompactContactRecord(
        val uid: String,
        val name: String,
        val phone: String,
        val email: String? = null,
        val city: String? = null,
        val role: String = "user",
        val status: String = "unknown",
        val effectiveStatus: String = "unknown",
        val expiryDate: String? = null,
        val isUserManager: Boolean = false,
        val updatedAt: String? = null
    )

    data class SnapshotStats(
        val totalUsers: Int = 0,
        val totalWithPhone: Int = 0,
        val skippedNoPhone: Int = 0,
        val skippedInvalidPhone: Int = 0,
        val skippedDeleted: Int = 0,
        val active: Int = 0,
        val expired: Int = 0,
        val pending: Int = 0
    )

    data class BuiltContactsSnapshot(
        val versionHash: String,
        val generatedAt: String,
        val suggestedFileName: String,
        val suggestedR2Key: String,
        val compactJson: String,
        val byteSize: Int,
        val stats: SnapshotStats,
        val records: List<CompactContactRecord>
    ) {
        fun toUserProfiles(): List<UserProfile> = records.map { rec ->
            UserProfile(
                uid = rec.uid,
                email = rec.email.orEmpty(),
                displayName = rec.name,
                role = rec.role,
                status = rec.status,
                phone = rec.phone,
                city = rec.city,
                expiryDate = rec.expiryDate,
                updatedAt = rec.updatedAt,
                isUserManager = rec.isUserManager
            )
        }
    }

    private fun cleanText(value: String?, maxLen: Int): String {
        if (value == null) return ""
        return value.replace(Regex("\\s+"), " ").trim().take(maxLen)
    }

    fun normalizeExpiryDate(raw: String?): String? {
        val v = cleanText(raw, 60)
        if (v.isBlank()) return null
        if (v.equals("lifetime", ignoreCase = true)) return "Lifetime"
        val ms = ChunkCodec.parseIsoTimestampMillis(v)
        return if (ms > 0L) formatIsoUtc(ms) else v
    }

    fun computeEffectiveStatus(
        statusRaw: String?,
        expiryDateRaw: String?,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        val s = cleanText(statusRaw, 32).lowercase(Locale.US)
        if (s == "deleted") return "deleted"
        if (s == "banned" || s == "suspended" || s == "blocked") return "banned"
        if (s == "pending") return "pending"
        if (s == "expired") return "expired"
        val exp = normalizeExpiryDate(expiryDateRaw)
        if (exp != null && !exp.equals("Lifetime", ignoreCase = true)) {
            val expMs = ChunkCodec.parseIsoTimestampMillis(exp)
            if (expMs > 0L && expMs < nowMs) return "expired"
        }
        if (s == "active" || s == "approved") return "active"
        if (s.isBlank()) return "unknown"
        return "active"
    }

    private fun formatIsoUtc(millis: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(millis))
    }

    fun formatUtcFileStamp(isoTimestamp: String?): String {
        val ms = ChunkCodec.parseIsoTimestampMillis(isoTimestamp).takeIf { it > 0L }
            ?: System.currentTimeMillis()
        val fmt = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(ms))
    }

    fun buildSuggestedFileName(generatedAtIso: String, versionHash: String): String {
        val stamp = formatUtcFileStamp(generatedAtIso)
        val safeHash = versionHash.replace(Regex("[^A-Za-z0-9_-]"), "").take(48).ifBlank { "v1" }
        return "waflow_contacts_${stamp}_${safeHash}.json"
    }

    fun buildSuggestedR2Key(generatedAtIso: String, versionHash: String): String {
        return "orders/${buildSuggestedFileName(generatedAtIso, versionHash)}"
    }

    private fun normalizePhoneForSnapshot(raw: String?): String? {
        val std = ChunkCodec.standardizePhone(raw)
        if (std.isBlank()) return null
        val digits = std.filter { it.isDigit() }
        if (digits.length < 7 || digits.length > 16) return null
        return if (std.startsWith("+")) std else "+$digits"
    }

    private fun appendJsonEscapedString(sb: StringBuilder, value: String) {
        sb.append('"')
        for (ch in value) {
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
                        sb.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
    }

    /**
     * Exact match to JS `computeContactsVersionHash` in `src/utils/contactsSyncHelpers.ts`
     * (two 32-bit FNV-1a style lanes over the canonical contact tuple array).
     */
    fun computeContactsVersionHash(records: List<CompactContactRecord>): String {
        val sb = StringBuilder(records.size * 80)
        sb.append('[')
        records.forEachIndexed { idx, c ->
            if (idx > 0) sb.append(',')
            sb.append('[')
            appendJsonEscapedString(sb, c.uid)
            sb.append(','); appendJsonEscapedString(sb, c.name)
            sb.append(','); appendJsonEscapedString(sb, c.phone)
            sb.append(','); appendJsonEscapedString(sb, c.email.orEmpty())
            sb.append(','); appendJsonEscapedString(sb, c.city.orEmpty())
            sb.append(','); appendJsonEscapedString(sb, c.role)
            sb.append(','); appendJsonEscapedString(sb, c.status)
            sb.append(','); appendJsonEscapedString(sb, c.effectiveStatus)
            sb.append(','); appendJsonEscapedString(sb, c.expiryDate.orEmpty())
            sb.append(','); sb.append(if (c.isUserManager) 1 else 0)
            sb.append(','); appendJsonEscapedString(sb, c.updatedAt.orEmpty())
            sb.append(']')
        }
        sb.append(']')

        val canonical = sb.toString()
        var h1: Int = 0x811c9dc5.toInt()
        var h2: Int = 0x9e3779b9.toInt()
        for (i in canonical.indices) {
            val code = canonical[i].code
            h1 = (h1 xor code) * 0x01000193
            h2 = (h2 xor (code xor (i and 0xff))) * 0x85ebca6b.toInt()
        }
        val hex1 = (h1.toLong() and 0xFFFFFFFFL).toString(16).padStart(8, '0')
        val hex2 = (h2.toLong() and 0xFFFFFFFFL).toString(16).padStart(8, '0')
        return "v1_${records.size}_${hex1}${hex2}"
    }

    private fun serializeCompactSnapshot(
        versionHash: String,
        generatedAt: String,
        stats: SnapshotStats,
        records: List<CompactContactRecord>
    ): String {
        val root = JSONObject().apply {
            put("v", SCHEMA_VERSION)
            put("h", versionHash)
            put("t", generatedAt)
            put("st", JSONObject().apply {
                put("tu", stats.totalUsers)
                put("tp", stats.totalWithPhone)
                put("sn", stats.skippedNoPhone)
                put("si", stats.skippedInvalidPhone)
                put("sd", stats.skippedDeleted)
                put("a", stats.active)
                put("e", stats.expired)
                put("p", stats.pending)
            })
            val arr = JSONArray()
            records.forEach { rec ->
                arr.put(JSONObject().apply {
                    put("u", rec.uid)
                    put("n", rec.name)
                    put("p", rec.phone)
                    if (!rec.email.isNullOrBlank()) put("e", rec.email)
                    if (!rec.city.isNullOrBlank()) put("c", rec.city)
                    put("r", rec.role)
                    put("s", rec.status)
                    if (rec.effectiveStatus.isNotBlank() && rec.effectiveStatus != rec.status) {
                        put("es", rec.effectiveStatus)
                    }
                    if (!rec.expiryDate.isNullOrBlank()) put("ed", rec.expiryDate)
                    if (rec.isUserManager) put("um", 1)
                    put("ua", rec.updatedAt?.takeIf { it.isNotBlank() } ?: DEFAULT_UPDATED_AT)
                })
            }
            put("d", arr)
        }
        return root.toString()
    }

    fun buildFromUsers(
        users: List<UserProfile>,
        generatedAtIso: String = ChunkCodec.getNowUtcIso()
    ): BuiltContactsSnapshot {
        val nowMs = ChunkCodec.parseIsoTimestampMillis(generatedAtIso).takeIf { it > 0L }
            ?: System.currentTimeMillis()
        val seenUids = hashSetOf<String>()
        val records = mutableListOf<CompactContactRecord>()
        var skippedNoPhone = 0
        var skippedInvalidPhone = 0
        var skippedDeleted = 0
        var active = 0
        var expired = 0
        var pending = 0

        for (u in users) {
            val uid = cleanText(u.uid, 128)
            if (uid.isBlank() || !seenUids.add(uid)) continue

            val rawStatus = cleanText(u.status, 32).lowercase(Locale.US).ifBlank { "unknown" }
            if (rawStatus == "deleted") {
                skippedDeleted++
                continue
            }

            val rawPhone = cleanText(u.phone, 64)
            if (rawPhone.isBlank()) {
                skippedNoPhone++
                continue
            }
            val stdPhone = normalizePhoneForSnapshot(rawPhone)
            if (stdPhone == null) {
                skippedInvalidPhone++
                continue
            }

            val expiryDate = normalizeExpiryDate(u.expiryDate)
            val effStatus = computeEffectiveStatus(rawStatus, expiryDate, nowMs)
            when (effStatus) {
                "active" -> active++
                "expired" -> expired++
                "pending" -> pending++
            }

            val cleanName = ChunkCodec.stripOldContactPrefixesAndCity(u.displayName)
                .ifBlank { stdPhone }
            val cleanEmail = ChunkCodec.cleanContactEmail(u.email)
            val cleanCity = ChunkCodec.cleanContactCity(u.city)
            val cleanRole = cleanText(u.role, 40).lowercase(Locale.US).ifBlank { "user" }
            val cleanUpdatedAt = (u.updatedAt?.trim()?.takeIf { it.isNotBlank() }
                ?: u.createdAt.trim().takeIf { it.isNotBlank() })?.let { rawTs ->
                val ms = ChunkCodec.parseIsoTimestampMillis(rawTs)
                if (ms > 0L) formatIsoUtc(ms) else rawTs.take(60)
            } ?: DEFAULT_UPDATED_AT

            records.add(
                CompactContactRecord(
                    uid = uid,
                    name = cleanName,
                    phone = stdPhone,
                    email = cleanEmail,
                    city = cleanCity,
                    role = cleanRole,
                    status = rawStatus,
                    effectiveStatus = effStatus,
                    expiryDate = expiryDate,
                    isUserManager = u.isUserManager,
                    updatedAt = cleanUpdatedAt
                )
            )
        }

        records.sortBy { it.uid }
        val stats = SnapshotStats(
            totalUsers = users.size,
            totalWithPhone = records.size,
            skippedNoPhone = skippedNoPhone,
            skippedInvalidPhone = skippedInvalidPhone,
            skippedDeleted = skippedDeleted,
            active = active,
            expired = expired,
            pending = pending
        )
        val versionHash = computeContactsVersionHash(records)
        val json = serializeCompactSnapshot(versionHash, generatedAtIso, stats, records)
        val bytes = json.toByteArray(Charsets.UTF_8).size
        return BuiltContactsSnapshot(
            versionHash = versionHash,
            generatedAt = generatedAtIso,
            suggestedFileName = buildSuggestedFileName(generatedAtIso, versionHash),
            suggestedR2Key = buildSuggestedR2Key(generatedAtIso, versionHash),
            compactJson = json,
            byteSize = bytes,
            stats = stats,
            records = records
        )
    }

    fun parseAnyContactsJson(rawJson: String): BuiltContactsSnapshot? {
        val rootRaw = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
        val obj = rootRaw.optJSONObject("compact")
            ?: rootRaw.optJSONObject("snapshot")
            ?: rootRaw
        val rawArr = obj.optJSONArray("d") ?: obj.optJSONArray("contacts") ?: return null

        val generatedAt = obj.optString("t").ifBlank { obj.optString("generatedAt") }
            .trim().takeIf { it.isNotBlank() && it != "null" }
            ?: ChunkCodec.getNowUtcIso()
        val seenUids = hashSetOf<String>()
        val records = mutableListOf<CompactContactRecord>()
        var active = 0
        var expired = 0
        var pending = 0
        val nowMs = System.currentTimeMillis()

        for (i in 0 until rawArr.length()) {
            val item = rawArr.optJSONObject(i) ?: continue
            val rawPhone = item.optString("p").ifBlank { item.optString("phone") }
            val stdPhone = normalizePhoneForSnapshot(rawPhone) ?: continue
            val phoneDigits = stdPhone.filter { it.isDigit() }
            val uid = cleanText(
                item.optString("u").ifBlank { item.optString("uid") },
                128
            ).ifBlank { "waflow_$phoneDigits" }
            if (uid.isBlank() || !seenUids.add(uid)) continue

            val status = cleanText(
                item.optString("s").ifBlank { item.optString("status") },
                32
            ).lowercase(Locale.US).ifBlank { "unknown" }
            if (status == "deleted") continue

            val rawExpiry = when {
                item.has("ed") && !item.isNull("ed") -> item.optString("ed")
                item.has("expiryDate") && !item.isNull("expiryDate") -> item.optString("expiryDate")
                else -> null
            }
            val expiryDate = normalizeExpiryDate(rawExpiry)
            val rawEff = cleanText(
                item.optString("es").ifBlank { item.optString("effectiveStatus") },
                32
            ).lowercase(Locale.US)
            val effStatus = if (rawEff in setOf("active", "expired", "pending", "banned", "deleted", "unknown")) {
                rawEff
            } else {
                computeEffectiveStatus(status, expiryDate, nowMs)
            }
            when (effStatus) {
                "active" -> active++
                "expired" -> expired++
                "pending" -> pending++
            }

            val rawName = item.optString("n").ifBlank { item.optString("name") }
            val cleanName = ChunkCodec.stripOldContactPrefixesAndCity(rawName).ifBlank { stdPhone }
            val rawEmail = item.optString("e").ifBlank { item.optString("email") }
            val cleanEmail = ChunkCodec.cleanContactEmail(rawEmail)
            val rawCity = item.optString("c").ifBlank { item.optString("city") }
            val cleanCity = ChunkCodec.cleanContactCity(rawCity)
            val role = cleanText(
                item.optString("r").ifBlank { item.optString("role") },
                40
            ).lowercase(Locale.US).ifBlank { "user" }
            val isUm = item.optInt("um", 0) == 1 || item.optBoolean("isUserManager", false)
            val rawUpdatedAt = item.optString("ua").ifBlank { item.optString("updatedAt") }
                .trim().takeIf { it.isNotBlank() && it != "null" }
                ?.let { rawTs ->
                    val ms = ChunkCodec.parseIsoTimestampMillis(rawTs)
                    if (ms > 0L) formatIsoUtc(ms) else rawTs.take(60)
                }
                ?: DEFAULT_UPDATED_AT

            records.add(
                CompactContactRecord(
                    uid = uid,
                    name = cleanName,
                    phone = stdPhone,
                    email = cleanEmail,
                    city = cleanCity,
                    role = role,
                    status = status,
                    effectiveStatus = effStatus,
                    expiryDate = expiryDate,
                    isUserManager = isUm,
                    updatedAt = rawUpdatedAt
                )
            )
        }

        records.sortBy { it.uid }
        val stObj = obj.optJSONObject("st") ?: obj.optJSONObject("stats")
        val totalUsers = stObj?.let {
            it.optInt("tu", it.optInt("totalUsers", records.size))
        }?.coerceAtLeast(records.size) ?: records.size
        val stats = SnapshotStats(
            totalUsers = totalUsers,
            totalWithPhone = records.size,
            skippedNoPhone = stObj?.optInt("sn", stObj.optInt("skippedNoPhone", 0))?.coerceAtLeast(0) ?: 0,
            skippedInvalidPhone = stObj?.optInt("si", stObj.optInt("skippedInvalidPhone", 0))?.coerceAtLeast(0) ?: 0,
            skippedDeleted = stObj?.optInt("sd", stObj.optInt("skippedDeleted", 0))?.coerceAtLeast(0) ?: 0,
            active = active,
            expired = expired,
            pending = pending
        )
        val versionHash = computeContactsVersionHash(records)
        val json = serializeCompactSnapshot(versionHash, generatedAt, stats, records)
        return BuiltContactsSnapshot(
            versionHash = versionHash,
            generatedAt = generatedAt,
            suggestedFileName = buildSuggestedFileName(generatedAt, versionHash),
            suggestedR2Key = buildSuggestedR2Key(generatedAt, versionHash),
            compactJson = json,
            byteSize = json.toByteArray(Charsets.UTF_8).size,
            stats = stats,
            records = records
        )
    }
}
