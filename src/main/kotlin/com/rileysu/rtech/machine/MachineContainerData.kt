package com.rileysu.rtech.machine

import net.minecraft.world.inventory.ContainerData

/**
 * Server-side [ContainerData] for the shared machine menu (spec #48): reads live from a
 * [MachineBlockEntity]; [set] is a no-op because the block entity is the source of truth and the
 * menu framework syncs slots to the client. Slot layout shared by every RTech machine menu.
 */
class MachineContainerData(private val machine: MachineBlockEntity) : ContainerData {

    override fun get(index: Int): Int = when (index) {
        ENERGY -> machine.energy.amount
        ENERGY_CAPACITY -> machine.energy.buffer
        PROGRESS -> machine.progress
        MAX_PROGRESS -> machine.maxProgress
        LIT_PROGRESS -> machine.litProgress
        LIT_TOTAL -> machine.litTotal
        LIT -> if (machine.isLit) 1 else 0
        TIER -> machine.tier.number
        else -> 0
    }

    override fun set(index: Int, value: Int) {
        // server-authoritative: block entity owns the state; client receives synced copies
    }

    override fun getCount(): Int = COUNT

    companion object {
        /** Current stored FE. */
        const val ENERGY = 0

        /** FE buffer at this tier. */
        const val ENERGY_CAPACITY = 1

        /** Current operation progress. */
        const val PROGRESS = 2

        /** Total progress for one operation. */
        const val MAX_PROGRESS = 3

        /** Current fuel-burning progress. */
        const val LIT_PROGRESS = 4

        /** Total lit progress for the current fuel. */
        const val LIT_TOTAL = 5

        /** 1 when running/lit, else 0. */
        const val LIT = 6

        /** Tier number (1-based). */
        const val TIER = 7

        /** Number of synced ints. */
        const val COUNT = 8
    }
}
