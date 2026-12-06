package com.rileysu.rtech.cable

import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.chunk.LevelChunk
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.level.ChunkEvent
import net.neoforged.neoforge.event.tick.LevelTickEvent

/**
 * The per-level Energy network manager (ADR 0011, ADR 0028). One per [ServerLevel]; finds each
 * [EnergyNetwork] by flood fill when a cable or its neighbour changes; ticks each network once
 * per tick; **saves nothing**, rebuilding from blocks on load. Cables have no block entity.
 */
object CableNetworks {

    /** Per-level transient state; never serialized. */
    private class LevelData {
        /** Every cable block position tracked in this level. */
        val cables: MutableSet<BlockPos> = mutableSetOf()

        /** Cached networks; rebuilt when [dirty]. */
        var networks: List<EnergyNetwork> = emptyList()

        /** Networks must be rebuilt from blocks. */
        var dirty: Boolean = true
    }

    private val levels = mutableMapOf<ServerLevel, LevelData>()

    /** Registers the per-level tick + chunk listeners on the NeoForge event bus. */
    fun init() {
        NeoForge.EVENT_BUS.register(this)
    }

    /** A cable was placed or changed; rebuild networks. */
    fun onCableChanged(level: ServerLevel, pos: BlockPos) {
        val data = data(level)
        data.cables += pos
        data.dirty = true
    }

    /** A cable was removed; rebuild networks from blocks. */
    fun onCableRemoved(level: ServerLevel, pos: BlockPos) {
        val data = data(level)
        data.cables -= pos
        data.dirty = true
    }

    /** The network containing [pos], a cable; rebuilt if dirty. [pos] needn't be tracked yet. */
    fun networkAt(level: ServerLevel, pos: BlockPos): EnergyNetwork? {
        if (level.getBlockState(pos).block !is CableBlock) return null
        val data = data(level)
        if (data.cables.add(pos)) data.dirty = true
        rebuildIfDirty(level, data)
        return data.networks.firstOrNull { it.contains(pos) }
    }

    /** Ticks every network once per tick. */
    @SubscribeEvent
    fun onLevelTick(event: LevelTickEvent.Post) {
        val level = event.level
        if (level !is ServerLevel) return
        tick(level)
    }

    /** Rebuilds if needed and ticks each network once. */
    fun tick(level: ServerLevel) {
        val data = data(level)
        rebuildIfDirty(level, data)
        for (network in data.networks) network.tick()
    }

    /** Rebuilding from blocks on load: scan a loaded chunk for cables; saves nothing. */
    @SubscribeEvent
    fun onChunkLoad(event: ChunkEvent.Load) {
        val level = event.level
        if (level !is ServerLevel) return
        val chunk = event.chunk
        val data = data(level)
        scanChunk(level, chunk, data)
        data.dirty = true
    }

    /** Drop a chunk's cables; networks rebuild from remaining blocks. */
    @SubscribeEvent
    fun onChunkUnload(event: ChunkEvent.Unload) {
        val level = event.level
        if (level !is ServerLevel) return
        val data = data(level)
        val chunkPos = event.chunk.pos
        data.cables.removeIf { chunkPos == ChunkPos(it.x shr 4, it.z shr 4) }
        data.dirty = true
    }

    /** Forgets a level entirely. */
    fun onLevelUnload(level: ServerLevel) {
        levels -= level
    }

    // ---- internals --------------------------------------------------------------

    private fun data(level: ServerLevel): LevelData = levels.getOrPut(level) { LevelData() }

    /** Rebuilds all networks by flood fill from every tracked cable, once. */
    private fun rebuildIfDirty(level: ServerLevel, data: LevelData) {
        if (!data.dirty) return
        // drop cables no longer cable blocks
        data.cables.removeIf { level.getBlockState(it).block !is CableBlock }
        val visited = mutableSetOf<BlockPos>()
        val networks = mutableListOf<EnergyNetwork>()
        for (seed in data.cables) {
            if (seed in visited) continue
            networks += buildNetwork(level, seed, data.cables, visited)
        }
        data.networks = networks
        data.dirty = false
    }

    /** Flood fill over connected cables (any tier, unless a face is disabled); no endpoints needed. */
    private fun buildNetwork(
        level: ServerLevel,
        seed: BlockPos,
        knownCables: Set<BlockPos>,
        visited: MutableSet<BlockPos> = mutableSetOf(),
    ): EnergyNetwork {
        val cables = mutableSetOf<BlockPos>()
        val queue = ArrayDeque<BlockPos>()
        queue += seed
        while (queue.isNotEmpty()) {
            val pos = queue.removeFirst()
            if (pos in cables) continue
            val state = level.getBlockState(pos)
            if (state.block !is CableBlock) continue
            cables += pos
            visited += pos
            for (direction in net.minecraft.core.Direction.entries) {
                // this face must not be disabled toward the neighbour, and the neighbour's back face must not be
                if (state.connection(direction) == CableConnection.DISABLED) continue
                val neighbourPos = pos.relative(direction)
                val neighbourState = level.getBlockState(neighbourPos)
                if (neighbourState.block !is CableBlock) continue
                if (neighbourState.connection(direction.opposite) == CableConnection.DISABLED) continue
                if (neighbourPos !in cables) queue += neighbourPos
            }
        }
        // register every discovered cable so loading-only cables aren't lost
        return EnergyNetwork(level, cables)
    }

    /** Scans a whole loaded chunk for cable blocks. */
    private fun scanChunk(level: ServerLevel, chunk: LevelChunk, data: LevelData) {
        val pos = chunk.pos
        val minX = pos.minBlockX
        val minZ = pos.minBlockZ
        val minY = level.minY
        val maxY = level.maxY
        val mutable = BlockPos.MutableBlockPos()
        for (x in minX until minX + 16) {
            for (z in minZ until minZ + 16) {
                for (y in minY until maxY) {
                    mutable.set(x, y, z)
                    if (chunk.getBlockState(mutable).block is CableBlock) data.cables += mutable.immutable()
                }
            }
        }
    }
}
