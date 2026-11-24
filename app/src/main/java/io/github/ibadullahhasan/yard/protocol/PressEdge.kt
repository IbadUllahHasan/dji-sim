package io.github.ibadullahhasan.yard.protocol

/** Fires once when a held button goes down. A hold does not repeat. */
internal class PressEdge {
    private var down = false

    fun rising(held: Boolean): Boolean {
        val fire = held && !down
        down = held
        return fire
    }
}
