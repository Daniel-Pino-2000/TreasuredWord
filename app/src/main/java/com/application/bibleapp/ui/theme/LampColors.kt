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

/*
 * The flame (#582): a real fire's colors in every theme, not a color role, since a teal or green
 * flame (Parchment's or Rose's tertiary) didn't read as fire. Amber with a pale core and a dark
 * burnt-orange edge, so the edge shows in a light or half-lit room and the core in a dark one.
 */
val LampFlameOuter = Color(0xFFF29A2E)
val LampFlameEdge = Color(0xFF7E3505)
val LampFlameCore = Color(0xFFFFF0BF)

/** The halo around the flame: a warm gold light, faint enough that the flame stands out in it. */
val LampGlow = Color(0xFFFFC85A)

/** How strong the halo is at its middle, where the flame burns. */
const val LAMP_GLOW_ALPHA = 0.4f

/** What the flame burns against: the middle of the halo over [room]. */
fun lampFlameGround(room: Color): Color = LampGlow.copy(alpha = LAMP_GLOW_ALPHA).compositeOver(room)

/**
 * The clay's shadowed underside: the body, darkened, but only as far as it still stands out on
 * [room] (a light body in a half-dark room would sink into it).
 */
fun lampShade(body: Color, room: Color): Color =
    listOf(0.22f, 0.15f, 0.08f).map { lerp(body, Color.Black, it) }
        .firstOrNull { contrastOf(it, room) >= LAMP_BODY_CONTRAST } ?: body

/** The filling hole on top of the lamp: the body, darkened (it sits inside the body's outline). */
fun lampHole(body: Color): Color = lerp(body, Color.Black, 0.45f)

/** The light catching the lamp's shoulder: the body, lightened. */
fun lampHighlight(body: Color): Color = lerp(body, Color.White, 0.45f)

/**
 * A letter key found in the word: amber (tertiary, with onTertiary), unless tertiary hardly stands
 * out on the keys' card (Ink light's white); then tertiaryContainer, with onTertiaryContainer.
 */
fun lampRightKey(scheme: ColorScheme): kotlin.Pair<Color, Color> =
    if (contrastOf(scheme.tertiary, scheme.surfaceContainerLow) >= LAMP_BODY_CONTRAST) scheme.tertiary to scheme.onTertiary
    else scheme.tertiaryContainer to scheme.onTertiaryContainer

internal fun contrastOf(a: Color, b: Color): Double {
    val la = a.luminance() + 0.05
    val lb = b.luminance() + 0.05
    return maxOf(la, lb).toDouble() / minOf(la, lb)
}
