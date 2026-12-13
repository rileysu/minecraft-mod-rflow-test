package com.rileysu.rtech.recipe

import com.rileysu.rtech.material.Tier

/** What a recipe shows of itself: the amount of each output, the minimum tier and the ticks it takes. It holds no Minecraft types. */
interface RecipeSummary {
    val amounts: List<Double>
    val minTier: Tier
    val ticks: Int
}
