package com.rileysu.rtech.energy

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.transfer.transaction.TransactionContext

/**
 * One set of connected [CableBlock]s of any tier, with the blocks they touch (ADR 0028). It holds no energy: each
 * tick it reads what it touches fresh from the world and moves energy between those blocks.
 */
class EnergyNetwork internal constructor(
    private val level: ServerLevel,
    val cables: Set<BlockPos>,
    private val budgets: TickBudgets<CableFace>,
) {

    /** Moves one tick of energy between the blocks the network touches. */
    internal fun tick() {
        val connections = connections(parent = null)
        NetworkSharing.share(connections.map { it.endpoint }).forEach {
            EnergyEndpoints.move(connections[it.from], connections[it.to], it.amount)
        }
    }

    /**
     * Passes up to [amount] FE from a caller on [face] of the cable at [cable] to the network's consumers and then
     * its storage, inside the caller's [transaction], and returns what went in. The caller's connection is capped
     * by the cable's tier like any other, per [face], and a `null` [face] is one more connection of its own.
     * Nothing comes out of the network's own blocks.
     */
    internal fun insert(cable: BlockPos, face: Direction?, amount: Int, transaction: TransactionContext): Int {
        val limit = (level.getBlockState(cable).block as? CableBlock)?.limit ?: return 0
        val key = CableFace(cable, face)
        val takers = connections(parent = transaction).filter { it.endpoint !is EnergyEndpoint.Provider }
        val source = EnergyEndpoint.Provider(amount, cap = budgets.remaining(key, limit))
        val inserted = NetworkSharing.share(listOf(source) + takers.map { it.endpoint })
            .filter { it.from == 0 }
            .sumOf { transfer ->
                val taker = takers[transfer.to - 1]
                taker.handler.insert(transfer.amount, transaction).also { taker.spend(it, transaction) }
            }
        budgets.spend(key, inserted, transaction)
        return inserted
    }

    /** Each endpoint face of each cable whose neighbour is loaded, capped by what that cable's tier still allows this tick. */
    private fun connections(parent: TransactionContext?): List<EnergyConnection> = cables.flatMap { cablePos ->
        val state = level.getBlockState(cablePos)
        val cable = state.block as? CableBlock ?: return@flatMap emptyList()
        Direction.entries.mapNotNull { face ->
            if (state.getValue(CableBlock.CONNECTIONS.getValue(face)) != CableConnection.ENDPOINT) return@mapNotNull null
            if (!level.hasChunkAt(cablePos.relative(face))) return@mapNotNull null
            val key = CableFace(cablePos, face)
            val cap = budgets.remaining(key, cable.limit)
            if (cap == 0) return@mapNotNull null
            level.getCapability(Capabilities.Energy.BLOCK, cablePos.relative(face), face.opposite)
                ?.let { EnergyEndpoints.read(it, cap, parent) { amount, transaction -> budgets.spend(key, amount, transaction) } }
        }
    }
}

/** The connection between the cable at [cable] and the block on its [face], where `null` is a caller with no face. */
data class CableFace(val cable: BlockPos, val face: Direction?)
