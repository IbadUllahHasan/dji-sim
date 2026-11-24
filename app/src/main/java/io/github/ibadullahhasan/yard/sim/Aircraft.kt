package io.github.ibadullahhasan.yard.sim

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

enum class SpeedMode { CINE, NORMAL, SPORT }

data class AircraftState(
    val x: Float,
    val y: Float,
    val z: Float,
    val vx: Float,
    val vy: Float,
    val vz: Float,
    val yawDeg: Float,
    val yawRate: Float = 0f,
    val gimbalDeg: Float,
    val homeX: Float,
    val homeZ: Float,
    /** Nose-down tilt. Positive pitch accelerates along yaw. */
    val pitchDeg: Float = 0f,
    /** Right-wing-down tilt. Positive roll accelerates to the right of yaw. */
    val rollDeg: Float = 0f,
) {
    companion object {
        fun start() = AircraftState(
            x = 0f,
            y = 2f,
            z = 0f,
            vx = 0f,
            vy = 0f,
            vz = 0f,
            yawDeg = 0f,
            yawRate = 0f,
            gimbalDeg = 0f,
            homeX = 0f,
            homeZ = 0f,
        )
    }
}

data class FlightCommand(
    val climb: Float = 0f,
    val yaw: Float = 0f,
    val pitch: Float = 0f,
    val roll: Float = 0f,
    val wheel: Float = 0f,
    val returnHome: Boolean = false,
    val mode: SpeedMode = SpeedMode.NORMAL,
)

object Aircraft {
    const val DEADZONE = 0.06f
    const val EXPO = 0.3f

    /**
     * Return-to-home approach only. A stop from 16 m/s at this rate is about 30 m.
     * A centered stick uses the mode brake, which is stronger than that mode's bank.
     */
    const val DECEL = 4.3f

    /** Left-stick climb and yaw reach their rate caps in this many seconds. */
    const val RESPONSE = 0.35f

    /** Right stick's pitch and roll chase their targets at this rate. */
    const val ATTITUDE_RATE_DEG = 90f

    const val GIMBAL_RATE_DEG = 60f

    private const val GRAVITY = 9.80665f

    private data class Caps(
        val horizontal: Float,
        val up: Float,
        val down: Float,
        val yawDeg: Float,
        val tiltDeg: Float,
        /** Centered-stick stop. Stronger than g*tan(tilt). Cine is the gentlest. */
        val brake: Float,
    )

    private fun caps(mode: SpeedMode): Caps = when (mode) {
        SpeedMode.CINE -> Caps(6f, 2f, 1.5f, 30f, 15f, brake = 3.2f)
        SpeedMode.NORMAL -> Caps(10f, 3f, 3f, 60f, 25f, brake = 5.4f)
        SpeedMode.SPORT -> Caps(16f, 5f, 3.5f, 130f, 35f, brake = 8f)
    }

    fun step(state: AircraftState, command: FlightCommand, dtSeconds: Float): AircraftState {
        val dt = dtSeconds.coerceAtLeast(0f)
        val limits = caps(command.mode)
        val wheel = shape(command.wheel)
        val gimbal = (state.gimbalDeg + wheel * GIMBAL_RATE_DEG * dt).coerceIn(-90f, 0f)

        val climbIn = shape(command.climb)
        val yawIn = shape(command.yaw)
        val pitchIn = shape(command.pitch)
        val rollIn = shape(command.roll)

        val targetPitch = if (command.returnHome) 0f else pitchIn * limits.tiltDeg
        val targetRoll = if (command.returnHome) 0f else rollIn * limits.tiltDeg
        val (pitch, roll) = slewAttitude(
            state.pitchDeg,
            state.rollDeg,
            targetPitch,
            targetRoll,
            ATTITUDE_RATE_DEG * dt,
        )

        val home = if (command.returnHome) homeTarget(state, limits) else null
        val (vx, vz) = if (home != null) {
            approach(state.vx, state.vz, home.vx, home.vz, DECEL * dt)
        } else {
            stickHorizontal(state, pitch, roll, pitchIn == 0f && rollIn == 0f, limits.horizontal, limits.brake, dt)
        }

        val targetVy = if (home != null) {
            home.vy
        } else {
            when {
                climbIn > 0f -> climbIn * limits.up
                climbIn < 0f -> climbIn * limits.down
                else -> 0f
            }
        }
        val verticalCap = maxOf(limits.up, limits.down)
        var vy = approach1(state.vy, targetVy, (verticalCap / RESPONSE) * dt)

        val yaw: Float
        val yawRate: Float
        if (home != null && home.faceHome) {
            yaw = approachAngle(state.yawDeg, home.yawDeg, limits.yawDeg * dt)
            yawRate = 0f
        } else {
            val targetYawRate = if (home != null) home.yawRate else yawIn * limits.yawDeg
            yawRate = approach1(state.yawRate, targetYawRate, (limits.yawDeg / RESPONSE) * dt)
            yaw = wrap(state.yawDeg + yawRate * dt)
        }

        var x = state.x + vx * dt
        var z = state.z + vz * dt
        var y = state.y + vy * dt
        if (y < 0f) {
            y = 0f
            if (vy < 0f) vy = 0f
        }
        return state.copy(
            x = x,
            y = y,
            z = z,
            vx = vx,
            vy = vy,
            vz = vz,
            yawDeg = yaw,
            yawRate = yawRate,
            pitchDeg = pitch,
            rollDeg = roll,
            gimbalDeg = gimbal,
        )
    }

