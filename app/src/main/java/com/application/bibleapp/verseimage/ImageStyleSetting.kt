package com.application.bibleapp.verseimage

import com.application.bibleapp.ui.theme.ThemePalette
import com.application.bibleapp.ui.theme.VerseImageLook
import com.application.bibleapp.ui.theme.VerseImageStyle

/**
 * Settings › Image style (#597): the one choice that decides how Home's verse card and the daily
 * wallpaper look, and which style the verse image editor starts with. A style picked inside the
 * editor changes only that share.
 */
sealed interface ImageStyleSetting {
    /** The default: the style named after the color theme in use, so it changes with the theme. */
    data object ThemeStyle : ImageStyleSetting

    /** "Match app theme" (#434): the theme's own flat colors, in light or dark. */
    data object MatchTheme : ImageStyleSetting

    /** One style, whatever the theme. */
    data class Fixed(val style: VerseImageStyle) : ImageStyleSetting

    /** How it's saved; never rename one. */
    val stored: String
        get() = when (this) {
            ThemeStyle -> STORED_THEME_STYLE
            MatchTheme -> STORED_MATCH_THEME
            is Fixed -> style.name
        }

    companion object {
        private const val STORED_THEME_STYLE = "THEME_STYLE"
        private const val STORED_MATCH_THEME = "MATCH_THEME"

        /** Every choice, in the order Settings lists them. */
        val all: List<ImageStyleSetting> = listOf(ThemeStyle, MatchTheme) + VerseImageStyle.entries.map(::Fixed)

        fun fromStored(name: String?): ImageStyleSetting = all.firstOrNull { it.stored == name } ?: ThemeStyle

        /**
         * The setting for someone who had none yet: before #597 the daily wallpaper had a style of
         * its own, [wallpaperStyle] (null while the wallpaper is off). Keep it if it was really
         * chosen; the theme's own was only the default, saved along with the switch.
         */
        fun fromWallpaper(wallpaperStyle: VerseImageStyle?, palette: ThemePalette): ImageStyleSetting =
            if (wallpaperStyle == null || wallpaperStyle == VerseImageStyle.forPalette(palette)) ThemeStyle
            else Fixed(wallpaperStyle)
    }
}

/** These options in [setting]'s style, with the rest of the layout as it is. */
fun VerseImageOptions.withStyle(setting: ImageStyleSetting, palette: ThemePalette): VerseImageOptions = copy(
    // Under "Match app theme" too: it's the ornament's style, and what's drawn until a screen
    // fills in the theme's look.
    style = (setting as? ImageStyleSetting.Fixed)?.style ?: VerseImageStyle.forPalette(palette),
    matchTheme = setting == ImageStyleSetting.MatchTheme,
    themeLook = null
)

/**
 * The verse of the day's image (#597): Home's card draws with exactly these options, and Share
 * image opens the editor with them, so the card is the picture that gets shared. The layout is
 * always the full one (square, centered, with the label and the mark): the layout remembered from
 * another share would make the two differ.
 */
fun verseOfTheDayImageOptions(setting: ImageStyleSetting, palette: ThemePalette): VerseImageOptions =
    VerseImageOptions().withStyle(setting, palette)

/** The wallpaper's options: drawn in the background with no screen to fill in the theme's look
 *  (#434), so it's filled in here. */
fun wallpaperImageOptions(setting: ImageStyleSetting, palette: ThemePalette, isDark: Boolean): VerseImageOptions {
    val options = VerseImageOptions().withStyle(setting, palette)
    return if (options.matchTheme) options.copy(themeLook = VerseImageLook.matching(palette, isDark)) else options
}
