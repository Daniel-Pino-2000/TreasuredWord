package com.application.bibleapp.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance

/** The card Exact words' results sit on (#440). */
val ColorScheme.searchResultCard: Color get() = surfaceContainer

/**
 * Behind the searched words in a result card (#440): primaryContainer, as designed. In Ink light
 * that's a grey within a shade of the card's and, with no hue to tell them apart, the mark
 * vanished; there it's darkened a little toward primary. Text on it is onPrimaryContainer.
 */
val ColorScheme.searchMark: Color
    get() {
        val card = searchResultCard
        if (contrast(primaryContainer, card) >= MIN_MARK_CONTRAST) return primaryContainer
        return primary.copy(alpha = MARK_DARKEN).compositeOver(primaryContainer)
    }

/** Below this the mark reads as the card itself (Ink light: 1.11; the next lowest, Rose light, 1.13 with a hue). */
private const val MIN_MARK_CONTRAST = 1.12
private const val MARK_DARKEN = 0.12f

private fun contrast(a: Color, b: Color): Double {
    val la = a.luminance() + 0.05
    val lb = b.luminance() + 0.05
    return maxOf(la, lb).toDouble() / minOf(la, lb)
}
