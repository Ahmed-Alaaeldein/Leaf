package com.example.util

import android.content.Context
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.settings.data.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocaleWrapRobolectricTest {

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
        assertEquals("5 exercises", formatted)
        assertFalse(formatted.any { it in '\u0660'..'\u0669' })

        val englishOnAr = LocaleHelper.localized(
            context = wrapped,
            language = AppLanguage.ENGLISH,
            systemLocale = Locale("ar")
        )
        assertEquals(View.LAYOUT_DIRECTION_LTR, englishOnAr.resources.configuration.layoutDirection)
        assertEquals("5 exercises", englishOnAr.getString(R.string.exercise_count_plural, 5))
    }
}
