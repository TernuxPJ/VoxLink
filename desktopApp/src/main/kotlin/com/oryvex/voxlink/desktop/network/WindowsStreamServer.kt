package com.oryvex.voxlink.desktop.network

import com.oryvex.voxlink.desktop.audio.AudioOutputDevice
import com.oryvex.voxlink.desktop.audio.WindowsAudioOutput
import com.oryvex.voxlink.shared.BuildVersion
import com.oryvex.voxlink.shared.audio.DspProcessor
import com.oryvex.voxlink.shared.audio.JitterBuffer
import com.oryvex.voxlink.shared.network.DiscoveryPayloadCodec
import com.oryvex.voxlink.shared.network.NetworkConstants
import com.oryvex.voxlink.shared.protocol.AudioControlState
import com.oryvex.voxlink.shared.protocol.LatencyMode
import com.oryvex.voxlink.shared.protocol.PacketType
import com.oryvex.voxlink.shared.protocol.SampleRate
import com.oryvex.voxlink.shared.protocol.TransportMode
import com.oryvex.voxlink.shared.protocol.VoxPacket
import com.oryvex.voxlink.shared.protocol.VoxPacketCodec
import com.oryvex.voxlink.shared.state.ConnectionState
import com.oryvex.voxlink.shared.state.StreamTelemetry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.DataInputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.StandardSocketOptions
import java.nio.ByteBuffer
import java.nio.channels.DatagramChannel
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel
import java.util.concurrent.atomic.AtomicLong

/**
 * Windows Receiver Server:
 *  - UDP NIO Audio Receiver (port 47820) + PING/PONG RTT echo
 *  - UDP NIO LAN Discovery Responder (port 47822)
 *  - TCP NIO USB/ADB Receiver (port 47821)
 *  - Feeds incoming PCM frames into [JitterBuffer] and drains them to [WindowsAudioOutput]
 */
class WindowsStreamServer {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jitterBuffer = JitterBuffer(LatencyMode.BALANCED)
    private val dsp = DspProcessor(barCount = 24)
    private val audioOutput = WindowsAudioOutput()

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _controlState = MutableStateFlow(AudioControlState())
    val controlState: StateFlow<AudioControlState> = _controlState.asStateFlow()

    private val _telemetry = MutableStateFlow(StreamTelemetry())
    val telemetry: StateFlow<StreamTelemetry> = _telemetry.asStateFlow()

    private val _outputDevices = MutableStateFlow(WindowsAudioOutput.enumerateOutputDevices())
    val outputDevices: StateFlow<List<AudioOutputDevice>> = _outputDevices.asStateFlow()

    private val _selectedDevice = MutableStateFlow(_outputDevices.value.first())
    val selectedDevice: StateFlow<AudioOutputDevice> = _selectedDevice.asStateFlow()

    private val _localLanIps = MutableStateFlow(resolveLanIpv4Addresses())
    val localLanIps: StateFlow<List<String>> = _localLanIps.asStateFlow()

    private val lastPacketAtMs = AtomicLong(0L)
    private var udpChannel: DatagramChannel? = null
    private var discoveryChannel: DatagramChannel? = null
    private var tcpServerChannel: ServerSocketChannel? = null

    private var serverJobs = mutableListOf<Job>()

    fun refreshDevicesAndNetwork() {
        val refreshed = WindowsAudioOutput.enumerateOutputDevices()
        _outputDevices.value = refreshed
        val currentId = _selectedDevice.value.id
        _selectedDevice.value = refreshed.firstOrNull { it.id == currentId } ?: refreshed.first()
        _localLanIps.value = resolveLanIpv4Addresses()
    }

    fun selectOutputDevice(device: AudioOutputDevice) {
        _selectedDevice.value = device
        if (_connectionState.value.isActive) {
            runCatching {
                val ctrl = _controlState.value
                audioOutput.open(device, ctrl.sampleRate, ctrl.latencyMode)
            }
        }
    }

    fun updateControl(transform: (AudioControlState) -> AudioControlState) {
        val prev = _controlState.value
        val next = transform(prev)
        _controlState.value = next
        if (prev.latencyMode != next.latencyMode) {
            jitterBuffer.configure(next.latencyMode)
        }
        if ((prev.sampleRate != next.sampleRate || prev.latencyMode != next.latencyMode) &&
            _connectionState.value.isActive
        ) {
            runCatching {
                audioOutput.open(_selectedDevice.value, next.sampleRate, next.latencyMode)
            }
        }
    }

