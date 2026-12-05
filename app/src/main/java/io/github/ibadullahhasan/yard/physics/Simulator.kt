package io.github.ibadullahhasan.yard.physics

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Fixed 2 ms steps, at most [MAX_SUBSTEPS] per frame.
 * A 30 Hz frame needs 17 steps, and the view model allows a 50 ms frame,
 * so the cap is 25 rather than 5. Five would drop most of a 30 Hz frame
 * and the 30 Hz and 120 Hz paths would not agree.
 */
class Simulator(val params: PhysicsParams, private val seed: Long = 1L) {
    val state: DroneState = DroneState()

    private val rng = Rng(seed)
    private val delayP = DoubleArray(DELAY_SIZE)
    private val delayR = DoubleArray(DELAY_SIZE)
    private val delayT = DoubleArray(DELAY_SIZE)
    private val delayY = DoubleArray(DELAY_SIZE)
    private var delayHead: Int = 0
    private var delaySeen: Int = 0

    private var accum: Double = 0.0
    private var vcmdF: Double = 0.0
    private var vcmdR: Double = 0.0
    private var iF: Double = 0.0
    private var iR: Double = 0.0
    private var ex: Double = 0.0
    private var ey: Double = 0.0
    private var ez: Double = 0.0
    private var gustE: Double = 0.0
    private var gustN: Double = 0.0
    private var windE: Double = 0.0
    private var windN: Double = 0.0

    fun step(frameDt: Double, sticks: Sticks) {
        if (frameDt <= 0.0) return
        accum += frameDt
        var n = 0
        while (accum + 1e-12 >= DT && n < MAX_SUBSTEPS) {
            substep(DT, sticks)
            accum -= DT
            n++
        }
        if (n == MAX_SUBSTEPS) accum = 0.0
    }

    fun reset() {
        rng.reseed(seed)
        delayP.fill(0.0)
        delayR.fill(0.0)
        delayT.fill(0.0)
        delayY.fill(0.0)
        delayHead = 0
        delaySeen = 0
        accum = 0.0
        vcmdF = 0.0
        vcmdR = 0.0
        iF = 0.0
        iR = 0.0
        ex = 0.0
        ey = 0.0
        ez = 0.0
        gustE = 0.0
        gustN = 0.0
        windE = 0.0
        windN = 0.0
        state.x = 0.0
        state.y = 0.0
        state.z = 1.5
        state.vx = 0.0
        state.vy = 0.0
        state.vz = 0.0
        state.psi = 0.0
        state.tiltF = 0.0
        state.tiltR = 0.0
        state.yawRate = 0.0
        state.rpm = params.get(ParamId.HOVER_RPM)
        state.thrustLimited = false
        state.attiFallback = false
        state.tiltDeg = 0.0
        state.holdX = 0.0
        state.holdY = 0.0
        state.holdZ = 1.5
        state.holding = false
        state.altHolding = false
    }

    /** Copy a picture pose into the east/north/up state. Does not change parameters. */
    fun adoptCamera(east: Float, up: Float, north: Float, yawDeg: Float) {
        state.x = east.toDouble()
        state.y = north.toDouble()
        state.z = up.toDouble()
        state.vx = 0.0
        state.vy = 0.0
        state.vz = 0.0
        state.psi = Math.toRadians(yawDeg.toDouble())
        state.tiltF = 0.0
        state.tiltR = 0.0
        state.yawRate = 0.0
        vcmdF = 0.0
        vcmdR = 0.0
        iF = 0.0
        iR = 0.0
        ex = 0.0
        ey = 0.0
        ez = 0.0
        state.holding = false
        state.altHolding = false
        delayP.fill(0.0)
        delayR.fill(0.0)
        delayT.fill(0.0)
        delayY.fill(0.0)
        delayHead = 0
        delaySeen = 0
        accum = 0.0
    }

    fun modeLabel(): String {
        if (state.attiFallback) return "ATTI (fallback)"
        return when (params.mode) {
            PhysicsMode.SPORT -> "Sport"
            PhysicsMode.NORMAL -> "Normal"
            PhysicsMode.CINE -> "Cine"
            PhysicsMode.ATTI -> "ATTI"
        }
    }

