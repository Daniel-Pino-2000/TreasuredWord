package com.application.bibleapp.screens.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Settings' search field (#598). */
class SettingsSearchTest {

    private fun row(key: String, vararg texts: String, searchOnly: Boolean = false) =
        SettingsRow(key, texts.toList(), searchOnly) {}

    private val groups = listOf(
        SettingsGroup(null, listOf(row("account", "Account"), row("sign_out", "Sign out", searchOnly = true))),
        SettingsGroup("Look", listOf(row("theme", "Theme", "Light", "Dark"), row("spacing", "Line spacing", searchOnly = true))),
        SettingsGroup("Reminders", listOf(row("daily", "Daily verse reminder", "A verse to start your day")))
    )

    private fun shown(query: String) = filterSettings(groups, query).map { it.title to it.rows.map { row -> row.key } }

    @Test
    fun `a blank search shows the page, without the settings that are one page down`() {
        val page = listOf(null to listOf("account"), "Look" to listOf("theme"), "Reminders" to listOf("daily"))
        assertEquals(page, shown(""))
        assertEquals(page, shown("   "))
        // Nothing to search for in it either.
        assertEquals(page, shown("..."))
    }

    @Test
    fun `a search finds titles, summaries and choices, and drops the empty cards`() {
        assertEquals(listOf("Reminders" to listOf("daily")), shown("reminder"))
        assertEquals(listOf("Reminders" to listOf("daily")), shown("start"))
        assertEquals(listOf("Look" to listOf("theme")), shown("dark"))
    }

    @Test
    fun `a setting one page down is found by searching`() {
        assertEquals(listOf("Look" to listOf("spacing")), shown("line spacing"))
        assertEquals(listOf(null to listOf("sign_out")), shown("sign out"))
    }

    @Test
    fun `nothing matching leaves nothing`() {
        assertTrue(filterSettings(groups, "zebra").isEmpty())
    }

    @Test
    fun `every word must match, in any order, ignoring case and accents`() {
        assertTrue(matchesSettingsSearch(listOf("Versión de la Biblia"), "BIBLIA version"))
        assertFalse(matchesSettingsSearch(listOf("Versión de la Biblia"), "biblia tema"))
    }

    @Test
    fun `a word is found inside a compound, and in scripts without spaces`() {
        assertTrue(matchesSettingsSearch(listOf("Bibelübersetzung"), "übersetzung"))
        assertTrue(matchesSettingsSearch(listOf("每日经文壁纸"), "壁纸"))
        assertTrue(matchesSettingsSearch(listOf("매일 말씀 알림"), "알림"))
    }
}
