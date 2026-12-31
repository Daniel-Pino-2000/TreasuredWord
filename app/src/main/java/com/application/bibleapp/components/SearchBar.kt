package com.application.bibleapp.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.application.bibleapp.R
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.ui.theme.isCompactHeight
import com.application.bibleapp.utils.tabMovesFocus

/**
 * Outlined search field. Callers filter or search as [searchText] changes; the keyboard's Search
 * key, or Enter on a physical keyboard, calls [onSearch] (e.g. to skip a debounce) and hides the
 * keyboard, and the trailing ✕ clears the text through [onTextChange]. Tab and Shift+Tab move the
 * focus to the next and previous control, and Enter on the ✕ leaves it in the field.
 *
 * With [maxLines] above 1 a long query wraps instead of scrolling sideways out of sight (#443),
 * like Google's search box, and the pill becomes a rounded rectangle once the text takes more
 * than one line. In landscape it always stays one line, to leave the results room (#654): the
 * cursor's line while editing (only ~110 dp is left over the keyboard), and otherwise the start of
 * the text, with "…" when there's more.
 *
 * Built from [BasicTextField] + the outlined decoration rather than `OutlinedTextField`, which
 * doesn't report how many lines the text takes.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SearchBar(
    searchText: String,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(R.string.title_search),
    maxLines: Int = 1,
    verticalPadding: Dp = Spacing.sm,
    onSearch: () -> Unit = {}
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val inputModeManager = LocalInputModeManager.current
    val fieldFocus = remember { FocusRequester() }
    val landscape = isCompactHeight()
    var lineCount by remember { mutableIntStateOf(1) }
    val shape = if (maxLines > 1 && !landscape && lineCount > 1) MaterialTheme.shapes.large else RoundedCornerShape(percent = 50)

    val interactionSource = remember { MutableInteractionSource() }
    val fieldFocused by interactionSource.collectIsFocusedAsState()
    // The field keeps the focus after a search, so the focus alone doesn't mean it's being edited. A
    // physical keyboard may show no on-screen one: a tap or a key says so then, until the next search.
    val keyboardShown = WindowInsets.isImeVisible
    var touched by remember { mutableStateOf(false) }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { if (it is PressInteraction.Press) touched = true }
    }
    LaunchedEffect(keyboardShown) { if (!keyboardShown) touched = false }
    val editing = fieldFocused && (keyboardShown || touched)
    val shortened = landscape && maxLines > 1 && !editing && searchText.isNotEmpty()
    val textStyle = LocalTextStyle.current.copy(color = MaterialTheme.colorScheme.onSurface)
    val labelOverhang = with(LocalDensity.current) { 8.sp.toDp() }
    val submit = {
        touched = false
        onSearch()
        keyboardController?.hide()
    }
    val colors = OutlinedTextFieldDefaults.colors()
    val label: @Composable () -> Unit = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    val leadingIcon: @Composable () -> Unit = { Icon(Icons.Default.Search, contentDescription = null) }
    val trailingIcon: (@Composable () -> Unit)? = if (searchText.isNotEmpty()) {
        {
            val clearInteractions = remember { MutableInteractionSource() }
            val clearFocused by clearInteractions.collectIsFocusedAsState()
            IconButton(
                onClick = {
                    // The ✕ goes away with the text, and its focus would go to the first control on
                    // the screen (#676). Not after a tap: focusing the field opens the keyboard.
                    if (clearFocused && inputModeManager.inputMode == InputMode.Keyboard) fieldFocus.requestFocus()
                    onTextChange("")
                },
                interactionSource = clearInteractions
            ) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.search_clear))
            }
        }
    } else null

    // A cursor left on a later line keeps its drag handle, which under the shortened text would float
    // over the results (#680).
    val selectionColors = LocalTextSelectionColors.current
    CompositionLocalProvider(
        LocalTextSelectionColors provides if (shortened) TextSelectionColors(Color.Transparent, selectionColors.backgroundColor) else selectionColors
    ) {
        BasicTextField(
            value = searchText,
            // A search is one line: the Search key never adds a new line, and pasted ones become spaces.
            onValueChange = { onTextChange(it.replace(LINE_BREAKS, " ")) },
            modifier = modifier
                .focusRequester(fieldFocus)
                .tabMovesFocus()
                // A field that can wrap takes a physical Enter as a line break, and KeyboardActions only
                // hears the on-screen key (#651). Not while the ✕ inside the field has the focus: there
                // Enter presses the ✕.
                .onPreviewKeyEvent { event ->
                    if (!fieldFocused || (event.key != Key.Enter && event.key != Key.NumPadEnter)) {
                        // Not Back or the volume keys.
                        if (fieldFocused && event.type == KeyEventType.KeyDown && !event.nativeKeyEvent.isSystem) touched = true
                        return@onPreviewKeyEvent false
                    }
                    // Once per press, however long the key is held.
                    if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) submit()
                    true
                }
                .fillMaxWidth()
                .padding(horizontal = Spacing.sm)
                // Room for the label where it sits on the border, as OutlinedTextField leaves: its upper
                // half, which grows with the font size.
                .padding(top = maxOf(verticalPadding + Spacing.sm, labelOverhang), bottom = verticalPadding)
                .defaultMinSize(
                    minWidth = OutlinedTextFieldDefaults.MinWidth,
                    minHeight = OutlinedTextFieldDefaults.MinHeight
                ),
            textStyle = textStyle,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { submit() }),
            // Never toggles singleLine: that restarts the keyboard's input, which in landscape reopened
            // the keyboard as soon as it closed (#443). Only the height changes.
            singleLine = maxLines <= 1,
            maxLines = if (landscape && editing) 1 else maxLines,
            interactionSource = interactionSource,
            onTextLayout = { lineCount = it.lineCount },
            decorationBox = { innerTextField ->
                OutlinedTextFieldDefaults.DecorationBox(
                    value = searchText,
                    innerTextField = {
                        Box(propagateMinConstraints = true) {
                            // Under the shortened text the real one is only hidden, laid out from the same
                            // first line: a tap on a word puts the cursor there.
                            Box(
                                modifier = if (shortened) Modifier.matchParentSize().wrapContentHeight(Alignment.Top, unbounded = true).alpha(0f)
                                else Modifier,
                                propagateMinConstraints = true
                            ) { innerTextField() }
                            // TalkBack reads the field itself, with the whole text.
                            if (shortened) Text(
                                text = searchText,
                                style = textStyle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth().clearAndSetSemantics {}
                            )
                        }
                    },
                    enabled = true,
                    singleLine = maxLines <= 1,
                    visualTransformation = VisualTransformation.None,
                    interactionSource = interactionSource,
                    label = label,
                    leadingIcon = leadingIcon,
                    trailingIcon = trailingIcon,
                    colors = colors,
                    container = {
                        OutlinedTextFieldDefaults.Container(
                            enabled = true,
                            isError = false,
                            interactionSource = interactionSource,
                            colors = colors,
                            shape = shape
                        )
                    }
                )
            }
        )
    }
}

private val LINE_BREAKS = Regex("\r\n|[\r\n]")
