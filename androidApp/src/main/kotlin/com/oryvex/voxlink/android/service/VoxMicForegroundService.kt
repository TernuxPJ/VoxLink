package com.oryvex.voxlink.android.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.oryvex.voxlink.android.MainActivity
import com.oryvex.voxlink.android.R
import com.oryvex.voxlink.android.audio.AndroidAudioCapture
import com.oryvex.voxlink.android.network.AndroidStreamClient
import com.oryvex.voxlink.shared.network.NetworkConstants
import com.oryvex.voxlink.shared.protocol.AudioControlState
import com.oryvex.voxlink.shared.protocol.TransportMode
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

/**
 * Shared in-process state bridge between [VoxMicForegroundService] and the Compose UI.
 */
object VoxServiceStateHolder {
    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _controlState = MutableStateFlow(AudioControlState())
    val controlState: StateFlow<AudioControlState> = _controlState.asStateFlow()

    private val _telemetry = MutableStateFlow(StreamTelemetry())
    val telemetry: StateFlow<StreamTelemetry> = _telemetry.asStateFlow()

    fun updateControl(transform: (AudioControlState) -> AudioControlState) {
        _controlState.update(transform)
    }

    internal fun setConnectionState(state: ConnectionState) {
        _connectionState.value = state
    }

    internal fun setTelemetry(value: StreamTelemetry) {
        _telemetry.value = value
    }

    internal fun resetTelemetry() {
        _telemetry.value = StreamTelemetry()
    }
}

/**
 * Persistent Foreground Service (`microphone` type) that keeps low-latency audio streaming active
 * while the screen is locked or backgrounded, with live Mute and Disconnect notification controls.
 */
class VoxMicForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val audioCapture = AndroidAudioCapture()
    private val streamClient = AndroidStreamClient()

    private var streamJob: Job? = null
    private var pingJob: Job? = null
    private var activeEndpoint: String = ""

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val host = intent.getStringExtra(EXTRA_HOST) ?: NetworkConstants.LOOPBACK_HOST
                val port = intent.getIntExtra(EXTRA_PORT, NetworkConstants.DEFAULT_UDP_AUDIO_PORT)
                val modeName = intent.getStringExtra(EXTRA_TRANSPORT) ?: TransportMode.WIFI_UDP.name
                val mode = runCatching { TransportMode.valueOf(modeName) }.getOrDefault(TransportMode.WIFI_UDP)
                startStreaming(mode, host, port)
            }

            ACTION_TOGGLE_MUTE -> {
                VoxServiceStateHolder.updateControl { it.copy(muted = !it.muted) }
                refreshNotification()
            }

            ACTION_STOP -> {
                stopStreaming()
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startStreaming(mode: TransportMode, host: String, port: Int) {
        stopStreaming()
        activeEndpoint = "$host:$port"
        VoxServiceStateHolder.setConnectionState(ConnectionState.Connecting)

        val notification = buildNotification(
            endpoint = activeEndpoint,
            muted = VoxServiceStateHolder.controlState.value.muted
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        streamJob = serviceScope.launch {
            try {
                streamClient.connect(mode, host, port)
                VoxServiceStateHolder.setConnectionState(
                    ConnectionState.Streaming(
                        remoteEndpoint = activeEndpoint,
                        transportMode = mode
                    )
                )
                refreshNotification()

                pingJob = launch(Dispatchers.IO) {
                    while (isActive) {
                        val sr = VoxServiceStateHolder.controlState.value.sampleRate.hz
                        runCatching {
                            streamClient.sendPing(sr)
                            streamClient.pollPong()
                        }
                        delay(NetworkConstants.PING_INTERVAL_MS)
                    }
                }

                var packetsSent = 0L
                audioCapture.captureLoop(
                    controlProvider = { VoxServiceStateHolder.controlState.value },
                    onFrameCaptured = { pcmFrame, sampleRateHz, muted, metrics ->
                        streamClient.sendAudioFrame(pcmFrame, sampleRateHz, muted)
                        streamClient.pollPong()
                        packetsSent++

                        val bitrateKbps = (sampleRateHz * 16) / 1000
                        VoxServiceStateHolder.setTelemetry(
                            StreamTelemetry(
                                rmsDb = metrics.rmsDb,
                                peakDb = metrics.peakDb,
                                gateOpen = metrics.gateOpen,
                                latencyMs = streamClient.currentRttMs / 2f,
                                jitterMs = 0f,
                                packetLossPercent = 0f,
                                packetsReceived = packetsSent,
                                packetsLost = 0L,
                                bufferDepthMs = VoxServiceStateHolder.controlState.value.latencyMode.targetBufferMs,
                                bitrateKbps = bitrateKbps,
                                waveformBars = metrics.waveformBars
                            )
                        )
                    }
                )
            } catch (_: CancellationException) {
                // Normal shutdown
            } catch (e: Exception) {
                VoxServiceStateHolder.setConnectionState(
                    ConnectionState.Error(e.message ?: "Connection failed")
                )
                stopSelf()
            } finally {
                pingJob?.cancel()
                streamClient.sendBye()
                streamClient.close()
            }
        }
    }

    private fun stopStreaming() {
        streamJob?.cancel()
        pingJob?.cancel()
        streamJob = null
        pingJob = null
        streamClient.sendBye()
        streamClient.close()
        VoxServiceStateHolder.resetTelemetry()
        if (VoxServiceStateHolder.connectionState.value !is ConnectionState.Error) {
            VoxServiceStateHolder.setConnectionState(ConnectionState.Disconnected)
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    override fun onDestroy() {
        stopStreaming()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "VoxLink Live Microphone",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Persistent status and controls while streaming phone microphone to PC"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun refreshNotification() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val notification = buildNotification(
            endpoint = activeEndpoint,
            muted = VoxServiceStateHolder.controlState.value.muted
        )
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(endpoint: String, muted: Boolean): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val muteIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, VoxMicForegroundService::class.java).setAction(ACTION_TOGGLE_MUTE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, VoxMicForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusText = if (muted) {
            "Muted • Connected to $endpoint"
        } else {
            "Streaming live audio to $endpoint"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_mic)
            .setContentTitle("VoxLink Virtual Microphone")
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .addAction(0, if (muted) "Unmute" else "Mute", muteIntent)
            .addAction(0, "Disconnect", stopIntent)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "voxlink_mic_stream_channel"
        private const val NOTIFICATION_ID = 4782

        const val ACTION_START = "com.oryvex.voxlink.action.START"
        const val ACTION_STOP = "com.oryvex.voxlink.action.STOP"
        const val ACTION_TOGGLE_MUTE = "com.oryvex.voxlink.action.TOGGLE_MUTE"

        const val EXTRA_HOST = "extra_host"
        const val EXTRA_PORT = "extra_port"
        const val EXTRA_TRANSPORT = "extra_transport"

        fun start(context: Context, mode: TransportMode, host: String, port: Int) {
            val intent = Intent(context, VoxMicForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_HOST, host)
                putExtra(EXTRA_PORT, port)
                putExtra(EXTRA_TRANSPORT, mode.name)
            }
            context.startForegroundService(intent)
        }

        fun toggleMute(context: Context) {
            val intent = Intent(context, VoxMicForegroundService::class.java).apply {
                action = ACTION_TOGGLE_MUTE
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, VoxMicForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
