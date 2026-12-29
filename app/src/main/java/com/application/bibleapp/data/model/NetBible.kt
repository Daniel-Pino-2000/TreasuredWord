package com.application.bibleapp.data.model

/**
 * The NET Bible (bible.helloao.org's `eng_net`), whose license asks for its copyright notice to go
 * with its text. The catalog used to send that notice and stopped (seen 2026-12-28, #608), so the
 * app keeps it, for a new download and for one saved without it.
 */
object NetBible {
    const val ID = "eng_net"

    /** The license page the catalog gives, for a copy saved before licenses were kept (#98). */
    private const val LICENSE_URL = "https://ebible.org/Scriptures/details.php?id=engnet"

    /**
     * Word for word from netbible.com/copyright (checked 2026-12-28). The page gives two wordings.
     * This is the one for a work that doesn't mark each quotation "(NET)": the app's label for this
     * Bible is the catalog's, "NETB".
     */
    const val NOTICE = "The Scriptures quoted are from the NET Bible® http://netbible.com copyright ©1996, 2019 " +
        "used with permission from Biblical Studies Press, L.L.C. All rights reserved"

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
