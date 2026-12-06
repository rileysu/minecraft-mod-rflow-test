package com.rileysu.rtech.material

import com.mojang.serialization.Codec
import net.minecraft.util.StringRepresentable

/** A stage of RTech's progression, entered by making its [signature] material (ADR 0010). */
enum class Tier(val signature: Material) : StringRepresentable {
    ONE(Material.BRONZE),
    TWO(Material.STEEL),
    THREE(Material.INVAR),
    FOUR(Material.TITANIUM),
    FIVE(Material.ENDSTEEL),
    ;

    /** The tier's stable key, eg `one`; blockstates, the `rtech:tier` component and lang keys use it. */
    val key: String get() = name.lowercase()

    /** 1-based tier number, eg [ONE] is 1; scaling is ×4 per tier over tier 1 (ADR 0011, ADR 0026). */
    val number: Int get() = ordinal + 1

    override fun getSerializedName(): String = key

    /** The tier's signature material, eg Bronze at [ONE]; names and casing textures key off it. */
    val signatureName: String get() = signature.id.replaceFirstChar { it.uppercase() }

    companion object {
        val CODEC: Codec<Tier> = StringRepresentable.fromEnum(Tier::values)

        /** The serialized id back to a [Tier], defaulting to [ONE]; blockstate and component parsing share it. */
        fun fromKey(key: String): Tier = entries.firstOrNull { it.key == key } ?: ONE
    }
}
