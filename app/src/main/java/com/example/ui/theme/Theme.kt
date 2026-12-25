package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val OddsLabDarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldOnContainer,
    secondary = AmberSecondary,
    onSecondary = AmberOnSecondary,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = AmberOnContainer,
    tertiary = CyanTertiary,
    onTertiary = CyanOnTertiary,
    tertiaryContainer = CyanContainer,
    onTertiaryContainer = CyanOnContainer,
    error = CoralError,
    onError = CoralOnError,
    errorContainer = CoralContainer,
    onErrorContainer = CoralOnContainer,
    background = ObsidianBg,
    onBackground = InkHigh,
    surface = ObsidianSurface,
    onSurface = InkHigh,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceVariant,
    surfaceContainerHigh = ObsidianCardHigh,
    surfaceContainerHighest = Color(0xFF253244),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
)

private val OddsLabLightColorScheme = lightColorScheme(
    primary = DayEmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = DayEmeraldContainer,
    onPrimaryContainer = DayEmeraldOnContainer,
    secondary = DayAmberSecondary,
    onSecondary = Color.White,
    secondaryContainer = DayAmberContainer,
    onSecondaryContainer = DayAmberOnContainer,
    tertiary = DayCyanTertiary,
    onTertiary = Color.White,
    error = DayError,
    onError = Color.White,
    background = DayBg,
    onBackground = DayInkHigh,
    surface = DaySurface,
    onSurface = DayInkHigh,
    surfaceVariant = DaySurfaceVariant,
    onSurfaceVariant = DayInkMuted,
    outline = DayOutline,
    outlineVariant = Color(0xFFDCE4EE),
)

val OddsLabShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun OddsLabTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) OddsLabDarkColorScheme else OddsLabLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = OddsLabTypography,
        shapes = OddsLabShapes,
        content = content,
    )
}
