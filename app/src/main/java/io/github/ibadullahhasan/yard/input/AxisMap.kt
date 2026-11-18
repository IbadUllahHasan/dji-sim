package io.github.ibadullahhasan.yard.input

import io.github.ibadullahhasan.yard.protocol.Axes

/** Corrections for a stick that feels backwards. Applied to the remote only. */
data class AxisMap(
    val invertLeftX: Boolean = false,
    val invertLeftY: Boolean = false,
    val invertRightX: Boolean = false,
    val invertRightY: Boolean = false,
    val invertWheel: Boolean = false,
    val swapLeftAxes: Boolean = false,
    val swapRightAxes: Boolean = false,
    val swapSticks: Boolean = false,
) {
    fun apply(raw: Axes): Axes {
        var leftX = if (invertLeftX) -raw.leftX else raw.leftX
        var leftY = if (invertLeftY) -raw.leftY else raw.leftY
        var rightX = if (invertRightX) -raw.rightX else raw.rightX
        var rightY = if (invertRightY) -raw.rightY else raw.rightY
        val wheel = if (invertWheel) -raw.wheel else raw.wheel
        if (swapLeftAxes) {
            val held = leftX
            leftX = leftY
            leftY = held
        }
        if (swapRightAxes) {
            val held = rightX
            rightX = rightY
            rightY = held
        }
        if (swapSticks) {
            return Axes(leftX = rightX, leftY = rightY, rightX = leftX, rightY = leftY, wheel = wheel)
        }
        return Axes(leftX, leftY, rightX, rightY, wheel)
    }

    /** Stick picture. Swaps still choose sideways. A backwards fix does not flip the dot. */
    fun forDisplay(raw: Axes): Axes = copy(
        invertLeftX = false,
        invertLeftY = false,
        invertRightX = false,
        invertRightY = false,
        invertWheel = false,
    ).apply(raw)
}
