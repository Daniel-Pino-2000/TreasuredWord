package com.application.bibleapp.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.outlined.FormatLineSpacing
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.ViewHeadline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.application.bibleapp.R
import com.application.bibleapp.ui.theme.ReadingAlignment
import com.application.bibleapp.ui.theme.ReadingLayout
import com.application.bibleapp.ui.theme.ReadingLineSpacing
import com.application.bibleapp.ui.theme.ReadingSettings
import com.application.bibleapp.ui.theme.ReadingStyle
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.ui.theme.VerseTextScale
import com.application.bibleapp.ui.theme.isCompactHeight
import com.application.bibleapp.ui.theme.scaledBy

/**
 * The reader's "Aa" sheet (#439): text size, alignment, line spacing and layout, each a few plain
 * choices. Every tap applies at once to the chapter behind the sheet, so its light scrim leaves that
 * text readable: what you see there is the preview.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadingSettingsSheet(
    settings: ReadingSettings,
    onChange: (ReadingSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val title = stringResource(R.string.reading_settings_title)
    AppBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = MaterialTheme.shapes.large,
        scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = READER_SCRIM_ALPHA),
        // Only matters once the sheet is as tall as the window (landscape): stop below the
        // status bar instead of running the drag handle up under it. No visible title, to leave
        // more of the chapter in view; TalkBack still announces it.
        modifier = Modifier
            .statusBarsPadding()
            .semantics { paneTitle = title }
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg)
                .padding(bottom = Spacing.sm)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            // Compact rows, not Settings' grouped ones: the sheet must leave most of the chapter
            // in view, since that's where each choice shows. In landscape, two to a row, so all
            // four fit without scrolling.
            val size: @Composable (Modifier) -> Unit = {
                CompactChoiceRow(
                    title = stringResource(R.string.settings_verse_text_size),
                    options = VerseTextScale.entries,
                    selected = settings.textScale,
                    optionLabel = { option -> stringResource(option.labelRes) },
                    onSelect = { option -> onChange(settings.copy(textScale = option)) },
                    modifier = it
                )
            }
            val alignment: @Composable (Modifier) -> Unit = {
                CompactChoiceRow(
                    title = stringResource(R.string.reading_alignment),
                    options = ReadingAlignment.entries,
                    selected = settings.alignment,
                    optionLabel = { option -> stringResource(option.labelRes) },
                    onSelect = { option -> onChange(settings.copy(alignment = option)) },
                    modifier = it
                )
            }
            val spacing: @Composable (Modifier) -> Unit = {
                CompactChoiceRow(
                    title = stringResource(R.string.reading_line_spacing),
                    options = ReadingLineSpacing.entries,
                    selected = settings.lineSpacing,
                    optionLabel = { option -> stringResource(option.labelRes) },
                    onSelect = { option -> onChange(settings.copy(lineSpacing = option)) },
                    modifier = it
                )
            }
            val layout: @Composable (Modifier) -> Unit = {
                CompactChoiceRow(
                    title = stringResource(R.string.reading_layout),
                    options = ReadingLayout.entries,
                    selected = settings.layout,
                    optionLabel = { option -> stringResource(option.labelRes) },
                    onSelect = { option -> onChange(settings.copy(layout = option)) },
                    modifier = it
                )
            }
            if (isCompactHeight()) {
                listOf(size to alignment, spacing to layout).forEach { (left, right) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                        left(Modifier.weight(1f))
                        right(Modifier.weight(1f))
                    }
                }
            } else {
                listOf(size, alignment, spacing, layout).forEach { it(Modifier) }
            }
            ResetReadingSettingsButton(settings, onChange, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

/** A setting's name over its choices, as segmented buttons. */
@Composable
private fun <T> CompactChoiceRow(
    title: String,
    options: List<T>,
    selected: T,
    optionLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(text = title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    colors = appSegmentedButtonColors(),
                    icon = {}
                ) {
                    Text(optionLabel(option), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** The settings' rows on Settings → Reading (#439, #598). Put them in a [GroupedPanel]. */
@Composable
fun ColumnScope.ReadingSettingsRows(settings: ReadingSettings, onChange: (ReadingSettings) -> Unit) {
    GroupedChoiceRow(
        title = stringResource(R.string.settings_verse_text_size),
        icon = Icons.Outlined.FormatSize,
        options = VerseTextScale.entries,
        selected = settings.textScale,
        optionLabel = { stringResource(it.labelRes) },
        onSelect = { onChange(settings.copy(textScale = it)) }
    )
    GroupedDivider()
    GroupedChoiceRow(
        title = stringResource(R.string.reading_alignment),
        icon = Icons.Outlined.FormatAlignJustify,
        options = ReadingAlignment.entries,
        selected = settings.alignment,
        optionLabel = { stringResource(it.labelRes) },
        onSelect = { onChange(settings.copy(alignment = it)) }
    )
    GroupedDivider()
    GroupedChoiceRow(
        title = stringResource(R.string.reading_line_spacing),
        icon = Icons.Outlined.FormatLineSpacing,
        options = ReadingLineSpacing.entries,
        selected = settings.lineSpacing,
        optionLabel = { stringResource(it.labelRes) },
        onSelect = { onChange(settings.copy(lineSpacing = it)) }
    )
    GroupedDivider()
    GroupedChoiceRow(
        title = stringResource(R.string.reading_layout),
        icon = Icons.Outlined.ViewHeadline,
        options = ReadingLayout.entries,
        selected = settings.layout,
        optionLabel = { stringResource(it.labelRes) },
        onSelect = { onChange(settings.copy(layout = it)) }
    )
}

/** Puts every reading setting back to its default; disabled when they already are. */
@Composable
fun ResetReadingSettingsButton(settings: ReadingSettings, onChange: (ReadingSettings) -> Unit, modifier: Modifier = Modifier) {
    TextButton(
        onClick = { onChange(ReadingSettings.DEFAULT) },
        enabled = settings != ReadingSettings.DEFAULT,
        modifier = modifier
    ) {
        Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.padding(end = Spacing.sm))
        Text(stringResource(R.string.reading_settings_reset))
    }
}

/** A verse set as the reader would set it with [settings], for Settings' preview: justified only
 *  where the reader would justify it too (see [roomToJustify]). */
@Composable
fun ReadingSettingsPreview(sample: String, settings: ReadingSettings, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val base = ReadingStyle.VerseText.scaledBy(settings.textScale.multiplier)
        val justify = settings.alignment == ReadingAlignment.JUSTIFIED &&
            with(LocalDensity.current) { roomToJustify(maxWidth.toPx(), base.fontSize.toPx()) }
        Text(
            text = sample,
            style = base.copy(
                lineHeight = base.fontSize * settings.lineSpacing.multiplier,
                textAlign = if (justify) TextAlign.Justify else TextAlign.Start,
                hyphens = Hyphens.Auto
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** Light enough that the chapter behind the sheet stays readable while choosing (#439). */
private const val READER_SCRIM_ALPHA = 0.12f
