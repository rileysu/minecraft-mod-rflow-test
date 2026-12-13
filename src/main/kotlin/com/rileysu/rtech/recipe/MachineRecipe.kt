package com.rileysu.rtech.recipe

import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import com.rileysu.rtech.material.Tier
import kotlin.math.ceil
import kotlin.math.floor
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.util.ExtraCodecs
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.PlacementInfo
import net.minecraft.world.item.crafting.Recipe
import net.minecraft.world.item.crafting.RecipeBookCategory
import net.minecraft.world.item.crafting.RecipeInput
import net.minecraft.world.item.crafting.RecipeSerializer
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.level.Level
import net.neoforged.neoforge.common.crafting.SizedIngredient

/**
 * One output of a [MachineRecipe]: an [item] and the [amount] of it the recipe is expected to give (ADR 0017).
 * The whole part of [amount] is certain and its fraction is the chance of one more, see [rollAmount].
 */
data class MachineOutput(val item: Item, val amount: Double) {

    init {
        require(amount > 0.0) { "an output amount is positive" }
    }

    /** The most the output can give, which a machine needs room for before it starts (the room check). */
    val ceiling: Int get() = ceil(amount).toInt()

    /** What the output always gives. */
    val floor: Int get() = floor(amount).toInt()

    companion object {
        val CODEC: Codec<MachineOutput> = RecordCodecBuilder.create { i ->
            i.group(
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").forGetter(MachineOutput::item),
                Codec.DOUBLE.validate { if (it > 0.0) DataResult.success(it) else DataResult.error { "amount must be positive" } }
                    .fieldOf("amount").forGetter(MachineOutput::amount),
            ).apply(i, ::MachineOutput)
        }

        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, MachineOutput> = StreamCodec.composite(
            ByteBufCodecs.registry(Registries.ITEM), MachineOutput::item,
            ByteBufCodecs.DOUBLE, MachineOutput::amount,
            ::MachineOutput,
        )
    }
}

/** The stacks a machine offers its recipes, one per input slot in order. */
class MachineRecipeInput(private val stacks: List<ItemStack>) : RecipeInput {
    override fun getItem(index: Int): ItemStack = stacks[index]

    override fun size(): Int = stacks.size
}

/**
 * The one shape every RTech machine recipe uses: ordered [inputs] with counts, [outputs] that each carry an item
 * and an amount, the [minTier] a machine must be at or above to run it (ADR 0016) and the [ticks] it takes.
 * Each [kind] is its own recipe type and recipe viewer category, eg `rtech:blooming`.
 *
 * The inputs are ordered because a machine puts input `n` in input slot `n`, so each slot accepts only what that
 * input of any recipe of the machine accepts. Output `n` fills output slot `n`.
 */
class MachineRecipe(
    val kind: MachineRecipeKind,
    val inputs: List<SizedIngredient>,
    val outputs: List<MachineOutput>,
    override val minTier: Tier,
    override val ticks: Int,
) : Recipe<MachineRecipeInput>, RecipeSummary {

    init {
        require(inputs.isNotEmpty() && outputs.isNotEmpty()) { "a machine recipe has inputs and outputs" }
        require(ticks > 0) { "a machine recipe takes ticks" }
        fit(kind, inputs.size, outputs.size)?.let { throw IllegalArgumentException(it) }
    }

    override val amounts: List<Double> get() = outputs.map { it.amount }

    /** Whether a machine at [tier] may run this recipe: its tier is the [minTier] or above (ADR 0016). */
    fun runsAt(tier: Tier): Boolean = tier >= minTier

    /** Whether input slot [index] takes [stack], whatever else the recipe needs; the slot filter. */
    fun accepts(index: Int, stack: ItemStack): Boolean = index in inputs.indices && inputs[index].ingredient().test(stack)

    /** Whether each input slot holds its input in full. */
    override fun matches(input: MachineRecipeInput, level: Level): Boolean =
        input.size() >= inputs.size && inputs.withIndex().all { (index, sized) -> sized.test(input.getItem(index)) }

    /** The certain part of the first output; a machine rolls every output itself. */
    override fun assemble(input: MachineRecipeInput): ItemStack = outputs.first().let { ItemStack(it.item, it.floor) }

    override fun isSpecial(): Boolean = true

    override fun showNotification(): Boolean = false

    override fun group(): String = ""

    override fun getSerializer(): RecipeSerializer<MachineRecipe> = kind.serializer

    override fun getType(): RecipeType<MachineRecipe> = kind.type

    override fun placementInfo(): PlacementInfo = PlacementInfo.NOT_PLACEABLE

    override fun recipeBookCategory(): RecipeBookCategory = MachineRecipeKinds.CATEGORY.get()

    companion object {
        /** Why a recipe of [kind] cannot have [inputs] inputs and [outputs] outputs, or `null` when it can. */
        fun fit(kind: MachineRecipeKind, inputs: Int, outputs: Int): String? = when {
            inputs > kind.inputSlots -> "${kind.id} machines have ${kind.inputSlots} input slots but the recipe has $inputs inputs"
            outputs > kind.outputSlots -> "${kind.id} machines have ${kind.outputSlots} output slots but the recipe has $outputs outputs"
            else -> null
        }

        /** A list codec that fails with [fit]'s message when it is longer than the kind allows, before the recipe is built. */
        private fun <T> Codec<List<T>>.within(kind: MachineRecipeKind, outputs: Boolean): Codec<List<T>> = validate { list ->
            fit(kind, if (outputs) 0 else list.size, if (outputs) list.size else 0)
                ?.let { message -> DataResult.error { message } } ?: DataResult.success(list)
        }

        fun codec(kind: MachineRecipeKind): MapCodec<MachineRecipe> = RecordCodecBuilder.mapCodec { i ->
            i.group(
                SizedIngredient.NESTED_CODEC.listOf().within(kind, outputs = false).fieldOf("inputs").forGetter(MachineRecipe::inputs),
                MachineOutput.CODEC.listOf().within(kind, outputs = true).fieldOf("outputs").forGetter(MachineRecipe::outputs),
                Tier.CODEC.fieldOf("min_tier").forGetter(MachineRecipe::minTier),
                ExtraCodecs.POSITIVE_INT.fieldOf("ticks").forGetter(MachineRecipe::ticks),
            ).apply(i) { inputs, outputs, minTier, ticks -> MachineRecipe(kind, inputs, outputs, minTier, ticks) }
        }

        fun streamCodec(kind: MachineRecipeKind): StreamCodec<RegistryFriendlyByteBuf, MachineRecipe> = StreamCodec.composite(
            SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), MachineRecipe::inputs,
            MachineOutput.STREAM_CODEC.apply(ByteBufCodecs.list()), MachineRecipe::outputs,
            Tier.STREAM_CODEC, MachineRecipe::minTier,
            ByteBufCodecs.VAR_INT, MachineRecipe::ticks,
        ) { inputs, outputs, minTier, ticks -> MachineRecipe(kind, inputs, outputs, minTier, ticks) }
    }
}
