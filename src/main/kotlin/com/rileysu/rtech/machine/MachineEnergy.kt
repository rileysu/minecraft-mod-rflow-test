package com.rileysu.rtech.machine

import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler

/**
 * What a machine's [MachineEnergy] lets other blocks do (ADR 0028). A consumer only takes energy, so it
 * is a consumer on an Energy network, a provider only gives it, so it is a provider, and storage does both.
 */
sealed interface EnergyPorts {
    val capacity: Int

    /** Holds nothing, like a machine that burns fuel instead of using energy. */
    data object None : EnergyPorts {
        override val capacity: Int = 0
    }

    /** Takes up to [capacity] and never gives, like every machine. */
    data class Consumer(override val capacity: Int) : EnergyPorts

    /** Gives up to [perExtract] FE per call and never takes, like every Generator. */
    data class Provider(override val capacity: Int, val perExtract: Int) : EnergyPorts

    /** Takes and gives up to [perCall] FE per call, like every Battery, so a network treats it as storage. */
    data class Storage(override val capacity: Int, val perCall: Int) : EnergyPorts
}

/**
 * A machine's energy buffer, exposed as the `EnergyHandler` on every face. The outside only moves energy in
 * the direction its [EnergyPorts] allow, while the machine itself uses [add] and [spend] to make and use it.
 */
class MachineEnergy(ports: EnergyPorts, private val changed: () -> Unit) : SimpleEnergyHandler(ports.capacity, 0, 0) {

    init {
        retune(ports)
    }

    /** FE held now. */
    val stored: Int get() = energy

    /** FE that still fits. */
    val room: Int get() = capacity - energy

    /** Changes the buffer and ports, as a raised tier does; energy above the new capacity is cut. */
    fun retune(ports: EnergyPorts) {
        capacity = ports.capacity
        when (ports) {
            EnergyPorts.None -> {
                maxInsert = 0
                maxExtract = 0
            }
            is EnergyPorts.Consumer -> {
                maxInsert = ports.capacity
                maxExtract = 0
            }
            is EnergyPorts.Provider -> {
                maxInsert = 0
                maxExtract = ports.perExtract
            }
            is EnergyPorts.Storage -> {
                maxInsert = ports.perCall
                maxExtract = ports.perCall
            }
        }
        if (energy > ports.capacity) set(ports.capacity)
    }

    /** Makes up to [amount] FE, as far as there is room, and returns what was made. */
    fun add(amount: Int): Int = minOf(amount, room).also { set(energy + it) }

    /** Uses [amount] FE and returns whether the machine had that much. */
    fun spend(amount: Int): Boolean = (energy >= amount).also { if (it) set(energy - amount) }

    override fun onEnergyChanged(previousAmount: Int) = changed()
}
