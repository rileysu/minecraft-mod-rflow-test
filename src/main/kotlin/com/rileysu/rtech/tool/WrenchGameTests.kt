package com.rileysu.rtech.tool

import com.rileysu.rtech.RTech
import com.rileysu.rtech.RTechContent
import com.rileysu.rtech.RTechGameTest
import com.rileysu.rtech.energy.CableBlock
import com.rileysu.rtech.energy.CableConnection
import com.rileysu.rtech.machine.CombustionGeneratorBlockEntity
import com.rileysu.rtech.machine.ElectricFurnaceBlockEntity
import com.rileysu.rtech.machine.MachineBlock
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.world.InteractionHand
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.RecipeManager
import net.minecraft.world.item.crafting.ShapedRecipe
import net.minecraft.world.level.GameType
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3

/** In-world GameTests for the Wrench. Energy is read only from the furnace buffer a network feeds. */
object WrenchGameTests {
    private val GENERATOR = BlockPos(0, 0, 0)
    private val CABLE = BlockPos(1, 0, 0)
    private val FURNACE = BlockPos(2, 0, 0)

    /** Ticks a placed cable waits before it has read its faces. */
    private const val SETTLE = 2L
    private const val FEED = 10L

    val ALL: List<RTechGameTest> = listOf(
        RTechGameTest("wrench_cuts_a_furnace_off_a_network_and_reenabling_restores_the_feed", 80) { helper ->
            helper.setBlock(GENERATOR, RTechContent.COMBUSTION_GENERATOR.block.get().defaultBlockState())
            helper.setBlock(CABLE, RTechContent.BRONZE_CABLE.block.get().defaultBlockState())
            helper.setBlock(FURNACE, RTechContent.ELECTRIC_FURNACE.block.get().defaultBlockState())
            helper.getBlockEntity(GENERATOR, CombustionGeneratorBlockEntity::class.java)
                .inventory.set(CombustionGeneratorBlockEntity.FUEL, ItemStack(Items.COAL, 4))
            fun face() = helper.getBlockState(CABLE).getValue(CableBlock.CONNECTIONS.getValue(Direction.EAST))

            var cutAt = 0
            helper.runAfterDelay(SETTLE) {
                helper.wrench(CABLE, Direction.EAST)
                cutAt = helper.stored()
                helper.assertValueEqual(face(), CableConnection.DISABLED, "face after the first use")
            }
            helper.runAfterDelay(SETTLE + FEED) {
                helper.assertValueEqual(helper.stored(), cutAt, "FE the cut-off furnace holds")
                helper.wrench(CABLE, Direction.EAST)
                helper.assertValueEqual(face(), CableConnection.ENDPOINT, "face after the second use")
            }
            helper.runAfterDelay(SETTLE + 2 * FEED) {
                helper.assertTrue(helper.stored() > cutAt, "the furnace is fed again")
                helper.succeed()
            }
        },

        RTechGameTest("wrench_turns_a_machine_to_a_new_facing", 20) { helper ->
            helper.setBlock(FURNACE, RTechContent.ELECTRIC_FURNACE.block.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH))
            helper.wrench(FURNACE, Direction.UP)
            helper.assertValueEqual(helper.getBlockState(FURNACE).getValue(MachineBlock.FACING), Direction.EAST, "facing after one use")
            helper.succeed()
        },

        RTechGameTest("wrench_recipe_takes_3_ingots_in_a_y", 20) { helper ->
            val key = ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath(RTech.MOD_ID, "wrench"))
            val recipe = (helper.getLevel().recipeAccess() as RecipeManager).byKey(key)
                .orElseThrow { helper.assertionException("no wrench recipe") }.value() as ShapedRecipe
            val ingots = recipe.pattern.ingredients().count { it.isPresent }
            helper.assertValueEqual(ingots, 3, "ingots in the Wrench recipe")
            helper.succeed()
        },
    )

    private fun GameTestHelper.stored(): Int = getBlockEntity(FURNACE, ElectricFurnaceBlockEntity::class.java).energy.stored

    /** Uses a Wrench on [face] of the block at [pos] as a survival player. */
    private fun GameTestHelper.wrench(pos: BlockPos, face: Direction) {
        val player = makeMockPlayer(GameType.SURVIVAL)
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack(RTechContent.WRENCH.get()))
        val target = absolutePos(pos)
        useBlock(pos, player, BlockHitResult(Vec3.atCenterOf(target).relative(face, 0.5), face, target, false))
    }
}
