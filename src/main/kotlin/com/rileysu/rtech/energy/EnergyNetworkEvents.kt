package com.rileysu.rtech.energy

import com.rileysu.rtech.RTech
import java.util.WeakHashMap
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.chunk.LevelChunk
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.event.level.ChunkEvent
import net.neoforged.neoforge.event.level.LevelEvent
import net.neoforged.neoforge.event.tick.LevelTickEvent

/** Holds each server level's [EnergyNetworks] and drives it from level and chunk events. */
@EventBusSubscriber(modid = RTech.MOD_ID)
object EnergyNetworkEvents {
    private val networks = WeakHashMap<ServerLevel, EnergyNetworks>()

    /** The networks of [level], made on first use. */
    fun networksOf(level: ServerLevel): EnergyNetworks = networks.getOrPut(level) { EnergyNetworks(level) }

    @SubscribeEvent
    fun onLevelTick(event: LevelTickEvent.Post) {
        (event.level as? ServerLevel)?.let { networksOf(it).tick() }
    }

    @SubscribeEvent
    fun onLevelUnload(event: LevelEvent.Unload) {
        (event.level as? ServerLevel)?.let { networks.remove(it)?.clear() }
    }

    /** A loaded chunk's cables are found by the next flood fill, which is how networks rebuild from blocks. */
    @SubscribeEvent
    fun onChunkLoad(event: ChunkEvent.Load) = markCables(event.chunk as? LevelChunk)

    /** An unloaded chunk's cables split their networks at the chunk edge. */
    @SubscribeEvent
    fun onChunkUnload(event: ChunkEvent.Unload) = markCables(event.chunk as? LevelChunk)

    private fun markCables(chunk: LevelChunk?) {
        val level = chunk?.level as? ServerLevel ?: return
        val networks = networksOf(level)
        chunk.findBlocks({ it.block is CableBlock }) { pos, _ -> networks.changed(pos) }
    }
}
