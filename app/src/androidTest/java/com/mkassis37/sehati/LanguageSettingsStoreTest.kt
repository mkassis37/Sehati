package com.mkassis37.sehati

import androidx.test.core.app.ApplicationProvider
import com.mkassis37.sehati.data.AppLanguage
import com.mkassis37.sehati.data.LanguageSettingsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageSettingsStoreTest {
    @Test
    fun selectedLanguagePersistsAcrossStoreInstancesAndCanBeReset() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val firstStore = LanguageSettingsStore(context)

        firstStore.updateLanguage(AppLanguage.ENGLISH)

        assertEquals(AppLanguage.ENGLISH, LanguageSettingsStore(context).language.first())
        firstStore.reset()
        assertEquals(AppLanguage.ARABIC, firstStore.language.first())
    }

    @Test
    fun unknownStoredLanguageFallsBackToArabic() {
        assertEquals(AppLanguage.ARABIC, AppLanguage.fromStoredValue("unsupported"))
    }
}
