package com.application.bibleapp.components

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.application.bibleapp.R
import com.application.bibleapp.data.model.StoredHeading
import com.application.bibleapp.data.model.VerseRun
import com.application.bibleapp.data.model.VerseUI
import com.application.bibleapp.data.remote.VerseLocationDto
import com.application.bibleapp.ui.theme.ReadingStyle
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.ui.theme.isCompactHeight
import com.application.bibleapp.ui.theme.scaledBy
import com.application.bibleapp.ui.theme.selectionScrim
import com.application.bibleapp.ui.theme.wordsOfJesusOnHighlight
import com.application.bibleapp.ui.theme.wordsOfJesusOnSelection
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import com.application.bibleapp.data.model.ParagraphMark
import com.application.bibleapp.ui.theme.ReadingAlignment
import com.application.bibleapp.ui.theme.ReadingLayout
import com.application.bibleapp.ui.theme.ReadingSettings
import com.application.bibleapp.utils.justifiesEvenly
import com.application.bibleapp.utils.systemHyphenationPatterns
import java.util.Locale
import androidx.compose.ui.text.intl.Locale as ComposeLocale

/** Indentation per poem nesting level, in ems of the verse text — enough to read as a poetry line,
 *  not just a wrapped paragraph, and about as wide as a verse number, which hangs into it (#439). */
private const val POEM_INDENT_STEP_EM = 1.1f

/** A paragraph's first-line indent, in ems of the verse text: paragraphs start indented, as in a
 *  printed Bible, instead of after a blank line (#439). */
private const val PARAGRAPH_INDENT_EM = 1.25f

/** The chapter number at the start of the chapter's text, as a multiple of the verse text size (#439). */
private const val CHAPTER_NUMBER_SCALE = 1.6f

/** Inline-content id of the chapter number (#439), and of the same number on a highlighted or selected
 *  verse 1, drawn in the text color there since the accent fell below 3:1 on some highlights. */
private const val CHAPTER_NUMBER_ID = "chapter_number"
private const val CHAPTER_NUMBER_ON_HIGHLIGHT_ID = "chapter_number_on_highlight"

/** Below this many ems of verse text per line, justified lines gap even with hyphenation, so the
 *  reader sets the text left-aligned (#439). A 360 dp phone (the Galaxy S23) fits about 15 at the
 *  Default size, which justifies well, and 13 at Large, where KJV's lines gapped on the emulator:
 *  so Large falls back to left-aligned there, and any size does once the phone's own font size
 *  is turned up far enough. */
private const val MIN_EMS_PER_JUSTIFIED_LINE = 14f

/** Whether a column [columnPx] wide fits enough text of [fontSizePx] per line to justify (#439). */
internal fun roomToJustify(columnPx: Float, fontSizePx: Float): Boolean =
    columnPx / fontSizePx >= MIN_EMS_PER_JUSTIFIED_LINE

/** Generic marker for every footnote — the API's `caller` is usually just "auto-generate", so a
 *  fixed symbol avoids the complexity of sequential per-chapter lettering for a first pass. */
private const val FOOTNOTE_MARKER = "†"

/** Extra tap room on each side of a footnote marker — the glyph itself is only a few dp wide.
 *  Horizontal only: the marker's line box already gives it a full line of height. */
private val FOOTNOTE_TOUCH_SLOP = 12.dp

/** Comfortable line length on wide/tablet screens — text doesn't stretch edge to edge.
 *  ~600dp keeps body copy (18sp serif, ~0.55em average glyph width) around 65-70
 *  characters per line, the upper end of the 60-75cpl reading-comfort range; phones
 *  never reach this width so they're governed by [READING_HORIZONTAL_MARGIN] instead. */
private val MAX_READING_WIDTH = 600.dp

/** Horizontal margin for the reading column. Wider than the app's default [Spacing.lg]
 *  so body text has real breathing room against the screen edge on phones — the
 *  narrowest viewport, where [MAX_READING_WIDTH] never actually kicks in. */
private val READING_HORIZONTAL_MARGIN = Spacing.xl

/** A stray pilcrow the plain-text fallback (no rich content) can't turn into a real break. */
private const val LEGACY_PARAGRAPH_MARKER = "¶ "

/** One or more consecutive verses that read as a single flowing paragraph.
 *  [isContinuation] marks a chunk that only exists because [groupIntoParagraphs] cut a
 *  real paragraph down to size for scroll-target granularity — it isn't a genuine new
 *  paragraph, so [BibleText] renders it with no gap above, right after the chunk before
 *  it, so a long uninterrupted psalm still reads as one continuous block instead of
 *  fracturing into arbitrarily-spaced pieces every [MAX_VERSES_PER_PARAGRAPH] verses. */
private data class VerseParagraph(
    val verses: List<VerseUI>,
    val isContinuation: Boolean = false,
    /** Starts one of the translation's own paragraphs (or stanzas): false for a continuation chunk,
     *  and in verse-per-line layout for a verse inside a paragraph. */
    val startsParagraph: Boolean = !isContinuation
)

/** A long run of verses with no internal paragraph signal (e.g. most of a Psalm, which
 *  only carries a heading on its opening verse) is still re-chunked to roughly this size —
 *  see the second doc paragraph on [groupIntoParagraphs]. */
private const val MAX_VERSES_PER_PARAGRAPH = 6

/** Character range (in one paragraph's [AnnotatedString]) covered by one verse — used to map a
 *  tap/long-press position (via [TextLayoutResult.getOffsetForPosition]) back to which verse was
 *  touched, since a paragraph renders several verses as one flowing block of text. */
private data class VerseSpan(val range: IntRange, val location: VerseLocationDto)

/** Character range covered by one footnote marker glyph. Checked before [VerseSpan]s when
 *  resolving a tap, so tapping the marker itself still opens the footnote instead of registering
 *  as a verse tap — this replaces the old `withLink`/`LinkAnnotation` approach so footnote clicks
 *  and verse tap/long-press share one gesture detector instead of two that could contend for the
 *  same touch. */
private data class FootnoteSpan(val range: IntRange, val noteId: Int)

/** Character range covered by one verse's note glyph (see [NOTE_GLYPH_ID]) — checked before
 *  [VerseSpan]s for the same reason as [FootnoteSpan], so tapping the glyph opens that verse's
 *  note editor instead of just registering as a plain verse tap. */
private data class NoteSpan(val range: IntRange, val location: VerseLocationDto)

/** Shared inline-content id for every single-note glyph in a paragraph — one [InlineTextContent]
 *  definition reused at each occurrence; which verse a given glyph belongs to comes from
 *  [NoteSpan], not from the id itself. A verse with several notes uses [noteGlyphId] instead,
 *  which bakes the count into the id since a placeholder's content can't vary per occurrence. */
