package com.application.bibleapp.components

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import kotlinx.coroutines.delay

/**
 * Has TalkBack say [text] once for each new [key], without interrupting (#650). Null [key]: nothing
 * to say. [content] is what's drawn in its place (the progress bar), which TalkBack skips.
 *
 * It waits [SETTLE_MILLIS] first, so typing on, or a search that's done at once, says nothing about
 * the step in between. The gap also makes the same words heard again for another search: a live
 * region only speaks when its text changes. The text goes away once said, or it would be one more
 * stop for TalkBack before the count on the screen. Coming back from a verse says nothing again.
 */
@Composable
fun SearchAnnouncer(key: String?, text: String, modifier: Modifier = Modifier, content: @Composable () -> Unit = {}) {
    var announced by rememberSaveable { mutableStateOf<String?>(null) }
    var spoken by remember { mutableStateOf("") }
    val latestText by rememberUpdatedState(text)
    LaunchedEffect(key) {
        spoken = ""
        if (key == null) announced = null
        if (key == announced) return@LaunchedEffect
        delay(SETTLE_MILLIS)
        spoken = latestText
        announced = key
        delay(HOLD_MILLIS)
        spoken = ""
    }
    Box(
        modifier = modifier.clearAndSetSemantics {
            liveRegion = LiveRegionMode.Polite
            if (spoken.isNotEmpty()) contentDescription = spoken
        }
    ) {
        content()
    }
}

/** How long a search's outcome must stand before it's said. */
internal const val SETTLE_MILLIS = 600L

/** How long the text is there for TalkBack to pick up. */
internal const val HOLD_MILLIS = 2_000L
