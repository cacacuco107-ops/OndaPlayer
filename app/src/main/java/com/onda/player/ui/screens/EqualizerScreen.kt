package com.onda.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.onda.player.data.EqBandUi
import com.onda.player.data.EqPreset
import com.onda.player.data.EqState
import com.onda.player.ui.components.OndaFilterChip
import com.onda.player.ui.theme.LocalOndaColors
import com.onda.player.ui.theme.LocalOndaStrings
import com.onda.player.ui.theme.OndaMonoMedium
import com.onda.player.ui.theme.OndaMonoSmall
import com.onda.player.ui.theme.OndaSpacing

@Composable
fun EqualizerScreen(
    eqState: EqState,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onBandLevelChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val onda = LocalOndaColors.current
    val str = LocalOndaStrings.current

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
        // Heading + Master Switch
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = str.eqTitle,
                        style = MaterialTheme.typography.displaySmall,
                        color = cs.onSurface,
                    )
                    Text(
                        text = if (eqState.hardwareAttached) {
                            str.eqActive(eqState.bands.size)
                        } else {
                            str.eqIdle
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

        // Live Studio EQ Response Curve Graph
        item {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = onda.cardSurface,
                border = BorderStroke(1.dp, onda.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(OndaSpacing.Lg),
                    verticalArrangement = Arrangement.spacedBy(OndaSpacing.Sm),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(str.eqResponseCurve, style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                        Text(eqState.preset.label, style = OndaMonoSmall, color = onda.hifiAccent)
                    }
                    EqCurveCanvas(
                        bands = eqState.bands,
                        enabled = eqState.enabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        eqState.bands.forEach { b ->
                            Text(b.freqLabel, style = OndaMonoSmall, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Frequency Bands Panel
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
                        text = str.eqBands,
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                    )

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
                        Text(str.eqResetFlat, style = MaterialTheme.typography.labelSmall, color = cs.onSurface)
                    }
                }
            }
        }

        // Spatial & Bass Controls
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
                        text = str.eqAcousticBoost,
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                    )
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(str.eqBassBoost, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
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
                            Text(str.eqVirtualizer, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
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
    }
}

@Composable
private fun EqCurveCanvas(
    bands: List<EqBandUi>,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val onda = LocalOndaColors.current
    val gridColor = onda.border.copy(alpha = 0.5f)
    val lineColor = if (enabled) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.45f)
    val dotAccent = if (enabled) onda.hifiAccent else cs.onSurfaceVariant.copy(alpha = 0.5f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val midY = h / 2f
        val padY = 12.dp.toPx()
        val usableHalf = midY - padY

        // Horizontal studio reference lines (+dB, 0dB, -dB)
        drawLine(gridColor, Offset(0f, padY), Offset(w, padY), 1.dp.toPx())
        drawLine(gridColor, Offset(0f, midY), Offset(w, midY), 1.2.dp.toPx())
        drawLine(gridColor, Offset(0f, h - padY), Offset(w, h - padY), 1.dp.toPx())

        if (bands.isEmpty()) return@Canvas

        val pts = bands.mapIndexed { idx, band ->
            val x = if (bands.size == 1) w / 2f else (idx.toFloat() / (bands.size - 1)) * w
            val range = (band.maxMb - band.minMb).coerceAtLeast(1).toFloat()
            val normalized = ((band.levelMb - band.minMb) / range).coerceIn(0f, 1f)
            val y = if (enabled) {
                (midY + usableHalf) - normalized * (usableHalf * 2f)
            } else {
                midY
            }
            Offset(x, y)
        }

        val curvePath = Path().apply {
            moveTo(pts.first().x, pts.first().y)
            for (i in 0 until pts.lastIndex) {
                val p0 = pts[i]
                val p1 = pts[i + 1]
                val cx = (p0.x + p1.x) / 2f
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(curvePath)
            lineTo(w, midY)
            lineTo(0f, midY)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.24f), lineColor.copy(alpha = 0.02f)),
            ),
        )
        drawPath(
            path = curvePath,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
        )

        pts.forEachIndexed { idx, p ->
            val color = if (bands[idx].levelMb > 0 && enabled) dotAccent else lineColor
            drawCircle(color = onda.cardSurface, radius = 6.dp.toPx(), center = p)
            drawCircle(color = color, radius = 4.dp.toPx(), center = p)
        }
    }
}
