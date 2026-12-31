package com.application.bibleapp.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Two controls, one under the other or, with [sideBySide], in one row, centered vertically.
 *
 * An `if` between a Column and a Row builds both controls again when the phone is turned, and a text
 * field that's built again has lost the focus and its keyboard (#680). Here the same two only move.
 *
 * In a row, a control with a weight of 0 is as wide as it asks to be, and the others share the rest by
 * weight, with [spacing] between the two. Stacked, each has the whole width to itself.
 */
@Composable
fun PairLayout(
    sideBySide: Boolean,
    first: @Composable () -> Unit,
    second: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    firstWeight: Float = 1f,
    secondWeight: Float = 1f,
    spacing: Dp = 0.dp
) {
    Layout(contents = listOf(first, second), modifier = modifier) { (firsts, seconds), constraints ->
        val controls = listOf(firsts.single(), seconds.single())
        val width = constraints.maxWidth
        if (!sideBySide) {
            val stacked = Constraints(minWidth = width, maxWidth = width)
            val placeables = controls.map { it.measure(stacked) }
            layout(width, placeables.sumOf { it.height }) {
                var y = 0
                placeables.forEach {
                    it.placeRelative(0, y)
                    y += it.height
                }
            }
        } else {
            val weights = listOf(firstWeight, secondWeight)
            val gap = spacing.roundToPx()
            var left = (width - gap).coerceAtLeast(0)
            val placeables = arrayOfNulls<Placeable>(2)
            // The ones as wide as they ask first: the others get what's left.
            controls.forEachIndexed { i, control ->
                if (weights[i] == 0f) placeables[i] = control.measure(Constraints(maxWidth = left)).also { left -= it.width }
            }
            controls.forEachIndexed { i, control ->
                if (weights[i] > 0f) {
                    val share = (left * weights[i] / weights.sum()).roundToInt()
                    placeables[i] = control.measure(Constraints.fixedWidth(share))
                }
            }
            val row = placeables.filterNotNull()
            val height = row.maxOf { it.height }
            layout(width, height) {
                var x = 0
                row.forEach {
                    it.placeRelative(x, Alignment.CenterVertically.align(it.height, height))
                    x += it.width + gap
                }
            }
        }
    }
}