    fun start(
        udpPort: Int = NetworkConstants.DEFAULT_UDP_AUDIO_PORT,
        tcpPort: Int = NetworkConstants.DEFAULT_TCP_USB_PORT
    ) {
        stop()
        jitterBuffer.reset()
        jitterBuffer.configure(_controlState.value.latencyMode)
        lastPacketAtMs.set(0L)

        try {
            val ctrl = _controlState.value
            audioOutput.open(_selectedDevice.value, ctrl.sampleRate, ctrl.latencyMode)
            _connectionState.value = ConnectionState.Listening

            serverJobs += scope.launch { runDiscoveryResponder(udpPort) }
            serverJobs += scope.launch { runUdpReceiver(udpPort) }
            serverJobs += scope.launch { runTcpReceiver(tcpPort) }
            serverJobs += scope.launch { runAudioPlaybackLoop() }
            serverJobs += scope.launch { runWatchdogLoop() }
        } catch (e: Exception) {
            stop()
            _connectionState.value = ConnectionState.Error(e.message ?: "Failed to start receiver")
        }
    }

    fun stop() {
        serverJobs.forEach { it.cancel() }
        serverJobs.clear()
        runCatching { udpChannel?.close() }
        runCatching { discoveryChannel?.close() }
        runCatching { tcpServerChannel?.close() }
        udpChannel = null
        discoveryChannel = null
        tcpServerChannel = null
        audioOutput.close()
        jitterBuffer.reset()
        _telemetry.value = StreamTelemetry()
        _connectionState.value = ConnectionState.Disconnected
    }

    fun shutdown() {
        stop()
        scope.cancel()
    }

    private suspend fun runDiscoveryResponder(audioPort: Int) {
        val channel = DatagramChannel.open()
        discoveryChannel = channel
        try {
            channel.setOption(StandardSocketOptions.SO_REUSEADDR, true)
            channel.bind(InetSocketAddress(NetworkConstants.DISCOVERY_PORT))
            val hostName = runCatching { InetAddress.getLocalHost().hostName }.getOrDefault("Windows PC")
            val buf = ByteBuffer.allocate(512)

            while (scope.isActive) {
                buf.clear()
                val sender = channel.receive(buf) as? InetSocketAddress ?: continue
                buf.flip()
                val bytes = ByteArray(buf.remaining())
                buf.get(bytes)
                val pkt = VoxPacketCodec.decode(bytes)
                if (pkt?.type == PacketType.DISCOVER_REQ) {
                    val payload = DiscoveryPayloadCodec.encodeResponse(
                        hostName = hostName,
                        audioPort = audioPort,
                        versionName = BuildVersion.VERSION_NAME
                    )
                    val resp = VoxPacket(
                        type = PacketType.DISCOVER_RESP,
                        timestampMicros = System.nanoTime() / 1_000L,
                        payload = payload
                    )
                    channel.send(ByteBuffer.wrap(VoxPacketCodec.encode(resp)), sender)
                }
            }
        } catch (_: CancellationException) {
            // Normal stop
        } catch (_: Exception) {
            // Channel closed
        } finally {
            runCatching { channel.close() }
        }
    }

    private suspend fun runUdpReceiver(udpPort: Int) {
        val channel = DatagramChannel.open()
        udpChannel = channel
        try {
            channel.setOption(StandardSocketOptions.SO_REUSEADDR, true)
            channel.setOption(StandardSocketOptions.SO_RCVBUF, 131072)
            channel.bind(InetSocketAddress(udpPort))
            val buf = ByteBuffer.allocate(VoxPacket.HEADER_SIZE + VoxPacket.MAX_PAYLOAD_SIZE)

            while (scope.isActive) {
                buf.clear()
                val sender = channel.receive(buf) as? InetSocketAddress ?: continue
                buf.flip()
                val bytes = ByteArray(buf.remaining())
                buf.get(bytes)
                val packet = VoxPacketCodec.decode(bytes) ?: continue
                val endpoint = "${sender.address.hostAddress}:${sender.port}"

                when (packet.type) {
                    PacketType.AUDIO_PCM -> {
                        handleIncomingAudio(packet, endpoint, TransportMode.WIFI_UDP)
                    }

                    PacketType.PING -> {
                        val pong = VoxPacket(
                            type = PacketType.PONG,
                            timestampMicros = packet.timestampMicros,
                            sampleRateHz = packet.sampleRateHz
                        )
                        channel.send(ByteBuffer.wrap(VoxPacketCodec.encode(pong)), sender)
                    }

                    PacketType.BYE -> {
                        jitterBuffer.reset()
                        _connectionState.value = ConnectionState.Listening
                        _telemetry.value = StreamTelemetry()
                    }

                    else -> Unit
                }
            }
        } catch (_: CancellationException) {
            // Normal stop
        } catch (_: Exception) {
            // Closed
        } finally {
            runCatching { channel.close() }
        }
    }

    private suspend fun runTcpReceiver(tcpPort: Int) {
        val server = ServerSocketChannel.open()
        tcpServerChannel = server
        try {
            server.setOption(StandardSocketOptions.SO_REUSEADDR, true)
            server.bind(InetSocketAddress(tcpPort))

            while (scope.isActive) {
                val client: SocketChannel = server.accept() ?: continue
                client.setOption(StandardSocketOptions.TCP_NODELAY, true)
                scope.launch { handleTcpClient(client) }
            }
        } catch (_: CancellationException) {
            // Normal stop
        } catch (_: Exception) {
            // Closed
        } finally {
            runCatching { server.close() }
        }
    }

