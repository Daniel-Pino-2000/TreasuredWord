package com.application.bibleapp.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.application.bibleapp.R
import com.application.bibleapp.ui.theme.HighlightColors
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.ui.theme.isCompactHeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource

/** Keeps portrait's card from stretching edge to edge on a wide screen (phones never reach it).
 *  Landscape's one row is as wide as its content instead (#484). */
private val MAX_TOOLBAR_WIDTH = 658.dp

/** Landscape's color circles at full size, 12dp apart: each sits in a 48dp touch area (#248, #484). */
private val LANDSCAPE_SWATCH_SIZE = 36.dp

/** The narrowest a labeled action gets in landscape's row. */
private val LANDSCAPE_ACTION_MIN_WIDTH = 64.dp

/** An icon button (More, Close): Material's minimum touch size. */
private val ICON_BUTTON_SIZE = 48.dp

/**
 * One entry of landscape's More (⋮) menu (#484). Memorize and Compare live there, plus any labeled
 * action the row has no room for; the coming reading tools (Study notes #487, commentaries #503)
 * are added to the same list.
 */
internal class SelectionMenuItem(val label: String, val icon: Painter, val onClick: () -> Unit)

/**
 * A genuinely floating card — margin on every side, all four corners rounded, a real cast
 * shadow — positioned by MainActivity a fixed gap above [MainBottomBar]'s current top edge,
 * never inside its own slot or flush against it: it should read as "hovering over" the bottom
 * chrome, not "docked onto" or "replacing" it. MainActivity recomputes that gap continuously off
 * [MainBottomBar]'s live measured height, so this stays correctly positioned whether the tab row
 * is fully shown, mid-collapse, or fully hidden on scroll.
 *
 * In compact height (a phone in landscape) the card collapses to a single row, as wide as its
 * content, so it no longer covers half the screen (see [LandscapeSelectionRow]).
 *
 * Picking a color applies it and leaves the selection (and this toolbar) open, so a note can
 * still be added to the same verses; Copy, Share, Ask, Memorize (#362), Note and Cancel each end
 * it (Memorize keeps a selection it can't take, with a message saying why). Share asks
 * whether to send text or an image (#254), rather than adding a sixth button that landscape's
 * one row has no room for. [onAsk] null
 * hides Ask ("Ask about this verse", #132), as in release builds until the Bible Helper ships.
 *
 * Compare (#436) and Study (#487, #557) sit in portrait's header, beside Close, rather than as
 * more labeled actions: five already share portrait's row. Study used to hide in a one-item More
 * (⋮) menu there; landscape keeps its More menu (#484).
 */
@Composable
fun VerseSelectionToolbar(
    selectionCount: Int,
    onColorSelected: (Int) -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onShareImage: () -> Unit,
    onAddNote: () -> Unit,
    onMemorize: () -> Unit,
    onCompare: () -> Unit,
    onStudy: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    onAsk: (() -> Unit)? = null
) {
    val compactHeight = isCompactHeight()
    Surface(
        // Portrait is capped so it doesn't stretch across a wide screen; landscape wraps its row.
        modifier = if (compactHeight) modifier else modifier.widthIn(max = MAX_TOOLBAR_WIDTH).fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        shape = MaterialTheme.shapes.large
    ) {
        if (compactHeight) {
            LandscapeSelectionRow(
                onColorSelected = onColorSelected,
                onCopy = onCopy,
                onShare = onShare,
                onShareImage = onShareImage,
                onAddNote = onAddNote,
                onMemorize = onMemorize,
                onCompare = onCompare,
                onStudy = onStudy,
                onCancel = onCancel,
                onAsk = onAsk
            )
        } else {
            Column(
                modifier = Modifier
                    .padding(start = Spacing.lg, end = Spacing.xs, top = Spacing.xs, bottom = Spacing.md)
            ) {
                PortraitSelectionHeader(
                    selectionCount = selectionCount,
                    onCompare = onCompare,
                    onStudy = onStudy,
                    onCancel = onCancel
                )
                HighlightColorSwatchRow(
                    onColorSelected = onColorSelected,
                    modifier = Modifier.padding(end = Spacing.md)
                )
                // Labeled actions, Note emphasized as the one that opens an editor rather than
                // handing the verses off — it gets the filled container, Copy/Share stay quiet.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Spacing.md, end = Spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                ) {
                    val actionModifier = Modifier.weight(1f)
                    SelectionAction(stringResource(R.string.action_copy), rememberVectorPainter(Icons.Outlined.ContentCopy), onCopy, actionModifier)
                    ShareSelectionAction(onShare, onShareImage, actionModifier)
                    onAsk?.let { SelectionAction(stringResource(R.string.title_ask), rememberVectorPainter(Icons.Outlined.QuestionAnswer), it, actionModifier) }
                    SelectionAction(stringResource(R.string.action_memorize), rememberVectorPainter(Icons.Outlined.School), onMemorize, actionModifier)
                    SelectionAction(stringResource(R.string.title_note), painterResource(R.drawable.ic_stylus_note), onAddNote, actionModifier, emphasized = true)
                }
            }
        }
    }
}

