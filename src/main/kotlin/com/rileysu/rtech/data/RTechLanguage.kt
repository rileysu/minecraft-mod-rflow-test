package com.rileysu.rtech.data

import com.rileysu.rtech.RTech
import com.rileysu.rtech.RTechContent
import com.rileysu.rtech.material.Tier
import net.minecraft.data.PackOutput
import net.neoforged.neoforge.common.data.LanguageProvider

/** English names. A machine is named "<signature material> <machine>" at every tier (ADR 0014). */
class RTechLanguage(output: PackOutput) : LanguageProvider(output, RTech.MOD_ID, "en_us") {

    override fun addTranslations() {
        RTechContent.MACHINES.forEach { registered ->
            val machine = registered.machine
            add(registered.block.get(), machine.displayName)
            Tier.entries.filter { it in machine.tiers }.forEach { tier ->
                add(registered.block.get().nameKey(tier), machine.nameAt(tier))
            }
        }
        RTechContent.CABLES.forEach { add(it.block.get(), "${it.tier.signature.displayName} Cable") }
        add(RTechContent.BRONZE_CASING.get(), "Bronze Casing")
        add(RTechContent.STEEL_CASING.get(), "Steel Casing")
        add(RTechContent.STEEL_UPGRADE_KIT.get(), "Steel Upgrade Kit")
        add(RTechContent.WRENCH.get(), "Wrench")
        add(RTechContent.TIN_ORE.get(), "Tin Ore")
        add(RTechContent.DEEPSLATE_TIN_ORE.get(), "Deepslate Tin Ore")
        add(RTechContent.RAW_TIN_BLOCK.get(), "Block of Raw Tin")
        add(RTechContent.TIN_BLOCK.get(), "Block of Tin")
        add(RTechContent.RAW_TIN.get(), "Raw Tin")
        add(RTechContent.TIN_INGOT.get(), "Tin Ingot")
        add(RTechContent.TIN_NUGGET.get(), "Tin Nugget")
        add(RTechContent.IRON_DUST.get(), "Iron Dust")
        add(RTechContent.COPPER_DUST.get(), "Copper Dust")
        add(RTechContent.GOLD_DUST.get(), "Gold Dust")
        add(RTechContent.TIN_DUST.get(), "Tin Dust")
        add(RTechContent.BRONZE_BLOCK.get(), "Block of Bronze")
        add(RTechContent.BRONZE_INGOT.get(), "Bronze Ingot")
        add(RTechContent.BRONZE_NUGGET.get(), "Bronze Nugget")
    }
}
