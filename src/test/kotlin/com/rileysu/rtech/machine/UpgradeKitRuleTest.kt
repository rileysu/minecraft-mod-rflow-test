package com.rileysu.rtech.machine

import com.rileysu.rtech.material.Tier
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Pure layer: which Upgrade Kit a machine accepts (ADR 0014). */
class UpgradeKitRuleTest {

    @Test
    fun `a kit raises a machine from the tier below it inside the machine's range`() {
        assertTrue(Machine.COMBUSTION_GENERATOR.accepts(kit = Tier.TWO, at = Tier.ONE))
        assertTrue(Machine.ELECTRIC_FURNACE.accepts(kit = Tier.THREE, at = Tier.TWO))
    }

    @Test
    fun `a kit is refused on a Battery, which is crafted up from the previous tier's Battery instead`() {
        assertFalse(Machine.BATTERY.accepts(kit = Tier.TWO, at = Tier.ONE))
    }

    @Test
    fun `a kit is refused at the same tier, a lower tier, two tiers up or beyond the range`() {
        assertFalse(Machine.COMBUSTION_GENERATOR.accepts(kit = Tier.TWO, at = Tier.TWO))
        assertFalse(Machine.COMBUSTION_GENERATOR.accepts(kit = Tier.ONE, at = Tier.TWO))
        assertFalse(Machine.COMBUSTION_GENERATOR.accepts(kit = Tier.THREE, at = Tier.TWO))
        assertFalse(Machine.ELECTRIC_FURNACE.accepts(kit = Tier.THREE, at = Tier.ONE))
    }
}
