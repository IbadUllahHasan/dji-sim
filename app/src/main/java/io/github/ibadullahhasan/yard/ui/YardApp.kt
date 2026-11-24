package io.github.ibadullahhasan.yard.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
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

/** Same green the Live box uses. Connected is drawn in it. */
internal val LiveGreen = Color(0xFF128A45)
internal val NotConnectedRed = Color(0xFFE10600)

/** Grey cover over the picture while settings are open. */
internal val SidebarScrim = Color(0xB38E949B)

internal const val APP_VERSION = "1.1"

/** Landscape width, in dp, of a wide phone such as an S23 Ultra. */
internal const val WIDE_PHONE_WIDTH_DP = 800

/** The top readout used to sit under the status bar. It now sits in that space. */
internal val TopHudPadding = 4.dp

/** Joystick logic starts collapsed and opens in place. */
internal const val JOYSTICK_LOGIC_OPENS_EXPANDED = false

/** Half the minimap's world window. Farther than this, a mark sits on the edge. */
internal const val MINIMAP_HALF_METERS = 36f

internal val ScreenChangelog = listOf(
    "Settings were on the picture. They slide in from the right over a grey scrim, and Back is an arrow.",
    "Connect was in a bar. It sits at the top: Not connected in red, Connected in the Live green.",
    "Live, Slow, and Silent were choices. They are gone.",
    "Remote driving was a switch. It is gone.",
    "Joystick logic was open. It starts collapsed.",
    "The version was 1.0 and hidden. 1.1 is grey at the bottom and opens this list.",
    "The status and navigation bars were on screen. They are hidden, and the top readout sits higher.",
    "The phone could leave landscape. It stays landscape.",
    "The left readout had a wide gap on a wide phone. It sits further left.",
    "Cine, Normal, and Sport were written beside the home mark. That extra label is gone.",
    "Return home and Reset were in a row under the picture. They sit together under the right stick.",
    "The sticks had captions. Those captions are gone.",
    "A drag on the picture could move the view. Only the sticks and the remote move it.",
    "Poles and trees cast shadows, including shade that followed where you looked. The picture has no shadows.",
    "The white map arrow could leave the map. The aircraft and the pad stay inside, with a short arrow toward whichever is off the map.",
)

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
fun YardApp(model: YardViewModel, onConnect: () -> Unit, onDisconnect: () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFE7EEF4), surface = Panel)) {
        var lastFrame by remember { mutableStateOf(0L) }
        var confirmDisconnect by remember { mutableStateOf(false) }
        var showChangelog by remember { mutableStateOf(false) }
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
            FlightHud(model)
            SidebarLayer(open = model.sidebarOpen, onClose = model::closeSidebar) {
                SettingsSidebar(
                    model = model,
                    onConnect = onConnect,
                    onAskDisconnect = { confirmDisconnect = true },
                    onChangelog = { showChangelog = true },
                )
            }
        }
        if (confirmDisconnect) {
            DisconnectDialog(
                onDisconnect = {
                    confirmDisconnect = false
                    onDisconnect()
                },
                onCancel = { confirmDisconnect = false },
            )
        }
        if (showChangelog) {
            ChangelogDialog(onClose = { showChangelog = false })
        }
    }
}

@Composable
private fun FlightHud(model: YardViewModel) {
    val left = leftHudPadding(LocalConfiguration.current.screenWidthDp)
    val sticks = model.sticksOnScreen()
    Box(
        Modifier
            .fillMaxSize()
            .padding(top = TopHudPadding, bottom = 8.dp, end = 10.dp)
            .padding(start = left),
    ) {
        TopBar(model, Modifier.align(Alignment.TopCenter).fillMaxWidth())
        Telem(model, Modifier.align(Alignment.BottomStart))
        StickPad(
            remoteDriving = model.remoteDriving,
            horizontal = sticks.leftX,
            vertical = sticks.leftY,
            onChange = { x, y -> model.onTouch(model.touch.copy(leftX = x, leftY = y)) },
            onRelease = { model.onTouch(model.touch.copy(leftX = 0f, leftY = 0f)) },
            modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 72.dp),
        )
        Column(Modifier.align(Alignment.BottomEnd), horizontalAlignment = Alignment.End) {
            StickPad(
                remoteDriving = model.remoteDriving,
                horizontal = sticks.rightX,
                vertical = sticks.rightY,
                onChange = { x, y -> model.onTouch(model.touch.copy(rightX = x, rightY = y)) },
                onRelease = { model.onTouch(model.touch.copy(rightX = 0f, rightY = 0f)) },
                modifier = Modifier,
            )
            Row(
                Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val returning = model.returnHome
                Button(
                    onClick = { model.toggleReturnHome() },
                    enabled = !model.remoteDriving,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    elevation = flatElevation(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (returning) Color.White else Color(0xFF2A343C),
                        contentColor = if (returning) Ink else Color.White,
                        disabledContainerColor = if (returning) Color.White else Color(0xFF2A343C),
                        disabledContentColor = if (returning) Ink else Color.White,
                    ),
                ) {
                    Text(if (returning) "Stop return" else "Return home")
                }
                Button(
                    onClick = { model.reset() },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    elevation = flatElevation(),
                ) {
                    Text("Reset")
                }
            }
        }
    }
}

