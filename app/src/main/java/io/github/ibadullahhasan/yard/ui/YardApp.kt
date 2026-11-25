package io.github.ibadullahhasan.yard.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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

/** Same green the Live box uses. Connected is drawn in it. */
internal val LiveGreen = Color(0xFF128A45)
internal val NotConnectedRed = Color(0xFFE10600)

/** Grey cover over the picture while settings are open. */
internal val SidebarScrim = Color(0xB38E949B)

internal const val APP_VERSION = "1.2"

/** Landscape width, in dp, of a wide phone such as an S23 Ultra. */
internal const val WIDE_PHONE_WIDTH_DP = 800

/** The top readout sits in the space the status bar used to take. */
internal val TopHudPadding = 4.dp

/** Joystick logic starts collapsed and opens in place. */
internal const val JOYSTICK_LOGIC_OPENS_EXPANDED = false

/** Half the minimap's world window. Farther than this, a mark sits on the edge. */
internal const val MINIMAP_HALF_METERS = 36f

internal val ScreenChangelog = listOf(
    "Settings slide in from the right over a grey scrim.",
    "Connect is Not connected in red, and Connected in the Live green. A live link asks before it drops.",
    "The version is 1.1. It sits at the bottom of settings and opens this list.",
    "The status and navigation bars are hidden, and the top readout sits higher.",
    "The phone stays landscape.",
    "The left readout sits further left on a wide phone.",
    "Joystick logic starts collapsed.",
    "The aircraft and the pad stay inside the map, with a short arrow toward whichever is off it.",
    "The function button opens and closes settings. One aircraft power press resets.",
    "Joystick logic had no arrow; it now has a dropdown arrow.",
)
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
        val world = builtWorld(model.map)
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            Canvas(Modifier.fillMaxSize()) {
                drawFlightPicture(model.aircraft, world)
                val craft = model.aircraft
                val homeCam = cameraPoint(
                    craft.homeX,
                    0.02f,
                    craft.homeZ,
                    craft.x,
                    craft.y,
                    craft.z,
                    craft.yawDeg,
                    craft.gimbalDeg,
                )
                if (homeCam != null) {
                    val arrow = homeArrow(homeCam, size.width, size.height, CAMERA_FOV_H_RADIANS)
                    if (arrow != null) drawHomeArrow(arrow)
                }
            }
            if (!model.sidebarOpen) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                var last = down.position
                                drag(down.id) { change ->
                                    val dx = change.position.x - last.x
                                    val dy = change.position.y - last.y
                                    last = change.position
                                    model.dragLook(dx * 0.28f, dy * 0.14f)
                                    if (change.positionChange() != Offset.Zero) change.consume()
                                }
                            }
                        },
                )
            }
            FlightHud(
                model = model,
                world = world,
                onConnect = onConnect,
                onAskDisconnect = { confirmDisconnect = true },
                onChangelog = { showChangelog = true },
            )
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

private val HudShadow = Shadow(color = Color(0xA6000000), offset = Offset(0f, 1f), blurRadius = 2f)
private val HudText = TextStyle(shadow = HudShadow)

