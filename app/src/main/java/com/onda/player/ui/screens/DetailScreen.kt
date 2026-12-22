package com.onda.player.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.onda.player.data.DetailDestination
import com.onda.player.data.DetailType
import com.onda.player.data.Track
import com.onda.player.data.formatDurationWords
import com.onda.player.data.formatSize
import com.onda.player.ui.components.OndaArtwork
import com.onda.player.ui.components.OndaTrackRow
import com.onda.player.ui.theme.LocalOndaColors
import com.onda.player.ui.theme.OndaMonoSmall
import com.onda.player.ui.theme.OndaSpacing

@Composable
fun DetailScreen(
    destination: DetailDestination,
    tracks: List<Track>,
    currentTrackId: String?,
    loadArt: suspend (Track) -> Bitmap?,
    onBack: () -> Unit,
    onPlayTracks: (List<Track>, Int, Boolean) -> Unit,
    onTrackOptions: (Track) -> Unit,
    onDeletePlaylist: ((String) -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val onda = LocalOndaColors.current
    val totalDur = tracks.sumOf { it.durationMs }
    val totalSize = tracks.sumOf { it.sizeBytes }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.surface),
        contentPadding = PaddingValues(
            start = OndaSpacing.PageMargin,
            end = OndaSpacing.PageMargin,
            top = OndaSpacing.Md,
            bottom = 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(OndaSpacing.Lg),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Outlined.ArrowBack, contentDescription = "Volver", tint = cs.onSurface)
                    }
                    Text("Volver", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                }

                if (destination.type == DetailType.PLAYLIST && onDeletePlaylist != null) {
                    IconButton(onClick = { onDeletePlaylist(destination.id) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Eliminar playlist", tint = cs.error)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OndaArtwork(
                    track = tracks.firstOrNull(),
                    loadArt = loadArt,
                    cornerRadius = 4.dp,
                    modifier = Modifier.size(88.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = destination.title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = cs.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = destination.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    if (tracks.isNotEmpty()) {
                        Text(
                            text = "${formatDurationWords(totalDur)} · ${formatSize(totalSize)}",
                            style = OndaMonoSmall,
                            color = if (tracks.any { it.isLossless }) onda.hifiAccent else cs.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (tracks.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Md),
                ) {
                    Button(
                        onClick = { onPlayTracks(tracks, 0, false) },
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reproducir", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = { onPlayTracks(tracks, 0, true) },
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, onda.border),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                    ) {
                        Icon(Icons.Filled.Shuffle, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Aleatorio", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        item {
            if (tracks.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = onda.cardSurface,
                    border = BorderStroke(1.dp, onda.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Esta colección no tiene pistas todavía.",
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
                        tracks.forEachIndexed { idx, track ->
                            OndaTrackRow(
                                track = track,
                                isCurrent = currentTrackId == track.id,
                                onClick = { onPlayTracks(tracks, idx, false) },
                                onMoreClick = { onTrackOptions(track) },
                            )
                            if (idx < tracks.lastIndex) {
                                HorizontalDivider(thickness = 1.dp, color = onda.border)
                            }
                        }
                    }
                }
            }
        }
    }
}
