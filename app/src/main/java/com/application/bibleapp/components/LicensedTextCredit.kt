package com.application.bibleapp.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.buildAnnotatedString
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
    Text(
        text = buildAnnotatedString {
            appendVersionTag(tag, publisherUrl, linkColor, onOpenLink)
            append(" · ")
            append(notice)
        },
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = textAlign,
        maxLines = if (expanded) Int.MAX_VALUE else 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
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
