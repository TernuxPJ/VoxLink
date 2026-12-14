package com.oryvex.voxlink.shared.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.oryvex.voxlink.shared.resources.Res
import com.oryvex.voxlink.shared.resources.inter_bold
import com.oryvex.voxlink.shared.resources.inter_display_bold
import com.oryvex.voxlink.shared.resources.inter_display_semibold
import com.oryvex.voxlink.shared.resources.inter_medium
import com.oryvex.voxlink.shared.resources.inter_regular
import com.oryvex.voxlink.shared.resources.inter_semibold
import com.oryvex.voxlink.shared.resources.roboto_mono_bold
import com.oryvex.voxlink.shared.resources.roboto_mono_regular
import org.jetbrains.compose.resources.Font

object VoxPalette {
    val ObsidianBg = Color(0xFF05070B)
    val ObsidianDeep = Color(0xFF080C14)
    val SurfaceElevated = Color(0xFF0D121D)
    val SurfaceCardTop = Color(0xFF121928)
    val SurfaceCardBottom = Color(0xFF0B1019)
    val SurfaceSubtle = Color(0xFF151D2E)
    val BorderCrisp = Color(0xFF1F2A3F)
    val BorderSpecular = Color(0xFF2D3C59)

    val CobaltPrimary = Color(0xFF1A7BFF)
    val CobaltGlow = Color(0xFF479BFF)
    val CobaltPressed = Color(0xFF0D5EDB)
    val CobaltSurface = Color(0xFF0C1D3A)
    val EmeraldActive = Color(0xFF2EE58B)
    val EmeraldSurface = Color(0xFF0B251B)
    val CrimsonDanger = Color(0xFFFF4557)
    val CrimsonSurface = Color(0xFF2B1117)
    val AmberWarn = Color(0xFFFFB020)

    val TextPrimary = Color(0xFFF4F7FC)
    val TextSecondary = Color(0xFF93A0B8)
    val TextMuted = Color(0xFF5D6A82)

    fun screenBackgroundBrush(glowColor: Color): Brush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to glowColor.copy(alpha = 0.16f).compositeOver(ObsidianDeep),
            0.26f to ObsidianDeep,
            1.0f to ObsidianBg
        )
    )

    fun cardSurfaceBrush(): Brush = Brush.verticalGradient(
        colors = listOf(SurfaceCardTop, SurfaceCardBottom)
    )

    fun cardBorderBrush(): Brush = Brush.verticalGradient(
        colors = listOf(BorderSpecular.copy(alpha = 0.72f), BorderCrisp.copy(alpha = 0.55f))
    )
}

private val VoxDarkColorScheme = darkColorScheme(
    primary = VoxPalette.CobaltPrimary,
    onPrimary = Color.White,
    secondary = VoxPalette.EmeraldActive,
    onSecondary = Color.Black,
    error = VoxPalette.CrimsonDanger,
    onError = Color.White,
    background = VoxPalette.ObsidianBg,
    onBackground = VoxPalette.TextPrimary,
    surface = VoxPalette.SurfaceElevated,
    onSurface = VoxPalette.TextPrimary,
    surfaceVariant = VoxPalette.SurfaceSubtle,
    onSurfaceVariant = VoxPalette.TextSecondary,
    outline = VoxPalette.BorderCrisp
)

@Composable
fun voxDisplayFontFamily(): FontFamily = FontFamily(
    Font(Res.font.inter_display_semibold, FontWeight.SemiBold),
    Font(Res.font.inter_display_bold, FontWeight.Bold)
)

@Composable
fun voxSansFontFamily(): FontFamily = FontFamily(
    Font(Res.font.inter_regular, FontWeight.Normal),
    Font(Res.font.inter_medium, FontWeight.Medium),
    Font(Res.font.inter_semibold, FontWeight.SemiBold),
    Font(Res.font.inter_bold, FontWeight.Bold)
)

@Composable
fun voxMonoFontFamily(): FontFamily = FontFamily(
    Font(Res.font.roboto_mono_regular, FontWeight.Normal),
    Font(Res.font.roboto_mono_regular, FontWeight.Medium),
    Font(Res.font.roboto_mono_bold, FontWeight.Bold)
)

@Composable
private fun buildVoxTypography(): Typography {
    val displayFamily = voxDisplayFontFamily()
    val sansFamily = voxSansFontFamily()
    val monoFamily = voxMonoFontFamily()

    return Typography(
        headlineSmall = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 21.sp,
            letterSpacing = (-0.3).sp,
            color = VoxPalette.TextPrimary
        ),
        titleMedium = TextStyle(
            fontFamily = sansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            letterSpacing = (-0.1).sp,
            color = VoxPalette.TextPrimary
        ),
        titleSmall = TextStyle(
            fontFamily = sansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            letterSpacing = 0.7.sp,
            color = VoxPalette.TextSecondary
        ),
        bodyMedium = TextStyle(
            fontFamily = sansFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 13.5.sp,
            color = VoxPalette.TextPrimary
        ),
        bodySmall = TextStyle(
            fontFamily = sansFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = VoxPalette.TextSecondary
        ),
        labelMedium = TextStyle(
            fontFamily = monoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            letterSpacing = 0.25.sp,
            color = VoxPalette.TextPrimary
        ),
        labelSmall = TextStyle(
            fontFamily = monoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 10.5.sp,
            letterSpacing = 0.5.sp,
            color = VoxPalette.TextSecondary
        )
    )
}

@Composable
fun VoxLinkTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VoxDarkColorScheme,
        typography = buildVoxTypography(),
        content = content
    )
}
