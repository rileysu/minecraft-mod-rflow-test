package com.rileysu.rtech.wrench

import com.rileysu.rtech.cable.CableBlock
import com.rileysu.rtech.cable.CableConnection
import com.rileysu.rtech.cable.connection
import com.rileysu.rtech.machine.MachineBlock
import net.minecraft.core.Direction
import net.minecraft.world.level.block.state.BlockState

/**
 * The Wrench (spec #48, glossary): the tool that toggles a single cable connection and rotates a
 * machine. The blocks call [toggleConnection] and [Wrench.rotateMachine] from their server-side
 * `useItemOn`, so the decisions are pure blockstate transforms with no world (ADR 0028, Wrench).
 */
object Wrench {

    /** Rotates [state]'s machine `facing` one step clockwise (ADR 0015). */
    fun rotateMachine(state: BlockState): BlockState =
        state.setValue(MachineBlock.FACING, state.getValue(MachineBlock.FACING).clockWise)
}

/**
 * Toggles [state]'s [direction] face between connected and disabled (ADR 0028, Wrench): a connected
 * face (`cable`/`endpoint`) becomes `disabled`, any other face reconnects as `cable`. Every other
 * face is left unchanged. [state] must be a [CableBlock] blockstate.
 */
fun toggleConnection(state: BlockState, direction: Direction): BlockState {
    val property = CableConnection.property(direction)
    val next = if (state.connection(direction).connected) CableConnection.DISABLED else CableConnection.CABLE
    return state.setValue(property, next)
}