package com.onda.player.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Light palette — Onda Studio Cobalt Hi-Fi
val LightPrimary = Color(0xFF0037B0)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFF1D4ED8)
val LightOnPrimaryContainer = Color(0xFFCAD3FF)
val LightSecondary = Color(0xFF904D00)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFFE932C)
val LightOnSecondaryContainer = Color(0xFF663500)
val LightTertiary = Color(0xFF7F2500)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFA73400)
val LightOnTertiaryContainer = Color(0xFFFFC9B7)
val LightError = Color(0xFFBA1A1A)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFFFDAD6)
val LightOnErrorContainer = Color(0xFF93000A)
val LightBackground = Color(0xFFF7F9FC)
val LightOnBackground = Color(0xFF191C1E)
val LightSurface = Color(0xFFF7F9FC)
val LightSurfaceDim = Color(0xFFD8DADD)
val LightSurfaceBright = Color(0xFFF7F9FC)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFF2F4F7)
val LightSurfaceContainer = Color(0xFFECEEF1)
val LightSurfaceContainerHigh = Color(0xFFE6E8EB)
val LightSurfaceContainerHighest = Color(0xFFE0E3E6)
val LightOnSurface = Color(0xFF191C1E)
val LightSurfaceVariant = Color(0xFFE0E1F4)
val LightOnSurfaceVariant = Color(0xFF434655)
val LightOutline = Color(0xFF747686)
val LightOutlineVariant = Color(0xFFC4C5D7)
val LightInverseSurface = Color(0xFF2D3133)
val LightInverseOnSurface = Color(0xFFEFF1F4)
val LightInversePrimary = Color(0xFFB7C4FF)

// Dark palette — Onda Studio Cobalt Hi-Fi
val DarkPrimary = Color(0xFFB7C4FF)
val DarkOnPrimary = Color(0xFF002682)
val DarkPrimaryContainer = Color(0xFF1D4ED8)
val DarkOnPrimaryContainer = Color(0xFFCAD3FF)
val DarkSecondary = Color(0xFFFFB77D)
val DarkOnSecondary = Color(0xFF4D2600)
val DarkSecondaryContainer = Color(0xFFD97707)
val DarkOnSecondaryContainer = Color(0xFF3C1C00)
val DarkTertiary = Color(0xFFFFB59C)
val DarkOnTertiary = Color(0xFF5C1900)
val DarkTertiaryContainer = Color(0xFFA73400)
val DarkOnTertiaryContainer = Color(0xFFFFC9B7)
val DarkError = Color(0xFFFFB4AB)
val DarkOnError = Color(0xFF690005)
val DarkErrorContainer = Color(0xFF93000A)
val DarkOnErrorContainer = Color(0xFFFFDAD6)
val DarkBackground = Color(0xFF101416)
val DarkOnBackground = Color(0xFFE0E3E6)
val DarkSurface = Color(0xFF101416)
val DarkSurfaceDim = Color(0xFF101416)
val DarkSurfaceBright = Color(0xFF363A3C)
val DarkSurfaceContainerLowest = Color(0xFF0B0F11)
val DarkSurfaceContainerLow = Color(0xFF191C1E)
val DarkSurfaceContainer = Color(0xFF1D2022)
val DarkSurfaceContainerHigh = Color(0xFF272A2D)
val DarkSurfaceContainerHighest = Color(0xFF323538)
val DarkOnSurface = Color(0xFFE0E3E6)
val DarkSurfaceVariant = Color(0xFF434655)
val DarkOnSurfaceVariant = Color(0xFFC4C5D7)
val DarkOutline = Color(0xFF8E90A0)
val DarkOutlineVariant = Color(0xFF434655)
val DarkInverseSurface = Color(0xFFE0E3E6)
val DarkInverseOnSurface = Color(0xFF2D3133)
val DarkInversePrimary = Color(0xFF2151DA)

val OndaLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    surfaceDim = LightSurfaceDim,
    surfaceBright = LightSurfaceBright,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    inverseSurface = LightInverseSurface,
    inverseOnSurface = LightInverseOnSurface,
    inversePrimary = LightInversePrimary,
)

val OndaDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    surfaceDim = DarkSurfaceDim,
    surfaceBright = DarkSurfaceBright,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    inverseSurface = DarkInverseSurface,
    inverseOnSurface = DarkInverseOnSurface,
    inversePrimary = DarkInversePrimary,
)

@Immutable
data class OndaSemanticColors(
    val hifiAccent: Color,
    val hifiAccentContainer: Color,
    val border: Color,
    val cardSurface: Color,
    val subtleSurface: Color,
)

val LightOndaSemanticColors = OndaSemanticColors(
    hifiAccent = LightSecondary,
    hifiAccentContainer = LightSecondaryContainer.copy(alpha = 0.16f),
    border = LightOutlineVariant,
    cardSurface = LightSurfaceContainerLowest,
    subtleSurface = LightSurfaceContainerLow,
)

val DarkOndaSemanticColors = OndaSemanticColors(
    hifiAccent = DarkSecondary,
    hifiAccentContainer = DarkSecondaryContainer.copy(alpha = 0.22f),
    border = DarkOutlineVariant,
    cardSurface = DarkSurfaceContainerLow,
    subtleSurface = DarkSurfaceContainer,
)