@Composable
private fun TopBar(model: YardViewModel, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        HomeMark()
        Spacer(Modifier.weight(1f))
        SpeedMode.entries.forEach { speed ->
            val selected = model.mode == speed
            TextButton(
                onClick = { model.selectMode(speed) },
                enabled = !model.remoteDriving,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                colors = ButtonDefaults.textButtonColors(
                    contentColor = if (selected) Color.White else Color.White.copy(alpha = 0.62f),
                    disabledContentColor = if (selected) Color.White else Color.White.copy(alpha = 0.62f),
                ),
            ) {
                Text(modeName(speed), fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
            }
        }
        MenuButton(onClick = model::openSidebar)
    }
}

@Composable
private fun HomeMark() {
    Canvas(Modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.16f)
            lineTo(w * 0.14f, h * 0.46f)
            lineTo(w * 0.28f, h * 0.46f)
            lineTo(w * 0.28f, h * 0.84f)
            lineTo(w * 0.44f, h * 0.84f)
            lineTo(w * 0.44f, h * 0.60f)
            lineTo(w * 0.56f, h * 0.60f)
            lineTo(w * 0.56f, h * 0.84f)
            lineTo(w * 0.72f, h * 0.84f)
            lineTo(w * 0.72f, h * 0.46f)
            lineTo(w * 0.86f, h * 0.46f)
            close()
        }
        drawPath(path, Color.White)
    }
}

@Composable
private fun MenuButton(onClick: () -> Unit) {
    Row(
        Modifier
            .padding(start = 4.dp)
            .size(width = 32.dp, height = 28.dp)
            .clickable(onClickLabel = "Settings", onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) {
            Box(
                Modifier
                    .padding(horizontal = 1.5.dp)
                    .size(3.5.dp)
                    .background(Color.White, CircleShape),
            )
        }
    }
}

@Composable
private fun Telem(model: YardViewModel, modifier: Modifier) {
    val craft = model.aircraft
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Minimap(craft)
        Column(Modifier.padding(start = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            TelemLine("${format1(craft.y)} m", "${format1(craft.vy)} m/s")
            TelemLine("${format1(distanceFromPad(craft))} m", "${format1(hypot(craft.vx, craft.vz))} m/s")
        }
    }
}

