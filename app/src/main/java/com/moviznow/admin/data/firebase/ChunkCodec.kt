package com.moviznow.admin.data.firebase

import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.Episode
import com.moviznow.admin.data.model.Genre
import com.moviznow.admin.data.model.GoogleContactPerson
import com.moviznow.admin.data.model.Language
import com.moviznow.admin.data.model.LinkCheckResult
import com.moviznow.admin.data.model.LinkDef
import com.moviznow.admin.data.model.OrderRecord
import com.moviznow.admin.data.model.Quality
import com.moviznow.admin.data.model.ReportedLinkRecord
import com.moviznow.admin.data.model.Season
import com.moviznow.admin.data.model.TmdbSearchResult
import com.moviznow.admin.data.model.TrailerItem
import com.moviznow.admin.data.model.UserProfile
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

object ChunkCodec {

    const val CONTENT_CHUNK_MOVIE_SIZE = 500
    const val CONTENT_CHUNK_SERIES_SIZE = 200

    const val DEFAULT_HUBCLOUD_DOMAIN = "https://hubcloud.mov"

    @Volatile
    var activeHubcloudDomain: String = DEFAULT_HUBCLOUD_DOMAIN
        private set

    private val LEGACY_HUBCLOUD_HOSTS = setOf(
        "hubcloud.art",
        "hubcloud.one",
        "hubcloud.foo",
        "hubcloud.cx",
        "hubcloud.club",
        "hubcloud.lol",
        "hubcloud.best",
        "hubcloud.ink",
        "hubcloud.top",
        "hubcloud.icu",
        "hubcloud.ist"
    )

    fun isLegacyHubcloudDomain(domain: String?): Boolean {
        if (domain.isNullOrBlank()) return true
        return try {
            val cleaned = domain.trim()
            val uri = URI(if (cleaned.startsWith("http")) cleaned else "https://$cleaned")
            val host = (uri.host ?: "").lowercase(Locale.US).removePrefix("www.")
            host.isBlank() || host.contains("hubcould") || host in LEGACY_HUBCLOUD_HOSTS
        } catch (_: Exception) {
            false
        }
    }

    fun setActiveHubcloudDomain(domain: String?): String {
        if (domain.isNullOrBlank()) return activeHubcloudDomain
        return try {
            val cleaned = domain.trim()
            val uri = URI(if (cleaned.startsWith("http")) cleaned else "https://$cleaned")
            val host = (uri.host ?: "").lowercase(Locale.US).removePrefix("www.")
            if (host.contains("hubcloud") && !host.contains("hubcould")) {
                activeHubcloudDomain = "${uri.scheme ?: "https"}://$host"
            }
            activeHubcloudDomain
        } catch (_: Exception) {
            activeHubcloudDomain
        }
    }
    const val DEFAULT_MOVIESDRIVE_DOMAIN = "https://new3.moviesdrive.christmas"
    const val DEFAULT_SKYMOVIES_DOMAIN = "https://new4.skymovieshd.clinic"
    const val DEFAULT_FILMYGO_DOMAIN = "https://filmycab.im"
    const val DEFAULT_HDHUB4U_DOMAIN = "https://new5.hdhub4u.cl"
    const val DEFAULT_FILMYFLY_DOMAIN = "https://filmyfly.army"

    private val LANG_NORM_REGEX = Regex("[.\\-\\s_()\\[\\]]+")
    private val QUAL_NORM_REGEX = Regex("[.\\-\\s_/()\\[\\]]+")
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val IBAN_REGEX = Regex("^[A-Z]{2}[0-9]{2}[A-Z0-9]{4,30}$", RegexOption.IGNORE_CASE)
    private val DUP_SERIES_REGEX = Regex("""\s+(s(eason)?|part|vol)\s*\d+""", RegexOption.IGNORE_CASE)
    private val GMAIL_REGEX = Regex("^[a-zA-Z0-9._%+-]+@g(oogle)?mail\\.com$")
    private val NON_ROMAN_REGEX = Regex("[^\\u0000-\\u024F\\u1E00-\\u1EFF\\u2000-\\u206F]")

