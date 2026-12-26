package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val LightColorScheme = lightColorScheme(
    primary = MossPrimaryLight,
    onPrimary = OnMossPrimaryLight,
    primaryContainer = MossContainerLight,
    onPrimaryContainer = OnMossContainerLight,
    secondary = ClaySecondaryLight,
    onSecondary = OnClaySecondaryLight,
    secondaryContainer = ClayContainerLight,
    onSecondaryContainer = OnClayContainerLight,
    tertiary = CreekTertiaryLight,
    onTertiary = OnCreekTertiaryLight,
    tertiaryContainer = CreekContainerLight,
    onTertiaryContainer = OnCreekContainerLight,
    background = LinenBackgroundLight,
    onBackground = OnLinenLight,
    surface = ParchmentSurfaceLight,
    onSurface = OnLinenLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = MossPrimaryDark,
    onPrimary = OnMossPrimaryDark,
    primaryContainer = MossContainerDark,
    onPrimaryContainer = OnMossContainerDark,
    secondary = ClaySecondaryDark,
    onSecondary = OnClaySecondaryDark,
    secondaryContainer = ClayContainerDark,
    onSecondaryContainer = OnClayContainerDark,
    tertiary = CreekTertiaryDark,
    onTertiary = OnCreekTertiaryDark,
    tertiaryContainer = CreekContainerDark,
    onTertiaryContainer = OnCreekContainerDark,
    background = CanopyBackgroundDark,
    onBackground = OnCanopyDark,
    surface = CanopySurfaceDark,
    onSurface = OnCanopyDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = SurfaceContainerHighestDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
)

val EcoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun EcoSurveyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = EcoShapes,
        content = content,
    )
}
