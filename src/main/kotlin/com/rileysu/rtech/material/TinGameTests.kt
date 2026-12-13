package com.rileysu.rtech.material

import com.google.gson.JsonObject
import com.mojang.serialization.JsonOps
import com.rileysu.rtech.RTech
import com.rileysu.rtech.RTechContent
import com.rileysu.rtech.RTechGameTest
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.tags.BiomeTags
import net.minecraft.tags.BlockTags
import net.minecraft.tags.TagKey
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.item.crafting.SingleRecipeInput
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.ItemLike
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.levelgen.GenerationStep
import net.minecraft.world.level.levelgen.feature.AbstractOreFeature
import net.minecraft.world.level.levelgen.placement.CountPlacement
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement
import net.minecraft.world.level.levelgen.placement.PlacedFeature
import net.minecraft.util.valueproviders.ConstantInt
import net.neoforged.neoforge.common.world.BiomeModifiers
import net.neoforged.neoforge.registries.NeoForgeRegistries

/** In-world GameTests for tin: its ores, their drops, smelting, storage recipes, tags and worldgen. */
object TinGameTests {
    private val POS = BlockPos(0, 0, 0)
    private const val FORTUNE_ROLLS = 200
    private const val FORTUNE_THREE = 3

    private val TIN_ORES: List<Block> get() = listOf(MaterialContent[Material.TIN, Form.ORE_OVERLAY].blocks[0].get(), MaterialContent[Material.TIN, Form.ORE_OVERLAY].blocks[1].get())

