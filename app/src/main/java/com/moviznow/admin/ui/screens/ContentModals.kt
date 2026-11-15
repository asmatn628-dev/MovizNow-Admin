package com.moviznow.admin.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.Episode
import com.moviznow.admin.data.model.Genre
import com.moviznow.admin.data.model.Language
import com.moviznow.admin.data.model.LinkDef
import com.moviznow.admin.data.model.Quality
import com.moviznow.admin.data.model.Season
import com.moviznow.admin.data.model.TmdbDetailedMetadata
import com.moviznow.admin.data.model.TrailerItem
import com.moviznow.admin.data.remote.BatchLinkHealthItem
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.util.Locale
import java.util.UUID

// ==================== SHARED HELPERS ====================

fun parseHexColorSafe(hex: String?, fallback: Color = MovizColors.Amber): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        Color(android.graphics.Color.parseColor(if (hex.startsWith("#")) hex else "#$hex"))
    } catch (_: Exception) {
        fallback
    }
}

fun isLowPrintText(text: String): Boolean {
    if (text.isBlank()) return false
    val s = text.lowercase(Locale.US)
    return Regex("\\b(hd-?cam|cam-?rip|cam|predvd|pre-dvd|telesync|hdts|ts|hdtc|tc|line\\s*audio|hall\\s*audio)\\b").containsMatchIn(s) ||
        s.contains("predvd") || s.contains("pre-dvd") || s.contains("hdcam") || s.contains("hdts") || s.contains("hall audio")
}

data class DuplicateAnalysisResult(
    val duplicateIds: Set<String>,
    val noHubcloudIds: Set<String>,
    val allSameLinkIds: Set<String>,
    val someSameLinkIds: Set<String>,
    val groupMap: Map<String, List<ContentItem>>
)

fun extractAllUrlsFromContent(c: ContentItem): List<String> {
    val urls = mutableListOf<String>()
    c.movieLinks.forEach { if (it.url.isNotBlank()) urls.add(it.url.trim()) }
    c.fullSeasonZip.forEach { if (it.url.isNotBlank()) urls.add(it.url.trim()) }
    c.fullSeasonMkv.forEach { if (it.url.isNotBlank()) urls.add(it.url.trim()) }
    c.seasons.forEach { s ->
        s.zipLinks.forEach { if (it.url.isNotBlank()) urls.add(it.url.trim()) }
        s.mkvLinks.forEach { if (it.url.isNotBlank()) urls.add(it.url.trim()) }
        s.episodes.forEach { ep ->
            ep.links.forEach { if (it.url.isNotBlank()) urls.add(it.url.trim()) }
        }
    }
    return urls
}

fun duplicateGroupKey(c: ContentItem): String {
    val cleanTitle = c.title.trim().lowercase(Locale.US)
    return if (c.type == "series") {
        val normSeries = cleanTitle.replace(Regex("\\s+(s(eason)?|part|vol)\\s*\\d+", RegexOption.IGNORE_CASE), "").trim()
        "series_$normSeries"
    } else {
        "movie_${cleanTitle}_${c.year}"
    }
}

fun analyzeDuplicates(list: List<ContentItem>): DuplicateAnalysisResult {
    val grouped = list.groupBy { duplicateGroupKey(it) }
    val dupIds = mutableSetOf<String>()
    val noHubIds = mutableSetOf<String>()
    val allSameIds = mutableSetOf<String>()
    val someSameIds = mutableSetOf<String>()

    grouped.values.forEach { group ->
        if (group.size > 1) {
            group.forEach { dupIds.add(it.id) }
            val urlLists = group.map { item -> extractAllUrlsFromContent(item) }
            group.forEachIndexed { idx, item ->
                val urls = urlLists[idx]
                if (!urls.any { it.contains("hubcloud", ignoreCase = true) }) {
                    noHubIds.add(item.id)
                }
                val mySet = urls.toSet()
                if (mySet.isNotEmpty()) {
                    var foundAllSame = false
                    var foundSomeSame = false
                    urlLists.forEachIndexed { otherIdx, otherUrls ->
                        if (otherIdx != idx) {
                            val otherSet = otherUrls.toSet()
                            if (otherSet.isNotEmpty()) {
                                if (mySet.size == otherSet.size && mySet.containsAll(otherSet)) {
                                    foundAllSame = true
                                } else if (mySet.any { otherSet.contains(it) }) {
                                    foundSomeSame = true
                                }
                            }
                        }
                    }
                    if (foundAllSame) allSameIds.add(item.id)
                    else if (foundSomeSame) someSameIds.add(item.id)
                }
            }
        }
    }
    return DuplicateAnalysisResult(
        duplicateIds = dupIds,
        noHubcloudIds = noHubIds,
        allSameLinkIds = allSameIds,
        someSameLinkIds = someSameIds,
        groupMap = grouped.filterValues { it.size > 1 }
    )
}

fun computeMissingLabels(content: ContentItem, viewerRole: String?): List<String> {
    val labels = mutableListOf<String>()
    val isStaff = viewerRole == "owner" || viewerRole == "admin"
    if (content.posterUrl.isBlank()) labels.add("Missing Poster")
    if (content.year <= 0) labels.add("Missing Year")
    if (content.genreIds.isEmpty()) labels.add("Missing Genre")
    if (content.languageIds.isEmpty()) labels.add("Missing Language")
    if (content.qualityId.isNullOrBlank()) labels.add("Missing Print Quality")

    if (content.type == "movie") {
        val has480 = content.movieLinks.any { !it.name.contains("hevc", true) && it.name.contains("480p", true) && it.url.isNotBlank() }
        val has720 = content.movieLinks.any { !it.name.contains("hevc", true) && it.name.contains("720p", true) && it.url.isNotBlank() }
        val has1080 = content.movieLinks.any { !it.name.contains("hevc", true) && it.name.contains("1080p", true) && it.url.isNotBlank() }
        if (!has480) labels.add("480p")
        if (!has720) labels.add("720p")
        if (!has1080) labels.add("1080p")
        content.movieLinks.forEachIndexed { idx, l ->
            if (l.url.isBlank()) labels.add("Link ${idx + 1}")
        }
    } else if (content.type == "series") {
        if (content.seasons.isEmpty()) {
            labels.add("Seasons Data")
        } else {
            content.seasons.forEachIndexed { idx, s ->
                val sNum = if (s.seasonNumber > 0) s.seasonNumber else (idx + 1)
                if ((s.year ?: 0) <= 0 && !s.isUpcoming) labels.add("S$sNum Year")
                val hasZip = s.zipLinks.any { it.url.isNotBlank() } || content.fullSeasonZip.any { it.url.isNotBlank() }
                val hasMkv = s.mkvLinks.any { it.url.isNotBlank() } || content.fullSeasonMkv.any { it.url.isNotBlank() }
                if (!hasZip) labels.add("S$sNum Zip")
                if (!hasMkv) labels.add("S$sNum MKV")

                if (s.zipLinks.isNotEmpty()) {
                    if (s.zipLinks.none { !it.name.contains("hevc", true) && it.name.contains("480p", true) && it.url.isNotBlank() }) labels.add("S$sNum Zip 480p")
                    if (s.zipLinks.none { !it.name.contains("hevc", true) && it.name.contains("720p", true) && it.url.isNotBlank() }) labels.add("S$sNum Zip 720p")
                    if (s.zipLinks.none { !it.name.contains("hevc", true) && it.name.contains("1080p", true) && it.url.isNotBlank() }) labels.add("S$sNum Zip 1080p")
                }
                if (s.mkvLinks.isNotEmpty()) {
                    if (s.mkvLinks.none { !it.name.contains("hevc", true) && it.name.contains("480p", true) && it.url.isNotBlank() }) labels.add("S$sNum MKV 480p")
                    if (s.mkvLinks.none { !it.name.contains("hevc", true) && it.name.contains("720p", true) && it.url.isNotBlank() }) labels.add("S$sNum MKV 720p")
                    if (s.mkvLinks.none { !it.name.contains("hevc", true) && it.name.contains("1080p", true) && it.url.isNotBlank() }) labels.add("S$sNum MKV 1080p")
                }

                if (s.episodes.isEmpty()) {
                    labels.add("S$sNum Episodes")
                } else if (!isStaff) {
                    s.episodes.forEachIndexed { eIdx, ep ->
                        val eNum = if (ep.episodeNumber > 0) ep.episodeNumber else (eIdx + 1)
                        val validLinks = ep.links.filter { it.url.isNotBlank() }
                        if (validLinks.isEmpty() && !ep.isUpcoming) {
                            labels.add("S${sNum}E$eNum")
                        } else if (!ep.isUpcoming) {
                            if (validLinks.none { !it.name.contains("hevc", true) && it.name.contains("720p", true) }) labels.add("S${sNum}E$eNum 720p")
                            if (validLinks.none { !it.name.contains("hevc", true) && it.name.contains("1080p", true) }) labels.add("S${sNum}E$eNum 1080p")
                        }
                    }
                }
            }
        }
    }
    return labels
}

