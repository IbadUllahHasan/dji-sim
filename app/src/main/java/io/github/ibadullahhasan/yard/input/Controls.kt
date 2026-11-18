package io.github.ibadullahhasan.yard.input

import io.github.ibadullahhasan.yard.protocol.Axes

enum class Pace { LIVE, SLOW, SILENT }

enum class StickOrigin { REMOTE, TOUCH }

data class StickChoice(
    val axes: Axes,
    val origin: StickOrigin,
    val pace: Pace,
)

/**
 * Left stick climbs and rotates. Right stick moves forward, back, and sideways.
 * A remote sample is used until it is a full second old.
 */
object Controls {
    const val SLOW_AFTER_MS = 250L
    const val SILENT_AFTER_MS = 1000L

    data class Command(
        val climb: Float,
        val yaw: Float,
        val pitch: Float,
        val roll: Float,
        val wheel: Float,
    )

    fun command(axes: Axes): Command {
        return Command(
            climb = axes.leftY,
            yaw = axes.leftX,
            pitch = axes.rightY,
            roll = axes.rightX,
            wheel = axes.wheel,
        )
    }

    fun choose(remote: Axes?, ageMs: Long?, touch: Axes): StickChoice {
        if (remote != null && ageMs != null && ageMs < SILENT_AFTER_MS) {
            val pace = if (ageMs > SLOW_AFTER_MS) Pace.SLOW else Pace.LIVE
            return StickChoice(remote, StickOrigin.REMOTE, pace)
        }
        return StickChoice(touch, StickOrigin.TOUCH, Pace.SILENT)
    }
}
