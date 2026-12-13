package com.outdoor.timer

import androidx.compose.ui.graphics.Color

/**
 * Shared surface colour for all UNSELECTED duration chips (the five preset
 * pills and the custom chip). They are the same component class at the same
 * hierarchy level, so they must render identically.
 *
 * Must follow the theme: a hardcoded white looks pure-white on a light
 * background but grey on a dark one, which made the custom chip visibly
 * different from the preset pills. Using black-tint-on-light / white-tint-
 * on-dark keeps every unselected chip at the same perceived lightness.
 */
object ChipColors {
    fun unselectedSurface(dark: Boolean): Color =
        if (dark) Color.White.copy(0.06f) else Color.Black.copy(0.04f)
}
