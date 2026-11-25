package io.github.ibadullahhasan.yard.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import io.github.ibadullahhasan.yard.sim.AircraftState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

internal enum class FlightMap { YARD, PARK, BLOCK }

internal data class Vec3(val x: Float, val y: Float, val z: Float)

internal data class WorldFace(
    val pts: List<Vec3>,
    val normal: Vec3,
    val color: Color,
    val bias: Float,
    val edge: Boolean,
)

internal sealed class ChartMark {
    data class StrokeRect(val x: Float, val z: Float, val w: Float, val d: Float, val color: Color) : ChartMark()
    data class FillRect(val x: Float, val z: Float, val w: Float, val d: Float, val color: Color) : ChartMark()
    data class Disc(val x: Float, val z: Float, val r: Float, val color: Color) : ChartMark()
    data class Label(val x: Float, val z: Float, val text: String, val color: Color) : ChartMark()
}

internal data class BuiltWorld(
    val ground: List<WorldFace>,
    val solid: List<WorldFace>,
    val note: String,
    val sky: List<Color>,
    val field: List<Color>,
    val chartFill: Color,
    val chartSky: Color,
    val marks: List<ChartMark>,
    val poleCount: Int,
    val treeCount: Int,
    val hasHouse: Boolean,
    val hasPond: Boolean,
    val hasStreet: Boolean,
    val buildingWest: Boolean,
    val buildingEast: Boolean,
)

private const val NEAR = 0.25f
private const val OPEN_X = 3f
private const val OPEN_Y = 4f
private const val OPEN_Z = -12f
private const val OPEN_GIMBAL = -10f

private val light: Vec3 = run {
    val raw = Vec3(-0.55f, 0.78f, 0.36f)
    val len = hypot(raw.x, hypot(raw.y, raw.z)).coerceAtLeast(1e-4f)
    Vec3(raw.x / len, raw.y / len, raw.z / len)
}

internal fun shadeFactor(nx: Float, ny: Float, nz: Float): Float {
    val nd = nx * light.x + ny * light.y + nz * light.z
    return (0.46f + 0.54f * nd).coerceIn(0.22f, 1f)
}

internal fun shadeColor(color: Color, nx: Float, ny: Float, nz: Float): Color {
    val k = shadeFactor(nx, ny, nz)
    return Color(color.red * k, color.green * k, color.blue * k, color.alpha)
}

internal fun orderByDepth(depths: List<Float>): List<Int> =
    depths.indices.sortedByDescending { depths[it] }

/** Switching to a different map puts the aircraft back at the opening view. */
internal fun chooseMap(current: FlightMap, next: FlightMap, state: AircraftState): Pair<FlightMap, AircraftState> {
    if (current == next) return current to state
    return next to openingAircraft(state.homeX, state.homeZ)
}

internal fun openingAircraft(homeX: Float, homeZ: Float): AircraftState = AircraftState(
    x = OPEN_X,
    y = OPEN_Y,
    z = OPEN_Z,
    vx = 0f,
    vy = 0f,
    vz = 0f,
    yawDeg = 0f,
    yawRate = 0f,
    gimbalDeg = OPEN_GIMBAL,
    homeX = homeX,
    homeZ = homeZ,
)

/**
 * A finger on the flight picture does not yaw or tilt.
 * [yawDeltaDeg], [gimbalDeltaDeg], and [invertWheel] are ignored.
 * The remote and the on-screen sticks move the aircraft and the gimbal.
 */
@Suppress("UNUSED_PARAMETER")
internal fun poseAfterPictureDrag(
    state: AircraftState,
    yawDeltaDeg: Float,
    gimbalDeltaDeg: Float,
    invertWheel: Boolean,
): AircraftState = state

internal fun builtWorld(map: FlightMap): BuiltWorld = when (map) {
    FlightMap.YARD -> yardWorld
    FlightMap.PARK -> parkWorld
    FlightMap.BLOCK -> blockWorld
}

internal fun BuiltWorld.hasHomePad(): Boolean = solid.any { face ->
    face.pts.isNotEmpty() && face.pts.all { p ->
        abs(p.x) <= 1.65f && abs(p.z) <= 1.65f && p.y <= 0.12f
    }
}

private class WorldBuilder {
    val ground = ArrayList<WorldFace>()
    val solid = ArrayList<WorldFace>()

