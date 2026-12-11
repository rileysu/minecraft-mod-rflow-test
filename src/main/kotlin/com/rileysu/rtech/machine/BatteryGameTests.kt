package com.rileysu.rtech.machine

import com.rileysu.rtech.RTech
import com.rileysu.rtech.RTechComponents
import com.rileysu.rtech.RTechContent
import com.rileysu.rtech.RTechGameTest
import com.rileysu.rtech.RegisteredCable
import com.rileysu.rtech.RegisteredMachine
import com.rileysu.rtech.energy.EnergyNetworkEvents
import com.rileysu.rtech.material.Tier
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.RecipeManager
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.transfer.access.ItemAccess
import net.neoforged.neoforge.transfer.energy.ItemAccessEnergyHandler
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.transaction.Transaction

/**
 * In-world GameTests for Batteries. They move energy only through `Capabilities.Energy.BLOCK` and
 * `Capabilities.Item.BLOCK`, the interface other mods see (ADR 0008), and reach into a block entity only to seed
 * or read stored energy.
 */
object BatteryGameTests {
    private val BATTERY = BlockPos(0, 0, 0)
    private fun line(x: Int) = BlockPos(x, 0, 0)

    val ALL: List<RTechGameTest> = listOf(
        RTechGameTest("battery_holds_and_moves_energy_at_its_tier_limit_on_every_face", 40) { helper ->
            // One tier per tick: the limit is a budget per tick, so a second tier in the same tick would share it.
            fun check(tier: Tier, capacity: Int, limit: Int) {
                helper.place(RTechContent.BATTERY, BATTERY, tier)
                val battery = helper.battery(BATTERY)
                helper.assertValueEqual(battery.energy.capacityAsInt, capacity, "$tier capacity")
                (Direction.entries + null).forEach { side ->
                    battery.energy.set(capacity / 2)
                    helper.assertValueEqual(helper.insertEnergy(BATTERY, side, Int.MAX_VALUE), limit, "$tier insert on $side")
                    helper.assertValueEqual(helper.extractEnergy(BATTERY, side, Int.MAX_VALUE), limit, "$tier extract on $side")
                }
            }
            check(Tier.ONE, 100_000, 128)
            helper.runAfterDelay(1) {
                check(Tier.TWO, 400_000, 512)
                helper.succeed()
            }
        },

        RTechGameTest("battery_limit_counts_across_calls_in_one_tick_per_face_and_direction", 30) { helper ->
            helper.place(RTechContent.BATTERY, BATTERY)
            val battery = helper.battery(BATTERY)
            battery.energy.set(50_000)

            fun sum(call: () -> Int) = List(3) { call() }.sum()
            helper.assertValueEqual(sum { helper.insertEnergy(BATTERY, Direction.NORTH, 100) }, 128, "inserted on one face")
            helper.assertValueEqual(sum { helper.extractEnergy(BATTERY, Direction.NORTH, 100) }, 128, "extracted on one face")
            helper.assertValueEqual(helper.insertEnergy(BATTERY, Direction.SOUTH, 1_000), 128, "inserted on another face")

            helper.runAfterDelay(1) {
                helper.assertValueEqual(helper.insertEnergy(BATTERY, Direction.NORTH, 1_000), 128, "inserted next tick")
                helper.succeed()
            }
        },

        RTechGameTest("battery_never_pushes_into_a_neighbouring_machine", 60) { helper ->
            helper.place(RTechContent.BATTERY, BATTERY)
            helper.place(RTechContent.ELECTRIC_FURNACE, line(1))
            helper.battery(BATTERY).energy.set(50_000)

            helper.runAfterDelay(20) {
                helper.assertValueEqual(helper.furnaceEnergy(line(1)), 0, "furnace energy")
                helper.assertValueEqual(helper.battery(BATTERY).energy.stored, 50_000, "battery energy")
                helper.succeed()
            }
        },

        RTechGameTest("network_surplus_fills_a_battery", 60) { helper ->
            helper.place(RTechContent.BRONZE_CABLE, line(0))
            helper.place(RTechContent.BATTERY, line(1))
            helper.place(RTechContent.COMBUSTION_GENERATOR, BlockPos(0, 0, 1))
            helper.getBlockEntity(BlockPos(0, 0, 1), CombustionGeneratorBlockEntity::class.java)
                .inventory[CombustionGeneratorBlockEntity.FUEL] = ItemStack(Items.COAL)

            helper.runAfterDelay(20) {
                helper.assertTrue(helper.battery(line(1)).energy.stored > 0, "battery holds energy from surplus")
                helper.succeed()
            }
        },

        RTechGameTest("network_shortfall_draws_from_a_battery", 60) { helper ->
            helper.place(RTechContent.BRONZE_CABLE, line(0))
            helper.place(RTechContent.ELECTRIC_FURNACE, line(1))
            helper.place(RTechContent.BATTERY, line(-1))
            helper.battery(line(-1)).energy.set(5_000)

            helper.runAfterDelay(20) {
                val furnace = helper.furnaceEnergy(line(1))
                val battery = helper.battery(line(-1)).energy.stored
                helper.assertTrue(furnace > 0, "furnace was fed")
                helper.assertValueEqual(furnace + battery, 5_000, "energy kept by the network")
                helper.succeed()
            }
        },

        RTechGameTest("two_batteries_on_one_network_never_pass_energy_between_each_other", 80) { helper ->
            helper.place(RTechContent.BRONZE_CABLE, line(0))
            helper.place(RTechContent.BATTERY, line(1))
            helper.place(RTechContent.BATTERY, line(-1))
            helper.battery(line(1)).energy.set(50_000)

            helper.runAfterDelay(30) {
                helper.assertValueEqual(helper.battery(line(1)).energy.stored, 50_000, "full side")
                helper.assertValueEqual(helper.battery(line(-1)).energy.stored, 0, "empty side")
                helper.succeed()
            }
        },

        RTechGameTest("a_battery_with_its_inbound_budget_spent_is_still_storage_and_feeds_no_battery", 40) { helper ->
            helper.place(RTechContent.BRONZE_CABLE, line(0))
            helper.place(RTechContent.BATTERY, line(1))
            helper.place(RTechContent.BATTERY, line(-1))
            helper.battery(line(1)).energy.set(50_000)

            helper.runAfterDelay(2) {
                // Spends the inbound budget of the full Battery's cable face, then ticks the network in the same tick.
                helper.insertEnergy(line(1), Direction.WEST, Int.MAX_VALUE)
                EnergyNetworkEvents.networksOf(helper.getLevel()).tick()
                helper.assertValueEqual(helper.battery(line(-1)).energy.stored, 0, "empty side after the tick")
                helper.succeed()
            }
        },

        RTechGameTest("breaking_a_battery_drops_its_energy_and_placing_it_back_restores_it", 40) { helper ->
            helper.setBlock(BATTERY.below(), Blocks.STONE)
            helper.place(RTechContent.BATTERY, BATTERY, Tier.TWO)
            helper.battery(BATTERY).energy.set(77_777)

            helper.getLevel().destroyBlock(helper.absolutePos(BATTERY), true)

            val dropped = helper.getLevel()
                .getEntitiesOfClass(ItemEntity::class.java, helper.absoluteAABB(AABB(BATTERY).inflate(3.0)))
                .map { it.item }.single { it.`is`(RTechContent.BATTERY.item.get()) }
            helper.assertValueEqual(dropped.get(RTechComponents.ENERGY.get())!!, 77_777, "dropped energy")
            helper.assertValueEqual(dropped.get(RTechComponents.TIER.get())!!, Tier.TWO, "dropped tier")

            val player = helper.makeMockPlayer(GameType.SURVIVAL)
            player.setItemInHand(InteractionHand.MAIN_HAND, dropped)
            // placeAt clicks the block one step from its position along the face, here the stone below the battery.
            helper.placeAt(player, dropped, BATTERY.below(2), Direction.UP)
            helper.assertValueEqual(helper.battery(BATTERY).energy.stored, 77_777, "placed energy")
            helper.succeed()
        },

        // The `c:` ingot tags are empty until tier 1 content adds the ingots, so no ingredient matches in a GameTest:
        // this checks that the loaded recipe keeps the energy, and the committed recipe JSON holds the ingredients.
        RTechGameTest("battery_craft_up_recipe_is_loaded_and_keeps_the_energy_of_the_bronze_battery", 40) { helper ->
            val key = ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath(RTech.MOD_ID, "battery_craft_up"))
            val recipe = (helper.getLevel().recipeAccess() as RecipeManager).byKey(key)
                .orElseThrow { helper.assertionException("no battery_craft_up recipe") }.value() as BatteryCraftUpRecipe
            val bronze = ItemStack(RTechContent.BATTERY.item.get()).apply { set(RTechComponents.ENERGY.get(), 12_345) }
            val input = CraftingInput.of(3, 3, listOf(bronze) + List(4) { ItemStack(Items.REDSTONE) } + List(4) { ItemStack.EMPTY })

            val steel = recipe.assemble(input)
            helper.assertTrue(steel.`is`(RTechContent.BATTERY.item.get()), "Battery crafted")
            helper.assertValueEqual(steel.get(RTechComponents.TIER.get())!!, Tier.TWO, "crafted-up tier")
            helper.assertValueEqual(steel.get(RTechComponents.ENERGY.get())!!, 12_345, "kept energy")
            helper.succeed()
        },

