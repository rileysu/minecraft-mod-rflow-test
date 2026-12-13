package com.rileysu.rtech.data

import com.rileysu.rtech.RTech
import com.rileysu.rtech.RTechContent
import com.rileysu.rtech.machine.BatteryCraftUpRecipe
import com.rileysu.rtech.recipe.MachineRecipeKinds
import net.minecraft.data.recipes.SpecialRecipeBuilder
import com.rileysu.rtech.material.Form
import com.rileysu.rtech.material.Material
import com.rileysu.rtech.material.MaterialContent
import com.rileysu.rtech.material.Tier
import net.minecraft.advancements.Advancement
import net.minecraft.core.registries.Registries
import net.minecraft.data.recipes.RecipeCategory
import net.minecraft.data.recipes.RecipeProvider
import net.minecraft.resources.Identifier
import net.minecraft.tags.TagKey
import net.minecraft.world.item.Item
import net.minecraft.world.level.ItemLike
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Block
import net.minecraft.world.item.crafting.AbstractCookingRecipe
import net.minecraft.world.item.crafting.BlastingRecipe
import net.minecraft.world.item.crafting.CookingBookCategory
import net.minecraft.world.item.crafting.SmeltingRecipe
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder
import net.minecraft.world.item.crafting.Recipe
import net.minecraft.data.worldgen.BootstrapContext
import net.neoforged.neoforge.common.Tags
import net.neoforged.neoforge.common.crafting.DifferenceIngredient
import net.minecraft.world.item.crafting.Ingredient

/** Common tags RTech recipes take their items from, so another mod's copper or tin works too (ADR 0008). */
object RTechTags {
    val STEEL_INGOTS: TagKey<Item> = commonItemTag("ingots/steel")
    val COPPER_INGOTS: TagKey<Item> = Tags.Items.INGOTS_COPPER
    val IRON_NUGGETS: TagKey<Item> = Tags.Items.NUGGETS_IRON
    val BRICKS: TagKey<Item> = Tags.Items.BRICKS_NORMAL

    /** The `c:` tag of [material]'s [form], eg `c:ingots/tin`. */
    operator fun get(material: Material, form: Form): TagKey<Item> = commonItemTag(form.tagPath(material.id))

    private fun commonItemTag(path: String): TagKey<Item> =
        TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", path))
}

/** The block versions of the `c:` tags that name RTech's ores and storage blocks. */
object RTechBlockTagKeys {
    /** The `c:` block tag of [material]'s [form], eg `c:storage_blocks/tin`. */
    operator fun get(material: Material, form: Form): TagKey<Block> =
        TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", form.tagPath(material.id)))
}

