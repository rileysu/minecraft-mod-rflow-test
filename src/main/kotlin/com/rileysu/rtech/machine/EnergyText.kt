package com.rileysu.rtech.machine

import java.math.BigDecimal
import java.math.RoundingMode

/** How the screens write energy: short labels with k and M suffixes, tooltips with exact FE. */
object EnergyText {
    private const val THOUSAND = 1_000
    private const val MILLION = 1_000_000

    /** [fe] as at most 2 decimals and a suffix, cut rather than rounded, eg `12.5k` or `2.56M`. */
    fun short(fe: Int): String = when {
        fe >= MILLION -> scaled(fe, MILLION) + "M"
        fe >= THOUSAND -> scaled(fe, THOUSAND) + "k"
        else -> fe.toString()
    }

    /** The exact stored and capacity, eg `1,234 / 40,000 FE`. */
    fun exact(stored: Int, capacity: Int): String = "%,d / %,d FE".format(stored, capacity)

    /** Pixels of a bar [height] tall that [stored] of [capacity] fills; any stored energy shows at least 1. */
    fun barFill(stored: Int, capacity: Int, height: Int): Int {
        if (capacity <= 0 || stored <= 0) return 0
        return (stored.toLong() * height / capacity).toInt().coerceIn(1, height)
    }

    private fun scaled(fe: Int, unit: Int): String =
        BigDecimal(fe).divide(BigDecimal(unit), 2, RoundingMode.DOWN).stripTrailingZeros().toPlainString()
}
