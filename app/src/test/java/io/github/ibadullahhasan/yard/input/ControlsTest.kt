package io.github.ibadullahhasan.yard.input

import io.github.ibadullahhasan.yard.protocol.Axes
import org.junit.Assert.assertEquals
import org.junit.Test

class ControlsTest {
    @Test
    fun leftStickClimbsAndYawsAndRightStickMoves() {
        val command = Controls.command(
            Axes(leftX = 0.25f, leftY = 0.5f, rightX = -0.75f, rightY = 0.125f, wheel = 0.3f),
        )
        assertEquals(0.5f, command.climb, 0.001f)
        assertEquals(0.25f, command.yaw, 0.001f)
        assertEquals(0.125f, command.pitch, 0.001f)
        assertEquals(-0.75f, command.roll, 0.001f)
        assertEquals(0.3f, command.wheel, 0.001f)
    }

    @Test
    fun aSample400msOldStillDrives() {
        val remote = Axes(0.2f, 0.4f, 0f, 0f, 0f)
        val touch = Axes.center()
        val choice = Controls.choose(remote, ageMs = 400L, touch)
        assertEquals(StickOrigin.REMOTE, choice.origin)
        assertEquals(Pace.SLOW, choice.pace)
        assertEquals(0.4f, choice.axes.leftY, 0.001f)
    }

    @Test
    fun aOneSecondGapYieldsToTouch() {
        val remote = Axes(1f, 1f, 1f, 1f, 1f)
        val touch = Axes(leftX = 0f, leftY = -0.2f, rightX = 0.3f, rightY = 0f, wheel = 0f)
        val choice = Controls.choose(remote, ageMs = 1000L, touch)
        assertEquals(StickOrigin.TOUCH, choice.origin)
        assertEquals(Pace.SILENT, choice.pace)
        assertEquals(0.3f, choice.axes.rightX, 0.001f)
    }
}
