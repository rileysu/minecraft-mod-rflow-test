package com.rileysu.rtech.client

import com.rileysu.rtech.RTech
import com.rileysu.rtech.RTechMenus
import net.neoforged.api.distmarker.Dist
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent

/** Client-only wiring; a dedicated server never loads this class. */
@EventBusSubscriber(modid = RTech.MOD_ID, value = [Dist.CLIENT])
object RTechClient {

    @JvmStatic
    @SubscribeEvent
    fun registerScreens(event: RegisterMenuScreensEvent) {
        event.register(RTechMenus.MACHINE.get(), ::MachineScreen)
    }
}
