package com.example.export.domain

import android.content.Context
import android.graphics.Typeface
import android.util.Log
import androidx.core.content.res.ResourcesCompat
import com.example.R

data class PdfTypefaceSet(
    val regular: Typeface,
    val semibold: Typeface,
    val bold: Typeface
) {
    fun forRole(isBold: Boolean, textSizePt: Float): Typeface = when {
        !isBold -> regular
        textSizePt >= HEADING_SIZE_THRESHOLD_PT -> bold
        else -> semibold
    }

    companion object {
        private const val HEADING_SIZE_THRESHOLD_PT = 12f
    }
}

object PdfArabicFonts {

    const val TAG = "PdfArabicFonts"

    fun resolveEffectiveLanguage(
        requested: PdfLanguage,
        fontsAvailable: Boolean
    ): PdfLanguage {
        return if (requested == PdfLanguage.AR && !fontsAvailable) {
            PdfLanguage.EN
        } else {
            requested
        }
    }

    fun loadOrNull(context: Context): PdfTypefaceSet? {
        return try {
            val regular = ResourcesCompat.getFont(context, R.font.noto_sans_arabic_regular)
            val semibold = ResourcesCompat.getFont(context, R.font.noto_sans_arabic_semibold)
            val bold = ResourcesCompat.getFont(context, R.font.noto_sans_arabic_bold)
            if (regular == null || semibold == null || bold == null) {
                Log.w(TAG, "Noto Sans Arabic font resource returned null; falling back to English PDF.")
                null
            } else {
                PdfTypefaceSet(
                    regular = regular,
                    semibold = semibold,
                    bold = bold
                )
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to load Noto Sans Arabic fonts; falling back to English PDF.", t)
            null
        }
    }
}
