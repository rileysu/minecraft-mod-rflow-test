package com.rileysu.rtech.machine

import com.rileysu.rtech.material.Tier

/** An RTech machine type, eg `crusher`, placed at any tier in [tiers] (ADR 0014). */
data class Machine(val id: String, val tiers: ClosedRange<Tier>) {

    companion object {
        /** Every RTech machine. Tier content adds each machine here, and datagen makes its front textures. */
        val ALL: List<Machine> = emptyList()
    }
}
