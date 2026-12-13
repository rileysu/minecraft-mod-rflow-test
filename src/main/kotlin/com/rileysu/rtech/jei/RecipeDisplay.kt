package com.rileysu.rtech.jei

import com.rileysu.rtech.material.Tier
import java.math.BigDecimal

/** What a recipe shows of itself: the amount of each output, the minimum tier and the ticks it takes. */
data class RecipeSummary(val amounts: List<Double>, val minTier: Tier, val ticks: Int)

/**
 * The labels a machine recipe shows in JEI: one per output, the minimum tier and the time. It holds no Minecraft
 * types so the pure layer tests it, and the plugin only draws it (ADR 0029).
 */
data class RecipeDisplay(val outputs: List<String>, val requirement: String, val time: String) {
    companion object {
        private const val TICKS_PER_SECOND = 20

        /** The labels for the recipe [summary] describes. */
        fun of(summary: RecipeSummary): RecipeDisplay =
            RecipeDisplay(summary.amounts.map(::amount), requirement(summary.minTier), time(summary.ticks))

        /** An amount of 1 or more as a multiplier, eg `1.5×`, and one below 1 as a chance, eg `10%`. */
        fun amount(amount: Double): String =
            if (amount < 1.0) plain(BigDecimal.valueOf(amount).movePointRight(2)) + "%" else plain(BigDecimal.valueOf(amount)) + "×"

        fun requirement(minTier: Tier): String = "Requires tier ${minTier.number}"

        /** [ticks] in seconds, eg `20 s`. */
        fun time(ticks: Int): String = plain(BigDecimal(ticks).divide(BigDecimal(TICKS_PER_SECOND))) + " s"

        private fun plain(value: BigDecimal): String = value.stripTrailingZeros().toPlainString()
    }
}
