package com.example.util

import com.example.settings.data.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class LocaleHelperTest {

    @Test
    fun systemResolvesArabicToArLatin() {
        for (sys in listOf(Locale("ar"), Locale("ar", "EG"))) {
            val res = LocaleHelper.resolveLocale(AppLanguage.SYSTEM, sys)
            assertEquals("ar", res.effectiveLanguageTag)
            assertEquals("ar-u-nu-latn", res.effectiveLocale.toLanguageTag())
            assertTrue(res.shouldWrap)
            assertTrue(res.isRtl)
        }
    }

    @Test
    fun systemResolvesEnglishUnwrapped() {
        for (sys in listOf(Locale.ENGLISH, Locale.US, Locale.UK)) {
            val res = LocaleHelper.resolveLocale(AppLanguage.SYSTEM, sys)
            assertEquals("en", res.effectiveLanguageTag)
            assertEquals(sys, res.effectiveLocale)
            assertFalse(res.shouldWrap)
            assertFalse(res.isRtl)
        }
    }

    @Test
    fun systemFallsBackFrenchToEnglish() {
        for (sys in listOf(Locale.FRENCH, Locale.forLanguageTag("fa"))) {
            val res = LocaleHelper.resolveLocale(AppLanguage.SYSTEM, sys)
            assertEquals("en", res.effectiveLanguageTag)
            assertEquals(Locale.ENGLISH, res.effectiveLocale)
            assertTrue(res.shouldWrap)
            assertFalse(res.isRtl)
        }
    }

    @Test
    fun englishChoiceMatchesSystemRule() {
        val onEnUk = LocaleHelper.resolveLocale(AppLanguage.ENGLISH, Locale.UK)
        assertEquals("en", onEnUk.effectiveLanguageTag)
        assertEquals(Locale.UK, onEnUk.effectiveLocale)
        assertFalse(onEnUk.shouldWrap)
        assertFalse(onEnUk.isRtl)

        val onAr = LocaleHelper.resolveLocale(AppLanguage.ENGLISH, Locale("ar", "EG"))
        assertEquals("en", onAr.effectiveLanguageTag)
        assertEquals(Locale.ENGLISH, onAr.effectiveLocale)
        assertTrue(onAr.shouldWrap)
        assertFalse(onAr.isRtl)

        val onFr = LocaleHelper.resolveLocale(AppLanguage.ENGLISH, Locale.FRENCH)
        assertEquals("en", onFr.effectiveLanguageTag)
        assertEquals(Locale.ENGLISH, onFr.effectiveLocale)
        assertTrue(onFr.shouldWrap)
        assertFalse(onFr.isRtl)
    }

    @Test
    fun arabicChoiceAlwaysUsesArLatin() {
        for (sys in listOf(Locale.US, Locale.UK, Locale("ar"), Locale("ar", "SA"), Locale.FRENCH)) {
            val res = LocaleHelper.resolveLocale(AppLanguage.ARABIC, sys)
            assertEquals("ar", res.effectiveLanguageTag)
            assertEquals("ar-u-nu-latn", res.effectiveLocale.toLanguageTag())
            assertTrue(res.shouldWrap)
            assertTrue(res.isRtl)
        }
    }

    @Test
    fun arLatinFormatsPercentDWithAscii() {
        val formattedArLatin = String.format(LocaleHelper.ARABIC_LOCALE, "%d %.1f", 5, 2.5)
        val formattedPlainAr = String.format(Locale("ar"), "%d %.1f", 5, 2.5)
        println("LocaleHelperTest: ar-u-nu-latn='$formattedArLatin', plain ar='$formattedPlainAr'")
        assertEquals("5 2.5", formattedArLatin)
        assertFalse(formattedArLatin.any { it in '\u0660'..'\u0669' || it == '\u066B' })
    }

    @Test
    fun selectSystemLocalePicksFirstArOrEn() {
        val ar = Locale("ar")
        val enGb = Locale.forLanguageTag("en-GB")

        assertEquals("ar", LocaleHelper.selectPreferredSystemLocale(listOf(Locale.FRENCH, ar)).language)
        assertEquals("en", LocaleHelper.selectPreferredSystemLocale(listOf(Locale.FRENCH, Locale.ENGLISH)).language)
        assertEquals(Locale.ENGLISH, LocaleHelper.selectPreferredSystemLocale(listOf(Locale.FRENCH)))
        assertEquals("ar", LocaleHelper.selectPreferredSystemLocale(listOf(ar, Locale.ENGLISH)).language)

        val pickedGb = LocaleHelper.selectPreferredSystemLocale(listOf(enGb))
        assertEquals(enGb, pickedGb)
        val resolvedGb = LocaleHelper.resolveLocale(AppLanguage.SYSTEM, pickedGb)
        assertFalse(resolvedGb.shouldWrap)
        assertEquals(enGb, resolvedGb.effectiveLocale)
    }
}
