package com.moviznow.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.moviznow.admin.data.model.AppCollection
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.Episode
import com.moviznow.admin.data.model.ExtractedLinkCandidate
import com.moviznow.admin.data.model.LinkDef
import com.moviznow.admin.data.model.Season
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.theme.StatusBadge
import com.moviznow.admin.ui.theme.statusColor
import com.moviznow.admin.ui.viewmodel.AdminUiState

@Composable
fun ContentScreen(
    state: AdminUiState,
    onSaveContent: (ContentItem, Boolean, () -> Unit) -> Unit,
    onDeleteContent: (ContentItem) -> Unit,
    onSearchTmdb: (String) -> Unit,
    onClearTmdb: () -> Unit,
    onFetchImdb: (String, (title: String?, overview: String?, runtime: String?, genres: List<String>) -> Unit) -> Unit,
    onSearchYoutube: (String, (String) -> Unit) -> Unit,
    onShortenUrl: (String, (String) -> Unit) -> Unit,
    onExtractLinks: (String) -> Unit,
    onClearExtracted: () -> Unit,
    onSaveGenre: (String?, String) -> Unit,
    onDeleteGenre: (String) -> Unit,
    onSaveLanguage: (String?, String) -> Unit,
    onDeleteLanguage: (String) -> Unit,
    onSaveQuality: (String?, String, String?) -> Unit,
    onDeleteQuality: (String) -> Unit,
    onSaveCollection: (AppCollection) -> Unit,
    onMoveCollection: (String, Boolean) -> Unit,
    onDeleteCollection: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("all") }
    var editingContent by remember { mutableStateOf<ContentItem?>(null) }

    val filteredCatalog = remember(state.contentList, searchQuery, typeFilter) {
        val q = searchQuery.trim().lowercase()
        state.contentList.filter { item ->
            val matchesFilter = when (typeFilter) {
                "movie" -> item.type == "movie"
                "series" -> item.type == "series"
                "published" -> item.status == "published"
                "draft" -> item.status == "draft"
                "selected_content" -> item.status == "selected_content"
                else -> true
            }
            val matchesQ = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                (item.secondTitle?.lowercase()?.contains(q) == true) ||
                item.year.toString().contains(q)
            matchesFilter && matchesQ
        }
    }

    Scaffold(
        containerColor = MovizColors.BgPrimary,
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = { editingContent = ContentItem() },
                    containerColor = MovizColors.Emerald,
                    contentColor = Color(0xFF022C22)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Content")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MovizColors.BgSurface,
                contentColor = MovizColors.Emerald,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = MovizColors.Emerald
                    )
                }
            ) {
                listOf("Catalog (${state.contentList.size})", "Collections (${state.collections.size})", "Taxonomy").forEachIndexed { i, title ->
                    Tab(
                        selected = selectedTab == i,
                        onClick = { selectedTab = i },
                        text = {
                            Text(
                                text = title,
                                fontSize = 12.sp,
                                fontWeight = if (selectedTab == i) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedTab == i) MovizColors.Emerald else MovizColors.TextSecondary
                            )
                        }
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search movies, series, alt title, year...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MovizColors.Emerald,
                            unfocusedBorderColor = MovizColors.Border,
                            focusedContainerColor = MovizColors.BgSurface,
                            unfocusedContainerColor = MovizColors.BgSurface,
                            focusedTextColor = MovizColors.TextPrimary,
                            unfocusedTextColor = MovizColors.TextPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )

                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "all" to "All",
                            "movie" to "Movies",
                            "series" to "Series",
                            "published" to "Published",
                            "draft" to "Drafts",
                            "selected_content" to "Selected"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = typeFilter == key,
                                onClick = { typeFilter = key },
                                label = { Text(label, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MovizColors.Emerald.copy(alpha = 0.2f),
                                    selectedLabelColor = MovizColors.Emerald,
                                    containerColor = MovizColors.BgSurface,
                                    labelColor = MovizColors.TextSecondary
                                )
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredCatalog, key = { it.id }) { item ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MovizColors.BgSurface,
                                border = BorderStroke(1.dp, MovizColors.Border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingContent = item }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    AsyncImage(
                                        model = item.posterUrl,
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .width(56.dp)
                                            .height(80.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = item.title,
                                            color = MovizColors.TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.type.uppercase()} • ${item.year}${item.imdbRating?.let { " • ★ $it" } ?: ""}",
                                            color = MovizColors.TextSecondary,
                                            fontSize = 12.sp
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            StatusBadge(text = item.status.replace("_", " ").uppercase(), color = statusColor(item.status))
                                            val linksSummary = if (item.type == "series") "${item.seasons.size} season(s)" else "${item.movieLinks.size} link(s)"
                                            StatusBadge(text = linksSummary, color = MovizColors.Sky)
                                            if (item.isUpcoming) {
                                                StatusBadge(text = "UPCOMING", color = MovizColors.Amber)
                                            }
                                        }
                                    }
                                    Column {
                                        IconButton(onClick = { editingContent = item }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MovizColors.TextSecondary)
                                        }
                                        IconButton(onClick = { onDeleteContent(item) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> CollectionsSubTab(
                    collections = state.collections,
                    catalog = state.contentList,
                    onSaveCollection = onSaveCollection,
                    onMoveCollection = onMoveCollection,
                    onDeleteCollection = onDeleteCollection
                )

                2 -> TaxonomySubTab(
                    state = state,
                    onSaveGenre = onSaveGenre,
                    onDeleteGenre = onDeleteGenre,
                    onSaveLanguage = onSaveLanguage,
                    onDeleteLanguage = onDeleteLanguage,
                    onSaveQuality = onSaveQuality,
                    onDeleteQuality = onDeleteQuality
                )
            }
        }
    }

    editingContent?.let { target ->
        ContentEditorDialog(
            initial = target,
            state = state,
            onSearchTmdb = onSearchTmdb,
            onClearTmdb = onClearTmdb,
            onFetchImdb = onFetchImdb,
            onSearchYoutube = onSearchYoutube,
            onShortenUrl = onShortenUrl,
            onExtractLinks = onExtractLinks,
            onClearExtracted = onClearExtracted,
            onDismiss = {
                onClearTmdb()
                onClearExtracted()
                editingContent = null
            },
            onSave = { updated, notifyUsers ->
                onSaveContent(updated, notifyUsers) {
                    onClearTmdb()
                    onClearExtracted()
                    editingContent = null
                }
            }
        )
    }
}

