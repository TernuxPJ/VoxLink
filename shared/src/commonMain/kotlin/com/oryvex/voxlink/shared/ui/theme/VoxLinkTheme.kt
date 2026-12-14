package com.oryvex.voxlink.shared.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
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
    val ObsidianBg = Color(0xFF06080C)
    val SurfaceElevated = Color(0xFF0E121A)
    val SurfaceSubtle = Color(0xFF141A26)
    val BorderCrisp = Color(0xFF1E2633)

    val CobaltPrimary = Color(0xFF0A6CFF)
    val CobaltPressed = Color(0xFF0858D6)
    val EmeraldActive = Color(0xFF34C759)
    val EmeraldSurface = Color(0xFF0E2417)
    val CrimsonDanger = Color(0xFFFF3B30)
    val CrimsonSurface = Color(0xFF291112)
    val AmberWarn = Color(0xFFF5A623)

    val TextPrimary = Color(0xFFF2F5FA)
    val TextSecondary = Color(0xFF8B95A8)
    val TextMuted = Color(0xFF5A6478)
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
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            letterSpacing = (-0.2).sp,
            color = VoxPalette.TextPrimary
        ),
        titleMedium = TextStyle(
            fontFamily = sansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            letterSpacing = 0.sp,
            color = VoxPalette.TextPrimary
        ),
        titleSmall = TextStyle(
            fontFamily = sansFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            letterSpacing = 0.2.sp,
            color = VoxPalette.TextSecondary
        ),
        bodyMedium = TextStyle(
            fontFamily = sansFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 13.sp,
            color = VoxPalette.TextPrimary
        ),
        bodySmall = TextStyle(
            fontFamily = sansFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            color = VoxPalette.TextSecondary
        ),
        labelMedium = TextStyle(
            fontFamily = monoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            letterSpacing = 0.3.sp,
            color = VoxPalette.TextPrimary
        ),
        labelSmall = TextStyle(
            fontFamily = monoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            letterSpacing = 0.4.sp,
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
