package com.application.bibleapp.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager

/**
 * For every text field that can hold more than one line: Tab and Shift+Tab on a physical keyboard
 * move the focus to the next and previous control. Compose types a tab character there instead,
 * which left no way out of the field without touching the screen (#664, #675). A `singleLine`
 * field already lets Tab through. Enter is left alone.
 *
 * It also covers controls inside the field, such as a clear button: a Tab they don't use goes up to
 * the field around them.
 */
@Composable
fun Modifier.tabMovesFocus(): Modifier {
    val focusManager = LocalFocusManager.current
    return onPreviewKeyEvent { event ->
        if (event.key != Key.Tab) return@onPreviewKeyEvent false
        if (event.type == KeyEventType.KeyDown) {
            focusManager.moveFocus(if (event.isShiftPressed) FocusDirection.Previous else FocusDirection.Next)
        }
        // The key's release too, so the field never sees half of a press.
        true
    }
}
