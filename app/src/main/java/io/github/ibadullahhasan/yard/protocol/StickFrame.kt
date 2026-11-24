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
    private const val MODE_SPORT = 0x00
    private const val MODE_NORMAL = 0x10
    private const val MODE_CINE = 0x20
    private const val RETURN_HOME = 0x80

    /** Fn, byte 29. The same button word the public RC reader names "fn". */
    private const val FUNCTION = 0x02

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
     * Flight-mode switch is byte 28 of the button reply, not a stick channel.
     * 0x00 Sport, 0x10 Normal, 0x20 Cine. Any other value leaves the mode alone.
     */
    fun flightMode(frame: ByteArray): SpeedMode? {
        if (buttonReplyWord(frame) == null) return null
        return when (frame[28].toInt() and 0xFF) {
            MODE_SPORT -> SpeedMode.SPORT
            MODE_NORMAL -> SpeedMode.NORMAL
            MODE_CINE -> SpeedMode.CINE
            else -> null
        }
    }

    /**
     * Return-to-home press is bit 0x80 of byte 29. That is the landing control.
     * The mode byte next to it is not this press.
     */
    fun returningHome(frame: ByteArray): Boolean? {
        if (buttonReplyWord(frame) == null) return null
        return (frame[29].toInt() and RETURN_HOME) != 0
    }

    /** Fn press on byte 29. Null when this frame is not a button reply. */
    fun functionDown(frame: ByteArray): Boolean? = buttonBit(frame, FUNCTION)

    /**
     * Aircraft power is not a named bit on this reply. The same reader that names
     * Fn 0x02, photo/video 0x04, shutter 0x60, and return-to-home 0x80 says the
     * power button is not in the packet. A button frame is therefore not a power press.
     * Null when this frame is not a button reply.
     */
    fun powerDown(frame: ByteArray): Boolean? {
        if (buttonReplyWord(frame) == null) return null
        return false
    }

    private fun buttonBit(frame: ByteArray, mask: Int): Boolean? {
        if (buttonReplyWord(frame) == null) return null
        return (frame[29].toInt() and mask) != 0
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