    private fun substep(dt: Double, sticks: Sticks) {
        val expo = params.get(ParamId.EXPO)
        val pr = params.get(ParamId.DEADZONE_PR) / 100.0
        val yt = params.get(ParamId.DEADZONE_YT) / 100.0
        val pitch = shape(sticks.pitch, pr, expo)
        val roll = shape(sticks.roll, pr, expo)
        val throttle = shape(sticks.throttle, yt, expo)
        val yawIn = shape(sticks.yaw, yt, expo)
        val samples = round(params.get(ParamId.INPUT_DELAY) / DT).toInt().coerceIn(0, DELAY_SIZE - 1)
        val dPitch = delay(delayP, pitch, samples)
        val dRoll = delay(delayR, roll, samples)
        val dThrottle = delay(delayT, throttle, samples)
        val dYaw = delay(delayY, yawIn, samples)
        delayHead = (delayHead + 1) and DELAY_MASK
        delaySeen++

        val dir = Math.toRadians(params.get(ParamId.WIND_DIR))
        val steady = params.get(ParamId.WIND_SPEED)
        gustE = ou(gustE, params.get(ParamId.GUST_TAU), params.get(ParamId.GUST_SIGMA), dt)
        gustN = ou(gustN, params.get(ParamId.GUST_TAU), params.get(ParamId.GUST_SIGMA), dt)
        windE = steady * sin(dir) + gustE
        windN = steady * cos(dir) + gustN
        val wind = hypot(windE, windN)

        val source = params.get(ParamId.POS_SOURCE).toInt()
        val surface = params.get(ParamId.SURFACE_OK) >= 0.5
        val gps = params.get(ParamId.GPS_LOCK) >= 0.5
        val visionBand = state.z in 0.5..10.0 && surface
        val vision = when (source) {
            1 -> visionBand
            0 -> visionBand
            else -> false
        }
        val useGps = when (source) {
            2 -> gps
            0 -> !vision && gps
            else -> false
        }
        val positioned = params.mode != PhysicsMode.ATTI && source != 3 && (vision || useGps)
        state.attiFallback = params.mode != PhysicsMode.ATTI && !positioned
        val atti = params.mode == PhysicsMode.ATTI || state.attiFallback

        val hSigma: Double
        val vSigma: Double
        if (vision && !atti) {
            hSigma = params.get(ParamId.VISION_H) / 2.0
            vSigma = params.get(ParamId.VISION_V) / 2.0
        } else if (useGps && !atti) {
            hSigma = params.get(ParamId.GPS_H) / 2.0
            vSigma = params.get(ParamId.GPS_V) / 2.0
        } else {
            hSigma = 0.0
            vSigma = 0.0
        }
        val tauOu = params.get(ParamId.TAU_OU)
        ex = ou(ex, tauOu, hSigma, dt)
        ey = ou(ey, tauOu, hSigma, dt)
        ez = ou(ez, tauOu, vSigma, dt)
        val measX = state.x + ex
        val measY = state.y + ey
        val measZ = state.z + ez

        val tiltMax = Math.toRadians(params.get(ParamId.TILT_DEG))
        val windOn = params.get(ParamId.WIND_TILT_ON)
        val windTilt = Math.toRadians(params.get(ParamId.WIND_TILT_DEG))
        var tiltCap = tiltMax
        if (!atti && (params.mode == PhysicsMode.NORMAL || params.mode == PhysicsMode.CINE) && wind >= windOn) {
            tiltCap = windTilt
        }
        val g = G
        val s = sin(state.psi)
        val c = cos(state.psi)
        val vF = state.vx * s + state.vy * c
        val vR = state.vx * c - state.vy * s
        val speedH = hypot(state.vx, state.vy)

        if (atti) {
            iF = 0.0
            iR = 0.0
            state.holding = false
            vcmdF = 0.0
            vcmdR = 0.0
            var tf = dPitch * tiltMax
            var tr = dRoll * tiltMax
            val mag = hypot(tf, tr)
            if (mag > tiltMax && mag > 0.0) {
                val scale = tiltMax / mag
                tf *= scale
                tr *= scale
            }
            val att = lagAlpha(dt, params.get(ParamId.TAU_ATT))
            state.tiltF += att * (tf - state.tiltF)
            state.tiltR += att * (tr - state.tiltR)
        } else {
            val centered = dPitch == 0.0 && dRoll == 0.0
            val vmax = params.get(ParamId.VMAX)
            var targetF: Double
            var targetR: Double
            if (centered && speedH < params.get(ParamId.HOLD_SPEED)) {
                if (!state.holding) {
                    state.holdX = measX
                    state.holdY = measY
                    state.holding = true
                }
                var ve = -params.get(ParamId.KP_POS) * (measX - state.holdX)
                var vn = -params.get(ParamId.KP_POS) * (measY - state.holdY)
                val vm = hypot(ve, vn)
                val clamp = params.get(ParamId.HOLD_VMAX)
                if (vm > clamp && vm > 0.0) {
                    val scale = clamp / vm
                    ve *= scale
                    vn *= scale
                }
                targetF = ve * s + vn * c
                targetR = ve * c - vn * s
            } else {
                state.holding = false
                targetF = dPitch * vmax
                targetR = dRoll * vmax
                val mag = hypot(targetF, targetR)
                if (mag > vmax && mag > 0.0) {
                    val scale = vmax / mag
                    targetF *= scale
                    targetR *= scale
                }
            }
            // Stick speed commands lag by tau_cmd. The hold target is applied
            // immediately so attitude lag, not command lag, limits the hover.
            val cmd = if (state.holding) 1.0 else lagAlpha(dt, params.get(ParamId.TAU_CMD))
            vcmdF += cmd * (targetF - vcmdF)
            vcmdR += cmd * (targetR - vcmdR)

            val kv = params.get(ParamId.KV)
            val ki = params.get(ParamId.KI_RATIO) * kv
            val kd = params.get(ParamId.KD)
            val errF = vcmdF - vF
            val errR = vcmdR - vR
            var aF = kv * errF + ki * iF + kd * vF
            var aR = kv * errR + ki * iR + kd * vR
            val aMag = hypot(aF, aR)
            val aMax = g * tan(tiltCap)
            val saturated = aMag > aMax && aMag > 0.0
            if (saturated) {
                val scale = aMax / aMag
                aF *= scale
                aR *= scale
            } else {
                iF += errF * dt
                iR += errR * dt
            }
            val att = lagAlpha(dt, params.get(ParamId.TAU_ATT))
            val tf = atan(aF / g)
            val tr = atan(aR / g)
            state.tiltF += att * (tf - state.tiltF)
            state.tiltR += att * (tr - state.tiltR)
        }

        if (!atti && dThrottle == 0.0) {
            if (!state.altHolding) {
                state.holdZ = measZ
                state.altHolding = true
            }
            val altCap = params.get(ParamId.ALT_VMAX)
            stateVzTarget = (params.get(ParamId.KP_ALT) * (state.holdZ - measZ)).coerceIn(-altCap, altCap)
        } else if (dThrottle == 0.0) {
            state.altHolding = false
            stateVzTarget = 0.0
        } else {
            state.altHolding = false
            val cap = if (dThrottle > 0.0) params.get(ParamId.ASCENT) else params.get(ParamId.DESCENT)
            stateVzTarget = dThrottle * cap
        }
        val vzCmd = stateVzTarget
        // Stick climb uses tau_vz. Altitude hold uses a shorter lag so the
        // estimator wander, not the lag, sets the hover height error.
        val vzTau = if (state.altHolding) HOLD_VZ_TAU else params.get(ParamId.TAU_VZ)
        val vzAlpha = lagAlpha(dt, vzTau)
        val tiltAngle = atan(hypot(tan(state.tiltF), tan(state.tiltR)))
        val cosTilt = cos(tiltAngle).coerceAtLeast(0.05)
        val upCap = params.get(ParamId.AZ_UP)
        val tw = params.get(ParamId.MAX_TW)
        val upEff = minOf(upCap, tw * g * cosTilt - g)
        var az = vzAlpha * (vzCmd - state.vz) / dt
        val limited = az > upEff
        if (az > upEff) az = upEff
        val downCap = params.get(ParamId.AZ_DOWN)
        if (az < -downCap) az = -downCap
        state.vz += az * dt

        val aForward = g * tan(state.tiltF)
        val aRight = g * tan(state.tiltR)
        var ax = aForward * s + aRight * c
        var ay = aForward * c - aRight * s
        val vax = state.vx - windE
        val vay = state.vy - windN
        val air = hypot(vax, vay)
        val kd = params.get(ParamId.KD)
        val kq = params.get(ParamId.KQ)
        ax -= kd * vax + kq * air * vax
        ay -= kd * vay + kq * air * vay
        state.vx += ax * dt
        state.vy += ay * dt
        // Attitude lag can carry Cine past the published cap. The cap is a limit.
        if (!atti) {
            val vmax = params.get(ParamId.VMAX)
            val speed = hypot(state.vx, state.vy)
            if (vmax > 0.0 && speed > vmax) {
                val scale = vmax / speed
                state.vx *= scale
                state.vy *= scale
            }
        }
        state.x += state.vx * dt
        state.y += state.vy * dt
        state.z += state.vz * dt
        if (state.z < 0.0) {
            state.z = 0.0
            if (state.vz < 0.0) state.vz = 0.0
        }

        val yawMax = Math.toRadians(params.get(ParamId.YAW_RATE))
        val yawCmd = dYaw * yawMax
        val yawAlpha = lagAlpha(dt, params.get(ParamId.TAU_YAW))
        state.yawRate += yawAlpha * (yawCmd - state.yawRate)
        state.psi += state.yawRate * dt

        val specific = (g + az) / cosTilt
        val hover = params.get(ParamId.HOVER_RPM)
        val maxRpm = params.get(ParamId.MAX_RPM)
        val rawRpm = if (specific <= 0.0) 0.0 else hover * sqrt(specific / g)
        state.thrustLimited = limited || rawRpm > maxRpm
        state.rpm = rawRpm.coerceAtMost(maxRpm)
        state.tiltDeg = Math.toDegrees(tiltAngle)
    }

