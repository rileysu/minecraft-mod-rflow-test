package com.rileysu.rtech.wrench

import com.rileysu.rtech.RTech
import com.rileysu.rtech.cable.CableConnection
import com.rileysu.rtech.cable.connection
import com.rileysu.rtech.machine.MachineBlock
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
import net.minecraft.world.InteractionHand
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.GameType
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.event.RegisterGameTestsEvent
import net.neoforged.neoforge.registries.RegisterEvent
import net.neoforged.neoforge.transfer.energy.EnergyHandler
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.transaction.Transaction

/**
 * In-world GameTests for the Wrench (spec #48 test seams, AC1/AC2/AC4): a disabled connection
 * cuts a furnace off its cable network and re-enabling restores the feed; using the Wrench on a
 * machine turns its `facing`. Energy moves and is read through [Capabilities.Energy.BLOCK], the
 * same interface other mods see (ADR 0008). Registered on the `rtech` mod event bus.
 */
@EventBusSubscriber(modid = RTech.MOD_ID)
class WrenchGameTests {

    companion object {
        private val EMPTY_ENVIRONMENT = Identifier.fromNamespaceAndPath(RTech.MOD_ID, "wrench_empty")
        private val MINECRAFT_EMPTY = Identifier.withDefaultNamespace("empty")

        private data class WrenchTest(val id: Identifier, val fn: Consumer<GameTestHelper>)

        private val TESTS: List<WrenchTest> = listOf(
            WrenchTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "wrench_disables_and_restores_cable_feed"), Consumer(::wrenchDisablesAndRestoresCableFeed)),
            WrenchTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "wrench_rotates_machine_facing"), Consumer(::wrenchRotatesMachineFacing)),
            WrenchTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "wrench_recipe_crafts"), Consumer(::wrenchRecipeCrafts)),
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

        // ---- tests (AC1 + AC4: disabled connection cuts a furnace off its network) --------

        /**
         * A generator feeds a furnace through one cable. The Wrench disables the cable's furnace
         * face, cutting the furnace off; a second Wrench use re-enables it and the feed returns.
         */
        fun wrenchDisablesAndRestoresCableFeed(helper: GameTestHelper) {
            val generator = BlockPos(1, 1, 1)
            val cable = BlockPos(1, 1, 2)
            val furnace = BlockPos(1, 1, 3)
            helper.setBlock(generator, RTech.COMBUSTION_GENERATOR_BLOCK.get().defaultBlockState())
            helper.setBlock(cable, RTech.BRONZE_CABLE_BLOCK.get().defaultBlockState())
            helper.setBlock(furnace, RTech.ELECTRIC_FURNACE_BLOCK.get().defaultBlockState())
            insertItem(helper, generator, Direction.UP, Items.COAL, 1)
            // let the generator feed the furnace while connected
            helper.runAfterDelay(80) {
                val fed = storedFe(helper, furnace)
                helper.assertTrue(fed > 0, "furnace should receive energy while connected, got $fed")
                // disable the cable face toward the furnace with the Wrench
                useWrench(helper, cable, Direction.SOUTH)
                helper.assertTrue(
                    helper.getBlockState(cable).connection(Direction.SOUTH) == CableConnection.DISABLED,
                    "cable face toward the furnace is disabled, got ${helper.getBlockState(cable).connection(Direction.SOUTH)}",
                )
                val atDisable = storedFe(helper, furnace)
                // run more ticks: the furnace must not gain energy while cut off
                helper.runAfterDelay(80) {
                    val afterCut = storedFe(helper, furnace)
                    helper.assertTrue(afterCut == atDisable, "furnace must not gain energy while cut off: was $atDisable now $afterCut")
                    // re-enable the face; the feed returns
                    useWrench(helper, cable, Direction.SOUTH)
                    helper.assertTrue(
                        helper.getBlockState(cable).connection(Direction.SOUTH) != CableConnection.DISABLED,
                        "cable face toward the furnace is re-enabled, got ${helper.getBlockState(cable).connection(Direction.SOUTH)}",
                    )
                    helper.runAfterDelay(80) {
                        val restored = storedFe(helper, furnace)
                        helper.assertTrue(restored > atDisable, "furnace should receive energy again after re-enable: was $atDisable now $restored")
                        helper.succeed()
                    }
                }
            }
        }

        // ---- tests (AC2: Wrench rotates a machine's facing) --------------------------

        /** Using the Wrench on a machine turns its `facing` one step clockwise, on the server. */
        fun wrenchRotatesMachineFacing(helper: GameTestHelper) {
            val furnace = BlockPos(1, 1, 1)
            helper.setBlock(furnace, RTech.ELECTRIC_FURNACE_BLOCK.get().defaultBlockState())
            val before = helper.getBlockState(furnace).getValue(MachineBlock.FACING)
            useWrench(helper, furnace, Direction.NORTH)
            val after = helper.getBlockState(furnace).getValue(MachineBlock.FACING)
            helper.assertTrue(after == before.clockWise, "facing should rotate clockwise: was $before now $after")
            helper.succeed()
        }

        // ---- tests (AC3 in-world: the Wrench recipe assembles) -----------------------

        /** The datagen Wrench recipe (3 Bronze Ingots in a Y) resolves and assembles in-world. */
        fun wrenchRecipeCrafts(helper: GameTestHelper) {
            val level = helper.level
            val recipes = level.recipeAccess()
            val bronze = ItemStack(RTech.BRONZE_INGOT.get(), 1)
            // Y: "B ", "BB", "B " in a 3x3 grid
            val input = net.minecraft.world.item.crafting.CraftingInput.of(
                3, 3,
                listOf(bronze, ItemStack.EMPTY, ItemStack.EMPTY, bronze, bronze, ItemStack.EMPTY, bronze, ItemStack.EMPTY, ItemStack.EMPTY),
            )
            val recipe = recipes.getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, level)
            helper.assertTrue(recipe.isPresent, "Wrench recipe present")
            val result = recipe.get().value.assemble(input)
            helper.assertTrue(result.`is`(RTech.WRENCH.get()), "Wrench from 3 Bronze Ingots in a Y, got $result")
            helper.succeed()
        }

        // ---- helpers ------------------------------------------------------------

        /** Uses the Wrench in [player]'s hand on [pos]'s [face], as a survival player would. */
        private fun useWrench(helper: GameTestHelper, pos: BlockPos, face: Direction) {
            val abs = helper.absolutePos(pos)
            val player = helper.makeMockPlayer(GameType.SURVIVAL)
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack(RTech.WRENCH.get(), 1))
            val hit = BlockHitResult(Vec3.atCenterOf(abs), face, abs, false)
            helper.useBlock(pos, player, hit)
        }

        private fun insertItem(helper: GameTestHelper, pos: BlockPos, face: Direction, item: Item, count: Int) {
            val handler = helper.level.getCapability(Capabilities.Item.BLOCK, helper.absolutePos(pos), face)
            helper.assertTrue(handler != null, "no item capability at $pos face $face")
            Transaction.openRoot().use { tx ->
                handler!!.insert(ItemResource.of(ItemStack(item, count)), count, tx)
                tx.commit()
            }
        }

        private fun energy(helper: GameTestHelper, pos: BlockPos, face: Direction): EnergyHandler? =
            helper.level.getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(pos), face)

        private fun storedFe(helper: GameTestHelper, pos: BlockPos): Long =
            energy(helper, pos, Direction.UP)?.getAmountAsLong() ?: -1
    }
}