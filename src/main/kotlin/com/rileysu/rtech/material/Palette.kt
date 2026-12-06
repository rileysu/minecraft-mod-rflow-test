package com.rileysu.rtech.material

/** One of the 5 positions in a [Palette], darkest to lightest. */
enum class Shade { DARKEST, DARK, MID, LIGHT, LIGHTEST }

/**
 * The 5 shades of one [Material], darkest to lightest, each an opaque `0xRRGGBB` colour. They are
 * the only colours any texture of that material uses.
 */
data class Palette(val darkest: Int, val dark: Int, val mid: Int, val light: Int, val lightest: Int) {

    operator fun get(shade: Shade): Int = when (shade) {
        Shade.DARKEST -> darkest
        Shade.DARK -> dark
        Shade.MID -> mid
        Shade.LIGHT -> light
        Shade.LIGHTEST -> lightest
    }
}