private const val NOTE_GLYPH_ID = "note_glyph"

/** Counts above this render as "9+" — keeps the multi-note pill a fixed, narrow width. */
private const val MAX_NOTE_COUNT_SHOWN = 9

private fun noteGlyphId(count: Int): String =
    if (count <= 1) NOTE_GLYPH_ID else "${NOTE_GLYPH_ID}_${count.coerceAtMost(MAX_NOTE_COUNT_SHOWN + 1)}"

/** A selection/highlight tint for the character range `[start, end)` — painted separately from
 *  [ParagraphContent.text]'s own [SpanStyle]s (see [drawHighlightRegion]) rather than as a
 *  [SpanStyle] background, which only ever draws a hard rectangle per line. */
private data class BackgroundRegion(val start: Int, val end: Int, val color: Color)

private data class ParagraphContent(
    val text: AnnotatedString,
    val verseSpans: List<VerseSpan>,
    val footnoteSpans: List<FootnoteSpan>,
    val noteSpans: List<NoteSpan>,
    val backgroundRegions: List<BackgroundRegion>,
    /** The character ranges of the lines set justified (#439), for [drawnX]. */
    val justifiedBlocks: List<IntRange> = emptyList()
)

/** A paragraph's laid-out verse text and how far down its list item that text starts (below any
 *  headings) — what scrolling to a verse inside the paragraph needs (#57). */
private data class PlacedParagraph(val textTopInItem: Float, val layout: TextLayoutResult, val content: ParagraphContent)

/**
 * Where the reader scrolls to show [verse] (#57). [listItemIndex] is the list item to bring to the
 * top: the chapter title (item 0) for the first paragraph's first verse, otherwise the verse's
 * paragraph (item [paragraphIndex] + 1). [insideParagraph] means the verse isn't its paragraph's
 * first, so the scroll then has to go on down to the verse itself.
 */
internal data class VerseScrollTarget(val paragraphIndex: Int, val listItemIndex: Int, val insideParagraph: Boolean)

/** [VerseScrollTarget] for [verse], given each paragraph's verse numbers in order; a verse that
 *  isn't there (a stale target from the chapter before) falls back to the nearest end. */
internal fun verseScrollTarget(paragraphVerses: List<List<Int?>>, verse: Int): VerseScrollTarget {
    val found = paragraphVerses.indexOfFirst { verse in it }
    val paragraphIndex = found.coerceIn(paragraphVerses.indices)
    val insideParagraph = found >= 0 && paragraphVerses[found].firstOrNull() != verse
    val listItemIndex = if (paragraphIndex == 0 && !insideParagraph) 0 else paragraphIndex + 1
    return VerseScrollTarget(paragraphIndex, listItemIndex, insideParagraph)
}

/** Room left above a verse scrolled to from inside its paragraph, so it doesn't sit flush against
 *  the top edge. */
private val VERSE_SCROLL_TOP_MARGIN = Spacing.lg

/** Room kept clear above the bottom of the reading list for the floating selection toolbar in
 *  compact height: its single-row height (~67dp) plus the gap MainActivity leaves under it. */
private val SELECTION_TOOLBAR_RESERVE = 96.dp

/** The same in portrait, where the toolbar is a three-row card: ~173dp at the default text size
 *  plus the 12dp gap, with some slack for larger text. Without it a highlight opened at the end of
 *  a chapter stayed hidden under the card, since the list couldn't scroll any further (#57). */
private val SELECTION_TOOLBAR_RESERVE_PORTRAIT = 200.dp

/** Rounding on a highlight/selection stroke — enough to read as a felt-tip pen, not a text-editor
 *  selection rectangle. */
private val HIGHLIGHT_CORNER_RADIUS = 3.dp

/** Slight vertical overshoot past each line's own ascent/descent box, like real ink covering a
 *  touch more than the letters themselves. */
private val HIGHLIGHT_VERTICAL_INFLATE = 1.dp

/** Extra reach at the very start/end of a highlighted run only (never at a mid-run line wrap) —
 *  the pen-down/pen-up overshoot of an actual highlighter stroke. */
private val HIGHLIGHT_HORIZONTAL_CAP = 2.dp

/**
 * Paints [region] as one or more rounded strokes — one per visual line it spans — behind the text,
 * using [layout] to find each line's exact horizontal extent for the region's character range.
 * Replaces a plain [SpanStyle] background (a hard-edged rectangle per line, with square corners
 * at every line wrap) with something closer to how a real highlighter marks a page.
 */
private fun DrawScope.drawHighlightRegion(layout: TextLayoutResult, content: ParagraphContent, region: BackgroundRegion) {
    val start = region.start
    val end = region.end
    if (start >= end) return
    val cornerRadius = CornerRadius(HIGHLIGHT_CORNER_RADIUS.toPx())
    val verticalInflate = HIGHLIGHT_VERTICAL_INFLATE.toPx()
    val horizontalCap = HIGHLIGHT_HORIZONTAL_CAP.toPx()
    val startLine = layout.getLineForOffset(start)
    val endLine = layout.getLineForOffset((end - 1).coerceAtLeast(start))
    for (line in startLine..endLine) {
        val lineStart = layout.getLineStart(line)
        val lineEnd = layout.getLineEnd(line, visibleEnd = true)
        val segmentStart = start.coerceAtLeast(lineStart)
        val segmentEnd = end.coerceAtMost(lineEnd)
        if (segmentStart >= segmentEnd) continue
        var left = layout.drawnX(content, segmentStart)
        // A poem line is its own ParagraphStyle paragraph with no separator after it, so the
        // offset at its line end is the *next* paragraph's first character — whose x is the next
        // line's indent, not this line's right edge. Measure the last character on this line instead.
        var right = if (segmentEnd >= lineEnd) {
            layout.glyphBox(content, segmentEnd - 1).right
        } else {
            layout.drawnX(content, segmentEnd)
        }
        if (left > right) {
            val swap = left
            left = right
            right = swap
        }
        if (line == startLine) left -= horizontalCap
        if (line == endLine) right += horizontalCap
        val top = layout.getLineTop(line) - verticalInflate
        val bottom = layout.getLineBottom(line) + verticalInflate
        drawRoundRect(
            color = region.color,
            topLeft = Offset(left, top),
            size = Size(right - left, bottom - top),
            cornerRadius = cornerRadius
        )
    }
}

