package io.github.ibadullahhasan.yard.usb

import io.github.ibadullahhasan.yard.protocol.Axes
import io.github.ibadullahhasan.yard.protocol.Duml
import io.github.ibadullahhasan.yard.protocol.DumlStream
import io.github.ibadullahhasan.yard.protocol.StickFrame

interface BytePort {
    fun open()
    fun write(bytes: ByteArray)
    fun read(maxBytes: Int, timeoutMs: Int): ByteArray
    fun close()
}

data class ProbeHit(val port: BytePort, val axes: Axes)

/**
 * Tries serial channels from first to last. Keeps the first one that returns
 * a CRC-valid 38-byte stick frame. Closes the others.
 */
object PortProbe {
    fun choose(ports: List<BytePort>, attempts: Int = 8, readTimeoutMs: Int = 40): ProbeHit? {
        for (port in ports) {
            try {
                port.open()
                port.write(Duml.simulatorMode())
                port.write(Duml.stickPoll())
                val stream = DumlStream()
                repeat(attempts) {
                    val chunk = port.read(512, readTimeoutMs)
                    for (frame in stream.push(chunk)) {
                        val axes = StickFrame.parse(frame)
                        if (axes != null) {
                            ports.filter { it !== port }.forEach { runCatching { it.close() } }
                            return ProbeHit(port, axes)
                        }
                    }
                }
                port.close()
            } catch (_: Exception) {
                runCatching { port.close() }
            }
        }
        return null
    }
}
