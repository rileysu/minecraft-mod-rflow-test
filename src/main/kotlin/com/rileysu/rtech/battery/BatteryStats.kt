package com.rileysu.rtech.battery

import com.rileysu.rtech.cable.CableTier
import com.rileysu.rtech.machine.MachineStats
import com.rileysu.rtech.material.Tier

/**
 * ADR 0011 Battery sizing. The Bronze Battery holds 100,000 FE and the Steel Battery 400,000 FE,
 * and each inserts and extracts at its tier's cable limit (128 / 512 FE/t). The tier-1 numbers are
 * the base; each tier above quadruples capacity and rate (ADR 0026's x4 rule).
 */
object BatteryStats {
    /** Tier-1 (Bronze) Battery capacity in FE; x4 per tier (ADR 0011). */
    const val TIER_ONE_CAPACITY = 100_000

    /** This [tier]'s Battery buffer in FE. */
    fun capacity(tier: Tier): Int = MachineStats.scaleFour(TIER_ONE_CAPACITY, tier)

    /** This [tier]'s per-face insert/extract rate in FE/t: its cable limit (ADR 0011). */
    fun rate(tier: Tier): Int = when (tier) {
        Tier.ONE -> CableTier.BRONZE.connectionLimit
        Tier.TWO -> CableTier.STEEL.connectionLimit
        else -> MachineStats.scaleFour(CableTier.BRONZE.connectionLimit, tier)
    }
}