        RTechGameTest("battery_charge_slot_fills_an_energy_item_and_refuses_others", 60) { helper ->
            helper.place(RTechContent.BATTERY, BATTERY)
            val battery = helper.battery(BATTERY)
            battery.energy.set(50_000)

            helper.assertValueEqual(helper.insertItem(BATTERY, Items.DIRT), 0, "item without energy")
            helper.assertValueEqual(helper.insertItem(BATTERY, GameTestEnergyItem.ITEM), 1, "energy item")

            helper.runAfterDelay(10) {
                val held = ItemAccess.forHandlerIndex(battery.inventory, BatteryBlockEntity.CHARGE)
                    .getCapability(Capabilities.Energy.ITEM)!!.amountAsInt
                helper.assertTrue(held in 1..1_280, "item holds $held FE after 10 ticks at 128 FE/t")
                helper.assertValueEqual(battery.energy.stored, 50_000 - held, "battery gave what the item took")
                helper.succeed()
            }
        },
    )

    private fun GameTestHelper.place(machine: RegisteredMachine<*>, pos: BlockPos, tier: Tier = Tier.ONE) =
        setBlock(pos, machine.block.get().defaultBlockState().setValue(MachineBlock.TIER, tier.number))

    private fun GameTestHelper.place(cable: RegisteredCable, pos: BlockPos) = setBlock(pos, cable.block.get().defaultBlockState())

    private fun GameTestHelper.battery(pos: BlockPos) = getBlockEntity(pos, BatteryBlockEntity::class.java)

    private fun GameTestHelper.furnaceEnergy(pos: BlockPos): Int =
        getBlockEntity(pos, ElectricFurnaceBlockEntity::class.java).energy.stored

    private fun GameTestHelper.energy(pos: BlockPos, side: Direction?) =
        requireNotNull(getLevel().getCapability(Capabilities.Energy.BLOCK, absolutePos(pos), side)) { "no energy handler at $pos" }

    private fun GameTestHelper.insertEnergy(pos: BlockPos, side: Direction?, amount: Int): Int =
        Transaction.openRoot().use { tx -> energy(pos, side).insert(amount, tx).also { tx.commit() } }

    private fun GameTestHelper.extractEnergy(pos: BlockPos, side: Direction?, amount: Int): Int =
        Transaction.openRoot().use { tx -> energy(pos, side).extract(amount, tx).also { tx.commit() } }

    /** Inserts one [item] from above through `Capabilities.Item.BLOCK` and returns how many went in. */
    private fun GameTestHelper.insertItem(pos: BlockPos, item: Item): Int {
        val handler = getLevel().getCapability(Capabilities.Item.BLOCK, absolutePos(pos), Direction.UP) ?: return 0
        return Transaction.openRoot().use { tx -> handler.insert(ItemResource.of(item), 1, tx).also { tx.commit() } }
    }
}

/**
 * An energy item for the charge slot GameTest: a stick that holds 10,000 FE. It is only registered when
 * RTech's GameTests are enabled, so it never reaches a player's game.
 */
@EventBusSubscriber(modid = RTech.MOD_ID)
internal object GameTestEnergyItem {
    val ITEM: Item = Items.STICK
    private const val CAPACITY = 10_000

    @SubscribeEvent
    fun registerCapabilities(event: RegisterCapabilitiesEvent) {
        if (System.getProperty("neoforge.enabledGameTestNamespaces")?.split(',')?.contains(RTech.MOD_ID) != true) return
        event.registerItem(Capabilities.Energy.ITEM, { _, access -> ItemAccessEnergyHandler(access, RTechComponents.ENERGY.get(), CAPACITY) }, ITEM)
    }
}
