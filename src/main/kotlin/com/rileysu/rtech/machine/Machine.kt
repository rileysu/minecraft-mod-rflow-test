package com.rileysu.rtech.machine

import com.rileysu.rtech.material.Tier

/**
 * An RTech machine type, eg `crusher`, placed at any tier in [tiers] (ADR 0014). An Upgrade Kit raises it in place
 * when [kitUpgradable], and a machine that is not, like the Battery, is crafted up from the previous tier's instead.
 * A machine that is not [powered], like the Bloomery, has no energy buffer and shows no energy bar, and one that is not
 * [tierPrefixed] is named without its tier's signature material.
 */
data class Machine(
    val id: String,
    val tiers: ClosedRange<Tier>,
    val progress: ProgressStyle = ProgressStyle.ARROW,
    val kitUpgradable: Boolean = true,
    val powered: Boolean = true,
    val tierPrefixed: Boolean = true,
) {

    /** The machine's name without its tier, eg `Combustion Generator`. */
    val displayName: String get() = id.split('_').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }

    /** The machine's name at [tier], eg `Bronze Combustion Generator`, or just [displayName] when it is not [tierPrefixed]. */
    fun nameAt(tier: Tier): String = if (tierPrefixed) "${tier.signature.displayName} $displayName" else displayName

    /** Whether an Upgrade Kit of tier [kit] raises this machine from tier [at]: exactly one above, inside [tiers], and only when [kitUpgradable]. */
    fun accepts(kit: Tier, at: Tier): Boolean = kitUpgradable && kit.number == at.number + 1 && kit in tiers

    companion object {
        val COMBUSTION_GENERATOR = Machine("combustion_generator", Tier.ONE..Tier.TWO, ProgressStyle.FLAME)
        val ELECTRIC_FURNACE = Machine("electric_furnace", Tier.ONE..Tier.FIVE)
        val BATTERY = Machine("battery", Tier.ONE..Tier.TWO, kitUpgradable = false)
        val CRUSHER = Machine("crusher", Tier.ONE..Tier.FIVE)
        val BLOOMERY = Machine("bloomery", Tier.ONE..Tier.ONE, ProgressStyle.FLAME, powered = false, tierPrefixed = false)

        /** Every RTech machine. Tier content adds each machine here, and datagen makes its front textures. */
        val ALL: List<Machine> = listOf(COMBUSTION_GENERATOR, ELECTRIC_FURNACE, BATTERY, BLOOMERY, CRUSHER)
    }
}
