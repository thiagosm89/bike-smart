package com.appbike.painel.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object BikeColors {
    val bg = Color(0xFF10140F)
    val card = Color(0xFF1B2318)
    val card2 = Color(0xFF24301F)
    val lime = Color(0xFFD6FF4A)
    val amber = Color(0xFFFFB020)
    val mint = Color(0xFF8DFFC8)
    val text = Color(0xFFF4F7F0)
    val muted = Color(0xFFA3AE9A)
    val danger = Color(0xFFFF6B5A)
    val line = Color(0xFF31402C)
    val ink = Color(0xFF17200C)
}

private val scheme = darkColorScheme(
    primary = BikeColors.lime,
    onPrimary = BikeColors.ink,
    secondary = BikeColors.amber,
    onSecondary = BikeColors.ink,
    background = BikeColors.bg,
    onBackground = BikeColors.text,
    surface = BikeColors.card,
    onSurface = BikeColors.text,
    surfaceVariant = BikeColors.card2,
    onSurfaceVariant = BikeColors.muted,
    error = BikeColors.danger,
    onError = Color.White,
)

@Composable
fun BikeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}
