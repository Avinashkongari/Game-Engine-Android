package com.axion.engine.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

object AxionColors {
    val CanvasDark = Color(0xFF111318)
    val PanelSurface = Color(0xFF181B22)
    val CardSurface = Color(0xFF20242E)
    val ControlElevated = Color(0xFF272C38)
    val BorderHairline = Color(0xFF2E3545)
    val BorderFocused = Color(0xFF38BDF8)

    val AccentCyan = Color(0xFF38BDF8)
    val AccentCyanDim = Color(0xFF0E3A4D)
    val AccentAmber = Color(0xFFF59E0B)
    val AccentAmberDim = Color(0xFF452C07)
    val AccentGreen = Color(0xFF22C55E)
    val AccentRed = Color(0xFFEF4444)

    val AxisX = Color(0xFFEF4444)
    val AxisY = Color(0xFF22C55E)
    val AxisZ = Color(0xFF3B82F6)

    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
}

val SpaceGroteskFontFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold)
)

val InterFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold)
)

private val AxionDarkColorScheme = darkColorScheme(
    primary = AxionColors.AccentCyan,
    onPrimary = Color(0xFF071924),
    primaryContainer = AxionColors.AccentCyanDim,
    onPrimaryContainer = AxionColors.AccentCyan,
    secondary = AxionColors.AccentAmber,
    onSecondary = Color(0xFF1F1302),
    secondaryContainer = AxionColors.AccentAmberDim,
    onSecondaryContainer = AxionColors.AccentAmber,
    tertiary = AxionColors.AccentGreen,
    background = AxionColors.CanvasDark,
    onBackground = AxionColors.TextPrimary,
    surface = AxionColors.PanelSurface,
    onSurface = AxionColors.TextPrimary,
    surfaceVariant = AxionColors.CardSurface,
    onSurfaceVariant = AxionColors.TextSecondary,
    surfaceContainerLowest = AxionColors.CanvasDark,
    surfaceContainerLow = AxionColors.PanelSurface,
    surfaceContainer = AxionColors.CardSurface,
    surfaceContainerHigh = AxionColors.ControlElevated,
    outline = AxionColors.BorderHairline,
    outlineVariant = Color(0xFF252A36),
    error = AxionColors.AccentRed,
    onError = Color.White
)

val AxionTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.25).sp
    ),
    titleMedium = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.3.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun AxionTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AxionDarkColorScheme,
        typography = AxionTypography,
        content = content
    )
}