/**
 * How far justification pushed each space on [line] to the right (#439). [TextLayoutResult]'s
 * positions and boxes are those of the line before it was stretched (seen on Android 16), so on a
 * justified line a highlight stopped short of the words it covers and a footnote marker's tap
 * target sat left of it. Android stretches a justified line by sharing the room left at its end
 * equally among its spaces; a paragraph's last line isn't stretched.
 */
private fun TextLayoutResult.extraPerSpace(content: ParagraphContent, line: Int): Float {
    val lineStart = getLineStart(line)
    val block = content.justifiedBlocks.firstOrNull { lineStart in it } ?: return 0f
    if (getLineEnd(line) > block.last) return 0f
    val visibleEnd = getLineEnd(line, visibleEnd = true)
    val spaces = (lineStart until visibleEnd).count { content.text[it] == ' ' }
    if (spaces == 0 || visibleEnd <= lineStart) return 0f
    // The room left is measured from the last character's unstretched box: getLineRight isn't
    // the unstretched edge either.
    return ((size.width - getBoundingBox(visibleEnd - 1).right) / spaces).coerceAtLeast(0f)
}

/** Where the character at [offset] starts, as drawn — see [extraPerSpace]. */
private fun TextLayoutResult.drawnX(content: ParagraphContent, offset: Int): Float {
    val x = getHorizontalPosition(offset, usePrimaryDirection = true)
    val line = getLineForOffset(offset)
    val shift = extraPerSpace(content, line)
    if (shift == 0f) return x
    return x + shift * (getLineStart(line) until offset).count { content.text[it] == ' ' }
}

/** The box of the character at [offset], where it's drawn — see [extraPerSpace]. */
private fun TextLayoutResult.glyphBox(content: ParagraphContent, offset: Int): Rect {
    val box = getBoundingBox(offset)
    return box.translate(drawnX(content, offset) - box.left, 0f)
}

private fun VerseUI.toLocationOrNull(): VerseLocationDto? {
    val book = bookId ?: return null
    val ch = chapter ?: return null
    val v = verse ?: return null
    return VerseLocationDto(book, ch, v)
}

/**
 * Groups verses at real paragraph boundaries only: the chapter's first verse, any verse
 * carrying a heading (a new section always starts a fresh paragraph), or a verse whose
 * own first run was marked [VerseRun.paragraphBreakBefore] by the parser. Everything else
 * continues the paragraph already in progress.
 *
 * If NO verse in the chapter carries a heading or paragraph-break marker at all — the
 * bundled KJV has no rich content whatsoever, and a downloaded translation's source text
 * may never mark paragraph starts — grouping this way would merge the *entire chapter*
 * into a single paragraph. The same failure shows up in a milder disguise whenever a
 * chapter's *only* structural signal is a single heading on its first verse: every Psalm
 * with a superscription ("A Psalm of David") but no further headings or paragraph breaks
 * groups its verse 1 through however many verses it has into one giant paragraph — a
 * 50-verse psalm becomes exactly one paragraph. [BibleText] scrolls to a verse by scrolling
 * to the paragraph (list item) containing it, so a single mega-paragraph makes every verse
 * in the chapter resolve to the same item — scrolling to verse 40 lands wherever verse 1 is.
 * Re-chunking any run of [MAX_VERSES_PER_PARAGRAPH]+ verses that share no real paragraph
 * marker keeps every verse within reach of a nearby scroll target while leaving genuine,
 * reasonably-sized paragraphs (real heading/pilcrow/line_break data) untouched.
 */
private fun groupIntoParagraphs(verses: List<VerseUI>, layout: ReadingLayout): List<VerseParagraph> {
    val hasParagraphStructure = verses.any { verse ->
        !verse.richContent?.headings.isNullOrEmpty() ||
            verse.richContent?.runs?.firstOrNull()?.paragraphBreakBefore == true
    }
    // Verse per line (#439): every verse is its own item, starting its own line.
    if (layout == ReadingLayout.VERSE_PER_LINE) {
        return verses.mapIndexed { index, verse ->
            val startsParagraph = index == 0 || !hasParagraphStructure ||
                !verse.richContent?.headings.isNullOrEmpty() ||
                verse.richContent?.runs?.firstOrNull()?.paragraphBreakBefore == true
            VerseParagraph(listOf(verse), startsParagraph = startsParagraph)
        }
    }
    val groups: List<List<VerseUI>> = if (!hasParagraphStructure) {
        verses.map { listOf(it) }
    } else {
        val built = mutableListOf<MutableList<VerseUI>>()
        verses.forEach { verse ->
            val hasHeading = !verse.richContent?.headings.isNullOrEmpty()
            val startsNewParagraph = verse.richContent?.runs?.firstOrNull()?.paragraphBreakBefore == true
            if (built.isEmpty() || hasHeading || startsNewParagraph) {
                built += mutableListOf(verse)
            } else {
                built.last() += verse
            }
        }
        built
    }
    return groups.flatMap { group ->
        group.chunked(MAX_VERSES_PER_PARAGRAPH).mapIndexed { chunkIndex, chunk ->
            VerseParagraph(chunk, isContinuation = chunkIndex > 0)
        }
    }
}

