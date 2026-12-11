package com.rileysu.rtech.machine

import com.rileysu.rtech.energy.CableBlock
import com.rileysu.rtech.material.Tier

/** Energy and speed grow 4× and 2× per tier (ADR 0011, ADR 0026); one rule gives every tier's numbers. */
internal fun Tier.energyScale(): Int = 1 shl (2 * (number - 1))

private fun Tier.speedScale(): Int = 1 shl (number - 1)

/** A processing machine's numbers at one [Tier]: tier 1 is 10 FE/t and 200 ticks, the speed of a vanilla furnace. */
data class ProcessorStats(val fePerTick: Int, val progressPerTick: Int, val buffer: Int) {

    /** Whole ticks one operation takes; tier 5's 12.5 rounds up to 13. */
    val ticksPerOperation: Int get() = Math.ceilDiv(PROGRESS_PER_OPERATION, progressPerTick)

    /** Energy one operation costs, which doubles per tier. */
    val fePerOperation: Int get() = fePerTick * PROGRESS_PER_OPERATION / progressPerTick

    companion object {
        /** Progress an operation needs; a tier 1 machine adds 1 per tick. */
        const val PROGRESS_PER_OPERATION = 200
        private const val TIER_ONE_FE_PER_TICK = 10
        private const val TIER_ONE_BUFFER = 10_000

        fun of(tier: Tier) = ProcessorStats(
            fePerTick = TIER_ONE_FE_PER_TICK * tier.energyScale(),
            progressPerTick = tier.speedScale(),
            buffer = TIER_ONE_BUFFER * tier.energyScale(),
        )
    }
}

/**
 * A generator's numbers at one [Tier]: tier 1 outputs 20 FE/t and burns 1 tick of fuel per tick. A higher
 * tier outputs 4× the energy by burning fuel 4× faster, so a fuel item always gives the same energy.
 */
data class GeneratorStats(val outputPerTick: Int, val burnPerTick: Int, val buffer: Int) {

    companion object {
        /** Energy each tick of an item's furnace burn time gives: 1600 ticks of coal is 32,000 FE. */
        const val FE_PER_BURN_TICK = 20
        private const val TIER_ONE_BUFFER = 10_000

        /** Energy an item with [burnTicks] of furnace burn time gives. */
        fun energyOf(burnTicks: Int): Int = burnTicks * FE_PER_BURN_TICK

        fun of(tier: Tier) = GeneratorStats(
            outputPerTick = energyOf(tier.energyScale()),
            burnPerTick = tier.energyScale(),
            buffer = TIER_ONE_BUFFER * tier.energyScale(),
        )
    }
}

/**
 * A Battery's numbers at one [Tier]: tier 1 holds 100,000 FE and each tier holds 4× the one before (ADR 0011).
 * It moves energy at its tier's cable limit, so a cable of its own tier never holds it back.
 */
data class BatteryStats(val capacity: Int, val perTick: Int) {

    companion object {
        private const val TIER_ONE_CAPACITY = 100_000

        fun of(tier: Tier) = BatteryStats(
            capacity = TIER_ONE_CAPACITY * tier.energyScale(),
            perTick = CableBlock.limitOf(tier),
        )
    }
}
