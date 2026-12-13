package com.rileysu.rtech.recipe

import com.rileysu.rtech.RTech
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.item.crafting.RecipeMap
import net.minecraft.world.level.Level
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.event.OnDatapackSyncEvent

/**
 * Where a machine reads its recipes. On a server they are the loaded recipes, and on a client they are the ones the
 * server sent with `OnDatapackSyncEvent#sendRecipes`, so the client's slot filters and JEI see what the server runs
 * (ADR 0029).
 */
@EventBusSubscriber(modid = RTech.MOD_ID)
object MachineRecipes {

    @Volatile
    private var received: RecipeMap = RecipeMap.EMPTY

    /** Every recipe of [kind] that [level] knows. */
    fun of(level: Level, kind: MachineRecipeKind): List<MachineRecipe> {
        val recipes = if (level is ServerLevel) level.recipeAccess().recipeMap() else received
        return recipes.byType(kind.type).map { it.value() }
    }

    /** Keeps what the server sent, replacing the last. */
    fun receive(recipes: RecipeMap) {
        received = recipes
    }

    /** Forgets what the server sent, as leaving it does. */
    fun forget() = receive(RecipeMap.EMPTY)

    @SubscribeEvent
    fun sendRecipes(event: OnDatapackSyncEvent) {
        event.sendRecipes(MachineRecipeKinds.ALL.map { it.type })
    }
}
