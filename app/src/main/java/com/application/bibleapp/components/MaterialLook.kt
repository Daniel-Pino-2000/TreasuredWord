package com.application.bibleapp.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.runtime.Composable

/*
 * Colors that Material 1.4 changed by default, kept as the app has always looked (#609) and as
 * ThemePaletteContrastTest checks them.
 */

/** The open tab's label in `onSurface`; Material's own is now `secondary`. */
@Composable
internal fun appNavigationBarItemColors() =
    NavigationBarItemDefaults.colors(selectedTextColor = MaterialTheme.colorScheme.onSurface)

/** Landscape's rail, the same. */
@Composable
internal fun appNavigationRailItemColors() =
    NavigationRailItemDefaults.colors(selectedTextColor = MaterialTheme.colorScheme.onSurface)

/** The options not chosen on `surface`; Material's own are now see-through. */
@Composable
internal fun appSegmentedButtonColors() = MaterialTheme.colorScheme.surface.let { surface ->
    SegmentedButtonDefaults.colors(inactiveContainerColor = surface, disabledInactiveContainerColor = surface)
}
