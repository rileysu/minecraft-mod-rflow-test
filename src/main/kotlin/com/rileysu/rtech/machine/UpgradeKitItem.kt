package com.rileysu.rtech.machine

import com.rileysu.rtech.material.Tier
import net.minecraft.world.item.Item

/**
 * An Upgrade Kit (ADR 0014): used on a placed machine one tier below [tier], it raises the
 * machine in place to [tier] on the server, using up the kit and keeping the machine's contents
 * and energy. Works only when [tier] is exactly one above the machine's tier and within its
 * tier range ([Machine.canRaise]).
 */
class UpgradeKitItem(properties: Item.Properties, val tier: Tier) : Item(properties)
