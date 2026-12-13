package com.rileysu.rtech.recipe

import com.rileysu.rtech.RTech
import com.rileysu.rtech.RTechGameTest
import io.netty.buffer.Unpooled
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.world.item.crafting.RecipeHolder
import net.minecraft.world.item.crafting.RecipeManager

/**
 * Any mod can send any recipe type to clients with `OnDatapackSyncEvent#sendRecipes` (JEI sends the vanilla types),
 * so every RTech recipe must survive the stream codec the `neoforge:recipe_content` payload uses.
 */
object RecipeSyncGameTests {
    val ALL: List<RTechGameTest> = listOf(
        RTechGameTest("every_rtech_recipe_encodes_and_decodes_for_clients", 20) { helper ->
            val level = helper.getLevel()
            val recipes = (level.recipeAccess() as RecipeManager).recipes.filter { it.id().identifier().namespace == RTech.MOD_ID }
            helper.assertTrue(recipes.isNotEmpty(), "RTech recipes are loaded")
            recipes.forEach { holder ->
                val buffer = RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess())
                val decoded = runCatching {
                    RecipeHolder.STREAM_CODEC.encode(buffer, holder)
                    RecipeHolder.STREAM_CODEC.decode(buffer)
                }.getOrElse { throw helper.assertionException("${holder.id().identifier()} does not sync: ${it.message}") }
                helper.assertValueEqual(decoded.id(), holder.id(), "decoded id")
                helper.assertValueEqual(decoded.value().serializer, holder.value().serializer, "decoded serializer of ${holder.id().identifier()}")
            }
            helper.succeed()
        },
    )
}
