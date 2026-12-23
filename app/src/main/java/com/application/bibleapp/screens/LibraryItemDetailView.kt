package com.application.bibleapp.screens

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.application.bibleapp.components.MissingVersionBanners
import com.application.bibleapp.components.NoteEditorSheet
import com.application.bibleapp.data.model.Highlight
import com.application.bibleapp.data.model.Note
import com.application.bibleapp.data.model.sharingVersesWith
import com.application.bibleapp.data.remote.VerseLocationDto
import com.application.bibleapp.navigation.Screen
import com.application.bibleapp.ui.theme.BibleAppTheme
import com.application.bibleapp.ui.theme.ThemePalette
import com.application.bibleapp.ui.theme.ThemePalettePreviewProvider
import com.application.bibleapp.ui.theme.highlightFill
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.utils.bookNameInVersion
import com.application.bibleapp.utils.displayDate
import com.application.bibleapp.utils.verseRefsText
import com.application.bibleapp.viewmodel.BibleViewModel
import com.application.bibleapp.R
import androidx.compose.ui.res.stringResource

/**
 * One Library card's full detail — the card preview truncates the verse text to keep the list
 * scannable, so this is where the whole thing actually gets read. [onOpenInBible] is the second
 * tap the roadmap called for: the reading view itself (arming selection/opening the note editor,
 * per [BibleViewModel.openHighlightFromLibrary]/[BibleViewModel.openNoteFromLibrary]) is one tap
 * away from here, not the first thing that happens when the card itself is tapped.
 *
 * Looks [localId] back up from [BibleViewModel.libraryHighlights]/[BibleViewModel.libraryNotes] —
 * already loaded by the Library screen this was reached from — rather than carrying the whole
 * [com.application.bibleapp.data.model.Highlight]/[com.application.bibleapp.data.model.Note]
 * through the nav graph.
 *
 * Deleting here calls [onDeleted], which goes back to Library, where the snackbar's Undo puts the
 * card back in the list (#492). [onBack] is for the empty state shown when the item disappears for
 * another reason while the page is open.
 *
 * A highlight's page also lists the notes on its verses, or offers "Add a note" when there are
 * none, and cuts a long passage short with "Show all N verses" so those stay near the top (#467).
 */
