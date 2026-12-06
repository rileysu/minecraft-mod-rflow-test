package com.rileysu.rtech.machine

import com.mojang.serialization.Codec
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ContainerLevelAccess
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.AbstractCookingRecipe
import net.minecraft.world.item.crafting.Recipe
import net.minecraft.world.item.crafting.RecipeHolder
import net.minecraft.world.item.crafting.RecipeManager
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.item.crafting.SingleRecipeInput
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput

/**
 * Tier-1 Electric Furnace (ADR 0014, ADR 0026). Runs vanilla `smelting` recipes on FE:
 * `FE/t` while smelting, `ticks` per operation, tier-scaled buffer; **accepts energy on any face,
 * never gives it**; input on top, output on bottom. **Keeps recipe experience** (`recipesUsed`)
 * until a player takes the output, then pops vanilla XP. Input [INPUT_SLOT], output [OUTPUT_SLOT].
 */
class ElectricFurnaceBlockEntity(
    type: BlockEntityType<out MachineBlockEntity>,
    pos: BlockPos,
    state: BlockState,
) : MachineBlockEntity(type, pos, state, Machine.ELECTRIC_FURNACE, slotCount = SLOTS, inputSlot = INPUT_SLOT, outputSlot = OUTPUT_SLOT) {

    /** This furnace's buffer; energy in, never out. */
    override val energy: ConsumerEnergy =
        ConsumerEnergy(MachineStats.buffer(tier)) { setChanged(); invalidateCapabilities() }

    /** Vanilla smelting cache. */
    private val quickCheck: RecipeManager.CachedCheck<SingleRecipeInput, net.minecraft.world.item.crafting.SmeltingRecipe> =
        RecipeManager.createCheck(RecipeType.SMELTING)

    /** Ticks of progress on the current operation; persisted. */
    var cookingTicks: Int = 0
        private set

    /** Smelting recipes completed since XP was last popped; persisted (vanilla `RecipesUsed`). */
    val recipesUsed: Reference2IntOpenHashMap<ResourceKey<Recipe<*>>> = Reference2IntOpenHashMap()

    override fun energyCapacity(): Int = MachineStats.buffer(tier)

    /** FE/t while smelting at this tier (ADR 0026: tier-1 10, ×4 per tier). */
    val energyPerTick: Int get() = MachineStats.scaleFour(MachineStats.FURNACE_FE_PER_TICK_TIER_ONE, tier)

    // ---- shared machine screen sync (spec #48) -----------------------------------

    /** Smelting progress on the current operation; the shared progress arrow reads this. */
    override val progress: Int get() = cookingTicks
    override val maxProgress: Int get() = ticksPerOperation

    /** Ticks per operation at this tier (ADR 0026: tier-1 200, halves per tier). */
    val ticksPerOperation: Int get() = MachineStats.scaleTwo(MachineStats.FURNACE_TICKS_TIER_ONE, tier)

    override fun tick(level: ServerLevel, pos: BlockPos, state: BlockState) {
        val recipe = currentRecipe(level)
        val burnResult = recipe?.value()?.assemble(SingleRecipeInput(items[inputSlot])) ?: ItemStack.EMPTY

        if (recipe != null && !burnResult.isEmpty && canBurn(items[outputSlot], burnResult)) {
            // smelt only while FE available; otherwise hold progress
            if (energy.amount >= energyPerTick) {
                energy.spend(energyPerTick)
                cookingTicks++
                setChanged()
                if (cookingTicks >= ticksPerOperation) {
                    cookingTicks = 0
                    completeOperation(recipe, burnResult)
                }
            }
        } else if (cookingTicks != 0) {
            // no valid recipe or no room; reset progress like a vanilla furnace restarts
            cookingTicks = 0
            setChanged()
        }
    }

    /** Current vanilla smelting recipe for the input, if any. */
    fun currentRecipe(level: ServerLevel): RecipeHolder<net.minecraft.world.item.crafting.SmeltingRecipe>? =
        if (items[inputSlot].isEmpty) null
        else quickCheck.getRecipeFor(SingleRecipeInput(items[inputSlot]), level).orElse(null)

    private fun canBurn(output: ItemStack, result: ItemStack): Boolean {
        if (result.isEmpty) return false
        if (output.isEmpty) return true
        if (!ItemStack.isSameItemSameComponents(output, result)) return false
        return output.count + result.count <= output.maxStackSize && output.count + result.count <= getMaxStackSize(output)
    }

    private fun completeOperation(recipe: RecipeHolder<net.minecraft.world.item.crafting.SmeltingRecipe>, result: ItemStack) {
        val output = items[outputSlot]
        if (output.isEmpty) {
            items[outputSlot] = result.copy()
        } else {
            output.grow(result.count)
        }
        items[inputSlot].shrink(1)
        // keep recipe experience until a player takes the output
        recipesUsed.addTo(recipe.id, 1)
        setChanged()
    }

    /** Pops accumulated vanilla XP for completed recipes (called when output is taken; `recipesUsed` cleared). */
    override fun onOutputTaken() {
        val level = level
        if (level is ServerLevel) awardExperience(level, blockPos)
    }

    /** Awards + clears `recipesUsed`, vanilla `getRecipesToAwardAndPopExperience`. */
    fun awardExperience(level: ServerLevel, pos: BlockPos) {
        if (recipesUsed.isEmpty()) return
        val entries = recipesUsed.reference2IntEntrySet().toList()
        for (entry in entries) {
            val key = entry.key
            val count = entry.intValue
            level.recipeAccess().byKey(key).ifPresent { holder ->
                val experience = (holder.value() as? AbstractCookingRecipe)?.experience() ?: 0.0f
                createExperience(level, pos, count, experience)
            }
        }
        recipesUsed.clear()
        setChanged()
    }

    // ---- persistence ------------------------------------------------------------

    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        cookingTicks = input.getIntOr("cooking_ticks", 0)
        recipesUsed.clear()
        recipesUsed.putAll(input.read("RecipesUsed", RECIPES_USED_CODEC).orElse(mapOf()))
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        output.putInt("cooking_ticks", cookingTicks)
        output.store("RecipesUsed", RECIPES_USED_CODEC, recipesUsed)
    }

    override fun createMachineMenu(containerId: Int, playerInventory: Inventory): AbstractContainerMenu =
        ElectricFurnaceMenu(
            containerId,
            playerInventory,
            this,
            MachineContainerData(this),
            level?.let { ContainerLevelAccess.create(it, blockPos) } ?: ContainerLevelAccess.NULL,
        )

    companion object {
        const val INPUT_SLOT = 0
        const val OUTPUT_SLOT = 1
        const val SLOTS = 2

        /** `minecraft:recipe` key -> count used; vanilla `RecipesUsed` shape (ADR 0008). */
        val RECIPES_USED_CODEC: Codec<Map<ResourceKey<Recipe<*>>, Int>> =
            Codec.unboundedMap(Recipe.KEY_CODEC, Codec.INT)

        /** Re-export for callers keying `recipesUsed`. */
        val RECIPE_REGISTRY = Registries.RECIPE
    }
}
