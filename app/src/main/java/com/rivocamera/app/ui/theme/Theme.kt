package com.rivocamera.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object RivoColors {
    val DeepBlack = Color(0xFF050508)
    val Obsidian = Color(0xFF0B0A12)
    val DeepPurple = Color(0xFF2E1065)
    val RoyalPurple = Color(0xFF5B21B6)
    val ElectricPurple = Color(0xFF8B5CF6)
    val NeonViolet = Color(0xFFA855F7)
    val LavenderGlow = Color(0xFFD8B4FE)
    val GlassSurface = Color(0xAA120D22)
    val GlassSurfaceLight = Color(0xCC1E1638)
    val GlassBorder = Color(0x44C084FC)
    val GlassBorderSubtle = Color(0x28FFFFFF)
    val RecordRed = Color(0xFFEF4444)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFFB8B2CE)
    val SuccessGreen = Color(0xFF22C55E)
    val WarningAmber = Color(0xFFF59E0B)
}

private val RivoDarkScheme = darkColorScheme(
    primary = RivoColors.NeonViolet,
    onPrimary = Color.White,
    secondary = RivoColors.ElectricPurple,
    onSecondary = Color.White,
    tertiary = RivoColors.LavenderGlow,
    background = RivoColors.DeepBlack,
    onBackground = RivoColors.TextPrimary,
    surface = RivoColors.Obsidian,
    onSurface = RivoColors.TextPrimary,
    surfaceVariant = RivoColors.DeepPurple,
    onSurfaceVariant = RivoColors.TextSecondary,
    error = RivoColors.RecordRed
)

private val RivoTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        letterSpacing = 4.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        letterSpacing = 0.5.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        letterSpacing = 0.8.sp
    )
)

fun Modifier.rivoGlassSurface(
    shape: Shape = RoundedCornerShape(22.dp),
    intensity: Float = 0.85f,
    highlighted: Boolean = false
): Modifier {
    val baseAlpha = (0.45f + intensity * 0.38f).coerceIn(0.35f, 0.90f)
    val bgBrush = Brush.linearGradient(
        colors = listOf(
            RivoColors.Obsidian.copy(alpha = baseAlpha),
            RivoColors.DeepPurple.copy(alpha = baseAlpha * 0.72f)
        )
    )
    val borderColor = if (highlighted) {
        RivoColors.NeonViolet.copy(alpha = 0.75f)
    } else {
        RivoColors.GlassBorder
    }
    return this
        .clip(shape)
        .background(bgBrush)
        .border(width = 1.dp, color = borderColor, shape = shape)
}

@Composable
fun RivoCameraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RivoDarkScheme,
        typography = RivoTypography,
        content = content
    )
}
