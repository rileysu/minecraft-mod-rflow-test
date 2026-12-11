package com.rileysu.rtech.energy

import com.rileysu.rtech.RTechContent
import com.rileysu.rtech.RTechGameTest
import com.rileysu.rtech.RegisteredCable
import com.rileysu.rtech.RegisteredMachine
import com.rileysu.rtech.machine.CombustionGeneratorBlockEntity
import com.rileysu.rtech.machine.ElectricFurnaceBlockEntity
import com.rileysu.rtech.machine.MachineBlock
import com.rileysu.rtech.material.Tier
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.transfer.transaction.Transaction

/**
 * In-world GameTests for cables and Energy networks. They move energy only through `Capabilities.Energy.BLOCK`,
 * the interface other mods see (ADR 0008), and reach into a block entity only to seed or read stored energy.
 */
object CableGameTests {
    private fun line(x: Int) = BlockPos(x, 0, 0)

    /** Ticks a placed cable waits before it has read its faces. */
    private const val SETTLE = 2L

    /** A block coordinate, a multiple of 16, far from every test structure. */
    private const val FAR_CHUNK_BLOCK = 160_000

    val ALL: List<RTechGameTest> = listOf(
        RTechGameTest("generator_feeds_two_furnaces_evenly_through_a_cable", 60) { helper ->
            helper.place(RTechContent.BRONZE_CABLE, line(0))
            helper.place(RTechContent.ELECTRIC_FURNACE, line(1))
            helper.place(RTechContent.ELECTRIC_FURNACE, line(-1))
            helper.place(RTechContent.COMBUSTION_GENERATOR, BlockPos(0, 0, 1))
            helper.insertCoal(BlockPos(0, 0, 1))

            helper.runAfterDelay(10) {
                val right = helper.stored(line(1))
                val left = helper.stored(line(-1))
                helper.assertTrue(right > 0 && kotlin.math.abs(right - left) <= 1, "furnaces hold $left and $right FE")
                helper.succeed()
            }
        },

        RTechGameTest("bronze_cable_caps_a_transfer_to_a_block_at_128_fe_per_tick", 20) { helper ->
            helper.place(RTechContent.BRONZE_CABLE, line(0))
            helper.place(RTechContent.ELECTRIC_FURNACE, line(1), Tier.TWO)

            helper.assertValueEqual(helper.insertEnergy(line(0), 1_000), 128, "FE a Bronze Cable passed on")
            helper.assertValueEqual(helper.stored(line(1)), 128, "FE the furnace holds")
            helper.succeed()
        },

        RTechGameTest("steel_cable_caps_a_transfer_to_a_block_at_512_fe_per_tick", 20) { helper ->
            helper.place(RTechContent.STEEL_CABLE, line(0))
            helper.place(RTechContent.ELECTRIC_FURNACE, line(1), Tier.TWO)

            helper.assertValueEqual(helper.insertEnergy(line(0), 1_000), 512, "FE a Steel Cable passed on")
            helper.succeed()
        },

        RTechGameTest("a_cable_connection_moves_at_most_its_cap_across_several_calls_in_one_tick", 30) { helper ->
            helper.place(RTechContent.BRONZE_CABLE, line(0))
            helper.place(RTechContent.ELECTRIC_FURNACE, line(1), Tier.TWO)

            val first = helper.insertEnergy(line(0), 100)
            val second = helper.insertEnergy(line(0), 100)
            val third = helper.insertEnergy(line(0), 100)
            helper.assertValueEqual(first + second + third, 128, "FE one Bronze connection passed on in one tick")
            helper.assertValueEqual(helper.stored(line(1)), 128, "FE the furnace holds")

            helper.runAfterDelay(1) {
                helper.assertValueEqual(helper.insertEnergy(line(0), 1_000), 128, "FE passed on the next tick")
                helper.succeed()
            }
        },

        RTechGameTest("a_block_pushing_into_a_cable_is_capped_by_the_cable_tier_on_its_own_face", 30) { helper ->
            helper.place(RTechContent.BRONZE_CABLE, line(0))
            listOf(line(1), line(-1), BlockPos(0, 0, 1), BlockPos(0, 0, -1)).forEach {
                helper.place(RTechContent.ELECTRIC_FURNACE, it, Tier.TWO)
            }

            helper.runAfterDelay(SETTLE) {
                val first = helper.insertEnergy(line(0), 1_000, Direction.UP)
                val second = helper.insertEnergy(line(0), 1_000, Direction.UP)
                helper.assertValueEqual(first, 128, "FE one pusher face passed through a Bronze Cable")
                helper.assertValueEqual(second, 0, "FE the same face passed on after its tick budget was spent")
                helper.assertValueEqual(helper.insertEnergy(line(0), 1_000, Direction.DOWN), 128, "FE a second pusher face passed")
                helper.succeed()
            }
        },

        RTechGameTest("a_push_into_a_cable_with_no_face_shares_one_budget_at_the_cable_tier", 30) { helper ->
            helper.place(RTechContent.BRONZE_CABLE, line(0))
            listOf(line(1), line(-1), BlockPos(0, 0, 1), BlockPos(0, 0, -1)).forEach {
                helper.place(RTechContent.ELECTRIC_FURNACE, it, Tier.TWO)
            }

            helper.runAfterDelay(SETTLE) {
                helper.assertValueEqual(helper.insertEnergy(line(0), 1_000), 128, "FE a faceless push passed")
                helper.assertValueEqual(helper.insertEnergy(line(0), 1_000), 0, "FE a second faceless push passed")
                helper.succeed()
            }
        },

        RTechGameTest("a_network_does_not_load_the_chunk_next_to_a_cable_at_a_chunk_edge", 20) { helper ->
            val level = helper.getLevel()
            // Loads one far away chunk from its middle, then puts the cable on the chunk's own east edge, whose east
            // neighbour is a chunk nothing has loaded. The cable is set on the chunk itself so that placing it loads nothing.
            val chunk = level.getChunk(BlockPos(FAR_CHUNK_BLOCK + 8, 64, FAR_CHUNK_BLOCK + 8))
            val edge = BlockPos(FAR_CHUNK_BLOCK + 15, 64, FAR_CHUNK_BLOCK)
            chunk.setBlockState(
                edge,
                RTechContent.BRONZE_CABLE.block.get().defaultBlockState()
                    .setValue(CableBlock.CONNECTIONS.getValue(Direction.EAST), CableConnection.ENDPOINT),
                0,
            )
            EnergyNetworkEvents.networksOf(level).changed(edge)
            helper.assertTrue(!level.hasChunkAt(edge.east()), "the chunk east of the edge starts unloaded")

            val handler = requireNotNull(level.getCapability(Capabilities.Energy.BLOCK, edge, null)) { "no energy handler" }
            Transaction.openRoot().use { tx -> handler.insert(1_000, tx) }
            helper.assertTrue(!level.hasChunkAt(edge.east()), "the chunk east of the edge was loaded by the network")
            chunk.setBlockState(edge, Blocks.AIR.defaultBlockState(), 0)
            EnergyNetworkEvents.networksOf(level).changed(edge)
            helper.succeed()
        },

        RTechGameTest("cables_do_not_occlude_neighbouring_faces_as_full_cubes", 10) { helper ->
            listOf(RTechContent.BRONZE_CABLE, RTechContent.STEEL_CABLE).forEach { cable ->
                helper.assertTrue(!cable.block.get().defaultBlockState().canOcclude(), "${cable.tier} cable occludes")
            }
            helper.succeed()
        },

        RTechGameTest("cables_give_no_energy_and_pass_none_on_without_a_consumer", 20) { helper ->
            helper.place(RTechContent.BRONZE_CABLE, line(0))

            helper.assertValueEqual(helper.insertEnergy(line(0), 1_000), 0, "FE passed on with nothing to take it")
            helper.assertValueEqual(helper.extractEnergy(line(0), 1_000), 0, "FE a cable gave")
            helper.succeed()
        },

        RTechGameTest("a_mixed_bronze_and_steel_network_joins_as_one", 60) { helper ->
            helper.place(RTechContent.COMBUSTION_GENERATOR, line(0))
            helper.place(RTechContent.BRONZE_CABLE, line(1))
            helper.place(RTechContent.STEEL_CABLE, line(2))
            helper.place(RTechContent.ELECTRIC_FURNACE, line(3))
            helper.insertCoal(line(0))

            helper.runAfterDelay(SETTLE) {
                val networks = EnergyNetworkEvents.networksOf(helper.getLevel())
                helper.assertTrue(
                    networks.networkAt(helper.absolutePos(line(1))) === networks.networkAt(helper.absolutePos(line(2))),
                    "Bronze and Steel Cable share a network",
                )
            }
            helper.runAfterDelay(SETTLE + 10L) {
                helper.assertTrue(helper.stored(line(3)) > 0, "the furnace is powered across both tiers")
                helper.succeed()
            }
        },

        RTechGameTest("a_network_splits_when_a_cable_is_broken", 80) { helper ->
            helper.place(RTechContent.COMBUSTION_GENERATOR, line(0))
            (1..3).forEach { helper.place(RTechContent.BRONZE_CABLE, line(it)) }
            helper.place(RTechContent.ELECTRIC_FURNACE, line(4))
            helper.insertCoal(line(0))
            val networks = EnergyNetworkEvents.networksOf(helper.getLevel())
            fun networkAt(x: Int) = networks.networkAt(helper.absolutePos(line(x)))

            helper.runAfterDelay(SETTLE + 10L) {
                helper.assertTrue(networkAt(1) === networkAt(3), "one network before the break")
                val before = helper.stored(line(4))
                helper.assertTrue(before > 0, "the furnace is powered before the break")
                helper.setBlock(line(2), Blocks.AIR)
                helper.assertTrue(networkAt(1) !== networkAt(3), "two networks after the break")
                helper.assertTrue(networkAt(2) == null, "no network where the cable was")

                helper.runAfterDelay(10) {
                    helper.assertValueEqual(helper.stored(line(4)), before, "FE the furnace holds after the break")
                    helper.succeed()
                }
            }
        },

        RTechGameTest("cable_faces_hold_none_cable_or_endpoint_and_follow_neighbours", 40) { helper ->
            helper.place(RTechContent.BRONZE_CABLE, line(0))
            helper.place(RTechContent.STEEL_CABLE, line(1))
            helper.place(RTechContent.ELECTRIC_FURNACE, line(-1))
            fun face(x: Int, direction: Direction) =
                helper.getBlockState(line(x)).getValue(CableBlock.CONNECTIONS.getValue(direction))

            helper.runAfterDelay(SETTLE) {
                helper.assertValueEqual(face(0, Direction.WEST), CableConnection.ENDPOINT, "west of the Bronze Cable")
                helper.assertValueEqual(face(0, Direction.EAST), CableConnection.CABLE, "east of the Bronze Cable")
                helper.assertValueEqual(face(1, Direction.WEST), CableConnection.CABLE, "west of the Steel Cable")
                helper.assertValueEqual(face(0, Direction.UP), CableConnection.NONE, "above the Bronze Cable")

                helper.setBlock(line(-1), Blocks.AIR)
                helper.assertValueEqual(face(0, Direction.WEST), CableConnection.NONE, "west after the furnace is gone")
                helper.succeed()
            }
        },
    )