@Composable
fun LibraryItemDetailView(
    bibleViewModel: BibleViewModel,
    type: String,
    localId: Long,
    modifier: Modifier = Modifier,
    onOpenInBible: () -> Unit,
    onDeleted: () -> Unit,
    onBack: () -> Unit,
    /** Opens one of the highlight's notes on its own page (#467). */
    onOpenNote: (Long) -> Unit = {}
) {
    val highlights by bibleViewModel.libraryHighlights.collectAsState()
    val notes by bibleViewModel.libraryNotes.collectAsState()
    val verseTextByKey by bibleViewModel.libraryVerseText.collectAsState()
    val bookNamesByVersion by bibleViewModel.libraryBookNames.collectAsState()
    val missingVersions by bibleViewModel.libraryMissingVersionLabels.collectAsState()
    val noteEditor by bibleViewModel.noteEditor.collectAsState()

    // The item deleted on this page, kept so the page still shows it while it slides away,
    // instead of flashing the empty state below (#492).
    var deletedHighlight by remember { mutableStateOf<Highlight?>(null) }
    var deletedNote by remember { mutableStateOf<Note?>(null) }

    val highlight = if (type == Screen.LibraryItemDetail.TYPE_HIGHLIGHT) {
        highlights.firstOrNull { it.localId == localId } ?: deletedHighlight
    } else {
        null
    }
    val note = if (type == Screen.LibraryItemDetail.TYPE_NOTE) {
        notes.firstOrNull { it.localId == localId } ?: deletedNote
    } else {
        null
    }

    if (highlight == null && note == null) {
        // Deleted on another screen or device (then synced) while this page was open (#492).
        LibraryItemGoneState(onBack = onBack, modifier = modifier)
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.xl)
    ) {
        when {
            highlight != null -> {
                val verseText = resolveVerseText(highlight.versionId, highlight.verses, verseTextByKey)
                Text(
                    // In the highlight's own translation, like its text (#54).
                    text = verseRefsText(highlight.verses) { bookNameInVersion(highlight.versionId, it, bookNamesByVersion) },
                    style = MaterialTheme.typography.headlineSmall
                )
                Row(
                    modifier = Modifier.padding(top = Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(Color(highlight.color).copy(alpha = 1f))
                    )
                    Text(
                        text = stringResource(R.string.library_highlighted_on, displayDate(highlight.createdAt)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HighlightVerseBox(
                    verseText = verseText,
                    verseCount = highlight.verses.size,
                    fill = highlightFill(highlight.color),
                    modifier = Modifier.padding(top = Spacing.lg)
                )
                MissingVersionNotice(bibleViewModel, highlight.versionId, isMissing = highlight.versionId in missingVersions)
                // The person's notes on these verses, from the already-loaded Library list (#467).
                val highlightNotes = remember(notes, highlight.verses) { notes.sharingVersesWith(highlight.verses) }
                if (highlightNotes.isNotEmpty()) {
                    HighlightNotesSection(
                        notes = highlightNotes,
                        highlightVerses = highlight.verses,
                        noteRef = { n -> verseRefsText(n.verses) { bookNameInVersion(n.versionId, it, bookNamesByVersion) } },
                        onOpenNote = onOpenNote,
                        modifier = Modifier.padding(top = Spacing.xl)
                    )
                } else {
                    OutlinedButton(
                        onClick = { bibleViewModel.openNoteEditorForVerses(highlight.versionId, highlight.verses) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = Spacing.xl)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_stylus_note),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.library_add_note),
                            modifier = Modifier.padding(start = Spacing.sm)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(Spacing.xl))
                OpenInBibleButton(onClick = onOpenInBible)
                TextButton(
                    onClick = {
                        // Once only: a second tap during the exit animation would pop Library too.
                        if (deletedHighlight == null) {
                            deletedHighlight = highlight
                            bibleViewModel.deleteLibraryHighlight(highlight)
                            onDeleted()
                        }
                    },
                    modifier = Modifier.padding(top = Spacing.sm)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.highlight_remove),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = Spacing.sm)
                    )
                }
            }

            note != null -> {
                val verseText = resolveVerseText(note.versionId, note.verses, verseTextByKey)
                Text(
                    text = verseRefsText(note.verses) { bookNameInVersion(note.versionId, it, bookNamesByVersion) },
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = stringResource(R.string.library_noted_on, displayDate(note.createdAt)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.xs)
                )
                if (verseText.isNotBlank()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = Spacing.lg),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.large
                    ) {
                        Text(
                            text = verseText,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = FontFamily.Serif,
                                fontStyle = FontStyle.Italic
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(Spacing.lg)
                        )
                    }
                }
                MissingVersionNotice(bibleViewModel, note.versionId, isMissing = note.versionId in missingVersions)
                Text(
                    text = note.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = Spacing.lg)
                )
                Spacer(modifier = Modifier.height(Spacing.xl))
                OpenInBibleButton(onClick = onOpenInBible)
                TextButton(
                    onClick = {
                        if (deletedNote == null) {
                            deletedNote = note
                            bibleViewModel.deleteLibraryNote(note)
                            onDeleted()
                        }
                    },
                    modifier = Modifier.padding(top = Spacing.sm)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.library_delete_note),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = Spacing.sm)
                    )
                }
            }
        }
    }

    // "Add a note" opened this (#467): a new note in the highlight's translation. Saving reloads
    // Library, so the note shows up under the verse at once.
    val editor = noteEditor
    if (highlight != null && editor != null && editor.existingNote == null && editor.versionId != null) {
        NoteEditorSheet(
            verses = editor.verses,
            verseText = resolveVerseText(editor.versionId, editor.verses, verseTextByKey),
            text = editor.text,
            isEditingExisting = false,
            hasUnsavedChanges = editor.hasUnsavedChanges,
            bookName = { bookNameInVersion(editor.versionId, it, bookNamesByVersion) },
            onTextChange = { bibleViewModel.updateNoteEditorText(it) },
            onRemoveVerse = { bibleViewModel.removeVerseFromNoteEditor(it) },
            onSave = { bibleViewModel.saveNoteEditor() },
            onDelete = { bibleViewModel.dismissNoteEditor() },
            onDismiss = { bibleViewModel.dismissNoteEditor() }
        )
    }
}

/** How many lines of a highlight's text show before "Show all N verses" (#467): enough to read a
 *  short passage whole, while a long one (Romans 8:28-39) leaves its notes near the top. */
private const val COLLAPSED_VERSE_LINES = 8

/** The highlight's text on its own color, cut at [COLLAPSED_VERSE_LINES] with a button to show
 *  the rest when it's longer (#467). */
