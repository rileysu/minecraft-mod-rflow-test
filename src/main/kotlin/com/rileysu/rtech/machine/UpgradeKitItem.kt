package com.rileysu.rtech.machine

import com.rileysu.rtech.material.Tier
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.InteractionResult
import net.minecraft.world.item.Item
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.level.block.Block

/**
 * An Upgrade Kit of [tier]: used on a placed [MachineBlock] one tier below it, it raises the `tier` blockstate on
 * the server and is used up. The block entity stays, so contents and energy are kept (ADR 0014).
 */
class UpgradeKitItem(properties: Properties, val tier: Tier) : Item(properties), UsedOnMachines {

    override fun useOn(context: UseOnContext): InteractionResult {
        val level = context.level
        val pos = context.clickedPos
        val state = level.getBlockState(pos)
        val machine = (state.block as? MachineBlock)?.machine ?: return InteractionResult.PASS
        if (!machine.accepts(tier, Tier.of(state.getValue(MachineBlock.TIER)))) return InteractionResult.PASS
        if (level is ServerLevel) {
            level.setBlock(pos, state.setValue(MachineBlock.TIER, tier.number), Block.UPDATE_ALL)
            context.itemInHand.consume(1, context.player)
        }
        return InteractionResult.SUCCESS
    }
}
