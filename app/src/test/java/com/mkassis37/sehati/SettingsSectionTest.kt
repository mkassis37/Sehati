package com.mkassis37.sehati

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSectionTest {
    @Test
    fun settingsHubContainsAtLeastTwelveDistinctLocalizedSectionsAndAcceptsFutureSections() {
        val sections = SettingsSection.entries

        // The current settings hub has 12 sections. Future additions are allowed
        // without changing this test; all registered sections must remain unique
        // and provide valid localized title and subtitle resources.
        assertTrue(
            "Settings hub should contain the current 12 sections or more when new sections are added",
            sections.size >= 12
        )
        assertEquals(sections.size, sections.map { it.titleRes }.distinct().size)
        assertTrue(sections.all { it.titleRes > 0 && it.subtitleRes > 0 })
    }
}