@Composable
fun BibleText(
    verses: List<VerseUI>,
    scrollToIndex: Int,
    chapterTitle: String,
    modifier: Modifier = Modifier,
    /** Shown large at the start of the chapter's text, in place of verse 1's number (#439). */
    chapterNumber: Int? = null,
    /** Text size, alignment, line spacing and layout, from the "Aa" sheet (#439). */
    settings: ReadingSettings = ReadingSettings.DEFAULT,
    /** The Bible version's language, so its text hyphenates as that language, not the app's (#439);
     *  null uses the app's. */
    textLocale: Locale? = null,
    onFootnoteClick: (Int) -> Unit = {},
    /** Background color for a verse already covered by a saved highlight, keyed by location. */
    highlightColorsByVerse: Map<VerseLocationDto, Color> = emptyMap(),
    /** Verses currently selected (long-pressed/tapped) but not yet saved as a highlight. */
    selectedVerses: Set<VerseLocationDto> = emptySet(),
    onVerseTap: (VerseLocationDto) -> Unit = {},
    onVerseLongPress: (VerseLocationDto) -> Unit = {},
    /** How many active notes each verse has — any verse present gets an inline glyph right after
     *  its verse number, showing the count when there's more than one. */
    noteCountsByVerse: Map<VerseLocationDto, Int> = emptyMap(),
    onNoteGlyphTap: (VerseLocationDto) -> Unit = {},
    /** Changing this re-scrolls to [scrollToIndex] even when that verse number is unchanged. */
    scrollRequest: Int = 0,
    /** The first verse of the paragraph at the top of the screen, reported as the user scrolls. */
    onTopVisibleVerseChange: (Int) -> Unit = {},
    /** Shown under the last paragraph, e.g. the translation's credit (#98). */
    chapterFooter: @Composable () -> Unit = {}
) {
    // A new LazyListState each time the verses list changes (a new chapter or translation), saved
    // so the reader keeps its place when the activity is recreated (#179). Turning the phone no
    // longer recreates it (#238); the system theme changing and process death still do.
    val listState = rememberSaveable(verses, saver = LazyListState.Saver) { LazyListState() }
    // The scroll target below already applied to this list. Saved with it, so a rotation doesn't
    // apply the same target again and jump back to the verse the chapter was opened at (#179).
    var appliedScrollTarget by rememberSaveable(verses) { mutableStateOf<String?>(null) }
    val textScale = settings.textScale.multiplier
    val paragraphs = remember(verses, settings.layout) { groupIntoParagraphs(verses, settings.layout) }
    val haptics = LocalHapticFeedback.current
    // Read inside long-lived pointerInput handlers, which don't restart when the selection changes.
    val latestSelectedVerses by rememberUpdatedState(selectedVerses)
    val scope = rememberCoroutineScope()
    // Bottom edge of the list in root coordinates — compared against a long-pressed verse's
    // bottom to tell whether the floating selection toolbar is about to cover it.
    var listBottomInRoot by remember { mutableFloatStateOf(0f) }
    // Each paragraph's text layout once it's been laid out, by paragraph index — see below.
    val placedParagraphs = remember(paragraphs) { mutableStateMapOf<Int, PlacedParagraph>() }
    val verseScrollTopMarginPx = with(LocalDensity.current) { VERSE_SCROLL_TOP_MARGIN.toPx() }

    // Scroll to the paragraph containing the desired verse whenever verses or the
    // scroll target changes — paragraphs, not verses, are the list's item granularity.
    // The chapter title occupies list item 0, ahead of every paragraph (item 1 = the
    // first paragraph, item 2 = the second, etc). Landing on the first paragraph scrolls
    // to item 0 instead of item 1, so the title is the thing snapped to the top of the
    // viewport — not pushed off-screen above whatever paragraph verse 1 sits in — matching
    // every other paragraph, which does scroll flush to the top of the viewport.
    LaunchedEffect(paragraphs, scrollToIndex, scrollRequest) {
        if (paragraphs.isEmpty()) return@LaunchedEffect
        val targetKey = "$scrollToIndex/$scrollRequest"
        if (targetKey == appliedScrollTarget) return@LaunchedEffect
        val target = verseScrollTarget(paragraphs.map { paragraph -> paragraph.verses.map { it.verse } }, scrollToIndex)
        listState.scrollToItem(target.listItemIndex)
        appliedScrollTarget = targetKey
        if (!target.insideParagraph) return@LaunchedEffect

        // The verse is partway down its paragraph (John 4:6 where a translation runs 4:1-6 together),
        // so the paragraph's start alone can leave it off-screen or under the selection toolbar when
        // a highlight or note is opened from Home or the Library (#57). Once that paragraph has been
        // laid out, scroll on to the verse's first line.
        val placed = snapshotFlow { placedParagraphs[target.paragraphIndex] }.filterNotNull().first()
        val span = placed.content.verseSpans.firstOrNull { it.location.verse == scrollToIndex } ?: return@LaunchedEffect
        val lineTop = placed.layout.getLineTop(placed.layout.getLineForOffset(span.range.first))
        val offset = (placed.textTopInItem + lineTop - verseScrollTopMarginPx).roundToInt().coerceAtLeast(0)
        listState.scrollToItem(target.listItemIndex, offset)
    }

    // Switching between paragraphs and verse per line renumbers the list's items, so go back to the
    // verse that was at the top (#439) instead of whatever item now has its old index.
    var topVerse by remember(verses) { mutableStateOf<Int?>(null) }
    var shownLayout by remember(verses) { mutableStateOf(settings.layout) }
    LaunchedEffect(paragraphs) {
        if (shownLayout == settings.layout) return@LaunchedEffect
        shownLayout = settings.layout
        val verse = topVerse ?: return@LaunchedEffect
        val target = verseScrollTarget(paragraphs.map { paragraph -> paragraph.verses.map { it.verse } }, verse)
        listState.scrollToItem(target.listItemIndex)
    }

    // Item 0 is the chapter title, so it maps to the first paragraph like item 1 does. A paragraph
    // already more than half scrolled off the top doesn't count — the reader has moved past it.
    val latestOnTopVisibleVerseChange by rememberUpdatedState(onTopVisibleVerseChange)
    LaunchedEffect(listState, paragraphs) {
        if (paragraphs.isEmpty()) return@LaunchedEffect
        snapshotFlow {
            val first = listState.layoutInfo.visibleItemsInfo.firstOrNull()
            val mostlyHidden = first != null && listState.firstVisibleItemScrollOffset > first.size / 2
            listState.firstVisibleItemIndex + if (mostlyHidden) 1 else 0
        }
            .map { index -> paragraphs[(index - 1).coerceIn(paragraphs.indices)].verses.firstNotNullOfOrNull { it.verse } }
            .filterNotNull()
            .distinctUntilChanged()
            .collect {
                topVerse = it
                latestOnTopVisibleVerseChange(it)
            }
    }

    // Material's "error" role is spec'd to always be a red-family tone in both light
    // and dark schemes (and under dynamic color), so it doubles as a theme-aware
    // red-letter color without a hardcoded hex that could look wrong in dark mode.
    val wordsOfJesusColor = MaterialTheme.colorScheme.error
    // On a highlight or the selection shading the theme's red fell to 2.7–4.4:1, so there it's
    // made lighter or darker, still red, just enough to read (#246).
    val colorScheme = MaterialTheme.colorScheme
    val isDark = isSystemInDarkTheme()
    val wordsOfJesusOnHighlightColor = remember(colorScheme, isDark) { wordsOfJesusOnHighlight(colorScheme, isDark) }
    val wordsOfJesusOnSelectionColor = remember(colorScheme, isDark) { wordsOfJesusOnSelection(colorScheme, isDark) }
    val footnoteColor = MaterialTheme.colorScheme.primary
    val verseNumberColor = MaterialTheme.colorScheme.onSurfaceVariant
    // On a highlight the muted number fell to 2.5–4.4:1 (worst in dark mode, where a 35% fill is
    // a mid-tone), so a highlighted verse's number takes the full text color (#244).
    val highlightedVerseNumberColor = MaterialTheme.colorScheme.onSurface
    // Neutral (achromatic), not any hue from HighlightColors.palette — every saved-highlight
    // color is a distinct chroma, so "currently selecting" only reads unambiguously as its own
    // *kind* of state, not "yet another highlight color," by not being a color at all.
    val selectionColor = selectionScrim(MaterialTheme.colorScheme)
    val noteGlyphBadgeColor = MaterialTheme.colorScheme.primary
    val noteGlyphIconColor = MaterialTheme.colorScheme.onPrimary
    // A touch bigger than the old bare icon (which had no background of its own) since it now
    // needs to read as a small filled badge, not just a glyph the size of a superscript number.
    val noteGlyphSize = (15 * textScale).sp
    // Every distinct glyph variant needed on this page: the plain badge, plus one pill per
    // multi-note count actually present (capped at MAX_NOTE_COUNT_SHOWN + 1 → "9+").
    val noteGlyphCounts = remember(noteCountsByVerse) {
        noteCountsByVerse.values.map { it.coerceIn(1, MAX_NOTE_COUNT_SHOWN + 1) }.toSortedSet()
    }
    val noteGlyphInlineContent = remember(noteGlyphBadgeColor, noteGlyphIconColor, noteGlyphSize, noteGlyphCounts) {
        noteGlyphCounts.associate { count ->
            noteGlyphId(count) to InlineTextContent(
                Placeholder(
                    // The multi-note pill is wider to fit the count beside the icon.
                    width = if (count > 1) noteGlyphSize * 2 else noteGlyphSize,
                    height = noteGlyphSize,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                )
            ) {
                // An explicit filled shape behind the icon — rather than a bare tinted Icon
                // (which is a transparent silhouette outside its glyph strokes) sitting directly
                // over a highlighted verse's background, so there's never a gap of the page's
                // own background color showing through as a stray square around the glyph.
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(noteGlyphBadgeColor),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_stylus_note),
                        contentDescription = if (count > 1) {
                            pluralStringResource(R.plurals.note_count, count, count)
                        } else {
                            stringResource(R.string.title_note)
                        },
                        tint = noteGlyphIconColor,
                        modifier = Modifier.fillMaxHeight(0.62f).aspectRatio(1f)
                    )
                    if (count > 1) {
                        Text(
                            text = if (count > MAX_NOTE_COUNT_SHOWN) "$MAX_NOTE_COUNT_SHOWN+" else "$count",
                            color = noteGlyphIconColor,
                            fontSize = noteGlyphSize * 0.62f,
                            fontWeight = FontWeight.Bold,
                            lineHeight = noteGlyphSize * 0.62f,
                            modifier = Modifier.padding(start = 1.dp)
                        )
                    }
                }
            }
        }
    }

    // The page's look (#439): the verse text style every paragraph shares, and how lines align and indent.
    val density = LocalDensity.current
    var listWidthPx by remember { mutableIntStateOf(0) }
    val justifiesEvenly = remember(textLocale) {
        justifiesEvenly((textLocale ?: Locale.getDefault()).language, systemHyphenationPatterns)
    }
    val fontSize = ReadingStyle.VerseText.fontSize * textScale
    // Too few words per line (the biggest sizes on a narrow phone) and justified text gaps anyway.
    val roomyEnough = with(density) {
        val columnPx = (listWidthPx - 2 * READING_HORIZONTAL_MARGIN.roundToPx()).coerceAtMost(MAX_READING_WIDTH.roundToPx())
        listWidthPx == 0 || roomToJustify(columnPx.toFloat(), fontSize.toPx())
    }
    val justify = settings.alignment == ReadingAlignment.JUSTIFIED && justifiesEvenly && roomyEnough
    val bodyStyle = remember(textScale, settings.lineSpacing, justify, textLocale) {
        ReadingStyle.VerseText.copy(
            fontSize = fontSize,
            lineHeight = fontSize * settings.lineSpacing.multiplier,
            textAlign = if (justify) TextAlign.Justify else TextAlign.Start,
            hyphens = Hyphens.Auto,
            lineBreak = LineBreak.Paragraph,
            localeList = textLocale?.let { LocaleList(ComposeLocale(it.toLanguageTag())) }
        )
    }
    val look = PageLook(
        align = bodyStyle.textAlign,
        layout = settings.layout,
        poemStep = fontSize * POEM_INDENT_STEP_EM,
        paragraphIndent = fontSize * PARAGRAPH_INDENT_EM
    )

    // The chapter number sits in a placeholder as wide as the number itself, its baseline on the
    // first line's, so it lines up with the text however big it is (#439).
    val chapterNumberStyle = ReadingStyle.ChapterNumber.copy(fontSize = fontSize * CHAPTER_NUMBER_SCALE)
    val textMeasurer = rememberTextMeasurer()
    val chapterNumberColors = listOf(
        CHAPTER_NUMBER_ID to MaterialTheme.colorScheme.primary,
        CHAPTER_NUMBER_ON_HIGHLIGHT_ID to highlightedVerseNumberColor
    )
    val chapterNumberInlineContent = remember(chapterNumber, chapterNumberStyle, chapterNumberColors, fontSize, density) {
        val number = chapterNumber?.toString() ?: return@remember emptyMap()
        val widthPx = textMeasurer.measure(number, chapterNumberStyle).size.width
        val width = with(density) { widthPx.toSp() } + fontSize * 0.35f
        chapterNumberColors.associate { (id, color) ->
            id to InlineTextContent(
                Placeholder(width = width, height = fontSize, placeholderVerticalAlign = PlaceholderVerticalAlign.AboveBaseline)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = number,
                        style = chapterNumberStyle,
                        color = color,
                        maxLines = 1,
                        softWrap = false,
                        // Its baseline on the placeholder's bottom, which is the line's baseline.
                        modifier = Modifier.layout { measurable, constraints ->
                            val placeable = measurable.measure(Constraints())
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                placeable.place(0, constraints.maxHeight - placeable[LastBaseline])
                            }
                        }
                    )
                }
            }
        }
    }
    val inlineContent = remember(noteGlyphInlineContent, chapterNumberInlineContent) {
        noteGlyphInlineContent + chapterNumberInlineContent
    }

    // In compact height (landscape phone) the top bar's chapter pill already names the chapter,
    // so the big in-text title and its divider go — they alone ate a third of the reading space.
    // The (empty) item stays so list indices, and the scroll-target math above, don't shift.
    val compactHeight = isCompactHeight()
    // The selection toolbar floats over the bottom of the reading area, so reserve room for it
    // while selecting (lets the last verses scroll clear of it) and nudge a newly long-pressed
    // verse up out from under it (see onLongPress).
    val selectionToolbarReserve = if (compactHeight) SELECTION_TOOLBAR_RESERVE else SELECTION_TOOLBAR_RESERVE_PORTRAIT
    val verticalPadding = if (compactHeight) Spacing.md else Spacing.xl
    LazyColumn(
        modifier = modifier.onGloballyPositioned {
            listBottomInRoot = it.boundsInRoot().bottom
            listWidthPx = it.size.width
        },
        state = listState,
        contentPadding = PaddingValues(
            start = READING_HORIZONTAL_MARGIN,
            end = READING_HORIZONTAL_MARGIN,
            top = verticalPadding,
            bottom = verticalPadding + if (selectedVerses.isNotEmpty()) selectionToolbarReserve else 0.dp
        )
    ) {
        item {
            if (!compactHeight) ChapterHeader(chapterTitle, textScale)
        }
        itemsIndexed(paragraphs) { index, paragraph ->
            val headings = paragraph.verses.first().richContent?.headings.orEmpty()
            val opensChapter = index == 0 && chapterNumber != null
            // The colors are keys too, so switching theme or light/dark recolors the text at once.
            val content = remember(
                paragraph, highlightColorsByVerse, selectedVerses, noteCountsByVerse, textScale, look, opensChapter,
                wordsOfJesusColor, wordsOfJesusOnHighlightColor, wordsOfJesusOnSelectionColor, footnoteColor, verseNumberColor,
                highlightedVerseNumberColor, selectionColor
            ) {
                paragraphAnnotatedString(
                    paragraph,
                    look,
                    opensChapter,
                    wordsOfJesusColor,
                    wordsOfJesusOnHighlightColor,
                    wordsOfJesusOnSelectionColor,
                    footnoteColor,
                    verseNumberColor,
                    highlightedVerseNumberColor,
                    textScale,
                    highlightColorsByVerse,
                    selectedVerses,
                    selectionColor,
                    noteCountsByVerse
                )
            }
            var layoutResult by remember(paragraph) { mutableStateOf<TextLayoutResult?>(null) }
            var textCoordinates by remember(paragraph) { mutableStateOf<LayoutCoordinates?>(null) }
            // For the scroll-to-verse effect, which needs to know where each verse's line is (#57).
            fun publishPlacement() {
                val layout = layoutResult ?: return
                val coordinates = textCoordinates?.takeIf { it.isAttached } ?: return
                placedParagraphs[index] = PlacedParagraph(coordinates.positionInParent().y, layout, content)
            }

            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                Column(modifier = Modifier.widthIn(max = MAX_READING_WIDTH).fillMaxWidth()) {
                    headings.forEach { heading ->
                        HeadingText(heading, textScale)
                    }
                    // Paragraphs start with a first-line indent, not a gap (#439); only poetry is set
                    // off, a stanza from the stanza or prose next to it. A heading already reads as
                    // a break on its own, and a continuation chunk isn't a real paragraph start.
                    val stanzaGap = index > 0 && headings.isEmpty() && paragraph.startsParagraph &&
                        (paragraph.startsWithPoetry() || paragraphs[index - 1].endsWithPoetry())
                    Text(
                        text = content.text,
                        style = bodyStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        inlineContent = inlineContent,
                        modifier = Modifier
                            .padding(top = if (stanzaGap) Spacing.md else 0.dp)
                            .onGloballyPositioned {
                                textCoordinates = it
                                publishPlacement()
                            }
                            .drawBehind {
                                val layout = layoutResult ?: return@drawBehind
                                content.backgroundRegions.forEach { region -> drawHighlightRegion(layout, content, region) }
                            }
                            // Keyed on content too: it carries the tap-target spans, which shift
                            // whenever a note badge is added or removed in this paragraph.
                            .pointerInput(paragraph, content) {
                                detectTapGestures(
                                    onTap = { offset ->
                                        val layout = layoutResult ?: return@detectTapGestures
                                        val footnote = content.footnoteAt(layout, offset, FOOTNOTE_TOUCH_SLOP.toPx())
                                        if (footnote != null) {
                                            onFootnoteClick(footnote.noteId)
                                            return@detectTapGestures
                                        }
                                        val charOffset = layout.getOffsetForPosition(offset)
                                        val noteGlyph = content.noteSpans.firstOrNull { charOffset in it.range }
                                        if (noteGlyph != null) {
                                            onNoteGlyphTap(noteGlyph.location)
                                            return@detectTapGestures
                                        }
                                        val verse = content.verseSpans.firstOrNull { charOffset in it.range }
                                        if (verse != null) onVerseTap(verse.location)
                                    },
                                    onLongPress = { offset ->
                                        val layout = layoutResult ?: return@detectTapGestures
                                        val charOffset = layout.getOffsetForPosition(offset)
                                        val verse = content.verseSpans.firstOrNull { charOffset in it.range }
                                        if (verse != null) {
                                            // Only the long-press that *starts* selection buzzes —
                                            // later toggles in selection mode are plain taps anyway.
                                            if (latestSelectedVerses.isEmpty()) {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }
                                            val adding = verse.location !in latestSelectedVerses
                                            onVerseLongPress(verse.location)
                                            val coordinates = textCoordinates
                                            if (adding && coordinates != null) {
                                                val lastLine = layout.getLineForOffset(verse.range.last)
                                                val verseBottom = coordinates
                                                    .localToRoot(Offset(0f, layout.getLineBottom(lastLine)))
                                                    .y
                                                val overlap = verseBottom - (listBottomInRoot - selectionToolbarReserve.toPx())
                                                if (overlap > 0f) scope.launch { listState.animateScrollBy(overlap) }
                                            }
                                        }
                                    }
                                )
                            },
                        onTextLayout = {
                            layoutResult = it
                            publishPlacement()
                        }
                    )
                }
            }
        }
        // After every paragraph, so it never shifts their list indices (see the scroll effects above).
        if (paragraphs.isNotEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Box(modifier = Modifier.widthIn(max = MAX_READING_WIDTH).fillMaxWidth().padding(top = Spacing.xl)) {
                        chapterFooter()
                    }
                }
            }
        }
    }
}