@Composable
private fun TelemLine(primary: String, secondary: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(primary, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
        Text(secondary, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Minimap(state: AircraftState) {
    Canvas(
        Modifier
            .size(64.dp)
            .clip(RoundedCornerShape(4.dp))
            .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
            .background(Color(0xFF7C9858)),
    ) {
        val layout = minimapLayout(
            aircraftX = state.x,
            aircraftZ = state.z,
            yawDeg = state.yawDeg,
            homeX = state.homeX,
            homeZ = state.homeZ,
            sizePx = size.minDimension,
            marginPx = 8.dp.toPx(),
        )
        drawMinimapMarks(layout)
    }
}

@Composable
private fun SidebarLayer(
    open: Boolean,
    onClose: () -> Unit,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(open) {
        if (open) shown = true
        progress.animateTo(if (open) 1f else 0f, tween(220))
        if (!open) shown = false
    }
    if (!shown) return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth * 0.86f
        val panel = if (wide < 320.dp) wide else 320.dp
        val scrim = remember { MutableInteractionSource() }
        val swallow = remember { MutableInteractionSource() }
        Box(
            Modifier
                .fillMaxSize()
                .background(SidebarScrim.copy(alpha = SidebarScrim.alpha * progress.value))
                .clickable(interactionSource = scrim, indication = null, onClick = onClose),
        )
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(panel)
                .offset(x = panel * (1f - progress.value))
                .background(Color(0xF7161618))
                .clickable(interactionSource = swallow, indication = null, onClick = {}),
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsSidebar(
    model: YardViewModel,
    onConnect: () -> Unit,
    onAskDisconnect: () -> Unit,
    onChangelog: () -> Unit,
) {
    var joystickOpen by remember { mutableStateOf(JOYSTICK_LOGIC_OPENS_EXPANDED) }
    LaunchedEffect(model.sidebarOpen) {
        if (!model.sidebarOpen) joystickOpen = false
    }
    val connected = model.phase is LinkPhase.Connected
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackArrow(onClick = model::closeSidebar)
            Text(
                "Settings",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        Button(
            onClick = {
                if (connectPressAsksBeforeDisconnect(model.phase)) onAskDisconnect() else onConnect()
            },
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            elevation = flatElevation(),
            colors = ButtonDefaults.buttonColors(
                containerColor = connectColor(model.phase),
                contentColor = Color.White,
            ),
        ) {
            Text(connectLabel(model.phase))
        }
        if (!connected) {
            Text(
                CableHint,
                color = Color.White,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                statusWord(model.phase, model.pace),
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp)
                    .clickable { joystickOpen = !joystickOpen }
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Joystick logic", color = Color.White, fontWeight = FontWeight.SemiBold)
                Chevron(open = joystickOpen)
            }
            if (joystickOpen) {
                Text(
                    "These change how the remote sticks are read. Backwards reverses that direction. A swap trades which stick, or which way, does the job.",
                    color = Muted,
                    style = MaterialTheme.typography.bodySmall,
                )
                val map = model.axisMap
                Toggle("Left stick sideways is backwards", map.invertLeftX) { model.updateMap(map.copy(invertLeftX = it)) }
                Toggle("Left stick up and down is backwards", map.invertLeftY) { model.updateMap(map.copy(invertLeftY = it)) }
                Toggle("Right stick sideways is backwards", map.invertRightX) { model.updateMap(map.copy(invertRightX = it)) }
                Toggle("Right stick forward and back is backwards", map.invertRightY) { model.updateMap(map.copy(invertRightY = it)) }
                Toggle("Wheel is backwards", map.invertWheel) { model.updateMap(map.copy(invertWheel = it)) }
                Toggle("Swap sideways and forward on the left stick", map.swapLeftAxes) { model.updateMap(map.copy(swapLeftAxes = it)) }
                Toggle("Swap sideways and forward on the right stick", map.swapRightAxes) { model.updateMap(map.copy(swapRightAxes = it)) }
                Toggle("Swap the two sticks", map.swapSticks) { model.updateMap(map.copy(swapSticks = it)) }
            }
        }
        Text(
            APP_VERSION,
            color = Muted,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .clickable(onClickLabel = "What changed", onClick = onChangelog)
                .padding(vertical = 10.dp),
        )
    }
}

@Composable
private fun BackArrow(onClick: () -> Unit) {
    Canvas(
        Modifier
            .size(40.dp)
            .clickable(onClickLabel = "Back", onClick = onClick),
    ) {
        val path = Path().apply {
            moveTo(size.width * 0.62f, size.height * 0.28f)
            lineTo(size.width * 0.34f, size.height * 0.50f)
            lineTo(size.width * 0.62f, size.height * 0.72f)
        }
        drawPath(
            path,
            Color.White,
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round),
        )
    }
}

@Composable
private fun Chevron(open: Boolean) {
    Canvas(Modifier.size(14.dp)) {
        val path = Path().apply {
            if (open) {
                moveTo(size.width * 0.2f, size.height * 0.4f)
                lineTo(size.width * 0.5f, size.height * 0.68f)
                lineTo(size.width * 0.8f, size.height * 0.4f)
            } else {
                moveTo(size.width * 0.38f, size.height * 0.22f)
                lineTo(size.width * 0.66f, size.height * 0.5f)
                lineTo(size.width * 0.38f, size.height * 0.78f)
            }
        }
        drawPath(
            path,
            Muted,
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round),
        )
    }
}

@Composable
private fun DisconnectDialog(onDisconnect: () -> Unit, onCancel: () -> Unit) {
    Dialog(onDismissRequest = onCancel) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF1C242B),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Disconnect the controller?", color = Color.White, fontWeight = FontWeight.SemiBold)
                Text("The on-screen sticks will fly until you connect again.", color = Muted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onCancel) { Text("Cancel") }
                    Button(
                        onClick = onDisconnect,
                        elevation = flatElevation(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NotConnectedRed,
                            contentColor = Color.White,
                        ),
                    ) {
                        Text("Disconnect")
                    }
                }
            }
        }
    }
}

