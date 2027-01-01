package com.application.bibleapp.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.application.bibleapp.R
import com.application.bibleapp.components.ChapterGrid
import com.application.bibleapp.components.SearchBar
import com.application.bibleapp.data.model.BibleBook
import com.application.bibleapp.data.model.BibleBooks
import com.application.bibleapp.data.model.BookGroup
import com.application.bibleapp.data.model.RecentPlace
import com.application.bibleapp.data.model.chapterCount
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.ui.theme.isCompactHeight
import com.application.bibleapp.utils.TextUtils.normalizeForSearch
import com.application.bibleapp.viewmodel.BibleViewModel
import kotlinx.coroutines.flow.first

/** One line of the book list: a testament's sticky header, a group heading, or a book. */
private sealed interface BookListEntry {
    val key: String

    data class Testament(val old: Boolean, val bookCount: Int) : BookListEntry {
        override val key = if (old) "testament_old" else "testament_new"
    }

    /** [first] in its testament: the testament header's own line is already above it. */
    data class Group(val group: BookGroup, val first: Boolean) : BookListEntry {
        override val key = "group_${group.name}"
    }

    data class Book(val book: BibleBook) : BookListEntry {
        override val key = "book_${book.id}"
    }
}

/** [books] (already filtered) as the picker lists them: each testament under a header with its
 *  book count, and a heading wherever the kind of book changes (Law, History, Gospels…). */
private fun bookListEntries(books: List<BibleBook>): List<BookListEntry> = buildList {
    for (old in listOf(true, false)) {
        val inTestament = books.filter { (it.id <= 39) == old }
        if (inTestament.isEmpty()) continue
        add(BookListEntry.Testament(old, inTestament.size))
        var group: BookGroup? = null
        for (book in inTestament) {
            val bookGroup = BookGroup.of(book.id)
            if (bookGroup != null && bookGroup != group) add(BookListEntry.Group(bookGroup, first = group == null))
            group = bookGroup
            add(BookListEntry.Book(book))
        }
    }
}

/**
 * Choosing a book, then a chapter (#440, "Book B"): today's list, refreshed. A Recent row of the
 * books read lately (with their last chapter) goes straight back to reading; each testament has
 * a sticky header; small headings mark the kind of book; each row ends with its chapter count;
 * and the open book's chapters sit in a card under its name.
 *
 * The three levels of text differ in more than size (#593, #662), so they stay apart at the largest
 * font and in scripts without capitals: testaments in the large bold serif, kinds of book as small
 * quiet labels under a line, and books in the regular serif. All start at the same margin, and the
 * accent color is left to the open book and the current chapter.
 *
 * Search ignores accents and case in every language ("exodo" finds "Éxodo"), with the same
 * folding as verse search ([normalizeForSearch]).
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun BookPickerView(
    bibleViewModel: BibleViewModel,
    modifier: Modifier = Modifier,
    onBackClick: () -> Unit,
    onChapterClick: (Int, Int) -> Unit,
    onRecentClick: (Int, Int) -> Unit
) {
    val currentBook by bibleViewModel.currentBook.collectAsState()
    val currentChapter by bibleViewModel.currentChapter.collectAsState()
    val bookNames by bibleViewModel.bookNames.collectAsState()
    val chapterStructure by bibleViewModel.chapterStructure.collectAsState()
    val recentPlaces by bibleViewModel.recentPlaces.collectAsState()
    var searchText by rememberSaveable { mutableStateOf("") }
    val nameOf: (BibleBook) -> String = { bookNames[it.id] ?: it.name }

    // The window resizes for the keyboard (manifest): only the book list gets shorter (#228).
    Column(modifier = modifier.fillMaxSize().imePadding()) {
        SearchBar(
            searchText,
            onTextChange = { searchText = it },
            placeholder = stringResource(R.string.search_book_placeholder)
        )

        // The book being read is already where the list opens, so Recent shows the others. In
        // landscape only ~110 dp is left above the keyboard, so the row steps aside while typing.
        val recent = recentPlaces.filter { it.bookId != currentBook }
        val typingInLandscape = isCompactHeight() && WindowInsets.isImeVisible
        val showRecent = searchText.isBlank() && recent.isNotEmpty() && !typingInLandscape

        val query = searchText.normalizeForSearch()
        val filteredBooks = BibleBooks.allBooks.filter { nameOf(it).normalizeForSearch().contains(query) }
        BookList(
            books = filteredBooks,
            nameOf = nameOf,
            chaptersOf = { chapterStructure.chapterCount(it.id) },
            currentBook = currentBook,
            currentChapter = currentChapter,
            onChapterClick = onChapterClick,
            modifier = Modifier.fillMaxSize(),
            recent = if (showRecent) {
                { RecentRow(recent, nameOf, onRecentClick) }
            } else {
                null
            }
        )
    }
}

/** The books read lately, with their last chapter. In landscape the label shares the chips' line:
 *  over them, it took the height the current book needs (#693). */