/** The crafting recipes of the tier 1 machine base (ADR 0027), with `c:` tag inputs. */
class RTechRecipes(recipes: BootstrapContext<Recipe<*>>, advancements: BootstrapContext<Advancement>) :
    RecipeProvider(recipes, advancements) {

    override fun buildRecipes() {
        materialRecipes()
        bloomery()
        crusher()

        val casing = RTechContent.BRONZE_CASING.get()
        shaped(RecipeCategory.MISC, casing, CASINGS_PER_CRAFT)
            .define('#', BRONZE_INGOTS)
            .pattern("###")
            .pattern("# #")
            .pattern("###")
            .unlockedBy("has_bronze_ingot", has(BRONZE_INGOTS))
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
            .requires(TIN_INGOTS)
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
            .define('#', BRONZE_INGOTS)
            .pattern("# #")
            .pattern(" # ")
            .unlockedBy("has_bronze_ingot", has(BRONZE_INGOTS))
            .save(output)

        shapeless(RecipeCategory.REDSTONE, RTechContent.BATTERY.item.get())
            .requires(casing)
            .requires(tag(RTechTags.COPPER_INGOTS), INGOTS_PER_BATTERY)
            .requires(tag(TIN_INGOTS), INGOTS_PER_BATTERY)
            .unlockedBy("has_bronze_casing", has(casing))
            .save(output)

        SpecialRecipeBuilder.special { BatteryCraftUpRecipe() }
            .unlockedBy("has_battery", has(RTechContent.BATTERY.item.get()))
            .save(output, "${RTech.MOD_ID}:battery_craft_up")

        RTechContent.CABLES.forEach { cable ->
            val ingots = if (cable.tier == Tier.ONE) BRONZE_INGOTS else RTechTags.STEEL_INGOTS
            shaped(RecipeCategory.REDSTONE, cable.item.get(), CABLES_PER_CRAFT)
                .define('#', ingots)
                .pattern("###")
                .unlockedBy("has_${cable.tier.signature.id}_ingot", has(ingots))
                .save(output)
        }
    }

    /** What a material's forms cook and pack into: ores and raw items cook into the ingot, and each small form packs 9 to 1 into its big one. */
    private fun materialRecipes() {
        Material.entries.filter { it.hasContent }.forEach { material ->
            val id = material.id
            val forms = material.forms
            val ingot = if (Form.INGOT in forms) MaterialContent[material, Form.INGOT].item.get() else null
            if (ingot != null) {
                listOf(Form.RAW to "raw_$id", Form.ORE_OVERLAY to "${id}_ores").filter { (form, _) -> form in forms }.forEach { (form, name) ->
                    cook(::SmeltingRecipe, RTechTags[material, form], ingot, SMELTING_TICKS, "from_smelting_$name", "${id}_ingot")
                    cook(::BlastingRecipe, RTechTags[material, form], ingot, BLASTING_TICKS, "from_blasting_$name", "${id}_ingot")
                }
                if (Form.NUGGET in forms) pack(MaterialContent[material, Form.NUGGET].item.get(), ingot, "${id}_ingot_from_nuggets", "${id}_nugget_from_ingot")
                if (Form.STORAGE_BLOCK in forms) pack(ingot, MaterialContent[material, Form.STORAGE_BLOCK].block.asItem(), "${id}_block", "${id}_ingot_from_block")
            }
            if (Form.RAW in forms && Form.RAW_BLOCK in forms) {
                pack(MaterialContent[material, Form.RAW].item.get(), MaterialContent[material, Form.RAW_BLOCK].block.asItem(), "raw_${id}_block", "raw_${id}_from_block")
            }
        }
    }

    /** The Bloomery is crafted from 4 Bricks and 4 Copper Ingots around a Furnace, and it makes Bronze (ADR 0027). */
    private fun bloomery() {
        shaped(RecipeCategory.REDSTONE, RTechContent.BLOOMERY.item.get())
            .define('B', RTechTags.BRICKS)
            .define('C', RTechTags.COPPER_INGOTS)
            .define('F', Tags.Items.PLAYER_WORKSTATIONS_FURNACES)
            .pattern("BCB")
            .pattern("CFC")
            .pattern("BCB")
            .unlockedBy("has_copper_ingot", has(RTechTags.COPPER_INGOTS))
            .save(output)

        MachineRecipeBuilder(MachineRecipeKinds.BLOOMING, Tier.ONE, BLOOMING_TICKS)
            .requires(tag(RTechTags.COPPER_INGOTS), COPPER_PER_BRONZE)
            .requires(tag(TIN_INGOTS))
            .requires(tag(RTechTags.IRON_NUGGETS))
            .produces(BRONZE_INGOT, BRONZE_PER_BLOOMING)
            .save(output, "bronze_ingot_from_blooming")
    }

    /** What the Crusher makes of one metal: the dust it gives, its byproduct, and the ingot the dust smelts into. */
    private class Metal(
        val raw: TagKey<Item>,
        val rawBlock: TagKey<Item>,
        val ore: Ingredient,
        val dustTag: TagKey<Item>,
        val dust: ItemLike,
        val ingot: ItemLike,
    )

    /** The Crusher is crafted from a Bronze Casing, 2 Flint and 1 Iron Ingot, and crushes ore into dust (ADR 0017). */
    private fun crusher() {
        shapeless(RecipeCategory.REDSTONE, RTechContent.CRUSHER.item.get())
            .requires(RTechContent.BRONZE_CASING.get())
            .requires(Items.FLINT, FLINT_PER_CRUSHER)
            .requires(tag(Tags.Items.INGOTS_IRON))
            .unlockedBy("has_bronze_casing", has(RTechContent.BRONZE_CASING.get()))
            .save(output)

        val iron = Metal(Tags.Items.RAW_MATERIALS_IRON, Tags.Items.STORAGE_BLOCKS_RAW_IRON, tag(Tags.Items.ORES_IRON), RTechTags[Material.IRON, Form.DUST], MaterialContent[Material.IRON, Form.DUST].item.get(), Items.IRON_INGOT)
        val copper = Metal(Tags.Items.RAW_MATERIALS_COPPER, Tags.Items.STORAGE_BLOCKS_RAW_COPPER, tag(Tags.Items.ORES_COPPER), RTechTags[Material.COPPER, Form.DUST], MaterialContent[Material.COPPER, Form.DUST].item.get(), Items.COPPER_INGOT)
        // Nether gold ore drops about 0.44 ingots of nuggets, so 2.25 dust from it would be about 5 times its worth.
        val goldOre = DifferenceIngredient.of(tag(Tags.Items.ORES_GOLD), Ingredient.of(Items.NETHER_GOLD_ORE))
        val gold = Metal(Tags.Items.RAW_MATERIALS_GOLD, Tags.Items.STORAGE_BLOCKS_RAW_GOLD, goldOre, RTechTags[Material.GOLD, Form.DUST], MaterialContent[Material.GOLD, Form.DUST].item.get(), Items.GOLD_INGOT)
        val tin = Metal(RTechTags[Material.TIN, Form.RAW], RTechTags[Material.TIN, Form.RAW_BLOCK], tag(RTechTags[Material.TIN, Form.ORE_OVERLAY]), RTechTags[Material.TIN, Form.DUST], MaterialContent[Material.TIN, Form.DUST].item.get(), MaterialContent[Material.TIN, Form.INGOT].item.get())

        // Each metal's byproduct is another metal's dust (#29).
        mapOf(iron to tin, copper to gold, gold to copper, tin to iron).forEach { (metal, byproduct) ->
            val name = getItemName(metal.dust).removeSuffix("_dust")
            val oreAmount = if (metal === copper) COPPER_ORE_DUST else ORE_DUST
            crush(tag(metal.raw), metal.dust, byproduct.dust, RAW_DUST, "${name}_dust_from_raw")
            crush(tag(metal.rawBlock), metal.dust, byproduct.dust, RAW_BLOCK_DUST, "${name}_dust_from_raw_block")
            crush(metal.ore, metal.dust, byproduct.dust, oreAmount, "${name}_dust_from_ore")
            cook(::SmeltingRecipe, metal.dustTag, metal.ingot, SMELTING_TICKS, "from_smelting_dust", "${name}_ingot", IRON_XP)
            cook(::BlastingRecipe, metal.dustTag, metal.ingot, BLASTING_TICKS, "from_blasting_dust", "${name}_ingot", IRON_XP)
        }
    }

    /** One crushing recipe of [input] into [amount] of [dust] with a [BYPRODUCT_CHANCE] chance of one [byproduct]. */
    private fun crush(input: Ingredient, dust: ItemLike, byproduct: ItemLike, amount: Double, name: String) {
        MachineRecipeBuilder(MachineRecipeKinds.CRUSHING, Tier.ONE, CRUSHING_TICKS)
            .requires(input)
            .produces(dust, amount)
            .produces(byproduct, BYPRODUCT_CHANCE)
            .save(output, name)
    }

    /** The 9 [small] to 1 [big] recipe named [packing] and its 1 to 9 reverse named [unpacking]. */
    private fun pack(small: ItemLike, big: ItemLike, packing: String, unpacking: String) =
        nineBlockStorageRecipes(
            RecipeCategory.MISC, small, RecipeCategory.MISC, big,
            "${RTech.MOD_ID}:$packing", null, "${RTech.MOD_ID}:$unpacking", null,
        )

    /** One cooking recipe from every item in [input] into [result]. */
    private fun <T : AbstractCookingRecipe> cook(
        factory: AbstractCookingRecipe.Factory<T>,
        input: TagKey<Item>,
        result: ItemLike,
        ticks: Int,
        name: String,
        group: String,
        xp: Float = TIN_XP,
    ) {
        SimpleCookingRecipeBuilder.generic(tag(input), RecipeCategory.MISC, CookingBookCategory.MISC, result, xp, ticks, factory)
            .group(group)
            .unlockedBy("has_${input.location().path.replace('/', '_')}", has(input))
            .save(output, "${RTech.MOD_ID}:${getItemName(result)}_$name")
    }

    private companion object {
        val BRONZE_INGOTS: TagKey<Item> = RTechTags[Material.BRONZE, Form.INGOT]
        val TIN_INGOTS: TagKey<Item> = RTechTags[Material.TIN, Form.INGOT]
        val BRONZE_INGOT: Item get() = MaterialContent[Material.BRONZE, Form.INGOT].item.get()
        const val BLOOMING_TICKS = 400
        const val COPPER_PER_BRONZE = 3
        const val BRONZE_PER_BLOOMING = 4.0
        const val TIN_XP = 0.7f
        const val IRON_XP = 0.7f
        const val CRUSHING_TICKS = 200
        const val RAW_DUST = 1.5
        const val RAW_BLOCK_DUST = 13.5
        const val ORE_DUST = 2.25
        const val COPPER_ORE_DUST = 7.875
        const val BYPRODUCT_CHANCE = 0.1
        const val FLINT_PER_CRUSHER = 2
        const val SMELTING_TICKS = 200
        const val BLASTING_TICKS = 100
        const val CABLES_PER_CRAFT = 6
        const val CASINGS_PER_CRAFT = 2
        const val COPPER_INGOTS_PER_MACHINE = 2
        const val STEEL_INGOTS_PER_KIT = 4
        const val INGOTS_PER_BATTERY = 4
    }
}
