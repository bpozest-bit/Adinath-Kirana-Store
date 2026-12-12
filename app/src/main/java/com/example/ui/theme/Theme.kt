package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = TerracottaPrimary,
    onPrimary = OnTerracottaPrimary,
    primaryContainer = MarigoldContainer,
    onPrimaryContainer = OnMarigoldContainer,
    secondary = EmeraldSecondary,
    onSecondary = OnEmeraldSecondary,
    secondaryContainer = MintContainer,
    onSecondaryContainer = OnMintContainer,
    tertiary = TurmericTertiary,
    onTertiary = OnTurmericTertiary,
    tertiaryContainer = SaffronSoftContainer,
    onTertiaryContainer = OnSaffronSoftContainer,
    error = UdhaarRed,
    onError = OnUdhaarRed,
    errorContainer = UdhaarContainer,
    onErrorContainer = OnUdhaarContainer,
    background = IvoryBackground,
    onBackground = OnInkDark,
    surface = WarmPaperSurface,
    onSurface = OnInkDark,
    surfaceVariant = SandSurfaceVariant,
    onSurfaceVariant = OnInkMuted,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant
)

private val DarkColors = darkColorScheme(
    primary = DarkSaffronPrimary,
    onPrimary = OnDarkSaffron,
    primaryContainer = DarkSaffronContainer,
    onPrimaryContainer = OnDarkSaffronContainer,
    secondary = DarkEmeraldSecondary,
    onSecondary = OnDarkEmerald,
    secondaryContainer = DarkEmeraldContainer,
    onSecondaryContainer = OnDarkEmeraldContainer,
    tertiary = DarkTurmericTertiary,
    onTertiary = OnDarkTurmeric,
    tertiaryContainer = DarkTurmericContainer,
    onTertiaryContainer = OnDarkTurmericContainer,
    error = DarkUdhaarRed,
    onError = OnDarkSaffron,
    errorContainer = DarkUdhaarContainer,
    onErrorContainer = OnDarkUdhaarContainer,
    background = ObsidianBackground,
    onBackground = OnCreamLight,
    surface = CharcoalSurface,
    onSurface = OnCreamLight,
    surfaceVariant = CharcoalSurfaceVariant,
    onSurfaceVariant = OnCreamMuted,
    outline = DarkOutline
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AdinathiKiranaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
