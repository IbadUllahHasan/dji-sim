package io.github.ibadullahhasan.yard.physics

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhysicsTest {
    @Test
    fun speedsStayWithinOnePercentOfTheLimits() {
        for (mode in listOf(PhysicsMode.SPORT, PhysicsMode.NORMAL, PhysicsMode.CINE)) {
            val params = Presets.of(mode)
            val climb = peak(params, throttle = 1.0, seconds = 8.0)
            val dive = peak(Presets.of(mode).also { it.set(ParamId.VMAX, params.get(ParamId.VMAX)) }, throttle = -1.0, seconds = 6.0, z0 = 40.0)
            val slide = peak(Presets.of(mode), pitch = 1.0, seconds = 12.0)
            val turn = peak(Presets.of(mode), yaw = 1.0, seconds = 6.0)
            assertTrue("$mode climb ${climb.vz}", climb.vz <= params.get(ParamId.ASCENT) * 1.01)
            assertTrue("$mode dive ${dive.vz}", dive.vz >= -params.get(ParamId.DESCENT) * 1.01)
            assertTrue("$mode speed ${slide.speed}", slide.speed <= params.get(ParamId.VMAX) * 1.01)
            val yawCap = Math.toRadians(params.get(ParamId.YAW_RATE))
            assertTrue("$mode yaw ${turn.yaw}", abs(turn.yaw) <= yawCap * 1.01)
        }
    }

    @Test
    fun publishedSpeedsAreReachable() {
        for (mode in listOf(PhysicsMode.SPORT, PhysicsMode.NORMAL, PhysicsMode.CINE)) {
            val params = Presets.of(mode)
            val slide = peak(params, pitch = 1.0, seconds = 20.0)
            val climb = peak(Presets.of(mode), throttle = 1.0, seconds = 12.0)
            val turn = peak(Presets.of(mode), yaw = 1.0, seconds = 8.0)
            assertTrue("$mode speed ${slide.speed}", slide.speed >= params.get(ParamId.VMAX) * 0.99)
            assertTrue("$mode climb ${climb.vz}", climb.vz >= params.get(ParamId.ASCENT) * 0.99)
            val yawCap = Math.toRadians(params.get(ParamId.YAW_RATE))
            assertTrue("$mode yaw ${turn.yaw}", abs(turn.yaw) >= yawCap * 0.99)
        }
    }

    @Test
    fun normalHoldsTenMetersPerSecondWithinTwoPercentAndTilt() {
        val sim = Simulator(Presets.of(PhysicsMode.NORMAL), 11L)
        val sticks = Sticks().also { it.pitch = 1.0 }
        var maxTilt = 0.0
        var speed = 0.0
        var t = 0.0
        while (t < 15.0) {
            sim.step(0.02, sticks)
            t += 0.02
            if (sim.state.tiltDeg > maxTilt) maxTilt = sim.state.tiltDeg
            speed = sim.state.speedH()
        }
        assertTrue("speed $speed", abs(speed - 10.0) / 10.0 <= 0.02)
        assertTrue("tilt $maxTilt", maxTilt <= 25.05)
    }

    @Test
    fun centeredSticksStopAndSportFromSixteenStopsWithinThirtyMeters() {
        for (mode in listOf(PhysicsMode.SPORT, PhysicsMode.NORMAL, PhysicsMode.CINE)) {
            val sim = Simulator(Presets.of(mode), 5L)
            val full = Sticks().also { it.pitch = 1.0 }
            val idle = Sticks()
            var t = 0.0
            while (t < 20.0 && sim.state.speedH() < Presets.of(mode).get(ParamId.VMAX) * 0.95) {
                sim.step(0.02, full)
                t += 0.02
            }
            val x0 = sim.state.x
            val y0 = sim.state.y
            var guard = 0
            while (sim.state.speedH() > 0.2 && guard < 4000) {
                sim.step(0.02, idle)
                guard++
            }
            assertTrue("$mode still moving ${sim.state.speedH()}", sim.state.speedH() <= 0.2)
            if (mode == PhysicsMode.SPORT) {
                val distance = hypot(sim.state.x - x0, sim.state.y - y0)
                assertTrue("sport stop $distance", distance <= 30.0)
            }
        }
        val launched = Simulator(Presets.of(PhysicsMode.SPORT), 6L)
        launched.state.vy = 16.0
        val idle = Sticks()
        var guard = 0
        while (launched.state.speedH() > 0.2 && guard < 4000) {
            launched.step(0.02, idle)
            guard++
        }
        val distance = hypot(launched.state.x, launched.state.y)
        assertTrue("from 16 m/s $distance speed ${launched.state.speedH()}", launched.state.speedH() <= 0.2 && distance <= 30.0)
    }

    @Test
    fun hoverStaysInsideVisionAccuracy() {
        var insideX = 0
        var insideY = 0
        var insideZ = 0
        var n = 0
        for (seed in 1L..12L) {
            val sim = Simulator(Presets.of(PhysicsMode.NORMAL), seed)
            val idle = Sticks()
            var t = 0.0
            while (t < 60.0) {
                sim.step(0.05, idle)
                t += 0.05
                if (!sim.state.holding) continue
                n++
                if (abs(sim.state.x - sim.state.holdX) <= 0.3) insideX++
                if (abs(sim.state.y - sim.state.holdY) <= 0.3) insideY++
                if (abs(sim.state.z - sim.state.holdZ) <= 0.1) insideZ++
            }
        }
        assertTrue("samples $n", n > 1000)
        assertTrue("east ${insideX.toDouble() / n}", insideX.toDouble() / n >= 0.95)
        assertTrue("north ${insideY.toDouble() / n}", insideY.toDouble() / n >= 0.95)
        assertTrue("up ${insideZ.toDouble() / n}", insideZ.toDouble() / n >= 0.95)
    }

    @Test
    fun windHoldStaysInsideGpsAccuracyAndTilt() {
        val params = Presets.of(PhysicsMode.NORMAL)
        params.set(ParamId.WIND_SPEED, 8.5)
        val sim = Simulator(params, 9L)
        val idle = Sticks()
        var maxDrift = 0.0
        var maxTilt = 0.0
        var t = 0.0
        while (t < 25.0) {
            sim.step(0.02, idle)
            t += 0.02
            if (sim.state.tiltDeg > maxTilt) maxTilt = sim.state.tiltDeg
            if (t >= 8.0 && sim.state.holding) {
                val drift = hypot(sim.state.x - sim.state.holdX, sim.state.y - sim.state.holdY)
                if (drift > maxDrift) maxDrift = drift
            }
        }
        assertTrue("drift $maxDrift", maxDrift <= 1.5)
        assertTrue("tilt $maxTilt", maxTilt <= 40.05)
    }

    @Test
    fun attitudeCoastMatchesExponentialDrag() {
        val sim = Simulator(Presets.of(PhysicsMode.ATTI), 4L)
        sim.state.vy = 8.0
        val idle = Sticks()
        val kd = Presets.of(PhysicsMode.ATTI).get(ParamId.KD)
        var t = 0.0
        while (t < 3.0) {
            sim.step(0.002, idle)
            t += 0.002
        }
        val expected = 8.0 * exp(-kd * 3.0)
        assertTrue("vy ${sim.state.vy} expected $expected", abs(sim.state.vy - expected) / expected <= 0.05)
        assertTrue("fallback ${sim.modeLabel()}", sim.modeLabel() == "ATTI")
    }

    @Test
    fun thirtyAndOneTwentyHertzAgree() {
        val slow = fly(1.0 / 30.0)
        val fast = fly(1.0 / 120.0)
        assertClose(slow.speedH(), fast.speedH())
        assertClose(hypot(slow.x, slow.y), hypot(fast.x, fast.y))
        assertClose(slow.z, fast.z)
    }

    @Test
    fun sameSeedAndSticksAreDeterministic() {
        val a = fly(1.0 / 60.0)
        val b = fly(1.0 / 60.0)
        assertEquals(a.x, b.x, 0.0)
        assertEquals(a.y, b.y, 0.0)
        assertEquals(a.z, b.z, 0.0)
        assertEquals(a.vx, b.vx, 0.0)
        assertEquals(a.vy, b.vy, 0.0)
        assertEquals(a.psi, b.psi, 0.0)
    }

    private fun fly(frameDt: Double): DroneState {
        val sim = Simulator(Presets.of(PhysicsMode.NORMAL), 42L)
        val sticks = Sticks().also { it.pitch = 0.7 }
        var t = 0.0
        while (t < 4.0 - 1e-9) {
            sim.step(frameDt, sticks)
            t += frameDt
        }
        return sim.state
    }

    private fun assertClose(left: Double, right: Double) {
        val scale = maxOf(1.0, abs(left), abs(right))
        assertTrue("$left vs $right", abs(left - right) / scale <= 0.01)
    }

    private data class Peak(val speed: Double, val vz: Double, val yaw: Double)

    private fun peak(
        params: PhysicsParams,
        pitch: Double = 0.0,
        throttle: Double = 0.0,
        yaw: Double = 0.0,
        seconds: Double,
        z0: Double = 1.5,
    ): Peak {
        val sim = Simulator(params, 3L)
        sim.state.z = z0
        val sticks = Sticks().also {
            it.pitch = pitch
            it.throttle = throttle
            it.yaw = yaw
        }
        var speed = 0.0
        var vz = 0.0
        var yawRate = 0.0
        var t = 0.0
        while (t < seconds) {
            sim.step(0.02, sticks)
            t += 0.02
            val v = sim.state.speedH()
            if (v > speed) speed = v
            if (abs(sim.state.vz) > abs(vz)) vz = sim.state.vz
            if (abs(sim.state.yawRate) > abs(yawRate)) yawRate = sim.state.yawRate
        }
        return Peak(speed, vz, yawRate)
    }
}
