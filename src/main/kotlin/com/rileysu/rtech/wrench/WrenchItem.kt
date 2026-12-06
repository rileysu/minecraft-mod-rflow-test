package com.rileysu.rtech.wrench

import net.minecraft.world.item.Item

/**
 * The Wrench (spec #48, glossary): a single-use-per-action tool that toggles one cable connection
 * and rotates a machine. The blocks detect it in their server-side `useItemOn` and call
 * [toggleConnection] / [Wrench.rotateMachine]; the item itself carries no behaviour (ADR 0028).
 */
class WrenchItem(properties: Item.Properties) : Item(properties)