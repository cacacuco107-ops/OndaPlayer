package com.onda.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.onda.player.data.EqPreset
import com.onda.player.data.EqState
import com.onda.player.ui.components.OndaFilterChip
import com.onda.player.ui.theme.LocalOndaColors
import com.onda.player.ui.theme.OndaMonoMedium
import com.onda.player.ui.theme.OndaMonoSmall
import com.onda.player.ui.theme.OndaSpacing
import com.onda.player.ui.theme.ThemeMode

@Composable
fun EqualizerScreen(
    eqState: EqState,
    themeMode: ThemeMode,
    customFolderCount: Int,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onBandLevelChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit,
    onThemeModeSelect: (ThemeMode) -> Unit,
    onAddFolderClick: () -> Unit,
    onRescanClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val onda = LocalOndaColors.current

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
        // Heading + Master Switch
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Ecualizador",
                        style = MaterialTheme.typography.displaySmall,
                        color = cs.onSurface,
                    )
                    Text(
                        text = if (eqState.hardwareAttached) {
                            "Motor AudioFX activo · ${eqState.bands.size} bandas"
                        } else {
                            "Se activará al reproducir una pista"
                        },
                        style = OndaMonoSmall,
                        color = if (eqState.enabled && eqState.hardwareAttached) onda.hifiAccent else cs.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = eqState.enabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = cs.primary,
                        checkedThumbColor = cs.onPrimary,
                    ),
                )
            }
        }

        // Preset chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Sm)) {
                EqPreset.entries.forEach { preset ->
                    item {
                        OndaFilterChip(
                            label = preset.label,
                            selected = eqState.preset == preset,
                            onClick = { onSelectPreset(preset) },
                        )
                    }
                }
            }
        }

        // Frequency Bands Panel
        item {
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Bandas de frecuencia",
                            style = MaterialTheme.typography.titleMedium,
                            color = cs.onSurface,
                        )
                        Text(
                            text = eqState.preset.label,
                            style = OndaMonoSmall,
                            color = onda.hifiAccent,
                        )
                    }

                    eqState.bands.forEach { band ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = band.freqLabel,
                                    style = OndaMonoMedium,
                                    color = cs.onSurface,
                                )
                                Text(
                                    text = "${band.dbLabel} dB",
                                    style = OndaMonoMedium,
                                    color = if (band.levelMb > 0 && eqState.enabled) onda.hifiAccent else cs.onSurfaceVariant,
                                )
                            }
                            Slider(
                                value = band.levelMb.toFloat(),
                                onValueChange = { onBandLevelChange(band.index, it.toInt()) },
                                valueRange = band.minMb.toFloat()..band.maxMb.toFloat(),
                                enabled = eqState.enabled,
                                colors = SliderDefaults.colors(
                                    thumbColor = cs.primary,
                                    activeTrackColor = if (band.levelMb > 0) onda.hifiAccent else cs.primary,
                                    inactiveTrackColor = cs.surfaceContainerHigh,
                                ),
                                modifier = Modifier.height(30.dp),
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { onSelectPreset(EqPreset.FLAT) },
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, onda.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Dejar en plano (0.0 dB)", style = MaterialTheme.typography.labelSmall, color = cs.onSurface)
                    }
                }
            }
        }

        // Spatial & Bass Controls
        item {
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
                        text = "Refuerzo acústico",
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                    )
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Refuerzo de graves (Bass Boost)", style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                            Text("${eqState.bassBoostStrength}%", style = OndaMonoMedium, color = onda.hifiAccent)
                        }
                        Slider(
                            value = eqState.bassBoostStrength.toFloat(),
                            onValueChange = { onBassBoostChange(it.toInt()) },
                            valueRange = 0f..100f,
                            enabled = eqState.enabled,
                            colors = SliderDefaults.colors(
                                thumbColor = cs.primary,
                                activeTrackColor = onda.hifiAccent,
                                inactiveTrackColor = cs.surfaceContainerHigh,
                            ),
                        )
                    }

                    HorizontalDivider(thickness = 1.dp, color = onda.border)

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Amplitud estéreo (Virtualizador)", style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                            Text("${eqState.virtualizerStrength}%", style = OndaMonoMedium, color = cs.primary)
                        }
                        Slider(
                            value = eqState.virtualizerStrength.toFloat(),
                            onValueChange = { onVirtualizerChange(it.toInt()) },
                            valueRange = 0f..100f,
                            enabled = eqState.enabled,
                            colors = SliderDefaults.colors(
                                thumbColor = cs.primary,
                                activeTrackColor = cs.primary,
                                inactiveTrackColor = cs.surfaceContainerHigh,
                            ),
                        )
                    }
                }
            }
        }

        // Theme & Local Storage Settings
        item {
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
                        text = "Apariencia y biblioteca",
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(OndaSpacing.Sm),
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            OndaFilterChip(
                                label = mode.label,
                                selected = themeMode == mode,
                                onClick = { onThemeModeSelect(mode) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    HorizontalDivider(thickness = 1.dp, color = onda.border)

                    Text(
                        text = "100% local · Sin cuentas · Sin permisos de internet",
                        style = OndaMonoSmall,
                        color = cs.onSurfaceVariant,
                    )
                    Text(
                        text = if (customFolderCount == 0) {
                            "Escaneando almacenamiento multimedia estándar."
                        } else {
                            "$customFolderCount carpeta(s) personalizada(s) vinculada(s)."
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
                            Text("Agregar carpeta", style = MaterialTheme.typography.labelSmall, color = cs.onSurface)
                        }
                        OutlinedButton(
                            onClick = onRescanClick,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, onda.border),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Reescanear", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                        }
                    }
                }
            }
        }
    }
}
