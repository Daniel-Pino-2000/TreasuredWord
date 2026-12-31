package com.application.bibleapp.components

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import kotlin.math.abs

/**
 * A full-size page of a pager that Tab and Shift+Tab can't slide away from (#683). When a page has
 * no more controls in that direction, Compose lays out the pages beside it to look for one there,
 * and focusing what it finds scrolls the pager. Here a page off screen has nothing to find, so the
 * focus goes on to what's around the pager. Swipes and scrolls to a page work as usual.
 */
@Composable
fun PagerPage(state: PagerState, index: Int, content: @Composable () -> Unit) {
    val onScreen by remember(state, index) { derivedStateOf { state.shows(index) } }
    // The search goes through every page on that side, so they're left empty to keep it quick. Once
    // composed, the content stays until the pager drops the page and saves its state: taking it out
    // earlier would lose what was typed there.
    var composed by remember { mutableStateOf(false) }
    if (onScreen || state.isScrollInProgress) composed = true
    Layout(content = { if (composed) content() }) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            // A page the pager prepared for a swipe has its content already. The focus skips
            // whatever isn't placed.
            if (state.shows(index)) placeables.forEach { it.place(0, 0) }
        }
    }
}

private fun PagerState.shows(index: Int) = abs(index - currentPage - currentPageOffsetFraction) < 1f