    fun push(list: MutableList<WorldFace>, pts: List<Vec3>, n: Vec3, color: Color, bias: Float = 0f, edge: Boolean = false) {
        val len = hypot(n.x, hypot(n.y, n.z)).coerceAtLeast(1e-4f)
        val normal = Vec3(n.x / len, n.y / len, n.z / len)
        list += WorldFace(pts, normal, shadeColor(color, normal.x, normal.y, normal.z), bias, edge)
    }

    fun addBox(
        list: MutableList<WorldFace>,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        color: Color,
        bias: Float = 0f,
    ) {
        val faces = listOf(
            listOf(Vec3(x0, y0, z1), Vec3(x1, y0, z1), Vec3(x1, y1, z1), Vec3(x0, y1, z1)) to Vec3(0f, 0f, 1f),
            listOf(Vec3(x1, y0, z0), Vec3(x0, y0, z0), Vec3(x0, y1, z0), Vec3(x1, y1, z0)) to Vec3(0f, 0f, -1f),
            listOf(Vec3(x1, y0, z1), Vec3(x1, y0, z0), Vec3(x1, y1, z0), Vec3(x1, y1, z1)) to Vec3(1f, 0f, 0f),
            listOf(Vec3(x0, y0, z0), Vec3(x0, y0, z1), Vec3(x0, y1, z1), Vec3(x0, y1, z0)) to Vec3(-1f, 0f, 0f),
            listOf(Vec3(x0, y1, z0), Vec3(x1, y1, z0), Vec3(x1, y1, z1), Vec3(x0, y1, z1)) to Vec3(0f, 1f, 0f),
        )
        for ((pts, n) in faces) push(list, pts, n, color, bias, edge = true)
        if (y0 > 0.03f) {
            push(
                list,
                listOf(Vec3(x0, y0, z1), Vec3(x0, y0, z0), Vec3(x1, y0, z0), Vec3(x1, y0, z1)),
                Vec3(0f, -1f, 0f),
                color,
                bias,
                edge = true,
            )
        }
    }

    fun addSphere(list: MutableList<WorldFace>, cx: Float, cy: Float, cz: Float, r: Float, color: Color) {
        val lats = 6
        val lons = 10
        fun vert(lat: Int, lon: Int): Vec3 {
            val phi = PI.toFloat() * lat / lats
            val theta = 2f * PI.toFloat() * lon / lons
            return Vec3(
                cx + r * sin(phi) * cos(theta),
                cy + r * cos(phi),
                cz + r * sin(phi) * sin(theta),
            )
        }
        for (lat in 0 until lats) {
            for (lon in 0 until lons) {
                val a = vert(lat, lon)
                val b = vert(lat, lon + 1)
                val c = vert(lat + 1, lon + 1)
                val d = vert(lat + 1, lon)
                val pts = when (lat) {
                    0 -> listOf(a, c, d)
                    lats - 1 -> listOf(a, b, c)
                    else -> listOf(a, b, c, d)
                }
                var nx = 0f
                var ny = 0f
                var nz = 0f
                for (p in pts) {
                    nx += p.x - cx
                    ny += p.y - cy
                    nz += p.z - cz
                }
                push(list, pts, Vec3(nx, ny, nz), color, edge = false)
            }
        }
    }

    fun addRoof(list: MutableList<WorldFace>, pts: List<Vec3>, color: Color) {
        val ax = pts[1].x - pts[0].x
        val ay = pts[1].y - pts[0].y
        val az = pts[1].z - pts[0].z
        val bx = pts[2].x - pts[0].x
        val by = pts[2].y - pts[0].y
        val bz = pts[2].z - pts[0].z
        var nx = ay * bz - az * by
        var ny = az * bx - ax * bz
        var nz = ax * by - ay * bx
        if (ny < 0f) {
            nx = -nx
            ny = -ny
            nz = -nz
        }
        push(list, pts, Vec3(nx, ny, nz), color, edge = true)
        push(list, pts, Vec3(-nx, -ny, -nz), color, edge = false)
    }

