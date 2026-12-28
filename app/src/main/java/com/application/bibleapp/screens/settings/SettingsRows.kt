package com.application.bibleapp.screens.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.vector.ImageVector
import com.application.bibleapp.components.GroupedDivider
import com.application.bibleapp.components.GroupedRow
import com.application.bibleapp.components.GroupedSection
import com.application.bibleapp.utils.TextUtils.normalizeForSearch

/**
 * One entry in a Settings card (#598), with the words Settings' search finds it by: its title,
 * summary and choices as shown, so they're already in the app's language.
 *
 * A [searchOnly] entry is a setting that lives one page down (the reader's text, the account).
 * It's left out of the page itself, but searching for it still finds it.
 */
internal class SettingsRow(
    val key: String,
    val searchTexts: List<String>,
    val searchOnly: Boolean = false,
    val content: @Composable ColumnScope.() -> Unit
)

/** A card of entries under its heading; the account card has none. */
internal class SettingsGroup(val title: String?, val rows: List<SettingsRow>)

/** The usual entry: a [GroupedRow] found by everything it says. [isWarning] shows it in red. */
internal fun settingsRow(
    key: String,
    title: String,
    icon: ImageVector,
    subtitle: String? = null,
    value: String? = null,
    searchOnly: Boolean = false,
    isWarning: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null
) = SettingsRow(key, listOfNotNull(title, subtitle, value), searchOnly) {
    val accent = if (isWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    GroupedRow(
        title = title,
        subtitle = subtitle,
        value = value,
        icon = icon,
        iconTint = accent,
        titleColor = if (isWarning) accent else MaterialTheme.colorScheme.onSurface,
        trailing = trailing,
        onClick = onClick
    )
}

/**
 * Whether a setting saying [texts] is one the person means by [query]: every word typed is
 * somewhere in it, ignoring case and accents. Anywhere, not only at the start of a word as verse
 * search does: "Übersetzung" must find German's "Bibelübersetzung", and a list this short has no
 * noise to keep out.
 */
internal fun matchesSettingsSearch(texts: List<String>, query: String): Boolean {
    val words = query.normalizeForSearch().split(" ").filter { it.isNotEmpty() }
    val text = texts.joinToString(" ") { it.normalizeForSearch() }
    return words.all { it in text }
}

/** What Settings shows for [query]: the whole page while it's blank, else only the entries that
 *  match and the cards that still have any. */
internal fun filterSettings(groups: List<SettingsGroup>, query: String): List<SettingsGroup> {
    val searching = query.normalizeForSearch().isNotEmpty()
    return groups
        .map { group ->
            SettingsGroup(
                group.title,
                group.rows.filter { if (searching) matchesSettingsSearch(it.searchTexts, query) else !it.searchOnly }
            )
        }
        .filter { it.rows.isNotEmpty() }
}

@Composable
internal fun SettingsCard(group: SettingsGroup) {
    GroupedSection(title = group.title) {
        group.rows.forEachIndexed { index, row ->
            key(row.key) {
                if (index > 0) GroupedDivider()
                row.content(this)
            }
        }
    }
}
