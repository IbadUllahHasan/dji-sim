package io.github.ibadullahhasan.yard

import android.content.Intent
import android.hardware.usb.UsbManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import io.github.ibadullahhasan.yard.ui.YardApp
import io.github.ibadullahhasan.yard.ui.YardViewModel
import io.github.ibadullahhasan.yard.usb.LaunchConnect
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
        link = RcLink(
            this,
            model::onLink,
            model::onRemoteMode,
            model::onRemoteReturn,
            model::onRemoteFunction,
            model::onRemotePower,
        )
        link.start()
        setContent {
            YardApp(model = model, onConnect = { link.connect() })
        }
        handler.postDelayed(connectOnce, LaunchConnect.DELAY_MS)
        if (intent?.action == UsbManager.ACTION_USB_DEVICE_ATTACHED) {
            link.connect()
        }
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
}
