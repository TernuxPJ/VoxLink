package com.oryvex.voxlink.desktop.audio

import com.oryvex.voxlink.shared.protocol.LatencyMode
import com.oryvex.voxlink.shared.protocol.SampleRate
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.Mixer
import javax.sound.sampled.SourceDataLine

data class AudioOutputDevice(
    val id: String,
    val name: String,
    val description: String,
    val isVirtualCable: Boolean,
    val mixerInfo: Mixer.Info?
)

/**
 * Manages Windows audio output routing via javax.sound.sampled.SourceDataLine.
 * - Uses Stereo (2-channel) 16-bit PCM by default (with automatic Mono fallback) so
 *   VB-Audio Virtual Cable (CABLE Input) and all Windows WASAPI/DirectSound devices work reliably.
 * - Non-deadlocking close(): writePcm() does not hold a monitor lock shared with close(),
 *   preventing UI freezes when starting/stopping or switching devices.
 */
class WindowsAudioOutput {

    private val lifecycleLock = Any()

    @Volatile
    private var activeLine: SourceDataLine? = null

    @Volatile
    private var activeChannels: Int = 2

    private var activeSampleRateHz: Int = -1
    private var activeDeviceId: String = ""
    private var activeLatencyMode: LatencyMode = LatencyMode.BALANCED

    private var stereoScratch = ByteArray(0)

    fun open(device: AudioOutputDevice, sampleRate: SampleRate, latencyMode: LatencyMode) {
        synchronized(lifecycleLock) {
            if (activeLine != null &&
                activeLine?.isOpen == true &&
                activeSampleRateHz == sampleRate.hz &&
                activeDeviceId == device.id &&
                activeLatencyMode == latencyMode
            ) {
                return
            }

            closeInternal()

            // Try Stereo (2ch) first for universal VB-Cable & Windows compatibility, fallback to Mono (1ch)
            val candidates = listOf(2, 1)
            var lastError: Throwable? = null

            for (channels in candidates) {
                val frameBytes = 2 * channels
                val format = AudioFormat(
                    AudioFormat.Encoding.PCM_SIGNED,
                    sampleRate.hz.toFloat(),
                    16,
                    channels,
                    frameBytes,
                    sampleRate.hz.toFloat(),
                    false // Little-endian PCM16
                )
                val lineInfo = DataLine.Info(SourceDataLine::class.java, format)
                try {
                    val line: SourceDataLine = if (device.mixerInfo != null) {
                        val mixer = AudioSystem.getMixer(device.mixerInfo)
                        if (!mixer.isLineSupported(lineInfo)) continue
                        mixer.getLine(lineInfo) as SourceDataLine
                    } else {
                        AudioSystem.getLine(lineInfo) as SourceDataLine
                    }

                    val bufferFrames = (latencyMode.targetBufferFrames + 2).coerceAtLeast(3)
                    val bufferBytes = sampleRate.bytesPerFrame(latencyMode.frameDurationMs) * channels * bufferFrames

                    line.open(format, bufferBytes)
                    line.start()

                    activeLine = line
                    activeChannels = channels
                    activeSampleRateHz = sampleRate.hz
                    activeDeviceId = device.id
                    activeLatencyMode = latencyMode
                    return
                } catch (t: Throwable) {
                    lastError = t
                }
            }

            throw IllegalStateException(
                "Could not open audio device '${device.name}' at ${sampleRate.hz} Hz: ${lastError?.message ?: "unsupported format"}",
                lastError
            )
        }
    }

    /**
     * Writes 16-bit signed little-endian MONO PCM bytes to the active line.
     * Automatically upmixes to Stereo (L=R) when the opened line is 2-channel.
     */
    fun writePcm(pcmBytes: ByteArray, offset: Int = 0, length: Int = pcmBytes.size) {
        val line = activeLine ?: return
        if (!line.isOpen) return
        val channels = activeChannels

        runCatching {
            if (channels == 2) {
                val stereoLen = length * 2
                if (stereoScratch.size < stereoLen) {
                    stereoScratch = ByteArray(stereoLen)
                }
                val dst = stereoScratch
                var srcIdx = offset
                var dstIdx = 0
                val end = offset + (length and 0x7FFFFFFE)
                while (srcIdx < end) {
                    val lo = pcmBytes[srcIdx]
                    val hi = pcmBytes[srcIdx + 1]
                    dst[dstIdx] = lo
                    dst[dstIdx + 1] = hi
                    dst[dstIdx + 2] = lo
                    dst[dstIdx + 3] = hi
                    srcIdx += 2
                    dstIdx += 4
                }
                line.write(dst, 0, dstIdx)
            } else {
                line.write(pcmBytes, offset, length)
            }
        }
    }

    fun flush() {
        runCatching { activeLine?.flush() }
    }

    fun close() {
        synchronized(lifecycleLock) {
            closeInternal()
        }
    }

    private fun closeInternal() {
        val line = activeLine
        activeLine = null
        activeSampleRateHz = -1
        activeDeviceId = ""
        if (line != null) {
            runCatching { line.stop() }
            runCatching { line.flush() }
            runCatching { line.close() }
        }
    }

    companion object {
        private val VIRTUAL_CABLE_KEYWORDS = listOf(
            "cable input",
            "vb-audio",
            "virtual audio",
            "voicemeeter",
            "virtual cable",
            "vac"
        )

        fun enumerateOutputDevices(): List<AudioOutputDevice> {
            val stereoFormat = AudioFormat(48_000f, 16, 2, true, false)
            val monoFormat = AudioFormat(48_000f, 16, 1, true, false)
            val stereoInfo = DataLine.Info(SourceDataLine::class.java, stereoFormat)
            val monoInfo = DataLine.Info(SourceDataLine::class.java, monoFormat)
            val devices = mutableListOf<AudioOutputDevice>()

            val mixers = AudioSystem.getMixerInfo()
            mixers.forEachIndexed { idx, info ->
                val mixer = runCatching { AudioSystem.getMixer(info) }.getOrNull() ?: return@forEachIndexed
                if (mixer.isLineSupported(stereoInfo) || mixer.isLineSupported(monoInfo)) {
                    val lower = "${info.name} ${info.description}".lowercase()
                    val isVirtual = VIRTUAL_CABLE_KEYWORDS.any { lower.contains(it) }
                    devices += AudioOutputDevice(
                        id = "${info.name}#$idx",
                        name = info.name.trim(),
                        description = info.description.trim(),
                        isVirtualCable = isVirtual,
                        mixerInfo = info
                    )
                }
            }

            // Place detected Virtual Audio Cable devices (e.g. VB-Cable) first for one-click routing
            val sorted = devices.sortedByDescending { it.isVirtualCable }
            return if (sorted.isNotEmpty()) {
                sorted
            } else {
                listOf(
                    AudioOutputDevice(
                        id = "default",
                        name = "System Default Audio Output",
                        description = "Default Windows playback line",
                        isVirtualCable = false,
                        mixerInfo = null
                    )
                )
            }
        }
    }
}