    private fun handleTcpClient(client: SocketChannel) {
        val remote = (client.remoteAddress as? InetSocketAddress)?.let {
            "${it.address.hostAddress}:${it.port}"
        } ?: "USB-ADB"

        try {
            val input = DataInputStream(client.socket().getInputStream())
            while (scope.isActive && client.isConnected) {
                val frameLen = input.readInt()
                if (frameLen < VoxPacket.HEADER_SIZE || frameLen > VoxPacket.HEADER_SIZE + VoxPacket.MAX_PAYLOAD_SIZE) {
                    break
                }
                val raw = ByteArray(frameLen)
                input.readFully(raw)
                val packet = VoxPacketCodec.decode(raw) ?: continue

                when (packet.type) {
                    PacketType.AUDIO_PCM -> {
                        handleIncomingAudio(packet, remote, TransportMode.USB_ADB_TCP)
                    }

                    PacketType.PING -> {
                        val pong = VoxPacket(
                            type = PacketType.PONG,
                            timestampMicros = packet.timestampMicros,
                            sampleRateHz = packet.sampleRateHz
                        )
                        val framed = VoxPacketCodec.encodeLengthPrefixed(pong)
                        val outBuf = ByteBuffer.wrap(framed)
                        while (outBuf.hasRemaining()) {
                            client.write(outBuf)
                        }
                    }

                    PacketType.BYE -> {
                        jitterBuffer.reset()
                        _connectionState.value = ConnectionState.Listening
                        _telemetry.value = StreamTelemetry()
                        break
                    }

                    else -> Unit
                }
            }
        } catch (_: Exception) {
            // Client disconnected
        } finally {
            runCatching { client.close() }
        }
    }

    private fun handleIncomingAudio(packet: VoxPacket, endpoint: String, mode: TransportMode) {
        val nowMs = System.currentTimeMillis()
        lastPacketAtMs.set(nowMs)

        val incomingRate = SampleRate.fromHz(packet.sampleRateHz)
        if (_controlState.value.sampleRate != incomingRate) {
            _controlState.update { it.copy(sampleRate = incomingRate) }
            runCatching {
                audioOutput.open(_selectedDevice.value, incomingRate, _controlState.value.latencyMode)
            }
        }

        if (_connectionState.value !is ConnectionState.Streaming) {
            _connectionState.value = ConnectionState.Streaming(endpoint, mode)
        }

        jitterBuffer.offer(packet, System.nanoTime() / 1_000L)
    }

    private suspend fun runAudioPlaybackLoop() {
        while (scope.isActive) {
            val ctrl = _controlState.value
            val packet = jitterBuffer.poll()
            if (packet == null) {
                delay(3)
                continue
            }

            val pcm = packet.payload.copyOf()
            val effectiveMute = ctrl.muted || packet.isMuted
            val metrics = dsp.processPcm16LeInPlace(
                pcmBytes = pcm,
                length = pcm.size,
                gainDb = ctrl.gainDb,
                noiseGateDb = ctrl.noiseGateDb,
                muted = effectiveMute
            )

            audioOutput.writePcm(pcm, 0, pcm.size)

            val stats = jitterBuffer.snapshotStats()
            val bitrateKbps = (packet.sampleRateHz * 16) / 1000
            _telemetry.value = StreamTelemetry(
                rmsDb = metrics.rmsDb,
                peakDb = metrics.peakDb,
                gateOpen = metrics.gateOpen,
                latencyMs = stats.bufferDepthMs.toFloat() + stats.jitterMs,
                jitterMs = stats.jitterMs,
                packetLossPercent = stats.packetLossPercent,
                packetsReceived = stats.packetsReceived,
                packetsLost = stats.packetsLost,
                bufferDepthMs = stats.bufferDepthMs,
                bitrateKbps = bitrateKbps,
                waveformBars = metrics.waveformBars
            )
        }
    }

    private suspend fun runWatchdogLoop() {
        while (scope.isActive) {
            delay(1000)
            val last = lastPacketAtMs.get()
            if (_connectionState.value is ConnectionState.Streaming &&
                last > 0L &&
                System.currentTimeMillis() - last > NetworkConstants.CLIENT_TIMEOUT_MS
            ) {
                jitterBuffer.reset()
                _connectionState.value = ConnectionState.Listening
                _telemetry.value = StreamTelemetry()
            }
        }
    }

    companion object {
        fun resolveLanIpv4Addresses(): List<String> {
            val results = mutableListOf<String>()
            runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
                while (interfaces.hasMoreElements()) {
                    val iface = interfaces.nextElement()
                    if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                    val addrs = iface.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                            addr.hostAddress?.let { results += it }
                        }
                    }
                }
            }
            return results.ifEmpty { listOf("127.0.0.1") }
        }
    }
}
