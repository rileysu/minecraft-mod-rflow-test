package com.rileysu.rtech.data

import com.rileysu.rtech.RTech
import com.rileysu.rtech.RTechContent
import com.rileysu.rtech.material.Form
import com.rileysu.rtech.material.MaterialContent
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
        MaterialContent.ALL.forEach { piece ->
            val name = piece.form.displayName(piece.material.displayName)
            if (piece.form == Form.ORE_OVERLAY) {
                piece.items.zip(MaterialContent.OreBase.entries).forEach { (item, base) -> add(item.get(), "${base.displayPrefix}$name") }
            } else {
                add(piece.item.get(), name)
            }
        }
    }
}
