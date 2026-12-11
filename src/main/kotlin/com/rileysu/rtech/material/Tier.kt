package com.rileysu.rtech.material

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
    }
}
