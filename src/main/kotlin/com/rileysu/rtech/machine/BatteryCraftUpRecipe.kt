package com.rileysu.rtech.machine

import com.mojang.serialization.MapCodec
import com.rileysu.rtech.RTechComponents
import com.rileysu.rtech.RTechContent
import com.rileysu.rtech.data.RTechTags
import com.rileysu.rtech.material.Tier
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.CustomRecipe
import net.minecraft.world.item.crafting.RecipeSerializer
import net.minecraft.world.level.Level

/**
 * Crafts a Steel Battery from a Bronze Battery + 4 Steel Ingots + 4 Redstone Dust and keeps the Bronze Battery's
 * stored energy, which a plain shapeless recipe would lose (ADR 0011). It has nothing to configure, so it is one
 * object and its serializer is a unit of it: `StreamCodec.unit` encodes only that exact instance.
 */
object BatteryCraftUpRecipe : CustomRecipe() {
    private const val STEEL_INGOTS = 4
    private const val REDSTONE = 4
    private const val INGREDIENTS = 1 + STEEL_INGOTS + REDSTONE

    val SERIALIZER: RecipeSerializer<BatteryCraftUpRecipe> = RecipeSerializer(
        MapCodec.unit(BatteryCraftUpRecipe),
        StreamCodec.unit<RegistryFriendlyByteBuf, BatteryCraftUpRecipe>(BatteryCraftUpRecipe),
    )

    override fun matches(input: CraftingInput, level: Level): Boolean {
        val items = input.items().filterNot(ItemStack::isEmpty)
        return items.size == INGREDIENTS &&
            items.count { it.isBatteryAt(Tier.ONE) } == 1 &&
            items.count { it.`is`(RTechTags.STEEL_INGOTS) } == STEEL_INGOTS &&
            items.count { it.`is`(Items.REDSTONE) } == REDSTONE
    }

    override fun assemble(input: CraftingInput): ItemStack {
        val bronze = input.items().first { it.isBatteryAt(Tier.ONE) }
        return ItemStack(RTechContent.BATTERY.item.get()).also { steel ->
            steel.set(RTechComponents.TIER.get(), Tier.TWO)
            bronze.get(RTechComponents.ENERGY.get())?.let { steel.set(RTechComponents.ENERGY.get(), it) }
        }
    }

    override fun getSerializer(): RecipeSerializer<BatteryCraftUpRecipe> = SERIALIZER

    private fun ItemStack.isBatteryAt(tier: Tier): Boolean =
        `is`(RTechContent.BATTERY.item.get()) && getOrDefault(RTechComponents.TIER.get(), Machine.BATTERY.tiers.start) == tier
}
