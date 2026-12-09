package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.settings.data.AppVisualTheme
import com.example.settings.data.MuscleMapLook
import kotlinx.coroutines.CancellationException

internal val EditorialLightColorScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF6D1523), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF8C2D38), onPrimaryContainer = Color(0xFFFFFFFF),
    inversePrimary = Color(0xFFFFB3B6),
    secondary = Color(0xFF276958), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFAEF0DA), onSecondaryContainer = Color(0xFF00382C),
    tertiary = Color(0xFF00412A), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFF005B3C), onTertiaryContainer = Color(0xFFFFFFFF),
    background = Color(0xFFFAF9F6), onBackground = Color(0xFF1B1C1A),
    surface = Color(0xFFFAF9F6), onSurface = Color(0xFF1B1C1A),
    surfaceVariant = Color(0xFFF9DCDC), onSurfaceVariant = Color(0xFF564242),
    surfaceTint = Color(0xFF6D1523),
    inverseSurface = Color(0xFF2F312F), inverseOnSurface = Color(0xFFF2F1EE),
    error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF93000A),
    outline = Color(0xFF735C5D), outlineVariant = Color(0xFFDCC0C0), scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFAF9F6), surfaceDim = Color(0xFFDBDAD7),
    surfaceContainer = Color(0xFFEFEEEB), surfaceContainerHigh = Color(0xFFE9E8E5),
    surfaceContainerHighest = Color(0xFFE3E2DF), surfaceContainerLow = Color(0xFFF4F3F0),
    surfaceContainerLowest = Color(0xFFFFFFFF)
)

internal val EditorialDarkColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFFFB3B6), onPrimary = Color(0xFF630C1C),
    primaryContainer = Color(0xFF8C2D38), onPrimaryContainer = Color(0xFFFFFFFF),
    inversePrimary = Color(0xFFA13C47),
    secondary = Color(0xFF92D3BF), onSecondary = Color(0xFF00382C),
    secondaryContainer = Color(0xFF035141), onSecondaryContainer = Color(0xFFAEF0DA),
    tertiary = Color(0xFF8BD6AE), onTertiary = Color(0xFF003824),
    tertiaryContainer = Color(0xFF005B3C), onTertiaryContainer = Color(0xFFFFFFFF),
    background = Color(0xFF121412), onBackground = Color(0xFFE3E2DF),
    surface = Color(0xFF121412), onSurface = Color(0xFFE3E2DF),
    surfaceVariant = Color(0xFF564242), onSurfaceVariant = Color(0xFFDCC0C0),
    surfaceTint = Color(0xFFFFB3B6),
    inverseSurface = Color(0xFFE3E2DF), inverseOnSurface = Color(0xFF2F312F),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFFA48B8B), outlineVariant = Color(0xFF564242), scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF383938), surfaceDim = Color(0xFF121412),
    surfaceContainer = Color(0xFF1F201E), surfaceContainerHigh = Color(0xFF292A29),
    surfaceContainerHighest = Color(0xFF343533), surfaceContainerLow = Color(0xFF1B1C1A),
    surfaceContainerLowest = Color(0xFF0D0F0D)
)

internal val EditorialLightMacroColors = MacroColors(
    protein = Color(0xFF276958), carbs = Color(0xFF6D1523), fat = Color(0xFF2F312F), calorieTrack = Color(0xFFEFEEEB)
)
internal val EditorialDarkMacroColors = MacroColors(
    protein = Color(0xFF92D3BF), carbs = Color(0xFFFFB3B6), fat = Color(0xFFE3E2DF), calorieTrack = Color(0xFF292A29)
)
internal val EditorialShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp), small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(16.dp), extraLarge = RoundedCornerShape(24.dp)
)
internal val EditorialLightOverTarget = Color(0xFFB45309)
internal val EditorialDarkOverTarget = Color(0xFFF2A65A)

internal data class TypeScaleSpec(val weight: Int, val sizeSp: Float, val lineHeightSp: Float, val letterSpacingSp: Float)