/**
 * The chapter's own title (e.g. "Genesis 1") — shown above every chapter regardless of
 * what the translation's own markup does or doesn't have, so there's always at least
 * one clear heading at the top of the reading surface. Centered within the same
 * max-width column as the verse text so it stays aligned with the body on wide screens.
 */
@Composable
private fun ChapterHeader(title: String, textScale: Float) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.widthIn(max = MAX_READING_WIDTH).fillMaxWidth()) {
            Text(
                text = title,
                style = ReadingStyle.ChapterTitle.scaledBy(textScale),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = Spacing.md)
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                thickness = 0.5.dp,
                // Clearly separates the title block from the first line of verse text below —
                // more than the gap used between ordinary paragraphs.
                modifier = Modifier.padding(bottom = Spacing.xl)
            )
        }
    }
}

/** A section heading or Hebrew subtitle preceding the verse it introduces. */
@Composable
private fun HeadingText(heading: StoredHeading, textScale: Float) {
    if (heading.type == "hebrew_subtitle") {
        Text(
            text = heading.text,
            style = ReadingStyle.HebrewSubtitle.scaledBy(textScale),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Spacing.xs, bottom = Spacing.xs)
        )
    } else {
        Text(
            text = heading.text,
            style = ReadingStyle.SectionHeading.scaledBy(textScale),
            color = MaterialTheme.colorScheme.onSurface,
            // A pericope title needs to read as a firm break from the previous passage,
            // not just a slightly-bolder line butted up against it.
            modifier = Modifier.padding(top = Spacing.lg, bottom = Spacing.sm)
        )
    }
}

