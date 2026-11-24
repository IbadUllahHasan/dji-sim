package io.github.ibadullahhasan.yard.usb

/** One connect, five seconds after launch. A later tick does not try again. */
internal class LaunchConnect(private val delayMs: Long = DELAY_MS) {
    private var fired = false

    fun ready(elapsedMs: Long): Boolean {
        if (fired || elapsedMs < delayMs) return false
        fired = true
        return true
    }

    companion object {
        const val DELAY_MS = 5_000L
    }
}
