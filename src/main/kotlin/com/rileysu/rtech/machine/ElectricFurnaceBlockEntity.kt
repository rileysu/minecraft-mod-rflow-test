package com.rileysu.rtech.machine

import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.util.Mth
import net.minecraft.world.entity.ExperienceOrb
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.RecipeManager
import net.minecraft.world.item.crafting.RecipePropertySet
import net.minecraft.world.level.Level
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.item.crafting.SingleRecipeInput
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.Vec3

/**
 * Smelts vanilla `smelting` recipes on energy: at tier 1 it draws 10 FE/t for 200 ticks per operation (ADR 0026).
 * It accepts energy on any face and never gives it, and keeps each recipe's experience in [experience] until a
 * player takes the output.
 */
class ElectricFurnaceBlockEntity(type: BlockEntityType<*>, pos: BlockPos, state: BlockState) :
    MachineBlockEntity(type, pos, state, LAYOUT, ports = { tier -> EnergyPorts.Consumer(ProcessorStats.of(tier).buffer) }) {

    private val recipes = RecipeManager.createCheck(RecipeType.SMELTING)
    private var done = 0

    override val progress: Progress get() = Progress(done, ProcessorStats.PROGRESS_PER_OPERATION)

    /** Experience from the recipes smelted since a player last took the output. */
    var experience: Float = 0f
        private set

    override fun tick(level: ServerLevel) {
        val input = SingleRecipeInput(inventory.stack(INPUT))
        val recipe = recipes.getRecipeFor(input, level).orElse(null)
        val result = recipe?.value()?.assemble(input)
        if (recipe == null || result == null || result.isEmpty || !inventory.fits(OUTPUT, result)) {
            done = 0
            return
        }
        val stats = ProcessorStats.of(tier)
        if (!energy.spend(stats.fePerTick)) return
        done += stats.progressPerTick
        if (done >= ProcessorStats.PROGRESS_PER_OPERATION) {
            done = 0
            inventory.shrink(INPUT)
            inventory.add(OUTPUT, result)
            experience += recipe.value().experience()
        }
        setChanged()
    }

    /** Gives [player] the experience kept, as a player taking the output does, and keeps none. */
    fun awardExperience(player: ServerPlayer) = popExperience(player.level(), player.position())

    /** Only what a vanilla furnace smelts goes in by hand. */
    override fun inputFilter(level: Level): (ItemStack) -> Boolean =
        level.recipeAccess().propertySet(RecipePropertySet.FURNACE_INPUT).let { accepted -> { stack -> accepted.test(stack) } }

    override fun onOutputTaken(player: ServerPlayer) = awardExperience(player)

    override fun preRemoveSideEffects(pos: BlockPos, state: BlockState) {
        super.preRemoveSideEffects(pos, state)
        (level as? ServerLevel)?.let { popExperience(it, Vec3.atCenterOf(pos)) }
    }

    /** Spawns the kept experience as orbs at [at]; a fraction becomes one more point by chance, like a furnace. */
    private fun popExperience(level: ServerLevel, at: Vec3) {
        val whole = Mth.floor(experience)
        val extra = if (level.random.nextFloat() < Mth.frac(experience)) 1 else 0
        experience = 0f
        setChanged()
        ExperienceOrb.award(level, at, whole + extra)
    }

    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        done = input.getIntOr(PROGRESS_KEY, 0)
        experience = input.getFloatOr(EXPERIENCE_KEY, 0f)
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        output.putInt(PROGRESS_KEY, done)
        output.putFloat(EXPERIENCE_KEY, experience)
    }

    companion object {
        /** One slot in, one slot out. */
        val LAYOUT = SlotLayout(inputs = 1, outputs = 1)
        const val INPUT = 0
        val OUTPUT = LAYOUT.output()
        private const val PROGRESS_KEY = "progress"
        private const val EXPERIENCE_KEY = "experience"
    }
}