    fun addDisc(list: MutableList<WorldFace>, cx: Float, y: Float, cz: Float, r: Float, color: Color, steps: Int, bias: Float) {
        for (i in 0 until steps) {
            val a0 = (i.toFloat() / steps) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / steps) * 2f * PI.toFloat()
            push(
                list,
                listOf(
                    Vec3(cx, y, cz),
                    Vec3(cx + cos(a0) * r, y, cz + sin(a0) * r),
                    Vec3(cx + cos(a1) * r, y, cz + sin(a1) * r),
                ),
                Vec3(0f, 1f, 0f),
                color,
                bias,
                edge = false,
            )
        }
    }

    fun addSlab(list: MutableList<WorldFace>, x0: Float, z0: Float, x1: Float, z1: Float, y: Float, color: Color, bias: Float) {
        push(
            list,
            listOf(Vec3(x0, y, z0), Vec3(x1, y, z0), Vec3(x1, y, z1), Vec3(x0, y, z1)),
            Vec3(0f, 1f, 0f),
            color,
            bias,
            edge = false,
        )
    }

    fun addPad(list: MutableList<WorldFace>) {
        addBox(list, -1.6f, 0.02f, -1.6f, 1.6f, 0.055f, 1.6f, Color(0xFFF4F1EA))
        addBox(list, -0.62f, 0.055f, -0.85f, -0.38f, 0.1f, 0.85f, Color(0xFF1C242B), 0.2f)
        addBox(list, 0.38f, 0.055f, -0.85f, 0.62f, 0.1f, 0.85f, Color(0xFF1C242B), 0.2f)
        addBox(list, -0.5f, 0.055f, -0.14f, 0.5f, 0.1f, 0.14f, Color(0xFF1C242B), 0.35f)
    }

    fun addTree(list: MutableList<WorldFace>, x: Float, z: Float, h: Float, r: Float, leaf: Color) {
        val trunk = h * 0.5f
        val w = 0.16f
        addBox(list, x - w, 0f, z - w, x + w, trunk, z + w, Color(0xFF6A4B32))
        addSphere(list, x, trunk + r * 0.62f, z, r, leaf)
    }
}

private fun fenceStops(a: Float, b: Float, step: Float): List<Float> {
    val out = ArrayList<Float>()
    out += a
    var v = a + step
    while (v < b - 1e-4f) {
        out += v
        v += step
    }
    out += b
    return out
}

private fun WorldBuilder.addRails(axis: String, fixed: Float, stops: List<Float>, y: Float, color: Color) {
    for (i in 0 until stops.size - 1) {
        val a = stops[i] + 0.12f
        val b = stops[i + 1] - 0.12f
        if (b - a < 0.25f) continue
        if (axis == "x") addBox(solid, a, y - 0.04f, fixed - 0.03f, b, y + 0.04f, fixed + 0.03f, color)
        else addBox(solid, fixed - 0.03f, y - 0.04f, a, fixed + 0.03f, y + 0.04f, b, color)
    }
}

private fun padMarks(): List<ChartMark> = listOf(
    ChartMark.FillRect(-1.6f, -1.6f, 3.2f, 3.2f, Color(0xFFF4F1EA)),
    ChartMark.Label(0f, 0f, "H", Color(0xFF172026)),
)

