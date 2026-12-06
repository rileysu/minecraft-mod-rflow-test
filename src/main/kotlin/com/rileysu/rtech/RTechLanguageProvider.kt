package com.rileysu.rtech

import com.rileysu.rtech.machine.Machine
import com.rileysu.rtech.material.Tier
import net.minecraft.data.PackOutput
import net.neoforged.neoforge.common.data.LanguageProvider

/**
 * `en_us` names (ADR 0014): `"<signature material> <machine>"` per tier, eg
 * `Bronze Combustion Generator`, `Steel Electric Furnace`; Bronze Casing part.
 */
class RTechLanguageProvider(output: PackOutput) : LanguageProvider(output, RTech.MOD_ID, "en_us") {

    override fun addTranslations() {
        for (machine in Machine.ALL) {
            val machineName = machine.id.split('_').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
            // fallback key (block name in-world) uses tier-1 signature
            add("block.${RTech.MOD_ID}.${machine.id}", "${Tier.ONE.signatureName} $machineName")
            for (tier in Tier.entries.filter { it in machine.tiers }) {
                add("block.${RTech.MOD_ID}.${machine.id}.tier.${tier.key}", "${tier.signatureName} $machineName")
            }
        }
        add("item.${RTech.MOD_ID}.bronze_casing", "Bronze Casing")
        add("item.${RTech.MOD_ID}.bronze_ingot", "Bronze Ingot")
        add("item.${RTech.MOD_ID}.tin_ingot", "Tin Ingot")
        // shared machine screen (spec #48): exact FE tooltip
        add("gui.${RTech.MOD_ID}.energy", "%s / %s FE")
        add("item.${RTech.MOD_ID}.steel_ingot", "Steel Ingot")
        add("item.${RTech.MOD_ID}.steel_casing", "Steel Casing")
        add("item.${RTech.MOD_ID}.steel_upgrade_kit", "Steel Upgrade Kit")
        add("item.${RTech.MOD_ID}.wrench", "Wrench")
        // Battery names (ADR 0011, Battery): "<signature material> Battery" per tier
        add("block.${RTech.MOD_ID}.battery.tier.one", "Bronze Battery")
        add("block.${RTech.MOD_ID}.battery.tier.two", "Steel Battery")
        add("item.${RTech.MOD_ID}.test_energy", "Test Energy Item")
        for (tier in com.rileysu.rtech.cable.CableTier.entries) {
            add("block.${RTech.MOD_ID}.${tier.id}", tier.displayName)
        }
    }
}