/**
 * Portrait's header: "N verses selected · Compare · Study · ✕" (#557). Compare and Study are the
 * same quiet text buttons. Labels give way to icon buttons, with their names as content
 * description and tooltip, rather than wrapping or cutting text: Compare's first (a 360 dp phone
 * in English is ~15 dp short of both), then Study's for a long language, many verses or the
 * largest font.
 */
@Composable
private fun PortraitSelectionHeader(
    selectionCount: Int,
    onCompare: () -> Unit,
    onStudy: () -> Unit,
    onCancel: () -> Unit
) {
    val countText = pluralStringResource(R.plurals.selection_verses_selected, selectionCount, selectionCount)
    val compareLabel = stringResource(R.string.action_compare)
    val studyLabel = stringResource(R.string.action_study)
    // TalkBack and the tooltip say what Study opens, not just "Study".
    val studyName = stringResource(R.string.study_notes_menu)
    val countStyle = MaterialTheme.typography.labelLarge
    val buttonStyle = MaterialTheme.typography.labelLarge
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val available = maxWidth
        // How many labels fit: Study's goes last, as this update's headline feature (#557).
        val labels = remember(available, countText, compareLabel, studyLabel, countStyle, buttonStyle, density) {
            with(density) {
                fun textWidth(text: String, style: androidx.compose.ui.text.TextStyle): Dp =
                    textMeasurer.measure(text, style, maxLines = 1, softWrap = false).size.width.toDp() + 1.dp
                // A TextButton: its content padding either side, the 18dp icon, a gap, the label.
                fun labeledButton(label: String): Dp = maxOf(
                    ButtonDefaults.MinWidth,
                    HEADER_BUTTON_PADDING * 2 + HEADER_ICON_SIZE + Spacing.xs + textWidth(label, buttonStyle)
                )
                val fixed = textWidth(countText, countStyle) + ICON_BUTTON_SIZE
                when {
                    fixed + labeledButton(compareLabel) + labeledButton(studyLabel) <= available -> HeaderLabels.BOTH
                    fixed + ICON_BUTTON_SIZE + labeledButton(studyLabel) <= available -> HeaderLabels.STUDY_ONLY
                    else -> HeaderLabels.NONE
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Shrinks rather than wraps when even the icon buttons leave too little room (German
            // at the largest font).
            FitOnOneLineText(
                text = countText,
                style = countStyle.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                textAlign = TextAlign.Start,
                modifier = Modifier.weight(1f)
            )
            HeaderAction(
                label = compareLabel,
                name = compareLabel,
                icon = rememberVectorPainter(Icons.AutoMirrored.Outlined.CompareArrows),
                onClick = onCompare,
                showLabel = labels == HeaderLabels.BOTH
            )
            HeaderAction(
                label = studyLabel,
                name = studyName,
                icon = rememberVectorPainter(Icons.Outlined.AutoStories),
                onClick = onStudy,
                showLabel = labels != HeaderLabels.NONE
            )
            IconButton(onClick = onCancel) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.selection_cancel))
            }
        }
    }
}

/** Tags the visible label of Compare and Study in portrait's header (#557). */
internal const val HEADER_LABEL_TAG = "selection_header_label"

/** Which of Compare and Study show their labels in portrait's header (#557). */
private enum class HeaderLabels { BOTH, STUDY_ONLY, NONE }