private val yardWorld: BuiltWorld = run {
    val b = WorldBuilder()
    val x0 = -12f
    val x1 = 12f
    val z0 = -4f
    val z1 = 26f
    val post = 1.15f
    val step = 4f
    b.push(b.ground, listOf(Vec3(-250f, 0f, -250f), Vec3(250f, 0f, -250f), Vec3(250f, 0f, 250f), Vec3(-250f, 0f, 250f)), Vec3(0f, 1f, 0f), Color(0xFF7F9A52))
    b.push(
        b.ground,
        listOf(Vec3(x0, 0.012f, z0), Vec3(x1, 0.012f, z0), Vec3(x1, 0.012f, z1), Vec3(x0, 0.012f, z1)),
        Vec3(0f, 1f, 0f),
        Color(0xFF97B35F),
    )
    val half = 0.08f
    val xs = fenceStops(x0, x1, step)
    val zs = fenceStops(z0, z1, step)
    for (x in xs) {
        b.addBox(b.solid, x - half, 0f, z0 - half, x + half, post, z0 + half, Color(0xFF6B5B48))
        b.addBox(b.solid, x - half, 0f, z1 - half, x + half, post, z1 + half, Color(0xFF6B5B48))
    }
    for (z in zs) {
        if (abs(z - z0) < 1e-3f || abs(z - z1) < 1e-3f) continue
        b.addBox(b.solid, x0 - half, 0f, z - half, x0 + half, post, z + half, Color(0xFF6B5B48))
        b.addBox(b.solid, x1 - half, 0f, z - half, x1 + half, post, z + half, Color(0xFF6B5B48))
    }
    for (y in listOf(post * 0.42f, post * 0.84f)) {
        b.addRails("x", z0, xs, y, Color(0xFF8A7964))
        b.addRails("x", z1, xs, y, Color(0xFF8A7964))
        b.addRails("z", x0, zs, y, Color(0xFF8A7964))
        b.addRails("z", x1, zs, y, Color(0xFF8A7964))
    }
    b.addPad(b.solid)
    val hx0 = 3.4f
    val hx1 = 8.6f
    val hz0 = -2.4f
    val hz1 = 1.5f
    val wallY = 2.55f
    val ridgeY = 4.2f
    val ridgeZ = (hz0 + hz1) / 2f
    val overhang = 0.32f
    b.addBox(b.solid, hx0, 0f, hz0, hx1, wallY, hz1, Color(0xFFE4D2B5))
    b.addRoof(
        b.solid,
        listOf(
            Vec3(hx0 - overhang, wallY, hz0 - overhang),
            Vec3(hx1 + overhang, wallY, hz0 - overhang),
            Vec3(hx1 + overhang, ridgeY, ridgeZ),
            Vec3(hx0 - overhang, ridgeY, ridgeZ),
        ),
        Color(0xFF9A5644),
    )
    b.addRoof(
        b.solid,
        listOf(
            Vec3(hx1 + overhang, wallY, hz1 + overhang),
            Vec3(hx0 - overhang, wallY, hz1 + overhang),
            Vec3(hx0 - overhang, ridgeY, ridgeZ),
            Vec3(hx1 + overhang, ridgeY, ridgeZ),
        ),
        Color(0xFF9A5644),
    )
    b.push(b.solid, listOf(Vec3(hx0, wallY, hz1), Vec3(hx0, wallY, hz0), Vec3(hx0, ridgeY, ridgeZ)), Vec3(-1f, 0f, 0f), Color(0xFFD9C6A6), edge = true)
    b.push(b.solid, listOf(Vec3(hx1, wallY, hz0), Vec3(hx1, wallY, hz1), Vec3(hx1, ridgeY, ridgeZ)), Vec3(1f, 0f, 0f), Color(0xFFD9C6A6), edge = true)
    b.push(b.solid, listOf(Vec3(4.55f, 0.02f, hz0 - 0.03f), Vec3(5.75f, 0.02f, hz0 - 0.03f), Vec3(5.75f, 1.9f, hz0 - 0.03f), Vec3(4.55f, 1.9f, hz0 - 0.03f)), Vec3(0f, 0f, -1f), Color(0xFF5C4032), bias = 0.08f, edge = true)
    b.push(b.solid, listOf(Vec3(6.55f, 1.25f, hz0 - 0.03f), Vec3(7.85f, 1.25f, hz0 - 0.03f), Vec3(7.85f, 2.1f, hz0 - 0.03f), Vec3(6.55f, 2.1f, hz0 - 0.03f)), Vec3(0f, 0f, -1f), Color(0xFFC5E4F2), bias = 0.08f, edge = true)
    for ((x, z) in YardPoles) {
        b.addBox(b.solid, x - 0.07f, 0f, z - 0.07f, x + 0.07f, 3.12f, z + 0.07f, Color(0xFFF2C14E))
        b.addBox(b.solid, x - 0.16f, 3.02f, z - 0.16f, x + 0.16f, 3.34f, z + 0.16f, Color(0xFFF2C14E))
    }
    val trees = listOf(
        floatArrayOf(-7.5f, 5.5f, 2.5f, 1.45f) to Color(0xFF2F6B3C),
        floatArrayOf(8.4f, 8.5f, 3.0f, 1.7f) to Color(0xFF3D7D48),
        floatArrayOf(-9.2f, 15.5f, 2.3f, 1.3f) to Color(0xFF245833),
    )
    for ((spec, leaf) in trees) b.addTree(b.solid, spec[0], spec[1], spec[2], spec[3], leaf)
    BuiltWorld(
        ground = b.ground,
        solid = b.solid,
        note = "The fenced yard, the house, and the four poles.",
        sky = listOf(Color(0xFFC5E2F4), Color(0xFF87B4D6), Color(0xFFB7C9B0)),
        field = listOf(Color(0xFFD5DEB6), Color(0xFFA9BB7E), Color(0xFF6E8D4C)),
        chartFill = Color(0xFF8EAE62),
        chartSky = Color(0xFFB7D4EA),
        marks = listOf(ChartMark.StrokeRect(x0, z0, x1 - x0, z1 - z0, Color(0xB33C3428))) + padMarks(),
        poleCount = 4,
        treeCount = 3,
        hasHouse = true,
        hasPond = false,
        hasStreet = false,
        buildingWest = false,
        buildingEast = true,
    )
}

