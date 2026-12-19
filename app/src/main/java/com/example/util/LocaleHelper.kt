package com.example.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.view.View
import com.example.settings.data.AppLanguage
import com.example.settings.data.DefaultAppSettings
import java.util.Locale

data class LocaleResolution(
    val effectiveLanguageTag: String,
    val effectiveLocale: Locale,
    val shouldWrap: Boolean,
    val isRtl: Boolean
)

/**
 * Resolves the active per-app locale via Configuration/createConfigurationContext (API 26+).
 * Arabic ALWAYS resolves to "ar-u-nu-latn" so resource %d formatters use Latin ASCII digits (0-9).
 * English on an English OS locale leaves the context unwrapped to preserve regional formatting.
 */
object LocaleHelper {

    const val TAG_ARABIC_LATIN_DIGITS = "ar-u-nu-latn"
    val ARABIC_LOCALE: Locale = Locale.forLanguageTag(TAG_ARABIC_LATIN_DIGITS)

    fun resolveLocale(language: AppLanguage, systemLocale: Locale): LocaleResolution {
        val systemIsArabic = systemLocale.language.equals("ar", ignoreCase = true)
        val systemIsEnglish = systemLocale.language.equals("en", ignoreCase = true)

        val effectiveLanguage = when (language) {
            AppLanguage.SYSTEM -> if (systemIsArabic) "ar" else "en"
            AppLanguage.ENGLISH -> "en"
            AppLanguage.ARABIC -> "ar"
        }

        if (effectiveLanguage == "ar") {
            return LocaleResolution(
                effectiveLanguageTag = "ar",
                effectiveLocale = ARABIC_LOCALE,
                shouldWrap = true,
                isRtl = true
            )
        }

        if (systemIsEnglish) {
            return LocaleResolution(
                effectiveLanguageTag = "en",
                effectiveLocale = systemLocale,
                shouldWrap = false,
                isRtl = false
            )
        }

        return LocaleResolution(
            effectiveLanguageTag = "en",
            effectiveLocale = Locale.ENGLISH,
            shouldWrap = true,
            isRtl = false
        )
    }

    fun readSavedLanguage(context: Context): AppLanguage {
        return runCatching {
            val prefs = context.getSharedPreferences(
                DefaultAppSettings.PREFS_NAME,
                Context.MODE_PRIVATE
            )
            val raw = prefs.getString(DefaultAppSettings.KEY_APP_LANGUAGE, AppLanguage.SYSTEM.name)
            AppLanguage.valueOf(raw ?: AppLanguage.SYSTEM.name)
        }.getOrDefault(AppLanguage.SYSTEM)
    }

    fun selectPreferredSystemLocale(locales: List<Locale>): Locale {
        for (locale in locales) {
            if (locale.language.equals("ar", ignoreCase = true) ||
                locale.language.equals("en", ignoreCase = true)
            ) {
                return locale
            }
        }
        return Locale.ENGLISH
    }

    fun resolveSystemLocale(context: Context): Locale {
        val sysConfig = runCatching { Resources.getSystem()?.configuration }.getOrNull()
        if (sysConfig != null) {
            return readConfigPreferredLocale(sysConfig)
        }
        return readConfigPreferredLocale(context.resources.configuration)
    }

    fun localized(
        context: Context,
        language: AppLanguage = readSavedLanguage(context),
        systemLocale: Locale = resolveSystemLocale(context)
    ): Context {
        val resolution = resolveLocale(language, systemLocale)
        AppLocaleHolder.current = resolution.effectiveLocale
        val currentLocale = readConfigLocale(context.resources.configuration)
        val currentDir = context.resources.configuration.layoutDirection

        if (!resolution.shouldWrap) {
            // If the incoming Context (e.g. cold-started Application) was previously wrapped for a
            // different language, restore the system English locale instead of keeping stale resources.
            if (currentLocale.language.equals("en", ignoreCase = true) &&
                currentDir == View.LAYOUT_DIRECTION_LTR
            ) {
                return context
            }
            val config = Configuration(context.resources.configuration)
            config.setLocale(systemLocale)
            config.setLayoutDirection(systemLocale)
            return context.createConfigurationContext(config)
        }

        val targetDir = if (resolution.isRtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        if (currentLocale == resolution.effectiveLocale && currentDir == targetDir) {
            return context
        }

        val config = Configuration(context.resources.configuration)
        config.setLocale(resolution.effectiveLocale)
        config.setLayoutDirection(resolution.effectiveLocale)
        return context.createConfigurationContext(config)
    }

    private fun readConfigPreferredLocale(configuration: Configuration): Locale {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val localeList = configuration.locales
            val locales = ArrayList<Locale>(localeList.size())
            for (i in 0 until localeList.size()) {
                localeList[i]?.let { locales.add(it) }
            }
            return selectPreferredSystemLocale(locales)
        }
        @Suppress("DEPRECATION")
        val legacy = configuration.locale
        return if (legacy != null) selectPreferredSystemLocale(listOf(legacy)) else Locale.ENGLISH
    }

    private fun readConfigLocale(configuration: Configuration): Locale {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            configuration.locales[0] ?: Locale.getDefault()
        } else {
            @Suppress("DEPRECATION")
            configuration.locale ?: Locale.getDefault()
        }
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
