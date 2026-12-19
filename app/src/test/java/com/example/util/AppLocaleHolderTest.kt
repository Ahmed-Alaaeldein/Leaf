package com.example.util

import com.example.settings.data.AppLanguage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class AppLocaleHolderTest {

    private lateinit var previousLocale: Locale

    @Before
    fun setUp() {
        previousLocale = AppLocaleHolder.current
    }

    @After
    fun tearDown() {
        AppLocaleHolder.current = previousLocale
    }

    private fun hasArabicLetter(text: String): Boolean =
        text.any { it in '\u0600'..'\u06FF' }

    private fun hasArabicIndicDigit(text: String): Boolean =
        text.any { it in '\u0660'..'\u0669' || it in '\u06F0'..'\u06F9' }

    @Test
    fun holderFollowsLanguageOnArabicOs() {
        val arabicOs = Locale.forLanguageTag("ar-EG")

        assertEquals(
            "ar-u-nu-latn",
            AppLocaleHolder.update(AppLanguage.SYSTEM, arabicOs).toLanguageTag()
        )
        assertEquals("ar-u-nu-latn", AppLocaleHolder.current.toLanguageTag())

        assertEquals(
            Locale.ENGLISH,
            AppLocaleHolder.update(AppLanguage.ENGLISH, arabicOs)
        )
        assertEquals(Locale.ENGLISH, AppLocaleHolder.current)

        assertEquals(
            "ar-u-nu-latn",
            AppLocaleHolder.update(AppLanguage.ARABIC, arabicOs).toLanguageTag()
        )
        assertEquals("ar-u-nu-latn", AppLocaleHolder.current.toLanguageTag())
    }

    @Test
    fun holderFollowsLanguageOnEnglishOs() {
        val englishOs = Locale.UK

        assertEquals(englishOs, AppLocaleHolder.update(AppLanguage.SYSTEM, englishOs))
        assertEquals(englishOs, AppLocaleHolder.current)

        assertEquals(englishOs, AppLocaleHolder.update(AppLanguage.ENGLISH, englishOs))
        assertEquals(englishOs, AppLocaleHolder.current)

        assertEquals(
            "ar-u-nu-latn",
            AppLocaleHolder.update(AppLanguage.ARABIC, englishOs).toLanguageTag()
        )
        assertEquals("ar-u-nu-latn", AppLocaleHolder.current.toLanguageTag())
    }

    @Test
    fun formattedDateFollowsHolderWithAsciiDigits() {
        val date = LocalDate.of(2026, 12, 19)

        AppLocaleHolder.update(AppLanguage.ARABIC, Locale.US)
        val arabicFormatted = date.format(PinnedLocaleFormatters.dateOfPattern("EEE, MMM d, yyyy"))
        assertTrue("Expected Arabic letters in '$arabicFormatted'", hasArabicLetter(arabicFormatted))
        assertTrue("Expected ASCII day 19 in '$arabicFormatted'", arabicFormatted.contains("19"))
        assertTrue("Expected ASCII year 2026 in '$arabicFormatted'", arabicFormatted.contains("2026"))
        assertFalse("Unexpected Arabic-Indic digit in '$arabicFormatted'", hasArabicIndicDigit(arabicFormatted))

        AppLocaleHolder.update(AppLanguage.ENGLISH, Locale.US)
        val englishFormatted = date.format(PinnedLocaleFormatters.dateOfPattern("EEE, MMM d, yyyy"))
        assertTrue("Expected 'Dec' in '$englishFormatted'", englishFormatted.contains("Dec"))
        assertTrue("Expected ASCII day 19 in '$englishFormatted'", englishFormatted.contains("19"))
        assertTrue("Expected ASCII year 2026 in '$englishFormatted'", englishFormatted.contains("2026"))
        assertFalse("Unexpected Arabic letter in '$englishFormatted'", hasArabicLetter(englishFormatted))
    }
}
