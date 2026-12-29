package com.onda.player.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.onda.player.data.formatSize
import com.onda.player.ui.OndaUiState
import com.onda.player.ui.components.OndaFilterChip
import com.onda.player.ui.theme.AppLanguage
import com.onda.player.ui.theme.LocalOndaColors
import com.onda.player.ui.theme.LocalOndaStrings
import com.onda.player.ui.theme.OndaMonoMedium
import com.onda.player.ui.theme.OndaMonoSmall
import com.onda.player.ui.theme.OndaSpacing
import com.onda.player.ui.theme.ThemeMode
import java.text.DateFormat
import java.util.Date

@Composable
fun SettingsScreen(
    state: OndaUiState,
    onLanguageSelect: (AppLanguage) -> Unit,
    onThemeModeSelect: (ThemeMode) -> Unit,
    onExportBackupClick: () -> Unit,
    onImportBackupClick: () -> Unit,
    onCopyLibraryToCloudClick: () -> Unit,
    onAddFolderClick: () -> Unit,
    onPickMediaClick: () -> Unit,
    onRescanClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val onda = LocalOndaColors.current
    val str = LocalOndaStrings.current

    val lastBackupLabel = remember(state.lastBackupMs, str) {
        if (state.lastBackupMs <= 0L) {
            str.cloudNeverBackup
        } else {
            val formatted = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                .format(Date(state.lastBackupMs))
            str.cloudLastBackup(formatted)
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
            bottom = 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(OndaSpacing.Section),
    ) {
        // Heading
        item {
            Column(verticalArrangement = Arrangement.spacedBy(OndaSpacing.Xs)) {
                Text(
                    text = str.settingsTitle,
                    style = MaterialTheme.typography.displaySmall,
                    color = cs.onSurface,
                )
                Text(
                    text = str.settingsSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        // Language Section
        item {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = onda.cardSurface,
                border = BorderStroke(1.dp, onda.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(OndaSpacing.Lg),
                    verticalArrangement = Arrangement.spacedBy(OndaSpacing.Md),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Sm),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Language,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = str.secLanguage,
                            style = MaterialTheme.typography.titleMedium,
                            color = cs.onSurface,
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Sm)) {
                        AppLanguage.entries.forEach { lang ->
                            item {
                                OndaFilterChip(
                                    label = lang.nativeName,
                                    selected = state.language == lang,
                                    onClick = { onLanguageSelect(lang) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Theme / Appearance Section
        item {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = onda.cardSurface,
                border = BorderStroke(1.dp, onda.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(OndaSpacing.Lg),
                    verticalArrangement = Arrangement.spacedBy(OndaSpacing.Md),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Sm),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Palette,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = str.secTheme,
                            style = MaterialTheme.typography.titleMedium,
                            color = cs.onSurface,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Sm),
                    ) {
                        listOf(
                            ThemeMode.SYSTEM to str.themeSystem,
                            ThemeMode.LIGHT to str.themeLight,
                            ThemeMode.DARK to str.themeDark,
                        ).forEach { (mode, label) ->
                            OndaFilterChip(
                                label = label,
                                selected = state.themeMode == mode,
                                onClick = { onThemeModeSelect(mode) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        // Cloud Backup & Library Copy Section
        item {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = onda.cardSurface,
                border = BorderStroke(1.dp, onda.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(OndaSpacing.Lg),
                    verticalArrangement = Arrangement.spacedBy(OndaSpacing.Md),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Sm),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudUpload,
                                contentDescription = null,
                                tint = onda.hifiAccent,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = str.secCloudBackup,
                                style = MaterialTheme.typography.titleMedium,
                                color = cs.onSurface,
                            )
                        }
                        Text(
                            text = "${state.tracks.size} · ${formatSize(state.totalSizeBytes)}",
                            style = OndaMonoSmall,
                            color = onda.hifiAccent,
                        )
                    }

                    Text(
                        text = str.cloudDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )

                    Text(
                        text = lastBackupLabel,
                        style = OndaMonoMedium,
                        color = cs.onSurfaceVariant,
                    )

                    if (state.isBackingUp) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = cs.primary,
                                trackColor = cs.surfaceContainerHigh,
                            )
                            state.backupProgressText?.let { progress ->
                                Text(
                                    text = progress,
                                    style = OndaMonoSmall,
                                    color = cs.primary,
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onCopyLibraryToCloudClick,
                        enabled = !state.isBackingUp && state.tracks.isNotEmpty(),
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = cs.primary,
                            contentColor = cs.onPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(str.cloudCopySongsBtn, style = MaterialTheme.typography.labelLarge)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Sm),
                    ) {
                        OutlinedButton(
                            onClick = onExportBackupClick,
                            enabled = !state.isBackingUp,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, onda.border),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp),
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(str.cloudExportBtn, style = MaterialTheme.typography.labelSmall, color = cs.onSurface)
                        }
                        OutlinedButton(
                            onClick = onImportBackupClick,
                            enabled = !state.isBackingUp,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, onda.border),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp),
                        ) {
                            Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(str.cloudRestoreBtn, style = MaterialTheme.typography.labelSmall, color = cs.primary)
                        }
                    }
                }
            }
        }

        // Local Library Section
        item {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = onda.cardSurface,
                border = BorderStroke(1.dp, onda.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(OndaSpacing.Lg),
                    verticalArrangement = Arrangement.spacedBy(OndaSpacing.Md),
                ) {
                    Text(
                        text = str.secLibrary,
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                    )
                    Text(
                        text = if (state.customFolderCount == 0) {
                            str.defaultStorageInfo
                        } else {
                            str.customFoldersInfo(state.customFolderCount)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Sm),
                    ) {
                        OutlinedButton(
                            onClick = onAddFolderClick,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, onda.border),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(str.addFolder, style = MaterialTheme.typography.labelSmall, color = cs.onSurface)
                        }
                        OutlinedButton(
                            onClick = onPickMediaClick,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, onda.border),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(str.pickMediaBtn, style = MaterialTheme.typography.labelSmall, color = cs.onSurface)
                        }
                    }
                    OutlinedButton(
                        onClick = onRescanClick,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, onda.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(str.rescanBtn, style = MaterialTheme.typography.labelSmall, color = cs.primary)
                    }
                }
            }
        }

        // About Onda Card
        item {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = onda.cardSurface,
                border = BorderStroke(1.dp, onda.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(OndaSpacing.Lg),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(str.secAbout, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = onda.border)
                    Text(str.aboutBadge, style = OndaMonoSmall, color = onda.hifiAccent)
                    Text(
                        text = "${state.tracks.size} · ${state.videoCount} VIDEO · ${state.losslessCount} FLAC/WAV · ${state.lyricsCount} LRC",
                        style = OndaMonoSmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
