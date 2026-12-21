package com.example.ui.glass

import androidx.compose.ui.graphics.Color
import com.example.settings.data.AppVisualTheme
import com.example.settings.data.ThemeMode
import com.example.ui.theme.resolveThemePalette
import com.example.workouts.ui.bodymap.contrastRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiquidGlassContrastTest {

    private val backdrops = listOf("white" to Color.White, "black" to Color.Black)

    @Test
    fun allFourThemeVariantsPassWcag45OverWhiteAndBlackBlendedBackdrops() {
        val variants = listOf(
            Triple(AppVisualTheme.CLASSIC, ThemeMode.LIGHT, LiquidGlassAlphaTokens.CLASSIC_LIGHT_TINT_ALPHA),
            Triple(AppVisualTheme.CLASSIC, ThemeMode.DARK, LiquidGlassAlphaTokens.CLASSIC_DARK_TINT_ALPHA),
            Triple(AppVisualTheme.EDITORIAL, ThemeMode.LIGHT, LiquidGlassAlphaTokens.EDITORIAL_LIGHT_TINT_ALPHA),
            Triple(AppVisualTheme.EDITORIAL, ThemeMode.DARK, LiquidGlassAlphaTokens.EDITORIAL_DARK_TINT_ALPHA)
        )

        for ((visualTheme, themeMode, expectedAlpha) in variants) {
            val isEditorial = visualTheme == AppVisualTheme.EDITORIAL
            val isDark = themeMode == ThemeMode.DARK
            val scheme = resolveThemePalette(themeMode = themeMode, visualTheme = visualTheme).colorScheme
            val palette = resolveLiquidGlassTintPalette(
                isEditorial = isEditorial,
                isDark = isDark,
                colorScheme = scheme
            )
            assertEquals(expectedAlpha, palette.tintAlpha, 0.0001f)

            if (!isEditorial && !isDark) {
                assertEquals(scheme.onPrimaryContainer, palette.selectedTextColor)
                assertEquals(scheme.onPrimaryContainer, palette.selectedIconColor)
            } else {
                assertEquals(scheme.primary, palette.selectedTextColor)
            }
            assertEquals(scheme.onSurfaceVariant, palette.unselectedTextColor)
            assertEquals(scheme.onSurfaceVariant, palette.unselectedIconColor)

            for ((backdropName, backdrop) in backdrops) {
                val effectiveBg = effectiveBlendedBackground(palette.effectiveTintColor, backdrop)
                val selectedContrast = contrastRatio(palette.selectedTextColor, effectiveBg)
                assertTrue(
                    "$visualTheme/$themeMode selectedText vs $backdropName expected >= 4.5, was $selectedContrast",
                    selectedContrast >= 4.5
                )
                val unselectedContrast = contrastRatio(palette.unselectedTextColor, effectiveBg)
                assertTrue(
                    "$visualTheme/$themeMode onSurfaceVariant vs $backdropName expected >= 4.5, was $unselectedContrast",
                    unselectedContrast >= 4.5
                )
            }
        }
    }

    @Test
    fun refractTintUsesFloorAndPassesWcag45() {
        val variants = listOf(
            Triple(AppVisualTheme.CLASSIC, ThemeMode.LIGHT, LiquidGlassAlphaTokens.CLASSIC_LIGHT_TINT_ALPHA),
            Triple(AppVisualTheme.CLASSIC, ThemeMode.DARK, LiquidGlassAlphaTokens.CLASSIC_DARK_TINT_ALPHA),
            Triple(AppVisualTheme.EDITORIAL, ThemeMode.LIGHT, LiquidGlassAlphaTokens.EDITORIAL_LIGHT_TINT_ALPHA),
            Triple(AppVisualTheme.EDITORIAL, ThemeMode.DARK, LiquidGlassAlphaTokens.EDITORIAL_DARK_TINT_ALPHA)
        )

        for ((visualTheme, themeMode, baseAlpha) in variants) {
            val isEditorial = visualTheme == AppVisualTheme.EDITORIAL
            val isDark = themeMode == ThemeMode.DARK
            val scheme = resolveThemePalette(themeMode = themeMode, visualTheme = visualTheme).colorScheme
            val palette = resolveLiquidGlassTintPalette(
                isEditorial = isEditorial,
                isDark = isDark,
                colorScheme = scheme,
                glassTier = GlassTier.REFRACT
            )
            val expectedAlpha = minOf(
                baseAlpha,
                maxOf(
                    LiquidGlassRefractTokens.REFRACT_TINT_ALPHA_FLOOR,
                    baseAlpha - LiquidGlassRefractTokens.REFRACT_TINT_ALPHA_DELTA
                )
            )
            assertEquals(expectedAlpha, palette.tintAlpha, 0.0001f)

            for ((backdropName, backdrop) in backdrops) {
                val effectiveBg = effectiveBlendedBackground(palette.effectiveTintColor, backdrop)
                val selectedContrast = contrastRatio(palette.selectedTextColor, effectiveBg)
                val unselectedContrast = contrastRatio(palette.unselectedTextColor, effectiveBg)
                assertTrue(
                    "REFRACT $visualTheme/$themeMode selected vs $backdropName expected >= 4.5, was $selectedContrast",
                    selectedContrast >= 4.5
                )
                assertTrue(
                    "REFRACT $visualTheme/$themeMode unselected vs $backdropName expected >= 4.5, was $unselectedContrast",
                    unselectedContrast >= 4.5
                )
            }
        }
    }

    @Test
    fun blurAndStaticKeepBaseTintAlpha() {
        val variants = listOf(
            Triple(AppVisualTheme.CLASSIC, ThemeMode.LIGHT, LiquidGlassAlphaTokens.CLASSIC_LIGHT_TINT_ALPHA),
            Triple(AppVisualTheme.CLASSIC, ThemeMode.DARK, LiquidGlassAlphaTokens.CLASSIC_DARK_TINT_ALPHA),
            Triple(AppVisualTheme.EDITORIAL, ThemeMode.LIGHT, LiquidGlassAlphaTokens.EDITORIAL_LIGHT_TINT_ALPHA),
            Triple(AppVisualTheme.EDITORIAL, ThemeMode.DARK, LiquidGlassAlphaTokens.EDITORIAL_DARK_TINT_ALPHA)
        )
        for ((visualTheme, themeMode, baseAlpha) in variants) {
            val isEditorial = visualTheme == AppVisualTheme.EDITORIAL
            val isDark = themeMode == ThemeMode.DARK
            val scheme = resolveThemePalette(themeMode = themeMode, visualTheme = visualTheme).colorScheme
            for (tier in listOf(GlassTier.STATIC, GlassTier.BLUR)) {
                val palette = resolveLiquidGlassTintPalette(
                    isEditorial = isEditorial,
                    isDark = isDark,
                    colorScheme = scheme,
                    glassTier = tier
                )
                assertEquals("$visualTheme/$themeMode $tier", baseAlpha, palette.tintAlpha, 0.0001f)
            }
        }
    }
}
