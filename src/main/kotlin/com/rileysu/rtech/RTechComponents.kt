package com.rileysu.rtech

import com.mojang.serialization.Codec
import com.rileysu.rtech.material.Tier
import net.minecraft.core.component.DataComponentType
import net.minecraft.core.registries.Registries
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.util.ExtraCodecs
import net.neoforged.neoforge.registries.DeferredHolder
import net.neoforged.neoforge.registries.DeferredRegister

/** RTech's item data components. */
object RTechComponents {
    val REGISTER: DeferredRegister.DataComponents =
        DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, RTech.MOD_ID)

    /** `rtech:tier`: the [Tier] a machine item places at, and the tier a dropped machine had (ADR 0014). */
    val TIER: DeferredHolder<DataComponentType<*>, DataComponentType<Tier>> = REGISTER.registerComponentType("tier") {
        it.persistent(Codec.intRange(Tier.ONE.number, Tier.FIVE.number).xmap(Tier::of, Tier::number))
            .networkSynchronized(ByteBufCodecs.VAR_INT.map(Tier::of, Tier::number))
    }

    /** `rtech:energy`: the FE a dropped machine stored, which it holds again when placed. */
    val ENERGY: DeferredHolder<DataComponentType<*>, DataComponentType<Int>> = REGISTER.registerComponentType("energy") {
        it.persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT)
    }
}
