package io.github.ibadullahhasan.yard.physics

/** Physics preset. Independent of the remote Sport/Normal/Cine switch. */
enum class PhysicsMode { SPORT, NORMAL, CINE, ATTI }

enum class Category(val title: String) {
    LIMITS("Limits"),
    STICK("Stick shaping"),
    RESPONSE("Response"),
    AERO("Aerodynamics"),
    POSITIONING("Positioning & environment"),
    AIRCRAFT("Aircraft"),
}

enum class Provenance { DJI_SPEC, DERIVED, FORUM, ASSUMED }

enum class ParamId {
    VMAX,
    ASCENT,
    DESCENT,
    TILT_DEG,
    YAW_RATE,
    DEADZONE_PR,
    DEADZONE_YT,
    EXPO,
    INPUT_DELAY,
    TAU_CMD,
    KV,
    TAU_ATT,
    TAU_VZ,
    TAU_YAW,
    AZ_UP,
    AZ_DOWN,
    KD,
    KQ,
    DENSITY,
    POS_SOURCE,
    SURFACE_OK,
    GPS_LOCK,
    VISION_H,
    VISION_V,
    GPS_H,
    GPS_V,
    TAU_OU,
    KP_POS,
    KP_ALT,
    HOLD_SPEED,
    HOLD_VMAX,
    ALT_VMAX,
    KI_RATIO,
    WIND_SPEED,
    WIND_DIR,
    GUST_SIGMA,
    GUST_TAU,
    WIND_TILT_ON,
    WIND_TILT_DEG,
    MASS,
    DIAGONAL_MM,
    PROP_DIAM_MM,
    PROP_PITCH_MM,
    BATTERY_WH,
    HOVER_RPM,
    MAX_RPM,
    CT,
    MAX_TW,
}

/** Already blended sticks, each in −1..1. Pitch is forward, roll is right. */
class Sticks {
    var pitch: Double = 0.0
    var roll: Double = 0.0
    var throttle: Double = 0.0
    var yaw: Double = 0.0

    fun set(pitch: Double, roll: Double, throttle: Double, yaw: Double) {
        this.pitch = pitch
        this.roll = roll
        this.throttle = throttle
        this.yaw = yaw
    }

    fun clear() {
        pitch = 0.0
        roll = 0.0
        throttle = 0.0
        yaw = 0.0
    }
}

/**
 * East, north, up. [psi] is heading, radians clockwise from north.
 * [tiltF] is nose-down, [tiltR] is right-wing-down, both radians.
 */
class DroneState {
    var x: Double = 0.0
    var y: Double = 0.0
    var z: Double = 1.5
    var vx: Double = 0.0
    var vy: Double = 0.0
    var vz: Double = 0.0
    var psi: Double = 0.0
    var tiltF: Double = 0.0
    var tiltR: Double = 0.0
    var yawRate: Double = 0.0
    var rpm: Double = 9640.0
    var thrustLimited: Boolean = false
    var attiFallback: Boolean = false
    var tiltDeg: Double = 0.0
    var holdX: Double = 0.0
    var holdY: Double = 0.0
    var holdZ: Double = 1.5
    var holding: Boolean = false
    var altHolding: Boolean = false

    fun speedH(): Double = kotlin.math.hypot(vx, vy)
}

/** Numbers the settings panel shows each frame. */
data class PhysicsReadout(
    val speed: Double = 0.0,
    val vz: Double = 0.0,
    val tiltDeg: Double = 0.0,
    val yawRateDeg: Double = 0.0,
    val modeLabel: String = "Normal",
    val rpm: Double = 9640.0,
    val thrustLimited: Boolean = false,
)

/** Picture axes: x east, y up, z north. */
data class CameraPose(
    val x: Float,
    val y: Float,
    val z: Float,
    val vx: Float,
    val vy: Float,
    val vz: Float,
    val yawDeg: Float,
    val yawRateDeg: Float,
    val pitchDeg: Float,
    val rollDeg: Float,
)