@Composable
private fun ChangelogDialog(onClose: () -> Unit) {
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.8f).dp
    Dialog(onDismissRequest = onClose) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF1C242B),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
        ) {
            Column(
                Modifier
                    .widthIn(max = 440.dp)
                    .heightIn(max = maxHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            ) {
                Text("What changed", color = Color.White, fontWeight = FontWeight.SemiBold)
                Text(APP_VERSION, color = Muted, modifier = Modifier.padding(top = 2.dp))
                ScreenChangelog.forEach { line ->
                    Text(line, color = Color.White, modifier = Modifier.padding(top = 8.dp))
                }
                Button(
                    onClick = onClose,
                    elevation = flatElevation(),
                    modifier = Modifier.padding(top = 12.dp),
                ) {
                    Text("Close")
                }
            }
        }
    }
}

@Composable
private fun flatElevation() = ButtonDefaults.buttonElevation(
    defaultElevation = 0.dp,
    pressedElevation = 0.dp,
    focusedElevation = 0.dp,
    hoveredElevation = 0.dp,
    disabledElevation = 0.dp,
)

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

internal fun connectLabel(phase: LinkPhase): String =
    if (phase is LinkPhase.Connected) "Connected" else "Not connected"

internal fun connectColor(phase: LinkPhase): Color =
    if (phase is LinkPhase.Connected) LiveGreen else NotConnectedRed

/** A live link asks before it drops. Anything else connects immediately. */
internal fun connectPressAsksBeforeDisconnect(phase: LinkPhase): Boolean = phase is LinkPhase.Connected

/** Less left inset on a wide landscape phone, so the picture keeps the margin. */
internal fun leftHudPadding(screenWidthDp: Int): Dp =
    if (screenWidthDp >= WIDE_PHONE_WIDTH_DP) 2.dp else 12.dp

internal data class MapGlyph(
    val x: Float,
    val y: Float,
    val offMap: Boolean,
    val outX: Float,
    val outY: Float,
)

internal data class MinimapLayout(
    val aircraft: MapGlyph,
    val pad: MapGlyph,
    val yawDeg: Float,
)

/**
 * North-up mark. The window is a fixed size around [centerX]/[centerZ].
 * A mark past the window sits on the inner edge, and [MapGlyph.outX]/[MapGlyph.outY]
 * point toward where it really is.
 */
internal fun minimapPoint(
    worldX: Float,
    worldZ: Float,
    centerX: Float,
    centerZ: Float,
    sizePx: Float,
    marginPx: Float,
    halfMeters: Float = MINIMAP_HALF_METERS,
): MapGlyph {
    val half = (sizePx / 2f - marginPx).coerceAtLeast(1f)
    val span = halfMeters.coerceAtLeast(1f)
    val scale = half / span
    val rawX = sizePx / 2f + (worldX - centerX) * scale
    val rawY = sizePx / 2f - (worldZ - centerZ) * scale
    val minC = marginPx
    val maxC = sizePx - marginPx
    val vx = rawX - sizePx / 2f
    val vy = rawY - sizePx / 2f
    val len = hypot(vx, vy)
    return MapGlyph(
        x = rawX.coerceIn(minC, maxC),
        y = rawY.coerceIn(minC, maxC),
        offMap = rawX < minC || rawX > maxC || rawY < minC || rawY > maxC,
        outX = if (len < 1f) 0f else vx / len,
        outY = if (len < 1f) 0f else vy / len,
    )
}

/** The window stays on the midpoint, so a long flight pins both marks to opposite edges. */
internal fun minimapLayout(
    aircraftX: Float,
    aircraftZ: Float,
    yawDeg: Float,
    homeX: Float,
    homeZ: Float,
    sizePx: Float,
    marginPx: Float,
    halfMeters: Float = MINIMAP_HALF_METERS,
): MinimapLayout {
    val centerX = (aircraftX + homeX) / 2f
    val centerZ = (aircraftZ + homeZ) / 2f
    return MinimapLayout(
        aircraft = minimapPoint(aircraftX, aircraftZ, centerX, centerZ, sizePx, marginPx, halfMeters),
        pad = minimapPoint(homeX, homeZ, centerX, centerZ, sizePx, marginPx, halfMeters),
        yawDeg = yawDeg,
    )
}

