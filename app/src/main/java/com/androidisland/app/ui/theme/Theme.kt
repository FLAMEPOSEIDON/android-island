package com.androidisland.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object IslandColors {
    val PureBlack = Color(0xFF000000)
    val Background = Color(0xFF0A0C10)
    val SurfaceCard = Color(0xFF13161D)
    val SurfaceElevated = Color(0xFF1B1F29)
    val BorderSubtle = Color(0x26FFFFFF)
    val TextPrimary = Color(0xFFF5F7FA)
    val TextSecondary = Color(0xFF9AA3B2)

    val AccentBlue = Color(0xFF3B82F6)
    val AccentCyan = Color(0xFF22D3EE)
    val AccentGreen = Color(0xFF34C759)
    val AccentOrange = Color(0xFFFF9F0A)
    val AccentRed = Color(0xFFFF453A)
    val AccentPurple = Color(0xFFBF5AF2)
    val AccentYellow = Color(0xFFFFD60A)
}

private val DarkColors = darkColorScheme(
    primary = IslandColors.AccentBlue,
    onPrimary = Color.White,
    secondary = IslandColors.AccentCyan,
    onSecondary = Color.Black,
    background = IslandColors.Background,
    onBackground = IslandColors.TextPrimary,
    surface = IslandColors.SurfaceCard,
    onSurface = IslandColors.TextPrimary,
    surfaceVariant = IslandColors.SurfaceElevated,
    onSurfaceVariant = IslandColors.TextSecondary,
    error = IslandColors.AccentRed,
    outline = IslandColors.BorderSubtle
)

@Composable
fun AndroidIslandTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