/** How the page sets its lines (#439): prose alignment, layout, and the indents, already scaled to the
 *  text size. */
private data class PageLook(
    val align: TextAlign,
    val layout: ReadingLayout,
    val poemStep: TextUnit,
    val paragraphIndent: TextUnit
) {
    /** A prose line; [indent] gives it the paragraph's first-line indent. */
    fun prose(indent: Boolean) = ParagraphStyle(
        textAlign = align,
        textIndent = TextIndent(firstLine = if (indent && layout == ReadingLayout.PARAGRAPHS) paragraphIndent else 0.sp)
    )

    /**
     * A poetry line, never justified (stretching a short line would read as a mistake). A wrapped
     * line hangs deeper than any line starts — past level 2, as printed Bibles set it — so a wrap of
     * a level-1 line is never mistaken for a level-2 line. A line that opens a verse starts one step
     * back, so its number hangs in front of the text and the words line up with the lines around it.
     */
    fun poem(level: Int, opensVerse: Boolean): ParagraphStyle {
        val textStart = poemStep * level
        return ParagraphStyle(
            textAlign = TextAlign.Start,
            textIndent = TextIndent(
                firstLine = if (opensVerse) poemStep * (level - 1) else textStart,
                restLine = poemStep * (maxOf(level, 2) + 1)
            )
        )
    }

    /** A line or paragraph the text marks as its own kind ([ParagraphMark]). */
    fun marked(mark: String, level: Int): ParagraphStyle = when (mark) {
        ParagraphMark.INDENTED -> ParagraphStyle(
            textAlign = align,
            textIndent = TextIndent(firstLine = poemStep * level + paragraphIndent, restLine = poemStep * level)
        )
        ParagraphMark.LIST_ITEM -> ParagraphStyle(
            textAlign = TextAlign.Start,
            textIndent = TextIndent(firstLine = poemStep * (level - 1), restLine = poemStep * level)
        )
        ParagraphMark.RIGHT -> ParagraphStyle(textAlign = TextAlign.End)
        ParagraphMark.CENTER -> ParagraphStyle(textAlign = TextAlign.Center)
        else -> prose(indent = false) // ParagraphMark.MARGIN: a paragraph going on after poetry
    }
}

