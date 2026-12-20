package com.ericksv.gastos.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFF14533F), onPrimary = Color.White,
    primaryContainer = Color(0xFFCFE8DB), onPrimaryContainer = Color(0xFF06291D),
    secondary = Color(0xFF4A6358), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5E6DC), onSecondaryContainer = Color(0xFF10251B),
    tertiary = Color(0xFF865300), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDDB3), onTertiaryContainer = Color(0xFF2B1700),
    error = Color(0xFFB3261E), onError = Color.White,
    background = Color(0xFFF6F8F5), onBackground = Color(0xFF181D1A),
    surface = Color(0xFFF6F8F5), onSurface = Color(0xFF181D1A),
    surfaceVariant = Color(0xFFDDE5DF), onSurfaceVariant = Color(0xFF47524C),
    outline = Color(0xFF727D76), outlineVariant = Color(0xFFC5CEC8),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF0F4F0),
    surfaceContainer = Color(0xFFEAEFEA), surfaceContainerHigh = Color(0xFFE4EAE5),
    surfaceContainerHighest = Color(0xFFDEE5E0),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF93D5B7), onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF14533F), onPrimaryContainer = Color(0xFFCFE8DB),
    secondary = Color(0xFFB4CCBF), onSecondary = Color(0xFF20352B),
    secondaryContainer = Color(0xFF364C41), onSecondaryContainer = Color(0xFFD5E6DC),
    tertiary = Color(0xFFFFB95C), onTertiary = Color(0xFF472A00),
    tertiaryContainer = Color(0xFF653E00), onTertiaryContainer = Color(0xFFFFDDB3),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    background = Color(0xFF101512), onBackground = Color(0xFFDFE4DF),
    surface = Color(0xFF101512), onSurface = Color(0xFFDFE4DF),
    surfaceVariant = Color(0xFF3F4943), onSurfaceVariant = Color(0xFFBFC9C2),
    outline = Color(0xFF89938C), outlineVariant = Color(0xFF3F4943),
    surfaceContainerLowest = Color(0xFF0B0F0D), surfaceContainerLow = Color(0xFF181D1A),
    surfaceContainer = Color(0xFF1C211E), surfaceContainerHigh = Color(0xFF262B28),
    surfaceContainerHighest = Color(0xFF313633),
)

@Composable
fun GastosTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