private val parkWorld: BuiltWorld = run {
    val b = WorldBuilder()
    b.push(b.ground, listOf(Vec3(-250f, 0f, -250f), Vec3(250f, 0f, -250f), Vec3(250f, 0f, 250f), Vec3(-250f, 0f, 250f)), Vec3(0f, 1f, 0f), Color(0xFF5F9A45))
    b.addSlab(b.ground, -1.4f, 1.8f, 1.4f, 9.2f, 0.02f, Color(0xFFC6B394), 0.02f)
    b.addDisc(b.ground, 0f, 0.03f, 14f, 4.2f, Color(0xFF3F86B5), 22, 0.04f)
    b.addDisc(b.ground, 0f, 0.04f, 14f, 3.3f, Color(0xFF67B4D4), 18, 0.08f)
    b.addPad(b.solid)
    val trees = listOf(
        floatArrayOf(-9f, 5f, 3.4f, 1.9f) to Color(0xFF2F6B3C),
        floatArrayOf(-12f, 14f, 4.1f, 2.2f) to Color(0xFF245833),
        floatArrayOf(-6f, 22f, 3.2f, 1.7f) to Color(0xFF3D7D48),
        floatArrayOf(7f, 20f, 3.8f, 2.0f) to Color(0xFF1F5A32),
        floatArrayOf(11f, 10f, 2.9f, 1.6f) to Color(0xFF347246),
        floatArrayOf(8f, 4f, 3.3f, 1.8f) to Color(0xFF2A6A3E),
    )
    for ((spec, leaf) in trees) b.addTree(b.solid, spec[0], spec[1], spec[2], spec[3], leaf)
    b.addBox(b.solid, -5.2f, 0.35f, 6.4f, -3.4f, 0.7f, 7.5f, Color(0xFF8B6244))
    b.addBox(b.solid, -5.05f, 0f, 6.5f, -4.85f, 0.35f, 6.75f, Color(0xFF6A4B32))
    b.addBox(b.solid, -3.75f, 0f, 6.5f, -3.55f, 0.35f, 6.75f, Color(0xFF6A4B32))
    BuiltWorld(
        ground = b.ground,
        solid = b.solid,
        note = "Open grass, a pond, and a ring of trees.",
        sky = listOf(Color(0xFFD4EEF8), Color(0xFF8EC0DC), Color(0xFFC5D7B4)),
        field = listOf(Color(0xFFD7E6B4), Color(0xFF8FBF62), Color(0xFF4F8A3C)),
        chartFill = Color(0xFF7EAF55),
        chartSky = Color(0xFFB7D4EA),
        marks = listOf(
            ChartMark.FillRect(-1.4f, 1.8f, 2.8f, 7.4f, Color(0xFFC6B394)),
            ChartMark.Disc(0f, 14f, 4.2f, Color(0xFF3F86B5)),
            ChartMark.FillRect(-9.4f, 4.2f, 0.8f, 0.8f, Color(0xFF245833)),
            ChartMark.FillRect(10.4f, 9.2f, 0.8f, 0.8f, Color(0xFF245833)),
        ) + padMarks(),
        poleCount = 0,
        treeCount = 6,
        hasHouse = false,
        hasPond = true,
        hasStreet = false,
        buildingWest = false,
        buildingEast = false,
    )
}

private fun WorldBuilder.addFrontGlass(x0: Float, x1: Float, z: Float, rows: List<Pair<Float, Float>>) {
    for ((y0, y1) in rows) {
        push(
            solid,
            listOf(Vec3(x0, y0, z), Vec3(x1, y0, z), Vec3(x1, y1, z), Vec3(x0, y1, z)),
            Vec3(0f, 0f, -1f),
            Color(0xFFC5E4F2),
            bias = 0.08f,
            edge = true,
        )
    }
}

