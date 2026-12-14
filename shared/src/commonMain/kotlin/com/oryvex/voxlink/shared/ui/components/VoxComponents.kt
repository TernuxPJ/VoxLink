package com.oryvex.voxlink.shared.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryvex.voxlink.shared.audio.DspProcessor
import com.oryvex.voxlink.shared.state.ConnectionState
import com.oryvex.voxlink.shared.state.StreamTelemetry
import com.oryvex.voxlink.shared.ui.theme.VoxPalette
import kotlin.math.roundToInt

private val CrispEase = FastOutSlowInEasing

@Composable
fun VoxCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = VoxPalette.SurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, VoxPalette.BorderCrisp),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            if (title != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = VoxPalette.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = VoxPalette.TextSecondary
                        )
                    }
                    trailing?.invoke()
                }
                Spacer(Modifier.height(12.dp))
            }
            content()
        }
    }
}

@Composable
fun VoxStatusPill(
    state: ConnectionState,
    muted: Boolean,
    modifier: Modifier = Modifier
) {
    val label = when {
        muted && state is ConnectionState.Streaming -> "MUTED"
        state is ConnectionState.Streaming -> "LIVE"
        state is ConnectionState.Listening -> "READY"
        state is ConnectionState.Connecting -> "CONNECTING"
        state is ConnectionState.Error -> "ERROR"
        else -> "OFFLINE"
    }

    val dotColor by animateColorAsState(
        targetValue = when {
            muted && state is ConnectionState.Streaming -> VoxPalette.CrimsonDanger
            state is ConnectionState.Streaming -> VoxPalette.EmeraldActive
            state is ConnectionState.Listening -> VoxPalette.CobaltPrimary
            state is ConnectionState.Connecting -> VoxPalette.AmberWarn
            state is ConnectionState.Error -> VoxPalette.CrimsonDanger
            else -> VoxPalette.TextMuted
        },
        animationSpec = tween(220, easing = CrispEase),
        label = "statusDotColor"
    )

    val bgColor by animateColorAsState(
        targetValue = when {
            muted && state is ConnectionState.Streaming -> VoxPalette.CrimsonSurface
            state is ConnectionState.Streaming -> VoxPalette.EmeraldSurface
            state is ConnectionState.Error -> VoxPalette.CrimsonSurface
            else -> VoxPalette.SurfaceSubtle
        },
        animationSpec = tween(220, easing = CrispEase),
        label = "statusBgColor"
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .border(1.dp, VoxPalette.BorderCrisp, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(Modifier.width(7.dp))
        AnimatedContent(
            targetState = label,
            transitionSpec = {
                (fadeIn(tween(180, easing = CrispEase)) + scaleIn(tween(180, easing = CrispEase), initialScale = 0.94f))
                    .togetherWith(
                        fadeOut(tween(140, easing = CrispEase)) + scaleOut(tween(140, easing = CrispEase), targetScale = 0.94f)
                    )
            },
            label = "statusPillText"
        ) { targetLabel ->
            Text(
                text = targetLabel,
                style = MaterialTheme.typography.labelSmall,
                color = VoxPalette.TextPrimary
            )
        }
    }
}

@Composable
fun VoxActionButton(
    text: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color = Color.White,
    borderColor: Color = containerColor,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animatedBg by animateColorAsState(
        targetValue = if (enabled) containerColor else VoxPalette.SurfaceSubtle,
        animationSpec = tween(180, easing = CrispEase),
        label = "btnBg"
    )
    val animatedBorder by animateColorAsState(
        targetValue = if (enabled) borderColor else VoxPalette.BorderCrisp,
        animationSpec = tween(180, easing = CrispEase),
        label = "btnBorder"
    )
    val animatedContent by animateColorAsState(
        targetValue = if (enabled) contentColor else VoxPalette.TextMuted,
        animationSpec = tween(180, easing = CrispEase),
        label = "btnContent"
    )

    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(animatedBg)
            .border(1.dp, animatedBorder, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = animatedContent,
            modifier = Modifier.size(17.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
            color = animatedContent
        )
    }
}

@Composable
fun <T> VoxSegmentedControl(
    options: List<T>,
    selected: T,
    labelProvider: (T) -> String,
    onSelect: (T) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(VoxPalette.ObsidianBg)
            .border(1.dp, VoxPalette.BorderCrisp, RoundedCornerShape(8.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val bg by animateColorAsState(
                targetValue = if (isSelected) VoxPalette.CobaltPrimary else Color.Transparent,
                animationSpec = tween(180, easing = CrispEase),
                label = "segBg"
            )
            val fg by animateColorAsState(
                targetValue = when {
                    !enabled -> VoxPalette.TextMuted
                    isSelected -> Color.White
                    else -> VoxPalette.TextSecondary
                },
                animationSpec = tween(180, easing = CrispEase),
                label = "segFg"
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(bg)
                    .clickable(enabled = enabled) { onSelect(option) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = labelProvider(option),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = MaterialTheme.typography.titleMedium.fontFamily,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = fg
                )
            }
        }
    }
}

@Composable
fun VoxSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    accentColor: Color = VoxPalette.CobaltPrimary,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = VoxPalette.TextPrimary
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = accentColor
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = VoxPalette.BorderCrisp
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun VoxLevelMeterAndWaveform(
    telemetry: StreamTelemetry,
    muted: Boolean,
    modifier: Modifier = Modifier
) {
    val normRms by animateFloatAsState(
        targetValue = if (muted) 0f else DspProcessor.dbToNormalized(telemetry.rmsDb),
        animationSpec = tween(65, easing = CrispEase),
        label = "rmsLevel"
    )
    val normPeak by animateFloatAsState(
        targetValue = if (muted) 0f else DspProcessor.dbToNormalized(telemetry.peakDb),
        animationSpec = tween(55, easing = CrispEase),
        label = "peakLevel"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (muted) "MUTED (-inf dB)" else "${telemetry.rmsDb.roundToInt()} dBFS",
                style = MaterialTheme.typography.labelMedium,
                color = if (muted) VoxPalette.CrimsonDanger else VoxPalette.TextPrimary
            )
            Text(
                text = if (telemetry.gateOpen && !muted) "GATE OPEN" else "GATE CLOSED",
                style = MaterialTheme.typography.labelSmall,
                color = if (telemetry.gateOpen && !muted) VoxPalette.EmeraldActive else VoxPalette.TextMuted
            )
        }

        Spacer(Modifier.height(8.dp))

        // Segmented flat dB bar meter (zero gradients)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(VoxPalette.ObsidianBg)
        ) {
            val segments = 32
            val gap = 3.dp.toPx()
            val segWidth = (size.width - gap * (segments + 1)) / segments
            val activeCount = (normRms * segments).roundToInt()
            val peakIndex = (normPeak * (segments - 1)).roundToInt().coerceIn(0, segments - 1)

            for (i in 0 until segments) {
                val x = gap + i * (segWidth + gap)
                val segColor = when {
                    i >= activeCount && !(i == peakIndex && normPeak > 0.02f) -> VoxPalette.SurfaceSubtle
                    i >= (segments * 0.85f).toInt() -> VoxPalette.CrimsonDanger
                    i >= (segments * 0.65f).toInt() -> VoxPalette.AmberWarn
                    else -> VoxPalette.EmeraldActive
                }
                drawRoundRect(
                    color = segColor,
                    topLeft = Offset(x, 2.dp.toPx()),
                    size = Size(segWidth, size.height - 4.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Flat symmetric bar waveform visualizer
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(VoxPalette.ObsidianBg)
                .border(1.dp, VoxPalette.BorderCrisp, RoundedCornerShape(6.dp))
        ) {
            val bars = telemetry.waveformBars
            if (bars.isEmpty()) return@Canvas
            val count = bars.size
            val paddingX = 8.dp.toPx()
            val gap = 4.dp.toPx()
            val barWidth = ((size.width - paddingX * 2 - gap * (count - 1)) / count).coerceAtLeast(2f)
            val centerY = size.height / 2f
            val maxHalfHeight = (size.height - 10.dp.toPx()) / 2f

            bars.forEachIndexed { index, rawAmp ->
                val amp = if (muted) 0.02f else rawAmp.coerceIn(0.03f, 1.0f)
                val halfH = (amp * maxHalfHeight).coerceAtLeast(2.dp.toPx())
                val x = paddingX + index * (barWidth + gap)
                val color = when {
                    muted -> VoxPalette.BorderCrisp
                    amp > 0.85f -> VoxPalette.CrimsonDanger
                    amp > 0.35f -> VoxPalette.CobaltPrimary
                    else -> VoxPalette.EmeraldActive
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, centerY - halfH),
                    size = Size(barWidth, halfH * 2f),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }
        }
    }
}

@Composable
fun VoxTelemetryStrip(
    telemetry: StreamTelemetry,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TelemetryTile(
            label = "LATENCY",
            value = "${formatOneDecimal(telemetry.latencyMs)} ms",
            valueColor = if (telemetry.latencyMs > 60f) VoxPalette.AmberWarn else VoxPalette.TextPrimary,
            modifier = Modifier.weight(1f)
        )
        TelemetryTile(
            label = "JITTER",
            value = "${formatOneDecimal(telemetry.jitterMs)} ms",
            valueColor = VoxPalette.TextPrimary,
            modifier = Modifier.weight(1f)
        )
        TelemetryTile(
            label = "LOSS",
            value = "${formatOneDecimal(telemetry.packetLossPercent)}%",
            valueColor = if (telemetry.packetLossPercent > 1.0f) VoxPalette.CrimsonDanger else VoxPalette.EmeraldActive,
            modifier = Modifier.weight(1f)
        )
        TelemetryTile(
            label = "BITRATE",
            value = "${telemetry.bitrateKbps} kbps",
            valueColor = VoxPalette.CobaltPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TelemetryTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(VoxPalette.ObsidianBg)
            .border(1.dp, VoxPalette.BorderCrisp, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = VoxPalette.TextMuted
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = valueColor
        )
    }
}

fun formatOneDecimal(value: Float): String {
    val tenths = (value * 10f).roundToInt()
    val whole = tenths / 10
    val frac = kotlin.math.abs(tenths % 10)
    return "$whole.$frac"
}