/** TextButton's own horizontal content padding (ButtonDefaults.TextButtonContentPadding). */
private val HEADER_BUTTON_PADDING = 12.dp

/** The header buttons' icon. */
private val HEADER_ICON_SIZE = 18.dp

/**
 * Compare or Study in portrait's header (#557): a text button with [label], or an icon button with
 * [name] as tooltip when there's no room. Either way TalkBack reads [name].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HeaderAction(label: String, name: String, icon: Painter, onClick: () -> Unit, showLabel: Boolean) {
    if (showLabel) {
        // The label in onSurface like the other actions: primary text on this tinted card is just
        // under AA in Parchment light (ThemePaletteContrastTest); the icon keeps the accent.
        TextButton(
            onClick = onClick,
            modifier = Modifier.semantics { contentDescription = name },
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(HEADER_ICON_SIZE)
            )
            Spacer(Modifier.size(Spacing.xs))
            // Only [name] is read; the tag lets a test tell labeled buttons from icon ones.
            Text(label, maxLines = 1, softWrap = false, modifier = Modifier.clearAndSetSemantics { testTag = HEADER_LABEL_TAG })
        }
    } else {
        TooltipBox(
            positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
            tooltip = { PlainTooltip { Text(name) } },
            state = rememberTooltipState()
        ) {
            IconButton(onClick = onClick) {
                Icon(icon, contentDescription = name, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/** A labeled action of landscape's row; the ones that can't fit move into More, last first. */
private class LabeledAction(val label: String, val icon: Painter, val onClick: () -> Unit, val emphasized: Boolean = false)

/**
 * Landscape's one row (#484): the three-row card is ~200dp tall there, more than half the screen,
 * and hides the very verses being selected. Close at the end stands in for the "N verses selected"
 * header, which the highlighted verses already show.
 *
 * Copy, Share, Ask and Note keep their labels, the five colors keep full-size circles 12dp apart,
 * and the less used Memorize and Compare go in a More (⋮) menu. The colors used to take only what
 * the actions left, and squeezed edge to edge. When a long translation or a large font still
 * doesn't fit, the last labeled actions (Note, then Ask) move into More too, so the colors never
 * shrink. Copy and Share stay: Share's own text-or-image menu can't nest in another.
 */
@Composable
private fun LandscapeSelectionRow(
    onColorSelected: (Int) -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onShareImage: () -> Unit,
    onAddNote: () -> Unit,
    onMemorize: () -> Unit,
    onCompare: () -> Unit,
    onStudy: () -> Unit,
    onCancel: () -> Unit,
    onAsk: (() -> Unit)?
) {
    val copyLabel = stringResource(R.string.action_copy)
    val shareLabel = stringResource(R.string.action_share)
    // Copy and Share always stay in the row; these can move into More, from the end.
    val movable = buildList {
        onAsk?.let { add(LabeledAction(stringResource(R.string.title_ask), rememberVectorPainter(Icons.Outlined.QuestionAnswer), it)) }
        add(LabeledAction(stringResource(R.string.title_note), painterResource(R.drawable.ic_stylus_note), onAddNote, emphasized = true))
    }
    val alwaysInMore = listOf(
        SelectionMenuItem(stringResource(R.string.action_memorize), rememberVectorPainter(Icons.Outlined.School), onMemorize),
        SelectionMenuItem(stringResource(R.string.compare_title), rememberVectorPainter(Icons.AutoMirrored.Outlined.CompareArrows), onCompare),
        SelectionMenuItem(stringResource(R.string.study_notes_menu), rememberVectorPainter(Icons.Outlined.AutoStories), onStudy)
    )

    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelMedium
    val density = LocalDensity.current
    // Each action is as wide as its label, at least 64dp: what the Row will give it.
    fun actionWidth(label: String): Dp = with(density) {
        val text = textMeasurer.measure(label, labelStyle, maxLines = 1, softWrap = false).size.width.toDp()
        maxOf(LANDSCAPE_ACTION_MIN_WIDTH, text + 1.dp)
    }
    val startPadding = Spacing.md
    val endPadding = Spacing.xs
    val gap = Spacing.xs

    BoxWithConstraints {
        val available = maxWidth
        // How many of [movable] fit beside Copy, Share, the colors, More and Close.
        val shownCount = remember(available, copyLabel, shareLabel, movable.map { it.label }, labelStyle, density) {
            val fixed = startPadding + endPadding +
                actionWidth(copyLabel) + actionWidth(shareLabel) +
                SWATCH_TOUCH_SIZE * HighlightColors.palette.size + ICON_BUTTON_SIZE * 2 + gap * 4
            var count = movable.size
            while (count > 0 && fixed + movable.take(count).fold(0.dp) { sum, a -> sum + actionWidth(a.label) + gap } > available) {
                count--
            }
            count
        }
        val shown = movable.take(shownCount)
        val moreItems = movable.drop(shownCount).map { SelectionMenuItem(it.label, it.icon, it.onClick) } + alwaysInMore

        Row(
            modifier = Modifier.padding(start = startPadding, end = endPadding, top = Spacing.xs, bottom = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            val actionModifier = Modifier.widthIn(min = LANDSCAPE_ACTION_MIN_WIDTH)
            SelectionAction(copyLabel, rememberVectorPainter(Icons.Outlined.ContentCopy), onCopy, actionModifier)
            ShareSelectionAction(onShare, onShareImage, actionModifier)
            shown.forEach { SelectionAction(it.label, it.icon, it.onClick, actionModifier, emphasized = it.emphasized) }
            HighlightColorSwatchRow(
                onColorSelected = onColorSelected,
                swatchSize = LANDSCAPE_SWATCH_SIZE,
                modifier = Modifier.width(SWATCH_TOUCH_SIZE * HighlightColors.palette.size)
            )
            SelectionMoreMenu(moreItems)
            IconButton(onClick = onCancel) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.selection_cancel))
            }
        }
    }
}

