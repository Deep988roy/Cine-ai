package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemePreference {
    DARK,
    LIGHT,
    SYSTEM
}

private val CinePulseDarkColorScheme = darkColorScheme(
    primary = CrimsonSpotlight,
    onPrimary = IvoryText,
    primaryContainer = CrimsonContainerDark,
    onPrimaryContainer = OnCrimsonContainerDark,
    secondary = WarmGold,
    onSecondary = ObsidianVoid,
    secondaryContainer = GoldContainerDark,
    onSecondaryContainer = OnGoldContainerDark,
    tertiary = AmberGlow,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = IvoryText,
    surface = SmokedSlate,
    onSurface = IvoryText,
    surfaceVariant = VelvetSurface,
    onSurfaceVariant = MutedSilver,
    surfaceContainerLow = SmokedSlate,
    surfaceContainer = VelvetSurface,
    surfaceContainerHigh = VelvetSurfaceHigh,
    outline = VelvetOutline,
    outlineVariant = VelvetOutlineVariant,
    error = ErrorRose,
    onError = ObsidianVoid,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnCrimsonContainerDark
)

private val CinePulseLightColorScheme = lightColorScheme(
    primary = DeepCrimson,
    onPrimary = Color.White,
    primaryContainer = CrimsonContainerLight,
    onPrimaryContainer = OnCrimsonContainerLight,
    secondary = BurnishedGold,
    onSecondary = Color.White,
    secondaryContainer = GoldContainerLight,
    onSecondaryContainer = OnGoldContainerLight,
    tertiary = WarmGold,
    onTertiary = CharcoalText,
    background = WarmAlabaster,
    onBackground = CharcoalText,
    surface = PorcelainSurface,
    onSurface = CharcoalText,
    surfaceVariant = SoftLinen,
    onSurfaceVariant = SlateSecondaryText,
    surfaceContainerLow = PorcelainSurface,
    surfaceContainer = SoftLinen,
    surfaceContainerHigh = SoftLinenHigh,
    outline = LightOutline,
    outlineVariant = SoftLinenHigh,
    error = DeepCrimson,
    onError = Color.White,
    errorContainer = CrimsonContainerLight,
    onErrorContainer = OnCrimsonContainerLight
)

val CinePulseShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CinePulseTheme(
    themePreference: ThemePreference = ThemePreference.DARK,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themePreference) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDarkTheme) CinePulseDarkColorScheme else CinePulseLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CinePulseTypography,
        shapes = CinePulseShapes,
        content = content
    )
}
