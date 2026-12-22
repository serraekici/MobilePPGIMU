package com.mobileppgimu.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF00696E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFBDEBEE),
    onPrimaryContainer = Color(0xFF002022),
    secondary = Color(0xFF4A6365),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF7FAFA),
    onBackground = Color(0xFF171D1D),
    surface = Color(0xFFF7FAFA),
    onSurface = Color(0xFF171D1D),
    onSurfaceVariant = Color(0xFF3F4849),
    surfaceContainer = Color(0xFFE6EEEE),
    secondaryContainer = Color(0xFFCCE8EA),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF80D4DA),
    onPrimary = Color(0xFF00373A),
    primaryContainer = Color(0xFF004F53),
    onPrimaryContainer = Color(0xFFBDEBEE),
    secondary = Color(0xFFB1CBCD),
    onSecondary = Color(0xFF1C3436),
    background = Color(0xFF0F1415),
    onBackground = Color(0xFFDEE3E3),
    surface = Color(0xFF0F1415),
    onSurface = Color(0xFFDEE3E3),
    onSurfaceVariant = Color(0xFFBEC8C9),
    surfaceContainer = Color(0xFF1B2122),
    secondaryContainer = Color(0xFF324B4D),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
