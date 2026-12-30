package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VerdeLightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldPrimaryContainer,
    onPrimaryContainer = EmeraldOnPrimaryContainer,
    secondary = MintSecondary,
    onSecondary = MintOnSecondary,
    secondaryContainer = MintSecondaryContainer,
    onSecondaryContainer = MintOnSecondaryContainer,
    tertiary = LimeTertiary,
    onTertiary = LimeOnTertiary,
    tertiaryContainer = LimeTertiaryContainer,
    onTertiaryContainer = LimeOnTertiaryContainer,
    background = FreshBackground,
    onBackground = FreshOnBackground,
    surface = FreshSurface,
    onSurface = FreshOnSurface,
    surfaceVariant = FreshSurfaceVariant,
    onSurfaceVariant = FreshOnSurfaceVariant,
    surfaceContainerLowest = FreshSurfaceContainerLowest,
    surfaceContainerLow = FreshSurfaceContainerLow,
    surfaceContainer = FreshSurfaceContainer,
    surfaceContainerHigh = FreshSurfaceContainerHigh,
    surfaceContainerHighest = FreshSurfaceContainerHighest,
    outline = FreshOutline,
    outlineVariant = FreshOutlineVariant,
    error = CoralAlert
)

private val VerdeDarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = DarkEmeraldOnPrimary,
    primaryContainer = DarkEmeraldPrimaryContainer,
    onPrimaryContainer = DarkEmeraldOnPrimaryContainer,
    secondary = DarkMintSecondary,
    onSecondary = DarkMintOnSecondary,
    secondaryContainer = DarkMintSecondaryContainer,
    onSecondaryContainer = DarkMintOnSecondaryContainer,
    tertiary = DarkLimeTertiary,
    onTertiary = DarkLimeOnTertiary,
    tertiaryContainer = DarkLimeTertiaryContainer,
    onTertiaryContainer = DarkLimeOnTertiaryContainer,
    background = DarkJadeBackground,
    onBackground = DarkJadeOnBackground,
    surface = DarkJadeSurface,
    onSurface = DarkJadeOnSurface,
    surfaceVariant = DarkJadeSurfaceVariant,
    onSurfaceVariant = DarkJadeOnSurfaceVariant,
    surfaceContainerLowest = DarkJadeSurfaceContainerLowest,
    surfaceContainerLow = DarkJadeSurfaceContainerLow,
    surfaceContainer = DarkJadeSurfaceContainer,
    surfaceContainerHigh = DarkJadeSurfaceContainerHigh,
    surfaceContainerHighest = DarkJadeSurfaceContainerHighest,
    outline = DarkJadeOutline,
    outlineVariant = DarkJadeOutlineVariant,
    error = CoralAlert
)

val VerdeShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun VerdeCleanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) VerdeDarkColorScheme else VerdeLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = VerdeTypography,
        shapes = VerdeShapes,
        content = content
    )
}
