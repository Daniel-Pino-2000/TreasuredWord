package com.application.bibleapp.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.application.bibleapp.R
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.ui.theme.isCompactHeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource

/** Keeps the card from stretching edge to edge in landscape. Wide enough that landscape's one row
 *  leaves the five color swatches their 48dp touch areas (#248): 480dp left them about 190dp.
 *  Memorize (#362) added a 64dp action, so it grew by as much, and Compare's icon (#436) 48dp. */
private val MAX_TOOLBAR_WIDTH = 658.dp

/** Landscape's one row with Ask too (#132): four actions at 480dp left the five 36dp color swatches
 *  about 140dp, and the last one was cut off; 620dp left them about 280dp (#248), and Memorize
 *  (#362) added 70dp more, Compare (#436) 48dp. */
private val MAX_TOOLBAR_WIDTH_WITH_ASK = 738.dp

/**
 * A genuinely floating card — margin on every side, all four corners rounded, a real cast
 * shadow — positioned by MainActivity a fixed gap above [MainBottomBar]'s current top edge,
 * never inside its own slot or flush against it: it should read as "hovering over" the bottom
 * chrome, not "docked onto" or "replacing" it. MainActivity recomputes that gap continuously off
 * [MainBottomBar]'s live measured height, so this stays correctly positioned whether the tab row
 * is fully shown, mid-collapse, or fully hidden on scroll.
 *
 * In compact height (a phone in landscape) the card collapses to a single row and is capped at
 * [MAX_TOOLBAR_WIDTH], so it no longer covers half the screen.
 *
 * Picking a color applies it and leaves the selection (and this toolbar) open, so a note can
 * still be added to the same verses; Copy, Share, Ask, Memorize (#362), Note and Cancel each end
 * it (Memorize keeps a selection it can't take, with a message saying why). Share asks
 * whether to send text or an image (#254), rather than adding a sixth button that landscape's
 * one row has no room for. [onAsk] null
 * hides Ask ("Ask about this verse", #132), as in release builds until the Bible Helper ships.
 *
 * Compare (#436) sits in the header, beside Close, rather than as a sixth labeled action: five
 * already share portrait's row. Landscape's one row shows only its icon there.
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
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    onAsk: (() -> Unit)? = null
) {
    val compactHeight = isCompactHeight()
    val maxWidth = if (compactHeight && onAsk != null) MAX_TOOLBAR_WIDTH_WITH_ASK else MAX_TOOLBAR_WIDTH
    Surface(
        // Capped so it doesn't stretch across a landscape screen (portrait phones never hit the cap).
        modifier = modifier.widthIn(max = maxWidth).fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        shape = MaterialTheme.shapes.large
    ) {
        if (compactHeight) {
            // One row in landscape — the three-row card is ~200dp tall there, more than half the
            // screen, and hides the very verses being selected. Close at the end stands in for
            // the "N verses selected" header, which the highlighted verses already show.
            Row(
                modifier = Modifier.padding(start = Spacing.md, end = Spacing.xs, top = Spacing.xs, bottom = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                HighlightColorSwatchRow(
                    onColorSelected = onColorSelected,
                    swatchSize = 36.dp,
                    modifier = Modifier.weight(1f)
                )
                val actionModifier = Modifier.widthIn(min = 64.dp)
                SelectionAction(stringResource(R.string.action_copy), rememberVectorPainter(Icons.Outlined.ContentCopy), onCopy, actionModifier)
                ShareSelectionAction(onShare, onShareImage, actionModifier)
                onAsk?.let { SelectionAction(stringResource(R.string.title_ask), rememberVectorPainter(Icons.Outlined.QuestionAnswer), it, actionModifier) }
                SelectionAction(stringResource(R.string.action_memorize), rememberVectorPainter(Icons.Outlined.School), onMemorize, actionModifier)
                SelectionAction(stringResource(R.string.title_note), painterResource(R.drawable.ic_stylus_note), onAddNote, actionModifier, emphasized = true)
                IconButton(onClick = onCompare) {
                    Icon(Icons.AutoMirrored.Outlined.CompareArrows, contentDescription = stringResource(R.string.compare_title))
                }
                IconButton(onClick = onCancel) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.selection_cancel))
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .padding(start = Spacing.lg, end = Spacing.xs, top = Spacing.xs, bottom = Spacing.md)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = pluralStringResource(R.plurals.selection_verses_selected, selectionCount, selectionCount),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    // The label in onSurface like the other actions: primary text on this tinted card
                    // is just under AA in Parchment light (ThemePaletteContrastTest); the icon keeps the accent.
                    TextButton(
                        onClick = onCompare,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.CompareArrows,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.size(Spacing.xs))
                        Text(stringResource(R.string.action_compare))
                    }
                    IconButton(onClick = onCancel) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.selection_cancel))
                    }
                }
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