fun formatCopyDataText(
    content: ContentItem,
    genres: List<Genre>,
    languages: List<Language>,
    qualities: List<Quality>
): String {
    val gNames = content.genreIds.mapNotNull { gid -> genres.find { it.id == gid }?.name }.joinToString(", ")
    val lNames = content.languageIds.mapNotNull { lid -> languages.find { it.id == lid }?.name }.joinToString(", ")
    val qName = qualities.find { it.id == content.qualityId }?.name ?: "HD"

    val sb = StringBuilder()
    sb.append("🎬 *${content.title} (${content.year})*\n")
    if (!content.secondTitle.isNullOrBlank()) sb.append("Alternative Title: ${content.secondTitle}\n")
    sb.append("Type: ${if (content.type == "series") "Series" else "Movie"}\n")
    if (gNames.isNotBlank()) sb.append("🎭 Genres: $gNames\n")
    if (lNames.isNotBlank()) sb.append("🗣️ Languages: $lNames\n")
    sb.append("📺 Quality: $qName\n")
    if (!content.releaseDate.isNullOrBlank()) sb.append("📅 Release: ${content.releaseDate}\n")
    if (!content.imdbLink.isNullOrBlank()) sb.append("⭐ IMDb: ${content.imdbLink}\n")
    if (content.trailerUrl.isNotBlank()) sb.append("🎥 Trailer: ${content.trailerUrl}\n")
    if (!content.sampleUrl.isNullOrBlank()) sb.append("🎬 Sample: ${content.sampleUrl}\n")
    if (content.posterUrl.isNotBlank()) sb.append("🖼️ Poster: ${content.posterUrl}\n")
    if (content.cast.isNotEmpty()) sb.append("👥 Cast: ${content.cast.joinToString(", ")}\n")
    sb.append("\n📝 Description: ${content.description}\n\n")

    if (content.type == "movie" && content.movieLinks.isNotEmpty()) {
        sb.append("📥 Download Links:\n")
        content.movieLinks.forEach { l ->
            sb.append("- ${l.name.ifBlank { "Download" }} (${l.size}${l.unit}): ${l.url}\n")
        }
    } else if (content.type == "series") {
        if (content.fullSeasonZip.isNotEmpty()) {
            sb.append("📦 Full Season ZIP:\n")
            content.fullSeasonZip.forEach { l -> sb.append("  - ${l.name} (${l.size}${l.unit}): ${l.url}\n") }
        }
        if (content.fullSeasonMkv.isNotEmpty()) {
            sb.append("🎞️ Full Season MKV:\n")
            content.fullSeasonMkv.forEach { l -> sb.append("  - ${l.name} (${l.size}${l.unit}): ${l.url}\n") }
        }
        content.seasons.forEach { s ->
            sb.append("📺 Season ${s.seasonNumber}${s.year?.let { " ($it)" } ?: ""}\n")
            if (s.zipLinks.isNotEmpty()) {
                sb.append("📦 Full Season ZIP:\n")
                s.zipLinks.forEach { l -> sb.append("  - ${l.name} (${l.size}${l.unit}): ${l.url}\n") }
            }
            if (s.mkvLinks.isNotEmpty()) {
                sb.append("🎞️ Full Season MKV:\n")
                s.mkvLinks.forEach { l -> sb.append("  - ${l.name} (${l.size}${l.unit}): ${l.url}\n") }
            }
            if (s.episodes.isNotEmpty()) {
                sb.append("🎬 Episodes:\n")
                s.episodes.forEach { ep ->
                    sb.append("  - E${ep.episodeNumber}: ${ep.title}\n")
                    ep.links.forEach { l -> sb.append("    * ${l.name} (${l.size}${l.unit}): ${l.url}\n") }
                }
            }
            sb.append("\n")
        }
    }
    return sb.toString().trim()
}

data class AutoFillParsedResult(
    val title: String? = null,
    val year: Int? = null,
    val type: String? = null,
    val description: String? = null,
    val cast: List<String> = emptyList(),
    val imdbLink: String? = null,
    val trailerUrl: String? = null,
    val sampleUrl: String? = null,
    val posterUrl: String? = null,
    val releaseDate: String? = null,
    val genreIds: List<String> = emptyList(),
    val languageIds: List<String> = emptyList(),
    val qualityId: String? = null,
    val movieLinks: List<LinkDef> = emptyList(),
    val seasons: List<Season> = emptyList()
)

fun parseAutoFillText(
    raw: String,
    defaultType: String,
    defaultYear: Int,
    genres: List<Genre>,
    languages: List<Language>,
    qualities: List<Quality>
): AutoFillParsedResult {
    var newTitle: String? = null
    var newYear: Int = defaultYear
    var newType = defaultType
    var newDescription: String? = null
    var newCast = emptyList<String>()
    var newImdb: String? = null
    var newTrailer: String? = null
    var newSample: String? = null
    var newPoster: String? = null
    var newReleaseDate: String? = null
    var newGenreIds = emptyList<String>()
    var newLanguageIds = emptyList<String>()
    var newQualityId: String? = null
    val newMovieLinks = mutableListOf<LinkDef>()
    val newSeasons = mutableListOf<Season>()

    fun norm(s: String) = s.lowercase(Locale.US).replace(Regex("[.\\-\\s_()\\[\\]/]+"), "")
    fun findGenreId(name: String): String? {
        val f = name.trim().lowercase(Locale.US)
        return genres.find { g ->
            val gn = g.name.lowercase(Locale.US)
            f == gn || f.contains(gn) || gn.contains(f) ||
                (f == "history" && gn == "historical") ||
                (f == "historical" && gn == "history") ||
                ((f == "sci-fi" || f == "science fiction") && gn.contains("sci"))
        }?.id
    }
    fun findLanguageId(name: String): String? {
        val low = name.trim().lowercase(Locale.US)
        return languages.find { it.name.equals(low, ignoreCase = true) }?.id
            ?: languages.find { norm(it.name) == norm(low) }?.id
    }
    fun findQualityId(name: String): String? {
        val low = name.trim().lowercase(Locale.US)
        return qualities.find { it.name.equals(low, ignoreCase = true) }?.id
            ?: qualities.find { norm(it.name) == norm(low) }?.id
    }

    var currentSeasonIdx = -1
    var currentEpisodeIdx = -1
    var linkSection: String? = null

    val titleYearRegex1 = Regex("🎬?\\s*\\*?([^(]+)\\s*\\((\\d{4})\\)\\*?")
    val titleYearRegex2 = Regex("🎬?\\s*\\*?([^(]+?)\\s+(\\d{4})\\*?")
    val urlRegex = Regex("(https?://[^\\s]+)")
    val sizeRegex = Regex("([\\d.]+)\\s*(MB|GB)", RegexOption.IGNORE_CASE)
    val seasonRegex = Regex("📺?\\s*\\*?Season\\s*(\\d+)", RegexOption.IGNORE_CASE)
    val epRegex = Regex("E(\\d+):\\s*(.*)", RegexOption.IGNORE_CASE)

    raw.lines().forEach { line ->
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return@forEach

        if (newTitle == null) {
            val m = titleYearRegex1.find(trimmed) ?: titleYearRegex2.find(trimmed)
            if (m != null) {
                var t = m.groupValues[1].replace("🎬", "").replace("*", "").trim()
                val marker = Regex("\\b(\\d{3,4}p|[0-9]k|web[-.\\s_]?(dl|rip)|hd[-.\\s_]?rip|blu[-.\\s_]?ray|hdtc|hdcam|dvdrip|webrip|hevc|x264|x265|hindi|english)\\b", RegexOption.IGNORE_CASE).find(t)
                if (marker != null) t = t.substring(0, marker.range.first).trim()
                newTitle = t.split(Regex("\\s+")).filter { it.isNotBlank() }.joinToString(" ") { w ->
                    w.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
                }
                newYear = m.groupValues[2].toIntOrNull() ?: defaultYear
            }
        }

        val low = trimmed.lowercase(Locale.US)
        if (low.contains("type: movie")) newType = "movie"
        if (low.contains("type: series")) newType = "series"
        if (trimmed.contains("🎭 Genres:")) {
            newGenreIds = trimmed.substringAfter("🎭 Genres:").split(",").mapNotNull { findGenreId(it) }.distinct()
        }
        if (trimmed.contains("🗣️ Languages:")) {
            newLanguageIds = trimmed.substringAfter("🗣️ Languages:").split(",").mapNotNull { findLanguageId(it) }.distinct()
        }
        if (trimmed.contains("📺 Quality:")) {
            newQualityId = findQualityId(trimmed.substringAfter("📺 Quality:").trim())
        }
        if (trimmed.contains("IMDb:")) urlRegex.find(trimmed)?.let { newImdb = it.value }
        if (trimmed.contains("Trailer:")) urlRegex.find(trimmed)?.let { newTrailer = it.value }
        if (trimmed.contains("Sample:")) urlRegex.find(trimmed)?.let { newSample = it.value }
        if (trimmed.contains("Poster:")) urlRegex.find(trimmed)?.let { newPoster = it.value }
        if (trimmed.contains("📅 Release:")) newReleaseDate = trimmed.substringAfter("📅 Release:").trim()
        else if (trimmed.contains("Release Date:")) newReleaseDate = trimmed.substringAfter("Release Date:").trim()
        if (trimmed.contains("👥 Cast:")) {
            newCast = trimmed.substringAfter("👥 Cast:").split(",").map { it.trim() }.filter { it.isNotEmpty() }
        }
        if (trimmed.contains("📝 Description:")) newDescription = trimmed.substringAfter("📝 Description:").trim()

        if (low.contains("download links") && trimmed.length < 35) {
            linkSection = if (newType == "series") "mkv" else "movie"
        }
        if (low.contains("full season zip")) {
            linkSection = "zip"; newType = "series"
            if (currentSeasonIdx < 0) {
                newSeasons.add(Season(id = "s1", seasonNumber = 1))
                currentSeasonIdx = 0
            }
        }
        if (low.contains("full season mkv")) {
            linkSection = "mkv"; newType = "series"
            if (currentSeasonIdx < 0) {
                newSeasons.add(Season(id = "s1", seasonNumber = 1))
                currentSeasonIdx = 0
            }
        }
        if (Regex("episodes?:?", RegexOption.IGNORE_CASE).containsMatchIn(trimmed) && trimmed.length < 22) {
            linkSection = "episode"; newType = "series"
            if (currentSeasonIdx < 0) {
                newSeasons.add(Season(id = "s1", seasonNumber = 1))
                currentSeasonIdx = 0
            }
        }
        val sm = seasonRegex.find(trimmed)
        if (sm != null) {
            newType = "series"
            val sNum = sm.groupValues[1].toIntOrNull() ?: (newSeasons.size + 1)
            newSeasons.add(Season(id = "s$sNum", seasonNumber = sNum))
            currentSeasonIdx = newSeasons.lastIndex
            currentEpisodeIdx = -1
        }
        val em = epRegex.find(trimmed)
        if (em != null) {
            newType = "series"
            if (currentSeasonIdx < 0) {
                newSeasons.add(Season(id = "s1", seasonNumber = 1))
                currentSeasonIdx = 0
            }
            val eNum = em.groupValues[1].toIntOrNull() ?: (newSeasons[currentSeasonIdx].episodes.size + 1)
            val epTitle = em.groupValues[2].trim()
            val curS = newSeasons[currentSeasonIdx]
            newSeasons[currentSeasonIdx] = curS.copy(
                episodes = curS.episodes + Episode(id = "e$eNum", episodeNumber = eNum, title = epTitle)
            )
            currentEpisodeIdx = newSeasons[currentSeasonIdx].episodes.lastIndex
            linkSection = "episode"
        }

        if (trimmed.startsWith("IMDb:") || trimmed.startsWith("Trailer:") || trimmed.startsWith("Sample:") || trimmed.startsWith("Poster:")) {
            return@forEach
        }
        val um = urlRegex.find(trimmed)
        if (um != null && linkSection != null) {
            var url = um.value.replace("/api/file/", "/u/").replace("/api/list/", "/l/")
            if (url.lowercase(Locale.US).contains("<html")) return@forEach
            val smSize = sizeRegex.find(trimmed)
            val sz = smSize?.groupValues?.get(1).orEmpty()
            val un = smSize?.groupValues?.get(2)?.uppercase(Locale.US) ?: "MB"
            val endIdx = smSize?.range?.first ?: um.range.first
            var nm = trimmed.substring(0, endIdx)
                .replace(Regex("^[▪️\\-*•\\s]+"), "")
                .replace(Regex("[\\[\\]():]"), "")
                .replace(Regex("[\\-*\\s]+$"), "")
                .trim()
            if (nm.isBlank() || nm.equals("download", true) || nm.equals("link", true)) {
                nm = "Link"
            }
            val link = LinkDef(
                id = UUID.randomUUID().toString().take(8),
                name = nm,
                url = url,
                size = sz,
                unit = un
            )
            when (linkSection) {
                "movie" -> if (newMovieLinks.none { it.url == url }) newMovieLinks.add(link)
                "zip" -> if (currentSeasonIdx in newSeasons.indices) {
                    val s = newSeasons[currentSeasonIdx]
                    if (s.zipLinks.none { it.url == url }) newSeasons[currentSeasonIdx] = s.copy(zipLinks = s.zipLinks + link)
                }
                "mkv" -> if (currentSeasonIdx in newSeasons.indices) {
                    val s = newSeasons[currentSeasonIdx]
                    if (s.mkvLinks.none { it.url == url }) newSeasons[currentSeasonIdx] = s.copy(mkvLinks = s.mkvLinks + link)
                }
                "episode" -> if (currentSeasonIdx in newSeasons.indices && currentEpisodeIdx in newSeasons[currentSeasonIdx].episodes.indices) {
                    val s = newSeasons[currentSeasonIdx]
                    val ep = s.episodes[currentEpisodeIdx]
                    if (ep.links.none { it.url == url }) {
                        val nextEps = s.episodes.mapIndexed { i, e -> if (i == currentEpisodeIdx) e.copy(links = e.links + link) else e }
                        newSeasons[currentSeasonIdx] = s.copy(episodes = nextEps)
                    }
                }
            }
        }
    }

    return AutoFillParsedResult(
        title = newTitle,
        year = newYear,
        type = newType,
        description = newDescription,
        cast = newCast,
        imdbLink = newImdb,
        trailerUrl = newTrailer,
        sampleUrl = newSample,
        posterUrl = newPoster,
        releaseDate = newReleaseDate,
        genreIds = newGenreIds,
        languageIds = newLanguageIds,
        qualityId = newQualityId,
        movieLinks = newMovieLinks,
        seasons = newSeasons
    )
}

