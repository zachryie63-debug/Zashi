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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

private val ZashiDarkColorScheme = darkColorScheme(
    primary = ZashiBluePrimary,
    onPrimary = Color.White,
    primaryContainer = ZashiBlueContainerDark,
    onPrimaryContainer = Color(0xFFB8D6FF),
    secondary = ZashiCyanAccent,
    onSecondary = Color(0xFF002029),
    secondaryContainer = Color(0xFF093142),
    onSecondaryContainer = Color(0xFFA2EEFF),
    tertiary = ZashiBlueBright,
    onTertiary = Color(0xFF041432),
    background = ObsidianBg,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = ObsidianTextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = Color(0xFF1F2D49),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = ZashiErrorRed,
    onError = Color.White,
    errorContainer = ZashiErrorContainerDark,
    onErrorContainer = Color(0xFFFFBCC6)
)

private val ZashiLightColorScheme = lightColorScheme(
    primary = ZashiBlueDeep,
    onPrimary = Color.White,
    primaryContainer = ZashiBlueContainerLight,
    onPrimaryContainer = Color(0xFF001C52),
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD2F4FC),
    onSecondaryContainer = Color(0xFF002D3A),
    tertiary = ZashiBluePrimary,
    onTertiary = Color.White,
    background = IceBg,
    onBackground = IceTextPrimary,
    surface = IceSurface,
    onSurface = IceTextPrimary,
    surfaceVariant = IceSurfaceHigh,
    onSurfaceVariant = IceTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = IceBg,
    surfaceContainer = IceSurfaceHigh,
    surfaceContainerHigh = IceSurfaceHighest,
    surfaceContainerHighest = Color(0xFFD1DEF4),
    outline = IceOutline,
    outlineVariant = Color(0xFFE0E8F5),
    error = Color(0xFFD92D4B),
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E8),
    onErrorContainer = Color(0xFF5C0617)
)

val ZashiShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun ZashiTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) ZashiDarkColorScheme else ZashiLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ZashiTypography,
        shapes = ZashiShapes,
        content = content
    )
}
