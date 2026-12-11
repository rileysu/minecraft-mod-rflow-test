package com.rileysu.rtech.machine

/** How far a machine is through its work: [current] of [total], `NONE` when idle. A Generator's is its burn. */
data class Progress(val current: Int, val total: Int) {

    /** Whether the machine is working. */
    val isActive: Boolean get() = current > 0 && total > 0

    /** [current] over [total], from 0 to 1. */
    val fraction: Float get() = if (isActive) (current.toFloat() / total).coerceIn(0f, 1f) else 0f

    companion object {
        val NONE = Progress(0, 0)
    }
}

/**
 * What a machine screen shows: the FE stored, the buffer's size and the [progress]. A menu syncs it as 16-bit
 * [WORDS], since a container data value travels as a short and a tier 5 buffer holds 2,560,000 FE.
 */
data class MachineStatus(val energy: Int, val capacity: Int, val progress: Progress) {

    /** The [index]th word, an unsigned 16-bit value. */
    fun word(index: Int): Int = when (index) {
        ENERGY_LOW -> energy and WORD_MASK
        ENERGY_HIGH -> energy ushr WORD_BITS
        CAPACITY_LOW -> capacity and WORD_MASK
        CAPACITY_HIGH -> capacity ushr WORD_BITS
        PROGRESS_CURRENT -> progress.current and WORD_MASK
        PROGRESS_TOTAL -> progress.total and WORD_MASK
        else -> throw IndexOutOfBoundsException("word $index of $WORDS")
    }

    companion object {
        /** How many words a status is made of. */
        const val WORDS = 6

        val EMPTY = MachineStatus(0, 0, Progress.NONE)

        private const val ENERGY_LOW = 0
        private const val ENERGY_HIGH = 1
        private const val CAPACITY_LOW = 2
        private const val CAPACITY_HIGH = 3
        private const val PROGRESS_CURRENT = 4
        private const val PROGRESS_TOTAL = 5
        private const val WORD_BITS = 16
        private const val WORD_MASK = 0xFFFF

        /** Builds a status from [word], which may hand back a word sign extended from a short. */
        fun of(word: (Int) -> Int): MachineStatus {
            fun unsigned(index: Int) = word(index) and WORD_MASK
            return MachineStatus(
                energy = unsigned(ENERGY_HIGH) shl WORD_BITS or unsigned(ENERGY_LOW),
                capacity = unsigned(CAPACITY_HIGH) shl WORD_BITS or unsigned(CAPACITY_LOW),
                progress = Progress(unsigned(PROGRESS_CURRENT), unsigned(PROGRESS_TOTAL)),
            )
        }
    }
}
