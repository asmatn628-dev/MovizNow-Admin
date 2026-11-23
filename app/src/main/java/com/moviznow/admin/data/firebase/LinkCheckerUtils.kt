package com.moviznow.admin.data.firebase

import com.moviznow.admin.data.model.CatalogPostItem
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.ExtractedLinkCandidate
import com.moviznow.admin.data.model.Language
import com.moviznow.admin.data.model.LinkCheckCandidate
import com.moviznow.admin.data.model.LinkCheckResult
import com.moviznow.admin.data.model.Quality
import java.net.URI
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

/**
 * 1:1 Kotlin port of Web titleMatcher.ts, galleryChecker.ts, episodeAndQuality.ts,
 * linkSelector.ts, linkScanner.ts, bulkImporterWaterfall.ts, and pagination helpers.
 */
object LinkCheckerUtils {

    val QUALITY_ORDER = listOf("720p", "1080p", "480p", "2160p", "Other")
    private val CONFIRMED_QUALITIES = setOf("480p", "720p", "1080p", "2160p")

    data class ParsedTitleInfo(
        val title: String,
        val year: Int? = null,
        val season: Int? = null,
        val episode: Int? = null,
        val isEpisodeRange: Boolean = false,
        val formatted: String = ""
    )

    data class SeasonLinkSummary(
        val zipCount: Int = 0,
        val mkvCount: Int = 0,
        val episodeMap: Map<Int, Int> = emptyMap(),
        val totalLinks: Int = 0
    )

    data class MediaLinksSummary(
        val hasAnyMediaLinks: Boolean,
        val totalMediaLinksCount: Int,
        val movieLinksCount: Int,
        val seasonLinksMap: Map<Int, SeasonLinkSummary>,
        val hasHubcloud: Boolean,
        val hasPixeldrain: Boolean,
        val allUrls: List<String>
    )

    data class GalleryAvailabilityResult(
        val isAvailable: Boolean,
        val badgeLabel: String, // "Available" | "Missing"
        val reason: String? = null,
        val matchedContent: ContentItem? = null,
        val parsed: ParsedTitleInfo
    )

    data class ItemEpisodeInfo(
        val isEpisode: Boolean,
        val epNumber: Int? = null,
        val seasonNumber: Int? = null,
        val label: String = "",
        val isPack: Boolean = false
    )

    data class SeriesSelectionResult(
        val canAutoSelect: Boolean,
        val selectedIndices: List<Int> = emptyList(),
        val selectedHits: List<ExtractedLinkCandidate> = emptyList(),
        val reason: String? = null
    )

    data class ScrapedLinkItem(
        val id: String,
        val source: String,
        val sourceTitle: String? = null,
        val url: String,
        val quality: String, // "480p" | "720p" | "1080p" | "2160p" | "Other"
        val label: String,
        val rawQuality: String? = null,
        val audio: String? = null,
        val size: String? = null,
        val bytes: Long = 0L,
        val season: Int? = null,
        val episode: Int? = null,
        val isFullSeasonMkv: Boolean = false,
        val isFullSeasonZip: Boolean = false,
        val isSample: Boolean = false,
        val isHevc: Boolean = false,
        val isDual: Boolean = false,
        val status: String? = null,
        val fileName: String? = null,
        val finalUrl: String? = null,
        val hasPixeldrain: Boolean = false,
        val candidates: List<LinkCheckCandidate> = emptyList(),
        val printQualityLabel: String? = null,
        val subtitleLabel: String? = null
    )

    data class WaterfallSatisfactionStatus(
        val isSatisfied: Boolean,
        val missingReasons: List<String> = emptyList(),
        val has480pWithPixeldrain: Boolean = false,
        val has720pWithPixeldrain: Boolean = false,
        val has720pHevcWithPixeldrain: Boolean = false,
        val is720pOver145GB: Boolean = false,
        val has1080pWithPixeldrain: Boolean = false,
        val over5gb1080pFound: Boolean = false
    )

    data class DetectedLinkMetadata(
        val qualityLabel: String? = null,
        val codecLabel: String? = null,
        val audioLabel: String? = null,
        val subtitleLabel: String? = null,
        val printQualityLabel: String? = null,
        val season: Int? = null,
        val episode: Int? = null,
        val year: Int? = null,
        val isFullSeasonMkv: Boolean = false,
        val isFullSeasonZip: Boolean = false
    )

    data class ContentLocationMatch(
        val season: Int? = null,
        val episode: Int? = null,
        val isFullSeasonMkv: Boolean = false,
        val isFullSeasonZip: Boolean = false,
        val qualityLabel: String? = null,
        val linkName: String? = null,
        val locationName: String? = null
    )

    // ==================== 1. EPISODE & RANGE DETECTION ====================

    private val EP_RANGE_REGEX = Regex(
        """(?:^|[^a-zA-Z0-9]|s\d{1,2})(?:e|ep|episode)\s*0*(\d{1,4})\s*(?:-|to|&|–|—)\s*(?:(e|ep|episode)\s*0*(\d{1,4})|0*(\d{1,4})(?![a-z0-9]|p\b|k\b))""",
        RegexOption.IGNORE_CASE
    )
    private val RESOLUTION_NUMBERS = setOf(360, 480, 540, 576, 720, 1080, 1440, 2160)

    fun isEpisodeRange(source: String?): Boolean {
        if (source.isNullOrBlank()) return false
        val lower = source.lowercase(Locale.US)
        val match = EP_RANGE_REGEX.find(lower) ?: return false
        val prefixOnSecond = match.groupValues.getOrNull(2)?.isNotBlank() == true
        val endStr = match.groupValues.getOrNull(3)?.takeIf { it.isNotBlank() }
            ?: match.groupValues.getOrNull(4)?.takeIf { it.isNotBlank() }
        val endEp = endStr?.toIntOrNull() ?: return true
        if (!prefixOnSecond && endEp in RESOLUTION_NUMBERS) return false
        return true
    }

    // ==================== 2. TITLE EXTRACTION & MATCHING (titleMatcher.ts) ====================

    private val SE_COMBINED_1 = Regex("""(?:^|[^a-zA-Z0-9])s(\d+)\s*e(\d+)(?![a-z0-9])""", RegexOption.IGNORE_CASE)
    private val SE_COMBINED_2 = Regex("""season[\s._-]*(\d+)[\s._-]*episode[\s._-]*(\d+)""", RegexOption.IGNORE_CASE)
    private val SE_COMBINED_3 = Regex("""(?:^|[^a-zA-Z0-9])dl\s+(\d+)\s+(\d+)(?![a-z0-9])""", RegexOption.IGNORE_CASE)
    private val S_ONLY_REGEX = Regex("""(?:^|[^a-zA-Z0-9])(?:s(\d+)|season[\s._-]*(\d+)|ss[\s._-]*(\d+))(?![a-z0-9])""", RegexOption.IGNORE_CASE)
    private val E_ONLY_REGEX = Regex("""(?:^|[^a-zA-Z0-9])(?:e(\d+)|episode[\s._-]*(\d+)|ep[\s._-]*(\d+))(?![a-z0-9])""", RegexOption.IGNORE_CASE)

    // Precompiled hot-path regexes for extractTitleAndYear, matching, and normalization
    private val URL_STRIP_1 = Regex("""https?:?\s*//[^\s]+""", RegexOption.IGNORE_CASE)
    private val URL_STRIP_2 = Regex("""\b(?:https?|ftp|hubcloud|vcloud|hubdrive)\.[a-z]{2,6}/[^\s]+""", RegexOption.IGNORE_CASE)
    private val URL_STRIP_3 = Regex("""\b(?:drive|file)/[a-z0-9_-]+""", RegexOption.IGNORE_CASE)
    private val SAMPLE_PREFIX_REGEX = Regex("""^(?:sample|sample[-_.\s]+)""", RegexOption.IGNORE_CASE)
    private val ACTION_PREFIX_REGEX = Regex("""^(download|watch|stream|movie|series)\b\s*""", RegexOption.IGNORE_CASE)
    private val CFD_TAG_REGEX = Regex("""\b(s\.cfd|cfd|s-cfd)\b""", RegexOption.IGNORE_CASE)
    private val NON_NUMERIC_DOT_REGEX = Regex("""(?<!\d)\.(?!\d)""")
    private val MULTI_DOT_REGEX = Regex("""\.{2,}""")
    private val MULTI_UNDERSCORE_REGEX = Regex("""_+""")
    private val YEAR_EXTRACT_REGEX = Regex("""\b(19\d\d|20[0-2]\d)\b""")
    private val SE_MARKER_EXTRACT_REGEX = Regex("""\b(s\d+e\d+|s\d+|season\s*\d+|episode\s*\d+|ep\s*\d+)\b""", RegexOption.IGNORE_CASE)
    private val TRAILING_PUNCT_REGEX = Regex("""[()\[\]{}\-_.\s]+$""")
    private val TITLE_NOISE_REGEX = Regex(
        """\b(480p|720p|1080p|2160p|4k|2k|ds4k|ds-4k|hdrip|web-dl|webrip|web-?dlrip|bluray|brrip|dvdrip|hdtv|camrip|dual audio|multi audio|hindi|english|tamil|telugu|punjabi|malayalam|kannada|bengali|marathi|urdu|subtitles|esub|esubs|x264|x265|hevc|aac|ac3|eac3|dts|dd\+?|5\.1|7\.1|2\.0|5\s+1|7\s+1|2\s+0|hdhub4u(?:\.[a-z]+)?|moviesdrive(?:\.[a-z]+)?|skymovieshd(?:\.[a-z]+)?|filmygo(?:\.[a-z]+)?|filmyfly(?:\.[a-z]+)?|hubcloud(?:\.[a-z]+)?|hubdrive(?:\.[a-z]+)?|ms|mkv|mp4|zip|rar|download|full movie|movie|season \d+|s\d+e\d+|cfd|s\.cfd|s-cfd|org|cleaned?|hq|uncut|remastered|extended|directors?\s*cut|proper|dubbed|web\s*series)\b""",
        RegexOption.IGNORE_CASE
    )
    private val BRACKET_PUNCT_REGEX = Regex("""[()\[\]{}:_|-]+""")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")
    private val SEASON_NUM_STRIP_REGEX = Regex("""\b(seasons?|s)\s*[-_]?\s*\d{1,2}\b""", RegexOption.IGNORE_CASE)
    private val SITE_TAG_STRIP_REGEX = Regex("""\b(hdhub4u|moviesdrive|skymovies|filmygo|filmyfly|hubcloud|vcloud|hubdrive)\b""", RegexOption.IGNORE_CASE)
    private val MS_TAG_STRIP_REGEX = Regex("""\bms\b""", RegexOption.IGNORE_CASE)
    private val NON_ALNUM_REGEX = Regex("[^a-z0-9]")
    private val NON_ALNUM_SPACE_REGEX = Regex("[^a-z0-9\\s]")

    private val NUMERAL_RULES: List<Pair<Regex, String>> = listOf(
        Regex("""\bpart\s*one\b""") to "part 1",
        Regex("""\bpart\s*two\b""") to "part 2",
        Regex("""\bpart\s*three\b""") to "part 3",
        Regex("""\bpart\s*four\b""") to "part 4",
        Regex("""\bpart\s*five\b""") to "part 5",
        Regex("""\bchapter\s*one\b""") to "chapter 1",
        Regex("""\bchapter\s*two\b""") to "chapter 2",
        Regex("""\bchapter\s*three\b""") to "chapter 3",
        Regex("""\bchapter\s*four\b""") to "chapter 4",
        Regex("""\bchapter\s*five\b""") to "chapter 5",
        Regex("""\b(viii|8th)\b""") to "8",
        Regex("""\b(vii|7th)\b""") to "7",
        Regex("""\b(vi|6th)\b""") to "6",
        Regex("""\b(iv|4th)\b""") to "4",
        Regex("""\b(v|5th)\b""") to "5",
        Regex("""\b(iii|3rd)\b""") to "3",
        Regex("""\b(ii|2nd)\b""") to "2",
        Regex("""\b(ix|9th)\b""") to "9",
        Regex("""\b(x|10th)\b""") to "10"
    )
    private val SEQUEL_PART_REGEX = Regex("""\b(?:part|chapter|volume|vol)\s*(\d+)\b""", RegexOption.IGNORE_CASE)
    private val STANDALONE_NUM_REGEX = Regex("""\b(\d+)\b""")
    private val ARTICLES_REGEX = Regex("""\b(a|an|the)\b""", RegexOption.IGNORE_CASE)
    private val TOKEN_NOISE_REGEX = Regex(
        """\b(a|an|the|of|in|for|and|to|movie|film|series|hindi|english|tamil|telugu|kannada|malayalam|punjabi|bengali|marathi|urdu|dual|multi|audio|dubbed|org|cleaned?|hq|uncut|remastered|extended|directors?\s*cut|proper|complete|all\s*episodes|season\s*\d+|s\d+|ep\s*\d+|e\d+|full\s*movie|hdrip|webrip|web-?dl|bluray|brrip|dvdrip|hevc|x264|x265|10bit|aac|esubs?)\b""",
        RegexOption.IGNORE_CASE
    )
    private val DIGITAL_QUALITY_REGEX = Regex("""\b(web-?dl|web-?rip|hdr-?ip|hd-?rip|bluray|blu-?ray|brrip|br-?rip)\b""", RegexOption.IGNORE_CASE)
    private val HINDI_HINT_REGEX = Regex("""\b(hindi|hin|dual audio|multi audio|hindi org|hindi clean)\b""", RegexOption.IGNORE_CASE)
    private val LINE_AUDIO_REGEX = Regex("""\b(line audio|hq cam|cam audio)\b""", RegexOption.IGNORE_CASE)
    private val DS4K_REGEX = Regex("""ds\s*[-_]?\s*4k|downscaled\s*[-_]?\s*4k|4k\s*[-_]?\s*source|4k\s*[-_]?\s*remastered|ds4k|4kds""", RegexOption.IGNORE_CASE)
    private val TRUE_4K_REGEX = Regex("""\b(4k|uhd|ultra\s*hd)\b""", RegexOption.IGNORE_CASE)
    private val P480_REGEX = Regex("""\b480p?\b""", RegexOption.IGNORE_CASE)
    private val SD_REGEX = Regex("""\bsd\b""", RegexOption.IGNORE_CASE)
    private val SIZE_GB_REGEX = Regex("""(\d+(?:\.\d+)?)\s*(GB|GIB|MB|MIB|KB|KIB|TB|TIB|G|M|K|T)\b""", RegexOption.IGNORE_CASE)
    private val SIZE_BYTES_REGEX = Regex("""([\d.]+)\s*(TB|GB|MB|KB|G|M|K|Bytes|B)?""", RegexOption.IGNORE_CASE)
    private val X264_WORD_REGEX = Regex("""\bx264\b""", RegexOption.IGNORE_CASE)
    private val HYBRID_WORD_REGEX = Regex("""\bhybrid\b""", RegexOption.IGNORE_CASE)
    private val H264_HYBRID_REGEX = Regex("""\b(hybrid|h264|h\.264|h265|h\.265)\b""", RegexOption.IGNORE_CASE)
    private val HINDI_LINE_REGEX = Regex("""\bhindi\b.*?\bline\b""", RegexOption.IGNORE_CASE)
    private val SAMPLE_WORD_REGEX = Regex("""\bsample\b""", RegexOption.IGNORE_CASE)
    private val PACK_WORD_REGEX = Regex("""\b(zip|pack|batch)\b""", RegexOption.IGNORE_CASE)
    private val EP_WORD_NUM_REGEX = Regex("""\b(?:episode|ep)\s*0*(\d+)\b""", RegexOption.IGNORE_CASE)
    private val E_SHORT_NUM_REGEX = Regex("""\be\s*0*(\d+)\b""", RegexOption.IGNORE_CASE)
    private val SEASON_NUM_HIT_REGEX = Regex("""\b(?:season|s)\s*0*(\d+)\b""", RegexOption.IGNORE_CASE)
    private val EP_ANY_HIT_REGEX = Regex("""\b(?:episode|ep|e)\s*0*(\d+)\b""", RegexOption.IGNORE_CASE)
    private val SERIES_URL_REGEX = Regex("""\b(season|seasons|s\d+|series|episodes|tv-shows|tv-series)\b""", RegexOption.IGNORE_CASE)
    private val MOVIE_URL_REGEX = Regex("""\b(movie|film)\b""", RegexOption.IGNORE_CASE)
    private val SERIES_SHORT_REGEX = Regex("""\b(season|s\d+|ep\d+)\b""", RegexOption.IGNORE_CASE)
    private val PACK_FULL_REGEX = Regex("""\b(pack|zip|batch|complete|all\s*episodes|full\s*season)\b""", RegexOption.IGNORE_CASE)
    private val SEASON_PLAIN_NUM_REGEX = Regex("""\bseason\s*\d+\b""", RegexOption.IGNORE_CASE)
    private val EP_FLEX_REGEX = Regex("""\b(?:episode|ep|e)\s*[-_.]?\s*0*(\d{1,3})\b""", RegexOption.IGNORE_CASE)
    private val EP_ORDINAL_REGEX = Regex("""\b0*(\d{1,3})\s*(?:st|nd|rd|th)?\s*episode\b""", RegexOption.IGNORE_CASE)
    private val SEASON_FLEX_REGEX = Regex("""\b(?:season|s)\s*[-_.]?\s*0*(\d{1,2})\b""", RegexOption.IGNORE_CASE)

