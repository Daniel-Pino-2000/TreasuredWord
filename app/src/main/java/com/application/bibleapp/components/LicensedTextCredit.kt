package com.application.bibleapp.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.application.bibleapp.R
import com.application.bibleapp.ui.theme.Spacing

/**
 * A licensed Bible's credit next to its quoted verses (#434, #436): its tag linked to the
 * publisher, as after every quote, then the notice word for word (docs/bible-licensing.md: the
 * license doesn't clearly allow the tag alone in an app). One line, so it doesn't crowd what it's
 * under; a tap shows it all. Used under Home's verse card and on Compare's cards.
 *
 * When that one line can't hold the tag and a readable start of the notice (the system font at
 * its largest, a narrow column), the whole credit is shown wrapped instead (#572): one line
 * there was "NASB 2020 · New Americ…", which said nothing, and a long tag could be cut itself.
 */
@Composable
fun LicensedTextCredit(
    tag: String,
    publisherUrl: String,
    notice: String,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Center,
    horizontalPadding: Dp = Spacing.sm
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val linkColor = versionTagLinkColor
    val style = MaterialTheme.typography.labelSmall
    val text = buildAnnotatedString {
        appendVersionTag(tag, publisherUrl, linkColor, onOpenLink)
        append(" · ")
        append(notice)
    }
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val measurer = rememberTextMeasurer()
        val textWidth = constraints.maxWidth - 2 * with(density) { horizontalPadding.roundToPx() }
        val boundedWidth = constraints.hasBoundedWidth
        val whole = remember(tag, notice, style, textWidth, density, boundedWidth) {
            boundedWidth && !creditFitsOnOneLine(
                prefixWidth = measurer.measure(creditPrefix(tag, notice), style, maxLines = 1, softWrap = false).size.width,
                availableWidth = textWidth
            )
        }
        if (whole) {
            LinkText(
                text = text,
                style = style,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = textAlign,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .padding(horizontal = horizontalPadding)
            )
        } else {
            LinkText(
                text = text,
                style = style,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = textAlign,
                maxLines = if (expanded) Int.MAX_VALUE else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        onClickLabel = stringResource(
                            if (expanded) R.string.verse_card_notice_collapse else R.string.verse_card_notice_expand
                        )
                    ) { expanded = !expanded }
                    .minimumInteractiveComponentSize()
                    .padding(horizontal = horizontalPadding)
                    .animateContentSize()
            )
        }
    }
}

/** How much of the notice the one-line credit must show to be worth keeping to one line (#572). */
internal const val CREDIT_MIN_NOTICE_CHARS = 24

/** The least the one-line credit must show: the whole tag, then the notice's start and the ellipsis. */
internal fun creditPrefix(tag: String, notice: String): String =
    "$tag · ${notice.take(CREDIT_MIN_NOTICE_CHARS).trimEnd()}…"

/** Whether [creditPrefix], [prefixWidth] wide, fits the line's [availableWidth] (both in px). */
internal fun creditFitsOnOneLine(prefixWidth: Int, availableWidth: Int): Boolean = prefixWidth <= availableWidth
