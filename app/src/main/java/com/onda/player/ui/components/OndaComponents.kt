package com.onda.player.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.onda.player.data.EqPreset
import com.onda.player.data.Playlist
import com.onda.player.data.Track
import com.onda.player.data.formatDuration
import com.onda.player.data.formatSize
import com.onda.player.ui.OndaTab
import com.onda.player.ui.PlaybackProgress
import kotlinx.coroutines.flow.StateFlow
import com.onda.player.ui.theme.LocalOndaColors
import com.onda.player.ui.theme.LocalOndaStrings
import com.onda.player.ui.theme.OndaMonoMedium
import com.onda.player.ui.theme.OndaMonoSmall
import com.onda.player.ui.theme.OndaSpacing
import com.onda.player.ui.theme.ThemeMode
import kotlin.math.abs

@Composable
fun OndaTopBar(
    eqPreset: EqPreset,
    eqEnabled: Boolean,
    themeMode: ThemeMode,
    isScanning: Boolean,
    onEqChipClick: () -> Unit,
    onThemeToggle: () -> Unit,
    onScanClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val onda = LocalOndaColors.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(cs.surface)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = OndaSpacing.PageMargin, vertical = OndaSpacing.Md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Sm),
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(cs.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = cs.onPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = "Onda",
                    style = MaterialTheme.typography.headlineMedium,
                    color = cs.onSurface,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Sm),
            ) {
                // EQ pill chip matching HTML header
                Surface(
                    onClick = onEqChipClick,
                    shape = CircleShape,
                    color = onda.cardSurface,
                    border = BorderStroke(1.dp, onda.border),
                ) {
                    Row(
                        modifier = Modifier
                            .height(36.dp)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Equalizer,
                            contentDescription = null,
                            tint = if (eqEnabled) onda.hifiAccent else cs.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = if (eqEnabled) "EQ: ${eqPreset.label}" else "EQ: Off",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (eqEnabled) onda.hifiAccent else cs.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }

                // Theme toggle button (System / Light / Dark)
                val themeIcon = when (themeMode) {
                    ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
                    ThemeMode.LIGHT -> Icons.Outlined.LightMode
                    ThemeMode.DARK -> Icons.Outlined.DarkMode
                }
                Surface(
                    onClick = onThemeToggle,
                    shape = CircleShape,
                    color = onda.cardSurface,
                    border = BorderStroke(1.dp, onda.border),
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = themeIcon,
                            contentDescription = "Cambiar tema (${themeMode.label})",
                            tint = cs.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // Rescan local library button
                Surface(
                    onClick = onScanClick,
                    shape = CircleShape,
                    color = onda.cardSurface,
                    border = BorderStroke(1.dp, onda.border),
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = cs.primary,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Sync,
                                contentDescription = "Escanear carpetas locales",
                                tint = cs.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = onda.border)
    }
}

@Composable
fun OndaFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val onda = LocalOndaColors.current
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) cs.primary else onda.cardSurface,
        border = if (selected) null else BorderStroke(1.dp, onda.border),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .height(36.dp)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) cs.onPrimary else cs.onSurface,
                maxLines = 1,
            )
        }
    }
}

private val OndaArtworkPalette = listOf(
    Color(0xFF0037B0),
    Color(0xFF1D4ED8),
    Color(0xFF19325C),
    Color(0xFF904D00),
    Color(0xFF2D3133),
    Color(0xFF3E4C6D),
)
private val OndaArtworkHeights = floatArrayOf(0.28f, 0.52f, 0.72f, 0.44f, 0.24f)
private val OndaArtworkLosslessAccent = Color(0xFFFE932C)
private val OndaArtworkDefaultAccent = Color(0xFFCAD3FF)
private val OndaArtworkBarColor = Color.White.copy(alpha = 0.85f)

