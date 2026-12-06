package com.rileysu.rtech.battery

import com.rileysu.rtech.RTech
import com.rileysu.rtech.material.Tier
import net.minecraft.network.chat.Component
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.Block

/**
 * A Battery's item: carries `rtech:tier` + `rtech:energy`, names as `"<signature material>
 * Battery"` (eg `Bronze Battery`, `Steel Battery`), and restores `tier` + stored energy from data
 * components on placement (ADR 0011, Battery; ADR 0014). The energy component is what keeps a
 * broken Battery's charge, and what the craft-up recipe copies to the next tier's Battery.
 */
class BatteryBlockItem(
    block: Block,
    properties: Item.Properties,
    val tier: Tier,
) : BlockItem(block, properties) {

    /** Name key `block.rtech.<id>.tier.<tier>`, eg `Bronze Battery`; per tier. */
    override fun getName(itemStack: ItemStack): Component {
        val itemTier = itemStack.get(RTech.TIER) ?: tier
        return Component.translatable("block.${RTech.MOD_ID}.battery.tier.${itemTier.key}")
    }

    companion object {
        /** Fresh Battery item at [tier]; `rtech:tier` component set. */
        fun of(batteryItem: Item, tier: Tier): ItemStack =
            ItemStack(batteryItem).also { it.set(RTech.TIER, tier) }
    }
}