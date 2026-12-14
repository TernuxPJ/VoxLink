package com.oryvex.voxlink.shared.audio

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

data class DspMetrics(
    val rmsDb: Float,
    val peakDb: Float,
    val gateOpen: Boolean,
    val waveformBars: List<Float>
)

/**
 * Pure-Kotlin 16-bit signed little-endian PCM audio processor:
 * - Smooth noise gate (attack/release envelope)
 * - Gain/Boost in dB with soft-clipping protection
 * - Instant mute zeroing
 * - Real-time RMS/Peak dBFS telemetry and normalized waveform bar extraction
 */
class DspProcessor(private val barCount: Int = 24) {
    private var gateEnvelope: Float = 0.0f

    fun processPcm16LeInPlace(
        pcmBytes: ByteArray,
        length: Int = pcmBytes.size,
        gainDb: Float,
        noiseGateDb: Float,
        muted: Boolean
    ): DspMetrics {
        val sampleCount = length / 2
        if (sampleCount <= 0) {
            return DspMetrics(MIN_DB, MIN_DB, false, List(barCount) { 0f })
        }

        if (muted) {
            pcmBytes.fill(0, 0, length)
            gateEnvelope = 0f
            return DspMetrics(MIN_DB, MIN_DB, false, List(barCount) { 0f })
        }

        // First pass: measure raw RMS for noise gate decision
        var sumSqRaw = 0.0
        for (i in 0 until sampleCount) {
            val idx = i * 2
            val s = ((pcmBytes[idx + 1].toInt() shl 8) or (pcmBytes[idx].toInt() and 0xFF)).toShort()
            val norm = s / 32768.0
            sumSqRaw += norm * norm
        }
        val rawRms = sqrt(sumSqRaw / sampleCount).toFloat()
        val rawRmsDb = amplitudeToDb(rawRms)
        val gateOpen = noiseGateDb <= MIN_DB + 0.5f || rawRmsDb >= noiseGateDb

        // Smooth gate envelope (fast attack, smooth release)
        val targetGate = if (gateOpen) 1.0f else 0.0f
        val coeff = if (gateOpen) 0.45f else 0.14f
        gateEnvelope += (targetGate - gateEnvelope) * coeff

        val gainLinear = 10.0.pow(gainDb / 20.0).toFloat()
        val effectiveGain = gainLinear * gateEnvelope

        // Second pass: apply gain + soft limiter and compute post-DSP metrics & waveform
        var sumSqOut = 0.0
        var peakOut = 0.0f
        val bars = MutableList(barCount) { 0f }
        val samplesPerBar = max(1, sampleCount / barCount)

        for (i in 0 until sampleCount) {
            val idx = i * 2
            val rawShort = ((pcmBytes[idx + 1].toInt() shl 8) or (pcmBytes[idx].toInt() and 0xFF)).toShort()
            val scaled = (rawShort / 32768.0f) * effectiveGain
            val limited = softClip(scaled)

            val outInt = (limited * 32767.0f).toInt().coerceIn(-32768, 32767)
            pcmBytes[idx] = (outInt and 0xFF).toByte()
            pcmBytes[idx + 1] = ((outInt ushr 8) and 0xFF).toByte()

            val absVal = abs(limited)
            sumSqOut += limited * limited
            if (absVal > peakOut) peakOut = absVal

            val barIdx = (i / samplesPerBar).coerceIn(0, barCount - 1)
            if (absVal > bars[barIdx]) {
                bars[barIdx] = absVal
            }
        }

        val outRms = sqrt(sumSqOut / sampleCount).toFloat()
        return DspMetrics(
            rmsDb = amplitudeToDb(outRms),
            peakDb = amplitudeToDb(peakOut),
            gateOpen = gateOpen,
            waveformBars = bars
        )
    }

    private fun softClip(x: Float): Float {
        if (x > 0.92f) {
            val excess = x - 0.92f
            return (0.92f + (excess / (1.0f + excess * 4.0f))).coerceAtMost(1.0f)
        }
        if (x < -0.92f) {
            val excess = -x - 0.92f
            return -(0.92f + (excess / (1.0f + excess * 4.0f))).coerceAtMost(1.0f)
        }
        return x
    }

    companion object {
        const val MIN_DB: Float = -60.0f

        fun amplitudeToDb(amplitude: Float): Float {
            if (amplitude <= 0.001f) return MIN_DB
            return (20.0 * log10(amplitude.toDouble())).toFloat().coerceIn(MIN_DB, 0.0f)
        }

        fun dbToNormalized(db: Float): Float {
            return ((db - MIN_DB) / (0.0f - MIN_DB)).coerceIn(0.0f, 1.0f)
        }
    }
}
