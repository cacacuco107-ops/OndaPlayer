package com.onda.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.onda.player.data.DetailDestination
import com.onda.player.data.DetailType
import com.onda.player.data.MoodCategory
import com.onda.player.data.Track
import com.onda.player.data.formatSize
import com.onda.player.ui.OndaUiState
import com.onda.player.ui.components.OndaFilterChip
import com.onda.player.ui.components.OndaTrackRow
import com.onda.player.ui.theme.LocalOndaColors
import com.onda.player.ui.theme.LocalOndaStrings
import com.onda.player.ui.theme.OndaMonoSmall
import com.onda.player.ui.theme.OndaSpacing

private enum class SearchFilter {
    ALL,
    VIDEOS,
    HIRES,
    FLAC,
    LYRICS,
    FAVORITES,
}

@Composable
fun SearchScreen(
    state: OndaUiState,
    moodCategories: List<MoodCategory>,
    onQueryChange: (String) -> Unit,
    onPlayTracks: (List<Track>, Int, Boolean) -> Unit,
    onOpenDetail: (DetailDestination) -> Unit,
    onTrackOptions: (Track) -> Unit,
    onAddFolderClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val onda = LocalOndaColors.current
    val str = LocalOndaStrings.current
    var activeFilter by remember { mutableStateOf(SearchFilter.ALL) }

    val matchingTracks = remember(state.tracks, state.searchQuery, activeFilter, state.favorites) {
        val q = state.searchQuery.trim().lowercase()
        state.tracks.filter { t ->
            val passFilter = when (activeFilter) {
                SearchFilter.ALL -> true
                SearchFilter.VIDEOS -> t.isVideo
                SearchFilter.HIRES -> t.isHiRes
                SearchFilter.FLAC -> t.isLossless
                SearchFilter.LYRICS -> t.hasLyrics
                SearchFilter.FAVORITES -> t.id in state.favorites
            }
            if (!passFilter) return@filter false
            if (q.isEmpty()) return@filter true
            q in t.title.lowercase() ||
                q in t.artist.lowercase() ||
                q in t.album.lowercase() ||
                q in t.format.lowercase() ||
                q in t.genre.lowercase() ||
                q in t.folderPath.lowercase()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.surface),
        contentPadding = PaddingValues(
            start = OndaSpacing.PageMargin,
            end = OndaSpacing.PageMargin,
            top = OndaSpacing.Lg,
            bottom = 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(OndaSpacing.Section),
    ) {
        // Heading matching buscador_y_g_neros.html
        item {
            Column(verticalArrangement = Arrangement.spacedBy(OndaSpacing.Xs)) {
                Text(
                    text = str.searchTitle,
                    style = MaterialTheme.typography.displaySmall,
                    color = cs.onSurface,
                )
                Text(
                    text = str.searchSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        // Searchbar + Format Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(OndaSpacing.Md)) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = onda.cardSurface,
                    border = BorderStroke(1.dp, onda.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = OndaSpacing.Md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Sm),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        BasicTextField(
                            value = state.searchQuery,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = cs.onSurface),
                            cursorBrush = SolidColor(cs.primary),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                if (state.searchQuery.isEmpty()) {
                                    Text(
                                        text = str.searchPlaceholder,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = cs.onSurfaceVariant,
                                    )
                                }
                                inner()
                            },
                        )
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onQueryChange("") },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = null,
                                    tint = cs.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Sm)) {
                    SearchFilter.entries.forEach { filter ->
                        val label = when (filter) {
                            SearchFilter.ALL -> str.filterAll
                            SearchFilter.VIDEOS -> str.filterVideoChip
                            SearchFilter.HIRES -> str.filterHiRes
                            SearchFilter.FLAC -> str.filterFlac
                            SearchFilter.LYRICS -> str.filterLyrics
                            SearchFilter.FAVORITES -> str.filterFavorites
                        }
                        item {
                            OndaFilterChip(
                                label = label,
                                selected = activeFilter == filter,
                                onClick = { activeFilter = filter },
                            )
                        }
                    }
                }
            }
        }

        // Instant Search Results when typing or filtering
        if (state.searchQuery.isNotBlank() || activeFilter != SearchFilter.ALL) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(OndaSpacing.Md)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Resultados",
                            style = MaterialTheme.typography.headlineMedium,
                            color = cs.onSurface,
                        )
                        Text(
                            text = "${matchingTracks.size} pistas",
                            style = OndaMonoSmall,
                            color = cs.onSurfaceVariant,
                        )
                    }

                    if (matchingTracks.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = onda.cardSurface,
                            border = BorderStroke(1.dp, onda.border),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "No hay pistas que coincidan con tu búsqueda.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(OndaSpacing.Lg),
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = onda.cardSurface,
                            border = BorderStroke(1.dp, onda.border),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column {
                                val shown = matchingTracks.take(40)
                                shown.forEachIndexed { idx, track ->
                                    OndaTrackRow(
                                        track = track,
                                        isCurrent = state.currentTrack?.id == track.id,
                                        onClick = { onPlayTracks(matchingTracks, idx, false) },
                                        onMoreClick = { onTrackOptions(track) },
                                    )
                                    if (idx < shown.lastIndex) {
                                        HorizontalDivider(thickness = 1.dp, color = onda.border)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Categorías y estados de ánimo (local, offline, sin cuenta)
        if (moodCategories.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(OndaSpacing.Md)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Categorías y ambiente",
                            style = MaterialTheme.typography.headlineMedium,
                            color = cs.onSurface,
                        )
                        Text(
                            text = "Local",
                            style = OndaMonoSmall,
                            color = cs.onSurfaceVariant,
                        )
                    }

                    val rows = moodCategories.chunked(2)
                    Column(verticalArrangement = Arrangement.spacedBy(OndaSpacing.Md)) {
                        rows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Md),
                            ) {
                                pair.forEach { mood ->
                                    Surface(
                                        onClick = {
                                            onOpenDetail(
                                                DetailDestination(
                                                    type = DetailType.MOOD,
                                                    id = mood.id,
                                                    title = mood.title,
                                                    subtitle = "${mood.tracks.size} pistas · ${mood.subtitle}",
                                                )
                                            )
                                        },
                                        shape = RoundedCornerShape(4.dp),
                                        color = onda.cardSurface,
                                        border = BorderStroke(1.dp, onda.border),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(OndaSpacing.Md),
                                            verticalArrangement = Arrangement.spacedBy(OndaSpacing.Sm),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.Top,
                                            ) {
                                                Text(
                                                    text = mood.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = cs.onSurface,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Icon(
                                                    imageVector = Icons.Outlined.ArrowForward,
                                                    contentDescription = null,
                                                    tint = cs.primary,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = "${mood.tracks.size} pistas",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = cs.onSurfaceVariant,
                                                )
                                                Text(
                                                    text = mood.badge,
                                                    style = OndaMonoSmall,
                                                    color = if (mood.badge in setOf("FLAC", "FAV")) onda.hifiAccent else cs.primary,
                                                )
                                            }
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Genres 2-Column Grid matching buscador_y_g_neros.html
        if (state.genres.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(OndaSpacing.Md)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Explorar por género",
                            style = MaterialTheme.typography.headlineMedium,
                            color = cs.onSurface,
                        )
                        Text(
                            text = "${state.genres.size} géneros",
                            style = OndaMonoSmall,
                            color = cs.onSurfaceVariant,
                        )
                    }

                    val rows = state.genres.chunked(2)
                    Column(verticalArrangement = Arrangement.spacedBy(OndaSpacing.Md)) {
                        rows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Md),
                            ) {
                                pair.forEach { genre ->
                                    Surface(
                                        onClick = {
                                            onOpenDetail(
                                                DetailDestination(
                                                    type = DetailType.GENRE,
                                                    id = genre.name,
                                                    title = genre.name,
                                                    subtitle = "${genre.tracks.size} pistas locales",
                                                )
                                            )
                                        },
                                        shape = RoundedCornerShape(4.dp),
                                        color = onda.cardSurface,
                                        border = BorderStroke(1.dp, onda.border),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(OndaSpacing.Md),
                                            verticalArrangement = Arrangement.spacedBy(OndaSpacing.Sm),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.Top,
                                            ) {
                                                Text(
                                                    text = genre.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = cs.onSurface,
                                                    maxLines = 2,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Icon(
                                                    imageVector = Icons.Outlined.ArrowForward,
                                                    contentDescription = null,
                                                    tint = cs.primary,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = "${genre.tracks.size} pistas locales",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = cs.onSurfaceVariant,
                                                )
                                                Text(
                                                    text = genre.primarySpec,
                                                    style = OndaMonoSmall,
                                                    color = if (genre.hasLossless) onda.hifiAccent else cs.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Rutas y colecciones matching HTML
        item {
            Column(verticalArrangement = Arrangement.spacedBy(OndaSpacing.Md)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Rutas y colecciones",
                        style = MaterialTheme.typography.headlineMedium,
                        color = cs.onSurface,
                    )
                    OutlinedButton(
                        onClick = onAddFolderClick,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, onda.border),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp),
                    ) {
                        Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Carpeta", style = MaterialTheme.typography.labelSmall)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = onda.cardSurface,
                    border = BorderStroke(1.dp, onda.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        val folders = state.folders.take(6)
                        folders.forEachIndexed { idx, folder ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onOpenDetail(
                                            DetailDestination(
                                                type = DetailType.FOLDER,
                                                id = folder.path,
                                                title = folder.displayName,
                                                subtitle = "${folder.tracks.size} pistas · ${formatSize(folder.totalSizeBytes)}",
                                            )
                                        )
                                    }
                                    .padding(horizontal = OndaSpacing.Md, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = folder.path,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = cs.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${folder.albumCount} álbumes · ${formatSize(folder.totalSizeBytes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant,
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = folder.badge,
                                    style = OndaMonoSmall,
                                    color = if (folder.badge in setOf("HI-RES", "FLAC")) onda.hifiAccent else cs.onSurfaceVariant,
                                )
                            }
                            HorizontalDivider(thickness = 1.dp, color = onda.border)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { activeFilter = SearchFilter.LYRICS }
                                .padding(horizontal = OndaSpacing.Md, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pistas con letra sincronizada",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = cs.onSurface,
                                )
                                Text(
                                    text = "${state.lyricsCount} archivos .lrc vinculados",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "LRC",
                                style = OndaMonoSmall,
                                color = cs.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}