private val blockWorld: BuiltWorld = run {
    val b = WorldBuilder()
    b.push(b.ground, listOf(Vec3(-250f, 0f, -250f), Vec3(250f, 0f, -250f), Vec3(250f, 0f, 250f), Vec3(-250f, 0f, 250f)), Vec3(0f, 1f, 0f), Color(0xFF5C6360))
    b.addSlab(b.ground, -4.2f, -20f, 4.2f, 32f, 0.015f, Color(0xFF9AA09A), 0.01f)
    b.addSlab(b.ground, -22f, -4.2f, 22f, 4.2f, 0.016f, Color(0xFF9AA09A), 0.015f)
    b.addSlab(b.ground, -0.08f, -18f, 0.08f, -2.2f, 0.03f, Color(0xFFE2C14E), 0.04f)
    b.addSlab(b.ground, -0.08f, 2.2f, 0.08f, 28f, 0.03f, Color(0xFFE2C14E), 0.04f)
    b.addPad(b.solid)
    b.addBox(b.solid, -18f, 0f, -2f, -6f, 8f, 14f, Color(0xFFD5D8DC))
    b.addFrontGlass(-14f, -11f, -2.04f, listOf(1.4f to 2.6f, 3.4f to 4.6f, 5.4f to 6.6f))
    b.addFrontGlass(-10f, -7.2f, -2.04f, listOf(1.4f to 2.6f, 3.4f to 4.6f, 5.4f to 6.6f))
    b.push(b.solid, listOf(Vec3(-9.2f, 0.02f, -2.04f), Vec3(-7.6f, 0.02f, -2.04f), Vec3(-7.6f, 2.3f, -2.04f), Vec3(-9.2f, 2.3f, -2.04f)), Vec3(0f, 0f, -1f), Color(0xFF5C4032), bias = 0.1f, edge = true)
    b.addBox(b.solid, 6f, 0f, -6f, 16f, 5f, 6f, Color(0xFFC4A07A))
    b.addFrontGlass(8f, 10.2f, -6.04f, listOf(1.3f to 2.4f, 3.0f to 4.1f))
    b.addFrontGlass(12f, 14.4f, -6.04f, listOf(1.3f to 2.4f, 3.0f to 4.1f))
    b.push(b.solid, listOf(Vec3(10.6f, 0.02f, -6.04f), Vec3(12.2f, 0.02f, -6.04f), Vec3(12.2f, 2.2f, -6.04f), Vec3(10.6f, 2.2f, -6.04f)), Vec3(0f, 0f, -1f), Color(0xFF4A3428), bias = 0.1f, edge = true)
    b.addBox(b.solid, 6f, 0f, 12f, 15f, 12f, 26f, Color(0xFF7F8B96))
    b.addFrontGlass(8f, 13f, 11.96f, listOf(1.6f to 3.0f, 4.2f to 5.6f, 6.8f to 8.2f, 9.4f to 10.8f))
    b.addBox(b.solid, -14f, 0f, 18f, -6f, 6.5f, 30f, Color(0xFFE4D8C8))
    b.addFrontGlass(-12f, -8f, 17.96f, listOf(1.4f to 2.6f, 3.6f to 4.8f))
    for ((x, z) in listOf(-4.6f to -8f, 4.6f to -8f, -4.6f to 10f, 4.6f to 10f)) {
        b.addBox(b.solid, x - 0.06f, 0f, z - 0.06f, x + 0.06f, 3.4f, z + 0.06f, Color(0xFF3A4046))
        b.addBox(b.solid, x - 0.28f, 3.25f, z - 0.28f, x + 0.28f, 3.55f, z + 0.28f, Color(0xFFF4E7B0))
    }
    BuiltWorld(
        ground = b.ground,
        solid = b.solid,
        note = "A street with buildings on both sides.",
        sky = listOf(Color(0xFFD5DDE4), Color(0xFF9AAFBF), Color(0xFFB7B8B0)),
        field = listOf(Color(0xFFC5C8C2), Color(0xFF8D928C), Color(0xFF5C6360)),
        chartFill = Color(0xFF6A706C),
        chartSky = Color(0xFFC5D0D8),
        marks = listOf(
            ChartMark.FillRect(-18f, -2f, 12f, 16f, Color(0xFFD5D8DC)),
            ChartMark.FillRect(6f, -6f, 10f, 12f, Color(0xFFC4A07A)),
            ChartMark.FillRect(6f, 12f, 9f, 14f, Color(0xFF7F8B96)),
            ChartMark.FillRect(-14f, 18f, 8f, 12f, Color(0xFFE4D8C8)),
        ) + padMarks(),
        poleCount = 0,
        treeCount = 0,
        hasHouse = false,
        hasPond = false,
        hasStreet = true,
        buildingWest = true,
        buildingEast = true,
    )
}

