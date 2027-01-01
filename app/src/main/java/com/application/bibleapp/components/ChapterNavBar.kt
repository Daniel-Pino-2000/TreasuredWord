package com.application.bibleapp.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.application.bibleapp.R
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.utils.BookAbbreviations

/** A place the reader can go: a book and one of its chapters. */
data class ChapterStop(val book: Int, val chapter: Int)

/** Where the previous arrow goes: the chapter before, or the last chapter of the book before
 *  (as [com.application.bibleapp.viewmodel.BibleViewModel.previousChapter] does). Null on Genesis 1. */
fun previousStop(book: Int, chapter: Int, chapterCount: (Int) -> Int): ChapterStop? = when {
    chapter > 1 -> ChapterStop(book, chapter - 1)
    book > 1 -> ChapterStop(book - 1, chapterCount(book - 1))
    else -> null
}

/** Where the next arrow goes: the chapter after, or chapter 1 of the next book. Null at the end. */
fun nextStop(book: Int, chapter: Int, chapterCount: (Int) -> Int, bookCount: Int): ChapterStop? = when {
    chapter < chapterCount(book) -> ChapterStop(book, chapter + 1)
    book < bookCount -> ChapterStop(book + 1, 1)
    else -> null
}

/** What an arrow's pill says: [book] over [chapter] at a book's edge, else just [chapter]. */
data class StopLabel(val book: String?, val chapter: String)

/** What an arrow's pill says (#440, #581): just the chapter number inside the same book ("2"),
 *  and at a book's edge the other book's short name over the chapter it goes to ("Rom" / "16"),
 *  so the arrows say where they go and both pills stay the same width. */
fun stopLabel(currentBook: Int, stop: ChapterStop, bookName: (Int) -> String): StopLabel =
    if (stop.book == currentBook) {
        StopLabel(book = null, chapter = stop.chapter.toString())
    } else {
        StopLabel(book = BookAbbreviations.abbreviate(stop.book, bookName(stop.book)), chapter = stop.chapter.toString())
    }

/**
 * The reader's chapter row (#440, "Bar 2"): a pill on each side that says where it goes
 * ("‹ 2", "4 ›"), and between them the book name, small and uppercase, over the chapter number,
 * large in the reading serif. Tapping the middle opens the book picker.
 *
 * The number rolls like an odometer on every change: up when moving forward, down when moving
 * back, by the book/chapter order rather than which arrow was tapped, so a swipe or a jump from
 * the picker rolls the right way too. A light spring gives it a small settle at the end. Compose
 * scales these with the system animation setting, so "Remove animations" makes them instant.
 *
 * [compact] is the landscape variant in the top app bar's title slot (see MainActivity): the
 * pieces sit snugly at the start, with shorter pills and a smaller number to fit the bar.
 */
@Composable
fun ChapterNavBar(
    currentBook: Int,
    bookName: (Int) -> String,
    currentChapter: Int,
    previous: ChapterStop?,
    next: ChapterStop?,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSelectBook: () -> Unit,
    compact: Boolean = false
) {
    Row(
        modifier = if (compact) {
            Modifier
        } else {
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.lg, vertical = Spacing.sm)
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (compact) Arrangement.spacedBy(Spacing.sm) else Arrangement.SpaceBetween
    ) {
        DestinationPill(
            forward = false,
            label = previous?.let { stopLabel(currentBook, it, bookName) },
            description = previous?.let {
                stringResource(R.string.chapter_go_previous, "${bookName(it.book)} ${it.chapter}")
            } ?: stringResource(R.string.chapter_previous),
            onClick = onPrevious,
            compact = compact
        )
        ChapterLabel(
            position = ChapterStop(currentBook, currentChapter),
            bookName = bookName,
            onClick = onSelectBook,
            compact = compact,
            // Measured after both pills, so when the row runs out of room (the largest font, or
            // two book names) the middle shrinks its book name instead of squeezing the next
            // pill off the screen (#569). Not filled: it keeps its own width when there's room.
            modifier = Modifier.weight(1f, fill = false)
        )
        DestinationPill(
            forward = true,
            label = next?.let { stopLabel(currentBook, it, bookName) },
            description = next?.let {
                stringResource(R.string.chapter_go_next, "${bookName(it.book)} ${it.chapter}")
            } ?: stringResource(R.string.chapter_next),
            onClick = onNext,
            compact = compact
        )
    }
}

