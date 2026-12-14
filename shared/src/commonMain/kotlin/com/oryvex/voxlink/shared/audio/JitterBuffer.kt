package com.oryvex.voxlink.shared.audio

import com.oryvex.voxlink.shared.protocol.LatencyMode
import com.oryvex.voxlink.shared.protocol.VoxPacket
import kotlin.math.abs

data class JitterStats(
    val packetsReceived: Long = 0L,
    val packetsLost: Long = 0L,
    val outOfOrderPackets: Long = 0L,
    val underruns: Long = 0L,
    val jitterMs: Float = 0.0f,
    val bufferedFrames: Int = 0,
    val bufferDepthMs: Int = 0
) {
    val packetLossPercent: Float
        get() {
            val total = packetsReceived + packetsLost
            return if (total <= 0L) 0.0f else (packetsLost.toFloat() / total.toFloat()) * 100.0f
        }
}

/**
 * Thread-safe adaptive Jitter Buffer for ordered 16-bit PCM audio playback.
 * Reorders out-of-sequence UDP packets, absorbs network arrival variance using
 * RFC 3550 EWMA jitter estimation, and trims excess backlog to preserve low latency.
 */
class JitterBuffer(
    initialMode: LatencyMode = LatencyMode.BALANCED
) {
    private val lock = PlatformLock()
    private var latencyMode: LatencyMode = initialMode

    private val queue = LinkedHashMap<Long, VoxPacket>()
    private var initialized = false
    private var primed = false
    private var nextPlaySeq: Long = 0L
    private var highestSeqSeen: Long = -1L

    private var packetsReceived: Long = 0L
    private var packetsLost: Long = 0L
    private var outOfOrderPackets: Long = 0L
    private var underruns: Long = 0L

    private var lastTransitMicros: Long = 0L
    private var hasLastTransit = false
    private var ewmaJitterMicros: Double = 0.0

    fun configure(mode: LatencyMode) = lock.withLock {
        latencyMode = mode
        trimOverflowLocked()
    }

    fun reset() = lock.withLock {
        queue.clear()
        initialized = false
        primed = false
        nextPlaySeq = 0L
        highestSeqSeen = -1L
        packetsReceived = 0L
        packetsLost = 0L
        outOfOrderPackets = 0L
        underruns = 0L
        lastTransitMicros = 0L
        hasLastTransit = false
        ewmaJitterMicros = 0.0
    }

    fun offer(packet: VoxPacket, arrivalTimeMicros: Long) = lock.withLock {
        val seq = packet.sequence.toLong() and 0xFFFFFFFFL
        packetsReceived++

        // RFC 3550 interarrival jitter estimator
        val transit = arrivalTimeMicros - packet.timestampMicros
        if (hasLastTransit) {
            val diff = abs(transit - lastTransitMicros).toDouble()
            ewmaJitterMicros += (diff - ewmaJitterMicros) / 16.0
        }
        lastTransitMicros = transit
        hasLastTransit = true

        if (!initialized) {
            initialized = true
            nextPlaySeq = seq
            highestSeqSeen = seq
            queue[seq] = packet
            return@withLock
        }

        // Detect stream restart (large backward jump in sequence number)
        if (seq + 500L < nextPlaySeq) {
            queue.clear()
            nextPlaySeq = seq
            highestSeqSeen = seq
            primed = false
            queue[seq] = packet
            return@withLock
        }

        if (seq < nextPlaySeq) {
            // Arrived too late to be played
            outOfOrderPackets++
            return@withLock
        }

        if (seq < highestSeqSeen) {
            outOfOrderPackets++
        } else {
            highestSeqSeen = seq
        }

        queue[seq] = packet
        if (!primed && queue.size >= latencyMode.targetBufferFrames) {
            primed = true
        }
        trimOverflowLocked()
    }

    /**
     * Pops the next in-order audio packet for playback, or returns null if the buffer
     * is still priming or experiencing an underrun.
     */
    fun poll(): VoxPacket? = lock.withLock {
        if (!initialized || !primed) return@withLock null
        if (queue.isEmpty()) {
            underruns++
            primed = false
            return@withLock null
        }

        val exact = queue.remove(nextPlaySeq)
        if (exact != null) {
            nextPlaySeq++
            return@withLock exact
        }

        // If nextPlaySeq is missing, check if newer packets exceed target depth -> skip gap
        val minKey = queue.keys.minOrNull() ?: return@withLock null
        if (minKey > nextPlaySeq) {
            val gap = minKey - nextPlaySeq
            if (queue.size >= latencyMode.targetBufferFrames || gap > latencyMode.maxBufferFrames) {
                packetsLost += gap
                nextPlaySeq = minKey + 1L
                return@withLock queue.remove(minKey)
            }
        }

        underruns++
        return@withLock null
    }

    fun snapshotStats(): JitterStats = lock.withLock {
        JitterStats(
            packetsReceived = packetsReceived,
            packetsLost = packetsLost,
            outOfOrderPackets = outOfOrderPackets,
            underruns = underruns,
            jitterMs = (ewmaJitterMicros / 1000.0).toFloat().coerceIn(0f, 999f),
            bufferedFrames = queue.size,
            bufferDepthMs = queue.size * latencyMode.frameDurationMs
        )
    }

    private fun trimOverflowLocked() {
        val maxFrames = latencyMode.maxBufferFrames
        while (queue.size > maxFrames) {
            val oldest = queue.keys.minOrNull() ?: break
            queue.remove(oldest)
            if (oldest >= nextPlaySeq) {
                nextPlaySeq = oldest + 1L
            }
        }
    }
}
