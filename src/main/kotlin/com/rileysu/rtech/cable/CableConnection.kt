package com.rileysu.rtech.cable

import net.minecraft.core.Direction
import net.minecraft.util.StringRepresentable
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.EnumProperty

/**
 * A cable face's connection (ADR 0028): [NONE] nothing adjacent, [CABLE] another cable (any
 * tier), [ENDPOINT] an adjacent block exposing `Capabilities.Energy.BLOCK` on that face,
 * [DISABLED] turned off (Wrench), never re-enabled by neighbour changes. Stored per direction
 * in the blockstate.
 */
enum class CableConnection(private val key: String) : StringRepresentable {
    NONE("none"),
    CABLE("cable"),
    ENDPOINT("endpoint"),
    DISABLED("disabled"),
    ;

    override fun getSerializedName(): String = key

    /** Whether this face carries a link (cable-to-cable or cable-to-block); disabled and empty don't. */
    val connected: Boolean get() = this == CABLE || this == ENDPOINT

    companion object {
        /** Blockstate property for [direction]; `north`/`east`/`south`/`west`/`up`/`down`. */
        fun property(direction: Direction): EnumProperty<CableConnection> = when (direction) {
            Direction.NORTH -> NORTH
            Direction.EAST -> EAST
            Direction.SOUTH -> SOUTH
            Direction.WEST -> WEST
            Direction.UP -> UP
            Direction.DOWN -> DOWN
        }

        /** The blockstate property name for [direction]. */
        fun propertyName(direction: Direction): String = direction.serializedName

        val NORTH: EnumProperty<CableConnection> = EnumProperty.create("north", CableConnection::class.java)
        val EAST: EnumProperty<CableConnection> = EnumProperty.create("east", CableConnection::class.java)
        val SOUTH: EnumProperty<CableConnection> = EnumProperty.create("south", CableConnection::class.java)
        val WEST: EnumProperty<CableConnection> = EnumProperty.create("west", CableConnection::class.java)
        val UP: EnumProperty<CableConnection> = EnumProperty.create("up", CableConnection::class.java)
        val DOWN: EnumProperty<CableConnection> = EnumProperty.create("down", CableConnection::class.java)

        /** Every per-face property. */
        val ALL: List<EnumProperty<CableConnection>> = listOf(NORTH, SOUTH, EAST, WEST, UP, DOWN)
    }
}

/** The [CableConnection] on [state]'s [direction] face. */
fun BlockState.connection(direction: Direction): CableConnection = getValue(CableConnection.property(direction))
