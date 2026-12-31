package com.application.bibleapp.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.application.bibleapp.data.remote.VerseLocationDto
import kotlinx.coroutines.launch
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.ui.theme.isCompactHeight
import com.application.bibleapp.ui.theme.isKeyboardOpenOrOpening
import com.application.bibleapp.R
import com.application.bibleapp.utils.tabMovesFocus
import androidx.compose.ui.res.stringResource

/**
 * Create/edit sheet for a note — reached either from [VerseSelectionToolbar]'s Note action (a
 * new note over the current selection) or from a saved note's inline glyph in the reading view
 * (BibleText's note-glyph tap). Both the verse list and text are editable in place, per
 * server/docs/api_contract.md decision 14 — unlike a highlight, a note has no "immutable after
 * creation" restriction on which verses it covers.
 *
 * Each chip's whole tap area removes that verse (Material3's `InputChip` has one click slot, not
 * a separately-clickable trailing icon) — the trailing X is shown only as an affordance, and only
 * while more than one verse remains, since a note must cover at least one (contract decision 17).
 *
 * Opens fully expanded — the default half-expanded state left Save/Delete below the screen edge.
 * With [hasUnsavedChanges], any dismiss (swipe down, scrim tap, back) asks "Discard note?" first
 * instead of silently throwing the typed text away.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorSheet(
    verses: List<VerseLocationDto>,
    /** The covered verses' scripture text, so the note isn't written blind with the sheet
     *  covering the page — blank when it isn't loaded (e.g. a verse from another chapter). */
    verseText: String,
    text: String,
    isEditingExisting: Boolean,
    hasUnsavedChanges: Boolean,
    bookName: (Int) -> String,
    onTextChange: (String) -> Unit,
    onRemoveVerse: (VerseLocationDto) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val latestHasUnsavedChanges by rememberUpdatedState(hasUnsavedChanges)
    // Saveable so recreating the activity doesn't close it, leaving the sheet behind (#231).
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        // Blocks swipe-to-dismiss while there's something to lose; the dialog takes over.
        confirmValueChange = { target ->
            if (target == SheetValue.Hidden && latestHasUnsavedChanges) {
                showDiscardDialog = true
                false
            } else {
                true
            }
        }
    )
    val scope = rememberCoroutineScope()
    val compactHeight = isCompactHeight()

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(stringResource(R.string.note_discard_title)) },
            text = { Text(stringResource(R.string.note_discard_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    onDismiss()
                }) {
                    Text(stringResource(R.string.note_discard), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    // Back and the scrim now leave the sheet in place (#240); this only matters
                    // if a swipe left it partway down.
                    scope.launch { sheetState.show() }
                }) {
                    Text(stringResource(R.string.note_keep_editing))
                }
            }
        )
    }

    // Verse chips sit under the title in portrait; in compact height they share the title's row
    // so the note field itself still fits on screen above the pinned buttons.
    val verseChips: @Composable (Modifier) -> Unit = { modifier ->
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            modifier = modifier
        ) {
            items(verses, key = { "${it.bookId}-${it.chapter}-${it.verse}" }) { location ->
                val removable = verses.size > 1
                InputChip(
                    selected = false,
                    onClick = { if (removable) onRemoveVerse(location) },
                    label = { Text("${bookName(location.bookId)} ${location.chapter}:${location.verse}") },
                    trailingIcon = if (removable) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.note_remove_verse),
                                modifier = Modifier.size(InputChipDefaults.IconSize)
                            )
                        }
                    } else null
                )
            }
        }
    }

    val deleteFocus = remember { MovedButtonFocus() }
    val saveFocus = remember { MovedButtonFocus() }
    val actions: @Composable () -> Unit = {
        if (isEditingExisting) {
            TextButton(
                onClick = onDelete,
                interactionSource = deleteFocus.interactions,
                modifier = Modifier.focusRequester(deleteFocus.requester)
            ) {
                Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
            }
        }
        FilledTonalButton(
            onClick = onSave,
            enabled = text.isNotBlank(),
            interactionSource = saveFocus.interactions,
            modifier = Modifier.focusRequester(saveFocus.requester)
        ) {
            Text(stringResource(R.string.action_save))
        }
    }

    TextEntrySheet(
        onDismissRequest = {
            if (latestHasUnsavedChanges) showDiscardDialog = true else onDismiss()
        },
        sheetState = sheetState,
        // Every dp counts in landscape; the sheet still drags/swipes without the handle.
        dragHandle = if (compactHeight) null else ({ BottomSheetDefaults.DragHandle() }),
        // Back (once the keyboard is closed) asks first, with the sheet and the note still
        // showing, instead of sliding the note away and then asking (#240).
        onBack = {
            if (latestHasUnsavedChanges) {
                showDiscardDialog = true
            } else {
                scope.launch { sheetState.hide() }.invokeOnCompletion { if (!sheetState.isVisible) onDismiss() }
            }
        }
    ) {
        // A landscape phone with the soft keyboard up leaves the sheet as little as ~98dp (a
        // Pixel's tall landscape status bar): a 48dp title row stacked on a 56dp field doesn't
        // fit, so while typing the title row goes and Delete/Save sit beside the one-line field
        // (#23, #216). It switches as the keyboard starts to move, so the change happens during
        // the keyboard's own animation rather than as a jump after it (#239). Read here, inside
        // the sheet's window: only that window sees the keyboard move.
        val typingInCompactHeight = compactHeight && isKeyboardOpenOrOpening()
        deleteFocus.KeepWhenMoved(typingInCompactHeight)
        saveFocus.KeepWhenMoved(typingInCompactHeight)
        // While typing there, the sheet takes all the height above the keyboard straight away
        // (TextEntrySheet hides the status bar for it) and the field fills it, scrolling its own
        // text, so the sheet doesn't grow up over the top bar a line at a time (#498).
        val fillWhileTyping = if (typingInCompactHeight) Modifier.fillMaxHeight() else Modifier
        Column(
            modifier = Modifier
                .then(fillWhileTyping)
                .padding(horizontal = Spacing.xl, vertical = if (typingInCompactHeight) Spacing.xs else Spacing.sm)
                .navigationBarsPadding()
                .imePadding()
        ) {
            // In compact height Delete/Save share the title row too — a separate button row took
            // all the room the keyboard leaves, squeezing the note field out entirely. While
            // typing there, even this row doesn't fit: it's hidden (the field's own "Note" label
            // still names it) and the buttons move beside the field below (#216).
            if (!typingInCompactHeight) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = fillWhileTyping) {
                    Text(
                        text = stringResource(R.string.title_note),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (compactHeight) {
                        verseChips(Modifier.weight(1f).padding(start = Spacing.lg, end = Spacing.sm))
                        actions()
                    }
                }
            }
            // Everything below the title (and above the portrait button row) scrolls, and only
            // takes the room that's left — so Save/Delete stay pinned on screen even when the
            // whole sheet is taller than the window. While typing in compact height the field
            // alone takes that room instead: this column doesn't follow the cursor as the field
            // grows, but a height-capped field scrolls its own text to keep the cursor in view.
            // Only modifiers switch here, so the field keeps its focus (and the keyboard).
            val scrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .weight(1f, fill = typingInCompactHeight)
                    .then(if (typingInCompactHeight) Modifier else Modifier.verticalScroll(scrollState))
            ) {
                if (!compactHeight) verseChips(Modifier.padding(top = Spacing.md, bottom = Spacing.md))
                if (verseText.isNotBlank() && !typingInCompactHeight) {
                    var expanded by remember(verseText) { mutableStateOf(false) }
                    var overflows by remember(verseText) { mutableStateOf(false) }
                    Text(
                        text = verseText,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Italic
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (expanded) Int.MAX_VALUE else if (compactHeight) 1 else 4,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { layout -> if (!expanded) overflows = layout.hasVisualOverflow },
                        modifier = Modifier
                            .padding(top = if (compactHeight) Spacing.sm else 0.dp, bottom = Spacing.md)
                            .then(
                                if (overflows || expanded) Modifier.clickable { expanded = !expanded }
                                else Modifier
                            )
                    )
                }
                // The field always sits in this Row, and the buttons are added after it, so
                // showing them doesn't recreate the field (it keeps focus and the keyboard).
                Row(verticalAlignment = Alignment.CenterVertically, modifier = fillWhileTyping) {
                    NoteTextField(
                        text = text,
                        onTextChange = onTextChange,
                        minLines = when {
                            !compactHeight -> 4
                            typingInCompactHeight -> 1
                            else -> 2
                        },
                        compactPadding = typingInCompactHeight,
                        modifier = Modifier.weight(1f).then(fillWhileTyping)
                    )
                    if (typingInCompactHeight) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = Spacing.sm)
                        ) {
                            actions()
                        }
                    }
                }
            }
            if (!compactHeight) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(top = Spacing.lg)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Spacing.md, bottom = Spacing.xl),
                    horizontalArrangement = if (isEditingExisting) Arrangement.SpaceBetween else Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    actions()
                }
            }
        }
    }
}

