package io.github.ibadullahhasan.yard.sim

import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AircraftTest {
    @Test
    fun centeredSticksSettleToAHover() {
        var state = AircraftState.start().copy(
            y = 6f,
            vx = 8f,
            vy = 2f,
            pitchDeg = 20f,
            rollDeg = -12f,
        )
        repeat(400) {
            state = Aircraft.step(state, FlightCommand(), 0.02f)
        }
        assertTrue(hypot(state.vx, state.vz) < 0.05f)
        assertEquals(0f, state.vy, 0.05f)
        assertEquals(0f, state.pitchDeg, 0.05f)
        assertEquals(0f, state.rollDeg, 0.05f)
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
    fun sportFrom16MetersPerSecondStopsInAbout16Meters() {
        val sport = stopFrom(16f, SpeedMode.SPORT)
        assertTrue(hypot(sport.vx, sport.vz) < 0.1f)
        assertTrue("distance was ${sport.x}", sport.x in 15.5f..16.5f)
    }

    @Test
    fun cineBrakesSmootherThanNormalAndSport() {
        val sport = stopFrom(5f, SpeedMode.SPORT)
        val normal = stopFrom(5f, SpeedMode.NORMAL)
        val cine = stopFrom(5f, SpeedMode.CINE)
        assertTrue(hypot(sport.vx, sport.vz) < 0.1f)
        assertTrue("sport ${sport.x} normal ${normal.x} cine ${cine.x}", sport.x < normal.x && normal.x < cine.x)
    }

    @Test
    fun aCenteredStickStopsFasterThanAFullStickSpeedsUp() {
        val dt = 0.02f
        val steps = 50
        for (mode in SpeedMode.entries) {
            var speeding = AircraftState.start().copy(y = 10f)
            var stopping = AircraftState.start().copy(y = 10f, vz = 12f)
            val full = FlightCommand(pitch = 1f, mode = mode)
            val center = FlightCommand(mode = mode)
            repeat(steps) {
                speeding = Aircraft.step(speeding, full, dt)
                stopping = Aircraft.step(stopping, center, dt)
            }
            val gained = hypot(speeding.vx, speeding.vz)
            val lost = 12f - hypot(stopping.vx, stopping.vz)
            assertTrue("$mode gained $gained lost $lost", lost > gained)
        }
    }

    @Test
    fun fullPitchBanksBeforeSpeedBuilds() {
        var state = AircraftState.start().copy(y = 5f)
        val command = FlightCommand(pitch = 1f, mode = SpeedMode.NORMAL)
        state = Aircraft.step(state, command, 0.05f)
        assertTrue("pitch ${state.pitchDeg}", state.pitchDeg > 3f)
        assertTrue("early speed ${hypot(state.vx, state.vz)}", hypot(state.vx, state.vz) < 0.2f)
        repeat(30) {
            state = Aircraft.step(state, command, 0.01f)
        }
        assertEquals(25f, state.pitchDeg, 0.5f)
        assertEquals(0f, state.rollDeg, 0.05f)
        assertTrue("speed ${hypot(state.vx, state.vz)}", hypot(state.vx, state.vz) < 2f)
    }

    @Test
    fun sportAcceleratesFasterThanCine() {
        val dt = 0.01f
        var sport = AircraftState.start().copy(y = 5f)
        var cine = AircraftState.start().copy(y = 5f)
        repeat(50) {
            sport = Aircraft.step(sport, FlightCommand(pitch = 1f, mode = SpeedMode.SPORT), dt)
            cine = Aircraft.step(cine, FlightCommand(pitch = 1f, mode = SpeedMode.CINE), dt)
        }
        val sportSpeed = hypot(sport.vx, sport.vz)
        val cineSpeed = hypot(cine.vx, cine.vz)
        assertTrue("sport bank ${sport.pitchDeg} cine ${cine.pitchDeg}", sport.pitchDeg > cine.pitchDeg + 10f)
        assertTrue("sport $sportSpeed cine $cineSpeed", sportSpeed > cineSpeed + 0.4f)
        assertTrue(sportSpeed < 6f)
    }

    @Test
    fun leftStickClimbAndYawReachTheirCapsOnTheirOwn() {
        val dt = 0.02f
        var turn = AircraftState.start().copy(y = 5f)
        var climb = AircraftState.start().copy(y = 5f)
        repeat(20) {
            turn = Aircraft.step(turn, FlightCommand(yaw = 1f, mode = SpeedMode.NORMAL), dt)
            climb = Aircraft.step(climb, FlightCommand(climb = 1f, mode = SpeedMode.NORMAL), dt)
        }
        assertTrue("yaw ${turn.yawRate}", turn.yawRate / 60f > 0.8f)
        assertTrue("climb ${climb.vy}", climb.vy / 3f > 0.8f)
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

    private fun stopFrom(speed: Float, mode: SpeedMode): AircraftState {
        var state = AircraftState.start().copy(y = 10f, vx = speed)
        repeat(800) {
            state = Aircraft.step(state, FlightCommand(mode = mode), 0.01f)
        }
        return state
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