private fun faceVisible(face: WorldFace, cam: AircraftState): Boolean {
    val p = face.pts[0]
    val vx = cam.x - p.x
    val vy = cam.y - p.y
    val vz = cam.z - p.z
    return vx * face.normal.x + vy * face.normal.y + vz * face.normal.z > 1e-4f
}

private fun hit(a: CameraPoint, b: CameraPoint): CameraPoint {
    val denom = b.z - a.z
    val t = if (abs(denom) < 1e-6f) 0f else (NEAR - a.z) / denom
    return CameraPoint(
        x = a.x + (b.x - a.x) * t,
        y = a.y + (b.y - a.y) * t,
        z = NEAR,
    )
}

private fun clipPoly(points: List<CameraPoint>): List<CameraPoint>? {
    if (points.size < 3) return null
    val out = ArrayList<CameraPoint>()
    for (i in points.indices) {
        val a = points[i]
        val b = points[(i + 1) % points.size]
        val aIn = a.z >= NEAR
        val bIn = b.z >= NEAR
        if (aIn && bIn) out += b
        else if (aIn && !bIn) out += hit(a, b)
        else if (!aIn && bIn) {
            out += hit(a, b)
            out += b
        }
    }
    return if (out.size >= 3) out else null
}

private data class DrawnFace(val poly: List<CameraPoint>, val color: Color, val edge: Boolean, val depth: Float)

private fun DrawScope.project(cam: CameraPoint, focal: Float): Offset =
    Offset(size.width / 2f + cam.x / cam.z * focal, size.height / 2f - cam.y / cam.z * focal)

private fun DrawScope.fillProjected(poly: List<CameraPoint>, color: Color, edge: Boolean, focal: Float) {
    val margin = max(size.width, size.height) * 3f
    val path = Path()
    var near = false
    for (i in poly.indices) {
        val s = project(poly[i], focal)
        if (!s.x.isFinite() || !s.y.isFinite()) return
        if (s.x > -margin && s.x < size.width + margin && s.y > -margin && s.y < size.height + margin) near = true
        val x = s.x.coerceIn(-margin, size.width + margin)
        val y = s.y.coerceIn(-margin, size.height + margin)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    if (!near) return
    path.close()
    drawPath(path, color)
    if (!edge || poly.any { it.z < 0.8f }) return
    drawPath(path, Color(0x38201812), style = Stroke(width = 1f))
}

private fun DrawScope.drawFaceList(faces: List<WorldFace>, state: AircraftState, sort: Boolean, focal: Float) {
    val drawn = ArrayList<DrawnFace>()
    for (face in faces) {
        if (!faceVisible(face, state)) continue
        val cam = ArrayList<CameraPoint>(face.pts.size)
        var missing = false
        for (p in face.pts) {
            val point = cameraPoint(p.x, p.y, p.z, state.x, state.y, state.z, state.yawDeg, state.gimbalDeg)
            if (point == null) {
                missing = true
                break
            }
            cam += point
        }
        if (missing) continue
        val poly = clipPoly(cam) ?: continue
        var depth = 0f
        for (p in poly) depth += p.z
        drawn += DrawnFace(poly, face.color, face.edge, depth / poly.size - face.bias)
    }
    val ordered = if (sort) drawn.sortedByDescending { it.depth } else drawn
    for (item in ordered) fillProjected(item.poly, item.color, item.edge, focal)
}

internal fun DrawScope.drawFlightPicture(state: AircraftState, world: BuiltWorld) {
    val width = size.width
    val height = size.height
    if (width < 1f || height < 1f) return
    val horizonY = horizonEnds(width, height, state.gimbalDeg, CAMERA_FOV_H_RADIANS).centerY
    drawRect(
        brush = Brush.verticalGradient(world.sky, startY = 0f, endY = height),
        size = androidx.compose.ui.geometry.Size(width, height),
    )
    val top = horizonY.coerceIn(0f, height)
    if (top < height) {
        drawRect(
            brush = Brush.verticalGradient(world.field, startY = top, endY = height),
            topLeft = Offset(0f, top),
            size = androidx.compose.ui.geometry.Size(width, height - top),
        )
    }
    val bandTop = (horizonY - 28f).coerceAtLeast(0f)
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color.Transparent, Color(0x47FFFFFF), Color.Transparent),
            startY = horizonY - 28f,
            endY = horizonY + 28f,
        ),
        topLeft = Offset(0f, bandTop),
        size = androidx.compose.ui.geometry.Size(width, min(height, horizonY + 28f) - bandTop),
    )
    if (horizonY in -2f..height + 2f) {
        drawLine(Color.White.copy(alpha = 0.85f), Offset(0f, horizonY), Offset(width, horizonY), strokeWidth = 2f)
    }
    val focal = (width / 2f) / tan(CAMERA_FOV_H_RADIANS / 2.0).toFloat()
    drawFaceList(world.ground, state, sort = false, focal)
    drawFaceList(world.solid, state, sort = true, focal)
    drawLine(Color.White.copy(alpha = 0.9f), Offset(width / 2f - 14f, height / 2f), Offset(width / 2f + 14f, height / 2f), 2f)
    drawLine(Color.White.copy(alpha = 0.9f), Offset(width / 2f, height / 2f - 14f), Offset(width / 2f, height / 2f + 14f), 2f)
}

