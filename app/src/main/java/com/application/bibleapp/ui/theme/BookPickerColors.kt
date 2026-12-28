package com.application.bibleapp.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

/**
 * The book picker's group headings (#593): the second accent, unless it can't be read on the page
 * (Ink's is white on white and near-black on black, made for its inverted card); then primary.
 */
fun bookGroupHeadingColor(scheme: ColorScheme): Color =
    if (contrastOf(scheme.tertiary, scheme.background) >= AA_TEXT_CONTRAST) scheme.tertiary else scheme.primary

/** WCAG AA for text. */
private const val AA_TEXT_CONTRAST = 4.5
