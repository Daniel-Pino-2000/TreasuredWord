package com.application.bibleapp.debug

import android.app.Activity
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.ViewModelProvider
import com.application.bibleapp.MainActivity
import com.application.bibleapp.data.remote.HelloAoBibleDataSource
import com.application.bibleapp.data.remote.OurMannaBibleDataSource
import com.application.bibleapp.data.repository.BibleRepository
import com.application.bibleapp.ui.theme.ThemeMode
import com.application.bibleapp.ui.theme.ThemePalette
import com.application.bibleapp.viewmodel.BibleViewModel
import com.application.bibleapp.viewmodel.BibleViewModelFactory
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit

/**
 * Switches the color theme and light/dark from adb, to check a screen in all of them without
 * editing bible_prefs.xml by hand, which had damaged the file and lost a sign-in (#612):
 *
 * `adb shell content call --uri content://com.treasuredword.app.debugtheme --method set --arg INK,DARK`
 *
 * Give a palette, a mode, or both. An open app changes in place, on the same screen or sheet; a
 * closed one opens in the new theme. The command prints the theme now set, or what was wrong.
 *
 * A provider rather than a broadcast receiver: `content call` prints the answer, and the system
 * creates providers before any activity, so this one can keep track of the open [MainActivity].
 * Only in the debug source set, and its manifest entry only lets adb's shell call it.
 */
class DebugThemeProvider : ContentProvider() {

    /** Main thread only. */
    private var openActivity: MainActivity? = null

    override fun onCreate(): Boolean {
        val application = context?.applicationContext as? Application ?: return false
        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                if (activity is MainActivity) openActivity = activity
            }

            override fun onActivityDestroyed(activity: Activity) {
                if (openActivity === activity) openActivity = null
            }

            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        })
        return true
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        if (method != "set") return answer("error", "Unknown method \"$method\", use \"set\"")
        val choice = parseThemeChoice(arg.orEmpty()).getOrElse { return answer("error", it.message.orEmpty()) }
        val appContext = requireNotNull(context).applicationContext
        // Calls arrive on a binder thread; the view model belongs to the main one.
        val task = FutureTask { apply(choice, appContext) }
        Handler(Looper.getMainLooper()).post(task)
        return answer("theme", task.get(10, TimeUnit.SECONDS))
    }

    private fun apply(choice: ThemeChoice, appContext: Context): String {
        val repository = BibleRepository(appContext, HelloAoBibleDataSource(), OurMannaBibleDataSource())
        val activity = openActivity
        if (activity != null) {
            // The same instance the screens use, through the same functions Settings calls.
            val viewModel = ViewModelProvider(activity, BibleViewModelFactory(activity))[BibleViewModel::class.java]
            choice.palette?.let(viewModel::setThemePalette)
            choice.mode?.let(viewModel::setThemeMode)
        } else {
            choice.palette?.let(repository::saveThemePalette)
            choice.mode?.let(repository::saveThemeMode)
        }
        return "${repository.loadThemePalette()},${repository.loadThemeMode()}"
    }

    private fun answer(key: String, value: String) = Bundle().apply { putString(key, value) }

    // Only call() is offered; there is no data to read or write.
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}

/** What the command asked for; null leaves that setting as it is. */
internal data class ThemeChoice(val palette: ThemePalette?, val mode: ThemeMode?)

/** Reads "INK,DARK": a palette, a mode, or both, in any order and case. A misspelled name fails
 *  rather than being skipped, or a check would quietly run in the wrong theme. */
internal fun parseThemeChoice(arg: String): Result<ThemeChoice> = runCatching {
    var choice = ThemeChoice(palette = null, mode = null)
    val names = arg.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    require(names.isNotEmpty()) { "Nothing to set. $themeChoiceHelp" }
    for (name in names) {
        val palette = ThemePalette.entries.find { it.name.equals(name, ignoreCase = true) }
        val mode = ThemeMode.entries.find { it.name.equals(name, ignoreCase = true) }
        choice = when {
            palette != null && choice.palette == null -> choice.copy(palette = palette)
            mode != null && choice.mode == null -> choice.copy(mode = mode)
            palette != null || mode != null -> throw IllegalArgumentException("Two palettes or two modes in \"$arg\"")
            else -> throw IllegalArgumentException("Unknown theme \"$name\". $themeChoiceHelp")
        }
    }
    choice
}

private val themeChoiceHelp
    get() = "Palettes: ${ThemePalette.entries.joinToString()}. Modes: ${ThemeMode.entries.joinToString()}."
