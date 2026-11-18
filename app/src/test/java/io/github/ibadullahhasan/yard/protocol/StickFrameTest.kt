package io.github.ibadullahhasan.yard.protocol

import org.junit.Assert.assertEquals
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
}