@Composable
private fun ContentEditorDialog(
    initial: ContentItem,
    state: AdminUiState,
    onSearchTmdb: (String) -> Unit,
    onClearTmdb: () -> Unit,
    onFetchImdb: (String, (title: String?, overview: String?, runtime: String?, genres: List<String>) -> Unit) -> Unit,
    onSearchYoutube: (String, (String) -> Unit) -> Unit,
    onShortenUrl: (String, (String) -> Unit) -> Unit,
    onExtractLinks: (String) -> Unit,
    onClearExtracted: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (ContentItem, Boolean) -> Unit
) {
    var title by remember { mutableStateOf(initial.title) }
    var secondTitle by remember { mutableStateOf(initial.secondTitle.orEmpty()) }
    var type by remember { mutableStateOf(initial.type) }
    var status by remember { mutableStateOf(initial.status) }
    var year by remember { mutableStateOf(initial.year.toString()) }
    var posterUrl by remember { mutableStateOf(initial.posterUrl) }
    var backdropUrl by remember { mutableStateOf(initial.backdropUrl.orEmpty()) }
    var description by remember { mutableStateOf(initial.description) }
    var trailerUrl by remember { mutableStateOf(initial.trailerUrl) }
    var imdbLink by remember { mutableStateOf(initial.imdbLink.orEmpty()) }
    var imdbRating by remember { mutableStateOf(initial.imdbRating.orEmpty()) }
    var runtime by remember { mutableStateOf(initial.runtime.orEmpty()) }
    var country by remember { mutableStateOf(initial.country.orEmpty()) }
    var ottPlatform by remember { mutableStateOf(initial.ottPlatform.orEmpty()) }
    var castText by remember { mutableStateOf(initial.cast.joinToString(", ")) }
    var orderText by remember { mutableStateOf(initial.order.toString()) }
    var subtitles by remember { mutableStateOf(initial.subtitles) }
    var isUpcoming by remember { mutableStateOf(initial.isUpcoming) }
    var notifyUsersOnPublish by remember { mutableStateOf(false) }

    var selectedGenres by remember { mutableStateOf(initial.genreIds.toSet()) }
    var selectedLangs by remember { mutableStateOf(initial.languageIds.toSet()) }
    var qualityId by remember { mutableStateOf(initial.qualityId.orEmpty()) }

    var movieLinks by remember { mutableStateOf(initial.movieLinks) }
    var newLinkName by remember { mutableStateOf("") }
    var newLinkUrl by remember { mutableStateOf("") }
    var newLinkSize by remember { mutableStateOf("") }

    var seasons by remember { mutableStateOf(initial.seasons) }
    var newSeasonNum by remember { mutableStateOf((initial.seasons.size + 1).toString()) }
    var editingSeasonIdx by remember { mutableStateOf<Int?>(null) }

    var extractSourceUrl by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            shape = RoundedCornerShape(18.dp),
            color = MovizColors.BgSurface
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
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
                        fontSize = 17.sp
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = null)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = { onSearchTmdb(title) }) {
                        Icon(Icons.Default.TravelExplore, contentDescription = "TMDB", modifier = Modifier.size(16.dp))
                        Text(" TMDB", fontSize = 11.sp)
                    }
                }

                if (state.tmdbResults.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MovizColors.BgElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Tap a TMDB match to autofill:", color = MovizColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            state.tmdbResults.take(5).forEach { match ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            title = match.title
                                            type = match.type
                                            year = match.year.toString()
                                            if (match.posterUrl.isNotBlank()) posterUrl = match.posterUrl
                                            if (match.overview.isNotBlank()) description = match.overview
                                            imdbRating = match.voteAverage
                                            onClearTmdb()
                                        }
                                        .padding(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${match.title} (${match.year}) • ${match.type}", color = MovizColors.TextPrimary, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = secondTitle,
                    onValueChange = { secondTitle = it },
                    label = { Text("Second / Alt Title (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("movie", "series").forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.uppercase(), fontSize = 11.sp) })
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    listOf("published", "draft", "selected_content").forEach { s ->
                        FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s.replace("_", " "), fontSize = 11.sp) })
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Year") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = imdbRating, onValueChange = { imdbRating = it }, label = { Text("Rating") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = runtime, onValueChange = { runtime = it }, label = { Text("Runtime") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = orderText, onValueChange = { orderText = it }, label = { Text("Order") }, singleLine = true, modifier = Modifier.weight(0.8f))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = imdbLink,
                        onValueChange = { imdbLink = it },
                        label = { Text("IMDb URL or ID (e.g. tt1234567)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = {
                        onFetchImdb(imdbLink.ifBlank { title }) { fTitle, fSummary, fRuntime, fGenres ->
                            if (title.isBlank() && !fTitle.isNullOrBlank()) title = fTitle
                            if (!fSummary.isNullOrBlank()) description = fSummary
                            if (!fRuntime.isNullOrBlank()) runtime = fRuntime
                            if (fGenres.isNotEmpty()) {
                                val matched = state.genres.filter { g ->
                                    fGenres.any { fg -> fg.equals(g.name, ignoreCase = true) }
                                }.map { it.id }
                                if (matched.isNotEmpty()) selectedGenres = selectedGenres + matched
                            }
                        }
                    }) { Text("IMDb", fontSize = 11.sp) }
                }

                OutlinedTextField(value = posterUrl, onValueChange = { posterUrl = it }, label = { Text("Poster URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = backdropUrl, onValueChange = { backdropUrl = it }, label = { Text("Backdrop URL (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = trailerUrl,
                        onValueChange = { trailerUrl = it },
                        label = { Text("Trailer URL (YouTube)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = {
                        onSearchYoutube(title) { url -> trailerUrl = url }
                    }) {
                        Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Find", fontSize = 11.sp)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Country") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = ottPlatform, onValueChange = { ottPlatform = it }, label = { Text("OTT Platform") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(
                    value = castText,
                    onValueChange = { castText = it },
                    label = { Text("Cast (comma-separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description / Synopsis") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Subtitles Available", color = MovizColors.TextPrimary, fontSize = 13.sp)
                    Switch(checked = subtitles, onCheckedChange = { subtitles = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Mark as Upcoming", color = MovizColors.TextPrimary, fontSize = 13.sp)
                    Switch(checked = isUpcoming, onCheckedChange = { isUpcoming = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Amber))
                }
                if (status == "published") {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Notify All Users on Publish", color = MovizColors.Emerald, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Switch(checked = notifyUsersOnPublish, onCheckedChange = { notifyUsersOnPublish = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                    }
                }

                if (state.genres.isNotEmpty()) {
                    Text("Genres", color = MovizColors.TextSecondary, fontSize = 12.sp)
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
                    Text("Languages", color = MovizColors.TextSecondary, fontSize = 12.sp)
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
                    Text("Quality", color = MovizColors.TextSecondary, fontSize = 12.sp)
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

                HorizontalDivider(color = MovizColors.Border)

                // Link Extractor (MDrive / HubCloud)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MovizColors.BgElevated,
                    border = BorderStroke(1.dp, MovizColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(16.dp))
                            Text("MDrive / HubCloud Extractor", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = extractSourceUrl,
                                onValueChange = { extractSourceUrl = it },
                                label = { Text("Paste MDrive or HubCloud URL") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { onExtractLinks(extractSourceUrl) },
                                enabled = !state.isExtractingLinks && extractSourceUrl.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                            ) {
                                if (state.isExtractingLinks) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Color(0xFF022C22))
                                } else {
                                    Text("Extract", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        if (state.extractedLinks.isNotEmpty()) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Extracted ${state.extractedLinks.size} link(s):", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                TextButton(onClick = onClearExtracted) { Text("Clear", fontSize = 11.sp, color = MovizColors.TextMuted) }
                            }
                            state.extractedLinks.forEach { cand ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${cand.title} (${cand.size} ${cand.unit})",
                                        color = MovizColors.TextPrimary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (type == "movie") {
                                        TextButton(onClick = {
                                            movieLinks = movieLinks + LinkDef(
                                                id = "lnk_${System.currentTimeMillis()}_${movieLinks.size}",
                                                name = cand.title.ifBlank { "Download" },
                                                url = cand.url,
                                                size = cand.size,
                                                unit = cand.unit.ifBlank { "MB" }
                                            )
                                        }) {
                                            Text("+ Movie", fontSize = 11.sp, color = MovizColors.Emerald)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (type == "movie") {
                    Text("Movie Links (${movieLinks.size})", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    movieLinks.forEachIndexed { idx, l ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MovizColors.BgElevated,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${l.name.ifBlank { "Link" }} • ${l.size}${l.unit}", color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                    Text(l.url, color = MovizColors.TextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = {
                                    onShortenUrl(l.url) { shortUrl ->
                                        movieLinks = movieLinks.mapIndexed { i, item ->
                                            if (i == idx) item.copy(url = shortUrl) else item
                                        }
                                    }
                                }) {
                                    Icon(Icons.Default.Compress, contentDescription = "Shorten URL", tint = MovizColors.Sky, modifier = Modifier.size(16.dp))
                                }
                                IconButton(onClick = { movieLinks = movieLinks.filterIndexed { i, _ -> i != idx } }) {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = newLinkName, onValueChange = { newLinkName = it }, label = { Text("Label (1080p)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = newLinkSize, onValueChange = { newLinkSize = it }, label = { Text("Size (1.4 GB)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = newLinkUrl, onValueChange = { newLinkUrl = it }, label = { Text("Download URL") }, singleLine = true, modifier = Modifier.weight(1f))
                        IconButton(onClick = { if (newLinkUrl.isNotBlank()) onShortenUrl(newLinkUrl) { newLinkUrl = it } }) {
                            Icon(Icons.Default.Compress, contentDescription = "Shorten", tint = MovizColors.Sky)
                        }
                        OutlinedButton(onClick = {
                            if (newLinkUrl.isNotBlank()) {
                                val cleanedSize = newLinkSize.replace("GB", "", true).replace("MB", "", true).trim()
                                movieLinks = movieLinks + LinkDef(
                                    id = "lnk_${System.currentTimeMillis()}",
                                    name = newLinkName.ifBlank { "Download" },
                                    url = newLinkUrl.trim(),
                                    size = cleanedSize,
                                    unit = if (newLinkSize.contains("GB", true)) "GB" else "MB"
                                )
                                newLinkName = ""
                                newLinkUrl = ""
                                newLinkSize = ""
                            }
                        }) { Text("Add") }
                    }
                } else {
                    Text("Seasons (${seasons.size}) — tap to edit Episodes / ZIP / MKV", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    seasons.forEachIndexed { sIdx, s ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.BgElevated,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editingSeasonIdx = sIdx }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        s.title.ifBlank { "Season ${s.seasonNumber}" },
                                        color = MovizColors.TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        "${s.episodes.size} ep(s) • ${s.zipLinks.size} ZIP • ${s.mkvLinks.size} MKV${if (s.isFullSeasonMkv) " • Full MKV" else ""}",
                                        color = MovizColors.TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                IconButton(onClick = { editingSeasonIdx = sIdx }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Season", tint = MovizColors.Emerald, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { seasons = seasons.filterIndexed { i, _ -> i != sIdx } }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Season", tint = MovizColors.Red, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = newSeasonNum, onValueChange = { newSeasonNum = it }, label = { Text("Season #") }, singleLine = true, modifier = Modifier.width(110.dp))
                        OutlinedButton(onClick = {
                            val num = newSeasonNum.toIntOrNull() ?: (seasons.size + 1)
                            if (seasons.none { it.seasonNumber == num }) {
                                seasons = seasons + Season(id = "s$num", seasonNumber = num, title = "Season $num")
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
                            val castList = castText.split(",").map { it.trim() }.filter { it.isNotBlank() }
                            onSave(
                                initial.copy(
                                    title = title.trim(),
                                    secondTitle = secondTitle.trim().ifBlank { null },
                                    type = type,
                                    status = status,
                                    year = year.toIntOrNull() ?: 2026,
                                    posterUrl = posterUrl.trim(),
                                    backdropUrl = backdropUrl.trim().ifBlank { null },
                                    description = description.trim(),
                                    trailerUrl = trailerUrl.trim(),
                                    imdbLink = imdbLink.trim().ifBlank { null },
                                    imdbRating = imdbRating.trim().ifBlank { null },
                                    runtime = runtime.trim().ifBlank { null },
                                    country = country.trim().ifBlank { null },
                                    ottPlatform = ottPlatform.trim().ifBlank { null },
                                    cast = castList,
                                    order = orderText.toIntOrNull() ?: initial.order,
                                    subtitles = subtitles,
                                    isUpcoming = isUpcoming,
                                    genreIds = selectedGenres.toList(),
                                    languageIds = selectedLangs.toList(),
                                    qualityId = qualityId.ifBlank { null },
                                    movieLinks = movieLinks,
                                    seasons = seasons
                                ),
                                notifyUsersOnPublish
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) {
                        Text("Save to Catalog", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    editingSeasonIdx?.let { sIdx ->
        seasons.getOrNull(sIdx)?.let { targetSeason ->
            SeasonEditorDialog(
                initial = targetSeason,
                extractedLinks = state.extractedLinks,
                onSearchYoutube = onSearchYoutube,
                onShortenUrl = onShortenUrl,
                onDismiss = { editingSeasonIdx = null },
                onSave = { updatedSeason ->
                    seasons = seasons.mapIndexed { idx, s -> if (idx == sIdx) updatedSeason else s }
                    editingSeasonIdx = null
                }
            )
        }
    }
}

@Composable
private fun SeasonEditorDialog(
    initial: Season,
    extractedLinks: List<ExtractedLinkCandidate>,
    onSearchYoutube: (String, (String) -> Unit) -> Unit,
    onShortenUrl: (String, (String) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (Season) -> Unit
) {
    var seasonNum by remember { mutableStateOf(initial.seasonNumber.toString()) }
    var seasonTitle by remember { mutableStateOf(initial.title) }
    var year by remember { mutableStateOf(initial.year?.toString().orEmpty()) }
    var trailerUrl by remember { mutableStateOf(initial.trailerUrl) }
    var folderLink by remember { mutableStateOf(initial.folderLink) }
    var isFullSeasonMkv by remember { mutableStateOf(initial.isFullSeasonMkv) }

    var zipLinks by remember { mutableStateOf(initial.zipLinks) }
    var mkvLinks by remember { mutableStateOf(initial.mkvLinks) }
    var episodes by remember { mutableStateOf(initial.episodes) }

    var zipName by remember { mutableStateOf("") }
    var zipSize by remember { mutableStateOf("") }
    var zipUrl by remember { mutableStateOf("") }

    var mkvName by remember { mutableStateOf("") }
    var mkvSize by remember { mutableStateOf("") }
    var mkvUrl by remember { mutableStateOf("") }

    var editingEpisodeIdx by remember { mutableStateOf<Int?>(null) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            shape = RoundedCornerShape(16.dp),
            color = MovizColors.BgSurface
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Edit Season ${initial.seasonNumber}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = seasonNum, onValueChange = { seasonNum = it }, label = { Text("Season #") }, singleLine = true, modifier = Modifier.weight(0.7f))
                    OutlinedTextField(value = seasonTitle, onValueChange = { seasonTitle = it }, label = { Text("Season Title") }, singleLine = true, modifier = Modifier.weight(1.3f))
                    OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Year") }, singleLine = true, modifier = Modifier.weight(0.8f))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = trailerUrl, onValueChange = { trailerUrl = it }, label = { Text("Season Trailer URL") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = {
                        onSearchYoutube(seasonTitle.ifBlank { "Season $seasonNum" }) { trailerUrl = it }
                    }) { Text("YT", fontSize = 11.sp) }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = folderLink, onValueChange = { folderLink = it }, label = { Text("Season Folder Link (Optional)") }, singleLine = true, modifier = Modifier.weight(1f))
                    IconButton(onClick = { if (folderLink.isNotBlank()) onShortenUrl(folderLink) { folderLink = it } }) {
                        Icon(Icons.Default.Compress, contentDescription = "Shorten", tint = MovizColors.Sky)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Full Season MKV Mode", color = MovizColors.TextPrimary, fontSize = 13.sp)
                    Switch(checked = isFullSeasonMkv, onCheckedChange = { isFullSeasonMkv = it }, colors = SwitchDefaults.colors(checkedThumbColor = MovizColors.Emerald))
                }

                if (extractedLinks.isNotEmpty()) {
                    Surface(shape = RoundedCornerShape(10.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Quick-add from Extractor (${extractedLinks.size}):", color = MovizColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            extractedLinks.forEachIndexed { i, cand ->
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(cand.title, color = MovizColors.TextPrimary, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    TextButton(onClick = {
                                        zipLinks = zipLinks + LinkDef("zip_${System.currentTimeMillis()}_$i", cand.title.ifBlank { "ZIP" }, cand.url, cand.size, cand.unit.ifBlank { "MB" })
                                    }) { Text("+ZIP", fontSize = 10.sp) }
                                    TextButton(onClick = {
                                        mkvLinks = mkvLinks + LinkDef("mkv_${System.currentTimeMillis()}_$i", cand.title.ifBlank { "MKV" }, cand.url, cand.size, cand.unit.ifBlank { "MB" })
                                    }) { Text("+MKV", fontSize = 10.sp) }
                                    TextButton(onClick = {
                                        val nextNum = episodes.size + 1
                                        episodes = episodes + Episode(
                                            id = "ep_${System.currentTimeMillis()}_$i",
                                            episodeNumber = nextNum,
                                            title = "Episode $nextNum",
                                            links = listOf(LinkDef("epl_${System.currentTimeMillis()}_$i", cand.title.ifBlank { "720p" }, cand.url, cand.size, cand.unit.ifBlank { "MB" }))
                                        )
                                    }) { Text("+Ep", fontSize = 10.sp, color = MovizColors.Emerald) }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MovizColors.Border)
                Text("Season ZIP Links (${zipLinks.size})", color = MovizColors.Sky, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                zipLinks.forEachIndexed { idx, l ->
                    LinkRowCompact(
                        link = l,
                        onShorten = { onShortenUrl(l.url) { short -> zipLinks = zipLinks.mapIndexed { i, it -> if (i == idx) it.copy(url = short) else it } } },
                        onDelete = { zipLinks = zipLinks.filterIndexed { i, _ -> i != idx } }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = zipName, onValueChange = { zipName = it }, label = { Text("ZIP Label") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = zipSize, onValueChange = { zipSize = it }, label = { Text("Size (3.2 GB)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = zipUrl, onValueChange = { zipUrl = it }, label = { Text("ZIP URL") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = {
                        if (zipUrl.isNotBlank()) {
                            val cleanSize = zipSize.replace("GB", "", true).replace("MB", "", true).trim()
                            zipLinks = zipLinks + LinkDef("zip_${System.currentTimeMillis()}", zipName.ifBlank { "Season ZIP" }, zipUrl.trim(), cleanSize, if (zipSize.contains("GB", true)) "GB" else "MB")
                            zipName = ""; zipSize = ""; zipUrl = ""
                        }
                    }) { Text("+ ZIP") }
                }

                HorizontalDivider(color = MovizColors.Border)
                Text("Season Full MKV Links (${mkvLinks.size})", color = MovizColors.Amber, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                mkvLinks.forEachIndexed { idx, l ->
                    LinkRowCompact(
                        link = l,
                        onShorten = { onShortenUrl(l.url) { short -> mkvLinks = mkvLinks.mapIndexed { i, it -> if (i == idx) it.copy(url = short) else it } } },
                        onDelete = { mkvLinks = mkvLinks.filterIndexed { i, _ -> i != idx } }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = mkvName, onValueChange = { mkvName = it }, label = { Text("MKV Label") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = mkvSize, onValueChange = { mkvSize = it }, label = { Text("Size (4.5 GB)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = mkvUrl, onValueChange = { mkvUrl = it }, label = { Text("MKV URL") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = {
                        if (mkvUrl.isNotBlank()) {
                            val cleanSize = mkvSize.replace("GB", "", true).replace("MB", "", true).trim()
                            mkvLinks = mkvLinks + LinkDef("mkv_${System.currentTimeMillis()}", mkvName.ifBlank { "Season MKV" }, mkvUrl.trim(), cleanSize, if (mkvSize.contains("GB", true)) "GB" else "MB")
                            mkvName = ""; mkvSize = ""; mkvUrl = ""
                        }
                    }) { Text("+ MKV") }
                }

                HorizontalDivider(color = MovizColors.Border)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Episodes (${episodes.size})", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    OutlinedButton(onClick = {
                        val nextNum = (episodes.maxOfOrNull { it.episodeNumber } ?: 0) + 1
                        episodes = episodes + Episode(id = "ep_${System.currentTimeMillis()}", episodeNumber = nextNum, title = "Episode $nextNum")
                        editingEpisodeIdx = episodes.lastIndex
                    }) { Text("+ Add Episode") }
                }
                episodes.forEachIndexed { idx, ep ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MovizColors.BgElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingEpisodeIdx = idx }
                    ) {
                        Row(modifier = Modifier.padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("E${ep.episodeNumber}: ${ep.title.ifBlank { "Episode ${ep.episodeNumber}" }}", color = MovizColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Text("${ep.links.size} link(s)${if (ep.duration.isNotBlank()) " • ${ep.duration}" else ""}", color = MovizColors.TextMuted, fontSize = 11.sp)
                            }
                            IconButton(onClick = { editingEpisodeIdx = idx }) {
                                Icon(Icons.Default.Edit, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { episodes = episodes.filterIndexed { i, _ -> i != idx } }) {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(
                                initial.copy(
                                    seasonNumber = seasonNum.toIntOrNull() ?: initial.seasonNumber,
                                    title = seasonTitle.trim().ifBlank { "Season ${seasonNum.toIntOrNull() ?: initial.seasonNumber}" },
                                    year = year.toIntOrNull(),
                                    trailerUrl = trailerUrl.trim(),
                                    folderLink = folderLink.trim(),
                                    isFullSeasonMkv = isFullSeasonMkv,
                                    zipLinks = zipLinks,
                                    mkvLinks = mkvLinks,
                                    episodes = episodes
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) { Text("Apply Season", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }

    editingEpisodeIdx?.let { eIdx ->
        episodes.getOrNull(eIdx)?.let { epTarget ->
            EpisodeEditorDialog(
                initial = epTarget,
                onShortenUrl = onShortenUrl,
                onDismiss = { editingEpisodeIdx = null },
                onSave = { updatedEp ->
                    episodes = episodes.mapIndexed { i, item -> if (i == eIdx) updatedEp else item }
                    editingEpisodeIdx = null
                }
            )
        }
    }
}

@Composable
private fun EpisodeEditorDialog(
    initial: Episode,
    onShortenUrl: (String, (String) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (Episode) -> Unit
) {
    var epNum by remember { mutableStateOf(initial.episodeNumber.toString()) }
    var epTitle by remember { mutableStateOf(initial.title) }
    var duration by remember { mutableStateOf(initial.duration) }
    var description by remember { mutableStateOf(initial.description) }
    var links by remember { mutableStateOf(initial.links) }

    var newName by remember { mutableStateOf("") }
    var newSize by remember { mutableStateOf("") }
    var newUrl by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            color = MovizColors.BgSurface
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Edit Episode ${initial.episodeNumber}", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = epNum, onValueChange = { epNum = it }, label = { Text("Ep #") }, singleLine = true, modifier = Modifier.weight(0.6f))
                    OutlinedTextField(value = duration, onValueChange = { duration = it }, label = { Text("Duration") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = epTitle, onValueChange = { epTitle = it }, label = { Text("Episode Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Episode Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())

                Text("Episode Links (${links.size})", color = MovizColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                links.forEachIndexed { idx, l ->
                    LinkRowCompact(
                        link = l,
                        onShorten = { onShortenUrl(l.url) { s -> links = links.mapIndexed { i, it -> if (i == idx) it.copy(url = s) else it } } },
                        onDelete = { links = links.filterIndexed { i, _ -> i != idx } }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("Label (720p)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = newSize, onValueChange = { newSize = it }, label = { Text("Size (450 MB)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = newUrl, onValueChange = { newUrl = it }, label = { Text("URL") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = {
                        if (newUrl.isNotBlank()) {
                            val cleanSize = newSize.replace("GB", "", true).replace("MB", "", true).trim()
                            links = links + LinkDef("epl_${System.currentTimeMillis()}", newName.ifBlank { "Download" }, newUrl.trim(), cleanSize, if (newSize.contains("GB", true)) "GB" else "MB")
                            newName = ""; newSize = ""; newUrl = ""
                        }
                    }) { Text("+ Link") }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = MovizColors.TextSecondary) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(
                                initial.copy(
                                    episodeNumber = epNum.toIntOrNull() ?: initial.episodeNumber,
                                    title = epTitle.trim(),
                                    duration = duration.trim(),
                                    description = description.trim(),
                                    links = links
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) { Text("Save Episode", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun LinkRowCompact(
    link: LinkDef,
    onShorten: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(shape = RoundedCornerShape(8.dp), color = MovizColors.BgElevated, modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${link.name.ifBlank { "Link" }} • ${link.size}${link.unit}", color = MovizColors.TextPrimary, fontSize = 12.sp)
                Text(link.url, color = MovizColors.TextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onShorten) {
                Icon(Icons.Default.Compress, contentDescription = "Shorten", tint = MovizColors.Sky, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun CollectionsSubTab(
    collections: List<AppCollection>,
    catalog: List<ContentItem>,
    onSaveCollection: (AppCollection) -> Unit,
    onMoveCollection: (String, Boolean) -> Unit,
    onDeleteCollection: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var editingCollection by remember { mutableStateOf<AppCollection?>(null) }
    var pickingItemsCollection by remember { mutableStateOf<AppCollection?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MovizColors.BgSurface,
                border = BorderStroke(1.dp, MovizColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Create Collection", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Collection Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                onSaveCollection(
                                    AppCollection(
                                        title = title.trim(),
                                        description = description.trim().ifBlank { null },
                                        order = collections.size + 1
                                    )
                                )
                                title = ""
                                description = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Add Collection", fontWeight = FontWeight.Bold) }
                }
            }
        }
        items(collections, key = { it.id }) { col ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MovizColors.BgSurface,
                border = BorderStroke(1.dp, MovizColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(col.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold)
                        if (!col.description.isNullOrBlank()) {
                            Text(col.description, color = MovizColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("${col.contentIds.size} item(s) • Order #${col.order}", color = MovizColors.Emerald, fontSize = 12.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { pickingItemsCollection = col }) {
                            Icon(Icons.Default.ListAlt, contentDescription = "Manage Items", tint = MovizColors.Sky)
                        }
                        IconButton(onClick = { onMoveCollection(col.id, true) }) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", tint = MovizColors.TextSecondary)
                        }
                        IconButton(onClick = { onMoveCollection(col.id, false) }) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", tint = MovizColors.TextSecondary)
                        }
                        IconButton(onClick = { editingCollection = col }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MovizColors.TextSecondary)
                        }
                        IconButton(onClick = { onDeleteCollection(col.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MovizColors.Red)
                        }
                    }
                }
            }
        }
    }

    editingCollection?.let { target ->
        var editTitle by remember(target.id) { mutableStateOf(target.title) }
        var editDesc by remember(target.id) { mutableStateOf(target.description.orEmpty()) }
        Dialog(onDismissRequest = { editingCollection = null }) {
            Surface(shape = RoundedCornerShape(16.dp), color = MovizColors.BgSurface) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Edit Collection", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    OutlinedTextField(value = editTitle, onValueChange = { editTitle = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = editDesc, onValueChange = { editDesc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { editingCollection = null }) { Text("Cancel") }
                        Button(
                            onClick = {
                                if (editTitle.isNotBlank()) {
                                    onSaveCollection(target.copy(title = editTitle.trim(), description = editDesc.trim().ifBlank { null }))
                                    editingCollection = null
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                        ) { Text("Save") }
                    }
                }
            }
        }
    }

    pickingItemsCollection?.let { target ->
        CollectionItemsPickerDialog(
            collection = target,
            catalog = catalog,
            onDismiss = { pickingItemsCollection = null },
            onSaveIds = { updatedIds ->
                onSaveCollection(target.copy(contentIds = updatedIds))
                pickingItemsCollection = null
            }
        )
    }
}

@Composable
private fun CollectionItemsPickerDialog(
    collection: AppCollection,
    catalog: List<ContentItem>,
    onDismiss: () -> Unit,
    onSaveIds: (List<String>) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selectedIds by remember(collection.id) { mutableStateOf(collection.contentIds.toSet()) }

    val filtered = remember(catalog, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) catalog else catalog.filter { it.title.lowercase().contains(q) }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            color = MovizColors.BgSurface
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${collection.title} Items (${selectedIds.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search catalog...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(filtered, key = { it.id }) { item ->
                        val checked = selectedIds.contains(item.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedIds = if (checked) selectedIds - item.id else selectedIds + item.id
                                }
                                .padding(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    selectedIds = if (it) selectedIds + item.id else selectedIds - item.id
                                }
                            )
                            Text("${item.title} (${item.year} • ${item.type})", color = MovizColors.TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSaveIds(selectedIds.toList()) },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22))
                    ) { Text("Save Items", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun TaxonomySubTab(
    state: AdminUiState,
    onSaveGenre: (String?, String) -> Unit,
    onDeleteGenre: (String) -> Unit,
    onSaveLanguage: (String?, String) -> Unit,
    onDeleteLanguage: (String) -> Unit,
    onSaveQuality: (String?, String, String?) -> Unit,
    onDeleteQuality: (String) -> Unit
) {
    var genreInput by remember { mutableStateOf("") }
    var langInput by remember { mutableStateOf("") }
    var qualInput by remember { mutableStateOf("") }
    var qualColor by remember { mutableStateOf("#10B981") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Genres (${state.genres.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = genreInput, onValueChange = { genreInput = it }, label = { Text("Add Genre") }, singleLine = true, modifier = Modifier.weight(1f))
            Button(onClick = { if (genreInput.isNotBlank()) { onSaveGenre(null, genreInput.trim()); genreInput = "" } }) { Text("Add") }
        }
        state.genres.forEach { g ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(g.name, color = MovizColors.TextSecondary)
                IconButton(onClick = { onDeleteGenre(g.id) }) { Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red) }
            }
        }

        HorizontalDivider(color = MovizColors.Border)
        Text("Languages (${state.languages.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = langInput, onValueChange = { langInput = it }, label = { Text("Add Language") }, singleLine = true, modifier = Modifier.weight(1f))
            Button(onClick = { if (langInput.isNotBlank()) { onSaveLanguage(null, langInput.trim()); langInput = "" } }) { Text("Add") }
        }
        state.languages.forEach { l ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(l.name, color = MovizColors.TextSecondary)
                IconButton(onClick = { onDeleteLanguage(l.id) }) { Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red) }
            }
        }

        HorizontalDivider(color = MovizColors.Border)
        Text("Qualities (${state.qualities.size})", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = qualInput, onValueChange = { qualInput = it }, label = { Text("Quality (4K HDR)") }, singleLine = true, modifier = Modifier.weight(1.3f))
            OutlinedTextField(value = qualColor, onValueChange = { qualColor = it }, label = { Text("Color Hex") }, singleLine = true, modifier = Modifier.weight(1f))
            Button(onClick = {
                if (qualInput.isNotBlank()) {
                    onSaveQuality(null, qualInput.trim(), qualColor.trim().ifBlank { "#10B981" })
                    qualInput = ""
                }
            }) { Text("Add") }
        }
        state.qualities.forEach { q ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${q.name}${q.color?.let { " ($it)" } ?: ""}", color = MovizColors.TextSecondary)
                IconButton(onClick = { onDeleteQuality(q.id) }) { Icon(Icons.Default.Delete, contentDescription = null, tint = MovizColors.Red) }
            }
        }
    }
}
