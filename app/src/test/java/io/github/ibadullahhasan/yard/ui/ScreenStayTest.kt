package io.github.ibadullahhasan.yard.ui

import io.github.ibadullahhasan.yard.protocol.Axes
import io.github.ibadullahhasan.yard.sim.SpeedMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenStayTest {
    @Test
    fun movedSticksKeepTheScreenAwake() {
        val hold = ScreenStay.Hold()
        assertTrue(hold.sticks(moved(), nowMs = 1_000L))
        assertTrue(hold.awake(nowMs = 1_000L, timeoutMs = 60_000L))
        assertTrue(hold.awake(nowMs = 60_999L, timeoutMs = 60_000L))
        assertEquals(60_000L, hold.clearAfterMs(nowMs = 1_000L, timeoutMs = 60_000L))
    }

    @Test
    fun anyAxisOrTheWheelPastTheDeadzoneIsMovement() {
        val edge = ScreenStay.DEADZONE
        assertFalse(ScreenStay.sticksMoved(Axes.center()))
        assertFalse(ScreenStay.sticksMoved(Axes(edge, -edge, edge, -edge, edge)))
        assertTrue(ScreenStay.sticksMoved(Axes(edge + 0.01f, 0f, 0f, 0f, 0f)))
        assertTrue(ScreenStay.sticksMoved(Axes(0f, -(edge + 0.01f), 0f, 0f, 0f)))
        assertTrue(ScreenStay.sticksMoved(Axes(0f, 0f, edge + 0.01f, 0f, 0f)))
        assertTrue(ScreenStay.sticksMoved(Axes(0f, 0f, 0f, -(edge + 0.01f), 0f)))
        assertTrue(ScreenStay.sticksMoved(Axes(0f, 0f, 0f, 0f, edge + 0.01f)))
    }

    @Test
    fun centeredSticksDoNotRefreshTheDeadline() {
        val hold = ScreenStay.Hold()
        assertTrue(hold.sticks(moved(), nowMs = 1_000L))
        assertFalse(hold.sticks(Axes.center(), nowMs = 30_000L))
        assertEquals(31_000L, hold.clearAfterMs(nowMs = 30_000L, timeoutMs = 60_000L))
        assertTrue(hold.awake(nowMs = 60_999L, timeoutMs = 60_000L))
        assertFalse(hold.awake(nowMs = 61_000L, timeoutMs = 60_000L))
    }

    @Test
    fun afterTheTimeoutWithNoNewInputAwakeIsFalse() {
        val hold = ScreenStay.Hold()
        hold.sticks(moved(), nowMs = 5_000L)
        assertTrue(hold.awake(nowMs = 64_999L, timeoutMs = 60_000L))
        assertFalse(hold.awake(nowMs = 65_000L, timeoutMs = 60_000L))
        assertNull(hold.clearAfterMs(nowMs = 65_000L, timeoutMs = 60_000L))
    }

    @Test
    fun aLaterInputStartsANewWindow() {
        val hold = ScreenStay.Hold()
        hold.sticks(moved(), nowMs = 1_000L)
        assertFalse(hold.awake(nowMs = 61_000L, timeoutMs = 60_000L))
        assertTrue(hold.sticks(moved(), nowMs = 90_000L))
        assertTrue(hold.awake(nowMs = 90_000L, timeoutMs = 60_000L))
        assertTrue(hold.awake(nowMs = 149_999L, timeoutMs = 60_000L))
        assertFalse(hold.awake(nowMs = 150_000L, timeoutMs = 60_000L))
        assertEquals(60_000L, hold.clearAfterMs(nowMs = 90_000L, timeoutMs = 60_000L))
    }

    @Test
    fun aRepeatedModeValueIsNotInputAndAChangedModeIs() {
        val hold = ScreenStay.Hold()
        assertFalse(hold.mode(SpeedMode.NORMAL, nowMs = 1_000L))
        assertFalse(hold.awake(nowMs = 1_000L, timeoutMs = 60_000L))
        assertFalse(hold.mode(SpeedMode.NORMAL, nowMs = 20_000L))
        assertFalse(hold.awake(nowMs = 20_000L, timeoutMs = 60_000L))
        assertTrue(hold.mode(SpeedMode.SPORT, nowMs = 30_000L))
        assertTrue(hold.awake(nowMs = 30_000L, timeoutMs = 60_000L))
        assertFalse(hold.mode(SpeedMode.SPORT, nowMs = 40_000L))
        assertTrue(hold.awake(nowMs = 89_999L, timeoutMs = 60_000L))
        assertFalse(hold.awake(nowMs = 90_000L, timeoutMs = 60_000L))
    }

    @Test
    fun aRepeatedReturnIsNotInputAndAChangeIs() {
        val hold = ScreenStay.Hold()
        assertFalse(hold.returnHome(false, nowMs = 1_000L))
        assertFalse(hold.returnHome(false, nowMs = 2_000L))
        assertFalse(hold.awake(nowMs = 2_000L, timeoutMs = 60_000L))
        assertTrue(hold.returnHome(true, nowMs = 3_000L))
        assertTrue(hold.awake(nowMs = 62_999L, timeoutMs = 60_000L))
        assertFalse(hold.returnHome(true, nowMs = 4_000L))
        assertFalse(hold.awake(nowMs = 63_000L, timeoutMs = 60_000L))
        assertTrue(hold.returnHome(false, nowMs = 70_000L))
        assertTrue(hold.awake(nowMs = 70_000L, timeoutMs = 60_000L))
    }

    @Test
    fun aPressStartsAWindow() {
        val hold = ScreenStay.Hold()
        hold.press(nowMs = 10_000L)
        assertTrue(hold.awake(nowMs = 10_000L, timeoutMs = 60_000L))
        assertFalse(hold.awake(nowMs = 70_000L, timeoutMs = 60_000L))
    }

    @Test
    fun clearingTheHoldDropsTheWindowAndTheBaseline() {
        val hold = ScreenStay.Hold()
        hold.sticks(moved(), nowMs = 1_000L)
        hold.mode(SpeedMode.NORMAL, nowMs = 1_000L)
        hold.returnHome(false, nowMs = 1_000L)
        hold.clear()
        assertFalse(hold.awake(nowMs = 1_000L, timeoutMs = 60_000L))
        assertFalse(hold.mode(SpeedMode.NORMAL, nowMs = 2_000L))
        assertFalse(hold.returnHome(false, nowMs = 2_000L))
        assertFalse(hold.awake(nowMs = 2_000L, timeoutMs = 60_000L))
    }

    @Test
    fun aMissingOrNonPositiveTimeoutFallsBackToOneMinute() {
        assertEquals(60_000L, ScreenStay.timeoutMs(null))
        assertEquals(60_000L, ScreenStay.timeoutMs(0))
        assertEquals(60_000L, ScreenStay.timeoutMs(-1))
        assertEquals(15_000L, ScreenStay.timeoutMs(15_000))
    }

    @Test
    fun thirtyMinutesOrMoreDoesNotExpireTheHold() {
        val hold = ScreenStay.Hold()
        val timeout = ScreenStay.NEVER_SLEEP_MS
        assertTrue(ScreenStay.neverSleeps(timeout))
        assertFalse(ScreenStay.neverSleeps(timeout - 1L))
        assertTrue(ScreenStay.neverSleeps(ScreenStay.timeoutMs(Int.MAX_VALUE)))
        assertTrue(hold.sticks(moved(), nowMs = 5_000L))
        assertTrue(hold.awake(nowMs = 5_000L + timeout + 60_000L, timeoutMs = timeout))
        assertNull(hold.clearAfterMs(nowMs = 5_000L, timeoutMs = timeout))
        val shorter = timeout - 1L
        assertTrue(hold.awake(nowMs = 5_000L + shorter - 1L, timeoutMs = shorter))
        assertFalse(hold.awake(nowMs = 5_000L + shorter, timeoutMs = shorter))
    }

    private fun moved() = Axes(leftX = 0.2f, leftY = 0f, rightX = 0f, rightY = 0f, wheel = 0f)
}
