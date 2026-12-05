package io.github.ibadullahhasan.yard.input

import io.github.ibadullahhasan.yard.protocol.Axes
import org.junit.Assert.assertEquals
import org.junit.Test

class AxisMapTest {
    private val raw = Axes(leftX = 0.2f, leftY = -0.4f, rightX = 0.6f, rightY = 0.8f, wheel = 0.1f)

    @Test
    fun invertFlipsOneAxis() {
        val mapped = AxisMap(invertLeftY = true).apply(raw)
        assertEquals(0.4f, mapped.leftY, 0.001f)
        assertEquals(raw.leftX, mapped.leftX, 0.001f)
    }

    @Test
    fun displayKeepsSidewaysDirectionWhenThatAxisIsFlipped() {
        val map = AxisMap(invertLeftX = true, invertRightX = true, swapRightAxes = true)
        val shown = map.forDisplay(raw)
        assertEquals(raw.leftX, shown.leftX, 0.001f)
        assertEquals(raw.rightY, shown.rightX, 0.001f)
        assertEquals(-raw.leftX, map.apply(raw).leftX, 0.001f)
    }

    @Test
    fun sidewaysTogglesReverseOnScreenCommandsAndLeaveTheRest() {
        val off = AxisMap().touchSideways(raw)
        val on = AxisMap(invertLeftX = true, invertRightX = true).touchSideways(raw)
        val offCommand = Controls.command(off)
        val onCommand = Controls.command(on)
        assertEquals(-offCommand.yaw, onCommand.yaw, 0.001f)
        assertEquals(-offCommand.roll, onCommand.roll, 0.001f)
        assertEquals(offCommand.climb, onCommand.climb, 0.001f)
        assertEquals(offCommand.pitch, onCommand.pitch, 0.001f)
        assertEquals(raw.leftY, on.leftY, 0.001f)
        assertEquals(raw.rightY, on.rightY, 0.001f)
        assertEquals(raw.wheel, on.wheel, 0.001f)
    }

    @Test
    fun eachSidewaysToggleFlipsOnlyThatStick() {
        val left = AxisMap(invertLeftX = true).touchSideways(raw)
        val right = AxisMap(invertRightX = true).touchSideways(raw)
        assertEquals(-raw.leftX, left.leftX, 0.001f)
        assertEquals(raw.rightX, left.rightX, 0.001f)
        assertEquals(raw.leftX, right.leftX, 0.001f)
        assertEquals(-raw.rightX, right.rightX, 0.001f)
        assertEquals(-raw.leftX, AxisMap(invertLeftX = true).apply(raw).leftX, 0.001f)
    }

    @Test
    fun swapSticksTradesLeftAndRight() {
        val mapped = AxisMap(swapSticks = true).apply(raw)
        assertEquals(raw.rightX, mapped.leftX, 0.001f)
        assertEquals(raw.rightY, mapped.leftY, 0.001f)
        assertEquals(raw.leftX, mapped.rightX, 0.001f)
        assertEquals(raw.leftY, mapped.rightY, 0.001f)
    }
}
