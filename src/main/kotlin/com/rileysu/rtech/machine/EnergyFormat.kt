package com.rileysu.rtech.machine

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * FE label formatting (spec #48 screens, ADR 0011). **Short labels** ([short]) compact with `k`
 * (thousands) and `M` (millions) suffixes, one decimal place, trailing `.0` trimmed. **Exact
 * labels** ([exactFe]) give the full integer FE. Tooltips show exact FE; short forms sit on bars.
 */
object EnergyFormat {
    /** Below 1,000 no suffix; `k` from 1,000; `M` from 1,000,000. One decimal, `.0` trimmed. */
    fun short(amount: Int): String {
        val value = amount.toLong()
        return when {
            abs(value) >= 1_000_000L -> suffixed(value / 1_000_000.0, "M")
            abs(value) >= 1_000L -> suffixed(value / 1_000.0, "k")
            else -> value.toString()
        }
    }

    /** `"<amount> FE"` with the full integer, no compaction. */
    fun exactFe(amount: Int): String = "$amount FE"

    private fun suffixed(scaled: Double, suffix: String): String {
        // round to one decimal; trim a trailing `.0`
        val rounded = (scaled * 10.0).roundToLong() / 10.0
        val number = if (rounded == rounded.toLong().toDouble()) rounded.toLong().toString() else rounded.toString()
        return "$number$suffix"
    }
}
