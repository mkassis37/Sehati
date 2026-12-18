package com.mkassis37.sehati.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** Supported application languages. The stored value is independent from device language. */
enum class AppLanguage(val languageTag: String, val displayName: String) {
    ARABIC("ar", "العربية"),
    ENGLISH("en", "English");

    companion object {
        fun fromStoredValue(value: String?): AppLanguage =
            entries.firstOrNull { it.name == value || it.languageTag == value } ?: ENGLISH
    }
}

private val Context.languagePreferences by preferencesDataStore(name = "sehati_language")

/** Persists the user's UI language separately from medical records and appearance preferences. */
class LanguageSettingsStore(context: Context) {
    private val dataStore = context.applicationContext.languagePreferences

    val language: Flow<AppLanguage> = dataStore.data
        .map { preferences -> AppLanguage.fromStoredValue(preferences[LANGUAGE_KEY]) }
        .catch { emit(AppLanguage.ENGLISH) }

    suspend fun updateLanguage(language: AppLanguage) {
        dataStore.edit { preferences -> preferences[LANGUAGE_KEY] = language.name }
    }

    suspend fun reset() {
        dataStore.edit { preferences -> preferences.remove(LANGUAGE_KEY) }
    }

    private companion object {
        val LANGUAGE_KEY = stringPreferencesKey("app_language")
    }
}