    private fun GameTestHelper.place(cable: RegisteredCable, pos: BlockPos) = setBlock(pos, cable.block.get().defaultBlockState())

    private fun GameTestHelper.place(machine: RegisteredMachine<*>, pos: BlockPos, tier: Tier = Tier.ONE) =
        setBlock(pos, machine.block.get().defaultBlockState().setValue(MachineBlock.TIER, tier.number))

    private fun GameTestHelper.insertCoal(pos: BlockPos) {
        val generator = getBlockEntity(pos, CombustionGeneratorBlockEntity::class.java)
        generator.inventory.set(CombustionGeneratorBlockEntity.FUEL, ItemStack(Items.COAL))
    }

    /** FE a furnace at [pos] holds. */
    private fun GameTestHelper.stored(pos: BlockPos): Int = getBlockEntity(pos, ElectricFurnaceBlockEntity::class.java).energy.stored

    private fun GameTestHelper.handler(pos: BlockPos, side: Direction? = null) =
        requireNotNull(getLevel().getCapability(Capabilities.Energy.BLOCK, absolutePos(pos), side)) { "no energy handler at $pos" }

    private fun GameTestHelper.insertEnergy(pos: BlockPos, amount: Int, side: Direction? = null): Int =
        Transaction.openRoot().use { tx -> handler(pos, side).insert(amount, tx).also { tx.commit() } }

    private fun GameTestHelper.extractEnergy(pos: BlockPos, amount: Int): Int =
        Transaction.openRoot().use { tx -> handler(pos).extract(amount, tx).also { tx.commit() } }
}
