package com.rileysu.rtech.tool

import com.rileysu.rtech.energy.CableBlock
import com.rileysu.rtech.machine.MachineBlock
import com.rileysu.rtech.machine.UsedOnMachines
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.InteractionResult
import net.minecraft.world.item.Item
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Rotation

/**
 * The Wrench: used on a cable it toggles the clicked face's connection, and used on a machine it turns the
 * machine's `facing` a quarter turn. Both change the world on the server only.
 */
class WrenchItem(properties: Properties) : Item(properties), UsedOnMachines {

    override fun useOn(context: UseOnContext): InteractionResult {
        val level = context.level
        val pos = context.clickedPos
        val state = level.getBlockState(pos)
        val block = state.block
        if (block !is CableBlock && block !is MachineBlock) return InteractionResult.PASS
        if (level is ServerLevel) {
            when (block) {
                is CableBlock -> block.toggle(state, level, pos, context.clickedFace)
                is MachineBlock -> level.setBlock(pos, state.rotate(Rotation.CLOCKWISE_90), Block.UPDATE_ALL)
            }
        }
        return InteractionResult.SUCCESS
    }
}
