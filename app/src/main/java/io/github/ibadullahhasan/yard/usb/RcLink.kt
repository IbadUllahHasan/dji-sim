package io.github.ibadullahhasan.yard.usb

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.hoho.android.usbserial.driver.CdcAcmSerialDriver
import com.hoho.android.usbserial.driver.UsbSerialPort
import io.github.ibadullahhasan.yard.protocol.Axes
import io.github.ibadullahhasan.yard.protocol.Duml
import io.github.ibadullahhasan.yard.protocol.DumlStream
import io.github.ibadullahhasan.yard.protocol.PressEdge
import io.github.ibadullahhasan.yard.protocol.StickFrame
import io.github.ibadullahhasan.yard.sim.SpeedMode
import java.io.IOException
import kotlin.concurrent.thread

sealed interface LinkPhase {
    data object NoDevice : LinkPhase
    data object NeedsPermission : LinkPhase
    data object Probing : LinkPhase
    data object Waiting : LinkPhase
    data object Connected : LinkPhase
    data class Failed(val message: String) : LinkPhase
}

/**
 * The only type that talks to Android's USB manager.
 * It opens the bottom-port serial channel and reports stick axes.
 */
class RcLink(
    private val context: Context,
    private val onUpdate: (LinkPhase, Axes, Long) -> Unit,
    private val onMode: (SpeedMode) -> Unit = {},
    private val onReturn: (Boolean) -> Unit = {},
    private val onFunction: () -> Unit = {},
    private val onCameraMode: () -> Unit = {},
) {
    private val usb = context.getSystemService(Context.USB_SERVICE) as UsbManager
    private val main = Handler(Looper.getMainLooper())
    private val actionPermission = "${context.packageName}.USB_PERMISSION"

    @Volatile
    private var running = false
    private var worker: Thread? = null
    private var openPort: BytePort? = null
    private val functionEdge = PressEdge()
    private val cameraEdge = PressEdge()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                actionPermission -> connect()
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    stop()
                    publish(LinkPhase.NoDevice, Axes.center(), 0L)
                }
            }
        }
    }

    fun start() {
        val filter = IntentFilter().apply {
            addAction(actionPermission)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(receiver, filter)
        }
    }

    fun stop() {
        running = false
        worker?.join(500)
        worker = null
        openPort?.let { runCatching { it.close() } }
        openPort = null
    }

    fun destroy() {
        stop()
        runCatching { context.unregisterReceiver(receiver) }
    }

    fun connect() {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_USB_HOST)) {
            publish(LinkPhase.Failed("This phone cannot be the USB host."), Axes.center(), 0L)
            return
        }
        val raw = usb.deviceList.values.toList()
        val listed = raw.map { ConnectPlan.Device(it.vendorId, it.productId, it.deviceName) }
        val permitted = raw.filter { usb.hasPermission(it) }.map { it.deviceName }.toSet()
        when (val choice = ConnectPlan.decide(listed, permitted)) {
            ConnectPlan.Choice.None -> publish(LinkPhase.NoDevice, Axes.center(), 0L)
            is ConnectPlan.Choice.Ask -> {
                publish(LinkPhase.NeedsPermission, Axes.center(), 0L)
                val device = raw.first { it.deviceName == choice.device.key }
                usb.requestPermission(device, permissionIntent())
            }
            is ConnectPlan.Choice.Ready -> {
                val device = raw.first { it.deviceName == choice.device.key }
                open(device)
            }
        }
    }

    private fun permissionIntent(): PendingIntent {
        val intent = Intent(actionPermission).setPackage(context.packageName)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (ConnectPlan.mutablePermission(Build.VERSION.SDK_INT)) PendingIntent.FLAG_MUTABLE else 0)
        return PendingIntent.getBroadcast(context, 0, intent, flags)
    }

    private fun open(device: UsbDevice) {
        stop()
        publish(LinkPhase.Probing, Axes.center(), 0L)
        running = true
        worker = thread(name = "yard-usb", isDaemon = true) {
            val connection = usb.openDevice(device)
            if (connection == null) {
                publish(LinkPhase.Failed("The phone did not open the controller."), Axes.center(), 0L)
                return@thread
            }
            val ports = CdcAcmSerialDriver(device).ports.map { serial ->
                UsbBytePort(serial, connection)
            }
            if (ports.isEmpty()) {
                publish(
                    LinkPhase.Failed("No serial channel. Use the bottom USB-C port and a data cable."),
                    Axes.center(),
                    0L,
                )
                return@thread
            }
            publish(LinkPhase.Waiting, Axes.center(), 0L)
            val hit = PortProbe.choose(ports)
            if (!running) {
                hit?.port?.close()
                return@thread
            }
            if (hit == null) {
                publish(
                    LinkPhase.Failed("No stick messages. Leave the clamp cable unplugged and use the bottom port."),
                    Axes.center(),
                    0L,
                )
                return@thread
            }
            openPort = hit.port
            val now = System.currentTimeMillis()
            publish(LinkPhase.Connected, hit.axes, now)
            readLoop(hit.port, now)
        }
    }

    private fun readLoop(port: BytePort, firstAt: Long) {
        val stream = DumlStream()
        var lastFrame = firstAt
        var lastSim = firstAt
        while (running) {
            val now = System.currentTimeMillis()
            try {
                if (now - lastFrame > 1000L && now - lastSim >= 1000L) {
                    port.write(Duml.simulatorMode())
                    lastSim = now
                }
                port.write(Duml.stickPoll())
                port.write(Duml.buttonPoll())
                // Read the stick reply and the button reply before the next
                // poll. One short read used to return the 38-byte sticks and
                // the next poll then discarded the 58-byte mode reply.
                for (attempt in 0 until 6) {
                    val chunk = port.read(512, if (attempt == 0) 30 else 15)
                    if (chunk.isEmpty() || !running) break
                    for (frame in stream.push(chunk)) {
                        StickFrame.flightMode(frame)?.let(::publishMode)
                        StickFrame.returningHome(frame)?.let(::publishReturn)
                        StickFrame.functionDown(frame)?.let { held ->
                            if (functionEdge.rising(held)) publishFunction()
                        }
                        StickFrame.cameraModeDown(frame)?.let { held ->
                            if (cameraEdge.rising(held)) publishCameraMode()
                        }
                        val axes = StickFrame.parse(frame) ?: continue
                        lastFrame = System.currentTimeMillis()
                        publish(LinkPhase.Connected, axes, lastFrame)
                    }
                }
            } catch (_: Exception) {
                if (!running) break
                publish(LinkPhase.Failed("The cable stopped sending."), Axes.center(), 0L)
                break
            }
        }
        runCatching { port.close() }
    }

    private fun publish(phase: LinkPhase, axes: Axes, atMs: Long) {
        main.post { onUpdate(phase, axes, atMs) }
    }

    private fun publishMode(mode: SpeedMode) {
        main.post { onMode(mode) }
    }

    private fun publishReturn(returning: Boolean) {
        main.post { onReturn(returning) }
    }

    private fun publishFunction() {
        main.post { onFunction() }
    }

    private fun publishCameraMode() {
        main.post { onCameraMode() }
    }
}

private class UsbBytePort(
    private val port: UsbSerialPort,
    private val connection: android.hardware.usb.UsbDeviceConnection,
) : BytePort {
    override fun open() {
        port.open(connection)
        try {
            port.setParameters(115200, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)
        } catch (_: Exception) {
            // Some controllers ignore the baud-rate request and still stream.
        }
        try {
            port.setDTR(true)
        } catch (_: Exception) {
        }
    }

    override fun write(bytes: ByteArray) {
        port.write(bytes, 50)
    }

    override fun read(maxBytes: Int, timeoutMs: Int): ByteArray {
        val buffer = ByteArray(maxBytes)
        val count = try {
            port.read(buffer, timeoutMs)
        } catch (_: IOException) {
            0
        }
        return if (count > 0) buffer.copyOf(count) else ByteArray(0)
    }

    override fun close() {
        runCatching { port.close() }
    }
}
