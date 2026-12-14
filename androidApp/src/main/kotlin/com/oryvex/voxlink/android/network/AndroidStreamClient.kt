package com.oryvex.voxlink.android.network

import com.oryvex.voxlink.shared.network.DiscoveredHost
import com.oryvex.voxlink.shared.network.DiscoveryPayloadCodec
import com.oryvex.voxlink.shared.network.NetworkConstants
import com.oryvex.voxlink.shared.protocol.PacketType
import com.oryvex.voxlink.shared.protocol.TransportMode
import com.oryvex.voxlink.shared.protocol.VoxPacket
import com.oryvex.voxlink.shared.protocol.VoxPacketCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.StandardSocketOptions
import java.nio.ByteBuffer
import java.nio.channels.DatagramChannel
import java.nio.channels.SocketChannel
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Raw Java NIO low-latency network transport for Android sender.
 * Supports:
 *  - Wi-Fi LAN UDP streaming + broadcast auto-discovery
 *  - USB ADB TCP loopback streaming (127.0.0.1:47821 via `adb reverse tcp:47821 tcp:47821`)
 */
class AndroidStreamClient {

    private var udpChannel: DatagramChannel? = null
    private var udpTarget: InetSocketAddress? = null
    private var tcpChannel: SocketChannel? = null
    private var activeMode: TransportMode = TransportMode.WIFI_UDP

    private val sequenceCounter = AtomicInteger(0)
    private val lastRttMs = AtomicReference(0.0f)

    val currentRttMs: Float get() = lastRttMs.get()

    suspend fun connect(
        mode: TransportMode,
        host: String,
        port: Int
    ) = withContext(Dispatchers.IO) {
        close()
        activeMode = mode
        sequenceCounter.set(0)
        lastRttMs.set(0.0f)

        when (mode) {
            TransportMode.WIFI_UDP -> {
                val channel = DatagramChannel.open()
                channel.configureBlocking(false)
                channel.setOption(StandardSocketOptions.SO_SNDBUF, 65536)
                channel.setOption(StandardSocketOptions.SO_RCVBUF, 32768)
                channel.bind(null)
                udpChannel = channel
                udpTarget = InetSocketAddress(InetAddress.getByName(host), port)
            }

            TransportMode.USB_ADB_TCP -> {
                val targetHost = host.ifBlank { NetworkConstants.LOOPBACK_HOST }
                val channel = SocketChannel.open()
                channel.configureBlocking(true)
                channel.setOption(StandardSocketOptions.TCP_NODELAY, true)
                channel.setOption(StandardSocketOptions.SO_SNDBUF, 65536)
                channel.socket().connect(InetSocketAddress(targetHost, port), 3500)
                channel.socket().soTimeout = 100
                tcpChannel = channel
            }
        }
    }

    fun sendAudioFrame(pcmFrame: ByteArray, sampleRateHz: Int, muted: Boolean) {
        val seq = sequenceCounter.getAndIncrement().toUInt()
        val flags: Byte = if (muted) VoxPacket.FLAG_MUTED.toByte() else 0
        val packet = VoxPacket(
            type = PacketType.AUDIO_PCM,
            flags = flags,
            sequence = seq,
            timestampMicros = System.nanoTime() / 1_000L,
            sampleRateHz = sampleRateHz,
            payload = pcmFrame
        )
        sendPacket(packet)
    }

    fun sendPing(sampleRateHz: Int) {
        val packet = VoxPacket(
            type = PacketType.PING,
            timestampMicros = System.nanoTime() / 1_000L,
            sampleRateHz = sampleRateHz
        )
        sendPacket(packet)
    }

