package com.moviznow.admin.data.firebase

import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.Episode
import com.moviznow.admin.data.model.GoogleContactPerson
import com.moviznow.admin.data.model.LinkCheckResult
import com.moviznow.admin.data.model.LinkDef
import com.moviznow.admin.data.model.Season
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

    const val DEFAULT_HUBCLOUD_DOMAIN = "https://hubcloud.ist"
    const val DEFAULT_MOVIESDRIVE_DOMAIN = "https://new3.moviesdrive.christmas"
    const val DEFAULT_SKYMOVIES_DOMAIN = "https://new4.skymovieshd.clinic"
    const val DEFAULT_FILMYGO_DOMAIN = "https://filmycab.im"
    const val DEFAULT_HDHUB4U_DOMAIN = "https://new5.hdhub4u.cl"
    const val DEFAULT_FILMYFLY_DOMAIN = "https://filmyfly.army"

    private val isoUtcFormat: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

    private val pktOffsetFormat: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'+05:00'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("GMT+05:00")
        }

    fun getNowUtcIso(): String = isoUtcFormat.format(Date())

    fun getNowPktIso(): String = pktOffsetFormat.format(Date())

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
                if (trimmed.isEmpty() || trimmed == "null") return 0L
                val num = trimmed.toLongOrNull()
                if (num != null) return num
                val formats = listOf(
                    "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                    "yyyy-MM-dd'T'HH:mm:ssXXX",
                    "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                    "yyyy-MM-dd'T'HH:mm:ss'Z'",
                    "yyyy-MM-dd HH:mm:ss",
                    "yyyy-MM-dd"
                )
                for (pattern in formats) {
                    try {
                        val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                            if (pattern.endsWith("'Z'")) timeZone = TimeZone.getTimeZone("UTC")
                        }
                        val parsed = sdf.parse(trimmed)
                        if (parsed != null) return parsed.time
                    } catch (_: Exception) {
                    }
                }
                0L
            }
            else -> 0L
        }
    }

    fun getNewerPktIso(previousVersion: Any? = null): String {
        val prevMs = parseVersionTime(previousVersion).coerceAtLeast(0L)
        val targetMs = maxOf(System.currentTimeMillis(), prevMs + 1000L)
        return pktOffsetFormat.format(Date(targetMs))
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

    fun isUserExpired(expiryDate: String?): Boolean {
        if (expiryDate.isNullOrBlank() || expiryDate == "Lifetime" || expiryDate == "null") {
            return false
        }
        val cleanDate = expiryDate.substringBefore("T")
        val parts = cleanDate.split("-")
        if (parts.size != 3) return false
        val year = parts[0].toIntOrNull() ?: return false
        val month = (parts[1].toIntOrNull() ?: return false) - 1
        val day = parts[2].toIntOrNull() ?: return false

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
            val parts = currentExpiry.substringBefore("T").split("-")
            if (parts.size == 3) {
                val y = parts[0].toIntOrNull()
                val m = parts[1].toIntOrNull()
                val d = parts[2].toIntOrNull()
                if (y != null && m != null && d != null) {
                    baseCal.set(y, m - 1, d, 23, 59, 59)
                }
            }
        }
        baseCal.add(Calendar.MONTH, months)
        val y = baseCal.get(Calendar.YEAR)
        val m = baseCal.get(Calendar.MONTH) + 1
        val d = baseCal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02dT23:59:59.000+05:00", y, m, d)
    }

    fun addDaysToExpiryIso(currentExpiry: String?, days: Int): String {
        val baseCal = Calendar.getInstance(TimeZone.getTimeZone("GMT+05:00"))
        if (!currentExpiry.isNullOrBlank() && currentExpiry != "Lifetime" && !isUserExpired(currentExpiry)) {
            val parts = currentExpiry.substringBefore("T").split("-")
            if (parts.size == 3) {
                val y = parts[0].toIntOrNull()
                val m = parts[1].toIntOrNull()
                val d = parts[2].toIntOrNull()
                if (y != null && m != null && d != null) {
                    baseCal.set(y, m - 1, d, 23, 59, 59)
                }
            }
        }
        baseCal.add(Calendar.DAY_OF_MONTH, days)
        val y = baseCal.get(Calendar.YEAR)
        val m = baseCal.get(Calendar.MONTH) + 1
        val d = baseCal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02dT23:59:59.000+05:00", y, m, d)
    }

    fun normalizeUser(u: UserProfile): UserProfile {
        val emailLower = u.email.lowercase(Locale.US)
        if (emailLower == MovizNowFirebase.OWNER_EMAIL) {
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
            return if (u.status != "suspended") u.copy(status = "active") else u
        }
        if (u.expiryDate.isNullOrBlank() || u.expiryDate == "null") {
            return if (u.status != "suspended" && u.status != "pending") {
                u.copy(status = "pending", expiryDate = null)
            } else u
        }
        return if (isUserExpired(u.expiryDate)) {
            if (u.status != "suspended") u.copy(status = "expired") else u
        } else {
            if (u.status != "suspended" && u.status != "pending") u.copy(status = "active") else u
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

    fun formatGoogleContactName(user: UserProfile, existingContactName: String? = null): String {
        val roleLower = user.role.lowercase(Locale.US).replace(Regex("[-\\s]"), "_")
        val prefixCode = when (roleLower) {
            "vip" -> "AV"
            "basic" -> "AB"
            "trial" -> "AT"
            "selected_content" -> "ASC"
            "content_manager" -> "ACM"
            "user_manager" -> "AUM"
            "manager" -> "AM"
            "admin", "owner" -> "AA"
            else -> "AU"
        }
        val isPending = user.status == "pending" || (prefixCode == "AU" && user.status.isBlank())
        val newPrefix = if (isPending) {
            "${prefixCode}Pending"
        } else {
            val expired = user.status == "expired" || (!user.expiryDate.isNullOrBlank() && user.expiryDate != "Lifetime" && isUserExpired(user.expiryDate))
            val statusPrefix = if (expired) "Exd " else ""
            val datePart = when {
                user.expiryDate == "Lifetime" -> "99/12/31"
                !user.expiryDate.isNullOrBlank() -> {
                    val parts = user.expiryDate.substringBefore("T").trim().split("-")
                    if (parts.size == 3) {
                        "${parts[0].takeLast(2)}/${parts[1].padStart(2, '0')}/${parts[2].padStart(2, '0')}"
                    } else "26/12/31"
                }
                else -> {
                    val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, 30) }
                    String.format(
                        Locale.US, "%02d/%02d/%02d",
                        cal.get(Calendar.YEAR) % 100,
                        cal.get(Calendar.MONTH) + 1,
                        cal.get(Calendar.DAY_OF_MONTH)
                    )
                }
            }
            "$statusPrefix$prefixCode$datePart"
        }

        val validCity = user.city?.trim()?.takeIf { it.isNotBlank() && !it.equals("city", ignoreCase = true) }
            ?: extractCityFromContactName(existingContactName)?.takeIf { !it.equals("city", ignoreCase = true) }
            ?: extractCityFromContactName(user.displayName)?.takeIf { !it.equals("city", ignoreCase = true) }
            ?: "City"

        val prefixRegex = Regex(
            """^(?:(?:Exd|EXD|exd)\s+)?(?:AUPending|ABPending|AVPending|ATPending|ASCPending|ACMPending|AUMPending|AMPending|AAPending|(?:[A-Za-z]{2,4})?\s*(?:\d{2,4}[/.-]\d{2}[/.-]\d{2,4}|Pending))\s*""",
            RegexOption.IGNORE_CASE
        )

        var baseName = if (!existingContactName.isNullOrBlank()) {
            existingContactName.trim().replace(prefixRegex, "").trim()
        } else ""
        if (baseName.isBlank()) {
            val fallback = user.displayName.takeIf { it.isNotBlank() }
                ?: user.email.takeIf { it.contains("@") }?.substringBefore("@")
                ?: user.phone?.let { "User ($it)" }
                ?: "User"
            baseName = fallback.replace(prefixRegex, "").trim()
        }
        return "$newPrefix ${formatNameWithCity(baseName, validCity)}"
    }

    fun isPhoneMatchInContact(userPhone: String?, person: GoogleContactPerson): Boolean {
        val targetKey = phoneMatchKey(userPhone)
        if (targetKey.isBlank()) return false
        return person.phoneNumbers.any { p ->
            val key = phoneMatchKey(p)
            key.isNotBlank() && (key == targetKey || (key.length >= 9 && targetKey.length >= 9 && key.takeLast(9) == targetKey.takeLast(9)))
        }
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

    fun normalizeHubcloudDomain(rawUrl: String, targetDomain: String = DEFAULT_HUBCLOUD_DOMAIN): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return ""
        val targetHost = try {
            URI(targetDomain).host ?: "hubcloud.ist"
        } catch (_: Exception) {
            "hubcloud.ist"
        }
        return try {
            val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "https://$trimmed"
            val uri = URI(withScheme)
            val host = (uri.host ?: "").lowercase(Locale.US).removePrefix("www.")
            if ((host.contains("hubcloud") || host.contains("hubcould")) && host != targetHost) {
                trimmed.replace(Regex("https?://(?:www\\.)?(?:hubcloud|hubcould)\\.[a-z0-9]+", RegexOption.IGNORE_CASE), targetDomain.trimEnd('/'))
            } else {
                trimmed
            }
        } catch (_: Exception) {
            if (Regex("(?:hubcloud|hubcould)\\.[a-z0-9]+", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)) {
                trimmed.replace(Regex("https?://(?:www\\.)?(?:hubcloud|hubcould)\\.[a-z0-9]+", RegexOption.IGNORE_CASE), targetDomain.trimEnd('/'))
            } else trimmed
        }
    }

    fun getHubcloudLibraryUrl(url: String?, finalUrl: String? = null, targetDomain: String = DEFAULT_HUBCLOUD_DOMAIN): String {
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
        val cleaned = rawInput.trim()
        val yearMatch = Regex("""(?:^|[\s(\[._-])(19\d\d|20[0-2]\d)(?:$|[\s)\].,_-])""").findAll(cleaned).lastOrNull()
        val year = yearMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
        val title = cleaned
            .replace(Regex("""\s*\(\s*(19\d\d|20[0-2]\d)\s*\)\s*"""), " ")
            .replace(Regex("""\s*\[\s*(19\d\d|20[0-2]\d)\s*\]\s*"""), " ")
            .replace(Regex("""\b(19\d\d|20[0-2]\d)\b"""), " ")
            .replace(Regex("""\b(480p|720p|1080p|2160p|4K|HD|CAM|PreDVD|WEB-?DL|WEBRip|BluRay|HEVC|x264|x265|Dual Audio|Hindi|English)\b""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""[._]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return title to year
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

    fun getItemQualityCategory(r: LinkCheckResult): String {
        val text = "${r.qualityLabel.orEmpty()} ${r.fileName.orEmpty()} ${r.url} ${r.finalUrl.orEmpty()}".lowercase(Locale.US)
        return when {
            text.contains("2160p") || text.contains("4k") -> "2160p"
            text.contains("1080p") -> "1080p"
            text.contains("720p") -> "720p"
            text.contains("480p") || text.contains("360p") -> "480p"
            else -> r.qualityLabel ?: "Other"
        }
    }

    fun hasPixeldrainDownload(r: LinkCheckResult): Boolean {
        if (r.hasPixeldrain) return true
        val u = (r.finalUrl ?: r.url).lowercase(Locale.US)
        if (u.contains("pixeldrain") || u.contains("pixel.drain") || u.contains("pixeldra.in")) return true
        return r.candidates.any { c ->
            val t = "${c.text} ${c.href}".lowercase(Locale.US)
            t.contains("pixeldrain") || t.contains("pixel.drain") || t.contains("pixeldra.in")
        }
    }

    fun isMissingPixeldrain(r: LinkCheckResult): Boolean {
        val isHub = "${r.url} ${r.finalUrl.orEmpty()}".lowercase(Locale.US).let {
            it.contains("hubcloud") || it.contains("vcloud") || it.contains("hubdrive")
        }
        return isHub && !hasPixeldrainDownload(r)
    }

    fun isUserOnline(lastActive: String?): Boolean {
        if (lastActive.isNullOrBlank()) return false
        val ms = parseIsoMillis(lastActive) ?: return false
        val diff = System.currentTimeMillis() - ms
        return diff in 0L..(4 * 60 * 1000L)
    }

    fun parseIsoMillis(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        val trimmed = iso.trim()
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd"
        )
        for (fmt in formats) {
            try {
                val sdf = SimpleDateFormat(fmt, Locale.US)
                if (fmt.endsWith("'Z'")) sdf.timeZone = TimeZone.getTimeZone("UTC")
                val d = sdf.parse(trimmed)
                if (d != null) return d.time
            } catch (_: Exception) {
            }
        }
        return null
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
            else -> iso?.take(10).orEmpty()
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
        val statusLabel = user.status.replaceFirstChar { it.uppercaseChar() }
        val roleLabel = user.role.uppercase(Locale.US)
        return buildString {
            appendLine("Assalam-o-Alaikum *$name*! 👋")
            appendLine()
            appendLine("Here is your *MovizNow* Membership update:")
            appendLine("• Plan: *$roleLabel*")
            appendLine("• Status: *$statusLabel*")
            appendLine("• Valid Until: *$expiryText*")
            if (user.status == "expired" || isUserExpired(user.expiryDate)) {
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

    fun buildOrderWhatsAppMessage(
        order: com.moviznow.admin.data.model.OrderRecord,
        settings: com.moviznow.admin.data.model.AppSettings
    ): String {
        val name = order.userName.ifBlank { "Member" }
        return buildString {
            appendLine("Assalam-o-Alaikum *$name*! 👋")
            appendLine()
            if (order.status == "approved") {
                appendLine("✅ Your MovizNow order *#${order.id}* (Rs. ${order.amount.toInt()}) has been *APPROVED*!")
                appendLine("Your account access is now active. Enjoy streaming & downloading on MovizNow! 🎬")
            } else {
                appendLine("Regarding your MovizNow order *#${order.id}* (Rs. ${order.amount.toInt()} — Status: *${order.status.uppercase(Locale.US)}*):")
                appendLine()
                if (settings.bankAccounts.isNotEmpty()) {
                    appendLine("💳 *Payment Accounts:*")
                    settings.bankAccounts.forEach { bank ->
                        appendLine("• ${bank.name}: `${bank.accountNumber}` (${bank.accountTitle})")
                    }
                } else {
                    appendLine("💳 *Payment Account:* ${settings.accountTitle} — `${settings.accountNumber}`")
                }
                appendLine()
                appendLine("Please share your payment receipt / TRX ID here so we can verify and activate your order quickly.")
            }
        }.trim()
    }

    fun getDuplicateKey(item: ContentItem): String {
        val cleanTitle = item.title.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
        return "${item.type}:$cleanTitle:${item.year}"
    }

    private fun extractLinkFingerprints(item: ContentItem): Set<String> {
        val urls = mutableListOf<String>()
        urls.addAll(item.movieLinks.map { it.url })
        item.seasons.forEach { s ->
            urls.addAll(s.zipLinks.map { it.url })
            urls.addAll(s.mkvLinks.map { it.url })
            s.episodes.forEach { ep -> urls.addAll(ep.links.map { it.url }) }
        }
        return urls.mapNotNull { normalizeUrl(it).takeIf { n -> n.isNotBlank() } }.toSet()
    }

    fun getDuplicateLinkStatus(item: ContentItem, allContent: List<ContentItem>): String? {
        val key = getDuplicateKey(item)
        val siblings = allContent.filter { it.id != item.id && getDuplicateKey(it) == key }
        if (siblings.isEmpty()) return null
        val myLinks = extractLinkFingerprints(item)
        if (myLinks.isEmpty()) return null
        for (sib in siblings) {
            val sibLinks = extractLinkFingerprints(sib)
            if (sibLinks.isEmpty()) continue
            if (myLinks == sibLinks) return "all_same"
            if (myLinks.any { sibLinks.contains(it) }) return "same_link"
        }
        return null
    }

    fun hasNoHubcloud(item: ContentItem): Boolean {
        val allUrls = buildList {
            addAll(item.movieLinks.map { it.url })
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
        if (item.posterUrl.isBlank()) missing.add("Poster")
        if (item.year <= 0) missing.add("Year")
        if (item.genreIds.isEmpty()) missing.add("Genre")
        if (item.languageIds.isEmpty()) missing.add("Language")
        if (item.qualityId.isNullOrBlank()) missing.add("Print Quality")

        if (item.type == "movie") {
            val validLinks = item.movieLinks.filter { it.url.isNotBlank() }
            if (!item.isUpcoming && validLinks.isEmpty()) {
                missing.add("Links")
            } else if (validLinks.isNotEmpty()) {
                val combined = validLinks.joinToString(" ") { "${it.name} ${it.url}".lowercase(Locale.US) }
                if (!combined.contains("480p") && !combined.contains("480")) missing.add("480p")
                if (!combined.contains("720p") && !combined.contains("720")) missing.add("720p")
                if (!combined.contains("1080p") && !combined.contains("1080")) missing.add("1080p")
            }
        } else {
            if (item.seasons.isEmpty()) {
                missing.add("Seasons Data")
            } else {
                item.seasons.forEach { s ->
                    if (!s.isUpcoming && (s.year == null || s.year <= 0)) missing.add("S${s.seasonNumber} Year")
                    val hasZip = s.zipLinks.any { it.url.isNotBlank() }
                    val hasMkv = s.mkvLinks.any { it.url.isNotBlank() }
                    val hasEps = s.episodes.isNotEmpty()
                    if (!s.isUpcoming && !hasZip) missing.add("S${s.seasonNumber} Zip")
                    if (!s.isUpcoming && !hasMkv) missing.add("S${s.seasonNumber} MKV")
                    if (!s.isUpcoming && !hasEps) {
                        missing.add("S${s.seasonNumber} Episodes")
                    } else if (hasEps) {
                        val seasonHas1080 = s.episodes.any { ep ->
                            ep.links.any { "${it.name} ${it.url}".contains("1080", true) }
                        }
                        s.episodes.forEach { ep ->
                            if (!ep.isUpcoming && ep.links.none { it.url.isNotBlank() }) {
                                missing.add("S${s.seasonNumber}E${ep.episodeNumber}")
                            } else if (!ep.isUpcoming) {
                                val text = ep.links.joinToString(" ") { "${it.name} ${it.url}".lowercase(Locale.US) }
                                if (!text.contains("720")) missing.add("S${s.seasonNumber}E${ep.episodeNumber} 720p")
                                if (seasonHas1080 && !text.contains("1080")) missing.add("S${s.seasonNumber}E${ep.episodeNumber} 1080p")
                            }
                        }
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
        if (filter == "disabled") return item.status != "published"
        if (filter == "missing") return labels.isNotEmpty()
        val targetMatch = when (filter) {
            "480p" -> labels.any { it.contains("480p", true) }
            "720p" -> labels.any { it.contains("720p", true) }
            "1080p" -> labels.any { it.contains("1080p", true) }
            "genre" -> labels.any { it.equals("Genre", true) }
            "language" -> labels.any { it.equals("Language", true) }
            "quality" -> labels.any { it.equals("Print Quality", true) }
            "poster" -> labels.any { it.equals("Poster", true) }
            "year" -> labels.any { it == "Year" || it.endsWith(" Year") }
            else -> false
        }
        return if (thisOneOnly) {
            targetMatch && labels.size == 1
        } else {
            targetMatch
        }
    }

    private fun linkPriorityScore(link: LinkDef): Int {
        val lower = "${link.name} ${link.url}".lowercase(Locale.US)
        return when {
            lower.contains("pixeldrain") || lower.contains("pixel.drain") || lower.contains("pixeldra.in") -> 0
            lower.contains("fsl") -> 1
            lower.contains("fast") || lower.contains("instant") -> 2
            else -> 3
        }
    }

    private fun normalizeShareUrl(url: String): String {
        return url.trim()
            .replace("/api/file/", "/u/")
            .replace("/api/list/", "/l/")
    }

    fun formatShareMessage(
        item: ContentItem,
        shortenedLinks: List<Pair<String, String>>,
        qualityName: String? = null,
        languageNames: List<String> = emptyList(),
        genreNames: List<String> = emptyList(),
        seasonNumber: Int? = null,
        whatsappMode: Boolean = false,
        selectedSeasonNumbers: Set<Int> = emptySet(),
        shortenedUrlMap: Map<String, String> = emptyMap()
    ): String {
        val sb = StringBuilder()
        val b = if (whatsappMode) "*" else ""
        val effectiveSeasons = if (selectedSeasonNumbers.isNotEmpty()) {
            selectedSeasonNumbers
        } else if (seasonNumber != null) {
            setOf(seasonNumber)
        } else {
            item.seasons.map { it.seasonNumber }.toSet()
        }
        val heading = if (effectiveSeasons.size == 1 && item.type == "series") {
            "${item.title} (Season ${effectiveSeasons.first()})"
        } else {
            item.title
        }

        sb.appendLine("${b}🎬 $heading (${item.year})$b")
        if (!item.secondTitle.isNullOrBlank()) {
            sb.appendLine("(${item.secondTitle})")
        }
        sb.appendLine()
        if (!qualityName.isNullOrBlank()) sb.appendLine("📺 ${b}Quality:${b} $qualityName")
        if (languageNames.isNotEmpty()) sb.appendLine("🗣️ ${b}Languages:${b} ${languageNames.joinToString(", ")}")
        if (genreNames.isNotEmpty()) sb.appendLine("🎭 ${b}Genres:${b} ${genreNames.joinToString(", ")}")
        if (!item.imdbRating.isNullOrBlank()) sb.appendLine("⭐ ${b}IMDb:${b} ${item.imdbRating}/10")
        if (!item.imdbLink.isNullOrBlank()) sb.appendLine("🔗 ${b}IMDb:${b} ${item.imdbLink}")
        if (!item.runtime.isNullOrBlank()) sb.appendLine("⏱ ${b}Runtime:${b} ${item.runtime}")
        if (!item.releaseDate.isNullOrBlank()) sb.appendLine("📅 ${b}Release:${b} ${item.releaseDate}")
        if (item.cast.isNotEmpty()) sb.appendLine("👥 ${b}Cast:${b} ${item.cast.take(6).joinToString(", ")}")
        if (item.trailerUrl.isNotBlank()) sb.appendLine("🎞 ${b}Trailer:${b} ${item.trailerUrl}")
        if (!item.sampleUrl.isNullOrBlank()) sb.appendLine("🎥 ${b}Sample:${b} ${item.sampleUrl}")
        if (item.description.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("📝 ${b}Description:${b} ${item.description.take(320)}${if (item.description.length > 320) "..." else ""}")
        }

        val resolveUrl: (String) -> String = { raw ->
            normalizeShareUrl(shortenedUrlMap[raw] ?: raw)
        }

        if (item.type == "series" && item.seasons.isNotEmpty()) {
            val seasonsToInclude = item.seasons.filter { effectiveSeasons.contains(it.seasonNumber) }
                .sortedBy { it.seasonNumber }

            seasonsToInclude.forEach { season ->
                sb.appendLine()
                sb.appendLine("📺 ${b}Season ${season.seasonNumber}${if (season.year != null) " (${season.year})" else ""}$b")
                val sortedZips = season.zipLinks.filter { it.url.isNotBlank() }.sortedBy { linkPriorityScore(it) }
                if (sortedZips.isNotEmpty()) {
                    sb.appendLine("${b}📦 Full Season ZIP:${b}")
                    sortedZips.forEach { l ->
                        val sizePart = if (l.size.isNotBlank()) " [${l.size} ${l.unit}]" else ""
                        sb.appendLine("▶ ${l.name.ifBlank { "ZIP Pack" }}$sizePart: ${resolveUrl(l.url)}")
                    }
                }
                val sortedMkvs = season.mkvLinks.filter { it.url.isNotBlank() }.sortedBy { linkPriorityScore(it) }
                if (sortedMkvs.isNotEmpty()) {
                    sb.appendLine("${b}🎞 Full Season MKV:${b}")
                    sortedMkvs.forEach { l ->
                        val sizePart = if (l.size.isNotBlank()) " [${l.size} ${l.unit}]" else ""
                        sb.appendLine("▶ ${l.name.ifBlank { "Full Season MKV" }}$sizePart: ${resolveUrl(l.url)}")
                    }
                }
                val liveEps = season.episodes.filter { !it.isUpcoming && it.links.any { l -> l.url.isNotBlank() } }
                if (liveEps.isNotEmpty()) {
                    sb.appendLine("${b}🎬 Episodes:${b}")
                    liveEps.sortedBy { it.episodeNumber }.forEach { ep ->
                        val epTitle = ep.title.takeIf { it.isNotBlank() }?.let { ": $it" }.orEmpty()
                        val sortedEpLinks = ep.links.filter { it.url.isNotBlank() }.sortedBy { linkPriorityScore(it) }
                        if (sortedEpLinks.size == 1) {
                            val l = sortedEpLinks.first()
                            val sizePart = if (l.size.isNotBlank()) " [${l.size} ${l.unit}]" else ""
                            sb.appendLine("E${ep.episodeNumber}$epTitle (${l.name.ifBlank { "Link" }}$sizePart): ${resolveUrl(l.url)}")
                        } else {
                            sb.appendLine("E${ep.episodeNumber}$epTitle:")
                            sortedEpLinks.forEach { l ->
                                val sizePart = if (l.size.isNotBlank()) " [${l.size} ${l.unit}]" else ""
                                sb.appendLine("  ▶ ${l.name.ifBlank { "Link" }}$sizePart: ${resolveUrl(l.url)}")
                            }
                        }
                    }
                }
                val upcomingEps = season.episodes.filter { it.isUpcoming || it.links.none { l -> l.url.isNotBlank() } }
                if (upcomingEps.isNotEmpty() || season.isUpcoming) {
                    sb.appendLine("${b}⏳ Upcoming Schedule:${b}")
                    if (upcomingEps.isNotEmpty()) {
                        upcomingEps.sortedBy { it.episodeNumber }.forEach { ep ->
                            val dateStr = ep.airDate.ifBlank { "TBA" }
                            sb.appendLine("  • S${season.seasonNumber}E${ep.episodeNumber}${if (ep.title.isNotBlank()) " (${ep.title})" else ""} — $dateStr")
                        }
                    } else {
                        sb.appendLine("  • Season ${season.seasonNumber} — ${season.airDate.ifBlank { "Coming Soon" }}")
                    }
                }
            }
        } else if (shortenedLinks.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("${b}📥 Download Links:${b}")
            shortenedLinks.forEach { (label, url) ->
                sb.appendLine("▶ $label: ${resolveUrl(url)}")
            }
        }

        sb.appendLine()
        sb.appendLine("📱 Download MovizNow App: https://moviznow.com")
        return sb.toString().trim()
    }

    fun autoFillContentFromText(rawText: String, current: ContentItem): ContentItem {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return current
        val full = rawText.trim()

        val yearMatch = Regex("""\b(19\d\d|20[0-2]\d)\b""").find(full)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val ratingMatch = Regex("""(?:IMDb(?:\s*Rating)?|⭐\s*IMDb|Rating)\s*[:\-]?\s*(\d(?:\.\d)?)""", RegexOption.IGNORE_CASE)
            .find(full)?.groupValues?.getOrNull(1)
        val runtimeMatch = Regex("""(?:Runtime\s*[:\-]?\s*)?(\d+\s*(?:h|hr|hrs)\s*\d*\s*(?:m|min|mins)|\d+\s*(?:m|min|mins))""", RegexOption.IGNORE_CASE)
            .find(full)?.groupValues?.getOrNull(1)?.trim()
        val imdbUrlMatch = Regex("""https?://(?:www\.)?imdb\.com/title/(tt\d+)[^\s]*""", RegexOption.IGNORE_CASE).find(full)?.value
        val trailerMatch = Regex("""https?://(?:www\.)?(?:youtube\.com/watch\?v=|youtu\.be/)[^\s]+""", RegexOption.IGNORE_CASE).find(full)?.value
        val sampleMatch = Regex("""(?:Sample\s*[:\-]?\s*)(https?://[^\s]+)""", RegexOption.IGNORE_CASE).find(full)?.groupValues?.getOrNull(1)
        val posterMatch = Regex("""(?:Poster\s*[:\-]?\s*)?(https?://[^\s]+\.(?:jpg|jpeg|png|webp)(?:\?[^\s]*)?)""", RegexOption.IGNORE_CASE)
            .find(full)?.groupValues?.getOrNull(1)
        val releaseMatch = Regex("""(?:📅\s*)?Release(?:\s*Date)?\s*[:\-]\s*([^\n]+)""", RegexOption.IGNORE_CASE)
            .find(full)?.groupValues?.getOrNull(1)?.trim()
        val castMatch = Regex("""(?:👥\s*)?Cast\s*[:\-]\s*([^\n]+)""", RegexOption.IGNORE_CASE)
            .find(full)?.groupValues?.getOrNull(1)?.trim()
        val descExplicit = Regex("""(?:📝\s*)?Description\s*[:\-]\s*([^\n]+)""", RegexOption.IGNORE_CASE)
            .find(full)?.groupValues?.getOrNull(1)?.trim()

        val firstLine = lines.first().replace(Regex("""^[🎬📺*\s]+|[*\s]+$"""), "")
        val (parsedTitle, parsedYear) = extractTitleAndYear(firstLine)
        val descLines = lines.drop(1).filterNot { l ->
            val low = l.lowercase(Locale.US)
            low.startsWith("http") || low.startsWith("imdb") || low.startsWith("quality") ||
                low.startsWith("📺") || low.startsWith("🗣️") || low.startsWith("🎭") ||
                low.startsWith("language") || low.startsWith("genre") || low.startsWith("cast") ||
                low.startsWith("trailer") || low.startsWith("poster") || low.startsWith("sample") ||
                low.startsWith("▶") || Regex("""^s\d+|season\s*\d+|e\d+\b""", RegexOption.IGNORE_CASE).containsMatchIn(low)
        }
        val detectedType = if (Regex("""\b(season\s*\d+|s\d+\s*e\d+|episodes?|web\s*series|full season zip|full season mkv)\b""", RegexOption.IGNORE_CASE).containsMatchIn(full)) {
            "series"
        } else current.type

        val urlRegex = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
        val seasonsMap = linkedMapOf<Int, Season>()
        current.seasons.forEach { seasonsMap[it.seasonNumber] = it }

        var activeSeasonNum: Int? = null
        var activeSection = "movie" // movie | zip | mkv | episodes
        var activeEpNum: Int? = null
        val movieLinks = mutableListOf<LinkDef>()

        lines.forEachIndexed { idx, line ->
            val cleanLine = line.replace("*", "").trim()
            val seasonHeaderMatch = Regex("""(?:📺\s*)?Season\s*(\d+)""", RegexOption.IGNORE_CASE).find(cleanLine)
            if (seasonHeaderMatch != null && !cleanLine.contains("zip", true) && !cleanLine.contains("mkv", true)) {
                val sn = seasonHeaderMatch.groupValues[1].toIntOrNull() ?: 1
                activeSeasonNum = sn
                activeEpNum = null
                if (!seasonsMap.containsKey(sn)) {
                    seasonsMap[sn] = Season(id = "s$sn", seasonNumber = sn, title = "Season $sn")
                }
                return@forEachIndexed
            }
            if (cleanLine.contains("Full Season ZIP", true)) {
                activeSection = "zip"
                activeEpNum = null
                return@forEachIndexed
            }
            if (cleanLine.contains("Full Season MKV", true)) {
                activeSection = "mkv"
                activeEpNum = null
                return@forEachIndexed
            }
            if (cleanLine.contains("Episodes", true) && !cleanLine.contains("http", true)) {
                activeSection = "episodes"
                return@forEachIndexed
            }
            val epHeaderMatch = Regex("""^(?:E|Episode\s*)(\d+)\b""", RegexOption.IGNORE_CASE).find(cleanLine)
            if (epHeaderMatch != null && activeSeasonNum != null) {
                activeSection = "episodes"
                activeEpNum = epHeaderMatch.groupValues[1].toIntOrNull()
            }

            val urls = urlRegex.findAll(line).toList()
            urls.forEach { m ->
                val rawUrl = m.value.trimEnd('.', ',', ';', ')')
                    .replace("/api/file/", "/u/")
                    .replace("/api/list/", "/l/")
                if (rawUrl == imdbUrlMatch || rawUrl == trailerMatch || rawUrl == posterMatch || rawUrl == sampleMatch) {
                    return@forEach
                }
                val finalUrl = normalizeHubcloudDomain(rawUrl)
                val sizeMatch = Regex("""(\d+(?:\.\d+)?)\s*(GB|MB)""", RegexOption.IGNORE_CASE).find(line)
                val quality = when {
                    line.contains("2160p", true) || line.contains("4K", true) -> "2160p 4K"
                    line.contains("1080p", true) -> "1080p"
                    line.contains("720p", true) -> "720p"
                    line.contains("480p", true) -> "480p"
                    else -> "Link ${idx + 1}"
                }
                val newLink = LinkDef(
                    id = "af_${System.currentTimeMillis()}_${idx}_${movieLinks.size}",
                    name = quality,
                    url = finalUrl,
                    size = sizeMatch?.groupValues?.getOrNull(1).orEmpty(),
                    unit = sizeMatch?.groupValues?.getOrNull(2)?.uppercase(Locale.US) ?: "MB"
                )
                if (detectedType == "series" && activeSeasonNum != null) {
                    val s = seasonsMap[activeSeasonNum!!] ?: Season(id = "s$activeSeasonNum", seasonNumber = activeSeasonNum!!, title = "Season $activeSeasonNum")
                    val updatedS = when (activeSection) {
                        "zip" -> s.copy(zipLinks = s.zipLinks + newLink.copy(isFullSeasonZip = true))
                        "mkv" -> s.copy(mkvLinks = s.mkvLinks + newLink.copy(isFullSeasonMkv = true), isFullSeasonMkv = true)
                        else -> {
                            val epNum = activeEpNum ?: epHeaderMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
                            if (epNum != null) {
                                val eps = s.episodes.toMutableList()
                                val existingIdx = eps.indexOfFirst { it.episodeNumber == epNum }
                                if (existingIdx >= 0) {
                                    val existingEp = eps[existingIdx]
                                    eps[existingIdx] = existingEp.copy(links = existingEp.links + newLink)
                                } else {
                                    eps.add(Episode(id = "e$epNum", episodeNumber = epNum, title = "Episode $epNum", links = listOf(newLink)))
                                }
                                s.copy(episodes = eps.sortedBy { it.episodeNumber })
                            } else {
                                s.copy(zipLinks = s.zipLinks + newLink)
                            }
                        }
                    }
                    seasonsMap[activeSeasonNum!!] = updatedS
                } else {
                    movieLinks.add(newLink)
                }
            }
        }

        val parsedCast = castMatch?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()

        return current.copy(
            type = detectedType,
            title = if (current.title.isBlank() && parsedTitle.isNotBlank()) parsedTitle else current.title,
            year = yearMatch ?: parsedYear ?: current.year,
            imdbRating = ratingMatch ?: current.imdbRating,
            runtime = runtimeMatch ?: current.runtime,
            releaseDate = releaseMatch ?: current.releaseDate,
            cast = if (current.cast.isEmpty() && parsedCast.isNotEmpty()) parsedCast else current.cast,
            imdbLink = imdbUrlMatch ?: current.imdbLink,
            trailerUrl = trailerMatch ?: current.trailerUrl,
            sampleUrl = sampleMatch ?: current.sampleUrl,
            posterUrl = posterMatch ?: current.posterUrl,
            description = when {
                !descExplicit.isNullOrBlank() && current.description.isBlank() -> descExplicit
                current.description.isBlank() && descLines.isNotEmpty() -> descLines.joinToString(" ")
                else -> current.description
            },
            movieLinks = if (detectedType == "movie" && movieLinks.isNotEmpty()) (current.movieLinks + movieLinks) else current.movieLinks,
            seasons = if (detectedType == "series" && seasonsMap.isNotEmpty()) seasonsMap.values.sortedBy { it.seasonNumber } else current.seasons
        )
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
                ?: 2026,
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

    fun computeUnifiedSaveState(item: ContentItem, existingMaxOrder: Int): ContentItem {
        val nowIso = getNowUtcIso()
        val processedSeasons = item.seasons.map { s ->
            val updatedEps = s.episodes.map { ep ->
                val hasValidLink = ep.links.any { it.url.isNotBlank() }
                if (hasValidLink) {
                    ep.copy(isUpcoming = false, airDate = "")
                } else {
                    ep.copy(isUpcoming = true)
                }
            }
            val hasFullLinks = s.zipLinks.any { it.url.isNotBlank() } || s.mkvLinks.any { it.url.isNotBlank() }
            val hasEpUpcoming = updatedEps.any { it.isUpcoming }
            val hasValidEpisodes = updatedEps.isNotEmpty() && !hasEpUpcoming
            val seasonUpcoming = if (hasFullLinks || hasValidEpisodes) false else true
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

        val resolvedCreated = item.createdAt.ifBlank { nowIso }
        val resolvedOrder = if (item.order <= 0) existingMaxOrder + 1 else item.order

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
}
