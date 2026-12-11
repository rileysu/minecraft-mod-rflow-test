package com.rileysu.rtech.data

import com.rileysu.rtech.RTechContent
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
    val COPPER_INGOTS: TagKey<Item> = Tags.Items.INGOTS_COPPER
    val STEEL_INGOTS: TagKey<Item> = commonItemTag("ingots/steel")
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
    }
}
