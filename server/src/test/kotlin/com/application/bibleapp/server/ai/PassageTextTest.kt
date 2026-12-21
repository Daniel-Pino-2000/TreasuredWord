package com.application.bibleapp.server.ai

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The reference parsing and joining behind a licensed version's passage (#383); no database. */
class PassageTextTest {

    @Test
    fun everyReferenceShapeTheContractAllowsIsParsed() {
        assertEquals(PassageText.Parsed(43, 3, null), PassageText.parse("JHN 3"))
        assertEquals(PassageText.Parsed(43, 3, setOf(16)), PassageText.parse("JHN 3:16"))
        assertEquals(PassageText.Parsed(62, 1, setOf(9)), PassageText.parse("1JN 1:9"))
        assertEquals(PassageText.Parsed(19, 119, (105..112).toSet()), PassageText.parse("PSA 119:105-112"))
        assertEquals(PassageText.Parsed(42, 12, setOf(4, 6, 7)), PassageText.parse("LUK 12:4,6-7"))
        assertEquals(PassageText.Parsed(1, 1, setOf(1)), PassageText.parse("GEN 1:1"))
        assertEquals(PassageText.Parsed(66, 22, setOf(21)), PassageText.parse("REV 22:21"))
    }

    @Test
    fun aBrokenReferenceIsNull() {
        assertNull(PassageText.parse("XYZ 3:16"))
        assertNull(PassageText.parse("JHN"))
        assertNull(PassageText.parse("JHN 3:18-16"))
        assertNull(PassageText.parse("JHN x:1"))
    }

    /** The 16 verses HelloAO's BSB leaves out (#496), each found in the KJV list. */
    private val omitted = listOf(
        "MAT 17:21", "MAT 18:11", "MAT 23:14", "MRK 7:16", "MRK 9:44", "MRK 9:46", "MRK 11:26", "MRK 15:28",
        "LUK 17:36", "LUK 23:17", "JHN 5:4", "ACT 8:37", "ACT 15:34", "ACT 24:7", "ACT 28:29", "ROM 16:24"
    )

    @Test
    fun everyVerseTheBsbLeavesOutHasItsKjvText() {
        assertEquals(16, PassageText.omittedFromBsb.size)
        for (reference in omitted) {
            val text = PassageText.omittedVerses(reference, 2_000)
            assertNotNull(text, reference)
            assertTrue(text.isNotBlank() && '\t' !in text, reference)
        }
        assertEquals(
            "For an angel went down at a certain season into the pool, and troubled the water: whosoever then first " +
                "after the troubling of the water stepped in was made whole of whatsoever disease he had.",
            PassageText.omittedVerses("JHN 5:4", 2_000)
        )
        // Two of them together, numbered as several verses are.
        assertEquals(
            "44 Where their worm dieth not, and the fire is not quenched. 46 Where their worm dieth not, and the fire is not quenched.",
            PassageText.omittedVerses("MRK 9:44,46", 2_000)
        )
    }

    @Test
    fun otherVersesAndWholeChaptersArentOmittedOnes() {
        assertNull(PassageText.omittedVerses("JHN 5:99", 2_000))
        assertNull(PassageText.omittedVerses("JHN 3:16", 2_000))
        assertNull(PassageText.omittedVerses("JHN 5", 2_000))
        assertNull(PassageText.omittedVerses("XYZ 5:4", 2_000))
    }

    @Test
    fun versesAreJoinedAsTheAppSendsThem() {
        assertEquals("For God so loved the world", PassageText.join(listOf(16 to "For God so loved the world"), 2_000))
        assertEquals("16 For God 17 For God did not", PassageText.join(listOf(16 to "For God", 17 to "For God did not"), 2_000))
        assertEquals("one two…", PassageText.join(listOf(1 to "one two three"), 10))
    }
}
