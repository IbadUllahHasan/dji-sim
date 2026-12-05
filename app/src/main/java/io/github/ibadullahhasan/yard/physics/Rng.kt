package io.github.ibadullahhasan.yard.physics

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

/** Seeded SplitMix64 with a cached Box-Muller sample. No allocations. */
internal class Rng(seed: Long) {
    private var state: ULong = seed.toULong()
    private var spare: Double = 0.0
    private var hasSpare: Boolean = false

    fun reseed(seed: Long) {
        state = seed.toULong()
        spare = 0.0
        hasSpare = false
    }

    fun gauss(): Double {
        if (hasSpare) {
            hasSpare = false
            return spare
        }
        val u1 = nextOpen()
        val u2 = nextOpen()
        val mag = sqrt(-2.0 * ln(u1))
        val ang = 2.0 * PI * u2
        spare = mag * sin(ang)
        hasSpare = true
        return mag * cos(ang)
    }

    private fun nextOpen(): Double {
        var z = state + 0x9E3779B97F4A7C15u
        state = z
        z = (z xor (z shr 30)) * 0xBF58476D1CE4E5B9u
        z = (z xor (z shr 27)) * 0x94D049BB133111EBu
        z = z xor (z shr 31)
        val bits = (z shr 11) and ((1uL shl 53) - 1uL)
        return (bits.toDouble() + 1.0) / (1L shl 53).toDouble()
    }
}
