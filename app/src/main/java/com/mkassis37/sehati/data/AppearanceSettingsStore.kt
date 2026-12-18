package com.mkassis37.sehati.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mkassis37.sehati.ui.theme.AppearanceSettings
import com.mkassis37.sehati.ui.theme.SehatiPalette
import com.mkassis37.sehati.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.appearancePreferences by preferencesDataStore(name = "sehati_appearance")

/** Stores non-medical appearance preferences separately from the encrypted health database. */
class AppearanceSettingsStore(context: Context) {
    private val dataStore = context.applicationContext.appearancePreferences

    val settings: Flow<AppearanceSettings> = dataStore.data
        .map { preferences ->
            AppearanceSettings(
                palette = SehatiPalette.fromStoredValue(preferences[PALETTE_KEY]),
                mode = ThemeMode.fromStoredValue(preferences[MODE_KEY]),
                customPrimary = preferences[CUSTOM_PRIMARY_KEY].orEmpty(),
                customSecondary = preferences[CUSTOM_SECONDARY_KEY].orEmpty(),
                customBackground = preferences[CUSTOM_BACKGROUND_KEY].orEmpty(),
                customSurface = preferences[CUSTOM_SURFACE_KEY].orEmpty(),
                customText = preferences[CUSTOM_TEXT_KEY].orEmpty(),
                customTextSecondary = preferences[CUSTOM_TEXT_SECONDARY_KEY].orEmpty()
            )
        }
        .catch { emit(AppearanceSettings()) }

    suspend fun update(settings: AppearanceSettings) {
        dataStore.edit { preferences ->
            preferences[PALETTE_KEY] = settings.palette.name
            preferences[MODE_KEY] = settings.mode.name
            saveColor(preferences, CUSTOM_PRIMARY_KEY, settings.customPrimary)
            saveColor(preferences, CUSTOM_SECONDARY_KEY, settings.customSecondary)
            saveColor(preferences, CUSTOM_BACKGROUND_KEY, settings.customBackground)
            saveColor(preferences, CUSTOM_SURFACE_KEY, settings.customSurface)
            saveColor(preferences, CUSTOM_TEXT_KEY, settings.customText)
            saveColor(preferences, CUSTOM_TEXT_SECONDARY_KEY, settings.customTextSecondary)
        }
    }

    suspend fun updatePalette(palette: SehatiPalette) {
        dataStore.edit { preferences ->
            preferences[PALETTE_KEY] = palette.name
            listOf(CUSTOM_PRIMARY_KEY, CUSTOM_SECONDARY_KEY, CUSTOM_BACKGROUND_KEY, CUSTOM_SURFACE_KEY, CUSTOM_TEXT_KEY, CUSTOM_TEXT_SECONDARY_KEY).forEach { preferences.remove(it) }
        }
    }

    suspend fun updateCustomColors(settings: AppearanceSettings) = update(settings)

    suspend fun updateMode(mode: ThemeMode) {
        dataStore.edit { preferences -> preferences[MODE_KEY] = mode.name }
    }

    suspend fun reset() = update(AppearanceSettings())

    private fun saveColor(
        preferences: androidx.datastore.preferences.core.MutablePreferences,
        key: androidx.datastore.preferences.core.Preferences.Key<String>,
        value: String
    ) {
        if (value.matches(Regex("#[0-9A-Fa-f]{6}"))) preferences[key] = value
        else preferences.remove(key)
    }

    private companion object {
        val PALETTE_KEY = stringPreferencesKey("palette")
        val MODE_KEY = stringPreferencesKey("theme_mode")
        val CUSTOM_PRIMARY_KEY = stringPreferencesKey("custom_primary")
        val CUSTOM_SECONDARY_KEY = stringPreferencesKey("custom_secondary")
        val CUSTOM_BACKGROUND_KEY = stringPreferencesKey("custom_background")
        val CUSTOM_SURFACE_KEY = stringPreferencesKey("custom_surface")
        val CUSTOM_TEXT_KEY = stringPreferencesKey("custom_text")
        val CUSTOM_TEXT_SECONDARY_KEY = stringPreferencesKey("custom_text_secondary")
    }
}