/**
 * Keeps the focus on a button that's shown in one place while typing and in another otherwise.
 * Tab from the note to Save closes the on-screen keyboard, which moves Save to the title row in
 * landscape: that's a new button, and the focus fell back into the note (#675).
 */
private class MovedButtonFocus {
    val interactions = MutableInteractionSource()
    val requester = FocusRequester()

    @Composable
    fun KeepWhenMoved(place: Any) {
        // Read as the place changes, while the old button still has the focus.
        val focused by interactions.collectIsFocusedAsState()
        val hadFocus = focused
        LaunchedEffect(place) { if (hadFocus) requester.requestFocus() }
    }
}

/**
 * The note field: an [OutlinedTextField] whose inner padding can shrink. While typing in landscape
 * the field has only ~100 dp, and the standard 16 dp above and below the text left room for two
 * lines; 8 dp leaves room for three (#498). Built from the same pieces as [OutlinedTextField]
 * (the label's room above the border included), so it looks the same otherwise, and only the
 * padding changes when typing starts, so the field keeps its focus.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NoteTextField(
    text: String,
    onTextChange: (String) -> Unit,
    minLines: Int,
    compactPadding: Boolean,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val colors = OutlinedTextFieldDefaults.colors()
    val focused by interactionSource.collectIsFocusedAsState()
    val shape = MaterialTheme.shapes.medium
    CompositionLocalProvider(LocalTextSelectionColors provides colors.textSelectionColors) {
        BasicTextField(
            value = text,
            onValueChange = onTextChange,
            textStyle = LocalTextStyle.current.merge(
                TextStyle(color = if (focused) colors.focusedTextColor else colors.unfocusedTextColor)
            ),
            cursorBrush = SolidColor(colors.cursorColor),
            interactionSource = interactionSource,
            minLines = minLines,
            modifier = modifier
                .tabMovesFocus()
                .semantics(mergeDescendants = true) {}
                // Room for the label where it sits on the border, as OutlinedTextField leaves.
                .padding(top = with(LocalDensity.current) { MaterialTheme.typography.bodySmall.lineHeight.toDp() / 2 })
                .defaultMinSize(
                    minWidth = OutlinedTextFieldDefaults.MinWidth,
                    minHeight = OutlinedTextFieldDefaults.MinHeight
                ),
            decorationBox = { innerTextField ->
                OutlinedTextFieldDefaults.DecorationBox(
                    value = text,
                    innerTextField = innerTextField,
                    enabled = true,
                    singleLine = false,
                    visualTransformation = VisualTransformation.None,
                    interactionSource = interactionSource,
                    label = { Text(stringResource(R.string.title_note)) },
                    placeholder = { Text(stringResource(R.string.note_placeholder)) },
                    colors = colors,
                    contentPadding = if (compactPadding) {
                        OutlinedTextFieldDefaults.contentPadding(top = Spacing.sm, bottom = Spacing.sm)
                    } else {
                        OutlinedTextFieldDefaults.contentPadding()
                    },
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
