package io.github.ibadullahhasan.yard.sim

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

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

    /** Sport's 16 m/s stop in about 30 m. Normal and Cine use the same deceleration. */
    const val DECEL = 4.3f

    /** Full stick reaches the mode cap in this many seconds, on every axis. */
    const val RESPONSE = 0.35f
    const val GIMBAL_RATE_DEG = 60f

    private data class Caps(val horizontal: Float, val up: Float, val down: Float, val yawDeg: Float)

    private fun caps(mode: SpeedMode): Caps = when (mode) {
        SpeedMode.CINE -> Caps(6f, 2f, 1.5f, 30f)
        SpeedMode.NORMAL -> Caps(10f, 3f, 3f, 60f)
        SpeedMode.SPORT -> Caps(16f, 5f, 3.5f, 130f)
    }

    fun step(state: AircraftState, command: FlightCommand, dtSeconds: Float): AircraftState {
        val dt = dtSeconds.coerceAtLeast(0f)
        val limits = caps(command.mode)
        val wheel = shape(command.wheel)
        val gimbal = (state.gimbalDeg + wheel * GIMBAL_RATE_DEG * dt).coerceIn(-90f, 0f)

        val target = if (command.returnHome) {
            homeTarget(state, limits)
        } else {
            stickTarget(state, command, limits)
        }

        val (vx, vz) = if (command.returnHome) {
            approach(state.vx, state.vz, target.vx, target.vz, DECEL * dt)
        } else {
            approachStick(state.vx, state.vz, target.vx, target.vz, dt, limits.horizontal / RESPONSE)
        }
        val verticalCap = maxOf(limits.up, limits.down)
        var vy = approach1(state.vy, target.vy, (verticalCap / RESPONSE) * dt)
        val yaw: Float
        val yawRate: Float
        if (command.returnHome && target.faceHome) {
            yaw = approachAngle(state.yawDeg, target.yawDeg, limits.yawDeg * dt)
            yawRate = 0f
        } else {
            yawRate = approach1(state.yawRate, target.yawRate, (limits.yawDeg / RESPONSE) * dt)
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

    private fun stickTarget(state: AircraftState, command: FlightCommand, limits: Caps): Target {
        val climb = shape(command.climb)
        val yaw = shape(command.yaw)
        val pitch = shape(command.pitch)
        val roll = shape(command.roll)
        val yawRad = state.yawDeg * (PI.toFloat() / 180f)
        val s = sin(yawRad)
        val c = cos(yawRad)
        var vx = s * (pitch * limits.horizontal) + c * (roll * limits.horizontal)
        var vz = c * (pitch * limits.horizontal) - s * (roll * limits.horizontal)
        val speed = hypot(vx, vz)
        if (speed > limits.horizontal && speed > 0f) {
            val scale = limits.horizontal / speed
            vx *= scale
            vz *= scale
        }
        val vy = when {
            climb > 0f -> climb * limits.up
            climb < 0f -> climb * limits.down
            else -> 0f
        }
        return Target(vx, vz, vy, yaw * limits.yawDeg, state.yawDeg, faceHome = false)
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

    /**
     * Speeding up uses the same time-to-full on every mode.
     * Slowing down stays at [DECEL] so a Sport stop is still about 30 m.
     */
    private fun approachStick(
        vx: Float,
        vz: Float,
        tx: Float,
        tz: Float,
        dt: Float,
        push: Float,
    ): Pair<Float, Float> {
        val slowing = hypot(tx, tz) + 0.05f < hypot(vx, vz)
        val rate = if (slowing) DECEL else push
        return approach(vx, vz, tx, tz, rate * dt)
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