    val ALL: List<RTechGameTest> = listOf(
        RTechGameTest("tin_ores_need_a_stone_pickaxe", 20) { helper ->
            TIN_ORES.forEach { ore ->
                val state = ore.defaultBlockState()
                helper.assertTrue(state.`is`(BlockTags.MINEABLE_WITH_PICKAXE), "${ore.descriptionId} is mined with a pickaxe")
                helper.assertTrue(!ItemStack(Items.WOODEN_PICKAXE).isCorrectToolForDrops(state), "${ore.descriptionId} drops nothing for wood")
                helper.assertTrue(ItemStack(Items.STONE_PICKAXE).isCorrectToolForDrops(state), "${ore.descriptionId} drops for stone")
            }
            helper.succeed()
        },

        RTechGameTest("tin_ores_are_as_hard_as_the_iron_ores", 20) { helper ->
            fun hardness(block: Block) = block.defaultBlockState().getDestroySpeed(helper.getLevel(), helper.absolutePos(POS))
            helper.assertValueEqual(hardness(MaterialContent[Material.TIN, Form.ORE_OVERLAY].blocks[0].get()), hardness(Blocks.IRON_ORE), "tin ore hardness")
            helper.assertValueEqual(hardness(MaterialContent[Material.TIN, Form.ORE_OVERLAY].blocks[1].get()), hardness(Blocks.DEEPSLATE_IRON_ORE), "deepslate tin ore hardness")
            helper.succeed()
        },

        RTechGameTest("tin_ores_drop_1_raw_tin_without_fortune", 20) { helper ->
            TIN_ORES.forEach { ore ->
                helper.assertValueEqual(helper.drops(ore, ItemStack(Items.STONE_PICKAXE)), listOf(MaterialContent[Material.TIN, Form.RAW].item.get() to 1), ore.descriptionId)
            }
            helper.succeed()
        },

        RTechGameTest("tin_ores_drop_1_to_4_raw_tin_with_fortune_3_like_iron", 40) { helper ->
            val pickaxe = ItemStack(Items.STONE_PICKAXE).apply {
                enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE), FORTUNE_THREE)
            }
            TIN_ORES.forEach { ore ->
                val counts = (1..FORTUNE_ROLLS).map { helper.drops(ore, pickaxe).single().also { (item, _) -> helper.assertValueEqual(item, MaterialContent[Material.TIN, Form.RAW].item.get(), "drop") }.second }
                helper.assertTrue(counts.all { it in 1..4 }, "${ore.descriptionId} drops between 1 and 4, got ${counts.toSet()}")
                helper.assertTrue(counts.any { it > 1 }, "${ore.descriptionId} drops more than 1 at least once in $FORTUNE_ROLLS rolls")
            }
            helper.succeed()
        },

        RTechGameTest("raw_tin_and_both_ores_smelt_and_blast_into_a_tin_ingot", 20) { helper ->
            val smeltables = listOf<ItemLike>(MaterialContent[Material.TIN, Form.RAW].item.get(), MaterialContent[Material.TIN, Form.ORE_OVERLAY].blocks[0].get(), MaterialContent[Material.TIN, Form.ORE_OVERLAY].blocks[1].get())
            listOf(RecipeType.SMELTING, RecipeType.BLASTING).forEach { type ->
                smeltables.forEach { input ->
                    val recipe = helper.getLevel().recipeAccess().getRecipeFor(type, SingleRecipeInput(ItemStack(input)), helper.getLevel())
                    helper.assertTrue(recipe.isPresent, "$type has a recipe for ${input.asItem()}")
                    val result = recipe.get().value().assemble(SingleRecipeInput(ItemStack(input)))
                    helper.assertTrue(ItemStack.isSameItemSameComponents(result, ItemStack(MaterialContent[Material.TIN, Form.INGOT].item.get())) && result.count == 1, "$type of ${input.asItem()} gives 1 tin ingot, got $result")
                }
            }
            helper.succeed()
        },

        RTechGameTest("tin_packs_and_unpacks_9_to_1", 20) { helper ->
            listOf(
                Triple(MaterialContent[Material.TIN, Form.NUGGET].item.get(), MaterialContent[Material.TIN, Form.INGOT].item.get(), "nuggets to an ingot"),
                Triple(MaterialContent[Material.TIN, Form.INGOT].item.get(), MaterialContent[Material.TIN, Form.STORAGE_BLOCK].block.asItem(), "ingots to a block"),
                Triple(MaterialContent[Material.TIN, Form.RAW].item.get(), MaterialContent[Material.TIN, Form.RAW_BLOCK].block.asItem(), "raw tin to a block"),
            ).forEach { (small, big, what) ->
                val pack = helper.craft(List(9) { ItemStack(small) })
                helper.assertTrue(pack.`is`(big) && pack.count == 1, "9 $what, got $pack")
                val unpack = helper.craft(listOf(ItemStack(big)))
                helper.assertTrue(unpack.`is`(small) && unpack.count == 9, "1 block back to 9, got $unpack")
            }
            helper.succeed()
        },

        RTechGameTest("tin_items_and_blocks_carry_their_common_tags", 20) { helper ->
            val expected: Map<String, List<ItemLike>> = mapOf(
                "ores/tin" to listOf(MaterialContent[Material.TIN, Form.ORE_OVERLAY].blocks[0].asItem(), MaterialContent[Material.TIN, Form.ORE_OVERLAY].blocks[1].asItem()),
                "raw_materials/tin" to listOf(MaterialContent[Material.TIN, Form.RAW].item.get()),
                "ingots/tin" to listOf(MaterialContent[Material.TIN, Form.INGOT].item.get()),
                "nuggets/tin" to listOf(MaterialContent[Material.TIN, Form.NUGGET].item.get()),
                "storage_blocks/tin" to listOf(MaterialContent[Material.TIN, Form.STORAGE_BLOCK].block.asItem()),
                "storage_blocks/raw_tin" to listOf(MaterialContent[Material.TIN, Form.RAW_BLOCK].block.asItem()),
            )
            expected.forEach { (path, items) ->
                val itemTag = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", path))
                items.forEach { helper.assertTrue(ItemStack(it).`is`(itemTag), "${it.asItem()} is in c:$path") }
            }
            val blockTags = mapOf(
                "ores/tin" to TIN_ORES,
                "storage_blocks/tin" to listOf(MaterialContent[Material.TIN, Form.STORAGE_BLOCK].block.get()),
                "storage_blocks/raw_tin" to listOf(MaterialContent[Material.TIN, Form.RAW_BLOCK].block.get()),
            )
            blockTags.forEach { (path, blocks) ->
                val blockTag = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", path))
                blocks.forEach { helper.assertTrue(it.defaultBlockState().`is`(blockTag), "${it.descriptionId} is in c:$path") }
            }
            helper.assertTrue(MaterialContent[Material.TIN, Form.STORAGE_BLOCK].block.get().defaultBlockState().`is`(BlockTags.BEACON_BASE_BLOCKS), "Block of Tin is a beacon base")
            helper.succeed()
        },

        RTechGameTest("tin_generates_8_veins_of_10_in_the_overworld_from_y_minus_16_to_112", 20) { helper ->
            val registries = helper.getLevel().registryAccess()
            val placed: PlacedFeature = registries.lookupOrThrow(Registries.PLACED_FEATURE)
                .getOrThrow(ResourceKey.create(Registries.PLACED_FEATURE, Identifier.fromNamespaceAndPath(RTech.MOD_ID, "tin_ore"))).value()

            val ore = placed.feature().value() as AbstractOreFeature
            helper.assertValueEqual(ore.size(), 10, "vein size")
            val targets = ore.targetStates().map { it.state().block }
            helper.assertValueEqual(targets, TIN_ORES, "ore blocks the vein places")

            helper.assertValueEqual(placed.placement().filterIsInstance<CountPlacement>().single().count(), ConstantInt.of(8), "veins per chunk")
            val height = HeightRangePlacement.CODEC.codec().encodeStart(JsonOps.INSTANCE, placed.placement().filterIsInstance<HeightRangePlacement>().single())
                .getOrThrow().asJsonObject.getAsJsonObject("height")
            helper.assertValueEqual(height.get("type").asString, "minecraft:trapezoid", "height shape")
            helper.assertValueEqual(height.anchor("min_inclusive"), -16, "lowest Y")
            helper.assertValueEqual(height.anchor("max_inclusive"), 112, "highest Y")

            val modifier = registries.lookupOrThrow(NeoForgeRegistries.Keys.BIOME_MODIFIERS)
                .getOrThrow(ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, Identifier.fromNamespaceAndPath(RTech.MOD_ID, "tin_ore"))).value()
                as BiomeModifiers.AddFeaturesBiomeModifier
            helper.assertValueEqual(modifier.biomes().unwrapKey().orElseThrow(), BiomeTags.IS_OVERWORLD, "biomes")
            helper.assertValueEqual(modifier.step(), GenerationStep.Decoration.UNDERGROUND_ORES, "decoration step")
            helper.assertTrue(modifier.features().any { it.value() == placed }, "the modifier adds tin's placed feature")
            helper.succeed()
        },
    )

    private fun JsonObject.anchor(name: String): Int = getAsJsonObject(name).get("absolute").asInt

    /** What [ore] drops when broken with [tool], as item and count pairs. */
    private fun GameTestHelper.drops(ore: Block, tool: ItemStack): List<Pair<Item, Int>> =
        Block.getDrops(ore.defaultBlockState(), getLevel(), absolutePos(POS), null, null, tool).map { it.item to it.count }

    /** What the crafting grid makes from [stacks] laid out from the top left of a 3x3 grid. */
    private fun GameTestHelper.craft(stacks: List<ItemStack>): ItemStack {
        val grid = stacks + List(9 - stacks.size) { ItemStack.EMPTY }
        val input = CraftingInput.of(3, 3, grid)
        val recipe = getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, getLevel())
        return recipe.map { it.value().assemble(input) }.orElse(ItemStack.EMPTY)
    }
}
