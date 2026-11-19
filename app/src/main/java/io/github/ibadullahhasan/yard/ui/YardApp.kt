package io.github.ibadullahhasan.yard.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.github.ibadullahhasan.yard.input.AxisMap
import io.github.ibadullahhasan.yard.input.Pace
import io.github.ibadullahhasan.yard.sim.AircraftState
import io.github.ibadullahhasan.yard.sim.SpeedMode
import io.github.ibadullahhasan.yard.usb.LinkPhase
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan
import kotlinx.coroutines.isActive

private val SkyTop = Color(0xFF3E78AE)
private val SkyHorizon = Color(0xFFD6E6F2)
private val GroundFar = Color(0xFFD9DCC8)
private val GroundNear = Color(0xFF7C9858)
private val Ink = Color(0xFF172026)
private val Panel = Color(0xCC101418)
private val Muted = Color(0xFF9AABBA)
private val Pole = Color(0xFFF2C14E)
private val Pad = Color(0xFFF4F1EA)
private val PathColor = Color(0xFFD2C0A0)
private val FenceColor = Color(0xFF8B6B45)
private val Trunk = Color(0xFF6A4630)
private val Canopy = Color(0xFF3E6B3A)
private val Mark = Color(0xFF243038)
private val GridRgb = Color(0xFF1E2A22)

internal const val CableHint =
    "Bottom USB-C, data cable, phone as host. Leave the clamp cable unplugged."

internal const val CAMERA_FOV_H_DEGREES = 83.0
internal val CAMERA_FOV_H_RADIANS = CAMERA_FOV_H_DEGREES * PI / 180.0

/** The yard replaces the old 80 m debug field. Grid lines stay inside this fence. */
internal data class YardFence(
    val minX: Float,
    val maxX: Float,
    val minZ: Float,
    val maxZ: Float,
)

internal val YardFenceBox = YardFence(minX = -6f, maxX = 6f, minZ = -4f, maxZ = 8f)
internal const val YARD_GRID_STEP = 2f

internal val YardPoles = listOf(
    0f to 10f,
    7f to 18f,
    -7f to 18f,
    0f to 28f,
)

internal val YardTrees = listOf(
    -4.6f to 2.2f,
    4.5f to 5.4f,
    -2.8f to 6.8f,
)

/** A short path from the pad toward the far fence, in world x/z. */
internal val YardPath = listOf(
    -0.65f to 1.2f,
    0.65f to 1.2f,
    0.65f to 4.2f,
    -0.65f to 4.2f,
)

/** Three filled bars of the pad H, each a quad in world x/z. */
internal val PadHQuads: List<List<Pair<Float, Float>>> = listOf(
    listOf(-0.78f to -0.9f, -0.5f to -0.9f, -0.5f to 0.9f, -0.78f to 0.9f),
    listOf(0.5f to -0.9f, 0.78f to -0.9f, 0.78f to 0.9f, 0.5f to 0.9f),
    listOf(-0.78f to -0.14f, 0.78f to -0.14f, 0.78f to 0.14f, -0.78f to 0.14f),
)

internal const val POLE_SHADOW_METERS = 1.15f
internal const val TREE_SHADOW_METERS = 1.5f

