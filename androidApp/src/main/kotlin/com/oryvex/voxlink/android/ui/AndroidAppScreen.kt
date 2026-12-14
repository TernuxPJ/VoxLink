package com.oryvex.voxlink.android.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.oryvex.voxlink.android.network.AndroidStreamClient
import com.oryvex.voxlink.android.service.VoxServiceStateHolder
import com.oryvex.voxlink.shared.BuildVersion
import com.oryvex.voxlink.shared.network.DiscoveredHost
import com.oryvex.voxlink.shared.network.NetworkConstants
import com.oryvex.voxlink.shared.protocol.LatencyMode
import com.oryvex.voxlink.shared.protocol.SampleRate
import com.oryvex.voxlink.shared.protocol.TransportMode
import com.oryvex.voxlink.shared.state.ConnectionState
import com.oryvex.voxlink.shared.ui.components.VoxActionButton
import com.oryvex.voxlink.shared.ui.components.VoxCard
import com.oryvex.voxlink.shared.ui.components.VoxLevelMeterAndWaveform
import com.oryvex.voxlink.shared.ui.components.VoxSegmentedControl
import com.oryvex.voxlink.shared.ui.components.VoxSliderRow
import com.oryvex.voxlink.shared.ui.components.VoxStatusPill
import com.oryvex.voxlink.shared.ui.components.VoxTelemetryStrip
import com.oryvex.voxlink.shared.ui.components.formatOneDecimal
import com.oryvex.voxlink.shared.ui.icons.VoxLinkIcons
import com.oryvex.voxlink.shared.ui.theme.VoxPalette
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun AndroidAppScreen(
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onStartStreaming: (TransportMode, String, Int) -> Unit,
    onStopStreaming: () -> Unit,
    onToggleMute: () -> Unit
) {
    val connectionState by VoxServiceStateHolder.connectionState.collectAsState()
    val controlState by VoxServiceStateHolder.controlState.collectAsState()
    val telemetry by VoxServiceStateHolder.telemetry.collectAsState()

    var transportMode by remember { mutableStateOf(TransportMode.WIFI_UDP) }
    var hostInput by remember { mutableStateOf("192.168.1.100") }
    var portInput by remember { mutableStateOf(NetworkConstants.DEFAULT_UDP_AUDIO_PORT.toString()) }
    var discoveredHosts by remember { mutableStateOf<List<DiscoveredHost>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val isStreaming = connectionState is ConnectionState.Streaming || connectionState is ConnectionState.Connecting

    val ambientGlow by animateColorAsState(
        targetValue = when {
            controlState.muted && connectionState is ConnectionState.Streaming -> VoxPalette.CrimsonDanger
            connectionState is ConnectionState.Streaming -> VoxPalette.EmeraldActive
            connectionState is ConnectionState.Error -> VoxPalette.CrimsonDanger
            else -> VoxPalette.CobaltPrimary
        },
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "androidAmbientGlow"
    )

    LaunchedEffect(transportMode) {
        if (transportMode == TransportMode.USB_ADB_TCP) {
            hostInput = NetworkConstants.LOOPBACK_HOST
            portInput = NetworkConstants.DEFAULT_TCP_USB_PORT.toString()
        } else {
            if (hostInput == NetworkConstants.LOOPBACK_HOST) {
                hostInput = discoveredHosts.firstOrNull()?.ipAddress ?: "192.168.1.100"
            }
            portInput = NetworkConstants.DEFAULT_UDP_AUDIO_PORT.toString()
        }
    }

    LaunchedEffect(Unit) {
        isScanning = true
        discoveredHosts = AndroidStreamClient.discoverLanHosts(1000L)
        discoveredHosts.firstOrNull()?.let { first ->
            if (transportMode == TransportMode.WIFI_UDP) {
                hostInput = first.ipAddress
                portInput = first.audioPort.toString()
            }
        }
        isScanning = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoxPalette.ObsidianBg)
            .background(VoxPalette.screenBackgroundBrush(ambientGlow))
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VoxPalette.CobaltSurface)
                        .border(1.dp, VoxPalette.CobaltPrimary.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = VoxLinkIcons.Mic,
                        contentDescription = null,
                        tint = VoxPalette.CobaltGlow,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = BuildVersion.APP_NAME,
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Android Microphone Sender",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VoxStatusPill(state = connectionState, muted = controlState.muted)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(VoxPalette.SurfaceSubtle)
                        .border(1.dp, VoxPalette.BorderCrisp, CircleShape)
                        .clickable { showAboutDialog = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = VoxLinkIcons.Info,
                        contentDescription = "About",
                        tint = VoxPalette.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Permission banner if RECORD_AUDIO not granted
        AnimatedVisibility(
            visible = !hasMicPermission,
            enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) + expandVertically(tween(220)),
            exit = fadeOut(tween(160, easing = FastOutSlowInEasing)) + shrinkVertically(tween(160))
        ) {
            VoxCard {
                Text(
                    text = "Microphone permission is required to capture and stream live PCM audio.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VoxPalette.TextPrimary
                )
                Spacer(Modifier.height(10.dp))
                VoxActionButton(
                    text = "Grant Microphone Permission",
                    icon = VoxLinkIcons.Mic,
                    containerColor = VoxPalette.CobaltPrimary,
                    onClick = onRequestMicPermission,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Error banner
        AnimatedVisibility(
            visible = connectionState is ConnectionState.Error,
            enter = fadeIn(tween(200)) + expandVertically(tween(200)),
            exit = fadeOut(tween(150)) + shrinkVertically(tween(150))
        ) {
            val err = (connectionState as? ConnectionState.Error)?.message.orEmpty()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VoxPalette.CrimsonSurface)
                    .border(1.dp, VoxPalette.CrimsonDanger.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = VoxPalette.TextPrimary
                )
            }
        }

        // Live Level Meter & Telemetry Card
        VoxCard(
            title = "LIVE AUDIO & TELEMETRY",
            icon = VoxLinkIcons.Activity
        ) {
            VoxLevelMeterAndWaveform(
                telemetry = telemetry,
                muted = controlState.muted
            )
            Spacer(Modifier.height(14.dp))
            VoxTelemetryStrip(telemetry = telemetry)
            Spacer(Modifier.height(14.dp))

            // Primary Controls Row: Connect/Disconnect + Mute
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VoxActionButton(
                    text = if (isStreaming) "Disconnect" else "Connect",
                    icon = VoxLinkIcons.Power,
                    containerColor = if (isStreaming) VoxPalette.CrimsonDanger else VoxPalette.CobaltPrimary,
                    onClick = {
                        if (isStreaming) {
                            onStopStreaming()
                        } else if (!hasMicPermission) {
                            onRequestMicPermission()
                        } else {
                            val port = portInput.toIntOrNull()
                                ?: if (transportMode == TransportMode.USB_ADB_TCP) {
                                    NetworkConstants.DEFAULT_TCP_USB_PORT
                                } else {
                                    NetworkConstants.DEFAULT_UDP_AUDIO_PORT
                                }
                            onStartStreaming(transportMode, hostInput.trim(), port)
                        }
                    },
                    modifier = Modifier.weight(1.35f)
                )

                VoxActionButton(
                    text = if (controlState.muted) "Unmute" else "Mute",
                    icon = if (controlState.muted) VoxLinkIcons.MicOff else VoxLinkIcons.Mic,
                    containerColor = if (controlState.muted) VoxPalette.CrimsonSurface else VoxPalette.SurfaceSubtle,
                    contentColor = if (controlState.muted) VoxPalette.CrimsonDanger else VoxPalette.TextPrimary,
                    borderColor = if (controlState.muted) VoxPalette.CrimsonDanger else VoxPalette.BorderCrisp,
                    onClick = onToggleMute,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Transport & Connection Target Card
        VoxCard(
            title = "TRANSPORT & TARGET PC",
            icon = if (transportMode == TransportMode.WIFI_UDP) VoxLinkIcons.Wifi else VoxLinkIcons.Usb,
            trailing = {
                if (transportMode == TransportMode.WIFI_UDP && !isStreaming) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(VoxPalette.SurfaceSubtle)
                            .border(1.dp, VoxPalette.BorderCrisp, CircleShape)
                            .clickable(enabled = !isScanning) {
                                coroutineScope.launch {
                                    isScanning = true
                                    discoveredHosts = AndroidStreamClient.discoverLanHosts(1200L)
                                    isScanning = false
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = VoxLinkIcons.Refresh,
                            contentDescription = "Scan LAN",
                            tint = VoxPalette.CobaltGlow,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (isScanning) "Scanning" else "Scan LAN",
                            style = MaterialTheme.typography.labelSmall,
                            color = VoxPalette.TextPrimary
                        )
                    }
                }
            }
        ) {
            VoxSegmentedControl(
                options = TransportMode.entries,
                selected = transportMode,
                labelProvider = { it.label },
                onSelect = { transportMode = it },
                enabled = !isStreaming
            )

            Spacer(Modifier.height(12.dp))

            AnimatedVisibility(
                visible = transportMode == TransportMode.WIFI_UDP && discoveredHosts.isNotEmpty(),
                enter = fadeIn(tween(220)) + expandVertically(tween(220)),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(150))
            ) {
                Column {
                    Text(
                        text = "DISCOVERED ON LAN",
                        style = MaterialTheme.typography.labelSmall,
                        color = VoxPalette.TextMuted
                    )
                    Spacer(Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        discoveredHosts.forEach { host ->
                            val selected = hostInput == host.ipAddress
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) VoxPalette.CobaltSurface else VoxPalette.ObsidianBg.copy(alpha = 0.85f))
                                    .border(
                                        1.dp,
                                        if (selected) VoxPalette.CobaltPrimary else VoxPalette.BorderCrisp,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable(enabled = !isStreaming) {
                                        hostInput = host.ipAddress
                                        portInput = host.audioPort.toString()
                                    }
                                    .padding(horizontal = 13.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = host.hostName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VoxPalette.TextPrimary
                                    )
                                    Text(
                                        text = "${host.ipAddress}:${host.audioPort}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VoxPalette.TextSecondary
                                    )
                                }
                                Text(
                                    text = "v${host.versionName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VoxPalette.EmeraldActive
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }

            AnimatedVisibility(
                visible = transportMode == TransportMode.USB_ADB_TCP,
                enter = fadeIn(tween(200)) + expandVertically(tween(200)),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(150))
            ) {
                Column {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VoxPalette.ObsidianBg.copy(alpha = 0.85f))
                            .border(1.dp, VoxPalette.BorderCrisp, RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "USB ADB REVERSE MODE",
                            style = MaterialTheme.typography.labelSmall,
                            color = VoxPalette.CobaltGlow
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Run on Windows PC: adb reverse tcp:47821 tcp:47821",
                            style = MaterialTheme.typography.labelMedium,
                            color = VoxPalette.TextPrimary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = hostInput,
                    onValueChange = { hostInput = it },
                    enabled = !isStreaming,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    label = { Text("Host IP") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VoxPalette.CobaltPrimary,
                        unfocusedBorderColor = VoxPalette.BorderCrisp,
                        focusedContainerColor = VoxPalette.ObsidianBg.copy(alpha = 0.85f),
                        unfocusedContainerColor = VoxPalette.ObsidianBg.copy(alpha = 0.85f),
                        focusedTextColor = VoxPalette.TextPrimary,
                        unfocusedTextColor = VoxPalette.TextPrimary
                    ),
                    modifier = Modifier.weight(1.7f)
                )

                OutlinedTextField(
                    value = portInput,
                    onValueChange = { portInput = it.filter(Char::isDigit).take(5) },
                    enabled = !isStreaming,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    label = { Text("Port") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VoxPalette.CobaltPrimary,
                        unfocusedBorderColor = VoxPalette.BorderCrisp,
                        focusedContainerColor = VoxPalette.ObsidianBg.copy(alpha = 0.85f),
                        unfocusedContainerColor = VoxPalette.ObsidianBg.copy(alpha = 0.85f),
                        focusedTextColor = VoxPalette.TextPrimary,
                        unfocusedTextColor = VoxPalette.TextPrimary
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Audio Processing & Format Controls Card
        VoxCard(
            title = "AUDIO CONTROLS",
            icon = VoxLinkIcons.Sliders
        ) {
            VoxSliderRow(
                label = "Gain / Boost",
                valueText = "+${formatOneDecimal(controlState.gainDb)} dB",
                value = controlState.gainDb,
                valueRange = 0f..24f,
                onValueChange = { v ->
                    VoxServiceStateHolder.updateControl { it.copy(gainDb = v) }
                },
                accentColor = VoxPalette.CobaltGlow
            )

            Spacer(Modifier.height(6.dp))

            VoxSliderRow(
                label = "Noise Gate Threshold",
                valueText = if (controlState.noiseGateDb <= -59.5f) {
                    "OFF"
                } else {
                    "${controlState.noiseGateDb.roundToInt()} dBFS"
                },
                value = controlState.noiseGateDb,
                valueRange = -60f..-15f,
                onValueChange = { v ->
                    VoxServiceStateHolder.updateControl { it.copy(noiseGateDb = v) }
                },
                accentColor = VoxPalette.EmeraldActive
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = "SAMPLE RATE",
                style = MaterialTheme.typography.labelSmall,
                color = VoxPalette.TextMuted
            )
            Spacer(Modifier.height(6.dp))
            VoxSegmentedControl(
                options = SampleRate.entries,
                selected = controlState.sampleRate,
                labelProvider = { it.label },
                onSelect = { rate ->
                    VoxServiceStateHolder.updateControl { it.copy(sampleRate = rate) }
                },
                enabled = !isStreaming
            )

            Spacer(Modifier.height(14.dp))

            Text(
                text = "LATENCY MODE",
                style = MaterialTheme.typography.labelSmall,
                color = VoxPalette.TextMuted
            )
            Spacer(Modifier.height(6.dp))
            VoxSegmentedControl(
                options = LatencyMode.entries,
                selected = controlState.latencyMode,
                labelProvider = { it.label },
                onSelect = { mode ->
                    VoxServiceStateHolder.updateControl { it.copy(latencyMode = mode) }
                },
                enabled = !isStreaming
            )

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Unprocessed Mic Source",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VoxPalette.TextPrimary
                    )
                    Text(
                        text = "Bypass OS AGC/echo cancellation when supported",
                        style = MaterialTheme.typography.bodySmall,
                        color = VoxPalette.TextSecondary
                    )
                }
                Switch(
                    checked = controlState.useUnprocessedSource,
                    enabled = !isStreaming,
                    onCheckedChange = { checked ->
                        VoxServiceStateHolder.updateControl { it.copy(useUnprocessedSource = checked) }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = VoxPalette.CobaltPrimary,
                        uncheckedThumbColor = VoxPalette.TextSecondary,
                        uncheckedTrackColor = VoxPalette.ObsidianBg,
                        uncheckedBorderColor = VoxPalette.BorderCrisp
                    )
                )
            }
        }

        Spacer(Modifier.height(8.dp))
    }

    AnimatedVisibility(
        visible = showAboutDialog,
        enter = fadeIn(tween(180, easing = FastOutSlowInEasing)) + scaleIn(tween(180), initialScale = 0.96f),
        exit = fadeOut(tween(140, easing = FastOutSlowInEasing)) + scaleOut(tween(140), targetScale = 0.96f)
    ) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = VoxPalette.SurfaceElevated,
            titleContentColor = VoxPalette.TextPrimary,
            textContentColor = VoxPalette.TextSecondary,
            shape = RoundedCornerShape(18.dp),
            title = { Text("${BuildVersion.APP_NAME} v${BuildVersion.VERSION_NAME}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Version Code: ${BuildVersion.VERSION_CODE}")
                    Text("Application ID: ${BuildVersion.APPLICATION_ID}")
                    Text("Protocol: 16-bit Signed PCM over Java NIO (UDP LAN / USB ADB TCP)")
                    Text("100% Kotlin Multiplatform + Compose Multiplatform")
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("Close", color = VoxPalette.CobaltGlow)
                }
            }
        )
    }
}