    private val isoFormatPatterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd"
    )

    private val isoFormattersThreadLocal = object : ThreadLocal<List<SimpleDateFormat>>() {
        override fun initialValue(): List<SimpleDateFormat> = isoFormatPatterns.map { fmt ->
            SimpleDateFormat(fmt, Locale.US).apply {
                if (fmt.endsWith("'Z'")) timeZone = TimeZone.getTimeZone("UTC")
            }
        }
    }

    private val utcYmdThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
    }

    private val monDdYyyyThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.US)
    }

    private val monthDdYyyyThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("MMMM dd, yyyy", Locale.US)
    }

    private val isoUtcFormat: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

    private val pktOffsetFormat: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'+05:00'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("GMT+05:00")
        }

    fun getNowUtcIso(): String = isoUtcFormat.format(Date())

    fun toUtcIso(ms: Long): String = isoUtcFormat.format(Date(ms))

    fun getNowPktIso(): String = pktOffsetFormat.format(Date())

    private val FRACTIONAL_SECONDS_REGEX = Regex("""\.(\d+)(?=Z|[+-]\d{2}:?\d{2}|$)""")

    private fun normalizeIsoForParse(raw: String): String {
        val trimmed = raw.trim()
        return FRACTIONAL_SECONDS_REGEX.replace(trimmed) { match ->
            val digits = match.groupValues[1]
            val ms = digits.padEnd(3, '0').take(3)
            ".$ms"
        }
    }

    fun normalizeTimestampString(v: Any?): String? {
        if (v == null) return null
        if (v is String) {
            val trimmed = v.trim()
            if (trimmed.isEmpty() || trimmed == "null" || trimmed == "undefined") return null
            val num = trimmed.toLongOrNull()
            if (num != null && num > 0L) return toUtcIso(num)
            return trimmed
        }
        val ms = parseVersionTime(v)
        return if (ms > 0L) toUtcIso(ms) else null
    }

    fun parseVersionTime(v: Any?): Long {
        if (v == null) return 0L
        return when (v) {
            is Number -> {
                val n = v.toLong()
                if (n < 0L) n else n
            }
            is Date -> v.time
            is com.google.firebase.Timestamp -> v.toDate().time
            is Map<*, *> -> {
                val inner = v["updatedAt"] ?: v["version"]
                if (inner != null) return parseVersionTime(inner)
                val sec = (v["seconds"] ?: v["_seconds"]) as? Number
                val nano = (v["nanoseconds"] ?: v["_nanoseconds"]) as? Number
                if (sec != null) sec.toLong() * 1000L + (nano?.toLong() ?: 0L) / 1_000_000L else 0L
            }
            is String -> {
                val trimmed = v.trim()
                if (trimmed.isEmpty() || trimmed == "null" || trimmed == "undefined") return 0L
                val num = trimmed.toLongOrNull()
                if (num != null) return num
                val normalized = normalizeIsoForParse(trimmed)
                val formatters = isoFormattersThreadLocal.get().orEmpty()
                for (sdf in formatters) {
                    try {
                        val parsed = sdf.parse(normalized)
                        if (parsed != null) return parsed.time
                    } catch (_: Exception) {
                    }
                }
                0L
            }
            else -> 0L
        }
    }

    fun getNewerUtcIso(previousVersion: Any? = null): String {
        val prevMs = parseVersionTime(previousVersion).coerceAtLeast(0L)
        val targetMs = maxOf(System.currentTimeMillis(), prevMs + 1000L)
        return isoUtcFormat.format(Date(targetMs))
    }

    fun getNewerPktIso(previousVersion: Any? = null): String {
        val prevMs = parseVersionTime(previousVersion).coerceAtLeast(0L)
        val targetMs = maxOf(System.currentTimeMillis(), prevMs + 1000L)
        return pktOffsetFormat.format(Date(targetMs))
    }

    fun getLocalTzLabel(tz: TimeZone = TimeZone.getDefault()): String {
        val id = tz.id
        if (id == "Asia/Karachi") return "PKT"
        val shortName = tz.getDisplayName(tz.inDaylightTime(Date()), TimeZone.SHORT, Locale.US)
        return if (shortName.isNullOrBlank()) id else shortName
    }

    fun formatLocalDateTime(
        v: Any?,
        pattern: String = "MMM dd, yyyy · hh:mm a",
        fallback: String = "N/A"
    ): String {
        val ms = parseVersionTime(v)
        if (ms <= 0L) {
            return v?.toString()?.takeIf { it.isNotBlank() && it != "null" } ?: fallback
        }
        val sdf = SimpleDateFormat(pattern, Locale.US)
        sdf.timeZone = TimeZone.getDefault()
        return sdf.format(Date(ms))
    }

    fun formatLocalDate(v: Any?, fallback: String = "N/A"): String {
        if (v is String) {
            val trimmed = v.trim()
            if (Regex("""^\d{4}-\d{2}-\d{2}$""").matches(trimmed)) {
                return try {
                    val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                    val outFmt = SimpleDateFormat("MMM dd, yyyy", Locale.US)
                    inFmt.parse(trimmed)?.let { outFmt.format(it) } ?: trimmed
                } catch (_: Exception) {
                    trimmed
                }
            }
        }
        return formatLocalDateTime(v, "MMM dd, yyyy", fallback)
    }

    fun formatExpiryDisplay(raw: String?, fallback: String = "None"): String {
        if (raw.isNullOrBlank() || raw.equals("null", ignoreCase = true)) return fallback
        val trimmed = raw.trim()
        if (trimmed.equals("Lifetime", ignoreCase = true)) return "Lifetime"
        val ms = parseVersionTime(trimmed)
        if (ms <= 0L) return trimmed
        val sdf = SimpleDateFormat("MMM dd, yyyy · hh:mm a", Locale.US)
        sdf.timeZone = TimeZone.getDefault()
        return "${sdf.format(Date(ms))} ${getLocalTzLabel()}"
    }

    fun isSameLocalDay(v: Any?, refMs: Long = System.currentTimeMillis()): Boolean {
        val ms = parseVersionTime(v)
        if (ms <= 0L) return false
        val tz = TimeZone.getDefault()
        val cal1 = Calendar.getInstance(tz).apply { timeInMillis = ms }
        val cal2 = Calendar.getInstance(tz).apply { timeInMillis = refMs }
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
            cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
    }

    fun isSameLocalMonth(v: Any?, refMs: Long = System.currentTimeMillis()): Boolean {
        if (v is String) {
            val trimmed = v.trim()
            if (Regex("""^\d{4}-\d{2}-\d{2}$""").matches(trimmed)) {
                val nowYmd = SimpleDateFormat("yyyy-MM", Locale.US).apply { timeZone = TimeZone.getDefault() }.format(Date(refMs))
                return trimmed.startsWith(nowYmd)
            }
        }
        val ms = parseVersionTime(v)
        if (ms <= 0L) return false
        val tz = TimeZone.getDefault()
        val cal1 = Calendar.getInstance(tz).apply { timeInMillis = ms }
        val cal2 = Calendar.getInstance(tz).apply { timeInMillis = refMs }
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
            cal1.get(Calendar.MONTH) == cal2.get(Calendar.MONTH)
    }

    fun standardizePhone(phone: String?): String {
        if (phone.isNullOrBlank()) return ""
        var cleaned = phone.trim()
        if (cleaned.contains(":")) cleaned = cleaned.substringBefore(":").trim()
        if (cleaned.contains("|")) cleaned = cleaned.substringBefore("|").trim()

        // Convert Eastern Arabic/Urdu numerals to ASCII
        val ascii = cleaned
            .replace('٠', '0').replace('۰', '0')
            .replace('١', '1').replace('۱', '1')
            .replace('٢', '2').replace('۲', '2')
            .replace('٣', '3').replace('۳', '3')
            .replace('٤', '4').replace('۴', '4')
            .replace('٥', '5').replace('۵', '5')
            .replace('٦', '6').replace('۶', '6')
            .replace('٧', '7').replace('۷', '7')
            .replace('٨', '8').replace('۸', '8')
            .replace('٩', '9').replace('۹', '9')

        var digits = ascii.filter { it.isDigit() }
        if (digits.startsWith("00") && digits.length > 10) {
            digits = digits.substring(2)
        }
        if (digits.isEmpty()) return ""

        var base = digits
        if (base.startsWith("92") && base.length > 10) {
            base = base.substring(2)
        }
        if (base.startsWith("0") && base.length == 11) {
            base = base.substring(1)
        }
        if (base.length == 10 && base.startsWith("3")) {
            return "+92$base"
        }
        if (ascii.startsWith("+")) return "+$digits"
        if (digits.length == 12 && digits.startsWith("923")) return "+$digits"
        return if (digits.length >= 10) "+$digits" else digits
    }

    fun phoneMatchKey(phone: String?): String {
        val digits = standardizePhone(phone).filter { it.isDigit() }
        return if (digits.length >= 10) digits.takeLast(10) else digits
    }

    private fun parseExpiryYmdTriplet(rawExpiry: String?): Triple<Int, Int, Int>? {
        if (rawExpiry.isNullOrBlank()) return null
        val cleanDate = rawExpiry.trim().substringBefore("T")
        val parts = cleanDate.split("-")
        if (parts.size != 3) return null
        return if (parts[0].length == 4) {
            val y = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val d = parts[2].toIntOrNull() ?: return null
            Triple(y, m, d)
        } else if (parts[2].length == 4) {
            val d = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val y = parts[2].toIntOrNull() ?: return null
            Triple(y, m, d)
        } else null
    }

    fun isUserExpired(expiryDate: String?): Boolean {
        if (expiryDate.isNullOrBlank() || expiryDate == "Lifetime" || expiryDate == "null") {
            return false
        }
        val (year, monthNum, day) = parseExpiryYmdTriplet(expiryDate) ?: return false
        val month = monthNum - 1

        val isMidnightBoundary = expiryDate.contains("T00:00:00") && !expiryDate.contains("23:59")
        val boundaryDay = if (isMidnightBoundary) day - 1 else day

        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, boundaryDay)
            set(Calendar.HOUR_OF_DAY, 19)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return System.currentTimeMillis() >= cal.timeInMillis
    }

    fun extendExpiryIso(currentExpiry: String?, months: Int): String {
        val baseCal = Calendar.getInstance(TimeZone.getTimeZone("GMT+05:00"))
        if (!currentExpiry.isNullOrBlank() && currentExpiry != "Lifetime" && !isUserExpired(currentExpiry)) {
            val triplet = parseExpiryYmdTriplet(currentExpiry)
            if (triplet != null) {
                val (y, m, d) = triplet
                baseCal.set(y, m - 1, d, 23, 59, 59)
            }
        }
        baseCal.add(Calendar.MONTH, months)
        val y = baseCal.get(Calendar.YEAR)
        val m = baseCal.get(Calendar.MONTH) + 1
        val d = baseCal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02dT23:59:59.999+05:00", y, m, d)
    }

    fun addDaysToExpiryIso(currentExpiry: String?, days: Int): String {
        val baseCal = Calendar.getInstance(TimeZone.getTimeZone("GMT+05:00"))
        if (!currentExpiry.isNullOrBlank() && currentExpiry != "Lifetime" && !isUserExpired(currentExpiry)) {
            val triplet = parseExpiryYmdTriplet(currentExpiry)
            if (triplet != null) {
                val (y, m, d) = triplet
                baseCal.set(y, m - 1, d, 23, 59, 59)
            }
        }
        baseCal.add(Calendar.DAY_OF_MONTH, days)
        val y = baseCal.get(Calendar.YEAR)
        val m = baseCal.get(Calendar.MONTH) + 1
        val d = baseCal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02dT23:59:59.999+05:00", y, m, d)
    }

    /**
     * Extracts canonical YYYY-MM-DD (or "Lifetime" / "") for the unified expiry date control,
     * matching Web UserManagement.getExpiryDateInputValue (including legacy T00:00 boundary adjustment).
     */
    fun getExpiryDateInputValue(dateVal: String?): String {
        if (dateVal.isNullOrBlank() || dateVal == "null" || dateVal == "undefined") return ""
        val trimmed = dateVal.trim()
        if (trimmed.equals("Lifetime", ignoreCase = true)) return "Lifetime"
        val match = Regex("""^(\d{4})-(\d{2})-(\d{2})(?:T(\d{2}):(\d{2}))?""").find(trimmed) ?: return ""
        val y = match.groupValues[1].toIntOrNull() ?: return ""
        val m = match.groupValues[2].toIntOrNull() ?: return ""
        val d = match.groupValues[3].toIntOrNull() ?: return ""
        val h = match.groupValues[4].toIntOrNull()
        val min = match.groupValues[5].toIntOrNull()
        if (h == 0 && (min == 0 || min == null) && !trimmed.contains("23:59")) {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("GMT+05:00")).apply {
                set(y, m - 1, d, 12, 0, 0)
                add(Calendar.DAY_OF_MONTH, -1)
            }
            return String.format(
                Locale.US,
                "%04d-%02d-%02d",
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
        }
        return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
    }

    /**
     * Normalizes an expiry input ("", "Lifetime", "YYYY-MM-DD", or ISO) to the canonical Firestore
     * format matching Web ("YYYY-MM-DDT23:59:59.999+05:00", "Lifetime", or null).
     */
    fun normalizeExpiryForSave(raw: String?): String? {
        if (raw.isNullOrBlank() || raw.trim().equals("null", ignoreCase = true)) return null
        val trimmed = raw.trim()
        if (trimmed.equals("Lifetime", ignoreCase = true)) return "Lifetime"
        val ymd = getExpiryDateInputValue(trimmed).ifBlank {
            trimmed.substringBefore("T").takeIf { Regex("""^\d{4}-\d{2}-\d{2}$""").matches(it) }.orEmpty()
        }
        return if (ymd.isNotBlank()) "${ymd}T23:59:59.999+05:00" else trimmed
    }

    fun getTodayYmdPkt(): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("GMT+05:00"))
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun normalizeUser(u: UserProfile): UserProfile {
        val emailLower = u.email.lowercase(Locale.US)
        if (MovizNowFirebase.isOwnerEmail(emailLower)) {
            return u.copy(role = "owner", status = "active", expiryDate = "Lifetime")
        }
        if (MovizNowFirebase.ADMIN_EMAILS.contains(emailLower)) {
            return u.copy(role = "admin", status = "active", expiryDate = u.expiryDate ?: "Lifetime")
        }
        if (u.status == "deleted") return u
        if (u.role == "owner" || u.role == "admin") {
            return u.copy(status = "active", expiryDate = u.expiryDate ?: "Lifetime")
        }
        if (u.expiryDate == "Lifetime") {
            return if (u.status != "suspended") {
                val activeRole = if (u.role.isBlank() || u.role == "user") "vip" else u.role
                u.copy(role = activeRole, status = "active")
            } else u
        }
        if (u.expiryDate.isNullOrBlank() || u.expiryDate == "null") {
            return u.copy(status = u.status.ifBlank { "pending" }, expiryDate = null)
        }
        return if (isUserExpired(u.expiryDate)) {
            if (u.status != "suspended") u.copy(status = "expired") else u
        } else {
            if (u.status != "suspended") {
                val activeRole = if (u.role.isBlank() || u.role == "user") "vip" else u.role
                u.copy(role = activeRole, status = "active")
            } else u
        }
    }

    data class MembershipSnapshot(
        val expiryInput: String,
        val status: String,
        val role: String
    )

    fun normalizeMembershipSnapshot(user: UserProfile): MembershipSnapshot {
        val norm = normalizeUser(user)
        val status = norm.status.trim().lowercase(Locale.US).ifBlank { "pending" }
        val role = norm.role.trim().lowercase(Locale.US).ifBlank { "user" }
        val expiryInput = if (status == "deleted") "" else getExpiryDateInputValue(norm.expiryDate)
        return MembershipSnapshot(
            expiryInput = expiryInput,
            status = status,
            role = role
        )
    }

    fun hasMembershipChanged(before: MembershipSnapshot?, after: MembershipSnapshot?): Boolean {
        if (before == null || after == null) return false
        if (after.status == "deleted") return false
        return before.expiryInput != after.expiryInput ||
            before.status != after.status ||
            before.role != after.role
    }

    // ==================== UNIFIED EMAIL & PUSH HELPERS (WEB PARITY) ====================

    fun isValidGmailAddress(email: String?): Boolean {
        if (email.isNullOrBlank()) return false
        val clean = email.trim().lowercase(Locale.US)
        if (clean.endsWith("@moviznow.com")) return false
        return GMAIL_REGEX.matches(clean)
    }

    fun isEligibleEmailSubscriber(user: UserProfile, requireNewContentPref: Boolean = true): Boolean {
        if (!isValidGmailAddress(user.email)) return false
        if (user.status == "deleted") return false
        if (!user.emailNotificationsEnabled || user.emailNotificationsDisabled || user.isEmailUnsubscribed) return false
        if (!user.notificationPreferences.email.enabled) return false
        if (requireNewContentPref && !user.notificationPreferences.email.newContent) return false
        return true
    }

    fun selectLeastActiveEmailUsers(
        users: List<UserProfile>,
        limit: Int = 50,
        requireNewContentPref: Boolean = true
    ): List<UserProfile> {
        val eligible = users
            .filter { isEligibleEmailSubscriber(it, requireNewContentPref) }
            .sortedBy { u ->
                val lastMs = parseVersionTime(u.lastActive)
                if (lastMs > 0L) lastMs else parseVersionTime(u.createdAt).coerceAtLeast(0L)
            }
        val seen = HashSet<String>()
        val deduped = ArrayList<UserProfile>(eligible.size.coerceAtMost(if (limit > 0) limit else eligible.size))
        for (u in eligible) {
            val cleanEmail = u.email.trim().lowercase(Locale.US)
            if (seen.add(cleanEmail)) {
                deduped.add(u)
                if (limit > 0 && deduped.size >= limit) break
            }
        }
        return deduped
    }

    fun computeEffectiveMembershipStatus(user: UserProfile): String {
        val expired = user.status == "expired" ||
            (!user.expiryDate.isNullOrBlank() && user.expiryDate != "Lifetime" && isUserExpired(user.expiryDate))
        return when {
            user.role == "owner" -> "active"
            expired -> "expired"
            else -> "active"
        }
    }

    enum class BulkSelectionCriteria(val key: String, val label: String) {
        ALL("all", "Select All"),
        LEAST_ACTIVE_50("least_active_50", "50 Least Active"),
        ACTIVE("active", "Active"),
        EXPIRED("expired", "Expired"),
        PENDING("pending", "Pending"),
        USER_ROLE("user", "User Role"),
        SELECTED_CONTENT("selected_content", "Selected Content")
    }

    fun selectLeastActiveUsers(
        users: List<UserProfile>,
        limit: Int = 50
    ): List<UserProfile> {
        val sorted = users
            .filter { it.uid.isNotBlank() && it.status != "deleted" }
            .sortedBy { u ->
                val lastMs = parseVersionTime(u.lastActive)
                if (lastMs > 0L) lastMs else parseVersionTime(u.createdAt).coerceAtLeast(0L)
            }
        return if (limit > 0) sorted.take(limit) else sorted
    }

    fun getUsersForBulkCriteria(
        users: List<UserProfile>,
        criteria: BulkSelectionCriteria
    ): List<UserProfile> {
        val nonDeleted = users.filter { it.uid.isNotBlank() && it.status != "deleted" }
        return when (criteria) {
            BulkSelectionCriteria.ALL -> nonDeleted
            BulkSelectionCriteria.LEAST_ACTIVE_50 -> selectLeastActiveUsers(nonDeleted, 50)
            BulkSelectionCriteria.ACTIVE -> nonDeleted.filter { it.status == "active" }
            BulkSelectionCriteria.EXPIRED -> nonDeleted.filter { it.status == "expired" }
            BulkSelectionCriteria.PENDING -> nonDeleted.filter { it.status == "pending" }
            BulkSelectionCriteria.USER_ROLE -> nonDeleted.filter { it.role == "user" }
            BulkSelectionCriteria.SELECTED_CONTENT -> nonDeleted.filter { it.role == "selected_content" }
        }
    }

    fun isBulkGroupFullySelected(
        selectedIds: Set<String>,
        groupUsers: List<UserProfile>
    ): Boolean {
        if (groupUsers.isEmpty() || selectedIds.isEmpty()) return false
        return groupUsers.all { it.uid in selectedIds }
    }

    fun toggleBulkSelectionGroup(
        selectedIds: Set<String>,
        groupUsers: List<UserProfile>
    ): Set<String> {
        if (groupUsers.isEmpty()) return selectedIds
        val groupIds = groupUsers.mapNotNull { it.uid.takeIf { id -> id.isNotBlank() } }.toSet()
        return if (groupIds.all { it in selectedIds }) {
            selectedIds - groupIds
        } else {
            selectedIds + groupIds
        }
    }

    fun normalizeNotificationActionUrl(rawUrl: String?, fallback: String = ""): String {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty()) return fallback
        if (Regex("^(javascript|data|vbscript):", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)) {
            return fallback
        }
        return if (
            Regex("^https?://", RegexOption.IGNORE_CASE).containsMatchIn(trimmed) ||
            trimmed.startsWith("/")
        ) {
            trimmed
        } else {
            "/$trimmed"
        }
    }

    // ==================== GOOGLE CONTACTS NAMING PARITY ====================

    fun extractCityFromContactName(contactName: String?): String? {
        if (contactName.isNullOrBlank()) return null
        val regex = Regex("""\(([^)]+)\)""")
        var fallback: String? = null
        for (match in regex.findAll(contactName)) {
            val cand = match.groupValues[1].trim()
            if (cand.isBlank()) continue
            if (cand.matches(Regex("""^[\d\s+\-()]+$"""))) continue
            if (cand.equals("city", ignoreCase = true)) {
                fallback = "City"
            } else {
                return cand
            }
        }
        return fallback
    }

    fun formatNameWithCity(restOfName: String, targetCity: String): String {
        if (restOfName.isBlank()) return "User ($targetCity)"
        val trimmed = restOfName.trim()
        val regex = Regex("""\(([^)]+)\)""")
        val matches = regex.findAll(trimmed).filter {
            val c = it.groupValues[1].trim()
            c.isNotBlank() && !c.matches(Regex("""^[\d\s+\-()]+$"""))
        }.toList()

        if (matches.isNotEmpty()) {
            val sb = StringBuilder()
            var lastIdx = 0
            matches.forEachIndexed { idx, m ->
                sb.append(trimmed.substring(lastIdx, m.range.first))
                if (idx == 0) sb.append("($targetCity)")
                lastIdx = m.range.last + 1
            }
            sb.append(trimmed.substring(lastIdx))
            return sb.toString().replace(Regex("""\s{2,}"""), " ").trim()
        }
        val suffixMatch = Regex("""\s+(\+\d+|\d+|Paid|VIP)$""", RegexOption.IGNORE_CASE).find(trimmed)
        if (suffixMatch != null) {
            val before = trimmed.substring(0, suffixMatch.range.first).trim()
            val suffix = suffixMatch.value.trim()
            return "$before ($targetCity) $suffix"
        }
        return "$trimmed ($targetCity)"
    }

    fun cleanContactCity(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isBlank()) return null
        val unwrapped = trimmed.removePrefix("(").removeSuffix(")").trim()
        if (unwrapped.isBlank() || unwrapped.equals("city", ignoreCase = true)) return null
        return unwrapped
    }

    fun cleanContactEmail(raw: String?): String? {
        val trimmed = raw?.trim()?.lowercase(Locale.US).orEmpty()
        if (trimmed.isBlank() || !trimmed.contains("@") || trimmed.endsWith("@moviznow.com")) return null
        return trimmed
    }

    private val LEGACY_CONTACT_PREFIX_REGEX = Regex(
        """^(?:(?:Exd|Exp|Expired)(?:\s*[-·|:]\s*|\s+|(?=[A-Za-z]{1,5}(?:\s*[-/]?\s*\d{2,4}[/.-]\d{2}|Pending|Lifetime|Expired)))|(?:[A-Za-z]{0,5}(?:Pending|Lifetime|Expired)|(?:AU|AB|AV|AT|ASC|ACM|AUM|AM|AA|AO|AD|ADM|TM|TR|UM|CM|VIP)\s+(?:Pending|Lifetime|Expired))(?:\s*[-·|:]\s*|\s+)|(?:[A-Za-z]{1,5}[\s-]*)?\d{2,4}[/.-]\d{2}[/.-]\d{2,4}(?:\s*[-·|:]\s*|\s+))""",
        RegexOption.IGNORE_CASE
    )
    private val LEGACY_CITY_PLACEHOLDER_REGEX = Regex("""\s*\(\s*city\s*\)\s*""", RegexOption.IGNORE_CASE)
    private val PAREN_CITY_TAG_REGEX = Regex("""\s*\([^)]*[A-Za-z][^)]*\)\s*""")

    fun hasLegacyMovizNowContactName(rawName: String?): Boolean {
        val clean = rawName?.trim().orEmpty()
        if (clean.isBlank()) return false
        return LEGACY_CONTACT_PREFIX_REGEX.containsMatchIn(clean) ||
            LEGACY_CITY_PLACEHOLDER_REGEX.containsMatchIn(clean)
    }

    fun cleanLegacyMovizNowContactName(rawName: String?): String {
        val original = rawName?.trim().orEmpty()
        if (original.isBlank()) return ""
        val hadPrefix = LEGACY_CONTACT_PREFIX_REGEX.containsMatchIn(original)
        var cleaned = original
        if (hadPrefix) {
            repeat(4) {
                cleaned = cleaned.replace(LEGACY_CONTACT_PREFIX_REGEX, "").trim()
            }
            cleaned = cleaned.replace(PAREN_CITY_TAG_REGEX, " ")
        } else {
            cleaned = cleaned.replace(LEGACY_CITY_PLACEHOLDER_REGEX, " ")
        }
        return cleaned.replace(Regex("""\s{2,}"""), " ").trim()
    }

    fun stripOldContactPrefixesAndCity(rawName: String?): String {
        if (rawName.isNullOrBlank()) return ""
        var cleaned = rawName.trim()
        // Strip repeated prefixes if a contact was formatted more than once
        repeat(4) {
            cleaned = cleaned.replace(LEGACY_CONTACT_PREFIX_REGEX, "").trim()
        }
        // Strip trailing parenthetical city tags like "(Lahore)" or "(City)" while leaving phone numbers
        cleaned = cleaned.replace(PAREN_CITY_TAG_REGEX, " ")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
        return cleaned
    }

    fun formatCleanGoogleContactName(user: UserProfile, existingContactName: String? = null): String {
        val fromProfile = stripOldContactPrefixesAndCity(user.displayName)
        if (fromProfile.isNotBlank()) return fromProfile
        val fromExisting = stripOldContactPrefixesAndCity(existingContactName)
        if (fromExisting.isNotBlank()) return fromExisting
        val fromEmail = cleanContactEmail(user.email)?.substringBefore("@")?.trim()
        if (!fromEmail.isNullOrBlank()) return fromEmail
        return standardizePhone(user.phone).ifBlank { "Member" }
    }

    fun formatGoogleContactName(user: UserProfile, existingContactName: String? = null): String {
        return formatCleanGoogleContactName(user, existingContactName)
    }

    fun formatContactRoleTitle(role: String?): String? {
        val clean = role?.trim()?.lowercase(Locale.US)?.replace(Regex("[-\\s]+"), "_").orEmpty()
        if (clean.isBlank()) return null
        return when (clean) {
            "vip" -> "VIP"
            "basic" -> "Basic"
            "trial" -> "Trial"
            "selected_content" -> "Selected Content"
            "content_manager" -> "Content Manager"
            "user_manager" -> "User Manager"
            "manager" -> "Manager"
            "admin" -> "Admin"
            "owner" -> "Owner"
            else -> clean.replace("_", " ").split(" ").filter { it.isNotBlank() }
                .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase(Locale.US) } }
        }
    }

    fun formatShortExpiryDate(expiryDate: String?): String? {
        val raw = expiryDate?.trim().orEmpty()
        if (raw.isBlank() || raw.equals("null", ignoreCase = true) || raw.equals("None", ignoreCase = true)) {
            return null
        }
        if (raw.equals("Lifetime", ignoreCase = true)) return "Lifetime"
        val ymd = getExpiryDateInputValue(raw).ifBlank { raw.substringBefore("T").trim() }
        val match = Regex("""^(\d{4})-(\d{2})-(\d{2})$""").find(ymd) ?: return ymd.ifBlank { null }
        val yy = match.groupValues[1].takeLast(2)
        val mm = match.groupValues[2]
        val dd = match.groupValues[3]
        return "$dd/$mm/$yy"
    }

    fun formatContactCompanyStatus(
        status: String?,
        expiryDate: String?,
        role: String? = null
    ): String {
        val s = status?.trim()?.lowercase(Locale.US).orEmpty()
        val effective = when {
            s == "deleted" -> "Deleted"
            s == "banned" || s == "suspended" || s == "blocked" -> "Banned"
            s == "pending" -> "Pending"
            s == "expired" -> "Expired"
            !expiryDate.isNullOrBlank() && !expiryDate.equals("Lifetime", ignoreCase = true) && isUserExpired(expiryDate) -> "Expired"
            s == "active" || s == "approved" -> "Active"
            else -> "Member"
        }
        val parts = mutableListOf("MovizNow")
        formatContactRoleTitle(role)?.let { parts.add(it) }
        parts.add(effective)
        formatShortExpiryDate(expiryDate)?.let { parts.add(it) }
        return parts.joinToString(" • ")
    }

    fun formatContactExpiryEventDate(expiryDate: String?): String? {
        val raw = expiryDate?.trim().orEmpty()
        if (raw.isBlank() || raw.equals("Lifetime", ignoreCase = true) || raw.equals("None", ignoreCase = true)) {
            return null
        }
        val datePart = raw.substringBefore("T").trim()
        return if (Regex("""^\d{4}-\d{2}-\d{2}$""").matches(datePart)) datePart else null
    }

    fun buildStructuredContactNote(
        uid: String?,
        role: String?,
        status: String?,
        expiryDate: String?,
        city: String?,
        source: String = "MovizNow",
        updatedAt: String? = null
    ): String {
        val parts = mutableListOf<String>()
        uid?.trim()?.takeIf { it.isNotBlank() }?.let { parts.add("UID: $it") }
        role?.trim()?.takeIf { it.isNotBlank() }?.let { parts.add("Role: $it") }
        status?.trim()?.takeIf { it.isNotBlank() }?.let { parts.add("Status: $it") }
        val expiryLabel = expiryDate?.trim()?.takeIf { it.isNotBlank() }?.let {
            if (it.equals("Lifetime", ignoreCase = true)) "Lifetime"
            else getExpiryDateInputValue(it).ifBlank { it.substringBefore("T") }
        } ?: "None"
        parts.add("Expiry: $expiryLabel")
        cleanContactCity(city)?.let { parts.add("City: $it") }
        if (source.isNotBlank()) parts.add("Source: $source")
        updatedAt?.trim()?.takeIf { it.isNotBlank() }?.let { parts.add("Updated: ${it.substringBefore("T")}") }
        return parts.joinToString(" | ")
    }

    fun isPhoneMatchInContact(userPhone: String?, person: GoogleContactPerson): Boolean {
        val targetKey = phoneMatchKey(userPhone)
        if (targetKey.isBlank()) return false
        return person.phoneNumbers.any { p ->
            val key = phoneMatchKey(p)
            key.isNotBlank() && (key == targetKey || (key.length >= 9 && targetKey.length >= 9 && key.takeLast(9) == targetKey.takeLast(9)))
        }
    }

    /**
     * API-24-safe ISO-8601 timestamp parser (avoids java.time.Instant without desugaring).
     * Returns epoch milliseconds, or 0L if blank or unparseable.
     */
    fun parseIsoTimestampMillis(raw: String?): Long {
        val input = raw?.trim().orEmpty()
        if (input.isBlank()) return 0L
        val normalized = input
            .replace(Regex("(\\.\\d{3})\\d+"), "$1")
            .replace(Regex("Z$", RegexOption.IGNORE_CASE), "+0000")
            .replace(Regex("([+-]\\d{2}):(\\d{2})$"), "$1$2")
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
            "yyyy-MM-dd'T'HH:mm:ssZ",
            "yyyy-MM-dd'T'HH:mm:ss.SSS",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd"
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                val fmt = SimpleDateFormat(pattern, Locale.US)
                fmt.timeZone = java.util.TimeZone.getTimeZone("UTC")
                fmt.parse(normalized)?.time
            }.getOrNull()
            if (parsed != null && parsed > 0L) return parsed
        }
        return 0L
    }

    // ==================== LINK & DOMAIN UTILITIES ====================

    fun isHubcloudRecoveryLink(rawUrl: String): Boolean {
        val u = rawUrl.lowercase(Locale.US)
        if (u.isBlank()) return false
        return u.contains("/recover/") ||
            u.contains("/recovery/") ||
            u.contains("/recovery") ||
            u.contains("/recover") ||
            u.contains("recovery.php") ||
            u.contains("recover.php") ||
            u.contains("hubcloudreport") ||
            u.contains("gamerxyt.com") ||
            u.contains("sportverse.cc") ||
            u.contains("gadgetscloud") ||
            u.contains("hubcloud.recovery") ||
            Regex("[?&](?:action=)?recover(?:y)?\\b", RegexOption.IGNORE_CASE).containsMatchIn(u) ||
            Regex("\\brecovery[-_]?link\\b", RegexOption.IGNORE_CASE).containsMatchIn(u)
    }

    fun isHubcloudLibraryLink(rawUrl: String): Boolean {
        if (rawUrl.isBlank() || isHubcloudRecoveryLink(rawUrl)) return false
        val u = rawUrl.lowercase(Locale.US)
        if (
            u.contains("pixeldrain") ||
            u.contains("pixel.drain") ||
            u.contains("pixeldra.in") ||
            u.contains("workers.dev") ||
            u.contains("fsl") ||
            u.contains("telegram") ||
            u.contains("t.me") ||
            u.contains("gdflix")
        ) return false
        return u.contains("hubcloud") || u.contains("hubcould") || u.contains("hubdrive") || u.contains("drivehub") || u.contains("vcloud")
    }

    fun normalizeHubcloudDomain(rawUrl: String, targetDomain: String = activeHubcloudDomain): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return ""
        val effectiveDomain = if (targetDomain.isBlank() || isLegacyHubcloudDomain(targetDomain)) {
            activeHubcloudDomain
        } else {
            targetDomain.trim().trimEnd('/')
        }
        val targetHost = try {
            URI(if (effectiveDomain.startsWith("http")) effectiveDomain else "https://$effectiveDomain").host?.removePrefix("www.") ?: "hubcloud.mov"
        } catch (_: Exception) {
            "hubcloud.mov"
        }
        return try {
            val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "https://$trimmed"
            val uri = URI(withScheme)
            val host = (uri.host ?: "").lowercase(Locale.US).removePrefix("www.")
            if ((host.contains("hubcloud") || host.contains("hubcould")) && host != targetHost) {
                trimmed.replace(Regex("https?://(?:www\\.)?(?:hubcloud|hubcould)\\.[a-z0-9-]+", RegexOption.IGNORE_CASE), effectiveDomain)
            } else {
                trimmed
            }
        } catch (_: Exception) {
            if (Regex("(?:hubcloud|hubcould)\\.[a-z0-9-]+", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)) {
                trimmed.replace(Regex("https?://(?:www\\.)?(?:hubcloud|hubcould)\\.[a-z0-9-]+", RegexOption.IGNORE_CASE), effectiveDomain)
            } else trimmed
        }
    }

    fun getHubcloudLibraryUrl(url: String?, finalUrl: String? = null, targetDomain: String = activeHubcloudDomain): String {
        if (!url.isNullOrBlank() && isHubcloudLibraryLink(url)) return normalizeHubcloudDomain(url, targetDomain)
        if (!finalUrl.isNullOrBlank() && isHubcloudLibraryLink(finalUrl)) return normalizeHubcloudDomain(finalUrl, targetDomain)
        return ""
    }

    fun normalizeUrl(rawUrl: String?): String {
        if (rawUrl.isNullOrBlank()) return ""
        return try {
            val cleaned = rawUrl.trim()
            val uri = URI(if (cleaned.startsWith("http")) cleaned else "https://$cleaned")
            val host = (uri.host ?: "").lowercase(Locale.US).removePrefix("www.")
            val path = (uri.path ?: "").trimEnd('/')
            val query = uri.query?.let { "?$it" } ?: ""
            "$host$path$query".lowercase(Locale.US)
        } catch (_: Exception) {
            rawUrl.trim().lowercase(Locale.US).trimEnd('/')
        }
    }

    fun extractTitleAndYear(rawInput: String): Pair<String, Int?> {
        val parsed = LinkCheckerUtils.extractTitleAndYear(rawInput)
        return parsed.title to parsed.year
    }

    fun parseSizeToBytes(sizeStr: String?, unitHint: String? = null): Long {
        if (sizeStr.isNullOrBlank()) return 0L
        val num = sizeStr.replace(Regex("[^0-9.]"), "").toDoubleOrNull() ?: return 0L
        val upper = "${sizeStr} ${unitHint.orEmpty()}".uppercase(Locale.US)
        return when {
            upper.contains("GB") -> (num * 1024.0 * 1024.0 * 1024.0).toLong()
            upper.contains("MB") -> (num * 1024.0 * 1024.0).toLong()
            upper.contains("KB") -> (num * 1024.0).toLong()
            else -> (num * 1024.0 * 1024.0).toLong()
        }
    }

    fun parseSizeInGb(sizeStr: String?, unitHint: String? = null): Double {
        val bytes = parseSizeToBytes(sizeStr, unitHint)
        return if (bytes > 0L) bytes / (1024.0 * 1024.0 * 1024.0) else 0.0
    }

    fun getSizeInMB(sizeStr: String?, unitHint: String? = null): Double {
        if (sizeStr.isNullOrBlank()) return 0.0
        val num = sizeStr.replace(",", "").replace(Regex("[^0-9.]"), "").toDoubleOrNull() ?: return 0.0
        val u = "${sizeStr} ${unitHint.orEmpty()}".uppercase(Locale.US)
        return when {
            u.contains("TB") -> num * 1_000_000.0
            u.contains("GB") -> num * 1000.0
            else -> num
        }
    }

    fun getItemQualityCategory(r: LinkCheckResult): String {
        return LinkCheckerUtils.getItemQualityCategory(r)
    }

    fun isPixeldrainUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val l = url.lowercase(Locale.US)
        return l.contains("pixeldrain.com") ||
            l.contains("pixeldrain.dev") ||
            l.contains("pixeldrain.net") ||
            l.contains("pixel.drain") ||
            l.contains("pixeldra.in") ||
            l.contains("pixeldrain")
    }

    fun isExtractableLink(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val l = url.lowercase(Locale.US)
        return l.contains("hubcloud") ||
            l.contains("hubcould") ||
            l.contains("vcloud") ||
            l.contains("hubdrive") ||
            l.contains("moviesdrive") ||
            l.contains("skymovies") ||
            l.contains("mdrive") ||
            l.contains("filmygo") ||
            l.contains("gadgetsyn") ||
            l.contains("techy") ||
            l.contains("drivehub") ||
            l.contains("gdflix") ||
            l.contains("filepress") ||
            l.contains("fastdl") ||
            l.contains("filesdl") ||
            l.contains("linkmake")
    }

    fun hasPixeldrainDownload(r: LinkCheckResult): Boolean {
        if (r.hasPixeldrain) return true
        val u = (r.finalUrl ?: r.url).lowercase(Locale.US)
        if (isPixeldrainUrl(u)) return true
        return r.candidates.any { c ->
            val t = "${c.text} ${c.href}".lowercase(Locale.US)
            isPixeldrainUrl(t)
        }
    }

    fun isMissingPixeldrain(r: LinkCheckResult): Boolean {
        val isHub = "${r.url} ${r.finalUrl.orEmpty()}".lowercase(Locale.US).let {
            it.contains("hubcloud") || it.contains("vcloud") || it.contains("hubdrive")
        }
        return isHub && !hasPixeldrainDownload(r)
    }

    fun isRomanized(str: String?): Boolean {
        if (str.isNullOrBlank()) return false
        return !NON_ROMAN_REGEX.containsMatchIn(str)
    }

    fun formatContentCardTitle(item: ContentItem): String {
        val sec = item.secondTitle?.trim().orEmpty()
        val hasDistinctSecond = sec.isNotBlank() &&
            !sec.equals(item.title, ignoreCase = true) &&
            isRomanized(sec)
        val baseTitle = if (hasDistinctSecond) "${item.title} ($sec)" else item.title
        if (item.type.equals("movie", ignoreCase = true)) return baseTitle
        val seasons = item.seasons
        if (seasons.isEmpty()) return baseTitle
        return if (seasons.size == 1) {
            val season = seasons[0]
            val lastEp = season.episodes.maxOfOrNull { it.episodeNumber } ?: 0
            if (lastEp > 0) "$baseTitle (Season ${season.seasonNumber} Episode $lastEp)"
            else "$baseTitle (Season ${season.seasonNumber})"
        } else if (seasons.size == 2) {
            val nums = seasons.map { it.seasonNumber }.sorted()
            "$baseTitle (Season ${nums.joinToString(",")})"
        } else {
            val nums = seasons.map { it.seasonNumber }.sorted()
            "$baseTitle (Season ${nums.first()}-${nums.last()})"
        }
    }

    fun formatRuntime(runtime: String?): String {
        if (runtime.isNullOrBlank()) return ""
        val trimmed = runtime.trim()
        val colonMatch = Regex("""^(\d{1,2}):(\d{2})$""").find(trimmed)
        if (colonMatch != null) {
            val hours = colonMatch.groupValues[1].toIntOrNull() ?: 0
            val minutes = colonMatch.groupValues[2].toIntOrNull() ?: 0
            return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
        }
        var totalMinutes = 0
        val isEpisode = trimmed.contains("/episode", ignoreCase = true)
        val hMatch = Regex("""(\d+)\s*h""", RegexOption.IGNORE_CASE).find(trimmed)
        val mMatch = Regex("""(\d+)\s*m""", RegexOption.IGNORE_CASE).find(trimmed)
        if (hMatch != null || mMatch != null) {
            if (hMatch != null) totalMinutes += (hMatch.groupValues[1].toIntOrNull() ?: 0) * 60
            if (mMatch != null) totalMinutes += mMatch.groupValues[1].toIntOrNull() ?: 0
        } else {
            val numMatch = Regex("""^(\d+)$""").find(trimmed)
            if (numMatch != null) totalMinutes = numMatch.groupValues[1].toIntOrNull() ?: 0
        }
        if (totalMinutes > 0) {
            val h = totalMinutes / 60
            val m = totalMinutes % 60
            val res = if (h > 0) "${h}h ${m}m" else "${m}m"
            return if (isEpisode) "$res/episode" else res
        }
        return trimmed
    }

    fun cleanImdbRating(rawRating: String?): String {
        val cleaned = rawRating?.replace("/10", "")?.trim().orEmpty()
        return if (cleaned.isBlank() || cleaned == "0" || cleaned == "0.0" || cleaned.equals("N/A", ignoreCase = true)) {
            ""
        } else {
            cleaned
        }
    }

    fun scoreTMDBItem(
        item: TmdbSearchResult,
        searchTitle: String,
        searchYear: String? = null,
        forceType: String? = null,
        searchSecondTitle: String? = null
    ): Double {
        fun norm(s: String) = s.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
        val rawTitle = item.title
        val rawOrig = item.originalTitle.orEmpty()
        val titleNorm = norm(rawTitle)
        val origNorm = norm(rawOrig)

        fun calcTitleScore(sTitle: String): Double {
            if (sTitle.isBlank()) return 0.0
            val sNorm = norm(sTitle)
            if (sNorm.isBlank()) return 0.0
            if ((titleNorm.isNotBlank() && titleNorm == sNorm) || (origNorm.isNotBlank() && origNorm == sNorm)) return 1000.0
            if ((titleNorm.isNotBlank() && titleNorm.startsWith(sNorm)) || (origNorm.isNotBlank() && origNorm.startsWith(sNorm))) return 300.0
            if (titleNorm.isNotBlank() && (titleNorm.contains(sNorm) || sNorm.contains(titleNorm))) return 100.0
            if (origNorm.isNotBlank() && (origNorm.contains(sNorm) || sNorm.contains(origNorm))) return 100.0
            return 0.0
        }

        var score = maxOf(calcTitleScore(searchTitle), calcTitleScore(searchSecondTitle.orEmpty()))

        val auxKeywords = listOf(
            "podcast", "aftershow", "behind the scenes", "making of", "recap",
            "unfiltered", "talk show", "audiobook", "fan series", "discussion",
            "soundtrack", "interview", "extras", "companion"
        )
        val searchLower = "${searchTitle} ${searchSecondTitle.orEmpty()}".lowercase(Locale.US)
        if (auxKeywords.none { searchLower.contains(it) }) {
            val titleLow = "${rawTitle} ${rawOrig}".lowercase(Locale.US)
            val overviewLow = item.overview.lowercase(Locale.US)
            if (auxKeywords.any { titleLow.contains(it) }) score -= 2000.0
            else if (auxKeywords.any { overviewLow.contains(it) }) score -= 300.0
        }

        if (!forceType.isNullOrBlank() && forceType != "all") {
            val nf = if (forceType == "tv") "series" else forceType
            val nt = if (item.type == "tv") "series" else item.type
            score += if (nf == nt) 200.0 else -100.0
        }

        val isSeries = item.type == "series" || item.type == "tv" || forceType == "series" || forceType == "tv"
        val skipYearScore = isSeries && (searchYear == "2026" || searchYear == "2027")
        val targetYear = searchYear?.toIntOrNull()
        val itemYear = item.releaseDate.take(4).toIntOrNull() ?: item.year
        if (targetYear != null && !skipYearScore && itemYear > 1900) {
            val diff = kotlin.math.abs(itemYear - targetYear)
            score += when {
                diff == 0 -> 500.0
                diff == 1 -> 300.0
                diff <= 3 -> 100.0
                else -> -(diff * 20.0)
            }
        }

        score += minOf(item.popularity, 500.0)
        score += minOf(item.voteCount / 10.0, 300.0)
        return score
    }

    fun rankTMDBResults(
        results: List<TmdbSearchResult>,
        searchTitle: String,
        searchYear: String? = null,
        forceType: String? = null,
        searchSecondTitle: String? = null
    ): List<TmdbSearchResult> {
        return results.sortedWith(
            compareByDescending<TmdbSearchResult> { scoreTMDBItem(it, searchTitle, searchYear, forceType, searchSecondTitle) }
                .thenByDescending { it.popularity }
                .thenByDescending { it.voteCount }
        )
    }

    fun findMatchingGenreId(name: String, genres: List<Genre>): String? {
        val fetched = name.lowercase(Locale.US).trim()
        if (fetched.isBlank()) return null
        return genres.firstOrNull { g ->
            val gName = g.name.lowercase(Locale.US)
            fetched == gName ||
                fetched.contains(gName) ||
                gName.contains(fetched) ||
                (fetched == "history" && gName == "historical") ||
                (fetched == "historical" && gName == "history") ||
                ((fetched == "sci-fi" || fetched == "science fiction") && gName.contains("sci"))
        }?.id
    }

    fun findMatchingLanguageId(name: String, languages: List<Language>): String? {
        val lower = name.lowercase(Locale.US).trim()
        if (lower.isBlank()) return null
        val norm = lower.replace(LANG_NORM_REGEX, "")
        languages.firstOrNull { it.name.lowercase(Locale.US) == lower }?.let { return it.id }
        if (lower.contains("line")) {
            languages.firstOrNull { l ->
                val lNorm = l.name.lowercase(Locale.US).replace(LANG_NORM_REGEX, "")
                lNorm.contains("line") && (!lower.contains("hindi") || lNorm.contains("hindi"))
            }?.let { return it.id }
        }
        return languages.firstOrNull {
            it.name.lowercase(Locale.US).replace(LANG_NORM_REGEX, "") == norm
        }?.id
    }

    fun findMatchingQualityId(name: String, qualities: List<Quality>): String? {
        val lower = name.lowercase(Locale.US).trim()
        if (lower.isBlank()) return null
        val norm = lower.replace(QUAL_NORM_REGEX, "")
        qualities.firstOrNull { it.name.lowercase(Locale.US) == lower }?.let { return it.id }
        if (norm.contains("v2") || norm.contains("hq")) {
            qualities.firstOrNull { q ->
                val qNorm = q.name.lowercase(Locale.US).replace(QUAL_NORM_REGEX, "")
                (qNorm.contains("v2") && qNorm.contains("hdtc")) ||
                    (qNorm.contains("hq") && qNorm.contains("hdtc")) ||
                    qNorm.contains("v2hdtc") ||
                    qNorm.contains("hqhdtc")
            }?.let { return it.id }
        }
        return qualities.firstOrNull {
            it.name.lowercase(Locale.US).replace(QUAL_NORM_REGEX, "") == norm
        }?.id
    }

    fun isUserOnline(lastActive: String?, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (lastActive.isNullOrBlank()) return false
        val ms = parseIsoMillis(lastActive) ?: return false
        val diff = nowMs - ms
        return diff in -60_000L..(4 * 60 * 1000L)
    }

    fun parseIsoMillis(iso: String?): Long? {
        val ms = parseVersionTime(iso)
        return if (ms > 0L) ms else null
    }

    fun formatRelativeTime(iso: String?): String {
        val ms = parseIsoMillis(iso) ?: return iso?.take(10).orEmpty().ifBlank { "Never" }
        val diff = (System.currentTimeMillis() - ms).coerceAtLeast(0L)
        val mins = diff / 60_000L
        val hours = mins / 60L
        val days = hours / 24L
        return when {
            mins < 1 -> "Just now"
            mins < 60 -> "${mins}m ago"
            hours < 24 -> "${hours}h ago"
            days < 30 -> "${days}d ago"
            else -> formatLocalDate(iso, iso?.take(10).orEmpty())
        }
    }

    fun calculateAge(dob: String?): Int? {
        if (dob.isNullOrBlank()) return null
        val parts = dob.trim().substringBefore("T").split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        val now = Calendar.getInstance()
        var age = now.get(Calendar.YEAR) - y
        val curM = now.get(Calendar.MONTH) + 1
        val curD = now.get(Calendar.DAY_OF_MONTH)
        if (curM < m || (curM == m && curD < d)) age--
        return if (age in 1..120) age else null
    }

    fun formatTimeSpent(seconds: Long): String {
        if (seconds <= 0L) return "0m"
        val hrs = seconds / 3600L
        val mins = (seconds % 3600L) / 60L
        return when {
            hrs > 0L && mins > 0L -> "${hrs}h ${mins}m"
            hrs > 0L -> "${hrs}h"
            mins > 0L -> "${mins}m"
            else -> "${seconds}s"
        }
    }

    fun buildMembershipWhatsAppMessage(user: UserProfile): String {
        val name = user.effectiveName
        val expiryText = when {
            user.expiryDate == "Lifetime" -> "Lifetime Access 👑"
            !user.expiryDate.isNullOrBlank() -> user.expiryDate.take(10)
            else -> "Not Activated"
        }
        val effectiveStatus = computeEffectiveMembershipStatus(user)
        val isExpired = effectiveStatus == "expired"
        val statusLabel = (if (isExpired) "expired" else user.status).replaceFirstChar { it.uppercaseChar() }
        val roleLabel = user.role.uppercase(Locale.US)
        return buildString {
            appendLine("Assalam-o-Alaikum *$name*! 👋")
            appendLine()
            appendLine("Here is your *MovizNow* Membership update:")
            appendLine("• Plan: *$roleLabel*")
            appendLine("• Status: *$statusLabel*")
            appendLine("• Valid Until: *$expiryText*")
            if (isExpired) {
                appendLine()
                appendLine("Your membership has expired. Reply here if you'd like to renew and continue enjoying ad-free 4K/1080p streaming & downloads!")
            } else {
                appendLine()
                appendLine("Thank you for being a valued MovizNow member! 🎬")
            }
        }.trim()
    }

    fun buildPasswordResetWhatsAppMessage(user: UserProfile, tempPassword: String): String {
        val name = user.effectiveName
        val loginId = standardizePhone(user.phone).ifBlank { user.email }
        return buildString {
            appendLine("Assalam-o-Alaikum *$name*! 🔐")
            appendLine()
            appendLine("Your *MovizNow* login password has been reset by Admin.")
            appendLine("• Login Phone/ID: *$loginId*")
            appendLine("• Temporary Password / PIN: *$tempPassword*")
            appendLine()
            appendLine("Please sign in using WhatsApp Login with this temporary password and set a new password.")
        }.trim()
    }

    val DEFAULT_BANK_ACCOUNTS: List<com.moviznow.admin.data.model.BankAccount> = listOf(
        com.moviznow.admin.data.model.BankAccount(
            id = "easypaisa",
            name = "Easypaisa",
            accountTitle = "",
            accountNumber = "",
            color = "#22c55e",
            labelColor = "#22c55e"
        ),
        com.moviznow.admin.data.model.BankAccount(
            id = "jazzcash",
            name = "JazzCash",
            accountTitle = "",
            accountNumber = "",
            color = "#ef4444",
            labelColor = "#ef4444"
        ),
        com.moviznow.admin.data.model.BankAccount(
            id = "nayapay",
            name = "NayaPay",
            accountTitle = "",
            accountNumber = "",
            color = "#f97316",
            labelColor = "#f97316"
        ),
        com.moviznow.admin.data.model.BankAccount(
            id = "sadapay",
            name = "SadaPay",
            accountTitle = "",
            accountNumber = "",
            color = "#2dd4bf",
            labelColor = "#2dd4bf"
        )
    )

    fun effectiveBankAccounts(settings: com.moviznow.admin.data.model.AppSettings): List<com.moviznow.admin.data.model.BankAccount> {
        return settings.bankAccounts.ifEmpty { DEFAULT_BANK_ACCOUNTS }
    }

    fun effectiveBankNumber(
        bank: com.moviznow.admin.data.model.BankAccount,
        settings: com.moviznow.admin.data.model.AppSettings
    ): String {
        return bank.accountNumber.trim()
            .ifBlank { settings.accountNumber.trim() }
            .ifBlank { "03416286423" }
    }

    fun effectiveBankTitle(
        bank: com.moviznow.admin.data.model.BankAccount,
        settings: com.moviznow.admin.data.model.AppSettings
    ): String {
        return bank.accountTitle.trim()
            .ifBlank { settings.accountTitle.trim() }
            .ifBlank { "Asmat Ullah" }
    }

    fun isIbanNumber(value: String?): Boolean {
        val clean = value.orEmpty().replace(WHITESPACE_REGEX, "")
        if (clean.isBlank()) return false
        return IBAN_REGEX.matches(clean)
    }

    fun isFutureAirDate(airDate: String?): Boolean {
        val clean = airDate?.trim()?.substringBefore("T").orEmpty()
        if (clean.isBlank()) return false
        return try {
            val sdf = utcYmdThreadLocal.get() ?: return false
            val parsed = sdf.parse(clean) ?: return false
            parsed.time > System.currentTimeMillis()
        } catch (_: Exception) {
            false
        }
    }

    fun buildOrderWhatsAppMessage(
        order: com.moviznow.admin.data.model.OrderRecord,
        settings: com.moviznow.admin.data.model.AppSettings
    ): String {
        val name = order.userName.ifBlank { "Member" }
        val banks = effectiveBankAccounts(settings)
        return buildString {
            appendLine("Assalam-o-Alaikum *$name*! 👋")
            appendLine()
            if (order.status == "approved") {
                appendLine("✅ Your MovizNow order *#${order.id}* (Rs. ${order.amount.toInt()}) has been *APPROVED*!")
                appendLine("Your account access is now active. Enjoy streaming & downloading on MovizNow! 🎬")
            } else {
                appendLine("Regarding your MovizNow order *#${order.id}* (Rs. ${order.amount.toInt()} — Status: *${order.status.uppercase(Locale.US)}*):")
                appendLine()
                appendLine("💳 *Payment Accounts:*")
                banks.forEach { bank ->
                    val accNum = effectiveBankNumber(bank, settings)
                    val accTitle = effectiveBankTitle(bank, settings)
                    val numLabel = if (isIbanNumber(accNum)) "IBAN" else "Account"
                    appendLine("• *${bank.name}* ($numLabel): `$accNum` — $accTitle")
                }
                appendLine()
                appendLine("Please share your payment receipt / TRX ID here so we can verify and activate your order quickly.")
            }
        }.trim()
    }

    fun getDuplicateKey(item: ContentItem): String {
        val title = item.title.trim().lowercase(Locale.US)
        val baseTitle = if (item.type == "series") {
            title.replace(DUP_SERIES_REGEX, "").trim()
        } else title
        return if (item.type == "movie") {
            "movie_${baseTitle}_${item.year.takeIf { it > 0 }?.toString().orEmpty()}"
        } else {
            "series_$baseTitle"
        }
    }

    private fun extractLinkFingerprintsList(item: ContentItem): List<String> {
        val urls = mutableListOf<String>()
        if (item.type == "movie") {
            urls.addAll(item.movieLinks.map { it.url })
        } else {
            urls.addAll(item.fullSeasonZip.map { it.url })
            urls.addAll(item.fullSeasonMkv.map { it.url })
            item.seasons.forEach { s ->
                urls.addAll(s.zipLinks.map { it.url })
                urls.addAll(s.mkvLinks.map { it.url })
                s.episodes.forEach { ep -> urls.addAll(ep.links.map { it.url }) }
            }
        }
        return urls.mapNotNull { normalizeUrl(it).takeIf { n -> n.isNotBlank() } }
    }

    fun getDuplicateLinkStatus(item: ContentItem, allContent: List<ContentItem>): String? {
        val key = getDuplicateKey(item)
        val groupItems = allContent.filter { getDuplicateKey(it) == key }
        if (groupItems.size <= 1) return null

        val myUrls = extractLinkFingerprintsList(item)
        if (myUrls.isEmpty()) return null

        val groupUrls = groupItems.map { it.id to extractLinkFingerprintsList(it) }
        val allItemsHaveUrls = groupUrls.all { it.second.isNotEmpty() }
        val firstSorted = groupUrls.firstOrNull()?.second?.sorted().orEmpty()
        val allSameAcrossGroup = allItemsHaveUrls && groupUrls.all {
            it.second.size == firstSorted.size && it.second.sorted() == firstSorted
        }
        if (allSameAcrossGroup) return "all_same"

        val myUrlSet = myUrls.toSet()
        val sharesLinkWithOther = groupUrls.any { (otherId, otherUrls) ->
            otherId != item.id && otherUrls.any { myUrlSet.contains(it) }
        }
        val hasInternalDuplicate = myUrlSet.size < myUrls.size
        return if (sharesLinkWithOther || hasInternalDuplicate) "same_link" else null
    }

    fun hasNoHubcloud(item: ContentItem): Boolean {
        val allUrls = buildList {
            addAll(item.movieLinks.map { it.url })
            addAll(item.fullSeasonZip.map { it.url })
            addAll(item.fullSeasonMkv.map { it.url })
            item.seasons.forEach { s ->
                addAll(s.zipLinks.map { it.url })
                addAll(s.mkvLinks.map { it.url })
                s.episodes.forEach { ep -> addAll(ep.links.map { it.url }) }
            }
        }.filter { it.isNotBlank() }
        if (allUrls.isEmpty()) return false
        return allUrls.none { isHubcloudLibraryLink(it) }
    }

    fun getMissingLabels(
        item: ContentItem,
        genresMap: Map<String, String> = emptyMap(),
        languagesMap: Map<String, String> = emptyMap(),
        qualitiesMap: Map<String, String> = emptyMap()
    ): List<String> {
        val missing = mutableListOf<String>()
        val nowMs = System.currentTimeMillis()
        if (item.posterUrl.isBlank()) missing.add("Missing Poster")
        if (item.year <= 0) missing.add("Missing Year")
        if (item.genreIds.isEmpty()) missing.add("Missing Genre")
        if (item.languageIds.isEmpty()) missing.add("Missing Language")
        if (item.qualityId.isNullOrBlank()) missing.add("Missing Print Quality")

        fun isStandardNonHevc(link: LinkDef, res: String): Boolean {
            return link.name.contains(res, ignoreCase = true) &&
                !link.name.uppercase(Locale.US).contains("HEVC") &&
                link.url.isNotBlank()
        }

        if (item.type == "movie") {
            val ml = item.movieLinks
            val has480 = ml.any { isStandardNonHevc(it, "480p") }
            val has720 = ml.any { isStandardNonHevc(it, "720p") }
            val has1080 = ml.any { isStandardNonHevc(it, "1080p") }

            ml.forEach { l ->
                val isStd = listOf("480p", "720p", "1080p").any { res ->
                    l.name.contains(res, ignoreCase = true) && !l.name.uppercase(Locale.US).contains("HEVC")
                }
                if (l.url.isBlank() && !isStd) {
                    missing.add("Missing Link URL: ${l.name.ifBlank { "Link" }}")
                }
            }

            if (!has480) missing.add("Missing 480p")
            if (!has720) missing.add("Missing 720p")
            if (!has1080) missing.add("Missing 1080p")
        } else if (item.type == "series") {
            if (item.seasons.isEmpty()) {
                missing.add("Missing Seasons Data")
            } else {
                item.seasons.forEach { s ->
                    val seasonAirMs = parseIsoMillis(s.airDate)
                    val seasonIsUpcoming = s.isUpcoming || (seasonAirMs != null && seasonAirMs > nowMs)
                    if ((s.year == null || s.year <= 0) && !seasonIsUpcoming) {
                        missing.add("Missing S${s.seasonNumber} Year")
                    }

                    val zips = s.zipLinks
                    val mkvs = s.mkvLinks
                    if (zips.isEmpty() && !seasonIsUpcoming) missing.add("Missing S${s.seasonNumber} Zip")
                    if (mkvs.isEmpty() && !seasonIsUpcoming) missing.add("Missing S${s.seasonNumber} MKV")

                    if (s.episodes.isEmpty() && !seasonIsUpcoming) {
                        missing.add("Missing S${s.seasonNumber} Episodes")
                    } else if (s.episodes.isNotEmpty()) {
                        val seasonHas1080 = s.episodes.any { ep ->
                            ep.links.any { it.name.contains("1080p", ignoreCase = true) }
                        }
                        s.episodes.forEach { ep ->
                            val epAirMs = parseIsoMillis(ep.airDate)
                            val epIsUpcoming = ep.isUpcoming || seasonIsUpcoming || (epAirMs != null && epAirMs > nowMs)
                            if (ep.links.isEmpty() && !epIsUpcoming) {
                                missing.add("Missing S${s.seasonNumber}E${ep.episodeNumber}")
                            } else if (ep.links.isNotEmpty()) {
                                val has720p = ep.links.any { isStandardNonHevc(it, "720p") }
                                val has720pHevc = ep.links.any {
                                    it.name.contains("720p", ignoreCase = true) &&
                                        it.name.uppercase(Locale.US).contains("HEVC") &&
                                        it.url.isNotBlank()
                                }
                                val has1080p = ep.links.any { isStandardNonHevc(it, "1080p") }

                                ep.links.forEach { l ->
                                    val isStandardRes = listOf("480p", "720p", "1080p").any { res ->
                                        l.name.contains(res, ignoreCase = true) && !l.name.uppercase(Locale.US).contains("HEVC")
                                    }
                                    if (l.url.isBlank() && !isStandardRes) {
                                        missing.add("Missing S${s.seasonNumber}E${ep.episodeNumber} URL: ${l.name.ifBlank { "Link" }}")
                                    }
                                }
                                if (!has720p && !has720pHevc) missing.add("Missing S${s.seasonNumber}E${ep.episodeNumber} 720p")
                                if (seasonHas1080 && !has1080p) missing.add("Missing S${s.seasonNumber}E${ep.episodeNumber} 1080p")
                            }
                        }
                    }

                    if (zips.isNotEmpty()) {
                        val has480 = zips.any { isStandardNonHevc(it, "480p") }
                        val has720 = zips.any { isStandardNonHevc(it, "720p") }
                        val has1080 = zips.any { isStandardNonHevc(it, "1080p") }
                        zips.forEach { l ->
                            val isStd = listOf("480p", "720p", "1080p").any { res ->
                                l.name.contains(res, ignoreCase = true) && !l.name.uppercase(Locale.US).contains("HEVC")
                            }
                            if (l.url.isBlank() && !isStd) {
                                missing.add("Missing S${s.seasonNumber} Zip URL: ${l.name.ifBlank { "Link" }}")
                            }
                        }
                        if (!has480) missing.add("Missing S${s.seasonNumber} Zip 480p")
                        if (!has720) missing.add("Missing S${s.seasonNumber} Zip 720p")
                        if (!has1080) missing.add("Missing S${s.seasonNumber} Zip 1080p")
                    }

                    if (mkvs.isNotEmpty()) {
                        val has480 = mkvs.any { it.name.contains("480p", ignoreCase = true) && it.url.isNotBlank() }
                        val has720 = mkvs.any { it.name.contains("720p", ignoreCase = true) && it.url.isNotBlank() }
                        val has1080 = mkvs.any { it.name.contains("1080p", ignoreCase = true) && it.url.isNotBlank() }
                        mkvs.forEach { l ->
                            val isStd = listOf("480p", "720p", "1080p").any { res -> l.name.contains(res, ignoreCase = true) }
                            if (l.url.isBlank() && !isStd) {
                                missing.add("Missing S${s.seasonNumber} MKV URL: ${l.name.ifBlank { "Link" }}")
                            }
                        }
                        if (!has480) missing.add("Missing S${s.seasonNumber} MKV 480p")
                        if (!has720) missing.add("Missing S${s.seasonNumber} MKV 720p")
                        if (!has1080) missing.add("Missing S${s.seasonNumber} MKV 1080p")
                    }
                }
            }
        }
        return missing
    }

    fun getMetadataMissingLabels(item: ContentItem): List<String> {
        val list = mutableListOf<String>()
        if (item.title.isBlank()) list.add("Title")
        if (item.secondTitle.isNullOrBlank()) list.add("2nd Title")
        if (item.backdropUrl.isNullOrBlank()) list.add("Backdrop")
        if (item.description.isBlank()) list.add("Description")
        if (item.trailerUrl.isBlank() && item.trailers.isEmpty()) list.add("Trailer")
        if (item.cast.isEmpty()) list.add("Cast")
        if (item.imdbLink.isNullOrBlank()) list.add("IMDb Link")
        if (item.imdbRating.isNullOrBlank()) list.add("Rating")
        if (item.releaseDate.isNullOrBlank()) list.add("Release Date")
        if (item.runtime.isNullOrBlank()) list.add("Runtime")
        if (item.country.isNullOrBlank()) list.add("Country")
        if (item.ottPlatform.isNullOrBlank()) list.add("OTT")
        if (!item.subtitles) list.add("Subtitles")
        return list
    }

    fun matchesMissingFilter(
        item: ContentItem,
        filter: String,
        thisOneOnly: Boolean = false
    ): Boolean {
        if (filter == "none") return true
        val labels = getMissingLabels(item)
        if (filter == "complete") return labels.isEmpty()
        if (filter == "disabled") return item.status == "draft"
        if (filter == "missing") return labels.isNotEmpty()
        if (labels.isEmpty()) return false

        val searchTagLower = filter.lowercase(Locale.US)
        val expectedLabel = when (searchTagLower) {
            "480p" -> "missing 480p"
            "720p" -> "missing 720p"
            "1080p" -> "missing 1080p"
            "genre" -> "missing genre"
            "language" -> "missing language"
            "quality" -> "missing print quality"
            "poster" -> "missing poster"
            "year" -> "missing year"
            else -> "missing $searchTagLower"
        }
        return if (thisOneOnly) {
            labels.all { it.equals(expectedLabel, ignoreCase = true) }
        } else {
            labels.any { it.lowercase(Locale.US).contains(searchTagLower) }
        }
    }

    fun extractAllUrlsForLinkChecker(item: ContentItem, selectedSeasons: Set<Int>? = null): String {
        val urls = mutableListOf<String>()
        if (item.type == "movie") {
            item.movieLinks.forEach { if (it.url.isNotBlank()) urls.add(it.url) }
        } else {
            item.seasons.forEach { s ->
                if (selectedSeasons != null && !selectedSeasons.contains(s.seasonNumber)) return@forEach
                s.zipLinks.forEach { if (it.url.isNotBlank()) urls.add(it.url) }
                s.mkvLinks.forEach { if (it.url.isNotBlank()) urls.add(it.url) }
                s.episodes.forEach { ep -> ep.links.forEach { if (it.url.isNotBlank()) urls.add(it.url) } }
            }
            item.fullSeasonZip.forEach { if (it.url.isNotBlank()) urls.add(it.url) }
            item.fullSeasonMkv.forEach { if (it.url.isNotBlank()) urls.add(it.url) }
        }
        if (item.trailerUrl.isNotBlank()) urls.add(item.trailerUrl)
        item.trailers.forEach { if (it.url.isNotBlank()) urls.add(it.url) }

        return urls.asSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .filterNot {
                val low = it.lowercase(Locale.US)
                low.contains("youtube.com") || low.contains("youtu.be")
            }
            .distinct()
            .joinToString("\n")
    }

    fun sortAndGroupContentList(
        items: List<ContentItem>,
        sortMode: String,
        showDuplicates: Boolean,
        searchQuery: String
    ): List<ContentItem> {
        val result = if (searchQuery.isNotBlank() && (sortMode == "default" || sortMode == "reverse" || sortMode == "newest")) {
            items
        } else {
            items.sortedWith { a, b ->
                when (sortMode) {
                    "reverse" -> {
                        val cmp = a.order.compareTo(b.order)
                        if (cmp != 0) cmp else (parseIsoMillis(a.createdAt) ?: 0L).compareTo(parseIsoMillis(b.createdAt) ?: 0L)
                    }
                    "newest" -> (parseIsoMillis(b.createdAt) ?: 0L).compareTo(parseIsoMillis(a.createdAt) ?: 0L)
                    "oldest" -> (parseIsoMillis(a.createdAt) ?: 0L).compareTo(parseIsoMillis(b.createdAt) ?: 0L)
                    else -> {
                        val cmp = b.order.compareTo(a.order)
                        if (cmp != 0) cmp else (parseIsoMillis(b.createdAt) ?: 0L).compareTo(parseIsoMillis(a.createdAt) ?: 0L)
                    }
                }
            }
        }
        if (!showDuplicates) return result

        val groupsMap = LinkedHashMap<String, MutableList<ContentItem>>()
        result.forEach { c ->
            groupsMap.getOrPut(getDuplicateKey(c)) { mutableListOf() }.add(c)
        }
        val groups = groupsMap.values.map { group ->
            group.sortedByDescending { parseIsoMillis(it.createdAt) ?: 0L }
        }.sortedByDescending { group ->
            group.firstOrNull()?.let { parseIsoMillis(it.createdAt) ?: 0L } ?: 0L
        }
        return groups.flatten()
    }

    private fun linkPriorityScore(link: LinkDef): Int {
        val lowerName = link.name.lowercase(Locale.US)
        val lowerUrl = link.url.lowercase(Locale.US)
        return when {
            lowerName.contains("pixeldrain") || isPixeldrainUrl(lowerUrl) -> 1
            lowerName.contains("fsl") || lowerUrl.contains("fsl") || lowerName.contains("server 2") || lowerName.contains("server2") -> 2
            else -> 3
        }
    }

    fun getCountryDemonym(countryStr: String?): String {
        val c = countryStr.orEmpty().lowercase(Locale.US).trim()
        if (c.isBlank()) return ""
        return when {
            c.contains("united states") || c == "us" || c == "usa" -> "American"
            c.contains("korea") || c == "kr" || c == "south korea" -> "Korean"
            c.contains("united kingdom") || c == "uk" || c == "great britain" -> "British"
            c.contains("japan") || c == "jp" -> "Japanese"
            c.contains("china") || c == "cn" -> "Chinese"
            c.contains("france") || c == "fr" -> "French"
            c.contains("germany") || c == "de" -> "German"
            c.contains("spain") || c == "es" -> "Spanish"
            c.contains("italy") || c == "it" -> "Italian"
            c.contains("canada") || c == "ca" -> "Canadian"
            c.contains("australia") || c == "au" -> "Australian"
            c.contains("turkey") || c == "tr" -> "Turkish"
            c.contains("thailand") || c == "th" -> "Thai"
            c.contains("mexico") || c == "mx" -> "Mexican"
            c.contains("brazil") || c == "br" -> "Brazilian"
            c.contains("pakistan") || c == "pk" -> "Pakistani"
            else -> c.split(" ").filter { it.isNotBlank() }.joinToString(" ") { w ->
                w.replaceFirstChar { ch -> ch.uppercaseChar() }
            }
        }
    }

    fun formatDateToMonDDYYYY(dateStr: String?): String {
        if (dateStr.isNullOrBlank()) return ""
        val ms = parseIsoMillis(dateStr) ?: return dateStr.trim()
        return (monDdYyyyThreadLocal.get() ?: SimpleDateFormat("MMM dd, yyyy", Locale.US)).format(Date(ms))
    }

    fun formatDateToMonthDDYYYY(dateStr: String?): String {
        if (dateStr.isNullOrBlank()) return ""
        val ms = parseIsoMillis(dateStr) ?: return dateStr.trim()
        return (monthDdYyyyThreadLocal.get() ?: SimpleDateFormat("MMMM dd, yyyy", Locale.US)).format(Date(ms))
    }

    fun formatFormattedWhatsAppNumber(rawPhone: String?): String {
        val raw = rawPhone?.trim().orEmpty()
        if (raw.isBlank()) return "03416286423"
        return when {
            raw.startsWith("+92") -> "0" + raw.substring(3)
            raw.startsWith("+") -> raw.substring(1)
            raw.startsWith("92") -> "0" + raw.substring(2)
            !raw.startsWith("0") -> "0$raw"
            else -> raw
        }
    }

    fun getTinyUrlAliasPrefix(rawPhone: String?): String {
        val digits = rawPhone.orEmpty().filter { it.isDigit() }
        return when {
            digits.length >= 10 && digits.startsWith("923") -> digits.substring(2)
            digits.length >= 11 && digits.startsWith("03") -> digits.substring(1)
            digits.isNotBlank() -> digits
            else -> "3416286423"
        }
    }

    private fun normalizeShareUrl(url: String): String {
        return url.trim()
            .replace("/api/file/", "/u/")
            .replace("/api/list/", "/l/")
    }

    private fun sortShareLinks(links: List<LinkDef>): List<LinkDef> {
        return links.filter { it.url.isNotBlank() && !it.url.lowercase(Locale.US).contains("<html") }
            .sortedWith(
                compareBy<LinkDef> { linkPriorityScore(it) }
                    .thenBy { getSizeInMB(it.size, it.unit) }
            )
    }

    fun formatShareMessage(
        item: ContentItem,
        shortenedLinks: List<Pair<String, String>> = emptyList(),
        qualityName: String? = null,
        languageNames: List<String> = emptyList(),
        genreNames: List<String> = emptyList(),
        seasonNumber: Int? = null,
        whatsappMode: Boolean = false,
        selectedSeasonNumbers: Set<Int> = emptySet(),
        shortenedUrlMap: Map<String, String> = emptyMap(),
        headerText: String = "MovizNow",
        supportNumber: String = "3416286423"
    ): String {
        val sb = StringBuilder()
        val effectiveSeasons = when {
            selectedSeasonNumbers.isNotEmpty() -> selectedSeasonNumbers
            seasonNumber != null -> setOf(seasonNumber)
            else -> item.seasons.map { it.seasonNumber }.toSet()
        }
        val resolveUrl: (String, String?) -> String = { raw, tiny ->
            val picked = tiny?.takeIf { it.isNotBlank() && !it.lowercase(Locale.US).contains("<html") }
                ?: shortenedUrlMap[raw]
                ?: raw
            normalizeShareUrl(picked)
        }
        val displaySecondTitle = if (!item.secondTitle.isNullOrBlank() &&
            !item.secondTitle.equals(item.title, ignoreCase = true) &&
            isRomanized(item.secondTitle)
        ) " – ${item.secondTitle}" else ""

        if (whatsappMode) {
            val countryRaw = item.country.orEmpty().uppercase(Locale.US)
            val origin = when {
                countryRaw.contains("INDIA") || countryRaw == "IN" -> when {
                    languageNames.size >= 2 -> languageNames[1]
                    languageNames.size == 1 -> languageNames[0]
                    else -> "Indian"
                }
                countryRaw.isNotBlank() -> getCountryDemonym(item.country)
                else -> ""
            }
            val typeStr = if (item.type == "movie") {
                "Movie"
            } else if (effectiveSeasons.isNotEmpty()) {
                val sorted = effectiveSeasons.sorted()
                when (sorted.size) {
                    1 -> "Season ${sorted[0]}"
                    2 -> "Season ${sorted[0]},${sorted[1]}"
                    else -> "Season ${sorted.first()}-${sorted.last()}"
                }
            } else {
                "Series"
            }
            val partsStr = listOf(origin, genreNames.joinToString(", "), typeStr)
                .filter { it.isNotBlank() }
                .joinToString(" ")
            sb.append("*${item.title}$displaySecondTitle ${if (item.year > 0) item.year else ""}".trim())
            sb.append("*\n$partsStr")

            if (item.type == "movie") {
                val sortedLinks = sortShareLinks(item.movieLinks)
                if (sortedLinks.isNotEmpty()) {
                    sb.append("\n\n📥 *Download Links:*\n")
                    sortedLinks.forEach { l ->
                        val finalUrl = resolveUrl(l.url, l.tinyUrl)
                        if (finalUrl.isNotBlank()) {
                            sb.append("▪️ ${l.name} (${l.size}${l.unit})\n$finalUrl\n")
                        }
                    }
                } else if (shortenedLinks.isNotEmpty()) {
                    sb.append("\n\n📥 *Download Links:*\n")
                    shortenedLinks.forEach { (label, url) ->
                        sb.append("▪️ $label\n${resolveUrl(url, null)}\n")
                    }
                }
            }
        } else {
            val yearSuffix = if (item.year > 0) " (${item.year})" else ""
            sb.append("🎬 *${item.title}$displaySecondTitle$yearSuffix*\n\n")
            if (genreNames.isNotEmpty()) sb.append("🎭 Genres: ${genreNames.joinToString(", ")}\n")
            if (languageNames.isNotEmpty()) sb.append("🗣️ Languages: ${languageNames.joinToString(", ")}\n")
            if (!qualityName.isNullOrBlank()) sb.append("🖨️ Print Quality: $qualityName\n")
            if (!item.runtime.isNullOrBlank()) sb.append("⏱️ Runtime: ${item.runtime}\n")
            if (!item.releaseDate.isNullOrBlank()) sb.append("📅 Release: ${formatDateToMonthDDYYYY(item.releaseDate)}\n")
            if (item.subtitles) sb.append("📝 Subtitles: Available\n")
            if (!item.sampleUrl.isNullOrBlank()) {
                val sUrl = resolveUrl(item.sampleUrl, null)
                sb.append("📽️ Sample: $sUrl\n")
            }
            sb.append("\n")

            if (item.type == "movie") {
                val sortedLinks = sortShareLinks(item.movieLinks)
                val zipLinks = sortedLinks.filter { it.name.contains("zip", ignoreCase = true) }
                val mkvLinks = sortedLinks.filter { it.name.contains("mkv", ignoreCase = true) }
                val otherLinks = sortedLinks.filter {
                    !it.name.contains("zip", ignoreCase = true) && !it.name.contains("mkv", ignoreCase = true)
                }
                if (zipLinks.isNotEmpty() || mkvLinks.isNotEmpty() || otherLinks.isNotEmpty()) {
                    sb.append("📥 *Download Links:*\n")
                } else if (shortenedLinks.isNotEmpty()) {
                    sb.append("📥 *Download Links:*\n")
                    shortenedLinks.forEach { (label, url) ->
                        sb.append("▪️ $label\n${resolveUrl(url, null)}\n")
                    }
                }
                if (zipLinks.isNotEmpty()) {
                    sb.append("\n📦 *ZIP Files:*\n")
                    zipLinks.forEach { l ->
                        val finalUrl = resolveUrl(l.url, l.tinyUrl)
                        sb.append("▪️ ${l.name} (${l.size}${l.unit})\n$finalUrl\n")
                    }
                }
                if (mkvLinks.isNotEmpty()) {
                    sb.append("\n🎞️ *MKV Files:*\n")
                    mkvLinks.forEach { l ->
                        val finalUrl = resolveUrl(l.url, l.tinyUrl)
                        sb.append("▪️ ${l.name} (${l.size}${l.unit})\n$finalUrl\n")
                    }
                }
                if (otherLinks.isNotEmpty()) {
                    if (zipLinks.isNotEmpty() || mkvLinks.isNotEmpty()) sb.append("\n📄 *Other Files:*\n")
                    otherLinks.forEach { l ->
                        val finalUrl = resolveUrl(l.url, l.tinyUrl)
                        sb.append("▪️ ${l.name} (${l.size}${l.unit})\n$finalUrl\n")
                    }
                }
            }
        }

        if (item.type == "series" && item.seasons.isNotEmpty()) {
            val seasonsToShare = item.seasons
                .filter { effectiveSeasons.isEmpty() || effectiveSeasons.contains(it.seasonNumber) }
                .sortedBy { it.seasonNumber }

            seasonsToShare.forEachIndexed { seasonIdx, season ->
                val prefixNl = if (whatsappMode) "\n\n" else if (seasonIdx > 0) "\n" else ""
                val seasonYearStr = season.year?.let { " ($it)" } ?: if (item.year > 0) " (${item.year})" else ""
                sb.append("${prefixNl}📺 *Season ${season.seasonNumber}$seasonYearStr*\n")

                val sortedZips = sortShareLinks(season.zipLinks)
                val sortedMkvs = sortShareLinks(season.mkvLinks)
                if (sortedZips.isNotEmpty()) {
                    sb.append("📦 *Full Season ZIP:*\n")
                    sortedZips.forEach { l ->
                        val finalUrl = resolveUrl(l.url, l.tinyUrl)
                        sb.append("  ▪️ ${l.name} (${l.size}${l.unit})\n  $finalUrl\n")
                    }
                }
                if (sortedMkvs.isNotEmpty()) {
                    sb.append("\n🎞️ *Full Season MKV:*\n")
                    sortedMkvs.forEach { l ->
                        val finalUrl = resolveUrl(l.url, l.tinyUrl)
                        sb.append("  ▪️ ${l.name} (${l.size}${l.unit})\n  $finalUrl\n")
                    }
                }

                if (season.episodes.isNotEmpty()) {
                    val epsSorted = season.episodes.sortedBy { it.episodeNumber }
                    val validAirDates = epsSorted.map { it.airDate.trim() }.filter { it.isNotEmpty() }.distinct()
                    val areAirDatesDifferent = validAirDates.size > 1

                    val availableEpisodes = epsSorted.filter { ep ->
                        !ep.isUpcoming && ep.links.any { l -> l.url.isNotBlank() }
                    }
                    val allEpLinks = availableEpisodes.flatMap { ep -> ep.links.filter { it.url.isNotBlank() } }
                    val uniqueQualities = allEpLinks.map { it.name.trim() }.filter { it.isNotEmpty() }.distinct()
                    val hasUniformQuality = uniqueQualities.size == 1 &&
                        availableEpisodes.isNotEmpty() &&
                        availableEpisodes.all { ep -> ep.links.count { it.url.isNotBlank() } == 1 }

                    if (availableEpisodes.isNotEmpty()) {
                        if (hasUniformQuality) {
                            sb.append("\n🎬 *Episodes (${uniqueQualities[0]}):*\n")
                            availableEpisodes.forEach { ep ->
                                val l = ep.links.first { it.url.isNotBlank() }
                                val airDateStr = formatDateToMonDDYYYY(ep.airDate)
                                val datePart = if (areAirDatesDifferent && airDateStr.isNotBlank()) " [$airDateStr]" else ""
                                val durPart = if (ep.duration.isNotBlank()) " (${ep.duration})" else ""
                                val finalUrl = resolveUrl(l.url, l.tinyUrl)
                                sb.append("E${ep.episodeNumber}: ${ep.title}$durPart$datePart (${l.size}${l.unit})\n$finalUrl\n")
                            }
                        } else {
                            sb.append("\n🎬 *Episodes:*\n")
                            availableEpisodes.forEach { ep ->
                                val airDateStr = formatDateToMonDDYYYY(ep.airDate)
                                val datePart = if (areAirDatesDifferent && airDateStr.isNotBlank()) " [$airDateStr]" else ""
                                val durPart = if (ep.duration.isNotBlank()) " (${ep.duration})" else ""
                                sb.append("E${ep.episodeNumber}: ${ep.title}$durPart$datePart\n")
                                sortShareLinks(ep.links).forEach { l ->
                                    val finalUrl = resolveUrl(l.url, l.tinyUrl)
                                    sb.append("- ${l.name} (${l.size}${l.unit})\n$finalUrl\n")
                                }
                            }
                        }
                    }

                    val upcomingEpisodes = epsSorted.filter { ep ->
                        ep.isUpcoming || ep.links.none { it.url.isNotBlank() }
                    }
                    if (upcomingEpisodes.isNotEmpty()) {
                        sb.append("\n🗓️ *Upcoming Schedule:*\n")
                        upcomingEpisodes.forEach { ep ->
                            val airDateStr = formatDateToMonDDYYYY(ep.airDate)
                            val durStr = if (ep.duration.isNotBlank()) " (${ep.duration})" else ""
                            if (airDateStr.isNotBlank()) {
                                sb.append("▫️ ⏳ E${ep.episodeNumber}: ${ep.title}$durStr — $airDateStr\n")
                            } else {
                                sb.append("▫️ ⏳ E${ep.episodeNumber}: ${ep.title}$durStr — Coming Soon\n")
                            }
                        }
                    }
                }
            }
        }

        val brand = headerText.ifBlank { "MovizNow" }
        val sn = formatFormattedWhatsAppNumber(supportNumber)
        sb.append(if (whatsappMode) "\n\n" else "\n")
        sb.append("🍿 Enjoy watching on $brand!\n")
        if (item.id.isNotBlank()) {
            sb.append("🔗 Watch here: MovizNow.com/${item.id}\n")
        } else {
            sb.append("🔗 Watch here: MovizNow.com\n")
        }
        sb.append("📞 WhatsApp: $sn")

        return sb.toString()
            .replace(Regex("https?://(?:www\\.)?moviznow\\.com/([a-zA-Z0-9_-]+)", RegexOption.IGNORE_CASE), "MovizNow.com/$1")
            .trim()
    }

    fun autoFillContentFromText(
        rawText: String,
        current: ContentItem,
        genres: List<Genre> = emptyList(),
        languages: List<Language> = emptyList(),
        qualities: List<Quality> = emptyList()
    ): ContentItem {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return current

        var newTitle = ""
        var newYear: Int? = null
        var newType = current.type
        var newDescription = ""
        var newCast: List<String> = emptyList()
        var newImdb = ""
        var newTrailer = ""
        var newSample = ""
        var newPoster = ""
        var newReleaseDate = ""
        var newGenreIds = current.genreIds
        var newLanguageIds = current.languageIds
        var newQualityId = current.qualityId
        val newMovieLinks = mutableListOf<LinkDef>()
        val seasonsList = mutableListOf<Season>()
        var currentSeasonIdx = -1
        var currentEpisodeIdx = -1
        var linkSection: String? = null // movie | zip | mkv | episode

        val noiseMarkers = listOf(
            "\\d{3,4}p", "[0-9]k", "web[-.\\s_]?(dl|rip)", "hd[-.\\s_]?rip",
            "blu[-.\\s_]?ray", "bd[-.\\s_]?rip", "br[-.\\s_]?rip", "v\\d+[-.\\s_]?hdtc",
            "v\\d+", "hq[-.\\s_]?hdtc", "hdtc", "hdcam", "dvdrip", "webrip",
            "lines?", "line", "hevc", "x264", "x265", "dual[-.\\s_]?audio", "hindi", "english"
        )
        val markerRegex = Regex("\\b(${noiseMarkers.joinToString("|")})\\b", RegexOption.IGNORE_CASE)

        fun ensureSeason(num: Int = 1): Int {
            if (currentSeasonIdx >= 0) return currentSeasonIdx
            val existing = seasonsList.indexOfFirst { it.seasonNumber == num }
            if (existing >= 0) {
                currentSeasonIdx = existing
                return existing
            }
            seasonsList.add(Season(id = "s$num", seasonNumber = num, title = "Season $num"))
            currentSeasonIdx = seasonsList.lastIndex
            return currentSeasonIdx
        }

        lines.forEach { trimmed ->
            val lower = trimmed.lowercase(Locale.US)
            if (newTitle.isBlank()) {
                val tyMatch = Regex("""🎬?\s*\*?([^(]+)\s*\((\d{4})\)\*?""").find(trimmed)
                    ?: Regex("""🎬?\s*\*?([^\d\n]+?)\s+(\d{4})\*?""").find(trimmed)
                if (tyMatch != null && !lower.startsWith("http")) {
                    var candidate = tyMatch.groupValues[1].replace(Regex("[🎬*]"), "").trim()
                    newYear = tyMatch.groupValues[2].toIntOrNull()
                    val mMatch = markerRegex.find(candidate)
                    if (mMatch != null && mMatch.range.first > 0) {
                        candidate = candidate.substring(0, mMatch.range.first).trim()
                    }
                    newTitle = candidate.split(Regex("\\s+"))
                        .filter { it.isNotBlank() }
                        .joinToString(" ") { w -> w.lowercase(Locale.US).replaceFirstChar { it.uppercaseChar() } }
                }
            }

            if (lower.contains("type: movie")) newType = "movie"
            if (lower.contains("type: series")) newType = "series"

            if (trimmed.contains("🎭 Genres:") || lower.startsWith("genres:")) {
                val raw = trimmed.substringAfter(":").split(",").map { it.trim() }.filter { it.isNotBlank() }
                val matched = raw.mapNotNull { findMatchingGenreId(it, genres) }.distinct()
                if (matched.isNotEmpty()) newGenreIds = matched
            }
            if (trimmed.contains("🗣️ Languages:") || lower.startsWith("languages:")) {
                val raw = trimmed.substringAfter(":").split(",").map { it.trim() }.filter { it.isNotBlank() }
                val matched = raw.mapNotNull { findMatchingLanguageId(it, languages) }.distinct()
                if (matched.isNotEmpty()) newLanguageIds = matched
            }
            if (trimmed.contains("📺 Quality:") || lower.startsWith("quality:") || lower.startsWith("print quality:")) {
                val qName = trimmed.substringAfter(":").trim()
                val matched = findMatchingQualityId(qName, qualities)
                if (!matched.isNullOrBlank()) newQualityId = matched
            }
            if (trimmed.contains("IMDb:", ignoreCase = true)) {
                Regex("""https?://[^\s]+""").find(trimmed)?.value?.let { newImdb = it }
            }
            if (trimmed.contains("Trailer:", ignoreCase = true)) {
                Regex("""https?://[^\s]+""").find(trimmed)?.value?.let { newTrailer = it }
            }
            if (trimmed.contains("Sample:", ignoreCase = true)) {
                Regex("""https?://[^\s]+""").find(trimmed)?.value?.let { newSample = it }
            }
            if (trimmed.contains("Poster:", ignoreCase = true)) {
                Regex("""https?://[^\s]+""").find(trimmed)?.value?.let { newPoster = it }
            }
            if (trimmed.contains("📅 Release:") || trimmed.contains("Release Date:", ignoreCase = true)) {
                newReleaseDate = trimmed.substringAfter(":").trim()
            }
            if (trimmed.contains("👥 Cast:") || lower.startsWith("cast:")) {
                val rawCast = trimmed.substringAfter(":").split(",").map { it.trim() }.filter { it.isNotBlank() }
                if (rawCast.isNotEmpty()) newCast = rawCast
            }
            if (trimmed.contains("📝 Description:") || lower.startsWith("description:")) {
                newDescription = trimmed.substringAfter(":").trim()
            }

            if (Regex("download links", RegexOption.IGNORE_CASE).containsMatchIn(trimmed) && trimmed.length < 30) {
                if (newType != "series") {
                    linkSection = "movie"
                    newType = "movie"
                } else {
                    linkSection = "mkv"
                }
            }
            if (Regex("full season zip", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)) {
                linkSection = "zip"
                newType = "series"
                ensureSeason(1)
            }
            if (Regex("full season mkv", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)) {
                linkSection = "mkv"
                newType = "series"
                ensureSeason(1)
            }
            if (Regex("episodes?:?", RegexOption.IGNORE_CASE).containsMatchIn(trimmed) && trimmed.length < 24) {
                linkSection = "episode"
                newType = "series"
                ensureSeason(1)
            }

            val seasonMatch = Regex("""📺?\s*\*?Season\s*(\d+)""", RegexOption.IGNORE_CASE).find(trimmed)
            if (seasonMatch != null) {
                newType = "series"
                val sn = seasonMatch.groupValues[1].toIntOrNull() ?: 1
                val existing = seasonsList.indexOfFirst { it.seasonNumber == sn }
                if (existing >= 0) {
                    currentSeasonIdx = existing
                } else {
                    seasonsList.add(Season(id = "s$sn", seasonNumber = sn, title = "Season $sn"))
                    currentSeasonIdx = seasonsList.lastIndex
                }
                currentEpisodeIdx = -1
            }

            val epMatch = Regex("""E(\d+):\s*(.*)""", RegexOption.IGNORE_CASE).find(trimmed)
            if (epMatch != null) {
                newType = "series"
                val sIdx = ensureSeason(1)
                val epNum = epMatch.groupValues[1].toIntOrNull() ?: 1
                val epTitle = epMatch.groupValues[2].trim().ifBlank { "Episode $epNum" }
                val s = seasonsList[sIdx]
                val existingEp = s.episodes.indexOfFirst { it.episodeNumber == epNum }
                if (existingEp >= 0) {
                    currentEpisodeIdx = existingEp
                } else {
                    val updatedEps = s.episodes + Episode(id = "e$epNum", episodeNumber = epNum, title = epTitle)
                    seasonsList[sIdx] = s.copy(episodes = updatedEps)
                    currentEpisodeIdx = updatedEps.lastIndex
                }
                linkSection = "episode"
            }

            if (lower.startsWith("imdb:") || lower.startsWith("trailer:") || lower.startsWith("sample:") || lower.startsWith("poster:")) {
                return@forEach
            }

            val urlMatch = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE).find(trimmed)
            if (urlMatch != null) {
                if (linkSection == null) {
                    linkSection = if (newType == "series") "mkv" else "movie"
                }
                var url = urlMatch.value.trimEnd('.', ',', ';', ')')
                    .replace("/api/file/", "/u/")
                    .replace("/api/list/", "/l/")
                if (url.lowercase(Locale.US).contains("<html")) return@forEach
                url = normalizeHubcloudDomain(url)

                val sizeMatch = Regex("""([\d.]+)\s*(MB|GB)""", RegexOption.IGNORE_CASE).find(trimmed)
                val sizeVal = sizeMatch?.groupValues?.getOrNull(1).orEmpty()
                val unitVal = sizeMatch?.groupValues?.getOrNull(2)?.uppercase(Locale.US) ?: "MB"

                val cutoff = sizeMatch?.range?.first ?: urlMatch.range.first
                var lName = trimmed.substring(0, cutoff)
                    .replace(Regex("^[▪️\\-*•\\s▶]+"), "")
                    .replace(Regex("[\\[\\]():]"), "")
                    .replace(Regex("[\\-*\\s]+$"), "")
                    .trim()
                if (lName.isBlank() || lName.equals("download", true) || lName.equals("link", true)) {
                    val cnt = when (linkSection) {
                        "movie" -> newMovieLinks.size + 1
                        "zip" -> (seasonsList.getOrNull(currentSeasonIdx)?.zipLinks?.size ?: 0) + 1
                        "mkv" -> (seasonsList.getOrNull(currentSeasonIdx)?.mkvLinks?.size ?: 0) + 1
                        else -> (seasonsList.getOrNull(currentSeasonIdx)?.episodes?.getOrNull(currentEpisodeIdx)?.links?.size ?: 0) + 1
                    }
                    lName = "Link $cnt"
                }

                val linkObj = LinkDef(
                    id = "af_${System.currentTimeMillis()}_${newMovieLinks.size}_${seasonsList.size}",
                    name = lName,
                    url = url,
                    size = sizeVal,
                    unit = unitVal,
                    isFullSeasonZip = linkSection == "zip",
                    isFullSeasonMkv = linkSection == "mkv"
                )

                when (linkSection) {
                    "movie" -> if (newMovieLinks.none { it.url == url }) newMovieLinks.add(linkObj)
                    "zip" -> if (currentSeasonIdx >= 0) {
                        val s = seasonsList[currentSeasonIdx]
                        if (s.zipLinks.none { it.url == url }) {
                            seasonsList[currentSeasonIdx] = s.copy(zipLinks = s.zipLinks + linkObj)
                        }
                    }
                    "mkv" -> if (currentSeasonIdx >= 0) {
                        val s = seasonsList[currentSeasonIdx]
                        if (s.mkvLinks.none { it.url == url }) {
                            seasonsList[currentSeasonIdx] = s.copy(mkvLinks = s.mkvLinks + linkObj, isFullSeasonMkv = true)
                        }
                    }
                    "episode" -> if (currentSeasonIdx >= 0 && currentEpisodeIdx >= 0) {
                        val s = seasonsList[currentSeasonIdx]
                        val eps = s.episodes.toMutableList()
                        val ep = eps[currentEpisodeIdx]
                        if (ep.links.none { it.url == url }) {
                            eps[currentEpisodeIdx] = ep.copy(links = ep.links + linkObj, isUpcoming = false)
                            seasonsList[currentSeasonIdx] = s.copy(episodes = eps)
                        }
                    }
                }
            }
        }

        val combinedMovieLinks = if (newMovieLinks.isNotEmpty() && newType == "movie") {
            (current.movieLinks + newMovieLinks).distinctBy { normalizeUrl(it.url) }
        } else current.movieLinks

        val combinedSeasons = if (seasonsList.isNotEmpty() && newType == "series") {
            seasonsList.sortedBy { it.seasonNumber }
        } else current.seasons

        return current.copy(
            type = newType,
            title = if (newTitle.isNotBlank()) newTitle else current.title,
            year = newYear ?: current.year,
            description = if (newDescription.isNotBlank()) newDescription else current.description,
            cast = if (newCast.isNotEmpty()) newCast else current.cast,
            imdbLink = if (newImdb.isNotBlank()) newImdb else current.imdbLink,
            trailerUrl = if (newTrailer.isNotBlank()) newTrailer else current.trailerUrl,
            sampleUrl = if (newSample.isNotBlank()) newSample else current.sampleUrl,
            posterUrl = if (newPoster.isNotBlank()) newPoster else current.posterUrl,
            releaseDate = if (newReleaseDate.isNotBlank()) newReleaseDate else current.releaseDate,
            genreIds = newGenreIds,
            languageIds = newLanguageIds,
            qualityId = newQualityId,
            movieLinks = combinedMovieLinks,
            seasons = combinedSeasons
        )
    }

    fun isEpisodeRangeText(text: String): Boolean {
        return LinkCheckerUtils.isEpisodeRange(text)
    }

    fun mergeLinksIntoContent(
        current: ContentItem,
        newLinks: List<LinkDef>,
        seasonOverride: Int? = null,
        forcedType: String? = null
    ): ContentItem {
        val activeType = forcedType ?: current.type
        var nextSampleUrl = current.sampleUrl

        if (activeType == "movie") {
            val cur = current.movieLinks.toMutableList()
            newLinks.forEach { nl ->
                if (nl.isSample && nl.url.isNotBlank()) {
                    nextSampleUrl = nl.url
                    return@forEach
                }
                if (nl.url.isNotBlank() && cur.any { normalizeUrl(it.url) == normalizeUrl(nl.url) }) {
                    return@forEach
                }
                val sameNameIdx = cur.indexOfFirst { it.name.equals(nl.name, ignoreCase = true) }
                if (sameNameIdx >= 0) cur[sameNameIdx] = nl else cur.add(nl)
            }
            cur.sortBy { getSizeInMB(it.size, it.unit) }
            return current.copy(type = "movie", sampleUrl = nextSampleUrl, movieLinks = cur)
        } else {
            val updatedSeasons = current.seasons.toMutableList()
            newLinks.forEach { rawLink ->
                var link = rawLink
                if (link.isSample && link.url.isNotBlank()) {
                    nextSampleUrl = link.url
                    return@forEach
                }
                val isZip = link.isFullSeasonZip || (!link.isFullSeasonMkv && link.url.lowercase(Locale.US).contains(".zip"))
                val scanText = "${link.name} ${link.url}"
                val isMkvFull = link.isFullSeasonMkv || isEpisodeRangeText(scanText) ||
                    Regex("full season|all episodes|complete", RegexOption.IGNORE_CASE).containsMatchIn(scanText)
                val targetSeason = link.season ?: seasonOverride ?: 1
                var targetEpisode: Int? = null
                if (!isZip && !isMkvFull) {
                    targetEpisode = link.episode ?: Regex("""(?:E|Ep|Episode\s*)0?(\d+)""", RegexOption.IGNORE_CASE)
                        .find(scanText)?.groupValues?.getOrNull(1)?.toIntOrNull()
                }
                link = if (targetEpisode != null) {
                    link.copy(season = targetSeason, episode = targetEpisode, isFullSeasonMkv = false, isFullSeasonZip = false)
                } else {
                    link.copy(season = targetSeason, isFullSeasonZip = isZip, isFullSeasonMkv = !isZip && isMkvFull)
                }

                var sIdx = updatedSeasons.indexOfFirst { it.seasonNumber == targetSeason }
                if (sIdx == -1) {
                    updatedSeasons.add(Season(id = "s$targetSeason", seasonNumber = targetSeason, title = "Season $targetSeason"))
                    updatedSeasons.sortBy { it.seasonNumber }
                    sIdx = updatedSeasons.indexOfFirst { it.seasonNumber == targetSeason }
                }
                val seasonObj = updatedSeasons[sIdx]

                if (targetEpisode == null || link.isFullSeasonMkv || link.isFullSeasonZip) {
                    val targetList = (if (isZip) seasonObj.zipLinks else seasonObj.mkvLinks).toMutableList()
                    if (link.url.isNotBlank() && targetList.any { normalizeUrl(it.url) == normalizeUrl(link.url) }) {
                        return@forEach
                    }
                    val existingIdx = targetList.indexOfFirst { l ->
                        l.name.equals(link.name, ignoreCase = true) ||
                            (!isZip && link.name.endsWith(" HEVC", ignoreCase = true) &&
                                l.name.equals(link.name.removeSuffix(" HEVC").removeSuffix(" hevc").trim(), ignoreCase = true))
                    }
                    if (existingIdx >= 0) targetList[existingIdx] = link else targetList.add(link)
                    updatedSeasons[sIdx] = if (isZip) {
                        seasonObj.copy(zipLinks = targetList, isUpcoming = false)
                    } else {
                        seasonObj.copy(mkvLinks = targetList, isFullSeasonMkv = true, isUpcoming = false)
                    }
                } else {
                    val epsList = seasonObj.episodes.toMutableList()
                    var epIdx = epsList.indexOfFirst { it.episodeNumber == targetEpisode }
                    if (epIdx == -1) {
                        epsList.add(Episode(id = "e$targetEpisode", episodeNumber = targetEpisode, title = "Episode $targetEpisode"))
                        epsList.sortBy { it.episodeNumber }
                        epIdx = epsList.indexOfFirst { it.episodeNumber == targetEpisode }
                    }
                    val epObj = epsList[epIdx]
                    val targetList = epObj.links.toMutableList()
                    if (link.url.isNotBlank() && targetList.any { normalizeUrl(it.url) == normalizeUrl(link.url) }) {
                        return@forEach
                    }
                    val existingIdx = targetList.indexOfFirst { it.name.equals(link.name, ignoreCase = true) }
                    if (existingIdx >= 0) targetList[existingIdx] = link else targetList.add(link)
                    epsList[epIdx] = epObj.copy(links = targetList, isUpcoming = false)
                    updatedSeasons[sIdx] = seasonObj.copy(episodes = epsList, isUpcoming = false)
                }
            }

            val sortedSeasons = updatedSeasons.sortedBy { it.seasonNumber }.map { s ->
                s.copy(
                    zipLinks = s.zipLinks.sortedBy { getSizeInMB(it.size, it.unit) },
                    mkvLinks = s.mkvLinks.sortedBy { getSizeInMB(it.size, it.unit) },
                    episodes = s.episodes.sortedBy { it.episodeNumber }.map { ep ->
                        ep.copy(links = ep.links.sortedBy { getSizeInMB(it.size, it.unit) })
                    }
                )
            }
            return current.copy(type = "series", sampleUrl = nextSampleUrl, seasons = sortedSeasons)
        }
    }

    // ==================== CHUNK SERIALIZATION & EXPANSION ====================

    private fun parseLinkList(raw: Any?): List<LinkDef> {
        val result = mutableListOf<LinkDef>()
        when (raw) {
            is List<*> -> {
                raw.forEachIndexed { idx, item ->
                    val map = item as? Map<*, *> ?: return@forEachIndexed
                    val url = (map["ur"] ?: map["url"])?.toString().orEmpty()
                    if (url.isNotBlank()) {
                        result.add(
                            LinkDef(
                                id = map["id"]?.toString()?.takeIf { it.isNotBlank() } ?: "lnk_${idx}_${UUID.randomUUID().toString().take(5)}",
                                name = (map["nm"] ?: map["name"])?.toString().orEmpty(),
                                url = url,
                                size = (map["sz"] ?: map["size"])?.toString().orEmpty(),
                                unit = (map["un"] ?: map["unit"])?.toString()?.ifBlank { "MB" } ?: "MB",
                                tinyUrl = map["tinyUrl"]?.toString()?.takeIf { it.isNotBlank() },
                                season = (map["season"] as? Number)?.toInt(),
                                episode = (map["episode"] as? Number)?.toInt(),
                                isFullSeasonMkv = map["isFullSeasonMKV"] == true,
                                isFullSeasonZip = map["isFullSeasonZIP"] == true,
                                isSample = map["isSample"] == true
                            )
                        )
                    }
                }
            }
            is String -> {
                if (raw.isNotBlank() && raw.trim().startsWith("[")) {
                    try {
                        val arr = JSONArray(raw)
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val url = obj.optString("ur").ifBlank { obj.optString("url") }
                            if (url.isNotBlank()) {
                                result.add(
                                    LinkDef(
                                        id = obj.optString("id").ifBlank { "lnk_$i" },
                                        name = obj.optString("nm").ifBlank { obj.optString("name") },
                                        url = url,
                                        size = obj.optString("sz").ifBlank { obj.optString("size") },
                                        unit = obj.optString("un").ifBlank { obj.optString("unit").ifBlank { "MB" } },
                                        tinyUrl = obj.optString("tinyUrl").takeIf { it.isNotBlank() },
                                        season = if (obj.has("season")) obj.optInt("season") else null,
                                        episode = if (obj.has("episode")) obj.optInt("episode") else null,
                                        isFullSeasonMkv = obj.optBoolean("isFullSeasonMKV", false),
                                        isFullSeasonZip = obj.optBoolean("isFullSeasonZIP", false),
                                        isSample = obj.optBoolean("isSample", false)
                                    )
                                )
                            }
                        }
                    } catch (_: Exception) {
                    }
                }
            }
        }
        return result
    }

    private fun serializeMinLinks(links: List<LinkDef>): List<Map<String, Any>> {
        return links.filter { it.url.isNotBlank() }.map { l ->
            buildMap {
                put("ur", l.url)
                if (l.name.isNotBlank()) put("nm", l.name)
                if (l.size.isNotBlank()) put("sz", l.size)
                if (l.unit.isNotBlank()) put("un", l.unit)
            }
        }
    }

    private fun parseTrailers(raw: Any?): List<TrailerItem> {
        val out = mutableListOf<TrailerItem>()
        when (raw) {
            is List<*> -> {
                raw.forEachIndexed { idx, item ->
                    val m = item as? Map<*, *> ?: return@forEachIndexed
                    val url = m["url"]?.toString().orEmpty()
                    if (url.isNotBlank()) {
                        out.add(
                            TrailerItem(
                                id = m["id"]?.toString()?.ifBlank { "tr_$idx" } ?: "tr_$idx",
                                title = m["title"]?.toString().orEmpty(),
                                url = url,
                                youtubeTitle = m["youtubeTitle"]?.toString(),
                                seasonNumber = (m["seasonNumber"] as? Number)?.toInt()
                            )
                        )
                    }
                }
            }
            is String -> {
                if (raw.trim().startsWith("[")) {
                    try {
                        val arr = JSONArray(raw)
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val url = obj.optString("url")
                            if (url.isNotBlank()) {
                                out.add(
                                    TrailerItem(
                                        id = obj.optString("id").ifBlank { "tr_$i" },
                                        title = obj.optString("title"),
                                        url = url,
                                        youtubeTitle = obj.optString("youtubeTitle").takeIf { it.isNotBlank() },
                                        seasonNumber = if (obj.has("seasonNumber") && !obj.isNull("seasonNumber")) obj.optInt("seasonNumber") else null
                                    )
                                )
                            }
                        }
                    } catch (_: Exception) {
                    }
                }
            }
        }
        return out
    }

    private fun parseCommaOrList(raw: Any?): List<String> {
        return when (raw) {
            is List<*> -> raw.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotEmpty() } }
            is String -> raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            else -> emptyList()
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun expandContent(id: String, map: Map<String, Any?>, chunkId: String? = null): ContentItem {
        val normalizedChunk = chunkId?.removePrefix("content_chunk_")
        val rawSeasons = map["sea"] ?: map["seasons"]
        val seasons = parseSeasons(rawSeasons)
        val rawType = map["type"]?.toString()
        val resolvedType = when {
            normalizedChunk?.startsWith("movie_") == true -> "movie"
            normalizedChunk?.startsWith("series_") == true -> "series"
            rawType == "series" || rawType == "movie" -> rawType
            seasons.isNotEmpty() -> "series"
            else -> "movie"
        }

        val rawStatus = (map["sta"] ?: map["status"])?.toString() ?: "p"
        val resolvedStatus = when (rawStatus) {
            "p" -> "published"
            "d" -> "draft"
            else -> rawStatus
        }

        val rawSub = map["sub"] ?: map["subtitles"]
        val hasSubtitles = rawSub == true || rawSub?.toString() == "yes" || rawSub?.toString() == "true"

        return ContentItem(
            id = map["id"]?.toString()?.ifBlank { id } ?: id,
            type = resolvedType,
            title = (map["tit"] ?: map["title"])?.toString().orEmpty(),
            secondTitle = map["secondTitle"]?.toString(),
            description = (map["dsc"] ?: map["description"])?.toString().orEmpty(),
            posterUrl = (map["pos"] ?: map["posterUrl"])?.toString().orEmpty(),
            backdropUrl = map["backdropUrl"]?.toString(),
            trailerUrl = (map["trai"] ?: map["trailerUrl"])?.toString().orEmpty(),
            trailerTitle = map["trailerTitle"]?.toString(),
            trailerYoutubeTitle = map["trailerYoutubeTitle"]?.toString(),
            trailerSeasonNumber = (map["trailerSeasonNumber"] as? Number)?.toInt(),
            trailers = parseTrailers(map["trailers"]),
            sampleUrl = map["sampleUrl"]?.toString(),
            imdbLink = (map["imdb"] ?: map["imdbLink"])?.toString(),
            imdbRating = map["imdbRating"]?.toString(),
            genreIds = parseCommaOrList(map["gen"] ?: map["genreIds"]),
            languageIds = parseCommaOrList(map["lan"] ?: map["languageIds"]),
            qualityId = (map["qua"] ?: map["qualityId"])?.toString(),
            cast = parseCommaOrList(map["cst"] ?: map["cast"]),
            year = ((map["yea"] ?: map["year"]) as? Number)?.toInt()
                ?: (map["yea"] ?: map["year"])?.toString()?.toIntOrNull()
                ?: 2027,
            releaseDate = (map["rdte"] ?: map["releaseDate"])?.toString(),
            runtime = (map["run"] ?: map["runtime"])?.toString(),
            country = (map["cnt"] ?: map["country"])?.toString(),
            ottPlatform = (map["ott"] ?: map["ottPlatform"])?.toString(),
            subtitles = hasSubtitles,
            status = resolvedStatus,
            isUpcoming = map["isUpcoming"] == true,
            upcomingDate = map["upcomingDate"]?.toString(),
            order = ((map["ord"] ?: map["order"]) as? Number)?.toInt() ?: 0,
            chunkId = normalizedChunk,
            createdAt = (map["cre"] ?: map["createdAt"])?.toString().orEmpty(),
            updatedAt = (map["upd"] ?: map["updatedAt"])?.toString().orEmpty(),
            addedBy = (map["uid"] ?: map["addedBy"])?.toString(),
            addedByRole = map["addedByRole"]?.toString(),
            addedByName = map["addedByName"]?.toString(),
            movieLinks = parseLinkList(map["lik"] ?: map["movieLinks"]),
            fullSeasonZip = parseLinkList(map["fullSeasonZip"]),
            fullSeasonMkv = parseLinkList(map["fullSeasonMkv"]),
            seasons = seasons
        )
    }

    private fun parseSeasons(raw: Any?): List<Season> {
        val list = mutableListOf<Season>()
        val sourceList: List<Map<String, Any?>> = when (raw) {
            is List<*> -> raw.mapNotNull { it as? Map<String, Any?> }
            is String -> {
                if (raw.trim().startsWith("[")) {
                    try {
                        val arr = JSONArray(raw)
                        (0 until arr.length()).mapNotNull { idx ->
                            arr.optJSONObject(idx)?.toMap()
                        }
                    } catch (_: Exception) {
                        emptyList()
                    }
                } else emptyList()
            }
            else -> emptyList()
        }

        sourceList.forEach { ms ->
            val sn = ((ms["sn"] ?: ms["seasonNumber"]) as? Number)?.toInt()
                ?: (ms["sn"] ?: ms["seasonNumber"])?.toString()?.toIntOrNull()
                ?: 1
            val epsRaw = (ms["eps"] ?: ms["episodes"]) as? List<*>
            val episodes = epsRaw?.mapNotNull { item ->
                val me = item as? Map<*, *> ?: return@mapNotNull null
                val en = ((me["en"] ?: me["episodeNumber"]) as? Number)?.toInt()
                    ?: (me["en"] ?: me["episodeNumber"])?.toString()?.toIntOrNull()
                    ?: 1
                Episode(
                    id = "e$en",
                    episodeNumber = en,
                    title = (me["ti"] ?: me["title"])?.toString().orEmpty(),
                    description = (me["de"] ?: me["description"])?.toString().orEmpty(),
                    duration = (me["du"] ?: me["duration"])?.toString().orEmpty(),
                    links = parseLinkList(me["lks"] ?: me["links"]),
                    isUpcoming = me["isUpcoming"] == true || me["up"] == true,
                    airDate = (me["airDate"] ?: me["ad"])?.toString().orEmpty()
                )
            } ?: emptyList()

            list.add(
                Season(
                    id = "s$sn",
                    seasonNumber = sn,
                    title = (ms["ti"] ?: ms["title"])?.toString().orEmpty(),
                    year = ((ms["yea"] ?: ms["year"]) as? Number)?.toInt(),
                    trailerUrl = (ms["trai"] ?: ms["trailerUrl"])?.toString().orEmpty(),
                    isFullSeasonMkv = ms["fsm"] != null || ms["isFullSeasonMKV"] == true,
                    folderLink = (ms["fl"] ?: ms["folderLink"])?.toString().orEmpty(),
                    zipLinks = parseLinkList(ms["zl"] ?: ms["zipLinks"]),
                    mkvLinks = parseLinkList(ms["ml"] ?: ms["mkvLinks"]),
                    episodes = episodes,
                    isUpcoming = ms["isUpcoming"] == true || ms["up"] == true,
                    airDate = (ms["airDate"] ?: ms["ad"])?.toString().orEmpty()
                )
            )
        }
        return list
    }

    fun computeUnifiedSaveState(
        item: ContentItem,
        existingMaxOrder: Int,
        previousStatus: String? = null
    ): ContentItem {
        val nowIso = getNowUtcIso()
        val nowMs = System.currentTimeMillis()
        val processedSeasons = item.seasons.map { s ->
            val updatedEps = s.episodes.map { ep ->
                val hasValidLink = ep.links.any { it.url.isNotBlank() }
                val epAirMs = parseIsoMillis(ep.airDate)
                val futureAir = epAirMs != null && epAirMs > nowMs
                if (hasValidLink) {
                    ep.copy(isUpcoming = false, airDate = "")
                } else {
                    ep.copy(isUpcoming = ep.isUpcoming || futureAir || ep.links.none { it.url.isNotBlank() })
                }
            }
            val hasFullLinks = s.zipLinks.any { it.url.isNotBlank() } || s.mkvLinks.any { it.url.isNotBlank() }
            val hasEpUpcoming = updatedEps.any { it.isUpcoming }
            val hasValidEpisodes = updatedEps.isNotEmpty() && !hasEpUpcoming
            val seasonAirMs = parseIsoMillis(s.airDate)
            val seasonFuture = seasonAirMs != null && seasonAirMs > nowMs
            val seasonUpcoming = if (hasFullLinks || hasValidEpisodes) false else (s.isUpcoming || seasonFuture || true)
            s.copy(
                episodes = updatedEps,
                isUpcoming = seasonUpcoming,
                airDate = if (!seasonUpcoming) "" else s.airDate
            )
        }

        val computedUpcoming = if (item.type == "movie") {
            item.movieLinks.none { it.url.isNotBlank() }
        } else {
            processedSeasons.isEmpty() || processedSeasons.any { s ->
                s.isUpcoming || s.episodes.any { it.isUpcoming }
            }
        }

        val promotedFromDraft = previousStatus == "draft" && item.status == "published" && item.order <= 0
        val resolvedCreated = if (promotedFromDraft || item.createdAt.isBlank()) nowIso else item.createdAt
        val resolvedOrder = if (item.order <= 0 || promotedFromDraft) existingMaxOrder + 1 else item.order

        return item.copy(
            seasons = processedSeasons,
            isUpcoming = item.isUpcoming || computedUpcoming,
            upcomingDate = if (!(item.isUpcoming || computedUpcoming)) null else item.upcomingDate,
            createdAt = resolvedCreated,
            updatedAt = nowIso,
            order = resolvedOrder
        )
    }

    fun minifyContent(item: ContentItem): Map<String, Any> {
        val out = mutableMapOf<String, Any>()
        out["id"] = item.id
        out["tit"] = item.title
        out["yea"] = item.year
        out["pos"] = item.posterUrl
        if (item.description.isNotBlank()) out["dsc"] = item.description
        out["sta"] = when (item.status) {
            "published" -> "p"
            "draft" -> "d"
            else -> item.status
        }
        out["cre"] = item.createdAt.ifBlank { getNowUtcIso() }
        out["upd"] = getNowUtcIso()
        out["ord"] = item.order

        if (!item.secondTitle.isNullOrBlank()) out["secondTitle"] = item.secondTitle
        if (!item.backdropUrl.isNullOrBlank()) out["backdropUrl"] = item.backdropUrl
        if (item.trailerUrl.isNotBlank()) out["trai"] = item.trailerUrl
        if (!item.trailerTitle.isNullOrBlank()) out["trailerTitle"] = item.trailerTitle
        if (item.trailerSeasonNumber != null) out["trailerSeasonNumber"] = item.trailerSeasonNumber
        if (item.trailers.isNotEmpty()) {
            val arr = JSONArray()
            item.trailers.forEach { tr ->
                if (tr.url.isNotBlank()) {
                    arr.put(JSONObject().apply {
                        put("id", tr.id.ifBlank { "tr_${System.currentTimeMillis()}" })
                        put("title", tr.title)
                        put("url", tr.url)
                        if (!tr.youtubeTitle.isNullOrBlank()) put("youtubeTitle", tr.youtubeTitle)
                        if (tr.seasonNumber != null) put("seasonNumber", tr.seasonNumber)
                    })
                }
            }
            if (arr.length() > 0) out["trailers"] = arr.toString()
        }
        if (!item.sampleUrl.isNullOrBlank()) out["sampleUrl"] = item.sampleUrl
        if (!item.imdbLink.isNullOrBlank()) out["imdb"] = item.imdbLink
        if (!item.imdbRating.isNullOrBlank()) out["imdbRating"] = item.imdbRating
        if (item.genreIds.isNotEmpty()) out["gen"] = item.genreIds.joinToString(",")
        if (item.languageIds.isNotEmpty()) out["lan"] = item.languageIds.joinToString(",")
        if (!item.qualityId.isNullOrBlank()) out["qua"] = item.qualityId
        if (item.cast.isNotEmpty()) out["cst"] = item.cast.joinToString(",")
        if (!item.releaseDate.isNullOrBlank()) out["rdte"] = item.releaseDate
        if (!item.runtime.isNullOrBlank()) out["run"] = item.runtime
        if (!item.country.isNullOrBlank()) out["cnt"] = item.country
        if (!item.ottPlatform.isNullOrBlank()) out["ott"] = item.ottPlatform
        if (item.subtitles) out["sub"] = "yes"
        if (item.isUpcoming) out["isUpcoming"] = true
        if (!item.upcomingDate.isNullOrBlank()) out["upcomingDate"] = item.upcomingDate
        if (!item.addedBy.isNullOrBlank()) out["uid"] = item.addedBy

        if (item.type == "movie" && item.movieLinks.isNotEmpty()) {
            out["lik"] = serializeMinLinks(item.movieLinks)
        }
        if (item.fullSeasonZip.isNotEmpty()) {
            out["fullSeasonZip"] = serializeMinLinks(item.fullSeasonZip)
        }
        if (item.fullSeasonMkv.isNotEmpty()) {
            out["fullSeasonMkv"] = serializeMinLinks(item.fullSeasonMkv)
        }

        if (item.type == "series" && item.seasons.isNotEmpty()) {
            out["sea"] = item.seasons.map { s ->
                buildMap<String, Any> {
                    put("sn", s.seasonNumber)
                    if (s.title.isNotBlank()) put("ti", s.title)
                    s.year?.let { put("yea", it) }
                    if (s.trailerUrl.isNotBlank()) put("trai", s.trailerUrl)
                    if (s.isFullSeasonMkv) put("fsm", 1)
                    if (s.folderLink.isNotBlank()) put("fl", s.folderLink)
                    if (s.isUpcoming) put("isUpcoming", true)
                    if (s.airDate.isNotBlank()) put("airDate", s.airDate)
                    if (s.zipLinks.isNotEmpty()) put("zl", serializeMinLinks(s.zipLinks))
                    if (s.mkvLinks.isNotEmpty()) put("ml", serializeMinLinks(s.mkvLinks))
                    if (s.episodes.isNotEmpty()) {
                        put("eps", s.episodes.map { ep ->
                            buildMap<String, Any> {
                                put("en", ep.episodeNumber)
                                if (ep.title.isNotBlank()) put("ti", ep.title)
                                if (ep.description.isNotBlank()) put("de", ep.description)
                                if (ep.duration.isNotBlank()) put("du", ep.duration)
                                if (ep.isUpcoming) put("isUpcoming", true)
                                if (ep.airDate.isNotBlank()) put("airDate", ep.airDate)
                                if (ep.links.isNotEmpty()) put("lks", serializeMinLinks(ep.links))
                            }
                        })
                    }
                }
            }
        }
        return out
    }

    fun isContentDataEqual(a: ContentItem, b: ContentItem): Boolean {
        val m1 = minifyContent(a).toMutableMap().apply { remove("upd") }
        val m2 = minifyContent(b).toMutableMap().apply { remove("upd") }
        return m1 == m2
    }

    fun urlEncode(value: String): String = URLEncoder.encode(value, "UTF-8")

    fun jsonToMap(obj: JSONObject): Map<String, Any?> = obj.toMap()

    fun mapToJson(map: Map<*, *>): JSONObject {
        val obj = JSONObject()
        map.forEach { (k, v) ->
            val key = k?.toString() ?: return@forEach
            obj.put(key, kotlinToJson(v))
        }
        return obj
    }

    private fun kotlinToJson(v: Any?): Any = when (v) {
        null -> JSONObject.NULL
        is Map<*, *> -> mapToJson(v)
        is List<*> -> JSONArray().apply { v.forEach { put(kotlinToJson(it)) } }
        is com.google.firebase.Timestamp -> isoUtcFormat.format(v.toDate())
        is Date -> isoUtcFormat.format(v)
        else -> v
    }

    private fun JSONObject.toMap(): Map<String, Any?> {
        val map = mutableMapOf<String, Any?>()
        val keys = keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = opt(k)
            map[k] = when (v) {
                is JSONObject -> v.toMap()
                is JSONArray -> (0 until v.length()).map { idx ->
                    val item = v.opt(idx)
                    if (item is JSONObject) item.toMap() else item
                }
                JSONObject.NULL -> null
                else -> v
            }
        }
        return map
    }

    // ==================== COMPACT CLICK HISTORY & REPORTED LINKS HELPERS ====================

    fun parseCompactClickString(rawStr: String): Triple<String, Int, LinkedHashMap<String, Int>>? {
        val trimmed = rawStr.trim()
        if (trimmed.isBlank()) return null
        val match = Regex("""^([^:\s]+):(\d+)(?::(.*))?$""").find(trimmed) ?: return null
        val id = match.groupValues[1].trim().ifBlank { "unknown" }
        val clicks = (match.groupValues[2].toIntOrNull() ?: 1).coerceAtLeast(1)
        val linksStr = match.groupValues[3].trim()
        val links = linkedMapOf<String, Int>()
        if (linksStr.isNotBlank()) {
            linksStr.split(",").forEach { token ->
                val part = token.trim()
                if (part.isBlank()) return@forEach
                val lastColon = part.lastIndexOf(':')
                if (lastColon > 0 && lastColon < part.length - 1) {
                    val linkName = part.substring(0, lastColon).trim()
                    val cnt = part.substring(lastColon + 1).trim().toIntOrNull()
                    if (linkName.isNotBlank() && cnt != null && cnt > 0) {
                        links[linkName] = (links[linkName] ?: 0) + cnt
                    } else {
                        links[part] = (links[part] ?: 0) + 1
                    }
                } else {
                    links[part] = (links[part] ?: 0) + 1
                }
            }
        }
        return Triple(id, clicks, links)
    }

    fun normalizeReportPlatform(raw: String?, fallback: String = "w"): String {
        val norm = raw?.trim()?.lowercase(Locale.US).orEmpty()
        return when (norm) {
            "w", "web" -> "w"
            "a", "android" -> "a"
            else -> if (fallback.equals("a", ignoreCase = true) || fallback.equals("android", ignoreCase = true)) "a" else "w"
        }
    }

    fun parseLinkTagSeriesInfo(linkTag: String): Triple<Int?, Int?, String> {
        val clean = linkTag.trim()
        val match = Regex("""^S(\d+)(?:E(\d+))?(?:\s*[•\- ]?\s*(.*))?$""", RegexOption.IGNORE_CASE).find(clean)
            ?: return Triple(null, null, clean)
        val seasonNum = match.groupValues[1].toIntOrNull()
        val epNum = match.groupValues[2].toIntOrNull()
        val rest = match.groupValues[3].trim()
        return Triple(seasonNum, epNum, rest)
    }

    fun parseReportedLinkEntry(
        raw: Any?,
        userId: String = "",
        userName: String = "User",
        fallbackPlatform: String = "w"
    ): ReportedLinkRecord? {
        val m = raw as? Map<*, *> ?: return null
        val rawClid = (m["clid"] ?: m["CLID"])?.toString()?.trim().orEmpty()
        if (rawClid.isNotBlank()) {
            val colonIdx = rawClid.indexOf(':')
            val cid = if (colonIdx > 0) rawClid.substring(0, colonIdx).trim() else ""
            val linkTag = if (colonIdx >= 0) rawClid.substring(colonIdx + 1).trim() else rawClid
            val createdAt = (m["C"] ?: m["c"] ?: m["createdAt"])?.toString()?.trim().orEmpty()
            val updatedAt = (m["U"] ?: m["u"] ?: m["updatedAt"])?.toString()?.trim().orEmpty().ifBlank { createdAt }
            val spRaw = (m["sp"] ?: m["SP"])?.toString()?.trim().orEmpty()
            val spParts = spRaw.split(":")
            val statusRaw = (spParts.getOrNull(0)?.takeIf { it.isNotBlank() } ?: m["status"]?.toString()).orEmpty()
            val platRaw = spParts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: m["platform"]?.toString()
            val status = statusRaw.trim().lowercase(Locale.US).ifBlank { "pending" }
            val platform = normalizeReportPlatform(platRaw, fallbackPlatform)
            val contentId = cid.ifBlank { m["contentId"]?.toString()?.trim().orEmpty() }
            return ReportedLinkRecord(
                id = m["id"]?.toString()?.trim().orEmpty().ifBlank { rawClid },
                clid = rawClid,
                userId = userId,
                userName = userName,
                contentId = contentId,
                contentTitle = m["contentTitle"]?.toString()?.trim().orEmpty().ifBlank { contentId },
                contentType = m["contentType"]?.toString()?.trim()?.ifBlank { "movie" } ?: "movie",
                linkId = m["linkId"]?.toString()?.trim().orEmpty(),
                linkName = linkTag.ifBlank { m["linkName"]?.toString()?.trim().orEmpty().ifBlank { "Link" } },
                linkUrl = m["linkUrl"]?.toString()?.trim().orEmpty(),
                reason = m["reason"]?.toString(),
                status = status,
                platform = platform,
                createdAt = createdAt,
                updatedAt = updatedAt
            )
        }

        val contentId = m["contentId"]?.toString()?.trim().orEmpty()
        val linkName = m["linkName"]?.toString()?.trim().orEmpty().ifBlank { "Link" }
        val cleanCid = contentId.replace(":", "").ifBlank { "unknown" }
        val cleanTag = linkName.replace(":", "-").ifBlank { "Link" }
        val fallbackClid = "$cleanCid:$cleanTag"
        val createdAt = m["createdAt"]?.toString()?.trim().orEmpty()
        val updatedAt = m["updatedAt"]?.toString()?.trim().orEmpty().ifBlank { createdAt }
        val status = m["status"]?.toString()?.trim()?.lowercase(Locale.US)?.ifBlank { "pending" } ?: "pending"
        val platform = normalizeReportPlatform(m["platform"]?.toString(), fallbackPlatform)
        return ReportedLinkRecord(
            id = m["id"]?.toString()?.trim().orEmpty().ifBlank { fallbackClid },
            clid = fallbackClid,
            userId = userId,
            userName = userName,
            contentId = contentId,
            contentTitle = m["contentTitle"]?.toString()?.trim().orEmpty().ifBlank { contentId },
            contentType = m["contentType"]?.toString()?.trim()?.ifBlank { "movie" } ?: "movie",
            linkId = m["linkId"]?.toString()?.trim().orEmpty(),
            linkName = linkName,
            linkUrl = m["linkUrl"]?.toString()?.trim().orEmpty(),
            reason = m["reason"]?.toString(),
            status = status,
            platform = platform,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    fun toFirestoreReportedLink(
        report: ReportedLinkRecord,
        overrideStatus: String? = null,
        overrideUpdatedAt: String? = null
    ): Map<String, Any> {
        val cleanCid = report.contentId.trim().replace(":", "").ifBlank { "unknown" }
        val cleanTag = report.linkName.trim().replace(":", "-").ifBlank { "Link" }
        val clid = report.clid.trim().ifBlank { "$cleanCid:$cleanTag" }
        val c = report.createdAt.trim().ifBlank { getNowUtcIso() }
        val u = overrideUpdatedAt?.trim()?.takeIf { it.isNotBlank() } ?: report.updatedAt.trim().ifBlank { c }
        val st = (overrideStatus ?: report.status).trim().lowercase(Locale.US).ifBlank { "pending" }
        val plat = normalizeReportPlatform(report.platform, "w")
        return mapOf(
            "clid" to clid,
            "C" to c,
            "U" to u,
            "sp" to "$st:$plat"
        )
    }

    fun hydrateReportedLink(
        report: ReportedLinkRecord,
        contentById: Map<String, ContentItem>
    ): ReportedLinkRecord {
        val content = contentById[report.contentId] ?: return report
        var resolvedLinkId = report.linkId
        var resolvedLinkUrl = report.linkUrl
        if (resolvedLinkUrl.isBlank()) {
            val (seasonNum, epNum, qName) = parseLinkTagSeriesInfo(report.linkName)
            val normQ = qName.lowercase(Locale.US)
            fun findBestLink(list: List<LinkDef>): LinkDef? {
                if (normQ.isBlank()) return list.firstOrNull()
                return list.firstOrNull { it.name.trim().equals(qName, ignoreCase = true) }
                    ?: list.firstOrNull { it.name.lowercase(Locale.US).contains(normQ) || normQ.contains(it.name.lowercase(Locale.US)) }
            }
            val matchedLink: LinkDef? = when {
                content.type == "movie" -> findBestLink(content.movieLinks)
                seasonNum != null && epNum != null -> {
                    val season = content.seasons.find { it.seasonNumber == seasonNum }
                    val ep = season?.episodes?.find { it.episodeNumber == epNum }
                    ep?.let { findBestLink(it.links) }
                }
                seasonNum != null -> {
                    val season = content.seasons.find { it.seasonNumber == seasonNum }
                    if (season != null) findBestLink(season.zipLinks + season.mkvLinks) else null
                }
                else -> findBestLink(content.movieLinks + content.fullSeasonZip + content.fullSeasonMkv)
            }
            if (matchedLink != null) {
                if (resolvedLinkId.isBlank()) resolvedLinkId = matchedLink.id
                resolvedLinkUrl = matchedLink.url
            }
        }
        return report.copy(
            contentTitle = content.title,
            contentType = content.type,
            linkId = resolvedLinkId,
            linkUrl = resolvedLinkUrl
        )
    }

    fun normalizePlaySubMap(raw: Any?): Map<String, Any?>? {
        val m = raw as? Map<*, *> ?: return null
        val cleaned = linkedMapOf<String, Any?>()
        m.forEach { (k, v) ->
            val key = k?.toString()?.trim().orEmpty()
            if (key.isNotEmpty() && v != null) {
                cleaned[key] = v
            }
        }
        return cleaned.takeIf { it.isNotEmpty() }
    }

    fun formatPlayStateShort(state: String?): String {
        val clean = state?.trim()?.uppercase(Locale.US).orEmpty()
        if (clean.isBlank()) return "UNKNOWN"
        return clean.removePrefix("SUBSCRIPTION_STATE_").replace('_', ' ')
    }

    fun getPlaySubOrderId(playSub: Map<String, Any?>?): String? {
        if (playSub.isNullOrEmpty()) return null
        val oid = (playSub["oid"] ?: playSub["orderId"])?.toString()?.trim().orEmpty()
        if (oid.isNotBlank()) return oid
        val loid = (playSub["loid"] ?: playSub["latestOrderId"])?.toString()?.trim().orEmpty()
        val pid = (playSub["pid"] ?: playSub["productId"])?.toString()?.trim().orEmpty()
        val th = (playSub["th"] ?: playSub["tokenHash"])?.toString()?.trim().orEmpty()
        if (loid.isBlank() && pid.isBlank() && th.isBlank()) return null
        val fallbackDigits = loid.filter { it.isDigit() }.takeLast(6).padStart(6, '0')
        return if (loid.isNotBlank()) "GP_$fallbackDigits" else "GP_PLAY"
    }

    fun buildPlaySubOrderRecord(user: UserProfile): OrderRecord? {
        val ps = user.playSub ?: return null
        if (ps.isEmpty()) return null

        val oid = getPlaySubOrderId(ps) ?: return null
        val loid = (ps["loid"] ?: ps["latestOrderId"])?.toString()?.trim().orEmpty()
        val pid = (ps["pid"] ?: ps["productId"])?.toString()?.trim().orEmpty()
        val bpid = (ps["bpid"] ?: ps["basePlanId"])?.toString()?.trim().orEmpty()
        val plid = (ps["plid"] ?: ps["planId"])?.toString()?.trim().orEmpty()
        val th = (ps["th"] ?: ps["tokenHash"])?.toString()?.trim().orEmpty()
        val st = (ps["st"] ?: ps["state"])?.toString()?.trim().orEmpty()
            .ifBlank { "SUBSCRIPTION_STATE_UNSPECIFIED" }
        val isTest = (ps["tst"] as? Boolean) == true || (ps["isTestPurchase"] as? Boolean) == true
        val rawUpdated = (ps["u"] ?: ps["updatedAt"])?.toString()?.trim().orEmpty()
        val rawCreated = (ps["cr"] ?: ps["createdAt"])?.toString()?.trim().orEmpty()
            .ifBlank { rawUpdated }
            .ifBlank { user.updatedAt.orEmpty() }
            .ifBlank { user.createdAt }

        val hint = "$plid $bpid $pid".lowercase(Locale.US)
        val planRole = if (hint.contains("basic")) "basic" else "vip"
        val months = when {
            Regex("(^|[_-])2y\\b").containsMatchIn(hint) || hint.contains("2year") -> 24
            Regex("(^|[_-])1y").containsMatchIn(hint) || hint.contains("1year") -> 12
            Regex("(^|[_-])6m").containsMatchIn(hint) -> 6
            Regex("(^|[_-])3m").containsMatchIn(hint) -> 3
            Regex("(^|[_-])1m").containsMatchIn(hint) -> 1
            else -> {
                Regex("(\\d+)\\s*y").find(hint)?.groupValues?.getOrNull(1)?.toIntOrNull()?.times(12)
                    ?: Regex("(\\d+)\\s*m").find(hint)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    ?: 1
            }
        }.coerceAtLeast(1)

        val roleLabel = if (planRole == "basic") "Basic" else "VIP"
        val planName = "$roleLabel ($months Month${if (months > 1) "s" else ""}) • Google Play"

        val stateUpper = st.uppercase(Locale.US)
        val orderStatus = when (stateUpper) {
            "SUBSCRIPTION_STATE_PENDING" -> "pending"
            "SUBSCRIPTION_STATE_REVOKED", "SUBSCRIPTION_STATE_PENDING_PURCHASE_CANCELED" -> "declined"
            else -> "approved"
        }

        val senderBank = buildString {
            append("Google Play")
            if (bpid.isNotBlank()) append(" • $bpid")
            if (isTest) append(" (Test)")
        }
        val trxId = loid.ifBlank { th.take(16) }.ifBlank { null }

        return OrderRecord(
            id = oid,
            userId = user.uid,
            userName = user.effectiveName,
            userEmail = user.email,
            userRole = user.role.ifBlank { "user" },
            type = "membership",
            amount = 0.0,
            status = orderStatus,
            createdAt = rawCreated,
            months = months,
            planName = planName,
            planRole = planRole,
            items = emptyList(),
            trxId = trxId,
            senderBank = senderBank,
            scrnsht = "no",
            paymentScreenshotUrl = null,
            isPlayOrder = true,
            playSub = ps
        )
    }

    fun userOrdersWithPlaySub(user: UserProfile): List<OrderRecord> {
        val playOrder = buildPlaySubOrderRecord(user)
        val ps = user.playSub
        val loid = (ps?.get("loid") ?: ps?.get("latestOrderId"))?.toString()?.trim().orEmpty()
        val manual = if (playOrder == null) {
            user.orders
        } else {
            user.orders.filterNot { o ->
                o.id == playOrder.id || (loid.isNotBlank() && (o.id == "GP_$loid" || o.id == loid))
            }
        }
        return if (playOrder != null) listOf(playOrder) + manual else manual
    }

    fun deriveOrdersFromUsers(users: List<UserProfile>): List<OrderRecord> {
        return users
            .flatMap { userOrdersWithPlaySub(it) }
            .sortedByDescending { parseVersionTime(it.createdAt) }
    }
}
