package com.application.bibleapp.components

import android.content.res.Configuration
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.application.bibleapp.ui.theme.BibleAppTheme
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.ui.theme.ThemePalette
import com.application.bibleapp.ui.theme.ThemePalettePreviewProvider

/**
 * How far a shared shimmer has swept, 0 to 1 and again, for [SearchResultPlaceholder]s (#438).
 * Null when the phone's animations are off: the placeholders then stay still.
 */
@Composable
fun rememberPlaceholderShimmer(): State<Float>? {
    if (!rememberAnimationsEnabled()) return null
    return rememberInfiniteTransition(label = "placeholder shimmer").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(SHIMMER_MILLIS, easing = LinearEasing), RepeatMode.Restart),
        label = "sweep"
    )
}

/**
 * Where a search result will be (#438): bars the height of a result's reference and text lines,
 * with the same padding and divider as the result row, so results take its place without the page
 * moving. [lines] is how many lines of verse text to suggest. Decorative: the search's progress
 * bar tells TalkBack it's searching.
 */
@Composable
fun SearchResultPlaceholder(shimmer: State<Float>?, lines: Int, modifier: Modifier = Modifier) {
    val base = MaterialTheme.colorScheme.surfaceVariant
    // The band blends the bar toward the screen's background: lighter in light themes, darker in dark ones.
    val background = MaterialTheme.colorScheme.background
    val highlight = remember(base, background) { lerp(base, background, BAND_BLEND) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { }
            .padding(horizontal = Spacing.lg, vertical = Spacing.md)
    ) {
        PlaceholderLine(MaterialTheme.typography.labelLarge, REFERENCE_WIDTH, base, highlight, shimmer)
        Column(modifier = Modifier.padding(top = Spacing.xs)) {
            repeat(lines) { index ->
                val width = if (index == lines - 1) LAST_LINE_WIDTH else 1f
                PlaceholderLine(MaterialTheme.typography.bodyLarge, width, base, highlight, shimmer)
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** How many text lines each placeholder suggests: varied, so they read as verses, not a grid. */
val SEARCH_PLACEHOLDER_LINES = listOf(2, 3, 2, 1)

/** One line of [style]'s height, with a rounded bar in it [widthFraction] wide. */
@Composable
private fun PlaceholderLine(style: TextStyle, widthFraction: Float, base: Color, highlight: Color, shimmer: State<Float>?) {
    val lineHeight: Dp = with(LocalDensity.current) { style.lineHeight.toDp() }
    Box(modifier = Modifier.fillMaxWidth().height(lineHeight), contentAlignment = Alignment.CenterStart) {
        val shape = MaterialTheme.shapes.extraSmall
        Box(
            modifier = Modifier
                .fillMaxWidth(widthFraction)
                .height(lineHeight * BAR_HEIGHT_FRACTION)
                .clip(shape)
                .drawBehind {
                    drawRect(base)
                    // Read here, in the draw phase, so the sweep redraws without recomposing.
                    val sweep = shimmer?.value ?: return@drawBehind
                    val band = BAND_WIDTH.toPx()
                    // Measured from the bar's left edge, which is the row's: every bar sweeps together.
                    val x = shimmerBandStart(sweep, rowWidth = size.width / widthFraction, band = band)
                    drawRect(
                        Brush.horizontalGradient(listOf(base, highlight, base), startX = x, endX = x + band),
                        topLeft = Offset(x, 0f),
                        size = size.copy(width = band)
                    )
                }
        )
    }
}

/**
 * The left edge of the shimmer's band for [sweep] (0 to 1): from just off the left of a row
 * [rowWidth] wide to just off its right, so it enters and leaves out of sight (#438).
 */
internal fun shimmerBandStart(sweep: Float, rowWidth: Float, band: Float): Float =
    -band + sweep * (rowWidth + band)

private const val SHIMMER_MILLIS = 1_300
private val BAND_WIDTH = 160.dp
/** How far the band's middle goes from the bar's color toward the background. */
private const val BAND_BLEND = 0.65f
private const val BAR_HEIGHT_FRACTION = 0.7f
private const val REFERENCE_WIDTH = 0.35f
private const val LAST_LINE_WIDTH = 0.6f

@Preview(name = "Light", widthDp = 360)
@Preview(name = "Dark", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SearchResultPlaceholderPreview(@PreviewParameter(ThemePalettePreviewProvider::class) palette: ThemePalette) {
    BibleAppTheme(palette = palette) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column {
                SEARCH_PLACEHOLDER_LINES.forEach { SearchResultPlaceholder(shimmer = null, lines = it) }
            }
        }
    }
}