@Composable
fun YardApp(model: YardViewModel, onConnect: () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFE7EEF4), surface = Panel)) {
        var lastFrame by remember { mutableStateOf(0L) }
        LaunchedEffect(Unit) {
            while (isActive) {
                withFrameNanos { frame ->
                    if (lastFrame != 0L) {
                        model.frame((frame - lastFrame) / 1_000_000_000f)
                    }
                    lastFrame = frame
                }
            }
        }
        Box(Modifier.fillMaxSize().background(SkyTop)) {
            Canvas(Modifier.fillMaxSize()) {
                drawCamera(model.aircraft)
            }
            Column(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(12.dp),
            ) {
                TelemetryStrip(model)
                LinkBar(model, onConnect)
                val sticks = model.sticksOnScreen()
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    StickPad(
                        remoteDriving = model.remoteDriving,
                        label = "Left  up/down and turn",
                        horizontal = sticks.leftX,
                        vertical = sticks.leftY,
                        onChange = { x, y ->
                            model.onTouch(model.touch.copy(leftX = x, leftY = y))
                        },
                        onRelease = { model.onTouch(model.touch.copy(leftX = 0f, leftY = 0f)) },
                        modifier = Modifier.align(Alignment.BottomStart),
                    )
                    StickPad(
                        remoteDriving = model.remoteDriving,
                        label = "Right  move",
                        horizontal = sticks.rightX,
                        vertical = sticks.rightY,
                        onChange = { x, y ->
                            model.onTouch(model.touch.copy(rightX = x, rightY = y))
                        },
                        onRelease = { model.onTouch(model.touch.copy(rightX = 0f, rightY = 0f)) },
                        modifier = Modifier.align(Alignment.BottomEnd),
                    )
                }
                ControlRow(model)
            }
        }
        if (model.showAxes) {
            AxisDialog(model.axisMap, onChange = model::updateMap, onClose = { model.showAxes = false })
        }
    }
}

