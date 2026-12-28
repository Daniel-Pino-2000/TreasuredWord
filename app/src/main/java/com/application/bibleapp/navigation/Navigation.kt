package com.application.bibleapp.navigation

import com.application.bibleapp.screens.settings.ReadingSettingsView
import com.application.bibleapp.screens.settings.AccountView
import android.os.SystemClock
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.NavController
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.application.bibleapp.BuildConfig
import com.application.bibleapp.R
import com.application.bibleapp.components.VerifyEmailSheet
import com.application.bibleapp.data.repository.BibleRepository
import com.application.bibleapp.screens.AskConversationsView
import com.application.bibleapp.screens.AskView
import com.application.bibleapp.screens.BibleView
import com.application.bibleapp.screens.BookPickerView
import com.application.bibleapp.screens.HomeView
import com.application.bibleapp.screens.LibraryItemDetailView
import com.application.bibleapp.screens.LibraryView
import com.application.bibleapp.screens.MemorizePracticeView
import com.application.bibleapp.data.model.PracticeGame
import com.application.bibleapp.screens.LoginView
import com.application.bibleapp.screens.RegisterView
import com.application.bibleapp.screens.SearchView
import com.application.bibleapp.screens.VersePickerView
import com.application.bibleapp.screens.VersionPickerView
import com.application.bibleapp.screens.YouView
import com.application.bibleapp.screens.settings.SettingsView
import com.application.bibleapp.ui.theme.centeredContentWidth
import com.application.bibleapp.utils.LocalInAppReview
import com.application.bibleapp.utils.UiText
import com.application.bibleapp.viewmodel.AskViewModel
import com.application.bibleapp.viewmodel.AuthViewModel
import com.application.bibleapp.viewmodel.BibleViewModel
import com.application.bibleapp.worker.SyncScheduler
import com.application.bibleapp.screens.settings.LanguagePickerView
import com.application.bibleapp.screens.settings.LicensesView

