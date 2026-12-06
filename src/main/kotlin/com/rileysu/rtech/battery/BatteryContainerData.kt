package com.rileysu.rtech.battery

import net.minecraft.world.inventory.ContainerData

/**
 * Server-side [ContainerData] for the Battery menu (spec #48): reads live from a
 * [BatteryBlockEntity]; [set] is a no-op because the block entity is the source of truth. Shares
 * the energy-bar fields with [com.rileysu.rtech.machine.MachineContainerData] so the shared screen
 * reads them the same way; adds no progress/flame (a Battery has none).
 */
class BatteryContainerData(private val battery: BatteryBlockEntity) : ContainerData {

    override fun get(index: Int): Int = when (index) {
        ENERGY -> battery.energy.amount
        ENERGY_CAPACITY -> battery.energy.buffer
        TIER -> battery.tier.number
        else -> 0
    }

    override fun set(index: Int, value: Int) {
        // server-authoritative: block entity owns the state; client receives synced copies
    }

    override fun getCount(): Int = COUNT

    companion object {
        /** Current stored FE; same index as [com.rileysu.rtech.machine.MachineContainerData.ENERGY]. */
        const val ENERGY = 0

        /** FE buffer at this tier; same index as the machine data's capacity. */
        const val ENERGY_CAPACITY = 1

        /** Tier number (1-based); same index as the machine data's tier. */
        const val TIER = 7

        /** Number of synced ints; matches the machine data so the shared screen reads the same. */
        const val COUNT = 8
    }
}