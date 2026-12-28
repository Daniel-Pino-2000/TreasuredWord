package com.application.bibleapp.navigation

import androidx.annotation.StringRes
import com.application.bibleapp.R

sealed class Screen(val route: String, @StringRes val titleRes: Int) {
    object Home : Screen("home", R.string.title_home)
    object Bible : Screen("bible", R.string.title_bible)
    object Search : Screen("search", R.string.title_search)
    /** The personal tab: profile, continue reading, and the library. Settings sit one level
     *  below it, behind the top bar's gear. */
    object You : Screen("you", R.string.title_you)
    /** The Bible Helper's chat (#128), only in builds with BuildConfig.AI_HELPER_ENABLED. */
    object Ask : Screen("ask", R.string.title_ask)
    /** The Bible Helper's past conversations, from the Ask tab's top bar. */
    object AskConversations : Screen("ask/conversations", R.string.ai_conversations_title)
    object BookPicker: Screen("book_picker", R.string.title_select_book)

    /**
     * Carries the chosen book/chapter as path args instead of through the shared
     * [com.application.bibleapp.viewmodel.BibleViewModel] state, so backing out of the verse
     * picker without picking a verse can't leave the ViewModel's currentBook/currentChapter
     * pointing at a chapter whose verses were never actually loaded.
     */
    object VersePicker: Screen("verse_picker/{bookId}/{chapter}", R.string.title_select_verse) {
        fun createRoute(bookId: Int, chapter: Int) = "verse_picker/$bookId/$chapter"
    }

    object VersionPicker: Screen("version_picker", R.string.title_select_version)

    object Login: Screen("login", R.string.title_sign_in)
    object Register: Screen("register", R.string.title_create_account)

    /** [tab] is "highlights", "notes" or "memorize" (#362) — which of Library's segmented tabs
     *  opens pre-selected, so the You tab's library rows can deep-link straight to each one. */
    object Library: Screen("library/{tab}", R.string.title_library) {
        const val TAB_HIGHLIGHTS = "highlights"
        const val TAB_NOTES = "notes"
        const val TAB_MEMORIZE = "memorize"
        fun createRoute(tab: String) = "library/$tab"
    }

    /** The Memorize practice feed (#363): [ids] are the passages' local ids, in order, and
     *  [game] one game for all of them or [MIXED] for each one's own level. In the route, so
     *  the feed comes back after the app is closed in the background. [LEARN] is "Learn this
     *  verse" (#442): all six games in a row for each passage; [DAILY] the daily verse (#502). */
    object MemorizePractice: Screen("memorize_practice/{game}?ids={ids}", R.string.practice_title) {
        const val MIXED = "mixed"
        const val LEARN = "learn"
        /** Today's verse to memorize first, then the rest of the list (#502). */
        const val DAILY = "daily"
        fun createRoute(game: String, ids: List<Long>) = "memorize_practice/$game?ids=${ids.joinToString(",")}"
    }

    /** A single Library card's full detail — reached by tapping it in [Library], one tap short
     *  of actually jumping into the reading view. [type] is "highlight" or "note"; [localId]
     *  looks the item back up from BibleViewModel's already-loaded library StateFlows rather
     *  than carrying the whole object through the nav graph. */
    object LibraryItemDetail: Screen("library_item/{type}/{localId}", R.string.title_library_item) {
        const val TYPE_HIGHLIGHT = "highlight"
        const val TYPE_NOTE = "note"
        fun createRoute(type: String, localId: Long) = "library_item/$type/$localId"
    }

    /** Every setting on one grouped page, reached from the You tab's gear. */
    object Settings: Screen("settings", R.string.title_settings)

    /** The signed-in account (#598): sync, sign out, delete. One level below Settings. */
    object Account: Screen("settings/account", R.string.settings_section_account)

    /** The reader's text settings (#439), one level below Settings (#598). */
    object ReadingSettings: Screen("settings/reading", R.string.reading_settings_title)

    /** The app's UI language, one level below Settings. */
    object LanguagePicker: Screen("settings/language", R.string.title_language)

    /** Every library the app ships, with its license (#99), one level below Settings. */
    object Licenses: Screen("settings/licenses", R.string.settings_open_source_licenses)
}
