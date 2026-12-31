package com.application.bibleapp.components

import android.app.Instrumentation
import androidx.compose.runtime.Composable
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.junit4.ComposeContentTestRule

/**
 * Switches a test between touch and keyboard. Buttons only take the focus outside touch mode, as
 * they do once a keyboard is used, and the switch reaches the test's window a little later: on a
 * busy emulator a Tab pressed at once skipped the buttons (#681). So this waits for it.
 *
 * Show the content inside [Content], and call [reset] after the test.
 */
class InputModeSwitch(private val instrumentation: Instrumentation, private val compose: ComposeContentTestRule) {

    private lateinit var manager: InputModeManager

    @Composable
    fun Content(content: @Composable () -> Unit) {
        manager = LocalInputModeManager.current
        content()
    }

    fun useKeyboard() = switch(touch = false)

    fun useTouch() = switch(touch = true)

    fun reset() = instrumentation.resetInTouchMode()

    private fun switch(touch: Boolean) {
        instrumentation.setInTouchMode(touch)
        val wanted = if (touch) InputMode.Touch else InputMode.Keyboard
        compose.waitUntil(timeoutMillis = 10_000) { manager.inputMode == wanted }
        compose.waitForIdle()
    }
}
