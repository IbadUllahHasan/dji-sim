package io.github.ibadullahhasan.yard.protocol

import io.github.ibadullahhasan.yard.sim.SpeedMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class StickFrameTest {
    @Test
    fun centerRawIsZero() {
        val axes = StickFrame.parse(StickFrame.reply(1024, 1024, 1024, 1024, 1024))
        assertEquals(0f, axes!!.rightX, 0.001f)
        assertEquals(0f, axes.rightY, 0.001f)
        assertEquals(0f, axes.leftX, 0.001f)
        assertEquals(0f, axes.leftY, 0.001f)
        assertEquals(0f, axes.wheel, 0.001f)
    }

    @Test
    fun endsOfTravelArePlusAndMinusOne() {
        val high = StickFrame.parse(StickFrame.reply(1684, 1684, 1684, 1684, 1684))!!
        assertEquals(1f, high.leftY, 0.001f)
        assertEquals(1f, high.rightX, 0.001f)
        val low = StickFrame.parse(StickFrame.reply(364, 364, 364, 364, 364))!!
        assertEquals(-1f, low.leftX, 0.001f)
        assertEquals(-1f, low.wheel, 0.001f)
    }

    @Test
    fun aShortBufferIsIgnored() {
        assertNull(StickFrame.parse(ByteArray(10)))
    }

    @Test
    fun buttonWordIsTheBigEndianPairAtBytes28And29() {
        val payload = ByteArray(45)
        payload[17] = 0x10
        payload[18] = 0x80.toByte()
        val frame = Duml.encode(0x06, 0x0A, Duml.CMD_TYPE, Duml.CMD_SET, Duml.BUTTON_POLL, payload, 1)
        assertEquals(58, frame.size)
        assertEquals(0x1080, StickFrame.buttonWord(frame))
        assertNull(StickFrame.buttonWord(Duml.stickPoll()))
    }

    @Test
    fun flightModeIsByte28OfTheButtonReply() {
        assertEquals(SpeedMode.SPORT, StickFrame.flightMode(buttonReply(0x0000)))
        assertEquals(SpeedMode.NORMAL, StickFrame.flightMode(buttonReply(0x1000)))
        assertEquals(SpeedMode.CINE, StickFrame.flightMode(buttonReply(0x2000)))
        assertEquals(SpeedMode.CINE, StickFrame.flightMode(buttonReply(0x2086)))
        assertNull(StickFrame.flightMode(buttonReply(0x3000)))
    }

    @Test
    fun aButtonReplyThatArrivesAfterTheStickFrameIsKept() {
        val sticks = StickFrame.reply(1024, 1024, 1024, 1024, 1024)
        val buttons = buttonReply(0x2080)
        val stream = DumlStream()
        val first = stream.push(sticks)
        val second = stream.push(buttons)
        assertEquals(1, first.size)
        assertNotNull(StickFrame.parse(first[0]))
        assertNull(StickFrame.flightMode(first[0]))
        assertEquals(1, second.size)
        assertNull(StickFrame.parse(second[0]))
        assertEquals(SpeedMode.CINE, StickFrame.flightMode(second[0]))
        assertEquals(true, StickFrame.returningHome(second[0]))
    }

    @Test
    fun aStickFrameIsNotAModeAndAButtonFrameIsNotSticks() {
        val sticks = StickFrame.reply(1024, 1100, 1200, 1300, 1024)
        val buttons = buttonReply(0x1000)
        assertNotNull(StickFrame.parse(sticks))
        assertNull(StickFrame.flightMode(sticks))
        assertNull(StickFrame.parse(buttons))
        assertEquals(SpeedMode.NORMAL, StickFrame.flightMode(buttons))
        assertEquals(false, StickFrame.returningHome(buttons))
        assertNull(StickFrame.returningHome(sticks))

        val frames = DumlStream().push(sticks + buttons)
        assertEquals(2, frames.size)
        assertEquals(0f, StickFrame.parse(frames[0])!!.rightX, 0.001f)
        assertEquals(SpeedMode.NORMAL, StickFrame.flightMode(frames[1]))
    }

    @Test
    fun aLongFrameWithTheWrongCommandIsNotAMode() {
        val payload = ByteArray(45)
        payload[17] = 0x20
        val frame = Duml.encode(0x06, 0x0A, Duml.CMD_TYPE, Duml.CMD_SET, Duml.STICK_POLL, payload, 1)
        assertEquals(58, frame.size)
        assertNull(StickFrame.flightMode(frame))
        assertNull(StickFrame.returningHome(frame))
    }

    @Test
    fun returnHomeIsBit0x0080AndIgnoresTheModeBits() {
        assertEquals(true, StickFrame.returningHome(buttonReply(0x0080)))
        assertEquals(false, StickFrame.returningHome(buttonReply(0x0000)))
        assertEquals(false, StickFrame.returningHome(buttonReply(0x1000)))
        assertEquals(false, StickFrame.returningHome(buttonReply(0x2000)))
        assertEquals(true, StickFrame.returningHome(buttonReply(0x2080)))
        assertEquals(SpeedMode.SPORT, StickFrame.flightMode(buttonReply(0x0080)))
        assertEquals(SpeedMode.CINE, StickFrame.flightMode(buttonReply(0x2080)))
        assertNull(StickFrame.flightMode(buttonReply(0x3080)))
        assertEquals(true, StickFrame.returningHome(buttonReply(0x3080)))
    }

    @Test
    fun functionAndPowerStayOffTheModeAndReturnBits() {
        assertEquals(true, StickFrame.functionDown(buttonReply(0x0002)))
        assertEquals(false, StickFrame.powerDown(buttonReply(0x0002)))
        assertEquals(false, StickFrame.powerDown(buttonReply(0x0001)))
        assertEquals(false, StickFrame.powerDown(buttonReply(0x0004)))
        assertEquals(false, StickFrame.powerDown(buttonReply(0x0060)))
        assertEquals(false, StickFrame.powerDown(buttonReply(0x0080)))
        assertEquals(false, StickFrame.functionDown(buttonReply(0x0001)))
        assertEquals(SpeedMode.SPORT, StickFrame.flightMode(buttonReply(0x0003)))
        assertEquals(false, StickFrame.returningHome(buttonReply(0x0003)))
        assertEquals(false, StickFrame.functionDown(buttonReply(0x2080)))
        assertEquals(false, StickFrame.powerDown(buttonReply(0x2080)))
        assertEquals(SpeedMode.CINE, StickFrame.flightMode(buttonReply(0x2080)))
        assertNull(StickFrame.functionDown(StickFrame.reply(1024, 1024, 1024, 1024, 1024)))
        assertNull(StickFrame.powerDown(StickFrame.reply(1024, 1024, 1024, 1024, 1024)))
    }

    @Test
    fun aHeldButtonFiresOnce() {
        val edge = PressEdge()
        assertEquals(false, edge.rising(false))
        assertEquals(true, edge.rising(true))
        assertEquals(false, edge.rising(true))
        assertEquals(false, edge.rising(false))
        assertEquals(true, edge.rising(true))
    }

    private fun buttonReply(bits: Int): ByteArray {
        val payload = ByteArray(45)
        payload[17] = ((bits ushr 8) and 0xFF).toByte()
        payload[18] = (bits and 0xFF).toByte()
        return Duml.encode(0x06, 0x0A, Duml.CMD_TYPE, Duml.CMD_SET, Duml.BUTTON_POLL, payload, 1)
    }
}
