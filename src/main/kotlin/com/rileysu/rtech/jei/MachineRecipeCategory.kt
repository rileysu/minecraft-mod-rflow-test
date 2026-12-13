package com.rileysu.rtech.jei

import com.rileysu.rtech.RegisteredMachine
import com.rileysu.rtech.recipe.MachineRecipe
import com.rileysu.rtech.recipe.MachineRecipeKind
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder
import mezz.jei.api.gui.drawable.IDrawable
import mezz.jei.api.gui.ingredient.IRecipeSlotsView
import mezz.jei.api.helpers.IGuiHelper
import mezz.jei.api.recipe.IFocusGroup
import mezz.jei.api.recipe.RecipeIngredientRole
import mezz.jei.api.recipe.category.AbstractRecipeCategory
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack

/**
 * One JEI category for one [MachineRecipeKind]. It lays out the recipe's slots and draws the [RecipeDisplay]
 * labels, and holds no formatting of its own (ADR 0029).
 */
class MachineRecipeCategory(
    kind: MachineRecipeKind,
    title: String,
    machine: RegisteredMachine<*>,
    private val guiHelper: IGuiHelper,
) : AbstractRecipeCategory<MachineRecipe>(
    kind.jeiType(),
    Component.literal(title),
    guiHelper.createDrawableItemLike(machine.item.get()),
    WIDTH,
    HEIGHT,
) {
    private val arrow: IDrawable = guiHelper.getRecipeArrow()

    override fun setRecipe(builder: IRecipeLayoutBuilder, recipe: MachineRecipe, focuses: IFocusGroup) {
        recipe.inputs.forEachIndexed { row, input ->
            builder.addInputSlot(0, row * SLOT).addItemStacks(input.ingredient().items().map { ItemStack(it.value(), input.count()) }.toList())
        }
        recipe.outputs.forEachIndexed { row, output ->
            builder.addOutputSlot(OUTPUT_X, row * SLOT).add(ItemStack(output.item))
        }
    }

    override fun draw(recipe: MachineRecipe, slots: IRecipeSlotsView, graphics: GuiGraphicsExtractor, mouseX: Double, mouseY: Double) {
        val font = Minecraft.getInstance().font
        val display = RecipeDisplay.of(recipe)
        arrow.draw(graphics, ARROW_X, 0)
        display.outputs.forEachIndexed { row, label ->
            graphics.text(font, label, LABEL_X, row * SLOT + 5, TEXT_COLOR, false)
        }
        val textTop = maxOf(recipe.inputs.size, recipe.outputs.size) * SLOT + 2
        graphics.text(font, display.requirement, 0, textTop, TEXT_COLOR, false)
        graphics.text(font, display.time, 0, textTop + LINE, TEXT_COLOR, false)
    }

    private companion object {
        const val SLOT = 18
        const val ARROW_X = 24
        const val OUTPUT_X = 52
        const val LABEL_X = OUTPUT_X + SLOT + 2
        const val LINE = 10
        const val WIDTH = 110
        const val HEIGHT = 3 * SLOT + 2 + 2 * LINE
        const val TEXT_COLOR = 0xFF404040.toInt()
    }
}
