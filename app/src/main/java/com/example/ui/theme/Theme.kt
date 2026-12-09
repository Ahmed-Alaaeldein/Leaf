package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.settings.data.AppVisualTheme
import com.example.settings.data.MuscleMapLook
import com.example.settings.data.ThemeMode
import com.example.util.findActivity
import java.util.Locale

internal val DarkColorScheme = darkColorScheme(
    primary = DarkPrimaryAccent,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    inversePrimary = DarkInversePrimary,
    secondary = DarkSecondaryAccent,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceTint = DarkSurfaceTint,
    inverseSurface = DarkInverseSurface,
    inverseOnSurface = DarkInverseOnSurface,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    scrim = DarkScrim,
    surfaceBright = DarkSurfaceBright,
    surfaceDim = DarkSurfaceDim,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainerLowest = DarkSurfaceContainerLowest
)

internal val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    inversePrimary = LightInversePrimary,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceTint = LightSurfaceTint,
    inverseSurface = LightInverseSurface,
    inverseOnSurface = LightInverseOnSurface,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    scrim = LightScrim,
    surfaceBright = LightSurfaceBright,
    surfaceDim = LightSurfaceDim,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainerLowest = LightSurfaceContainerLowest
)

internal data class ResolvedThemePalette(
    val isDark: Boolean,
    val colorScheme: ColorScheme,
    val macroColors: MacroColors,
    val shapes: Shapes
)

internal fun resolveThemePalette(
    themeMode: ThemeMode,
    visualTheme: AppVisualTheme = AppVisualTheme.CLASSIC
): ResolvedThemePalette {
    val isDark = themeMode == ThemeMode.DARK
    return when (visualTheme) {
        AppVisualTheme.CLASSIC -> ResolvedThemePalette(
            isDark = isDark,
            colorScheme = if (isDark) DarkColorScheme else LightColorScheme,
            macroColors = if (isDark) DarkMacroColors else LightMacroColors,
            shapes = Shapes
        )
        AppVisualTheme.EDITORIAL -> ResolvedThemePalette(
            isDark = isDark,
            colorScheme = if (isDark) EditorialDarkColorScheme else EditorialLightColorScheme,
            macroColors = if (isDark) EditorialDarkMacroColors else EditorialLightMacroColors,
            shapes = EditorialShapes
        )
    }
}

fun resolveThemeBackgroundColor(
    themeMode: ThemeMode,
    visualTheme: AppVisualTheme = AppVisualTheme.CLASSIC
): Color {
    val isDark = themeMode == ThemeMode.DARK
    return when (visualTheme) {
        AppVisualTheme.CLASSIC -> if (isDark) DarkBackground else LightBackground
        AppVisualTheme.EDITORIAL ->
            if (isDark) EditorialDarkColorScheme.surface else EditorialLightColorScheme.surface
    }
}

@Composable
fun WorkoutFitnessTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    visualTheme: AppVisualTheme = AppVisualTheme.CLASSIC,
    muscleMapLook: MuscleMapLook = MuscleMapLook.ORIGINAL,
    content: @Composable () -> Unit
) {
    val resolved = resolveThemePalette(themeMode = themeMode, visualTheme = visualTheme)
    val configuration = LocalConfiguration.current
    val uiLanguage = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        configuration.locales[0]?.language
    } else {
        @Suppress("DEPRECATION")
        configuration.locale?.language
    } ?: Locale.getDefault().language
    val typography = EditorialFontResources.typographyFor(
        visualTheme = visualTheme,
        languageTag = uiLanguage
    )
    val leafTokens = when (visualTheme) {
        AppVisualTheme.CLASSIC -> if (resolved.isDark) ClassicDarkLeafTokens else ClassicLightLeafTokens
        AppVisualTheme.EDITORIAL -> {
            if (resolved.isDark) EditorialFontResources.darkLeafTokens else EditorialFontResources.lightLeafTokens
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !resolved.isDark
            insetsController.isAppearanceLightNavigationBars = !resolved.isDark
        }
    }

    CompositionLocalProvider(
        LocalMacroColors provides resolved.macroColors,
        LocalLeafTokens provides leafTokens,
        LocalMuscleMapLook provides muscleMapLook
    ) {
        MaterialTheme(
            colorScheme = resolved.colorScheme,
            typography = typography,
            shapes = resolved.shapes,
            content = content
        )
    }
}
