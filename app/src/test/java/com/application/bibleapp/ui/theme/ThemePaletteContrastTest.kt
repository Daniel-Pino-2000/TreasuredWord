package com.application.bibleapp.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every color theme (#244), light and dark, must pass WCAG AA on the color pairs the app really
 * draws: 4.5:1 for text, 3:1 for control borders and icons. Fails list every pair that misses, so
 * a palette tweak can't quietly make something unreadable.
 */
class ThemePaletteContrastTest {

    private data class Pair(val what: String, val fg: Color, val bg: Color, val min: Double)

    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    private fun pairsFor(c: ColorScheme, isDark: Boolean): List<Pair> {
        val pairs = mutableListOf<Pair>()
        // Where text sits: the page, cards and grouped panels (surface), bottom sheets
        // (surfaceContainerLow), tinted panels and the chapter buttons (surfaceVariant), and the
        // tab bar and chapter row, which share surfaceContainer (MainBottomBar, #440).
        val tabBar = c.surfaceContainer
        val chapterRow = c.surfaceContainer
        val textGrounds = listOf(
            "page" to c.background, "card" to c.surface, "sheet" to c.surfaceContainerLow,
            "tinted panel" to c.surfaceVariant, "tab bar" to tabBar, "chapter row" to chapterRow
        )
        for ((name, ground) in textGrounds) {
            pairs += Pair("text on $name", c.onSurface, ground, TEXT)
            pairs += Pair("secondary text on $name", c.onSurfaceVariant, ground, TEXT)
        }
        for ((name, ground) in listOf("page" to c.background, "card" to c.surface, "sheet" to c.surfaceContainerLow)) {
            pairs += Pair("accent text on $name", c.primary, ground, TEXT)
            pairs += Pair("red text on $name", c.error, ground, TEXT)
            pairs += Pair("control border on $name", c.outline, ground, NON_TEXT)
        }
        // Dialogs (AlertDialog) sit on surfaceContainerHigh and menus on surfaceContainer, with
        // the title, body and text buttons in onSurface, onSurfaceVariant and primary.
        for ((name, ground) in listOf("dialog" to c.surfaceContainerHigh, "menu" to c.surfaceContainer)) {
            pairs += Pair("text on $name", c.onSurface, ground, TEXT)
            pairs += Pair("secondary text on $name", c.onSurfaceVariant, ground, TEXT)
            pairs += Pair("accent text on $name", c.primary, ground, TEXT)
        }
        // Remove/Delete buttons in dialogs (removing a translation, discarding a note) are red.
        pairs += Pair("red text on dialog", c.error, c.surfaceContainerHigh, TEXT)
        // The chapter row (#440): its number is primary on the row, its pills
        // surfaceContainerHighest with a primary arrow and an onSurfaceVariant label.
        pairs += Pair("chapter number in the chapter row", c.primary, chapterRow, TEXT)
        pairs += Pair("chapter pill arrow", c.primary, c.surfaceContainerHighest, NON_TEXT)
        pairs += Pair("chapter pill label", c.onSurfaceVariant, c.surfaceContainerHighest, TEXT)
        // The chapter audio player (#367) sits on the tab bar's tint: its speed label and skip
        // buttons are primary there, its title and credit already covered as tab-bar text above.
        pairs += Pair("audio player speed and skip buttons", c.primary, tabBar, TEXT)
        pairs += Pair(
            "verse of the day reference",
            c.onPrimaryContainer.copy(alpha = 0.75f).compositeOver(c.primaryContainer), c.primaryContainer, TEXT
        )
        // A link inside a text with a keyboard's focus (#701, LinkText): a primaryContainer fill
        // under it and a primary ring around it, which must stand out from every ground that has
        // links: the page, cards, sheets, the audio player and a Bible Helper question's bubble.
        pairs += Pair("focused link", c.primary, c.primaryContainer, TEXT)
        pairs += Pair("focused link in a question's bubble", c.onPrimaryContainer, c.primaryContainer, TEXT)
        for ((name, ground) in listOf(
            "page" to c.background, "card" to c.surface, "sheet" to c.surfaceContainerLow,
            "audio player" to tabBar, "question's bubble" to c.primaryContainer
        )) {
            pairs += Pair("focused link's ring on $name", c.primary, ground, NON_TEXT)
        }
        pairs += Pair("button label", c.onPrimary, c.primary, TEXT)
        pairs += Pair("text on accent tint (banners)", c.onPrimaryContainer, c.primaryContainer, TEXT)
        pairs += Pair("accent button on accent tint (banners)", c.primary, c.primaryContainer, TEXT)
        // The daily verse widget on the app's theme (#333): title and share icon in primary,
        // verse and reference in onPrimaryContainer, all on primaryContainer.
        pairs += Pair("widget title", c.primary, c.primaryContainer, TEXT)
        pairs += Pair("widget share icon", c.primary, c.primaryContainer, NON_TEXT)
        pairs += Pair("widget verse and reference", c.onPrimaryContainer, c.primaryContainer, TEXT)
        // The widgets' card (#463): the app mark in primary; the memorize widget's chips, "Due
        // today" in onPrimary on primary and the quieter ones in onSurface on surface (its check
        // and the streak's flame and number in primary there), and Practice filled in primary.
        pairs += Pair("widget app mark", c.primary, c.primaryContainer, NON_TEXT)
        pairs += Pair("widget Due today chip", c.onPrimary, c.primary, TEXT)
        pairs += Pair("widget quiet status chip", c.onSurface, c.surface, TEXT)
        pairs += Pair("widget done check", c.primary, c.surface, NON_TEXT)
        pairs += Pair("widget streak chip", c.primary, c.surface, TEXT)
        pairs += Pair("widget Practice button", c.onPrimary, c.primary, TEXT)
        // A verse image in "Match app theme" (#434, VerseImageLook.matching): the widget's colors,
        // verse numbers and ornament in primary; the reference, notice and mark in onPrimaryContainer.
        pairs += Pair("Match app theme image: verse, reference, mark", c.onPrimaryContainer, c.primaryContainer, TEXT)
        pairs += Pair("Match app theme image: verse numbers", c.primary, c.primaryContainer, TEXT)
        pairs += Pair("Match app theme swatch icon", c.onPrimaryContainer, c.primaryContainer, NON_TEXT)
        // Home's notice line under a licensed Bible's card (#434): linked tag and notice on the page.
        // The verse selection toolbar is surface tinted by its 6dp tonal elevation; Compare (#436)
        // is a text button in its header, beside the "N verses selected" count, its icon in primary.
        val selectionToolbar = c.surfaceColorAtElevation(6.dp)
        pairs += Pair("selection toolbar Compare label", c.onSurface, selectionToolbar, TEXT)
        pairs += Pair("selection toolbar Compare icon", c.primary, selectionToolbar, NON_TEXT)
        pairs += Pair("selection toolbar count", c.onSurfaceVariant, selectionToolbar, TEXT)
        pairs += Pair("Home verse card notice", c.onSurfaceVariant, c.background, TEXT)
        pairs += Pair("Home verse card notice tag link", c.primary, c.background, TEXT)
        pairs += Pair("selected tab icon and chips", c.onSecondaryContainer, c.secondaryContainer, TEXT)
        // Search (#440): Exact words' result cards and Recent panel on surfaceContainer, with the
        // searched words marked on primaryContainer; By meaning's topic tiles
        // tinted with a highlight color (the dark icon on its solid swatch is the picker's check
        // mark test below), and the Key passages chips (the page's color) on
        // their primaryContainer card.
        pairs += Pair("Search result card verse", c.onSurface, c.surfaceContainer, TEXT)
        pairs += Pair("Search result card reference", c.primary, c.surfaceContainer, TEXT)
        pairs += Pair("Search result card version and Recent icons", c.onSurfaceVariant, c.surfaceContainer, TEXT)
        pairs += Pair("Search marked words", c.onPrimaryContainer, c.searchMark, TEXT)
        for (swatch in HighlightColors.palette) {
            pairs += Pair("Search topic tile label on ${swatch.hex()}", c.onSurface, topicTileFill(swatch, c, isDark), TEXT)
            // "A word" over the example on Exact words' tiles (#596); their letters are the icons' dark.
            pairs += Pair("Search example tile kind on ${swatch.hex()}", c.onSurfaceVariant, topicTileFill(swatch, c, isDark), TEXT)
        }
        // Exact words' results (#596): the book headers, the count, and the names under the bar.
        pairs += Pair("Search book header and count", c.onSurface, c.background, TEXT)
        pairs += Pair("Search book count and bar names", c.onSurfaceVariant, c.background, TEXT)
        pairs += Pair("Search Key passages title", c.onPrimaryContainer, c.primaryContainer, TEXT)
        pairs += Pair("Search Key passages chip", c.onSurface, c.background, TEXT)
        // Book picker (#662): testament headers and book names in onSurface, kinds of book and
        // chapter counts in onSurfaceVariant, on the page; the open book's name in primary on its
        // surfaceContainerLow card, with the current chapter's cell filled in primary.
        pairs += Pair("book picker testament and book", c.onSurface, c.background, TEXT)
        pairs += Pair("book picker group label and count", c.onSurfaceVariant, c.background, TEXT)
        pairs += Pair("book picker open book", c.primary, c.surfaceContainerLow, TEXT)
        pairs += Pair("book picker open book's count and arrow", c.onSurfaceVariant, c.surfaceContainerLow, TEXT)
        pairs += Pair("book picker current chapter", c.onPrimary, c.primary, TEXT)
        pairs += Pair("book picker current chapter on its card", c.primary, c.surfaceContainerLow, NON_TEXT)
        // Settings (#598): the cards' headings on the page, the account card's initial and the rows'
        // icons in their tinted circles, red ones for warnings and Delete account. Titles,
        // summaries, the red "Sync failed" and "No settings match" are card and page text, above.
        pairs += Pair("Settings card heading", c.onSurface, c.background, TEXT)
        pairs += Pair("Settings row icon", c.primary, c.primaryContainer, NON_TEXT)
        pairs += Pair("Settings warning icon", c.error, c.primaryContainer, NON_TEXT)
        pairs += Pair("Settings account initial", c.onPrimaryContainer, c.primaryContainer, TEXT)
        // Library's Memorize cards (#362): New, Learning and Memorized progress chips.
        pairs += Pair("Memorize chip: new", c.onSurfaceVariant, c.surfaceVariant, TEXT)
        pairs += Pair("Memorize chip: learning", c.onTertiaryContainer, c.tertiaryContainer, TEXT)
        pairs += Pair("Memorize chip: memorized", c.onPrimaryContainer, c.primaryContainer, TEXT)
        // Today's verse to memorize (#502): its card on primaryContainer, with the title and the
        // streak in primary, and "Play again" an outlined button once it's done.
        pairs += Pair("daily verse card text", c.onPrimaryContainer, c.primaryContainer, TEXT)
        pairs += Pair("daily verse card title and streak", c.primary, c.primaryContainer, TEXT)
        pairs += Pair("daily verse Play again border", c.primary, c.primaryContainer, NON_TEXT)
        // Memorize practice (#363): a passed game's result and the right choice sit on
        // primaryContainer (covered above as banner text), a failed one and a wrong choice on
        // errorContainer; the level dots are primary on the page, and the Practice row's button
        // is primary on primaryContainer (covered above).
        pairs += Pair("practice result: not yet", c.onErrorContainer, c.errorContainer, TEXT)
        pairs += Pair("practice result: extra practice", c.onSurfaceVariant, c.surfaceVariant, TEXT)
        pairs += Pair("practice level dots", c.primary, c.background, NON_TEXT)
        pairs += Pair("practice check on a passed result", c.onPrimary, c.primary, NON_TEXT)
        pairs += Pair("practice cross on a failed result", c.errorContainer, c.onErrorContainer, NON_TEXT)
        // A verse's game tabs and its "swipe up" bar sit on the page (#416); the bar that fills
        // before a passed game moves on is on the passed result's primaryContainer.
        pairs += Pair("practice game tab and up-next arrow", c.primary, c.background, TEXT)
        pairs += Pair("practice unselected game tab and up-next label", c.onSurfaceVariant, c.background, TEXT)
        pairs += Pair("practice move-on bar on a passed result", c.primary, c.primaryContainer, NON_TEXT)
        // Unscramble (#477): letter tiles on secondaryContainer, the word's slots underlined in
        // primary on the page with the placed letters in onSurface, and the word being rebuilt on
        // primaryContainer in the verse (banner text, above).
        pairs += Pair("Unscramble letter tile", c.onSecondaryContainer, c.secondaryContainer, TEXT)
        pairs += Pair("Unscramble slot underline", c.primary, c.background, NON_TEXT)
        pairs += Pair("Unscramble slot letter", c.onSurface, c.background, TEXT)
        // Lamp (#478): the verse and the keys sit on cards in surfaceContainerLow (the sheet's
        // text pairs, above) that the room can't darken; the drops are primary there, outlined
        // in outline once burned. Keys: untried on surfaceContainerHighest (secondaryContainer is
        // "selected", solid black in Ink), a right one amber (onTertiary on tertiary), a wrong one
        // hollow on the card and crossed out.
        pairs += Pair("Lamp drop on its card", c.primary, c.surfaceContainerLow, NON_TEXT)
        pairs += Pair("Lamp burned drop on its card", c.outline, c.surfaceContainerLow, NON_TEXT)
        pairs += Pair("Lamp key", c.onSurface, c.surfaceContainerHighest, TEXT)
        val (rightKey, onRightKey) = lampRightKey(c)
        pairs += Pair("Lamp right key", onRightKey, rightKey, TEXT)
        pairs += Pair("Lamp right key on its card", rightKey, c.surfaceContainerLow, NON_TEXT)
        pairs += Pair("Lamp wrong key", c.onSurfaceVariant, c.surfaceContainerLow, TEXT)
        pairs += Pair("Lamp word being guessed", c.onPrimaryContainer, c.primaryContainer, TEXT)
        // Home (#365). The Verse to memorize tile and the Bible Helper's crisis card share the
        // second accent: text on tertiaryContainer, level dots and the Due badge (and the crisis
        // card's button) in tertiary with onTertiary on it.
        pairs += Pair("Home memorize tile text", c.onTertiaryContainer, c.tertiaryContainer, TEXT)
        pairs += Pair("Home memorize level dots", c.tertiary, c.tertiaryContainer, NON_TEXT)
        pairs += Pair("Home memorize Due badge and crisis button", c.onTertiary, c.tertiary, TEXT)
        pairs += Pair("Home Due badge and crisis button on their card", c.tertiary, c.tertiaryContainer, NON_TEXT)
        // The Watch card's text sits on surfaceContainerHighest: title, credit, and the source
        // name and bibleproject.com link in primary.
        for ((what, fg) in listOf("text" to c.onSurface, "secondary text" to c.onSurfaceVariant, "accent text" to c.primary)) {
            pairs += Pair("Home Watch card $what", fg, c.surfaceContainerHighest, TEXT)
        }
        // Continue Reading's tile: book name in primary's tile, the rest on surfaceContainerHigh.
        pairs += Pair("Home Continue Reading progress", c.primary, c.surfaceContainerHigh, NON_TEXT)
        // The GotQuestions.org card sits on primaryContainer, like the banners above: its source
        // name and its outlined button (border and label) are primary there, since `outline`
        // only reaches ~2.5:1 on that tint.
        pairs += Pair("snackbar text", c.inverseOnSurface, c.inverseSurface, TEXT)
        pairs += Pair("snackbar Undo", c.inversePrimary, c.inverseSurface, TEXT)
        // Library's swipe-to-delete is red from the first pixel, its "Delete" label shown once
        // letting go would delete (#437).
        pairs += Pair("icon on the red swipe-to-delete", c.onError, c.error, NON_TEXT)
        pairs += Pair("Delete label on the red swipe-to-delete", c.onError, c.error, TEXT)
        // Every LinearProgressIndicator sets this track by hand: the default, secondaryContainer, is
        // the bar's own color in Ink (#451).
        pairs += Pair("progress bar against its track", c.primary, c.outlineVariant, NON_TEXT)
        // Saved highlights are stored at 35% alpha (toHighlightArgb) and drawn over the page in
        // the reader and over cards in Home and Library, weaker in dark mode (highlightFill,
        // #246). Verse numbers on them use onSurface, and so does the large chapter number (#439); red letters on them use
        // wordsOfJesusOnHighlight, and on a selected verse wordsOfJesusOnSelection.
        val redOnHighlight = wordsOfJesusOnHighlight(c, isDark)
        val redOnSelection = wordsOfJesusOnSelection(c, isDark)
        val scrim = selectionScrim(c)
        pairs += Pair("text on a selected verse", c.onSurface, scrim.compositeOver(c.background), TEXT)
        pairs += Pair("red text on a selected verse", redOnSelection, scrim.compositeOver(c.background), TEXT)
        for (swatch in HighlightColors.palette) {
            val fill = highlightFill(swatch.toHighlightArgb(), isDark)
            for ((name, base) in listOf("page" to c.background, "card" to c.surface)) {
                val highlighted = fill.compositeOver(base)
                val selected = scrim.compositeOver(highlighted)
                pairs += Pair("verse on highlight ${swatch.hex()} ($name)", c.onSurface, highlighted, TEXT)
                pairs += Pair("red text on highlight ${swatch.hex()} ($name)", redOnHighlight, highlighted, TEXT)
                pairs += Pair("verse on selected highlight ${swatch.hex()} ($name)", c.onSurface, selected, TEXT)
                pairs += Pair("red text on selected highlight ${swatch.hex()} ($name)", redOnSelection, selected, TEXT)
            }
        }
        return pairs
    }

    @Test
    fun `every theme passes WCAG AA in light and dark`() {
        val failures = ThemePalette.entries.flatMap { palette ->
            listOf(false, true).flatMap { isDark ->
                pairsFor(palette.colorScheme(isDark), isDark)
                    .filter { contrast(it.fg, it.bg) < it.min }
                    .map {
                        "${palette.name} ${if (isDark) "dark" else "light"}: ${it.what} is " +
                            "%.2f:1, needs %.1f:1".format(contrast(it.fg, it.bg), it.min)
                    }
            }
        }
        assertTrue(failures.joinToString("\n", prefix = "\n"), failures.isEmpty())
    }

    @Test
    fun `Lamp's room darkens to its night, and the lamp and the cards stay visible at every step`() {
        // #478: the lamp's body is drawn on the room itself, so it must stand out at every step
        // from full light to dark; the cards' edges must show on the darkest room.
        val failures = ThemePalette.entries.flatMap { palette ->
            listOf(false, true).flatMap { isDark ->
                val c = palette.colorScheme(isDark)
                val night = palette.night(isDark)
                val name = "${palette.name} ${if (isDark) "dark" else "light"}"
                // From a full lamp (6 drops) to an empty one.
                val steps = (6 downTo 0).map { drops -> lampRoom(c, night, drops, 6) }
                buildList {
                    if (steps.first() != c.surface) add("$name: a full lamp's room isn't the surface")
                    if (steps.last() != night) add("$name: an empty lamp's room isn't night")
                    // Each drop lost makes it darker (or no lighter, in dark mode's already dim room).
                    steps.zipWithNext().forEach { (fuller, emptier) ->
                        if (emptier.luminance() > fuller.luminance() + 0.001f) add("$name: the room got lighter as a drop burned")
                    }
                    steps.forEachIndexed { lost, room ->
                        val ratio = contrast(lampBody(c, room), room)
                        if (ratio < NON_TEXT) add("$name: lamp body at ${6 - lost} drops is %.2f:1".format(ratio))
                        // Its shaded underside is part of its outline too (#582).
                        val shade = contrast(lampShade(lampBody(c, room), room), room)
                        if (shade < NON_TEXT) add("$name: lamp's shaded underside at ${6 - lost} drops is %.2f:1".format(shade))
                        // The flame burns in the middle of its halo, and only while there's oil. Its
                        // colors are a fire's (#582): its deep orange edge shows in a light room, its
                        // pale core in a dark one, so one of its parts must stand out.
                        val ground = lampFlameGround(room)
                        val flame = listOf(LampFlameOuter, LampFlameEdge, LampFlameCore).maxOf { contrast(it, ground) }
                        if (lost < 6 && flame < NON_TEXT) add("$name: flame at ${6 - lost} drops is %.2f:1".format(flame))
                    }
                    if (!isDark) {
                        val ratio = contrast(c.surfaceContainerLow, night)
                        if (ratio < NON_TEXT) add("$name: card on the darkest room is %.2f:1".format(ratio))
                    }
                }
            }
        }
        assertTrue(failures.joinToString("\n", prefix = "\n"), failures.isEmpty())
    }

    @Test
    fun `the check mark on a selected swatch reaches 3 to 1 on every highlight color`() {
        // The swatches are drawn solid and don't change with the theme (#248).
        val failures = HighlightColors.palette
            .map { it to contrast(HighlightColors.CheckMark, it) }
            .filter { (_, ratio) -> ratio < NON_TEXT }
            .map { (swatch, ratio) -> "check mark on ${swatch.hex()} is %.2f:1".format(ratio) }
        assertTrue(failures.joinToString("\n", prefix = "\n"), failures.isEmpty())
    }

    @Test
    fun `red letters on a highlight still read as red`() {
        // Made lighter or darker, never mixed toward the gray-ish text color (#246).
        for (palette in ThemePalette.entries) for (isDark in listOf(false, true)) {
            val red = wordsOfJesusOnHighlight(palette.colorScheme(isDark), isDark)
            assertTrue("${palette.name} dark=$isDark: ${red.hex()}", red.red > red.green + 0.1f && red.red > red.blue + 0.1f)
        }
    }

    @Test
    fun `dark mode draws highlights weaker without changing the stored color`() {
        val stored = HighlightColors.Yellow.toHighlightArgb()
        assertEquals(Color(stored), highlightFill(stored, isDark = false))
        val dark = highlightFill(stored, isDark = true)
        assertTrue(dark.alpha < Color(stored).alpha)
        assertEquals(Color(stored).copy(alpha = 1f), dark.copy(alpha = 1f))
    }

    @Test
    fun `an unknown or missing stored theme falls back to Parchment`() {
        assertEquals(ThemePalette.PARCHMENT, ThemePalette.fromStored(null))
        assertEquals(ThemePalette.PARCHMENT, ThemePalette.fromStored("NOT_A_THEME"))
        assertEquals(ThemePalette.SLATE, ThemePalette.fromStored("SLATE"))
    }

    @Test
    fun `each theme's light and dark backgrounds really are light and dark`() {
        for (palette in ThemePalette.entries) {
            assertTrue("${palette.name} light", palette.colorScheme(false).background.luminance() > 0.5f)
            assertTrue("${palette.name} dark", palette.colorScheme(true).background.luminance() < 0.1f)
        }
    }

    private fun Color.hex() = "#%06X".format(toArgb() and 0xFFFFFF)

    private companion object {
        const val TEXT = 4.5
        const val NON_TEXT = 3.0
    }
}
