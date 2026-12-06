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

private val MultiCloneDarkColorScheme = darkColorScheme(
    primary = CyanElectric,
    onPrimary = Color(0xFF00242E),
    primaryContainer = CyanContainerDark,
    onPrimaryContainer = CyanContainerLight,
    secondary = MintAccent,
    onSecondary = Color(0xFF002921),
    secondaryContainer = MintContainerDark,
    onSecondaryContainer = MintContainerLight,
    tertiary = IndigoGlow,
    onTertiary = Color(0xFF0E1B54),
    tertiaryContainer = IndigoContainerDark,
    onTertiaryContainer = IndigoContainerLight,
    background = ObsidianBg,
    onBackground = Color(0xFFEBF2FA),
    surface = ObsidianSurface,
    onSurface = Color(0xFFEBF2FA),
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = Color(0xFF9FB0C7),
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceContainer,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = Color(0xFF283859),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
    error = ErrorDark,
    onError = Color(0xFF3E000C),
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFFDAD9),
)

private val MultiCloneLightColorScheme = lightColorScheme(
    primary = CyanDeep,
    onPrimary = Color.White,
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = Color(0xFF002029),
    secondary = MintDeep,
    onSecondary = Color.White,
    secondaryContainer = MintContainerLight,
    onSecondaryContainer = Color(0xFF00201A),
    tertiary = IndigoDeep,
    onTertiary = Color.White,
    tertiaryContainer = IndigoContainerLight,
    onTertiaryContainer = Color(0xFF0A174E),
    background = CloudBg,
    onBackground = Color(0xFF0F172A),
    surface = CloudSurface,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = CloudSurfaceVariant,
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerLowest = CloudSurface,
    surfaceContainerLow = CloudBg,
    surfaceContainer = CloudSurfaceContainer,
    surfaceContainerHigh = Color(0xFFE4ECF4),
    surfaceContainerHighest = Color(0xFFD9E4F0),
    outline = CloudOutline,
    outlineVariant = CloudOutlineVariant,
    error = ErrorLight,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = Color(0xFF410008),
)

val MultiCloneShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun MultiCloneTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) MultiCloneDarkColorScheme else MultiCloneLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MultiCloneTypography,
        shapes = MultiCloneShapes,
        content = content
    )
}
