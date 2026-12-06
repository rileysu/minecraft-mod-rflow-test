package com.rileysu.rtech.battery

import com.rileysu.rtech.RTech
import com.rileysu.rtech.material.Tier
import com.mojang.serialization.MapCodec
import net.minecraft.core.component.DataComponentPatch
import net.minecraft.network.codec.StreamCodec
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.CraftingRecipe
import net.minecraft.world.item.crafting.PlacementInfo
import net.minecraft.world.item.crafting.RecipeSerializer
import net.minecraft.world.item.crafting.ShapelessRecipe

/**
 * The Steel Battery craft-up recipe (ADR 0011, Battery): a shapeless recipe from a Bronze Battery
 * + 4 Steel Ingots + 4 Redstone Dust that **keeps the Bronze Battery's stored energy**. The input
 * Bronze Battery's `rtech:energy` component is copied onto the output Steel Battery, so charging a
 * Bronze Battery then crafting it up carries the charge across. The output is always the Steel
 * Battery (tier 2).
 *
 * Wraps a standard [ShapelessRecipe] (decoded from the same JSON shape) and overrides `assemble`
 * to copy the energy; composition avoids the private fields of `ShapelessRecipe`.
 */
class BatteryUpgradeRecipe private constructor(val base: ShapelessRecipe) : CraftingRecipe by base {

    override fun assemble(input: CraftingInput): ItemStack {
        val result = base.assemble(input)
        val source = input.items().firstOrNull { it.`is`(RTech.BRONZE_BATTERY_ITEM.get()) } ?: return result
        val energy = source.getOrDefault(RTech.ENERGY.get(), 0)
        result.applyComponents(
            DataComponentPatch.builder()
                .set(RTech.ENERGY.get(), energy)
                .set(RTech.TIER.get(), Tier.TWO)
                .build(),
        )
        return result
    }

    override fun getSerializer(): RecipeSerializer<out CraftingRecipe> =
        RTech.BATTERY_UPGRADE_SERIALIZER.get()

    companion object {
        /** Decodes the same JSON shape as `minecraft:crafting_shapeless` and wraps it. */
        val CODEC: MapCodec<BatteryUpgradeRecipe> = MapCodec.of(
            ShapelessRecipe.MAP_CODEC.comap { it.base },
            ShapelessRecipe.MAP_CODEC.map { BatteryUpgradeRecipe(it) },
        )

        /** Streams the same shape as `minecraft:crafting_shapeless` and wraps it. */
        val STREAM_CODEC: StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, BatteryUpgradeRecipe> =
            ShapelessRecipe.STREAM_CODEC.map({ BatteryUpgradeRecipe(it) }, { it.base })
    }
}