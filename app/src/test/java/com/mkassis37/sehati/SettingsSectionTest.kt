package com.mkassis37.sehati

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSectionTest {
    @Test
    fun settingsHubContainsElevenDistinctLocalizedSections() {
        val sections = SettingsSection.entries
        assertEquals(11, sections.size)
        assertEquals(11, sections.map { it.titleRes }.distinct().size)
        assertTrue(sections.all { it.titleRes > 0 && it.subtitleRes > 0 })
    }
}
