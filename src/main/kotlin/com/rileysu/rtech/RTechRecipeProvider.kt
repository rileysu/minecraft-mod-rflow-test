package com.rileysu.rtech

import com.mojang.serialization.Codec
import java.util.Set
import java.util.concurrent.CompletableFuture
import net.minecraft.advancements.Advancement
import net.minecraft.core.HolderLookup
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.MultiRegistryBootstrap
import net.minecraft.core.registries.Registries
import net.minecraft.data.CachedOutput
import net.minecraft.data.DataProvider
import net.minecraft.data.PackOutput
import net.minecraft.data.recipes.RecipeCategory
import net.minecraft.data.recipes.RecipeOutput
import net.minecraft.data.recipes.RecipeProvider
import net.minecraft.data.recipes.ShapedRecipeBuilder
import net.minecraft.data.recipes.ShapelessRecipeBuilder
import net.minecraft.data.worldgen.BootstrapContext
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.tags.TagKey
import net.minecraft.world.item.Item
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.item.crafting.Recipe
import net.minecraft.world.level.ItemLike
import net.neoforged.neoforge.common.Tags

/**
 * Datagen recipes (ADR 0005, ADR 0027, ADR 0008): shaped/shapeless crafting with `c:` tag inputs.
 * Bronze Casing ×2 from 8 Bronze Ingots in a ring; Combustion Generator from Bronze Casing +
 * Furnace + 2 Copper Ingots; Electric Furnace from Bronze Casing + Furnace + 2 Copper Ingots +
 * 1 Tin Ingot. Output committed to `src/generated/resources/data/rtech/recipe`.
 */
