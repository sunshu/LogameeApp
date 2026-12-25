package com.logamee.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val LogicBlue = Color(0xFF264783)
val LogicBlueLight = Color(0xFF3B66B2)
val LogicBlueContainer = Color(0xFFE8EEF8)
val LogicTeal = Color(0xFF1F6E6C)
val ReadingInk = Color(0xFF333333)
val MutedText = Color(0xFF666666)
val SoftBg = Color(0xFFF6F8FB)

private val LightColors = lightColorScheme(
    primary = LogicBlue,
    onPrimary = Color.White,
    primaryContainer = LogicBlueContainer,
    onPrimaryContainer = Color(0xFF13274D),
    secondary = LogicTeal,
    onSecondary = Color.White,
    background = SoftBg,
    onBackground = ReadingInk,
    surface = Color.White,
    onSurface = ReadingInk,
    surfaceVariant = Color(0xFFEEF2F7),
    onSurfaceVariant = MutedText,
    outline = Color(0xFFDDE3EC)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF93B8F8),
    onPrimary = Color(0xFF0E2347),
    primaryContainer = Color(0xFF1C3566),
    onPrimaryContainer = Color(0xFFDCE7FB),
    secondary = Color(0xFF67C9C5),
    onSecondary = Color(0xFF003735),
    background = Color(0xFF11151C),
    onBackground = Color(0xFFE5E9F0),
    surface = Color(0xFF181E28),
    onSurface = Color(0xFFE5E9F0),
    surfaceVariant = Color(0xFF232B38),
    onSurfaceVariant = Color(0xFFA7B1C2),
    outline = Color(0xFF333E50)
)

@Composable
fun LogameeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
