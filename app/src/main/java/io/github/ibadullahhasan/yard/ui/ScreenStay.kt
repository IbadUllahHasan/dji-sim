package io.github.ibadullahhasan.yard.ui

import io.github.ibadullahhasan.yard.protocol.Axes
import io.github.ibadullahhasan.yard.sim.SpeedMode
import kotlin.math.abs

/**
 * Real controller input keeps the screen on.
 * The radio streams centered sticks the whole time it is connected, so a
 * frame is input only when a stick or the wheel is past [DEADZONE].
 * Mode and return-to-home replies repeat on every button poll; only a
 * change counts. A press that already reached the activity is a rising edge.
 */
object ScreenStay {
    const val DEADZONE = 0.05f
    const val DEFAULT_TIMEOUT_MS = 60_000L

    /** At or above this, the phone is set to never sleep. */
    const val NEVER_SLEEP_MS = 30L * 60L * 1000L

    fun sticksMoved(axes: Axes): Boolean {
        return abs(axes.leftX) > DEADZONE ||
            abs(axes.leftY) > DEADZONE ||
            abs(axes.rightX) > DEADZONE ||
            abs(axes.rightY) > DEADZONE ||
            abs(axes.wheel) > DEADZONE
    }

    /**
     * [Settings.System.SCREEN_OFF_TIMEOUT] in milliseconds.
     * Missing or non-positive values fall back to one minute.
     */
    fun timeoutMs(settingMs: Int?): Long {
        if (settingMs == null || settingMs <= 0) return DEFAULT_TIMEOUT_MS
        return settingMs.toLong()
    }

    fun neverSleeps(timeoutMs: Long): Boolean = timeoutMs >= NEVER_SLEEP_MS

    /**
     * Last real input, and whether the screen should still be awake.
     * Call [clear] when the controller disconnects.
     */
    class Hold {
        private var lastInputMs: Long? = null
        private var mode: SpeedMode? = null
        private var returning: Boolean? = null

        /** True when this sample is past the deadzone and the window restarts. */
        fun sticks(axes: Axes, nowMs: Long): Boolean {
            if (!sticksMoved(axes)) return false
            mark(nowMs)
            return true
        }

        /**
         * The first value is the baseline the radio is already reporting.
         * A later repeat is not input. A different value is.
         */
        fun mode(next: SpeedMode, nowMs: Long): Boolean {
            val previous = mode
            mode = next
            if (previous == null || previous == next) return false
            mark(nowMs)
            return true
        }

        /** Same rule as [mode]: a repeated return-to-home value is not input. */
        fun returnHome(next: Boolean, nowMs: Long): Boolean {
            val previous = returning
            returning = next
            if (previous == null || previous == next) return false
            mark(nowMs)
            return true
        }

        /** Fn or camera-mode rising edge that already reached the activity. */
        fun press(nowMs: Long) {
            mark(nowMs)
        }

        fun clear() {
            lastInputMs = null
            mode = null
            returning = null
        }

        /**
         * Whether [FLAG_KEEP_SCREEN_ON] should still be set at [nowMs].
         * A never-sleep timeout stays awake after input and does not expire,
         * so the caller must not turn the screen off on its own timer.
         */
        fun awake(nowMs: Long, timeoutMs: Long): Boolean {
            val last = lastInputMs ?: return false
            if (neverSleeps(timeoutMs)) return true
            return nowMs - last < timeoutMs
        }

        /**
         * Delay until the keep-screen flag should be cleared.
         * Null when the screen is not held, or when the phone never sleeps.
         */
        fun clearAfterMs(nowMs: Long, timeoutMs: Long): Long? {
            if (!awake(nowMs, timeoutMs) || neverSleeps(timeoutMs)) return null
            val last = lastInputMs ?: return null
            return (last + timeoutMs - nowMs).coerceAtLeast(0L)
        }

        private fun mark(nowMs: Long) {
            lastInputMs = nowMs
        }
    }
}
