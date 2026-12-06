package com.rileysu.rtech.material

/** A stage of RTech's progression, entered by making its [signature] material (ADR 0010). */
enum class Tier(val signature: Material) {
    ONE(Material.BRONZE),
    TWO(Material.STEEL),
    THREE(Material.INVAR),
    FOUR(Material.TITANIUM),
    FIVE(Material.ENDSTEEL),
}
