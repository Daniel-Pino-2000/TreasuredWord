package com.application.bibleapp.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.application.bibleapp.R
import com.application.bibleapp.data.remote.LanguageOption
import com.application.bibleapp.data.remote.matches
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.ui.theme.isCompactHeight
import com.application.bibleapp.ui.theme.isKeyboardOpenOrOpening
import kotlinx.coroutines.launch

/**
 * The version picker's language chip (#485): a full-height sheet titled "Language" with a search
 * field, "All languages", the [suggested] languages, then [options] A–Z. Searching shows one list
 * of matches ([matches]: own name, app-language name or English name, accents and case folded).
 *
 * Built on [TextEntrySheet], so in landscape with the keyboard up the field keeps the room above
 * it: the title and drag handle step aside while typing (#225, #228).
 *
 * @param chosenCode the language the list is narrowed to, or null for all of them.
 * @param onChoose the code chosen, or null for "All languages"; the sheet then closes.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun LanguagePickerSheet(
    options: List<LanguageOption>,
    suggested: List<LanguageOption>,
    chosenCode: String?,
    onChoose: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    val compactHeight = isCompactHeight()
    val choose: (String?) -> Unit = { code ->
        onChoose(code)
        scope.launch { sheetState.hide() }.invokeOnCompletion { if (!sheetState.isVisible) onDismiss() }
    }

    TextEntrySheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        // Every dp counts in landscape; the sheet still drags without the handle.
        dragHandle = if (compactHeight) null else ({ BottomSheetDefaults.DragHandle() })
    ) {
        // Read inside the sheet's window: only it sees the keyboard move.
        val typingInCompactHeight = compactHeight && isKeyboardOpenOrOpening()
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .navigationBarsPadding()
                .imePadding()
        ) {
            if (!typingInCompactHeight) {
                Text(
                    text = stringResource(R.string.language_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier
                        .padding(horizontal = Spacing.lg, vertical = Spacing.sm)
                        .semantics { heading() }
                )
            }
            SearchBar(
                searchText = query,
                onTextChange = { query = it },
                placeholder = stringResource(R.string.language_search_placeholder)
            )
            val searching = query.isNotBlank()
            val matches = remember(options, query) { if (searching) options.filter { it.matches(query) } else options }

            if (searching && matches.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(Spacing.lg), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.language_no_match, query.trim()),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                return@Column
            }

            LazyColumn(modifier = Modifier.weight(1f)) {
                if (!searching) {
                    item(key = "all") {
                        LanguageRow(
                            title = stringResource(R.string.version_filter_all_languages),
                            subtitle = null,
                            count = null,
                            selected = chosenCode == null,
                            onClick = { choose(null) }
                        )
                    }
                    if (suggested.isNotEmpty()) {
                        stickyHeader(key = "header-suggested") { SheetSectionHeader(stringResource(R.string.language_section_suggested)) }
                        // Keys are namespaced: a suggested language is also listed A–Z below.
                        items(suggested, key = { "suggested-${it.code}" }) { option ->
                            OptionRow(option, chosenCode) { choose(option.code) }
                        }
                    }
                    stickyHeader(key = "header-all") { SheetSectionHeader(stringResource(R.string.language_section_all)) }
                }
                items(matches, key = { "all-${it.code}" }) { option ->
                    OptionRow(option, chosenCode) { choose(option.code) }
                }
            }
        }
    }
}

@Composable
private fun OptionRow(option: LanguageOption, chosenCode: String?, onClick: () -> Unit) {
    LanguageRow(
        title = option.ownName,
        subtitle = option.appLanguageName.takeIf { option.showsAppLanguageName },
        count = option.versionCount,
        selected = option.code == chosenCode,
        onClick = onClick
    )
}

/** Own name, the app-language name under it, the number of versions, and a check when chosen. */
@Composable
private fun LanguageRow(title: String, subtitle: String?, count: Int?, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            subtitle?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (count != null) {
            val description = pluralStringResource(R.plurals.language_version_count, count, count)
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(start = Spacing.sm)
                    .semantics { contentDescription = description }
            )
        }
        // Always takes its room, so the counts line up whether a row is chosen or not.
        Spacer(Modifier.width(Spacing.sm))
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            if (selected) {
                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/** "Suggested" or "All languages A–Z", pinned while its rows scroll under it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetSectionHeader(text: String) {
    // Painted in the sheet's own color, so rows scrolling under it don't show through.
    Surface(color = BottomSheetDefaults.ContainerColor) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.md, bottom = Spacing.xs)
                .semantics { heading() }
        )
    }
}
