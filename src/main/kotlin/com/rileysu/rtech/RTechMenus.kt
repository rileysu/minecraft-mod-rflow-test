package com.rileysu.rtech

import com.rileysu.rtech.machine.MachineMenu
import java.util.function.Supplier
import net.minecraft.core.registries.Registries
import net.minecraft.world.inventory.MenuType
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension
import net.neoforged.neoforge.network.IContainerFactory
import net.neoforged.neoforge.registries.DeferredHolder
import net.neoforged.neoforge.registries.DeferredRegister

/** RTech's menu types. Every machine opens the one [MACHINE] menu. */
object RTechMenus {
    val REGISTER: DeferredRegister<MenuType<*>> = DeferredRegister.create(Registries.MENU, RTech.MOD_ID)

    val MACHINE: DeferredHolder<MenuType<*>, MenuType<MachineMenu>> = REGISTER.register(
        "machine",
        Supplier { IMenuTypeExtension.create(IContainerFactory(MachineMenu::onClient)) },
    )
}
