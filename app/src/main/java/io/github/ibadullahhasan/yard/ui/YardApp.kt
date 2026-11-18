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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.github.ibadullahhasan.yard.input.AxisMap
import io.github.ibadullahhasan.yard.input.Pace
import io.github.ibadullahhasan.yard.sim.AircraftState
import io.github.ibadullahhasan.yard.sim.SpeedMode
import io.github.ibadullahhasan.yard.usb.LinkPhase
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan
import kotlinx.coroutines.isActive

private val Sky = Color(0xFF87B4D6)
private val Ground = Color(0xFFB7C38A)
private val Ink = Color(0xFF172026)
private val Panel = Color(0xCC101418)
private val Pole = Color(0xFFF2C14E)
private val Pad = Color(0xFFF4F1EA)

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
        Box(Modifier.fillMaxSize().background(Sky)) {
            Canvas(Modifier.fillMaxSize()) {
                drawCamera(model.aircraft)
            }
            Column(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(12.dp),
            ) {
                LinkBar(model, onConnect)
                Text(
                    text = "Height ${format1(model.aircraft.y)} m    Speed ${format1(hypot(model.aircraft.vx, model.aircraft.vz))} m/s",
                    color = Ink,
                    modifier = Modifier.padding(top = 8.dp),
                )
                val sticks = model.sticksOnScreen()
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    StickPad(
                        enabled = !model.remoteDriving,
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
                        enabled = !model.remoteDriving,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinkBar(model: YardViewModel, onConnect: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Panel, RoundedCornerShape(12.dp))
            .padding(12.dp),
    ) {
        Text(
            "Bottom USB-C, data cable, phone as host. Leave the clamp cable unplugged.",
            color = Color.White,
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            linkWords(model.phase, model.pace),
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 8.dp),
        )
        FlowRow(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(onClick = onConnect) { Text("Connect") }
            TextButton(onClick = { model.showAxes = true }) { Text("Fix sticks") }
        }
    }
}

