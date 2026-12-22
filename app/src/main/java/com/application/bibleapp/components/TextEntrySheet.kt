package com.application.bibleapp.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.application.bibleapp.ui.theme.isCompactHeight
import com.application.bibleapp.ui.theme.isKeyboardOpenOrOpening
import kotlinx.coroutines.launch

/**
 * A bottom sheet with a text field in it (#240). Back closes the keyboard first, as it does
 * everywhere else, and only the next Back closes the sheet.
 *
 * Material3 1.3's [ModalBottomSheet] takes Back ahead of the keyboard (its callback is registered
 * at overlay priority), so one Back while typing closed the keyboard *and* the sheet, losing what
 * was typed. It also slides the sheet away before calling onDismissRequest, so the note editor's
 * "Discard note?" appeared with the note already gone. The sheet's own Back handling is turned off
 * here, and a [BackHandler] inside the sheet does the same job at normal priority, behind the
 * keyboard. Swiping down and tapping outside are unchanged.
 *
 * Laid out like the app's other sheets: full height straight away and clear of the status bar.
 *
 * In landscape with the keyboard up (#498):
 * - Material3's scrim stops at the top of the keyboard (its box is `imePadding()`ed), so a
 *   keyboard that stays clear of the camera cutout left an undimmed strip of the screen beside
 *   it. [keyboardSideScrim] dims that strip too.
 * - The status bar is hidden while typing, as a landscape keyboard in full-screen mode does:
 *   otherwise a tall landscape status bar leaves the sheet under 100 dp, too little for more
 *   than a line or two of text. A swipe from the top still shows it.
 *
 * @param onBack what Back does once the keyboard is closed; by default the sheet slides away and
 *   then [onDismissRequest] runs, as Material's own Back does.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextEntrySheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    val scrimColor = BottomSheetDefaults.ScrimColor
    // Fades with the sheet, the same way Material's own scrim does.
    val scrimAlpha by animateFloatAsState(
        targetValue = if (sheetState.targetValue != SheetValue.Hidden) 1f else 0f,
        animationSpec = TweenSpec(),
        label = "keyboardSideScrim"
    )
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = MaterialTheme.shapes.large,
        // Only matters once the sheet is as tall as the window (landscape): stop below the
        // status bar instead of running the drag handle up under it.
        modifier = modifier
            .keyboardSideScrim(scrimColor) { scrimAlpha }
            .statusBarsPadding(),
        scrimColor = scrimColor,
        dragHandle = dragHandle,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false)
    ) {
        // Registered in the sheet's own window, after the sheet's always-on callback, so it
        // runs first; the keyboard's callback, added when it opens, runs before both.
        BackHandler {
            if (onBack != null) {
                onBack()
            } else {
                scope.launch { sheetState.hide() }.invokeOnCompletion {
                    if (!sheetState.isVisible) onDismissRequest()
                }
            }
        }
        HideStatusBarWhileTypingInLandscape()
        content()
    }
}

/**
 * Hides the status bar while the keyboard is open in compact height (#498), and shows it again
 * when the keyboard starts to close or the sheet goes. Runs inside the sheet's own window, which
 * has the focus (and so controls the bars) and sees the keyboard move.
 */
@Composable
private fun HideStatusBarWhileTypingInLandscape() {
    val hide = isCompactHeight() && isKeyboardOpenOrOpening()
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
    DisposableEffect(window, hide) {
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        if (hide && controller != null) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.statusBars())
        }
        onDispose { if (hide) controller?.show(WindowInsetsCompat.Type.statusBars()) }
    }
}

/**
 * Dims what Material3's scrim leaves out (#498): everything below the sheet's parent box, which
 * Material3 1.3/1.4 pad by the keyboard's height. Where the keyboard is, it draws over this
 * anyway; beside a keyboard narrower than the screen, this is the scrim. Applied first in the
 * sheet's modifier chain, so it sits outside the drag offset and the sheet's clip: it stays put
 * while the sheet is dragged and only fades with [alpha]. Nothing is drawn while the keyboard
 * is closed (the box then reaches the bottom of the window).
 */
private fun Modifier.keyboardSideScrim(color: Color, alpha: () -> Float): Modifier = this.then(
    Modifier.composed {
        // The strip in this node's own coordinates: where it starts, and the window's size.
        var stripTopLeft by remember { mutableStateOf(Offset.Zero) }
        var stripSize by remember { mutableStateOf(Size.Zero) }
        Modifier
            .onGloballyPositioned { coordinates ->
                val box = coordinates.parentLayoutCoordinates
                val root = coordinates.findRootCoordinates()
                if (box == null) return@onGloballyPositioned
                val here = coordinates.positionInWindow()
                val boxBottom = box.localToWindow(Offset(0f, box.size.height.toFloat())).y
                val windowHeight = root.size.height.toFloat()
                stripTopLeft = Offset(-here.x, boxBottom - here.y)
                stripSize = Size(root.size.width.toFloat(), (windowHeight - boxBottom).coerceAtLeast(0f))
            }
            .drawBehind {
                if (stripSize.height > 0f) {
                    drawRect(color, topLeft = stripTopLeft, size = stripSize, alpha = alpha().coerceIn(0f, 1f))
                }
            }
    }
)
