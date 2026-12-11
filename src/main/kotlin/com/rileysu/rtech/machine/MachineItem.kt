package com.rileysu.rtech.machine

import com.rileysu.rtech.RTechComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.ItemStack

/** The item of a [MachineBlock]. Its `rtech:tier` data component is the tier it places at, and names it (ADR 0014). */
class MachineItem(block: MachineBlock, properties: Properties) : BlockItem(block, properties) {

    /** "<signature material> <machine>", eg "Bronze Combustion Generator"; each tier's name is in the lang file. */
    override fun getName(stack: ItemStack): Component {
        val machineBlock = block as MachineBlock
        val tier = stack.getOrDefault(RTechComponents.TIER.get(), machineBlock.machine.tiers.start)
        return Component.translatable(machineBlock.nameKey(tier))
    }
}
