package com.rileysu.rtech.data

import com.rileysu.rtech.RTech
import com.rileysu.rtech.RTechContent
import com.rileysu.rtech.machine.BatteryCraftUpRecipe
import net.minecraft.data.recipes.SpecialRecipeBuilder
import com.rileysu.rtech.material.Tier
import net.minecraft.advancements.Advancement
import net.minecraft.core.registries.Registries
import net.minecraft.data.recipes.RecipeCategory
import net.minecraft.data.recipes.RecipeProvider
import net.minecraft.resources.Identifier
import net.minecraft.tags.TagKey
import net.minecraft.world.item.Item
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.Recipe
import net.minecraft.data.worldgen.BootstrapContext
import net.neoforged.neoforge.common.Tags

/** Common tags RTech recipes take their ingots from, so another mod's copper or tin works too (ADR 0008). */
object RTechTags {
    val BRONZE_INGOTS: TagKey<Item> = commonItemTag("ingots/bronze")
    val STEEL_INGOTS: TagKey<Item> = commonItemTag("ingots/steel")
    val COPPER_INGOTS: TagKey<Item> = Tags.Items.INGOTS_COPPER
    val TIN_INGOTS: TagKey<Item> = commonItemTag("ingots/tin")

    private fun commonItemTag(path: String): TagKey<Item> =
        TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", path))
}

/** The crafting recipes of the tier 1 machine base (ADR 0027), with `c:` tag inputs. */
class RTechRecipes(recipes: BootstrapContext<Recipe<*>>, advancements: BootstrapContext<Advancement>) :
    RecipeProvider(recipes, advancements) {

    override fun buildRecipes() {
        val casing = RTechContent.BRONZE_CASING.get()
        shaped(RecipeCategory.MISC, casing, CASINGS_PER_CRAFT)
            .define('#', RTechTags.BRONZE_INGOTS)
            .pattern("###")
            .pattern("# #")
            .pattern("###")
            .unlockedBy("has_bronze_ingot", has(RTechTags.BRONZE_INGOTS))
            .save(output)

        shapeless(RecipeCategory.REDSTONE, RTechContent.COMBUSTION_GENERATOR.item.get())
            .requires(casing)
            .requires(Items.FURNACE)
            .requires(tag(RTechTags.COPPER_INGOTS), COPPER_INGOTS_PER_MACHINE)
            .unlockedBy("has_bronze_casing", has(casing))
            .save(output)

        shapeless(RecipeCategory.REDSTONE, RTechContent.ELECTRIC_FURNACE.item.get())
            .requires(casing)
            .requires(Items.FURNACE)
            .requires(tag(RTechTags.COPPER_INGOTS), COPPER_INGOTS_PER_MACHINE)
            .requires(RTechTags.TIN_INGOTS)
            .unlockedBy("has_bronze_casing", has(casing))
            .save(output)

        val steelCasing = RTechContent.STEEL_CASING.get()
        shaped(RecipeCategory.MISC, steelCasing, CASINGS_PER_CRAFT)
            .define('#', RTechTags.STEEL_INGOTS)
            .pattern("###")
            .pattern("# #")
            .pattern("###")
            .unlockedBy("has_steel_ingot", has(RTechTags.STEEL_INGOTS))
            .save(output)

        shapeless(RecipeCategory.MISC, RTechContent.STEEL_UPGRADE_KIT.get())
            .requires(steelCasing)
            .requires(tag(RTechTags.STEEL_INGOTS), STEEL_INGOTS_PER_KIT)
            .unlockedBy("has_steel_casing", has(steelCasing))
            .save(output)

        shaped(RecipeCategory.TOOLS, RTechContent.WRENCH.get())
            .define('#', RTechTags.BRONZE_INGOTS)
            .pattern("# #")
            .pattern(" # ")
            .pattern(" # ")
            .unlockedBy("has_bronze_ingot", has(RTechTags.BRONZE_INGOTS))
            .save(output)

        shapeless(RecipeCategory.REDSTONE, RTechContent.BATTERY.item.get())
            .requires(casing)
            .requires(tag(RTechTags.COPPER_INGOTS), INGOTS_PER_BATTERY)
            .requires(tag(RTechTags.TIN_INGOTS), INGOTS_PER_BATTERY)
            .unlockedBy("has_bronze_casing", has(casing))
            .save(output)

        SpecialRecipeBuilder.special { BatteryCraftUpRecipe() }
            .unlockedBy("has_battery", has(RTechContent.BATTERY.item.get()))
            .save(output, "${RTech.MOD_ID}:battery_craft_up")

        RTechContent.CABLES.forEach { cable ->
            val ingots = if (cable.tier == Tier.ONE) RTechTags.BRONZE_INGOTS else RTechTags.STEEL_INGOTS
            shaped(RecipeCategory.REDSTONE, cable.item.get(), CABLES_PER_CRAFT)
                .define('#', ingots)
                .pattern("###")
                .unlockedBy("has_${cable.tier.signature.id}_ingot", has(ingots))
                .save(output)
        }
    }

    private companion object {
        const val CABLES_PER_CRAFT = 6
        const val CASINGS_PER_CRAFT = 2
        const val COPPER_INGOTS_PER_MACHINE = 2
        const val STEEL_INGOTS_PER_KIT = 4
        const val INGOTS_PER_BATTERY = 4
    }
}
