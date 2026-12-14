package com.oryvex.voxlink.shared.protocol

/**
 * Fixed 24-byte big-endian binary header followed by raw 16-bit signed little-endian PCM payload.
 *
 * Layout:
 *  [0..1]   Magic bytes: 0x56 ('V'), 0x58 ('X')
 *  [2]      Protocol version: 0x01
 *  [3]      Packet type (see [PacketType])
 *  [4]      Flags bitmask (bit 0 = muted)
 *  [5]      Reserved (0x00)
 *  [6..9]   Sequence number (UInt, big-endian)
 *  [10..17] Sender monotonic timestamp in microseconds (Long, big-endian)
 *  [18..21] Sample rate in Hz (Int, big-endian)
 *  [22..23] Payload byte length (UShort, big-endian)
 *  [24..]   Payload bytes
 */
enum class PacketType(val code: Byte) {
    AUDIO_PCM(0x01),
    PING(0x02),
    PONG(0x03),
    DISCOVER_REQ(0x04),
    DISCOVER_RESP(0x05),
    CONTROL_SYNC(0x06),
    BYE(0x07);

    companion object {
        fun fromCode(code: Byte): PacketType? = entries.firstOrNull { it.code == code }
    }
}

data class VoxPacket(
    val type: PacketType,
    val flags: Byte = 0,
    val sequence: UInt = 0u,
    val timestampMicros: Long = 0L,
    val sampleRateHz: Int = SampleRate.RATE_48K.hz,
    val payload: ByteArray = ByteArray(0)
) {
    val isMuted: Boolean get() = (flags.toInt() and FLAG_MUTED) != 0

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is VoxPacket) return false
        return type == other.type &&
            flags == other.flags &&
            sequence == other.sequence &&
            timestampMicros == other.timestampMicros &&
            sampleRateHz == other.sampleRateHz &&
            payload.contentEquals(other.payload)
    }

    override fun hashCode(): Int {
        var result = type.hashCode()
        result = 31 * result + flags.toInt()
        result = 31 * result + sequence.hashCode()
        result = 31 * result + timestampMicros.hashCode()
        result = 31 * result + sampleRateHz
        result = 31 * result + payload.contentHashCode()
        return result
    }

    companion object {
        const val MAGIC_0: Byte = 0x56 // 'V'
        const val MAGIC_1: Byte = 0x58 // 'X'
        const val PROTOCOL_VERSION: Byte = 0x01
        const val HEADER_SIZE: Int = 24
        const val MAX_PAYLOAD_SIZE: Int = 8192
        const val FLAG_MUTED: Int = 0x01
    }
}

object VoxPacketCodec {

    fun encode(packet: VoxPacket): ByteArray {
        val payloadLen = packet.payload.size
        require(payloadLen <= VoxPacket.MAX_PAYLOAD_SIZE) {
            "Payload length $payloadLen exceeds maximum ${VoxPacket.MAX_PAYLOAD_SIZE}"
        }
        val out = ByteArray(VoxPacket.HEADER_SIZE + payloadLen)
        out[0] = VoxPacket.MAGIC_0
        out[1] = VoxPacket.MAGIC_1
        out[2] = VoxPacket.PROTOCOL_VERSION
        out[3] = packet.type.code
        out[4] = packet.flags
        out[5] = 0x00

        putIntBE(out, 6, packet.sequence.toInt())
        putLongBE(out, 10, packet.timestampMicros)
        putIntBE(out, 18, packet.sampleRateHz)
        out[22] = ((payloadLen ushr 8) and 0xFF).toByte()
        out[23] = (payloadLen and 0xFF).toByte()

        if (payloadLen > 0) {
            packet.payload.copyInto(out, destinationOffset = VoxPacket.HEADER_SIZE)
        }
        return out
    }

    fun decode(buffer: ByteArray, length: Int = buffer.size): VoxPacket? {
        if (length < VoxPacket.HEADER_SIZE) return null
        if (buffer[0] != VoxPacket.MAGIC_0 || buffer[1] != VoxPacket.MAGIC_1) return null
        if (buffer[2] != VoxPacket.PROTOCOL_VERSION) return null
        val type = PacketType.fromCode(buffer[3]) ?: return null

        val flags = buffer[4]
        val sequence = getIntBE(buffer, 6).toUInt()
        val timestampMicros = getLongBE(buffer, 10)
        val sampleRateHz = getIntBE(buffer, 18)
        val payloadLen = ((buffer[22].toInt() and 0xFF) shl 8) or (buffer[23].toInt() and 0xFF)

        if (payloadLen > VoxPacket.MAX_PAYLOAD_SIZE) return null
        if (VoxPacket.HEADER_SIZE + payloadLen > length) return null

        val payload = if (payloadLen > 0) {
            buffer.copyOfRange(VoxPacket.HEADER_SIZE, VoxPacket.HEADER_SIZE + payloadLen)
        } else {
            ByteArray(0)
        }

        return VoxPacket(
            type = type,
            flags = flags,
            sequence = sequence,
            timestampMicros = timestampMicros,
            sampleRateHz = sampleRateHz,
            payload = payload
        )
    }

    /**
     * Wraps a packet with a 4-byte big-endian frame length prefix for TCP/ADB stream transport.
     */
    fun encodeLengthPrefixed(packet: VoxPacket): ByteArray {
        val raw = encode(packet)
        val framed = ByteArray(4 + raw.size)
        putIntBE(framed, 0, raw.size)
        raw.copyInto(framed, destinationOffset = 4)
        return framed
    }

    fun readIntBE(buffer: ByteArray, offset: Int): Int = getIntBE(buffer, offset)

    private fun putIntBE(dst: ByteArray, offset: Int, value: Int) {
        dst[offset] = ((value ushr 24) and 0xFF).toByte()
        dst[offset + 1] = ((value ushr 16) and 0xFF).toByte()
        dst[offset + 2] = ((value ushr 8) and 0xFF).toByte()
        dst[offset + 3] = (value and 0xFF).toByte()
    }

    private fun getIntBE(src: ByteArray, offset: Int): Int {
        return ((src[offset].toInt() and 0xFF) shl 24) or
            ((src[offset + 1].toInt() and 0xFF) shl 16) or
            ((src[offset + 2].toInt() and 0xFF) shl 8) or
            (src[offset + 3].toInt() and 0xFF)
    }

    private fun putLongBE(dst: ByteArray, offset: Int, value: Long) {
        for (i in 0 until 8) {
            dst[offset + i] = ((value ushr (56 - i * 8)) and 0xFFL).toByte()
        }
    }

    private fun getLongBE(src: ByteArray, offset: Int): Long {
        var result = 0L
        for (i in 0 until 8) {
            result = (result shl 8) or (src[offset + i].toLong() and 0xFFL)
        }
        return result
    }
}
