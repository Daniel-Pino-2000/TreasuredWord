package com.application.bibleapp.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/*
 * The colors of Memorize's Lamp game (#478): the room the lamp lights, which darkens with every
 * drop of oil lost. Only the room darkens; the verse and the keys sit on their own card
 * (surfaceContainerLow, the sheets' color), so their contrast never changes.
 */

/** The room once the lamp is out: a deep night in each theme's own hue, darker still in dark mode. */
fun ThemePalette.night(isDark: Boolean): Color = when (this) {
    ThemePalette.PARCHMENT -> if (isDark) Color(0xFF0A0806) else Color(0xFF2A2118)
    ThemePalette.INK -> if (isDark) Color(0xFF000000) else Color(0xFF1C1C1C)
    ThemePalette.GRAPHITE -> if (isDark) Color(0xFF08090A) else Color(0xFF1F2124)
    ThemePalette.SAGE -> if (isDark) Color(0xFF060907) else Color(0xFF18221B)
    ThemePalette.SLATE -> if (isDark) Color(0xFF05070A) else Color(0xFF161D26)
    ThemePalette.ROSE -> if (isDark) Color(0xFF0A0607) else Color(0xFF26181C)
}

/**
 * The room with [drops] of [maxDrops] left: the theme's surface when full, night when out, in even
 * steps between.
 */
fun lampRoom(scheme: ColorScheme, night: Color, drops: Int, maxDrops: Int): Color =
    lerp(scheme.surface, night, lampDarkness(drops, maxDrops))

/** How dark the room is, 0 (full) to 1 (out). Eased, so the last drops darken it most. */
fun lampDarkness(drops: Int, maxDrops: Int): Float {
    val lost = 1f - drops.coerceIn(0, maxDrops) / maxDrops.toFloat()
    return lost * (0.4f + 0.6f * lost)
}

/**
 * The lamp's body on [room]: the theme's secondary, as designed, while it stands out there (3:1).
 * Once the room has darkened to near it (Ink's black body in a dark room) it's inversePrimary, the
 * accent made for dark grounds, or, in the half-light where neither does, the page's own light
 * surface.
 */
fun lampBody(scheme: ColorScheme, room: Color): Color {
    if (contrastOf(scheme.secondary, room) >= LAMP_BODY_CONTRAST) return scheme.secondary
    return listOf(scheme.inversePrimary, scheme.surface, scheme.onSurface).maxBy { contrastOf(it, room) }
}

private const val LAMP_BODY_CONTRAST = 3.0

/** How strong the halo is at its middle, where the flame burns. */
const val LAMP_GLOW_ALPHA = 0.85f

/**
 * What the flame burns against: the middle of the halo ([lampGlow]) over [room].
 */
fun lampFlameGround(scheme: ColorScheme, room: Color): Color =
    lampGlow(scheme).copy(alpha = LAMP_GLOW_ALPHA).compositeOver(room)

/**
 * The flame in [room]: tertiary, as designed, while it stands out against its halo; otherwise
 * tertiaryContainer, the other of the pair (Ink's tertiary is white, a white flame in a white
 * halo). Its core is drawn in the other one.
 */
fun lampFlame(scheme: ColorScheme, room: Color): Color {
    val ground = lampFlameGround(scheme, room)
    return if (contrastOf(scheme.tertiary, ground) >= LAMP_BODY_CONTRAST) scheme.tertiary
    else listOf(scheme.tertiary, scheme.tertiaryContainer).maxBy { contrastOf(it, ground) }
}

/** The flame's core: whichever of tertiary and tertiaryContainer the flame isn't. */
fun lampFlameCore(scheme: ColorScheme, flame: Color): Color =
    if (flame == scheme.tertiary) scheme.tertiaryContainer else scheme.tertiary

/**
 * A letter key found in the word: amber (tertiary, with onTertiary), unless tertiary hardly stands
 * out on the keys' card (Ink light's white); then tertiaryContainer, with onTertiaryContainer.
 */
fun lampRightKey(scheme: ColorScheme): kotlin.Pair<Color, Color> =
    if (contrastOf(scheme.tertiary, scheme.surfaceContainerLow) >= LAMP_BODY_CONTRAST) scheme.tertiary to scheme.onTertiary
    else scheme.tertiaryContainer to scheme.onTertiaryContainer

/**
 * The lamp's warm halo: tertiaryContainer, as designed, or tertiary where that's the lighter one
 * (dark mode, where the halo is the main cue); in Ink light both are near black, so inversePrimary.
 * A light glow is what reads as light in a darkening room.
 */
fun lampGlow(scheme: ColorScheme): Color =
    listOf(scheme.tertiaryContainer, scheme.tertiary, scheme.inversePrimary).maxBy { it.luminance() }

private fun contrastOf(a: Color, b: Color): Double {
    val la = a.luminance() + 0.05
    val lb = b.luminance() + 0.05
    return maxOf(la, lb).toDouble() / minOf(la, lb)
}
