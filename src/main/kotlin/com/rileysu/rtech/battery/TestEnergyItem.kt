package com.rileysu.rtech.battery

import com.rileysu.rtech.RTech
import net.minecraft.network.chat.Component
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.transfer.access.ItemAccess
import net.neoforged.neoforge.transfer.energy.ItemAccessEnergyHandler

/**
 * A minimal energy-storing item for the Battery charge-slot GameTests (ADR 0023): exposes
 * [net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM] backed by the `rtech:energy` data
 * component, so a Battery's charge slot can fill it and the test can read the stored FE back. Not a
 * real RTech item; stands in for the powered tools (ADR 0022) that will fill this role in play.
 */
class TestEnergyItem(properties: Item.Properties) : Item(properties) {

    override fun getName(stack: ItemStack): Component =
        Component.translatable("item.${RTech.MOD_ID}.test_energy")

    companion object {
        /** The per-stack energy buffer size in FE. */
        const val CAPACITY = 100_000

        /** An [ItemAccessEnergyHandler] over [access], storing FE in the `rtech:energy` component. */
        fun handler(access: ItemAccess): ItemAccessEnergyHandler =
            ItemAccessEnergyHandler(access, RTech.ENERGY.get(), CAPACITY)
    }
}