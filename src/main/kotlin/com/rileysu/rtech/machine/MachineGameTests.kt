package com.rileysu.rtech.machine

import com.rileysu.rtech.RTechComponents
import com.rileysu.rtech.RTechContent
import com.rileysu.rtech.RTechGameTest
import com.rileysu.rtech.RegisteredMachine
import com.rileysu.rtech.material.Tier
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.transaction.Transaction

/**
 * In-world GameTests for the machine base, the Combustion Generator and the Electric Furnace. They read and
 * write only through `Capabilities.Energy.BLOCK` and `Capabilities.Item.BLOCK`, the interface other mods see
 * (ADR 0008), and reach into a block entity only to seed energy or read the stored values.
 */
object MachineGameTests {
    private val GENERATOR_POS = BlockPos(0, 0, 0)
    private val FURNACE_POS = BlockPos(1, 0, 0)
    private val OTHER_FURNACE_POS = BlockPos(-1, 0, 0)
    private const val ONE_COAL = 1

    val ALL: List<RTechGameTest> = listOf(
        RTechGameTest("generator_powers_furnace_to_smelt_raw_iron", 320) { helper ->
            helper.place(RTechContent.COMBUSTION_GENERATOR, GENERATOR_POS)
            helper.place(RTechContent.ELECTRIC_FURNACE, FURNACE_POS)
            helper.insert(GENERATOR_POS, Direction.UP, Items.COAL, ONE_COAL)
            helper.insert(FURNACE_POS, Direction.UP, Items.RAW_IRON, ONE_COAL)

            helper.runAfterDelay(150) {
                helper.assertTrue(!helper.contains(FURNACE_POS, Direction.DOWN, Items.IRON_INGOT), "not smelted before 200 ticks")
            }
            helper.succeedWhen {
                helper.assertTrue(helper.contains(FURNACE_POS, Direction.DOWN, Items.IRON_INGOT), "iron ingot in furnace output")
            }
        },

        RTechGameTest("generator_burns_fuel_at_20_fe_per_tick", 60) { helper ->
            helper.place(RTechContent.COMBUSTION_GENERATOR, GENERATOR_POS)
            helper.insert(GENERATOR_POS, Direction.UP, Items.COAL, ONE_COAL)

            helper.runAfterDelay(10) {
                val stored = helper.energy(GENERATOR_POS, null).amountAsInt
                helper.assertTrue(stored in 180..200 && stored % 20 == 0, "stored $stored FE after about 10 ticks of 20 FE/t")
                helper.assertTrue(!helper.contains(GENERATOR_POS, Direction.UP, Items.COAL), "coal burning, not in the slot")
                helper.succeed()
            }
        },

        RTechGameTest("generator_pauses_without_burning_fuel_while_buffer_is_full", 60) { helper ->
            helper.place(RTechContent.COMBUSTION_GENERATOR, GENERATOR_POS)
            val generator = helper.getBlockEntity(GENERATOR_POS, CombustionGeneratorBlockEntity::class.java)
            generator.energy.set(generator.energy.capacityAsInt)
            helper.insert(GENERATOR_POS, Direction.UP, Items.COAL, ONE_COAL)

            helper.runAfterDelay(10) {
                helper.assertTrue(helper.contains(GENERATOR_POS, Direction.UP, Items.COAL), "coal not burned")
                helper.assertValueEqual(generator.energy.stored, generator.energy.capacityAsInt, "stored energy")
                helper.succeed()
            }
        },

        RTechGameTest("generator_pushes_evenly_into_adjacent_handlers", 60) { helper ->
            helper.place(RTechContent.COMBUSTION_GENERATOR, GENERATOR_POS)
            helper.place(RTechContent.ELECTRIC_FURNACE, FURNACE_POS)
            helper.place(RTechContent.ELECTRIC_FURNACE, OTHER_FURNACE_POS)
            helper.insert(GENERATOR_POS, Direction.UP, Items.COAL, ONE_COAL)

            helper.runAfterDelay(10) {
                val right = helper.energy(FURNACE_POS, null).amountAsInt
                val left = helper.energy(OTHER_FURNACE_POS, null).amountAsInt
                helper.assertTrue(right > 0 && kotlin.math.abs(right - left) <= 1, "furnaces hold $left and $right FE")
                helper.succeed()
            }
        },

        RTechGameTest("generator_never_accepts_energy_and_furnace_never_gives_it", 20) { helper ->
            helper.place(RTechContent.COMBUSTION_GENERATOR, GENERATOR_POS)
            helper.place(RTechContent.ELECTRIC_FURNACE, FURNACE_POS)
            helper.getBlockEntity(FURNACE_POS, ElectricFurnaceBlockEntity::class.java).energy.set(5_000)
            helper.getBlockEntity(GENERATOR_POS, CombustionGeneratorBlockEntity::class.java).energy.set(5_000)

            (Direction.entries + null).forEach { side ->
                helper.assertValueEqual(helper.insertEnergy(GENERATOR_POS, side, 100), 0, "FE the generator accepted on $side")
                helper.assertValueEqual(helper.extractEnergy(FURNACE_POS, side, 100), 0, "FE the furnace gave on $side")
                helper.assertTrue(helper.insertEnergy(FURNACE_POS, side, 100) > 0, "furnace accepts energy on $side")
                helper.assertTrue(helper.extractEnergy(GENERATOR_POS, side, 100) > 0, "generator gives energy on $side")
            }
            helper.succeed()
        },

        RTechGameTest("machines_take_input_from_the_top_and_give_output_from_the_bottom", 20) { helper ->
            helper.place(RTechContent.ELECTRIC_FURNACE, FURNACE_POS)
            val furnace = helper.getBlockEntity(FURNACE_POS, ElectricFurnaceBlockEntity::class.java)
            furnace.inventory.set(ElectricFurnaceBlockEntity.OUTPUT, ItemStack(Items.IRON_INGOT, 3))

            helper.assertValueEqual(helper.insert(FURNACE_POS, Direction.UP, Items.RAW_IRON, 2), 2, "raw iron inserted from the top")
            helper.assertValueEqual(helper.extract(FURNACE_POS, Direction.UP, Items.RAW_IRON, 2), 0, "raw iron taken from the top")
            helper.assertValueEqual(helper.insert(FURNACE_POS, Direction.DOWN, Items.RAW_IRON, 2), 0, "raw iron inserted from the bottom")
            helper.assertValueEqual(helper.extract(FURNACE_POS, Direction.DOWN, Items.IRON_INGOT, 64), 3, "ingots taken from the bottom")
            helper.assertValueEqual(helper.insert(FURNACE_POS, Direction.DOWN, Items.IRON_INGOT, 1), 0, "ingots inserted from the bottom")
            Direction.Plane.HORIZONTAL.forEach { side ->
                helper.assertTrue(helper.items(FURNACE_POS, side) == null, "no item handler on the $side side")
            }
            helper.succeed()
        },

        RTechGameTest("furnace_keeps_experience_until_a_player_takes_the_output", 260) { helper ->
            helper.place(RTechContent.ELECTRIC_FURNACE, FURNACE_POS)
            val furnace = helper.getBlockEntity(FURNACE_POS, ElectricFurnaceBlockEntity::class.java)
            furnace.energy.set(furnace.energy.capacityAsInt)
            helper.insert(FURNACE_POS, Direction.UP, Items.RAW_IRON, ONE_COAL)

            helper.runAfterDelay(230) {
                helper.assertTrue(helper.contains(FURNACE_POS, Direction.DOWN, Items.IRON_INGOT), "iron ingot smelted")
                helper.extract(FURNACE_POS, Direction.DOWN, Items.IRON_INGOT, 64)
                helper.assertTrue(furnace.experience > 0f, "experience kept after a hopper took the output")

                val player = helper.makeMockServerPlayerInLevel()
                furnace.awardExperience(player)
                helper.assertValueEqual(furnace.experience, 0f, "experience after a player took the output")
                helper.succeed()
            }
        },

        RTechGameTest("tier_2_furnace_smelts_in_100_ticks_at_40_fe_per_tick", 140) { helper ->
            helper.place(RTechContent.ELECTRIC_FURNACE, FURNACE_POS, Tier.TWO)
            val furnace = helper.getBlockEntity(FURNACE_POS, ElectricFurnaceBlockEntity::class.java)
            furnace.energy.set(furnace.energy.capacityAsInt)
            helper.insert(FURNACE_POS, Direction.UP, Items.RAW_IRON, ONE_COAL)

            helper.runAfterDelay(90) {
                helper.assertTrue(!helper.contains(FURNACE_POS, Direction.DOWN, Items.IRON_INGOT), "not smelted before 100 ticks")
            }
            helper.runAfterDelay(110) {
                helper.assertTrue(helper.contains(FURNACE_POS, Direction.DOWN, Items.IRON_INGOT), "smelted within 110 ticks")
                helper.assertValueEqual(furnace.energy.capacityAsInt, 40_000, "tier 2 buffer")
                helper.succeed()
            }
        },

        RTechGameTest("kit_raises_a_furnace_mid_operation_keeping_items_and_energy", 200) { helper ->
            helper.place(RTechContent.ELECTRIC_FURNACE, FURNACE_POS)
            val furnace = helper.getBlockEntity(FURNACE_POS, ElectricFurnaceBlockEntity::class.java)
            furnace.energy.set(furnace.energy.capacityAsInt)
            helper.insert(FURNACE_POS, Direction.UP, Items.RAW_IRON, 2)

            helper.runAfterDelay(50) {
                val storedBefore = furnace.energy.stored
                val player = helper.makeMockPlayer(GameType.SURVIVAL)
                val kit = ItemStack(RTechContent.STEEL_UPGRADE_KIT.get())
                player.setItemInHand(InteractionHand.MAIN_HAND, kit)
                helper.useBlock(FURNACE_POS, player)

                val raised = helper.getBlockEntity(FURNACE_POS, ElectricFurnaceBlockEntity::class.java)
                helper.assertValueEqual(raised.tier, Tier.TWO, "tier after the kit")
                helper.assertValueEqual(raised.energy.stored, storedBefore, "energy kept")
                helper.assertValueEqual(raised.energy.capacityAsInt, 40_000, "tier 2 buffer")
                helper.assertTrue(kit.isEmpty, "kit used up")
                helper.assertTrue(helper.contains(FURNACE_POS, Direction.UP, Items.RAW_IRON), "input kept")
            }
            // 50 of 200 progress is done at tier 1; the other 150 takes 75 ticks at tier 2's 2 per tick.
            helper.runAfterDelay(135) {
                helper.assertTrue(helper.contains(FURNACE_POS, Direction.DOWN, Items.IRON_INGOT), "first operation finished at tier 2 speed")
                helper.assertTrue(helper.contains(FURNACE_POS, Direction.UP, Items.RAW_IRON), "second input still waiting")
                helper.succeed()
            }
        },

        RTechGameTest("kit_is_refused_on_a_machine_already_at_tier_2", 20) { helper ->
            helper.place(RTechContent.ELECTRIC_FURNACE, FURNACE_POS, Tier.TWO)
            val player = helper.makeMockPlayer(GameType.SURVIVAL)
            val kit = ItemStack(RTechContent.STEEL_UPGRADE_KIT.get())
            player.setItemInHand(InteractionHand.MAIN_HAND, kit)
            helper.useBlock(FURNACE_POS, player)

            helper.assertValueEqual(helper.getBlockEntity(FURNACE_POS, ElectricFurnaceBlockEntity::class.java).tier, Tier.TWO, "tier")
            helper.assertValueEqual(kit.count, 1, "kit count")
            helper.succeed()
        },

        RTechGameTest("kit_is_refused_on_a_battery", 20) { helper ->
            helper.place(RTechContent.BATTERY, FURNACE_POS)
            val player = helper.makeMockPlayer(GameType.SURVIVAL)
            val kit = ItemStack(RTechContent.STEEL_UPGRADE_KIT.get())
            player.setItemInHand(InteractionHand.MAIN_HAND, kit)
            helper.useBlock(FURNACE_POS, player)

            helper.assertValueEqual(helper.getBlockEntity(FURNACE_POS, BatteryBlockEntity::class.java).tier, Tier.ONE, "tier")
            helper.assertValueEqual(kit.count, 1, "kit count")
            helper.succeed()
        },

        RTechGameTest("kit_raises_a_generator_to_80_fe_per_tick_keeping_its_energy", 60) { helper ->
            helper.place(RTechContent.COMBUSTION_GENERATOR, GENERATOR_POS)
            val generator = helper.getBlockEntity(GENERATOR_POS, CombustionGeneratorBlockEntity::class.java)
            generator.energy.set(1_000)
            val player = helper.makeMockPlayer(GameType.SURVIVAL)
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack(RTechContent.STEEL_UPGRADE_KIT.get()))
            helper.useBlock(GENERATOR_POS, player)
            helper.assertValueEqual(generator.tier, Tier.TWO, "tier after the kit")
            helper.assertValueEqual(generator.energy.stored, 1_000, "energy kept")
            helper.assertValueEqual(generator.energy.capacityAsInt, 40_000, "tier 2 buffer")
            helper.insert(GENERATOR_POS, Direction.UP, Items.COAL, ONE_COAL)

            helper.runAfterDelay(10) {
                val made = helper.energy(GENERATOR_POS, null).amountAsInt - 1_000
                helper.assertTrue(made in 720..800 && made % 80 == 0, "made $made FE after about 10 ticks of 80 FE/t")
                helper.succeed()
            }
        },