    fun extractTitleAndYear(rawTitle: String?): ParsedTitleInfo {
        if (rawTitle.isNullOrBlank()) return ParsedTitleInfo(title = "", formatted = "")
        var text = rawTitle.trim()

        // Strip URLs
        text = text
            .replace(URL_STRIP_1, " ")
            .replace(URL_STRIP_2, " ")
            .replace(URL_STRIP_3, " ")

        // Strip sample prefix and action words
        text = text.replace(SAMPLE_PREFIX_REGEX, "").trim()
        text = text.replace(ACTION_PREFIX_REGEX, "")
        text = text.replace(CFD_TAG_REGEX, " ")

        // Convert non-numeric dots to spaces (preserves 5.1, 7.1)
        text = text.replace(NON_NUMERIC_DOT_REGEX, " ")
        text = text.replace(MULTI_DOT_REGEX, " ").replace(MULTI_UNDERSCORE_REGEX, " ")

        val yearMatch = YEAR_EXTRACT_REGEX.find(text)
        val year = yearMatch?.groupValues?.getOrNull(1)?.toIntOrNull()

        val hasEpRange = isEpisodeRange(rawTitle)
        var season: Int? = null
        var episode: Int? = null

        val combMatch = if (hasEpRange) null else {
            SE_COMBINED_1.find(rawTitle) ?: SE_COMBINED_2.find(rawTitle) ?: SE_COMBINED_3.find(rawTitle)
        }
        if (combMatch != null) {
            season = combMatch.groupValues.getOrNull(1)?.toIntOrNull()
            episode = combMatch.groupValues.getOrNull(2)?.toIntOrNull()
        } else {
            val sMatch = S_ONLY_REGEX.find(rawTitle)
            val eMatch = if (hasEpRange) null else E_ONLY_REGEX.find(rawTitle)
            if (sMatch != null) {
                season = (sMatch.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() }
                    ?: sMatch.groupValues.getOrNull(2)?.takeIf { it.isNotBlank() }
                    ?: sMatch.groupValues.getOrNull(3))?.toIntOrNull()
            }
            if (eMatch != null) {
                episode = (eMatch.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() }
                    ?: eMatch.groupValues.getOrNull(2)?.takeIf { it.isNotBlank() }
                    ?: eMatch.groupValues.getOrNull(3))?.toIntOrNull()
            }
        }

        var cleanTitle = text
        val yearIndex = yearMatch?.range?.first
        val markerMatch = SE_MARKER_EXTRACT_REGEX.find(text)
        val markerIndex = markerMatch?.range?.first
        val splitIndex = when {
            yearIndex != null && markerIndex != null -> min(yearIndex, markerIndex)
            yearIndex != null -> yearIndex
            markerIndex != null -> markerIndex
            else -> null
        }

        if (splitIndex != null && splitIndex > 0) {
            val beforeSplit = text.substring(0, splitIndex).trim().replace(TRAILING_PUNCT_REGEX, "").trim()
            if (beforeSplit.length > 1) {
                cleanTitle = beforeSplit
            }
        }

        cleanTitle = cleanTitle
            .replace(TITLE_NOISE_REGEX, "")
            .replace(BRACKET_PUNCT_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()

        cleanTitle = cleanTitle
            .replace(SEASON_NUM_STRIP_REGEX, "")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()

        cleanTitle = cleanTitle
            .replace(SITE_TAG_STRIP_REGEX, "")
            .replace(MS_TAG_STRIP_REGEX, "")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()

        if (cleanTitle.isNotBlank()) {
            cleanTitle = cleanTitle.split(' ')
                .filter { it.isNotEmpty() }
                .joinToString(" ") { w ->
                    w.substring(0, 1).uppercase(Locale.US) + w.substring(1).lowercase(Locale.US)
                }
        }

        val formatted = if (year != null && cleanTitle.isNotBlank()) "$cleanTitle ($year)" else cleanTitle
        return ParsedTitleInfo(
            title = cleanTitle,
            year = year,
            season = season,
            episode = episode,
            isEpisodeRange = hasEpRange,
            formatted = formatted
        )
    }

    fun normalizeTitle(str: String): String {
        return str.lowercase(Locale.US)
            .replace("&", "and")
            .replace(NON_ALNUM_REGEX, "")
    }

    fun normalizeNumerals(str: String): String {
        var out = str.lowercase(Locale.US)
        for ((rx, repl) in NUMERAL_RULES) {
            out = out.replace(rx, repl)
        }
        return out
    }

    fun extractSequelTag(str: String): String? {
        val norm = normalizeNumerals(str)
        val partMatch = SEQUEL_PART_REGEX.find(norm)
        if (partMatch != null) return "part${partMatch.groupValues[1]}"
        val numMatch = STANDALONE_NUM_REGEX.find(norm)
        if (numMatch != null) {
            val g = numMatch.groupValues[1]
            val numVal = g.toIntOrNull()
            if (g.length < 4 || (numVal != null && numVal < 1900)) return g
        }
        return null
    }

    fun normalizeCleanForMatch(str: String): String {
        return normalizeNumerals(str)
            .lowercase(Locale.US)
            .replace("&", " and ")
            .replace(ARTICLES_REGEX, " ")
            .replace(NON_ALNUM_REGEX, "")
    }

    fun tokenizeCleanForMatch(str: String): List<String> {
        return normalizeNumerals(str)
            .lowercase(Locale.US)
            .replace("&", " and ")
            .replace(TOKEN_NOISE_REGEX, " ")
            .replace(NON_ALNUM_SPACE_REGEX, " ")
            .split(MULTI_SPACE_REGEX)
            .filter { it.isNotEmpty() }
    }

    fun levenshteinDistance(a: String, b: String): Int {
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val matrix = Array(b.length + 1) { IntArray(a.length + 1) }
        for (i in 0..b.length) matrix[i][0] = i
        for (j in 0..a.length) matrix[0][j] = j
        for (i in 1..b.length) {
            for (j in 1..a.length) {
                matrix[i][j] = if (b[i - 1] == a[j - 1]) {
                    matrix[i - 1][j - 1]
                } else {
                    minOf(matrix[i - 1][j - 1] + 1, matrix[i][j - 1] + 1, matrix[i - 1][j] + 1)
                }
            }
        }
        return matrix[b.length][a.length]
    }

    fun isPreciseTitleMatch(postCleanTitle: String?, contentRawTitle: String?): Boolean {
        if (postCleanTitle.isNullOrBlank() || contentRawTitle.isNullOrBlank()) return false
        val contentParsed = extractTitleAndYear(contentRawTitle)
        val contentCleanTitle = contentParsed.title.ifBlank { contentRawTitle }

        val normP = normalizeCleanForMatch(postCleanTitle)
        val normC = normalizeCleanForMatch(contentCleanTitle)
        if (normP.isNotEmpty() && normC.isNotEmpty() && normP == normC) return true

        val pTokens = tokenizeCleanForMatch(postCleanTitle)
        val cTokens = tokenizeCleanForMatch(contentCleanTitle)
        if (pTokens.isEmpty() || cTokens.isEmpty()) return false

        val pSeq = extractSequelTag(postCleanTitle)
        val cSeq = extractSequelTag(contentCleanTitle)
        if (pSeq != cSeq && (pSeq != null || cSeq != null)) return false

        if (pTokens.joinToString(" ") == cTokens.joinToString(" ")) return true

        if (cTokens.size == 1) {
            if (pTokens.size == 1 && pTokens[0] == cTokens[0]) return true
            if (pTokens.size == 2 && pTokens[0] == cTokens[0] && (pSeq != null || pTokens[1].toIntOrNull() != null)) {
                return pSeq == cSeq
            }
            return false
        }

        if (cTokens.size >= 2 && pTokens.size >= cTokens.size && pTokens.size - cTokens.size <= 3) {
            var cIdx = 0
            for (tok in pTokens) {
                if (tok == cTokens[cIdx]) {
                    cIdx++
                    if (cIdx == cTokens.size) break
                }
            }
            if (cIdx == cTokens.size && pSeq == cSeq) return true
        }

        if (pTokens.size == cTokens.size && normP.length >= 6 && normC.length >= 6) {
            var diffWords = 0
            for (i in pTokens.indices) {
                if (pTokens[i] != cTokens[i]) {
                    diffWords++
                    val dist = levenshteinDistance(pTokens[i], cTokens[i])
                    if (dist > 1 && (pTokens[i].length < 8 || dist > 2)) return false
                }
            }
            if (diffWords <= 1) return true
        }
        return false
    }

    fun isFlexibleTitleMatch(postCleanTitle: String?, contentRawTitle: String?): Boolean =
        isPreciseTitleMatch(postCleanTitle, contentRawTitle)

    // ==================== 3. GALLERY CHECKER (galleryChecker.ts) ====================

    fun getMediaLinksFromContent(c: ContentItem): MediaLinksSummary {
        var total = 0
        var movieCount = 0
        val allUrls = mutableListOf<String>()
        val seasonLinksMap = mutableMapOf<Int, SeasonLinkSummary>()

        c.movieLinks.forEach { l ->
            if (l.url.isNotBlank()) {
                movieCount++
                total++
                allUrls.add(l.url)
            }
        }
        c.fullSeasonZip.forEach { l ->
            if (l.url.isNotBlank()) {
                total++
                allUrls.add(l.url)
            }
        }
        c.fullSeasonMkv.forEach { l ->
            if (l.url.isNotBlank()) {
                total++
                allUrls.add(l.url)
            }
        }
        c.seasons.forEach { s ->
            val sNum = s.seasonNumber
            val zipCount = s.zipLinks.count { l ->
                if (l.url.isNotBlank()) {
                    allUrls.add(l.url); true
                } else false
            }
            val mkvCount = s.mkvLinks.count { l ->
                if (l.url.isNotBlank()) {
                    allUrls.add(l.url); true
                } else false
            }
            val episodeMap = mutableMapOf<Int, Int>()
            var epLinksTotal = 0
            s.episodes.forEach { e ->
                val elCount = e.links.count { l ->
                    if (l.url.isNotBlank()) {
                        allUrls.add(l.url); true
                    } else false
                }
                episodeMap[e.episodeNumber] = elCount
                epLinksTotal += elCount
            }
            val sTotal = zipCount + mkvCount + epLinksTotal
            seasonLinksMap[sNum] = SeasonLinkSummary(
                zipCount = zipCount,
                mkvCount = mkvCount,
                episodeMap = episodeMap,
                totalLinks = sTotal
            )
            total += sTotal
        }

        val hasPixeldrain = allUrls.any { isPixeldrainUrl(it) }
        val hasHubcloud = allUrls.any {
            val l = it.lowercase(Locale.US)
            l.contains("hubcloud") || l.contains("vcloud") || l.contains("hubdrive")
        }

        return MediaLinksSummary(
            hasAnyMediaLinks = total > 0,
            totalMediaLinksCount = total,
            movieLinksCount = movieCount,
            seasonLinksMap = seasonLinksMap,
            hasHubcloud = hasHubcloud,
            hasPixeldrain = hasPixeldrain,
            allUrls = allUrls
        )
    }

    fun buildContentTitleIndex(contentList: List<ContentItem>): Map<String, List<ContentItem>> {
        val map = mutableMapOf<String, MutableList<ContentItem>>()
        for (c in contentList) {
            if (c.title.isBlank()) continue
            val keys = buildSet {
                val p1 = extractTitleAndYear(c.title).title
                if (p1.isNotBlank()) {
                    add(normalizeTitle(p1))
                    add(normalizeCleanForMatch(p1))
                }
                add(normalizeTitle(c.title))
                val sec = c.secondTitle
                if (!sec.isNullOrBlank()) {
                    val p2 = extractTitleAndYear(sec).title
                    if (p2.isNotBlank()) {
                        add(normalizeTitle(p2))
                        add(normalizeCleanForMatch(p2))
                    }
                    add(normalizeTitle(sec))
                }
            }.filter { it.isNotBlank() }

            for (k in keys) {
                val list = map.getOrPut(k) { mutableListOf() }
                if (list.none { it.id == c.id }) list.add(c)
            }
        }
        return map
    }

    fun checkGalleryAvailability(
        postTitle: String,
        contentList: List<ContentItem>,
        qualities: List<Quality> = emptyList(),
        languages: List<Language> = emptyList(),
        titleIndex: Map<String, List<ContentItem>>? = null
    ): GalleryAvailabilityResult {
        val parsed = extractTitleAndYear(postTitle)
        if (parsed.title.isBlank()) {
            return GalleryAvailabilityResult(false, "Missing", "Unrecognized Title", null, parsed)
        }
        val normParsed = normalizeTitle(parsed.title)
        if (normParsed.isBlank()) {
            return GalleryAvailabilityResult(false, "Missing", "Unrecognized Title", null, parsed)
        }

        val normClean = normalizeCleanForMatch(parsed.title)
        var candidates: List<ContentItem> = emptyList()
        if (titleIndex != null) {
            val fromIdx = buildSet<ContentItem> {
                titleIndex[normParsed]?.let { addAll(it) }
                if (normClean.isNotBlank()) titleIndex[normClean]?.let { addAll(it) }
            }.toList()
            candidates = fromIdx
        }
        if (candidates.isEmpty()) {
            candidates = contentList.filter { c ->
                c.title.isNotBlank() && (
                    isPreciseTitleMatch(parsed.title, c.title) ||
                        (!c.secondTitle.isNullOrBlank() && isPreciseTitleMatch(parsed.title, c.secondTitle))
                    )
            }
        }

        if (candidates.isEmpty()) {
            return GalleryAvailabilityResult(false, "Missing", "Not in Gallery", null, parsed)
        }

        val matched: ContentItem? = if (parsed.year != null) {
            candidates.firstOrNull { c ->
                val candidateYears = mutableListOf<Int>()
                if (c.year > 1900) candidateYears.add(c.year)
                extractTitleAndYear(c.title).year?.let { candidateYears.add(it) }
                if (!c.secondTitle.isNullOrBlank()) {
                    extractTitleAndYear(c.secondTitle).year?.let { candidateYears.add(it) }
                }
                c.seasons.forEach { s ->
                    s.year?.let { candidateYears.add(it) }
                    if (s.title.isNotBlank()) extractTitleAndYear(s.title).year?.let { candidateYears.add(it) }
                }
                if (candidateYears.isNotEmpty()) {
                    candidateYears.any { y -> abs(y - parsed.year) <= 1 }
                } else {
                    true
                }
            } ?: return GalleryAvailabilityResult(
                false, "Missing", "Not in Gallery (Year Mismatch)", null, parsed
            )
        } else {
            candidates.firstOrNull { getMediaLinksFromContent(it).hasAnyMediaLinks } ?: candidates.firstOrNull()
        }

        if (matched == null) {
            return GalleryAvailabilityResult(false, "Missing", "Not in Gallery", null, parsed)
        }

        val mediaInfo = getMediaLinksFromContent(matched)
        if (!mediaInfo.hasAnyMediaLinks) {
            return GalleryAvailabilityResult(false, "Missing", "No Download Links in Library", matched, parsed)
        }

        val targetSeason = parsed.season
        val targetEpisode = parsed.episode
        if (targetSeason != null) {
            val sInfo = mediaInfo.seasonLinksMap[targetSeason]
            if (sInfo == null || sInfo.totalLinks == 0) {
                return GalleryAvailabilityResult(false, "Missing", "Season $targetSeason Not in Library", matched, parsed)
            }
            if (targetEpisode != null && !parsed.isEpisodeRange) {
                val epLinks = sInfo.episodeMap[targetEpisode] ?: 0
                if (epLinks == 0 && sInfo.zipCount == 0 && sInfo.mkvCount == 0) {
                    return GalleryAvailabilityResult(false, "Missing", "S$targetSeason E$targetEpisode Not in Library", matched, parsed)
                }
            }
        }

        val postHasDigitalQuality = DIGITAL_QUALITY_REGEX.containsMatchIn(postTitle)
        val libQualityName = qualities.firstOrNull { it.id == matched.qualityId }?.name.orEmpty()
        val libMovieLinksStr = matched.movieLinks.joinToString(" ") { "${it.name} ${it.url}" }
        val combinedLibInfo = "$libQualityName ${matched.title} ${matched.description} $libMovieLinksStr".lowercase(Locale.US)
        val libraryHasDigitalQuality = DIGITAL_QUALITY_REGEX.containsMatchIn(combinedLibInfo)

        if (postHasDigitalQuality && !libraryHasDigitalQuality) {
            return GalleryAvailabilityResult(
                false, "Missing",
                "Old Print in Library (${libQualityName.ifBlank { "CAM/PreDVD" }} → Upgrade: Digital)",
                matched, parsed
            )
        }

        val postHasHindi = HINDI_HINT_REGEX.containsMatchIn(postTitle)
        if (postHasHindi) {
            val libLangNames = matched.languageIds.mapNotNull { id -> languages.firstOrNull { it.id == id }?.name }
            val libHasHindi = libLangNames.any { it.contains("hindi", ignoreCase = true) } ||
                matched.title.contains("hindi", ignoreCase = true) ||
                matched.description.contains("hindi", ignoreCase = true)
            if (!libHasHindi) {
                return GalleryAvailabilityResult(false, "Missing", "Missing Hindi Audio in Library", matched, parsed)
            }
        }

        val postIsLineAudio = LINE_AUDIO_REGEX.containsMatchIn(postTitle)
        val libraryHasLineAudio = LINE_AUDIO_REGEX.containsMatchIn(combinedLibInfo)
        if (!postIsLineAudio && libraryHasLineAudio) {
            return GalleryAvailabilityResult(
                false, "Missing",
                "Clean Audio Upgrade Available (Library has Line Audio)",
                matched, parsed
            )
        }

        if (mediaInfo.hasPixeldrain && !mediaInfo.hasHubcloud) {
            return GalleryAvailabilityResult(
                false, "Missing",
                "Only Pixel Version in Library (Missing Hubcloud Links)",
                matched, parsed
            )
        }

        return GalleryAvailabilityResult(
            isAvailable = true,
            badgeLabel = "Available",
            reason = "In Gallery${if (libQualityName.isNotBlank()) " ($libQualityName)" else ""}",
            matchedContent = matched,
            parsed = parsed
        )
    }

    // ==================== 4. QUALITY, RESOLUTION, EPISODE & LOCATION (episodeAndQuality.ts + linkSelector.ts) ====================

    fun isPixeldrainUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val l = url.lowercase(Locale.US)
        return l.contains("pixeldrain") || l.contains("pixel.drain") || l.contains("pixeldra.in")
    }

    fun isDs4kOrSource4k(text: String): Boolean {
        return DS4K_REGEX.containsMatchIn(text)
    }

    fun isTrue4k(text: String): Boolean {
        val lower = text.lowercase(Locale.US)
        if (lower.contains("2160p") || lower.contains("2160")) return true
        if (isDs4kOrSource4k(lower)) return false
        return TRUE_4K_REGEX.containsMatchIn(lower)
    }

    fun parseQualityCategoryFromText(text: String?): String {
        if (text.isNullOrBlank()) return "Other"
        val lower = text.lowercase(Locale.US)
        if (lower.contains("1080p")) return "1080p"
        if (lower.contains("720p")) return "720p"
        if (lower.contains("480p") || P480_REGEX.containsMatchIn(lower) || SD_REGEX.containsMatchIn(lower)) return "480p"
        if (lower.contains("2160p") || lower.contains("2160")) return "2160p"
        if (isTrue4k(lower)) return "2160p"
        return "Other"
    }

    fun getItemQualityCategory(item: LinkCheckResult): String {
        val text = "${item.qualityLabel.orEmpty()} ${item.fileName.orEmpty()} ${item.url} ${item.finalUrl.orEmpty()} ${item.locationTag.orEmpty()}".lowercase(Locale.US)
        return parseQualityCategoryFromText(text)
    }

    fun getHitQualityCategory(h: ExtractedLinkCandidate): String {
        val text = "${h.quality.orEmpty()} ${h.rawQuality.orEmpty()} ${h.fileName.orEmpty()} ${h.title} ${h.url}".lowercase(Locale.US)
        return parseQualityCategoryFromText(text)
    }

    fun getHitResolution(h: ExtractedLinkCandidate): String {
        val cat = getHitQualityCategory(h)
        return when (cat) {
            "2160p" -> "4k"
            "1080p", "720p", "480p" -> cat
            else -> "other"
        }
    }

    fun parseSizeInGbFromText(sizeStr: String?): Double {
        if (sizeStr.isNullOrBlank()) return 0.0
        val match = SIZE_GB_REGEX.find(sizeStr) ?: return 0.0
        val valNum = match.groupValues[1].toDoubleOrNull() ?: return 0.0
        val unit = match.groupValues[2].uppercase(Locale.US)
        return when {
            unit.startsWith("T") -> valNum * 1024.0
            unit.startsWith("G") -> valNum
            unit.startsWith("M") -> valNum / 1024.0
            unit.startsWith("K") -> valNum / (1024.0 * 1024.0)
            else -> 0.0
        }
    }

    fun getHitSizeGb(h: ExtractedLinkCandidate): Double {
        if (h.bytes > 0L) return h.bytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
        if (h.size.isNotBlank() && h.unit.isNotBlank()) {
            val n = h.size.replace(",", "").toDoubleOrNull()
            if (n != null && n > 0.0) {
                return when (h.unit.uppercase(Locale.US)) {
                    "GB" -> n
                    "MB" -> n / 1024.0
                    "KB" -> n / (1024.0 * 1024.0)
                    "TB" -> n * 1024.0
                    else -> n / 1024.0
                }
            }
        }
        listOfNotNull(h.size, h.fileName, h.title, h.quality, h.rawQuality, h.url).forEach { s ->
            val gb = parseSizeInGbFromText(s)
            if (gb > 0.0) return gb
        }
        return 0.0
    }

    fun parseSizeToBytes(bytes: Long = 0L, fileSize: Long = 0L, size: String? = null, unit: String? = null, fileSizeText: String? = null): Long {
        if (bytes > 0L) return bytes
        if (fileSize > 0L) return fileSize
        val text = buildString {
            if (!size.isNullOrBlank()) {
                append(size)
                if (!unit.isNullOrBlank() && !size.contains(unit, true)) append(" $unit")
            } else if (!fileSizeText.isNullOrBlank()) {
                append(fileSizeText)
            }
        }.trim()
        if (text.isBlank()) return 0L
        val m = SIZE_BYTES_REGEX.find(text) ?: return 0L
        val num = m.groupValues[1].toDoubleOrNull() ?: return 0L
        if (num <= 0.0) return 0L
        val u = m.groupValues[2].uppercase(Locale.US).ifBlank { "MB" }
        return when {
            u.startsWith("T") -> (num * 1024.0 * 1024.0 * 1024.0 * 1024.0).toLong()
            u.startsWith("G") -> (num * 1024.0 * 1024.0 * 1024.0).toLong()
            u.startsWith("M") -> (num * 1024.0 * 1024.0).toLong()
            u.startsWith("K") -> (num * 1024.0).toLong()
            else -> num.toLong()
        }
    }

    fun isHitHevc(h: ExtractedLinkCandidate): Boolean {
        if (h.isHevc) return true
        val text = "${h.fileName.orEmpty()} ${h.title} ${h.quality.orEmpty()} ${h.rawQuality.orEmpty()}".lowercase(Locale.US)
        return text.contains("hevc") || text.contains("x265") || text.contains("h265") ||
            text.contains("h.265") || text.contains("10bit") || text.contains("10-bit")
    }

    fun isHitX264(h: ExtractedLinkCandidate): Boolean {
        val text = "${h.fileName.orEmpty()} ${h.title} ${h.quality.orEmpty()} ${h.rawQuality.orEmpty()} ${h.url}".lowercase(Locale.US)
        return X264_WORD_REGEX.containsMatchIn(text) && !HYBRID_WORD_REGEX.containsMatchIn(text)
    }

    fun isHitH264OrHybrid(h: ExtractedLinkCandidate): Boolean {
        val text = "${h.fileName.orEmpty()} ${h.title} ${h.quality.orEmpty()} ${h.rawQuality.orEmpty()} ${h.url}".lowercase(Locale.US)
        return H264_HYBRID_REGEX.containsMatchIn(text)
    }

    fun isHindiLineHit(h: ExtractedLinkCandidate): Boolean {
        val name = "${h.fileName.orEmpty()} ${h.title}".lowercase(Locale.US)
        return HINDI_LINE_REGEX.containsMatchIn(name)
    }

    fun isSampleHit(h: ExtractedLinkCandidate): Boolean {
        val text = "${h.fileName.orEmpty()} ${h.title} ${h.quality.orEmpty()} ${h.url}"
        return h.isSample || SAMPLE_WORD_REGEX.containsMatchIn(text)
    }

    fun isHitZipOrPack(h: ExtractedLinkCandidate): Boolean {
        if (h.isPack) return true
        val text = "${h.fileName.orEmpty()} ${h.title} ${h.quality.orEmpty()} ${h.rawQuality.orEmpty()}".lowercase(Locale.US)
        val optionName = if (text.contains('|')) text.substringAfter('|').trim() else text
        if (optionName.contains("single episode") || optionName.contains("single ep")) return false
        return optionName.contains("zip") || optionName.contains("pack") || optionName.contains("batch") ||
            optionName.contains("complete") || optionName.contains("full season") || optionName.contains("all episodes") ||
            PACK_WORD_REGEX.containsMatchIn(text)
    }

    fun isHitSingleEpisode(h: ExtractedLinkCandidate): Boolean {
        if (isHitZipOrPack(h)) return false
        if (h.isSingleEpisode) return true
        val text = "${h.fileName.orEmpty()} ${h.title} ${h.quality.orEmpty()} ${h.rawQuality.orEmpty()}".lowercase(Locale.US)
        return text.contains("single episode") || text.contains("single ep") ||
            EP_WORD_NUM_REGEX.containsMatchIn(text) ||
            E_SHORT_NUM_REGEX.containsMatchIn(text) ||
            h.episode != null
    }

    fun getHitSeasonNumber(h: ExtractedLinkCandidate): Int {
        if (h.season != null) return h.season
        val text = "${h.fileName.orEmpty()} ${h.title} ${h.quality.orEmpty()} ${h.rawQuality.orEmpty()} ${h.headingText.orEmpty()}".lowercase(Locale.US)
        val m = SEASON_NUM_HIT_REGEX.find(text)
        return m?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 1
    }

    fun getHitEpisodeNumber(h: ExtractedLinkCandidate): Int? {
        if (h.episode != null) return h.episode
        val text = "${h.fileName.orEmpty()} ${h.title}".lowercase(Locale.US)
        return EP_ANY_HIT_REGEX.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    fun isSeriesPostOrHits(
        hits: List<ExtractedLinkCandidate>,
        pageUrl: String = "",
        isSeriesHint: Boolean = false,
        isMovieHint: Boolean = false
    ): Boolean {
        if (isSeriesHint) return true
        if (isMovieHint) return false
        if (SERIES_URL_REGEX.containsMatchIn(pageUrl)) return true
        if (MOVIE_URL_REGEX.containsMatchIn(pageUrl) && !SERIES_SHORT_REGEX.containsMatchIn(pageUrl)) return false
        if (hits.isEmpty()) return false
        return hits.any { h ->
            val text = "${h.fileName.orEmpty()} ${h.title} ${h.quality.orEmpty()} ${h.rawQuality.orEmpty()} ${h.url}".lowercase(Locale.US)
            text.contains("season") || text.contains("episode") || text.contains("single ep") ||
                text.contains("single episode") || text.contains("full season") || text.contains("all episodes") ||
                SEASON_NUM_HIT_REGEX.containsMatchIn(text) ||
                EP_ANY_HIT_REGEX.containsMatchIn(text) ||
                h.isPack || h.isSingleEpisode
        }
    }

    fun getItemEpisodeInfo(h: ExtractedLinkCandidate): ItemEpisodeInfo {
        val text = "${h.fileName.orEmpty()} ${h.title} ${h.quality.orEmpty()} ${h.seasonEpLabel.orEmpty()} ${h.url}".lowercase(Locale.US)
        val isPack = h.isPack ||
            PACK_FULL_REGEX.containsMatchIn(text) ||
            (SEASON_PLAIN_NUM_REGEX.containsMatchIn(text) &&
                !EP_FLEX_REGEX.containsMatchIn(text) &&
                !EP_ORDINAL_REGEX.containsMatchIn(text))

        val epNumber = if (isPack) null else {
            h.episode
                ?: EP_FLEX_REGEX.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: EP_ORDINAL_REGEX.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
        }
        val seasonNumber = h.season
            ?: SEASON_FLEX_REGEX.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val isEpisode = !isPack && epNumber != null
        val label = when {
            isEpisode && seasonNumber != null -> "S${seasonNumber.toString().padStart(2, '0')}E${epNumber.toString().padStart(2, '0')}"
            isEpisode -> "Episode $epNumber"
            isPack && seasonNumber != null -> "Season $seasonNumber Complete Pack"
            isPack -> "Complete Season Pack"
            else -> "Movie / Video"
        }
        return ItemEpisodeInfo(isEpisode, epNumber, seasonNumber, label, isPack)
    }

    fun getItemEpisodeInfo(r: LinkCheckResult): ItemEpisodeInfo {
        val text = "${r.fileName.orEmpty()} ${r.qualityLabel.orEmpty()} ${r.url} ${r.finalUrl.orEmpty()} ${r.locationTag.orEmpty()} ${r.locationName.orEmpty()}".lowercase(Locale.US)
        val isPack = r.isFullSeasonZip || r.isFullSeasonMkv ||
            PACK_FULL_REGEX.containsMatchIn(text) ||
            (SEASON_PLAIN_NUM_REGEX.containsMatchIn(text) &&
                !EP_FLEX_REGEX.containsMatchIn(text) &&
                !EP_ORDINAL_REGEX.containsMatchIn(text))

        val epNumber = if (isPack) null else {
            r.episode
                ?: EP_FLEX_REGEX.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: EP_ORDINAL_REGEX.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
        }
        val seasonNumber = r.season
            ?: SEASON_FLEX_REGEX.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val isEpisode = !isPack && epNumber != null
        val label = when {
            isEpisode && seasonNumber != null -> "S${seasonNumber.toString().padStart(2, '0')}E${epNumber.toString().padStart(2, '0')}"
            isEpisode -> "Episode $epNumber"
            isPack && seasonNumber != null -> "Season $seasonNumber Complete Pack"
            isPack -> "Complete Season Pack"
            else -> "Movie / Video"
        }
        return ItemEpisodeInfo(isEpisode, epNumber, seasonNumber, label, isPack)
    }

    private fun qualityWeight(qOrText: String): Int {
        val q = qOrText.lowercase(Locale.US)
        return when {
            q.contains("480p") -> 1
            q.contains("720p") -> 2
            q.contains("1080p") -> 3
            q.contains("2160p") || isTrue4k(q) -> 4
            else -> 0
        }
    }

    fun sortHitsByEpisodeAndQuality(hits: List<ExtractedLinkCandidate>): List<ExtractedLinkCandidate> {
        return hits.sortedWith { a, b ->
            val infoA = getItemEpisodeInfo(a)
            val infoB = getItemEpisodeInfo(b)
            if (infoA.isPack && !infoB.isPack) return@sortedWith -1
            if (!infoA.isPack && infoB.isPack) return@sortedWith 1
            if (infoA.isEpisode && infoB.isEpisode) {
                if (infoA.seasonNumber != null && infoB.seasonNumber != null && infoA.seasonNumber != infoB.seasonNumber) {
                    return@sortedWith infoA.seasonNumber - infoB.seasonNumber
                }
                if (infoA.epNumber != null && infoB.epNumber != null && infoA.epNumber != infoB.epNumber) {
                    return@sortedWith infoA.epNumber - infoB.epNumber
                }
            }
            if (infoA.isEpisode && !infoB.isEpisode) return@sortedWith -1
            if (!infoA.isEpisode && infoB.isEpisode) return@sortedWith 1
            val qA = qualityWeight("${a.quality.orEmpty()} ${a.fileName.orEmpty()} ${a.title} ${a.url}")
            val qB = qualityWeight("${b.quality.orEmpty()} ${b.fileName.orEmpty()} ${b.title} ${b.url}")
            if (qA != qB) return@sortedWith qA - qB
            (a.fileName ?: a.title).compareTo(b.fileName ?: b.title, ignoreCase = true)
        }
    }

    fun sortResultsByEpisodeAndQuality(results: List<LinkCheckResult>): List<LinkCheckResult> {
        return results.sortedWith { a, b ->
            val infoA = getItemEpisodeInfo(a)
            val infoB = getItemEpisodeInfo(b)
            if (infoA.isPack && !infoB.isPack) return@sortedWith -1
            if (!infoA.isPack && infoB.isPack) return@sortedWith 1
            if (infoA.isEpisode && infoB.isEpisode) {
                if (infoA.seasonNumber != null && infoB.seasonNumber != null && infoA.seasonNumber != infoB.seasonNumber) {
                    return@sortedWith infoA.seasonNumber - infoB.seasonNumber
                }
                if (infoA.epNumber != null && infoB.epNumber != null && infoA.epNumber != infoB.epNumber) {
                    return@sortedWith infoA.epNumber - infoB.epNumber
                }
            }
            if (infoA.isEpisode && !infoB.isEpisode) return@sortedWith -1
            if (!infoA.isEpisode && infoB.isEpisode) return@sortedWith 1
            val qA = qualityWeight("${a.qualityLabel.orEmpty()} ${a.fileName.orEmpty()} ${a.url} ${a.finalUrl.orEmpty()}")
            val qB = qualityWeight("${b.qualityLabel.orEmpty()} ${b.fileName.orEmpty()} ${b.url} ${b.finalUrl.orEmpty()}")
            if (qA != qB) return@sortedWith qA - qB
            (a.fileName ?: a.url).compareTo(b.fileName ?: b.url, ignoreCase = true)
        }
    }

    fun getLocationTag(res: LinkCheckResult): String? {
        res.locationName?.trim()?.takeIf { it.isNotEmpty() }?.let { rawLoc ->
            var loc = rawLoc
            if (res.isFullSeasonZip && !Regex("""\bZIP\b""", RegexOption.IGNORE_CASE).containsMatchIn(loc)) {
                loc = "$loc ZIP"
            } else if (res.isFullSeasonMkv && !Regex("""\bMKV\b""", RegexOption.IGNORE_CASE).containsMatchIn(loc)) {
                loc = "$loc MKV"
            }
            return loc
        }
        res.linkName?.trim()?.takeIf { it.isNotEmpty() }?.let { rawLoc ->
            var loc = rawLoc
            if (res.isFullSeasonZip && !Regex("""\bZIP\b""", RegexOption.IGNORE_CASE).containsMatchIn(loc)) {
                loc = "$loc ZIP"
            } else if (res.isFullSeasonMkv && !Regex("""\bMKV\b""", RegexOption.IGNORE_CASE).containsMatchIn(loc)) {
                loc = "$loc MKV"
            }
            return loc
        }

        var season = res.season
        var episode = res.episode
        var isMkv = res.isFullSeasonMkv
        var isZip = res.isFullSeasonZip

        if (season == null && episode == null) {
            val textToScan = "${res.fileName.orEmpty()} ${res.finalUrl.orEmpty()} ${res.url}".lowercase(Locale.US)
            val hasRange = isEpisodeRange(textToScan)
            val comb = if (hasRange) null else (
                SE_COMBINED_1.find(textToScan) ?: SE_COMBINED_2.find(textToScan) ?: SE_COMBINED_3.find(textToScan)
                )
            if (comb != null) {
                season = comb.groupValues.getOrNull(1)?.toIntOrNull()
                episode = comb.groupValues.getOrNull(2)?.toIntOrNull()
                isMkv = false
                isZip = false
            } else {
                val sMatch = S_ONLY_REGEX.find(textToScan)
                val eMatch = if (hasRange) null else E_ONLY_REGEX.find(textToScan)
                season = (sMatch?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
                    ?: sMatch?.groupValues?.getOrNull(2)?.takeIf { it.isNotBlank() }
                    ?: sMatch?.groupValues?.getOrNull(3))?.toIntOrNull()
                episode = (eMatch?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
                    ?: eMatch?.groupValues?.getOrNull(2)?.takeIf { it.isNotBlank() }
                    ?: eMatch?.groupValues?.getOrNull(3))?.toIntOrNull()
                if (episode != null) {
                    isMkv = false
                    isZip = false
                } else {
                    if (textToScan.contains(".zip")) isZip = true
                    else if (textToScan.contains(".mkv") || hasRange ||
                        Regex("""full season|complete season|all episodes""", RegexOption.IGNORE_CASE).containsMatchIn(textToScan)
                    ) {
                        isMkv = true
                    }
                }
            }
        }
        if (episode != null) {
            isMkv = false
            isZip = false
        }

        val qual = res.qualityLabel.orEmpty()
        val codec = res.codecLabel?.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
        return when {
            season != null && episode != null -> "S${season}E$episode"
            season != null && isZip -> if (qual.isNotBlank()) "S$season $qual$codec ZIP".trim() else "S$season ZIP"
            season != null && isMkv -> if (qual.isNotBlank()) "S$season $qual$codec MKV".trim() else "S$season MKV"
            season != null -> "S$season"
            episode != null -> "E$episode"
            isZip -> if (qual.isNotBlank()) "$qual$codec ZIP".trim() else "ZIP"
            isMkv -> if (qual.isNotBlank()) "$qual$codec MKV".trim() else "MKV"
            qual.isNotBlank() -> "$qual$codec".trim()
            else -> null
        }
    }

    fun searchLocationInContent(c: ContentItem, url: String, finalUrl: String? = null): ContentLocationMatch? {
        val normUrl = ChunkCodec.normalizeUrl(url)
        val normFinal = finalUrl?.let { ChunkCodec.normalizeUrl(it) }
        val targetUrls = listOfNotNull(url, finalUrl, normUrl, normFinal).filter { it.isNotBlank() }

        fun extractId(u: String): String? {
            if (u.isBlank()) return null
            return Regex("""/(?:u|l|file|d|get|drive|link)/([a-zA-Z0-9_-]+)""", RegexOption.IGNORE_CASE)
                .find(u)?.groupValues?.getOrNull(1)
        }
        val targetIds = listOfNotNull(extractId(url), finalUrl?.let { extractId(it) }).filter { it.length >= 4 }

        fun isMatch(candUrl: String?): Boolean {
            if (candUrl.isNullOrBlank()) return false
            if (targetUrls.any { tu -> candUrl.contains(tu) || tu.contains(candUrl) }) return true
            val candNorm = ChunkCodec.normalizeUrl(candUrl)
            if (targetUrls.any { tu -> candNorm.contains(tu) || tu.contains(candNorm) }) return true
            val candId = extractId(candUrl)
            if (candId != null && targetIds.any { tid -> tid == candId || candUrl.contains(tid) }) return true
            return false
        }

        for (ml in c.movieLinks) {
            if (isMatch(ml.url)) {
                val lName = ml.name.ifBlank { "Movie Link" }
                return ContentLocationMatch(
                    isFullSeasonMkv = ml.isFullSeasonMkv,
                    isFullSeasonZip = ml.isFullSeasonZip,
                    qualityLabel = ml.name.takeIf { it.isNotBlank() },
                    linkName = lName,
                    locationName = lName
                )
            }
        }

        for (s in c.seasons) {
            val parsedSNum = s.seasonNumber
            for (zl in s.zipLinks) {
                if (isMatch(zl.url)) {
                    val zS = zl.season ?: parsedSNum
                    val rawQual = zl.name
                    var lName = rawQual
                    lName = if (lName.isNotBlank() && !Regex("""\bZIP\b""", RegexOption.IGNORE_CASE).containsMatchIn(lName)) {
                        "$lName ZIP"
                    } else lName.ifBlank { "S$zS ZIP" }
                    var locTag = rawQual
                    if (locTag.isNotBlank() && !locTag.lowercase(Locale.US).contains("s$zS")) {
                        locTag = "S$zS $locTag".trim()
                    }
                    if (locTag.isBlank()) locTag = "S$zS ZIP"
                    if (!Regex("""\bZIP\b""", RegexOption.IGNORE_CASE).containsMatchIn(locTag)) locTag = "$locTag ZIP"
                    return ContentLocationMatch(
                        season = zS,
                        episode = zl.episode,
                        isFullSeasonZip = true,
                        isFullSeasonMkv = zl.isFullSeasonMkv,
                        qualityLabel = zl.name.takeIf { it.isNotBlank() },
                        linkName = lName,
                        locationName = locTag
                    )
                }
            }
            for (ml in s.mkvLinks) {
                if (isMatch(ml.url)) {
                    val mS = ml.season ?: parsedSNum
                    val rawQual = ml.name
                    var lName = rawQual
                    lName = if (lName.isNotBlank() && !Regex("""\bMKV\b""", RegexOption.IGNORE_CASE).containsMatchIn(lName)) {
                        "$lName MKV"
                    } else lName.ifBlank { "S$mS MKV" }
                    var locTag = rawQual
                    if (locTag.isNotBlank() && !locTag.lowercase(Locale.US).contains("s$mS")) {
                        locTag = "S$mS $locTag".trim()
                    }
                    if (locTag.isBlank()) locTag = "S$mS MKV"
                    if (!Regex("""\bMKV\b""", RegexOption.IGNORE_CASE).containsMatchIn(locTag)) locTag = "$locTag MKV"
                    return ContentLocationMatch(
                        season = mS,
                        episode = ml.episode,
                        isFullSeasonMkv = true,
                        isFullSeasonZip = ml.isFullSeasonZip,
                        qualityLabel = ml.name.takeIf { it.isNotBlank() },
                        linkName = lName,
                        locationName = locTag
                    )
                }
            }
            for (ep in s.episodes) {
                for (l in ep.links) {
                    if (isMatch(l.url)) {
                        val lS = l.season ?: parsedSNum
                        val lE = l.episode ?: ep.episodeNumber
                        val lName = l.name.ifBlank { "S${lS}E${lE}" }
                        val locTag = buildString {
                            append("S${lS}E${lE}")
                            if (l.name.isNotBlank()) append(" ${l.name}")
                        }
                        return ContentLocationMatch(
                            season = lS,
                            episode = lE,
                            isFullSeasonMkv = l.isFullSeasonMkv,
                            isFullSeasonZip = l.isFullSeasonZip,
                            qualityLabel = l.name.takeIf { it.isNotBlank() },
                            linkName = lName,
                            locationName = locTag
                        )
                    }
                }
            }
        }

        for (zl in c.fullSeasonZip) {
            if (isMatch(zl.url)) {
                val zS = zl.season
                val rawQual = zl.name
                var lName = if (rawQual.isNotBlank() && !Regex("""\bZIP\b""", RegexOption.IGNORE_CASE).containsMatchIn(rawQual)) "$rawQual ZIP" else rawQual.ifBlank { if (zS != null) "S$zS ZIP" else "ZIP" }
                var locTag = rawQual
                if (zS != null && locTag.isNotBlank() && !locTag.lowercase(Locale.US).contains("s$zS")) locTag = "S$zS $locTag".trim()
                if (locTag.isBlank()) locTag = if (zS != null) "S$zS ZIP" else "ZIP"
                if (!Regex("""\bZIP\b""", RegexOption.IGNORE_CASE).containsMatchIn(locTag)) locTag = "$locTag ZIP"
                return ContentLocationMatch(season = zS, episode = zl.episode, isFullSeasonZip = true, qualityLabel = zl.name.takeIf { it.isNotBlank() }, linkName = lName, locationName = locTag)
            }
        }
        for (ml in c.fullSeasonMkv) {
            if (isMatch(ml.url)) {
                val mS = ml.season
                val rawQual = ml.name
                var lName = if (rawQual.isNotBlank() && !Regex("""\bMKV\b""", RegexOption.IGNORE_CASE).containsMatchIn(rawQual)) "$rawQual MKV" else rawQual.ifBlank { if (mS != null) "S$mS MKV" else "MKV" }
                var locTag = rawQual
                if (mS != null && locTag.isNotBlank() && !locTag.lowercase(Locale.US).contains("s$mS")) locTag = "S$mS $locTag".trim()
                if (locTag.isBlank()) locTag = if (mS != null) "S$mS MKV" else "MKV"
                if (!Regex("""\bMKV\b""", RegexOption.IGNORE_CASE).containsMatchIn(locTag)) locTag = "$locTag MKV"
                return ContentLocationMatch(season = mS, episode = ml.episode, isFullSeasonMkv = true, qualityLabel = ml.name.takeIf { it.isNotBlank() }, linkName = lName, locationName = locTag)
            }
        }
        return null
    }

    // ==================== 5. PROVIDER HIT SELECTION FILTERS (linkSelector.ts) ====================

    private fun getSmallestHit(candidates: List<ExtractedLinkCandidate>): ExtractedLinkCandidate? {
        if (candidates.isEmpty()) return null
        if (candidates.size == 1) return candidates[0]
        return candidates.sortedWith { a, b ->
            val sA = getHitSizeGb(a)
            val sB = getHitSizeGb(b)
            when {
                sA > 0.0 && sB > 0.0 -> sA.compareTo(sB)
                sA > 0.0 && sB <= 0.0 -> -1
                sB > 0.0 && sA <= 0.0 -> 1
                else -> 0
            }
        }.firstOrNull()
    }

    private fun isPackOrSeriesHit(h: ExtractedLinkCandidate): Boolean {
        val text = "${h.fileName.orEmpty()} ${h.title} ${h.rawQuality.orEmpty()} ${h.url}".lowercase(Locale.US)
        return h.isPack || h.isSingleEpisode ||
            Regex("""\b(season|seasons|complete|pack|zip|batch|all\s*episodes|s\d+|ep\s*\d+|web-series|series)\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)
    }

    fun selectStandardQualityPool(candidateHits: List<ExtractedLinkCandidate>): List<ExtractedLinkCandidate> {
        if (candidateHits.isEmpty()) return emptyList()
        val selected = mutableListOf<ExtractedLinkCandidate>()
        val isSeriesOrPack = candidateHits.any { isPackOrSeriesHit(it) }

        val hit480p = getSmallestHit(candidateHits.filter { getHitResolution(it) == "480p" && !isHitHevc(it) })
        val hit480pHevc = getSmallestHit(candidateHits.filter { getHitResolution(it) == "480p" && isHitHevc(it) })

        val hit720p = getSmallestHit(candidateHits.filter { getHitResolution(it) == "720p" && !isHitHevc(it) })
        val hit720pHevc = getSmallestHit(candidateHits.filter { getHitResolution(it) == "720p" && isHitHevc(it) })

        val all1080pRaw = candidateHits.filter { getHitResolution(it) == "1080p" && !isHitHevc(it) }
        val all1080pHevc = candidateHits.filter { getHitResolution(it) == "1080p" && isHitHevc(it) }
        val has1080pX264 = all1080pRaw.any { isHitX264(it) }
        val all1080p = if (has1080pX264) {
            all1080pRaw.filter { isHitX264(it) && !isHitH264OrHybrid(it) }
        } else {
            val nonHybrid = all1080pRaw.filter { !isHitH264OrHybrid(it) }
            if (nonHybrid.isNotEmpty()) nonHybrid else all1080pRaw
        }

        val cand1080Under5 = all1080p.filter { val s = getHitSizeGb(it); s == 0.0 || s < 5.0 }
        val cand1080HevcUnder5 = all1080pHevc.filter { val s = getHitSizeGb(it); s == 0.0 || s < 5.0 }
        val pool1080 = when {
            cand1080Under5.isNotEmpty() -> cand1080Under5
            isSeriesOrPack || cand1080HevcUnder5.isEmpty() -> all1080p
            else -> emptyList()
        }
        val pool1080Hevc = when {
            cand1080HevcUnder5.isNotEmpty() -> cand1080HevcUnder5
            isSeriesOrPack || cand1080Under5.isEmpty() -> all1080pHevc
            else -> emptyList()
        }
        val hit1080p = getSmallestHit(pool1080.ifEmpty { all1080p })
        val hit1080pHevc = getSmallestHit(pool1080Hevc.ifEmpty { all1080pHevc })

        val all4k = candidateHits.filter { getHitResolution(it) == "4k" }
        val cand4kUnder10 = all4k.filter { val s = getHitSizeGb(it); s == 0.0 || s < 10.0 }
        val hit4k = getSmallestHit(cand4kUnder10.ifEmpty { if (isSeriesOrPack) all4k else emptyList() })

        // 1. 480p: strictly at most one
        if (hit480p != null) selected.add(hit480p)
        else if (hit480pHevc != null) selected.add(hit480pHevc)

        // 2. 720p: smallest; if > 1.45GB, also 720p HEVC
        if (hit720p != null) {
            selected.add(hit720p)
            if (getHitSizeGb(hit720p) > 1.45 && hit720pHevc != null) {
                selected.add(hit720pHevc)
            }
        } else if (hit720pHevc != null) {
            selected.add(hit720pHevc)
        }

        // 3. 1080p: strictly at most one (< 5GB)
        if (hit1080p != null && hit1080pHevc != null) {
            val sStd = getHitSizeGb(hit1080p)
            val sHevc = getHitSizeGb(hit1080pHevc)
            when {
                sStd > 0.0 && sStd < 5.0 -> selected.add(hit1080p)
                sHevc > 0.0 && sHevc < 5.0 -> selected.add(hit1080pHevc)
                else -> selected.add(hit1080p)
            }
        } else if (hit1080p != null) {
            selected.add(hit1080p)
        } else if (hit1080pHevc != null) {
            selected.add(hit1080pHevc)
        }

        if (hit4k != null) selected.add(hit4k)
        return selected
    }

    fun selectMoviesdriveOrHdhub4uSeriesLinks(
        hits: List<ExtractedLinkCandidate>,
        pageUrl: String = ""
    ): SeriesSelectionResult {
        if (hits.isEmpty()) return SeriesSelectionResult(false, reason = "No hits available")
        val nonGdflix = hits.withIndex().filter { (_, item) ->
            val u = item.url.lowercase(Locale.US)
            val name = (item.fileName ?: item.title).lowercase(Locale.US)
            !u.contains("gdflix") && !name.contains("gdflix") && !isSampleHit(item)
        }
        if (nonGdflix.isEmpty()) return SeriesSelectionResult(false, reason = "No non-gdflix candidate links")

        val hasAnyZip = nonGdflix.any { (_, it) ->
            isHitZipOrPack(it) || Regex("""\b(zip|pack|batch|complete)\b""", RegexOption.IGNORE_CASE).containsMatchIn("${it.fileName.orEmpty()} ${it.title}")
        }
        val isArchivePage = pageUrl.contains("/archive/", true) || pageUrl.contains("archive", true) || !hasAnyZip

        if (isArchivePage && !hasAnyZip) {
            val nonHevcEps = nonGdflix.filter { !isHitHevc(it.value) }
            val candEps = nonHevcEps.ifEmpty { nonGdflix }
            val has720 = candEps.any { getHitResolution(it.value) == "720p" }
            val filtered = if (has720) candEps.filter { getHitResolution(it.value) == "720p" } else candEps

            val epByNumber = mutableMapOf<String, MutableList<IndexedValue<ExtractedLinkCandidate>>>()
            filtered.forEach { e ->
                val epNum = getHitEpisodeNumber(e.value)
                val key = if (epNum != null) "ep_$epNum" else "idx_${e.index}"
                epByNumber.getOrPut(key) { mutableListOf() }.add(e)
            }
            val chosen = mutableListOf<IndexedValue<ExtractedLinkCandidate>>()
            epByNumber.values.forEach { cands ->
                if (cands.size == 1) chosen.add(cands[0])
                else chosen.add(cands.maxByOrNull { getHitSizeGb(it.value) } ?: cands[0])
            }
            if (chosen.isNotEmpty()) {
                val uniqueIndices = chosen.map { it.index }.distinct()
                val selHits = uniqueIndices.mapNotNull { hits.getOrNull(it) }
                return SeriesSelectionResult(
                    canAutoSelect = true,
                    selectedIndices = uniqueIndices,
                    selectedHits = selHits,
                    reason = "Auto-selected all ${selHits.size} episodes from archive"
                )
            }
        }

        val seasonMap = linkedMapOf<Int, MutableList<IndexedValue<ExtractedLinkCandidate>>>()
        nonGdflix.forEach { e ->
            val sNum = getHitSeasonNumber(e.value)
            seasonMap.getOrPut(sNum) { mutableListOf() }.add(e)
        }
        if (seasonMap.isEmpty()) return SeriesSelectionResult(false, reason = "No season detected")

        fun pickSmallestIdx(list: List<IndexedValue<ExtractedLinkCandidate>>): IndexedValue<ExtractedLinkCandidate>? {
            if (list.isEmpty()) return null
            if (list.size == 1) return list[0]
            return list.sortedWith { a, b ->
                val sA = getHitSizeGb(a.value)
                val sB = getHitSizeGb(b.value)
                when {
                    sA > 0.0 && sB > 0.0 -> sA.compareTo(sB)
                    sA > 0.0 && sB <= 0.0 -> -1
                    sB > 0.0 && sA <= 0.0 -> 1
                    else -> 0
                }
            }.firstOrNull()
        }

        val allSelected = mutableListOf<IndexedValue<ExtractedLinkCandidate>>()
        for ((seasonNum, seasonItems) in seasonMap.entries) {
            val zips = mutableListOf<IndexedValue<ExtractedLinkCandidate>>()
            val episodes = mutableListOf<IndexedValue<ExtractedLinkCandidate>>()
            seasonItems.forEach { e ->
                when {
                    isHitZipOrPack(e.value) -> zips.add(e)
                    isHitSingleEpisode(e.value) -> episodes.add(e)
                    else -> {
                        val txt = "${e.value.fileName.orEmpty()} ${e.value.title}".lowercase(Locale.US)
                        when {
                            txt.contains("ep") || txt.contains("episode") || Regex("""\be\d+\b""").containsMatchIn(txt) -> episodes.add(e)
                            txt.contains("zip") || txt.contains("pack") || txt.contains("batch") || txt.contains("complete") -> zips.add(e)
                            else -> episodes.add(e)
                        }
                    }
                }
            }

            val zips480 = zips.filter { getHitResolution(it.value) == "480p" }
            val nonHevc480 = zips480.filter { !isHitHevc(it.value) }
            val chosen480 = pickSmallestIdx(nonHevc480)
                ?: return SeriesSelectionResult(false, reason = "Season $seasonNum: Missing 480p non-HEVC ZIP (found ${zips480.size} 480p zips)")

            val zips720 = zips.filter { getHitResolution(it.value) == "720p" }
            val nonHevc720 = zips720.filter { !isHitHevc(it.value) }
            val chosen720 = pickSmallestIdx(nonHevc720)
                ?: return SeriesSelectionResult(false, reason = "Season $seasonNum: Missing 720p non-HEVC ZIP (found ${zips720.size} 720p zips)")

            val zips1080 = zips.filter { getHitResolution(it.value) == "1080p" }
            val nonHevc1080 = zips1080.filter { !isHitHevc(it.value) }
            val hevc1080 = zips1080.filter { isHitHevc(it.value) }
            val nonHevcUnder10 = nonHevc1080.filter { val s = getHitSizeGb(it.value); s > 0.0 && s <= 10.0 }
            val chosen1080: IndexedValue<ExtractedLinkCandidate> = when {
                nonHevcUnder10.isNotEmpty() -> pickSmallestIdx(nonHevcUnder10)!!
                hevc1080.isNotEmpty() -> pickSmallestIdx(hevc1080)!!
                nonHevc1080.isNotEmpty() -> {
                    val sm = pickSmallestIdx(nonHevc1080)!!
                    val sz = getHitSizeGb(sm.value)
                    if (sz > 10.0) {
                        return SeriesSelectionResult(
                            false,
                            reason = "Season $seasonNum: 1080p non-HEVC ZIP exceeds 10GB (${String.format(Locale.US, "%.1f", sz)}GB) and no HEVC 1080p ZIP available"
                        )
                    }
                    sm
                }
                else -> return SeriesSelectionResult(false, reason = "Season $seasonNum: Missing 1080p ZIP")
            }

            val ep720 = episodes.filter { getHitResolution(it.value) == "720p" }
            if (ep720.isEmpty()) {
                return SeriesSelectionResult(false, reason = "Season $seasonNum: Missing 720p single episodes")
            }
            val singleEpArchiveRows = ep720.filter {
                val t = "${it.value.fileName.orEmpty()} ${it.value.title}".lowercase(Locale.US)
                t.contains("single episode") || t.contains("single ep")
            }
            val chosen720Eps = mutableListOf<IndexedValue<ExtractedLinkCandidate>>()
            if (singleEpArchiveRows.isNotEmpty()) {
                val nonHevcRows = singleEpArchiveRows.filter { !isHitHevc(it.value) }
                if (nonHevcRows.isEmpty()) {
                    return SeriesSelectionResult(false, reason = "Season $seasonNum: Only HEVC 720p Single Episode link available")
                }
                chosen720Eps.add(nonHevcRows[0])
            } else {
                val nonHevcEp720 = ep720.filter { !isHitHevc(it.value) }
                if (nonHevcEp720.isEmpty()) {
                    return SeriesSelectionResult(false, reason = "Season $seasonNum: Only HEVC 720p episodes available")
                }
                val epByNum = nonHevcEp720.groupBy { getHitEpisodeNumber(it.value) ?: 0 }
                epByNum.values.forEach { list ->
                    chosen720Eps.add(if (list.size == 1) list[0] else (list.maxByOrNull { getHitSizeGb(it.value) } ?: list[0]))
                }
            }
            if (chosen720Eps.isEmpty()) {
                return SeriesSelectionResult(false, reason = "Season $seasonNum: No valid 720p non-HEVC single episodes selected")
            }

            allSelected.add(chosen480)
            allSelected.add(chosen720)
            allSelected.add(chosen1080)
            allSelected.addAll(chosen720Eps)
        }

        val uniqueIdx = allSelected.map { it.index }.distinct()
        return SeriesSelectionResult(
            canAutoSelect = true,
            selectedIndices = uniqueIdx,
            selectedHits = uniqueIdx.mapNotNull { hits.getOrNull(it) }
        )
    }

    private fun dedupHitsByUrl(list: List<ExtractedLinkCandidate>): List<ExtractedLinkCandidate> {
        val seen = mutableSetOf<String>()
        return list.filter { it.url.isNotBlank() && seen.add(it.url.trim().lowercase(Locale.US)) }
    }

    fun filterFilmygoHits(hits: List<ExtractedLinkCandidate>, pageUrl: String = ""): List<ExtractedLinkCandidate> {
        if (hits.isEmpty()) return emptyList()
        val nonGdflix = hits.filter {
            !it.url.contains("gdflix", true) && !(it.fileName ?: it.title).contains("gdflix", true)
        }
        if (nonGdflix.isEmpty()) return emptyList()

        val hasHindiLine = nonGdflix.any { isHindiLineHit(it) }
        val effective = if (hasHindiLine) {
            nonGdflix.filter { h ->
                val name = "${h.fileName.orEmpty()} ${h.title}".lowercase(Locale.US)
                if (Regex("""\bhindi\b""", RegexOption.IGNORE_CASE).containsMatchIn(name)) isHindiLineHit(h) else true
            }
        } else nonGdflix

        val sampleHits = effective.filter { isSampleHit(it) }
        val regularHits = effective.filterNot { isSampleHit(it) }
        val candidateHits = regularHits.ifEmpty { effective }

        val episodeMap = linkedMapOf<String, MutableList<ExtractedLinkCandidate>>()
        for (h in candidateHits) {
            val parsed = extractTitleAndYear("${h.fileName.orEmpty()} ${h.title} ${h.url}")
            val ep = h.episode ?: parsed.episode
            val se = h.season ?: parsed.season ?: 1
            if (ep != null && ep > 0) {
                episodeMap.getOrPut("s${se}e$ep") { mutableListOf() }.add(h)
            }
        }

        val selected = mutableListOf<ExtractedLinkCandidate>()
        if (episodeMap.size > 1) {
            episodeMap.values.forEach { selected.addAll(selectStandardQualityPool(it)) }
        } else {
            selected.addAll(selectStandardQualityPool(candidateHits))
        }
        if (sampleHits.isNotEmpty()) selected.add(sampleHits[0])
        return dedupHitsByUrl(selected)
    }

    fun filterMoviesdriveHits(hits: List<ExtractedLinkCandidate>, pageUrl: String = ""): List<ExtractedLinkCandidate> {
        if (hits.isEmpty()) return emptyList()
        val nonGdflix = hits.filter {
            !it.url.contains("gdflix", true) && !(it.fileName ?: it.title).contains("gdflix", true)
        }
        if (nonGdflix.isEmpty()) return emptyList()

        if (isSeriesPostOrHits(nonGdflix, pageUrl)) {
            val res = selectMoviesdriveOrHdhub4uSeriesLinks(nonGdflix, pageUrl)
            return if (res.canAutoSelect) res.selectedHits else emptyList()
        }
        val sampleHits = nonGdflix.filter { isSampleHit(it) }
        val regularHits = nonGdflix.filterNot { isSampleHit(it) }
        val selected = selectStandardQualityPool(regularHits.ifEmpty { nonGdflix }).toMutableList()
        if (sampleHits.isNotEmpty()) selected.add(sampleHits[0])
        return dedupHitsByUrl(selected)
    }

    fun filterHdhub4uHits(hits: List<ExtractedLinkCandidate>, pageUrl: String = ""): List<ExtractedLinkCandidate> =
        filterMoviesdriveHits(hits, pageUrl)

    fun filterSkymoviesHits(hits: List<ExtractedLinkCandidate>, pageUrl: String = ""): List<ExtractedLinkCandidate> {
        if (hits.isEmpty()) return emptyList()
        val nonGdflix = hits.filter {
            !it.url.contains("gdflix", true) && !(it.fileName ?: it.title).contains("gdflix", true)
        }
        if (nonGdflix.isEmpty()) return emptyList()

        if (isSeriesPostOrHits(nonGdflix, pageUrl)) {
            val res = selectMoviesdriveOrHdhub4uSeriesLinks(nonGdflix, pageUrl)
            if (res.canAutoSelect && res.selectedHits.isNotEmpty()) return res.selectedHits
        }
        val sampleHits = nonGdflix.filter { isSampleHit(it) }
        val regularHits = nonGdflix.filterNot { isSampleHit(it) }
        val candidateHits = regularHits.ifEmpty { nonGdflix }

        val pageRes = getHitResolution(ExtractedLinkCandidate(title = pageUrl, url = pageUrl, fileName = pageUrl))
        val enrichedHits = candidateHits.map { h ->
            if (getHitResolution(h) == "other" && pageRes != "other") {
                h.copy(fileName = "${h.fileName ?: h.title} $pageRes".trim())
            } else h
        }

        if (pageRes != "other") {
            val hitsForPageRes = enrichedHits.filter { getHitResolution(it) == pageRes }
            if (hitsForPageRes.isNotEmpty()) {
                val chosen = if (pageRes == "1080p") {
                    val x264 = hitsForPageRes.filter { isHitX264(it) && !isHitH264OrHybrid(it) }
                    when {
                        x264.isNotEmpty() -> listOfNotNull(getSmallestHit(x264) ?: x264.firstOrNull())
                        else -> {
                            val nonHyb = hitsForPageRes.filter { !isHitH264OrHybrid(it) }
                            val pool = nonHyb.ifEmpty { hitsForPageRes }
                            listOfNotNull(getSmallestHit(pool) ?: pool.firstOrNull())
                        }
                    }
                } else {
                    selectStandardQualityPool(hitsForPageRes).ifEmpty { listOf(hitsForPageRes[0]) }
                }.toMutableList()
                if (sampleHits.isNotEmpty()) chosen.add(sampleHits[0])
                return dedupHitsByUrl(chosen)
            }
        }

        val selected = selectStandardQualityPool(enrichedHits).ifEmpty { candidateHits }.toMutableList()
        if (sampleHits.isNotEmpty()) selected.add(sampleHits[0])
        return dedupHitsByUrl(selected)
    }

    fun filterFilmyflyHits(hits: List<ExtractedLinkCandidate>, pageUrl: String = ""): List<ExtractedLinkCandidate> {
        if (hits.isEmpty()) return emptyList()
        val nonGdflix = hits.filter {
            !it.url.contains("gdflix", true) && !(it.fileName ?: it.title).contains("gdflix", true)
        }
        if (nonGdflix.isEmpty()) return emptyList()
        val sampleHits = nonGdflix.filter { isSampleHit(it) }
        val regularHits = nonGdflix.filterNot { isSampleHit(it) }
        val selected = selectStandardQualityPool(regularHits.ifEmpty { nonGdflix }).toMutableList()
        if (sampleHits.isNotEmpty()) selected.add(sampleHits[0])
        return dedupHitsByUrl(selected)
    }

    fun filterHitsForProvider(providerOrUrl: String, hits: List<ExtractedLinkCandidate>, pageUrl: String = ""): List<ExtractedLinkCandidate> {
        val p = "$providerOrUrl $pageUrl".lowercase(Locale.US)
        return when {
            p.contains("filmygo") || p.contains("filmycab") || p.contains("filesdl") -> filterFilmygoHits(hits, pageUrl)
            p.contains("moviesdrive") || p.contains("moviesdrives") || p.contains("mdrive") -> filterMoviesdriveHits(hits, pageUrl)
            p.contains("hdhub4u") -> filterHdhub4uHits(hits, pageUrl)
            p.contains("skymovies") -> filterSkymoviesHits(hits, pageUrl)
            p.contains("filmyfly") -> filterFilmyflyHits(hits, pageUrl)
            else -> hits
        }
    }

    // ==================== 6. PROVIDER RANK, DEDUPLICATION, WATERFALL EVALUATION ====================

    fun getProviderRank(source: String?): Int {
        if (source.isNullOrBlank()) return 99
        val s = source.lowercase(Locale.US)
        return when {
            s.contains("filmygo") || s.contains("filmycab") || s.contains("filmy_go") -> 1
            s.contains("moviesdrive") || s.contains("movies_drive") -> 2
            s.contains("hdhub4u") || s.contains("hdhub") -> 3
            s.contains("skymovies") -> 4
            s.contains("filmyfly") || s.contains("filmy_fly") -> 5
            else -> 50
        }
    }

    fun resolveConfirmedQuality(item: ScrapedLinkItem): String? {
        val checkText = "${item.label} ${item.rawQuality.orEmpty()} ${item.fileName.orEmpty()} ${item.url}".lowercase(Locale.US)
        if (item.isSample || Regex("""\bsample\b""", RegexOption.IGNORE_CASE).containsMatchIn(checkText)) return null
        if (checkText.contains("loading") || checkText.contains("unknown") || checkText.contains("checking")) return null
        val inferred = parseQualityCategoryFromText(checkText)
        val q = if (inferred != "Other") inferred else item.quality
        return if (q in CONFIRMED_QUALITIES) q else null
    }

    fun hasPixeldrainDownload(item: ScrapedLinkItem, checkResults: List<LinkCheckResult>? = null): Boolean {
        if (item.hasPixeldrain) return true
        val u = (item.finalUrl ?: item.url).lowercase(Locale.US)
        if (isPixeldrainUrl(u)) return true
        if (item.candidates.any { isPixeldrainUrl(it.text) || isPixeldrainUrl(it.href) }) return true
        if (!checkResults.isNullOrEmpty()) {
            val nu = ChunkCodec.normalizeUrl(item.url)
            val nf = item.finalUrl?.let { ChunkCodec.normalizeUrl(it) }
            val matched = checkResults.firstOrNull { r ->
                val rn = ChunkCodec.normalizeUrl(r.url)
                val rf = r.finalUrl?.let { ChunkCodec.normalizeUrl(it) }
                (nu.isNotBlank() && (nu == rn || nu == rf)) || (!nf.isNullOrBlank() && (nf == rn || nf == rf))
            }
            if (matched != null) {
                if (ChunkCodec.hasPixeldrainDownload(matched)) return true
            }
        }
        return false
    }

    private fun scrapedSizeGb(it: ScrapedLinkItem): Double {
        if (it.bytes > 0L) return it.bytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
        val fromText = parseSizeInGbFromText(it.size)
        return if (fromText > 0.0) fromText else 0.0
    }

    fun pickLowerSizeQualityItem(a: ScrapedLinkItem, b: ScrapedLinkItem): ScrapedLinkItem {
        val workingSet = setOf("WORKING", "REDIRECT", "SMALL_FILE", "MISSING_METADATA")
        val aWork = a.status in workingSet
        val bWork = b.status in workingSet
        if (aWork && !bWork) return a
        if (!aWork && bWork) return b

        val aPix = hasPixeldrainDownload(a)
        val bPix = hasPixeldrainDownload(b)
        if (aPix && !bPix) return a
        if (!aPix && bPix) return b

        val rankA = getProviderRank(a.source)
        val rankB = getProviderRank(b.source)
        if (rankA != rankB) return if (rankA < rankB) a else b

        val sizeA = parseSizeToBytes(bytes = a.bytes, size = a.size)
        val sizeB = parseSizeToBytes(bytes = b.bytes, size = b.size)
        val minValid = 30L * 1024L * 1024L
        if (sizeA >= minValid && sizeB >= minValid) {
            if (sizeA < sizeB) return a
            if (sizeB < sizeA) return b
        } else if (sizeA >= minValid) {
            return a
        } else if (sizeB >= minValid) {
            return b
        }

        fun hostScore(s: ScrapedLinkItem): Int {
            val u = s.url.lowercase(Locale.US)
            return when {
                u.contains("pixeldrain.com") || u.contains("hubcloud") || u.contains("vcloud") -> 20
                u.contains("drivehub") || u.contains("hubdrive") || u.contains("gdflix") -> 10
                else -> 0
            }
        }
        val hA = hostScore(a)
        val hB = hostScore(b)
        if (hA != hB) return if (hA > hB) a else b
        if (a.isHevc && !b.isHevc) return a
        if (!a.isHevc && b.isHevc) return b
        return a
    }

    fun deduplicateQualityLinks(
        items: List<ScrapedLinkItem>,
        type: String = "movie",
        hubcloudDomain: String = ChunkCodec.DEFAULT_HUBCLOUD_DOMAIN
    ): List<ScrapedLinkItem> {
        if (items.isEmpty()) return emptyList()
        if (type != "series") {
            var best480p: ScrapedLinkItem? = null
            var best480pHevc: ScrapedLinkItem? = null
            var best720p: ScrapedLinkItem? = null
            var best720pHevc: ScrapedLinkItem? = null
            var best1080p: ScrapedLinkItem? = null
            var best1080pHevc: ScrapedLinkItem? = null
            var best2160p: ScrapedLinkItem? = null

            for (it in items) {
                if (it.isSample) continue
                val hubUrl = ChunkCodec.getHubcloudLibraryUrl(it.url, it.finalUrl, hubcloudDomain)
                if (hubUrl.isBlank() || ChunkCodec.isHubcloudRecoveryLink(hubUrl) ||
                    ChunkCodec.isHubcloudRecoveryLink(it.url) ||
                    (!it.finalUrl.isNullOrBlank() && ChunkCodec.isHubcloudRecoveryLink(it.finalUrl))
                ) continue
                val confirmedQ = resolveConfirmedQuality(it) ?: continue
                val normalized = it.copy(
                    url = hubUrl,
                    quality = confirmedQ,
                    label = "$confirmedQ${if (it.isHevc) " HEVC" else ""}".trim()
                )
                when (confirmedQ) {
                    "480p" -> if (it.isHevc) {
                        best480pHevc = best480pHevc?.let { cur -> pickLowerSizeQualityItem(normalized, cur) } ?: normalized
                    } else {
                        best480p = best480p?.let { cur -> pickLowerSizeQualityItem(normalized, cur) } ?: normalized
                    }
                    "720p" -> if (it.isHevc) {
                        best720pHevc = best720pHevc?.let { cur -> pickLowerSizeQualityItem(normalized, cur) } ?: normalized
                    } else {
                        best720p = best720p?.let { cur -> pickLowerSizeQualityItem(normalized, cur) } ?: normalized
                    }
                    "1080p" -> {
                        val sizeGB = scrapedSizeGb(it)
                        if (sizeGB >= 5.0) continue
                        if (it.isHevc) {
                            best1080pHevc = best1080pHevc?.let { cur -> pickLowerSizeQualityItem(normalized, cur) } ?: normalized
                        } else {
                            best1080p = best1080p?.let { cur -> pickLowerSizeQualityItem(normalized, cur) } ?: normalized
                        }
                    }
                    "2160p" -> {
                        val sizeGB = scrapedSizeGb(it)
                        if (sizeGB == 0.0 || sizeGB < 10.0) {
                            best2160p = best2160p?.let { cur -> pickLowerSizeQualityItem(normalized, cur) } ?: normalized
                        }
                    }
                }
            }

            val result = mutableListOf<ScrapedLinkItem>()
            (best480p ?: best480pHevc)?.let { result.add(it) }
            if (best720p != null) {
                result.add(best720p)
                if (scrapedSizeGb(best720p) > 1.45 && best720pHevc != null &&
                    ChunkCodec.normalizeUrl(best720pHevc.url) != ChunkCodec.normalizeUrl(best720p.url)
                ) {
                    result.add(best720pHevc)
                }
            } else if (best720pHevc != null) {
                result.add(best720pHevc)
            }
            (best1080p ?: best1080pHevc)?.let {
                if (scrapedSizeGb(it) < 5.0) result.add(it)
            }
            best2160p?.let { result.add(it) }

            val seenUrls = mutableSetOf<String>()
            val sanitized = mutableListOf<ScrapedLinkItem>()
            var c480 = 0; var c1080 = 0; var c2160 = 0
            for (item in result) {
                val norm = ChunkCodec.normalizeUrl(item.url)
                if (norm.isBlank() || !seenUrls.add(norm)) continue
                val q = resolveConfirmedQuality(item) ?: item.quality
                when (q) {
                    "480p" -> { if (c480 > 0) continue; c480++ }
                    "1080p" -> { if (scrapedSizeGb(item) >= 5.0 || c1080 > 0) continue; c1080++ }
                    "2160p" -> { if (scrapedSizeGb(item) >= 10.0 || c2160 > 0) continue; c2160++ }
                }
                sanitized.add(item)
            }
            return sanitized
        } else {
            val slots = linkedMapOf<String, ScrapedLinkItem>()
            for (it in items) {
                if (it.isSample) continue
                val hubUrl = ChunkCodec.getHubcloudLibraryUrl(it.url, it.finalUrl, hubcloudDomain)
                if (hubUrl.isBlank() || ChunkCodec.isHubcloudRecoveryLink(hubUrl) ||
                    ChunkCodec.isHubcloudRecoveryLink(it.url) ||
                    (!it.finalUrl.isNullOrBlank() && ChunkCodec.isHubcloudRecoveryLink(it.finalUrl))
                ) continue
                val confirmedQ = resolveConfirmedQuality(it) ?: continue
                if (confirmedQ == "1080p" && scrapedSizeGb(it) >= 5.0) continue
                val normalized = it.copy(
                    url = hubUrl,
                    quality = confirmedQ,
                    label = "$confirmedQ${if (it.isHevc) " HEVC" else ""}".trim()
                )
                val seasonKey = when {
                    normalized.isFullSeasonZip -> "pack-zip-s${normalized.season ?: 1}"
                    normalized.isFullSeasonMkv -> "pack-mkv-s${normalized.season ?: 1}"
                    else -> "s${normalized.season ?: 1}e${normalized.episode ?: 1}"
                }
                val key = when (confirmedQ) {
                    "480p" -> "$seasonKey-480p"
                    "1080p" -> "$seasonKey-1080p"
                    else -> "$seasonKey-$confirmedQ${if (normalized.isHevc) "-hevc" else ""}"
                }
                val existing = slots[key]
                slots[key] = if (existing == null) normalized else pickLowerSizeQualityItem(normalized, existing)
            }
            return slots.values.sortedWith { a, b ->
                val sA = a.season ?: 1; val sB = b.season ?: 1
                if (sA != sB) return@sortedWith sA - sB
                val pA = a.isFullSeasonMkv || a.isFullSeasonZip
                val pB = b.isFullSeasonMkv || b.isFullSeasonZip
                if (pA && !pB) return@sortedWith -1
                if (!pA && pB) return@sortedWith 1
                val eA = a.episode ?: 0; val eB = b.episode ?: 0
                if (eA != eB) return@sortedWith eA - eB
                val wA = when (a.quality) { "480p" -> 1; "720p" -> 2; "1080p" -> 3; "2160p" -> 4; else -> 9 }
                val wB = when (b.quality) { "480p" -> 1; "720p" -> 2; "1080p" -> 3; "2160p" -> 4; else -> 9 }
                wA - wB
            }
        }
    }

    fun hasAnyHdLinks(links: List<ScrapedLinkItem>): Boolean {
        return links.any { l ->
            if (l.quality in setOf("720p", "1080p", "2160p")) {
                val txt = "${l.label} ${l.rawQuality.orEmpty()} ${l.fileName.orEmpty()}".lowercase(Locale.US)
                !Regex("""\b(cam|camrip|predvd|pre-dvd|hdcam|telesync|hdts)\b""", RegexOption.IGNORE_CASE).containsMatchIn(txt)
            } else false
        }
    }

    fun evaluateWaterfallSatisfaction(
        links: List<ScrapedLinkItem>,
        type: String = "movie",
        checkResults: List<LinkCheckResult>? = null
    ): WaterfallSatisfactionStatus {
        val missingReasons = mutableListOf<String>()
        if (links.isEmpty()) {
            return WaterfallSatisfactionStatus(false, listOf("No links discovered yet"))
        }

        if (type == "series") {
            val validSeries = links.filter { l ->
                if (l.isSample) return@filter false
                if (l.quality == "1080p" && scrapedSizeGb(l) >= 5.0) return@filter false
                hasPixeldrainDownload(l, checkResults)
            }
            val isSat = hasAnyHdLinks(validSeries) && validSeries.size >= 2
            if (!isSat) missingReasons.add("Series requires at least 2 HD episode links with Pixeldrain")
            return WaterfallSatisfactionStatus(isSatisfied = isSat, missingReasons = missingReasons)
        }

        val nonSample480 = links.filter { it.quality == "480p" && !it.isSample }
        val has480Pd = nonSample480.any { hasPixeldrainDownload(it, checkResults) }
        if (!has480Pd) {
            missingReasons.add(if (nonSample480.isNotEmpty()) "480p found but missing Pixeldrain download option" else "480p missing completely")
        }

        val nonSample720 = links.filter { it.quality == "720p" && !it.isSample }
        val nonHevc720 = nonSample720.filter { !it.isHevc }
        val hevc720 = nonSample720.filter { it.isHevc }
        val pixelNonHevc720 = nonHevc720.filter { hasPixeldrainDownload(it, checkResults) }
        val pixelHevc720 = hevc720.filter { hasPixeldrainDownload(it, checkResults) }

        var is720Over145 = false
        var smallest720Gb = 0.0
        if (nonHevc720.isNotEmpty()) {
            val smallest = nonHevc720.reduce { minIt, cur ->
                val szMin = scrapedSizeGb(minIt)
                val szCur = scrapedSizeGb(cur)
                if (szCur > 0.0 && (szMin == 0.0 || szCur < szMin)) cur else minIt
            }
            smallest720Gb = scrapedSizeGb(smallest)
            if (smallest720Gb > 1.45) is720Over145 = true
        }

        val has720HevcPd = pixelHevc720.isNotEmpty()
        val has720Pd = if (is720Over145) has720HevcPd else (pixelNonHevc720.isNotEmpty() || pixelHevc720.isNotEmpty())
        if (!has720Pd) {
            if (is720Over145) {
                val szFmt = String.format(Locale.US, "%.2f", smallest720Gb)
                if (hevc720.isNotEmpty()) {
                    missingReasons.add("720p is $szFmt GB (>1.45GB); 720p HEVC found but missing Pixeldrain")
                } else {
                    missingReasons.add("720p is $szFmt GB (>1.45GB); compulsory 720p HEVC with Pixeldrain not found")
                }
            } else {
                missingReasons.add(if (nonSample720.isNotEmpty()) "720p found but missing Pixeldrain download option" else "720p missing completely")
            }
        }

        val nonSample1080 = links.filter { it.quality == "1080p" && !it.isSample }
        val over5gb = nonSample1080.filter { scrapedSizeGb(it) >= 5.0 }
        val under5gb = nonSample1080.filter { scrapedSizeGb(it) < 5.0 }
        val has1080Pd = under5gb.any { hasPixeldrainDownload(it, checkResults) }
        if (!has1080Pd) {
            when {
                under5gb.isNotEmpty() -> missingReasons.add("1080p (<5GB) found but missing Pixeldrain download option")
                over5gb.isNotEmpty() -> {
                    val sz = scrapedSizeGb(over5gb[0])
                    missingReasons.add("1080p (${if (sz > 0.0) String.format(Locale.US, "%.2f GB", sz) else ">=5GB"}) is 5GB or greater (<5GB required)")
                }
                else -> missingReasons.add("1080p (<5GB) missing completely")
            }
        }

        return WaterfallSatisfactionStatus(
            isSatisfied = has480Pd && has720Pd && has1080Pd,
            missingReasons = missingReasons,
            has480pWithPixeldrain = has480Pd,
            has720pWithPixeldrain = has720Pd,
            has720pHevcWithPixeldrain = has720HevcPd,
            is720pOver145GB = is720Over145,
            has1080pWithPixeldrain = has1080Pd,
            over5gb1080pFound = over5gb.isNotEmpty()
        )
    }

    fun rankAndVerifyPosts(
        posts: List<CatalogPostItem>,
        targetTitle: String,
        expectedYear: Int? = null,
        expectedType: String = "movie"
    ): List<CatalogPostItem> {
        if (posts.isEmpty()) return emptyList()
        val cleanTarget = targetTitle
            .replace(Regex("""\s*\(\s*(19\d\d|20[0-2]\d)\s*\)\s*"""), " ")
            .replace(Regex("""\s*\[\s*(19\d\d|20[0-2]\d)\s*\]\s*"""), " ")
            .replace(Regex("""\b(19\d\d|20[0-2]\d)\b"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

        data class ScoredPost(
            val post: CatalogPostItem,
            val isMatch: Boolean,
            val typeConflict: Boolean,
            val yearScore: Int,
            val yearConflict: Boolean,
            val parsed: ParsedTitleInfo
        )

        val scored = posts.map { p ->
            val postTitle = p.title
            val parsed = extractTitleAndYear(postTitle)
            val postCleanTitle = parsed.title.ifBlank { postTitle }

            val isSeries = parsed.season != null ||
                parsed.episode != null ||
                parsed.isEpisodeRange ||
                Regex("""\b(season|seasons|s\d+|s\d+e\d+|series|web[-_\s]*series|tv[-_\s]*series|completed\s*web\s*series|episodes|ep\s*\d+|e\d+)\b""", RegexOption.IGNORE_CASE).containsMatchIn(postTitle) ||
                Regex("""\b(season|seasons|s\d+|series|tv-series|web-series)\b""", RegexOption.IGNORE_CASE).containsMatchIn(p.url)

            val typeConflict = when {
                expectedType == "movie" && isSeries -> true
                expectedType == "series" && !isSeries &&
                    Regex("""\b(full\s*movie|movie|film)\b""", RegexOption.IGNORE_CASE).containsMatchIn(postTitle) &&
                    !Regex("""\b(season|s\d+)\b""", RegexOption.IGNORE_CASE).containsMatchIn(postTitle) -> true
                else -> false
            }

            val isMatch = !typeConflict && isPreciseTitleMatch(postCleanTitle, cleanTarget)
            var yearScore = 0
            var yearConflict = false

            if (expectedYear != null && expectedYear > 1900) {
                var detectedYear = parsed.year ?: p.year
                if (detectedYear == null && p.url.isNotBlank()) {
                    val m = Regex("""(?:\D|^)(19\d{2}|20[0-2]\d)(?:\D|$)""").find(p.url)
                    detectedYear = m?.groupValues?.getOrNull(1)?.toIntOrNull()
                }
                if (detectedYear != null) {
                    val diff = abs(detectedYear - expectedYear)
                    when {
                        diff == 0 -> yearScore = 100
                        diff == 1 -> {
                            val isExactTitle = isPreciseTitleMatch(postCleanTitle, cleanTarget) &&
                                normalizeCleanForMatch(postCleanTitle) == normalizeCleanForMatch(cleanTarget)
                            if (isExactTitle && detectedYear <= expectedYear) {
                                yearScore = 75
                            } else {
                                yearScore = -100
                                yearConflict = true
                            }
                        }
                        else -> {
                            yearScore = -100
                            yearConflict = true
                        }
                    }
                } else {
                    yearScore = 50
                }
            }
            ScoredPost(p, isMatch, typeConflict, yearScore, yearConflict, parsed)
        }

        val matchingPosts = scored.filter { it.isMatch && !it.yearConflict && !it.typeConflict }
        if (matchingPosts.isEmpty()) return emptyList()

        if (expectedYear != null && expectedYear > 1900) {
            val exactYearPosts = matchingPosts.filter { it.yearScore == 100 }
            if (exactYearPosts.isNotEmpty()) {
                return exactYearPosts.sortedByDescending {
                    if (it.parsed.title.equals(cleanTarget, true)) 1 else 0
                }.map { it.post }
            }
            val confirmedYearPosts = matchingPosts.filter { it.yearScore >= 75 }
            if (confirmedYearPosts.isNotEmpty()) {
                return confirmedYearPosts.sortedByDescending { it.yearScore }.map { it.post }
            }
            return emptyList()
        }

        return matchingPosts.sortedByDescending {
            if (it.parsed.title.equals(cleanTarget, true)) 1 else 0
        }.map { it.post }
    }

    // ==================== 7. METADATA & LANGUAGE SCANNER (linkScanner.ts) ====================

    private val LANG_SHORT_CODES: Map<String, List<String>> = mapOf(
        "Hindi" to listOf("hin", "hi"),
        "English" to listOf("eng", "en"),
        "Punjabi" to listOf("pun", "pa"),
        "Tamil" to listOf("tam", "ta"),
        "Telugu" to listOf("tel", "te"),
        "Urdu" to listOf("urd", "ur"),
        "Marathi" to listOf("mar", "mr"),
        "Bengali" to listOf("ben", "bn"),
        "Gujarati" to listOf("guj", "gu"),
        "Kannada" to listOf("kan", "kn"),
        "Malayalam" to listOf("mal", "ml"),
        "Odia" to listOf("odi", "or"),
        "Assamese" to listOf("asm", "as"),
        "Spanish" to listOf("spa", "es"),
        "French" to listOf("fre", "fra", "fr"),
        "German" to listOf("ger", "deu", "de"),
        "Italian" to listOf("ita", "it"),
        "Japanese" to listOf("jpn", "ja"),
        "Korean" to listOf("kor", "ko"),
        "Chinese" to listOf("chi", "zho", "zh"),
        "Arabic" to listOf("ara", "ar"),
        "Russian" to listOf("rus", "ru"),
        "Portuguese" to listOf("por", "pt"),
        "Dutch" to listOf("dut", "nld"),
        "Turkish" to listOf("tur", "tr"),
        "Vietnamese" to listOf("vie", "vi"),
        "Thai" to listOf("tha", "th"),
        "Indonesian" to listOf("ind", "id"),
        "Malay" to listOf("may", "msa", "ms"),
        "Filipino" to listOf("fil", "tl"),
        "Persian" to listOf("per", "fas", "fa"),
        "Polish" to listOf("pol", "pl"),
        "Ukrainian" to listOf("ukr", "uk"),
        "Greek" to listOf("gre", "ell", "el"),
        "Hebrew" to listOf("heb", "he"),
        "Swedish" to listOf("swe", "sv"),
        "Danish" to listOf("dan", "da"),
        "Norwegian" to listOf("nor", "no"),
        "Finnish" to listOf("fin", "fi"),
        "Czech" to listOf("cze", "ces", "cs"),
        "Hungarian" to listOf("hun", "hu"),
        "Romanian" to listOf("rum", "ron", "ro"),
        "Bulgarian" to listOf("bul", "bg"),
        "Serbian" to listOf("srp", "sr"),
        "Croatian" to listOf("hrv", "hr"),
        "Slovak" to listOf("slo", "slk", "sk"),
        "Slovenian" to listOf("slv", "sl"),
        "Lithuanian" to listOf("lit", "lt"),
        "Latvian" to listOf("lav", "lv"),
        "Estonian" to listOf("est", "et"),
        "Icelandic" to listOf("ice", "isl", "is"),
        "Irish" to listOf("gle", "ga"),
        "Welsh" to listOf("wel", "cym", "cy"),
        "Scottish Gaelic" to listOf("gla", "gd"),
        "Basque" to listOf("baq", "eus", "eu"),
        "Catalan" to listOf("cat", "ca"),
        "Galician" to listOf("glg", "gl"),
        "Afrikaans" to listOf("afr", "af"),
        "Swahili" to listOf("swa", "sw"),
        "Zulu" to listOf("zul", "zu"),
        "Xhosa" to listOf("xho", "xh"),
        "Amharic" to listOf("amh", "am"),
        "Somali" to listOf("som", "so"),
        "Yoruba" to listOf("yor", "yo"),
        "Igbo" to listOf("ibo", "ig"),
        "Hausa" to listOf("hau", "ha"),
        "Nepali" to listOf("nep", "ne"),
        "Sinhala" to listOf("sin", "si"),
        "Burmese" to listOf("bur", "mya", "my"),
        "Khmer" to listOf("khm", "km"),
        "Lao" to listOf("lao", "lo"),
        "Tibetan" to listOf("tib", "bod", "bo"),
        "Mongolian" to listOf("mon", "mn"),
        "Uzbek" to listOf("uzb", "uz"),
        "Kazakh" to listOf("kaz", "kk"),
        "Kyrgyz" to listOf("kir", "ky"),
        "Tajik" to listOf("tgk", "tg"),
        "Turkmen" to listOf("tuk", "tk"),
        "Azerbaijani" to listOf("aze", "az"),
        "Armenian" to listOf("arm", "hye", "hy"),
        "Georgian" to listOf("geo", "kat", "ka"),
        "Pashto" to listOf("pus", "ps"),
        "Kurdish" to listOf("kur", "ku"),
        "Sindhi" to listOf("snd", "sd"),
        "Kashmiri" to listOf("kas", "ks")
    )

    fun normalizeCodec(v: String?): String? {
        if (v.isNullOrBlank()) return null
        val s = v.uppercase(Locale.US).replace(Regex("""[.\-\s_]"""), "")
        return if (s in setOf("H265", "X265", "HEVC", "10BIT", "10BITX265", "HEVC10", "10B")) "HEVC" else null
    }

    fun normalizePrintQuality(text: String?, qualities: List<Quality> = emptyList()): String? {
        if (text.isNullOrBlank()) return null
        val isV2OrHqHdtc = Regex(
            """(?:v2[.\-\s_/]*hq[.\-\s_/]*(?:hdtc|hdts)|hq[.\-\s_/]*v2[.\-\s_/]*(?:hdtc|hdts)|v2[.\-\s_/]*(?:hdtc|hdts)|(?:hdtc|hdts)[.\-\s_/]*v2|hq[.\-\s_/]*(?:hdtc|hdts)|(?:hdtc|hdts)[.\-\s_/]*hq|\bv2\b[^\n\r]*\b(?:hdtc|hdts)\b|\b(?:hdtc|hdts)\b[^\n\r]*\bv2\b|\bhq\b[^\n\r]*\b(?:hdtc|hdts)\b|\b(?:hdtc|hdts)\b[^\n\r]*\bhq\b)""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(text)

        val detected = when {
            isV2OrHqHdtc -> "V2/HQ HDTC"
            Regex("""web[.\-\s_]*rip""", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "WEB-Rip"
            Regex("""hd[.\-\s_]*rip""", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "HD-Rip"
            Regex("""blu[.\-\s_]*ray|bd[.\-\s_]*rip|br[.\-\s_]*rip""", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "Blu-Ray"
            Regex("""web[.\-\s_]*dl""", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "WEB-DL"
            Regex("""hdtc|hdts|hd[.\-\s_]*tc|hd[.\-\s_]*ts""", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "HDTC"
            Regex("""hdcam""", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "HDCAM"
            Regex("""dvd[.\-\s_]*rip""", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "DVDRip"
            Regex("""\bHD\b""", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "WEB-DL"
            else -> null
        }

        if (qualities.isNotEmpty()) {
            if (isV2OrHqHdtc) {
                qualities.firstOrNull { q ->
                    val qNorm = q.name.lowercase(Locale.US).replace(Regex("""[.\-\s_/]+"""), "")
                    (qNorm.contains("v2") && qNorm.contains("hdtc")) ||
                        (qNorm.contains("hq") && qNorm.contains("hdtc")) ||
                        qNorm.contains("v2/hqhdtc") || qNorm.contains("v2hqhdtc") ||
                        qNorm.contains("v2hdtc") || qNorm.contains("hqhdtc")
                }?.let { return it.name }
            }
            if (detected != null) {
                val nd = detected.replace(Regex("""[.\-\s_/]+"""), "").lowercase(Locale.US)
                qualities.firstOrNull {
                    it.name.replace(Regex("""[.\-\s_/]+"""), "").lowercase(Locale.US) == nd
                }?.let { return it.name }
            }
            val nt = text.replace(Regex("""[.\-\s_/]+"""), "").lowercase(Locale.US)
            for (q in qualities) {
                val nq = q.name.replace(Regex("""[.\-\s_/]+"""), "").lowercase(Locale.US)
                if (nq.length > 2 && nt.contains(nq)) return q.name
            }
        }
        return detected
    }

    fun detectLanguageListFromText(text: String?, languages: List<Language> = emptyList()): List<String> {
        if (text.isNullOrBlank()) return emptyList()
        val lower = text.lowercase(Locale.US)
        val normalizedLower = lower.replace(Regex("""[.\-\s_]+"""), "")
        val isLineAudio = Regex("""\b(lines?|line[.\-\s_]*audio|clean[.\-\s_]*line|hq[.\-\s_]*line|line[.\-\s_]*dub(?:bed)?)\b""", RegexOption.IGNORE_CASE).containsMatchIn(text) ||
            Regex("""\b(line|lines)\b""", RegexOption.IGNORE_CASE).containsMatchIn(lower.replace(Regex("""[.\-_]"""), " "))

        val foundLangs = mutableListOf<String>()

        fun isLangOnlySubtitles(langName: String, codes: List<String> = emptyList()): Boolean {
            val tokens = (listOf(langName) + codes).filter { it.isNotBlank() }
            return tokens.any { tok ->
                val esc = Regex.escape(tok)
                Regex("""\b$esc[\s._-]*\b(subtitles?|subs?|esubs?|msubs?|softsubs?|hardsubs?|srts?)\b""", RegexOption.IGNORE_CASE)
                    .containsMatchIn(text)
            }
        }

        val isHindiSubOnly = isLangOnlySubtitles("Hindi", listOf("hin", "hi"))
        val isHindiPresent = !isHindiSubOnly && (
            Regex("""\b(hindi|hin)\b""", RegexOption.IGNORE_CASE).containsMatchIn(text) ||
                (normalizedLower.contains("hindi") &&
                    !Regex("""hindi[\s._-]*\b(subtitles?|subs?|esubs?|msubs?|softsubs?|hardsubs?|srts?)\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)) ||
                Regex("""(?:^|[^a-zA-Z0-9])hi(?![a-zA-Z0-9])""", RegexOption.IGNORE_CASE).containsMatchIn(text)
            )

        if (isHindiPresent) {
            if (isLineAudio) {
                val lineHindi = languages.firstOrNull {
                    val lNorm = it.name.lowercase(Locale.US).replace(Regex("""[.\-\s_()\[\]]+"""), "")
                    lNorm.contains("hindi") && lNorm.contains("line")
                }?.name ?: "Hindi (line)"
                foundLangs.add(lineHindi)
            } else {
                val regHindi = languages.firstOrNull {
                    it.name.lowercase(Locale.US).replace(Regex("""[.\-\s_()\[\]]+"""), "") == "hindi"
                }?.name ?: "Hindi"
                foundLangs.add(regHindi)
            }
        }

        fun checkSingleLang(langName: String) {
            val lLower = langName.lowercase(Locale.US)
            if (lLower.contains("hindi")) return
            val codes = LANG_SHORT_CODES[langName].orEmpty()
            if (isLangOnlySubtitles(langName, codes)) return
            val normLang = lLower.replace(Regex("""[.\-\s_()\[\]]+"""), "")
            if (normLang.isNotBlank() && normalizedLower.contains(normLang)) {
                val langSubRegex = Regex("""\b${Regex.escape(normLang)}[\s._-]*\b(subtitles?|subs?|esubs?|msubs?|softsubs?|hardsubs?|srts?)\b""", RegexOption.IGNORE_CASE)
                if (langSubRegex.containsMatchIn(text)) return
                if (!foundLangs.contains(langName)) foundLangs.add(langName)
                return
            }
            for (code in codes) {
                if (Regex("""(?:^|[^a-zA-Z0-9])${Regex.escape(code)}(?![a-zA-Z0-9])""", RegexOption.IGNORE_CASE).containsMatchIn(text)) {
                    if (!foundLangs.contains(langName)) foundLangs.add(langName)
                    break
                }
            }
        }

        if (languages.isNotEmpty()) {
            languages.forEach { checkSingleLang(it.name) }
        } else {
            listOf(
                "English", "Malayalam", "Tamil", "Telugu", "Punjabi", "Kannada", "Bengali",
                "Marathi", "Gujarati", "Urdu", "Korean", "Japanese", "Chinese", "Spanish",
                "French", "German", "Russian"
            ).forEach { checkSingleLang(it) }
        }

        if (Regex("""dual[ ._-]?audio""", RegexOption.IGNORE_CASE).containsMatchIn(text)) {
            if (foundLangs.isNotEmpty()) {
                if (foundLangs.size == 1 && foundLangs.none { it.contains("english", true) }) {
                    val eng = languages.firstOrNull { it.name.equals("english", true) }?.name ?: "English"
                    foundLangs.add(eng)
                }
            } else {
                val h = if (isLineAudio) {
                    languages.firstOrNull { it.name.contains("hindi", true) && it.name.contains("line", true) }?.name ?: "Hindi (line)"
                } else {
                    languages.firstOrNull { it.name.equals("hindi", true) }?.name ?: "Hindi"
                }
                val e = languages.firstOrNull { it.name.equals("english", true) }?.name ?: "English"
                foundLangs.add(h)
                foundLangs.add(e)
            }
        }
        return foundLangs
    }

    fun detectAudioLanguages(text: String?, languages: List<Language> = emptyList()): String? {
        if (text.isNullOrBlank()) return null
        val langs = detectLanguageListFromText(text, languages)
        return if (langs.isNotEmpty()) langs.joinToString(" / ") else null
    }

    fun detectMetadataForLink(
        text: String,
        url: String,
        languages: List<Language> = emptyList(),
        qualities: List<Quality> = emptyList()
    ): DetectedLinkMetadata {
        val lines = text.split(Regex("""\r?\n"""))
        var idx = lines.indexOfFirst { it.contains(url) }
        if (idx == -1) {
            runCatching {
                val path = URI(url).path.orEmpty()
                if (path.length > 2) idx = lines.indexOfFirst { it.contains(path) }
                if (idx == -1) {
                    val id = Regex("""/(?:u|l|file|d|get|drive|link)/([a-zA-Z0-9_-]+)""", RegexOption.IGNORE_CASE)
                        .find(path)?.groupValues?.getOrNull(1)
                    if (!id.isNullOrBlank()) idx = lines.indexOfFirst { it.contains(id) }
                }
            }
        }
        if (idx == -1) {
            val lu = url.lowercase(Locale.US)
            idx = lines.indexOfFirst { it.lowercase(Locale.US).contains(lu) }
        }

        val windowLines = if (idx != -1) {
            ((idx - 3)..(idx + 3)).mapNotNull { lines.getOrNull(it) }.joinToString(" ")
        } else text

        val lower = windowLines.lowercase(Locale.US)
        val qCat = parseQualityCategoryFromText(lower)
        val quality = if (qCat != "Other") (if (qCat == "2160p") "4K" else qCat) else null
        val codec = normalizeCodec(
            Regex("""\b(x265|x264|h[.\-_]?265|h[.\-_]?264|hevc|10bit|10-bit|av1)\b""", RegexOption.IGNORE_CASE)
                .find(lower)?.groupValues?.getOrNull(1)
        )
        val audio = detectAudioLanguages(lower, languages)
        val hasRange = isEpisodeRange(lower)
        val isMkv = lower.contains(".mkv") || (hasRange && !lower.contains(".zip"))
        val isZip = lower.contains(".zip")
        val year = Regex("""\b(19\d{2}|20\d{2})\b""").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()

        var season: Int? = null
        var episode: Int? = null

        fun parseLineSE(s: String, blockEp: Boolean): Pair<Int?, Int?> {
            var se: Int? = null
            var ep: Int? = null
            val comb = if (blockEp) null else (SE_COMBINED_1.find(s) ?: SE_COMBINED_2.find(s) ?: SE_COMBINED_3.find(s))
            if (comb != null) {
                se = comb.groupValues.getOrNull(1)?.toIntOrNull()
                ep = comb.groupValues.getOrNull(2)?.toIntOrNull()
            } else {
                val sMatch = S_ONLY_REGEX.find(s)
                val eMatch = if (blockEp) null else E_ONLY_REGEX.find(s)
                se = (sMatch?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
                    ?: sMatch?.groupValues?.getOrNull(2)?.takeIf { it.isNotBlank() }
                    ?: sMatch?.groupValues?.getOrNull(3))?.toIntOrNull()
                ep = (eMatch?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
                    ?: eMatch?.groupValues?.getOrNull(2)?.takeIf { it.isNotBlank() }
                    ?: eMatch?.groupValues?.getOrNull(3))?.toIntOrNull()
            }
            return se to ep
        }

        if (idx != -1) {
            for (i in idx downTo maxOf(0, idx - 50)) {
                val lowerLine = lines.getOrElse(i) { "" }.lowercase(Locale.US)
                val hasRangeLine = isEpisodeRange(lowerLine)
                val (se, ep) = parseLineSE(lowerLine, hasRangeLine)
                if (season == null && se != null) season = se
                if (episode == null && ep != null) episode = ep
                if (season != null && episode != null) break
                if (season != null && Regex("""season\s*\d+|s\d+\b""", RegexOption.IGNORE_CASE).containsMatchIn(lowerLine) &&
                    !Regex("""episode|ep\s*\d+""", RegexOption.IGNORE_CASE).containsMatchIn(lowerLine)
                ) break
            }
        }
        if (season == null && episode == null) {
            val (se, ep) = parseLineSE(lower, hasRange)
            season = se; episode = ep
        }
        if (season == null && episode == null) {
            val fullLower = text.lowercase(Locale.US)
            val (se, ep) = parseLineSE(fullLower, isEpisodeRange(fullLower))
            season = se; episode = ep
        }

        val isSingleEp = episode != null && !hasRange
        val packRegex = Regex("""full\s*season|complete\s*season|all\s*episodes""", RegexOption.IGNORE_CASE)
        val isFullMkv = !isSingleEp && ((packRegex.containsMatchIn(lower) || hasRange) && isMkv)
        val isFullZip = !isSingleEp && ((packRegex.containsMatchIn(lower) || hasRange) && isZip)

        return DetectedLinkMetadata(
            qualityLabel = quality,
            codecLabel = codec,
            audioLabel = audio,
            subtitleLabel = if (Regex("""subtitles|subs|softsub|hardsub|esub|esubs|msub|msubs""", RegexOption.IGNORE_CASE).containsMatchIn(lower)) "Yes" else null,
            printQualityLabel = normalizePrintQuality(lower, qualities),
            season = season,
            episode = episode,
            year = year,
            isFullSeasonMkv = isFullMkv,
            isFullSeasonZip = isFullZip
        )
    }

    fun detectFromFilename(
        fileName: String?,
        finalUrl: String?,
        languages: List<Language> = emptyList(),
        qualities: List<Quality> = emptyList(),
        rawUrl: String? = null
    ): DetectedLinkMetadata {
        val source = "${fileName.orEmpty()} ${finalUrl.orEmpty()} ${rawUrl.orEmpty()}".lowercase(Locale.US)
        val qCat = parseQualityCategoryFromText(source)
        val quality = if (qCat != "Other") (if (qCat == "2160p") "4K" else qCat) else null
        val codec = normalizeCodec(
            Regex("""\b(x265|x264|h[.\-_]?265|h[.\-_]?264|hevc|10bit|10-bit|av1)\b""", RegexOption.IGNORE_CASE)
                .find(source)?.groupValues?.getOrNull(1)
        )
        val audio = detectAudioLanguages(source, languages)
        val subtitle = if (Regex("""subtitles|subs|softsub|hardsub|esub|esubs|msub|msubs""", RegexOption.IGNORE_CASE).containsMatchIn(source)) "Subtitles" else null
        val printQuality = normalizePrintQuality(source, qualities)
        val year = Regex("""\b(19\d{2}|20\d{2})\b""").find(source)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val hasRange = isEpisodeRange(source)

        var season: Int? = null
        var episode: Int? = null
        var isFullMkv = false
        var isFullZip = false

        val comb = if (hasRange) null else (SE_COMBINED_1.find(source) ?: SE_COMBINED_2.find(source) ?: SE_COMBINED_3.find(source))
        if (comb != null) {
            season = comb.groupValues.getOrNull(1)?.toIntOrNull()
            episode = comb.groupValues.getOrNull(2)?.toIntOrNull()
        } else {
            val sMatch = S_ONLY_REGEX.find(source)
            if (sMatch != null) {
                season = (sMatch.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() }
                    ?: sMatch.groupValues.getOrNull(2)?.takeIf { it.isNotBlank() }
                    ?: sMatch.groupValues.getOrNull(3))?.toIntOrNull()
                val eMatch = if (hasRange) null else E_ONLY_REGEX.find(source)
                if (eMatch != null) {
                    episode = (eMatch.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() }
                        ?: eMatch.groupValues.getOrNull(2)?.takeIf { it.isNotBlank() }
                        ?: eMatch.groupValues.getOrNull(3))?.toIntOrNull()
                } else {
                    if (source.contains(".mkv")) isFullMkv = true
                    if (source.contains(".zip")) isFullZip = true
                    if (hasRange && !isFullMkv && !isFullZip) isFullMkv = true
                }
            } else {
                val eOnly = if (hasRange) null else E_ONLY_REGEX.find(source)
                if (eOnly != null && !Regex("""\b(movie|film)\b""", RegexOption.IGNORE_CASE).containsMatchIn(source)) {
                    episode = (eOnly.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() }
                        ?: eOnly.groupValues.getOrNull(2)?.takeIf { it.isNotBlank() }
                        ?: eOnly.groupValues.getOrNull(3))?.toIntOrNull()
                    season = 1
                }
            }
        }

        return DetectedLinkMetadata(
            qualityLabel = quality,
            codecLabel = codec,
            audioLabel = audio,
            subtitleLabel = subtitle,
            printQualityLabel = printQuality,
            season = season,
            episode = episode,
            year = year,
            isFullSeasonMkv = isFullMkv,
            isFullSeasonZip = isFullZip
        )
    }

    fun buildMismatchWarnings(
        result: LinkCheckResult,
        all: List<LinkCheckResult>,
        languages: List<Language> = emptyList(),
        qualities: List<Quality> = emptyList()
    ): List<String> {
        val warnings = mutableListOf<String>()
        val fileMeta = detectFromFilename(result.fileName, result.finalUrl, languages, qualities)

        if (!result.qualityLabel.isNullOrBlank() && !fileMeta.qualityLabel.isNullOrBlank() &&
            !result.qualityLabel.equals(fileMeta.qualityLabel, true)
        ) {
            warnings.add("Post says ${result.qualityLabel}, file suggests ${fileMeta.qualityLabel}")
        }

        val postCodec = normalizeCodec(result.codecLabel)
        val fileCodec = normalizeCodec(fileMeta.codecLabel)
        if (postCodec != null && fileCodec != null && postCodec != fileCodec) {
            warnings.add("Post says $postCodec, file suggests $fileCodec")
        }

        if (!result.printQualityLabel.isNullOrBlank() && !fileMeta.printQualityLabel.isNullOrBlank() &&
            result.printQualityLabel != fileMeta.printQualityLabel
        ) {
            warnings.add("Post says ${result.printQualityLabel}, file suggests ${fileMeta.printQualityLabel}")
        }

        if (!result.audioLabel.isNullOrBlank() && !fileMeta.audioLabel.isNullOrBlank()) {
            val a = result.audioLabel.lowercase(Locale.US)
            val b = fileMeta.audioLabel.lowercase(Locale.US)
            if (a != b && !(a.contains("dual") && b.contains("dual"))) {
                warnings.add("Post says ${result.audioLabel}, file suggests ${fileMeta.audioLabel}")
            }
        }

        if (!result.subtitleLabel.isNullOrBlank() && fileMeta.subtitleLabel == null && !result.fileName.isNullOrBlank()) {
            warnings.add("Post says subtitles, but filename does not suggest subtitles")
        }

        val dupQualities = all.filter { it.url == result.url }.mapNotNull { it.qualityLabel }.distinct()
        if (dupQualities.size > 1) {
            warnings.add("Same link reused for multiple qualities: ${dupQualities.joinToString(", ")}")
        }

        if (!result.fileName.isNullOrBlank()) {
            val sameFile = all.filter { it.fileName == result.fileName }
            val sameFileQuals = sameFile.mapNotNull { it.qualityLabel }.distinct()
            if (sameFile.size > 1 && sameFileQuals.size > 1) {
                warnings.add("Same file name reused across qualities: ${sameFileQuals.joinToString(", ")}")
            }
        }

        if (result.fileSize > 0L && !result.qualityLabel.isNullOrBlank()) {
            val mb = result.fileSize.toDouble() / (1000.0 * 1000.0)
            val gb = mb / 1000.0
            val qUpper = result.qualityLabel.uppercase(Locale.US)
            if (mb < 20.0) warnings.add("File size is suspiciously small (< 20MB)")
            if (qUpper == "1080P" && gb < 0.5) warnings.add("Suspiciously small for 1080p")
            if (qUpper == "720P" && gb < 0.25) warnings.add("Suspiciously small for 720p")
            if (qUpper == "480P" && gb > 3.5) warnings.add("Suspiciously large for 480p")
            if ((qUpper == "2160P" || qUpper == "4K") && gb < 1.2) warnings.add("Suspiciously small for 4K")
        }

        return warnings.distinct()
    }

    // ==================== 8. PAGINATION HELPER (LinkCheckerModal.tsx) ====================

    /** Returns Int items for page numbers and null to represent "..." ellipsis. */
    fun getPaginationPages(current: Int, total: Int): List<Int?> {
        if (total <= 7) {
            return (1..total.coerceAtLeast(1)).toList()
        }
        val pages = mutableListOf<Int?>()
        pages.add(1)
        if (current > 3) pages.add(null)
        val start = maxOf(2, current - 1)
        val end = minOf(total - 1, current + 1)
        for (i in start..end) pages.add(i)
        if (current < total - 2) pages.add(null)
        pages.add(total)
        return pages
    }
}