/** Adds two sp sizes; every size on this page is in sp. */
private operator fun TextUnit.plus(other: TextUnit): TextUnit = (value + other.value).sp

private fun VerseRun.startsLine(): Boolean = poemLevel != null || !sameLine

/** Whether the paragraph opens with a poetry line, or ends with one — a stanza is set off from what's
 *  next to it (#439). */
private fun VerseParagraph.startsWithPoetry(): Boolean = verses.first().richContent?.runs?.firstOrNull()?.poemLevel != null
private fun VerseParagraph.endsWithPoetry(): Boolean =
    verses.last().richContent?.runs?.lastOrNull { it.startsLine() }?.poemLevel != null

/**
 * Builds one flowing paragraph's worth of text from however many verses belong to it, as a run of
 * lines, each its own [ParagraphStyle] (#439): prose in the page's alignment with a first-line indent
 * where a paragraph starts, poetry left-aligned with hanging indents, and the lines the text marks
 * ([ParagraphMark]) as it sets them. Verse numbers render as small superscript markers inline (the
 * chapter's first verse gets the large chapter number instead, when [opensChapter]), words-of-Jesus
 * runs are colored, and a clickable superscript marker follows any run with an attached footnote.
 * Verses with no rich content at all (legacy rows) fall back to their plain text. A verse with an
 * active note gets an inline glyph ([noteGlyphId]) right after its verse number. Alongside the text,
 * tracks each verse's, footnote marker's, and note glyph's character range ([VerseSpan]/
 * [FootnoteSpan]/[NoteSpan]) so a tap or long-press position (resolved to a character offset via the
 * rendered [TextLayoutResult]) can be mapped back to what was actually touched.
 */
