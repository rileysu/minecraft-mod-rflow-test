package com.rileysu.rtech.material

import com.mojang.serialization.Codec
import io.netty.buffer.ByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec

/** A stage of RTech's progression, entered by making its [signature] material (ADR 0010). */
enum class Tier(val signature: Material) {
    ONE(Material.BRONZE),
    TWO(Material.STEEL),
    THREE(Material.INVAR),
    FOUR(Material.TITANIUM),
    FIVE(Material.ENDSTEEL);

    /** The tier's number, 1 to 5, as the `tier` blockstate and the `rtech:tier` component hold it. */
    val number: Int get() = ordinal + 1

    companion object {
        /** The tier numbered [number], which must be 1 to 5. */
        fun of(number: Int): Tier = entries[number - 1]

        /** A tier as its number in data, which must be 1 to 5. */
        val CODEC: Codec<Tier> = Codec.intRange(ONE.number, FIVE.number).xmap(::of, Tier::number)

        /** A tier as its number on the network. */
        val STREAM_CODEC: StreamCodec<ByteBuf, Tier> = ByteBufCodecs.VAR_INT.map(::of, Tier::number)
    }
}
