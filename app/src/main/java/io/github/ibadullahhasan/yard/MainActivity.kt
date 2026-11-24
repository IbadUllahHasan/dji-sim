package io.github.ibadullahhasan.yard

import android.content.Intent
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.ibadullahhasan.yard.protocol.Axes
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
    private val connectOnce = Runnable {
        if (!isDestroyed && launchConnect.ready(LaunchConnect.DELAY_MS)) link.connect()
    }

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
            model::onLink,
            model::onRemoteMode,
            model::onRemoteReturn,
            model::onRemoteFunction,
            model::onRemoteCameraMode,
        )
        link.start()
        setContent {
            YardApp(
                model = model,
                onConnect = { link.connect() },
                onDisconnect = {
                    link.stop()
                    window.decorView.post {
                        model.onLink(LinkPhase.NoDevice, Axes.center(), 0L)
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
        if (::link.isInitialized) link.destroy()
        super.onDestroy()
    }

    private fun hideSystemBars() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }
}