@Composable
private fun TelemetryStrip(model: YardViewModel) {
    val craft = model.aircraft
    val speed = hypot(craft.vx, craft.vz)
    Row(
        Modifier
            .fillMaxWidth()
            .background(Panel, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Metric("Height", "${format1(craft.y)} m")
        Metric("Speed", "${format1(speed)} m/s")
        Metric("From pad", "${format1(distanceFromPad(craft))} m")
        Column(horizontalAlignment = Alignment.End) {
            Text("Mode", color = Muted, style = MaterialTheme.typography.labelSmall)
            Text(
                modeName(model.mode),
                color = modeLabelColor(model.remoteDriving),
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Column {
        Text(label, color = Muted, style = MaterialTheme.typography.labelSmall)
        Text(value, color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinkBar(model: YardViewModel, onConnect: () -> Unit) {
    val connected = !cableHintVisible(model.phase)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .background(Panel, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = if (connected) 8.dp else 12.dp),
    ) {
        if (!connected) {
            Text(CableHint, color = Color.White, style = MaterialTheme.typography.bodySmall)
            Text(
                statusWord(model.phase, model.pace),
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        FlowRow(
            Modifier.fillMaxWidth().padding(top = if (connected) 0.dp else 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (connected) {
                Text(
                    statusWord(model.phase, model.pace),
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(end = 4.dp),
                )
            }
            Button(onClick = onConnect) { Text("Connect") }
            TextButton(onClick = { model.showAxes = true }) { Text("Fix sticks") }
        }
    }
}

/** The long cable paragraph stays up until the link is actually connected. */
internal fun cableHintVisible(phase: LinkPhase): Boolean = phase !is LinkPhase.Connected

/**
 * One word once the cable is up: Live, Slow, or Silent.
 * Anything else is the reason the link is not up yet.
 */
internal fun statusWord(phase: LinkPhase, pace: Pace): String = when (phase) {
    LinkPhase.Connected -> when (pace) {
        Pace.LIVE -> "Live"
        Pace.SLOW -> "Slow"
        Pace.SILENT -> "Silent"
    }
    LinkPhase.NoDevice -> "No controller. Plug in the bottom port, then tap Connect."
    LinkPhase.NeedsPermission -> "Allow USB access, then the sticks can be read."
    LinkPhase.Probing -> "Looking for the sticks."
    LinkPhase.Waiting -> "Waiting for the first stick message."
    is LinkPhase.Failed -> phase.message
}

internal fun distanceFromPad(state: AircraftState): Float =
    hypot(state.x - state.homeX, state.z - state.homeZ)

internal fun modeName(mode: SpeedMode): String = when (mode) {
    SpeedMode.CINE -> "Cine"
    SpeedMode.NORMAL -> "Normal"
    SpeedMode.SPORT -> "Sport"
}

/** White while the remote owns the mode. A quieter color while the screen does. */
internal fun modeLabelColor(remoteDriving: Boolean): Color =
    if (remoteDriving) Color.White else Muted

internal fun stickPadSize(remoteDriving: Boolean): Dp = if (remoteDriving) 76.dp else 128.dp

internal fun stickPadAlpha(remoteDriving: Boolean): Float = if (remoteDriving) 0.32f else 1f

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ControlRow(model: YardViewModel) {
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SpeedMode.entries.forEach { speed ->
            val selected = model.mode == speed
            Button(
                onClick = { model.selectMode(speed) },
                enabled = !model.remoteDriving,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selected) Color.White else Color(0xFF2A343C),
                    contentColor = if (selected) Ink else Color.White,
                    disabledContainerColor = if (selected) Color.White else Color(0xFF2A343C),
                    disabledContentColor = if (selected) Ink else Color.White,
                ),
            ) {
                Text(modeName(speed))
            }
        }
        val returning = model.returnHome
        Button(
            onClick = { model.toggleReturnHome() },
            enabled = !model.remoteDriving,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (returning) Color.White else Color(0xFF2A343C),
                contentColor = if (returning) Ink else Color.White,
                disabledContainerColor = if (returning) Color.White else Color(0xFF2A343C),
                disabledContentColor = if (returning) Ink else Color.White,
            ),
        ) {
            Text(if (returning) "Stop return" else "Return home")
        }
        Button(onClick = { model.reset() }) { Text("Reset") }
    }
}

@Composable
private fun StickPad(
    remoteDriving: Boolean,
    label: String,
    horizontal: Float,
    vertical: Float,
    onChange: (Float, Float) -> Unit,
    onRelease: () -> Unit,
    modifier: Modifier,
) {
    val enabled = !remoteDriving
    Column(modifier.alpha(stickPadAlpha(remoteDriving)), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = Ink)
        Box(
            Modifier
                .padding(top = 4.dp)
                .size(stickPadSize(remoteDriving))
                .background(Color(0x66101418), CircleShape)
                .border(2.dp, Color.White, CircleShape)
                .then(
                    if (!enabled) {
                        Modifier
                    } else {
                        Modifier.pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                fun report(x: Float, y: Float) {
                                    val cx = size.width / 2f
                                    val cy = size.height / 2f
                                    val radius = min(size.width, size.height) / 2f
                                    var dx = (x - cx) / radius
                                    var dy = (cy - y) / radius
                                    val mag = hypot(dx, dy)
                                    if (mag > 1f) {
                                        dx /= mag
                                        dy /= mag
                                    }
                                    onChange(dx, dy)
                                }
                                report(down.position.x, down.position.y)
                                drag(down.id) { change ->
                                    val next = change.position
                                    report(next.x, next.y)
                                    if (change.positionChange() != Offset.Zero) change.consume()
                                }
                                onRelease()
                            }
                        }
                    },
                ),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val inset = if (remoteDriving) 12.dp.toPx() else 20.dp.toPx()
                val travel = min(size.width, size.height) / 2f - inset
                val knob = Offset(cx + horizontal * travel, cy - vertical * travel)
                drawLine(Color.White.copy(alpha = 0.7f), Offset(cx, cy), knob, strokeWidth = 4f)
                drawCircle(Color.White, radius = if (remoteDriving) 11.dp.toPx() else 18.dp.toPx(), center = knob)
            }
        }
    }
}

@Composable
private fun AxisDialog(map: AxisMap, onChange: (AxisMap) -> Unit, onClose: () -> Unit) {
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp
    Dialog(onDismissRequest = onClose) {
        Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF1C242B)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("If a stick feels backwards", color = Color.White, fontWeight = FontWeight.SemiBold)
                Toggle("Left stick sideways is backwards", map.invertLeftX) { onChange(map.copy(invertLeftX = it)) }
                Toggle("Left stick up and down is backwards", map.invertLeftY) { onChange(map.copy(invertLeftY = it)) }
                Toggle("Right stick sideways is backwards", map.invertRightX) { onChange(map.copy(invertRightX = it)) }
                Toggle("Right stick forward and back is backwards", map.invertRightY) { onChange(map.copy(invertRightY = it)) }
                Toggle("Wheel is backwards", map.invertWheel) { onChange(map.copy(invertWheel = it)) }
                Toggle("Swap sideways and forward on the left stick", map.swapLeftAxes) { onChange(map.copy(swapLeftAxes = it)) }
                Toggle("Swap sideways and forward on the right stick", map.swapRightAxes) { onChange(map.copy(swapRightAxes = it)) }
                Toggle("Swap the two sticks", map.swapSticks) { onChange(map.copy(swapSticks = it)) }
                Button(onClick = onClose, modifier = Modifier.padding(top = 8.dp)) { Text("Done") }
            }
        }
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChecked)
        Text(label, color = Color.White, modifier = Modifier.weight(1f))
    }
}

