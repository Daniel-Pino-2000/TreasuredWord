package com.application.bibleapp.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * One line of [text], shrunk step by step until it fits its width, down to [minSize]. For
 * short labels in tight slots: with Memorize (#362) the selection toolbar has five actions and
 * Library three tabs, and a long word ("Memorize", "Markierungen") broke in the middle of itself
 * onto a second line. Drawn only once it fits, so it never flashes at the larger size first.
 *
 * [minSize] is in dp, not sp (#564): an sp floor doubles with the system font at 200%, so a long
 * German word ("Einprägen") couldn't shrink far enough and was drawn cut. A label that still
 * doesn't fit at [minSize] isn't drawn at all, so it's never cut or ellipsized; it stays in the
 * semantics tree, so TalkBack still reads it, and its icon carries it on screen.
 *
 * [ellipsizeTooLong] cuts such a label with "…" instead: for one that says something nothing else
 * on screen does, like the book in the reader's chapter pill (#691).
 */
@Composable
fun FitOnOneLineText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Center,
    minSize: Dp = 9.dp,
    ellipsizeTooLong: Boolean = false
) {
    val density = LocalDensity.current
    var fitted by remember(text, style) { mutableStateOf(style) }
    var fits by remember(text, style) { mutableStateOf(false) }
    var tooLong by remember(text, style) { mutableStateOf(false) }
    // The width the current size was fitted to: a change (rotation, a sibling's label hiding)
    // fits again from the full size, so a label shrunk or hidden in a narrow slot comes back.
    var fittedWidth by remember(text, style) { mutableIntStateOf(-1) }
    Text(
        text = text,
        style = fitted,
        maxLines = 1,
        softWrap = false,
        overflow = if (tooLong && ellipsizeTooLong) TextOverflow.Ellipsis else TextOverflow.Clip,
        textAlign = textAlign,
        modifier = modifier.drawWithContent { if (fits) drawContent() },
        onTextLayout = { result ->
            val width = result.layoutInput.constraints.maxWidth
            if (fittedWidth != -1 && width != fittedWidth && (fitted != style || tooLong)) {
                fittedWidth = width
                fits = false
                tooLong = false
                fitted = style
                return@Text
            }
            fittedWidth = width
            // Already at the smallest size and cut with "…": nothing more to try.
            if (tooLong) {
                fits = ellipsizeTooLong
                return@Text
            }
            if (!fitted.fontSize.isSp) {
                fits = true
                return@Text
            }
            val currentDp = with(density) { fitted.fontSize.toDp() }.value
            when (fitStep(result.didOverflowWidth, currentDp, minSize.value)) {
                FitStep.Shrink -> {
                    fits = false
                    fitted = fitted.copy(fontSize = fitted.fontSize * FIT_SHRINK_FACTOR, letterSpacing = 0.sp)
                }
                FitStep.Fits -> fits = true
                FitStep.TooLong -> {
                    tooLong = true
                    fits = false
                }
            }
        }
    )
}

/** Each step's size as a share of the last one's. */
internal const val FIT_SHRINK_FACTOR = 0.92f

internal enum class FitStep { Shrink, Fits, TooLong }

/**
 * What [FitOnOneLineText] does after a layout at [currentSizeDp] (the font size as drawn, in dp:
 * the system font scale already applied, nonlinear scaling included): keep it, shrink one step,
 * or give up and hide it once it's at [minSizeDp] and still too wide (#564).
 */
internal fun fitStep(overflows: Boolean, currentSizeDp: Float, minSizeDp: Float): FitStep = when {
    !overflows -> FitStep.Fits
    currentSizeDp > minSizeDp -> FitStep.Shrink
    else -> FitStep.TooLong
}
