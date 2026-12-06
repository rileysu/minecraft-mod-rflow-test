package com.rileysu.rtech.cable

import com.rileysu.rtech.RTech
import java.util.function.Consumer
import java.util.function.Supplier
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.FunctionGameTestInstance
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.gametest.framework.TestData
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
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
 * In-world GameTests for Energy networks (spec #48 test seams, ADR 0028): a generator feeding two
 * furnaces evenly through a cable, a Bronze endpoint capping a transfer at 128 FE/t, a mixed
 * Bronze/Steel network joining as one, and a network splitting when a cable is broken. Energy is
 * moved and read through [Capabilities.Energy.BLOCK]; registration runs on the `rtech` mod bus.
 */
@EventBusSubscriber(modid = RTech.MOD_ID)
class CableGameTests {

    companion object {
        private val EMPTY_ENVIRONMENT = Identifier.fromNamespaceAndPath(RTech.MOD_ID, "cable_empty")
        private val MINECRAFT_EMPTY = Identifier.withDefaultNamespace("empty")

        private data class CableTest(val id: Identifier, val fn: Consumer<GameTestHelper>)

        private val TESTS: List<CableTest> = listOf(
            CableTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "generator_feeds_two_furnaces_evenly"), Consumer(::generatorFeedsTwoFurnacesEvenly)),
            CableTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "bronze_endpoint_caps_at_128"), Consumer(::bronzeEndpointCapsAt128)),
            CableTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "mixed_bronze_steel_joins_as_one"), Consumer(::mixedBronzeSteelJoinsAsOne)),
            CableTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "network_splits_when_cable_broken"), Consumer(::networkSplitsWhenCableBroken)),
        )

        @JvmStatic
        @SubscribeEvent
        fun registerTestFunctions(event: RegisterEvent) {
            for (test in TESTS) {
                event.register(Registries.TEST_FUNCTION, test.id, Supplier { test.fn })
            }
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

        /** A Combustion Generator pushes through one cable into two furnaces, split evenly. */
        fun generatorFeedsTwoFurnacesEvenly(helper: GameTestHelper) {
            val generator = BlockPos(1, 1, 1)
            val cable = BlockPos(1, 1, 2)
            val furnaceA = BlockPos(0, 1, 2)
            val furnaceB = BlockPos(2, 1, 2)
            helper.setBlock(generator, RTech.COMBUSTION_GENERATOR_BLOCK.get().defaultBlockState())
            helper.setBlock(cable, RTech.BRONZE_CABLE_BLOCK.get().defaultBlockState())
            helper.setBlock(furnaceA, RTech.ELECTRIC_FURNACE_BLOCK.get().defaultBlockState())
            helper.setBlock(furnaceB, RTech.ELECTRIC_FURNACE_BLOCK.get().defaultBlockState())
            insertItem(helper, generator, net.minecraft.core.Direction.UP, Items.COAL, 1)
            helper.runAfterDelay(80) {
                val a = storedFe(helper, furnaceA)
                val b = storedFe(helper, furnaceB)
                helper.assertTrue(a > 0 && b > 0, "both furnaces should receive energy, a=$a b=$b")
                helper.assertTrue(a == b, "generator should feed both furnaces evenly, a=$a b=$b")
                helper.succeed()
            }
        }

        /** A single Bronze cable-to-block connection caps a transfer at 128 FE/t. */
        fun bronzeEndpointCapsAt128(helper: GameTestHelper) {
            val cable = BlockPos(1, 1, 1)
            val furnace = BlockPos(1, 1, 2)
            helper.setBlock(cable, RTech.BRONZE_CABLE_BLOCK.get().defaultBlockState())
            helper.setBlock(furnace, RTech.ELECTRIC_FURNACE_BLOCK.get().defaultBlockState())
            val moved = insertEnergy(helper, cable, net.minecraft.core.Direction.NORTH, 1_000)
            helper.assertTrue(moved == 128, "Bronze cable insert should cap at 128 FE/t, moved $moved")
            helper.assertTrue(storedFe(helper, furnace) == 128L, "furnace should receive exactly 128 FE, got ${storedFe(helper, furnace)}")
            helper.succeed()
        }

        /** A Bronze and a Steel cable touching form one network: energy crosses the tier boundary. */
        fun mixedBronzeSteelJoinsAsOne(helper: GameTestHelper) {
            val bronze = BlockPos(1, 1, 1)
            val steel = BlockPos(1, 1, 2)
            val furnace = BlockPos(1, 1, 3)
            helper.setBlock(bronze, RTech.BRONZE_CABLE_BLOCK.get().defaultBlockState())
            helper.setBlock(steel, RTech.STEEL_CABLE_BLOCK.get().defaultBlockState())
            helper.setBlock(furnace, RTech.ELECTRIC_FURNACE_BLOCK.get().defaultBlockState())
            // insert into the Bronze cable; the furnace on the far side of the Steel cable must receive it
            val moved = insertEnergy(helper, bronze, net.minecraft.core.Direction.NORTH, 100)
            helper.assertTrue(moved == 100, "100 FE should move through the joined network, moved $moved")
            helper.assertTrue(storedFe(helper, furnace) == 100L, "furnace past the Steel cable should get 100 FE, got ${storedFe(helper, furnace)}")
            helper.succeed()
        }

        /** Three cables in a line share as one; breaking the middle splits them into two networks. */
        fun networkSplitsWhenCableBroken(helper: GameTestHelper) {
            val cableA = BlockPos(1, 1, 1)
            val cableB = BlockPos(1, 1, 2)
            val cableC = BlockPos(1, 1, 3)
            val furnaceA = BlockPos(0, 1, 1)
            val furnaceC = BlockPos(2, 1, 3)
            helper.setBlock(cableA, RTech.BRONZE_CABLE_BLOCK.get().defaultBlockState())
            helper.setBlock(cableB, RTech.STEEL_CABLE_BLOCK.get().defaultBlockState())
            helper.setBlock(cableC, RTech.BRONZE_CABLE_BLOCK.get().defaultBlockState())
            helper.setBlock(furnaceA, RTech.ELECTRIC_FURNACE_BLOCK.get().defaultBlockState())
            helper.setBlock(furnaceC, RTech.ELECTRIC_FURNACE_BLOCK.get().defaultBlockState())
            // one network: 100 FE splits evenly across both furnaces
            insertEnergy(helper, cableA, net.minecraft.core.Direction.NORTH, 100)
            helper.assertTrue(storedFe(helper, furnaceA) == 50L, "furnace A should get 50 FE while joined, got ${storedFe(helper, furnaceA)}")
            helper.assertTrue(storedFe(helper, furnaceC) == 50L, "furnace C should get 50 FE while joined, got ${storedFe(helper, furnaceC)}")
            // break the middle cable -> two networks
            helper.level.destroyBlock(helper.absolutePos(cableB), false)
            insertEnergy(helper, cableA, net.minecraft.core.Direction.NORTH, 100)
            helper.assertTrue(storedFe(helper, furnaceA) == 150L, "furnace A should get the full 100 FE after split, got ${storedFe(helper, furnaceA)}")
            helper.assertTrue(storedFe(helper, furnaceC) == 50L, "furnace C must stay at 50 FE after split, got ${storedFe(helper, furnaceC)}")
            helper.succeed()
        }

        // ---- helpers ------------------------------------------------------------

        private fun insertItem(helper: GameTestHelper, pos: BlockPos, face: net.minecraft.core.Direction, item: net.minecraft.world.item.Item, count: Int) {
            val handler = helper.level.getCapability(Capabilities.Item.BLOCK, helper.absolutePos(pos), face)
            helper.assertTrue(handler != null, "no item capability at $pos face $face")
            Transaction.openRoot().use { tx ->
                handler!!.insert(ItemResource.of(ItemStack(item, count)), count, tx)
                tx.commit()
            }
        }

        /** Inserts [amount] FE into [pos]'s energy capability on [face]; returns FE actually moved. */
        private fun insertEnergy(helper: GameTestHelper, pos: BlockPos, face: net.minecraft.core.Direction, amount: Int): Int {
            val handler = energy(helper, pos, face)
            helper.assertTrue(handler != null, "no energy capability at $pos face $face")
            return Transaction.openRoot().use { tx ->
                val moved = handler!!.insert(amount, tx)
                tx.commit()
                moved
            }
        }

        private fun energy(helper: GameTestHelper, pos: BlockPos, face: net.minecraft.core.Direction): EnergyHandler? =
            helper.level.getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(pos), face)

        private fun storedFe(helper: GameTestHelper, pos: BlockPos): Long =
            energy(helper, pos, net.minecraft.core.Direction.UP)?.getAmountAsLong() ?: -1
    }
}