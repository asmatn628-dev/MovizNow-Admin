package com.moviznow.admin.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.DomainSettings
import com.moviznow.admin.data.model.Episode
import com.moviznow.admin.data.model.LinkCheckResult
import com.moviznow.admin.data.model.LinkDef
import com.moviznow.admin.data.model.Season
import com.moviznow.admin.data.model.TmdbSearchResult
import com.moviznow.admin.data.model.TrailerItem
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.viewmodel.AdminUiState

@Composable
fun ContentFormDialog(
    initial: ContentItem,
    state: AdminUiState,
    onSearchTmdb: (String, String) -> Unit,
    onClearTmdb: () -> Unit,
    onMasterFetchTmdb: (Int, String, (TmdbSearchResult, List<Season>) -> Unit) -> Unit,
    onMasterFetchByImdb: (String, (TmdbSearchResult, List<Season>) -> Unit) -> Unit,
    onFetchImdb: (String, (title: String?, overview: String?, runtime: String?, genres: List<String>) -> Unit) -> Unit,
    onSearchYoutube: (String, (String, String?) -> Unit) -> Unit,
    onShortenUrl: (String, (String) -> Unit) -> Unit,
    onDetectLinkMeta: (String, (LinkCheckResult) -> Unit) -> Unit,
    onExtractLinks: (String) -> Unit,
    onClearExtracted: () -> Unit,
    onInspectLinks: (String, ContentItem?) -> Unit,
    onRunWaterfall: (String) -> Unit,
    onStopLinkChecker: () -> Unit,
    onLoadCatalogPosts: (String, String, Int) -> Unit,
    onOpenBatchReview: () -> Unit,
    onSaveDomainSettings: (DomainSettings) -> Unit,
    onSaveGenre: (String?, String) -> Unit,
    onDeleteGenre: (String) -> Unit,
    onSaveLanguage: (String?, String) -> Unit,
    onDeleteLanguage: (String) -> Unit,
    onSaveQuality: (String?, String, String?) -> Unit,
    onDeleteQuality: (String) -> Unit,
    onFetchMDriveSubEpisodes: (String) -> Unit = {},
    onOpenExistingContent: (ContentItem) -> Unit = {},
    onFetchYoutubeTitle: (String, (String) -> Unit) -> Unit = { _, _ -> },
    onRetryUrls: (List<String>, ContentItem?) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
    onSave: (ContentItem, Boolean) -> Unit
) {
    var title by remember { mutableStateOf(initial.title) }
    var secondTitle by remember { mutableStateOf(initial.secondTitle.orEmpty()) }
    var type by remember { mutableStateOf(initial.type) }
    var status by remember { mutableStateOf(initial.status) }
    var year by remember { mutableStateOf(initial.year.toString()) }
    var releaseDate by remember { mutableStateOf(initial.releaseDate.orEmpty()) }
    var posterUrl by remember { mutableStateOf(initial.posterUrl) }
    var backdropUrl by remember { mutableStateOf(initial.backdropUrl.orEmpty()) }
    var description by remember { mutableStateOf(initial.description) }
    var trailerUrl by remember { mutableStateOf(initial.trailerUrl) }
    var trailerTitle by remember { mutableStateOf(initial.trailerTitle.orEmpty()) }
    var trailerYoutubeTitle by remember { mutableStateOf(initial.trailerYoutubeTitle.orEmpty()) }
    var trailerSeasonNumber by remember { mutableStateOf(initial.trailerSeasonNumber?.toString().orEmpty()) }
    var trailers by remember { mutableStateOf(initial.trailers) }
    var sampleUrl by remember { mutableStateOf(initial.sampleUrl.orEmpty()) }
    var imdbLink by remember { mutableStateOf(initial.imdbLink.orEmpty()) }
    var imdbRating by remember { mutableStateOf(initial.imdbRating.orEmpty()) }
    var runtime by remember { mutableStateOf(initial.runtime.orEmpty()) }
    var country by remember { mutableStateOf(initial.country.orEmpty()) }
    var ottPlatform by remember { mutableStateOf(initial.ottPlatform.orEmpty()) }
    var castText by remember { mutableStateOf(initial.cast.joinToString(", ")) }
    var orderText by remember { mutableStateOf(initial.order.toString()) }
    var subtitles by remember { mutableStateOf(initial.subtitles) }
    var isUpcoming by remember { mutableStateOf(initial.isUpcoming) }
    var upcomingDate by remember { mutableStateOf(initial.upcomingDate.orEmpty()) }
    var notifyUsersOnPublish by remember { mutableStateOf(false) }

    var selectedGenres by remember { mutableStateOf(initial.genreIds.toSet()) }
    var selectedLangs by remember { mutableStateOf(initial.languageIds.toSet()) }
    var qualityId by remember { mutableStateOf(initial.qualityId.orEmpty()) }

    var movieLinks by remember { mutableStateOf(initial.movieLinks) }
    var newLinkName by remember { mutableStateOf("") }
    var newLinkUrl by remember { mutableStateOf("") }
    var newLinkSize by remember { mutableStateOf("") }
    var newLinkUnit by remember { mutableStateOf("MB") }

    var seasons by remember { mutableStateOf(initial.seasons) }
    var newSeasonNum by remember { mutableStateOf((initial.seasons.size + 1).toString()) }
    var editingSeasonIdx by remember { mutableStateOf<Int?>(null) }

    var showAutoFill by remember { mutableStateOf(false) }
    var autoFillRawText by remember { mutableStateOf("") }
    var showDescCastSection by remember { mutableStateOf(description.isNotBlank() || castText.isNotBlank()) }
    var showMultiTrailers by remember { mutableStateOf(trailers.isNotEmpty() || trailerYoutubeTitle.isNotBlank() || trailerSeasonNumber.isNotBlank()) }
    var newExtraTrailerTitle by remember { mutableStateOf("") }
    var newExtraTrailerUrl by remember { mutableStateOf("") }
    var newExtraTrailerSeason by remember { mutableStateOf("") }

    var extractSourceUrl by remember { mutableStateOf("") }
    var showMasterFetchModal by remember { mutableStateOf(false) }
    var showTaxonomyModal by remember { mutableStateOf(false) }
    var showLinkCheckerModal by remember { mutableStateOf(false) }

    val similarSuggestions = remember(title, state.contentList, initial.id) {
        val q = title.trim().lowercase()
        if (q.length < 3) emptyList()
        else state.contentList.filter {
            it.id != initial.id && (it.title.lowercase().contains(q) || (it.secondTitle?.lowercase()?.contains(q) == true))
        }.take(4)
    }

    val buildDraftContent: () -> ContentItem = {
        ContentItem(
            id = initial.id,
            type = type,
            title = title.trim(),
            secondTitle = secondTitle.trim().ifBlank { null },
            description = description.trim(),
            posterUrl = posterUrl.trim(),
            backdropUrl = backdropUrl.trim().ifBlank { null },
            trailerUrl = trailerUrl.trim(),
            trailerTitle = trailerTitle.trim().ifBlank { null },
            trailerYoutubeTitle = trailerYoutubeTitle.trim().ifBlank { null },
            trailerSeasonNumber = trailerSeasonNumber.toIntOrNull(),
            trailers = trailers,
            sampleUrl = sampleUrl.trim().ifBlank { null },
            imdbLink = imdbLink.trim().ifBlank { null },
            imdbRating = imdbRating.trim().ifBlank { null },
            genreIds = selectedGenres.toList(),
            languageIds = selectedLangs.toList(),
            qualityId = qualityId.ifBlank { null },
            cast = castText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
            year = year.toIntOrNull() ?: 2026,
            releaseDate = releaseDate.trim().ifBlank { null },
            runtime = runtime.trim().ifBlank { null },
            country = country.trim().ifBlank { null },
            ottPlatform = ottPlatform.trim().ifBlank { null },
            subtitles = subtitles,
            status = status,
            isUpcoming = isUpcoming,
            upcomingDate = upcomingDate.trim().ifBlank { null },
            order = orderText.toIntOrNull() ?: 0,
            chunkId = initial.chunkId,
            createdAt = initial.createdAt,
            updatedAt = initial.updatedAt,
            addedBy = initial.addedBy,
            addedByRole = initial.addedByRole,
            addedByName = initial.addedByName,
            movieLinks = movieLinks,
            seasons = seasons
        )
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (initial.id.isBlank()) "Add Content" else "Edit ${initial.title}",
                        color = MovizColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row {
                        OutlinedButton(
                            onClick = { showAutoFill = !showAutoFill },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Amber)
                            Text(" Auto-Fill", fontSize = 11.sp, color = MovizColors.Amber)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            onClick = { showMasterFetchModal = true },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color(0xFF082F49)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Default.TravelExplore, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text(" Master Fetch", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                    }
                }

                if (showAutoFill) {
                    Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.4f)), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Auto-Fill from Raw Description / Post Text (Movie & Multi-Season)", color = MovizColors.Amber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            OutlinedTextField(
                                value = autoFillRawText,
                                onValueChange = { autoFillRawText = it },
                                label = { Text("Paste Telegram/Website text with seasons, episodes, links, cast...") },
                                minLines = 3,
                                maxLines = 5,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { showAutoFill = false }) { Text("Cancel", fontSize = 11.sp) }
                                Button(
                                    onClick = {
                                        val parsed = ChunkCodec.autoFillContentFromText(autoFillRawText, buildDraftContent())
                                        type = parsed.type
                                        title = parsed.title
                                        year = parsed.year.toString()
                                        parsed.imdbRating?.let { imdbRating = it }
                                        parsed.runtime?.let { runtime = it }
                                        parsed.releaseDate?.let { releaseDate = it }
                                        parsed.sampleUrl?.let { sampleUrl = it }
                                        parsed.imdbLink?.let { imdbLink = it }
                                        if (parsed.cast.isNotEmpty()) castText = parsed.cast.joinToString(", ")
                                        if (parsed.trailerUrl.isNotBlank()) trailerUrl = parsed.trailerUrl
                                        if (parsed.posterUrl.isNotBlank()) posterUrl = parsed.posterUrl
                                        if (parsed.description.isNotBlank()) description = parsed.description
                                        movieLinks = parsed.movieLinks
                                        if (parsed.seasons.isNotEmpty()) seasons = parsed.seasons
                                        showAutoFill = false
                                        autoFillRawText = ""
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Amber, contentColor = Color.Black)
                                ) { Text("Parse & Fill All", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }

                // Type & Status
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("movie", "series").forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.uppercase(), fontSize = 11.sp) })
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    listOf("published", "draft", "selected_content").forEach { s ->
                        FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s.replace("_", " ").uppercase(), fontSize = 11.sp) })
                    }
                }

                // Titles & Swap
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title *") }, singleLine = true, modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        val tmp = title
                        title = secondTitle
                        secondTitle = tmp
                    }) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = "Swap Title & 2nd Title", tint = MovizColors.Emerald)
                    }
                    OutlinedTextField(value = secondTitle, onValueChange = { secondTitle = it }, label = { Text("2nd Title") }, singleLine = true, modifier = Modifier.weight(1f))
                }

                // Similar Title Suggestions (Clickable Duplicate Guard)
                if (similarSuggestions.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MovizColors.Amber.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Similar Catalog Titles Detected (Tap to Open Existing):", color = MovizColors.Amber, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            similarSuggestions.forEach { sim ->
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MovizColors.BgElevated,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onDismiss()
                                            onOpenExistingContent(sim)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${sim.title} (${sim.year} • ${sim.type})", color = MovizColors.TextPrimary, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            StatusBadge(text = sim.status.uppercase(), color = MovizColors.Sky)
                                            StatusBadge(text = "Open →", color = MovizColors.Emerald)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Year") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(0.8f))
                    OutlinedTextField(value = releaseDate, onValueChange = { releaseDate = it }, label = { Text("Release Date") }, singleLine = true, modifier = Modifier.weight(1.2f))
                    OutlinedTextField(value = orderText, onValueChange = { orderText = it }, label = { Text("Order") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(0.7f))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = imdbRating, onValueChange = { imdbRating = it }, label = { Text("IMDb ★") }, singleLine = true, modifier = Modifier.weight(0.8f))
                    OutlinedTextField(value = runtime, onValueChange = { runtime = it }, label = { Text("Runtime") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Country") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = ottPlatform, onValueChange = { ottPlatform = it }, label = { Text("OTT") }, singleLine = true, modifier = Modifier.weight(1f))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = imdbLink, onValueChange = { imdbLink = it }, label = { Text("IMDb URL or ttID") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = {
                        onFetchImdb(imdbLink.ifBlank { title }) { fTitle, fSummary, fRuntime, fGenres ->
                            if (title.isBlank() && !fTitle.isNullOrBlank()) title = fTitle
                            if (!fSummary.isNullOrBlank()) description = fSummary
                            if (!fRuntime.isNullOrBlank()) runtime = fRuntime
                            if (fGenres.isNotEmpty()) {
                                val matched = state.genres.filter { g -> fGenres.any { fg -> fg.equals(g.name, true) } }.map { it.id }
                                if (matched.isNotEmpty()) selectedGenres = selectedGenres + matched
                            }
                        }
                    }) { Text("IMDb Fetch", fontSize = 11.sp) }
                }

                // Poster & Backdrop with previews
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (posterUrl.isNotBlank()) {
                        AsyncImage(
                            model = posterUrl,
                            contentDescription = "Poster",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.width(44.dp).height(62.dp).clip(RoundedCornerShape(6.dp))
                        )
                    }
                    OutlinedTextField(value = posterUrl, onValueChange = { posterUrl = it }, label = { Text("Poster URL") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (backdropUrl.isNotBlank()) {
                        AsyncImage(
                            model = backdropUrl,
                            contentDescription = "Backdrop",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.width(72.dp).height(44.dp).clip(RoundedCornerShape(6.dp))
                        )
                    }
                    OutlinedTextField(value = backdropUrl, onValueChange = { backdropUrl = it }, label = { Text("Backdrop URL") }, singleLine = true, modifier = Modifier.weight(1f))
                }

                // Trailers
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = trailerUrl, onValueChange = { trailerUrl = it }, label = { Text("Primary Trailer URL") }, singleLine = true, modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = {
                            if (trailerUrl.isNotBlank()) {
                                onFetchYoutubeTitle(trailerUrl) { fetchedTitle ->
                                    trailerYoutubeTitle = fetchedTitle
                                    if (trailerTitle.isBlank()) trailerTitle = fetchedTitle
                                }
                            }
                        },
                        enabled = trailerUrl.isNotBlank()
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "Fetch YT Title", tint = MovizColors.Amber)
                    }
                    OutlinedButton(onClick = {
                        onSearchYoutube(title) { url, vTitle ->
                            trailerUrl = url
                            if (!vTitle.isNullOrBlank()) {
                                trailerYoutubeTitle = vTitle
                                if (trailerTitle.isBlank()) trailerTitle = vTitle
                            }
                        }
                    }) {
                        Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" YT", fontSize = 11.sp)
                    }
                    TextButton(onClick = { showMultiTrailers = !showMultiTrailers }) {
                        Text("+${trailers.size}", fontSize = 11.sp, color = MovizColors.Sky)
                    }
                }

                if (showMultiTrailers) {
                    Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Trailer Details & Extra Trailers (${trailers.size})", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(value = trailerTitle, onValueChange = { trailerTitle = it }, label = { Text("Primary Label") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = trailerSeasonNumber, onValueChange = { trailerSeasonNumber = it.filter { ch -> ch.isDigit() } }, label = { Text("Season #") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.width(88.dp))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(value = trailerYoutubeTitle, onValueChange = { trailerYoutubeTitle = it }, label = { Text("YouTube Video Title") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedButton(
                                    onClick = {
                                        if (trailerUrl.isNotBlank()) {
                                            onFetchYoutubeTitle(trailerUrl) { yt ->
                                                trailerYoutubeTitle = yt
                                                if (trailerTitle.isBlank()) trailerTitle = yt
                                            }
                                        }
                                    },
                                    enabled = trailerUrl.isNotBlank()
                                ) { Text("Fetch", fontSize = 10.sp) }
                            }

                            trailers.forEachIndexed { idx, tr ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${tr.title.ifBlank { "Trailer ${idx + 1}" }}${tr.seasonNumber?.let { " [S$it]" }.orEmpty()}", color = MovizColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${tr.youtubeTitle?.let { "$it • " } ?: ""}${tr.url}", color = MovizColors.TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Row {
                                        IconButton(onClick = {
                                            onFetchYoutubeTitle(tr.url) { yt ->
                                                trailers = trailers.mapIndexed { i, x ->
                                                    if (i == idx) x.copy(youtubeTitle = yt, title = x.title.ifBlank { yt }) else x
                                                }
                                            }
                                        }, modifier = Modifier.size(26.dp)) {
                                            Icon(Icons.Default.AutoAwesome, contentDescription = "Fetch YT Title", tint = MovizColors.Amber, modifier = Modifier.size(14.dp))
                                        }
                                        IconButton(onClick = { trailers = trailers.filterIndexed { i, _ -> i != idx } }, modifier = Modifier.size(26.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(value = newExtraTrailerTitle, onValueChange = { newExtraTrailerTitle = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.weight(0.9f))
                                OutlinedTextField(value = newExtraTrailerSeason, onValueChange = { newExtraTrailerSeason = it.filter { ch -> ch.isDigit() } }, label = { Text("S#") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.width(56.dp))
                                OutlinedTextField(value = newExtraTrailerUrl, onValueChange = { newExtraTrailerUrl = it }, label = { Text("YouTube URL") }, singleLine = true, modifier = Modifier.weight(1.2f))
                                IconButton(
                                    onClick = {
                                        if (newExtraTrailerUrl.isNotBlank()) {
                                            onFetchYoutubeTitle(newExtraTrailerUrl.trim()) { yt ->
                                                newExtraTrailerTitle = yt
                                            }
                                        }
                                    },
                                    enabled = newExtraTrailerUrl.isNotBlank(),
                                    modifier = Modifier.size(28.dp)
                                ) { Icon(Icons.Default.AutoAwesome, contentDescription = "Auto-title", tint = MovizColors.Amber, modifier = Modifier.size(15.dp)) }
                                Button(onClick = {
                                    if (newExtraTrailerUrl.isNotBlank()) {
                                        trailers = trailers + TrailerItem(
                                            id = "tr_${System.currentTimeMillis()}",
                                            title = newExtraTrailerTitle.ifBlank { "Trailer ${trailers.size + 1}" },
                                            url = newExtraTrailerUrl.trim(),
                                            youtubeTitle = newExtraTrailerTitle.trim().ifBlank { null },
                                            seasonNumber = newExtraTrailerSeason.toIntOrNull()
                                        )
                                        newExtraTrailerTitle = ""
                                        newExtraTrailerUrl = ""
                                        newExtraTrailerSeason = ""
                                    }
                                }) { Text("Add", fontSize = 11.sp) }
                            }
                        }
                    }
                }

                // Collapsible Description & Cast
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MovizColors.BgElevated,
                    modifier = Modifier.fillMaxWidth().clickable { showDescCastSection = !showDescCastSection }
                ) {
                    Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Description & Cast", color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Icon(if (showDescCastSection) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
                    }
                }
                if (showDescCastSection) {
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Synopsis / Description") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = castText, onValueChange = { castText = it }, label = { Text("Cast (comma-separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }

                // Taxonomy + Manage button
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Genres, Languages & Quality", color = MovizColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { showTaxonomyModal = true }) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Emerald)
                        Text(" Manage Taxonomy", fontSize = 11.sp, color = MovizColors.Emerald)
                    }
                }

                if (state.genres.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.genres.forEach { g ->
                            FilterChip(
                                selected = selectedGenres.contains(g.id),
                                onClick = { selectedGenres = if (selectedGenres.contains(g.id)) selectedGenres - g.id else selectedGenres + g.id },
                                label = { Text(g.name, fontSize = 11.sp) }
                            )
                        }
                    }
                }
                if (state.languages.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.languages.forEach { l ->
                            FilterChip(
                                selected = selectedLangs.contains(l.id),
                                onClick = { selectedLangs = if (selectedLangs.contains(l.id)) selectedLangs - l.id else selectedLangs + l.id },
                                label = { Text(l.name, fontSize = 11.sp) }
                            )
                        }
                    }
                }
                if (state.qualities.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.qualities.forEach { q ->
                            FilterChip(
                                selected = qualityId == q.id,
                                onClick = { qualityId = if (qualityId == q.id) "" else q.id },
                                label = { Text(q.name, fontSize = 11.sp) }
                            )
                        }
                    }
                }

                // Toggles & Sample
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Subtitles Available", color = MovizColors.TextPrimary, fontSize = 13.sp)
                    Switch(checked = subtitles, onCheckedChange = { subtitles = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Mark as Upcoming", color = MovizColors.TextPrimary, fontSize = 13.sp)
                    Switch(checked = isUpcoming, onCheckedChange = { isUpcoming = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Amber))
                }
                if (isUpcoming) {
                    OutlinedTextField(value = upcomingDate, onValueChange = { upcomingDate = it }, label = { Text("Expected Upcoming Date (e.g. Oct 2026)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(value = sampleUrl, onValueChange = { sampleUrl = it }, label = { Text("Sample Video URL (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                if (status == "published") {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Notify All Users on Save", color = MovizColors.Emerald, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Switch(checked = notifyUsersOnPublish, onCheckedChange = { notifyUsersOnPublish = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                    }
                }

                HorizontalDivider(color = MovizColors.Border)

                // Link Checker Modal & MDrive/HubCloud Extractor
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { showLinkCheckerModal = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Purple),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Open LinkCheckerModal", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Quick MDrive / HubCloud Extractor", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = extractSourceUrl, onValueChange = { extractSourceUrl = it }, label = { Text("Paste MDrive / HubCloud URL") }, singleLine = true, modifier = Modifier.weight(1f))
                            Button(onClick = { onExtractLinks(extractSourceUrl) }, enabled = !state.isExtractingLinks && extractSourceUrl.isNotBlank()) {
                                if (state.isExtractingLinks) CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                else Text("Extract", fontSize = 11.sp)
                            }
                        }
                        if (state.extractedLinks.isNotEmpty()) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Found ${state.extractedLinks.size} link(s)", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                TextButton(onClick = onClearExtracted) { Text("Clear", fontSize = 11.sp) }
                            }
                            state.extractedLinks.forEach { cand ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("${cand.title} (${cand.size} ${cand.unit})", color = MovizColors.TextPrimary, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (type == "movie") {
                                        TextButton(onClick = {
                                            movieLinks = movieLinks + LinkDef(
                                                id = "lnk_${System.currentTimeMillis()}_${movieLinks.size}",
                                                name = cand.title.ifBlank { "Download" },
                                                url = cand.url,
                                                size = cand.size,
                                                unit = cand.unit.ifBlank { "MB" }
                                            )
                                        }) { Text("+ Movie", fontSize = 11.sp, color = MovizColors.Emerald) }
                                    }
                                }
                            }
                        }
                    }
                }

                // Links / Seasons Editor
                if (type == "movie") {
                    Text("Movie Links (${movieLinks.size})", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    EditableLinkListSection(
                        links = movieLinks,
                        hubcloudDomain = state.domainSettings.hubcloud,
                        onLinksChange = { movieLinks = it },
                        onDetectLinkMeta = onDetectLinkMeta,
                        onShortenUrl = onShortenUrl
                    )

                    Text("Resolution Presets:", color = MovizColors.TextMuted, fontSize = 10.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("480p", "720p", "1080p", "2160p 4K").forEach { res ->
                            FilterChip(selected = newLinkName == res, onClick = { newLinkName = res }, label = { Text(res, fontSize = 10.sp) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = newLinkName, onValueChange = { newLinkName = it }, label = { Text("Label (1080p)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = newLinkSize, onValueChange = { newLinkSize = it }, label = { Text("Size") }, singleLine = true, modifier = Modifier.weight(0.7f))
                        FilterChip(selected = newLinkUnit == "GB", onClick = { newLinkUnit = if (newLinkUnit == "GB") "MB" else "GB" }, label = { Text(newLinkUnit, fontSize = 10.sp) })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = newLinkUrl, onValueChange = { newLinkUrl = it }, label = { Text("Download URL") }, singleLine = true, modifier = Modifier.weight(1f))
                        IconButton(onClick = {
                            if (newLinkUrl.isNotBlank()) {
                                onDetectLinkMeta(newLinkUrl) { res ->
                                    if (newLinkName.isBlank()) newLinkName = ChunkCodec.getItemQualityCategory(res)
                                    if (!res.fileSizeText.isNullOrBlank()) {
                                        val sz = res.fileSizeText
                                        newLinkSize = sz.replace(Regex("[^0-9.]"), "")
                                        newLinkUnit = if (sz.contains("GB", true)) "GB" else "MB"
                                    }
                                }
                            }
                        }) { Icon(Icons.Default.AutoAwesome, contentDescription = "Detect", tint = MovizColors.Amber) }
                        IconButton(onClick = { if (newLinkUrl.isNotBlank()) onShortenUrl(newLinkUrl) { newLinkUrl = it } }) {
                            Icon(Icons.Default.Compress, contentDescription = "Shorten", tint = MovizColors.Sky)
                        }
                        OutlinedButton(onClick = {
                            if (newLinkUrl.isNotBlank()) {
                                val cleanedSize = newLinkSize.replace("GB", "", true).replace("MB", "", true).trim()
                                val inferredUnit = if (newLinkSize.contains("GB", true)) "GB" else newLinkUnit
                                movieLinks = movieLinks + LinkDef(
                                    id = "lnk_${System.currentTimeMillis()}",
                                    name = newLinkName.ifBlank { "Download" },
                                    url = ChunkCodec.normalizeHubcloudDomain(newLinkUrl.trim(), state.domainSettings.hubcloud),
                                    size = cleanedSize,
                                    unit = inferredUnit
                                )
                                newLinkName = ""
                                newLinkUrl = ""
                                newLinkSize = ""
                            }
                        }) { Text("Add") }
                    }
                } else {
                    Text("Seasons (${seasons.size}) — tap to edit Episodes / ZIP / MKV / Upcoming", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    seasons.forEachIndexed { sIdx, s ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.BgElevated,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier.fillMaxWidth().clickable { editingSeasonIdx = sIdx }
                        ) {
                            Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("${s.title.ifBlank { "Season ${s.seasonNumber}" }}${s.year?.let { y -> " ($y)" }.orEmpty()}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        if (s.isUpcoming) StatusBadge(text = "UPCOMING", color = MovizColors.Amber)
                                    }
                                    Text("${s.episodes.size} ep(s) • ${s.zipLinks.size} ZIP • ${s.mkvLinks.size} MKV", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                }
                                IconButton(onClick = { editingSeasonIdx = sIdx }) { Icon(Icons.Default.Edit, contentDescription = "Edit Season", tint = MovizColors.Emerald, modifier = Modifier.size(18.dp)) }
                                IconButton(onClick = { seasons = seasons.filterIndexed { i, _ -> i != sIdx } }) { Icon(Icons.Default.Delete, contentDescription = "Delete Season", tint = MovizColors.Red, modifier = Modifier.size(18.dp)) }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = newSeasonNum, onValueChange = { newSeasonNum = it }, label = { Text("Season #") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.width(110.dp))
                        OutlinedButton(onClick = {
                            val num = newSeasonNum.toIntOrNull() ?: (seasons.size + 1)
                            if (seasons.none { it.seasonNumber == num }) {
                                seasons = seasons + Season(id = "s$num", seasonNumber = num, title = "Season $num", year = year.toIntOrNull())
                                newSeasonNum = (num + 1).toString()
                                editingSeasonIdx = seasons.lastIndex
                            }
                        }) { Text("+ Add Season") }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (title.isBlank()) return@Button
                            onSave(buildDraftContent(), notifyUsersOnPublish)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) { Text("Save Content", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }

    editingSeasonIdx?.let { idx ->
        val s = seasons.getOrNull(idx)
        if (s != null) {
            FullSeasonEditorDialog(
                season = s,
                contentTitle = title,
                contentYear = year.toIntOrNull() ?: initial.year,
                state = state,
                targetContent = buildDraftContent(),
                onShortenUrl = onShortenUrl,
                onDetectLinkMeta = onDetectLinkMeta,
                onExtractLinks = onExtractLinks,
                onInspectLinks = onInspectLinks,
                onRunWaterfall = onRunWaterfall,
                onStopLinkChecker = onStopLinkChecker,
                onLoadCatalogPosts = onLoadCatalogPosts,
                onOpenBatchReview = onOpenBatchReview,
                onSaveDomainSettings = onSaveDomainSettings,
                onFetchMDriveSubEpisodes = onFetchMDriveSubEpisodes,
                onRetryUrls = onRetryUrls,
                onDismiss = { editingSeasonIdx = null },
                onSave = { updatedSeason ->
                    seasons = seasons.mapIndexed { i, old -> if (i == idx) updatedSeason else old }
                    editingSeasonIdx = null
                }
            )
        }
    }

    if (showMasterFetchModal) {
        MediaMasterFetchDialog(
            initialQuery = title.ifBlank { initial.title },
            initialImdb = imdbLink,
            initialType = type,
            state = state,
            onSearchTmdb = onSearchTmdb,
            onClearTmdb = onClearTmdb,
            onMasterFetch = onMasterFetchTmdb,
            onMasterFetchByImdb = onMasterFetchByImdb,
            onDismiss = { showMasterFetchModal = false },
            onApply = { details, fetchedSeasons, applySeasons ->
                if (details.title.isNotBlank()) title = details.title
                type = details.type
                if (details.year > 0) year = details.year.toString()
                if (details.releaseDate.isNotBlank()) releaseDate = details.releaseDate
                if (details.posterUrl.isNotBlank()) posterUrl = details.posterUrl
                details.backdropUrl?.let { backdropUrl = it }
                if (details.overview.isNotBlank()) description = details.overview
                if (details.voteAverage.isNotBlank()) imdbRating = details.voteAverage
                details.runtime?.let { runtime = it }
                details.country?.let { country = it }
                details.ottPlatform?.let { ottPlatform = it }
                details.imdbId?.let { imdbLink = "https://www.imdb.com/title/$it/" }
                if (details.cast.isNotEmpty()) castText = details.cast.joinToString(", ")
                details.trailerUrl?.let { trailerUrl = it }
                details.trailerTitle?.let { trailerTitle = it }
                if (details.genres.isNotEmpty()) {
                    val matchedG = state.genres.filter { g -> details.genres.any { dg -> dg.equals(g.name, true) } }.map { it.id }
                    if (matchedG.isNotEmpty()) selectedGenres = (selectedGenres + matchedG)
                }
                if (details.languages.isNotEmpty()) {
                    val matchedL = state.languages.filter { l -> details.languages.any { dl -> dl.equals(l.name, true) } }.map { it.id }
                    if (matchedL.isNotEmpty()) selectedLangs = (selectedLangs + matchedL)
                }
                if (applySeasons && fetchedSeasons.isNotEmpty()) {
                    seasons = fetchedSeasons.map { fs ->
                        val existingS = seasons.find { it.seasonNumber == fs.seasonNumber }
                        if (existingS == null) fs else {
                            val mergedEps = fs.episodes.map { fep ->
                                val exEp = existingS.episodes.find { it.episodeNumber == fep.episodeNumber }
                                if (exEp != null) fep.copy(links = exEp.links) else fep
                            }
                            existingS.copy(
                                title = fs.title.ifBlank { existingS.title },
                                year = fs.year ?: existingS.year,
                                episodes = mergedEps
                            )
                        }
                    }
                }
                showMasterFetchModal = false
            }
        )
    }

    if (showTaxonomyModal) {
        ManageTaxonomyDialog(
            genres = state.genres,
            languages = state.languages,
            qualities = state.qualities,
            onDismiss = { showTaxonomyModal = false },
            onSaveGenre = onSaveGenre,
            onDeleteGenre = onDeleteGenre,
            onSaveLanguage = onSaveLanguage,
            onDeleteLanguage = onDeleteLanguage,
            onSaveQuality = onSaveQuality,
            onDeleteQuality = onDeleteQuality
        )
    }

    if (showLinkCheckerModal) {
        LinkCheckerModalDialog(
            state = state,
            targetContent = buildDraftContent(),
            initialQuery = if (title.isNotBlank()) "$title $year" else "",
            onDismiss = { showLinkCheckerModal = false },
            onInspectLinks = onInspectLinks,
            onRunWaterfall = onRunWaterfall,
            onStop = onStopLinkChecker,
            onLoadCatalogPosts = onLoadCatalogPosts,
            onFetchMDriveSubEpisodes = onFetchMDriveSubEpisodes,
            onAddLinksToContent = { added ->
                if (type == "movie") {
                    movieLinks = (movieLinks + added).distinctBy { ChunkCodec.normalizeUrl(it.url) }
                } else if (added.isNotEmpty()) {
                    val mutSeasons = seasons.toMutableList()
                    added.forEach { lnk ->
                        val sNum = lnk.season ?: mutSeasons.firstOrNull()?.seasonNumber ?: 1
                        val sIdx = mutSeasons.indexOfFirst { it.seasonNumber == sNum }
                        if (sIdx < 0) {
                            mutSeasons.add(Season(id = "s$sNum", seasonNumber = sNum, title = "Season $sNum", year = year.toIntOrNull(), zipLinks = if (lnk.isFullSeasonZip) listOf(lnk) else emptyList(), mkvLinks = if (!lnk.isFullSeasonZip) listOf(lnk) else emptyList()))
                        } else {
                            val curS = mutSeasons[sIdx]
                            if (lnk.episode != null) {
                                val eps = curS.episodes.toMutableList()
                                val eIdx = eps.indexOfFirst { it.episodeNumber == lnk.episode }
                                if (eIdx >= 0) eps[eIdx] = eps[eIdx].copy(links = eps[eIdx].links + lnk, isUpcoming = false)
                                else eps.add(Episode(id = "e${lnk.episode}", episodeNumber = lnk.episode, title = "Episode ${lnk.episode}", links = listOf(lnk), isUpcoming = false))
                                mutSeasons[sIdx] = curS.copy(episodes = eps.sortedBy { it.episodeNumber })
                            } else if (lnk.isFullSeasonZip) {
                                mutSeasons[sIdx] = curS.copy(zipLinks = curS.zipLinks + lnk)
                            } else {
                                mutSeasons[sIdx] = curS.copy(mkvLinks = curS.mkvLinks + lnk)
                            }
                        }
                    }
                    seasons = mutSeasons.sortedBy { it.seasonNumber }
                }
                showLinkCheckerModal = false
            },
            onOpenBatchReview = onOpenBatchReview,
            onSaveDomainSettings = onSaveDomainSettings,
            onRetryUrls = onRetryUrls
        )
    }
}

@Composable
private fun EditableLinkListSection(
    links: List<LinkDef>,
    hubcloudDomain: String,
    onLinksChange: (List<LinkDef>) -> Unit,
    onDetectLinkMeta: (String, (LinkCheckResult) -> Unit) -> Unit,
    onShortenUrl: (String, (String) -> Unit) -> Unit
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        links.forEachIndexed { idx, l ->
            Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated, border = BorderStroke(1.dp, MovizColors.Border), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = l.name,
                            onValueChange = { nv -> onLinksChange(links.mapIndexed { i, x -> if (i == idx) x.copy(name = nv) else x }) },
                            label = { Text("Label") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        OutlinedTextField(
                            value = l.size,
                            onValueChange = { sv -> onLinksChange(links.mapIndexed { i, x -> if (i == idx) x.copy(size = sv) else x }) },
                            label = { Text("Size") },
                            singleLine = true,
                            modifier = Modifier.weight(0.7f)
                        )
                        FilterChip(
                            selected = l.unit.equals("GB", true),
                            onClick = {
                                val nextU = if (l.unit.equals("GB", true)) "MB" else "GB"
                                onLinksChange(links.mapIndexed { i, x -> if (i == idx) x.copy(unit = nextU) else x })
                            },
                            label = { Text(l.unit.ifBlank { "MB" }, fontSize = 10.sp) }
                        )
                    }
                    OutlinedTextField(
                        value = l.url,
                        onValueChange = { uv ->
                            onLinksChange(links.mapIndexed { i, x -> if (i == idx) x.copy(url = ChunkCodec.normalizeHubcloudDomain(uv, hubcloudDomain)) else x })
                        },
                        label = { Text("URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row {
                            IconButton(
                                onClick = {
                                    if (idx > 0) {
                                        val mut = links.toMutableList()
                                        val tmp = mut[idx - 1]; mut[idx - 1] = mut[idx]; mut[idx] = tmp
                                        onLinksChange(mut)
                                    }
                                },
                                enabled = idx > 0,
                                modifier = Modifier.size(28.dp)
                            ) { Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", modifier = Modifier.size(15.dp)) }
                            IconButton(
                                onClick = {
                                    if (idx < links.lastIndex) {
                                        val mut = links.toMutableList()
                                        val tmp = mut[idx + 1]; mut[idx + 1] = mut[idx]; mut[idx] = tmp
                                        onLinksChange(mut)
                                    }
                                },
                                enabled = idx < links.lastIndex,
                                modifier = Modifier.size(28.dp)
                            ) { Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", modifier = Modifier.size(15.dp)) }
                        }
                        Row {
                            IconButton(onClick = {
                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cb.setPrimaryClip(ClipData.newPlainText("Link", l.url))
                                Toast.makeText(context, "Copied URL", Toast.LENGTH_SHORT).show()
                            }, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = MovizColors.TextSecondary, modifier = Modifier.size(15.dp)) }
                            IconButton(onClick = {
                                onDetectLinkMeta(l.url) { res ->
                                    val q = ChunkCodec.getItemQualityCategory(res)
                                    val sz = res.fileSizeText.orEmpty()
                                    val num = sz.replace(Regex("[^0-9.]"), "")
                                    val un = if (sz.contains("GB", true)) "GB" else "MB"
                                    onLinksChange(links.mapIndexed { i, item ->
                                        if (i == idx) item.copy(
                                            name = item.name.ifBlank { q },
                                            size = num.ifBlank { item.size },
                                            unit = if (num.isNotBlank()) un else item.unit
                                        ) else item
                                    })
                                }
                            }, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.AutoAwesome, contentDescription = "Detect Meta", tint = MovizColors.Amber, modifier = Modifier.size(15.dp)) }
                            IconButton(onClick = {
                                onShortenUrl(l.url) { shortUrl ->
                                    onLinksChange(links.mapIndexed { i, item -> if (i == idx) item.copy(url = shortUrl, tinyUrl = shortUrl) else item })
                                }
                            }, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.Compress, contentDescription = "Shorten", tint = MovizColors.Sky, modifier = Modifier.size(15.dp)) }
                            IconButton(onClick = { onLinksChange(links.filterIndexed { i, _ -> i != idx }) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaMasterFetchDialog(
    initialQuery: String,
    initialImdb: String,
    initialType: String,
    state: AdminUiState,
    onSearchTmdb: (String, String) -> Unit,
    onClearTmdb: () -> Unit,
    onMasterFetch: (Int, String, (TmdbSearchResult, List<Season>) -> Unit) -> Unit,
    onMasterFetchByImdb: (String, (TmdbSearchResult, List<Season>) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onApply: (TmdbSearchResult, List<Season>, applySeasons: Boolean) -> Unit
) {
    var query by remember { mutableStateOf(initialQuery) }
    var imdbInput by remember { mutableStateOf(initialImdb) }
    var searchType by remember { mutableStateOf(if (initialType == "series") "tv" else "multi") }
    var loadedPreview by remember { mutableStateOf<Pair<TmdbSearchResult, List<Season>>?>(null) }
    var includeSeasons by remember { mutableStateOf(true) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("TMDB Master Fetch", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    IconButton(onClick = { onClearTmdb(); onDismiss() }) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("multi" to "All", "movie" to "Movies", "tv" to "TV Series").forEach { (k, lbl) ->
                        FilterChip(selected = searchType == k, onClick = { searchType = k }, label = { Text(lbl, fontSize = 11.sp) })
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Search TMDB by Title") }, singleLine = true, modifier = Modifier.weight(1f))
                    Button(onClick = { onSearchTmdb(query, searchType) }, enabled = !state.isSearchingTmdb && query.isNotBlank()) {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = imdbInput, onValueChange = { imdbInput = it }, label = { Text("Or Paste IMDb URL / tt123456") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = {
                        onMasterFetchByImdb(imdbInput) { details, sea -> loadedPreview = details to sea }
                    }, enabled = !state.isSearchingTmdb && imdbInput.isNotBlank()) { Text("Lookup", fontSize = 11.sp) }
                }

                if (state.isSearchingTmdb) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(color = MovizColors.Sky)
                    }
                }

                if (loadedPreview != null) {
                    val (d, sea) = loadedPreview!!
                    Surface(shape = RoundedCornerShape(12.dp), color = MovizColors.BgElevated, border = BorderStroke(1.dp, MovizColors.Emerald), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (d.posterUrl.isNotBlank()) {
                                    AsyncImage(model = d.posterUrl, contentDescription = d.title, contentScale = ContentScale.Crop, modifier = Modifier.width(64.dp).height(92.dp).clip(RoundedCornerShape(8.dp)))
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("${d.title} (${d.year})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text("${d.type.uppercase()} • ★ ${d.voteAverage} • ${d.runtime ?: ""}", color = MovizColors.Emerald, fontSize = 11.sp)
                                    Text("Genres: ${d.genres.joinToString(", ")}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                    Text("OTT: ${d.ottPlatform ?: "-"} • Country: ${d.country ?: "-"}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                }
                            }
                            Text(d.overview, color = MovizColors.TextSecondary, fontSize = 11.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                            if (sea.isNotEmpty()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = includeSeasons, onCheckedChange = { includeSeasons = it })
                                    Text("Import ${sea.size} Season(s) & ${sea.sumOf { it.episodes.size }} Episode(s)", color = MovizColors.TextPrimary, fontSize = 12.sp)
                                }
                            }
                            Button(
                                onClick = {
                                    onClearTmdb()
                                    onApply(d, sea, includeSeasons)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Apply All Fetched Data", fontWeight = FontWeight.Bold) }
                        }
                    }
                }

                state.tmdbResults.forEach { hit ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MovizColors.BgElevated,
                        modifier = Modifier.fillMaxWidth().clickable {
                            onMasterFetch(hit.id, hit.type) { details, sea -> loadedPreview = details to sea }
                        }
                    ) {
                        Row(modifier = Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (hit.posterUrl.isNotBlank()) {
                                AsyncImage(model = hit.posterUrl, contentDescription = hit.title, contentScale = ContentScale.Crop, modifier = Modifier.width(42.dp).height(62.dp).clip(RoundedCornerShape(6.dp)))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${hit.title} (${hit.year})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text("${hit.type.uppercase()} • ★ ${hit.voteAverage}", color = MovizColors.TextSecondary, fontSize = 11.sp)
                            }
                            Text("Load →", color = MovizColors.Sky, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FullSeasonEditorDialog(
    season: Season,
    contentTitle: String,
    contentYear: Int,
    state: AdminUiState,
    targetContent: ContentItem,
    onShortenUrl: (String, (String) -> Unit) -> Unit,
    onDetectLinkMeta: (String, (LinkCheckResult) -> Unit) -> Unit,
    onExtractLinks: (String) -> Unit,
    onInspectLinks: (String, ContentItem?) -> Unit,
    onRunWaterfall: (String) -> Unit,
    onStopLinkChecker: () -> Unit,
    onLoadCatalogPosts: (String, String, Int) -> Unit,
    onOpenBatchReview: () -> Unit,
    onSaveDomainSettings: (DomainSettings) -> Unit,
    onFetchMDriveSubEpisodes: (String) -> Unit,
    onRetryUrls: (List<String>, ContentItem?) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
    onSave: (Season) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(season.title) }
    var seasonYear by remember { mutableStateOf(season.year?.toString() ?: contentYear.toString()) }
    var trailerUrl by remember { mutableStateOf(season.trailerUrl) }
    var folderLink by remember { mutableStateOf(season.folderLink) }
    var isFullMkv by remember { mutableStateOf(season.isFullSeasonMkv) }
    var isUpcoming by remember { mutableStateOf(season.isUpcoming) }
    var airDate by remember { mutableStateOf(season.airDate) }
    var zipLinks by remember { mutableStateOf(season.zipLinks) }
    var mkvLinks by remember { mutableStateOf(season.mkvLinks) }
    var episodes by remember { mutableStateOf(season.episodes) }

    var zipName by remember { mutableStateOf("720p") }
    var zipUrl by remember { mutableStateOf("") }
    var zipSize by remember { mutableStateOf("") }

    var mkvName by remember { mutableStateOf("720p") }
    var mkvUrl by remember { mutableStateOf("") }
    var mkvSize by remember { mutableStateOf("") }

    var newEpNum by remember { mutableStateOf((season.episodes.size + 1).toString()) }
    var newEpTitle by remember { mutableStateOf("") }
    var newEpUrl by remember { mutableStateOf("") }
    var newEpLinkName by remember { mutableStateOf("720p") }
    var newEpSize by remember { mutableStateOf("") }
    var editingEpIdx by remember { mutableStateOf<Int?>(null) }

    var showSeasonLinkChecker by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Season ${season.seasonNumber} Editor", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { showSeasonLinkChecker = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = MovizColors.Purple, modifier = Modifier.size(14.dp))
                            Text(" S${season.seasonNumber} LinkChecker", fontSize = 11.sp, color = MovizColors.Purple)
                        }
                        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Season Title") }, singleLine = true, modifier = Modifier.weight(1.4f))
                    OutlinedTextField(value = seasonYear, onValueChange = { seasonYear = it.filter { ch -> ch.isDigit() } }, label = { Text("Season Year") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(0.7f))
                }
                OutlinedTextField(value = trailerUrl, onValueChange = { trailerUrl = it }, label = { Text("Season Trailer URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = folderLink, onValueChange = { folderLink = it }, label = { Text("Folder Link") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Full Season MKV Mode", color = MovizColors.TextPrimary, fontSize = 13.sp)
                    Switch(checked = isFullMkv, onCheckedChange = { isFullMkv = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Season Upcoming", color = MovizColors.TextPrimary, fontSize = 13.sp)
                    Switch(checked = isUpcoming, onCheckedChange = { isUpcoming = it })
                }
                if (isUpcoming) {
                    OutlinedTextField(value = airDate, onValueChange = { airDate = it }, label = { Text("Season Air Date") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }

                HorizontalDivider(color = MovizColors.Border)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("ZIP Packs (${zipLinks.size})", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row {
                        IconButton(onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("ZIP Links", zipLinks.joinToString("\n") { it.url }))
                            Toast.makeText(context, "Copied ${zipLinks.size} ZIP links", Toast.LENGTH_SHORT).show()
                        }, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.ContentCopy, contentDescription = "Copy ZIP", tint = MovizColors.TextSecondary, modifier = Modifier.size(14.dp)) }
                        IconButton(onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val txt = cb.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            val urls = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE).findAll(txt).map { it.value }.toList()
                            if (urls.isNotEmpty()) {
                                val added = urls.mapIndexed { idx, u ->
                                    LinkDef(id = "zip_${System.currentTimeMillis()}_$idx", name = "Season ${season.seasonNumber} ZIP", url = ChunkCodec.normalizeHubcloudDomain(u, state.domainSettings.hubcloud), isFullSeasonZip = true)
                                }
                                zipLinks = (zipLinks + added).distinctBy { ChunkCodec.normalizeUrl(it.url) }
                            }
                        }, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.ContentPaste, contentDescription = "Paste ZIP", tint = MovizColors.Sky, modifier = Modifier.size(14.dp)) }
                    }
                }
                EditableLinkListSection(
                    links = zipLinks,
                    hubcloudDomain = state.domainSettings.hubcloud,
                    onLinksChange = { zipLinks = it },
                    onDetectLinkMeta = onDetectLinkMeta,
                    onShortenUrl = onShortenUrl
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("480p", "720p", "1080p", "2160p").forEach { res ->
                        FilterChip(selected = zipName == res, onClick = { zipName = res }, label = { Text(res, fontSize = 10.sp) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = zipName, onValueChange = { zipName = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = zipSize, onValueChange = { zipSize = it }, label = { Text("Size") }, singleLine = true, modifier = Modifier.weight(0.8f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = zipUrl, onValueChange = { zipUrl = it }, label = { Text("ZIP URL") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = {
                        if (zipUrl.isNotBlank()) {
                            zipLinks = zipLinks + LinkDef(
                                id = "zip_${System.currentTimeMillis()}",
                                name = zipName.ifBlank { "Season ${season.seasonNumber} ZIP" },
                                url = ChunkCodec.normalizeHubcloudDomain(zipUrl.trim(), state.domainSettings.hubcloud),
                                size = zipSize.replace("GB", "", true).replace("MB", "", true).trim(),
                                unit = if (zipSize.contains("GB", true)) "GB" else "MB",
                                isFullSeasonZip = true
                            )
                            zipUrl = ""; zipSize = ""
                        }
                    }) { Text("+ ZIP") }
                }

                HorizontalDivider(color = MovizColors.Border)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Full Season MKV (${mkvLinks.size})", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row {
                        IconButton(onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("MKV Links", mkvLinks.joinToString("\n") { it.url }))
                            Toast.makeText(context, "Copied ${mkvLinks.size} MKV links", Toast.LENGTH_SHORT).show()
                        }, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.ContentCopy, contentDescription = "Copy MKV", tint = MovizColors.TextSecondary, modifier = Modifier.size(14.dp)) }
                        IconButton(onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val txt = cb.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            val urls = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE).findAll(txt).map { it.value }.toList()
                            if (urls.isNotEmpty()) {
                                val added = urls.mapIndexed { idx, u ->
                                    LinkDef(id = "mkv_${System.currentTimeMillis()}_$idx", name = "Season ${season.seasonNumber} MKV", url = ChunkCodec.normalizeHubcloudDomain(u, state.domainSettings.hubcloud), isFullSeasonMkv = true)
                                }
                                mkvLinks = (mkvLinks + added).distinctBy { ChunkCodec.normalizeUrl(it.url) }
                            }
                        }, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.ContentPaste, contentDescription = "Paste MKV", tint = MovizColors.Sky, modifier = Modifier.size(14.dp)) }
                    }
                }
                EditableLinkListSection(
                    links = mkvLinks,
                    hubcloudDomain = state.domainSettings.hubcloud,
                    onLinksChange = { mkvLinks = it },
                    onDetectLinkMeta = onDetectLinkMeta,
                    onShortenUrl = onShortenUrl
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("480p", "720p", "1080p", "2160p").forEach { res ->
                        FilterChip(selected = mkvName == res, onClick = { mkvName = res }, label = { Text(res, fontSize = 10.sp) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = mkvName, onValueChange = { mkvName = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = mkvSize, onValueChange = { mkvSize = it }, label = { Text("Size") }, singleLine = true, modifier = Modifier.weight(0.8f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = mkvUrl, onValueChange = { mkvUrl = it }, label = { Text("MKV URL") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = {
                        if (mkvUrl.isNotBlank()) {
                            mkvLinks = mkvLinks + LinkDef(
                                id = "mkv_${System.currentTimeMillis()}",
                                name = mkvName.ifBlank { "Season ${season.seasonNumber} MKV" },
                                url = ChunkCodec.normalizeHubcloudDomain(mkvUrl.trim(), state.domainSettings.hubcloud),
                                size = mkvSize.replace("GB", "", true).replace("MB", "", true).trim(),
                                unit = if (mkvSize.contains("GB", true)) "GB" else "MB",
                                isFullSeasonMkv = true
                            )
                            mkvUrl = ""; mkvSize = ""
                        }
                    }) { Text("+ MKV") }
                }

                HorizontalDivider(color = MovizColors.Border)
                Text("Episodes (${episodes.size})", color = MovizColors.Amber, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                episodes.forEachIndexed { i, ep ->
                    Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth().clickable { editingEpIdx = i }) {
                        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("E${ep.episodeNumber} • ${ep.title.ifBlank { "Episode ${ep.episodeNumber}" }}", color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    if (ep.isUpcoming) StatusBadge(text = "UPCOMING", color = MovizColors.Amber)
                                }
                                Text("${ep.links.size} link(s)${if (ep.airDate.isNotBlank()) " • Air: ${ep.airDate}" else ""}", color = MovizColors.TextSecondary, fontSize = 10.sp)
                            }
                            IconButton(onClick = { editingEpIdx = i }, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.Edit, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(16.dp)) }
                            IconButton(onClick = { episodes = episodes.filterIndexed { idx, _ -> idx != i } }, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(16.dp)) }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("480p", "720p", "1080p", "2160p").forEach { res ->
                        FilterChip(selected = newEpLinkName == res, onClick = { newEpLinkName = res }, label = { Text(res, fontSize = 10.sp) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = newEpNum, onValueChange = { newEpNum = it }, label = { Text("Ep #") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.width(72.dp))
                    OutlinedTextField(value = newEpTitle, onValueChange = { newEpTitle = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = newEpLinkName, onValueChange = { newEpLinkName = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.weight(0.8f))
                    OutlinedTextField(value = newEpSize, onValueChange = { newEpSize = it }, label = { Text("Size") }, singleLine = true, modifier = Modifier.weight(0.8f))
                    OutlinedTextField(value = newEpUrl, onValueChange = { newEpUrl = it }, label = { Text("Link URL") }, singleLine = true, modifier = Modifier.weight(1.4f))
                }
                OutlinedButton(
                    onClick = {
                        val n = newEpNum.toIntOrNull() ?: (episodes.size + 1)
                        val linkList = if (newEpUrl.isNotBlank()) {
                            listOf(
                                LinkDef(
                                    id = "ep_${System.currentTimeMillis()}",
                                    name = newEpLinkName.ifBlank { "720p" },
                                    url = ChunkCodec.normalizeHubcloudDomain(newEpUrl.trim(), state.domainSettings.hubcloud),
                                    size = newEpSize.replace("GB", "", true).replace("MB", "", true).trim(),
                                    unit = if (newEpSize.contains("GB", true)) "GB" else "MB"
                                )
                            )
                        } else emptyList()
                        episodes = episodes + Episode(
                            id = "e$n",
                            episodeNumber = n,
                            title = newEpTitle.ifBlank { "Episode $n" },
                            links = linkList,
                            isUpcoming = linkList.isEmpty()
                        )
                        newEpNum = (n + 1).toString()
                        newEpTitle = ""; newEpUrl = ""; newEpSize = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("+ Add Episode") }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(
                                season.copy(
                                    title = title.trim().ifBlank { "Season ${season.seasonNumber}" },
                                    year = seasonYear.toIntOrNull(),
                                    trailerUrl = trailerUrl.trim(),
                                    folderLink = folderLink.trim(),
                                    isFullSeasonMkv = isFullMkv,
                                    isUpcoming = isUpcoming,
                                    airDate = airDate.trim(),
                                    zipLinks = zipLinks,
                                    mkvLinks = mkvLinks,
                                    episodes = episodes.sortedBy { it.episodeNumber }
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) { Text("Save Season", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }

    editingEpIdx?.let { eIdx ->
        val ep = episodes.getOrNull(eIdx)
        if (ep != null) {
            EpisodeDetailDialog(
                episode = ep,
                hubcloudDomain = state.domainSettings.hubcloud,
                onShortenUrl = onShortenUrl,
                onDetectLinkMeta = onDetectLinkMeta,
                onDismiss = { editingEpIdx = null },
                onSave = { updated ->
                    episodes = episodes.mapIndexed { idx, old -> if (idx == eIdx) updated else old }
                    editingEpIdx = null
                }
            )
        }
    }

    if (showSeasonLinkChecker) {
        LinkCheckerModalDialog(
            state = state,
            targetContent = targetContent,
            initialQuery = if (contentTitle.isNotBlank()) "$contentTitle Season ${season.seasonNumber}" else "",
            seasonNumberFilter = season.seasonNumber,
            onDismiss = { showSeasonLinkChecker = false },
            onInspectLinks = onInspectLinks,
            onRunWaterfall = onRunWaterfall,
            onStop = onStopLinkChecker,
            onLoadCatalogPosts = onLoadCatalogPosts,
            onFetchMDriveSubEpisodes = onFetchMDriveSubEpisodes,
            onAddLinksToContent = { added ->
                added.forEach { lnk ->
                    when {
                        lnk.episode != null -> {
                            val mutEps = episodes.toMutableList()
                            val eIdx = mutEps.indexOfFirst { it.episodeNumber == lnk.episode }
                            if (eIdx >= 0) {
                                mutEps[eIdx] = mutEps[eIdx].copy(links = (mutEps[eIdx].links + lnk).distinctBy { ChunkCodec.normalizeUrl(it.url) }, isUpcoming = false)
                            } else {
                                mutEps.add(Episode(id = "e${lnk.episode}", episodeNumber = lnk.episode, title = "Episode ${lnk.episode}", links = listOf(lnk), isUpcoming = false))
                            }
                            episodes = mutEps.sortedBy { it.episodeNumber }
                        }
                        lnk.isFullSeasonZip -> zipLinks = (zipLinks + lnk).distinctBy { ChunkCodec.normalizeUrl(it.url) }
                        else -> mkvLinks = (mkvLinks + lnk).distinctBy { ChunkCodec.normalizeUrl(it.url) }
                    }
                }
                showSeasonLinkChecker = false
            },
            onOpenBatchReview = onOpenBatchReview,
            onSaveDomainSettings = onSaveDomainSettings,
            onRetryUrls = onRetryUrls
        )
    }
}

@Composable
private fun EpisodeDetailDialog(
    episode: Episode,
    hubcloudDomain: String,
    onShortenUrl: (String, (String) -> Unit) -> Unit,
    onDetectLinkMeta: (String, (LinkCheckResult) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (Episode) -> Unit
) {
    var epNum by remember { mutableStateOf(episode.episodeNumber.toString()) }
    var epTitle by remember { mutableStateOf(episode.title) }
    var description by remember { mutableStateOf(episode.description) }
    var duration by remember { mutableStateOf(episode.duration) }
    var isUpcoming by remember { mutableStateOf(episode.isUpcoming) }
    var airDate by remember { mutableStateOf(episode.airDate) }
    var links by remember { mutableStateOf(episode.links) }

    var newLName by remember { mutableStateOf("720p") }
    var newLSize by remember { mutableStateOf("") }
    var newLUrl by remember { mutableStateOf("") }
    var showBatchPaste by remember { mutableStateOf(false) }
    var batchLinksText by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border)
        ) {
            Column(modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Edit Episode ${episode.episodeNumber}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = epNum, onValueChange = { epNum = it }, label = { Text("#") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.width(70.dp))
                    OutlinedTextField(value = epTitle, onValueChange = { epTitle = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Episode Description / Synopsis") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = duration, onValueChange = { duration = it }, label = { Text("Duration") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Episode Upcoming", color = MovizColors.TextPrimary, fontSize = 13.sp)
                    Switch(checked = isUpcoming, onCheckedChange = { isUpcoming = it })
                }
                if (isUpcoming) {
                    OutlinedTextField(value = airDate, onValueChange = { airDate = it }, label = { Text("Air Date") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }

                EditableLinkListSection(
                    links = links,
                    hubcloudDomain = hubcloudDomain,
                    onLinksChange = { links = it },
                    onDetectLinkMeta = onDetectLinkMeta,
                    onShortenUrl = onShortenUrl
                )

                Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                        listOf("480p", "720p", "1080p", "2160p").forEach { res ->
                            FilterChip(selected = newLName == res, onClick = { newLName = res }, label = { Text(res, fontSize = 10.sp) })
                        }
                    }
                    TextButton(onClick = { showBatchPaste = !showBatchPaste }) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(14.dp), tint = MovizColors.Sky)
                        Text(if (showBatchPaste) " Hide Batch" else " Batch Paste", fontSize = 11.sp, color = MovizColors.Sky)
                    }
                }

                if (showBatchPaste) {
                    Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, border = BorderStroke(1.dp, MovizColors.Sky.copy(alpha = 0.4f)), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Batch Link Paste (auto-detects quality tags)", color = MovizColors.Sky, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = batchLinksText,
                                onValueChange = { batchLinksText = it },
                                placeholder = { Text("Paste multiple URLs separated by newlines...") },
                                minLines = 3,
                                maxLines = 5,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    val foundUrls = Regex("https?://[^\\s\"'<>]+", RegexOption.IGNORE_CASE)
                                        .findAll(batchLinksText)
                                        .map { it.value.trim() }
                                        .distinct()
                                        .toList()
                                    if (foundUrls.isNotEmpty()) {
                                        val now = System.currentTimeMillis()
                                        val parsed = foundUrls.mapIndexed { idx, u ->
                                            val low = u.lowercase()
                                            val baseLabel = when {
                                                low.contains("2160p") || low.contains("4k") -> "2160p"
                                                low.contains("1080p") -> "1080p"
                                                low.contains("720p") -> "720p"
                                                low.contains("480p") || low.contains("360p") -> "480p"
                                                else -> newLName.ifBlank { "720p" }
                                            }
                                            val fullLabel = if (low.contains("hevc") || low.contains("x265") || low.contains("10bit")) "$baseLabel HEVC" else baseLabel
                                            LinkDef(
                                                id = "epl_${now}_$idx",
                                                name = fullLabel,
                                                url = ChunkCodec.normalizeHubcloudDomain(u, hubcloudDomain)
                                            )
                                        }
                                        links = (links + parsed).distinctBy { ChunkCodec.normalizeUrl(it.url) }
                                        batchLinksText = ""
                                        showBatchPaste = false
                                    }
                                },
                                enabled = batchLinksText.contains("http", true),
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Sky, contentColor = Color(0xFF082F49)),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Parse & Add Links", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = newLName, onValueChange = { newLName = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = newLSize, onValueChange = { newLSize = it }, label = { Text("Size") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = newLUrl, onValueChange = { newLUrl = it }, label = { Text("URL") }, singleLine = true, modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        if (newLUrl.isNotBlank()) {
                            onDetectLinkMeta(newLUrl) { res ->
                                if (!res.fileSizeText.isNullOrBlank()) newLSize = res.fileSizeText
                            }
                        }
                    }) { Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MovizColors.Amber) }
                    OutlinedButton(onClick = {
                        if (newLUrl.isNotBlank()) {
                            links = links + LinkDef(
                                id = "epl_${System.currentTimeMillis()}",
                                name = newLName.ifBlank { "720p" },
                                url = ChunkCodec.normalizeHubcloudDomain(newLUrl.trim(), hubcloudDomain),
                                size = newLSize.replace("GB", "", true).replace("MB", "", true).trim(),
                                unit = if (newLSize.contains("GB", true)) "GB" else "MB"
                            )
                            newLUrl = ""; newLSize = ""
                        }
                    }) { Text("Add") }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(onClick = {
                        onSave(
                            episode.copy(
                                episodeNumber = epNum.toIntOrNull() ?: episode.episodeNumber,
                                title = epTitle.trim(),
                                description = description.trim(),
                                duration = duration.trim(),
                                isUpcoming = isUpcoming,
                                airDate = airDate.trim(),
                                links = links
                            )
                        )
                    }) { Text("Save Episode") }
                }
            }
        }
    }
}
