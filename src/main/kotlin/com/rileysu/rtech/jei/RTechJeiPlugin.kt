package com.rileysu.rtech.jei

import com.rileysu.rtech.RTech
import com.rileysu.rtech.RTechComponents
import com.rileysu.rtech.RTechContent
import com.rileysu.rtech.RegisteredMachine
import com.rileysu.rtech.material.Tier
import com.rileysu.rtech.recipe.MachineRecipe
import com.rileysu.rtech.recipe.MachineRecipeKind
import com.rileysu.rtech.recipe.MachineRecipeKinds
import com.rileysu.rtech.recipe.MachineRecipes
import mezz.jei.api.IModPlugin
import mezz.jei.api.JeiPlugin
import mezz.jei.api.constants.RecipeTypes
import mezz.jei.api.recipe.types.IRecipeType
import mezz.jei.api.registration.IRecipeCatalystRegistration
import mezz.jei.api.registration.IRecipeCategoryRegistration
import mezz.jei.api.registration.IRecipeRegistration
import net.minecraft.client.Minecraft
import net.minecraft.resources.Identifier
import net.minecraft.world.item.ItemStack

/** The labels of a [MachineRecipe], from the same amounts, tier and ticks the machine runs it with. */
fun MachineRecipe.labels(): RecipeDisplay = RecipeDisplay.of(outputs.map { it.amount }, minTier, ticks)

/** The JEI recipe type of [this] kind, one category each. */
fun MachineRecipeKind.jeiType(): IRecipeType<MachineRecipe> = IRecipeType.create(id, MachineRecipe::class.java)

/**
 * RTech's JEI plugin (ADR 0029). JEI finds it by annotation, so it loads only when JEI is installed, and it draws
 * the recipes the server synced. It adds a category per machine recipe kind and sets the crafting stations.
 */
@JeiPlugin
class RTechJeiPlugin : IModPlugin {

    override fun getPluginUid(): Identifier = Identifier.fromNamespaceAndPath(RTech.MOD_ID, "jei")

    override fun registerCategories(registration: IRecipeCategoryRegistration) {
        val guiHelper = registration.jeiHelpers.guiHelper
        registration.addRecipeCategories(
            MachineRecipeCategory(MachineRecipeKinds.BLOOMING, "Blooming", RTechContent.BLOOMERY, guiHelper),
            MachineRecipeCategory(MachineRecipeKinds.CRUSHING, "Crushing", RTechContent.CRUSHER, guiHelper),
        )
    }

    override fun registerRecipes(registration: IRecipeRegistration) {
        val level = Minecraft.getInstance().level ?: return
        MachineRecipeKinds.ALL.forEach { kind -> registration.addRecipes(kind.jeiType(), MachineRecipes.of(level, kind)) }
    }

    override fun registerRecipeCatalysts(registration: IRecipeCatalystRegistration) {
        registration.addCraftingStation(MachineRecipeKinds.BLOOMING.jeiType(), *stacks(RTechContent.BLOOMERY))
        registration.addCraftingStation(MachineRecipeKinds.CRUSHING.jeiType(), *stacks(RTechContent.CRUSHER))
        registration.addCraftingStation(RecipeTypes.SMELTING, *stacks(RTechContent.ELECTRIC_FURNACE))
        registration.addCraftingStation(RecipeTypes.SMELTING_FUEL, *stacks(RTechContent.COMBUSTION_GENERATOR))
    }

    /** One stack of [machine] per tier it exists at. */
    private fun stacks(machine: RegisteredMachine<*>): Array<ItemStack> = Tier.entries
        .filter { it in machine.machine.tiers }
        .map { tier -> ItemStack(machine.item.get()).also { it.set(RTechComponents.TIER.get(), tier) } }
        .toTypedArray()
}
