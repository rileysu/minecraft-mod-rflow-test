package com.rileysu.rtech.machine

/** Where a slot sits in the machine screen, in pixels from the screen's top left. */
data class SlotSpot(val x: Int, val y: Int)

/** The progress a machine draws: an arrow for work, a flame for burning. */
enum class ProgressStyle { ARROW, FLAME }

/** The layout every machine screen shares (ADR 0015 slots, vanilla furnace proportions). */
object MachineGui {
    const val WIDTH = 176
    const val HEIGHT = 166
    const val INVENTORY_X = 8
    const val INVENTORY_Y = 84
    const val SLOT_SIZE = 18

    /** The energy bar on the left. */
    const val BAR_X = 10
    const val BAR_Y = 17
    const val BAR_WIDTH = 12
    const val BAR_HEIGHT = 52

    /** The progress sprite, between the input and output columns. */
    const val PROGRESS_X = 79
    const val PROGRESS_Y = 35

    private const val INPUT_X = 56
    private const val FUEL_X = 26
    private const val OUTPUT_X = 116
    private const val MIDDLE_Y = 35

    /** The spot of each slot of [layout] in slot order: inputs in a column, then fuel, then outputs in a column. */
    fun slots(layout: SlotLayout): List<SlotSpot> =
        column(INPUT_X, layout.inputs) + column(FUEL_X, layout.fuel) + column(OUTPUT_X, layout.outputs)

    private fun column(x: Int, count: Int): List<SlotSpot> =
        List(count) { SlotSpot(x, MIDDLE_Y - (count - 1) * SLOT_SIZE / 2 + it * SLOT_SIZE) }
}
