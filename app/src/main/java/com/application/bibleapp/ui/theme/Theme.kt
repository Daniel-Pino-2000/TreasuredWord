package com.application.bibleapp.ui.theme

import android.content.res.Configuration
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.annotation.StringRes
import com.application.bibleapp.R

// Flat, paper-like shape language — small rounded corners on grid cells/rows,
// larger ones on sheets/dialogs. No elevation-heavy card style.
val BibleAppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** User-selectable theme preference, persisted via [com.application.bibleapp.data.repository.BibleRepository]. */
enum class ThemeMode(@StringRes val labelRes: Int) {
    SYSTEM(R.string.theme_system),
    LIGHT(R.string.theme_light),
    DARK(R.string.theme_dark)
}

/** The color theme on screen (#434), for what draws with a theme's own colors outside Compose,
 *  such as a verse image in "Match app theme". */
val LocalThemePalette = staticCompositionLocalOf { ThemePalette.PARCHMENT }

/** Whether the app is dark on screen. Same as `isSystemInDarkTheme()` in a screen, but right in a
 *  bottom sheet too: a sheet is its own window, whose configuration has the phone's night mode
 *  again rather than the app's (#597). */
val LocalDarkTheme = staticCompositionLocalOf { false }

@Composable
fun BibleAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // The color theme picked in Settings (#244); light/dark is [darkTheme], chosen separately.
    palette: ThemePalette = ThemePalette.PARCHMENT,
    // Material You dynamic color is off by default so the hand-tuned palettes (see Color.kt)
    // aren't overridden by the device wallpaper.
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        else -> palette.colorScheme(darkTheme)
    }

    // enableEdgeToEdge() only picks status/nav bar icon appearance once, from the
    // system's dark-mode setting at launch — it has no idea about this app's own
    // ThemeMode override (Settings lets a user pick Dark while their system is in
    // Light mode, or vice versa). Push the *actual* resolved theme to the window
    // insets controller on every recomposition so the icons stay readable no
    // matter which theme is actually on screen.
    val view = LocalView.current
    if (!view.isInEditMode) {
        // LocalActivity, not a cast of LocalContext: the context can be a wrapper around the
        // activity, and the cast would then quietly skip the bar update.
        val activity = LocalActivity.current
        SideEffect {
            val window = activity?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    // Material3's ModalBottomSheet opens its own window and sets *that* window's bar icon
    // appearance from isSystemInDarkTheme() — the phone's setting, not the ThemeMode override —
    // so with the app on Dark and the phone on Light every sheet got dark status icons and a
    // light nav bar (#24). isSystemInDarkTheme() reads LocalConfiguration's night bits, so make
    // those match the resolved theme for everything inside the app.
    val configuration = LocalConfiguration.current
    val nightMode = if (darkTheme) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
    val themedConfiguration = remember(configuration, nightMode) {
        if (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == nightMode) {
            configuration
        } else {
            Configuration(configuration).apply {
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or nightMode
            }
        }
    }

    CompositionLocalProvider(
        LocalConfiguration provides themedConfiguration,
        LocalThemePalette provides palette,
        LocalDarkTheme provides darkTheme
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = BibleAppShapes,
            content = content
        )
    }
}
