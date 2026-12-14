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
 * Manages Windows audio output routing via javax.sound.sampled.SourceDataLine
 * with low-latency buffer tuning and automatic VB-Cable / Virtual Audio Cable detection.
 */
class WindowsAudioOutput {

    private var activeLine: SourceDataLine? = null
    private var activeSampleRateHz: Int = -1
    private var activeDeviceId: String = ""
    private var activeLatencyMode: LatencyMode = LatencyMode.BALANCED

    @Synchronized
    fun open(device: AudioOutputDevice, sampleRate: SampleRate, latencyMode: LatencyMode) {
        if (activeLine != null &&
            activeLine?.isOpen == true &&
            activeSampleRateHz == sampleRate.hz &&
            activeDeviceId == device.id &&
            activeLatencyMode == latencyMode
        ) {
            return
        }

        close()

        val format = AudioFormat(
            AudioFormat.Encoding.PCM_SIGNED,
            sampleRate.hz.toFloat(),
            16,
            1,
            2,
            sampleRate.hz.toFloat(),
            false // Little-endian PCM16
        )

        val lineInfo = DataLine.Info(SourceDataLine::class.java, format)
        val line: SourceDataLine = if (device.mixerInfo != null) {
            val mixer = AudioSystem.getMixer(device.mixerInfo)
            mixer.getLine(lineInfo) as SourceDataLine
        } else {
            AudioSystem.getLine(lineInfo) as SourceDataLine
        }

        // Low-latency ring buffer sized to match the selected latency mode
        val bufferFrames = (latencyMode.targetBufferFrames + 2).coerceAtLeast(3)
        val bufferBytes = sampleRate.bytesPerFrame(latencyMode.frameDurationMs) * bufferFrames

        line.open(format, bufferBytes)
        line.start()

        activeLine = line
        activeSampleRateHz = sampleRate.hz
        activeDeviceId = device.id
        activeLatencyMode = latencyMode
    }

    @Synchronized
    fun writePcm(pcmBytes: ByteArray, offset: Int = 0, length: Int = pcmBytes.size) {
        val line = activeLine ?: return
        if (!line.isOpen) return
        line.write(pcmBytes, offset, length)
    }

    @Synchronized
    fun flush() {
        runCatching { activeLine?.flush() }
    }

    @Synchronized
    fun close() {
        val line = activeLine
        activeLine = null
        activeSampleRateHz = -1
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
            val testFormat = AudioFormat(48_000f, 16, 1, true, false)
            val lineInfo = DataLine.Info(SourceDataLine::class.java, testFormat)
            val devices = mutableListOf<AudioOutputDevice>()

            val mixers = AudioSystem.getMixerInfo()
            mixers.forEachIndexed { idx, info ->
                val mixer = runCatching { AudioSystem.getMixer(info) }.getOrNull() ?: return@forEachIndexed
                if (mixer.isLineSupported(lineInfo)) {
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