    private var stateVzTarget: Double = 0.0

    private fun delay(buf: DoubleArray, sample: Double, samples: Int): Double {
        buf[delayHead] = sample
        if (delaySeen < samples) return 0.0
        return buf[(delayHead - samples) and DELAY_MASK]
    }

    private fun ou(value: Double, tau: Double, sigma: Double, dt: Double): Double {
        val noise = rng.gauss()
        if (tau <= 1e-4) return sigma * noise
        val keep = exp(-dt / tau)
        val spread = if (sigma == 0.0) 0.0 else sigma * sqrt(1.0 - exp(-2.0 * dt / tau))
        return value * keep + spread * noise
    }

    private fun shape(raw: Double, dead: Double, expo: Double): Double {
        val mag = abs(raw).coerceAtMost(1.0)
        if (mag < dead || dead >= 1.0) return 0.0
        val u = (mag - dead) / (1.0 - dead)
        val curved = (1.0 - expo) * u + expo * u * u * u
        return curved.coerceIn(0.0, 1.0) * sign(raw)
    }

    private fun sign(value: Double): Double = when {
        value > 0.0 -> 1.0
        value < 0.0 -> -1.0
        else -> 0.0
    }

    private fun lagAlpha(dt: Double, tau: Double): Double {
        if (tau <= 1e-4) return 1.0
        return 1.0 - exp(-dt / tau)
    }

    companion object {
        const val DT: Double = 0.002
        const val MAX_SUBSTEPS: Int = 25
        private const val HOLD_VZ_TAU: Double = 0.05
        private const val DELAY_SIZE: Int = 128
        private const val DELAY_MASK: Int = 127
    }
}

fun DroneState.toCamera(): CameraPose {
    val deg = 180.0 / PI
    return CameraPose(
        x = x.toFloat(),
        y = z.toFloat(),
        z = y.toFloat(),
        vx = vx.toFloat(),
        vy = vz.toFloat(),
        vz = vy.toFloat(),
        yawDeg = (psi * deg).toFloat(),
        yawRateDeg = (yawRate * deg).toFloat(),
        pitchDeg = (tiltF * deg).toFloat(),
        rollDeg = (tiltR * deg).toFloat(),
    )
}
