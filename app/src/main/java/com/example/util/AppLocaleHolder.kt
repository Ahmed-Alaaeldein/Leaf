package com.example.util

import com.example.settings.data.AppLanguage
import java.util.Locale

/**
 * Single source of truth for the active UI formatting locale.
 * Updated by LocaleHelper.localized() and DefaultAppSettings.setAppLanguage()
 * from LocaleHelper.resolveLocale(...).effectiveLocale so date/time formatters
 * follow the selected app language without restarting the process or mutating Locale.setDefault().
 */
object AppLocaleHolder {
    @Volatile
    var current: Locale = Locale.getDefault()

    fun update(language: AppLanguage, systemLocale: Locale): Locale {
        val resolved = LocaleHelper.resolveLocale(language, systemLocale).effectiveLocale
        current = resolved
        return resolved
    }
}
