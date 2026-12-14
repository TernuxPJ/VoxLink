package com.oryvex.voxlink.desktop.ui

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oryvex.voxlink.desktop.network.WindowsStreamServer
import com.oryvex.voxlink.shared.BuildVersion
import com.oryvex.voxlink.shared.network.NetworkConstants
import com.oryvex.voxlink.shared.protocol.LatencyMode
import com.oryvex.voxlink.shared.protocol.SampleRate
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
import kotlin.math.roundToInt

@Composable
fun DesktopAppScreen(server: WindowsStreamServer) {
    val connectionState by server.connectionState.collectAsState()
    val controlState by server.controlState.collectAsState()
    val telemetry by server.telemetry.collectAsState()
    val outputDevices by server.outputDevices.collectAsState()
    val selectedDevice by server.selectedDevice.collectAsState()
    val monitorEnabled by server.monitorEnabled.collectAsState()
    val monitorDevice by server.monitorDevice.collectAsState()
    val lanIps by server.localLanIps.collectAsState()

    var deviceMenuExpanded by remember { mutableStateOf(false) }
    var monitorMenuExpanded by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var copiedNotice by remember { mutableStateOf(false) }

    val clipboard = LocalClipboardManager.current
    val isRunning = connectionState.isActive
    val primaryLanIp = lanIps.firstOrNull() ?: "127.0.0.1"
    val adbCommand = "adb reverse tcp:${NetworkConstants.DEFAULT_TCP_USB_PORT} tcp:${NetworkConstants.DEFAULT_TCP_USB_PORT}"

    val ambientGlow by animateColorAsState(
        targetValue = when {
            controlState.muted && connectionState is ConnectionState.Streaming -> VoxPalette.CrimsonDanger
            connectionState is ConnectionState.Streaming -> VoxPalette.EmeraldActive
            connectionState is ConnectionState.Error -> VoxPalette.CrimsonDanger
            else -> VoxPalette.CobaltPrimary
        },
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "desktopAmbientGlow"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoxPalette.ObsidianBg)
            .background(VoxPalette.screenBackgroundBrush(ambientGlow))
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VoxPalette.CobaltSurface)
                        .border(1.dp, VoxPalette.CobaltPrimary.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = VoxLinkIcons.Mic,
                        contentDescription = null,
                        tint = VoxPalette.CobaltGlow,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "${BuildVersion.APP_NAME} Receiver",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = when (val st = connectionState) {
                            is ConnectionState.Streaming ->
                                "Receiving ${st.transportMode.label} stream from ${st.remoteEndpoint}"
                            is ConnectionState.Listening ->
                                "Listening on LAN UDP ${NetworkConstants.DEFAULT_UDP_AUDIO_PORT} and USB TCP ${NetworkConstants.DEFAULT_TCP_USB_PORT}"
                            is ConnectionState.Connecting ->
                                "Starting audio router..."
                            is ConnectionState.Error -> st.message
                            else -> "Windows Virtual Microphone Audio Router"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (connectionState is ConnectionState.Error) VoxPalette.CrimsonDanger else VoxPalette.TextSecondary
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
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

        // Main Two-Column Desktop Layout
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Left Column: Server Control, Output Routing, Connection Info
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Primary Controls Card
                VoxCard(
                    title = "RECEIVER CONTROL",
                    icon = VoxLinkIcons.Power
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VoxActionButton(
                            text = if (isRunning) "Stop Receiver" else "Start Receiver",
                            icon = VoxLinkIcons.Power,
                            containerColor = if (isRunning) VoxPalette.CrimsonDanger else VoxPalette.CobaltPrimary,
                            onClick = {
                                if (isRunning) server.stop() else server.start()
                            },
                            modifier = Modifier.weight(1.4f)
                        )
                        VoxActionButton(
                            text = if (controlState.muted) "Unmute" else "Mute",
                            icon = if (controlState.muted) VoxLinkIcons.MicOff else VoxLinkIcons.Mic,
                            containerColor = if (controlState.muted) VoxPalette.CrimsonSurface else VoxPalette.SurfaceSubtle,
                            contentColor = if (controlState.muted) VoxPalette.CrimsonDanger else VoxPalette.TextPrimary,
                            borderColor = if (controlState.muted) VoxPalette.CrimsonDanger else VoxPalette.BorderCrisp,
                            onClick = {
                                server.updateControl { it.copy(muted = !it.muted) }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Output Device Routing Card (VB-Cable / Virtual Audio Cable + Self-Monitor)
                VoxCard(
                    title = "AUDIO OUTPUT ROUTING",
                    icon = VoxLinkIcons.Speaker,
                    trailing = {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(VoxPalette.SurfaceSubtle)
                                .border(1.dp, VoxPalette.BorderCrisp, CircleShape)
                                .clickable { server.refreshDevicesAndNetwork() }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = VoxLinkIcons.Refresh,
                                contentDescription = "Refresh",
                                tint = VoxPalette.CobaltGlow,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Refresh",
                                style = MaterialTheme.typography.labelSmall,
                                color = VoxPalette.TextPrimary
                            )
                        }
                    }
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(VoxPalette.ObsidianBg.copy(alpha = 0.85f))
                                .border(1.dp, VoxPalette.BorderCrisp, RoundedCornerShape(12.dp))
                                .clickable { deviceMenuExpanded = true }
                                .padding(horizontal = 13.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = selectedDevice.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VoxPalette.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (selectedDevice.isVirtualCable) {
                                        Spacer(Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(VoxPalette.EmeraldSurface)
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "VIRTUAL CABLE",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = VoxPalette.EmeraldActive
                                            )
                                        }
                                    }
                                }
                                if (selectedDevice.description.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = selectedDevice.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = VoxLinkIcons.ChevronDown,
                                contentDescription = null,
                                tint = VoxPalette.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = deviceMenuExpanded,
                            onDismissRequest = { deviceMenuExpanded = false },
                            modifier = Modifier
                                .background(VoxPalette.SurfaceElevated)
                                .border(1.dp, VoxPalette.BorderSpecular)
                        ) {
                            outputDevices.forEach { dev ->
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = dev.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = VoxPalette.TextPrimary
                                            )
                                            if (dev.isVirtualCable) {
                                                Text(
                                                    text = "VB-CABLE",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = VoxPalette.EmeraldActive
                                                )
                                            }
                                        }
                                    },
                                    onClick = {
                                        server.selectOutputDevice(dev)
                                        deviceMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Self-Monitor (Hear Myself) ON / OFF Toggle + Monitor Device Selector
                    val monitorBorder by animateColorAsState(
                        targetValue = if (monitorEnabled) VoxPalette.EmeraldActive.copy(alpha = 0.65f) else VoxPalette.BorderCrisp,
                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                        label = "monBorder"
                    )
                    val monitorBadgeBg by animateColorAsState(
                        targetValue = if (monitorEnabled) VoxPalette.EmeraldActive else VoxPalette.SurfaceSubtle,
                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                        label = "monBadgeBg"
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VoxPalette.ObsidianBg.copy(alpha = 0.85f))
                            .border(1.dp, monitorBorder, RoundedCornerShape(12.dp))
                            .clickable { server.setMonitorEnabled(!monitorEnabled) }
                            .padding(horizontal = 13.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = VoxLinkIcons.Speaker,
                                contentDescription = null,
                                tint = if (monitorEnabled) VoxPalette.EmeraldActive else VoxPalette.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(9.dp))
                            Column {
                                Text(
                                    text = "Hear Myself (Self-Monitor)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VoxPalette.TextPrimary
                                )
                                Text(
                                    text = if (monitorEnabled) "Playing back to ${monitorDevice.name}" else "Off — audio goes only to selected output",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VoxPalette.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(monitorBadgeBg)
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (monitorEnabled) "ON" else "OFF",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (monitorEnabled) VoxPalette.ObsidianBg else VoxPalette.TextSecondary
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = monitorEnabled,
                        enter = fadeIn(tween(220)) + expandVertically(tween(220, easing = FastOutSlowInEasing)),
                        exit = fadeOut(tween(160)) + shrinkVertically(tween(180, easing = FastOutSlowInEasing))
                    ) {
                        Column {
                            Spacer(Modifier.height(8.dp))
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(VoxPalette.SurfaceSubtle)
                                        .border(1.dp, VoxPalette.BorderCrisp, RoundedCornerShape(10.dp))
                                        .clickable { monitorMenuExpanded = true }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Monitor Device: ${monitorDevice.name}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VoxPalette.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = VoxLinkIcons.ChevronDown,
                                        contentDescription = null,
                                        tint = VoxPalette.TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = monitorMenuExpanded,
                                    onDismissRequest = { monitorMenuExpanded = false },
                                    modifier = Modifier
                                        .background(VoxPalette.SurfaceElevated)
                                        .border(1.dp, VoxPalette.BorderSpecular)
                                ) {
                                    outputDevices.forEach { dev ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = dev.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = VoxPalette.TextPrimary
                                                )
                                            },
                                            onClick = {
                                                server.selectMonitorDevice(dev)
                                                monitorMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Select CABLE Input (VB-Audio Virtual Cable) as Primary Output, then pick CABLE Output as your Microphone in Discord, Telegram, OBS, or Zoom.",
                        style = MaterialTheme.typography.bodySmall,
                        color = VoxPalette.TextSecondary
                    )
                }

                // Connection Endpoints Card (Wi-Fi LAN + USB ADB)
                VoxCard(
                    title = "CONNECTION ENDPOINTS",
                    icon = VoxLinkIcons.Wifi
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(VoxPalette.ObsidianBg.copy(alpha = 0.85f))
                                .border(1.dp, VoxPalette.BorderCrisp, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "WI-FI LAN (AUTO-DISCOVERY ENABLED)",
                                style = MaterialTheme.typography.labelSmall,
                                color = VoxPalette.CobaltGlow
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "$primaryLanIp:${NetworkConstants.DEFAULT_UDP_AUDIO_PORT}",
                                style = MaterialTheme.typography.labelMedium,
                                color = VoxPalette.TextPrimary
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(VoxPalette.ObsidianBg.copy(alpha = 0.85f))
                                .border(1.dp, VoxPalette.BorderCrisp, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "USB ADB PORT FORWARD",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VoxPalette.EmeraldActive
                                )
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(VoxPalette.SurfaceSubtle)
                                        .border(1.dp, VoxPalette.BorderCrisp, CircleShape)
                                        .clickable {
                                            clipboard.setText(AnnotatedString(adbCommand))
                                            copiedNotice = true
                                        }
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = VoxLinkIcons.Copy,
                                        contentDescription = "Copy",
                                        tint = VoxPalette.TextSecondary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (copiedNotice) "Copied" else "Copy",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VoxPalette.TextPrimary
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = adbCommand,
                                style = MaterialTheme.typography.labelMedium,
                                color = VoxPalette.TextPrimary
                            )
                        }
                    }
                }
            }

            // Right Column: Live dB Meter, Waveform, Telemetry & DSP Controls
            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                VoxCard(
                    title = "LIVE LEVEL METER & TELEMETRY",
                    icon = VoxLinkIcons.Activity
                ) {
                    VoxLevelMeterAndWaveform(
                        telemetry = telemetry,
                        muted = controlState.muted
                    )
                    Spacer(Modifier.height(14.dp))
                    VoxTelemetryStrip(telemetry = telemetry)

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Packets RX: ${telemetry.packetsReceived}",
                            style = MaterialTheme.typography.labelSmall,
                            color = VoxPalette.TextMuted
                        )
                        Text(
                            text = "Lost: ${telemetry.packetsLost}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (telemetry.packetsLost > 0L) VoxPalette.CrimsonDanger else VoxPalette.TextMuted
                        )
                        Text(
                            text = "Buffer: ${telemetry.bufferDepthMs} ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = VoxPalette.TextMuted
                        )
                    }
                }

                VoxCard(
                    title = "AUDIO PROCESSING & BUFFER TUNING",
                    icon = VoxLinkIcons.Sliders
                ) {
                    VoxSliderRow(
                        label = "Output Gain / Boost",
                        valueText = "+${formatOneDecimal(controlState.gainDb)} dB",
                        value = controlState.gainDb,
                        valueRange = 0f..24f,
                        onValueChange = { v ->
                            server.updateControl { it.copy(gainDb = v) }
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
                            server.updateControl { it.copy(noiseGateDb = v) }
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
                            server.updateControl { it.copy(sampleRate = rate) }
                        }
                    )

                    Spacer(Modifier.height(14.dp))

                    Text(
                        text = "JITTER BUFFER LATENCY MODE",
                        style = MaterialTheme.typography.labelSmall,
                        color = VoxPalette.TextMuted
                    )
                    Spacer(Modifier.height(6.dp))
                    VoxSegmentedControl(
                        options = LatencyMode.entries,
                        selected = controlState.latencyMode,
                        labelProvider = { it.label },
                        onSelect = { mode ->
                            server.updateControl { it.copy(latencyMode = mode) }
                        }
                    )
                }
            }
        }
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
                    Text("Engine: 100% Kotlin Multiplatform + Compose Desktop")
                    Text("Audio Output: Stereo/Mono 16-bit PCM SourceDataLine + Live Self-Monitor")
                    Text("Network: Java NIO UDP LAN (${NetworkConstants.DEFAULT_UDP_AUDIO_PORT}) & USB ADB TCP (${NetworkConstants.DEFAULT_TCP_USB_PORT})")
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