        RTechGameTest("breaking_a_machine_drops_tier_energy_and_inventory_and_placing_it_back_restores_them", 40) { helper ->
            helper.setBlock(FURNACE_POS.below(), Blocks.STONE)
            helper.place(RTechContent.ELECTRIC_FURNACE, FURNACE_POS, Tier.TWO)
            val furnace = helper.getBlockEntity(FURNACE_POS, ElectricFurnaceBlockEntity::class.java)
            furnace.energy.set(1_234)
            helper.insert(FURNACE_POS, Direction.UP, Items.RAW_COPPER, 5)

            helper.getLevel().destroyBlock(helper.absolutePos(FURNACE_POS), true)

            val drops = helper.getLevel()
                .getEntitiesOfClass(ItemEntity::class.java, helper.absoluteAABB(net.minecraft.world.phys.AABB(FURNACE_POS).inflate(3.0)))
                .map { it.item }
            val machine = drops.single { it.`is`(RTechContent.ELECTRIC_FURNACE.item.get()) }
            helper.assertValueEqual(machine.get(RTechComponents.TIER.get())!!, Tier.TWO, "dropped tier")
            helper.assertValueEqual(machine.get(RTechComponents.ENERGY.get())!!, 1_234, "dropped energy")
            helper.assertTrue(drops.any { it.`is`(Items.RAW_COPPER) && it.count == 5 }, "inventory dropped")

            val player = helper.makeMockPlayer(GameType.SURVIVAL)
            player.setItemInHand(InteractionHand.MAIN_HAND, machine)
            // placeAt clicks the block one step from its position along the face, here the stone below the furnace.
            helper.placeAt(player, machine, FURNACE_POS.below(2), Direction.UP)

            val placed = helper.getBlockEntity(FURNACE_POS, ElectricFurnaceBlockEntity::class.java)
            helper.assertValueEqual(placed.tier, Tier.TWO, "placed tier")
            helper.assertValueEqual(placed.energy.stored, 1_234, "placed energy")
            helper.succeed()
        },
    )

    private fun GameTestHelper.place(machine: RegisteredMachine<*>, pos: BlockPos, tier: Tier = Tier.ONE) =
        setBlock(pos, machine.block.get().defaultBlockState().setValue(MachineBlock.TIER, tier.number))

    private fun GameTestHelper.items(pos: BlockPos, side: Direction?): ResourceHandler<ItemResource>? =
        getLevel().getCapability(Capabilities.Item.BLOCK, absolutePos(pos), side)

    private fun GameTestHelper.energy(pos: BlockPos, side: Direction?) =
        requireNotNull(getLevel().getCapability(Capabilities.Energy.BLOCK, absolutePos(pos), side)) { "no energy handler at $pos" }

    private fun GameTestHelper.insert(pos: BlockPos, side: Direction, item: Item, count: Int): Int {
        val handler = items(pos, side) ?: return 0
        return Transaction.openRoot().use { tx -> handler.insert(ItemResource.of(item), count, tx).also { tx.commit() } }
    }

    private fun GameTestHelper.extract(pos: BlockPos, side: Direction, item: Item, count: Int): Int {
        val handler = items(pos, side) ?: return 0
        return Transaction.openRoot().use { tx -> handler.extract(ItemResource.of(item), count, tx).also { tx.commit() } }
    }

    /** Whether a slot of the handler on [side] of [pos] holds [item]. */
    private fun GameTestHelper.contains(pos: BlockPos, side: Direction, item: Item): Boolean {
        val handler = items(pos, side) ?: return false
        return (0 until handler.size()).any { handler.getResource(it).`is`(item) && handler.getAmountAsInt(it) > 0 }
    }

    private fun GameTestHelper.insertEnergy(pos: BlockPos, side: Direction?, amount: Int): Int =
        Transaction.openRoot().use { tx -> energy(pos, side).insert(amount, tx).also { tx.commit() } }

    private fun GameTestHelper.extractEnergy(pos: BlockPos, side: Direction?, amount: Int): Int =
        Transaction.openRoot().use { tx -> energy(pos, side).extract(amount, tx).also { tx.commit() } }
}
