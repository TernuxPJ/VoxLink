package com.oryvex.voxlink.shared.protocol

enum class SampleRate(val hz: Int, val label: String) {
    RATE_16K(16_000, "16 kHz"),
    RATE_44_1K(44_100, "44.1 kHz"),
    RATE_48K(48_000, "48 kHz");

    /**
     * Number of 16-bit mono samples per 10 ms frame.
     */
    fun samplesPerFrame(frameDurationMs: Int): Int = (hz * frameDurationMs) / 1000

    /**
     * Number of PCM bytes per frame (16-bit signed mono = 2 bytes per sample).
     */
    fun bytesPerFrame(frameDurationMs: Int): Int = samplesPerFrame(frameDurationMs) * 2

    companion object {
        fun fromHz(hz: Int): SampleRate = entries.firstOrNull { it.hz == hz } ?: RATE_48K
    }
}

enum class LatencyMode(
    val label: String,
    val frameDurationMs: Int,
    val targetBufferFrames: Int,
    val maxBufferFrames: Int
) {
    ULTRA_LOW(
        label = "Ultra-Low",
        frameDurationMs = 10,
        targetBufferFrames = 2,
        maxBufferFrames = 6
    ),
    BALANCED(
        label = "Balanced",
        frameDurationMs = 10,
        targetBufferFrames = 4,
        maxBufferFrames = 12
    ),
    STABLE(
        label = "Stable",
        frameDurationMs = 20,
        targetBufferFrames = 4,
        maxBufferFrames = 12
    );

    val targetBufferMs: Int get() = frameDurationMs * targetBufferFrames
}

enum class TransportMode(val label: String) {
    WIFI_UDP("Wi-Fi LAN"),
    USB_ADB_TCP("USB (ADB)")
}

data class AudioControlState(
    val gainDb: Float = 0.0f,
    val muted: Boolean = false,
    val noiseGateDb: Float = -55.0f,
    val sampleRate: SampleRate = SampleRate.RATE_48K,
    val latencyMode: LatencyMode = LatencyMode.BALANCED,
    val useUnprocessedSource: Boolean = false
)
