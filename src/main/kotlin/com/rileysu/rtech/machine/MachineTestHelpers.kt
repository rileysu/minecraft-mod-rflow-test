package com.rileysu.rtech.machine

import com.rileysu.rtech.RegisteredMachine
import com.rileysu.rtech.material.Tier
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.RecipeType
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.transaction.Transaction

/*
 * What the machine GameTests share. They read and write only through `Capabilities.Energy.BLOCK` and
 * `Capabilities.Item.BLOCK`, the interface other mods see (ADR 0008).
 */

internal fun GameTestHelper.place(machine: RegisteredMachine<*>, pos: BlockPos, tier: Tier = Tier.ONE) =
    setBlock(pos, machine.block.get().defaultBlockState().setValue(MachineBlock.TIER, tier.number))

internal fun GameTestHelper.items(pos: BlockPos, side: Direction?): ResourceHandler<ItemResource>? =
    getLevel().getCapability(Capabilities.Item.BLOCK, absolutePos(pos), side)

internal fun GameTestHelper.energy(pos: BlockPos, side: Direction?) =
    requireNotNull(getLevel().getCapability(Capabilities.Energy.BLOCK, absolutePos(pos), side)) { "no energy handler at $pos" }

internal fun GameTestHelper.insert(pos: BlockPos, side: Direction, item: Item, count: Int): Int {
    val handler = items(pos, side) ?: return 0
    return Transaction.openRoot().use { tx -> handler.insert(ItemResource.of(item), count, tx).also { tx.commit() } }
}

internal fun GameTestHelper.extract(pos: BlockPos, side: Direction, item: Item, count: Int): Int {
    val handler = items(pos, side) ?: return 0
    return Transaction.openRoot().use { tx -> handler.extract(ItemResource.of(item), count, tx).also { tx.commit() } }
}

/** Whether a slot of the handler on [side] of [pos] holds [item]. */
internal fun GameTestHelper.contains(pos: BlockPos, side: Direction, item: Item): Boolean = count(pos, side, item) > 0

/** How many [item] the handler on [side] of [pos] holds across its slots. */
internal fun GameTestHelper.count(pos: BlockPos, side: Direction, item: Item): Int {
    val handler = items(pos, side) ?: return 0
    return (0 until handler.size()).filter { handler.getResource(it).`is`(item) }.sumOf { handler.getAmountAsInt(it) }
}

internal fun GameTestHelper.insertEnergy(pos: BlockPos, side: Direction?, amount: Int): Int =
    Transaction.openRoot().use { tx -> energy(pos, side).insert(amount, tx).also { tx.commit() } }

internal fun GameTestHelper.extractEnergy(pos: BlockPos, side: Direction?, amount: Int): Int =
    Transaction.openRoot().use { tx -> energy(pos, side).extract(amount, tx).also { tx.commit() } }

/** What the crafting grid makes from [stacks] laid out from the top left of a 3x3 grid. */
internal fun GameTestHelper.craft(stacks: List<ItemStack>): ItemStack {
    val grid = stacks + List(CRAFTING_SLOTS - stacks.size) { ItemStack.EMPTY }
    val input = CraftingInput.of(CRAFTING_SIDE, CRAFTING_SIDE, grid)
    val recipe = getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, getLevel())
    return recipe.map { it.value().assemble(input) }.orElse(ItemStack.EMPTY)
}

private const val CRAFTING_SIDE = 3
private const val CRAFTING_SLOTS = CRAFTING_SIDE * CRAFTING_SIDE
