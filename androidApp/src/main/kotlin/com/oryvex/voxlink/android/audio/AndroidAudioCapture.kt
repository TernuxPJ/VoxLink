package com.oryvex.voxlink.android.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Process
import com.oryvex.voxlink.shared.audio.DspMetrics
import com.oryvex.voxlink.shared.audio.DspProcessor
import com.oryvex.voxlink.shared.protocol.AudioControlState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/**
 * Captures live mono 16-bit PCM microphone audio using Android's low-latency AudioRecord API,
 * applies real-time DSP (noise gate, gain/boost, soft limiter, mute), and delivers framed buffers.
 */
class AndroidAudioCapture {

    private val dsp = DspProcessor(barCount = 24)

    @SuppressLint("MissingPermission")
    suspend fun captureLoop(
        controlProvider: () -> AudioControlState,
        onFrameCaptured: suspend (pcmFrame: ByteArray, sampleRateHz: Int, muted: Boolean, metrics: DspMetrics) -> Unit
    ) = withContext(Dispatchers.IO) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)

        val initialControl = controlProvider()
        val sampleRate = initialControl.sampleRate.hz
        val frameDurationMs = initialControl.latencyMode.frameDurationMs
        val frameBytes = initialControl.sampleRate.bytesPerFrame(frameDurationMs)

        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(frameBytes * 2)

        val bufferSize = maxOf(minBuf, frameBytes * 4)
        val audioSource = if (initialControl.useUnprocessedSource) {
            MediaRecorder.AudioSource.UNPROCESSED
        } else {
            MediaRecorder.AudioSource.VOICE_COMMUNICATION
        }

        val recorder = AudioRecord.Builder()
            .setAudioSource(audioSource)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                    .build()
            )
            .setBufferSizeInBytes(bufferSize)
            .build()

        check(recorder.state == AudioRecord.STATE_INITIALIZED) {
            "Failed to initialize AudioRecord at $sampleRate Hz (source=$audioSource)"
        }

        val frameBuffer = ByteArray(frameBytes)
        try {
            recorder.startRecording()
            while (currentCoroutineContext().isActive) {
                var offset = 0
                while (offset < frameBytes && currentCoroutineContext().isActive) {
                    val read = recorder.read(
                        frameBuffer,
                        offset,
                        frameBytes - offset,
                        AudioRecord.READ_BLOCKING
                    )
                    if (read <= 0) break
                    offset += read
                }
                if (offset < frameBytes) continue

                val control = controlProvider()
                val frameCopy = frameBuffer.copyOf()
                val metrics = dsp.processPcm16LeInPlace(
                    pcmBytes = frameCopy,
                    length = frameCopy.size,
                    gainDb = control.gainDb,
                    noiseGateDb = control.noiseGateDb,
                    muted = control.muted
                )
                onFrameCaptured(frameCopy, sampleRate, control.muted, metrics)
            }
        } finally {
            runCatching {
                if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    recorder.stop()
                }
            }
            runCatching { recorder.release() }
        }
    }
}
