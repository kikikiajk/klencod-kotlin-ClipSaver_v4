package com.clipsaver.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// ألوان داكنة هادئة ومريحة بدون تدرّجات صارخة
val AppBg = Color(0xFF0F1113)
val SurfaceCardBg = Color(0xFF171A1E)
val SurfaceElevated = Color(0xFF20242A)
val Hairline = Color(0xFF2A2F37)

val TextPrimary = Color(0xFFF1F3F5)
val TextSecondary = Color(0xFF9EA6B2)
val TextMuted = Color(0xFF6B737E)

val Accent = Color(0xFF1FA971)
val AccentPressed = Color(0xFF19905F)
val AccentSoft = Color(0xFF132D23)

val Danger = Color(0xFFE05757)
val DangerSoft = Color(0xFF2E1919)

val Warning = Color(0xFFD99B26)

private val ClipSaverColors = darkColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    secondary = Accent,
    onSecondary = Color.White,
    background = AppBg,
    onBackground = TextPrimary,
    surface = SurfaceCardBg,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = Hairline,
    error = Danger,
    onError = Color.White
)

@Composable
fun ClipSaverTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ClipSaverColors,
        content = content
    )
}
