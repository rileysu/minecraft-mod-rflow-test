package com.rileysu.rtech.machine

import com.rileysu.rtech.RTech
import com.rileysu.rtech.material.Shade
import com.rileysu.rtech.material.Tier
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.util.Mth
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.Slot
import net.neoforged.api.distmarker.Dist
import net.neoforged.api.distmarker.OnlyIn

/**
 * Shared machine screen (spec #48): one layout reused by every machine. **Panels drawn with
 * [GuiGraphicsExtractor.fill]**; vanilla GUI sprites referenced by id with no Mojang pixels
 * committed ([SLOT_SPRITE], [PROGRESS_SPRITE], [FLAME_SPRITE]). Energy bar on the left with a
 * short k/M label and an exact-FE tooltip; progress arrow; machine name with tier; standard player
 * inventory below. Energy bar fills in the tier's [com.rileysu.rtech.material.Palette].
 */
@OnlyIn(Dist.CLIENT)
class MachineScreen<T : MachineMenu>(menu: T, inventory: Inventory, title: Component) :
    AbstractContainerScreen<T>(menu, inventory, title, IMAGE_WIDTH, IMAGE_HEIGHT) {

    init {
        inventoryLabelY = IMAGE_HEIGHT - 94
    }

    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        super.extractBackground(graphics, mouseX, mouseY, a)
        val x = leftPos
        val y = topPos

        // panel background
        graphics.fill(x, y, x + imageWidth, y + imageHeight, PANEL_COLOR)
        // inventory well separator
        graphics.fill(x + 4, y + IMAGE_HEIGHT - 96, x + imageWidth - 4, y + IMAGE_HEIGHT - 4, INSET_COLOR)

        // slot frames for every slot (machine + player inventory), vanilla sprite by id
        for (slot in menu.slots) drawSlotFrame(graphics, x + slot.x - 1, y + slot.y - 1)

        // energy bar on the left, fill in the tier's Palette
        drawEnergyBar(graphics, x + ENERGY_X, y + ENERGY_Y, mouseX, mouseY)

        // progress arrow
        drawProgressArrow(graphics, x + PROGRESS_X, y + PROGRESS_Y)

        // burn flame for the Combustion Generator
        if (menu.machine == Machine.COMBUSTION_GENERATOR) drawFlame(graphics, x + FLAME_X, y + FLAME_Y)
    }

    /** Draws one vanilla slot frame sprite at `x`,`y`. */
    private fun drawSlotFrame(graphics: GuiGraphicsExtractor, x: Int, y: Int) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT_SPRITE, x, y, SLOT_FRAME, SLOT_FRAME)
    }

    /** Left energy bar: background, Palette-coloured fill from the bottom, short k/M label, exact tooltip. */
    private fun drawEnergyBar(graphics: GuiGraphicsExtractor, x: Int, y: Int, mouseX: Int, mouseY: Int) {
        graphics.fill(x, y, x + ENERGY_W, y + ENERGY_H, ENERGY_BG)
        val filled = (menu.energyFraction * ENERGY_H).let { Mth.floor(it) }
        if (filled > 0) {
            graphics.fill(x + 1, y + ENERGY_H - filled, x + ENERGY_W - 1, y + ENERGY_H - 1, energyFillColor(menu.tier))
        }
        graphics.fill(x, y, x + ENERGY_W, y + 1, BORDER_COLOR)
        graphics.fill(x, y + ENERGY_H - 1, x + ENERGY_W, y + ENERGY_H, BORDER_COLOR)
        graphics.fill(x, y, x + 1, y + ENERGY_H, BORDER_COLOR)
        graphics.fill(x + ENERGY_W - 1, y, x + ENERGY_W, y + ENERGY_H, BORDER_COLOR)

        // short energy label (k / M suffixes)
        val label = EnergyFormat.short(menu.energy)
        graphics.text(font, label, x, y - 9, LABEL_COLOR, false)

        // exact FE tooltip
        if (mouseX in x until (x + ENERGY_W) && mouseY in y until (y + ENERGY_H)) {
            graphics.setTooltipForNextFrame(Component.translatable(ENERGY_TOOLTIP_KEY, menu.energy, menu.energyCapacity), mouseX, mouseY)
        }
    }

    /** Progress arrow: vanilla furnace arrow sprite, partial fill left-to-right. */
    private fun drawProgressArrow(graphics: GuiGraphicsExtractor, x: Int, y: Int) {
        val width = Mth.ceil(menu.progressFraction * PROGRESS_W)
        if (width > 0) {
            graphics.blitSprite(
                RenderPipelines.GUI_TEXTURED, PROGRESS_SPRITE,
                PROGRESS_W, PROGRESS_H, 0, 0, x, y, width, PROGRESS_H,
            )
        }
    }

    /** Burn flame: vanilla furnace lit sprite, partial fill bottom-up while fuel burns. */
    private fun drawFlame(graphics: GuiGraphicsExtractor, x: Int, y: Int) {
        if (menu.isLit) {
            val height = Mth.ceil(menu.litFraction * (FLAME_H - 1)) + 1
            graphics.blitSprite(
                RenderPipelines.GUI_TEXTURED, FLAME_SPRITE,
                FLAME_W, FLAME_H, 0, FLAME_H - height, x, y + FLAME_H - height, FLAME_W, height,
            )
        }
    }

    /** Tier Palette colour for the energy fill; `mid` shade, opaque. */
    private fun energyFillColor(tier: Tier): Int = OPAQUE or tier.signature.palette[Shade.MID]

    companion object {
        const val IMAGE_WIDTH = 176
        const val IMAGE_HEIGHT = 166

        // energy bar on the left
        const val ENERGY_X = 8
        const val ENERGY_Y = 18
        const val ENERGY_W = 12
        const val ENERGY_H = 54

        // progress arrow (vanilla 24x16 sprite)
        const val PROGRESS_X = 82
        const val PROGRESS_Y = 34
        const val PROGRESS_W = 24
        const val PROGRESS_H = 16

        // burn flame (vanilla 14x14 sprite), combustion generator only
        const val FLAME_X = 57
        const val FLAME_Y = 25
        const val FLAME_W = 14
        const val FLAME_H = 14

        const val SLOT_FRAME = 18

        // colours (ARGB)
        const val PANEL_COLOR = 0xFFC6C6C6.toInt()
        const val INSET_COLOR = 0xFF8B8B8B.toInt()
        const val BORDER_COLOR = 0xFF373737.toInt()
        const val ENERGY_BG = 0xFF1F1F1F.toInt()
        const val LABEL_COLOR = 0xFF404040.toInt()
        const val OPAQUE = 0xFF000000.toInt()

        const val ENERGY_TOOLTIP_KEY = "gui.${RTech.MOD_ID}.energy"

        // vanilla GUI sprites referenced by id; no Mojang pixels committed (ADR 0021)
        val SLOT_SPRITE: Identifier = Identifier.withDefaultNamespace("container/slot")
        val PROGRESS_SPRITE: Identifier = Identifier.withDefaultNamespace("container/furnace/burn_progress")
        val FLAME_SPRITE: Identifier = Identifier.withDefaultNamespace("container/furnace/lit_progress")

        /** Empty progress arrow backing; vanilla has no empty arrow sprite, drawn as a faint track. */
        val PROGRESS_BACK_SPRITE: Identifier = Identifier.withDefaultNamespace("container/furnace/burn_progress")

        /** Empty flame backing sprite; vanilla furnace draws nothing when unlit, so reuse lit sprite faintly. */
        val FLAME_BACK_SPRITE: Identifier = Identifier.withDefaultNamespace("container/furnace/lit_progress")
    }
}
