package com.rileysu.rtech.machine

import com.rileysu.rtech.material.MaterialContent
import com.rileysu.rtech.material.Material
import com.rileysu.rtech.material.Form
import com.rileysu.rtech.RTechContent
import com.rileysu.rtech.RTechGameTest
import com.rileysu.rtech.jei.RecipeDisplay
import com.rileysu.rtech.material.Tier
import com.rileysu.rtech.recipe.MachineOutput
import com.rileysu.rtech.recipe.MachineRecipe
import com.rileysu.rtech.recipe.MachineRecipeKinds
import com.rileysu.rtech.recipe.MachineRecipes
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.common.crafting.SizedIngredient
import net.neoforged.neoforge.event.OnDatapackSyncEvent

/**
 * In-world GameTests for the Bloomery and the machine recipe shape it runs. They move items through
 * `Capabilities.Item.BLOCK` from each face and reach into the block entity only to run its ticks in one go
 * and to read what it holds (ADR 0008).
 */
object BloomeryGameTests {
    private val POS = BlockPos(0, 0, 0)
    private const val COAL_BURN_TICKS = 1600
    private const val BLOOMING_TICKS = 400
    private const val BRONZE_PER_OPERATION = 4
    private const val BRONZE_PER_COAL = 16

    private val COPPER get() = Items.COPPER_INGOT
    private val TIN get() = MaterialContent[Material.TIN, Form.INGOT].item.get()
    private val NUGGET get() = Items.IRON_NUGGET
    private val BRONZE get() = MaterialContent[Material.BRONZE, Form.INGOT].item.get()

    val ALL: List<RTechGameTest> = listOf(
        RTechGameTest("blooming_recipe_takes_3_copper_1_tin_and_1_iron_nugget_for_4_bronze_in_400_ticks_at_tier_1", 20) { helper ->
            val recipe = helper.blooming().single()
            helper.assertValueEqual(recipe.inputs.map { it.count() }, listOf(3, 1, 1), "input counts")
            helper.assertTrue(recipe.accepts(0, ItemStack(COPPER)) && recipe.accepts(1, ItemStack(TIN)) && recipe.accepts(2, ItemStack(NUGGET)), "inputs in order")
            helper.assertValueEqual(recipe.outputs, listOf(MachineOutput(BRONZE, 4.0)), "outputs")
            helper.assertValueEqual(recipe.minTier, Tier.ONE, "minimum tier")
            helper.assertValueEqual(recipe.ticks, BLOOMING_TICKS, "ticks")
            helper.succeed()
        },

        RTechGameTest("the_blooming_recipe_shows_4x_bronze_at_tier_1_in_20_s", 20) { helper ->
            helper.assertValueEqual(RecipeDisplay.of(helper.blooming().single()), RecipeDisplay(listOf("4×"), "Requires tier 1", "20 s"), "labels")
            helper.succeed()
        },

        RTechGameTest("blooming_recipes_are_sent_to_clients", 20) { helper ->
            val event = OnDatapackSyncEvent(helper.getLevel().server.playerList, null)
            MachineRecipes.sendRecipes(event)
            helper.assertTrue(MachineRecipeKinds.BLOOMING.type in event.recipeTypesToSend, "rtech:blooming is sent")
            helper.succeed()
        },

        RTechGameTest("a_recipe_runs_only_at_its_minimum_tier_or_above", 20) { helper ->
            val recipe = MachineRecipe(
                MachineRecipeKinds.BLOOMING, listOf(SizedIngredient.of(COPPER, 1)), listOf(MachineOutput(BRONZE, 1.0)), Tier.THREE, 10,
            )
            helper.assertValueEqual(Tier.entries.filter(recipe::runsAt), listOf(Tier.THREE, Tier.FOUR, Tier.FIVE), "tiers that run it")
            helper.succeed()
        },

        RTechGameTest("bloomery_makes_4_bronze_in_400_ticks_with_no_energy", 460) { helper ->
            helper.place(RTechContent.BLOOMERY, POS)
            helper.fillRecipe(operations = 1)
            helper.assertValueEqual(helper.insert(POS, Direction.NORTH, Items.COAL, 1), 1, "coal inserted from the side")

            (Direction.entries + null).forEach { side ->
                helper.assertTrue(helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(POS), side) == null, "no energy on $side")
            }
            helper.runAfterDelay(380) {
                helper.assertValueEqual(helper.count(POS, Direction.DOWN, BRONZE), 0, "bronze before 400 ticks")
            }
            helper.runAfterDelay(420) {
                helper.assertValueEqual(helper.count(POS, Direction.DOWN, BRONZE), BRONZE_PER_OPERATION, "bronze after 400 ticks")
                helper.assertValueEqual(helper.count(POS, Direction.UP, COPPER) + helper.count(POS, Direction.UP, TIN) + helper.count(POS, Direction.UP, NUGGET), 0, "inputs left")
                helper.succeed()
            }
        },