private fun format1(value: Float): String = "%.1f".format(value)

internal data class CameraPoint(val x: Float, val y: Float, val z: Float)

internal data class HomeArrow(val x: Float, val y: Float, val dirX: Float, val dirY: Float)

internal data class GroundSegment(val x0: Float, val z0: Float, val x1: Float, val z1: Float)

/**
 * Where the horizon crosses the screen. Positive pitch (nose down) lifts it.
 * Positive roll (right wing down) raises the right end and lowers the left,
 * so the ground fills the right side of the picture.
 */
internal data class HorizonEnds(val centerY: Float, val leftY: Float, val rightY: Float)

internal fun horizonEnds(
    width: Float,
    height: Float,
    gimbalDeg: Float,
    pitchDeg: Float,
    rollDeg: Float,
    fovHRadians: Double,
): HorizonEnds {
    val fovV = 2.0 * atan(tan(fovHRadians / 2.0) * (height / width).toDouble())
    val lookDown = Math.toRadians((-gimbalDeg + pitchDeg).toDouble())
    val offset = (tan(lookDown) / tan(fovV / 2.0)).toFloat() * (height / 2f)
    val centerY = height / 2f - offset
    val roll = (rollDeg * (PI.toFloat() / 180f)).coerceIn(-1.2f, 1.2f)
    val half = width / 2f
    val tilt = tan(roll)
    return HorizonEnds(
        centerY = centerY,
        leftY = centerY + half * tilt,
        rightY = centerY - half * tilt,
    )
}

/**
 * Yaw and gimbal, plus the airframe pitch and roll when those are not level.
 * Positive [CameraPoint.z] is in front of the lens. This does not drop points behind the camera.
 * [pitchDeg] and [rollDeg] default to level so a yaw-and-gimbal call stays the old basis.
 */
