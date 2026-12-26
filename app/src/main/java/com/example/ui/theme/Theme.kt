package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val LinenLightColorScheme = lightColorScheme(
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

private val MossLightColorScheme = LinenLightColorScheme.copy(
    background = Color(0xFFEEF5F0),
    surface = Color(0xFFF7FBF8),
    surfaceVariant = Color(0xFFDCEAE0),
    surfaceContainerLow = Color(0xFFE7F0EA),
    surfaceContainer = Color(0xFFDFECE3),
    surfaceContainerHigh = Color(0xFFD6E5DB),
    outlineVariant = Color(0xFFC2D6C9),
)

private val SkyLightColorScheme = LinenLightColorScheme.copy(
    primary = Color(0xFF1F5468),
    primaryContainer = Color(0xFFCDE5EE),
    onPrimaryContainer = Color(0xFF0A2B36),
    background = Color(0xFFF0F6FA),
    surface = Color(0xFFF8FCFE),
    surfaceVariant = Color(0xFFDCE9F1),
    surfaceContainerLow = Color(0xFFE7F1F6),
    surfaceContainer = Color(0xFFDFECF2),
    surfaceContainerHigh = Color(0xFFD5E4EC),
    outlineVariant = Color(0xFFC1D4DE),
)

private val SandLightColorScheme = LinenLightColorScheme.copy(
    primary = Color(0xFF5D4B2B),
    primaryContainer = Color(0xFFEDE0C8),
    onPrimaryContainer = Color(0xFF2D220F),
    background = Color(0xFFF8F2E7),
    surface = Color(0xFFFFFCF6),
    surfaceVariant = Color(0xFFECE2D0),
    surfaceContainerLow = Color(0xFFF3ECE0),
    surfaceContainer = Color(0xFFECE3D4),
    surfaceContainerHigh = Color(0xFFE5DAC8),
    outlineVariant = Color(0xFFD5C8B3),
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
    bgTheme: String = "linen",
    fontScaleMultiplier: Float = 1.0f,
    darkTheme: Boolean = bgTheme == "dark" || (bgTheme == "system" && isSystemInDarkTheme()),
    content: @Composable () -> Unit,
) {
    val isDark = bgTheme == "dark" || darkTheme
    val colorScheme: ColorScheme = when {
        isDark -> DarkColorScheme
        bgTheme == "moss" -> MossLightColorScheme
        bgTheme == "sky" -> SkyLightColorScheme
        bgTheme == "sand" -> SandLightColorScheme
        else -> LinenLightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isDark
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    val baseDensity = LocalDensity.current
    val scaledDensity = Density(
        density = baseDensity.density,
        fontScale = (baseDensity.fontScale * fontScaleMultiplier).coerceIn(0.85f, 1.5f),
    )

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = EcoShapes,
            content = content,
        )
    }
}
