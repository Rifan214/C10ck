package com.c10ck.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object NixieColors {
    val PureBlack = Color(0xFF000000)
    val ChassisDark = Color(0xFF0B0908)
    val SurfaceDark = Color(0xFF14100E)
    val SurfaceElevated = Color(0xFF1E1713)
    val OutlineSubtle = Color(0xFF332319)
    val NeonCore = Color(0xFFFFF3D1)
    val NeonAmberLight = Color(0xFFFFB74D)
    val NeonAmber = Color(0xFFFF6D00)
    val NeonRedOrange = Color(0xFFFF3D00)
    val TextPrimary = Color(0xFFF5E6D3)
    val TextMuted = Color(0xFF9E8A78)
    val AlarmRed = Color(0xFFFF4522)
}

private val NixieColorScheme = darkColorScheme(
    primary = NixieColors.NeonAmber,
    onPrimary = NixieColors.PureBlack,
    secondary = NixieColors.NeonAmberLight,
    onSecondary = NixieColors.PureBlack,
    background = NixieColors.PureBlack,
    onBackground = NixieColors.TextPrimary,
    surface = NixieColors.SurfaceDark,
    onSurface = NixieColors.TextPrimary,
    surfaceVariant = NixieColors.SurfaceElevated,
    onSurfaceVariant = NixieColors.TextMuted,
    outline = NixieColors.OutlineSubtle,
    error = NixieColors.AlarmRed
)

@Composable
fun NixieClockTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NixieColorScheme,
        content = content
    )
}
