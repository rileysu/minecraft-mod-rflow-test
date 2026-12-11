package com.rileysu.rtech.energy

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel

/**
 * The [EnergyNetwork]s of one level (ADR 0028). It saves nothing: it finds each network by flood fill over the
 * cables the level holds, again around every position reported [changed], and so also rebuilds from blocks on load.
 * Rebuilding waits until a network is asked for or ticked, so a burst of changes costs one flood fill.
 */
class EnergyNetworks(private val level: ServerLevel) {
    private val networkOf = HashMap<BlockPos, EnergyNetwork>()
    private val changed = LinkedHashSet<BlockPos>()
    private val budgets = TickBudgets<CableFace> { level.gameTime }

    /** Reports that the block at [pos] or one of its neighbours changed, which may join or split networks. */
    fun changed(pos: BlockPos) {
        changed += pos.immutable()
    }

    /** The network of the cable at [pos], or `null` when no cable is there. */
    fun networkAt(pos: BlockPos): EnergyNetwork? {
        rebuild()
        return networkOf[pos]
    }

    /** Ticks each network once. */
    fun tick() {
        rebuild()
        networkOf.values.toSet().forEach(EnergyNetwork::tick)
    }

    /** Forgets every network, as a level does when it unloads. */
    fun clear() {
        networkOf.clear()
        changed.clear()
    }

    /** Drops each network next to a change and floods again from its cables and the changed positions. */
    private fun rebuild() {
        if (changed.isEmpty()) return
        val seeds = LinkedHashSet<BlockPos>()
        changed.forEach { pos ->
            seeds += pos
            Direction.entries.forEach { seeds += pos.relative(it) }
        }
        changed.clear()
        seeds.mapNotNull(networkOf::get).toSet().forEach { network ->
            network.cables.forEach(networkOf::remove)
            seeds += network.cables
        }
        seeds.forEach { seed -> if (seed !in networkOf) floodFrom(seed) }
    }

    private fun floodFrom(start: BlockPos) {
        if (!isCable(start)) return
        val found = LinkedHashSet<BlockPos>()
        val open = ArrayDeque(listOf(start))
        while (open.isNotEmpty()) {
            val pos = open.removeFirst()
            if (!found.add(pos)) continue
            Direction.entries.filter { linked(pos, it) }.map { pos.relative(it) }.filter { it !in found }.forEach(open::add)
        }
        val network = EnergyNetwork(level, found, budgets)
        found.forEach { networkOf[it] = network }
    }

    /** Whether the cable at [from] and its neighbour on [face] both connect to each other. */
    private fun linked(from: BlockPos, face: Direction): Boolean =
        connectsTo(from, face) && connectsTo(from.relative(face), face.opposite)

    private fun connectsTo(pos: BlockPos, face: Direction): Boolean {
        if (!level.hasChunkAt(pos)) return false
        val state = level.getBlockState(pos)
        return state.block is CableBlock && state.getValue(CableBlock.CONNECTIONS.getValue(face)) == CableConnection.CABLE
    }

    private fun isCable(pos: BlockPos): Boolean = level.hasChunkAt(pos) && level.getBlockState(pos).block is CableBlock
}