// ==================== CONTENT EDITOR DIALOG ====================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContentEditorDialog(
    initial: ContentItem,
    state: AdminUiState,
    onDismiss: () -> Unit,
    onSave: (item: ContentItem, notify: Boolean, addToTrending: Boolean, addToNewlyAdded: Boolean) -> Unit,
    onSearchTmdb: (String) -> Unit,
    onFetchTmdbDetails: (Int, String, (TmdbDetailedMetadata) -> Unit) -> Unit,
    onClearTmdb: () -> Unit,
    onFetchImdb: (String, (String?, String?, String?, List<String>) -> Unit) -> Unit,
    onSearchYoutube: (String, (String) -> Unit) -> Unit,
    onShortenUrl: (String, (String) -> Unit) -> Unit,
    onExtractLinks: (String) -> Unit,
    onExtractDirectSize: (String, (String, String?, String?) -> Unit) -> Unit,
    onClearExtracted: () -> Unit
) {
    var title by remember { mutableStateOf(initial.title) }
    var secondTitle by remember { mutableStateOf(initial.secondTitle.orEmpty()) }
    var type by remember { mutableStateOf(initial.type.ifBlank { "movie" }) }
    var status by remember { mutableStateOf(initial.status.ifBlank { "published" }) }
    var yearStr by remember { mutableStateOf(initial.year.toString()) }
    var orderStr by remember { mutableStateOf(initial.order.toString()) }
    var releaseDate by remember { mutableStateOf(initial.releaseDate.orEmpty()) }
    var runtime by remember { mutableStateOf(initial.runtime.orEmpty()) }
    var country by remember { mutableStateOf(initial.country.orEmpty()) }
    var ottPlatform by remember { mutableStateOf(initial.ottPlatform.orEmpty()) }
    var posterUrl by remember { mutableStateOf(initial.posterUrl) }
    var backdropUrl by remember { mutableStateOf(initial.backdropUrl.orEmpty()) }
    var trailerUrl by remember { mutableStateOf(initial.trailerUrl) }
    var trailerTitle by remember { mutableStateOf(initial.trailerTitle.orEmpty()) }
    var sampleUrl by remember { mutableStateOf(initial.sampleUrl.orEmpty()) }
    var imdbLink by remember { mutableStateOf(initial.imdbLink.orEmpty()) }
    var imdbRating by remember { mutableStateOf(initial.imdbRating.orEmpty()) }
    var description by remember { mutableStateOf(initial.description) }
    var castInput by remember { mutableStateOf(initial.cast.joinToString(", ")) }
    var subtitles by remember { mutableStateOf(initial.subtitles) }
    var isUpcoming by remember { mutableStateOf(initial.isUpcoming) }
    var notifyUsers by remember { mutableStateOf(false) }
    var addToTrending by remember { mutableStateOf(false) }
    var addToNewlyAdded by remember { mutableStateOf(false) }

    val selectedGenres = remember { mutableStateListOf<String>().apply { addAll(initial.genreIds) } }
    val selectedLangs = remember { mutableStateListOf<String>().apply { addAll(initial.languageIds) } }
    var selectedQuality by remember { mutableStateOf(initial.qualityId) }
    val trailers = remember { mutableStateListOf<TrailerItem>().apply { addAll(initial.trailers) } }
    val movieLinks = remember { mutableStateListOf<LinkDef>().apply { addAll(initial.movieLinks) } }
    val fullSeasonZip = remember { mutableStateListOf<LinkDef>().apply { addAll(initial.fullSeasonZip) } }
    val fullSeasonMkv = remember { mutableStateListOf<LinkDef>().apply { addAll(initial.fullSeasonMkv) } }
    val seasons = remember { mutableStateListOf<Season>().apply { addAll(initial.seasons) } }

    var editingSeasonIdx by remember { mutableStateOf<Int?>(null) }
    var isAutoFillOpen by remember { mutableStateOf(false) }
    var autoFillRaw by remember { mutableStateOf("") }
    var scraperUrl by remember { mutableStateOf("") }
    var tmdbQuery by remember { mutableStateOf(initial.title) }
    var scraperTarget by remember { mutableStateOf("movie") } // movie | full_zip | full_mkv

    Dialog(
        onDismissRequest = {
            onClearTmdb()
            onClearExtracted()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (initial.id.isBlank()) "Add Content" else "Edit Content",
                            color = MovizColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        if (!initial.addedByName.isNullOrBlank()) {
                            Text("By ${initial.addedByName}", color = MovizColors.TextMuted, fontSize = 11.sp)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = { isAutoFillOpen = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Amber)
                            Spacer(Modifier.width(4.dp))
                            Text("Auto-Fill", fontSize = 11.sp)
                        }
                        IconButton(onClick = {
                            onClearTmdb()
                            onClearExtracted()
                            onDismiss()
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = MovizColors.TextSecondary)
                        }
                    }
                }
                HorizontalDivider(color = MovizColors.Border)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // TMDB Auto-Fill Panel
                    Surface(
                        color = MovizColors.BgElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MovizColors.Border)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("TMDB Smart Auto-Fill (Full Metadata + Seasons)", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = tmdbQuery,
                                    onValueChange = { tmdbQuery = it },
                                    modifier = Modifier.weight(1f),
                                    placeholder = { Text("Search TMDB title...") },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MovizColors.Emerald,
                                        unfocusedBorderColor = MovizColors.Border,
                                        focusedTextColor = MovizColors.TextPrimary,
                                        unfocusedTextColor = MovizColors.TextPrimary
                                    )
                                )
                                Button(
                                    onClick = { onSearchTmdb(tmdbQuery.ifBlank { title }) },
                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                                ) {
                                    if (state.isSearchingTmdb) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    else Icon(Icons.Default.TravelExplore, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (state.tmdbResults.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    state.tmdbResults.take(5).forEach { r ->
                                        Surface(
                                            color = MovizColors.BgSurface,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    onFetchTmdbDetails(r.id, r.type) { meta ->
                                                        title = meta.title
                                                        if (!meta.secondTitle.isNullOrBlank()) secondTitle = meta.secondTitle
                                                        type = meta.type
                                                        yearStr = meta.year.toString()
                                                        if (meta.releaseDate.isNotBlank()) releaseDate = meta.releaseDate
                                                        if (meta.overview.isNotBlank()) description = meta.overview
                                                        if (meta.posterUrl.isNotBlank()) posterUrl = meta.posterUrl
                                                        if (meta.backdropUrl.isNotBlank()) backdropUrl = meta.backdropUrl
                                                        if (meta.trailerUrl.isNotBlank()) trailerUrl = meta.trailerUrl
                                                        if (!meta.imdbLink.isNullOrBlank()) imdbLink = meta.imdbLink
                                                        if (!meta.imdbRating.isNullOrBlank()) imdbRating = meta.imdbRating
                                                        if (!meta.runtime.isNullOrBlank()) runtime = meta.runtime
                                                        if (!meta.country.isNullOrBlank()) country = meta.country
                                                        if (!meta.ottPlatform.isNullOrBlank()) ottPlatform = meta.ottPlatform
                                                        if (meta.cast.isNotEmpty()) castInput = meta.cast.joinToString(", ")
                                                        if (meta.genreNames.isNotEmpty()) {
                                                            val matched = meta.genreNames.mapNotNull { gn ->
                                                                state.genres.find { g ->
                                                                    g.name.equals(gn, true) ||
                                                                        (gn.contains("Science Fiction", true) && g.name.contains("Sci", true)) ||
                                                                        (gn.equals("History", true) && g.name.equals("Historical", true))
                                                                }?.id
                                                            }
                                                            if (matched.isNotEmpty()) {
                                                                selectedGenres.clear()
                                                                selectedGenres.addAll(matched.distinct())
                                                            }
                                                        }
                                                        if (meta.type == "series" && meta.seasons.isNotEmpty()) {
                                                            val exMap = seasons.associateBy { it.seasonNumber }
                                                            val merged = meta.seasons.map { tm ->
                                                                val ex = exMap[tm.seasonNumber]
                                                                if (ex == null) tm else {
                                                                    val exEps = ex.episodes.associateBy { it.episodeNumber }
                                                                    val mEps = tm.episodes.map { te ->
                                                                        val ee = exEps[te.episodeNumber]
                                                                        if (ee == null) te else ee.copy(
                                                                            title = ee.title.ifBlank { te.title },
                                                                            description = ee.description.ifBlank { te.description },
                                                                            duration = ee.duration.ifBlank { te.duration },
                                                                            airDate = ee.airDate ?: te.airDate
                                                                        )
                                                                    }
                                                                    ex.copy(
                                                                        title = ex.title.ifBlank { tm.title },
                                                                        year = ex.year ?: tm.year,
                                                                        airDate = ex.airDate ?: tm.airDate,
                                                                        episodes = mEps
                                                                    )
                                                                }
                                                            }
                                                            seasons.clear()
                                                            seasons.addAll(merged)
                                                        }
                                                        onClearTmdb()
                                                    }
                                                }
                                        ) {
                                            Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                if (r.posterUrl.isNotBlank()) {
                                                    AsyncImage(
                                                        model = r.posterUrl,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(34.dp, 50.dp).clip(RoundedCornerShape(6.dp)),
                                                        contentScale = ContentScale.Crop
                                                    )
                                                    Spacer(Modifier.width(8.dp))
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("${r.title} (${r.year})", color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                                    Text("${r.type.uppercase()} • ★ ${r.voteAverage}", color = MovizColors.Amber, fontSize = 11.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Type & Status
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("movie" to "Movie", "series" to "Series").forEach { (k, lbl) ->
                            FilterChip(
                                selected = type == k,
                                onClick = { type = k },
                                label = { Text(lbl) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MovizColors.Emerald, selectedLabelColor = Color(0xFF022C22))
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("published" to "Published", "draft" to "Draft", "selected_content" to "Selected Only").forEach { (k, lbl) ->
                            FilterChip(
                                selected = status == k,
                                onClick = { status = k },
                                label = { Text(lbl, fontSize = 12.sp) }
                            )
                        }
                    }

                    // Title & 2nd Title with Swap button
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            EditorField("Title *", title, onValue = { title = it })
                            EditorField("Second Title / AKA", secondTitle, onValue = { secondTitle = it })
                        }
                        IconButton(
                            onClick = {
                                val tmp = title
                                title = secondTitle
                                secondTitle = tmp
                            },
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            Icon(Icons.Default.SwapVert, contentDescription = "Swap Titles", tint = MovizColors.Emerald)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) { EditorField("Year", yearStr, onValue = { yearStr = it }) }
                        Box(Modifier.weight(1f)) { EditorField("Order #", orderStr, onValue = { orderStr = it }) }
                        Box(Modifier.weight(1.3f)) { EditorField("Release Date", releaseDate, onValue = { releaseDate = it }) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) { EditorField("Runtime", runtime, onValue = { runtime = it }) }
                        Box(Modifier.weight(1f)) { EditorField("Country", country, onValue = { country = it }) }
                        Box(Modifier.weight(1f)) { EditorField("OTT", ottPlatform, onValue = { ottPlatform = it }) }
                    }

                    // Poster URL + Thumbnail Preview
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) { EditorField("Poster URL", posterUrl, onValue = { posterUrl = it }) }
                        if (posterUrl.isNotBlank()) {
                            AsyncImage(
                                model = posterUrl,
                                contentDescription = "Poster Preview",
                                modifier = Modifier.size(44.dp, 62.dp).clip(RoundedCornerShape(6.dp)).background(MovizColors.BgElevated),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                    EditorField("Backdrop URL", backdropUrl, onValue = { backdropUrl = it })
                    EditorField("Sample Video URL", sampleUrl, onValue = { sampleUrl = it })

                    // Trailer + YT Auto-Find
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) { EditorField("Main Trailer URL", trailerUrl, onValue = { trailerUrl = it }) }
                        IconButton(onClick = {
                            onSearchYoutube("$title ${yearStr}") { url -> trailerUrl = url }
                        }) {
                            Icon(Icons.Default.PlayCircle, contentDescription = "Find YouTube Trailer", tint = MovizColors.Red)
                        }
                    }
                    EditorField("Trailer Custom Label (optional)", trailerTitle, onValue = { trailerTitle = it })

                    // Multi-Trailers
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Additional Trailers (${trailers.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        TextButton(onClick = {
                            trailers.add(TrailerItem(id = UUID.randomUUID().toString().take(8), title = "Trailer ${trailers.size + 1}"))
                        }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Add Trailer", fontSize = 12.sp)
                        }
                    }
                    trailers.forEachIndexed { tIdx, tr ->
                        Surface(color = MovizColors.BgElevated, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, MovizColors.Border)) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.weight(1f)) {
                                        EditorField("Label (e.g. Official Hindi)", tr.title) {
                                            trailers[tIdx] = tr.copy(title = it)
                                        }
                                    }
                                    if (type == "series") {
                                        Box(Modifier.width(70.dp)) {
                                            EditorField("S#", tr.seasonNumber?.toString().orEmpty()) {
                                                trailers[tIdx] = tr.copy(seasonNumber = it.toIntOrNull())
                                            }
                                        }
                                    }
                                    IconButton(onClick = { trailers.removeAt(tIdx) }) {
                                        Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red)
                                    }
                                }
                                EditorField("YouTube URL", tr.url) { trailers[tIdx] = tr.copy(url = it) }
                            }
                        }
                    }

                    // IMDb + Fetch
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1.4f)) { EditorField("IMDb Link / ttID", imdbLink, onValue = { imdbLink = it }) }
                        Box(Modifier.weight(0.6f)) { EditorField("Rating", imdbRating, onValue = { imdbRating = it }) }
                        OutlinedButton(onClick = {
                            onFetchImdb(imdbLink) { t, ov, rt, _ ->
                                if (title.isBlank() && !t.isNullOrBlank()) title = t
                                if (description.isBlank() && !ov.isNullOrBlank()) description = ov
                                if (runtime.isBlank() && !rt.isNullOrBlank()) runtime = rt
                            }
                        }) { Text("IMDb", fontSize = 11.sp) }
                    }

                    EditorField("Cast (comma separated)", castInput, onValue = { castInput = it })
                    EditorField("Description", description, singleLine = false, onValue = { description = it })

                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Subtitles", color = MovizColors.TextPrimary, fontSize = 13.sp)
                            Spacer(Modifier.width(6.dp))
                            Switch(checked = subtitles, onCheckedChange = { subtitles = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Upcoming", color = MovizColors.TextPrimary, fontSize = 13.sp)
                            Spacer(Modifier.width(6.dp))
                            Switch(checked = isUpcoming, onCheckedChange = { isUpcoming = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Amber))
                        }
                    }

                    // Genres
                    Text("Genres", color = MovizColors.TextSecondary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.genres.forEach { g ->
                            val sel = selectedGenres.contains(g.id)
                            FilterChip(
                                selected = sel,
                                onClick = { if (sel) selectedGenres.remove(g.id) else selectedGenres.add(g.id) },
                                label = { Text(g.name, fontSize = 11.sp) }
                            )
                        }
                    }

                    // Languages
                    Text("Languages", color = MovizColors.TextSecondary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.languages.forEach { l ->
                            val sel = selectedLangs.contains(l.id)
                            FilterChip(
                                selected = sel,
                                onClick = { if (sel) selectedLangs.remove(l.id) else selectedLangs.add(l.id) },
                                label = { Text(l.name, fontSize = 11.sp) }
                            )
                        }
                    }

                    // Print Quality
                    Text("Print Quality", color = MovizColors.TextSecondary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.qualities.forEach { q ->
                            val qColor = parseHexColorSafe(q.color, MovizColors.Amber)
                            FilterChip(
                                selected = selectedQuality == q.id,
                                onClick = { selectedQuality = if (selectedQuality == q.id) null else q.id },
                                label = { Text(q.name, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = qColor.copy(alpha = 0.25f), selectedLabelColor = qColor)
                            )
                        }
                    }

                    // MDrive / HubCloud Source Extractor
                    Surface(
                        color = MovizColors.BgElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MovizColors.Border)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("MDrive / HubCloud Link Extractor", color = MovizColors.Blue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = scraperUrl,
                                    onValueChange = { scraperUrl = it },
                                    modifier = Modifier.weight(1f),
                                    placeholder = { Text("Paste MDrive or HubCloud URL...") },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MovizColors.Blue,
                                        unfocusedBorderColor = MovizColors.Border,
                                        focusedTextColor = MovizColors.TextPrimary,
                                        unfocusedTextColor = MovizColors.TextPrimary
                                    )
                                )
                                Button(onClick = { onExtractLinks(scraperUrl) }, colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Blue)) {
                                    if (state.isExtractingLinks) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                    else Text("Extract", fontSize = 12.sp)
                                }
                            }
                            if (type == "series") {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("full_zip" to "Add to Series ZIP", "full_mkv" to "Add to Series MKV").forEach { (k, lbl) ->
                                        FilterChip(selected = scraperTarget == k, onClick = { scraperTarget = k }, label = { Text(lbl, fontSize = 11.sp) })
                                    }
                                }
                            }
                            if (state.extractedLinks.isNotEmpty()) {
                                state.extractedLinks.forEach { cand ->
                                    Surface(color = MovizColors.BgSurface, shape = RoundedCornerShape(8.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(cand.title, color = MovizColors.TextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${cand.size} ${cand.unit} • ${cand.url}", color = MovizColors.TextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            TextButton(onClick = {
                                                val def = LinkDef(
                                                    id = "ext_${System.currentTimeMillis().toString().takeLast(4)}",
                                                    name = cand.title.take(30),
                                                    url = cand.url,
                                                    size = cand.size,
                                                    unit = cand.unit
                                                )
                                                when {
                                                    type == "movie" -> movieLinks.add(def)
                                                    scraperTarget == "full_zip" -> fullSeasonZip.add(def)
                                                    scraperTarget == "full_mkv" -> fullSeasonMkv.add(def)
                                                    seasons.isNotEmpty() -> {
                                                        val last = seasons.last()
                                                        seasons[seasons.lastIndex] = last.copy(mkvLinks = last.mkvLinks + def)
                                                    }
                                                }
                                            }) {
                                                Text("+ Add", fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Movie Links OR Series Full Packs + Seasons
                    if (type == "movie") {
                        LinkListEditorSection(
                            title = "Movie Download Links (${movieLinks.size})",
                            links = movieLinks,
                            onShortenUrl = onShortenUrl,
                            onExtractDirectSize = onExtractDirectSize
                        )
                    } else {
                        LinkListEditorSection(
                            title = "Series-Level Full Season ZIP (${fullSeasonZip.size})",
                            links = fullSeasonZip,
                            onShortenUrl = onShortenUrl,
                            onExtractDirectSize = onExtractDirectSize
                        )
                        LinkListEditorSection(
                            title = "Series-Level Full Season MKV (${fullSeasonMkv.size})",
                            links = fullSeasonMkv,
                            onShortenUrl = onShortenUrl,
                            onExtractDirectSize = onExtractDirectSize
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Seasons (${seasons.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            TextButton(onClick = {
                                val nextNum = (seasons.maxOfOrNull { it.seasonNumber } ?: 0) + 1
                                seasons.add(Season(id = "s$nextNum", seasonNumber = nextNum, title = "Season $nextNum"))
                            }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Add Season")
                            }
                        }
                        seasons.forEachIndexed { idx, s ->
                            Surface(color = MovizColors.BgElevated, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, MovizColors.Border)) {
                                Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Season ${s.seasonNumber}${s.year?.let { " ($it)" } ?: ""}", color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        Text("${s.episodes.size} Ep • ${s.zipLinks.size} ZIP • ${s.mkvLinks.size} MKV${if (s.isUpcoming) " • UPCOMING" else ""}", color = MovizColors.TextMuted, fontSize = 11.sp)
                                    }
                                    IconButton(onClick = { editingSeasonIdx = idx }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit Season", tint = MovizColors.Emerald)
                                    }
                                    IconButton(onClick = { seasons.removeAt(idx) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove Season", tint = MovizColors.Red)
                                    }
                                }
                            }
                        }
                    }

                    // Quick Post-Save Flags
                    Surface(color = MovizColors.BgElevated, shape = RoundedCornerShape(10.dp)) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = addToTrending, onCheckedChange = { addToTrending = it })
                                Text("Also add to Trending collection", color = MovizColors.TextPrimary, fontSize = 12.sp)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = addToNewlyAdded, onCheckedChange = { addToNewlyAdded = it })
                                Text("Also add to Newly Added collection", color = MovizColors.TextPrimary, fontSize = 12.sp)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = notifyUsers, onCheckedChange = { notifyUsers = it })
                                Text("Send Push Notification to All Users on Publish", color = MovizColors.TextPrimary, fontSize = 12.sp)
                            }
                        }
                    }
                }

                HorizontalDivider(color = MovizColors.Border)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onClearTmdb()
                            onClearExtracted()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Cancel") }
                    Button(
                        onClick = {
                            val item = initial.copy(
                                title = title.trim(),
                                secondTitle = secondTitle.trim().ifBlank { null },
                                type = type,
                                status = status,
                                year = yearStr.toIntOrNull() ?: 2026,
                                order = orderStr.toIntOrNull() ?: initial.order,
                                releaseDate = releaseDate.trim().ifBlank { null },
                                runtime = runtime.trim().ifBlank { null },
                                country = country.trim().ifBlank { null },
                                ottPlatform = ottPlatform.trim().ifBlank { null },
                                posterUrl = posterUrl.trim(),
                                backdropUrl = backdropUrl.trim().ifBlank { null },
                                trailerUrl = trailerUrl.trim(),
                                trailerTitle = trailerTitle.trim().ifBlank { null },
                                trailers = trailers.filter { it.url.isNotBlank() },
                                sampleUrl = sampleUrl.trim().ifBlank { null },
                                imdbLink = imdbLink.trim().ifBlank { null },
                                imdbRating = imdbRating.trim().ifBlank { null },
                                description = description.trim(),
                                cast = castInput.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                subtitles = subtitles,
                                isUpcoming = isUpcoming,
                                genreIds = selectedGenres.toList(),
                                languageIds = selectedLangs.toList(),
                                qualityId = selectedQuality,
                                movieLinks = if (type == "movie") movieLinks.filter { it.url.isNotBlank() } else emptyList(),
                                fullSeasonZip = if (type == "series") fullSeasonZip.filter { it.url.isNotBlank() } else emptyList(),
                                fullSeasonMkv = if (type == "series") fullSeasonMkv.filter { it.url.isNotBlank() } else emptyList(),
                                seasons = if (type == "series") seasons.toList() else emptyList()
                            )
                            onSave(item, notifyUsers, addToTrending, addToNewlyAdded)
                        },
                        enabled = title.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) {
                        Text("Save Content", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (isAutoFillOpen) {
        AlertDialog(
            onDismissRequest = { isAutoFillOpen = false },
            containerColor = MovizColors.BgSurface,
            title = { Text("Auto-Fill from Text", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Paste formatted WhatsApp or copied catalog text below:", color = MovizColors.TextSecondary, fontSize = 12.sp)
                    OutlinedTextField(
                        value = autoFillRaw,
                        onValueChange = { autoFillRaw = it },
                        modifier = Modifier.fillMaxWidth().height(200.dp),
                        placeholder = { Text("🎬 *Title (2026)*\n🎭 Genres: Action, Thriller\n...") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MovizColors.Emerald,
                            unfocusedBorderColor = MovizColors.Border,
                            focusedTextColor = MovizColors.TextPrimary,
                            unfocusedTextColor = MovizColors.TextPrimary
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = parseAutoFillText(
                            raw = autoFillRaw,
                            defaultType = type,
                            defaultYear = yearStr.toIntOrNull() ?: 2026,
                            genres = state.genres,
                            languages = state.languages,
                            qualities = state.qualities
                        )
                        parsed.title?.let { title = it }
                        parsed.year?.let { yearStr = it.toString() }
                        parsed.type?.let { type = it }
                        parsed.description?.let { description = it }
                        if (parsed.cast.isNotEmpty()) castInput = parsed.cast.joinToString(", ")
                        parsed.imdbLink?.let { imdbLink = it }
                        parsed.trailerUrl?.let { trailerUrl = it }
                        parsed.sampleUrl?.let { sampleUrl = it }
                        parsed.posterUrl?.let { posterUrl = it }
                        parsed.releaseDate?.let { releaseDate = it }
                        if (parsed.genreIds.isNotEmpty()) { selectedGenres.clear(); selectedGenres.addAll(parsed.genreIds) }
                        if (parsed.languageIds.isNotEmpty()) { selectedLangs.clear(); selectedLangs.addAll(parsed.languageIds) }
                        parsed.qualityId?.let { selectedQuality = it }
                        if (parsed.movieLinks.isNotEmpty()) { movieLinks.clear(); movieLinks.addAll(parsed.movieLinks) }
                        if (parsed.seasons.isNotEmpty()) { seasons.clear(); seasons.addAll(parsed.seasons) }
                        autoFillRaw = ""
                        isAutoFillOpen = false
                    },
                    enabled = autoFillRaw.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) { Text("Parse & Fill") }
            },
            dismissButton = { TextButton(onClick = { isAutoFillOpen = false }) { Text("Cancel") } }
        )
    }

    val sIdx = editingSeasonIdx
    if (sIdx != null && sIdx in seasons.indices) {
        SeasonEditorDialog(
            season = seasons[sIdx],
            onDismiss = { editingSeasonIdx = null },
            onShortenUrl = onShortenUrl,
            onExtractDirectSize = onExtractDirectSize,
            onSave = { updatedSeason ->
                seasons[sIdx] = updatedSeason
                editingSeasonIdx = null
            }
        )
    }
}

@Composable
private fun LinkListEditorSection(
    title: String,
    links: MutableList<LinkDef>,
    onShortenUrl: (String, (String) -> Unit) -> Unit,
    onExtractDirectSize: (String, (String, String?, String?) -> Unit) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        TextButton(onClick = {
            links.add(LinkDef(id = UUID.randomUUID().toString().take(8), name = "720p WEB-DL", unit = "MB"))
        }) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Text("Add Link", fontSize = 12.sp)
        }
    }
    links.forEachIndexed { idx, l ->
        Surface(color = MovizColors.BgElevated, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, MovizColors.Border)) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { EditorField("Label (480p/720p/1080p)", l.name) { links[idx] = l.copy(name = it) } }
                    Box(Modifier.width(70.dp)) { EditorField("Size", l.size) { links[idx] = l.copy(size = it) } }
                    FilterChip(
                        selected = l.unit.equals("GB", true),
                        onClick = { links[idx] = l.copy(unit = if (l.unit.equals("GB", true)) "MB" else "GB") },
                        label = { Text(l.unit.ifBlank { "MB" }, fontSize = 11.sp) }
                    )
                    IconButton(onClick = { links.removeAt(idx) }) { Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { EditorField("Download URL", l.url) { links[idx] = l.copy(url = it) } }
                    IconButton(onClick = {
                        onExtractDirectSize(l.url) { resolvedUrl, size, unit ->
                            links[idx] = links[idx].copy(
                                url = resolvedUrl,
                                size = size ?: links[idx].size,
                                unit = unit ?: links[idx].unit
                            )
                        }
                    }) { Icon(Icons.Default.AutoAwesome, contentDescription = "Extract Size", tint = MovizColors.Amber) }
                    IconButton(onClick = { onShortenUrl(l.url) { short -> links[idx] = links[idx].copy(url = short) } }) {
                        Icon(Icons.Default.Compress, contentDescription = "TinyURL", tint = MovizColors.Blue)
                    }
                }
            }
        }
    }
}