@Composable
fun OndaArtwork(
    track: Track?,
    loadArt: suspend (Track) -> Bitmap?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 4.dp,
    getCachedArt: ((Track) -> Bitmap?)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val onda = LocalOndaColors.current
    val initialBmp = remember(track?.id, track?.albumId) {
        if (track != null && getCachedArt != null) getCachedArt(track) else null
    }
    val bitmap by produceState<Bitmap?>(initialValue = initialBmp, key1 = track?.id, key2 = track?.albumId) {
        if (value == null && track != null) {
            value = loadArt(track)
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(cs.surfaceContainer)
            .border(1.dp, onda.border, RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = track?.album ?: "Carátula",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // Minimal Studio Cobalt geometric placeholder artwork (zero allocations during draw)
            val seed = remember(track?.album) { abs((track?.album ?: "Onda").hashCode()) }
            val bg = OndaArtworkPalette[seed % OndaArtworkPalette.size]
            val accent = if (track?.isLossless == true) OndaArtworkLosslessAccent else OndaArtworkDefaultAccent
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(color = bg)
                val barCount = 5
                val barW = size.width * 0.075f
                val gap = size.width * 0.05f
                val totalW = barCount * barW + (barCount - 1) * gap
                val startX = (size.width - totalW) / 2f
                for (i in 0 until barCount) {
                    val shifted = OndaArtworkHeights[(i + seed) % OndaArtworkHeights.size]
                    val h = size.height * shifted * 0.75f
                    drawRoundRect(
                        color = if (i == 2) accent else OndaArtworkBarColor,
                        topLeft = Offset(startX + i * (barW + gap), (size.height - h) / 2f),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(2f, 2f),
                    )
                }
            }
        }
    }
}

