package com.rileysu.rtech.client

import com.rileysu.rtech.RTech
import com.rileysu.rtech.RTechMenus
import com.rileysu.rtech.recipe.MachineRecipes
import net.neoforged.api.distmarker.Dist
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent
import net.neoforged.neoforge.client.event.RecipesReceivedEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent

/** Client-only wiring; a dedicated server never loads this class. */
@EventBusSubscriber(modid = RTech.MOD_ID, value = [Dist.CLIENT])
object RTechClient {

    @SubscribeEvent
    fun registerScreens(event: RegisterMenuScreensEvent) {
        event.register(RTechMenus.MACHINE.get(), ::MachineScreen)
    }

    /** Keeps the machine recipes the server sends, for the slot filters on this side. */
    @SubscribeEvent
    fun receiveRecipes(event: RecipesReceivedEvent) = MachineRecipes.receive(event.recipeMap)

    @SubscribeEvent
    fun forgetRecipes(event: ClientPlayerNetworkEvent.LoggingOut) = MachineRecipes.forget()
}
