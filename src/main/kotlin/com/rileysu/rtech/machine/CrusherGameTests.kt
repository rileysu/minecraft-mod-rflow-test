package com.rileysu.rtech.machine

import com.rileysu.rtech.material.MaterialContent
import com.rileysu.rtech.material.Material
import com.rileysu.rtech.material.Form
import com.rileysu.rtech.RTechContent
import com.rileysu.rtech.RTechGameTest
import com.rileysu.rtech.material.Tier
import com.rileysu.rtech.recipe.MachineOutput
import com.rileysu.rtech.recipe.MachineRecipe
import com.rileysu.rtech.recipe.MachineRecipeKinds
import com.rileysu.rtech.recipe.MachineRecipes
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.resources.Identifier
import net.minecraft.tags.TagKey
import net.minecraft.world.InteractionHand
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.item.crafting.SingleRecipeInput
import net.minecraft.world.level.GameType
import net.neoforged.neoforge.common.crafting.SizedIngredient
import net.neoforged.neoforge.event.OnDatapackSyncEvent

/**
 * In-world GameTests for the Crusher, its dusts and its recipes. They move items and energy through
 * `Capabilities.Item.BLOCK` and `Capabilities.Energy.BLOCK` and reach into the block entity only to run its ticks
 * in one go (ADR 0008). A chance output is asserted between the floor and the ceiling of its amount.
 */
object CrusherGameTests {
    private val POS = BlockPos(0, 0, 0)
    private const val CRUSHING_TICKS = 200

    /** One kind of Crusher input of one metal, and what its recipe gives. */
    private data class Crushable(val name: String, val input: Item, val main: Item, val amount: Double, val byproduct: Item)

    private val IRON_DUST get() = MaterialContent[Material.IRON, Form.DUST].item.get()
    private val COPPER_DUST get() = MaterialContent[Material.COPPER, Form.DUST].item.get()
    private val GOLD_DUST get() = MaterialContent[Material.GOLD, Form.DUST].item.get()
    private val TIN_DUST get() = MaterialContent[Material.TIN, Form.DUST].item.get()

    /** Every Crusher recipe the spec lists: 4 metals by 4 input kinds, each with a 10% byproduct. */
    private val CRUSHABLES: List<Crushable>
        get() = listOf(
            Crushable("raw iron", Items.RAW_IRON, IRON_DUST, 1.5, TIN_DUST),
            Crushable("raw iron block", Items.RAW_IRON_BLOCK, IRON_DUST, 13.5, TIN_DUST),
            Crushable("iron ore", Items.IRON_ORE, IRON_DUST, 2.25, TIN_DUST),
            Crushable("deepslate iron ore", Items.DEEPSLATE_IRON_ORE, IRON_DUST, 2.25, TIN_DUST),
            Crushable("raw copper", Items.RAW_COPPER, COPPER_DUST, 1.5, GOLD_DUST),
            Crushable("raw copper block", Items.RAW_COPPER_BLOCK, COPPER_DUST, 13.5, GOLD_DUST),
            Crushable("copper ore", Items.COPPER_ORE, COPPER_DUST, 7.875, GOLD_DUST),
            Crushable("raw gold", Items.RAW_GOLD, GOLD_DUST, 1.5, COPPER_DUST),
            Crushable("raw gold block", Items.RAW_GOLD_BLOCK, GOLD_DUST, 13.5, COPPER_DUST),
            Crushable("gold ore", Items.GOLD_ORE, GOLD_DUST, 2.25, COPPER_DUST),
            Crushable("raw tin", MaterialContent[Material.TIN, Form.RAW].item.get(), TIN_DUST, 1.5, IRON_DUST),
            Crushable("raw tin block", MaterialContent[Material.TIN, Form.RAW_BLOCK].block.asItem(), TIN_DUST, 13.5, IRON_DUST),
            Crushable("tin ore", MaterialContent[Material.TIN, Form.ORE_OVERLAY].blocks[0].asItem(), TIN_DUST, 2.25, IRON_DUST),
            Crushable("deepslate tin ore", MaterialContent[Material.TIN, Form.ORE_OVERLAY].blocks[1].asItem(), TIN_DUST, 2.25, IRON_DUST),
        )

