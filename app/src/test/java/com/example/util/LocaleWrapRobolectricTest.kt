package com.example.util

import android.content.Context
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.settings.data.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocaleWrapRobolectricTest {

    private fun hasArabicIndicDigit(text: String): Boolean =
        text.any { it in '\u0660'..'\u0669' || it in '\u06F0'..'\u06F9' }

    private fun hasArabicLetter(text: String): Boolean =
        text.any { it in '\u0600'..'\u06FF' }

    @Test
    fun arabicContextUsesRtlAndLatinArgs() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val wrapped = LocaleHelper.localized(
            context = base,
            language = AppLanguage.ARABIC,
            systemLocale = Locale.US
        )
        assertEquals(View.LAYOUT_DIRECTION_RTL, wrapped.resources.configuration.layoutDirection)
        val formatted = wrapped.getString(R.string.exercise_count_plural, 5)
        assertTrue("Expected ASCII digit 5 in '$formatted'", formatted.contains("5"))
        assertFalse("Unexpected Arabic-Indic digit in '$formatted'", hasArabicIndicDigit(formatted))
        assertTrue("Expected Arabic letters in '$formatted'", hasArabicLetter(formatted))

        val pluralTwo = wrapped.resources.getQuantityString(R.plurals.workout_exercise_count, 2, 2)
        assertTrue("Expected ASCII digit 2 in '$pluralTwo'", pluralTwo.contains("2"))
        assertFalse("Unexpected Arabic-Indic digit in '$pluralTwo'", hasArabicIndicDigit(pluralTwo))
        assertTrue("Expected Arabic letters in '$pluralTwo'", hasArabicLetter(pluralTwo))

        val pluralFew = wrapped.resources.getQuantityString(R.plurals.workout_exercise_count, 3, 3)
        assertTrue("Expected ASCII digit 3 in '$pluralFew'", pluralFew.contains("3"))
        assertFalse("Unexpected Arabic-Indic digit in '$pluralFew'", hasArabicIndicDigit(pluralFew))
        assertTrue("Expected Arabic letters in '$pluralFew'", hasArabicLetter(pluralFew))
        assertNotEquals("Expected distinct Arabic two vs few plural forms", pluralTwo, pluralFew)

        val englishOnAr = LocaleHelper.localized(
            context = wrapped,
            language = AppLanguage.ENGLISH,
            systemLocale = Locale("ar")
        )
        assertEquals(View.LAYOUT_DIRECTION_LTR, englishOnAr.resources.configuration.layoutDirection)
        assertEquals("5 exercises", englishOnAr.getString(R.string.exercise_count_plural, 5))
    }
}
