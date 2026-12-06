package com.lumi.chat.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Brand = Color(0xFF5B6CFF)
val Brand2 = Color(0xFF9B5CFF)
val Ink = Color(0xFF111827)
val Ink2 = Color(0xFF6B7280)
val Muted = Color(0xFF9AA0B4)
val Line = Color(0xFFECEEF4)
val Bg = Color(0xFFF5F6FB)
val Danger = Color(0xFFFF4D67)
val Online = Color(0xFF22C55E)

private val LightColors = lightColorScheme(
    primary = Brand,
    onPrimary = Color.White,
    secondary = Brand2,
    onSecondary = Color.White,
    background = Bg,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF2F3F8),
    onSurfaceVariant = Ink2,
    outline = Line,
    error = Danger
)

@Composable
fun LumiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = Typography(),
        content = content
    )
}
