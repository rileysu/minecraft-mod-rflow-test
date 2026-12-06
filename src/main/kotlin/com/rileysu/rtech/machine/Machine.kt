package com.rileysu.rtech.machine

import com.rileysu.rtech.material.Tier

/** An RTech machine type, eg `crusher`, placed at any tier in [tiers] (ADR 0014). */
data class Machine(val id: String, val tiers: ClosedRange<Tier>) {

    /** Whether a placed machine of this type may sit at [tier]; its tier lives in the `tier` blockstate. */
    fun allows(tier: Tier): Boolean = tier in tiers

    /**
     * Whether an Upgrade Kit at [kitTier] raises a machine at [current] one tier (ADR 0014):
     * the kit's tier is exactly one above the machine's and within this machine's tier range.
     */
    fun canRaise(current: Tier, kitTier: Tier): Boolean = kitTier.number == current.number + 1 && allows(kitTier)

    /** The tier a freshly crafted or placed machine starts at; always [Tier.ONE], the machine's first tier. */
    val firstTier: Tier get() = tiers.start

    companion object {
        /** The tier-1 Combustion Generator, spanning tiers 1 to 2 (ADR 0011); burns fuel into FE. */
        val COMBUSTION_GENERATOR = Machine("combustion_generator", Tier.ONE..Tier.TWO)

        /** The tier-1 Electric Furnace, spanning tiers 1 to 5 (ADR 0014, ADR 0026); smelts on FE. */
        val ELECTRIC_FURNACE = Machine("electric_furnace", Tier.ONE..Tier.FIVE)

        /**
         * The Battery's shared-menu descriptor (ADR 0011, Battery). Not a [MachineBlock] and not in
         * [ALL]: it carries no machine front/datagen, but reuses [com.rileysu.rtech.machine.MachineMenu]
         * and the shared screen, which key off a [Machine] for naming and tier. Spans tiers 1 to 2.
         */
        val BATTERY = Machine("battery", Tier.ONE..Tier.TWO)

        /** Every RTech machine. Tier content adds each machine here, and datagen makes its front textures. */
        val ALL: List<Machine> = listOf(COMBUSTION_GENERATOR, ELECTRIC_FURNACE)
    }
}