@Composable
private fun HighlightVerseBox(
    verseText: String,
    verseCount: Int,
    fill: Color,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var overflows by remember(verseText) { mutableStateOf(false) }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = fill,
        shape = MaterialTheme.shapes.large
    ) {
        val showToggle = expanded || overflows
        // The button brings its own touch padding, so the box's bottom edge needs less (#467).
        Column(
            modifier = Modifier.padding(
                start = Spacing.lg,
                top = Spacing.lg,
                end = Spacing.lg,
                bottom = if (showToggle) Spacing.xs else Spacing.lg
            )
        ) {
            Text(
                text = verseText,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = if (expanded) Int.MAX_VALUE else COLLAPSED_VERSE_LINES,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!expanded) overflows = it.hasVisualOverflow }
            )
            if (showToggle) {
                TextButton(
                    onClick = { expanded = !expanded },
                    // On the highlight color, like the verse text, so it reads in every theme.
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(
                        text = if (expanded) {
                            stringResource(R.string.library_show_fewer_verses)
                        } else {
                            pluralStringResource(R.plurals.library_show_all_verses, verseCount, verseCount)
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(start = Spacing.xs)
                            .size(18.dp)
                    )
                }
            }
        }
    }
}

/** "Your notes (N)" under a highlight's verse (#467): each note cut at four lines, with its date,
 *  and its own reference when it covers different verses than the highlight. */
@Composable
private fun HighlightNotesSection(
    notes: List<Note>,
    highlightVerses: List<VerseLocationDto>,
    noteRef: @Composable (Note) -> String,
    onOpenNote: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val highlightSet = remember(highlightVerses) { highlightVerses.toSet() }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Text(
            text = stringResource(R.string.library_your_notes, notes.size),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() }
        )
        notes.forEach { note ->
            val date = displayDate(note.createdAt)
            HighlightNoteCard(
                text = note.text,
                caption = if (note.verses.toSet() == highlightSet) date else "$date · ${noteRef(note)}",
                onClick = { onOpenNote(note.localId) }
            )
        }
    }
}

/** One note under a highlight, in the Library note card's colors and icon. */
@Composable
private fun HighlightNoteCard(text: String, caption: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium),
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.md),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_stylus_note),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.xs)
                )
            }
        }
    }
}

/**
 * Centred "this item is gone" page with a way back to Library (#492). Its own composable so other
 * Library detail pages (a highlight's notes, #467) can show the same thing.
 */
@Composable
fun LibraryItemGoneState(onBack: () -> Unit, modifier: Modifier = Modifier) {
    // Centred, but still scrollable when the text is large in landscape: the column is at least
    // as tall as the page, and centres its content inside that.
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .fillMaxWidth()
                .heightIn(min = maxHeight)
                .padding(Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.md, Alignment.CenterVertically)
        ) {
            Icon(
                imageVector = Icons.Outlined.Inventory2,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = stringResource(R.string.library_item_unavailable),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.library_item_unavailable_detail),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            FilledTonalButton(onClick = onBack, modifier = Modifier.padding(top = Spacing.sm)) {
                Text(stringResource(R.string.library_back_to_library))
            }
        }
    }
}

@Preview(name = "Light", widthDp = 360, heightDp = 720)
@Preview(name = "Dark", widthDp = 360, heightDp = 720, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Landscape", widthDp = 780, heightDp = 360)
@Composable
private fun LibraryItemGoneStatePreview(@PreviewParameter(ThemePalettePreviewProvider::class) palette: ThemePalette) {
    BibleAppTheme(palette = palette) {
        Surface { LibraryItemGoneState(onBack = {}) }
    }
}

/** For an item whose translation isn't downloaded (#78): says its text above is KJV's, and offers
 *  the download, after which the real text replaces it in place. */
@Composable
private fun MissingVersionNotice(bibleViewModel: BibleViewModel, versionId: String, isMissing: Boolean) {
    if (!isMissing) return
    ShownInKjvLabel(modifier = Modifier.padding(top = Spacing.sm))
    MissingVersionBanners(
        bibleViewModel = bibleViewModel,
        versionIds = setOf(versionId),
        modifier = Modifier.padding(top = Spacing.md)
    )
}

@Composable
private fun OpenInBibleButton(onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.library_open_in_bible))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            modifier = Modifier
                .padding(start = Spacing.sm)
                .size(18.dp)
        )
    }
}
