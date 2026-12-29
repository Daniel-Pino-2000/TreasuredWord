package com.application.bibleapp.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity

/**
 * Every bottom sheet in the app: Material's [ModalBottomSheet], without the taps it loses after a
 * scroll (#609). Use this one, not Material's.
 *
 * When text in a sheet stops gliding, Material settles the sheet, moved or not, and until that
 * animation ends it takes any touch as the start of a drag. The glide's leftover speed, when it
 * ran into the end of the text, kept that going for up to a second or more.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    shape: Shape = MaterialTheme.shapes.large,
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    properties: ModalBottomSheetProperties = ModalBottomSheetProperties(),
    content: @Composable ColumnScope.() -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = shape,
        scrimColor = scrimColor,
        dragHandle = dragHandle,
        properties = properties
    ) {
        val glides = remember(sheetState) { RestingSheetGlides { sheetState.requireOffset() } }
        Column(modifier = Modifier.nestedScroll(glides), content = content)
    }
}

/**
 * Keeps a glide's leftover speed from a sheet that the gesture didn't move. With no speed and no
 * distance, Material's settling spring is over at once. A sheet that was dragged still gets the
 * speed, so flinging it down dismisses it. [sheetOffset] is how far down the sheet is now.
 */
internal class RestingSheetGlides(private val sheetOffset: () -> Float) : NestedScrollConnection {
    /** Where the sheet was when the finger started scrolling; null between gestures. */
    private var offsetAtStart: Float? = null

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput && offsetAtStart == null) offsetAtStart = sheetOffset()
        return Offset.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        val resting = offsetAtStart == sheetOffset()
        offsetAtStart = null
        return if (resting) Velocity(0f, available.y) else Velocity.Zero
    }
}
