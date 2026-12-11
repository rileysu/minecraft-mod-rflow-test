package com.rileysu.rtech.energy

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.neoforged.neoforge.transfer.energy.EnergyHandler
import net.neoforged.neoforge.transfer.transaction.TransactionContext

/**
 * The `EnergyHandler` every cable exposes (ADR 0028). It holds nothing: [insert] passes energy straight to its
 * network's consumers and then storage inside the caller's transaction, capped per [side] by the cable's tier, and [extract] gives nothing.
 */
class CableEnergyHandler(private val networks: EnergyNetworks, private val pos: BlockPos, private val side: Direction?) : EnergyHandler {
    override fun getAmountAsLong(): Long = 0

    override fun getCapacityAsLong(): Long = 0

    override fun insert(amount: Int, transaction: TransactionContext): Int =
        networks.networkAt(pos)?.insert(pos, side, amount, transaction) ?: 0

    override fun extract(amount: Int, transaction: TransactionContext): Int = 0

    companion object {
        /** The handler of the cable at [pos] as seen from [side], or `null` on a client level, which has no networks. */
        fun of(level: net.minecraft.world.level.Level, pos: BlockPos, side: Direction?): CableEnergyHandler? =
            (level as? ServerLevel)?.let { CableEnergyHandler(EnergyNetworkEvents.networksOf(it), pos.immutable(), side) }
    }
}
