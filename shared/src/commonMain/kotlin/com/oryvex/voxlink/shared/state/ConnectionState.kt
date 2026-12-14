package com.oryvex.voxlink.shared.state

import com.oryvex.voxlink.shared.protocol.TransportMode

sealed class ConnectionState {
    data object Disconnected : ConnectionState()
    data object Listening : ConnectionState()
    data object Connecting : ConnectionState()
    data class Streaming(
        val remoteEndpoint: String,
        val transportMode: TransportMode
    ) : ConnectionState()
    data class Error(val message: String) : ConnectionState()

    val isActive: Boolean
        get() = this is Streaming || this is Listening || this is Connecting
}

data class StreamTelemetry(
    val rmsDb: Float = -60.0f,
    val peakDb: Float = -60.0f,
    val gateOpen: Boolean = false,
    val latencyMs: Float = 0.0f,
    val jitterMs: Float = 0.0f,
    val packetLossPercent: Float = 0.0f,
    val packetsReceived: Long = 0L,
    val packetsLost: Long = 0L,
    val bufferDepthMs: Int = 0,
    val bitrateKbps: Int = 0,
    val waveformBars: List<Float> = List(24) { 0f }
)