private fun linkWords(phase: LinkPhase, pace: Pace): String = when (phase) {
    LinkPhase.NoDevice -> "No controller. Plug in the bottom port, then tap Connect."
    LinkPhase.NeedsPermission -> "Allow USB access, then the sticks can be read."
    LinkPhase.Probing -> "Looking for the sticks."
    LinkPhase.Waiting -> "Waiting for the first stick message."
    LinkPhase.Connected -> when (pace) {
        Pace.LIVE -> "Live"
        Pace.SLOW -> "Slow"
        Pace.SILENT -> "Silent. On-screen sticks are flying."
    }
    is LinkPhase.Failed -> phase.message
}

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
                Text(
                    when (speed) {
                        SpeedMode.CINE -> "Cine"
                        SpeedMode.NORMAL -> "Normal"
                        SpeedMode.SPORT -> "Sport"
                    },
                )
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
    enabled: Boolean,
    label: String,
    horizontal: Float,
    vertical: Float,
    onChange: (Float, Float) -> Unit,
    onRelease: () -> Unit,
    modifier: Modifier,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = Ink)
        Box(
            Modifier
                .padding(top = 4.dp)
                .size(128.dp)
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
                val travel = min(size.width, size.height) / 2f - 20.dp.toPx()
                val knob = Offset(cx + horizontal * travel, cy - vertical * travel)
                drawLine(Color.White.copy(alpha = 0.7f), Offset(cx, cy), knob, strokeWidth = 4f)
                drawCircle(Color.White, radius = 18.dp.toPx(), center = knob)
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

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCamera(state: AircraftState) {
    val width = size.width
    val height = size.height
    val fovH = 83.0 * PI / 180.0
    val fovV = 2.0 * atan(tan(fovH / 2.0) * (height / width).toDouble())
    val above = Math.toRadians((-state.gimbalDeg).toDouble())
    val offset = (tan(above) / tan(fovV / 2.0)).toFloat() * (height / 2f)
    val horizon = height / 2f - offset
    drawRect(Sky)
    val groundTop = horizon.coerceIn(0f, height)
    drawRect(Ground, topLeft = Offset(0f, groundTop), size = Size(width, (height - groundTop).coerceAtLeast(0f)))
    drawLine(Color.White.copy(alpha = 0.85f), Offset(0f, horizon), Offset(width, horizon), strokeWidth = 2f)

    fun project(x: Float, y: Float, z: Float): Offset? {
        val yaw = state.yawDeg * (PI.toFloat() / 180f)
        val pitch = state.gimbalDeg * (PI.toFloat() / 180f)
        val lookX = sin(yaw) * cos(pitch)
        val lookY = sin(pitch)
        val lookZ = cos(yaw) * cos(pitch)
        var upX = 0f
        var upY = 1f
        var upZ = 0f
        if (kotlin.math.abs(lookY) > 0.95f) {
            upX = sin(yaw)
            upY = 0f
            upZ = cos(yaw)
        }
        val rx = lookY * upZ - lookZ * upY
        val ry = lookZ * upX - lookX * upZ
        val rz = lookX * upY - lookY * upX
        val rlen = hypot(rx, hypot(ry, rz))
        if (rlen < 1e-4f) return null
        val rightX = rx / rlen
        val rightY = ry / rlen
        val rightZ = rz / rlen
        val camUpX = rightY * lookZ - rightZ * lookY
        val camUpY = rightZ * lookX - rightX * lookZ
        val camUpZ = rightX * lookY - rightY * lookX
        val dx = x - state.x
        val dy = y - state.y
        val dz = z - state.z
        val cx = dx * rightX + dy * rightY + dz * rightZ
        val cy = dx * camUpX + dy * camUpY + dz * camUpZ
        val cz = dx * lookX + dy * lookY + dz * lookZ
        if (cz < 0.2f) return null
        val focal = (width / 2f) / tan(fovH / 2.0).toFloat()
        return Offset(width / 2f + cx / cz * focal, height / 2f - cy / cz * focal)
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

    val grid = Color(0xFF1E2A22).copy(alpha = 0.35f)
    var x = -40
    while (x <= 40) {
        var z = -40
        while (z < 40) {
            line(project(x.toFloat(), 0f, z.toFloat()), project(x.toFloat(), 0f, (z + 5).toFloat()), grid, 1.5f)
            line(project(z.toFloat(), 0f, x.toFloat()), project((z + 5).toFloat(), 0f, x.toFloat()), grid, 1.5f)
            z += 5
        }
        x += 5
    }

    val pad = listOf(
        Offset(-1.6f, -1.6f),
        Offset(1.6f, -1.6f),
        Offset(1.6f, 1.6f),
        Offset(-1.6f, 1.6f),
    ).map { project(it.x, 0.02f, it.y) }
    if (pad.all { it != null }) {
        val path = Path().apply {
            moveTo(pad[0]!!.x, pad[0]!!.y)
            lineTo(pad[1]!!.x, pad[1]!!.y)
            lineTo(pad[2]!!.x, pad[2]!!.y)
            lineTo(pad[3]!!.x, pad[3]!!.y)
            close()
        }
        drawPath(path, Pad)
    }

    val poles = listOf(0f to 10f, 7f to 18f, -7f to 18f, 0f to 28f)
    for ((px, pz) in poles) {
        line(project(px, 0f, pz), project(px, 3.2f, pz), Pole, 4f)
        val cap = project(px, 3.2f, pz)
        if (cap != null && cap.x in -20f..width + 20f && cap.y in -20f..height + 20f) {
            drawCircle(Pole, radius = 7f, center = cap)
        }
    }

    drawLine(Color.White.copy(alpha = 0.9f), Offset(width / 2f - 14f, height / 2f), Offset(width / 2f + 14f, height / 2f), 2f)
    drawLine(Color.White.copy(alpha = 0.9f), Offset(width / 2f, height / 2f - 14f), Offset(width / 2f, height / 2f + 14f), 2f)
}