internal object EditorialTypeSpecs {
    val displayLg = TypeScaleSpec(700, 40f, 44f, -0.75f)
    val displayLgMobile = TypeScaleSpec(700, 32f, 36f, -0.5f)
    val headlineLg = TypeScaleSpec(700, 28f, 34f, -0.5f)
    val headlineMd = TypeScaleSpec(600, 22f, 28f, -0.25f)
    val headlineSm = TypeScaleSpec(600, 18f, 24f, -0.15f)
    val bodyLg = TypeScaleSpec(400, 16f, 24f, 0f)
    val bodyMd = TypeScaleSpec(400, 14f, 20f, 0f)
    val bodySm = TypeScaleSpec(400, 12f, 16f, 0.1f)
    val labelLg = TypeScaleSpec(600, 14f, 20f, 0.1f)
    val labelMd = TypeScaleSpec(600, 12f, 16f, 0.25f)
    val labelSm = TypeScaleSpec(600, 11f, 14f, 0.4f)
    val monoLg = TypeScaleSpec(700, 24f, 30f, -0.5f)
    val monoMd = TypeScaleSpec(700, 15f, 20f, -0.2f)
    val monoSm = TypeScaleSpec(400, 12f, 16f, 0f)
}

@Immutable
data class LeafTokens(
    val isEditorial: Boolean,
    val monoLg: TextStyle, val monoMd: TextStyle, val monoSm: TextStyle,
    val accent: Color, val success: Color, val warning: Color, val overTarget: Color,
    val cardShape: Shape, val cardContainerColor: Color, val cardBorderColor: Color,
    val spaceXs: Dp = Spacing4, val spaceSm: Dp = Spacing8, val spaceMd: Dp = Spacing12,
    val spaceLg: Dp = Spacing16, val spaceXl: Dp = Spacing24, val pageMargin: Dp = Spacing16,
    val topBarHeight: Dp = Spacing56, val bottomNavHeight: Dp = 68.dp,
    val compactIconButtonSize: Dp = FilterChipHeight,
    val cardBorderWidth: Dp = CardBorderWidth, val cardElevation: Dp = CardElevation,
    val pillShape: Shape = CircleShape
)

private fun TypeScaleSpec.toTextStyle(family: FontFamily): TextStyle = TextStyle(
    fontFamily = family, fontWeight = FontWeight(weight),
    fontSize = sizeSp.sp, lineHeight = lineHeightSp.sp, letterSpacing = letterSpacingSp.sp
)

private fun TypeScaleSpec.toArabicTextStyle(family: FontFamily): TextStyle = TextStyle(
    fontFamily = family,
    fontWeight = FontWeight(weight),
    fontSize = sizeSp.sp,
    lineHeight = maxOf(lineHeightSp, sizeSp * 1.4f).sp,
    letterSpacing = 0.sp
)

private fun classicLeafTokens(
    accent: Color, success: Color, warning: Color, overTarget: Color,
    cardContainerColor: Color, cardBorderColor: Color
): LeafTokens = LeafTokens(
    isEditorial = false,
    monoLg = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
    monoMd = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp),
    monoSm = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    accent = accent, success = success, warning = warning, overTarget = overTarget,
    cardShape = CardShape, cardContainerColor = cardContainerColor, cardBorderColor = cardBorderColor,
    topBarHeight = 64.dp, bottomNavHeight = 80.dp
)

internal val ClassicLightLeafTokens = classicLeafTokens(
    LightSecondary, LightPrimary, LightTertiary, LightError, LightSurface, LightOutline
)
internal val ClassicDarkLeafTokens = classicLeafTokens(
    DarkSecondaryAccent, DarkPrimaryAccent, DarkTertiary, DarkError, DarkSurface, DarkOutline
)
val LocalLeafTokens = staticCompositionLocalOf { ClassicLightLeafTokens }

val LocalMuscleMapLook = staticCompositionLocalOf { MuscleMapLook.ORIGINAL }

