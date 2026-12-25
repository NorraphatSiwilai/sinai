package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class SynapseAccents(
    val strongPathway: Color,
    val strongContainer: Color,
    val activeBridge: Color,
    val activeContainer: Color,
    val isolatedFact: Color,
    val isolatedContainer: Color,
    val aiSpark: Color,
    val aiContainer: Color,
    val canvasBackground: Color,
    val canvasGridDot: Color,
)

private val DarkAccents = SynapseAccents(
    strongPathway = SynapseAmber,
    strongContainer = SynapseAmberDim,
    activeBridge = DendriteTeal,
    activeContainer = DendriteTealDim,
    isolatedFact = FragileCoral,
    isolatedContainer = FragileCoralDim,
    aiSpark = GeminiPeriwinkle,
    aiContainer = GeminiPeriwinkleDim,
    canvasBackground = ObsidianBg,
    canvasGridDot = Color(0xFF232B3E),
)

private val LightAccents = SynapseAccents(
    strongPathway = AmberDeep,
    strongContainer = AmberLightContainer,
    activeBridge = TealDeep,
    activeContainer = TealLightContainer,
    isolatedFact = CoralDeep,
    isolatedContainer = CoralLightContainer,
    aiSpark = PeriwinkleDeep,
    aiContainer = PeriwinkleLightContainer,
    canvasBackground = ParchmentBg,
    canvasGridDot = Color(0xFFD8D1C4),
)

val LocalSynapseAccents = staticCompositionLocalOf { DarkAccents }

private val DarkColorScheme = darkColorScheme(
    primary = SynapseAmber,
    onPrimary = SynapseAmberInk,
    primaryContainer = SynapseAmberDim,
    onPrimaryContainer = SynapseAmber,
    secondary = DendriteTeal,
    onSecondary = DendriteTealInk,
    secondaryContainer = DendriteTealDim,
    onSecondaryContainer = DendriteTeal,
    tertiary = GeminiPeriwinkle,
    onTertiary = Color(0xFF0E1230),
    tertiaryContainer = GeminiPeriwinkleDim,
    onTertiaryContainer = GeminiPeriwinkle,
    error = FragileCoral,
    onError = Color(0xFF33090E),
    errorContainer = FragileCoralDim,
    onErrorContainer = FragileCoral,
    background = ObsidianBg,
    onBackground = AlabasterInk,
    surface = ObsidianSurface,
    onSurface = AlabasterInk,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = AlabasterMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = Color(0xFF2A3349),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
)

private val LightColorScheme = lightColorScheme(
    primary = AmberDeep,
    onPrimary = Color.White,
    primaryContainer = AmberLightContainer,
    onPrimaryContainer = Color(0xFF422300),
    secondary = TealDeep,
    onSecondary = Color.White,
    secondaryContainer = TealLightContainer,
    onSecondaryContainer = Color(0xFF002022),
    tertiary = PeriwinkleDeep,
    onTertiary = Color.White,
    tertiaryContainer = PeriwinkleLightContainer,
    onTertiaryContainer = Color(0xFF161D59),
    error = CoralDeep,
    onError = Color.White,
    errorContainer = CoralLightContainer,
    onErrorContainer = Color(0xFF41000C),
    background = ParchmentBg,
    onBackground = InkDark,
    surface = ParchmentSurface,
    onSurface = InkDark,
    surfaceVariant = ParchmentSurfaceHigh,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = ParchmentBg,
    surfaceContainer = ParchmentSurfaceHigh,
    surfaceContainerHigh = ParchmentSurfaceHighest,
    surfaceContainerHighest = Color(0xFFDAD3C6),
    outline = ParchmentOutline,
    outlineVariant = ParchmentOutlineVariant,
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun SynapseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val accents = if (darkTheme) DarkAccents else LightAccents

    CompositionLocalProvider(LocalSynapseAccents provides accents) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
