package com.rileysu.rtech.battery

import com.rileysu.rtech.RTech
import com.rileysu.rtech.cable.CableTier
import com.rileysu.rtech.machine.MachineBlockEntity
import com.rileysu.rtech.material.Tier
import java.util.function.Consumer
import java.util.function.Supplier
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.FunctionGameTestInstance
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.gametest.framework.TestData
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Blocks
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.event.RegisterGameTestsEvent
import net.neoforged.neoforge.registries.RegisterEvent
import net.neoforged.neoforge.transfer.energy.EnergyHandler
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.transaction.Transaction

/**
 * In-world GameTests for Batteries (spec #48 test seams, ADR 0011, ADR 0023, ADR 0028): a network
 * with surplus fills a Battery, a network with a shortfall draws from it, two Batteries on one
 * network never pass energy between each other, and the charge slot fills an energy item. Energy
 * and items move through [Capabilities.Energy.BLOCK] / [Capabilities.Item.BLOCK]; registration runs
 * on the `rtech` mod bus.
 */
@EventBusSubscriber(modid = RTech.MOD_ID)
class BatteryGameTests {

    companion object {
        private val EMPTY_ENVIRONMENT = Identifier.fromNamespaceAndPath(RTech.MOD_ID, "battery_empty")
        private val MINECRAFT_EMPTY = Identifier.withDefaultNamespace("empty")

        private data class BatteryTest(val id: Identifier, val fn: Consumer<GameTestHelper>)

        private val TESTS: List<BatteryTest> = listOf(
            BatteryTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "battery_capacity_and_rate"), Consumer(::batteryCapacityAndRate)),
            BatteryTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "surplus_fills_battery"), Consumer(::surplusFillsBattery)),
            BatteryTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "shortfall_draws_from_battery"), Consumer(::shortfallDrawsFromBattery)),
            BatteryTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "two_batteries_never_pass_between_each_other"), Consumer(::twoBatteriesNeverPassBetweenEachOther)),
            BatteryTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "charge_slot_fills_energy_item"), Consumer(::chargeSlotFillsEnergyItem)),
            BatteryTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "battery_drop_keeps_energy_and_place_restores"), Consumer(::batteryDropKeepsEnergyAndPlaceRestores)),
            BatteryTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "craft_up_keeps_bronze_battery_energy"), Consumer(::craftUpKeepsBronzeBatteryEnergy)),
        )

        @JvmStatic
        @SubscribeEvent
        fun registerTestFunctions(event: RegisterEvent) {
            for (test in TESTS) event.register(Registries.TEST_FUNCTION, test.id, Supplier { test.fn })
        }

        @JvmStatic
        @SubscribeEvent
        fun registerGameTests(event: RegisterGameTestsEvent) {
            val environment = event.registerEnvironment(EMPTY_ENVIRONMENT)
            for (test in TESTS) {
                event.registerTest(
                    test.id,
                    FunctionGameTestInstance(
                        ResourceKey.create(Registries.TEST_FUNCTION, test.id),
                        TestData(environment, MINECRAFT_EMPTY, 2400, 1, true),
                    ),
                )
            }
        }

        // ---- tests --------------------------------------------------------------

        /** Bronze Battery holds 100,000 FE and caps insert/extract at 128 FE/t on every face. */
        fun batteryCapacityAndRate(helper: GameTestHelper) {
            val battery = BlockPos(1, 1, 1)
            helper.setBlock(battery, RTech.BRONZE_BATTERY_BLOCK.get().defaultBlockState())
            // insert far more than one rate; only 128 FE/t is accepted per call
            for (face in Direction.entries) {
                val e = energy(helper, battery, face)!!
                val accepted = insertEnergy(helper, battery, face, 1_000)
                helper.assertTrue(accepted == 128, "Battery accepts 128 FE/t on $face, accepted $accepted")
            }
            // 6 faces x 128 = 768 FE stored; buffer is 100,000
            helper.assertTrue(storedFe(helper, battery) == 768L, "Battery stored 768 FE, got ${storedFe(helper, battery)}")
            // extract is also capped at 128 FE/t
            val extracted = extractEnergy(helper, battery, Direction.UP, 1_000)
            helper.assertTrue(extracted == 128, "Battery extracts 128 FE/t, extracted $extracted")
            helper.assertTrue(storedFe(helper, battery) == 640L, "Battery stored 640 FE after extract, got ${storedFe(helper, battery)}")
            helper.succeed()
        }

        /** A network with surplus (a generator) fills a Battery through a cable. */
        fun surplusFillsBattery(helper: GameTestHelper) {
            val generator = BlockPos(1, 1, 1)
            val cable = BlockPos(1, 1, 2)
            val battery = BlockPos(1, 1, 3)
            helper.setBlock(generator, RTech.COMBUSTION_GENERATOR_BLOCK.get().defaultBlockState())
            helper.setBlock(cable, RTech.BRONZE_CABLE_BLOCK.get().defaultBlockState())
            helper.setBlock(battery, RTech.BRONZE_BATTERY_BLOCK.get().defaultBlockState())
            insertItem(helper, generator, Direction.UP, Items.COAL, 1)
            helper.runAfterDelay(80) {
                val fe = storedFe(helper, battery)
                helper.assertTrue(fe > 0, "surplus should fill the Battery, got $fe")
                helper.succeed()
            }
        }

        /** A network with a shortfall (a furnace) draws from a charged Battery through a cable. */
        fun shortfallDrawsFromBattery(helper: GameTestHelper) {
            val battery = BlockPos(1, 1, 1)
            val cable = BlockPos(1, 1, 2)
            val furnace = BlockPos(1, 1, 3)
            helper.setBlock(battery, RTech.BRONZE_BATTERY_BLOCK.get().defaultBlockState())
            helper.setBlock(cable, RTech.BRONZE_CABLE_BLOCK.get().defaultBlockState())
            helper.setBlock(furnace, RTech.ELECTRIC_FURNACE_BLOCK.get().defaultBlockState())
            // charge the battery directly (loop, since each insert is capped at 128 FE/t)
            chargeBattery(helper, battery, 10_000)
            helper.assertTrue(storedFe(helper, battery) == 10_000L, "battery charged, got ${storedFe(helper, battery)}")
            // the furnace has no recipe, but its buffer accepts energy: shortfall draws from the battery
            helper.runAfterDelay(5) {
                val batteryFe = storedFe(helper, battery)
                val furnaceFe = storedFe(helper, furnace)
                helper.assertTrue(furnaceFe > 0, "shortfall should draw from the Battery into the furnace, furnaceFE=$furnaceFe batteryFE=$batteryFe")
                helper.assertTrue(batteryFe < 10_000L, "Battery gave energy on shortfall, batteryFE=$batteryFe")
                helper.succeed()
            }
        }

        /** Two charged Batteries on one network never pass energy between each other (storage never feeds storage). */
        fun twoBatteriesNeverPassBetweenEachOther(helper: GameTestHelper) {
            val batteryA = BlockPos(1, 1, 1)
            val cable = BlockPos(1, 1, 2)
            val batteryB = BlockPos(1, 1, 3)
            helper.setBlock(batteryA, RTech.BRONZE_BATTERY_BLOCK.get().defaultBlockState())
            helper.setBlock(cable, RTech.BRONZE_CABLE_BLOCK.get().defaultBlockState())
            helper.setBlock(batteryB, RTech.BRONZE_BATTERY_BLOCK.get().defaultBlockState())
            // charge both directly so each is storage (both gives and takes); neither is a pure consumer
            chargeBattery(helper, batteryA, 5_000)
            chargeBattery(helper, batteryB, 3_000)
            val aBefore = storedFe(helper, batteryA)
            val bBefore = storedFe(helper, batteryB)
            helper.runAfterDelay(20) {
                // both are storage: storage never feeds storage, so neither changes
                helper.assertTrue(storedFe(helper, batteryA) == aBefore, "battery A unchanged, was $aBefore now ${storedFe(helper, batteryA)}")
                helper.assertTrue(storedFe(helper, batteryB) == bBefore, "battery B unchanged, was $bBefore now ${storedFe(helper, batteryB)}")
                helper.succeed()
            }
        }

        /** The charge slot fills an item exposing Capabilities.Energy.ITEM from the buffer (ADR 0023). */
        fun chargeSlotFillsEnergyItem(helper: GameTestHelper) {
            val battery = BlockPos(1, 1, 1)
            helper.setBlock(battery, RTech.BRONZE_BATTERY_BLOCK.get().defaultBlockState())
            // charge the battery
            chargeBattery(helper, battery, 10_000)
            // place an empty energy item in the charge slot through the item capability
            val itemHandler = helper.level.getCapability(Capabilities.Item.BLOCK, helper.absolutePos(battery), Direction.UP)!!
            val emptyTool = ItemResource.of(ItemStack(RTech.TEST_ENERGY_ITEM.get(), 1))
            Transaction.openRoot().use { tx -> itemHandler.insert(emptyTool, 1, tx); tx.commit() }
            val be = helper.getBlockEntity(battery, BatteryBlockEntity::class.java)
            helper.assertTrue(be.getItem(BatteryBlockEntity.CHARGE_SLOT).`is`(RTech.TEST_ENERGY_ITEM.get()), "test item in charge slot, got ${be.getItem(BatteryBlockEntity.CHARGE_SLOT)}")
            helper.assertTrue(itemCharge(helper, battery) == 0L, "tool starts empty, got ${itemCharge(helper, battery)}")
            helper.runAfterDelay(10) {
                val charged = itemCharge(helper, battery)
                val batteryFe = storedFe(helper, battery)
                helper.assertTrue(charged > 0, "charge slot should fill the energy item, got $charged; batteryFE=$batteryFe")
                helper.assertTrue(batteryFe < 10_000L, "battery gave energy to the item, got $batteryFe")
                helper.succeed()
            }
        }

        /** Breaking a Battery drops it with its stored energy; placing it back restores that energy. */
        fun batteryDropKeepsEnergyAndPlaceRestores(helper: GameTestHelper) {
            val pos = BlockPos(1, 1, 1)
            helper.setBlock(pos, RTech.BRONZE_BATTERY_BLOCK.get().defaultBlockState())
            val abs = helper.absolutePos(pos)
            val level = helper.level
            chargeBattery(helper, pos, 4_321)
            level.destroyBlock(abs, true)
            helper.runAfterDelay(2) {
                val drop = findDrop(helper, pos, RTech.BRONZE_BATTERY_ITEM.get())
                helper.assertTrue(drop != null, "battery should drop")
                helper.assertTrue(drop!!.get(RTech.ENERGY.get()) == 4_321, "drop keeps stored energy, got ${drop.get(RTech.ENERGY.get())}")
                // place back restores energy
                helper.setBlock(pos, RTech.BRONZE_BATTERY_BLOCK.get().defaultBlockState())
                val be = helper.getBlockEntity(pos, BatteryBlockEntity::class.java)
                be.applyComponentsFromItemStack(drop)
                helper.assertTrue(storedFe(helper, pos) == 4_321L, "placed back keeps energy, got ${storedFe(helper, pos)}")
                helper.succeed()
            }
        }

        /** Crafting a Bronze Battery up into a Steel Battery keeps the Bronze Battery's stored energy. */
        fun craftUpKeepsBronzeBatteryEnergy(helper: GameTestHelper) {
            val level = helper.level
            val recipes = level.recipeAccess()
            // a charged Bronze Battery: 4,321 FE stored
            val bronze = ItemStack(RTech.BRONZE_BATTERY_ITEM.get(), 1)
            bronze.set(RTech.ENERGY.get(), 4_321)
            val steel = ItemStack(RTech.STEEL_INGOT.get(), 4)
            val redstone = ItemStack(Items.REDSTONE, 4)
            val input = net.minecraft.world.item.crafting.CraftingInput.of(
                3, 3,
                listOf(bronze, steel, steel, steel, steel, redstone, redstone, redstone, redstone),
            )
            val recipe = recipes.getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, level)
            helper.assertTrue(recipe.isPresent, "Steel Battery craft-up recipe present")
            val result = recipe.get().value.assemble(input)
            helper.assertTrue(result.`is`(RTech.STEEL_BATTERY_ITEM.get()), "crafts a Steel Battery, got $result")
            helper.assertTrue(result.get(RTech.ENERGY.get()) == 4_321, "craft-up keeps stored energy, got ${result.get(RTech.ENERGY.get())}")
            helper.assertTrue(result.get(RTech.TIER.get()) == Tier.TWO, "result is tier two, got ${result.get(RTech.TIER.get())}")
            helper.succeed()
        }

        // ---- helpers ------------------------------------------------------------

        private fun insertItem(helper: GameTestHelper, pos: BlockPos, face: Direction, item: Item, count: Int) {
            val handler = helper.level.getCapability(Capabilities.Item.BLOCK, helper.absolutePos(pos), face)
            helper.assertTrue(handler != null, "no item capability at $pos face $face")
            Transaction.openRoot().use { tx ->
                handler!!.insert(ItemResource.of(ItemStack(item, count)), count, tx)
                tx.commit()
            }
        }

        /** Inserts [amount] FE into [pos]'s energy capability on [face]; returns FE actually moved. */
        private fun insertEnergy(helper: GameTestHelper, pos: BlockPos, face: Direction, amount: Int): Int {
            val handler = energy(helper, pos, face)
            helper.assertTrue(handler != null, "no energy capability at $pos face $face")
            return Transaction.openRoot().use { tx ->
                val moved = handler!!.insert(amount, tx)
                tx.commit()
                moved
            }
        }

        /** Fills [pos] with [amount] FE, looping since each insert is capped at the tier rate. */
        private fun chargeBattery(helper: GameTestHelper, pos: BlockPos, amount: Int) {
            var remaining = amount
            while (remaining > 0) {
                val moved = insertEnergy(helper, pos, Direction.UP, remaining)
                helper.assertTrue(moved > 0, "battery should accept energy, moved $moved")
                remaining -= moved
            }
        }

        /** Extracts [amount] FE from [pos]'s energy capability on [face]; returns FE actually moved. */
        private fun extractEnergy(helper: GameTestHelper, pos: BlockPos, face: Direction, amount: Int): Int {
            val handler = energy(helper, pos, face)
            helper.assertTrue(handler != null, "no energy capability at $pos face $face")
            return Transaction.openRoot().use { tx ->
                val moved = handler!!.extract(amount, tx)
                tx.commit()
                moved
            }
        }

        private fun energy(helper: GameTestHelper, pos: BlockPos, face: Direction): EnergyHandler? =
            helper.level.getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(pos), face)

        private fun storedFe(helper: GameTestHelper, pos: BlockPos): Long =
            energy(helper, pos, Direction.UP)?.getAmountAsLong() ?: -1

        /** The charge slot's energy item's stored FE, read through Capabilities.Energy.ITEM. */
        private fun itemCharge(helper: GameTestHelper, pos: BlockPos): Long {
            val be = helper.getBlockEntity(pos, BatteryBlockEntity::class.java)
            val stack = be.getItem(BatteryBlockEntity.CHARGE_SLOT)
            if (stack.isEmpty) return -1
            val e = net.neoforged.neoforge.transfer.access.ItemAccess.forStack(stack)
                .getCapability(Capabilities.Energy.ITEM) ?: return -1
            return e.getAmountAsLong()
        }

        private fun findDrop(helper: GameTestHelper, pos: BlockPos, item: Item): ItemStack? {
            val abs = helper.absolutePos(pos)
            val entities = helper.level.getEntitiesOfClass(
                net.minecraft.world.entity.item.ItemEntity::class.java,
                net.minecraft.world.phys.AABB(abs).inflate(2.0),
            )
            return entities.firstOrNull { it.item.`is`(item) }?.item
        }
    }
}