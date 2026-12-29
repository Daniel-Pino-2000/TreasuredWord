package com.application.bibleapp.viewmodel

import com.application.bibleapp.data.model.BibleTranslation
import com.application.bibleapp.data.model.DownloadedVersionInfo
import com.application.bibleapp.data.model.LicensedBibles
import com.application.bibleapp.data.model.NetBible
import com.application.bibleapp.data.model.TextDirection
import com.application.bibleapp.data.model.TranslationLicense
import com.application.bibleapp.data.remote.HelloAoTranslationDto
import com.application.bibleapp.data.remote.toBibleTranslation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationCreditTest {

    private val catalogLicense = TranslationLicense(url = "https://ebible.org/Scriptures/details.php?id=porbr2018")
    private val savedLicense = TranslationLicense(url = "https://ebible.org/saved")

    private val catalog = listOf(
        BibleTranslation(
            id = "por_blj",
            displayName = "BLJ",
            nativeName = "Bíblia Livre",
            languageName = "Portuguese",
            languageCode = "por",
            textDirection = TextDirection.LTR,
            license = catalogLicense
        )
    )

    @Test
    fun `the bundled KJV is credited as public domain`() {
        val credit = translationCreditFor("kjv", catalog, emptyMap())

        assertEquals("King James Version (KJV)", credit.title)
        assertTrue(credit.isBundled)
        assertNull(credit.license)
    }

    @Test
    fun `the catalog gives the full title and license`() {
        val credit = translationCreditFor("por_blj", catalog, emptyMap())

        assertEquals("Bíblia Livre (BLJ)", credit.title)
        assertEquals(catalogLicense, credit.license)
    }

    @Test
    fun `offline, the title and license saved with the download are used`() {
        val downloaded = mapOf(
            "por_blj" to DownloadedVersionInfo("por_blj", schemaVersion = 5, name = "BLJ", fullName = "Bíblia Livre", license = savedLicense)
        )

        val credit = translationCreditFor("por_blj", emptyList(), downloaded)

        assertEquals("Bíblia Livre (BLJ)", credit.title)
        assertEquals(savedLicense, credit.license)
    }

    @Test
    fun `the license saved with the download wins over the catalog's`() {
        val downloaded = mapOf("por_blj" to DownloadedVersionInfo("por_blj", schemaVersion = 5, license = savedLicense))

        assertEquals(savedLicense, translationCreditFor("por_blj", catalog, downloaded).license)
    }

    @Test
    fun `an older download without a saved license falls back to the catalog`() {
        val downloaded = mapOf("por_blj" to DownloadedVersionInfo("por_blj", schemaVersion = 5, name = "BLJ"))

        assertEquals(catalogLicense, translationCreditFor("por_blj", catalog, downloaded).license)
    }

    @Test
    fun `a title that is just the abbreviation isn't repeated`() {
        val downloaded = mapOf("twi_asa" to DownloadedVersionInfo("twi_asa", schemaVersion = 5, name = "ASA", fullName = "ASA"))

        assertEquals("ASA", translationCreditFor("twi_asa", emptyList(), downloaded).title)
    }

    /** The NET Bible's catalog entry as it is since 2026-12-28: no `license`, and no notice unless given. */
    private fun netEntry(licenseNotice: String? = null, id: String = NetBible.ID) = HelloAoTranslationDto(
        id = id, name = "NET Bible", englishName = "NET Bible", shortName = "NETB", language = "eng",
        numberOfBooks = 66, licenseUrl = "https://ebible.org/Scriptures/details.php?id=engnet",
        licenseNotice = licenseNotice
    ).toBibleTranslation()

    @Test
    fun `the NET Bible keeps its notice when the catalog sends none`() {
        val license = translationCreditFor(NetBible.ID, listOf(netEntry()), emptyMap()).license!!

        assertEquals(NetBible.NOTICE, license.notice)
        assertEquals("https://ebible.org/Scriptures/details.php?id=engnet", license.url)
    }

    @Test
    fun `the NET Bible's label links to netbible org, and only its (#617)`() {
        val net = translationCreditFor(NetBible.ID, listOf(netEntry()), emptyMap())

        assertEquals("NET Bible (NET)", net.title)
        assertEquals("NET", net.linkedLabel)
        assertEquals("https://netbible.org", net.labelUrl)
        assertEquals("https://netbible.org", LicensedBibles.publisherUrl(NetBible.ID))
        assertNull(translationCreditFor("por_blj", catalog, emptyMap()).labelUrl)
        assertNull(LicensedBibles.publisherUrl("por_blj"))
    }

    @Test
    fun `a NET Bible already downloaded gets the notice, with or without a saved license`() {
        listOf(netEntry().license, null).forEach { saved ->
            val downloaded = mapOf(NetBible.ID to DownloadedVersionInfo(NetBible.ID, schemaVersion = 5, name = "NETB", license = saved))

            assertEquals(NetBible.NOTICE, translationCreditFor(NetBible.ID, emptyList(), downloaded).license?.notice)
        }
    }

    @Test
    fun `a notice the catalog does send is used`() {
        val net = listOf(netEntry(licenseNotice = "The catalog's own notice"))
        val other = listOf(netEntry(licenseNotice = "Another Bible's notice", id = "eng_other"))

        assertEquals("The catalog's own notice", translationCreditFor(NetBible.ID, net, emptyMap()).license?.notice)
        assertEquals("Another Bible's notice", translationCreditFor("eng_other", other, emptyMap()).license?.notice)
    }

    @Test
    fun `another translation without a notice gets none`() {
        assertNull(translationCreditFor("eng_other", listOf(netEntry(id = "eng_other")), emptyMap()).license?.notice)
    }
}
