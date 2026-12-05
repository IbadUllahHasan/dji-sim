package io.github.ibadullahhasan.yard.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import io.github.ibadullahhasan.yard.input.AxisMap
import io.github.ibadullahhasan.yard.input.Controls
import io.github.ibadullahhasan.yard.input.Pace
import io.github.ibadullahhasan.yard.input.StickOrigin
import io.github.ibadullahhasan.yard.physics.ParamCatalog
import io.github.ibadullahhasan.yard.physics.ParamId
import io.github.ibadullahhasan.yard.physics.PhysicsMode
import io.github.ibadullahhasan.yard.physics.PhysicsParams
import io.github.ibadullahhasan.yard.physics.PhysicsReadout
import io.github.ibadullahhasan.yard.physics.Simulator
import io.github.ibadullahhasan.yard.physics.Sticks
import io.github.ibadullahhasan.yard.physics.toCamera
import io.github.ibadullahhasan.yard.protocol.Axes
import io.github.ibadullahhasan.yard.sim.Aircraft
import io.github.ibadullahhasan.yard.sim.AircraftState
import io.github.ibadullahhasan.yard.sim.SpeedMode
import io.github.ibadullahhasan.yard.usb.LinkPhase
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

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

    internal val physicsParams = PhysicsParams(PhysicsMode.NORMAL)
    private val simulator = Simulator(physicsParams, seed = 1L)
    private val stickBuf = Sticks()
    private var gimbalDeg = 0f
    private var homeEast = 0f
    private var homeNorth = 0f

    var physicsMode by mutableStateOf(PhysicsMode.NORMAL)
        private set
    var unlockSpec by mutableStateOf(false)
        private set
    var physicsRevision by mutableIntStateOf(0)
        private set
    var telemetry by mutableStateOf(PhysicsReadout())
        private set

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
        val corrected = if (choice.origin == StickOrigin.REMOTE) {
            axisMap.apply(choice.axes)
        } else {
            axisMap.touchSideways(choice.axes)
        }
        shown = corrected
        val sticks = Controls.command(corrected)
        val dt = dtSeconds.coerceIn(0f, 0.05f)
        if (returnHome) homeSticks() else stickBuf.set(
            sticks.pitch.toDouble(),
            sticks.roll.toDouble(),
            sticks.climb.toDouble(),
            sticks.yaw.toDouble(),
        )
        val wheel = Aircraft.shape(sticks.wheel)
        gimbalDeg = (gimbalDeg + wheel * Aircraft.GIMBAL_RATE_DEG * dt).coerceIn(-90f, 0f)
        simulator.step(dt.toDouble(), stickBuf)
        publish()
        if (returnHome && aircraft.y <= 0.02f && hypot(aircraft.x - aircraft.homeX, aircraft.z - aircraft.homeZ) < 0.8f) {
            returnHome = false
        }
    }

    fun onTouch(axes: Axes) {
        if (!remoteDriving) touch = axes
    }

    fun onRemoteMode(next: SpeedMode) {
        mode = next
        if (physicsMode == PhysicsMode.ATTI) return
        val mapped = physicsOf(next)
        if (mapped != physicsMode) applyPreset(mapped)
    }

    fun selectMode(next: SpeedMode) {
        if (remoteDriving) return
        mode = next
        if (physicsMode == PhysicsMode.ATTI) return
        val mapped = physicsOf(next)
        if (mapped != physicsMode) applyPreset(mapped)
    }

    fun selectPhysicsPreset(next: PhysicsMode) {
        if (next == physicsMode) return
        applyPreset(next)
        if (next != PhysicsMode.ATTI && !remoteDriving) mode = speedOf(next)
    }

    fun allowSpecEdits(on: Boolean) {
        unlockSpec = on
        prefs.edit().putBoolean("phys_unlock", on).apply()
        physicsRevision++
    }

    fun physicsValue(id: ParamId): Double = physicsParams.get(id)

    fun physicsDiffers(): Boolean = physicsParams.differsFromPreset()

    fun setPhysicsParam(id: ParamId, value: Double) {
        val spec = ParamCatalog.spec(id)
        if (physicsParams.locked(spec, unlockSpec)) return
        if (physicsParams.get(id).isNaN()) return
        physicsParams.set(id, value)
        prefs.edit().putFloat("ph_${spec.key}", physicsParams.get(id).toFloat()).apply()
        physicsRevision++
    }

    fun resetPhysicsParam(id: ParamId) {
        physicsParams.resetOne(id)
        prefs.edit().remove("ph_${ParamCatalog.spec(id).key}").apply()
        physicsRevision++
    }

    fun resetPhysicsPreset() {
        physicsParams.load(physicsMode)
        val edit = prefs.edit()
        for (spec in ParamCatalog.all) edit.remove("ph_${spec.key}")
        edit.apply()
        physicsRevision++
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
        simulator.reset()
        gimbalDeg = 0f
        touch = Axes.center()
        publish()
    }

    internal fun selectMap(next: FlightMap) {
        val (chosen, pose) = chooseMap(map, next, aircraft)
        if (chosen == map) return
        map = chosen
        homeEast = pose.homeX
        homeNorth = pose.homeZ
        gimbalDeg = pose.gimbalDeg
        simulator.adoptCamera(pose.x, pose.y, pose.z, pose.yawDeg)
        returnHome = false
        touch = Axes.center()
        publish()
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

    init {
        loadPhysics()
        publish()
    }

    private fun loadPhysics() {
        val name = prefs.getString("phys_mode", PhysicsMode.NORMAL.name)
        val chosen = PhysicsMode.entries.firstOrNull { it.name == name } ?: PhysicsMode.NORMAL
        physicsParams.load(chosen)
        physicsMode = chosen
        if (chosen != PhysicsMode.ATTI) mode = speedOf(chosen)
        unlockSpec = prefs.getBoolean("phys_unlock", false)
        for (spec in ParamCatalog.all) {
            if (!prefs.contains("ph_${spec.key}")) continue
            physicsParams.set(spec.id, prefs.getFloat("ph_${spec.key}", 0f).toDouble())
        }
    }

    private fun applyPreset(next: PhysicsMode) {
        physicsMode = next
        physicsParams.load(next)
        val edit = prefs.edit().putString("phys_mode", next.name)
        for (spec in ParamCatalog.all) edit.remove("ph_${spec.key}")
        edit.apply()
        physicsRevision++
    }

    private fun homeSticks() {
        val dx = homeEast - simulator.state.x
        val dy = homeNorth - simulator.state.y
        val dist = hypot(dx, dy)
        val speed = simulator.state.speedH()
        if (dist < 1.2 && speed < 1.5) {
            stickBuf.set(0.0, 0.0, if (simulator.state.z > 0.08) -0.7 else 0.0, 0.0)
            return
        }
        val heading = simulator.state.psi
        val s = sin(heading)
        val c = cos(heading)
        val forward = dx * s + dy * c
        val right = dx * c - dy * s
        val span = hypot(forward, right).coerceAtLeast(1e-3)
        stickBuf.set(
            (forward / span).coerceIn(-1.0, 1.0),
            (right / span).coerceIn(-1.0, 1.0),
            0.0,
            0.0,
        )
    }

    private fun publish() {
        val pose = simulator.state.toCamera()
        aircraft = AircraftState(
            x = pose.x,
            y = pose.y,
            z = pose.z,
            vx = pose.vx,
            vy = pose.vy,
            vz = pose.vz,
            yawDeg = pose.yawDeg,
            yawRate = pose.yawRateDeg,
            gimbalDeg = gimbalDeg,
            homeX = homeEast,
            homeZ = homeNorth,
            pitchDeg = pose.pitchDeg,
            rollDeg = pose.rollDeg,
        )
        val live = simulator.state
        telemetry = PhysicsReadout(
            speed = live.speedH(),
            vz = live.vz,
            tiltDeg = live.tiltDeg,
            yawRateDeg = Math.toDegrees(live.yawRate),
            modeLabel = simulator.modeLabel(),
            rpm = live.rpm,
            thrustLimited = live.thrustLimited,
        )
    }

    private fun physicsOf(mode: SpeedMode): PhysicsMode = when (mode) {
        SpeedMode.SPORT -> PhysicsMode.SPORT
        SpeedMode.NORMAL -> PhysicsMode.NORMAL
        SpeedMode.CINE -> PhysicsMode.CINE
    }

    private fun speedOf(mode: PhysicsMode): SpeedMode = when (mode) {
        PhysicsMode.SPORT -> SpeedMode.SPORT
        PhysicsMode.CINE -> SpeedMode.CINE
        PhysicsMode.ATTI, PhysicsMode.NORMAL -> SpeedMode.NORMAL
    }
}
