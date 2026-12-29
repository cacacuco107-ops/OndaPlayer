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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.onda.player.data.LrcParser
import com.onda.player.data.RepeatMode
import com.onda.player.data.Track
import com.onda.player.data.formatDuration
import com.onda.player.ui.OndaUiState
import com.onda.player.ui.PlaybackProgress
import com.onda.player.ui.components.OndaArtwork
import com.onda.player.ui.components.OndaFilterChip
import com.onda.player.ui.theme.LocalOndaColors
import com.onda.player.ui.theme.LocalOndaStrings
import com.onda.player.ui.theme.OndaMonoMedium
import com.onda.player.ui.theme.OndaMonoSmall
import com.onda.player.ui.theme.OndaSpacing
import kotlinx.coroutines.flow.StateFlow

@Composable
fun NowPlayingScreen(
    state: OndaUiState,
    progressFlow: StateFlow<PlaybackProgress>,
    player: Player?,
    initialTab: Int,
    loadArt: suspend (Track) -> Bitmap?,
    getCachedArt: ((Track) -> Bitmap?)? = null,
    onDismiss: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenEq: () -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onLinkLyrics: (Track) -> Unit,
    onShareToCloud: (Track) -> Unit,
    onShowSpecs: (Track) -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val onda = LocalOndaColors.current
    val str = LocalOndaStrings.current
    val track = state.currentTrack ?: return
    val progress by progressFlow.collectAsState()
    val positionMs = progress.positionMs
    val durationMs = progress.durationMs
    val isFav = track.id in state.favorites
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var showVideo by remember(track.id) { mutableStateOf(track.isVideo) }

    var isSeeking by remember { mutableStateOf(false) }
    var seekFraction by remember { mutableFloatStateOf(0f) }
    val realFraction = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val sliderFraction = if (isSeeking) seekFraction else realFraction
    val displayPosMs = if (isSeeking) (seekFraction * durationMs).toLong() else positionMs

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.surface)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = OndaSpacing.Sm, vertical = OndaSpacing.Sm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = "Minimizar reproductor",
                    tint = cs.onSurface,
                    modifier = Modifier.size(28.dp),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Xs)) {
                OndaFilterChip(str.npPlaying, activeTab == 0, { activeTab = 0 })
                OndaFilterChip(str.npLyrics, activeTab == 1, { activeTab = 1 })
                OndaFilterChip(str.npQueue, activeTab == 2, { activeTab = 2 })
            }

            IconButton(onClick = { onShowSpecs(track) }) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = str.optSpecs,
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        HorizontalDivider(thickness = 1.dp, color = onda.border)

        when (activeTab) {
            0 -> {
                // Main Now Playing view (Artwork or live MP4 Video)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = OndaSpacing.PageMargin, vertical = OndaSpacing.Lg),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Artwork / MP4 Video + Audio spec badge
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(OndaSpacing.Md),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (track.isVideo && showVideo && player != null) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = androidx.compose.ui.graphics.Color.Black,
                                border = BorderStroke(1.dp, onda.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f),
                            ) {
                                AndroidView(
                                    factory = { ctx ->
                                        PlayerView(ctx).apply {
                                            useController = false
                                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                            this.player = player
                                        }
                                    },
                                    update = { view ->
                                        if (view.player !== player) view.player = player
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        } else {
                            OndaArtwork(
                                track = track,
                                loadArt = loadArt,
                                getCachedArt = getCachedArt,
                                cornerRadius = 6.dp,
                                modifier = Modifier
                                    .fillMaxWidth(0.84f)
                                    .aspectRatio(1f),
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = onda.cardSurface,
                                border = BorderStroke(1.dp, onda.border),
                            ) {
                                Text(
                                    text = if (track.isVideo) "${str.npVideoBadge} · ${track.compactSpec}" else track.detailedSpec,
                                    style = OndaMonoSmall,
                                    color = when {
                                        track.isLossless -> onda.hifiAccent
                                        track.isVideo -> cs.primary
                                        else -> cs.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                            if (track.isVideo) {
                                Surface(
                                    onClick = { showVideo = !showVideo },
                                    shape = CircleShape,
                                    color = cs.primary.copy(alpha = 0.12f),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (showVideo) Icons.Outlined.Image else Icons.Outlined.Videocam,
                                            contentDescription = null,
                                            tint = cs.primary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = if (showVideo) str.npShowArt else str.npShowVideo,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Track info + controls
                    Column(verticalArrangement = Arrangement.spacedBy(OndaSpacing.Md)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${track.artist} · ${track.album}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = cs.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { onToggleFavorite(track.id) }) {
                                Icon(
                                    imageVector = if (isFav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = if (isFav) "Quitar de favoritas" else "Guardar en favoritas",
                                    tint = if (isFav) onda.hifiAccent else cs.onSurfaceVariant,
                                )
                            }
                        }

                        // Seek slider
                        Column {
                            Slider(
                                value = sliderFraction,
                                onValueChange = {
                                    isSeeking = true
                                    seekFraction = it
                                },
                                onValueChangeFinished = {
                                    val target = (seekFraction * durationMs).toLong()
                                    isSeeking = false
                                    onSeek(target)
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = cs.primary,
                                    activeTrackColor = cs.primary,
                                    inactiveTrackColor = cs.surfaceContainerHigh,
                                ),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(formatDuration(displayPosMs), style = OndaMonoMedium, color = cs.onSurfaceVariant)
                                Text(formatDuration(durationMs), style = OndaMonoMedium, color = cs.onSurfaceVariant)
                            }
                        }

                        // Transport controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = onToggleShuffle) {
                                Icon(
                                    imageVector = Icons.Filled.Shuffle,
                                    contentDescription = "Aleatorio",
                                    tint = if (state.shuffleEnabled) cs.primary else cs.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
                                Icon(
                                    imageVector = Icons.Filled.SkipPrevious,
                                    contentDescription = "Anterior",
                                    tint = cs.onSurface,
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                            Surface(
                                onClick = onPlayPause,
                                shape = CircleShape,
                                color = cs.primary,
                                modifier = Modifier.size(64.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = if (state.isPlaying) "Pausar" else "Reproducir",
                                        tint = cs.onPrimary,
                                        modifier = Modifier.size(34.dp),
                                    )
                                }
                            }
                            IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                                Icon(
                                    imageVector = Icons.Filled.SkipNext,
                                    contentDescription = "Siguiente",
                                    tint = cs.onSurface,
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                            IconButton(onClick = onCycleRepeat) {
                                Icon(
                                    imageVector = if (state.repeatMode == RepeatMode.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                                    contentDescription = "Repetir",
                                    tint = if (state.repeatMode != RepeatMode.OFF) cs.primary else cs.onSurfaceVariant,
                                )
                            }
                        }

                        // Quick Studio action bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                onClick = {
                                    onDismiss()
                                    onOpenEq()
                                },
                                shape = CircleShape,
                                color = onda.cardSurface,
                                border = BorderStroke(1.dp, onda.border),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Outlined.Equalizer, null, tint = onda.hifiAccent, modifier = Modifier.size(16.dp))
                                    Text("EQ: ${state.eqState.preset.label}", style = MaterialTheme.typography.labelSmall, color = onda.hifiAccent)
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                IconButton(onClick = { onShareToCloud(track) }) {
                                    Icon(Icons.Outlined.CloudUpload, str.optShareCloud, tint = cs.primary)
                                }
                                IconButton(onClick = { onAddToPlaylist(track) }) {
                                    Icon(Icons.Outlined.PlaylistAdd, str.optAddPlaylist, tint = cs.onSurface)
                                }
                                IconButton(onClick = { activeTab = 1 }) {
                                    Icon(
                                        Icons.Outlined.Lyrics,
                                        str.npLyrics,
                                        tint = if (track.hasLyrics) cs.primary else cs.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                // Synchronized .lrc lyrics tab
                val lyrics = state.currentLyrics
                val activeIdx = LrcParser.activeLineIndex(lyrics, positionMs)
                val listState = rememberLazyListState()

                LaunchedEffect(activeIdx) {
                    if (activeIdx >= 0 && lyrics.isNotEmpty()) {
                        listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
                    }
                }

                if (lyrics.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(OndaSpacing.Xl),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lyrics,
                            contentDescription = null,
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(modifier = Modifier.height(OndaSpacing.Md))
                        Text(
                            text = str.npNoLyricsTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = cs.onSurface,
                        )
                        Spacer(modifier = Modifier.height(OndaSpacing.Sm))
                        Text(
                            text = str.npNoLyricsBody,
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(OndaSpacing.Lg))
                        OutlinedButton(
                            onClick = { onLinkLyrics(track) },
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, onda.border),
                        ) {
                            Text(str.npLinkLrc, style = MaterialTheme.typography.labelLarge, color = cs.primary)
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = OndaSpacing.PageMargin, vertical = OndaSpacing.Xl),
                            verticalArrangement = Arrangement.spacedBy(OndaSpacing.Md),
                        ) {
                            itemsIndexed(lyrics) { idx, line ->
                                val isActive = idx == activeIdx
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isActive) cs.primary.copy(alpha = 0.08f) else androidx.compose.ui.graphics.Color.Transparent)
                                        .clickable { onSeek(line.timeMs) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Md),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Text(
                                        text = formatDuration(line.timeMs),
                                        style = OndaMonoSmall,
                                        color = if (isActive) onda.hifiAccent else cs.onSurfaceVariant,
                                    )
                                    Text(
                                        text = line.text,
                                        style = if (isActive) {
                                            MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        } else {
                                            MaterialTheme.typography.bodyMedium
                                        },
                                        color = if (isActive) cs.primary else cs.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }

                        HorizontalDivider(thickness = 1.dp, color = onda.border)
                        // Mini transport strip while reading lyrics
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = OndaSpacing.PageMargin, vertical = OndaSpacing.Sm),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(formatDuration(positionMs), style = OndaMonoMedium, color = cs.onSurfaceVariant)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = onPrevious) { Icon(Icons.Filled.SkipPrevious, "Anterior") }
                                Surface(onClick = onPlayPause, shape = CircleShape, color = cs.primary, modifier = Modifier.size(44.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            if (state.isPlaying) "Pausar" else "Reproducir",
                                            tint = cs.onPrimary,
                                        )
                                    }
                                }
                                IconButton(onClick = onNext) { Icon(Icons.Filled.SkipNext, "Siguiente") }
                            }
                            Text(formatDuration(durationMs), style = OndaMonoMedium, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }

            2 -> {
                // Queue tab
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = OndaSpacing.PageMargin,
                        end = OndaSpacing.PageMargin,
                        top = OndaSpacing.Md,
                        bottom = OndaSpacing.Xl,
                    ),
                ) {
                    item {
                        Text(
                            text = "Cola de reproducción (${state.queue.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = cs.onSurface,
                            modifier = Modifier.padding(bottom = OndaSpacing.Sm),
                        )
                    }
                    itemsIndexed(state.queue) { idx, qTrack ->
                        val isCurrent = idx == state.currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isCurrent) cs.primary.copy(alpha = 0.08f) else androidx.compose.ui.graphics.Color.Transparent)
                                .clickable { onPlayQueueIndex(idx) }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = qTrack.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isCurrent) cs.primary else cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${qTrack.artist} · ${qTrack.compactSpec}",
                                    style = OndaMonoSmall,
                                    color = if (qTrack.isLossless) onda.hifiAccent else cs.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            if (state.queue.size > 1 && !isCurrent) {
                                IconButton(onClick = { onRemoveFromQueue(idx) }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Outlined.Close, "Quitar de la cola", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        if (idx < state.queue.lastIndex) {
                            HorizontalDivider(thickness = 1.dp, color = onda.border)
                        }
                    }
                }
            }
        }
    }
}
