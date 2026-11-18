package io.github.ibadullahhasan.yard.sim

import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AircraftTest {
    @Test
    fun centeredSticksSettleToAHover() {
        var state = AircraftState.start().copy(y = 6f, vx = 8f, vy = 2f)
        repeat(400) {
            state = Aircraft.step(state, FlightCommand(), 0.02f)
        }
        assertTrue(hypot(state.vx, state.vz) < 0.05f)
        assertEquals(0f, state.vy, 0.05f)
        assertTrue(state.y > 5f)
    }

    @Test
    fun aCenteredLeftStickDoesNotStopARightStickMove() {
        var state = AircraftState.start().copy(y = 5f)
        val command = FlightCommand(pitch = 1f, climb = 0f, yaw = 0f)
        repeat(100) {
            state = Aircraft.step(state, command, 0.01f)
        }
        assertTrue(state.z > 1f)
        assertEquals(0f, state.vy, 0.001f)
    }

    @Test
    fun aTinyPitchInsideTheDeadzoneDoesNotCancelRoll() {
        var state = AircraftState.start().copy(y = 5f)
        val command = FlightCommand(roll = 1f, pitch = 0.05f)
        repeat(100) {
            state = Aircraft.step(state, command, 0.01f)
        }
        assertTrue(state.x > 1f)
        assertTrue(kotlin.math.abs(state.z) < 0.2f)
    }

    @Test
    fun fullRightRollAtYawZeroMovesPositiveX() {
        var state = AircraftState.start().copy(y = 5f)
        repeat(100) {
            state = Aircraft.step(state, FlightCommand(roll = 1f), 0.01f)
        }
        assertTrue(state.x > 1f)
        assertTrue(kotlin.math.abs(state.z) < 0.3f)
    }

    @Test
    fun yaw90ChangesTheWorldAxisOfRoll() {
        var state = AircraftState.start().copy(y = 5f, yawDeg = 90f)
        repeat(100) {
            state = Aircraft.step(state, FlightCommand(roll = 1f), 0.01f)
        }
        assertTrue(state.z < -1f)
        assertTrue(kotlin.math.abs(state.x) < 0.3f)
    }

    @Test
    fun sportFrom16MetersPerSecondStopsInAbout30Meters() {
        var state = AircraftState.start().copy(y = 10f, vx = 16f)
        repeat(600) {
            state = Aircraft.step(state, FlightCommand(mode = SpeedMode.SPORT), 0.01f)
        }
        assertTrue(hypot(state.vx, state.vz) < 0.1f)
        assertTrue("distance was ${state.x}", state.x in 28.5f..31f)
    }

    @Test
    fun fullSticksReachTheirCapsTogether() {
        val dt = 0.02f
        var move = AircraftState.start().copy(y = 5f)
        var turn = AircraftState.start().copy(y = 5f)
        var climb = AircraftState.start().copy(y = 5f)
        repeat(20) {
            move = Aircraft.step(move, FlightCommand(pitch = 1f, mode = SpeedMode.NORMAL), dt)
            turn = Aircraft.step(turn, FlightCommand(yaw = 1f, mode = SpeedMode.NORMAL), dt)
            climb = Aircraft.step(climb, FlightCommand(climb = 1f, mode = SpeedMode.NORMAL), dt)
        }
        val moveFrac = hypot(move.vx, move.vz) / 10f
        val turnFrac = turn.yawRate / 60f
        val climbFrac = climb.vy / 3f
        assertTrue("move $moveFrac", moveFrac > 0.8f)
        assertTrue("turn $turnFrac", turnFrac > 0.8f)
        assertTrue("climb $climbFrac", climbFrac > 0.8f)
        val spread = maxOf(moveFrac, turnFrac, climbFrac) - minOf(moveFrac, turnFrac, climbFrac)
        assertTrue("move $moveFrac turn $turnFrac climb $climbFrac", spread < 0.15f)
    }

    @Test
    fun sportAndCineReachFullStickInTheSameTime() {
        val dt = 0.02f
        var sport = AircraftState.start().copy(y = 5f)
        var cine = AircraftState.start().copy(y = 5f)
        repeat(20) {
            sport = Aircraft.step(sport, FlightCommand(pitch = 1f, mode = SpeedMode.SPORT), dt)
            cine = Aircraft.step(cine, FlightCommand(pitch = 1f, mode = SpeedMode.CINE), dt)
        }
        val sportFrac = hypot(sport.vx, sport.vz) / 16f
        val cineFrac = hypot(cine.vx, cine.vz) / 6f
        assertTrue(kotlin.math.abs(sportFrac - cineFrac) < 0.1f)
    }

    @Test
    fun sportCoversMoreGroundThanCine() {
        val sport = fly(SpeedMode.SPORT)
        val cine = fly(SpeedMode.CINE)
        assertTrue(sport > cine)
    }

    @Test
    fun negativeClimbCannotPushThroughTheGround() {
        var state = AircraftState.start().copy(y = 0f)
        repeat(100) {
            state = Aircraft.step(state, FlightCommand(climb = -1f), 0.01f)
        }
        assertEquals(0f, state.y, 0.001f)
    }

    @Test
    fun returnHomeFinishesOnThePad() {
        var state = AircraftState.start().copy(x = 30f, y = 8f, z = 0f)
        val command = FlightCommand(returnHome = true, mode = SpeedMode.NORMAL)
        repeat(800) {
            state = Aircraft.step(state, command, 0.05f)
        }
        assertEquals(0f, state.y, 0.05f)
        assertTrue("landed at ${state.x}, ${state.z}", hypot(state.x, state.z) < 1.5f)
    }

    @Test
    fun gimbalTiltsHoldsAndClamps() {
        var state = AircraftState.start()
        repeat(50) {
            state = Aircraft.step(state, FlightCommand(wheel = -1f), 0.01f)
        }
        val tilted = state.gimbalDeg
        assertTrue(tilted < -20f)
        repeat(100) {
            state = Aircraft.step(state, FlightCommand(wheel = 0f), 0.01f)
        }
        assertEquals(tilted, state.gimbalDeg, 0.01f)
        repeat(300) {
            state = Aircraft.step(state, FlightCommand(wheel = -1f), 0.01f)
        }
        assertEquals(-90f, state.gimbalDeg, 0.01f)
        repeat(50) {
            state = Aircraft.step(state, FlightCommand(wheel = 1f), 0.01f)
        }
        assertTrue(state.gimbalDeg > -90f)
        assertTrue(state.gimbalDeg <= 0f)
    }

    private fun fly(mode: SpeedMode): Float {
        var state = AircraftState.start().copy(y = 5f)
        val command = FlightCommand(pitch = 1f, mode = mode)
        repeat(400) {
            state = Aircraft.step(state, command, 0.01f)
        }
        return hypot(state.x, state.z)
    }
}