@Composable
private fun SeasonEditorDialog(
    season: Season,
    onDismiss: () -> Unit,
    onShortenUrl: (String, (String) -> Unit) -> Unit,
    onExtractDirectSize: (String, (String, String?, String?) -> Unit) -> Unit,
    onSave: (Season) -> Unit
) {
    var numStr by remember { mutableStateOf(season.seasonNumber.toString()) }
    var title by remember { mutableStateOf(season.title) }
    var yearStr by remember { mutableStateOf(season.year?.toString().orEmpty()) }
    var airDate by remember { mutableStateOf(season.airDate.orEmpty()) }
    var isUpcoming by remember { mutableStateOf(season.isUpcoming) }
    var trailerUrl by remember { mutableStateOf(season.trailerUrl) }
    var folderLink by remember { mutableStateOf(season.folderLink) }
    var isFullMkv by remember { mutableStateOf(season.isFullSeasonMkv) }
    val zipLinks = remember { mutableStateListOf<LinkDef>().apply { addAll(season.zipLinks) } }
    val mkvLinks = remember { mutableStateListOf<LinkDef>().apply { addAll(season.mkvLinks) } }
    val episodes = remember { mutableStateListOf<Episode>().apply { addAll(season.episodes) } }
    var editingEpIdx by remember { mutableStateOf<Int?>(null) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Edit Season ${season.seasonNumber}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null, tint = MovizColors.TextSecondary) }
                }
                HorizontalDivider(color = MovizColors.Border)
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(0.5f)) { EditorField("S#", numStr) { numStr = it } }
                        Box(Modifier.weight(1.3f)) { EditorField("Title", title) { title = it } }
                        Box(Modifier.weight(0.7f)) { EditorField("Year", yearStr) { yearStr = it } }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) { EditorField("Air Date (YYYY-MM-DD)", airDate) { airDate = it } }
                        Box(Modifier.weight(1f)) { EditorField("Trailer URL", trailerUrl) { trailerUrl = it } }
                    }
                    EditorField("Folder Link", folderLink) { folderLink = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Full MKV Pack", color = MovizColors.TextPrimary, fontSize = 12.sp)
                            Spacer(Modifier.width(4.dp))
                            Switch(checked = isFullMkv, onCheckedChange = { isFullMkv = it })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Upcoming", color = MovizColors.Amber, fontSize = 12.sp)
                            Spacer(Modifier.width(4.dp))
                            Switch(checked = isUpcoming, onCheckedChange = { isUpcoming = it })
                        }
                    }

                    LinkListEditorSection("ZIP Links (${zipLinks.size})", zipLinks, onShortenUrl, onExtractDirectSize)
                    LinkListEditorSection("MKV Links (${mkvLinks.size})", mkvLinks, onShortenUrl, onExtractDirectSize)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Episodes (${episodes.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        TextButton(onClick = {
                            val nextNum = (episodes.maxOfOrNull { it.episodeNumber } ?: 0) + 1
                            episodes.add(Episode(id = "e$nextNum", episodeNumber = nextNum, title = "Episode $nextNum"))
                        }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Add Episode")
                        }
                    }
                    episodes.forEachIndexed { idx, ep ->
                        Surface(color = MovizColors.BgElevated, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, MovizColors.Border)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("E${ep.episodeNumber}: ${ep.title.ifBlank { "Untitled" }}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                    Text("${ep.links.size} links${if (ep.isUpcoming) " • UPCOMING" else ""}${ep.airDate?.let { " • $it" }.orEmpty()}", color = MovizColors.TextMuted, fontSize = 11.sp)
                                }
                                IconButton(onClick = { editingEpIdx = idx }) { Icon(Icons.Default.Edit, contentDescription = null, tint = MovizColors.Emerald) }
                                IconButton(onClick = { episodes.removeAt(idx) }) { Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red) }
                            }
                        }
                    }
                }
                HorizontalDivider(color = MovizColors.Border)
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                    Button(
                        onClick = {
                            onSave(
                                season.copy(
                                    seasonNumber = numStr.toIntOrNull() ?: season.seasonNumber,
                                    title = title.trim(),
                                    year = yearStr.toIntOrNull(),
                                    airDate = airDate.trim().ifBlank { null },
                                    isUpcoming = isUpcoming,
                                    trailerUrl = trailerUrl.trim(),
                                    folderLink = folderLink.trim(),
                                    isFullSeasonMkv = isFullMkv,
                                    zipLinks = zipLinks.filter { it.url.isNotBlank() },
                                    mkvLinks = mkvLinks.filter { it.url.isNotBlank() },
                                    episodes = episodes.toList()
                                )
                            )
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) { Text("Done", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }

    val epIdx = editingEpIdx
    if (epIdx != null && epIdx in episodes.indices) {
        EpisodeEditorDialog(
            episode = episodes[epIdx],
            onDismiss = { editingEpIdx = null },
            onShortenUrl = onShortenUrl,
            onExtractDirectSize = onExtractDirectSize,
            onSave = { updatedEp ->
                episodes[epIdx] = updatedEp
                editingEpIdx = null
            }
        )
    }
}

@Composable
private fun EpisodeEditorDialog(
    episode: Episode,
    onDismiss: () -> Unit,
    onShortenUrl: (String, (String) -> Unit) -> Unit,
    onExtractDirectSize: (String, (String, String?, String?) -> Unit) -> Unit,
    onSave: (Episode) -> Unit
) {
    var numStr by remember { mutableStateOf(episode.episodeNumber.toString()) }
    var title by remember { mutableStateOf(episode.title) }
    var duration by remember { mutableStateOf(episode.duration) }
    var airDate by remember { mutableStateOf(episode.airDate.orEmpty()) }
    var isUpcoming by remember { mutableStateOf(episode.isUpcoming) }
    var desc by remember { mutableStateOf(episode.description) }
    val links = remember { mutableStateListOf<LinkDef>().apply { addAll(episode.links) } }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MovizColors.BgSurface,
        title = { Text("Edit Episode ${episode.episodeNumber}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(0.5f)) { EditorField("Ep #", numStr) { numStr = it } }
                    Box(Modifier.weight(1.2f)) { EditorField("Duration", duration) { duration = it } }
                }
                EditorField("Episode Title", title) { title = it }
                EditorField("Air Date (YYYY-MM-DD)", airDate) { airDate = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Upcoming Episode", color = MovizColors.Amber, fontSize = 12.sp)
                    Spacer(Modifier.width(8.dp))
                    Switch(checked = isUpcoming, onCheckedChange = { isUpcoming = it })
                }
                EditorField("Description", desc, singleLine = false) { desc = it }
                LinkListEditorSection("Episode Links (${links.size})", links, onShortenUrl, onExtractDirectSize)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        episode.copy(
                            episodeNumber = numStr.toIntOrNull() ?: episode.episodeNumber,
                            title = title.trim(),
                            duration = duration.trim(),
                            airDate = airDate.trim().ifBlank { null },
                            isUpcoming = isUpcoming,
                            description = desc.trim(),
                            links = links.filter { it.url.isNotBlank() }
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
            ) { Text("Save Episode", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun EditorField(label: String, value: String, singleLine: Boolean = true, onValue: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValue,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label, fontSize = 12.sp) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MovizColors.Emerald,
            unfocusedBorderColor = MovizColors.Border,
            focusedTextColor = MovizColors.TextPrimary,
            unfocusedTextColor = MovizColors.TextPrimary
        )
    )
}

// ==================== ADJUST CONTENTS ORDER MODAL ====================

@Composable
fun AdjustContentsDialog(
    contentList: List<ContentItem>,
    qualities: List<Quality>,
    onDismiss: () -> Unit,
    onSaveOrders: (List<ContentItem>, () -> Unit) -> Unit
) {
    val items = remember(contentList) {
        mutableStateListOf<ContentItem>().apply {
            addAll(contentList.sortedWith(compareByDescending<ContentItem> { it.order }.thenByDescending { it.createdAt }))
        }
    }
    var query by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }

    fun normalizeAndSort() {
        val sorted = items.sortedByDescending { it.order }.toMutableList()
        for (i in sorted.size - 2 downTo 0) {
            if (sorted[i].order <= sorted[i + 1].order) {
                sorted[i] = sorted[i].copy(order = sorted[i + 1].order + 1)
            }
        }
        items.clear()
        items.addAll(sorted)
    }

    val visible = remember(items.toList(), query) {
        val q = query.trim().lowercase(Locale.US)
        if (q.isBlank()) items.toList()
        else items.filter { it.title.lowercase(Locale.US).contains(q) || it.year.toString().contains(q) }
    }

    Dialog(onDismissRequest = { if (!isSaving) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize().padding(10.dp), shape = RoundedCornerShape(18.dp), color = MovizColors.BgSurface) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Adjust Contents Order", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("${items.size} items sorted high-to-low", color = MovizColors.TextMuted, fontSize = 11.sp)
                    }
                    IconButton(onClick = { if (!isSaving) onDismiss() }) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = MovizColors.TextSecondary)
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                    placeholder = { Text("Search title or year...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MovizColors.Emerald,
                        unfocusedBorderColor = MovizColors.Border,
                        focusedTextColor = MovizColors.TextPrimary,
                        unfocusedTextColor = MovizColors.TextPrimary
                    )
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(visible.take(150), key = { _, item -> item.id }) { idx, item ->
                        val qName = qualities.find { it.id == item.qualityId }?.name
                        Surface(color = MovizColors.BgElevated, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, MovizColors.Border)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("#${idx + 1}", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                if (item.posterUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = item.posterUrl,
                                        contentDescription = null,
                                        modifier = Modifier.size(34.dp, 48.dp).clip(RoundedCornerShape(6.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${item.type.uppercase()} • ${item.year}${qName?.let { " • $it" }.orEmpty()}", color = MovizColors.TextMuted, fontSize = 10.sp)
                                }
                                OutlinedTextField(
                                    value = item.order.toString(),
                                    onValueChange = { raw ->
                                        val nextOrd = raw.toIntOrNull() ?: return@OutlinedTextField
                                        val globalIdx = items.indexOfFirst { it.id == item.id }
                                        if (globalIdx >= 0) {
                                            items[globalIdx] = items[globalIdx].copy(order = nextOrd)
                                        }
                                    },
                                    modifier = Modifier.width(72.dp),
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MovizColors.Emerald,
                                        unfocusedBorderColor = MovizColors.Border,
                                        focusedTextColor = MovizColors.TextPrimary,
                                        unfocusedTextColor = MovizColors.TextPrimary
                                    )
                                )
                                Column {
                                    IconButton(
                                        onClick = {
                                            val gi = items.indexOfFirst { it.id == item.id }
                                            if (gi > 0) {
                                                val prev = items[gi - 1]
                                                val cur = items[gi]
                                                items[gi - 1] = cur.copy(order = prev.order)
                                                items[gi] = prev.copy(order = cur.order)
                                            }
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) { Icon(Icons.Default.ArrowUpward, contentDescription = "Up", tint = MovizColors.TextSecondary, modifier = Modifier.size(16.dp)) }
                                    IconButton(
                                        onClick = {
                                            val gi = items.indexOfFirst { it.id == item.id }
                                            if (gi in 0 until items.lastIndex) {
                                                val nxt = items[gi + 1]
                                                val cur = items[gi]
                                                items[gi + 1] = cur.copy(order = nxt.order)
                                                items[gi] = nxt.copy(order = cur.order)
                                            }
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) { Icon(Icons.Default.ArrowDownward, contentDescription = "Down", tint = MovizColors.TextSecondary, modifier = Modifier.size(16.dp)) }
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = MovizColors.Border)
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { normalizeAndSort() }) {
                        Text("Normalize", fontSize = 12.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(onClick = { if (!isSaving) onDismiss() }) { Text("Cancel") }
                    Button(
                        onClick = {
                            isSaving = true
                            normalizeAndSort()
                            onSaveOrders(items.toList()) {
                                isSaving = false
                                onDismiss()
                            }
                        },
                        enabled = !isSaving,
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) {
                        if (isSaving) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF022C22))
                        else Text("Save Orders", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ==================== MERGE CONTENTS MODAL ====================

@Composable
fun MergeContentDialog(
    itemsToMerge: List<ContentItem>,
    onDismiss: () -> Unit,
    onConfirmMerge: (List<ContentItem>, String, Int, () -> Unit) -> Unit
) {
    val first = itemsToMerge.firstOrNull() ?: return
    var finalTitle by remember { mutableStateOf(first.title) }
    var finalYearStr by remember { mutableStateOf(first.year.toString()) }
    var isMerging by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isMerging) onDismiss() },
        containerColor = MovizColors.BgSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.MergeType, contentDescription = null, tint = MovizColors.Purple)
                Text("Merge ${itemsToMerge.size} Items", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Links, genres, cast, and seasons will be deduplicated & combined into the oldest record; duplicates will be removed.", color = MovizColors.TextSecondary, fontSize = 12.sp)
                EditorField("Final Title", finalTitle) { finalTitle = it }
                EditorField("Final Year", finalYearStr) { finalYearStr = it }
                itemsToMerge.forEach { c ->
                    Text("• ${c.title} (${c.year}) [${c.status}]", color = MovizColors.TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    isMerging = true
                    onConfirmMerge(itemsToMerge, finalTitle, finalYearStr.toIntOrNull() ?: first.year) {
                        isMerging = false
                        onDismiss()
                    }
                },
                enabled = !isMerging && finalTitle.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Purple)
            ) {
                Text(if (isMerging) "Merging..." else "Merge All", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = { if (!isMerging) onDismiss() }) { Text("Cancel") } }
    )
}

// ==================== TELEGRAM DOWNLOAD MODAL ====================

@Composable
fun TelegramDownloadDialog(
    content: ContentItem,
    onResolveTelegram: (String, (Result<String>) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var resolvingUrl by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val links = remember(content) {
        val out = mutableListOf<Pair<String, LinkDef>>()
        content.movieLinks.forEach { if (it.url.isNotBlank()) out.add("Movie" to it) }
        content.fullSeasonZip.forEach { if (it.url.isNotBlank()) out.add("Full ZIP" to it) }
        content.fullSeasonMkv.forEach { if (it.url.isNotBlank()) out.add("Full MKV" to it) }
        content.seasons.forEach { s ->
            s.zipLinks.forEach { if (it.url.isNotBlank()) out.add("S${s.seasonNumber} ZIP" to it) }
            s.mkvLinks.forEach { if (it.url.isNotBlank()) out.add("S${s.seasonNumber} MKV" to it) }
            s.episodes.forEach { ep ->
                ep.links.forEach { if (it.url.isNotBlank()) out.add("S${s.seasonNumber}E${ep.episodeNumber}" to it) }
            }
        }
        out
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MovizColors.BgSurface,
        title = { Text("Telegram Download • ${content.title}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (errorMsg != null) {
                    Text(errorMsg!!, color = MovizColors.Red, fontSize = 12.sp)
                }
                if (links.isEmpty()) {
                    Text("No links available on this item.", color = MovizColors.TextMuted, fontSize = 13.sp)
                }
                links.forEach { (loc, l) ->
                    Surface(color = MovizColors.BgElevated, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, MovizColors.Border)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("$loc • ${l.name.ifBlank { "Link" }}", color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text("${l.size}${l.unit} • ${l.url}", color = MovizColors.TextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = {
                                    resolvingUrl = l.url
                                    errorMsg = null
                                    onResolveTelegram(l.url) { res ->
                                        resolvingUrl = null
                                        res.onSuccess { tgUrl ->
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(tgUrl)))
                                            }.onFailure {
                                                clipboard.setText(AnnotatedString(tgUrl))
                                                errorMsg = "Copied Telegram URL (no handler found)"
                                            }
                                        }.onFailure { err ->
                                            errorMsg = err.message ?: "Resolve failed"
                                        }
                                    }
                                },
                                enabled = resolvingUrl == null,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Blue)
                            ) {
                                if (resolvingUrl == l.url) CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Color.White)
                                else Text("Open TG", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

// ==================== CONTENT SHARE (WHATSAPP / STANDARD) MODAL ====================

@Composable
fun ContentShareDialog(
    content: ContentItem,
    initialMode: String, // "whatsapp" | "standard"
    onPrepareShare: (ContentItem, String, List<Int>?, (String?, String?) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val selectedSeasons = remember { mutableStateListOf<Int>().apply { addAll(content.seasons.map { it.seasonNumber }) } }
    var isGenerating by remember { mutableStateOf(false) }
    var generatedText by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun generateNow(mode: String) {
        isGenerating = true
        errorMsg = null
        val seasonsArg = if (content.type == "series" && content.seasons.isNotEmpty()) selectedSeasons.toList() else null
        onPrepareShare(content, mode, seasonsArg) { txt, err ->
            isGenerating = false
            if (err != null) errorMsg = err else generatedText = txt
        }
    }

    LaunchedEffect(content.id, initialMode) {
        if (content.type != "series" || content.seasons.size <= 1) {
            generateNow(initialMode)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MovizColors.BgSurface,
        title = {
            Text(
                if (initialMode == "whatsapp") "WhatsApp Share • ${content.title}" else "Share • ${content.title}",
                color = MovizColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        },
        text = {
            Column(modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (content.type == "series" && content.seasons.size > 1) {
                    Text("Select Seasons to include:", color = MovizColors.TextSecondary, fontSize = 12.sp)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        content.seasons.forEach { s ->
                            val sel = selectedSeasons.contains(s.seasonNumber)
                            FilterChip(
                                selected = sel,
                                onClick = { if (sel) selectedSeasons.remove(s.seasonNumber) else selectedSeasons.add(s.seasonNumber) },
                                label = { Text("S${s.seasonNumber}") }
                            )
                        }
                    }
                    Button(
                        onClick = { generateNow(initialMode) },
                        enabled = !isGenerating && selectedSeasons.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) { Text(if (isGenerating) "Extracting & Shortening..." else "Generate Share Text") }
                }
                if (isGenerating) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MovizColors.Emerald)
                        Text("Extracting direct links & shortening URLs...", color = MovizColors.TextSecondary, fontSize = 12.sp)
                    }
                }
                if (errorMsg != null) Text(errorMsg!!, color = MovizColors.Red, fontSize = 12.sp)
                if (generatedText != null) {
                    OutlinedTextField(
                        value = generatedText!!,
                        onValueChange = { generatedText = it },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 300.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MovizColors.Emerald,
                            unfocusedBorderColor = MovizColors.Border,
                            focusedTextColor = MovizColors.TextPrimary,
                            unfocusedTextColor = MovizColors.TextPrimary
                        )
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!generatedText.isNullOrBlank()) {
                    OutlinedButton(onClick = {
                        clipboard.setText(AnnotatedString(generatedText!!))
                    }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy")
                    }
                    Button(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, generatedText)
                                if (initialMode == "whatsapp") setPackage("com.whatsapp")
                            }
                            runCatching { context.startActivity(sendIntent) }.onFailure {
                                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, generatedText)
                                }, "Share Content"))
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Send")
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

// ==================== EMAIL & PUSH ALERT MODALS ====================

@Composable
fun ContentEmailAlertDialog(
    content: ContentItem,
    onSendEmailAlert: (ContentItem, String, (Boolean, String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var customMsg by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var resultMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSending) onDismiss() },
        containerColor = MovizColors.BgSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Email, contentDescription = null, tint = MovizColors.Blue)
                Text("Email Release Alert", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Send Watch Now email notification for \"${content.title} (${content.year})\" to top 50 least-recently-active eligible users.", color = MovizColors.TextSecondary, fontSize = 12.sp)
                EditorField("Custom Message (optional)", customMsg, singleLine = false) { customMsg = it }
                if (resultMsg != null) Text(resultMsg!!, color = MovizColors.Emerald, fontSize = 12.sp)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    isSending = true
                    onSendEmailAlert(content, customMsg) { ok, msg ->
                        isSending = false
                        resultMsg = msg
                        if (ok) onDismiss()
                    }
                },
                enabled = !isSending,
                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Blue)
            ) {
                Text(if (isSending) "Sending..." else "Send Email Alert", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = { if (!isSending) onDismiss() }) { Text("Cancel") } }
    )
}

@Composable
fun ContentPushNotifyDialog(
    content: ContentItem,
    onSendPush: (title: String, body: String, posterUrl: String?, contentId: String, contentType: String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("New Release: ${content.title}") }
    var body by remember { mutableStateOf("Now streaming (${content.year}). Tap to watch or download!") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MovizColors.BgSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Notifications, contentDescription = null, tint = MovizColors.Amber)
                Text("Push Notification", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EditorField("Notification Title", title) { title = it }
                EditorField("Notification Body", body, singleLine = false) { body = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSendPush(title.trim(), body.trim(), content.posterUrl.ifBlank { null }, content.id, content.type)
                    onDismiss()
                },
                enabled = title.isNotBlank() && body.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
            ) { Text("Send Push", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// ==================== SINGLE CONTENT LINK CHECKER MODAL ====================

@Composable
fun SingleContentLinkCheckerDialog(
    content: ContentItem,
    onCheckUrlsHealth: (List<String>, Boolean, (Result<Map<String, BatchLinkHealthItem>>) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val selectedSeasons = remember { mutableStateListOf<Int>().apply { addAll(content.seasons.map { it.seasonNumber }) } }
    var isChecking by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<Pair<String, BatchLinkHealthItem?>>>(emptyList()) }

    fun collectLabeledLinks(): List<Pair<String, LinkDef>> {
        val out = mutableListOf<Pair<String, LinkDef>>()
        if (content.type == "movie") {
            content.movieLinks.forEach { if (it.url.isNotBlank()) out.add("Movie • ${it.name}" to it) }
        } else {
            content.fullSeasonZip.forEach { if (it.url.isNotBlank()) out.add("Full ZIP • ${it.name}" to it) }
            content.fullSeasonMkv.forEach { if (it.url.isNotBlank()) out.add("Full MKV • ${it.name}" to it) }
            content.seasons.filter { selectedSeasons.contains(it.seasonNumber) }.forEach { s ->
                s.zipLinks.forEach { if (it.url.isNotBlank()) out.add("S${s.seasonNumber} ZIP • ${it.name}" to it) }
                s.mkvLinks.forEach { if (it.url.isNotBlank()) out.add("S${s.seasonNumber} MKV • ${it.name}" to it) }
                s.episodes.forEach { ep ->
                    ep.links.forEach { if (it.url.isNotBlank()) out.add("S${s.seasonNumber}E${ep.episodeNumber} • ${it.name}" to it) }
                }
            }
        }
        return out
    }

    fun runCheck() {
        val labeled = collectLabeledLinks()
        val urls = labeled.map { it.second.url }.distinct()
        if (urls.isEmpty()) {
            errorMsg = "No URLs selected to check"
            return
        }
        isChecking = true
        errorMsg = null
        onCheckUrlsHealth(urls, true) { res ->
            isChecking = false
            res.onSuccess { map ->
                results = labeled.map { (lbl, l) -> lbl to map[l.url] }
            }.onFailure { err ->
                errorMsg = err.message ?: "Link check failed"
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MovizColors.BgSurface,
        title = { Text("Check Links • ${content.title}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(modifier = Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (content.type == "series" && content.seasons.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        content.seasons.forEach { s ->
                            val sel = selectedSeasons.contains(s.seasonNumber)
                            FilterChip(
                                selected = sel,
                                onClick = { if (sel) selectedSeasons.remove(s.seasonNumber) else selectedSeasons.add(s.seasonNumber) },
                                label = { Text("S${s.seasonNumber}") }
                            )
                        }
                    }
                }
                Button(
                    onClick = { runCheck() },
                    enabled = !isChecking,
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) {
                    if (isChecking) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF022C22))
                    else Text("Scan Links Now", fontWeight = FontWeight.Bold)
                }
                if (errorMsg != null) Text(errorMsg!!, color = MovizColors.Red, fontSize = 12.sp)
                results.forEach { (lbl, h) ->
                    val ok = h?.ok == true
                    Surface(color = MovizColors.BgElevated, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, if (ok) MovizColors.Emerald.copy(0.4f) else MovizColors.Red.copy(0.4f))) {
                        Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                if (ok) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = if (ok) MovizColors.Emerald else MovizColors.Red,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(lbl, color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    "${h?.statusLabel ?: "UNKNOWN"} ${h?.fileSizeText?.let { "($it) " }.orEmpty()}• ${h?.message.orEmpty()}",
                                    color = MovizColors.TextMuted,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

// ==================== QUALITY UPGRADE ALERTS MODAL ====================

@Composable
fun QualityUpgradeAlertsDialog(
    contentList: List<ContentItem>,
    qualities: List<Quality>,
    onEditContent: (ContentItem) -> Unit,
    onDismiss: () -> Unit
) {
    var filterMode by remember { mutableStateOf("low") } // low | all
    val candidates = remember(contentList, qualities, filterMode) {
        contentList.filter { c ->
            val qName = qualities.find { it.id == c.qualityId }?.name.orEmpty()
            val isLow = isLowPrintText(qName) ||
                isLowPrintText(c.title) ||
                isLowPrintText(c.secondTitle.orEmpty()) ||
                c.movieLinks.any { isLowPrintText(it.name) || isLowPrintText(it.url) }
            filterMode == "all" || isLow
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize().padding(12.dp), shape = RoundedCornerShape(18.dp), color = MovizColors.BgSurface) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Quality Upgrade Alerts", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("${candidates.size} low-print / upgrade candidates", color = MovizColors.TextMuted, fontSize = 11.sp)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null, tint = MovizColors.TextSecondary) }
                }
                Row(modifier = Modifier.padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = filterMode == "low", onClick = { filterMode = "low" }, label = { Text("CAM / PreDVD / Low Print") })
                    FilterChip(selected = filterMode == "all", onClick = { filterMode = "all" }, label = { Text("All Catalog") })
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(candidates, key = { it.id }) { c ->
                        val qName = qualities.find { it.id == c.qualityId }?.name ?: "No Quality"
                        Surface(color = MovizColors.BgElevated, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, MovizColors.Border)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (c.posterUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = c.posterUrl,
                                        contentDescription = null,
                                        modifier = Modifier.size(40.dp, 56.dp).clip(RoundedCornerShape(6.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${c.title} (${c.year})", color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("Current Print: $qName", color = MovizColors.Amber, fontSize = 11.sp)
                                }
                                Button(
                                    onClick = {
                                        onDismiss()
                                        onEditContent(c)
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                                ) {
                                    Text("Upgrade / Edit", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== GITHUB SYNC & BATCH TMDB ENRICH DIALOGS ====================

@Composable
fun GithubSyncDialog(
    onTriggerGithubExport: (repo: String, pat: String, (Boolean, String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("moviznow_admin_prefs", Context.MODE_PRIVATE) }
    var repo by remember { mutableStateOf(prefs.getString("github_repo", "asmatn628-dev/App-MovizNow") ?: "asmatn628-dev/App-MovizNow") }
    var pat by remember { mutableStateOf(prefs.getString("github_pat", "") ?: "") }
    var isTriggering by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isTriggering) onDismiss() },
        containerColor = MovizColors.BgSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.CloudSync, contentDescription = null, tint = MovizColors.Emerald)
                Text("GitHub Daily Export Sync", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Triggers .github/workflows/daily-export.yml dispatch on main branch.", color = MovizColors.TextSecondary, fontSize = 12.sp)
                EditorField("Repository (owner/repo)", repo) { repo = it }
                EditorField("GitHub Personal Access Token", pat) { pat = it }
                if (statusMsg != null) Text(statusMsg!!, color = MovizColors.Emerald, fontSize = 12.sp)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    prefs.edit().putString("github_repo", repo.trim()).putString("github_pat", pat.trim()).apply()
                    isTriggering = true
                    onTriggerGithubExport(repo, pat) { ok, msg ->
                        isTriggering = false
                        statusMsg = msg
                        if (ok) onDismiss()
                    }
                },
                enabled = !isTriggering && repo.isNotBlank() && pat.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
            ) {
                Text(if (isTriggering) "Triggering..." else "Trigger Workflow", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = { if (!isTriggering) onDismiss() }) { Text("Cancel") } }
    )
}

@Composable
fun BatchTmdbEnrichDialog(
    items: List<ContentItem>,
    onStartEnrich: (List<ContentItem>, (Int, Int, String) -> Unit, (Int) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var running by remember { mutableStateOf(false) }
    var done by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(items.size) }
    var currentTitle by remember { mutableStateOf("") }
    var completedCount by remember { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = { if (!running) onDismiss() },
        containerColor = MovizColors.BgSurface,
        title = { Text("Batch TMDB Auto-Enrich (${items.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Fills missing description, poster, backdrop, trailer, IMDb link/rating, runtime, country, cast, genres, and series seasons/episodes from TMDB.",
                    color = MovizColors.TextSecondary,
                    fontSize = 12.sp
                )
                if (running || completedCount != null) {
                    LinearProgressIndicator(
                        progress = { if (total > 0) done.toFloat() / total else 0f },
                        modifier = Modifier.fillMaxWidth(),
                        color = MovizColors.Emerald
                    )
                    Text("$done / $total • $currentTitle", color = MovizColors.TextPrimary, fontSize = 12.sp)
                    completedCount?.let {
                        Text("Finished! Enriched $it item(s).", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        },
        confirmButton = {
            if (completedCount == null) {
                Button(
                    onClick = {
                        running = true
                        onStartEnrich(items, { d, t, cur ->
                            done = d; total = t; currentTitle = cur
                        }) { cnt ->
                            running = false
                            completedCount = cnt
                        }
                    },
                    enabled = !running,
                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                ) {
                    Text(if (running) "Running..." else "Start Batch Enrich", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { if (!running) onDismiss() }) { Text(if (completedCount != null) "Close" else "Cancel") }
        }
    )
}