        RTechGameTest("bloomery_burns_fuel_one_tick_per_tick_and_only_while_it_works", 150) { helper ->
            helper.place(RTechContent.BLOOMERY, POS)
            val bloomery = helper.getBlockEntity(POS, BloomeryBlockEntity::class.java)
            helper.insert(POS, Direction.EAST, Items.COAL, 1)

            helper.runAfterDelay(20) {
                helper.assertValueEqual(bloomery.burnRemaining, 0, "burn left while idle")
                helper.assertTrue(helper.contains(POS, Direction.EAST, Items.COAL), "coal kept while idle")
                helper.fillRecipe(operations = 1)
            }
            helper.runAfterDelay(120) {
                val burned = COAL_BURN_TICKS - bloomery.burnRemaining
                helper.assertTrue(burned in 98..100, "burned $burned ticks of fuel in about 100 ticks of work")
                helper.assertTrue(!helper.contains(POS, Direction.EAST, Items.COAL), "coal burning, not in the slot")
                helper.succeed()
            }
        },

        RTechGameTest("one_coal_makes_16_bronze", 40) { helper ->
            helper.place(RTechContent.BLOOMERY, POS)
            val bloomery = helper.getBlockEntity(POS, BloomeryBlockEntity::class.java)
            helper.fillRecipe(operations = BRONZE_PER_COAL / BRONZE_PER_OPERATION)
            helper.insert(POS, Direction.WEST, Items.COAL, 1)

            repeat(COAL_BURN_TICKS + 1) { bloomery.tick(helper.getLevel()) }

            helper.assertValueEqual(helper.count(POS, Direction.DOWN, BRONZE), BRONZE_PER_COAL, "bronze from one coal")
            helper.assertValueEqual(bloomery.burnRemaining, 0, "burn left")
            helper.succeed()
        },

        RTechGameTest("each_input_slot_and_each_face_accept_only_what_they_should", 20) { helper ->
            helper.place(RTechContent.BLOOMERY, POS)
            val bloomery = helper.getBlockEntity(POS, BloomeryBlockEntity::class.java)

            helper.assertValueEqual(helper.insert(POS, Direction.UP, COPPER, 64), 64, "copper from the top")
            helper.assertValueEqual(helper.insert(POS, Direction.UP, COPPER, 64), 0, "more copper once its slot is full")
            helper.assertValueEqual(helper.insert(POS, Direction.UP, TIN, 64), 64, "tin from the top")
            helper.assertValueEqual(helper.insert(POS, Direction.UP, NUGGET, 64), 64, "iron nuggets from the top")
            helper.assertValueEqual(
                listOf(Items.COPPER_INGOT, MaterialContent[Material.TIN, Form.INGOT].item.get(), Items.IRON_NUGGET).mapIndexed { slot, item -> bloomery.inventory.stack(slot).takeIf { it.`is`(item) }?.count },
                listOf(64, 64, 64), "each ingredient only in its own slot",
            )
            helper.assertValueEqual(helper.insert(POS, Direction.UP, Items.COAL, 1), 0, "fuel from the top")
            helper.assertValueEqual(helper.insert(POS, Direction.UP, BRONZE, 1), 0, "bronze from the top")
            helper.assertValueEqual(helper.extract(POS, Direction.UP, COPPER, 64), 0, "taken from the top")

            Direction.Plane.HORIZONTAL.forEach { side ->
                helper.assertValueEqual(helper.insert(POS, side, COPPER, 1), 0, "copper from $side")
                helper.assertValueEqual(helper.insert(POS, side, Items.DIRT, 1), 0, "dirt from $side")
                helper.assertValueEqual(helper.extract(POS, side, Items.COAL, 64), 0, "taken from $side")
            }
            helper.assertValueEqual(helper.insert(POS, Direction.SOUTH, Items.COAL, 64), 64, "fuel from the side")
            helper.assertValueEqual(helper.extract(POS, Direction.SOUTH, Items.COAL, 64), 0, "fuel taken from the side")

            bloomery.inventory[BloomeryBlockEntity.OUTPUT] = ItemStack(BRONZE, 5)
            helper.assertValueEqual(helper.insert(POS, Direction.DOWN, COPPER, 1), 0, "copper from the bottom")
            helper.assertValueEqual(helper.insert(POS, Direction.DOWN, BRONZE, 1), 0, "bronze from the bottom")
            helper.assertValueEqual(helper.extract(POS, Direction.DOWN, COPPER, 64), 0, "copper taken from the bottom")
            helper.assertValueEqual(helper.extract(POS, Direction.DOWN, BRONZE, 64), 5, "bronze taken from the bottom")
            helper.succeed()
        },

        RTechGameTest("the_bottom_gives_an_empty_fuel_container_but_not_fuel", 40) { helper ->
            helper.place(RTechContent.BLOOMERY, POS)
            val bloomery = helper.getBlockEntity(POS, BloomeryBlockEntity::class.java)
            helper.fillRecipe(operations = 1)
            helper.assertValueEqual(helper.insert(POS, Direction.EAST, Items.LAVA_BUCKET, 1), 1, "lava bucket from the side")
            helper.assertValueEqual(helper.extract(POS, Direction.DOWN, Items.LAVA_BUCKET, 1), 0, "unburnt lava bucket from the bottom")

            bloomery.tick(helper.getLevel())

            helper.assertValueEqual(helper.count(POS, Direction.DOWN, Items.BUCKET), 1, "empty bucket seen from the bottom")
            helper.assertValueEqual(helper.extract(POS, Direction.DOWN, Items.BUCKET, 1), 1, "empty bucket taken from the bottom")
            helper.assertValueEqual(helper.insert(POS, Direction.EAST, Items.COAL, 1), 1, "coal once the slot is free")
            helper.assertValueEqual(helper.extract(POS, Direction.DOWN, Items.COAL, 1), 0, "coal from the bottom")
            helper.succeed()
        },