/** The ⋮ button and its menu of [items] (#484). */
@Composable
private fun SelectionMoreMenu(items: List<SelectionMenuItem>) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menuOpen = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.selection_more))
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.label) },
                    leadingIcon = { Icon(item.icon, contentDescription = null) },
                    onClick = {
                        menuOpen = false
                        item.onClick()
                    }
                )
            }
        }
    }
}

/** Share, opening the text-or-image choice anchored to the button itself. */
@Composable
private fun ShareSelectionAction(onShareText: () -> Unit, onShareImage: () -> Unit, modifier: Modifier) {
    var menuOpen by remember { mutableStateOf(false) }
    SelectionAction(
        label = stringResource(R.string.action_share),
        icon = rememberVectorPainter(Icons.Outlined.Share),
        onClick = { menuOpen = true },
        modifier = modifier,
        menu = {
            ShareChoiceMenu(
                expanded = menuOpen,
                onDismiss = { menuOpen = false },
                onShareText = onShareText,
                onShareImage = onShareImage
            )
        }
    )
}

/** Tags each action's icon-and-label column, so a test can check it's centered on its button (#269). */
internal const val SELECTION_ACTION_CONTENT_TAG = "selection_action_content"

@Composable
private fun SelectionAction(
    label: String,
    icon: Painter,
    onClick: () -> Unit,
    modifier: Modifier,
    emphasized: Boolean = false,
    menu: (@Composable () -> Unit)? = null
) {
    // Solid primary, not primaryContainer — the container tone sits too close to this card's own
    // tonal surface to read as emphasis.
    val container = if (emphasized) MaterialTheme.colorScheme.primary else Color.Transparent
    val content = if (emphasized) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = container,
        contentColor = content
    ) {
        // The Box anchors [menu]'s popup to this button. It takes the button's full width but,
        // unlike a Surface's only child, doesn't stretch what's inside it, so it centers the
        // icon and label itself; without that they sat at the left edge of the filled Note (#269).
        Box(contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.padding(vertical = Spacing.sm).testTag(SELECTION_ACTION_CONTENT_TAG),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                Icon(painter = icon, contentDescription = null, modifier = Modifier.size(22.dp))
                // One line, shrunk to fit: five actions share portrait's row (#362).
                FitOnOneLineText(label, MaterialTheme.typography.labelMedium)
            }
            menu?.invoke()
        }
    }
}
