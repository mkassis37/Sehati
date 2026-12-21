package com.mkassis37.sehati

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * Applies a user-selected app locale without relying on machine translation.
 * All user-facing text is supplied by Android string resources.
 */
internal object SehatiLocaleManager {
    private const val PREFS_NAME = "sehati_language"
    private const val KEY_LANGUAGE = "app_language"
    private const val DEFAULT_LANGUAGE = "ar"

    fun currentLanguage(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, DEFAULT_LANGUAGE)
            ?.takeIf { it == "ar" || it == "en" }
            ?: DEFAULT_LANGUAGE

    fun setLanguage(context: Context, languageTag: String) {
        require(languageTag == "ar" || languageTag == "en")
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE, languageTag)
            .apply()
    }

    fun isEnglish(context: Context): Boolean = currentLanguage(context) == "en"

    fun wrap(context: Context): Context {
        val locale = Locale.forLanguageTag(currentLanguage(context))
        Locale.setDefault(locale)
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(locale)
        configuration.setLayoutDirection(locale)
        return context.createConfigurationContext(configuration)
    }
}
