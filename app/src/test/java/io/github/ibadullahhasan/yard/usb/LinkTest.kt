package io.github.ibadullahhasan.yard.usb

import io.github.ibadullahhasan.yard.protocol.StickFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkTest {
    @Test
    fun deviceListPrefersVendor2ca3AndAsksUntilPermitted() {
        val other = ConnectPlan.Device(0x1234, 1, "other")
        val remote = ConnectPlan.Device(0x2CA3, 9, "remote")
        val ask = ConnectPlan.decide(listOf(other, remote), emptySet())
        assertTrue(ask is ConnectPlan.Choice.Ask)
        assertEquals("remote", (ask as ConnectPlan.Choice.Ask).device.key)
        val ready = ConnectPlan.decide(listOf(other, remote), setOf("remote"))
        assertTrue(ready is ConnectPlan.Choice.Ready)
        assertEquals(ConnectPlan.Choice.None, ConnectPlan.decide(emptyList(), emptySet()))
    }

    @Test
    fun permissionIntentIsMutableFromAndroid12() {
        assertFalse(ConnectPlan.mutablePermission(30))
        assertTrue(ConnectPlan.mutablePermission(31))
    }

    @Test
    fun probeKeepsTheChannelThatReturnsACenterStickFrame() {
        val frame = StickFrame.reply(1024, 1024, 1024, 1024, 1024)
        val silent = ScriptedPort(List(8) { byteArrayOf() })
        val live = ScriptedPort(listOf(frame.copyOfRange(0, 12), frame.copyOfRange(12, frame.size)))
        val hit = PortProbe.choose(listOf(silent, live))
        assertNotNull(hit)
        assertEquals(0f, hit!!.axes.leftX, 0.001f)
        assertEquals(0f, hit.axes.rightY, 0.001f)
        assertTrue(silent.closed)
        assertFalse(live.closed)
        assertTrue(live.written.isNotEmpty())
    }
}

private class ScriptedPort(private val chunks: List<ByteArray>) : BytePort {
    val written = mutableListOf<ByteArray>()
    var closed = false
    private var index = 0

    override fun open() = Unit

    override fun write(bytes: ByteArray) {
        written += bytes.copyOf()
    }

    override fun read(maxBytes: Int, timeoutMs: Int): ByteArray {
        if (index >= chunks.size) return ByteArray(0)
        return chunks[index++]
    }

    override fun close() {
        closed = true
    }
}
