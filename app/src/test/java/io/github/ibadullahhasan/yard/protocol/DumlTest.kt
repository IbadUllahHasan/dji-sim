package io.github.ibadullahhasan.yard.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DumlTest {
    @Test
    fun pollFrameMatchesTheKnownBytes() {
        val frame = Duml.encode(0x0A, 0x06, 0x40, 0x06, 0x01, byteArrayOf(), 0x34EB)
        assertArrayEquals(hex("55 0d 04 33 0a 06 eb 34 40 06 01 74 24"), frame)
    }

    @Test
    fun simulatorModeUsesTheSameEncoder() {
        val frame = Duml.encode(0x0A, 0x06, 0x40, 0x06, 0x24, byteArrayOf(0x01), 0x34EB)
        assertArrayEquals(hex("55 0e 04 66 0a 06 eb 34 40 06 24 01 d9 ec"), frame)
        assertArrayEquals(frame, Duml.simulatorMode())
    }

    @Test
    fun aFrameSplitAcrossTwoReadsStillDecodes() {
        val frame = Duml.stickPoll()
        val stream = DumlStream()
        assertTrue(stream.push(frame.copyOfRange(0, 6)).isEmpty())
        val frames = stream.push(frame.copyOfRange(6, frame.size))
        assertEquals(1, frames.size)
        assertArrayEquals(frame, frames[0])
    }

    @Test
    fun twoFramesInOneBufferBothDecode() {
        val frame = Duml.stickPoll()
        val frames = DumlStream().push(frame + frame)
        assertEquals(2, frames.size)
        assertArrayEquals(frame, frames[0])
        assertArrayEquals(frame, frames[1])
    }

    @Test
    fun aFlippedBitIsDroppedAndTheNextFrameStillDecodes() {
        val good = Duml.stickPoll()
        val bad = good.copyOf()
        bad[10] = (bad[10].toInt() xor 0xFF).toByte()
        val frames = DumlStream().push(bad + good)
        assertEquals(1, frames.size)
        assertArrayEquals(good, frames[0])
    }

    private fun hex(text: String): ByteArray {
        return text.split(" ").map { it.toInt(16).toByte() }.toByteArray()
    }
}
