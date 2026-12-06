package com.rileysu.rtech.machine

import com.rileysu.rtech.RTech
import com.rileysu.rtech.material.Tier
import net.minecraft.core.component.DataComponentType
import net.minecraft.network.chat.Component
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.Block

/**
 * A machine's item: carries `rtech:tier`, names as `"<signature material> <machine>"` per tier
 * (ADR 0014), restores `tier` + stored energy from data components on placement.
 */
class MachineBlockItem(
    block: Block,
    properties: Item.Properties,
    val machine: Machine,
) : BlockItem(block, properties) {

    /** Name key `block.rtech.<id>.tier.<tier>`, eg `Bronze Combustion Generator`; per tier. */
    override fun getName(itemStack: ItemStack): Component {
        val tier = itemStack.get(RTech.TIER) ?: machine.firstTier
        return Component.translatable("block.${RTech.MOD_ID}.${machine.id}.tier.${tier.key}")
    }

    companion object {
        /** Fresh machine item at [tier]; `rtech:tier` component set. */
        fun of(machineItem: Item, machine: Machine, tier: Tier): ItemStack =
            ItemStack(machineItem).also { it.set(RTech.TIER, tier) }

        /** `rtech:tier` data component type; re-exported for convenience. */
        val TIER_COMPONENT: DataComponentType<Tier> get() = RTech.TIER.get()

        /** `rtech:tier` stream codec; built on [Tier.CODEC]. */
        val TIER_STREAM_CODEC = ByteBufCodecs.fromCodec(Tier.CODEC)
    }
}
