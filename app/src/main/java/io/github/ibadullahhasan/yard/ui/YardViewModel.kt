package io.github.ibadullahhasan.yard.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import io.github.ibadullahhasan.yard.input.AxisMap
import io.github.ibadullahhasan.yard.input.Controls
import io.github.ibadullahhasan.yard.input.Pace
import io.github.ibadullahhasan.yard.input.StickOrigin
import io.github.ibadullahhasan.yard.protocol.Axes
import io.github.ibadullahhasan.yard.sim.Aircraft
import io.github.ibadullahhasan.yard.sim.AircraftState
import io.github.ibadullahhasan.yard.sim.FlightCommand
import io.github.ibadullahhasan.yard.sim.SpeedMode
import io.github.ibadullahhasan.yard.usb.LinkPhase
import kotlin.math.hypot

class YardViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("yard", Context.MODE_PRIVATE)

    var aircraft by mutableStateOf(AircraftState.start())
        private set
    var mode by mutableStateOf(SpeedMode.NORMAL)
        private set
    var returnHome by mutableStateOf(false)
        private set
    var axisMap by mutableStateOf(loadMap())
        private set
    var touch by mutableStateOf(Axes.center())
        private set
    var shown by mutableStateOf(Axes.center())
        private set
    var pace by mutableStateOf(Pace.SILENT)
        private set
    var phase by mutableStateOf<LinkPhase>(LinkPhase.NoDevice)
        private set
    internal var map by mutableStateOf(FlightMap.YARD)
        private set

    /** Settings drawer. The flight screen opens and closes it. */
    var sidebarOpen by mutableStateOf(false)
        private set

    /** Latest raw stick sample from the controller, before the sideways fixes. */
    var liveRemote by mutableStateOf(Axes.center())
        private set

    private var remoteAtMs: Long? = null
    private var nowMs by mutableLongStateOf(0L)

    val remoteDriving: Boolean
        get() = pace == Pace.LIVE || pace == Pace.SLOW

    fun onLink(next: LinkPhase, axes: Axes, atMs: Long) {
        phase = next
        if (next is LinkPhase.Connected && atMs > 0L) {
            liveRemote = axes
            remoteAtMs = atMs
            pace = Pace.LIVE
            shown = axisMap.apply(axes)
        } else {
            liveRemote = Axes.center()
            remoteAtMs = null
            pace = Pace.SILENT
        }
    }

    fun frame(dtSeconds: Float, now: Long = System.currentTimeMillis()) {
        nowMs = now
        val age = remoteAtMs?.let { now - it }
        val choice = Controls.choose(if (remoteAtMs != null) liveRemote else null, age, touch)
        pace = choice.pace
        val corrected = if (choice.origin == StickOrigin.REMOTE) axisMap.apply(choice.axes) else choice.axes
        shown = corrected
        val sticks = Controls.command(corrected)
        var command = FlightCommand(
            climb = sticks.climb,
            yaw = sticks.yaw,
            pitch = sticks.pitch,
            roll = sticks.roll,
            wheel = sticks.wheel,
            returnHome = returnHome,
            mode = mode,
        )
        aircraft = Aircraft.step(aircraft, command, dtSeconds.coerceIn(0f, 0.05f))
        if (returnHome && aircraft.y <= 0.02f && hypot(aircraft.x - aircraft.homeX, aircraft.z - aircraft.homeZ) < 0.8f) {
            returnHome = false
        }
    }

    fun onTouch(axes: Axes) {
        if (!remoteDriving) touch = axes
    }

    fun onRemoteMode(next: SpeedMode) {
        mode = next
    }

    fun selectMode(next: SpeedMode) {
        if (remoteDriving) return
        mode = next
    }

    fun onRemoteReturn(returning: Boolean) {
        returnHome = returning
    }

    fun onRemoteFunction() {
        toggleSidebar()
    }

    fun onRemoteCameraMode() {
        reset()
    }

    fun toggleReturnHome() {
        if (remoteDriving) return
        returnHome = !returnHome
    }

    /** Puts the aircraft back over the pad. The flight screen calls this for Reset. */
    fun reset() {
        returnHome = false
        aircraft = AircraftState.start()
        touch = Axes.center()
    }

    internal fun selectMap(next: FlightMap) {
        val (chosen, pose) = chooseMap(map, next, aircraft)
        if (chosen == map) return
        map = chosen
        aircraft = pose
        returnHome = false
        touch = Axes.center()
    }

    /** Drag on the picture. Yaw orbits. The wheel switch reverses the gimbal slide. */
    fun dragLook(yawDeltaDeg: Float, gimbalDeltaDeg: Float) {
        aircraft = aircraft.copy(
            yawDeg = wrapDegrees(aircraft.yawDeg + yawDeltaDeg),
            gimbalDeg = (aircraft.gimbalDeg + gimbalDragDelta(gimbalDeltaDeg, axisMap.invertWheel))
                .coerceIn(-90f, 0f),
        )
    }

    /** Opens the settings sidebar. The flight screen can call this. */
    fun openSidebar() {
        sidebarOpen = true
    }

    /** Closes the settings sidebar. The flight screen can call this. */
    fun closeSidebar() {
        sidebarOpen = false
    }

    /** Opens the sidebar when it is closed, and closes it when it is open. */
    fun toggleSidebar() {
        sidebarOpen = !sidebarOpen
    }

    fun updateMap(next: AxisMap) {
        axisMap = next
        saveMap(next)
        if (remoteDriving) shown = next.apply(liveRemote)
    }

    /** On-screen knobs follow the hand. The backwards fixes apply to the aircraft only. */
    fun sticksOnScreen(): Axes = if (remoteDriving) axisMap.forDisplay(liveRemote) else touch

    private fun loadMap(): AxisMap = AxisMap(
        invertLeftX = prefs.getBoolean("ilx", false),
        invertLeftY = prefs.getBoolean("ily", false),
        invertRightX = prefs.getBoolean("irx", false),
        invertRightY = prefs.getBoolean("iry", false),
        invertWheel = prefs.getBoolean("iw", false),
        swapLeftAxes = prefs.getBoolean("sl", false),
        swapRightAxes = prefs.getBoolean("sr", false),
        swapSticks = prefs.getBoolean("ss", false),
    )

    private fun saveMap(map: AxisMap) {
        prefs.edit()
            .putBoolean("ilx", map.invertLeftX)
            .putBoolean("ily", map.invertLeftY)
            .putBoolean("irx", map.invertRightX)
            .putBoolean("iry", map.invertRightY)
            .putBoolean("iw", map.invertWheel)
            .putBoolean("sl", map.swapLeftAxes)
            .putBoolean("sr", map.swapRightAxes)
            .putBoolean("ss", map.swapSticks)
            .apply()
    }
}
