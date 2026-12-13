package com.rileysu.rtech.recipe

import com.rileysu.rtech.RTech
import java.util.function.Supplier
import net.minecraft.core.registries.Registries
import net.minecraft.resources.Identifier
import net.minecraft.world.item.crafting.RecipeBookCategory
import net.minecraft.world.item.crafting.RecipeSerializer
import net.minecraft.world.item.crafting.RecipeType
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DeferredHolder
import net.neoforged.neoforge.registries.DeferredRegister

/**
 * One machine's recipe type on the shared [MachineRecipe] shape, `rtech:<name>`, with its own serializer.
 * Each kind is one recipe viewer category (ADR 0029). A kind has [inputSlots] input slots and [outputSlots] output
 * slots, and a recipe of it that needs more is a data pack error when it loads, not a crash in a machine's tick.
 */
class MachineRecipeKind(val name: String, val inputSlots: Int, val outputSlots: Int) {
    val id: Identifier = Identifier.fromNamespaceAndPath(RTech.MOD_ID, name)
    val type: RecipeType<MachineRecipe> = RecipeType.simple(id)
    val serializer: RecipeSerializer<MachineRecipe> = RecipeSerializer(MachineRecipe.codec(this), MachineRecipe.streamCodec(this))
}

/** Every [MachineRecipeKind] RTech registers. A machine's recipe type is one [kind] line here. */
object MachineRecipeKinds {
    private val TYPES: DeferredRegister<RecipeType<*>> = DeferredRegister.create(Registries.RECIPE_TYPE, RTech.MOD_ID)
    private val SERIALIZERS: DeferredRegister<RecipeSerializer<*>> = DeferredRegister.create(Registries.RECIPE_SERIALIZER, RTech.MOD_ID)
    private val CATEGORIES: DeferredRegister<RecipeBookCategory> = DeferredRegister.create(Registries.RECIPE_BOOK_CATEGORY, RTech.MOD_ID)

    private val registered = mutableListOf<MachineRecipeKind>()

    /** The recipe book category of every machine recipe, which none of them show in. */
    val CATEGORY: DeferredHolder<RecipeBookCategory, RecipeBookCategory> = CATEGORIES.register("machine", Supplier { RecipeBookCategory() })

    /** The Bloomery's recipes (Bloomery). */
    val BLOOMING: MachineRecipeKind = kind("blooming", inputSlots = 3, outputSlots = 1)

    /** The Crusher's recipes (Crusher). */
    val CRUSHING: MachineRecipeKind = kind("crushing", inputSlots = 1, outputSlots = 2)

    /** Every registered kind. */
    val ALL: List<MachineRecipeKind> get() = registered

    fun register(bus: IEventBus) {
        TYPES.register(bus)
        SERIALIZERS.register(bus)
        CATEGORIES.register(bus)
    }

    private fun kind(name: String, inputSlots: Int, outputSlots: Int): MachineRecipeKind =
        MachineRecipeKind(name, inputSlots, outputSlots).also { kind ->
        TYPES.register(name, Supplier { kind.type })
        SERIALIZERS.register(name, Supplier { kind.serializer })
        registered += kind
    }
}
