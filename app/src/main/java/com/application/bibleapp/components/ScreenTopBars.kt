package com.application.bibleapp.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.BookmarkRemove
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription

/** [versionLabel] is the active translation's short code (e.g. "KJV", "ESV") — see
 *  [com.application.bibleapp.viewmodel.BibleViewModel.currentVersionLabel].
 *  [chapterNav], when given (compact height — see MainActivity), takes the title's place so the
 *  chapter controls ride in this bar instead of a separate strip at the bottom.
 *  [bookmark] drives the bookmark button — see [BookmarkButton].
 *  [onAboutBookClick] opens the "About this book" sheet; null hides the info icon, for a book
 *  with nothing to show. [onReadingSettingsClick] opens the "Aa" reading settings sheet (#439); it
 *  sits here until the reader's redesign (#440) settles its place. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BibleTopBar(
    scrollBehavior: TopAppBarScrollBehavior?,
    versionLabel: String,
    onVersionClick: () -> Unit,
    bookmark: BookmarkButtonState,
    onAboutBookClick: (() -> Unit)?,
    onReadingSettingsClick: () -> Unit,
    chapterNav: (@Composable () -> Unit)? = null,
    onListenClick: (() -> Unit)? = null
) {
    TopBar(
        // One line (#564): at the largest font the icons and the version pill left "Bibel" so
        // little room it broke as "Bi/bel". It shrinks a little, then hides; the icons stay.
        title = chapterNav ?: {
            FitOnOneLineText(
                text = stringResource(R.string.title_bible),
                style = LocalTextStyle.current,
                textAlign = TextAlign.Start,
                minSize = BIBLE_TITLE_MIN_SIZE
            )
        },
        actions = {
            // Only for a version with recorded audio (#367); in landscape it sits beside the
            // chapter controls, which move up into this bar there.
            onListenClick?.let { onClick ->
                IconButton(onClick = onClick) {
                    Icon(Icons.Outlined.Headphones, contentDescription = stringResource(R.string.audio_listen))
                }
            }
            onAboutBookClick?.let { onClick ->
                IconButton(onClick = onClick) {
                    Icon(Icons.Outlined.Info, contentDescription = stringResource(R.string.about_book_open))
                }
            }
            BookmarkButton(bookmark)
            IconButton(onClick = onReadingSettingsClick) {
                Icon(Icons.Outlined.TextFields, contentDescription = stringResource(R.string.reading_settings_title))
            }
            // Without the end margin the pill sits flush against the screen edge.
            // Read out as what it does, not just "KJV" (#304).
            val versionDescription = stringResource(R.string.reader_change_version, versionLabel)
            Button(
                onClick = onVersionClick,
                modifier = Modifier
                    .padding(end = Spacing.sm)
                    .semantics { contentDescription = versionDescription }
            ) {
                Text(versionLabel)
            }
        },
        scrollBehavior = scrollBehavior
    )
}

/** Smallest the reader's "Bible" title shrinks to before it hides (#564): a title much smaller
 *  than the icons beside it reads as a mistake. */
private val BIBLE_TITLE_MIN_SIZE = 16.dp

/** What the reader's bookmark button shows and does. [label] ("John 3:16") is null when there's
 *  no bookmark; [isInThisChapter] fills the icon when the bookmark is in the chapter on screen. */
class BookmarkButtonState(
    val label: String?,
    val isInThisChapter: Boolean,
    val onBookmarkHere: () -> Unit,
    val onGoToBookmark: () -> Unit,
    val onRemoveBookmark: () -> Unit
)

/** No bookmark yet: one tap bookmarks the verse at the top of the screen. Once one exists, the tap
 *  opens a menu instead — going back to it is the common case, and replacing it shouldn't happen
 *  by accident. */