        RTechGameTest("bloomery_stalls_while_its_output_cannot_hold_4_more", 60) { helper ->
            helper.place(RTechContent.BLOOMERY, POS)
            val bloomery = helper.getBlockEntity(POS, BloomeryBlockEntity::class.java)
            val stalledOutputs = listOf(ItemStack(BRONZE, 61), ItemStack(Items.IRON_INGOT, 1))
            helper.fillRecipe(operations = 1)
            helper.insert(POS, Direction.NORTH, Items.COAL, 1)

            stalledOutputs.forEach { output ->
                bloomery.inventory[BloomeryBlockEntity.OUTPUT] = output
                repeat(BLOOMING_TICKS) { bloomery.tick(helper.getLevel()) }
                helper.assertValueEqual(bloomery.inventory.stack(BloomeryBlockEntity.OUTPUT).count, output.count, "output of $output")
                helper.assertValueEqual(bloomery.burnRemaining, 0, "burn while stalled on $output")
                helper.assertTrue(helper.contains(POS, Direction.NORTH, Items.COAL), "fuel kept while stalled on $output")
                helper.assertTrue(bloomery.inventory.stack(0).count == 3, "inputs kept while stalled on $output")
            }

            bloomery.inventory[BloomeryBlockEntity.OUTPUT] = ItemStack(BRONZE, 60)
            repeat(BLOOMING_TICKS) { bloomery.tick(helper.getLevel()) }
            helper.assertValueEqual(bloomery.inventory.stack(BloomeryBlockEntity.OUTPUT).count, 64, "output once it has room for 4")
            helper.succeed()
        },

        RTechGameTest("breaking_a_bloomery_drops_its_inventory", 40) { helper ->
            helper.setBlock(POS.below(), Blocks.STONE)
            helper.place(RTechContent.BLOOMERY, POS)
            val bloomery = helper.getBlockEntity(POS, BloomeryBlockEntity::class.java)
            helper.fillRecipe(operations = 1)
            helper.insert(POS, Direction.NORTH, Items.COAL, 2)
            bloomery.inventory[BloomeryBlockEntity.OUTPUT] = ItemStack(BRONZE, 7)

            helper.getLevel().destroyBlock(helper.absolutePos(POS), true)

            val drops = helper.getLevel().getEntitiesOfClass(ItemEntity::class.java, helper.absoluteAABB(AABB(POS).inflate(3.0))).map { it.item }
            fun dropped(item: Item) = drops.filter { it.`is`(item) }.sumOf { it.count }
            helper.assertValueEqual(dropped(RTechContent.BLOOMERY.item.get()), 1, "bloomeries dropped")
            helper.assertValueEqual(listOf(COPPER, TIN, NUGGET, Items.COAL, BRONZE).map(::dropped), listOf(3, 1, 1, 2, 7), "inventory dropped")
            helper.succeed()
        },

        RTechGameTest("bloomery_is_crafted_from_4_bricks_and_4_copper_ingots_around_a_furnace", 20) { helper ->
            val brick = ItemStack(Items.BRICK)
            val copper = ItemStack(COPPER)
            val furnace = ItemStack(Items.FURNACE)
            val made = helper.craft(listOf(brick, copper, brick, copper, furnace, copper, brick, copper, brick))
            helper.assertTrue(made.`is`(RTechContent.BLOOMERY.item.get()) && made.count == 1, "bloomery crafted, got $made")
            helper.succeed()
        },

        RTechGameTest("bloomery_has_tier_range_1_to_1_and_accepts_no_upgrade_kit", 20) { helper ->
            helper.assertValueEqual(Machine.BLOOMERY.tiers, Tier.ONE..Tier.ONE, "tier range")
            helper.assertTrue(Tier.entries.none { kit -> Tier.entries.any { Machine.BLOOMERY.accepts(kit, it) } }, "no kit raises it")
            helper.succeed()
        },
    )

    private fun GameTestHelper.blooming(): List<MachineRecipe> = MachineRecipes.of(getLevel(), MachineRecipeKinds.BLOOMING)

    /** Puts the inputs of [operations] operations in the Bloomery at [POS] through its top. */
    private fun GameTestHelper.fillRecipe(operations: Int) {
        assertValueEqual(insert(POS, Direction.UP, COPPER, 3 * operations), 3 * operations, "copper inserted")
        assertValueEqual(insert(POS, Direction.UP, TIN, operations), operations, "tin inserted")
        assertValueEqual(insert(POS, Direction.UP, NUGGET, operations), operations, "iron nuggets inserted")
    }
}
