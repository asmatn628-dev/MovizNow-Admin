package com.moviznow.admin.data.firebase

import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.Episode
import com.moviznow.admin.data.model.LinkDef
import com.moviznow.admin.data.model.Season
import com.moviznow.admin.data.model.UserProfile
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

object ChunkCodec {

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

    fun standardizePhone(phone: String?): String {
        if (phone.isNullOrBlank()) return ""
        var cleaned = phone.trim()
        if (cleaned.contains(":")) cleaned = cleaned.substringBefore(":").trim()
        if (cleaned.contains("|")) cleaned = cleaned.substringBefore("|").trim()

        val digits = cleaned.filter { it.isDigit() }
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
        if (cleaned.startsWith("+")) return "+$digits"
        if (digits.length == 12 && digits.startsWith("923")) return "+$digits"
        return digits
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

    fun parseIsoMillis(iso: String?): Long? {
        if (iso.isNullOrBlank() || iso == "null" || iso == "Lifetime") return null
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd"
        )
        for (p in patterns) {
            try {
                val fmt = SimpleDateFormat(p, Locale.US).apply {
                    if (p.endsWith("'Z'") || p == "yyyy-MM-dd") {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                }
                val parsed = fmt.parse(iso.trim())
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    fun isOnlineNow(lastActive: String?): Boolean {
        val ms = parseIsoMillis(lastActive) ?: return false
        val diff = System.currentTimeMillis() - ms
        return diff in 0..(4 * 60 * 1000L)
    }

    fun formatRelativeTime(iso: String?): String {
        val ms = parseIsoMillis(iso) ?: return "Never"
        val diffSec = ((System.currentTimeMillis() - ms) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60 -> "Just now"
            diffSec < 3600 -> "${diffSec / 60} mins ago"
            diffSec < 86400 -> "${diffSec / 3600}h ago"
            diffSec < 86400 * 30 -> "${diffSec / 86400}d ago"
            else -> SimpleDateFormat("MMM dd, yyyy", Locale.US).format(Date(ms))
        }
    }

    fun formatDurationHuman(totalSeconds: Long): String {
        if (totalSeconds <= 0L) return "0s"
        val hours = totalSeconds / 3600L
        val mins = (totalSeconds % 3600L) / 60L
        val secs = totalSeconds % 60L
        return when {
            hours > 0 -> "${hours}h ${mins}m"
            mins > 0 -> "${mins}m ${secs}s"
            else -> "${secs}s"
        }
    }

    fun toPktEndOfDayIso(dateInput: String): String {
        val clean = dateInput.trim()
        if (clean.equals("Lifetime", ignoreCase = true)) return "Lifetime"
        val ymd = clean.substringBefore("T").split("-")
        if (ymd.size == 3 && ymd[0].length == 4) {
            val y = ymd[0].toIntOrNull()
            val m = ymd[1].toIntOrNull()
            val d = ymd[2].toIntOrNull()
            if (y != null && m != null && d != null) {
                return String.format(Locale.US, "%04d-%02d-%02dT23:59:59.000+05:00", y, m, d)
            }
        }
        return clean
    }

    fun formatExpiryDisplay(expiryDate: String?): String {
        if (expiryDate.isNullOrBlank() || expiryDate == "null") return "No Expiry"
        if (expiryDate == "Lifetime") return "Lifetime"
        val parts = expiryDate.substringBefore("T").split("-")
        if (parts.size != 3) return expiryDate.take(10)
        val y = parts[0].toIntOrNull() ?: return expiryDate.take(10)
        val m = (parts[1].toIntOrNull() ?: return expiryDate.take(10)) - 1
        val d = parts[2].toIntOrNull() ?: return expiryDate.take(10)
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(y, m, d, 0, 0, 0)
            if (expiryDate.contains("T00:00:00") && !expiryDate.contains("23:59")) {
                add(Calendar.DAY_OF_MONTH, -1)
            }
        }
        return SimpleDateFormat("MMM dd, yyyy", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(cal.time)
    }

    fun toDateInputYmd(expiryDate: String?): String {
        if (expiryDate.isNullOrBlank() || expiryDate == "null" || expiryDate == "Lifetime") return ""
        val parts = expiryDate.substringBefore("T").split("-")
        if (parts.size != 3) return expiryDate.take(10)
        val y = parts[0].toIntOrNull() ?: return expiryDate.take(10)
        val m = (parts[1].toIntOrNull() ?: return expiryDate.take(10)) - 1
        val d = parts[2].toIntOrNull() ?: return expiryDate.take(10)
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(y, m, d, 0, 0, 0)
            if (expiryDate.contains("T00:00:00") && !expiryDate.contains("23:59")) {
                add(Calendar.DAY_OF_MONTH, -1)
            }
        }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(cal.time)
    }

    fun isValidAccountUser(u: UserProfile): Boolean {
        val email = u.email.trim().lowercase(Locale.US)
        val hasRealEmail = email.isNotEmpty() && !email.endsWith("@moviznow.com") && email != "no email" && email.contains("@")
        val name = u.displayName.trim()
        val hasValidName = name.isNotEmpty() &&
            !name.startsWith("User (", ignoreCase = true) &&
            name != "No Name" &&
            name != "Unnamed User" &&
            name != "null"
        val phoneDigits = u.phone.orEmpty().filter { it.isDigit() }
        val hasValidPhone = phoneDigits.length >= 10
        val hasActiveSub = u.status == "active" ||
            (!u.expiryDate.isNullOrBlank() && u.expiryDate != "null" && u.expiryDate != "No Expiry")
        return hasRealEmail || hasValidName || hasValidPhone || hasActiveSub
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
                                tinyUrl = map["tinyUrl"]?.toString()?.takeIf { it.isNotBlank() }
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
                                        tinyUrl = obj.optString("tinyUrl").takeIf { it.isNotBlank() }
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
                if (!l.tinyUrl.isNullOrBlank()) put("tinyUrl", l.tinyUrl)
            }
        }
    }

    private fun serializeFullLinksJson(links: List<LinkDef>): String {
        val arr = JSONArray()
        links.filter { it.url.isNotBlank() }.forEach { l ->
            arr.put(JSONObject().apply {
                put("id", l.id.ifBlank { UUID.randomUUID().toString().take(8) })
                put("name", l.name)
                put("url", l.url)
                put("size", l.size)
                put("unit", l.unit.ifBlank { "MB" })
                if (!l.tinyUrl.isNullOrBlank()) put("tinyUrl", l.tinyUrl)
            })
        }
        return arr.toString()
    }

    private fun parseTrailers(raw: Any?): List<com.moviznow.admin.data.model.TrailerItem> {
        val out = mutableListOf<com.moviznow.admin.data.model.TrailerItem>()
        when (raw) {
            is List<*> -> {
                raw.forEachIndexed { idx, item ->
                    val m = item as? Map<*, *> ?: return@forEachIndexed
                    val url = m["url"]?.toString().orEmpty()
                    if (url.isNotBlank()) {
                        out.add(
                            com.moviznow.admin.data.model.TrailerItem(
                                id = m["id"]?.toString()?.ifBlank { "tr_$idx" } ?: "tr_$idx",
                                url = url,
                                title = m["title"]?.toString().orEmpty(),
                                youtubeTitle = m["youtubeTitle"]?.toString()?.takeIf { it.isNotBlank() },
                                seasonNumber = (m["seasonNumber"] as? Number)?.toInt()
                            )
                        )
                    }
                }
            }
            is String -> {
                if (raw.trim().startsWith("[")) {
                    runCatching {
                        val arr = JSONArray(raw)
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val url = obj.optString("url")
                            if (url.isNotBlank()) {
                                out.add(
                                    com.moviznow.admin.data.model.TrailerItem(
                                        id = obj.optString("id").ifBlank { "tr_$i" },
                                        url = url,
                                        title = obj.optString("title"),
                                        youtubeTitle = obj.optString("youtubeTitle").takeIf { it.isNotBlank() },
                                        seasonNumber = if (obj.has("seasonNumber") && !obj.isNull("seasonNumber")) obj.optInt("seasonNumber") else null
                                    )
                                )
                            }
                        }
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
            trailerTitle = map["trailerTitle"]?.toString()?.takeIf { it.isNotBlank() },
            trailerYoutubeTitle = map["trailerYoutubeTitle"]?.toString()?.takeIf { it.isNotBlank() },
            trailerSeasonNumber = (map["trailerSeasonNumber"] as? Number)?.toInt(),
            trailers = parseTrailers(map["trailers"]),
            sampleUrl = map["sampleUrl"]?.toString()?.takeIf { it.isNotBlank() },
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
            order = ((map["ord"] ?: map["order"]) as? Number)?.toInt() ?: 0,
            chunkId = normalizedChunk,
            createdAt = (map["cre"] ?: map["createdAt"])?.toString().orEmpty(),
            updatedAt = (map["upd"] ?: map["updatedAt"])?.toString().orEmpty(),
            addedBy = (map["uid"] ?: map["addedBy"])?.toString(),
            addedByName = map["addedByName"]?.toString()?.takeIf { it.isNotBlank() },
            addedByRole = map["addedByRole"]?.toString()?.takeIf { it.isNotBlank() },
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
                    airDate = (me["airDate"] ?: me["air_date"])?.toString()?.takeIf { it.isNotBlank() },
                    isUpcoming = me["isUpcoming"] == true,
                    links = parseLinkList(me["lks"] ?: me["links"])
                )
            } ?: emptyList()

            list.add(
                Season(
                    id = "s$sn",
                    seasonNumber = sn,
                    title = (ms["ti"] ?: ms["title"])?.toString().orEmpty(),
                    year = ((ms["yea"] ?: ms["year"]) as? Number)?.toInt(),
                    airDate = (ms["airDate"] ?: ms["air_date"])?.toString()?.takeIf { it.isNotBlank() },
                    isUpcoming = ms["isUpcoming"] == true,
                    trailerUrl = (ms["trai"] ?: ms["trailerUrl"])?.toString().orEmpty(),
                    isFullSeasonMkv = ms["fsm"] != null || ms["isFullSeasonMKV"] == true,
                    folderLink = (ms["fl"] ?: ms["folderLink"])?.toString().orEmpty(),
                    zipLinks = parseLinkList(ms["zl"] ?: ms["zipLinks"]),
                    mkvLinks = parseLinkList(ms["ml"] ?: ms["mkvLinks"]),
                    episodes = episodes
                )
            )
        }
        return list
    }

    fun minifyContent(item: ContentItem): Map<String, Any> {
        val out = mutableMapOf<String, Any>()
        out["id"] = item.id
        out["tit"] = item.title
        out["yea"] = item.year
        out["pos"] = item.posterUrl
        out["dsc"] = item.description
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
            out["trailers"] = item.trailers.filter { it.url.isNotBlank() }.map { tr ->
                buildMap<String, Any> {
                    put("id", tr.id.ifBlank { UUID.randomUUID().toString().take(8) })
                    put("url", tr.url)
                    put("title", tr.title)
                    if (!tr.youtubeTitle.isNullOrBlank()) put("youtubeTitle", tr.youtubeTitle)
                    if (tr.seasonNumber != null) put("seasonNumber", tr.seasonNumber)
                }
            }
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
        if (!item.addedBy.isNullOrBlank()) out["uid"] = item.addedBy

        if (item.type == "movie" && item.movieLinks.isNotEmpty()) {
            out["lik"] = serializeMinLinks(item.movieLinks)
        }

        if (item.type == "series") {
            if (item.fullSeasonZip.isNotEmpty()) {
                out["fullSeasonZip"] = serializeFullLinksJson(item.fullSeasonZip)
            }
            if (item.fullSeasonMkv.isNotEmpty()) {
                out["fullSeasonMkv"] = serializeFullLinksJson(item.fullSeasonMkv)
            }
        }

        if (item.type == "series" && item.seasons.isNotEmpty()) {
            out["sea"] = item.seasons.map { s ->
                buildMap<String, Any> {
                    put("sn", s.seasonNumber)
                    if (s.title.isNotBlank()) put("ti", s.title)
                    s.year?.let { put("yea", it) }
                    if (!s.airDate.isNullOrBlank()) put("airDate", s.airDate)
                    if (s.isUpcoming) put("isUpcoming", true)
                    if (s.trailerUrl.isNotBlank()) put("trai", s.trailerUrl)
                    if (s.isFullSeasonMkv) put("fsm", 1)
                    if (s.folderLink.isNotBlank()) put("fl", s.folderLink)
                    if (s.zipLinks.isNotEmpty()) put("zl", serializeMinLinks(s.zipLinks))
                    if (s.mkvLinks.isNotEmpty()) put("ml", serializeMinLinks(s.mkvLinks))
                    if (s.episodes.isNotEmpty()) {
                        put("eps", s.episodes.map { ep ->
                            buildMap<String, Any> {
                                put("en", ep.episodeNumber)
                                if (ep.title.isNotBlank()) put("ti", ep.title)
                                if (ep.description.isNotBlank()) put("de", ep.description)
                                if (ep.duration.isNotBlank()) put("du", ep.duration)
                                if (!ep.airDate.isNullOrBlank()) put("airDate", ep.airDate)
                                if (ep.isUpcoming) put("isUpcoming", true)
                                if (ep.links.isNotEmpty()) put("lks", serializeMinLinks(ep.links))
                            }
                        })
                    }
                }
            }
        }
        return out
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