/** An arrow with where it goes beside it. [label] null means there's nowhere to go: the pill
 *  stays (so the row doesn't shift on Genesis 1 or Revelation 22) but is dimmed and inert.
 *  Both pills have one fixed width whatever they say, so the middle stays centered (#581). */
@Composable
private fun DestinationPill(
    forward: Boolean,
    label: StopLabel?,
    description: String,
    onClick: () -> Unit,
    compact: Boolean
) {
    val enabled = label != null
    val height = if (compact) COMPACT_PILL_HEIGHT else PILL_HEIGHT
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        // A step darker than the bottom bar's surfaceContainer in light mode and lighter in
        // dark, so the pill always shows (ThemePaletteContrastTest: "chapter pill").
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .size(width = PILL_WIDTH, height = height)
            .alpha(if (enabled) 1f else 0.38f)
            .semantics { contentDescription = description }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(
                start = if (forward) Spacing.sm else Spacing.xs,
                end = if (forward) Spacing.xs else Spacing.sm
            )
        ) {
            if (!forward) ArrowIcon(forward = false)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clearAndSetSemantics { }
            ) {
                when {
                    label == null -> Unit
                    label.book == null -> FitOnOneLineText(
                        text = label.chapter,
                        style = MaterialTheme.typography.labelLarge
                    )
                    // Shrinks rather than cuts at the largest font; the description says it whole.
                    else -> TwoLineStop(label.book, label.chapter, height)
                }
            }
            if (forward) ArrowIcon(forward = true)
        }
    }
}

/** "Rom" over "16" (#581). The two lines stop growing with the system font at a scale that still
 *  fits the pill's height (as the compact middle label does, #569), so at 200% they don't spill
 *  out of it; below that scale the density is left as it is. */
@Composable
private fun TwoLineStop(book: String, chapter: String, pillHeight: Dp) {
    val density = LocalDensity.current
    val cappedScale = twoLineStopFontScale(density.fontScale, pillHeight.value)
    CompositionLocalProvider(
        LocalDensity provides if (cappedScale != null) Density(density.density, cappedScale) else density
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FitOnOneLineText(
                text = book,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = STOP_BOOK_SIZE.sp,
                    lineHeight = STOP_BOOK_LINE.sp,
                    // "1 كورن": the number goes first from the right, as Arabic and Hebrew read.
                    textDirection = TextDirection.Content
                ),
                ellipsizeTooLong = true
            )
            FitOnOneLineText(
                text = chapter,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = STOP_CHAPTER_SIZE.sp,
                    lineHeight = STOP_CHAPTER_LINE.sp
                )
            )
        }
    }
}

private val PILL_HEIGHT = 48.dp
private val COMPACT_PILL_HEIGHT = 40.dp

/** Both pills', portrait and landscape (#661): after the arrow and the padding it leaves 36 dp for
 *  the label, enough for "1 Thes" at nearly its full size. Any slimmer and that shrinks too far. */
private val PILL_WIDTH = 72.dp

/** The most the book name may take in the landscape top bar, so the bar's buttons keep their room.
 *  Portrait needs no cap: there the row itself limits it to what the pills leave (#661). */
private val COMPACT_BOOK_MAX_WIDTH = 144.dp

private const val STOP_BOOK_SIZE = 12
private const val STOP_BOOK_LINE = 14
private const val STOP_CHAPTER_SIZE = 13
private const val STOP_CHAPTER_LINE = 15

/** The two-line label's line heights together, in sp. */
internal const val STOP_LABEL_LINES_SP = STOP_BOOK_LINE + STOP_CHAPTER_LINE

/** The font scale the two-line pill label is drawn at in a pill [pillHeightDp] tall, or null to
 *  leave the system's as it is: its lines may fill the pill but for 2 dp (#581). */
internal fun twoLineStopFontScale(fontScale: Float, pillHeightDp: Float): Float? {
    val max = (pillHeightDp - 2f) / STOP_LABEL_LINES_SP
    return if (fontScale > max) max else null
}

@Composable
private fun ArrowIcon(forward: Boolean) {
    Icon(
        imageVector = if (forward) Icons.AutoMirrored.Filled.KeyboardArrowRight else Icons.AutoMirrored.Filled.KeyboardArrowLeft,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(24.dp)
    )
}

