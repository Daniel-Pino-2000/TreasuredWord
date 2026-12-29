package com.application.bibleapp.screens.settings

import com.application.bibleapp.components.GroupedPanel
import androidx.compose.material.icons.outlined.ViewHeadline
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.FormatLineSpacing
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.automirrored.outlined.ChromeReaderMode
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.application.bibleapp.R
import com.application.bibleapp.components.GroupedChoiceRow
import com.application.bibleapp.components.GroupedRow
import com.application.bibleapp.components.ReadingSettingsPreview
import com.application.bibleapp.components.ReadingSettingsRows
import com.application.bibleapp.components.ResetReadingSettingsButton
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.ui.theme.ThemeMode
import com.application.bibleapp.ui.theme.ThemePalette
import com.application.bibleapp.viewmodel.BibleViewModel
import com.application.bibleapp.widget.WidgetColors

/**
 * Settings' Look card (#598): light or dark, the color theme, the verse images' style, the reader's
 * text and the widget's colors. The reader's settings are four choices and a preview, so they
 * get their own page ([ReadingSettingsView]) and come up here one by one only when searched for.
 */
@Composable
internal fun lookRows(bibleViewModel: BibleViewModel, onReadingSettingsClick: () -> Unit): List<SettingsRow> {
    val themeMode by bibleViewModel.themeMode.collectAsState()
    val themePalette by bibleViewModel.themePalette.collectAsState()
    val widgetColors by bibleViewModel.widgetColors.collectAsState()
    val reading by bibleViewModel.readingSettings.collectAsState()

    val theme = stringResource(R.string.settings_theme)
    val themeOptions = ThemeMode.entries.map { stringResource(it.labelRes) }
    val colors = stringResource(R.string.settings_colors)
    val paletteNames = ThemePalette.entries.map { stringResource(it.labelRes) }
    val widget = stringResource(R.string.settings_widget_colors)
    val widgetOptions = WidgetColors.entries.map { stringResource(it.labelRes) }
    val imageStyle = imageStyleRow(bibleViewModel)
    // The settings one by one: title, icon, and what each is set to.
    val readingChoices = listOf(
        Triple(R.string.settings_verse_text_size, Icons.Outlined.FormatSize, reading.textScale.labelRes),
        Triple(R.string.reading_alignment, Icons.Outlined.FormatAlignJustify, reading.alignment.labelRes),
        Triple(R.string.reading_line_spacing, Icons.Outlined.FormatLineSpacing, reading.lineSpacing.labelRes),
        Triple(R.string.reading_layout, Icons.Outlined.ViewHeadline, reading.layout.labelRes)
    )
    return buildList {
        add(SettingsRow("theme", listOf(theme) + themeOptions) {
            GroupedChoiceRow(
                title = theme,
                icon = Icons.Outlined.DarkMode,
                options = ThemeMode.entries,
                selected = themeMode,
                optionLabel = { stringResource(it.labelRes) },
                onSelect = { bibleViewModel.setThemeMode(it) }
            )
        })
        add(SettingsRow("palette", listOf(colors) + paletteNames) {
            PaletteChoiceRow(selected = themePalette, onSelect = { bibleViewModel.setThemePalette(it) })
        })
        // Under the colors: unless one is picked, the style comes from the color theme (#597).
        add(imageStyle)
        // The reader's "Aa" settings (#439), here too for people who look in Settings.
        add(settingsRow(
            key = "reading",
            title = stringResource(R.string.settings_section_reading),
            subtitle = readingChoices.map { (_, _, value) -> stringResource(value) }.joinToString(" · "),
            icon = Icons.AutoMirrored.Outlined.ChromeReaderMode,
            onClick = onReadingSettingsClick
        ))
        readingChoices.forEach { (title, icon, value) ->
            add(settingsRow(
                key = "reading_$title",
                title = stringResource(title),
                value = stringResource(value),
                icon = icon,
                searchOnly = true,
                onClick = onReadingSettingsClick
            ))
        }
        // The home screen widget's colors (#333). Only Android 12+ has wallpaper colors to
        // choose; below that the widget always follows the app, so there's nothing to pick.
        if (WidgetColors.isWallpaperAvailable()) {
            add(SettingsRow("widget_colors", listOf(widget) + widgetOptions) {
                GroupedChoiceRow(
                    title = widget,
                    icon = Icons.Outlined.Widgets,
                    options = WidgetColors.entries,
                    selected = widgetColors,
                    optionLabel = { stringResource(it.labelRes) },
                    onSelect = { bibleViewModel.setWidgetColors(it) }
                )
            })
        }
    }
}

/** The reader's text settings (#439) on their own page, one level below Settings (#598), with a
 *  verse showing the result. */
@Composable
fun ReadingSettingsView(bibleViewModel: BibleViewModel, modifier: Modifier = Modifier) {
    val readingSettings by bibleViewModel.readingSettings.collectAsState()
    val textSizeSample by bibleViewModel.textSizeSample.collectAsState()
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.lg)
    ) {
        GroupedPanel {
            ReadingSettingsRows(readingSettings) { bibleViewModel.setReadingSettings(it) }
            // Below the rows, not above them — a preview that grows above would push the bar you
            // just tapped out from under your finger. Scripture from the selected version, not a
            // string resource; the English line only covers a version with neither verse.
            ReadingSettingsPreview(
                sample = "1 ${textSizeSample ?: "In the beginning God created the heavens and the earth."}",
                settings = readingSettings,
                modifier = Modifier.padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xs)
            )
            ResetReadingSettingsButton(
                settings = readingSettings,
                onChange = { bibleViewModel.setReadingSettings(it) },
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = Spacing.xs)
            )
        }
    }
}

/** The color themes (#244) as round swatches, three to a row so the names fit in every language.
 *  Each swatch shows that theme's page with its accent in the middle, in the current light/dark
 *  mode, and the whole app switches the moment one is tapped. */
@Composable
private fun PaletteChoiceRow(selected: ThemePalette, onSelect: (ThemePalette) -> Unit) {
    // Inside BibleAppTheme this is the app's own Light/Dark choice, not the phone's (#24).
    val isDark = isSystemInDarkTheme()
    Column(modifier = Modifier.fillMaxWidth()) {
        GroupedRow(title = stringResource(R.string.settings_colors), icon = Icons.Outlined.Palette)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup()
                .padding(start = Spacing.sm, end = Spacing.sm, bottom = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            ThemePalette.entries.chunked(PALETTES_PER_ROW).forEach { row ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    row.forEach { palette ->
                        PaletteSwatch(
                            palette = palette,
                            isDark = isDark,
                            selected = palette == selected,
                            onClick = { onSelect(palette) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaletteSwatch(
    palette: ThemePalette,
    isDark: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = palette.colorScheme(isDark)
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = Spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                // The ring sits outside the circle, with a gap, so it never blends into the
                // swatch's own page color.
                .border(2.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape)
                .padding(Spacing.xs)
                .clip(CircleShape)
                .background(colors.background)
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(colors.primary),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    // The theme's own button colors, which ThemePaletteContrastTest checks.
                    Icon(Icons.Filled.Check, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(16.dp))
                }
            }
        }
        Text(
            text = stringResource(palette.labelRes),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else null,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private const val PALETTES_PER_ROW = 3
