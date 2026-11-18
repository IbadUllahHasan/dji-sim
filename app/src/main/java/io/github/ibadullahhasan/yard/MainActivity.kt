package io.github.ibadullahhasan.yard

import android.content.Intent
import android.hardware.usb.UsbManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import io.github.ibadullahhasan.yard.ui.YardApp
import io.github.ibadullahhasan.yard.ui.YardViewModel
import io.github.ibadullahhasan.yard.usb.RcLink

class MainActivity : ComponentActivity() {
    private val model: YardViewModel by viewModels()
    private lateinit var link: RcLink

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        link = RcLink(this, model::onLink, model::onRemoteMode, model::onRemoteReturn)
        link.start()
        setContent {
            YardApp(model = model, onConnect = { link.connect() })
        }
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
        if (::link.isInitialized) link.destroy()
        super.onDestroy()
    }
}