internal fun cameraPoint(
    worldX: Float,
    worldY: Float,
    worldZ: Float,
    camX: Float,
    camY: Float,
    camZ: Float,
    yawDeg: Float,
    gimbalDeg: Float,
    pitchDeg: Float = 0f,
    rollDeg: Float = 0f,
): CameraPoint? {
    val yaw = yawDeg * (PI.toFloat() / 180f)
    val pitch = (gimbalDeg - pitchDeg) * (PI.toFloat() / 180f)
    val lookX = sin(yaw) * cos(pitch)
    val lookY = sin(pitch)
    val lookZ = cos(yaw) * cos(pitch)
    var upX = 0f
    var upY = 1f
    var upZ = 0f
    if (abs(lookY) > 0.95f) {
        upX = sin(yaw)
        upY = 0f
        upZ = cos(yaw)
    }
    val rx = lookY * upZ - lookZ * upY
    val ry = lookZ * upX - lookX * upZ
    val rz = lookX * upY - lookY * upX
    val rlen = hypot(rx, hypot(ry, rz))
    if (rlen < 1e-4f) return null
    var rightX = rx / rlen
    var rightY = ry / rlen
    var rightZ = rz / rlen
    var camUpX = rightY * lookZ - rightZ * lookY
    var camUpY = rightZ * lookX - rightX * lookZ
    var camUpZ = rightX * lookY - rightY * lookX
    if (abs(rollDeg) > 0.01f) {
        val roll = rollDeg * (PI.toFloat() / 180f)
        val c = cos(roll)
        val s = sin(roll)
        val rolledRightX = c * rightX - s * camUpX
        val rolledRightY = c * rightY - s * camUpY
        val rolledRightZ = c * rightZ - s * camUpZ
        val rolledUpX = s * rightX + c * camUpX
        val rolledUpY = s * rightY + c * camUpY
        val rolledUpZ = s * rightZ + c * camUpZ
        rightX = rolledRightX
        rightY = rolledRightY
        rightZ = rolledRightZ
        camUpX = rolledUpX
        camUpY = rolledUpY
        camUpZ = rolledUpZ
    }
    val dx = worldX - camX
    val dy = worldY - camY
    val dz = worldZ - camZ
    return CameraPoint(
        x = dx * rightX + dy * rightY + dz * rightZ,
        y = dx * camUpX + dy * camUpY + dz * camUpZ,
        z = dx * lookX + dy * lookY + dz * lookZ,
    )
}

/**
 * A screen-edge arrow toward the pad, or null when the pad already projects inside the view.
 * Behind the camera, the arrow sits on a side edge near the horizon.
 */
internal fun homeArrow(
    cam: CameraPoint,
    viewWidth: Float,
    viewHeight: Float,
    fovHRadians: Double,
    marginPx: Float = 36f,
): HomeArrow? {
    if (viewWidth <= marginPx * 2f || viewHeight <= marginPx * 2f) return null
    val focal = (viewWidth / 2f) / tan(fovHRadians / 2.0).toFloat()
    val rawX: Float
    val rawY: Float
    if (cam.z >= 0.2f) {
        rawX = viewWidth / 2f + cam.x / cam.z * focal
        rawY = viewHeight / 2f - cam.y / cam.z * focal
        if (rawX in marginPx..(viewWidth - marginPx) && rawY in marginPx..(viewHeight - marginPx)) {
            return null
        }
    } else if (cam.z >= 0f) {
        rawX = viewWidth / 2f + cam.x * focal
        rawY = viewHeight / 2f - cam.y * focal
        if (rawX in marginPx..(viewWidth - marginPx) && rawY in marginPx..(viewHeight - marginPx)) {
            return null
        }
    } else {
        val side = when {
            cam.x > 0.35f -> 1f
            cam.x < -0.35f -> -1f
            else -> -1f
        }
        rawX = viewWidth / 2f + side * viewWidth
        rawY = viewHeight / 2f
    }
    var dx = rawX - viewWidth / 2f
    var dy = rawY - viewHeight / 2f
    if (hypot(dx, dy) < 1f) {
        dx = 1f
        dy = 0f
    }
    val halfW = viewWidth / 2f - marginPx
    val halfH = viewHeight / 2f - marginPx
    val scale = min(halfW / abs(dx), halfH / abs(dy))
    return HomeArrow(
        x = viewWidth / 2f + dx * scale,
        y = viewHeight / 2f + dy * scale,
        dirX = dx,
        dirY = dy,
    )
}

/** Ground marks shrink as the aircraft climbs, so height is visible in the picture. */
internal fun shadowScale(heightMeters: Float): Float {
    val height = heightMeters.coerceAtLeast(0f)
    return (1f / (1f + height * 0.12f)).coerceIn(0.12f, 1f)
}

internal fun shadowLengthMeters(heightMeters: Float, baseMeters: Float): Float =
    baseMeters * shadowScale(heightMeters)

/** Near lines stay readable. Lines past the yard dissolve into the horizon haze. */
internal fun gridLineAlpha(distanceMeters: Float): Float {
    val near = 6f
    val far = 18f
    val t = ((distanceMeters - near) / (far - near)).coerceIn(0f, 1f)
    return 0.4f * (1f - t) * (1f - t)
}

