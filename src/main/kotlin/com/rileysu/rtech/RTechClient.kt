package com.rileysu.rtech

import com.rileysu.rtech.machine.MachineScreen
import net.neoforged.api.distmarker.Dist
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent

/** Client-only setup; the shared machine menu reuses one [MachineScreen]. */
@EventBusSubscriber(modid = RTech.MOD_ID, value = [Dist.CLIENT])
object RTechClient {
    @SubscribeEvent
    fun registerScreens(event: RegisterMenuScreensEvent) {
        event.register(RTech.COMBUSTION_GENERATOR_MENU.get()) { menu, inventory, title -> MachineScreen(menu, inventory, title) }
        event.register(RTech.ELECTRIC_FURNACE_MENU.get()) { menu, inventory, title -> MachineScreen(menu, inventory, title) }
        event.register(RTech.BATTERY_MENU.get()) { menu, inventory, title -> MachineScreen(menu, inventory, title) }
    }
}
