package com.onda.player.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.onda.player.data.AlbumGroup
import com.onda.player.data.DetailDestination
import com.onda.player.data.DetailType
import com.onda.player.data.FolderGroup
import com.onda.player.data.Playlist
import com.onda.player.data.Track
import com.onda.player.data.formatDurationWords
import com.onda.player.data.formatSize
import com.onda.player.ui.OndaUiState
import com.onda.player.ui.components.OndaArtwork
import com.onda.player.ui.components.OndaFilterChip
import com.onda.player.ui.components.OndaTrackRow
import com.onda.player.ui.theme.LocalOndaColors
import com.onda.player.ui.theme.LocalOndaStrings
import com.onda.player.ui.theme.OndaMonoMedium
import com.onda.player.ui.theme.OndaMonoSmall
import com.onda.player.ui.theme.OndaSpacing

private enum class LibraryFilter {
    SONGS,
    VIDEOS,
    ALBUMS,
    PLAYLISTS,
    FOLDERS,
    FLAC,
}

private enum class SongSort {
    RECENT,
    TITLE,
    DURATION,
}

@Composable
fun LibraryScreen(
    state: OndaUiState,
    loadArt: suspend (Track) -> Bitmap?,
    getCachedArt: ((Track) -> Bitmap?)? = null,
    onPlayTracks: (List<Track>, Int, Boolean) -> Unit,
    onOpenDetail: (DetailDestination) -> Unit,
    onTrackOptions: (Track) -> Unit,
    onCreatePlaylistClick: () -> Unit,
    onRequestPermission: () -> Unit,
    onAddFolderClick: () -> Unit,
    onPickFilesClick: () -> Unit,
    onLoadDemoClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val onda = LocalOndaColors.current
    val str = LocalOndaStrings.current
    var activeFilter by remember { mutableStateOf(LibraryFilter.SONGS) }
    var songSort by remember { mutableStateOf(SongSort.RECENT) }

    val filteredTracks = remember(state.tracks, activeFilter, songSort) {
        val base = when (activeFilter) {
            LibraryFilter.VIDEOS -> state.tracks.filter { it.isVideo }
            LibraryFilter.FLAC -> state.tracks.filter { it.isLossless }
            LibraryFilter.SONGS -> state.tracks
            else -> state.tracks
        }
        when (songSort) {
            SongSort.RECENT -> base
            SongSort.TITLE -> base.sortedBy { it.title.lowercase() }
            SongSort.DURATION -> base.sortedByDescending { it.durationMs }
        }
    }

    val filteredAlbums = remember(state.albums, activeFilter) {
        when (activeFilter) {
            LibraryFilter.FLAC -> state.albums.filter { it.hasLossless }
            else -> state.albums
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
        verticalArrangement = Arrangement.Top,
    ) {
        // Heading & Storage Summary
        item {
            Column(
                modifier = Modifier.padding(bottom = OndaSpacing.Section),
                verticalArrangement = Arrangement.spacedBy(OndaSpacing.Xs),
            ) {
                Text(
                    text = str.libraryTitle,
                    style = MaterialTheme.typography.displaySmall,
                    color = cs.onSurface,
                )
                val summary = if (state.tracks.isEmpty()) {
                    str.libraryEmptySummary
                } else {
                    str.librarySummary(state.tracks.size, formatSize(state.totalSizeBytes))
                }
                Text(
                    text = summary,
                    style = OndaMonoMedium,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        // Empty / Permission state
        if (state.tracks.isEmpty()) {
            item {
                EmptyLibraryCard(
                    hasPermission = state.hasStoragePermission,
                    onRequestPermission = onRequestPermission,
                    onAddFolderClick = onAddFolderClick,
                    onPickFilesClick = onPickFilesClick,
                    onLoadDemoClick = onLoadDemoClick,
                )
            }
            return@LazyColumn
        }

        // Filter Chips
        item {
            LazyRow(
                modifier = Modifier.padding(bottom = OndaSpacing.Section),
                horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Sm),
            ) {
                LibraryFilter.entries.forEach { filter ->
                    val label = when (filter) {
                        LibraryFilter.SONGS -> str.filterSongs
                        LibraryFilter.VIDEOS -> str.filterVideos
                        LibraryFilter.ALBUMS -> str.filterAlbums
                        LibraryFilter.PLAYLISTS -> str.filterPlaylists
                        LibraryFilter.FOLDERS -> str.filterFolders
                        LibraryFilter.FLAC -> str.filterFlac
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

        // Primary Playback Actions
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = OndaSpacing.Section),
                horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Md),
            ) {
                Button(
                    onClick = { onPlayTracks(filteredTracks, 0, false) },
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = cs.primary,
                        contentColor = cs.onPrimary,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(str.play, style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = { onPlayTracks(filteredTracks, 0, true) },
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, onda.border),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = onda.cardSurface,
                        contentColor = cs.onSurface,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = null,
                        tint = cs.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(str.shuffle, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Featured Lossless Playlist Card (hidden on Canciones / Videos tabs)
        if (activeFilter != LibraryFilter.SONGS && activeFilter != LibraryFilter.VIDEOS) {
            item {
                val featured = state.featuredTracks
                val totalDur = featured.sumOf { it.durationMs }
                val totalSize = featured.sumOf { it.sizeBytes }
                val title = if (state.losslessCount > 0) "Sesión Lossless" else "Selección destacada"

                Column(
                    modifier = Modifier.padding(bottom = OndaSpacing.Section),
                    verticalArrangement = Arrangement.spacedBy(OndaSpacing.Md),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Playlist destacada",
                            style = MaterialTheme.typography.headlineMedium,
                            color = cs.onSurface,
                        )
                        Text(
                            text = "Ver ${state.playlists.size} listas",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary,
                            modifier = Modifier.clickable { activeFilter = LibraryFilter.PLAYLISTS },
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = onda.cardSurface,
                        border = BorderStroke(1.dp, onda.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(OndaSpacing.Lg),
                            verticalArrangement = Arrangement.spacedBy(OndaSpacing.Md),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = cs.onSurface,
                                )
                                Text(
                                    text = "${featured.size} pistas · ${formatDurationWords(totalDur)} · ${formatSize(totalSize)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val badge = buildString {
                                    append(if (state.losslessCount > 0) "FLAC / Lossless" else "MP3 Local")
                                    if (state.lyricsCount > 0) append(" · Con letras")
                                }
                                Text(
                                    text = badge,
                                    style = OndaMonoSmall,
                                    color = if (state.losslessCount > 0) onda.hifiAccent else cs.onSurfaceVariant,
                                )
                                Button(
                                    onClick = { onPlayTracks(featured, 0, false) },
                                    shape = RoundedCornerShape(4.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier.height(36.dp),
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Escuchar", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Dynamic section based on filter chip
        when (activeFilter) {
            LibraryFilter.SONGS, LibraryFilter.VIDEOS -> {
                // Handled directly by the full list below
            }

            LibraryFilter.ALBUMS, LibraryFilter.FLAC -> {
                item {
                    Column(
                        modifier = Modifier.padding(bottom = OndaSpacing.Section),
                        verticalArrangement = Arrangement.spacedBy(OndaSpacing.Md),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (activeFilter == LibraryFilter.FLAC) "Álbumes sin pérdida" else "Álbumes recientes",
                                style = MaterialTheme.typography.headlineMedium,
                                color = cs.onSurface,
                            )
                            Text(
                                text = "${filteredAlbums.size} álbumes",
                                style = OndaMonoSmall,
                                color = cs.onSurfaceVariant,
                            )
                        }

                        if (filteredAlbums.isEmpty()) {
                            Text(
                                text = "No se encontraron archivos FLAC/WAV en tu biblioteca.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                            )
                        } else {
                            val rows = filteredAlbums.take(12).chunked(2)
                            Column(verticalArrangement = Arrangement.spacedBy(OndaSpacing.Md)) {
                                rows.forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Md),
                                    ) {
                                        pair.forEach { album ->
                                            AlbumCard(
                                                album = album,
                                                loadArt = loadArt,
                                                getCachedArt = getCachedArt,
                                                onClick = {
                                                    onOpenDetail(
                                                        DetailDestination(
                                                            type = DetailType.ALBUM,
                                                            id = album.key,
                                                            title = album.name,
                                                            subtitle = "${album.artist} · ${album.tracks.size} pistas",
                                                        )
                                                    )
                                                },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            LibraryFilter.PLAYLISTS -> {
                item {
                    Box(modifier = Modifier.padding(bottom = OndaSpacing.Section)) {
                        PlaylistsSection(
                            playlists = state.playlists,
                            favoritesCount = state.favorites.size,
                            onCreatePlaylist = onCreatePlaylistClick,
                            onOpenFavorites = {
                                onOpenDetail(
                                    DetailDestination(
                                        type = DetailType.MOOD,
                                        id = "favorites",
                                        title = "Tus favoritas",
                                        subtitle = "${state.favorites.size} pistas guardadas",
                                    )
                                )
                            },
                            onOpenPlaylist = { pl ->
                                onOpenDetail(
                                    DetailDestination(
                                        type = DetailType.PLAYLIST,
                                        id = pl.id,
                                        title = pl.name,
                                        subtitle = "${pl.trackIds.size} pistas",
                                    )
                                )
                            },
                        )
                    }
                }
            }

            LibraryFilter.FOLDERS -> {
                item {
                    Box(modifier = Modifier.padding(bottom = OndaSpacing.Section)) {
                        FoldersSection(
                            folders = state.folders,
                            onAddFolderClick = onAddFolderClick,
                            onOpenFolder = { folder ->
                                onOpenDetail(
                                    DetailDestination(
                                        type = DetailType.FOLDER,
                                        id = folder.path,
                                        title = folder.displayName,
                                        subtitle = "${folder.tracks.size} pistas · ${formatSize(folder.totalSizeBytes)}",
                                    )
                                )
                            },
                        )
                    }
                }
            }
        }

        // Songs/Videos header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = OndaSpacing.Md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = when (activeFilter) {
                            LibraryFilter.SONGS -> str.songsHeader
                            LibraryFilter.VIDEOS -> str.videosHeader
                            else -> str.recentAdded
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = cs.onSurface,
                    )
                    Text(
                        text = str.tracksCount(filteredTracks.size),
                        style = OndaMonoSmall,
                        color = cs.onSurfaceVariant,
                    )
                }

                // Sort cycle chip (Recent -> A–Z -> Duration)
                val sortLabel = when (songSort) {
                    SongSort.RECENT -> str.sortRecent
                    SongSort.TITLE -> str.sortTitle
                    SongSort.DURATION -> str.sortDuration
                }
                Surface(
                    onClick = {
                        val entries = SongSort.entries
                        songSort = entries[(songSort.ordinal + 1) % entries.size]
                    },
                    shape = RoundedCornerShape(4.dp),
                    color = onda.cardSurface,
                    border = BorderStroke(1.dp, onda.border),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SwapVert,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = sortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurface,
                        )
                    }
                }
            }
        }

        if (filteredTracks.isEmpty() && activeFilter == LibraryFilter.VIDEOS) {
            item {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = onda.cardSurface,
                    border = BorderStroke(1.dp, onda.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = str.noVideosFound,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(OndaSpacing.Lg),
                    )
                }
            }
        }

        // Full virtualized songs rows with crisp 1dp hairline borders matching user screenshot
        itemsIndexed(
            items = filteredTracks,
            key = { _, track -> track.id },
        ) { idx, track ->
            val isFirst = idx == 0
            val isLast = idx == filteredTracks.lastIndex
            val borderColor = onda.border
            val shape = RoundedCornerShape(
                topStart = if (isFirst) 4.dp else 0.dp,
                topEnd = if (isFirst) 4.dp else 0.dp,
                bottomStart = if (isLast) 4.dp else 0.dp,
                bottomEnd = if (isLast) 4.dp else 0.dp,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(onda.cardSurface)
                    .drawWithContent {
                        drawContent()
                        val stroke = 1.dp.toPx()
                        val half = stroke / 2f
                        // Left & right frame lines
                        drawLine(borderColor, Offset(half, 0f), Offset(half, size.height), stroke)
                        drawLine(borderColor, Offset(size.width - half, 0f), Offset(size.width - half, size.height), stroke)
                        // Top line only on first row
                        if (isFirst) {
                            drawLine(borderColor, Offset(0f, half), Offset(size.width, half), stroke)
                        }
                        // Bottom hairline on every row
                        drawLine(borderColor, Offset(0f, size.height - half), Offset(size.width, size.height - half), stroke)
                    },
            ) {
                OndaTrackRow(
                    track = track,
                    isCurrent = state.currentTrack?.id == track.id,
                    onClick = { onPlayTracks(filteredTracks, idx, false) },
                    onMoreClick = { onTrackOptions(track) },
                )
            }
        }
    }
}

@Composable
private fun AlbumCard(
    album: AlbumGroup,
    loadArt: suspend (Track) -> Bitmap?,
    getCachedArt: ((Track) -> Bitmap?)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val onda = LocalOndaColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(4.dp),
        color = onda.cardSurface,
        border = BorderStroke(1.dp, onda.border),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(OndaSpacing.Sm),
            verticalArrangement = Arrangement.spacedBy(OndaSpacing.Sm),
        ) {
            OndaArtwork(
                track = album.representativeTrack,
                loadArt = loadArt,
                getCachedArt = getCachedArt,
                cornerRadius = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = album.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = album.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = album.primarySpec,
                    style = OndaMonoSmall,
                    color = if (album.hasLossless) onda.hifiAccent else cs.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun PlaylistsSection(
    playlists: List<Playlist>,
    favoritesCount: Int,
    onCreatePlaylist: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val onda = LocalOndaColors.current

    Column(verticalArrangement = Arrangement.spacedBy(OndaSpacing.Md)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Tus playlists",
                style = MaterialTheme.typography.headlineMedium,
                color = cs.onSurface,
            )
            OutlinedButton(
                onClick = onCreatePlaylist,
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, onda.border),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier.height(34.dp),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Nueva", style = MaterialTheme.typography.labelSmall)
            }
        }

        Surface(
            shape = RoundedCornerShape(4.dp),
            color = onda.cardSurface,
            border = BorderStroke(1.dp, onda.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenFavorites)
                        .padding(horizontal = OndaSpacing.Md, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Md),
                    ) {
                        Icon(Icons.Outlined.LibraryMusic, contentDescription = null, tint = onda.hifiAccent)
                        Column {
                            Text("Tus favoritas", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                            Text("Guardadas en este dispositivo", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }
                    Text("$favoritesCount", style = OndaMonoMedium, color = onda.hifiAccent)
                }

                playlists.forEach { pl ->
                    HorizontalDivider(thickness = 1.dp, color = onda.border)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenPlaylist(pl) }
                            .padding(horizontal = OndaSpacing.Md, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Md),
                        ) {
                            Icon(Icons.Outlined.PlaylistPlay, contentDescription = null, tint = cs.primary)
                            Column {
                                Text(pl.name, style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                                Text("Playlist local", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                        }
                        Text("${pl.trackIds.size} pistas", style = OndaMonoSmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun FoldersSection(
    folders: List<FolderGroup>,
    onAddFolderClick: () -> Unit,
    onOpenFolder: (FolderGroup) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val onda = LocalOndaColors.current
    Column(verticalArrangement = Arrangement.spacedBy(OndaSpacing.Md)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Carpetas locales",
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
                Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Agregar", style = MaterialTheme.typography.labelSmall)
            }
        }

        Surface(
            shape = RoundedCornerShape(4.dp),
            color = onda.cardSurface,
            border = BorderStroke(1.dp, onda.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                folders.forEachIndexed { idx, folder ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenFolder(folder) }
                            .padding(horizontal = OndaSpacing.Md, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Md),
                        ) {
                            Icon(Icons.Outlined.Folder, contentDescription = null, tint = cs.primary)
                            Column {
                                Text(
                                    text = folder.path,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${folder.tracks.size} pistas · ${formatSize(folder.totalSizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = folder.badge,
                            style = OndaMonoSmall,
                            color = if (folder.badge in setOf("HI-RES", "FLAC")) onda.hifiAccent else cs.onSurfaceVariant,
                        )
                    }
                    if (idx < folders.lastIndex) {
                        HorizontalDivider(thickness = 1.dp, color = onda.border)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryCard(
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onAddFolderClick: () -> Unit,
    onPickFilesClick: () -> Unit,
    onLoadDemoClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val onda = LocalOndaColors.current
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = onda.cardSurface,
        border = BorderStroke(1.dp, onda.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(OndaSpacing.Lg),
            verticalArrangement = Arrangement.spacedBy(OndaSpacing.Md),
        ) {
            Text(
                text = if (hasPermission) "No se encontró música local todavía" else "Carga tu música MP3 / FLAC",
                style = MaterialTheme.typography.headlineMedium,
                color = cs.onSurface,
            )
            Text(
                text = "Onda funciona completamente sin conexión y sin inicio de sesión. Escanea las carpetas de tu teléfono, agrega una carpeta personalizada o prueba el reproductor con tonos de referencia WAV.",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
            )

            if (!hasPermission) {
                Button(
                    onClick = onRequestPermission,
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                ) {
                    Text("Permitir acceso y escanear", style = MaterialTheme.typography.labelLarge)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Sm),
            ) {
                OutlinedButton(
                    onClick = onAddFolderClick,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, onda.border),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                ) {
                    Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Carpeta", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onPickFilesClick,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, onda.border),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                ) {
                    Icon(Icons.Outlined.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Archivo", style = MaterialTheme.typography.labelLarge)
                }
            }

            OutlinedButton(
                onClick = onLoadDemoClick,
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, onda.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
            ) {
                Icon(Icons.Outlined.Science, contentDescription = null, tint = onda.hifiAccent, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Cargar 3 pistas de prueba WAV + letras .lrc", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
