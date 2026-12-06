package com.rileysu.rtech.machine

import com.rileysu.rtech.material.Tier

/**
 * ADR 0026 scaling. Base (tier-1) numbers in [base]; each tier above tier 1 quadruples FE buffer,
 * generator output, cable limits etc. and doubles machine speed (halves ticks) while FE/t ×4.
 */
object MachineStats {
    /** Tier-1 FE buffer; ×4 per tier (ADR 0026). */
    const val TIER_ONE_BUFFER = 10_000

    /** Electric Furnace tier-1 FE/t; ×4 per tier. */
    const val FURNACE_FE_PER_TICK_TIER_ONE = 10

    /** Electric Furnace tier-1 ticks per operation; halves per tier. */
    const val FURNACE_TICKS_TIER_ONE = 200

    /** Combustion Generator tier-1 output FE/t; ×4 per tier. */
    const val GENERATOR_OUTPUT_TIER_ONE = 20

    /** FE a coal-equivalent unit yields; any fuel yields burnTime × output FE/t (ADR 0011). */
    const val FUEL_FE_PER_TICK_MULTIPLIER = 1

    /** Tier-1 buffer; tier-N buffer = tier-1 × 4^(N-1) (ADR 0026). */
    fun buffer(tier: Tier): Int = scaleFour(TIER_ONE_BUFFER, tier)

    /** Tier-1 value scaled ×4 per tier above tier 1. */
    fun scaleFour(tierOne: Int, tier: Tier): Int {
        var value = tierOne.toLong()
        repeat(tier.number - 1) { value *= 4 }
        return value.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    /** Tier-1 value scaled ×2 per tier above tier 1 (machine speed); integer-divided, min 1. */
    fun scaleTwo(tierOne: Int, tier: Tier): Int {
        var value = tierOne
        repeat(tier.number - 1) { value /= 2 }
        return value.coerceAtLeast(1)
    }
}
