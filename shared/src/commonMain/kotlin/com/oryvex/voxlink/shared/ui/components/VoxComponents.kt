package com.oryvex.voxlink.shared.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryvex.voxlink.shared.audio.DspProcessor
import com.oryvex.voxlink.shared.state.ConnectionState
import com.oryvex.voxlink.shared.state.StreamTelemetry
import com.oryvex.voxlink.shared.ui.theme.VoxPalette
import kotlin.math.roundToInt

private val SmoothEase = FastOutSlowInEasing

@Composable
fun VoxCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(VoxPalette.cardSurfaceBrush())
            .border(1.dp, VoxPalette.cardBorderBrush(), shape)
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (title != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (icon != null) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(VoxPalette.CobaltSurface)
                                    .border(1.dp, VoxPalette.CobaltPrimary.copy(alpha = 0.25f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = VoxPalette.CobaltGlow,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Spacer(Modifier.width(9.dp))
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = VoxPalette.TextSecondary
                        )
                    }
                    trailing?.invoke()
                }
                Spacer(Modifier.height(14.dp))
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
        state is ConnectionState.Connecting -> "STARTING"
        state is ConnectionState.Error -> "ERROR"
        else -> "OFFLINE"
    }

    val shouldPulse = (state is ConnectionState.Streaming && !muted) || state is ConnectionState.Connecting
    val pulseTransition = rememberInfiniteTransition(label = "statusPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = SmoothEase),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseScale"
    )
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = SmoothEase),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseAlpha"
    )

    val dotColor by animateColorAsState(
        targetValue = when {
            muted && state is ConnectionState.Streaming -> VoxPalette.CrimsonDanger
            state is ConnectionState.Streaming -> VoxPalette.EmeraldActive
            state is ConnectionState.Listening -> VoxPalette.CobaltGlow
            state is ConnectionState.Connecting -> VoxPalette.AmberWarn
            state is ConnectionState.Error -> VoxPalette.CrimsonDanger
            else -> VoxPalette.TextMuted
        },
        animationSpec = tween(260, easing = SmoothEase),
        label = "statusDotColor"
    )

    val bgColor by animateColorAsState(
        targetValue = when {
            muted && state is ConnectionState.Streaming -> VoxPalette.CrimsonSurface
            state is ConnectionState.Streaming -> VoxPalette.EmeraldSurface
            state is ConnectionState.Listening -> VoxPalette.CobaltSurface
            state is ConnectionState.Error -> VoxPalette.CrimsonSurface
            else -> VoxPalette.SurfaceSubtle
        },
        animationSpec = tween(260, easing = SmoothEase),
        label = "statusBgColor"
    )

    val borderColor by animateColorAsState(
        targetValue = dotColor.copy(alpha = if (state == ConnectionState.Disconnected) 0.25f else 0.45f),
        animationSpec = tween(260, easing = SmoothEase),
        label = "statusBorderColor"
    )

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(bgColor)
            .border(1.dp, borderColor, CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(12.dp),
            contentAlignment = Alignment.Center
        ) {
            if (shouldPulse) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .graphicsLayer {
                            scaleX = pulseScale
                            scaleY = pulseScale
                            alpha = pulseAlpha
                        }
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
        Spacer(Modifier.width(7.dp))
        AnimatedContent(
            targetState = label,
            transitionSpec = {
                (fadeIn(tween(200, easing = SmoothEase)) + scaleIn(tween(200, easing = SmoothEase), initialScale = 0.92f))
                    .togetherWith(
                        fadeOut(tween(150, easing = SmoothEase)) + scaleOut(tween(150, easing = SmoothEase), targetScale = 0.92f)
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
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "btnPressScale"
    )

    val animatedBg by animateColorAsState(
        targetValue = if (enabled) containerColor else VoxPalette.SurfaceSubtle,
        animationSpec = tween(220, easing = SmoothEase),
        label = "btnBg"
    )
    val animatedBorder by animateColorAsState(
        targetValue = if (enabled) borderColor.copy(alpha = 0.85f) else VoxPalette.BorderCrisp,
        animationSpec = tween(220, easing = SmoothEase),
        label = "btnBorder"
    )
    val animatedContent by animateColorAsState(
        targetValue = if (enabled) contentColor else VoxPalette.TextMuted,
        animationSpec = tween(220, easing = SmoothEase),
        label = "btnContent"
    )

    val shape = RoundedCornerShape(12.dp)
    val bgBrush = Brush.verticalGradient(
        colors = listOf(
            animatedBg.copy(alpha = 0.96f),
            animatedBg.copy(alpha = 0.82f)
        )
    )

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(46.dp)
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, animatedBorder, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .padding(horizontal = 16.dp),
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
    val outerShape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(outerShape)
            .background(VoxPalette.ObsidianBg.copy(alpha = 0.85f))
            .border(1.dp, VoxPalette.BorderCrisp, outerShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val bg by animateColorAsState(
                targetValue = if (isSelected) VoxPalette.CobaltPrimary else Color.Transparent,
                animationSpec = tween(220, easing = SmoothEase),
                label = "segBg"
            )
            val borderCol by animateColorAsState(
                targetValue = if (isSelected) VoxPalette.CobaltGlow.copy(alpha = 0.55f) else Color.Transparent,
                animationSpec = tween(220, easing = SmoothEase),
                label = "segBorder"
            )
            val fg by animateColorAsState(
                targetValue = when {
                    !enabled -> VoxPalette.TextMuted
                    isSelected -> Color.White
                    else -> VoxPalette.TextSecondary
                },
                animationSpec = tween(220, easing = SmoothEase),
                label = "segFg"
            )

            val itemShape = RoundedCornerShape(9.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(35.dp)
                    .clip(itemShape)
                    .background(bg)
                    .border(1.dp, borderCol, itemShape)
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
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(accentColor.copy(alpha = 0.14f))
                    .border(1.dp, accentColor.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor
                )
            }
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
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
        animationSpec = tween(75, easing = SmoothEase),
        label = "rmsLevel"
    )
    val normPeak by animateFloatAsState(
        targetValue = if (muted) 0f else DspProcessor.dbToNormalized(telemetry.peakDb),
        animationSpec = tween(60, easing = SmoothEase),
        label = "peakLevel"
    )

    val gateColor by animateColorAsState(
        targetValue = if (telemetry.gateOpen && !muted) VoxPalette.EmeraldActive else VoxPalette.TextMuted,
        animationSpec = tween(180, easing = SmoothEase),
        label = "gateColor"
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
                color = gateColor
            )
        }

        Spacer(Modifier.height(10.dp))

        // Smooth capsule dB meter with glowing gradient fill & peak marker
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(CircleShape)
                .background(VoxPalette.ObsidianBg)
                .border(1.dp, VoxPalette.BorderCrisp, CircleShape)
        ) {
            val pad = 2.dp.toPx()
            val innerW = (size.width - pad * 2).coerceAtLeast(0f)
            val innerH = (size.height - pad * 2).coerceAtLeast(0f)
            val fillW = (innerW * normRms).coerceIn(0f, innerW)
            val radius = CornerRadius(innerH / 2f, innerH / 2f)

            if (fillW > 1f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to VoxPalette.CobaltPrimary,
                            0.55f to VoxPalette.EmeraldActive,
                            0.82f to VoxPalette.AmberWarn,
                            1.0f to VoxPalette.CrimsonDanger
                        ),
                        startX = pad,
                        endX = pad + innerW
                    ),
                    topLeft = Offset(pad, pad),
                    size = Size(fillW, innerH),
                    cornerRadius = radius
                )
            }

            if (normPeak > 0.02f) {
                val peakX = (pad + innerW * normPeak).coerceIn(pad, pad + innerW - 3.dp.toPx())
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.9f),
                    topLeft = Offset(peakX, pad),
                    size = Size(3.dp.toPx(), innerH),
                    cornerRadius = radius
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Smooth rounded capsule waveform visualizer
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(VoxPalette.ObsidianBg.copy(alpha = 0.9f))
                .border(1.dp, VoxPalette.BorderCrisp, RoundedCornerShape(12.dp))
        ) {
            val bars = telemetry.waveformBars
            if (bars.isEmpty()) return@Canvas
            val count = bars.size
            val paddingX = 10.dp.toPx()
            val gap = 4.dp.toPx()
            val barWidth = ((size.width - paddingX * 2 - gap * (count - 1)) / count).coerceAtLeast(2.5f)
            val centerY = size.height / 2f
            val maxHalfHeight = (size.height - 12.dp.toPx()) / 2f

            bars.forEachIndexed { index, rawAmp ->
                val amp = if (muted) 0.04f else rawAmp.coerceIn(0.05f, 1.0f)
                val halfH = (amp * maxHalfHeight).coerceAtLeast(2.5.dp.toPx())
                val x = paddingX + index * (barWidth + gap)
                val barBrush = when {
                    muted -> Brush.verticalGradient(listOf(VoxPalette.BorderCrisp, VoxPalette.BorderCrisp))
                    amp > 0.85f -> Brush.verticalGradient(listOf(VoxPalette.CrimsonDanger, VoxPalette.AmberWarn))
                    amp > 0.35f -> Brush.verticalGradient(listOf(VoxPalette.CobaltGlow, VoxPalette.CobaltPrimary))
                    else -> Brush.verticalGradient(listOf(VoxPalette.EmeraldActive, VoxPalette.CobaltPrimary))
                }
                drawRoundRect(
                    brush = barBrush,
                    topLeft = Offset(x, centerY - halfH),
                    size = Size(barWidth, halfH * 2f),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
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
            valueColor = VoxPalette.CobaltGlow,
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
    val animatedColor by animateColorAsState(
        targetValue = valueColor,
        animationSpec = tween(220, easing = SmoothEase),
        label = "tileValColor"
    )
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(VoxPalette.ObsidianBg.copy(alpha = 0.85f))
            .border(1.dp, VoxPalette.BorderCrisp, shape)
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = VoxPalette.TextMuted
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = animatedColor
        )
    }
}

fun formatOneDecimal(value: Float): String {
    val tenths = (value * 10f).roundToInt()
    val whole = tenths / 10
    val frac = kotlin.math.abs(tenths % 10)
    return "$whole.$frac"
}
