package com.application.bibleapp.data.remote

import com.application.bibleapp.data.model.BibleTranslation
import com.application.bibleapp.data.model.TextDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

/** The version picker's filters, default language and badges (#440). */
class VersionFiltersTest {

    private fun version(id: String, short: String, title: String, lang: String, code: String) =
        BibleTranslation(id, short, title, lang, code, TextDirection.LTR)

    private val bsb = version("BSB", "BSB", "Berean Standard Bible", "English", "eng")
    private val web = version("ENGWEBP", "WEB", "World English Bible", "English", "eng")
    private val rv = version("spa_rv1909", "RV1909", "Reina-Valera 1909", "Español", "spa")
    private val lbla = version("yv_lbla", "LBLA", "La Biblia de las Américas", "Español", "spa")
    private val groups = listOf(
        LanguageGroup("English", "eng", listOf(bsb, web)),
        LanguageGroup("Español", "spa", listOf(lbla, rv))
    )
    private val hasAudio: (String) -> Boolean = { it == "BSB" }
    private val onlineOnly: (String) -> Boolean = { it == "yv_lbla" }

    private fun ids(result: List<LanguageGroup>) = result.flatMap { g -> g.translations.map { it.id } }

    @Test
    fun `no filters keep everything`() {
        assertEquals(listOf("BSB", "ENGWEBP", "yv_lbla", "spa_rv1909"), ids(applyVersionFilters(groups, VersionFilters(), false, hasAudio, onlineOnly)))
    }

    @Test
    fun `the language chip narrows browsing but not searching`() {
        val spanish = VersionFilters(languageCode = "spa")
        assertEquals(listOf("yv_lbla", "spa_rv1909"), ids(applyVersionFilters(groups, spanish, false, hasAudio, onlineOnly)))
        assertEquals(4, ids(applyVersionFilters(groups, spanish, true, hasAudio, onlineOnly)).size)
    }

    @Test
    fun `audio and offline chips drop versions and empty languages`() {
        assertEquals(listOf("BSB"), ids(applyVersionFilters(groups, VersionFilters(audioOnly = true), false, hasAudio, onlineOnly)))
        assertEquals(listOf("BSB", "ENGWEBP", "spa_rv1909"), ids(applyVersionFilters(groups, VersionFilters(offlineOnly = true), false, hasAudio, onlineOnly)))
    }

    @Test
    fun `the picker opens on the app's language when the catalog has it`() {
        assertEquals("spa", defaultVersionLanguage(groups, Locale("es")))
        assertEquals("eng", defaultVersionLanguage(groups, Locale.ENGLISH))
        assertNull(defaultVersionLanguage(groups, Locale.KOREAN))
        val swahili = listOf(LanguageGroup("Kiswahili", "swh", listOf(bsb)))
        assertEquals("swh", defaultVersionLanguage(swahili, Locale("sw")))
    }

    @Test
    fun `badges use the short name, or a few letters of the id when the name is long`() {
        assertEquals("RV1909", versionBadge(rv))
        assertEquals("ENGWEBP", versionBadge(version("ENGWEBP", "World English Bible", "", "English", "eng")))
        assertEquals("World English Bible", versionTitle(web))
        assertEquals("WEB", versionTitle(version("x", "WEB", "", "English", "eng")))
    }
}
