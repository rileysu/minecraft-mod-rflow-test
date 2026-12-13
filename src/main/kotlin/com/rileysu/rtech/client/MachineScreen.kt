package com.rileysu.rtech.client

import com.rileysu.rtech.machine.EnergyText
import com.rileysu.rtech.machine.MachineGui
import com.rileysu.rtech.machine.MachineMenu
import com.rileysu.rtech.machine.ProgressStyle
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.world.entity.player.Inventory

/**
 * The screen every machine shares (ADR 0023 style, no Mojang pixels committed): panels from `fill`, slots, the
 * progress arrow and the flame as vanilla sprites by id, and an energy bar filled in the tier's Palette.
 */
class MachineScreen(menu: MachineMenu, inventory: Inventory, title: Component) :
    AbstractContainerScreen<MachineMenu>(menu, inventory, title, MachineGui.WIDTH, MachineGui.HEIGHT) {

    private val palette = menu.tier.signature.palette

    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        super.extractBackground(graphics, mouseX, mouseY, a)
        panel(graphics)
        menu.slots.forEach { slot ->
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT, leftPos + slot.x - 1, topPos + slot.y - 1, MachineGui.SLOT_SIZE, MachineGui.SLOT_SIZE)
        }
        if (menu.machine.powered) energyBar(graphics)
        progress(graphics)
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, xm: Int, ym: Int) {
        super.extractLabels(graphics, xm, ym)
        if (menu.machine.powered) graphics.text(font, EnergyText.short(menu.status.energy), SHORT_LABEL_X, SHORT_LABEL_Y, LABEL_COLOR, false)
    }

    override fun extractTooltip(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        super.extractTooltip(graphics, mouseX, mouseY)
        val overBar = menu.machine.powered && mouseX - leftPos in MachineGui.BAR_X until MachineGui.BAR_X + MachineGui.BAR_WIDTH &&
            mouseY - topPos in MachineGui.BAR_Y until MachineGui.BAR_Y + MachineGui.BAR_HEIGHT
        if (overBar) {
            val status = menu.status
            graphics.setTooltipForNextFrame(font, Component.literal(EnergyText.exact(status.energy, status.capacity)), mouseX, mouseY)
        }
    }

    private fun panel(graphics: GuiGraphicsExtractor) {
        val right = leftPos + imageWidth
        val bottom = topPos + imageHeight
        graphics.fill(leftPos, topPos, right, bottom, PANEL_SHADOW)
        graphics.fill(leftPos, topPos, right - 2, bottom - 2, PANEL_LIGHT)
        graphics.fill(leftPos + 2, topPos + 2, right - 2, bottom - 2, PANEL)
    }

    private fun energyBar(graphics: GuiGraphicsExtractor) {
        val x = leftPos + MachineGui.BAR_X
        val y = topPos + MachineGui.BAR_Y
        val status = menu.status
        graphics.fill(x - 1, y - 1, x + MachineGui.BAR_WIDTH + 1, y + MachineGui.BAR_HEIGHT + 1, opaque(palette.darkest))
        graphics.fill(x, y, x + MachineGui.BAR_WIDTH, y + MachineGui.BAR_HEIGHT, EMPTY_BAR)
        val filled = EnergyText.barFill(status.energy, status.capacity, MachineGui.BAR_HEIGHT)
        val top = y + MachineGui.BAR_HEIGHT - filled
        graphics.fill(x, top, x + MachineGui.BAR_WIDTH, y + MachineGui.BAR_HEIGHT, opaque(palette.mid))
        graphics.fill(x, top, x + 2, y + MachineGui.BAR_HEIGHT, opaque(palette.light))
        graphics.fill(x + MachineGui.BAR_WIDTH - 2, top, x + MachineGui.BAR_WIDTH, y + MachineGui.BAR_HEIGHT, opaque(palette.dark))
    }

    private fun progress(graphics: GuiGraphicsExtractor) {
        val fraction = menu.status.progress.fraction
        val x = leftPos + MachineGui.PROGRESS_X
        val y = topPos + MachineGui.PROGRESS_Y
        when (menu.machine.progress) {
            ProgressStyle.ARROW -> {
                graphics.fill(x, y + ARROW_TRACK_TOP, x + ARROW_WIDTH - 2, y + ARROW_TRACK_TOP + ARROW_TRACK_HEIGHT, ARROW_TRACK)
                val width = Math.ceil((fraction * ARROW_WIDTH).toDouble()).toInt()
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, ARROW, ARROW_WIDTH, ARROW_HEIGHT, 0, 0, x, y - 1, width, ARROW_HEIGHT)
            }
            ProgressStyle.FLAME -> if (fraction > 0f) {
                val height = Math.ceil((fraction * (FLAME_SIZE - 1)).toDouble()).toInt() + 1
                graphics.blitSprite(
                    RenderPipelines.GUI_TEXTURED, FLAME, FLAME_SIZE, FLAME_SIZE, 0, FLAME_SIZE - height,
                    x + FLAME_OFFSET, y + FLAME_OFFSET + FLAME_SIZE - height, FLAME_SIZE, height,
                )
            }
        }
    }

    private fun opaque(rgb: Int): Int = rgb or OPAQUE

    private companion object {
        val SLOT: Identifier = Identifier.withDefaultNamespace("container/slot")
        val ARROW: Identifier = Identifier.withDefaultNamespace("container/furnace/burn_progress")
        val FLAME: Identifier = Identifier.withDefaultNamespace("container/furnace/lit_progress")
        const val ARROW_WIDTH = 24
        const val ARROW_HEIGHT = 16
        const val ARROW_TRACK_TOP = 5
        const val ARROW_TRACK_HEIGHT = 5
        const val ARROW_TRACK = 0xFF8B8B8B.toInt()
        const val FLAME_SIZE = 14
        const val FLAME_OFFSET = 1
        const val OPAQUE = 0xFF000000.toInt()
        const val PANEL = 0xFFC6C6C6.toInt()
        const val PANEL_LIGHT = 0xFFFFFFFF.toInt()
        const val PANEL_SHADOW = 0xFF555555.toInt()
        const val EMPTY_BAR = 0xFF373737.toInt()
        const val LABEL_COLOR = 0xFF404040.toInt()
        const val SHORT_LABEL_X = 26
        const val SHORT_LABEL_Y = 61
    }
}
