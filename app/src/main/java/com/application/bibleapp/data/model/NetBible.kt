package com.application.bibleapp.data.model

/**
 * The NET Bible (bible.helloao.org's `eng_net`), whose license asks for its copyright notice to go
 * with its text. The catalog used to send that notice and stopped (seen 2026-12-28, #608), so the
 * app keeps it, for a new download and for one saved without it.
 */
object NetBible {
    const val ID = "eng_net"

    /**
     * What the app calls this Bible, instead of the catalog's "NETB" (#617). netbible.com/copyright
     * (checked 2026-12-28), about quotations in apps: "The abbreviation (NET) must be used at the
     * end of the quotation."
     */
    const val LABEL = "NET"

    /** Where [LABEL] links: "the term NET must be hyperlinked to http://netbible.org", which serves https. */
    const val URL = "https://netbible.org"

    /** The license page the catalog gives, for a copy saved before licenses were kept (#98). */
    private const val LICENSE_URL = "https://ebible.org/Scriptures/details.php?id=engnet"

    /**
     * Word for word from netbible.com/copyright (checked 2026-12-28). This is its
     * wording for written quotations marked "(NET)", as the app's are ([LABEL], #617); the other
     * one is for audio.
     */
    const val NOTICE = "Scripture quoted by permission. Quotations designated (NET) are from the NET Bible® " +
        "copyright ©1996, 2019 by Biblical Studies Press, L.L.C. http://netbible.com All rights reserved"

    /** [LABEL] for the NET Bible, whatever the catalog or an earlier download calls it; [name] for any other. */
    fun labelFor(versionId: String, name: String): String = if (versionId == ID) LABEL else name

    /**
     * [license] as [versionId]'s text must be credited: the NET Bible always has a notice, the
     * catalog's own when it sent one. Any other translation's license is returned as it is.
     */
    fun withNotice(versionId: String, license: TranslationLicense?): TranslationLicense? {
        if (versionId != ID) return license
        val known = license ?: TranslationLicense(url = LICENSE_URL)
        return if (known.notice.isNullOrBlank()) known.copy(notice = NOTICE) else known
    }
}
