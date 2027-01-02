package com.application.bibleapp.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.application.bibleapp.R
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.viewmodel.TranslationCredit

/** Where every downloadable Bible's text comes from; the credit names it next to its link. */
private const val BIBLE_TEXT_SOURCE_NAME = "bible.helloao.org"
private const val BIBLE_TEXT_SOURCE_URL = "https://bible.helloao.org"

/**
 * The credit under the last verse of every chapter (#98, #366): the translation's title, its license
 * (most downloadable Bibles require the credit, and some a notice), and where the text came from.
 * At the end of the chapter rather than only in the version picker, so it's always with the text
 * it credits, on- or offline. [onOpenLink] gets https URLs for ExternalLinks.openPage.
 */
@Composable
fun TranslationCreditFooter(
    credit: TranslationCredit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    val linkStyles = TextLinkStyles(
        style = SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
    )
    val publicDomain = stringResource(R.string.translation_credit_public_domain)
    val licenseLabel = stringResource(R.string.translation_credit_license)
    val source = stringResource(R.string.translation_credit_source, BIBLE_TEXT_SOURCE_NAME)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
            thickness = 0.5.dp,
            modifier = Modifier.padding(bottom = Spacing.sm)
        )
        val labelUrl = credit.labelUrl
        LinkText(
            text = if (credit.linkedLabel != null && labelUrl != null) {
                linkedName(credit.title, credit.linkedLabel, linkStyles) { onOpenLink(labelUrl) }
            } else {
                AnnotatedString(credit.title)
            },
            style = MaterialTheme.typography.labelLarge,
            color = textColor
        )

        val license = credit.license
        when {
            credit.isBundled -> Text(text = publicDomain, style = MaterialTheme.typography.bodySmall, color = textColor)
            license != null -> LinkText(
                text = buildAnnotatedString {
                    if (license.publicDomain) append("$publicDomain · ")
                    withLink(LinkAnnotation.Clickable("license", linkStyles) { onOpenLink(license.url) }) {
                        // A licensed Bible links its publisher's site by name, as its license asks
                        // (Lockman: "a clickable link to LOCKMAN's web site", #366).
                        append(if (credit.isLicensed) license.url.removePrefix("https://").removePrefix("www.") else licenseLabel)
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = textColor
            )
        }
        license?.notice?.let { notice ->
            Text(text = notice, style = MaterialTheme.typography.bodySmall, color = textColor)
        }
        // A licensed Bible's text comes through the YouVersion Platform, whose terms don't allow
        // using its name in the app (docs/bible-licensing.md); its publisher is credited above.
        if (!credit.isBundled && !credit.isLicensed) {
            LinkText(
                text = linkedName(source, BIBLE_TEXT_SOURCE_NAME, linkStyles) { onOpenLink(BIBLE_TEXT_SOURCE_URL) },
                style = MaterialTheme.typography.bodySmall,
                color = textColor
            )
        }
    }
}

/**
 * [text] with the last [name] in it made a link ("NET Bible (NET)" links the label, not the title);
 * plain text if a translation dropped the name.
 */
private fun linkedName(text: String, name: String, styles: TextLinkStyles, onClick: () -> Unit): AnnotatedString {
    val start = text.lastIndexOf(name)
    if (start < 0) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text.substring(0, start))
        withLink(LinkAnnotation.Clickable(name, styles) { onClick() }) { append(name) }
        append(text.substring(start + name.length))
    }
}
