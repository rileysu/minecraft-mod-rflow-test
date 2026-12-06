package com.rileysu.rtech.cable

/**
 * A cable tier (ADR 0011, ADR 0028): Bronze caps each cable-to-block connection at 128 FE/t,
 * Steel at 512 FE/t; links between cables have no cap; tiers mix in one network. [id] is the
 * block id; [texture] the `block/<signature>_cable` texture; [material] the crafting ingot tag.
 */
enum class CableTier(
    /** The block id, eg `bronze_cable`. */
    val id: String,
    /** The per-connection FE/t cap for cable-to-block links on this tier. */
    val connectionLimit: Int,
    /** The block texture name under `textures/block`. */
    val texture: String,
    /** The `c:` ingot tag for crafting, eg `c:ingots/bronze`. */
    val ingotTag: String,
    /** The player name, eg `Bronze Cable`. */
    val displayName: String,
) {
    /** Bronze Cable: 128 FE/t per connection, 3 Bronze Ingots in a row -> 6. */
    BRONZE("bronze_cable", 128, "bronze_cable", "c:ingots/bronze", "Bronze Cable"),

    /** Steel Cable: 512 FE/t per connection, 3 Steel Ingots in a row -> 6. */
    STEEL("steel_cable", 512, "steel_cable", "c:ingots/steel", "Steel Cable"),
    ;

    companion object {
        /** Bronze Cable per-connection cap, FE/t (ADR 0011). */
        const val BRONZE_LIMIT = 128

        /** Steel Cable per-connection cap, FE/t (ADR 0011). */
        const val STEEL_LIMIT = 512
    }
}