private fun paragraphAnnotatedString(
    paragraph: VerseParagraph,
    look: PageLook,
    opensChapter: Boolean,
    wordsOfJesusColor: Color,
    wordsOfJesusOnHighlightColor: Color,
    wordsOfJesusOnSelectionColor: Color,
    footnoteColor: Color,
    verseNumberColor: Color,
    highlightedVerseNumberColor: Color,
    textScale: Float,
    highlightColorsByVerse: Map<VerseLocationDto, Color>,
    selectedVerses: Set<VerseLocationDto>,
    selectionColor: Color,
    noteCountsByVerse: Map<VerseLocationDto, Int>
): ParagraphContent {
    val verseNumberStyle = ReadingStyle.VerseNumber.scaledBy(textScale).toSpanStyle().copy(
        color = verseNumberColor,
        baselineShift = BaselineShift.Superscript
    )
    val highlightedVerseNumberStyle = verseNumberStyle.copy(color = highlightedVerseNumberColor)
    val footnoteMarkerStyle = SpanStyle(
        color = footnoteColor,
        fontSize = 11.sp * textScale,
        baselineShift = BaselineShift.Superscript
    )

    val verseSpans = mutableListOf<VerseSpan>()
    val footnoteSpans = mutableListOf<FootnoteSpan>()
    val noteSpans = mutableListOf<NoteSpan>()
    val backgroundRegions = mutableListOf<BackgroundRegion>()
    val justifiedBlocks = mutableListOf<IntRange>()

    val text = buildAnnotatedString {
        // The line being written: its ParagraphStyle stays pushed until the next line starts, so
        // runs a footnote marker split off (#366) stay on it.
        var lineOpen = false
        var lineIsEmpty = true
        var lineIsPoetry = false
        var lineStart = 0
        var lineJustified = false

        fun endLine() {
            if (!lineOpen) return
            pop()
            if (lineJustified) justifiedBlocks += lineStart until length
        }

        fun startLine(style: ParagraphStyle, poetry: Boolean = false) {
            endLine()
            pushStyle(style)
            lineOpen = true
            lineIsEmpty = true
            lineIsPoetry = poetry
            lineStart = length
            lineJustified = style.textAlign == TextAlign.Justify
        }

        paragraph.verses.forEach { verse ->
            val verseStart = length
            val location = verse.toLocationOrNull()
            val noteCount = location?.let { noteCountsByVerse[it] } ?: 0
            val runs = verse.richContent?.runs
            val isHighlighted = location != null && location in highlightColorsByVerse
            val redLetterColor = when {
                location != null && location in selectedVerses -> wordsOfJesusOnSelectionColor
                isHighlighted -> wordsOfJesusOnHighlightColor
                else -> wordsOfJesusColor
            }
            // The chapter's first words carry the large chapter number, with no indent (#439).
            val chapterNumberHere = opensChapter && verse.verse == 1 && verseStart == 0
            // Only the paragraph's own first line is indented: not a chunk that only continues one.
            val indentFirstLine = paragraph.startsParagraph && !chapterNumberHere

            fun appendVerseOpening() {
                if (chapterNumberHere) {
                    val marked = isHighlighted || (location != null && location in selectedVerses)
                    appendInlineContent(if (marked) CHAPTER_NUMBER_ON_HIGHLIGHT_ID else CHAPTER_NUMBER_ID, "${verse.verse}")
                } else {
                    appendVerseNumber(verse.verse, if (isHighlighted) highlightedVerseNumberStyle else verseNumberStyle)
                }
                if (noteCount > 0) appendNoteGlyph(location!!, noteCount, noteSpans)
            }

            if (runs.isNullOrEmpty()) {
                if (!lineOpen) startLine(look.prose(indent = indentFirstLine)) else if (!lineIsEmpty) append(" ")
                appendVerseOpening()
                append(verse.text.removePrefix(LEGACY_PARAGRAPH_MARKER))
                lineIsEmpty = false
            } else {
                runs.forEachIndexed { index, run ->
                    val opensVerse = index == 0
                    val mark = run.mark
                    when {
                        run.poemLevel != null -> startLine(look.poem(run.poemLevel, opensVerse), poetry = true)
                        // A run a footnote marker split off its poetry line (#366) stays on it.
                        run.sameLine && lineOpen -> {}
                        mark != null && (!lineOpen || run.lineBreakBefore || run.paragraphBreakBefore) ->
                            startLine(look.marked(mark, run.markLevel))
                        !lineOpen -> startLine(look.prose(indent = indentFirstLine))
                        // A new paragraph inside the verse — unless it only goes on after poetry,
                        // which is the same paragraph resuming.
                        run.lineBreakBefore -> startLine(look.prose(indent = !lineIsPoetry))
                        // Prose after a poetry line can't share its line.
                        lineIsPoetry -> startLine(look.prose(indent = false))
                    }
                    // No space before a run that opens with closing punctuation: a footnote marker
                    // split "vacía†, y" into two runs (#366).
                    val gluesToPrevious = !opensVerse && run.text.startsWithClosingPunctuation()
                    if (!lineIsEmpty && !gluesToPrevious) append(" ")
                    if (opensVerse) appendVerseOpening()
                    appendRun(run, redLetterColor, footnoteMarkerStyle, footnoteSpans)
                    lineIsEmpty = false
                }
            }

            val verseEnd = length
            if (location != null) {
                verseSpans += VerseSpan(verseStart until verseEnd, location)
                // Both can apply at once — long-pressing an already-highlighted verse (e.g. to
                // group it into a new selection) shouldn't make its existing highlight color
                // disappear for as long as it stays selected.
                val highlightColor = highlightColorsByVerse[location]
                if (highlightColor != null) {
                    backgroundRegions += BackgroundRegion(verseStart, verseEnd, highlightColor)
                }
                if (location in selectedVerses) {
                    // Drawn after (so on top of) any highlight fill above — a selected,
                    // already-highlighted verse reads as its highlight color dimmed under a
                    // selection scrim, rather than one hiding the other.
                    backgroundRegions += BackgroundRegion(verseStart, verseEnd, selectionColor)
                }
            }
        }
        endLine()
    }

    return ParagraphContent(text, verseSpans, footnoteSpans, noteSpans, backgroundRegions, justifiedBlocks)
}

/** The footnote whose marker is under [position], or within [slopPx] beside it on the same line —
 *  the nearest if two qualify. Hit-tested against the glyph's box, not the caret offset:
 *  [TextLayoutResult.getOffsetForPosition] resolves a tap on the marker's right half to the
 *  position *after* it, which misses the one-character [FootnoteSpan.range]. */
private fun ParagraphContent.footnoteAt(layout: TextLayoutResult, position: Offset, slopPx: Float): FootnoteSpan? =
    footnoteSpans
        .map { span -> span to layout.glyphBox(this, span.range.first) }
        .filter { (_, box) ->
            position.y in box.top..box.bottom && position.x in (box.left - slopPx)..(box.right + slopPx)
        }
        .minByOrNull { (_, box) -> abs(position.x - box.center.x) }
        ?.first

private fun AnnotatedString.Builder.appendVerseNumber(verseNumber: Int?, style: SpanStyle) {
    withStyle(style) { append("${verseNumber ?: ""}") }
    append(" ")
}

private fun AnnotatedString.Builder.appendNoteGlyph(location: VerseLocationDto, count: Int, noteSpans: MutableList<NoteSpan>) {
    val glyphStart = length
    appendInlineContent(noteGlyphId(count), "[note]")
    append(" ")
    noteSpans += NoteSpan(glyphStart until length, location)
}

private fun AnnotatedString.Builder.appendRun(
    run: VerseRun,
    wordsOfJesusColor: Color,
    footnoteMarkerStyle: SpanStyle,
    footnoteSpans: MutableList<FootnoteSpan>
) {
    if (run.isWordsOfJesus) {
        withStyle(SpanStyle(color = wordsOfJesusColor)) { append(run.text) }
    } else {
        append(run.text)
    }

    val noteId = run.footnoteId ?: return
    val markerStart = length
    withStyle(footnoteMarkerStyle) { append(FOOTNOTE_MARKER) }
    footnoteSpans += FootnoteSpan(markerStart until length, noteId)
}

/** Whether a run starts with punctuation that closes what came before (or is empty), so it's
 *  joined to the previous run without a space. */
internal fun String.startsWithClosingPunctuation(): Boolean =
    isEmpty() || first() in ",.;:!?)]}»”’…"