@Composable
private fun RecentRow(places: List<RecentPlace>, nameOf: (BibleBook) -> String, onClick: (Int, Int) -> Unit) {
    val chips: @Composable () -> Unit = {
        LazyRow(
            contentPadding = PaddingValues(horizontal = Spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            items(places, key = { it.bookId }) { place ->
                val name = BibleBooks.getBookById(place.bookId)?.let(nameOf).orEmpty()
                AssistChip(
                    onClick = { onClick(place.bookId, place.chapter) },
                    label = { Text("$name ${place.chapter}") },
                    leadingIcon = {
                        Icon(
                            Icons.Outlined.History,
                            contentDescription = null,
                            modifier = Modifier.size(AssistChipDefaults.IconSize)
                        )
                    }
                )
            }
        }
    }
    if (isCompactHeight()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RecentLabel()
            chips()
        }
    } else {
        Column {
            RecentLabel(Modifier.padding(top = Spacing.xs))
            chips()
        }
    }
}

@Composable
private fun RecentLabel(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.book_picker_recent),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .padding(start = Spacing.lg)
            .semantics { heading() }
    )
}

/** As tall as [RecentRow], without its chips: if there's no room for them, they shouldn't exist, or a
 *  keyboard could still move to them. */
@Composable
private fun RecentRowHeight() {
    Column(Modifier.clearAndSetSemantics {}) {
        if (!isCompactHeight()) RecentLabel(Modifier.padding(top = Spacing.xs))
        Spacer(Modifier.height(48.dp)) // A chip's touch target.
    }
}

/** As tall as one line of the list: [BookRow] without what can be tapped, only to be measured. */
@Composable
private fun BookRowHeight() {
    Box(Modifier.heightIn(min = 48.dp).padding(vertical = Spacing.md)) {
        Text("", style = bookNameStyle())
    }
}

@Composable
private fun bookNameStyle(): TextStyle = MaterialTheme.typography.bodyLarge.copy(
    fontFamily = FontFamily.Serif,
    fontSize = 18.sp,
    letterSpacing = 0.1.sp
)

/**
 * The testaments, kinds of book and [books], opened at [currentBook] just under its testament's
 * sticky header. That header's height depends on the font, the language and the width (its book
 * count drops to a second line, #593), so it's measured first (#693). It has to be known before the
 * list's first layout: scrolling afterwards would be a visible jump.
 *
 * [recent] goes above the list, but only while a whole book still fits under it and the header. In
 * landscape at the largest font it would leave no book on the screen at all (#693).
 */