@Composable
private fun FlightHud(
    model: YardViewModel,
    world: BuiltWorld,
    onConnect: () -> Unit,
    onAskDisconnect: () -> Unit,
    onChangelog: () -> Unit,
) {
    val craft = model.aircraft
    val sticks = model.sticksOnScreen()
    val left = leftHudPadding(LocalConfiguration.current.screenWidthDp)
    Box(
        Modifier
            .fillMaxSize()
            .padding(top = TopHudPadding, bottom = 8.dp, end = 10.dp)
            .padding(start = left),
    ) {
        Row(
            Modifier.fillMaxWidth().align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HomeIcon()
            Text(
                modeName(model.mode),
                color = modeLabelColor(model.remoteDriving),
                fontWeight = FontWeight.Bold,
                style = HudText,
                modifier = Modifier.padding(start = 8.dp),
            )
            Text(
                statusWord(model.phase, model.pace),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .widthIn(max = 240.dp)
                    .background(statusPillColor(model.phase, model.pace), RoundedCornerShape(4.dp))
                    .clickable { model.toggleSidebar() }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
            Row(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SpeedMode.entries.forEach { speed ->
                    val selected = model.mode == speed
                    Text(
                        modeName(speed),
                        color = if (selected) Color.White else Color.White.copy(alpha = 0.62f),
                        fontWeight = FontWeight.SemiBold,
                        style = HudText,
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .clickable(enabled = !model.remoteDriving) { model.selectMode(speed) },
                    )
                }
                Text(
                    "RC",
                    color = if (model.remoteDriving) Color(0xFFFF5B5B) else Color.White.copy(alpha = 0.35f),
                    fontWeight = FontWeight.ExtraBold,
                    style = HudText,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
                MoreButton(onClick = { model.toggleSidebar() })
            }
        }
        ReturnHomeButton(
            returning = model.returnHome,
            enabled = !model.remoteDriving,
            onClick = { model.toggleReturnHome() },
            modifier = Modifier.align(Alignment.TopStart).padding(top = 40.dp),
        )
        StickPad(
            remoteDriving = model.remoteDriving,
            label = "Left  up/down and turn",
            horizontal = sticks.leftX,
            vertical = sticks.leftY,
            onChange = { x, y -> model.onTouch(model.touch.copy(leftX = x, leftY = y)) },
            onRelease = { model.onTouch(model.touch.copy(leftX = 0f, leftY = 0f)) },
            modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 78.dp),
        )
        StickPad(
            remoteDriving = model.remoteDriving,
            label = "Right  move",
            horizontal = sticks.rightX,
            vertical = sticks.rightY,
            onChange = { x, y -> model.onTouch(model.touch.copy(rightX = x, rightY = y)) },
            onRelease = { model.onTouch(model.touch.copy(rightX = 0f, rightY = 0f)) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 78.dp),
        )
        Telemetry(craft, world, Modifier.align(Alignment.BottomStart))
        Text(
            "Reset",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = HudText,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .clickable { model.reset() }
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
        if (model.sidebarOpen) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(SidebarScrim)
                    .clickable { model.closeSidebar() },
            )
            SettingsSidebar(
                model,
                world,
                onConnect,
                onAskDisconnect,
                onChangelog,
                onClose = model::closeSidebar,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
    }
}

@Composable
private fun HomeIcon() {
    Canvas(Modifier.size(18.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.5f, size.height * 0.16f)
            lineTo(size.width * 0.12f, size.height * 0.46f)
            lineTo(size.width * 0.24f, size.height * 0.46f)
            lineTo(size.width * 0.24f, size.height * 0.86f)
            lineTo(size.width * 0.42f, size.height * 0.86f)
            lineTo(size.width * 0.42f, size.height * 0.62f)
            lineTo(size.width * 0.58f, size.height * 0.62f)
            lineTo(size.width * 0.58f, size.height * 0.86f)
            lineTo(size.width * 0.76f, size.height * 0.86f)
            lineTo(size.width * 0.76f, size.height * 0.46f)
            lineTo(size.width * 0.88f, size.height * 0.46f)
            close()
        }
        drawPath(path, Color.White)
    }
}

@Composable
private fun MoreButton(onClick: () -> Unit) {
    Row(
        Modifier
            .background(Color.Black.copy(alpha = 0.28f), RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) {
            Box(Modifier.size(3.dp).background(Color.White, CircleShape))
        }
    }
}

@Composable
private fun ReturnHomeButton(
    returning: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    Row(
        modifier.clickable(enabled = enabled, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(28.dp)
                .background(if (returning) Color.White else Color.Black.copy(alpha = 0.2f), CircleShape)
                .border(1.5.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(14.dp)) {
                val ink = if (returning) Ink else Color.White
                drawLine(ink, Offset(size.width / 2f, size.height * 0.82f), Offset(size.width / 2f, size.height * 0.22f), 2f)
                drawLine(ink, Offset(size.width * 0.22f, size.height * 0.48f), Offset(size.width / 2f, size.height * 0.18f), 2f)
                drawLine(ink, Offset(size.width * 0.78f, size.height * 0.48f), Offset(size.width / 2f, size.height * 0.18f), 2f)
            }
        }
        Text(
            if (returning) "Stop return" else "Return home",
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            style = HudText,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

@Composable
private fun Telemetry(craft: io.github.ibadullahhasan.yard.sim.AircraftState, world: BuiltWorld, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Canvas(
            Modifier
                .size(54.dp)
                .background(world.chartFill, RoundedCornerShape(4.dp)),
        ) {
            drawMiniMap(craft, world)
        }
        Column(Modifier.padding(start = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HeightIcon()
                Text(
                    "${format1(craft.y)} m",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = HudText,
                    modifier = Modifier.padding(start = 6.dp),
                )
                Text(
                    "${format1(craft.vy)} m/s",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = HudText,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                DistanceIcon()
                Text(
                    "${format1(distanceFromPad(craft))} m",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = HudText,
                    modifier = Modifier.padding(start = 6.dp),
                )
                Text(
                    "${format1(hypot(craft.vx, craft.vz))} m/s",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = HudText,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun HeightIcon() {
    Canvas(Modifier.size(16.dp)) {
        val w = size.width
        val h = size.height
        drawLine(Color.White, Offset(w * 0.12f, h * 0.22f), Offset(w * 0.88f, h * 0.22f), 1.7f)
        drawLine(Color.White, Offset(w * 0.12f, h * 0.78f), Offset(w * 0.88f, h * 0.78f), 1.7f)
        drawLine(Color.White, Offset(w * 0.5f, h * 0.68f), Offset(w * 0.5f, h * 0.30f), 1.7f)
        drawLine(Color.White, Offset(w * 0.30f, h * 0.46f), Offset(w * 0.5f, h * 0.26f), 1.7f)
        drawLine(Color.White, Offset(w * 0.70f, h * 0.46f), Offset(w * 0.5f, h * 0.26f), 1.7f)
    }
}

@Composable
private fun DistanceIcon() {
    Canvas(Modifier.size(16.dp)) {
        val w = size.width
        val h = size.height
        drawLine(Color.White, Offset(w * 0.18f, h * 0.16f), Offset(w * 0.18f, h * 0.84f), 1.7f)
        drawLine(Color.White, Offset(w * 0.82f, h * 0.16f), Offset(w * 0.82f, h * 0.84f), 1.7f)
        drawLine(Color.White, Offset(w * 0.28f, h * 0.5f), Offset(w * 0.70f, h * 0.5f), 1.7f)
        drawLine(Color.White, Offset(w * 0.54f, h * 0.32f), Offset(w * 0.74f, h * 0.5f), 1.7f)
        drawLine(Color.White, Offset(w * 0.54f, h * 0.68f), Offset(w * 0.74f, h * 0.5f), 1.7f)
    }
}

/** The long cable paragraph stays up until the link is actually connected. */
internal fun cableHintVisible(phase: LinkPhase): Boolean = phase !is LinkPhase.Connected

/**
 * Live and Slow stay one word. Silence says the on-screen sticks are flying.
 * Anything else is the reason the link is not up yet.
 */
internal fun statusWord(phase: LinkPhase, pace: Pace): String = when (phase) {
    LinkPhase.Connected -> when (pace) {
        Pace.LIVE -> "Live"
        Pace.SLOW -> "Slow"
        Pace.SILENT -> "Silent. On-screen sticks are flying."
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

internal data class MapOrigin(val x: Float, val y: Float)

/** The square window sits in the middle when the minimap canvas is not square. */
internal fun minimapOrigin(width: Float, height: Float): MapOrigin {
    val side = min(width, height)
    return MapOrigin((width - side) / 2f, (height - side) / 2f)
}

/**
 * A short arrow on the minimap edge. The tip points along [outX]/[outY],
 * toward where a clamped mark really is, and every vertex stays inside the canvas.
 */
internal data class MapEdgeArrow(
    val tipX: Float,
    val tipY: Float,
    val leftX: Float,
    val leftY: Float,
    val rightX: Float,
    val rightY: Float,
) {
    fun inside(width: Float, height: Float): Boolean =
        listOf(tipX to tipY, leftX to leftY, rightX to rightY).all { (px, py) ->
            px >= -0.01f && py >= -0.01f && px <= width + 0.01f && py <= height + 0.01f
        }
}

internal fun mapEdgeArrow(
    x: Float,
    y: Float,
    outX: Float,
    outY: Float,
    width: Float,
    height: Float,
    length: Float = 6.5f,
    wing: Float = 2.5f,
    inset: Float = 1.5f,
): MapEdgeArrow {
    val span = hypot(outX, outY).coerceAtLeast(1e-4f)
    val ux = outX / span
    val uy = outY / span
    val room = outwardRoom(x, y, ux, uy, width, height, inset).coerceAtLeast(0f)
    val reach = min(length, room)
    val tipX = x + ux * reach
    val tipY = y + uy * reach
    val px = -uy
    val py = ux
    var usedWing = wing
    repeat(8) {
        val tailX = tipX - ux * reach
        val tailY = tipY - uy * reach
        val leftX = tailX + px * usedWing
        val leftY = tailY + py * usedWing
        val rightX = tailX - px * usedWing
        val rightY = tailY - py * usedWing
        val arrow = MapEdgeArrow(tipX, tipY, leftX, leftY, rightX, rightY)
        if (arrow.inside(width, height)) return arrow
        usedWing *= 0.6f
    }
    return MapEdgeArrow(tipX, tipY, tipX, tipY, tipX, tipY)
}

private fun outwardRoom(
    x: Float,
    y: Float,
    ux: Float,
    uy: Float,
    width: Float,
    height: Float,
    inset: Float,
): Float {
    val roomX = when {
        ux > 1e-4f -> (width - inset - x) / ux
        ux < -1e-4f -> (x - inset) / -ux
        else -> Float.POSITIVE_INFINITY
    }
    val roomY = when {
        uy > 1e-4f -> (height - inset - y) / uy
        uy < -1e-4f -> (y - inset) / -uy
        else -> Float.POSITIVE_INFINITY
    }
    return min(roomX, roomY)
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
private fun DisconnectDialog(onDisconnect: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Disconnect") },
        text = { Text("Stop reading the remote?") },
        confirmButton = { Button(onClick = onDisconnect) { Text("Disconnect") } },
        dismissButton = { Button(onClick = onCancel) { Text("Cancel") } },
    )
}

@Composable
private fun ChangelogDialog(onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(APP_VERSION) },
        text = {
            Column {
                ScreenChangelog.forEach { line ->
                    Text(line, modifier = Modifier.padding(bottom = 8.dp))
                }
            }
        },
        confirmButton = { Button(onClick = onClose) { Text("Close") } },
    )
}

internal fun statusCue(phase: LinkPhase, pace: Pace): String? = when (phase) {
    LinkPhase.Connected -> when (pace) {
        Pace.LIVE -> "Live"
        Pace.SLOW -> "Slow"
        Pace.SILENT -> "Silent"
    }
    else -> null
}

private fun statusPillColor(phase: LinkPhase, pace: Pace): Color = when {
    phase is LinkPhase.Connected && pace == Pace.LIVE -> Color(0xFF128A45)
    phase is LinkPhase.Connected && pace == Pace.SLOW -> Color(0xFFC47D00)
    else -> Color(0xFFE10600)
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
        Text(label, color = Color.White, style = HudText)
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
private fun SettingsSidebar(
    model: YardViewModel,
    world: BuiltWorld,
    onConnect: () -> Unit,
    onAskDisconnect: () -> Unit,
    onChangelog: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var joystickOpen by remember { mutableStateOf(JOYSTICK_LOGIC_OPENS_EXPANDED) }
    val map = model.axisMap
    Box(
        modifier
            .fillMaxHeight()
            .fillMaxWidth(0.86f)
            .widthIn(max = 320.dp)
            .background(Color(0xF7161618)),
    ) {
    Box(Modifier.matchParentSize().clickable { })
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Back",
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable(onClick = onClose).padding(end = 8.dp, top = 4.dp, bottom = 4.dp),
            )
            Text("Settings", color = Color.White, fontWeight = FontWeight.Bold)
        }
        SideHeading("Map")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            MapChip("Yard", model.map == FlightMap.YARD, Modifier.weight(1f)) { model.selectMap(FlightMap.YARD) }
            MapChip("Park", model.map == FlightMap.PARK, Modifier.weight(1f)) { model.selectMap(FlightMap.PARK) }
            MapChip("Block", model.map == FlightMap.BLOCK, Modifier.weight(1f)) { model.selectMap(FlightMap.BLOCK) }
        }
        Text(world.note, color = Color(0xFFC5D0D8), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
        SideHeading("Connection")
        if (cableHintVisible(model.phase)) {
            Text(CableHint, color = Color.White, style = MaterialTheme.typography.bodySmall)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            val cue = statusCue(model.phase, model.pace)
            StatusChip("Live", cue == "Live", Modifier.weight(1f))
            StatusChip("Slow", cue == "Slow", Modifier.weight(1f))
            StatusChip("Silent", cue == "Silent", Modifier.weight(1f))
        }
        Text(
            statusWord(model.phase, model.pace),
            color = Color(0xFFC5D0D8),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 8.dp),
        )
        Button(
            onClick = {
                if (connectPressAsksBeforeDisconnect(model.phase)) onAskDisconnect() else onConnect()
            },
            modifier = Modifier.padding(top = 8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = connectColor(model.phase),
                contentColor = Color.White,
            ),
        ) { Text(connectLabel(model.phase)) }
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Remote driving", color = Color.White)
            Text(if (model.remoteDriving) "On" else "Off", color = Color.White, fontWeight = FontWeight.SemiBold)
        }
        Text(
            "On, the pads shrink and fade and ignore drags. Off, they stay full size.",
            color = Color(0xFFC5D0D8),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 8.dp),
        )
        SideHeading("Joystick logic")
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { joystickOpen = !joystickOpen }
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (joystickOpen) "Hide joystick logic" else "Joystick logic",
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
            )
            JoystickArrow(open = joystickOpen)
        }
        if (joystickOpen) {
            Text(
                "These change the on-screen sticks. Backwards reverses that direction. A swap trades which stick, or which way, does the job. The wheel toggle reverses dragging the picture up and down.",
                color = Color(0xFFC5D0D8),
                style = MaterialTheme.typography.bodySmall,
            )
            Toggle("Left stick sideways is backwards", map.invertLeftX) { model.updateMap(map.copy(invertLeftX = it)) }
            Toggle("Left stick up and down is backwards", map.invertLeftY) { model.updateMap(map.copy(invertLeftY = it)) }
            Toggle("Right stick sideways is backwards", map.invertRightX) { model.updateMap(map.copy(invertRightX = it)) }
            Toggle("Right stick forward and back is backwards", map.invertRightY) { model.updateMap(map.copy(invertRightY = it)) }
            Toggle("Wheel is backwards", map.invertWheel) { model.updateMap(map.copy(invertWheel = it)) }
            Toggle("Swap sideways and forward on the left stick", map.swapLeftAxes) { model.updateMap(map.copy(swapLeftAxes = it)) }
            Toggle("Swap sideways and forward on the right stick", map.swapRightAxes) { model.updateMap(map.copy(swapRightAxes = it)) }
            Toggle("Swap the two sticks", map.swapSticks) { model.updateMap(map.copy(swapSticks = it)) }
        }
        Text(
            APP_VERSION,
            color = Muted,
            modifier = Modifier
                .padding(top = 16.dp, bottom = 8.dp)
                .clickable(onClickLabel = "What changed", onClick = onChangelog),
        )
    }
    }
}

@Composable
private fun JoystickArrow(open: Boolean) {
    Canvas(Modifier.size(18.dp)) {
        val midX = size.width * 0.5f
        val wingY = if (open) size.height * 0.62f else size.height * 0.36f
        val tipY = if (open) size.height * 0.34f else size.height * 0.64f
        drawLine(Color.White, Offset(size.width * 0.22f, wingY), Offset(midX, tipY), strokeWidth = 2.dp.toPx())
        drawLine(Color.White, Offset(midX, tipY), Offset(size.width * 0.78f, wingY), strokeWidth = 2.dp.toPx())
    }
}

@Composable
private fun SideHeading(title: String) {
    Text(
        title.uppercase(),
        color = Color(0xFF9AA4AD),
        fontWeight = FontWeight.SemiBold,
        style = MaterialTheme.typography.labelSmall,
        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
    )
}

@Composable
private fun MapChip(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) Ink else Color.White,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .background(if (selected) Color.White else Color(0xFF2A2A2E), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}

@Composable
private fun StatusChip(label: String, selected: Boolean, modifier: Modifier) {
    Text(
        label,
        color = if (selected) Ink else Color.White,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .background(if (selected) Color.White else Color(0xFF2A2A2E), RoundedCornerShape(8.dp))
            .padding(vertical = 7.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Color.White, modifier = Modifier.weight(1f).padding(end = 8.dp))
        Checkbox(checked = checked, onCheckedChange = onChecked)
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
