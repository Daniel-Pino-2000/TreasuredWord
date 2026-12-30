package com.application.bibleapp.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import com.application.bibleapp.R
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.ui.theme.isCompactHeight

/**
 * Outlined search field. Callers filter or search as [searchText] changes; the keyboard's Search
 * key, or Enter on a physical keyboard, calls [onSearch] (e.g. to skip a debounce) and hides the
 * keyboard, and the trailing ✕ clears the text through [onTextChange].
 *
 * With [maxLines] above 1 a long query wraps instead of scrolling sideways out of sight (#443),
 * like Google's search box, and the pill becomes a rounded rectangle once the text takes more
 * than one line. In landscape it stays one line while the keyboard is up (only ~110 dp is left).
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
    onSearch: () -> Unit = {}
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val oneLine = maxLines <= 1 || (isCompactHeight() && WindowInsets.isImeVisible)
    var lineCount by remember { mutableIntStateOf(1) }
    val shape = if (!oneLine && lineCount > 1) MaterialTheme.shapes.large else RoundedCornerShape(percent = 50)

    val interactionSource = remember { MutableInteractionSource() }
    val fieldFocused by interactionSource.collectIsFocusedAsState()
    val submit = {
        onSearch()
        keyboardController?.hide()
    }
    val colors = OutlinedTextFieldDefaults.colors()
    val label: @Composable () -> Unit = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    val leadingIcon: @Composable () -> Unit = { Icon(Icons.Default.Search, contentDescription = null) }
    val trailingIcon: (@Composable () -> Unit)? = if (searchText.isNotEmpty()) {
        {
            IconButton(onClick = { onTextChange("") }) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.search_clear))
            }
        }
    } else null

    BasicTextField(
        value = searchText,
        // A search is one line: the Search key never adds a new line, and pasted ones become spaces.
        onValueChange = { onTextChange(it.replace(LINE_BREAKS, " ")) },
        modifier = modifier
            // A field that can wrap takes a physical Enter as a line break, and KeyboardActions only
            // hears the on-screen key (#651). Not while the ✕ inside the field has the focus: there
            // Enter presses the ✕.
            .onPreviewKeyEvent { event ->
                if (!fieldFocused || (event.key != Key.Enter && event.key != Key.NumPadEnter)) {
                    return@onPreviewKeyEvent false
                }
                // Once per press, however long the key is held.
                if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) submit()
                true
            }
            .fillMaxWidth()
            .padding(Spacing.sm)
            // Room for the label where it sits on the border, as OutlinedTextField leaves.
            .padding(top = Spacing.sm)
            .defaultMinSize(
                minWidth = OutlinedTextFieldDefaults.MinWidth,
                minHeight = OutlinedTextFieldDefaults.MinHeight
            ),
        textStyle = LocalTextStyle.current.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { submit() }),
        // Never toggles singleLine: that restarts the keyboard's input, which in landscape reopened
        // the keyboard as soon as it closed (#443). Only the height changes.
        singleLine = maxLines <= 1,
        maxLines = if (oneLine) 1 else maxLines,
        interactionSource = interactionSource,
        onTextLayout = { lineCount = it.lineCount },
        decorationBox = { innerTextField ->
            OutlinedTextFieldDefaults.DecorationBox(
                value = searchText,
                innerTextField = innerTextField,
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

private val LINE_BREAKS = Regex("\r\n|[\r\n]")
