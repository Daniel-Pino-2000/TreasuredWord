package com.application.bibleapp.data.remote

import com.application.bibleapp.data.model.BibleTranslation
import com.application.bibleapp.data.model.TextDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** The version picker's language sheet: names, search and Suggested (#485). */
class LanguageOptionsTest {

    private fun version(id: String, english: String, code: String, native: String = "") =
        BibleTranslation(id, id, id, english, code, TextDirection.LTR, languageNativeName = native)

    private val catalog = listOf(
        version("BSB", "English", "eng", "English"),
        version("WEB", "English", "eng", "English"),
        version("deu_l12", "German", "deu", "Deutsch"),
        version("spa_rv1909", "Spanish", "spa", "español"),
        version("kor_krv", "Korean", "kor", "한국어"),
        version("cmn_cu89s", "Chinese", "cmn", "中文"),
        // A catalog cached before own names were kept: the system's name is used instead.
        version("fra_lsg", "French", "fra"),
        // A language the system doesn't name: its English catalog name stands in.
        version("xyz_bible", "Xyzish", "xyz")
    )
    private val english = languageOptions(catalog, Locale.ENGLISH)

    private fun find(query: String, options: List<LanguageOption> = english) =
        options.filter { it.matches(query) }.map { it.code }

    @Test
    fun `each language is listed once with its own name, its English name and a version count`() {
        val eng = english.single { it.code == "eng" }
        assertEquals(2, eng.versionCount)
        assertFalse(eng.showsAppLanguageName)

        val deu = english.single { it.code == "deu" }
        assertEquals("Deutsch", deu.ownName)
        assertEquals("German", deu.appLanguageName)
        assertTrue(deu.showsAppLanguageName)
    }

    @Test
    fun `own names are capitalized and fall back to the system's, then the catalog's English`() {
        assertEquals("Español", english.single { it.code == "spa" }.ownName)
        assertEquals("Français", english.single { it.code == "fra" }.ownName)
        assertEquals("Xyzish", english.single { it.code == "xyz" }.ownName)
        assertEquals("Xyzish", english.single { it.code == "xyz" }.appLanguageName)
    }

    @Test
    fun `the app-language name follows the app's language`() {
        val spanish = languageOptions(catalog, Locale("es"))
        assertEquals("Alemán", spanish.single { it.code == "deu" }.appLanguageName)
        assertEquals(listOf("deu"), find("aleman", spanish))
        // The English catalog name is still searched in any app language.
        assertEquals(listOf("deu"), find("german", spanish))
    }

    @Test
    fun `a version's language line is in the app's language, or the catalog's name`() {
        val spanish = languageOptions(catalog, Locale("es"))
        fun line(id: String) = versionLanguageLine(catalog.single { it.id == id }, spanish)
        assertEquals("Inglés", line("BSB"))
        assertEquals("Alemán", line("deu_l12"))
        // The system doesn't know this code, so the catalog's name stands in.
        assertEquals("Xyzish", line("xyz_bible"))
        // Not a language of the list at all.
        assertEquals("Klingon", versionLanguageLine(version("t", "Klingon", "tlh"), spanish))
        // A download the catalog doesn't list has no language to name.
        assertEquals(null, versionLanguageLine(version("old", "", ""), spanish))
    }

    @Test
    fun `search folds accents and case and matches any of the names`() {
        assertEquals(listOf("deu"), find("deu"))
        assertEquals(listOf("deu"), find("German"))
        assertEquals(listOf("deu"), find("DEUTSCH"))
        assertEquals(listOf("spa"), find("espanol"))
        assertEquals(listOf("spa"), find("Español"))
        assertEquals(listOf("kor"), find("한국어"))
        assertEquals(listOf("kor"), find("korean"))
        assertEquals(listOf("cmn"), find("文"))
        assertEquals(english.map { it.code }, find("  "))
    }

    @Test
    fun `search matches the start of a word, not the middle`() {
        // "man" starts no word of "German"/"Deutsch".
        assertFalse("deu" in find("man"))
        assertEquals(listOf("fra"), find("fren"))
    }

    @Test
    fun `the A-Z list is sorted by own name`() {
        val names = english.map { it.ownName }
        assertEquals(listOf("Deutsch", "English", "Español", "Français"), names.take(4))
    }

    @Test
    fun `suggested keeps the given order, once each, and only catalog languages`() {
        val suggested = suggestedLanguages(english, listOf("spa", null, "eng", "spa", "zzz", "kor"))
        assertEquals(listOf("spa", "eng", "kor"), suggested.map { it.code })
    }

    @Test
    fun `a locale maps to the catalog's code, macrolanguages included`() {
        val codes = english.mapTo(HashSet()) { it.code }
        assertEquals("deu", catalogLanguageCode(codes, Locale.GERMAN))
        assertEquals("cmn", catalogLanguageCode(codes, Locale.SIMPLIFIED_CHINESE))
        assertEquals(null, catalogLanguageCode(codes, Locale.ITALIAN))
    }
}
