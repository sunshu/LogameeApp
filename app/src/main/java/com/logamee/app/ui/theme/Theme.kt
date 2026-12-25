package com.logamee.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val LogicBlue = Color(0xFF264783)
val LogicBlueDeep = Color(0xFF1A3463)
val LogicBlueSoft = Color(0xFFEBF1FA)
val LogicTeal = Color(0xFF1C7C72)
val LogicTealSoft = Color(0xFFE6F4F2)
val ReadingInk = Color(0xFF1F2937)
val MutedText = Color(0xFF64748B)
val SoftBg = Color(0xFFF5F7FB)
val CardBorder = Color(0xFFE6ECF5)

private val LightColors = lightColorScheme(
    primary = LogicBlue,
    onPrimary = Color.White,
    primaryContainer = LogicBlueSoft,
    onPrimaryContainer = LogicBlueDeep,
    secondary = LogicBlue,
    onSecondary = Color.White,
    secondaryContainer = LogicBlueSoft,
    onSecondaryContainer = LogicBlue,
    tertiary = LogicTeal,
    onTertiary = Color.White,
    background = SoftBg,
    onBackground = ReadingInk,
    surface = Color.White,
    onSurface = ReadingInk,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = MutedText,
    outline = CardBorder,
    outlineVariant = CardBorder
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8AB4F8),
    onPrimary = Color(0xFF0E2347),
    primaryContainer = Color(0xFF1C3566),
    onPrimaryContainer = Color(0xFFDCE7FB),
    secondary = Color(0xFF8AB4F8),
    onSecondary = Color(0xFF0E2347),
    secondaryContainer = Color(0xFF1E3254),
    onSecondaryContainer = Color(0xFFDCE7FB),
    tertiary = Color(0xFF67C9C5),
    onTertiary = Color(0xFF003735),
    background = Color(0xFF0F141C),
    onBackground = Color(0xFFE6ECF5),
    surface = Color(0xFF161D29),
    onSurface = Color(0xFFE6ECF5),
    surfaceVariant = Color(0xFF1F2937),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF2A3649),
    outlineVariant = Color(0xFF2A3649)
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
