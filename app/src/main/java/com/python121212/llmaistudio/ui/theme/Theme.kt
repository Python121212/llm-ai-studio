package com.python121212.llmaistudio.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B5BD6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3E1FF),
    onPrimaryContainer = Color(0xFF17134D),
    secondary = Color(0xFF00696D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF9CF1F2),
    onSecondaryContainer = Color(0xFF002022),
    surface = Color(0xFFFDFBFF),
    onSurface = Color(0xFF1C1B20),
    surfaceVariant = Color(0xFFE8E2EC),
    onSurfaceVariant = Color(0xFF49454E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFC7C3FF),
    onPrimary = Color(0xFF2A2769),
    primaryContainer = Color(0xFF424178),
    onPrimaryContainer = Color(0xFFE3E1FF),
    secondary = Color(0xFF80D4D6),
    onSecondary = Color(0xFF00363A),
    secondaryContainer = Color(0xFF004F53),
    onSecondaryContainer = Color(0xFF9CF1F2),
    surface = Color(0xFF141218),
    onSurface = Color(0xFFE8E1E9),
    surfaceVariant = Color(0xFF49454E),
    onSurfaceVariant = Color(0xFFCAC4CF),
)

@Composable
fun LLMStudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = Typography(),
        content = content,
    )
}
