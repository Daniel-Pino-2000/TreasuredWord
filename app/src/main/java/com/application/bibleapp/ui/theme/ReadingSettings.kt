package com.application.bibleapp.ui.theme

import androidx.annotation.StringRes
import com.application.bibleapp.R

/** How prose lines up (#439). Poetry and the other marked lines keep their own alignment either way.
 *  Left is always one tap away: justified text's uneven spacing makes reading harder for many people
 *  with dyslexia (WCAG 1.4.8). */
enum class ReadingAlignment(@StringRes val labelRes: Int) {
    JUSTIFIED(R.string.reading_alignment_justified),
    LEFT(R.string.reading_alignment_left)
}

/** Line height as a multiple of the verse text's size (#439). Normal is the reader's height before
 *  these settings existed (31 sp on 18 sp, about 1.7). */
enum class ReadingLineSpacing(val multiplier: Float, @StringRes val labelRes: Int) {
    COMPACT(1.45f, R.string.reading_spacing_compact),
    NORMAL(31f / 18f, R.string.reading_spacing_normal),
    RELAXED(2f, R.string.reading_spacing_relaxed)
}

/** Paragraphs as the translation sets them, or every verse starting its own line, for study (#439). */
enum class ReadingLayout(@StringRes val labelRes: Int) {
    PARAGRAPHS(R.string.reading_layout_paragraphs),
    VERSE_PER_LINE(R.string.reading_layout_verse_per_line)
}

/** The reader's "Aa" settings (#439), also in Settings → Appearance. Text size keeps the key it had
 *  before, so nobody's size changes. */
data class ReadingSettings(
    val textScale: VerseTextScale = VerseTextScale.DEFAULT,
    val alignment: ReadingAlignment = ReadingAlignment.JUSTIFIED,
    val lineSpacing: ReadingLineSpacing = ReadingLineSpacing.NORMAL,
    val layout: ReadingLayout = ReadingLayout.PARAGRAPHS
) {
    /** What these settings save besides the text size, by preference key. */
    fun toPrefs(): Map<String, String> = mapOf(
        KEY_ALIGNMENT to alignment.name,
        KEY_LINE_SPACING to lineSpacing.name,
        KEY_LAYOUT to layout.name
    )

    companion object {
        val DEFAULT = ReadingSettings()

        const val KEY_ALIGNMENT = "reading_alignment"
        const val KEY_LINE_SPACING = "reading_line_spacing"
        const val KEY_LAYOUT = "reading_layout"

        /** Reads saved settings back; anything missing or unknown (a value from a newer version)
         *  falls back to its default. */
        fun fromPrefs(textScale: VerseTextScale, saved: (String) -> String?): ReadingSettings = ReadingSettings(
            textScale = textScale,
            alignment = enumOrDefault(saved(KEY_ALIGNMENT), DEFAULT.alignment),
            lineSpacing = enumOrDefault(saved(KEY_LINE_SPACING), DEFAULT.lineSpacing),
            layout = enumOrDefault(saved(KEY_LAYOUT), DEFAULT.layout)
        )

        private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
            enumValues<T>().firstOrNull { it.name == name } ?: default
    }
}