class RTechRecipeProvider private constructor(
    recipes: BootstrapContext<Recipe<*>>,
    advancements: BootstrapContext<Advancement>,
) : RecipeProvider(recipes, advancements) {

    override fun buildRecipes() {
        // Bronze Casing ×2: 8 Bronze Ingots in a ring
        shaped(RecipeCategory.MISC, RTech.BRONZE_CASING.get(), 2)
            .define('B', BRONZE_INGOT)
            .pattern("BBB")
            .pattern("B B")
            .pattern("BBB")
            .unlockedBy("has_bronze_ingot", has(BRONZE_INGOT))
            .save(output, key("bronze_casing"))

        // Combustion Generator: Bronze Casing + Furnace + 2 Copper Ingots (c: tag inputs)
        shapeless(RecipeCategory.REDSTONE, RTech.COMBUSTION_GENERATOR_ITEM.get(), 1)
            .requires(RTech.BRONZE_CASING.get())
            .requires(Items.FURNACE)
            .requires(tag(COPPER_INGOT), 2)
            .unlockedBy("has_bronze_casing", has(RTech.BRONZE_CASING.get()))
            .save(output, key(com.rileysu.rtech.machine.Machine.COMBUSTION_GENERATOR.id))

        // Electric Furnace: Bronze Casing + Furnace + 2 Copper Ingots + 1 Tin Ingot (c: tag inputs)
        shapeless(RecipeCategory.REDSTONE, RTech.ELECTRIC_FURNACE_ITEM.get(), 1)
            .requires(RTech.BRONZE_CASING.get())
            .requires(Items.FURNACE)
            .requires(tag(COPPER_INGOT), 2)
            .requires(tag(TIN_INGOT), 1)
            .unlockedBy("has_bronze_casing", has(RTech.BRONZE_CASING.get()))
            .save(output, key(com.rileysu.rtech.machine.Machine.ELECTRIC_FURNACE.id))

        // Steel Casing ×2: 8 Steel Ingots in a ring (ADR 0027, tier 2)
        shaped(RecipeCategory.MISC, RTech.STEEL_CASING.get(), 2)
            .define('S', STEEL_INGOT)
            .pattern("SSS")
            .pattern("S S")
            .pattern("SSS")
            .unlockedBy("has_steel_ingot", has(STEEL_INGOT))
            .save(output, key("steel_casing"))

        // Steel Upgrade Kit: Steel Casing + 4 Steel Ingots (ADR 0014, Upgrade Kit; ADR 0027, tier 2)
        shapeless(RecipeCategory.MISC, RTech.STEEL_UPGRADE_KIT.get(), 1)
            .requires(RTech.STEEL_CASING.get())
            .requires(tag(STEEL_INGOT), 4)
            .unlockedBy("has_steel_casing", has(RTech.STEEL_CASING.get()))
            .save(output, key("steel_upgrade_kit"))

        // Bronze Cable ×6: 3 Bronze Ingots in a row (ADR 0028)
        shaped(RecipeCategory.REDSTONE, RTech.BRONZE_CABLE_ITEM.get(), 6)
            .define('B', BRONZE_INGOT)
            .pattern("BBB")
            .unlockedBy("has_bronze_ingot", has(BRONZE_INGOT))
            .save(output, key(com.rileysu.rtech.cable.CableTier.BRONZE.id))

        // Steel Cable ×6: 3 Steel Ingots in a row (ADR 0028)
        shaped(RecipeCategory.REDSTONE, RTech.STEEL_CABLE_ITEM.get(), 6)
            .define('S', STEEL_INGOT)
            .pattern("SSS")
            .unlockedBy("has_steel_ingot", has(STEEL_INGOT))
            .save(output, key(com.rileysu.rtech.cable.CableTier.STEEL.id))

        // Wrench: 3 Bronze Ingots in a Y (spec #48, ADR 0027)
        shaped(RecipeCategory.TOOLS, RTech.WRENCH.get(), 1)
            .define('B', BRONZE_INGOT)
            .pattern("B ")
            .pattern("BB")
            .pattern("B ")
            .unlockedBy("has_bronze_ingot", has(BRONZE_INGOT))
            .save(output, key("wrench"))

        // Bronze Battery: Bronze Casing + 4 Copper Ingots + 4 Tin Ingots (ADR 0011, Battery)
        shapeless(RecipeCategory.REDSTONE, RTech.BRONZE_BATTERY_ITEM.get(), 1)
            .requires(RTech.BRONZE_CASING.get())
            .requires(tag(COPPER_INGOT), 4)
            .requires(tag(TIN_INGOT), 4)
            .unlockedBy("has_bronze_casing", has(RTech.BRONZE_CASING.get()))
            .save(output, key("bronze_battery"))

        // Steel Battery (Bronze Battery + 4 Steel Ingots + 4 Redstone Dust, keeping energy) uses the
        // custom `rtech:battery_upgrade` serializer; its JSON is written by RTechModelProvider.
    }

    private fun key(id: String): ResourceKey<Recipe<*>> =
        ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath(RTech.MOD_ID, id))

    companion object {
        /** `c:ingots/bronze`. */
        val BRONZE_INGOT: TagKey<Item> = TagKey.create(Registries.ITEM, Identifier.parse("c:ingots/bronze"))

        /** `c:ingots/copper`. */
        val COPPER_INGOT: TagKey<Item> = Tags.Items.INGOTS_COPPER

        /** `c:ingots/tin`. */
        val TIN_INGOT: TagKey<Item> = TagKey.create(Registries.ITEM, Identifier.parse("c:ingots/tin"))

        /** `c:ingots/steel`. */
        val STEEL_INGOT: TagKey<Item> = TagKey.create(Registries.ITEM, Identifier.parse("c:ingots/steel"))

        /** Registers recipes + unlock advancements in the reloadable layer (ADR 0005). */
        fun create(): MultiRegistryBootstrap = object : MultiRegistryBootstrap {
            override fun requestedRegistries(): MutableSet<ResourceKey<out Registry<*>>> =
                java.util.Set.of(Registries.RECIPE, Registries.ADVANCEMENT)

            override fun run(registries: MultiRegistryBootstrap.BootstrapGetter) {
                RTechRecipeProvider(
                    registries.get(Registries.RECIPE),
                    registries.get(Registries.ADVANCEMENT),
                ).buildRecipesPublic()
            }
        }
    }

    /** Public entry so [create] can drive [buildRecipes]; constructor stays private. */
    fun buildRecipesPublic() = buildRecipes()
}