@Composable
private fun BookmarkButton(state: BookmarkButtonState) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { if (state.label == null) state.onBookmarkHere() else menuOpen = true }) {
            Icon(
                imageVector = if (state.isInThisChapter) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                contentDescription = if (state.label == null) {
                    stringResource(R.string.bookmark_this_place)
                } else {
                    stringResource(R.string.bookmark_content_description, state.label)
                }
            )
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.bookmark_go_to, state.label.orEmpty())) },
                leadingIcon = { Icon(Icons.Filled.Bookmark, contentDescription = null) },
                onClick = {
                    menuOpen = false
                    state.onGoToBookmark()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.bookmark_move_here)) },
                leadingIcon = { Icon(Icons.Outlined.BookmarkAdd, contentDescription = null) },
                onClick = {
                    menuOpen = false
                    state.onBookmarkHere()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.bookmark_remove)) },
                leadingIcon = { Icon(Icons.Outlined.BookmarkRemove, contentDescription = null) },
                onClick = {
                    menuOpen = false
                    state.onRemoveBookmark()
                }
            )
        }
    }
}

/** [hasSearch]: there's text in the field. In landscape the bar then gives its height to the results
 *  (#654); the side rail still says it's Search. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchTopBar(hasSearch: Boolean) {
    TopBar(
        title = { Text(stringResource(R.string.title_search)) },
        collapsedInLandscape = hasSearch
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookPickerTopBar(onBackClick: () -> Unit) {
    TopBar(
        title = { Text(stringResource(R.string.title_select_book)) },
        navigationIcon = {
            IconButton(onClick = onBackClick) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersePickerTopBar(onBackClick: () -> Unit) {
    TopBar(
        title = { Text(stringResource(R.string.title_select_verse)) },
        navigationIcon = {
            IconButton(onClick = onBackClick) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersionPickerTopBar(onBackClick: () -> Unit) {
    TopBar(
        title = { Text(stringResource(R.string.title_select_version)) },
        navigationIcon = {
            IconButton(onClick = onBackClick) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
        }
    )
}

/** The Ask tab (#128). The actions start a new conversation and open the list of past ones; they're
 *  hidden while signed out ([showActions] false), when there's nothing to start or list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AskTopBar(showActions: Boolean, onNewConversation: () -> Unit, onConversations: () -> Unit) {
    TopBar(
        title = { Text(stringResource(R.string.ai_helper_title)) },
        actions = {
            if (showActions) {
                IconButton(onClick = onNewConversation) {
                    Icon(Icons.Outlined.AddComment, contentDescription = stringResource(R.string.ai_action_new_conversation))
                }
                IconButton(onClick = onConversations) {
                    Icon(Icons.Outlined.History, contentDescription = stringResource(R.string.ai_conversations_title))
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTopBar(onSettingsClick: () -> Unit) {
    TopBar(
        title = { Text(stringResource(R.string.title_you)) },
        actions = {
            IconButton(onClick = onSettingsClick) {
                Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.title_settings))
            }
        }
    )
}

/** Settings, and any future page under it (e.g. a language picker) — [title] is its Screen title,
 *  already resolved (see [com.application.bibleapp.navigation.Screen.titleRes]). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsTopBar(title: String, onBackClick: () -> Unit) {
    TopBar(
        title = { Text(title) },
        navigationIcon = {
            IconButton(onClick = onBackClick) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginTopBar(onBackClick: () -> Unit) {
    TopBar(
        title = { Text(stringResource(R.string.title_sign_in)) },
        navigationIcon = {
            IconButton(onClick = onBackClick) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterTopBar(onBackClick: () -> Unit) {
    TopBar(
        title = { Text(stringResource(R.string.title_create_account)) },
        navigationIcon = {
            IconButton(onClick = onBackClick) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryTopBar(onBackClick: () -> Unit) {
    TopBar(
        title = { Text(stringResource(R.string.title_library)) },
        navigationIcon = {
            IconButton(onClick = onBackClick) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryItemDetailTopBar(title: String, onBackClick: () -> Unit) {
    TopBar(
        title = { Text(title) },
        navigationIcon = {
            IconButton(onClick = onBackClick) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
        }
    )
}