/** The "you are here" label: book name over a rolling chapter number. One button for TalkBack
 *  ("John 3, choose book and chapter"), not two pieces of text. */
@Composable
private fun ChapterLabel(
    position: ChapterStop,
    bookName: (Int) -> String,
    onClick: () -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val current = "${bookName(position.book)} ${position.chapter}"
    val description = stringResource(R.string.chapter_choose, current)
    // In the landscape top bar the two lines grow with the system font and at 200% hung below
    // the bar over the chapter's first heading (#569): there they stop growing at a scale that
    // still fits the bar. Below that scale the density is left as it is, nonlinear scaling and all.
    val density = LocalDensity.current
    val cappedScale = if (compact) compactLabelFontScale(density.fontScale) else null
    CompositionLocalProvider(
        LocalDensity provides if (cappedScale != null) Density(density.density, cappedScale) else density
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = modifier
                .clip(MaterialTheme.shapes.large)
                .clickable(onClick = onClick)
                .clearAndSetSemantics {
                    contentDescription = description
                    role = Role.Button
                    onClick { onClick(); true }
                }
                .padding(horizontal = Spacing.lg, vertical = if (compact) 0.dp else Spacing.xs)
        ) {
            AnimatedContent(
                targetState = position.book,
                transitionSpec = { fadeIn(tween(LABEL_FADE_MS)) togetherWith fadeOut(tween(LABEL_FADE_MS)) },
                label = "chapterBook"
            ) { book ->
                // Shrinks rather than cuts ("1 CORINT…", #569).
                FitOnOneLineText(
                    text = bookName(book).uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.5.sp,
                        fontSize = if (compact) COMPACT_BOOK_SIZE.sp else 11.sp,
                        lineHeight = if (compact) COMPACT_BOOK_LINE.sp else 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = if (compact) Modifier.widthIn(max = COMPACT_BOOK_MAX_WIDTH) else Modifier
                )
            }
            AnimatedContent(
                targetState = position,
                transitionSpec = {
                    val forward = ordinal(targetState) >= ordinal(initialState)
                    val roll = spring(
                        dampingRatio = 0.72f,
                        stiffness = Spring.StiffnessMediumLow,
                        visibilityThreshold = IntOffset.VisibilityThreshold
                    )
                    (slideInVertically(roll) { height -> if (forward) height else -height } +
                        fadeIn(tween(ROLL_FADE_MS))) togetherWith
                        (slideOutVertically(roll) { height -> if (forward) -height else height } +
                            fadeOut(tween(ROLL_FADE_MS))) using
                        // Clipped to the number's own box, so the digits roll through a window
                        // instead of sliding over the book name.
                        SizeTransform(clip = true)
                },
                contentAlignment = Alignment.Center,
                label = "chapterNumber"
            ) { stop ->
                Text(
                    text = stop.chapter.toString(),
                    style = TextStyle(
                        fontFamily = FontFamily.Serif,
                        fontSize = if (compact) 22.sp else 30.sp,
                        lineHeight = if (compact) COMPACT_NUMBER_LINE.sp else 36.sp
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

private const val COMPACT_BOOK_SIZE = 10
private const val COMPACT_BOOK_LINE = 12
private const val COMPACT_NUMBER_LINE = 26

/** The compact label's two line heights together, in sp. */
internal const val COMPACT_LABEL_LINES_SP = COMPACT_BOOK_LINE + COMPACT_NUMBER_LINE

/** The largest font scale at which the compact label still fits the landscape top bar (56 dp,
 *  `COMPACT_TOP_BAR_HEIGHT` in TopBar.kt): 38 sp × 1.4 = 53 dp (#569). */
internal const val COMPACT_LABEL_MAX_FONT_SCALE = 1.4f

/** The font scale the compact label is drawn at, or null to leave the system's as it is. */
internal fun compactLabelFontScale(fontScale: Float): Float? =
    if (fontScale > COMPACT_LABEL_MAX_FONT_SCALE) COMPACT_LABEL_MAX_FONT_SCALE else null

private const val LABEL_FADE_MS = 180
private const val ROLL_FADE_MS = 160

/** A monotonic-enough sort key for a place, to tell which of two comes later. */
private fun ordinal(position: ChapterStop): Int = position.book * 1000 + position.chapter