internal fun yardGridSegments(): List<GroundSegment> {
    val segments = ArrayList<GroundSegment>()
    val minX = YardFenceBox.minX
    val maxX = YardFenceBox.maxX
    val minZ = YardFenceBox.minZ
    val maxZ = YardFenceBox.maxZ
    var x = minX
    while (x <= maxX + 0.001f) {
        var z = minZ
        while (z < maxZ - 0.001f) {
            val z2 = min(z + YARD_GRID_STEP, maxZ)
            segments += GroundSegment(x, z, x, z2)
            z += YARD_GRID_STEP
        }
        x += YARD_GRID_STEP
    }
    var zLine = minZ
    while (zLine <= maxZ + 0.001f) {
        var x0 = minX
        while (x0 < maxX - 0.001f) {
            val x1 = min(x0 + YARD_GRID_STEP, maxX)
            segments += GroundSegment(x0, zLine, x1, zLine)
            x0 += YARD_GRID_STEP
        }
        zLine += YARD_GRID_STEP
    }
    return segments
}

internal fun fencePosts(): List<Pair<Float, Float>> {
    val posts = ArrayList<Pair<Float, Float>>()
    fun along(x0: Float, z0: Float, x1: Float, z1: Float) {
        val span = hypot(x1 - x0, z1 - z0)
        val steps = max(1, (span / 3f).toInt())
        for (i in 0 until steps) {
            val t = i / steps.toFloat()
            posts += (x0 + (x1 - x0) * t) to (z0 + (z1 - z0) * t)
        }
    }
    val box = YardFenceBox
    along(box.minX, box.minZ, box.maxX, box.minZ)
    along(box.maxX, box.minZ, box.maxX, box.maxZ)
    along(box.maxX, box.maxZ, box.minX, box.maxZ)
    along(box.minX, box.maxZ, box.minX, box.minZ)
    return posts
}

internal fun fenceEdges(): List<GroundSegment> {
    val posts = fencePosts()
    if (posts.isEmpty()) return emptyList()
    return List(posts.size) { i ->
        val a = posts[i]
        val b = posts[(i + 1) % posts.size]
        GroundSegment(a.first, a.second, b.first, b.second)
    }
}

