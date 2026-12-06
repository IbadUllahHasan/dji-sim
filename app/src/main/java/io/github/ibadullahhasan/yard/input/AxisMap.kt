package io.github.ibadullahhasan.yard.input

import io.github.ibadullahhasan.yard.protocol.Axes

/**
 * Corrections for a stick that feels backwards.
 * [apply] is the remote: sideways (yaw and roll) comes out opposite, and the old sideways flags are not used.
 * [touchSideways] is the on-screen sticks: left and right start opposite, and nothing else moves.
 */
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
    /** Remote sticks, after the packet is parsed. Sideways is opposite here. */
    fun apply(raw: Axes): Axes = correct(raw, oppositeSideways = true)

    private fun correct(raw: Axes, oppositeSideways: Boolean): Axes {
        var leftX = if (oppositeSideways) -raw.leftX else raw.leftX
        var leftY = if (invertLeftY) -raw.leftY else raw.leftY
        var rightX = if (oppositeSideways) -raw.rightX else raw.rightX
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

    /**
     * On-screen sticks. Sideways is opposite by default.
     * Up, down, the wheel, and the swaps stay put. The remote flags are not used here.
     */
    fun touchSideways(raw: Axes): Axes = raw.copy(
        leftX = -raw.leftX,
        rightX = -raw.rightX,
    )

    /** Stick picture. Swaps still choose sideways. A backwards fix does not flip the dot. */
    fun forDisplay(raw: Axes): Axes = copy(
        invertLeftX = false,
        invertLeftY = false,
        invertRightX = false,
        invertRightY = false,
        invertWheel = false,
    ).correct(raw, oppositeSideways = false)
}
