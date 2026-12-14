package com.oryvex.voxlink.shared.network

object NetworkConstants {
    const val DEFAULT_UDP_AUDIO_PORT: Int = 47820
    const val DEFAULT_TCP_USB_PORT: Int = 47821
    const val DISCOVERY_PORT: Int = 47822
    const val LOOPBACK_HOST: String = "127.0.0.1"
    const val PING_INTERVAL_MS: Long = 1000L
    const val CLIENT_TIMEOUT_MS: Long = 4000L
    const val DISCOVERY_MAGIC: String = "VOXLINK_DISCOVER_V1"
}

data class DiscoveredHost(
    val hostName: String,
    val ipAddress: String,
    val audioPort: Int,
    val versionName: String,
    val lastSeenMs: Long
)

object DiscoveryPayloadCodec {
    fun encodeResponse(hostName: String, audioPort: Int, versionName: String): ByteArray {
        val cleanHost = hostName.replace("|", "_").take(48)
        val cleanVer = versionName.replace("|", "_").take(24)
        return "${NetworkConstants.DISCOVERY_MAGIC}|$cleanHost|$audioPort|$cleanVer".encodeToByteArray()
    }

    fun decodeResponse(payload: ByteArray, senderIp: String, nowMs: Long): DiscoveredHost? {
        val text = payload.decodeToString()
        val parts = text.split("|")
        if (parts.size < 4 || parts[0] != NetworkConstants.DISCOVERY_MAGIC) return null
        val port = parts[2].toIntOrNull() ?: NetworkConstants.DEFAULT_UDP_AUDIO_PORT
        return DiscoveredHost(
            hostName = parts[1].ifBlank { "Windows PC" },
            ipAddress = senderIp,
            audioPort = port,
            versionName = parts[3],
            lastSeenMs = nowMs
        )
    }
}