val MuscleMapLook.isStudio: Boolean
    get() = this == MuscleMapLook.STUDIO

@Composable
fun leafCardShape(): Shape = LocalLeafTokens.current.cardShape

@Composable
fun leafCardColors(): CardColors =
    CardDefaults.cardColors(containerColor = LocalLeafTokens.current.cardContainerColor)

@Composable
fun leafCardBorder(): BorderStroke =
    BorderStroke(LocalLeafTokens.current.cardBorderWidth, LocalLeafTokens.current.cardBorderColor)

internal enum class EditorialTypeRole {
    HEADLINE,
    BODY,
    MONO
}

internal object EditorialFontResources {
    internal val spaceGrotesk = FontFamily(
        Font(R.font.space_grotesk_medium, FontWeight.Medium),
        Font(R.font.space_grotesk_semibold, FontWeight.SemiBold),
        Font(R.font.space_grotesk_bold, FontWeight.Bold)
    )
    internal val commissioner = FontFamily(
        Font(R.font.commissioner_regular, FontWeight.Normal),
        Font(R.font.commissioner_medium, FontWeight.Medium),
        Font(R.font.commissioner_semibold, FontWeight.SemiBold),
        Font(R.font.commissioner_bold, FontWeight.Bold)
    )
    internal val spaceMono = FontFamily(
        Font(R.font.space_mono_regular, FontWeight.Normal),
        Font(R.font.space_mono_bold, FontWeight.Bold)
    )
    internal val notoSansArabic = FontFamily(
        Font(R.font.noto_sans_arabic_regular, FontWeight.Normal),
        Font(R.font.noto_sans_arabic_regular, FontWeight.Medium),
        Font(R.font.noto_sans_arabic_semibold, FontWeight.SemiBold),
        Font(R.font.noto_sans_arabic_bold, FontWeight.Bold)
    )

    private fun buildTypography(displayFamily: FontFamily, bodyFamily: FontFamily): Typography = Typography(
        displayLarge = EditorialTypeSpecs.displayLg.toTextStyle(displayFamily),
        displayMedium = EditorialTypeSpecs.displayLgMobile.toTextStyle(displayFamily),
        displaySmall = EditorialTypeSpecs.headlineLg.toTextStyle(displayFamily),
        headlineLarge = EditorialTypeSpecs.headlineLg.toTextStyle(displayFamily),
        headlineMedium = EditorialTypeSpecs.headlineMd.toTextStyle(displayFamily),
        headlineSmall = EditorialTypeSpecs.headlineSm.toTextStyle(displayFamily),
        titleLarge = EditorialTypeSpecs.headlineMd.toTextStyle(displayFamily),
        titleMedium = EditorialTypeSpecs.headlineSm.toTextStyle(displayFamily),
        titleSmall = EditorialTypeSpecs.labelLg.toTextStyle(bodyFamily),
        bodyLarge = EditorialTypeSpecs.bodyLg.toTextStyle(bodyFamily),
        bodyMedium = EditorialTypeSpecs.bodyMd.toTextStyle(bodyFamily),
        bodySmall = EditorialTypeSpecs.bodySm.toTextStyle(bodyFamily),
        labelLarge = EditorialTypeSpecs.labelLg.toTextStyle(bodyFamily),
        labelMedium = EditorialTypeSpecs.labelMd.toTextStyle(bodyFamily),
        labelSmall = EditorialTypeSpecs.labelSm.toTextStyle(bodyFamily)
    )

