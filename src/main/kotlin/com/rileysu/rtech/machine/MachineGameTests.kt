package com.rileysu.rtech.machine

import com.rileysu.rtech.RTech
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
import net.neoforged.neoforge.transfer.transaction.Transaction
import net.neoforged.neoforge.transfer.energy.EnergyHandler
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.ResourceHandler

/**
 * In-world GameTests for the machine base (spec #48 test seams, ADR 0007): place blocks, insert
 * items through [Capabilities.Item.BLOCK], run ticks, assert output items + stored FE through
 * [Capabilities.Energy.BLOCK]. Registered on the `rtech` mod event bus.
 */
@EventBusSubscriber(modid = RTech.MOD_ID)
class MachineGameTests {

    companion object {
        private val EMPTY_ENVIRONMENT = Identifier.fromNamespaceAndPath(RTech.MOD_ID, "machine_empty")
        private val MINECRAFT_EMPTY = Identifier.withDefaultNamespace("empty")

        private data class MachineTest(val id: Identifier, val fn: Consumer<GameTestHelper>)

        private val TESTS: List<MachineTest> = listOf(
            MachineTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "generator_powers_furnace"), Consumer(::generatorPowersFurnace)),
            MachineTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "combustion_generator_burns_coal"), Consumer(::combustionGeneratorBurnsCoal)),
            MachineTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "combustion_generator_32k_per_coal"), Consumer(::combustionGenerator32kPerCoal)),
            MachineTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "combustion_generator_pauses_full_buffer"), Consumer(::combustionGeneratorPausesFullBuffer)),
            MachineTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "electric_furnace_smelts"), Consumer(::electricFurnaceSmelts)),
            MachineTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "machine_drop_keeps_tier_and_energy"), Consumer(::machineDropKeepsTierAndEnergy)),
            MachineTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "machine_registration"), Consumer(::machineRegistration)),
            MachineTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "combustion_generator_never_accepts_energy"), Consumer(::combustionGeneratorNeverAcceptsEnergy)),
            MachineTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "electric_furnace_keeps_experience"), Consumer(::electricFurnaceKeepsExperience)),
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

        /** A Combustion Generator beside an Electric Furnace; coal + raw iron in; iron ingot out. */
        fun generatorPowersFurnace(helper: GameTestHelper) {
            val generator = BlockPos(1, 1, 1)
            val furnace = BlockPos(1, 1, 2)
            helper.setBlock(generator, RTech.COMBUSTION_GENERATOR_BLOCK.get().defaultBlockState())
            helper.setBlock(furnace, RTech.ELECTRIC_FURNACE_BLOCK.get().defaultBlockState())
            insertItem(helper, generator, Direction.UP, Items.COAL, 1)
            insertItem(helper, furnace, Direction.UP, Items.RAW_IRON, 1)
            helper.runAfterDelay(300) {
                val output = outputItem(helper, furnace)
                helper.assertTrue(
                    output.`is`(Items.IRON_INGOT) && output.count >= 1,
                    "expected iron ingot in electric furnace output, got $output; furnaceFE=${storedFe(helper, furnace)} genFE=${storedFe(helper, generator)}",
                )
                helper.succeed()
            }
        }

        /** One coal = 32,000 FE total (1600 burn ticks × 20 FE/t); drained continuously, buffer never pauses. */
        fun combustionGenerator32kPerCoal(helper: GameTestHelper) {
            val generator = BlockPos(1, 1, 1)
            helper.setBlock(generator, RTech.COMBUSTION_GENERATOR_BLOCK.get().defaultBlockState())
            insertItem(helper, generator, Direction.UP, Items.COAL, 1)
            val total = intArrayOf(0)
            helper.onEachTick {
                val e = energy(helper, generator, Direction.UP) ?: return@onEachTick
                total[0] += Transaction.openRoot().use { tx ->
                    val n = e.extract(Int.MAX_VALUE, tx); tx.commit(); n
                }
            }
            helper.runAfterDelay(1700) {
                helper.assertTrue(total[0] == 32_000, "one coal should yield 32,000 FE total, got ${total[0]}")
                helper.succeed()
            }
        }

        /** Tier-1 Combustion Generator burns coal, producing FE; buffer caps at 10,000. */
        fun combustionGeneratorBurnsCoal(helper: GameTestHelper) {
            val generator = BlockPos(1, 1, 1)
            helper.setBlock(generator, RTech.COMBUSTION_GENERATOR_BLOCK.get().defaultBlockState())
            insertItem(helper, generator, Direction.UP, Items.COAL, 1)
            helper.runAfterDelay(60) {
                val fe = storedFe(helper, generator)
                helper.assertTrue(fe > 0, "expected FE generated, got $fe")
                helper.succeed()
            }
        }

        /** Full buffer pauses without burning fuel: FE stays 10,000 and no fuel is consumed while full. */
        fun combustionGeneratorPausesFullBuffer(helper: GameTestHelper) {
            val generator = BlockPos(1, 1, 1)
            helper.setBlock(generator, RTech.COMBUSTION_GENERATOR_BLOCK.get().defaultBlockState())
            insertItem(helper, generator, Direction.UP, Items.COAL, 4) // 4 coal, no adjacent consumer
            helper.runAfterDelay(600) {
                // buffer full now (4 coal is far more than 10,000 FE worth once burning stops)
                helper.assertTrue(storedFe(helper, generator) == 10_000L, "buffer should fill to 10,000, got ${storedFe(helper, generator)}")
                val fuelWhenFull = fuelCount(helper, generator)
                helper.runAfterDelay(50) {
                    helper.assertTrue(storedFe(helper, generator) == 10_000L, "buffer should stay 10,000 while full, got ${storedFe(helper, generator)}")
                    helper.assertTrue(fuelCount(helper, generator) == fuelWhenFull, "fuel must not be consumed while buffer full: was $fuelWhenFull now ${fuelCount(helper, generator)}")
                    helper.succeed()
                }
            }
        }

        /** Tier-1 Electric Furnace smelts a vanilla smelting recipe on FE; accepts energy, never gives. */
        fun electricFurnaceSmelts(helper: GameTestHelper) {
            val furnace = BlockPos(1, 1, 1)
            helper.setBlock(furnace, RTech.ELECTRIC_FURNACE_BLOCK.get().defaultBlockState())
            // power it through the energy capability on a side face
            val energy = energy(helper, furnace, Direction.NORTH)!!
            Transaction.openRoot().use { tx ->
                energy.insert(10_000, tx)
                tx.commit()
            }
            helper.assertTrue(storedFe(helper, furnace) == 10_000L, "furnace should accept 10,000 FE on any face, got ${storedFe(helper, furnace)}")
            insertItem(helper, furnace, Direction.UP, Items.RAW_IRON, 1)
            helper.runAfterDelay(220) {
                val output = outputItem(helper, furnace)
                helper.assertTrue(output.`is`(Items.IRON_INGOT), "expected iron ingot, got $output")
                // never gives energy
                val extracted = Transaction.openRoot().use { tx ->
                    val n = energy.extract(1, tx)
                    tx.commit()
                    n
                }
                helper.assertTrue(extracted == 0, "furnace must never give energy, extracted $extracted")
                helper.succeed()
            }
        }

        /** Breaking drops the machine with tier + stored energy; inventory drops; placing restores both. */
        fun machineDropKeepsTierAndEnergy(helper: GameTestHelper) {
            val pos = BlockPos(1, 1, 1)
            val state = RTech.ELECTRIC_FURNACE_BLOCK.get().defaultBlockState().setValue(MachineBlock.TIER, Tier.ONE)
            helper.setBlock(pos, state)
            val abs = helper.absolutePos(pos)
            val level = helper.level
            val energy = energy(helper, pos, Direction.UP)!!
            Transaction.openRoot().use { tx -> energy.insert(4_321, tx); tx.commit() }
            // add an inventory item to verify separate dropping
            insertItem(helper, pos, Direction.UP, Items.RAW_IRON, 1)
            level.destroyBlock(abs, true)
            // machine dropped with rtech:tier + rtech:energy components
            helper.runAfterDelay(2) {
                val machineDrop = findDrop(helper, pos, RTech.ELECTRIC_FURNACE_ITEM.get())
                helper.assertTrue(machineDrop != null, "machine should drop")
                helper.assertTrue(machineDrop!!.get(RTech.TIER.get()) == Tier.ONE, "drop keeps tier, got ${machineDrop.get(RTech.TIER.get())}")
                helper.assertTrue(machineDrop.get(RTech.ENERGY.get()) == 4_321, "drop keeps stored energy, got ${machineDrop.get(RTech.ENERGY.get())}")
                helper.assertItemEntityPresent(Items.RAW_IRON, pos, 2.0)
                // place back restores tier + energy
                helper.setBlock(pos, RTech.ELECTRIC_FURNACE_BLOCK.get().defaultBlockState())
                val be = helper.getBlockEntity(pos, MachineBlockEntity::class.java)
                // apply components from the dropped item
                be.applyComponentsFromItemStack(machineDrop)
                helper.assertTrue(be.tier == Tier.ONE, "placed back keeps tier")
                helper.assertTrue(storedFe(helper, pos) == 4_321L, "placed back keeps energy, got ${storedFe(helper, pos)}")
                helper.succeed()
            }
        }

        /** Registered machine: `tier` + `facing` blockstates, `rtech:tier` item component, tier name. */
        fun machineRegistration(helper: GameTestHelper) {
            val pos = BlockPos(1, 1, 1)
            helper.setBlock(pos, RTech.ELECTRIC_FURNACE_BLOCK.get().defaultBlockState())
            val state = helper.getBlockState(pos)
            helper.assertTrue(state.getProperties().any { it.getName() == "tier" }, "tier blockstate present")
            helper.assertTrue(state.getProperties().any { it.getName() == "facing" }, "facing blockstate present")
            helper.assertTrue(state.getValue(MachineBlock.TIER) == Tier.ONE, "tier one default")
            val item = RTech.ELECTRIC_FURNACE_ITEM.get().defaultInstance
            helper.assertTrue(item.get(RTech.TIER.get()) == Tier.ONE, "rtech:tier component present + default")
            helper.assertTrue(item.hoverName.string == "Bronze Electric Furnace", "name ${item.hoverName.string}")
            helper.assertTrue(RTech.ELECTRIC_FURNACE_BLOCK.get().machine.id == "electric_furnace", "machine catalogue id")
            helper.succeed()
        }

        /** A generator never accepts energy: insert returns 0 on every face. */
        fun combustionGeneratorNeverAcceptsEnergy(helper: GameTestHelper) {
            val generator = BlockPos(1, 1, 1)
            helper.setBlock(generator, RTech.COMBUSTION_GENERATOR_BLOCK.get().defaultBlockState())
            for (face in Direction.entries) {
                val e = energy(helper, generator, face) ?: continue
                val accepted = Transaction.openRoot().use { tx -> val n = e.insert(100, tx); tx.commit(); n }
                helper.assertTrue(accepted == 0, "generator must not accept energy on $face, accepted $accepted")
            }
            helper.assertTrue(storedFe(helper, generator) == 0L, "generator FE unchanged")
            helper.succeed()
        }

        /** Electric furnace keeps recipe experience until output is taken, then pops it. */
        fun electricFurnaceKeepsExperience(helper: GameTestHelper) {
            val furnace = BlockPos(1, 1, 1)
            helper.setBlock(furnace, RTech.ELECTRIC_FURNACE_BLOCK.get().defaultBlockState())
            val be = helper.getBlockEntity(furnace, ElectricFurnaceBlockEntity::class.java)
            energy(helper, furnace, Direction.NORTH)!!.let { e -> Transaction.openRoot().use { tx -> e.insert(10_000, tx); tx.commit() } }
            insertItem(helper, furnace, Direction.UP, Items.RAW_IRON, 1)
            helper.runAfterDelay(220) {
                helper.assertTrue(be.recipesUsed.isNotEmpty(), "recipe experience kept until output taken; recipesUsed=${be.recipesUsed}")
                val out = helper.level.getCapability(Capabilities.Item.BLOCK, helper.absolutePos(furnace), Direction.DOWN)!!
                val res = out.getResource(0)
                Transaction.openRoot().use { tx -> out.extract(0, res, 1, tx); tx.commit() }
                helper.assertTrue(be.recipesUsed.isEmpty(), "experience popped once output taken; recipesUsed=${be.recipesUsed}")
                helper.succeed()
            }
        }

        // ---- capability helpers -------------------------------------------------

        private fun insertItem(helper: GameTestHelper, pos: BlockPos, face: Direction, item: Item, count: Int) {
            val handler = helper.level.getCapability(Capabilities.Item.BLOCK, helper.absolutePos(pos), face)
            helper.assertTrue(handler != null, "no item capability at $pos face $face")
            Transaction.openRoot().use { tx ->
                handler!!.insert(ItemResource.of(ItemStack(item, count)), count, tx)
                tx.commit()
            }
        }

        private fun outputItem(helper: GameTestHelper, pos: BlockPos): ItemStack {
            val handler: ResourceHandler<ItemResource>? = helper.level.getCapability(Capabilities.Item.BLOCK, helper.absolutePos(pos), Direction.DOWN)
            if (handler == null || handler.size() == 0) return ItemStack.EMPTY
            return handler.getResource(0).toStack(handler.getAmountAsInt(0))
        }

        private fun fuelCount(helper: GameTestHelper, pos: BlockPos): Int {
            val handler = helper.level.getCapability(Capabilities.Item.BLOCK, helper.absolutePos(pos), Direction.UP) ?: return 0
            if (handler.size() == 0) return 0
            return handler.getAmountAsInt(0)
        }

        private fun energy(helper: GameTestHelper, pos: BlockPos, face: Direction): EnergyHandler? =
            helper.level.getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(pos), face)

        private fun storedFe(helper: GameTestHelper, pos: BlockPos): Long = energy(helper, pos, Direction.UP)?.getAmountAsLong() ?: -1

        private fun findDrop(helper: GameTestHelper, pos: BlockPos, item: Item): ItemStack? {
            val abs = helper.absolutePos(pos)
            val entities = helper.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity::class.java, net.minecraft.world.phys.AABB(abs).inflate(2.0))
            return entities.firstOrNull { it.item.`is`(item) }?.item
        }
    }
}
