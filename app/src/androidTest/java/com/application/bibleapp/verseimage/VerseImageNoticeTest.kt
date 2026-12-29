package com.application.bibleapp.verseimage

import android.text.StaticLayout
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.application.bibleapp.data.model.EsvBible
import com.application.bibleapp.data.model.YouVersionBibles
import com.application.bibleapp.ui.theme.VerseImageDecoration
import com.application.bibleapp.ui.theme.VerseImageStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A verse image carries the translation's whole license notice, whatever its size (#606), measured
 * with the real fonts of the device running the test. The verses are placeholder text: licensed
 * Scripture never goes in this repo (docs/bible-licensing.md).
 */
@RunWith(AndroidJUnit4::class)
class VerseImageNoticeTest {

    /** Every licensed version's notice, and the NET Bible's, which comes from the catalog rather
     *  than the app (wording from netbible.com/copyright, checked 2026-12-28). */
    private val notices: Map<String, String> =
        YouVersionBibles.all.associate { it.abbreviation to it.notice!! } +
            (EsvBible.ABBREVIATION to EsvBible.NOTICE) +
            (
                "NET" to "The Scriptures quoted are from the NET Bible® http://netbible.com copyright ©1996, 2019 " +
                    "used with permission from Biblical Studies Press, L.L.C. All rights reserved"
                )

    private val short = listOf(VerseImageLine(1, "Placeholder words stand here in place of a verse."))

    /** As long as the editor allows, over ten verses. */
    private val long = (1..10).map { number ->
        VerseImageLine(number, "Placeholder words stand here in place of a longer verse text".take(MAX_VERSE_IMAGE_CHARS / 10).padEnd(MAX_VERSE_IMAGE_CHARS / 10, '.'))
    }

    /** One style for each way of decorating the text, and one with none. */
    private val styles = VerseImageDecoration.entries.mapNotNull { decoration ->
        VerseImageStyle.entries.firstOrNull { it.look.decoration == decoration }
    }

    /** A 16:9 phone, two tall ones, a tablet and an open foldable. */
    private val screens = listOf(1080 to 1920, 1080 to 2340, 1344 to 2992, 1600 to 2560, 2076 to 2152)

    @Test
    fun sharedImagesCarryTheWholeNotice() = forEachCase { name, content, options ->
        VerseImageFormat.entries.forEach { format ->
            check("$name $format", content.notice!!, VerseImageRenderer.measure(content, options.copy(format = format)))
        }
    }

    @Test
    fun wallpapersCarryTheWholeNotice() = forEachCase { name, content, options ->
        screens.forEach { (width, height) ->
            check(
                "$name wallpaper ${width}x$height", content.notice!!,
                VerseImageRenderer.measure(content, options, width, height, forWallpaper = true)
            )
        }
    }

    private fun forEachCase(test: (name: String, content: VerseImageContent, options: VerseImageOptions) -> Unit) {
        assertTrue(long.sumOf { it.text.length } == MAX_VERSE_IMAGE_CHARS)
        notices.forEach { (version, notice) ->
            listOf(short, long).forEach { lines ->
                listOf(null, "Verse of the Day").forEach { label ->
                    styles.forEach { style ->
                        val content = VerseImageContent(lines, "1 Thessalonians 5:1-10", version, notice, label)
                        test("$version ${lines.size} verses, label $label, $style:", content, VerseImageOptions(style = style))
                    }
                }
            }
        }
    }

    private fun check(name: String, notice: String, block: VerseImageRenderer.Block) {
        assertEquals(name, notice, block.notice!!.text.toString())
        assertWhole("$name notice", block.notice)
        assertWhole("$name verse", block.verse)
        // Everything is drawn from the block's top down, so inside its band nothing reaches the
        // edges, the mark or a wallpaper's clock.
        assertTrue("$name starts at ${block.top}, above ${block.bandTop}", block.top >= block.bandTop)
        val bottom = block.top + block.height
        assertTrue("$name ends at $bottom, below ${block.bandBottom}", bottom <= block.bandBottom)
    }

    private fun assertWhole(name: String, layout: StaticLayout) {
        (0 until layout.lineCount).forEach { assertEquals("$name is cut", 0, layout.getEllipsisCount(it)) }
        assertEquals("$name is cut", layout.text.length, layout.getLineEnd(layout.lineCount - 1))
        assertFalse("$name is cut", layout.text.endsWith("…"))
    }
}