    private fun buildArabicTypography(family: FontFamily): Typography = Typography(
        displayLarge = EditorialTypeSpecs.displayLg.toArabicTextStyle(family),
        displayMedium = EditorialTypeSpecs.displayLgMobile.toArabicTextStyle(family),
        displaySmall = EditorialTypeSpecs.headlineLg.toArabicTextStyle(family),
        headlineLarge = EditorialTypeSpecs.headlineLg.toArabicTextStyle(family),
        headlineMedium = EditorialTypeSpecs.headlineMd.toArabicTextStyle(family),
        headlineSmall = EditorialTypeSpecs.headlineSm.toArabicTextStyle(family),
        titleLarge = EditorialTypeSpecs.headlineMd.toArabicTextStyle(family),
        titleMedium = EditorialTypeSpecs.headlineSm.toArabicTextStyle(family),
        titleSmall = EditorialTypeSpecs.labelLg.toArabicTextStyle(family),
        bodyLarge = EditorialTypeSpecs.bodyLg.toArabicTextStyle(family),
        bodyMedium = EditorialTypeSpecs.bodyMd.toArabicTextStyle(family),
        bodySmall = EditorialTypeSpecs.bodySm.toArabicTextStyle(family),
        labelLarge = EditorialTypeSpecs.labelLg.toArabicTextStyle(family),
        labelMedium = EditorialTypeSpecs.labelMd.toArabicTextStyle(family),
        labelSmall = EditorialTypeSpecs.labelSm.toArabicTextStyle(family)
    )

    val typography = buildTypography(displayFamily = spaceGrotesk, bodyFamily = commissioner)

    private val arabicTypographyCache: Typography by lazy {
        val family = arabicFamilyOrNull() ?: FontFamily.SansSerif
        buildArabicTypography(family = family)
    }

    fun arabicFamilyOrNull(loader: () -> FontFamily = { notoSansArabic }): FontFamily? = try {
        loader()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
        null
    }

    internal fun selectFontFamily(
        visualTheme: AppVisualTheme,
        languageTag: String,
        role: EditorialTypeRole,
        arabicLoader: () -> FontFamily = { notoSansArabic }
    ): FontFamily {
        if (visualTheme == AppVisualTheme.CLASSIC) {
            return FontFamily.Default
        }
        if (role == EditorialTypeRole.MONO) {
            return spaceMono
        }
        if (isArabicLanguageTag(languageTag)) {
            return arabicFamilyOrNull(arabicLoader) ?: FontFamily.SansSerif
        }
        return when (role) {
            EditorialTypeRole.HEADLINE -> spaceGrotesk
            EditorialTypeRole.BODY -> commissioner
            EditorialTypeRole.MONO -> spaceMono
        }
    }

    fun typographyFor(
        visualTheme: AppVisualTheme,
        languageTag: String,
        arabicLoader: (() -> FontFamily)? = null
    ): Typography {
        if (visualTheme == AppVisualTheme.CLASSIC) {
            return Typography
        }
        if (!isArabicLanguageTag(languageTag)) {
            return typography
        }
        if (arabicLoader == null) {
            return arabicTypographyCache
        }
        val family = arabicFamilyOrNull(arabicLoader) ?: FontFamily.SansSerif
        return buildArabicTypography(family = family)
    }

    private fun isArabicLanguageTag(languageTag: String): Boolean =
        languageTag.equals("ar", ignoreCase = true) ||
            languageTag.startsWith("ar-", ignoreCase = true) ||
            languageTag.startsWith("ar_", ignoreCase = true)

    private fun editorialLeafTokens(scheme: ColorScheme, overTarget: Color): LeafTokens = LeafTokens(
        isEditorial = true,
        monoLg = EditorialTypeSpecs.monoLg.toTextStyle(spaceMono),
        monoMd = EditorialTypeSpecs.monoMd.toTextStyle(spaceMono),
        monoSm = EditorialTypeSpecs.monoSm.toTextStyle(spaceMono),
        accent = Color(0xFF276958), success = Color(0xFF276958),
        warning = overTarget, overTarget = overTarget,
        cardShape = EditorialShapes.medium,
        cardContainerColor = scheme.surfaceContainerLowest,
        cardBorderColor = scheme.outlineVariant
    )
    val lightLeafTokens = editorialLeafTokens(EditorialLightColorScheme, EditorialLightOverTarget)
    val darkLeafTokens = editorialLeafTokens(EditorialDarkColorScheme, EditorialDarkOverTarget)
}
