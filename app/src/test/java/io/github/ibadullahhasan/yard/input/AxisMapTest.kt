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
        assertEquals(raw.rightY, mapped.rightY, 0.001f)
        assertEquals(-raw.leftX, mapped.leftX, 0.001f)
        assertEquals(-raw.rightX, mapped.rightX, 0.001f)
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
    fun sidewaysStartsOppositeOnScreenAndOnTheRemote() {
        val touched = AxisMap().touchSideways(raw)
        val onScreen = Controls.command(touched)
        val remoteAxes = AxisMap().apply(raw)
        val remote = Controls.command(remoteAxes)
        assertEquals(-raw.leftX, onScreen.yaw, 0.001f)
        assertEquals(-raw.rightX, onScreen.roll, 0.001f)
        assertEquals(raw.leftY, onScreen.climb, 0.001f)
        assertEquals(raw.rightY, onScreen.pitch, 0.001f)
        assertEquals(raw.wheel, touched.wheel, 0.001f)
        assertEquals(-raw.leftX, remote.yaw, 0.001f)
        assertEquals(-raw.rightX, remote.roll, 0.001f)
        assertEquals(raw.leftY, remote.climb, 0.001f)
        assertEquals(raw.rightY, remote.pitch, 0.001f)
        assertEquals(raw.wheel, remoteAxes.wheel, 0.001f)
        val flagged = AxisMap(invertLeftX = true, invertRightX = true)
        assertEquals(-raw.leftX, flagged.apply(raw).leftX, 0.001f)
        assertEquals(-raw.rightX, flagged.apply(raw).rightX, 0.001f)
        assertEquals(-raw.leftX, flagged.touchSideways(raw).leftX, 0.001f)
        assertEquals(raw.leftX, flagged.forDisplay(raw).leftX, 0.001f)
        assertEquals(raw.rightX, flagged.forDisplay(raw).rightX, 0.001f)
    }

    @Test
    fun swapSticksTradesLeftAndRight() {
        val mapped = AxisMap(swapSticks = true).apply(raw)
        assertEquals(-raw.rightX, mapped.leftX, 0.001f)
        assertEquals(raw.rightY, mapped.leftY, 0.001f)
        assertEquals(-raw.leftX, mapped.rightX, 0.001f)
        assertEquals(raw.leftY, mapped.rightY, 0.001f)
    }
}
