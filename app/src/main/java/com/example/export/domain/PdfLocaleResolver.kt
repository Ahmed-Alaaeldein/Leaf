package com.example.export.domain

import android.content.Context
import android.content.res.Configuration
import com.example.settings.data.AppLanguage
import com.example.util.LocaleHelper
import java.util.Locale

enum class PdfLanguage {
    EN,
    AR
}

/**
 * Single source of truth for deciding which language a generated PDF report uses.
 * Arabic is used ONLY when the resolved app language is Arabic AND the developer
 * switch `arabic_pdf_enabled` is ON (default ON). Otherwise the PDF always resolves to English.
 */
object PdfLocaleResolver {

    const val TAG_ARABIC_LATIN_DIGITS = "ar-u-nu-latn"
    val ARABIC_PDF_LOCALE: Locale = Locale.forLanguageTag(TAG_ARABIC_LATIN_DIGITS)

    fun resolveLanguage(
        appLanguage: AppLanguage,
        systemLocale: Locale,
        arabicPdfEnabled: Boolean
    ): PdfLanguage {
        val resolvedApp = LocaleHelper.resolveLocale(appLanguage, systemLocale)
        return resolveLanguage(
            resolvedAppLanguageTag = resolvedApp.effectiveLanguageTag,
            arabicPdfEnabled = arabicPdfEnabled
        )
    }

    fun resolveLanguage(
        resolvedAppLanguageTag: String,
        arabicPdfEnabled: Boolean
    ): PdfLanguage {
        return if (resolvedAppLanguageTag.equals("ar", ignoreCase = true) && arabicPdfEnabled) {
            PdfLanguage.AR
        } else {
            PdfLanguage.EN
        }
    }

    fun createPdfResourceContext(
        baseContext: Context,
        pdfLanguage: PdfLanguage
    ): Context {
        val config = Configuration(baseContext.resources.configuration)
        val targetLocale = when (pdfLanguage) {
            PdfLanguage.AR -> ARABIC_PDF_LOCALE
            PdfLanguage.EN -> Locale.ENGLISH
        }
        config.setLocale(targetLocale)
        config.setLayoutDirection(targetLocale)
        return baseContext.createConfigurationContext(config)
    }
}
