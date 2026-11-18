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
    var showAxes by mutableStateOf(false)

    private var remote: Axes? = null
    private var remoteAtMs: Long? = null
    private var nowMs by mutableLongStateOf(0L)

    val remoteDriving: Boolean
        get() = pace == Pace.LIVE || pace == Pace.SLOW

    fun onLink(next: LinkPhase, axes: Axes, atMs: Long) {
        phase = next
        if (next is LinkPhase.Connected && atMs > 0L) {
            remote = axes
            remoteAtMs = atMs
            pace = Pace.LIVE
        } else {
            remote = null
            remoteAtMs = null
            pace = Pace.SILENT
        }
    }

    fun frame(dtSeconds: Float, now: Long = System.currentTimeMillis()) {
        nowMs = now
        val age = remoteAtMs?.let { now - it }
        val choice = Controls.choose(remote, age, touch)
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

    fun selectMode(next: SpeedMode) {
        mode = next
    }

    fun toggleReturnHome() {
        returnHome = !returnHome
    }

    fun reset() {
        returnHome = false
        aircraft = AircraftState.start()
        touch = Axes.center()
    }

    fun updateMap(next: AxisMap) {
        axisMap = next
        saveMap(next)
    }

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
