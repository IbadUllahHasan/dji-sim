package io.github.ibadullahhasan.yard

import android.content.Intent
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.ibadullahhasan.yard.protocol.Axes
import io.github.ibadullahhasan.yard.sim.SpeedMode
import io.github.ibadullahhasan.yard.ui.ScreenStay
import io.github.ibadullahhasan.yard.ui.YardApp
import io.github.ibadullahhasan.yard.ui.YardViewModel
import io.github.ibadullahhasan.yard.usb.LaunchConnect
import io.github.ibadullahhasan.yard.usb.LinkPhase
import io.github.ibadullahhasan.yard.usb.RcLink

class MainActivity : ComponentActivity() {
    private val model: YardViewModel by viewModels()
    private lateinit var link: RcLink
    private val handler = Handler(Looper.getMainLooper())
    private val launchConnect = LaunchConnect()
    private val stay = ScreenStay.Hold()
    private val connectOnce = Runnable {
        if (!isDestroyed && launchConnect.ready(LaunchConnect.DELAY_MS)) link.connect()
    }
    private val clearKeepScreen = Runnable { clearKeepScreenIfIdle() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        hideSystemBars()
        link = RcLink(
            this,
            ::onLink,
            ::onRemoteMode,
            ::onRemoteReturn,
            ::onRemoteFunction,
            ::onRemoteCameraMode,
        )
        link.start()
        setContent {
            YardApp(
                model = model,
                onConnect = { link.connect() },
                onDisconnect = {
                    link.stop()
                    window.decorView.post {
                        onLink(LinkPhase.NoDevice, Axes.center(), 0L)
                    }
                },
            )
        }
        handler.postDelayed(connectOnce, LaunchConnect.DELAY_MS)
        if (intent?.action == UsbManager.ACTION_USB_DEVICE_ATTACHED) {
            link.connect()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == UsbManager.ACTION_USB_DEVICE_ATTACHED) {
            link.connect()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(connectOnce)
        handler.removeCallbacks(clearKeepScreen)
        if (::link.isInitialized) link.destroy()
        super.onDestroy()
    }

    private fun onLink(phase: LinkPhase, axes: Axes, atMs: Long) {
        model.onLink(phase, axes, atMs)
        if (phase !is LinkPhase.Connected) {
            stay.clear()
            dropKeepScreen()
            return
        }
        val now = if (atMs > 0L) atMs else System.currentTimeMillis()
        if (stay.sticks(axes, now)) holdScreen(now)
    }

    private fun onRemoteMode(next: SpeedMode) {
        model.onRemoteMode(next)
        val now = System.currentTimeMillis()
        if (stay.mode(next, now)) holdScreen(now)
    }

    private fun onRemoteReturn(returning: Boolean) {
        model.onRemoteReturn(returning)
        val now = System.currentTimeMillis()
        if (stay.returnHome(returning, now)) holdScreen(now)
    }

    private fun onRemoteFunction() {
        model.onRemoteFunction()
        holdPress()
    }

    private fun onRemoteCameraMode() {
        model.onRemoteCameraMode()
        holdPress()
    }

    private fun holdPress() {
        val now = System.currentTimeMillis()
        stay.press(now)
        holdScreen(now)
    }

    private fun holdScreen(nowMs: Long) {
        val timeout = screenOffTimeoutMs()
        handler.removeCallbacks(clearKeepScreen)
        if (!stay.awake(nowMs, timeout)) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            return
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Never-sleep has no deadline. Leave the flag set and do not turn the screen off.
        val wait = stay.clearAfterMs(nowMs, timeout) ?: return
        handler.postDelayed(clearKeepScreen, wait.coerceAtLeast(1L))
    }

    private fun clearKeepScreenIfIdle() {
        if (isDestroyed) return
        val now = System.currentTimeMillis()
        val timeout = screenOffTimeoutMs()
        val wait = stay.clearAfterMs(now, timeout)
        if (wait != null) {
            handler.postDelayed(clearKeepScreen, wait.coerceAtLeast(1L))
            return
        }
        if (stay.awake(now, timeout)) return
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun dropKeepScreen() {
        handler.removeCallbacks(clearKeepScreen)
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun screenOffTimeoutMs(): Long {
        val setting = runCatching {
            Settings.System.getInt(contentResolver, Settings.System.SCREEN_OFF_TIMEOUT)
        }.getOrNull()
        return ScreenStay.timeoutMs(setting)
    }

    private fun hideSystemBars() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }
}