    private data class Target(
        val vx: Float,
        val vz: Float,
        val vy: Float,
        val yawRate: Float,
        val yawDeg: Float,
        val faceHome: Boolean,
    )

    /**
     * Bank acceleration is g*tan(tilt) along the right stick.
     * A centered right stick levels via [slewAttitude] and brakes harder than that bank.
     */
    private fun stickHorizontal(
        state: AircraftState,
        pitchDeg: Float,
        rollDeg: Float,
        stickCentered: Boolean,
        cap: Float,
        brake: Float,
        dt: Float,
    ): Pair<Float, Float> {
        val (ax, az) = bankAccel(pitchDeg, rollDeg, state.yawDeg)
        var vx = state.vx + ax * dt
        var vz = state.vz + az * dt
        if (stickCentered) {
            val held = approach(vx, vz, 0f, 0f, brake * dt)
            vx = held.first
            vz = held.second
        }
        return clampSpeed(vx, vz, cap)
    }

    /** World horizontal acceleration from the current bank. Yaw 0: pitch moves +z, roll moves +x. */
    private fun bankAccel(pitchDeg: Float, rollDeg: Float, yawDeg: Float): Pair<Float, Float> {
        val yawRad = yawDeg * (PI.toFloat() / 180f)
        val axBody = GRAVITY * tan(rollDeg * (PI.toFloat() / 180f))
        val azBody = GRAVITY * tan(pitchDeg * (PI.toFloat() / 180f))
        val s = sin(yawRad)
        val c = cos(yawRad)
        val ax = s * azBody + c * axBody
        val az = c * azBody - s * axBody
        return ax to az
    }

    private fun homeTarget(state: AircraftState, limits: Caps): Target {
        val dx = state.homeX - state.x
        val dz = state.homeZ - state.z
        val dist = hypot(dx, dz)
        val speed = hypot(state.vx, state.vz)
        if (dist < 0.5f && speed < 0.5f) {
            val down = if (state.y > 0.02f) -limits.down else 0f
            return Target(0f, 0f, down, 0f, state.yawDeg, faceHome = false)
        }
        val approach = if (dist <= 0.001f) 0f else minOf(limits.horizontal, sqrt(2f * DECEL * dist))
        val vx = if (dist <= 0.001f) 0f else dx / dist * approach
        val vz = if (dist <= 0.001f) 0f else dz / dist * approach
        val face = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
        return Target(vx, vz, 0f, 0f, face, faceHome = true)
    }

    fun shape(value: Float): Float {
        val magnitude = kotlin.math.abs(value).coerceAtMost(1f)
        if (magnitude < DEADZONE) return 0f
        val scaled = (magnitude - DEADZONE) / (1f - DEADZONE)
        val curved = (1f - EXPO) * scaled + EXPO * scaled * scaled * scaled
        return curved.coerceIn(0f, 1f) * kotlin.math.sign(value)
    }

    private fun slewAttitude(
        pitch: Float,
        roll: Float,
        targetPitch: Float,
        targetRoll: Float,
        maxStep: Float,
    ): Pair<Float, Float> {
        var dp = targetPitch - pitch
        var dr = targetRoll - roll
        val mag = hypot(dp, dr)
        if (mag > maxStep && mag > 0f) {
            val scale = maxStep / mag
            dp *= scale
            dr *= scale
        }
        return (pitch + dp) to (roll + dr)
    }

    private fun clampSpeed(vx: Float, vz: Float, cap: Float): Pair<Float, Float> {
        val speed = hypot(vx, vz)
        if (speed > cap && speed > 0f) {
            val scale = cap / speed
            return (vx * scale) to (vz * scale)
        }
        return vx to vz
    }

    private fun approach(vx: Float, vz: Float, tx: Float, tz: Float, maxDelta: Float): Pair<Float, Float> {
        var dx = tx - vx
        var dz = tz - vz
        val mag = hypot(dx, dz)
        if (mag > maxDelta && mag > 0f) {
            val scale = maxDelta / mag
            dx *= scale
            dz *= scale
        }
        return (vx + dx) to (vz + dz)
    }

    private fun approach1(current: Float, target: Float, maxDelta: Float): Float {
        val delta = (target - current).coerceIn(-maxDelta, maxDelta)
        return current + delta
    }

    private fun approachAngle(current: Float, desired: Float, maxStep: Float): Float {
        var diff = wrap(desired - current)
        diff = diff.coerceIn(-maxStep, maxStep)
        return wrap(current + diff)
    }

    private fun wrap(degrees: Float): Float {
        var value = degrees % 360f
        if (value > 180f) value -= 360f
        if (value < -180f) value += 360f
        return value
    }
}
