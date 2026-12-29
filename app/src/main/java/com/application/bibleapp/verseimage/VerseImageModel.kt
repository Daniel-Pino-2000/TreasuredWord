package com.application.bibleapp.verseimage

import androidx.annotation.StringRes
import com.application.bibleapp.R
import com.application.bibleapp.data.model.NetBible
import com.application.bibleapp.ui.theme.VerseImageLook
import com.application.bibleapp.ui.theme.VerseImageStyle

/** One verse on a verse image: its number and text. */
data class VerseImageLine(val number: Int, val text: String)

/**
 * What a verse image shows (#254): the verses, their reference and translation, and the
 * translation's license notice when it has one (the NET Bible asks for its notice to travel with
 * the text, #98). [label] is a small heading above the verse, e.g. "Verse of the day".
 */
data class VerseImageContent(
    val lines: List<VerseImageLine>,
    val reference: String,
    val versionLabel: String,
    val notice: String? = null,
    val label: String? = null
) {
    val hasSeveralVerses: Boolean get() = lines.size > 1

    /** "John 3:16 · KJV", under the verse. */
    val creditLine: String get() = verseImageCreditLine(reference, versionLabel)

    /** Past [MAX_VERSE_IMAGE_CHARS] the text would be too small to read on a phone, so the editor
     *  offers to share it as text instead. */
    val isTooLongForImage: Boolean
        get() = lines.sumOf { it.text.length } > MAX_VERSE_IMAGE_CHARS
}

/** What opens the verse image editor: the image's content, and the same passage as text for
 *  the "share as text instead" fallback when it's too long. */
data class VerseImageRequest(val content: VerseImageContent, val shareText: String)

/** About ten average verses; at that length a square image's text is at the smallest size the
 *  renderer allows. */
const val MAX_VERSE_IMAGE_CHARS = 600

/** The NET Bible's label is in parentheses, "John 3:16 (NET)", the way its license writes it (#617). */
fun verseImageCreditLine(reference: String, versionLabel: String): String = when {
    versionLabel.isBlank() -> reference
    versionLabel == NetBible.LABEL -> "$reference ($versionLabel)"
    else -> "$reference · $versionLabel"
}

/** The image sizes, in pixels: 1080 wide like the big social apps expect. */
enum class VerseImageFormat(val width: Int, val height: Int, @StringRes val labelRes: Int) {
    SQUARE(1080, 1080, R.string.verse_image_size_square),
    PORTRAIT(1080, 1350, R.string.verse_image_size_portrait),
    STORY(1080, 1920, R.string.verse_image_size_story);

    companion object {
        fun fromStored(name: String?): VerseImageFormat = entries.firstOrNull { it.name == name } ?: SQUARE
    }
}

/**
 * How an image is drawn: the editor's choices, and Home's verse of the day card
 * ([verseOfTheDayImageOptions]). The style always starts from Settings › Image style (#597);
 * only the layout is remembered between shares (BibleRepository).
 *
 * [matchTheme] (#434) draws the app theme's look rather than [style]. The theme's look depends on
 * the theme on screen, so the screen that draws the image fills in [themeLook]
 * (`withThemeLook()`), and redraws when it changes.
 */
data class VerseImageOptions(
    val style: VerseImageStyle = VerseImageStyle.PARCHMENT,
    val matchTheme: Boolean = false,
    val themeLook: VerseImageLook? = null,
    val format: VerseImageFormat = VerseImageFormat.SQUARE,
    val showVerseNumbers: Boolean = true,
    val centered: Boolean = true,
    val showMark: Boolean = true,
    /** The content's label, e.g. "Verse of the Day" (#256), when it has one. */
    val showLabel: Boolean = true
) {
    /** What the image is drawn with: the theme's look while [matchTheme] (once a screen has filled
     *  it in), else the fixed [style]'s. */
    val look: VerseImageLook get() = themeLook?.takeIf { matchTheme } ?: style.look
}

/**
 * The largest text size from [max] down to [min], in [step]s, at which [fits] says the text fits,
 * or null if it doesn't even fit at [min]. Kept apart from the drawing so it can be unit-tested.
 */
fun fitTextSize(max: Float, min: Float, step: Float, fits: (Float) -> Boolean): Float? {
    require(step > 0f && max >= min)
    var size = max
    while (size >= min) {
        if (fits(size)) return size
        size -= step
    }
    return null
}

/** The license notice's text size on an image, at 1080 px wide, and the smallest it may shrink to
 *  when the verse needs the room (#606): its lines are never cut. */
const val NOTICE_SIZE = 26f
const val NOTICE_MIN_SIZE = 20f

/** The verse's smallest size, and the one below which the notice shrinks to give it more room. */
const val VERSE_MIN_SIZE = 30f
const val VERSE_COMFORTABLE_SIZE = 40f

/** With a notice in the way, a long passage may go a little smaller than [VERSE_MIN_SIZE] rather
 *  than lose its end. */
const val VERSE_MIN_SIZE_WITH_NOTICE = 24f

/**
 * How a verse image's text is set, in sizes for 1080 px wide: the verse's and the notice's text
 * sizes, whether the style's own quote mark or dividers are drawn around the verse, and whether a
 * wallpaper uses more of the screen than usual. Not [fits]: the verse has to be cut.
 */
data class VerseImageFit(
    val verseSize: Float,
    val noticeSize: Float = NOTICE_SIZE,
    val decorated: Boolean = true,
    val tallBand: Boolean = false,
    val fits: Boolean = true
)

/**
 * The best way to set the verse, given that the notice is always whole (#606). [fits] says whether
 * the verse fits with a given way. In order: the notice at its usual size, smaller while the verse
 * is below [VERSE_COMFORTABLE_SIZE], then without the marks around the verse, then (a wallpaper)
 * over more of the screen, then with a slightly smaller verse. Without a notice only the verse's
 * size changes, as before.
 */
fun fitVerseImage(
    maxVerseSize: Float,
    hasNotice: Boolean,
    canGrowBand: Boolean,
    fits: (VerseImageFit) -> Boolean
): VerseImageFit {
    fun fitted(way: VerseImageFit, min: Float = VERSE_MIN_SIZE): VerseImageFit? =
        fitTextSize(maxVerseSize, min, step = 2f) { fits(way.copy(verseSize = it)) }?.let { way.copy(verseSize = it) }

    val usual = VerseImageFit(maxVerseSize)
    if (!hasNotice) return fitted(usual) ?: usual.copy(verseSize = VERSE_MIN_SIZE, fits = false)

    var best: VerseImageFit? = null
    var noticeSize = NOTICE_SIZE
    while (noticeSize >= NOTICE_MIN_SIZE) {
        val candidate = fitted(usual.copy(noticeSize = noticeSize))
        // Only a larger verse is worth a smaller notice.
        if (candidate != null && candidate.verseSize > (best?.verseSize ?: 0f)) best = candidate
        if (best != null && best.verseSize >= VERSE_COMFORTABLE_SIZE) return best
        noticeSize -= 2f
    }
    best?.let { return it }

    val plain = usual.copy(noticeSize = NOTICE_MIN_SIZE, decorated = false)
    val ways = listOfNotNull(plain, plain.copy(tallBand = true).takeIf { canGrowBand })
    ways.forEach { way -> fitted(way)?.let { return it } }
    return fitted(ways.last(), VERSE_MIN_SIZE_WITH_NOTICE)
        ?: ways.last().copy(verseSize = VERSE_MIN_SIZE_WITH_NOTICE, fits = false)
}