private fun DrawScope.drawCamera(state: AircraftState) {
    val width = size.width
    val height = size.height
    val fovH = CAMERA_FOV_H_RADIANS
    val horizon = horizonEnds(width, height, state.gimbalDeg, state.pitchDeg, state.rollDeg, fovH)
    val horizonY = horizon.centerY
    val roll = state.rollDeg * (PI.toFloat() / 180f)
    val banked = abs(roll) >= 0.01f

    if (!banked) {
        if (horizonY > 0f) {
            val skyBottom = min(horizonY, height).coerceAtLeast(1f)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(SkyTop, SkyHorizon),
                    startY = 0f,
                    endY = skyBottom,
                ),
                size = Size(width, skyBottom),
            )
        }
        if (horizonY < height) {
            val groundTop = max(horizonY, 0f)
            val groundHeight = (height - groundTop).coerceAtLeast(1f)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(GroundFar, GroundNear),
                    startY = groundTop,
                    endY = groundTop + groundHeight,
                ),
                topLeft = Offset(0f, groundTop),
                size = Size(width, groundHeight),
            )
        }
        val band = 28f
        val bandTop = (horizonY - band).coerceIn(0f, height)
        val bandBottom = (horizonY + band).coerceIn(0f, height)
        if (bandBottom > bandTop + 1f) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0x66F4F7FA), Color.Transparent),
                    startY = horizonY - band,
                    endY = horizonY + band,
                ),
                topLeft = Offset(0f, bandTop),
                size = Size(width, bandBottom - bandTop),
            )
        }
        if (horizonY in -2f..height + 2f) {
            drawLine(Color.White.copy(alpha = 0.35f), Offset(0f, horizonY), Offset(width, horizonY), strokeWidth = 2f)
        }
    } else {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(SkyTop, SkyHorizon),
                startY = 0f,
                endY = height,
            ),
            size = Size(width, height),
        )
        val span = hypot(width, height)
        val dirX = cos(roll)
        val dirY = -sin(roll)
        val groundX = sin(roll)
        val groundY = cos(roll)
        val cx = width / 2f
        val ax = cx - dirX * span * 2f
        val ay = horizonY - dirY * span * 2f
        val bx = cx + dirX * span * 2f
        val by = horizonY + dirY * span * 2f
        val ground = Path().apply {
            moveTo(ax, ay)
            lineTo(bx, by)
            lineTo(bx + groundX * span * 3f, by + groundY * span * 3f)
            lineTo(ax + groundX * span * 3f, ay + groundY * span * 3f)
            close()
        }
        drawPath(
            ground,
            brush = Brush.verticalGradient(
                colors = listOf(GroundFar, GroundNear),
                startY = 0f,
                endY = height,
            ),
        )
        drawLine(
            Color(0x66F4F7FA),
            Offset(ax, ay),
            Offset(bx, by),
            strokeWidth = 56f,
        )
        drawLine(
            Color.White.copy(alpha = 0.35f),
            Offset(0f, horizon.leftY),
            Offset(width, horizon.rightY),
            strokeWidth = 2f,
        )
    }

    fun project(x: Float, y: Float, z: Float): Offset? {
        val cam = cameraPoint(
            x,
            y,
            z,
            state.x,
            state.y,
            state.z,
            state.yawDeg,
            state.gimbalDeg,
            state.pitchDeg,
            state.rollDeg,
        ) ?: return null
        if (cam.z < 0.2f) return null
        val focal = (width / 2f) / tan(fovH / 2.0).toFloat()
        return Offset(width / 2f + cam.x / cam.z * focal, height / 2f - cam.y / cam.z * focal)
    }

    fun line(a: Offset?, b: Offset?, color: Color, stroke: Float) {
        if (a == null || b == null) return
        val margin = max(width, height)
        fun near(p: Offset) = p.x in -margin..width + margin && p.y in -margin..height + margin
        if (!near(a) && !near(b)) return
        val aa = Offset(a.x.coerceIn(-margin, width + margin), a.y.coerceIn(-margin, height + margin))
        val bb = Offset(b.x.coerceIn(-margin, width + margin), b.y.coerceIn(-margin, height + margin))
        drawLine(color, aa, bb, strokeWidth = stroke)
    }

    fun fillQuad(corners: List<Pair<Float, Float>>, y: Float, color: Color) {
        val pts = corners.map { project(it.first, y, it.second) }
        if (pts.any { it == null }) return
        val path = Path().apply {
            moveTo(pts[0]!!.x, pts[0]!!.y)
            for (i in 1 until pts.size) lineTo(pts[i]!!.x, pts[i]!!.y)
            close()
        }
        drawPath(path, color)
    }

    fun groundShadow(px: Float, pz: Float, baseLength: Float) {
        val scale = shadowScale(state.y)
        val len = shadowLengthMeters(state.y, baseLength)
        val w = 0.28f * scale
        val alpha = (0.16f + 0.2f * scale).coerceIn(0.08f, 0.36f)
        fillQuad(
            listOf(
                px - w to pz,
                px + len to pz - w * 0.25f,
                px + len * 0.9f to pz + len * 0.55f,
                px - w * 0.15f to pz + w,
            ),
            y = 0.012f,
            color = Color.Black.copy(alpha = alpha),
        )
    }

    for (segment in yardGridSegments()) {
        val midX = (segment.x0 + segment.x1) / 2f
        val midZ = (segment.z0 + segment.z1) / 2f
        val alpha = gridLineAlpha(hypot(midX - state.x, midZ - state.z))
        if (alpha <= 0.01f) continue
        line(
            project(segment.x0, 0.004f, segment.z0),
            project(segment.x1, 0.004f, segment.z1),
            GridRgb.copy(alpha = alpha),
            1.5f,
        )
    }

    fillQuad(YardPath, 0.01f, PathColor)

    for ((px, pz) in YardPoles) groundShadow(px, pz, POLE_SHADOW_METERS)
    for ((tx, tz) in YardTrees) groundShadow(tx, tz, TREE_SHADOW_METERS)

    fillQuad(
        listOf(-1.6f to -1.6f, 1.6f to -1.6f, 1.6f to 1.6f, -1.6f to 1.6f),
        y = 0.02f,
        color = Pad,
    )
    for (quad in PadHQuads) fillQuad(quad, 0.04f, Mark)

    val home = project(state.homeX, 0.03f, state.homeZ)
    val homeEdge = project(state.homeX + 1.35f, 0.03f, state.homeZ)
    if (home != null && homeEdge != null) {
        val radius = hypot(homeEdge.x - home.x, homeEdge.y - home.y)
        if (radius in 2f..480f) {
            drawCircle(Color.White.copy(alpha = 0.92f), radius = radius, center = home, style = Stroke(width = 2.5f))
        }
    }

    for (edge in fenceEdges()) {
        line(project(edge.x0, 0.42f, edge.z0), project(edge.x1, 0.42f, edge.z1), FenceColor, 3f)
        line(project(edge.x0, 0.9f, edge.z0), project(edge.x1, 0.9f, edge.z1), FenceColor, 3f)
    }
    for ((px, pz) in fencePosts()) {
        line(project(px, 0f, pz), project(px, 1.05f, pz), FenceColor, 4f)
    }

    for ((tx, tz) in YardTrees) {
        val base = project(tx, 0f, tz)
        val top = project(tx, 1.7f, tz)
        line(base, top, Trunk, 5f)
        if (base != null && top != null) {
            val trunkPx = hypot(top.x - base.x, top.y - base.y)
            if (trunkPx > 1.5f) {
                drawCircle(Canopy, radius = trunkPx * 1.2f, center = top)
            }
        }
    }

    for ((px, pz) in YardPoles) {
        line(project(px, 0f, pz), project(px, 3.2f, pz), Pole, 4f)
        val cap = project(px, 3.2f, pz)
        if (cap != null && cap.x in -20f..width + 20f && cap.y in -20f..height + 20f) {
            drawCircle(Pole, radius = 7f, center = cap)
        }
    }

    val homeCam = cameraPoint(
        state.homeX,
        0.02f,
        state.homeZ,
        state.x,
        state.y,
        state.z,
        state.yawDeg,
        state.gimbalDeg,
        state.pitchDeg,
        state.rollDeg,
    )
    if (homeCam != null) {
        val arrow = homeArrow(homeCam, width, height, fovH)
        if (arrow != null) drawHomeArrow(arrow)
    }

    drawLine(Color.White.copy(alpha = 0.9f), Offset(width / 2f - 14f, height / 2f), Offset(width / 2f + 14f, height / 2f), 2f)
    drawLine(Color.White.copy(alpha = 0.9f), Offset(width / 2f, height / 2f - 14f), Offset(width / 2f, height / 2f + 14f), 2f)
}

private fun DrawScope.drawHomeArrow(arrow: HomeArrow) {
    val len = hypot(arrow.dirX, arrow.dirY).coerceAtLeast(1f)
    val ux = arrow.dirX / len
    val uy = arrow.dirY / len
    val px = -uy
    val py = ux
    val baseX = arrow.x - ux * 22f
    val baseY = arrow.y - uy * 22f
    val path = Path().apply {
        moveTo(arrow.x, arrow.y)
        lineTo(baseX + px * 9f, baseY + py * 9f)
        lineTo(baseX - px * 9f, baseY - py * 9f)
        close()
    }
    drawPath(path, Color.White)
    drawPath(path, Ink.copy(alpha = 0.55f), style = Stroke(width = 2f))
}