@Composable
internal fun BookList(
    books: List<BibleBook>,
    nameOf: (BibleBook) -> String,
    chaptersOf: (BibleBook) -> Int,
    currentBook: Int,
    currentChapter: Int,
    onChapterClick: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
    recent: (@Composable () -> Unit)? = null
) {
    val entries = bookListEntries(books)
    val openingHeader = entries.testamentOf(currentBook)
    SubcomposeLayout(modifier) { constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        // Measured but never placed, so it isn't drawn; without semantics, so it isn't read either.
        val headerHeight = subcompose("header") {
            if (openingHeader != null) {
                Box(Modifier.clearAndSetSemantics {}) { TestamentHeader(openingHeader) }
            }
        }.maxOfOrNull { it.measure(loose).height } ?: 0
        val rowHeight = subcompose("row") { BookRowHeight() }.first().measure(loose).height
        val recentFits = recent != null &&
            subcompose("recentHeight") { RecentRowHeight() }.first().measure(loose).height +
            headerHeight + rowHeight <= constraints.maxHeight
        val recentRow = if (recentFits) subcompose("recent", recent).first().measure(loose) else null
        val recentHeight = recentRow?.height ?: 0
        val listConstraints = constraints.copy(minHeight = 0, maxHeight = constraints.maxHeight - recentHeight)
        val list = subcompose("list") {
            BookListContent(
                entries, listConstraints.maxHeight, headerHeight, nameOf, chaptersOf, currentBook, currentChapter, onChapterClick
            )
        }.map { it.measure(listConstraints) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            recentRow?.place(0, 0)
            list.forEach { it.place(0, recentHeight) }
        }
    }
}

/** The header that's pinned while [bookId] is at the top, or null if the search hides the book. */
private fun List<BookListEntry>.testamentOf(bookId: Int): BookListEntry.Testament? {
    val index = indexOfBook(bookId)
    return if (index < 0) null else subList(0, index).last { it is BookListEntry.Testament } as BookListEntry.Testament
}

private fun List<BookListEntry>.indexOfBook(bookId: Int): Int =
    indexOfFirst { it is BookListEntry.Book && it.book.id == bookId }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookListContent(
    entries: List<BookListEntry>,
    height: Int,
    openingHeaderHeight: Int,
    nameOf: (BibleBook) -> String,
    chaptersOf: (BibleBook) -> Int,
    currentBook: Int,
    currentChapter: Int,
    onChapterClick: (Int, Int) -> Unit
) {
    var expandedBookId by rememberSaveable { mutableStateOf<Int?>(null) }
    // Saved: a rotation never takes the reader back from where they had scrolled.
    var moved by rememberSaveable { mutableStateOf(false) }
    // Not saved: after a rotation the list stays where the reader had scrolled it.
    var justTapped by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    // Open already scrolled to the book being read, instead of animating to it after the
    // first (top-of-list) frame — that animation was a visible jump. Read once, when the
    // state is created, so it never fights the user's own scrolling. The negative offset leaves
    // room above the book for the sticky testament header, which is drawn over the list (#693).
    val openingIndex = entries.indexOfBook(currentBook)
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = openingIndex.coerceAtLeast(0),
        initialFirstVisibleItemScrollOffset = if (openingIndex < 0) 0 else -openingHeaderHeight
    )

    // The list's height changes after its first layout: in landscape the top bar and the side rail
    // are still moving when the picker opens. Near the end of the list that left Revelation cut at
    // the bottom, so the book is put in its place again, until the reader moves the list (#693).
    // An effect of this composition runs before the list is measured, so it's never seen elsewhere.
    DisposableEffect(height, openingHeaderHeight) {
        if (!moved && openingIndex >= 0) listState.requestScrollToItem(openingIndex, -openingHeaderHeight)
        onDispose { }
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.first { it }
        moved = true
    }

    // The last book (Revelation) has nothing below it to make room when its grid opens, so the grid
    // would land below the screen: scroll it into view. Any other book moves only if its name is
    // under the sticky header (#693): tapped while half covered, or pulled up there because the
    // open grid above it closed.
    LaunchedEffect(expandedBookId) {
        val expandedId = expandedBookId ?: return@LaunchedEffect
        val tapped = justTapped
        justTapped = false
        val index = entries.indexOfBook(expandedId)
        val header = entries.testamentOf(expandedId) ?: return@LaunchedEffect
        withFrameNanos { } // The list is laid out with the grid open only after this effect starts.
        val visible = listState.layoutInfo.visibleItemsInfo
        val headerHeight = visible.find { it.key == header.key }?.size ?: 0
        val top = visible.find { it.index == index }?.offset
        val covered = top == null || top < headerHeight
        if (index == entries.lastIndex || (tapped && covered)) {
            listState.animateScrollToItem(index, -headerHeight)
        }
    }

    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        for (entry in entries) {
            when (entry) {
                is BookListEntry.Testament -> stickyHeader(key = entry.key) { TestamentHeader(entry) }
                is BookListEntry.Group -> item(key = entry.key) { GroupHeading(entry.group, entry.first) }
                is BookListEntry.Book -> item(key = entry.key) {
                    val book = entry.book
                    val chapters = chaptersOf(book)
                    val toggle: () -> Unit = {
                        expandedBookId = if (expandedBookId == book.id) null else book.id
                        justTapped = true
                        moved = true
                        // Picking a book (usually right after searching for it) is the end of
                        // typing — otherwise the keyboard stays up over the chapter grid.
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    }
                    if (expandedBookId == book.id) {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs)
                        ) {
                            Column {
                                BookRow(nameOf(book), chapters, expanded = true, onClick = toggle)
                                ChapterGrid(
                                    chapterCount = chapters,
                                    selectedChapter = if (book.id == currentBook) currentChapter else null
                                ) { chapter -> onChapterClick(book.id, chapter) }
                            }
                        }
                    } else {
                        BookRow(nameOf(book), chapters, expanded = false, onClick = toggle)
                    }
                }
            }
        }
    }
}

