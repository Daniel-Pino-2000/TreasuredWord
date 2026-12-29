package com.application.bibleapp.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which leftover glide speed reaches a bottom sheet (#609). */
class RestingSheetGlidesTest {

    private var sheetOffset = 100f
    private val glides = RestingSheetGlides { sheetOffset }

    private fun drag() = glides.onPreScroll(Offset(0f, 10f), NestedScrollSource.UserInput)

    @Test
    fun `a glide over a resting sheet keeps its leftover speed from it`() = runTest {
        drag()
        assertEquals(Velocity(0f, -5_000f), glides.onPostFling(Velocity.Zero, Velocity(0f, -5_000f)))
        drag()
        assertEquals(Velocity(0f, 5_000f), glides.onPostFling(Velocity.Zero, Velocity(0f, 5_000f)))
    }

    @Test
    fun `a sheet dragged down gets the speed, so a fling dismisses it`() = runTest {
        drag()
        sheetOffset = 180f
        drag()
        assertEquals(Velocity.Zero, glides.onPostFling(Velocity.Zero, Velocity(0f, 5_000f)))
    }

    @Test
    fun `the next gesture starts from where the sheet is then`() = runTest {
        drag()
        sheetOffset = 180f
        glides.onPostFling(Velocity.Zero, Velocity(0f, 5_000f))
        sheetOffset = 100f
        drag()
        assertEquals(Velocity(0f, 5_000f), glides.onPostFling(Velocity.Zero, Velocity(0f, 5_000f)))
    }

    @Test
    fun `sideways speed and the scroll itself are left alone`() = runTest {
        assertEquals(Offset.Zero, drag())
        assertEquals(Velocity(0f, -300f), glides.onPostFling(Velocity.Zero, Velocity(700f, -300f)))
    }
}