    val ALL: List<RTechGameTest> = listOf(
        RTechGameTest("crushing_recipes_give_1_5x_dust_and_a_10_percent_byproduct_at_minimum_tier_1", 20) { helper ->
            CRUSHABLES.forEach { crushable ->
                val recipe = helper.crushing().filter { it.accepts(0, ItemStack(crushable.input)) }
                helper.assertValueEqual(recipe.size, 1, "recipes for ${crushable.name}")
                val only = recipe.single()
                helper.assertValueEqual(only.inputs.map { it.count() }, listOf(1), "${crushable.name} input count")
                helper.assertValueEqual(
                    only.outputs, listOf(MachineOutput(crushable.main, crushable.amount), MachineOutput(crushable.byproduct, 0.1)),
                    "${crushable.name} outputs",
                )
                helper.assertValueEqual(only.ticks, CRUSHING_TICKS, "${crushable.name} ticks")
            }
            helper.assertTrue(helper.crushing().all { it.minTier == Tier.ONE }, "every crushing recipe has minimum tier 1")
            helper.assertValueEqual(helper.crushing().size, CRUSHABLES.size - 2, "crushing recipe count: deepslate ores share their ore's recipe")
            helper.succeed()
        },

        RTechGameTest("crushing_recipes_are_sent_to_clients", 20) { helper ->
            val event = OnDatapackSyncEvent(helper.getLevel().server.playerList, null)
            MachineRecipes.sendRecipes(event)
            helper.assertTrue(MachineRecipeKinds.CRUSHING.type in event.recipeTypesToSend, "rtech:crushing is sent")
            helper.succeed()
        },

        RTechGameTest("crusher_crushes_every_input_kind_into_between_floor_and_ceiling_of_each_amount", 40) { helper ->
            CRUSHABLES.forEach { crushable ->
                helper.place(RTechContent.CRUSHER, POS)
                val crusher = helper.getBlockEntity(POS, CrusherBlockEntity::class.java)
                (0 until CrusherBlockEntity.LAYOUT.size).forEach { crusher.inventory[it] = ItemStack.EMPTY }
                crusher.energy.set(crusher.energy.capacityAsInt)
                helper.assertValueEqual(helper.insert(POS, Direction.UP, crushable.input, 1), 1, "${crushable.name} inserted")
                repeat(CRUSHING_TICKS) { crusher.tick(helper.getLevel()) }

                val main = helper.count(POS, Direction.DOWN, crushable.main)
                val byproduct = helper.count(POS, Direction.DOWN, crushable.byproduct)
                val floor = kotlin.math.floor(crushable.amount).toInt()
                helper.assertTrue(main in floor..floor + 1, "${crushable.name} gave $main main dust, between $floor and ${floor + 1}")
                helper.assertTrue(byproduct in 0..1, "${crushable.name} gave $byproduct byproduct dust, between 0 and 1")
                helper.assertTrue(helper.count(POS, Direction.UP, crushable.input) == 0, "${crushable.name} consumed")
            }
            helper.succeed()
        },

        RTechGameTest("crusher_uses_10_fe_per_tick_for_200_ticks_and_nothing_without_energy", 260) { helper ->
            helper.place(RTechContent.CRUSHER, POS)
            helper.assertValueEqual(helper.insert(POS, Direction.UP, Items.RAW_IRON, 2), 2, "raw iron inserted")
            helper.assertValueEqual(helper.insertEnergy(POS, Direction.EAST, 10_000), 10_000, "energy inserted")
            helper.runAfterDelay(100) {
                helper.assertValueEqual(helper.energy(POS, null).amountAsInt, 10_000 - 100 * 10, "energy after 100 ticks")
                helper.assertValueEqual(helper.count(POS, Direction.DOWN, IRON_DUST), 0, "no dust before 200 ticks")
            }
            helper.runAfterDelay(205) {
                helper.assertValueEqual(helper.energy(POS, null).amountAsInt, 10_000 - 2_000 - 5 * 10, "energy after 1 operation and 5 ticks of the next")
                helper.assertTrue(helper.count(POS, Direction.DOWN, IRON_DUST) in 1..2, "1 or 2 dust after 200 ticks")
                helper.assertValueEqual(helper.extractEnergy(POS, Direction.EAST, 1), 0, "energy cannot be taken out")
                helper.succeed()
            }
        },

        RTechGameTest("crusher_without_energy_does_not_progress", 40) { helper ->
            helper.place(RTechContent.CRUSHER, POS)
            val crusher = helper.getBlockEntity(POS, CrusherBlockEntity::class.java)
            helper.insert(POS, Direction.UP, Items.RAW_IRON, 1)
            repeat(CRUSHING_TICKS * 2) { crusher.tick(helper.getLevel()) }
            helper.assertValueEqual(helper.count(POS, Direction.UP, Items.RAW_IRON), 1, "input kept")
            helper.assertValueEqual(helper.count(POS, Direction.DOWN, IRON_DUST), 0, "no dust")
            helper.succeed()
        },

        RTechGameTest("crusher_stalls_while_an_output_slot_cannot_hold_the_ceiling_of_its_amount", 60) { helper ->
            helper.place(RTechContent.CRUSHER, POS)
            val crusher = helper.getBlockEntity(POS, CrusherBlockEntity::class.java)
            crusher.energy.set(crusher.energy.capacityAsInt)
            helper.insert(POS, Direction.UP, Items.RAW_IRON, 1)
            val energy = crusher.energy.stored
            val stalled = listOf(
                "main slot with room for 1" to Pair(ItemStack(IRON_DUST, 63), ItemStack.EMPTY),
                "byproduct slot full" to Pair(ItemStack.EMPTY, ItemStack(TIN_DUST, 64)),
                "main slot of another item" to Pair(ItemStack(Items.IRON_INGOT), ItemStack.EMPTY),
            )

            stalled.forEach { (what, slots) ->
                crusher.inventory[CrusherBlockEntity.MAIN] = slots.first
                crusher.inventory[CrusherBlockEntity.BYPRODUCT] = slots.second
                repeat(CRUSHING_TICKS) { crusher.tick(helper.getLevel()) }
                helper.assertValueEqual(crusher.energy.stored, energy, "energy kept while stalled on $what")
                helper.assertValueEqual(crusher.inventory.stack(CrusherBlockEntity.INPUT).count, 1, "input kept while stalled on $what")
                helper.assertValueEqual(crusher.inventory.stack(CrusherBlockEntity.MAIN).count, slots.first.count, "main kept while stalled on $what")
            }

            crusher.inventory[CrusherBlockEntity.MAIN] = ItemStack(IRON_DUST, 62)
            crusher.inventory[CrusherBlockEntity.BYPRODUCT] = ItemStack(TIN_DUST, 63)
            repeat(CRUSHING_TICKS) { crusher.tick(helper.getLevel()) }
            helper.assertTrue(crusher.inventory.stack(CrusherBlockEntity.MAIN).count in 63..64, "crushed once both slots had room")
            helper.assertValueEqual(crusher.inventory.stack(CrusherBlockEntity.INPUT).count, 0, "input consumed")
            helper.succeed()
        },

        RTechGameTest("crusher_refuses_a_recipe_below_its_minimum_tier_and_runs_it_at_or_above", 40) { helper ->
            val needsTwo = MachineRecipe(
                MachineRecipeKinds.CRUSHING, listOf(SizedIngredient.of(Items.RAW_IRON, 1)), listOf(MachineOutput(IRON_DUST, 2.0)), Tier.TWO, CRUSHING_TICKS,
            )
            Tier.entries.take(2).forEach { tier ->
                helper.place(RTechContent.CRUSHER, POS, tier)
                val crusher = helper.getBlockEntity(POS, CrusherBlockEntity::class.java)
                crusher.recipes = { listOf(needsTwo) }
                crusher.energy.set(crusher.energy.capacityAsInt)
                crusher.inventory[CrusherBlockEntity.INPUT] = ItemStack(Items.RAW_IRON)
                val energy = crusher.energy.stored
                repeat(CRUSHING_TICKS) { crusher.tick(helper.getLevel()) }
                if (tier < Tier.TWO) {
                    helper.assertValueEqual(crusher.energy.stored, energy, "energy at tier ${tier.number}")
                    helper.assertValueEqual(crusher.inventory.stack(CrusherBlockEntity.INPUT).count, 1, "input kept at tier ${tier.number}")
                } else {
                    helper.assertValueEqual(crusher.inventory.stack(CrusherBlockEntity.MAIN).count, 2, "dust at tier ${tier.number}")
                }
            }
            helper.succeed()
        },

        RTechGameTest("crusher_takes_only_ore_inputs_and_nether_gold_ore_has_no_recipe", 20) { helper ->
            helper.place(RTechContent.CRUSHER, POS)
            helper.assertValueEqual(helper.insert(POS, Direction.UP, Items.NETHER_GOLD_ORE, 1), 0, "nether gold ore")
            helper.assertValueEqual(helper.insert(POS, Direction.UP, Items.IRON_INGOT, 1), 0, "iron ingot")
            helper.assertValueEqual(helper.insert(POS, Direction.UP, Items.COBBLESTONE, 1), 0, "cobblestone")
            helper.assertTrue(helper.crushing().none { it.accepts(0, ItemStack(Items.NETHER_GOLD_ORE)) }, "no recipe takes nether gold ore")
            helper.assertValueEqual(helper.insert(POS, Direction.UP, Items.GOLD_ORE, 1), 1, "gold ore")
            helper.succeed()
        },

        RTechGameTest("crusher_has_1_input_on_top_and_main_and_byproduct_outputs_on_the_bottom", 20) { helper ->
            helper.place(RTechContent.CRUSHER, POS)
            val crusher = helper.getBlockEntity(POS, CrusherBlockEntity::class.java)
            helper.assertValueEqual(CrusherBlockEntity.LAYOUT, SlotLayout(inputs = 1, outputs = 2), "slot layout")
            crusher.inventory[CrusherBlockEntity.MAIN] = ItemStack(IRON_DUST, 3)
            crusher.inventory[CrusherBlockEntity.BYPRODUCT] = ItemStack(TIN_DUST, 2)

            helper.assertValueEqual(helper.insert(POS, Direction.DOWN, Items.RAW_IRON, 1), 0, "input from the bottom")
            helper.assertValueEqual(helper.insert(POS, Direction.UP, IRON_DUST, 1), 0, "dust from the top")
            helper.assertValueEqual(helper.extract(POS, Direction.UP, Items.RAW_IRON, 1), 0, "input taken from the top")
            helper.assertValueEqual(helper.extract(POS, Direction.DOWN, IRON_DUST, 64), 3, "main dust from the bottom")
            helper.assertValueEqual(helper.extract(POS, Direction.DOWN, TIN_DUST, 64), 2, "byproduct dust from the bottom")
            Direction.Plane.HORIZONTAL.forEach { side ->
                helper.assertValueEqual(helper.insert(POS, side, Items.RAW_IRON, 1), 0, "input from $side")
            }
            helper.succeed()
        },

        RTechGameTest("crusher_has_tier_range_1_to_5_and_a_name_per_tier", 20) { helper ->
            helper.assertValueEqual(Machine.CRUSHER.tiers, Tier.ONE..Tier.FIVE, "tier range")
            helper.assertValueEqual(Machine.CRUSHER.nameAt(Tier.ONE), "Bronze Crusher", "tier 1 name")
            helper.assertValueEqual(Machine.CRUSHER.nameAt(Tier.TWO), "Steel Crusher", "tier 2 name")
            helper.succeed()
        },

        RTechGameTest("crusher_is_crafted_from_a_bronze_casing_2_flint_and_1_iron_ingot", 20) { helper ->
            val made = helper.craft(listOf(ItemStack(RTechContent.BRONZE_CASING.get()), ItemStack(Items.FLINT), ItemStack(Items.FLINT), ItemStack(Items.IRON_INGOT)))
            helper.assertTrue(made.`is`(RTechContent.CRUSHER.item.get()) && made.count == 1, "crusher crafted, got $made")
            helper.succeed()
        },

        RTechGameTest("kit_raises_a_crusher_mid_operation_keeping_items_and_energy_and_runs_at_tier_2_speed", 200) { helper ->
            helper.place(RTechContent.CRUSHER, POS)
            val crusher = helper.getBlockEntity(POS, CrusherBlockEntity::class.java)
            crusher.energy.set(crusher.energy.capacityAsInt)
            helper.insert(POS, Direction.UP, Items.RAW_IRON, 2)

            helper.runAfterDelay(50) {
                val storedBefore = crusher.energy.stored
                val player = helper.makeMockPlayer(GameType.SURVIVAL)
                val kit = ItemStack(RTechContent.STEEL_UPGRADE_KIT.get())
                player.setItemInHand(InteractionHand.MAIN_HAND, kit)
                helper.useBlock(POS, player)

                val raised = helper.getBlockEntity(POS, CrusherBlockEntity::class.java)
                helper.assertValueEqual(raised.tier, Tier.TWO, "tier after the kit")
                helper.assertValueEqual(raised.energy.stored, storedBefore, "energy kept")
                helper.assertValueEqual(raised.energy.capacityAsInt, 40_000, "tier 2 buffer")
                helper.assertTrue(kit.isEmpty, "kit used up")
                helper.assertTrue(helper.contains(POS, Direction.UP, Items.RAW_IRON), "input kept")
            }
            // 50 of 200 progress is done at tier 1; the other 150 takes 75 ticks at tier 2's 2 per tick.
            helper.runAfterDelay(135) {
                helper.assertTrue(helper.contains(POS, Direction.DOWN, IRON_DUST), "first operation finished at tier 2 speed")
                helper.assertTrue(helper.contains(POS, Direction.UP, Items.RAW_IRON), "second input still waiting")
                helper.succeed()
            }
        },

        RTechGameTest("dusts_carry_their_common_tag_and_smelt_and_blast_into_their_ingot", 20) { helper ->
            mapOf(
                "iron" to (IRON_DUST to Items.IRON_INGOT),
                "copper" to (COPPER_DUST to Items.COPPER_INGOT),
                "gold" to (GOLD_DUST to Items.GOLD_INGOT),
                "tin" to (TIN_DUST to MaterialContent[Material.TIN, Form.INGOT].item.get()),
            ).forEach { (metal, pair) ->
                val (dust, ingot) = pair
                helper.assertTrue(ItemStack(dust).`is`(TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "dusts/$metal"))), "$metal dust is in c:dusts/$metal")
                listOf(RecipeType.SMELTING, RecipeType.BLASTING).forEach { type ->
                    val input = SingleRecipeInput(ItemStack(dust))
                    val recipe = helper.getLevel().recipeAccess().getRecipeFor(type, input, helper.getLevel())
                    helper.assertTrue(recipe.isPresent, "$type has a recipe for $metal dust")
                    val result = recipe.get().value().assemble(input)
                    helper.assertTrue(result.`is`(ingot) && result.count == 1, "$type of $metal dust gives 1 ingot, got $result")
                }
            }
            helper.succeed()
        },
    )

    private fun GameTestHelper.crushing(): List<MachineRecipe> = MachineRecipes.of(getLevel(), MachineRecipeKinds.CRUSHING)
}
