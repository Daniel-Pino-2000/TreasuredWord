package com.application.bibleapp.components

import androidx.compose.foundation.onFocusedBoundsChanged
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Around the focused link, in `primary`: what shows it on a ground as light or dark as its fill. */
private val FOCUS_RING_WIDTH = 2.dp
private val FOCUS_RING_CORNER = 4.dp

/**
 * A [Text] with links in it. Use it for every text that has any: while a keyboard's Tab is on a
 * link, that link gets a `primaryContainer` fill and a `primary` ring, so it's clear which one Enter
 * opens (#701).
 *
 * Drawn here rather than with `TextLinkStyles.focusedStyle`, which loses the mark going back:
 * Compose applies each link's change to the text as it was before any of them, so with Shift+Tab the
 * link losing the focus undid the one gaining it (TextLinkScope, still so in foundation 1.13.1).
 */
@Composable
fun LinkText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var textPlace by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var linkPlace by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val fill = MaterialTheme.colorScheme.primaryContainer
    val ring = MaterialTheme.colorScheme.primary
    Text(
        text = text,
        color = color,
        style = style,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = overflow,
        onTextLayout = { layout = it },
        // After the caller's modifier, so the drawing lines up with the text inside any padding.
        modifier = modifier
            .onFocusedBoundsChanged { linkPlace = it }
            .onPlaced { textPlace = it }
            .drawBehind {
                val focused = linkPlace?.takeIf { it.isAttached } ?: return@drawBehind
                val around = textPlace?.takeIf { it.isAttached } ?: return@drawBehind
                val lines = layout?.linkLinesAt(around.localBoundingBoxOf(focused, clipBounds = false)).orEmpty()
                val corner = CornerRadius(FOCUS_RING_CORNER.toPx())
                // All the fills first, so that one line's never covers the ring of the line above.
                lines.forEach { drawRoundRect(fill, it.topLeft, it.size, corner) }
                lines.forEach { drawRoundRect(ring, it.topLeft, it.size, corner, Stroke(FOCUS_RING_WIDTH.toPx())) }
            }
    )
}

/**
 * Where the link whose focusable box is [box] is drawn, line by line. Compose says where the focused
 * link is but not which one; its box is its selection's bounds, rounded to whole pixels.
 */
private fun TextLayoutResult.linkLinesAt(box: Rect): List<Rect> {
    if (box.isEmpty) return emptyList()
    val text = layoutInput.text
    // A text cut short with an ellipsis can end inside a link.
    val visibleEnd = getLineEnd(lineCount - 1)
    val link = text.getLinkAnnotations(0, visibleEnd)
        .map { it.start until minOf(it.end, visibleEnd) }
        .filter { !it.isEmpty() }
        .minByOrNull { getPathForRange(it.first, it.last + 1).getBounds().distanceTo(box) }
        ?: return emptyList()
    // Around the letters only: a selection also runs on to the margin where the link wraps.
    return link.filterNot { text[it].isWhitespace() }
        .groupBy { getLineForOffset(it) }
        .map { (line, letters) ->
            val boxes = letters.map { getBoundingBox(it) }
            Rect(boxes.minOf { it.left }, getLineTop(line), boxes.maxOf { it.right }, getLineBottom(line))
        }
}

private fun Rect.distanceTo(other: Rect): Float =
    abs(left - other.left) + abs(top - other.top) + abs(right - other.right) + abs(bottom - other.bottom)
