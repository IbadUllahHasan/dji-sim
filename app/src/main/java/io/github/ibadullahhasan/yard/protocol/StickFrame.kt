package io.github.ibadullahhasan.yard.protocol

import io.github.ibadullahhasan.yard.sim.SpeedMode

/**
 * Five stick axes after the default byte map.
 * Left Y is up/down. Left X rotates. Right Y is forward/back. Right X is sideways.
 * Positive is up, right, or forward. The Axis sheet can flip a wrong guess.
 */
data class Axes(
    val leftX: Float,
    val leftY: Float,
    val rightX: Float,
    val rightY: Float,
    val wheel: Float,
) {
    companion object {
        fun center() = Axes(0f, 0f, 0f, 0f, 0f)
    }
}

object StickFrame {
    private const val CENTER = 1024
    private const val SPAN = 660f
    private const val MODE_MASK = 0x3000
    private const val MODE_SPORT = 0x0000
    private const val MODE_NORMAL = 0x1000
    private const val MODE_CINE = 0x2000
    private const val RETURN_HOME = 0x0080

    /**
     * Default map from the public reader: right horizontal at 13, right vertical at 16,
     * left vertical at 19, left horizontal at 22, wheel at 25. Those labels disagreed
     * with themselves, so this is a starting guess, not a measured stick.
     */
    fun parse(frame: ByteArray): Axes? {
        if (frame.size != 38) return null
        return Axes(
            rightX = norm(u16(frame, 13)),
            rightY = norm(u16(frame, 16)),
            leftY = norm(u16(frame, 19)),
            leftX = norm(u16(frame, 22)),
            wheel = norm(u16(frame, 25)),
        )
    }

    /** Big-endian word at bytes 28-29 of a 58-byte button reply, when one arrives. */
    fun buttonWord(frame: ByteArray): Int? {
        if (frame.size != 58) return null
        return ((frame[28].toInt() and 0xFF) shl 8) or (frame[29].toInt() and 0xFF)
    }

    /**
     * Flight-mode switch inside the button word above.
     * Bits 12-13 only: 0 Sport, 1 Normal, 2 Cine. Other bits are other buttons.
     * 3 is not a mode, and a stick frame is not this reply.
     */
    fun flightMode(frame: ByteArray): SpeedMode? {
        val word = buttonReplyWord(frame) ?: return null
        return when (word and MODE_MASK) {
            MODE_SPORT -> SpeedMode.SPORT
            MODE_NORMAL -> SpeedMode.NORMAL
            MODE_CINE -> SpeedMode.CINE
            else -> null
        }
    }

    /**
     * Return-to-home press in the same button word. This is the landing control.
     * Bit 0x0080 only. The mode bits are not this press.
     */
    fun returningHome(frame: ByteArray): Boolean? {
        val word = buttonReplyWord(frame) ?: return null
        return (word and RETURN_HOME) != 0
    }

    private fun buttonReplyWord(frame: ByteArray): Int? {
        if (frame.size != 58) return null
        if ((frame[10].toInt() and 0xFF) != Duml.BUTTON_POLL) return null
        return buttonWord(frame)
    }

    fun reply(rightX: Int, rightY: Int, leftY: Int, leftX: Int, wheel: Int): ByteArray {
        val payload = ByteArray(25)
        fun put(frameOffset: Int, value: Int) {
            val index = frameOffset - 11
            payload[index] = (value and 0xFF).toByte()
            payload[index + 1] = ((value ushr 8) and 0xFF).toByte()
        }
        put(13, rightX)
        put(16, rightY)
        put(19, leftY)
        put(22, leftX)
        put(25, wheel)
        return Duml.encode(0x06, 0x0A, Duml.CMD_TYPE, Duml.CMD_SET, Duml.STICK_POLL, payload, sequence = 1)
    }

    private fun u16(frame: ByteArray, offset: Int): Int {
        return (frame[offset].toInt() and 0xFF) or ((frame[offset + 1].toInt() and 0xFF) shl 8)
    }

    private fun norm(raw: Int): Float {
        return ((raw - CENTER) / SPAN).coerceIn(-1f, 1f)
    }
}