/** "New Testament · 27 books", pinned while its books scroll under it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TestamentHeader(entry: BookListEntry.Testament) {
    // Painted in the page color, so the rows scrolling under it don't show through.
    Surface(color = MaterialTheme.colorScheme.background) {
        Column {
            // At the largest font a long name ("Altes Testament") fills the line, so the count drops
            // under it instead of breaking mid-word (#593).
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.lg, vertical = Spacing.sm)
                    .semantics(mergeDescendants = true) { heading() }
            ) {
                Text(
                    text = stringResource(
                        if (entry.old) R.string.book_section_old_testament else R.string.book_section_new_testament
                    ),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        lineHeight = 28.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = pluralStringResource(R.plurals.book_count, entry.bookCount, entry.bookCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/** "History", over its books: a small quiet label, with a line above it to end the group before
 *  (#662). Not in capitals: Korean and Chinese have none (#593). */
@Composable
private fun GroupHeading(group: BookGroup, first: Boolean) {
    Column {
        if (!first) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(top = Spacing.sm)
            )
        }
        Text(
            text = stringResource(group.labelRes),
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.lg, bottom = Spacing.xs)
                .semantics { heading() }
        )
    }
}

/** A book's name, with its chapter count at the end; the open one is bold and in the accent color
 *  (Ink's is black, so color alone can't mark it, #662), with an arrow to close it. TalkBack
 *  reads "John, 21 chapters". */
@Composable
private fun BookRow(name: String, chapters: Int, expanded: Boolean, onClick: () -> Unit) {
    val countDescription = pluralStringResource(R.plurals.book_chapter_count, chapters, chapters)
    // In its card the name lines up with the chapter cells under it (ItemGrid's sm + xs).
    val margin = if (expanded) Spacing.md else Spacing.lg
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = margin, vertical = Spacing.md)
    ) {
        Text(
            text = name,
            style = bookNameStyle(),
            fontWeight = if (expanded) FontWeight.Bold else FontWeight.Normal,
            color = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = chapters.toString(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clearAndSetSemantics { contentDescription = countDescription }
        )
        if (expanded) {
            Icon(
                Icons.Filled.KeyboardArrowUp,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