@Composable
private fun StickPad(
    remoteDriving: Boolean,
    horizontal: Float,
    vertical: Float,
    onChange: (Float, Float) -> Unit,
    onRelease: () -> Unit,
    modifier: Modifier,
) {
    val enabled = !remoteDriving
    Box(
        modifier
            .alpha(stickPadAlpha(remoteDriving))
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
 * Where the horizon crosses the screen. The line stays level.
 * Only the gimbal wheel moves it. Airframe pitch and roll do not.
 */
internal data class HorizonEnds(val centerY: Float, val leftY: Float, val rightY: Float)

internal fun horizonEnds(
    width: Float,
    height: Float,
    gimbalDeg: Float,
    fovHRadians: Double,
): HorizonEnds {
    val fovV = 2.0 * atan(tan(fovHRadians / 2.0) * (height / width).toDouble())
    val above = Math.toRadians((-gimbalDeg).toDouble())
    val offset = (tan(above) / tan(fovV / 2.0)).toFloat() * (height / 2f)
    val centerY = height / 2f - offset
    return HorizonEnds(centerY = centerY, leftY = centerY, rightY = centerY)
}

/**
 * Yaw and gimbal only, same basis the camera has always used.
 * Positive [CameraPoint.z] is in front of the lens. This does not drop points behind the camera.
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
): CameraPoint? {
    val yaw = yawDeg * (PI.toFloat() / 180f)
    val pitch = gimbalDeg * (PI.toFloat() / 180f)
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
    val rightX = rx / rlen
    val rightY = ry / rlen
    val rightZ = rz / rlen
    val camUpX = rightY * lookZ - rightZ * lookY
    val camUpY = rightZ * lookX - rightX * lookZ
    val camUpZ = rightX * lookY - rightY * lookX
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

private fun DrawScope.drawMinimapMarks(layout: MinimapLayout) {
    clipRect {
        drawPadMark(layout.pad)
        if (layout.pad.offMap) drawEdgeArrow(layout.pad)
        if (layout.aircraft.offMap) drawEdgeArrow(layout.aircraft)
        drawAircraftMark(layout.aircraft, layout.yawDeg)
    }
}

private fun DrawScope.drawPadMark(glyph: MapGlyph) {
    drawCircle(Pad, radius = 3.5f, center = Offset(glyph.x, glyph.y))
    drawCircle(Mark, radius = 3.5f, center = Offset(glyph.x, glyph.y), style = Stroke(width = 1.2f))
}

/** Short white arrow on the edge, pointing toward a mark that is really off the map. */
private fun DrawScope.drawEdgeArrow(glyph: MapGlyph) {
    if (hypot(glyph.outX, glyph.outY) < 0.2f) return
    val length = 8f
    val tipX = (glyph.x + glyph.outX * length).coerceIn(1.5f, size.width - 1.5f)
    val tipY = (glyph.y + glyph.outY * length).coerceIn(1.5f, size.height - 1.5f)
    val ux = glyph.outX
    val uy = glyph.outY
    val px = -uy
    val py = ux
    val path = Path().apply {
        moveTo(tipX, tipY)
        lineTo(tipX - ux * 7f + px * 3.2f, tipY - uy * 7f + py * 3.2f)
        lineTo(tipX - ux * 7f - px * 3.2f, tipY - uy * 7f - py * 3.2f)
        close()
    }
    drawPath(path, Color.White)
}

private fun DrawScope.drawAircraftMark(glyph: MapGlyph, yawDeg: Float) {
    rotate(degrees = yawDeg, pivot = Offset(glyph.x, glyph.y)) {
        val path = Path().apply {
            moveTo(glyph.x, glyph.y - 7f)
            lineTo(glyph.x + 4.5f, glyph.y + 6f)
            lineTo(glyph.x - 4.5f, glyph.y + 6f)
            close()
        }
        drawPath(path, Color.White)
    }
}

private fun DrawScope.drawCamera(state: AircraftState) {
    val width = size.width
    val height = size.height
    val fovH = CAMERA_FOV_H_RADIANS
    val horizonY = horizonEnds(width, height, state.gimbalDeg, fovH).centerY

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