internal fun DrawScope.drawMiniMap(state: AircraftState, world: BuiltWorld) {
    val w = size.width
    val h = size.height
    drawRect(world.chartFill, size = androidx.compose.ui.geometry.Size(w, h))
    drawRect(world.chartSky, size = androidx.compose.ui.geometry.Size(w, h * 14f / 72f))
    val scale = (w - 10f) / 72f
    val cx = w / 2f
    val cy = h / 2f + 6f
    fun px(x: Float) = cx + x * scale
    fun pz(z: Float) = cy - z * scale
    for (mark in world.marks) {
        when (mark) {
            is ChartMark.StrokeRect -> drawRect(
                color = mark.color,
                topLeft = Offset(px(mark.x), pz(mark.z + mark.d)),
                size = androidx.compose.ui.geometry.Size(mark.w * scale, mark.d * scale),
                style = Stroke(width = 1f),
            )
            is ChartMark.FillRect -> drawRect(
                color = mark.color,
                topLeft = Offset(px(mark.x), pz(mark.z + mark.d)),
                size = androidx.compose.ui.geometry.Size(mark.w * scale, mark.d * scale),
            )
            is ChartMark.Disc -> drawCircle(mark.color, radius = mark.r * scale, center = Offset(px(mark.x), pz(mark.z)))
            is ChartMark.Label -> {
                val x = px(mark.x)
                val y = pz(mark.z)
                drawLine(mark.color, Offset(x - 3f, y - 4f), Offset(x - 3f, y + 4f), 1.2f)
                drawLine(mark.color, Offset(x + 3f, y - 4f), Offset(x + 3f, y + 4f), 1.2f)
                drawLine(mark.color, Offset(x - 3f, y), Offset(x + 3f, y), 1.2f)
            }
        }
    }
    val yaw = state.yawDeg * (PI.toFloat() / 180f)
    val side = min(w, h)
    val layout = minimapLayout(state.x, state.z, state.yawDeg, state.homeX, state.homeZ, side, 8f)
    val origin = minimapOrigin(w, h)
    val ox = layout.aircraft.x + origin.x
    val oy = layout.aircraft.y + origin.y
    if (layout.aircraft.offMap) {
        drawMapEdgeArrow(ox, oy, layout.aircraft.outX, layout.aircraft.outY, w, h)
    }
    if (layout.pad.offMap) {
        val px = layout.pad.x + origin.x
        val py = layout.pad.y + origin.y
        drawCircle(Color.White, radius = 3f, center = Offset(px, py))
        drawMapEdgeArrow(px, py, layout.pad.outX, layout.pad.outY, w, h)
    }
    val tip = Offset(ox + sin(yaw) * -5f, oy - cos(yaw) * 5f)
    val left = Offset(ox + sin(yaw) * 4f - cos(yaw) * 3.5f, oy + cos(yaw) * 4f - sin(yaw) * 3.5f)
    val right = Offset(ox + sin(yaw) * 4f + cos(yaw) * 3.5f, oy + cos(yaw) * 4f + sin(yaw) * 3.5f)
    val arrow = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(left.x, left.y)
        lineTo(right.x, right.y)
        close()
    }
    drawPath(arrow, Color.White)
}

private fun DrawScope.drawMapEdgeArrow(
    x: Float,
    y: Float,
    outX: Float,
    outY: Float,
    width: Float,
    height: Float,
) {
    val arrow = mapEdgeArrow(x, y, outX, outY, width, height)
    val path = Path().apply {
        moveTo(arrow.tipX, arrow.tipY)
        lineTo(arrow.leftX, arrow.leftY)
        lineTo(arrow.rightX, arrow.rightY)
        close()
    }
    drawPath(path, Color.White)
}
