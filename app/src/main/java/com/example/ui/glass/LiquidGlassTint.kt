package com.example.ui.glass

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

object LiquidGlassAlphaTokens {
    const val CLASSIC_LIGHT_TINT_ALPHA = 0.82f
    const val CLASSIC_DARK_TINT_ALPHA = 0.88f
    const val EDITORIAL_LIGHT_TINT_ALPHA = 0.78f
    const val EDITORIAL_DARK_TINT_ALPHA = 0.78f

    const val HAIRLINE_RIM_LIGHT_ALPHA = 0.35f
    const val HAIRLINE_RIM_DARK_ALPHA = 0.16f
}

data class LiquidGlassTintPalette(
    val tintColor: Color,
    val tintAlpha: Float,
    val effectiveTintColor: Color,
    val rimHighlightColor: Color,
    val selectedIconColor: Color,
    val selectedTextColor: Color,
    val selectedIndicatorColor: Color,
    val unselectedIconColor: Color,
    val unselectedTextColor: Color
)

fun effectiveBlendedBackground(tintColor: Color, backdrop: Color): Color =
    tintColor.compositeOver(backdrop)

fun resolveLiquidGlassTintPalette(
    isEditorial: Boolean,
    isDark: Boolean,
    colorScheme: ColorScheme,
    glassTier: GlassTier = GlassTier.STATIC
): LiquidGlassTintPalette {
    val baseTint = if (isEditorial) colorScheme.surfaceContainerLowest else colorScheme.surface
    val baseAlpha = when {
        !isEditorial && !isDark -> LiquidGlassAlphaTokens.CLASSIC_LIGHT_TINT_ALPHA
        !isEditorial && isDark -> LiquidGlassAlphaTokens.CLASSIC_DARK_TINT_ALPHA
        isEditorial && !isDark -> LiquidGlassAlphaTokens.EDITORIAL_LIGHT_TINT_ALPHA
        else -> LiquidGlassAlphaTokens.EDITORIAL_DARK_TINT_ALPHA
    }
    val alpha = if (glassTier == GlassTier.REFRACT) {
        minOf(
            baseAlpha,
            maxOf(
                LiquidGlassRefractTokens.REFRACT_TINT_ALPHA_FLOOR,
                baseAlpha - LiquidGlassRefractTokens.REFRACT_TINT_ALPHA_DELTA
            )
        )
    } else {
        baseAlpha
    }
    val selectedIcon = if (!isEditorial) colorScheme.onPrimaryContainer else colorScheme.primary
    val selectedText = when {
        !isEditorial && !isDark -> colorScheme.onPrimaryContainer
        else -> colorScheme.primary
    }
    return LiquidGlassTintPalette(
        tintColor = baseTint,
        tintAlpha = alpha,
        effectiveTintColor = baseTint.copy(alpha = alpha),
        rimHighlightColor = Color.White.copy(
            alpha = if (isDark) LiquidGlassAlphaTokens.HAIRLINE_RIM_DARK_ALPHA else LiquidGlassAlphaTokens.HAIRLINE_RIM_LIGHT_ALPHA
        ),
        selectedIconColor = selectedIcon,
        selectedTextColor = selectedText,
        selectedIndicatorColor = if (isEditorial) Color.Transparent else colorScheme.primaryContainer,
        unselectedIconColor = colorScheme.onSurfaceVariant,
        unselectedTextColor = colorScheme.onSurfaceVariant
    )
}
