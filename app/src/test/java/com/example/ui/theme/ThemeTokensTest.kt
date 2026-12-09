package com.example.ui.theme

import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.ResourceFont
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.settings.data.AppSettings
import com.example.settings.data.AppVisualTheme
import com.example.settings.data.MuscleMapLook
import com.example.settings.data.ProfileSettings
import com.example.settings.data.ThemeMode
import com.example.settings.data.WorkoutsTabMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTokensTest {

    @Test
    fun classicColorSchemesMatchLiterals() {
        assertEquals(Color(0xFF15803D), LightColorScheme.primary)
        assertEquals(Color(0xFFFFFFFF), LightColorScheme.onPrimary)
        assertEquals(Color(0xFFDCFCE7), LightColorScheme.primaryContainer)
        assertEquals(Color(0xFF14532D), LightColorScheme.onPrimaryContainer)
        assertEquals(Color(0xFF4ADE80), LightColorScheme.inversePrimary)
        assertEquals(Color(0xFF2563EB), LightColorScheme.secondary)
        assertEquals(Color(0xFFFFFFFF), LightColorScheme.onSecondary)
        assertEquals(Color(0xFFDBEAFE), LightColorScheme.secondaryContainer)
        assertEquals(Color(0xFF1E3A8A), LightColorScheme.onSecondaryContainer)
        assertEquals(Color(0xFFD97706), LightColorScheme.tertiary)
        assertEquals(Color(0xFFFFFFFF), LightColorScheme.onTertiary)
        assertEquals(Color(0xFFFEF3C7), LightColorScheme.tertiaryContainer)
        assertEquals(Color(0xFF78350F), LightColorScheme.onTertiaryContainer)
        assertEquals(Color(0xFFF3F4F6), LightColorScheme.background)
        assertEquals(Color(0xFF0F1115), LightColorScheme.onBackground)
        assertEquals(Color(0xFFFFFFFF), LightColorScheme.surface)
        assertEquals(Color(0xFF0F1115), LightColorScheme.onSurface)
        assertEquals(Color(0xFFEEF2F6), LightColorScheme.surfaceVariant)
        assertEquals(Color(0xFF4B5563), LightColorScheme.onSurfaceVariant)
        assertEquals(Color(0xFFD5DAE1), LightColorScheme.outline)
        assertEquals(Color(0xFFE5E7EB), LightColorScheme.outlineVariant)
        assertEquals(Color(0xFFDC2626), LightColorScheme.error)
        assertEquals(Color(0xFFF8F9FB), LightColorScheme.surfaceContainer)
        assertEquals(Color(0xFFE9ECF1), LightColorScheme.surfaceContainerHigh)
        assertEquals(Color(0xFFFFFFFF), LightColorScheme.surfaceContainerLowest)

        assertEquals(Color(0xFF4ADE80), DarkColorScheme.primary)
        assertEquals(Color(0xFF003915), DarkColorScheme.onPrimary)
        assertEquals(Color(0xFF005322), DarkColorScheme.primaryContainer)
        assertEquals(Color(0xFF6DFDB6), DarkColorScheme.onPrimaryContainer)
        assertEquals(Color(0xFF15803D), DarkColorScheme.inversePrimary)
        assertEquals(Color(0xFF60A5FA), DarkColorScheme.secondary)
        assertEquals(Color(0xFF003258), DarkColorScheme.onSecondary)
        assertEquals(Color(0xFF00497D), DarkColorScheme.secondaryContainer)
        assertEquals(Color(0xFFD1E4FF), DarkColorScheme.onSecondaryContainer)
        assertEquals(Color(0xFFF59E0B), DarkColorScheme.tertiary)
        assertEquals(Color(0xFF0F1115), DarkColorScheme.background)
        assertEquals(Color(0xFFF3F4F6), DarkColorScheme.onBackground)
        assertEquals(Color(0xFF171A21), DarkColorScheme.surface)
        assertEquals(Color(0xFFE5E7EB), DarkColorScheme.onSurface)
        assertEquals(Color(0xFF222733), DarkColorScheme.surfaceVariant)
        assertEquals(Color(0xFF9CA3AF), DarkColorScheme.onSurfaceVariant)
        assertEquals(Color(0xFF333A48), DarkColorScheme.outline)
        assertEquals(Color(0xFF262C37), DarkColorScheme.outlineVariant)
        assertEquals(Color(0xFFF87171), DarkColorScheme.error)
        assertEquals(Color(0xFF1C2029), DarkColorScheme.surfaceContainer)
        assertEquals(Color(0xFF272C38), DarkColorScheme.surfaceContainerHigh)
        assertEquals(Color(0xFF0F1115), DarkColorScheme.surfaceContainerLowest)

        assertEquals(MacroColors(Color(0xFF2563EB), Color(0xFF0891B2), Color(0xFFC5AB79), Color(0xFFE5E7EB)), LightMacroColors)
        assertEquals(MacroColors(Color(0xFF60A5FA), Color(0xFF4ADE80), Color(0xFFC5AB79), Color(0xFF272C38)), DarkMacroColors)
    }

    @Test
    fun classicTypeAndShapesMatchLiterals() {
        assertEquals(FontFamily.Default, Typography.displayLarge.fontFamily)
        assertEquals(32.sp, Typography.displayLarge.fontSize)
        assertEquals(40.sp, Typography.displayLarge.lineHeight)
        assertEquals(FontWeight.Bold, Typography.displayLarge.fontWeight)
        assertEquals(16.sp, Typography.bodyLarge.fontSize)
        assertEquals(24.sp, Typography.bodyLarge.lineHeight)
        assertEquals(11.sp, Typography.labelSmall.fontSize)
        assertEquals(16.sp, Typography.labelSmall.lineHeight)

        assertEquals(CornerSize(4.dp), Shapes.extraSmall.topStart)
        assertEquals(CornerSize(8.dp), Shapes.small.topStart)
        assertEquals(CornerSize(12.dp), Shapes.medium.topStart)
        assertEquals(CornerSize(16.dp), Shapes.large.topStart)
        assertEquals(CornerSize(24.dp), Shapes.extraLarge.topStart)

        assertEquals(FontFamily.Default, ClassicLightLeafTokens.monoLg.fontFamily)
        assertEquals(FontFamily.Default, ClassicDarkLeafTokens.monoMd.fontFamily)
        assertEquals(null, ClassicLightLeafTokens.monoLg.fontFeatureSettings)
        assertFalse(ClassicLightLeafTokens.isEditorial)
        assertFalse(ClassicDarkLeafTokens.isEditorial)
        assertEquals(CardShape, ClassicLightLeafTokens.cardShape)
        assertEquals(CardShape, ClassicDarkLeafTokens.cardShape)
        assertEquals(LightSurface, ClassicLightLeafTokens.cardContainerColor)
        assertEquals(DarkSurface, ClassicDarkLeafTokens.cardContainerColor)
        assertEquals(LightOutline, ClassicLightLeafTokens.cardBorderColor)
        assertEquals(DarkOutline, ClassicDarkLeafTokens.cardBorderColor)
        assertEquals(CardBorderWidth, ClassicLightLeafTokens.cardBorderWidth)
        assertEquals(LightError, ClassicLightLeafTokens.overTarget)
        assertEquals(DarkError, ClassicDarkLeafTokens.overTarget)
        assertEquals(Color(0xFFB45309), EditorialLightOverTarget)
        assertEquals(Color(0xFFF2A65A), EditorialDarkOverTarget)
    }

    @Test
    fun editorialColorSchemesMatchLiterals() {
        assertEquals(Color(0xFF6D1523), EditorialLightColorScheme.primary)
        assertEquals(Color(0xFFFFFFFF), EditorialLightColorScheme.onPrimary)
        assertEquals(Color(0xFF8C2D38), EditorialLightColorScheme.primaryContainer)
        assertEquals(Color(0xFFFFFFFF), EditorialLightColorScheme.onPrimaryContainer)
        assertEquals(Color(0xFF276958), EditorialLightColorScheme.secondary)
        assertEquals(Color(0xFFFFFFFF), EditorialLightColorScheme.onSecondary)
        assertEquals(Color(0xFFAEF0DA), EditorialLightColorScheme.secondaryContainer)
        assertEquals(Color(0xFF00382C), EditorialLightColorScheme.onSecondaryContainer)
        assertEquals(Color(0xFF00412A), EditorialLightColorScheme.tertiary)
        assertEquals(Color(0xFFFFFFFF), EditorialLightColorScheme.onTertiary)
        assertEquals(Color(0xFF005B3C), EditorialLightColorScheme.tertiaryContainer)
        assertEquals(Color(0xFFFFFFFF), EditorialLightColorScheme.onTertiaryContainer)
        assertEquals(Color(0xFFBA1A1A), EditorialLightColorScheme.error)
        assertEquals(Color(0xFFFFFFFF), EditorialLightColorScheme.onError)
        assertEquals(Color(0xFFFFDAD6), EditorialLightColorScheme.errorContainer)
        assertEquals(Color(0xFF93000A), EditorialLightColorScheme.onErrorContainer)
        assertEquals(Color(0xFFFAF9F6), EditorialLightColorScheme.background)
        assertEquals(Color(0xFF1B1C1A), EditorialLightColorScheme.onBackground)
        assertEquals(Color(0xFFFAF9F6), EditorialLightColorScheme.surface)
        assertEquals(Color(0xFFDBDAD7), EditorialLightColorScheme.surfaceDim)
        assertEquals(Color(0xFFFAF9F6), EditorialLightColorScheme.surfaceBright)
        assertEquals(Color(0xFFFFFFFF), EditorialLightColorScheme.surfaceContainerLowest)
        assertEquals(Color(0xFFF4F3F0), EditorialLightColorScheme.surfaceContainerLow)
        assertEquals(Color(0xFFEFEEEB), EditorialLightColorScheme.surfaceContainer)
        assertEquals(Color(0xFFE9E8E5), EditorialLightColorScheme.surfaceContainerHigh)
        assertEquals(Color(0xFFE3E2DF), EditorialLightColorScheme.surfaceContainerHighest)
        assertEquals(Color(0xFF1B1C1A), EditorialLightColorScheme.onSurface)
        assertEquals(Color(0xFFF9DCDC), EditorialLightColorScheme.surfaceVariant)
        assertEquals(Color(0xFF564242), EditorialLightColorScheme.onSurfaceVariant)
        assertEquals(Color(0xFF735C5D), EditorialLightColorScheme.outline)
        assertEquals(Color(0xFFDCC0C0), EditorialLightColorScheme.outlineVariant)
        assertEquals(Color(0xFF2F312F), EditorialLightColorScheme.inverseSurface)
        assertEquals(Color(0xFFF2F1EE), EditorialLightColorScheme.inverseOnSurface)
        assertEquals(Color(0xFFFFB3B6), EditorialLightColorScheme.inversePrimary)
        assertEquals(EditorialLightColorScheme.primary, EditorialLightColorScheme.surfaceTint)
        assertEquals(Color(0xFF000000), EditorialLightColorScheme.scrim)

        assertEquals(Color(0xFFFFB3B6), EditorialDarkColorScheme.primary)
        assertEquals(Color(0xFF630C1C), EditorialDarkColorScheme.onPrimary)
        assertEquals(Color(0xFF8C2D38), EditorialDarkColorScheme.primaryContainer)
        assertEquals(Color(0xFFFFFFFF), EditorialDarkColorScheme.onPrimaryContainer)
        assertEquals(Color(0xFF92D3BF), EditorialDarkColorScheme.secondary)
        assertEquals(Color(0xFF00382C), EditorialDarkColorScheme.onSecondary)
        assertEquals(Color(0xFF035141), EditorialDarkColorScheme.secondaryContainer)
        assertEquals(Color(0xFFAEF0DA), EditorialDarkColorScheme.onSecondaryContainer)
        assertEquals(Color(0xFF8BD6AE), EditorialDarkColorScheme.tertiary)
        assertEquals(Color(0xFF003824), EditorialDarkColorScheme.onTertiary)
        assertEquals(Color(0xFF005B3C), EditorialDarkColorScheme.tertiaryContainer)
        assertEquals(Color(0xFFFFFFFF), EditorialDarkColorScheme.onTertiaryContainer)
        assertEquals(Color(0xFFFFB4AB), EditorialDarkColorScheme.error)
        assertEquals(Color(0xFF690005), EditorialDarkColorScheme.onError)
        assertEquals(Color(0xFF93000A), EditorialDarkColorScheme.errorContainer)
        assertEquals(Color(0xFFFFDAD6), EditorialDarkColorScheme.onErrorContainer)
        assertEquals(Color(0xFF121412), EditorialDarkColorScheme.background)
        assertEquals(Color(0xFFE3E2DF), EditorialDarkColorScheme.onBackground)
        assertEquals(Color(0xFF121412), EditorialDarkColorScheme.surface)
        assertEquals(Color(0xFF121412), EditorialDarkColorScheme.surfaceDim)
        assertEquals(Color(0xFF383938), EditorialDarkColorScheme.surfaceBright)
        assertEquals(Color(0xFF0D0F0D), EditorialDarkColorScheme.surfaceContainerLowest)
        assertEquals(Color(0xFF1B1C1A), EditorialDarkColorScheme.surfaceContainerLow)
        assertEquals(Color(0xFF1F201E), EditorialDarkColorScheme.surfaceContainer)
        assertEquals(Color(0xFF292A29), EditorialDarkColorScheme.surfaceContainerHigh)
        assertEquals(Color(0xFF343533), EditorialDarkColorScheme.surfaceContainerHighest)
        assertEquals(Color(0xFFE3E2DF), EditorialDarkColorScheme.onSurface)
        assertEquals(Color(0xFF564242), EditorialDarkColorScheme.surfaceVariant)
        assertEquals(Color(0xFFDCC0C0), EditorialDarkColorScheme.onSurfaceVariant)
        assertEquals(Color(0xFFA48B8B), EditorialDarkColorScheme.outline)
        assertEquals(Color(0xFF564242), EditorialDarkColorScheme.outlineVariant)
        assertEquals(Color(0xFFE3E2DF), EditorialDarkColorScheme.inverseSurface)
        assertEquals(Color(0xFF2F312F), EditorialDarkColorScheme.inverseOnSurface)
        assertEquals(Color(0xFFA13C47), EditorialDarkColorScheme.inversePrimary)
        assertEquals(EditorialDarkColorScheme.primary, EditorialDarkColorScheme.surfaceTint)
        assertEquals(Color(0xFF000000), EditorialDarkColorScheme.scrim)

        assertEquals(MacroColors(Color(0xFF276958), Color(0xFF6D1523), Color(0xFF2F312F), Color(0xFFEFEEEB)), EditorialLightMacroColors)
        assertEquals(MacroColors(Color(0xFF92D3BF), Color(0xFFFFB3B6), Color(0xFFE3E2DF), Color(0xFF292A29)), EditorialDarkMacroColors)
        assertEquals(CornerSize(4.dp), EditorialShapes.extraSmall.topStart)
        assertEquals(CornerSize(16.dp), EditorialShapes.large.topStart)
    }

    @Test
    fun editorialTypeSpecTableMatchesSpec() {
        assertEquals(TypeScaleSpec(700, 40f, 44f, -0.75f), EditorialTypeSpecs.displayLg)
        assertEquals(TypeScaleSpec(700, 32f, 36f, -0.5f), EditorialTypeSpecs.displayLgMobile)
        assertEquals(TypeScaleSpec(700, 28f, 34f, -0.5f), EditorialTypeSpecs.headlineLg)
        assertEquals(TypeScaleSpec(600, 22f, 28f, -0.25f), EditorialTypeSpecs.headlineMd)
        assertEquals(TypeScaleSpec(600, 18f, 24f, -0.15f), EditorialTypeSpecs.headlineSm)
        assertEquals(TypeScaleSpec(400, 16f, 24f, 0f), EditorialTypeSpecs.bodyLg)
        assertEquals(TypeScaleSpec(400, 14f, 20f, 0f), EditorialTypeSpecs.bodyMd)
        assertEquals(TypeScaleSpec(400, 12f, 16f, 0.1f), EditorialTypeSpecs.bodySm)
        assertEquals(TypeScaleSpec(600, 14f, 20f, 0.1f), EditorialTypeSpecs.labelLg)
        assertEquals(TypeScaleSpec(600, 12f, 16f, 0.25f), EditorialTypeSpecs.labelMd)
        assertEquals(TypeScaleSpec(600, 11f, 14f, 0.4f), EditorialTypeSpecs.labelSm)
        assertEquals(TypeScaleSpec(700, 24f, 30f, -0.5f), EditorialTypeSpecs.monoLg)
        assertEquals(TypeScaleSpec(700, 15f, 20f, -0.2f), EditorialTypeSpecs.monoMd)
        assertEquals(TypeScaleSpec(400, 12f, 16f, 0f), EditorialTypeSpecs.monoSm)
    }

    @Test
    fun allFourThemeCombinationsResolve() {
        val lc = resolveThemePalette(ThemeMode.LIGHT, AppVisualTheme.CLASSIC)
        assertFalse(lc.isDark)
        assertSame(LightColorScheme, lc.colorScheme)
        assertSame(LightMacroColors, lc.macroColors)
        assertEquals(LightBackground, resolveThemeBackgroundColor(ThemeMode.LIGHT, AppVisualTheme.CLASSIC))

        val dc = resolveThemePalette(ThemeMode.DARK, AppVisualTheme.CLASSIC)
        assertTrue(dc.isDark)
        assertSame(DarkColorScheme, dc.colorScheme)
        assertSame(DarkMacroColors, dc.macroColors)
        assertEquals(DarkBackground, resolveThemeBackgroundColor(ThemeMode.DARK, AppVisualTheme.CLASSIC))

        val le = resolveThemePalette(ThemeMode.LIGHT, AppVisualTheme.EDITORIAL)
        assertFalse(le.isDark)
        assertSame(EditorialLightColorScheme, le.colorScheme)
        assertSame(EditorialLightMacroColors, le.macroColors)
        assertEquals(Color(0xFFFAF9F6), resolveThemeBackgroundColor(ThemeMode.LIGHT, AppVisualTheme.EDITORIAL))

        val de = resolveThemePalette(ThemeMode.DARK, AppVisualTheme.EDITORIAL)
        assertTrue(de.isDark)
        assertSame(EditorialDarkColorScheme, de.colorScheme)
        assertSame(EditorialDarkMacroColors, de.macroColors)
        assertEquals(Color(0xFF121412), resolveThemeBackgroundColor(ThemeMode.DARK, AppVisualTheme.EDITORIAL))
    }

    @Test
    fun appVisualThemeDefaultFlowIsShared() {
        val stub = object : AppSettings {
            override val themeMode: StateFlow<ThemeMode> = MutableStateFlow(ThemeMode.LIGHT)
            override fun setThemeMode(mode: ThemeMode) = Unit
            override val profileSettings: StateFlow<ProfileSettings> = MutableStateFlow(ProfileSettings())
            override fun updateProfileSettings(settings: ProfileSettings) = Unit
            override val profileSaved: StateFlow<Boolean> = MutableStateFlow(false)
            override fun setProfileSaved(saved: Boolean) = Unit
            override val firstRunDone: StateFlow<Boolean> = MutableStateFlow(false)
            override fun setFirstRunDone(done: Boolean) = Unit
            override fun isFirstRunDoneSync(): Boolean = false
            override val calorieTargetKcal: StateFlow<Double?> = MutableStateFlow(null)
            override fun setCalorieTargetKcal(target: Double?) = Unit
            override val energyMigrationPromptDone: StateFlow<Boolean> = MutableStateFlow(false)
            override fun setEnergyMigrationPromptDone(done: Boolean) = Unit
            override val foodSourceFilter: StateFlow<String> = MutableStateFlow("ALL")
            override fun setFoodSourceFilter(source: String) = Unit
            override val exerciseSourceFilter: StateFlow<String> = MutableStateFlow("ALL")
            override fun setExerciseSourceFilter(source: String) = Unit
            override val workoutsTabMode: StateFlow<WorkoutsTabMode> = MutableStateFlow(WorkoutsTabMode.LIBRARY)
            override fun setWorkoutsTabMode(mode: WorkoutsTabMode) = Unit
            override val muscleMapCollapsed: StateFlow<Boolean> = MutableStateFlow(false)
            override fun setMuscleMapCollapsed(collapsed: Boolean) = Unit
            override val onlineBarcodeLookupEnabled: StateFlow<Boolean> = MutableStateFlow(true)
            override fun setOnlineBarcodeLookupEnabled(enabled: Boolean) = Unit
        }
        val first = stub.appVisualTheme
        val second = stub.appVisualTheme
        assertSame(first, second)
        assertEquals(AppVisualTheme.CLASSIC, first.value)
        stub.setAppVisualTheme(AppVisualTheme.EDITORIAL)
        assertEquals(AppVisualTheme.CLASSIC, stub.appVisualTheme.value)
    }

    @Test
    fun muscleMapLookDefaultFlowIsShared() {
        val stub = object : AppSettings {
            override val themeMode: StateFlow<ThemeMode> = MutableStateFlow(ThemeMode.LIGHT)
            override fun setThemeMode(mode: ThemeMode) = Unit
            override val profileSettings: StateFlow<ProfileSettings> = MutableStateFlow(ProfileSettings())
            override fun updateProfileSettings(settings: ProfileSettings) = Unit
            override val profileSaved: StateFlow<Boolean> = MutableStateFlow(false)
            override fun setProfileSaved(saved: Boolean) = Unit
            override val firstRunDone: StateFlow<Boolean> = MutableStateFlow(false)
            override fun setFirstRunDone(done: Boolean) = Unit
            override fun isFirstRunDoneSync(): Boolean = false
            override val calorieTargetKcal: StateFlow<Double?> = MutableStateFlow(null)
            override fun setCalorieTargetKcal(target: Double?) = Unit
            override val energyMigrationPromptDone: StateFlow<Boolean> = MutableStateFlow(false)
            override fun setEnergyMigrationPromptDone(done: Boolean) = Unit
            override val foodSourceFilter: StateFlow<String> = MutableStateFlow("ALL")
            override fun setFoodSourceFilter(source: String) = Unit
            override val exerciseSourceFilter: StateFlow<String> = MutableStateFlow("ALL")
            override fun setExerciseSourceFilter(source: String) = Unit
            override val workoutsTabMode: StateFlow<WorkoutsTabMode> = MutableStateFlow(WorkoutsTabMode.LIBRARY)
            override fun setWorkoutsTabMode(mode: WorkoutsTabMode) = Unit
            override val muscleMapCollapsed: StateFlow<Boolean> = MutableStateFlow(false)
            override fun setMuscleMapCollapsed(collapsed: Boolean) = Unit
            override val onlineBarcodeLookupEnabled: StateFlow<Boolean> = MutableStateFlow(true)
            override fun setOnlineBarcodeLookupEnabled(enabled: Boolean) = Unit
        }
        val first = stub.muscleMapLook
        val second = stub.muscleMapLook
        assertSame(first, second)
        assertEquals(MuscleMapLook.ORIGINAL, first.value)
        assertFalse(first.value.isStudio)
        stub.setMuscleMapLook(MuscleMapLook.STUDIO)
        assertEquals(MuscleMapLook.ORIGINAL, stub.muscleMapLook.value)
        assertTrue(MuscleMapLook.STUDIO.isStudio)
    }

    @Test
    fun arabicEditorialFontMatrixAndMono() {
        for (lang in listOf("en", "ar", "ar-u-nu-latn")) {
            for (role in EditorialTypeRole.entries) {
                assertSame(
                    FontFamily.Default,
                    EditorialFontResources.selectFontFamily(AppVisualTheme.CLASSIC, lang, role)
                )
            }
            assertSame(Typography, EditorialFontResources.typographyFor(AppVisualTheme.CLASSIC, lang))
        }

        assertSame(
            EditorialFontResources.spaceGrotesk,
            EditorialFontResources.selectFontFamily(AppVisualTheme.EDITORIAL, "en", EditorialTypeRole.HEADLINE)
        )
        assertSame(
            EditorialFontResources.commissioner,
            EditorialFontResources.selectFontFamily(AppVisualTheme.EDITORIAL, "en", EditorialTypeRole.BODY)
        )
        assertSame(
            EditorialFontResources.spaceMono,
            EditorialFontResources.selectFontFamily(AppVisualTheme.EDITORIAL, "en", EditorialTypeRole.MONO)
        )
        assertSame(
            EditorialFontResources.typography,
            EditorialFontResources.typographyFor(AppVisualTheme.EDITORIAL, "en")
        )

        for (arLang in listOf("ar", "ar-u-nu-latn")) {
            assertSame(
                EditorialFontResources.notoSansArabic,
                EditorialFontResources.selectFontFamily(AppVisualTheme.EDITORIAL, arLang, EditorialTypeRole.HEADLINE)
            )
            assertSame(
                EditorialFontResources.notoSansArabic,
                EditorialFontResources.selectFontFamily(AppVisualTheme.EDITORIAL, arLang, EditorialTypeRole.BODY)
            )
            assertSame(
                EditorialFontResources.spaceMono,
                EditorialFontResources.selectFontFamily(AppVisualTheme.EDITORIAL, arLang, EditorialTypeRole.MONO)
            )
            val arType = EditorialFontResources.typographyFor(AppVisualTheme.EDITORIAL, arLang)
            assertSame(EditorialFontResources.notoSansArabic, arType.displayLarge.fontFamily)
            assertSame(EditorialFontResources.notoSansArabic, arType.headlineMedium.fontFamily)
            assertSame(EditorialFontResources.notoSansArabic, arType.titleSmall.fontFamily)
            assertSame(EditorialFontResources.notoSansArabic, arType.bodyLarge.fontFamily)
            assertSame(EditorialFontResources.notoSansArabic, arType.labelSmall.fontFamily)
            assertEquals(56.sp, arType.displayLarge.lineHeight)
            assertEquals(0.sp, arType.displayLarge.letterSpacing)
        }

        assertSame(EditorialFontResources.spaceMono, EditorialFontResources.lightLeafTokens.monoLg.fontFamily)
        assertSame(EditorialFontResources.spaceMono, EditorialFontResources.darkLeafTokens.monoSm.fontFamily)
    }

    @Test
    fun arabicEditorialTypographyRules() {
        val arType = EditorialFontResources.typographyFor(AppVisualTheme.EDITORIAL, "ar")
        val allArabicStyles = listOf(
            arType.displayLarge, arType.displayMedium, arType.displaySmall,
            arType.headlineLarge, arType.headlineMedium, arType.headlineSmall,
            arType.titleLarge, arType.titleMedium, arType.titleSmall,
            arType.bodyLarge, arType.bodyMedium, arType.bodySmall,
            arType.labelLarge, arType.labelMedium, arType.labelSmall
        )
        for (style in allArabicStyles) {
            assertEquals(0.sp, style.letterSpacing)
            assertTrue(
                "Line height ${style.lineHeight} must be >= 1.4 * fontSize ${style.fontSize}",
                style.lineHeight.value >= style.fontSize.value * 1.4f - 0.001f
            )
        }

        // English styles untouched
        val enType = EditorialFontResources.typography
        assertEquals(-0.75f.sp, enType.displayLarge.letterSpacing)
        assertEquals(44.sp, enType.displayLarge.lineHeight)
        assertEquals(40.sp, enType.displayLarge.fontSize)

        assertEquals(-0.5f.sp, enType.displayMedium.letterSpacing)
        assertEquals(36.sp, enType.displayMedium.lineHeight)
        assertEquals(32.sp, enType.displayMedium.fontSize)

        assertEquals(-0.5f.sp, enType.headlineLarge.letterSpacing)
        assertEquals(34.sp, enType.headlineLarge.lineHeight)
        assertEquals(28.sp, enType.headlineLarge.fontSize)

        assertEquals(-0.25f.sp, enType.headlineMedium.letterSpacing)
        assertEquals(28.sp, enType.headlineMedium.lineHeight)
        assertEquals(22.sp, enType.headlineMedium.fontSize)

        assertEquals(-0.15f.sp, enType.headlineSmall.letterSpacing)
        assertEquals(24.sp, enType.headlineSmall.lineHeight)
        assertEquals(18.sp, enType.headlineSmall.fontSize)

        assertEquals(0.sp, enType.bodyLarge.letterSpacing)
        assertEquals(24.sp, enType.bodyLarge.lineHeight)
        assertEquals(16.sp, enType.bodyLarge.fontSize)

        assertEquals(0.sp, enType.bodyMedium.letterSpacing)
        assertEquals(20.sp, enType.bodyMedium.lineHeight)
        assertEquals(14.sp, enType.bodyMedium.fontSize)

        assertEquals(0.1f.sp, enType.bodySmall.letterSpacing)
        assertEquals(16.sp, enType.bodySmall.lineHeight)
        assertEquals(12.sp, enType.bodySmall.fontSize)

        assertEquals(0.1f.sp, enType.labelLarge.letterSpacing)
        assertEquals(20.sp, enType.labelLarge.lineHeight)
        assertEquals(14.sp, enType.labelLarge.fontSize)

        assertEquals(0.25f.sp, enType.labelMedium.letterSpacing)
        assertEquals(16.sp, enType.labelMedium.lineHeight)
        assertEquals(12.sp, enType.labelMedium.fontSize)

        assertEquals(0.4f.sp, enType.labelSmall.letterSpacing)
        assertEquals(14.sp, enType.labelSmall.lineHeight)
        assertEquals(11.sp, enType.labelSmall.fontSize)

        // Mono styles retain spec values
        val lightLeaf = EditorialFontResources.lightLeafTokens
        assertEquals(24.sp, lightLeaf.monoLg.fontSize)
        assertEquals(30.sp, lightLeaf.monoLg.lineHeight)
        assertEquals(-0.5f.sp, lightLeaf.monoLg.letterSpacing)
        assertEquals(15.sp, lightLeaf.monoMd.fontSize)
        assertEquals(20.sp, lightLeaf.monoMd.lineHeight)
        assertEquals(-0.2f.sp, lightLeaf.monoMd.letterSpacing)
        assertEquals(12.sp, lightLeaf.monoSm.fontSize)
        assertEquals(16.sp, lightLeaf.monoSm.lineHeight)
        assertEquals(0.sp, lightLeaf.monoSm.letterSpacing)
    }

    @Test
    fun arabicFontFallbackOnLoaderError() {
        assertNull(EditorialFontResources.arabicFamilyOrNull { error("font load failed") })
        assertSame(
            FontFamily.SansSerif,
            EditorialFontResources.selectFontFamily(
                visualTheme = AppVisualTheme.EDITORIAL,
                languageTag = "ar",
                role = EditorialTypeRole.BODY,
                arabicLoader = { error("font load failed") }
            )
        )
        assertSame(
            EditorialFontResources.spaceMono,
            EditorialFontResources.selectFontFamily(
                visualTheme = AppVisualTheme.EDITORIAL,
                languageTag = "ar",
                role = EditorialTypeRole.MONO,
                arabicLoader = { error("font load failed") }
            )
        )
        val fallbackType = EditorialFontResources.typographyFor(
            visualTheme = AppVisualTheme.EDITORIAL,
            languageTag = "ar",
            arabicLoader = { error("font load failed") }
        )
        assertSame(FontFamily.SansSerif, fallbackType.displayLarge.fontFamily)
        assertSame(FontFamily.SansSerif, fallbackType.bodyMedium.fontFamily)
    }

    @Test
    fun notoSansArabicMapsMediumToRegular() {
        val family = EditorialFontResources.notoSansArabic as FontListFontFamily
        val resourceFonts = family.fonts.filterIsInstance<ResourceFont>()
        assertEquals(4, resourceFonts.size)
        val byWeight = resourceFonts.associateBy { it.weight }
        assertEquals(R.font.noto_sans_arabic_regular, byWeight.getValue(FontWeight.Normal).resId)
        assertEquals(R.font.noto_sans_arabic_regular, byWeight.getValue(FontWeight.Medium).resId)
        assertEquals(R.font.noto_sans_arabic_semibold, byWeight.getValue(FontWeight.SemiBold).resId)
        assertEquals(R.font.noto_sans_arabic_bold, byWeight.getValue(FontWeight.Bold).resId)
        assertEquals(3, resourceFonts.map { it.resId }.toSet().size)
    }
}