@Composable
fun OndaTrackRow(
    track: Track,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val onda = LocalOndaColors.current
    val subtitle = remember(track.id, track.artist, track.durationMs, track.hasLyrics) {
        val lyricsSuffix = if (track.hasLyrics) " · Letra (.lrc)" else ""
        "${track.artist} · ${formatDuration(track.durationMs)}$lyricsSuffix"
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(if (isCurrent) cs.primary.copy(alpha = 0.08f) else Color.Transparent)
            .padding(end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        if (isCurrent) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(34.dp)
                    .background(cs.primary, RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp)),
            )
            Spacer(modifier = Modifier.width(9.dp))
        } else {
            Spacer(modifier = Modifier.width(OndaSpacing.Md))
        }

        if (track.isVideo) {
            Icon(
                imageVector = Icons.Outlined.Videocam,
                contentDescription = "MP4",
                tint = cs.primary,
                modifier = Modifier
                    .size(18.dp)
                    .padding(end = 2.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isCurrent) cs.primary else cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = track.compactSpec,
                style = OndaMonoSmall,
                color = when {
                    track.isLossless -> onda.hifiAccent
                    track.isVideo -> cs.primary
                    else -> cs.onSurfaceVariant
                },
            )
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "Más opciones para ${track.title}",
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun MiniProgressBar(progressFlow: StateFlow<PlaybackProgress>) {
    val cs = MaterialTheme.colorScheme
    val progress by progressFlow.collectAsState()
    val fraction = if (progress.durationMs > 0L) {
        (progress.positionMs.toFloat() / progress.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val trackBg = cs.surfaceContainerHigh
    val fill = cs.primary

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.dp),
    ) {
        drawRect(color = trackBg)
        if (fraction > 0f) {
            drawRect(color = fill, size = Size(size.width * fraction, size.height))
        }
    }
}

@Composable
fun OndaBottomDock(
    currentTrack: Track?,
    isPlaying: Boolean,
    progressFlow: StateFlow<PlaybackProgress>,
    selectedTab: OndaTab,
    loadArt: suspend (Track) -> Bitmap?,
    getCachedArt: ((Track) -> Bitmap?)? = null,
    onTabSelected: (OndaTab) -> Unit,
    onMiniPlayerClick: () -> Unit,
    onLyricsClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val onda = LocalOndaColors.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(cs.surfaceContainerLowest)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(thickness = 1.dp, color = onda.border)

        if (currentTrack != null) {
            // Isolated Canvas progress bar — zero layout passes and zero dock recomposition
            MiniProgressBar(progressFlow = progressFlow)

            // Mini-player row matching HTML design
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onMiniPlayerClick)
                    .padding(horizontal = OndaSpacing.PageMargin, vertical = OndaSpacing.Sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Md),
                ) {
                    OndaArtwork(
                        track = currentTrack,
                        loadArt = loadArt,
                        getCachedArt = getCachedArt,
                        modifier = Modifier.size(42.dp),
                        cornerRadius = 4.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentTrack.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${currentTrack.artist} · ${currentTrack.compactSpec}",
                            style = OndaMonoMedium,
                            color = if (currentTrack.isLossless) onda.hifiAccent else cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = onLyricsClick,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lyrics,
                            contentDescription = "Abrir letras sincronizadas",
                            tint = if (currentTrack.hasLyrics) cs.primary else cs.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Surface(
                        onClick = onPlayPauseClick,
                        shape = CircleShape,
                        color = cs.primary,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pausar" else "Reproducir",
                                tint = cs.onPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = onda.border)
        }

        // 4-tab bottom navigation with crisp pill indicator
        val str = LocalOndaStrings.current
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .padding(horizontal = OndaSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BottomNavItem(
                label = str.tabLibrary,
                selected = selectedTab == OndaTab.LIBRARY,
                activeIcon = Icons.Filled.LibraryMusic,
                inactiveIcon = Icons.Outlined.LibraryMusic,
                onClick = { onTabSelected(OndaTab.LIBRARY) },
                modifier = Modifier.weight(1f),
            )
            BottomNavItem(
                label = str.tabSearch,
                selected = selectedTab == OndaTab.SEARCH,
                activeIcon = Icons.Filled.Search,
                inactiveIcon = Icons.Outlined.Search,
                onClick = { onTabSelected(OndaTab.SEARCH) },
                modifier = Modifier.weight(1f),
            )
            BottomNavItem(
                label = str.tabEq,
                selected = selectedTab == OndaTab.EQUALIZER,
                activeIcon = Icons.Filled.Tune,
                inactiveIcon = Icons.Outlined.Tune,
                onClick = { onTabSelected(OndaTab.EQUALIZER) },
                modifier = Modifier.weight(1f),
            )
            BottomNavItem(
                label = str.tabSettings,
                selected = selectedTab == OndaTab.SETTINGS,
                activeIcon = Icons.Filled.Settings,
                inactiveIcon = Icons.Outlined.Settings,
                onClick = { onTabSelected(OndaTab.SETTINGS) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun BottomNavItem(
    label: String,
    selected: Boolean,
    activeIcon: ImageVector,
    inactiveIcon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val tint = if (selected) cs.primary else cs.onSurfaceVariant
    Column(
        modifier = modifier
            .height(58.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(if (selected) cs.primary.copy(alpha = 0.14f) else Color.Transparent)
                .padding(horizontal = 14.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (selected) activeIcon else inactiveIcon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackOptionsSheet(
    track: Track,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleFavorite: () -> Unit,
    onLinkLyrics: () -> Unit,
    onShareToCloud: () -> Unit,
    onShowDetails: () -> Unit,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onDeleteTrack: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val onda = LocalOndaColors.current
    val str = LocalOndaStrings.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = onda.cardSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = OndaSpacing.PageMargin, vertical = OndaSpacing.Sm),
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${track.artist} · ${track.compactSpec}",
                    style = OndaMonoSmall,
                    color = when {
                        track.isLossless -> onda.hifiAccent
                        track.isVideo -> cs.primary
                        else -> cs.onSurfaceVariant
                    },
                )
            }
            HorizontalDivider(color = onda.border, modifier = Modifier.padding(vertical = 4.dp))

            SheetActionRow(Icons.Outlined.SkipNext, str.optPlayNext) {
                onPlayNext(); onDismiss()
            }
            SheetActionRow(Icons.Outlined.QueueMusic, str.optAddQueue) {
                onAddToQueue(); onDismiss()
            }
            SheetActionRow(Icons.Outlined.PlaylistAdd, str.optAddPlaylist) {
                onAddToPlaylist(); onDismiss()
            }
            if (onRemoveFromPlaylist != null) {
                SheetActionRow(Icons.Outlined.RemoveCircleOutline, str.optRemoveFromPlaylist) {
                    onRemoveFromPlaylist(); onDismiss()
                }
            }
            SheetActionRow(
                icon = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                label = if (isFavorite) str.optFavRemove else str.optFavAdd,
                tint = if (isFavorite) onda.hifiAccent else cs.onSurface,
            ) {
                onToggleFavorite(); onDismiss()
            }
            SheetActionRow(Icons.Outlined.Lyrics, str.optLinkLrc) {
                onLinkLyrics(); onDismiss()
            }
            SheetActionRow(Icons.Outlined.CloudUpload, str.optShareCloud, tint = cs.primary) {
                onShareToCloud(); onDismiss()
            }
            SheetActionRow(Icons.Outlined.Info, str.optSpecs) {
                onShowDetails(); onDismiss()
            }
            HorizontalDivider(color = onda.border, modifier = Modifier.padding(vertical = 4.dp))
            SheetActionRow(
                icon = Icons.Outlined.DeleteOutline,
                label = str.optDelete,
                tint = cs.error,
                labelColor = cs.error,
            ) {
                onDeleteTrack(); onDismiss()
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    tint: Color? = null,
    labelColor: Color? = null,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = OndaSpacing.PageMargin, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Md),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint ?: cs.onSurface,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = labelColor ?: cs.onSurface,
        )
    }
}

@Composable
fun ConfirmDeleteTrackDialog(
    track: Track,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val str = LocalOndaStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(str.deleteTitle, style = MaterialTheme.typography.headlineMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = str.deleteConfirm(track.title),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurface,
                )
                Text(
                    text = str.deleteWarning,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(str.delete, color = cs.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(str.cancel)
            }
        },
    )
}

@Composable
fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva playlist", style = MaterialTheme.typography.headlineMedium) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nombre de la lista") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onCreate(name.trim()) },
                enabled = name.isNotBlank(),
            ) { Text("Crear") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

@Composable
fun AddToPlaylistDialog(
    playlists: List<Playlist>,
    track: Track,
    onDismiss: () -> Unit,
    onSelectPlaylist: (String) -> Unit,
    onCreateNew: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir a playlist", style = MaterialTheme.typography.headlineMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (playlists.isEmpty()) {
                    Text(
                        text = "Aún no tienes playlists creadas.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                } else {
                    playlists.forEach { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { onSelectPlaylist(pl.id) }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(pl.name, style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                            Text("${pl.trackIds.size} pistas", style = OndaMonoSmall, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onCreateNew) { Text("Crear nueva") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        },
    )
}

@Composable
fun TrackSpecsDialog(
    track: Track,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val onda = LocalOndaColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Especificaciones técnicas", style = MaterialTheme.typography.headlineMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SpecRow("Título", track.title)
                SpecRow("Artista", track.artist)
                SpecRow("Álbum", track.album)
                SpecRow("Formato", track.compactSpec, valueColor = if (track.isLossless) onda.hifiAccent else cs.onSurface)
                SpecRow("Frecuencia", "${track.sampleRateHz} Hz")
                SpecRow("Bitrate", if (track.bitrateKbps > 0) "${track.bitrateKbps} kbps" else "Variable")
                SpecRow("Canales", if (track.channels == 1) "Mono" else "Estéreo (${track.channels})")
                SpecRow("Duración", formatDuration(track.durationMs))
                SpecRow("Tamaño", formatSize(track.sizeBytes))
                SpecRow("Letra .lrc", if (track.hasLyrics) "Vinculada" else "Sin archivo")
                SpecRow("Carpeta", track.folderPath)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        },
    )
}

@Composable
private fun SpecRow(label: String, value: String, valueColor: Color? = null) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
            modifier = Modifier.width(86.dp),
        )
        Text(
            text = value,
            style = OndaMonoSmall,
            color = valueColor ?: cs.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}
