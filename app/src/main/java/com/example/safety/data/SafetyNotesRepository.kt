package com.example.safety.data

import android.content.Context
import android.util.Log
import com.example.safety.domain.SafetyNotesDocument
import com.example.safety.domain.SafetyNotesParser
import com.example.util.LocaleHelper
import java.util.concurrent.ConcurrentHashMap

interface SafetyNotesRepository {
    fun getSafetyNotes(languageTag: String = "en"): SafetyNotesDocument
    fun getSafetyNotesForCurrentLocale(): SafetyNotesDocument
    fun isSafetyNotesAvailable(): Boolean
}

class DefaultSafetyNotesRepository(
    private val context: Context,
    private val englishAssetPath: String = ASSET_SAFETY_NOTES_EN,
    private val arabicAssetPath: String = ASSET_SAFETY_NOTES_AR
) : SafetyNotesRepository {

    private val cache = ConcurrentHashMap<String, SafetyNotesDocument>()

    override fun isSafetyNotesAvailable(): Boolean {
        val doc = getSafetyNotes("en")
        return doc.nutrients.isNotEmpty() || doc.ingredients.isNotEmpty()
    }

    override fun getSafetyNotesForCurrentLocale(): SafetyNotesDocument {
        val savedLanguage = LocaleHelper.readSavedLanguage(context)
        val systemLocale = LocaleHelper.resolveSystemLocale(context)
        val effectiveTag = LocaleHelper.resolveLocale(savedLanguage, systemLocale).effectiveLanguageTag
        return getSafetyNotes(effectiveTag)
    }

    override fun getSafetyNotes(languageTag: String): SafetyNotesDocument {
        val normalizedTag = if (languageTag.lowercase().startsWith("ar")) "ar" else "en"
        cache[normalizedTag]?.let { return it }

        val loaded = if (normalizedTag == "ar") {
            loadAssetOrNull(arabicAssetPath) ?: loadEnglishFallback()
        } else {
            loadEnglishFallback()
        }
        cache.putIfAbsent(normalizedTag, loaded)
        return cache[normalizedTag] ?: loaded
    }

    private fun loadEnglishFallback(): SafetyNotesDocument {
        cache["en"]?.let { return it }
        val english = loadAssetOrNull(englishAssetPath) ?: SafetyNotesDocument.EMPTY
        if (english !== SafetyNotesDocument.EMPTY) {
            cache.putIfAbsent("en", english)
        }
        return english
    }

    private fun loadAssetOrNull(assetPath: String): SafetyNotesDocument? {
        return try {
            val json = context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
            SafetyNotesParser.parse(json)
        } catch (e: Exception) {
            if (assetPath == englishAssetPath) {
                Log.e(TAG, "Failed loading safety notes asset: $assetPath", e)
            }
            null
        }
    }

    companion object {
        private const val TAG = "SafetyNotesRepo"
        const val ASSET_SAFETY_NOTES_EN = "reference/safety_notes.json"
        const val ASSET_SAFETY_NOTES_AR = "reference/safety_notes_ar.json"
    }
}

object NoOpSafetyNotesRepository : SafetyNotesRepository {
    override fun getSafetyNotes(languageTag: String): SafetyNotesDocument = SafetyNotesDocument.EMPTY
    override fun getSafetyNotesForCurrentLocale(): SafetyNotesDocument = SafetyNotesDocument.EMPTY
    override fun isSafetyNotesAvailable(): Boolean = false
}