    fun pollPong() {
        val nowMicros = System.nanoTime() / 1_000L
        when (activeMode) {
            TransportMode.WIFI_UDP -> {
                val channel = udpChannel ?: return
                val buf = ByteBuffer.allocate(256)
                while (true) {
                    buf.clear()
                    val sender = runCatching { channel.receive(buf) }.getOrNull() ?: break
                    if (sender != null && buf.position() >= VoxPacket.HEADER_SIZE) {
                        buf.flip()
                        val bytes = ByteArray(buf.remaining())
                        buf.get(bytes)
                        val pkt = VoxPacketCodec.decode(bytes)
                        if (pkt?.type == PacketType.PONG) {
                            val rtt = ((nowMicros - pkt.timestampMicros) / 1000.0f).coerceIn(0f, 999f)
                            lastRttMs.set(rtt)
                        }
                    }
                }
            }

            TransportMode.USB_ADB_TCP -> {
                val channel = tcpChannel ?: return
                if (!channel.isConnected) return
                runCatching {
                    val input = channel.socket().getInputStream()
                    if (input.available() >= 4 + VoxPacket.HEADER_SIZE) {
                        val lenBytes = ByteArray(4)
                        if (input.read(lenBytes) == 4) {
                            val frameLen = VoxPacketCodec.readIntBE(lenBytes, 0)
                            if (frameLen in VoxPacket.HEADER_SIZE..1024) {
                                val raw = ByteArray(frameLen)
                                var readTotal = 0
                                while (readTotal < frameLen) {
                                    val r = input.read(raw, readTotal, frameLen - readTotal)
                                    if (r <= 0) break
                                    readTotal += r
                                }
                                val pkt = VoxPacketCodec.decode(raw, readTotal)
                                if (pkt?.type == PacketType.PONG) {
                                    val rtt = ((nowMicros - pkt.timestampMicros) / 1000.0f).coerceIn(0f, 999f)
                                    lastRttMs.set(rtt)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fun sendBye() {
        runCatching {
            sendPacket(
                VoxPacket(
                    type = PacketType.BYE,
                    timestampMicros = System.nanoTime() / 1_000L
                )
            )
        }
    }

    private fun sendPacket(packet: VoxPacket) {
        when (activeMode) {
            TransportMode.WIFI_UDP -> {
                val channel = udpChannel ?: return
                val target = udpTarget ?: return
                val encoded = VoxPacketCodec.encode(packet)
                channel.send(ByteBuffer.wrap(encoded), target)
            }

            TransportMode.USB_ADB_TCP -> {
                val channel = tcpChannel ?: return
                if (!channel.isConnected) return
                val framed = VoxPacketCodec.encodeLengthPrefixed(packet)
                val buf = ByteBuffer.wrap(framed)
                while (buf.hasRemaining()) {
                    channel.write(buf)
                }
            }
        }
    }

    fun close() {
        runCatching { udpChannel?.close() }
        runCatching { tcpChannel?.close() }
        udpChannel = null
        udpTarget = null
        tcpChannel = null
    }

    companion object {
        /**
         * Broadcasts a LAN UDP discovery probe and collects responding Windows VoxLink receivers.
         */
        suspend fun discoverLanHosts(timeoutMs: Long = 1200L): List<DiscoveredHost> =
            withContext(Dispatchers.IO) {
                val found = LinkedHashMap<String, DiscoveredHost>()
                val channel = DatagramChannel.open()
                try {
                    channel.configureBlocking(false)
                    channel.setOption(StandardSocketOptions.SO_BROADCAST, true)
                    channel.bind(null)

                    val reqPacket = VoxPacket(
                        type = PacketType.DISCOVER_REQ,
                        timestampMicros = System.nanoTime() / 1_000L,
                        payload = NetworkConstants.DISCOVERY_MAGIC.encodeToByteArray()
                    )
                    val encoded = VoxPacketCodec.encode(reqPacket)
                    val broadcastAddr = InetSocketAddress(
                        InetAddress.getByName("255.255.255.255"),
                        NetworkConstants.DISCOVERY_PORT
                    )

                    // Send two quick probes to handle Wi-Fi multicast/broadcast loss
                    repeat(2) {
                        runCatching { channel.send(ByteBuffer.wrap(encoded), broadcastAddr) }
                    }

                    val deadline = System.currentTimeMillis() + timeoutMs
                    val recvBuf = ByteBuffer.allocate(512)
                    while (System.currentTimeMillis() < deadline) {
                        recvBuf.clear()
                        val remote = channel.receive(recvBuf) as? InetSocketAddress
                        if (remote != null) {
                            recvBuf.flip()
                            val bytes = ByteArray(recvBuf.remaining())
                            recvBuf.get(bytes)
                            val packet = VoxPacketCodec.decode(bytes)
                            if (packet?.type == PacketType.DISCOVER_RESP) {
                                val senderIp = remote.address.hostAddress ?: continue
                                val host = DiscoveryPayloadCodec.decodeResponse(
                                    payload = packet.payload,
                                    senderIp = senderIp,
                                    nowMs = System.currentTimeMillis()
                                )
                                if (host != null) {
                                    found[senderIp] = host
                                }
                            }
                        } else {
                            Thread.sleep(30)
                        }
                    }
                } finally {
                    runCatching { channel.close() }
                }
                found.values.toList()
            }
    }
}