@Composable
fun Navigation(
    navController: NavHostController,
    padding: PaddingValues,
    bibleViewModel: BibleViewModel,
    authViewModel: AuthViewModel,
    askViewModel: AskViewModel
) {
    val context = LocalContext.current
    // Every screen but the reader (which caps its own reading column) is laid out in a centered,
    // max-width column, so nothing stretches edge to edge in landscape.
    val screenModifier = Modifier.padding(padding).centeredContentWidth()
    // For every screen with a text field: it pads for the keyboard (imePadding) since the window
    // resizes rather than pans (manifest, #225, #228), and what the bars already pad isn't padded
    // twice.
    val keyboardScreenModifier = Modifier.padding(padding).consumeWindowInsets(padding).centeredContentWidth()

    // The after-sign-in work runs here, not in the sign-in screen, so it happens wherever the
    // person is when a slow (waking) server finally answers (#134).
    LaunchedEffect(authViewModel) {
        authViewModel.signedIn.collect { email ->
            bibleViewModel.syncReadingProgressFromServer()
            bibleViewModel.dismissSignInNudge()
            SyncScheduler.triggerImmediateSync(context)
            // Someone who wandered off while waiting otherwise wouldn't know it worked.
            val route = navController.currentDestination?.route
            if (route != Screen.Login.route && route != Screen.Register.route) {
                bibleViewModel.showMessage(
                    email?.let { UiText.Res(R.string.auth_signed_in_as, it) }
                        ?: UiText.Res(R.string.label_signed_in)
                )
            }
        }
    }
    LaunchedEffect(authViewModel) {
        authViewModel.messages.collect { bibleViewModel.showMessage(it) }
    }

    // "Check your email" (#159) shows over whatever screen is open: after Create account that's
    // wherever sign-in started, and otherwise Settings.
    val verifyEmail by authViewModel.verifyEmail.collectAsState()
    if (verifyEmail.isOpen) VerifyEmailSheet(authViewModel)

    // Material's motion patterns instead of the default 700 ms crossfade (#241); see ScreenTransitions.
    // Mirrored right to left, where "forward" is toward the left.
    val slidePx = with(LocalDensity.current) { ScreenTransitions.SlideDistance.roundToPx() } *
        if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    NavHost(
        navController = navController,
        startDestination = Screen.Home.route,
        enterTransition = {
            ScreenTransitions.enter(initialState.destination.route, targetState.destination.route, forward = true, slidePx)
        },
        exitTransition = {
            ScreenTransitions.exit(initialState.destination.route, targetState.destination.route, forward = true, slidePx)
        },
        popEnterTransition = {
            ScreenTransitions.enter(initialState.destination.route, targetState.destination.route, forward = false, slidePx)
        },
        popExitTransition = {
            ScreenTransitions.exit(initialState.destination.route, targetState.destination.route, forward = false, slidePx)
        }
    ) {

        composable(Screen.Home.route) {
            // Back on Home after reading a while: a good moment for Play's rating card (#426).
            // Runs each time Home comes back on screen, not on a rotation (configChanges).
            val review = LocalInAppReview.current
            LaunchedEffect(Unit) { review?.onHomeShown(chapterLoadedFine = bibleViewModel.chapterContent.value.problem == null) }
            HomeView(
                bibleViewModel = bibleViewModel,
                // Home picks its own max width — wider in landscape, where it goes two-column.
                modifier = Modifier.padding(padding),
                onContinueReadingClick = { navController.navigate(Screen.Bible.route) },
                onBookmarkClick = {
                    bibleViewModel.goToBookmark()
                    navController.navigate(Screen.Bible.route)
                },
                onHighlightClick = { highlight ->
                    bibleViewModel.openHighlightFromLibrary(highlight)
                    navController.navigate(Screen.Bible.route)
                },
                onVerseOfTheDayClick = {
                    bibleViewModel.openVerseOfTheDay()
                    navController.navigate(Screen.Bible.route)
                },
                onSeeAllHighlightsClick = {
                    navController.navigate(Screen.Library.createRoute(Screen.Library.TAB_HIGHLIGHTS))
                },
                // Today's practice, today's verse first, like the Memorize tab's Play (#502, #525).
                onMemorizePracticeClick = { ids ->
                    navController.navigate(Screen.MemorizePractice.createRoute(Screen.MemorizePractice.DAILY, ids))
                }
            )
        }

        composable(Screen.Bible.route) {
            // How long the reader was on screen, for the rating prompt's "read a while" (#426).
            val review = LocalInAppReview.current
            DisposableEffect(Unit) {
                val openedAt = SystemClock.elapsedRealtime()
                onDispose { review?.addReadingTime(SystemClock.elapsedRealtime() - openedAt) }
            }
            BibleView(
                bibleViewModel,
                modifier = Modifier.padding(padding),
                onSignInClick = { navController.navigate(Screen.Login.route) },
                onChooseVersion = { navController.navigate(Screen.VersionPicker.route) }
            )
        }

        composable(Screen.Search.route) {
            // The search is kept (it lives in the ViewModel), so Back returns to the same results.
            SearchView(
                bibleViewModel,
                modifier = keyboardScreenModifier,
                // "Ask about this" (#401): Ask opens as its tab, with the search's words ready to send.
                onAskHelper = if (BuildConfig.AI_HELPER_ENABLED) {
                    { question ->
                        askViewModel.startWithQuestion(question)
                        navController.navigateToTab(Screen.Ask.route)
                    }
                } else {
                    null
                }
            ) { bookId, chapter, verse ->
                bibleViewModel.setBook(bookId, chapter, verse)
                navController.navigate(Screen.Bible.route)
            }
        }


        if (BuildConfig.AI_HELPER_ENABLED) {
            composable(Screen.Ask.route) {
                val isLoggedIn by authViewModel.isLoggedIn.collectAsState()
                AskView(
                    askViewModel = askViewModel,
                    bibleViewModel = bibleViewModel,
                    isLoggedIn = isLoggedIn,
                    modifier = keyboardScreenModifier,
                    onSignInClick = { navController.navigate(Screen.Login.route) },
                    onWakeServer = { authViewModel.wakeServer() },
                    onSessionEnded = { authViewModel.refreshCurrentUser() },
                    onReadChapter = { bookId, chapter, verse ->
                        bibleViewModel.setBook(bookId, chapter, verse)
                        navController.navigate(Screen.Bible.route)
                    }
                )
            }

            composable(Screen.AskConversations.route) {
                AskConversationsView(askViewModel, modifier = screenModifier) { navController.popBackStack() }
            }
        }

        composable(Screen.You.route) {
            YouView(
                bibleViewModel = bibleViewModel,
                authViewModel = authViewModel,
                modifier = screenModifier,
                onSignInClick = { navController.navigate(Screen.Login.route) },
                onLibraryClick = { tab -> navController.navigate(Screen.Library.createRoute(tab)) },
                onContinueReadingClick = { navController.navigate(Screen.Bible.route) },
                onBookmarkClick = {
                    bibleViewModel.goToBookmark()
                    navController.navigate(Screen.Bible.route)
                }
            )
        }

        composable(Screen.Settings.route) {
            SettingsView(
                bibleViewModel = bibleViewModel,
                authViewModel = authViewModel,
                // Its search field (#598).
                modifier = keyboardScreenModifier,
                onSignInClick = { navController.navigate(Screen.Login.route) },
                onAccountClick = { navController.navigate(Screen.Account.route) },
                onReadingSettingsClick = { navController.navigate(Screen.ReadingSettings.route) },
                onLanguageClick = { navController.navigate(Screen.LanguagePicker.route) },
                onBibleVersionClick = {
                    bibleViewModel.clearDownloadMessages()
                    navController.navigate(Screen.VersionPicker.route)
                },
                onLicensesClick = { navController.navigate(Screen.Licenses.route) }
            )
        }

        composable(Screen.Account.route) { entry ->
            AccountView(
                bibleViewModel = bibleViewModel,
                authViewModel = authViewModel,
                modifier = screenModifier,
                onSignedOut = { navController.popBackIfCurrent(entry) }
            )
        }

        composable(Screen.ReadingSettings.route) {
            ReadingSettingsView(bibleViewModel, modifier = screenModifier)
        }

        composable(Screen.LanguagePicker.route) {
            LanguagePickerView(modifier = screenModifier)
        }

        composable(Screen.Licenses.route) {
            LicensesView(onMessage = { bibleViewModel.showMessage(it) }, modifier = screenModifier)
        }

        composable(
            Screen.Library.route,
            arguments = listOf(navArgument("tab") { type = NavType.StringType })
        ) { backStackEntry ->
            LibraryView(
                bibleViewModel = bibleViewModel,
                modifier = keyboardScreenModifier,
                initialTab = backStackEntry.arguments?.getString("tab"),
                onPractice = { game, ids ->
                    navController.navigate(Screen.MemorizePractice.createRoute(game, ids))
                },
                onOpenDetail = { type, localId ->
                    navController.navigate(Screen.LibraryItemDetail.createRoute(type, localId))
                }
            )
        }

        composable(
            Screen.MemorizePractice.route,
            arguments = listOf(
                navArgument("game") { type = NavType.StringType },
                navArgument("ids") { type = NavType.StringType; defaultValue = "" }
            )
        ) { backStackEntry ->
            val ids = backStackEntry.arguments?.getString("ids").orEmpty()
                .split(',').mapNotNull { it.toLongOrNull() }
            val gameArg = backStackEntry.arguments?.getString("game")
            MemorizePracticeView(
                bibleViewModel = bibleViewModel,
                ids = ids,
                game = PracticeGame.fromStored(gameArg),
                learn = gameArg == Screen.MemorizePractice.LEARN,
                daily = gameArg == Screen.MemorizePractice.DAILY,
                // "Type it from memory" has a text field (#225, #228).
                modifier = keyboardScreenModifier,
                onOpenInBible = { verse ->
                    bibleViewModel.openMemoryVerseFromLibrary(verse)
                    navController.navigate(Screen.Bible.route)
                },
                onDone = { navController.popBackStack() }
            )
        }

        composable(
            Screen.LibraryItemDetail.route,
            arguments = listOf(
                navArgument("type") { type = NavType.StringType },
                navArgument("localId") { type = NavType.LongType }
            )
        ) { backStackEntry ->
            val type = backStackEntry.arguments?.getString("type") ?: Screen.LibraryItemDetail.TYPE_HIGHLIGHT
            val localId = backStackEntry.arguments?.getLong("localId") ?: -1L
            LibraryItemDetailView(
                bibleViewModel = bibleViewModel,
                type = type,
                localId = localId,
                modifier = screenModifier,
                onOpenInBible = {
                    if (type == Screen.LibraryItemDetail.TYPE_HIGHLIGHT) {
                        bibleViewModel.libraryHighlights.value.firstOrNull { it.localId == localId }
                            ?.let { bibleViewModel.openHighlightFromLibrary(it) }
                    } else {
                        bibleViewModel.libraryNotes.value.firstOrNull { it.localId == localId }
                            ?.let { bibleViewModel.openNoteFromLibrary(it) }
                    }
                    navController.navigate(Screen.Bible.route)
                },
                // Back to Library, whose snackbar's Undo puts the card back (#492). Only while
                // this page is the one showing, so a late call can't pop Library itself.
                onDeleted = { navController.popBackIfCurrent(backStackEntry) },
                onBack = { navController.popBackIfCurrent(backStackEntry) },
                // A note listed on a highlight's page opens on its own page (#467).
                onOpenNote = { noteId ->
                    navController.navigate(Screen.LibraryItemDetail.createRoute(Screen.LibraryItemDetail.TYPE_NOTE, noteId))
                }
            )
        }

        composable(Screen.Login.route) { entry ->
            CloseWhenSignedIn(authViewModel, navController, entry) { navController.popBackStack() }
            LoginView(
                authViewModel = authViewModel,
                modifier = keyboardScreenModifier,
                onNavigateToRegister = { navController.navigate(Screen.Register.route) }
            )
        }

        composable(Screen.Register.route) { entry ->
            CloseWhenSignedIn(authViewModel, navController, entry) {
                // Back past Login too, to wherever sign-in started (You tab, a settings page,
                // the reader's nudge) rather than a fixed screen that may not be on the stack.
                if (!navController.popBackStack(Screen.Login.route, inclusive = true)) {
                    navController.popBackStack()
                }
            }
            RegisterView(
                authViewModel = authViewModel,
                modifier = keyboardScreenModifier,
                onNavigateToLogin = { navController.popBackStack() }
            )
        }

        composable(Screen.BookPicker.route) {
            BookPickerView(
                bibleViewModel,
                modifier = keyboardScreenModifier,
                onBackClick = {
                    navController.popBackStack()
                },
                onChapterClick = { bookId, chapterNumber ->
                    navController.navigate(Screen.VersePicker.createRoute(bookId, chapterNumber))
                },
                // A Recent place goes straight back to reading, at the chapter left off (#440).
                onRecentClick = { bookId, chapterNumber ->
                    bibleViewModel.setBook(bookId, chapterNumber)
                    navController.returnToReader()
                }
            )
        }

        composable(
            Screen.VersePicker.route,
            arguments = listOf(
                navArgument("bookId") { type = NavType.IntType },
                navArgument("chapter") { type = NavType.IntType }
            )
        ) { backStackEntry ->
            val bookId = backStackEntry.arguments?.getInt("bookId") ?: 1
            val chapter = backStackEntry.arguments?.getInt("chapter") ?: 1
            VersePickerView(
                bibleViewModel,
                bookId = bookId,
                chapter = chapter,
                modifier = screenModifier,
                onBackClick = {
                    navController.popBackStack()
                } ,
                onVerseClicked = { verse ->
                    // Only now — with book, chapter, AND verse all known together — does the
                    // chapter actually load. Loading eagerly when the chapter was first picked
                    // (defaulting to verse 1) let that load's completion race this later verse
                    // pick and land after it, silently resetting the scroll target back to 1.
                    bibleViewModel.setBook(bookId, chapter, verse)
                    navController.returnToReader()
                }
            )

        }

        composable(Screen.VersionPicker.route) {
            VersionPickerView(
                bibleViewModel,
                modifier = keyboardScreenModifier,
                onVersionClicked = {
                    navController.returnToReader()
                }
            )
        }
    }
}

/**
 * Leaves a sign-in screen once the person is signed in, but only while it's the screen showing:
 * if they left during a slow sign-in, closing then would pop whatever they went to instead
 * (#134). If they come back to it later, it closes then.
 */
@Composable
private fun CloseWhenSignedIn(
    authViewModel: AuthViewModel,
    navController: NavHostController,
    entry: NavBackStackEntry,
    close: () -> Unit
) {
    val isLoggedIn by authViewModel.isLoggedIn.collectAsState()
    LaunchedEffect(isLoggedIn) {
        if (isLoggedIn && navController.currentBackStackEntry?.id == entry.id) close()
    }
}

/** Pops [entry] only while it's still the page on top, so a second tap during its exit animation
 *  doesn't pop the page under it too (#492). */
private fun NavController.popBackIfCurrent(entry: NavBackStackEntry) {
    if (currentBackStackEntry?.id == entry.id) popBackStack()
}
